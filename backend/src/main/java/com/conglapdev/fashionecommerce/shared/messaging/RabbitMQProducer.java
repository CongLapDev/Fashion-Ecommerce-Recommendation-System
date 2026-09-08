package com.conglapdev.fashionecommerce.shared.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publishes domain events to RabbitMQ.
 * Uses post-commit synchronization so the message is only sent
 * after the transaction that produced it has been committed.
 * <p>
 * External callers MUST wrap the publish + business logic in a
 * transactional method so that {@code afterCommit} can fire.
 */
@Component
public class RabbitMQProducer {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQProducer.class);
    private static final String EXCHANGE = "fashionshop.events";
    private static final int MAX_RETRIES = 3;

    private final RabbitTemplate rabbitTemplate;

    public RabbitMQProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Transactional
    public void publish(String routingKey, Object message) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publishWithRetry(routingKey, message);
            }
        });
    }

    private void publishWithRetry(String routingKey, Object message) {
        Exception lastException = null;

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                rabbitTemplate.convertAndSend(EXCHANGE, routingKey, message);
                log.debug("Published event [routingKey={}] to RabbitMQ (attempt {})", routingKey, attempt);
                return;
            } catch (Exception e) {
                lastException = e;
                log.warn("Failed to publish event [routingKey={}] (attempt {}/{}): {}",
                        routingKey, attempt, MAX_RETRIES, e.getMessage());

                if (attempt < MAX_RETRIES) {
                    try {
                        Thread.sleep((long) Math.pow(2, attempt) * 500L);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        log.error("Could not publish event [routingKey={}] after {} attempts. Message lost.",
                routingKey, MAX_RETRIES, lastException);
    }
}
