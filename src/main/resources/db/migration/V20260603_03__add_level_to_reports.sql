-- ════════════════════════════════════════════════════════════════════════
-- Thêm cột level cho reports.
--
-- WHY: Trước đây level (K2/N1...) gắn cứng trên template → mọi report dùng
-- template đó đều cùng level. Thực tế level là của TỪNG học viên/báo cáo, nhập
-- lúc tạo report. Chuyển level: template (cố định) → report (nhập theo từng HV).
--
-- PostgreSQL syntax. Nullable (report cũ chưa có level).
-- ════════════════════════════════════════════════════════════════════════

ALTER TABLE reports
    ADD COLUMN IF NOT EXISTS level VARCHAR(50);
