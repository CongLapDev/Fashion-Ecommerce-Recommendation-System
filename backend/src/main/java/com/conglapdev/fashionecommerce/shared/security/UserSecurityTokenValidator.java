package com.conglapdev.fashionecommerce.shared.security;

import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.util.UUID;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.Jwt;

/** Authoritative read on every authentication; stale cache cannot reopen a banned session. */
public final class UserSecurityTokenValidator implements OAuth2TokenValidator<Jwt> {
    private final UserReadPort users;
    public UserSecurityTokenValidator(UserReadPort users) { this.users = users; }

    @Override public OAuth2TokenValidatorResult validate(Jwt token) {
        try {
            Object raw = token.getClaims().get("securityVersion");
            // Older tokens are compatible only until the account's first security change.
            long version = raw == null ? 0 : raw instanceof Long || raw instanceof Integer
                    ? ((Number) raw).longValue() : -1;
            var state = users.findSecurityById(UUID.fromString(token.getSubject()));
            if (version >= 0 && state.isPresent() && "ACTIVE".equals(state.get().status())
                    && version == state.get().securityVersion()) return OAuth2TokenValidatorResult.success();
        } catch (RuntimeException unavailableOrInvalid) {
            // Fail closed, including database failure or malformed subject/claim.
        }
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Session is no longer valid", null));
    }
}
