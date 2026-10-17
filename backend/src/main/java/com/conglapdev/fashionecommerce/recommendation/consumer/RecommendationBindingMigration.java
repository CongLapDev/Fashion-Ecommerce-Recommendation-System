package com.conglapdev.fashionecommerce.recommendation.consumer;

import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Binding.DestinationType;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
public class RecommendationBindingMigration implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(RecommendationBindingMigration.class);
    private final AmqpAdmin rabbit;

    public RecommendationBindingMigration(AmqpAdmin rabbit) {
        this.rabbit = rabbit;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (rabbit.getQueueProperties(RabbitMQConfig.RECOMMENDATION_QUEUE) == null) {
                log.debug("Recommendation queue is absent; obsolete binding cleanup is not needed");
                return;
            }
            Binding obsolete = new Binding(RabbitMQConfig.RECOMMENDATION_QUEUE, DestinationType.QUEUE,
                    RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_ORDER_CREATED, Map.of());
            rabbit.removeBinding(obsolete);
            log.debug("Obsolete order.created binding cleanup completed for recommendation queue");
        } catch (AmqpException exception) {
            log.warn("Could not remove obsolete recommendation binding; consumer will safely ignore it", exception);
        }
    }
}
