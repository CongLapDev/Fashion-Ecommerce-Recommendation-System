package com.conglapdev.fashionecommerce.inventory.service;

import com.conglapdev.fashionecommerce.shared.read.dashboard.DashboardInventoryReader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardInventoryAdapter implements DashboardInventoryReader {
    private final JdbcTemplate jdbc;
    public DashboardInventoryAdapter(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public Stock read() {
        return jdbc.queryForObject("""
                SELECT count(*) FILTER (WHERE quantity-reserved_quantity>0 AND quantity-reserved_quantity<=reorder_threshold) low,
                count(*) FILTER (WHERE quantity-reserved_quantity<=0) out
                FROM inventory i JOIN catalog_active_skus c ON c.variant_id=i.variant_id
                """, (rs,row) -> new Stock(rs.getLong("low"), rs.getLong("out")));
    }
}
