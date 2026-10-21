package com.conglapdev.fashionecommerce.review.service;

import com.conglapdev.fashionecommerce.shared.read.dashboard.DashboardReviewReader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardReviewAdapter implements DashboardReviewReader {
    private final JdbcTemplate jdbc;
    public DashboardReviewAdapter(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public long pendingCount() { return java.util.Objects.requireNonNull(jdbc.queryForObject("SELECT count(*) FROM reviews WHERE status='PENDING'",Long.class)); }
}
