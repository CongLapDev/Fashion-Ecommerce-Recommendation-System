package com.conglapdev.fashionecommerce.inventory.service;

import java.util.List;
import java.util.UUID;

public interface InventoryFacade {
    void restockReturn(UUID returnId, List<ReturnItemCommand> items);

    InventoryAvailability getAvailability(UUID variantId);

    /** Atomically reserves every item or rolls back the entire normalized batch. */
    void reserveAll(List<StockRequest> items);

    /** Atomically releases every item or rolls back the entire normalized batch. */
    void releaseAll(List<StockRequest> items);

    /** Atomically consumes every reservation or rolls back the entire normalized batch. */
    void consumeReservedAll(List<StockRequest> items);
}
