package com.conglapdev.fashionecommerce.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.cart.service.CartService;
import com.conglapdev.fashionecommerce.cart.service.CheckoutCartItem;
import com.conglapdev.fashionecommerce.inventory.service.InventoryService;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.dto.CancelOrderRequest;
import com.conglapdev.fashionecommerce.order.dto.UpdateOrderStatusRequest;
import com.conglapdev.fashionecommerce.order.repository.OrderNumberRepository;
import com.conglapdev.fashionecommerce.promotion.service.PromotionService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.PaymentCompletedMessage;
import com.conglapdev.fashionecommerce.shared.payment.PaymentResult;
import com.conglapdev.fashionecommerce.shared.payment.PaymentFailedResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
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
@ExtendWith(OutputCaptureExtension.class)
class OrderPostgresIntegrationTest {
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
    }

    @Autowired OrderNumberRepository numbers;
    @Autowired OrderService orders;
    @Autowired OrderCompensationService compensation;
    @Autowired JdbcTemplate jdbc;
    @Autowired RabbitTemplate rabbitTemplate;
    @MockitoBean InventoryService inventory;
    @MockitoBean CartService carts;
    @MockitoBean PromotionService promotions;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM payment_transactions");
        jdbc.update("DELETE FROM order_status_history");
        jdbc.update("DELETE FROM order_items");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM order_daily_counters");
        jdbc.update("DELETE FROM product_variants");
        jdbc.update("DELETE FROM products");
        jdbc.update("DELETE FROM brands");
        jdbc.update("DELETE FROM categories");
        jdbc.update("DELETE FROM users");
        reset(inventory, carts, promotions, rabbitTemplate);
    }

    @Test
    void dailyCounterAllocatesUniqueGaplessValuesUnderConcurrency() throws Exception {
        List<Integer> allocated = concurrent(20, () -> numbers.next(LocalDate.of(2026, 10, 5)));

        assertThat(allocated).containsExactlyInAnyOrderElementsOf(
                java.util.stream.IntStream.rangeClosed(1, 20).boxed().toList());
    }

    @Test
    void callbackAndCancellationRaceNeverResurrectsOrReleasesTwice() throws Exception {
        UUID userId = user();
        UUID variantId = UUID.randomUUID();
        UUID orderId = order(userId, variantId, null);
        PaymentResult payment = new PaymentResult(UUID.randomUUID(), orderId, "app-1", "zp-1",
                new BigDecimal("100000.00"), Instant.now());

        concurrent(2, new ArrayList<>(List.of(
                () -> { orders.paymentCompleted(payment); return null; },
                () -> { orders.cancel(userId, orderId, new CancelOrderRequest("Changed mind")); return null; }
        )));

        var row = jdbc.queryForMap("SELECT status, payment_status FROM orders WHERE id = ?", orderId);
        assertThat(row.get("status")).isEqualTo("CANCELLED");
        assertThat(row.get("payment_status")).isEqualTo("REFUNDED");
        verify(inventory, times(1)).releaseAll(any());
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM order_status_history WHERE order_id = ? AND status = 'CANCELLED'",
                Integer.class, orderId)).isEqualTo(1);
    }

    @Test
    void paymentInitializationCompensationCancelsAndRestoresResourcesExactlyOnce() {
        UUID userId = user();
        UUID variantId = UUID.randomUUID();
        UUID orderId = order(userId, variantId, "SAVE10");
        var original = List.of(new CheckoutCartItem(variantId, 2, Instant.now()));
        var placed = new PlacedOrder(orderId, userId, "FS-20261005-00001",
                com.conglapdev.fashionecommerce.order.domain.OrderStatus.PENDING,
                com.conglapdev.fashionecommerce.order.domain.PaymentStatus.PENDING,
                PaymentMethod.ZALOPAY, new BigDecimal("100000.00"), userId + "@example.com",
                null, List.of(), original);

        compensation.compensatePaymentFailure(placed);
        compensation.compensatePaymentFailure(placed);

        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId))
                .isEqualTo("CANCELLED");
        verify(inventory, times(1)).releaseAll(any());
        verify(promotions, times(1)).revertUsage("SAVE10");
        verify(carts, times(1)).restoreAfterFailedCheckout(eq(userId), eq(original));
    }

    @Test
    void successfulZaloPayPaymentPublishesConfirmedOrderSnapshotForEmail() {
        UUID userId = user();
        UUID orderId = order(userId, UUID.randomUUID(), null);
        PaymentReference reference = paymentReference(orderId);
        UUID paymentId = UUID.randomUUID();

        orders.paymentCompleted(new PaymentResult(paymentId, orderId, reference.appTransId(), "zp-paid",
                new BigDecimal("100000.00"), Instant.parse("2026-10-06T03:00:00Z")));

        verify(rabbitTemplate).convertAndSend(
                eq("fashionshop.events"),
                eq(RabbitMQConfig.RK_PAYMENT_COMPLETED),
                argThat((Object message) -> message instanceof PaymentCompletedMessage completed
                        && completed.paymentId().equals(paymentId)
                        && completed.orderId().equals(orderId)
                        && completed.order() != null
                        && completed.order().orderStatus().equals("CONFIRMED")
                        && completed.order().paymentMethod().equals("ZALOPAY")
                        && completed.order().items().size() == 1
                        && completed.order().items().getFirst().productName().equals("Shirt")));
    }

    @Test
    void cancellingPaidZaloPayOrderWarnsThatManualRefundIsRequired(CapturedOutput output) {
        UUID userId = user();
        UUID orderId = order(userId, UUID.randomUUID(), "SAVE10");
        var reference = paymentReference(orderId);
        jdbc.update("UPDATE orders SET status = 'CONFIRMED', payment_status = 'PAID' WHERE id = ?", orderId);
        jdbc.update("UPDATE payment_transactions SET status = 'SUCCESS', zp_trans_id = 'zp-paid' WHERE order_id = ?",
                orderId);

        orders.cancel(userId, orderId, new CancelOrderRequest("Changed mind"));

        assertThat(output).contains(
                "paid but cancelled, manual refund required, no ZaloPay refund API call",
                "app_trans_id=" + reference.appTransId(),
                "order_number=" + reference.orderNumber(),
                "amount=100000.00");
        verify(promotions).revertUsage("SAVE10");
    }

    @Test
    void latePaymentAfterCancellationWarnsThatManualRefundIsRequired(CapturedOutput output) {
        UUID userId = user();
        UUID orderId = order(userId, UUID.randomUUID(), null);
        var reference = paymentReference(orderId);
        orders.cancel(userId, orderId, new CancelOrderRequest("Changed mind"));

        orders.paymentCompleted(new PaymentResult(UUID.randomUUID(), orderId, reference.appTransId(), "zp-late",
                new BigDecimal("100000.00"), Instant.now()));

        assertThat(output).contains(
                "paid but cancelled, manual refund required, no ZaloPay refund API call",
                "app_trans_id=" + reference.appTransId(),
                "order_number=" + reference.orderNumber(),
                "amount=100000.00");
    }

    @Test
    void adminCanFilterOrdersAndAdvanceAValidStatus() {
        UUID userId = user();
        UUID orderId = order(userId, UUID.randomUUID(), null);
        String orderNumber = jdbc.queryForObject(
                "SELECT order_number FROM orders WHERE id = ?", String.class, orderId);
        jdbc.update("UPDATE orders SET status = 'CONFIRMED', payment_status = 'PAID' WHERE id = ?", orderId);

        var page = orders.listAll(OrderStatus.CONFIRMED, PaymentStatus.PAID,
                orderNumber.substring(orderNumber.length() - 4), 0, 20);
        var detail = orders.updateStatus(userId, orderId,
                new UpdateOrderStatusRequest(OrderStatus.PROCESSING, "Preparing order"));

        assertThat(page.content()).extracting("id").containsExactly(orderId);
        assertThat(detail.status()).isEqualTo(OrderStatus.PROCESSING);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM order_status_history WHERE order_id = ? AND status = 'PROCESSING'",
                Integer.class, orderId)).isEqualTo(1);
    }

    @Test
    void workbenchQueueExcludesPendingZaloPayAndListsOldestCodWithRecipientAndQuantity() {
        UUID userId = user();
        UUID cod = order(userId, UUID.randomUUID(), null);
        UUID online = order(userId, UUID.randomUUID(), null);
        jdbc.update("UPDATE orders SET payment_method='COD', ordered_at=now()-interval '1 hour' WHERE id=?", cod);
        var queue = orders.workQueue();
        assertThat(queue.codPending()).isEqualTo(1);
        assertThat(queue.total()).isEqualTo(2);
        assertThat(queue.latestOrderId()).isEqualTo(online);
        var page = orders.listForWorkbench(OrderStatus.PENDING, null, PaymentMethod.COD, null, 0, 20, true);
        assertThat(page.content()).hasSize(1);
        assertThat(page.content().getFirst().id()).isEqualTo(cod);
        assertThat(page.content().getFirst().recipientName()).isEqualTo("Order Test");
        assertThat(page.content().getFirst().itemQuantity()).isEqualTo(2);
    }

    @Test
    void staleExpectedStatusCannotPerformAnotherTransitionOrInventoryMutation() {
        UUID userId = user(); UUID id = order(userId, UUID.randomUUID(), null);
        jdbc.update("UPDATE orders SET payment_method='COD' WHERE id=?", id);
        orders.updateStatus(userId, id, new UpdateOrderStatusRequest(OrderStatus.CONFIRMED, null, OrderStatus.PENDING));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> orders.updateStatus(userId, id,
                new UpdateOrderStatusRequest(OrderStatus.CANCELLED, "stale cancellation", OrderStatus.PENDING)))
                .isInstanceOf(com.conglapdev.fashionecommerce.shared.exception.AppException.class)
                .hasMessage("Order changed; refresh before updating");
        assertThat(orders.getAdmin(id).status()).isEqualTo(OrderStatus.CONFIRMED);
        org.mockito.Mockito.verify(inventory, org.mockito.Mockito.never()).releaseAll(any());
    }

    @Test
    void unpaidOnlineOrderCannotBeManuallyConfirmed() {
        UUID userId = user(); UUID id = order(userId, UUID.randomUUID(), null);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> orders.updateStatus(userId, id,
                new UpdateOrderStatusRequest(OrderStatus.CONFIRMED, null, OrderStatus.PENDING)))
                .isInstanceOf(com.conglapdev.fashionecommerce.shared.exception.AppException.class)
                .hasMessage("Wait for verified payment before fulfillment");
        assertThat(orders.getAdmin(id).status()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void adminCanListOrdersWithoutOptionalFilters() {
        UUID userId = user();
        UUID orderId = order(userId, UUID.randomUUID(), null);

        var page = orders.listAll(null, null, null, 0, 20);

        assertThat(page.content()).extracting("id").containsExactly(orderId);
    }

    @Test
    void adminCancellationRevertsCouponUsage() {
        UUID userId = user();
        UUID orderId = order(userId, UUID.randomUUID(), "SAVE10");

        var detail = orders.updateStatus(userId, orderId,
                new UpdateOrderStatusRequest(OrderStatus.CANCELLED, "Cancelled by admin"));

        assertThat(detail.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(promotions).revertUsage("SAVE10");
    }

    @Test
    void deliveringCodOrderConsumesReservationAndMarksPaymentPaid() {
        UUID userId = user();
        UUID orderId = order(userId, UUID.randomUUID(), null);
        jdbc.update("UPDATE orders SET status = 'SHIPPED', payment_method = 'COD' WHERE id = ?", orderId);

        var detail = orders.updateStatus(userId, orderId,
                new UpdateOrderStatusRequest(OrderStatus.DELIVERED, null));

        assertThat(detail.status()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(detail.paymentStatus()).isEqualTo(PaymentStatus.PAID);
        verify(inventory).consumeReservedAll(any());
    }

    @Test
    void failedZaloPayReconciliationCancelsOrderAndReleasesReservation() {
        UUID userId = user();
        UUID orderId = order(userId, UUID.randomUUID(), "SAVE10");

        orders.paymentFailed(new PaymentFailedResult(
                UUID.randomUUID(), orderId, "261005_failed", new BigDecimal("100000.00"), Instant.now()));

        var row = jdbc.queryForMap("SELECT status, payment_status FROM orders WHERE id = ?", orderId);
        assertThat(row.get("status")).isEqualTo("CANCELLED");
        assertThat(row.get("payment_status")).isEqualTo("FAILED");
        verify(inventory).releaseAll(any());
        verify(promotions).revertUsage("SAVE10");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM order_status_history WHERE order_id = ? AND note = 'ZaloPay payment failed'",
                Integer.class, orderId)).isEqualTo(1);
    }

    @Test
    void pendingZaloPayOrderDetailExposesSavedPaymentUrlOnlyWhilePayable() {
        UUID userId = user();
        UUID orderId = order(userId, UUID.randomUUID(), null);
        String paymentUrl = "https://sandbox.example/pay/continue";
        jdbc.update("UPDATE payment_transactions SET raw_response = CAST(? AS jsonb) WHERE order_id = ?",
                "{\"order_url\":\"" + paymentUrl + "\"}", orderId);

        assertThat(orders.get(userId, orderId).paymentUrl()).isEqualTo(paymentUrl);

        jdbc.update("UPDATE orders SET status = 'CONFIRMED', payment_status = 'PAID' WHERE id = ?", orderId);
        assertThat(orders.get(userId, orderId).paymentUrl()).isNull();
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users(id, email, username, password_hash, full_name, status)
                VALUES (?, ?, ?, 'hash', 'Order Test', 'ACTIVE')
                """, id, id + "@example.com", "u_" + id.toString().substring(0, 8));
        return id;
    }

    private UUID order(UUID userId, UUID variantId, String couponCode) {
        catalogVariant(variantId);
        UUID id = UUID.randomUUID();
        String suffix = id.toString().substring(0, 8);
        jdbc.update("""
                INSERT INTO orders(id, order_number, user_id, shipping_name, shipping_phone,
                    shipping_province, shipping_district, shipping_street, subtotal, total_amount,
                    payment_method, coupon_code)
                VALUES (?, ?, ?, 'Order Test', '0900000000', 'HCM', 'District 1', 'Test street',
                    100000.00, 100000.00, 'ZALOPAY', ?)
                """, id, "TEST-" + suffix, userId, couponCode);
        jdbc.update("""
                INSERT INTO order_items(order_id, variant_id, product_name_snapshot,
                    variant_sku_snapshot, unit_price_snapshot, quantity, subtotal)
                VALUES (?, ?, 'Shirt', 'SKU-1', 50000.00, 2, 100000.00)
                """, id, variantId);
        jdbc.update("""
                INSERT INTO order_status_history(order_id, status, note)
                VALUES (?, 'PENDING', 'Order placed')
                """, id);
        jdbc.update("""
                INSERT INTO payment_transactions(order_id, app_trans_id, amount)
                VALUES (?, ?, 100000.00)
                """, id, "app-" + suffix);
        return id;
    }

    private PaymentReference paymentReference(UUID orderId) {
        return jdbc.queryForObject("""
                SELECT p.app_trans_id, o.order_number
                FROM payment_transactions p
                JOIN orders o ON o.id = p.order_id
                WHERE p.order_id = ?
                """, (row, number) -> new PaymentReference(row.getString(1), row.getString(2)), orderId);
    }

    private record PaymentReference(String appTransId, String orderNumber) {}

    private void catalogVariant(UUID variantId) {
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String suffix = variantId.toString().substring(0, 8);
        jdbc.update("INSERT INTO categories(id, name, slug) VALUES (?, ?, ?)",
                categoryId, "Category " + suffix, "category-" + suffix);
        jdbc.update("INSERT INTO brands(id, name, slug) VALUES (?, ?, ?)",
                brandId, "Brand " + suffix, "brand-" + suffix);
        jdbc.update("""
                INSERT INTO products(id, category_id, brand_id, name, slug, base_price)
                VALUES (?, ?, ?, 'Shirt', ?, 50000.00)
                """, productId, categoryId, brandId, "shirt-" + suffix);
        jdbc.update("""
                INSERT INTO product_variants(id, product_id, sku, price)
                VALUES (?, ?, ?, 50000.00)
                """, variantId, productId, "SKU-" + suffix);
    }

    private static <T> List<T> concurrent(int count, Callable<T> task) throws Exception {
        List<Callable<T>> tasks = new ArrayList<>();
        for (int index = 0; index < count; index++) tasks.add(task);
        return concurrent(count, tasks);
    }

    private static <T> List<T> concurrent(int count, List<Callable<T>> tasks) throws Exception {
        var ready = new CountDownLatch(count);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(count)) {
            var futures = tasks.stream().map(task -> executor.submit(() -> {
                ready.countDown();
                start.await();
                return task.call();
            })).toList();
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<T> values = new ArrayList<>();
            for (var future : futures) values.add(future.get(20, TimeUnit.SECONDS));
            return values;
        }
    }
}
