-- ════════════════════════════════════════════════════════════════════════
-- Phase 2: link report -> structured template + chấm theo criterion.
--
-- WHY report_template_id: report điền theo 1 template document (sections/criteria).
--   Cần biết report dùng template nào để render PDF nhóm tiêu chí đúng cấu trúc.
--   Loose ref (không FK cứng) — giống program_id/class_id ở reports, tránh chặn
--   xoá template khi đã có report cũ tham chiếu (snapshot label nằm trong results).
--
-- results (cột detail_results JSON đã có) mở rộng shape:
--   cũ: {templateId, templateTitle, value}
--   mới: + {criterionId, sectionId, label}  -> JSON schemaless, không cần ALTER.
-- ════════════════════════════════════════════════════════════════════════

ALTER TABLE reports
    ADD COLUMN IF NOT EXISTS report_template_id INTEGER;

CREATE INDEX IF NOT EXISTS ix_reports_report_template_id ON reports(report_template_id);
