package com.conglapdev.fashionecommerce.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.payment.entity.PaymentStatus;
import com.conglapdev.fashionecommerce.payment.entity.PaymentTransaction;
import com.conglapdev.fashionecommerce.payment.repository.PaymentTransactionRepository;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayGateway;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPaySigner;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.payment.PaymentCallbackHandler;
import com.conglapdev.fashionecommerce.shared.payment.PaymentResult;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import javax.sql.DataSource;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@ActiveProfiles("test")
@Import({TestMessagingConfig.class, PaymentPostgresIntegrationTest.HandlerConfig.class})
@Testcontainers
class PaymentPostgresIntegrationTest {
    private static final String APP_ID = "test-app";
    private static final String KEY1 = "test-create-key";
    private static final String KEY2 = "test-callback-key";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("app.zalopay.enabled", () -> "true");
        registry.add("app.zalopay.app-id", () -> APP_ID);
        registry.add("app.zalopay.key1", () -> KEY1);
        registry.add("app.zalopay.key2", () -> KEY2);
        registry.add("app.zalopay.callback-url", () -> "https://api.example/callback");
        registry.add("app.zalopay.redirect-url", () -> "https://shop.example/result");
    }

    @Autowired PaymentService payments;
    @Autowired PaymentTransactionRepository transactions;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    @Autowired CountingHandler handler;
    @MockitoBean ZaloPayGateway gateway;

    @BeforeEach
    void clean() {
        transactions.deleteAll();
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM users");
        handler.reset();
        reset(gateway);
    }

    @Test
    void concurrentDuplicateCallbacksCompleteAndNotifyExactlyOnce() throws Exception {
        UUID orderId = order();
        var payment = transactions.saveAndFlush(new PaymentTransaction(
                orderId,
                "261002_concurrent_callback",
                new BigDecimal("10000.00"),
                Instant.now()));
        String data = "{\"app_id\":\"" + APP_ID + "\",\"app_trans_id\":\""
                + payment.getAppTransId() + "\",\"amount\":10000,\"zp_trans_id\":123456}";
        String mac = new ZaloPaySigner(KEY1, KEY2).callbackMac(data);
        when(gateway.verifyCallback(data, mac)).thenReturn(java.util.Optional.of(
                new ZaloPayGateway.VerifiedCallback(
                        payment.getAppTransId(), 10_000, "123456", java.util.Map.of("amount", 10_000))));

        List<Integer> codes = concurrent(2, () -> payments.handleCallback(data, mac).returnCode());

        assertThat(codes).containsExactlyInAnyOrder(1, 1);
        assertThat(transactions.findByAppTransId(payment.getAppTransId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.SUCCESS);
        assertThat(handler.count()).isEqualTo(1);
    }

    @Test
    void concurrentCreatesPersistOnceBeforeCallingProviderOnce() throws Exception {
        UUID orderId = order();
        when(gateway.createOrder(any())).thenAnswer(invocation -> {
            assertThat(committedPaymentCount(orderId)).isEqualTo(1);
            return new ZaloPayGateway.CreateResult(
                    "https://sandbox.example/pay",
                    java.util.Map.of("return_code", 1, "order_url", "https://sandbox.example/pay"));
        });
        var command = command(orderId);

        List<PaymentSession> sessions = concurrent(2, () -> payments.create(command));

        assertThat(sessions).extracting(PaymentSession::appTransId).containsOnly(sessions.getFirst().appTransId());
        assertThat(transactions.count()).isEqualTo(1);
        verify(gateway, times(1)).createOrder(any());
    }

    @Test
    void providerFailureKeepsPendingAttemptForSafeReconciliation() {
        UUID orderId = order();
        when(gateway.createOrder(any())).thenThrow(new AppException(
                HttpStatus.BAD_GATEWAY, "ZALOPAY_UNAVAILABLE", "ZaloPay is temporarily unavailable"));

        assertThatThrownBy(() -> payments.create(command(orderId)))
                .isInstanceOf(AppException.class)
                .hasMessage("ZaloPay is temporarily unavailable");

        assertThat(transactions.findByOrderId(orderId))
                .get()
                .extracting(PaymentTransaction::getStatus)
                .isEqualTo(PaymentStatus.PENDING);
    }

    private UUID order() {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, username, password_hash, full_name, status)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE')
                """, userId, userId + "@example.com", "user_" + userId.toString().substring(0, 8),
                "test-hash", "Payment Test");
        jdbc.update("""
                INSERT INTO orders (
                    id, order_number, user_id, shipping_name, shipping_phone, shipping_province,
                    shipping_district, shipping_street, subtotal, total_amount, payment_method)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ZALOPAY')
                """, orderId, "PAY" + orderId.toString().substring(0, 8), userId, "Payment Test",
                "0900000000", "HCM", "District 1", "Test street",
                new BigDecimal("10000.00"), new BigDecimal("10000.00"));
        return orderId;
    }

    private static CreatePaymentCommand command(UUID orderId) {
        return new CreatePaymentCommand(
                orderId,
                "customer-1",
                new BigDecimal("10000.00"),
                null,
                List.of(new PaymentLine("SKU-1", "Shirt", 1, 10_000)));
    }

    private int committedPaymentCount(UUID orderId) throws SQLException {
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM payment_transactions WHERE order_id = ?")) {
            statement.setObject(1, orderId);
            try (var result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    private static <T> List<T> concurrent(int count, Callable<T> task) throws Exception {
        var ready = new CountDownLatch(count);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(count)) {
            var futures = new ArrayList<java.util.concurrent.Future<T>>();
            for (int index = 0; index < count; index++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return task.call();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var results = new ArrayList<T>();
            for (var future : futures) results.add(future.get(15, TimeUnit.SECONDS));
            return results;
        }
    }

    @TestConfiguration
    static class HandlerConfig {
        @Bean
        CountingHandler countingPaymentHandler() {
            return new CountingHandler();
        }
    }

    static class CountingHandler implements PaymentCallbackHandler {
        private final AtomicInteger completions = new AtomicInteger();

        @Override
        public void paymentCompleted(PaymentResult result) {
            completions.incrementAndGet();
        }

        int count() { return completions.get(); }
        void reset() { completions.set(0); }
    }
}
