-- Legal pages (privacy / refund / terms) do CHINH tenant soan.
--
-- WHY: truoc migration nay, 3 trang phap ly doc noi dung tu dictionary TINH phia
-- FE (dict.standard.privacy/refund/terms) => MOI tenant cong bo cung mot ban
-- chinh sach, va ban tieng Viet con neu dich danh ten mot trung tam cu the.
-- Voi van ban phap ly do khong phai bat tien noi dung ma la trang cua tenant A
-- dang cong bo cam ket cua tenant B.
--
-- 2 cot, deu nullable, KHONG backfill: NULL = tenant chua soan => FE fallback ve
-- dictionary y het hanh vi hom nay (khong co buoc migration du lieu nao).
--
-- Kieu TEXT + JSON qua @JdbcTypeCode(SqlTypes.JSON) o entity — mirror ĐÚNG
-- content_blocks / nav_config / page_configs da chay that tu cac dot truoc.
--
-- WHY KHONG co cot _draft (khac content_blocks/nav_config/page_configs): man soan
-- legal nam o trang "Noi dung website" (tenant-content), khong phai trang "Giao
-- dien website" (tenant-page) — noi duy nhat co <DraftStatusBar>. Ma publishDraft()
-- xuat ban MOI field draft cung luc, nen neu legal cung di qua draft thi hoac tenant
-- luu xong khong thay gi doi (nut Xuat ban o man khac), hoac bam publish o day se
-- xuat ban luon layout/nav dang sua do ben kia. Legal ghi LIVE ngay qua endpoint
-- rieng, giong moi tab khac trong tenant-content (blog/faq/about/franchise).

ALTER TABLE tenant_settings ADD COLUMN IF NOT EXISTS legal_pages TEXT;
ALTER TABLE tenant_settings ADD COLUMN IF NOT EXISTS legal_pages_i18n TEXT;

COMMENT ON COLUMN tenant_settings.legal_pages IS
    'Map<pageKey, LegalDoc> voi pageKey in (privacy, refund, terms). NULL = dung dictionary mac dinh.';
COMMENT ON COLUMN tenant_settings.legal_pages_i18n IS
    'i18n cache: Map<"<pageKey>.<compositeKey>", Map<lang, text>>. Mirror content_blocks_i18n.';
