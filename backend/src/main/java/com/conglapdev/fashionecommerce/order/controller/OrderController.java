package com.conglapdev.fashionecommerce.order.controller;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.dto.CancelOrderRequest;
import com.conglapdev.fashionecommerce.order.dto.CheckoutRequest;
import com.conglapdev.fashionecommerce.order.dto.CheckoutResponse;
import com.conglapdev.fashionecommerce.order.dto.OrderDetailResponse;
import com.conglapdev.fashionecommerce.order.dto.OrderSummaryResponse;
import com.conglapdev.fashionecommerce.order.service.OrderCheckoutService;
import com.conglapdev.fashionecommerce.order.service.OrderService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/v1/orders")
public class OrderController {
    private final OrderCheckoutService checkout;
    private final OrderService orders;

    public OrderController(OrderCheckoutService checkout, OrderService orders) {
        this.checkout = checkout;
        this.orders = orders;
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CheckoutResponse> checkout(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CheckoutRequest request) {
        return ApiResponse.success(checkout.checkout(userId(jwt), request), "Order placed");
    }

    @GetMapping
    public ApiResponse<PageResponse<OrderSummaryResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return ApiResponse.success(orders.list(userId(jwt), status, page, size));
    }

    @GetMapping("/{orderId}")
    public ApiResponse<OrderDetailResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return ApiResponse.success(orders.get(userId(jwt), orderId));
    }

    @PostMapping("/{orderId}/cancel")
    public ApiResponse<OrderDetailResponse> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId,
            @Valid @RequestBody(required = false) CancelOrderRequest request) {
        return ApiResponse.success(orders.cancel(userId(jwt), orderId,
                request == null ? new CancelOrderRequest(null) : request), "Order cancelled");
    }

    private static UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }
}
