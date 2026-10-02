package com.conglapdev.fashionecommerce.promotion.controller;

import com.conglapdev.fashionecommerce.promotion.dto.CouponValidationRequest;
import com.conglapdev.fashionecommerce.promotion.dto.CouponValidationResponse;
import com.conglapdev.fashionecommerce.promotion.service.PromotionService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/coupons")
public class CouponController {
    private final PromotionService promotion;

    public CouponController(PromotionService promotion) { this.promotion = promotion; }

    @PostMapping("/validate")
    public ApiResponse<CouponValidationResponse> validate(
            @Valid @RequestBody CouponValidationRequest request) {
        return ApiResponse.success(promotion.validate(request));
    }
}
