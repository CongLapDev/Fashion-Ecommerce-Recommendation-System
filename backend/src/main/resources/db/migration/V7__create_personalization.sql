CREATE TABLE user_events (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID REFERENCES users(id) ON DELETE SET NULL,
    session_id  VARCHAR(64),
    event_type  VARCHAR(30) NOT NULL
                    CHECK (event_type IN (
                        'VIEW_PRODUCT', 'ADD_TO_CART', 'ADD_TO_WISHLIST',
                        'PURCHASE', 'REVIEW'
                    )),
    product_id  UUID REFERENCES products(id) ON DELETE SET NULL,
    category_id UUID REFERENCES categories(id) ON DELETE SET NULL,
    metadata    JSONB,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_event_identity CHECK (user_id IS NOT NULL OR session_id IS NOT NULL)
);

CREATE TABLE user_preference_snapshots (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category_scores         JSONB NOT NULL DEFAULT '{}',
    brand_scores            JSONB NOT NULL DEFAULT '{}',
    tag_scores              JSONB NOT NULL DEFAULT '{}',
    avg_price_min           DECIMAL(12,2),
    avg_price_max           DECIMAL(12,2),
    preferred_price_center  DECIMAL(12,2),
    style_preferences       JSONB DEFAULT '{}',
    computed_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_user_pref_user UNIQUE (user_id)
);

CREATE TABLE recommendation_logs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type                VARCHAR(20) NOT NULL CHECK (type IN ('IMPRESSION', 'CLICK')),
    source              VARCHAR(30),
    product_ids         JSONB,
    clicked_product_id  UUID REFERENCES products(id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
