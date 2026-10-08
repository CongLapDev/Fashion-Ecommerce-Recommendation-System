package com.conglapdev.fashionecommerce.review.dto;

import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateReviewStatusRequest(
        @NotNull(message = "Status is required")
        ReviewStatus status
) {}
