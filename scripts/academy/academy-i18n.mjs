import { existsSync, readFileSync } from "node:fs";
import { basename, join } from "node:path";

export const ACADEMY_LANGS = ["vi", "en", "zh", "th", "id", "ms", "fr", "es"];
export const ACADEMY_SOURCE_LANG = "vi";
export const ACADEMY_TRANSLATION_LANGS = ACADEMY_LANGS.filter((lang) => lang !== ACADEMY_SOURCE_LANG);

const TRANSLATION_DIR = join(import.meta.dirname, "translations");

function pushField(fields, path, value) {
    if (value && typeof value === "object" && !Array.isArray(value)) {
        fields.push({ path, value });
    }
}

/**
 * Return only fields persisted by emit-seed.mjs. Keeping this list explicit
 * prevents auxiliary notes in content builders from being translated/billed.
 */
export function collectAcademyI18nFields(course) {
    const fields = [];
    pushField(fields, "title", course?.title);
    pushField(fields, "summary", course?.summary);
    pushField(fields, "description", course?.description);

    for (const [chapterIndex, chapter] of (course?.chapters ?? []).entries()) {
        const chapterBase = `chapters[${chapterIndex}]`;
        pushField(fields, `${chapterBase}.title`, chapter.title);

        for (const [lessonIndex, lesson] of (chapter.lessons ?? []).entries()) {
            const lessonBase = `${chapterBase}.lessons[${lessonIndex}]`;
            pushField(fields, `${lessonBase}.title`, lesson.title);
            pushField(fields, `${lessonBase}.content`, lesson.content);
            if ((lesson.lessonType ?? "ARTICLE") !== "PDF") {
                pushField(fields, `${lessonBase}.practiceLabel`, lesson.practiceLabel);
            }
        }

        for (const [questionIndex, question] of (chapter.quiz?.questions ?? []).entries()) {
            const questionBase = `${chapterBase}.quiz.questions[${questionIndex}]`;
            pushField(fields, `${questionBase}.question`, question.question);
            pushField(fields, `${questionBase}.explanation`, question.explanation);
            for (const [optionIndex, option] of (question.options ?? []).entries()) {
                pushField(fields, `${questionBase}.options[${optionIndex}].text`, option.text);
            }
        }
    }
    return fields;
}

export function canonicalAcademyRole(sourceOrRole) {
    return basename(String(sourceOrRole ?? ""), ".mjs").toLowerCase();
}

export function academyTranslationCatalogPath(sourceOrRole) {
    return join(TRANSLATION_DIR, `${canonicalAcademyRole(sourceOrRole)}.json`);
}

export function readAcademyTranslationCatalog(sourceOrRole, { required = true } = {}) {
    const role = canonicalAcademyRole(sourceOrRole);
    const file = academyTranslationCatalogPath(role);
    if (!existsSync(file)) {
        if (!required) return null;
        throw new Error(`Missing Academy translation catalog for ${role}: ${file}`);
    }
    const catalog = JSON.parse(readFileSync(file, "utf8"));
    if (catalog.version !== 1 || catalog.role !== role || catalog.sourceLang !== ACADEMY_SOURCE_LANG) {
        throw new Error(`Invalid Academy translation catalog metadata: ${file}`);
    }
    if (!catalog.entries || typeof catalog.entries !== "object" || Array.isArray(catalog.entries)) {
        throw new Error(`Invalid Academy translation catalog entries: ${file}`);
    }
    return catalog;
}

/**
 * Overlay reviewed/generated translations without changing the course builders.
 * A source snapshot is stored per field, so stale translations fail closed when
 * Vietnamese copy changes instead of silently serving the old wording.
 */
export function applyAcademyTranslations(course, sourceOrRole, { required = true } = {}) {
    const role = canonicalAcademyRole(sourceOrRole || course?.role);
    const catalog = readAcademyTranslationCatalog(role, { required });
    const localized = structuredClone(course);
    if (!catalog) return localized;

    const fields = collectAcademyI18nFields(localized);
    const seen = new Set();
    for (const { path, value } of fields) {
        const entry = catalog.entries[path];
        if (!entry) throw new Error(`${role}.${path} is missing from the Academy translation catalog`);
        if (entry.source !== value[ACADEMY_SOURCE_LANG]) {
            throw new Error(`${role}.${path} has stale Academy translations; Vietnamese source changed`);
        }
        if (!entry.translations || typeof entry.translations !== "object") {
            throw new Error(`${role}.${path} has invalid Academy translations`);
        }
        Object.assign(value, entry.translations);
        seen.add(path);
    }

    const stalePaths = Object.keys(catalog.entries).filter((path) => !seen.has(path));
    if (stalePaths.length) {
        throw new Error(`${role} Academy translation catalog has stale paths: ${stalePaths.slice(0, 5).join(", ")}`);
    }
    return localized;
}
