package com.conglapdev.fashionecommerce.catalog.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventCatalogReader {
    Optional<EventProductSnapshot> findEventProduct(UUID productId, UUID variantId);
    List<ScoringProductSnapshot> findScoringProducts();

    record EventProductSnapshot(UUID productId, UUID categoryId, UUID brandId, BigDecimal price) {}
    record ScoringProductSnapshot(
            UUID productId,
            UUID categoryId,
            UUID brandId,
            BigDecimal price,
            BigDecimal averageRating,
            int reviewCount,
            int totalSold,
            boolean active) {}
}
