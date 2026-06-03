-- ════════════════════════════════════════════════════════════════════════
-- Thêm 2 slot ảnh minh hoạ (decoration) cho report template.
--
-- WHY: Mẫu term report thật có mascot (con khỉ/koala) ở góc phải đầu trang.
-- 2 slot độc lập với logo (logo = nhận diện thương hiệu, illustration = trang trí
-- chương trình). Render float-right để chữ intro wrap bên trái.
--
-- PostgreSQL syntax (xem memory project_database_postgres). Nullable.
-- ════════════════════════════════════════════════════════════════════════

ALTER TABLE report_templates
    ADD COLUMN IF NOT EXISTS illustration1_url VARCHAR(500),
    ADD COLUMN IF NOT EXISTS illustration2_url VARCHAR(500);
