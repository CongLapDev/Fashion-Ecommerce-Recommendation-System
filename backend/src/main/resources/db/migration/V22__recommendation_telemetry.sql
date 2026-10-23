-- User-owned eligible coverage audience; Recommendation consumes a read projection.
ALTER TABLE user_preference_snapshots ADD COLUMN schema_version INTEGER NOT NULL DEFAULT 1 CHECK (schema_version IN (1,2));
CREATE VIEW recommendation_eligible_customers AS
SELECT u.id FROM users u WHERE u.status='ACTIVE' AND u.email_verified_at IS NOT NULL
AND EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=u.id AND r.name='ROLE_CUSTOMER')
AND NOT EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=u.id AND r.name='ROLE_ADMIN');

-- Separate from legacy recommendation_logs and five-factor user_events.
CREATE TABLE recommendation_telemetry (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    response_id UUID NOT NULL,
    render_id UUID NOT NULL,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id UUID NOT NULL,
    placement VARCHAR(8) NOT NULL CHECK (placement IN ('HOME','PDP')),
    pool_source VARCHAR(24) NOT NULL CHECK (pool_source IN ('PERSONALIZED','TRENDING','CATALOG_FALLBACK')),
    fallback_reason VARCHAR(64),
    item_origin VARCHAR(24) NOT NULL CHECK (item_origin IN ('POOL','CONTEXT_AUGMENTATION')),
    position INTEGER NOT NULL CHECK (position BETWEEN 1 AND 20),
    event_type VARCHAR(10) NOT NULL CHECK (event_type IN ('IMPRESSION','CLICK')),
    is_implicit BOOLEAN NOT NULL DEFAULT false,
    impression_id UUID,
    provenance VARCHAR(16) NOT NULL CHECK (provenance IN ('LIVE','TEST')),
    occurred_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id,render_id,product_id,event_type),
    UNIQUE (id,user_id,render_id,product_id),
    UNIQUE (impression_id),
    FOREIGN KEY (impression_id,user_id,render_id,product_id)
        REFERENCES recommendation_telemetry(id,user_id,render_id,product_id),
    CHECK ((event_type='IMPRESSION' AND impression_id IS NULL) OR (event_type='CLICK' AND impression_id IS NOT NULL))
);
CREATE INDEX idx_telemetry_reporting ON recommendation_telemetry(provenance,event_type,occurred_at,placement,pool_source);
CREATE INDEX idx_telemetry_product_reporting ON recommendation_telemetry(product_id,occurred_at) WHERE event_type='IMPRESSION';
