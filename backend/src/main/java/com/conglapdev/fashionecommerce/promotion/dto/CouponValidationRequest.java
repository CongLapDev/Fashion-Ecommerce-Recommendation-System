package com.conglapdev.fashionecommerce.promotion.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CouponValidationRequest(
        @NotBlank @Size(max = 50) String code,
        @NotEmpty @Size(max = 100) List<@Valid CouponLineRequest> items) {
}
