package com.conglapdev.fashionecommerce.shared.payment;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface PaymentOrderReader {
    Optional<PaymentOrder> findById(UUID orderId);

    record PaymentOrder(
            UUID id,
            String orderNumber,
            String orderStatus,
            String paymentStatus,
            BigDecimal totalAmount) {}
}
