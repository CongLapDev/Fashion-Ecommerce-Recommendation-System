package com.conglapdev.fashionecommerce.payment.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreatePaymentCommand(
        UUID orderId,
        String appUser,
        BigDecimal amount,
        String returnUrl,
        List<PaymentLine> items) {}
