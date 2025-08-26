-- Create idempotency records table
CREATE TABLE IF NOT EXISTS ${schema}.${table} (
    id BIGSERIAL PRIMARY KEY,
    scope VARCHAR(255) NOT NULL,
    key VARCHAR(255) NOT NULL,
    request_hash VARCHAR(64) NULL,
    state VARCHAR(16) NOT NULL,
    status INTEGER NULL,
    headers_json TEXT NULL,
    body BYTEA NULL,
    body_truncated BOOLEAN NOT NULL DEFAULT FALSE,
    content_type VARCHAR(255) NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    version INTEGER NOT NULL DEFAULT 0
);

-- Create unique constraint on scope and key
CREATE UNIQUE INDEX IF NOT EXISTS idx_${table}_scope_key ON ${schema}.${table} (scope, key);

-- Create index on expires_at for cleanup operations
CREATE INDEX IF NOT EXISTS idx_${table}_expires_at ON ${schema}.${table} (expires_at);

-- Create index on state for querying in-progress records
CREATE INDEX IF NOT EXISTS idx_${table}_state ON ${schema}.${table} (state);
