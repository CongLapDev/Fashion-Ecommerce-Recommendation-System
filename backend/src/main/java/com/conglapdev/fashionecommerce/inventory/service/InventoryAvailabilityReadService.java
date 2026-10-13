package com.conglapdev.fashionecommerce.inventory.service;

import com.conglapdev.fashionecommerce.shared.read.InventoryAvailabilityReader;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryAvailabilityReadService implements InventoryAvailabilityReader {
    private final NamedParameterJdbcTemplate jdbc;

    public InventoryAvailabilityReadService(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> findAvailableProductIds(Collection<UUID> productIds) {
        if (productIds.isEmpty()) return Set.of();
        return Set.copyOf(jdbc.query("""
                SELECT DISTINCT pv.product_id
                FROM product_variants pv JOIN inventory i ON i.variant_id=pv.id
                WHERE pv.product_id IN (:ids) AND pv.is_active=true
                  AND i.quantity-i.reserved_quantity > 0
                """, Map.of("ids", productIds), (row, index) -> row.getObject(1, UUID.class)));
    }
}
