package com.conglapdev.fashionecommerce.review.service;

import com.conglapdev.fashionecommerce.catalog.service.CatalogRatingUpdater;
import com.conglapdev.fashionecommerce.review.dto.CreateReviewRequest;
import com.conglapdev.fashionecommerce.review.dto.ProductReviewSummaryResponse;
import com.conglapdev.fashionecommerce.review.dto.ReviewEligibilityResponse;
import com.conglapdev.fashionecommerce.review.dto.ReviewResponse;
import com.conglapdev.fashionecommerce.review.entity.Review;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import com.conglapdev.fashionecommerce.review.repository.ReviewRepository;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import com.conglapdev.fashionecommerce.shared.messaging.ReviewCreatedMessage;
import com.conglapdev.fashionecommerce.shared.read.PurchaseEligibilityReader;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final PurchaseEligibilityReader purchaseEligibilityReader;
    private final CatalogRatingUpdater catalogRatingUpdater;
    private final UserReadPort userReadPort;
    private final RabbitMQProducer events;

    public ReviewService(
            ReviewRepository reviewRepository,
            PurchaseEligibilityReader purchaseEligibilityReader,
            CatalogRatingUpdater catalogRatingUpdater,
            UserReadPort userReadPort,
            RabbitMQProducer events) {
        this.reviewRepository = reviewRepository;
        this.purchaseEligibilityReader = purchaseEligibilityReader;
        this.catalogRatingUpdater = catalogRatingUpdater;
        this.userReadPort = userReadPort;
        this.events = events;
    }

    public ReviewResponse createReview(UUID userId, CreateReviewRequest request) {
        if (!catalogRatingUpdater.existsById(request.productId())) {
            throw new AppException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found");
        }

        if (reviewRepository.existsByUserIdAndProductId(userId, request.productId())) {
            throw new AppException(HttpStatus.CONFLICT, "ALREADY_REVIEWED",
                    "You have already reviewed this product");
        }

        UUID resolvedOrderItemId;
        if (request.orderItemId() != null) {
            if (reviewRepository.existsByOrderItemId(request.orderItemId())) {
                throw new AppException(HttpStatus.CONFLICT, "ORDER_ITEM_ALREADY_REVIEWED",
                        "This order item has already been reviewed");
            }
            boolean eligible = purchaseEligibilityReader.isOrderItemEligible(
                    userId, request.productId(), request.orderItemId());
            if (!eligible) {
                throw new AppException(HttpStatus.FORBIDDEN, "ORDER_ITEM_NOT_ELIGIBLE",
                        "Order item is not eligible for reviewing this product");
            }
            resolvedOrderItemId = request.orderItemId();
        } else {
            List<UUID> candidateIds = purchaseEligibilityReader.findEligibleOrderItemIds(
                    userId, request.productId());
            if (candidateIds.isEmpty()) {
                throw new AppException(HttpStatus.FORBIDDEN, "PURCHASE_REQUIRED",
                        "You must have purchased and received this product to write a review");
            }
            resolvedOrderItemId = candidateIds.stream()
                    .filter(id -> !reviewRepository.existsByOrderItemId(id))
                    .findFirst()
                    .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "PURCHASE_REQUIRED",
                            "All eligible order items for this product have already been reviewed"));
        }

        Review review = new Review(
                userId,
                request.productId(),
                resolvedOrderItemId,
                request.rating(),
                request.content()
        );
        Review saved = reviewRepository.save(review);

        var userSnapshot = userReadPort.findById(userId);
        String userEmail = userSnapshot.map(UserReadPort.UserSnapshot::email)
                .orElse("customer@example.com");
        events.publish(RabbitMQConfig.RK_REVIEW_CREATED, new ReviewCreatedMessage(
                saved.getId(), saved.getProductId(), saved.getUserId(), userEmail,
                saved.getRating(), saved.getCreatedAt()));

        String authorName = userSnapshot.map(UserReadPort.UserSnapshot::fullName).orElse("Customer");
        String authorAvatar = userSnapshot.map(UserReadPort.UserSnapshot::avatarUrl).orElse(null);

        return ReviewResponse.from(saved, authorName, authorAvatar);
    }

    @Transactional(readOnly = true)
    public ReviewEligibilityResponse getEligibility(UUID userId, UUID productId, UUID orderItemId) {
        if (!catalogRatingUpdater.existsById(productId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found");
        }

        if (reviewRepository.existsByUserIdAndProductId(userId, productId)) {
            return ReviewEligibilityResponse.ineligible("ALREADY_REVIEWED");
        }

        if (orderItemId != null) {
            if (!purchaseEligibilityReader.isOrderItemEligible(userId, productId, orderItemId)) {
                return ReviewEligibilityResponse.ineligible("ORDER_ITEM_NOT_ELIGIBLE");
            }
            if (reviewRepository.existsByOrderItemId(orderItemId)) {
                return ReviewEligibilityResponse.ineligible("ORDER_ITEM_ALREADY_REVIEWED");
            }
            return ReviewEligibilityResponse.eligible(orderItemId);
        }

        List<UUID> candidateIds = purchaseEligibilityReader.findEligibleOrderItemIds(userId, productId);
        for (UUID candId : candidateIds) {
            if (!reviewRepository.existsByOrderItemId(candId)) {
                return ReviewEligibilityResponse.eligible(candId);
            }
        }

        return ReviewEligibilityResponse.ineligible("PURCHASE_REQUIRED");
    }

    @Transactional(readOnly = true)
    public Page<ReviewResponse> getProductReviews(UUID productId, int page, int size, String sort) {
        if (!catalogRatingUpdater.existsById(productId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found");
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        Sort sortOrder = switch (sort != null ? sort.toLowerCase() : "") {
            case "rating_desc" -> Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("createdAt"));
            case "rating_asc" -> Sort.by(Sort.Order.asc("rating"), Sort.Order.desc("createdAt"));
            default -> Sort.by(Sort.Order.desc("createdAt"));
        };

        Pageable pageable = PageRequest.of(safePage, safeSize, sortOrder);
        Page<Review> reviews = reviewRepository.findByProductIdAndStatus(productId, ReviewStatus.APPROVED, pageable);
        Map<UUID, UserReadPort.UserSnapshot> authors = userReadPort.findByIds(
                reviews.getContent().stream().map(Review::getUserId).toList());

        return reviews.map(r -> {
            UserReadPort.UserSnapshot userSnapshot = authors.get(r.getUserId());
            String authorName = userSnapshot != null && userSnapshot.fullName() != null
                    && !userSnapshot.fullName().isBlank() ? userSnapshot.fullName() : "Verified Customer";
            String authorAvatar = userSnapshot == null ? null : userSnapshot.avatarUrl();
            return ReviewResponse.from(r, authorName, authorAvatar);
        });
    }

    @Transactional(readOnly = true)
    public ProductReviewSummaryResponse getProductReviewSummary(UUID productId) {
        if (!catalogRatingUpdater.existsById(productId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found");
        }

        var agg = reviewRepository.getApprovedAggregate(productId);
        BigDecimal avgRating = (agg != null && agg.getAvgRating() != null)
                ? BigDecimal.valueOf(agg.getAvgRating()).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2);
        long reviewCount = (agg != null && agg.getReviewCount() != null) ? agg.getReviewCount() : 0L;

        Map<Integer, Long> breakdown = new HashMap<>();
        for (int star = 1; star <= 5; star++) {
            breakdown.put(star, 0L);
        }

        var starCounts = reviewRepository.getApprovedStarBreakdown(productId);
        if (starCounts != null) {
            for (var sc : starCounts) {
                if (sc.getRating() != null && sc.getCount() != null) {
                    breakdown.put(sc.getRating(), sc.getCount());
                }
            }
        }

        return new ProductReviewSummaryResponse(productId, avgRating, reviewCount, breakdown);
    }
}
