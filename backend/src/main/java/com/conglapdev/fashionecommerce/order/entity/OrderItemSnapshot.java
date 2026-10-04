package com.conglapdev.fashionecommerce.order.entity;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderItemSnapshot(
        UUID variantId,
        String productName,
        String sku,
        String size,
        String color,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity) {
    public BigDecimal subtotal() { return unitPrice.multiply(BigDecimal.valueOf(quantity)); }
}
