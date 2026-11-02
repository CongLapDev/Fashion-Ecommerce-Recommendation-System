package com.conglapdev.fashionecommerce.order.controller;

import com.conglapdev.fashionecommerce.order.dto.*;
import com.conglapdev.fashionecommerce.order.service.OrderReturnService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/orders/{orderId}")
public class OrderReturnController {
    private final OrderReturnService returns;
    public OrderReturnController(OrderReturnService returns) { this.returns = returns; }

    @GetMapping("/return-eligibility")
    public ApiResponse<ReturnEligibilityResponse> eligibility(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return ApiResponse.success(returns.eligibility(UUID.fromString(jwt.getSubject()), orderId));
    }

    @PostMapping("/return-request")
    public ApiResponse<ReturnSummaryResponse> request(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId,
            @Valid @RequestBody CreateReturnRequest request) {
        return ApiResponse.success(returns.request(UUID.fromString(jwt.getSubject()), orderId, request));
    }

    @GetMapping("/return-request")
    public ApiResponse<ReturnSummaryResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return ApiResponse.success(returns.getOwned(UUID.fromString(jwt.getSubject()), orderId));
    }
}
