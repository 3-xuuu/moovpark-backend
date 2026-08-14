import { writeFileSync } from "node:fs";
import { join } from "node:path";
import { pathToFileURL } from "node:url";
import { parseRole } from "./parse-seed.mjs";

const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

const FALLBACK_HEADINGS = {
    vi: { quick: "Cách kiểm tra nhanh", note: "Ghi chú vận hành" },
    en: { quick: "Quick check", note: "Operational note" },
    zh: { quick: "快速检查", note: "运营备注" },
    th: { quick: "ตรวจเร็ว", note: "บันทึกการปฏิบัติงาน" },
    id: { quick: "Cek cepat", note: "Catatan operasional" },
    ms: { quick: "Semakan cepat", note: "Nota operasi" },
};

const NEW_META = {
    CENTER: {
        file: "center",
        slug: "moovpark-for-center-owner",
        title: {
            vi: "MoovPark cho chủ trung tâm",
            en: "MoovPark for center owners",
            zh: "面向中心负责人的 MoovPark",
            th: "MoovPark สำหรับเจ้าของศูนย์",
            id: "MoovPark untuk pemilik pusat",
            ms: "MoovPark untuk pemilik pusat",
        },
        summary: {
            vi: "Nhìn toàn chuỗi, phân quyền cho chi nhánh và kiểm soát vận hành từ tầng trung tâm.",
            en: "See the whole chain, delegate to branches, and control operations from the center layer.",
            zh: "查看整条连锁，向分校授权，并从总部层控制运营。",
            th: "มองเห็นทั้งเครือข่าย มอบสิทธิ์ให้สาขา และควบคุมการดำเนินงานจากระดับศูนย์",
            id: "Melihat seluruh rantai, mendelegasikan ke cabang, dan mengendalikan operasional dari tingkat pusat.",
            ms: "Melihat seluruh rantaian, mewakilkan kepada cawangan dan mengawal operasi dari peringkat pusat.",
        },
        description: {
            vi: "Khoá này giúp CENTER quản trị chuỗi MoovPark ở tầng root: mở chi nhánh, phân quyền vận hành, quản nhân sự dùng chung, theo dõi điểm danh, MoovPass, tài chính, tuyển sinh, thông báo, báo cáo, chứng chỉ và phản hồi chất lượng.",
            en: "This course helps CENTER users manage the MoovPark chain at root level: branches, delegation, shared people, attendance, MoovPass, finance, admissions, notifications, reports, certificates, and quality feedback.",
            zh: "本课程帮助 CENTER 用户在 root 层管理 MoovPark 连锁：分校、授权、共享人员、考勤、MoovPass、财务、招生、通知、报表、证书和质量反馈。",
            th: "คอร์สนี้ช่วยผู้ใช้ CENTER บริหารเครือข่าย MoovPark ในระดับ root: สาขา delegation บุคลากรร่วม attendance MoovPass การเงิน admissions notifications reports certificates และ feedback คุณภาพ",
            id: "Kursus ini membantu pengguna CENTER mengelola rantai MoovPark di level root: cabang, delegasi, orang bersama, attendance, MoovPass, finance, admissions, notifications, reports, certificates, dan feedback mutu.",
            ms: "Kursus ini membantu pengguna CENTER mengurus rantaian MoovPark di tahap root: cawangan, delegation, orang dikongsi, attendance, MoovPass, finance, admissions, notifications, reports, certificates dan feedback kualiti.",
        },
    },
    RECEPTION: {
        file: "reception",
        slug: "moovpark-for-reception",
        title: {
            vi: "MoovPark cho lễ tân",
            en: "MoovPark for reception",
            zh: "面向前台的 MoovPark",
            th: "MoovPark สำหรับแผนกต้อนรับ",
            id: "MoovPark untuk resepsionis",
            ms: "MoovPark untuk penyambut tetamu",
        },
        summary: {
            vi: "Tiếp nhận khách, theo dõi đăng ký, hỗ trợ MoovPass và chuyển việc đúng người trong chi nhánh.",
            en: "Receive leads, track registrations, support MoovPass, and hand work to the right branch owner.",
            zh: "接待客户、跟踪报名、支持 MoovPass，并把事务转给分校内正确负责人。",
            th: "รับลูกค้า ติดตาม registrations สนับสนุน MoovPass และส่งต่องานให้เจ้าของงานที่ถูกต้องในสาขา",
            id: "Menerima prospek, melacak registrations, mendukung MoovPass, dan meneruskan pekerjaan ke pemilik yang tepat di cabang.",
            ms: "Menerima prospek, menjejak registrations, menyokong MoovPass dan menyerahkan kerja kepada pemilik yang betul di cawangan.",
        },
        description: {
            vi: "Khoá này hướng dẫn RECEPTION làm đúng phạm vi quầy: đọc dashboard, xử lý Inbox, tạo và kiểm hồ sơ học viên, theo dõi đăng ký, xác nhận thanh toán có chứng từ, hỗ trợ MoovPass/scan và chuyển việc ngoài quyền cho đúng người.",
            en: "This course teaches RECEPTION users to work within front-desk scope: dashboard, Inbox, student profiles, registrations, payment proof, MoovPass/scan support, and proper escalation.",
            zh: "本课程指导 RECEPTION 在前台范围内工作：dashboard、Inbox、学员档案、报名、付款凭证、MoovPass/扫码支持和正确升级处理。",
            th: "คอร์สนี้สอน RECEPTION ทำงานใน scope เคาน์เตอร์: dashboard, Inbox, student profiles, registrations, payment proof, MoovPass/scan support และ escalation ที่ถูกต้อง",
            id: "Kursus ini mengajarkan RECEPTION bekerja dalam scope front desk: dashboard, Inbox, profil siswa, registrations, bukti pembayaran, dukungan MoovPass/scan, dan eskalasi yang tepat.",
            ms: "Kursus ini mengajar RECEPTION bekerja dalam skop front desk: dashboard, Inbox, profil pelajar, registrations, bukti bayaran, sokongan MoovPass/scan dan eskalasi yang betul.",
        },
    },
    ACADEMIC: {
        file: "academic",
        slug: "moovpark-for-academic",
        title: {
            vi: "MoovPark cho học vụ",
            en: "MoovPark for academic teams",
            zh: "面向教务团队的 MoovPark",
            th: "MoovPark สำหรับทีมวิชาการ",
            id: "MoovPark untuk tim akademik",
            ms: "MoovPark untuk pasukan akademik",
        },
        summary: {
            vi: "Quản lý chương trình, khoá học, lớp, giáo viên, tài liệu và chất lượng học tập.",
            en: "Manage programs, courses, classes, teachers, materials, and learning quality.",
            zh: "管理项目、课程、班级、教师、材料和学习质量。",
            th: "จัดการ programs, courses, classes, teachers, materials และคุณภาพการเรียน",
            id: "Mengelola programs, courses, classes, teachers, materials, dan kualitas belajar.",
            ms: "Mengurus programs, courses, classes, teachers, materials dan kualiti pembelajaran.",
        },
        description: {
            vi: "Khoá này hướng dẫn ACADEMIC kiểm soát cây nội dung học thuật: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates và notifications trong phạm vi học vụ.",
            en: "This course teaches ACADEMIC users to control the academic content tree: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates, and notifications.",
            zh: "本课程指导 ACADEMIC 控制教学内容树：Programs、Courses、Classes、Schedules、Teacher Assignments、Lessons、批量导入、报告模板、考勤、证书和通知。",
            th: "คอร์สนี้สอน ACADEMIC ควบคุม academic content tree: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates และ notifications",
            id: "Kursus ini mengajarkan ACADEMIC mengontrol pohon konten akademik: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates, dan notifications.",
            ms: "Kursus ini mengajar ACADEMIC mengawal pokok kandungan akademik: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates dan notifications.",
        },
    },
};

