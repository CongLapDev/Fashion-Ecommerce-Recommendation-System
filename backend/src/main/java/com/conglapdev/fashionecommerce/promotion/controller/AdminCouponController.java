package com.conglapdev.fashionecommerce.promotion.controller;

import com.conglapdev.fashionecommerce.promotion.dto.CouponRequest;
import com.conglapdev.fashionecommerce.promotion.dto.CouponResponse;
import com.conglapdev.fashionecommerce.promotion.service.PromotionService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/coupons")
public class AdminCouponController {
    private final PromotionService promotion;

    public AdminCouponController(PromotionService promotion) { this.promotion = promotion; }

    @GetMapping
    public ApiResponse<PageResponse<CouponResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String q) {
        return ApiResponse.success(promotion.list(page, size, active, q));
    }

    @GetMapping("/{id}")
    public ApiResponse<CouponResponse> get(@PathVariable UUID id) {
        return ApiResponse.success(promotion.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CouponResponse> create(@Valid @RequestBody CouponRequest request) {
        return ApiResponse.success(promotion.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<CouponResponse> update(@PathVariable UUID id,
            @Valid @RequestBody CouponRequest request) {
        return ApiResponse.success(promotion.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        promotion.delete(id);
        return ApiResponse.success(null);
    }
}
