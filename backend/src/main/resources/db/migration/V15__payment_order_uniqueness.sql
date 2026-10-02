DROP INDEX uk_payment_active_order;

CREATE UNIQUE INDEX uk_payment_order
    ON payment_transactions(order_id);