const PATH_OVERRIDES = {
    RECEPTION: {
        "reception-what-reception-owns": "/admin?role=reception",
        "reception-daily-checklist": "/admin/inbox?queue=today",
        "reception-what-reception-does-not-do": "/admin?boundary=reception",
        "reception-escalation-basics": "/admin/inbox?handoff=1",
        "reception-create-student-profile": "/admin/students?action=create",
        "reception-transfer-not-recreate": "/admin/students?mode=transfer",
        "reception-bulk-import-basics": "/admin/students?import=preview",
        "reception-bulk-import-dedupe-rules": "/admin/students?import=dedupe",
        "reception-registration-intake": "/admin/registrations?status=new",
        "reception-payment-proof-required": "/admin/registrations?payment-proof=required",
        "reception-confirm-triggers-revenue-and-moovpass": "/admin/registrations?confirm=effects",
        "reception-what-if-confirm-fails": "/admin/registrations?error=confirm",
        "reception-moovpass-basics": "/admin/moovpass?tab=cards",
        "reception-moovpass-expiry-first-scan": "/admin/moovpass?rule=first-scan",
        "reception-gate-issue-unconfirmed-registration": "/admin/scan?issue=unconfirmed-registration",
        "reception-gate-issue-expired-or-wrong-class": "/admin/scan?issue=expired-or-wrong-class",
        "reception-inbox-three-sources": "/admin/inbox?sources=3",
        "reception-inbox-response-discipline": "/admin/inbox?status-discipline=1",
        "reception-reply-in-inbox": "/admin/inbox?reply=in-system",
        "reception-small-center-dual-role": "/admin/guest-orders?dual-role=sales",
        "reception-no-invoice-access": "/admin?boundary=no-invoices",
        "reception-no-certificates-no-full-attendance": "/admin/students?boundary=certificates-attendance",
        "reception-what-reception-can-check": "/admin/registrations?checkable=1",
        "reception-escalation-checklist": "/admin/inbox?handoff-checklist=1",
    },
    ACADEMIC: {
        "academic-role-overview": "/admin/programs?role=academic",
        "academic-content-tree": "/admin/programs?tree=program-course-class-lesson",
        "academic-not-reception": "/admin/classes?boundary=not-reception",
        "academic-not-accountant": "/admin/programs?boundary=not-accountant",
        "academic-create-program": "/admin/programs?action=create",
        "academic-program-course-relation": "/admin/courses?relation=program",
        "academic-program-quota": "/admin/programs?quota=plan",
        "academic-course-unlimited": "/admin/courses?limit=unlimited",
        "academic-open-class-from-course": "/admin/classes?action=create-from-course",
        "academic-class-schedule": "/admin/schedules?check=conflicts",
        "academic-number-of-sessions-moovpass": "/admin/classes?field=numberOfSessions",
        "academic-term-based-class": "/admin/classes?mode=term",
        "academic-teacher-pool": "/admin/teachers?scope=root-pool",
        "academic-assign-teacher-to-class": "/admin/teacher-assignments?action=assign",
        "academic-schedule-conflict": "/admin/teacher-assignments?check=schedule-conflict",
        "academic-teacher-workload": "/admin/teachers?view=workload",
        "academic-lesson-vs-academy-lesson": "/admin/classes?concept=lesson-vs-academy",
        "academic-create-lesson": "/admin/courses?lessons=create",
        "academic-attach-materials": "/admin/courses?lessons=materials",
        "academic-lesson-order": "/admin/courses?lessons=order",
        "academic-bulk-import-overview": "/admin/programs?import=overview",
        "academic-bulk-import-preview-commit": "/admin/classes?import=preview-commit",
        "academic-report-templates-access": "/admin/reports?templates=access",
        "academic-report-templates-usage": "/admin/reports?templates=builder",
    },
};

