package com.conglapdev.fashionecommerce.shared.security;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class UserSecurityTokenValidatorTest {
    final UserReadPort users = mock(UserReadPort.class);
    final UUID id = UUID.randomUUID();
    final UserSecurityTokenValidator validator = new UserSecurityTokenValidator(users);
    private Jwt token(Object version) {
        var builder = Jwt.withTokenValue("test").header("alg", "HS256").subject(id.toString());
        if (version != null) builder.claim("securityVersion", version);
        return builder.build();
    }
    @Test void legacyVersionZeroOnlyWorksUntilFirstBan() {
        when(users.findSecurityById(id)).thenReturn(Optional.of(new UserReadPort.SecuritySnapshot("ACTIVE", 0)));
        assertThat(validator.validate(token(null)).hasErrors()).isFalse();
        when(users.findSecurityById(id)).thenReturn(Optional.of(new UserReadPort.SecuritySnapshot("ACTIVE", 1)));
        assertThat(validator.validate(token(null)).hasErrors()).isTrue();
        assertThat(validator.validate(token(0L)).hasErrors()).isTrue();
        assertThat(validator.validate(token(1L)).hasErrors()).isFalse();
    }
    @Test void invalidFutureOrFractionalClaimAndBannedStatusFailClosed() {
        when(users.findSecurityById(id)).thenReturn(Optional.of(new UserReadPort.SecuritySnapshot("ACTIVE", 0)));
        for (Object value : List.of(-1L, 1L, 0.1, "0")) assertThat(validator.validate(token(value)).hasErrors()).isTrue();
        when(users.findSecurityById(id)).thenReturn(Optional.of(new UserReadPort.SecuritySnapshot("BANNED", 0)));
        assertThat(validator.validate(token(0L)).hasErrors()).isTrue();
        when(users.findSecurityById(id)).thenThrow(new IllegalStateException("DB offline"));
        assertThat(validator.validate(token(0L)).hasErrors()).isTrue();
    }
}
