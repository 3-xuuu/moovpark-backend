// Gộp course cho 7 role nhân viên: một chapter = một lesson VIDEO.
// Nguồn: content/<role>.source.mjs. Đích: content/<role>.mjs.
import { writeFileSync } from "node:fs";
import { join } from "node:path";
import { pathToFileURL } from "node:url";
import { STAFF_ROLE_GROUPS } from "./staff-role-groups.mjs";
import { applyStaffRoleSourceCorrections } from "./staff-role-source-corrections.mjs";
import { upgradeTeacherCourse } from "./teacher-current-course.mjs";
import { currentSalesCourse } from "./sales-current-course.mjs";
import { currentAccountantCourse } from "./accountant-current-course.mjs";
import { currentReceptionCourse } from "./reception-current-course.mjs";
import { currentAcademicCourse } from "./academic-current-course.mjs";
import { currentGateScannerCourse } from "./gate-scanner-current-course.mjs";
import { currentHrCourse } from "./hr-current-course.mjs";

const LANGS = ["vi", "en", "zh", "th", "id", "ms"];
const requested = process.argv.slice(2).map((role) => role.toLowerCase());
const roles = requested.length ? requested : Object.keys(STAFF_ROLE_GROUPS);

function stripH2(markdown) {
  return markdown.replace(/^##\s+.+\r?\n+/, "").trim();
}

function splitSections(markdown) {
  const body = stripH2(markdown);
  const parts = body.split(/\r?\n(?=### )/);
  const lead = parts[0].startsWith("### ") ? "" : parts.shift().trim();
  const sections = parts.map((part) => {
    const nl = part.indexOf("\n");
    return {
      head: part.slice(0, nl < 0 ? part.length : nl).trim(),
      body: (nl < 0 ? "" : part.slice(nl + 1)).trim(),
    };
  });
  return { lead, sections };
}

function firstSentence(text) {
  const flat = text.replace(/\s+/g, " ").trim();
  const match = flat.match(/^.*?[.!?](\s|$)/);
  return (match ? match[0] : flat).trim();
}

function buildVi(title, lessons) {
  const out = [`## ${title.vi}`, ""];
  const traps = [];
  for (const lesson of lessons) {
    const { lead, sections } = splitSections(lesson.content.vi);
    out.push(`### ${lesson.title.vi}`, "", lead, "");
    for (const section of sections) {
      if (["### Cạm bẫy thường gặp", "### Lỗi cần tránh"].includes(section.head)) {
        const sentence = firstSentence(section.body);
        if (sentence && !traps.includes(sentence)) traps.push(sentence);
        continue;
      }
      out.push(`#### ${section.head.replace(/^###\s+/, "")}`, "", section.body, "");
    }
  }
  if (traps.length) out.push("### Lỗi cần tránh", "", ...traps.map((trap) => `- ${trap}`), "");
  return out.join("\n").replace(/\n{3,}/g, "\n\n").trim();
}

function buildOther(title, lessons, lang) {
  const out = [`## ${title[lang]}`, ""];
  for (const lesson of lessons) {
    let body = stripH2(lesson.content[lang]);
    // Một vài heading nguồn bị xuống dòng trước từ cuối (ví dụ
    // "... doubling as\n\nSales"). stripH2 bỏ dòng đầu nhưng còn lại
    // từ cuối, sau khi thêm title mới sẽ thành "Sales Sales".
    const lastTitleWord = lesson.title[lang].trim().split(/\s+/).at(-1);
    if (lastTitleWord && body.startsWith(`${lastTitleWord}\n`)) {
      body = body.slice(lastTitleWord.length).trimStart();
    }
    body = body.replace(/^### /gm, "#### ");
    out.push(`### ${lesson.title[lang]}`, "", body, "");
  }
  return out.join("\n").replace(/\n{3,}/g, "\n\n").trim();
}

function practiceLabel(lessons) {
  return lessons[0].practiceLabel;
}

for (const role of roles) {
  const specs = STAFF_ROLE_GROUPS[role];
  if (!specs) throw new Error(`unknown staff role: ${role}`);
  const sourcePath = join(import.meta.dirname, "content", `${role}.source.mjs`);
  let source = applyStaffRoleSourceCorrections(
    (await import(pathToFileURL(sourcePath).href + `?t=${Date.now()}`)).default,
    role,
  );
  if (role === "sales") source = currentSalesCourse(source);
  if (role === "accountant") source = currentAccountantCourse(source);
  if (role === "reception") source = currentReceptionCourse(source);
  if (role === "academic") source = currentAcademicCourse(source);
  if (role === "gate-scanner") source = currentGateScannerCourse(source);
  if (role === "hr") source = currentHrCourse(source);
  if (source.chapters.length !== specs.length) {
    throw new Error(`${role}: ${source.chapters.length} chapters but ${specs.length} groups`);
  }

  let merged = {
    ...source,
    chapters: source.chapters.map((chapter, index) => {
      const spec = specs[index];
      const title = chapter.title;
      const content = { vi: buildVi(title, chapter.lessons) };
      for (const lang of LANGS) if (lang !== "vi") content[lang] = buildOther(title, chapter.lessons, lang);
      const lesson = {
        slug: spec.slug,
        title,
        lessonType: "VIDEO",
        content,
        practicePath: chapter.lessons[0].practicePath,
        practiceLabel: practiceLabel(chapter.lessons),
        durationSec: spec.targetSec,
      };
      return {
        ...(chapter.slug ? { slug: chapter.slug } : {}),
        title: chapter.title,
        lessons: [lesson],
        quiz: chapter.quiz,
      };
    }),
  };
  if (role === "teacher") merged = upgradeTeacherCourse(merged);

  const outPath = join(import.meta.dirname, "content", `${role}.mjs`);
  writeFileSync(outPath, `export default ${JSON.stringify(merged, null, 2)};\n`, "utf8");
  const seconds = specs.reduce((sum, spec) => sum + spec.targetSec, 0);
  console.log(`${role}: ${source.chapters.reduce((sum, chapter) => sum + chapter.lessons.length, 0)} -> ${merged.chapters.length} videos, ${Math.ceil(seconds / 60)} min`);
}
