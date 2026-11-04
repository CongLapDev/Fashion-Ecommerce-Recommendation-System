package com.conglapdev.fashionecommerce.recommendation.dto;

import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;

public record BestsellerRequest(@Size(max=1000) List<@NotNull UUID> guestVariantIds,
        @Size(max=20) List<@NotNull UUID> excludeProductIds, @Min(1) @Max(20) Integer limit) {
    public BestsellerRequest {
        guestVariantIds = guestVariantIds == null ? List.of() : List.copyOf(guestVariantIds);
        excludeProductIds = excludeProductIds == null ? List.of() : List.copyOf(excludeProductIds);
        limit = limit == null ? 8 : limit;
    }
}
