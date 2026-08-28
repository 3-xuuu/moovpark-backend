-- Run after seed_academy_operations_courses_quizzes.sql.
-- This intentionally refuses to archive when a legacy course has enrollments:
-- progress/certificates need an explicit migration before those courses can disappear.
BEGIN;

CREATE TEMP TABLE _academy_operations_archive_guard (
    unified_course_ready BOOLEAN NOT NULL CHECK (unified_course_ready),
    legacy_enrollments INTEGER NOT NULL CHECK (legacy_enrollments = 0)
) ON COMMIT DROP;

INSERT INTO _academy_operations_archive_guard
SELECT
    EXISTS (
        SELECT 1
        FROM academy_courses
        WHERE slug = 'moovpark-operations-academy'
          AND is_published = TRUE
    ),
    (
        SELECT COUNT(*)
        FROM academy_enrollments enrollment
        JOIN academy_courses course ON course.id = enrollment.course_id
        WHERE course.slug IN (
            'moovpark-for-center-owner',
            'moovpark-for-complex-owner',
            'moovpark-partner-branch-operations',
            'moovpark-for-branch-manager'
        )
    );

UPDATE academy_courses
SET is_published = FALSE,
    updated_at = CURRENT_TIMESTAMP
WHERE slug IN (
    'moovpark-for-center-owner',
    'moovpark-for-complex-owner',
    'moovpark-partner-branch-operations',
    'moovpark-for-branch-manager'
);

SELECT slug, is_published
FROM academy_courses
WHERE slug IN (
    'moovpark-operations-academy',
    'moovpark-for-center-owner',
    'moovpark-for-complex-owner',
    'moovpark-partner-branch-operations',
    'moovpark-for-branch-manager'
)
ORDER BY slug;

COMMIT;
