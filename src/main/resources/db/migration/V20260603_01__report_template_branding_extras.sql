-- ════════════════════════════════════════════════════════════════════════
-- Mở rộng branding cho report_templates: footer logo + social links.
--
-- WHY: Mẫu term report thật (Kids Moov "RACKET RUN") có:
--   - Logo thương hiệu ở FOOTER (không chỉ header).
--   - Khối social ở footer: website / facebook / instagram.
-- logo_url (header logo) đã có từ V20260602_01 → ở đây chỉ thêm phần còn thiếu.
--
-- PostgreSQL syntax (xem memory project_database_postgres). Cột mới nullable
-- để row template cũ vẫn hợp lệ.
-- ════════════════════════════════════════════════════════════════════════

ALTER TABLE report_templates
    ADD COLUMN IF NOT EXISTS footer_logo_url VARCHAR(500),   -- logo dưới footer (vd: Kids Moov)
    ADD COLUMN IF NOT EXISTS website_url     VARCHAR(255),   -- vd: www.kidsmoov.com
    ADD COLUMN IF NOT EXISTS facebook_url    VARCHAR(255),   -- handle/URL facebook
    ADD COLUMN IF NOT EXISTS instagram_url   VARCHAR(255);   -- handle/URL instagram
