package com.conglapdev.fashionecommerce.auth.service;

import com.conglapdev.fashionecommerce.auth.dto.TokenResponse;
import com.conglapdev.fashionecommerce.shared.read.GuestEventMergePort;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Service;

@Service
public class AuthEventMergeService {
    private static final Logger log = LoggerFactory.getLogger(AuthEventMergeService.class);
    private final GuestEventMergePort guestEvents;
    private final JwtDecoder jwtDecoder;
    private final MeterRegistry metrics;

    public AuthEventMergeService(GuestEventMergePort guestEvents, JwtDecoder jwtDecoder, MeterRegistry metrics) {
        this.guestEvents = guestEvents;
        this.jwtDecoder = jwtDecoder;
        this.metrics = metrics;
    }

    public void mergeBestEffort(TokenResponse tokens, UUID sessionId) {
        if (sessionId == null) return;
        UUID userId = UUID.fromString(jwtDecoder.decode(tokens.accessToken()).getSubject());
        try {
            GuestEventMergePort.MergeResult result = guestEvents.merge(userId, sessionId);
            metrics.counter("auth.guest_event_merge", "result", "success").increment();
            log.debug("Guest event merge completed userId={} sessionId={} merged={}",
                    userId, sessionId, result.mergedEventCount());
        } catch (RuntimeException exception) {
            metrics.counter("auth.guest_event_merge", "result", "failure").increment();
            log.warn("Guest event merge failed; login remains successful userId={} sessionId={}",
                    userId, sessionId, exception);
        }
    }
}
