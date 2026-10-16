package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClientIpResolverTest {
    @Test
    void ignoresForwardedHeaderFromUntrustedClient() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("203.0.113.10");
        when(request.getHeader("X-Forwarded-For")).thenReturn("198.51.100.2");
        assertThat(new ClientIpResolver(List.of("10.0.0.10")).resolve(request)).isEqualTo("203.0.113.10");
    }

    @Test
    void usesFirstForwardedAddressOnlyBehindTrustedProxy() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("10.0.0.10");
        when(request.getHeader("X-Forwarded-For")).thenReturn("198.51.100.2, 10.0.0.20");
        assertThat(new ClientIpResolver(List.of("10.0.0.10")).resolve(request)).isEqualTo("198.51.100.2");
    }
}
