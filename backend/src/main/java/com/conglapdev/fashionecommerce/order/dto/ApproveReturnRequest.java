package com.conglapdev.fashionecommerce.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApproveReturnRequest(@NotNull @Min(0) Long expectedVersion, @Size(max = 1000) String adminNote) {
    @Override public String toString() { return "ApproveReturnRequest[expectedVersion=" + expectedVersion + ", adminNote=***]"; }
}
