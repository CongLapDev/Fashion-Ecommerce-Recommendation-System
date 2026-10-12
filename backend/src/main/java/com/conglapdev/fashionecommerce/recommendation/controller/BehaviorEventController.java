package com.conglapdev.fashionecommerce.recommendation.controller;

import com.conglapdev.fashionecommerce.recommendation.dto.EventRequest;
import com.conglapdev.fashionecommerce.recommendation.dto.EventResponse;
import com.conglapdev.fashionecommerce.recommendation.service.BehaviorEventService;
import com.conglapdev.fashionecommerce.recommendation.service.ClientIpResolver;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/events")
public class BehaviorEventController {
    private final BehaviorEventService events;
    private final ClientIpResolver ips;

    public BehaviorEventController(BehaviorEventService events, ClientIpResolver ips) {
        this.events = events;
        this.ips = ips;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EventResponse>> record(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = "X-Session-Id", required = false) String sessionHeader,
            @Valid @RequestBody EventRequest request,
            HttpServletRequest http) {
        UUID userId = jwt == null ? null : UUID.fromString(jwt.getSubject());
        UUID sessionId = parseSession(sessionHeader);
        EventResponse result = events.record(request, userId, sessionId, ips.resolve(http));
        HttpStatus status = "RECORDED".equals(result.status()) ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(ApiResponse.success(result));
    }

    private UUID parseSession(String value) {
        if (value == null || value.isBlank()) return null;
        try { return UUID.fromString(value); }
        catch (IllegalArgumentException exception) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_SESSION_ID", "X-Session-Id must be a UUID");
        }
    }
}
