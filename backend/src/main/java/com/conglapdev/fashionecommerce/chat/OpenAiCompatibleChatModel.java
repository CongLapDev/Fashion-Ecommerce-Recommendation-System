package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.net.URI;
import java.net.http.*;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Local tools only; this adapter never retries or switches models/providers. */
public final class OpenAiCompatibleChatModel implements ChatModel, AutoCloseable {
    private static final int MAX_GENERATIONS = 5;
    private static final int MAX_RESPONSE_BYTES = 2_000_000;
    private final ObjectMapper json;
    private final ChatProviderProfile profile;
    private final HttpClient client;
    private final boolean ownsClient;
    private final AtomicBoolean modelClosed = new AtomicBoolean();
    private final Set<Turn> activeTurns = ConcurrentHashMap.newKeySet();

    public OpenAiCompatibleChatModel(ObjectMapper json, ChatProviderProfile profile) {
        this(json, profile, ownedClient(profile), true);
    }
    public OpenAiCompatibleChatModel(ObjectMapper json, ChatProviderProfile profile, HttpClient client) {
        this(json, profile, client, false);
    }
    private OpenAiCompatibleChatModel(ObjectMapper json, ChatProviderProfile profile, HttpClient client, boolean ownsClient) {
        this.json = json.copy().enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.profile = Objects.requireNonNull(profile);
        if (!profile.provider().equals("groq") && !profile.provider().equals("openrouter"))
            throw new IllegalArgumentException("Provider does not use the OpenAI chat protocol");
        this.client = Objects.requireNonNull(client);
        this.ownsClient = ownsClient;
        if (client.followRedirects() != HttpClient.Redirect.NEVER)
            throw new IllegalArgumentException("Chat transport must not follow redirects");
    }
    @Override public NativeTurn open(Object input, BooleanSupplier cancelled, long deadlineNanos) {
        if (modelClosed.get()) throw new IllegalStateException("Chat provider is closed");
        Turn turn = new Turn(input, cancelled, deadlineNanos);
        activeTurns.add(turn);
        if (modelClosed.get()) { turn.close(); throw new IllegalStateException("Chat provider is closed"); }
        return turn;
    }
    @Override public void close() {
        if (modelClosed.compareAndSet(false, true)) {
            activeTurns.forEach(Turn::close);
            if (ownsClient) client.close();
        }
    }
    private final class Turn implements NativeTurn {
        private final ArrayNode history = json.createArrayNode();
        private final Map<String, Call> pending = new LinkedHashMap<>();
        private final Set<String> seenIds = new HashSet<>();
        private final BooleanSupplier cancelled;
        private final long deadline;
        private int generations;
        private volatile boolean closed;
        private volatile CompletableFuture<?> inFlight;
        private ChatGeneration generation = ChatGeneration.unknown();
        private AiChatTypes.Intent intent;
        private boolean needAccepted;

