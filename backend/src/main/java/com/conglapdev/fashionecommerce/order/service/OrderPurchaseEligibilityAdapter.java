package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.order.repository.OrderItemRepository;
import com.conglapdev.fashionecommerce.shared.read.PurchaseEligibilityReader;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrderPurchaseEligibilityAdapter implements PurchaseEligibilityReader {

    private final OrderItemRepository orderItemRepository;

    public OrderPurchaseEligibilityAdapter(OrderItemRepository orderItemRepository) {
        this.orderItemRepository = orderItemRepository;
    }

    @Override
    public List<UUID> findEligibleOrderItemIds(UUID userId, UUID productId) {
        if (userId == null || productId == null) {
            return List.of();
        }
        return orderItemRepository.findEligibleOrderItemIds(userId, productId);
    }

    @Override
    public boolean isOrderItemEligible(UUID userId, UUID productId, UUID orderItemId) {
        if (userId == null || productId == null || orderItemId == null) {
            return false;
        }
        return orderItemRepository.isOrderItemEligible(userId, productId, orderItemId);
    }
}
