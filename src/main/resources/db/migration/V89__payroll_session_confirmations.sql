-- V89 — Xác nhận buổi dạy để tính lương theo buổi (audit BUSINESS_AUDIT_2026-10-19.md A10-01/Q16, C7).
--
-- Lương theo buổi trước đây đếm mọi buổi chưa huỷ của schedule.teacherId trong cả tháng, kể cả buổi chưa diễn ra, chưa check-in,
-- hoặc dạy thay. Nay chỉ trả buổi đã kết thúc và có check-in của giáo viên (payroll.sessionBasis = CHECK_IN). Bảng này là danh
-- sách ngoại lệ do học vụ xác nhận: buổi giáo viên quên check-in, hoặc buổi dạy thay (paid_teacher_id khác giáo viên của lịch).
CREATE TABLE payroll_session_confirmations (
    id                   SERIAL PRIMARY KEY,
    class_schedule_id    INTEGER      NOT NULL REFERENCES class_schedules(id) ON DELETE CASCADE,
    paid_teacher_id      INTEGER      NOT NULL,
    reason               VARCHAR(500) NOT NULL,
    confirmed_by_user_id INTEGER      NOT NULL,
    created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_payroll_session_confirmation UNIQUE (class_schedule_id)
);
CREATE INDEX idx_payroll_session_confirmations_teacher ON payroll_session_confirmations(paid_teacher_id);
