-- ============================================================================
-- V20260519_01: Dynamic pricing schema — subscription_plans + plan_pricing.
--
-- WHY tach 2 bang thay vi gop 1?
--   subscription_plans = CATALOG metadata (code, displayName, minPartners,
--   isPurchasable) — it thay doi. plan_pricing = APPEND-ONLY history — moi
--   lan SYSTEM_ADMIN doi gia/chay promo se INSERT row moi, KHONG UPDATE row cu.
--
-- WHY append-only thay vi UPDATE field price?
--   1. Audit trail bat buoc cho tien: invoice da issue tham chieu
--      pricing snapshot tai luc mua, sau nay khieu nai/refund khong bi lech.
--   2. Schedule promo truoc: SET valid_from='2026-11-25 00:00' cho Black
--      Friday -> tu dong kich hoat dung gio, khong can bam nut.
--   3. Rollback nhanh: set valid_to cho row moi -> tu dong fallback gia cu.
--
-- WHY dual currency (VND + SGD cents) lam 2 columns?
--   Country code Center quyet dinh gateway: VN -> VNPay (VND), khac -> Stripe
--   (SGD). Luu ca 2 trong cung 1 pricing row de tranh JOIN 2 lan. SGD luu
--   bang cents (long) thay vi decimal de tranh floating-point error khi tinh
--   total (Stripe API yeu cau cents long).
-- ============================================================================

