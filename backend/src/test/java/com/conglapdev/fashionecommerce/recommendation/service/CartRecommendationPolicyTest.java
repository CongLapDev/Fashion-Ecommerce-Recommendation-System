package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader.EventProductSnapshot;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader.ScoringProductSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class CartRecommendationPolicyTest {
    private static final Instant NOW = Instant.parse("2026-11-04T12:00:00Z");
    private static UUID id(long value) { return new UUID(0, value); }
    private static EventProductSnapshot context(long product, long category) {
        return new EventProductSnapshot(id(product), id(category), id(category + 100), BigDecimal.TEN);
    }
    private static ScoringProductSnapshot product(long product, long category, int sold) {
        return new ScoringProductSnapshot(id(product), id(category), id(category + 100), BigDecimal.TEN, BigDecimal.ZERO, 0, sold, true);
    }

    @Test void splitsFortyAcrossGroupsWithStableRemainderAndNormalizesAcrossTheirUnion() {
        EventCatalogReader catalog = mock(EventCatalogReader.class);
        var a = context(1, 10); var b = context(2, 20); var c = context(3, 30);
        when(catalog.findContextCandidates(id(10), id(110), 14)).thenReturn(List.of(product(100, 10, 100)));
        when(catalog.findContextCandidates(id(20), id(120), 13)).thenReturn(List.of(product(200, 20, 10)));
        when(catalog.findContextCandidates(id(30), id(130), 13)).thenReturn(List.of(product(300, 30, 0), product(100, 10, 100)));
        var augmented = CartRecommendationPolicy.augment(List.of(a, b, c), catalog, NOW);
        assertThat(augmented).extracting(CandidateRecord::productId).containsExactly(id(100), id(200), id(300));
        assertThat(augmented.get(0).baseScore()).isEqualByComparingTo("1");
        assertThat(augmented.get(1).baseScore()).isEqualByComparingTo("0.1");
        assertThat(augmented.get(2).baseScore()).isEqualByComparingTo("0");
        verify(catalog).findContextCandidates(id(10), id(110), 14);
        verify(catalog).findContextCandidates(id(20), id(120), 13);
        verify(catalog).findContextCandidates(id(30), id(130), 13);
        verifyNoMoreInteractions(catalog);
    }

    @Test void equivalentContextsShareOneQueryAndMoreThanFortyGroupsStillHaveFortyTotalBudget() {
        EventCatalogReader catalog = mock(EventCatalogReader.class);
        when(catalog.findContextCandidates(any(), any(), anyInt())).thenReturn(List.of());
        CartRecommendationPolicy.augment(List.of(context(1, 10), context(2, 10)), catalog, NOW);
        verify(catalog).findContextCandidates(id(10), id(110), 40);
        clearInvocations(catalog);
        CartRecommendationPolicy.augment(java.util.stream.LongStream.range(1, 101).mapToObj(i -> context(i, i + 200)).toList(), catalog, NOW);
        verify(catalog, times(40)).findContextCandidates(any(), any(), eq(1));
        verifyNoMoreInteractions(catalog);
    }

    @Test void replacesDuplicateSessionCartEventsWithOneEffectiveContextButKeepsOtherBehavior() {
        var context = context(1, 10);
        var cart = new SessionEventStore.SessionEvent(id(1), id(10), id(110), BigDecimal.TEN, UserEventType.ADD_TO_CART, NOW.minusSeconds(30));
        var view = new SessionEventStore.SessionEvent(id(1), id(10), id(110), BigDecimal.TEN, UserEventType.VIEW_PRODUCT, NOW.minusSeconds(20));
        var other = new SessionEventStore.SessionEvent(id(9), id(90), id(190), BigDecimal.TEN, UserEventType.ADD_TO_CART, NOW.minusSeconds(10));
        var effective = CartRecommendationPolicy.withContexts(List.of(cart, cart, view, other), List.of(context), NOW);
        assertThat(effective).contains(view, other);
        assertThat(effective.stream().filter(event -> event.productId().equals(id(1)) && event.eventType() == UserEventType.ADD_TO_CART)).hasSize(1);
        assertThat(effective.getLast().occurredAt()).isEqualTo(NOW);
    }

    @Test void interleavesOneContextTwoBaseWithAnchorPriorityAndNoDuplicates() {
        var anchor = context(1, 10); var other = context(2, 20);
        var a = scored(100, 30, "0.9"); var b = scored(200, 40, "0.8"); var c = scored(300, 50, "0.7");
        var x = scored(400, 10, "0.1"); var y = scored(500, 20, "1");
        var selected = CartRecommendationPolicy.select(List.of(a, b, c, x, y), Set.of(id(100), id(200), id(300)), List.of(anchor, other), anchor, 5);
        assertThat(selected).extracting(item -> item.record().productId()).containsExactly(id(400), id(100), id(200), id(500), id(300));
    }

    private static OnlineRanking.ScoredCandidate scored(long product, long category, String score) {
        var record = new CandidateRecord(id(product), new BigDecimal(score), id(category), id(category + 100), BigDecimal.TEN, NOW, 2, BigDecimal.ZERO);
        return new OnlineRanking.ScoredCandidate(record, record.baseScore());
    }
}
