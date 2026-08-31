-- Xoá lesson TEACHER cũ sau khi gộp thành 6 VIDEO.
-- CHẠY TRƯỚC seed_academy_teacher_courses_quizzes.sql.
-- Giữ 6 VIDEO + 6 quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _teacher_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _teacher_keep_lessons (slug)
VALUES
    ('teacher-account-profile-and-scope'),
    ('teacher-account-profile-and-scope-check'),
    ('teacher-schedule-and-attendance'),
    ('teacher-schedule-and-attendance-check'),
    ('teacher-classes-and-session-content'),
    ('teacher-classes-and-session-content-check'),
    ('teacher-assignments-and-grading'),
    ('teacher-assignments-and-grading-check'),
    ('teacher-reports-and-family-contact'),
    ('teacher-reports-and-family-contact-check'),
    ('teacher-notifications-live-and-security'),
    ('teacher-notifications-live-and-security-check');

CREATE TEMP TABLE _teacher_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _teacher_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-teacher'
  AND lesson.slug NOT IN (SELECT slug FROM _teacher_keep_lessons);

SELECT lesson_slug, lesson_type
FROM _teacher_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS teacher_lessons_to_delete
FROM _teacher_stale_lessons;

DELETE FROM academy_lessons lesson
USING _teacher_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS teacher_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-teacher';

COMMIT;
