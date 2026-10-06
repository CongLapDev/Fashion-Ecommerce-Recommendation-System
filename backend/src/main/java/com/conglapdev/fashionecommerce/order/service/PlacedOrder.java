package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.cart.service.CheckoutCartItem;
import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.payment.service.PaymentLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PlacedOrder(
        UUID id,
        UUID userId,
        String orderNumber,
        OrderStatus status,
        PaymentStatus paymentStatus,
        PaymentMethod paymentMethod,
        BigDecimal totalAmount,
        String appUser,
        String returnUrl,
        List<PaymentLine> paymentLines,
        List<CheckoutCartItem> originalCart) {}
