-- TC-B-02/B-03: phòng học. Lớp có phòng mặc định; mỗi buổi giữ bản chụp phòng lúc xếp lịch để kiểm trùng phòng.
ALTER TABLE classes ADD COLUMN IF NOT EXISTS room VARCHAR(80);
ALTER TABLE class_schedules ADD COLUMN IF NOT EXISTS room VARCHAR(80);
CREATE INDEX IF NOT EXISTS idx_class_schedules_room_date ON class_schedules (date, room) WHERE room IS NOT NULL;
