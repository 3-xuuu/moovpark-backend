-- ============================================================================
-- V20260525_03: Cho phep user request "xuat hoa don cong ty" khi upgrade plan.
--
-- WHY khong tan dung column billing_address/full_name co san?
--   * fullName  = ten NGUOI mua (buyer name, hien tai dang luu partner.name).
--   * companyName = ten PHAP NHAN (legal entity) — khac ban chat phap ly.
--   * taxCode (MST) can validate rieng (10 hoac 13 ky tu VN) → cot rieng de
--     ap CHECK constraint, va de query "lay moi hoa don co MST X" cho audit thue.
--   * Tach invoice_email vs email (cot cu): email = buyer login email, gateway
--     gui receipt vao day; invoice_email = email ke toan nhan hoa don VAT —
--     thuong KHAC nhau o khach doanh nghiep (admin@cty vs ketoan@cty).
--
-- WHY them einvoice_status?
--   MVP lam THU CONG (admin xuat hoa don tren portal MISA/VNPT moi sang).
--   Can field nay de:
--     1. Filtered index → query "moi invoice can xuat thu cong" sieu nhanh
--     2. Audit ai da xuat, ai chua → khong sot
--     3. Sau nay tich hop API HDDT → chi cap nhat field nay, khong doi schema
--
-- WHY khong gop einvoice_no/url/file_path vao migration nay?
--   MVP thu cong KHONG can — admin xuat tren portal nha cung cap, link hoa don
--   o ngoai he thong. Khi nao tich hop API → them migration moi gan cac cot do.
--   Don gian hoa migration nay theo tinh than KISS.
-- ============================================================================

IF COL_LENGTH('dbo.invoice_subscriptions', 'company_name') IS NULL
BEGIN
    ALTER TABLE dbo.invoice_subscriptions
        ADD company_name NVARCHAR(255) NULL,
            tax_code     VARCHAR(20)   NULL,
            invoice_email VARCHAR(100) NULL,
            invoice_requested BIT NOT NULL CONSTRAINT DF_invoice_sub_invoice_requested DEFAULT 0,
            einvoice_status VARCHAR(20) NOT NULL CONSTRAINT DF_invoice_sub_einvoice_status DEFAULT 'NONE';
END
GO

-- WHY CHECK constraint cho einvoice_status?
--   Defense in depth: state machine cua workflow xuat HDDT. Code-level dung
--   string constant; DB chan invalid value de tranh data corruption (vd typo
--   "ISSUE" thay vi "ISSUED").
--     NONE     = khong yeu cau xuat hoa don
--     PENDING  = user yeu cau, cho admin xuat thu cong
--     ISSUED   = da xuat (admin cap nhat thu cong sau khi xuat tren portal)
--     FAILED   = admin thu xuat nhung loi (vd MST sai)
IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'CK_invoice_sub_einvoice_status'
)
BEGIN
    ALTER TABLE dbo.invoice_subscriptions
        ADD CONSTRAINT CK_invoice_sub_einvoice_status
            CHECK (einvoice_status IN ('NONE', 'PENDING', 'ISSUED', 'FAILED'));
END
GO

-- WHY validate MST VN format?
--   MST VN: 10 ky tu (DN chinh) hoac 13 ky tu (chi nhanh). Tat ca la chu so.
--   Cho NULL (user khong yeu cau hoa don) hoac match pattern. Chan typo som
--   thay vi de admin phai sua tay luc xuat.
IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'CK_invoice_sub_tax_code_format'
)
BEGIN
    ALTER TABLE dbo.invoice_subscriptions
        ADD CONSTRAINT CK_invoice_sub_tax_code_format
            CHECK (tax_code IS NULL
                OR tax_code LIKE '[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]'
                OR tax_code LIKE '[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]-[0-9][0-9][0-9]'
                OR tax_code LIKE '[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]');
END
GO

-- Filtered index — admin dashboard "Cac hoa don can xuat thu cong" query truc tiep.
-- WHY filtered (WHERE)?
--   99% invoice se co invoice_requested=0 (user khong yeu cau). Filtered index
--   chi luu cac row can attention → nho hon, scan nhanh hon full index.
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_invoice_sub_einvoice_pending'
      AND object_id = OBJECT_ID(N'dbo.invoice_subscriptions')
)
BEGIN
    EXEC sp_executesql N'
        CREATE NONCLUSTERED INDEX IX_invoice_sub_einvoice_pending
            ON dbo.invoice_subscriptions(einvoice_status, created_at DESC)
            INCLUDE (order_id, company_name, tax_code, invoice_email, total_amount, currency, plan_name)
            WHERE invoice_requested = 1 AND einvoice_status IN (''PENDING'', ''FAILED'');
    ';
END
GO
