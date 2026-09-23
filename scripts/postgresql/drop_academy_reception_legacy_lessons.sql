-- Xoá lesson RECEPTION cũ sau khi gộp thành 8 VIDEO.
-- CHẠY TRƯỚC seed_academy_reception_courses_quizzes.sql.
-- Giữ 8 VIDEO + 8 quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _reception_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _reception_keep_lessons (slug)
VALUES
    ('reception-daily-dashboard'),
    ('reception-student-lookup'),
    ('reception-registration-receivable'),
    ('reception-transactions'),
    ('reception-moovpass-topup'),
    ('reception-scan-troubleshooting'),
    ('reception-public-inbox'),
    ('reception-handoff-payslip'),
    ('reception-daily-dashboard-check'),
    ('reception-student-lookup-check'),
    ('reception-registration-receivable-check'),
    ('reception-transactions-check'),
    ('reception-moovpass-topup-check'),
    ('reception-scan-troubleshooting-check'),
    ('reception-public-inbox-check'),
    ('reception-handoff-payslip-check');

CREATE TEMP TABLE _reception_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _reception_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-reception'
  AND lesson.slug NOT IN (SELECT slug FROM _reception_keep_lessons);

SELECT lesson_slug, lesson_type
FROM _reception_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS reception_lessons_to_delete
FROM _reception_stale_lessons;

DELETE FROM academy_lessons lesson
USING _reception_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS reception_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-reception';

COMMIT;
