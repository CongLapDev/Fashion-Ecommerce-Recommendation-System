package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.shared.read.AdminUserOrderReader;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
public class AdminUserOrderAdapter implements AdminUserOrderReader {
    private final JdbcTemplate jdbc;
    public AdminUserOrderAdapter(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public Overview read(UUID userId) {
        var recent = jdbc.query("""
                SELECT id,order_number,status,payment_status,total_amount,ordered_at FROM orders
                WHERE user_id=? ORDER BY ordered_at DESC,id LIMIT 10
                """, (rs, row) -> new RecentOrder(rs.getObject("id", UUID.class), rs.getString("order_number"),
                rs.getString("status"), rs.getString("payment_status"), rs.getBigDecimal("total_amount"), rs.getTimestamp("ordered_at").toInstant()), userId);
        return jdbc.queryForObject("""
                SELECT count(*) total_orders,
                coalesce(sum(CASE WHEN status IN ('DELIVERED','COMPLETED') THEN 1 ELSE 0 END),0) delivered,
                coalesce(sum(CASE WHEN status='RETURNED' THEN 1 ELSE 0 END),0) returned,
                coalesce(sum(CASE WHEN status IN ('DELIVERED','COMPLETED') AND payment_status='PAID' THEN total_amount ELSE 0 END),0) amount
                FROM orders WHERE user_id=?
                """, (rs, row) -> new Overview(rs.getLong("total_orders"), rs.getLong("delivered"), rs.getLong("returned"), rs.getBigDecimal("amount"), recent), userId);
    }
}
