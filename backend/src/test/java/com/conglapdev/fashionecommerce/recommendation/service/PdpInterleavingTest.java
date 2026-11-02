package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.shared.read.InventoryAvailabilityReader;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PdpInterleavingTest {
    private final CandidateCache cache = mock(CandidateCache.class);
    private final EventCatalogReader catalog = mock(EventCatalogReader.class);
    private final InventoryAvailabilityReader inventory = mock(InventoryAvailabilityReader.class);
    private final SessionEventStore sessions = mock(SessionEventStore.class);
    private final RecommendationServingService service = new RecommendationServingService(cache,
            mock(PreferenceSnapshotStore.class), mock(RecommendationPrecomputeCoordinator.class), inventory,
            catalog, mock(UserBehaviorReader.class), sessions);
    private final UUID contextId = UUID.randomUUID(), contextCategory = UUID.randomUUID(), contextBrand = UUID.randomUUID();
    private final UUID originalCategory = UUID.randomUUID(), originalBrand = UUID.randomUUID();
    private final Instant time = Instant.parse("2026-10-17T00:00:00Z");

    @Test void lowBaseContextCandidatesOccupyReservedSlotsWithoutInflatingScores() {
        var originals = originals(12);
        var supplements = supplements(8);
        fixture(originals, supplements);
        var items = service.recommend(null, null, contextId, contextId, 12).recommendations();
        assertThat(items).hasSize(12);
        for (int index : List.of(0, 3, 6, 9)) {
            assertThat(items.get(index).itemOrigin()).isEqualTo("CONTEXT_AUGMENTATION");
            assertThat(items.get(index).poolSource()).isEqualTo("CATALOG_FALLBACK");
            assertThat(items.get(index).productId()).isIn(supplements.stream().map(CandidateRecord::productId).toList());
        }
        assertThat(items).extracting(RecommendationServingService.RecommendationItem::productId).doesNotHaveDuplicates();
        var bases = new HashMap<UUID, BigDecimal>();
        originals.forEach(record -> bases.put(record.productId(), record.baseScore()));
        supplements.forEach(record -> bases.put(record.productId(), record.baseScore()));
        assertThat(items).allSatisfy(item -> assertThat(item.baseScore()).isEqualByComparingTo(bases.get(item.productId())));
        verify(cache, never()).replaceTrending(any());
        verifyNoInteractions(sessions);
    }

    @Test void rareContextFallsBackAndFillsEverySupportedK() {
        for (int k : List.of(12, 16, 20)) {
            fixture(originals(20), supplements(2));
            var items = service.recommend(null, null, contextId, contextId, k).recommendations();
            assertThat(items).hasSize(k);
            assertThat(items).extracting(RecommendationServingService.RecommendationItem::productId).doesNotHaveDuplicates();
        }
    }

    @Test void exhaustedOriginalPoolFallsBackToContextAndDoesNotUnderfill() {
        var originals = originals(12);
        var supplements = supplements(14);
        fixture(originals, supplements);
        var ids = supplements.stream().map(CandidateRecord::productId).collect(java.util.stream.Collectors.toSet());
        when(inventory.findAvailableProductIds(any())).thenReturn(ids);
        assertThat(service.recommend(null, null, contextId, contextId, 12).recommendations()).hasSize(12);
    }

    @Test void overlappingSourcesRemoveSelectedProductFromBothLists() {
        var related = candidate(contextCategory, contextBrand, "0.9");
        var originals = new ArrayList<>(originals(12));
        originals.add(related);
        fixture(originals, supplements(4));
        var items = service.recommend(null, null, contextId, contextId, 12).recommendations();
        assertThat(items).hasSize(12);
        assertThat(items).extracting(RecommendationServingService.RecommendationItem::productId).doesNotHaveDuplicates();
        assertThat(items).filteredOn(item -> item.productId().equals(related.productId())).hasSize(1);
    }

    @Test void diversityUsesPreviouslySelectedContextEvenAtPersonalizedSlot() {
        var context = candidate(contextCategory, contextBrand, "1");
        var sameBrand = candidate(originalCategory, contextBrand, "0.9");
        var differentBrand = candidate(originalCategory, originalBrand, "0.8");
        fixture(List.of(sameBrand, differentBrand), List.of(context));
        var items = service.recommend(null, null, contextId, contextId, 12).recommendations();
        assertThat(items).extracting(RecommendationServingService.RecommendationItem::productId)
                .containsExactly(context.productId(), differentBrand.productId(), sameBrand.productId());
        assertThat(items.get(1).finalScore()).isLessThan(items.get(2).finalScore());
    }

    @Test void homeMatchesUnmodifiedDiversifyExactlyAndNeverLooksUpContext() {
        var originals = originals(20);
        fixture(originals, List.of());
        var expected = OnlineRanking.diversify(originals.stream()
                .map(record -> OnlineRanking.score(record, List.of(), time)).toList(), 12);
        var actual = service.recommend(null, null, null, 12).recommendations();
        assertThat(actual).extracting(RecommendationServingService.RecommendationItem::productId)
                .containsExactlyElementsOf(expected.stream().map(item -> item.record().productId()).toList());
        assertThat(actual).extracting(RecommendationServingService.RecommendationItem::finalScore)
                .containsExactlyElementsOf(expected.stream().map(OnlineRanking.ScoredCandidate::finalScore).toList());
        verify(catalog, never()).findEventProduct(any(), any());
        verify(catalog, never()).findContextCandidates(any(), any(), anyInt());
    }

    @Test void unknownOrFailedContextLookupMatchesNormalSelection() {
        var originals = originals(20);
        fixture(originals, List.of());
        var expected = service.recommend(null, null, null, 12);
        when(catalog.findEventProduct(contextId, null)).thenReturn(Optional.empty());
        assertThat(service.recommend(null, null, null, contextId, 12)).isEqualTo(expected);
        when(catalog.findEventProduct(contextId, null)).thenThrow(new IllegalStateException("catalog unavailable"));
        assertThat(service.recommend(null, null, null, contextId, 12)).isEqualTo(expected);
    }

    private List<CandidateRecord> originals(int count) {
        return IntStream.range(0, count).mapToObj(i -> candidate(originalCategory, originalBrand, "0.8")).toList();
    }

    private List<CandidateRecord> supplements(int count) {
        return IntStream.range(0, count).mapToObj(i -> candidate(contextCategory, contextBrand, "0.03")).toList();
    }

    private CandidateRecord candidate(UUID category, UUID brand, String base) {
        return new CandidateRecord(UUID.randomUUID(), new BigDecimal(base), category, brand, BigDecimal.TEN,
                time, 2, BigDecimal.ZERO);
    }

    private void fixture(List<CandidateRecord> originals, List<CandidateRecord> supplements) {
        when(cache.readTrending()).thenReturn(originals);
        when(catalog.findEventProduct(contextId, null)).thenReturn(Optional.of(
                new EventCatalogReader.EventProductSnapshot(contextId, contextCategory, contextBrand, BigDecimal.TEN)));
        // The PDP product contributes to normalization but is excluded from the results.
        var products = new ArrayList<>(List.of(new EventCatalogReader.ScoringProductSnapshot(
                contextId, contextCategory, contextBrand, BigDecimal.TEN, BigDecimal.ZERO, 0, 100, true)));
        supplements.forEach(record -> products.add(snapshot(record, record.baseScore().multiply(new BigDecimal("100")).intValue())));
        when(catalog.findContextCandidates(contextCategory, contextBrand, 40)).thenReturn(products);
        var ids = new HashSet<UUID>();
        originals.forEach(record -> ids.add(record.productId()));
        supplements.forEach(record -> ids.add(record.productId()));
        when(catalog.findActiveProductIds(any())).thenReturn(ids);
        when(inventory.findAvailableProductIds(any())).thenReturn(ids);
    }

    private EventCatalogReader.ScoringProductSnapshot snapshot(CandidateRecord record, int sold) {
        return new EventCatalogReader.ScoringProductSnapshot(record.productId(), record.categoryId(), record.brandId(),
                record.price(), BigDecimal.ZERO, 0, sold, true);
    }
}
