package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.shared.read.GuestEventMergePort;
import com.conglapdev.fashionecommerce.user.entity.UserEvent;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.conglapdev.fashionecommerce.user.repository.UserEventRepository;
import java.time.Instant;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserEventPersistenceService implements UserEventWriter, UserBehaviorReader, GuestEventMergePort {
    private final UserEventRepository events;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public UserEventPersistenceService(UserEventRepository events, JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.events = events;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public WriteResult record(EventWrite command) {
        UserEvent saved = events.saveAndFlush(new UserEvent(
                command.userId(), command.sessionId(), command.eventType(), command.productId(),
                command.categoryId(), command.metadata(), command.createdAt()));
        return new WriteResult(saved.getId(), true);
    }

    @Override
    @Transactional
    public WriteResult recordIdempotent(EventWrite command) {
        String metadata;
        try { metadata = objectMapper.writeValueAsString(command.metadata()); }
        catch (JsonProcessingException exception) { throw new IllegalArgumentException("Event metadata is not serializable", exception); }
        List<UUID> inserted = jdbc.queryForList("""
                INSERT INTO user_events(user_id, session_id, event_type, product_id, category_id, metadata, created_at)
                VALUES (?, ?, ?, ?, ?, CAST(? AS jsonb), ?)
                ON CONFLICT DO NOTHING
                RETURNING id
                """, UUID.class, command.userId(), command.sessionId() == null ? null : command.sessionId().toString(),
                command.eventType().name(), command.productId(), command.categoryId(), metadata,
                java.sql.Timestamp.from(command.createdAt()));
        return inserted.isEmpty() ? new WriteResult(null, false) : new WriteResult(inserted.getFirst(), true);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasRecentView(UUID userId, UUID sessionId, UUID productId, Instant since) {
        if (userId != null) {
            return events.existsByEventTypeAndProductIdAndCreatedAtGreaterThanEqualAndUserId(
                    UserEventType.VIEW_PRODUCT, productId, since, userId);
        }
        return events.existsByEventTypeAndProductIdAndCreatedAtGreaterThanEqualAndSessionId(
                UserEventType.VIEW_PRODUCT, productId, since, sessionId.toString());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BehaviorEvent> findRecentByUser(UUID userId, int limit) {
        return events.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, bounded(limit)))
                .stream().map(this::toBehavior).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BehaviorEvent> findRecentBySession(UUID sessionId, int limit) {
        return events.findBySessionIdOrderByCreatedAtDesc(sessionId.toString(), PageRequest.of(0, bounded(limit)))
                .stream().map(this::toBehavior).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BehaviorEvent> findByUserUpTo(UUID userId, Instant evaluationTime) {
        return events.findByUserIdAndCreatedAtLessThanEqualOrderByCreatedAtAscIdAsc(userId, evaluationTime)
                .stream().map(this::toBehavior).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BehaviorEvent> findAllUpTo(Instant evaluationTime) {
        return events.findByCreatedAtLessThanEqualOrderByCreatedAtAscIdAsc(evaluationTime)
                .stream().map(this::toBehavior).toList();
    }

    @Override
    @Transactional
    public MergeResult merge(UUID userId, UUID sessionId) {
        return new MergeResult(events.mergeGuestEvents(userId, sessionId.toString()));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Set<UUID> findPurchasedProductIds(UUID userId) {
        return java.util.Set.copyOf(jdbc.queryForList("""
                SELECT DISTINCT product_id FROM user_events
                WHERE user_id=? AND event_type='PURCHASE' AND product_id IS NOT NULL
                """, UUID.class, userId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findUsersWithBehavior(Instant evaluationTime) {
        return jdbc.queryForList("""
                SELECT DISTINCT e.user_id FROM user_events e JOIN users u ON u.id=e.user_id
                WHERE e.created_at<=? AND u.status='ACTIVE' ORDER BY e.user_id
                """, UUID.class, java.sql.Timestamp.from(evaluationTime));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasBehaviorEvents(Instant evaluationTime) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM user_events WHERE created_at<=?)", Boolean.class,
                java.sql.Timestamp.from(evaluationTime)));
    }

    private int bounded(int limit) { return Math.max(1, Math.min(limit, 500)); }

    private BehaviorEvent toBehavior(UserEvent event) {
        UUID sessionId = event.getSessionId() == null ? null : UUID.fromString(event.getSessionId());
        return new BehaviorEvent(event.getId(), event.getUserId(), sessionId, event.getEventType(),
                event.getProductId(), event.getCategoryId(), event.getMetadata(), event.getCreatedAt());
    }
}
