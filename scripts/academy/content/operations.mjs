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
        { slug: "moovpass-and-gate-scans", lessons: ["where-moovpass-credits-come-from", "three-common-gate-scan-issues"], accessPolicy: "WEBSITE_ROOT", practicePath: "/admin/moovpass" },
    ], { defaultPolicy: "ROOT_COMMON", quizPolicy: "WEBSITE_ROOT" }),
    compactChapter(centerSource, "finance-and-subscription", [
        { slug: "bank-and-online-payments", lessons: ["chain-bank-accounts", "online-payment-vs-bank-account"] },
        { slug: "invoices-and-revenue", lessons: ["two-types-of-invoices", "reading-chainwide-revenue"] },
        { slug: "payroll-and-plan", lessons: ["branch-payroll-preparation-and-root-approval", "limits-and-upgrades"] },
    ], { defaultPolicy: "ROOT_COMMON" }),
    compactChapter(centerSource, "admissions-and-communications", [
        { slug: "hyper-inbox-banner-and-ai", lessons: ["inbox-where-every-request-lands", "banner-and-moov-ai"], accessPolicy: "ROOT_COMMON", extraVideoScreens: ["/admin/ai-assistant"] },
        { slug: "targeted-notifications", lessons: ["sending-notifications-to-the-right-people"] },
    ], { defaultPolicy: "ROOT_COMMON", quizPolicy: "ROOT_COMMON" }),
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
            accessPolicy: "WEBSITE_ROOT",
            videoSectionPaths: ["/admin/tenant-page", "/admin/tenant-content?tab=faqs", "/admin/tenant-content?tab=blog"],
            extraVideoScreens: ["/admin/tenant-content?tab=aboutPage"],
            recordingScreens: ["/admin/tenant-page"],
        },
    ], { defaultPolicy: "COMPLEX_ROOT", identityLessonSlug: "public-tenant-content" }),
];

// Product entitlement correction (2026-09-22): the Website add-on for a
// self-service CENTER includes both the public website and MoovPass. Hyper and
// COMPLEX keep the same access because Website is included for those roots.
const operationsLessons = [...centerChapters, ...complexChapters]
    .flatMap((chapter) => chapter.lessons);

function replaceLessonText(slug, lang, replacements) {
    const lesson = operationsLessons.find((item) => item.slug === slug);
    if (!lesson) throw new Error(`Missing operations lesson ${slug}`);
    for (const [from, to] of replacements) {
        if (!lesson.content[lang].includes(from)) {
            throw new Error(`${slug}.${lang}: correction source text not found`);
        }
        lesson.content[lang] = lesson.content[lang].replace(from, to);
    }
}

replaceLessonText("moovpass-and-gate-scans", "vi", [[
    "Menu MoovPass hiện hay ẩn theo loại tài khoản, không theo gói Trial hay Professional. Chỉ tài khoản thuộc cây COMPLEX, hoặc CENTER dùng gói Hyper License, mới có menu này. Một CENTER gói Professional dù đang trả tiền vẫn không thấy MoovPass — đó là đúng thiết kế, không phải lỗi tài khoản, và cũng không sửa được bằng cách gia hạn Professional.",
    "MoovPass được mở cho COMPLEX, CENTER Hyper License và CENTER Professional đang có Website add-on còn hiệu lực. CENTER chưa mua Website sẽ không thấy menu này. Khi vừa mua Website mà menu chưa xuất hiện, hãy kiểm trạng thái entitlement trước khi xử lý như lỗi dữ liệu.",
], [
    "Đừng nói với khách rằng nâng lên Professional là có MoovPass: MoovPass đi theo loại tài khoản, phải là cây COMPLEX hoặc CENTER gói Hyper License.",
    "Đừng nói chỉ cần nâng lên Professional là có MoovPass: CENTER Professional cần mua thêm Website add-on; Hyper License và COMPLEX đã có quyền này.",
]]);

replaceLessonText("payroll-and-plan", "vi", [[
    "Trung tâm cần website riêng, tên miền riêng, MoovPass hoặc Moov AI thì liên hệ MoovPark, không phải bấm nâng cấp.",
    "CENTER Professional cần Website và MoovPass thì có thể mua Website add-on ngay trong màn Gói cước. Hyper License và COMPLEX được cấp phát theo hợp đồng, không tự mua gói tại đây.",
], [
    "Đừng hứa với khách rằng Professional có website riêng hay MoovPass.",
    "Đừng nói Professional mặc định có Website và MoovPass: hai tính năng này chỉ mở sau khi Website add-on có hiệu lực.",
]]);

replaceLessonText("hyper-inbox-banner-and-ai", "vi", [[
    "Menu Hộp tin nhắn hiện hay ẩn theo loại tài khoản, giống MoovPass và Moov AI. Chỉ tài khoản thuộc cây COMPLEX hoặc CENTER gói Hyper License mới có. Tài khoản CENTER gói Trial hoặc Professional không thấy menu này, và nên nói dứt khoát như vậy thay vì nói \"có thể là do gói\". Lý do đơn giản: Hộp tin nhắn nhận yêu cầu từ trang public của trung tâm, mà trang public chỉ có ở nhóm tài khoản đó.",
    "Hộp tin nhắn mở cho chủ CENTER và COMPLEX. Tab Tư vấn dùng được cho CENTER nói chung; các tab Đơn khách và Đăng ký sự kiện chỉ xuất hiện khi tenant có Website và nguồn dữ liệu tương ứng. Vì vậy hãy kiểm từng tab theo entitlement thay vì kết luận cả Hộp tin nhắn bị khóa.",
], [
    "Banner đi theo gói: Trial bị chặn, từ Professional trở lên dùng được. Đây là điểm khác với MoovPass, Moov AI và Hộp tin nhắn, vì ba thứ đó đi theo loại tài khoản chứ không theo gói.",
    "Banner đi theo entitlement của gói. MoovPass đi kèm Website add-on, còn màn quản trị Moov AI mở cho chủ CENTER và COMPLEX để họ kiểm nội dung AI đang trả lời thay mặt trung tâm.",
], [
    "Menu Moov AI chỉ có ở cây COMPLEX và CENTER gói Hyper License, giống MoovPass.",
    "Menu quản trị Moov AI có ở cả CENTER và COMPLEX; quyền sử dụng và lượng credit thực tế vẫn theo entitlement AI của tenant.",
], [
    "Và đừng hứa Moov AI cho khách đang dùng Professional, vì menu đó chỉ có ở Hyper License.",
    "Phải phân biệt nhìn thấy màn quản trị với entitlement sử dụng AI; luôn kiểm gói và số dư credit trước khi cam kết với khách.",
]]);

replaceLessonText("public-tenant-content", "vi", [[
    "Trang công khai do chủ tổ hợp giữ",
    "Trang công khai do chủ tenant có Website giữ",
]]);

export default {
    role: "OPERATIONS",
    audienceRoles: ["CENTER", "COMPLEX"],
    accessMode: "ROLE_LOCKED",
    slug: "moovpark-operations-academy",
    level: "BEGINNER",
    sortOrder: 10,
    title: {
        vi: "Quản lý & vận hành MoovPark",
        en: "MoovPark Management & Operations",
        zh: "MoovPark 管理与运营",
        th: "การบริหารและดำเนินงาน MoovPark",
        id: "Manajemen & Operasional MoovPark",
        ms: "Pengurusan & Operasi MoovPark",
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
