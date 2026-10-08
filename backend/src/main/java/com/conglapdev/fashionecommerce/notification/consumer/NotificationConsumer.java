package com.conglapdev.fashionecommerce.notification.consumer;

import com.conglapdev.fashionecommerce.notification.entity.Notification;
import com.conglapdev.fashionecommerce.notification.repository.NotificationRepository;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.ReviewCreatedMessage;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationConsumer.class);
    private static final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private final NotificationRepository notificationRepository;
    private final UserReadPort userReadPort;

    public NotificationConsumer(NotificationRepository notificationRepository, UserReadPort userReadPort) {
        this.notificationRepository = notificationRepository;
        this.userReadPort = userReadPort;
    }

    @RabbitListener(queues = RabbitMQConfig.NOTIFICATION_QUEUE)
    @Transactional
    public void onEvent(Message message) {
        try {
            String typeId = message.getMessageProperties().getHeader("__TypeId__");
            if (typeId == null) {
                typeId = message.getMessageProperties().getHeader("spring_returned_message_correlation");
                // Fallback: try to detect type from content
                String body = new String(message.getBody());
                if (body.contains("orderId") && body.contains("totalAmount")) {
                    typeId = OrderCreatedMessage.class.getName();
                }
            }
            String body = new String(message.getBody());
            log.debug("NotificationConsumer received message, typeId={}", typeId);

            if (typeId == null) {
                log.warn("NotificationConsumer: no __TypeId__ header, attempting content detection");
                return;
            }

            Object deserialized = objectMapper.readValue(body, Class.forName(typeId));

            if (deserialized instanceof OrderCreatedMessage m) {
                handleOrderCreated(m);
            } else if (deserialized instanceof OrderStatusChangedMessage m) {
                handleOrderStatusChanged(m);
            } else if (deserialized instanceof PaymentCompletedMessage m) {
                handlePaymentCompleted(m);
            } else if (deserialized instanceof ReviewCreatedMessage m) {
                handleReviewCreated(m);
            } else {
                log.warn("NotificationConsumer: unhandled message type: {}", deserialized.getClass().getSimpleName());
            }
        } catch (Exception e) {
            log.error("NotificationConsumer failed to process message: {}", e.getMessage(), e);
            throw new RuntimeException("NotificationConsumer processing failed", e);
        }
    }

    private void handleOrderCreated(OrderCreatedMessage m) {
        var notification = new Notification(
                m.userId(),
                Notification.Type.ORDER_STATUS,
                "Order Placed",
                "Your order has been placed successfully. Total: " + m.totalAmount(),
                "ORDER",
                m.orderId());
        notificationRepository.save(notification);
        log.debug("In-app notification created for order {} user {}", m.orderId(), m.userId());
    }

    private void handleOrderStatusChanged(OrderStatusChangedMessage m) {
        var notification = new Notification(
                m.userId(),
                Notification.Type.ORDER_STATUS,
                "Order Status Updated",
                "Your order status changed from " + m.previousStatus() + " to " + m.newStatus(),
                "ORDER",
                m.orderId());
        notificationRepository.save(notification);
        log.debug("In-app notification created for order {} status change user {}", m.orderId(), m.userId());
    }

    private void handlePaymentCompleted(PaymentCompletedMessage m) {
        var notification = new Notification(
                m.userId(),
                Notification.Type.SYSTEM,
                "Payment Confirmed",
                "Your payment of " + m.amount() + " has been confirmed.",
                "ORDER",
                m.orderId());
        notificationRepository.save(notification);
        log.debug("In-app notification created for payment {} user {}", m.paymentId(), m.userId());
    }

    private void handleReviewCreated(ReviewCreatedMessage m) {
        var customerNotification = new Notification(
                m.userId(),
                Notification.Type.SYSTEM,
                "Review Submitted",
                "Thank you! Your " + m.rating() + "-star review has been submitted and is awaiting moderation.",
                "PRODUCT",
                m.productId());
        notificationRepository.save(customerNotification);
        log.debug("In-app notification created for review {} user {}", m.reviewId(), m.userId());

        List<UUID> adminIds = userReadPort.findAdminUserIds();
        if (adminIds != null) {
            for (UUID adminId : adminIds) {
                var adminNotification = new Notification(
                        adminId,
                        Notification.Type.SYSTEM,
                        "New Review Pending Moderation",
                        "A new " + m.rating() + "-star review is awaiting moderation.",
                        "REVIEW",
                        m.reviewId());
                notificationRepository.save(adminNotification);
                log.debug("Admin notification created for review {} admin {}", m.reviewId(), adminId);
            }
        }
    }
}
