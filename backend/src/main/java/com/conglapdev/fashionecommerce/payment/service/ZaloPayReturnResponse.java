package com.conglapdev.fashionecommerce.payment.service;

import java.math.BigDecimal;
import java.util.UUID;

public record ZaloPayReturnResponse(
        UUID orderId,
        String orderNumber,
        String orderStatus,
        String paymentStatus,
        BigDecimal totalAmount,
        String appTransId) {}
