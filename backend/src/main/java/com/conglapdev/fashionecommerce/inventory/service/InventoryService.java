package com.conglapdev.fashionecommerce.inventory.service;

import com.conglapdev.fashionecommerce.catalog.service.CatalogInventoryReader;
import com.conglapdev.fashionecommerce.catalog.service.InventoryCatalogItem;
import com.conglapdev.fashionecommerce.inventory.dto.InventoryResponse;
import com.conglapdev.fashionecommerce.inventory.domain.StockStatus;
import com.conglapdev.fashionecommerce.inventory.dto.InventoryUpdateRequest;
import com.conglapdev.fashionecommerce.inventory.entity.Inventory;
import com.conglapdev.fashionecommerce.inventory.repository.InventoryRepository;
import com.conglapdev.fashionecommerce.inventory.repository.InventorySpecifications;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.LowStockAlertMessage;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService implements InventoryFacade {
    private final InventoryRepository inventories;
    private final CatalogInventoryReader catalog;
    private final JdbcTemplate jdbc;
    private final String lockTimeoutSql;
    private final InventoryReturnService returns;
    private final RabbitMQProducer events;
    private final Clock clock;

    public InventoryService(
            InventoryRepository inventories,
            CatalogInventoryReader catalog,
            JdbcTemplate jdbc,
            @Value("${app.inventory.lock-timeout-sql:SET LOCAL lock_timeout = '3s'}") String lockTimeoutSql,
            InventoryReturnService returns, RabbitMQProducer events, Clock clock) {
        this.inventories = inventories;
        this.catalog = catalog;
        this.jdbc = jdbc;
        this.lockTimeoutSql = lockTimeoutSql;
        this.returns = returns;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void restockReturn(UUID returnId, List<ReturnItemCommand> items) {
        returns.restockReturn(returnId, items);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryAvailability getAvailability(UUID variantId) {
        var inventory = find(variantId);
        return new InventoryAvailability(variantId, inventory.getQuantity(),
                inventory.getReservedQuantity(), inventory.getAvailableQuantity());
    }

    @Override
    @Transactional
    public void reserveAll(List<StockRequest> items) {
        mutate(items, Mutation.RESERVE);
    }

    @Override
    @Transactional
    public void releaseAll(List<StockRequest> items) {
        mutate(items, Mutation.RELEASE);
    }

    @Override
    @Transactional
    public void consumeReservedAll(List<StockRequest> items) {
        mutate(items, Mutation.CONSUME);
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryResponse> list(
            int page, int size, UUID productId, UUID variantId, Boolean lowStock, String query) {
        return list(page, size, productId, variantId, lowStock, query, null, false);
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryResponse> list(
            int page, int size, UUID productId, UUID variantId, Boolean lowStock, String query,
            StockStatus stockStatus, boolean activeOnly) {
        if (page < 0 || size < 1 || size > 100) throw validation();
        List<UUID> candidates = null;
        if (activeOnly || productId != null || (query != null && !query.isBlank())) {
            candidates = activeOnly ? catalog.findVariantIds(productId, query, true) : catalog.findVariantIds(productId, query);
            if (candidates.isEmpty()) return PageResponse.from(new PageImpl<>(List.of(), PageRequest.of(page, size), 0));
        }
        var pageable = PageRequest.of(page, size,
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id")));
        var result = inventories.findAll(InventorySpecifications.filter(variantId, lowStock, candidates, stockStatus), pageable);
        var metadata = metadata(result.getContent());
        return PageResponse.from(result.map(item -> response(item, metadata)));
    }

    @Transactional
    public InventoryResponse update(UUID variantId, InventoryUpdateRequest request) {
        try {
            configureLockTimeout();
            var inventory = lock(variantId);
            if (inventory.getVersion() != request.expectedVersion()) {
                throw conflict("INVENTORY_VERSION_CONFLICT", "Inventory was modified by another request");
            }
            if (request.quantity() < inventory.getReservedQuantity()) {
                throw conflict("QUANTITY_BELOW_RESERVED", "Quantity cannot be below reserved stock");
            }
            int previous = inventory.getAvailableQuantity(), threshold = inventory.getReorderThreshold();
            inventory.updateByAdmin(request.quantity(), request.reorderThreshold());
            publishLowStockTransition(inventory, previous, threshold);
            inventories.flush();
            return response(inventory, metadata(List.of(inventory)));
        } catch (PessimisticLockingFailureException exception) {
            throw lockTimeout(exception);
        }
    }

    private void mutate(List<StockRequest> requests, Mutation mutation) {
        try {
            var normalized = normalize(requests);
            configureLockTimeout();
            var locked = new ArrayList<LockedStock>();
            normalized.forEach((variantId, amount) -> locked.add(new LockedStock(lock(variantId), amount)));
            locked.forEach(item -> validate(item, mutation));
            locked.forEach(item -> apply(item, mutation));
        } catch (PessimisticLockingFailureException exception) {
            throw lockTimeout(exception);
        }
    }

    private TreeMap<UUID, Integer> normalize(List<StockRequest> requests) {
        if (requests == null) throw validation();
        var normalized = new TreeMap<UUID, Integer>();
        for (var request : requests) {
            if (request == null || request.variantId() == null || request.quantity() <= 0) throw validation();
            try {
                normalized.merge(request.variantId(), request.quantity(), Math::addExact);
            } catch (ArithmeticException exception) {
                throw validation();
            }
        }
        return normalized;
    }

    private void validate(LockedStock item, Mutation mutation) {
        if (mutation == Mutation.RESERVE && item.amount() > item.inventory().getAvailableQuantity()) {
            throw conflict("INSUFFICIENT_STOCK", "Insufficient available stock");
        }
        if (mutation != Mutation.RESERVE && item.amount() > item.inventory().getReservedQuantity()) {
            throw conflict("RESERVATION_CONFLICT", "Reserved stock is insufficient");
        }
    }

    private void apply(LockedStock item, Mutation mutation) {
        int previous = item.inventory().getAvailableQuantity(), threshold = item.inventory().getReorderThreshold();
        switch (mutation) {
            case RESERVE -> item.inventory().reserve(item.amount());
            case RELEASE -> item.inventory().release(item.amount());
            case CONSUME -> item.inventory().consumeReserved(item.amount());
        }
        publishLowStockTransition(item.inventory(), previous, threshold);
    }

    private void publishLowStockTransition(Inventory inventory, int previous, int previousThreshold) {
        int available = inventory.getAvailableQuantity();
        if (inventory.isLowStock() && (previous > previousThreshold || (previous > 0 && available == 0))) {
            events.publish(RabbitMQConfig.RK_LOW_STOCK_ALERT, new LowStockAlertMessage(
                    UUID.randomUUID(), inventory.getVariantId(), available, inventory.getReorderThreshold(), clock.instant()));
        }
    }

    private Inventory lock(UUID variantId) {
        return inventories.findByVariantIdForUpdate(variantId)
                .orElseThrow(() -> notFound());
    }

    private Inventory find(UUID variantId) {
        return inventories.findByVariantId(variantId).orElseThrow(this::notFound);
    }

    private Map<UUID, InventoryCatalogItem> metadata(List<Inventory> inventory) {
        var result = new HashMap<UUID, InventoryCatalogItem>();
        catalog.getVariantMetadata(inventory.stream().map(Inventory::getVariantId).toList())
                .forEach(item -> result.put(item.variantId(), item));
        return result;
    }

    private InventoryResponse response(Inventory inventory, Map<UUID, InventoryCatalogItem> metadata) {
        var item = metadata.get(inventory.getVariantId());
        if (item == null) throw notFound();
        return InventoryResponse.from(inventory, item);
    }

    private void configureLockTimeout() {
        jdbc.execute(lockTimeoutSql);
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "INVENTORY_NOT_FOUND", "Inventory not found");
    }

    private static AppException validation() {
        return new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Request validation failed");
    }

    private static AppException conflict(String code, String message) {
        return new AppException(HttpStatus.CONFLICT, code, message);
    }

    private static AppException lockTimeout(Exception cause) {
        var exception = conflict("INVENTORY_LOCK_TIMEOUT", "Inventory is locked by another request");
        exception.initCause(cause);
        return exception;
    }

    private enum Mutation { RESERVE, RELEASE, CONSUME }
    private record LockedStock(Inventory inventory, int amount) { }
}
