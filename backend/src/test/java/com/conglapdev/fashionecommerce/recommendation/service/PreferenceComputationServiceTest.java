package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.recommendation.model.PreferenceSnapshot;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader.BehaviorEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PreferenceComputationServiceTest {

    @Test
    void collectsOnlyCartWishlistAndOnePurchasePriceObservation() {
        UserBehaviorReader behavior = mock(UserBehaviorReader.class);
        PreferenceSnapshotStore store = mock(PreferenceSnapshotStore.class);
        PreferenceComputationService service = new PreferenceComputationService(behavior, store);
        UUID userId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Instant evaluation = Instant.parse("2026-10-12T12:00:00Z");
        when(behavior.findByUserUpTo(userId, evaluation)).thenReturn(List.of(
                event(UserEventType.VIEW_PRODUCT, productId, categoryId, brandId, 60, 1, evaluation),
                event(UserEventType.ADD_TO_CART, productId, categoryId, brandId, 80, 1, evaluation),
                event(UserEventType.ADD_TO_WISHLIST, productId, categoryId, brandId, 120, 1, evaluation),
                event(UserEventType.PURCHASE, productId, categoryId, brandId, 100, 3, evaluation),
                event(UserEventType.REVIEW, productId, categoryId, brandId, 90, 1, evaluation)));

        PreferenceSnapshot snapshot = service.computeSnapshot(userId, evaluation);

        assertThat(snapshot.pricePreference().observationCount()).isEqualTo(3);
        assertThat(snapshot.pricePreference().center()).isEqualByComparingTo("100");
        assertThat(snapshot.pricePreference().p25()).isEqualByComparingTo("90");
        assertThat(snapshot.pricePreference().p75()).isEqualByComparingTo("110");
        assertThat(snapshot.interactionCount()).isEqualTo(5);
        verify(store).upsert(snapshot);
    }

    private static BehaviorEvent event(UserEventType type, UUID productId, UUID categoryId, UUID brandId,
            int price, int quantity, Instant time) {
        return new BehaviorEvent(UUID.randomUUID(), UUID.randomUUID(), null, type, productId, categoryId,
                Map.of("brandId", brandId.toString(), "price", BigDecimal.valueOf(price), "quantity", quantity), time);
    }
}
