package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.catalog.service.ChatCatalogAdapter;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender;
import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

class ChatSeamlessExperienceTest {
    private final AiV5Fixture f=new AiV5Fixture();
    private ChatService service(ChatModel model){return new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);}
    @ParameterizedTest @ValueSource(strings={"Invalid request","Invalid schema function_declarations"})
    void geminiHttp400SwitchesWithinTheSameUserTurnWithoutASecondSubmit(String message)throws Exception {
        var requests=new AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{
            requests.incrementAndGet();exchange.getRequestBody().readAllBytes();
            var data=f.json.writeValueAsBytes(Map.of("error",Map.of("code",400,"status","INVALID_ARGUMENT","message",message)));
            exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(400,data.length);exchange.getResponseBody().write(data);exchange.close();
        });server.start();
        var client=Client.builder().apiKey("fixture-key").httpOptions(HttpOptions.builder().baseUrl("http://127.0.0.1:"+server.getAddress().getPort()).apiVersion("v1beta").build()).build();
        var backupCalls=new AtomicInteger();
        ChatModel backup=(input,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){backupCalls.incrementAndGet();assertThat(allowed).containsExactly("understand_turn");
                return List.of(new ChatModel.Call("size","understand_turn",f.json.valueToTree(new Patch(0,Intent.SIZE_GUIDANCE,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE"))));}
            public void respond(ChatModel.Call call,Object result){}
        };
        try(var models=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",new GeminiChatModel(f.json,"gemini-3.5-flash-lite",client),()->ProviderQuotaGuard.State.AVAILABLE),new ChatProviderRegistry.Entry("groq",backup,()->ProviderQuotaGuard.State.AVAILABLE)))) {
            var answer=service(models).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
            assertThat(answer.result().reply()).contains("đo vòng ngực");assertThat(answer.result().products()).isEmpty();
            assertThat(requests).hasValue(1);assertThat(backupCalls).hasValue(1);
        } finally {server.stop(0);}
    }
    @ParameterizedTest @ValueSource(strings={"API_KEY_INVALID","API key not valid. Please pass a valid API key.","Billing not enabled"})
    void credentialAndBillingRejectionsRemainTerminal(String detail) {
        var failure=ChatProviderException.geminiBadRequest(detail);
        assertThat(failure.providerRequestRejected()).isFalse();assertThat(ChatProviderRegistry.recoverable(failure)).isFalse();
        assertThat(failure.getMessage()).doesNotContain(detail);
    }
    @Test void aKnownSizeStarterNeedsNoProviderAndCannotReuseOldShoppingAsARecommendation() {
        ChatModel forbidden=(i,c,d)->{throw new AssertionError("No quota needed for a known starter");};
        var old=f.state(f.need("productType",ProductType.FOOTWEAR));
        var request=new ChatContracts.Request(UUID.randomUUID(),UUID.randomUUID(),"Hướng dẫn chọn size","SIZE_GUIDE");
        var answer=service(forbidden).answer(null,request,new ChatContracts.Session(List.of(),List.of(),old),s->{},()->false);
        assertThat(answer.result().reply()).contains("đo vòng ngực");assertThat(answer.result().products()).isEmpty();
        assertThat(answer.session().aiState().lastIntent()).isEqualTo(Intent.SIZE_GUIDANCE);
    }
    @Test void sizeAdviceAfterAnOldFootwearSearchCannotDegradeIntoShoes() {
        var old=f.state(f.need("productType",ProductType.FOOTWEAR));
        var patch=new Patch(0,Intent.ADVICE,Operation.REFINE,null,List.of(f.set(Field.ASKED_ATTRIBUTE,"SIZE_CHART","fixture")),List.of(),null,List.of(),"NONE");
        var steps=new AtomicInteger();
        ChatModel broken=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){if(steps.incrementAndGet()==1)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(patch)));throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);}
            public void respond(ChatModel.Call call,Object result){}
        };
        var answer=service(broken).answer(null,f.request(),new ChatContracts.Session(List.of(),List.of(),old),s->{},()->false);
        assertThat(answer.degraded()).isTrue();assertThat(answer.result().products()).isEmpty();
        assertThat(answer.result().reply()).contains("đo vòng ngực").doesNotContain("các mẫu đang còn hàng");
    }
    @Test void aSearchWithoutAnIdentifiedTargetClarifiesInsteadOfDegradingToRandomStock() {
        var steps=new AtomicInteger();
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
        ChatModel broken=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){if(steps.incrementAndGet()==1)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(patch)));throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);}
            public void respond(ChatModel.Call call,Object result){}
        };
        var answer=service(broken).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.result().products()).isEmpty();assertThat(answer.session().aiState().pendingQuestion()).isEqualTo("ASK_NEED");
    }
    @Test void evenAValidProductResponseCannotTurnUnanchoredAdviceIntoAnUnrequestedSale() {
        var old=f.state(f.need("productType",ProductType.FOOTWEAR));var steps=new AtomicInteger();
        var patch=new Patch(0,Intent.ADVICE,Operation.REFINE,null,List.of(f.set(Field.ASKED_ATTRIBUTE,"SIZE_CHART","fixture")),List.of(),null,List.of(),"NONE");
        var response=f.response(f.searched(old.need()),"shoes");
        ChatModel advisor=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){int step=steps.incrementAndGet();Object args=step==1?patch:step==2?new Search(List.of(),List.of(),null):response;
                return List.of(new ChatModel.Call("call",step==1?"understand_turn":step==2?"search_products":"finish_consultation",f.json.valueToTree(args)));}
            public void respond(ChatModel.Call call,Object result){}
        };
        var answer=service(advisor).answer(null,f.request(),new ChatContracts.Session(List.of(),List.of(),old),s->{},()->false);
        assertThat(answer.result().products()).isEmpty();assertThat(answer.result().reply()).contains("đo vòng ngực");
    }
    @Test void shortsTaxonomyRequiresGarmentEvidenceAndNeverTreatsLongPantsAsShorts() {
        var female=f.add("short-female","quan-nu","Quần đùi nữ",Gender.FEMALE,"M","Đen",120000,null);
        var male=f.add("short-male","quan-kaki-nam-dai","Quần short nam",Gender.MALE,"L","Đen",130000,null);
        f.add("long-male","quan-kaki-nam-dai","Quần kaki dài nam",Gender.MALE,"L","Đen",200000,null);
        var jdbc=mock(NamedParameterJdbcTemplate.class);when(jdbc.getJdbcTemplate()).thenReturn(mock(org.springframework.jdbc.core.JdbcTemplate.class));
        var adapter=new ChatCatalogAdapter(jdbc);
        ChatCatalogReader catalog=new ChatCatalogReader(){
            public Facets facets(){return f.catalog.facets();}
            public List<TypeOption> typeOptions(){return adapter.typeOptions();}
            public List<Variant> search(Criteria criteria,List<UUID> variants,List<UUID> products,int limit,int offset){return f.catalog.search(criteria,variants,products,limit,offset);}
        };
        for(var gender:Gender.values()) {
            if(gender==Gender.UNISEX)continue;
            var need=f.need(Map.of("productType",ProductType.SHORTS,"gender",gender));
            var tools=new AiCatalogTools(catalog,f.inventory,f.state(need),List.of());var page=tools.search(new Search(List.of(),List.of(),null));
            assertThat(page.products()).extracting(c->c.variant().productId()).containsExactly(gender==Gender.MALE?male.productId():female.productId());
            assertThat(tools.typeMatches(ProductType.SHORTS,f.rows.get("pants"))).isNotEqualTo(AiCatalogTools.Verdict.TRUE);
        }
    }
}
