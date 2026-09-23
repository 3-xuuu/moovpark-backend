import { readdirSync } from "node:fs";
import { basename, join } from "node:path";
import { pathToFileURL } from "node:url";
import { ACADEMY_LANGS, applyAcademyTranslations } from "./academy-i18n.mjs";

const CONTENT_DIR = join(import.meta.dirname, "content");
const LANGS = ACADEMY_LANGS;
const LESSON_ACCESS_POLICIES = new Set([
    "INHERIT_COURSE", "ROOT_COMMON", "CENTER_ROOT", "CENTER_SELF_SERVICE", "CENTER_HYPER",
    "COMPLEX_ROOT", "HYPER_ROOT", "WEBSITE_ROOT",
]);
const DELEGATED_CAPABILITIES = new Set([
    "MANAGE_STUDENTS", "MANAGE_STAFF", "MANAGE_RECRUITMENT", "MANAGE_BANK_ACCOUNTS",
    "PREPARE_BRANCH_PAYROLL", "MANAGE_NOTIFICATIONS", "MANAGE_REPORTS",
    "MANAGE_CERTIFICATES", "MANAGE_MOOVPASS",
]);

function fail(errors, where, message) {
    errors.push(`${where}: ${message}`);
}

function warn(warnings, where, message) {
    warnings.push(`${where}: ${message}`);
}

function hasAllLangs(value) {
    return value && typeof value === "object" && LANGS.every((lang) => typeof value[lang] === "string" && value[lang].trim());
}

function assertLessonAccess(errors, where, value) {
    const policy = value?.accessPolicy ?? "INHERIT_COURSE";
    if (!LESSON_ACCESS_POLICIES.has(policy)) fail(errors, where("accessPolicy"), `invalid policy ${policy}`);
    const capabilities = Array.isArray(value?.requiredCapabilities)
        ? value.requiredCapabilities
        : String(value?.requiredCapabilities ?? "").split(",").map((item) => item.trim()).filter(Boolean);
    for (const capability of capabilities) {
        if (!DELEGATED_CAPABILITIES.has(capability)) {
            fail(errors, where("requiredCapabilities"), `invalid capability ${capability}`);
        }
    }
}

function assertI18n(errors, where, value) {
    if (!hasAllLangs(value)) fail(errors, where, `missing one of ${LANGS.join("/")}`);
}

function sample(value) {
    return String(value ?? "").normalize("NFKC").replace(/\s+/g, " ").trim().slice(0, 60);
}

function comparable(value) {
    return String(value ?? "").normalize("NFKC").replace(/\s+/g, " ").trim();
}

