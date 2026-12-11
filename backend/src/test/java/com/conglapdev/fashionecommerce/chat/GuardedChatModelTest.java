package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class GuardedChatModelTest {
    @Test void transient503UsesEightSecondDefaultCircuitCooldown() {
        var wrapper=wrapper((i,c,d)->new FakeTurn(List.of()) {
            public List<ChatModel.Call> next(List<String> allowed){throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);}
        });
        try(var turn=wrapper.open(Map.of(),()->false,deadline())) {assertThatThrownBy(()->turn.next(List.of("finish_consultation"))).isInstanceOf(ChatProviderException.class);}
        verify(quota).transition("groq:account",profile.model(),ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE,Duration.ofSeconds(8));
    }
    @Test void shortAdmissionWaitDoesNotGenerateTwiceOrBypassQuota() {
        var raw=new FakeTurn(List.of(new ChatGeneration.Usage(10L,2L,null,null,12L)));
        var wrapper=wrapper((i,c,d)->raw);
        when(quota.reserve(anyString(),anyString(),any(),anyLong()))
                .thenThrow(new ProviderQuotaGuard.QuotaException(ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofMillis(20),"PROVIDER_QUOTA_BLOCKED"))
                .thenReturn(new ProviderQuotaGuard.Reservation("id","receipt","minute","day",628,1000));
        try(var turn=wrapper.open(Map.of(),()->false,deadline())) {turn.next(List.of("finish_consultation"));turn.completed(true);}
        verify(quota,times(2)).reserve(anyString(),anyString(),any(),anyLong());verify(quota,times(1)).complete(any(),eq(12L));
        assertThat(events.getLast()).containsEntry("requests",1L).containsEntry("success",true);
        assertThat(ChatRetryWait.eligible(Duration.ofSeconds(9),System.nanoTime()+Duration.ofSeconds(50).toNanos())).isFalse();
        assertThat(ChatRetryWait.eligible(Duration.ofSeconds(2),System.nanoTime()+Duration.ofSeconds(3).toNanos())).isFalse();
    }
    @Test void aSharedRequestWaitBudgetCannotBeSpentAgainOnAnotherNativeTurnOrLeakToTheModel() {
        var wrapper=wrapper((i,c,d)-> {
            assertThat(((Map<?,?>)i).containsKey(ChatRetryWait.BUDGET_KEY)).isFalse();
            return new FakeTurn(List.of(new ChatGeneration.Usage(10L,2L,null,null,12L)));
        });
        var permits=new AtomicInteger();
        when(quota.reserve(anyString(),anyString(),any(),anyLong())).thenAnswer(i->{
            int count=permits.incrementAndGet();
            if(count==1||count==3)throw new ProviderQuotaGuard.QuotaException(ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofMillis(20),"PROVIDER_QUOTA_BLOCKED");
            return new ProviderQuotaGuard.Reservation("id","receipt","minute","day",628,1000);
        });
        var input=Map.of(ChatRetryWait.BUDGET_KEY,new ChatRetryWait.Budget());
        try(var first=wrapper.open(input,()->false,deadline())) {first.next(List.of("search_products"));}
        try(var second=wrapper.open(input,()->false,deadline())) {assertThatThrownBy(()->second.next(List.of("search_products"))).isInstanceOf(ProviderQuotaGuard.QuotaException.class);}
        assertThat(permits).hasValue(3);verify(quota,times(1)).complete(any(),eq(12L));
    }
    private final ObjectMapper json=new ObjectMapper();
    private final ChatFreeOnlyPolicy policy=mock(ChatFreeOnlyPolicy.class);
    private final ProviderQuotaGuard quota=mock(ProviderQuotaGuard.class);
    private final ProviderQuotaGuard.Limits limits=new ProviderQuotaGuard.Limits(30,8000,1000,200000,Duration.ofMinutes(2));
    private final ChatProviderProfile profile=profile("groq","openai/gpt-oss-120b");
    private final List<Map<String,Object>> events=new CopyOnWriteArrayList<>();
    private final ChatUsageRecorder recorder=new ChatUsageRecorder(json,events::add);

    private GuardedChatModel wrapper(ChatModel model) {
        when(quota.reserve(anyString(),anyString(),any(),anyLong())).thenAnswer(invocation->
                new ProviderQuotaGuard.Reservation(UUID.randomUUID().toString(),"receipt","minute","day",invocation.getArgument(3),1000));
        return new GuardedChatModel(model,profile,policy,quota,limits,"account",recorder);
    }

    @Test void modelCloseAlsoClosesEligibilityOnceWhenTheDelegateFails() {
        class ClosingModel implements ChatModel,AutoCloseable {
            public NativeTurn open(Object input,java.util.function.BooleanSupplier cancelled,long deadline){throw new UnsupportedOperationException();}
            public void close(){throw new IllegalStateException("fixture close failure");}
        }
        var wrapper=wrapper(new ClosingModel());
        assertThatThrownBy(wrapper::close).isInstanceOf(IllegalStateException.class);
        wrapper.close();
        verify(policy,times(1)).close();
    }

    @Test void completionAndCloseEmitOneTurnSummaryAndReconcileMeasuredZero() {
        var raw=new FakeTurn(List.of(new ChatGeneration.Usage(10L,5L,2L,null,15L),new ChatGeneration.Usage(0L,0L,null,null,0L)));
        var wrapper=wrapper((input,cancelled,deadline)->raw);
        var turn=wrapper.open(Map.of("_turnId",UUID.randomUUID()),()->false,deadline());
        turn.next(List.of("understand_turn"));turn.next(List.of("finish_consultation"));turn.completed(true);turn.close();turn.close();
        var summaries=events.stream().filter(e->e.get("event").equals("turn")).toList();
        assertThat(summaries).hasSize(1);
        assertThat(summaries.getFirst()).containsEntry("requests",2L).containsEntry("knownTokens",15L)
                .containsEntry("requestsMissingUsage",0L).containsEntry("success",true);
        verify(quota,times(2)).reserve(eq("groq:account"),eq(profile.model()),eq(limits),eq(628L));
        verify(quota).complete(any(),eq(15L));verify(quota).complete(any(),eq(0L));
        verify(quota,never()).transition(anyString(),anyString(),eq(ProviderQuotaGuard.State.AVAILABLE),any());
    }
    @Test void explicitlyCorrectedArgumentsCanCompleteButStillCountBothRequests() {
        var count=new AtomicInteger();
        var raw=new FakeTurn(List.of(ChatGeneration.Usage.unknown(),ChatGeneration.Usage.unknown())) {
            public List<ChatModel.Call> next(List<String> allowed) {
                var calls=super.next(allowed);
                if(count.incrementAndGet()==1)throw new ChatRejectedToolCalls(calls,AiChatTypes.invalid("ARGUMENTS_SET_REQUIRES_VALUE"));
                return calls;
            }
        };
        var model=wrapper((i,c,d)->raw);
        try(var turn=model.open(Map.of(),()->false,deadline())) {
            var rejected=catchThrowableOfType(()->turn.next(List.of("understand_turn")),ChatRejectedToolCalls.class);
            turn.respond(rejected.calls().getFirst(),Map.of("error","INVALID_TOOL_ARGUMENTS"));
            turn.next(List.of("understand_turn"));turn.completed(true);
        }
        assertThat(events.getLast()).containsEntry("requests",2L).containsEntry("success",true).containsEntry("errorCategory",null);
        verify(quota,times(2)).complete(any(),isNull());verify(quota,never()).transition(anyString(),anyString(),any(),any());
    }

    @Test void missingUsageRetainsItsReservationAndIsNotReportedAsZero() {
        var wrapper=wrapper((input,cancelled,deadline)->new FakeTurn(List.of(ChatGeneration.Usage.unknown())));
        try(var turn=wrapper.open(Map.of(),()->false,deadline())) {turn.next(List.of("search_products"));turn.completed(true);}
        verify(quota).complete(any(),isNull());
        var request=events.stream().filter(e->e.get("event").equals("request")).findFirst().orElseThrow();
        assertThat(request).containsEntry("usageAvailable",false).containsEntry("totalTokens",null);
        assertThat(events.getLast()).containsEntry("requestsMissingUsage",1L).containsEntry("knownTokens",0L);
    }

    @Test void aPreflightRejectionDoesNotCallTheProviderOrIncrementRequests() {
        var calls=new AtomicInteger();var wrapper=wrapper((input,cancelled,deadline)->new FakeTurn(List.of()) {
            public List<ChatModel.Call> next(List<String> allowed){calls.incrementAndGet();return List.of();}
        });
        doThrow(new ChatProviderException(503,ChatProviderException.Category.CONFIGURATION,null)).when(policy).verify(any(),anyLong());
        try(var turn=wrapper.open(Map.of(),()->false,deadline())) {
            assertThatThrownBy(()->turn.next(List.of("search_products"))).isInstanceOf(ChatProviderException.class);
        }
        assertThat(calls.get()).isZero();verifyNoInteractions(quota);
        assertThat(events).hasSize(1);assertThat(events.getFirst()).containsEntry("requests",0L).containsEntry("success",false);
    }

    @Test void confirmingEligibilityAfterARejectionDoesNotInheritAPoisonedCircuit() {
        var confirmed=new java.util.concurrent.atomic.AtomicBoolean();
        doAnswer(invocation->{
            if(!confirmed.get())throw new ChatProviderException(503,ChatProviderException.Category.CONFIGURATION,null);
            return null;
        }).when(policy).verify(any(),anyLong());
        var wrapper=wrapper((input,cancelled,deadline)->new FakeTurn(List.of(new ChatGeneration.Usage(10L,5L,null,null,15L))));
        try(var turn=wrapper.open(Map.of(),()->false,deadline())) {
            assertThatThrownBy(()->turn.next(List.of("search_products"))).isInstanceOf(ChatProviderException.class);
        }
        verifyNoInteractions(quota);
        confirmed.set(true);
        try(var turn=wrapper.open(Map.of(),()->false,deadline())) {
            assertThat(turn.next(List.of("search_products"))).hasSize(1);turn.completed(true);
        }
        verify(quota,times(1)).reserve(anyString(),anyString(),any(),anyLong());
        verify(quota,never()).transition(anyString(),anyString(),any(),any());
        assertThat(events.getLast()).containsEntry("success",true).containsEntry("requests",1L);
    }

    @Test void quotaRejectionBlocksBeforeDelegationAndDoesNotOverwriteTheCircuit() {
        var raw=spy(new FakeTurn(List.of()));var wrapper=wrapper((input,cancelled,deadline)->raw);
        when(quota.reserve(anyString(),anyString(),any(),anyLong())).thenThrow(new ProviderQuotaGuard.QuotaException(
                ProviderQuotaGuard.State.QUOTA_EXHAUSTED,Duration.ofHours(1),"PROVIDER_QUOTA_BLOCKED"));
        try(var turn=wrapper.open(Map.of(),()->false,deadline())) {
            assertThatThrownBy(()->turn.next(List.of("search_products"))).isInstanceOf(ProviderQuotaGuard.QuotaException.class);
        }
        verify(raw,never()).next(anyList());verify(quota,never()).transition(anyString(),anyString(),any(),any());
        assertThat(events.getLast()).containsEntry("requests",0L).containsEntry("success",false);
    }

    @Test void providerRateLimitOpensSharedCircuitWithItsRetryAfterAndRecordsUnknownUsage() {
        var wrapper=wrapper((input,cancelled,deadline)->new FakeTurn(List.of()) {
            public List<ChatModel.Call> next(List<String> allowed){throw new ChatProviderException(429,ChatProviderException.Category.RATE_LIMIT,Duration.ofSeconds(42));}
        });
        try(var turn=wrapper.open(Map.of(),()->false,deadline())) {
            assertThatThrownBy(()->turn.next(List.of("search_products"))).isInstanceOf(ChatProviderException.class);
        }
        verify(quota).transition("groq:account",profile.model(),ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofSeconds(42));
        verify(quota).complete(any(),isNull());assertThat(events.getLast()).containsEntry("requests",1L).containsEntry("requestsMissingUsage",1L);
    }

    @Test void authenticationAndPaymentFailuresDisableAdmissionWithoutRetry() {
        for(var category:List.of(ChatProviderException.Category.AUTH,ChatProviderException.Category.PAYMENT)) {
            var wrapper=wrapper((input,cancelled,deadline)->new FakeTurn(List.of()) {
                public List<ChatModel.Call> next(List<String> allowed){throw new ChatProviderException(401,category,null);}
            });
            try(var turn=wrapper.open(Map.of(),()->false,deadline())) {
                assertThatThrownBy(()->turn.next(List.of("search_products"))).isInstanceOf(ChatProviderException.class);
            }
        }
        verify(quota).transition("groq:account",profile.model(),ProviderQuotaGuard.State.AUTH_FAILED,Duration.ZERO);
        verify(quota).transition("groq:account",profile.model(),ProviderQuotaGuard.State.DISABLED,Duration.ZERO);
    }

    @Test void openRouterFreeModelsUseOneSharedQuotaBucket() {
        when(quota.reserve(anyString(),anyString(),any(),anyLong())).thenReturn(new ProviderQuotaGuard.Reservation("id","receipt","minute","day",1000,1000));
        for(String model:List.of("google/gemma-4-31b-it:free","nvidia/nemotron-3.5-lightning:free")) {
            var wrapper=new GuardedChatModel((input,cancelled,deadline)->new FakeTurn(List.of(ChatGeneration.Usage.unknown())),
                    profile("openrouter",model),policy,quota,limits,"account",recorder);
            try(var turn=wrapper.open(Map.of(),()->false,deadline())){turn.next(List.of("search_products"));}
        }
        verify(quota,times(2)).reserve(eq("openrouter:account"),eq("free-models-shared"),eq(limits),eq(628L));
    }

    @Test void simultaneousTurnsKeepUsageAndTurnIdsIsolated()throws Exception {
        var wrapper=wrapper((input,cancelled,deadline)->new FakeTurn(List.of(new ChatGeneration.Usage(
                (Long)((Map<?,?>)input).get("fixtureTokens"),2L,null,null,null))));
        UUID first=UUID.randomUUID(),second=UUID.randomUUID();
        try(var workers=Executors.newFixedThreadPool(2)) {
            var tasks=new ArrayList<java.util.concurrent.Future<?>>();
            tasks.add(workers.submit(()->run(wrapper,first,10L)));tasks.add(workers.submit(()->run(wrapper,second,100L)));
            for(var task:tasks)task.get(5,TimeUnit.SECONDS);
        }
        var summaries=events.stream().filter(e->e.get("event").equals("turn")).toList();
        assertThat(summaries).hasSize(2);
        assertThat(summaries.stream().filter(e->e.get("turnId").equals(first.toString())).findFirst().orElseThrow()).containsEntry("knownTokens",12L).containsEntry("requests",1L);
        assertThat(summaries.stream().filter(e->e.get("turnId").equals(second.toString())).findFirst().orElseThrow()).containsEntry("knownTokens",102L).containsEntry("requests",1L);
    }

    @Test void metadataFromThePreviousGenerationCannotBeCountedAgainAfterFailure() {
        var raw=new FakeTurn(List.of(new ChatGeneration.Usage(10L,2L,null,null,12L))) {
            int attempts;
            public List<ChatModel.Call> next(List<String> allowed) {
                if(attempts++>0)throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);
                return super.next(allowed);
            }
        };
        var wrapper=wrapper((input,cancelled,deadline)->raw);
        try(var turn=wrapper.open(Map.of(),()->false,deadline())) {
            turn.next(List.of("search_products"));
            assertThatThrownBy(()->turn.next(List.of("finish_consultation"))).isInstanceOf(ChatProviderException.class);
        }
        assertThat(events.getLast()).containsEntry("knownTokens",12L).containsEntry("requestsMissingUsage",1L).containsEntry("success",false);
        verify(quota).complete(any(),eq(12L));verify(quota).complete(any(),isNull());
    }

    private static void run(GuardedChatModel wrapper,UUID id,long tokens) {
        try(var turn=wrapper.open(Map.of("_turnId",id,"fixtureTokens",tokens),()->false,deadline())) {
            turn.next(List.of("search_products"));turn.completed(true);
        }
    }
    private static long deadline(){return System.nanoTime()+TimeUnit.SECONDS.toNanos(10);}
    private static ChatProviderProfile profile(String provider,String model) {
        return new ChatProviderProfile(provider,URI.create(provider.equals("groq")?"https://api.groq.com/openai/v1":"https://openrouter.ai/api/v1"),
                "fixture-credential",model,128,Duration.ofSeconds(5),131072,null);
    }
    private static class FakeTurn implements ChatModel.NativeTurn {
        private final List<ChatGeneration.Usage> usages;
        private int index;
        private ChatGeneration generation=ChatGeneration.unknown();
        FakeTurn(List<ChatGeneration.Usage> usages){this.usages=usages;}
        public List<ChatModel.Call> next(List<String> allowed) {
            var usage=usages.get(index++);generation=new ChatGeneration("groq","openai/gpt-oss-120b","openai/gpt-oss-120b",usage,"tool_calls","request-fixture");
            return List.of(new ChatModel.Call("call-"+index,allowed.getFirst(),new ObjectMapper().createObjectNode()));
        }
        public void respond(ChatModel.Call call,Object result) {}
        public ChatGeneration lastGeneration(){return generation;}
        public long inputTokenEstimate(List<String> allowed){return 500;}
    }
}
