package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.shared.read.InventoryAvailabilityReader;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecommendationServingServiceTest {
    @Test void missingCategoryEntersPoolWithoutChangingExistingScoresOrCache() {
        UUID original = UUID.randomUUID(), context = UUID.randomUUID(), category = UUID.randomUUID(), brand = UUID.randomUUID();
        seedCandidate(original, UUID.randomUUID(), UUID.randomUUID());
        var initial = cache.readTrending().getFirst();
        var originalPool = java.util.stream.IntStream.range(0, 12).mapToObj(i ->
                new com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord(
                        i == 0 ? original : UUID.randomUUID(), initial.baseScore(), initial.categoryId(), initial.brandId(),
                        initial.price(), initial.computedAt(), initial.schemaVersion(), initial.ratingScore())).toList();
        when(cache.readTrending()).thenReturn(originalPool);
        var additions = java.util.stream.IntStream.range(0, 8).mapToObj(i ->
                new EventCatalogReader.ScoringProductSnapshot(UUID.randomUUID(), category, brand,
                        BigDecimal.TEN, new BigDecimal("4"), 5, 100, true)).toList();
        when(catalog.findEventProduct(context, null)).thenReturn(java.util.Optional.of(
                new EventCatalogReader.EventProductSnapshot(context, category, brand, BigDecimal.TEN)));
        when(catalog.findContextCandidates(category, brand, 40)).thenReturn(additions);
        var ids = new java.util.HashSet<UUID>();
        originalPool.forEach(candidate -> ids.add(candidate.productId()));
        additions.forEach(product -> ids.add(product.productId()));
        when(catalog.findActiveProductIds(any())).thenReturn(ids);
        when(inventory.findAvailableProductIds(any())).thenReturn(ids);

        var items = service.recommend(null, null, context, context, 12).recommendations();

        assertThat(items).hasSize(12);
        assertThat(items.stream().filter(item -> additions.stream().anyMatch(p -> p.productId().equals(item.productId()))).count())
                .isGreaterThanOrEqualTo(4);
        assertThat(items.getFirst().productId()).isIn(additions.stream().map(EventCatalogReader.ScoringProductSnapshot::productId).toList());
        assertThat(items).filteredOn(item -> item.productId().equals(original))
                .allSatisfy(item -> assertThat(item.baseScore()).isEqualByComparingTo("0.8"));
        verify(cache, never()).replaceTrending(any());
        verify(catalog, times(1)).findContextCandidates(category, brand, 40);
        verify(catalog, times(1)).findEventProduct(context, null);
        verify(catalog, never()).findScoringProducts();
        verifyNoInteractions(sessions);
    }

    @Test void contextDuplicatesKeepOriginalRecordAndAllSupplementsPassBulkFilters() {
        UUID original = UUID.randomUUID(), context = UUID.randomUUID(), user = UUID.randomUUID();
        UUID category = UUID.randomUUID(), brand = UUID.randomUUID();
        UUID purchased = UUID.randomUUID(), outOfStock = UUID.randomUUID(), inactive = UUID.randomUUID();
        seedCandidate(original, category, brand);
        when(catalog.findEventProduct(context, null)).thenReturn(java.util.Optional.of(
                new EventCatalogReader.EventProductSnapshot(context, category, brand, BigDecimal.TEN)));
        when(catalog.findContextCandidates(category, brand, 40)).thenReturn(
                List.of(original, context, purchased, outOfStock, inactive).stream().map(id ->
                        new EventCatalogReader.ScoringProductSnapshot(id, category, brand, BigDecimal.TEN,
                                BigDecimal.ZERO, 0, 100, true)).toList());
        when(catalog.findActiveProductIds(any())).thenReturn(Set.of(original, context, purchased, outOfStock));
        when(inventory.findAvailableProductIds(any())).thenReturn(Set.of(original, context, purchased, inactive));
        when(behavior.findPurchasedProductIds(user)).thenReturn(Set.of(purchased));

        var items = service.recommend(user, null, context, context, 12).recommendations();

        assertThat(items).hasSize(1);
        assertThat(items.getFirst().productId()).isEqualTo(original);
        assertThat(items.getFirst().baseScore()).isEqualByComparingTo("0.8");
        verify(inventory, times(1)).findAvailableProductIds(argThat(ids -> ids.size() == 5));
        verify(catalog, times(1)).findActiveProductIds(argThat(ids -> ids.size() == 5));
    }

    @Test void failedOrEmptySupplementLookupKeepsOriginalPool() {
        UUID original = UUID.randomUUID(), context = UUID.randomUUID(), category = UUID.randomUUID(), brand = UUID.randomUUID();
        seedCandidate(original, category, brand);
        when(catalog.findEventProduct(context, null)).thenReturn(java.util.Optional.of(
                new EventCatalogReader.EventProductSnapshot(context, category, brand, BigDecimal.TEN)));
        when(catalog.findContextCandidates(category, brand, 40)).thenThrow(new IllegalStateException("lookup unavailable"));
        assertThat(service.recommend(null, null, null, context, 12).recommendations())
                .extracting(RecommendationServingService.RecommendationItem::productId).containsExactly(original);
        doReturn(List.of()).when(catalog).findContextCandidates(category, brand, 40);
        assertThat(service.recommend(null, null, null, context, 12).recommendations())
                .extracting(RecommendationServingService.RecommendationItem::productId).containsExactly(original);
    }

    @Test void homeDoesNotPerformContextLookup() {
        UUID original = UUID.randomUUID();
        seedCandidate(original, UUID.randomUUID(), UUID.randomUUID());
        service.recommend(null, null, null, 12);
        verify(catalog, never()).findContextCandidates(any(), any(), anyInt());
        verify(catalog, never()).findEventProduct(any(), any());
    }

    @Test void zeroSoldSupplementsRemainZeroRatherThanReceivingAnArtificialFloor() {
        UUID original = UUID.randomUUID(), context = UUID.randomUUID(), added = UUID.randomUUID();
        UUID category = UUID.randomUUID(), brand = UUID.randomUUID();
        seedCandidate(original, category, brand);
        when(catalog.findEventProduct(context, null)).thenReturn(java.util.Optional.of(
                new EventCatalogReader.EventProductSnapshot(context, category, brand, BigDecimal.TEN)));
        when(catalog.findContextCandidates(category, brand, 40)).thenReturn(List.of(
                new EventCatalogReader.ScoringProductSnapshot(added, category, brand, BigDecimal.TEN,
                        BigDecimal.ZERO, 0, 0, true)));
        when(catalog.findActiveProductIds(any())).thenReturn(Set.of(original, added));
        when(inventory.findAvailableProductIds(any())).thenReturn(Set.of(original, added));
        assertThat(service.recommend(null, null, null, context, 12).recommendations())
                .filteredOn(item -> item.productId().equals(added)).singleElement()
                .satisfies(item -> {
                    assertThat(item.baseScore()).isEqualByComparingTo("0");
                    assertThat(item.finalScore()).isEqualByComparingTo("0");
                });
    }

    @Test void contextBoostsWithoutPersistingOrChangingBaseScore() {
        UUID candidate = UUID.randomUUID(), context = UUID.randomUUID(), category = UUID.randomUUID(), brand = UUID.randomUUID();
        seedCandidate(candidate, category, brand);
        when(catalog.findEventProduct(context, null)).thenReturn(java.util.Optional.of(
                new EventCatalogReader.EventProductSnapshot(context, category, brand, BigDecimal.TEN)));
        var item = service.recommend(null, null, context, context, 12).recommendations().getFirst();
        assertThat(item.baseScore()).isEqualByComparingTo("0.8");
        assertThat(item.finalScore()).isEqualByComparingTo("1.0");
        verifyNoInteractions(sessions);
    }

    @Test void existingContextViewKeepsItsOriginalTimestampAndIsNotCountedTwice() {
        UUID candidate = UUID.randomUUID(), context = UUID.randomUUID(), session = UUID.randomUUID();
        UUID category = UUID.randomUUID(), brand = UUID.randomUUID();
        seedCandidate(candidate, category, brand);
        when(catalog.findEventProduct(context, null)).thenReturn(java.util.Optional.of(
                new EventCatalogReader.EventProductSnapshot(context, category, brand, BigDecimal.TEN)));
        when(sessions.readRecent(session)).thenReturn(List.of(new SessionEventStore.SessionEvent(context, category,
                brand, BigDecimal.TEN, com.conglapdev.fashionecommerce.user.entity.UserEventType.VIEW_PRODUCT,
                java.time.Instant.now().minusSeconds(1800))));
        var item = service.recommend(null, session, null, context, 12).recommendations().getFirst();
        assertThat(item.finalScore().doubleValue()).isCloseTo(0.93333333, within(0.0001));
        verify(sessions, never()).upsert(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test void unavailableContextDoesNotBreakServingAndExclusionRemainsIndependent() {
        UUID candidate = UUID.randomUUID(), context = UUID.randomUUID();
        seedCandidate(candidate, UUID.randomUUID(), UUID.randomUUID());
        when(catalog.findEventProduct(context, null)).thenThrow(new IllegalStateException("catalog unavailable"));
        assertThat(service.recommend(null, null, null, context, 12).recommendations().getFirst().finalScore())
                .isEqualByComparingTo("0.8");
        assertThat(service.recommend(null, null, candidate, candidate, 12).recommendations()).isEmpty();
    }

    private void seedCandidate(UUID id, UUID category, UUID brand) {
        when(cache.readTrending()).thenReturn(List.of(new com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord(
                id, new BigDecimal("0.8"), category, brand, BigDecimal.TEN, java.time.Instant.now(), 2, BigDecimal.ZERO)));
        when(catalog.findActiveProductIds(any())).thenReturn(Set.of(id));
        when(inventory.findAvailableProductIds(any())).thenReturn(Set.of(id));
    }
    private final CandidateCache cache = mock(CandidateCache.class);
    private final PreferenceSnapshotStore snapshots = mock(PreferenceSnapshotStore.class);
    private final RecommendationPrecomputeCoordinator coordinator = mock(RecommendationPrecomputeCoordinator.class);
    private final InventoryAvailabilityReader inventory = mock(InventoryAvailabilityReader.class);
    private final EventCatalogReader catalog = mock(EventCatalogReader.class);
    private final UserBehaviorReader behavior = mock(UserBehaviorReader.class);
    private final SessionEventStore sessions = mock(SessionEventStore.class);
    private final RecommendationServingService service = new RecommendationServingService(
            cache, snapshots, coordinator, inventory, catalog, behavior, sessions);

    @Test void behaviorColdCacheServesCatalogImmediatelyWithoutOverwritingTrending() {
        UUID id = UUID.randomUUID();
        var product = new EventCatalogReader.ScoringProductSnapshot(id, UUID.randomUUID(), UUID.randomUUID(),
                BigDecimal.TEN, BigDecimal.ZERO, 0, 10, true);
        when(behavior.hasBehaviorEvents(any())).thenReturn(true);
        when(catalog.findBootstrapTrendingProducts()).thenReturn(List.of(product));
        when(catalog.findScoringProducts()).thenReturn(List.of(product));
        when(catalog.findActiveProductIds(any())).thenReturn(Set.of(id));
        when(inventory.findAvailableProductIds(any())).thenReturn(Set.of(id));

        var result = service.recommend(null, null, null, 12);

        assertThat(result.source()).isEqualTo("trending");
        assertThat(result.recommendations()).extracting(RecommendationServingService.RecommendationItem::productId)
                .containsExactly(id);
        assertThat(result.recommendations()).allMatch(item->item.poolSource().equals("CATALOG_FALLBACK"));
        verify(coordinator).enqueueTrending();
        verify(cache, never()).replaceTrending(any());
    }

    @Test void catalogFallbackStillFiltersStockAndPurchasedProducts() {
        UUID user = UUID.randomUUID(), id = UUID.randomUUID();
        var product = new EventCatalogReader.ScoringProductSnapshot(id, UUID.randomUUID(), UUID.randomUUID(),
                BigDecimal.TEN, BigDecimal.ZERO, 0, 10, true);
        when(behavior.hasBehaviorEvents(any())).thenReturn(true);
        when(catalog.findBootstrapTrendingProducts()).thenReturn(List.of(product));
        when(catalog.findActiveProductIds(any())).thenReturn(Set.of(id));
        assertThat(service.recommend(user, null, null, 12).recommendations()).isEmpty();
        when(inventory.findAvailableProductIds(any())).thenReturn(Set.of(id));
        when(behavior.findPurchasedProductIds(user)).thenReturn(Set.of(id));
        assertThat(service.recommend(user, null, null, 12).recommendations()).isEmpty();
    }
}
