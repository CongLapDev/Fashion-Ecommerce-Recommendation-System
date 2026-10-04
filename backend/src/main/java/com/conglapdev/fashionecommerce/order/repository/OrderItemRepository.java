package com.conglapdev.fashionecommerce.order.repository;

import com.conglapdev.fashionecommerce.order.entity.OrderItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {
    List<OrderItem> findByOrderIdOrderById(UUID orderId);
}
