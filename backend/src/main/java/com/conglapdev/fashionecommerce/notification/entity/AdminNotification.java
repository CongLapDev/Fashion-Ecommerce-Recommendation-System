package com.conglapdev.fashionecommerce.notification.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "admin_notifications")
public class AdminNotification {
    public enum Type { ORDER_NEEDS_ACTION, RETURN_REQUESTED, REVIEW_PENDING, LOW_STOCK_ALERT }

    @Id private UUID id;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 50) private Type type;
    @Column(nullable = false, length = 255) private String title;
    @Column(columnDefinition = "TEXT") private String content;
    @Column(name = "ref_type", length = 30) private String refType;
    @Column(name = "ref_id") private UUID refId;
    @Column(name = "source_event_id", nullable = false, unique = true, length = 100) private String sourceEventId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected AdminNotification() { }
    public UUID getId() { return id; }
    public Type getType() { return type; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getRefType() { return refType; }
    public UUID getRefId() { return refId; }
    public Instant getCreatedAt() { return createdAt; }
}
