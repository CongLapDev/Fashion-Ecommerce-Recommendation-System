package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.inventory.service.InventoryFacade;
import com.conglapdev.fashionecommerce.inventory.service.ReturnItemCommand;
import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.domain.ReturnStatus;
import com.conglapdev.fashionecommerce.order.dto.*;
import com.conglapdev.fashionecommerce.order.entity.Order;
import com.conglapdev.fashionecommerce.order.entity.OrderReturn;
import com.conglapdev.fashionecommerce.order.repository.*;
import com.conglapdev.fashionecommerce.promotion.service.PromotionFacade;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import com.conglapdev.fashionecommerce.shared.messaging.ReturnRequestedMessage;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrderReturnService {
    private static final Duration RETURN_WINDOW = Duration.ofDays(7);
    private final OrderRepository orders;
    private final OrderReturnRepository returns;
    private final OrderStatusHistoryRepository history;
    private final OrderItemRepository items;
    private final InventoryFacade inventory;
    private final PromotionFacade promotions;
    private final OrderService orderDetails;
    private final UserReadPort users;
    private final Clock clock;
    private final RabbitMQProducer events;

    public OrderReturnService(OrderRepository orders, OrderReturnRepository returns, OrderStatusHistoryRepository history,
            OrderItemRepository items, InventoryFacade inventory, PromotionFacade promotions,
            OrderService orderDetails, UserReadPort users, Clock clock, RabbitMQProducer events) {
        this.orders = orders; this.returns = returns; this.history = history; this.items = items;
        this.inventory = inventory; this.promotions = promotions; this.orderDetails = orderDetails;
        this.users = users; this.clock = clock; this.events = events;
    }

    public ReturnEligibilityResponse eligibility(UUID userId, UUID orderId) {
        Order order = owned(userId, orderId);
        return eligibility(order, returns.findByOrderId(orderId).isPresent(), clock.instant());
    }

    @Transactional
    public ReturnSummaryResponse request(UUID userId, UUID orderId, CreateReturnRequest request) {
        Order order = orders.findOwnedByIdForUpdate(orderId, userId).orElseThrow(OrderReturnService::orderNotFound);
        var existing = returns.findByOrderId(orderId);
        if (existing.isPresent()) return summary(existing.get());
        Instant now = clock.instant();
        var eligibility = eligibility(order, false, now);
        if (!eligibility.eligible()) throw new AppException(HttpStatus.CONFLICT, eligibility.reason(), "Order is not eligible for return");
        String reason = text(request.reason());
        if (reason == null || reason.length() > 1000) throw invalid();
        var saved = returns.saveAndFlush(new OrderReturn(order, reason, now));
        events.publish(RabbitMQConfig.RK_RETURN_REQUESTED,
                new ReturnRequestedMessage(saved.getId(), order.getId(), order.getOrderNumber(), now));
        return summary(saved);
    }

    public ReturnSummaryResponse getOwned(UUID userId, UUID orderId) {
        owned(userId, orderId);
        return summary(returns.findByOrderId(orderId).orElseThrow(OrderReturnService::returnNotFound));
    }

    public PageResponse<ReturnSummaryResponse> list(ReturnStatus status, String search, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (search != null && search.length() > 100)) throw invalid();
        String query = text(search);
        UUID searchId = parseId(query);
        Specification<OrderReturn> filter = (root, ignored, builder) -> {
            var state = status == null ? builder.conjunction() : builder.equal(root.get("status"), status);
            if (query == null) return state;
            var order = root.get("order");
            var code = builder.like(builder.lower(order.get("orderNumber")), "%" + escapeLike(query.toLowerCase(java.util.Locale.ROOT)) + "%", '\\');
            return builder.and(state, searchId == null ? code : builder.or(code, builder.equal(order.get("id"), searchId)));
        };
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("requestedAt"), Sort.Order.asc("id")));
        var result = returns.findAll(filter, pageable);
        var customers = users.findByIds(result.getContent().stream().map(OrderReturn::getUserId).distinct().toList());
        return PageResponse.from(result.map(request -> {
            var customer = customers.get(request.getUserId());
            return summary(request, customer == null ? null : customer.fullName());
        }));
    }

    public long pendingCount() { return returns.countByStatus(ReturnStatus.REQUESTED); }

    public ReturnDetailResponse detail(UUID returnId) {
        var request = returns.findById(returnId).orElseThrow(OrderReturnService::returnNotFound);
        var order = orderDetails.getAdmin(request.getOrder().getId());
        var customer = users.findById(request.getUserId()).orElse(null);
        Instant deliveredAt = firstDeliveredAt(order.id());
        return new ReturnDetailResponse(summary(request), order,
                customer == null ? null : customer.fullName(), customer == null ? null : customer.email(),
                order.shippingAddress().phone(), deliveredAt, deliveredAt == null ? null : deliveredAt.plus(RETURN_WINDOW));
    }

    @Transactional
    public ReturnSummaryResponse approve(UUID adminId, UUID returnId, ApproveReturnRequest command) {
        var request = lockOrderThenReturn(returnId);
        String note = text(command.adminNote());
        if (note != null && note.length() > 1000) throw invalid();
        if (alreadyDecided(request, ReturnStatus.APPROVED, note, command.expectedVersion())) return summary(request);
        requireVersion(request, command.expectedVersion());
        request.approve(adminId, note, clock.instant());
        var orderItems = items.findByOrderIdOrderById(request.getOrder().getId());
        if (orderItems.stream().anyMatch(item -> item.getVariantId() == null)) {
            throw new AppException(HttpStatus.CONFLICT, "RETURN_STOCK_REFERENCE_MISSING", "Returned variant reference is missing");
        }
        var lines = orderItems.stream()
                .map(item -> new ReturnItemCommand(item.getVariantId(), item.getQuantity())).toList();
        inventory.restockReturn(returnId, lines);
        promotions.revertCouponUsage(request.getOrder().getId(), returnId);
        returns.flush();
        return summary(request);
    }

    @Transactional
    public ReturnSummaryResponse reject(UUID adminId, UUID returnId, RejectReturnRequest command) {
        var request = lockOrderThenReturn(returnId);
        String reason = text(command.reason());
        if (reason == null || reason.length() > 1000) throw invalid();
        if (alreadyDecided(request, ReturnStatus.REJECTED, reason, command.expectedVersion())) return summary(request);
        requireVersion(request, command.expectedVersion());
        request.reject(adminId, reason, clock.instant());
        returns.flush();
        return summary(request);
    }

    private OrderReturn lockOrderThenReturn(UUID returnId) {
        // Scalar lookup does not hydrate a stale Return before the owning Order is locked.
        UUID orderId = returns.findOrderId(returnId).orElseThrow(OrderReturnService::returnNotFound);
        orders.findByIdForUpdate(orderId).orElseThrow(OrderReturnService::orderNotFound);
        return returns.findByIdForUpdate(returnId).orElseThrow(OrderReturnService::returnNotFound);
    }

    private boolean alreadyDecided(OrderReturn request, ReturnStatus target, String note, Long expectedVersion) {
        if (request.getStatus() == ReturnStatus.REQUESTED) return false;
        if (request.getStatus() == target && Objects.equals(request.getAdminNote(), note)) return true;
        requireVersion(request, expectedVersion);
        throw new AppException(HttpStatus.CONFLICT, "RETURN_ALREADY_DECIDED", "Return has already been decided");
    }

    private void requireVersion(OrderReturn request, Long expectedVersion) {
        if (expectedVersion == null || expectedVersion < 0) throw invalid();
        if (expectedVersion != request.getVersion()) {
            throw new AppException(HttpStatus.CONFLICT, "RETURN_VERSION_CONFLICT", "Return was modified; reload before deciding");
        }
    }

    private ReturnEligibilityResponse eligibility(Order order, boolean exists, Instant now) {
        Instant deliveredAt = firstDeliveredAt(order.getId());
        Instant deadline = deliveredAt == null ? null : deliveredAt.plus(RETURN_WINDOW);
        String reason = null;
        if (exists) reason = "RETURN_ALREADY_EXISTS";
        else if ((order.getStatus() != OrderStatus.DELIVERED && order.getStatus() != OrderStatus.COMPLETED)
                || order.getPaymentStatus() != PaymentStatus.PAID) reason = "RETURN_NOT_ELIGIBLE";
        else if (deliveredAt == null || now.isBefore(deliveredAt)) reason = "RETURN_DELIVERY_HISTORY_MISSING";
        else if (now.isAfter(deadline)) reason = "RETURN_WINDOW_EXPIRED";
        return new ReturnEligibilityResponse(reason == null, reason, deliveredAt, deadline);
    }

    private Instant firstDeliveredAt(UUID orderId) {
        return history.findByOrderIdOrderByCreatedAtAsc(orderId).stream()
                .filter(entry -> entry.getStatus() == OrderStatus.DELIVERED)
                .map(entry -> entry.getCreatedAt()).findFirst().orElse(null);
    }

    private Order owned(UUID userId, UUID orderId) {
        return orders.findByIdAndUserId(orderId, userId).orElseThrow(OrderReturnService::orderNotFound);
    }

    private static ReturnSummaryResponse summary(OrderReturn request) {
        return summary(request, null);
    }

    private static ReturnSummaryResponse summary(OrderReturn request, String customerName) {
        return new ReturnSummaryResponse(request.getId(), request.getOrder().getId(), request.getOrder().getOrderNumber(),
                request.getUserId(), request.getStatus(), request.getReason(), request.getAdminNote(),
                request.getRequestedAt(), request.getDecidedAt(), request.getDecidedBy(), request.getVersion(),
                customerName, request.getOrder().getTotalAmount());
    }

    private static String text(String text) { return text == null || text.isBlank() ? null : text.trim(); }
    private static UUID parseId(String text) {
        try { return text == null ? null : UUID.fromString(text); }
        catch (IllegalArgumentException invalid) { return null; }
    }
    private static String escapeLike(String text) { return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"); }
    private static AppException invalid() { return new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid return request"); }
    private static AppException orderNotFound() { return new AppException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found"); }
    private static AppException returnNotFound() { return new AppException(HttpStatus.NOT_FOUND, "RETURN_NOT_FOUND", "Return not found"); }
}
