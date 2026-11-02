package com.conglapdev.fashionecommerce.shared.messaging;

import java.time.Instant;
import java.util.UUID;

/** eventId identifies one threshold transition and stays unchanged on redelivery. */
public record LowStockAlertMessage(UUID eventId, UUID variantId, int availableQuantity, int reorderThreshold, Instant timestamp) {
    public LowStockAlertMessage {
        if (eventId == null || variantId == null || timestamp == null || availableQuantity < 0 || reorderThreshold < 0
                || availableQuantity > reorderThreshold) throw new IllegalArgumentException("Invalid low stock transition");
    }
}
