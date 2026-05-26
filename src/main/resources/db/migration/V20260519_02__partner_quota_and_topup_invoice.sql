-- ============================================================================
-- V20260519_02: Partner quota enforcement + Top-up invoice tracking.
-- (Converted to PostgreSQL syntax)
-- ============================================================================

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name='partners' AND column_name='partner_quota'
    ) THEN
        ALTER TABLE partners ADD COLUMN partner_quota INT NULL;
    END IF;
END$$;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name='partners' AND column_name='partner_quota'
    ) THEN
        EXECUTE '
            UPDATE partners p
            SET partner_quota = COALESCE(sp.min_partners, 1)
            FROM subscription_plans sp 
            WHERE sp.display_name = p.plan_name
              AND p.partner_type = ''CENTER''
              AND p.partner_quota IS NULL;
        ';
    END IF;
END$$;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name='invoice_subscriptions' AND column_name='purchase_type'
    ) THEN
        ALTER TABLE invoice_subscriptions
            ADD COLUMN purchase_type VARCHAR(20) NOT NULL DEFAULT 'UPGRADE';
    END IF;
END$$;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'ck_invoice_sub_purchase_type'
          AND table_name = 'invoice_subscriptions'
    ) THEN
        ALTER TABLE invoice_subscriptions
            ADD CONSTRAINT ck_invoice_sub_purchase_type
            CHECK (purchase_type IN ('UPGRADE', 'TOP_UP'));
    END IF;
END$$;

CREATE INDEX IF NOT EXISTS IX_invoice_sub_partner_purchase_type
    ON invoice_subscriptions(partner_id, purchase_type, payment_status)
    INCLUDE (created_at, partner_quota, total_amount);
