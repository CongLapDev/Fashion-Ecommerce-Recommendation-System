package com.conglapdev.fashionecommerce.inventory.service;

import com.conglapdev.fashionecommerce.shared.read.ChatInventoryReader;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChatInventoryAdapter implements ChatInventoryReader {
    private final NamedParameterJdbcTemplate jdbc;
    public ChatInventoryAdapter(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }
    @Override
    public Set<UUID> availableVariants(Collection<UUID> ids) {
        if (ids.isEmpty()) return Set.of();
        return Set.copyOf(jdbc.query("SELECT variant_id FROM inventory WHERE variant_id IN (:ids) AND quantity-reserved_quantity > 0",
                Map.of("ids", ids), (row, index) -> row.getObject(1, UUID.class)));
    }
    @Override
    public Map<UUID, Long> availableQuantities(Collection<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        return jdbc.query("SELECT variant_id, quantity-reserved_quantity AS available FROM inventory WHERE variant_id IN (:ids) AND quantity-reserved_quantity > 0",
                Map.of("ids", ids), rs -> {
                    var result = new java.util.HashMap<UUID, Long>();
                    while (rs.next()) result.put(rs.getObject("variant_id", UUID.class), rs.getLong("available"));
                    return Map.copyOf(result);
                });
    }
}
