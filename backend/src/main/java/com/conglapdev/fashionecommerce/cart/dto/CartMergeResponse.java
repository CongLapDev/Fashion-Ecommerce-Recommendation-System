package com.conglapdev.fashionecommerce.cart.dto;

import java.util.List;

public record CartMergeResponse(CartResponse cart, List<SkippedCartItemResponse> skippedItems) {
}
