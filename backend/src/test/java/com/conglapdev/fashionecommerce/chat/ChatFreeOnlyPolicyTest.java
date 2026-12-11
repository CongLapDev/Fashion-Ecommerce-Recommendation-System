package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;

class ChatFreeOnlyPolicyTest {
    private final ObjectMapper json=new ObjectMapper();
    private final Clock clock=Clock.fixed(Instant.parse("2026-12-08T05:00:00Z"),ZoneOffset.UTC);
    private final LocalDate today=LocalDate.now(clock);
    private long deadline(){return System.nanoTime()+10_000_000_000L;}
    @Test void absentRequestFeeNeedsExactDocumentedFreeVariantEvidence() throws Exception {
        String model="nvidia/nemotron-3.5-super-vl:free";
        var root=json.readTree("{\"data\":{\"id\":\""+model+"\",\"endpoints\":[{\"pricing\":{\"prompt\":\"0\",\"completion\":\"0\"},\"supported_parameters\":[\"tools\",\"tool_choice\"],\"supports_tool_choice\":{\"required\":true,\"function\":true}}]}}");
        assertThatCode(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root,model)).doesNotThrowAnyException();
        assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root)).isInstanceOf(ChatProviderException.class);
        assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root,"nvidia/nemotron-3.5-lightning:free")).isInstanceOf(ChatProviderException.class);
        assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root,"nvidia/nemotron-3.5-super-vl")).isInstanceOf(ChatProviderException.class);
        var price=(com.fasterxml.jackson.databind.node.ObjectNode)root.path("data").path("endpoints").get(0).path("pricing");
        price.put("request","0.01");
        assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root,model)).isInstanceOf(ChatProviderException.class);
        price.putNull("request");
        assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root,model)).isInstanceOf(ChatProviderException.class);
        price.remove("request");price.put("internal_reasoning","0.01");
        assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root,model)).isInstanceOf(ChatProviderException.class);
    }
    private ChatProviderProfile profile(String provider,String base,String model) {
        return new ChatProviderProfile(provider,URI.create(base),"test-only-placeholder",model,4096,Duration.ofSeconds(18),32000,"");
    }
    private ChatProviderProfile groq(){return profile("groq","https://api.groq.com/openai/v1","openai/gpt-oss-120b");}
    private ChatProviderProfile router(){return profile("openrouter","https://openrouter.ai/api/v1","nvidia/nemotron-3.5-lightning:free");}
    private ChatFreeOnlyPolicy policy(ChatProviderProfile profile,boolean only,boolean confirmed,LocalDate date) {
        return new ChatFreeOnlyPolicy(json,profile,only,confirmed,date,clock,(model,cancelled,deadline)->{});
    }
    private void rejected(ChatFreeOnlyPolicy policy) {
        assertThatThrownBy(()->policy.verify(()->false,deadline())).isInstanceOfSatisfying(ChatProviderException.class,
                failure->assertThat(failure.category()).isEqualTo(ChatProviderException.Category.CONFIGURATION));
    }
    @Test void expiredDeadlineIsATimeoutRatherThanAnEligibilityFailure() {
        assertThatThrownBy(()->policy(groq(),true,true,today).verify(()->false,System.nanoTime()-1))
                .isInstanceOfSatisfying(ChatProviderException.class,error->assertThat(error.category()).isEqualTo(ChatProviderException.Category.TIMEOUT));
    }

    @Test void metadataServiceFailureIsNotMisreportedAsInvalidFreePlan() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/v1/models/",exchange->{exchange.sendResponseHeaders(503,-1);exchange.close();});server.start();
        try {
            assertThatThrownBy(()->checker(server).verify(router().model(),()->false,deadline()))
                    .isInstanceOfSatisfying(ChatProviderException.class,error->assertThat(error.category()).isEqualTo(ChatProviderException.Category.UNAVAILABLE));
        } finally {server.stop(0);}
    }
    @Test void allAccountAttestationsAreExplicitAndRequired() {
        rejected(policy(groq(),false,true,today));
        rejected(policy(groq(),true,false,today));
        rejected(policy(groq(),true,true,null));
        rejected(policy(groq(),true,true,today.plusDays(1)));
        rejected(policy(groq(),true,true,today.minusDays(8)));
        assertThatCode(()->policy(groq(),true,true,today.minusDays(7)).verify(()->false,deadline())).doesNotThrowAnyException();
    }
    @Test void exactOfficialBaseAndAllowlistedModelAreRequired() {
        for(String base:new String[]{"https://api.groq.com/openai/v1/","https://api.groq.com:443/openai/v1","https://api.groq.com.attacker.test/openai/v1","http://localhost:1234/openai/v1"})
            rejected(policy(profile("groq",base,"openai/gpt-oss-120b"),true,true,today));
        rejected(policy(profile("groq","https://api.groq.com/openai/v1","paid-or-unknown-model"),true,true,today));
        rejected(policy(profile("openrouter","https://openrouter.ai/api/v1","nvidia/nemotron-3.5-lightning"),true,true,today));
    }
    @Test void allThreeProvidersRequireAttestationButOnlyRouterUsesPublicPricing() {
        var checks=new AtomicInteger();
        for(var profile:new ChatProviderProfile[]{groq(),profile("gemini","https://generativelanguage.googleapis.com/v1beta","gemini-3.5-flash-lite"),router()}) {
            var policy=new ChatFreeOnlyPolicy(json,profile,true,true,today,clock,(model,cancelled,deadline)->checks.incrementAndGet());
            policy.verify(()->false,deadline());
        }
        assertThat(checks).hasValue(1);
    }
    @Test void providerDescriptorsRejectBlankCredentials() {
        assertThatThrownBy(()->new ChatProviderProfile("groq",URI.create("https://api.groq.com/openai/v1")," ","openai/gpt-oss-120b",4096,Duration.ofSeconds(18),32000,""))
                .isInstanceOf(IllegalArgumentException.class);
        var unconfiguredGemini=new ChatProviderProfile("gemini",URI.create("https://generativelanguage.googleapis.com/v1beta")," ","gemini-3.5-flash-lite",4096,Duration.ofSeconds(18),32000,"");
        rejected(policy(unconfiguredGemini,true,true,today));
    }
    @Test void publicPricingIsLazyCachedAtMostFiveMinutesAndRechecksDate() {
        var time=new AtomicReference<>(clock.instant());
        Clock moving=new Clock(){public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId zone){return this;}public Instant instant(){return time.get();}};
        var checks=new AtomicInteger();
        var policy=new ChatFreeOnlyPolicy(json,router(),true,true,today,moving,(model,cancelled,deadline)->checks.incrementAndGet());
        assertThat(checks).hasValue(0);
        policy.verify(()->false,deadline());policy.verify(()->false,deadline());assertThat(checks).hasValue(1);
        time.set(time.get().plusSeconds(299));policy.verify(()->false,deadline());assertThat(checks).hasValue(1);
        time.set(time.get().plusSeconds(1));policy.verify(()->false,deadline());assertThat(checks).hasValue(2);
        time.set(time.get().plus(Duration.ofDays(8)));rejected(policy);assertThat(checks).hasValue(2);
    }
    @Test void failedPricingCheckIsNeverCached() {
        var checks=new AtomicInteger();
        var policy=new ChatFreeOnlyPolicy(json,router(),true,true,today,clock,(model,cancelled,deadline)->{
            checks.incrementAndGet();throw new ChatProviderException(503,ChatProviderException.Category.CONFIGURATION,null);
        });
        rejected(policy);rejected(policy);assertThat(checks).hasValue(2);
    }
    @Test void cancellationAndExpiredDeadlinePreventPricingReadsEvenWhenCached() {
        var checks=new AtomicInteger();
        var policy=new ChatFreeOnlyPolicy(json,router(),true,true,today,clock,(model,cancelled,deadline)->checks.incrementAndGet());
        policy.verify(()->false,deadline());
        assertThatThrownBy(()->policy.verify(()->true,deadline())).isInstanceOf(CancellationException.class);
        assertThatThrownBy(()->policy.verify(()->false,System.nanoTime()-1)).isInstanceOf(ChatProviderException.class);
        assertThat(checks).hasValue(1);
    }
    @Test void endpointMustDeclareAllThreeZeroPricesAndBothToolParameters() throws Exception {
        assertThatCode(()->ChatFreeOnlyPolicy.validateEndpointMetadata(json.readTree(metadata("0","0","0","[\"tools\",\"tool_choice\"]")))).doesNotThrowAnyException();
        for(String body:new String[]{"{}","{\"data\":{\"endpoints\":[]}}",metadata("0.001","0","0","[\"tools\",\"tool_choice\"]"),
                metadata("0","unknown","0","[\"tools\",\"tool_choice\"]"),metadata("0","0","0","[\"tools\"]"),
                "{\"data\":{\"endpoints\":[{\"pricing\":{\"prompt\":\"0\",\"completion\":\"0\"},\"supported_parameters\":[\"tools\",\"tool_choice\"]}]}}"}) {
            var parsed=json.readTree(body);
            assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(parsed)).isInstanceOf(ChatProviderException.class);
        }
    }
    @Test void oneEligibleEndpointIsSufficientAndNumericZeroIsAccepted() throws Exception {
        var root=json.readTree(metadata("1","0","0","[\"tools\",\"tool_choice\"]"));
        var eligible=json.readTree("{\"pricing\":{\"prompt\":0,\"completion\":0.0,\"request\":0},\"supported_parameters\":[\"tools\",\"tool_choice\"],\"supports_tool_choice\":{\"required\":true,\"function\":true}}");
        ((com.fasterxml.jackson.databind.node.ArrayNode)root.path("data").path("endpoints")).add(eligible);
        assertThatCode(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root)).doesNotThrowAnyException();
    }
    @Test void requiredAndNamedFunctionToolChoiceMustBeExplicitlySupported() throws Exception {
        for(String field:new String[]{"required","function"}) {
            var root=json.readTree(metadata("0","0","0","[\"tools\",\"tool_choice\"]"));
            var choices=(com.fasterxml.jackson.databind.node.ObjectNode)root.path("data").path("endpoints").get(0).path("supports_tool_choice");
            choices.put(field,false);
            assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root)).isInstanceOf(ChatProviderException.class);
            choices.put(field,"true");
            assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root)).isInstanceOf(ChatProviderException.class);
            choices.remove(field);
            assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root)).isInstanceOf(ChatProviderException.class);
        }
        var root=json.readTree(metadata("0","0","0","[\"tools\",\"tool_choice\"]"));
        ((com.fasterxml.jackson.databind.node.ObjectNode)root.path("data").path("endpoints").get(0)).remove("supports_tool_choice");
        assertThatThrownBy(()->ChatFreeOnlyPolicy.validateEndpointMetadata(root)).isInstanceOf(ChatProviderException.class);
    }
    @Test void expiredSuccessCannotBeReusedWhenPricingRefreshFails() {
        var time=new AtomicReference<>(clock.instant());
        Clock moving=new Clock(){public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId zone){return this;}public Instant instant(){return time.get();}};
        var checks=new AtomicInteger();
        var policy=new ChatFreeOnlyPolicy(json,router(),true,true,today,moving,(model,cancelled,deadline)->{
            if(checks.incrementAndGet()>1)throw new ChatProviderException(503,ChatProviderException.Category.CONFIGURATION,null);
        });
        policy.verify(()->false,deadline());time.set(time.get().plusSeconds(300));
        rejected(policy);rejected(policy);assertThat(checks).hasValue(3);
    }
    @Test void closingPolicyClosesItsPricingResourceButSharedInjectedHttpClientRemainsOpen() {
        class PricingResource implements ChatFreeOnlyPolicy.PricingCheck,AutoCloseable {
            boolean closed;
            public void verify(String model,java.util.function.BooleanSupplier cancelled,long deadline){}
            public void close(){closed=true;}
        }
        var resource=new PricingResource();
        new ChatFreeOnlyPolicy(json,router(),true,true,today,clock,resource).close();
        assertThat(resource.closed).isTrue();
        var http=org.mockito.Mockito.mock(HttpClient.class);
        org.mockito.Mockito.when(http.followRedirects()).thenReturn(HttpClient.Redirect.NEVER);
        var checker=new ChatFreeOnlyPolicy.PublicPricingCheck(json,http,URI.create("http://127.0.0.1/models/"));
        new ChatFreeOnlyPolicy(json,router(),true,true,today,clock,checker).close();
        org.mockito.Mockito.verify(http,org.mockito.Mockito.never()).close();
    }
    @Test void publicMetadataGetUsesExactModelPathAndNoAuthorization() throws Exception {
        var path=new AtomicReference<String>();var authorization=new AtomicReference<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/v1/models/",exchange->{
            path.set(exchange.getRequestURI().getPath());authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes=metadata("0","0","0","[\"tools\",\"tool_choice\"]").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            checker(server).verify(router().model(),()->false,deadline());
            assertThat(path.get()).isEqualTo("/api/v1/models/nvidia/nemotron-3.5-lightning:free/endpoints");
            assertThat(authorization.get()).isNull();
        } finally {server.stop(0);}
    }
    @Test void redirectIsRejectedInsteadOfFollowingAnAlternatePricingHost() throws Exception {
        var followed=new AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/v1/models/",exchange->{exchange.getResponseHeaders().set("Location","/redirected");exchange.sendResponseHeaders(302,-1);exchange.close();});
        server.createContext("/redirected",exchange->{followed.incrementAndGet();exchange.sendResponseHeaders(200,-1);exchange.close();});server.start();
        try {assertThatThrownBy(()->checker(server).verify(router().model(),()->false,deadline())).isInstanceOf(ChatProviderException.class);assertThat(followed).hasValue(0);}
        finally {server.stop(0);}
    }
    @Test void oversizedPublicBodyIsRejected() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/v1/models/",exchange->{
            byte[] body=new byte[262145];exchange.sendResponseHeaders(200,body.length);
            try{exchange.getResponseBody().write(body);}catch(java.io.IOException cancelled){}finally{exchange.close();}
        });server.start();
        try {assertThatThrownBy(()->checker(server).verify(router().model(),()->false,deadline())).isInstanceOf(ChatProviderException.class);}
        finally {server.stop(0);}
    }
    private ChatFreeOnlyPolicy.PublicPricingCheck checker(HttpServer server) {
        return new ChatFreeOnlyPolicy.PublicPricingCheck(json,HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build(),
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/api/v1/models/"));
    }
    private String metadata(String prompt,String completion,String request,String parameters) {
        return "{\"data\":{\"endpoints\":[{\"pricing\":{\"prompt\":\""+prompt+"\",\"completion\":\""+completion+"\",\"request\":\""+request+"\"},\"supported_parameters\":"+parameters+",\"supports_tool_choice\":{\"required\":true,\"function\":true}}]}}";
    }
}
