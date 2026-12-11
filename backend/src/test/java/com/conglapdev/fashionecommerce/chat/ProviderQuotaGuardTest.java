package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

class ProviderQuotaGuardTest {
    private final StringRedisTemplate redis=mock(StringRedisTemplate.class);
    private final ProviderQuotaGuard guard=new ProviderQuotaGuard(redis,Clock.systemUTC());
    private final ProviderQuotaGuard.Limits limits=new ProviderQuotaGuard.Limits(30,8000,1000,200000,Duration.ofMinutes(2));

    @Test void invalidLimitsAndEstimatesFailBeforeRedis() {
        assertThatThrownBy(()->new ProviderQuotaGuard.Limits(0,1,1,1,Duration.ofMinutes(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->new ProviderQuotaGuard.Limits(1,1,1,1,Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->guard.reserve("account","model",limits,-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->guard.reserve("","model",limits,1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->guard.transition("account","model",ProviderQuotaGuard.State.RATE_LIMITED,Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(redis);
    }

    @Test @SuppressWarnings({"unchecked","rawtypes"})
    void reservationIsOneAtomicScriptAndNeverIncludesAccountOrModelInKeys() {
        var arguments=new AtomicReference<Object[]>();var keys=new AtomicReference<List<String>>();
        doAnswer(invocation->{
            keys.set(invocation.getArgument(1));arguments.set((Object[])invocation.getRawArguments()[2]);
            return List.of("OK","original-minute-token-key","original-day-token-key","123456789");
        }).when(redis).execute(any(RedisScript.class),anyList(),any(Object[].class));
        var reservation=guard.reserve("account-sensitive","model-sensitive",limits,321);
        assertThat(reservation.reservedTokens()).isEqualTo(321);
        assertThat(reservation.expiresAtEpochMillis()).isEqualTo(123456789);
        assertThat(keys.get()).hasSize(2).allMatch(key->key.startsWith("chat:provider:{")&&!key.contains("account-sensitive")&&!key.contains("model-sensitive"));
        assertThat(arguments.get()).containsExactly(keys.get().getFirst().replace(":circuit",""),"321","30","8000","1000","200000","120000");
        verify(redis,times(1)).execute(any(RedisScript.class),anyList(),any(Object[].class));
    }

    @Test @SuppressWarnings({"unchecked","rawtypes"})
    void redisUnavailableFailsClosedWithoutExposingTheCauseMessage() {
        doThrow(new IllegalStateException("sensitive details")).when(redis).execute(any(RedisScript.class),anyList(),any(Object[].class));
        assertThatThrownBy(()->guard.reserve("account","model",limits,100)).isInstanceOfSatisfying(ProviderQuotaGuard.QuotaException.class,error->{
            assertThat(error.state()).isEqualTo(ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE);
            assertThat(error.retryAfter()).isEqualTo(Duration.ofSeconds(30));
            assertThat(error.getMessage()).isEqualTo("PROVIDER_QUOTA_STORE_UNAVAILABLE");
            assertThat(error.getCause()).isNull();
        });
    }

    @Test @SuppressWarnings({"unchecked","rawtypes"})
    void circuitAndPayloadRejectionsCarrySafeCategoryAndRetryDelay() {
        doReturn(List.of("BLOCKED","QUOTA_EXHAUSTED","45000")).when(redis).execute(any(RedisScript.class),anyList(),any(Object[].class));
        assertThatThrownBy(()->guard.reserve("account","model",limits,100)).isInstanceOfSatisfying(ProviderQuotaGuard.QuotaException.class,error->{
            assertThat(error.state()).isEqualTo(ProviderQuotaGuard.State.QUOTA_EXHAUSTED);
            assertThat(error.retryAfter()).isEqualTo(Duration.ofSeconds(45));
        });
        doReturn(List.of("PAYLOAD","RATE_LIMITED","0")).when(redis).execute(any(RedisScript.class),anyList(),any(Object[].class));
        assertThatThrownBy(()->guard.reserve("account","model",limits,9000)).hasMessage("PROVIDER_TOKEN_RESERVATION_TOO_LARGE");
    }

    @Test @SuppressWarnings({"unchecked","rawtypes"})
    void measuredZeroIsDistinctFromMissingUsageAndReconcilesOriginalKeys() {
        var sent=new AtomicReference<Object[]>();var keys=new AtomicReference<List<String>>();
        doAnswer(invocation->{keys.set(invocation.getArgument(1));sent.set((Object[])invocation.getRawArguments()[2]);return 1L;})
                .when(redis).execute(any(RedisScript.class),anyList(),any(Object[].class));
        var reservation=new ProviderQuotaGuard.Reservation("id","receipt","minute-original","day-original",400,1000);
        guard.complete(reservation,null);
        assertThat(sent.get()).containsExactly("400","");
        guard.complete(reservation,0L);
        assertThat(sent.get()).containsExactly("400","0");
        assertThat(keys.get()).containsExactly("receipt","receipt:settled","minute-original","day-original");
    }

    @Test @SuppressWarnings({"unchecked","rawtypes"})
    void missingRedisResultCannotAllowAProviderRequest() {
        doReturn(null).when(redis).execute(any(RedisScript.class),anyList(),any(Object[].class));
        assertThatThrownBy(()->guard.reserve("account","model",limits,100)).isInstanceOf(ProviderQuotaGuard.QuotaException.class);
    }
}
