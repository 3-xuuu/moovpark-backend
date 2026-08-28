import centerSource from "./center.source24.mjs";
import complexSource from "./complex.mjs";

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
    "where-moovpass-credits-come-from": { accessPolicy: "HYPER_ROOT" },
    "three-common-gate-scan-issues": { accessPolicy: "HYPER_ROOT" },
    "inbox-where-every-request-lands": { accessPolicy: "HYPER_ROOT" },
    "banner-and-moov-ai": { accessPolicy: "HYPER_ROOT" },
};

const centerChapters = {
    "attendance-and-moovpass-chainwide": { accessPolicy: "HYPER_ROOT" },
    "admissions-and-communications": { accessPolicy: "HYPER_ROOT" },
};

const complexLessons = {
    "tenant-page-root-only": { accessPolicy: "HYPER_ROOT" },
    "tenant-content-tabs": { accessPolicy: "HYPER_ROOT" },
    "blog-and-about-chain-story": { accessPolicy: "HYPER_ROOT" },
};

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
        ...section(centerSource, "ROOT_COMMON", centerLessons, centerChapters),
        ...section(complexSource, "COMPLEX_ROOT", complexLessons),
    ],
};
