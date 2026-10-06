package com.conglapdev.fashionecommerce.shared.config;

import org.aopalliance.intercept.MethodInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.rabbit.support.ListenerExecutionFailedException;
import org.springframework.aop.framework.ProxyFactory;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RabbitMQConfigTest {

    private final RabbitMQConfig config = new RabbitMQConfig();

    @Test
    void emailRetryQueueReturnsExpiredMessagesToEmailQueueThroughDefaultExchange() {
        Queue queue = config.emailRetryQueue();

        assertThat(queue.getArguments())
                .containsEntry("x-dead-letter-exchange", "")
                .containsEntry("x-dead-letter-routing-key", RabbitMQConfig.EMAIL_QUEUE)
                .containsEntry("x-message-ttl", 60_000);
    }

    @Test
    void emailQueueForwardsRejectedMessagesToDeadLetterExchange() {
        Queue queue = config.emailQueue();

        assertThat(queue.getArguments())
                .containsEntry("x-dead-letter-exchange", RabbitMQConfig.DLX_EXCHANGE)
                .containsEntry("x-dead-letter-routing-key", RabbitMQConfig.DEAD_LETTER_QUEUE);
    }

    @Test
    void notificationRetryQueueReturnsExpiredMessagesToNotificationQueueThroughDefaultExchange() {
        Queue queue = config.notificationRetryQueue();

        assertThat(queue.getArguments())
                .containsEntry("x-dead-letter-exchange", "")
                .containsEntry("x-dead-letter-routing-key", RabbitMQConfig.NOTIFICATION_QUEUE)
                .containsEntry("x-message-ttl", 60_000);
    }

    @Test
    void paymentCompletedEventsAreBoundToEmailQueue() {
        Binding binding = config.paymentCompletedEmailBinding();

        assertThat(binding.getDestination()).isEqualTo(RabbitMQConfig.EMAIL_QUEUE);
        assertThat(binding.getRoutingKey()).isEqualTo(RabbitMQConfig.RK_PAYMENT_COMPLETED);
    }

    @Test
    void consumerRetriesThreeTimesBeforeRejectingMessageToWorkerQueueDlx() {
        MethodInterceptor interceptor = config.consumerRetryInterceptor();
        AtomicInteger attempts = new AtomicInteger();
        RetryingListener target = (payload, message) -> {
            attempts.incrementAndGet();
            throw new IllegalStateException("SMTP unavailable");
        };
        ProxyFactory proxyFactory = new ProxyFactory();
        proxyFactory.setInterfaces(RetryingListener.class);
        proxyFactory.setTarget(target);
        proxyFactory.addAdvice(interceptor);
        RetryingListener listener = (RetryingListener) proxyFactory.getProxy();
        Message message = new Message(new byte[0], new MessageProperties());

        assertThatThrownBy(() -> listener.onMessage(null, message))
                .isInstanceOf(ListenerExecutionFailedException.class)
                .hasCauseInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThat(attempts).hasValue(3);
    }

    private interface RetryingListener {
        void onMessage(Object payload, Message message);
    }
}
