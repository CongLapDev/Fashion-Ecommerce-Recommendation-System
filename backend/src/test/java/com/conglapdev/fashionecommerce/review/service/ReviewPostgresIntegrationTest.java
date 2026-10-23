package com.conglapdev.fashionecommerce.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.review.dto.CreateReviewRequest;
import com.conglapdev.fashionecommerce.review.dto.ReviewResponse;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import com.conglapdev.fashionecommerce.review.repository.ReviewRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
class ReviewPostgresIntegrationTest {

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

    @Autowired ReviewService reviewService;
    @Autowired AdminReviewService adminReviewService;
    @Autowired ReviewRepository reviewRepository;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM reviews");
        jdbc.update("DELETE FROM payment_transactions");
        jdbc.update("DELETE FROM order_status_history");
        jdbc.update("DELETE FROM order_items");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM product_variants");
        jdbc.update("DELETE FROM products");
        jdbc.update("DELETE FROM brands");
        jdbc.update("DELETE FROM categories");
        jdbc.update("DELETE FROM users");
    }

    @Test
    void createPendingReview_fromDeliveredOrder_success_andAggregateUntouchedUntilApproved() {
        UUID userId = createUser("customer@example.com", "Customer One");
        UUID productId = createProduct("Classic Tee", 100000.00);
        UUID variantId = createVariant(productId, "TEE-BLK-M", 100000.00);
        UUID orderId = createOrder(userId, "DELIVERED");
        UUID orderItemId = createOrderItem(orderId, variantId, productId, 100000.00);

        // 1. Create review
        ReviewResponse created = reviewService.createReview(userId,
                new CreateReviewRequest(productId, orderItemId, 5, "Excellent quality!"));

        assertThat(created.status()).isEqualTo(ReviewStatus.PENDING);
        assertThat(created.rating()).isEqualTo(5);

        // Product aggregate still 0.00 / 0 in database
        assertProductAggregate(productId, new BigDecimal("0.00"), 0);

        // Public review list does NOT include PENDING review
        Page<ReviewResponse> publicReviews = reviewService.getProductReviews(productId, 0, 10, "newest");
        assertThat(publicReviews.getTotalElements()).isZero();

        // 2. Admin approves review
        adminReviewService.updateReviewStatus(created.id(), ReviewStatus.APPROVED);

        // Product aggregate updated to 5.00 / 1 in database
        assertProductAggregate(productId, new BigDecimal("5.00"), 1);

        // Public review list now shows the review
        publicReviews = reviewService.getProductReviews(productId, 0, 10, "newest");
        assertThat(publicReviews.getTotalElements()).isEqualTo(1);
        assertThat(publicReviews.getContent().get(0).authorName()).isEqualTo("Customer One");
    }

    @Test
    void createReview_whenOrderNotDelivered_rejectedWith403() {
        UUID userId = createUser("buyer@example.com", "Buyer");
        UUID productId = createProduct("Jeans", 250000.00);
        UUID variantId = createVariant(productId, "JEAN-32", 250000.00);
        UUID orderId = createOrder(userId, "SHIPPED"); // Not DELIVERED or COMPLETED
        UUID orderItemId = createOrderItem(orderId, variantId, productId, 250000.00);

        assertThatThrownBy(() -> reviewService.createReview(userId,
                new CreateReviewRequest(productId, orderItemId, 4, "Fit nicely")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Order item is not eligible");
    }

    @Test
    void createReview_whenUserNeverPurchased_rejectedWith403() {
        UUID userId = createUser("stranger@example.com", "Stranger");
        UUID productId = createProduct("Hat", 50000.00);

        assertThatThrownBy(() -> reviewService.createReview(userId,
                new CreateReviewRequest(productId, null, 5, "Never bought")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("You must have purchased and received this product");
    }

    @Test
    void duplicateReview_sameUserAndProduct_rejectedWith409() {
        UUID userId = createUser("shopper@example.com", "Shopper");
        UUID productId = createProduct("Jacket", 500000.00);
        UUID variantId = createVariant(productId, "JKT-L", 500000.00);
        UUID orderId = createOrder(userId, "DELIVERED");
        UUID orderItemId = createOrderItem(orderId, variantId, productId, 500000.00);

        reviewService.createReview(userId, new CreateReviewRequest(productId, orderItemId, 5, "Warm"));

        assertThatThrownBy(() -> reviewService.createReview(userId,
                new CreateReviewRequest(productId, null, 4, "Reviewing again")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("You have already reviewed this product");
    }

    @Test
    void adminRejectReview_doesNotAffectProductAggregate() {
        UUID userId = createUser("user@example.com", "User");
        UUID productId = createProduct("Shoes", 400000.00);
        UUID variantId = createVariant(productId, "SHOE-42", 400000.00);
        UUID orderId = createOrder(userId, "DELIVERED");
        UUID orderItemId = createOrderItem(orderId, variantId, productId, 400000.00);

        ReviewResponse created = reviewService.createReview(userId,
                new CreateReviewRequest(productId, orderItemId, 1, "Offensive content"));

        adminReviewService.updateReviewStatus(created.id(), ReviewStatus.REJECTED);

        assertProductAggregate(productId, new BigDecimal("0.00"), 0);

        Page<ReviewResponse> publicReviews = reviewService.getProductReviews(productId, 0, 10, "newest");
        assertThat(publicReviews.getTotalElements()).isZero();
    }

    @Test
    void idempotentApprove_doesNotChangeAggregate() {
        UUID userId = createUser("user2@example.com", "User Two");
        UUID productId = createProduct("Sneakers", 300000.00);
        UUID variantId = createVariant(productId, "SNK-41", 300000.00);
        UUID orderId = createOrder(userId, "DELIVERED");
        UUID orderItemId = createOrderItem(orderId, variantId, productId, 300000.00);

        ReviewResponse created = reviewService.createReview(userId,
                new CreateReviewRequest(productId, orderItemId, 4, "Comfortable"));

        adminReviewService.updateReviewStatus(created.id(), ReviewStatus.APPROVED);
        assertProductAggregate(productId, new BigDecimal("4.00"), 1);

        // Approve again
        adminReviewService.updateReviewStatus(created.id(), ReviewStatus.APPROVED);
        assertProductAggregate(productId, new BigDecimal("4.00"), 1);
    }

    @Test
    void crossTransition_betweenTerminalStates_isForbidden() {
        UUID userId = createUser("user3@example.com", "User Three");
        UUID productId = createProduct("Backpack", 200000.00);
        UUID variantId = createVariant(productId, "BP-1", 200000.00);
        UUID orderId = createOrder(userId, "DELIVERED");
        UUID orderItemId = createOrderItem(orderId, variantId, productId, 200000.00);

        ReviewResponse created = reviewService.createReview(userId,
                new CreateReviewRequest(productId, orderItemId, 5, "Solid"));

        adminReviewService.updateReviewStatus(created.id(), ReviewStatus.APPROVED);

        assertThatThrownBy(() -> adminReviewService.updateReviewStatus(created.id(), ReviewStatus.REJECTED))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Cannot reject an approved review");
    }

    @Test
    void concurrentModeration_onSameProduct_updatesAggregateConsistently() throws Exception {
        UUID u1 = createUser("userA@example.com", "User A");
        UUID u2 = createUser("userB@example.com", "User B");
        UUID productId = createProduct("Hoodie", 350000.00);

        UUID v1 = createVariant(productId, "HD-M", 350000.00);
        UUID v2 = createVariant(productId, "HD-L", 350000.00);

        UUID o1 = createOrder(u1, "DELIVERED");
        UUID oi1 = createOrderItem(o1, v1, productId, 350000.00);

        UUID o2 = createOrder(u2, "COMPLETED");
        UUID oi2 = createOrderItem(o2, v2, productId, 350000.00);

        ReviewResponse r1 = reviewService.createReview(u1, new CreateReviewRequest(productId, oi1, 4, "Good hoodie"));
        ReviewResponse r2 = reviewService.createReview(u2, new CreateReviewRequest(productId, oi2, 5, "Perfect hoodie"));

        // Concurrently approve r1 and r2
        List<Callable<Void>> tasks = List.of(
                () -> { adminReviewService.updateReviewStatus(r1.id(), ReviewStatus.APPROVED); return null; },
                () -> { adminReviewService.updateReviewStatus(r2.id(), ReviewStatus.APPROVED); return null; }
        );

        concurrent(2, tasks);

        // Final aggregate must be avg=(4+5)/2 = 4.50, count=2
        assertProductAggregate(productId, new BigDecimal("4.50"), 2);
    }

    @Test
    void concurrentOppositeModeration_onSameReview_allowsOnlyOneTerminalTransition() throws Exception {
        UUID userId = createUser("terminal-race@example.com", "Terminal Racer");
        UUID productId = createProduct("Race Tee", 150000.00);
        UUID variantId = createVariant(productId, "RACE-TEE", 150000.00);
        UUID orderId = createOrder(userId, "DELIVERED");
        UUID orderItemId = createOrderItem(orderId, variantId, productId, 150000.00);
        ReviewResponse created = reviewService.createReview(userId,
                new CreateReviewRequest(productId, orderItemId, 5, "Race moderation"));

        List<Callable<String>> tasks = List.of(
                () -> moderationResult(created.id(), ReviewStatus.APPROVED),
                () -> moderationResult(created.id(), ReviewStatus.REJECTED)
        );

        List<String> results = concurrent(2, tasks);
        assertThat(results).containsExactlyInAnyOrder("SUCCESS", "INVALID_STATUS_TRANSITION");

        ReviewStatus finalStatus = reviewRepository.findById(created.id()).orElseThrow().getStatus();
        assertThat(finalStatus).isIn(ReviewStatus.APPROVED, ReviewStatus.REJECTED);
        if (finalStatus == ReviewStatus.APPROVED) {
            assertProductAggregate(productId, new BigDecimal("5.00"), 1);
        } else {
            assertProductAggregate(productId, new BigDecimal("0.00"), 0);
        }
    }

    @Test
    void concurrentCreateReview_sameUserAndProduct_oneSucceedsOneFails() throws Exception {
        UUID userId = createUser("racer@example.com", "Racer");
        UUID productId = createProduct("Cap", 80000.00);
        UUID variantId = createVariant(productId, "CAP-RED", 80000.00);
        UUID orderId = createOrder(userId, "DELIVERED");
        UUID orderItemId = createOrderItem(orderId, variantId, productId, 80000.00);

        List<Callable<Boolean>> tasks = List.of(
                () -> {
                    try {
                        reviewService.createReview(userId, new CreateReviewRequest(productId, orderItemId, 5, "Race 1"));
                        return true;
                    } catch (Exception e) {
                        return false;
                    }
                },
                () -> {
                    try {
                        reviewService.createReview(userId, new CreateReviewRequest(productId, orderItemId, 4, "Race 2"));
                        return true;
                    } catch (Exception e) {
                        return false;
                    }
                }
        );

        List<Boolean> results = concurrent(2, tasks);

        long successCount = results.stream().filter(Boolean::booleanValue).count();
        long failureCount = results.stream().filter(b -> !b).count();

        assertThat(successCount).isEqualTo(1);
        assertThat(failureCount).isEqualTo(1);
        assertThat(reviewRepository.count()).isEqualTo(1);
    }

    // Helper methods
    private UUID createUser(String email, String fullName) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users(id, email, username, password_hash, full_name, email_verified_at, status)
                VALUES (?, ?, ?, 'hash', ?, NOW(), 'ACTIVE')
                """, id, email, email.split("@")[0], fullName);
        return id;
    }

    private UUID createProduct(String name, double price) {
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String suffix = productId.toString().substring(0, 8);
        jdbc.update("INSERT INTO categories(id, name, slug) VALUES (?, ?, ?)",
                categoryId, "Cat " + suffix, "cat-" + suffix);
        jdbc.update("INSERT INTO brands(id, name, slug) VALUES (?, ?, ?)",
                brandId, "Brand " + suffix, "brand-" + suffix);
        jdbc.update("""
                INSERT INTO products(id, category_id, brand_id, name, slug, base_price, avg_rating, review_count)
                VALUES (?, ?, ?, ?, ?, ?, 0.00, 0)
                """, productId, categoryId, brandId, name, "prod-" + suffix, price);
        return productId;
    }

    private UUID createVariant(UUID productId, String sku, double price) {
        UUID variantId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO product_variants(id, product_id, sku, price)
                VALUES (?, ?, ?, ?)
                """, variantId, productId, sku, price);
        return variantId;
    }

    private UUID createOrder(UUID userId, String status) {
        UUID orderId = UUID.randomUUID();
        String orderNumber = "FS-20261007-" + orderId.toString().substring(0, 5);
        jdbc.update("""
                INSERT INTO orders(id, order_number, user_id, shipping_name, shipping_phone,
                                  shipping_province, shipping_district, shipping_street,
                                  shipping_method, subtotal, shipping_fee, discount_amount, total_amount,
                                  payment_method, payment_status, status)
                VALUES (?, ?, ?, 'Test User', '0901234567', 'Hanoi', 'Ba Dinh', '123 Street',
                        'STANDARD', 100000.00, 30000.00, 0.00, 130000.00, 'COD', 'PENDING', ?)
                """, orderId, orderNumber, userId, status);
        return orderId;
    }

    private UUID createOrderItem(UUID orderId, UUID variantId, UUID productId, double price) {
        UUID orderItemId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO order_items(id, order_id, variant_id, product_id, product_name_snapshot,
                                        variant_sku_snapshot, unit_price_snapshot, quantity, subtotal)
                VALUES (?, ?, ?, ?, 'Item Name', 'SKU-TEST', ?, 1, ?)
                """, orderItemId, orderId, variantId, productId, price, price);
        return orderItemId;
    }

    private void assertProductAggregate(UUID productId, BigDecimal expectedAvg, int expectedCount) {
        var row = jdbc.queryForMap("SELECT avg_rating, review_count FROM products WHERE id = ?", productId);
        BigDecimal avg = (BigDecimal) row.get("avg_rating");
        int count = ((Number) row.get("review_count")).intValue();
        assertThat(avg).isEqualByComparingTo(expectedAvg);
        assertThat(count).isEqualTo(expectedCount);
    }

    private String moderationResult(UUID reviewId, ReviewStatus status) {
        try {
            adminReviewService.updateReviewStatus(reviewId, status);
            return "SUCCESS";
        } catch (AppException exception) {
            return exception.code();
        }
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
