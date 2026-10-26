package com.conglapdev.fashionecommerce.notification.dto;

import com.conglapdev.fashionecommerce.notification.entity.AdminNotification;
import java.util.Map;

public record AdminNotificationUnreadCount(long count, Map<AdminNotification.Type, Long> byType) { }
