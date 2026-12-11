package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import java.time.Duration;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.*;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class ProviderQuotaRedisIntegrationTest {
    @Container static final GenericContainer<?> REDIS=new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    private LettuceConnectionFactory connection;
    private StringRedisTemplate redis;
    private ProviderQuotaGuard first,second;
    private String group;
    private static final String MODEL="fixture-model";

    @BeforeEach void setup() {
        connection=new LettuceConnectionFactory(REDIS.getHost(),REDIS.getMappedPort(6379));connection.afterPropertiesSet();
        redis=new StringRedisTemplate(connection);first=new ProviderQuotaGuard(redis);second=new ProviderQuotaGuard(redis);
        group="quota-test-"+UUID.randomUUID();
    }
    @AfterEach void close() { connection.destroy(); }
    @Test void availabilityReportsTheRemainingCircuitWaitWithoutResettingConsumption() {
        var permit=first.reserve(group,MODEL,new ProviderQuotaGuard.Limits(10,1000,10,1000,Duration.ofMinutes(2)),100);
        first.complete(permit,40L);first.transition(group,MODEL,ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofSeconds(2));
        var availability=second.availability(group,MODEL);
        assertThat(availability.state()).isEqualTo(ProviderQuotaGuard.State.RATE_LIMITED);
        assertThat(availability.retryAfter()).isPositive().isLessThanOrEqualTo(Duration.ofSeconds(2));
        assertThat(redis.opsForValue().get(permit.dayTokenKey())).isEqualTo("40");
    }

    @Test void twoInstancesCannotOversubscribeTheLastRequestPermit()throws Exception {
        assertThat(race(new ProviderQuotaGuard.Limits(1,100000,100,100000,Duration.ofMinutes(2)),1)).isEqualTo(1);
    }

    @Test void twoInstancesCannotOversubscribeTheTokenBudget()throws Exception {
        assertThat(race(new ProviderQuotaGuard.Limits(100,100,100,1000,Duration.ofMinutes(2)),60)).isEqualTo(1);
    }

    @Test void completionReconcilesBothOriginalWindowsExactlyOnce() {
        var limits=new ProviderQuotaGuard.Limits(100,1000,100,1000,Duration.ofMinutes(2));
        var reservation=first.reserve(group,MODEL,limits,300);
        second.complete(reservation,80L);first.complete(reservation,0L);
        assertThat(redis.opsForValue().get(reservation.minuteTokenKey())).isEqualTo("80");
        assertThat(redis.opsForValue().get(reservation.dayTokenKey())).isEqualTo("80");
        assertThat(redis.hasKey(reservation.receiptKey())).isFalse();
        assertThat(redis.opsForValue().get(reservation.minuteTokenKey().replace(":tm:",":rm:"))).isEqualTo("1");
    }

    @Test void unknownUsageAndExpiredReceiptsNeverRefundTokens()throws Exception {
        var limits=new ProviderQuotaGuard.Limits(100,1000,100,1000,Duration.ofMinutes(2));
        var unknown=first.reserve(group,MODEL,limits,100);first.complete(unknown,null);
        assertThat(redis.opsForValue().get(unknown.minuteTokenKey())).isEqualTo("100");
        var expired=first.reserve(group,MODEL,limits,200);
        redis.expire(expired.receiptKey(),Duration.ofMillis(10));awaitMissing(expired.receiptKey());
        second.complete(expired,20L);
        assertThat(redis.opsForValue().get(expired.dayTokenKey())).isEqualTo("300");
        assertThat(redis.opsForValue().get(expired.minuteTokenKey())).isEqualTo(expired.minuteTokenKey().equals(unknown.minuteTokenKey())?"300":"200");
    }

    @Test void anExpiredReceiptCanAddUsageDebtOnceButNeverRefund()throws Exception {
        var limits=new ProviderQuotaGuard.Limits(100,1000,100,1000,Duration.ofMinutes(2));
        var reservation=first.reserve(group,MODEL,limits,100);
        redis.expire(reservation.receiptKey(),Duration.ofMillis(10));awaitMissing(reservation.receiptKey());
        second.complete(reservation,250L);first.complete(reservation,400L);
        assertThat(redis.opsForValue().get(reservation.dayTokenKey())).isEqualTo("250");
        assertThat(redis.opsForValue().get(reservation.minuteTokenKey())).isEqualTo("250");
    }

    @Test void measuredOverageBlocksFollowingRequestsWithoutChangingOtherModels() {
        var limits=new ProviderQuotaGuard.Limits(100,100,100,100,Duration.ofMinutes(2));
        var reservation=first.reserve(group,MODEL,limits,20);second.complete(reservation,120L);
        assertThatThrownBy(()->first.reserve(group,MODEL,limits,1)).isInstanceOfSatisfying(ProviderQuotaGuard.QuotaException.class,
                error->assertThat(error.state()).isEqualTo(ProviderQuotaGuard.State.QUOTA_EXHAUSTED));
        assertThat(first.reserve(group,"another-model",limits,1)).isNotNull();
    }

    @Test void dailyRequestExhaustionDoesNotChargeRejectedRequests() {
        var limits=new ProviderQuotaGuard.Limits(100,1000,1,1000,Duration.ofMinutes(2));
        var reservation=first.reserve(group,MODEL,limits,100);
        assertThatThrownBy(()->second.reserve(group,MODEL,limits,100)).isInstanceOfSatisfying(ProviderQuotaGuard.QuotaException.class,
                error->assertThat(error.state()).isEqualTo(ProviderQuotaGuard.State.QUOTA_EXHAUSTED));
        assertThat(redis.opsForValue().get(reservation.dayTokenKey())).isEqualTo("100");
        assertThat(redis.opsForValue().get(reservation.dayTokenKey().replace(":td:",":rd:"))).isEqualTo("1");
    }

    @Test void concurrentSettlementRefundsTheReservationOnlyOnce()throws Exception {
        var limits=new ProviderQuotaGuard.Limits(100,1000,100,1000,Duration.ofMinutes(2));
        var reservation=first.reserve(group,MODEL,limits,300);
        try(var workers=Executors.newFixedThreadPool(8)) {
            var results=new ArrayList<Future<?>>();
            for(int i=0;i<24;i++) {
                var guard=i%2==0?first:second;
                results.add(workers.submit(()->guard.complete(reservation,80L)));
            }
            for(var result:results)result.get(10,TimeUnit.SECONDS);
        }
        assertThat(redis.opsForValue().get(reservation.minuteTokenKey())).isEqualTo("80");
        assertThat(redis.opsForValue().get(reservation.dayTokenKey())).isEqualTo("80");
    }

    @Test void circuitsAreSharedAndAuthenticationDoesNotRecoverAutomatically()throws Exception {
        first.transition(group,MODEL,ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofMillis(80));
        assertThat(second.state(group,MODEL)).isEqualTo(ProviderQuotaGuard.State.RATE_LIMITED);
        var limits=new ProviderQuotaGuard.Limits(100,1000,100,1000,Duration.ofMinutes(2));
        assertThatThrownBy(()->second.reserve(group,MODEL,limits,1)).isInstanceOf(ProviderQuotaGuard.QuotaException.class);
        awaitState(ProviderQuotaGuard.State.AVAILABLE);
        first.transition(group,MODEL,ProviderQuotaGuard.State.AUTH_FAILED,Duration.ofMillis(1));
        first.transition(group,MODEL,ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE,Duration.ofMillis(1));
        assertThat(second.state(group,MODEL)).isEqualTo(ProviderQuotaGuard.State.AUTH_FAILED);
        first.transition(group,MODEL,ProviderQuotaGuard.State.AVAILABLE,Duration.ZERO);
        assertThat(second.reserve(group,MODEL,limits,1)).isNotNull();
    }

    @Test void anotherInFlightFailureCannotShortenAnExistingCooldown()throws Exception {
        first.transition(group,MODEL,ProviderQuotaGuard.State.RATE_LIMITED,Duration.ofSeconds(2));
        second.transition(group,MODEL,ProviderQuotaGuard.State.TEMPORARILY_UNAVAILABLE,Duration.ofMillis(10));
        Thread.sleep(20);
        assertThat(first.state(group,MODEL)).isEqualTo(ProviderQuotaGuard.State.RATE_LIMITED);
        var limits=new ProviderQuotaGuard.Limits(100,1000,100,1000,Duration.ofMinutes(2));
        assertThatThrownBy(()->second.reserve(group,MODEL,limits,1)).isInstanceOfSatisfying(ProviderQuotaGuard.QuotaException.class,
                error->assertThat(error.retryAfter()).isGreaterThan(Duration.ofSeconds(1)));
    }

    @Test void minuteReservationsDoNotRollTheirReconciliationIntoANewWindow() {
        var limits=new ProviderQuotaGuard.Limits(100,1000,100,1000,Duration.ofMinutes(2));
        var reservation=first.reserve(group,MODEL,limits,100);
        String futureMinute=reservation.minuteTokenKey()+":other-window";
        redis.opsForValue().set(futureMinute,"700",Duration.ofMinutes(2));
        second.complete(reservation,25L);
        assertThat(redis.opsForValue().get(futureMinute)).isEqualTo("700");
        assertThat(redis.opsForValue().get(reservation.minuteTokenKey())).isEqualTo("25");
    }

    private long race(ProviderQuotaGuard.Limits limits,long tokens)throws Exception {
        var start=new CountDownLatch(1);var results=new ArrayList<Future<Boolean>>();
        try(var workers=Executors.newFixedThreadPool(12)) {
            for(int i=0;i<24;i++) {
                var guard=i%2==0?first:second;
                results.add(workers.submit(()->{start.await();try{guard.reserve(group,MODEL,limits,tokens);return true;}
                    catch(ProviderQuotaGuard.QuotaException blocked){return false;}}));
            }
            start.countDown();long accepted=0;
            for(var result:results)if(result.get(10,TimeUnit.SECONDS))accepted++;
            return accepted;
        }
    }
    private void awaitMissing(String key)throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
        while(Boolean.TRUE.equals(redis.hasKey(key))&&System.nanoTime()<deadline)Thread.sleep(10);
        assertThat(redis.hasKey(key)).isFalse();
    }
    private void awaitState(ProviderQuotaGuard.State expected)throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
        while(second.state(group,MODEL)!=expected&&System.nanoTime()<deadline)Thread.sleep(10);
        assertThat(second.state(group,MODEL)).isEqualTo(expected);
    }
}
