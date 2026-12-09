import { createRequire } from "node:module";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { pathToFileURL } from "node:url";

const ROOT = join(import.meta.dirname, "..", "..", "..", "..");
const requireFromWeb = createRequire(join(ROOT, "moovpark-web/package.json"));
const { chromium } = requireFromWeb("playwright-core");

const CONTENT_DIR = join(ROOT, "moovpark-backend/scripts/academy/content/v2");
const OUTPUT_DIR = join(ROOT, "moovpark-web/public/academy-pdfs");
const TMP_DIR = join(ROOT, "moovpark-backend/build/academy-handbook-html");
const ROLES = ["operations", "partner", "parent", "teacher", "reception", "academic", "sales", "accountant", "hr", "gate-scanner", "cashier"];
const CHROME_CANDIDATES = [
    process.env.CHROME_PATH,
    chromium.executablePath(),
    "/home/dat-tran/.cache/ms-playwright/chromium-1255/chrome-linux64/chrome",
    "/home/dat-tran/.cache/ms-playwright/chromium-1248/chrome-linux64/chrome",
    "/home/dat-tran/.cache/ms-playwright/chromium-901522/chrome-linux/chrome",
].filter(Boolean);

const ROLE_LABEL = {
    OPERATIONS: "Chủ trung tâm / Chủ tổ hợp",
    PARTNER: "Chủ chi nhánh / Trưởng khu",
    PARENT: "Phụ huynh",
    TEACHER: "Giáo viên",
    RECEPTION: "Lễ tân",
    ACADEMIC: "Học vụ",
    SALES: "Kinh doanh tuyển sinh",
    ACCOUNTANT: "Kế toán",
    HR: "Nhân sự",
    GATE_SCANNER: "Nhân viên quét cổng",
    CASHIER: "Thu ngân quầy điểm",
};

