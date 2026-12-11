package com.conglapdev.fashionecommerce.chat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/** Shared Redis admission control. Estimates reserve capacity; they are never reported as measured usage. */
public final class ProviderQuotaGuard {
    private static final long MAX_COUNTER = 1_000_000_000_000L;
    private static final String CIRCUIT_FUNCTION = """
        local function circuit(key, now)
          local state = redis.call('HGET',key,'state')
          if not state then return {'AVAILABLE',0} end
          local untilAt = tonumber(redis.call('HGET',key,'until') or '0')
          if untilAt > 0 and untilAt <= now then
            redis.call('DEL',key)
            return {'AVAILABLE',0}
          end
          return {state,math.max(0,untilAt-now)}
        end
        """;
    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> RESERVE = new DefaultRedisScript<>(CIRCUIT_FUNCTION + """
        local time = redis.call('TIME')
        local now = tonumber(time[1])*1000+math.floor(tonumber(time[2])/1000)
        local status = circuit(KEYS[1],now)
        if status[1] ~= 'AVAILABLE' then return {'BLOCKED',status[1],tostring(status[2])} end
        local base, tokens, ttl = ARGV[1],tonumber(ARGV[2]),tonumber(ARGV[7])
        local rpm,tpm,rpd,tpd = tonumber(ARGV[3]),tonumber(ARGV[4]),tonumber(ARGV[5]),tonumber(ARGV[6])
        if tokens > tpm or tokens > tpd then return {'PAYLOAD','RATE_LIMITED','0'} end
        local minute,day = math.floor(now/60000),math.floor(now/86400000)
        local keys = {base..':rm:'..minute,base..':tm:'..minute,base..':rd:'..day,base..':td:'..day}
        local additions,limits = {1,tokens,1,tokens},{rpm,tpm,rpd,tpd}
        local minuteWait,dayWait = (minute+1)*60000-now,(day+1)*86400000-now
        local blockedState,blockedWait = nil,0
        for i,key in ipairs(keys) do
          local count = tonumber(redis.call('GET',key) or '0')
          if count+additions[i] > limits[i] then
            if i >= 3 then blockedState,blockedWait = 'QUOTA_EXHAUSTED',dayWait
            elseif not blockedState then blockedState,blockedWait = 'RATE_LIMITED',minuteWait end
          end
        end
        if blockedState then
          redis.call('HSET',KEYS[1],'state',blockedState,'until',now+blockedWait)
          redis.call('PEXPIRE',KEYS[1],blockedWait)
          return {'BLOCKED',blockedState,tostring(blockedWait)}
        end
        for i,key in ipairs(keys) do
          redis.call('INCRBY',key,additions[i])
          local retention = (i <= 2 and minuteWait or dayWait)+ttl
          if redis.call('PTTL',key) < retention then redis.call('PEXPIRE',key,retention) end
        end
        redis.call('HSET',KEYS[2],'tokens',tokens,'minuteTokenKey',keys[2],'dayTokenKey',keys[4])
        redis.call('PEXPIRE',KEYS[2],ttl)
        return {'OK',keys[2],keys[4],tostring(now+ttl)}
        """, List.class);
    private static final DefaultRedisScript<Long> COMPLETE = new DefaultRedisScript<>("""
        if not redis.call('SET',KEYS[2],'1','NX','PX',172800000) then return 0 end
        local pending = redis.call('EXISTS',KEYS[1]) == 1
        local reserved = tonumber(ARGV[1])
        local actual = tonumber(ARGV[2])
        local delta = actual and actual-reserved or 0
        if not pending then delta = math.max(0,delta) end
        for i=3,4 do
          if delta ~= 0 and redis.call('EXISTS',KEYS[i]) == 1 then
            redis.call('INCRBY',KEYS[i],delta)
          end
        end
        redis.call('DEL',KEYS[1])
        return 1
        """, Long.class);
    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> STATE = new DefaultRedisScript<>(CIRCUIT_FUNCTION + """
        local time=redis.call('TIME')
        return circuit(KEYS[1],tonumber(time[1])*1000+math.floor(tonumber(time[2])/1000))
        """, List.class);
    private static final DefaultRedisScript<Long> TRANSITION = new DefaultRedisScript<>("""
        if ARGV[1] == 'AVAILABLE' then redis.call('DEL',KEYS[1]);return 1 end
        local time=redis.call('TIME')
        local now=tonumber(time[1])*1000+math.floor(tonumber(time[2])/1000)
        local ttl=tonumber(ARGV[2])
        if ARGV[1] == 'AUTH_FAILED' or ARGV[1] == 'DISABLED' then ttl=0 end
        local current=redis.call('HGET',KEYS[1],'state')
        if current == 'AUTH_FAILED' or current == 'DISABLED' then return 0 end
        local oldUntil=tonumber(redis.call('HGET',KEYS[1],'until') or '0')
        if current == 'QUOTA_EXHAUSTED' and oldUntil > now and ARGV[1] ~= 'AUTH_FAILED' and ARGV[1] ~= 'DISABLED' then return 0 end
        if ttl > 0 and oldUntil > now+ttl then return 0 end
        redis.call('HSET',KEYS[1],'state',ARGV[1],'until',ttl > 0 and now+ttl or 0)
        if ttl > 0 then redis.call('PEXPIRE',KEYS[1],ttl) else redis.call('PERSIST',KEYS[1]) end
        return 1
        """, Long.class);

    private final StringRedisTemplate redis;

    public ProviderQuotaGuard(StringRedisTemplate redis) { this(redis, Clock.systemUTC()); }
    public ProviderQuotaGuard(StringRedisTemplate redis, Clock clock) {
        this.redis = Objects.requireNonNull(redis);
        Objects.requireNonNull(clock); // Redis TIME, rather than instance clocks, owns admission windows.
    }

