-- ════════════════════════════════════════════════════════════════════════
-- Evolve report_templates -> structured "PDF-style" template (Phase 1).
--
-- WHY evolve TAI CHO thay vi tao module "term" rieng:
--   - Template cu (title/description/course) gan nhu chua duoc dung dung nghia:
--     teacher-web report-create chi gui free-text comment + templateId optional.
--   - Gop 1 khai niem "report template" duy nhat -> tranh 2 model song song,
--     khoi phai migrate teacher-app sang entity moi.
--   - "term" (ky hoc) chi la 1 FIELD (vd "TERM 2"), khong phai entity rieng.
--
-- Backward-compat: GIU nguyen cot title/description/course_id/root_tenant_id.
--   Row cu van hop le (title = ten template). Cot moi nullable / co default.
-- ════════════════════════════════════════════════════════════════════════

-- 1. Metadata + branding ngay tren template (per-center tuy bien duoc).
ALTER TABLE report_templates
    ADD COLUMN IF NOT EXISTS level            VARCHAR(50),                  -- "K2", "N1" (nullable: dung chung)
    ADD COLUMN IF NOT EXISTS term             VARCHAR(50),                  -- "TERM 2" — ky hoc
    ADD COLUMN IF NOT EXISTS program_id       INTEGER,                      -- loose ref (giong reports)
    ADD COLUMN IF NOT EXISTS intro_text       TEXT,                         -- mo ta program (dau report)
    ADD COLUMN IF NOT EXISTS level_intro_text TEXT,                         -- mo ta theo level
    ADD COLUMN IF NOT EXISTS trainer_notes_label VARCHAR(120) DEFAULT 'TRAINERS NOTES',
    ADD COLUMN IF NOT EXISTS status           VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',  -- DRAFT | PUBLISHED
    -- Branding (white-label): tuy bien khổ giay / logo / mau theo trung tam.
    ADD COLUMN IF NOT EXISTS logo_url         VARCHAR(500),
    ADD COLUMN IF NOT EXISTS orientation      VARCHAR(20)  NOT NULL DEFAULT 'PORTRAIT', -- PORTRAIT | LANDSCAPE
    ADD COLUMN IF NOT EXISTS page_size        VARCHAR(20)  NOT NULL DEFAULT 'A4',       -- A4 | LETTER
    ADD COLUMN IF NOT EXISTS primary_color    VARCHAR(20)  DEFAULT '#1d4ed8',
    ADD COLUMN IF NOT EXISTS header_text      VARCHAR(255),
    ADD COLUMN IF NOT EXISTS footer_text      VARCHAR(255);

CREATE INDEX IF NOT EXISTS ix_report_templates_program_id ON report_templates(program_id);

-- 2. Nhom tieu chi: "SPORTS DEVELOPMENT (TENNIS)", "COGNITIVE DEVELOPMENT", ...
CREATE TABLE IF NOT EXISTS report_template_sections (
    id          SERIAL PRIMARY KEY,
    template_id INTEGER      NOT NULL REFERENCES report_templates (id) ON DELETE CASCADE,
    heading     VARCHAR(255) NOT NULL,
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ix_rt_sections_template ON report_template_sections(template_id);

-- 3. Tieu chi: "Able to control the ball well", ...
--    rating_type = kieu cham khi teacher fill (Phase sau): CHECK | STARS | SCALE_1_5 | TEXT
CREATE TABLE IF NOT EXISTS report_template_criteria (
    id          SERIAL PRIMARY KEY,
    section_id  INTEGER      NOT NULL REFERENCES report_template_sections (id) ON DELETE CASCADE,
    label       VARCHAR(500) NOT NULL,
    rating_type VARCHAR(20)  NOT NULL DEFAULT 'CHECK',
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ix_rt_criteria_section ON report_template_criteria(section_id);
