package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.catalog.service.ChatCatalogAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

class ChatPayloadBudgetTest {
    @Test void modelProjectionRetainsNeedProfilesAndViewsButOmitsServerAuditAndExclusionLists() {
        var f=new AiV5Fixture();var need=f.need(Map.of("productType",ProductType.TOP,"size","L","maxPrice",new Bound(new java.math.BigDecimal("500000"),true)));
        var old=new State(5,4,need,List.of(),List.of(new View("saved-view",need,List.of(f.rows.get("shirt").productId()))),
                List.of(new Provenance(Field.SIZE,PatchOp.SET,"L",f.source("fixture"))),List.of(f.rows.get("shirt").productId()),"NONE",Intent.SEARCH);
        var captured=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();var stop=new IllegalStateException("captured-before-model");
        ChatModel model=(input,c,d)->{captured.add(json.valueToTree(input));throw stop;};
        var service=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(json),new AiFactGuard(),new AiVerifiedRenderer(),json);
        assertThatThrownBy(()->service.answer(null,f.request(),new ChatContracts.Session(List.of(),List.of(),old),s->{},()->false)).isSameAs(stop);
        var state=captured.getFirst().path("state");
        assertThat(state.has("provenance")).isFalse();assertThat(state.has("shown")).isFalse();
        assertThat(state.path("need").path("size").asText()).isEqualTo("L");
        assertThat(state.path("need").path("maxPrice").path("amount").decimalValue()).isEqualByComparingTo("500000");
        assertThat(state.path("views").get(0).path("id").asText()).isEqualTo("saved-view");
        assertThat(old.provenance()).hasSize(1);assertThat(old.shown()).hasSize(1);
    }
    @Test void recentConversationIsBoundedWithoutChangingAuthoritativeConstraintsOrStoredHistory() {
        var input=json.createObjectNode();input.putObject("state").putObject("need").put("size","L").put("gender","FEMALE");
        var messages=input.putArray("conversation");
        for(int i=0;i<12;i++)messages.addObject().put("role",i%2==0?"user":"assistant").put("text","x".repeat(239)+"😀"+"tail");
        String original=input.toString();var bounded=ChatInputs.boundedContext(input);
        assertThat(input.toString()).isEqualTo(original);assertThat(bounded.path("state")).isEqualTo(input.path("state"));
        assertThat(bounded.path("conversation")).hasSize(2);
        for(var message:bounded.path("conversation")) {
            assertThat(message.path("text").asText()).hasSize(239);assertThat(message.path("truncated").asBoolean()).isTrue();
        }
    }
    @Test void optionalQuestionDefaultsToNoneAndPlannedFirstReadCompletesInTwoGenerations() {
        var f=new AiV5Fixture();var calls=new AtomicInteger();var firstRead=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"TOP","fixture"),f.set(Field.GENDER,"MALE","fixture")),List.of(),null,List.of(),null,List.of(),new Search(List.of("office"),List.of("dam-nu"),null));
        assertThat(patch.questionCode()).isEqualTo("NONE");
        var evidence=f.searched(f.need(Map.of("productType",ProductType.TOP,"gender",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.MALE)));
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn() {
            public List<ChatModel.Call> next(List<String> allowed) {
                int step=calls.incrementAndGet();if(step>2)throw new AssertionError("Planned initial read must save a generation");
                if(step==2)assertThat(allowed).containsExactly("finish_consultation");
                return List.of(new ChatModel.Call("c"+step,step==1?"understand_turn":"finish_consultation",json.valueToTree(step==1?patch:f.response(evidence,"shirt"))));
            }
            public void respond(ChatModel.Call call,Object result){firstRead.add(json.valueToTree(result));}
        };
        var engine=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(json),new AiFactGuard(),new AiVerifiedRenderer(),json);
        var answer=engine.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.result().products()).extracting(v->v.productId()).containsExactly(f.rows.get("shirt").productId());
        assertThat(firstRead).hasSize(1);assertThat(firstRead.getFirst().path("data").path("products")).hasSize(2);
        assertThat(answer.session().aiState().need().gender()).isEqualTo(com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.MALE);
        assertThat(calls).hasValue(2);
    }
    @Test void snapshotCompactionKeepsConstraintsAndArrayPositionsWithoutMutatingState() {
        var root=json.createObjectNode();root.put("revision",0);root.put("enabled",false);root.putNull("unknown");root.putArray("empty");
        root.putObject("need").put("gender","FEMALE").put("size","M").put("maxPrice","500000").putArray("negativeColors").add("white");
        root.putArray("tuple").addNull().add("variant-id");var original=root.toString();
        var compact=ChatInputs.compactSnapshot(root);
        assertThat(root.toString()).isEqualTo(original);assertThat(compact.has("unknown")).isFalse();assertThat(compact.has("empty")).isFalse();
        assertThat(compact.path("need")).isEqualTo(root.path("need"));assertThat(compact.path("revision").asInt(-1)).isZero();
        assertThat(compact.path("enabled").asBoolean(true)).isFalse();assertThat(compact.path("tuple").get(0).isNull()).isTrue();
        assertThat(compact.path("tuple").get(1).asText()).isEqualTo("variant-id");
    }
    @Test void liveLatencyCorpusPreservesExactVietnameseCustomerMessages() throws Exception {
        try(var input=getClass().getResourceAsStream("/chat-v5/latency-regression.json")) {
            var corpus=new ObjectMapper().readTree(Objects.requireNonNull(input));
            assertThat(corpus.get(0).path("turns").get(0).path("message").asText()).isEqualTo("tìm váy cho nữ đi làm");
            assertThat(corpus.get(0).path("turns").get(1).path("message").asText()).isEqualTo("có chân váy không");
            assertThat(corpus.get(0).path("turns").get(2).path("message").asText()).isEqualTo("có bán quần jean nữ không");
        }
    }
    private final ObjectMapper json=new ObjectMapper();
    private Map<String,Object> input() {
        var jdbc=mock(NamedParameterJdbcTemplate.class);when(jdbc.getJdbcTemplate()).thenReturn(mock(JdbcTemplate.class));
        var state=json.valueToTree(State.empty());((com.fasterxml.jackson.databind.node.ObjectNode)state).remove("lastResponse");
        return Map.of("_turnId",UUID.randomUUID(),"message","có chân váy không","state",state,"understoodByServer",false,
                "conversation",List.of(),"supportedTypes",new ChatCatalogAdapter(jdbc).typeOptions(),"presentationMode","GROUNDED_NATURAL_LANGUAGE");
    }

    @Test void groqDefaultBudgetAdmitsRealWireAfterPrimaryRateLimitAndSettlesActualUsage() throws Exception {
        var requests=new AtomicInteger();var captured=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/chat/completions",exchange->{
            var request=json.readTree(exchange.getRequestBody());captured.add(request);requests.incrementAndGet();
            var function=request.path("tool_choice").path("function").path("name").asText();
            Object args=function.equals("understand_turn")?new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE"):
                    function.equals("search_products")?new Search(List.of(),List.of(),null):ChatService.emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,"ASK_NEED");
            var encodedArgs=(com.fasterxml.jackson.databind.node.ObjectNode)json.copy().setSerializationInclusion(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL).valueToTree(args);
            if(function.equals("understand_turn"))encodedArgs.set("catalogQuery",json.valueToTree(Map.of("text","skirt","requiredGroups",List.of(List.of("skirt")),"sourceId",ChatSources.forMessage("fixture").getFirst().sourceId())));
            var properties=request.path("tools").get(0).path("function").path("parameters").path("properties");
            var names=new ArrayList<String>();encodedArgs.fieldNames().forEachRemaining(names::add);names.stream().filter(n->!properties.has(n)).forEach(encodedArgs::remove);
            var body=json.writeValueAsBytes(Map.of("model","openai/gpt-oss-120b","usage",Map.of("prompt_tokens",2500,"completion_tokens",200,"total_tokens",2700),
                    "choices",List.of(Map.of("finish_reason","tool_calls","message",Map.of("role","assistant","tool_calls",List.of(Map.of("id","call-"+requests.get(),"type","function","function",Map.of("name",function,"arguments",encodedArgs.toString()))))))));
            exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);exchange.close();
        });server.start();
        var settings=Map.of("CHAT_PROVIDER","groq","GROQ_API_KEY","fixture-key");
        var profile=ChatProviderConfiguration.profile(settings::get);
        var wire=new ChatProviderProfile("groq",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),"fixture-key",profile.model(),profile.maxOutputTokens(),profile.timeout(),profile.contextLimit(),"");
        var quota=mock(ProviderQuotaGuard.class);when(quota.state(anyString(),anyString())).thenReturn(ProviderQuotaGuard.State.AVAILABLE);
        when(quota.reserve(anyString(),anyString(),any(),anyLong())).thenAnswer(invocation->{
            long estimate=invocation.getArgument(3);assertThat(estimate).isLessThan(8000);
            return mock(ProviderQuotaGuard.Reservation.class);
        });
        var eligibility=new ChatFreeOnlyPolicy(json,profile,true,true,LocalDate.now(ZoneOffset.UTC),Clock.systemUTC());
        var adapter=new OpenAiCompatibleChatModel(json,wire,HttpClient.newHttpClient());
        var guarded=new GuardedChatModel(adapter,profile,eligibility,quota,ChatProviderConfiguration.limits(settings::get),"test",new ChatUsageRecorder(json));
        ChatModel primary=(i,c,d)->{throw new ProviderQuotaGuard.QuotaException(ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofSeconds(1),"PROVIDER_QUOTA_BLOCKED");};
        try(var registry=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",primary,()->ProviderQuotaGuard.State.AVAILABLE),new ChatProviderRegistry.Entry("groq",guarded,guarded::circuitState)))) {
            long deadline=System.nanoTime()+Duration.ofSeconds(10).toNanos();
            String result=registry.execute(UUID.randomUUID(),()->false,deadline,m->{
                try(var turn=m.open(input(),()->false,deadline)) {
                    var call=turn.next(List.of("understand_turn")).getFirst();
                    turn.respond(call,Map.of("accepted",true,"state",Map.of("revision",1,"intent",Intent.SEARCH,"need",Need.empty("SELF"))));
                    var search=turn.next(List.of("search_products")).getFirst();
                    var fixture=new AiV5Fixture();var page=fixture.tools(fixture.need("productType",ProductType.TOP)).search(new Search(List.of(),List.of(),null));
                    turn.respond(search,Map.of("data",page,"appliedNeedRevision",1));
                    turn.next(List.of("finish_consultation"));turn.completed(true);return "received";
                }
            });
            assertThat(result).isEqualTo("received");assertThat(requests).hasValue(3);
            assertThat(captured.getFirst().path("messages").get(0).path("content").asText().length()).isLessThan(ChatPolicy.SYSTEM.length());
            verify(quota,times(3)).complete(any(),eq(2700L));
        } finally {server.stop(0);}
    }

    @Test void compactEvidencePreservesEveryFactVariantPriceAndStockMarker() throws Exception {
        var f=new AiV5Fixture();
        for(int i=0;i<18;i++)f.add("extra-"+i,"ao-so-mi-nam","Áo sơ mi "+i,com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.MALE,"M","Đen",250000,"Cotton");
        var tools=f.tools(f.need("productType",ProductType.TOP));var page=tools.search(new Search(List.of(),List.of(),null));
        assertThat(page.products()).hasSize(3);assertThat(page.nextCursor()).isNotNull();assertThat(page.complete()).isFalse();
        int compactBytes=json.writeValueAsBytes(page).length;
        for(var candidate:page.products()) {
            var encoded=json.valueToTree(candidate);
            assertThat(encoded.path("facts").size()).isEqualTo(candidate.facts().size());
            for(int i=0;i<candidate.facts().size();i++) {
                var row=encoded.path("facts").get(i);var fact=candidate.facts().get(i);
                assertThat(row.get(0).asText()).isEqualTo(fact.id());assertThat(row.get(1).asText()).isEqualTo(fact.variantId().toString());
                assertThat(row.get(2).asText()).isEqualTo(fact.field().name());assertThat(row.get(3).asText()).isEqualTo(fact.value());
            }
            assertThat(encoded.path("stock").asText()).isEqualTo("AVAILABLE_AT_READ");
            assertThat(encoded.path("variants").get(0).get(0).asText()).isEqualTo(candidate.variants().getFirst().variantId().toString());
            assertThat(encoded.path("variants").get(0).get(3).decimalValue()).isEqualByComparingTo(candidate.variants().getFirst().price());
        }
        // Reconstruct the previous 12-item wire shape for the same catalog and page candidates.
        var legacyProducts=new ArrayList<Map<String,Object>>();var cursor=page;
        while(legacyProducts.size()<12) {
            for(var candidate:cursor.products()) {
                var old=new LinkedHashMap<>(candidate.evidence());old.remove("factColumns");old.remove("variantColumns");old.remove("stock");
                old.put("facts",candidate.facts().stream().map(x->Map.of("id",x.id(),"variantId",x.variantId(),"field",x.field(),"value",x.value())).toList());
                old.put("variants",candidate.variants());legacyProducts.add(old);
            }
            if(cursor.nextCursor()==null)break;
            cursor=tools.search(new Search(List.of(),List.of(),cursor.nextCursor()));
        }
        int legacyBytes=json.writeValueAsBytes(Map.of("products",legacyProducts)).length;
        assertThat(compactBytes).isLessThan(legacyBytes/2);
        var detail=tools.details(new Details(List.of(page.products().getFirst().variant().productId()))).getFirst();
        var wire=json.valueToTree(detail);
        assertThat(wire.path("facts").size()).isEqualTo(detail.facts().size());
        assertThat(wire.path("variants").size()).isEqualTo(detail.variants().size());
    }

    @Test void completeEmptySearchAllowsOneFinishForFollowUpWithoutRepeatingTheRead() {
        var f=new AiV5Fixture();var calls=new AtomicInteger();
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){
                int step=calls.incrementAndGet();if(step>3)throw new AssertionError("Empty authoritative search allows only one final consultation");
                if(step==3) {
                    assertThat(allowed).containsExactly("finish_consultation");
                    return List.of(new ChatModel.Call("finish","finish_consultation",json.valueToTree(ChatService.emptyResponse(ChatContracts.Outcome.NO_EXACT_MATCH,"ASK_STYLE"))));
                }
                return List.of(new ChatModel.Call("c"+step,step==1?"understand_turn":"search_products",json.valueToTree(step==1?
                        f.patch(State.empty(),Operation.NEW_SEARCH,f.set(Field.BRAND,"AbsentBrand","fixture")):new Search(List.of("ranking hint"),List.of(),null))));
            }
            public void respond(ChatModel.Call call,Object result){}
        };
        var service=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(json),new AiFactGuard(),new AiVerifiedRenderer(),json);
        var answer=service.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.result().products()).isEmpty();
        assertThat(answer.session().aiState().pendingQuestion()).isEqualTo("ASK_STYLE");
        assertThat(calls).hasValue(3);
    }
}
