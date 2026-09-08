package com.conglapdev.fashionecommerce.shared.messaging;

import java.time.Instant;
import java.util.UUID;

public record ReviewCreatedMessage(
        UUID reviewId,
        UUID productId,
        UUID userId,
        String email,
        int rating,
        Instant timestamp
) {
    public ReviewCreatedMessage {
        if (reviewId == null || productId == null || userId == null || email == null || timestamp == null) {
            throw new IllegalArgumentException("All fields are required");
        }
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("rating must be between 1 and 5");
        }
    }
}
