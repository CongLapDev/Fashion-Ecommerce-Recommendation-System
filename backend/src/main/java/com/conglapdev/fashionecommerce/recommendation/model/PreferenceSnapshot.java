package com.conglapdev.fashionecommerce.recommendation.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record PreferenceSnapshot(
        UUID userId,
        Map<UUID, Double> categoryScores,
        Map<UUID, Double> brandScores,
        PricePreference pricePreference,
        long interactionCount,
        Instant lastComputedAt) {

    public PreferenceSnapshot {
        categoryScores = Map.copyOf(categoryScores);
        brandScores = Map.copyOf(brandScores);
    }
}
