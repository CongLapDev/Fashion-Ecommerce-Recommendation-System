package com.conglapdev.fashionecommerce.notification.consumer;

import com.conglapdev.fashionecommerce.notification.email.BrevoEmailService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.EmailVerificationRequestedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PasswordChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PasswordResetRequestedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Consumes email-related events from RabbitMQ and dispatches to BrevoEmailService.
 * Enforces the verified-recipient invariant:
 *   - auth.email.verification.requested → always send (email_verified_at may be NULL)
 *   - all other events → only send if recipient has verified email
 */
@Component
public class EmailConsumer {

    private static final Logger log = LoggerFactory.getLogger(EmailConsumer.class);
    private static final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private final BrevoEmailService emailService;
    private final UserReadPort userReadPort;

    public EmailConsumer(BrevoEmailService emailService, UserReadPort userReadPort) {
        this.emailService = emailService;
        this.userReadPort = userReadPort;
    }

    @RabbitListener(queues = RabbitMQConfig.EMAIL_QUEUE)
    public void onEvent(Message message) {
        try {
            String typeId = message.getMessageProperties().getHeader("__TypeId__");
            String body = new String(message.getBody());
            log.debug("EmailConsumer received message, typeId={}", typeId);

            if (typeId == null) {
                log.warn("EmailConsumer: no __TypeId__ header, skipping message");
                return;
            }

            Object deserialized = objectMapper.readValue(body, Class.forName(typeId));

            if (deserialized instanceof EmailVerificationRequestedMessage m) {
                handleEmailVerification(m);
            } else if (deserialized instanceof PasswordResetRequestedMessage m) {
                handlePasswordReset(m);
            } else if (deserialized instanceof PasswordChangedMessage m) {
                handlePasswordChanged(m);
            } else if (deserialized instanceof OrderCreatedMessage m) {
                handleOrderCreated(m);
            } else if (deserialized instanceof OrderStatusChangedMessage m) {
                handleOrderStatusChanged(m);
            } else if (deserialized instanceof PaymentCompletedMessage m) {
                handlePaymentCompleted(m);
            } else {
                log.warn("EmailConsumer: unhandled message type: {}", deserialized.getClass().getSimpleName());
            }
        } catch (Exception e) {
            log.error("EmailConsumer failed to process message: {}", e.getMessage(), e);
            throw new RuntimeException("EmailConsumer processing failed", e);
        }
    }

    private void handleEmailVerification(EmailVerificationRequestedMessage m) {
        log.info("Sending email verification to {}", m.email());
        emailService.sendEmailVerification(m.email(), m.token());
    }

    private void handlePasswordReset(PasswordResetRequestedMessage m) {
        if (!isEmailVerified(m.userId(), m.email())) {
            log.warn("Skipping password reset email — user {} email not verified", m.userId());
            return;
        }
        emailService.sendPasswordReset(m.email(), m.token());
    }

    private void handlePasswordChanged(PasswordChangedMessage m) {
        if (!isEmailVerified(m.userId(), m.email())) {
            log.warn("Skipping password changed email — user {} email not verified", m.userId());
            return;
        }
        emailService.sendPasswordChanged(m.email());
    }

    private void handleOrderCreated(OrderCreatedMessage m) {
        if ("ZALOPAY".equalsIgnoreCase(m.paymentMethod()) && "PENDING".equalsIgnoreCase(m.orderStatus())) {
            log.debug("Skipping pending ZaloPay order email — order {}", m.orderNumber());
            return;
        }
        if (!isEmailVerified(m.userId(), m.email())) {
            log.warn("Skipping order confirmation email — user {} email not verified", m.userId());
            return;
        }
        emailService.sendOrderConfirmation(m.email(), m);
    }

    private void handlePaymentCompleted(PaymentCompletedMessage m) {
        if (m.order() == null
                || !"ZALOPAY".equalsIgnoreCase(m.method())
                || !"CONFIRMED".equalsIgnoreCase(m.order().orderStatus())) {
            return;
        }
        if (!isEmailVerified(m.userId(), m.email())) {
            log.warn("Skipping payment confirmation email — user {} email not verified", m.userId());
            return;
        }
        emailService.sendOrderConfirmation(m.email(), m.order());
    }

    private void handleOrderStatusChanged(OrderStatusChangedMessage m) {
        if ("PENDING".equalsIgnoreCase(m.previousStatus())
                && "CONFIRMED".equalsIgnoreCase(m.newStatus())) {
            log.debug("Skipping generic confirmation email for order {} — creation/payment event owns it",
                    m.orderId());
            return;
        }
        if ("CANCELLED".equalsIgnoreCase(m.newStatus())) {
            log.debug("Skipping email for cancelled order {}", m.orderId());
            return;
        }
        if (!isEmailVerified(m.userId(), m.email())) {
            log.warn("Skipping order status email — user {} email not verified", m.userId());
            return;
        }
        emailService.sendOrderStatusUpdate(m.email(),
                m.orderId().toString(), m.newStatus());
    }

    private boolean isEmailVerified(UUID userId, String emailInEvent) {
        return userReadPort.findById(userId)
                .map(snapshot -> snapshot.emailVerified()
                        && snapshot.email().equalsIgnoreCase(emailInEvent))
                .orElse(false);
    }
}
