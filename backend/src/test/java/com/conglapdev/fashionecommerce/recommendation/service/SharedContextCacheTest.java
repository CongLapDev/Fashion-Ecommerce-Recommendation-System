package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SharedContextCacheTest {
    private final CandidateScoringService scoring = mock(CandidateScoringService.class);
    private final RecommendationComputeLock lock = mock(RecommendationComputeLock.class);
    private final UserBehaviorReader behavior = mock(UserBehaviorReader.class);
    private final UserReadPort users = mock(UserReadPort.class);
    private final Clock clock = mock(Clock.class);
    private final Queue<Runnable> tasks = new ArrayDeque<>();
    private final Instant start = Instant.parse("2026-11-08T00:00:00Z");
    private final CandidateScoringService.BatchScoringContext first = context();
    private final CandidateScoringService.BatchScoringContext second = context();
    private final RecommendationPrecomputeCoordinator subject = coordinator(tasks::add);

    private static CandidateScoringService.BatchScoringContext context() {
        return new CandidateScoringService.BatchScoringContext(List.of(), Map.of(), 0, 0);
    }

    private RecommendationPrecomputeCoordinator coordinator(Executor executor) {
        return new RecommendationPrecomputeCoordinator(scoring, lock, behavior, users,
                executor, new SimpleMeterRegistry(), clock);
    }

    @BeforeEach void setup() {
        when(clock.instant()).thenReturn(start);
        when(lock.tryAcquire(any(), anyString(), any())).thenReturn(true);
        when(lock.isOwned(any(), anyString())).thenReturn(true);
        when(scoring.buildBatchContext(any())).thenReturn(first, second);
        when(scoring.recomputeUser(any(), any(), any())).thenReturn(List.of());
    }

    private UUID runJob() {
        UUID user = UUID.randomUUID();
        assertThat(subject.enqueue(user)).isTrue();
        tasks.remove().run();
        return user;
    }

    @Test void reusesContextUntilExactFiveMinuteExpiry() {
        UUID a = runJob();
        when(clock.instant()).thenReturn(start.plusSeconds(299));
        UUID b = runJob();
        verify(scoring, times(1)).buildBatchContext(any());
        verify(scoring).recomputeUser(eq(a), any(), same(first));
        verify(scoring).recomputeUser(eq(b), any(), same(first));
        when(clock.instant()).thenReturn(start.plusSeconds(300));
        UUID c = runJob();
        verify(scoring, times(2)).buildBatchContext(any());
        verify(scoring).recomputeUser(eq(c), any(), same(second));
    }

    @Test void batchBuildsIndependentlyWithoutReplacingSharedContext() {
        runJob();
        UUID batchUser = UUID.randomUUID();
        when(behavior.findUsersWithBehavior(any())).thenReturn(List.of(batchUser));
        subject.enqueueBatch();
        tasks.remove().run();
        UUID afterBatch = runJob();
        verify(scoring, times(2)).buildBatchContext(any());
        verify(scoring).recomputeUser(eq(batchUser), any(), same(second));
        verify(scoring).rebuildTrending(any(), same(second));
        verify(scoring).recomputeUser(eq(afterBatch), any(), same(first));
    }

    @Test void adminReusesTheIndividualJobContext() {
        runJob();
        UUID adminTarget = UUID.randomUUID();
        when(users.findById(adminTarget)).thenReturn(Optional.of(new UserReadPort.UserSnapshot("test", true)));
        subject.recompute(adminTarget);
        verify(scoring, times(1)).buildBatchContext(any());
        verify(scoring).recomputeUser(eq(adminTarget), any(), same(first));
    }

    @Test void failedConstructionCanBeRetriedByAnotherJob() {
        when(scoring.buildBatchContext(any())).thenThrow(new IllegalStateException("unavailable")).thenReturn(second);
        UUID failed = runJob();
        UUID recovered = runJob();
        verify(lock, never()).release(eq(failed), anyString());
        verify(scoring).recomputeUser(eq(recovered), any(), same(second));
        verify(scoring, times(2)).buildBatchContext(any());
    }

    @Test void expiredContextIsNotServedWhenItsReplacementFails() {
        runJob();
        when(clock.instant()).thenReturn(start.plusSeconds(300));
        when(scoring.buildBatchContext(any())).thenThrow(new IllegalStateException("unavailable")).thenReturn(second);
        UUID failed = runJob();
        verify(scoring, never()).recomputeUser(eq(failed), any(), any());
        when(clock.instant()).thenReturn(start.plusSeconds(301));
        UUID recovered = runJob();
        verify(scoring).recomputeUser(eq(recovered), any(), same(second));
        verify(scoring, times(3)).buildBatchContext(any());
    }

    @Test void simultaneousJobsCoalesceBuildAndLeaveFollowerWorkerAvailable() throws Exception {
        CountDownLatch building = new CountDownLatch(1), releaseBuild = new CountDownLatch(1);
        CountDownLatch finished = new CountDownLatch(2);
        when(scoring.buildBatchContext(any())).thenAnswer(invocation -> {
            building.countDown();
            if (!releaseBuild.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("test timeout");
            return first;
        });
        when(lock.release(any(), anyString())).thenAnswer(invocation -> { finished.countDown(); return true; });
        try (var workers = Executors.newFixedThreadPool(2)) {
            var concurrent = coordinator(workers);
            try {
                concurrent.enqueue(UUID.randomUUID());
                assertThat(building.await(2, TimeUnit.SECONDS)).isTrue();
                concurrent.enqueue(UUID.randomUUID());
                assertThat(workers.submit(() -> "worker available").get(2, TimeUnit.SECONDS)).isEqualTo("worker available");
            } finally { releaseBuild.countDown(); }
            assertThat(finished.await(2, TimeUnit.SECONDS)).isTrue();
        }
        verify(scoring, times(1)).buildBatchContext(any());
        verify(scoring, times(2)).recomputeUser(any(), any(), same(first));
    }
}
