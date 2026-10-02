package com.conglapdev.fashionecommerce.catalog.service;

import java.math.BigDecimal;
import java.util.UUID;

public record PromotionCatalogItem(
        UUID variantId,
        UUID categoryId,
        BigDecimal price,
        boolean available) {
}
