-- ════════════════════════════════════════════════════════════════════════
-- Certificate builder (GENERATED) — chứng chỉ tạo theo MẪU thay vì upload ảnh.
--
-- WHY: certificate_students cũ chỉ lưu 1 ảnh scan thủ công (manual upload).
-- SaaS cần cho mỗi trung tâm TỰ THIẾT KẾ chứng chỉ (white-label: màu, logo,
-- chữ ký, con dấu, văn bản) rồi CẤP cho học sinh — hệ thống tự render PDF với
-- tên HS / lớp / khoá / ngày. Mô hình giống report_templates (xem memory
-- project_report_template_builder): template branding + render OpenHTMLtoPDF.
--
-- PostgreSQL syntax (memory project_database_postgres). Cột mới nullable / có
-- default để row certificate_students cũ (upload tay) vẫn hợp lệ.
-- ════════════════════════════════════════════════════════════════════════

-- 1. Mẫu chứng chỉ — branding tuỳ biến theo trung tâm (root tenant scope).
CREATE TABLE IF NOT EXISTS certificate_templates (
    id                    SERIAL PRIMARY KEY,
    root_tenant_id        INTEGER      NOT NULL,                         -- Complex/Center sở hữu mẫu
    name                  VARCHAR(255) NOT NULL,                         -- tên mẫu (nội bộ, để admin chọn)
    status                VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',         -- DRAFT | PUBLISHED

    -- Layout
    orientation           VARCHAR(20)  NOT NULL DEFAULT 'LANDSCAPE',     -- LANDSCAPE | PORTRAIT
    page_size             VARCHAR(20)  NOT NULL DEFAULT 'A4',            -- A4 | LETTER

    -- Theme (white-label)
    primary_color         VARCHAR(20)  DEFAULT '#1d3a8a',               -- màu khung/tiêu đề
    accent_color          VARCHAR(20)  DEFAULT '#c9a227',               -- màu nhấn (vàng gold)
    border_style          VARCHAR(20)  NOT NULL DEFAULT 'CLASSIC',      -- CLASSIC | MODERN | PLAIN
    background_image_url   VARCHAR(500),                                 -- ảnh nền full-bleed (tuỳ chọn)
    logo_url              VARCHAR(500),                                 -- logo trung tâm (đầu chứng chỉ)
    seal_image_url        VARCHAR(500),                                 -- con dấu/huy hiệu

    -- Nội dung (hỗ trợ placeholder: {studentName} {className} {courseName} {date} {center})
    heading_text          VARCHAR(255) DEFAULT 'CERTIFICATE OF ACHIEVEMENT',
    subheading_text       VARCHAR(255) DEFAULT 'This certificate is proudly presented to',
    body_text             TEXT,
    footer_text           VARCHAR(500),

    -- Chữ ký (tối đa 2 — giống mẫu graduation)
    signature1_name       VARCHAR(150),
    signature1_title      VARCHAR(150),
    signature1_image_url   VARCHAR(500),
    signature2_name       VARCHAR(150),
    signature2_title      VARCHAR(150),
    signature2_image_url   VARCHAR(500),

    created_at            TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at            TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ix_certificate_templates_root_tenant ON certificate_templates(root_tenant_id);

-- 2. Nới certificate_students để chứa chứng chỉ GENERATED (link mẫu + snapshot
--    dữ liệu lúc cấp). template_id NULL = chứng chỉ upload tay legacy (image set).
ALTER TABLE certificate_students
    ADD COLUMN IF NOT EXISTS template_id    INTEGER,        -- FK mềm tới certificate_templates (NULL = upload tay)
    ADD COLUMN IF NOT EXISTS recipient_name VARCHAR(255),   -- snapshot tên HS lúc cấp (HS đổi tên không phá chứng chỉ đã cấp)
    ADD COLUMN IF NOT EXISTS class_name     VARCHAR(255),   -- snapshot lớp
    ADD COLUMN IF NOT EXISTS course_name    VARCHAR(255),   -- snapshot khoá
    ADD COLUMN IF NOT EXISTS award_date     DATE;           -- ngày cấp hiển thị trên chứng chỉ

CREATE INDEX IF NOT EXISTS ix_certificate_students_template ON certificate_students(template_id);
