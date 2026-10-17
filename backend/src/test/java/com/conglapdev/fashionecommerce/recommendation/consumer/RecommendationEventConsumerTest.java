package com.conglapdev.fashionecommerce.recommendation.consumer;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.recommendation.service.SystemBehaviorEventService;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import com.conglapdev.fashionecommerce.shared.read.OrderPurchaseReader;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

class RecommendationEventConsumerTest {
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final OrderPurchaseReader purchases = mock(OrderPurchaseReader.class);
    private final SystemBehaviorEventService behavior = mock(SystemBehaviorEventService.class);
    private final RecommendationEventConsumer consumer =
            new RecommendationEventConsumer(objectMapper, purchases, behavior);

    @Test
    void zaloPayDeliveredAfterPaymentPurchaseDoesNotCreateAnotherPurchase() throws Exception {
        UUID orderId = UUID.randomUUID();
        OrderPurchaseReader.PurchaseOrderSnapshot snapshot = snapshot(orderId, "ZALOPAY");
        when(purchases.findPurchaseByOrderId(orderId)).thenReturn(Optional.of(snapshot));

        consumer.onEvent(message(new PaymentCompletedMessage(
                UUID.randomUUID(), orderId, snapshot.userId(), "paid@example.com", BigDecimal.TEN,
                "ZALOPAY", Instant.now(), null)));
        consumer.onEvent(message(new OrderStatusChangedMessage(
                orderId, snapshot.userId(), "paid@example.com", "SHIPPED", "DELIVERED", Instant.now())));

        verify(behavior).recordPurchase(snapshot, false);
    }

    @Test
    void unpaidZaloPayStatusChangeNeverCreatesPurchase() throws Exception {
        UUID orderId = UUID.randomUUID();
        OrderPurchaseReader.PurchaseOrderSnapshot snapshot = snapshot(orderId, "ZALOPAY");
        when(purchases.findPurchaseByOrderId(orderId)).thenReturn(Optional.of(snapshot));

        consumer.onEvent(message(new OrderStatusChangedMessage(
                orderId, snapshot.userId(), "unpaid@example.com", "PENDING", "PROCESSING", Instant.now())));
        consumer.onEvent(message(new OrderStatusChangedMessage(
                orderId, snapshot.userId(), "unpaid@example.com", "SHIPPED", "DELIVERED", Instant.now())));

        verify(behavior, never()).recordPurchase(snapshot, false);
    }

    private OrderPurchaseReader.PurchaseOrderSnapshot snapshot(UUID orderId, String method) {
        UUID userId = UUID.randomUUID();
        return new OrderPurchaseReader.PurchaseOrderSnapshot(orderId, userId, method, Instant.now(),
                List.of(new OrderPurchaseReader.PurchasedItem(UUID.randomUUID(), 1, BigDecimal.TEN)));
    }

    private Message message(Object payload) throws Exception {
        MessageProperties properties = new MessageProperties();
        properties.setHeader("__TypeId__", payload.getClass().getName());
        return new Message(objectMapper.writeValueAsBytes(payload), properties);
    }
}
