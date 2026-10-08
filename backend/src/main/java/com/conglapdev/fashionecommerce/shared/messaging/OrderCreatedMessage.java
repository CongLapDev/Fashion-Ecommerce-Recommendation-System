package com.conglapdev.fashionecommerce.shared.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderCreatedMessage(
        UUID orderId,
        UUID userId,
        String email,
        String orderNumber,
        String orderStatus,
        String paymentMethod,
        BigDecimal subtotal,
        BigDecimal shippingFee,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        List<OrderItemSummary> items,
        Instant timestamp
) {
    public OrderCreatedMessage {
        if (orderId == null || userId == null || email == null || orderNumber == null
                || orderStatus == null || paymentMethod == null || subtotal == null
                || shippingFee == null || discountAmount == null || totalAmount == null
                || items == null || timestamp == null) {
            throw new IllegalArgumentException("All fields are required");
        }
        items = List.copyOf(items);
    }

    public record OrderItemSummary(
            String productName,
            int quantity,
            BigDecimal unitPrice,
            String imageUrl,
            String size,
            String color
    ) {
        public OrderItemSummary {
            if (productName == null || productName.isBlank() || quantity <= 0 || unitPrice == null) {
                throw new IllegalArgumentException("Product name, positive quantity and unit price are required");
            }
        }
    }
}
