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
