import { execFileSync } from "node:child_process";
import {
    existsSync,
    mkdirSync,
    readdirSync,
    rmSync,
    statSync,
    writeFileSync,
} from "node:fs";
import { join } from "node:path";
import { pathToFileURL } from "node:url";

const DEFAULT_ROLES = ["center", "partner", "teacher", "reception", "academic"];
const requestedRoles = process.argv.slice(2).map((role) => role.toLowerCase());
const ROLES = requestedRoles.length ? requestedRoles : DEFAULT_ROLES;
const LANG = "vi";
const CHROME_PATH = process.env.CHROME_PATH || "C:/Program Files/Google/Chrome/Application/chrome.exe";
const CONTENT_DIR = join(import.meta.dirname, "content");
const REPO_ROOT = join(import.meta.dirname, "..", "..", "..");
const OUTPUT_DIR = join(REPO_ROOT, "academy-pdfs");
const TMP_DIR = join(import.meta.dirname, "..", "..", "build", "academy-course-pdf-html");

const ROLE_LABEL = {
    CENTER: "Chủ trung tâm",
    PARTNER: "Đối tác chi nhánh",
    TEACHER: "Giáo viên",
    RECEPTION: "Lễ tân",
    ACADEMIC: "Học thuật",
};

function tr(value) {
    if (typeof value === "string") return value;
    return value?.[LANG] || "";
}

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
    return html;
}

