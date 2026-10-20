package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;

@Component
public class UserFreshnessTracker {
    private final RecommendationPrecomputeCoordinator coordinator;
    private final PreferenceSnapshotStore snapshots;
    private final boolean enabled;
    private final int viewThreshold;
    private final long cooldownSeconds, newUserCooldownSeconds;
    private final Clock clock;
    private final ConcurrentHashMap<UUID, DirtyState> states = new ConcurrentHashMap<>();

    @Autowired
    public UserFreshnessTracker(RecommendationPrecomputeCoordinator coordinator, PreferenceSnapshotStore snapshots,
            @Value("${app.recommendation.freshness.enabled:false}") boolean enabled,
            @Value("${app.recommendation.freshness.view-threshold:3}") int threshold,
            @Value("${app.recommendation.freshness.cooldown-seconds:60}") long cooldown,
            @Value("${app.recommendation.freshness.new-user-cooldown-seconds:10}") long newUserCooldown) {
        this(coordinator, snapshots, enabled, threshold, cooldown, newUserCooldown, Clock.systemUTC());
    }

    UserFreshnessTracker(RecommendationPrecomputeCoordinator coordinator, PreferenceSnapshotStore snapshots,
            boolean enabled, int viewThreshold, long cooldownSeconds, long newUserCooldownSeconds, Clock clock) {
        if (viewThreshold < 1 || cooldownSeconds < 0 || newUserCooldownSeconds < 0)
            throw new IllegalArgumentException("Invalid freshness configuration");
        this.coordinator = coordinator; this.snapshots = snapshots; this.enabled = enabled;
        this.viewThreshold = viewThreshold; this.cooldownSeconds = cooldownSeconds;
        this.newUserCooldownSeconds = newUserCooldownSeconds; this.clock = clock;
    }

    public void markDirty(UUID userId, UserEventType eventType) {
        if (!enabled || userId == null || (eventType != UserEventType.VIEW_PRODUCT
                && eventType != UserEventType.ADD_TO_CART && eventType != UserEventType.ADD_TO_WISHLIST)) return;
        DirtyState state = states.computeIfAbsent(userId, this::initialState);
        synchronized (state) {
            if (eventType == UserEventType.VIEW_PRODUCT) state.pendingViewCount++;
            else state.pendingHighValueCount++;
            state.lastDirtyAt = clock.instant();
            if (state.computing || !eligible(state)) return;
            enqueue(state);
        }
    }

    @Scheduled(fixedDelay = 60000)
    public void sweepPending() {
        if (!enabled) return;
        for (DirtyState state : states.values()) {
            synchronized (state) {
                if (state.computing || (state.pendingViewCount < viewThreshold && state.pendingHighValueCount == 0)) continue;
                long seconds = state.newUser ? newUserCooldownSeconds : cooldownSeconds;
                if (state.lastDirtyAt != null && clock.instant().isBefore(state.lastDirtyAt.plusSeconds(seconds))) continue;
                if (!eligible(state)) continue;
                try { enqueue(state); }
                catch (RuntimeException failure) {
                    org.slf4j.LoggerFactory.getLogger(UserFreshnessTracker.class)
                            .warn("Pending recommendation refresh failed userId={}", state.userId, failure);
                }
            }
        }
    }

    // Called only while holding the corresponding state monitor (event path and sweeper).
    private void enqueue(DirtyState state) {
        int views = state.pendingViewCount, highValue = state.pendingHighValueCount;
        state.computing = true;
        boolean accepted;
        try { accepted = coordinator.enqueue(state.userId); }
        catch (RuntimeException failure) { state.computing = false; throw failure; }
        if (!accepted) { state.computing = false; return; }
        state.pendingViewCount -= views; state.pendingHighValueCount -= highValue;
        state.inflightViews = views; state.inflightHighValue = highValue;
        state.lastRequestedAt = clock.instant();
    }

    private boolean eligible(DirtyState state) {
        Instant previous = state.lastRequestedAt != null ? state.lastRequestedAt : state.lastComputedAt;
        if (state.lastComputedAt != null && (previous == null || state.lastComputedAt.isAfter(previous)))
            previous = state.lastComputedAt;
        if (previous == null) return true;
        long seconds = state.newUser ? newUserCooldownSeconds : cooldownSeconds;
        return !clock.instant().isBefore(previous.plusSeconds(seconds))
                && (state.pendingHighValueCount > 0 || state.pendingViewCount >= viewThreshold);
    }

    private DirtyState initialState(UUID userId) {
        DirtyState state = new DirtyState(userId);
        snapshots.findByUserId(userId).ifPresent(snapshot -> {
            state.lastComputedAt = snapshot.lastComputedAt();
            state.newUser = snapshot.interactionCount() < viewThreshold;
        });
        return state;
    }

    @EventListener
    public void onComputed(RecommendationPrecomputeCoordinator.RecomputeResult result) {
        DirtyState state = states.get(result.userId());
        if (state == null) return;
        synchronized (state) {
            state.lastComputedAt = result.computedAt();
            if (state.lastDirtyAt != null && !state.lastDirtyAt.isAfter(result.computedAt())) {
                state.pendingViewCount = 0; state.pendingHighValueCount = 0;
            }
            state.computing = false; state.inflightViews = 0; state.inflightHighValue = 0;
            state.newUser = snapshots.findByUserId(result.userId())
                    .map(snapshot -> snapshot.interactionCount() < viewThreshold).orElse(true);
        }
    }

    @EventListener
    public void onFailed(RecommendationPrecomputeCoordinator.ComputationFailed failure) {
        DirtyState state = states.get(failure.userId());
        if (state == null) return;
        synchronized (state) {
            state.pendingViewCount += state.inflightViews;
            state.pendingHighValueCount += state.inflightHighValue;
            state.inflightViews = 0; state.inflightHighValue = 0; state.computing = false;
        }
    }

    private static final class DirtyState {
        private final UUID userId;
        private DirtyState(UUID userId) { this.userId = userId; }
        private int pendingViewCount, pendingHighValueCount, inflightViews, inflightHighValue;
        private Instant lastComputedAt, lastRequestedAt, lastDirtyAt;
        private boolean newUser = true, computing;
    }
}
