package com.conglapdev.fashionecommerce.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderItemResponse(
        UUID id,
        UUID variantId,
        String productName,
        String sku,
        String size,
        String color,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal subtotal) {}
