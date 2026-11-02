package com.conglapdev.fashionecommerce.notification.service;

import com.conglapdev.fashionecommerce.notification.event.*;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class AdminNotificationSseHub {
    private static final Logger log = LoggerFactory.getLogger(AdminNotificationSseHub.class);
    private record Connection(SseEmitter emitter, Instant expiresAt, long securityVersion) { }
    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<Connection>> connections = new ConcurrentHashMap<>();
    private final Clock clock;
    private final UserReadPort users;
    private final long timeoutMs;

    public AdminNotificationSseHub(Clock clock, UserReadPort users,
            @Value("${app.notifications.sse.timeout-ms:180000}") long timeoutMs) {
        this.clock = clock; this.users = users; this.timeoutMs = timeoutMs;
    }

    public SseEmitter connect(Jwt jwt) {
        UUID admin = UUID.fromString(jwt.getSubject());
        Instant expires = jwt.getExpiresAt();
        if (expires == null || !expires.isAfter(clock.instant())) throw new AppException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Session expired");
        long remaining = Duration.between(clock.instant(), expires).toMillis();
        var emitter = new SseEmitter(Math.max(1, Math.min(timeoutMs, remaining)));
        Object version = jwt.getClaims().get("securityVersion");
        var client = new Connection(emitter, expires, version instanceof Number number ? number.longValue() : 0);
        emitter.onCompletion(() -> remove(admin, client));
        emitter.onTimeout(() -> close(admin, client));
        emitter.onError(error -> remove(admin, client));
        connections.compute(admin, (ignored, list) -> {
            var current = list == null ? new CopyOnWriteArrayList<Connection>() : list;
            if (current.size() >= 8) throw new AppException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_STREAMS", "Too many notification tabs");
            current.add(client);
            return current;
        });
        send(admin, client, SseEmitter.event().name("ready").data(Map.of("connected", true)));
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void created(AdminNotificationCreatedEvent event) {
        // The database is already committed; a dead client must never fail the RabbitMQ delivery.
        event.adminIds().forEach(admin -> broadcast(admin,
                () -> SseEmitter.event().name("notification").id(event.notification().id().toString()).data(event.notification())));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void read(AdminNotificationReadEvent event) {
        broadcast(event.adminId(), () -> SseEmitter.event().name("notifications-changed").data(Map.of("refresh", true)));
    }

    private void broadcast(UUID admin, Supplier<SseEmitter.SseEventBuilder> event) {
        var clients = connections.get(admin);
        if (clients == null) return;
        clients.forEach(client -> send(admin, client, event.get()));
    }

    @Scheduled(fixedDelayString = "${app.notifications.sse.heartbeat-ms:20000}")
    public void heartbeat() {
        if (connections.isEmpty()) return;
        try {
            var admins = new HashSet<>(users.findAdminUserIds());
            connections.forEach((admin, clients) -> {
                var security = users.findSecurityById(admin);
                clients.forEach(client -> {
                    if (!admins.contains(admin) || security.isEmpty() || !"ACTIVE".equals(security.get().status())
                            || security.get().securityVersion() != client.securityVersion()) close(admin, client);
                    else send(admin, client, SseEmitter.event().comment("ping"));
                });
            });
        } catch (RuntimeException unavailable) {
            // Fail closed if authoritative account status cannot be verified.
            shutdown();
        }
    }

    private void send(UUID admin, Connection client, SseEmitter.SseEventBuilder event) {
        if (!client.expiresAt().isAfter(clock.instant())) { close(admin, client); return; }
        try { client.emitter().send(event); }
        catch (IOException | RuntimeException disconnected) {
            remove(admin, client);
            try { client.emitter().completeWithError(disconnected); }
            catch (RuntimeException alreadyCompleted) { log.debug("Notification stream already closed"); }
        }
    }

    private void remove(UUID admin, Connection client) {
        connections.computeIfPresent(admin, (ignored, list) -> { list.remove(client); return list.isEmpty() ? null : list; });
    }

    private void close(UUID admin, Connection client) {
        remove(admin, client);
        try { client.emitter().complete(); }
        catch (RuntimeException alreadyClosed) { log.debug("Notification stream already closed"); }
    }

    public int connectionCount() { return connections.values().stream().mapToInt(List::size).sum(); }

    @PreDestroy
    public void shutdown() { connections.forEach((admin, clients) -> clients.forEach(client -> close(admin, client))); }
}
