// Sinh 2 file, mỗi video 3-10 phút:
//   docs/ACADEMY_CENTER_VIDEO_SCRIPT.md — kịch bản đầy đủ: lời thoại + bảng cảnh quay.
//   docs/ACADEMY_CENTER_VOICEOVER.md    — CHỈ lời thoại, dán thẳng vào giọng đọc AI.
// Nguồn lời thoại: content/center.source24.mjs (chủ đề gốc), gộp theo center-groups.mjs.
// Không thêm câu đệm: lời thoại bám nội dung bài học, chỉ bỏ heading.
import { writeFileSync } from "node:fs";
import { join } from "node:path";
import source from "./content/center.source24.mjs";
import merged from "./content/center.mjs";
import { GROUPS } from "./center-groups.mjs";
import { screenNotes, demoActions } from "./center-video-notes.mjs";

const OUT_PATH = join(import.meta.dirname, "..", "..", "..", "docs", "ACADEMY_CENTER_VIDEO_SCRIPT.md");
const VOICE_PATH = join(import.meta.dirname, "..", "..", "..", "docs", "ACADEMY_CENTER_VOICEOVER.md");
const WPM = 140; // tốc độ nói bình thường
const PAUSE_FACTOR = 1.25; // cộng thêm cho rê chuột, click, chờ màn hình đổi
const SHOT_SEC = 10; // ngân sách mỗi cảnh thao tác
const FINISH_SEC = 18; // cảnh kết quả cần lâu hơn: người xem phải kịp đọc màn hình
const MIN_SEC = 180;
const MAX_SEC = 600;

const VI_HEAD = {
  when: "Khi nào dùng bài này",
  process: "Quy trình thao tác",
  avoid: "Lỗi cần tránh",
  example: "Ví dụ dễ hiểu",
};

// Màn nào bị ẩn theo loại tài khoản. Nguồn: moovpark-web/src/libs/role-config.ts
//   - SUBDOMAIN_GATED_ROUTES (/admin/inbox) + COMPLEX_TREE_GATED_ROUTES
//     (/admin/moovpass, /admin/ai-assistant) chỉ mở cho CÂY COMPLEX, tức COMPLEX
//     hoặc CENTER gói Hyper License. CENTER Trial/Professional KHÔNG có menu.
//   - CENTER_HYPER_MENU dựng với includeSubscription=false → tài khoản Hyper License
//     KHÔNG có menu Gói cước (route vẫn vào được bằng URL, nhưng quay menu thì hụt).
// Hệ quả: không một tài khoản nào quay được cả 7 video. Phải khai rõ ở từng video,
// kẻo người quay mở menu không thấy rồi đứng hình.
const HYPER_ONLY_SCREENS = ["/admin/moovpass", "/admin/inbox", "/admin/ai-assistant"];
const HYPER_HIDDEN_SCREENS = ["/admin/subscription"];

const ACCOUNT_HYPER = "CENTER gói Hyper License (bảng giá gọi là SCALE-UP)";
const ACCOUNT_PRO = "CENTER gói Professional";

function bareScreens(screens) {
  return [...new Set(screens.map((s) => s.split("?")[0]))];
}

// Trả về dòng "Tài khoản quay" cho 1 video: gói nào quay được và vì sao.
function recordAccount(screens) {
  const paths = bareScreens(screens);
  const needHyper = paths.filter((p) => HYPER_ONLY_SCREENS.includes(p));
  const needPro = paths.filter((p) => HYPER_HIDDEN_SCREENS.includes(p));

  if (needHyper.length && needPro.length) {
    return `⚠️ **Phải tách làm 2 lần quay**: \`${needHyper.join("`, `")}\` chỉ có ở ${ACCOUNT_HYPER}, còn \`${needPro.join("`, `")}\` chỉ có menu ở ${ACCOUNT_PRO}.`;
  }
  if (needHyper.length) {
    return `**${ACCOUNT_HYPER}** — \`${needHyper.join("`, `")}\` không có menu ở Trial/Professional.`;
  }
  if (needPro.length) {
    return `**${ACCOUNT_PRO}** — tài khoản Hyper License bị ẩn menu \`${needPro.join("`, `")}\` (được cấp gói, không tự mua).`;
  }
  return "Tài khoản nào cũng quay được (Professional hoặc Hyper License).";
}

function words(text) {
  return (String(text).match(/[\p{L}\p{N}]+/gu) ?? []).length;
}

function clock(sec) {
  const m = Math.floor(sec / 60);
  const s = Math.round(sec % 60);
  return `${m}:${String(s).padStart(2, "0")}`;
}

