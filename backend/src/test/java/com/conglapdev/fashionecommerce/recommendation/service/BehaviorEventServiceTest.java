package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.recommendation.dto.EventRequest;
import com.conglapdev.fashionecommerce.recommendation.dto.EventResponse;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.user.service.UserEventWriter;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class BehaviorEventServiceTest {
    @Test void onlyCommittedNewAuthenticatedEventsTriggerTypedFreshness() {
        var refresh = mock(DeferredRecommendationRefreshTrigger.class);
        service.setInteractionRefresh(refresh);
        UUID user = UUID.randomUUID();
        when(writer.record(any())).thenReturn(new UserEventWriter.WriteResult(UUID.randomUUID(), true));
        service.record(new EventRequest("ADD_TO_CART", productId, Map.of()), user, sessionId, "127.0.0.1");
        verify(refresh).behaviorChanged(user, com.conglapdev.fashionecommerce.user.entity.UserEventType.ADD_TO_CART);
        when(writer.hasRecentView(any(), any(), any(), any())).thenReturn(true);
        service.record(new EventRequest("VIEW_PRODUCT", productId, Map.of()), user, sessionId, "127.0.0.1");
        org.mockito.Mockito.verifyNoMoreInteractions(refresh);
    }
    private final UserEventWriter writer = mock(UserEventWriter.class);
    private final EventCatalogReader catalog = mock(EventCatalogReader.class);
    private final SessionEventStore sessions = mock(SessionEventStore.class);
    private final EventRateLimiter limiter = mock(EventRateLimiter.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);
    private final UUID productId = UUID.randomUUID();
    private final UUID categoryId = UUID.randomUUID();
    private final UUID brandId = UUID.randomUUID();
    private final UUID sessionId = UUID.randomUUID();
    private BehaviorEventService service;

    @BeforeEach
    void setUp() {
        when(limiter.allow(any(), any())).thenReturn(true);
        when(catalog.findEventProduct(any(), any())).thenReturn(Optional.of(
                new EventCatalogReader.EventProductSnapshot(productId, categoryId, brandId, BigDecimal.valueOf(250))));
        when(transactions.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(null);
        });
        service = new BehaviorEventService(writer, catalog, sessions, limiter, transactions,
                new ObjectMapper(), Clock.fixed(Instant.parse("2026-10-12T10:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void duplicateViewSkipsDatabaseButRefreshesSessionContext() {
        when(writer.hasRecentView(any(), any(), any(), any())).thenReturn(true);

        EventResponse result = service.record(
                new EventRequest("VIEW_PRODUCT", productId, Map.of("source", "catalog")),
                null, sessionId, "127.0.0.1");

        assertThat(result.status()).isEqualTo("DEDUPLICATED");
        assertThat(result.eventId()).isNull();
        assertThat(result.sessionContextUpdated()).isTrue();
        verify(sessions).upsert(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void redisFailureDoesNotLoseRecordedDatabaseEvent() {
        UUID eventId = UUID.randomUUID();
        when(writer.hasRecentView(any(), any(), any(), any())).thenReturn(false);
        when(writer.record(any())).thenReturn(new UserEventWriter.WriteResult(eventId, true));
        org.mockito.Mockito.doThrow(new RuntimeException("redis down"))
                .when(sessions).upsert(any(), any(), any(), any(), any(), any(), any(), any());

        EventResponse result = service.record(
                new EventRequest("ADD_TO_CART", productId, Map.of("variantId", UUID.randomUUID().toString())),
                UUID.randomUUID(), sessionId, "127.0.0.1");

        assertThat(result.eventId()).isEqualTo(eventId);
        assertThat(result.status()).isEqualTo("RECORDED");
        assertThat(result.sessionContextUpdated()).isFalse();
    }

    @Test
    void rejectsMissingIdentityWithCanonicalCode() {
        assertThatThrownBy(() -> service.record(
                new EventRequest("VIEW_PRODUCT", productId, Map.of()), null, null, "127.0.0.1"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("EVENT_IDENTITY_REQUIRED"));
    }

    @Test
    void rejectsSystemEventTypeAndArbitraryMetadataWithCanonicalCodes() {
        assertThatThrownBy(() -> service.record(
                new EventRequest("PURCHASE", productId, Map.of()), null, sessionId, "127.0.0.1"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_EVENT_TYPE"));
        assertThatThrownBy(() -> service.record(
                new EventRequest("ADD_TO_CART", productId, Map.of("userId", UUID.randomUUID())),
                null, sessionId, "127.0.0.1"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_EVENT_METADATA"));
    }

    @Test
    void appliesRateLimitBeforePersistence() {
        when(limiter.allow(any(), any())).thenReturn(false);
        assertThatThrownBy(() -> service.record(
                new EventRequest("VIEW_PRODUCT", productId, Map.of()), null, sessionId, "127.0.0.1"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("RATE_LIMITED"));
    }
}
