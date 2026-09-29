package com.conglapdev.fashionecommerce.inventory.service;

import java.util.UUID;

public record StockRequest(UUID variantId, int quantity) {
}
