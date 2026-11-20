package com.conglapdev.fashionecommerce.shared.read;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface CartContextReader {
    List<Line> findCartVariants(UUID userId);
    record Line(UUID variantId, Instant addedAt) {}
}
