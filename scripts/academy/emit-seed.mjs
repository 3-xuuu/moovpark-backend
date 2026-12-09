import { mkdirSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { pathToFileURL } from "node:url";
import { ACADEMY_LANGS, applyAcademyTranslations } from "./academy-i18n.mjs";

const LANGS = ACADEMY_LANGS;
/**
 * Cho phép pipeline v2 chạy trên thư mục nội dung/seed riêng mà không ghi đè
 * seed production cũ. Mặc định vẫn là hành vi cũ.
 */
const CONTENT_DIR = process.env.ACADEMY_CONTENT_DIR
    ? resolve(process.env.ACADEMY_CONTENT_DIR)
    : join(import.meta.dirname, "content");
const SEED_DIR = process.env.ACADEMY_SEED_DIR
    ? resolve(process.env.ACADEMY_SEED_DIR)
    : join(import.meta.dirname, "..", "postgresql");
const SEED_PREFIX = process.env.ACADEMY_SEED_PREFIX ?? "seed_academy_";
const QUIZ_TITLE = {
    vi: "Kiểm tra chương",
    en: "Chapter check",
    zh: "本章测验",
    th: "แบบทดสอบท้ายบท",
    id: "Kuis bab",
    ms: "Kuiz bab",
    fr: "Quiz du chapitre",
    es: "Cuestionario del capítulo",
};
const SORT_ORDER = {
    OPERATIONS: 10,
    CENTER: 10,
    COMPLEX: 15,
    PARTNER: 20,
    TEACHER: 30,
    RECEPTION: 40,
    ACADEMIC: 50,
    SALES: 60,
    ACCOUNTANT: 70,
    HR: 80,
    PARENT: 90,
    GATE_SCANNER: 100,
};
const COURSE_ACCESS_MODES = new Set(["OPEN", "ROLE_LOCKED"]);
const LESSON_ACCESS_POLICIES = new Set([
    "INHERIT_COURSE", "ROOT_COMMON", "CENTER_ROOT", "CENTER_SELF_SERVICE", "CENTER_HYPER",
    "COMPLEX_ROOT", "HYPER_ROOT", "WEBSITE_ROOT",
]);
const DELEGATED_CAPABILITIES = new Set([
    "MANAGE_STUDENTS", "MANAGE_STAFF", "MANAGE_RECRUITMENT", "MANAGE_BANK_ACCOUNTS",
    "PREPARE_BRANCH_PAYROLL", "MANAGE_NOTIFICATIONS", "MANAGE_REPORTS",
    "MANAGE_CERTIFICATES", "MANAGE_CERTIFICATE_TEMPLATES", "MANAGE_MOOVPASS",
    "MANAGE_PAYMENT_PROVIDER",
]);

function hasAllLangs(value) {
    return value && typeof value === "object" && LANGS.every((lang) => typeof value[lang] === "string" && value[lang].trim());
}

function assertI18n(where, value) {
    if (!hasAllLangs(value)) throw new Error(`${where} is missing one of ${LANGS.join("/")}`);
    assertScriptI18n(where, value);
}

function isSkippableTranslationValue(value) {
    const text = String(value ?? "").normalize("NFKC").trim();
    const uiLiterals = new Set([
        "Open Staff Web", "Transactions", "Consultations/Leads", "Admin Web /admin/my-payslip",
    ]);
    return (
        text.length < 12 ||
        /^[A-Z_]{2,}$/.test(text) ||
        /^\/(?:admin|academy)(?:\/|$)/.test(text) ||
        /^[A-Z_]+(?:\s*(?:→|,|\/)\s*[A-Z_]+)+$/.test(text) ||
        /^[a-z]+(?:[A-Z][A-Za-z0-9]*)+$/.test(text) ||
        uiLiterals.has(text) ||
        text.startsWith("(") ||
        /^[+-]?\d+(?:[.,]\d+)?$/.test(text)
    );
}

function sample(value) {
    return String(value ?? "").normalize("NFKC").replace(/\s+/g, " ").trim().slice(0, 60);
}

const FAKE_TRANSLATION_PATTERNS = [
    /中文说明[:：]/u,
    /คำอธิบายภาษาไทย[:：]/u,
    /\bBahasa Indonesia:\s*[A-Z]/u,
    /\bBahasa Melayu:\s*[A-Z]/u,
];
const VI_HEADING_LEAKS = /(?:Quy trình thao tác|Màn hình cần đọc|Lỗi cần tránh)/u;
const VIETNAMESE_LEAK = /(?:[ăđơưấầẩẫậắằẳẵặếềểễệốồổỗộớờởỡợứừửữựạảẹẻẽỉịọỏụủỳỵỷỹ]|(?:^|[^\p{L}])(?:và|của|được|không|trong|khi|nên|người|bài|màn hình|quy trình|thao tác|cần tránh)(?=$|[^\p{L}]))/iu;

function assertScriptI18n(where, value) {
    if (isSkippableTranslationValue(value.vi)) return;
    for (const lang of LANGS) {
        const text = String(value[lang] ?? "").normalize("NFKC");
        if (FAKE_TRANSLATION_PATTERNS.some((pattern) => pattern.test(text))) {
            throw new Error(`${where}.${lang} looks like a generated placeholder translation: "${sample(text)}"`);
        }
        if (lang !== "vi" && VI_HEADING_LEAKS.test(text)) {
            throw new Error(`${where}.${lang} contains an untranslated Vietnamese heading: "${sample(text)}"`);
        }
        if (lang !== "vi" && !isSkippableTranslationValue(text) && VIETNAMESE_LEAK.test(text)) {
            throw new Error(`${where}.${lang} contains Vietnamese prose: "${sample(text)}"`);
        }
        if (lang === "th" && /\p{Script=Han}/u.test(text)) {
            throw new Error(`${where}.${lang} contains Han characters inside Thai text: "${sample(text)}"`);
        }
    }
    if (!isSkippableTranslationValue(value.zh) && !/\p{Script=Han}/u.test(value.zh)) {
        throw new Error(`${where}.zh has no Han character: "${sample(value.zh)}"`);
    }
    if (!isSkippableTranslationValue(value.th) && !/\p{Script=Thai}/u.test(value.th)) {
        throw new Error(`${where}.th has no Thai character: "${sample(value.th)}"`);
    }
    for (const lang of ["fr", "es"]) {
        if (!isSkippableTranslationValue(value[lang]) && (
            String(value[lang]).normalize("NFKC").trim() === String(value.vi).normalize("NFKC").trim()
            || String(value[lang]).normalize("NFKC").trim() === String(value.en).normalize("NFKC").trim()
        )) {
            throw new Error(`${where}.${lang} matches a source language exactly: "${sample(value[lang])}"`);
        }
    }
}

function escapePgE(value) {
    return String(value)
        .replace(/\\/g, "\\\\")
        .replace(/\u0000/g, "")
        .replace(/\r\n/g, "\n")
        .replace(/\r/g, "\n")
        .replace(/\n/g, "\\n")
        .replace(/\t/g, "\\t")
        .replace(/'/g, "''");
}

function sqlText(value) {
    if (value == null) return "NULL";
    return `E'${escapePgE(value)}'`;
}

function sqlJson(value) {
    return `${sqlText(JSON.stringify(value))}::jsonb::text`;
}

function slugify(text) {
    return String(text)
        .normalize("NFD")
        .replace(/[\u0300-\u036f]/g, "")
        .replace(/đ/g, "d")
        .replace(/Đ/g, "d")
        .toLowerCase()
        .replace(/[^a-z0-9]+/g, "-")
        .replace(/^-+|-+$/g, "")
        .slice(0, 120);
}

function rows(values) {
    return values.map((value) => `    (${value.join(", ")})`).join(",\n");
}

function* articleLessons(course) {
    for (const [chapterIndex, chapter] of course.chapters.entries()) {
        for (const [lessonIndex, lesson] of chapter.lessons.entries()) {
            yield { chapter, chapterIndex, lesson, lessonIndex };
        }
    }
}

function* quizQuestions(course) {
    for (const [chapterIndex, chapter] of course.chapters.entries()) {
        for (const [questionIndex, question] of (chapter.quiz?.questions ?? []).entries()) {
            yield { chapter, chapterIndex, question, questionIndex };
        }
    }
}

function validateCourse(course) {
    if (!course || typeof course !== "object") throw new Error("content file must export an object");
    if (!course.role || !course.slug) throw new Error("role and slug are required");
    assertI18n("course.title", course.title);
    assertI18n("course.summary", course.summary);
    assertI18n("course.description", course.description);
    if (!Array.isArray(course.chapters) || course.chapters.length === 0) throw new Error("at least one chapter is required");

    for (const [chapterIndex, chapter] of course.chapters.entries()) {
        assertI18n(`chapters[${chapterIndex}].title`, chapter.title);
        if (!Array.isArray(chapter.lessons) || chapter.lessons.length === 0) throw new Error(`chapters[${chapterIndex}] needs lessons`);
        if (chapter.quiz && !chapter.quiz.questions?.length) throw new Error(`chapters[${chapterIndex}].quiz needs questions`);
        validateLessonAccess(`chapters[${chapterIndex}]`, chapter);

        for (const [lessonIndex, lesson] of chapter.lessons.entries()) {
            const base = `chapters[${chapterIndex}].lessons[${lessonIndex}]`;
            const lessonType = lesson.lessonType ?? "ARTICLE";
            if (!lesson.slug) throw new Error(`${base}.slug is required`);
            validateLessonAccess(base, lesson);
            assertI18n(`${base}.title`, lesson.title);
            assertI18n(`${base}.content`, lesson.content);
            if (lessonType === "PDF") {
                if (!Number.isFinite(Number(lesson.durationSec)) || Number(lesson.durationSec) < 0) throw new Error(`${base}.durationSec must be zero or positive`);
            } else {
                assertI18n(`${base}.practiceLabel`, lesson.practiceLabel);
                if (!lesson.practicePath) throw new Error(`${base}.practicePath is required`);
                if (!Number.isFinite(Number(lesson.durationSec)) || Number(lesson.durationSec) <= 0) throw new Error(`${base}.durationSec must be positive`);
            }
        }

        for (const [questionIndex, question] of (chapter.quiz?.questions ?? []).entries()) {
            const base = `chapters[${chapterIndex}].quiz.questions[${questionIndex}]`;
            assertI18n(`${base}.question`, question.question);
            assertI18n(`${base}.explanation`, question.explanation);
            if (!Array.isArray(question.options) || question.options.length !== 4) throw new Error(`${base}.options must have exactly 4 options`);
            const keys = new Set();
            let correct = 0;
            for (const [optionIndex, option] of question.options.entries()) {
                if (!option.key) throw new Error(`${base}.options[${optionIndex}].key is required`);
                if (keys.has(option.key)) throw new Error(`${base}.options duplicate key ${option.key}`);
                keys.add(option.key);
                if (option.correct === true) correct++;
                assertI18n(`${base}.options[${optionIndex}].text`, option.text);
            }
            if (correct !== 1) throw new Error(`${base}.options must have exactly 1 correct option`);
        }
    }
}

function requiredCapabilities(value) {
    if (value == null || value === "") return [];
    return Array.isArray(value) ? value : String(value).split(",").map((item) => item.trim()).filter(Boolean);
}

function validateLessonAccess(where, value) {
    const policy = value.accessPolicy ?? "INHERIT_COURSE";
    if (!LESSON_ACCESS_POLICIES.has(policy)) throw new Error(`${where}.accessPolicy is invalid: ${policy}`);
    for (const capability of requiredCapabilities(value.requiredCapabilities)) {
        if (!DELEGATED_CAPABILITIES.has(capability)) {
            throw new Error(`${where}.requiredCapabilities contains invalid capability: ${capability}`);
        }
    }
}

function capabilityCsv(value) {
    const capabilities = requiredCapabilities(value);
    return capabilities.length ? capabilities.join(",") : null;
}

function audienceRoles(course) {
    const roles = Array.isArray(course.audienceRoles) ? course.audienceRoles : [course.role];
    if (!roles.length || roles.some((role) => !String(role).trim())) throw new Error("audienceRoles must not be empty");
    return roles.map((role) => String(role).trim().toUpperCase()).join(",");
}

function optionsI18n(question) {
    const out = {};
    for (const option of question.options) out[`option.${option.key}`] = option.text;
    return out;
}

function optionsJson(question) {
    return question.options.map((option) => ({
        key: option.key,
        text: option.text.vi,
        correct: option.correct === true,
    }));
}

function hasLangText(expr) {
    return LANGS.map((lang) => `${expr} LIKE '%"${lang}"%'`).join(" AND ");
}

function courseAccessMode(course) {
    const accessMode = course.accessMode ?? "ROLE_LOCKED";
    if (!COURSE_ACCESS_MODES.has(accessMode)) {
        throw new Error(`${course.role}.${course.slug} has invalid accessMode: ${accessMode}`);
    }
    return accessMode;
}

function sqlAccessMode(accessMode) {
    return `'${accessMode}'`;
}

function buildSql(course) {
    validateCourse(course);

    const role = course.role.toUpperCase();
    const audience = audienceRoles(course);
    const accessMode = courseAccessMode(course);
    const prefix = `_${role.toLowerCase()}`;
    const chapters = course.chapters;
    const articleCount = [...articleLessons(course)].length;
    const quizCount = chapters.filter((chapter) => chapter.quiz?.questions?.length).length;
    const lessonCount = articleCount + quizCount;
    const questionCount = [...quizQuestions(course)].length;
    const estimatedMin = Math.max(1, Math.ceil([...articleLessons(course)].reduce((sum, { lesson }) => sum + Number(lesson.durationSec ?? 300), 0) / 60));

    const moduleRows = chapters.map((chapter, index) => [
        index + 1,
        sqlText(chapter.title.vi),
        sqlJson(chapter.title),
        sqlText(chapter.identityLessonSlug ?? null),
    ]);

    const lessonRows = [];
    for (const { chapterIndex, lesson, lessonIndex } of articleLessons(course)) {
        lessonRows.push([
            chapterIndex + 1,
            lessonIndex + 1,
            sqlText(lesson.slug),
            sqlText(lesson.title.vi),
            sqlJson(lesson.title),
            sqlText(lesson.lessonType ?? "ARTICLE"),
            sqlText(lesson.content.vi),
            sqlJson(lesson.content),
            sqlText(lesson.practicePath ?? null),
            sqlText(lesson.practiceLabel?.vi ?? null),
            lesson.practiceLabel ? sqlJson(lesson.practiceLabel) : "NULL",
            Number(lesson.durationSec ?? 0),
            sqlText(lesson.accessPolicy ?? "INHERIT_COURSE"),
            sqlText(capabilityCsv(lesson.requiredCapabilities)),
        ]);
    }
    for (const [chapterIndex, chapter] of chapters.entries()) {
        if (!chapter.quiz?.questions?.length) continue;
        const chapterSlug = chapter.slug ?? slugify(chapter.title.en || chapter.title.vi || `chapter-${chapterIndex + 1}`);
        lessonRows.push([
            chapterIndex + 1,
            chapter.lessons.length + 1,
            sqlText(`${chapterSlug}-check`),
            sqlText(QUIZ_TITLE.vi),
            sqlJson(QUIZ_TITLE),
            sqlText("QUIZ"),
            "NULL",
            "NULL",
            "NULL",
            "NULL",
            "NULL",
            0,
            sqlText(chapter.accessPolicy ?? "INHERIT_COURSE"),
            sqlText(capabilityCsv(chapter.requiredCapabilities)),
        ]);
    }

    const questionRows = [];
    for (const { chapterIndex, question, questionIndex } of quizQuestions(course)) {
        questionRows.push([
            chapterIndex + 1,
            questionIndex + 1,
            sqlText(question.question.vi),
            sqlJson(question.question),
            sqlJson(optionsJson(question)),
            sqlJson(optionsI18n(question)),
            sqlText(question.explanation.vi),
            sqlJson(question.explanation),
        ]);
    }
    const questionInsert = questionRows.length
        ? `INSERT INTO ${prefix}_questions (module_order, sort_order, question, question_i18n, options_json, options_i18n, explanation, explanation_i18n) VALUES
${rows(questionRows)};`
        : `-- Course has no chapter quiz; keep the temp table empty for the verification query.`;

    return `BEGIN;

CREATE TEMP TABLE ${prefix}_schema_guard (
    academy_tables_ready BOOLEAN NOT NULL,
    options_i18n_ready BOOLEAN NOT NULL,
    lesson_access_ready BOOLEAN NOT NULL,
    CONSTRAINT ${role.toLowerCase()}_tables_must_exist CHECK (academy_tables_ready),
    CONSTRAINT ${role.toLowerCase()}_options_i18n_must_exist CHECK (options_i18n_ready),
    CONSTRAINT ${role.toLowerCase()}_lesson_access_must_exist CHECK (lesson_access_ready)
) ON COMMIT DROP;
INSERT INTO ${prefix}_schema_guard
SELECT to_regclass('academy_courses') IS NOT NULL
       AND to_regclass('academy_quiz_questions') IS NOT NULL,
       EXISTS (
           SELECT 1 FROM information_schema.columns
           WHERE table_schema = current_schema()
             AND table_name = 'academy_quiz_questions'
             AND column_name = 'options_i18n'
       ),
       (SELECT COUNT(*) = 2 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'academy_lessons'
          AND column_name IN ('access_policy', 'required_capabilities'));

CREATE TEMP TABLE ${prefix}_courses (
    slug TEXT PRIMARY KEY, level TEXT NOT NULL, sort_order INTEGER NOT NULL,
    estimated_min INTEGER NOT NULL, lesson_count INTEGER NOT NULL, publish BOOLEAN NOT NULL,
    title TEXT NOT NULL, title_i18n TEXT NOT NULL, summary TEXT, summary_i18n TEXT,
    description TEXT, description_i18n TEXT, cover_image_url TEXT
) ON COMMIT DROP;
INSERT INTO ${prefix}_courses (slug, level, sort_order, estimated_min, lesson_count, publish, title, title_i18n, summary, summary_i18n, description, description_i18n, cover_image_url) VALUES
${rows([[
        sqlText(course.slug),
        sqlText(course.level ?? "BEGINNER"),
        Number(course.sortOrder ?? SORT_ORDER[role] ?? 100),
        estimatedMin,
        lessonCount,
        "TRUE",
        sqlText(course.title.vi),
        sqlJson(course.title),
        sqlText(course.summary.vi),
        sqlJson(course.summary),
        sqlText(course.description.vi),
        sqlJson(course.description),
        sqlText(course.coverImageUrl ?? null),
]])};

INSERT INTO academy_courses AS existing (
    slug, title, title_i18n, summary, summary_i18n, description, description_i18n,
    cover_image_url, audience_roles, level, source_lang, partner_id, is_published, is_mandatory,
    estimated_min, lesson_count, sort_order, access_mode, created_at, updated_at
)
SELECT slug, title, title_i18n, summary, summary_i18n, description, description_i18n,
       cover_image_url, ${sqlText(audience)}, level, 'vi', NULL, publish, FALSE,
       estimated_min, lesson_count, sort_order, ${sqlAccessMode(accessMode)}, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM ${prefix}_courses
ON CONFLICT (slug) DO UPDATE SET
    title = EXCLUDED.title, title_i18n = EXCLUDED.title_i18n,
    summary = EXCLUDED.summary, summary_i18n = EXCLUDED.summary_i18n,
    description = EXCLUDED.description, description_i18n = EXCLUDED.description_i18n,
    cover_image_url = EXCLUDED.cover_image_url,
    audience_roles = ${sqlText(audience)}, level = EXCLUDED.level, source_lang = 'vi',
    partner_id = NULL, is_published = EXCLUDED.is_published, is_mandatory = FALSE,
    estimated_min = EXCLUDED.estimated_min, lesson_count = EXCLUDED.lesson_count,
    sort_order = EXCLUDED.sort_order, access_mode = ${sqlAccessMode(accessMode)}, updated_at = CURRENT_TIMESTAMP;

CREATE TEMP TABLE ${prefix}_modules (
    module_order INTEGER PRIMARY KEY, title TEXT NOT NULL, title_i18n TEXT NOT NULL,
    identity_lesson_slug TEXT
) ON COMMIT DROP;
INSERT INTO ${prefix}_modules (module_order, title, title_i18n, identity_lesson_slug) VALUES
${rows(moduleRows)};

-- Some courses intentionally reorder existing chapters. Because academy_modules
-- has no stable slug, use an opt-in lesson identity to move the existing module
-- before stale cleanup. This preserves lesson IDs, video URLs and user progress.
UPDATE academy_modules AS module SET
    sort_order = seed.module_order, updated_at = CURRENT_TIMESTAMP
FROM ${prefix}_modules seed
CROSS JOIN ${prefix}_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
WHERE seed.identity_lesson_slug IS NOT NULL
  AND module.course_id = course.id
  AND module.sort_order <> seed.module_order
  AND EXISTS (
      SELECT 1 FROM academy_lessons identity_lesson
      WHERE identity_lesson.module_id = module.id
        AND identity_lesson.slug = seed.identity_lesson_slug
  );

UPDATE academy_modules AS module SET
    title = seed.title, title_i18n = seed.title_i18n, updated_at = CURRENT_TIMESTAMP
FROM ${prefix}_modules seed
CROSS JOIN ${prefix}_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
WHERE module.id = (
    SELECT candidate.id FROM academy_modules candidate
    WHERE candidate.course_id = course.id AND candidate.sort_order = seed.module_order
    ORDER BY candidate.id LIMIT 1
);
INSERT INTO academy_modules (course_id, title, title_i18n, sort_order, created_at, updated_at)
SELECT course.id, seed.title, seed.title_i18n, seed.module_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM ${prefix}_modules seed
CROSS JOIN ${prefix}_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
WHERE NOT EXISTS (
    SELECT 1 FROM academy_modules module
    WHERE module.course_id = course.id AND module.sort_order = seed.module_order
);

CREATE TEMP TABLE ${prefix}_lessons (
    module_order INTEGER NOT NULL, sort_order INTEGER NOT NULL,
    slug TEXT NOT NULL, title TEXT NOT NULL, title_i18n TEXT NOT NULL, lesson_type TEXT NOT NULL,
    content_html TEXT, content_html_i18n TEXT,
    practice_path TEXT, practice_label TEXT, practice_label_i18n TEXT, duration_sec INTEGER NOT NULL,
    access_policy TEXT NOT NULL, required_capabilities TEXT
) ON COMMIT DROP;
INSERT INTO ${prefix}_lessons (module_order, sort_order, slug, title, title_i18n, lesson_type, content_html, content_html_i18n, practice_path, practice_label, practice_label_i18n, duration_sec, access_policy, required_capabilities) VALUES
${rows(lessonRows)};

CREATE TEMP TABLE ${prefix}_stale_lessons AS
SELECT lesson.id AS lesson_id
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
CROSS JOIN ${prefix}_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug AND course.id = module.course_id
WHERE NOT EXISTS (
    SELECT 1 FROM ${prefix}_lessons seed
    WHERE seed.slug = lesson.slug
      AND seed.module_order = module.sort_order
);

DELETE FROM academy_lessons lesson
USING ${prefix}_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

-- A compacted course can have fewer chapters than an earlier seed. Remove only
-- modules that no longer have a matching seeded order for this exact course;
-- their stale lessons were removed above, including dependent progress/quizzes.
DELETE FROM academy_modules module
USING academy_courses course, ${prefix}_courses course_seed
WHERE course.slug = course_seed.slug
  AND module.course_id = course.id
  AND NOT EXISTS (
      SELECT 1 FROM ${prefix}_modules seed
      WHERE seed.module_order = module.sort_order
  );

INSERT INTO academy_lessons AS existing (
    module_id, slug, title, title_i18n, lesson_type, content_html, content_html_i18n,
    video_url, attachment_id, practice_path, practice_label, practice_label_i18n,
    duration_sec, is_free_preview, sort_order, access_policy, required_capabilities, created_at, updated_at
)
SELECT module.id, seed.slug, seed.title, seed.title_i18n,
       seed.lesson_type, seed.content_html, seed.content_html_i18n,
       NULL, NULL, seed.practice_path, seed.practice_label, seed.practice_label_i18n,
       seed.duration_sec, FALSE, seed.sort_order, seed.access_policy, seed.required_capabilities,
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM ${prefix}_lessons seed
CROSS JOIN ${prefix}_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
JOIN academy_modules module ON module.id = (
    SELECT candidate.id FROM academy_modules candidate
    WHERE candidate.course_id = course.id AND candidate.sort_order = seed.module_order
    ORDER BY candidate.id LIMIT 1
)
ON CONFLICT (module_id, slug) DO UPDATE SET
    title = EXCLUDED.title, title_i18n = EXCLUDED.title_i18n,
    lesson_type = EXCLUDED.lesson_type, content_html = EXCLUDED.content_html,
    content_html_i18n = EXCLUDED.content_html_i18n,
    practice_path = EXCLUDED.practice_path, practice_label = EXCLUDED.practice_label,
    practice_label_i18n = EXCLUDED.practice_label_i18n,
    duration_sec = EXCLUDED.duration_sec, sort_order = EXCLUDED.sort_order,
    access_policy = EXCLUDED.access_policy, required_capabilities = EXCLUDED.required_capabilities,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO academy_quizzes AS existing (lesson_id, course_id, pass_score, max_attempts, created_at, updated_at)
SELECT lesson.id, NULL, 70, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM academy_lessons lesson
JOIN ${prefix}_lessons seed ON seed.slug = lesson.slug AND seed.lesson_type = 'QUIZ'
JOIN academy_modules module ON module.id = lesson.module_id AND module.sort_order = seed.module_order
CROSS JOIN ${prefix}_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug AND course.id = module.course_id
ON CONFLICT (lesson_id) DO UPDATE SET
    course_id = NULL, pass_score = 70, max_attempts = 0, updated_at = CURRENT_TIMESTAMP;

CREATE TEMP TABLE ${prefix}_questions (
    module_order INTEGER NOT NULL, sort_order INTEGER NOT NULL,
    question TEXT NOT NULL, question_i18n TEXT NOT NULL,
    options_json TEXT NOT NULL, options_i18n TEXT NOT NULL,
    explanation TEXT, explanation_i18n TEXT NOT NULL
) ON COMMIT DROP;
${questionInsert}

CREATE TEMP TABLE ${prefix}_target_quizzes AS
SELECT quiz.id AS quiz_id, module.sort_order AS module_order
FROM academy_quizzes quiz
JOIN academy_lessons lesson ON lesson.id = quiz.lesson_id AND lesson.lesson_type = 'QUIZ'
JOIN academy_modules module ON module.id = lesson.module_id
CROSS JOIN ${prefix}_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug AND course.id = module.course_id;

DELETE FROM academy_quiz_questions question
USING ${prefix}_target_quizzes target
WHERE question.quiz_id = target.quiz_id
  AND (
      question.question_i18n IS NULL OR question.question_i18n IS NOT JSON OBJECT
      OR question.explanation_i18n IS NULL OR question.explanation_i18n IS NOT JSON OBJECT
      OR question.options_json IS NULL OR question.options_json IS NOT JSON ARRAY
      OR question.options_i18n IS NULL OR question.options_i18n IS NOT JSON OBJECT
  );

DELETE FROM academy_quiz_questions question
USING ${prefix}_target_quizzes target
WHERE question.quiz_id = target.quiz_id
  AND NOT EXISTS (
      SELECT 1 FROM ${prefix}_questions seed
      WHERE seed.module_order = target.module_order
        AND seed.sort_order = question.sort_order
  );

DELETE FROM academy_quiz_questions duplicate
USING ${prefix}_target_quizzes target
WHERE duplicate.quiz_id = target.quiz_id
  AND EXISTS (
      SELECT 1
      FROM academy_quiz_questions keeper
      WHERE keeper.quiz_id = duplicate.quiz_id
        AND keeper.sort_order = duplicate.sort_order
        AND keeper.id < duplicate.id
  );

UPDATE academy_quiz_questions AS question SET
    question = seed.question, question_i18n = seed.question_i18n,
    options_json = seed.options_json, options_i18n = seed.options_i18n,
    explanation = seed.explanation, explanation_i18n = seed.explanation_i18n,
    updated_at = CURRENT_TIMESTAMP
FROM ${prefix}_questions seed
CROSS JOIN ${prefix}_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
JOIN academy_modules module ON module.course_id = course.id AND module.sort_order = seed.module_order
JOIN academy_lessons lesson ON lesson.module_id = module.id AND lesson.lesson_type = 'QUIZ'
JOIN academy_quizzes quiz ON quiz.lesson_id = lesson.id
WHERE question.id = (
    SELECT candidate.id FROM academy_quiz_questions candidate
    WHERE candidate.quiz_id = quiz.id AND candidate.sort_order = seed.sort_order
    ORDER BY candidate.id LIMIT 1
);
INSERT INTO academy_quiz_questions (
    quiz_id, question, question_i18n, options_json, options_i18n,
    explanation, explanation_i18n, sort_order, created_at, updated_at
)
SELECT quiz.id, seed.question, seed.question_i18n, seed.options_json, seed.options_i18n,
       seed.explanation, seed.explanation_i18n, seed.sort_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM ${prefix}_questions seed
CROSS JOIN ${prefix}_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
JOIN academy_modules module ON module.course_id = course.id AND module.sort_order = seed.module_order
JOIN academy_lessons lesson ON lesson.module_id = module.id AND lesson.lesson_type = 'QUIZ'
JOIN academy_quizzes quiz ON quiz.lesson_id = lesson.id
WHERE NOT EXISTS (
    SELECT 1 FROM academy_quiz_questions question
    WHERE question.quiz_id = quiz.id AND question.sort_order = seed.sort_order
);

CREATE TEMP TABLE ${prefix}_verify (
    courses INT CHECK(courses=${1}),
    modules INT CHECK(modules=${chapters.length}),
    lessons INT CHECK(lessons=${lessonCount}),
    quizzes INT CHECK(quizzes=${quizCount}),
    questions INT CHECK(questions=${questionCount}),
    invalid_json INT CHECK(invalid_json=0),
    invalid_i18n INT CHECK(invalid_i18n=0),
    invalid_option_keys INT CHECK(invalid_option_keys=0),
    invalid_access INT CHECK(invalid_access=0)
) ON COMMIT DROP;
INSERT INTO ${prefix}_verify
SELECT
    (SELECT COUNT(*) FROM academy_courses c JOIN ${prefix}_courses s ON s.slug=c.slug),
    (SELECT COUNT(*) FROM academy_modules m JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug),
    (SELECT COUNT(*) FROM academy_lessons l JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug),
    (SELECT COUNT(*) FROM academy_quizzes q JOIN academy_lessons l ON l.id=q.lesson_id JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug WHERE q.course_id IS NULL),
    (SELECT COUNT(*) FROM academy_quiz_questions x JOIN academy_quizzes q ON q.id=x.quiz_id JOIN academy_lessons l ON l.id=q.lesson_id JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug),
    (SELECT COUNT(*) FROM (
        SELECT 'c'||c.id ref FROM academy_courses c JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE c.title_i18n IS NULL OR c.title_i18n IS NOT JSON OBJECT
           OR c.summary_i18n IS NULL OR c.summary_i18n IS NOT JSON OBJECT
           OR c.description_i18n IS NULL OR c.description_i18n IS NOT JSON OBJECT
        UNION ALL
        SELECT 'm'||m.id FROM academy_modules m JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE m.title_i18n IS NULL OR m.title_i18n IS NOT JSON OBJECT
        UNION ALL
        SELECT 'l'||l.id FROM academy_lessons l JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE l.title_i18n IS NULL OR l.title_i18n IS NOT JSON OBJECT
           OR (l.lesson_type <> 'QUIZ' AND (l.content_html_i18n IS NULL OR l.content_html_i18n IS NOT JSON OBJECT))
           OR (l.practice_label IS NOT NULL AND (l.practice_label_i18n IS NULL OR l.practice_label_i18n IS NOT JSON OBJECT))
        UNION ALL
        SELECT 'q'||q.id FROM academy_quiz_questions q JOIN academy_quizzes z ON z.id=q.quiz_id JOIN academy_lessons l ON l.id=z.lesson_id JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE q.question_i18n IS NULL OR q.question_i18n IS NOT JSON OBJECT
           OR q.explanation_i18n IS NULL OR q.explanation_i18n IS NOT JSON OBJECT
           OR q.options_json IS NULL OR q.options_json IS NOT JSON ARRAY
           OR q.options_i18n IS NULL OR q.options_i18n IS NOT JSON OBJECT
    ) invalid_json),
    (SELECT COUNT(*) FROM (
        SELECT 'c'||c.id ref FROM academy_courses c JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE NOT(${hasLangText("c.title_i18n")})
           OR NOT(${hasLangText("c.summary_i18n")})
           OR NOT(${hasLangText("c.description_i18n")})
        UNION ALL
        SELECT 'm'||m.id FROM academy_modules m JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE NOT(${hasLangText("m.title_i18n")})
        UNION ALL
        SELECT 'l'||l.id FROM academy_lessons l JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE NOT(${hasLangText("l.title_i18n")})
           OR (l.lesson_type <> 'QUIZ' AND NOT(${hasLangText("l.content_html_i18n")}))
           OR (l.practice_label IS NOT NULL AND NOT(${hasLangText("l.practice_label_i18n")}))
        UNION ALL
        SELECT 'q'||q.id FROM academy_quiz_questions q JOIN academy_quizzes z ON z.id=q.quiz_id JOIN academy_lessons l ON l.id=z.lesson_id JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE NOT(${hasLangText("q.question_i18n")})
           OR NOT(${hasLangText("q.explanation_i18n")})
           OR NOT(${hasLangText("q.options_i18n")})
    ) invalid),
    (SELECT COUNT(*) FROM academy_quiz_questions q
        JOIN academy_quizzes z ON z.id=q.quiz_id
        JOIN academy_lessons l ON l.id=z.lesson_id
        JOIN academy_modules m ON m.id=l.module_id
        JOIN academy_courses c ON c.id=m.course_id
        JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE q.options_json IS NOT JSON ARRAY
           OR q.options_i18n IS NOT JSON OBJECT
           OR EXISTS (
                SELECT 1
                FROM jsonb_array_elements(
                    CASE WHEN q.options_json IS JSON ARRAY THEN q.options_json::jsonb ELSE '[]'::jsonb END
                ) opt
                WHERE POSITION(('"option.' || (opt->>'key') || '"') IN q.options_i18n) = 0
            )
    ),
    (SELECT COUNT(*) FROM academy_lessons l
        JOIN academy_modules m ON m.id=l.module_id
        JOIN academy_courses c ON c.id=m.course_id
        JOIN ${prefix}_courses s ON s.slug=c.slug
        WHERE l.access_policy NOT IN (
            'INHERIT_COURSE', 'ROOT_COMMON', 'CENTER_ROOT', 'CENTER_SELF_SERVICE', 'CENTER_HYPER',
            'COMPLEX_ROOT', 'HYPER_ROOT', 'WEBSITE_ROOT'
        ) OR EXISTS (
            SELECT 1 FROM unnest(string_to_array(COALESCE(l.required_capabilities, ''), ',')) capability
            WHERE trim(capability) <> '' AND trim(capability) NOT IN (
                'MANAGE_STUDENTS', 'MANAGE_STAFF', 'MANAGE_RECRUITMENT', 'MANAGE_BANK_ACCOUNTS',
                'PREPARE_BRANCH_PAYROLL', 'MANAGE_NOTIFICATIONS', 'MANAGE_REPORTS',
                'MANAGE_CERTIFICATES', 'MANAGE_MOOVPASS'
            )
        )
    );
SELECT 'Academy ${role} seed OK' AS status, courses, modules, lessons, quizzes, questions,
       invalid_json, invalid_i18n, invalid_option_keys, invalid_access
FROM ${prefix}_verify;

COMMIT;
`;
}

async function emitRole(roleArg) {
    const role = roleArg.toLowerCase();
    const contentPath = join(CONTENT_DIR, `${role}.mjs`);
    const mod = await import(pathToFileURL(contentPath).href + `?t=${Date.now()}`);
    const course = process.env.ACADEMY_SKIP_TRANSLATIONS === "1"
        ? mod.default
        : applyAcademyTranslations(mod.default, role);
    const sql = buildSql(course);
    mkdirSync(SEED_DIR, { recursive: true });
    const seedRole = role.replace(/-/g, "_");
    const outPath = join(SEED_DIR, `${SEED_PREFIX}${seedRole}_courses_quizzes.sql`);
    writeFileSync(outPath, sql, "utf8");
    console.log(`emitted ${outPath}`);
}

async function main() {
    const roles = process.argv.slice(2);
    if (!roles.length) throw new Error("Usage: node scripts/academy/emit-seed.mjs <role> [role...]");
    for (const role of roles) await emitRole(role);
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
    main().catch((error) => {
        console.error(error.stack || error.message);
        process.exit(1);
    });
}
