-- V85 — Chụp phiên bản điều khoản ví vào từng lần nạp điểm (audit BUSINESS_AUDIT_2026-10-19.md A12-01).
--
-- Điểm nạp có giá trị tiền, không hoàn lại; khi có ý kiến luật sư và điều khoản đổi, phải biết khách đã nạp theo bản nào.
-- NULL = lần nạp tạo trước khi có cột này.
ALTER TABLE point_topups ADD COLUMN terms_version VARCHAR(32);
