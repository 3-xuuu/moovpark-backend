// Gộp 24 lesson CENTER thành 7 lesson (1 lesson = 1 video 3-10 phút).
// Nguồn: content/center.source24.mjs (bản 24 bài, giữ lại để dựng lại khi cần).
// Đích:  content/center.mjs
//
// vi : bỏ heading lặp "Khi nào dùng bài này", bullet quy trình nằm ngay dưới từng phần,
//      gom "Lỗi cần tránh" của cả nhóm về một khối cuối bài.
// lang khác: nối nguyên văn, hạ ### -> ####, bỏ đuôi tự sinh của bản zh (快速检查 / 运营备注).
import { writeFileSync } from "node:fs";
import { join } from "node:path";
import source from "./content/center.source24.mjs";
import { GROUPS } from "./center-groups.mjs";

const LANGS = ["vi", "en", "zh", "th", "id", "ms"];
const OUT = join(import.meta.dirname, "content", "center.mjs");



const VI_HEAD = {
  when: "### Khi nào dùng bài này",
  process: "### Quy trình thao tác",
  avoid: "### Lỗi cần tránh",
  example: "### Ví dụ dễ hiểu",
};

function stripH2(md) {
  return md.replace(/^##\s+.+\r?\n+/, "").trim();
}

function splitSections(md) {
  const body = stripH2(md);
  const parts = body.split(/\r?\n(?=### )/);
  const lead = parts[0].startsWith("### ") ? "" : parts.shift().trim();
  const sections = parts.map((p) => {
    const nl = p.indexOf("\n");
    return { head: p.slice(0, nl < 0 ? p.length : nl).trim(), body: (nl < 0 ? "" : p.slice(nl + 1)).trim() };
  });
  return { lead, sections };
}

function bulletsOf(text) {
  return text
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.startsWith("- "))
    .map((l) => l.slice(2).trim())
    .filter(Boolean);
}

function firstSentence(text) {
  const flat = text.replace(/\s+/g, " ").trim();
  const m = flat.match(/^.*?[.!?](\s|$)/);
  return (m ? m[0] : flat).trim();
}

function buildVi(title, lessons) {
  const out = [`## ${title.vi}`, ""];
  const avoid = [];

  for (const lesson of lessons) {
    const { lead, sections } = splitSections(lesson.content.vi);
    out.push(`### ${lesson.title.vi}`, "", lead, "");
    for (const s of sections) {
      if (s.head === VI_HEAD.when) continue;
      if (s.head === VI_HEAD.process) {
        const items = bulletsOf(s.body);
        if (items.length) out.push(...items.map((b) => `- ${b}`), "");
        continue;
      }
      if (s.head === VI_HEAD.avoid || s.head === VI_HEAD.example) {
        const line = firstSentence(s.body);
        if (line && !avoid.includes(line)) avoid.push(line);
        continue;
      }
      out.push(`#### ${s.head.replace(/^###\s+/, "")}`, "", s.body, "");
    }
  }

  if (avoid.length) out.push("### Lỗi cần tránh", "", ...avoid.map((b) => `- ${b}`), "");
  return out.join("\n").replace(/\n{3,}/g, "\n\n").trim();
}

function cleanZh(md) {
  return md
    .replace(/\r?\n### 快速检查\r?\n[\s\S]*?(?=\r?\n### |$)/g, "")
    .replace(/\r?\n运营备注:[^\n]*/g, "")
    .trim();
}

function buildOther(title, lessons, lang) {
  const out = [`## ${title[lang]}`, ""];
  for (const lesson of lessons) {
    let body = lesson.content[lang];
    if (lang === "zh") body = cleanZh(body);
    body = stripH2(body).replace(/^### /gm, "#### ");
    out.push(`### ${lesson.title[lang]}`, "", body, "");
  }
  return out.join("\n").replace(/\n{3,}/g, "\n\n").trim();
}

function practiceLabel(lessons, practicePath) {
  const match = lessons.find((l) => l.practicePath.split("?")[0] === practicePath) ?? lessons[0];
  return match.practiceLabel;
}

const merged = {
  ...source,
  chapters: source.chapters.map((chapter) => {
    const groups = GROUPS[chapter.slug];
    if (!groups) throw new Error(`no group spec for chapter ${chapter.slug}`);
    const bySlug = new Map(chapter.lessons.map((l) => [l.slug, l]));
    const used = new Set();

    const lessons = groups.map((group) => {
      const picked = (group.lessons ?? chapter.lessons.map((l) => l.slug)).map((slug) => {
        const lesson = bySlug.get(slug);
        if (!lesson) throw new Error(`${chapter.slug}: unknown lesson ${slug}`);
        used.add(slug);
        return lesson;
      });
      const title = group.title ?? chapter.title;
      const content = { vi: buildVi(title, picked) };
      for (const lang of LANGS) if (lang !== "vi") content[lang] = buildOther(title, picked, lang);
      return {
        slug: group.slug,
        title,
        // WHY VIDEO chứ không ARTICLE: mỗi bài gộp = 1 video quay màn hình, URL dán
        //   vào `video_url` sau khi upload. lesson-viewer-client.tsx chỉ render player
        //   khi lessonType là VIDEO|EMBED — để ARTICLE thì dán URL xong vẫn không hiện
        //   video. Và seed có `ON CONFLICT ... lesson_type = EXCLUDED.lesson_type` nên
        //   mỗi lần chạy lại seed sẽ ép ngược về ARTICLE, video biến mất im lặng.
        //   VIDEO mà chưa có URL thì viewer fallback về đọc contentHtml — an toàn để
        //   set trước, quay sau.
        lessonType: "VIDEO",
        content,
        practicePath: group.practicePath,
        practiceLabel: practiceLabel(picked, group.practicePath),
        durationSec: group.targetSec,
      };
    });

    const missing = chapter.lessons.filter((l) => !used.has(l.slug)).map((l) => l.slug);
    if (missing.length) throw new Error(`${chapter.slug}: lesson bị bỏ rơi ${missing.join(", ")}`);

    return { slug: chapter.slug, title: chapter.title, lessons, ...(chapter.quiz ? { quiz: chapter.quiz } : {}) };
  }),
};

writeFileSync(OUT, `export default ${JSON.stringify(merged, null, 2)};\n`, "utf8");
let n = 0;
for (const ch of merged.chapters) {
  for (const l of ch.lessons) {
    n += 1;
    const words = (l.content.vi.match(/[\p{L}\p{N}]+/gu) ?? []).length;
    console.log(`${String(n).padStart(2)}. ${l.slug} | vi ${words}w | ${l.durationSec}s | ${l.practicePath}`);
  }
}
