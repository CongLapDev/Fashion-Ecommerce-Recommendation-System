package com.conglapdev.fashionecommerce.payment.service;

import com.conglapdev.fashionecommerce.payment.repository.PaymentTransactionRepository;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayProperties;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PaymentReconciler {
    private static final Logger log = LoggerFactory.getLogger(PaymentReconciler.class);
    private static final int BATCH_SIZE = 100;

    private final PaymentTransactionRepository transactions;
    private final PaymentService payments;
    private final ZaloPayProperties properties;
    private final Clock clock;

    public PaymentReconciler(
            PaymentTransactionRepository transactions,
            PaymentService payments,
            ZaloPayProperties properties,
            Clock clock) {
        this.transactions = transactions;
        this.payments = payments;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.zalopay.reconcile-delay:PT5M}")
    public void reconcilePending() {
        var page = PageRequest.of(0, BATCH_SIZE);
        transactions.findPendingForCancelledOrders(page).forEach(payment -> {
            try {
                payments.failCancelled(payment.getAppTransId());
            } catch (RuntimeException exception) {
                log.warn("Failed to close cancelled-order payment transaction {}", payment.getAppTransId());
            }
        });
        if (!properties.isQueryConfigured() || !properties.isReconciliationEnabled()) return;
        var pending = transactions.findPendingForActiveOrders(
                clock.instant().minus(properties.getPendingAge()), page);
        for (var payment : pending) {
            try {
                payments.reconcile(payment.getAppTransId());
            } catch (RuntimeException exception) {
                log.warn("ZaloPay reconciliation failed for transaction {}", payment.getAppTransId());
            }
        }
    }
}
