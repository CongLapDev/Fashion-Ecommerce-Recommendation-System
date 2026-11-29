package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import static com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

/** Real HTTP/SSE + Flyway/PostgreSQL + Redis; only the model/external messaging are mocked. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({TestMessagingConfig.class, ChatV3AcceptanceIntegrationTest.RealRedis.class, LegacyHttpConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatV3AcceptanceIntegrationTest {
    @org.springframework.boot.test.context.TestConfiguration
    static class RealRedis {
        @Bean @Primary StringRedisTemplate acceptanceRedis(RedisConnectionFactory connection) {
            return new StringRedisTemplate(connection);
        }
    }
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    @Container static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    @DynamicPropertySource static void services(DynamicPropertyRegistry properties) {
        // PER_CLASS needs Spring injection before @BeforeAll; start before resolving mapped ports.
        POSTGRES.start();
        REDIS.start();
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        properties.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("spring.flyway.enabled", () -> "true");
        properties.add("spring.data.redis.host", REDIS::getHost);
        properties.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        properties.add("spring.data.redis.password", () -> "");
        properties.add("app.chat.api-key", () -> "");
    }
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired StringRedisTemplate redis;
    @MockitoBean LegacyChatModel model;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Map<String, UUID> products = new LinkedHashMap<>();
    private final Map<String, UUID> categories = new HashMap<>();
    private final UUID brand = UUID.randomUUID();
    private UUID session, secret;

    @BeforeAll void fixture() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success=true", Integer.class)).isGreaterThan(10);
        category("nam", "Nam", null); category("nu", "Nữ", null);
        category("ao-so-mi-nam", "Áo sơ mi nam", "nam"); category("ao-thun-nam", "Áo thun nam", "nam");
        category("ao-thun-nu", "Áo thun nữ", "nu"); category("chan-vay-nu", "Chân váy nữ", "nu");
        category("dam-nu", "Đầm nữ", "nu"); category("quan-nu", "Quần nữ", "nu");
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,'HCL Acceptance','hcl-v3-acceptance')", brand);
        product("male-shirt", "Áo sơ mi nam công sở", "ao-so-mi-nam", "MALE", null, null, 250000);
        product("male-tee", "Áo thun nam lịch sự", "ao-thun-nam", "MALE", "Office", null, 260000);
        product("female-tee", "Áo thun nữ thanh lịch", "ao-thun-nu", "FEMALE", null, "Cotton", 240000);
        product("unisex-tee", "Áo thun unisex công sở", "ao-thun-nam", "UNISEX", null, null, 280000);
        product("female-expensive", "Áo thun nữ công sở cao cấp", "ao-thun-nu", "FEMALE", null, null, 800000);
        product("female-soldout", "Áo thun nữ công sở hết hàng", "ao-thun-nu", "FEMALE", null, null, 200000);
        jdbc.update("UPDATE inventory SET quantity=0 WHERE variant_id IN (SELECT id FROM product_variants WHERE product_id=?)", products.get("female-soldout"));
        product("female-skirt", "Chân váy nữ công sở", "chan-vay-nu", "FEMALE", null, null, 300000);
        product("female-dress", "Đầm nữ đi làm", "dam-nu", "FEMALE", "Casual", null, 320000);
        product("female-pants", "Quần nữ công sở", "quan-nu", "FEMALE", null, null, 310000);
        product("tank", "Áo ba lỗ nam", "ao-thun-nam", "MALE", "Sport", null, 100000);
        UUID tag = UUID.randomUUID();
        jdbc.update("INSERT INTO tags(id,name,slug) VALUES (?,'Công sở','v3-cong-so')", tag);
        jdbc.update("INSERT INTO product_tags(product_id,tag_id) VALUES (?,?)", products.get("female-tee"), tag);
    }
    @BeforeEach void conversation() {
        session = UUID.randomUUID(); secret = UUID.randomUUID();
        // Container-local IP counter only; tests must not share the production rate window.
        var rates = redis.keys("chat:rate:*");
        if (rates != null && !rates.isEmpty()) redis.delete(rates);
        doAnswer(invocation -> defaultStep(invocation.getArgument(0))).when(model).next(any());
    }

    @Test void genderClarificationAllSearchesBothRealCategoryBranchesAndPersistsOnlySemanticNeed() throws Exception {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(Criteria.empty(), TurnIntent.NEW_SEARCH, BodyProfile.empty(), "áo"));
        Result question = send("Tôi muốn tìm áo đi làm", null);
        assertThat(question.products()).isEmpty();
        assertThat(question.outcome()).isEqualTo(Outcome.NEED_CLARIFICATION);
        assertThat(question.suggestedActions()).extracting(Action::label).containsExactly("Nam", "Nữ", "Tất cả");
        Result answer = send("Tất cả", "GENDER_ALL");
        assertThat(answer.products()).extracting(Variant::gender).contains(Gender.MALE, Gender.FEMALE, Gender.UNISEX);
        Session saved = saved();
        assertThat(saved.userNeed().gender()).isEqualTo(Audience.ALL);
        assertThat(saved.userNeed().productType()).isEqualTo("áo");
        assertThat(saved.criteria().categorySlugs()).isEmpty();
        assertThat(saved.criteria().styles()).isEmpty();
    }

    @Test void femaleRefinementRecomputesSearchInsteadOfKeepingMaleCategoryGuess() throws Exception {
        Criteria guessedMale = criteria(Gender.MALE, null, List.of("ao-so-mi-nam"));
        when(model.plan(any(), eq("Tìm áo nam đi làm"), any())).thenReturn(plan(guessedMale, TurnIntent.NEW_SEARCH, BodyProfile.empty(), "áo"));
        send("Tìm áo nam đi làm", null);
        when(model.plan(any(), eq("có đồ nữ đi làm không?"), any())).thenReturn(plan(criteria(Gender.FEMALE, null, List.of()), TurnIntent.REFINE, BodyProfile.empty(), null));
        Result female = send("có đồ nữ đi làm không?", null);
        assertThat(female.products()).isNotEmpty().allSatisfy(v -> assertThat(v.gender()).isIn(Gender.FEMALE, Gender.UNISEX));
        assertThat(female.products()).extracting(Variant::gender).contains(Gender.FEMALE);
        assertThat(female.products()).extracting(Variant::categorySlug)
                .anyMatch(slug -> List.of("ao-thun-nu", "chan-vay-nu", "dam-nu", "quan-nu").contains(slug));
        assertThat(saved().userNeed().gender()).isEqualTo(Audience.FEMALE);
        assertThat(saved().criteria().categorySlugs()).isEmpty();
    }

    @Test void narrowSearchBroadensWithinTheSameGenderAndVariantBudget() throws Exception {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(criteria(Gender.FEMALE, new BigDecimal("350000"), List.of()), TurnIntent.NEW_SEARCH, BodyProfile.empty(), "áo"));
        doAnswer(invocation -> {
            Consultation context = invocation.getArgument(0);
            assertThat(context.userNeed().gender()).isEqualTo(Audience.FEMALE);
            assertThat(context.userNeed().maxPrice()).isEqualByComparingTo("349999.99");
            if (context.toolResults().isEmpty()) return search(new SearchPlan(List.of("ao-so-mi-nam"), List.of(), null));
            return defaultStep(context);
        }).when(model).next(any());
        Result answer = send("Tìm áo nữ đi làm dưới 350 nghìn", null);
        assertThat(answer.products()).extracting(Variant::productId).contains(products.get("female-tee")).doesNotContain(products.get("female-expensive"));
        assertThat(answer.products()).allSatisfy(v -> { assertThat(v.price()).isLessThanOrEqualTo(new BigDecimal("350000")); assertThat(v.gender()).isIn(Gender.FEMALE, Gender.UNISEX); });
        verify(model, atLeast(3)).next(any());
    }

    @Test void moreExcludesAlreadyShownProductsAndOnlyReportsExhaustionAfterBroadSearch() throws Exception {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(criteria(Gender.FEMALE, new BigDecimal("350000"), List.of()), TurnIntent.NEW_SEARCH, BodyProfile.empty(), "áo"));
        Result first = send("Tìm áo nữ đi làm dưới 350 nghìn", null);
        assertThat(first.products()).isNotEmpty();
        Set<UUID> shown = new HashSet<>(first.products().stream().map(Variant::productId).toList());
        Result more = send("Xem thêm mẫu khác", "EXPAND_MORE");
        assertThat(more.products()).noneMatch(v -> shown.contains(v.productId()));
        assertThat(more.products()).isEmpty();
        assertThat(more.outcome()).isEqualTo(Outcome.EXHAUSTED);
        assertThat(more.reply()).containsIgnoringCase("chưa còn mẫu khác");
        assertThat(saved().userNeed().maxPrice()).isEqualByComparingTo("349999.99");
        assertThat(saved().userNeed().excludedProductIds()).containsAll(shown);
    }

    @Test void bodyMeasurementsPersistButCannotChooseSizeOrClaimFit() throws Exception {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(criteria(Gender.MALE, new BigDecimal("350000"), List.of()), TurnIntent.NEW_SEARCH, new BodyProfile(175.0, 70.0), "áo"));
        Result answer = send("Tìm áo nam đi làm, tôi cao 1m75, 70kg", null);
        assertThat(answer.products()).isNotEmpty().allSatisfy(v -> { assertThat(v.size()).isNull(); assertThat(v.availableSizes()).containsExactly("M", "L", "XL"); });
        assertThat(answer.reply()).doesNotContain("cân nặng", "bảng số đo", "size vừa người");
        assertThat(saved().userNeed().bodyProfile()).isEqualTo(new BodyProfile(175.0, 70.0));
        assertThat(saved().userNeed().size()).isNull();
    }

    @Test void falseSpecificMaterialFactCannotReachTheReply() throws Exception {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(criteria(Gender.MALE, null, List.of()), TurnIntent.NEW_SEARCH, BodyProfile.empty(), "áo"));
        doAnswer(invocation -> {
            Consultation context = invocation.getArgument(0);
            if (context.candidates().isEmpty() || context.mustBroaden()) return search(SearchPlan.broad());
            var choice = new Choice(context.candidates().getFirst().variantId(), List.of(), List.of(new MatchedFact(FactField.MATERIAL, "chống nhăn và co giãn")));
            return finish(List.of(choice), Outcome.FOUND);
        }).when(model).next(any());
        String body = exchange("Tìm áo nam đi làm", null);
        assertThat(body).doesNotContain("event:error", "chống nhăn", "co giãn").contains("event:result", "event:done");
    }

    @Test void rejectingAllCandidatesProducesNoExactMatchRatherThanInventedProducts() throws Exception {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(criteria(Gender.MALE, null, List.of()), TurnIntent.NEW_SEARCH, BodyProfile.empty(), "áo"));
        doAnswer(invocation -> {
            Consultation context = invocation.getArgument(0);
            return context.toolResults().isEmpty() || context.mustBroaden() ? search(SearchPlan.broad()) : finish(List.of(), Outcome.NO_EXACT_MATCH);
        }).when(model).next(any());
        Result answer = send("Tìm áo nam đi làm", null);
        assertThat(answer.products()).isEmpty();
        assertThat(answer.outcome()).isEqualTo(Outcome.NO_EXACT_MATCH);
        assertThat(answer.reply()).contains("chưa tìm thấy").doesNotContain("không còn mẫu khác");
    }

    @Test void repeatedToolCallsCannotExceedThreeDatabaseToolSteps() throws Exception {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(criteria(Gender.MALE, null, List.of()), TurnIntent.NEW_SEARCH, BodyProfile.empty(), "áo"));
        doReturn(new ToolStep(ToolName.inspect_catalog_facets, null, List.of(), null)).when(model).next(any());
        String body = exchange("Tìm áo nam đi làm", null);
        assertThat(body).doesNotContain("event:result").contains("event:error");
        verify(model, atLeast(3)).next(any());
        verify(model, atMost(4)).next(any());
    }

    @Test void providerTimeoutFailsClosedWithoutAutomaticModelRetry() throws Exception {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(criteria(Gender.MALE, null, List.of()), TurnIntent.NEW_SEARCH, BodyProfile.empty(), "áo"));
        doThrow(new IllegalStateException("provider request timed out")).when(model).next(any());
        String body = exchange("Tìm áo nam đi làm", null);
        assertThat(body).contains("event:error").doesNotContain("event:result", "provider request timed out");
        verify(model, times(1)).next(any());
    }

    @Test void thirteenthRequestIsRejectedBeforeCallingTheModel() throws Exception {
        when(model.plan(any(), anyString(), any())).thenReturn(new Plan(ResponseType.UNSUPPORTED, Criteria.empty(), List.of(), QuestionCode.NONE));
        for (int i = 0; i < 12; i++) send("Bán laptop Dell", null);
        var rejected = response("Bán laptop Dell", null);
        assertThat(rejected.statusCode()).isEqualTo(429);
        assertThat(rejected.body()).contains("CHAT_RATE_LIMIT").doesNotContain("event:result");
        verify(model, never()).plan(any(), anyString(), any());
        verify(model, never()).next(any());
    }

    private ToolStep defaultStep(Consultation context) {
        if (context.toolResults().stream().noneMatch(t -> t.name() == ToolName.search_shop_variants) || context.mustBroaden()) return search(SearchPlan.broad());
        var choices = context.candidates().stream().filter(v -> !v.productId().equals(products.get("tank"))).limit(5)
                .map(v -> new Choice(v.variantId(), List.of(ReasonCode.MATCHES_REQUEST),
                        List.of(new MatchedFact(FactField.PRICE, v.price().toPlainString())))).toList();
        return finish(choices, choices.isEmpty() ? Outcome.EXHAUSTED : Outcome.FOUND);
    }
    private ToolStep search(SearchPlan plan) { return new ToolStep(ToolName.search_shop_variants, plan, List.of(), null); }
    private ToolStep finish(List<Choice> choices, Outcome outcome) {
        return new ToolStep(ToolName.finish_consultation, null, List.of(), new ResponsePlan(choices, List.of(Unknown.SIZE_CHART_MISSING), outcome, QuestionCode.NONE, List.of("EXPAND_MORE")));
    }
    private Criteria criteria(Gender gender, BigDecimal max, List<String> categories) {
        return new Criteria(null, null, null, null, null, max, gender, categories, List.of(), List.of(), Purpose.WORK);
    }
    private Plan plan(Criteria criteria, TurnIntent intent, BodyProfile body, String productType) {
        return new Plan(ResponseType.SEARCH, criteria, List.of(), QuestionCode.NONE, intent, List.of(), body, productType);
    }
    private Session saved() throws Exception {
        String key = "chat:session:guest:" + RedisChatSessionStore.fingerprint(secret.toString()) + ":" + session;
        return json.readValue(Objects.requireNonNull(redis.opsForValue().get(key)), Session.class);
    }
    private Result send(String message, String action) throws Exception {
        String body = exchange(message, action);
        assertThat(body).contains("event:result", "event:done").doesNotContain("event:error");
        return json.readValue(body.split("event:result\\Rdata:", 2)[1].split("\\R\\R", 2)[0], Result.class);
    }
    private String exchange(String message, String action) throws Exception {
        var response = response(message, action);
        assertThat(response.statusCode()).isEqualTo(200);
        return response.body();
    }
    private HttpResponse<String> response(String message, String action) throws Exception {
        Map<String, Object> payload = new HashMap<>(Map.of("sessionId", session, "turnId", UUID.randomUUID(), "message", message));
        if (action != null) payload.put("actionId", action);
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/chat/stream"))
                .header("X-Chat-Token", secret.toString()).header("Content-Type", "application/json").header("Accept", "text/event-stream")
                .timeout(Duration.ofSeconds(55)).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
    private void category(String slug, String name, String parent) {
        UUID id = UUID.randomUUID(); categories.put(slug, id);
        jdbc.update("INSERT INTO categories(id,name,slug,parent_id) VALUES (?,?,?,?)", id, name, slug, parent == null ? null : categories.get(parent));
    }
    private void product(String key, String name, String category, String gender, String style, String material, int price) {
        UUID id = UUID.randomUUID(); products.put(key, id);
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,status,base_price,gender,style,material) VALUES (?,?,?,?,?,'ACTIVE',?,?,?,?)",
                id, categories.get(category), brand, name, "v3-" + key, price, gender, style, material);
        for (String size : List.of("M", "L", "XL")) {
            UUID variant = UUID.randomUUID();
            jdbc.update("INSERT INTO product_variants(id,product_id,sku,size,color,price) VALUES (?,?,?,?,'Trắng',?)", variant, id, variant.toString(), size, price);
            jdbc.update("UPDATE inventory SET quantity=3 WHERE variant_id=?", variant);
        }
    }
}
