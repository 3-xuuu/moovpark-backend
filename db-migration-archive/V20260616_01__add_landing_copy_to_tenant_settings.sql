-- ──────────────────────────────────────────────────────────────────────────
-- Landing copy override — cho tenant tự chỉnh sửa text section header/giới thiệu
-- vốn hardcode trong dictionary FE (vd "5 zones. One experience boulevard.").
--
-- WHY 2 cột JSON (khong bang rieng):
--   landing_copy        = Map<dottedKey, sourceText>  (text goc theo sourceLang cua tenant)
--   landing_copy_i18n   = Map<dottedKey, Map<lang, text>>  (cache da dich 6 lang)
--   Dotted key = path duoi dict.standard, vd "flagship.map.heading".
--   Mirror pattern slogan_i18n / layout_config: nho, load cung TenantSetting,
--   khong query doc lap → JSON column tranh JOIN thua + bang phu.
-- NULL = tenant chua override key nao → FE dung default cua dictionary.
-- ──────────────────────────────────────────────────────────────────────────

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS landing_copy TEXT;

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS landing_copy_i18n TEXT;

-- Nới field_name của translation_reviews: landing_copy dùng dotted key dài
-- (vd "flagship.testimonials.headingHighlight" = 38 ký tự) → cột cũ VARCHAR(40)
-- dễ overflow khi thêm key mới. Postgres báo lỗi (không cắt) → 500 lúc lưu.
ALTER TABLE translation_reviews
    ALTER COLUMN field_name TYPE VARCHAR(100);
