-- V64 — Mã tra cứu chứng chỉ (docs/VONG_DOI_HOC_VIEN_PLAN.md L4, §4.5).
--
-- Mỗi chứng chỉ cấp từ mẫu có một mã khó đoán (12 ký tự, bảng chữ bỏ ký tự dễ nhầm) in kèm QR trên PDF; trang xác thực công khai
-- chỉ trả tên, khoá, ngày cấp và trung tâm. Chứng chỉ upload tay và chứng chỉ cấp trước V64 không có mã nên không xác thực được.
ALTER TABLE certificate_students ADD COLUMN verification_code VARCHAR(16);
CREATE UNIQUE INDEX uq_certificate_students_verification_code
    ON certificate_students(verification_code) WHERE verification_code IS NOT NULL;
