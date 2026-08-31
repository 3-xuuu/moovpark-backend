BEGIN;

CREATE TEMP TABLE _academy_handbook_courses (
    slug TEXT PRIMARY KEY
) ON COMMIT DROP;

INSERT INTO _academy_handbook_courses (slug)
VALUES
    ('moovpark-for-center-owner'),
    ('moovpark-for-branch-manager'),
    ('moovpark-for-teacher'),
    ('moovpark-for-reception'),
    ('moovpark-for-academic');

CREATE TEMP TABLE _academy_handbook_target_lessons (
    lesson_id INT PRIMARY KEY,
    course_slug TEXT NOT NULL,
    lesson_slug TEXT NOT NULL,
    attachment_id INT
) ON COMMIT DROP;

INSERT INTO _academy_handbook_target_lessons (lesson_id, course_slug, lesson_slug, attachment_id)
SELECT
    lesson.id,
    course.slug,
    lesson.slug,
    lesson.attachment_id
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
JOIN _academy_handbook_courses target_course ON target_course.slug = course.slug
WHERE lesson.slug = 'handbook';

SELECT COUNT(*) AS handbook_lessons_to_delete
FROM _academy_handbook_target_lessons;

CREATE TEMP TABLE _academy_handbook_target_attachments (
    attachment_id INT PRIMARY KEY,
    file_url TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _academy_handbook_target_attachments (attachment_id, file_url)
SELECT DISTINCT
    attachment.id,
    attachment.file_url
FROM attachments attachment
JOIN _academy_handbook_target_lessons target_lesson ON target_lesson.attachment_id = attachment.id;

SELECT
    attachment_id,
    file_url AS attachment_file_url_to_delete
FROM _academy_handbook_target_attachments
ORDER BY attachment_id;

DELETE FROM academy_lessons lesson
USING _academy_handbook_target_lessons target_lesson
WHERE lesson.id = target_lesson.lesson_id;

DELETE FROM attachments attachment
USING _academy_handbook_target_attachments target_attachment
WHERE attachment.id = target_attachment.attachment_id;

COMMIT;
