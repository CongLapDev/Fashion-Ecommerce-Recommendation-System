package com.conglapdev.fashionecommerce.catalog.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventCatalogReader {
    Optional<EventProductSnapshot> findEventProduct(UUID productId, UUID variantId);
    java.util.Map<UUID, EventProductSnapshot> findEventProducts(java.util.Collection<UUID> productIds);
    java.util.Map<UUID, EventProductSnapshot> findVariantProducts(java.util.Collection<UUID> variantIds);
    List<ScoringProductSnapshot> findScoringProducts();
    List<ScoringProductSnapshot> findBootstrapTrendingProducts();
    List<ScoringProductSnapshot> findContextCandidates(UUID categoryId, UUID brandId, int limit);
    java.util.Set<UUID> findActiveProductIds(java.util.Collection<UUID> productIds);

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
