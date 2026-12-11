package com.conglapdev.fashionecommerce.chat;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** One provider for the entire turn; admission and accounting wrap each generation. */
public final class GuardedChatModel implements ChatModel,AutoCloseable {
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(GuardedChatModel.class);
    private final ChatModel delegate;
    private final ChatProviderProfile profile;
    private final ChatFreeOnlyPolicy eligibility;
    private final ProviderQuotaGuard quota;
    private final ProviderQuotaGuard.Limits limits;
    private final String group,quotaModel;
    private final ChatUsageRecorder recorder;
    private final AtomicBoolean modelClosed=new AtomicBoolean();

    public GuardedChatModel(ChatModel delegate,ChatProviderProfile profile,ChatFreeOnlyPolicy eligibility,
                            ProviderQuotaGuard quota,ProviderQuotaGuard.Limits limits,String accountGroup,ChatUsageRecorder recorder) {
        this.delegate=Objects.requireNonNull(delegate);this.profile=Objects.requireNonNull(profile);
        this.eligibility=Objects.requireNonNull(eligibility);this.quota=Objects.requireNonNull(quota);this.limits=Objects.requireNonNull(limits);
        if(accountGroup==null||accountGroup.isBlank())throw new IllegalArgumentException("Missing quota account group");
        this.group=profile.provider()+":"+accountGroup;
        this.quotaModel=profile.provider().equals("openrouter")?"free-models-shared":profile.model();
        this.recorder=Objects.requireNonNull(recorder);
    }

