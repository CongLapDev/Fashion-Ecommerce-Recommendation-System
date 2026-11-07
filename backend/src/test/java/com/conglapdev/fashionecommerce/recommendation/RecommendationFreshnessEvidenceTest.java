package com.conglapdev.fashionecommerce.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.recommendation.service.CandidateCache;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Explicit opt-in: existing local data, real HTTP/scoring/PG/Redis; no migrations or seed. */
@EnabledIfSystemProperty(named = "freshness.evidence", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:fashion_ecommerce_db}",
        "spring.datasource.username=${DB_USERNAME:fashion_user}", "spring.datasource.password=${DB_PASSWORD:changeme}",
        "spring.datasource.driver-class-name=org.postgresql.Driver", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.jpa.show-sql=false", "spring.flyway.enabled=false", "spring.data.redis.database=14",
        "spring.data.redis.password=${REDIS_PASSWORD:}", "app.recommendation.scheduler.enabled=false",
        "app.recommendation.freshness.enabled=true", "app.recommendation.freshness.cooldown-seconds=60",
        "app.recommendation.freshness.new-user-cooldown-seconds=10", "app.recommendation.freshness.view-threshold=3",
        "app.recommendation.purchase-backfill-enabled=false", "app.order.expiration-enabled=false",
        "app.zalopay.enabled=false", "app.zalopay.reconciliation-enabled=false", "debug=false",
        "logging.level.root=WARN", "logging.level.com.conglapdev.fashionecommerce=WARN",
        "logging.level.org.springframework.security=WARN"})
@ActiveProfiles("test")
@Import({TestMessagingConfig.class, RecommendationFreshnessEvidenceTest.RealRedis.class})
class RecommendationFreshnessEvidenceTest {
    @TestConfiguration static class RealRedis {
        @Bean @Primary StringRedisTemplate evidenceRedis(RedisConnectionFactory connection) {
            return new StringRedisTemplate(connection);
        }
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired CandidateCache cache;
    @Autowired MeterRegistry metrics;
    @LocalServerPort int port;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String session = UUID.randomUUID().toString();
    private String token;
    private final Path output = Path.of("..", "docs", "progress", "evidence", "recommendation-freshness");

    private record Reply(int status, JsonNode data, double millis) {}
    private Reply http(String method, String path, Object body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/" + path))
                .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json").header("X-Session-Id", session);
        if (token != null) request.header("Authorization", "Bearer " + token);
        request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        long start = System.nanoTime();
        var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        double millis = (System.nanoTime() - start) / 1_000_000.0;
        // Never include request/response payloads in assertion messages (login contains secrets).
        assertThat(response.statusCode()).as("HTTP status for %s %s", method, path).isBetween(200, 299);
        return new Reply(response.statusCode(), response.body().isBlank() ? json.nullNode()
                : json.readTree(response.body()).path("data"), millis);
    }
    private JsonNode recommend() throws Exception { return http("GET", "recommendations?k=12", null).data(); }
    private List<String> ids(JsonNode response) {
        List<String> result = new ArrayList<>();
        response.path("recommendations").forEach(item -> result.add(item.path("productId").asText()));
        return result;
    }
    private Instant published(UUID user) {
        return cache.readUser(user).stream().map(c -> c.computedAt()).max(Instant::compareTo).orElse(Instant.EPOCH);
    }
    private Reply event(String type, String product) throws Exception {
        return http("POST", "events", Map.of("eventType", type, "productId", product,
                "metadata", Map.of("source", "product-detail")));
    }
    private void report(String name, Object value) throws Exception {
        Files.createDirectories(output);
        json.writerWithDefaultPrettyPrinter().writeValue(output.resolve(name).toFile(), value);
    }

