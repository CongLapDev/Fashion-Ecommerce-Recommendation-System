package com.conglapdev.fashionecommerce.shared.read;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

public interface InventoryAvailabilityReader {
    Set<UUID> findAvailableProductIds(Collection<UUID> productIds);
}
