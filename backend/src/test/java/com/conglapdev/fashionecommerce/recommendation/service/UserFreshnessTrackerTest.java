package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import com.conglapdev.fashionecommerce.recommendation.model.PreferenceSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.PricePreference;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UserFreshnessTrackerTest {
    private final RecommendationPrecomputeCoordinator coordinator = mock(RecommendationPrecomputeCoordinator.class);
    private final PreferenceSnapshotStore snapshots = mock(PreferenceSnapshotStore.class);
    private final UUID user = UUID.randomUUID();
    private Instant now = Instant.parse("2026-10-16T10:00:00Z");
    private final Clock clock = new Clock() {
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return this; }
        public Instant instant() { return now; }
    };
    private final UserFreshnessTracker tracker = new UserFreshnessTracker(coordinator, snapshots, true, 3, 60, 10, clock);
    @BeforeEach void history() {
        when(snapshots.findByUserId(user)).thenReturn(Optional.of(new PreferenceSnapshot(user, Map.of(), Map.of(),
                PricePreference.empty(), 10, now.minusSeconds(120))));
        when(coordinator.enqueue(user)).thenReturn(true);
    }
    @Test void thresholdViewsEnqueueButFewerDoNot() {
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verifyNoInteractions(coordinator);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verify(coordinator).enqueue(user);
    }
    @Test void cartTriggersButCooldownPreservesLaterSignals() {
        tracker.markDirty(user, UserEventType.ADD_TO_CART);
        tracker.onComputed(new RecommendationPrecomputeCoordinator.RecomputeResult("RECOMPUTED", user, 150, now));
        now = now.plusSeconds(30);
        tracker.markDirty(user, UserEventType.ADD_TO_WISHLIST);
        verify(coordinator).enqueue(user);
        now = now.plusSeconds(31);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verify(coordinator, times(2)).enqueue(user);
    }
    @Test void busyLockKeepsDirtyCountersForNextAttempt() {
        when(coordinator.enqueue(user)).thenReturn(false, true);
        tracker.markDirty(user, UserEventType.ADD_TO_CART);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verify(coordinator, times(2)).enqueue(user);
    }
    @Test void eventsDuringComputeRemainPendingAfterCompletionWithoutImmediateRequeue() {
        tracker.markDirty(user, UserEventType.ADD_TO_CART);
        Instant cutoff = now;
        now = now.plusSeconds(5);
        tracker.markDirty(user, UserEventType.ADD_TO_WISHLIST);
        tracker.onComputed(new RecommendationPrecomputeCoordinator.RecomputeResult("RECOMPUTED", user, 150, cutoff));
        verify(coordinator).enqueue(user);
        now = now.plusSeconds(60);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verify(coordinator, times(2)).enqueue(user);
    }
    @Test void newUserFirstTriggerIsNotDelayed() {
        when(snapshots.findByUserId(user)).thenReturn(Optional.empty());
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verify(coordinator).enqueue(user);
    }
    @Test void thinSnapshotUsesTenSecondCooldownInsteadOfSixty() {
        when(snapshots.findByUserId(user)).thenReturn(Optional.of(new PreferenceSnapshot(user, Map.of(), Map.of(),
                PricePreference.empty(), 1, now.minusSeconds(120))));
        tracker.markDirty(user, UserEventType.ADD_TO_CART);
        tracker.onComputed(new RecommendationPrecomputeCoordinator.RecomputeResult("RECOMPUTED", user, 150, now));
        now = now.plusSeconds(5);
        tracker.markDirty(user, UserEventType.ADD_TO_CART);
        verify(coordinator).enqueue(user);
        now = now.plusSeconds(6);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verify(coordinator, times(2)).enqueue(user);
    }
    @Test void disabledGuestAndSystemEventsNeverEnterFreshness() {
        new UserFreshnessTracker(coordinator, snapshots, false, 3, 60, 10, clock)
                .markDirty(user, UserEventType.ADD_TO_CART);
        tracker.markDirty(null, UserEventType.ADD_TO_CART);
        tracker.markDirty(user, UserEventType.PURCHASE);
        tracker.markDirty(user, UserEventType.REVIEW);
        verifyNoInteractions(coordinator, snapshots);
    }
    @Test void failedWorkerRestoresAcceptedSignalsForNextEligibleAttempt() {
        tracker.markDirty(user, UserEventType.ADD_TO_CART);
        tracker.onFailed(new RecommendationPrecomputeCoordinator.ComputationFailed(user));
        now = now.plusSeconds(61);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verify(coordinator, times(2)).enqueue(user);
    }
    @Test void concurrentHighValueEventsOnlyEnqueueOneComputation() throws Exception {
        try (var callers = java.util.concurrent.Executors.newFixedThreadPool(5)) {
            var futures = new ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 10; i++) futures.add(callers.submit(() -> tracker.markDirty(user, UserEventType.ADD_TO_CART)));
            for (var future : futures) future.get();
        }
        verify(coordinator).enqueue(user);
    }
    @Test void laterAdminOrBatchCompletionAlsoRefreshesTheFreshnessCooldown() {
        tracker.markDirty(user, UserEventType.ADD_TO_CART);
        tracker.onComputed(new RecommendationPrecomputeCoordinator.RecomputeResult("RECOMPUTED", user, 150, now));
        now = now.plusSeconds(70);
        tracker.onComputed(new RecommendationPrecomputeCoordinator.RecomputeResult("RECOMPUTED", user, 150, now));
        now = now.plusSeconds(10);
        tracker.markDirty(user, UserEventType.ADD_TO_WISHLIST);
        verify(coordinator).enqueue(user);
    }

    @Test void sweeperReleasesPendingHighValueWithoutAnotherEventAndDoesNotReadSnapshots() {
        tracker.markDirty(user, UserEventType.ADD_TO_CART);
        tracker.onComputed(new RecommendationPrecomputeCoordinator.RecomputeResult("RECOMPUTED", user, 150, now));
        now = now.plusSeconds(30);
        tracker.markDirty(user, UserEventType.ADD_TO_WISHLIST);
        clearInvocations(snapshots);
        now = now.plusSeconds(29); tracker.sweepPending();
        verify(coordinator).enqueue(user);
        now = now.plusSeconds(1); tracker.sweepPending(); tracker.sweepPending();
        verify(coordinator, times(2)).enqueue(user);
        verifyNoInteractions(snapshots);
    }

    @Test void sweeperRespectsThresholdDisabledAndFailedEnqueueRetry() {
        when(coordinator.enqueue(user)).thenReturn(false);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        now = now.plusSeconds(61); tracker.sweepPending();
        verifyNoInteractions(coordinator);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verify(coordinator).enqueue(user);
        when(coordinator.enqueue(user)).thenReturn(true);
        now = now.plusSeconds(61); tracker.sweepPending();
        verify(coordinator, times(2)).enqueue(user);
        var disabled = new UserFreshnessTracker(coordinator, snapshots, false, 3, 60, 10, clock);
        clearInvocations(coordinator, snapshots);
        disabled.sweepPending();
        verifyNoInteractions(coordinator, snapshots);
    }

    @Test void workerFailureSignalsAreEventuallyRetriedBySweeper() {
        tracker.markDirty(user, UserEventType.ADD_TO_CART);
        tracker.onFailed(new RecommendationPrecomputeCoordinator.ComputationFailed(user));
        now = now.plusSeconds(60);
        tracker.sweepPending();
        verify(coordinator, times(2)).enqueue(user);
    }

    @Test void pendingViewsRunAtTheComputeCooldownWithoutWaitingForAnotherIdlePeriod() {
        when(snapshots.findByUserId(user)).thenReturn(Optional.of(new PreferenceSnapshot(user, Map.of(), Map.of(),
                PricePreference.empty(), 10, now)));
        now = now.plusSeconds(30);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        verifyNoInteractions(coordinator);
        now = now.plusSeconds(30);
        tracker.sweepPending();
        verify(coordinator).enqueue(user);
    }

    @Test void successfulComputeResetsCoveredViewsInsteadOfTriggeringAnotherJob() {
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        tracker.onComputed(new RecommendationPrecomputeCoordinator.RecomputeResult("RECOMPUTED", user, 150, now));
        now = now.plusSeconds(120);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        tracker.markDirty(user, UserEventType.VIEW_PRODUCT);
        tracker.sweepPending();
        verify(coordinator).enqueue(user);
    }
}
