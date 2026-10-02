CREATE UNIQUE INDEX uk_payment_active_order
    ON payment_transactions(order_id)
    WHERE status IN ('PENDING', 'SUCCESS');
