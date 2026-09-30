package com.conglapdev.fashionecommerce.promotion.dto;

import com.conglapdev.fashionecommerce.promotion.entity.Coupon;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record CouponResponse(
        UUID id, String code, Coupon.Type type, BigDecimal value, BigDecimal minOrderAmount,
        BigDecimal maxDiscountAmount, Integer maxUses, int usedCount, Instant startsAt,
        Instant expiresAt, boolean active, Set<UUID> categoryIds, long version,
        Instant createdAt, Instant updatedAt) {
    public static CouponResponse from(Coupon coupon) {
        return new CouponResponse(coupon.getId(), coupon.getCode(), coupon.getType(), coupon.getValue(),
                coupon.getMinOrderAmount(), coupon.getMaxDiscountAmount(), coupon.getMaxUses(),
                coupon.getUsedCount(), coupon.getStartsAt(), coupon.getExpiresAt(), coupon.isActive(),
                coupon.getCategories().stream().map(category -> category.getId()).collect(Collectors.toSet()),
                coupon.getVersion(), coupon.getCreatedAt(), coupon.getUpdatedAt());
    }
}
