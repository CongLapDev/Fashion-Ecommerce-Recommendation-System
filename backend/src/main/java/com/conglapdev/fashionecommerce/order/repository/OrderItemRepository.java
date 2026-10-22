package com.conglapdev.fashionecommerce.order.repository;

import com.conglapdev.fashionecommerce.order.entity.OrderItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {
    @Query("select i.order.id, sum(i.quantity) from OrderItem i where i.order.id in :ids group by i.order.id")
    List<Object[]> sumQuantitiesByOrderIds(@Param("ids") List<UUID> ids);
    List<OrderItem> findByOrderIdOrderById(UUID orderId);

    @Query("""
        SELECT oi.id
        FROM OrderItem oi
        JOIN oi.order o
        WHERE o.userId = :userId
          AND o.status IN (com.conglapdev.fashionecommerce.order.domain.OrderStatus.DELIVERED,
                           com.conglapdev.fashionecommerce.order.domain.OrderStatus.COMPLETED)
          AND oi.productId = :productId
        ORDER BY o.orderedAt DESC
    """)
    List<UUID> findEligibleOrderItemIds(
            @Param("userId") UUID userId,
            @Param("productId") UUID productId);

    @Query("""
        SELECT COUNT(oi) > 0
        FROM OrderItem oi
        JOIN oi.order o
        WHERE o.userId = :userId
          AND oi.id = :orderItemId
          AND oi.productId = :productId
          AND o.status IN (com.conglapdev.fashionecommerce.order.domain.OrderStatus.DELIVERED,
                           com.conglapdev.fashionecommerce.order.domain.OrderStatus.COMPLETED)
    """)
    boolean isOrderItemEligible(
            @Param("userId") UUID userId,
            @Param("productId") UUID productId,
            @Param("orderItemId") UUID orderItemId);
}
