package com.conglapdev.fashionecommerce.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.catalog.service.CatalogRatingUpdater;
import com.conglapdev.fashionecommerce.review.dto.AdminReviewResponse;
import com.conglapdev.fashionecommerce.review.entity.Review;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import com.conglapdev.fashionecommerce.review.repository.ReviewRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminReviewServiceTest {

    @Mock private ReviewRepository reviewRepository;
    @Mock private CatalogRatingUpdater catalogRatingUpdater;
    @Mock private UserReadPort userReadPort;

    @InjectMocks private AdminReviewService adminReviewService;

    private UUID reviewId;
    private UUID productId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        reviewId = UUID.randomUUID();
        productId = UUID.randomUUID();
        userId = UUID.randomUUID();
    }

    @Test
    void updateStatus_approve_locksProduct_updatesAggregate() {
        Review review = new Review(userId, productId, UUID.randomUUID(), 4, "Good");
        lockedReview(review);

        ReviewRepository.RatingAggregateProjection projection = new ReviewRepository.RatingAggregateProjection() {
            @Override public Double getAvgRating() { return 4.0; }
            @Override public Long getReviewCount() { return 1L; }
        };
        when(reviewRepository.getApprovedAggregate(productId)).thenReturn(projection);
        when(userReadPort.findById(userId)).thenReturn(Optional.of(new UserReadPort.UserSnapshot("u@test.com", true, "User", null)));

        AdminReviewResponse response = adminReviewService.updateReviewStatus(reviewId, ReviewStatus.APPROVED);

        assertThat(response.status()).isEqualTo(ReviewStatus.APPROVED);
        verify(catalogRatingUpdater).lockProductForModeration(productId);
        verify(catalogRatingUpdater).updateRatingAggregate(productId, new BigDecimal("4.00"), 1);
        verify(reviewRepository).saveAndFlush(review);
    }

    @Test
    void updateStatus_reject_locksProduct_doesNotUpdateProductIfNoApproved() {
        Review review = new Review(userId, productId, UUID.randomUUID(), 1, "Bad");
        lockedReview(review);

        ReviewRepository.RatingAggregateProjection projection = new ReviewRepository.RatingAggregateProjection() {
            @Override public Double getAvgRating() { return null; }
            @Override public Long getReviewCount() { return 0L; }
        };
        when(reviewRepository.getApprovedAggregate(productId)).thenReturn(projection);
        when(userReadPort.findById(userId)).thenReturn(Optional.of(new UserReadPort.UserSnapshot("u@test.com", true, "User", null)));

        AdminReviewResponse response = adminReviewService.updateReviewStatus(reviewId, ReviewStatus.REJECTED);

        assertThat(response.status()).isEqualTo(ReviewStatus.REJECTED);
        verify(catalogRatingUpdater).lockProductForModeration(productId);
        verify(catalogRatingUpdater).updateRatingAggregate(productId, new BigDecimal("0.00"), 0);
    }

    @Test
    void updateStatus_reApproveAlreadyApproved_isIdempotent() {
        Review review = new Review(userId, productId, UUID.randomUUID(), 5, "Good");
        review.approve();
        lockedReview(review);
        when(userReadPort.findById(userId)).thenReturn(Optional.of(new UserReadPort.UserSnapshot("u@test.com", true, "User", null)));

        AdminReviewResponse response = adminReviewService.updateReviewStatus(reviewId, ReviewStatus.APPROVED);

        assertThat(response.status()).isEqualTo(ReviewStatus.APPROVED);
        verify(catalogRatingUpdater).lockProductForModeration(productId);
        verify(catalogRatingUpdater, never()).updateRatingAggregate(any(), any(), any(Integer.class));
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateStatus_fromApprovedToRejected_throws400() {
        Review review = new Review(userId, productId, UUID.randomUUID(), 5, "Good");
        review.approve();
        lockedReview(review);

        assertThatThrownBy(() -> adminReviewService.updateReviewStatus(reviewId, ReviewStatus.REJECTED))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Cannot reject an approved review");
    }

    @Test
    void updateStatus_fromRejectedToApproved_throws400() {
        Review review = new Review(userId, productId, UUID.randomUUID(), 1, "Poor");
        review.reject();
        lockedReview(review);

        assertThatThrownBy(() -> adminReviewService.updateReviewStatus(reviewId, ReviewStatus.APPROVED))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Cannot approve a rejected review");
    }

    private void lockedReview(Review review) {
        when(reviewRepository.findProductIdById(reviewId)).thenReturn(Optional.of(productId));
        when(reviewRepository.findByIdForUpdate(reviewId)).thenReturn(Optional.of(review));
    }
}
