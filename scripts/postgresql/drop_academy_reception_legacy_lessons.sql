-- Xoá lesson RECEPTION cũ sau khi gộp thành 6 VIDEO.
-- CHẠY TRƯỚC seed_academy_reception_courses_quizzes.sql.
-- Giữ 6 VIDEO + 6 quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _reception_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _reception_keep_lessons (slug)
VALUES
    ('reception-role-and-daily-rhythm'),
    ('reception-role-and-daily-rhythm-check'),
    ('reception-students-and-parents'),
    ('reception-students-and-parents-check'),
    ('reception-registrations-and-payments'),
    ('reception-registrations-and-payment-confirmation-check'),
    ('reception-moovpass-and-gate-issues'),
    ('reception-moovpass-and-gate-issues-check'),
    ('reception-inbox-and-parent-communication'),
    ('reception-inbox-and-communication-check'),
    ('reception-boundaries-and-escalation'),
    ('reception-scope-boundaries-and-escalation-check');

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
