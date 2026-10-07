package com.conglapdev.fashionecommerce.order.repository;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.time.LocalDate;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OrderNumberRepository {
    private final JdbcTemplate jdbc;

    public OrderNumberRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public int next(LocalDate date) {
        try {
            Integer value = jdbc.queryForObject("""
                    INSERT INTO order_daily_counters(order_date, last_value)
                    VALUES (?, 1)
                    ON CONFLICT (order_date) DO UPDATE
                    SET last_value = order_daily_counters.last_value + 1
                    WHERE order_daily_counters.last_value < 99999
                    RETURNING last_value
                    """, Integer.class, date);
            return value == null ? exhausted() : value;
        } catch (EmptyResultDataAccessException exception) {
            return exhausted();
        }
    }

    private static int exhausted() {
        throw new AppException(HttpStatus.CONFLICT, "ORDER_NUMBER_EXHAUSTED",
                "Daily order number range is exhausted");
    }
}
