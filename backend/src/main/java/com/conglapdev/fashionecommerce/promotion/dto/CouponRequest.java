package com.conglapdev.fashionecommerce.promotion.dto;

import com.conglapdev.fashionecommerce.promotion.entity.Coupon;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record CouponRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{3,50}") String code,
        @NotNull Coupon.Type type,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal value,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal minOrderAmount,
        @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal maxDiscountAmount,
        @Positive Integer maxUses,
        @NotNull Instant startsAt,
        @NotNull Instant expiresAt,
        boolean active,
        @NotNull Set<UUID> categoryIds,
        Long expectedVersion) {
}