function closeList(state) {
    if (!state.list) return "";
    const html = `</${state.list}>`;
    state.list = null;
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

    for (const rawLine of lines) {
        const line = rawLine.trim();
        if (!line) {
            flushParagraph();
            parts.push(closeList(state));
            continue;
        }

        const heading = /^(#{1,6})\s+(.+)$/.exec(line);
        if (heading) {
            flushParagraph();
            parts.push(closeList(state));
            const level = Math.min(heading[1].length + 1, 6);
            parts.push(`<h${level}>${inlineMarkdown(heading[2])}</h${level}>`);
            continue;
        }

        const bullet = /^[-*]\s+(.+)$/.exec(line);
        if (bullet) {
            flushParagraph();
            if (state.list !== "ul") {
                parts.push(closeList(state));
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
                parts.push(closeList(state));
                parts.push("<ol>");
                state.list = "ol";
            }
            parts.push(`<li>${inlineMarkdown(numbered[1])}</li>`);
            continue;
        }

        parts.push(closeList(state));
        paragraph.push(line);
    }

    flushParagraph();
    parts.push(closeList(state));
    return parts.filter(Boolean).join("\n");
}

function formatDuration(totalSec) {
    const minutes = Math.round(totalSec / 60);
    const hours = Math.floor(minutes / 60);
    const rest = minutes % 60;
    if (!hours) return `${minutes} phút`;
    return rest ? `${hours} giờ ${rest} phút` : `${hours} giờ`;
}

function articleLessons(course) {
    return course.chapters.flatMap((chapter) => chapter.lessons);
}

function allQuestions(course) {
    return course.chapters.flatMap((chapter) => chapter.quiz?.questions || []);
}

function findCorrectOption(question) {
    return question.options.find((option) => option.correct) || question.options[0];
}

function renderTableOfContents(course) {
    return course.chapters
        .map((chapter, index) => {
            const lessons = chapter.lessons
                .map((lesson, lessonIndex) => `<li>${index + 1}.${lessonIndex + 1} ${escapeHtml(tr(lesson.title))}</li>`)
                .join("");
            return `
                <li>
                    <strong>Chương ${index + 1}: ${escapeHtml(tr(chapter.title))}</strong>
                    <ol class="toc-lessons">${lessons}</ol>
                </li>
            `;
        })
        .join("");
}

function renderQuestion(question, index, showAnswer) {
    const correct = findCorrectOption(question);
    const options = question.options
        .map((option) => {
            const marker = showAnswer && option.key === correct.key ? " class=\"correct\"" : "";
            return `<li${marker}><span>${escapeHtml(option.key)}.</span> ${inlineMarkdown(tr(option.text))}</li>`;
        })
        .join("");
    const answer = showAnswer
        ? `<div class="answer"><strong>Đáp án:</strong> ${escapeHtml(correct.key)}. ${inlineMarkdown(tr(correct.text))}
           <br><strong>Giải thích:</strong> ${inlineMarkdown(tr(question.explanation))}</div>`
        : "";

    return `
        <article class="question">
            <p class="question-title"><strong>Câu ${index + 1}.</strong> ${inlineMarkdown(tr(question.question))}</p>
            <ol class="options">${options}</ol>
            ${answer}
        </article>
    `;
}

function renderPractice(lesson) {
    if (!lesson.practicePath && !lesson.practiceLabel) return "";
    return `
        <div class="practice">
            <strong>Thá»±c hÃ nh:</strong>
            ${escapeHtml(tr(lesson.practiceLabel))} <span>â†’</span> <code>${escapeHtml(lesson.practicePath)}</code>
        </div>
    `;
}

function renderCourse(course) {
    const lessons = articleLessons(course);
    const questions = allQuestions(course);
    const totalDurationSec = lessons.reduce((sum, lesson) => sum + Number(lesson.durationSec || 0), 0);

    const chaptersHtml = course.chapters
        .map((chapter, chapterIndex) => {
            const lessonHtml = chapter.lessons
                .map((lesson, lessonIndex) => `
                    <section class="lesson">
                        <h2>${chapterIndex + 1}.${lessonIndex + 1} ${escapeHtml(tr(lesson.title))}</h2>
                        ${renderMarkdown(tr(lesson.content))}
                        ${renderPractice(lesson)}
                    </section>
                `)
                .join("");

            const quizQuestions = chapter.quiz?.questions || [];
            const quizHtml = quizQuestions
                .map((question, index) => renderQuestion(question, index, false))
                .join("");

            return `
                <section class="chapter">
                    <h1>Chương ${chapterIndex + 1}: ${escapeHtml(tr(chapter.title))}</h1>
                    ${lessonHtml}
                    <section class="quiz">
                        <h2>Câu hỏi cuối chương</h2>
                        ${quizHtml}
                    </section>
                </section>
            `;
        })
        .join("");

    const appendixHtml = course.chapters
        .map((chapter, chapterIndex) => {
            const quizQuestions = chapter.quiz?.questions || [];
            const answers = quizQuestions
                .map((question, index) => renderQuestion(question, index, true))
                .join("");
            return `
                <section class="appendix-chapter">
                    <h2>Chương ${chapterIndex + 1}: ${escapeHtml(tr(chapter.title))}</h2>
                    ${answers}
                </section>
            `;
        })
        .join("");

    return `<!doctype html>
<html lang="vi">
<head>
    <meta charset="utf-8">
    <title>${escapeHtml(tr(course.title))}</title>
    <style>
        @page {
            size: A4;
            margin: 16mm 15mm 17mm;
        }
        * {
            box-sizing: border-box;
        }
        body {
            color: #182230;
            font-family: Arial, "Segoe UI", "Noto Sans", sans-serif;
            font-size: 13px;
            line-height: 1.55;
            margin: 0;
        }
        h1, h2, h3 {
            color: #0f172a;
            line-height: 1.25;
            page-break-after: avoid;
        }
        h1 {
            border-bottom: 1px solid #b7c5d8;
            font-size: 24px;
            margin: 0 0 16px;
            padding-bottom: 8px;
        }
        h2 {
            font-size: 18px;
            margin: 20px 0 8px;
        }
        h3 {
            font-size: 15px;
            margin: 14px 0 6px;
        }
        p {
            margin: 0 0 9px;
        }
        ul, ol {
            margin: 7px 0 12px 22px;
            padding: 0;
        }
        li {
            margin: 3px 0;
        }
        code {
            background: #edf2f7;
            border-radius: 3px;
            color: #0f766e;
            font-family: Consolas, "Courier New", monospace;
            font-size: 0.95em;
            padding: 1px 4px;
        }
        .cover {
            min-height: 240mm;
            padding-top: 30mm;
            page-break-after: always;
        }
        .brand {
            color: #0f766e;
            font-size: 14px;
            font-weight: 700;
            letter-spacing: 0;
            text-transform: uppercase;
        }
        .cover h1 {
            border: 0;
            font-size: 40px;
            line-height: 1.12;
            margin: 12px 0 18px;
            padding: 0;
        }
        .summary {
            color: #344054;
            font-size: 16px;
            max-width: 165mm;
        }
        .meta {
            border-top: 2px solid #0f766e;
            display: grid;
            gap: 10px;
            grid-template-columns: repeat(4, 1fr);
            margin-top: 28px;
            padding-top: 16px;
        }
        .meta-label {
            color: #475467;
            display: block;
            font-size: 11px;
            text-transform: uppercase;
        }
        .meta-value {
            color: #111827;
            display: block;
            font-size: 15px;
            font-weight: 700;
        }
        .toc {
            page-break-after: always;
        }
        .toc > ol {
            margin-left: 18px;
        }
        .toc-lessons {
            list-style: none;
            margin-left: 14px;
        }
        .toc strong {
            color: #0f172a;
        }
        .chapter {
            page-break-before: always;
        }
        .lesson {
            page-break-inside: avoid;
        }
        .practice {
            background: #f7fafc;
            border-left: 4px solid #0f766e;
            margin: 12px 0 18px;
            padding: 9px 11px;
        }
        .quiz {
            border-top: 1px solid #d8e0eb;
            margin-top: 18px;
            padding-top: 8px;
        }
        .question {
            page-break-inside: avoid;
        }
        .question-title {
            margin-bottom: 5px;
        }
        .options {
            list-style: none;
            margin-left: 0;
        }
        .options li span {
            display: inline-block;
            font-weight: 700;
            width: 18px;
        }
        .options .correct {
            color: #0f766e;
            font-weight: 700;
        }
        .appendix {
            page-break-before: always;
        }
        .appendix-chapter {
            page-break-inside: avoid;
        }
        .answer {
            background: #f8fafc;
            border: 1px solid #d8e0eb;
            margin: 6px 0 13px;
            padding: 8px 10px;
        }
    </style>
</head>
<body>
    <section class="cover">
        <div class="brand">MoovPark Academy</div>
        <h1>${escapeHtml(tr(course.title))}</h1>
        <p class="summary">${escapeHtml(tr(course.summary || course.description))}</p>
        <div class="meta">
            <div><span class="meta-label">Vai trò</span><span class="meta-value">${escapeHtml(ROLE_LABEL[course.role] || course.role)}</span></div>
            <div><span class="meta-label">Chương</span><span class="meta-value">${course.chapters.length}</span></div>
            <div><span class="meta-label">Bài học</span><span class="meta-value">${lessons.length}</span></div>
            <div><span class="meta-label">Thời lượng</span><span class="meta-value">${formatDuration(totalDurationSec)}</span></div>
        </div>
    </section>

    <section class="toc">
        <h1>Mục lục</h1>
        <ol>${renderTableOfContents(course)}</ol>
    </section>

    ${chaptersHtml}

    <section class="appendix">
        <h1>Phụ lục đáp án và giải thích</h1>
        ${appendixHtml}
    </section>
</body>
</html>`;
}

async function loadCourse(role) {
    const moduleUrl = pathToFileURL(join(CONTENT_DIR, `${role}.mjs`)).href;
    const mod = await import(moduleUrl);
    return mod.default;
}

function removeOldOutputs() {
    mkdirSync(OUTPUT_DIR, { recursive: true });
    for (const entry of readdirSync(OUTPUT_DIR)) {
        if (/^moovpark-for-.+\.pdf$/i.test(entry) || entry === "_manifest.json") {
            rmSync(join(OUTPUT_DIR, entry), { force: true });
        }
    }
    rmSync(TMP_DIR, { recursive: true, force: true });
    mkdirSync(TMP_DIR, { recursive: true });
}

function printPdf(htmlPath, pdfPath, profileDir) {
    rmSync(profileDir, { recursive: true, force: true });
    mkdirSync(profileDir, { recursive: true });
    execFileSync(
        CHROME_PATH,
        [
            "--headless=new",
            "--disable-gpu",
            "--disable-gpu-compositing",
            "--disable-gpu-sandbox",
            "--disable-dev-shm-usage",
            "--disable-extensions",
            "--disable-background-networking",
            "--disable-features=Vulkan,UseSkiaRenderer",
            "--no-first-run",
            "--no-default-browser-check",
            "--run-all-compositor-stages-before-draw",
            "--no-pdf-header-footer",
            "--allow-file-access-from-files",
            `--user-data-dir=${profileDir}`,
            `--print-to-pdf=${pdfPath}`,
            pathToFileURL(htmlPath).href,
        ],
        { stdio: "pipe", timeout: 60_000 },
    );
}

async function main() {
    if (!existsSync(CHROME_PATH)) {
        throw new Error(`Chrome not found: ${CHROME_PATH}`);
    }

    removeOldOutputs();

    const courses = [];
    for (const role of ROLES) {
        const course = await loadCourse(role);
        const html = renderCourse(course);
        const htmlPath = join(TMP_DIR, `${course.slug}.html`);
        const pdfPath = join(OUTPUT_DIR, `${course.slug}.pdf`);
        const profileDir = join(TMP_DIR, `${course.slug}-chrome-profile`);
        writeFileSync(htmlPath, html, "utf8");
        console.log(`Rendering ${course.role}: ${course.slug}.pdf`);
        printPdf(htmlPath, pdfPath, profileDir);

        const lessons = articleLessons(course);
        const questions = allQuestions(course);
        const totalDurationSec = lessons.reduce((sum, lesson) => sum + Number(lesson.durationSec || 0), 0);
        const pdfStats = statSync(pdfPath);
        courses.push({
            role: course.role,
            slug: course.slug,
            title: tr(course.title),
            file: `academy-pdfs/${course.slug}.pdf`,
            chapters: course.chapters.length,
            lessons: lessons.length,
            questions: questions.length,
            totalDurationSec,
            totalDurationLabel: formatDuration(totalDurationSec),
            sizeBytes: pdfStats.size,
        });
        console.log(`${course.role}: ${course.slug}.pdf (${pdfStats.size} bytes)`);
    }

    const manifest = {
        generatedAt: new Date().toISOString(),
        language: LANG,
        chromePath: CHROME_PATH,
        outputDir: "academy-pdfs",
        courses,
    };
    writeFileSync(join(OUTPUT_DIR, "_manifest.json"), `${JSON.stringify(manifest, null, 2)}\n`, "utf8");
    console.log(`Manifest: ${join(OUTPUT_DIR, "_manifest.json")}`);
}

main().catch((error) => {
    console.error(error);
    process.exitCode = 1;
});
