package com.conglapdev.fashionecommerce.recommendation;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.recommendation.model.PreferenceSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.PricePreference;
import com.conglapdev.fashionecommerce.recommendation.service.*;
import com.conglapdev.fashionecommerce.shared.read.InventoryAvailabilityReader;
import com.conglapdev.fashionecommerce.shared.read.OrderPurchaseReader;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestMessagingConfig.class, RecommendationOnlineIntegrationTest.RealRedis.class})
@Testcontainers
class RecommendationOnlineIntegrationTest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    @Container static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> "");
        registry.add("app.recommendation.scheduler.enabled", () -> "false");
        registry.add("app.recommendation.purchase-backfill-enabled", () -> "false");
    }

    @TestConfiguration static class RealRedis {
        @Bean @Primary StringRedisTemplate actualRedis(RedisConnectionFactory connection) {
            return new StringRedisTemplate(connection);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired StringRedisTemplate redis;
    @Autowired CandidateCache cache;
    @Autowired PreferenceSnapshotStore snapshots;
    @Autowired RecommendationPrecomputeCoordinator coordinator;
    @Autowired InventoryAvailabilityReader inventory;
    @Autowired SessionEventStore sessions;
    @Autowired SystemBehaviorEventService events;
    @Autowired TransactionTemplate transactions;
    @Autowired EventCatalogReader catalog;
    @Autowired UserBehaviorReader behavior;
    @MockitoSpyBean CandidateScoringService scoring;
    @MockitoSpyBean DeferredRecommendationRefreshTrigger refresh;
    @MockitoSpyBean RedisCandidateCache redisCache;
    @MockitoSpyBean javax.sql.DataSource dataSource;

    private UUID user, category, brand, available, empty, inactive;

    @BeforeEach void fixture() {
        // Each fixture replaces the catalog, so it must not reuse another fixture's RAM context.
        org.springframework.test.util.ReflectionTestUtils.setField(coordinator, "sharedContext", null);
        redis.getConnectionFactory().getConnection().serverCommands().flushDb();
        cache.replaceTrending(List.of());
        jdbc.update("DELETE FROM user_events");
        jdbc.update("DELETE FROM user_preference_snapshots");
        jdbc.update("DELETE FROM inventory");
        jdbc.update("DELETE FROM product_variants");
        jdbc.update("DELETE FROM products");
        user = UUID.randomUUID(); category = UUID.randomUUID(); brand = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name) VALUES (?,?,?,?,?)", user,
                user + "@test.local", "u" + user.toString().replace("-", "").substring(0, 20), "hash", "Test");
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,?,?)", category, "Category", "c-" + category);
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,?,?)", brand, "Brand " + brand, "b-" + brand);
        available = product(true, 5, 1);
        empty = product(true, 5, 5);
        inactive = product(false, 5, 0);
    }

    @Autowired BehaviorEventService publicEvents;

    @Test void contextCatalogLookupIsBoundedOrderedAndHonorsParentActivation() {
        jdbc.update("UPDATE products SET status='INACTIVE' WHERE id=?", inactive);
        jdbc.update("UPDATE products SET total_sold=10 WHERE id=?", available);
        jdbc.update("UPDATE products SET total_sold=20 WHERE id=?", empty);
        assertThat(catalog.findContextCandidates(category, brand, 1))
                .extracting(EventCatalogReader.ScoringProductSnapshot::productId).containsExactly(empty);
        assertThat(catalog.findContextCandidates(category, brand, 40))
                .extracting(EventCatalogReader.ScoringProductSnapshot::productId).containsExactly(empty, available);
        assertThat(catalog.findContextCandidates(category, brand, 0)).isEmpty();
        assertThat(catalog.findContextCandidates(null, null, 40)).isEmpty();
        for (int i = 0; i < 45; i++) {
            UUID id = UUID.randomUUID();
            jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price) VALUES (?,?,?,?,?,100)",
                    id, category, brand, "Context " + i, "context-" + id);
        }
        assertThat(catalog.findContextCandidates(category, brand, 500)).hasSize(40);
        jdbc.update("UPDATE categories SET is_active=false WHERE id=?", category);
        assertThat(catalog.findContextCandidates(category, brand, 40)).isEmpty();
        jdbc.update("UPDATE categories SET is_active=true WHERE id=?", category);
        jdbc.update("UPDATE brands SET is_active=false WHERE id=?", brand);
        assertThat(catalog.findContextCandidates(category, brand, 40)).isEmpty();
    }

    @Test void publicFreshnessIsAfterCommitEvenInsideAnOuterTransactionAndNeverOnRollback() {
        var request = new com.conglapdev.fashionecommerce.recommendation.dto.EventRequest(
                "ADD_TO_CART", available, Map.of());
        clearInvocations(refresh);
        transactions.execute(status -> {
            publicEvents.record(request, user, UUID.randomUUID(), "127.0.0.1");
            verify(refresh, never()).behaviorChanged(eq(user), any(UserEventType.class));
            status.setRollbackOnly();
            return null;
        });
        verify(refresh, never()).behaviorChanged(eq(user), any(UserEventType.class));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_events WHERE user_id=?", Long.class, user)).isZero();
    }

    @Test void httpContextBoostsWithoutWritingEventsAndExcludesItsOwnProduct() throws Exception {
        cache.replaceTrending(List.of(candidate(available)));
        mvc.perform(get("/v1/recommendations").param("contextProductId", available.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.recommendations[0].finalScore").value(1.25));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_events", Long.class)).isZero();
        mvc.perform(get("/v1/recommendations").param("contextProductId", available.toString())
                .param("excludeProductId", available.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.recommendations.length()").value(0));
    }

    @Test void inventoryBulkUsesExactlyOneSqlAndHonorsActiveVariantAndReservation() throws Exception {
        var statements = new java.util.concurrent.atomic.AtomicInteger();
        doAnswer(invocation -> {
            java.sql.Connection connection = (java.sql.Connection) invocation.callRealMethod();
            return java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[] {java.sql.Connection.class}, (proxy, method, args) -> {
                        if (method.getName().equals("prepareStatement")) statements.incrementAndGet();
                        try { return method.invoke(connection, args); }
                        catch (java.lang.reflect.InvocationTargetException error) { throw error.getCause(); }
                    });
        }).when(dataSource).getConnection();
        assertThat(inventory.findAvailableProductIds(List.of(available, empty, inactive)))
                .containsExactly(available);
        assertThat(statements.get()).isEqualTo(1);
        assertThat(inventory.findAvailableProductIds(List.of())).isEmpty();
        assertThat(statements.get()).isEqualTo(1);
    }

    @Test void personalizedFiltersStockPurchasedAndPdpWithoutLeakingMetadata() throws Exception {
        UUID bought = product(true, 5, 0), excluded = product(true, 5, 0);
        purchaseRow(bought);
        cache.replaceUser(user, List.of(candidate(available), candidate(empty), candidate(inactive),
                candidate(bought), candidate(excluded)));
        mvc.perform(get("/v1/recommendations").with(jwt().jwt(token -> token.subject(user.toString())))
                .param("excludeProductId", excluded.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.source").value("personalized"))
                .andExpect(jsonPath("$.data.recommendations.length()").value(1))
                .andExpect(jsonPath("$.data.recommendations[0].productId").value(available.toString()))
                .andExpect(jsonPath("$.data.recommendations[0].categoryId").doesNotExist());
    }

    @Test void staleCachedProductIsRecheckedThroughCatalog() throws Exception {
        cache.replaceTrending(List.of(candidate(available)));
        jdbc.update("UPDATE products SET status='INACTIVE' WHERE id=?", available);
        mvc.perform(get("/v1/recommendations")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recommendations.length()").value(0));
    }

    @Test void guestSessionBoostReadsRealRedisAndRejectsInvalidHeaderAndK() throws Exception {
        UUID session = UUID.randomUUID();
        cache.replaceTrending(List.of(candidate(available)));
        sessions.upsert(session, available, category, brand, BigDecimal.valueOf(100),
                UserEventType.VIEW_PRODUCT, Instant.now(), Map.of());
        mvc.perform(get("/v1/recommendations").header("X-Session-Id", session.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.source").value("trending"))
                .andExpect(jsonPath("$.data.recommendations[0].finalScore").value(org.hamcrest.Matchers.greaterThan(1.24)));
        mvc.perform(get("/v1/recommendations").header("X-Session-Id", "invalid"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_SESSION_ID"));
        mvc.perform(get("/v1/recommendations").param("k", "21")).andExpect(status().isBadRequest());
    }

    @Test void twoConcurrentMissRequestsReturnTrendingAndComputeOnce() throws Exception {
        snapshots.upsert(new PreferenceSnapshot(user, Map.of(), Map.of(), PricePreference.empty(), 1, Instant.now()));
        cache.replaceTrending(List.of(candidate(available)));
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        doAnswer(invocation -> { started.countDown(); assertThat(release.await(10, TimeUnit.SECONDS)).isTrue();
            return invocation.callRealMethod(); }).when(scoring).recomputeUser(eq(user), any(), any());
        try {
            mvc.perform(get("/v1/recommendations").with(jwt().jwt(token -> token.subject(user.toString()))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.source").value("trending"));
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            mvc.perform(get("/v1/recommendations").with(jwt().jwt(token -> token.subject(user.toString()))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.source").value("trending"));
            verify(scoring, times(1)).recomputeUser(eq(user), any(), any());
        } finally { release.countDown(); }
        awaitCache();
        assertThat(redis.getExpire("rec:" + user)).isBetween(25000L, 25200L);
        assertThat(redis.hasKey("rec:compute:" + user)).isFalse();
    }

    @Test void adminPermissionsAndConcurrentRequestsReturn200And409() throws Exception {
        mvc.perform(post("/v1/admin/recommendations/users/" + user + "/recompute"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/admin/recommendations/users/" + user + "/recompute")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        doAnswer(invocation -> { started.countDown(); assertThat(release.await(10, TimeUnit.SECONDS)).isTrue();
            return invocation.callRealMethod(); }).when(scoring).recomputeUser(eq(user), any(), any());
        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> {
            try { return mvc.perform(post("/v1/admin/recommendations/users/" + user + "/recompute")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                    .andReturn().getResponse().getStatus(); }
            catch (Exception error) { throw new CompletionException(error); }
        });
        try {
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            mvc.perform(post("/v1/admin/recommendations/users/" + user + "/recompute")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("RECOMPUTE_IN_PROGRESS"));
        } finally { release.countDown(); }
        assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(200);
        assertThat(snapshots.findByUserId(user)).isPresent();
        assertThat(cache.readUser(user)).isNotEmpty();
    }

    @Test void purchaseTwoProductsTriggersOnceAfterCommitAndRedeliveryIsNoop() {
        var order = new OrderPurchaseReader.PurchaseOrderSnapshot(UUID.randomUUID(), user, "COD", Instant.now(),
                List.of(new OrderPurchaseReader.PurchasedItem(available, 1, BigDecimal.valueOf(100)),
                        new OrderPurchaseReader.PurchasedItem(empty, 2, BigDecimal.valueOf(120))));
        doAnswer(invocation -> { assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_events WHERE user_id=?", Long.class, user)).isEqualTo(2);
            return null; }).when(refresh).behaviorChanged(user);
        transactions.executeWithoutResult(status -> {
            assertThat(events.recordPurchase(order, false)).isEqualTo(2);
            verify(refresh, never()).behaviorChanged(user);
        });
        verify(refresh, times(1)).behaviorChanged(user);
        assertThat(events.recordPurchase(order, false)).isZero();
        verify(refresh, times(1)).behaviorChanged(user);
    }

    @Test void purchaseRollbackDoesNotTriggerOrPersistEvents() {
        var order = new OrderPurchaseReader.PurchaseOrderSnapshot(UUID.randomUUID(), user, "COD", Instant.now(),
                List.of(new OrderPurchaseReader.PurchasedItem(available, 1, BigDecimal.valueOf(100))));
        transactions.executeWithoutResult(status -> { events.recordPurchase(order, false); status.setRollbackOnly(); });
        verify(refresh, never()).behaviorChanged(user);
        assertThat(behavior.findPurchasedProductIds(user)).isEmpty();
    }

    @Test void redisCacheWriteFailureCannotRollbackSnapshot() {
        doThrow(new IllegalStateException("Redis unavailable")).when(redisCache).replaceUser(eq(user), anyList());
        assertThatThrownBy(() -> coordinator.recompute(user)).isInstanceOf(IllegalStateException.class);
        assertThat(snapshots.findByUserId(user)).isPresent();
        assertThat(redis.hasKey("rec:compute:" + user)).isTrue();
    }

    @Test void redisUnavailableServingReturnsDatabaseBootstrapInsteadOf500() throws Exception {
        doThrow(new IllegalStateException("Redis unavailable")).when(redisCache).readTrending();
        doThrow(new IllegalStateException("Redis unavailable")).when(redisCache).replaceTrending(anyList());
        mvc.perform(get("/v1/recommendations")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.source").value("trending"))
                .andExpect(jsonPath("$.data.recommendations.length()").value(1));
    }

    @Test void coldUserFallsBackWithoutCreatingLongTermSnapshot() throws Exception {
        cache.replaceTrending(List.of(candidate(available)));
        mvc.perform(get("/v1/recommendations").with(jwt().jwt(token -> token.subject(user.toString()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.source").value("trending"));
        verify(scoring, never()).recomputeUser(eq(user), any(), any());
        assertThat(snapshots.findByUserId(user)).isEmpty();
    }

    @Test void firstHistoryRequestInitializesSnapshotOnceInBackground() throws Exception {
        cache.replaceTrending(List.of(candidate(available)));
        jdbc.update("""
                INSERT INTO user_events(user_id,event_type,product_id,category_id,metadata)
                VALUES (?,'ADD_TO_CART',?,?,CAST(? AS jsonb))
                """,user,available,category,"{\"brandId\":\""+brand+"\",\"price\":100}");
        assertThat(snapshots.findByUserId(user)).isEmpty();
        CountDownLatch started=new CountDownLatch(1), release=new CountDownLatch(1);
        doAnswer(invocation->{
            started.countDown();
            assertThat(release.await(10,TimeUnit.SECONDS)).isTrue();
            return invocation.callRealMethod();
        }).when(scoring).recomputeUser(eq(user),any(),any());
        try {
            mvc.perform(get("/v1/recommendations").with(jwt().jwt(token->token.subject(user.toString()))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.source").value("trending"));
            assertThat(started.await(3,TimeUnit.SECONDS)).isTrue();
            mvc.perform(get("/v1/recommendations").with(jwt().jwt(token->token.subject(user.toString()))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.source").value("trending"));
            verify(scoring,times(1)).recomputeUser(eq(user),any(),any());
        } finally { release.countDown(); }
        awaitCache();
        assertThat(snapshots.findByUserId(user)).get()
                .extracting(PreferenceSnapshot::interactionCount).isEqualTo(1L);
        assertThat(redis.getExpire("rec:"+user)).isBetween(25000L,25200L);
        mvc.perform(get("/v1/recommendations").with(jwt().jwt(token->token.subject(user.toString()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.source").value("personalized"))
                .andExpect(jsonPath("$.data.recommendations[0].productId").value(available.toString()))
                .andExpect(jsonPath("$.data.recommendations[0].baseScore").value(0.85));
        verify(scoring,times(1)).recomputeUser(eq(user),any(),any());
    }

    @Test void guestRequestDoesNotInitializeAuthenticatedUsersHistory() throws Exception {
        cache.replaceTrending(List.of(candidate(available)));
        purchaseRow(available);
        mvc.perform(get("/v1/recommendations"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.source").value("trending"));
        verify(scoring,never()).recomputeUser(any(),any(),any());
        assertThat(snapshots.findByUserId(user)).isEmpty();
    }

    @Test void trendingCacheMissUsesBoundedCatalogBootstrapAndWrites15MinuteTtl() throws Exception {
        jdbc.update("UPDATE products SET total_sold=8 WHERE id=?", available);
        mvc.perform(get("/v1/recommendations")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recommendations[0].productId").value(available.toString()));
        assertThat(redis.getExpire("rec:trending")).isBetween(850L, 900L);
        verify(scoring, never()).recomputeUser(any(), any(), any());
    }

    @Test void behaviorWithoutTrendingProjectionServesUncachedCatalogWhileRefreshing() throws Exception {
        purchaseRow(available);
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        doAnswer(invocation -> {
            started.countDown(); assertThat(release.await(10, TimeUnit.SECONDS)).isTrue();
            return invocation.callRealMethod();
        }).when(scoring).rebuildTrending(any());
        try {
            mvc.perform(get("/v1/recommendations")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.source").value("trending"))
                    .andExpect(jsonPath("$.data.recommendations.length()").value(1));
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
        } finally { release.countDown(); }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!redis.hasKey("rec:trending") && System.nanoTime() < deadline) Thread.sleep(20);
        // The empty projection from fixture exists, so wait for actual computed records as well.
        while (cache.readTrending().isEmpty() && System.nanoTime() < deadline) Thread.sleep(20);
        assertThat(cache.readTrending()).isNotEmpty();
    }

    private UUID product(boolean activeVariant, int quantity, int reserved) {
        UUID id = UUID.randomUUID(), variant = UUID.randomUUID();
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price) VALUES (?,?,?,?,?,100)",
                id, category, brand, "Product", "p-" + id);
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,price,is_active) VALUES (?,?,?,100,?)",
                variant, id, "sku-" + variant, activeVariant);
        jdbc.update("UPDATE inventory SET quantity=?,reserved_quantity=? WHERE variant_id=?", quantity, reserved, variant);
        return id;
    }

    private CandidateRecord candidate(UUID id) {
        return new CandidateRecord(id, BigDecimal.ONE, category, brand, BigDecimal.valueOf(100), Instant.now(), 2);
    }

    private void purchaseRow(UUID product) {
        jdbc.update("INSERT INTO user_events(user_id,event_type,product_id,metadata) VALUES (?,'PURCHASE',?,'{}'::jsonb)", user, product);
    }

    private void awaitCache() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while ((!redis.hasKey("rec:" + user) || redis.hasKey("rec:compute:" + user)) && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertThat(cache.readUser(user)).isNotEmpty();
    }
}
