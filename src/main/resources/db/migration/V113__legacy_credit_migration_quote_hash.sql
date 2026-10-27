-- Preserve the accepted quote for exact replay of a full legacy credit migration.
-- Historical receipts stay NULL because their original quote cannot be reconstructed safely.
ALTER TABLE legacy_tuition_credit_migrations
    ADD COLUMN quote_hash varchar(64);

ALTER TABLE legacy_tuition_credit_migrations
    ADD CONSTRAINT ck_legacy_credit_migration_quote_hash
    CHECK (quote_hash IS NULL OR quote_hash ~ '^[0-9a-f]{64}$');
