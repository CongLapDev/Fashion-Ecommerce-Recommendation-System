package com.conglapdev.fashionecommerce.chat;

import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import com.conglapdev.fashionecommerce.shared.read.ClientIpReader;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;

@RestController
@RequestMapping("/v1/chat")
public class ChatController {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ChatController.class);
    private final ChatService service;
    private final RedisChatSessionStore sessions;
    private final ClientIpReader ips;
    private final ExecutorService workers = new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS, new SynchronousQueue<>(),
            Thread.ofPlatform().name("chat-worker-", 0).factory());
    private final ScheduledExecutorService timers = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("chat-deadlines").factory());

    public ChatController(ChatService service, RedisChatSessionStore sessions, ClientIpReader ips) {
        this.service = service; this.sessions = sessions; this.ips = ips;
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Request request,
            @RequestHeader("X-Chat-Token") UUID guestSecret, HttpServletRequest http) {
        UUID userId = jwt == null ? null : UUID.fromString(jwt.getSubject());
        var lease = sessions.begin(userId, guestSecret, request, ips.resolve(http));
        var emitter = new SseEmitter(60_000L);
        var cancelled = new AtomicBoolean();
        var terminal = new AtomicBoolean();
        var task = new AtomicReference<Future<?>>();
        var heartbeat = new AtomicReference<ScheduledFuture<?>>();
        var deadline = new AtomicReference<ScheduledFuture<?>>();
        Runnable cancel = () -> {
            cancelled.set(true);
            if (!terminal.get() && task.get() != null) task.get().cancel(true);
            if (heartbeat.get() != null) heartbeat.get().cancel(false);
            if (deadline.get() != null) deadline.get().cancel(false);
        };
        emitter.onCompletion(cancel);
        emitter.onError(ignored -> cancel.run());
        emitter.onTimeout(cancel);
        try {
            task.set(workers.submit(() -> {
                boolean committed = false;
                boolean released = false;
                try {
                    Result result;
                    if (lease.existing() != null) {
                        send(emitter, "status", Map.of("message", "Mình đang kiểm tra lại kết quả cho bạn…"), cancelled);
                        result = service.replay(request, lease.existing());
                    } else {
                        var answer = service.answer(userId, request, lease.session(),
                                message -> send(emitter, "status", Map.of("message", message), cancelled), cancelled::get);
                        if (cancelled.get()) throw new CancellationException();
                        result = answer.result();
                        sessions.finish(lease, request, result, answer.session());
                        committed = true;
                    }
                    sessions.release(lease);
                    released = true;
                    if (terminal.compareAndSet(false, true) && !cancelled.get()) {
                        send(emitter, "result", result, cancelled);
                        send(emitter, "done", Map.of("turnId", request.turnId()), cancelled);
                        emitter.complete();
                    }
                } catch (RuntimeException failure) {
                    String failureCode = ChatFailure.code(failure);
                    if (!cancelled.get()) log.warn("Chat turn failed turnId={} code={} failureType={} providerStatus={} reason={}",
                            request.turnId(), failureCode, failure.getClass().getSimpleName(),ChatFailure.providerStatus(failure),ChatFailure.diagnostic(failure));
                    if (lease.existing() == null && !committed) {
                        try { sessions.fail(lease, request); } catch (RuntimeException unavailable) { /* Keep the RUNNING marker to prevent duplicate provider calls. */ }
                    }
                    if (terminal.compareAndSet(false, true) && !cancelled.get()) {
                        try {
                            send(emitter, "error", Map.of("code", failureCode, "message", "Chưa thể kiểm tra sản phẩm lúc này. Vui lòng thử lại sau."), cancelled);
                            emitter.complete();
                        } catch (RuntimeException disconnected) { cancel.run(); }
                    }
                } finally {
                    if (heartbeat.get() != null) heartbeat.get().cancel(false);
                    if (deadline.get() != null) deadline.get().cancel(false);
                    boolean interrupted = Thread.interrupted();
                    try { if (!released) sessions.release(lease); }
                    catch (RuntimeException unavailable) { /* Lock expires independently. */ }
                    finally { if (interrupted) Thread.currentThread().interrupt(); }
                }
            }));
            heartbeat.set(timers.scheduleAtFixedRate(() -> {
                if (cancelled.get() || terminal.get()) return;
                try { synchronized (emitter) { emitter.send(SseEmitter.event().comment("ping")); } }
                catch (IOException | RuntimeException disconnected) { cancel.run(); emitter.complete(); }
            }, 10, 10, TimeUnit.SECONDS));
            deadline.set(timers.schedule(() -> {
                if (terminal.compareAndSet(false, true)) {
                    log.warn("Chat turn failed turnId={} code=CHAT_TIMEOUT failureType=TurnDeadline", request.turnId());
                    try { send(emitter, "error", Map.of("code", "CHAT_TIMEOUT", "message", "Thời gian xử lý đã vượt giới hạn."), cancelled); }
                    catch (RuntimeException disconnected) { /* Stream may already be closed. */ }
                    cancel.run();
                    if (task.get() != null) task.get().cancel(true);
                    emitter.complete();
                }
            }, 50, TimeUnit.SECONDS));
            if (terminal.get() || cancelled.get()) cancel.run();
        } catch (RejectedExecutionException full) {
            try { if (lease.existing() == null) sessions.fail(lease, request); } finally { sessions.release(lease); }
            throw RedisChatSessionStore.error(HttpStatus.TOO_MANY_REQUESTS, "CHAT_BUSY");
        }
        return ResponseEntity.ok().header("Cache-Control", "no-cache, no-transform")
                .header("X-Accel-Buffering", "no").body(emitter);
    }

    private void send(SseEmitter emitter, String name, Object data, AtomicBoolean cancelled) {
        if (cancelled.get()) throw new CancellationException();
        try { synchronized (emitter) { emitter.send(SseEmitter.event().name(name).data(data)); } }
        catch (IOException | RuntimeException disconnected) { cancelled.set(true); throw new CancellationException(); }
    }
    @ExceptionHandler({org.springframework.web.context.request.async.AsyncRequestNotUsableException.class,
            org.springframework.web.context.request.async.AsyncRequestTimeoutException.class})
    public void streamClosed() {}
    @ExceptionHandler(AppException.class)
    public ResponseEntity<Map<String, Object>> rejected(AppException error) {
        return ResponseEntity.status(error.status()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("success", false, "errorCode", error.code()));
    }
    @ExceptionHandler({org.springframework.web.bind.MethodArgumentNotValidException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.web.bind.MissingRequestHeaderException.class,
            org.springframework.http.converter.HttpMessageNotReadableException.class})
    public ResponseEntity<Map<String, Object>> invalidRequest() {
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("success", false, "errorCode", "VALIDATION_ERROR"));
    }
    @PreDestroy void close() { workers.shutdownNow(); timers.shutdownNow(); }
}
