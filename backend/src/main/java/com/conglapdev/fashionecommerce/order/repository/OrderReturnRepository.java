package com.conglapdev.fashionecommerce.order.repository;

import com.conglapdev.fashionecommerce.order.domain.ReturnStatus;
import com.conglapdev.fashionecommerce.order.entity.OrderReturn;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

public interface OrderReturnRepository extends JpaRepository<OrderReturn, UUID>, JpaSpecificationExecutor<OrderReturn> {
    @Override
    @EntityGraph(attributePaths = "order")
    Page<OrderReturn> findAll(Specification<OrderReturn> specification, Pageable pageable);

    Optional<OrderReturn> findByOrderId(UUID orderId);
    long countByStatus(ReturnStatus status);

    @Query("select r.order.id from OrderReturn r where r.id = :id")
    Optional<UUID> findOrderId(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from OrderReturn r where r.id = :id")
    Optional<OrderReturn> findByIdForUpdate(@Param("id") UUID id);
}
