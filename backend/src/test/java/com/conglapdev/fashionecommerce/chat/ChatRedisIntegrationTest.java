package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.*;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class ChatRedisIntegrationTest {
    @Container static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    private LettuceConnectionFactory connection;
    private StringRedisTemplate redis;
    private RedisChatSessionStore store;
    private final UUID secret = UUID.randomUUID();
    private final Request request = new Request(UUID.randomUUID(), UUID.randomUUID(), "Tìm áo", null);
    @BeforeEach void setup() {
        connection = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379)); connection.afterPropertiesSet();
        redis = new StringRedisTemplate(connection);
        store = new RedisChatSessionStore(redis, new ObjectMapper().findAndRegisterModules());
    }
    @AfterEach void close() { connection.destroy(); }
    @Test void atomicCommitReplayAndFailureDoNotOverwriteCompletedTurn() {
        var lease = store.begin(null, secret, request, UUID.randomUUID().toString());
        assertThatThrownBy(() -> store.begin(null, secret, new Request(request.sessionId(), UUID.randomUUID(), "áo khác", null), UUID.randomUUID().toString()))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.code()).isEqualTo("CHAT_BUSY"));
        var result = new Result(request.sessionId(), request.turnId(), "Đã kiểm tra", List.of(), List.of());
        store.finish(lease, request, result, Criteria.empty());
        store.fail(lease, request); // A lost response must not destroy an already committed answer.
        store.release(lease);
        var retry = store.begin(null, secret, request, UUID.randomUUID().toString());
        assertThat(retry.existing().state()).isEqualTo("DONE");
        assertThat(retry.existing().result()).isEqualTo(result);
        assertThat(retry.session().messages()).hasSize(2);
        assertThat(redis.getExpire(retry.sessionKey(), TimeUnit.SECONDS)).isBetween(7100L, 7200L);
        store.release(retry);
    }
    @Test void expiredLeaseCannotCommitAndIpRateLimitIsEnforced() {
        var lease = store.begin(null, secret, request, UUID.randomUUID().toString());
        redis.opsForValue().set(lease.sessionKey() + ":lock", "another-owner");
        assertThatThrownBy(() -> store.finish(lease, request,
                new Result(request.sessionId(), request.turnId(), "No", List.of(), List.of()), Criteria.empty()))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.code()).isEqualTo("CHAT_TURN_CONFLICT"));
        String ip = UUID.randomUUID().toString();
        for (int i = 0; i < 12; i++) {
            var next = store.begin(null, secret, new Request(UUID.randomUUID(), UUID.randomUUID(), "hello", null), ip);
            store.release(next);
        }
        assertThatThrownBy(() -> store.begin(null, secret, new Request(UUID.randomUUID(), UUID.randomUUID(), "hello", null), ip))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.code()).isEqualTo("CHAT_RATE_LIMIT"));
    }
    @Test void guestSecretAndUserIdentityIsolateSessionsAndRejectAlteredRetries() {
        String ip = UUID.randomUUID().toString();
        var guest = store.begin(null, secret, request, ip);
        store.finish(guest, request, new Result(request.sessionId(), request.turnId(), "Hello", List.of(), List.of()), Criteria.empty());
        store.release(guest);
        var stranger = store.begin(null, UUID.randomUUID(), request, ip);
        assertThat(stranger.existing()).isNull();
        assertThat(stranger.session().messages()).isEmpty();
        store.release(stranger);
        var user = store.begin(UUID.randomUUID(), secret, request, ip);
        assertThat(user.existing()).isNull();
        store.release(user);
        assertThatThrownBy(() -> store.begin(null, secret,
                new Request(request.sessionId(), request.turnId(), "changed", null), ip))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.code()).isEqualTo("CHAT_TURN_CONFLICT"));
    }
    @Test void preservesV2BodyGenderShownProductsAndPendingQuestionAcrossRedisRoundTrip() {
        var lease = store.begin(null, secret, request, UUID.randomUUID().toString());
        var criteria = new com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria(null, null, null, null, null, null,
                com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.MALE, List.of("shirts"), List.of("Office"), List.of(),
                com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Purpose.WORK);
        var body = new BodyProfile(175.0, 70.0);
        var shown = List.of(UUID.randomUUID());
        var state = new Session(criteria, List.of(), List.of(), List.of(), body, true, shown, QuestionCode.ASK_COLOR, "Áo đi làm");
        var result = new Result(request.sessionId(), request.turnId(), "Bạn muốn màu nào?", List.of(), List.of());
        store.finish(lease, request, result, state); store.release(lease);
        var loaded = store.begin(null, secret, request, UUID.randomUUID().toString());
        assertThat(loaded.session().bodyProfile()).isEqualTo(body);
        assertThat(loaded.session().genderConfirmed()).isTrue();
        assertThat(loaded.session().shownProductIds()).isEqualTo(shown);
        assertThat(loaded.session().pendingQuestion()).isEqualTo(QuestionCode.ASK_COLOR);
        assertThat(loaded.session().searchMessage()).isEqualTo("Áo đi làm");
        assertThat(loaded.existing().bodyProfile()).isEqualTo(body);
        store.release(loaded);
    }
}
