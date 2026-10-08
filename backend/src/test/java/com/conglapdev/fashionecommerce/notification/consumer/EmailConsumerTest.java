package com.conglapdev.fashionecommerce.notification.consumer;

import com.conglapdev.fashionecommerce.notification.email.BrevoEmailService;
import com.conglapdev.fashionecommerce.shared.messaging.EmailVerificationRequestedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PasswordChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PasswordResetRequestedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.ReviewCreatedMessage;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailConsumerTest {

    @Mock
    private BrevoEmailService emailService;

    @Mock
    private UserReadPort userReadPort;

    @InjectMocks
    private EmailConsumer emailConsumer;

    private static final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private Message createMessage(Object payload, String typeId) throws Exception {
        String json = objectMapper.writeValueAsString(payload);
        MessageProperties props = new MessageProperties();
        props.setHeader("__TypeId__", typeId);
        props.setContentType("application/json");
        return new Message(json.getBytes(), props);
    }

    @Test
    void emailVerification_alwaysSends_regardlessOfVerificationStatus() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = new EmailVerificationRequestedMessage(
                userId, "test@example.com", "token123", Instant.now());
        // No UserReadPort stub — verification email always sends, even when user is not found
        Message message = createMessage(messageObj, EmailVerificationRequestedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService).sendEmailVerification("test@example.com", "token123");
    }

    @Test
    void passwordReset_sendsOnlyWhenEmailVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = new PasswordResetRequestedMessage(
                userId, "test@example.com", "resettoken", Instant.now());
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", true)));
        Message message = createMessage(messageObj, PasswordResetRequestedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService).sendPasswordReset("test@example.com", "resettoken");
    }

    @Test
    void passwordReset_skipsWhenEmailNotVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = new PasswordResetRequestedMessage(
                userId, "test@example.com", "resettoken", Instant.now());
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", false)));
        Message message = createMessage(messageObj, PasswordResetRequestedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendPasswordReset(anyString(), anyString());
    }

    @Test
    void passwordReset_skipsWhenEventEmailDoesNotMatchCurrentUserEmail() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = new PasswordResetRequestedMessage(
                userId, "attacker@example.com", "resettoken", Instant.now());
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("owner@example.com", true)));
        Message message = createMessage(messageObj, PasswordResetRequestedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendPasswordReset(anyString(), anyString());
    }

    @Test
    void passwordReset_skipsWhenUserNotFound() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = new PasswordResetRequestedMessage(
                userId, "test@example.com", "resettoken", Instant.now());
        when(userReadPort.findById(userId)).thenReturn(Optional.empty());
        Message message = createMessage(messageObj, PasswordResetRequestedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendPasswordReset(anyString(), anyString());
    }

    @Test
    void passwordChanged_sendsOnlyWhenEmailVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = new PasswordChangedMessage(userId, "test@example.com", Instant.now());
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", true)));
        Message message = createMessage(messageObj, PasswordChangedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService).sendPasswordChanged("test@example.com");
    }

    @Test
    void passwordChanged_skipsWhenEmailNotVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = new PasswordChangedMessage(userId, "test@example.com", Instant.now());
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", false)));
        Message message = createMessage(messageObj, PasswordChangedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendPasswordChanged(anyString());
    }

    @Test
    void orderCreated_sendsOnlyWhenEmailVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        var messageObj = orderCreated(orderId, userId, "COD");
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", true)));
        Message message = createMessage(messageObj, OrderCreatedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService).sendOrderConfirmation("test@example.com", messageObj);
    }

    @Test
    void orderCreated_skipsWhenEmailNotVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = orderCreated(UUID.randomUUID(), userId, "COD");
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", false)));
        Message message = createMessage(messageObj, OrderCreatedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendOrderConfirmation(anyString(), any(OrderCreatedMessage.class));
    }

    @Test
    void pendingZaloPayOrderCreated_doesNotSendEmail() throws Exception {
        var messageObj = orderCreated(UUID.randomUUID(), UUID.randomUUID(), "ZALOPAY");
        Message message = createMessage(messageObj, OrderCreatedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendOrderConfirmation(anyString(), any(OrderCreatedMessage.class));
    }

    @Test
    void completedZaloPayPayment_sendsRichOrderConfirmationWhenEmailVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        OrderCreatedMessage order = orderCreated(UUID.randomUUID(), userId, "ZALOPAY");
        order = new OrderCreatedMessage(order.orderId(), order.userId(), order.email(), order.orderNumber(),
                "CONFIRMED", order.paymentMethod(), order.subtotal(), order.shippingFee(),
                order.discountAmount(), order.totalAmount(), order.items(), order.timestamp());
        var messageObj = new PaymentCompletedMessage(UUID.randomUUID(), order.orderId(), userId,
                order.email(), order.totalAmount(), "ZALOPAY", order.timestamp(), order);
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", true)));
        Message message = createMessage(messageObj, PaymentCompletedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService).sendOrderConfirmation("test@example.com", order);
    }

    @Test
    void lateCompletedZaloPayPayment_forCancelledOrderDoesNotSendEmail() throws Exception {
        UUID userId = UUID.randomUUID();
        OrderCreatedMessage pending = orderCreated(UUID.randomUUID(), userId, "ZALOPAY");
        OrderCreatedMessage cancelled = new OrderCreatedMessage(
                pending.orderId(), pending.userId(), pending.email(), pending.orderNumber(),
                "CANCELLED", pending.paymentMethod(), pending.subtotal(), pending.shippingFee(),
                pending.discountAmount(), pending.totalAmount(), pending.items(), pending.timestamp());
        var messageObj = new PaymentCompletedMessage(UUID.randomUUID(), cancelled.orderId(), userId,
                cancelled.email(), cancelled.totalAmount(), "ZALOPAY", cancelled.timestamp(), cancelled);
        Message message = createMessage(messageObj, PaymentCompletedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendOrderConfirmation(anyString(), any(OrderCreatedMessage.class));
    }

    @Test
    void orderStatusChanged_sendsOnlyWhenEmailVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        var messageObj = new OrderStatusChangedMessage(
                orderId, userId, "test@example.com", "PENDING", "SHIPPED", Instant.now());
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", true)));
        Message message = createMessage(messageObj, OrderStatusChangedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService).sendOrderStatusUpdate("test@example.com", orderId.toString(), "SHIPPED");
    }

    @Test
    void pendingToConfirmed_doesNotDuplicateThePaymentConfirmationEmail() throws Exception {
        var messageObj = new OrderStatusChangedMessage(
                UUID.randomUUID(), UUID.randomUUID(), "test@example.com", "PENDING", "CONFIRMED", Instant.now());
        Message message = createMessage(messageObj, OrderStatusChangedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendOrderStatusUpdate(anyString(), anyString(), anyString());
    }

    @Test
    void cancelledOrder_doesNotSendOrderStatusEmail() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        var messageObj = new OrderStatusChangedMessage(
                orderId, userId, "test@example.com", "PENDING", "CANCELLED", Instant.now());
        Message message = createMessage(messageObj, OrderStatusChangedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendOrderStatusUpdate(anyString(), anyString(), anyString());
    }

    @Test
    void orderStatusChanged_skipsWhenEmailNotVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = new OrderStatusChangedMessage(
                UUID.randomUUID(), userId, "test@example.com", "PENDING", "SHIPPED", Instant.now());
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", false)));
        Message message = createMessage(messageObj, OrderStatusChangedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendOrderStatusUpdate(anyString(), anyString(), anyString());
    }

    @Test
    void reviewCreated_notHandledByEmailConsumer() throws Exception {
        var messageObj = new ReviewCreatedMessage(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "test@example.com", 5, Instant.now());
        Message message = createMessage(messageObj, ReviewCreatedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendEmailVerification(anyString(), anyString());
    }

    private static OrderCreatedMessage orderCreated(UUID orderId, UUID userId, String paymentMethod) {
        return new OrderCreatedMessage(
                orderId,
                userId,
                "test@example.com",
                "FS-20261006-00001",
                "PENDING",
                paymentMethod,
                new BigDecimal("100000.00"),
                new BigDecimal("30000.00"),
                new BigDecimal("0.00"),
                new BigDecimal("130000.00"),
                List.of(new OrderCreatedMessage.OrderItemSummary(
                        "Áo sơ mi", 2, new BigDecimal("50000.00"),
                        "https://res.cloudinary.com/demo/shirt.jpg", "M", "Xanh")),
                Instant.parse("2026-10-06T03:00:00Z"));
    }
}
