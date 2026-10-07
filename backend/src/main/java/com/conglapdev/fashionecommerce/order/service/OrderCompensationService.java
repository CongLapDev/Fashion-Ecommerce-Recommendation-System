package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.cart.service.CartService;
import com.conglapdev.fashionecommerce.inventory.service.InventoryFacade;
import com.conglapdev.fashionecommerce.inventory.service.StockRequest;
import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.repository.OrderRepository;
import com.conglapdev.fashionecommerce.promotion.service.PromotionService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderCompensationService {
    private final OrderRepository orders;
    private final InventoryFacade inventory;
    private final PromotionService promotions;
    private final CartService carts;
    private final UserReadPort users;
    private final RabbitMQProducer events;
    private final Clock clock;

    public OrderCompensationService(OrderRepository orders, InventoryFacade inventory,
            PromotionService promotions, CartService carts, UserReadPort users,
            RabbitMQProducer events, Clock clock) {
        this.orders = orders;
        this.inventory = inventory;
        this.promotions = promotions;
        this.carts = carts;
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void compensatePaymentFailure(PlacedOrder placed) {
        var order = orders.findByIdForUpdate(placed.id()).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.PENDING) return;
        order.changeStatus(OrderStatus.CANCELLED);
        var now = clock.instant();
        order.addHistory(OrderStatus.CANCELLED, "Payment provider initialization failed", null, now);
        inventory.releaseAll(placed.originalCart().stream()
                .map(item -> new StockRequest(item.variantId(), item.quantity())).toList());
        if (order.getCouponCode() != null) promotions.revertUsage(order.getCouponCode());
        carts.restoreAfterFailedCheckout(order.getUserId(), placed.originalCart());
        String email = users.findById(order.getUserId()).map(UserReadPort.UserSnapshot::email).orElse(placed.appUser());
        events.publish(RabbitMQConfig.RK_ORDER_STATUS_CHANGED,
                new OrderStatusChangedMessage(order.getId(), order.getUserId(), email,
                        OrderStatus.PENDING.name(), OrderStatus.CANCELLED.name(), now));
    }
}
