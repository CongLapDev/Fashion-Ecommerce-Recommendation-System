package com.conglapdev.fashionecommerce.payment.repository;

import com.conglapdev.fashionecommerce.payment.entity.PaymentStatus;
import com.conglapdev.fashionecommerce.payment.entity.PaymentTransaction;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {
    Optional<PaymentTransaction> findByAppTransId(String appTransId);

    @Query(value = "SELECT id FROM orders WHERE id = :orderId FOR UPDATE", nativeQuery = true)
    Optional<UUID> lockOrderById(@Param("orderId") UUID orderId);

    Optional<PaymentTransaction> findByOrderId(UUID orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentTransaction p where p.appTransId = :appTransId")
    Optional<PaymentTransaction> findByAppTransIdForUpdate(@Param("appTransId") String appTransId);

    List<PaymentTransaction> findByStatusAndCreatedAtBeforeOrderByCreatedAt(
            PaymentStatus status, Instant before, Pageable pageable);
}
