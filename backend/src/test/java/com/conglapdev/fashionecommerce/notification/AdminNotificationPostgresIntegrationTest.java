package com.conglapdev.fashionecommerce.notification;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.auth.service.JwtService;
import com.conglapdev.fashionecommerce.notification.consumer.AdminNotificationConsumer;
import com.conglapdev.fashionecommerce.notification.service.AdminNotificationService;
import com.conglapdev.fashionecommerce.inventory.service.*;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.*;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.*;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminNotificationPostgresIntegrationTest {
    @Container static final PostgreSQLContainer<?> PG = new PostgreSQLContainer<>("postgres:16-alpine");
    @Container static final GenericContainer<?> RABBIT = new GenericContainer<>("rabbitmq:3.13-management-alpine")
            .withExposedPorts(5672)
            .waitingFor(org.testcontainers.containers.wait.strategy.Wait.forLogMessage(".*Server startup complete.*\\n", 1));
    @DynamicPropertySource static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", PG::getJdbcUrl); r.add("spring.datasource.username", PG::getUsername);
        r.add("spring.datasource.password", PG::getPassword); r.add("spring.datasource.driver-class-name", PG::getDriverClassName);
        r.add("spring.flyway.enabled", () -> "true"); r.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        r.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        r.add("app.inventory.lock-timeout-sql", () -> "SET LOCAL lock_timeout = '3s'");
        r.add("app.notifications.sse.heartbeat-ms", () -> "200");
        r.add("app.security.allowed-origins", () -> "http://localhost:45222");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired AdminNotificationConsumer consumer;
    @Autowired AdminNotificationService service;
    @Autowired com.conglapdev.fashionecommerce.notification.service.AdminNotificationSseHub hub;
    @org.springframework.boot.test.web.server.LocalServerPort int port;
    @Autowired ObjectMapper mapper;
    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired UserRepository users;
    @Autowired InventoryService inventory;
    @Autowired RabbitTemplate rabbitTemplate;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoSpyBean UserReadPort userPort;
    UUID admin1, admin2, customer;

    @BeforeEach void fixture() {
        hub.shutdown();
        jdbc.execute("TRUNCATE users, products, brands, categories, admin_notifications CASCADE");
        admin1 = user("admin1", "ROLE_ADMIN"); admin2 = user("admin2", "ROLE_ADMIN"); customer = user("customer", "ROLE_CUSTOMER");
        clearInvocations(rabbitTemplate);
    }
    UUID user(String name, String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name) VALUES (?,?,?,?,?)", id, name + "@example.test", name, "fixture", name);
        jdbc.update("INSERT INTO user_roles SELECT ?, id FROM roles WHERE name = ?", id, role);
        return id;
    }
    String bearer(UUID user) { return "Bearer " + jwt.issue(users.findById(user).orElseThrow()); }
    OrderCreatedMessage order(UUID id, String method) {
        return new OrderCreatedMessage(id, customer, "customer@example.test", "FS-FIXTURE", "PENDING", method,
                BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.TEN, List.of(), Instant.now());
    }
    Message message(String key, Object value) throws Exception {
        var props = new MessageProperties(); props.setReceivedRoutingKey(key);
        props.setHeader("__TypeId__", value.getClass().getName());
        return new Message(mapper.writeValueAsBytes(value), props);
    }
    long count(String table) { return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class); }
    UUID notification() { return jdbc.queryForObject("SELECT id FROM admin_notifications LIMIT 1", UUID.class); }

    private final class StreamClient implements AutoCloseable {
        final java.net.http.HttpClient client = java.net.http.HttpClient.newHttpClient();
        final java.net.http.HttpResponse<java.io.InputStream> response;
        final java.io.BufferedReader reader;
        StreamClient(UUID admin) throws Exception {
            response = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/api/v1/admin/notifications/stream"))
                    .header("Authorization", bearer(admin)).header("Accept", "text/event-stream").build(), java.net.http.HttpResponse.BodyHandlers.ofInputStream());
            reader = new java.io.BufferedReader(new java.io.InputStreamReader(response.body(), java.nio.charset.StandardCharsets.UTF_8));
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Cache-Control").orElseThrow()).contains("no-transform");
            assertThat(nextEvent().get(5, TimeUnit.SECONDS)).contains("event:ready");
        }
        CompletableFuture<String> nextEvent() {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    StringBuilder event = new StringBuilder(); String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.isEmpty()) {
                            if (event.toString().contains("data:")) return event.toString();
                            event.setLength(0);
                        } else event.append(line).append('\n');
                    }
                    return "EOF";
                } catch (java.io.IOException disconnected) { throw new java.io.UncheckedIOException(disconnected); }
            });
        }
        @Override public void close() throws Exception { response.body().close(); client.close(); }
    }

    @Test void realHttpSseBroadcastsCommittedJsonToMultipleTabsAndRemovesDisconnectedClients() throws Exception {
        try (var first = new StreamClient(admin1); var second = new StreamClient(admin1); var other = new StreamClient(admin2)) {
            assertThat(hub.connectionCount()).isEqualTo(3);
            var a = first.nextEvent(); var b = second.nextEvent(); var c = other.nextEvent();
            var tx = new TransactionTemplate(transactionManager);
            tx.executeWithoutResult(status -> {
                service.create(com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.REVIEW_PENDING,
                        "Review rolled back", "Not committed", "REVIEW", UUID.randomUUID(), "SSE_ROLLBACK");
                assertThat(a.isDone()).isFalse();
                status.setRollbackOnly();
            });
            assertThat(a.isDone()).isFalse(); assertThat(count("admin_notifications")).isZero();
            UUID ref = UUID.randomUUID();
            service.create(com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.REVIEW_PENDING,
                    "Đánh giá SSE", "Chờ duyệt", "REVIEW", ref, "SSE_COMMITTED");
            String event = a.get(5, TimeUnit.SECONDS);
            assertThat(event).contains("event:notification", "Đánh giá SSE", ref.toString());
            assertThat(b.get(5, TimeUnit.SECONDS)).contains("event:notification");
            assertThat(c.get(5, TimeUnit.SECONDS)).contains("event:notification");
            String json = event.substring(event.indexOf("data:") + 5).trim();
            assertThat(mapper.readTree(json).get("isRead").asBoolean()).isFalse();
            assertThat(count("admin_notification_recipients")).isEqualTo(2);
        }
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(8)).untilAsserted(() -> assertThat(hub.connectionCount()).isZero());
    }

    @Test void realHttpSseHasPeriodicHeartbeatAndReadChangesAreOnlySentToTheSameAdmin() throws Exception {
        try (var first = new StreamClient(admin1); var other = new StreamClient(admin2)) {
            String ping = CompletableFuture.supplyAsync(() -> {
                try { String line; while ((line = first.reader.readLine()) != null) if (line.startsWith(":ping")) return line; }
                catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
                return "EOF";
            }).get(5, TimeUnit.SECONDS);
            assertThat(ping).isEqualTo(":ping");
            service.create(com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.REVIEW_PENDING,
                    "Pending", "Review", "REVIEW", UUID.randomUUID(), "SSE_READ");
            first.nextEvent().get(5, TimeUnit.SECONDS); other.nextEvent().get(5, TimeUnit.SECONDS);
            var changed = first.nextEvent(); var untouched = other.nextEvent();
            service.markAllRead(admin1);
            assertThat(changed.get(5, TimeUnit.SECONDS)).contains("event:notifications-changed");
            assertThat(untouched.isDone()).isFalse();
            assertThat(service.unreadCount(admin2)).isEqualTo(1);
        }
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(8)).untilAsserted(() -> assertThat(hub.connectionCount()).isZero());
    }

    @Test void streamIsRoleGuardedAndRevokedAccountsHaveTheirConnectionsClosed() throws Exception {
        mvc.perform(get("/v1/admin/notifications/stream")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/admin/notifications/stream").header("Authorization", bearer(customer))).andExpect(status().isForbidden());
        try (var client = new StreamClient(admin1)) {
            var ended = client.nextEvent();
            jdbc.update("UPDATE users SET security_version=security_version+1 WHERE id=?", admin1);
            hub.heartbeat();
            assertThat(ended.get(5, TimeUnit.SECONDS)).isEqualTo("EOF");
            assertThat(hub.connectionCount()).isZero();
        }
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "notifications.browserSmoke", matches = "true")
    void realChromeConsumesBackendSseAndRecoversMissedNotifications() throws Exception {
        UUID orderId = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO orders(id,order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,
            subtotal,discount_amount,shipping_fee,total_amount,status,payment_status,payment_method,ordered_at)
            VALUES (?,'FS-SSE-DEMO',?,'Khách kiểm thử','0900000000','HCM','Q1','Địa chỉ kiểm thử',100000,0,30000,130000,'PENDING','PENDING','COD',NOW())
            """, orderId, customer);
        service.create(com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.ORDER_NEEDS_ACTION,
                "Đơn FS-SSE-DEMO chờ xác nhận", "Khách vừa đặt đơn COD.", "ORDER", orderId, "BROWSER_INITIAL");
        var root = java.nio.file.Path.of("..").toAbsolutePath().normalize();
        var output = root.resolve("backups/admin-notifications-phase-3");
        java.nio.file.Files.createDirectories(output);
        var builder = new ProcessBuilder("node", root.resolve("scripts/admin-notifications-browser-smoke.cjs").toString());
        builder.directory(root.toFile()); builder.redirectErrorStream(true);
        builder.environment().put("NOTIFICATION_SMOKE_API", "http://localhost:" + port + "/api");
        builder.environment().put("NOTIFICATION_SMOKE_TOKEN", jwt.issue(users.findById(admin1).orElseThrow()));
        builder.environment().put("NOTIFICATION_SMOKE_ORDER", orderId.toString());
        var process = builder.start();
        try (var executor = Executors.newSingleThreadExecutor()) {
            var run = executor.submit(() -> {
                try (var reader = process.inputReader(java.nio.charset.StandardCharsets.UTF_8);
                        var log = java.nio.file.Files.newBufferedWriter(output.resolve("browser.log"))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        log.write(line); log.newLine(); log.flush();
                        if (line.startsWith("SSE_ACTION ")) {
                            String action = line.substring("SSE_ACTION ".length());
                            if (action.equals("LIVE")) service.create(com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.REVIEW_PENDING,
                                    "Đánh giá mới realtime", "Một đánh giá 5 sao đang chờ duyệt.", "REVIEW", UUID.randomUUID(), "BROWSER_LIVE");
                            else if (action.equals("SIDEBAR")) {
                                for (var type : new com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type[]{
                                        com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.ORDER_NEEDS_ACTION,
                                        com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.RETURN_REQUESTED,
                                        com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.LOW_STOCK_ALERT}) {
                                    service.create(type, "Sidebar " + type, "Kiểm tra chỉ số chưa đọc.", null, null, "BROWSER_SIDEBAR_" + type);
                                }
                            }
                            else if (action.equals("OFFLINE")) service.create(com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.RETURN_REQUESTED,
                                    "Yêu cầu hoàn hàng khi mất mạng", "Thông báo được lưu khi admin offline.", "RETURN", UUID.randomUUID(), "BROWSER_OFFLINE");
                            else if (action.equals("DISCONNECT")) hub.shutdown();
                            process.outputWriter().write("ACK " + action + "\n"); process.outputWriter().flush();
                        }
                    }
                    return process.waitFor();
                }
            });
            assertThat(run.get(120, TimeUnit.SECONDS)).as("Inspect backups/admin-notifications-phase-3/browser.log").isZero();
        } finally { if (process.isAlive()) process.destroyForcibly(); }
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(8)).untilAsserted(() -> assertThat(hub.connectionCount()).isZero());
        assertThat(service.unreadCount(admin2)).isEqualTo(6);
    }

    @Test void migratesToV23AndHandlesConcurrentDuplicateDeliveriesAtomically() throws Exception {
        assertThat(jdbc.queryForObject("SELECT success FROM flyway_schema_history WHERE version='23'", Boolean.class)).isTrue();
        var event = message(RabbitMQConfig.RK_ORDER_CREATED, order(UUID.randomUUID(), "COD"));
        var gate = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tasks = new ArrayList<Future<?>>();
            for (int i = 0; i < 2; i++) tasks.add(pool.submit(() -> { gate.await(); consumer.onEvent(event); return null; }));
            gate.countDown();
            for (var task : tasks) task.get(15, TimeUnit.SECONDS);
        }
        assertThat(count("admin_notifications")).isEqualTo(1);
        assertThat(count("admin_notification_recipients")).isEqualTo(2);
    }

    @Test void onlineCreationDoesNotNotifyUntilPaidAndDuplicatePaymentIsIdempotent() throws Exception {
        UUID id = UUID.randomUUID();
        consumer.onEvent(message(RabbitMQConfig.RK_ORDER_CREATED, order(id, "ZALOPAY")));
        assertThat(count("admin_notifications")).isZero();
        var paid = new PaymentCompletedMessage(UUID.randomUUID(), id, customer, "customer@example.test", BigDecimal.TEN, "ZALOPAY", Instant.now(), order(id, "ZALOPAY"));
        consumer.onEvent(message(RabbitMQConfig.RK_PAYMENT_COMPLETED, paid));
        consumer.onEvent(message(RabbitMQConfig.RK_PAYMENT_COMPLETED, paid));
        assertThat(count("admin_notifications")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT source_event_id FROM admin_notifications", String.class)).isEqualTo("ORDER_PAID_" + id);
        var codPaid = new PaymentCompletedMessage(UUID.randomUUID(), UUID.randomUUID(), customer, "customer@example.test", BigDecimal.TEN, "COD", Instant.now(), null);
        consumer.onEvent(message(RabbitMQConfig.RK_PAYMENT_COMPLETED, codPaid));
        assertThat(count("admin_notifications")).isEqualTo(1);
    }

    @Test void unreadBreakdownIncludesEveryTypeAndTracksPrivateReadAndReadAll() throws Exception {
        for (var type : com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.values()) {
            service.create(type, "Unread " + type, null, null, null, UUID.randomUUID().toString());
        }
        service.create(com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.ORDER_NEEDS_ACTION,
                "Second order", null, null, null, UUID.randomUUID().toString());
        mvc.perform(get("/v1/admin/notifications/unread-count").header("Authorization", bearer(admin1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.count").value(5))
                .andExpect(jsonPath("$.data.byType.ORDER_NEEDS_ACTION").value(2))
                .andExpect(jsonPath("$.data.byType.RETURN_REQUESTED").value(1))
                .andExpect(jsonPath("$.data.byType.REVIEW_PENDING").value(1))
                .andExpect(jsonPath("$.data.byType.LOW_STOCK_ALERT").value(1));
        var id = jdbc.queryForObject("SELECT id FROM admin_notifications WHERE title='Second order'", UUID.class);
        service.markRead(admin1, id);
        assertThat(service.unreadSummary(admin1).byType().get(com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type.ORDER_NEEDS_ACTION)).isEqualTo(1);
        assertThat(service.unreadCount(admin2)).isEqualTo(5);
        service.markAllRead(admin1);
        mvc.perform(get("/v1/admin/notifications/unread-count").header("Authorization", bearer(admin1)))
                .andExpect(jsonPath("$.data.count").value(0))
                .andExpect(jsonPath("$.data.byType.ORDER_NEEDS_ACTION").value(0))
                .andExpect(jsonPath("$.data.byType.RETURN_REQUESTED").value(0))
                .andExpect(jsonPath("$.data.byType.REVIEW_PENDING").value(0))
                .andExpect(jsonPath("$.data.byType.LOW_STOCK_ALERT").value(0));
    }

    @org.springframework.beans.factory.annotation.Autowired jakarta.persistence.EntityManagerFactory entityManagerFactory;

    @Test void unreadSummaryUsesOneGroupedQueryEvenForAnEmptyInbox() {
        var statistics = entityManagerFactory.unwrap(org.hibernate.SessionFactory.class).getStatistics();
        boolean enabled = statistics.isStatisticsEnabled();
        try {
            statistics.setStatisticsEnabled(true); statistics.clear();
            var summary = service.unreadSummary(admin1);
            assertThat(summary.count()).isZero();
            assertThat(summary.byType()).hasSize(4);
            assertThat(summary.byType().values()).containsOnly(0L);
            assertThat(statistics.getQueryExecutionCount()).isEqualTo(1);
            assertThat(statistics.getQueries()).singleElement().asString().contains("group by n.type");
        } finally { statistics.setStatisticsEnabled(enabled); }
    }

    @Test void readAndReadAllArePrivateToEachAdminAndRepeatedReadPreservesTimestamp() throws Exception {
        consumer.onEvent(message(RabbitMQConfig.RK_ORDER_CREATED, order(UUID.randomUUID(), "COD")));
        UUID id = notification();
        mvc.perform(put("/v1/admin/notifications/{id}/read", id).header("Authorization", bearer(admin1))).andExpect(status().isOk());
        var readAt = service.list(admin1, 0, 20, false).content().getFirst().readAt();
        mvc.perform(put("/v1/admin/notifications/{id}/read", id).header("Authorization", bearer(admin1))).andExpect(status().isOk());
        assertThat(service.list(admin1, 0, 20, false).content().getFirst().readAt()).isEqualTo(readAt);
        mvc.perform(get("/v1/admin/notifications/unread-count").header("Authorization", bearer(admin1))).andExpect(jsonPath("$.data.count").value(0));
        mvc.perform(get("/v1/admin/notifications/unread-count").header("Authorization", bearer(admin2))).andExpect(jsonPath("$.data.count").value(1));
        mvc.perform(get("/v1/admin/notifications").param("unreadOnly", "true").header("Authorization", bearer(admin1))).andExpect(jsonPath("$.data.totalElements").value(0));
        mvc.perform(get("/v1/admin/notifications").header("Authorization", bearer(admin2))).andExpect(jsonPath("$.data.content[0].isRead").value(false));
        mvc.perform(put("/v1/admin/notifications/read-all").header("Authorization", bearer(admin2))).andExpect(status().isOk());
        assertThat(service.unreadCount(admin2)).isZero();
    }

    @Test void accessIsRoleGuardedAndOtherAdministratorsCannotReadUnassignedNotifications() throws Exception {
        consumer.onEvent(message(RabbitMQConfig.RK_ORDER_CREATED, order(UUID.randomUUID(), "COD")));
        UUID id = notification();
        UUID laterAdmin = user("later", "ROLE_ADMIN");
        consumer.onEvent(message(RabbitMQConfig.RK_ORDER_CREATED, order(UUID.randomUUID(), "COD")));
        assertThat(service.unreadCount(laterAdmin)).isEqualTo(1);
        mvc.perform(put("/v1/admin/notifications/{id}/read", id).header("Authorization", bearer(laterAdmin))).andExpect(status().isNotFound());
        mvc.perform(get("/v1/admin/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/admin/notifications").header("Authorization", bearer(customer))).andExpect(status().isForbidden());
        mvc.perform(put("/v1/admin/notifications/read-all").header("Authorization", bearer(customer))).andExpect(status().isForbidden());
        mvc.perform(get("/v1/admin/notifications").param("size", "101").header("Authorization", bearer(admin1))).andExpect(status().isBadRequest());
    }

    @Test void allReviewRatingsAndReturnsNotifyAndRedeliveryCreatesNoExtraRecipients() throws Exception {
        UUID returnId = UUID.randomUUID();
        var request = message(RabbitMQConfig.RK_RETURN_REQUESTED, new ReturnRequestedMessage(returnId, UUID.randomUUID(), "FS-RETURN", Instant.now()));
        consumer.onEvent(request); consumer.onEvent(request);
        for (int rating : List.of(1, 5)) {
            var review = message(RabbitMQConfig.RK_REVIEW_CREATED, new ReviewCreatedMessage(UUID.randomUUID(), UUID.randomUUID(), customer, "customer@example.test", rating, Instant.now()));
            consumer.onEvent(review); consumer.onEvent(review);
        }
        assertThat(count("admin_notifications")).isEqualTo(3);
        assertThat(count("admin_notification_recipients")).isEqualTo(6);
        assertThat(service.list(admin1, 0, 1, false).totalElements()).isEqualTo(3);
        assertThat(service.list(admin1, 0, 1, false).content()).hasSize(1);
        var timeline = service.list(admin1, 0, 20, false).content();
        assertThat(timeline).extracting(com.conglapdev.fashionecommerce.notification.dto.AdminNotificationResponse::createdAt)
                .isSortedAccordingTo(Comparator.reverseOrder());
        service.markRead(admin1, timeline.getFirst().id());
        assertThat(service.list(admin1, 0, 20, true).content()).hasSize(2)
                .allMatch(n -> !n.isRead() && n.readAt() == null);
        service.markAllRead(admin1);
        assertThat(service.unreadCount(admin1)).isZero();
        assertThat(service.unreadCount(admin2)).isEqualTo(3);
    }

    @Test void recipientFailureRollsBackNotificationAndTheSameEventCanRetry() throws Exception {
        var event = message(RabbitMQConfig.RK_REVIEW_CREATED, new ReviewCreatedMessage(UUID.randomUUID(), UUID.randomUUID(), customer, "customer@example.test", 5, Instant.now()));
        doReturn(List.of(UUID.randomUUID())).when(userPort).findAdminUserIds();
        assertThatThrownBy(() -> consumer.onEvent(event)).isInstanceOf(RuntimeException.class);
        assertThat(count("admin_notifications")).isZero();
        doReturn(List.of(admin1, admin2)).when(userPort).findAdminUserIds();
        consumer.onEvent(event);
        assertThat(count("admin_notifications")).isEqualTo(1);
        assertThat(count("admin_notification_recipients")).isEqualTo(2);
    }

    @Test void stockReservationsPublishOnCrossingOnlyAndRollbackPublishesNothing() throws Exception {
        UUID category = UUID.randomUUID(), brand = UUID.randomUUID(), product = UUID.randomUUID(), variant = UUID.randomUUID();
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,'Shirts','shirts')", category);
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,'HCL','hcl')", brand);
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status) VALUES (?,?,?,'Shirt','shirt',100000,'ACTIVE')", product, category, brand);
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,price) VALUES (?,?,'ALERT-SKU',100000)", variant, product);
        jdbc.update("UPDATE inventory SET quantity=9, reserved_quantity=0, reorder_threshold=5 WHERE variant_id=?", variant);
        var tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> { inventory.reserveAll(List.of(new StockRequest(variant, 4))); status.setRollbackOnly(); });
        verifyNoInteractions(rabbitTemplate);
        inventory.reserveAll(List.of(new StockRequest(variant, 4)));
        inventory.reserveAll(List.of(new StockRequest(variant, 1)));
        inventory.reserveAll(List.of(new StockRequest(variant, 1)));
        var emitted = org.mockito.ArgumentCaptor.forClass(LowStockAlertMessage.class);
        verify(rabbitTemplate, times(1)).convertAndSend(eq(RabbitMQConfig.EVENTS_EXCHANGE), eq(RabbitMQConfig.RK_LOW_STOCK_ALERT), emitted.capture());
        var delivered = message(RabbitMQConfig.RK_LOW_STOCK_ALERT, emitted.getValue());
        consumer.onEvent(delivered); consumer.onEvent(delivered);
        assertThat(count("admin_notifications")).isEqualTo(1);
        assertThat(count("admin_notification_recipients")).isEqualTo(2);
    }

    @Test void realRabbitMqDeliversDuplicatesToTransactionalConsumerAndAcknowledgesAfterCommit() throws Exception {
        var connection = new CachingConnectionFactory(RABBIT.getHost(), RABBIT.getMappedPort(5672));
        var broker = new RabbitAdmin(connection);
        var config = new RabbitMQConfig();
        broker.declareExchange(config.eventsExchange()); broker.declareExchange(config.dlxExchange());
        broker.declareQueue(config.adminNotificationQueue()); broker.declareQueue(config.deadLetterQueue());
        broker.declareBinding(config.deadLetterBinding());
        config.adminNotificationBindings().getDeclarablesByType(Binding.class).forEach(broker::declareBinding);
        var listener = new SimpleMessageListenerContainer(connection);
        listener.setQueueNames(RabbitMQConfig.ADMIN_NOTIFICATION_QUEUE);
        listener.setMessageListener((MessageListener) consumer::onEvent);
        listener.setDefaultRequeueRejected(false);
        listener.setAdviceChain(config.consumerRetryInterceptor());
        listener.setAcknowledgeMode(AcknowledgeMode.AUTO);
        listener.setPrefetchCount(1);
        var template = new RabbitTemplate(connection);
        template.setMessageConverter(new Jackson2JsonMessageConverter(mapper));
        try {
            listener.start();
            var event = order(UUID.randomUUID(), "COD");
            template.convertAndSend(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_ORDER_CREATED, event);
            template.convertAndSend(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_ORDER_CREATED, event);
            var online = order(UUID.randomUUID(), "ZALOPAY");
            template.convertAndSend(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_ORDER_CREATED, online);
            var paid = new PaymentCompletedMessage(UUID.randomUUID(), online.orderId(), customer, "customer@example.test", BigDecimal.TEN, "ZALOPAY", Instant.now(), online);
            var returned = new ReturnRequestedMessage(UUID.randomUUID(), UUID.randomUUID(), "FS-RETURN", Instant.now());
            var reviewed = new ReviewCreatedMessage(UUID.randomUUID(), UUID.randomUUID(), customer, "customer@example.test", 5, Instant.now());
            var stock = new LowStockAlertMessage(UUID.randomUUID(), UUID.randomUUID(), 5, 5, Instant.now());
            for (int i = 0; i < 2; i++) {
                template.convertAndSend(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_PAYMENT_COMPLETED, paid);
                template.convertAndSend(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_RETURN_REQUESTED, returned);
                template.convertAndSend(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_REVIEW_CREATED, reviewed);
                template.convertAndSend(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_LOW_STOCK_ALERT, stock);
            }
            org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(15)).untilAsserted(() -> {
                assertThat(count("admin_notifications")).isEqualTo(5);
                assertThat(count("admin_notification_recipients")).isEqualTo(10);
                assertThat(broker.getQueueInfo(RabbitMQConfig.ADMIN_NOTIFICATION_QUEUE).getMessageCount()).isZero();
            });
            // A malformed event is retried three times then routed to the DLQ, not discarded or requeued forever.
            var props = new MessageProperties(); props.setContentType("application/json");
            template.send(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_REVIEW_CREATED, new Message("{}".getBytes(java.nio.charset.StandardCharsets.UTF_8), props));
            org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(20)).untilAsserted(() ->
                    assertThat(broker.getQueueInfo(RabbitMQConfig.DEAD_LETTER_QUEUE).getMessageCount()).isEqualTo(1));
            assertThat(count("admin_notifications")).isEqualTo(5);
        } finally { listener.stop(); connection.destroy(); }
    }
}
