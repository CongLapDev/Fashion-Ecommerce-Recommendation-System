ALTER TABLE user_preference_snapshots
    ADD COLUMN price_preference JSONB NOT NULL DEFAULT '{"observationCount":0,"p25":0,"p75":0,"center":0}'::jsonb,
    ADD COLUMN interaction_count BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN last_computed_at TIMESTAMPTZ;

UPDATE user_preference_snapshots
SET last_computed_at = computed_at
WHERE last_computed_at IS NULL;

ALTER TABLE user_preference_snapshots
    ALTER COLUMN last_computed_at SET NOT NULL,
    ALTER COLUMN last_computed_at SET DEFAULT NOW();