function withAllLangs(value, fallback) {
    const out = {};
    for (const lang of LANGS) out[lang] = value?.[lang] || fallback?.[lang] || fallback?.vi || value?.vi || "";
    return out;
}

function quickAddition(lang, title, practicePath, practiceLabel) {
    const h = FALLBACK_HEADINGS[lang];
    if (lang === "vi") {
        return `### ${h.quick}\n\n- Mở ${practiceLabel.vi}.\n- Đối chiếu bài \"${title.vi}\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\n${h.note}: Đường thực hành của bài này là \`${practicePath}\`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.`;
    }
    if (lang === "zh") {
        return `### ${h.quick}\n\n- 打开 ${practiceLabel.zh}。\n- 将「${title.zh}」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n${h.note}: 本课练习路径是 \`${practicePath}\`；请在该页面检查痕迹，不要用外部文件替代。`;
    }
    if (lang === "th") {
        return `### ${h.quick}\n\n- เปิด ${practiceLabel.th}\n- เทียบ \"${title.th}\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\n${h.note}: path ฝึกของบทนี้คือ \`${practicePath}\`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ`;
    }
    if (lang === "id") {
        return `### ${h.quick}\n\n- Buka ${practiceLabel.id}.\n- Cocokkan \"${title.id}\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\n${h.note}: Path latihan pelajaran ini adalah \`${practicePath}\`; gunakan layar itu untuk memeriksa jejak, bukan file luar.`;
    }
    if (lang === "ms") {
        return `### ${h.quick}\n\n- Buka ${practiceLabel.ms}.\n- Padankan \"${title.ms}\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\n${h.note}: Laluan latihan pelajaran ini ialah \`${practicePath}\`; gunakan skrin itu untuk menyemak jejak, bukan fail luar.`;
    }
    return `### ${h.quick}\n\n- Open ${practiceLabel.en}.\n- Compare \"${title.en}\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\n${h.note}: This lesson's practice path is \`${practicePath}\`; use that screen to check the audit trail, not an outside file.`;
}

