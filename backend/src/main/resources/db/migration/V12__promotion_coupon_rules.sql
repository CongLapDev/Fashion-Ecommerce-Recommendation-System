ALTER TABLE coupons
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_coupons_min_order_non_negative CHECK (min_order_amount >= 0),
    ADD CONSTRAINT ck_coupons_max_discount_positive CHECK (max_discount_amount IS NULL OR max_discount_amount > 0),
    ADD CONSTRAINT ck_coupons_max_uses_positive CHECK (max_uses IS NULL OR max_uses > 0),
    ADD CONSTRAINT ck_coupons_used_count_valid CHECK (used_count >= 0 AND (max_uses IS NULL OR used_count <= max_uses)),
    ADD CONSTRAINT ck_coupons_valid_period CHECK (starts_at < expires_at),
    ADD CONSTRAINT ck_coupons_percentage_value CHECK (type <> 'PERCENTAGE' OR value <= 100);

UPDATE coupons SET min_order_amount = 0 WHERE min_order_amount IS NULL;
ALTER TABLE coupons ALTER COLUMN min_order_amount SET NOT NULL;

UPDATE coupons SET code = UPPER(TRIM(code));
CREATE UNIQUE INDEX uk_coupons_code_ci ON coupons (UPPER(code));

CREATE TABLE coupon_categories (
    coupon_id UUID NOT NULL REFERENCES coupons(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES categories(id) ON DELETE RESTRICT,
    PRIMARY KEY (coupon_id, category_id)
);

CREATE INDEX idx_coupon_categories_category ON coupon_categories(category_id);
