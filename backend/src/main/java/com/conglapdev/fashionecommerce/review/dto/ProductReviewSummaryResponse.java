package com.conglapdev.fashionecommerce.review.dto;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public record ProductReviewSummaryResponse(
        UUID productId,
        BigDecimal avgRating,
        long reviewCount,
        Map<Integer, Long> ratingBreakdown
) {}
