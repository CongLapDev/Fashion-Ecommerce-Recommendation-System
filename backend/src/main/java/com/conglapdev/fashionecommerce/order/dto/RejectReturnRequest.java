package com.conglapdev.fashionecommerce.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RejectReturnRequest(@NotNull @Min(0) Long expectedVersion, @NotBlank @Size(max = 1000) String reason) {
    @Override public String toString() { return "RejectReturnRequest[expectedVersion=" + expectedVersion + ", reason=***]"; }
}
