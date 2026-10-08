package com.conglapdev.fashionecommerce.review.dto;

import java.util.UUID;

public record ReviewEligibilityResponse(
        boolean eligible,
        UUID orderItemId,
        String reasonCode
) {
    public static ReviewEligibilityResponse eligible(UUID orderItemId) {
        return new ReviewEligibilityResponse(true, orderItemId, null);
    }

    public static ReviewEligibilityResponse ineligible(String reasonCode) {
        return new ReviewEligibilityResponse(false, null, reasonCode);
    }
}
