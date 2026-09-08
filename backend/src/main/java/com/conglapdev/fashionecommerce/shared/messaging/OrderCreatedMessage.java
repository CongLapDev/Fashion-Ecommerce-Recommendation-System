package com.conglapdev.fashionecommerce.shared.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderCreatedMessage(
        UUID orderId,
        UUID userId,
        String email,
        BigDecimal totalAmount,
        Instant timestamp
) {
    public OrderCreatedMessage {
        if (orderId == null || userId == null || email == null || totalAmount == null || timestamp == null) {
            throw new IllegalArgumentException("All fields are required");
        }
    }
}
