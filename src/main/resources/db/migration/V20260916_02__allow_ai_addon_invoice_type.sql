-- Add Moov AI checkout to the existing idempotent subscription invoice pipeline.
ALTER TABLE invoice_subscriptions
    DROP CONSTRAINT IF EXISTS ck_invoice_sub_purchase_type;

ALTER TABLE invoice_subscriptions
    ADD CONSTRAINT ck_invoice_sub_purchase_type
    CHECK (purchase_type IN ('UPGRADE', 'TOP_UP', 'TOP_UP_STUDENT', 'AI_ADDON'));
