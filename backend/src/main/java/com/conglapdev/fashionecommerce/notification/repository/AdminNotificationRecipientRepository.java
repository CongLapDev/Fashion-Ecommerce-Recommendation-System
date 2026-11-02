package com.conglapdev.fashionecommerce.notification.repository;

import com.conglapdev.fashionecommerce.notification.entity.AdminNotificationRecipient;
import com.conglapdev.fashionecommerce.notification.entity.AdminNotification;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface AdminNotificationRecipientRepository extends JpaRepository<AdminNotificationRecipient, UUID> {
    @Query(value = """
        select r from AdminNotificationRecipient r join fetch r.notification n
        where r.adminId = :adminId and (:unreadOnly = false or r.read = false)
        order by n.createdAt desc, n.id desc
        """, countQuery = """
        select count(r) from AdminNotificationRecipient r
        where r.adminId = :adminId and (:unreadOnly = false or r.read = false)
        """
    )
    Page<AdminNotificationRecipient> list(@Param("adminId") UUID adminId, @Param("unreadOnly") boolean unreadOnly, Pageable pageable);
    interface UnreadByType {
        AdminNotification.Type getType();
        long getUnreadCount();
    }

    @Query("select n.type as type, count(r) as unreadCount from AdminNotificationRecipient r join r.notification n "
            + "where r.adminId = :adminId and r.read = false group by n.type")
    java.util.List<UnreadByType> countUnreadByType(@Param("adminId") UUID adminId);
    boolean existsByAdminIdAndNotificationId(UUID adminId, UUID notificationId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AdminNotificationRecipient r set r.read = true, r.readAt = :now where r.adminId = :adminId and r.notification.id = :id and r.read = false")
    int markRead(@Param("adminId") UUID adminId, @Param("id") UUID id, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AdminNotificationRecipient r set r.read = true, r.readAt = :now where r.adminId = :adminId and r.read = false")
    int markAllRead(@Param("adminId") UUID adminId, @Param("now") Instant now);
}
