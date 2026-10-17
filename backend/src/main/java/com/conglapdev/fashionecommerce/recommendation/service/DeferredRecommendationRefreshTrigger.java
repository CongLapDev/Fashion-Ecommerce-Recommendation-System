package com.conglapdev.fashionecommerce.recommendation.service;

import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class DeferredRecommendationRefreshTrigger implements RecommendationRefreshTrigger {
    private final RecommendationPrecomputeCoordinator coordinator;
    private final UserFreshnessTracker freshness;
    public DeferredRecommendationRefreshTrigger(RecommendationPrecomputeCoordinator coordinator, UserFreshnessTracker freshness) {
        this.coordinator = coordinator;
        this.freshness = freshness;
    }
    @Override public void behaviorChanged(UUID userId) {
        coordinator.enqueue(userId);
    }
    public void behaviorChanged(UUID userId, com.conglapdev.fashionecommerce.user.entity.UserEventType type) {
        freshness.markDirty(userId, type);
    }
}
