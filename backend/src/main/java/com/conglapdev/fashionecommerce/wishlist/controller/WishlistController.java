package com.conglapdev.fashionecommerce.wishlist.controller;

import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.wishlist.dto.WishlistItemRequest;
import com.conglapdev.fashionecommerce.wishlist.dto.WishlistItemResponse;
import com.conglapdev.fashionecommerce.wishlist.dto.WishlistResponse;
import com.conglapdev.fashionecommerce.wishlist.service.WishlistService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/wishlist")
public class WishlistController {
    private final WishlistService wishlist;

    public WishlistController(WishlistService wishlist) { this.wishlist = wishlist; }

    @GetMapping
    public ApiResponse<WishlistResponse> get(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(wishlist.get(userId(jwt)));
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WishlistItemResponse> add(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody WishlistItemRequest request) {
        return ApiResponse.success(wishlist.add(userId(jwt), request), "Wishlist item added");
    }

    @DeleteMapping("/items/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID productId) {
        wishlist.delete(userId(jwt), productId);
    }

    private UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }
}
