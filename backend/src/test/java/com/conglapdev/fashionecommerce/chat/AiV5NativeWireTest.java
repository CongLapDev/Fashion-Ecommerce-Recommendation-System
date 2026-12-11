package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;

class AiV5NativeWireTest {
    @Test void closedNativeTurnCannotBeUsedAgain() {
        var client=Client.builder().apiKey("fixture-not-a-key").build();
        try(var model=new GeminiChatModel(new ObjectMapper(),"gemini-3.5-flash-lite",client)) {
            var turn=model.open(Map.of(),()->false,System.nanoTime()+20_000_000_000L);turn.close();
            assertThatThrownBy(()->turn.next(List.of("understand_turn"))).isInstanceOf(java.util.concurrent.CancellationException.class);
            assertThatThrownBy(()->turn.respond(new ChatModel.Call("old","understand_turn",new ObjectMapper().createObjectNode()),Map.of()))
                    .isInstanceOf(java.util.concurrent.CancellationException.class);
        }
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"MALFORMED_FUNCTION_CALL","MAX_TOKENS","STOP"})
    void missingFunctionCallRetainsSafeProviderFinishReason(String reason)throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{
            exchange.getRequestBody().readAllBytes();
            byte[] data=("{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"fixture text\"}]},\"finishReason\":\""+reason+"\"}]}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,data.length);exchange.getResponseBody().write(data);exchange.close();
        });server.start();
        var client=Client.builder().apiKey("fixture-not-a-key").httpOptions(HttpOptions.builder().baseUrl("http://127.0.0.1:"+server.getAddress().getPort()).apiVersion("v1beta").build()).build();
        var model=new GeminiChatModel(new ObjectMapper(),"gemini-3.5-flash-lite",client);
        try(var turn=model.open(Map.of(),()->false,System.nanoTime()+20_000_000_000L)) {
            assertThatThrownBy(()->turn.next(List.of("understand_turn"))).satisfies(error->{
                assertThat(ChatFailure.code(error)).isEqualTo("CHAT_INVALID_RESPONSE");
                assertThat(ChatFailure.diagnostic(error)).contains(reason);
            });
        } finally {model.close();server.stop(0);}
    }
    @Test void parallelFunctionResponsesShareOneUserContentAndPreserveBothCallIds()throws Exception {
        var json=new ObjectMapper();var bodies=new ArrayList<String>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{
            bodies.add(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            var parts=bodies.size()==1?List.of(Map.of("functionCall",Map.of("id","a","name","browse_catalog_overview","args",Map.of()),"thoughtSignature","c2ln"),Map.of("functionCall",Map.of("id","b","name","search_products","args",Map.of()))):List.of(Map.of("functionCall",Map.of("id","c","name","finish_consultation","args",Map.of("selectedChoices",List.of(),"outcome","NEED_CLARIFICATION","nextQuestionCode","NONE"))));
            var data=json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("content",Map.of("role","model","parts",parts),"finishReason","STOP"))));
            exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,data.length);exchange.getResponseBody().write(data);exchange.close();
        });server.start();
        var client=Client.builder().apiKey("fixture-not-a-key").httpOptions(HttpOptions.builder().baseUrl("http://127.0.0.1:"+server.getAddress().getPort()).apiVersion("v1beta").build()).build();
        var model=new GeminiChatModel(json,"gemini-3.5-flash-lite",client);
        try(var turn=model.open(Map.of(),()->false,System.nanoTime()+20_000_000_000L)) {
            var calls=turn.next(List.of("browse_catalog_overview","search_products"));calls.forEach(call->turn.respond(call,Map.of("data",List.of())));turn.next(List.of("finish_consultation"));
            var contents=json.readTree(bodies.get(1)).path("contents");assertThat(contents.size()).isEqualTo(3);
            var responses=contents.get(2).path("parts");assertThat(responses.size()).isEqualTo(2);
            assertThat(responses.get(0).path("functionResponse").path("id").asText()).isEqualTo("a");assertThat(responses.get(1).path("functionResponse").path("id").asText()).isEqualTo("b");
            assertThat(contents.get(1).path("parts").get(0).path("thoughtSignature").asText()).isEqualTo("c2ln");
        }finally{model.close();server.stop(0);}
    }
    @Test void aProvider429DoesNotTriggerHiddenSdkRetries()throws Exception {
        var requests=new java.util.concurrent.atomic.AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{requests.incrementAndGet();exchange.getRequestBody().readAllBytes();var data="{\"error\":{\"code\":429,\"status\":\"RESOURCE_EXHAUSTED\",\"message\":\"fixture quota\"}}".getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(429,data.length);exchange.getResponseBody().write(data);exchange.close();});server.start();
        var client=Client.builder().apiKey("fixture-not-a-key").httpOptions(HttpOptions.builder().baseUrl("http://127.0.0.1:"+server.getAddress().getPort()).apiVersion("v1beta").retryOptions(com.google.genai.types.HttpRetryOptions.builder().attempts(1).build()).build()).build();
        var model=new GeminiChatModel(new ObjectMapper(),"gemini-3.5-flash-lite",client);
        try(var turn=model.open(Map.of(),()->false,System.nanoTime()+20_000_000_000L)) {
            assertThatThrownBy(()->turn.next(List.of("understand_turn"))).satisfies(error->assertThat(ChatFailure.code(error)).isEqualTo("CHAT_PROVIDER_RATE_LIMIT"));assertThat(requests.get()).isEqualTo(1);
        }finally{model.close();server.stop(0);}
    }
    @Test void anExpiredTurnIsATimeoutAndNotAClientDisconnect() {
        var client=Client.builder().apiKey("fixture-not-a-key").build();var model=new GeminiChatModel(new ObjectMapper(),"gemini-3.5-flash-lite",client);
        try(var turn=model.open(Map.of(),()->false,System.nanoTime()-1)) {
            assertThatThrownBy(()->turn.next(List.of("understand_turn"))).satisfies(error->assertThat(ChatFailure.code(error)).isEqualTo("CHAT_TIMEOUT"));
        }finally{model.close();}
    }
    @Test void preservesOriginalPartsSignatureAndCallIdentity()throws Exception{verifyNativeHistory();}
    static void verifyNativeHistory()throws Exception {
        var json=new ObjectMapper();var bodies=new ArrayList<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{
            bodies.add(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            String name=bodies.size()==1?"understand_turn":"search_products";
            String args=name.equals("understand_turn")?"{\"expectedRevision\":0,\"intent\":\"GREETING\",\"operation\":\"NEW_SEARCH\",\"updates\":[],\"negativeConstraints\":[]}":"{}";
            String body="{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"functionCall\":{\"id\":\"native-1\",\"name\":\""+name+"\",\"args\":"+args+"},\"thoughtSignature\":\"c2ln\"},{\"text\":\"opaque internal part\",\"thought\":true}]},\"finishReason\":\"STOP\"}]}";
            byte[] data=body.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,data.length);exchange.getResponseBody().write(data);exchange.close();
        });server.start();
        var client=Client.builder().apiKey("fixture-not-a-key").httpOptions(HttpOptions.builder().baseUrl("http://127.0.0.1:"+server.getAddress().getPort()).apiVersion("v1beta").build()).build();
        var model=new GeminiChatModel(json,"gemini-3.5-flash-lite",client);
        var conversation=java.util.stream.IntStream.range(0,12).mapToObj(n->Map.of("role","assistant","text","history ".repeat(100))).toList();
        try(var turn=model.open(Map.of("message","test","conversation",conversation),()->false,System.nanoTime()+20_000_000_000L)) {
            assertThat(turn.inputTokenEstimate(List.of("understand_turn"))).isPositive();
            var call=turn.next(List.of("understand_turn")).getFirst();turn.respond(call,Map.of("accepted",true));turn.next(List.of("search_products"));
            assertThat(turn.inputTokenEstimate(List.of("finish_consultation"))).isPositive();
            var request=json.readTree(bodies.get(1));
            var firstInput=json.readTree(json.readTree(bodies.getFirst()).path("contents").get(0).path("parts").get(0).path("text").asText());
            assertThat(firstInput.path("conversation")).hasSize(2);
            firstInput.path("conversation").forEach(row->assertThat(row.path("text").asText().length()).isLessThanOrEqualTo(240));
            assertThat(conversation).hasSize(12);
            assertThat(json.readTree(bodies.getFirst()).path("systemInstruction").toString()).contains("exactly ONE understand_turn");
            assertThat(request.path("systemInstruction").toString()).doesNotContain("exactly ONE understand_turn");
            assertThat(json.readTree(bodies.getFirst()).path("generationConfig").path("thinkingConfig").path("thinkingLevel").asText()).isEqualTo("LOW");
            assertThat(request.path("generationConfig").path("thinkingConfig").path("thinkingLevel").asText()).isEqualTo("MEDIUM");
            assertThat(request.path("generationConfig").path("maxOutputTokens").asInt()).isEqualTo(8192);
            assertThat(request.path("generationConfig").hasNonNull("temperature")).isFalse();
            assertThat(request.path("contents").get(1).path("role").asText()).isEqualTo("model");
            assertThat(request.path("contents").get(1).path("parts").size()).isEqualTo(2);
            assertThat(request.path("contents").get(1).path("parts").get(0).path("thoughtSignature").asText()).isEqualTo("c2ln");
            var result=request.path("contents").get(2).path("parts").get(0).path("functionResponse");
            assertThat(result.path("id").asText()).isEqualTo("native-1");assertThat(result.path("name").asText()).isEqualTo("understand_turn");
            assertThat(bodies.get(1)).doesNotContain("googleSearch","toolResults");
        } finally {model.close();server.stop(0);}
    }
}
