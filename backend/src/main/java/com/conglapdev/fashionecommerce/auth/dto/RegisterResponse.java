package com.conglapdev.fashionecommerce.auth.dto;

import java.util.UUID;

public record RegisterResponse(UUID userId, boolean verificationRequired) {}
