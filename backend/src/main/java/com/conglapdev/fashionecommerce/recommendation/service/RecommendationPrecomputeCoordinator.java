package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class RecommendationPrecomputeCoordinator {
    private static final Logger log = LoggerFactory.getLogger(RecommendationPrecomputeCoordinator.class);
    private final CandidateScoringService scoring;
    private final RecommendationComputeLock lock;
    private final UserBehaviorReader behavior;
    private final UserReadPort users;
    private final Executor executor;
    private final MeterRegistry metrics;
    private final java.util.concurrent.atomic.AtomicBoolean trendingInflight = new java.util.concurrent.atomic.AtomicBoolean();
    private org.springframework.context.ApplicationEventPublisher applicationEvents = event -> {};

    @org.springframework.beans.factory.annotation.Autowired
    void setApplicationEvents(org.springframework.context.ApplicationEventPublisher publisher) {
        applicationEvents = publisher;
    }

    public RecommendationPrecomputeCoordinator(CandidateScoringService scoring, RecommendationComputeLock lock,
            UserBehaviorReader behavior, UserReadPort users,
            @Qualifier("recommendationExecutor") Executor executor, MeterRegistry metrics) {
        this.scoring = scoring; this.lock = lock; this.behavior = behavior; this.users = users;
        this.executor = executor; this.metrics = metrics;
    }

    public RecomputeResult recompute(UUID userId) {
        if (users.findById(userId).isEmpty()) {
            throw new AppException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found");
        }
        String token = UUID.randomUUID().toString();
        if (!acquire(userId, token)) {
            throw new AppException(HttpStatus.CONFLICT, "RECOMPUTE_IN_PROGRESS", "Recompute already in progress");
        }
        return computeOwned(userId, token, Instant.now());
    }

    public boolean enqueue(UUID userId) {
        String token = UUID.randomUUID().toString();
        try {
            if (!acquire(userId, token)) return false;
            Instant evaluationTime = Instant.now();
            executor.execute(() -> computeQuietly(userId, token, evaluationTime));
            return true;
        } catch (RuntimeException failure) {
            log.warn("Recommendation enqueue failed userId={}; owned lock expires automatically", userId, failure);
            metrics.counter("recommendation.precompute.failure", "stage", "enqueue").increment();
            return false;
        }
    }

    public void enqueueBatch() {
        Instant evaluationTime = Instant.now();
        executor.execute(() -> {
            final CandidateScoringService.BatchScoringContext context;
            try { context = scoring.buildBatchContext(evaluationTime); }
            catch (RuntimeException failure) {
                log.warn("Recommendation batch context failed", failure);
                metrics.counter("recommendation.precompute.failure", "stage", "batch-context").increment();
                return;
            }
            for (UUID userId : behavior.findUsersWithBehavior(evaluationTime)) {
                String token = UUID.randomUUID().toString();
                try {
                    if (acquire(userId, token)) computeQuietly(userId, token, evaluationTime, context);
                } catch (RuntimeException failure) {
                    log.warn("Recommendation batch user failed userId={}", userId, failure);
                }
            }
            try { scoring.rebuildTrending(evaluationTime, context); }
            catch (RuntimeException failure) {
                log.warn("Recommendation trending refresh failed", failure);
                metrics.counter("recommendation.precompute.failure", "stage", "trending").increment();
            }
        });
    }

    public void enqueueTrending() {
        if (!trendingInflight.compareAndSet(false, true)) return;
        Instant evaluationTime = Instant.now();
        try {
            executor.execute(() -> {
                log.debug("Recommendation trending refresh started computedAt={}", evaluationTime);
                try { scoring.rebuildTrending(evaluationTime); }
                catch (RuntimeException failure) {
                    log.warn("Recommendation trending refresh failed", failure);
                    metrics.counter("recommendation.precompute.failure", "stage", "trending").increment();
                }
                finally { trendingInflight.set(false); }
            });
        } catch (RuntimeException failure) {
            trendingInflight.set(false);
            log.warn("Recommendation trending enqueue failed", failure);
        }
    }

    private boolean acquire(UUID userId, String token) {
        try {
            boolean acquired = lock.tryAcquire(userId, token, Duration.ofSeconds(60));
            if (!acquired) metrics.counter("recommendation.precompute.skipped").increment();
            return acquired;
        }
        catch (RuntimeException failure) {
            log.warn("Recommendation lock acquire failed userId={}", userId, failure);
            throw new AppException(HttpStatus.SERVICE_UNAVAILABLE, "RECOMPUTE_UNAVAILABLE", "Compute lock unavailable");
        }
    }

    private void computeQuietly(UUID userId, String token, Instant evaluationTime) {
        computeQuietly(userId, token, evaluationTime, null);
    }

    private void computeQuietly(UUID userId, String token, Instant evaluationTime,
            CandidateScoringService.BatchScoringContext context) {
        try {
            if (!lock.isOwned(userId, token)) {
                log.warn("Recommendation queued worker lost lock before execution userId={}", userId);
                publishQuietly(new ComputationFailed(userId));
                return;
            }
            computeOwned(userId, token, evaluationTime, context);
        }
        catch (RuntimeException failure) {
            log.warn("Recommendation worker failed userId={}; lock expires automatically", userId, failure);
            publishQuietly(new ComputationFailed(userId));
        }
    }

    private RecomputeResult computeOwned(UUID userId, String token, Instant evaluationTime) {
        return computeOwned(userId, token, evaluationTime, null);
    }

    private RecomputeResult computeOwned(UUID userId, String token, Instant evaluationTime,
            CandidateScoringService.BatchScoringContext context) {
        // Snapshot commits inside the scoring path before Redis projection is written.
        final int candidateCount;
        try {
            candidateCount = (context == null ? scoring.recomputeUser(userId, evaluationTime)
                    : scoring.recomputeUser(userId, evaluationTime, context)).size();
        } catch (RuntimeException failure) {
            metrics.counter("recommendation.precompute.failure", "stage", "compute").increment();
            publishQuietly(new ComputationFailed(userId));
            throw failure; // A failed worker leaves the lock for TTL recovery.
        }
        try {
            boolean released = lock.release(userId, token);
            if (!released) log.warn("Recommendation lock owner changed userId={}", userId);
        } catch (RuntimeException failure) {
            log.warn("Recommendation lock release failed userId={}", userId, failure);
        }
        metrics.counter("recommendation.precompute.success").increment();
        log.info("Recommendation recomputed userId={} candidateCount={} computedAt={}", userId, candidateCount, evaluationTime);
        var result = new RecomputeResult("RECOMPUTED", userId, candidateCount, evaluationTime);
        publishQuietly(result);
        return result;
    }

    private void publishQuietly(Object event) {
        try { applicationEvents.publishEvent(event); }
        catch (RuntimeException failure) { log.warn("Recommendation freshness notification failed", failure); }
    }

    public record ComputationFailed(UUID userId) {}
    public record RecomputeResult(String status, UUID userId, int candidateCount, Instant computedAt) {}
}
