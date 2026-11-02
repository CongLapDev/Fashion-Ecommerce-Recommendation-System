package com.conglapdev.fashionecommerce.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.payment.service.PaymentReconciler;
import com.conglapdev.fashionecommerce.payment.service.PaymentService;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayGateway;
import com.conglapdev.fashionecommerce.promotion.service.PromotionService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
class OrderExpirationPostgresIntegrationTest {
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
        registry.add("app.inventory.lock-timeout-sql", () -> "SET LOCAL lock_timeout = '3s'");
        registry.add("app.order.expiration-enabled", () -> "false");
        registry.add("app.zalopay.enabled", () -> "false");
        registry.add("app.zalopay.reconciliation-enabled", () -> "false");
    }

    @Autowired OrderExpirationService expiration;
    @Autowired PaymentReconciler reconciler;
    @Autowired PaymentService payments;
    @Autowired JdbcTemplate jdbc;
    @Autowired RabbitTemplate rabbitTemplate;
    @MockitoBean ZaloPayGateway gateway;
    @MockitoBean PromotionService promotions;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM payment_transactions");
        jdbc.update("DELETE FROM order_status_history");
        jdbc.update("DELETE FROM order_items");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM inventory");
        jdbc.update("DELETE FROM product_variants");
        jdbc.update("DELETE FROM products");
        jdbc.update("DELETE FROM brands");
        jdbc.update("DELETE FROM categories");
        jdbc.update("DELETE FROM users");
        reset(rabbitTemplate, gateway, promotions);
    }

    @Test
    void expiresOnlyOldPendingZaloPayAndReleasesReservationAtomically() {
        Instant now = Instant.parse("2026-10-05T01:00:00Z");
        UUID userId = user();
        UUID expiredVariant = variant("expired", 1);
        UUID freshVariant = variant("fresh", 1);
        UUID codVariant = variant("cod", 1);
        UUID expiredOrder = order(userId, expiredVariant, "ZALOPAY",
                now.minus(16, ChronoUnit.MINUTES), "SAVE10");
        UUID freshOrder = order(userId, freshVariant, "ZALOPAY", now.minus(14, ChronoUnit.MINUTES));
        UUID codOrder = order(userId, codVariant, "COD", now.minus(30, ChronoUnit.MINUTES));

        int count = expiration.expirePendingBefore(now.minus(15, ChronoUnit.MINUTES), now);

        assertThat(count).isEqualTo(1);
        assertThat(orderState(expiredOrder)).containsExactly("CANCELLED", "FAILED");
        assertThat(orderState(freshOrder)).containsExactly("PENDING", "PENDING");
        assertThat(orderState(codOrder)).containsExactly("PENDING", "PENDING");
        assertThat(reserved(expiredVariant)).isZero();
        assertThat(reserved(freshVariant)).isEqualTo(1);
        assertThat(reserved(codVariant)).isEqualTo(1);
        verify(promotions).revertUsage("SAVE10");
        assertThat(jdbc.queryForObject(
                "SELECT note FROM order_status_history WHERE order_id = ? AND status = 'CANCELLED'",
                String.class, expiredOrder)).isEqualTo("ZaloPay payment expired");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM payment_transactions WHERE order_id = ?",
                String.class, expiredOrder)).isEqualTo("PENDING");
        verify(rabbitTemplate).convertAndSend(
                eq("fashionshop.events"),
                eq(RabbitMQConfig.RK_ORDER_STATUS_CHANGED),
                argThat((Object message) -> message instanceof OrderStatusChangedMessage changed
                        && changed.orderId().equals(expiredOrder)
                        && changed.previousStatus().equals("PENDING")
                        && changed.newStatus().equals("CANCELLED")));

        reconciler.reconcilePending();

        assertThat(jdbc.queryForObject(
                "SELECT status FROM payment_transactions WHERE order_id = ?",
                String.class, expiredOrder)).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM payment_transactions WHERE order_id = ?",
                String.class, freshOrder)).isEqualTo("PENDING");
    }

    @Test
    void lateSuccessfulCallbackAfterExpirationMarksRefundedWithoutResurrectingOrReleasingAgain() {
        Instant now = Instant.parse("2026-10-05T01:00:00Z");
        UUID userId = user();
        UUID variantId = variant("late-callback", 1);
        UUID orderId = order(userId, variantId, "ZALOPAY", now.minus(16, ChronoUnit.MINUTES));
        UUID paymentId = jdbc.queryForObject(
                "SELECT id FROM payment_transactions WHERE order_id = ?", UUID.class, orderId);
        String appTransId = jdbc.queryForObject(
                "SELECT app_trans_id FROM payment_transactions WHERE order_id = ?", String.class, orderId);

        assertThat(expiration.expirePendingBefore(now.minus(15, ChronoUnit.MINUTES), now)).isEqualTo(1);
        reconciler.reconcilePending();
        assertThat(jdbc.queryForObject(
                "SELECT status FROM payment_transactions WHERE order_id = ?",
                String.class, orderId)).isEqualTo("FAILED");
        reset(rabbitTemplate);
        when(gateway.verifyCallback("late-data", "valid-mac")).thenReturn(java.util.Optional.of(
                new ZaloPayGateway.VerifiedCallback(
                        appTransId, 10_000, "zp-late", java.util.Map.of("amount", 10_000))));

        assertThat(payments.handleCallback("late-data", "valid-mac").returnCode()).isEqualTo(1);

        assertThat(orderState(orderId)).containsExactly("CANCELLED", "REFUNDED");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM payment_transactions WHERE order_id = ?",
                String.class, orderId)).isEqualTo("SUCCESS");
        assertThat(reserved(variantId)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM order_status_history WHERE order_id = ? AND status = 'CANCELLED'",
                Integer.class, orderId)).isEqualTo(1);
        verify(rabbitTemplate).convertAndSend(
                eq("fashionshop.events"),
                eq(RabbitMQConfig.RK_PAYMENT_COMPLETED),
                argThat((Object message) -> message instanceof PaymentCompletedMessage completed
                        && completed.orderId().equals(orderId)
                        && completed.paymentId().equals(paymentId)));
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users(id, email, username, password_hash, full_name, status)
                VALUES (?, ?, ?, 'hash', 'Expiration Test', 'ACTIVE')
                """, id, id + "@example.com", "u_" + id.toString().substring(0, 8));
        return id;
    }

    private UUID variant(String suffix, int reserved) {
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();
        jdbc.update("INSERT INTO categories(id, name, slug) VALUES (?, ?, ?)",
                categoryId, "Category " + suffix, "category-" + suffix);
        jdbc.update("INSERT INTO brands(id, name, slug) VALUES (?, ?, ?)",
                brandId, "Brand " + suffix, "brand-" + suffix);
        jdbc.update("""
                INSERT INTO products(id, category_id, brand_id, name, slug, base_price)
                VALUES (?, ?, ?, ?, ?, 10000.00)
                """, productId, categoryId, brandId, "Product " + suffix, "product-" + suffix);
        jdbc.update("""
                INSERT INTO product_variants(id, product_id, sku, price)
                VALUES (?, ?, ?, 10000.00)
                """, variantId, productId, "SKU-" + suffix);
        jdbc.update("""
                UPDATE inventory
                SET quantity = 10, reserved_quantity = ?
                WHERE variant_id = ?
                """, reserved, variantId);
        return variantId;
    }

    private UUID order(UUID userId, UUID variantId, String paymentMethod, Instant orderedAt) {
        return order(userId, variantId, paymentMethod, orderedAt, null);
    }

    private UUID order(UUID userId, UUID variantId, String paymentMethod, Instant orderedAt, String couponCode) {
        UUID id = UUID.randomUUID();
        String suffix = id.toString().substring(0, 8);
        jdbc.update("""
                INSERT INTO orders(id, order_number, user_id, shipping_name, shipping_phone,
                    shipping_province, shipping_district, shipping_street, subtotal, total_amount,
                    payment_method, coupon_code, ordered_at, updated_at)
                VALUES (?, ?, ?, 'Expiration Test', '0900000000', 'HCM', 'District 1',
                    'Test street', 10000.00, 10000.00, ?, ?, ?, ?)
                """, id, "EXP-" + suffix, userId, paymentMethod, couponCode,
                Timestamp.from(orderedAt), Timestamp.from(orderedAt));
        jdbc.update("""
                INSERT INTO order_items(order_id, variant_id, product_name_snapshot,
                    variant_sku_snapshot, unit_price_snapshot, quantity, subtotal)
                VALUES (?, ?, 'Product', ?, 10000.00, 1, 10000.00)
                """, id, variantId, "SKU-" + suffix);
        jdbc.update("""
                INSERT INTO order_status_history(order_id, status, note, created_at)
                VALUES (?, 'PENDING', 'Order placed', ?)
                """, id, Timestamp.from(orderedAt));
        if (paymentMethod.equals("ZALOPAY")) {
            jdbc.update("""
                    INSERT INTO payment_transactions(order_id, app_trans_id, amount, created_at, updated_at)
                    VALUES (?, ?, 10000.00, ?, ?)
                    """, id, "261005_" + suffix,
                    Timestamp.from(orderedAt), Timestamp.from(orderedAt));
        }
        return id;
    }

    private String[] orderState(UUID orderId) {
        return jdbc.queryForObject(
                "SELECT status, payment_status FROM orders WHERE id = ?",
                (result, row) -> new String[] {result.getString(1), result.getString(2)}, orderId);
    }

    private int reserved(UUID variantId) {
        return jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventory WHERE variant_id = ?", Integer.class, variantId);
    }
}
