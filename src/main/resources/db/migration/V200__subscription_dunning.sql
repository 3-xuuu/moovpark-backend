-- TC-F-04: minimal dunning for overdue subscription (plan renewal) invoices.
-- due_date: when the renewal became payable (the paid period's end); NULL = never dunned (abandoned upgrade, trial, top-up...).
-- dunning_stage: highest reminder (days overdue: 1/3/7) already mailed - monotone, so a re-run never re-sends.
-- dunning_demoted_at: set once the tenant was downgraded after the grace window; dunning_closed_at: paid / superseded.
ALTER TABLE invoice_subscriptions ADD COLUMN IF NOT EXISTS due_date TIMESTAMP;
ALTER TABLE invoice_subscriptions ADD COLUMN IF NOT EXISTS dunning_stage INTEGER NOT NULL DEFAULT 0;
ALTER TABLE invoice_subscriptions ADD COLUMN IF NOT EXISTS dunning_last_sent_at TIMESTAMP;
ALTER TABLE invoice_subscriptions ADD COLUMN IF NOT EXISTS dunning_demoted_at TIMESTAMP;
ALTER TABLE invoice_subscriptions ADD COLUMN IF NOT EXISTS dunning_closed_at TIMESTAMP;
CREATE INDEX IF NOT EXISTS idx_invoice_sub_dunning_open
    ON invoice_subscriptions(due_date)
    WHERE due_date IS NOT NULL AND dunning_closed_at IS NULL AND payment_status IN ('PENDING', 'FAILED');
