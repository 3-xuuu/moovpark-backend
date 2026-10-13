-- V53 — Quyền học bù (docs/VONG_DOI_HOC_VIEN_PLAN.md L2, §3.5, §4.3).
--
-- Nghỉ có phép đúng hạn báo trước, hoặc trung tâm huỷ một buổi, sinh cho học viên một quyền học bù có hạn dùng. Dùng quyền =
-- đặt vào một buổi của lớp khác cùng khoá còn chỗ; điểm danh có mặt ở buổi đó tiêu một buổi từ thẻ của LỚP GỐC (sổ buổi học
-- ghi theo lớp gốc, class_schedule_id là buổi học bù). Học bù không tạo ghi danh ở lớp đến.
--
-- status: AVAILABLE (chưa đặt) | BOOKED (đã đặt buổi) | USED (đã đi học bù) | EXPIRED (hết hạn / đặt rồi không đến) | CANCELLED
--         (học viên rời lớp gốc).
-- source: EXCUSED_ABSENCE | CENTER_CANCELLED.
CREATE TABLE makeup_rights (
    id                  SERIAL PRIMARY KEY,
    student_id          INTEGER     NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    home_class_id       INTEGER     NOT NULL REFERENCES classes(id)  ON DELETE CASCADE,
    partner_id          INTEGER     NOT NULL REFERENCES partners(id),
    source              VARCHAR(20) NOT NULL,
    source_schedule_id  INTEGER     NOT NULL REFERENCES class_schedules(id) ON DELETE CASCADE,
    expires_on          DATE        NOT NULL,
    status              VARCHAR(12) NOT NULL DEFAULT 'AVAILABLE',
    booked_schedule_id  INTEGER     REFERENCES class_schedules(id) ON DELETE SET NULL,
    booked_at           TIMESTAMP,
    used_at             TIMESTAMP,
    created_at          TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP,
    CONSTRAINT ck_makeup_rights_source CHECK (source IN ('EXCUSED_ABSENCE', 'CENTER_CANCELLED')),
    CONSTRAINT ck_makeup_rights_status CHECK (status IN ('AVAILABLE', 'BOOKED', 'USED', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT uq_makeup_rights_source UNIQUE (student_id, source_schedule_id)
);
CREATE INDEX idx_makeup_rights_student ON makeup_rights(student_id, status);
CREATE INDEX idx_makeup_rights_booked  ON makeup_rights(booked_schedule_id) WHERE booked_schedule_id IS NOT NULL;
CREATE INDEX idx_makeup_rights_expiry  ON makeup_rights(expires_on) WHERE status IN ('AVAILABLE', 'BOOKED');
