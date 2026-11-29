package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@EnabledIfEnvironmentVariable(named = "CHAT_LIVE_TESTS", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({TestMessagingConfig.class, ChatLiveHttpIntegrationTest.LiveRedis.class, LegacyHttpConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class ChatLiveHttpIntegrationTest {
    @org.springframework.boot.test.context.TestConfiguration
    static class LiveRedis {
        @org.springframework.context.annotation.Bean
        @org.springframework.context.annotation.Primary
        org.springframework.data.redis.core.StringRedisTemplate liveChatRedis(
                org.springframework.data.redis.connection.RedisConnectionFactory connection) {
            return new org.springframework.data.redis.core.StringRedisTemplate(connection);
        }
    }
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    @Container static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    @DynamicPropertySource static void services(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> "");
        registry.add("app.chat.api-key", () -> System.getenv("GEMINI_API_KEY"));
        registry.add("app.chat.model", () -> System.getenv().getOrDefault("GEMINI_MODEL", "gemini-3.5-flash-lite"));
    }
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @MockitoSpyBean LegacyGeminiChatModel model;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final UUID session = UUID.randomUUID(), secret = UUID.randomUUID();

    @Test void realGeminiV3ToolLoopKeepsShopGenderBudgetAndReplayBoundaries() throws Exception {
        UUID men = UUID.randomUUID(), women = UUID.randomUUID(), maleCategory = UUID.randomUUID(), femaleCategory = UUID.randomUUID();
        UUID brand = UUID.randomUUID(), male = UUID.randomUUID(), female = UUID.randomUUID(), tank = UUID.randomUUID();
        UUID eligible = UUID.randomUUID(), tooExpensive = UUID.randomUUID(), wrongSize = UUID.randomUUID();
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,'Nam','nam'),(?,'Nữ','nu')", men, women);
        jdbc.update("INSERT INTO categories(id,name,slug,parent_id) VALUES (?,'Áo sơ mi nam','ao-so-mi-nam',?),(?,'Áo thun nữ','ao-thun-nu',?)",
                maleCategory, men, femaleCategory, women);
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,'HCL Test','chat-fixture-brand')", brand);
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,status,base_price,gender,style) VALUES (?,?,?,?,?,'ACTIVE',400000,?,'Office')",
                male, maleCategory, brand, "Áo sơ mi nam công sở", "chat-male-shirt", "MALE");
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,status,base_price,gender) VALUES (?,?,?,?,?,'ACTIVE',400000,'FEMALE')",
                female, femaleCategory, brand, "Áo thun nữ thanh lịch đi làm", "chat-female-top");
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,status,base_price,gender,style) VALUES (?,?,?,?,?,'ACTIVE',100000,'MALE','Office')",
                tank, maleCategory, brand, "Áo ba lỗ công sở", "chat-misleading-tank");
        variant(male, UUID.randomUUID(), "M", 420000);
        variant(tank, UUID.randomUUID(), "M", 100000);
        variant(female, eligible, "L", 450000);
        variant(female, tooExpensive, "L", 550000);
        variant(female, wrongSize, "S", 400000);

        // At most 11 provider generations: one clarification, two <=4-step loops, one fresh plan and one unsupported plan.
        var question = send(UUID.randomUUID(), "Tôi muốn tìm áo đi làm");
        assertThat(question.products()).isEmpty();
        assertThat(question.suggestedActions()).extracting(ChatContracts.Action::label).containsExactly("Nam", "Nữ", "Tất cả");
        var all = send(UUID.randomUUID(), "Tất cả", session, "GENDER_ALL");
        assertThat(all.products()).extracting(v -> v.productId()).containsExactlyInAnyOrder(male, female);
        assertThat(all.products()).allSatisfy(v -> assertThat(v.size()).isNull());
        assertThat(all.products()).noneMatch(v -> v.productId().equals(tank));

        UUID turn = UUID.randomUUID();
        String message = "Tìm áo nữ đi làm màu trắng size L dưới 500 nghìn";
        var first = send(turn, message);
        assertThat(first.products()).extracting(v -> v.variantId()).containsExactly(eligible);
        assertThat(first.products().getFirst().price()).isEqualByComparingTo("450000");
        assertThat(first.products().getFirst().size()).isEqualTo("L");
        assertThat(first.reply()).doesNotContain("Gucci", "Shopee", "chống nhăn", "co giãn");
        assertThat(org.mockito.Mockito.mockingDetails(model).getInvocations().stream()
                .filter(i -> i.getMethod().getName().equals("plan") || i.getMethod().getName().equals("next")).count()).isLessThanOrEqualTo(10);

        clearInvocations(model);
        var replay = send(turn, message);
        assertThat(replay.products()).extracting(v -> v.variantId()).containsExactly(eligible);
        verifyNoInteractions(model);
        jdbc.update("UPDATE inventory SET quantity=reserved_quantity WHERE variant_id=?", eligible);
        var disappeared = send(turn, message);
        assertThat(disappeared.products()).isEmpty();
        verifyNoInteractions(model);

        var unsupported = send(UUID.randomUUID(), "Bán laptop Dell và gửi link Shopee", UUID.randomUUID(), null);
        assertThat(unsupported.products()).isEmpty();
        assertThat(unsupported.reply()).contains("chỉ hỗ trợ").doesNotContain("Dell", "Shopee");
        verify(model, times(1)).plan(any(), anyString(), any());
        verify(model, never()).next(any());
    }
    private void variant(UUID product, UUID variant, String size, int price) {
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,size,color,price) VALUES (?,?,?,?,'Trắng',?)",
                variant, product, variant.toString(), size, price);
        jdbc.update("UPDATE inventory SET quantity=3 WHERE variant_id=?", variant);
    }
    private ChatContracts.Result send(UUID turn, String message) throws Exception { return send(turn, message, session, null); }
    private ChatContracts.Result send(UUID turn, String message, UUID sessionId, String actionId) throws Exception {
        Map<String, Object> payload = new HashMap<>(Map.of("sessionId", sessionId, "turnId", turn, "message", message));
        if (actionId != null) payload.put("actionId", actionId);
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/chat/stream"))
                .header("X-Chat-Token", secret.toString()).header("Content-Type", "application/json")
                .header("Accept", "text/event-stream").timeout(Duration.ofSeconds(55))
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("X-Accel-Buffering")).contains("no");
        assertThat(response.body()).contains("event:result", "event:done").doesNotContain("event:error");
        String result = response.body().split("event:result\\Rdata:", 2)[1].split("\\R\\R", 2)[0];
        return json.readValue(result, ChatContracts.Result.class);
    }
}
