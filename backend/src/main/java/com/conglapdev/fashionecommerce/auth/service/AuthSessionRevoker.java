package com.conglapdev.fashionecommerce.auth.service;

import com.conglapdev.fashionecommerce.auth.repository.RefreshTokenRepository;
import com.conglapdev.fashionecommerce.shared.security.UserSessionRevoker;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class AuthSessionRevoker implements UserSessionRevoker {
    private final RefreshTokenRepository tokens;
    public AuthSessionRevoker(RefreshTokenRepository tokens) { this.tokens = tokens; }
    @Transactional(propagation = Propagation.MANDATORY)
    public void revokeSessions(UUID userId) { tokens.deleteAllForUser(userId); }
}
