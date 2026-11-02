package com.conglapdev.fashionecommerce.shared.read;

import java.time.Instant;
import java.util.UUID;

public interface AdminRecommendationReader {
    Snapshot read(UUID userId);
    record Snapshot(Instant lastComputedAt, Integer candidateCount, boolean cacheAvailable) {}
}
