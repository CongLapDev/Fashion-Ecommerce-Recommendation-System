package com.conglapdev.fashionecommerce.recommendation.dto;

import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;

public record CartRecommendationRequest(
        @NotNull @Pattern(regexp = "ADD_TO_CART|CART") String placement,
        UUID anchorVariantId,
        @Size(max = 100) List<@NotNull UUID> guestVariantIds,
        @Size(max = 1000) List<@NotNull UUID> guestExclusionVariantIds,
        @Min(1) @Max(20) Integer limit) {
    public CartRecommendationRequest {
        guestVariantIds = guestVariantIds == null ? List.of() : List.copyOf(guestVariantIds);
        guestExclusionVariantIds = guestExclusionVariantIds == null ? List.of() : List.copyOf(guestExclusionVariantIds);
        limit = limit == null ? 8 : limit;
    }
}
