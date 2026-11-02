package com.conglapdev.fashionecommerce.catalog.service;

import java.math.BigDecimal;
import java.util.UUID;

public record CartVariantItem(
        UUID variantId,
        UUID productId,
        String productName,
        String productSlug,
        String sku,
        String size,
        String color,
        String imageUrl,
        BigDecimal price,
        boolean active,
        UUID categoryId,
        String categoryName) {
    public CartVariantItem(UUID variantId, UUID productId, String productName, String productSlug, String sku,
            String size, String color, String imageUrl, BigDecimal price, boolean active) {
        this(variantId, productId, productName, productSlug, sku, size, color, imageUrl, price, active, null, null);
    }
}
