-- Xoá lesson SALES cũ sau khi gộp thành 5 VIDEO.
-- CHẠY TRƯỚC seed_academy_sales_courses_quizzes.sql.
-- Giữ 5 VIDEO + 5 quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _sales_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _sales_keep_lessons (slug)
VALUES
    ('sales-scope-and-daily-rhythm'),
    ('sales-inbox-to-registration'),
    ('sales-lead-pipeline'),
    ('sales-conversion-and-handoff'),
    ('sales-priorities-and-self-service'),
    ('sales-scope-catalog-check'),
    ('sales-consultation-intake-check'),
    ('sales-pipeline-followup-check'),
    ('sales-conversion-handoff-check'),
    ('sales-priorities-self-service-check');

CREATE TEMP TABLE _sales_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _sales_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-sales'
  AND lesson.slug NOT IN (SELECT slug FROM _sales_keep_lessons);

SELECT lesson_slug, lesson_type
FROM _sales_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS sales_lessons_to_delete
FROM _sales_stale_lessons;

DELETE FROM academy_lessons lesson
USING _sales_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS sales_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-sales';

COMMIT;
