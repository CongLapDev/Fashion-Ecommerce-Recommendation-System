package com.conglapdev.fashionecommerce.shared.messaging;

import java.time.Instant;
import java.util.UUID;

public record PasswordChangedMessage(
        UUID userId,
        String email,
        Instant timestamp
) {
    public PasswordChangedMessage {
        if (userId == null || email == null || timestamp == null) {
            throw new IllegalArgumentException("userId, email, and timestamp are required");
        }
    }
}
