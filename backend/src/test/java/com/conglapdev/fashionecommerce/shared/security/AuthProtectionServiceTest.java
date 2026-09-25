package com.conglapdev.fashionecommerce.shared.security;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthProtectionServiceTest {

    @Test
    void blocksSixthRequestAndLocksAfterFiveLoginFailures() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        AuthProtectionService service = service(redis);

        when(values.increment("auth:rate:127.0.0.1")).thenReturn(6L);
        assertThat(service.allowRequest("127.0.0.1")).isFalse();

        when(values.get("auth:fail:user@example.com:127.0.0.1")).thenReturn("5");
        assertThatThrownBy(() -> service.checkLogin("user@example.com", "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Too many");
    }

    @Test
    void allowsFirstPasswordResetRequest() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(startsWith("auth:password-reset:cooldown:"), eq("1"), eq(Duration.ofMinutes(5))))
                .thenReturn(true);
        when(values.increment(startsWith("auth:password-reset:daily:"))).thenReturn(1L);

        assertThat(service(redis).allowPasswordReset("User@Example.com")).isTrue();
    }

    @Test
    void blocksPasswordResetDuringCooldown() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), eq("1"), eq(Duration.ofMinutes(5)))).thenReturn(false);

        assertThat(service(redis).allowPasswordReset("user@example.com")).isFalse();
        verify(values, never()).increment(startsWith("auth:password-reset:daily:"));
    }

    @Test
    void blocksPasswordResetAfterDailyLimit() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), eq("1"), eq(Duration.ofMinutes(5)))).thenReturn(true);
        when(values.increment(startsWith("auth:password-reset:daily:"))).thenReturn(6L);

        assertThat(service(redis).allowPasswordReset("user@example.com")).isFalse();
    }

    @Test
    void blocksPasswordResetWhenRedisIsUnavailable() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue()).thenThrow(new RuntimeException("Redis unavailable"));

        assertThat(service(redis).allowPasswordReset("user@example.com")).isFalse();
    }

    private AuthProtectionService service(StringRedisTemplate redis) {
        return new AuthProtectionService(redis, Duration.ofMinutes(5), 5);
    }
}
