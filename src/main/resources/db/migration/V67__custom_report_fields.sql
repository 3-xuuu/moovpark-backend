-- V67 — Trường tuỳ biến của học bạ (docs/HOC_BA_DIEN_TU_PLAN.md §3.7e, H3).
--
-- Thông tin mỗi nước / trung tâm muốn in trên phiếu kỳ mà khung đánh giá không có (mã học viên, giáo viên chủ nhiệm, hoạt động
-- ngoại khoá, mục tiêu kỳ sau…). Định nghĩa theo trung tâm mẹ; giá trị nằm trong chính phiếu kỳ (period_reports.custom_fields,
-- {mã: giá trị}) nên đi theo bản chụp từng revision như mọi nội dung khác của phiếu.
-- scope hiện chỉ REPORT (STUDENT_HEADER / ITEM để sau); type: TEXT | LONG_TEXT | NUMBER | DATE | SELECT | BOOLEAN.
CREATE TABLE custom_field_defs (
    id             SERIAL PRIMARY KEY,
    root_tenant_id INTEGER     NOT NULL REFERENCES partners(id),
    scope          VARCHAR(16) NOT NULL DEFAULT 'REPORT',
    code           VARCHAR(40) NOT NULL,
    type           VARCHAR(12) NOT NULL,
    label          TEXT        NOT NULL,
    required       BOOLEAN     NOT NULL DEFAULT FALSE,
    options        TEXT,
    sort_order     INTEGER     NOT NULL DEFAULT 0,
    active         BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMP   NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_custom_field_defs UNIQUE (root_tenant_id, scope, code),
    CONSTRAINT ck_custom_field_defs_scope CHECK (scope IN ('REPORT')),
    CONSTRAINT ck_custom_field_defs_type CHECK (type IN ('TEXT', 'LONG_TEXT', 'NUMBER', 'DATE', 'SELECT', 'BOOLEAN'))
);
ALTER TABLE period_reports ADD COLUMN custom_fields TEXT;
