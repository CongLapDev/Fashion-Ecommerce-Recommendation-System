package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader.ScoringProductSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.recommendation.model.PreferenceSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.PricePreference;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader.BehaviorEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CandidateScoringServiceTest {
    @Test void sharedContextAndStandalonePathProduceExactlyTheSameRecords() {
        UUID user = UUID.randomUUID();
        var snapshot = new PreferenceSnapshot(user, Map.of(), Map.of(), PricePreference.empty(), 0, evaluationTime);
        when(preferences.computeSnapshot(user, evaluationTime, List.of())).thenReturn(snapshot);
        when(catalog.findScoringProducts()).thenReturn(List.of(product(new UUID(0, 1), UUID.randomUUID(),
                UUID.randomUUID(), 100, 4.0, 7, 9)));
        var standalone = service.recomputeUser(user, evaluationTime);
        var shared = service.recomputeUser(user, evaluationTime, service.buildBatchContext(evaluationTime));
        assertThat(shared).containsExactlyElementsOf(standalone);
    }
    @Test void batchReadsGlobalCatalogAndEventsOnceForAllUsersAndTrending() {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        when(behavior.findUsersWithBehavior(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(first, second));
        when(preferences.computeSnapshot(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyList())).thenAnswer(invocation -> new PreferenceSnapshot(
                        invocation.getArgument(0), Map.of(), Map.of(), PricePreference.empty(), 0, invocation.getArgument(1)));
        var lock = mock(RecommendationComputeLock.class);
        when(lock.tryAcquire(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any())).thenReturn(true);
        when(lock.isOwned(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        var coordinator = new RecommendationPrecomputeCoordinator(service, lock, behavior,
                mock(com.conglapdev.fashionecommerce.shared.read.UserReadPort.class), Runnable::run,
                new io.micrometer.core.instrument.simple.SimpleMeterRegistry());
        coordinator.enqueueBatch();
        verify(catalog, times(1)).findScoringProducts();
        verify(behavior, times(1)).findAllUpTo(org.mockito.ArgumentMatchers.any());
    }
    @Test void personalSignalsUseOneHistoryReadEvenWhenLateEventsArriveDuringComputation() {
        UUID user=UUID.randomUUID(), categoryA=UUID.randomUUID(), categoryB=UUID.randomUUID();
        UUID brandA=UUID.randomUUID(), brandB=UUID.randomUUID();
        var a=product(UUID.randomUUID(),categoryA,brandA,100,0,0,0);
        var b=product(UUID.randomUUID(),categoryB,brandB,100,0,0,0);
        var original=List.of(new BehaviorEvent(UUID.randomUUID(),user,null,UserEventType.VIEW_PRODUCT,
                a.productId(),categoryA,Map.of("brandId",brandA.toString()),evaluationTime));
        var late=List.of(new BehaviorEvent(UUID.randomUUID(),user,null,UserEventType.ADD_TO_CART,
                b.productId(),categoryB,Map.of("brandId",brandB.toString()),evaluationTime));
        when(behavior.findByUserUpTo(user,evaluationTime)).thenReturn(original,late);
        when(behavior.findAllUpTo(evaluationTime)).thenReturn(original);
        when(catalog.findScoringProducts()).thenReturn(List.of(a,b));
        var realPreferences=new PreferenceComputationService(behavior,mock(PreferenceSnapshotStore.class));
        var scoring=new CandidateScoringService(realPreferences,behavior,catalog,cache,1.0);

        var result=scoring.recomputeUser(user,evaluationTime);

        assertThat(result.getFirst().productId()).isEqualTo(a.productId());
        assertThat(result.getFirst().baseScore()).isEqualByComparingTo("0.85000000");
        assertThat(result.getLast().baseScore()).isZero();
        verify(behavior,times(1)).findByUserUpTo(user,evaluationTime);
    }
    private final PreferenceComputationService preferences = mock(PreferenceComputationService.class);
    private final UserBehaviorReader behavior = mock(UserBehaviorReader.class);
    private final EventCatalogReader catalog = mock(EventCatalogReader.class);
    private final CandidateCache cache = mock(CandidateCache.class);
    private final CandidateScoringService service =
            new CandidateScoringService(preferences, behavior, catalog, cache, 1.0);
    private final Instant evaluationTime = Instant.parse("2026-10-12T12:00:00Z");

    @Test void tv14TrendingZeroPopularityTieUsesBayesianRatingBeforeUuid() {
        var low=product(new UUID(0,1),UUID.randomUUID(),UUID.randomUUID(),100,3.0,20,0);
        var high=product(new UUID(0,2),UUID.randomUUID(),UUID.randomUUID(),100,5.0,20,0);
        when(catalog.findScoringProducts()).thenReturn(List.of(low,high));
        assertThat(service.rebuildTrending(evaluationTime)).extracting(CandidateRecord::productId)
                .containsExactly(high.productId(),low.productId());
    }

    @BeforeEach
    void noGlobalBehaviorByDefault() {
        when(behavior.findAllUpTo(evaluationTime)).thenReturn(List.of());
    }

    @Test
    void combinesFiveSignalsAndPriceMultiplierThenOverwritesUserCache() {
        UUID userId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        ScoringProductSnapshot primary = product(
                UUID.fromString("00000000-0000-0000-0000-000000000001"), categoryId, brandId, 100, 4.5, 10, 0);
        ScoringProductSnapshot secondary = product(
                UUID.fromString("00000000-0000-0000-0000-000000000002"), UUID.randomUUID(), UUID.randomUUID(),
                200, 3.0, 5, 0);
        PreferenceSnapshot snapshot = new PreferenceSnapshot(userId, Map.of(categoryId, 10.0), Map.of(brandId, 5.0),
                new PricePreference(3, bd(80), bd(120), bd(100)), 2, evaluationTime);
        List<BehaviorEvent> userEvents = List.of(
                event(userId, UserEventType.ADD_TO_CART, primary.productId()),
                event(userId, UserEventType.VIEW_PRODUCT, secondary.productId()));
        when(preferences.computeSnapshot(userId, evaluationTime, userEvents)).thenReturn(snapshot);
        when(catalog.findScoringProducts()).thenReturn(List.of(primary, secondary));
        when(behavior.findByUserUpTo(userId, evaluationTime)).thenReturn(userEvents);
        when(behavior.findAllUpTo(evaluationTime)).thenReturn(userEvents);

        List<CandidateRecord> result = service.recomputeUser(userId, evaluationTime);

        assertThat(result).hasSize(2);
        assertThat(result.getFirst().productId()).isEqualTo(primary.productId());
        assertThat(result.getFirst().baseScore()).isEqualByComparingTo("1.17600000");
        assertThat(result.getFirst().schemaVersion()).isEqualTo(2);
        verify(cache).replaceUser(userId, result);
    }

    @Test
    void retainsOnlyTop150CandidatesWithDeterministicTieBreak() {
        UUID userId = UUID.randomUUID();
        PreferenceSnapshot empty = new PreferenceSnapshot(
                userId, Map.of(), Map.of(), PricePreference.empty(), 0, evaluationTime);
        List<ScoringProductSnapshot> products = new ArrayList<>();
        for (int index = 151; index >= 1; index--) {
            products.add(product(new UUID(0, index), UUID.randomUUID(), UUID.randomUUID(), 100, 0, 0, 0));
        }
        when(preferences.computeSnapshot(userId, evaluationTime, List.of())).thenReturn(empty);
        when(catalog.findScoringProducts()).thenReturn(products);
        when(behavior.findByUserUpTo(userId, evaluationTime)).thenReturn(List.of());

        List<CandidateRecord> result = service.recomputeUser(userId, evaluationTime);

        assertThat(result).hasSize(150);
        assertThat(result.getFirst().productId()).isEqualTo(new UUID(0, 1));
        assertThat(result.getLast().productId()).isEqualTo(new UUID(0, 150));
    }

    @Test
    void trendingFallsBackToTotalSoldWhenNoBehaviorExists() {
        ScoringProductSnapshot popular = product(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                100, 0, 0, 20);
        ScoringProductSnapshot other = product(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                100, 0, 0, 5);
        when(catalog.findScoringProducts()).thenReturn(List.of(other, popular));

        List<CandidateRecord> result = service.rebuildTrending(evaluationTime);

        assertThat(result).extracting(CandidateRecord::productId)
                .containsExactly(popular.productId(), other.productId());
        assertThat(result.getFirst().baseScore()).isEqualByComparingTo("1.00000000");
        verify(cache).replaceTrending(result);
    }

    private BehaviorEvent event(UUID userId, UserEventType type, UUID productId) {
        return new BehaviorEvent(UUID.randomUUID(), userId, null, type, productId, UUID.randomUUID(), Map.of(), evaluationTime);
    }

    private static ScoringProductSnapshot product(UUID id, UUID categoryId, UUID brandId, int price,
            double rating, int reviewCount, int totalSold) {
        return new ScoringProductSnapshot(id, categoryId, brandId, bd(price), bd(rating), reviewCount, totalSold, true);
    }

    private static BigDecimal bd(double value) {
        return BigDecimal.valueOf(value);
    }
}
