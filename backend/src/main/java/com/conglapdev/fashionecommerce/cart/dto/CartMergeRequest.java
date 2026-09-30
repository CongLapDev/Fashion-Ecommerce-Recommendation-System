package com.conglapdev.fashionecommerce.cart.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record CartMergeRequest(
        @Min(1) @Max(1) int version,
        @NotNull List<@Valid GuestCartItemRequest> items) {
}
