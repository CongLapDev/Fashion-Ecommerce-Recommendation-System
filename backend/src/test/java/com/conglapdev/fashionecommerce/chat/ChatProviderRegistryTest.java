package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;

class ChatProviderRegistryTest {
    @Test void shortMinuteWaitOnlyRevisitsASkippedProviderAndRespectsCancellation() {
        var checks=new AtomicInteger();var attempts=new AtomicInteger();
        ChatModel unused=(i,c,d)->{throw new AssertionError();};
        var entry=new ChatProviderRegistry.Entry("gemini",unused,()->ProviderQuotaGuard.State.RATE_LIMITED,
                ()->checks.incrementAndGet()<=2?new ProviderQuotaGuard.Availability(ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofMillis(20)):
                        new ProviderQuotaGuard.Availability(ProviderQuotaGuard.State.AVAILABLE,Duration.ZERO));
        try(var registry=new ChatProviderRegistry(List.of(entry))) {
            String result=registry.execute(UUID.randomUUID(),()->false,deadline(),m->{attempts.incrementAndGet();return "ready";});
            assertThat(result).isEqualTo("ready");
            assertThat(attempts).hasValue(1);
        }
        var cancellations=new AtomicInteger();
        var blocked=new ChatProviderRegistry.Entry("gemini",unused,()->ProviderQuotaGuard.State.RATE_LIMITED,
                ()->new ProviderQuotaGuard.Availability(ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofMillis(20)));
        try(var registry=new ChatProviderRegistry(List.of(blocked))) {
            assertThatThrownBy(()->registry.execute(UUID.randomUUID(),()->cancellations.incrementAndGet()>=4,deadline(),m->{throw new AssertionError();})).isInstanceOf(CancellationException.class);
        }
    }
    private long deadline(){return System.nanoTime()+Duration.ofSeconds(5).toNanos();}
    private ChatProviderRegistry.Entry entry(String name,ChatModel model){return new ChatProviderRegistry.Entry(name,model,()->ProviderQuotaGuard.State.AVAILABLE);}
    private RuntimeException limited(){return new ProviderQuotaGuard.QuotaException(ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofSeconds(1),"PROVIDER_QUOTA_BLOCKED");}

