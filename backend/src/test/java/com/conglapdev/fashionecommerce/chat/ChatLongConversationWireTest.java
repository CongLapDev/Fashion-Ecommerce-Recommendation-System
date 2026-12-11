package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.HttpClient;
import java.util.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChatLongConversationWireTest {
    @ParameterizedTest @ValueSource(strings={"groq","openrouter"})
    void eightShoppingTurnsUseBoundedRealGroqWireWhileKeepingAuthoritativeConstraintsAndReferences(String provider) throws Exception {
        var f=new AiV5Fixture();var json=f.json;var requests=new ArrayList<JsonNode>();var estimates=new ArrayList<Long>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/chat/completions",exchange->{
            var wire=json.readTree(exchange.getRequestBody());requests.add(wire);
            var function=wire.path("tool_choice").path("function").path("name").asText();
            Object arguments;
            if(function.equals("understand_turn")) {
                var input=json.readTree(wire.path("messages").get(1).path("content").asText());
                var revision=input.path("state").path("revision").asLong();
                var source=input.path("currentMessageSources").get(0).path("sourceId").asText();
                arguments=Map.of("expectedRevision",revision,"intent","SEARCH","operation","REFINE","updates",List.of(Map.of("field","SORT","op","SET","value","RELEVANCE","source",Map.of("sourceId",source))),"negativeConstraints",List.of(),"searchPlan",Map.of("categorySlugs",List.of("ao-thun-nu")));
            } else {
                JsonNode evidence=null;
                for(var row:wire.path("messages"))if(row.path("role").asText().equals("tool"))evidence=json.readTree(row.path("content").asText());
                var choices=new ArrayList<Map<String,Object>>();
                for(var product:Objects.requireNonNull(evidence).path("data").path("products")) {
                    var facts=new ArrayList<String>();for(var fact:product.path("facts"))if(Set.of("PRICE","CATEGORY").contains(fact.get(2).asText()))facts.add(fact.get(0).asText());
                    choices.add(Map.of("variantId",product.path("variantId").asText(),"matchedFactIds",facts,"reasonCodes",List.of()));if(choices.size()==2)break;
                }
                var finish=new LinkedHashMap<String,Object>();finish.put("selectedChoices",choices);finish.put("outcome","FOUND");finish.put("nextQuestionCode","NONE");finish.put("narrative",null);arguments=finish;
            }
            var body=json.writeValueAsBytes(Map.of("model",wire.path("model").asText(),"choices",List.of(Map.of("finish_reason","tool_calls","message",Map.of("role","assistant","tool_calls",List.of(Map.of("id","call-"+requests.size(),"type","function","function",Map.of("name",function,"arguments",json.writeValueAsString(arguments)))))))));
            exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);exchange.close();
        });server.start();
        var defaults=ChatProviderConfiguration.profile(Map.of("CHAT_PROVIDER",provider,provider.toUpperCase()+"_API_KEY","fixture-key")::get);
        var profile=new ChatProviderProfile(provider,URI.create("http://127.0.0.1:"+server.getAddress().getPort()),"fixture-key",defaults.model(),defaults.maxOutputTokens(),defaults.timeout(),defaults.contextLimit(),"");
        try(var wire=new OpenAiCompatibleChatModel(json,profile,HttpClient.newHttpClient())) {
            ChatModel measured=(input,cancelled,deadline)->{
                var turn=wire.open(input,cancelled,deadline);
                return new ChatModel.NativeTurn(){
                    public List<ChatModel.Call> next(List<String> allowed){if(allowed.equals(List.of("understand_turn")))estimates.add(turn.inputTokenEstimate(allowed));return turn.next(allowed);}
                    public void respond(ChatModel.Call call,Object value){turn.respond(call,value);}
                    public int remainingGenerations(){return turn.remainingGenerations();}
                    public void close(){turn.close();}
                };
            };
            var need=f.need(Map.of("gender",Gender.FEMALE,"maxPrice",new Bound(new java.math.BigDecimal("500000"),true)));
            var query=new CatalogQuery("đồ nữ đi làm lịch sự",List.of(),List.of(),List.of("đi làm","lịch sự"),ChatSources.forMessage("fixture").getFirst().sourceId());
            var heavy=f.need(Map.of("textRequirements",java.util.stream.IntStream.range(0,12).mapToObj(i->new TextRequirement("old_"+i,List.of(),List.of(),RequirementStrength.PREFERRED,new Source("historical ".repeat(40),null,null))).toList()));
            var views=new ArrayList<View>();
            var ids=f.rows.values().stream().limit(5).map(Variant::productId).toList();
            for(int i=0;i<6;i++)views.add(new View("old-"+i,heavy,ids,List.of(),ids.stream().map(id->new ProductReference(id,"Tên mẫu tham khảo ".repeat(15),"Danh mục cũ")).toList(),new Search(List.of("old"),List.of(),null),query));
            var initial=new State(6,3,need,List.of(),views,List.of(),List.of(),"NONE",Intent.SEARCH,null,false,query);
            var session=new ChatContracts.Session(List.of(),List.of(),initial);
            ChatCatalogReader expanded=new ChatCatalogReader(){
                public Facets facets(){var categories=new ArrayList<>(f.catalog.facets().categories());for(int i=0;i<19;i++)categories.add(new CategoryOption("new-category-"+i,"Nhóm trang phục và phụ kiện "+i,null));return new Facets(categories,List.of());}
                public List<TypeOption> typeOptions(){return f.catalog.typeOptions();}
                public List<Variant> search(Criteria c,List<UUID> v,List<UUID> p,int limit,int offset){return f.catalog.search(c,v,p,limit,offset);}
            };
            var service=new ChatService(measured,expanded,f.inventory,(u,s)->List.of(),new AiNeedReducer(json),new AiFactGuard(),new AiVerifiedRenderer(),json);
            for(int i=0;i<8;i++) {
                var request=new ChatContracts.Request(UUID.randomUUID(),UUID.randomUUID(),"giữ nhu cầu và sắp xếp lại "+i,null);
                var answer=service.answer(null,request,session,s->{},()->false);
                assertThat(answer.result().products()).isNotEmpty().allSatisfy(v->{assertThat(v.gender()).isIn(Gender.FEMALE,Gender.UNISEX);assertThat(v.price()).isLessThanOrEqualTo(new java.math.BigDecimal("500000"));});
                session=answer.session().recordExchange(session.messages(),request,answer.result());
                assertThat(session.aiState().catalogQuery()).isEqualTo(query);assertThat(session.aiState().need().maxPrice()).isEqualTo(need.maxPrice());
            }
            assertThat(session.messages()).hasSize(16);assertThat(initial.views().getFirst().need()).isEqualTo(heavy);
            assertThat(requests).hasSize(16);assertThat(estimates).hasSize(8);
            if(provider.equals("groq"))assertThat(estimates).allSatisfy(n->assertThat(n).isLessThan(6000));
            var first=json.readTree(requests.getFirst().path("messages").get(1).path("content").asText());
            assertThat(first.path("state").path("views").get(0).has("need")).isFalse();
            assertThat(first.path("state").path("views").get(0).path("products")).hasSize(5);
            System.out.println(provider.toUpperCase()+"_EIGHT_TURN_INPUT_RESERVATION_ESTIMATES "+estimates+" (wire byte estimator, no live tokenizer/API usage)");
        } finally {server.stop(0);}
    }
}
