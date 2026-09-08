package com.conglapdev.fashionecommerce.notification.entity;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationTest {

    @Test
    void constructorSetsFields() {
        UUID userId = UUID.randomUUID();
        UUID refId = UUID.randomUUID();
        var notification = new Notification(userId, Notification.Type.ORDER_STATUS,
                "Test Title", "Test Content", "ORDER", refId);

        assertThat(notification.getUserId()).isEqualTo(userId);
        assertThat(notification.getType()).isEqualTo(Notification.Type.ORDER_STATUS);
        assertThat(notification.getTitle()).isEqualTo("Test Title");
        assertThat(notification.getContent()).isEqualTo("Test Content");
        assertThat(notification.isRead()).isFalse();
        assertThat(notification.getRefType()).isEqualTo("ORDER");
        assertThat(notification.getRefId()).isEqualTo(refId);
        assertThat(notification.getCreatedAt()).isNotNull();
        assertThat(notification.getReadAt()).isNull();
    }

    @Test
    void markAsReadSetsFields() {
        var notification = new Notification(UUID.randomUUID(), Notification.Type.SYSTEM,
                "Title", "Content", null, null);

        notification.markAsRead();

        assertThat(notification.isRead()).isTrue();
        assertThat(notification.getReadAt()).isNotNull();
    }

    @Test
    void idDefaultsToNullBeforePersistence() {
        var notification = new Notification(UUID.randomUUID(), Notification.Type.PROMOTION,
                "Title", "Content", null, null);

        assertThat(notification.getId()).isNull();
    }
}
