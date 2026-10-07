package com.conglapdev.fashionecommerce.review.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReviewStateMachineTest {

    @Test
    void newReview_isPending() {
        Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 5, "Great product!");
        assertThat(review.getStatus()).isEqualTo(ReviewStatus.PENDING);
    }

    @Test
    void pendingToApproved_succeeds() {
        Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 4, "Nice");
        boolean changed = review.approve();

        assertThat(changed).isTrue();
        assertThat(review.getStatus()).isEqualTo(ReviewStatus.APPROVED);
    }

    @Test
    void pendingToRejected_succeeds() {
        Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1, "Spam");
        boolean changed = review.reject();

        assertThat(changed).isTrue();
        assertThat(review.getStatus()).isEqualTo(ReviewStatus.REJECTED);
    }

    @Test
    void approveAlreadyApproved_isIdempotent() {
        Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 5, "Great");
        review.approve();

        boolean changedAgain = review.approve();
        assertThat(changedAgain).isFalse();
        assertThat(review.getStatus()).isEqualTo(ReviewStatus.APPROVED);
    }

    @Test
    void rejectAlreadyRejected_isIdempotent() {
        Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 2, "Poor");
        review.reject();

        boolean changedAgain = review.reject();
        assertThat(changedAgain).isFalse();
        assertThat(review.getStatus()).isEqualTo(ReviewStatus.REJECTED);
    }

    @Test
    void approvedToRejected_isForbidden() {
        Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 5, "Great");
        review.approve();

        assertThatThrownBy(review::reject)
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Cannot reject an approved review");
    }

    @Test
    void rejectedToApproved_isForbidden() {
        Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1, "Bad");
        review.reject();

        assertThatThrownBy(review::approve)
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Cannot approve a rejected review");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 6, 10})
    void invalidRating_throwsException(int rating) {
        assertThatThrownBy(() -> new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), rating, "Text"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Rating must be between 1 and 5");
    }

    @Test
    void content_isTrimmed() {
        Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 5, "   Clean text   ");
        assertThat(review.getContent()).isEqualTo("Clean text");
    }
}
