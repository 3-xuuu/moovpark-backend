import { readdirSync } from "node:fs";
import { basename, join } from "node:path";
import { pathToFileURL } from "node:url";

const CONTENT_DIR = join(import.meta.dirname, "content");
const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

function fail(errors, where, message) {
    errors.push(`${where}: ${message}`);
}

function hasAllLangs(value) {
    return value && typeof value === "object" && LANGS.every((lang) => typeof value[lang] === "string" && value[lang].trim());
}

function assertI18n(errors, where, value) {
    if (!hasAllLangs(value)) fail(errors, where, `missing one of ${LANGS.join("/")}`);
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

export function auditCourse(course, source = course.role ?? "UNKNOWN") {
    const errors = [];
    const where = (path) => `${source}.${path}`;

    if (!course || typeof course !== "object") fail(errors, source, "default export must be an object");
    assertI18n(errors, where("title"), course.title);
    assertI18n(errors, where("summary"), course.summary);
    assertI18n(errors, where("description"), course.description);
    if (!course.role || !course.slug) fail(errors, source, "role and slug are required");
    if (!Array.isArray(course.chapters) || course.chapters.length === 0) fail(errors, where("chapters"), "at least one sample chapter is required");

    const lessonEntries = [...lessonsOf(course)];
    const questionEntries = [...questionsOf(course)];
    if (lessonEntries.length === 0) fail(errors, where("chapters"), "at least one sample lesson is required");

    for (const { chapter, chapterIndex } of (course.chapters ?? []).map((chapter, chapterIndex) => ({ chapter, chapterIndex }))) {
        assertI18n(errors, where(`chapters[${chapterIndex}].title`), chapter.title);
        if (!chapter.quiz?.questions?.length) fail(errors, where(`chapters[${chapterIndex}].quiz.questions`), "chapter quiz needs questions");
    }

    for (const { lesson, chapterIndex, lessonIndex } of lessonEntries) {
        const base = `chapters[${chapterIndex}].lessons[${lessonIndex}]`;
        if (!lesson.slug) fail(errors, where(`${base}.slug`), "slug is required");
        assertI18n(errors, where(`${base}.title`), lesson.title);
        assertI18n(errors, where(`${base}.content`), lesson.content);
        assertI18n(errors, where(`${base}.practiceLabel`), lesson.practiceLabel);
        if (!lesson.practicePath) fail(errors, where(`${base}.practicePath`), "practicePath is required");
        if (!Number.isFinite(Number(lesson.durationSec)) || Number(lesson.durationSec) <= 0) {
            fail(errors, where(`${base}.durationSec`), "durationSec must be positive");
        }

        const vi = lesson.content?.vi ?? "";
        if (vi.length < 600) fail(errors, where(`${base}.content.vi`), `too short: ${vi.length} < 600`);
        const lines = vi.split(/\r?\n/);
        if (!lines.some((line) => line.startsWith("## "))) fail(errors, where(`${base}.content.vi`), "needs a line starting with ## ");
        if (!lines.some((line) => line.startsWith("### "))) fail(errors, where(`${base}.content.vi`), "needs a line starting with ### ");
    }

    const paths = new Set(lessonEntries.map(({ lesson }) => lesson.practicePath).filter(Boolean));
    if (lessonEntries.length && paths.size / lessonEntries.length < 0.8) {
        fail(errors, where("practicePath"), `${paths.size}/${lessonEntries.length} unique paths is below 80%`);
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
        }
        if (correct !== 1) fail(errors, where(`${base}.options`), `must have exactly 1 correct option, got ${correct}`);
    }
    if (questionTexts.size !== questionEntries.length) fail(errors, where("quiz.questions"), "question.vi values must be unique");
    if (explanationTexts.size !== questionEntries.length) fail(errors, where("quiz.questions"), "explanation.vi values must be unique");

    return errors;
}

async function loadCourse(file) {
    const mod = await import(pathToFileURL(file).href + `?t=${Date.now()}`);
    return mod.default;
}

async function main() {
    const requested = process.argv.slice(2).map((role) => role.toLowerCase());
    const files = readdirSync(CONTENT_DIR)
        .filter((name) => name.endsWith(".mjs"))
        .filter((name) => requested.length === 0 || requested.includes(basename(name, ".mjs").toLowerCase()))
        .map((name) => join(CONTENT_DIR, name));

    if (!files.length) throw new Error(`No content files matched: ${requested.join(", ") || "(all)"}`);

    let totalErrors = 0;
    for (const file of files) {
        const course = await loadCourse(file);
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
    if (totalErrors) {
        console.error(`\nAcademy content audit failed with ${totalErrors} error(s).`);
        process.exitCode = 1;
    }
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
    main().catch((error) => {
        console.error(error.stack || error.message);
        process.exit(1);
    });
}
