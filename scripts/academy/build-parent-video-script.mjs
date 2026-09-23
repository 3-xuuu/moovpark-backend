import { writeFileSync } from "node:fs";
import { join } from "node:path";
import course from "./content/parent.mjs";
import { parentVideoNotes } from "./parent-video-notes.mjs";

const DOCS = join(import.meta.dirname, "..", "..", "..", "docs");
const VIDEO = join(DOCS, "ACADEMY_PARENT_VIDEO_SCRIPT.md");
const VOICE = join(DOCS, "ACADEMY_PARENT_VOICEOVER.md");
const lessons = course.chapters.flatMap((chapter) => chapter.lessons.map((lesson) => ({ chapter, lesson })));
const words = (s) => (String(s).match(/[\p{L}\p{N}]+/gu) ?? []).length;
const clean = (s) => String(s).replace(/`/g, "").replace(/\*\*/g, "").replace(/[ \t]*—[ \t]*/g, ", ").trim();
const file = (i, slug) => `parent-${String(i + 1).padStart(2, "0")}-${slug.replace(/^parent-/, "")}.mp4`;

for (const { lesson } of lessons) if (!parentVideoNotes[lesson.slug]) throw new Error(`Thiếu notes: ${lesson.slug}`);

const overview = lessons.map(({ lesson }, i) => {
  const n = parentVideoNotes[lesson.slug];
  const total = n.rows.reduce((sum, row) => sum + words(row[3]), 0);
  return `| ${i + 1} | ${lesson.title.vi} | \`${file(i, lesson.slug)}\` | ${n.screens} | ${total} |`;
});
const out = [
  "# Kịch bản quay video Academy — PARENT", "",
  `Course: **${course.title.vi}** · **${lessons.length} video**.`, "",
  "## Cách dùng", "",
  "- Chỉ đọc phần **Lời thoại**. Thao tác là chỉ dẫn cho người quay.",
  "- Family dùng stack điều hướng trong một trang; nói tên nút và màn hình, không đọc URL.",
  "- Chỉ dùng tenant, gateway, tài khoản ngân hàng, file và room Live demo.", "",
  `## Tổng quan ${lessons.length} video`, "",
  "| # | Video | File | Màn chính | Từ |", "|---:|---|---|---|---:|", ...overview, "", "---", "",
];
lessons.forEach(({ chapter, lesson }, i) => {
  const n = parentVideoNotes[lesson.slug];
  out.push(`## Video ${i + 1} — ${lesson.title.vi}`, "", `- **File**: \`${file(i, lesson.slug)}\``, `- **Bài Academy**: \`${lesson.slug}\` (chương: ${chapter.title.vi})`, `- **Màn cần mở**: ${n.screens}`, `- **Tài khoản quay**: ${n.account}`, "", "### Chuẩn bị", "", ...n.prep.map((p) => `- ${p}`), "", "### Timeline", "");
  n.rows.forEach(([time, screen, action, narration]) => out.push(`**${time} · ${screen}**`, "", `- *Thao tác (không đọc):* ${action}`, `- *Lời thoại:* ${clean(narration)}`, ""));
  out.push("---", "");
});
writeFileSync(VIDEO, `${out.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");

const voice = ["# Voiceover Academy — PARENT", "", `Course: **${course.title.vi}** · **${lessons.length} video**.`, "", "Chỉ chứa lời đọc/TTS.", ""];
lessons.forEach(({ lesson }, i) => {
  const n = parentVideoNotes[lesson.slug];
  voice.push(`## Video ${i + 1} — ${lesson.title.vi}`, "", `File: \`${file(i, lesson.slug)}\``, "");
  n.rows.forEach(([time, , , narration]) => voice.push(`**${time}**`, "", clean(narration), ""));
  voice.push("---", "");
});
writeFileSync(VOICE, `${voice.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");
console.log(`wrote ${VIDEO}`);
console.log(`wrote ${VOICE}`);
