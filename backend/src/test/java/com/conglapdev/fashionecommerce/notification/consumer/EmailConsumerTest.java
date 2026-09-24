package com.conglapdev.fashionecommerce.notification.consumer;

import com.conglapdev.fashionecommerce.notification.email.BrevoEmailService;
import com.conglapdev.fashionecommerce.shared.messaging.EmailVerificationRequestedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PasswordChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PasswordResetRequestedMessage;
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
import java.util.UUID;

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
        var messageObj = new OrderCreatedMessage(
                orderId, userId, "test@example.com", new BigDecimal("99.99"), Instant.now());
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", true)));
        Message message = createMessage(messageObj, OrderCreatedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService).sendOrderConfirmation("test@example.com", orderId.toString(), "99.99");
    }

    @Test
    void orderCreated_skipsWhenEmailNotVerified() throws Exception {
        UUID userId = UUID.randomUUID();
        var messageObj = new OrderCreatedMessage(
                UUID.randomUUID(), userId, "test@example.com",
                new BigDecimal("99.99"), Instant.now());
        when(userReadPort.findById(userId)).thenReturn(
                Optional.of(new UserReadPort.UserSnapshot("test@example.com", false)));
        Message message = createMessage(messageObj, OrderCreatedMessage.class.getName());

        emailConsumer.onEvent(message);

        verify(emailService, never()).sendOrderConfirmation(anyString(), anyString(), anyString());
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
}
