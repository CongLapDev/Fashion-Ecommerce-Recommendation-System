package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.shared.read.dashboard.*;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class DashboardOrderAdapter implements DashboardOrderReader {
    private static final String PERIOD = " event_at>=:start AND event_at<:end AND event_at<=:asOf ";
    private final NamedParameterJdbcTemplate jdbc;
    public DashboardOrderAdapter(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }
    private MapSqlParameterSource params(ReportWindow w) {
        return new MapSqlParameterSource("start", Timestamp.from(w.fromInclusive())).addValue("end", Timestamp.from(w.toExclusive())).addValue("asOf", Timestamp.from(w.asOf()));
    }
    @Override public Financial financial(ReportWindow w) {
        var p = params(w);
        var amounts = jdbc.queryForMap("""
                SELECT coalesce(sum(CASE WHEN kind='SALE' THEN amount ELSE 0 END),0) sales,
                coalesce(sum(CASE WHEN kind='RETURN' THEN amount ELSE 0 END),0) returns,
                count(*) FILTER (WHERE kind='SALE') deliveries,count(*) FILTER (WHERE kind='RETURN') approved
                FROM order_reporting_events WHERE
                """ + PERIOD, p);
        var cohort = jdbc.queryForMap("""
                SELECT count(*) placed,count(*) FILTER (WHERE cancelled_at<=:asOf OR
                    (status='CANCELLED' AND cancelled_at IS NULL AND updated_at<=:asOf)) cancelled
                FROM order_reporting_facts WHERE ordered_at>=:start AND ordered_at<:end AND ordered_at<=:asOf
                """, p);
        long excluded = Objects.requireNonNull(jdbc.queryForObject("""
                SELECT count(*) FROM order_reporting_facts WHERE ordered_at<=:asOf AND status IN ('DELIVERED','COMPLETED','RETURNED')
                AND (delivered_at IS NULL OR paid_evidence_at IS NULL)
                """, p, Long.class));
        return new Financial(decimal(amounts, "sales"), decimal(amounts, "returns"), number(amounts,"deliveries"),
                number(cohort,"placed"), number(cohort,"cancelled"), number(amounts,"approved"), excluded);
    }
    @Override public Series series(ReportWindow w) {
        var p = params(w);
        var daily = jdbc.query("""
                SELECT (event_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date report_date,
                coalesce(sum(amount) FILTER (WHERE kind='SALE'),0) sales,
                coalesce(sum(amount) FILTER (WHERE kind='RETURN'),0) returns,
                count(*) FILTER (WHERE kind='SALE') deliveries FROM order_reporting_events WHERE
                """ + PERIOD + " GROUP BY report_date ORDER BY report_date", p,
                (rs,row) -> new Day(rs.getDate("report_date").toLocalDate(), rs.getBigDecimal("sales"), rs.getBigDecimal("returns"), rs.getLong("deliveries")));
        var statuses = jdbc.query("""
                SELECT CASE WHEN f.updated_at<=:asOf THEN f.status ELSE coalesce(
                    (SELECT h.status FROM order_status_history h WHERE h.order_id=f.id AND h.created_at<=:asOf
                    ORDER BY h.created_at DESC,h.id DESC LIMIT 1),'UNKNOWN') END label,count(*) orders
                FROM order_reporting_facts f WHERE ordered_at>=:start AND ordered_at<:end AND ordered_at<=:asOf GROUP BY label ORDER BY label
                """, p, (rs,row) -> new Slice(rs.getString("label"), rs.getLong("orders"), BigDecimal.ZERO));
        var payments = jdbc.query("SELECT payment_method label,count(*) orders,sum(amount) revenue FROM order_reporting_events WHERE " + PERIOD + " AND kind='SALE' GROUP BY payment_method ORDER BY payment_method", p,
                (rs,row) -> new Slice(rs.getString("label"), rs.getLong("orders"), rs.getBigDecimal("revenue")));
        var categories = jdbc.query("""
                SELECT category_id,max(category_name) category_name,
                coalesce(sum(line_amount) FILTER (WHERE kind='SALE'),0) sales,
                coalesce(sum(line_amount) FILTER (WHERE kind='RETURN'),0) returns,
                bool_or(historical_approximation) approximate FROM order_reporting_line_events WHERE
                """ + PERIOD + " GROUP BY category_id ORDER BY category_name,category_id", p,
                (rs,row) -> new Category(rs.getObject("category_id", UUID.class), rs.getString("category_name"), rs.getBigDecimal("sales"), rs.getBigDecimal("returns"), rs.getBigDecimal("sales").subtract(rs.getBigDecimal("returns")), rs.getBoolean("approximate")));
        return new Series(daily, statuses, payments, categories);
    }
    @Override public List<TopProduct> topProducts(ReportWindow w) {
        return jdbc.query("""
                SELECT product_id,max(product_name) product_name,max(image_url) image,
                coalesce(sum(quantity) FILTER (WHERE kind='SALE'),0) sold,
                coalesce(sum(line_amount) FILTER (WHERE kind='SALE'),0) sales,
                coalesce(sum(quantity) FILTER (WHERE kind='RETURN'),0) returned,
                coalesce(sum(line_amount) FILTER (WHERE kind='RETURN'),0) returns
                FROM order_reporting_line_events WHERE
                """ + PERIOD + " GROUP BY product_id,CASE WHEN product_id IS NULL THEN product_name ELSE '' END HAVING coalesce(sum(quantity) FILTER (WHERE kind='SALE'),0)>0 ORDER BY sold DESC,sales DESC,product_id,product_name LIMIT 5", params(w),
                (rs,row) -> new TopProduct(rs.getObject("product_id",UUID.class), rs.getString("product_name"), rs.getString("image"), rs.getLong("sold"),rs.getBigDecimal("sales"),rs.getLong("returned"),rs.getBigDecimal("returns")));
    }
    @Override public List<TopCustomer> topCustomers(ReportWindow w) {
        return jdbc.query("""
                SELECT user_id,count(*) FILTER (WHERE kind='SALE') orders,
                coalesce(sum(amount) FILTER (WHERE kind='SALE'),0) sales,
                coalesce(sum(amount) FILTER (WHERE kind='RETURN'),0) returns
                FROM order_reporting_events WHERE
                """ + PERIOD + " GROUP BY user_id HAVING count(*) FILTER (WHERE kind='SALE')>0 ORDER BY sales DESC,user_id LIMIT 5", params(w),
                (rs,row) -> new TopCustomer(rs.getObject("user_id",UUID.class), rs.getLong("orders"),rs.getBigDecimal("sales"),rs.getBigDecimal("returns")));
    }
    private static final RowMapper<RecentOrder> ORDER = (rs,row) -> new RecentOrder(rs.getObject("id",UUID.class),rs.getString("order_number"),rs.getObject("user_id",UUID.class),rs.getString("status"),rs.getString("payment_status"),rs.getString("payment_method"),rs.getBigDecimal("total_amount"),rs.getTimestamp("ordered_at").toInstant());
    @Override public Queue codQueue() {
        long count = Objects.requireNonNull(jdbc.queryForObject("SELECT count(*) FROM orders WHERE payment_method='COD' AND status='PENDING'", Map.of(),Long.class));
        return new Queue(count,jdbc.query("SELECT id,order_number,user_id,status,payment_status,payment_method,total_amount,ordered_at FROM orders WHERE payment_method='COD' AND status='PENDING' ORDER BY ordered_at,id LIMIT 5",Map.of(),ORDER));
    }
    @Override public List<RecentOrder> recentOrders() { return jdbc.query("SELECT id,order_number,user_id,status,payment_status,payment_method,total_amount,ordered_at FROM orders ORDER BY ordered_at DESC,id DESC LIMIT 10", Map.of(), ORDER); }
    private static BigDecimal decimal(Map<String,Object> row, String key) { return (BigDecimal)row.get(key); }
    private static long number(Map<String,Object> row, String key) { return ((Number)row.get(key)).longValue(); }
}
