-- V86 — Người được đón trẻ và ghi nhận đón về (audit BUSINESS_AUDIT_2026-10-19.md A9-01/Q24, bản tối thiểu).
--
-- Trước đây hệ thống chỉ ghi lúc bé đến lớp (quét cổng) và báo phụ huynh "đã đến lớp"; không biết ai được phép đón và
-- không ghi nhận bé đã được ai đón về. Bản tối thiểu: danh sách người được đón theo học viên, ghi chú hạn chế (vd. quyết
-- định của toà), và sổ đón về append-only mà phụ huynh được báo ngay. Người giám hộ đầy đủ (A9-02/C5) làm sau.
ALTER TABLE students ADD COLUMN pickup_restriction_note TEXT;

-- phone mã hoá at rest như parents.phone (EncryptedStringConverter), nên là TEXT.
CREATE TABLE student_pickup_persons (
    id                 SERIAL PRIMARY KEY,
    student_id         INTEGER      NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    full_name          VARCHAR(160) NOT NULL,
    relationship       VARCHAR(40)  NOT NULL,
    phone              TEXT,
    photo_url          VARCHAR(500),
    active             BOOLEAN      NOT NULL DEFAULT TRUE,
    created_by_user_id INTEGER,
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP
);
CREATE INDEX idx_student_pickup_persons_student ON student_pickup_persons(student_id, active);

-- listed = người đón có trong danh sách (person_id) hay người ngoài danh sách (chỉ có tên, bắt buộc ghi lý do ở note).
-- Tên người đón chụp lại tại thời điểm đón để sổ vẫn đúng khi danh sách đổi về sau.
CREATE TABLE student_pickups (
    id                  SERIAL PRIMARY KEY,
    student_id          INTEGER      NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    class_id            INTEGER,
    class_schedule_id   INTEGER,
    person_id           INTEGER      REFERENCES student_pickup_persons(id) ON DELETE SET NULL,
    picked_up_by_name   VARCHAR(160) NOT NULL,
    relationship        VARCHAR(40),
    listed              BOOLEAN      NOT NULL,
    note                VARCHAR(500),
    recorded_by_user_id INTEGER,
    picked_up_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP
);
CREATE INDEX idx_student_pickups_student ON student_pickups(student_id, picked_up_at DESC);
