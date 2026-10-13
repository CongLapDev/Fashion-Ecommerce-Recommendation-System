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
    public List<SessionEvent> readRecent(UUID sessionId) {
        var members = redis.opsForZSet().reverseRange("sess:" + sessionId + ":recent", 0, MAX_EVENTS - 1);
        if (members == null) return List.of();
        var result = new java.util.ArrayList<SessionEvent>();
        for (String member : members) {
            try {
                var node = objectMapper.readTree(member.substring(member.indexOf('|') + 1));
                UserEventType type = UserEventType.valueOf(node.path("eventType").asText());
                if (type == UserEventType.PURCHASE || type == UserEventType.REVIEW) continue;
                result.add(new SessionEvent(UUID.fromString(node.path("productId").asText()),
                        UUID.fromString(node.path("categoryId").asText()), UUID.fromString(node.path("brandId").asText()),
                        node.path("price").decimalValue(), type, Instant.parse(node.path("occurredAt").asText())));
            } catch (java.io.IOException | RuntimeException invalidProjection) {
                // A malformed cache member must not break recommendations for the whole session.
            }
        }
        return List.copyOf(result);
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
