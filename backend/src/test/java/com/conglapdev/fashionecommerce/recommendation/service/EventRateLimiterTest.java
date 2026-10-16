package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

class EventRateLimiterTest {
    @Test
    void redisFailureFailsOpen() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),
                org.mockito.ArgumentMatchers.anyList(), org.mockito.ArgumentMatchers.<Object[]>any()))
                .thenThrow(new RuntimeException("redis unavailable"));
        assertThat(new EventRateLimiter(redis, 60, 300).allow("identity", "127.0.0.1")).isTrue();
    }
}
