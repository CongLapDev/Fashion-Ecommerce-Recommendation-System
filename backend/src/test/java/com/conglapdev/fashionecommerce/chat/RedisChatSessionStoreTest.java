package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.*;
import org.springframework.data.redis.core.script.RedisScript;

class RedisChatSessionStoreTest {
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked") private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final Map<String, String> data = new HashMap<>();
    private final RedisChatSessionStore store = new RedisChatSessionStore(redis, new ObjectMapper().findAndRegisterModules());
    private final UUID secret = UUID.randomUUID();
    private final Request request = new Request(UUID.randomUUID(), UUID.randomUUID(), "áo", null);
    @BeforeEach void setup() {
        when(redis.opsForValue()).thenReturn(values);
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenReturn(1L);
        when(values.get(anyString())).thenAnswer(i -> data.get(i.getArgument(0)));
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        doAnswer(i -> { data.put(i.getArgument(0), i.getArgument(1)); return null; }).when(values).set(anyString(), anyString(), any(Duration.class));
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(), anyList(), org.mockito.ArgumentMatchers.<Object[]>any())).thenAnswer(i -> {
            List<String> keys = i.getArgument(1);
            Object[] arguments = (Object[]) i.getRawArguments()[2];
            if (keys.size() == 3) { data.put(keys.get(1), (String) arguments[1]); data.put(keys.get(2), (String) arguments[2]); }
            return 1L;
        });
    }
    @Test void sameTurnDifferentInputIsRejected() {
        store.begin(null, secret, request, "127.0.0.1");
        assertThatThrownBy(() -> store.begin(null, secret,
                new Request(request.sessionId(), request.turnId(), "khác", null), "127.0.0.1"))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.code()).isEqualTo("CHAT_TURN_CONFLICT"));
    }
    @Test void busySessionAndRateLimitBlockBeforeProcessing() {
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);
        assertThatThrownBy(() -> store.begin(null, secret, request, "127.0.0.1"))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.code()).isEqualTo("CHAT_BUSY"));
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenReturn(13L);
        assertThatThrownBy(() -> store.begin(null, secret, request, "127.0.0.1"))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.code()).isEqualTo("CHAT_RATE_LIMIT"));
    }
    @Test void redisFailureFailsClosed() {
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenThrow(new RuntimeException("offline"));
        assertThatThrownBy(() -> store.begin(null, secret, request, "127.0.0.1"))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.code()).isEqualTo("CHAT_UNAVAILABLE"));
    }
    @Test void rejectedAtomicCommitCannotPublishACompletedSession() {
        var lease=store.begin(null,secret,request,"127.0.0.1");
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),anyList(),org.mockito.ArgumentMatchers.<Object[]>any())).thenReturn(0L);
        var result=new Result(request.sessionId(),request.turnId(),"verified",List.of(),List.of());
        assertThatThrownBy(()->store.finish(lease,request,result,Session.empty())).isInstanceOfSatisfying(AppException.class,error->assertThat(error.code()).isEqualTo("CHAT_TURN_CONFLICT"));
        assertThat(data.get(lease.turnKey())).contains("RUNNING").doesNotContain("DONE");assertThat(data).doesNotContainKey(lease.sessionKey());
    }
}
