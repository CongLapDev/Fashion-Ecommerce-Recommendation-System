package com.conglapdev.fashionecommerce.cart.controller;

import com.conglapdev.fashionecommerce.cart.dto.CartItemRequest;
import com.conglapdev.fashionecommerce.cart.dto.CartMergeRequest;
import com.conglapdev.fashionecommerce.cart.dto.CartMergeResponse;
import com.conglapdev.fashionecommerce.cart.dto.CartQuantityRequest;
import com.conglapdev.fashionecommerce.cart.dto.CartResponse;
import com.conglapdev.fashionecommerce.cart.service.CartService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/cart")
public class CartController {
    private final CartService carts;

    public CartController(CartService carts) { this.carts = carts; }

    @GetMapping
    public ApiResponse<CartResponse> get(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(carts.get(userId(jwt)));
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CartResponse> add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CartItemRequest request) {
        return ApiResponse.success(carts.add(userId(jwt), request), "Cart item added");
    }

    @PutMapping("/items/{itemId}")
    public ApiResponse<CartResponse> update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID itemId,
            @Valid @RequestBody CartQuantityRequest request) {
        return ApiResponse.success(carts.update(userId(jwt), itemId, request));
    }

    @DeleteMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID itemId) {
        carts.delete(userId(jwt), itemId);
    }

    @PostMapping("/merge")
    public ApiResponse<CartMergeResponse> merge(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CartMergeRequest request) {
        return ApiResponse.success(carts.merge(userId(jwt), request), "Guest cart merged");
    }

    private UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }
}
