package com.conglapdev.fashionecommerce.auth.service;

import com.conglapdev.fashionecommerce.auth.entity.PasswordResetToken;
import com.conglapdev.fashionecommerce.auth.repository.EmailVerificationTokenRepository;
import com.conglapdev.fashionecommerce.auth.repository.PasswordResetTokenRepository;
import com.conglapdev.fashionecommerce.auth.repository.RefreshTokenRepository;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import com.conglapdev.fashionecommerce.shared.security.AuthProtectionService;
import com.conglapdev.fashionecommerce.user.entity.User;
import com.conglapdev.fashionecommerce.user.repository.RoleRepository;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository users;
    @Mock private RoleRepository roles;
    @Mock private EmailVerificationTokenRepository verificationTokens;
    @Mock private RefreshTokenRepository refreshTokens;
    @Mock private PasswordResetTokenRepository resetTokens;
    @Mock private PasswordEncoder passwords;
    @Mock private SecureTokenService secureTokens;
    @Mock private RabbitMQProducer events;
    @Mock private JwtService jwt;
    @Mock private GoogleIdentityVerifier google;
    @Mock private AuthProtectionService protection;
    @Mock private SecurityAuditService audit;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, roles, verificationTokens, refreshTokens, resetTokens,
                passwords, secureTokens, events, jwt, google, protection, audit,
                Duration.ofHours(24), Duration.ofDays(7), Duration.ofMinutes(15));
    }

    @Test
    void forgotPasswordDoesNotCreateTokenWhenRateLimited() {
        when(protection.allowPasswordReset("user@example.com")).thenReturn(false);

        service.forgotPassword(" User@Example.com ");

        verifyNoInteractions(users, resetTokens, events);
    }

    @Test
    void successfulResetInvalidatesEveryTokenForUser() {
        UUID userId = UUID.randomUUID();
        PasswordResetToken token = mock(PasswordResetToken.class);
        User user = mock(User.class);
        when(secureTokens.hash("raw-token")).thenReturn("token-hash");
        when(resetTokens.findByTokenHash("token-hash")).thenReturn(Optional.of(token));
        when(token.isUsable()).thenReturn(true);
        when(token.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);
        when(user.getEmail()).thenReturn("user@example.com");
        when(passwords.encode("NewSecret123")).thenReturn("new-password-hash");

        service.resetPassword("raw-token", "NewSecret123");

        verify(token).use();
        verify(resetTokens).invalidateForUser(userId);
        verify(user).changePassword("new-password-hash");
        verify(events).publish(eq("auth.password.changed"), any());
    }
}
