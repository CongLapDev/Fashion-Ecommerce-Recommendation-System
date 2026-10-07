package com.conglapdev.fashionecommerce.order.dto;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.domain.ShippingMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderDetailResponse(
        UUID id,
        String orderNumber,
        OrderStatus status,
        PaymentStatus paymentStatus,
        PaymentMethod paymentMethod,
        ShippingMethod shippingMethod,
        ShippingAddressResponse shippingAddress,
        BigDecimal subtotal,
        BigDecimal shippingFee,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        String couponCode,
        String notes,
        Instant orderedAt,
        String paymentUrl,
        List<OrderItemResponse> items,
        List<OrderHistoryResponse> history) {}
