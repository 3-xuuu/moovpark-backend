-- TC-F-13: tenant owners can request deletion of the whole tenant. Execution is a
-- platform-ops action; the request itself carries the SLA and audit trail.
CREATE TABLE IF NOT EXISTS tenant_deletion_requests (
    id BIGSERIAL PRIMARY KEY,
    root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
    requested_by_user_id INTEGER NOT NULL REFERENCES users(id),
    reason TEXT,
    status VARCHAR(12) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    requested_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    due_at TIMESTAMP NOT NULL,
    resolved_at TIMESTAMP,
    resolved_by_user_id INTEGER REFERENCES users(id),
    resolution_note TEXT
);
CREATE INDEX IF NOT EXISTS idx_tenant_deletion_status ON tenant_deletion_requests(status, requested_at);
