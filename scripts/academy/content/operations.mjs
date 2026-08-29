import centerSource from "./center.source24.mjs";
import complexSource from "./complex.mjs";

const clone = (value) => structuredClone(value);
const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

function sourceChapter(course, slug) {
    const chapter = course.chapters.find((item) => item.slug === slug);
    if (!chapter) throw new Error(`Missing source chapter ${slug}`);
    return chapter;
}

function sourceLesson(course, chapterSlug, lessonSlug) {
    const lesson = sourceChapter(course, chapterSlug).lessons.find((item) => item.slug === lessonSlug);
    if (!lesson) throw new Error(`Missing source lesson ${chapterSlug}/${lessonSlug}`);
    return lesson;
}

function withoutFirstHeading(markdown) {
    return String(markdown ?? "").replace(/^##\s+.+\r?\n+/, "").trim();
}

function mergeLesson(chapter, spec, defaultPolicy) {
    const bySlug = new Map(chapter.lessons.map((lesson) => [lesson.slug, lesson]));
    const picked = spec.lessons.map((slug) => {
        const lesson = bySlug.get(slug);
        if (!lesson) throw new Error(`${chapter.slug}: missing lesson ${slug}`);
        return lesson;
    });
    const title = clone(spec.title ?? picked[0].title);
    const content = Object.fromEntries(LANGS.map((lang) => [
        lang,
        [
            `## ${title[lang]}`,
            ...picked.flatMap((lesson) => [
                "",
                `### ${lesson.title[lang]}`,
                "",
                withoutFirstHeading(lesson.content[lang]).replace(/^### /gm, "#### "),
            ]),
        ].join("\n").replace(/\n{3,}/g, "\n\n").trim(),
    ]));
    return {
        slug: spec.slug,
        title,
        lessonType: "ARTICLE",
        content,
        practicePath: spec.practicePath ?? picked[0].practicePath,
        practiceLabel: clone(picked[0].practiceLabel),
        durationSec: Math.min(600, picked.reduce((sum, lesson) => sum + Number(lesson.durationSec ?? 0), 0)),
        accessPolicy: spec.accessPolicy ?? defaultPolicy,
        videoSections: picked.map((lesson, index) => ({
            title: clone(lesson.title),
            practicePath: spec.videoSectionPaths?.[index] ?? lesson.practicePath,
            practiceLabel: clone(lesson.practiceLabel),
        })),
        extraVideoScreens: clone(spec.extraVideoScreens ?? []),
        recordingScreens: clone(spec.recordingScreens ?? []),
    };
}

function sampleQuestions(questions, limit = 6) {
    if (questions.length <= limit) return clone(questions);
    const indexes = Array.from({ length: limit }, (_, index) =>
        Math.round(index * (questions.length - 1) / (limit - 1)));
    return indexes.map((index) => clone(questions[index]));
}

function compactChapter(course, slug, lessonSpecs, options = {}) {
    const source = sourceChapter(course, slug);
    return {
        slug: source.slug,
        title: clone(source.title),
        ...(options.identityLessonSlug ? { identityLessonSlug: options.identityLessonSlug } : {}),
        accessPolicy: options.quizPolicy ?? options.defaultPolicy,
        lessons: lessonSpecs.map((spec) => mergeLesson(source, spec, options.defaultPolicy)),
        ...(options.quiz === false ? {} : {
            quiz: { questions: sampleQuestions(source.quiz.questions, options.quizQuestions ?? 6) },
        }),
    };
}

const centerChapters = [
    compactChapter(centerSource, "chain-model-center-and-branches", [
        { slug: "center-root-overview", lessons: ["why-you-dont-see-classes-menu", "center-profile-and-settings", "reading-the-chain-dashboard"] },
        { slug: "branches-and-delegation", lessons: ["opening-a-new-branch", "delegating-modules-to-branches"], practicePath: "/admin/partners" },
    ], { defaultPolicy: "ROOT_COMMON" }),
    compactChapter(centerSource, "shared-resources-people-across-chain", [
        { slug: "people-records-and-import", lessons: ["teachers-and-students-belong-to-chain", "students-and-bulk-import"] },
        { slug: "staff-recruitment-and-training", lessons: ["six-staff-roles", "recruiting-via-moovpark-channel", "self-authored-training-materials"] },
    ], { defaultPolicy: "ROOT_COMMON", quiz: false }),
    compactChapter(centerSource, "attendance-and-moovpass-chainwide", [
        { slug: "attendance-chainwide", lessons: ["where-attendance-numbers-come-from", "four-attendance-report-tabs"] },
        { slug: "moovpass-and-gate-scans", lessons: ["where-moovpass-credits-come-from", "three-common-gate-scan-issues"], accessPolicy: "HYPER_ROOT", practicePath: "/admin/moovpass" },
    ], { defaultPolicy: "ROOT_COMMON", quizPolicy: "HYPER_ROOT" }),
    compactChapter(centerSource, "finance-and-subscription", [
        { slug: "bank-and-online-payments", lessons: ["chain-bank-accounts", "online-payment-vs-bank-account"] },
        { slug: "invoices-and-revenue", lessons: ["two-types-of-invoices", "reading-chainwide-revenue"] },
        { slug: "payroll-and-plan", lessons: ["branch-payroll-preparation-and-root-approval", "limits-and-upgrades"] },
    ], { defaultPolicy: "ROOT_COMMON" }),
    compactChapter(centerSource, "admissions-and-communications", [
        { slug: "hyper-inbox-banner-and-ai", lessons: ["inbox-where-every-request-lands", "banner-and-moov-ai"], accessPolicy: "HYPER_ROOT", extraVideoScreens: ["/admin/ai-assistant"] },
        { slug: "targeted-notifications", lessons: ["sending-notifications-to-the-right-people"] },
    ], { defaultPolicy: "ROOT_COMMON", quizPolicy: "HYPER_ROOT" }),
    compactChapter(centerSource, "reports-certificates-and-reviews", [
        { slug: "reports-certificates-and-reviews", lessons: ["building-the-report-template", "course-completion-certificate", "reading-reviews-and-feedback"] },
    ], { defaultPolicy: "ROOT_COMMON", quiz: false }),
];

const complexFinanceSource = clone(complexSource);
sourceChapter(complexFinanceSource, "complex-finance").lessons.push(clone(
    sourceLesson(complexSource, "complex-consolidated-operations", "monthly-complex-review"),
));

const complexChapters = [
    compactChapter(complexSource, "complex-zone-foundation", [
        {
            slug: "complex-tree-foundation",
            lessons: ["complex-root-vs-zone-tree", "zones-do-not-buy-subscriptions", "root-pool-for-people", "partner-quota-counts-zones"],
            practicePath: "/admin/partners",
            videoSectionPaths: ["/admin/partners", "/admin/partners", "/admin/staff", "/admin/partners"],
        },
    ], { defaultPolicy: "COMPLEX_ROOT" }),
    compactChapter(complexSource, "zone-delegation-capabilities", [
        {
            slug: "zone-delegation-and-guardrails",
            lessons: ["delegated-capabilities-map", "delegation-guard-runtime", "capability-rollout-order", "zone-notification-boundary"],
            practicePath: "/admin/partners",
            videoSectionPaths: ["/admin/partners", "/admin/partners", "/admin/partners", "/admin/notifications"],
        },
    ], { defaultPolicy: "COMPLEX_ROOT", quiz: false }),
    compactChapter(complexFinanceSource, "complex-finance", [
        {
            slug: "complex-finance-control",
            title: {
                vi: "Kiểm soát tài chính và rà soát tháng",
                en: "Financial control and monthly review",
                zh: "财务管控与月度复盘",
                th: "ควบคุมการเงินและทบทวนรายเดือน",
                id: "Kontrol keuangan dan tinjauan bulanan",
                ms: "Kawalan kewangan dan semakan bulanan",
            },
            lessons: ["zone-bank-fallback", "consolidated-revenue-by-zone", "two-invoice-types", "root-payroll-and-zone-inputs", "monthly-complex-review"],
            videoSectionPaths: ["/admin/bank-accounts", "/admin/revenue", "/admin/invoices", "/admin/payroll", "/admin"],
        },
    ], { defaultPolicy: "COMPLEX_ROOT", quiz: false, identityLessonSlug: "complex-finance-control" }),
    compactChapter(complexSource, "tenant-brand-and-map", [
        { slug: "flagship-complex-map", lessons: ["flagship-tenant-map"], accessPolicy: "COMPLEX_ROOT" },
        {
            slug: "public-tenant-content",
            title: {
                vi: "Thiết lập và xuất bản Tenant Page",
                en: "Set up and publish the Tenant Page",
                zh: "设置并发布租户页面",
                th: "ตั้งค่าและเผยแพร่ Tenant Page",
                id: "Siapkan dan terbitkan Tenant Page",
                ms: "Sediakan dan terbitkan Tenant Page",
            },
            lessons: ["tenant-page-root-only", "tenant-content-tabs", "blog-and-about-chain-story"],
            accessPolicy: "HYPER_ROOT",
            videoSectionPaths: ["/admin/tenant-page", "/admin/tenant-content?tab=faqs", "/admin/tenant-content?tab=blog"],
            extraVideoScreens: ["/admin/tenant-content?tab=aboutPage"],
            recordingScreens: ["/admin/tenant-page"],
        },
    ], { defaultPolicy: "COMPLEX_ROOT", identityLessonSlug: "public-tenant-content" }),
];

export default {
    role: "OPERATIONS",
    audienceRoles: ["CENTER", "COMPLEX"],
    accessMode: "ROLE_LOCKED",
    slug: "moovpark-operations-academy",
    level: "BEGINNER",
    sortOrder: 10,
    title: {
        vi: "Vận hành MoovPark: Center và Complex",
        en: "MoovPark operations: Center and Complex",
        zh: "MoovPark 运营：Center 与 Complex",
        th: "การดำเนินงาน MoovPark: Center และ Complex",
        id: "Operasional MoovPark: Center dan Complex",
        ms: "Operasi MoovPark: Center dan Complex",
    },
    summary: {
        vi: "Một lộ trình chung cho chủ Center Pro, Center Hyper Licensing và Complex; bài ngoài gói hoặc role được hiển thị ở trạng thái khóa.",
        en: "One shared path for Center Pro, Center Hyper Licensing, and Complex owners, with unavailable lessons visibly locked.",
        zh: "面向 Center Pro、Center Hyper Licensing 与 Complex 负责人的统一学习路径，无权限课程会显示为锁定。",
        th: "เส้นทางการเรียนรู้ร่วมสำหรับ Center Pro, Center Hyper Licensing และเจ้าของ Complex โดยบทเรียนที่ไม่มีสิทธิ์จะถูกล็อก",
        id: "Satu jalur bersama untuk Center Pro, Center Hyper Licensing, dan pemilik Complex; pelajaran tanpa izin ditampilkan terkunci.",
        ms: "Satu laluan bersama untuk Center Pro, Center Hyper Licensing dan pemilik Complex; pelajaran tanpa kebenaran dipaparkan terkunci.",
    },
    description: {
        vi: "Course hợp nhất tài liệu vận hành root. Hệ thống tự mở bài theo role CENTER/COMPLEX và planName Professional hoặc Hyper License. Course Partner chi nhánh vẫn giữ riêng như hiện tại.",
        en: "This course combines root-level operating guides. Lessons open by CENTER or COMPLEX role and Professional or Hyper License plan. The existing branch Partner course remains separate.",
        zh: "本课程合并根级运营指南，并根据 CENTER/COMPLEX 角色及 Professional 或 Hyper License 套餐开放课程。现有 Partner 分校课程保持独立。",
        th: "คอร์สนี้รวมคู่มือการดำเนินงานระดับ root และเปิดบทเรียนตามบทบาท CENTER/COMPLEX กับแพ็กเกจ Professional หรือ Hyper License ส่วนคอร์ส Partner สาขายังคงแยกเดิม",
        id: "Kursus ini menggabungkan panduan operasional root dan membuka pelajaran menurut role CENTER/COMPLEX serta paket Professional atau Hyper License. Kursus Partner cabang tetap terpisah.",
        ms: "Kursus ini menggabungkan panduan operasi root dan membuka pelajaran mengikut role CENTER/COMPLEX serta pelan Professional atau Hyper License. Kursus Partner cawangan kekal berasingan.",
    },
    chapters: [
        ...centerChapters,
        ...complexChapters,
    ],
};
