-- ============================================================================
-- V20260519_03: yearly_discount_percent cho plan_pricing.
--
-- WHY tach field rieng cho yearly thay vi bao gop vao discount_percent cu?
--   discount_percent (P1) = PROMO discount, ap dung cho CA monthly va yearly.
--   yearly_discount_percent = "save bao nhieu % khi tra yearly thay vi monthly".
--
--   2 concept khac han nhau:
--     - Promo "Black Friday -30%" → giam ca monthly lan yearly cua nguoi mua trong dot.
--     - Yearly save 16.67% → STRUCTURAL discount (tra 10 thang dung 12).
--
--   Co the cong dong thoi: monthly base = 3M, yearly save = 16.67% → yearly
--   gross = 30M. Apply promo -30% → final yearly = 21M.
--
-- WHY default 16.67?
--   Khop voi BillingPeriod.YEARLY.priceMultiplier hien tai (10.0/12.0 = 0.8333,
--   tuc save 16.67%). Backwards compat: data cu giu nguyen pricing user thay.
-- ============================================================================

IF COL_LENGTH('dbo.plan_pricing', 'yearly_discount_percent') IS NULL
BEGIN
    ALTER TABLE dbo.plan_pricing
        ADD yearly_discount_percent DECIMAL(5,2) NOT NULL
            CONSTRAINT DF_plan_pricing_yearly_discount DEFAULT 16.67;
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'CK_plan_pricing_yearly_discount'
)
BEGIN
    ALTER TABLE dbo.plan_pricing
        ADD CONSTRAINT CK_plan_pricing_yearly_discount
            CHECK (yearly_discount_percent >= 0 AND yearly_discount_percent <= 100);
END
GO
