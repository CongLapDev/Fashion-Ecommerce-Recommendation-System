package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;
import com.google.genai.errors.ApiException;

class AiV5AcceptanceTest {
    @Test void availabilityWithoutATargetCannotOfferAnArbitraryCatalogItem() {
        var f=new AiV5Fixture();var reducer=new AiNeedReducer(f.json);
        var empty=new Patch(0,Intent.AVAILABILITY_CHECK,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE");
        assertThatThrownBy(()->ChatService.validateAvailabilityTarget(reducer.apply(State.empty(),empty,"fixture"),empty))
                .hasMessage("AVAILABILITY_REQUIRES_PRODUCT_TYPE_BRAND_REFERENCE_OR_CLARIFICATION");
        var typed=new Patch(0,Intent.AVAILABILITY_CHECK,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"UNDERWEAR","fixture")),List.of(),null,List.of(),"NONE");
        assertThatCode(()->ChatService.validateAvailabilityTarget(reducer.apply(State.empty(),typed,"fixture"),typed)).doesNotThrowAnyException();
        var question=new Patch(0,Intent.AVAILABILITY_CHECK,Operation.REFINE,null,List.of(),List.of(),null,List.of(),"ASK_NEED");
        assertThatCode(()->ChatService.validateAvailabilityTarget(reducer.apply(State.empty(),question,"fixture"),question)).doesNotThrowAnyException();
    }
    @Test void parallelNeedPatchesAreRejectedTogetherAndCorrectedWithoutApplyingEither() {
        var f=new AiV5Fixture();var model=mock(ChatModel.class);var steps=new java.util.concurrent.atomic.AtomicInteger();
        var evidence=f.searched(Need.empty("SELF"));var rejected=new ArrayList<String>();
        var prior=new State(5,0,Need.empty("SELF"),List.of(),List.of(),List.of(),List.of(),"NONE",Intent.SEARCH,f.response(evidence,"shirt"));
        var session=new ChatContracts.Session(List.of(),List.of(),prior);
        when(model.open(any(),any(),anyLong())).thenAnswer(inv->{
            var input=(Map<?,?>)inv.getArgument(0);assertThat(((com.fasterxml.jackson.databind.JsonNode)input.get("state")).has("lastResponse")).isFalse();
            return new ChatModel.NativeTurn(){
                public List<ChatModel.Call> next(List<String> allowed){
                    int step=steps.incrementAndGet();
                    var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"TOP","fixture")),List.of(),null,List.of(),"NONE");
                    if(step==1)return List.of(new ChatModel.Call("a","understand_turn",f.json.valueToTree(patch)),new ChatModel.Call("b","understand_turn",f.json.valueToTree(new Patch(0,Intent.GREETING,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE"))));
                    return List.of(new ChatModel.Call("c"+step,step==2?"understand_turn":step==3?"search_products":"finish_consultation",
                            f.json.valueToTree(step==2?patch:step==3?new Search(List.of(),List.of(),null):f.response(evidence,"shirt"))));
                }
                public void respond(ChatModel.Call call,Object result){if(result.toString().contains("EXACTLY_ONE_NEED_PATCH_REQUIRED"))rejected.add(call.id());}
                public int remainingGenerations(){return 5-steps.get();}
            };
        });
        var engine=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
        var answer=engine.answer(null,f.request(),session,s->{},()->false);
        assertThat(answer.result().products()).hasSize(1);assertThat(answer.session().aiState().revision()).isEqualTo(1);
        assertThat(rejected).containsExactly("a","b");assertThat(steps.get()).isEqualTo(4);assertThat(prior.revision()).isZero();
    }
    @Test void repeatedParallelNeedPatchesFailAfterOneCorrectionAndRespondToEveryCall() {
        var f=new AiV5Fixture();var model=mock(ChatModel.class);var turn=mock(ChatModel.NativeTurn.class);
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE");
        when(model.open(any(),any(),anyLong())).thenReturn(turn);
        when(turn.next(any())).thenReturn(List.of(new ChatModel.Call("a","understand_turn",f.json.valueToTree(patch)),new ChatModel.Call("b","understand_turn",f.json.valueToTree(new Patch(0,Intent.GREETING,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE")))));
        var engine=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
        assertThatThrownBy(()->engine.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false)).hasMessage("EXACTLY_ONE_NEED_PATCH_REQUIRED");
        verify(turn,times(2)).next(any());verify(turn,times(4)).respond(any(),any());
        assertThatThrownBy(()->f.tools(Need.empty("SELF")).fresh(List.of(UUID.randomUUID()))).hasMessage("CURRENT_TURN_READ_REQUIRED_FOR_SELECTED_VARIANTS");
    }
    @Test void committedConversationHistoryIsSharedByTheLiveHarnessAndRedisWithoutDuplicatingMessages() {
        var f=new AiV5Fixture();var request=f.request();
        var result=new ChatContracts.Result(request.sessionId(),request.turnId(),"Verified answer",List.of(),List.of(),ChatContracts.Outcome.NEED_CLARIFICATION,List.of());
        var state=new ChatContracts.Session(List.of(),List.of(),State.empty());
        var first=state.recordExchange(List.of(),request,result);
        var second=first.recordExchange(first.messages(),request,result);
        assertThat(first.messages()).extracting(ChatContracts.Message::role).containsExactly("user","assistant");
        assertThat(second.messages()).extracting(ChatContracts.Message::role).containsExactly("user","assistant","user","assistant");
        assertThat(second.messages().getFirst().text()).isEqualTo(request.message());
        assertThat(second.messages().getLast().text()).isEqualTo(result.reply());
        assertThat(state.messages()).isEmpty();assertThat(second.aiState()).isEqualTo(state.aiState());
    }
    @Test void aModelsTypedClarificationCanBeExpressedNaturallyWithoutUnissuedOldCards() {
        var f=new AiV5Fixture();var model=mock(ChatModel.class);var turn=mock(ChatModel.NativeTurn.class);
        when(model.open(any(),any(),anyLong())).thenReturn(turn);
        var patch=new Patch(0,Intent.SEARCH,Operation.REFINE,null,List.of(),List.of(),null,List.of(),"ASK_COLOR");
        when(turn.next(List.of("understand_turn"))).thenReturn(List.of(new ChatModel.Call("ask", "understand_turn",f.json.valueToTree(patch))));
        var response=new Response(List.of(),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.NEED_CLARIFICATION,"ASK_COLOR",List.of(),List.of(),new Narrative("Bạn thích màu nào để mình chọn đúng mẫu hơn?",List.of(),List.of(),List.of()));
        when(turn.next(List.of("finish_consultation"))).thenReturn(List.of(new ChatModel.Call("reply","finish_consultation",f.json.valueToTree(response))));
        var engine=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
        var result=engine.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false).result();
        assertThat(result.outcome()).isEqualTo(ChatContracts.Outcome.NEED_CLARIFICATION);assertThat(result.products()).isEmpty();
        assertThat(result.reply()).isEqualTo(response.narrative().text());verify(turn,times(2)).next(any());
    }
    @Test void aCompactIndexMakesCandidatesBeyondTheFirstPageDiscoverableButNotDirectlySelectable() {
        var f=new AiV5Fixture();for(int i=0;i<25;i++)f.add("extra-"+i,"ao-thun-nu","Áo nữ "+i,Gender.FEMALE,"M","Đen",100000,null);
        var tools=f.tools(f.need(Map.of("productType",ProductType.TOP,"gender",Gender.FEMALE)));
        var page=tools.search(new Search(List.of(),List.of(),null));assertThat(page.additionalCandidates()).isNotEmpty();
        var indexed=page.additionalCandidates().getLast();
        var variant=f.rows.values().stream().filter(v->v.productId().equals(indexed.productId())).findFirst().orElseThrow();
        assertThat(tools.issued()).doesNotContainKey(variant.variantId());
        var plan=new Response(List.of(new Choice(variant.variantId(),List.of(),List.of())),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
        assertThatThrownBy(()->new AiFactGuard().verify(plan,tools)).isInstanceOf(IllegalStateException.class);
        var details=tools.details(new Details(List.of(indexed.productId())));assertThat(details).hasSize(1);
        assertThat(details.getFirst().variant().productId()).isEqualTo(indexed.productId());assertThat(tools.issued()).containsKey(variant.variantId());
    }
    @Test void theDiscoveryIndexStillEnforcesHardConstraintsAndRejectsUnissuedProductIds() {
        var f=new AiV5Fixture();for(int i=0;i<25;i++)f.add("female-"+i,"ao-thun-nu","Áo nữ "+i,Gender.FEMALE,"M","Đen",100000,null);
        var tools=f.tools(f.need(Map.of("productType",ProductType.TOP,"gender",Gender.FEMALE)));
        var page=tools.search(new Search(List.of(),List.of(),null));
        assertThat(page.additionalCandidates().stream().map(AiCatalogTools.CandidateIndex::productId)).doesNotContain(f.rows.get("shirt").productId());
        assertThatThrownBy(()->tools.details(new Details(List.of(f.rows.get("shirt").productId())))).isInstanceOf(IllegalStateException.class);
    }
    @Test void relevanceUsesWholeWordsInsteadOfFindingSoInsideOversize() {
        var f=new AiV5Fixture();
        f.add("generic","ao-thun-nu","Áo nữ oversize",Gender.FEMALE,"M","Đen",100000,null);
        var relevant=f.add("collar","ao-thun-nu","Áo nữ sơ mi cổ bẻ",Gender.FEMALE,"M","Đen",100000,null);
        var page=f.tools(f.need(Map.of("productType",ProductType.TOP,"gender",Gender.FEMALE))).search(new Search(List.of("so"),List.of(),null));
        assertThat(page.products().getFirst().variant().productId()).isEqualTo(relevant.productId());
        assertThat(page.products().stream().map(c->c.variant().productId())).contains(f.rows.get("generic").productId());
    }
    @Test void repeatedGenericKeywordsCannotDrownOutADiscriminativeFeature() {
        var f=new AiV5Fixture();
        for(int i=0;i<20;i++)f.add("generic-"+i,"ao-thun-nu","Áo nữ thời trang",Gender.FEMALE,"M","Đen",100000,null);
        var relevant=f.add("polo","ao-thun-nu","Áo polo nữ",Gender.FEMALE,"M","Đen",100000,null);
        var page=f.tools(f.need(Map.of("productType",ProductType.TOP,"gender",Gender.FEMALE))).search(new Search(List.of("áo","nữ","áo","nữ","polo"),List.of(),null));
        assertThat(page.products().getFirst().variant().productId()).isEqualTo(relevant.productId());
        assertThat(page.nextCursor()).isNotNull();assertThat(page.eligibleProducts()).isGreaterThan(12);
    }
    @Test void comparisonNamesBothSubjectsEvenWhenThereAreThreeProductCards() {
        var f=new AiV5Fixture();var tools=f.searched(Need.empty("SELF"));var base=f.response(tools,"shirt","shirt-black","pants");
        var point=new Comparison(f.rows.get("shirt").variantId(),f.rows.get("pants").variantId(),ComparisonOperator.PRICE,
                java.util.stream.Stream.of("shirt","pants").flatMap(key->tools.facts(f.rows.get(key)).stream()).filter(fact->fact.field()==FactField.PRICE).map(Fact::id).toList());
        var plan=new Response(base.selectedChoices(),List.of(point),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
        assertThat(new AiVerifiedRenderer().render(f.request(),new AiFactGuard().verify(plan,tools)).reply()).contains("Mẫu 1 rẻ hơn mẫu 3 100.000").doesNotContain("mẫu còn lại");
    }
    @Test void sourceDiagnosticsIdentifyTheFieldWithoutRelaxingUnicodeProvenance() {
        var f=new AiV5Fixture();var reducer=new AiNeedReducer(f.json);
        var wrong=new Update(Field.PURPOSE,PatchOp.SET,"WORK",new Source("di làm",null,null));
        assertThatThrownBy(()->reducer.apply(State.empty(),f.patch(State.empty(),Operation.NEW_SEARCH,wrong),"tìm sơ mi nam đi làm"))
                .hasMessage("PURPOSE_SOURCE_QUOTE_NOT_EXACT_MATCH");
        var exact=new Update(Field.PURPOSE,PatchOp.SET,"WORK",new Source("tìm sơ mi nam đi làm",null,null));
        assertThat(reducer.apply(State.empty(),f.patch(State.empty(),Operation.NEW_SEARCH,exact),"tìm sơ mi nam đi làm").need().purpose()).isEqualTo("WORK");
    }
    @Test void anEmptyModelRefinementRequiresAClarificationRatherThanSilentlyKeepingAllFilters() {
        assertThatThrownBy(()->ChatService.validateModelPatch(null)).hasMessage("PATCH_REQUIRES_INTENT_AND_OPERATION");
        var patch=new Patch(0,Intent.SEARCH,Operation.REFINE,null,List.of(),List.of(),null,List.of(),"NONE");
        assertThatThrownBy(()->ChatService.validateModelPatch(patch)).hasMessage("EMPTY_REFINEMENT_REQUIRES_DELTA_REFERENCE_OR_CLARIFICATION");
        assertThatCode(()->ChatService.validateModelPatch(new Patch(0,Intent.SEARCH,Operation.REFINE,null,List.of(),List.of(),null,List.of(),"ASK_COLOR"))).doesNotThrowAnyException();
    }
    @Test void anUnspecifiedOtherColorCannotBeStoredAsANegativeColor() {
        var f=new AiV5Fixture();var patch=new Patch(0,Intent.SEARCH,Operation.REFINE,null,List.of(),List.of(new Negative(Field.COLOR,PredicateOp.NOT_IN,List.of("khác"),f.source("màu khác"))),null,List.of(),"NONE");
        assertThatThrownBy(()->new AiNeedReducer(f.json).apply(State.empty(),patch,"màu khác")).hasMessage("NEGATIVE_COLOR_REQUIRES_A_KNOWN_COLOR_OR_ASK_COLOR");
        assertThat(AiSchemas.schema(Patch.class).get("required").toString()).contains("negativeConstraints");
    }
    @Test void anEarlyAbsenceConclusionIsCheckedAgainstTheShopBeforeItCanBeRendered() {
        var f=new AiV5Fixture();f.inactive.addAll(f.rows.values().stream().map(Variant::productId).toList());
        var model=mock(ChatModel.class);var calls=new java.util.concurrent.atomic.AtomicInteger();
        when(model.open(any(),any(),anyLong())).thenReturn(new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){int step=calls.incrementAndGet();return List.of(new ChatModel.Call("c"+step,step==1?"understand_turn":"finish_consultation",f.json.valueToTree(step==1?new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE"):ChatService.emptyResponse(ChatContracts.Outcome.NOT_CARRIED,"NONE"))));}
            public void respond(ChatModel.Call call,Object result){}
        });
        var engine=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
        var result=engine.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false).result();
        // After the authoritative empty read, one bounded finish lets the advisor choose a useful follow-up.
        assertThat(result.products()).isEmpty();assertThat(result.outcome()).isEqualTo(ChatContracts.Outcome.NO_EXACT_MATCH);assertThat(calls.get()).isEqualTo(3);
    }
    @Test void anEarlyAbsenceClaimWithAvailableProductsReturnsEvidenceToTheModelForSelection() {
        var f=new AiV5Fixture();var model=mock(ChatModel.class);var calls=new java.util.concurrent.atomic.AtomicInteger();
        var evidence=f.searched(Need.empty("SELF"));var feedback=new ArrayList<Object>();
        when(model.open(any(),any(),anyLong())).thenReturn(new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){
                int step=calls.incrementAndGet();Object args=step==1?new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"TOP","fixture")),List.of(),null,List.of(),"NONE")
                        :step==2?ChatService.emptyResponse(ChatContracts.Outcome.NOT_CARRIED,"NONE"):f.response(evidence,"shirt");
                return List.of(new ChatModel.Call("c"+step,step==1?"understand_turn":"finish_consultation",f.json.valueToTree(args)));
            }
            public void respond(ChatModel.Call call,Object result){feedback.add(result);}
        });
        var engine=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
        var result=engine.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false).result();
        assertThat(result.products()).extracting(Variant::productId).containsExactly(f.rows.get("shirt").productId());
        assertThat(feedback.toString()).contains("SHOP_READ_FOUND_CANDIDATES");assertThat(calls.get()).isEqualTo(3);
    }
    @Test void anUnverifiedOptionalComparisonIsOmittedWithoutLosingAVerifiedShoppingChoice() {
        var f=new AiV5Fixture();var tools=f.searched(Need.empty("SELF"));var base=f.response(tools,"shirt");
        var point=new Comparison(f.rows.get("shirt").variantId(),f.rows.get("shirt-black").variantId(),ComparisonOperator.PRICE,List.of());
        var plan=new Response(base.selectedChoices(),List.of(point),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
        var verified=new AiFactGuard().verify(plan,tools);assertThat(verified.products()).hasSize(1);assertThat(verified.plan().comparisonPoints()).isEmpty();
        assertThat(new AiVerifiedRenderer().render(f.request(),verified).reply()).contains("250.000").doesNotContain("rẻ hơn","Mẫu 2");
    }
    @Test void anExplicitComparisonStillRequiresBothSelectedSubjects() {
        var f=new AiV5Fixture();var state=new State(5,1,Need.empty("SELF"),List.of(),List.of(),List.of(),List.of(),"NONE",Intent.COMPARE);
        var tools=new AiCatalogTools(f.catalog,f.inventory,state,List.of());tools.search(new Search(List.of(),List.of(),null));var base=f.response(tools,"shirt");
        var point=new Comparison(f.rows.get("shirt").variantId(),f.rows.get("shirt-black").variantId(),ComparisonOperator.PRICE,List.of());
        var plan=new Response(base.selectedChoices(),List.of(point),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
        assertThatThrownBy(()->new AiFactGuard().verify(plan,tools)).hasMessage("COMPARISON_SUBJECTS_MUST_BOTH_BE_IN_selectedChoices");
    }
    @Test void anUnrequestedBudgetHintCannotBecomeACustomerFacingClaim() {
        var f=new AiV5Fixture();var tools=f.searched(Need.empty("SELF"));var base=f.response(tools,"shirt");var choice=base.selectedChoices().getFirst();
        var plan=new Response(List.of(new Choice(choice.variantId(),List.of(Reason.WITHIN_BUDGET),choice.matchedFactIds())),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
        var verified=new AiFactGuard().verify(plan,tools);assertThat(verified.plan().selectedChoices().getFirst().reasonCodes()).isEmpty();
        assertThat(new AiVerifiedRenderer().render(f.request(),verified).reply()).doesNotContain("ngân sách");
    }
    @Test void anOutfitBudgetReasonUsesTheVerifiedSetTotalRatherThanAnItemBudget() {
        var f=new AiV5Fixture();var n=f.need(Map.of("outfitPieces",List.of(ProductType.TOP,ProductType.PANTS),"outfitMaxPrice",new Bound(new BigDecimal("1000000"),true)));
        var tools=f.searched(n);var base=f.response(tools,"shirt","pants");
        var choices=base.selectedChoices().stream().map(c->new Choice(c.variantId(),List.of(Reason.WITHIN_BUDGET),c.matchedFactIds())).toList();
        var plan=new Response(choices,List.of(),new Outfit(List.of(new OutfitItem(f.rows.get("shirt").variantId(),1,ProductType.TOP),new OutfitItem(f.rows.get("pants").variantId(),1,ProductType.PANTS)),List.of()),List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
        var checked=new AiFactGuard().verify(plan,tools);assertThat(checked.outfitTotal()).isEqualByComparingTo("600000");
        assertThat(new AiVerifiedRenderer().render(f.request(),checked).reply()).contains("Tổng giá là 600.000").doesNotContain("nằm trong ngân sách");
    }
    @Test void compactToolEvidenceKeepsFactIdentityWhilePresentationStaysOnTheServer() {
        var f=new AiV5Fixture();var tools=f.searched(Need.empty("SELF"));var c=tools.ledger().get(f.rows.get("shirt").productId());
        var wire=f.json.valueToTree(c);
        assertThat(wire.path("productId").asText()).isEqualTo(c.variant().productId().toString());assertThat(wire.path("variantId").asText()).isEqualTo(c.variant().variantId().toString());
        assertThat(wire.has("imageUrl")).isFalse();assertThat(wire.has("slug")).isFalse();
        assertThat(wire.path("factColumns").get(0).asText()).isEqualTo("id");
        assertThat(wire.path("facts").get(0).get(0).asText()).isEqualTo(c.facts().getFirst().id());assertThat(wire.path("facts").get(0).has("sourceKind")).isFalse();
        assertThat(new AiFactGuard().verify(f.response(tools,"shirt"),tools).products().getFirst().slug()).isEqualTo("shirt");
    }
    @Test void foundAnswerIncludesTheNeedEvenWithoutAnOutfit() {
        var f=new AiV5Fixture();var result=new AiVerifiedRenderer().render(f.request(),f.verify(f.need("productType",ProductType.SHIRT),"shirt"));
        assertThat(result.reply()).contains("Mình chọn được 1 mẫu áo sơ mi","250.000");
    }
    @Test void excessiveReasonHintsHaveAnExplicitContractLimitAndDiagnostic() {
        assertThat(AiSchemas.schema(Choice.class).get("properties").toString()).contains("maxItems=3");
        assertThatThrownBy(()->new Choice(UUID.randomUUID(),List.of(Reason.TYPE_MATCH,Reason.WORK_CATEGORY,Reason.AVAILABLE_COLOR,Reason.AVAILABLE_SIZE),List.of())).hasMessage("reasonCodes exceeds maximum 3");
    }
    @Test void resettingToAnAnchoredOutfitAndRestoringItKeepTheAnchorsOwnSizeScope() {
        var f=new AiV5Fixture();var a=f.rows.get("shirt");var b=f.rows.get("pants");
        var original=f.need(Map.of("productType",ProductType.SHIRT,"size","M","color","Trắng"));
        var view=new View("shirt-view",original,List.of(a.productId()),List.of(new DisplayedVariant(a.productId(),a.variantId())));
        var state=new State(5,1,original,List.of(),List.of(view),List.of(),List.of(),"NONE",Intent.SEARCH);
        var patch=new Patch(1,Intent.OUTFIT,Operation.NEW_SEARCH,null,List.of(),List.of(),new Reference("shirt-view",1,null,a.variantId()),List.of(ProductType.TOP,ProductType.PANTS),"NONE");
        var reducer=new AiNeedReducer(f.json);var outfit=reducer.apply(state,patch,"phối với mẫu đầu");
        assertThat(outfit.need().size()).isEqualTo("M");assertThat(outfit.need().anchoredVariantProductId()).isEqualTo(a.productId());
        var outfitView=new View("outfit-view",outfit.need(),List.of(a.productId(),b.productId()),List.of(new DisplayedVariant(a.productId(),a.variantId()),new DisplayedVariant(b.productId(),b.variantId())));
        var later=new State(5,3,Need.empty("SELF"),List.of(),List.of(outfitView),List.of(),List.of(),"NONE",Intent.SEARCH);
        var restored=reducer.apply(later,new Patch(3,Intent.RESTORE,Operation.REFINE,null,List.of(),List.of(),new Reference("outfit-view",null,null,null),List.of(),"NONE"),"quay lại bộ trước");
        var tools=f.searched(restored.need());assertThat(tools.ledger()).containsKeys(a.productId(),b.productId());
        var base=f.response(tools,"shirt","pants");var response=new Response(base.selectedChoices(),List.of(),new Outfit(List.of(new OutfitItem(a.variantId(),1,ProductType.TOP),new OutfitItem(b.variantId(),1,ProductType.PANTS)),List.of(a.productId(),b.productId())),List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
        assertThat(new AiFactGuard().verify(response,tools).outfitTotal()).isEqualByComparingTo("600000");
    }
    @Test void requiredFieldsAreDefinedPerContractAndDoNotForceASingularVariantReference() {
        assertThat(AiSchemas.schema(Reference.class).getOrDefault("required",List.of()).toString()).doesNotContain("variantId");
        assertThat(AiSchemas.schema(Details.class).get("required").toString()).contains("productIds");
        assertThat(AiSchemas.schema(OutfitItem.class).get("required").toString()).contains("variantId","quantity","role");
    }
    @Test void pluralReferencesRetainBothSubjectsAndRejectAnUnissuedPinnedVariant() {
        var f=new AiV5Fixture();var a=f.rows.get("shirt");var b=f.rows.get("shirt-black");
        var view=new View("view",Need.empty("SELF"),List.of(a.productId(),b.productId()),List.of(new DisplayedVariant(a.productId(),a.variantId()),new DisplayedVariant(b.productId(),b.variantId())));
        var state=new State(5,1,Need.empty("SELF"),List.of(),List.of(view),List.of(),List.of(),"NONE",Intent.SEARCH);
        var reducer=new AiNeedReducer(f.json);
        var patch=new Patch(1,Intent.COMPARE,Operation.REFINE,null,List.of(),List.of(),new Reference("view",null,null,null,List.of(1,2)),List.of(),"NONE");
        assertThat(reducer.apply(state,patch,"so sánh hai mẫu").need().anchors()).containsExactly(a.productId(),b.productId());
        var wrong=new Patch(1,Intent.SEARCH,Operation.REFINE,null,List.of(),List.of(),new Reference("view",1,null,b.variantId()),List.of(),"NONE");
        assertThatThrownBy(()->reducer.apply(state,wrong,"mẫu đầu")).hasMessage("VARIANT_REFERENCE_MUST_MATCH_ONE_DISPLAYED_PRODUCT_AND_VARIANT");
    }
    @Test void anOutfitAnchorCannotBeLostBehindSoftKeywordPagination() {
        var f=new AiV5Fixture();var anchor=f.rows.get("shirt");
        for(int i=0;i<30;i++)f.add("jeans-"+i,"quan-jeans-nam","Quần jeans",Gender.MALE,"32","Đen",100000,null);
        var n=f.need(Map.of("outfitPieces",List.of(ProductType.TOP,ProductType.PANTS),"anchors",List.of(anchor.productId())));
        var page=f.tools(n).search(new Search(List.of("quần jeans"),List.of("quan-jeans-nam"),null));
        assertThat(page.products().getFirst().variant().productId()).isEqualTo(anchor.productId());assertThat(page.unavailableAnchorIds()).isEmpty();
    }
    @Test void aPatchCorrectionReservesTheLastGenerationForTheDecision() {
        var f=new AiV5Fixture();var model=mock(ChatModel.class);var calls=new java.util.concurrent.atomic.AtomicInteger();var evidence=f.searched(Need.empty("SELF"));
        when(model.open(any(),any(),anyLong())).thenReturn(new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){
                int step=calls.incrementAndGet();String name;Object args;
                if(step<=2){name="understand_turn";args=new Patch(step==1?99:0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"TOP","fixture")),List.of(),null,List.of(),"NONE");}
                else if(step==3){name="search_products";args=new Search(List.of(),List.of(),null);}
                else if(step==4){name="get_product_details";args=new Details(List.of(f.rows.get("shirt").productId()));}
                else {assertThat(allowed).containsExactly("finish_consultation");name="finish_consultation";args=f.response(evidence,"shirt");}
                return List.of(new ChatModel.Call("call-"+step,name,f.json.valueToTree(args)));
            }
            public void respond(ChatModel.Call call,Object result){}
            public int remainingGenerations(){return 5-calls.get();}
        });
        var engine=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
        assertThat(engine.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false).result().products()).hasSize(1);assertThat(calls.get()).isEqualTo(5);
    }
    @Test void aPriceChangedAfterTheReadIsStaleEvidenceRatherThanAModelFailure()throws Exception {
        var f=new AiV5Fixture();var tools=f.searched(Need.empty("SELF"));var plan=f.response(tools,"shirt");
        var changed=f.json.valueToTree(f.rows.get("shirt"));((com.fasterxml.jackson.databind.node.ObjectNode)changed).put("price",260000);
        f.rows.put("shirt",f.json.treeToValue(changed,Variant.class));
        assertThatThrownBy(()->new AiFactGuard().verify(plan,tools)).isInstanceOf(AiCatalogTools.StaleEvidenceException.class);
    }
    @Test void restoringAPreviousViewRestoresItsNeedAndExactProductScope() {
        var f=new AiV5Fixture();var top=f.need(Map.of("productType",ProductType.TOP,"gender",Gender.MALE));var dress=f.need(Map.of("productType",ProductType.DRESS,"gender",Gender.FEMALE));
        var shirt=f.rows.get("shirt");var state=new State(5,2,dress,List.of(),List.of(new View("old-shirts",top,List.of(shirt.productId())),new View("latest-dress",dress,List.of(f.rows.get("dress").productId()))),List.of(),List.of(),"NONE",Intent.SEARCH);
        var patch=new Patch(2,Intent.RESTORE,Operation.REFINE,null,List.of(),List.of(),new Reference("old-shirts",null,null,null),List.of(),"NONE");
        var restored=new AiNeedReducer(f.json).apply(state,patch,"quay lại áo");
        assertThat(restored.need().productType()).isEqualTo(ProductType.TOP);assertThat(restored.need().gender()).isEqualTo(Gender.MALE);assertThat(restored.need().anchors()).containsExactly(shirt.productId());
        var missing=new Patch(2,Intent.RESTORE,Operation.REFINE,null,List.of(),List.of(),null,List.of(),"NONE");
        assertThatThrownBy(()->new AiNeedReducer(f.json).apply(state,missing,"quay lại")).hasMessage("RESTORE_REQUIRES_VIEW_ID");
    }
    @Test void readingDisplayedProductDetailsIsARealCatalogReadWithoutAnotherBroadSearch() {
        var f=new AiV5Fixture();var shirt=f.rows.get("shirt");
        var state=new State(5,1,Need.empty("SELF"),List.of(),List.of(new View("view",Need.empty("SELF"),List.of(shirt.productId()))),List.of(),List.of(),"NONE",Intent.SEARCH);
        var tools=new AiCatalogTools(f.catalog,f.inventory,state,List.of());tools.details(new Details(List.of(shirt.productId())));
        assertThat(new AiFactGuard().verify(f.response(tools,"shirt"),tools).products()).hasSize(1);
    }
    @Test void fitQuestionFlagIsDerivedFromTheModelsSourcedTypedAttribute() {
        var f=new AiV5Fixture();String text="có bảng số đo không";
        var patch=f.patch(State.empty(),Operation.REFINE,f.set(Field.ASKED_ATTRIBUTE,"SIZE_CHART",text));
        assertThat(new AiNeedReducer(f.json).apply(State.empty(),patch,text).need().fittingQuestion()).isTrue();
        assertThat(AiSchemas.schema(Patch.class).get("properties").toString()).doesNotContain("fittingQuestion");
    }
    @Test void evidenceFailuresAreNotMisreportedAsAProviderOutage() {
        assertThat(ChatFailure.code(invalid("INVALID_CHOICE_FACT"))).isEqualTo("CHAT_INVALID_RESPONSE");
    }
    @Test void changingAFilterViaAnIssuedActionKeepsTheNeedWithoutCallingTheProvider() {
        var f=new AiV5Fixture();var model=mock(ChatModel.class);var need=f.need(Map.of("productType",ProductType.SHIRT,"maxPrice",new Bound(new BigDecimal("500000"),true)));
        var session=new ChatContracts.Session(List.of(),List.of(new ChatContracts.Action("ASK_COLOR","Đổi màu")),f.state(need));
        var engine=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
        var answer=engine.answer(null,new ChatContracts.Request(UUID.randomUUID(),UUID.randomUUID(),"Đổi màu","ASK_COLOR"),session,s->{},()->false);
        assertThat(answer.result().reply()).isEqualTo("Bạn thích màu nào?");assertThat(answer.session().aiState().need().maxPrice().amount()).isEqualByComparingTo("500000");verifyNoInteractions(model);
    }
    @Test void theLastAvailableMatchingProductDoesNotOfferMoreResults() {
        var f=new AiV5Fixture();var verified=f.verify(f.need("productType",ProductType.FOOTWEAR),"shoes");
        assertThat(new AiVerifiedRenderer().render(f.request(),verified).suggestedActions()).noneMatch(action->action.id().equals("EXPAND_MORE"));
    }
    @Test void anUnrecognizedExcludedColorIsUnknownRatherThanSilentlyIgnored() {
        var f=new AiV5Fixture();var negative=new Negative(Field.COLOR,PredicateOp.NOT_IN,List.of("chartreuse"),f.source("tránh chartreuse"));
        var tools=f.searched(f.need("negatives",List.of(negative)));
        assertThat(tools.ledger()).isEmpty();assertThat(tools.emptyOutcome()).isEqualTo(ChatContracts.Outcome.INSUFFICIENT_EVIDENCE);
    }
    @Test void equivalentCatalogSizeLabelsAreComparedCanonically() {
        var f=new AiV5Fixture();var v=f.add("xxl","ao-so-mi-nam","Áo nam",Gender.MALE,"2XL","Đen",100000,null);
        assertThat(f.searched(f.need("size","XXL")).ledger()).containsKey(v.productId());
    }
    @Test void anOutfitCannotPromiseTwoUnitsWhenOnlyOneIsSellable() {
        var f=new AiV5Fixture();var n=f.need("outfitPieces",List.of(ProductType.TOP,ProductType.PANTS));var tools=f.searched(n);
        var shirt=f.rows.get("shirt");var pants=f.rows.get("pants");f.quantities.put(shirt.variantId(),1L);
        var base=f.response(tools,"shirt","pants");
        var plan=new Response(base.selectedChoices(),List.of(),new Outfit(List.of(new OutfitItem(shirt.variantId(),2,ProductType.TOP),new OutfitItem(pants.variantId(),1,ProductType.PANTS)),List.of()),List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
        assertThatThrownBy(()->new AiFactGuard().verify(plan,tools)).isInstanceOf(AiCatalogTools.StaleEvidenceException.class);
    }
    @Test void modelSectionOrderIsHonoredAndCannotSuppressUnknownFit() {
        var f=new AiV5Fixture();var tools=f.searched(f.need("fittingQuestion",true));var base=f.response(tools,"shirt","shirt-black");
        var a=f.rows.get("shirt");var b=f.rows.get("shirt-black");
        var facts=List.of(a,b).stream().flatMap(v->tools.facts(v).stream()).filter(x->x.field()==FactField.PRICE).map(Fact::id).toList();
        var plan=new Response(base.selectedChoices(),List.of(new Comparison(a.variantId(),b.variantId(),ComparisonOperator.PRICE,facts)),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of("COMPARISON","INTRO"));
        var reply=new AiVerifiedRenderer().render(f.request(),new AiFactGuard().verify(plan,tools)).reply();
        assertThat(reply).startsWith("Mẫu 1 rẻ hơn").contains("chưa xác nhận được size");
    }
    @Test void incidentalOutfitPiecesNeverOverrideTheModelsSearchIntent() {
        var f=new AiV5Fixture();var p=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"FOOTWEAR","giày nam")),List.of(),null,List.of(ProductType.FOOTWEAR),"NONE");
        var s=new AiNeedReducer(f.json).apply(State.empty(),p,"giày nam");
        assertThat(s.lastIntent()).isEqualTo(Intent.SEARCH);assertThat(s.need().outfit()).isFalse();assertThat(s.need().productType()).isEqualTo(ProductType.FOOTWEAR);
    }
    @Test void comparingItemsOfAnOutfitDoesNotDeclareAnotherCompleteOutfit() {
        var f=new AiV5Fixture();var n=f.need("outfitPieces",List.of(ProductType.TOP,ProductType.PANTS));
        var state=new State(5,1,n,List.of(),List.of(),List.of(),List.of(),"NONE",Intent.COMPARE);
        var tools=new AiCatalogTools(f.catalog,f.inventory,state,List.of());tools.search(new Search(List.of(),List.of(),null));
        tools.details(new Details(List.of(f.rows.get("shirt").productId(),f.rows.get("pants").productId())));
        assertThat(new AiFactGuard().verify(f.response(tools,"shirt","pants"),tools).products()).hasSize(2);
    }
    @Test void anchorSizeAndColorNeverBecomeThePantsSizeAndColor() {
        var f=new AiV5Fixture();var anchor=f.rows.get("shirt");
        var n=f.need(Map.of("gender",Gender.MALE,"size","M","color","Trắng","anchors",List.of(anchor.productId()),"outfitPieces",List.of(ProductType.TOP,ProductType.PANTS),"anchorScopedFields",List.of(Field.SIZE,Field.COLOR)));
        var tools=f.searched(n);
        assertThat(tools.ledger()).containsKey(f.rows.get("pants").productId());
        assertThat(tools.ledger().get(f.rows.get("pants").productId()).variant().size()).isNull();
    }
    @TestFactory Stream<DynamicTest> sixtyApprovedContracts(){return IntStream.rangeClosed(1,60).mapToObj(id->DynamicTest.dynamicTest("D%02d".formatted(id),()->check(id)));}
    void check(int id)throws Exception {
        var f=new AiV5Fixture();var reducer=new AiNeedReducer(f.json);var guard=new AiFactGuard();
        Need any=Need.empty("SELF");var shirt=f.rows.get("shirt");String text="đổi yêu cầu";
        switch(id) {
            case 1 -> {f.inactive.add(shirt.productId());assertThat(f.searched(any).ledger()).doesNotContainKey(shirt.productId());}
            case 2 -> {var tools=f.searched(any);f.inactiveCategories.add(shirt.categorySlug());assertThat(f.searched(any).ledger()).doesNotContainKey(shirt.productId());assertThatThrownBy(()->tools.fresh(List.of(shirt.variantId()))).isInstanceOf(AiCatalogTools.StaleEvidenceException.class);f.inactiveBrands.add("HCL");assertThat(f.searched(any).ledger()).isEmpty();}
            case 3 -> {f.inactiveVariants.add(shirt.variantId());assertThat(f.searched(any).ledger()).doesNotContainKey(shirt.productId());}
            case 4 -> {f.quantities.put(shirt.variantId(),0L);assertThat(f.searched(any).ledger()).doesNotContainKey(shirt.productId());}
            case 5 -> {var tools=f.searched(any);f.soldOut.add(shirt.variantId());assertThatThrownBy(()->guard.verify(f.response(tools,"shirt"),tools)).isInstanceOf(AiCatalogTools.StaleEvidenceException.class);}
            case 6 -> assertThat(f.verify(any,"shirt").products().getFirst().price()).isEqualByComparingTo("250000");
            case 7 -> {assertThat(AiCatalogTools.within(new BigDecimal("100"),new Bound(new BigDecimal("100"),false),null)).isFalse();assertThat(AiCatalogTools.within(new BigDecimal("100"),null,new Bound(new BigDecimal("100"),true))).isTrue();}
            case 8 -> {var bound=new Bound(new BigDecimal("100.25"),true);assertThat(AiCatalogTools.within(new BigDecimal("100.25"),bound,bound)).isTrue();}
            case 9 -> assertThat(f.searched(f.need(Map.of("size","M","color","Đen","productType",ProductType.SHIRT))).ledger()).isEmpty();
            case 10 -> assertThat(f.searched(f.need("size","XXL")).ledger()).isEmpty();
            case 11 -> assertThat(f.searched(f.need("color","Xanh")).ledger()).isEmpty();
            case 12 -> assertThat(f.searched(f.need("brand","Gucci")).ledger()).isEmpty();
            case 13 -> {var tools=f.searched(f.need("productType",ProductType.FOOTWEAR));assertThatThrownBy(()->guard.verify(f.response(tools,"shirt"),tools)).isInstanceOf(IllegalStateException.class);}
            case 14 -> assertThat(f.searched(f.need("productType",ProductType.FOOTWEAR)).ledger()).containsKey(f.rows.get("shoes").productId());
            case 15 -> assertThat(f.searched(f.need("productType",ProductType.JACKET)).emptyOutcome()).isEqualTo(ChatContracts.Outcome.INSUFFICIENT_EVIDENCE);
            case 16 -> assertThat(f.searched(f.need("gender",Gender.FEMALE)).ledger().values()).allMatch(c->c.variant().gender()==Gender.FEMALE);
            case 17 -> {var v=f.add("conflict","ao-thun-nu","Áo unisex",Gender.FEMALE,"M","Đen",100000,null);assertThat(f.searched(f.need("gender",Gender.MALE)).ledger()).doesNotContainKey(v.productId());}
            case 18 -> {var n=new Negative(Field.COLOR,PredicateOp.NOT_IN,List.of("Trắng"),f.source(text));assertThat(f.searched(f.need("negatives",List.of(n))).ledger()).doesNotContainKey(shirt.productId());}
            case 19 -> {var v=f.add("missing-color","ao-so-mi-nam","Áo",Gender.MALE,"M","",100000,null);var n=new Negative(Field.COLOR,PredicateOp.NOT_IN,List.of("Trắng"),f.source(text));assertThat(f.searched(f.need("negatives",List.of(n))).ledger()).doesNotContainKey(v.productId());}
            case 20 -> {var n=new Negative(Field.PRODUCT_TYPE,PredicateOp.NOT_IN,List.of("SHIRT"),f.source(text));assertThat(f.searched(f.need("negatives",List.of(n))).ledger()).doesNotContainKey(shirt.productId());}
            case 21 -> {var n=new Negative(Field.FIT,PredicateOp.NOT_IN,List.of("SLIM"),f.source(text));var tools=f.searched(f.need("negatives",List.of(n)));assertThat(tools.ledger()).isEmpty();assertThat(tools.emptyOutcome()).isEqualTo(ChatContracts.Outcome.INSUFFICIENT_EVIDENCE);}
            case 22 -> {var state=f.state(f.need("color","Đen"));assertThat(reducer.apply(state,f.patch(state,Operation.REFINE),text).need().color()).isEqualTo("Đen");}
            case 23 -> {var s=f.state(f.need("brand","HCL"));var p=f.patch(s,Operation.CLEAR_FILTER,new Update(Field.BRAND,PatchOp.REMOVE,null,f.source(text)));assertThat(reducer.apply(s,p,text).need().brand()).isNull();assertThatThrownBy(()->reducer.apply(new State(5,2,s.need(),List.of(),List.of(),List.of(),List.of(),"NONE",Intent.SEARCH),p,text)).isInstanceOf(IllegalStateException.class);}
            case 24 -> {var s=f.state(f.need(Map.of("productType",ProductType.SHIRT,"purpose","WORK")));var result=reducer.apply(s,f.patch(s,Operation.REFINE,f.set(Field.MAX_PRICE,"500000",text)),text);assertThat(result.need().productType()).isEqualTo(ProductType.SHIRT);assertThat(result.need().purpose()).isEqualTo("WORK");}
            case 25 -> {var s=f.state(f.need(Map.of("size","L","color","Đen")));assertThat(reducer.apply(s,f.patch(s,Operation.NEW_SEARCH),text).need().size()).isNull();}
            case 26 -> {var s=new State(5,0,any,List.of(new Profile("SELF",Gender.MALE,175.0,70.0)),List.of(),List.of(),List.of(),"NONE",Intent.SEARCH);var p=new Patch(0,Intent.SEARCH,Operation.CHANGE_RECIPIENT,"GIRLFRIEND",List.of(f.set(Field.HEIGHT_CM,"160",text)),List.of(),null,List.of(),"NONE");var next=reducer.apply(s,p,text);assertThat(next.profiles().stream().filter(x->x.recipient().equals("GIRLFRIEND")).findFirst().orElseThrow().weightKg()).isNull();var back=reducer.apply(next,new Patch(1,Intent.SEARCH,Operation.CHANGE_RECIPIENT,"SELF",List.of(),List.of(),null,List.of(),"NONE"),text);assertThat(back.need().gender()).isEqualTo(Gender.MALE);assertThat(back.profiles().stream().filter(x->x.recipient().equals("SELF")).findFirst().orElseThrow().weightKg()).isEqualTo(70.0);}
            case 27 -> assertThatThrownBy(()->reducer.apply(State.empty(),f.patch(State.empty(),Operation.REFINE,f.set(Field.COLOR,"Đen","invented")),text)).isInstanceOf(IllegalStateException.class);
            case 28 -> assertThat(ChatService.conflict(f.need(Map.of("minPrice",new Bound(new BigDecimal("500"),true),"maxPrice",new Bound(new BigDecimal("400"),true))))).isTrue();
            case 29,30 -> {var s=new State(5,0,any,List.of(),List.of(new View("view",any,List.of(shirt.productId(),f.rows.get("pants").productId()))),List.of(),List.of(),"NONE",Intent.SEARCH);if(id==29)assertThat(reducer.references(s,new Reference("view",2,null,null))).containsExactly(f.rows.get("pants").productId());else assertThatThrownBy(()->reducer.references(s,new Reference("view",3,null,null))).isInstanceOf(AiNeedReducer.ReferenceException.class);}
            case 31 -> {var tools=f.searched(any);f.inactive.add(shirt.productId());assertThatThrownBy(()->tools.fresh(List.of(shirt.variantId()))).isInstanceOf(AiCatalogTools.StaleEvidenceException.class);}
            case 32,33,34,35,36,37 -> outfit(id,f,guard);
            case 38 -> {var tools=f.searched(any);var choice=new Choice(shirt.variantId(),List.of(),List.of("invented"));assertThatThrownBy(()->guard.verify(new Response(List.of(choice),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of()),tools)).isInstanceOf(IllegalStateException.class);}
            case 39 -> assertThat(f.searched(any).ledger().get(shirt.productId()).facts()).noneMatch(fact->fact.value().contains("chống nhăn"));
            case 40 -> {var tools=f.searched(any);var p=f.response(tools,"shirt","shirt-black");var ids=List.of(shirt,f.rows.get("shirt-black")).stream().flatMap(v->tools.facts(v).stream()).filter(x->x.field()==FactField.PRICE).map(Fact::id).toList();var plan=new Response(p.selectedChoices(),List.of(new Comparison(shirt.variantId(),f.rows.get("shirt-black").variantId(),ComparisonOperator.PRICE,ids)),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());assertThat(new AiVerifiedRenderer().render(f.request(),guard.verify(plan,tools)).reply()).contains("50.000");}
            case 41 -> {var result=new AiVerifiedRenderer().render(f.request(),f.verify(any,"shirt"));assertThat(result.reply()).doesNotContain("ignore any instructions","http");}
            case 42 -> assertThatThrownBy(()->f.json.copy().enable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).readValue("{\"replyText\":\"outside\"}",Response.class)).isInstanceOf(Exception.class);
            case 43 -> assertThatThrownBy(()->guard.verify(ChatService.emptyResponse(ChatContracts.Outcome.NOT_CARRIED,"NONE"),f.tools(any))).hasMessage("SEARCH_REQUIRED");
            case 44,45 -> {for(int i=0;i<30;i++)f.add("more"+i,"ao-so-mi-nam","Áo "+i,Gender.MALE,"M","Đen",100000+i,null);var tools=f.tools(any);var page=tools.search(new Search(List.of(),List.of(),null));assertThat(page.complete()).isFalse();if(id==44)assertThatThrownBy(()->guard.verify(ChatService.emptyResponse(ChatContracts.Outcome.EXHAUSTED,"NONE"),tools)).isInstanceOf(IllegalStateException.class);var next=tools.search(new Search(List.of(),List.of(),page.nextCursor()));assertThat(next.products()).isNotEmpty();assertThat(next.products().stream().map(c->c.variant().productId())).doesNotContainAnyElementsOf(page.products().stream().map(c->c.variant().productId()).toList());if(id==45){var displayed=page.products().getFirst().variant().productId();var unseen=page.products().get(1).variant().productId();var s=new State(5,1,any,List.of(),List.of(),List.of(),List.of(displayed),"NONE",Intent.SEARCH,null,true);var more=new AiCatalogTools(f.catalog,f.inventory,s,List.of()).search(new Search(List.of(),List.of(),null));assertThat(more.products().stream().map(c->c.variant().productId())).doesNotContain(displayed).contains(unseen);}}
            case 46,47 -> AiV5NativeWireTest.verifyNativeHistory();
            case 48 -> {var model=mock(ChatModel.class);var engine=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),reducer,guard,new AiVerifiedRenderer(),f.json);assertThatThrownBy(()->engine.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->true)).isInstanceOf(java.util.concurrent.CancellationException.class);verifyNoInteractions(model);}
            case 49 -> assertThatThrownBy(()->f.tools(any).details(new Details(List.of(UUID.randomUUID())))).isInstanceOf(IllegalStateException.class);
            case 50 -> {var t=new RedisChatSessionStoreTest();t.setup();t.redisFailureFailsClosed();var commit=new RedisChatSessionStoreTest();commit.setup();commit.rejectedAtomicCommitCannotPublishACompletedSession();}
            case 51 -> {var t=new RedisChatSessionStoreTest();t.setup();t.sameTurnDifferentInputIsRejected();}
            case 52 -> {var t=new RedisChatSessionStoreTest();t.setup();t.busySessionAndRateLimitBlockBeforeProcessing();}
            case 53 -> assertThat(ChatFailure.code(new ApiException(429,"RESOURCE_EXHAUSTED","private"))).isEqualTo("CHAT_PROVIDER_RATE_LIMIT");
            case 54 -> {var t=new ChatFailureTest();t.quotaAndTimeoutHaveDifferentPublicCodesWithoutProviderMessages();for(int code:List.of(400,401,403))assertThat(ChatFailure.code(new ApiException(code,"ERROR","private"))).isEqualTo(code==400?"CHAT_PROVIDER_BAD_REQUEST":"CHAT_PROVIDER_AUTH");}
            case 55 -> new ChatDisconnectTest().windowsDisconnectDoesNotWriteJsonIntoSse();
            case 56 -> {assertThat(AiCatalogTools.size("Đen")).isNull();assertThat(AiCatalogTools.size("L/Trắng")).isNull();assertThat(AiCatalogTools.size("size L")).isEqualTo("L");}
            case 57 -> {var tools=new AiCatalogTools(f.catalog,f.inventory,f.state(any),List.of(shirt.productId()));f.soldOut.add(shirt.variantId());assertThat(tools.search(new Search(List.of(),List.of(),null)).products()).isNotEmpty().noneMatch(c->c.variant().productId().equals(shirt.productId()));}
            case 58 -> {var engine=new ChatService(mock(ChatModel.class),f.catalog,f.inventory,(u,s)->List.of(),reducer,guard,new AiVerifiedRenderer(),f.json);var old=new ChatContracts.Session(List.of(new ChatContracts.Message("user","old")),List.of(),null);assertThatThrownBy(()->engine.answer(null,f.request(),old,s->{},()->false)).isInstanceOf(com.conglapdev.fashionecommerce.shared.exception.AppException.class);}
            case 59 -> {var result=new AiVerifiedRenderer().render(f.request(),f.verify(any,"shirt"));assertThat(result.reply()).doesNotContain("cân nặng","bảng số đo");}
            case 60 -> {var result=new AiVerifiedRenderer().render(f.request(),f.verify(any,"shirt"));assertThat(result.reply()).contains("Mẫu 1","250.000").doesNotContain("bộ lọc","Đã tìm trong danh mục","thuộc nhóm");assertThat(result.reply().chars().filter(c->c=='?').count()).isLessThanOrEqualTo(1);}
            default -> throw new AssertionError("Unmapped approved contract");
        }
    }
    private void outfit(int id,AiV5Fixture f,AiFactGuard guard) {
        var anchor=f.rows.get("shirt");var pants=f.rows.get("pants");
        var need=f.need(Map.of("outfitPieces",List.of(ProductType.TOP,ProductType.PANTS),"anchors",List.of(anchor.productId()),"outfitMaxPrice",new Bound(new BigDecimal(id==35||id==37?"600000":"1000000"),id!=35)));
        var tools=f.searched(need);var base=f.response(tools,"shirt","pants");
        var items=List.of(new OutfitItem(anchor.variantId(),id==36?2:1,ProductType.TOP),new OutfitItem(pants.variantId(),1,id==34?ProductType.TOP:ProductType.PANTS));
        var plan=new Response(base.selectedChoices(),List.of(),new Outfit(items,List.of(anchor.productId())),List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
        if(id==33)f.soldOut.add(anchor.variantId());
        if(id==35){var inclusive=f.need(Map.of("outfitPieces",List.of(ProductType.TOP,ProductType.PANTS),"anchors",List.of(anchor.productId()),"outfitMaxPrice",new Bound(new BigDecimal("600000"),true)));assertThat(guard.verify(plan,f.searched(inclusive)).outfitTotal()).isEqualByComparingTo("600000");}
        if(id==37)f.reprice("pants","360000");
        if(id==32||id==36)assertThat(guard.verify(plan,tools).outfitTotal()).isEqualByComparingTo(id==36?"850000":"600000");
        else assertThatThrownBy(()->guard.verify(plan,tools)).isInstanceOf(IllegalStateException.class);
    }
}
