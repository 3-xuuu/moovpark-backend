-- Xoá lesson PARENT cũ trước khi chuyển sang 7 VIDEO/7 quiz hiện hành.
-- CHẠY TRƯỚC seed_academy_parent_courses_quizzes.sql.
-- Progress của lesson bị xoá đi theo FK ON DELETE CASCADE; last_lesson_id về NULL.

BEGIN;

CREATE TEMP TABLE _parent_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _parent_keep_lessons (slug)
VALUES
    ('parent-account-and-children'),
    ('parent-class-registration-and-tuition-plans'),
    ('parent-schedule-attendance-and-leave'),
    ('parent-assignments-reports-and-certificates'),
    ('parent-tuition-moovpass-and-reviews'),
    ('parent-messages-calls-and-live'),
    ('parent-notifications-assistant-and-security'),
    ('parent-account-and-children-check'),
    ('parent-class-registration-and-tuition-plans-check'),
    ('parent-schedule-attendance-and-leave-check'),
    ('parent-assignments-reports-and-certificates-check'),
    ('parent-tuition-moovpass-and-reviews-check'),
    ('parent-messages-calls-and-live-check'),
    ('parent-notifications-assistant-and-security-check');

CREATE TEMP TABLE _parent_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _parent_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-parent'
  AND lesson.slug NOT IN (SELECT slug FROM _parent_keep_lessons);

SELECT lesson_slug, lesson_type
FROM _parent_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS parent_lessons_to_delete
FROM _parent_stale_lessons;

DELETE FROM academy_lessons lesson
USING _parent_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS parent_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-parent';

COMMIT;
