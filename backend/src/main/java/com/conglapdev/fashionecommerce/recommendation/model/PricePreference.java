package com.conglapdev.fashionecommerce.recommendation.model;

import java.math.BigDecimal;

public record PricePreference(
        int observationCount,
        BigDecimal p25,
        BigDecimal p75,
        BigDecimal center) {

    public static PricePreference empty() {
        return new PricePreference(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
