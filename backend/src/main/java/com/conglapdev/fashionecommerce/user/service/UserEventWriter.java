package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public interface UserEventWriter {
    WriteResult record(EventWrite command);
    WriteResult recordIdempotent(EventWrite command);
    boolean hasRecentView(UUID userId, UUID sessionId, UUID productId, Instant since);

    record EventWrite(
            UUID userId,
            UUID sessionId,
            UserEventType eventType,
            UUID productId,
            UUID categoryId,
            Map<String, Object> metadata,
            Instant createdAt) {}

    record WriteResult(UUID eventId, boolean inserted) {}
}
