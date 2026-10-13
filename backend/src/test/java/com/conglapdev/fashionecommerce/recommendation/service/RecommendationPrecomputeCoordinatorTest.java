package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

class RecommendationPrecomputeCoordinatorTest {
    private final CandidateScoringService scoring = mock(CandidateScoringService.class);
    private final RecommendationComputeLock lock = mock(RecommendationComputeLock.class);
    private final UserBehaviorReader behavior = mock(UserBehaviorReader.class);
    private final UserReadPort users = mock(UserReadPort.class);
    private final List<Runnable> queued = new ArrayList<>();
    private final RecommendationPrecomputeCoordinator coordinator = new RecommendationPrecomputeCoordinator(
            scoring, lock, behavior, users, queued::add, new SimpleMeterRegistry());

    @BeforeEach void ownsAcquiredLock() { when(lock.isOwned(any(), anyString())).thenReturn(true); }

    @Test void expiredQueuedWorkerDoesNotComputeOrDeleteAnotherOwnersLock() {
        UUID user = UUID.randomUUID();
        when(lock.tryAcquire(eq(user), anyString(), any())).thenReturn(true);
        when(lock.isOwned(eq(user), anyString())).thenReturn(false);
        coordinator.enqueue(user);
        queued.getFirst().run();
        verifyNoInteractions(scoring);
        verify(lock, never()).release(any(), any());
    }

    @Test void twoMissTriggersEnqueueOnceAndReleaseOnlyAfterCacheWrite() {
        UUID user = UUID.randomUUID();
        when(lock.tryAcquire(eq(user), anyString(), any())).thenReturn(true, false);
        when(scoring.recomputeUser(eq(user), any())).thenReturn(List.of());
        assertThat(coordinator.enqueue(user)).isTrue();
        assertThat(coordinator.enqueue(user)).isFalse();
        assertThat(queued).hasSize(1);
        verifyNoInteractions(scoring);
        queued.getFirst().run();
        var order = inOrder(scoring, lock);
        order.verify(scoring).recomputeUser(eq(user), any());
        order.verify(lock).release(eq(user), anyString());
    }

    @Test void failedWorkerLeavesLockToExpire() {
        UUID user = UUID.randomUUID();
        when(lock.tryAcquire(eq(user), anyString(), any())).thenReturn(true);
        when(scoring.recomputeUser(eq(user), any())).thenThrow(new IllegalStateException("Redis down"));
        coordinator.enqueue(user);
        queued.getFirst().run();
        verify(lock, never()).release(any(), any());
    }

    @Test void adminBusyUsesCanonical409() {
        UUID user = UUID.randomUUID();
        when(users.findById(user)).thenReturn(Optional.of(new UserReadPort.UserSnapshot("test", true)));
        assertThatThrownBy(() -> coordinator.recompute(user)).isInstanceOfSatisfying(AppException.class,
                error -> assertThat(error.code()).isEqualTo("RECOMPUTE_IN_PROGRESS"));
    }

    @Test void batchUsesOneEvaluationTimeAndSurvivesUserFailure() {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        when(behavior.findUsersWithBehavior(any())).thenReturn(List.of(first, second));
        when(lock.tryAcquire(any(), anyString(), any())).thenReturn(true);
        when(scoring.recomputeUser(eq(first), any())).thenThrow(new IllegalStateException("failed user"));
        when(scoring.recomputeUser(eq(second), any())).thenReturn(List.of());
        coordinator.enqueueBatch();
        queued.getFirst().run();
        var times = org.mockito.ArgumentCaptor.forClass(java.time.Instant.class);
        verify(scoring, times(2)).recomputeUser(any(), times.capture());
        assertThat(times.getAllValues().get(0)).isEqualTo(times.getAllValues().get(1));
        verify(scoring).rebuildTrending(times.getValue());
    }
}
