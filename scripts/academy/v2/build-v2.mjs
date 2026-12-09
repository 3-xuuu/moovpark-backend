import { mkdirSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { applyAcademyTranslations } from "../academy-i18n.mjs";
import { operationsChapters } from "./new-text.mjs";
import { partnerChapters, receptionChapters, academicChapters } from "./new-staff-text.mjs";
import { salesChapters, accountantChapters } from "./new-office-text.mjs";
import { parentChapters, teacherChapters, cashierCourse } from "./new-family-teacher-text.mjs";
import { LEGACY_CORRECTIONS, LEGACY_LESSON_META } from "./legacy-corrections.mjs";

const BASE_DIR = join(import.meta.dirname, "..", "content");
const OUT_DIR = join(import.meta.dirname, "..", "content", "v2");
const LANGS = ["vi", "en", "zh", "th", "id", "ms", "fr", "es"];

const ORDERS = {
    operations: [
        "chain-model-center-and-branches",
        "shared-resources-people-across-chain",
        "root-overview-and-early-warning",
        "root-academic-operations",
        "attendance-and-moovpass-chainwide",
        "finance-and-subscription",
        "root-revenue-settlements-permissions",
        "root-points-and-pos",
        "admissions-and-communications",
        "root-events-scan-trials",
        "reports-certificates-and-reviews",
        "complex-zone-foundation",
        "zone-delegation-capabilities",
        "complex-finance",
        "tenant-brand-and-map",
        "root-billing-addons-and-governance",
        "migration-and-moov-ai",
    ],
    partner: [
        "partner-branch-scope-and-delegation",
        "partner-program-course-class-setup",
        "partner-registration-student-attendance",
        "partner-frontdesk-moovpass-points-trials",
        "partner-revenue-invoices-and-payroll",
        "partner-delegated-people-and-services",
        "partner-quality-reports-certificates",
        "partner-notifications-settings-translation",
    ],
    parent: [
        "parent-account-and-children",
        "parent-class-registration-and-tuition-plans",
        "parent-schedule-attendance-and-leave",
        "parent-assignments-reports-and-certificates",
        "parent-wallet-points-growth",
        "parent-tuition-moovpass-and-reviews",
        "parent-messages-calls-and-live",
        "parent-notifications-assistant-and-security",
        "parent-privacy-data-deletion",
    ],
    teacher: [
        "teacher-account-profile-and-scope",
        "teacher-schedule-and-attendance",
        "teacher-classes-and-session-content",
        "teacher-assignments-and-grading",
        "teacher-reports-and-family-contact",
        "teacher-wallet-points-coaching",
        "teacher-payslip",
        "teacher-notifications-live-and-security",
        "teacher-settings-privacy-security",
    ],
    reception: [
        "reception-daily-dashboard",
        "reception-student-lookup",
        "reception-registration-receivable",
        "reception-transactions",
        "reception-moovpass-topup",
        "reception-scan-troubleshooting",
        "reception-points-trials-catalog",
        "reception-public-inbox",
        "reception-handoff-payslip",
    ],
    academic: [
        "academic-dashboard-scope",
        "academic-content-management",
        "academic-classes-schedules",
        "academic-teacher-pool",
        "academic-teacher-assignments-holidays",
        "academic-students-import",
        "academic-attendance-quality",
        "academic-reports-approval",
        "academic-reviews-certificates-notifications",
        "academic-trials-churn-renewals",
        "academic-handoff-payslip",
    ],
    sales: [
        "sales-scope-catalog",
        "sales-lookups-classes-and-tuition",
        "sales-consultation-intake",
        "sales-pipeline-followup",
        "sales-conversion-handoff",
        "sales-payslip-and-boundaries",
        "sales-priorities-self-service",
    ],
    accountant: [
        "accountant-receivables",
        "accountant-transactions",
        "accountant-invoices-vat",
        "accountant-revenue-settlements",
        "accountant-subscription",
        "accountant-points-and-permissions",
        "accountant-payroll-scope",
        "accountant-my-payslip",
    ],
    hr: null,
    "gate-scanner": null,
};

const ADDITIONS = {
    operations: operationsChapters,
    partner: partnerChapters,
    reception: receptionChapters,
    academic: academicChapters,
    sales: salesChapters,
    accountant: accountantChapters,
    parent: parentChapters,
    teacher: teacherChapters,
};

const ROLES = ["operations", "partner", "parent", "teacher", "reception", "academic", "sales", "accountant", "hr", "gate-scanner", "cashier"];

/**
 * Thời lượng THẬT của 21 video đã quay (giây). Giữ ở đây thay vì trong content
 * để lần rebuild sau không ghi đè lại con số ước lượng 5-6 phút.
 */
const RECORDED_VIDEO_DURATIONS = {
    "root-overview-and-early-warning": 65,
    "root-academic-operations": 76,
    "root-revenue-settlements-permissions": 72,
    "root-points-and-pos": 64,
    "root-events-scan-trials": 71,
    "root-billing-addons-and-governance": 99,
    "partner-frontdesk-moovpass-points-trials": 83,
    "partner-notifications-settings-translation": 65,
    "parent-wallet-points-growth": 74,
    "parent-privacy-data-deletion": 73,
    "teacher-wallet-points-coaching": 81,
    "teacher-settings-privacy-security": 73,
    "reception-points-trials-catalog": 74,
    "academic-teacher-assignments-holidays": 71,
    "academic-trials-churn-renewals": 78,
    "sales-lookups-classes-and-tuition": 83,
    "sales-payslip-and-boundaries": 70,
    "accountant-revenue-settlements": 71,
    "accountant-points-and-permissions": 74,
    "cashier-pos-daily-flow": 62,
    "cashier-shift-and-security": 62,
};

function assertEightLangs(where, value) {
    if (!value || typeof value !== "object") throw new Error(`${where} must be an object`);
    for (const lang of LANGS) {
        if (!String(value[lang] ?? "").trim()) throw new Error(`${where}.${lang} is empty`);
    }
}

function validateCourse(course) {
    assertEightLangs("title", course.title);
    assertEightLangs("summary", course.summary);
    assertEightLangs("description", course.description);
    for (const [ci, ch] of course.chapters.entries()) {
        assertEightLangs(`chapters[${ci}].title`, ch.title);
        for (const [li, lessonItem] of ch.lessons.entries()) {
            assertEightLangs(`chapters[${ci}].lessons[${li}].title`, lessonItem.title);
            assertEightLangs(`chapters[${ci}].lessons[${li}].content`, lessonItem.content);
            if (lessonItem.practiceLabel) {
                assertEightLangs(`chapters[${ci}].lessons[${li}].practiceLabel`, lessonItem.practiceLabel);
            }
        }
    }
}

/**
 * Thay toàn bộ nội dung của các bài cũ có claim đã sai sau khi MoovPass tách
 * khỏi Website add-on. Chỉ thay content, giữ slug/title/practicePath để không
 * làm mất tiến độ học và video URL đã dán trên production.
 */
function applyLegacyCorrections(course) {
    for (const chapterValue of course.chapters) {
        for (const lessonItem of chapterValue.lessons) {
            const correction = LEGACY_CORRECTIONS[lessonItem.slug];
            if (correction) lessonItem.content = structuredClone(correction.content);
            const meta = LEGACY_LESSON_META[lessonItem.slug];
            if (meta) {
                if (meta.practicePath) lessonItem.practicePath = meta.practicePath;
                if (meta.practiceLabel) lessonItem.practiceLabel = structuredClone(meta.practiceLabel);
                if (meta.title) lessonItem.title = structuredClone(meta.title);
            }
        }
    }
    return course;
}

/**
 * MoovPass là PlanFeature (`allowMoovpass`), không phải Website add-on. Policy cũ
 * WEBSITE_ROOT làm CENTER Professional không có Website mất luôn bài/quiz MoovPass.
 */
function fixLegacyMoovPassPolicy(course) {
    const chapterValue = course.chapters.find((ch) => ch.slug === "attendance-and-moovpass-chainwide");
    if (chapterValue) chapterValue.accessPolicy = "ROOT_COMMON";
    for (const lessonItem of course.chapters.flatMap((ch) => ch.lessons)) {
        if (lessonItem.slug === "moovpass-and-gate-scans") {
            lessonItem.accessPolicy = "ROOT_COMMON";
        }
    }
    return course;
}

async function loadBase(role) {
    const mod = await import(join(BASE_DIR, `${role}.mjs`));
    return applyAcademyTranslations(mod.default, role);
}

function reorder(base, role) {
    const order = ORDERS[role];
    if (!order) return base;
    const bySlug = new Map(base.chapters.map((ch) => [ch.slug, ch]));
    const additions = ADDITIONS[role] ?? {};
    for (const [slug, chapterValue] of Object.entries(additions)) {
        if (bySlug.has(slug)) throw new Error(`${role}: duplicate chapter ${slug}`);
        bySlug.set(slug, chapterValue);
    }
    const missing = order.filter((slug) => !bySlug.has(slug));
    if (missing.length) throw new Error(`${role}: order references missing chapters: ${missing.join(", ")}`);
    const extra = [...bySlug.keys()].filter((slug) => !order.includes(slug));
    if (extra.length) throw new Error(`${role}: chapters missing from order: ${extra.join(", ")}`);
    base.chapters = order.map((slug) => bySlug.get(slug));
    return base;
}

function countVideos(course) {
    const lessons = course.chapters.flatMap((ch) => ch.lessons).filter((l) => l.lessonType !== "QUIZ");
    return {
        lessons: lessons.length,
        videoLessons: lessons.filter((l) => l.lessonType === "VIDEO" || l.lessonType === "EMBED").length,
        withoutVideoUrl: lessons.filter((l) => (l.lessonType === "VIDEO" || l.lessonType === "EMBED") && !l.videoUrl).length,
        chapters: course.chapters.length,
        quizzes: course.chapters.filter((ch) => ch.quiz?.questions?.length).length,
    };
}

function writeCourse(role, course, newSlugs) {
    const moduleFile = join(OUT_DIR, `${role}.mjs`);
    writeFileSync(moduleFile, `export default ${JSON.stringify(course, null, 2)};\n`, "utf8");
    const lessons = course.chapters.flatMap((ch) => ch.lessons).filter((l) => l.lessonType !== "QUIZ");
    return {
        role,
        slug: course.slug,
        file: moduleFile,
        ...countVideos(course),
        newLessons: lessons.filter((l) => newSlugs.has(l.slug)).map((l) => l.slug),
        legacyLessons: lessons.filter((l) => !newSlugs.has(l.slug)).map((l) => l.slug),
    };
}

mkdirSync(OUT_DIR, { recursive: true });
const manifest = [];
for (const role of ROLES) {
    let course;
    if (role === "cashier") {
        course = structuredClone(cashierCourse);
    } else {
        course = await loadBase(role);
        if (role === "operations") {
            // Trước v2, mọi lesson OPERATIONS bị emit thành ARTICLE. Lesson viewer chỉ
            // render player khi type là VIDEO/EMBED, nên dán videoUrl xong vẫn không phát.
            course.chapters.forEach((ch) => ch.lessons.forEach((lessonItem) => {
                if (lessonItem.lessonType !== "QUIZ") lessonItem.lessonType = "VIDEO";
            }));
        }
    }
    course = reorder(course, role);
    course = applyLegacyCorrections(course);
    if (role === "operations") course = fixLegacyMoovPassPolicy(course);
    for (const chapterValue of course.chapters) {
        for (const lessonItem of chapterValue.lessons) {
            const recorded = RECORDED_VIDEO_DURATIONS[lessonItem.slug];
            if (recorded) lessonItem.durationSec = recorded;
        }
    }
    validateCourse(course);
    const newSlugs = new Set(
        role === "cashier"
            ? course.chapters.flatMap((ch) => ch.lessons.map((l) => l.slug))
            : Object.values(ADDITIONS[role] ?? {}).flatMap((ch) => ch.lessons.map((l) => l.slug)),
    );
    manifest.push(writeCourse(role, course, newSlugs));
}

writeFileSync(join(OUT_DIR, "manifest.json"), `${JSON.stringify(manifest, null, 2)}\n`, "utf8");
console.log(`Wrote ${manifest.length} courses to ${OUT_DIR}`);
for (const row of manifest) {
    console.log(`${row.role.padEnd(12)} ${String(row.lessons).padStart(2)} lessons · ${row.chapters} chapters · ${row.quizzes} quizzes · ${row.withoutVideoUrl} video URL missing`);
}
