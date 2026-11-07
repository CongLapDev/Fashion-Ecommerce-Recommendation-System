package com.conglapdev.fashionecommerce;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import com.conglapdev.fashionecommerce.auth.service.GoogleIdentityVerifier;
import org.springframework.context.annotation.Primary;

import java.time.Duration;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Provides mock beans for integration tests that load the full application context.
 * Prevents real connections to RabbitMQ, Redis, and SMTP during tests.
 */
@TestConfiguration
public class TestMessagingConfig {

    @Bean
    public static org.springframework.beans.factory.config.BeanPostProcessor disableExternalConsumers() {
        return new org.springframework.beans.factory.config.BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean, String name) {
                if (bean instanceof org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory factory)
                    factory.setAutoStartup(false);
                return bean;
            }
        };
    }

    @Bean
    public RabbitTemplate rabbitTemplate() {
        return mock(RabbitTemplate.class);
    }

    @Bean
    public JavaMailSender javaMailSender() {
        return mock(JavaMailSender.class);
    }

    @Bean
    public StringRedisTemplate stringRedisTemplate() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(startsWith("auth:password-reset:cooldown:"), eq("1"), any(Duration.class)))
                .thenReturn(true);
        when(values.increment(startsWith("auth:password-reset:daily:"))).thenReturn(1L);
        return redis;
    }

    @Bean @Primary
    public GoogleIdentityVerifier googleIdentityVerifier() {
        return mock(GoogleIdentityVerifier.class);
    }
}
