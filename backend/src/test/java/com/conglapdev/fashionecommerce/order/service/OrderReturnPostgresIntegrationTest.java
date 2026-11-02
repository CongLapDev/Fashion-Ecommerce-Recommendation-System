package com.conglapdev.fashionecommerce.order.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.conglapdev.fashionecommerce.catalog.service.CatalogInventoryReader;
import com.conglapdev.fashionecommerce.inventory.service.*;
import com.conglapdev.fashionecommerce.order.domain.*;
import com.conglapdev.fashionecommerce.order.dto.*;
import com.conglapdev.fashionecommerce.promotion.service.*;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import com.conglapdev.fashionecommerce.shared.payment.PaymentReferenceReader;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest(showSql = false, properties = {"app.inventory.lock-timeout-sql=SET LOCAL lock_timeout = '3s'"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({OrderReturnService.class, OrderReturnCouponReader.class, OrderService.class, OrderStateMachine.class,
        InventoryService.class, InventoryReturnService.class, CouponReturnService.class,
        OrderPurchaseEligibilityAdapter.class, OrderReturnPostgresIntegrationTest.TimeConfig.class})
@Testcontainers
class OrderReturnPostgresIntegrationTest {
    static final Instant NOW = Instant.parse("2026-10-21T08:00:00Z");
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
    }
    @TestConfiguration static class TimeConfig {
        @Bean Clock clock() { return Clock.fixed(NOW, ZoneOffset.UTC); }
    }
    @MockitoBean CatalogInventoryReader catalog;
    @MockitoBean PromotionService existingPromotion;
    @MockitoBean RabbitMQProducer events;
    @MockitoBean PaymentReferenceReader payments;
    @MockitoBean UserReadPort users;
    @Autowired OrderReturnService returns;
    @Autowired InventoryFacade inventory;
    @Autowired PromotionFacade promotion;
    @Autowired OrderService orders;
    @Autowired OrderPurchaseEligibilityAdapter eligibility;
    @Autowired JdbcTemplate jdbc;
    UUID user, admin, product, variant, order, coupon, item;

    @BeforeEach void fixture() {
        jdbc.execute("TRUNCATE users, products, coupons, brands, categories CASCADE");
        user = user("customer"); admin = user("admin");
        UUID category = UUID.randomUUID(), brand = UUID.randomUUID();
        product = UUID.randomUUID(); variant = UUID.randomUUID(); order = UUID.randomUUID(); coupon = UUID.randomUUID(); item = UUID.randomUUID();
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,?,?)", category, "Return", "return");
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,?,?)", brand, "Return", "return");
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status) VALUES (?,?,?,?,?,100000,'ACTIVE')",
                product, category, brand, "Shirt", "return-shirt");
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,price,size,color) VALUES (?,?,?,100000,'M','Black')", variant, product, "RETURN-M");
        jdbc.update("UPDATE inventory SET quantity=10, reserved_quantity=3 WHERE variant_id=?", variant);
        jdbc.update("INSERT INTO coupons(id,code,type,value,used_count,starts_at,expires_at,is_active) VALUES (?,'RETURN10','PERCENTAGE',10,1,?, ?,false)",
                coupon, ts(NOW.minus(Duration.ofDays(60))), ts(NOW.minus(Duration.ofDays(1))));
        jdbc.update("""
                INSERT INTO orders(id,order_number,user_id,shipping_name,shipping_phone,shipping_province,
                shipping_district,shipping_street,subtotal,shipping_fee,discount_amount,total_amount,
                payment_method,payment_status,status,coupon_code,ordered_at)
                VALUES (?,'FS-20261021-00001',?,'Receiver','0900000000','HCM','Q1','Street',200000,30000,20000,210000,
                'COD','PAID','DELIVERED','RETURN10',?)
                """, order, user, ts(NOW.minus(Duration.ofDays(10))));
        jdbc.update("""
                INSERT INTO order_items(id,order_id,variant_id,product_id,product_name_snapshot,variant_sku_snapshot,
                unit_price_snapshot,quantity,subtotal) VALUES (?,?,?,?,'Shirt','RETURN-M',100000,2,200000)
                """, item, order, variant, product);
        delivery(NOW.minus(Duration.ofDays(2)));
        when(users.findById(user)).thenReturn(Optional.of(new UserReadPort.UserSnapshot("customer@example.com", true, "Customer", null)));
        when(users.findByIds(anyCollection())).thenReturn(Map.of(user,
                new UserReadPort.UserSnapshot("customer@example.com", true, "Customer", null)));
    }

    @ParameterizedTest @EnumSource(PaymentMethod.class)
    void approvalRestoresStockAndExpiredCouponExactlyOnceWithoutRefunding(PaymentMethod method) {
        jdbc.update("UPDATE orders SET payment_method=? WHERE id=?", method.name(), order);
        var request = request();
        assertThat(returns.pendingCount()).isEqualTo(1);
        assertThat(eligibility.isOrderItemEligible(user, product, item)).isTrue();
        var approved = returns.approve(admin, request.id(), new ApproveReturnRequest(request.version(), "Received and checked"));
        assertThat(approved.status()).isEqualTo(ReturnStatus.APPROVED);
        assertThat(approved.version()).isEqualTo(1);
        assertThat(returns.approve(admin, request.id(), new ApproveReturnRequest(request.version(), "Received and checked")).id()).isEqualTo(request.id());
        inventory.restockReturn(request.id(), List.of(new ReturnItemCommand(variant, 2)));
        promotion.revertCouponUsage(order, request.id());
        assertResources(12, 0);
        assertThat(value("SELECT status FROM orders WHERE id=?", order)).isEqualTo("RETURNED");
        assertThat(value("SELECT payment_status FROM orders WHERE id=?", order)).isEqualTo("PAID");
        assertThat(returns.pendingCount()).isZero();
        assertThat(count("inventory_return_receipts")).isEqualTo(1);
        assertThat(count("coupon_return_receipts")).isEqualTo(1);
        assertThat(eligibility.isOrderItemEligible(user, product, item)).isFalse();
        assertThat(eligibility.findEligibleOrderItemIds(user, product)).isEmpty();
        assertThat(value("SELECT is_active::text FROM coupons WHERE id=?", coupon)).isEqualTo("false");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM order_status_history WHERE status='RETURNED'", Integer.class)).isEqualTo(1);
    }

    @Test void duplicateRequestsAreSerializedAndOtherUserIsDenied() throws Exception {
        var ids = concurrent(() -> returns.request(user, order, new CreateReturnRequest("reason")).id(),
                () -> returns.request(user, order, new CreateReturnRequest("reason")).id());
        assertThat(ids.get(0)).isEqualTo(ids.get(1));
        assertThat(count("order_returns")).isEqualTo(1);
        verify(events, times(1)).publish(eq(com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig.RK_RETURN_REQUESTED),
                any(com.conglapdev.fashionecommerce.shared.messaging.ReturnRequestedMessage.class));
        assertThatThrownBy(() -> returns.request(admin, order, new CreateReturnRequest("reason"))).isInstanceOf(AppException.class);
        assertResources(10, 1);
    }

    @Test void twoApprovalsOnlyRestockAndRevertCouponOnce() throws Exception {
        var request = request();
        var results = concurrent(() -> decide(request, true), () -> decide(request, true));
        assertThat(results).containsOnly("APPROVED");
        assertResources(12, 0);
        assertThat(count("inventory_return_receipts")).isEqualTo(1);
        assertThat(count("coupon_return_receipts")).isEqualTo(1);
    }

    @Test void approveRejectRaceHasExactlyOneDecision() throws Exception {
        var request = request();
        var results = concurrent(() -> decide(request, true), () -> decide(request, false));
        assertThat(results).contains("RETURN_VERSION_CONFLICT");
        String state = value("SELECT status FROM order_returns WHERE id=?", request.id());
        assertThat(state).isIn("APPROVED", "REJECTED");
        assertResources(state.equals("APPROVED") ? 12 : 10, state.equals("APPROVED") ? 0 : 1);
    }

    @Test void adminWithStaleVersionCannotRejectApprovedReturn() {
        var request = request();
        var approved = returns.approve(admin, request.id(), new ApproveReturnRequest(0L, "Checked"));
        assertThat(approved.version()).isEqualTo(1);
        assertThatThrownBy(() -> returns.reject(admin, request.id(), new RejectReturnRequest(0L, "Stale rejection")))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("RETURN_VERSION_CONFLICT");
        assertThatThrownBy(() -> returns.reject(admin, request.id(), new RejectReturnRequest(1L, "Opposite decision")))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("RETURN_ALREADY_DECIDED");
        assertThat(returns.approve(admin, request.id(), new ApproveReturnRequest(0L, "Checked")).version()).isEqualTo(1);
        assertResources(12, 0);
    }

    @Test void requestAtExactlySevenDaysSucceedsButOneMicrosecondLaterFails() {
        jdbc.update("DELETE FROM order_status_history WHERE order_id=?", order);
        delivery(NOW.minus(Duration.ofDays(7)).minusNanos(1000));
        assertThat(returns.eligibility(user, order).reason()).isEqualTo("RETURN_WINDOW_EXPIRED");
        assertThatThrownBy(this::request).isInstanceOf(AppException.class)
                .extracting("code").isEqualTo("RETURN_WINDOW_EXPIRED");
        assertThat(count("order_returns")).isZero();
        jdbc.update("DELETE FROM order_status_history WHERE order_id=?", order);
        delivery(NOW.minus(Duration.ofDays(7)));
        assertThat(returns.eligibility(user, order).eligible()).isTrue();
        assertThat(request().status()).isEqualTo(ReturnStatus.REQUESTED);
    }

    @Test void couponFailureRollsBackOrderReturnStockHistoryAndReceipt() {
        var request = request();
        jdbc.update("UPDATE orders SET coupon_code='MISSING' WHERE id=?", order);
        assertThatThrownBy(() -> returns.approve(admin, request.id(), new ApproveReturnRequest(0L, null)))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("RETURN_COUPON_REFERENCE_MISSING");
        assertResources(10, 1);
        assertThat(value("SELECT status FROM orders WHERE id=?", order)).isEqualTo("DELIVERED");
        assertThat(value("SELECT status FROM order_returns WHERE id=?", request.id())).isEqualTo("REQUESTED");
        assertThat(count("inventory_return_receipts")).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM order_status_history WHERE status='RETURNED'", Integer.class)).isZero();
    }

    @Test void missingVariantAndZeroCouponUsageDoNotPartiallyApprove() {
        var request = request();
        jdbc.update("UPDATE order_items SET variant_id=NULL WHERE id=?", item);
        assertThatThrownBy(() -> returns.approve(admin, request.id(), new ApproveReturnRequest(0L, null))).isInstanceOf(AppException.class);
        jdbc.update("UPDATE order_items SET variant_id=? WHERE id=?", variant, item);
        jdbc.update("UPDATE coupons SET used_count=0 WHERE id=?", coupon);
        assertThatThrownBy(() -> returns.approve(admin, request.id(), new ApproveReturnRequest(0L, null)))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("RETURN_COUPON_USAGE_CONFLICT");
        assertResources(10, 0);
        assertThat(count("inventory_return_receipts")).isZero();
        assertThat(value("SELECT status FROM order_returns WHERE id=?", request.id())).isEqualTo("REQUESTED");
    }

    @Test void noCouponOrderCanReturnAndChangedReceiptPayloadConflicts() {
        jdbc.update("UPDATE orders SET coupon_code=NULL WHERE id=?", order);
        var request = request();
        returns.approve(admin, request.id(), new ApproveReturnRequest(0L, null));
        assertResources(12, 1);
        assertThat(count("coupon_return_receipts")).isZero();
        assertThatThrownBy(() -> inventory.restockReturn(request.id(), List.of(new ReturnItemCommand(variant, 3))))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("RETURN_RECEIPT_MISMATCH");
        assertResources(12, 1);
    }

    @Test void rejectionAndStaleVersionPreserveAllResources() {
        var request = request();
        assertThatThrownBy(() -> returns.approve(admin, request.id(), new ApproveReturnRequest(99L, null)))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("RETURN_VERSION_CONFLICT");
        returns.reject(admin, request.id(), new RejectReturnRequest(0L, "Not accepted"));
        returns.reject(admin, request.id(), new RejectReturnRequest(0L, "Not accepted"));
        assertResources(10, 1);
        assertThat(returns.pendingCount()).isZero();
        assertThat(eligibility.isOrderItemEligible(user, product, item)).isTrue();
        assertThat(value("SELECT status FROM orders WHERE id=?", order)).isEqualTo("DELIVERED");
    }

    @Test void eligibilityUsesFirstDeliveryAndAllowsCompletedAndExactlySevenDays() {
        jdbc.update("DELETE FROM order_status_history WHERE order_id=?", order);
        delivery(NOW.minus(Duration.ofDays(7)));
        assertThat(returns.eligibility(user, order).eligible()).isTrue();
        jdbc.update("UPDATE orders SET status='COMPLETED' WHERE id=?", order);
        assertThat(returns.eligibility(user, order).eligible()).isTrue();
        delivery(NOW.minus(Duration.ofDays(8)));
        assertThat(returns.eligibility(user, order).reason()).isEqualTo("RETURN_WINDOW_EXPIRED");
    }

    @Test void adminMayApproveTimelyRequestAfterWindowAndGenericReturnedIsForbidden() {
        var request = request();
        jdbc.update("UPDATE order_status_history SET created_at=? WHERE order_id=?", ts(NOW.minus(Duration.ofDays(8))), order);
        assertThatThrownBy(() -> orders.updateStatus(admin, order, new UpdateOrderStatusRequest(OrderStatus.RETURNED, null)))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("INVALID_STATUS_TRANSITION");
        returns.approve(admin, request.id(), new ApproveReturnRequest(0L, null));
        assertResources(12, 0);
    }

    @Test void groupingMultipleLinesOfSameVariantAndSearchDetailWork() {
        jdbc.update("INSERT INTO order_items(id,order_id,variant_id,product_id,product_name_snapshot,variant_sku_snapshot,unit_price_snapshot,quantity,subtotal) VALUES (?,?,?,?,'Shirt','RETURN-M',100000,1,100000)", UUID.randomUUID(), order, variant, product);
        var request = request();
        assertThat(returns.list(ReturnStatus.REQUESTED, order.toString(), 0, 20).totalElements()).isEqualTo(1);
        assertThat(returns.list(null, "00001", 0, 20).totalElements()).isEqualTo(1);
        var listed = returns.list(null, "00001", 0, 20).content().getFirst();
        assertThat(listed.customerName()).isEqualTo("Customer");
        assertThat(listed.totalAmount()).isEqualByComparingTo("210000");
        assertThat(returns.list(null, "%", 0, 20).totalElements()).isZero();
        var detail = returns.detail(request.id());
        assertThat(detail.customerEmail()).isEqualTo("customer@example.com");
        assertThat(detail.order().shippingAddress().name()).isEqualTo("Receiver");
        assertThat(detail.order().items()).hasSize(2);
        returns.approve(admin, request.id(), new ApproveReturnRequest(0L, null));
        assertResources(13, 0);
    }

    @Test void approvedExistingReviewAndRatingAggregateArePreserved() {
        UUID review = UUID.randomUUID();
        jdbc.update("INSERT INTO reviews(id,user_id,product_id,order_item_id,rating,content,status) VALUES (?,?,?,?,1,'Does not fit','APPROVED')",
                review, user, product, item);
        jdbc.update("UPDATE products SET avg_rating=1,review_count=1 WHERE id=?", product);
        var request = request();
        returns.approve(admin, request.id(), new ApproveReturnRequest(0L, null));
        assertThat(value("SELECT status FROM reviews WHERE id=?", review)).isEqualTo("APPROVED");
        assertThat(value("SELECT content FROM reviews WHERE id=?", review)).isEqualTo("Does not fit");
        assertThat(jdbc.queryForObject("SELECT review_count FROM products WHERE id=?", Integer.class, product)).isEqualTo(1);
        assertThat(eligibility.isOrderItemEligible(user, product, item)).isFalse();
    }

    @Test void anotherDeliveredPurchaseOfSameProductRemainsEligible() {
        UUID otherOrder = UUID.randomUUID(), otherItem = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO orders(id,order_number,user_id,shipping_name,shipping_phone,shipping_province,
                shipping_district,shipping_street,subtotal,total_amount,payment_status,status)
                VALUES (?,'FS-20261021-00002',?,'Receiver','0900000000','HCM','Q1','Street',100000,100000,'PAID','DELIVERED')
                """, otherOrder, user);
        jdbc.update("INSERT INTO order_items(id,order_id,variant_id,product_id,product_name_snapshot,variant_sku_snapshot,unit_price_snapshot,quantity,subtotal) VALUES (?,?,?,?,'Shirt','RETURN-M',100000,1,100000)",
                otherItem, otherOrder, variant, product);
        var request = request();
        returns.approve(admin, request.id(), new ApproveReturnRequest(0L, null));
        assertThat(eligibility.findEligibleOrderItemIds(user, product)).containsExactly(otherItem);
    }

    private ReturnSummaryResponse request() { return returns.request(user, order, new CreateReturnRequest("Does not fit")); }
    private String decide(ReturnSummaryResponse request, boolean approve) {
        try {
            return (approve ? returns.approve(admin, request.id(), new ApproveReturnRequest(0L, null))
                    : returns.reject(admin, request.id(), new RejectReturnRequest(0L, "Rejected"))).status().name();
        } catch (AppException failure) { return failure.code(); }
    }
    private <T> List<T> concurrent(Callable<T> left, Callable<T> right) throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> { start.await(); return left.call(); });
            var b = pool.submit(() -> { start.await(); return right.call(); });
            start.countDown();
            return List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
        }
    }
    private UUID user(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name) VALUES (?,?,?,?,?)", id, name + "@example.com", name, "not-a-secret", name);
        return id;
    }
    private void delivery(Instant at) {
        jdbc.update("INSERT INTO order_status_history(id,order_id,status,created_at) VALUES (?,?,'DELIVERED',?)", UUID.randomUUID(), order, ts(at));
    }
    private void assertResources(int quantity, int usage) {
        var stock = jdbc.queryForMap("SELECT quantity,reserved_quantity FROM inventory WHERE variant_id=?", variant);
        assertThat(stock.get("quantity")).isEqualTo(quantity);
        assertThat(stock.get("reserved_quantity")).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT used_count FROM coupons WHERE id=?", Integer.class, coupon)).isEqualTo(usage);
    }
    private String value(String sql, UUID id) { return jdbc.queryForObject(sql, String.class, id); }
    private int count(String table) { return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class); }
    private static Timestamp ts(Instant time) { return Timestamp.from(time); }
}
