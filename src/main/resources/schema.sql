undefined
CREATE TABLE IF NOT EXISTS alert_push_outbox (
    event_id VARCHAR(80) PRIMARY KEY,
    alert_id VARCHAR(80) NOT NULL REFERENCES sentinel_alerts(alert_id),
    revision INTEGER NOT NULL,
    kind VARCHAR(16) NOT NULL,
    expires_at BIGINT NOT NULL,
    state VARCHAR(16) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt BIGINT NOT NULL DEFAULT 0,
    lease_until BIGINT NOT NULL DEFAULT 0,
    lease_owner VARCHAR(80),
    UNIQUE (alert_id, revision)
);
CREATE INDEX IF NOT EXISTS idx_push_due ON alert_push_outbox(state, next_attempt);
