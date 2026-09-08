package com.conglapdev.fashionecommerce.notification.service;

import com.conglapdev.fashionecommerce.notification.entity.Notification;
import com.conglapdev.fashionecommerce.notification.repository.NotificationRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void markAsRead_updatesNotification() {
        UUID userId = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();
        var notification = new Notification(userId, Notification.Type.SYSTEM,
                "Title", "Content", null, null);
        when(notificationRepository.findById(notifId)).thenReturn(Optional.of(notification));
        when(redisTemplate.delete(any(String.class))).thenReturn(true);

        notificationService.markAsRead(userId, notifId);

        assertThat(notification.isRead()).isTrue();
        assertThat(notification.getReadAt()).isNotNull();
        verify(notificationRepository).save(notification);
    }

    @Test
    void markAsRead_throwsWhenNotOwned() {
        UUID userId = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();
        var notification = new Notification(UUID.randomUUID(), Notification.Type.SYSTEM,
                "Title", "Content", null, null);
        when(notificationRepository.findById(notifId)).thenReturn(Optional.of(notification));

        assertThatThrownBy(() -> notificationService.markAsRead(userId, notifId))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("does not belong to user");
    }

    @Test
    void markAsRead_throwsWhenNotFound() {
        UUID notifId = UUID.randomUUID();
        when(notificationRepository.findById(notifId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.markAsRead(UUID.randomUUID(), notifId))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void markAsRead_skipsIfAlreadyRead() {
        UUID userId = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();
        var notification = new Notification(userId, Notification.Type.SYSTEM,
                "Title", "Content", null, null);
        notification.markAsRead();
        when(notificationRepository.findById(notifId)).thenReturn(Optional.of(notification));

        notificationService.markAsRead(userId, notifId);

        verify(notificationRepository, never()).save(any());
    }

    @Test
    void getUnreadCount_returnsCachedValue() {
        UUID userId = UUID.randomUUID();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("notif:unread:" + userId)).thenReturn("7");

        long count = notificationService.getUnreadCount(userId);

        assertThat(count).isEqualTo(7);
        verify(notificationRepository, never()).countByUserIdAndReadFalse(any());
    }

    @Test
    void getUnreadCount_fallsBackToDBWhenCacheMiss() {
        UUID userId = UUID.randomUUID();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("notif:unread:" + userId)).thenReturn(null);
        when(notificationRepository.countByUserIdAndReadFalse(userId)).thenReturn(3L);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        long count = notificationService.getUnreadCount(userId);

        assertThat(count).isEqualTo(3);
        verify(valueOperations).set(eq("notif:unread:" + userId), eq("3"), any());
    }

    @Test
    void markAllAsRead_invalidatesCache() {
        UUID userId = UUID.randomUUID();
        when(notificationRepository.markAllAsRead(eq(userId), any(Instant.class))).thenReturn(5);
        when(redisTemplate.delete("notif:unread:" + userId)).thenReturn(true);

        notificationService.markAllAsRead(userId);

        verify(notificationRepository).markAllAsRead(eq(userId), any(Instant.class));
        verify(redisTemplate).delete("notif:unread:" + userId);
    }
}
