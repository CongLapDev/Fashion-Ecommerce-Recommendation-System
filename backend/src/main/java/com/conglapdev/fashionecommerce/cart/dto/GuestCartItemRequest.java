package com.conglapdev.fashionecommerce.cart.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record GuestCartItemRequest(
        @NotNull UUID variantId,
        @Min(1) int quantity,
        @NotNull Instant addedAt) {
}
