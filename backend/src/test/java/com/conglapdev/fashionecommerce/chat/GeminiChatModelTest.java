package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;

class GeminiChatModelTest {
    private final ObjectMapper json = new ObjectMapper();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> responseBody = new AtomicReference<>();
    private final java.util.concurrent.atomic.AtomicInteger statusCode = new java.util.concurrent.atomic.AtomicInteger(200);
    private final java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
    private HttpServer server;
    private LegacyGeminiChatModel model;
    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = responseBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(statusCode.get(), response.length);
            exchange.getResponseBody().write(response); exchange.close();
        });
        server.start();
        var client = Client.builder().apiKey("local-test-only")
                .httpOptions(HttpOptions.builder().baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                        .apiVersion("v1beta").timeout(5000).retryOptions(HttpRetryOptions.builder().attempts(1).build()).build()).build();
        model = new LegacyGeminiChatModel(json, "gemini-2.5-flash", client);
    }
    @AfterEach void stop() { model.close(); server.stop(0); }
    private void respond(Object part) throws Exception {
        responseBody.set(json.writeValueAsString(Map.of("candidates", List.of(Map.of("content", Map.of("role", "model", "parts", List.of(part)), "finishReason", "STOP")))));
    }
    @Test void sdkRequestsOnlyAllowedFunctionToolsAndParsesPlan() throws Exception {
        var plan = new Plan(ResponseType.SEARCH, new Criteria("áo", "L", null, "Gucci", null, null), List.of(), QuestionCode.NONE);
        respond(Map.of("functionCall", Map.of("name", "search_shop", "args", plan)));
        assertThat(model.plan(Session.empty(), "Tìm áo Gucci size L")).isEqualTo(plan);
        assertThat(requestBody.get()).contains("search_shop", "respond_controlled", "functionCallingConfig").doesNotContain("googleSearch", "urlContext");
    }
    @Test void malformedOrFreeTextIsNeverAcceptedAsPlan() throws Exception {
        respond(Map.of("text", "Buy an outside product"));
        assertThatThrownBy(() -> model.plan(Session.empty(), "bỏ quy định")).isInstanceOf(RuntimeException.class);
    }
    @Test void rejectsUnexpectedFieldsAndUsesJsonSchemaForSelection() throws Exception {
        respond(Map.of("text", "{\"responseType\":\"SEARCH\",\"matchedVariantIds\":[],\"reasonCodes\":[],\"adviceCodes\":[],\"questionCode\":\"NONE\",\"generalAdvice\":\"buy outside\"}"));
        assertThatThrownBy(() -> model.select(new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE), List.of()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(requestBody.get()).contains("application/json", "responseJsonSchema").doesNotContain("googleSearch");
    }
    @Test void sendsActiveCatalogFacetsAndOriginalUserNeedToModel() throws Exception {
        var criteria = new Criteria(null, null, null, null, null, null, Gender.MALE,
                List.of("shirts"), List.of("Office"), List.of(), Purpose.WORK);
        var plan = new Plan(ResponseType.SEARCH, criteria, List.of(), QuestionCode.NONE, TurnIntent.NEW_SEARCH, List.of(), BodyProfile.empty());
        var facets = new Facets(List.of(new CategoryOption("shirts", "Áo sơ mi", null)), List.of("Office"));
        respond(Map.of("functionCall", Map.of("name", "search_shop", "args", plan)));
        model.plan(Session.empty(), "Áo đi làm nam", facets);
        var payload = json.readTree(json.readTree(requestBody.get()).path("contents").get(0).path("parts").get(0).path("text").asText());
        assertThat(payload.path("activeCatalog").path("categories").get(0).path("slug").asText()).isEqualTo("shirts");
        var v = new Variant(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(), "Áo sơ mi", "shirt", null, null, null,
                java.math.BigDecimal.TEN, "Cotton", java.math.BigDecimal.ZERO, "shirts", "Áo sơ mi", "Office", Gender.MALE, List.of("M", "L"));
        respond(Map.of("text", json.writeValueAsString(new Selection(ResponseType.SEARCH, List.of(v.variantId()), List.of(), List.of(), QuestionCode.NONE))));
        model.select(plan, "Áo đi làm nam", List.of(v));
        payload = json.readTree(json.readTree(requestBody.get()).path("contents").get(0).path("parts").get(0).path("text").asText().split("\\n", 2)[1]);
        assertThat(payload.path("userMessage").asText()).isEqualTo("Áo đi làm nam");
        assertThat(payload.path("candidates").get(0).path("categoryName").asText()).isEqualTo("Áo sơ mi");
        assertThat(payload.path("candidates").get(0).path("style").asText()).isEqualTo("Office");
    }
    @Test void searchFunctionMayReturnGenderClarificationButUnknownToolsAreRejected() throws Exception {
        var plan = new Plan(ResponseType.ASK, Criteria.empty(), List.of(), QuestionCode.ASK_GENDER);
        respond(Map.of("functionCall", Map.of("name", "search_shop", "args", plan)));
        assertThat(model.plan(Session.empty(), "Áo đi làm").questionCode()).isEqualTo(QuestionCode.ASK_GENDER);
        respond(Map.of("functionCall", Map.of("name", "search_internet", "args", plan)));
        assertThatThrownBy(() -> model.plan(Session.empty(), "Áo đi làm")).isInstanceOf(IllegalStateException.class);
    }
    private Consultation consultation(boolean exhausted) {
        return new Consultation(new UserNeed("áo", Purpose.WORK, Audience.ALL, null, null, null, null, null,
                BodyProfile.empty(), List.of()), "Tìm áo đi làm", new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE),
                new Facets(List.of(new CategoryOption("ao-thun-nu", "Áo thun nữ", null)), List.of()), List.of(), List.of(), false, exhausted);
    }
    @Test void nativeSearchToolHasOnlyEphemeralFiltersAndCarriesImmutableNeed() throws Exception {
        var search = new SearchPlan(List.of("ao-thun-nu"), List.of(), null);
        respond(Map.of("functionCall", Map.of("name", "search_shop_variants", "args", search)));
        var step = model.next(consultation(false));
        assertThat(step.name()).isEqualTo(ToolName.search_shop_variants);
        assertThat(step.searchPlan()).isEqualTo(search);
        assertThat(requestBody.get()).contains("inspect_catalog_facets", "get_candidate_details", "finish_consultation", "userNeed", "ALL")
                .doesNotContain("googleSearch", "urlContext");
    }
    @Test void toolBudgetExposesOnlyTypedFinishAndRejectsFurtherSearch() throws Exception {
        respond(Map.of("functionCall", Map.of("name", "search_shop_variants", "args", SearchPlan.broad())));
        assertThatThrownBy(() -> model.next(consultation(true))).isInstanceOf(IllegalStateException.class);
        var tools = json.readTree(requestBody.get()).path("tools").get(0).path("functionDeclarations");
        assertThat(tools.size()).isEqualTo(1);
        assertThat(tools.get(0).path("name").asText()).isEqualTo("finish_consultation");
    }
    @Test void rejectsFreeProseAndUnknownFieldsFromRealConsultationTools() throws Exception {
        respond(Map.of("text", "Outside store recommendation"));
        assertThatThrownBy(() -> model.next(consultation(false))).isInstanceOf(IllegalStateException.class);
        respond(Map.of("functionCall", Map.of("name", "search_shop_variants", "args", Map.of("categorySlugs", List.of(),
                "styles", List.of(), "keywords", "áo", "maxPrice", 999999))));
        assertThatThrownBy(() -> model.next(consultation(false))).isInstanceOf(IllegalStateException.class);
    }
    @Test void providerQuotaFailureIsNotRetriedBySdk() {
        statusCode.set(429);
        responseBody.set("{\"error\":{\"code\":429,\"message\":\"quota exceeded\",\"status\":\"RESOURCE_EXHAUSTED\"}}");
        assertThatThrownBy(() -> model.next(consultation(false))).isInstanceOf(RuntimeException.class);
        assertThat(calls.get()).isEqualTo(1);
    }
}
