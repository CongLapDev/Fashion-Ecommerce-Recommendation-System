package com.conglapdev.fashionecommerce.notification;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.notification.service.AdminNotificationSseHub;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class AdminNotificationSseHubTest {
    final Instant now = Instant.parse("2026-10-27T00:00:00Z");
    final UUID admin = UUID.randomUUID();
    final Clock clock = mock(Clock.class);
    final UserReadPort users = mock(UserReadPort.class);
    final AdminNotificationSseHub hub = new AdminNotificationSseHub(clock, users, 180_000);
    Jwt jwt(long seconds) { return Jwt.withTokenValue("fixture").header("alg", "HS256").subject(admin.toString()).issuedAt(now.minusSeconds(10)).expiresAt(now.plusSeconds(seconds)).claim("securityVersion", 0L).build(); }

    @Test void timeoutIsBoundedByJwtExpiryAndExpiredConnectionsAreRemoved() {
        when(clock.instant()).thenReturn(now);
        when(users.findAdminUserIds()).thenReturn(List.of(admin));
        when(users.findSecurityById(admin)).thenReturn(Optional.of(new UserReadPort.SecuritySnapshot("ACTIVE", 0)));
        assertThat(hub.connect(jwt(1)).getTimeout()).isEqualTo(1000);
        assertThat(hub.connect(jwt(600)).getTimeout()).isEqualTo(180_000);
        when(clock.instant()).thenReturn(now.plusSeconds(2));
        hub.heartbeat();
        assertThat(hub.connectionCount()).isEqualTo(1);
        hub.shutdown(); assertThat(hub.connectionCount()).isZero();
    }

    @Test void connectionLimitAndRoleRevocationCleanUpAllTabs() {
        when(clock.instant()).thenReturn(now);
        for (int i = 0; i < 8; i++) hub.connect(jwt(600));
        assertThatThrownBy(() -> hub.connect(jwt(600))).isInstanceOf(AppException.class).extracting("code").isEqualTo("TOO_MANY_STREAMS");
        when(users.findAdminUserIds()).thenReturn(List.of());
        when(users.findSecurityById(admin)).thenReturn(Optional.of(new UserReadPort.SecuritySnapshot("ACTIVE", 0)));
        hub.heartbeat(); assertThat(hub.connectionCount()).isZero();
        assertThatThrownBy(() -> hub.connect(jwt(-1))).isInstanceOf(AppException.class);
    }
}
