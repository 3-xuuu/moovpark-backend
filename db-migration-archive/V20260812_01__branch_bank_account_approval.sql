ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS pending_bank_accounts TEXT,
    ADD COLUMN IF NOT EXISTS pending_bank_accounts_submitted_at TIMESTAMP;
