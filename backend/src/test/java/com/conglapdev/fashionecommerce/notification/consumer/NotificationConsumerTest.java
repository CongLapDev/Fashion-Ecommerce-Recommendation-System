package com.conglapdev.fashionecommerce.notification.consumer;

import com.conglapdev.fashionecommerce.notification.entity.Notification;
import com.conglapdev.fashionecommerce.notification.repository.NotificationRepository;
import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.ReviewCreatedMessage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationConsumerTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationConsumer notificationConsumer;

    private static final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private Message createMessage(Object payload, String typeId) throws Exception {
        String json = objectMapper.writeValueAsString(payload);
        MessageProperties props = new MessageProperties();
        props.setHeader("__TypeId__", typeId);
        props.setContentType("application/json");
        return new Message(json.getBytes(), props);
    }

    @Test
    void orderCreated_createsNotification() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        var messageObj = new OrderCreatedMessage(
                orderId, userId, "test@example.com", "FS-20261006-00001", "PENDING", "COD",
                new BigDecimal("99.99"), BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("99.99"),
                List.of(new OrderCreatedMessage.OrderItemSummary(
                        "Shirt", 1, new BigDecimal("99.99"), null, "M", "Green")), Instant.now());
        Message message = createMessage(messageObj, OrderCreatedMessage.class.getName());

        notificationConsumer.onEvent(message);

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        var notif = captor.getValue();
        assertThat(notif.getUserId()).isEqualTo(userId);
        assertThat(notif.getType()).isEqualTo(Notification.Type.ORDER_STATUS);
        assertThat(notif.getTitle()).isEqualTo("Order Placed");
        assertThat(notif.getRefType()).isEqualTo("ORDER");
        assertThat(notif.getRefId()).isEqualTo(orderId);
    }

    @Test
    void orderStatusChanged_createsNotification() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        var messageObj = new OrderStatusChangedMessage(
                orderId, userId, "test@example.com", "PENDING", "SHIPPED", Instant.now());
        Message message = createMessage(messageObj, OrderStatusChangedMessage.class.getName());

        notificationConsumer.onEvent(message);

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        var notif = captor.getValue();
        assertThat(notif.getUserId()).isEqualTo(userId);
        assertThat(notif.getType()).isEqualTo(Notification.Type.ORDER_STATUS);
        assertThat(notif.getTitle()).isEqualTo("Order Status Updated");
        assertThat(notif.getContent()).contains("PENDING").contains("SHIPPED");
    }

    @Test
    void paymentCompleted_createsNotification() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        var messageObj = new PaymentCompletedMessage(
                paymentId, orderId, userId, "test@example.com",
                new BigDecimal("49.99"), "CREDIT_CARD", Instant.now(),
                new OrderCreatedMessage(orderId, userId, "test@example.com", "FS-20261006-00001",
                        "CONFIRMED", "ZALOPAY", new BigDecimal("49.99"), BigDecimal.ZERO,
                        BigDecimal.ZERO, new BigDecimal("49.99"), List.of(
                                new OrderCreatedMessage.OrderItemSummary("Shirt", 1,
                                        new BigDecimal("49.99"), null, null, null)), Instant.now()));
        Message message = createMessage(messageObj, PaymentCompletedMessage.class.getName());

        notificationConsumer.onEvent(message);

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        var notif = captor.getValue();
        assertThat(notif.getUserId()).isEqualTo(userId);
        assertThat(notif.getType()).isEqualTo(Notification.Type.SYSTEM);
        assertThat(notif.getTitle()).isEqualTo("Payment Confirmed");
        assertThat(notif.getContent()).contains("49.99");
    }

    @Test
    void reviewCreated_createsNotification() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        var messageObj = new ReviewCreatedMessage(
                reviewId, productId, userId, "test@example.com", 5, Instant.now());
        Message message = createMessage(messageObj, ReviewCreatedMessage.class.getName());

        notificationConsumer.onEvent(message);

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        var notif = captor.getValue();
        assertThat(notif.getUserId()).isEqualTo(userId);
        assertThat(notif.getType()).isEqualTo(Notification.Type.PROMOTION);
        assertThat(notif.getTitle()).isEqualTo("Review Submitted");
        assertThat(notif.getContent()).contains("5-star");
        assertThat(notif.getRefType()).isEqualTo("PRODUCT");
        assertThat(notif.getRefId()).isEqualTo(productId);
    }

    @Test
    void emailVerification_doesNotCreateInAppNotification() throws Exception {
        var messageObj = new com.conglapdev.fashionecommerce.shared.messaging
                .EmailVerificationRequestedMessage(
                UUID.randomUUID(), "test@example.com", "token", Instant.now());
        Message message = createMessage(messageObj,
                com.conglapdev.fashionecommerce.shared.messaging.EmailVerificationRequestedMessage.class.getName());

        notificationConsumer.onEvent(message);

        verify(notificationRepository, never()).save(any(Notification.class));
    }
}
