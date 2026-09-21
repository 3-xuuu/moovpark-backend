-- Durable migration-worker heartbeat and database-level single-run protection.
ALTER TABLE migration_jobs
    ADD COLUMN IF NOT EXISTS heartbeat_at TIMESTAMP NULL;

-- A worker is process-local, so no RUNNING job can survive an application
-- restart/deployment. Close those jobs before enforcing the unique invariant.
UPDATE migration_jobs
SET status = 'FAILED',
    finished_at = COALESCE(finished_at, CURRENT_TIMESTAMP),
    error_message = COALESCE(error_message,
        'Migration interrupted by application restart. Review committed rows and roll back or retry.')
WHERE status = 'RUNNING';

-- Application checks provide a friendly message; this index closes the race
-- when two run requests reach different instances at the same time.
CREATE UNIQUE INDEX IF NOT EXISTS uq_migration_jobs_one_running_per_root
    ON migration_jobs(root_partner_id)
    WHERE status = 'RUNNING';
