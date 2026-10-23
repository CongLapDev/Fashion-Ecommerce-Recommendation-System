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
        int schemaVersion,
        BigDecimal ratingScore,
        String poolOrigin) {
    public CandidateRecord(UUID productId,BigDecimal baseScore,UUID categoryId,UUID brandId,BigDecimal price,
            Instant computedAt,int schemaVersion,BigDecimal ratingScore) {
        this(productId,baseScore,categoryId,brandId,price,computedAt,schemaVersion,ratingScore,null);
    }
    public CandidateRecord withPoolOrigin(String origin) {
        return new CandidateRecord(productId,baseScore,categoryId,brandId,price,computedAt,schemaVersion,ratingScore,origin);
    }
    public CandidateRecord(UUID productId, BigDecimal baseScore, UUID categoryId, UUID brandId,
            BigDecimal price, Instant computedAt, int schemaVersion) {
        this(productId, baseScore, categoryId, brandId, price, computedAt, schemaVersion, BigDecimal.ZERO);
    }
}
