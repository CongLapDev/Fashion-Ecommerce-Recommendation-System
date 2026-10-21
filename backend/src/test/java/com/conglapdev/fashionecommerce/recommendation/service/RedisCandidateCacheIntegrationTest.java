package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RedisCandidateCacheIntegrationTest {
    @Container
    private final GenericContainer<?> redisContainer = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    private LettuceConnectionFactory connectionFactory;
    private StringRedisTemplate redis;
    private RedisCandidateCache cache;

    @BeforeEach
    void setUp() {
        connectionFactory = new LettuceConnectionFactory(redisContainer.getHost(), redisContainer.getMappedPort(6379));
        connectionFactory.afterPropertiesSet();
        redis = new StringRedisTemplate(connectionFactory);
        redis.afterPropertiesSet();
        cache = new RedisCandidateCache(redis, new ObjectMapper().findAndRegisterModules());
    }

    @AfterEach
    void tearDown() {
        connectionFactory.getConnection().serverCommands().flushDb();
        connectionFactory.destroy();
    }

    @Test
    void overwritesPersonalizedAndTrendingCachesWithCanonicalTtlAndJsonShape() {
        UUID userId = UUID.randomUUID();
        CandidateRecord first = candidate("0.8");
        CandidateRecord replacement = candidate("0.9");

        cache.replaceUser(userId, List.of(first));
        cache.replaceUser(userId, List.of(replacement));
        cache.replaceTrending(List.of(first, replacement));

        assertThat(cache.readUser(userId)).containsExactly(replacement);
        assertThat(cache.readTrending()).containsExactly(first.withPoolOrigin("TRENDING"), replacement.withPoolOrigin("TRENDING"));
        assertThat(redis.getExpire("rec:" + userId)).isBetween(25_100L, 25_200L);
        assertThat(redis.getExpire("rec:trending")).isBetween(800L, 900L);
        assertThat(redis.opsForValue().get("rec:" + userId)).contains("\"schemaVersion\":1");
        cache.replaceTrending(List.of(first.withPoolOrigin("CATALOG_FALLBACK")));
        assertThat(cache.readTrending()).containsExactly(first.withPoolOrigin("CATALOG_FALLBACK"));
    }

    private static CandidateRecord candidate(String score) {
        return new CandidateRecord(UUID.randomUUID(), new BigDecimal(score), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("100"), Instant.parse("2026-10-12T12:00:00Z"), 1);
    }
}
