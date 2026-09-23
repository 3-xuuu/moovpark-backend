-- Xoá lesson ACCOUNTANT cũ sau khi gộp thành 6 VIDEO.
-- CHẠY TRƯỚC seed_academy_accountant_courses_quizzes.sql.
-- Giữ 6 VIDEO + 6 quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _accountant_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _accountant_keep_lessons (slug)
VALUES
    ('accountant-receivables'),
    ('accountant-transactions'),
    ('accountant-invoices-and-vat'),
    ('accountant-subscription'),
    ('accountant-payroll-root-and-branch'),
    ('accountant-my-payslip'),
    ('accountant-receivables-check'),
    ('accountant-transactions-check'),
    ('accountant-invoices-vat-check'),
    ('accountant-subscription-check'),
    ('accountant-payroll-scope-check'),
    ('accountant-my-payslip-check');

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
