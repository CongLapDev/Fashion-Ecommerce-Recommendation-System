package com.conglapdev.fashionecommerce.order.controller;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.dto.OrderDetailResponse;
import com.conglapdev.fashionecommerce.order.dto.AdminOrderSummaryResponse;
import com.conglapdev.fashionecommerce.order.dto.OrderWorkQueueResponse;
import com.conglapdev.fashionecommerce.order.dto.UpdateOrderStatusRequest;
import com.conglapdev.fashionecommerce.order.service.OrderService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/v1/admin/orders")
public class AdminOrderController {
    private final OrderService orders;

    public AdminOrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping
    public ApiResponse<PageResponse<AdminOrderSummaryResponse>> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) PaymentStatus paymentStatus,
            @RequestParam(required = false) com.conglapdev.fashionecommerce.order.domain.PaymentMethod paymentMethod,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean oldestFirst,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success(orders.listForWorkbench(status, paymentStatus, paymentMethod, search, page, size, oldestFirst));
    }

    @GetMapping("/work-queue")
    public ApiResponse<OrderWorkQueueResponse> workQueue() {
        return ApiResponse.success(orders.workQueue());
    }

    @GetMapping("/{orderId}")
    public ApiResponse<OrderDetailResponse> get(@PathVariable UUID orderId) {
        return ApiResponse.success(orders.getAdmin(orderId));
    }

    @PatchMapping("/{orderId}/status")
    public ApiResponse<OrderDetailResponse> updateStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID orderId,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        return ApiResponse.success(
                orders.updateStatus(UUID.fromString(jwt.getSubject()), orderId, request),
                "Order status updated");
    }
}
