package com.conglapdev.fashionecommerce.notification.service;

import com.conglapdev.fashionecommerce.notification.dto.AdminNotificationResponse;
import com.conglapdev.fashionecommerce.notification.dto.AdminNotificationUnreadCount;
import com.conglapdev.fashionecommerce.notification.entity.AdminNotification;
import com.conglapdev.fashionecommerce.notification.entity.AdminNotificationRecipient;
import com.conglapdev.fashionecommerce.notification.repository.*;
import com.conglapdev.fashionecommerce.notification.event.AdminNotificationCreatedEvent;
import com.conglapdev.fashionecommerce.notification.event.AdminNotificationReadEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminNotificationService {
    private final AdminNotificationRepository notifications;
    private final AdminNotificationRecipientRepository recipients;
    private final UserReadPort users;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public AdminNotificationService(AdminNotificationRepository notifications, AdminNotificationRecipientRepository recipients,
            UserReadPort users, Clock clock, ApplicationEventPublisher events) {
        this.notifications = notifications; this.recipients = recipients; this.users = users; this.clock = clock;
        this.events = events;
    }

    @Transactional
    public void create(AdminNotification.Type type, String title, String content, String refType, UUID refId, String eventId) {
        UUID id = UUID.randomUUID();
        var now = clock.instant();
        if (notifications.insertIfAbsent(id, type.name(), title, content, refType, refId, eventId, now) == 0) return;
        var notification = notifications.getReferenceById(id);
        var adminIds = users.findAdminUserIds().stream().distinct().toList();
        recipients.saveAll(adminIds.stream()
                .map(adminId -> new AdminNotificationRecipient(notification, adminId, now)).toList());
        events.publishEvent(new AdminNotificationCreatedEvent(adminIds,
                new AdminNotificationResponse(id, type, title, content, refType, refId, now, false, null)));
    }

    public PageResponse<AdminNotificationResponse> list(UUID adminId, int page, int size, boolean unreadOnly) {
        if (page < 0 || size < 1 || size > 100) throw new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid page or size");
        return PageResponse.from(recipients.list(adminId, unreadOnly, PageRequest.of(page, size)).map(AdminNotificationResponse::from));
    }

    public AdminNotificationUnreadCount unreadSummary(UUID adminId) {
        var byType = new java.util.EnumMap<AdminNotification.Type, Long>(AdminNotification.Type.class);
        for (var type : AdminNotification.Type.values()) byType.put(type, 0L);
        for (var row : recipients.countUnreadByType(adminId)) byType.put(row.getType(), row.getUnreadCount());
        return new AdminNotificationUnreadCount(byType.values().stream().mapToLong(Long::longValue).sum(), byType);
    }

    public long unreadCount(UUID adminId) { return unreadSummary(adminId).count(); }

    @Transactional
    public void markRead(UUID adminId, UUID notificationId) {
        int changed = recipients.markRead(adminId, notificationId, clock.instant());
        if (changed == 0
                && !recipients.existsByAdminIdAndNotificationId(adminId, notificationId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "ADMIN_NOTIFICATION_NOT_FOUND", "Notification not found");
        }
        if (changed > 0) events.publishEvent(new AdminNotificationReadEvent(adminId));
    }

    @Transactional
    public void markAllRead(UUID adminId) {
        if (recipients.markAllRead(adminId, clock.instant()) > 0) events.publishEvent(new AdminNotificationReadEvent(adminId));
    }
}
