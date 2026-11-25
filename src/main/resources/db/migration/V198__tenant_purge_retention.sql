-- TC-M-18 / TC-I-14: hard-purge of an approved tenant deletion request after the retention window.
-- purged_at marks completion (idempotent job); purge_summary keeps per-step counts for the audit trail;
-- purge_error keeps the last failure so the nightly job retries until every step succeeds.
ALTER TABLE tenant_deletion_requests ADD COLUMN IF NOT EXISTS purged_at TIMESTAMP;
ALTER TABLE tenant_deletion_requests ADD COLUMN IF NOT EXISTS purge_summary TEXT;
ALTER TABLE tenant_deletion_requests ADD COLUMN IF NOT EXISTS purge_error TEXT;
CREATE INDEX IF NOT EXISTS idx_tenant_deletion_purge_due
    ON tenant_deletion_requests(resolved_at) WHERE status = 'APPROVED' AND purged_at IS NULL;
