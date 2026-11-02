package com.conglapdev.fashionecommerce.order.dto;

import com.conglapdev.fashionecommerce.order.domain.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminOrderSummaryResponse(UUID id, String orderNumber, OrderStatus status,
        PaymentStatus paymentStatus, PaymentMethod paymentMethod, BigDecimal totalAmount,
        Instant orderedAt, String recipientName, String recipientPhone, long itemQuantity) {}
