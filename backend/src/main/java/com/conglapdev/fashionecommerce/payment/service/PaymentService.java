package com.conglapdev.fashionecommerce.payment.service;

import com.conglapdev.fashionecommerce.payment.entity.PaymentTransaction;
import com.conglapdev.fashionecommerce.payment.repository.PaymentTransactionRepository;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayGateway;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.payment.PaymentCallbackHandler;
import com.conglapdev.fashionecommerce.shared.payment.PaymentFailedResult;
import com.conglapdev.fashionecommerce.shared.payment.PaymentResult;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService implements PaymentFacade {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_PREFIX = DateTimeFormatter.ofPattern("yyMMdd", Locale.ROOT);

    private final PaymentTransactionRepository transactions;
    private final ZaloPayGateway gateway;
    private final PaymentCreationService creation;
    private final List<PaymentCallbackHandler> callbackHandlers;
    private final Clock clock;

    public PaymentService(
            PaymentTransactionRepository transactions,
            ZaloPayGateway gateway,
            PaymentCreationService creation,
            List<PaymentCallbackHandler> callbackHandlers,
            Clock paymentClock) {
        this.transactions = transactions;
        this.gateway = gateway;
        this.creation = creation;
        this.callbackHandlers = callbackHandlers;
        this.clock = paymentClock;
    }

    @Override
    public PaymentSession create(CreatePaymentCommand command) {
        validate(command);
        BigDecimal amount = money(command.amount());
        creation.ensureAttempt(command.orderId(), appTransId(), amount, clock.instant());
        return creation.requestProvider(command);
    }

    @Transactional
    public ZaloPayCallbackResult handleCallback(String data, String mac) {
        var verified = gateway.verifyCallback(data, mac);
        if (verified.isEmpty()) return ZaloPayCallbackResult.invalidMac();
        var callback = verified.get();
        var payment = transactions.findByAppTransIdForUpdate(callback.appTransId());
        if (payment.isEmpty() || !sameAmount(payment.get(), callback.amount())) {
            return ZaloPayCallbackResult.retry();
        }
        complete(payment.get(), callback.zpTransId(), callback.rawResponse());
        return ZaloPayCallbackResult.success();
    }

    @Transactional
    public void reconcile(String appTransId) {
        var result = gateway.query(appTransId);
        var payment = transactions.findByAppTransIdForUpdate(appTransId)
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", "Payment transaction was not found"));
        if (result.status() == ZaloPayGateway.QueryStatus.SUCCESS) {
            if (!sameAmount(payment, result.amount())) {
                throw new AppException(HttpStatus.CONFLICT, "PAYMENT_AMOUNT_MISMATCH", "Payment amount does not match");
            }
            complete(payment, result.zpTransId(), result.rawResponse());
        } else if (result.status() == ZaloPayGateway.QueryStatus.FAILED) {
            Instant failedAt = clock.instant();
            if (payment.fail(result.rawResponse(), failedAt)) {
                var failure = new PaymentFailedResult(payment.getId(), payment.getOrderId(),
                        payment.getAppTransId(), payment.getAmount(), failedAt);
                callbackHandlers.forEach(handler -> handler.paymentFailed(failure));
            }
        }
    }

    @Transactional
    public void failCancelled(String appTransId) {
        transactions.findByAppTransIdForUpdate(appTransId).ifPresent(payment ->
                payment.fail(java.util.Map.of("reason", "ORDER_CANCELLED"), clock.instant()));
    }

    private void complete(PaymentTransaction payment, String zpTransId, java.util.Map<String, Object> response) {
        Instant completedAt = clock.instant();
        if (!payment.succeed(zpTransId, response, completedAt)) return;
        var result = new PaymentResult(payment.getId(), payment.getOrderId(), payment.getAppTransId(),
                zpTransId, payment.getAmount(), completedAt);
        callbackHandlers.forEach(handler -> handler.paymentCompleted(result));
    }

    private long validate(CreatePaymentCommand command) {
        if (command == null || command.orderId() == null || command.appUser() == null
                || command.appUser().isBlank() || command.items() == null || command.items().isEmpty()) {
            throw validation();
        }
        BigDecimal amount = money(command.amount());
        if (amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 0) throw validation();
        for (PaymentLine item : command.items()) {
            if (item == null || item.sku() == null || item.sku().isBlank() || item.name() == null
                    || item.name().isBlank() || item.quantity() <= 0 || item.unitPrice() <= 0) throw validation();
        }
        try {
            return amount.longValueExact();
        } catch (ArithmeticException exception) {
            throw validation();
        }
    }

    private String appTransId() {
        String prefix = DATE_PREFIX.format(clock.instant().atZone(VIETNAM));
        return prefix + "_" + java.util.UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean sameAmount(PaymentTransaction payment, long amount) {
        return payment.getAmount().compareTo(BigDecimal.valueOf(amount).setScale(2)) == 0;
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null) throw validation();
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static AppException validation() {
        return new AppException(HttpStatus.BAD_REQUEST, "PAYMENT_INVALID_REQUEST", "Payment request is invalid");
    }
}
