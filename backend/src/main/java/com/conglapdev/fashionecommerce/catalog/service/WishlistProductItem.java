package com.conglapdev.fashionecommerce.catalog.service;

import java.math.BigDecimal;
import java.util.UUID;

public record WishlistProductItem(
        UUID productId,
        String productName,
        String slug,
        String imageUrl,
        BigDecimal minPrice,
        boolean active) {
}
