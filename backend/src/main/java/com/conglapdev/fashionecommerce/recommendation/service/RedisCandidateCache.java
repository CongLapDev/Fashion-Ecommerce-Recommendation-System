package com.conglapdev.fashionecommerce.recommendation.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisCandidateCache implements CandidateCache {
    static final Duration USER_TTL = Duration.ofHours(7);
    static final Duration TRENDING_TTL = Duration.ofMinutes(15);
    private static final TypeReference<List<CandidateRecord>> CANDIDATE_LIST = new TypeReference<>() {};
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private volatile TrendingProjection lastTrending = new TrendingProjection(List.of(), java.time.Instant.EPOCH);

    public RedisCandidateCache(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    @Override
    public void replaceUser(UUID userId, List<CandidateRecord> candidates) {
        write("rec:" + userId, candidates, USER_TTL);
    }

    @Override
    public void replaceTrending(List<CandidateRecord> candidates) {
        lastTrending = new TrendingProjection(List.copyOf(candidates), java.time.Instant.now().plus(TRENDING_TTL));
        write("rec:trending", candidates, TRENDING_TTL);
    }

    @Override
    public List<CandidateRecord> readUser(UUID userId) { return read("rec:" + userId); }

    @Override
    public List<CandidateRecord> readTrending() {
        try {
            List<CandidateRecord> records = read("rec:trending");
            if (!records.isEmpty()) {
                java.time.Instant computedAt = records.stream().map(CandidateRecord::computedAt)
                        .min(java.time.Instant::compareTo).orElse(java.time.Instant.EPOCH);
                lastTrending = new TrendingProjection(List.copyOf(records), computedAt.plus(TRENDING_TTL));
                return records;
            }
        } catch (org.springframework.dao.DataAccessException unavailable) {
            // The last successful projection remains usable only within its normal TTL.
        }
        TrendingProjection projection = lastTrending;
        return projection.expiresAt().isAfter(java.time.Instant.now()) ? projection.records() : List.of();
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
