-- TC-E-14: trail of the last reopen of a CLOSED royalty period. Nullable: most periods are never reopened.
ALTER TABLE royalty_periods
    ADD COLUMN IF NOT EXISTS reopened_at TIMESTAMP NULL,
    ADD COLUMN IF NOT EXISTS reopen_reason VARCHAR(500) NULL,
    ADD COLUMN IF NOT EXISTS reopened_by_user_id INT NULL;
