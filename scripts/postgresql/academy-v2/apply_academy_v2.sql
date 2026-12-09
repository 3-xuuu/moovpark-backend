-- Apply Academy v2 (MoovOS 2026-12 curriculum).
--
-- Run from the backend directory:
--   psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f scripts/postgresql/academy-v2/apply_academy_v2.sql
--
-- Each seed is its own transaction and ends with a CHECK on lesson count.
-- This pack only UPSERTS; it never deletes lessons. If the CHECK fails because
-- production still has legacy lessons, run the matching
-- drop_academy_<role>_legacy_lessons.sql ONCE before retrying.
-- Do NOT run those drop scripts again after v2 is applied: their keep-lists are
-- for the v1 lesson set.

\set ON_ERROR_STOP on

-- Dọn hai slug của bản nháp v2 trước khi chốt tên bài. Đây KHÔNG phải slug v1;
-- nếu DB chưa từng chạy bản nháp thì câu này không xoá gì.
\echo '0/11 Clean up v2 draft slugs'
DELETE FROM academy_lessons lesson
USING academy_modules module, academy_courses course
WHERE lesson.module_id = module.id
  AND module.course_id = course.id
  AND course.slug IN ('moovpark-for-sales', 'moovpark-for-academic')
  AND lesson.slug IN ('sales-lookups-classes-and-trials', 'academic-trials-churn-renewals-tuition');

\echo '1/11 OPERATIONS'
\ir seed_academy_operations_courses_quizzes.sql

\echo '2/11 PARTNER'
\ir seed_academy_partner_courses_quizzes.sql

\echo '3/11 PARENT'
\ir seed_academy_parent_courses_quizzes.sql

\echo '4/11 TEACHER'
\ir seed_academy_teacher_courses_quizzes.sql

\echo '5/11 RECEPTION'
\ir seed_academy_reception_courses_quizzes.sql

\echo '6/11 ACADEMIC'
\ir seed_academy_academic_courses_quizzes.sql

\echo '7/11 SALES'
\ir seed_academy_sales_courses_quizzes.sql

\echo '8/11 ACCOUNTANT'
\ir seed_academy_accountant_courses_quizzes.sql

\echo '9/11 HR'
\ir seed_academy_hr_courses_quizzes.sql

\echo '10/11 GATE_SCANNER'
\ir seed_academy_gate_scanner_courses_quizzes.sql

\echo '11/11 CASHIER (new)'
\ir seed_academy_cashier_courses_quizzes.sql

\echo '12/13 Attach PDF handbook links'
\ir attach_handbook_links.sql

\echo '13/13 Attach recorded videos'
\ir attach_academy_v2_videos.sql

\echo 'Academy v2 applied. All 11 courses: 8 languages, 24 video lessons in OPERATIONS, CASHIER included.'
