package com.conglapdev.fashionecommerce.promotion.dto;

import com.conglapdev.fashionecommerce.promotion.entity.Coupon;
import java.math.BigDecimal;

public record CouponValidationResponse(
        String code, Coupon.Type type, BigDecimal subtotal, BigDecimal eligibleSubtotal,
        BigDecimal discountAmount, BigDecimal totalAfterDiscount) {
}
