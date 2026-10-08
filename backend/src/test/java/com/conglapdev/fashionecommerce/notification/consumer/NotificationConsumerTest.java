package com.conglapdev.fashionecommerce.notification.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.notification.entity.Notification;
import com.conglapdev.fashionecommerce.notification.repository.NotificationRepository;
import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.ReviewCreatedMessage;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

@ExtendWith(MockitoExtension.class)
class NotificationConsumerTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserReadPort userReadPort;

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
        assertThat(notif.getContent()).contains("99.99");
        assertThat(notif.getRefType()).isEqualTo("ORDER");
        assertThat(notif.getRefId()).isEqualTo(orderId);
    }

    @Test
    void orderStatusChanged_createsNotification() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        var messageObj = new OrderStatusChangedMessage(
                orderId, userId, "test@example.com", "PENDING", "CONFIRMED", Instant.now());
        Message message = createMessage(messageObj, OrderStatusChangedMessage.class.getName());

        notificationConsumer.onEvent(message);

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        var notif = captor.getValue();
        assertThat(notif.getUserId()).isEqualTo(userId);
        assertThat(notif.getType()).isEqualTo(Notification.Type.ORDER_STATUS);
        assertThat(notif.getTitle()).isEqualTo("Order Status Updated");
        assertThat(notif.getContent()).contains("CONFIRMED");
    }

    @Test
    void paymentCompleted_createsNotification() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        var messageObj = new PaymentCompletedMessage(
                paymentId, orderId, userId, "test@example.com",
                new BigDecimal("49.99"), "ZALOPAY", Instant.now(), null);
        Message message = createMessage(messageObj, PaymentCompletedMessage.class.getName());

        notificationConsumer.onEvent(message);

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        var notif = captor.getValue();
        assertThat(notif.getUserId()).isEqualTo(userId);
        assertThat(notif.getTitle()).isEqualTo("Payment Confirmed");
        assertThat(notif.getContent()).contains("49.99");
    }

    @Test
    void reviewCreated_createsCustomerAndAdminNotifications() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        var messageObj = new ReviewCreatedMessage(
                reviewId, productId, userId, "test@example.com", 5, Instant.now());
        Message message = createMessage(messageObj, ReviewCreatedMessage.class.getName());

        when(userReadPort.findAdminUserIds()).thenReturn(List.of(adminId));

        notificationConsumer.onEvent(message);

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(captor.capture());
        List<Notification> saved = captor.getAllValues();

        Notification customerNotif = saved.get(0);
        assertThat(customerNotif.getUserId()).isEqualTo(userId);
        assertThat(customerNotif.getTitle()).isEqualTo("Review Submitted");
        assertThat(customerNotif.getContent()).contains("awaiting moderation");
        assertThat(customerNotif.getContent()).doesNotContain("has been posted");
        assertThat(customerNotif.getRefType()).isEqualTo("PRODUCT");
        assertThat(customerNotif.getRefId()).isEqualTo(productId);

        Notification adminNotif = saved.get(1);
        assertThat(adminNotif.getUserId()).isEqualTo(adminId);
        assertThat(adminNotif.getTitle()).isEqualTo("New Review Pending Moderation");
        assertThat(adminNotif.getContent()).contains("awaiting moderation");
        assertThat(adminNotif.getRefType()).isEqualTo("REVIEW");
        assertThat(adminNotif.getRefId()).isEqualTo(reviewId);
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
