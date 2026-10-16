package com.conglapdev.fashionecommerce.recommendation.controller;

import com.conglapdev.fashionecommerce.recommendation.service.RecommendationPrecomputeCoordinator;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/recommendations/users")
public class RecommendationAdminController {
    private final RecommendationPrecomputeCoordinator coordinator;
    public RecommendationAdminController(RecommendationPrecomputeCoordinator coordinator) { this.coordinator = coordinator; }

    @PostMapping("/{userId}/recompute")
    public ApiResponse<RecommendationPrecomputeCoordinator.RecomputeResult> recompute(@PathVariable UUID userId) {
        return ApiResponse.success(coordinator.recompute(userId));
    }
}
