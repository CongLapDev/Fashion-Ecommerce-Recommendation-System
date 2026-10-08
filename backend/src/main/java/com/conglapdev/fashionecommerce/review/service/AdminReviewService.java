package com.conglapdev.fashionecommerce.review.service;

import com.conglapdev.fashionecommerce.catalog.service.CatalogRatingUpdater;
import com.conglapdev.fashionecommerce.review.dto.AdminReviewResponse;
import com.conglapdev.fashionecommerce.review.entity.Review;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import com.conglapdev.fashionecommerce.review.repository.ReviewRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
public class AdminReviewService {

    private final ReviewRepository reviewRepository;
    private final CatalogRatingUpdater catalogRatingUpdater;
    private final UserReadPort userReadPort;

    public AdminReviewService(
            ReviewRepository reviewRepository,
            CatalogRatingUpdater catalogRatingUpdater,
            UserReadPort userReadPort) {
        this.reviewRepository = reviewRepository;
        this.catalogRatingUpdater = catalogRatingUpdater;
        this.userReadPort = userReadPort;
    }

    @Transactional(readOnly = true)
    public Page<AdminReviewResponse> getReviews(ReviewStatus status, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Order.desc("createdAt")));

        Page<Review> reviews = (status != null)
                ? reviewRepository.findByStatus(status, pageable)
                : reviewRepository.findAll(pageable);
        Map<UUID, UserReadPort.UserSnapshot> users = userReadPort.findByIds(
                reviews.getContent().stream().map(Review::getUserId).toList());

        return reviews.map(r -> {
            UserReadPort.UserSnapshot user = users.get(r.getUserId());
            String email = user == null ? "unknown@example.com" : user.email();
            String fullName = user == null || user.fullName() == null ? "Customer" : user.fullName();
            return AdminReviewResponse.from(r, email, fullName);
        });
    }

    public AdminReviewResponse updateReviewStatus(UUID reviewId, ReviewStatus newStatus) {
        if (newStatus == null || newStatus == ReviewStatus.PENDING) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_STATUS_TRANSITION",
                    "Status must be either APPROVED or REJECTED");
        }

        UUID productId = reviewRepository.findProductIdById(reviewId).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found"));

        // Keep a stable lock order for every moderation: Product, then Review.
        catalogRatingUpdater.lockProductForModeration(productId);
        Review review = reviewRepository.findByIdForUpdate(reviewId).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND", "Review not found"));

        boolean statusChanged;
        if (newStatus == ReviewStatus.APPROVED) {
            statusChanged = review.approve();
        } else {
            statusChanged = review.reject();
        }

        if (statusChanged) {
            reviewRepository.saveAndFlush(review);

            // Recompute approved aggregate
            var agg = reviewRepository.getApprovedAggregate(review.getProductId());
            BigDecimal avgRating = (agg != null && agg.getAvgRating() != null)
                    ? BigDecimal.valueOf(agg.getAvgRating()).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2);
            int reviewCount = (agg != null && agg.getReviewCount() != null)
                    ? agg.getReviewCount().intValue()
                    : 0;

            catalogRatingUpdater.updateRatingAggregate(review.getProductId(), avgRating, reviewCount);
        }

        var user = userReadPort.findById(review.getUserId());
        String email = user.map(UserReadPort.UserSnapshot::email).orElse("unknown@example.com");
        String fullName = user.map(UserReadPort.UserSnapshot::fullName).orElse("Customer");
        return AdminReviewResponse.from(review, email, fullName);
    }
}
