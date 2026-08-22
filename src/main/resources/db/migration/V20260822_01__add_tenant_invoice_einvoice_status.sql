ALTER TABLE invoices
    ADD COLUMN IF NOT EXISTS einvoice_status VARCHAR(20) NOT NULL DEFAULT 'NONE';

UPDATE invoices
SET einvoice_status = 'PENDING'
WHERE invoice_requested = TRUE
  AND einvoice_status = 'NONE';

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.table_constraints
        WHERE table_name = 'invoices'
          AND constraint_name = 'ck_invoice_einvoice_status'
    ) THEN
        ALTER TABLE invoices
            ADD CONSTRAINT ck_invoice_einvoice_status
            CHECK (einvoice_status IN ('NONE', 'PENDING', 'ISSUED', 'FAILED'));
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_invoices_einvoice_status
    ON invoices(partner_id, einvoice_status, created_at DESC)
    WHERE invoice_requested = TRUE;
