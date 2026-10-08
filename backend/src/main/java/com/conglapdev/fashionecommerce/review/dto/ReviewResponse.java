package com.conglapdev.fashionecommerce.review.dto;

import com.conglapdev.fashionecommerce.review.entity.Review;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import java.time.Instant;
import java.util.UUID;

public record ReviewResponse(
        UUID id,
        UUID productId,
        String authorName,
        String authorAvatar,
        int rating,
        String content,
        ReviewStatus status,
        Instant createdAt
) {
    public static ReviewResponse from(Review r, String authorName, String authorAvatar) {
        return new ReviewResponse(
                r.getId(),
                r.getProductId(),
                authorName,
                authorAvatar,
                r.getRating(),
                r.getContent(),
                r.getStatus(),
                r.getCreatedAt()
        );
    }
}
