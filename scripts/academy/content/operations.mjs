import centerSource from "./center.source24.mjs";
import complexSource from "./complex.mjs";
import partnerSource from "./partner.source24.mjs";

const clone = (value) => structuredClone(value);

function section(course, defaultPolicy, lessonRules = {}, chapterRules = {}) {
    return clone(course.chapters).map((chapter) => {
        const chapterRule = chapterRules[chapter.slug] ?? {};
        return {
            ...chapter,
            accessPolicy: chapterRule.accessPolicy ?? defaultPolicy,
            requiredCapabilities: chapterRule.requiredCapabilities,
            lessons: chapter.lessons.map((lesson) => ({
                ...lesson,
                accessPolicy: lessonRules[lesson.slug]?.accessPolicy ?? defaultPolicy,
                requiredCapabilities: lessonRules[lesson.slug]?.requiredCapabilities,
            })),
        };
    });
}

const centerLessons = {
    "where-moovpass-credits-come-from": { accessPolicy: "CENTER_HYPER" },
    "three-common-gate-scan-issues": { accessPolicy: "CENTER_HYPER" },
    "inbox-where-every-request-lands": { accessPolicy: "CENTER_HYPER" },
    "banner-and-moov-ai": { accessPolicy: "CENTER_HYPER" },
};

const centerChapters = {
    "attendance-and-moovpass-chainwide": { accessPolicy: "CENTER_HYPER" },
    "admissions-and-communications": { accessPolicy: "CENTER_HYPER" },
};

const complexLessons = {
    "tenant-page-root-only": { accessPolicy: "HYPER_ROOT" },
    "tenant-content-tabs": { accessPolicy: "HYPER_ROOT" },
    "blog-and-about-chain-story": { accessPolicy: "HYPER_ROOT" },
};

const cap = (...requiredCapabilities) => ({ accessPolicy: "PARTNER", requiredCapabilities });
const partnerLessons = {
    "partner-settings-and-translation-review": { accessPolicy: "PARTNER_HYPER_TREE" },
    "partner-manage-students-when-delegated": cap("MANAGE_STUDENTS"),
    "partner-run-events": { accessPolicy: "PARTNER_HYPER_TREE" },
    "partner-manage-bank-account-when-delegated": cap("MANAGE_BANK_ACCOUNTS"),
    "partner-prepare-payroll-for-approval": cap("PREPARE_BRANCH_PAYROLL"),
    "partner-manage-staff-when-delegated": cap("MANAGE_STAFF"),
    "partner-recruit-when-delegated": cap("MANAGE_RECRUITMENT"),
    "partner-operate-moovpass-when-delegated": {
        accessPolicy: "PARTNER_HYPER_TREE",
        requiredCapabilities: ["MANAGE_MOOVPASS"],
    },
    "partner-send-class-notifications-when-delegated": cap("MANAGE_NOTIFICATIONS"),
    "partner-use-reports-when-delegated": cap("MANAGE_REPORTS"),
    "partner-issue-certificates-when-delegated": cap("MANAGE_CERTIFICATES"),
};

const partnerChapters = {
    "partner-registration-student-attendance": {
        accessPolicy: "PARTNER_HYPER_TREE",
        requiredCapabilities: ["MANAGE_STUDENTS"],
    },
    "partner-revenue-invoices-and-payroll": {
        requiredCapabilities: ["MANAGE_BANK_ACCOUNTS", "PREPARE_BRANCH_PAYROLL"],
    },
    "partner-delegated-people-and-services": {
        accessPolicy: "PARTNER_HYPER_TREE",
        requiredCapabilities: ["MANAGE_STAFF", "MANAGE_RECRUITMENT", "MANAGE_MOOVPASS", "MANAGE_NOTIFICATIONS"],
    },
    "partner-quality-reports-certificates": {
        requiredCapabilities: ["MANAGE_REPORTS", "MANAGE_CERTIFICATES"],
    },
};

export default {
    role: "OPERATIONS",
    audienceRoles: ["CENTER", "COMPLEX", "PARTNER"],
    accessMode: "ROLE_LOCKED",
    slug: "moovpark-operations-academy",
    level: "BEGINNER",
    sortOrder: 10,
    title: {
        vi: "Vận hành MoovPark: Center, Complex và Partner",
        en: "MoovPark operations: Center, Complex, and Partner",
        zh: "MoovPark 运营：Center、Complex 与 Partner",
        th: "การดำเนินงาน MoovPark: Center, Complex และ Partner",
        id: "Operasional MoovPark: Center, Complex, dan Partner",
        ms: "Operasi MoovPark: Center, Complex dan Partner",
    },
    summary: {
        vi: "Một lộ trình chung cho chủ trung tâm, chủ tổ hợp và quản lý chi nhánh; bài ngoài quyền được hiển thị ở trạng thái khóa.",
        en: "One shared path for center owners, complex owners, and branch managers, with unavailable lessons visibly locked.",
        zh: "面向中心负责人、综合体负责人和分校经理的统一学习路径，无权限课程会显示为锁定。",
        th: "เส้นทางการเรียนรู้ร่วมสำหรับเจ้าของศูนย์ เจ้าของคอมเพล็กซ์ และผู้จัดการสาขา โดยบทเรียนที่ไม่มีสิทธิ์จะถูกล็อก",
        id: "Satu jalur bersama untuk pemilik center, pemilik complex, dan manajer cabang; pelajaran tanpa izin ditampilkan terkunci.",
        ms: "Satu laluan bersama untuk pemilik center, pemilik complex dan pengurus cawangan; pelajaran tanpa kebenaran dipaparkan terkunci.",
    },
    description: {
        vi: "Course hợp nhất toàn bộ tài liệu vận hành theo cây tổ chức. Hệ thống tự mở bài phù hợp với role, gói Center Pro/Hyper Licensing, loại root và capability được ủy quyền cho Partner.",
        en: "This course combines the complete operating guide. Lessons open automatically according to role, Center Pro or Hyper Licensing plan, root type, and delegated Partner capabilities.",
        zh: "本课程合并完整运营指南，并根据角色、Center Pro 或 Hyper Licensing 套餐、根节点类型及 Partner 授权能力自动开放课程。",
        th: "คอร์สนี้รวมคู่มือการดำเนินงานทั้งหมด และเปิดบทเรียนอัตโนมัติตามบทบาท แพ็กเกจ Center Pro หรือ Hyper Licensing ประเภท root และ capability ที่มอบให้ Partner",
        id: "Kursus ini menggabungkan panduan operasional lengkap dan membuka pelajaran berdasarkan role, paket Center Pro atau Hyper Licensing, jenis root, serta capability Partner yang didelegasikan.",
        ms: "Kursus ini menggabungkan panduan operasi lengkap dan membuka pelajaran berdasarkan role, pelan Center Pro atau Hyper Licensing, jenis root serta capability Partner yang diwakilkan.",
    },
    chapters: [
        ...section(centerSource, "CENTER_ROOT", centerLessons, centerChapters),
        ...section(complexSource, "COMPLEX_ROOT", complexLessons),
        ...section(partnerSource, "PARTNER", partnerLessons, partnerChapters),
    ],
};
