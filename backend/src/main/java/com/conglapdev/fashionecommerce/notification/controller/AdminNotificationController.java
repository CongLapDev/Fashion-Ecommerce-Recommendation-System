package com.conglapdev.fashionecommerce.notification.controller;

import com.conglapdev.fashionecommerce.notification.dto.AdminNotificationResponse;
import com.conglapdev.fashionecommerce.notification.dto.AdminNotificationUnreadCount;
import com.conglapdev.fashionecommerce.notification.service.AdminNotificationService;
import com.conglapdev.fashionecommerce.notification.service.AdminNotificationSseHub;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.conglapdev.fashionecommerce.shared.api.*;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/admin/notifications")
public class AdminNotificationController {
    private final AdminNotificationService service;
    private final AdminNotificationSseHub streams;
    public AdminNotificationController(AdminNotificationService service, AdminNotificationSseHub streams) { this.service = service; this.streams = streams; }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok().header("Cache-Control", "no-cache, no-transform")
                .header("X-Accel-Buffering", "no").body(streams.connect(jwt));
    }

    @ExceptionHandler({org.springframework.web.context.request.async.AsyncRequestNotUsableException.class,
            org.springframework.web.context.request.async.AsyncRequestTimeoutException.class})
    public void streamClosed() {
        // A disconnected/timed-out SSE response cannot receive a JSON error envelope.
    }

    @GetMapping
    public ApiResponse<PageResponse<AdminNotificationResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return ApiResponse.success(service.list(UUID.fromString(jwt.getSubject()), page, size, unreadOnly));
    }

    @GetMapping("/unread-count")
    public ApiResponse<AdminNotificationUnreadCount> unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(service.unreadSummary(UUID.fromString(jwt.getSubject())));
    }

    @PutMapping("/{id}/read")
    public ApiResponse<Void> read(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.markRead(UUID.fromString(jwt.getSubject()), id);
        return ApiResponse.success(null);
    }

    @PutMapping("/read-all")
    public ApiResponse<Void> readAll(@AuthenticationPrincipal Jwt jwt) {
        service.markAllRead(UUID.fromString(jwt.getSubject()));
        return ApiResponse.success(null);
    }
}
