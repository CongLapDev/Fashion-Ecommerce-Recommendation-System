package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class ChatContinuityHardeningTest {
    private final AiV5Fixture f=new AiV5Fixture();
    private final String message="fixture";
    private CatalogQuery query(List<List<String>> groups) {return new CatalogQuery(message,groups,List.of(),List.of("lịch sự"),ChatSources.forMessage(message).getFirst().sourceId());}
    private Patch patch(CatalogQuery query,Search plan,Update... updates) {return new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(updates),List.of(),null,List.of(),"NONE",List.of(),plan,query);}
    private Search search(){return new Search(List.of(),List.of("ao-so-mi-nam"),null);}
    private ChatService service(ChatModel model,ChatCatalogReader catalog) {return new ChatService(model,catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);}
    private ChatContracts.Request request(){return new ChatContracts.Request(UUID.randomUUID(),UUID.randomUUID(),message,null);}
    private ChatRejectedToolCalls rejected(String function,com.fasterxml.jackson.databind.JsonNode args) {
        try {ChatArgumentsValidator.validate(function,args);throw new AssertionError("Expected invalid arguments");}
        catch(InvalidResponseException invalid){return new ChatRejectedToolCalls(List.of(new ChatModel.Call("bad",function,args)),invalid);}
    }
    @Test void emptyInnerGroupGetsFieldSpecificRepairAndIsNeverSilentlyDropped() {
        var raw=f.json.createObjectNode().put("expectedRevision",0).put("intent","SEARCH").put("operation","NEW_SEARCH");
        raw.putArray("updates");raw.putArray("negativeConstraints");
        raw.set("catalogQuery",f.json.valueToTree(Map.of("text",message,"sourceId",ChatSources.forMessage(message).getFirst().sourceId(),"requiredGroups",List.of(List.of()))));
        var error=rejected("understand_turn",raw);assertThat(error.getCause()).hasMessage("ARGUMENTS_ARRAY_TOO_SHORT_CATALOGQUERY_REQUIREDGROUPS__");
        var feedback=new ArrayList<String>();var count=new java.util.concurrent.atomic.AtomicInteger();
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){if(count.getAndIncrement()==0)throw error;return List.of(new ChatModel.Call("fixed","understand_turn",f.json.valueToTree(new Patch(0,Intent.OUTSIDE_CATALOG,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE"))));}
            public void respond(ChatModel.Call call,Object result){feedback.add(result.toString());}
        };
        var catalog=spy(f.catalog);var answer=service(model,catalog).answer(null,request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(count).hasValue(2);assertThat(feedback.getFirst()).contains("catalogQuery.requiredGroups","broad browsing is []","Never include an empty inner group");
        assertThat(answer.result().reply()).contains("không kinh doanh");
        verify(catalog,never()).search(any(),any(),any(),anyInt(),anyInt());
        raw.withObject("catalogQuery").putArray("requiredGroups");
        assertThatCode(()->ChatArgumentsValidator.validate("understand_turn",raw)).doesNotThrowAnyException();
    }
    @Test void ungroundedScopeMustBeRepairedBeforeDatabaseSearchWithoutAKeywordBlacklist() {
        var proposal=patch(query(List.of(List.of("unrelated item"))),new Search(List.of(),List.of(),null));
        var steps=new java.util.concurrent.atomic.AtomicInteger();var feedback=new ArrayList<String>();
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){return List.of(new ChatModel.Call("n"+steps.get(),"understand_turn",f.json.valueToTree(steps.getAndIncrement()==0?proposal:new Patch(0,Intent.OUTSIDE_CATALOG,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE"))));}
            public void respond(ChatModel.Call call,Object value){feedback.add(value.toString());}
        };
        var catalog=spy(f.catalog);var result=service(model,catalog).answer(null,request(),ChatContracts.Session.empty(),s->{},()->false).result();
        assertThat(feedback.getFirst()).contains("CATALOG_SCOPE_REQUIRES","OUTSIDE_CATALOG");
        assertThat(result.reply()).contains("không kinh doanh").doesNotContain("kiểu dáng");
        verify(catalog,never()).search(any(),any(),any(),anyInt(),anyInt());
    }
    @Test void inDomainAbsenceNeverBecomesOutsideBusinessOrAnotherGarmentQuestion() {
        var proposal=patch(query(List.of(List.of("áo chưa tồn tại"))),search());
        var answer=run(proposal,false);
        assertThat(answer.result().outcome()).isEqualTo(ChatContracts.Outcome.NO_EXACT_MATCH);
        assertThat(answer.result().reply()).contains("loại bạn đang hỏi").doesNotContain("không kinh doanh","Bạn đang muốn tìm loại trang phục nào");
    }
    @Test void broadShoppingCanSearchWithoutBeingAskedToChooseAGarmentTypeAgain() {
        var known=query(List.of());var ready=patch(known,search());
        assertThatCode(()->ChatService.validateCatalogScope(ready,f.catalog.facets())).doesNotThrowAnyException();
        var repeating=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"ASK_NEED",List.of(),search(),known);
        assertThatThrownBy(()->ChatService.validateCatalogScope(repeating,f.catalog.facets())).hasMessage("CATALOG_SCOPE_KNOWN_QUERY_MUST_NOT_ASK_GARMENT_TYPE_AGAIN");
    }
    @Test void finalFormatRecoveryExplainsCurrentBudgetInsteadOfForgettingTheAcceptedNeed() {
        var proposal=patch(query(List.of(List.of("áo sơ mi"))),search(),f.set(Field.MAX_PRICE,"1000",message));
        var answer=run(proposal,true);
        assertThat(answer.degraded()).isTrue();assertThat(answer.result().products()).isEmpty();
        assertThat(answer.session().aiState().need().maxPrice().amount()).isEqualByComparingTo("1000");
        assertThat(answer.result().reply()).contains("ngân sách").doesNotContain("Bạn đang muốn tìm loại trang phục nào","Bạn thích kiểu dáng");
    }
    private ChatService.Answer run(Patch proposal,boolean corruptFinish) {
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn(){
            int step;
            public List<ChatModel.Call> next(List<String> allowed){
                if(step++==0)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(proposal)));
                if(corruptFinish)throw rejected("finish_consultation",f.json.createObjectNode());
                return List.of(new ChatModel.Call("finish","finish_consultation",f.json.valueToTree(ChatService.emptyResponse(ChatContracts.Outcome.NO_EXACT_MATCH,"ASK_NEED"))));
            }
            public void respond(ChatModel.Call call,Object value){}
        };
        return service(model,f.catalog).answer(null,request(),ChatContracts.Session.empty(),s->{},()->false);
    }
    @Test void optionalNullNormalizationNeverRepairsRequiredFieldsOrInventsProductFacts() {
        var raw=f.json.createObjectNode().put("outcome","NO_EXACT_MATCH").put("nextQuestionCode","NONE");raw.putArray("selectedChoices");raw.putNull("narrative");
        var normalized=ChatArgumentsValidator.normalizeOptionalFinishNulls("finish_consultation",raw);
        assertThat(normalized.has("narrative")).isFalse();assertThat(raw.has("narrative")).isTrue();
        assertThatCode(()->ChatArgumentsValidator.validate("finish_consultation",normalized)).doesNotThrowAnyException();
        raw.putNull("selectedChoices");
        assertThatThrownBy(()->ChatArgumentsValidator.validate("finish_consultation",ChatArgumentsValidator.normalizeOptionalFinishNulls("finish_consultation",raw)))
                .hasMessageContaining("ARGUMENTS_NULL_NOT_ALLOWED_RESPONSE_SELECTEDCHOICES");
    }
    @Test void rejectionFunnelCountsActualVariantsAndLogProjectionRedactsUserOnlyTerms() {
        var need=f.need(Map.of("maxPrice",new Bound(new BigDecimal("1000"),true)));
        var state=new State(6,1,need,List.of(),List.of(),List.of(),List.of(),"NONE",Intent.SEARCH,null,false,query(List.of(List.of("áo sơ mi"))));
        var tools=new AiCatalogTools(f.catalog,f.inventory,state,List.of());var page=tools.search(search());
        assertThat(page.firstRejections()).containsEntry("PRICE",2L).containsEntry("GROUP_1",4L).containsEntry("ELIGIBLE",0L);
        assertThat(page.firstRejections().values().stream().mapToLong(Long::longValue).sum()).isEqualTo(f.rows.size());
        assertThat(AiCatalogTools.safeTerms(List.of("áo sơ mi","user@example.com","0967317150","gsk_secret_token"),new ArrayList<>(f.rows.values())))
                .containsExactly("ao so mi","[redacted]","[redacted]","[redacted]");
    }
}
