package com.conglapdev.fashionecommerce.shared.read;

import java.util.List;
import java.util.UUID;

public interface PurchaseEligibilityReader {
    List<UUID> findEligibleOrderItemIds(UUID userId, UUID productId);

    boolean isOrderItemEligible(UUID userId, UUID productId, UUID orderItemId);
}
