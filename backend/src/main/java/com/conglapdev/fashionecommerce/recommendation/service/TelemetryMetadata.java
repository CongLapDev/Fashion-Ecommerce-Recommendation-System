package com.conglapdev.fashionecommerce.recommendation.service;

import java.util.Set;

final class TelemetryMetadata {
    static final Set<String> PLACEMENTS = Set.of("HOME", "PDP", "ADD_TO_CART", "CART", "CART_BESTSELLER");
    static final Set<String> POOLS = Set.of("PERSONALIZED", "TRENDING", "CATALOG_FALLBACK", "BESTSELLER");
    static final Set<String> ORIGINS = Set.of("POOL", "CONTEXT_AUGMENTATION", "SALES_RANKING");
    private TelemetryMetadata() {}
    static boolean valid(String placement, String pool, String origin, int position) {
        return placement != null && pool != null && origin != null && PLACEMENTS.contains(placement) && POOLS.contains(pool)
                && ORIGINS.contains(origin) && position >= 1 && position <= 20
                && (!pool.equals("BESTSELLER") || placement.equals("CART_BESTSELLER") && origin.equals("SALES_RANKING"))
                && (!origin.equals("SALES_RANKING") || pool.equals("BESTSELLER"));
    }
}