function repairMarkdown(text, title, lang, practicePath, practiceLabel) {
    let out = String(text ?? "").replace(/\r\n/g, "\n").replace(/\r/g, "\n").trim();
    if (!out.includes("\n")) {
        out = out
            .replace(/\s+(#{2,6}\s+)/g, "\n\n$1")
            .replace(/\s+([1-9][0-9]?\.\s+)/g, "\n$1")
            .replace(/\s+([-*]\s+)/g, "\n$1")
            .replace(/[ \t]{2,}/g, " ")
            .trim();
    }

    if (!out.split("\n").some((line) => line.startsWith("## "))) {
        out = `## ${title[lang]}\n\n${out}`;
    }
    if (!out.split("\n").some((line) => line.startsWith("### "))) {
        out += `\n\n### ${FALLBACK_HEADINGS[lang].note}\n\n${title[lang]}`;
    }
    if (lang === "vi" && out.length < 600) {
        out += `\n\n${quickAddition(lang, title, practicePath, practiceLabel)}`;
    } else if (lang !== "vi" && out.length < 600) {
        out += `\n\n${quickAddition(lang, title, practicePath, practiceLabel)}`;
    }
    return out;
}

function optionText(question, option) {
    const fromI18n = question.optionsI18n?.[`option.${option.key}`];
    if (fromI18n) return withAllLangs(fromI18n, { vi: option.text });
    return withAllLangs(null, { vi: option.text });
}

function convertQuestion(question) {
    let correctSeen = false;
    return {
        question: withAllLangs(question.questionI18n, { vi: question.question }),
        options: question.options.map((option) => {
            const correct = option.correct === true && !correctSeen;
            if (option.correct === true) correctSeen = true;
            return {
                key: option.key,
                text: optionText(question, option),
                correct,
            };
        }),
        explanation: withAllLangs(question.explanationI18n, { vi: question.explanation }),
    };
}

function convertLesson(role, lesson) {
    const title = withAllLangs(lesson.titleI18n, { vi: lesson.title });
    const practicePath = PATH_OVERRIDES[role]?.[lesson.slug] || lesson.practicePath;
    const practiceLabel = withAllLangs(lesson.practiceLabelI18n, { vi: lesson.practiceLabel });
    const sourceContent = withAllLangs(lesson.contentHtmlI18n, { vi: lesson.contentHtml });
    const content = {};
    for (const lang of LANGS) {
        content[lang] = repairMarkdown(sourceContent[lang], title, lang, practicePath, practiceLabel);
    }
    return {
        slug: lesson.slug,
        title,
        content,
        practicePath,
        practiceLabel,
        durationSec: Number(lesson.durationSec || 420),
    };
}

function convertRole(role) {
    const meta = NEW_META[role];
    const courses = parseRole(role);
    if (courses.length !== 6) {
        throw new Error(`${role} conversion expects 6 legacy courses, got ${courses.length}. Refusing to convert an already-new seed.`);
    }
    return {
        role,
        slug: meta.slug,
        title: meta.title,
        summary: meta.summary,
        description: meta.description,
        chapters: courses.map((course) => {
            const lessons = course.modules
                .flatMap((module) => module.lessons)
                .filter((lesson) => (lesson.lessonType || "ARTICLE") === "ARTICLE")
                .map((lesson) => convertLesson(role, lesson));
            return {
                slug: course.slug,
                title: withAllLangs(course.titleI18n, { vi: course.title }),
                lessons,
                quiz: {
                    questions: course.questions.map(convertQuestion),
                },
            };
        }),
    };
}

function serialize(value) {
    return `export default ${JSON.stringify(value, null, 4)};\n`;
}

async function main() {
    const requested = process.argv.slice(2).map((role) => role.toUpperCase());
    const roles = requested.length ? requested : ["CENTER", "RECEPTION", "ACADEMIC"];
    for (const role of roles) {
        if (!NEW_META[role]) throw new Error(`Unsupported role: ${role}`);
        const course = convertRole(role);
        const outPath = join(import.meta.dirname, "content", `${NEW_META[role].file}.mjs`);
        writeFileSync(outPath, serialize(course), "utf8");
        const lessonCount = course.chapters.reduce((sum, chapter) => sum + chapter.lessons.length, 0);
        const questionCount = course.chapters.reduce((sum, chapter) => sum + chapter.quiz.questions.length, 0);
        console.log(`wrote ${outPath} lessons=${lessonCount} questions=${questionCount}`);
    }
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
    main().catch((error) => {
        console.error(error.stack || error.message);
        process.exit(1);
    });
}
