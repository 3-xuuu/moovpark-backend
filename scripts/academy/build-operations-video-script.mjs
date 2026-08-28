// Sinh kịch bản quay cho course gộp CENTER + COMPLEX:
//   docs/ACADEMY_OPERATIONS_VIDEO_SCRIPT.md  — lời thoại, timeline và cảnh quay.
//   docs/ACADEMY_OPERATIONS_VOICEOVER.md     — chỉ phần chữ dùng cho giọng đọc AI.
import { writeFileSync } from "node:fs";
import { join } from "node:path";
import course from "./content/operations.mjs";

const DOCS_DIR = join(import.meta.dirname, "..", "..", "..", "docs");
const SCRIPT_PATH = join(DOCS_DIR, "ACADEMY_OPERATIONS_VIDEO_SCRIPT.md");
const VOICE_PATH = join(DOCS_DIR, "ACADEMY_OPERATIONS_VOICEOVER.md");
const WPM = 140;
const PAUSE_FACTOR = 1.15;

const POLICY_LABEL = {
    ROOT_COMMON: "CENTER Professional/Hyper License hoặc COMPLEX root",
    HYPER_ROOT: "CENTER Hyper License (SCALE-UP) hoặc COMPLEX root",
    COMPLEX_ROOT: "COMPLEX root",
};

function words(text) {
    return (String(text).match(/[\p{L}\p{N}]+/gu) ?? []).length;
}

function clock(seconds) {
    const value = Math.max(0, Math.round(seconds));
    return `${Math.floor(value / 60)}:${String(value % 60).padStart(2, "0")}`;
}

