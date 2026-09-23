// Sinh docs/ACADEMY_PARTNER_VIDEO_SCRIPT.md từ kịch bản quay chi tiết trong
// partner-video-notes.mjs (đúng UI thật, theo từng mốc thời gian) — KHÔNG lấy
// nội dung bài học chung chung ("Thông tin cần nhìn" / "Quy trình thao tác" /
// "Lỗi cần tránh") như bản cũ, vì bản đó không khớp thao tác thật trên màn hình.
// Nguồn: content/partner.mjs (tên bài/chương) + partner-groups.mjs (màn, thời
// lượng mục tiêu) + partner-video-notes.mjs (account/prep/timeline/narration).
import { writeFileSync } from "node:fs";
import { join } from "node:path";
import course from "./content/partner.mjs";
import { GROUPS } from "./partner-groups.mjs";
import { partnerVideoNotes } from "./partner-video-notes.mjs";

const OUT = join(import.meta.dirname, "..", "..", "..", "docs", "ACADEMY_PARTNER_VIDEO_SCRIPT.md");
const VOICE_OUT = join(import.meta.dirname, "..", "..", "..", "docs", "ACADEMY_PARTNER_VOICEOVER.md");

function words(text) {
  return (String(text).match(/[\p{L}\p{N}]+/gu) ?? []).length;
}

function clock(seconds) {
  const value = Math.max(0, Math.round(seconds));
  return `${Math.floor(value / 60)}:${String(value % 60).padStart(2, "0")}`;
}

function fileName(index, slug) {
  return `partner-${String(index + 1).padStart(2, "0")}-${slug.replace(/^partner-/, "")}.mp4`;
}

// Lời thoại đọc thành tiếng phải sạch: bỏ markdown, đổi gạch ngang/ngoặc kép
// cong về dấu câu thường để giọng đọc AI không ngắt nhịp kỳ quặc.
function speakable(text) {
  return String(text)
    .replace(/\*\*/g, "")
    .replace(/`/g, "")
    .replace(/[ \t]*—[ \t]*/g, ", ")
    .replace(/[“”]/g, '"')
    .replace(/[‘’]/g, "'")
    .replace(/\s+/g, " ")
    .trim();
}

function videoWords(notes) {
  return notes.timeline.reduce((sum, row) => sum + words(row.narration), 0);
}

const videos = [];
for (const chapter of course.chapters) {
  const groups = GROUPS[chapter.slug];
  if (!groups || groups.length !== chapter.lessons.length) {
    throw new Error(`${chapter.slug}: group count does not match merged lessons`);
  }
  chapter.lessons.forEach((lesson, index) => {
    const group = groups[index];
    const notes = partnerVideoNotes[lesson.slug];
    if (!notes) throw new Error(`partner-video-notes.mjs thiếu kịch bản cho ${lesson.slug}`);
    if (!notes.timeline?.length) throw new Error(`${lesson.slug}: timeline rỗng`);
    const lastTo = notes.timeline[notes.timeline.length - 1].to;
    if (lastTo !== group.targetSec) {
      throw new Error(`${lesson.slug}: timeline kết thúc ở ${lastTo}s, lệch targetSec ${group.targetSec}s trong partner-groups.mjs`);
    }
    videos.push({ chapter, lesson, group, notes });
  });
}

const overview = videos.map(({ lesson, group, notes }, index) =>
  `| ${index + 1} | ${lesson.title.vi} | \`${fileName(index, lesson.slug)}\` | ${group.screens.map((s) => `\`${s}\``).join(", ")} | ${videoWords(notes)} | ${clock(group.targetSec)} |`
);

const totalWords = videos.reduce((sum, { notes }) => sum + videoWords(notes), 0);
const totalSec = videos.reduce((sum, { group }) => sum + group.targetSec, 0);

const out = [
  "# Kịch bản quay video Academy — PARTNER",
  "",
  `Course: **${course.title.vi}** · **${videos.length} video** · mỗi video 3–10 phút.`,
  "",
  "Một video = một bài học trong Academy. Quay xong bài nào thì upload YouTube unlisted rồi dán URL vào `videoUrl` của bài đó.",
  "",
  "## Chuẩn bị trước khi quay",
  "",
  "**Ba trạng thái PARTNER demo**: (1) cơ bản dưới CENTER thường không có Website; (2) dưới CENTER thường + Website add-on, hoặc COMPLEX/CENTER Hyper, có MANAGE_STUDENTS và MANAGE_MOOVPASS để quay Website/Sự kiện/MoovPass; (3) có đủ MANAGE_BANK_ACCOUNTS, MANAGE_PAYMENT_PROVIDER, PREPARE_BRANCH_PAYROLL, MANAGE_STAFF, MANAGE_RECRUITMENT, MANAGE_NOTIFICATIONS, MANAGE_REPORTS, MANAGE_CERTIFICATES và MANAGE_CERTIFICATE_TEMPLATES để quay các phần uỷ quyền.",
  "",
  "**Một tenant demo riêng, dữ liệu giả 100%.** Chuẩn bị 2 chương trình, 3 khoá học, 4 lớp, 5 giáo viên trong pool, đăng ký chờ duyệt, điểm danh, sự kiện, hoá đơn, tài khoản ngân hàng, kỳ lương nháp, đánh giá (đủ 3 loại Teacher/Class/Session), báo cáo tháng và mẫu chứng chỉ đã phát hành.",
  "",
  "## Cách dùng bản này",
  "",
  "- **Chỉ đọc phần \"Lời thoại\" trong mỗi mốc thời gian.** Thao tác và Kết quả là chỉ dẫn quay, không đọc thành tiếng.",
  "- Bấm hết nút và quay tới màn kết quả; chỉ thao tác trên tenant demo.",
  "- Menu PARTNER thay đổi theo uỷ quyền. Nếu thiếu màn, kiểm tra capability trước khi quay.",
  "- Dữ liệu giả nhưng phải trông thật; không để `test 123`, `aaa` hoặc số liệu vô nghĩa lên hình.",
  "",
  `## Tổng quan ${videos.length} video`,
  "",
  "| # | Video | File | Màn chính | Từ | Ước lượng |",
  "|---:|---|---|---|---:|---:|",
  ...overview,
  "",
  `Tổng: **${totalWords} từ**, mục tiêu **${clock(totalSec)}** cho cả khoá.`,
  "",
  "---",
  "",
];

