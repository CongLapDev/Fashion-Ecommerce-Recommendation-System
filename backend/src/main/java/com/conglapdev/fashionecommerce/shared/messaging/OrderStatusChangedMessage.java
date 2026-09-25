package com.conglapdev.fashionecommerce.shared.messaging;

import java.time.Instant;
import java.util.UUID;

public record OrderStatusChangedMessage(
        UUID orderId,
        UUID userId,
        String email,
        String previousStatus,
        String newStatus,
        Instant timestamp
) {
    public OrderStatusChangedMessage {
        if (orderId == null || userId == null || email == null
                || previousStatus == null || newStatus == null || timestamp == null) {
            throw new IllegalArgumentException("All fields are required");
        }
    }
}
