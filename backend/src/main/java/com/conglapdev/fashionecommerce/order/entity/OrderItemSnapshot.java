package com.conglapdev.fashionecommerce.order.entity;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderItemSnapshot(
        UUID variantId,
        UUID productId,
        String productName,
        String sku,
        String size,
        String color,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        UUID categoryId,
        String categoryName) {

    public OrderItemSnapshot(UUID variantId, UUID productId, String productName, String sku, String size,
            String color, String imageUrl, BigDecimal unitPrice, int quantity) {
        this(variantId, productId, productName, sku, size, color, imageUrl, unitPrice, quantity, null, null);
    }

    public OrderItemSnapshot(
            UUID variantId,
            String productName,
            String sku,
            String size,
            String color,
            String imageUrl,
            BigDecimal unitPrice,
            int quantity) {
        this(variantId, null, productName, sku, size, color, imageUrl, unitPrice, quantity);
    }

    public BigDecimal subtotal() { return unitPrice.multiply(BigDecimal.valueOf(quantity)); }
}
