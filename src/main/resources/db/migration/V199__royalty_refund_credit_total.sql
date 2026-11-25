-- TC-M-24: royalty counts refund/credit (negative ledger lines) in the month they happen; keep the amount per period for reconciliation.
ALTER TABLE royalty_periods ADD COLUMN IF NOT EXISTS refund_credit_total BIGINT NOT NULL DEFAULT 0;
