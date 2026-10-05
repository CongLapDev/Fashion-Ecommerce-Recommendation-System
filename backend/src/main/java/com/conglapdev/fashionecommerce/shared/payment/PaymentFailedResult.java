package com.conglapdev.fashionecommerce.shared.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentFailedResult(
        UUID paymentId,
        UUID orderId,
        String appTransId,
        BigDecimal amount,
        Instant failedAt) {}
