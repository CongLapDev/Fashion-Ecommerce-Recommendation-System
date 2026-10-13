package com.conglapdev.fashionecommerce.recommendation.service;

import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class DeferredRecommendationRefreshTrigger implements RecommendationRefreshTrigger {
    private final RecommendationPrecomputeCoordinator coordinator;
    public DeferredRecommendationRefreshTrigger(RecommendationPrecomputeCoordinator coordinator) {
        this.coordinator = coordinator;
    }
    @Override public void behaviorChanged(UUID userId) {
        coordinator.enqueue(userId);
    }
}
