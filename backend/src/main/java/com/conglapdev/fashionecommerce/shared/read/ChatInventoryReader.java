package com.conglapdev.fashionecommerce.shared.read;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface ChatInventoryReader {
    Set<UUID> availableVariants(Collection<UUID> variantIds);

    /** Availability alone proves only one unit; owners can expose the exact sellable quantity. */
    default Map<UUID, Long> availableQuantities(Collection<UUID> variantIds) {
        return availableVariants(variantIds).stream().collect(java.util.stream.Collectors.toMap(id -> id, id -> 1L));
    }
}
