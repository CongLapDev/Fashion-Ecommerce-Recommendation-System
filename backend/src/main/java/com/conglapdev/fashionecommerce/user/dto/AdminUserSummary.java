package com.conglapdev.fashionecommerce.user.dto;

import java.time.Instant;
import java.util.*;

public record AdminUserSummary(UUID id, String email, String fullName, String avatarUrl, String status,
        boolean emailVerified, Instant createdAt, long securityVersion, List<String> roles) {}
