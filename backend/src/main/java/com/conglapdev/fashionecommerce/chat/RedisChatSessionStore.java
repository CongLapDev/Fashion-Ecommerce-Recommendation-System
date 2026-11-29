package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;

@Service
public class RedisChatSessionStore {
    private static final Duration TTL = Duration.ofHours(2);
    private static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>(
            "if redis.call('GET',KEYS[1])==ARGV[1] then return redis.call('DEL',KEYS[1]) end return 0", Long.class);
    private static final DefaultRedisScript<Long> RATE = new DefaultRedisScript<>(
            "local n=redis.call('INCR',KEYS[1]); if n==1 then redis.call('EXPIRE',KEYS[1],60) end; return n", Long.class);
    private static final DefaultRedisScript<Long> COMMIT = new DefaultRedisScript<>("""
            if redis.call('GET',KEYS[1])~=ARGV[1] then return 0 end
            redis.call('SET',KEYS[2],ARGV[2],'EX',7200)
            redis.call('SET',KEYS[3],ARGV[3],'EX',7200)
            return 1
            """, Long.class);
    private static final DefaultRedisScript<Long> FAIL = new DefaultRedisScript<>("""
            if redis.call('GET',KEYS[1])~=ARGV[1] then return 0 end
            local value=redis.call('GET',KEYS[2])
            if not value or cjson.decode(value).state~='RUNNING' then return 0 end
            redis.call('SET',KEYS[2],ARGV[2],'EX',7200)
            return 1
            """, Long.class);
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    public record StoredTurn(String fingerprint, String state, Result result,
                             com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria criteria, BodyProfile bodyProfile, UserNeed userNeed, AiChatTypes.State aiState) {
        public StoredTurn {
            bodyProfile = bodyProfile == null ? BodyProfile.empty() : bodyProfile;
            userNeed = userNeed == null ? UserNeed.from(criteria == null ? com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria.empty() : criteria, bodyProfile, true) : userNeed;
        }
        public StoredTurn(String fingerprint, String state, Result result, com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria criteria, BodyProfile body) {
            this(fingerprint, state, result, criteria, body, null);
        }
        public StoredTurn(String fingerprint,String state,Result result,com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria criteria,BodyProfile body,UserNeed need) {
            this(fingerprint,state,result,criteria,body,need,null);
        }
        public StoredTurn(String fingerprint, String state, Result result, com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria criteria) {
            this(fingerprint, state, result, criteria, BodyProfile.empty());
        }
    }
    public record Lease(String sessionKey, String turnKey, String lockToken, Session session, StoredTurn existing) {}
    public RedisChatSessionStore(StringRedisTemplate redis, ObjectMapper json) { this.redis = redis; this.json = json; }

    public Lease begin(UUID userId, UUID guestSecret, Request request, String ip) {
        String owner = userId == null ? "guest:" + fingerprint(guestSecret.toString()) : "user:" + userId;
        String sessionKey = "chat:session:" + owner + ":" + request.sessionId();
        String lockKey = sessionKey + ":lock";
        String token = UUID.randomUUID().toString();
        try {
            Long count = redis.execute(RATE, List.of("chat:rate:" + fingerprint(ip)));
            if (count == null || count > 12) throw error(HttpStatus.TOO_MANY_REQUESTS, "CHAT_RATE_LIMIT");
            if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(lockKey, token, Duration.ofSeconds(90))))
                throw error(HttpStatus.CONFLICT, "CHAT_BUSY");
            try {
                String turnKey = sessionKey + ":turn:" + request.turnId();
                StoredTurn existing = read(redis.opsForValue().get(turnKey), StoredTurn.class);
                if (existing != null && !existing.fingerprint().equals(requestFingerprint(request)))
                    throw error(HttpStatus.CONFLICT, "CHAT_TURN_CONFLICT");
                Session session = read(redis.opsForValue().get(sessionKey), Session.class);
                if (session == null) session = Session.empty();
                if (existing == null) {
                    if (session.messages().size() >= 50) throw error(HttpStatus.CONFLICT, "CHAT_SESSION_LIMIT");
                    write(turnKey, new StoredTurn(requestFingerprint(request), "RUNNING", null, session.criteria()));
                }
                return new Lease(sessionKey, turnKey, token, session, existing);
            } catch (RuntimeException failure) {
                redis.execute(RELEASE, List.of(lockKey), token);
                throw failure;
            }
        } catch (AppException expected) { throw expected; }
        catch (RuntimeException failure) { throw error(HttpStatus.SERVICE_UNAVAILABLE, "CHAT_UNAVAILABLE"); }
    }

    public void finish(Lease lease, Request request, Result result,
                       com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria criteria) {
        var old = lease.session();
        finish(lease, request, result, new Session(criteria, old.messages(), result.products(), result.suggestedActions(),
                old.bodyProfile(), old.genderConfirmed(), old.shownProductIds(), old.pendingQuestion(), old.searchMessage()));
    }
    public void finish(Lease lease, Request request, Result result, Session state) {
        var session = state.recordExchange(lease.session().messages(),request,result);
        var turn = new StoredTurn(requestFingerprint(request), "DONE", result, state.criteria(), state.bodyProfile(), state.userNeed(),state.aiState());
        try {
            Long committed = redis.execute(COMMIT, List.of(lease.sessionKey() + ":lock", lease.sessionKey(), lease.turnKey()),
                    lease.lockToken(), json.writeValueAsString(session), json.writeValueAsString(turn));
            if (!Long.valueOf(1).equals(committed)) throw error(HttpStatus.CONFLICT, "CHAT_TURN_CONFLICT");
        } catch (AppException expected) { throw expected; }
        catch (Exception failure) { throw error(HttpStatus.SERVICE_UNAVAILABLE, "CHAT_UNAVAILABLE"); }
    }
    public void fail(Lease lease, Request request) {
        try {
            var failed = new StoredTurn(requestFingerprint(request), "FAILED", null, lease.session().criteria());
            redis.execute(FAIL, List.of(lease.sessionKey() + ":lock", lease.turnKey()),
                    lease.lockToken(), json.writeValueAsString(failed));
        } catch (Exception failure) { throw error(HttpStatus.SERVICE_UNAVAILABLE, "CHAT_UNAVAILABLE"); }
    }
    public void release(Lease lease) {
        redis.execute(RELEASE, List.of(lease.sessionKey() + ":lock"), lease.lockToken());
    }
    private String requestFingerprint(Request request) { return fingerprint(request.message() + "\n" + Objects.toString(request.actionId(), "")); }
    public static String fingerprint(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception impossible) { throw new IllegalStateException(impossible); }
    }
    private void write(String key, Object value) {
        try { redis.opsForValue().set(key, json.writeValueAsString(value), TTL); }
        catch (Exception failure) { throw error(HttpStatus.SERVICE_UNAVAILABLE, "CHAT_UNAVAILABLE"); }
    }
    private <T> T read(String value, Class<T> type) {
        if (value == null) return null;
        try { return json.readValue(value, type); }
        catch (Exception failure) { throw error(HttpStatus.SERVICE_UNAVAILABLE, "CHAT_UNAVAILABLE"); }
    }
    static AppException error(HttpStatus status, String code) { return new AppException(status, code, "Chat request could not be completed"); }
}
