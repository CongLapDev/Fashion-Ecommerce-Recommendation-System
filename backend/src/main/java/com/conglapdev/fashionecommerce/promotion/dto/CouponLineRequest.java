package com.conglapdev.fashionecommerce.promotion.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record CouponLineRequest(@NotNull UUID variantId, @Positive int quantity) {
}
