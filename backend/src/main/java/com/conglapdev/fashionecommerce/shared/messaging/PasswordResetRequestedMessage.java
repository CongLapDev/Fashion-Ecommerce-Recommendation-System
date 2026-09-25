package com.conglapdev.fashionecommerce.shared.messaging;

import java.time.Instant;
import java.util.UUID;

public record PasswordResetRequestedMessage(
        UUID userId,
        String email,
        String token,
        Instant timestamp
) {
    public PasswordResetRequestedMessage {
        if (userId == null || email == null || token == null || timestamp == null) {
            throw new IllegalArgumentException("userId, email, token, and timestamp are required");
        }
    }
}