    public enum State { AVAILABLE, RATE_LIMITED, QUOTA_EXHAUSTED, AUTH_FAILED, TEMPORARILY_UNAVAILABLE, DISABLED }

    public record Limits(long rpm, long tpm, long rpd, long tpd, Duration reservationTtl) {
        public Limits {
            for (long value : new long[]{rpm,tpm,rpd,tpd})
                if (value < 1 || value > MAX_COUNTER) throw new IllegalArgumentException("Invalid provider quota limit");
            if (reservationTtl == null || reservationTtl.toMillis() < 1 || reservationTtl.compareTo(Duration.ofHours(1)) > 0)
                throw new IllegalArgumentException("Invalid quota reservation lifetime");
        }
    }

    public record Reservation(String id, String receiptKey, String minuteTokenKey, String dayTokenKey,
                              long reservedTokens, long expiresAtEpochMillis) {}

    public Reservation reserve(String accountGroup, String model, Limits limits, long estimatedTokens) {
        Objects.requireNonNull(limits);
        if (estimatedTokens < 0 || estimatedTokens > MAX_COUNTER) throw new IllegalArgumentException("Invalid token reservation estimate");
        String base=base(accountGroup,model), id=UUID.randomUUID().toString(), receipt=base+":reservation:"+id;
        List<?> result;
        try {
            result=redis.execute(RESERVE,List.of(base+":circuit",receipt),base,Long.toString(estimatedTokens),
                    Long.toString(limits.rpm()),Long.toString(limits.tpm()),Long.toString(limits.rpd()),
                    Long.toString(limits.tpd()),Long.toString(limits.reservationTtl().toMillis()));
        } catch (RuntimeException failure) { throw unavailable(); }
        if (result == null || result.size() < 3) throw unavailable();
        if (!"OK".equals(result.getFirst().toString())) {
            State state=parseState(result.get(1));
            String code="PAYLOAD".equals(result.getFirst().toString())?"PROVIDER_TOKEN_RESERVATION_TOO_LARGE":"PROVIDER_QUOTA_BLOCKED";
            throw new QuotaException(state,Duration.ofMillis(Long.parseLong(result.get(2).toString())),code);
        }
        if (result.size() != 4) throw unavailable();
        return new Reservation(id,receipt,result.get(1).toString(),result.get(2).toString(),estimatedTokens,Long.parseLong(result.get(3).toString()));
    }

    /** Null usage settles conservatively without refunding its token estimate. */
    public void complete(Reservation reservation, Long actualTokens) {
        Objects.requireNonNull(reservation);
        if (actualTokens != null && (actualTokens < 0 || actualTokens > MAX_COUNTER)) throw new IllegalArgumentException("Invalid measured token usage");
        try {
            Long result=redis.execute(COMPLETE,List.of(reservation.receiptKey(),reservation.receiptKey()+":settled",
                    reservation.minuteTokenKey(),reservation.dayTokenKey()),Long.toString(reservation.reservedTokens()),
                    actualTokens == null?"":Long.toString(actualTokens));
            if (result == null) throw unavailable();
        } catch (QuotaException failure) { throw failure; }
        catch (RuntimeException failure) { throw unavailable(); }
    }

    public void transition(String accountGroup, String model, State state, Duration cooldown) {
        Objects.requireNonNull(state);
        if (cooldown == null || cooldown.isNegative() || cooldown.compareTo(Duration.ofDays(7)) > 0)
            throw new IllegalArgumentException("Invalid provider circuit cooldown");
        if (state != State.AVAILABLE && state != State.AUTH_FAILED && state != State.DISABLED && cooldown.isZero())
            throw new IllegalArgumentException("A temporary circuit requires a positive cooldown");
        try {
            if (redis.execute(TRANSITION,List.of(base(accountGroup,model)+":circuit"),state.name(),Long.toString(cooldown.toMillis())) == null)
                throw unavailable();
        } catch (QuotaException failure) { throw failure; }
        catch (RuntimeException failure) { throw unavailable(); }
    }

    public record Availability(State state,Duration retryAfter) {}
    public State state(String accountGroup, String model) {return availability(accountGroup,model).state();}
    public Availability availability(String accountGroup, String model) {
        try {
            List<?> result=redis.execute(STATE,List.of(base(accountGroup,model)+":circuit"));
            if (result == null || result.size() != 2) throw unavailable();
            return new Availability(parseState(result.getFirst()),Duration.ofMillis(Long.parseLong(result.get(1).toString())));
        } catch (QuotaException failure) { throw failure; }
        catch (RuntimeException failure) { throw unavailable(); }
    }

    private static String base(String accountGroup, String model) {
        if (accountGroup == null || accountGroup.isBlank() || model == null || model.isBlank())
            throw new IllegalArgumentException("Missing provider quota scope");
        try {
            var hash=MessageDigest.getInstance("SHA-256").digest((accountGroup.length()+":"+accountGroup+model).getBytes(StandardCharsets.UTF_8));
            return "chat:provider:{"+HexFormat.of().formatHex(hash)+"}";
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static State parseState(Object raw) {
        try { return State.valueOf(raw.toString()); } catch (RuntimeException failure) { throw unavailable(); }
    }
    private static QuotaException unavailable() {
        return new QuotaException(State.TEMPORARILY_UNAVAILABLE,Duration.ofSeconds(30),"PROVIDER_QUOTA_STORE_UNAVAILABLE");
    }

    public static final class QuotaException extends RuntimeException {
        private final State state;
        private final Duration retryAfter;
        public QuotaException(State state, Duration retryAfter, String code) {
            super(code);this.state=state;this.retryAfter=retryAfter;
        }
        public State state() { return state; }
        public Duration retryAfter() { return retryAfter; }
    }
}
