package com.conglapdev.fashionecommerce.chat;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.*;

/** Coordinates fresh native attempts. Business checkpoints belong to the request-local service. */
final class ChatProviderRegistry implements ChatModel, AutoCloseable {
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(ChatProviderRegistry.class);
    record Entry(String provider, ChatModel model, Supplier<ProviderQuotaGuard.State> circuit,Supplier<ProviderQuotaGuard.Availability> availability) {
        Entry(String provider,ChatModel model,Supplier<ProviderQuotaGuard.State> circuit) {
            this(provider,model,circuit,()->new ProviderQuotaGuard.Availability(circuit.get(),Duration.ZERO));
        }
    }
    private record Deferred(Entry entry,Duration delay) {}
    private final List<Entry> entries;

    ChatProviderRegistry(List<Entry> entries) {
        if(entries.isEmpty())throw new IllegalArgumentException("Provider registry is empty");
        this.entries=List.copyOf(entries);
        log.info("Chat provider registry configured providers={}",providers());
    }
    List<String> providers(){return entries.stream().map(Entry::provider).toList();}

    <T> T execute(UUID turnId,BooleanSupplier cancelled,long deadline,Function<ChatModel,T> attempt) {
        RuntimeException last=null;
        String previous=null;
        var waitBudget=new ChatRetryWait.Budget();
        var scheduled=new ArrayList<>(entries);var deferred=new ArrayList<Deferred>();boolean waited=false;
        for(int index=0;index<scheduled.size();index++) {
            var entry=scheduled.get(index);
            check(cancelled,deadline);
            var tracked=new Attempt(entry.model(),waitBudget);
            try {
                var availability=entry.availability().get();var state=availability.state();
                if(state!=ProviderQuotaGuard.State.AVAILABLE) {
                    if(!waited&&Set.of(ProviderQuotaGuard.State.RATE_LIMITED,ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE).contains(state)&&ChatRetryWait.eligible(availability.retryAfter(),deadline))
                        deferred.add(new Deferred(entry,availability.retryAfter()));
                    throw new ProviderQuotaGuard.QuotaException(state,availability.retryAfter(),"PROVIDER_CIRCUIT_OPEN");
                }
                check(cancelled,deadline);
                if(previous!=null)log.info("Chat provider fallback turnId={} from={} to={} reason={}",turnId,previous,entry.provider(),ChatFailure.code(last));
                return attempt.apply(tracked);
            } catch(RuntimeException failure) {
                if(tracked.completed||!recoverable(failure))throw failure;
                last=failure;previous=entry.provider();
            }
            if(index==scheduled.size()-1&&!waited&&!deferred.isEmpty()) {
                var candidate=deferred.stream().min(Comparator.comparing(Deferred::delay)).orElseThrow();waited=true;
                check(cancelled,deadline);var current=candidate.entry().availability().get();
                if(current.state()==ProviderQuotaGuard.State.AVAILABLE)scheduled.add(candidate.entry());
                else if(Set.of(ProviderQuotaGuard.State.RATE_LIMITED,ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE).contains(current.state())&&ChatRetryWait.eligible(current.retryAfter(),deadline)&&waitBudget.take()) {
                    log.info("Chat provider short wait turnId={} provider={} retryAfterMs={}",turnId,candidate.entry().provider(),current.retryAfter().toMillis());
                    if(ChatRetryWait.await(current.retryAfter(),deadline,cancelled))scheduled.add(candidate.entry());
                }
            }
        }
        throw Objects.requireNonNull(last);
    }

    static boolean recoverable(RuntimeException failure) {
        for(Throwable cause=failure;cause!=null;cause=cause.getCause())
            if(cause instanceof CancellationException||cause instanceof AiChatTypes.InvalidResponseException)return false;
        if(failure instanceof ProviderQuotaGuard.QuotaException quota)
            return Set.of(ProviderQuotaGuard.State.RATE_LIMITED,ProviderQuotaGuard.State.QUOTA_EXHAUSTED,
                    ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE).contains(quota.state());
        for(Throwable cause=failure;cause!=null;cause=cause.getCause()) {
            if(cause instanceof java.net.http.HttpTimeoutException||cause instanceof java.net.SocketTimeoutException)return true;
            if(cause instanceof ChatProviderException provider)
                return provider.toolGenerationFailed()||provider.providerRequestRejected()||Set.of(ChatProviderException.Category.RATE_LIMIT,ChatProviderException.Category.QUOTA,
                        ChatProviderException.Category.TIMEOUT,ChatProviderException.Category.UNAVAILABLE).contains(provider.category());
        }
        Integer status=ChatFailure.providerStatus(failure);
        return status!=null&&Set.of(408,429,503,504).contains(status);
    }

    private static void check(BooleanSupplier cancelled,long deadline) {
        if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new CancellationException();
        if(System.nanoTime()>=deadline)throw new ChatProviderException(408,ChatProviderException.Category.TIMEOUT,null);
    }

    // Single-provider consumers (e.g. frozen evaluation) retain their explicit selection.
    @Override public NativeTurn open(Object input,BooleanSupplier cancelled,long deadline) {
        return entries.getFirst().model().open(input,cancelled,deadline);
    }
    @Override public void close() {
        RuntimeException failure=null;
        for(var entry:entries)if(entry.model() instanceof AutoCloseable resource) {
            try {resource.close();}
            catch(Exception error){if(failure==null)failure=new IllegalStateException("Provider cleanup failed",error);else failure.addSuppressed(error);}
        }
        if(failure!=null)throw failure;
    }

    private static final class Attempt implements ChatModel {
        private final ChatModel delegate;
        private final ChatRetryWait.Budget waitBudget;
        private boolean completed;
        Attempt(ChatModel delegate,ChatRetryWait.Budget waitBudget){this.delegate=delegate;this.waitBudget=waitBudget;}
        public NativeTurn open(Object input,BooleanSupplier cancelled,long deadline) {
            Object scoped=input;
            if(delegate instanceof GuardedChatModel&&input instanceof Map<?,?> values) {
                var fields=new LinkedHashMap<Object,Object>(values);fields.put(ChatRetryWait.BUDGET_KEY,waitBudget);scoped=fields;
            }
            var inner=delegate.open(scoped,cancelled,deadline);
            return new NativeTurn() {
                public List<Call> next(List<String> allowed){return inner.next(allowed);}
                public void respond(Call call,Object result){inner.respond(call,result);}
                public int remainingGenerations(){return inner.remainingGenerations();}
                public Map<String,Integer> lastUsage(){return inner.lastUsage();}
                public ChatGeneration lastGeneration(){return inner.lastGeneration();}
                public long inputTokenEstimate(List<String> allowed){return inner.inputTokenEstimate(allowed);}
                public void completed(boolean success){if(success)completed=true;inner.completed(success);}
                public void close(){inner.close();}
            };
        }
    }
}
