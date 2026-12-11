package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ChatResilientContinuationTest {
    private final AiV5Fixture f=new AiV5Fixture();
    private ChatProviderException toolFailure(){return failure(400,"tool_use_failed");}
    private ChatProviderException failure(int status,String code){return ChatProviderException.fromHttp("groq",status,null,f.json.valueToTree(Map.of("error",Map.of("code",code))));}
    private ChatService service(ChatModel model){return new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);}

    @ParameterizedTest @CsvSource({"400,tool_use_failed,true","400,invalid_request_error,false","400,tool_use_failed_extra,false","401,tool_use_failed,false","422,tool_use_failed,false"})
    void onlyTheExactProviderGenerationFailureAllowsFallback(int status,String code,boolean recoverable) {
        var error=failure(status,code);
        assertThat(error.toolGenerationFailed()).isEqualTo(recoverable);
        assertThat(ChatProviderRegistry.recoverable(error)).isEqualTo(recoverable);
        assertThat(ChatFailure.code(error)).isEqualTo(recoverable?"CHAT_PROVIDER_UNAVAILABLE":status==401?"CHAT_PROVIDER_AUTH":"CHAT_PROVIDER_BAD_REQUEST");
        var invalidFacts=invalid("FACT_NOT_CURRENT");invalidFacts.initCause(error);
        assertThat(ChatProviderRegistry.recoverable(new RuntimeException(invalidFacts))).isFalse();
    }
    @Test void primaryTimeoutThenGroqGenerationFailureReachesThirdProviderWithoutReinterpretingOrRepeatingProducts(){runExpansion(true);}
    @Test void primaryTimeoutThenAllBackupFailuresReturnsFreshVerifiedUnseenProducts(){runExpansion(false);}

    private void runExpansion(boolean thirdSucceeds) {
        var a=f.add("short-a","quan-nu","Quần đùi nữ A",Gender.FEMALE,"M","Đen",150000,null);
        var b=f.add("short-b","quan-nu","Quần đùi nữ B",Gender.FEMALE,"M","Đen",160000,null);
        var c=f.add("short-c","quan-nu","Quần đùi nữ C",Gender.FEMALE,"M","Đen",170000,null);
        var unavailable=f.add("short-no-stock","quan-nu","Quần đùi nữ hết hàng",Gender.FEMALE,"M","Đen",180000,null);
        f.soldOut.add(unavailable.variantId());f.add("long-female","quan-nu","Quần dài nữ",Gender.FEMALE,"M","Đen",190000,null);
        var requirement=new TextRequirement("length",List.of("quần đùi"),List.of(),RequirementStrength.REQUIRED,f.source("fixture"));
        var need=f.need(Map.of("productType",ProductType.PANTS,"gender",Gender.FEMALE,"textRequirements",List.of(requirement)));
        var view=new View("first",need,List.of(a.productId()),List.of(),List.of(),new Search(List.of("quần đùi"),List.of("quan-nu"),null));
        var old=new State(5,1,need,List.of(),List.of(view),List.of(),List.of(a.productId()),"NONE",Intent.SEARCH);
        var patch=new Patch(1,Intent.SEARCH,Operation.EXPAND_MORE,null,List.of(),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
        var closed=new ArrayList<String>();var opens=new ArrayList<String>();var understand=new AtomicInteger();
        ChatModel primary=(input,cancelled,deadline)->{
            opens.add("gemini");return new ChatModel.NativeTurn(){int step;
                public List<ChatModel.Call> next(List<String> allowed){if(++step==1){understand.incrementAndGet();return List.of(new ChatModel.Call("original-need","understand_turn",f.json.valueToTree(patch)));}throw new ChatProviderException(504,ChatProviderException.Category.TIMEOUT,null);}
                public void respond(ChatModel.Call call,Object response){}
                public void close(){closed.add("gemini");}
            };
        };
        ChatModel groq=backup("groq",closed,opens,need,a.productId(),b.productId(),c.productId(),false);
        ChatModel openrouter=backup("openrouter",closed,opens,need,a.productId(),b.productId(),c.productId(),thirdSucceeds);
        try(var registry=new ChatProviderRegistry(List.of(entry("gemini",primary),entry("groq",groq),entry("openrouter",openrouter)))) {
            var answer=service(registry).answer(null,f.request(),new ChatContracts.Session(List.of(),List.of(),old),s->{},()->false);
            assertThat(opens).containsExactly("gemini","groq","openrouter");assertThat(closed).containsExactly("gemini","groq","openrouter");
            assertThat(understand).hasValue(1);assertThat(answer.degraded()).isEqualTo(!thirdSucceeds);
            assertThat(answer.result().products()).extracting(v->v.productId()).containsExactlyInAnyOrder(b.productId(),c.productId());
            assertThat(answer.session().aiState().need().textRequirements()).containsExactly(requirement);
            assertThat(answer.session().aiState().views().getLast().searchPlan().keywords()).containsExactly("quần đùi");
            assertThat(answer.session().aiState().revision()).isEqualTo(2);
            assertThat(old.shown()).containsExactly(a.productId());
        }
    }
    private ChatProviderRegistry.Entry entry(String name,ChatModel model){return new ChatProviderRegistry.Entry(name,model,()->ProviderQuotaGuard.State.AVAILABLE);}
    private ChatModel backup(String name,List<String> closed,List<String> opens,Need need,UUID old,UUID b,UUID c,boolean succeeds) {
        return (input,cancelled,deadline)->{
            assertThat(closed).contains(name.equals("groq")?"gemini":"groq");opens.add(name);
            var body=f.json.valueToTree(input);
            assertThat(body.path("understoodByServer").asBoolean()).isTrue();assertThat(body.toString()).doesNotContain("original-need");
            assertThat(body.path("state").path("expanding").asBoolean()).isTrue();
            var products=body.path("currentShopEvidence").path("data").path("products");
            assertThat(products).hasSize(2);for(var row:products)assertThat(row.path("productId").asText()).isNotEqualTo(old.toString());
            return new ChatModel.NativeTurn(){
                public List<ChatModel.Call> next(List<String> allowed){
                    assertThat(allowed).doesNotContain("understand_turn");
                    if(!succeeds)throw toolFailure();
                    var evidence=f.searched(need);
                    return List.of(new ChatModel.Call("finish","finish_consultation",f.json.valueToTree(f.response(evidence,"short-b","short-c"))));
                }
                public void respond(ChatModel.Call call,Object result){throw new AssertionError("No foreign native history");}
                public void close(){closed.add(name);}
            };
        };
    }
    @Test void expandingCannotMutateTheAcceptedNeed() {
        var patch=new Patch(1,Intent.SEARCH,Operation.EXPAND_MORE,null,List.of(f.set(Field.PRODUCT_TYPE,"TOP","fixture")),List.of(),null,List.of(),"NONE");
        assertThatThrownBy(()->ChatService.validateModelPatch(patch)).hasMessage("EXPAND_MORE_MUST_KEEP_ACCEPTED_NEED_USE_REFINE_FOR_CHANGES");
    }
    @Test void reReadingDetailsCannotSneakAnAlreadyShownProductIntoExpansion() {
        var need=f.need("productType",ProductType.TOP);var seen=f.rows.get("shirt").productId();
        var state=new State(5,1,need,List.of(),List.of(new View("first",need,List.of(seen))),List.of(),List.of(seen),"NONE",Intent.SEARCH,null,true);
        var tools=new AiCatalogTools(f.catalog,f.inventory,state,List.of());tools.search(new Search(List.of(),List.of(),null));tools.details(new Details(List.of(seen)));
        assertThatThrownBy(()->new AiFactGuard().verify(f.response(tools,"shirt"),tools)).hasMessage("EXPAND_MORE_MUST_EXCLUDE_SHOWN_PRODUCTS");
    }
    @Test void generalSizeGuidanceNeedsOneUnderstandingAndNeverFallsThroughToColorAdvice() {
        var calls=new AtomicInteger();var patch=new Patch(0,Intent.SIZE_GUIDANCE,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE");
        ChatModel advisor=(input,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){assertThat(calls.incrementAndGet()).isEqualTo(1);return List.of(new ChatModel.Call("size","understand_turn",f.json.valueToTree(patch)));}
            public void respond(ChatModel.Call call,Object result){}
        };
        var answer=service(advisor).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.result().reply()).contains("đo vòng ngực","bảng size").doesNotContain("màu chủ đạo","size M","size L");
        assertThat(answer.result().products()).isEmpty();assertThat(calls).hasValue(1);
    }
    @Test void unspecifiedAdviceAsksForTopicRatherThanInventingStylingIntent() {
        var tools=f.tools(Need.empty("SELF"));var state=new State(5,1,Need.empty("SELF"),List.of(),List.of(),List.of(),List.of(),"NONE",Intent.ADVICE);
        tools=new AiCatalogTools(f.catalog,f.inventory,state,List.of());
        var result=new AiVerifiedRenderer().render(f.request(),new AiFactGuard().verify(ChatService.emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,"NONE"),tools));
        assertThat(result.reply()).contains("Bạn muốn mình tư vấn").doesNotContain("màu chủ đạo");
    }
    @Test void legacyViewsAndNewSearchHintsRoundTripWithoutNativeHistory() throws Exception {
        var legacy=f.json.readValue("{\"id\":\"old\",\"need\":null,\"products\":[],\"variants\":[],\"productRefs\":[]}",View.class);
        assertThat(legacy.searchPlan()).isNull();
        var view=new View("new",Need.empty("SELF"),List.of(),List.of(),List.of(),new Search(List.of("feature"),List.of(),null));
        assertThat(f.json.readValue(f.json.writeValueAsString(view),View.class)).isEqualTo(view);
    }
}
