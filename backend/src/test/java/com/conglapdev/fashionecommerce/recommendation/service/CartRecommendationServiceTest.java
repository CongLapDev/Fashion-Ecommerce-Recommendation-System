package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.recommendation.dto.CartRecommendationRequest;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.CartContextReader;
import com.conglapdev.fashionecommerce.shared.read.InventoryAvailabilityReader;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CartRecommendationServiceTest {
    private final CartContextReader carts = mock(CartContextReader.class);
    private final EventCatalogReader catalog = mock(EventCatalogReader.class);
    private final InventoryAvailabilityReader inventory = mock(InventoryAvailabilityReader.class);
    private final UserBehaviorReader behavior = mock(UserBehaviorReader.class);
    private final RecommendationServingService serving = mock(RecommendationServingService.class);
    private final SessionEventStore sessions = mock(SessionEventStore.class);
    private final Instant now = Instant.parse("2026-11-04T12:00:00Z");
    private final CartRecommendationService service = new CartRecommendationService(carts, catalog, inventory, behavior, serving, sessions, Clock.fixed(now, ZoneOffset.UTC));
    private static UUID id(long n) { return new UUID(0, n); }

    @BeforeEach void allowPublicAndAvailable() {
        when(catalog.findActiveProductIds(any())).thenAnswer(call -> Set.copyOf(call.<Collection<UUID>>getArgument(0)));
        when(inventory.findAvailableProductIds(any())).thenAnswer(call -> Set.copyOf(call.<Collection<UUID>>getArgument(0)));
    }

    @Test void guestExclusionCoversBeyondContextLimitAndAnchorRemainsInContext() {
        var all = java.util.stream.LongStream.rangeClosed(1, 101).mapToObj(CartRecommendationServiceTest::id).toList();
        var resolved = new LinkedHashMap<UUID, EventCatalogReader.EventProductSnapshot>();
        all.forEach(variant -> resolved.put(variant, new EventCatalogReader.EventProductSnapshot(id(variant.getLeastSignificantBits() + 1000), id(10), id(20), BigDecimal.TEN)));
        when(catalog.findVariantProducts(all)).thenReturn(resolved);
        when(serving.readCartPool(null, now)).thenReturn(new RecommendationServingService.CandidatePool(List.of(candidate(1101), candidate(5000)), "trending"));
        var result = service.recommend(null, null, new CartRecommendationRequest("ADD_TO_CART", id(101), all.subList(0, 100), all, 4));
        assertThat(result.contextLimited()).isTrue();
        assertThat(result.totalVariantCount()).isEqualTo(101);
        assertThat(result.contextVariantCount()).isEqualTo(100);
        assertThat(result.recommendations().recommendations()).extracting(RecommendationServingService.RecommendationItem::productId).containsExactly(id(5000));
        verify(catalog).findActiveProductIds(argThat(ids -> ids.contains(id(1101)) && ids.size() == 100));
        verifyNoInteractions(carts);
    }

    @Test void accountUsesItsOwnCartRegardlessOfGuestPayloadAndFiltersPurchasedUnavailableInactive() {
        UUID user = id(900), variant = id(1);
        when(carts.findCartVariants(user)).thenReturn(List.of(new CartContextReader.Line(variant, now)));
        when(catalog.findVariantProducts(List.of(variant))).thenReturn(Map.of(variant,
                new EventCatalogReader.EventProductSnapshot(id(1001), id(10), id(20), BigDecimal.TEN)));
        when(serving.readCartPool(user, now)).thenReturn(new RecommendationServingService.CandidatePool(
                List.of(candidate(1001), candidate(2001), candidate(2002), candidate(2003), candidate(2004)), "personalized"));
        when(behavior.findPurchasedProductIds(user)).thenReturn(Set.of(id(2001)));
        doReturn(Set.of(id(1001), id(2001), id(2003), id(2004))).when(inventory).findAvailableProductIds(any());
        doAnswer(call -> {
            var ids = new HashSet<UUID>(call.<Collection<UUID>>getArgument(0)); ids.remove(id(2003)); return ids;
        }).when(catalog).findActiveProductIds(any());
        var result = service.recommend(user, null, new CartRecommendationRequest("CART", null, List.of(id(999)), List.of(id(999)), 8));
        assertThat(result.recommendations().source()).isEqualTo("personalized");
        assertThat(result.recommendations().recommendations()).extracting(RecommendationServingService.RecommendationItem::productId).containsExactly(id(2004));
        verify(catalog).findVariantProducts(List.of(variant));
        verify(serving).readCartPool(user, now);
    }

    @Test void rejectsAnchorOutsideAccountCartAndGuestContextOutsideFullExclusionSet() {
        when(carts.findCartVariants(id(9))).thenReturn(List.of());
        assertThatThrownBy(() -> service.recommend(id(9), null, new CartRecommendationRequest("ADD_TO_CART", id(99), List.of(id(99)), List.of(id(99)), 4)))
                .isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.recommend(null, null, new CartRecommendationRequest("CART", null, List.of(id(1)), List.of(id(2)), 4)))
                .isInstanceOf(AppException.class);
        verifyNoInteractions(serving);
    }

    @Test void sameGuestSessionKeepsTrendingPoolButChangingCartChangesTheSelectedContextProduct() {
        UUID session = id(9000), firstVariant = id(1), secondVariant = id(2);
        var firstContext = new EventCatalogReader.EventProductSnapshot(id(1001), id(10), id(110), BigDecimal.TEN);
        var secondContext = new EventCatalogReader.EventProductSnapshot(id(1002), id(20), id(120), BigDecimal.TEN);
        when(catalog.findVariantProducts(List.of(firstVariant))).thenReturn(Map.of(firstVariant, firstContext));
        when(catalog.findVariantProducts(List.of(secondVariant))).thenReturn(Map.of(secondVariant, secondContext));
        var first = new CandidateRecord(id(2001), BigDecimal.ONE, id(10), id(110), BigDecimal.TEN, now, 2, BigDecimal.ZERO).withPoolOrigin("TRENDING");
        var second = new CandidateRecord(id(2002), BigDecimal.ONE, id(20), id(120), BigDecimal.TEN, now, 2, BigDecimal.ZERO).withPoolOrigin("TRENDING");
        when(serving.readCartPool(null, now)).thenReturn(new RecommendationServingService.CandidatePool(List.of(first, second), "trending"));
        when(sessions.readRecent(session)).thenReturn(List.of());

        var before = service.recommend(null, session, new CartRecommendationRequest("CART", null, List.of(firstVariant), List.of(firstVariant), 1));
        var after = service.recommend(null, session, new CartRecommendationRequest("CART", null, List.of(secondVariant), List.of(secondVariant), 1));

        assertThat(before.recommendations().recommendations()).extracting(RecommendationServingService.RecommendationItem::productId).containsExactly(id(2001));
        assertThat(after.recommendations().recommendations()).extracting(RecommendationServingService.RecommendationItem::productId).containsExactly(id(2002));
        assertThat(before.recommendations().source()).isEqualTo("trending");
        assertThat(after.recommendations().recommendations().getFirst().poolSource()).isEqualTo("TRENDING");
        verify(sessions, times(2)).readRecent(session);
        verifyNoMoreInteractions(sessions);
        verifyNoInteractions(carts, behavior);
    }

    private CandidateRecord candidate(long product) {
        return new CandidateRecord(id(product), BigDecimal.ONE, id(30), id(40), BigDecimal.TEN, now, 2, BigDecimal.ZERO).withPoolOrigin("TRENDING");
    }
}
