package com.conglapdev.fashionecommerce.wishlist.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record WishlistItemResponse(
        UUID id,
        UUID productId,
        String productName,
        String slug,
        String imageUrl,
        BigDecimal minPrice,
        Instant addedAt) {
}
