package com.conglapdev.fashionecommerce.recommendation.controller;

import com.conglapdev.fashionecommerce.recommendation.service.RecommendationServingService;
import com.conglapdev.fashionecommerce.recommendation.service.RecommendationPresentationService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/recommendations")
public class RecommendationController {
    private final RecommendationServingService serving;
    private final RecommendationPresentationService presentation;
    public RecommendationController(RecommendationServingService serving,RecommendationPresentationService presentation) { this.serving = serving;this.presentation=presentation; }

    @GetMapping
    public ApiResponse<RecommendationPresentationService.Response> recommend(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = "X-Session-Id", required = false) String sessionHeader,
            @RequestParam(required = false) UUID excludeProductId,
            @RequestParam(required = false) UUID contextProductId,
            @RequestParam(defaultValue = "12") int k) {
        UUID sessionId = null;
        if (sessionHeader != null) {
            try {
                sessionId = UUID.fromString(sessionHeader);
                if (!sessionId.toString().equalsIgnoreCase(sessionHeader)) throw new IllegalArgumentException();
            } catch (IllegalArgumentException failure) {
                throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_SESSION_ID", "X-Session-Id must be a UUID");
            }
        }
        return ApiResponse.success(presentation.present(serving.recommend(jwt == null ? null : UUID.fromString(jwt.getSubject()),
                sessionId, excludeProductId, contextProductId, k),jwt,contextProductId==null?"HOME":"PDP"));
    }
}
