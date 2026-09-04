CREATE TABLE notifications (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type        VARCHAR(30) NOT NULL CHECK (type IN ('ORDER_STATUS', 'PROMOTION', 'SYSTEM')),
    title       VARCHAR(255) NOT NULL,
    content     TEXT,
    is_read     BOOLEAN NOT NULL DEFAULT FALSE,
    ref_type    VARCHAR(30),
    ref_id      UUID,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    read_at     TIMESTAMPTZ
);
