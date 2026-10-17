package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.shared.read.OrderPurchaseReader;
import com.conglapdev.fashionecommerce.user.service.UserEventWriter;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SystemBehaviorEventServiceTest {
    private final UserEventWriter writer = mock(UserEventWriter.class);
    private final EventCatalogReader catalog = mock(EventCatalogReader.class);
    private final RecommendationRefreshTrigger refresh = mock(RecommendationRefreshTrigger.class);
    private final SystemBehaviorEventService service = new SystemBehaviorEventService(writer, catalog, refresh);

    @Test
    void purchaseUsesEffectiveTimeAggregatesProductAndRefreshesOnlyOnInsert() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        Instant effectiveAt = Instant.parse("2026-10-12T10:00:00Z");
        when(catalog.findEventProducts(any())).thenReturn(java.util.Map.of(productId,
                new EventCatalogReader.EventProductSnapshot(productId, categoryId, UUID.randomUUID(), BigDecimal.TEN)));
        when(writer.recordIdempotent(any())).thenReturn(new UserEventWriter.WriteResult(UUID.randomUUID(), true));

        int inserted = service.recordPurchase(new OrderPurchaseReader.PurchaseOrderSnapshot(
                orderId, userId, "COD", effectiveAt, List.of(
                        new OrderPurchaseReader.PurchasedItem(productId, 1, BigDecimal.valueOf(100)),
                        new OrderPurchaseReader.PurchasedItem(productId, 3, BigDecimal.valueOf(200)))), false);

        assertThat(inserted).isEqualTo(1);
        ArgumentCaptor<UserEventWriter.EventWrite> command = ArgumentCaptor.forClass(UserEventWriter.EventWrite.class);
        verify(writer).recordIdempotent(command.capture());
        assertThat(command.getValue().createdAt()).isEqualTo(effectiveAt);
        assertThat(command.getValue().metadata()).containsEntry("quantity", 4)
                .containsEntry("price", BigDecimal.valueOf(175).setScale(2));
        verify(refresh).behaviorChanged(userId);
    }

    @Test
    void redeliveryNoOpDoesNotTriggerRefresh() {
        UUID productId = UUID.randomUUID();
        when(catalog.findEventProducts(any())).thenReturn(java.util.Map.of(productId,
                new EventCatalogReader.EventProductSnapshot(productId, UUID.randomUUID(), UUID.randomUUID(), BigDecimal.TEN)));
        when(writer.recordIdempotent(any())).thenReturn(new UserEventWriter.WriteResult(null, false));
        UUID userId = UUID.randomUUID();

        assertThat(service.recordPurchase(new OrderPurchaseReader.PurchaseOrderSnapshot(
                UUID.randomUUID(), userId, "ZALOPAY", Instant.now(),
                List.of(new OrderPurchaseReader.PurchasedItem(productId, 1, BigDecimal.TEN))), false)).isZero();
        verify(refresh, never()).behaviorChanged(any());
    }
}
