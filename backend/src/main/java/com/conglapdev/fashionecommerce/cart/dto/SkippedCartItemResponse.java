package com.conglapdev.fashionecommerce.cart.dto;

import java.util.UUID;

public record SkippedCartItemResponse(UUID variantId, String reason) {
}
