package com.conglapdev.fashionecommerce.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.payment.entity.PaymentStatus;
import com.conglapdev.fashionecommerce.payment.entity.PaymentTransaction;
import com.conglapdev.fashionecommerce.payment.repository.PaymentTransactionRepository;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayGateway;
import com.conglapdev.fashionecommerce.shared.payment.PaymentCallbackHandler;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-02T10:00:00Z");
    private PaymentTransactionRepository transactions;
    private ZaloPayGateway gateway;
    private PaymentCallbackHandler callbackHandler;
    private PaymentService service;

    @BeforeEach
    void setUp() {
        transactions = mock(PaymentTransactionRepository.class);
        gateway = mock(ZaloPayGateway.class);
        callbackHandler = mock(PaymentCallbackHandler.class);
        var creation = new PaymentCreationService(
                transactions, gateway, Clock.fixed(NOW, ZoneOffset.UTC));
        service = new PaymentService(
                transactions,
                gateway,
                creation,
                List.of(callbackHandler),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createUsesVietnamDatePrefixAndPersistsProviderResponse() {
        UUID orderId = UUID.fromString("12345678-1234-1234-1234-123456789012");
        var command = new CreatePaymentCommand(
                orderId,
                "customer-1",
                new BigDecimal("10000.00"),
                "https://client.example/payment/return",
                List.of(new PaymentLine("SKU-1", "Shirt", 1, 10_000)));
        when(transactions.lockOrderById(orderId)).thenReturn(Optional.of(orderId));
        var saved = new AtomicReference<PaymentTransaction>();
        when(transactions.findByOrderId(orderId)).thenAnswer(invocation -> Optional.ofNullable(saved.get()));
        when(gateway.createOrder(any())).thenReturn(new ZaloPayGateway.CreateResult(
                "https://sandbox.example/pay",
                Map.of("return_code", 1, "order_url", "https://sandbox.example/pay")));
        when(transactions.saveAndFlush(any())).thenAnswer(invocation -> {
            var payment = invocation.<PaymentTransaction>getArgument(0);
            saved.set(payment);
            return payment;
        });

        PaymentSession session = service.create(command);

        assertThat(session.appTransId()).matches("261002_[0-9a-f]{32}");
        assertThat(session.paymentUrl()).isEqualTo("https://sandbox.example/pay");
        assertThat(session.status()).isEqualTo(PaymentStatus.PENDING);
        var order = inOrder(transactions, gateway);
        order.verify(transactions).saveAndFlush(any(PaymentTransaction.class));
        order.verify(gateway).createOrder(any());
        verify(gateway).createOrder(argThat(request ->
                "https://client.example/payment/return".equals(request.returnUrl())));
    }

    @Test
    void createReusesTheActiveAttemptWithoutCallingProviderAgain() {
        UUID orderId = UUID.randomUUID();
        var payment = new PaymentTransaction(
                orderId, "261002_existing", new BigDecimal("10000.00"), NOW);
        payment.recordProviderResponse(Map.of("order_url", "https://sandbox.example/existing"), NOW);
        when(transactions.lockOrderById(orderId)).thenReturn(Optional.of(orderId));
        when(transactions.findByOrderId(orderId)).thenReturn(Optional.of(payment));

        var session = service.create(command(orderId));

        assertThat(session.paymentUrl()).isEqualTo("https://sandbox.example/existing");
        verify(gateway, never()).createOrder(any());
    }

    @Test
    void createDoesNotReopenATerminalFailedOrder() {
        UUID orderId = UUID.randomUUID();
        var failed = new PaymentTransaction(
                orderId, "261002_failed", new BigDecimal("10000.00"), NOW);
        failed.fail(Map.of("return_code", 3), NOW.plusSeconds(1));
        when(transactions.lockOrderById(orderId)).thenReturn(Optional.of(orderId));
        when(transactions.findByOrderId(orderId)).thenReturn(Optional.of(failed));

        PaymentSession session = service.create(command(orderId));

        assertThat(session.status()).isEqualTo(PaymentStatus.FAILED);
        verify(gateway, never()).createOrder(any());
    }

    @Test
    void validCallbackCompletesOnceAndNotifiesOrderPortOnce() {
        var payment = payment();
        var callback = new ZaloPayGateway.VerifiedCallback(
                payment.getAppTransId(), 10_000, "zp-1", Map.of("zp_trans_id", "zp-1"));
        when(gateway.verifyCallback("signed-data", "valid-mac")).thenReturn(Optional.of(callback));
        when(transactions.findByAppTransIdForUpdate(payment.getAppTransId())).thenReturn(Optional.of(payment));

        var first = service.handleCallback("signed-data", "valid-mac");
        var duplicate = service.handleCallback("signed-data", "valid-mac");

        assertThat(first.returnCode()).isEqualTo(1);
        assertThat(duplicate.returnCode()).isEqualTo(1);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        verify(callbackHandler).paymentCompleted(any());
    }

    @Test
    void invalidMacAndAmountMismatchAreRejectedWithoutChangingPayment() {
        var payment = payment();
        when(gateway.verifyCallback("bad-data", "bad-mac")).thenReturn(Optional.empty());
        when(gateway.verifyCallback("wrong-amount", "valid-mac")).thenReturn(Optional.of(
                new ZaloPayGateway.VerifiedCallback(
                        payment.getAppTransId(), 9_999, "zp-1", Map.of())));
        when(transactions.findByAppTransIdForUpdate(payment.getAppTransId())).thenReturn(Optional.of(payment));

        assertThat(service.handleCallback("bad-data", "bad-mac").returnCode()).isEqualTo(-1);
        assertThat(service.handleCallback("wrong-amount", "valid-mac").returnCode()).isZero();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING);
        verify(callbackHandler, never()).paymentCompleted(any());
    }

    @Test
    void reconciliationUsesTheSameIdempotentCompletionHandler() {
        var payment = payment();
        when(transactions.findByAppTransIdForUpdate(payment.getAppTransId())).thenReturn(Optional.of(payment));
        when(gateway.query(payment.getAppTransId())).thenReturn(new ZaloPayGateway.QueryResult(
                ZaloPayGateway.QueryStatus.SUCCESS,
                10_000,
                "zp-query",
                Map.of("return_code", 1)));

        service.reconcile(payment.getAppTransId());
        service.reconcile(payment.getAppTransId());

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        verify(callbackHandler).paymentCompleted(any());
    }

    @Test
    void failedReconciliationNotifiesOrderOnce() {
        var payment = payment();
        when(transactions.findByAppTransIdForUpdate(payment.getAppTransId())).thenReturn(Optional.of(payment));
        when(gateway.query(payment.getAppTransId())).thenReturn(new ZaloPayGateway.QueryResult(
                ZaloPayGateway.QueryStatus.FAILED,
                0,
                "",
                Map.of("return_code", 2)));

        service.reconcile(payment.getAppTransId());
        service.reconcile(payment.getAppTransId());

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(callbackHandler).paymentFailed(any());
    }

    @Test
    void cancelledOrderPaymentClosesAsFailedButLateSuccessStillCompletes() {
        var payment = payment();
        var callback = new ZaloPayGateway.VerifiedCallback(
                payment.getAppTransId(), 10_000, "zp-late", Map.of("zp_trans_id", "zp-late"));
        when(transactions.findByAppTransIdForUpdate(payment.getAppTransId())).thenReturn(Optional.of(payment));
        when(gateway.verifyCallback("late-data", "valid-mac")).thenReturn(Optional.of(callback));

        service.failCancelled(payment.getAppTransId());
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);

        assertThat(service.handleCallback("late-data", "valid-mac").returnCode()).isEqualTo(1);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        verify(callbackHandler).paymentCompleted(any());
    }

    private static PaymentTransaction payment() {
        return new PaymentTransaction(
                UUID.randomUUID(),
                "261002_12345678123412341234123456789012",
                new BigDecimal("10000.00"),
                NOW);
    }

    private static CreatePaymentCommand command(UUID orderId) {
        return new CreatePaymentCommand(
                orderId,
                "customer-1",
                new BigDecimal("10000.00"),
                null,
                List.of(new PaymentLine("SKU-1", "Shirt", 1, 10_000)));
    }
}
