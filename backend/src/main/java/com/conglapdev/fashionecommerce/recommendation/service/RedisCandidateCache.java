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
        write("rec:trending", candidates, TRENDING_TTL);
    }

    @Override
    public List<CandidateRecord> readUser(UUID userId) { return read("rec:" + userId); }

    @Override
    public List<CandidateRecord> readTrending() { return read("rec:trending"); }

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
