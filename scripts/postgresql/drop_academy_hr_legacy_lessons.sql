-- Xoá lesson HR cũ sau khi gộp thành 3 VIDEO.
-- CHẠY TRƯỚC seed_academy_hr_courses_quizzes.sql.
-- Giữ 3 VIDEO + 3 quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _hr_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _hr_keep_lessons (slug)
VALUES
    ('hr-job-posts-and-channels'),
    ('hr-job-posts-and-channels-check'),
    ('hr-candidates-interviews-and-handoff'),
    ('hr-candidates-interviews-and-handoff-check'),
    ('hr-staff-management'),
    ('hr-staff-management-check');

CREATE TEMP TABLE _hr_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _hr_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-hr'
  AND lesson.slug NOT IN (SELECT slug FROM _hr_keep_lessons);

SELECT lesson_slug, lesson_type
FROM _hr_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS hr_lessons_to_delete
FROM _hr_stale_lessons;

DELETE FROM academy_lessons lesson
USING _hr_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS hr_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-hr';

COMMIT;
