import { execFileSync } from "node:child_process";
import { readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";

const ROOT = "/data/projects/source/moovpark";
const manifest = JSON.parse(readFileSync(join(ROOT, "moovpark-backend/scripts/academy/content/v2/manifest.json"), "utf8"));
const COURSE_TITLES = {
    operations: "Quản lý & vận hành MoovPark",
    partner: "Điều hành chi nhánh",
    parent: "Dùng Moov Family mỗi ngày",
    teacher: "Giáo viên quản lý lớp học",
    reception: "Lễ tân vận hành quầy",
    academic: "Học vụ vận hành chương trình",
    sales: "Tư vấn tuyển sinh",
    accountant: "Kế toán thu tiền và bảng lương",
    hr: "Tuyển dụng và quản lý nhân sự",
    "gate-scanner": "Quét cổng và check-in",
    cashier: "Thu ngân quầy điểm",
};
const V1_DATE = {
    operations: "2026-09-24",
    partner: "2026-09-22",
    parent: "2026-09-22",
    teacher: "2026-09-22",
    reception: "2026-09-24",
    academic: "2026-09-24",
    sales: "2026-09-24",
    accountant: "2026-09-24",
    hr: "2026-09-24",
    "gate-scanner": "2026-09-24",
    cashier: null,
};

function gitDate(repo, path) {
    try {
        const out = execFileSync("git", ["-C", join(ROOT, repo), "log", "-1", "--format=%cs", "--", path], {
            encoding: "utf8",
            stdio: ["ignore", "pipe", "ignore"],
        }).trim();
        return out || null;
    } catch {
        return null;
    }
}

function sourceFor(path) {
    const clean = String(path ?? "").replace(/^https?:\/\/[^/]+/, "");
    if (clean.includes("family.moovpark.com") || path?.includes("family.moovpark.com")) {
        const screen = new URL(path).searchParams.get("screen") ?? "home";
        return { repo: "moovpark-family-web", path: `src/screens/${screen}.tsx` };
    }
    if (path?.includes("staff.moovpark.com")) {
        return { repo: "moovpark-staff-web", path: "src" };
    }
    if (path?.startsWith("https://center.moovpark.com")) {
        return { repo: "moovpark-web", path: "src/app/admin/(dashboard)" };
    }
    if (clean.startsWith("/admin")) {
        const base = clean.split("?")[0].replace(/\/$/, "").replace(/^\/admin/, "");
        return { repo: "moovpark-web", path: `src/app/admin/(dashboard)${base}` };
    }
    const teacherPrefixes = ["/profile", "/schedule", "/classes", "/assignment", "/reports", "/payslip", "/wallet", "/settings", "/reviews", "/coaching", "/growth-profile", "/live", "/point-rewards"];
    if (teacherPrefixes.some((prefix) => clean.startsWith(prefix)) || clean === "/") {
        const base = clean.split("?")[0].replace(/\/$/, "");
        return { repo: "moovpark-teacher-web", path: `src/app/[locale]/(app)${base === "/" ? "" : base}` };
    }
    return null;
}

function lessonLines(role, course) {
    return course.chapters.flatMap((ch) => ch.lessons.map((lessonItem) => ({ chapter: ch, lesson: lessonItem })));
}

const lines = [];
lines.push("# Academy v2 — kế hoạch quay video");
lines.push("");
lines.push("Ngày lập: 2026-12-09. Nguồn: `scripts/academy/content/v2/manifest.json` + ngày commit gần nhất của route thực hành.");
lines.push("");
lines.push("## Cách đọc");
lines.push("");
lines.push("- **RECORD**: bài mới, chưa từng có video.");
lines.push("- **RECORD/TYPE**: bài cũ từng bị emit `ARTICLE`; dù đã có file video, player không phát. Đổi sang `VIDEO` và dán `video_url` (hoặc quay lại nếu không có master).");
lines.push("- **REVIEW**: bài cũ, route nguồn đã đổi sau ngày viết script cũ; xem lại flow trước khi dùng tiếp.");
lines.push("- **KEEP**: route không đổi sau ngày viết script cũ; giữ video nếu master còn.");
lines.push("");
lines.push("> Không có DB production trong phiên này nên không đọc được `video_url` thực tế. Cột hành động là kết luận từ mã nguồn, không phải từ file video.");
lines.push("");

let totalNew = 0;
let totalType = 0;
let totalReview = 0;
let totalKeep = 0;

for (const row of manifest) {
    const course = await import(join(ROOT, "moovpark-backend/scripts/academy/content/v2", `${row.role}.mjs`));
    const newSet = new Set(row.newLessons);
    const allLessons = lessonLines(row.role, course.default);
    const v1Date = V1_DATE[row.role];
    lines.push(`## ${COURSE_TITLES[row.role] ?? row.role} (${row.role})`);
    lines.push("");
    lines.push("| Bài | Loại | Route | Nguồn đổi cuối | Hành động |");
    lines.push("|---|---|---|---|---|");
    for (const { lesson } of allLessons) {
        const source = sourceFor(lesson.practicePath);
        const changed = source ? gitDate(source.repo, source.path) : null;
        let action = "KEEP";
        let reason = changed ?? "—";
        if (newSet.has(lesson.slug)) {
            action = "RECORD";
            totalNew += 1;
        } else if (row.role === "operations") {
            action = "RECORD/TYPE";
            totalType += 1;
        } else if (v1Date && changed && changed > v1Date) {
            action = "REVIEW";
            totalReview += 1;
        } else {
            totalKeep += 1;
        }
        lines.push(`| ${lesson.title.vi.replace(/\|/g, "\\|")} | ${lesson.lessonType} | \`${lesson.practicePath ?? ""}\` | ${reason} | **${action}** |`);
    }
    lines.push("");
}

const head = lines.slice(0, 12);
head.push(`Tổng hợp: **${totalNew} bài mới phải quay**, **${totalType} bài OPERATIONS cũ phải đổi type/dán video**, **${totalReview} bài cũ nên xem lại flow**, **${totalKeep} bài giữ nguyên**.`);
head.push("");
const output = [...head, ...lines.slice(12)].join("\n");
writeFileSync(join(ROOT, "docs/ACADEMY_V2_VIDEO_PLAN.md"), `${output}\n`, "utf8");
console.log({ totalNew, totalType, totalReview, totalKeep, out: "docs/ACADEMY_V2_VIDEO_PLAN.md" });
