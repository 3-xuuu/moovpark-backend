// Sinh kịch bản quay cho TEACHER, RECEPTION, ACADEMIC, SALES,
// ACCOUNTANT, HR và GATE_SCANNER theo cùng format CENTER/PARTNER.
import { writeFileSync } from "node:fs";
import { join } from "node:path";
import { pathToFileURL } from "node:url";
import { STAFF_ROLE_GROUPS, STAFF_ROLE_LABELS } from "./staff-role-groups.mjs";
import { applyStaffRoleSourceCorrections } from "./staff-role-source-corrections.mjs";
import { currentSalesCourse } from "./sales-current-course.mjs";
import { currentAccountantCourse } from "./accountant-current-course.mjs";
import { currentReceptionCourse } from "./reception-current-course.mjs";
import { currentAcademicCourse } from "./academic-current-course.mjs";
import { currentGateScannerCourse } from "./gate-scanner-current-course.mjs";
import { currentHrCourse } from "./hr-current-course.mjs";

const requested = process.argv.slice(2).map((role) => role.toLowerCase());
const roles = requested.length ? requested : Object.keys(STAFF_ROLE_GROUPS);

const ROLE_RECORDING_PREP = {
  accountant: [
    "Chuẩn bị ACCOUNTANT root, ACCOUNTANT chi nhánh có PREPARE_BRANCH_PAYROLL và một tài khoản ACCOUNTANT không có quyền xác nhận tiền để quay trạng thái chỉ đọc.",
    "Chuẩn bị khoản phải thu DUE/OVERDUE/PAID; giao dịch ONLINE PENDING/FAILED/SUCCEEDED; proof MANUAL PENDING/REJECTED/CONFIRMED.",
    "Chuẩn bị hóa đơn học phí/MoovPass, VAT Request pending/issued, purchase subscription và thông tin VAT tenant.",
    "Payroll cần một đề xuất chi nhánh, kỳ DRAFT/LOCKED/APPROVED/PAID và phiếu lương cá nhân đã công bố.",
  ],
  sales: [
    "Admin Web: 1 học viên demo, 1 lớp còn mở, 2 Tuition Plans chỉ đọc, 1 Consultation có đủ tên/SĐT/note và 1 Registration PENDING.",
    "Center Workspace: 1 khách chưa có người phụ trách, 1 khách đã quá hẹn liên hệ lại, 1 khách chưa đặt lịch chăm sóc tiếp và 1 khách đã sẵn sàng đăng ký.",
    "Khách dùng để quay bước chốt đăng ký cần có tên trẻ, email phụ huynh hợp lệ và một lớp còn mở để chọn. Chỉ quay thao tác này một lần vì nó tạo đơn đăng ký demo mới.",
    "Center Inbox: chuẩn bị 1 hội thoại phụ huynh, 1 phòng ban và ít nhất 1 mẫu tin nhắn đang dùng được.",
    "Ở màn Registrations, tài khoản SALES chỉ quay đọc trạng thái, ghi chú và bàn giao. Không bấm các nút xử lý thanh toán bằng tài khoản SALES.",
  ],
  reception: [
    "Chuẩn bị RECEPTION có Website add-on/MoovPass entitlement và dữ liệu Guest/Event; có thể thêm tài khoản tenant không có nguồn public để quay menu điều kiện.",
    "Chuẩn bị tài khoản có và không có canConfirmPayments để thể hiện thao tác xác nhận và trạng thái chỉ đọc.",
    "Dữ liệu gồm registration, tuition charge DUE/OVERDUE/PAID, giao dịch ONLINE/MANUAL nhiều trạng thái và proof chờ duyệt.",
    "MoovPass có key còn lượt/hết lượt, top-up request pending/completed và scan history; My Payslip có kỳ APPROVED/PAID.",
  ],
  academic: [
    "Chuẩn bị ACADEMIC root có ít nhất hai chi nhánh để quay bước chọn zone và một ACADEMIC chi nhánh để đối chiếu phạm vi.",
    "Chuẩn bị giáo viên trong pool, một đơn ứng tuyển, một giáo viên chưa gán và một giáo viên đã có lớp/lịch tại chi nhánh.",
    "Chuẩn bị Tuition Plan chỉ đọc; attendance đủ bốn tab và một buổi thiếu check-in; file import đúng/sai mẫu.",
    "Chuẩn bị report/certificate template DRAFT và PUBLISHED, report PENDING và APPROVED, review đủ ba loại, notification theo audience và My Payslip cá nhân.",
  ],
  "gate-scanner": [
    "Chuẩn bị GATE_SCANNER demo trên Staff Web/PWA, camera permission, mạng ổn định và dữ liệu Dashboard/History trong 7 ngày.",
    "Chuẩn bị pass theo buổi/ngày/lượt vào; một pass còn lượt, một pass hết lượt, một trường hợp sai lớp/ca và class selector để Tất cả lớp.",
    "Chuẩn bị QR lookup và QR event nhóm có checkedInNow; chỉ dùng dữ liệu demo, không quay thông tin liên hệ thật.",
    "Mô phỏng lỗi mạng an toàn rồi khôi phục kết nối để kiểm History; không gửi lặp request check-in thật.",
  ],
  hr: [
    "Chuẩn bị HR demo thấy đủ Recruitment, Teachers, Staff và My Payslip; không dùng Students, Sales Pipeline hoặc Payroll tổng.",
    "Chuẩn bị Job Post DRAFT/PUBLISHED, ứng viên ở NEW/SCREENING/INTERVIEW/OFFER và một batch có terminal record để quay moved/skipped.",
    "Chuẩn bị category track Teacher, Staff cần account và Staff không cần account; Hire chỉ thực hiện trên ứng viên demo.",
    "Chuẩn bị Teacher có chứng chỉ/lịch tương lai/đơn ứng tuyển và Staff toàn chuỗi/chi nhánh; role HR/ACCOUNTANT chỉ dùng minh họa giới hạn.",
    "Chuẩn bị một My Payslip cá nhân APPROVED hoặc PAID; CV, export và PDF đều là dữ liệu demo.",
  ],
};

