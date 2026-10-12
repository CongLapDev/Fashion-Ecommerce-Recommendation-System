package com.conglapdev.fashionecommerce.recommendation.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CandidateRecord(
        UUID productId,
        BigDecimal baseScore,
        UUID categoryId,
        UUID brandId,
        BigDecimal price,
        Instant computedAt,
        int schemaVersion) {}
