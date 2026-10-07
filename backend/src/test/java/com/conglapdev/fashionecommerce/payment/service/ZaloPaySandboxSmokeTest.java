package com.conglapdev.fashionecommerce.payment.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayGateway;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("dev")
@Import(TestMessagingConfig.class)
@EnabledIfSystemProperty(named = "zalopay.sandbox.tests", matches = "true")
class ZaloPaySandboxSmokeTest {
    @Autowired private PaymentFacade payments;
    @Autowired private ZaloPayGateway gateway;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @EnabledIfSystemProperty(named = "zalopay.sandbox.smoke", matches = "true")
    void createsRealSandboxPaymentForManualCompletion() {
        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        String suffix = orderId.toString().substring(0, 8);
        insertFixture(userId, orderId, suffix);

        try {
            PaymentSession session = payments.create(new CreatePaymentCommand(
                    orderId,
                    userId.toString(),
                    new BigDecimal("10000.00"),
                    "http://localhost:5173/payment/return",
                    List.of(new PaymentLine("SANDBOX-" + suffix, "HCL Fashion sandbox item", 1, 10_000))));

            URI paymentUrl = URI.create(session.paymentUrl());
            assertThat(paymentUrl.getScheme()).isEqualTo("https");
            assertThat(paymentUrl.getHost()).isNotBlank();
            assertThat(session.appTransId()).isNotBlank();

            System.out.println("ZALOPAY_SANDBOX_PAYMENT_URL=" + paymentUrl);
            System.out.println("ZALOPAY_SANDBOX_APP_TRANS_ID=" + session.appTransId());
            System.out.println("ZALOPAY_SANDBOX_ORDER_ID=" + orderId);
        } catch (RuntimeException | AssertionError exception) {
            deleteFixture(orderId, userId);
            throw exception;
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "zalopay.sandbox.query-app-trans-id", matches = ".+")
    void queriesRealCompletedSandboxPayment() {
        String appTransId = System.getProperty("zalopay.sandbox.query-app-trans-id");

        var result = gateway.query(appTransId);

        assertThat(result.status()).isEqualTo(ZaloPayGateway.QueryStatus.SUCCESS);
        assertThat(result.amount()).isEqualTo(10_000);
        assertThat(result.zpTransId()).isNotBlank();
        System.out.println("ZALOPAY_SANDBOX_QUERY_STATUS=" + result.status());
        System.out.println("ZALOPAY_SANDBOX_QUERY_AMOUNT=" + result.amount());
    }

    private void insertFixture(UUID userId, UUID orderId, String suffix) {
        jdbc.update("""
                INSERT INTO users (id, email, username, password_hash, full_name, status)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE')
                """, userId, "zalopay-" + suffix + "@example.com", "zalopay_" + suffix,
                "sandbox-only", "ZaloPay Sandbox");
        jdbc.update("""
                INSERT INTO orders (
                    id, order_number, user_id, shipping_name, shipping_phone, shipping_province,
                    shipping_district, shipping_street, subtotal, total_amount, payment_method)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ZALOPAY')
                """, orderId, "ZP" + suffix.toUpperCase(), userId, "ZaloPay Sandbox",
                "0900000000", "HCM", "District 1", "Sandbox street",
                new BigDecimal("10000.00"), new BigDecimal("10000.00"));
    }

    private void deleteFixture(UUID orderId, UUID userId) {
        jdbc.update("DELETE FROM payment_transactions WHERE order_id = ?", orderId);
        jdbc.update("DELETE FROM orders WHERE id = ?", orderId);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
    }
}
