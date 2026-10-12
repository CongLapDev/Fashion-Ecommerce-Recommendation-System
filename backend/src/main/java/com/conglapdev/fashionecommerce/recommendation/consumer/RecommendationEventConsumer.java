package com.conglapdev.fashionecommerce.recommendation.consumer;

import com.conglapdev.fashionecommerce.recommendation.service.SystemBehaviorEventService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.ReviewCreatedMessage;
import com.conglapdev.fashionecommerce.shared.read.OrderPurchaseReader;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class RecommendationEventConsumer {
    private static final Logger log = LoggerFactory.getLogger(RecommendationEventConsumer.class);
    private final ObjectMapper objectMapper;
    private final OrderPurchaseReader purchases;
    private final SystemBehaviorEventService behavior;

    public RecommendationEventConsumer(ObjectMapper objectMapper, OrderPurchaseReader purchases,
            SystemBehaviorEventService behavior) {
        this.objectMapper = objectMapper;
        this.purchases = purchases;
        this.behavior = behavior;
    }

    @RabbitListener(queues = RabbitMQConfig.RECOMMENDATION_QUEUE,
            containerFactory = "recommendationRabbitListenerContainerFactory")
    public void onEvent(Message message) {
        String typeId = message.getMessageProperties().getHeader("__TypeId__");
        if (typeId == null) {
            log.warn("Recommendation event ignored because __TypeId__ is missing");
            return;
        }
        try {
            String body = new String(message.getBody(), StandardCharsets.UTF_8);
            if (typeId.equals(PaymentCompletedMessage.class.getName())) {
                handlePayment(objectMapper.readValue(body, PaymentCompletedMessage.class));
            } else if (typeId.equals(OrderStatusChangedMessage.class.getName())) {
                handleStatus(objectMapper.readValue(body, OrderStatusChangedMessage.class));
            } else if (typeId.equals(ReviewCreatedMessage.class.getName())) {
                ReviewCreatedMessage review = objectMapper.readValue(body, ReviewCreatedMessage.class);
                behavior.recordReview(review.reviewId(), review.userId(), review.productId(),
                        review.rating(), review.timestamp());
            } else {
                log.warn("Recommendation event ignored typeId={}", typeId);
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Recommendation event processing failed", exception);
        }
    }

    private void handlePayment(PaymentCompletedMessage message) {
        if (!"ZALOPAY".equals(message.method())) return;
        purchases.findPurchaseByOrderId(message.orderId()).filter(order -> "ZALOPAY".equals(order.paymentMethod()))
                .ifPresent(order -> behavior.recordPurchase(order, false));
    }

    private void handleStatus(OrderStatusChangedMessage message) {
        if (!"DELIVERED".equals(message.newStatus())) return;
        purchases.findPurchaseByOrderId(message.orderId()).filter(order -> "COD".equals(order.paymentMethod()))
                .ifPresent(order -> behavior.recordPurchase(order, false));
    }
}
