package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
class RedisSessionEventStoreIntegrationTest {
    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    private StringRedisTemplate redis;
    private ObjectMapper objectMapper;
    private RedisSessionEventStore store;
    private RecommendationComputeLock lock;

    @BeforeEach
    void setUp() {
        LettuceConnectionFactory connections = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        connections.afterPropertiesSet();
        redis = new StringRedisTemplate(connections);
        redis.afterPropertiesSet();
        redis.getConnectionFactory().getConnection().serverCommands().flushDb();
        objectMapper = new ObjectMapper();
        store = new RedisSessionEventStore(redis, objectMapper);
        lock = new RecommendationComputeLock(redis);
    }

    @Test
    void tv08ReplacesPairTrimsTwentyAndRefreshesTtl() {
        UUID sessionId = UUID.randomUUID();
        UUID repeated = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        Instant base = Instant.parse("2026-10-12T10:00:00Z");
        store.upsert(sessionId, repeated, categoryId, brandId, BigDecimal.valueOf(250),
                UserEventType.VIEW_PRODUCT, base, Map.of("n", 1));
        store.upsert(sessionId, repeated, categoryId, brandId, BigDecimal.valueOf(250),
                UserEventType.VIEW_PRODUCT, base.plusSeconds(1), Map.of("n", 2));
        for (int index = 0; index < 21; index++) {
            store.upsert(sessionId, UUID.randomUUID(), categoryId, brandId, BigDecimal.valueOf(250),
                    UserEventType.VIEW_PRODUCT,
                    base.plusSeconds(index + 2L), Map.of("n", index));
        }

        String key = "sess:" + sessionId + ":recent";
        Set<String> members = redis.opsForZSet().range(key, 0, -1);
        assertThat(members).hasSize(20);
        assertThat(members.stream().filter(member -> member.startsWith(repeated + ":VIEW_PRODUCT|"))).hasSizeLessThanOrEqualTo(1);
        assertThat(redis.getExpire(key)).isBetween(7100L, 7200L);
    }

    @Test
    void sessionRecordCarriesCatalogSnapshotNeededByOnlineSimilarity() throws Exception {
        UUID sessionId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        store.upsert(sessionId, productId, categoryId, brandId, BigDecimal.valueOf(250),
                UserEventType.ADD_TO_CART, Instant.parse("2026-10-12T10:00:00Z"), Map.of("source", "catalog"));

        String member = redis.opsForZSet().range("sess:" + sessionId + ":recent", 0, -1).iterator().next();
        JsonNode payload = objectMapper.readTree(member.substring(member.indexOf('|') + 1));
        assertThat(payload.get("productId").asText()).isEqualTo(productId.toString());
        assertThat(payload.get("categoryId").asText()).isEqualTo(categoryId.toString());
        assertThat(payload.get("brandId").asText()).isEqualTo(brandId.toString());
        assertThat(payload.get("price").decimalValue()).isEqualByComparingTo("250");
    }

    @Test
    void compareDeleteOnlyReleasesOwnedLock() {
        UUID userId = UUID.randomUUID();
        assertThat(lock.tryAcquire(userId, "owner-a", Duration.ofSeconds(30))).isTrue();
        assertThat(lock.release(userId, "owner-b")).isFalse();
        assertThat(lock.tryAcquire(userId, "owner-b", Duration.ofSeconds(30))).isFalse();
        assertThat(lock.release(userId, "owner-a")).isTrue();
        assertThat(lock.tryAcquire(userId, "owner-b", Duration.ofSeconds(30))).isTrue();
    }

    @Test
    void tv13RequiresBothIdentityAndIpBuckets() {
        EventRateLimiter limiter = new EventRateLimiter(redis, 2, 3);
        assertThat(limiter.allow("user-a", "10.0.0.1")).isTrue();
        assertThat(limiter.allow("user-a", "10.0.0.1")).isTrue();
        assertThat(limiter.allow("user-a", "10.0.0.1")).isFalse();

        redis.getConnectionFactory().getConnection().serverCommands().flushDb();
        assertThat(limiter.allow("user-a", "10.0.0.1")).isTrue();
        assertThat(limiter.allow("user-b", "10.0.0.1")).isTrue();
        assertThat(limiter.allow("user-c", "10.0.0.1")).isTrue();
        assertThat(limiter.allow("user-d", "10.0.0.1")).isFalse();

        Set<String> keys = redis.keys("ratelimit:event:*");
        assertThat(keys).isNotEmpty();
        assertThat(keys).allSatisfy(key -> assertThat(redis.getExpire(key)).isBetween(1L, 60L));
    }
}