function recordingAccount(role, roleLabel) {
  if (role === "accountant") {
    return `${roleLabel} demo tại root và ${roleLabel} demo tại chi nhánh có PREPARE_BRANCH_PAYROLL`;
  }
  return `${roleLabel} demo`;
}

function words(text) {
  return (text.match(/[\p{L}\p{N}]+/gu) ?? []).length;
}

function clock(seconds) {
  const value = Math.max(0, Math.round(seconds));
  return `${Math.floor(value / 60)}:${String(value % 60).padStart(2, "0")}`;
}

function splitH3(markdown) {
  const body = markdown.replace(/^##\s+.+\r?\n+/, "").trim();
  return body.split(/\r?\n(?=### )/).map((part) => {
    const nl = part.indexOf("\n");
    return {
      title: part.slice(0, nl < 0 ? part.length : nl).replace(/^###\s+/, "").trim(),
      body: (nl < 0 ? "" : part.slice(nl + 1)).trim(),
    };
  });
}

function splitH4(body) {
  const parts = body.split(/\r?\n(?=#### )/);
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

function spokenMarkdown(lesson) {
  const out = [];
  for (const section of splitH3(lesson.content.vi)) {
    const parsed = splitH4(section.body);
    out.push(`**${section.title}**`, "", parsed.lead, "");
    for (const child of parsed.sections) {
      if (child.title === "Quy trình thao tác") continue;
      out.push(`**${child.title}**`, "", child.body, "");
    }
  }
  return out.join("\n").replace(/\n{3,}/g, "\n\n").trim();
}

function actions(section) {
  const process = splitH4(section.body).sections.find((child) => child.title === "Quy trình thao tác");
  if (!process) return [];
  return process.body
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter((line) => line.startsWith("- "))
    .map((line) => line.slice(2).trim());
}

function uniqueScreens(sourceChapter) {
  const seen = new Set();
  const screens = [];
  for (const lesson of sourceChapter.lessons) {
    const screen = lesson.practicePath;
    if (!seen.has(screen)) {
      seen.add(screen);
      screens.push(screen);
    }
  }
  return screens;
}

function timeline(lesson, spec, sourceChapter) {
  const sections = splitH3(lesson.content.vi);
  const weights = sections.map((section) => Math.max(1, words(section.body)));
  const totalWeight = weights.reduce((sum, weight) => sum + weight, 0);
  let cursor = 0;
  return sections.map((section, index) => {
    const end = index === sections.length - 1
      ? spec.targetSec
      : cursor + Math.round((spec.targetSec * weights[index]) / totalWeight);
    const sourceLesson = sourceChapter.lessons[Math.min(index, sourceChapter.lessons.length - 1)];
    const screen = sourceLesson?.practicePath ?? "—";
    const row = `| ${clock(cursor)}–${clock(end)} | ${section.title} | \`${screen}\` |`;
    cursor = end;
    return row;
  }).join("\n");
}

function detailedShots(lesson, sourceChapter) {
  const out = [];
  const sections = splitH3(lesson.content.vi);
  for (const [sectionIndex, section] of sections.entries()) {
    if (section.title === "Lỗi cần tránh") continue;
    const sourceLesson = sourceChapter.lessons[Math.min(sectionIndex, sourceChapter.lessons.length - 1)];
    const screen = sourceLesson?.practicePath ?? "màn đang quay";
    let steps = actions(section);
    if (!steps.length) {
      const actionBody = splitH4(section.body).sections
        .find((child) => child.title === "Màn hình và thao tác thật")
        ?.body.replace(/^Route:\s*`[^`]+`\.\s*/u, "").trim();
      steps = [
        `Mở ${screen}; đưa khu vực “${section.title}” vào giữa khung hình.`,
        actionBody || `Di chuyển con trỏ qua dữ liệu liên quan đến “${section.title}” mà không bấm action ngoài quyền.`,
        "Giữ màn kết quả 2–3 giây để người xem đọc trước khi chuyển phần.",
      ];
    }
    out.push(`#### ${section.title}`, "", "| # | Thao tác | Khung hình |", "|---:|---|---|");
    steps.forEach((step, index) => {
      const frame = index === steps.length - 1
        ? "Toàn màn, giữ kết quả đủ lâu để người xem đọc"
        : "Zoom vùng thao tác, thấy rõ con trỏ và dữ liệu";
      out.push(`| ${index + 1} | ${step.replace(/\|/g, "\\|")} | ${frame} |`);
    });
    out.push("");
  }
  return out.join("\n").trim();
}

function fileName(role, index, slug) {
  return `${role}-${String(index + 1).padStart(2, "0")}-${slug.replace(new RegExp(`^${role}-`), "")}.mp4`;
}

for (const role of roles) {
  const specs = STAFF_ROLE_GROUPS[role];
  if (!specs) throw new Error(`unknown staff role: ${role}`);
  const contentDir = join(import.meta.dirname, "content");
  const merged = (await import(pathToFileURL(join(contentDir, `${role}.mjs`)).href + `?t=${Date.now()}`)).default;
  let source = applyStaffRoleSourceCorrections(
    (await import(pathToFileURL(join(contentDir, `${role}.source.mjs`)).href + `?t=${Date.now()}`)).default,
    role,
  );
  if (role === "sales") source = currentSalesCourse(source);
  if (role === "accountant") source = currentAccountantCourse(source);
  if (role === "reception") source = currentReceptionCourse(source);
  if (role === "academic") source = currentAcademicCourse(source);
  if (role === "gate-scanner") source = currentGateScannerCourse(source);
  if (role === "hr") source = currentHrCourse(source);
  if (merged.chapters.length !== specs.length || source.chapters.length !== specs.length) {
    throw new Error(`${role}: chapter/group count mismatch`);
  }

  const videos = merged.chapters.map((chapter, index) => ({
    chapter,
    lesson: chapter.lessons[0],
    sourceChapter: source.chapters[index],
    spec: specs[index],
    screens: uniqueScreens(source.chapters[index]),
  }));
  const totalWords = videos.reduce((sum, video) => sum + words(spokenMarkdown(video.lesson)), 0);
  const totalSec = specs.reduce((sum, spec) => sum + spec.targetSec, 0);
  const roleLabel = STAFF_ROLE_LABELS[role];
  const accountLabel = recordingAccount(role, roleLabel);

  const out = [
    `# Kịch bản quay video Academy — ${roleLabel}`,
    "",
    `Course: **${merged.title.vi}** · **${videos.length} video** · mỗi video 3–10 phút.`,
    "",
    "Một video = một bài học trong Academy. Quay xong thì upload YouTube unlisted và dán URL vào `videoUrl` của bài tương ứng.",
    "",
    "## Chuẩn bị trước khi quay",
    "",
    `- Dùng một tài khoản **${accountLabel}** đúng phạm vi và đúng menu của role.`,
    "- Dùng tenant demo, không quay trên dữ liệu thật; chuẩn bị sẵn bản ghi ở nhiều trạng thái để màn hình không bị trống.",
    "- Chỉ đọc phần Lời thoại. Timeline, Chuẩn bị và Cảnh quay chi tiết là chỉ dẫn thao tác.",
    "- Bấm tới màn kết quả và giữ khung hình đủ lâu; không dừng con trỏ trước nút Lưu/Xác nhận.",
    ...(ROLE_RECORDING_PREP[role]?.length
      ? [
          "",
          "## Bộ dữ liệu demo bắt buộc",
          "",
          ...ROLE_RECORDING_PREP[role].map((item) => `- ${item}`),
        ]
      : []),
    "",
    `## Tổng quan ${videos.length} video`,
    "",
    "| # | Video | File | Màn chính | Từ | Ước lượng |",
    "|---:|---|---|---|---:|---:|",
    ...videos.map((video, index) => `| ${index + 1} | ${video.lesson.title.vi} | \`${fileName(role, index, video.lesson.slug)}\` | ${video.screens.map((screen) => `\`${screen}\``).join(", ")} | ${words(spokenMarkdown(video.lesson))} | ${clock(video.spec.targetSec)} |`),
    "",
    `Tổng: **${totalWords} từ**, mục tiêu **${clock(totalSec)}** cho cả khoá.`,
    "",
    "---",
    "",
  ];

  videos.forEach((video, index) => {
    const spoken = spokenMarkdown(video.lesson);
    out.push(
      `## Video ${index + 1} — ${video.lesson.title.vi}`,
      "",
      `- **File**: \`${fileName(role, index, video.lesson.slug)}\``,
      `- **Bài trong Academy**: \`${video.lesson.slug}\` (chương: ${video.chapter.title.vi})`,
      `- **Màn cần mở**: ${video.screens.map((screen) => `\`${screen}\``).join(", ")}`,
      `- **Tài khoản quay**: ${accountLabel}.`,
      `- **Ước lượng**: ${clock(video.spec.targetSec)} — ${words(spoken)} từ`,
      "",
      "### Timeline",
      "",
      "| Mốc | Phần | Màn hình |",
      "|---|---|---|",
      timeline(video.lesson, video.spec, video.sourceChapter),
      "",
      "### Chuẩn bị trước khi bấm ghi",
      "",
      `- Mở sẵn ${video.screens.map((screen) => `\`${screen}\``).join(", ")} theo đúng thứ tự timeline.`,
      "- Chuẩn bị một bản ghi demo đủ thông tin để thao tác tới kết quả.",
      "- Nếu có thao tác tạo/gửi/xác nhận, kiểm lại tenant demo trước khi bấm ghi.",
      "",
      "### Lời thoại (chỉ đọc phần này)",
      "",
      spoken,
      "",
      "### Cảnh quay chi tiết (không đọc)",
      "",
      detailedShots(video.lesson, video.sourceChapter),
      "",
      "---",
      "",
    );
  });

  const outputName = `ACADEMY_${roleLabel}_VIDEO_SCRIPT.md`;
  const outputPath = join(import.meta.dirname, "..", "..", "..", "docs", outputName);
  writeFileSync(outputPath, `${out.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");
  console.log(`wrote ${outputName}: ${videos.length} videos, ${clock(totalSec)}`);
}
