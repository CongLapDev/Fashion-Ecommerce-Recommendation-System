package com.conglapdev.fashionecommerce.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.catalog.service.CatalogRatingUpdater;
import com.conglapdev.fashionecommerce.review.dto.CreateReviewRequest;
import com.conglapdev.fashionecommerce.review.dto.ReviewEligibilityResponse;
import com.conglapdev.fashionecommerce.review.dto.ReviewResponse;
import com.conglapdev.fashionecommerce.review.entity.Review;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import com.conglapdev.fashionecommerce.review.repository.ReviewRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import com.conglapdev.fashionecommerce.shared.read.PurchaseEligibilityReader;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock private ReviewRepository reviewRepository;
    @Mock private PurchaseEligibilityReader purchaseEligibilityReader;
    @Mock private CatalogRatingUpdater catalogRatingUpdater;
    @Mock private UserReadPort userReadPort;
    @Mock private RabbitMQProducer events;

    @InjectMocks private ReviewService reviewService;

    private UUID userId;
    private UUID productId;
    private UUID orderItemId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        productId = UUID.randomUUID();
        orderItemId = UUID.randomUUID();
    }

    @Test
    void createReview_productNotFound_throws404() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(false);

        var request = new CreateReviewRequest(productId, null, 5, "Great");
        assertThatThrownBy(() -> reviewService.createReview(userId, request))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Product not found");
    }

    @Test
    void createReview_alreadyReviewed_throws409() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(userId, productId)).thenReturn(true);

        var request = new CreateReviewRequest(productId, null, 5, "Great");
        assertThatThrownBy(() -> reviewService.createReview(userId, request))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("You have already reviewed this product");
    }

    @Test
    void createReview_withSpecificOrderItem_notEligible_throws403() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(userId, productId)).thenReturn(false);
        when(reviewRepository.existsByOrderItemId(orderItemId)).thenReturn(false);
        when(purchaseEligibilityReader.isOrderItemEligible(userId, productId, orderItemId)).thenReturn(false);

        var request = new CreateReviewRequest(productId, orderItemId, 5, "Great");
        assertThatThrownBy(() -> reviewService.createReview(userId, request))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Order item is not eligible");
    }

    @Test
    void createReview_withSpecificOrderItem_alreadyUsed_throws409() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(userId, productId)).thenReturn(false);
        when(reviewRepository.existsByOrderItemId(orderItemId)).thenReturn(true);

        var request = new CreateReviewRequest(productId, orderItemId, 5, "Great");
        assertThatThrownBy(() -> reviewService.createReview(userId, request))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("This order item has already been reviewed");
    }

    @Test
    void createReview_withoutOrderItem_noCandidates_throws403() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(userId, productId)).thenReturn(false);
        when(purchaseEligibilityReader.findEligibleOrderItemIds(userId, productId)).thenReturn(List.of());

        var request = new CreateReviewRequest(productId, null, 5, "Great");
        assertThatThrownBy(() -> reviewService.createReview(userId, request))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("You must have purchased and received this product");
    }

    @Test
    void createReview_success_resolvesCandidate_createsPending() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(userId, productId)).thenReturn(false);
        when(purchaseEligibilityReader.findEligibleOrderItemIds(userId, productId)).thenReturn(List.of(orderItemId));
        when(reviewRepository.existsByOrderItemId(orderItemId)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> {
            Review review = inv.getArgument(0);
            ReflectionTestUtils.setField(review, "id", UUID.randomUUID());
            ReflectionTestUtils.invokeMethod(review, "onCreate");
            return review;
        });
        when(userReadPort.findById(userId)).thenReturn(Optional.of(new UserReadPort.UserSnapshot("cust@test.com", true, "John Doe", "avatar.jpg")));

        var request = new CreateReviewRequest(productId, null, 5, "Great shirt");
        ReviewResponse response = reviewService.createReview(userId, request);

        assertThat(response.rating()).isEqualTo(5);
        assertThat(response.content()).isEqualTo("Great shirt");
        assertThat(response.status()).isEqualTo(ReviewStatus.PENDING);
        assertThat(response.authorName()).isEqualTo("John Doe");
        verify(events).publish(eq("review.created"), any());
    }

    @Test
    void getEligibility_alreadyReviewed_returnsIneligible() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(userId, productId)).thenReturn(true);

        ReviewEligibilityResponse eligibility = reviewService.getEligibility(userId, productId, null);
        assertThat(eligibility.eligible()).isFalse();
        assertThat(eligibility.reasonCode()).isEqualTo("ALREADY_REVIEWED");
    }

    @Test
    void getEligibility_hasDeliveredOrder_returnsEligible() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(userId, productId)).thenReturn(false);
        when(purchaseEligibilityReader.findEligibleOrderItemIds(userId, productId)).thenReturn(List.of(orderItemId));
        when(reviewRepository.existsByOrderItemId(orderItemId)).thenReturn(false);

        ReviewEligibilityResponse eligibility = reviewService.getEligibility(userId, productId, null);
        assertThat(eligibility.eligible()).isTrue();
        assertThat(eligibility.orderItemId()).isEqualTo(orderItemId);
        assertThat(eligibility.reasonCode()).isNull();
    }

    @Test
    void getEligibility_specificOrderItem_validatesAndReturnsThatItem() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(userId, productId)).thenReturn(false);
        when(purchaseEligibilityReader.isOrderItemEligible(userId, productId, orderItemId)).thenReturn(true);
        when(reviewRepository.existsByOrderItemId(orderItemId)).thenReturn(false);

        ReviewEligibilityResponse eligibility = reviewService.getEligibility(userId, productId, orderItemId);

        assertThat(eligibility.eligible()).isTrue();
        assertThat(eligibility.orderItemId()).isEqualTo(orderItemId);
    }

    @Test
    void getEligibility_specificOrderItemNotEligible_returnsStableReason() {
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(userId, productId)).thenReturn(false);
        when(purchaseEligibilityReader.isOrderItemEligible(userId, productId, orderItemId)).thenReturn(false);

        ReviewEligibilityResponse eligibility = reviewService.getEligibility(userId, productId, orderItemId);

        assertThat(eligibility.eligible()).isFalse();
        assertThat(eligibility.reasonCode()).isEqualTo("ORDER_ITEM_NOT_ELIGIBLE");
    }

    @Test
    void getProductReviews_loadsAuthorsInOneBatch() {
        UUID secondUserId = UUID.randomUUID();
        Review first = persistedReview(userId);
        Review second = persistedReview(secondUserId);
        when(catalogRatingUpdater.existsById(productId)).thenReturn(true);
        when(reviewRepository.findByProductIdAndStatus(eq(productId), eq(ReviewStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(first, second)));
        when(userReadPort.findByIds(any())).thenReturn(Map.of(
                userId, new UserReadPort.UserSnapshot("first@test.com", true, "First Customer", null),
                secondUserId, new UserReadPort.UserSnapshot("second@test.com", true, "Second Customer", "avatar.jpg")));

        var page = reviewService.getProductReviews(productId, 0, 20, "newest");

        assertThat(page.getContent()).extracting(ReviewResponse::authorName)
                .containsExactly("First Customer", "Second Customer");
        verify(userReadPort).findByIds(any());
        verify(userReadPort, never()).findById(any());
    }

    private Review persistedReview(UUID authorId) {
        Review review = new Review(authorId, productId, UUID.randomUUID(), 5, "Great");
        ReflectionTestUtils.setField(review, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(review, "status", ReviewStatus.APPROVED);
        ReflectionTestUtils.invokeMethod(review, "onCreate");
        return review;
    }
}
