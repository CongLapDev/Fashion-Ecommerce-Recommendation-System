package com.conglapdev.fashionecommerce.review.dto;

import com.conglapdev.fashionecommerce.review.entity.Review;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import java.time.Instant;
import java.util.UUID;

public record AdminReviewResponse(
        UUID id,
        UUID productId,
        UUID userId,
        UUID orderItemId,
        String userEmail,
        String userFullName,
        int rating,
        String content,
        ReviewStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static AdminReviewResponse from(Review r, String email, String fullName) {
        return new AdminReviewResponse(
                r.getId(),
                r.getProductId(),
                r.getUserId(),
                r.getOrderItemId(),
                email,
                fullName,
                r.getRating(),
                r.getContent(),
                r.getStatus(),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }
}
