-- Xoá lesson ACADEMIC cũ sau khi gộp thành 7 VIDEO.
-- CHẠY TRƯỚC seed_academy_academic_courses_quizzes.sql.
-- Giữ 7 VIDEO + 7 quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _academic_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _academic_keep_lessons (slug)
VALUES
    ('academic-role-and-content-tree'),
    ('academic-role-and-content-tree-check'),
    ('academic-programs-and-courses'),
    ('academic-programs-and-courses-check'),
    ('academic-classes-and-scheduling'),
    ('academic-classes-and-scheduling-check'),
    ('academic-teacher-assignment'),
    ('academic-teacher-assignment-check'),
    ('academic-lessons-and-materials'),
    ('academic-lessons-and-materials-check'),
    ('academic-import-and-report-templates'),
    ('academic-import-and-report-templates-check'),
    ('academic-students-attendance-certificates-notifications'),
    ('academic-students-attendance-certificates-notifications-check');

CREATE TEMP TABLE _academic_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _academic_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-academic'
  AND lesson.slug NOT IN (SELECT slug FROM _academic_keep_lessons);

SELECT lesson_slug, lesson_type
FROM _academic_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS academic_lessons_to_delete
FROM _academic_stale_lessons;

DELETE FROM academy_lessons lesson
USING _academic_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS academic_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-academic';

COMMIT;
