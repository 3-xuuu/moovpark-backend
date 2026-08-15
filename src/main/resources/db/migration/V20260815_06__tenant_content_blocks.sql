-- ============================================================================
-- V20260815_06: content_blocks — khối tự do (richtext/image/spacer) chen giua
-- cac section gan du lieu (Pha C1). Vi tri quyet dinh boi key "block:<id>" chen
-- vao chinh layout_config (khong phai thu tu trong map nay).
--
-- Scope hep hon plan goc: chi 3 type (richtext/image/spacer), CHUA co embed/
-- video/columns/gallery/logos/cta — xem comment ContentBlock.java. Di qua CUNG
-- draft/publish/preview (B1) nhu layout_config/nav_config, khong live-ngay.
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS content_blocks        TEXT,
    ADD COLUMN IF NOT EXISTS content_blocks_i18n   TEXT,
    ADD COLUMN IF NOT EXISTS content_blocks_draft  TEXT;
