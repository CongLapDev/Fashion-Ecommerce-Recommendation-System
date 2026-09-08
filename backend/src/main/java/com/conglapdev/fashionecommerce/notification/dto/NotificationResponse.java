package com.conglapdev.fashionecommerce.notification.dto;

import com.conglapdev.fashionecommerce.notification.entity.Notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        Notification.Type type,
        String title,
        String content,
        boolean read,
        String refType,
        UUID refId,
        Instant createdAt,
        Instant readAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getContent(),
                notification.isRead(),
                notification.getRefType(),
                notification.getRefId(),
                notification.getCreatedAt(),
                notification.getReadAt());
    }
}
