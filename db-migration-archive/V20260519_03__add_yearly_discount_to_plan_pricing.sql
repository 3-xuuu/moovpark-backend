-- ============================================================================
-- V20260519_03: yearly_discount_percent cho plan_pricing.
-- (Converted to PostgreSQL syntax)
-- ============================================================================

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name='plan_pricing' AND column_name='yearly_discount_percent'
    ) THEN
        ALTER TABLE plan_pricing
            ADD COLUMN yearly_discount_percent DECIMAL(5,2) NOT NULL DEFAULT 16.67;
    END IF;
END$$;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'ck_plan_pricing_yearly_discount'
          AND table_name = 'plan_pricing'
    ) THEN
        ALTER TABLE plan_pricing
            ADD CONSTRAINT ck_plan_pricing_yearly_discount
            CHECK (yearly_discount_percent >= 0 AND yearly_discount_percent <= 100);
    END IF;
END$$;
