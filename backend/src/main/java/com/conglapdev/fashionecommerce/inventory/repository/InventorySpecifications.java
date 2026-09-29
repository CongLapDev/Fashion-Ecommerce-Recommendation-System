package com.conglapdev.fashionecommerce.inventory.repository;

import com.conglapdev.fashionecommerce.inventory.entity.Inventory;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

public final class InventorySpecifications {
    private InventorySpecifications() {
    }

    public static Specification<Inventory> filter(
            UUID variantId, Boolean lowStock, Collection<UUID> catalogVariantIds) {
        return (root, query, cb) -> {
            var predicate = cb.conjunction();
            if (variantId != null) predicate = cb.and(predicate, cb.equal(root.get("variantId"), variantId));
            if (catalogVariantIds != null) predicate = cb.and(predicate, root.get("variantId").in(catalogVariantIds));
            if (lowStock != null) {
                var available = cb.diff(root.get("quantity"), root.get("reservedQuantity"));
                var comparison = cb.le(available, root.get("reorderThreshold"));
                predicate = cb.and(predicate, lowStock ? comparison : cb.not(comparison));
            }
            return predicate;
        };
    }
}
