package com.conglapdev.fashionecommerce.payment.service;

import com.conglapdev.fashionecommerce.payment.entity.PaymentStatus;
import com.conglapdev.fashionecommerce.payment.entity.PaymentTransaction;
import com.conglapdev.fashionecommerce.payment.repository.PaymentTransactionRepository;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayGateway;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentCreationService {
    private final PaymentTransactionRepository transactions;
    private final ZaloPayGateway gateway;
    private final Clock clock;

    public PaymentCreationService(
            PaymentTransactionRepository transactions,
            ZaloPayGateway gateway,
            Clock paymentClock) {
        this.transactions = transactions;
        this.gateway = gateway;
        this.clock = paymentClock;
    }

    @Transactional
    public void ensureAttempt(UUID orderId, String appTransId, BigDecimal amount, Instant now) {
        lockOrder(orderId);
        var existing = transactions.findByOrderId(orderId);
        if (existing.isPresent()) {
            requireSameAmount(existing.get(), amount);
            return;
        }
        transactions.saveAndFlush(new PaymentTransaction(orderId, appTransId, amount, now));
    }

    @Transactional
    public PaymentSession requestProvider(CreatePaymentCommand command) {
        lockOrder(command.orderId());
        PaymentTransaction payment = transactions.findByOrderId(command.orderId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.CONFLICT, "PAYMENT_ATTEMPT_NOT_FOUND", "Payment attempt was not found"));
        requireSameAmount(payment, command.amount());
        if (payment.getStatus() != PaymentStatus.PENDING || payment.paymentUrl() != null) {
            return session(payment);
        }

        var result = gateway.createOrder(new ZaloPayGateway.CreateRequest(
                payment.getAppTransId(), command.appUser(), payment.getAmount().longValueExact(),
                List.copyOf(command.items()), command.returnUrl()));
        payment.recordProviderResponse(result.rawResponse(), clock.instant());
        return session(payment);
    }

    private void lockOrder(UUID orderId) {
        transactions.lockOrderById(orderId).orElseThrow(() -> new AppException(
                HttpStatus.NOT_FOUND, "PAYMENT_ORDER_NOT_FOUND", "Payment order was not found"));
    }

    private static void requireSameAmount(PaymentTransaction payment, BigDecimal amount) {
        if (payment.getAmount().compareTo(amount) != 0) {
            throw new AppException(
                    HttpStatus.CONFLICT, "PAYMENT_AMOUNT_MISMATCH", "Payment amount does not match");
        }
    }

    private static PaymentSession session(PaymentTransaction payment) {
        return new PaymentSession(payment.getId(), payment.getAppTransId(), payment.paymentUrl(), payment.getStatus());
    }
}
