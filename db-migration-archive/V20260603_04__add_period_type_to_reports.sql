-- ════════════════════════════════════════════════════════════════════════
-- Report theo KỲ (TERM) hoặc theo BUỔI (SESSION).
--
-- WHY:
--   - TERM: 1 report tổng kết cả kỳ (giống mẫu Mount RACKET "TERM 2 REPORT") —
--     dùng badge `term`, không gắn buổi cụ thể.
--   - SESSION: feedback từng buổi — dùng `session_date` (đã có sẵn).
--   period_type giúp phân biệt rõ + validate, thay vì suy đoán theo field nào điền.
--
-- term để ở report (không chỉ ở template) vì 1 template dùng cho nhiều kỳ; kỳ
-- thực tế của report do người tạo chọn (template chỉ là default).
--
-- PostgreSQL syntax. period_type NOT NULL default 'TERM' (đa số là term report).
-- ════════════════════════════════════════════════════════════════════════

ALTER TABLE reports
    ADD COLUMN IF NOT EXISTS period_type VARCHAR(20) NOT NULL DEFAULT 'TERM',
    ADD COLUMN IF NOT EXISTS term        VARCHAR(50);
