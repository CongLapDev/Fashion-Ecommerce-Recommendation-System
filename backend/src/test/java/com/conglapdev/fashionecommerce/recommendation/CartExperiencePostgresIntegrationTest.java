package com.conglapdev.fashionecommerce.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.recommendation.service.CandidateCache;
import com.conglapdev.fashionecommerce.recommendation.service.TelemetryTokenService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "debug=false", "logging.level.root=WARN", "logging.level.org.springframework=WARN",
        "logging.level.com.conglapdev.fashionecommerce=WARN", "logging.level.org.hibernate.SQL=WARN" })
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestMessagingConfig.class, CartExperiencePostgresIntegrationTest.RealRedis.class})
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CartExperiencePostgresIntegrationTest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    @Container static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl); r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword); r.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        r.add("spring.jpa.hibernate.ddl-auto", () -> "validate"); r.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        r.add("spring.flyway.enabled", () -> "true"); r.add("spring.data.redis.host", REDIS::getHost);
        r.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379)); r.add("spring.data.redis.password", () -> "");
        r.add("app.recommendation.scheduler.enabled", () -> "false"); r.add("app.recommendation.purchase-backfill-enabled", () -> "false");
        r.add("server.port", () -> "0");
        r.add("app.security.allowed-origins", () -> "http://localhost:45239");
    }
    @TestConfiguration static class RealRedis {
        @Bean @Primary StringRedisTemplate actualRedis(RedisConnectionFactory connection) { return new StringRedisTemplate(connection); }
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired CandidateCache cache;
    @Autowired TelemetryTokenService tokens;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwords;
    @org.springframework.boot.test.web.server.LocalServerPort int port;
    private UUID category, brand;
    private List<UUID> products, variants;

    @BeforeEach void fixture() {
        // This class owns its PostgreSQL Testcontainer; no application/dev datasource is used.
        for (String table : List.of("recommendation_telemetry", "user_events", "cart_items", "carts", "product_images", "inventory", "product_variants", "products", "brands", "categories", "user_roles", "users")) jdbc.update("DELETE FROM " + table);
        category = UUID.randomUUID(); brand = UUID.randomUUID(); products = new ArrayList<>(); variants = new ArrayList<>();
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,'Cart category',?)", category, category.toString());
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,?,?)", brand, brand.toString(), brand.toString());
        for (int i = 0; i < 24; i++) {
            UUID product = UUID.randomUUID(), variant = UUID.randomUUID(); products.add(product); variants.add(variant);
            jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,total_sold) VALUES (?,?,?,'Cart product',?,100000,?)", product, category, brand, product.toString(), 240 - i * 10);
            jdbc.update("INSERT INTO product_variants(id,product_id,sku,size,color,price) VALUES (?,?,?,'M','White',100000)", variant, product, variant.toString());
            jdbc.update("UPDATE inventory SET quantity=? WHERE variant_id=?", i == 5 ? 0 : 10, variant);
        }
        cache.replaceTrending(products.stream().map(product -> new CandidateRecord(product, BigDecimal.ONE, category, brand, BigDecimal.valueOf(100000), Instant.now(), 2, BigDecimal.ZERO).withPoolOrigin("TRENDING")).toList());
    }

    @Test void guestReceivesTrendingContextAndBatchCardsWithoutAnyCartProductOrUnavailableItem() throws Exception {
        String response = mvc.perform(post("/v1/recommendations/cart").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("placement", "ADD_TO_CART", "anchorVariantId", variants.getFirst(),
                        "guestVariantIds", List.of(variants.getFirst()), "guestExclusionVariantIds", List.of(variants.getFirst()), "limit", 4))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.presentation.source").value("trending"))
                .andExpect(jsonPath("$.data.products.length()").value(4)).andReturn().getResponse().getContentAsString();
        var data = json.readTree(response).path("data");
        assertThat(data.path("products").findValuesAsText("id")).doesNotContain(products.getFirst().toString(), products.get(5).toString());
        for (var item : data.path("presentation").path("recommendations")) assertThat(item.path("telemetryToken").isNull()).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_events", Integer.class)).isZero();
    }

    @Test void batchCardsSkipInactiveAndMissingProductsAndPreserveRequestedOrder() throws Exception {
        jdbc.update("UPDATE products SET status='INACTIVE' WHERE id=?", products.get(1));
        String response = mvc.perform(post("/v1/products/cards").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("productIds", List.of(products.get(2), products.get(1), UUID.randomUUID(), products.getFirst())))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.products.length()").value(2)).andReturn().getResponse().getContentAsString();
        var cards = json.readTree(response).path("data").path("products");
        assertThat(cards.get(0).path("id").asText()).isEqualTo(products.get(2).toString());
        assertThat(cards.get(1).path("id").asText()).isEqualTo(products.getFirst().toString());
        assertThat(cards.get(0).path("variants").size()).isZero();
    }

    @Test void validatesPlacementLimitUuidContextAndPayloadBoundsWithoutChangingLegacyK() throws Exception {
        for (String body : List.of("{\"placement\":\"HOME\"}", "{\"placement\":\"CART\",\"limit\":0}",
                "{\"placement\":\"CART\",\"limit\":21}", "{\"placement\":\"CART\",\"guestVariantIds\":[\"not-a-uuid\"]}")) {
            mvc.perform(post("/v1/recommendations/cart").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/v1/recommendations/cart").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("placement", "CART", "guestVariantIds", Collections.nCopies(101, variants.getFirst()))))).andExpect(status().isBadRequest());
        mvc.perform(post("/v1/recommendations/cart").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("placement", "CART", "guestExclusionVariantIds", Collections.nCopies(1001, variants.getFirst()))))).andExpect(status().isBadRequest());
        mvc.perform(get("/v1/recommendations").param("k", "4")).andExpect(status().isBadRequest());
        mvc.perform(get("/v1/recommendations").param("k", "12")).andExpect(status().isOk());
    }

    @Test void accountAnchorMustBelongToJwtCartAndGuestCannotReadAccountHistory() throws Exception {
        UUID user = user();
        mvc.perform(post("/v1/recommendations/cart").with(jwt().jwt(token -> token.subject(user.toString())).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("placement", "ADD_TO_CART", "anchorVariantId", variants.getFirst(), "guestVariantIds", List.of(variants.getFirst())))))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/v1/users/me/recently-viewed")).andExpect(status().isUnauthorized());
    }

    @Test void bestsellersApplyFullCartAndRecommendationExclusionsBeforeLimitAndUseActualSalesOrder() throws Exception {
        String response = mvc.perform(post("/v1/recommendations/cart/bestsellers").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("guestVariantIds", List.of(variants.getFirst()), "excludeProductIds", List.of(products.get(1)), "limit", 3))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("Sản phẩm bán chạy"))
                .andExpect(jsonPath("$.data.presentation.poolSource").value("BESTSELLER"))
                .andReturn().getResponse().getContentAsString();
        var cards = json.readTree(response).path("data").path("products");
        assertThat(cards.size()).isEqualTo(3);
        for (int i=0;i<3;i++) assertThat(cards.get(i).path("id").asText()).isEqualTo(products.get(i+2).toString());
        for (var item : json.readTree(response).path("data").path("presentation").path("recommendations")) {
            assertThat(item.path("poolSource").asText()).isEqualTo("BESTSELLER");
            assertThat(item.path("itemOrigin").asText()).isEqualTo("SALES_RANKING");
        }
    }

    @Test void zeroSalesUseDiscoveryTitleAndNeverPretendToBeBestsellers() throws Exception {
        jdbc.update("UPDATE products SET total_sold=0");
        mvc.perform(post("/v1/recommendations/cart/bestsellers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("Khám phá sản phẩm"))
                .andExpect(jsonPath("$.data.presentation.poolSource").value("CATALOG_FALLBACK"))
                .andExpect(jsonPath("$.data.presentation.source").value("discovery"));
    }

    @Test void newSignedPlacementsIngestWithMetricsFiltersAndLegacyRowsStillReadable() throws Exception {
        UUID user = user();
        for (String placement : List.of("HOME", "PDP", "ADD_TO_CART", "CART", "CART_BESTSELLER")) {
            UUID render = UUID.randomUUID(), response = UUID.randomUUID(), product = products.getFirst();
            String pool = placement.equals("CART_BESTSELLER") ? "BESTSELLER" : "TRENDING";
            String origin = pool.equals("BESTSELLER") ? "SALES_RANKING" : "POOL";
            String token = tokens.issue(user, response, render, product, pool, null, placement, 1, origin);
            String body = json.writeValueAsString(Map.of("events", List.of(Map.of("renderId", render, "productId", product,
                    "token", token, "eventType", "IMPRESSION", "implicit", false))));
            mvc.perform(post("/v1/recommendations/telemetry").with(jwt().jwt(jwt -> jwt.subject(user.toString()).claim("roles", List.of("ROLE_CUSTOMER"))).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_telemetry", Integer.class)).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT character_maximum_length FROM information_schema.columns WHERE table_name='recommendation_telemetry' AND column_name='placement'", Integer.class)).isEqualTo(32);
        mvc.perform(get("/v1/admin/recommendation-metrics/overview").param("placement", "CART_BESTSELLER").param("poolSource", "BESTSELLER")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.counts.impressions").value(1));
    }

    @Test void historyFiltersViewsBeforeGroupingAndLimitAndDoesNotExposeInactiveOrOtherAccounts() throws Exception {
        UUID user = user(), other = user();
        Instant at = Instant.now().minusSeconds(60);
        event(user, products.getFirst(), "VIEW_PRODUCT", at.minusSeconds(60L * 86400));
        event(user, products.get(1), "VIEW_PRODUCT", at.minusSeconds(30));
        event(user, products.get(2), "VIEW_PRODUCT", at.minusSeconds(20));
        event(user, products.get(1), "VIEW_PRODUCT", at.minusSeconds(10));
        event(user, products.get(3), "VIEW_PRODUCT", at);
        jdbc.update("UPDATE products SET status='INACTIVE' WHERE id=?", products.get(3));
        for (int i=0;i<250;i++) event(user, products.get(4), i % 2 == 0 ? "ADD_TO_CART" : "ADD_TO_WISHLIST", at.plusSeconds(1));
        event(other, products.get(4), "VIEW_PRODUCT", at.plusSeconds(2));
        int before = jdbc.queryForObject("SELECT count(*) FROM user_events", Integer.class);
        String response = mvc.perform(get("/v1/users/me/recently-viewed").param("limit", "20").param("userId", other.toString())
                .with(jwt().jwt(token -> token.subject(user.toString())).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var rows = json.readTree(response).path("data");
        assertThat(rows.size()).isEqualTo(3);
        assertThat(rows.get(0).path("productId").asText()).isEqualTo(products.get(1).toString());
        assertThat(rows.get(1).path("productId").asText()).isEqualTo(products.get(2).toString());
        assertThat(rows.get(2).path("productId").asText()).isEqualTo(products.getFirst().toString());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_events", Integer.class)).isEqualTo(before);
        mvc.perform(get("/v1/users/me/recently-viewed").param("limit", "21")
                .with(jwt().jwt(token -> token.subject(user.toString())))).andExpect(status().isBadRequest());
    }

    private void event(UUID user, UUID product, String type, Instant at) {
        jdbc.update("INSERT INTO user_events(user_id,event_type,product_id,category_id,metadata,created_at) VALUES (?,?,?,?,CAST('{}' AS jsonb),?)", user, type, product, category, java.sql.Timestamp.from(at));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="cart.browserSmoke", matches="true")
    void storefrontCartWorkflowInChromeWithRealPostgresRedisAndHttp() throws Exception {
        UUID userA=user(), userB=user(), whiteL=UUID.randomUUID(), blackS=UUID.randomUUID(), secondSize=UUID.randomUUID();
        String passwordA=UUID.randomUUID().toString(), passwordB=UUID.randomUUID().toString();
        jdbc.update("UPDATE users SET password_hash=? WHERE id=?", passwords.encode(passwordA),userA);
        jdbc.update("UPDATE users SET password_hash=? WHERE id=?", passwords.encode(passwordB),userB);
        jdbc.update("UPDATE categories SET name='Áo kiểm thử' WHERE id=?",category);
        jdbc.update("UPDATE brands SET name='HCL kiểm thử' WHERE id=?",brand);
        String api="http://localhost:"+port+"/api";
        var manifest=new ArrayList<Map<String,Object>>();
        for(int i=0;i<products.size();i++) {
            String name=String.format("Áo kiểm thử %02d",i+1);
            jdbc.update("UPDATE products SET name=? WHERE id=?",name,products.get(i));
            jdbc.update("INSERT INTO product_images(product_id,image_url,is_primary,sort_order) VALUES (?,?,true,0)",products.get(i),api+"/smoke-assets/white.svg");
            jdbc.update("UPDATE product_variants SET image_url=?,color='Trắng' WHERE id=?",api+"/smoke-assets/white.svg",variants.get(i));
            manifest.add(Map.of("id",products.get(i),"slug",products.get(i).toString(),"name",name,"variantId",variants.get(i)));
        }
        jdbc.update("UPDATE product_variants SET price=120000 WHERE id=?",variants.getFirst());
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,size,color,price,image_url) VALUES (?,?,?,'L','Trắng',120000,?)",whiteL,products.getFirst(),whiteL.toString(),api+"/smoke-assets/white.svg");
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,size,color,price,image_url) VALUES (?,?,?,'S','Đen',100000,?)",blackS,products.getFirst(),blackS.toString(),api+"/smoke-assets/black.svg");
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,size,color,price,image_url) VALUES (?,?,?,'L','Trắng',100000,?)",secondSize,products.get(1),secondSize.toString(),api+"/smoke-assets/white.svg");
        jdbc.update("UPDATE inventory SET quantity=20 WHERE variant_id IN (?,?,?)",whiteL,blackS,secondSize);
        UUID cartA=UUID.randomUUID(),cartB=UUID.randomUUID();
        jdbc.update("INSERT INTO carts(id,user_id) VALUES (?,?)",cartA,userA);
        jdbc.update("INSERT INTO cart_items(cart_id,variant_id,quantity) VALUES (?,?,3)",cartA,variants.getFirst());
        jdbc.update("INSERT INTO carts(id,user_id) VALUES (?,?)",cartB,userB);
        jdbc.update("INSERT INTO cart_items(cart_id,variant_id,quantity) VALUES (?,?,1)",cartB,variants.get(7));
        event(userB,products.get(7),"VIEW_PRODUCT",Instant.now().minusSeconds(60));
        var root=java.nio.file.Path.of("..").toAbsolutePath().normalize();
        var output=root.resolve("backups/cart-recommendation-upgrade/live"); java.nio.file.Files.createDirectories(output);
        var builder=new ProcessBuilder("node",root.resolve("scripts/cart-upgrade-browser-smoke.cjs").toString());
        builder.directory(root.toFile()); builder.redirectErrorStream(true); builder.redirectOutput(output.resolve("browser.log").toFile());
        builder.environment().put("CART_SMOKE_API",api);
        builder.environment().put("CART_SMOKE_DATA",json.writeValueAsString(Map.of("products",manifest,"whiteM",variants.getFirst(),"whiteL",whiteL,"blackS",blackS)));
        builder.environment().put("CART_SMOKE_EMAIL_A",userA+"@example.com"); builder.environment().put("CART_SMOKE_PASSWORD_A",passwordA);
        builder.environment().put("CART_SMOKE_EMAIL_B",userB+"@example.com"); builder.environment().put("CART_SMOKE_PASSWORD_B",passwordB);
        var process=builder.start();
        try {
            assertThat(process.waitFor(6,java.util.concurrent.TimeUnit.MINUTES)).as("Chrome smoke completed; inspect backups/cart-recommendation-upgrade/live/browser.log").isTrue();
            assertThat(process.exitValue()).as("Chrome workflow; inspect report.json").isZero();
        } finally { if(process.isAlive())process.destroyForcibly(); }
        assertThat(jdbc.queryForObject("SELECT COALESCE(sum(reserved_quantity),0) FROM inventory",Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_events WHERE metadata->>'source' IN ('cart-recommendation','cart-bestseller')",Integer.class)).isPositive();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_telemetry WHERE event_type='CLICK' AND placement='CART_BESTSELLER' AND pool_source='BESTSELLER'",Integer.class)).isPositive();
    }

    private UUID user() {
        UUID user = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name,status,email_verified_at) VALUES (?,?,?,'hash','Cart User','ACTIVE',now())", user, user + "@example.com", user.toString());
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE name='ROLE_CUSTOMER'", user);
        return user;
    }
}
