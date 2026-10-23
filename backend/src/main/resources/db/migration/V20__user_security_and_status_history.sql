ALTER TABLE users ADD COLUMN security_version BIGINT NOT NULL DEFAULT 0 CHECK (security_version >= 0);
ALTER TABLE users ADD COLUMN status_before_ban VARCHAR(20) CHECK (status_before_ban IN ('ACTIVE', 'INACTIVE'));

CREATE TABLE user_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    admin_id UUID REFERENCES users(id) ON DELETE SET NULL,
    previous_status VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    reason VARCHAR(1000) NOT NULL CHECK (length(trim(reason)) > 0),
    security_version BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_user_status_history_user_time ON user_status_history(user_id, created_at DESC);
