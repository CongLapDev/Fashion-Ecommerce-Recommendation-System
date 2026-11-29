package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import static com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.conglapdev.fashionecommerce.shared.read.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class ChatQueryV3Test {
    private final ChatCatalogReader catalog = mock(ChatCatalogReader.class);
    private final ChatInventoryReader inventory = mock(ChatInventoryReader.class);
    private final ChatQueryService query = new ChatQueryService(catalog, inventory, mock(ChatRecommendationReader.class));

    @Test void soldOutRecommendationPoolCannotHideAvailableCatalogProducts() {
        var soldOut = variant("Recommended sold out", 100);
        var eligible = variant("Available outside ranking", 200);
        var ranking = List.of(soldOut.productId());
        when(catalog.search(any(), any(), any(), anyInt(), anyInt())).thenAnswer(invocation ->
                invocation.getArgument(2) == null ? List.of(soldOut, eligible) : List.of(soldOut));
        when(inventory.availableVariants(any())).thenReturn(Set.of(eligible.variantId()));
        var found = query.discoverySearchNeed(need(null), SearchPlan.broad(), Facets.empty(), ranking);
        assertThat(found.variants()).extracting(Variant::productId).containsExactly(eligible.productId());
        assertThat(found.complete()).isTrue();
    }

    @Test void explicitBudgetAndGenderRemainHardFiltersWhenRecommendationsHaveNoEligibleMatches() {
        var overpriced = variant("Recommended over budget", 700);
        var eligible = variant("Eligible outside ranking", 200);
        var ranking = List.of(overpriced.productId());
        when(catalog.search(any(), any(), any(), anyInt(), anyInt())).thenAnswer(invocation -> {
            Criteria actual = invocation.getArgument(0);
            assertThat(actual.gender()).isEqualTo(Gender.FEMALE);
            assertThat(actual.maxPrice()).isEqualByComparingTo("300");
            // The catalog port applies these SQL constraints to the expensive recommendation.
            return invocation.getArgument(2) == null ? List.of(eligible) : List.of();
        });
        when(inventory.availableVariants(any())).thenReturn(Set.of(eligible.variantId()));
        var filtered = new UserNeed(null, null, Audience.FEMALE, null, null, null, null, new BigDecimal("300"), BodyProfile.empty(), List.of());
        var found = query.discoverySearchNeed(filtered, SearchPlan.broad(), Facets.empty(), ranking);
        assertThat(found.variants()).extracting(Variant::productId).containsExactly(eligible.productId());
        assertThat(found.variants()).allSatisfy(v -> assertThat(v.price()).isLessThanOrEqualTo(new BigDecimal("300")));
        verify(catalog).search(any(), isNull(), isNull(), eq(200), eq(0));
    }

    @Test void availableRecommendationIsAPreferenceRatherThanAnExclusiveProductScope() {
        var preferred = variant("Preferred", 200);
        var outside = variant("Outside ranking", 250);
        var ranking = List.of(preferred.productId());
        when(catalog.search(any(), any(), any(), anyInt(), anyInt())).thenAnswer(invocation ->
                invocation.getArgument(2) == null ? List.of(outside, preferred) : List.of(preferred));
        when(inventory.availableVariants(any())).thenReturn(Set.of(preferred.variantId(), outside.variantId()));
        var found = query.discoverySearchNeed(need(null), SearchPlan.broad(), Facets.empty(), ranking);
        assertThat(found.variants()).extracting(Variant::productId).containsExactly(preferred.productId(), outside.productId());
    }

    private UserNeed need(BigDecimal maxPrice) {
        return new UserNeed(null, null, Audience.ALL, null, null, null, null, maxPrice, BodyProfile.empty(), List.of());
    }
    private Variant variant(String name, int price) {
        return new Variant(UUID.randomUUID(), UUID.randomUUID(), name, UUID.randomUUID().toString(), null,
                "M", "Trắng", BigDecimal.valueOf(price), null, BigDecimal.ZERO,
                "ao-thun-nu", "Áo thun nữ", null, Gender.FEMALE, List.of("M"));
    }
}
