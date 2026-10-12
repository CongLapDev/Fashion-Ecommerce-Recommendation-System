package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class RedisSessionEventStore implements SessionEventStore {
    static final int MAX_EVENTS = 20;
    static final long TTL_SECONDS = 7200;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final DefaultRedisScript<Long> upsertScript;

    public RedisSessionEventStore(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.upsertScript = new DefaultRedisScript<>();
        this.upsertScript.setLocation(new ClassPathResource("redis/session-upsert-v1.lua"));
        this.upsertScript.setResultType(Long.class);
    }

    @Override
    public void upsert(UUID sessionId, UUID productId, UUID categoryId, UUID brandId, BigDecimal price,
            UserEventType eventType, Instant occurredAt, Map<String, Object> metadata) {
        String pairPrefix = productId + ":" + eventType.name() + "|";
        String payload;
        try {
            payload = objectMapper.writeValueAsString(Map.of(
                    "productId", productId.toString(),
                    "categoryId", categoryId.toString(),
                    "brandId", brandId.toString(),
                    "price", price,
                    "eventType", eventType.name(),
                    "occurredAt", occurredAt.toString(),
                    "metadata", metadata));
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Session event is not serializable", exception);
        }
        redis.execute(upsertScript, List.of("sess:" + sessionId + ":recent"),
                pairPrefix, payload, Long.toString(occurredAt.toEpochMilli()),
                Integer.toString(MAX_EVENTS), Long.toString(TTL_SECONDS));
    }
}
