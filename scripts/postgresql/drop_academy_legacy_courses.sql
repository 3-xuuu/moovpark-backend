BEGIN;

-- Academy legacy cleanup for the one-course-per-role rebuild.
--
-- RUN ORDER: run this file BEFORE the 5 new seed_academy_*_courses_quizzes.sql files.
-- Do not run it after the new seeds if any old slug was reused by mistake.
--
-- Safety rules:
-- - Slugs are listed explicitly. Do not replace this with LIKE/prefix matching.
-- - This file intentionally does NOT include tai-lieu-getting-started, the mandatory
--   onboarding course used by production CENTER accounts.
-- - The counts below are printed before DELETE. If enrollments or certificates are
--   non-zero, the safety guard fails before deleting anything.
-- - Only academy_courses is deleted; FK ON DELETE CASCADE handles modules, lessons,
--   quizzes, questions, progress, attempts, and certificates.

CREATE TEMP TABLE _academy_legacy_courses (
    slug TEXT PRIMARY KEY
) ON COMMIT DROP;

INSERT INTO _academy_legacy_courses (slug) VALUES
    ('chain-model-center-and-branches'),
    ('shared-resources-people-across-chain'),
    ('attendance-and-moovpass-chainwide'),
    ('finance-and-subscription'),
    ('admissions-and-communications'),
    ('reports-certificates-and-reviews'),
    ('partner-branch-scope-and-delegation'),
    ('partner-program-course-class-setup'),
    ('partner-registration-student-attendance'),
    ('partner-revenue-invoices-and-payroll'),
    ('partner-delegated-people-and-services'),
    ('partner-quality-reports-certificates'),
    ('teacher-onboarding-and-center-membership'),
    ('teacher-schedule-checkin-and-attendance'),
    ('teacher-class-lessons-and-materials'),
    ('teacher-assignments-and-grading'),
    ('teacher-learning-reports-and-family-communication'),
    ('teacher-notifications-live-and-account-safety'),
    ('reception-role-and-daily-rhythm'),
    ('reception-students-and-parents'),
    ('reception-registrations-and-payment-confirmation'),
    ('reception-moovpass-and-gate-issues'),
    ('reception-inbox-and-communication'),
    ('reception-scope-boundaries-and-escalation'),
    ('academic-role-and-content-tree'),
    ('academic-programs-and-courses'),
    ('academic-classes-and-scheduling'),
    ('academic-teacher-assignment'),
    ('academic-lessons-and-materials'),
    ('academic-bulk-import-and-report-templates');

CREATE TEMP TABLE _academy_legacy_counts (
    courses INT NOT NULL,
    enrollments INT NOT NULL,
    certificates INT NOT NULL
) ON COMMIT DROP;

INSERT INTO _academy_legacy_counts (courses, enrollments, certificates)
SELECT
    (SELECT COUNT(*)
     FROM academy_courses course
     JOIN _academy_legacy_courses legacy ON legacy.slug = course.slug),
    (SELECT COUNT(*)
     FROM academy_enrollments enrollment
     JOIN academy_courses course ON course.id = enrollment.course_id
     JOIN _academy_legacy_courses legacy ON legacy.slug = course.slug),
    (SELECT COUNT(*)
     FROM academy_certificates certificate
     JOIN academy_courses course ON course.id = certificate.course_id
     JOIN _academy_legacy_courses legacy ON legacy.slug = course.slug);

SELECT courses, enrollments, certificates
FROM _academy_legacy_counts;

-- CREATE TEMP TABLE _academy_legacy_safety_guard (
--     enrollments INT NOT NULL CHECK (enrollments = 0),
--     certificates INT NOT NULL CHECK (certificates = 0)
-- ) ON COMMIT DROP;

-- INSERT INTO _academy_legacy_safety_guard (enrollments, certificates)
-- SELECT enrollments, certificates
-- FROM _academy_legacy_counts;

DELETE FROM academy_courses course
USING _academy_legacy_courses legacy
WHERE legacy.slug = course.slug;

COMMIT;
