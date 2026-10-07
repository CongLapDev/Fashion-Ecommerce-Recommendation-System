package com.conglapdev.fashionecommerce.payment.service;

import com.conglapdev.fashionecommerce.payment.repository.PaymentTransactionRepository;
import com.conglapdev.fashionecommerce.shared.payment.PaymentReferenceReader;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PaymentReferenceAdapter implements PaymentReferenceReader {
    private final PaymentTransactionRepository transactions;

    public PaymentReferenceAdapter(PaymentTransactionRepository transactions) {
        this.transactions = transactions;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PaymentReference> findByOrderId(UUID orderId) {
        return transactions.findByOrderId(orderId)
                .map(payment -> new PaymentReference(
                        payment.getAppTransId(), payment.getAmount(), payment.paymentUrl()));
    }
}
