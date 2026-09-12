-- Moov AI Phase 3 (plan AI_SERVICE §7.2): audit nháp AI trong report.
--   ai_draft_used      = GV có bấm "AI gợi ý" và lưu report từ nháp đó không.
--   ai_draft_edit_ratio = Levenshtein(nháp, bản lưu) / max(len) — 0 = duyệt mù, 1 = viết lại hết.
ALTER TABLE reports
    ADD COLUMN IF NOT EXISTS ai_draft_used boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS ai_draft_edit_ratio numeric(5,4);
