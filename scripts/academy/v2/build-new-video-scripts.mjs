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
    cashier: "Thu ngân quầy điểm",
};

function speakable(markdown) {
    return String(markdown)
        .replace(/^#{1,6}\s+/gm, "")
        .replace(/\*\*([^*]+)\*\*/g, "$1")
        .replace(/`([^`]+)`/g, "$1")
        .replace(/^\s*[-*]\s+/gm, "")
        .replace(/\n{3,}/g, "\n\n")
        .trim();
}

const lines = [];
lines.push("# Academy v2 — lời thoại 21 video mới");
lines.push("");
lines.push("Sinh tự động từ `scripts/academy/content/v2/*.mjs`. Chỉ chứa tiếng Việt để đọc/ghi hình.");
lines.push("Không đọc tên file, không đọc ký hiệu markdown. Mỗi mục là một video.");
lines.push("");

let index = 0;
for (const row of manifest) {
    if (!row.newLessons.length) continue;
    const course = (await import(join(ROOT, "moovpark-backend/scripts/academy/content/v2", `${row.role}.mjs`))).default;
    const bySlug = new Map(course.chapters.flatMap((ch) => ch.lessons.map((l) => [l.slug, { chapter: ch, lesson: l }])));
    lines.push(`## ${COURSE_TITLES[row.role] ?? row.role}`);
    lines.push("");
    for (const slug of row.newLessons) {
        const found = bySlug.get(slug);
        if (!found) continue;
        index += 1;
        lines.push(`### ${index}. ${found.lesson.title.vi}`);
        lines.push("");
        lines.push(`- Route quay: \`${found.lesson.practicePath}\``);
        lines.push(`- Thời lượng đọc: khoảng ${Math.max(2, Math.round(found.lesson.durationSec / 60))} phút`);
        lines.push("");
        lines.push(speakable(found.lesson.content.vi));
        lines.push("");
    }
}

writeFileSync(join(ROOT, "docs/ACADEMY_V2_NEW_VIDEO_SCRIPTS.md"), `${lines.join("\n")}\n`, "utf8");
console.log(`Wrote docs/ACADEMY_V2_NEW_VIDEO_SCRIPTS.md with ${index} scripts`);
