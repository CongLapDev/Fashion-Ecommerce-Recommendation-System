package com.conglapdev.fashionecommerce.order.service;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class OrderEventTransactionIntegrationTest {
    @Autowired private RabbitMQProducer producer;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockitoBean private RabbitTemplate rabbitTemplate;

    @Test
    void rollbackDoesNotPublishOrderEvent() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            producer.publish("order.created", "rolled-back-order");
            status.setRollbackOnly();
        });

        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void commitPublishesOrderEventExactlyOnce() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                producer.publish("order.created", "committed-order"));

        verify(rabbitTemplate).convertAndSend("fashionshop.events", "order.created", "committed-order");
    }
}