function sameText(a, b) {
    return comparable(a) === comparable(b);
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

function translationError(role, path, lang, reason, value) {
    return `role=${role} field=${path} lang=${lang} ${reason}: "${sample(value)}"`;
}

const FAKE_TRANSLATION_PATTERNS = [
    /中文说明[:：]/u,
    /คำอธิบายภาษาไทย[:：]/u,
    /\bBahasa Indonesia:\s*[A-Z]/u,
    /\bBahasa Melayu:\s*[A-Z]/u,
];

const ENGLISH_LEAK_WORDS = /\b(?:the|and|or|to|from|with|without|screen|route|current|source|what|how|where|who|which|only|open|create|update|delete|manage|confirm|payment|registration|leaderboard|workload|webhook|token|owner-only|permission|guard)\b/giu;
const VI_HEADING_LEAKS = /(?:Quy trình thao tác|Màn hình cần đọc|Lỗi cần tránh)/u;
const VIETNAMESE_LEAK = /(?:[ăđơưấầẩẫậắằẳẵặếềểễệốồổỗộớờởỡợứừửữựạảẹẻẽỉịọỏụủỳỵỷỹ]|(?:^|[^\p{L}])(?:và|của|được|không|trong|khi|nên|người|bài|màn hình|quy trình|thao tác|cần tránh)(?=$|[^\p{L}]))/iu;

function assertNoFakeTranslationMarkers(errors, role, where, path, value) {
    if (!value || typeof value !== "object") return;
    for (const lang of LANGS) {
        const text = String(value[lang] ?? "").normalize("NFKC");
        if (FAKE_TRANSLATION_PATTERNS.some((pattern) => pattern.test(text))) {
            fail(errors, where(path), translationError(role, path, lang, "looks like a generated placeholder translation", text));
        }
        if (lang !== "vi" && VI_HEADING_LEAKS.test(text)) {
            fail(errors, where(path), translationError(role, path, lang, "contains an untranslated Vietnamese heading", text));
        }
        if (lang === "th" && /\p{Script=Han}/u.test(text)) {
            fail(errors, where(path), translationError(role, path, lang, "contains Han characters inside Thai text", text));
        }
    }
}

function englishLeakScore(text) {
    const matches = String(text ?? "").normalize("NFKC").match(ENGLISH_LEAK_WORDS) ?? [];
    return matches.length;
}

function assertRealTranslation(errors, warnings, stats, role, where, path, value) {
    if (!hasAllLangs(value) || isSkippableTranslationValue(value.vi)) return;

    const en = value.en ?? "";
    const zh = value.zh ?? "";
    const th = value.th ?? "";
    const id = value.id ?? "";
    const ms = value.ms ?? "";
    const fr = value.fr ?? "";
    const es = value.es ?? "";

    if (!isSkippableTranslationValue(en) && sameText(en, value.vi)) {
        fail(errors, where(path), translationError(role, path, "en", "matches vi exactly", en));
    }
    if (!isSkippableTranslationValue(zh) && !/\p{Script=Han}/u.test(zh)) {
        fail(errors, where(path), translationError(role, path, "zh", "has no Han character", zh));
    }
    if (!isSkippableTranslationValue(th) && !/\p{Script=Thai}/u.test(th)) {
        fail(errors, where(path), translationError(role, path, "th", "has no Thai character", th));
    }
    if (!isSkippableTranslationValue(id) && !isSkippableTranslationValue(en) && sameText(id, en)) {
        fail(errors, where(path), translationError(role, path, "id", "matches en exactly", id));
    }
    if (!isSkippableTranslationValue(ms) && !isSkippableTranslationValue(en) && sameText(ms, en)) {
        fail(errors, where(path), translationError(role, path, "ms", "matches en exactly", ms));
    }
    if (!isSkippableTranslationValue(fr) && (sameText(fr, value.vi) || sameText(fr, en))) {
        fail(errors, where(path), translationError(role, path, "fr", "matches a source language exactly", fr));
    }
    if (!isSkippableTranslationValue(es) && (sameText(es, value.vi) || sameText(es, en))) {
        fail(errors, where(path), translationError(role, path, "es", "matches a source language exactly", es));
    }
    for (const lang of LANGS.filter((candidate) => candidate !== "vi")) {
        const text = value[lang] ?? "";
        if (!isSkippableTranslationValue(text) && VIETNAMESE_LEAK.test(text)) {
            fail(errors, where(path), translationError(role, path, lang, "contains Vietnamese prose", text));
        }
    }
    assertNoFakeTranslationMarkers(errors, role, where, path, value);
    for (const lang of ["zh", "th"]) {
        const text = value[lang] ?? "";
        if (!isSkippableTranslationValue(text) && englishLeakScore(text) >= 6) {
            fail(errors, where(path), translationError(role, path, lang, "contains too many untranslated English control words", text));
        }
    }

    stats.msIdComparable++;
    if (!isSkippableTranslationValue(ms) && !isSkippableTranslationValue(id) && sameText(ms, id)) stats.msIdSame++;
}

function words(text) {
    return String(text ?? "")
        .normalize("NFKC")
        .toLowerCase()
        .replace(/[^\p{L}\p{N}]+/gu, " ")
        .trim()
        .split(/\s+/)
        .filter(Boolean);
}

function shingles(text, size = 5) {
    const tokens = words(text);
    const out = new Set();
    for (let i = 0; i <= tokens.length - size; i++) out.add(tokens.slice(i, i + size).join(" "));
    return out;
}

function jaccard(a, b) {
    if (!a.size && !b.size) return 1;
    let intersection = 0;
    for (const item of a) if (b.has(item)) intersection++;
    return intersection / (a.size + b.size - intersection);
}

function normalizeUniq(text) {
    return String(text ?? "").normalize("NFKC").toLowerCase().replace(/\s+/g, " ").trim();
}

function sentenceKey(text) {
    return String(text ?? "")
        .normalize("NFKC")
        .toLowerCase()
        .replace(/[^\p{L}\p{N}\s]+/gu, " ")
        .replace(/\s+/g, " ")
        .trim();
}

function sentences(text) {
    return String(text ?? "")
        .replace(/```[\s\S]*?```/g, " ")
        .split(/[.!?。！？\n]+/u)
        .map(sentenceKey)
        .filter((sentence) => words(sentence).length >= 8);
}

function badHeading(line) {
    if (!/^#{2,3} /.test(line)) return false;
    const heading = line.replace(/^#{2,3} /, "").trim();
    const withoutLeadingNumber = heading.replace(/^\d+\.\s+/, "");
    return heading.length > 120 || /[.!?。！？]/u.test(withoutLeadingNumber.slice(1, -1));
}

function hasRepeatedAdjacentWord(text) {
    return /\b(\p{Lu}\p{L}+)[ \t]+\1\b/u.test(String(text ?? ""));
}

function* lessonsOf(course) {
    for (const [chapterIndex, chapter] of (course.chapters ?? []).entries()) {
        for (const [lessonIndex, lesson] of (chapter.lessons ?? []).entries()) {
            yield { chapter, chapterIndex, lesson, lessonIndex };
        }
    }
}

function* questionsOf(course) {
    for (const [chapterIndex, chapter] of (course.chapters ?? []).entries()) {
        for (const [questionIndex, question] of (chapter.quiz?.questions ?? []).entries()) {
            yield { chapter, chapterIndex, question, questionIndex };
        }
    }
}

function crossRoleDuplicateErrors(courses) {
    const records = [];
    for (const { course, source } of courses) {
        for (const { lesson } of lessonsOf(course)) {
            if ((lesson.lessonType ?? "ARTICLE") === "PDF") continue;
            records.push({
                role: String(course.role ?? basename(source, ".mjs")).toUpperCase(),
                source,
                slug: lesson.slug,
                shingles: shingles(lesson.content?.vi ?? ""),
            });
        }
    }

    const errors = [];
    for (let i = 0; i < records.length; i++) {
        for (let j = i + 1; j < records.length; j++) {
            if (records[i].role === records[j].role) continue;
            const score = jaccard(records[i].shingles, records[j].shingles);
            if (score > 0.4) {
                errors.push(
                    `${records[i].role}/${records[i].slug} and ${records[j].role}/${records[j].slug} are ${(score * 100).toFixed(1)}% similar`
                );
            }
        }
    }
    return errors;
}

export function auditCourse(course, source = course.role ?? "UNKNOWN") {
    const errors = [];
    const warnings = [];
    const translationStats = { msIdComparable: 0, msIdSame: 0 };
    const role = String(course?.role ?? basename(source, ".mjs")).toUpperCase();
    const where = (path) => `${source}.${path}`;

    if (!course || typeof course !== "object") fail(errors, source, "default export must be an object");
    assertI18n(errors, where("title"), course.title);
    assertI18n(errors, where("summary"), course.summary);
    assertI18n(errors, where("description"), course.description);
    assertRealTranslation(errors, warnings, translationStats, role, where, "title", course.title);
    assertRealTranslation(errors, warnings, translationStats, role, where, "summary", course.summary);
    assertRealTranslation(errors, warnings, translationStats, role, where, "description", course.description);
    if (!course.role || !course.slug) fail(errors, source, "role and slug are required");
    if (!Array.isArray(course.chapters) || course.chapters.length === 0) fail(errors, where("chapters"), "at least one sample chapter is required");

    const lessonEntries = [...lessonsOf(course)];
    const questionEntries = [...questionsOf(course)];
    if (lessonEntries.length === 0) fail(errors, where("chapters"), "at least one sample lesson is required");

    for (const { chapter, chapterIndex } of (course.chapters ?? []).map((chapter, chapterIndex) => ({ chapter, chapterIndex }))) {
        assertI18n(errors, where(`chapters[${chapterIndex}].title`), chapter.title);
        assertRealTranslation(errors, warnings, translationStats, role, where, `chapters[${chapterIndex}].title`, chapter.title);
        if (chapter.quiz && !chapter.quiz.questions?.length) fail(errors, where(`chapters[${chapterIndex}].quiz.questions`), "quiz needs questions");
        assertLessonAccess(errors, (field) => where(`chapters[${chapterIndex}].${field}`), chapter);
    }

    for (const { lesson, chapterIndex, lessonIndex } of lessonEntries) {
        const base = `chapters[${chapterIndex}].lessons[${lessonIndex}]`;
        const lessonType = lesson.lessonType ?? "ARTICLE";
        const needsPractice = lessonType !== "PDF";
        if (!lesson.slug) fail(errors, where(`${base}.slug`), "slug is required");
        assertLessonAccess(errors, (field) => where(`${base}.${field}`), lesson);
        assertI18n(errors, where(`${base}.title`), lesson.title);
        assertI18n(errors, where(`${base}.content`), lesson.content);
        assertRealTranslation(errors, warnings, translationStats, role, where, `${base}.title`, lesson.title);
        assertRealTranslation(errors, warnings, translationStats, role, where, `${base}.content`, lesson.content);
        if (needsPractice) {
            assertI18n(errors, where(`${base}.practiceLabel`), lesson.practiceLabel);
            assertRealTranslation(errors, warnings, translationStats, role, where, `${base}.practiceLabel`, lesson.practiceLabel);
            if (!lesson.practicePath) fail(errors, where(`${base}.practicePath`), "practicePath is required");
        }
        if (!Number.isFinite(Number(lesson.durationSec)) || Number(lesson.durationSec) < 0 || (needsPractice && Number(lesson.durationSec) <= 0)) {
            fail(errors, where(`${base}.durationSec`), needsPractice ? "durationSec must be positive" : "durationSec must be zero or positive");
        }

        const vi = lesson.content?.vi ?? "";
        if (vi.length < 400) fail(errors, where(`${base}.content.vi`), `too short: ${vi.length} < 400`);
        for (const lang of LANGS) {
            const content = lesson.content?.[lang] ?? "";
            const lines = content.split(/\r?\n/);
            if (!lines.some((line) => line.startsWith("## "))) fail(errors, where(`${base}.content.${lang}`), "needs a line starting with ## ");
            if (!lines.some((line) => line.startsWith("### "))) fail(errors, where(`${base}.content.${lang}`), "needs a line starting with ### ");
            for (const line of lines) {
                if (badHeading(line)) fail(errors, where(`${base}.content.${lang}`), `bad heading: ${line}`);
            }
            if (hasRepeatedAdjacentWord(content)) fail(errors, where(`${base}.content.${lang}`), "has repeated adjacent word");
            if (["fr", "es"].includes(lang)) {
                const viContent = lesson.content?.vi ?? "";
                const structureChecks = [
                    ["H2/H3 headings", /^#{2,3}\s/gmu],
                    ["bullet rows", /^\s*[-*]\s/gmu],
                    ["numbered rows", /^\s*\d+\.\s/gmu],
                    ["backticks", /`/gu],
                ];
                for (const [label, pattern] of structureChecks) {
                    const expected = viContent.match(pattern)?.length ?? 0;
                    const actual = content.match(pattern)?.length ?? 0;
                    if (actual !== expected) {
                        fail(errors, where(`${base}.content.${lang}`), `${label} differs from vi: expected ${expected}, got ${actual}`);
                    }
                }
            }
        }
    }

    const practiceLessons = lessonEntries.filter(({ lesson }) => (lesson.lessonType ?? "ARTICLE") !== "PDF");
    // Consolidated staff courses intentionally use one VIDEO per workflow group.
    // HR and Gate Scanner legitimately record multiple videos on the same single
    // route, while the detailed per-section paths live in the recording script.
    // Keep the old anti-placeholder heuristic for ARTICLE-style courses only.
    const articlePracticeLessons = practiceLessons.filter(({ lesson }) => (lesson.lessonType ?? "ARTICLE") === "ARTICLE");
    const articlePaths = new Set(articlePracticeLessons.map(({ lesson }) => lesson.practicePath).filter(Boolean));
    // Unified root course intentionally teaches CENTER and COMPLEX workflows on
    // several shared screens. Standalone role courses keep the stricter 80% bar.
    const minimumUniquePathRatio = role === "OPERATIONS" ? 0.75 : 0.8;
    if (articlePracticeLessons.length && articlePaths.size / articlePracticeLessons.length < minimumUniquePathRatio) {
        fail(errors, where("practicePath"), `${articlePaths.size}/${articlePracticeLessons.length} unique paths is below ${minimumUniquePathRatio * 100}%`);
    }

    const lessonShingles = lessonEntries.map(({ lesson }) => ({ slug: lesson.slug, shingles: shingles(lesson.content?.vi ?? "") }));
    for (let i = 0; i < lessonShingles.length; i++) {
        for (let j = i + 1; j < lessonShingles.length; j++) {
            const score = jaccard(lessonShingles[i].shingles, lessonShingles[j].shingles);
            if (score > 0.3) {
                fail(errors, where("lessons"), `${lessonShingles[i].slug} and ${lessonShingles[j].slug} are ${(score * 100).toFixed(1)}% similar`);
            }
        }
    }

    const questionTexts = new Set();
    const explanationTexts = new Set();
    for (const { question, chapterIndex, questionIndex } of questionEntries) {
        const base = `chapters[${chapterIndex}].quiz.questions[${questionIndex}]`;
        assertI18n(errors, where(`${base}.question`), question.question);
        assertI18n(errors, where(`${base}.explanation`), question.explanation);
        assertRealTranslation(errors, warnings, translationStats, role, where, `${base}.question`, question.question);
        assertRealTranslation(errors, warnings, translationStats, role, where, `${base}.explanation`, question.explanation);
        questionTexts.add(normalizeUniq(question.question?.vi));
        explanationTexts.add(normalizeUniq(question.explanation?.vi));

        if (!Array.isArray(question.options) || question.options.length !== 4) {
            fail(errors, where(`${base}.options`), "must have exactly 4 options");
            continue;
        }
        const keys = new Set();
        let correct = 0;
        for (const [optionIndex, option] of question.options.entries()) {
            const optionBase = `${base}.options[${optionIndex}]`;
            if (!option.key) fail(errors, where(`${optionBase}.key`), "key is required");
            if (keys.has(option.key)) fail(errors, where(`${optionBase}.key`), `duplicate key ${option.key}`);
            keys.add(option.key);
            if (option.correct === true) correct++;
            assertI18n(errors, where(`${optionBase}.text`), option.text);
            assertRealTranslation(errors, warnings, translationStats, role, where, `${optionBase}.text`, option.text);
        }
        if (correct !== 1) fail(errors, where(`${base}.options`), `must have exactly 1 correct option, got ${correct}`);
    }
    if (questionTexts.size !== questionEntries.length) fail(errors, where("quiz.questions"), "question.vi values must be unique");
    if (explanationTexts.size !== questionEntries.length) fail(errors, where("quiz.questions"), "explanation.vi values must be unique");
    if (questionEntries.length === 0) fail(errors, where("quiz.questions"), "course needs at least one quiz question");

    for (const lang of ["vi"]) {
        const sentenceMap = new Map();
        for (const { lesson } of lessonEntries) {
            for (const sentence of new Set(sentences(lesson.content?.[lang] ?? ""))) {
                const slugs = sentenceMap.get(sentence) ?? [];
                slugs.push(lesson.slug);
                sentenceMap.set(sentence, slugs);
            }
        }
        // Course sau khi gộp có thể chỉ còn 2-4 video. Ngưỡng floor(20%)
        // khi đó bằng 0, khiến mọi câu chỉ xuất hiện một lần cũng bị báo
        // trùng. Chỉ báo khi câu có mặt trong ít nhất hai lesson.
        const limit = Math.max(1, Math.floor(lessonEntries.length * 0.2));
        for (const [sentence, slugs] of sentenceMap.entries()) {
            if (slugs.length > limit) {
                fail(errors, where(`content.${lang}`), `sentence appears in ${slugs.length}/${lessonEntries.length} lessons: "${sentence}" (${slugs.join(", ")})`);
            }
        }
    }

    if (translationStats.msIdComparable > 0 && translationStats.msIdSame / translationStats.msIdComparable > 0.6) {
        warn(
            warnings,
            where("i18n.ms_id"),
            `role=${role} ms matches id in ${translationStats.msIdSame}/${translationStats.msIdComparable} comparable fields`
        );
    }
    for (const warning of warnings) console.warn(`WARN ${warning}`);
    return errors;
}

async function loadCourse(file) {
    const mod = await import(pathToFileURL(file).href + `?t=${Date.now()}`);
    return applyAcademyTranslations(mod.default, basename(file));
}

async function main() {
    const requested = process.argv.slice(2).map((role) => role.toLowerCase());
    const files = readdirSync(CONTENT_DIR)
        .filter((name) => name.endsWith(".mjs"))
        .filter((name) => requested.length === 0 || requested.includes(basename(name, ".mjs").toLowerCase()))
        .map((name) => join(CONTENT_DIR, name));

    if (!files.length) throw new Error(`No content files matched: ${requested.join(", ") || "(all)"}`);

    let totalErrors = 0;
    const loadedCourses = [];
    for (const file of files) {
        const course = await loadCourse(file);
        loadedCourses.push({ course, source: basename(file) });
        const errors = auditCourse(course, basename(file));
        if (errors.length) {
            totalErrors += errors.length;
            console.error(`\n${basename(file)} failed audit:`);
            for (const error of errors) console.error(`- ${error}`);
        } else {
            const lessonCount = [...lessonsOf(course)].length;
            const questionCount = [...questionsOf(course)].length;
            console.log(`${basename(file)} OK: lessons=${lessonCount} questions=${questionCount}`);
        }
    }
    if (loadedCourses.length > 1) {
        const crossRoleErrors = crossRoleDuplicateErrors(loadedCourses);
        if (crossRoleErrors.length) {
            totalErrors += crossRoleErrors.length;
            console.error(`\nCross-role duplicate audit failed:`);
            for (const error of crossRoleErrors) console.error(`- ${error}`);
        }
    }
    if (totalErrors) {
        console.error(`\nAcademy content audit failed with ${totalErrors} error(s).`);
        process.exitCode = 1;
    }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
    main().catch((error) => {
        console.error(error.stack || error.message);
        process.exit(1);
    });
}
