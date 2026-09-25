package com.conglapdev.fashionecommerce.notification.service;

import com.conglapdev.fashionecommerce.notification.dto.NotificationResponse;
import com.conglapdev.fashionecommerce.notification.entity.Notification;
import com.conglapdev.fashionecommerce.notification.repository.NotificationRepository;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final String UNREAD_KEY_PREFIX = "notif:unread:";
    private static final long UNREAD_CACHE_TTL_MINUTES = 5;

    private final NotificationRepository notificationRepository;
    private final StringRedisTemplate redisTemplate;

    public NotificationService(NotificationRepository notificationRepository,
                               StringRedisTemplate redisTemplate) {
        this.notificationRepository = notificationRepository;
        this.redisTemplate = redisTemplate;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getNotifications(UUID userId, int page, int size) {
        var pageable = org.springframework.data.domain.PageRequest.of(page, size);
        var result = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return PageResponse.from(result.map(NotificationResponse::from));
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(UUID userId) {
        String key = UNREAD_KEY_PREFIX + userId;
        String cached = redisTemplate.opsForValue().get(key);
        if (cached != null) {
            return Long.parseLong(cached);
        }
        long count = notificationRepository.countByUserIdAndReadFalse(userId);
        redisTemplate.opsForValue().set(key, String.valueOf(count),
                java.time.Duration.ofMinutes(UNREAD_CACHE_TTL_MINUTES));
        return count;
    }

    @Transactional
    public void markAsRead(UUID userId, UUID notificationId) {
        var notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new RuntimeException("Notification not found: " + notificationId));
        if (!notification.getUserId().equals(userId)) {
            throw new RuntimeException("Notification does not belong to user: " + notificationId);
        }
        if (!notification.isRead()) {
            notification.markAsRead();
            notificationRepository.save(notification);
            invalidateUnreadCache(userId);
            log.debug("Notification {} marked as read for user {}", notificationId, userId);
        }
    }

    @Transactional
    public void markAllAsRead(UUID userId) {
        int updated = notificationRepository.markAllAsRead(userId, Instant.now());
        if (updated > 0) {
            invalidateUnreadCache(userId);
            log.debug("Marked {} notifications as read for user {}", updated, userId);
        }
    }

    private void invalidateUnreadCache(UUID userId) {
        redisTemplate.delete(UNREAD_KEY_PREFIX + userId);
    }
}
