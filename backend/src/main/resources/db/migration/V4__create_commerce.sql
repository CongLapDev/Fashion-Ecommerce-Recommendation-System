CREATE TABLE carts (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_carts_user UNIQUE (user_id)
);

CREATE TABLE cart_items (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    cart_id     UUID NOT NULL REFERENCES carts(id) ON DELETE CASCADE,
    variant_id  UUID NOT NULL REFERENCES product_variants(id),
    quantity    INT NOT NULL CHECK (quantity > 0),
    added_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_cart_items_cart_variant UNIQUE (cart_id, variant_id)
);

CREATE TABLE wishlist_items (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id  UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    added_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_wishlist_user_product UNIQUE (user_id, product_id)
);

CREATE TABLE coupons (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code                VARCHAR(50) NOT NULL,
    type                VARCHAR(20) NOT NULL CHECK (type IN ('PERCENTAGE', 'FIXED_AMOUNT')),
    value               DECIMAL(12,2) NOT NULL CHECK (value > 0),
    min_order_amount    DECIMAL(12,2) DEFAULT 0,
    max_discount_amount DECIMAL(12,2),
    max_uses            INT,
    used_count          INT NOT NULL DEFAULT 0,
    starts_at           TIMESTAMPTZ NOT NULL,
    expires_at          TIMESTAMPTZ NOT NULL,
    is_active           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_coupons_code UNIQUE (code)
);

CREATE TABLE orders (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_number        VARCHAR(20) NOT NULL,
    user_id             UUID NOT NULL REFERENCES users(id),
    shipping_name       VARCHAR(150) NOT NULL,
    shipping_phone      VARCHAR(20) NOT NULL,
    shipping_province   VARCHAR(100) NOT NULL,
    shipping_district   VARCHAR(100) NOT NULL,
    shipping_ward       VARCHAR(100),
    shipping_street     VARCHAR(255) NOT NULL,
    shipping_method     VARCHAR(10) NOT NULL DEFAULT 'STANDARD'
                            CHECK (shipping_method IN ('STANDARD', 'EXPRESS')),
    subtotal            DECIMAL(12,2) NOT NULL,
    shipping_fee        DECIMAL(12,2) NOT NULL DEFAULT 0,
    discount_amount     DECIMAL(12,2) NOT NULL DEFAULT 0,
    total_amount        DECIMAL(12,2) NOT NULL,
    payment_method      VARCHAR(30) NOT NULL DEFAULT 'COD'
                            CHECK (payment_method IN ('COD', 'ZALOPAY')),
    payment_status      VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                            CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED')),
    status              VARCHAR(30) NOT NULL DEFAULT 'PENDING'
                            CHECK (status IN (
                                'PENDING', 'CONFIRMED', 'PROCESSING', 'SHIPPED',
                                'DELIVERED', 'COMPLETED', 'CANCELLED', 'RETURNED'
                            )),
    coupon_code         VARCHAR(50),
    notes               TEXT,
    ordered_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_orders_number UNIQUE (order_number)
);

CREATE TABLE order_items (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id                UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    variant_id              UUID REFERENCES product_variants(id) ON DELETE SET NULL,
    product_name_snapshot   VARCHAR(300) NOT NULL,
    variant_sku_snapshot    VARCHAR(100) NOT NULL,
    variant_size_snapshot   VARCHAR(20),
    variant_color_snapshot  VARCHAR(50),
    variant_image_snapshot  TEXT,
    unit_price_snapshot     DECIMAL(12,2) NOT NULL,
    quantity                INT NOT NULL CHECK (quantity > 0),
    subtotal                DECIMAL(12,2) NOT NULL
);

CREATE TABLE order_status_history (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id    UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    status      VARCHAR(30) NOT NULL
                    CHECK (status IN (
                        'PENDING', 'CONFIRMED', 'PROCESSING', 'SHIPPED',
                        'DELIVERED', 'COMPLETED', 'CANCELLED', 'RETURNED'
                    )),
    note        TEXT,
    changed_by  UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
