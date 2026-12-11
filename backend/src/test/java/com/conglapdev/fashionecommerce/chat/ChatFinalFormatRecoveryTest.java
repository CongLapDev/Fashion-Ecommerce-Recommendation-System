package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChatFinalFormatRecoveryTest {
    private final AiV5Fixture f=new AiV5Fixture();
    private ChatService service(ChatModel model){return new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);}
    private ChatRejectedToolCalls rejection(String function,ObjectNode args) {
        var call=new ChatModel.Call("rejected",function,args);
        try {ChatArgumentsValidator.validate(function,args);throw new AssertionError("Fixture must violate the contract");}
        catch(AiChatTypes.InvalidResponseException error){return new ChatRejectedToolCalls(List.of(call),error);}
    }
    private ObjectNode oversizedFinish() {
        var response=f.response(f.searched(f.need("productType",ProductType.JEANS)),"pants");
        ObjectNode raw=f.json.copy().setSerializationInclusion(JsonInclude.Include.NON_NULL).valueToTree(response);
        raw.withArray("suggestedActions").add("EXPAND_MORE").add("COMPARE").add("ASK_SIZE").add("ASK_COLOR").add("ASK_BUDGET");
        return raw;
    }
    @Test void allResponseListsPublishTheActualContractLimits() {
        var schema=f.json.valueToTree(AiSchemas.schema(Response.class));
        assertThat(schema.at("/properties/suggestedActions/maxItems").asInt()).isEqualTo(4);
        assertThat(schema.at("/properties/comparisonPoints/maxItems").asInt()).isEqualTo(3);
        assertThat(schema.at("/properties/contentOrder/maxItems").asInt()).isEqualTo(6);
        assertThat(schema.at("/properties/narrative/properties/referenceQuotes/maxItems").asInt()).isEqualTo(12);
        assertThat(schema.at("/properties/selectedChoices/items/properties/matchedFactIds/maxItems").asInt()).isEqualTo(12);
        assertThat(schema.at("/properties/narrative/properties/factIds/maxItems").asInt()).isEqualTo(40);
    }
    @Test void finalArrayOverflowDiscardsAllModelOutputAndReturnsFreshGuardedProductsWithoutAnotherGeneration() {
        var raw=oversizedFinish();var forged=UUID.randomUUID();
        ((ObjectNode)raw.withArray("selectedChoices").get(0)).put("variantId",forged.toString());
        raw.putObject("narrative").put("text","Unsafe https://outside.example");
        var count=new AtomicInteger();var feedback=new ArrayList<String>();
        var p=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"JEANS","fixture")),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){
                if(count.incrementAndGet()==1)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(p)));
                // The DB is re-read during degradation; a stale initial price must not leak.
                f.reprice("pants","370000");throw rejection("finish_consultation",raw);
            }
            public void respond(ChatModel.Call call,Object result){feedback.add(f.json.valueToTree(result).path("reason").asText());}
        };
        var answer=service(model).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.degraded()).isTrue();assertThat(count).hasValue(2);
        assertThat(feedback).doesNotContain("ARGUMENTS_ARRAY_LIMIT_RESPONSE_SUGGESTEDACTIONS_MAX_4");
        assertThat(answer.result().products()).extracting(v->v.productId()).containsExactly(f.rows.get("pants").productId());
        assertThat(answer.result().products().getFirst().price()).isEqualByComparingTo("370000");
        assertThat(answer.result().reply()).doesNotContain("Unsafe","outside");
        assertThat(answer.session().aiState().lastResponse().selectedChoices()).noneMatch(choice->choice.variantId().equals(forged));
    }
    @Test void finalFormattingWithoutShopEvidenceCanOnlyClarifyAdviceAndNeverRecommendProducts() {
        var raw=oversizedFinish();var count=new AtomicInteger();
        var p=new Patch(0,Intent.ADVICE,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE");
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){if(count.incrementAndGet()==1)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(p)));throw rejection("finish_consultation",raw);}
            public void respond(ChatModel.Call call,Object result){}
        };
        var answer=service(model).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.degraded()).isTrue();assertThat(answer.result().products()).isEmpty();
        assertThat(answer.result().reply()).contains("Bạn muốn mình tư vấn");
    }
    @Test void understandingOverflowIsNotAcceptedOrConvertedToProductRecommendations() {
        ObjectNode raw=f.json.copy().setSerializationInclusion(JsonInclude.Include.NON_NULL).valueToTree(f.patch(State.empty(),Operation.NEW_SEARCH));
        for(int i=0;i<25;i++)raw.withArray("updates").add(f.json.valueToTree(f.set(Field.COLOR,"Đen","fixture")));
        var rejected=rejection("understand_turn",raw);assertThat(rejected.finalResponseFormatFailure()).isFalse();
        assertThat(ChatFailure.diagnostic(rejected)).isEqualTo("ARGUMENTS_ARRAY_LIMIT_PATCH_UPDATES_MAX_24");
        var count=new AtomicInteger();
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){count.incrementAndGet();throw rejected;}
            public void respond(ChatModel.Call call,Object result){}
        };
        assertThatThrownBy(()->service(model).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false)).isSameAs(rejected);
        assertThat(count).hasValue(2);
    }
    @Test void aFactViolationWithoutArrayOverflowStillCannotDegrade() {
        var raw=oversizedFinish();raw.withArray("suggestedActions").removeAll();
        ((ObjectNode)raw.withArray("selectedChoices").get(0)).put("variantId",UUID.randomUUID().toString());
        var count=new AtomicInteger();
        var p=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"JEANS","fixture")),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){return List.of(new ChatModel.Call("call",count.incrementAndGet()==1?"understand_turn":"finish_consultation",count.get()==1?f.json.valueToTree(p):raw));}
            public void respond(ChatModel.Call call,Object result){}
        };
        assertThatThrownBy(()->service(model).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false)).isInstanceOf(AiChatTypes.InvalidResponseException.class);
    }
    @Test void cancellationAlwaysWinsOverPresentationRecovery() {
        var raw=oversizedFinish();var count=new AtomicInteger();var cancelled=new AtomicBoolean();
        var p=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"JEANS","fixture")),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){int step=count.incrementAndGet();if(step==1)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(p)));if(step==2)cancelled.set(true);throw rejection("finish_consultation",raw);}
            public void respond(ChatModel.Call call,Object result){}
        };
        assertThatThrownBy(()->service(model).answer(null,f.request(),ChatContracts.Session.empty(),s->{},cancelled::get)).isInstanceOf(CancellationException.class);
    }
    @Test void finalFormatFailureAfterProviderSwitchStillUsesOnlyTheValidatedCheckpointAndFreshDB() {
        var raw=oversizedFinish();var first=new AtomicInteger();var second=new AtomicInteger();
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"JEANS","fixture")),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
        ChatModel primary=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){if(first.incrementAndGet()==1)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(patch)));throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);}
            public void respond(ChatModel.Call call,Object result){}
        };
        ChatModel backup=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){assertThat(allowed).doesNotContain("understand_turn");second.incrementAndGet();throw rejection("finish_consultation",raw);}
            public void respond(ChatModel.Call call,Object result){}
        };
        try(var models=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",primary,()->ProviderQuotaGuard.State.AVAILABLE),new ChatProviderRegistry.Entry("openrouter",backup,()->ProviderQuotaGuard.State.AVAILABLE)))) {
            var answer=service(models).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
            assertThat(answer.degraded()).isTrue();assertThat(first).hasValue(2);assertThat(second).hasValue(1);
            assertThat(answer.result().products()).extracting(v->v.productId()).containsExactly(f.rows.get("pants").productId());
            assertThat(answer.session().aiState().revision()).isEqualTo(1);
        }
    }
    @ParameterizedTest @ValueSource(strings={"ARGUMENTS_INVALID_UUID","ARGUMENTS_INVALID_ENUM","ARGUMENTS_INTEGER_RANGE","INVALID_CHOICE_FACT","SOURCE_QUOTE_NOT_EXACT_MATCH"})
    void invalidDecisionsAndEvidenceAreNotClassifiedAsPresentationFailures(String code) {
        var rejected=new ChatRejectedToolCalls(List.of(new ChatModel.Call("finish","finish_consultation",f.json.createObjectNode())),invalid(code));
        assertThat(rejected.finalResponseFormatFailure()).isFalse();
    }
    @Test void nullFinalNarrativeCanUseTheSameRecoveryButItsProductIDsAreNotTrusted() {
        var raw=oversizedFinish();raw.withArray("suggestedActions").removeAll();raw.putNull("narrative");
        var error=rejection("finish_consultation",raw);
        assertThat(error.finalResponseFormatFailure()).isTrue();
        assertThat(ChatFailure.diagnostic(error)).isEqualTo("ARGUMENTS_NULL_NOT_ALLOWED_RESPONSE_NARRATIVE");
        var p=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"JEANS","fixture")),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
        var count=new AtomicInteger();
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){if(count.incrementAndGet()==1)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(p)));throw error;}
            public void respond(ChatModel.Call call,Object result){}
        };
        var answer=service(model).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.degraded()).isTrue();assertThat(answer.result().products()).hasSize(1);
    }
}
