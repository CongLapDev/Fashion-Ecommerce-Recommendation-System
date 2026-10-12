package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface UserBehaviorReader {
    List<BehaviorEvent> findRecentByUser(UUID userId, int limit);
    List<BehaviorEvent> findRecentBySession(UUID sessionId, int limit);

    record BehaviorEvent(
            UUID eventId,
            UUID userId,
            UUID sessionId,
            UserEventType eventType,
            UUID productId,
            UUID categoryId,
            Map<String, Object> metadata,
            Instant createdAt) {}
}
