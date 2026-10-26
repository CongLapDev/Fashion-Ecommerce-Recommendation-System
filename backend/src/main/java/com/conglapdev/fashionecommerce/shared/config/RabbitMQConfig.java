package com.conglapdev.fashionecommerce.shared.config;

import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.support.converter.SimpleMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Exchanges
    public static final String EVENTS_EXCHANGE = "fashionshop.events";
    public static final String DLX_EXCHANGE = "fashionshop.dlx";

    // Queues
    public static final String EMAIL_QUEUE = "fashionshop.email.queue";
    public static final String NOTIFICATION_QUEUE = "fashionshop.notification.queue";
    public static final String ADMIN_NOTIFICATION_QUEUE = "fashionshop.admin.notification.queue";
    public static final String RECOMMENDATION_QUEUE = "fashionshop.recommendation.queue";
    public static final String DEAD_LETTER_QUEUE = "fashionshop.dead.queue";

    // Retry config
    private static final int RETRY_TTL_MS = 60_000; // 1 minute before retry
    private static final int CONSUMER_MAX_ATTEMPTS = 3;
    private static final long CONSUMER_INITIAL_BACKOFF_MS = 1_000;
    private static final long CONSUMER_MAX_BACKOFF_MS = 5_000;

    // Routing keys — 7 standard events
    public static final String RK_EMAIL_VERIFICATION = "auth.email.verification.requested";
    public static final String RK_PASSWORD_RESET = "auth.password.reset.requested";
    public static final String RK_PASSWORD_CHANGED = "auth.password.changed";
    public static final String RK_ORDER_CREATED = "order.created";
    public static final String RK_ORDER_STATUS_CHANGED = "order.status.changed";
    public static final String RK_PAYMENT_COMPLETED = "payment.completed";
    public static final String RK_REVIEW_CREATED = "review.created";
    public static final String RK_RETURN_REQUESTED = "order.return.requested";
    public static final String RK_LOW_STOCK_ALERT = "inventory.low-stock";

    // Exchanges
    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange dlxExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    // Dead-letter queue
    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(dlxExchange()).with(DEAD_LETTER_QUEUE);
    }

    // Retry queues hold delayed retries; after TTL the default exchange routes by worker queue name.
    @Bean
    public Queue emailRetryQueue() {
        return QueueBuilder.durable(EMAIL_QUEUE + ".retry")
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", EMAIL_QUEUE)
                .withArgument("x-message-ttl", RETRY_TTL_MS)
                .build();
    }

    @Bean
    public Queue notificationRetryQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE + ".retry")
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", NOTIFICATION_QUEUE)
                .withArgument("x-message-ttl", RETRY_TTL_MS)
                .build();
    }

    // Worker queues
    @Bean
    public Queue emailQueue() {
        return QueueBuilder.durable(EMAIL_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Queue recommendationQueue() {
        return QueueBuilder.durable(RECOMMENDATION_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DEAD_LETTER_QUEUE)
                .build();
    }

    // Bindings — email queue (email + auth events + transactional emails)
    @Bean
    public Binding emailVerificationBinding() {
        return BindingBuilder.bind(emailQueue()).to(eventsExchange()).with(RK_EMAIL_VERIFICATION);
    }

    @Bean
    public Binding passwordResetBinding() {
        return BindingBuilder.bind(emailQueue()).to(eventsExchange()).with(RK_PASSWORD_RESET);
    }

    @Bean
    public Binding passwordChangedBinding() {
        return BindingBuilder.bind(emailQueue()).to(eventsExchange()).with(RK_PASSWORD_CHANGED);
    }

    @Bean
    public Binding orderCreatedEmailBinding() {
        return BindingBuilder.bind(emailQueue()).to(eventsExchange()).with(RK_ORDER_CREATED);
    }

    @Bean
    public Binding orderStatusChangedEmailBinding() {
        return BindingBuilder.bind(emailQueue()).to(eventsExchange()).with(RK_ORDER_STATUS_CHANGED);
    }

    @Bean
    public Binding paymentCompletedEmailBinding() {
        return BindingBuilder.bind(emailQueue()).to(eventsExchange()).with(RK_PAYMENT_COMPLETED);
    }

    // Bindings — notification queue (in-app notifications for all events except password)
    @Bean
    public Binding orderCreatedNotifBinding() {
        return BindingBuilder.bind(notificationQueue()).to(eventsExchange()).with(RK_ORDER_CREATED);
    }

    @Bean
    public Binding orderStatusChangedNotifBinding() {
        return BindingBuilder.bind(notificationQueue()).to(eventsExchange()).with(RK_ORDER_STATUS_CHANGED);
    }

    @Bean
    public Binding paymentCompletedNotifBinding() {
        return BindingBuilder.bind(notificationQueue()).to(eventsExchange()).with(RK_PAYMENT_COMPLETED);
    }

    @Bean
    public Binding reviewCreatedNotifBinding() {
        return BindingBuilder.bind(notificationQueue()).to(eventsExchange()).with(RK_REVIEW_CREATED);
    }

    // Independent queue: customer notification consumers must not compete with admin consumers.
    @Bean
    public Queue adminNotificationQueue() {
        return QueueBuilder.durable(ADMIN_NOTIFICATION_QUEUE)
                .deadLetterExchange(DLX_EXCHANGE).deadLetterRoutingKey(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public org.springframework.amqp.core.Declarables adminNotificationBindings() {
        return new org.springframework.amqp.core.Declarables(
                BindingBuilder.bind(adminNotificationQueue()).to(eventsExchange()).with(RK_ORDER_CREATED),
                BindingBuilder.bind(adminNotificationQueue()).to(eventsExchange()).with(RK_PAYMENT_COMPLETED),
                BindingBuilder.bind(adminNotificationQueue()).to(eventsExchange()).with(RK_RETURN_REQUESTED),
                BindingBuilder.bind(adminNotificationQueue()).to(eventsExchange()).with(RK_REVIEW_CREATED),
                BindingBuilder.bind(adminNotificationQueue()).to(eventsExchange()).with(RK_LOW_STOCK_ALERT));
    }

    @Bean
    public SimpleRabbitListenerContainerFactory adminNotificationRabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, MethodInterceptor consumerRetryInterceptor,
            @org.springframework.beans.factory.annotation.Value("${spring.rabbitmq.listener.simple.auto-startup:true}") boolean autoStartup) {
        var factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(new SimpleMessageConverter());
        factory.setAcknowledgeMode(org.springframework.amqp.core.AcknowledgeMode.AUTO);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(consumerRetryInterceptor);
        factory.setAutoStartup(autoStartup);
        return factory;
    }

    // Bindings — recommendation queue
    @Bean
    public Binding reviewCreatedRecBinding() {
        return BindingBuilder.bind(recommendationQueue()).to(eventsExchange()).with(RK_REVIEW_CREATED);
    }

    @Bean
    public Binding paymentCompletedRecBinding() {
        return BindingBuilder.bind(recommendationQueue()).to(eventsExchange()).with(RK_PAYMENT_COMPLETED);
    }

    @Bean
    public Binding orderStatusChangedRecBinding() {
        return BindingBuilder.bind(recommendationQueue()).to(eventsExchange()).with(RK_ORDER_STATUS_CHANGED);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTrustedPackages("com.conglapdev.fashionecommerce.shared.messaging");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }

    @Bean
    public MethodInterceptor consumerRetryInterceptor() {
        return RetryInterceptorBuilder.stateless()
                .maxAttempts(CONSUMER_MAX_ATTEMPTS)
                .backOffOptions(CONSUMER_INITIAL_BACKOFF_MS, 2.0, CONSUMER_MAX_BACKOFF_MS)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter,
            MethodInterceptor consumerRetryInterceptor) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(consumerRetryInterceptor);
        return factory;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory recommendationRabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, MethodInterceptor consumerRetryInterceptor) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(new SimpleMessageConverter());
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(consumerRetryInterceptor);
        return factory;
    }
}
