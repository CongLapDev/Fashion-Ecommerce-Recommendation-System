package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.shared.read.dashboard.DashboardCatalogReader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardCatalogAdapter implements DashboardCatalogReader {
    private final JdbcTemplate jdbc;
    public DashboardCatalogAdapter(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public Counts read() {
        return jdbc.queryForObject("""
                SELECT count(*) total,count(*) FILTER (WHERE status='ACTIVE') active,
                count(*) FILTER (WHERE status='DRAFT') draft,count(*) FILTER (WHERE status='INACTIVE') inactive FROM products
                """, (rs,row) -> new Counts(rs.getLong("total"),rs.getLong("active"),rs.getLong("draft"),rs.getLong("inactive")));
    }
}
