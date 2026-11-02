package com.conglapdev.fashionecommerce.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateReturnRequest(@NotBlank @Size(max = 1000) String reason) {
    @Override public String toString() { return "CreateReturnRequest[reason=***]"; }
}
