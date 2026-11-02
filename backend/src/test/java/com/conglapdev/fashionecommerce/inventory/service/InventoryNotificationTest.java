package com.conglapdev.fashionecommerce.inventory.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.catalog.service.CatalogInventoryReader;
import com.conglapdev.fashionecommerce.inventory.entity.Inventory;
import com.conglapdev.fashionecommerce.inventory.repository.InventoryRepository;
import com.conglapdev.fashionecommerce.shared.messaging.*;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import java.time.Clock;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

class InventoryNotificationTest {
    final UUID variant = UUID.randomUUID();
    final InventoryRepository inventories = mock(InventoryRepository.class);
    final RabbitMQProducer events = mock(RabbitMQProducer.class);
    final InventoryService service = new InventoryService(inventories, mock(CatalogInventoryReader.class),
            mock(JdbcTemplate.class), "SET LOCK_TIMEOUT 3000", mock(InventoryReturnService.class), events, Clock.systemUTC());

    @Test void warnsAtThresholdOnceThenAtZeroAndRearmsAfterRecovery() {
        var stock = new Inventory(variant, 9, 0, 5);
        when(inventories.findByVariantIdForUpdate(variant)).thenReturn(Optional.of(stock));
        service.reserveAll(List.of(new StockRequest(variant, 4)));
        service.reserveAll(List.of(new StockRequest(variant, 1)));
        service.reserveAll(List.of(new StockRequest(variant, 1)));
        var capture = ArgumentCaptor.forClass(LowStockAlertMessage.class);
        verify(events, times(1)).publish(eq(RabbitMQConfig.RK_LOW_STOCK_ALERT), capture.capture());
        assertThat(capture.getValue().availableQuantity()).isEqualTo(5);
        service.reserveAll(List.of(new StockRequest(variant, 3)));
        verify(events, times(2)).publish(eq(RabbitMQConfig.RK_LOW_STOCK_ALERT), any());
        service.consumeReservedAll(List.of(new StockRequest(variant, 1)));
        verify(events, times(2)).publish(eq(RabbitMQConfig.RK_LOW_STOCK_ALERT), any());
        service.releaseAll(List.of(new StockRequest(variant, 8)));
        service.reserveAll(List.of(new StockRequest(variant, 3)));
        verify(events, times(3)).publish(eq(RabbitMQConfig.RK_LOW_STOCK_ALERT), capture.capture());
        assertThat(capture.getValue().eventId()).isNotNull();
    }

    @Test void invalidBatchDoesNotPublishAnAlertOrPartiallyReserve() {
        var first = new Inventory(variant, 6, 0, 5);
        var other = UUID.randomUUID();
        when(inventories.findByVariantIdForUpdate(variant)).thenReturn(Optional.of(first));
        when(inventories.findByVariantIdForUpdate(other)).thenReturn(Optional.of(new Inventory(other, 0, 0, 5)));
        assertThatThrownBy(() -> service.reserveAll(List.of(new StockRequest(variant, 1), new StockRequest(other, 1)))).isInstanceOf(RuntimeException.class);
        assertThat(first.getAvailableQuantity()).isEqualTo(6);
        verifyNoInteractions(events);
    }
}
