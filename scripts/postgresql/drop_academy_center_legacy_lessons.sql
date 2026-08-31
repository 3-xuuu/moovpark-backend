-- Xoá lesson CENTER cũ sau khi gộp 26 bài -> 10 bài (1 bài = 1 video 3-10 phút).
--
-- CHẠY TRƯỚC seed_academy_center_courses_quizzes.sql, KHÔNG phải sau.
-- WHY: seed tự verify trong cùng transaction bằng CHECK(lessons=16). Bài cũ còn
-- trong DB thì đếm ra nhiều hơn 16 -> vỡ CHECK -> ROLLBACK cả seed. Dọn trước
-- rồi seed thì đếm đúng 16 (10 bài + 6 quiz cuối chương).
--
-- Giữ lại đúng 16 slug của bản gộp; mọi lesson khác của course
-- moovpark-for-center-owner đều là bài cũ và bị xoá. 6 slug quiz nằm trong
-- danh sách giữ nên quiz và câu hỏi không bị đụng tới.
-- Sau script này course tạm chỉ còn 6 quiz — chạy seed ngay sau đó.
--
-- Đổi center-groups.mjs thì phải sinh lại danh sách slug bên dưới cho khớp
-- output của merge-center-lessons.mjs.
-- academy_lesson_progress / academy_quizzes / academy_quiz_* đều ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _center_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _center_keep_lessons (slug)
VALUES
    ('chain-model-and-branch-setup'),
    ('opening-branches-and-delegation'),
    ('chain-model-center-and-branches-check'),
    ('teachers-students-and-import'),
    ('people-staff-and-training'),
    ('shared-resources-people-across-chain-check'),
    ('attendance-and-moovpass'),
    ('attendance-and-moovpass-chainwide-check'),
    ('collecting-money'),
    ('invoices-and-revenue'),
    ('paying-out-and-plan'),
    ('finance-and-subscription-check'),
    ('admissions-and-communications'),
    ('admissions-and-communications-check'),
    ('reports-certificates-and-reviews'),
    ('reports-certificates-and-reviews-check');

CREATE TEMP TABLE _center_stale_lessons (
    lesson_id   INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _center_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-center-owner'
  AND lesson.slug NOT IN (SELECT slug FROM _center_keep_lessons);

SELECT lesson_slug, lesson_type FROM _center_stale_lessons ORDER BY lesson_slug;
SELECT COUNT(*) AS center_lessons_to_delete FROM _center_stale_lessons;

DELETE FROM academy_lessons lesson
USING _center_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

-- Con trỏ 'bài đang học' của học viên có thể trỏ vào bài vừa xoá -> đã ON DELETE SET NULL.
SELECT COUNT(*) AS center_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-center-owner';

COMMIT;
