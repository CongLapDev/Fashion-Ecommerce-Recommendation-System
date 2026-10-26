CREATE TABLE admin_notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type VARCHAR(50) NOT NULL CHECK (type IN ('ORDER_NEEDS_ACTION', 'RETURN_REQUESTED', 'REVIEW_PENDING', 'LOW_STOCK_ALERT')),
    title VARCHAR(255) NOT NULL,
    content TEXT,
    ref_type VARCHAR(30),
    ref_id UUID,
    source_event_id VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_admin_notifications_source_event UNIQUE (source_event_id)
);

CREATE TABLE admin_notification_recipients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id UUID NOT NULL REFERENCES admin_notifications(id) ON DELETE CASCADE,
    admin_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_admin_notification_recipient UNIQUE (notification_id, admin_id),
    CONSTRAINT ck_admin_notification_read CHECK ((is_read AND read_at IS NOT NULL) OR (NOT is_read AND read_at IS NULL))
);

CREATE INDEX idx_admin_notification_recipient_unread
    ON admin_notification_recipients (admin_id, is_read, created_at DESC);
CREATE INDEX idx_admin_notification_recipient_timeline
    ON admin_notification_recipients (admin_id, created_at DESC);