function slugifyFilename(text) {
  return String(text)
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .replace(/[đĐ]/g, "d")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 60);
}

function lowerFirst(text) {
  return text ? text.charAt(0).toLowerCase() + text.slice(1) : text;
}

function sentence(text) {
  const t = String(text).trim().replace(/[.;:]+$/, "");
  return t ? `${t}.` : "";
}

// Vế nào tự nó đã có "và" thì nối tiếp bằng "và" nữa là câu nói vấp ("... duyệt và chi và hạn mức ...").
// Trường hợp đó tách bằng dấu chấm phẩy, người đọc ngắt nhịp tự nhiên hơn.
function joinList(items) {
  if (items.length <= 1) return items.join("");
  if (items.some((item) => / và /.test(item))) return items.join("; ");
  return `${items.slice(0, -1).join(", ")} và ${items[items.length - 1]}`;
}

// Tách bài gốc thành: đoạn dẫn + các mục ###
function parseLesson(lesson) {
  const md = lesson.content.vi.replace(/^##\s+.+\r?\n+/, "").trim();
  const parts = md.split(/\r?\n(?=### )/);
  const lead = parts[0].startsWith("### ") ? "" : parts.shift().trim();
  const sections = new Map();
  for (const part of parts) {
    const nl = part.indexOf("\n");
    const head = part.slice(0, nl < 0 ? part.length : nl).replace(/^###\s+/, "").trim();
    sections.set(head, (nl < 0 ? "" : part.slice(nl + 1)).trim());
  }
  const bullets = (sections.get(VI_HEAD.process) ?? "")
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.startsWith("- "))
    .map((l) => l.slice(2).replace(/\.$/, "").trim());
  // Chỉ lấy câu đầu của "Lỗi cần tránh": phần chốt bài là nhắc nhanh, không đọc lại cả đoạn.
  const avoidRaw = (sections.get(VI_HEAD.avoid) ?? sections.get(VI_HEAD.example) ?? "")
    .replace(/\s+/g, " ")
    .trim();
  const avoid = (avoidRaw.match(/^.*?[.!?](\s|$)/) ?? [avoidRaw])[0].trim();
  return { lead, bullets, avoid };
}

/**
 * Lời thoại đi thẳng vào giọng đọc AI nên phải sạch tuyệt đối: không markdown,
 * không ký hiệu, không đường dẫn. Gạch dài và ngoặc kép cong làm TTS ngắt nhịp
 * kỳ quặc → đổi về dấu câu thường.
 */
function speakable(text) {
  return String(text)
    .replace(/\*\*/g, "")
    .replace(/`/g, "")
    .replace(/[ \t]*—[ \t]*/g, ", ")
    .replace(/[“”]/g, '"')
    .replace(/[‘’]/g, "'")
    // Gom khoảng trắng NHƯNG giữ ngắt đoạn: giọng đọc AI lấy dòng trống làm chỗ
    // nghỉ. Gom cả \n vào một dấu cách là cả bài thành một hơi đọc không ngắt.
    .replace(/[ \t]{2,}/g, " ")
    .replace(/[ \t]*\n[ \t]*/g, "\n")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

function buildBlocks(lessons) {
  const blocks = [];
  const topics = lessons.map((l) => l.title.vi);

  blocks.push({
    label: "Mở bài",
    screen: `${lessons[0].practicePath} mở sẵn, màn hình tĩnh`,
    text: speakable(
      `Video này đi qua ${topics.length} việc ở tài khoản chủ trung tâm: ${joinList(topics.map(lowerFirst))}. Mình chỉ thẳng trên màn hình, bạn mở song song một tài khoản demo là làm theo được.`,
    ),
  });

  const avoids = [];
  for (const lesson of lessons) {
    const { lead, avoid } = parseLesson(lesson);
    if (avoid) avoids.push(avoid);
    // WHY lời thoại CHỈ có `lead`: bản này được dán thẳng vào giọng đọc AI. Trước
    // kia chỉ dẫn quay ("Vừa nói vừa làm: mở Chi nhánh…") bị trộn vào đây, người
    // đọc/AI sẽ đọc luôn cả chỉ dẫn thành tiếng. Chỉ dẫn giờ nằm ở bảng cảnh quay.
    // Bullet "Quy trình thao tác" cũng bỏ: trùng ý với bảng cảnh quay, giữ hai
    // nguồn hướng dẫn khác nhau chỉ làm người quay phân vân.
    blocks.push({
      label: lesson.title.vi,
      screen: `${lesson.practicePath} — ${lesson.practiceLabel.vi}`,
      text: speakable(lead),
      note: screenNotes[lesson.slug] ?? "",
      demo: demoActions[lesson.slug] ?? null,
    });
  }

  if (avoids.length) {
    blocks.push({
      label: "Chốt bài",
      screen: `quay lại ${lessons[0].practicePath}, màn hình tĩnh`,
      text: speakable(
        `${avoids.length > 1 ? "Mấy lỗi hay gặp nhất" : "Lỗi hay gặp nhất"}: ${avoids.map(sentence).join(" ")} Bài tiếp theo mình đi tiếp phần này.`,
      ),
    });
  }

  return blocks;
}

function timeBlocks(blocks) {
  let cursor = 0;
  return blocks.map((block) => {
    const w = words(block.text);
    // Thời lượng = MAX(đọc lời, làm thao tác), không phải tổng: người quay nói
    // trong lúc click. Đoạn nào ít lời mà nhiều thao tác thì thao tác quyết định
    // độ dài, và ngược lại. Trước kia chỉ đếm chữ nên đoạn nhiều thao tác bị hụt giờ.
    const narrSec = Math.round((w / WPM) * 60 * PAUSE_FACTOR);
    const shotSec = block.demo
      ? block.demo.steps.length * SHOT_SEC + (block.demo.finish ? FINISH_SEC : 0)
      : 0;
    const sec = Math.max(15, narrSec, shotSec);
    const start = cursor;
    cursor += sec;
    return { ...block, words: w, sec, start, end: cursor };
  });
}

const videos = [];
for (const chapter of source.chapters) {
  const bySlug = new Map(chapter.lessons.map((l) => [l.slug, l]));
  for (const group of GROUPS[chapter.slug]) {
    const lessons = (group.lessons ?? chapter.lessons.map((l) => l.slug)).map((s) => bySlug.get(s));
    const mergedLesson = merged.chapters.flatMap((c) => c.lessons).find((l) => l.slug === group.slug);
    if (!mergedLesson) throw new Error(`center.mjs thiếu lesson ${group.slug} — chạy merge-center-lessons.mjs trước`);
    const blocks = timeBlocks(buildBlocks(lessons));
    videos.push({
      title: mergedLesson.title.vi,
      lessonSlug: group.slug,
      chapterTitle: chapter.title.vi,
      // extraScreens: màn có nói trong lời thoại nhưng không phải practicePath của
      //   bài nào (vd Moov AI trong video Tuyển sinh) — thiếu thì người quay không
      //   biết phải mở.
      screens: [...new Set([...lessons.map((l) => l.practicePath), ...(group.extraScreens ?? [])])],
      blocks,
      total: blocks[blocks.length - 1].end,
      words: blocks.reduce((a, b) => a + b.words, 0),
    });
  }
}

videos.forEach((v, i) => {
  v.index = i + 1;
  v.file = `center-${String(i + 1).padStart(2, "0")}-${slugifyFilename(v.title)}.mp4`;
});

const lines = [];
lines.push("# Kịch bản quay video Academy — CENTER", "");
lines.push(`Course: **${source.title.vi}** · **${videos.length} video** · mỗi video 3–10 phút.`, "");
lines.push(
  "Một video = một bài học trong Academy. Quay xong bài nào thì upload YouTube unlisted rồi dán URL vào `videoUrl` của bài đó.",
  ""
);

// Video nào quay được bằng tài khoản nào — suy từ chính danh sách màn, không gõ tay.
const proVideos = videos.filter((v) => !bareScreens(v.screens).some((p) => HYPER_ONLY_SCREENS.includes(p)));
const hyperVideos = videos.filter((v) => !bareScreens(v.screens).some((p) => HYPER_HIDDEN_SCREENS.includes(p)));

lines.push("## Chuẩn bị trước khi quay", "");
lines.push(
  `**Hai tài khoản, không phải một.** Không tài khoản nào thấy đủ menu cho cả ${videos.length} video:`,
  "",
  `| Tài khoản | Quay được video | Vì sao |`,
  `|---|---|---|`,
  `| ${ACCOUNT_PRO} | ${proVideos.map((v) => v.index).join(", ")} | Có menu Gói cước. Không có MoovPass, Hộp tin nhắn, Moov AI. |`,
  `| ${ACCOUNT_HYPER} | ${hyperVideos.map((v) => v.index).join(", ")} | Có MoovPass, Hộp tin nhắn, Moov AI. **Không** có menu Gói cước. |`,
  "",
  "**Một tenant demo riêng, dữ liệu giả 100%.** Đây là điều kiện bắt buộc, vì các video có bấm nút thật: tạo chi nhánh, lưu tài khoản ngân hàng, gửi thông báo, cấp chứng chỉ. Không quay trên tenant đang chạy thật.",
  "",
  "Tenant demo cần có sẵn trước khi bấm ghi hình: 2–3 chi nhánh, 3–5 giáo viên, 10–15 học viên, vài nhân viên đủ các vai trò, 1 kỳ lương nháp, vài hoá đơn ở các trạng thái khác nhau, ít nhất 1 mẫu báo cáo và 1 mẫu chứng chỉ. Màn trống không dạy được ai.",
  ""
);

lines.push("## Cách dùng bản này", "");
lines.push(
  "- **Chỉ đọc phần Lời thoại.** Mục Cảnh quay là chỉ dẫn thao tác, tuyệt đối không đọc thành tiếng.",
  "- Dùng giọng đọc AI thì lấy file `docs/ACADEMY_CENTER_VOICEOVER.md` — file đó chỉ có chữ cần đọc, không lẫn mốc giờ hay bảng biểu.",
  `- Nhịp chuẩn ${WPM} từ/phút. Mốc thời gian lấy giá trị lớn hơn giữa thời gian đọc lời (đã cộng ${Math.round((PAUSE_FACTOR - 1) * 100)}% cho rê chuột) và thời gian làm thao tác (${SHOT_SEC} giây mỗi cảnh, ${FINISH_SEC} giây cho cảnh kết quả).`,
  "- Nói sai thì đừng dừng ghi: im 2 giây rồi nói lại nguyên câu, cắt sau dễ hơn nhiều.",
  "- **Bấm hết nút, quay tới màn kết quả.** Người xem học bằng cách thấy việc hoàn thành, không phải thấy con trỏ dừng trước nút Lưu. Cảnh báo an toàn nói bằng lời — \"trên dữ liệu thật thì kiểm X trước\" — chứ không né thao tác.",
  "- Dữ liệu giả nhưng phải trông thật: tên người Việt, số tiền hợp lý, ngày tháng gần hiện tại. Không để \"test 123\", \"aaa\", \"0000000\" lên hình.",
  "- Setup OBS, bumper intro/outro và cách ghép: xem `academy-video-assets/README.md`.",
  ""
);

lines.push("## Nhắc nhanh về sản phẩm", "");
lines.push(
  "- Tài khoản CENTER quản chuỗi: Tổng quan, Chi nhánh, Giáo viên, Học viên, Nhân sự, Tuyển dụng, MoovPass, Hộp tin nhắn, Banner, Moov AI, Academy nội bộ, Báo cáo, Điểm danh, Đánh giá, Chứng chỉ, Doanh thu, Tài khoản ngân hàng, Thanh toán online, Hoá đơn, Bảng lương, Gói cước, Thông báo, Cài đặt. Lớp học, lịch học và đăng ký nằm ở tài khoản chi nhánh.",
  "- Ba gói: **Trial** dùng thử; **Professional** cho vận hành thường ngày; **Hyper License** là gói cao nhất, do MoovPark cấp chứ không tự mua. Trên bảng giá gói này in là **SCALE-UP**, nhưng trong phần mềm hiển thị là **Hyper License** — nói cả hai tên một lần rồi thống nhất dùng tên trong phần mềm.",
  "- MoovPass, Moov AI và Hộp tin nhắn ẩn/hiện theo **loại tài khoản**, không phải theo gói Trial hay Professional: chỉ cây COMPLEX và CENTER gói Hyper License mới có. Một CENTER Professional dù trả tiền vẫn không thấy 3 menu này. Nói đúng câu đó, đừng nói \"nâng lên Professional là có MoovPass\".",
  "- Website riêng và tên miền riêng thì đúng là theo gói: chỉ Hyper License mới bật được.",
  "- Tài khoản ngân hàng là thông tin nhận tiền; Thanh toán online là kết nối cổng thanh toán tự động. Hai thứ khác nhau.",
  ""
);

lines.push(`## Tổng quan ${videos.length} video`, "");
lines.push("| # | Video | File | Màn chính | Từ | Ước lượng |");
lines.push("|---|---|---|---|---:|---:|");
for (const v of videos) {
  lines.push(`| ${v.index} | ${v.title} | \`${v.file}\` | \`${v.screens.join("`, `")}\` | ${v.words} | ${clock(v.total)} |`);
}
lines.push("");
lines.push(
  `Tổng: **${videos.reduce((a, v) => a + v.words, 0)} từ**, khoảng **${clock(videos.reduce((a, v) => a + v.total, 0))}** cho cả khoá.`,
  ""
);

for (const v of videos) {
  lines.push("---", "");
  lines.push(`## Video ${v.index} — ${v.title}`, "");
  lines.push(`- **File**: \`${v.file}\``);
  lines.push(`- **Bài trong Academy**: \`${v.lessonSlug}\` (chương: ${v.chapterTitle})`);
  lines.push(`- **Màn cần mở**: \`${v.screens.join("`, `")}\``);
  lines.push(`- **Tài khoản quay**: ${recordAccount(v.screens)}`);
  lines.push(`- **Ước lượng**: ${clock(v.total)} — ${v.words} từ`);
  if (v.total < MIN_SEC) lines.push("- ⚠️ Ngắn hơn 3 phút: nói chậm lại, dừng lâu hơn ở mỗi màn.");
  if (v.total > MAX_SEC) lines.push("- ⚠️ Dài hơn 10 phút: cắt bớt phần demo lặp.");
  lines.push("");

  lines.push("### Timeline", "");
  lines.push("| Mốc | Phần | Màn hình |");
  lines.push("|---|---|---|");
  for (const b of v.blocks) lines.push(`| ${clock(b.start)}–${clock(b.end)} | ${b.label} | ${b.screen} |`);
  lines.push("");

  // Chuẩn bị của cả video = gộp `prep` từng phần, đọc một lượt trước khi bấm ghi.
  const preps = v.blocks.filter((b) => b.demo?.prep);
  if (preps.length) {
    lines.push("### Chuẩn bị trước khi bấm ghi", "");
    for (const b of preps) lines.push(`- **${b.label}**: ${b.demo.prep}`);
    lines.push("");
  }

  lines.push("### Lời thoại (đọc phần này)", "");
  for (const b of v.blocks) {
    lines.push(`**${clock(b.start)} — ${b.label}**`, "");
    lines.push(b.text, "");
  }

  lines.push("### Cảnh quay (không đọc)", "");
  for (const b of v.blocks) {
    if (!b.demo) {
      lines.push(`**${clock(b.start)}–${clock(b.end)} · ${b.label}** — ${b.screen}. Màn hình tĩnh, không thao tác.`, "");
      continue;
    }
    lines.push(`**${clock(b.start)}–${clock(b.end)} · ${b.label}** — ${b.screen}`, "");
    if (b.note) lines.push(`> ${b.note}`, "");
    lines.push("| # | Thao tác trên màn hình | Khung hình |");
    lines.push("|---:|---|---|");
    b.demo.steps.forEach((s, i) => {
      lines.push(`| ${i + 1} | ${s.do} | ${s.shot} |`);
    });
    if (b.demo.finish) lines.push(`| ✔ | **CẢNH KẾT QUẢ** — ${b.demo.finish} | Giữ khung, đừng cắt sớm |`);
    lines.push("");
  }
}

writeFileSync(OUT_PATH, `${lines.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");
console.log(`wrote ${OUT_PATH}`);

// ── Bản lời thoại thuần cho giọng đọc AI ────────────────────────────────────
// KHÔNG có mốc giờ, bảng biểu hay chỉ dẫn quay: mọi thứ trong file này đều là
// chữ để đọc. Thêm bất cứ dòng nào không-đọc vào đây là AI sẽ đọc nó lên.
const voice = [];
voice.push("# Lời thoại CENTER — bản cho giọng đọc", "");
voice.push(
  "Mỗi mục dưới đây là một video. Toàn bộ chữ trong mục là chữ cần đọc, không có chỉ dẫn quay lẫn vào.",
  "Kịch bản quay màn hình nằm ở file ACADEMY_CENTER_VIDEO_SCRIPT.md.",
  "",
);
for (const v of videos) {
  voice.push("---", "");
  voice.push(`## Video ${v.index} — ${v.title}`, "");
  voice.push(`File dựng: ${v.file}`, "");
  for (const b of v.blocks) voice.push(b.text, "");
}
writeFileSync(VOICE_PATH, `${voice.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");
console.log(`wrote ${VOICE_PATH}`);

for (const v of videos) {
  const flag = v.total < MIN_SEC ? "  <3p!" : v.total > MAX_SEC ? "  >10p!" : "";
  console.log(`${String(v.index).padStart(2)}. ${clock(v.total)}  ${String(v.words).padStart(4)}w  ${v.file}${flag}`);
}
