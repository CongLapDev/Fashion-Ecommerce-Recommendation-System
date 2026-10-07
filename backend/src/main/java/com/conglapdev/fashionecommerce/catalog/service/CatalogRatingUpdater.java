package com.conglapdev.fashionecommerce.catalog.service;

import java.math.BigDecimal;
import java.util.UUID;

public interface CatalogRatingUpdater {

    boolean existsById(UUID productId);

    void lockProductForModeration(UUID productId);

    void updateRatingAggregate(UUID productId, BigDecimal avgRating, int reviewCount);
}
