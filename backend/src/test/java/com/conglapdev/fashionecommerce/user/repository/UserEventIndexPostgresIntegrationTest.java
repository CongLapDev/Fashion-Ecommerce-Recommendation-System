package com.conglapdev.fashionecommerce.user.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.recommendation.service.SystemBehaviorEventService;
import com.conglapdev.fashionecommerce.shared.read.GuestEventMergePort;
import com.conglapdev.fashionecommerce.shared.read.OrderPurchaseReader;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.conglapdev.fashionecommerce.user.service.UserEventWriter;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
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
class UserEventIndexPostgresIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired UserEventWriter writer;
    @Autowired GuestEventMergePort guestMerge;
    @Autowired SystemBehaviorEventService systemEvents;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM user_events");
    }

    @Test
    void idempotencyKeyIsUniqueForPurchaseReviewAndSyntheticEvents() {
        for (String key : new String[] {"PURCHASE:order-1:product-1", "REVIEW:review-1", "SEED:run-1:1"}) {
            insert(key);
            assertThatThrownBy(() -> insert(key)).isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    @Test
    void eventsWithoutIdempotencyKeyRemainAppendOnly() {
        UUID sessionId = UUID.randomUUID();
        jdbc.update("INSERT INTO user_events(session_id,event_type,metadata) VALUES (?, 'VIEW_PRODUCT', '{}'::jsonb)",
                sessionId.toString());
        jdbc.update("INSERT INTO user_events(session_id,event_type,metadata) VALUES (?, 'VIEW_PRODUCT', '{}'::jsonb)",
                sessionId.toString());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_events", Long.class)).isEqualTo(2L);
    }

    @Test
    void tv09ConcurrentWritersProduceOneLogicalPurchase() {
        Fixture fixture = fixture();
        UUID orderId = UUID.randomUUID();
        String key = "PURCHASE:" + orderId + ":" + fixture.productId();
        OrderPurchaseReader.PurchaseOrderSnapshot snapshot = new OrderPurchaseReader.PurchaseOrderSnapshot(
                orderId, fixture.userId(), "COD", Instant.parse("2026-10-12T10:00:00Z"),
                List.of(new OrderPurchaseReader.PurchasedItem(fixture.productId(), 1, BigDecimal.valueOf(100))));

        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(
                () -> systemEvents.recordPurchase(snapshot, true));
        CompletableFuture<Integer> second = CompletableFuture.supplyAsync(
                () -> systemEvents.recordPurchase(snapshot, true));
        CompletableFuture.allOf(first, second).join();

        assertThat(List.of(first.join(), second.join())).containsExactlyInAnyOrder(1, 0);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_events WHERE metadata->>'idempotencyKey'=?", Long.class, key)).isEqualTo(1L);
    }

    @Test
    void partialPurchaseRedeliveryInsertsRemainingProductWithoutFailure() {
        Fixture fixture = fixture();
        UUID secondProductId = addProduct(fixture.categoryId());
        UUID orderId = UUID.randomUUID();
        Instant effectiveAt = Instant.parse("2026-10-12T10:00:00Z");
        OrderPurchaseReader.PurchaseOrderSnapshot firstProduct = new OrderPurchaseReader.PurchaseOrderSnapshot(
                orderId, fixture.userId(), "COD", effectiveAt,
                List.of(new OrderPurchaseReader.PurchasedItem(fixture.productId(), 1, BigDecimal.valueOf(100))));
        OrderPurchaseReader.PurchaseOrderSnapshot completeOrder = new OrderPurchaseReader.PurchaseOrderSnapshot(
                orderId, fixture.userId(), "COD", effectiveAt, List.of(
                        new OrderPurchaseReader.PurchasedItem(fixture.productId(), 1, BigDecimal.valueOf(100)),
                        new OrderPurchaseReader.PurchasedItem(secondProductId, 2, BigDecimal.valueOf(200))));

        assertThat(systemEvents.recordPurchase(firstProduct, true)).isEqualTo(1);
        assertThat(systemEvents.recordPurchase(completeOrder, true)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM user_events
                WHERE metadata->>'orderId'=? AND event_type='PURCHASE'
                """, Long.class, orderId.toString())).isEqualTo(2L);
    }

    @Test
    void tv11DailyViewCapCanBeComputedByUtcIdentityProductDay() {
        Fixture fixture = fixture();
        for (String timestamp : new String[] {
                "2026-10-12T01:00:00Z", "2026-10-12T02:00:00Z", "2026-10-13T01:00:00Z"}) {
            jdbc.update("""
                    INSERT INTO user_events(user_id,event_type,product_id,category_id,metadata,created_at)
                    VALUES (?, 'VIEW_PRODUCT', ?, ?, '{}'::jsonb, CAST(? AS timestamptz))
                    """, fixture.userId(), fixture.productId(), fixture.categoryId(), timestamp);
        }
        Long capped = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT user_id, product_id, (created_at AT TIME ZONE 'UTC')::date
                    FROM user_events WHERE event_type='VIEW_PRODUCT'
                    GROUP BY user_id, product_id, (created_at AT TIME ZONE 'UTC')::date
                ) daily
                """, Long.class);
        assertThat(capped).isEqualTo(2L);
    }

    @Test
    void tv12SyntheticRowsRemainSeparatelyQueryable() {
        Fixture fixture = fixture();
        jdbc.update("""
                INSERT INTO user_events(user_id,event_type,product_id,category_id,metadata)
                VALUES (?, 'VIEW_PRODUCT', ?, ?, '{}'::jsonb),
                       (?, 'VIEW_PRODUCT', ?, ?, '{"synthetic":true,"seedRunId":"run-a","idempotencyKey":"SEED:run-a:1"}'::jsonb)
                """, fixture.userId(), fixture.productId(), fixture.categoryId(),
                fixture.userId(), fixture.productId(), fixture.categoryId());
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_events WHERE COALESCE((metadata->>'synthetic')::boolean,false)=false", Long.class))
                .isEqualTo(1L);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_events WHERE metadata->>'seedRunId'='run-a'", Long.class)).isEqualTo(1L);
    }

    @Test
    void guestMergeIsIdempotentAndNeverReassignsOwnedEvents() {
        Fixture fixture = fixture();
        UUID sessionId = UUID.randomUUID();
        jdbc.update("INSERT INTO user_events(session_id,event_type,metadata) VALUES (?, 'VIEW_PRODUCT', '{}'::jsonb)",
                sessionId.toString());

        assertThat(guestMerge.merge(fixture.userId(), sessionId).mergedEventCount()).isEqualTo(1);
        assertThat(guestMerge.merge(fixture.userId(), sessionId).mergedEventCount()).isZero();
        assertThat(jdbc.queryForObject("SELECT user_id FROM user_events WHERE session_id=?", UUID.class,
                sessionId.toString())).isEqualTo(fixture.userId());
    }

    @Test
    void historicalPurchaseBackfillCanBeRerunWithoutDuplicates() {
        Fixture fixture = fixture();
        UUID orderId = UUID.randomUUID();
        Instant effectiveAt = Instant.parse("2026-09-01T03:00:00Z");
        OrderPurchaseReader.PurchaseOrderSnapshot snapshot = new OrderPurchaseReader.PurchaseOrderSnapshot(
                orderId, fixture.userId(), "ZALOPAY", effectiveAt,
                java.util.List.of(new OrderPurchaseReader.PurchasedItem(fixture.productId(), 2, BigDecimal.valueOf(125))));

        assertThat(systemEvents.recordPurchase(snapshot, true)).isEqualTo(1);
        assertThat(systemEvents.recordPurchase(snapshot, true)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_events WHERE metadata->>'idempotencyKey'=?",
                Long.class, "PURCHASE:" + orderId + ":" + fixture.productId())).isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT created_at FROM user_events WHERE metadata->>'idempotencyKey'=?",
                java.sql.Timestamp.class, "PURCHASE:" + orderId + ":" + fixture.productId()).toInstant())
                .isEqualTo(effectiveAt);
        assertThat(jdbc.queryForObject("SELECT (metadata->>'backfilled')::boolean FROM user_events WHERE metadata->>'idempotencyKey'=?",
                Boolean.class, "PURCHASE:" + orderId + ":" + fixture.productId())).isTrue();
    }

    private void insert(String key) {
        jdbc.update("""
                INSERT INTO user_events(session_id,event_type,metadata)
                VALUES (?, 'PURCHASE', jsonb_build_object('idempotencyKey', ?))
                """, UUID.randomUUID().toString(), key);
    }

    private Fixture fixture() {
        UUID userId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name) VALUES (?,?,?,?,?)",
                userId, userId + "@test.local", "u" + userId.toString().replace("-", "").substring(0, 20), "hash", "Test");
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,?,?)", categoryId, "Category", "c-" + categoryId);
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,?,?)", brandId, "Brand " + brandId, "b-" + brandId);
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price) VALUES (?,?,?,?,?,?)",
                productId, categoryId, brandId, "Product", "p-" + productId, 100);
        return new Fixture(userId, categoryId, productId);
    }

    private UUID addProduct(UUID categoryId) {
        UUID brandId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,?,?)", brandId,
                "Brand " + brandId, "b-" + brandId);
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price) VALUES (?,?,?,?,?,?)",
                productId, categoryId, brandId, "Second product", "p-" + productId, 200);
        return productId;
    }

    private record Fixture(UUID userId, UUID categoryId, UUID productId) {}
}
