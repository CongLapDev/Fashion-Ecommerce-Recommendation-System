package com.conglapdev.fashionecommerce.shared.read;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderPurchaseReader {
    Optional<PurchaseOrderSnapshot> findPurchaseByOrderId(UUID orderId);

    record PurchaseOrderSnapshot(
            UUID orderId,
            UUID userId,
            String paymentMethod,
            Instant effectiveAt,
            List<PurchasedItem> items) {}

    record PurchasedItem(UUID productId, int quantity, BigDecimal unitPrice) {}
}
