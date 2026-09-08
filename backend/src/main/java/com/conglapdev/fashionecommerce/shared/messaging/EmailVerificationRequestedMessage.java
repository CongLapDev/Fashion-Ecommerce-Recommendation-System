package com.conglapdev.fashionecommerce.shared.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Email verification requested event.
 * The ONLY event that may trigger email when recipient's email_verified_at IS NULL.
 */
public record EmailVerificationRequestedMessage(
        UUID userId,
        String email,
        String token,
        Instant timestamp
) {
    public EmailVerificationRequestedMessage {
        if (userId == null || email == null || token == null || timestamp == null) {
            throw new IllegalArgumentException("userId, email, token, and timestamp are required");
        }
    }
}
