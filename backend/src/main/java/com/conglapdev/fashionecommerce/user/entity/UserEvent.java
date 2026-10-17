package com.conglapdev.fashionecommerce.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "user_events")
public class UserEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "session_id", length = 64)
    private String sessionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private UserEventType eventType;

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "category_id")
    private UUID categoryId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> metadata = new HashMap<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UserEvent() {}

    public UserEvent(
            UUID userId,
            UUID sessionId,
            UserEventType eventType,
            UUID productId,
            UUID categoryId,
            Map<String, Object> metadata,
            Instant createdAt) {
        this.userId = userId;
        this.sessionId = sessionId == null ? null : sessionId.toString();
        this.eventType = eventType;
        this.productId = productId;
        this.categoryId = categoryId;
        this.metadata = metadata == null ? new HashMap<>() : new HashMap<>(metadata);
        this.createdAt = createdAt;
    }

    @PrePersist
    void initializeCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getSessionId() { return sessionId; }
    public UserEventType getEventType() { return eventType; }
    public UUID getProductId() { return productId; }
    public UUID getCategoryId() { return categoryId; }
    public Map<String, Object> getMetadata() { return Map.copyOf(metadata); }
    public Instant getCreatedAt() { return createdAt; }
}
