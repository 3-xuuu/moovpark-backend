-- V51 — Bảo lưu (docs/VONG_DOI_HOC_VIEN_PLAN.md L2, §3.4).
--
-- Thêm trạng thái ghi danh FROZEN (bảo lưu): học viên tạm rời lớp nhưng còn quyền quay lại, buổi còn lại được giữ.
-- Bảo lưu NHẢ chỗ (mặc định plan `freeze_keeps_seat = false`), nên cột tính is_withdrawn coi FROZEN như đã rời lớp —
-- sĩ số, điểm danh, danh sách lớp, khảo sát... hơn 40 truy vấn đọc cột này tự bỏ học viên đang bảo lưu mà không phải sửa.
-- Quay lại lớp phải còn chỗ (kiểm ở EnrollmentChangeService).
ALTER TABLE student_classes
    ADD COLUMN frozen_until DATE;

ALTER TABLE student_classes DROP CONSTRAINT ck_student_classes_status;
ALTER TABLE student_classes ADD CONSTRAINT ck_student_classes_status CHECK (status IN ('ACTIVE', 'FROZEN', 'WITHDRAWN'));

ALTER TABLE student_classes DROP COLUMN is_withdrawn;
ALTER TABLE student_classes
    ADD COLUMN is_withdrawn BOOLEAN GENERATED ALWAYS AS (status <> 'ACTIVE') STORED;

ALTER TABLE enrollment_events DROP CONSTRAINT ck_enrollment_event_type;
ALTER TABLE enrollment_events ADD CONSTRAINT ck_enrollment_event_type
    CHECK (event_type IN ('ENROLLED', 'WITHDRAWN', 'RE_ENROLLED', 'RESTORED', 'FROZEN', 'UNFROZEN', 'TRANSFERRED'));
