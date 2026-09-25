package com.conglapdev.fashionecommerce.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    public enum Type {
        ORDER_STATUS, PROMOTION, SYSTEM
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Type type;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(name = "ref_type", length = 30)
    private String refType;

    @Column(name = "ref_id")
    private UUID refId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(UUID userId, Type type, String title, String content,
                        String refType, UUID refId) {
        this.userId = userId;
        this.type = type;
        this.title = title;
        this.content = content;
        this.refType = refType;
        this.refId = refId;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }

    public UUID getUserId() { return userId; }

    public Type getType() { return type; }

    public String getTitle() { return title; }

    public String getContent() { return content; }

    public boolean isRead() { return read; }

    public String getRefType() { return refType; }

    public UUID getRefId() { return refId; }

    public Instant getCreatedAt() { return createdAt; }

    public Instant getReadAt() { return readAt; }

    public void markAsRead() {
        this.read = true;
        this.readAt = Instant.now();
    }
}
