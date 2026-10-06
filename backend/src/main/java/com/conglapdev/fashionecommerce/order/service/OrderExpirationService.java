package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.inventory.service.InventoryFacade;
import com.conglapdev.fashionecommerce.inventory.service.StockRequest;
import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.repository.OrderItemRepository;
import com.conglapdev.fashionecommerce.order.repository.OrderRepository;
import com.conglapdev.fashionecommerce.promotion.service.PromotionService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderExpirationService {
    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final InventoryFacade inventory;
    private final PromotionService promotions;
    private final UserReadPort users;
    private final RabbitMQProducer events;

    public OrderExpirationService(OrderRepository orders, OrderItemRepository items,
            InventoryFacade inventory, PromotionService promotions, UserReadPort users, RabbitMQProducer events) {
        this.orders = orders;
        this.items = items;
        this.inventory = inventory;
        this.promotions = promotions;
        this.users = users;
        this.events = events;
    }

    @Transactional
    public int expirePendingBefore(Instant cutoff, Instant expiredAt) {
        var expired = orders.findExpirableForUpdate(
                PaymentMethod.ZALOPAY, PaymentStatus.PENDING, OrderStatus.PENDING, cutoff);
        for (var order : expired) {
            var orderItems = items.findByOrderIdOrderById(order.getId());
            inventory.releaseAll(orderItems.stream()
                    .map(item -> new StockRequest(item.getVariantId(), item.getQuantity()))
                    .toList());
            if (order.getCouponCode() != null) promotions.revertUsage(order.getCouponCode());
            order.changeStatus(OrderStatus.CANCELLED);
            order.markPaymentFailed();
            order.addHistory(OrderStatus.CANCELLED, "ZaloPay payment expired", null, expiredAt);
            String email = users.findById(order.getUserId()).map(UserReadPort.UserSnapshot::email)
                    .orElseThrow(() -> new AppException(
                            HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User was not found"));
            events.publish(RabbitMQConfig.RK_ORDER_STATUS_CHANGED,
                    new OrderStatusChangedMessage(order.getId(), order.getUserId(), email,
                            OrderStatus.PENDING.name(), OrderStatus.CANCELLED.name(), expiredAt));
        }
        orders.flush();
        return expired.size();
    }
}