videos.forEach(({ chapter, lesson, group, notes }, index) => {
  out.push(
    `## Video ${index + 1} — ${lesson.title.vi}`,
    "",
    `- **File**: \`${fileName(index, lesson.slug)}\``,
    `- **Bài trong Academy**: \`${lesson.slug}\` (chương: ${chapter.title.vi})`,
    `- **Màn cần mở**: ${group.screens.map((s) => `\`${s}\``).join(", ")}`,
    `- **Tài khoản quay**: ${notes.account}`,
    `- **Ước lượng**: ${clock(group.targetSec)} — ${videoWords(notes)} từ`,
    "",
    "### Chuẩn bị trước khi bấm ghi",
    "",
    ...notes.prep.map((p) => `- ${p}`),
    "",
    "### Timeline, thao tác và lời thoại",
    "",
  );
  notes.timeline.forEach((row) => {
    out.push(
      `**${clock(row.from)}–${clock(row.to)} · \`${row.screen}\`**`,
      "",
      `- *Thao tác (không đọc):* ${row.action}`,
      `- *Lời thoại (đọc phần này):* ${speakable(row.narration)}`,
      `- *Kết quả:* ${row.result}`,
      "",
    );
  });
  out.push("---", "");
});

writeFileSync(OUT, `${out.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");
console.log(`wrote ${OUT}`);

const voice = [
  "# Voiceover Academy — PARTNER",
  "",
  `Course: **${course.title.vi}** · **${videos.length} video**.`,
  "",
  "Chỉ chứa lời cần đọc hoặc đưa vào TTS. Thao tác quay và kết quả nằm trong `ACADEMY_PARTNER_VIDEO_SCRIPT.md`.",
  "",
];
videos.forEach(({ lesson, notes }, index) => {
  voice.push(
    `## Video ${index + 1} — ${lesson.title.vi}`,
    "",
    `File: \`${fileName(index, lesson.slug)}\``,
    "",
  );
  notes.timeline.forEach((row) => voice.push(`**${clock(row.from)}–${clock(row.to)}**`, "", speakable(row.narration), ""));
  voice.push("---", "");
});
writeFileSync(VOICE_OUT, `${voice.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");
console.log(`wrote ${VOICE_OUT}`);

for (const { lesson, group, notes } of videos) {
  console.log(`${lesson.slug} | ${videoWords(notes)}w | ${clock(group.targetSec)}`);
}
