package com.conglapdev.fashionecommerce.notification.consumer;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type;
import com.conglapdev.fashionecommerce.notification.service.AdminNotificationService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.*;

class AdminNotificationConsumerTest {
    final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    final AdminNotificationService service = mock(AdminNotificationService.class);
    final AdminNotificationConsumer consumer = new AdminNotificationConsumer(mapper, service);

    @Test void rejectsUnknownTypesAndRoutingKeysWithoutDynamicallyLoadingClasses() {
        var props = new MessageProperties(); props.setReceivedRoutingKey(RabbitMQConfig.RK_REVIEW_CREATED);
        props.setHeader("__TypeId__", "java.lang.Runtime");
        assertThatThrownBy(() -> consumer.onEvent(new Message("{}".getBytes(), props))).isInstanceOf(IllegalArgumentException.class);
        props.setReceivedRoutingKey("unknown");
        assertThatThrownBy(() -> consumer.onEvent(new Message("{}".getBytes(), props))).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(service);
    }

    @Test void zeroAvailableStockHasAStableOutOfStockEventKey() throws Exception {
        var message = new LowStockAlertMessage(UUID.randomUUID(), UUID.randomUUID(), 0, 5, Instant.now());
        var props = new MessageProperties(); props.setReceivedRoutingKey(RabbitMQConfig.RK_LOW_STOCK_ALERT);
        consumer.onEvent(new Message(mapper.writeValueAsBytes(message), props));
        verify(service).create(eq(Type.LOW_STOCK_ALERT), anyString(), anyString(), eq("INVENTORY"), eq(message.variantId()),
                eq("LOW_STOCK_" + message.variantId() + "_OUT_" + message.eventId()));
    }
}
