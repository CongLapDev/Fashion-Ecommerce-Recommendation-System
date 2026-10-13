package com.conglapdev.fashionecommerce.recommendation.service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
public class RecommendationComputeLock {
    private final StringRedisTemplate redis;
    private final DefaultRedisScript<Long> releaseScript;

    public RecommendationComputeLock(StringRedisTemplate redis) {
        this.redis = redis;
        this.releaseScript = new DefaultRedisScript<>();
        this.releaseScript.setLocation(new ClassPathResource("redis/compare-delete-v1.lua"));
        this.releaseScript.setResultType(Long.class);
    }

    public boolean tryAcquire(UUID userId, String token, Duration ttl) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(userId), token, ttl));
    }

    public boolean release(UUID userId, String token) {
        Long deleted = redis.execute(releaseScript, List.of(key(userId)), token);
        return deleted != null && deleted == 1L;
    }

    public boolean isOwned(UUID userId, String token) {
        return token.equals(redis.opsForValue().get(key(userId)));
    }

    private String key(UUID userId) { return "rec:compute:" + userId; }
}
