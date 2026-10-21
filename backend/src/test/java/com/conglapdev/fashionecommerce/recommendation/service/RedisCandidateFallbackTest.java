package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.RedisConnectionFailureException;

class RedisCandidateFallbackTest {
    @Test void cacheLifetimeComesFromRedisTtlNotTheHistoricalScoringTime() throws Exception {
        var redis=mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String,String> values=mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var mapper=new ObjectMapper().findAndRegisterModules();
        var cache=new RedisCandidateCache(redis,mapper);
        var candidate=new CandidateRecord(UUID.randomUUID(),BigDecimal.ONE,UUID.randomUUID(),UUID.randomUUID(),
                BigDecimal.TEN,Instant.now().minusSeconds(3600),2,BigDecimal.ONE);
        when(values.get("rec:trending")).thenReturn(mapper.writeValueAsString(List.of(candidate)));
        when(redis.getExpire("rec:trending",java.util.concurrent.TimeUnit.MILLISECONDS)).thenReturn(90000L);
        assertThat(cache.readTrending()).containsExactly(candidate);
        when(values.get("rec:trending")).thenThrow(new RedisConnectionFailureException("offline"));
        assertThat(cache.readTrending()).containsExactly(candidate);
    }
    @Test void retainsActualTrendingProjectionDuringRedisFailure() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        RedisCandidateCache cache = new RedisCandidateCache(redis, new ObjectMapper().findAndRegisterModules());
        CandidateRecord candidate = new CandidateRecord(UUID.randomUUID(), new BigDecimal("0.7"),
                UUID.randomUUID(), UUID.randomUUID(), BigDecimal.TEN, Instant.now(), 1);
        cache.replaceTrending(List.of(candidate));
        when(values.get("rec:trending")).thenThrow(new RedisConnectionFailureException("offline"));
        assertThat(cache.readTrending()).containsExactly(candidate.withPoolOrigin("TRENDING"));
    }

    @Test void expiredProjectionIsNotKeptAliveByRedisFailure() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        var clock=mock(java.time.Clock.class);
        Instant now=Instant.parse("2026-10-15T12:00:00Z");
        when(clock.instant()).thenReturn(now);
        RedisCandidateCache cache = new RedisCandidateCache(redis, mapper, clock);
        CandidateRecord candidate = new CandidateRecord(UUID.randomUUID(), BigDecimal.ONE,
                UUID.randomUUID(), UUID.randomUUID(), BigDecimal.TEN, now.plusSeconds(3600), 1);
        when(values.get("rec:trending")).thenReturn(mapper.writeValueAsString(List.of(candidate)));
        when(redis.getExpire("rec:trending",java.util.concurrent.TimeUnit.MILLISECONDS)).thenReturn(1000L);
        assertThat(cache.readTrending()).hasSize(1);
        when(clock.instant()).thenReturn(now.plusSeconds(2));
        when(values.get("rec:trending")).thenThrow(new RedisConnectionFailureException("offline"));
        assertThat(cache.readTrending()).isEmpty();
    }
}
