CREATE UNIQUE INDEX uk_user_events_idempotency_key
    ON user_events ((metadata ->> 'idempotencyKey'))
    WHERE metadata ? 'idempotencyKey'
      AND NULLIF(metadata ->> 'idempotencyKey', '') IS NOT NULL;
