package com.conglapdev.fashionecommerce.recommendation.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.recommendation.scheduler.enabled", havingValue = "true")
public class RecommendationScheduler {
    private final RecommendationPrecomputeCoordinator coordinator;
    public RecommendationScheduler(RecommendationPrecomputeCoordinator coordinator) { this.coordinator = coordinator; }

    @Scheduled(cron = "${app.recommendation.scheduler.cron:0 0 */6 * * *}", zone = "UTC")
    public void run() { coordinator.enqueueBatch(); }

    @Scheduled(fixedDelayString = "${app.recommendation.scheduler.trending-delay:PT10M}")
    public void refreshTrending() { coordinator.enqueueTrending(); }
}
