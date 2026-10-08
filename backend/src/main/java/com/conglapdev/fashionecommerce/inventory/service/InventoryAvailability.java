package com.conglapdev.fashionecommerce.inventory.service;

import java.util.UUID;

public record InventoryAvailability(UUID variantId, int quantity, int reservedQuantity, int availableQuantity) {
}
