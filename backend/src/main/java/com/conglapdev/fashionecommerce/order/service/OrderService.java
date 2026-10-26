package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.inventory.service.InventoryFacade;
import com.conglapdev.fashionecommerce.inventory.service.StockRequest;
import com.conglapdev.fashionecommerce.order.domain.OrderStateMachine;
import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.dto.CancelOrderRequest;
import com.conglapdev.fashionecommerce.order.dto.OrderDetailResponse;
import com.conglapdev.fashionecommerce.order.dto.OrderHistoryResponse;
import com.conglapdev.fashionecommerce.order.dto.OrderItemResponse;
import com.conglapdev.fashionecommerce.order.dto.OrderSummaryResponse;
import com.conglapdev.fashionecommerce.order.dto.ShippingAddressResponse;
import com.conglapdev.fashionecommerce.order.dto.UpdateOrderStatusRequest;
import com.conglapdev.fashionecommerce.order.dto.AdminOrderSummaryResponse;
import com.conglapdev.fashionecommerce.order.dto.OrderWorkQueueResponse;
import com.conglapdev.fashionecommerce.order.entity.Order;
import com.conglapdev.fashionecommerce.order.entity.OrderItem;
import com.conglapdev.fashionecommerce.order.entity.OrderStatusHistory;
import com.conglapdev.fashionecommerce.order.repository.OrderItemRepository;
import com.conglapdev.fashionecommerce.order.repository.OrderRepository;
import com.conglapdev.fashionecommerce.order.repository.OrderStatusHistoryRepository;
import com.conglapdev.fashionecommerce.promotion.service.PromotionService;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import com.conglapdev.fashionecommerce.shared.payment.PaymentCallbackHandler;
import com.conglapdev.fashionecommerce.shared.payment.PaymentFailedResult;
import com.conglapdev.fashionecommerce.shared.payment.PaymentReferenceReader;
import com.conglapdev.fashionecommerce.shared.payment.PaymentResult;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService implements PaymentCallbackHandler {
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final OrderStatusHistoryRepository history;
    private final OrderStateMachine stateMachine;
    private final InventoryFacade inventory;
    private final PromotionService promotions;
    private final UserReadPort users;
    private final RabbitMQProducer events;
    private final PaymentReferenceReader paymentReferences;
    private final Clock clock;

    public OrderService(OrderRepository orders, OrderItemRepository items,
            OrderStatusHistoryRepository history, OrderStateMachine stateMachine,
            InventoryFacade inventory, PromotionService promotions, UserReadPort users, RabbitMQProducer events,
            PaymentReferenceReader paymentReferences, Clock clock) {
        this.orders = orders;
        this.items = items;
        this.history = history;
        this.stateMachine = stateMachine;
        this.inventory = inventory;
        this.promotions = promotions;
        this.users = users;
        this.events = events;
        this.paymentReferences = paymentReferences;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> list(UUID userId, OrderStatus status, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "orderedAt"));
        var result = status == null ? orders.findByUserId(userId, pageable)
                : orders.findByUserIdAndStatus(userId, status, pageable);
        return PageResponse.from(result.map(OrderService::summary));
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse get(UUID userId, UUID orderId) {
        Order order = orders.findByIdAndUserId(orderId, userId).orElseThrow(OrderService::notFound);
        return detail(order, items.findByOrderIdOrderById(orderId),
                history.findByOrderIdOrderByCreatedAtAsc(orderId));
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> listAll(OrderStatus status, PaymentStatus paymentStatus,
            String search, int page, int size) {
        return listAll(status, paymentStatus, null, search, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> listAll(OrderStatus status, PaymentStatus paymentStatus,
            PaymentMethod paymentMethod, String search, int page, int size) {
        return PageResponse.from(filteredOrders(status, paymentStatus, paymentMethod, search, page, size, false)
                .map(OrderService::summary));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminOrderSummaryResponse> listForWorkbench(OrderStatus status, PaymentStatus paymentStatus,
            PaymentMethod paymentMethod, String search, int page, int size, boolean oldestFirst) {
        var result = filteredOrders(status, paymentStatus, paymentMethod, search, page, size, oldestFirst);
        var quantities = new java.util.HashMap<UUID, Long>();
        if (!result.isEmpty()) {
            for (Object[] row : items.sumQuantitiesByOrderIds(result.stream().map(Order::getId).toList())) {
                quantities.put((UUID) row[0], ((Number) row[1]).longValue());
            }
        }
        return PageResponse.from(result.map(o -> new AdminOrderSummaryResponse(o.getId(), o.getOrderNumber(),
                o.getStatus(), o.getPaymentStatus(), o.getPaymentMethod(), o.getTotalAmount(), o.getOrderedAt(),
                o.getShippingName(), o.getShippingPhone(), quantities.getOrDefault(o.getId(), 0L))));
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public OrderWorkQueueResponse workQueue() {
        long cod = 0, confirmed = 0, processing = 0, shipped = 0, total = 0;
        for (Object[] row : orders.countWorkQueue()) {
            long count = ((Number) row[2]).longValue();
            total += count;
            var status = (OrderStatus) row[0];
            if (status == OrderStatus.PENDING && row[1] == PaymentMethod.COD) cod += count;
            if (status == OrderStatus.CONFIRMED) confirmed += count;
            if (status == OrderStatus.PROCESSING) processing += count;
            if (status == OrderStatus.SHIPPED) shipped += count;
        }
        return new OrderWorkQueueResponse(cod, confirmed, processing, shipped, total,
                orders.findFirstByOrderByOrderedAtDescIdDesc().map(Order::getId).orElse(null));
    }

    private org.springframework.data.domain.Page<Order> filteredOrders(OrderStatus status, PaymentStatus paymentStatus,
            PaymentMethod paymentMethod, String search, int page, int size, boolean oldestFirst) {
        var direction = oldestFirst ? Sort.Direction.ASC : Sort.Direction.DESC;
        var pageable = PageRequest.of(page, size, Sort.by(direction, "orderedAt").and(Sort.by(direction, "id")));
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        Specification<Order> filter = (root, query, criteriaBuilder) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (status != null) predicates.add(criteriaBuilder.equal(root.get("status"), status));
            if (paymentMethod != null) predicates.add(criteriaBuilder.equal(root.get("paymentMethod"), paymentMethod));
            if (paymentStatus != null) {
                predicates.add(criteriaBuilder.equal(root.get("paymentStatus"), paymentStatus));
            }
            if (normalizedSearch != null) {
                String term = java.text.Normalizer.normalize(normalizedSearch.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                        .replaceAll("\\p{M}+", "").replace('đ', 'd');
                String pattern = "%" + term.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("orderNumber")), pattern, '!'),
                        criteriaBuilder.like(criteriaBuilder.function("unaccent", String.class,
                                criteriaBuilder.lower(root.get("shippingName"))), pattern, '!'),
                        criteriaBuilder.like(root.get("shippingPhone"), pattern, '!')));
            }
            return criteriaBuilder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return orders.findAll(filter, pageable);
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse getAdmin(UUID orderId) {
        Order order = orders.findById(orderId).orElseThrow(OrderService::notFound);
        return detail(order, items.findByOrderIdOrderById(orderId),
                history.findByOrderIdOrderByCreatedAtAsc(orderId));
    }

    @Transactional
    public OrderDetailResponse updateStatus(UUID adminId, UUID orderId, UpdateOrderStatusRequest request) {
        Order order = orders.findByIdForUpdate(orderId).orElseThrow(OrderService::notFound);
        OrderStatus previous = order.getStatus();
        OrderStatus next = request.status();
        if (request.expectedStatus() != null && request.expectedStatus() != previous) {
            throw new AppException(HttpStatus.CONFLICT, "ORDER_STATUS_CONFLICT", "Order changed; refresh before updating");
        }
        if (next != OrderStatus.CANCELLED && order.getPaymentMethod() == PaymentMethod.ZALOPAY
                && order.getPaymentStatus() != PaymentStatus.PAID) {
            throw new AppException(HttpStatus.CONFLICT, "ORDER_PAYMENT_NOT_PAID", "Wait for verified payment before fulfillment");
        }
        stateMachine.requireAdminTransition(previous, next);
        var orderItems = items.findByOrderIdOrderById(orderId);

        if (next == OrderStatus.CANCELLED) {
            inventory.releaseAll(orderItems.stream()
                    .map(item -> new StockRequest(item.getVariantId(), item.getQuantity())).toList());
            if (order.getCouponCode() != null) promotions.revertUsage(order.getCouponCode());
            if (order.getPaymentStatus() == PaymentStatus.PAID) {
                order.markRefunded();
                var reference = paymentReferences.findByOrderId(orderId).orElse(null);
                warnManualRefundRequired(order,
                        reference == null ? "missing" : reference.appTransId(),
                        reference == null ? order.getTotalAmount() : reference.amount());
            }
        } else if (next == OrderStatus.DELIVERED) {
            inventory.consumeReservedAll(orderItems.stream()
                    .map(item -> new StockRequest(item.getVariantId(), item.getQuantity())).toList());
            if (order.getPaymentMethod() == PaymentMethod.COD) order.markPaid(clock.instant());
        }

        order.changeStatus(next);
        var now = clock.instant();
        order.addHistory(next, adminNote(request.note(), next), adminId, now);
        publishStatus(order, previous, now);
        orders.flush();
        return detail(order, orderItems, history.findByOrderIdOrderByCreatedAtAsc(orderId));
    }

    @Transactional
    public OrderDetailResponse cancel(UUID userId, UUID orderId, CancelOrderRequest request) {
        Order order = orders.findOwnedByIdForUpdate(orderId, userId).orElseThrow(OrderService::notFound);
        stateMachine.requireCustomerCancellation(order.getStatus());
        OrderStatus previous = order.getStatus();
        var orderItems = items.findByOrderIdOrderById(orderId);
        inventory.releaseAll(orderItems.stream()
                .map(item -> new StockRequest(item.getVariantId(), item.getQuantity())).toList());
        if (order.getCouponCode() != null) promotions.revertUsage(order.getCouponCode());
        order.changeStatus(OrderStatus.CANCELLED);
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            order.markRefunded();
            var reference = paymentReferences.findByOrderId(orderId).orElse(null);
            warnManualRefundRequired(order,
                    reference == null ? "missing" : reference.appTransId(),
                    reference == null ? order.getTotalAmount() : reference.amount());
        }
        var now = clock.instant();
        order.addHistory(OrderStatus.CANCELLED, cancellationNote(request.reason()), userId, now);
        publishStatus(order, previous, now);
        orders.flush();
        return detail(order, orderItems, history.findByOrderIdOrderByCreatedAtAsc(orderId));
    }

    @Override
    @Transactional
    public void paymentCompleted(PaymentResult result) {
        Order order = orders.findByIdForUpdate(result.orderId()).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order was not found"));
        if (order.getTotalAmount().compareTo(result.amount()) != 0) {
            throw new AppException(HttpStatus.CONFLICT, "PAYMENT_AMOUNT_MISMATCH", "Payment amount does not match");
        }
        if (order.getPaymentStatus() == PaymentStatus.PAID || order.getPaymentStatus() == PaymentStatus.REFUNDED) return;
        OrderStatus previous = order.getStatus();
        OrderStatus next = stateMachine.paymentConfirmation(previous);
        if (previous == OrderStatus.CANCELLED) {
            order.markRefunded();
            warnManualRefundRequired(order, result.appTransId(), result.amount());
        } else {
            order.markPaid(result.completedAt());
            order.changeStatus(next);
            order.addHistory(next, "ZaloPay payment confirmed", null, result.completedAt());
            if (next != previous) publishStatus(order, previous, result.completedAt());
        }
        String recipient = email(order.getUserId());
        events.publish(RabbitMQConfig.RK_PAYMENT_COMPLETED,
                new PaymentCompletedMessage(result.paymentId(), order.getId(), order.getUserId(),
                        recipient, result.amount(), "ZALOPAY", result.completedAt(),
                        orderMessage(order, recipient, result.completedAt())));
    }

    @Override
    @Transactional
    public void paymentFailed(PaymentFailedResult result) {
        Order order = orders.findByIdForUpdate(result.orderId()).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order was not found"));
        if (order.getTotalAmount().compareTo(result.amount()) != 0) {
            throw new AppException(HttpStatus.CONFLICT, "PAYMENT_AMOUNT_MISMATCH", "Payment amount does not match");
        }
        if (order.getPaymentStatus() != PaymentStatus.PENDING) return;

        order.markPaymentFailed();
        if (order.getStatus() == OrderStatus.PENDING) {
            var orderItems = items.findByOrderIdOrderById(order.getId());
            inventory.releaseAll(orderItems.stream()
                    .map(item -> new StockRequest(item.getVariantId(), item.getQuantity())).toList());
            if (order.getCouponCode() != null) promotions.revertUsage(order.getCouponCode());
            order.changeStatus(OrderStatus.CANCELLED);
            order.addHistory(OrderStatus.CANCELLED, "ZaloPay payment failed", null, result.failedAt());
            publishStatus(order, OrderStatus.PENDING, result.failedAt());
        }
        orders.flush();
    }

    private static void warnManualRefundRequired(Order order, String appTransId, java.math.BigDecimal amount) {
        log.warn("paid but cancelled, manual refund required, no ZaloPay refund API call "
                        + "[app_trans_id={}, order_number={}, amount={}]",
                appTransId, order.getOrderNumber(), amount);
    }

    private void publishStatus(Order order, OrderStatus previous, java.time.Instant timestamp) {
        events.publish(RabbitMQConfig.RK_ORDER_STATUS_CHANGED,
                new OrderStatusChangedMessage(order.getId(), order.getUserId(), email(order.getUserId()),
                        previous.name(), order.getStatus().name(), timestamp));
    }

    private String email(UUID userId) {
        return users.findById(userId).map(UserReadPort.UserSnapshot::email).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User was not found"));
    }

    private OrderCreatedMessage orderMessage(Order order, String recipient, java.time.Instant timestamp) {
        var summaries = items.findByOrderIdOrderById(order.getId()).stream()
                .map(item -> new OrderCreatedMessage.OrderItemSummary(item.getProductName(), item.getQuantity(),
                        item.getUnitPrice(), item.getImageUrl(), item.getSize(), item.getColor()))
                .toList();
        return new OrderCreatedMessage(order.getId(), order.getUserId(), recipient, order.getOrderNumber(),
                order.getStatus().name(), order.getPaymentMethod().name(), order.getSubtotal(),
                order.getShippingFee(), order.getDiscountAmount(), order.getTotalAmount(), summaries, timestamp);
    }

    private static OrderSummaryResponse summary(Order order) {
        return new OrderSummaryResponse(order.getId(), order.getOrderNumber(), order.getStatus(),
                order.getPaymentStatus(), order.getPaymentMethod(), order.getTotalAmount(), order.getOrderedAt());
    }

    private OrderDetailResponse detail(Order order,
            java.util.List<OrderItem> items, java.util.List<OrderStatusHistory> history) {
        var address = new ShippingAddressResponse(order.getShippingName(), order.getShippingPhone(),
                order.getShippingProvince(), order.getShippingDistrict(), order.getShippingWard(),
                order.getShippingStreet());
        return new OrderDetailResponse(order.getId(), order.getOrderNumber(), order.getStatus(),
                order.getPaymentStatus(), order.getPaymentMethod(), order.getShippingMethod(), address,
                order.getSubtotal(), order.getShippingFee(), order.getDiscountAmount(), order.getTotalAmount(),
                order.getCouponCode(), order.getNotes(), order.getOrderedAt(),
                resumablePaymentUrl(order),
                items.stream().map(OrderService::item).toList(),
                history.stream().map(OrderService::history).toList());
    }

    private String resumablePaymentUrl(Order order) {
        if (order.getPaymentMethod() != PaymentMethod.ZALOPAY
                || order.getStatus() != OrderStatus.PENDING
                || order.getPaymentStatus() != PaymentStatus.PENDING) {
            return null;
        }
        return paymentReferences.findByOrderId(order.getId())
                .map(PaymentReferenceReader.PaymentReference::paymentUrl)
                .orElse(null);
    }

    private static OrderItemResponse item(OrderItem item) {
        return new OrderItemResponse(item.getId(), item.getVariantId(), item.getProductId(), item.getProductName(), item.getSku(),
                item.getSize(), item.getColor(), item.getImageUrl(), item.getUnitPrice(), item.getQuantity(),
                item.getSubtotal());
    }

    private static OrderHistoryResponse history(OrderStatusHistory entry) {
        return new OrderHistoryResponse(entry.getId(), entry.getStatus(), entry.getNote(),
                entry.getChangedBy(), entry.getCreatedAt());
    }

    private static String cancellationNote(String reason) {
        return reason == null || reason.isBlank() ? "Cancelled by customer" : reason.trim();
    }

    private static String adminNote(String note, OrderStatus status) {
        return note == null || note.isBlank() ? "Updated by admin to " + status.name() : note.trim();
    }

    private static AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order was not found");
    }
}
