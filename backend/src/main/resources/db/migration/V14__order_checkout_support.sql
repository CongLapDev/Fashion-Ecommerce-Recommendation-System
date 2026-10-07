CREATE TABLE order_daily_counters (
    order_date DATE PRIMARY KEY,
    last_value INT NOT NULL CHECK (last_value BETWEEN 1 AND 99999)
);

CREATE INDEX idx_orders_user_ordered_at
    ON orders(user_id, ordered_at DESC);
