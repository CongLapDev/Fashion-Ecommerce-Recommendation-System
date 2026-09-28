package com.conglapdev.fashionecommerce.inventory.dto;

import com.conglapdev.fashionecommerce.catalog.service.InventoryCatalogItem;
import com.conglapdev.fashionecommerce.inventory.entity.Inventory;
import java.time.Instant;
import java.util.UUID;

public record InventoryResponse(
        UUID inventoryId,
        UUID variantId,
        String sku,
        String size,
        String color,
        boolean variantActive,
        UUID productId,
        String productName,
        int quantity,
        int reservedQuantity,
        int availableQuantity,
        int reorderThreshold,
        boolean lowStock,
        long version,
        Instant updatedAt) {
    public static InventoryResponse from(Inventory inventory, InventoryCatalogItem catalog) {
        return new InventoryResponse(
                inventory.getId(), inventory.getVariantId(), catalog.sku(), catalog.size(), catalog.color(),
                catalog.variantActive(),
                catalog.productId(), catalog.productName(), inventory.getQuantity(),
                inventory.getReservedQuantity(), inventory.getAvailableQuantity(),
                inventory.getReorderThreshold(), inventory.isLowStock(), inventory.getVersion(),
                inventory.getUpdatedAt());
    }
}
