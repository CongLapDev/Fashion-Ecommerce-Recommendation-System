package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.entity.Order;
import com.conglapdev.fashionecommerce.order.entity.OrderItem;
import com.conglapdev.fashionecommerce.order.entity.OrderStatusHistory;
import com.conglapdev.fashionecommerce.order.repository.OrderItemRepository;
import com.conglapdev.fashionecommerce.order.repository.OrderRepository;
import com.conglapdev.fashionecommerce.order.repository.OrderStatusHistoryRepository;
import com.conglapdev.fashionecommerce.shared.read.OrderPurchaseBackfillReader;
import com.conglapdev.fashionecommerce.shared.read.OrderPurchaseReader;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderPurchaseReadService implements OrderPurchaseReader, OrderPurchaseBackfillReader {
    private static final Logger log = LoggerFactory.getLogger(OrderPurchaseReadService.class);
    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final OrderStatusHistoryRepository history;
    private final JdbcTemplate jdbc;

    public OrderPurchaseReadService(OrderRepository orders, OrderItemRepository items,
            OrderStatusHistoryRepository history, JdbcTemplate jdbc) {
        this.orders = orders;
        this.items = items;
        this.history = history;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PurchaseOrderSnapshot> findPurchaseByOrderId(UUID orderId) {
        Order order = orders.findById(orderId).orElse(null);
        if (order == null) return Optional.empty();
        List<OrderStatusHistory> statusHistory = history.findByOrderIdOrderByCreatedAtAsc(orderId);
        Instant effectiveAt = effectiveAt(order, statusHistory);
        List<PurchasedItem> purchasedItems = items.findByOrderIdOrderById(orderId).stream()
                .filter(item -> validProduct(orderId, item))
                .map(item -> new PurchasedItem(item.getProductId(), item.getQuantity(), item.getUnitPrice()))
                .toList();
        return Optional.of(new PurchaseOrderSnapshot(orderId, order.getUserId(),
                order.getPaymentMethod().name(), effectiveAt, purchasedItems));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseOrderSnapshot> findEligiblePurchaseHistory() {
        List<BackfillRow> rows = jdbc.query("""
                SELECT o.id order_id, o.user_id, o.payment_method,
                       COALESCE(
                         CASE WHEN o.payment_method = 'ZALOPAY' THEN
                           (SELECT MIN(h.created_at) FROM order_status_history h
                            WHERE h.order_id=o.id AND h.note='ZaloPay payment confirmed')
                         ELSE
                           (SELECT MIN(h.created_at) FROM order_status_history h
                            WHERE h.order_id=o.id AND h.status='DELIVERED')
                         END,
                         o.ordered_at) effective_at,
                       oi.product_id, oi.quantity, oi.unit_price_snapshot
                FROM orders o JOIN order_items oi ON oi.order_id=o.id
                WHERE oi.product_id IS NOT NULL AND (
                    (o.payment_method='ZALOPAY' AND o.payment_status='PAID') OR
                    (o.payment_method='COD' AND o.status IN ('DELIVERED','COMPLETED')))
                ORDER BY o.ordered_at, o.id, oi.id
                """, this::mapBackfillRow);
        Map<UUID, MutableSnapshot> grouped = new LinkedHashMap<>();
        for (BackfillRow row : rows) {
            MutableSnapshot snapshot = grouped.computeIfAbsent(row.orderId(), id ->
                    new MutableSnapshot(id, row.userId(), row.paymentMethod(), row.effectiveAt(), new ArrayList<>()));
            snapshot.items().add(new PurchasedItem(row.productId(), row.quantity(), row.unitPrice()));
        }
        return grouped.values().stream().map(value -> new PurchaseOrderSnapshot(
                value.orderId(), value.userId(), value.paymentMethod(), value.effectiveAt(), List.copyOf(value.items())))
                .toList();
    }

    private Instant effectiveAt(Order order, List<OrderStatusHistory> history) {
        if (order.getPaymentMethod() == PaymentMethod.ZALOPAY) {
            return history.stream().filter(item -> "ZaloPay payment confirmed".equals(item.getNote()))
                    .map(OrderStatusHistory::getCreatedAt).min(Instant::compareTo).orElse(order.getOrderedAt());
        }
        return history.stream().filter(item -> item.getStatus() == OrderStatus.DELIVERED)
                .map(OrderStatusHistory::getCreatedAt).min(Instant::compareTo).orElse(order.getOrderedAt());
    }

    private boolean validProduct(UUID orderId, OrderItem item) {
        if (item.getProductId() != null) return true;
        log.warn("Skipping purchase item without productId orderId={} orderItemId={}", orderId, item.getId());
        return false;
    }

    private BackfillRow mapBackfillRow(ResultSet rs, int row) throws SQLException {
        return new BackfillRow(rs.getObject("order_id", UUID.class), rs.getObject("user_id", UUID.class),
                rs.getString("payment_method"), rs.getTimestamp("effective_at").toInstant(),
                rs.getObject("product_id", UUID.class), rs.getInt("quantity"), rs.getBigDecimal("unit_price_snapshot"));
    }

    private record BackfillRow(UUID orderId, UUID userId, String paymentMethod, Instant effectiveAt,
            UUID productId, int quantity, java.math.BigDecimal unitPrice) {}
    private record MutableSnapshot(UUID orderId, UUID userId, String paymentMethod, Instant effectiveAt,
            List<PurchasedItem> items) {}
}
