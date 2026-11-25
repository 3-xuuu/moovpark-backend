-- TC-F-02: upgrade credit (negative line, smallest currency unit) and scheduled downgrade.
ALTER TABLE invoice_subscriptions ADD COLUMN IF NOT EXISTS proration_credit BIGINT;
ALTER TABLE partners ADD COLUMN IF NOT EXISTS scheduled_plan_name VARCHAR(100);
