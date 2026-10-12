package com.conglapdev.fashionecommerce.recommendation.service;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class DeferredRecommendationRefreshTrigger implements RecommendationRefreshTrigger {
    private static final Logger log = LoggerFactory.getLogger(DeferredRecommendationRefreshTrigger.class);
    @Override public void behaviorChanged(UUID userId) {
        log.debug("Recommendation refresh hook reached for userId={}; engine is outside Phase 10B", userId);
    }
}
