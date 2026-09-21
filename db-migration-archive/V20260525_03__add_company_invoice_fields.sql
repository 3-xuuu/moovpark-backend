-- ============================================================================
-- V20260525_03: Cho phep user request "xuat hoa don cong ty" khi upgrade plan.
-- Target DB: PostgreSQL
--
-- WHY khong tan dung column billing_address/full_name co san?
--   * full_name  = ten NGUOI mua (buyer name, hien tai dang luu partner.name).
--   * company_name = ten PHAP NHAN (legal entity) — khac ban chat phap ly.
--   * tax_code (MST) can validate rieng (10 hoac 13 ky tu VN) → cot rieng de
--     ap CHECK constraint, va de query "lay moi hoa don co MST X" cho audit thue.
--   * invoice_email vs email (cot cu): email = buyer login email; invoice_email
--     = email ke toan nhan hoa don VAT — thuong KHAC nhau o khach doanh nghiep
--     (admin@cty vs ketoan@cty).
--
-- WHY them einvoice_status?
--   MVP lam THU CONG (admin xuat hoa don tren portal MISA/VNPT moi sang).
--   Can field nay de:
--     1. Filtered index → query "moi invoice can xuat thu cong" sieu nhanh
--     2. Audit ai da xuat, ai chua → khong sot
--     3. Sau nay tich hop API HDDT → chi cap nhat field nay, khong doi schema
-- ============================================================================

-- ────────────────────────────────────────────────────────────────────────────
-- 1. Cot moi — idempotent qua ADD COLUMN IF NOT EXISTS (Postgres 9.6+)
-- ────────────────────────────────────────────────────────────────────────────
ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS company_name      VARCHAR(255),
    ADD COLUMN IF NOT EXISTS tax_code          VARCHAR(20),
    ADD COLUMN IF NOT EXISTS invoice_email     VARCHAR(100),
    ADD COLUMN IF NOT EXISTS invoice_requested BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS einvoice_status   VARCHAR(20) NOT NULL DEFAULT 'NONE';

-- ────────────────────────────────────────────────────────────────────────────
-- 2. CHECK constraint cho einvoice_status (state machine)
--
-- WHY DO block: Postgres khong ho tro IF NOT EXISTS cho ADD CONSTRAINT.
--   Tra information_schema de check truoc khi ADD -> idempotent.
--
-- State machine:
--   NONE     = khong yeu cau xuat hoa don
--   PENDING  = user yeu cau, cho admin xuat thu cong
--   ISSUED   = da xuat (admin cap nhat thu cong sau khi xuat tren portal)
--   FAILED   = admin thu xuat nhung loi (vd MST sai)
-- ────────────────────────────────────────────────────────────────────────────
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE table_name = 'invoice_subscriptions'
          AND constraint_name = 'ck_invoice_sub_einvoice_status'
    ) THEN
        ALTER TABLE invoice_subscriptions
            ADD CONSTRAINT ck_invoice_sub_einvoice_status
            CHECK (einvoice_status IN ('NONE', 'PENDING', 'ISSUED', 'FAILED'));
    END IF;
END$$;

-- ────────────────────────────────────────────────────────────────────────────
-- 3. CHECK constraint cho tax_code — MST VN format
--
-- WHY regex POSIX (~) thay vi LIKE?
--   Postgres LIKE khong support character class [0-9]. Phai dung regex.
--   Pattern:
--     ^\d{10}$       — MST chinh 10 chu so (DN)
--     ^\d{10}-\d{3}$ — MST chi nhanh 10-3 (vd 0123456789-001)
--     ^\d{13}$       — MST 13 lien (mot so he thong cu)
--   NULL pass — user khong yeu cau xuat hoa don thi tax_code = NULL.
-- ────────────────────────────────────────────────────────────────────────────
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE table_name = 'invoice_subscriptions'
          AND constraint_name = 'ck_invoice_sub_tax_code_format'
    ) THEN
        ALTER TABLE invoice_subscriptions
            ADD CONSTRAINT ck_invoice_sub_tax_code_format
            CHECK (
                tax_code IS NULL
                OR tax_code ~ '^\d{10}$'
                OR tax_code ~ '^\d{10}-\d{3}$'
                OR tax_code ~ '^\d{13}$'
            );
    END IF;
END$$;

-- ────────────────────────────────────────────────────────────────────────────
-- 4. Filtered (partial) index — admin dashboard "invoice can xuat thu cong"
--
-- WHY partial WHERE?
--   99% invoice se co invoice_requested=FALSE (user khong yeu cau). Partial
--   index chi luu cac row can attention → nho hon, scan nhanh hon full index.
-- ────────────────────────────────────────────────────────────────────────────
CREATE INDEX IF NOT EXISTS ix_invoice_sub_einvoice_pending
    ON invoice_subscriptions(einvoice_status, created_at DESC)
    WHERE invoice_requested = TRUE
      AND einvoice_status IN ('PENDING', 'FAILED');

-- ROLLBACK
-- DROP INDEX IF EXISTS ix_invoice_sub_einvoice_pending;
-- ALTER TABLE invoice_subscriptions DROP CONSTRAINT IF EXISTS ck_invoice_sub_tax_code_format;
-- ALTER TABLE invoice_subscriptions DROP CONSTRAINT IF EXISTS ck_invoice_sub_einvoice_status;
-- ALTER TABLE invoice_subscriptions
--     DROP COLUMN IF EXISTS einvoice_status,
--     DROP COLUMN IF EXISTS invoice_requested,
--     DROP COLUMN IF EXISTS invoice_email,
--     DROP COLUMN IF EXISTS tax_code,
--     DROP COLUMN IF EXISTS company_name;