-- ────────────────────────────────────────────────────────────────────────────
-- Table 1: subscription_plans (catalog)
-- ────────────────────────────────────────────────────────────────────────────
IF OBJECT_ID(N'dbo.subscription_plans', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.subscription_plans (
        id              INT IDENTITY(1,1) PRIMARY KEY,
        code            VARCHAR(50)   NOT NULL,
        display_name    NVARCHAR(100) NOT NULL,
        -- WHY min_partners thay vi minCenters? Doi tu vung sai cua enum cu —
        -- thuc te dem so PARTNER con cua CENTER (xem [[project-partner-hierarchy]]).
        min_partners    INT           NOT NULL CONSTRAINT DF_subscription_plans_min_partners DEFAULT 1,
        -- WHY is_purchasable bit? ENTERPRISE khong ban qua subscription page,
        -- chi MoovPark cap manual cho COMPLEX. Service layer filter ra khoi list.
        is_purchasable  BIT           NOT NULL CONSTRAINT DF_subscription_plans_is_purchasable DEFAULT 1,
        is_active       BIT           NOT NULL CONSTRAINT DF_subscription_plans_is_active DEFAULT 1,
        sort_order      INT           NOT NULL CONSTRAINT DF_subscription_plans_sort_order DEFAULT 0,
        created_at      DATETIME2     NOT NULL CONSTRAINT DF_subscription_plans_created_at DEFAULT SYSUTCDATETIME(),
        updated_at      DATETIME2     NULL,

        CONSTRAINT UC_subscription_plans_code UNIQUE (code)
    );
END
GO

-- ────────────────────────────────────────────────────────────────────────────
-- Table 2: plan_pricing (append-only versioning)
-- ────────────────────────────────────────────────────────────────────────────
IF OBJECT_ID(N'dbo.plan_pricing', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.plan_pricing (
        id                         INT IDENTITY(1,1) PRIMARY KEY,
        plan_id                    INT           NOT NULL,
        -- Monthly base prices (truoc khi ap discount/yearly multiplier)
        base_price_vnd             BIGINT        NOT NULL CONSTRAINT DF_plan_pricing_base_vnd DEFAULT 0,
        base_price_sgd_cents       BIGINT        NOT NULL CONSTRAINT DF_plan_pricing_base_sgd DEFAULT 0,
        -- Phi cong them moi Partner vuot min_partners (chi Plus = 1.25M VND / 5000 cents)
        extra_partner_price_vnd    BIGINT        NOT NULL CONSTRAINT DF_plan_pricing_extra_vnd DEFAULT 0,
        extra_partner_price_sgd_cents BIGINT     NOT NULL CONSTRAINT DF_plan_pricing_extra_sgd DEFAULT 0,
        -- Promo discount % (0-100). 0 = gia goc.
        -- WHY khong tach bang "promotions" rieng?
        --   Promo = 1 pricing row co discount > 0. Don gian, ko phai JOIN. Khi
        --   het promo: INSERT row moi voi discount=0. Audit trail giu nguyen.
        discount_percent           DECIMAL(5,2)  NOT NULL CONSTRAINT DF_plan_pricing_discount DEFAULT 0,
        -- Hieu luc: row active khi valid_from <= now < valid_to (NULL = vinh vien).
        valid_from                 DATETIME2     NOT NULL,
        valid_to                   DATETIME2     NULL,
        -- Ghi chu nguoi tao: "Black Friday 2026", "Tang gia Q3", "Restore base price"
        note                       NVARCHAR(255) NULL,
        created_by_user_id         INT           NULL,
        created_at                 DATETIME2     NOT NULL CONSTRAINT DF_plan_pricing_created_at DEFAULT SYSUTCDATETIME(),

        CONSTRAINT FK_plan_pricing_plan FOREIGN KEY (plan_id)
            REFERENCES dbo.subscription_plans(id),
        CONSTRAINT CK_plan_pricing_discount CHECK (discount_percent >= 0 AND discount_percent <= 100),
        CONSTRAINT CK_plan_pricing_valid_range CHECK (valid_to IS NULL OR valid_to > valid_from)
    );
END
GO

-- Index chinh: lookup pricing active cho 1 plan tai 1 thoi diem.
-- WHERE valid_to IS NULL OR valid_to > now -> ho tro index seek (plan_id, valid_from DESC).
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_plan_pricing_plan_active'
      AND object_id = OBJECT_ID(N'dbo.plan_pricing')
)
BEGIN
    EXEC sp_executesql N'
        CREATE NONCLUSTERED INDEX IX_plan_pricing_plan_active
            ON dbo.plan_pricing(plan_id, valid_from DESC)
            INCLUDE (valid_to, base_price_vnd, base_price_sgd_cents,
                     extra_partner_price_vnd, extra_partner_price_sgd_cents,
                     discount_percent);
    ';
END
GO

-- ────────────────────────────────────────────────────────────────────────────
-- Seed initial data — khop voi PlanType enum truoc khi refactor
-- ────────────────────────────────────────────────────────────────────────────
-- WHY seed o migration?
--   App khoi dong lan dau can co data san — neu admin chua tao, /api/subscription/plans
--   tra empty list -> user khong upgrade duoc. Seed bao dam continuity tu phien ban
--   hardcode -> phien ban DB-driven khong gay regression.
IF NOT EXISTS (SELECT 1 FROM dbo.subscription_plans)
BEGIN
    INSERT INTO dbo.subscription_plans (code, display_name, min_partners, is_purchasable, is_active, sort_order)
    VALUES
        ('TRIAL',              N'Trial',              1, 0, 1, 0),   -- WHY is_purchasable=0? Trial chi cap khi tao account, khong ban.
        ('PROFESSIONAL',       N'Professional',       1, 1, 1, 1),
        ('PROFESSIONAL_PLUS',  N'Professional Plus',  2, 1, 1, 2),
        ('ENTERPRISE',         N'Enterprise',         1, 0, 1, 99); -- WHY sort_order=99? Don gian dat cuoi neu lo show.

    -- Seed pricing — khop hardcode cu trong PlanType enum.
    -- valid_from = 2020-01-01: backdate de moi invoice tu xua den nay deu match.
    INSERT INTO dbo.plan_pricing
        (plan_id, base_price_vnd, base_price_sgd_cents,
         extra_partner_price_vnd, extra_partner_price_sgd_cents,
         discount_percent, valid_from, valid_to, note)
    SELECT id, 0,         0,      0,         0,     0, '2020-01-01', NULL, N'Initial seed' FROM dbo.subscription_plans WHERE code = 'TRIAL'
    UNION ALL
    SELECT id, 3000000,   11900,  0,         0,     0, '2020-01-01', NULL, N'Initial seed' FROM dbo.subscription_plans WHERE code = 'PROFESSIONAL'
    UNION ALL
    SELECT id, 4250000,   16900,  1250000,   5000,  0, '2020-01-01', NULL, N'Initial seed' FROM dbo.subscription_plans WHERE code = 'PROFESSIONAL_PLUS'
    UNION ALL
    SELECT id, 0,         0,      0,         0,     0, '2020-01-01', NULL, N'Initial seed' FROM dbo.subscription_plans WHERE code = 'ENTERPRISE';
END
GO

-- ────────────────────────────────────────────────────────────────────────────
-- Snapshot fields tren invoice_subscriptions — audit price tai luc mua.
--
-- WHY luu snapshot thay vi JOIN plan_pricing theo created_at sau?
--   1. Race condition: neu pricing thay doi giua luc create checkout va luc
--      callback, JOIN se ra gia moi -> sai invoice. Snapshot lock gia tai
--      thoi diem create.
--   2. Performance: report doanh thu khong phai JOIN history table.
--   3. Legal: hoa don phai immutable — snapshot la copy doc lap khoi catalog.
-- ────────────────────────────────────────────────────────────────────────────
IF COL_LENGTH('dbo.invoice_subscriptions', 'pricing_id') IS NULL
BEGIN
    ALTER TABLE dbo.invoice_subscriptions
        ADD pricing_id              INT           NULL,
            unit_price_vnd          BIGINT        NULL,
            unit_price_sgd_cents    BIGINT        NULL,
            extra_partner_price_vnd BIGINT        NULL,
            extra_partner_price_sgd_cents BIGINT  NULL,
            partner_quota           INT           NULL,
            discount_percent        DECIMAL(5,2)  NULL;
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_invoice_subscriptions_pricing'
)
BEGIN
    ALTER TABLE dbo.invoice_subscriptions
        ADD CONSTRAINT FK_invoice_subscriptions_pricing
            FOREIGN KEY (pricing_id) REFERENCES dbo.plan_pricing(id);
END
GO

-- ────────────────────────────────────────────────────────────────────────────
-- Fix data cu: COMPLEX dang bi gan plan_name="Plus" -> chuyen sang "Enterprise"
-- (khop voi P0 fix o PartnerServiceImpl.register).
-- ────────────────────────────────────────────────────────────────────────────
-- WHY column la `partner_type` chu khong phai `type`?
--   Partner entity dung @Column(name = "partner_type") — Java field ten `type`
--   nhung DB column la `partner_type`. Migration phai dung DB name.
UPDATE dbo.partners
SET plan_name         = N'Enterprise',
    is_trial          = 0,
    trial_start_date  = NULL,
    trial_end_date    = NULL,
    subscription_expiry = NULL
WHERE partner_type = 'COMPLEX'
  AND (plan_name IS NULL OR plan_name <> N'Enterprise');
GO
