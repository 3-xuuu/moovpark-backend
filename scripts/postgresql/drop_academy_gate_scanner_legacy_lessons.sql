-- Xoá lesson GATE_SCANNER cũ sau khi gộp thành 2 VIDEO.
-- CHẠY TRƯỚC seed_academy_gate_scanner_courses_quizzes.sql.
-- Giữ 2 VIDEO + 2 quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE _gate_scanner_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _gate_scanner_keep_lessons (slug)
VALUES
    ('gate-scanner-correct-scan-flows'),
    ('gate-scanner-failure-and-recovery'),
    ('gate-scanner-correct-scan-flows-check'),
    ('gate-scanner-failure-and-recovery-check');

CREATE TEMP TABLE _gate_scanner_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _gate_scanner_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-gate-scanner'
  AND lesson.slug NOT IN (SELECT slug FROM _gate_scanner_keep_lessons);

SELECT lesson_slug, lesson_type
FROM _gate_scanner_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS gate_scanner_lessons_to_delete
FROM _gate_scanner_stale_lessons;

DELETE FROM academy_lessons lesson
USING _gate_scanner_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS gate_scanner_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = 'moovpark-for-gate-scanner';

COMMIT;
