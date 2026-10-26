package com.conglapdev.fashionecommerce.notification.event;

import com.conglapdev.fashionecommerce.notification.dto.AdminNotificationResponse;
import java.util.List;
import java.util.UUID;

public record AdminNotificationCreatedEvent(List<UUID> adminIds, AdminNotificationResponse notification) {
    public AdminNotificationCreatedEvent { adminIds = List.copyOf(adminIds); }
}
