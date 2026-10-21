package com.conglapdev.fashionecommerce.recommendation.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import java.time.Duration;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisCandidateCache implements CandidateCache {
    static final Duration USER_TTL = Duration.ofHours(7);
    static final Duration TRENDING_TTL = Duration.ofMinutes(15);
    private static final TypeReference<List<CandidateRecord>> CANDIDATE_LIST = new TypeReference<>() {};
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private volatile TrendingProjection lastTrending = new TrendingProjection(List.of(), java.time.Instant.EPOCH);

    @Autowired
    public RedisCandidateCache(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this(redis, objectMapper, Clock.systemUTC());
    }

    RedisCandidateCache(StringRedisTemplate redis, ObjectMapper objectMapper, Clock clock) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    public void replaceUser(UUID userId, List<CandidateRecord> candidates) {
        write("rec:" + userId, candidates, USER_TTL);
    }

    @Override
    public void replaceTrending(List<CandidateRecord> candidates) {
        candidates=candidates.stream().map(c->c.withPoolOrigin(c.poolOrigin()==null?"TRENDING":c.poolOrigin())).toList();
        lastTrending = new TrendingProjection(List.copyOf(candidates), clock.instant().plus(TRENDING_TTL));
        write("rec:trending", candidates, TRENDING_TTL);
    }

    @Override
    public List<CandidateRecord> readUser(UUID userId) { return read("rec:" + userId); }

    @Override
    public List<CandidateRecord> readTrending() {
        try {
            List<CandidateRecord> records = read("rec:trending");
            if (!records.isEmpty()) {
                Long remaining = redis.getExpire("rec:trending", TimeUnit.MILLISECONDS);
                if (remaining != null && remaining > 0) {
                    lastTrending = new TrendingProjection(List.copyOf(records),
                            clock.instant().plusMillis(Math.min(remaining, TRENDING_TTL.toMillis())));
                    return records;
                }
            }
            lastTrending = new TrendingProjection(List.of(), java.time.Instant.EPOCH);
            return List.of();
        } catch (org.springframework.dao.DataAccessException unavailable) {
            // The last successful projection remains usable only within its normal TTL.
        }
        TrendingProjection projection = lastTrending;
        return projection.expiresAt().isAfter(clock.instant()) ? projection.records() : List.of();
    }

    private record TrendingProjection(List<CandidateRecord> records, java.time.Instant expiresAt) {}

    private void write(String key, List<CandidateRecord> candidates, Duration ttl) {
        try { redis.opsForValue().set(key, objectMapper.writeValueAsString(candidates), ttl); }
        catch (JsonProcessingException exception) { throw new IllegalArgumentException("Candidate cache is not serializable", exception); }
    }

    private List<CandidateRecord> read(String key) {
        String value = redis.opsForValue().get(key);
        if (value == null) return List.of();
        try { return objectMapper.readValue(value, CANDIDATE_LIST); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Candidate cache is invalid", exception); }
    }
}
