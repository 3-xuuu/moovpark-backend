-- ════════════════════════════════════════════════════════════════════════
-- Gắn chứng chỉ GENERATED với LỚP thật (class_id) thay vì chỉ text class_name.
--
-- WHY: chứng chỉ là "hoàn thành 1 LỚP cụ thể". Có class_id → chặn cấp trùng
-- (cùng HS + cùng lớp), nhưng HS học lớp khác vẫn cấp được. class_name vẫn giữ
-- làm snapshot tên lớp lúc cấp (lớp đổi tên/xoá không phá chứng chỉ đã phát).
--
-- Nullable: chứng chỉ upload tay legacy + chứng chỉ generated cũ (chưa gắn lớp)
-- vẫn hợp lệ.
-- ════════════════════════════════════════════════════════════════════════

ALTER TABLE certificate_students
    ADD COLUMN IF NOT EXISTS class_id INTEGER;

CREATE INDEX IF NOT EXISTS ix_certificate_students_class ON certificate_students(class_id);
