package com.conglapdev.fashionecommerce.cart.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record CartItemResponse(
        UUID id,
        UUID variantId,
        UUID productId,
        String productName,
        String productSlug,
        String sku,
        String size,
        String color,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        int availableQuantity,
        BigDecimal lineTotal,
        boolean available) {
}
