-- Mỗi học viên chỉ một dòng điểm danh cho một buổi học. Trước đây chỉ có khoá chính: hai request đồng thời (bấm đúp,
-- giáo viên và quét cổng cùng lúc) cùng "chưa có thì tạo" và sinh dòng trùng, làm mọi lần đọc sau đó lỗi 500
-- "Query did not return a unique result" (TC-I-07: 1.064 lỗi 500 trong 10 phút tải).

-- Gộp dòng trùng cũ: giữ dòng mới nhất (id lớn nhất), trỏ sổ buổi học về dòng giữ lại rồi xoá các dòng thừa.
WITH keep AS (
    SELECT class_schedule_id, student_id, MAX(id) AS keep_id
    FROM attendances
    GROUP BY class_schedule_id, student_id
    HAVING COUNT(*) > 1
)
UPDATE session_ledger l
SET attendance_id = k.keep_id
FROM attendances a
JOIN keep k ON k.class_schedule_id = a.class_schedule_id AND k.student_id = a.student_id
WHERE l.attendance_id = a.id AND a.id <> k.keep_id;

DELETE FROM attendances a
USING attendances newer
WHERE a.class_schedule_id = newer.class_schedule_id
  AND a.student_id = newer.student_id
  AND a.id < newer.id;

ALTER TABLE attendances
    ADD CONSTRAINT uq_attendances_schedule_student UNIQUE (class_schedule_id, student_id);
