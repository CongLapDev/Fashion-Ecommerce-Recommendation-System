package com.conglapdev.fashionecommerce.shared.payment;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface PaymentReferenceReader {
    Optional<PaymentReference> findByOrderId(UUID orderId);

    record PaymentReference(String appTransId, BigDecimal amount, String paymentUrl) {}
}
