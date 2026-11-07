package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface UserBehaviorReader {
    List<BehaviorEvent> findRecentByUser(UUID userId, int limit);
    List<BehaviorEvent> findRecentBySession(UUID sessionId, int limit);
    List<BehaviorEvent> findByUserUpTo(UUID userId, Instant evaluationTime);
    List<BehaviorEvent> findAllUpTo(Instant evaluationTime);
    java.util.Set<UUID> findPurchasedProductIds(UUID userId);
    List<UUID> findUsersWithBehavior(Instant evaluationTime);
    boolean hasBehaviorEvents(Instant evaluationTime);
    List<ViewedProduct> findRecentlyViewed(UUID userId, Instant asOf, int offset, int limit);

    record ViewedProduct(UUID productId, Instant viewedAt) {}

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
