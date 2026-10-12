package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public interface SessionEventStore {
    void upsert(UUID sessionId, UUID productId, UUID categoryId, UUID brandId, BigDecimal price,
            UserEventType eventType, Instant occurredAt, Map<String, Object> metadata);
}
