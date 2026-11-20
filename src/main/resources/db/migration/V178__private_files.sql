-- TC-I-04: assignment/submission attachments are served through an authenticated
-- proxy URL instead of exposing the raw public GCS object URL.
CREATE TABLE IF NOT EXISTS private_files (
    token UUID PRIMARY KEY,
    object_name TEXT NOT NULL,
    root_tenant_id INTEGER NOT NULL,
    file_name TEXT,
    content_type VARCHAR(120),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_private_files_expiry ON private_files(expires_at);
