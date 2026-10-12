-- V44 — Lớp gắn khoá + ngày + kiểu lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md N1a; nền chung với docs/HOC_BA_DIEN_TU_PLAN.md H1).
--
-- Trước đây lớp không biết mình thuộc khoá nào (khoá chỉ gắn theo TỪNG BUỔI qua class_schedules.course_id) và không có
-- ngày bắt đầu / kết thúc. Hệ quả: "kỳ trước cùng chương trình", "khung đánh giá của khoá này", "lớp sắp kết thúc" đều
-- phải đoán từ lịch buổi học.
--
-- course_id nullable: lớp tạo trước migration này, hoặc trung tâm chưa khai khoá. Học bạ H1 sẽ bắt buộc khi gắn lớp vào kỳ.
-- ON DELETE SET NULL: xoá khoá không được kéo theo lớp (lớp còn học viên, đơn, doanh thu).
--
-- class_mode: COHORT = lớp theo khoá (có khai giảng / bế giảng), ROLLING = lớp liên tục (học theo gói buổi, hết thì nạp).
-- Mặc định COHORT khớp cách lớp đang vận hành (số buổi cố định, đóng lớp khi hết khoá).
ALTER TABLE classes
    ADD COLUMN course_id  INTEGER REFERENCES courses(id) ON DELETE SET NULL,
    ADD COLUMN start_date DATE,
    ADD COLUMN end_date   DATE,
    ADD COLUMN class_mode VARCHAR(10) NOT NULL DEFAULT 'COHORT';

ALTER TABLE classes
    ADD CONSTRAINT ck_classes_class_mode CHECK (class_mode IN ('COHORT', 'ROLLING')),
    ADD CONSTRAINT ck_classes_dates CHECK (start_date IS NULL OR end_date IS NULL OR end_date >= start_date);

CREATE INDEX idx_classes_course ON classes(course_id) WHERE course_id IS NOT NULL;

-- Điền cho lớp đang có từ lịch buổi học (dữ liệu demo): khoá = khoá của các buổi, ngày = buổi đầu / buổi cuối chưa huỷ.
-- MAX(course_id) vì một lớp thường chỉ dạy một khoá; nếu lịch lẫn nhiều khoá thì lấy khoá lớn nhất, trung tâm sửa tay được.
UPDATE classes c
SET course_id = s.course_id
FROM (SELECT class_id, MAX(course_id) AS course_id
      FROM class_schedules
      WHERE course_id IS NOT NULL AND class_id IS NOT NULL
      GROUP BY class_id) s
WHERE s.class_id = c.id;

UPDATE classes c
SET start_date = s.first_date, end_date = s.last_date
FROM (SELECT class_id, MIN(date) AS first_date, MAX(date) AS last_date
      FROM class_schedules
      WHERE class_id IS NOT NULL AND (status IS NULL OR status <> 'CANCELLED')
      GROUP BY class_id) s
WHERE s.class_id = c.id;
