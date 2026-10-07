package com.conglapdev.fashionecommerce.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.payment.controller.ZaloPayReturnRequest;
import com.conglapdev.fashionecommerce.payment.entity.PaymentTransaction;
import com.conglapdev.fashionecommerce.payment.repository.PaymentTransactionRepository;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayProperties;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPaySigner;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.payment.PaymentOrderReader;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ZaloPayReturnServiceTest {
    private PaymentTransactionRepository transactions;
    private ZaloPaySigner signer;
    private PaymentService payments;
    private PaymentOrderReader orders;
    private ZaloPayReturnService service;

    @BeforeEach
    void setUp() {
        transactions = mock(PaymentTransactionRepository.class);
        signer = mock(ZaloPaySigner.class);
        payments = mock(PaymentService.class);
        orders = mock(PaymentOrderReader.class);
        var properties = new ZaloPayProperties();
        properties.setAppId("2554");
        service = new ZaloPayReturnService(transactions, signer, properties, payments, orders);
    }

    @Test
    void rejectsInvalidChecksumBeforeLookingUpTransaction() {
        var request = request();
        when(signer.verifyRedirect(request.appId(), request.appTransId(), request.pmcid(), request.bankCode(),
                request.amount(), request.discountAmount(), request.status(), request.checksum())).thenReturn(false);

        assertThatThrownBy(() -> service.verify(request))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_CHECKSUM"));
        verify(transactions, never()).findByAppTransId(request.appTransId());
    }

    @Test
    void rejectsUnknownTransactionAfterValidChecksum() {
        var request = request();
        validChecksum(request);
        when(transactions.findByAppTransId(request.appTransId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.verify(request))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("TRANSACTION_NOT_FOUND"));
    }

    @Test
    void reconcilesPendingTransactionAndReturnsServerOrderState() {
        var request = request("1");
        validChecksum(request);
        UUID orderId = UUID.randomUUID();
        var payment = new PaymentTransaction(orderId, request.appTransId(),
                new BigDecimal("611100.00"), Instant.parse("2026-10-05T10:00:00Z"));
        when(transactions.findByAppTransId(request.appTransId())).thenReturn(Optional.of(payment));
        when(orders.findById(orderId)).thenReturn(Optional.of(new PaymentOrderReader.PaymentOrder(
                orderId, "FS-20261005-00012", "CONFIRMED", "PAID", new BigDecimal("611100.00"))));

        var response = service.verify(request);

        verify(payments).reconcile(request.appTransId());
        assertThat(response.orderId()).isEqualTo(orderId);
        assertThat(response.orderNumber()).isEqualTo("FS-20261005-00012");
        assertThat(response.paymentStatus()).isEqualTo("PAID");
        assertThat(response.appTransId()).isEqualTo(request.appTransId());
    }

    @Test
    void userCancelledReturnKeepsPendingStateWithoutReconciliation() {
        var request = request("-49");
        validChecksum(request);
        UUID orderId = UUID.randomUUID();
        var payment = new PaymentTransaction(orderId, request.appTransId(),
                new BigDecimal("611100.00"), Instant.parse("2026-10-05T10:00:00Z"));
        when(transactions.findByAppTransId(request.appTransId())).thenReturn(Optional.of(payment));
        when(orders.findById(orderId)).thenReturn(Optional.of(new PaymentOrderReader.PaymentOrder(
                orderId, "FS-20261005-00013", "PENDING", "PENDING", new BigDecimal("611100.00"))));

        var response = service.verify(request);

        verify(payments, never()).reconcile(request.appTransId());
        assertThat(response.orderId()).isEqualTo(orderId);
        assertThat(response.orderStatus()).isEqualTo("PENDING");
        assertThat(response.paymentStatus()).isEqualTo("PENDING");
    }

    private void validChecksum(ZaloPayReturnRequest request) {
        when(signer.verifyRedirect(request.appId(), request.appTransId(), request.pmcid(), request.bankCode(),
                request.amount(), request.discountAmount(), request.status(), request.checksum())).thenReturn(true);
    }

    private static ZaloPayReturnRequest request() {
        return request("1");
    }

    private static ZaloPayReturnRequest request(String status) {
        return new ZaloPayReturnRequest("2554", "261005_example", "0", "", "611100", "0", status, "checksum");
    }
}
