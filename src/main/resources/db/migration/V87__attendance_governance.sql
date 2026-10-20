-- V87 — Vòng đời điểm danh và người duyệt đơn nghỉ (audit BUSINESS_AUDIT_2026-10-19.md A4-03/A4-04, Q8/Q10).
--
-- Trước đây chỉ giáo viên của buổi duyệt được đơn nghỉ và điểm danh sửa được vô thời hạn. Nay học vụ/lễ tân/chủ duyệt
-- được đơn (ghi người duyệt và cờ tự duyệt), và mọi điểm danh sửa ngoài cửa sổ tự do đều qua nhân viên có thẩm quyền kèm
-- lý do, lưu vết trong attendance_corrections.
ALTER TABLE leave_requests ADD COLUMN responded_by_user_id INTEGER;
ALTER TABLE leave_requests ADD COLUMN auto_approved BOOLEAN NOT NULL DEFAULT FALSE;
-- Gửi lại sau khi bị từ chối dùng lại dòng cũ nên created_at không đổi; submitted_at là lúc phụ huynh gửi lần gần nhất (tính hạn báo trước).
ALTER TABLE leave_requests ADD COLUMN submitted_at TIMESTAMP;
UPDATE leave_requests SET submitted_at = created_at;

CREATE TABLE attendance_corrections (
    id                   SERIAL PRIMARY KEY,
    class_schedule_id    INTEGER      NOT NULL,
    student_id           INTEGER      NOT NULL,
    old_status           VARCHAR(32),
    new_status           VARCHAR(32)  NOT NULL,
    reason               VARCHAR(500) NOT NULL,
    corrected_by_user_id INTEGER      NOT NULL,
    created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_attendance_corrections_schedule ON attendance_corrections(class_schedule_id, student_id);
