package com.conglapdev.fashionecommerce.notification.repository;

import com.conglapdev.fashionecommerce.notification.entity.AdminNotification;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface AdminNotificationRepository extends JpaRepository<AdminNotification, UUID> {
    // A check-then-save is insufficient when two deliveries are consumed concurrently.
    @Modifying
    @Query(value = """
        INSERT INTO admin_notifications (id, type, title, content, ref_type, ref_id, source_event_id, created_at)
        VALUES (:id, :type, :title, :content, :refType, :refId, :eventId, :createdAt)
        ON CONFLICT (source_event_id) DO NOTHING
        """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("type") String type, @Param("title") String title,
            @Param("content") String content, @Param("refType") String refType, @Param("refId") UUID refId,
            @Param("eventId") String eventId, @Param("createdAt") Instant createdAt);
}
