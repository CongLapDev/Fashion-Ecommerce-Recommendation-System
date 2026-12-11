package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChatConversationContinuationTest {
    private final AiV5Fixture f=new AiV5Fixture();
    private final AiNeedReducer reducer=new AiNeedReducer(f.json);
    private final AiFactGuard guard=new AiFactGuard();

    private Patch patch(long revision,Operation operation,List<TextRequirement> requirements,Update... updates) {
        return new Patch(revision,Intent.SEARCH,operation,null,List.of(updates),List.of(),null,List.of(),"NONE",requirements,new Search(List.of(),List.of(),null));
    }
    private ChatService service(ChatModel model){return new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),reducer,guard,new AiVerifiedRenderer(),f.json);}
    private ChatModel scripted(Object... arguments) {
        return (input,cancelled,deadline)->new ChatModel.NativeTurn() {
            int step;
            public List<ChatModel.Call> next(List<String> allowed) {
                assertThat(step).isLessThan(arguments.length);
                String name=step==0?"understand_turn":"finish_consultation";
                assertThat(allowed).contains(name);
                return List.of(new ChatModel.Call("c"+step,name,f.json.valueToTree(arguments[step++])));
            }
            public void respond(ChatModel.Call call,Object result){}
        };
    }
    @ParameterizedTest @ValueSource(strings={"thể thao","thanh lịch","tối giản","trẻ trung","vintage"})
    void sourcedPreferencesNeedNoInventedInternalCodeOrKeywordVocabulary(String style) throws Exception {
        var source=new Source(style,null,null);
        var requirement=new TextRequirement(null,List.of(),List.of(),RequirementStrength.PREFERRED,source);
        var proposal=patch(0,Operation.NEW_SEARCH,List.of(requirement),new Update(Field.PRODUCT_TYPE,PatchOp.SET,"DRESS",source));
        var raw=f.json.readTree("{\"expectedRevision\":0,\"intent\":\"SEARCH\",\"operation\":\"NEW_SEARCH\",\"updates\":[],\"negativeConstraints\":[],\"textRequirements\":[{\"strength\":\"PREFERRED\",\"source\":{\"quotedText\":\""+style+"\"}}]}");
        ((com.fasterxml.jackson.databind.node.ObjectNode)raw).set("catalogQuery",f.json.valueToTree(Map.of("text",style,"requiredGroups",List.of(),"preferredPhrases",List.of(style),"sourceId",ChatSources.forMessage(style).getFirst().sourceId())));
        assertThatCode(()->ChatArgumentsValidator.validate("understand_turn",raw)).doesNotThrowAnyException();
        var state=reducer.apply(State.empty(),proposal,style);
        assertThat(state.need().textRequirements().getFirst().key()).startsWith("req_");
        var tools=new AiCatalogTools(f.catalog,f.inventory,state,List.of());var page=tools.search(proposal.searchPlan());
        assertThat(page.products()).hasSize(1);
        assertThat(page.products().getFirst().preferences().getFirst().textEvidence()).isEqualTo("NOT_CONFIRMED");
        assertThat(page.products().getFirst().preferences().getFirst().requested()).isEqualTo(style);
        assertThat(guard.verify(f.response(tools,"dress"),tools).products()).hasSize(1);
    }
    @Test void serverKeysAreStableAndCanBeReusedToRefineWithoutDuplicateRequirements() {
        var first=new TextRequirement("Phong cách thể thao 2026",List.of(),List.of(),RequirementStrength.PREFERRED,f.source("fixture"));
        var state=reducer.apply(State.empty(),patch(0,Operation.NEW_SEARCH,List.of(first)),"fixture");
        var key=state.need().textRequirements().getFirst().key();
        var replacement=new TextRequirement(key,List.of("thanh lịch"),List.of(),RequirementStrength.PREFERRED,f.source("fixture"));
        state=reducer.apply(state,patch(1,Operation.REFINE,List.of(replacement)),"fixture");
        assertThat(state.need().textRequirements()).hasSize(1);
        assertThat(state.need().textRequirements().getFirst().key()).isEqualTo(key);
    }
    @Test void mandatoryFeatureCannotDisappearWhenVocabularyIsMissing() throws Exception {
        var requirement=new TextRequirement(null,List.of(),List.of(),RequirementStrength.REQUIRED,f.source("fixture"));
        assertThatThrownBy(()->reducer.apply(State.empty(),patch(0,Operation.NEW_SEARCH,List.of(requirement)),"fixture"))
                .hasMessage("REQUIRED_TEXT_REQUIREMENT_NEEDS_PHRASES");
        var raw=f.json.readTree("{\"expectedRevision\":0,\"intent\":\"SEARCH\",\"operation\":\"NEW_SEARCH\",\"updates\":[],\"negativeConstraints\":[],\"textRequirements\":[{\"strength\":\"REQUIRED\",\"source\":{\"quotedText\":\"fixture\"}}]}");
        assertThatThrownBy(()->ChatArgumentsValidator.validate("understand_turn",raw)).hasMessage("REQUIRED_TEXT_REQUIREMENT_NEEDS_PHRASES");
        var strict=new TextRequirement(null,List.of("tay dài"),List.of(),RequirementStrength.REQUIRED,f.source("fixture"));
        var state=reducer.apply(State.empty(),patch(0,Operation.NEW_SEARCH,List.of(strict)),"fixture");
        assertThat(new AiCatalogTools(f.catalog,f.inventory,state,List.of()).search(new Search(List.of(),List.of(),null)).products()).isEmpty();
    }
    @Test void untrustedPreferenceSourceIsStillRejected() {
        var requirement=new TextRequirement(null,List.of(),List.of(),RequirementStrength.PREFERRED,f.source("invented"));
        assertThatThrownBy(()->reducer.apply(State.empty(),patch(0,Operation.NEW_SEARCH,List.of(requirement)),"fixture"))
                .hasMessage("SOURCE_QUOTE_NOT_EXACT_MATCH");
    }
    @Test void twoMandatoryCriteriaSharingTheSameQuoteCannotOverwriteEachOther() {
        var a=new TextRequirement(null,List.of("tay dài"),List.of(),RequirementStrength.REQUIRED,f.source("fixture"));
        var b=new TextRequirement(null,List.of("cổ tròn"),List.of(),RequirementStrength.REQUIRED,f.source("fixture"));
        var state=reducer.apply(State.empty(),patch(0,Operation.NEW_SEARCH,List.of(a,b)),"fixture");
        assertThat(state.need().textRequirements()).hasSize(2);
        assertThat(state.need().textRequirements()).extracting(TextRequirement::key).doesNotHaveDuplicates();
    }
    @Test void negativeOnlyMandatoryFeatureIsEnforced() {
        var need=f.need(Map.of("productType",ProductType.TOP,"textRequirements",List.of(new TextRequirement("exclude",List.of(),List.of("sơ mi"),RequirementStrength.REQUIRED,f.source("fixture")))));
        var tools=f.searched(need);
        assertThat(tools.ledger().values()).noneMatch(c->c.variant().categorySlug().equals("ao-so-mi-nam"));
        assertThat(tools.ledger()).containsKey(f.rows.get("female").productId());
    }
    @Test void broadSearchDoesNotRequireACompleteFilterQuestionnaire() {
        var p=patch(0,Operation.NEW_SEARCH,List.of(),f.set(Field.PRODUCT_TYPE,"TOP","fixture"));
        var tools=f.searched(f.need("productType",ProductType.TOP));
        var answer=service(scripted(p,f.response(tools,"shirt","female"))).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.result().products()).hasSize(2);
        assertThat(answer.session().aiState().need().gender()).isNull();
        assertThat(answer.session().aiState().need().size()).isNull();
        assertThat(answer.result().reply()).doesNotContain("đủ thông tin");
    }
    @Test void anEmptyReadStillLetsTheAdvisorAskAndTheNextTurnKeepsTheGarment() {
        var p=patch(0,Operation.NEW_SEARCH,List.of(),f.set(Field.PRODUCT_TYPE,"DRESS","fixture"),f.set(Field.GENDER,"FEMALE","fixture"),f.set(Field.COLOR,"Xanh","fixture"));
        var empty=ChatService.emptyResponse(ChatContracts.Outcome.NO_EXACT_MATCH,"ASK_COLOR");
        var answer=service(scripted(p,empty)).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.result().products()).isEmpty();assertThat(answer.result().reply()).contains("Bạn thích màu nào?");
        assertThat(answer.result().suggestedActions()).extracting(ChatContracts.Action::id).contains("CONTACT_ADMIN");
        assertThat(answer.session().aiState().pendingQuestion()).isEqualTo("ASK_COLOR");
        var refine=patch(1,Operation.REFINE,List.of(),f.set(Field.COLOR,"Đỏ","fixture"));
        var tools=f.searched(f.need(Map.of("productType",ProductType.DRESS,"gender",Gender.FEMALE,"color","Đỏ")));
        var second=service(scripted(refine,f.response(tools,"dress"))).answer(null,f.request(),answer.session(),s->{},()->false);
        assertThat(second.result().products()).extracting(v->v.productId()).containsExactly(f.rows.get("dress").productId());
        assertThat(second.session().aiState().need().productType()).isEqualTo(ProductType.DRESS);
        assertThat(second.session().aiState().need().gender()).isEqualTo(Gender.FEMALE);
    }
    @Test void emptyCatalogStillHasASafeContinuationWhenFinalProviderFails() {
        var p=patch(0,Operation.NEW_SEARCH,List.of(),f.set(Field.PRODUCT_TYPE,"DRESS","fixture"),f.set(Field.COLOR,"Xanh","fixture"));
        var count=new AtomicInteger();
        ChatModel unavailable=(input,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){if(count.incrementAndGet()==1)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(p)));throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);}
            public void respond(ChatModel.Call call,Object result){}
        };
        var answer=service(unavailable).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.degraded()).isTrue();assertThat(answer.result().products()).isEmpty();
        assertThat(answer.result().reply()).contains("Bạn thích màu nào?");
    }
    @Test void availableChoicesComeOnlyFromStockPassingAllHardConstraints() {
        f.soldOut.add(f.rows.get("shirt-black").variantId());
        var tools=f.tools(f.need(Map.of("productType",ProductType.TOP,"gender",Gender.MALE)));
        var page=tools.search(new Search(List.of(),List.of(),null));
        assertThat(page.availableChoices().get("colors")).containsExactly("Trắng");
        assertThat(page.availableChoices().get("sizes")).containsExactly("M");
        assertThat(page.availableChoices().get("styles")).isEmpty();
    }
    @Test void aPreferenceCanExploreAnIndexedAlternativeInsteadOfBeingForcedToChooseTheFirstPage() {
        for(int i=0;i<6;i++)f.add("alternative-"+i,"dam-nu","Đầm nữ kiểu "+i,Gender.FEMALE,"M","Đen",300000+i*10000,null);
        var requirement=new TextRequirement(null,List.of(),List.of(),RequirementStrength.PREFERRED,f.source("fixture"));
        var proposal=patch(0,Operation.NEW_SEARCH,List.of(requirement),f.set(Field.PRODUCT_TYPE,"DRESS","fixture"));
        var state=reducer.apply(State.empty(),proposal,"fixture");
        var tools=new AiCatalogTools(f.catalog,f.inventory,state,List.of());var page=tools.search(proposal.searchPlan());
        var alternative=page.additionalCandidates().getFirst().productId();
        var details=tools.details(new Details(List.of(alternative)));var variant=details.getFirst().variant();
        var selected=new Choice(variant.variantId(),List.of(Reason.TYPE_MATCH),tools.facts(variant).stream().map(Fact::id).toList());
        var facts=selected.matchedFactIds();
        var narrative=new Narrative("Mình giới thiệu mẫu này để bạn tham khảo thêm. Bạn thích kiểu dáng nào hơn?",List.of(alternative),facts,List.of());
        var finalPlan=new Response(List.of(selected),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"ASK_STYLE",List.of(),List.of(),narrative);
        var steps=new AtomicInteger();
        ChatModel advisor=(input,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){
                int step=steps.incrementAndGet();
                String name=step==1?"understand_turn":step==2?"get_product_details":"finish_consultation";
                assertThat(allowed).contains(name);
                Object args=step==1?proposal:step==2?new Details(List.of(alternative)):finalPlan;
                return List.of(new ChatModel.Call("c"+step,name,f.json.valueToTree(args)));
            }
            public void respond(ChatModel.Call call,Object result){}
        };
        var answer=service(advisor).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.result().products()).extracting(v->v.productId()).containsExactly(alternative);
        assertThat(answer.result().reply()).isEqualTo(narrative.text());
        assertThat(answer.session().aiState().pendingQuestion()).isEqualTo("ASK_STYLE");
        assertThat(steps).hasValue(3);
    }
    @Test void aMissingSizeChartLimitsFitAdviceButDoesNotRemoveShopProducts() {
        var tools=f.searched(f.need(Map.of("productType",ProductType.DRESS,"askedAttributes",List.of(Attribute.SIZE_CHART))));
        var verified=guard.verify(f.response(tools,"dress"),tools);
        var result=new AiVerifiedRenderer().render(f.request(),verified);
        assertThat(result.products()).hasSize(1);
        assertThat(result.reply()).contains("bảng số đo").doesNotContain("đáp ứng đầy đủ yêu cầu");
    }
}
