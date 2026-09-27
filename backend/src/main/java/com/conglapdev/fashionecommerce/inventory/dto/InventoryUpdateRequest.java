package com.conglapdev.fashionecommerce.inventory.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record InventoryUpdateRequest(
        @NotNull @PositiveOrZero Integer quantity,
        @NotNull @PositiveOrZero Integer reorderThreshold,
        @NotNull @PositiveOrZero Long expectedVersion) {
}
