package com.conglapdev.fashionecommerce.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.notification.consumer.NotificationConsumer;
import com.conglapdev.fashionecommerce.notification.repository.NotificationRepository;
import com.conglapdev.fashionecommerce.shared.messaging.ReviewCreatedMessage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
class ReviewRuntimeSmokeTest {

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
        registry.add("management.health.rabbit.enabled", () -> "false");
        registry.add("management.health.redis.enabled", () -> "false");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired NotificationConsumer notificationConsumer;
    @Autowired NotificationRepository notificationRepository;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM notifications");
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
    @DisplayName("Phase 9 Complete Runtime Smoke Flow (Steps 1 to 10)")
    void executeFullReviewRuntimeSmokeFlow() throws Exception {
        // Step 1: Health endpoint returns UP
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        // Step 2 & 3: Setup test Customer, Admin, Product, Variant, and DELIVERED Order with OrderItem
        UUID customerId = createCustomer("customer@smoke.test", "Customer Smoke");
        UUID adminId = createAdmin("admin@smoke.test", "Admin Smoke");
        UUID productId = createProduct("Smoke Test T-Shirt");
        UUID variantId = createVariant(productId, "SMK-TEE-L");
        UUID orderId = createOrder(customerId, "DELIVERED");
        UUID orderItemId = createOrderItem(orderId, variantId, productId);

        // Step 4: Customer creates review and receives PENDING
        String createReviewPayload = """
                {
                    "productId": "%s",
                    "orderItemId": "%s",
                    "rating": 5,
                    "content": "Tuyệt vời, vải mặc rất mát và vừa vặn!"
                }
                """.formatted(productId, orderItemId);

        MvcResult createResult = mvc.perform(post("/v1/reviews")
                        .with(customerJwt(customerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createReviewPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.rating").value(5))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        UUID reviewId = UUID.fromString(createdJson.path("data").path("id").asText());
        assertThat(reviewId).isNotNull();

        // Step 5: Review does NOT appear in public API yet; summary is 0.00 / 0
        mvc.perform(get("/v1/products/{productId}/reviews", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.content").isEmpty());

        mvc.perform(get("/v1/products/{productId}/reviews/summary", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avgRating").value(0.0))
                .andExpect(jsonPath("$.data.reviewCount").value(0));

        // Step 6: Admin sees review pending and approves it
        mvc.perform(get("/v1/admin/reviews?status=PENDING")
                        .with(adminJwt(adminId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(reviewId.toString()))
                .andExpect(jsonPath("$.data.content[0].status").value("PENDING"));

        mvc.perform(put("/v1/admin/reviews/{id}/status", reviewId)
                        .with(adminJwt(adminId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // Step 7: Review appears in public API; avg rating and review count accurately updated
        mvc.perform(get("/v1/products/{productId}/reviews", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(reviewId.toString()))
                .andExpect(jsonPath("$.data.content[0].rating").value(5));

        mvc.perform(get("/v1/products/{productId}/reviews/summary", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avgRating").value(5.0))
                .andExpect(jsonPath("$.data.reviewCount").value(1))
                .andExpect(jsonPath("$.data.ratingBreakdown.5").value(1));

        // Step 8: Repeated approval is idempotent and does not distort aggregates
        mvc.perform(put("/v1/admin/reviews/{id}/status", reviewId)
                        .with(adminJwt(adminId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        mvc.perform(get("/v1/products/{productId}/reviews/summary", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avgRating").value(5.0))
                .andExpect(jsonPath("$.data.reviewCount").value(1));

        // Step 9: Reverse transition (APPROVED -> REJECTED) is rejected with 400 INVALID_STATUS_TRANSITION
        mvc.perform(put("/v1/admin/reviews/{id}/status", reviewId)
                        .with(adminJwt(adminId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));

        // Step 10: RabbitMQ Consumer produces accurate notifications
        String eventJson = objectMapper.writeValueAsString(
                new ReviewCreatedMessage(reviewId, productId, customerId, "customer@smoke.test", 5, Instant.now()));
        org.springframework.amqp.core.MessageProperties props = new org.springframework.amqp.core.MessageProperties();
        props.setHeader("__TypeId__", ReviewCreatedMessage.class.getName());
        props.setContentType("application/json");
        org.springframework.amqp.core.Message amqpMessage = new org.springframework.amqp.core.Message(eventJson.getBytes(), props);
        notificationConsumer.onEvent(amqpMessage);

        var customerNotifs = notificationRepository.findByUserIdOrderByCreatedAtDesc(customerId, Pageable.unpaged()).getContent();
        assertThat(customerNotifs).hasSize(1);
        assertThat(customerNotifs.get(0).getTitle()).isEqualTo("Review Submitted");
        assertThat(customerNotifs.get(0).getContent()).contains("awaiting moderation");

        var adminNotifs = notificationRepository.findByUserIdOrderByCreatedAtDesc(adminId, Pageable.unpaged()).getContent();
        assertThat(adminNotifs).hasSize(1);
        assertThat(adminNotifs.get(0).getTitle()).isEqualTo("New Review Pending Moderation");
        assertThat(adminNotifs.get(0).getContent()).contains("awaiting moderation");
    }

    private JwtRequestPostProcessor customerJwt(UUID customerId) {
        return jwt().jwt(token -> token.subject(customerId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private JwtRequestPostProcessor adminJwt(UUID adminId) {
        return jwt().jwt(token -> token.subject(adminId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private UUID createCustomer(String email, String fullName) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users(id, email, username, password_hash, full_name, email_verified_at, status)
                VALUES (?, ?, ?, 'hash', ?, NOW(), 'ACTIVE')
                """, id, email, email.split("@")[0], fullName);
        jdbc.update("INSERT INTO user_roles(user_id, role_id) SELECT ?, id FROM roles WHERE name = 'ROLE_CUSTOMER'", id);
        return id;
    }

    private UUID createAdmin(String email, String fullName) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users(id, email, username, password_hash, full_name, email_verified_at, status)
                VALUES (?, ?, ?, 'hash', ?, NOW(), 'ACTIVE')
                """, id, email, email.split("@")[0], fullName);
        jdbc.update("INSERT INTO user_roles(user_id, role_id) SELECT ?, id FROM roles WHERE name = 'ROLE_ADMIN'", id);
        return id;
    }

    private UUID createProduct(String name) {
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String suffix = productId.toString().substring(0, 8);
        jdbc.update("INSERT INTO categories(id, name, slug) VALUES (?, ?, ?)",
                categoryId, "Cat " + suffix, "cat-" + suffix);
        jdbc.update("INSERT INTO brands(id, name, slug) VALUES (?, ?, ?)",
                brandId, "Brand " + suffix, "brand-" + suffix);
        jdbc.update("""
                INSERT INTO products(id, category_id, brand_id, name, slug, base_price, avg_rating, review_count, status)
                VALUES (?, ?, ?, ?, ?, 250000.00, 0.00, 0, 'ACTIVE')
                """, productId, categoryId, brandId, name, "prod-" + suffix);
        return productId;
    }

    private UUID createVariant(UUID productId, String sku) {
        UUID variantId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO product_variants(id, product_id, sku, price, is_active)
                VALUES (?, ?, ?, 250000.00, true)
                """, variantId, productId, sku);
        return variantId;
    }

    private UUID createOrder(UUID customerId, String status) {
        UUID orderId = UUID.randomUUID();
        String orderNumber = "FS-20261007-" + orderId.toString().substring(0, 5);
        jdbc.update("""
                INSERT INTO orders(id, order_number, user_id, shipping_name, shipping_phone,
                                  shipping_province, shipping_district, shipping_street,
                                  shipping_method, subtotal, shipping_fee, discount_amount, total_amount,
                                  payment_method, payment_status, status)
                VALUES (?, ?, ?, 'Customer Smoke', '0901234567', 'TP HCM', 'Quan 1', 'Le Loi',
                        'STANDARD', 250000.00, 30000.00, 0.00, 280000.00, 'COD', 'PENDING', ?)
                """, orderId, orderNumber, customerId, status);
        return orderId;
    }

    private UUID createOrderItem(UUID orderId, UUID variantId, UUID productId) {
        UUID itemId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO order_items(id, order_id, variant_id, product_id, product_name_snapshot,
                                        variant_sku_snapshot, unit_price_snapshot, quantity, subtotal)
                VALUES (?, ?, ?, ?, 'Smoke Test T-Shirt', 'SMK-TEE-L', 250000.00, 1, 250000.00)
                """, itemId, orderId, variantId, productId);
        return itemId;
    }
}
