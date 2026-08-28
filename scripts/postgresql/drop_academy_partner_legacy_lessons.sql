-- Xoá lesson PARTNER cũ sau khi gộp 24 bài -> 8 bài
-- (1 bài = 1 video 3-10 phút).
--
-- CHẠY TRƯỚC seed_academy_partner_courses_quizzes.sql.
-- Seed verify CHECK(lessons=14), nên 24 ARTICLE cũ còn trong DB sẽ làm
-- seed rollback. Script này giữ đúng 8 VIDEO + 6 quiz cuối chương.
-- academy_lesson_progress / academy_quizzes / academy_quiz_* ON DELETE CASCADE;
-- academy_enrollments.last_lesson_id ON DELETE SET NULL.

BEGIN;

CREATE TEMP TABLE _partner_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO _partner_keep_lessons (slug)
VALUES
    ('partner-account-scope-and-delegation'),
    ('partner-branch-scope-and-delegation-check'),
    ('partner-programs-and-courses'),
    ('partner-classes-teachers-and-schedules'),
    ('partner-program-course-class-setup-check'),
    ('partner-registrations-students-attendance-and-events'),
    ('partner-registration-student-attendance-check'),
    ('partner-finance-and-reconciliation'),
    ('partner-revenue-invoices-and-payroll-check'),
    ('partner-delegated-people-and-services'),
    ('partner-delegated-people-and-services-check'),
    ('partner-reviews-and-reports'),
    ('partner-certificates-and-month-end'),
    ('partner-quality-reports-certificates-check');

CREATE TEMP TABLE _partner_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _partner_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug IN ('moovpark-partner-branch-operations', 'moovpark-for-branch-manager')
  AND lesson.slug NOT IN (SELECT slug FROM _partner_keep_lessons);

SELECT lesson_slug, lesson_type
FROM _partner_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS partner_lessons_to_delete
FROM _partner_stale_lessons;

DELETE FROM academy_lessons lesson
USING _partner_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS partner_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug IN ('moovpark-partner-branch-operations', 'moovpark-for-branch-manager');

COMMIT;
