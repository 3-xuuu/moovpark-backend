ALTER TABLE investments
    ADD COLUMN IF NOT EXISTS docusign_investor_signed_at TIMESTAMP;
