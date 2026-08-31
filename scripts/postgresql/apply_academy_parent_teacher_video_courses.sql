-- Chạy bằng psql từ bất kỳ thư mục nào:
--   psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f scripts/postgresql/apply_academy_parent_teacher_video_courses.sql
--
-- \ir resolve đường dẫn tương đối theo chính file này. Mỗi drop/seed có transaction
-- riêng và seed có CHECK cuối file; ON_ERROR_STOP làm psql dừng ngay khi có lỗi.

\set ON_ERROR_STOP on

\echo '1/4 Drop PARENT legacy lessons'
\ir drop_academy_parent_legacy_lessons.sql

\echo '2/4 Seed PARENT 6-video course'
\ir seed_academy_parent_courses_quizzes.sql

\echo '3/4 Drop TEACHER legacy lessons'
\ir drop_academy_teacher_legacy_lessons.sql

\echo '4/4 Seed TEACHER 6-video course'
\ir seed_academy_teacher_courses_quizzes.sql

\echo 'Academy PARENT + TEACHER video courses applied successfully.'

