package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GroundedConsultationTest {
    @Test void garmentSpecificRequirementsDoNotExcludeOtherOutfitRoles() {
        var fixture=new AiV5Fixture();
        var top=fixture.add("long-shirt","ao-so-mi-nam","Áo sơ mi tay dài",Gender.MALE,"L","Đen",200000,null);
        var requirement=new TextRequirement("sleeve",List.of("tay dài"),List.of(),RequirementStrength.REQUIRED,fixture.source("fixture"),ProductType.TOP);
        var need=fixture.need(Map.of("outfitPieces",List.of(ProductType.TOP,ProductType.PANTS),"textRequirements",List.of(requirement)));
        var tools=fixture.tools(need);
        assertThat(tools.eligible(need,top,true)).isEqualTo(AiCatalogTools.Verdict.TRUE);
        assertThat(tools.eligible(need,fixture.rows.get("pants"),true)).isEqualTo(AiCatalogTools.Verdict.TRUE);
        assertThat(tools.eligible(need,fixture.rows.get("shirt"),true)).isEqualTo(AiCatalogTools.Verdict.FALSE);
        var patch=new Patch(0,Intent.OUTFIT,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(ProductType.TOP,ProductType.PANTS),"NONE",List.of(requirement));
        assertThat(new AiNeedReducer(fixture.json).apply(State.empty(),patch,"fixture").need().textRequirements().getFirst().appliesTo()).isEqualTo(ProductType.TOP);
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"Bạn rất phù hợp với size XL.","Bạn nên chọn cỡ M.","Chọn size 40 nhé.","Bạn mặc XL sẽ vừa."})
    void bodyMetricsCannotBecomeAnUnrequestedSizeRecommendationInFreeText(String text) {
        var fixture=new AiV5Fixture();var need=Need.empty("SELF");
        var state=new State(5,1,need,List.of(new Profile("SELF",Gender.MALE,175.0,70.0)),List.of(),List.of(),List.of(),"NONE",Intent.SEARCH);
        var tools=new AiCatalogTools(fixture.catalog,fixture.inventory,state,List.of());tools.search(new Search(List.of(),List.of(),null));
        var product=fixture.rows.get("shirt");var old=fixture.response(tools,"shirt");
        var textPlan=new Narrative(text,List.of(product.productId()),tools.facts(product).stream().map(Fact::id).toList(),List.of());
        var plan=new Response(old.selectedChoices(),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of(),textPlan);
        assertThatThrownBy(()->new AiFactGuard().verify(plan,tools)).hasMessage("BODY_METRICS_DO_NOT_VERIFY_SIZE_USE_CARD_AVAILABILITY_ONLY");
    }
    private final AiV5Fixture f=new AiV5Fixture();
    private final AiFactGuard guard=new AiFactGuard();
    private Narrative narrative(AiCatalogTools tools,String text,String key) {
        var product=f.rows.get(key);
        return new Narrative(text,List.of(product.productId()),tools.facts(product).stream().filter(x->x.field()==FactField.PRICE).map(Fact::id).toList(),List.of());
    }
    private Response response(AiCatalogTools tools,Narrative narrative,String...keys) {
        var p=f.response(tools,keys);
        return new Response(p.selectedChoices(),p.comparisonPoints(),p.outfitPlan(),p.usageAssessments(),p.unknowns(),p.outcome(),p.nextQuestionCode(),p.suggestedActions(),p.contentOrder(),narrative);
    }
    private TextRequirement requirement(String term,RequirementStrength strength) {
        return new TextRequirement("garment_feature",List.of(term),List.of(),strength,f.source("fixture"));
    }
    @Test void nativeToolLoopDeliversTheModelsGroundedLanguageWithoutTemplates() {
        String text="Bạn có thể cân nhắc mẫu này trước. Mình có thể tìm thêm lựa chọn khác nếu bạn muốn.";
        var evidence=f.searched(Need.empty("SELF"));
        var patch=f.patch(State.empty(),Operation.NEW_SEARCH,f.set(Field.PRODUCT_TYPE,"TOP","fixture"));
        var decisions=new AtomicInteger();
        ChatModel model=(input,cancelled,deadline)->new ChatModel.NativeTurn() {
            public List<ChatModel.Call> next(List<String> allowed) {
                int step=decisions.incrementAndGet();
                return List.of(new ChatModel.Call("turn-"+step,step==1?"understand_turn":step==2?"search_products":"finish_consultation",
                        f.json.valueToTree(step==1?patch:step==2?new Search(List.of(),List.of(),null):response(evidence,narrative(evidence,text,"shirt"),"shirt"))));
            }
            public void respond(ChatModel.Call call,Object result) {}
            public int remainingGenerations(){return 5-decisions.get();}
        };
        var service=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),guard,new AiVerifiedRenderer(),f.json);
        var statuses=new ArrayList<String>();
        var answer=service.answer(null,f.request(),ChatContracts.Session.empty(),statuses::add,()->false);
        assertThat(statuses).containsExactly("Mình đang xem yêu cầu của bạn…","Mình đang tìm sản phẩm phù hợp…","Mình đang chuẩn bị lời tư vấn cho bạn…","Mình đang kiểm tra giá và tình trạng hàng…");
        assertThat(answer.result().reply()).isEqualTo(text);
        assertThat(answer.result().products()).extracting(Variant::productId).containsExactly(f.rows.get("shirt").productId());
        assertThat(answer.session().aiState().views().getLast().productRefs()).containsExactly(new ProductReference(f.rows.get("shirt").productId(),f.rows.get("shirt").name(),f.rows.get("shirt").categoryName()));
        assertThat(decisions.get()).isEqualTo(3);
    }
    @ParameterizedTest @ValueSource(strings={"tay dài","cổ tròn","họa tiết kẻ","long sleeve"})
    void arbitrarySourcedGarmentFeaturesAreNotCaseSpecificBackendRules(String feature) {
        var match=f.add("feature","ao-thun-nu","Áo nữ "+feature,Gender.FEMALE,"M","Đen",250000,null);
        var need=f.need(Map.of("productType",ProductType.TOP,"gender",Gender.FEMALE,"textRequirements",List.of(requirement(feature,RequirementStrength.REQUIRED))));
        var result=f.searched(need);
        assertThat(result.ledger().keySet()).containsExactly(match.productId());
    }
    @Test void preferencesRankButDoNotRemoveFallbackCandidates() {
        f.add("feature","ao-thun-nu","Áo cổ tròn",Gender.FEMALE,"M","Đen",250000,null);
        var need=f.need(Map.of("productType",ProductType.TOP,"gender",Gender.FEMALE,"textRequirements",List.of(requirement("cổ tròn",RequirementStrength.PREFERRED))));
        var page=f.tools(need).search(new Search(List.of(),List.of(),null));
        assertThat(page.products()).hasSize(2);
        assertThat(page.products().getFirst().variant().productId()).isEqualTo(f.rows.get("feature").productId());
    }
    @Test void rankingUsesTheWholeEligibleCatalogAndHighestAvailableVariant() {
        for(int i=0;i<35;i++)f.add("p"+i,"ao-so-mi-nam","Áo "+i,Gender.MALE,"M","Đen",100000+i,null);
        var base=f.rows.get("shirt");
        var premium=new Variant(UUID.randomUUID(),base.productId(),base.name(),base.slug(),null,"XL","Trắng",new BigDecimal("1800000"),null,BigDecimal.ZERO,base.categorySlug(),base.categoryName(),null,Gender.MALE,List.of("XL"));
        f.rows.put("premium",premium);
        var need=f.need(Map.of("productType",ProductType.SHIRT,"sort",Sort.PRICE_DESC));
        var tools=f.tools(need);var page=tools.search(new Search(List.of(),List.of(),null));
        assertThat(page.eligibleProducts()).isGreaterThan(12);
        assertThat(page.products().getFirst().variant().variantId()).isEqualTo(premium.variantId());
        assertThat(page.products().getFirst().variant().size()).isEqualTo("XL");
        assertThat(page.priceBasis()).isEqualTo("HIGHEST_AVAILABLE_VARIANT");
        assertThat(guard.verify(response(tools,narrative(tools,"Mẫu này có giá 1,8 triệu.","premium"),"premium"),tools).products()).hasSize(1);
        assertThatThrownBy(()->guard.verify(f.response(tools,"shirt-black"),tools)).hasMessage("RANKING_MUST_INCLUDE_SCOPED_EXTREMUM");
    }
    @Test void lastResultsScopeDoesNotAccidentallySearchTheWholeShop() {
        var need=f.need(Map.of("resultScope",ResultScope.LAST_RESULTS,"sort",Sort.PRICE_DESC));
        var id=f.rows.get("shirt").productId();
        var state=new State(5,1,need,List.of(),List.of(new View("view",need,List.of(id))),List.of(),List.of(id),"NONE",Intent.SEARCH);
        var page=new AiCatalogTools(f.catalog,f.inventory,state,List.of()).search(new Search(List.of(),List.of(),null));
        assertThat(page.products()).extracting(c->c.variant().productId()).containsExactly(id);
        assertThat(page.scope()).isEqualTo(ResultScope.LAST_RESULTS);
    }
    @Test void onlyShowMoreSuppressesDisplayedProducts() {
        var need=Need.empty("SELF");var id=f.rows.get("shirt").productId();
        var state=new State(5,1,need,List.of(),List.of(),List.of(),List.of(id),"NONE",Intent.AVAILABILITY_CHECK);
        assertThat(new AiCatalogTools(f.catalog,f.inventory,state,List.of()).search(new Search(List.of(),List.of(),null)).products()).anyMatch(c->c.variant().productId().equals(id));
        var more=new State(5,2,need,List.of(),List.of(),List.of(),List.of(id),"NONE",Intent.SEARCH,null,true);
        assertThat(new AiCatalogTools(f.catalog,f.inventory,more,List.of()).search(new Search(List.of(),List.of(),null)).products()).noneMatch(c->c.variant().productId().equals(id));
    }
    @Test void requirementsKeepProvenanceAndCanBeReplacedOrCleared() {
        var reducer=new AiNeedReducer(f.json);
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.SORT,"PRICE_DESC","fixture")),List.of(),null,List.of(),"NONE",List.of(requirement("tay dài",RequirementStrength.REQUIRED)));
        var state=reducer.apply(State.empty(),patch,"fixture");
        assertThat(state.need().sort()).isEqualTo(Sort.PRICE_DESC);
        assertThat(state.need().textRequirements().getFirst().source().quotedText()).isEqualTo("fixture");
        var replacement=new Patch(1,Intent.SEARCH,Operation.REFINE,null,List.of(),List.of(),null,List.of(),"NONE",List.of(requirement("tay ngắn",RequirementStrength.REQUIRED)));
        state=reducer.apply(state,replacement,"fixture");assertThat(state.need().textRequirements()).hasSize(1);
        state=reducer.apply(state,f.patch(state,Operation.CLEAR_FILTER,new Update(Field.TEXT_REQUIREMENTS,PatchOp.REMOVE,"",f.source("fixture"))),"fixture");
        assertThat(state.need().textRequirements()).isEmpty();
        var forged=new TextRequirement("feature",List.of("x"),List.of(),RequirementStrength.REQUIRED,f.source("not in message"));
        assertThatThrownBy(()->reducer.apply(State.empty(),new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE",List.of(forged)),"fixture")).isInstanceOf(IllegalStateException.class);
    }
    @ParameterizedTest @ValueSource(strings={"Xem https://outside.vn","Xem [ở đây](/outside)","<a>mua</a>","Giá 999.000 ₫.","Giá 999k."})
    void unsafeLinksAndInventedPricesCannotReachTheRenderer(String text) {
        var tools=f.searched(Need.empty("SELF"));
        assertThatThrownBy(()->guard.verify(response(tools,narrative(tools,text,"shirt"),"shirt"),tools)).isInstanceOf(IllegalStateException.class);
    }
    @Test void citationsMustBelongToFreshSelectedEvidence() {
        var tools=f.searched(Need.empty("SELF"));
        var wrong=new Narrative("Một lựa chọn.",List.of(UUID.randomUUID()),List.of(),List.of());
        assertThatThrownBy(()->guard.verify(response(tools,wrong,"shirt"),tools)).hasMessage("NARRATIVE_MUST_CITE_SELECTED_PRODUCTS");
        var fake=new Narrative("Mô tả ghi cổ tròn.",List.of(f.rows.get("shirt").productId()),List.of(),List.of(new ReferenceQuote(f.rows.get("shirt").productId(),"not issued")));
        assertThatThrownBy(()->guard.verify(response(tools,fake,"shirt"),tools)).hasMessage("NARRATIVE_REFERENCE_NOT_ISSUED");
        var actual=new Narrative("Tên sản phẩm ghi áo sơ mi nam.",List.of(f.rows.get("shirt").productId()),List.of(),List.of(new ReferenceQuote(f.rows.get("shirt").productId(),f.rows.get("shirt").name())));
        assertThat(guard.verify(response(tools,actual,"shirt"),tools).plan().narrative()).isEqualTo(actual);
    }
    @Test void sensitiveAbsenceOutcomeIgnoresFreeText() {
        var need=f.need("brand","not carried");var tools=f.searched(need);
        var p=new Response(List.of(),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.NO_EXACT_MATCH,"NONE",List.of(),List.of(),new Narrative("unsafe https://outside.vn",List.of(),List.of(),List.of()));
        assertThat(new AiVerifiedRenderer().render(f.request(),guard.verify(p,tools)).reply()).doesNotContain("unsafe","outside.vn");
    }
    @Test void replayPreservesGroundedReplyButRejectsChangedEvidenceWithoutCallingAI() {
        var tools=f.searched(Need.empty("SELF"));
        var p=response(tools,narrative(tools,"Mẫu này có giá 250.000 ₫.","shirt"),"shirt");
        var state=new State(5,1,Need.empty("SELF"),List.of(),List.of(new View("view",Need.empty("SELF"),List.of(f.rows.get("shirt").productId()))),List.of(),List.of(),"NONE",Intent.SEARCH,p);
        var result=new AiVerifiedRenderer().render(f.request(),guard.verify(p,tools));
        ChatModel noProvider=(input,cancelled,deadline)->{throw new AssertionError("Replay must not invoke provider");};
        var service=new ChatService(noProvider,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),guard,new AiVerifiedRenderer(),f.json);
        var stored=new RedisChatSessionStore.StoredTurn("fingerprint","DONE",result,state);
        assertThat(service.replay(f.request(),stored).reply()).isEqualTo(result.reply());
        f.reprice("shirt","260000");
        assertThat(service.replay(f.request(),stored).reply()).doesNotContain("250.000");
    }
    @Test void repeatedInvalidNarrativeFallsBackToVerifiedCardsWithinTheSameBudget() {
        var tools=f.searched(Need.empty("SELF"));var patch=f.patch(State.empty(),Operation.NEW_SEARCH,f.set(Field.PRODUCT_TYPE,"TOP","fixture"));
        var steps=new AtomicInteger();
        ChatModel model=(input,cancelled,deadline)->new ChatModel.NativeTurn() {
            public List<ChatModel.Call> next(List<String> allowed) {
                int step=steps.incrementAndGet();
                Object value=step==1?patch:step==2?new Search(List.of(),List.of(),null):response(tools,narrative(tools,"Mua tại https://outside.vn","shirt"),"shirt");
                return List.of(new ChatModel.Call("c"+step,step==1?"understand_turn":step==2?"search_products":"finish_consultation",f.json.valueToTree(value)));
            }
            public void respond(ChatModel.Call call,Object result) {}
            public int remainingGenerations(){return 5-steps.get();}
        };
        var service=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),guard,new AiVerifiedRenderer(),f.json);
        var answer=service.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.result().reply()).doesNotContain("outside.vn");
        assertThat(answer.result().products()).hasSize(1);assertThat(steps.get()).isEqualTo(4);
    }
    @Test void storeOverviewRequiresRealShopReadBeforeNaturalText() {
        var state=new State(5,0,Need.empty("SELF"),List.of(),List.of(),List.of(),List.of(),"NONE",Intent.STORE_OVERVIEW);
        var tools=new AiCatalogTools(f.catalog,f.inventory,state,List.of());
        var p=new Response(List.of(),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.NEED_CLARIFICATION,"NONE",List.of(),List.of(),new Narrative("Bạn muốn xem nhóm trang phục nào?",List.of(),List.of(),List.of()));
        assertThatThrownBy(()->guard.verify(p,tools)).hasMessage("STORE_OVERVIEW_REQUIRES_SHOP_READ");
        tools.overview();assertThat(guard.verify(p,tools).plan().narrative()).isNotNull();
        var found=new Response(p.selectedChoices(),p.comparisonPoints(),p.outfitPlan(),p.usageAssessments(),p.unknowns(),ChatContracts.Outcome.FOUND,p.nextQuestionCode(),p.suggestedActions(),p.contentOrder(),p.narrative());
        assertThat(guard.verify(found,tools).plan().narrative()).isEqualTo(p.narrative());
    }
    @ParameterizedTest @ValueSource(strings={"GREETING","SEARCH"})
    void modelWritesGreetingsAndClarificationsInsteadOfBeingShortCircuited(String intent) {
        Intent task=Intent.valueOf(intent);String question=task==Intent.SEARCH?"ASK_GENDER":"NONE";
        String text=task==Intent.SEARCH?"Bạn muốn chọn áo cho nam hay nữ để mình tìm đúng mẫu?":"Chào bạn, hôm nay mình có thể giúp bạn chọn đồ cho dịp nào?";
        var patch=new Patch(0,task,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),question);
        var p=new Response(List.of(),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.NEED_CLARIFICATION,question,List.of(),List.of(),new Narrative(text,List.of(),List.of(),List.of()));
        var steps=new AtomicInteger();
        ChatModel model=(input,cancelled,deadline)->new ChatModel.NativeTurn() {
            public List<ChatModel.Call> next(List<String> allowed){int step=steps.incrementAndGet();return List.of(new ChatModel.Call("c"+step,step==1?"understand_turn":"finish_consultation",f.json.valueToTree(step==1?patch:p)));}
            public void respond(ChatModel.Call call,Object result) {}
            public int remainingGenerations(){return 5-steps.get();}
        };
        var service=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),guard,new AiVerifiedRenderer(),f.json);
        assertThat(service.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false).result().reply()).isEqualTo(text);
        assertThat(steps.get()).isEqualTo(2);
    }
    @Test void expandingFromLastResultsKeepsBuyingRequirementsButSearchesOtherProducts() {
        var need=f.need(Map.of("resultScope",ResultScope.LAST_RESULTS,"sort",Sort.PRICE_DESC,"gender",Gender.FEMALE,"maxPrice",new Bound(new BigDecimal("500000"),true),"textRequirements",List.of(requirement("tay dài",RequirementStrength.REQUIRED))));
        var previous=f.state(need);
        var next=new AiNeedReducer(f.json).apply(previous,f.patch(previous,Operation.EXPAND_MORE),"fixture");
        assertThat(next.need().resultScope()).isEqualTo(ResultScope.CATALOG);
        assertThat(next.need().gender()).isEqualTo(need.gender());assertThat(next.need().maxPrice()).isEqualTo(need.maxPrice());
        assertThat(next.need().textRequirements()).isEqualTo(need.textRequirements());assertThat(next.need().sort()).isEqualTo(need.sort());
    }
    @ParameterizedTest @ValueSource(strings={"250.000 ₫","250k","0,25 triệu","250000 VND"})
    void validCurrentPricesCanBeExpressedNaturally(String amount) {
        var tools=f.searched(Need.empty("SELF"));
        assertThat(guard.verify(response(tools,narrative(tools,"Mẫu này giá "+amount+".","shirt"),"shirt"),tools).plan().narrative()).isNotNull();
    }
    @Test void fractionalVariantPricesAreNotMistakenForInventedAmounts() {
        f.reprice("shirt","250000.50");var tools=f.searched(Need.empty("SELF"));
        assertThat(guard.verify(response(tools,narrative(tools,"Mẫu này giá 250.000,50 ₫.","shirt"),"shirt"),tools).plan().narrative()).isNotNull();
    }
}