        Turn(Object input, BooleanSupplier cancelled, long deadline) {
            intent=ChatToolDefinitions.inputIntent(json.valueToTree(ChatInputs.payload(input)));
            this.cancelled = Objects.requireNonNull(cancelled);
            this.deadline = deadline;
            history.addObject().put("role", "system").put("content", ChatPolicy.SYSTEM);
            history.addObject().put("role", "user").put("content", encode(ChatInputs.boundedContext(json.valueToTree(ChatInputs.payload(input)))));
        }
        @Override public List<Call> next(List<String> allowed) {
            generation = ChatGeneration.unknown();
            check();
            if (!pending.isEmpty()) throw invalid("MODEL_TOOL_RESPONSES_PENDING");
            if (generations >= MAX_GENERATIONS) throw invalid("MODEL_GENERATION_BUDGET_EXCEEDED");
            ObjectNode request = request(allowed);
            byte[] payload = encode(request).getBytes(StandardCharsets.UTF_8);
            long estimate = reservationEstimate(payload.length);
            if (estimate + profile.maxOutputTokens() > profile.contextLimit())
                throw new ChatProviderException(0, ChatProviderException.Category.BAD_REQUEST, null);
            generations++;
            long remaining = deadline - System.nanoTime();
            Duration timeout = Duration.ofNanos(Math.min(remaining, profile.timeout().toNanos()));
            URI endpoint = URI.create(profile.baseUrl().toString().replaceAll("/+$", "") + "/chat/completions");
            HttpRequest wire = HttpRequest.newBuilder(endpoint).timeout(timeout)
                    .header("Authorization", "Bearer " + profile.apiKey()).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(payload)).build();
            HttpResponse<byte[]> response = send(wire, timeout);
            check();
            byte[] bytes = response.body();
            if (bytes == null || bytes.length > MAX_RESPONSE_BYTES) throw invalid("MODEL_RESPONSE_TOO_LARGE");
            JsonNode body;
            try { body = json.readTree(bytes); }
            catch (Exception malformed) {
                if (response.statusCode() < 200 || response.statusCode() >= 300)
                    throw ChatProviderException.fromHttp(profile.provider(), response.statusCode(), response.headers(), null);
                throw invalid("MODEL_INVALID_RESPONSE_JSON");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw ChatProviderException.fromHttp(profile.provider(), response.statusCode(), response.headers(), body,profile.apiKey());
            if (body == null || !body.isObject()) throw invalid("MODEL_INVALID_RESPONSE_JSON");
            String served = body.path("model").asText(null);
            JsonNode choice = body.path("choices").path(0);
            String finish = safeToken(choice.path("finish_reason").asText(null));
            generation = new ChatGeneration(profile.provider(), profile.model(), served, usage(body.path("usage")),
                    finish, safeToken(response.headers().firstValue("x-request-id").orElse(body.path("id").asText(null))));
            if (!matchesModel(served)) throw invalid("MODEL_UNEXPECTED_SERVED_MODEL");
            if ("length".equals(finish)) throw invalid("MODEL_OUTPUT_LIMIT_EXCEEDED");
            if ("content_filter".equals(finish)) throw invalid("MODEL_CONTENT_FILTERED");
            if (!"tool_calls".equals(finish)) throw invalid("MODEL_INVALID_FINISH_REASON");
            JsonNode message = choice.path("message");
            if (!message.isObject() || !"assistant".equals(message.path("role").asText()))
                throw invalid("MODEL_ASSISTANT_MESSAGE_MISSING");
            JsonNode refusal = message.path("refusal");
            if (!refusal.isMissingNode() && !refusal.isNull()
                    && (!refusal.isTextual() || !refusal.textValue().isBlank()))
                throw invalid("MODEL_REFUSAL");
            JsonNode toolCalls = message.path("tool_calls");
            if (!toolCalls.isArray() || toolCalls.isEmpty() || toolCalls.size() > 16)
                throw invalid("MODEL_NO_FUNCTION_CALL");
            List<Call> calls = new ArrayList<>();
            IllegalStateException rejected=null;
            Set<String> batchIds = new HashSet<>();
            for (JsonNode toolCall : toolCalls) {
                String id = toolCall.path("id").asText("");
                String name = toolCall.path("function").path("name").asText("");
                if (id.isBlank() || id.length() > 256 || seenIds.contains(id) || !batchIds.add(id))
                    throw invalid("MODEL_INVALID_TOOL_CALL_ID");
                if (!"function".equals(toolCall.path("type").asText()) || !allowed.contains(name))
                    throw invalid("MODEL_UNEXPECTED_FUNCTION");
                JsonNode args;
                try {
                    JsonNode encoded = toolCall.path("function").path("arguments");
                    if (!encoded.isTextual()) throw invalid("MODEL_INVALID_ARGUMENTS");
                    args = json.readTree(encoded.textValue());
                } catch (Exception malformed) { throw invalid("MODEL_INVALID_ARGUMENTS"); }
                args=ChatArgumentsValidator.normalizeOptionalFinishNulls(name,args);
                try {ChatArgumentsValidator.validate(name, args);}
                catch(AiChatTypes.InvalidResponseException invalid){rejected=invalid;}
                calls.add(new Call(id, name, args));
            }
            // Keep opaque provider reasoning fields and all call parts exactly as received.
            history.add(message.deepCopy());
            for (Call call : calls) { pending.put(call.id(), call); seenIds.add(call.id()); }
            if(rejected!=null)throw new ChatRejectedToolCalls(calls,rejected);
            return List.copyOf(calls);
        }
        @Override public void respond(Call call, Object result) {
            check();
            if (call == null || !call.equals(pending.get(call.id()))) throw invalid("MODEL_UNMATCHED_TOOL_RESPONSE");
            String encoded = encode(result);
            if(call.name().equals("understand_turn")) {
                var accepted=json.valueToTree(result);
                intent=ChatToolDefinitions.acceptedIntent(accepted);
                needAccepted=accepted.path("accepted").asBoolean(false)&&accepted.has("state");
            }
            history.addObject().put("role", "tool").put("tool_call_id", call.id()).put("content", encoded);
            pending.remove(call.id());
        }
        @Override public int remainingGenerations() { return MAX_GENERATIONS - generations; }
        @Override public ChatGeneration lastGeneration() { return generation; }
        @Override public Map<String,Integer> lastUsage() {
            Map<String,Integer> result = new LinkedHashMap<>();
            putCounter(result, "promptTokens", generation.usage().inputTokens());
            putCounter(result, "outputTokens", generation.usage().outputTokens());
            putCounter(result, "totalTokens", generation.usage().totalTokens());
            return Map.copyOf(result);
        }
        @Override public long inputTokenEstimate(List<String> allowed) {
            return reservationEstimate(encode(request(allowed)).getBytes(StandardCharsets.UTF_8).length);
        }
        @Override public void close() {
            closed = true;
            CompletableFuture<?> current = inFlight;
            if (current != null) current.cancel(true);
            activeTurns.remove(this);
        }
        private ObjectNode request(List<String> allowed) {
            if (allowed == null || allowed.isEmpty() || new HashSet<>(allowed).size() != allowed.size())
                throw invalid("MODEL_INVALID_ALLOWED_TOOLS");
            ObjectNode body = json.createObjectNode().put("model", profile.model()).put("stream", false);
            body.put(profile.provider().equals("groq") ? "max_completion_tokens" : "max_tokens", profile.maxOutputTokens());
            ArrayNode messages = history.deepCopy();
            if(needAccepted&&!allowed.equals(List.of("understand_turn"))) {
                var initial=json.createObjectNode();
                try {initial=(ObjectNode)json.readTree(messages.get(1).path("content").asText());}
                catch(Exception invalid){throw invalid("MODEL_INVALID_INITIAL_CONTEXT");}
                // The accepted native tool response owns the new need. Keep opaque assistant/tool parts intact.
                initial.remove(List.of("supportedTypes","catalogFacets","currentMessageSources","state","stateSemantics","understoodByServer","presentationMode"));
                ((ObjectNode)messages.get(1)).put("content",encode(initial));
            }
            ((ObjectNode)messages.get(0)).put("content",ChatPolicy.forFunctions(allowed,intent));
            // Keep phase instructions explicit without changing the native assistant/tool history.
            String instruction = "Call the required tool with schema-valid JSON arguments, not prose/wrappers. Omit nulls; preserve types.";
            if (allowed.size() == 1) {
                instruction += " The required function is " + allowed.getFirst() + ".";
                if (allowed.getFirst().equals("understand_turn")&&!profile.provider().equals("groq"))instruction+=ChatToolDefinitions.UNDERSTAND_GUIDANCE;
                if (allowed.getFirst().equals("understand_turn")&&profile.provider().equals("groq"))
                    instruction+=" Every source must be exactly {sourceId:<currentMessageSources ID>}; no quotedText/start/end fields.";
                if (AiSchemas.TOOLS.get(allowed.getFirst()) == Void.class)
                    instruction += " This function has no parameters: its arguments must be exactly {}.";
            }
            messages.addObject().put("role", "system").put("content", instruction);
            body.set("messages", messages);
            ArrayNode tools = body.putArray("tools");
            for (String name : allowed) {
                if (!AiSchemas.TOOLS.containsKey(name)) throw invalid("MODEL_INVALID_ALLOWED_TOOLS");
                ObjectNode function = tools.addObject().put("type", "function").putObject("function");
                function.put("name", name).put("description", ChatToolDefinitions.description(name));
                function.set("parameters", json.valueToTree(ChatToolDefinitions.parameters(name,intent,profile.provider())));
            }
            if (allowed.size() == 1) body.putObject("tool_choice").put("type", "function")
                    .putObject("function").put("name", allowed.getFirst());
            else body.put("tool_choice", "required");
            if (profile.reasoningEffort() != null && !profile.reasoningEffort().isBlank())
                body.put("reasoning_effort", profile.reasoningEffort());
            if (profile.provider().equals("openrouter")) {
                if(profile.reasoningEnabled()!=null)body.putObject("reasoning").put("enabled",ChatToolDefinitions.reasoningForPhase(profile.reasoningEnabled(),allowed,intent));
                ObjectNode provider = body.putObject("provider").put("require_parameters", true).put("allow_fallbacks", false);
                provider.putObject("max_price").put("prompt", 0).put("completion", 0).put("request", 0);
            }
            return body;
        }
        private HttpResponse<byte[]> send(HttpRequest request, Duration timeout) {
            CompletableFuture<HttpResponse<byte[]>> future = client.sendAsync(request, ignored -> new LimitedBodySubscriber());
            inFlight = future;
            long requestDeadline = System.nanoTime() + timeout.toNanos();
            try {
                while (true) {
                    check();
                    long left = Math.min(deadline, requestDeadline) - System.nanoTime();
                    if (left <= 0) throw new ChatProviderException(0, ChatProviderException.Category.TIMEOUT, null);
                    try { return future.get(Math.min(left, TimeUnit.MILLISECONDS.toNanos(100)), TimeUnit.NANOSECONDS); }
                    catch (TimeoutException polling) { /* check cancellation before the next bounded wait */ }
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new CancellationException();
            } catch (ExecutionException failed) {
                if (failed.getCause() instanceof ResponseTooLarge)
                    throw invalid("MODEL_RESPONSE_TOO_LARGE");
                if (failed.getCause() instanceof HttpTimeoutException)
                    throw new ChatProviderException(0, ChatProviderException.Category.TIMEOUT, null);
                throw new ChatProviderException(0, ChatProviderException.Category.UNAVAILABLE, null);
            } finally { future.cancel(true); inFlight = null; }
        }
        private void check() {
            if (closed || modelClosed.get() || cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) throw new CancellationException();
            if (System.nanoTime() >= deadline) throw new ChatProviderException(0, ChatProviderException.Category.TIMEOUT, null);
        }
    }
    private boolean matchesModel(String served) {
        if (served == null) return false;
        if (profile.model().equals(served)) return true;
        // OpenRouter sometimes reports the canonical model without the free route suffix.
        return profile.provider().equals("openrouter") && profile.model().endsWith(":free")
                && profile.model().substring(0, profile.model().length() - 5).equals(served);
    }
    private static HttpClient ownedClient(ChatProviderProfile profile) {
        if (!profile.provider().equals("groq") && !profile.provider().equals("openrouter"))
            throw new IllegalArgumentException("Provider does not use the OpenAI chat protocol");
        return HttpClient.newBuilder().connectTimeout(profile.timeout()).followRedirects(HttpClient.Redirect.NEVER).build();
    }
    private ChatGeneration.Usage usage(JsonNode usage) {
        return new ChatGeneration.Usage(counter(usage, "prompt_tokens"), counter(usage, "completion_tokens"),
                counter(usage.path("completion_tokens_details"), "reasoning_tokens"),
                counter(usage.path("prompt_tokens_details"), "cached_tokens"), counter(usage, "total_tokens"));
    }
    private Long counter(JsonNode node, String key) {
        JsonNode value = node.path(key);
        return value.isIntegralNumber() && value.canConvertToLong() && value.longValue() >= 0 ? value.longValue() : null;
    }
    private static void putCounter(Map<String,Integer> target, String key, Long value) {
        if (value != null && value <= Integer.MAX_VALUE) target.put(key, value.intValue());
    }
    /** Approximate reservation only; provider token usage remains authoritative. */
    private static long reservationEstimate(int utf8Bytes) { return (utf8Bytes + 2L) / 3L + 128; }
    private static String safeToken(String value) {
        return value != null && value.length() <= 256 && value.matches("[A-Za-z0-9._:/-]+") ? value : null;
    }
    private static final class ResponseTooLarge extends RuntimeException {}
    private static final class LimitedBodySubscriber implements HttpResponse.BodySubscriber<byte[]> {
        private final CompletableFuture<byte[]> body = new CompletableFuture<>();
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private Flow.Subscription subscription;
        @Override public CompletionStage<byte[]> getBody() { return body; }
        @Override public void onSubscribe(Flow.Subscription value) {
            if (subscription != null) { value.cancel(); return; }
            subscription = value;
            value.request(1);
        }
        @Override public void onNext(List<ByteBuffer> buffers) {
            long count = bytes.size();
            for (ByteBuffer buffer : buffers) count += buffer.remaining();
            if (count > MAX_RESPONSE_BYTES) {
                subscription.cancel();
                body.completeExceptionally(new ResponseTooLarge());
                return;
            }
            for (ByteBuffer buffer : buffers) {
                byte[] chunk = new byte[buffer.remaining()];
                buffer.get(chunk);
                bytes.writeBytes(chunk);
            }
            subscription.request(1);
        }
        @Override public void onError(Throwable error) { body.completeExceptionally(error); }
        @Override public void onComplete() { body.complete(bytes.toByteArray()); }
    }
    private String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch (Exception error) { throw invalid("MODEL_INVALID_JSON"); }
    }
    private static RuntimeException invalid(String diagnostic) { return AiChatTypes.invalid(diagnostic); }
}
