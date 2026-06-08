-- =============================================================================
-- MoovPark — Migration: Add VAT-invoice export fields to invoices
-- Target DB: PostgreSQL
--
-- Khi partner confirm thanh toán đăng ký lớp, phụ huynh/khách hàng có thể yêu cầu
-- XUẤT HÓA ĐƠN VAT (pháp nhân) — mirror đúng pattern InvoiceSubscription đã có cho
-- khách mua gói. MVP: chỉ LƯU yêu cầu + thông tin công ty (chưa có workflow đánh
-- dấu đã xuất HĐĐT — thêm sau nếu cần).
--
--   invoice_requested = false -> khách không yêu cầu xuất HĐ (mặc định).
--   invoice_requested = true  -> kèm company_name / tax_code / address / email.
--
-- WHY tách invoice_email khỏi email phụ huynh: email kế toán nhận HĐ VAT có thể
--   khác email liên hệ. WHY flag riêng thay vì suy ra từ company_name != null:
--   filter "đơn cần xuất HĐ" nhanh + phòng khách nhập rồi bỏ tick.
-- =============================================================================

ALTER TABLE invoices ADD COLUMN IF NOT EXISTS invoice_requested BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS company_name     VARCHAR(255) NULL;
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS tax_code         VARCHAR(20)  NULL;
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS invoice_address  VARCHAR(255) NULL;
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS invoice_email    VARCHAR(100) NULL;

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE invoices DROP COLUMN invoice_email;
-- ALTER TABLE invoices DROP COLUMN invoice_address;
-- ALTER TABLE invoices DROP COLUMN tax_code;
-- ALTER TABLE invoices DROP COLUMN company_name;
-- ALTER TABLE invoices DROP COLUMN invoice_requested;