function splitH3(markdown) {
    const body = String(markdown).replace(/^##\s+.+\r?\n+/, "").trim();
    return body.split(/\r?\n(?=### )/).map((part) => {
        const nl = part.indexOf("\n");
        return {
            title: part.slice(0, nl < 0 ? part.length : nl).replace(/^###\s+/, "").trim(),
            body: (nl < 0 ? "" : part.slice(nl + 1)).trim(),
        };
    });
}

function splitH4(body) {
    const parts = String(body).split(/\r?\n(?=#### )/);
    const lead = parts.shift()?.trim() ?? "";
    const sections = parts.map((part) => {
        const nl = part.indexOf("\n");
        return {
            title: part.slice(0, nl < 0 ? part.length : nl).replace(/^####\s+/, "").trim(),
            body: (nl < 0 ? "" : part.slice(nl + 1)).trim(),
        };
    });
    return { lead, sections };
}

function plainSpeech(text) {
    return String(text)
        .replace(/^#{1,6}\s+/gm, "")
        .replace(/^[-*]\s+/gm, "")
        .replace(/\*\*/g, "")
        .replace(/`/g, "")
        .replace(/\[([^\]]+)]\([^)]+\)/g, "$1")
        .replace(/[ \t]{2,}/g, " ")
        .replace(/[ \t]*\n[ \t]*/g, "\n")
        .replace(/\n{3,}/g, "\n\n")
        .trim();
}

function narration(section) {
    const parsed = splitH4(section.body);
    const spokenSections = parsed.sections.filter((item) => item.title !== "Quy trình thao tác");
    return plainSpeech([
        parsed.lead,
        ...spokenSections.flatMap((item) => [item.title, item.body]),
    ].filter(Boolean).join("\n\n"));
}

function actions(section) {
    const process = splitH4(section.body).sections.find((item) => item.title === "Quy trình thao tác");
    if (!process) return [];
    return process.body
        .split(/\r?\n/)
        .map((line) => line.trim())
        .filter((line) => line.startsWith("- "))
        .map((line) => line.slice(2).trim());
}

function accountFor(lesson, screens) {
    if (lesson.accessPolicy === "ROOT_COMMON" && screens.some((screen) => screen.split("?")[0] === "/admin/subscription")) {
        return "CENTER gói Professional — tài khoản Hyper License không hiện menu Gói cước.";
    }
    return POLICY_LABEL[lesson.accessPolicy] ?? lesson.accessPolicy;
}

function buildVideo(chapter, lesson, index) {
    const sections = splitH3(lesson.content.vi);
    if (!Array.isArray(lesson.videoSections) || lesson.videoSections.length !== sections.length) {
        throw new Error(`${lesson.slug}: videoSections không khớp ${sections.length} mục nội dung`);
    }

    const blocks = sections.map((section, sectionIndex) => ({
        ...section,
        narration: narration(section),
        actions: actions(section),
        screen: lesson.videoSections[sectionIndex].practicePath ?? lesson.practicePath,
    }));
    const narrationWords = blocks.reduce((sum, block) => sum + words(block.narration) + words(block.title), 0);
    const narrationSec = Math.ceil((narrationWords / WPM) * 60 * PAUSE_FACTOR);
    const targetSec = Math.max(lesson.durationSec, narrationSec);
    const weights = blocks.map((block) => Math.max(words(block.narration), block.actions.length * 18, 1));
    const totalWeight = weights.reduce((sum, value) => sum + value, 0);
    let cursor = 0;
    blocks.forEach((block, blockIndex) => {
        block.start = cursor;
        block.end = blockIndex === blocks.length - 1
            ? targetSec
            : cursor + Math.round((targetSec * weights[blockIndex]) / totalWeight);
        cursor = block.end;
    });

    const screens = [...new Set([
        ...blocks.map((block) => block.screen),
        ...(lesson.extraVideoScreens ?? []),
    ].filter(Boolean))];
    return {
        index: index + 1,
        chapter,
        lesson,
        blocks,
        screens,
        narrationWords,
        targetSec,
        file: `operations-${String(index + 1).padStart(2, "0")}-${lesson.slug}.mp4`,
    };
}

const videos = [];
for (const chapter of course.chapters) {
    for (const lesson of chapter.lessons) videos.push(buildVideo(chapter, lesson, videos.length));
}

const script = [
    "# Kịch bản quay video Academy — OPERATIONS",
    "",
    `Course: **${course.title.vi}** · **${videos.length} video** · một video cho mỗi lesson nội dung.`,
    "",
    "Quiz không quay video. Course Partner chi nhánh giữ kịch bản riêng và không nằm trong tài liệu này.",
    "",
    "## Chuẩn bị trước khi quay",
    "",
    "- Dùng tenant demo với dữ liệu giả nhưng nhìn như thật; không quay dữ liệu production.",
    "- Cần ba trạng thái tài khoản: CENTER Professional, CENTER Hyper License (SCALE-UP) và COMPLEX root.",
    "- Đọc đúng cột Tài khoản quay. Lesson khóa theo role/plan nên mở sai tài khoản sẽ không có menu hoặc không xem được bài.",
    "- Mở sẵn các màn hình ghi trong từng video ở các tab liền nhau. Tắt thông báo trình duyệt và che dữ liệu cá nhân.",
    "- Chỉ đọc mục Lời thoại. Timeline và Cảnh quay là chỉ dẫn cho người thao tác, không đọc thành tiếng.",
    "",
    `## Tổng quan ${videos.length} video`,
    "",
    "| # | Video | Policy | Tài khoản quay | File | Ước lượng |",
    "|---:|---|---|---|---|---:|",
    ...videos.map((video) => `| ${video.index} | ${video.lesson.title.vi} | \`${video.lesson.accessPolicy}\` | ${accountFor(video.lesson, video.screens)} | \`${video.file}\` | ${clock(video.targetSec)} |`),
    "",
    `Tổng thời lượng mục tiêu: **${clock(videos.reduce((sum, video) => sum + video.targetSec, 0))}**.`,
    "",
];

for (const video of videos) {
    script.push(
        "---",
        "",
        `## Video ${video.index} — ${video.lesson.title.vi}`,
        "",
        `- **File**: \`${video.file}\``,
        `- **Lesson slug**: \`${video.lesson.slug}\``,
        `- **Chương**: ${video.chapter.title.vi}`,
        `- **Access policy**: \`${video.lesson.accessPolicy}\``,
        `- **Tài khoản quay**: ${accountFor(video.lesson, video.screens)}`,
        `- **Màn cần mở**: ${video.screens.map((screen) => `\`${screen}\``).join(", ")}`,
        `- **Ước lượng**: ${clock(video.targetSec)} — ${video.narrationWords} từ`,
        "",
        "### Timeline",
        "",
        "| Mốc | Nội dung | Màn hình |",
        "|---|---|---|",
        ...video.blocks.map((block) => `| ${clock(block.start)}–${clock(block.end)} | ${block.title} | \`${block.screen}\` |`),
        "",
        "### Lời thoại (chỉ đọc phần này)",
        "",
    );
    for (const block of video.blocks) {
        script.push(`#### ${block.title}`, "", block.narration, "");
    }
    script.push("### Cảnh quay chi tiết (không đọc)", "");
    for (const block of video.blocks) {
        script.push(`#### ${clock(block.start)}–${clock(block.end)} · ${block.title}`, "", `Mở \`${block.screen}\`.`, "");
        if (block.actions.length) {
            script.push("| # | Thao tác | Khung hình |", "|---:|---|---|");
            block.actions.forEach((action, actionIndex) => {
                const frame = actionIndex === block.actions.length - 1
                    ? "Giữ toàn màn hình ở kết quả cuối"
                    : "Zoom vùng thao tác, giữ rõ con trỏ và dữ liệu liên quan";
                script.push(`| ${actionIndex + 1} | ${action.replace(/\|/g, "\\|")} | ${frame} |`);
            });
            script.push("");
        } else {
            script.push("Rê chậm qua dữ liệu liên quan, không bấm thay đổi dữ liệu.", "");
        }
    }
}

const voice = [
    "# Lời thoại OPERATIONS — bản cho giọng đọc AI",
    "",
    "Mỗi mục dưới đây là một video. Chỉ sao chép phần nội dung bên dưới tiêu đề cảnh vào công cụ giọng đọc.",
    "",
];
for (const video of videos) {
    voice.push("---", "", `## Video ${video.index} — ${video.lesson.title.vi}`, "", `File dựng: ${video.file}`, "");
    for (const block of video.blocks) voice.push(block.title, "", block.narration, "");
}

writeFileSync(SCRIPT_PATH, `${script.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");
writeFileSync(VOICE_PATH, `${voice.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");

console.log(`wrote ${SCRIPT_PATH}`);
console.log(`wrote ${VOICE_PATH}`);
for (const video of videos) {
    console.log(`${String(video.index).padStart(2)}. ${clock(video.targetSec)} ${String(video.narrationWords).padStart(4)}w ${video.lesson.accessPolicy} ${video.file}`);
}
