package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;

class ChatCheckpointFallbackTest {
    @Test void completedAnswerCloseFailureDoesNotRestartOrDegradeTheTurn() {
        var closing=new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);var fallback=new AtomicInteger();
        ChatModel primary=(i,c,d)->new ChatModel.NativeTurn() {
            int step;
            public List<ChatModel.Call> next(List<String> allowed) {
                return List.of(new ChatModel.Call("c"+(++step),step==1?"understand_turn":"finish_consultation",f.json.valueToTree(step==1?need():f.response(f.searched(f.need("productType",ProductType.TOP)),"shirt"))));
            }
            public void respond(ChatModel.Call call,Object result){}
            public void close(){throw closing;}
        };
        ChatModel forbidden=(i,c,d)->{fallback.incrementAndGet();throw new AssertionError();};
        try(var models=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",primary,()->ProviderQuotaGuard.State.AVAILABLE),new ChatProviderRegistry.Entry("groq",forbidden,()->ProviderQuotaGuard.State.AVAILABLE)))) {
            assertThatThrownBy(()->service(models,new AiFactGuard()).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false)).isSameAs(closing);
            assertThat(fallback).hasValue(0);
        }
    }
    private final AiV5Fixture f=new AiV5Fixture();
    private final AtomicInteger understandCalls=new AtomicInteger(),providerCalls=new AtomicInteger(),closed=new AtomicInteger();
    private Patch need() {
        return new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"TOP","fixture"),f.set(Field.GENDER,"MALE","fixture"),f.set(Field.PURPOSE,"WORK","fixture")),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
    }
    private ChatModel failing(Patch patch,RuntimeException failure,Runnable beforeFailure) {
        return (input,c,d)->new ChatModel.NativeTurn() {
            boolean initial=!f.json.valueToTree(input).path("understoodByServer").asBoolean();
            public List<ChatModel.Call> next(List<String> allowed) {
                providerCalls.incrementAndGet();
                if(initial) {initial=false;understandCalls.incrementAndGet();return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(patch)));}
                assertThat(allowed).doesNotContain("understand_turn");beforeFailure.run();throw failure;
            }
            public void respond(ChatModel.Call call,Object result){}
            public void close(){closed.incrementAndGet();}
        };
    }
    private ChatProviderRegistry registry(Patch patch,Runnable beforeLast) {
        return new ChatProviderRegistry(List.of(
                new ChatProviderRegistry.Entry("gemini",failing(patch,new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null),()->{}),()->ProviderQuotaGuard.State.AVAILABLE),
                new ChatProviderRegistry.Entry("groq",failing(patch,new ProviderQuotaGuard.QuotaException(ProviderQuotaGuard.State.RATE_LIMITED,java.time.Duration.ZERO,"PROVIDER_QUOTA_BLOCKED"),()->{}),()->ProviderQuotaGuard.State.AVAILABLE),
                new ChatProviderRegistry.Entry("openrouter",failing(patch,new ChatProviderException(504,ChatProviderException.Category.TIMEOUT,null),beforeLast),()->ProviderQuotaGuard.State.AVAILABLE)));
    }
    private ChatService service(ChatModel model,AiFactGuard guard) {
        return new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),guard,new AiVerifiedRenderer(),f.json);
    }
    @Test void allFinishFailuresReturnNeutralVerifiedProductsAndReplayRefreshesPricesWithoutAI() {
        var guard=spy(new AiFactGuard());
        try(var models=registry(need(),()->f.reprice("shirt","270000"))) {
            var service=service(models,guard);var request=f.request();var answer=service.answer(null,request,ChatContracts.Session.empty(),s->{},()->false);
            assertThat(answer.degraded()).isTrue();assertThat(understandCalls).hasValue(1);assertThat(providerCalls).hasValue(4);assertThat(closed).hasValue(3);
            assertThat(answer.result().products()).hasSize(2);assertThat(answer.result().outcome()).isEqualTo(ChatContracts.Outcome.FOUND);
            assertThat(answer.result().reply()).isEqualTo("Bạn có thể xem các mẫu đang còn hàng tại shop dưới đây.");
            assertThat(answer.result().reply()).doesNotContain("Cotton","đi làm","270","300","chống nhăn");
            verify(guard).verify(any(),any());
            f.reprice("shirt","280000");
            var replay=service.replay(request,new RedisChatSessionStore.StoredTurn("request","DONE",answer.result(),answer.session().aiState()));
            assertThat(replay.reply()).isEqualTo(answer.result().reply());
            assertThat(replay.products().stream().filter(v->v.productId().equals(f.rows.get("shirt").productId())).findFirst()).hasValueSatisfying(v->assertThat(v.price()).isEqualByComparingTo("280000"));
            assertThat(providerCalls).hasValue(4);
        }
    }
    @Test void degradationRereadsStockAndNeverReturnsSoldOutItems() {
        try(var models=registry(need(),()->{f.soldOut.add(f.rows.get("shirt").variantId());f.soldOut.add(f.rows.get("shirt-black").variantId());})) {
            var answer=service(models,new AiFactGuard()).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
            assertThat(answer.degraded()).isTrue();assertThat(answer.result().products()).isEmpty();
            assertThat(answer.result().outcome()).isIn(ChatContracts.Outcome.VARIANT_UNAVAILABLE,ChatContracts.Outcome.NO_EXACT_MATCH);
        }
    }
    @Test void degradationPreservesSizeColorBrandPriceAndNegativeConstraints() {
        var updates=new ArrayList<>(need().updates());
        updates.add(new Update(Field.SIZE,PatchOp.SET,"L",new Source("L",null,null)));
        updates.add(f.set(Field.COLOR,"Đen","fixture"));updates.add(f.set(Field.BRAND,"HCL","fixture"));updates.add(f.set(Field.MAX_PRICE,"310000","fixture"));
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,updates,List.of(new Negative(Field.COLOR,PredicateOp.NOT_IN,List.of("Trắng"),f.source("fixture"))),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
        try(var models=registry(patch,()->{})) {
            var request=new ChatContracts.Request(UUID.randomUUID(),UUID.randomUUID(),"fixture L",null);
            var answer=service(models,new AiFactGuard()).answer(null,request,ChatContracts.Session.empty(),s->{},()->false);
            assertThat(answer.degraded()).isTrue();assertThat(answer.result().products()).extracting(v->v.productId()).containsExactly(f.rows.get("shirt-black").productId());
            assertThat(answer.session().aiState().need().size()).isEqualTo("L");assertThat(answer.session().aiState().need().negatives()).hasSize(1);
            assertThat(answer.result().products().getFirst().price()).isLessThanOrEqualTo(new java.math.BigDecimal("310000"));
        }
    }
    @Test void noCurrentTurnUnderstandingMeansNoOldProductFallback() {
        var old=f.state(f.need("productType",ProductType.TOP));
        ChatModel unavailable=(i,c,d)->{throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);};
        assertThatThrownBy(()->service(unavailable,new AiFactGuard()).answer(null,f.request(),new ChatContracts.Session(List.of(),List.of(),old),s->{},()->false)).isInstanceOf(ChatProviderException.class);
    }
    @Test void trustedServerActionCanReturnFreshProductsWhenAllProviderCircuitsAreExhausted() {
        ChatModel forbidden=(i,c,d)->{throw new AssertionError("No model call while quota is exhausted");};
        try(var models=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",forbidden,()->ProviderQuotaGuard.State.QUOTA_EXHAUSTED)))) {
            var state=f.state(f.need(Map.of("productType",ProductType.TOP,"gender",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.MALE)));
            var action=new ChatContracts.Action("EXPAND_MORE","More");
            var answer=service(models,new AiFactGuard()).answer(null,new ChatContracts.Request(UUID.randomUUID(),UUID.randomUUID(),action.label(),action.id()),new ChatContracts.Session(List.of(),List.of(action),state),s->{},()->false);
            assertThat(answer.degraded()).isTrue();assertThat(answer.result().products()).hasSize(2);assertThat(answer.session().aiState().revision()).isEqualTo(1);
        }
    }
    @Test void validatedClarificationSurvivesAllProviderFinishFailuresWithoutInventingProducts() {
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"TOP","fixture")),List.of(),null,List.of(),"ASK_GENDER");
        try(var models=registry(patch,()->{})) {
            var answer=service(models,new AiFactGuard()).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
            assertThat(answer.degraded()).isTrue();assertThat(answer.result().outcome()).isEqualTo(ChatContracts.Outcome.NEED_CLARIFICATION);
            assertThat(answer.result().products()).isEmpty();assertThat(answer.result().suggestedActions()).extracting(a->a.id()).contains("GENDER_MALE","GENDER_FEMALE");
            assertThat(understandCalls).hasValue(1);
        }
    }
    @Test void cancellationNeverFallsBackToProductsOrCommitsAState() {
        var cancelled=new AtomicBoolean();
        try(var models=registry(need(),()->cancelled.set(true))) {
            var session=ChatContracts.Session.empty();
            assertThatThrownBy(()->service(models,new AiFactGuard()).answer(null,f.request(),session,s->{},cancelled::get)).isInstanceOf(CancellationException.class);
            assertThat(session.aiState()).isNull();assertThat(understandCalls).hasValue(1);
        }
    }
    @Test void invalidResponseAndBadRequestAreNotHiddenByDegradation() {
        for(var failure:List.of(invalid("BAD_MODEL_FACTS"),new ChatProviderException(400,ChatProviderException.Category.BAD_REQUEST,null))) {
            assertThatThrownBy(()->service(failing(need(),failure,()->{}),new AiFactGuard()).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false)).isSameAs(failure);
        }
    }
    @Test void outfitDegradationStillRequiresACompleteAffordableBundle() {
        var patch=new Patch(0,Intent.OUTFIT,Operation.NEW_SEARCH,null,List.of(f.set(Field.GENDER,"MALE","fixture"),f.set(Field.OUTFIT_MAX_PRICE,"600000","fixture")),List.of(),null,List.of(ProductType.TOP,ProductType.PANTS),"NONE");
        ChatModel first=(input,c,d)->new ChatModel.NativeTurn() {
            int step;
            public List<ChatModel.Call> next(List<String> allowed) {
                if(++step==1)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(patch)));
                if(step==2)return List.of(new ChatModel.Call("search","search_products",f.json.valueToTree(new Search(List.of(),List.of(),null))));
                throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);
            }
            public void respond(ChatModel.Call call,Object result){}
        };
        var answer=service(first,new AiFactGuard()).answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.degraded()).isTrue();assertThat(answer.result().products()).hasSize(2);
        assertThat(answer.session().aiState().lastResponse().outfitPlan()).isNotNull();
        assertThat(answer.result().products().stream().map(v->v.price()).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add)).isLessThanOrEqualTo(new java.math.BigDecimal("600000"));
        assertThat(answer.result().reply()).doesNotContain("cả bộ","phối");
    }
}
