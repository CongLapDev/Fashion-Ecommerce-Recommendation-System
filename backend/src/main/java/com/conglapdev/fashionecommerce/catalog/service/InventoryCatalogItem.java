package com.conglapdev.fashionecommerce.catalog.service;

import java.util.UUID;

public record InventoryCatalogItem(
        UUID variantId,
        String sku,
        String size,
        String color,
        boolean variantActive,
        UUID productId,
        String productName) {
}
