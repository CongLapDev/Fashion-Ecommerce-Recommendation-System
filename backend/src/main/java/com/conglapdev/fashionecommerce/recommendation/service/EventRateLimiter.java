package com.conglapdev.fashionecommerce.recommendation.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class EventRateLimiter {
    private static final Logger log = LoggerFactory.getLogger(EventRateLimiter.class);
    private final StringRedisTemplate redis;
    private final long identityLimit;
    private final long ipLimit;
    private final DefaultRedisScript<Long> incrementScript;

    public EventRateLimiter(
            StringRedisTemplate redis,
            @Value("${app.recommendation.events.rate-limit.identity-per-minute:60}") long identityLimit,
            @Value("${app.recommendation.events.rate-limit.ip-per-minute:300}") long ipLimit) {
        this.redis = redis;
        this.identityLimit = identityLimit;
        this.ipLimit = ipLimit;
        this.incrementScript = new DefaultRedisScript<>();
        this.incrementScript.setLocation(new ClassPathResource("redis/rate-limit-increment-v1.lua"));
        this.incrementScript.setResultType(Long.class);
    }

    public boolean allow(String identity, String ip) {
        try {
            long identityCount = increment("ratelimit:event:identity:" + fingerprint(identity));
            long ipCount = increment("ratelimit:event:ip:" + fingerprint(ip));
            return identityCount <= identityLimit && ipCount <= ipLimit;
        } catch (RuntimeException exception) {
            log.warn("Event rate limiter unavailable; failing open", exception);
            return true;
        }
    }

    private long increment(String key) {
        Long value = redis.execute(incrementScript, List.of(key), Long.toString(Duration.ofMinutes(1).toSeconds()));
        return value == null ? 0 : value;
    }

    private String fingerprint(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
