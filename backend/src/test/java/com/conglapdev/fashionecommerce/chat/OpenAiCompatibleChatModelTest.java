package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class OpenAiCompatibleChatModelTest {
    private final ObjectMapper json = new ObjectMapper();
    private HttpServer server;
    private final List<JsonNode> requests = new CopyOnWriteArrayList<>();
    private final List<OpenAiCompatibleChatModel> models = new CopyOnWriteArrayList<>();
    private final Queue<String> replies = new ConcurrentLinkedQueue<>();
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicLong delay = new AtomicLong();
    private final CountDownLatch received = new CountDownLatch(1);

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/v1/chat/completions", exchange -> {
            requests.add(json.readTree(exchange.getRequestBody()));
            received.countDown();
            try { Thread.sleep(delay.get()); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            byte[] body = Optional.ofNullable(replies.poll()).orElse("{}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.getResponseHeaders().add("Retry-After", "2");
            try {
                exchange.sendResponseHeaders(status.get(), body.length);
                exchange.getResponseBody().write(body);
            } finally { exchange.close(); }
        });
        server.start();
    }
    @AfterEach void stop() { models.forEach(OpenAiCompatibleChatModel::close); server.stop(0); }

    @Test void preservesCompleteAssistantAndLinksEveryToolResponse() throws Exception {
        ObjectNode first = response("a", "understand_turn", patch());
        ((ObjectNode)first.path("choices").path(0).path("message")).put("reasoning_content", "opaque-provider-state");
        replies.add(first.toString());
        replies.add(response("b", "browse_catalog_overview", json.createObjectNode()).toString());
        try (var turn = model("groq").open(Map.of("message", "tìm áo nam"), () -> false, deadline())) {
            var call = turn.next(List.of("understand_turn")).getFirst();
            turn.respond(call, Map.of("accepted", true));
            turn.next(List.of("browse_catalog_overview"));
            JsonNode sent = requests.get(1);
            assertEquals("opaque-provider-state", sent.path("messages").path(2).path("reasoning_content").asText());
            assertEquals("a", sent.path("messages").path(3).path("tool_call_id").asText());
            assertEquals("tool", sent.path("messages").path(3).path("role").asText());
            assertEquals("function", sent.path("tool_choice").path("type").asText());
            assertEquals("system", sent.path("messages").get(4).path("role").asText());
            assertTrue(sent.path("messages").get(4).path("content").asText().contains("exactly {}"));
            assertFalse(sent.has("response_format"));
            assertFalse(sent.has("parallel_tool_calls"));
            assertFalse(sent.has("plugins"));
            assertEquals(1024, sent.path("max_completion_tokens").asInt());
            assertFalse(sent.has("max_tokens"));
            assertEquals(3, turn.remainingGenerations());
        }
    }
    @Test void multiToolBatchRequiresAllResponsesBeforeNext() throws Exception {
        ObjectNode reply = response("a", "understand_turn", patch());
        ((ArrayNode)reply.path("choices").path(0).path("message").path("tool_calls"))
                .add(response("b", "browse_catalog_overview", json.createObjectNode()).path("choices").path(0).path("message").path("tool_calls").path(0));
        replies.add(reply.toString());
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            var calls = turn.next(List.of("understand_turn", "browse_catalog_overview"));
            assertEquals("required", requests.getFirst().path("tool_choice").asText());
            turn.respond(calls.getFirst(), Map.of("accepted", true));
            assertThrows(RuntimeException.class, () -> turn.next(List.of("browse_catalog_overview")));
            turn.respond(calls.get(1), Map.of("categories", List.of()));
            assertThrows(RuntimeException.class, () -> turn.respond(calls.get(1), Map.of()));
            assertEquals(1, requests.size());
        }
    }
    @Test void rejectsUnknownFunctionAndInvalidSchemaBeforeAcceptingCalls() throws Exception {
        for (String response : List.of(response("a", "delete_database", patch()).toString(),
                response("a", "understand_turn", json.createObjectNode()).toString())) {
            replies.add(response);
            try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
                assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
            }
        }
    }
    @Test void rejectsDuplicateCallIdsAcrossAndWithinGenerations() throws Exception {
        ObjectNode duplicate = response("a", "understand_turn", patch());
        ArrayNode calls = (ArrayNode)duplicate.path("choices").path(0).path("message").path("tool_calls");
        calls.add(calls.get(0).deepCopy());
        replies.add(duplicate.toString());
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
        }
        replies.add(response("a", "understand_turn", patch()).toString());
        replies.add(response("a", "understand_turn", patch()).toString());
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            var call = turn.next(List.of("understand_turn")).getFirst();
            turn.respond(call, Map.of("accepted", true));
            assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
        }
    }
    @Test void openrouterHasZeroPriceRoutingAndRejectsDifferentModel() throws Exception {
        replies.add(response("a", "understand_turn", patch()).put("model", "test-model").toString());
        try (var turn = model("openrouter").open(Map.of(), () -> false, deadline())) {
            turn.next(List.of("understand_turn"));
            JsonNode provider = requests.getFirst().path("provider");
            assertTrue(provider.path("require_parameters").asBoolean());
            assertFalse(provider.path("allow_fallbacks").asBoolean(true));
            for (String kind : List.of("prompt", "completion", "request"))
                assertEquals(0, provider.path("max_price").path(kind).intValue());
            assertFalse(requests.getFirst().has("models"));
            assertEquals(1024, requests.getFirst().path("max_tokens").asInt());
            assertFalse(requests.getFirst().has("max_completion_tokens"));
        }
        replies.add(response("b", "understand_turn", patch()).put("model", "other-model").toString());
        try (var turn = model("openrouter").open(Map.of(), () -> false, deadline())) {
            assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
        }
    }
    @Test void reportsActualUsageAndDoesNotInventMissingCounters() throws Exception {
        ObjectNode reply = response("a", "understand_turn", patch());
        ObjectNode usage = reply.putObject("usage").put("prompt_tokens", 100).put("completion_tokens", 20).put("total_tokens", 120);
        usage.putObject("prompt_tokens_details").put("cached_tokens", 40);
        usage.putObject("completion_tokens_details").put("reasoning_tokens", 10);
        replies.add(reply.toString());
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            turn.next(List.of("understand_turn"));
            assertEquals(new ChatGeneration.Usage(100L, 20L, 10L, 40L, 120L), turn.lastGeneration().usage());
            assertEquals(120, turn.lastUsage().get("totalTokens"));
        }
        replies.add(response("a", "understand_turn", patch()).toString());
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            turn.next(List.of("understand_turn"));
            assertNull(turn.lastGeneration().usage().totalTokens());
            assertTrue(turn.lastUsage().isEmpty());
        }
    }
    @Test void failedGenerationCannotReusePreviousUsage() throws Exception {
        ObjectNode reply = response("a", "understand_turn", patch());
        reply.putObject("usage").put("prompt_tokens", 10).put("completion_tokens", 5).put("total_tokens", 15);
        replies.add(reply.toString());
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            turn.respond(turn.next(List.of("understand_turn")).getFirst(), Map.of("accepted", true));
            status.set(503); replies.add("{\"error\":{\"message\":\"unavailable\"}}");
            assertThrows(ChatProviderException.class, () -> turn.next(List.of("understand_turn")));
            assertFalse(turn.lastGeneration().usage().available());
            assertTrue(turn.lastUsage().isEmpty());
        }
    }
    @Test void classifiesProviderErrorsWithoutLeakingResponseOrRetrying() {
        Map<Integer, ChatProviderException.Category> cases = Map.of(400, ChatProviderException.Category.BAD_REQUEST,
                401, ChatProviderException.Category.AUTH, 402, ChatProviderException.Category.PAYMENT,
                429, ChatProviderException.Category.RATE_LIMIT, 503, ChatProviderException.Category.UNAVAILABLE,
                504, ChatProviderException.Category.TIMEOUT);
        for (var test : cases.entrySet()) {
            status.set(test.getKey()); replies.add("{\"error\":{\"message\":\"sensitive fixture\"}}");
            try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
                ChatProviderException error = assertThrows(ChatProviderException.class, () -> turn.next(List.of("understand_turn")));
                assertEquals(test.getValue(), error.category());
                assertEquals(Duration.ofSeconds(2), error.retryAfter());
                assertFalse(error.toString().contains("sensitive"));
            }
        }
        assertEquals(cases.size(), requests.size());
    }
    @Test void distinguishesDailyQuotaFromTransientRateLimit() {
        status.set(429); replies.add("{\"error\":{\"code\":\"free_token_quota_exceeded\"}}");
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            assertEquals(ChatProviderException.Category.QUOTA,
                    assertThrows(ChatProviderException.class, () -> turn.next(List.of("understand_turn"))).category());
        }
    }
    @Test void distinguishesForbiddenBudgetFromInvalidCredentials() {
        status.set(403); replies.add("{\"error\":{\"metadata\":{\"limit_source\":\"project_budget\"}}}");
        try (var turn = model("openrouter").open(Map.of(), () -> false, deadline())) {
            assertEquals(ChatProviderException.Category.QUOTA,
                    assertThrows(ChatProviderException.class, () -> turn.next(List.of("understand_turn"))).category());
        }
    }
    @Test void catchesMalformedOrTruncatedOrFreeTextResponse() throws Exception {
        ObjectNode text = response("a", "understand_turn", patch());
        ((ObjectNode)text.path("choices").path(0).path("message")).remove("tool_calls");
        ObjectNode truncated = response("a", "understand_turn", patch());
        ((ObjectNode)truncated.path("choices").path(0)).put("finish_reason", "length");
        for (String value : List.of("not json", text.toString(), truncated.toString())) {
            replies.add(value);
            try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
                assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
            }
        }
    }
    @Test void rejectsUnknownFinishReasonsEvenWhenToolCallsLookValid() throws Exception {
        for (String reason : List.of("error", "stop", "unexpected", "")) {
            ObjectNode reply = response("a", "understand_turn", patch());
            ((ObjectNode)reply.path("choices").path(0)).put("finish_reason", reason);
            replies.add(reply.toString());
            try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
                RuntimeException error = assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
                assertEquals("MODEL_INVALID_FINISH_REASON", ChatFailure.diagnostic(error));
            }
        }
        ObjectNode missing = response("a", "understand_turn", patch());
        ((ObjectNode)missing.path("choices").path(0)).remove("finish_reason");
        replies.add(missing.toString());
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
        }
    }
    @Test void rejectsRefusalEvenWhenToolCallsLookValid() throws Exception {
        ObjectNode reply = response("a", "understand_turn", patch());
        ((ObjectNode)reply.path("choices").path(0).path("message")).put("refusal", "Unable to comply");
        replies.add(reply.toString());
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            RuntimeException error = assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
            assertEquals("MODEL_REFUSAL", ChatFailure.diagnostic(error));
        }
    }
    @Test void modelShutdownClosesTurnsButPreservesInjectedClientOwnership() {
        try (var client = HttpClient.newHttpClient()) {
            var model = new OpenAiCompatibleChatModel(json, profile("groq"), client);
            var turn = model.open(Map.of(), () -> false, deadline());
            model.close();model.close();
            assertFalse(client.isTerminated());
            assertThrows(CancellationException.class, () -> turn.next(List.of("understand_turn")));
            assertThrows(IllegalStateException.class, () -> model.open(Map.of(), () -> false, deadline()));
        }
        var owned = model("groq");
        owned.close();owned.close();
        assertThrows(IllegalStateException.class, () -> owned.open(Map.of(), () -> false, deadline()));
    }
    @Test void isolatesHistoryAndUsageBetweenConcurrentTurns() throws Exception {
        replies.add(response("a", "understand_turn", patch()).toString());
        replies.add(response("a", "understand_turn", patch()).toString());
        var model = model("groq");
        try (var left = model.open(Map.of("message", "left-user"), () -> false, deadline());
             var right = model.open(Map.of("message", "right-user"), () -> false, deadline());
             var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<?> first = pool.submit(() -> left.next(List.of("understand_turn")));
            Future<?> second = pool.submit(() -> right.next(List.of("understand_turn")));
            first.get(3, TimeUnit.SECONDS); second.get(3, TimeUnit.SECONDS);
            assertEquals(2, requests.size());
            for (JsonNode request : requests) {
                String wire = request.toString();
                assertTrue(wire.contains("left-user") ^ wire.contains("right-user"));
            assertEquals(3, request.path("messages").size());
            }
        }
    }
    @Test void cancelsInFlightRequestPromptly() throws Exception {
        delay.set(1_000);
        AtomicBoolean cancelled = new AtomicBoolean();
        try (var turn = model("groq").open(Map.of(), cancelled::get, deadline());
             var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<?> work = pool.submit(() -> turn.next(List.of("understand_turn")));
            assertTrue(received.await(2, TimeUnit.SECONDS));
            cancelled.set(true);
            ExecutionException error = assertThrows(ExecutionException.class, () -> work.get(1, TimeUnit.SECONDS));
            assertInstanceOf(CancellationException.class, error.getCause());
        }
        assertEquals(1, requests.size());
    }
    @Test void honorsDeadlineWithoutAnyRetry() {
        delay.set(1_000);
        try (var turn = model("groq").open(Map.of(), () -> false, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(150))) {
            assertEquals(ChatProviderException.Category.TIMEOUT,
                    assertThrows(ChatProviderException.class, () -> turn.next(List.of("understand_turn"))).category());
        }
        assertTrue(requests.size() <= 1);
    }
    @Test void refusesOversizedContextInsteadOfTruncating() {
        try (var turn = model("groq").open(Map.of("message", "x".repeat(500_000)), () -> false, deadline())) {
            assertTrue(turn.inputTokenEstimate(List.of("understand_turn")) > 131_072);
            assertThrows(ChatProviderException.class, () -> turn.next(List.of("understand_turn")));
        }
        assertTrue(requests.isEmpty());
    }
    @Test void enforcesFiveGenerationBudget() throws Exception {
        for (int i = 0; i < 5; i++) replies.add(response("call-" + i, "understand_turn", patch()).toString());
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            for (int i = 0; i < 5; i++) turn.respond(turn.next(List.of("understand_turn")).getFirst(), Map.of("accepted", true));
            assertEquals(0, turn.remainingGenerations());
            assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
        }
        assertEquals(5, requests.size());
    }
    @Test void safeProfileNeverPrintsCredentialAndRejectsRedirectingClient() {
        ChatProviderProfile profile = profile("groq");
        assertFalse(profile.toString().contains("test-secret"));
        assertThrows(IllegalArgumentException.class, () -> new OpenAiCompatibleChatModel(json, profile,
                HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build()));
    }
    @Test void rejectsOversizedResponseWhileReceivingIt() {
        replies.add("x".repeat(2_000_001));
        try (var turn = model("groq").open(Map.of(), () -> false, deadline())) {
            assertThrows(RuntimeException.class, () -> turn.next(List.of("understand_turn")));
        }
        assertEquals(1, requests.size());
    }
    @Test void stripsInternalTurnIdFromProviderInput() throws Exception {
        replies.add(response("a", "understand_turn", patch()).toString());
        try (var turn = model("groq").open(Map.of("message", "hello", "_turnId", "internal-turn"), () -> false, deadline())) {
            turn.next(List.of("understand_turn"));
            assertFalse(requests.getFirst().toString().contains("internal-turn"));
            assertFalse(requests.getFirst().toString().contains("_turnId"));
        }
    }
    private OpenAiCompatibleChatModel model(String provider) {
        var model = new OpenAiCompatibleChatModel(json, profile(provider));models.add(model);return model;
    }
    @Test void invalidArgumentsNeedExplicitOrchestratorFeedbackAndDoNotCauseHiddenRetry() throws Exception {
        replies.add(response("bad","understand_turn",json.createObjectNode()).toString());
        replies.add(response("fixed","understand_turn",patch()).toString());
        try(var turn=model("groq").open(Map.of(),()->false,deadline())) {
            var failure=assertThrows(ChatRejectedToolCalls.class,()->turn.next(List.of("understand_turn")));
            assertEquals(1,requests.size());
            turn.respond(failure.calls().getFirst(),Map.of("error","INVALID_TOOL_ARGUMENTS"));
            assertEquals("fixed",turn.next(List.of("understand_turn")).getFirst().id());
            assertEquals(2,requests.size());
            assertEquals("bad",requests.get(1).path("messages").get(3).path("tool_call_id").asText());
        }
    }
    @Test void reviewedOptionalReasoningCanBeDisabledWithoutChangingFreeRouting() throws Exception {
        String name="nvidia/nemotron-3.5-super-vl:free";
        var profile=new ChatProviderProfile("openrouter",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v1"),
                "test-secret",name,2048,Duration.ofSeconds(28),131072,"",false);
        replies.add(response("a","understand_turn",patch()).put("model",name).toString());
        var model=new OpenAiCompatibleChatModel(json,profile);models.add(model);
        try(var turn=model.open(Map.of(),()->false,deadline())) {
            turn.next(List.of("understand_turn"));
            assertFalse(requests.getFirst().path("reasoning").path("enabled").asBoolean(true));
            assertFalse(requests.getFirst().has("reasoning_effort"));
            assertFalse(requests.getFirst().path("provider").path("allow_fallbacks").asBoolean(true));
            assertEquals(0,requests.getFirst().path("provider").path("max_price").path("completion").asInt(-1));
        }
    }
    private ChatProviderProfile profile(String provider) {
        return new ChatProviderProfile(provider, URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1"),
                "test-secret", provider.equals("openrouter") ? "test-model:free" : "test-model", 1024,
                Duration.ofSeconds(3), 131_072, null);
    }
    private long deadline() { return System.nanoTime() + TimeUnit.SECONDS.toNanos(10); }
    private JsonNode patch() throws Exception {
        return json.readTree("""
                {"expectedRevision":0,"intent":"SEARCH","operation":"NEW_SEARCH",
                 "updates":[],"negativeConstraints":[],"catalogQuery":{"text":"shirt","requiredGroups":[["shirt"]],"sourceId":"message:000000000000000000000000:0"}}
                """);
    }
    private ObjectNode response(String id, String name, JsonNode arguments) throws Exception {
        ObjectNode root = json.createObjectNode().put("id", "request-fixture").put("model", "test-model");
        ObjectNode choice = root.putArray("choices").addObject().put("finish_reason", "tool_calls");
        ObjectNode message = choice.putObject("message").put("role", "assistant");
        message.putArray("tool_calls").addObject().put("id", id).put("type", "function").putObject("function")
                .put("name", name).put("arguments", json.writeValueAsString(arguments));
        return root;
    }
}