    @Test void measurePublicationCartLatencyAndQuantityOnlyObservation() throws Exception {
        String email = System.getenv("DEMO_ACCOUNT_EMAIL"), password = System.getenv("DEMO_ACCOUNT_PASSWORD");
        assumeTrue(email != null && password != null, "Demo credentials absent from process environment");
        var matches = jdbc.queryForList("select id from users where lower(email)=lower(?)", UUID.class, email);
        assumeTrue(matches.size() == 1, "Existing local demo account required");
        UUID user = matches.getFirst();
        assumeTrue(jdbc.queryForObject("select count(*) from user_events where user_id=?", Integer.class, user) > 0,
                "Existing behavior required; no personas are generated");
        var login = http("POST", "auth/login", Map.of("email", email, "password", password)).data();
        token = login.path("accessToken").asText();
        String refresh = login.path("refreshToken").asText();
        String addedItem = null;
        JsonNode originalCart = http("GET", "cart", null).data();
        try {
            recommend(); // Cold cache may enqueue the initial personalized projection.
            long deadline = System.nanoTime() + Duration.ofSeconds(90).toNanos();
            while (published(user).equals(Instant.EPOCH) && System.nanoTime() < deadline) Thread.sleep(100);
            assertThat(published(user)).as("Initial real personalized pool").isAfter(Instant.EPOCH);
            // Measure an eligible event; report this warm/cooldown precondition explicitly.
            while (Instant.now().isBefore(published(user).plusSeconds(61))) Thread.sleep(500);
            JsonNode before = recommend();
            Instant baselinePublication = published(user);
            List<String> beforeIds = ids(before);
            var products = jdbc.queryForList("select id from products where status='ACTIVE' order by id", UUID.class);
            String selected = products.stream().map(UUID::toString).filter(id -> !beforeIds.contains(id)).findFirst().orElseThrow();
            Instant eventAt = Instant.now();
            long start = System.nanoTime();
            var recorded = event("ADD_TO_CART", selected);
            assertThat(recorded.data().path("status").asText()).isEqualTo("RECORDED");
            Long publicationLatency = null, changedLatency = null;
            JsonNode after = before;
            int changedResponses = 0;
            Set<String> last = new HashSet<>(beforeIds);
            deadline = start + Duration.ofSeconds(120).toNanos();
            do {
                after = recommend();
                long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                if (published(user).isAfter(baselinePublication) && !published(user).isBefore(eventAt)) publicationLatency = elapsed;
                Set<String> current = new HashSet<>(ids(after));
                if (!current.equals(last)) { changedResponses++; last = current; }
                if (!current.equals(new HashSet<>(beforeIds)) && changedLatency == null) changedLatency = elapsed;
                if (publicationLatency != null) break;
                Thread.sleep(2000);
            } while (System.nanoTime() < deadline);
            Map<String, Object> latency = new LinkedHashMap<>();
            latency.put("measuredAt", Instant.now().toString());
            latency.put("cooldownSeconds", 60); latency.put("newUserCooldownSeconds", 10);
            latency.put("viewThreshold", 3); latency.put("contextTtlSeconds", 300);
            latency.put("precondition", "Existing account; warm personalized pool; previous compute cooldown elapsed; isolated Redis DB 14");
            latency.put("publicationLatencyMs", publicationLatency); latency.put("firstServedSetChangeMs", changedLatency);
            latency.put("publicationUnder90Seconds", publicationLatency != null && publicationLatency < 90000);
            latency.put("servedSetChanged", changedLatency != null); latency.put("servedSetChangeCount", changedResponses);
            latency.put("sourceBefore", before.path("source").asText()); latency.put("sourceAfter", after.path("source").asText());
            latency.put("beforeProductIds", beforeIds); latency.put("afterProductIds", ids(after));
            latency.put("publishedComputedAtBefore", baselinePublication.toString());
            latency.put("publishedComputedAtAfter", published(user).toString());
            report("freshness-latency-report.json", latency);
            assertThat(publicationLatency).as("Pool publication observed within 120s; >90s is reported as missed gate").isNotNull();

            // Wait until the view burst is eligible so it can overlap measured cart traffic.
            while (Instant.now().isBefore(published(user).plusSeconds(61))) Thread.sleep(500);
            var variants = jdbc.queryForList("""
                    select v.id from product_variants v join products p on p.id=v.product_id
                    join inventory i on i.variant_id=v.id where v.is_active and p.status='ACTIVE'
                    and i.quantity-i.reserved_quantity>=7 and not exists
                    (select 1 from cart_items ci join carts c on c.id=ci.cart_id where c.user_id=? and ci.variant_id=v.id)
                    order by v.id limit 1
                    """, UUID.class, user);
            assertThat(variants).as("An existing stocked variant outside the original cart").hasSize(1);
            String variant = variants.getFirst().toString();
            List<Double> times = new ArrayList<>();
            var added = http("POST", "cart/items", Map.of("variantId", variant, "quantity", 1));
            times.add(added.millis());
            for (var item : added.data().path("items")) if (item.path("variantId").asText().equals(variant)) addedItem = item.path("id").asText();
            assertThat(addedItem).isNotNull();
            List<String> views = jdbc.queryForList("""
                    select p.id from products p where p.status='ACTIVE' and not exists
                    (select 1 from user_events e where e.user_id=? and e.product_id=p.id
                    and e.event_type='VIEW_PRODUCT' and e.created_at>now()-interval '5 minutes') order by p.id limit 3
                    """, UUID.class, user).stream().map(UUID::toString).toList();
            assertThat(views).hasSize(3);
            Instant beforeBurst = published(user);
            try (var sender = Executors.newSingleThreadExecutor()) {
                var burst = sender.submit(() -> {
                    for (String product : views) {
                        try { assertThat(event("VIEW_PRODUCT", product).data().path("status").asText()).isEqualTo("RECORDED"); }
                        catch (Exception failure) { throw new IllegalStateException("View burst failed", failure); }
                    }
                });
                for (int i = 0; i < 5; i++) {
                    var cart = http("POST", "cart/items", Map.of("variantId", variant, "quantity", 1));
                    assertThat(cart.data().path("items").isArray()).isTrue();
                    times.add(cart.millis());
                }
                burst.get(20, TimeUnit.SECONDS);
            }
            List<Double> sorted = times.stream().sorted().toList();
            double median = (sorted.get(2) + sorted.get(3)) / 2;
            report("cart-timing-report.json", Map.of("responseTimesMs", times, "medianMs", median,
                    "maxMs", sorted.getLast(), "allSuccessful", true, "medianUnder500Ms", median < 500,
                    "allUnder2000Ms", sorted.getLast() < 2000, "poolPublishedDuringBurst", published(user).isAfter(beforeBurst),
                    "scope", "Local HTTP warm measurements, 6 cart adds and 3 concurrent distinct views; no checkout/payment/load test"));
            JsonNode quantityBefore = recommend();
            Instant quantityPublication = published(user);
            double computesBefore = metrics.counter("recommendation.precompute.success").count();
            http("PUT", "cart/items/" + addedItem, Map.of("quantity", 2));
            Thread.sleep(10000);
            JsonNode quantityAfter = recommend();
            Files.writeString(output.resolve("observation-notes.md"), "# Local freshness observations\n\n"
                    + "Quantity-only observation (10 seconds): served set changed = "
                    + !new HashSet<>(ids(quantityBefore)).equals(new HashSet<>(ids(quantityAfter)))
                    + "; pool publication changed = " + published(user).isAfter(quantityPublication)
                    + "; successful-compute delta = " + (metrics.counter("recommendation.precompute.success").count() - computesBefore)
                    + ". Pending work from the view burst can confound this observation.\n\n"
                    + "Real random-port HTTP, Spring, PostgreSQL and Redis DB 14. Rabbit/SMTP/Google are test doubles; coordinator and scorer are real. "
                    + "Existing local account; no seed/reset/migration. Test-added cart line is removed in finally; original cart is compared. "
                    + "Recorded behavior and preference snapshots remain in local DB. No credentials, tokens or account identifiers are written here.\n\n"
                    + "Freshness defaults: 3 views, cooldown 60s (new user 10s), pending sweep 60s. Shared global context TTL 300s. "
                    + "An eligible immediate event is measured after cooldown; this is not a guarantee of <90s for every event during cooldown. "
                    + "RAM dirty state/context disappear on restart. One account and six requests cannot predict Azure saturation or CTR. "
                    + "Top-N changes alone may be online reranking; Redis computedAt proves pool publication. Unchanged top-N can coexist with successful recompute.\n");
            assertThat(median).isLessThan(500);
            assertThat(sorted.getLast()).isLessThan(2000);
        } finally {
            if (addedItem != null) http("DELETE", "cart/items/" + addedItem, null);
            assertThat(http("GET", "cart", null).data()).as("Original cart restored").isEqualTo(originalCart);
            http("POST", "auth/logout", Map.of("refreshToken", refresh));
        }
    }
}
