-- Legal pages (privacy / refund / terms) do CHINH tenant soan.
--
-- WHY: truoc migration nay, 3 trang phap ly doc noi dung tu dictionary TINH phia
-- FE (dict.standard.privacy/refund/terms) => MOI tenant cong bo cung mot ban
-- chinh sach, va ban tieng Viet con neu dich danh ten mot trung tam cu the.
-- Voi van ban phap ly do khong phai bat tien noi dung ma la trang cua tenant A
-- dang cong bo cam ket cua tenant B.
--
-- 3 cot, deu nullable, KHONG backfill: NULL = tenant chua soan => FE fallback ve
-- dictionary y het hanh vi hom nay (khong co buoc migration du lieu nao).
--
-- Kieu TEXT + JSON qua @JdbcTypeCode(SqlTypes.JSON) o entity — mirror ĐÚNG
-- content_blocks / nav_config / page_configs da chay that tu cac dot truoc.

ALTER TABLE tenant_settings ADD COLUMN IF NOT EXISTS legal_pages TEXT;
ALTER TABLE tenant_settings ADD COLUMN IF NOT EXISTS legal_pages_i18n TEXT;
ALTER TABLE tenant_settings ADD COLUMN IF NOT EXISTS legal_pages_draft TEXT;

COMMENT ON COLUMN tenant_settings.legal_pages IS
    'Map<pageKey, LegalDoc> voi pageKey in (privacy, refund, terms). NULL = dung dictionary mac dinh.';
COMMENT ON COLUMN tenant_settings.legal_pages_i18n IS
    'i18n cache: Map<"<pageKey>.<compositeKey>", Map<lang, text>>. Mirror content_blocks_i18n.';
COMMENT ON COLUMN tenant_settings.legal_pages_draft IS
    'Draft cua legal_pages (raw source lang, chua dich). Dich chi chay luc publishDraft().';