    @Test void validatedSkirtCheckpointResumesFreshConsultationWithoutUnderstandingAgain() {
        var f=new AiV5Fixture();f.add("skirt","chan-vay","Skirt",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.FEMALE,"M","Blue",300000,null);
        var closed=new AtomicBoolean();var primaryCalls=new AtomicInteger();var backupCalls=new AtomicInteger();var deadlines=new ArrayList<Long>();
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"SKIRT","fixture")),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
        ChatModel primary=(input,cancelled,deadline)-> {
            deadlines.add(deadline);
            return new ChatModel.NativeTurn() {
                public List<ChatModel.Call> next(List<String> allowed) {
                    if(primaryCalls.incrementAndGet()>1) {f.reprice("skirt","310000");throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);}
                    return List.of(new ChatModel.Call("primary-need","understand_turn",f.json.valueToTree(patch)));
                }
                public void respond(ChatModel.Call call,Object result){}
                public void close(){closed.set(true);}
            };
        };
        ChatModel backup=(input,cancelled,deadline)-> {
            assertThat(closed).isTrue();deadlines.add(deadline);
            var initial=f.json.valueToTree(input);
            assertThat(initial.path("understoodByServer").asBoolean()).isTrue();
            assertThat(initial.path("state").path("revision").asInt()).isEqualTo(1);
            assertThat(initial.path("state").path("need").path("productType").asText()).isEqualTo("SKIRT");
            assertThat(initial.toString()).doesNotContain("primary-need","supportedTypes","currentMessageSources");
            assertThat(initial.path("currentShopEvidence").path("data").path("products").get(0).path("price").decimalValue()).isEqualByComparingTo("310000");
            return new ChatModel.NativeTurn() {
                public List<ChatModel.Call> next(List<String> allowed) {
                    backupCalls.incrementAndGet();assertThat(allowed).containsExactly("finish_consultation");
                    return List.of(new ChatModel.Call("backup-finish","finish_consultation",f.json.valueToTree(f.response(f.searched(f.need("productType",ProductType.SKIRT)),"skirt"))));
                }
                public void respond(ChatModel.Call call,Object result){throw new AssertionError("No primary call/history on backup");}
            };
        };
        try(var registry=new ChatProviderRegistry(List.of(entry("gemini",primary),entry("groq",backup)))) {
            var service=new ChatService(registry,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
            var original=ChatContracts.Session.empty();var answer=service.answer(null,f.request(),original,s->{},()->false);
            assertThat(answer.result().products()).extracting(p->p.productId()).containsExactly(f.rows.get("skirt").productId());
            assertThat(answer.result().products().getFirst().price()).isEqualByComparingTo("310000");
            assertThat(answer.session().aiState().revision()).isEqualTo(1);assertThat(answer.session().aiState().need().productType()).isEqualTo(ProductType.SKIRT);
            assertThat(original.aiState()).isNull();assertThat(primaryCalls).hasValue(2);assertThat(backupCalls).hasValue(1);
            assertThat(deadlines).hasSize(2);assertThat(deadlines.get(0)).isEqualTo(deadlines.get(1));assertThat(answer.degraded()).isFalse();
        }
    }

    @Test void badRequestInvalidResponseAuthAndConfigurationNeverFallback() {
        for(RuntimeException failure:List.of(new ChatProviderException(400,ChatProviderException.Category.BAD_REQUEST,null),
                invalid("INVALID_TEST_RESPONSE"),new ChatProviderException(401,ChatProviderException.Category.AUTH,null),
                new ChatProviderException(503,ChatProviderException.Category.CONFIGURATION,null))) {
            var backup=new AtomicInteger();
            ChatModel primary=(i,c,d)->{throw failure;};
            ChatModel secondary=(i,c,d)->{backup.incrementAndGet();throw new AssertionError();};
            try(var registry=new ChatProviderRegistry(List.of(entry("gemini",primary),entry("groq",secondary)))) {
                assertThatThrownBy(()->registry.execute(UUID.randomUUID(),()->false,deadline(),m->m.open(Map.of(),()->false,deadline())))
                        .isSameAs(failure);assertThat(backup).hasValue(0);
            }
        }
    }

    @Test void retryableProviderErrorsVisitEachProviderOnlyOnceAndExhaustList() {
        for(var category:List.of(ChatProviderException.Category.RATE_LIMIT,ChatProviderException.Category.QUOTA,
                ChatProviderException.Category.TIMEOUT,ChatProviderException.Category.UNAVAILABLE)) {
            var calls=new AtomicInteger();var failure=new ChatProviderException(503,category,null);
            ChatModel broken=(i,c,d)->{calls.incrementAndGet();throw failure;};
            try(var registry=new ChatProviderRegistry(List.of(entry("gemini",broken),entry("groq",broken)))) {
                assertThatThrownBy(()->registry.execute(UUID.randomUUID(),()->false,deadline(),m->m.open(Map.of(),()->false,deadline())))
                        .isSameAs(failure);assertThat(calls).hasValue(2);
            }
        }
    }

    @Test void openCircuitSkipsNativeOpenAndDoesNotResetCircuit() {
        var opens=new AtomicInteger();ChatModel forbidden=(i,c,d)->{opens.incrementAndGet();throw new AssertionError();};
        var unavailable=new ChatProviderRegistry.Entry("gemini",forbidden,()->ProviderQuotaGuard.State.RATE_LIMITED);
        try(var registry=new ChatProviderRegistry(List.of(unavailable,entry("groq",forbidden)))) {
            String result=registry.execute(UUID.randomUUID(),()->false,deadline(),m->"backup");
            assertThat(result).isEqualTo("backup");
            assertThat(opens).hasValue(0);
        }
    }

    @Test void allCircuitsOpenDoesNotCallModels() {
        ChatModel forbidden=(i,c,d)->{throw new AssertionError();};
        try(var registry=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",forbidden,()->ProviderQuotaGuard.State.QUOTA_EXHAUSTED),
                new ChatProviderRegistry.Entry("groq",forbidden,()->ProviderQuotaGuard.State.RATE_LIMITED),
                new ChatProviderRegistry.Entry("openrouter",forbidden,()->ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE)))) {
            assertThatThrownBy(()->registry.execute(UUID.randomUUID(),()->false,deadline(),m->m.open(Map.of(),()->false,deadline())))
                    .isInstanceOf(ProviderQuotaGuard.QuotaException.class);
        }
    }

    @Test void serverOnlyActionStillWorksWhenEveryProviderIsLimited() {
        var f=new AiV5Fixture();ChatModel forbidden=(i,c,d)->{throw new AssertionError();};
        var blocked=new ChatProviderRegistry.Entry("gemini",forbidden,()->{throw new AssertionError("No AI preflight for a server action");});
        try(var registry=new ChatProviderRegistry(List.of(blocked))) {
            var service=new ChatService(registry,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
            var action=new ChatContracts.Action("ASK_SIZE","Change size");
            var session=new ChatContracts.Session(List.of(),List.of(action),State.empty());
            var request=new ChatContracts.Request(UUID.randomUUID(),UUID.randomUUID(),action.label(),action.id());
            assertThat(service.answer(null,request,session,s->{},()->false).result().outcome()).isEqualTo(ChatContracts.Outcome.NEED_CLARIFICATION);
        }
    }

    @Test void nestedNetworkTimeoutCanFallbackButCancellationAfterFirstAttemptStopsIt() {
        assertThat(ChatProviderRegistry.recoverable(new IllegalStateException("network",new java.net.http.HttpTimeoutException("timeout")))).isTrue();
        assertThat(ChatProviderRegistry.recoverable(new IllegalStateException("network",new java.net.SocketTimeoutException()))).isTrue();
        var cancelled=new AtomicBoolean();var backupOpens=new AtomicInteger();
        ChatModel primary=(i,c,d)->{cancelled.set(true);throw limited();};
        ChatModel backup=(i,c,d)->{backupOpens.incrementAndGet();throw new AssertionError();};
        try(var registry=new ChatProviderRegistry(List.of(entry("gemini",primary),entry("groq",backup)))) {
            assertThatThrownBy(()->registry.execute(UUID.randomUUID(),cancelled::get,deadline(),m->m.open(Map.of(),cancelled::get,deadline())))
                    .isInstanceOf(CancellationException.class);assertThat(backupOpens).hasValue(0);
        }
    }

    @Test void primaryCannotConsumeDeadlineAndObtainAFreshDeadlineForBackup() {
        var attempts=new AtomicInteger();long end=System.nanoTime()+Duration.ofMillis(200).toNanos();
        ChatModel primary=(i,c,d)->{attempts.incrementAndGet();while(System.nanoTime()<end)Thread.onSpinWait();throw limited();};
        ChatModel backup=(i,c,d)->{throw new AssertionError("Deadline must be shared");};
        try(var registry=new ChatProviderRegistry(List.of(entry("gemini",primary),entry("groq",backup)))) {
            assertThatThrownBy(()->registry.execute(UUID.randomUUID(),()->false,end,m->m.open(Map.of(),()->false,end)))
                    .isInstanceOf(ChatProviderException.class);assertThat(attempts).hasValue(1);
        }
    }

    @Test void completedTurnIsNotRetriedEvenIfCloseFails() {
        var backup=new AtomicInteger();
        ChatModel primary=(i,c,d)->new ChatModel.NativeTurn() {
            public List<ChatModel.Call> next(List<String> allowed){return List.of();}
            public void respond(ChatModel.Call call,Object result){}
            public void close(){throw limited();}
        };
        ChatModel secondary=(i,c,d)->{backup.incrementAndGet();throw new AssertionError();};
        try(var registry=new ChatProviderRegistry(List.of(entry("gemini",primary),entry("groq",secondary)))) {
            assertThatThrownBy(()->registry.execute(UUID.randomUUID(),()->false,deadline(),m->{
                try(var turn=m.open(Map.of(),()->false,deadline())){turn.completed(true);return "done";}
            })).isInstanceOf(ProviderQuotaGuard.QuotaException.class);assertThat(backup).hasValue(0);
        }
    }

    @Test void cancellationAndExpiredDeadlineNeverOpenAnyTurn() {
        ChatModel forbidden=(i,c,d)->{throw new AssertionError();};
        try(var registry=new ChatProviderRegistry(List.of(entry("gemini",forbidden)))) {
            assertThatThrownBy(()->registry.execute(UUID.randomUUID(),()->true,deadline(),m->m.open(Map.of(),()->false,deadline())))
                    .isInstanceOf(CancellationException.class);
            assertThatThrownBy(()->registry.execute(UUID.randomUUID(),()->false,System.nanoTime()-1,m->m.open(Map.of(),()->false,deadline())))
                    .isInstanceOf(ChatProviderException.class);
        }
    }
}
