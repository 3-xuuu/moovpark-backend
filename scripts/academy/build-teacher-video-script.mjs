import { writeFileSync } from "node:fs";
import { join } from "node:path";
import course from "./content/teacher.mjs";
import { teacherCurrentVideoNotes } from "./teacher-current-video-notes.mjs";

const DOCS = join(import.meta.dirname, "..", "..", "..", "docs");
const VIDEO = join(DOCS, "ACADEMY_TEACHER_VIDEO_SCRIPT.md");
const VOICE = join(DOCS, "ACADEMY_TEACHER_VOICEOVER.md");
const lessons = course.chapters.flatMap((chapter) => chapter.lessons.map((lesson) => ({ chapter, lesson })));
const words = (s) => (String(s).match(/[\p{L}\p{N}]+/gu) ?? []).length;
const file = (i, slug) => `teacher-${String(i + 1).padStart(2, "0")}-${slug.replace(/^teacher-/, "")}.mp4`;
function speech(markdown) {
  return String(markdown).replace(/^#{2,4}\s+/gm, "").replace(/`/g, "").replace(/\*\*/g, "").replace(/^[-*]\s+/gm, "").replace(/[ \t]*—[ \t]*/g, ", ").replace(/\n{3,}/g, "\n\n").trim();
}
for (const { lesson } of lessons) if (!teacherCurrentVideoNotes[lesson.slug]) throw new Error(`Thiếu notes ${lesson.slug}`);

const out = ["# Kịch bản quay video Academy — TEACHER", "", `Course: **${course.title.vi}** · **${lessons.length} video**.`, "", "## Cách dùng", "", "- Dùng tài khoản TEACHER demo đã thuộc trung tâm và có lớp được phân công.", "- Phiếu lương là màn chỉ đọc/tải.", "- Chỉ đọc phần Lời thoại; checklist cảnh quay không đọc.", "", `## Tổng quan ${lessons.length} video`, "", "| # | Video | File | Màn chính | Từ |", "|---:|---|---|---|---:|", ...lessons.map(({ lesson }, i) => { const n = teacherCurrentVideoNotes[lesson.slug]; return `| ${i + 1} | ${lesson.title.vi} | \`${file(i, lesson.slug)}\` | ${n.screens.map((s) => `\`${s}\``).join(", ")} | ${words(speech(lesson.content.vi))} |`; }), "", "---", ""];

lessons.forEach(({ chapter, lesson }, i) => {
  const n = teacherCurrentVideoNotes[lesson.slug];
  out.push(`## Video ${i + 1} — ${lesson.title.vi}`, "", `- **File**: \`${file(i, lesson.slug)}\``, `- **Bài Academy**: \`${lesson.slug}\` (chương: ${chapter.title.vi})`, `- **Màn cần mở**: ${n.screens.join(", ")}`, `- **Tài khoản quay**: ${n.account}`, "", "### Chuẩn bị", "", ...n.prep.map((x) => `- ${x}`), "", "### Checklist cảnh quay", "", ...n.actions.map((x, j) => `${j + 1}. ${x}`), "", "### Lời thoại", "", speech(lesson.content.vi), "", "---", "");
});
writeFileSync(VIDEO, `${out.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");

const voice = ["# Voiceover Academy — TEACHER", "", `Course: **${course.title.vi}** · **${lessons.length} video**.`, "", "Chỉ chứa lời đọc/TTS.", ""];
lessons.forEach(({ lesson }, i) => voice.push(`## Video ${i + 1} — ${lesson.title.vi}`, "", `File: \`${file(i, lesson.slug)}\``, "", speech(lesson.content.vi), "", "---", ""));
writeFileSync(VOICE, `${voice.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");
console.log(`wrote ${VIDEO}`); console.log(`wrote ${VOICE}`);
