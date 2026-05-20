-- ============================================================================
-- V20260519_02: Partner quota enforcement + Top-up invoice tracking.
--
-- WHY 2 thay doi cung migration?
--   1. partners.partner_quota: persist so PARTNER con duoc phep tao (P2 fix
--      lo hong "tao Partner vo han du chi mua minPartners").
--   2. invoice_subscriptions.purchase_type: phan biet UPGRADE (doi plan +
--      extend expiry) voi TOP_UP (chi tang quota, giu expiry).
--
--   2 thay doi cung load-bearing cho top-up flow → ghep 1 file de rollback
--   consistent.
-- ============================================================================

-- ────────────────────────────────────────────────────────────────────────────
-- 1. partners.partner_quota
-- ────────────────────────────────────────────────────────────────────────────
IF COL_LENGTH('dbo.partners', 'partner_quota') IS NULL
BEGIN
    -- NULL cho non-CENTER (Complex/Partner/Zone khong co khai niem quota).
    -- CENTER cu (truoc P2): backfill = minPartners cua plan hien tai.
    ALTER TABLE dbo.partners ADD partner_quota INT NULL;
END
GO

-- Backfill quota cho CENTER hien co.
-- WHY dung subquery min_partners cua plan tuong ung?
--   Truoc P2, code khong luu quota — quota = minPartners mac dinh. Sau P2,
--   field nay duoc persist. Backfill = giu nguyen behavior khong gay regression.
-- WHY column la `partner_type` chu khong phai `type`?
--   Partner entity dung @Column(name = "partner_type"). Migration phai dung
--   ten DB column, khong phai Java field name.
UPDATE p
SET p.partner_quota = COALESCE(sp.min_partners, 1)
FROM dbo.partners p
LEFT JOIN dbo.subscription_plans sp ON sp.display_name = p.plan_name
WHERE p.partner_type = 'CENTER'
  AND p.partner_quota IS NULL;
GO

-- ────────────────────────────────────────────────────────────────────────────
-- 2. invoice_subscriptions.purchase_type
-- ────────────────────────────────────────────────────────────────────────────
IF COL_LENGTH('dbo.invoice_subscriptions', 'purchase_type') IS NULL
BEGIN
    ALTER TABLE dbo.invoice_subscriptions
        ADD purchase_type NVARCHAR(20) NOT NULL
            CONSTRAINT DF_invoice_sub_purchase_type DEFAULT 'UPGRADE';
END
GO

-- WHY CHECK constraint thay vi enum JPA-only?
--   Defense in depth: neu code bug INSERT raw value khac, DB chan ngay.
--   2 case cu the duoc support: UPGRADE (doi plan) + TOP_UP (tang quota).
IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'CK_invoice_sub_purchase_type'
)
BEGIN
    ALTER TABLE dbo.invoice_subscriptions
        ADD CONSTRAINT CK_invoice_sub_purchase_type
            CHECK (purchase_type IN ('UPGRADE', 'TOP_UP'));
END
GO

-- Index ho tro report "cac top-up cua 1 partner" (vd: lich su mua slot).
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_invoice_sub_partner_purchase_type'
      AND object_id = OBJECT_ID(N'dbo.invoice_subscriptions')
)
BEGIN
    EXEC sp_executesql N'
        CREATE NONCLUSTERED INDEX IX_invoice_sub_partner_purchase_type
            ON dbo.invoice_subscriptions(partner_id, purchase_type, payment_status)
            INCLUDE (created_at, partner_quota, total_amount);
    ';
END
GO
