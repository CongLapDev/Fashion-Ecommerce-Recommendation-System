package com.conglapdev.fashionecommerce.shared.messaging;

import java.time.Instant;
import java.util.UUID;

public record ReturnRequestedMessage(UUID returnId, UUID orderId, String orderNumber, Instant timestamp) {
    public ReturnRequestedMessage {
        if (returnId == null || orderId == null || orderNumber == null || orderNumber.isBlank() || timestamp == null) {
            throw new IllegalArgumentException("Return reference, order reference and timestamp are required");
        }
    }
}
