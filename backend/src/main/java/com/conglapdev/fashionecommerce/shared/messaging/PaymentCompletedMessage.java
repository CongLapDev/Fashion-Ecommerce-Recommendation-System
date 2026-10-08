package com.conglapdev.fashionecommerce.shared.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentCompletedMessage(
        UUID paymentId,
        UUID orderId,
        UUID userId,
        String email,
        BigDecimal amount,
        String method,
        Instant timestamp,
        OrderCreatedMessage order
) {
    public PaymentCompletedMessage {
        if (paymentId == null || orderId == null || userId == null || email == null
                || amount == null || method == null || timestamp == null) {
            throw new IllegalArgumentException("All fields are required");
        }
    }
}
