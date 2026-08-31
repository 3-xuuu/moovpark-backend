// Sinh script dọn lesson legacy cho các course staff. Chạy drop trước seed.
import { writeFileSync } from "node:fs";
import { join } from "node:path";
import { pathToFileURL } from "node:url";
import { STAFF_ROLE_GROUPS, STAFF_ROLE_LABELS } from "./staff-role-groups.mjs";

const requested = process.argv.slice(2).map((role) => role.toLowerCase());
const roles = requested.length ? requested : Object.keys(STAFF_ROLE_GROUPS);

function slugify(text) {
  return String(text)
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[đĐ]/g, "d")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 120);
}

for (const role of roles) {
  if (!STAFF_ROLE_GROUPS[role]) throw new Error(`unknown staff role: ${role}`);
  const contentPath = join(import.meta.dirname, "content", `${role}.mjs`);
  const course = (await import(pathToFileURL(contentPath).href + `?t=${Date.now()}`)).default;
  const seedRole = role.replace(/-/g, "_");
  const prefix = `_${seedRole}`;
  const keep = [];
  for (const chapter of course.chapters) {
    for (const lesson of chapter.lessons) keep.push(lesson.slug);
    const chapterSlug = chapter.slug ?? slugify(chapter.title.en || chapter.title.vi);
    keep.push(`${chapterSlug}-check`);
  }

  const sql = `-- Xoá lesson ${STAFF_ROLE_LABELS[role]} cũ sau khi gộp thành ${course.chapters.length} VIDEO.
-- CHẠY TRƯỚC seed_academy_${seedRole}_courses_quizzes.sql.
-- Giữ ${course.chapters.length} VIDEO + ${course.chapters.length} quiz; progress lesson cũ ON DELETE CASCADE.

BEGIN;

CREATE TEMP TABLE ${prefix}_keep_lessons (slug TEXT PRIMARY KEY) ON COMMIT DROP;

INSERT INTO ${prefix}_keep_lessons (slug)
VALUES
${keep.map((slug, index) => `    ('${slug}')${index === keep.length - 1 ? ";" : ","}`).join("\n")}

CREATE TEMP TABLE ${prefix}_stale_lessons (
    lesson_id INT PRIMARY KEY,
    lesson_slug TEXT NOT NULL,
    lesson_type TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO ${prefix}_stale_lessons (lesson_id, lesson_slug, lesson_type)
SELECT lesson.id, lesson.slug, lesson.lesson_type
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = '${course.slug}'
  AND lesson.slug NOT IN (SELECT slug FROM ${prefix}_keep_lessons);

SELECT lesson_slug, lesson_type
FROM ${prefix}_stale_lessons
ORDER BY lesson_slug;

SELECT COUNT(*) AS ${seedRole}_lessons_to_delete
FROM ${prefix}_stale_lessons;

DELETE FROM academy_lessons lesson
USING ${prefix}_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

SELECT COUNT(*) AS ${seedRole}_lessons_left
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
JOIN academy_courses course ON course.id = module.course_id
WHERE course.slug = '${course.slug}';

COMMIT;
`;

  const outPath = join(import.meta.dirname, "..", "postgresql", `drop_academy_${seedRole}_legacy_lessons.sql`);
  writeFileSync(outPath, sql, "utf8");
  console.log(`wrote drop_academy_${seedRole}_legacy_lessons.sql: keep ${keep.length}`);
}