    @Override public NativeTurn open(Object input,BooleanSupplier cancelled,long deadlineNanos) {
        var turnId=ChatInputs.turnId(input);long opened=System.nanoTime();
        var waitBudget=input instanceof Map<?,?> values&&values.get(ChatRetryWait.BUDGET_KEY) instanceof ChatRetryWait.Budget supplied?supplied:new ChatRetryWait.Budget();
        Object nativeInput=input;
        if(input instanceof Map<?,?> values&&values.containsKey(ChatRetryWait.BUDGET_KEY)) {
            var clean=new java.util.LinkedHashMap<Object,Object>(values);clean.remove(ChatRetryWait.BUDGET_KEY);nativeInput=clean;
        }
        if(modelClosed.get())throw new IllegalStateException("Chat provider is closed");
        final NativeTurn inner;
        try{inner=delegate.open(nativeInput,cancelled,deadlineNanos);}
        catch(RuntimeException failure){recorder.turn(turnId,profile,0,0,0,elapsed(opened),0,false,ChatFailure.code(failure));throw failure;}
        return new NativeTurn() {
            final AtomicBoolean closed=new AtomicBoolean(),inFlight=new AtomicBoolean(),summaryRecorded=new AtomicBoolean(),completed=new AtomicBoolean();
            long requests,knownTokens,missingUsage,toolCalls;
            volatile String turnError;
            boolean rejectedArguments;
            boolean admissionWaited;

            @Override public List<Call> next(List<String> allowed) {
                if(!inFlight.compareAndSet(false,true))throw new IllegalStateException("Concurrent generation in one turn");
                try {
                    check();eligibility.verify(cancelled,deadlineNanos);check();
                    long estimate=inner.inputTokenEstimate(allowed);
                    if(estimate<0)throw new ChatProviderException(503,ChatProviderException.Category.CONFIGURATION,null);
                    long reservationEstimate=Math.addExact(estimate,profile.maxOutputTokens());
                    if(reservationEstimate>profile.contextLimit())throw AiChatTypes.invalid("MODEL_CONTEXT_LIMIT");
                    ProviderQuotaGuard.Reservation reservation;
                    try {reservation=quota.reserve(group,quotaModel,limits,reservationEstimate);}
                    catch(ProviderQuotaGuard.QuotaException limited) {
                        if(admissionWaited||limited.state()!=ProviderQuotaGuard.State.RATE_LIMITED||!ChatRetryWait.eligible(limited.retryAfter(),deadlineNanos)||!waitBudget.take())throw limited;
                        admissionWaited=true;
                        log.info("Chat quota short wait turnId={} provider={} retryAfterMs={}",turnId,profile.provider(),limited.retryAfter().toMillis());
                        if(!ChatRetryWait.await(limited.retryAfter(),deadlineNanos,cancelled))throw limited;
                        check();reservation=quota.reserve(group,quotaModel,limits,reservationEstimate);
                    }
                    check();
                    return generate(allowed,reservation,reservationEstimate);
                } catch(RuntimeException failure) {
                    rejectedArguments=failure instanceof ChatRejectedToolCalls;
                    if(failure instanceof ProviderQuotaGuard.QuotaException quotaFailure) {
                        String reason=Objects.toString(quotaFailure.getMessage(),"");
                        log.info("Chat provider admission rejected turnId={} provider={} state={} reason={} retryAfterMs={}",
                                turnId,profile.provider(),quotaFailure.state(),
                                reason.matches("PROVIDER_[A-Z_]{1,80}")?reason:"PROVIDER_ADMISSION_FAILED",quotaFailure.retryAfter().toMillis());
                    }
                    turnError=ChatFailure.code(failure);throw failure;
                } finally {inFlight.set(false);finishSummary();}
            }

            private List<Call> generate(List<String> allowed,ProviderQuotaGuard.Reservation reservation,long estimate) {
                var before=inner.lastGeneration();long started=System.nanoTime();requests++;
                List<Call> calls=List.of();RuntimeException failure=null,providerFailure=null;
                try{calls=inner.next(allowed);toolCalls+=calls.size();}
                catch(RuntimeException failureFromProvider){failure=failureFromProvider;providerFailure=failureFromProvider;}
                var metadata=inner.lastGeneration();
                if(metadata==null||metadata==before)metadata=ChatGeneration.unknown();
                Long actual=ChatUsageRecorder.actualTotal(metadata.usage());
                knownTokens=Math.addExact(knownTokens,ChatUsageRecorder.knownTokens(metadata.usage()));
                if(actual==null)missingUsage++;
                try{quota.complete(reservation,actual);}
                catch(RuntimeException reconciliationFailure){if(failure==null)failure=reconciliationFailure;}
                String error=failure==null?null:ChatFailure.code(failure);
                recorder.request(turnId,(int)requests,phase(allowed,calls),profile,metadata,elapsed(started),calls.size(),error,estimate,
                        failure==null?null:ChatFailure.providerStatus(failure),failure==null?null:ChatFailure.diagnostic(failure));
                if(providerFailure!=null)openCircuit(providerFailure);
                if(failure!=null)throw failure;
                return calls;
            }

            @Override public void respond(Call call,Object result){
                try{check();inner.respond(call,result);}catch(RuntimeException failure){turnError=ChatFailure.code(failure);throw failure;}
            }
            @Override public int remainingGenerations(){return inner.remainingGenerations();}
            @Override public Map<String,Integer> lastUsage(){return inner.lastUsage();}
            @Override public ChatGeneration lastGeneration(){return inner.lastGeneration();}
            @Override public long inputTokenEstimate(List<String> allowed){return inner.inputTokenEstimate(allowed);}
            @Override public void completed(boolean success){inner.completed(success);if(success&&rejectedArguments&&"CHAT_INVALID_RESPONSE".equals(turnError))turnError=null;completed.set(success);}
            @Override public void close() {
                if(closed.compareAndSet(false,true)) {
                    try{inner.close();}catch(RuntimeException failure){turnError=ChatFailure.code(failure);throw failure;}
                    finally{finishSummary();}
                }
            }
            private void finishSummary() {
                if(closed.get()&&!inFlight.get()&&summaryRecorded.compareAndSet(false,true))
                    recorder.turn(turnId,profile,requests,knownTokens,missingUsage,elapsed(opened),toolCalls,completed.get()&&turnError==null,turnError);
            }
            private void check() {
                if(closed.get()||cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new CancellationException();
                if(System.nanoTime()>=deadlineNanos)throw new ChatProviderException(408,ChatProviderException.Category.TIMEOUT,null);
            }
        };
    }

    void verifyConfiguration() { eligibility.verifyConfiguration(); }
    ProviderQuotaGuard.State circuitState() {
        eligibility.verifyConfiguration();
        return quota.state(group,quotaModel);
    }
    ProviderQuotaGuard.Availability circuitAvailability() {
        eligibility.verifyConfiguration();return quota.availability(group,quotaModel);
    }

    private void openCircuit(RuntimeException failure) {
        if(failure instanceof ProviderQuotaGuard.QuotaException||failure instanceof CancellationException)return;
        ChatProviderException provider=findProviderFailure(failure);
        if(provider==null) {
            Integer status=ChatFailure.providerStatus(failure);
            if(status==null)return;
            var category=switch(status){case 401,403->ChatProviderException.Category.AUTH;case 402->ChatProviderException.Category.PAYMENT;
                case 408,504->ChatProviderException.Category.TIMEOUT;case 429->dailyQuota(failure)?ChatProviderException.Category.QUOTA:ChatProviderException.Category.RATE_LIMIT;
                case 400,404->ChatProviderException.Category.BAD_REQUEST;default->ChatProviderException.Category.UNAVAILABLE;};
            provider=new ChatProviderException(status,category,null);
        }
        ProviderQuotaGuard.State state=switch(provider.category()) {
            case AUTH->ProviderQuotaGuard.State.AUTH_FAILED;
            case PAYMENT,CONFIGURATION->ProviderQuotaGuard.State.DISABLED;
            case QUOTA->ProviderQuotaGuard.State.QUOTA_EXHAUSTED;
            case RATE_LIMIT->ProviderQuotaGuard.State.RATE_LIMITED;
            case BAD_REQUEST->provider.status()==404?ProviderQuotaGuard.State.DISABLED:ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE;
            case TIMEOUT,UNAVAILABLE->ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE;
        };
        Duration wait=provider.retryAfter();
        if(state==ProviderQuotaGuard.State.AUTH_FAILED||state==ProviderQuotaGuard.State.DISABLED)wait=Duration.ZERO;
        else if(wait==null||wait.isZero()||wait.isNegative())wait=state==ProviderQuotaGuard.State.QUOTA_EXHAUSTED?Duration.ofDays(1)
                :state==ProviderQuotaGuard.State.RATE_LIMITED?Duration.ofMinutes(1)
                :provider.status()==503||provider.toolGenerationFailed()||provider.providerRequestRejected()?Duration.ofSeconds(8):Duration.ofSeconds(30);
        if(wait.compareTo(Duration.ofDays(7))>0)wait=Duration.ofDays(7);
        try{quota.transition(group,quotaModel,state,wait);}catch(ProviderQuotaGuard.QuotaException unavailable){ /* Subsequent admission still fails closed. */ }
    }
    private static ChatProviderException findProviderFailure(Throwable failure) {
        for(Throwable cause=failure;cause!=null;cause=cause.getCause())if(cause instanceof ChatProviderException provider)return provider;
        return null;
    }
    private static boolean dailyQuota(Throwable failure) {
        for(Throwable cause=failure;cause!=null;cause=cause.getCause()) {
            String detail=Objects.toString(cause.getMessage(),"").toLowerCase(java.util.Locale.ROOT);
            if(detail.contains("per day")||detail.contains("per_day")||detail.contains("daily")||detail.contains("limit: 0"))return true;
        }
        return false;
    }
    private static String phase(List<String> allowed,List<Call> calls) {
        String name=calls.size()==1?calls.getFirst().name():allowed.size()==1?allowed.getFirst():"";
        return switch(name){case "understand_turn"->"UNDERSTAND";case "browse_catalog_overview"->"BROWSE";case "search_products"->"SEARCH";
            case "get_product_details"->"DETAILS";case "finish_consultation"->"FINISH";default->"CONSULTATION";};
    }
    private static long elapsed(long started){return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-started);}
    @Override public void close() {
        if(!modelClosed.compareAndSet(false,true))return;
        try {
            if(delegate instanceof AutoCloseable lifecycle)lifecycle.close();
        } catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("Chat provider close failed");}
        finally{eligibility.close();}
    }
}
