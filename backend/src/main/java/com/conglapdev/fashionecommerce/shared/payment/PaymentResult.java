package com.conglapdev.fashionecommerce.shared.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResult(
        UUID paymentId,
        UUID orderId,
        String appTransId,
        String zpTransId,
        BigDecimal amount,
        Instant completedAt) {}
