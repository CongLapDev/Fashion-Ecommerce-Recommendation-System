package com.conglapdev.fashionecommerce.catalog.service;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface EventCatalogReader {
    Optional<EventProductSnapshot> findEventProduct(UUID productId, UUID variantId);

    record EventProductSnapshot(UUID productId, UUID categoryId, UUID brandId, BigDecimal price) {}
}
