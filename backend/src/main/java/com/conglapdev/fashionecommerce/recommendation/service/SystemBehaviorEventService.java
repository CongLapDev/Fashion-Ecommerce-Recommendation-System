package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.shared.read.OrderPurchaseReader;
import com.conglapdev.fashionecommerce.user.service.UserEventWriter;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.util.HashMap;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SystemBehaviorEventService {
    private static final Logger log = LoggerFactory.getLogger(SystemBehaviorEventService.class);
    private final UserEventWriter writer;
    private final EventCatalogReader catalog;
    private final RecommendationRefreshTrigger refresh;

    public SystemBehaviorEventService(UserEventWriter writer, EventCatalogReader catalog,
            RecommendationRefreshTrigger refresh) {
        this.writer = writer;
        this.catalog = catalog;
        this.refresh = refresh;
    }

    @org.springframework.transaction.annotation.Transactional
    public int recordPurchase(OrderPurchaseReader.PurchaseOrderSnapshot order, boolean backfilled) {
        int inserted = 0;
        var items = aggregate(order.items());
        var products = catalog.findEventProducts(items.keySet());
        for (OrderPurchaseReader.PurchasedItem item : items.values()) {
            EventCatalogReader.EventProductSnapshot product = products.get(item.productId());
            if (product == null) {
                log.warn("Skipping PURCHASE because Catalog product is unavailable orderId={} productId={}",
                        order.orderId(), item.productId());
                continue;
            }
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("orderId", order.orderId().toString());
            metadata.put("quantity", item.quantity());
            metadata.put("paymentMethod", order.paymentMethod());
            metadata.put("idempotencyKey", "PURCHASE:" + order.orderId() + ":" + item.productId());
            metadata.put("brandId", product.brandId().toString());
            metadata.put("price", item.unitPrice());
            if (backfilled) metadata.put("backfilled", true);
            UserEventWriter.WriteResult result = writer.recordIdempotent(new UserEventWriter.EventWrite(
                    order.userId(), null, UserEventType.PURCHASE, item.productId(), product.categoryId(),
                    metadata, order.effectiveAt()));
            if (result.inserted()) inserted++;
        }
        if (inserted > 0 && !backfilled) refreshAfterCommit(order.userId());
        return inserted;
    }

    private Map<UUID, OrderPurchaseReader.PurchasedItem> aggregate(
            java.util.List<OrderPurchaseReader.PurchasedItem> items) {
        Map<UUID, PurchaseAccumulator> grouped = new LinkedHashMap<>();
        for (OrderPurchaseReader.PurchasedItem item : items) {
            grouped.computeIfAbsent(item.productId(), ignored -> new PurchaseAccumulator())
                    .add(item.quantity(), item.unitPrice());
        }
        Map<UUID, OrderPurchaseReader.PurchasedItem> result = new LinkedHashMap<>();
        grouped.forEach((productId, value) -> result.put(productId, new OrderPurchaseReader.PurchasedItem(
                productId, value.quantity, value.total.divide(BigDecimal.valueOf(value.quantity), 2, RoundingMode.HALF_UP))));
        return result;
    }

    public boolean recordReview(UUID reviewId, UUID userId, UUID productId, int rating, java.time.Instant occurredAt) {
        EventCatalogReader.EventProductSnapshot product = catalog.findEventProduct(productId, null).orElse(null);
        if (product == null) {
            log.warn("Skipping REVIEW because Catalog product is unavailable reviewId={} productId={}", reviewId, productId);
            return false;
        }
        Map<String, Object> metadata = Map.of(
                "reviewId", reviewId.toString(),
                "rating", rating,
                "idempotencyKey", "REVIEW:" + reviewId,
                "brandId", product.brandId().toString());
        UserEventWriter.WriteResult result = writer.recordIdempotent(new UserEventWriter.EventWrite(
                userId, null, UserEventType.REVIEW, productId, product.categoryId(), metadata, occurredAt));
        if (result.inserted()) refreshAfterCommit(userId);
        return result.inserted();
    }

    private void refreshAfterCommit(UUID userId) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override public void afterCommit() { triggerQuietly(userId); }
                    });
        } else {
            triggerQuietly(userId);
        }
    }

    private void triggerQuietly(UUID userId) {
        try { refresh.behaviorChanged(userId); }
        catch (RuntimeException failure) { log.warn("Committed behavior refresh failed userId={}", userId, failure); }
    }

    private static final class PurchaseAccumulator {
        private int quantity;
        private BigDecimal total = BigDecimal.ZERO;
        void add(int quantity, BigDecimal unitPrice) {
            this.quantity += quantity;
            this.total = this.total.add(unitPrice.multiply(BigDecimal.valueOf(quantity)));
        }
    }
}
