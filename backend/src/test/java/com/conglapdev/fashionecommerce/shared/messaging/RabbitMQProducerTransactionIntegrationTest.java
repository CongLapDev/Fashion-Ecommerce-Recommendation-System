package com.conglapdev.fashionecommerce.shared.messaging;

import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class RabbitMQProducerTransactionIntegrationTest {

    @Autowired RabbitMQProducer producer;
    @Autowired RabbitTemplate rabbitTemplate;
    @Autowired PlatformTransactionManager transactionManager;

    @BeforeEach
    void resetRabbitTemplate() {
        clearInvocations(rabbitTemplate);
    }

    @Test
    void committedTransaction_publishesExactlyOnce() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                producer.publish("review.created", "committed"));

        verify(rabbitTemplate, times(1))
                .convertAndSend("fashionshop.events", "review.created", "committed");
    }

    @Test
    void rolledBackTransaction_doesNotPublish() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            producer.publish("review.created", "rolled-back");
            status.setRollbackOnly();
        });

        verify(rabbitTemplate, never())
                .convertAndSend("fashionshop.events", "review.created", "rolled-back");
    }
}
