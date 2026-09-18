-- Existing reports were already visible to parents, so preserve that behaviour.
-- New reports enter the explicit admin-review queue.
ALTER TABLE reports ADD COLUMN IF NOT EXISTS status VARCHAR(20) NOT NULL DEFAULT 'APPROVED';
ALTER TABLE reports ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP;
ALTER TABLE reports ADD COLUMN IF NOT EXISTS approved_by_user_id INTEGER;

ALTER TABLE reports ALTER COLUMN status SET DEFAULT 'PENDING';

CREATE INDEX IF NOT EXISTS idx_reports_root_status ON reports(root_tenant_id, status);
