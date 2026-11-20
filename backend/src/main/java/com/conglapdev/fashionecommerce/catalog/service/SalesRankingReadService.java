package com.conglapdev.fashionecommerce.catalog.service;

import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesRankingReadService implements SalesRankingReader {
    private final NamedParameterJdbcTemplate jdbc;
    public SalesRankingReadService(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }
    @Override
    @Transactional(readOnly = true)
    public List<UUID> findCandidates(Set<UUID> excluded, int offset, int size, boolean positiveSalesOnly) {
        String exclusions = excluded.isEmpty() ? "" : " AND p.id NOT IN (:excluded)";
        return jdbc.query("""
                SELECT p.id FROM products p JOIN categories c ON c.id=p.category_id JOIN brands b ON b.id=p.brand_id
                WHERE p.status='ACTIVE' AND c.is_active=true AND b.is_active=true
                """ + (positiveSalesOnly ? " AND p.total_sold>0" : "") + exclusions + " ORDER BY p.total_sold DESC,p.id ASC LIMIT :size OFFSET :offset",
                new org.springframework.jdbc.core.namedparam.MapSqlParameterSource().addValue("excluded", excluded)
                        .addValue("size", Math.max(1, Math.min(size, 100))).addValue("offset", Math.max(0, offset)),
                (row, index) -> row.getObject(1, UUID.class));
    }
}
