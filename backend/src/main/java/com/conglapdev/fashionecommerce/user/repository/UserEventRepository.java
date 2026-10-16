package com.conglapdev.fashionecommerce.user.repository;

import com.conglapdev.fashionecommerce.user.entity.UserEvent;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserEventRepository extends JpaRepository<UserEvent, UUID> {

    boolean existsByEventTypeAndProductIdAndCreatedAtGreaterThanEqualAndUserId(
            UserEventType eventType, UUID productId, Instant since, UUID userId);

    boolean existsByEventTypeAndProductIdAndCreatedAtGreaterThanEqualAndSessionId(
            UserEventType eventType, UUID productId, Instant since, String sessionId);

    List<UserEvent> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    List<UserEvent> findBySessionIdOrderByCreatedAtDesc(String sessionId, Pageable pageable);

    List<UserEvent> findByUserIdAndCreatedAtLessThanEqualOrderByCreatedAtAscIdAsc(UUID userId, Instant evaluationTime);

    List<UserEvent> findByCreatedAtLessThanEqualOrderByCreatedAtAscIdAsc(Instant evaluationTime);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserEvent e set e.userId = :userId where e.sessionId = :sessionId and e.userId is null")
    int mergeGuestEvents(@Param("userId") UUID userId, @Param("sessionId") String sessionId);
}
