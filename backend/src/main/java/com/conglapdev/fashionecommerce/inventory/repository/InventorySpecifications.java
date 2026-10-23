package com.conglapdev.fashionecommerce.inventory.repository;

import com.conglapdev.fashionecommerce.inventory.entity.Inventory;
import com.conglapdev.fashionecommerce.inventory.domain.StockStatus;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

public final class InventorySpecifications {
    private InventorySpecifications() {
    }

    public static Specification<Inventory> filter(
            UUID variantId, Boolean lowStock, Collection<UUID> catalogVariantIds) {
        return filter(variantId, lowStock, catalogVariantIds, null);
    }

    public static Specification<Inventory> filter(
            UUID variantId, Boolean lowStock, Collection<UUID> catalogVariantIds, StockStatus stockStatus) {
        return (root, query, cb) -> {
            var predicate = cb.conjunction();
            if (variantId != null) predicate = cb.and(predicate, cb.equal(root.get("variantId"), variantId));
            if (catalogVariantIds != null) predicate = cb.and(predicate, root.get("variantId").in(catalogVariantIds));
            var available = cb.diff(root.<Integer>get("quantity"), root.<Integer>get("reservedQuantity"));
            if (stockStatus != null) {
                var condition = switch (stockStatus) {
                    case LOW -> cb.and(cb.gt(available, 0), cb.le(available, root.get("reorderThreshold")));
                    case OUT_OF_STOCK -> cb.le(available, 0);
                    case HEALTHY -> cb.gt(available, root.get("reorderThreshold"));
                };
                predicate = cb.and(predicate, condition);
            } else if (lowStock != null) {
                var comparison = cb.le(available, root.get("reorderThreshold"));
                predicate = cb.and(predicate, lowStock ? comparison : cb.not(comparison));
            }
            return predicate;
        };
    }
}
