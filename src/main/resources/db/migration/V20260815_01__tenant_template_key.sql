-- ============================================================================
-- V20260815_01: template_key vao tenant_settings — tach "template hien thi"
--   khoi "loai partner" (complex_model chi con y nghia palette mac dinh).
--
-- WHY cot rieng thay vi doi nghia complex_model?
--   complex_model la ENUM Java {STANDARD,FLAGSHIP,RESORT}, khong co gia tri CENTER.
--   Nhet "CENTER" vao do phai doi kieu du lieu + migrate ENUM Postgres (rui ro,
--   dung cho CENTER dang render dua tren partner_type, khong phai cot nay).
--   template_key la VARCHAR tu do, danh cho STRING mo rong duoc ma khong dong DDL.
--
-- WHY nullable, khong DEFAULT?
--   NULL = tenant chua tu chon → BE resolveTemplateModel() fallback logic cu
--   (type=CENTER → "CENTER"; COMPLEX → complex_model). Tenant hien tai KHONG
--   doi hanh vi render cho toi khi ho chu dong chon template khac trong admin.
--
-- WHY khong CHECK constraint whitelist gia tri?
--   Danh sach hop le (STANDARD/FLAGSHIP/RESORT/CENTER) se mo rong khi them
--   template moi — CHECK constraint phai ALTER lai moi lan. Validate whitelist
--   o tang Java (PartnerServiceImpl) du an toan vi day la duy nhat entrypoint ghi.
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS template_key VARCHAR(32) NULL;
