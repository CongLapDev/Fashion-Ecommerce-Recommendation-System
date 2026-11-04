package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.recommendation.dto.EventRequest;
import com.conglapdev.fashionecommerce.recommendation.dto.EventResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.user.service.UserEventWriter;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class BehaviorEventService {
    private static final Logger log = LoggerFactory.getLogger(BehaviorEventService.class);
    private static final Set<UserEventType> PUBLIC_TYPES = Set.of(
            UserEventType.VIEW_PRODUCT, UserEventType.ADD_TO_CART, UserEventType.ADD_TO_WISHLIST);
    private static final Set<String> SOURCES = Set.of(
            "homepage", "product-detail", "catalog", "search", "recommendation", "cart-recommendation", "cart-bestseller");
    private static final Set<String> CLIENT_KEYS = Set.of("source", "variantId");

    private final UserEventWriter writer;
    private final EventCatalogReader catalog;
    private final SessionEventStore sessions;
    private final EventRateLimiter rateLimiter;
    private final TransactionTemplate transactions;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private DeferredRecommendationRefreshTrigger interactionRefresh;

    @Autowired
    void setInteractionRefresh(DeferredRecommendationRefreshTrigger refresh) { interactionRefresh = refresh; }

    @Autowired
    public BehaviorEventService(
            UserEventWriter writer,
            EventCatalogReader catalog,
            SessionEventStore sessions,
            EventRateLimiter rateLimiter,
            TransactionTemplate transactions,
            ObjectMapper objectMapper) {
        this(writer, catalog, sessions, rateLimiter, transactions, objectMapper, Clock.systemUTC());
    }

    BehaviorEventService(UserEventWriter writer, EventCatalogReader catalog, SessionEventStore sessions,
            EventRateLimiter rateLimiter, TransactionTemplate transactions, ObjectMapper objectMapper, Clock clock) {
        this.writer = writer;
        this.catalog = catalog;
        this.sessions = sessions;
        this.rateLimiter = rateLimiter;
        this.transactions = transactions;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public EventResponse record(EventRequest request, UUID userId, UUID sessionId, String ip) {
        if (userId == null && sessionId == null) {
            throw error(HttpStatus.BAD_REQUEST, "EVENT_IDENTITY_REQUIRED", "JWT or X-Session-Id is required");
        }
        String identity = userId != null ? userId.toString() : sessionId.toString();
        if (!rateLimiter.allow(identity, ip)) {
            throw error(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many events");
        }

        UserEventType type = parsePublicType(request.eventType());
        ClientMetadata clientMetadata = validateMetadata(request.metadata());
        EventCatalogReader.EventProductSnapshot product = catalog
                .findEventProduct(request.productId(), clientMetadata.variantId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "EVENT_PRODUCT_NOT_FOUND", "Product not found"));

        Instant now = clock.instant();
        Map<String, Object> metadata = new HashMap<>(clientMetadata.metadata());
        metadata.put("brandId", product.brandId().toString());
        metadata.put("price", product.price());
        if (type == UserEventType.VIEW_PRODUCT
                && writer.hasRecentView(userId, sessionId, request.productId(), now.minus(Duration.ofMinutes(5)))) {
            return new EventResponse(null, "DEDUPLICATED", updateSession(sessionId, product, type, now, metadata));
        }

        UserEventWriter.WriteResult result = transactions.execute(status -> writer.record(new UserEventWriter.EventWrite(
                userId, sessionId, type, request.productId(), product.categoryId(), metadata, now)));
        boolean sessionUpdated = updateSession(sessionId, product, type, now, metadata);
        if (result.inserted() && userId != null && interactionRefresh != null) {
            refreshAfterCommit(userId, type);
        }
        return new EventResponse(result.eventId(), "RECORDED", sessionUpdated);
    }

    private void refreshAfterCommit(UUID userId, UserEventType type) {
        Runnable action = () -> {
            try { interactionRefresh.behaviorChanged(userId, type); }
            catch (RuntimeException failure) { log.warn("Committed interaction freshness failed userId={}", userId, failure); }
        };
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override public void afterCommit() { action.run(); }
                    });
        } else action.run();
    }

    private boolean updateSession(UUID sessionId, EventCatalogReader.EventProductSnapshot product,
            UserEventType type, Instant now, Map<String, Object> metadata) {
        if (sessionId == null) return false;
        try {
            sessions.upsert(sessionId, product.productId(), product.categoryId(), product.brandId(), product.price(),
                    type, now, metadata);
            return true;
        } catch (RuntimeException exception) {
            log.warn("Session context update failed sessionId={} productId={}", sessionId, product.productId(), exception);
            return false;
        }
    }

    private UserEventType parsePublicType(String value) {
        try {
            UserEventType type = UserEventType.valueOf(value);
            if (PUBLIC_TYPES.contains(type)) return type;
        } catch (IllegalArgumentException ignored) {}
        throw error(HttpStatus.BAD_REQUEST, "INVALID_EVENT_TYPE", "Unsupported public event type");
    }

    private ClientMetadata validateMetadata(Map<String, Object> raw) {
        Map<String, Object> metadata = raw == null ? Map.of() : raw;
        if (!CLIENT_KEYS.containsAll(metadata.keySet())) {
            throw invalidMetadata();
        }
        Object source = metadata.get("source");
        if (source != null && (!(source instanceof String text) || !SOURCES.contains(text))) {
            throw invalidMetadata();
        }
        UUID variantId = null;
        Object variant = metadata.get("variantId");
        if (variant != null) {
            try { variantId = UUID.fromString(String.valueOf(variant)); }
            catch (IllegalArgumentException exception) { throw invalidMetadata(); }
        }
        try {
            if (objectMapper.writeValueAsBytes(metadata).length > 1024) throw invalidMetadata();
        } catch (JsonProcessingException exception) {
            throw invalidMetadata();
        }
        return new ClientMetadata(Map.copyOf(metadata), variantId);
    }

    private AppException invalidMetadata() {
        return error(HttpStatus.BAD_REQUEST, "INVALID_EVENT_METADATA", "Invalid event metadata");
    }

    private AppException error(HttpStatus status, String code, String message) {
        return new AppException(status, code, message);
    }

    private record ClientMetadata(Map<String, Object> metadata, UUID variantId) {}
}
