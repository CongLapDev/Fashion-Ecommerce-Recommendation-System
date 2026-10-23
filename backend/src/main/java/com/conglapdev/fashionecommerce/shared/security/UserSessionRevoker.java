package com.conglapdev.fashionecommerce.shared.security;

import java.util.UUID;

/** Auth owns session storage; caller must hold the owning User lock. */
public interface UserSessionRevoker { void revokeSessions(UUID userId); }
