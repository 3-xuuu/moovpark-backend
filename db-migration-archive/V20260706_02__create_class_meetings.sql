-- Class meetings (lịch họp lớp) + RSVP. PostgreSQL syntax.
-- Teacher tạo lịch trong group lớp; phụ huynh RSVP "sẽ tham gia" để GV biết ai đi.
-- Không mở phòng — chỉ điểm danh xác nhận.
CREATE TABLE IF NOT EXISTS class_meetings (
    id           SERIAL PRIMARY KEY,
    class_id     INTEGER      NOT NULL,
    teacher_id   INTEGER      NOT NULL,
    partner_id   INTEGER      NOT NULL,
    title        VARCHAR(255) NOT NULL,
    description  TEXT,
    location     VARCHAR(255),
    meeting_at   TIMESTAMP    NOT NULL,
    created_at   TIMESTAMP,
    updated_at   TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_class_meetings_class ON class_meetings (class_id, meeting_at);

-- Mỗi user chỉ 1 RSVP / meeting. Có row = "sẽ đi", xoá row = huỷ.
CREATE TABLE IF NOT EXISTS class_meeting_rsvps (
    id           SERIAL PRIMARY KEY,
    meeting_id   INTEGER   NOT NULL,
    user_id      INTEGER   NOT NULL,
    created_at   TIMESTAMP,
    updated_at   TIMESTAMP,
    CONSTRAINT uq_class_meeting_rsvp UNIQUE (meeting_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_class_meeting_rsvps_meeting ON class_meeting_rsvps (meeting_id);

-- Card lịch nhúng vào chat lớp = 1 message row link meeting. NULL cho tin thường.
-- FE thấy meeting_id != null → render card RSVP thay bubble text.
ALTER TABLE messages ADD COLUMN meeting_id INTEGER;
