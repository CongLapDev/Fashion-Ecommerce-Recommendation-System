package com.conglapdev.fashionecommerce.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.auth.dto.TokenResponse;
import com.conglapdev.fashionecommerce.shared.read.GuestEventMergePort;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

class AuthEventMergeServiceTest {
    @Test
    void mergeFailureDoesNotFailLoginFlowAndIncrementsMetric() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        GuestEventMergePort port = mock(GuestEventMergePort.class);
        JwtDecoder decoder = mock(JwtDecoder.class);
        SimpleMeterRegistry metrics = new SimpleMeterRegistry();
        when(decoder.decode("access")).thenReturn(new Jwt("access", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "HS256"), Map.of("sub", userId.toString())));
        when(port.merge(userId, sessionId)).thenThrow(new RuntimeException("database unavailable"));
        AuthEventMergeService service = new AuthEventMergeService(port, decoder, metrics);

        assertThatCode(() -> service.mergeBestEffort(
                new TokenResponse("access", "refresh", "Bearer", 60), sessionId)).doesNotThrowAnyException();
        assertThat(metrics.counter("auth.guest_event_merge", "result", "failure").count()).isEqualTo(1.0);
    }
}
