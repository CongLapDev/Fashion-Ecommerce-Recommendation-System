package com.conglapdev.fashionecommerce.order.controller;

import com.conglapdev.fashionecommerce.order.domain.ReturnStatus;
import com.conglapdev.fashionecommerce.order.dto.*;
import com.conglapdev.fashionecommerce.order.service.OrderReturnService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/admin/returns")
public class AdminReturnController {
    private final OrderReturnService returns;
    public AdminReturnController(OrderReturnService returns) { this.returns = returns; }

    @GetMapping
    public ApiResponse<PageResponse<ReturnSummaryResponse>> list(@RequestParam(required = false) ReturnStatus status,
            @RequestParam(required = false) String search, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(returns.list(status, search, page, size));
    }

    @GetMapping("/pending-count")
    public ApiResponse<Map<String, Long>> pendingCount() { return ApiResponse.success(Map.of("count", returns.pendingCount())); }

    @GetMapping("/{id}")
    public ApiResponse<ReturnDetailResponse> detail(@PathVariable UUID id) { return ApiResponse.success(returns.detail(id)); }

    @PostMapping("/{id}/approve")
    public ApiResponse<ReturnSummaryResponse> approve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody ApproveReturnRequest request) {
        return ApiResponse.success(returns.approve(UUID.fromString(jwt.getSubject()), id, request));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<ReturnSummaryResponse> reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody RejectReturnRequest request) {
        return ApiResponse.success(returns.reject(UUID.fromString(jwt.getSubject()), id, request));
    }
}
