package com.conglapdev.fashionecommerce.notification.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "admin_notification_recipients", uniqueConstraints = @UniqueConstraint(columnNames = {"notification_id", "admin_id"}))
public class AdminNotificationRecipient {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notification_id", nullable = false) private AdminNotification notification;
    @Column(name = "admin_id", nullable = false) private UUID adminId;
    @Column(name = "is_read", nullable = false) private boolean read;
    @Column(name = "read_at") private Instant readAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected AdminNotificationRecipient() { }
    public AdminNotificationRecipient(AdminNotification notification, UUID adminId, Instant createdAt) {
        this.id = UUID.randomUUID(); this.notification = notification; this.adminId = adminId; this.createdAt = createdAt;
    }
    public AdminNotification getNotification() { return notification; }
    public boolean isRead() { return read; }
    public Instant getReadAt() { return readAt; }
}
