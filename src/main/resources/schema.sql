CREATE TABLE IF NOT EXISTS field_reports (
    report_id VARCHAR(80) PRIMARY KEY,
    client_report_id VARCHAR(80) NOT NULL UNIQUE,
    device_id VARCHAR(160) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    report_type VARCHAR(80) NOT NULL,
    captured_at BIGINT NOT NULL,
    offline_synced BOOLEAN NOT NULL,
    zone_id VARCHAR(80),
    image_key VARCHAR(160),
    received_at BIGINT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_field_reports_zone ON field_reports(zone_id);

CREATE TABLE IF NOT EXISTS report_reviews (
    report_id VARCHAR(80) NOT NULL REFERENCES field_reports(report_id),
    revision INTEGER NOT NULL CHECK (revision > 0),
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'VERIFIED', 'REJECTED')),
    reason VARCHAR(500) NOT NULL,
    reviewer VARCHAR(255) NOT NULL,
    reviewed_at BIGINT NOT NULL,
    PRIMARY KEY (report_id, revision)
);

CREATE TABLE IF NOT EXISTS road_clearances (
    report_id VARCHAR(80) NOT NULL,
    revision INTEGER NOT NULL,
    reviewer VARCHAR(255) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    cleared_at BIGINT NOT NULL,
    PRIMARY KEY (report_id, revision),
    FOREIGN KEY (report_id, revision) REFERENCES report_reviews(report_id, revision)
);

CREATE TABLE IF NOT EXISTS sentinel_alerts (
    alert_id VARCHAR(80) PRIMARY KEY,
    report_id VARCHAR(80) NOT NULL REFERENCES field_reports(report_id),
    revision INTEGER NOT NULL,
    zone_id VARCHAR(80) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at BIGINT NOT NULL,
    expires_at BIGINT NOT NULL,
    UNIQUE (report_id, revision)
);
CREATE TABLE IF NOT EXISTS alert_events (
    alert_id VARCHAR(80) NOT NULL REFERENCES sentinel_alerts(alert_id),
    revision INTEGER NOT NULL,
    status VARCHAR(16) NOT NULL,
    actor VARCHAR(255) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    event_at BIGINT NOT NULL,
    PRIMARY KEY (alert_id, revision)
);
CREATE TABLE IF NOT EXISTS alert_acknowledgements (
    alert_id VARCHAR(80) NOT NULL REFERENCES sentinel_alerts(alert_id),
    actor VARCHAR(255) NOT NULL,
    acknowledged_at BIGINT NOT NULL,
    PRIMARY KEY (alert_id, actor)
);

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

-- Optional durable evidence storage for PostgreSQL and H2.
CREATE TABLE IF NOT EXISTS evidence_images (
    image_key VARCHAR(160) PRIMARY KEY,
    image_bytes BYTEA NOT NULL,
    created_at BIGINT NOT NULL
);