function escapeHtml(value) {
    return String(value ?? "")
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

function inlineMarkdown(value) {
    let html = escapeHtml(value);
    html = html.replace(/`([^`]+)`/g, "<code>$1</code>");
    html = html.replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>");
    html = html.replace(/(https?:\/\/[^\s<]+)/g, '<a href="$1">$1</a>');
    return html;
}

function renderMarkdown(markdown) {
    const lines = String(markdown ?? "").replace(/\r\n/g, "\n").split("\n");
    const parts = [];
    const state = { list: null };
    let paragraph = [];

    const flushParagraph = () => {
        if (!paragraph.length) return;
        parts.push(`<p>${inlineMarkdown(paragraph.join(" "))}</p>`);
        paragraph = [];
    };
    const closeList = () => {
        if (!state.list) return "";
        const html = `</${state.list}>`;
        state.list = null;
        return html;
    };

    for (const rawLine of lines) {
        const line = rawLine.trim();
        if (!line) {
            flushParagraph();
            parts.push(closeList());
            continue;
        }
        const heading = /^(#{1,6})\s+(.+)$/.exec(line);
        if (heading) {
            flushParagraph();
            parts.push(closeList());
            const level = Math.min(heading[1].length + 1, 6);
            parts.push(`<h${level}>${inlineMarkdown(heading[2])}</h${level}>`);
            continue;
        }
        const bullet = /^[-*]\s+(.+)$/.exec(line);
        if (bullet) {
            flushParagraph();
            if (state.list !== "ul") {
                parts.push(closeList());
                parts.push("<ul>");
                state.list = "ul";
            }
            parts.push(`<li>${inlineMarkdown(bullet[1])}</li>`);
            continue;
        }
        const numbered = /^\d+\.\s+(.+)$/.exec(line);
        if (numbered) {
            flushParagraph();
            if (state.list !== "ol") {
                parts.push(closeList());
                parts.push("<ol>");
                state.list = "ol";
            }
            parts.push(`<li>${inlineMarkdown(numbered[1])}</li>`);
            continue;
        }
        parts.push(closeList());
        paragraph.push(line);
    }
    flushParagraph();
    parts.push(closeList());
    return parts.filter(Boolean).join("\n");
}

function formatDuration(totalSec) {
    const minutes = Math.round(totalSec / 60);
    const hours = Math.floor(minutes / 60);
    const rest = minutes % 60;
    if (!hours) return `${minutes} phút`;
    return rest ? `${hours} giờ ${rest} phút` : `${hours} giờ`;
}

function escapeRegExp(value) {
    return String(value).replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Bỏ heading trùng tiêu đề bài; nội dung seed thường mở đầu bằng `## <title>`. */
function cleanLessonContent(lesson) {
    let text = String(lesson.content?.vi ?? "").trim();
    const title = String(lesson.title?.vi ?? "").trim();
    if (!title) return text;
    const pattern = new RegExp(`^#{1,3}\\s+${escapeRegExp(title)}\\s*(?:\\r?\\n+|$)`, "i");
    for (let i = 0; i < 3; i += 1) {
        const next = text.replace(pattern, "").trimStart();
        if (next === text) break;
        text = next;
    }
    return text;
}

function absolutePractice(course, path) {
    const value = String(path ?? "").trim();
    if (!value) return "";
    if (/^https?:\/\//i.test(value)) return value;
    if (course.role === "TEACHER") return `https://teacher.moovpark.com${value}`;
    if (course.role === "PARENT") return `https://family.moovpark.com${value}`;
    if (course.role === "GATE_SCANNER") return `https://staff.moovpark.com${value}`;
    return `https://admin.moovpark.com${value}`;
}

function renderPractice(course, lesson) {
    if (!lesson.practicePath && !lesson.practiceLabel) return "";
    const url = absolutePractice(course, lesson.practicePath);
    return `
        <div class="practice">
            <strong>Mở phần mềm:</strong>
            ${escapeHtml(lesson.practiceLabel?.vi || lesson.practicePath)}
            ${url ? `<br><a href="${escapeHtml(url)}">${escapeHtml(url)}</a>` : ""}
        </div>
    `;
}

function renderToc(course) {
    return course.chapters.map((chapter, index) => `
        <li>
            <strong>Chương ${index + 1}: ${escapeHtml(chapter.title.vi)}</strong>
            <ol class="toc-lessons">
                ${chapter.lessons.map((lesson, lessonIndex) => `
                    <li>${index + 1}.${lessonIndex + 1} ${escapeHtml(lesson.title.vi)}</li>
                `).join("")}
            </ol>
        </li>
    `).join("");
}

function renderChapters(course) {
    return course.chapters.map((chapter, chapterIndex) => `
        <section class="chapter">
            <div class="chapter-kicker">Chương ${chapterIndex + 1}</div>
            <h1>${escapeHtml(chapter.title.vi)}</h1>
            ${chapter.lessons.map((lesson, lessonIndex) => `
                <section class="lesson">
                    <div class="lesson-kicker">Bài ${chapterIndex + 1}.${lessonIndex + 1}</div>
                    <h2>${escapeHtml(lesson.title.vi)}</h2>
                    ${renderMarkdown(cleanLessonContent(lesson))}
                    ${renderPractice(course, lesson)}
                </section>
            `).join("")}
        </section>
    `).join("");
}

function renderPracticeIndex(course) {
    const rows = course.chapters.flatMap((chapter) => chapter.lessons.map((lesson) => {
        const url = absolutePractice(course, lesson.practicePath);
        return `<tr>
            <td>${escapeHtml(lesson.title.vi)}</td>
            <td>${escapeHtml(lesson.practiceLabel?.vi || "")}</td>
            <td><a href="${escapeHtml(url)}">${escapeHtml(url)}</a></td>
        </tr>`;
    }));
    return rows.join("");
}

function renderHtml(course, generatedAt) {
    const lessons = course.chapters.flatMap((chapter) => chapter.lessons);
    const durationSec = lessons.reduce((sum, lesson) => sum + Number(lesson.durationSec || 0), 0);
    return `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<title>${escapeHtml(course.title.vi)}</title>
<style>
@page { size: A4; margin: 17mm 16mm 18mm; }
* { box-sizing: border-box; }
body { color: #172033; font-family: "Noto Sans", "DejaVu Sans", Arial, sans-serif; font-size: 12.5px; line-height: 1.6; margin: 0; }
h1, h2, h3, h4 { color: #0f172a; line-height: 1.28; page-break-after: avoid; }
h1 { font-size: 24px; margin: 0 0 14px; padding-bottom: 8px; border-bottom: 2px solid #0f766e; }
h2 { font-size: 18px; margin: 20px 0 8px; }
h3 { font-size: 14.5px; margin: 14px 0 6px; }
p { margin: 0 0 9px; orphans: 3; widows: 3; }
ul, ol { margin: 7px 0 12px 22px; padding: 0; }
li { margin: 3px 0; }
code { background: #eef4f5; color: #0f5f5a; border-radius: 3px; padding: 1px 4px; font-family: "DejaVu Sans Mono", Consolas, monospace; font-size: 0.94em; word-break: break-all; }
a { color: #0b5fa5; text-decoration: none; }
.cover { page-break-after: always; padding-top: 34mm; }
.brand { color: #0f766e; font-size: 13px; font-weight: 800; letter-spacing: .08em; text-transform: uppercase; }
.cover h1 { border: 0; font-size: 42px; line-height: 1.08; margin: 14px 0 18px; padding: 0; }
.cover .summary { color: #344054; font-size: 16px; max-width: 165mm; }
.cover .hint { margin-top: 24px; padding: 12px 14px; background: #f4f8f8; border-left: 4px solid #0f766e; color: #344054; font-size: 13px; }
.meta { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; border-top: 2px solid #0f766e; margin-top: 26px; padding-top: 15px; }
.meta-label { display: block; color: #667085; font-size: 10.5px; text-transform: uppercase; }
.meta-value { display: block; color: #101828; font-size: 15px; font-weight: 700; }
.toc { page-break-after: always; }
.toc ol { margin-left: 18px; }
.toc-lessons { list-style: none; margin-left: 12px; }
.chapter { page-break-before: always; }
.chapter-kicker, .lesson-kicker { color: #0f766e; font-size: 10.5px; font-weight: 800; letter-spacing: .06em; text-transform: uppercase; margin-top: 4px; }
.lesson { margin-top: 22px; }
.lesson h2 { border-bottom: 1px solid #d8e1ea; padding-bottom: 5px; }
.practice { background: #f7fafc; border-left: 4px solid #0f766e; padding: 9px 11px; margin: 12px 0 18px; page-break-inside: avoid; }
.practice a { word-break: break-all; }
.appendix { page-break-before: always; }
table { width: 100%; border-collapse: collapse; font-size: 11px; }
th, td { border: 1px solid #d8e1ea; padding: 6px 7px; text-align: left; vertical-align: top; }
th { background: #eef4f5; color: #0f172a; }
tr { page-break-inside: avoid; }
.small { color: #667085; font-size: 10.5px; }
</style>
</head>
<body>
<section class="cover">
    <div class="brand">MoovPark Academy · Sổ tay vai trò</div>
    <h1>${escapeHtml(course.title.vi)}</h1>
    <p class="summary">${escapeHtml(course.summary.vi)}</p>
    <div class="hint">
        Tài liệu này dùng kèm khoá học trên <strong>academy.moovpark.com</strong>.
        Mỗi bài có đường dẫn mở đúng màn hình trong phần mềm để làm theo.
        Khi quyền menu khác với tài liệu, kiểm gói cước hoặc quyền được giao trước khi báo lỗi.
    </div>
    <div class="meta">
        <div><span class="meta-label">Vai trò</span><span class="meta-value">${escapeHtml(ROLE_LABEL[course.role] || course.role)}</span></div>
        <div><span class="meta-label">Chương</span><span class="meta-value">${course.chapters.length}</span></div>
        <div><span class="meta-label">Bài</span><span class="meta-value">${lessons.length}</span></div>
        <div><span class="meta-label">Thời lượng</span><span class="meta-value">${formatDuration(durationSec)}</span></div>
    </div>
    <p class="small" style="margin-top:26px">Cập nhật: ${escapeHtml(generatedAt)} · Bản tiếng Việt · Mã khoá: ${escapeHtml(course.slug)}</p>
</section>

<section class="toc">
    <h1>Mục lục</h1>
    <ol>${renderToc(course)}</ol>
</section>

${renderChapters(course)}

<section class="appendix">
    <h1>Danh sách màn hình thực hành</h1>
    <p>Mở đúng màn hình để làm theo bài. Nếu link mở sai vai trò, đăng nhập lại bằng tài khoản của vai trò đó.</p>
    <table>
        <thead><tr><th>Bài</th><th>Nút thực hành</th><th>Đường dẫn</th></tr></thead>
        <tbody>${renderPracticeIndex(course)}</tbody>
    </table>
</section>
</body>
</html>`;
}

async function findChrome() {
    for (const candidate of CHROME_CANDIDATES) {
        if (candidate && existsSync(candidate)) return candidate;
    }
    throw new Error("No Chromium binary found. Set CHROME_PATH.");
}

async function main() {
    mkdirSync(OUTPUT_DIR, { recursive: true });
    mkdirSync(TMP_DIR, { recursive: true });
    const executablePath = await findChrome();
    const browser = await chromium.launch({ executablePath, args: ["--no-sandbox"] });
    const page = await browser.newPage();
    const generatedAt = new Date().toISOString().slice(0, 10);
    const manifest = [];

    for (const role of ROLES) {
        const mod = await import(pathToFileURL(join(CONTENT_DIR, `${role}.mjs`)).href + `?t=${Date.now()}`);
        const course = mod.default;
        const html = renderHtml(course, generatedAt);
        const htmlPath = join(TMP_DIR, `${course.slug}.html`);
        const pdfPath = join(OUTPUT_DIR, `${course.slug}.pdf`);
        writeFileSync(htmlPath, html, "utf8");
        await page.goto(pathToFileURL(htmlPath).href, { waitUntil: "load" });
        await page.pdf({
            path: pdfPath,
            format: "A4",
            printBackground: true,
            displayHeaderFooter: true,
            headerTemplate: "<div></div>",
            footerTemplate: `<div style="width:100%;font-size:8px;color:#667085;padding:0 16mm;display:flex;justify-content:space-between;"><span>MoovPark Academy · ${escapeHtml(course.title.vi)}</span><span><span class="pageNumber"></span>/<span class="totalPages"></span></span></div>`,
            margin: { top: "17mm", right: "16mm", bottom: "18mm", left: "16mm" },
        });
        const lessons = course.chapters.flatMap((chapter) => chapter.lessons);
        manifest.push({
            role: course.role,
            slug: course.slug,
            title: course.title.vi,
            file: `/academy-pdfs/${course.slug}.pdf`,
            chapters: course.chapters.length,
            lessons: lessons.length,
        });
        console.log(`${course.role}: ${course.slug}.pdf`);
    }

    writeFileSync(join(OUTPUT_DIR, "_manifest.json"), `${JSON.stringify({ generatedAt, language: "vi", courses: manifest }, null, 2)}\n`, "utf8");
    await browser.close();
}

main().catch((error) => {
    console.error(error);
    process.exitCode = 1;
});
