package com.conglapdev.fashionecommerce.payment.service;

import com.conglapdev.fashionecommerce.payment.entity.PaymentStatus;
import java.util.UUID;

public record PaymentSession(
        UUID paymentId,
        String appTransId,
        String paymentUrl,
        PaymentStatus status) {}
