package com.conglapdev.fashionecommerce.notification.dto;

import com.conglapdev.fashionecommerce.notification.entity.AdminNotification;
import com.conglapdev.fashionecommerce.notification.entity.AdminNotificationRecipient;
import java.time.Instant;
import java.util.UUID;

public record AdminNotificationResponse(UUID id, AdminNotification.Type type, String title, String content,
        String refType, UUID refId, Instant createdAt, boolean isRead, Instant readAt) {
    public static AdminNotificationResponse from(AdminNotificationRecipient recipient) {
        var n = recipient.getNotification();
        return new AdminNotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getContent(),
                n.getRefType(), n.getRefId(), n.getCreatedAt(), recipient.isRead(), recipient.getReadAt());
    }
}
