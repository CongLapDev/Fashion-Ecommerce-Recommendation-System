package com.conglapdev.fashionecommerce.order.repository;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.entity.Order;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    Page<Order> findByUserId(UUID userId, Pageable pageable);
    Page<Order> findByUserIdAndStatus(UUID userId, OrderStatus status, Pageable pageable);
    Optional<Order> findByIdAndUserId(UUID id, UUID userId);

    @Query("""
            select o from Order o
            where (:status is null or o.status = :status)
              and (:paymentStatus is null or o.paymentStatus = :paymentStatus)
              and (:search is null or lower(o.orderNumber) like lower(concat('%', :search, '%')))
            """)
    Page<Order> findForAdmin(
            @Param("status") OrderStatus status,
            @Param("paymentStatus") PaymentStatus paymentStatus,
            @Param("search") String search,
            Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id and o.userId = :userId")
    Optional<Order> findOwnedByIdForUpdate(@Param("id") UUID id, @Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from Order o
            where o.paymentMethod = :paymentMethod
              and o.paymentStatus = :paymentStatus
              and o.status = :status
              and o.orderedAt < :cutoff
            order by o.orderedAt, o.id
            """)
    List<Order> findExpirableForUpdate(
            @Param("paymentMethod") PaymentMethod paymentMethod,
            @Param("paymentStatus") PaymentStatus paymentStatus,
            @Param("status") OrderStatus status,
            @Param("cutoff") Instant cutoff);
}
