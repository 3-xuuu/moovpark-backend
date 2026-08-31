-- Xoá lesson ACCOUNTANT cũ sau khi gộp thành 3 VIDEO.
-- CHẠY TRƯỚC seed_academy_accountant_courses_quizzes.sql.
-- Giữ 3 VIDEO + 3 quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _accountant_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _accountant_keep_lessons (slug)
VALUES
    ('accountant-tuition-and-moovpass-invoices'),
    ('accountant-tuition-and-moovpass-invoices-check'),
    ('accountant-subscription-and-vat'),
    ('accountant-subscription-and-vat-check'),
    ('accountant-root-payroll'),
    ('accountant-root-payroll-check');

CREATE TEMP TABLE _accountant_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _accountant_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-accountant'
  AND lesson.slug NOT IN (SELECT slug FROM _accountant_keep_lessons);

SELECT lesson_slug, lesson_type
FROM _accountant_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS accountant_lessons_to_delete
FROM _accountant_stale_lessons;

DELETE FROM academy_lessons lesson
USING _accountant_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS accountant_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-accountant';

COMMIT;
