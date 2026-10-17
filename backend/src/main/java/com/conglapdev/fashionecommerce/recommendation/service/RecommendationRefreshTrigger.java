package com.conglapdev.fashionecommerce.recommendation.service;

import java.util.UUID;

public interface RecommendationRefreshTrigger {
    void behaviorChanged(UUID userId);
}
