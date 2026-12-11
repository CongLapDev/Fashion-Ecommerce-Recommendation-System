package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.Flow;
import java.util.function.BooleanSupplier;

/** Fail-closed account attestation and public free-endpoint eligibility checks. */
public final class ChatFreeOnlyPolicy implements AutoCloseable {
    @FunctionalInterface public interface PricingCheck {
        void verify(String model, BooleanSupplier cancelled, long deadlineNanos);
    }
    private static final Map<String,String> ORIGINS = Map.of(
            "gemini","https://generativelanguage.googleapis.com/v1beta",
            "groq","https://api.groq.com/openai/v1", "openrouter","https://openrouter.ai/api/v1");
    private static final Map<String,Set<String>> MODELS = Map.of(
            "gemini",Set.of("gemini-3.5-flash-lite","gemini-3.5-flash"),
            "groq",Set.of("openai/gpt-oss-120b","openai/gpt-oss-20b","qwen/qwen3.8-27b"),
            "openrouter",Set.of("nvidia/nemotron-3.5-lightning:free","nvidia/nemotron-3.5-super-vl:free","google/gemma-4-31b-it:free"));
    private final ChatProviderProfile profile;
    private final boolean freeOnly, confirmed;
    private final LocalDate verifiedOn;
    private final Clock clock;
    private final PricingCheck pricing;
    private Instant pricingVerifiedAt;

    public ChatFreeOnlyPolicy(ObjectMapper json, ChatProviderProfile profile, boolean freeOnly,
                              boolean freePlanConfirmed, LocalDate verifiedOn, Clock clock) {
        this(json,profile,freeOnly,freePlanConfirmed,verifiedOn,clock,defaultPricing(json,profile));
    }

