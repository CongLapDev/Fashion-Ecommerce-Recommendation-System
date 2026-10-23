package com.conglapdev.fashionecommerce.user.dto;

import com.conglapdev.fashionecommerce.shared.read.*;
import java.time.Instant;
import java.util.*;

public record AdminUserDetail(AdminUserSummary user, String phone, AdminUserOrderReader.Overview orders,
        AdminRecommendationReader.Snapshot recommendation, List<StatusDecision> statusHistory) {
    public record StatusDecision(UUID adminId, String previousStatus, String status, String reason,
            long securityVersion, Instant createdAt) {}
}
