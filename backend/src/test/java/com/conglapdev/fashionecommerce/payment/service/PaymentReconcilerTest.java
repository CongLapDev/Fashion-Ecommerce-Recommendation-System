package com.conglapdev.fashionecommerce.payment.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.payment.entity.PaymentStatus;
import com.conglapdev.fashionecommerce.payment.entity.PaymentTransaction;
import com.conglapdev.fashionecommerce.payment.repository.PaymentTransactionRepository;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayProperties;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

class PaymentReconcilerTest {
    private static final Instant NOW = Instant.parse("2026-10-02T10:00:00Z");

    @Test
    void configuredSchedulerQueriesOnlyOldPendingTransactions() {
        var transactions = mock(PaymentTransactionRepository.class);
        var payments = mock(PaymentService.class);
        var properties = configuredProperties();
        var pending = new PaymentTransaction(
                UUID.randomUUID(), "261002_pending", new BigDecimal("10000.00"), NOW.minusSeconds(600));
        when(transactions.findByStatusAndCreatedAtBeforeOrderByCreatedAt(
                        eq(PaymentStatus.PENDING), eq(NOW.minusSeconds(300)), any(Pageable.class)))
                .thenReturn(List.of(pending));

        new PaymentReconciler(transactions, payments, properties, Clock.fixed(NOW, ZoneOffset.UTC))
                .reconcilePending();

        verify(payments).reconcile("261002_pending");
    }

    @Test
    void disabledSchedulerDoesNotReadTransactions() {
        var transactions = mock(PaymentTransactionRepository.class);
        var payments = mock(PaymentService.class);
        var properties = configuredProperties();
        properties.setReconciliationEnabled(false);

        new PaymentReconciler(transactions, payments, properties, Clock.fixed(NOW, ZoneOffset.UTC))
                .reconcilePending();

        verify(transactions, never()).findByStatusAndCreatedAtBeforeOrderByCreatedAt(
                any(), any(), any(Pageable.class));
        verify(payments, never()).reconcile(any());
    }

    private static ZaloPayProperties configuredProperties() {
        var properties = new ZaloPayProperties();
        properties.setEnabled(true);
        properties.setAppId("test-app");
        properties.setKey1("test-key-one");
        properties.setKey2("test-key-two");
        properties.setCallbackUrl("https://api.example/callback");
        properties.setRedirectUrl("https://shop.example/result");
        properties.setReconciliationEnabled(true);
        properties.setPendingAge(Duration.ofMinutes(5));
        return properties;
    }
}