    private static PricingCheck defaultPricing(ObjectMapper json,ChatProviderProfile profile) {
        if(!profile.provider().equals("openrouter"))return (model,cancelled,deadline)->{};
        return new PublicPricingCheck(json,
                HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(3)).build(),
                URI.create("https://openrouter.ai/api/v1/models/"),true);
    }

    @Override public void close() {
        if(pricing instanceof AutoCloseable closeable) {
            try {closeable.close();}catch(Exception failure){throw configuration();}
        }
    }
    public ChatFreeOnlyPolicy(ObjectMapper json, ChatProviderProfile profile, boolean freeOnly,
                              boolean freePlanConfirmed, LocalDate verifiedOn, Clock clock, PricingCheck pricing) {
        Objects.requireNonNull(json); this.profile=Objects.requireNonNull(profile);this.freeOnly=freeOnly;
        this.confirmed=freePlanConfirmed;this.verifiedOn=verifiedOn;this.clock=Objects.requireNonNull(clock);
        this.pricing=Objects.requireNonNull(pricing);
    }

    public synchronized void verify(BooleanSupplier cancelled,long deadlineNanos) {
        check(cancelled,deadlineNanos);
        verifyConfiguration();
        if (profile.provider().equals("openrouter")) {
            Instant now=clock.instant();
            if (pricingVerifiedAt==null || now.isBefore(pricingVerifiedAt) || !now.isBefore(pricingVerifiedAt.plus(Duration.ofMinutes(5)))) {
                pricing.verify(profile.model(),cancelled,deadlineNanos);
                check(cancelled,deadlineNanos);
                pricingVerifiedAt=clock.instant();
            }
        }
    }

    void verifyConfiguration() {
        LocalDate today=LocalDate.now(clock);
        if (!freeOnly || !confirmed || verifiedOn==null || verifiedOn.isAfter(today) || verifiedOn.isBefore(today.minusDays(7))
                || profile.apiKey()==null || profile.apiKey().isBlank()
                || !Objects.equals(ORIGINS.get(profile.provider()),profile.baseUrl().toString())
                || !MODELS.getOrDefault(profile.provider(),Set.of()).contains(profile.model())) throw configuration();
    }

    static void validateEndpointMetadata(JsonNode root) {
        validateEndpointMetadata(root,null);
    }

    static void validateEndpointMetadata(JsonNode root,String requestedFreeModel) {
        var endpoints=root==null?null:root.path("data").path("endpoints");
        if (endpoints==null || !endpoints.isArray() || endpoints.isEmpty()) throw configuration();
        for(var endpoint:endpoints) {
            var parameters=endpoint.path("supported_parameters");
            if (!parameters.isArray()) continue;
            var supported=new HashSet<String>();parameters.forEach(p->{if(p.isTextual())supported.add(p.textValue());});
            var price=endpoint.path("pricing");
            var choices=endpoint.path("supports_tool_choice");
            if(supported.containsAll(Set.of("tools","tool_choice")) && zero(price.get("prompt"))
                    && zero(price.get("completion")) && freeRequestPrice(root,price,requestedFreeModel)
                    && choices.path("required").isBoolean() && choices.path("required").booleanValue()
                    && choices.path("function").isBoolean() && choices.path("function").booleanValue()) return;
        }
        throw configuration();
    }
    private static boolean freeRequestPrice(JsonNode root,JsonNode price,String model) {
        if(price.has("request"))return zero(price.get("request"));
        // Official :free catalog variants are zero-cost. Require the exact live catalog identity,
        // not a guessed suffix or a missing fee on a standard model. max_price.request=0 stays on the wire.
        // https://openrouter.ai/docs/guides/routing/model-variants/free
        if(model==null||!model.endsWith(":free")||!MODELS.get("openrouter").contains(model)
                ||!model.equals(root.path("data").path("id").asText()))return false;
        if(price.has("overrides")&&(!price.path("overrides").isArray()||!price.path("overrides").isEmpty()))return false;
        for(String field:List.of("internal_reasoning","input_cache_read","input_cache_write","image","web_search"))
            if(price.has(field)&&!zero(price.get(field)))return false;
        return true;
    }
    private static boolean zero(JsonNode value) {
        if(value==null || !(value.isTextual()||value.isNumber())) return false;
        String text=value.asText();if(text.isBlank()||text.length()>64)return false;
        try{return new java.math.BigDecimal(text).signum()==0;}catch(NumberFormatException invalid){return false;}
    }
    private static ChatProviderException configuration() {
        return new ChatProviderException(503,ChatProviderException.Category.CONFIGURATION,null);
    }
    private static ChatProviderException timeout() {
        return new ChatProviderException(408,ChatProviderException.Category.TIMEOUT,null);
    }
    private static void check(BooleanSupplier cancelled,long deadline) {
        if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new CancellationException();
        if(System.nanoTime()>=deadline)throw timeout();
    }

    static final class PublicPricingCheck implements PricingCheck,AutoCloseable {
        private final ObjectMapper json;
        private final HttpClient http;
        private final URI base;
        private final boolean ownsClient;
        PublicPricingCheck(ObjectMapper json,HttpClient http,URI metadataBase) {
            this(json,http,metadataBase,false);
        }
        private PublicPricingCheck(ObjectMapper json,HttpClient http,URI metadataBase,boolean ownsClient) {
            if(http.followRedirects()!=HttpClient.Redirect.NEVER)throw configuration();
            this.json=json;this.http=http;this.base=metadataBase;this.ownsClient=ownsClient;
        }
        @Override public void close(){if(ownsClient)http.close();}
        public void verify(String model,BooleanSupplier cancelled,long deadlineNanos) {
            check(cancelled,deadlineNanos);
            long deadline=Math.min(deadlineNanos,System.nanoTime()+TimeUnit.SECONDS.toNanos(3));
            var uri=URI.create(base.toString()+model+"/endpoints");
            var request=HttpRequest.newBuilder(uri).timeout(Duration.ofNanos(Math.max(1,deadline-System.nanoTime())))
                    .header("Accept","application/json").GET().build();
            var pending=http.sendAsync(request,ignored->new BoundedBody());
            try {
                HttpResponse<byte[]> response;
                while(true) {
                    check(cancelled,deadline);
                    try {response=pending.get(Math.max(1,Math.min(100,TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime()))),TimeUnit.MILLISECONDS);break;}
                    catch(TimeoutException waiting){ /* Recheck cancellation and the total deadline. */ }
                }
                if(response.statusCode()>=500||response.statusCode()==429)
                    throw ChatProviderException.fromHttp("openrouter",response.statusCode(),response.headers(),null);
                if(response.statusCode()!=200)throw configuration();
                validateEndpointMetadata(json.readTree(response.body()),model);
            } catch(InterruptedException interrupted) {
                Thread.currentThread().interrupt();throw new CancellationException();
            } catch(CancellationException cancelledRequest) {throw cancelledRequest;}
            catch(ChatProviderException failure){throw failure;}
            catch(ExecutionException failure) {
                if(failure.getCause() instanceof ChatProviderException provider)throw provider;
                if(failure.getCause() instanceof HttpTimeoutException)throw timeout();
                throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);
            }
            catch(Exception invalid) {throw configuration();}
            finally {pending.cancel(true);}
        }
    }
    private static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final CompletableFuture<byte[]> result=new CompletableFuture<>();
        private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        private Flow.Subscription subscription;
        public CompletionStage<byte[]> getBody(){return result;}
        public void onSubscribe(Flow.Subscription incoming){subscription=incoming;incoming.request(1);}
        public void onNext(List<ByteBuffer> buffers) {
            for(var buffer:buffers) {
                if(buffer.remaining()>262144-bytes.size()){subscription.cancel();result.completeExceptionally(configuration());return;}
                var data=new byte[buffer.remaining()];buffer.get(data);bytes.writeBytes(data);
            }
            subscription.request(1);
        }
        public void onError(Throwable failure){result.completeExceptionally(failure);}
        public void onComplete(){result.complete(bytes.toByteArray());}
    }
}
