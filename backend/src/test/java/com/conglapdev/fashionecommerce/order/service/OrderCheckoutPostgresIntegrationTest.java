package com.conglapdev.fashionecommerce.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.ShippingMethod;
import com.conglapdev.fashionecommerce.order.dto.CheckoutRequest;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayGateway;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import java.util.Map;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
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
class OrderCheckoutPostgresIntegrationTest {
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
        registry.add("app.zalopay.enabled", () -> "true");
        registry.add("app.zalopay.app-id", () -> "test-app");
        registry.add("app.zalopay.key1", () -> "test-key-1");
        registry.add("app.zalopay.key2", () -> "test-key-2");
        registry.add("app.zalopay.callback-url", () -> "https://api.example/callback");
        registry.add("app.zalopay.redirect-url", () -> "https://shop.example/result");
    }

    @Autowired OrderCheckoutService checkout;
    @Autowired JdbcTemplate jdbc;
    @Autowired RabbitTemplate rabbitTemplate;
    @MockitoBean ZaloPayGateway gateway;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM payment_transactions");
        jdbc.update("DELETE FROM order_status_history");
        jdbc.update("DELETE FROM order_items");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM order_daily_counters");
        jdbc.update("DELETE FROM cart_items");
        jdbc.update("DELETE FROM carts");
        jdbc.update("DELETE FROM inventory");
        jdbc.update("DELETE FROM product_variants");
        jdbc.update("DELETE FROM products");
        jdbc.update("DELETE FROM brands");
        jdbc.update("DELETE FROM categories");
        jdbc.update("DELETE FROM addresses");
        jdbc.update("DELETE FROM users");
        reset(gateway, rabbitTemplate);
    }

    @Test
    void codCheckoutUsesCatalogSnapshotAndKeepsOrderPendingForAdminConfirmation() {
        Fixture fixture = fixture();

        var result = checkout.checkout(fixture.userId(), new CheckoutRequest(
                fixture.addressId(), PaymentMethod.COD, ShippingMethod.STANDARD, null, "Leave at door", null));

        assertThat(result.orderNumber()).matches("FS-\\d{8}-00001");
        assertThat(result.status().name()).isEqualTo("PENDING");
        assertThat(result.totalAmount()).isEqualByComparingTo("130000.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cart_items", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT reserved_quantity FROM inventory WHERE variant_id = ?",
                Integer.class, fixture.variantId())).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT product_name_snapshot FROM order_items WHERE order_id = ?",
                String.class, result.id())).isEqualTo("Snapshot Shirt");
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.EVENTS_EXCHANGE),
                eq(RabbitMQConfig.RK_ORDER_CREATED),
                argThat((Object message) -> message instanceof OrderCreatedMessage created
                        && created.orderId().equals(result.id())
                        && created.orderNumber().equals(result.orderNumber())
                        && created.orderStatus().equals("PENDING")
                        && created.paymentMethod().equals("COD")
                        && created.items().size() == 1
                        && created.items().getFirst().productName().equals("Snapshot Shirt")
                        && created.items().getFirst().quantity() == 2));
        verify(rabbitTemplate, never()).convertAndSend(
                eq(RabbitMQConfig.EVENTS_EXCHANGE), eq(RabbitMQConfig.RK_ORDER_STATUS_CHANGED),
                any(Object.class));
    }

    @Test
    void zaloPayCheckoutCommitsOrderBeforeProviderAndReturnsRedirectUrl() {
        Fixture fixture = fixture();
        when(gateway.createOrder(any())).thenAnswer(invocation -> {
            ZaloPayGateway.CreateRequest providerRequest = invocation.getArgument(0);
            assertThat(providerRequest.returnUrl()).isEqualTo("http://localhost:5173/payment/return");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders", Integer.class)).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment_transactions", Integer.class)).isEqualTo(1);
            return new ZaloPayGateway.CreateResult("https://sandbox.example/pay",
                    Map.of("return_code", 1, "order_url", "https://sandbox.example/pay"));
        });

        var result = checkout.checkout(fixture.userId(), new CheckoutRequest(
                fixture.addressId(), PaymentMethod.ZALOPAY, ShippingMethod.EXPRESS, null, null,
                "http://localhost:5173/payment/return"));

        assertThat(result.paymentUrl()).isEqualTo("https://sandbox.example/pay");
        assertThat(result.status().name()).isEqualTo("PENDING");
        assertThat(result.totalAmount()).isEqualByComparingTo("150000.00");
    }

    @Test
    void providerFailureCompensatesStockAndCart() {
        Fixture fixture = fixture();
        when(gateway.createOrder(any())).thenThrow(new AppException(
                HttpStatus.BAD_GATEWAY, "ZALOPAY_UNAVAILABLE", "ZaloPay unavailable"));

        assertThatThrownBy(() -> checkout.checkout(fixture.userId(), new CheckoutRequest(
                fixture.addressId(), PaymentMethod.ZALOPAY, ShippingMethod.STANDARD, null, null, null)))
                .isInstanceOf(AppException.class);

        assertThat(jdbc.queryForObject("SELECT status FROM orders", String.class)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT reserved_quantity FROM inventory WHERE variant_id = ?",
                Integer.class, fixture.variantId())).isZero();
        assertThat(jdbc.queryForObject("SELECT quantity FROM cart_items WHERE cart_id = ?",
                Integer.class, fixture.cartId())).isEqualTo(2);
    }

    private Fixture fixture() {
        UUID userId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();
        UUID cartId = UUID.randomUUID();
        String suffix = userId.toString().substring(0, 8);
        jdbc.update("""
                INSERT INTO users(id, email, username, password_hash, full_name, status)
                VALUES (?, ?, ?, 'hash', 'Checkout Test', 'ACTIVE')
                """, userId, userId + "@example.com", "checkout_" + suffix);
        jdbc.update("""
                INSERT INTO addresses(id, user_id, full_name, phone, province, district, ward, street, is_default)
                VALUES (?, ?, 'Receiver', '0900000000', 'HCM', 'District 1', 'Ward 1', 'Test street', TRUE)
                """, addressId, userId);
        jdbc.update("INSERT INTO categories(id, name, slug) VALUES (?, 'Category', ?)", categoryId, "cat-" + suffix);
        jdbc.update("INSERT INTO brands(id, name, slug) VALUES (?, ?, ?)", brandId, "Brand " + suffix, "brand-" + suffix);
        jdbc.update("""
                INSERT INTO products(id, category_id, brand_id, name, slug, base_price)
                VALUES (?, ?, ?, 'Snapshot Shirt', ?, 50000.00)
                """, productId, categoryId, brandId, "snapshot-shirt-" + suffix);
        jdbc.update("""
                INSERT INTO product_variants(id, product_id, sku, size, color, price)
                VALUES (?, ?, ?, 'M', 'Green', 50000.00)
                """, variantId, productId, "SKU-" + suffix);
        jdbc.update("UPDATE inventory SET quantity = 10 WHERE variant_id = ?", variantId);
        jdbc.update("INSERT INTO carts(id, user_id) VALUES (?, ?)", cartId, userId);
        jdbc.update("INSERT INTO cart_items(cart_id, variant_id, quantity) VALUES (?, ?, 2)", cartId, variantId);
        return new Fixture(userId, addressId, variantId, cartId);
    }

    @Test
    void twoCustomersCheckingOutTheLastUnitProduceOneOrderAndOneInsufficientStock() throws Exception {
        Fixture first = fixture();
        jdbc.update("UPDATE inventory SET quantity=1 WHERE variant_id=?", first.variantId());
        jdbc.update("UPDATE cart_items SET quantity=1 WHERE cart_id=?", first.cartId());
        Fixture second = anotherCustomer(first.variantId());
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> lastUnitAttempt(first, ready, start));
            var b = workers.submit(() -> lastUnitAttempt(second, ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder("SUCCESS", "INSUFFICIENT_STOCK");
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM orders", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT reserved_quantity FROM inventory WHERE variant_id=?", Integer.class, first.variantId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cart_items", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT quantity FROM cart_items", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT quantity-reserved_quantity FROM inventory WHERE variant_id=?", Integer.class, first.variantId())).isZero();
    }

    private String lastUnitAttempt(Fixture fixture, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
        try {
            checkout.checkout(fixture.userId(), new CheckoutRequest(fixture.addressId(), PaymentMethod.COD, ShippingMethod.STANDARD, null, null, null));
            return "SUCCESS";
        } catch (AppException failure) { return failure.code(); }
    }

    private Fixture anotherCustomer(UUID variant) {
        UUID user=UUID.randomUUID(), address=UUID.randomUUID(), cart=UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name,status) VALUES (?,?,?,'hash','Last Unit Customer','ACTIVE')", user, user+"@example.com", user.toString());
        jdbc.update("INSERT INTO addresses(id,user_id,full_name,phone,province,district,ward,street,is_default) VALUES (?,?,'Receiver','0900000000','HCM','District 1','Ward 1','Test street',true)", address,user);
        jdbc.update("INSERT INTO carts(id,user_id) VALUES (?,?)", cart,user);
        jdbc.update("INSERT INTO cart_items(cart_id,variant_id,quantity) VALUES (?,?,1)", cart,variant);
        return new Fixture(user,address,variant,cart);
    }

    private record Fixture(UUID userId, UUID addressId, UUID variantId, UUID cartId) {}
}
