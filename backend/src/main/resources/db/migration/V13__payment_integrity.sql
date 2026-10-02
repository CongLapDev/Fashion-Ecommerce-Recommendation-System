ALTER TABLE payment_transactions
    ADD CONSTRAINT ck_payment_amount_positive CHECK (amount > 0),
    ADD CONSTRAINT ck_payment_method_zalopay CHECK (method = 'ZALOPAY');

CREATE UNIQUE INDEX uk_payment_order
    ON payment_transactions(order_id);

CREATE UNIQUE INDEX uk_payment_zp_trans_id
    ON payment_transactions(zp_trans_id)
    WHERE zp_trans_id IS NOT NULL;

CREATE INDEX idx_payment_pending_created
    ON payment_transactions(created_at)
    WHERE status = 'PENDING';
