CREATE TABLE order_returns (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL UNIQUE REFERENCES orders(id),
    user_id UUID NOT NULL REFERENCES users(id),
    status VARCHAR(20) NOT NULL CHECK (status IN ('REQUESTED', 'APPROVED', 'REJECTED')),
    reason VARCHAR(1000) NOT NULL,
    admin_note VARCHAR(1000),
    requested_at TIMESTAMPTZ NOT NULL,
    decided_at TIMESTAMPTZ,
    decided_by UUID REFERENCES users(id),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_return_decision CHECK (
        (status = 'REQUESTED' AND decided_at IS NULL AND decided_by IS NULL)
        OR (status IN ('APPROVED', 'REJECTED') AND decided_at IS NOT NULL AND decided_by IS NOT NULL)
    ),
    CONSTRAINT ck_return_reason CHECK (length(trim(reason)) > 0),
    CONSTRAINT ck_return_rejection CHECK (status <> 'REJECTED' OR (admin_note IS NOT NULL AND length(trim(admin_note)) > 0))
);
CREATE INDEX idx_order_returns_status_requested ON order_returns(status, requested_at DESC, id);

CREATE TABLE inventory_return_receipts (
    return_id UUID PRIMARY KEY REFERENCES order_returns(id),
    items_fingerprint VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE coupon_return_receipts (
    return_id UUID PRIMARY KEY REFERENCES order_returns(id),
    order_id UUID NOT NULL UNIQUE REFERENCES orders(id),
    coupon_id UUID NOT NULL REFERENCES coupons(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
