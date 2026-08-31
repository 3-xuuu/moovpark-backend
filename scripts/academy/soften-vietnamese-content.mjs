import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import { parseRole } from "./parse-seed.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const contentDir = path.join(__dirname, "content");

const roles = [
  "center",
  "partner",
  "teacher",
  "reception",
  "academic",
  "complex",
  "sales",
  "parent",
  "accountant",
  "hr",
  "gate-scanner",
];

const courseCopy = {
  center: {
    summary: "Nhìn toàn chuỗi, phân quyền cho chi nhánh và kiểm soát vận hành từ tầng trung tâm.",
    description:
      "Khoá này giúp chủ trung tâm điều hành MoovPark theo cách dễ làm: mở chi nhánh, cấp quyền, theo dõi lớp học, điểm danh, MoovPass, tài chính, tuyển sinh, thông báo, báo cáo, chứng chỉ và chất lượng vận hành.",
    learner: "chủ trung tâm",
  },
  partner: {
    summary: "Điều hành chi nhánh trong phạm vi được giao, từ lớp học, đăng ký, tài chính đến chất lượng.",
    description:
      "Khoá này hướng dẫn quản lý chi nhánh dùng MoovPark hằng ngày: xem đúng dữ liệu chi nhánh, biết mục nào mình được thao tác, mở lớp, xử lý đăng ký, đối soát doanh thu, chuẩn bị bảng lương và kiểm tra chất lượng cuối tháng.",
    learner: "quản lý chi nhánh",
  },
  teacher: {
    summary: "Làm đúng lớp được phân công, ghi nhận buổi học rõ ràng và liên lạc an toàn với phụ huynh.",
    description:
      "Khoá này hướng dẫn giáo viên đọc lịch, vào đúng lớp, check-in, điểm danh, giao bài, chấm bài, gửi báo cáo, nhắn phụ huynh, dùng lớp học trực tuyến và bảo vệ tài khoản khi dạy.",
    learner: "giáo viên",
  },
  reception: {
    summary: "Tiếp nhận khách, theo dõi đăng ký, hỗ trợ MoovPass và chuyển việc đúng người trong chi nhánh.",
    description:
      "Khoá này hướng dẫn lễ tân làm việc tại quầy: xem tổng quan, xử lý tin nhắn, tạo hồ sơ học viên, theo dõi đăng ký, xác nhận thanh toán có chứng từ, hỗ trợ MoovPass, quét cổng và chuyển việc ngoài quyền cho đúng người.",
    learner: "lễ tân",
  },
  academic: {
    summary: "Quản lý chương trình, khoá học, lớp, giáo viên, tài liệu và chất lượng học tập.",
    description:
      "Khoá này hướng dẫn học vụ chuẩn bị sản phẩm học tập trên MoovPark: tạo chương trình, khoá học, lớp học, lịch học, phân công giáo viên, soạn bài, gắn tài liệu, nhập dữ liệu hàng loạt và theo dõi chất lượng học tập.",
    learner: "học vụ",
  },
  complex: {
    summary: "Điều hành mô hình tổ hợp nhiều khu: phân quyền, thương hiệu, tài chính kế thừa và báo cáo chung.",
    description:
      "Khoá này giúp chủ tổ hợp hiểu cách vận hành nhiều khu trong cùng một hệ thống: khu nào được làm việc gì, thông tin nào dùng chung, tài khoản ngân hàng nào được kế thừa, thông báo đi về đâu và cách review toàn tổ hợp.",
    learner: "chủ tổ hợp",
  },
  sales: {
    summary: "Từ khách hỏi thông tin đến đăng ký học: theo dõi, chăm sóc và bàn giao rõ ràng.",
    description:
      "Khoá này dành cho tư vấn tuyển sinh: đọc tin nhắn từ nhiều nguồn, ghi nhận nhu cầu phụ huynh, chuyển khách thành đăng ký, theo dõi lịch hẹn, chỉ tiêu và bàn giao cho lễ tân/học vụ đúng lúc.",
    learner: "tư vấn tuyển sinh",
  },
  parent: {
    summary: "Dùng cổng gia đình để xem lịch, bài tập, điểm danh, ví MoovPass, chat, báo cáo và chứng chỉ của con.",
    description:
      "Khoá này dành cho phụ huynh: đăng nhập tài khoản gia đình, theo dõi việc học mỗi ngày, xem ví và MoovPass, nhận thông báo, trao đổi với trung tâm, đọc báo cáo, chứng chỉ và đánh giá của con.",
    learner: "phụ huynh",
  },
  accountant: {
    summary: "Xử lý hoá đơn học phí, MoovPass, VAT và gói cước theo đúng chứng từ.",
    description:
      "Khoá này dành cho kế toán: kiểm tra hoá đơn học phí, lượt MoovPass, thanh toán, VAT và gói cước của trung tâm. Nội dung tập trung vào đối soát rõ ràng, không thao tác thay lễ tân hay học vụ.",
    learner: "kế toán",
  },
  hr: {
    summary: "Đăng tin tuyển dụng, xử lý ứng viên, phỏng vấn và bàn giao hồ sơ trúng tuyển.",
    description:
      "Khoá này dành cho nhân sự: đăng vị trí tuyển dụng, nhận hồ sơ ứng viên, hẹn phỏng vấn, cập nhật kết quả và bàn giao người trúng tuyển thành giáo viên hoặc nhân viên.",
    learner: "nhân sự",
  },
  "gate-scanner": {
    summary: "Quét check-in, tra cứu MoovPass, quét vé sự kiện và xử lý lỗi tại cổng.",
    description:
      "Khoá này dành cho nhân viên quét cổng: chọn đúng chế độ quét, kiểm tra lượt MoovPass, ghi nhận lịch sử ra vào, xử lý mất mạng, sai lớp, sai ca, hết lượt và chuyển trường hợp khó cho đúng bộ phận.",
    learner: "nhân viên quét cổng",
  },
};

const roleToSeedRole = {
  center: "CENTER",
  partner: "PARTNER",
  teacher: "TEACHER",
  reception: "RECEPTION",
  academic: "ACADEMIC",
  complex: "COMPLEX",
  sales: "SALES",
  parent: "PARENT",
  accountant: "ACCOUNTANT",
  hr: "HR",
  "gate-scanner": "GATE_SCANNER",
};

const replacements = [
  [/\bdashboard\b/gi, "Tổng quan"],
  [/\bTeacher Assignments\b/gi, "Phân công giáo viên"],
  [/\bTranslation Review\b/gi, "Duyệt bản dịch"],
  [/\bPayroll Preparation\b/gi, "Chuẩn bị bảng lương"],
  [/\bBank Accounts\b/gi, "Tài khoản ngân hàng"],
  [/\bPrograms\b/gi, "Chương trình"],
  [/\bCourses\b/gi, "Khoá học"],
  [/\bClasses\b/gi, "Lớp học"],
  [/\bSchedules\b/gi, "Lịch học"],
  [/\bRegistrations\b/gi, "Đăng ký"],
  [/\bEvents\b/gi, "Sự kiện"],
  [/\bRevenue\b/gi, "Doanh thu"],
  [/\bInvoices\b/gi, "Hoá đơn"],
  [/\bAttendance\b/gi, "Điểm danh"],
  [/\bReviews\b/gi, "Đánh giá"],
  [/\bSettings\b/gi, "Cài đặt"],
  [/\bStaff\b/gi, "Nhân sự"],
  [/\bRecruitment\b/gi, "Tuyển dụng"],
  [/\bStudents\b/gi, "Học viên"],
  [/\bReports\b/gi, "Báo cáo"],
  [/\bCertificates\b/gi, "Chứng chỉ"],
  [/\bNotifications\b/gi, "Thông báo"],
  [/\bInbox\b/gi, "Hộp tin nhắn"],
  [/\bLive\b/gi, "Lớp học trực tuyến"],
  [/\bOperations\b/gi, "Vận hành"],
  [/\bShared Services\b/gi, "Dịch vụ dùng chung"],
  [/\bInsights\b/gi, "Báo cáo nhanh"],
  [/\broot\b/gi, "chủ chuỗi"],
  [/\bbranch\b/gi, "chi nhánh"],
  [/\bcapability\b/gi, "quyền"],
  [/\bdelegatedCaps\b/g, "quyền được cấp"],
  [/\bdelegatedCapabilities\b/g, "quyền được cấp"],
  [/\broute\b/gi, "đường dẫn"],
  [/\bservice backend\b/gi, "hệ thống xử lý phía sau"],
  [/\bbackend\b/gi, "hệ thống xử lý phía sau"],
  [/\bservices\b/gi, "dịch vụ"],
  [/\bservice\b/gi, "dịch vụ"],
  [/\bURL\b/g, "đường dẫn"],
  [/\bStaffRole\b/g, "vai trò nhân sự"],
  [/\bentity\b/gi, "hồ sơ"],
  [/\bAPI\b/g, "hệ thống"],
  [/\btenant\b/gi, "đơn vị vận hành"],
  [/\bleaf\b/gi, "chi nhánh con"],
  [/\bKPI\b/g, "số liệu chính"],
  [/\bsession\b/gi, "buổi học"],
  [/\bapp shell\b/gi, "khung ứng dụng"],
  [/\bcode-split\b/gi, "tách riêng"],
  [/\bDrawer\b/g, "menu"],
  [/\bteacherId\b/g, "mã giáo viên"],
  [/\bpartnerId\b/g, "mã chi nhánh"],
  [/\bnumberOfSessions\b/g, "số buổi học"],
  [/\bPREPARE_BRANCH_PAYROLL\b/g, "quyền chuẩn bị bảng lương chi nhánh"],
  [/\bMANAGE_STAFF\b/g, "quyền quản lý nhân sự"],
  [/\bMANAGE_STUDENTS\b/g, "quyền quản lý học viên"],
  [/\bMANAGE_MOOVPASS\b/g, "quyền quản lý MoovPass"],
  [/\bMANAGE_BANK_ACCOUNTS\b/g, "quyền quản lý tài khoản ngân hàng"],
  [/\bMANAGE_RECRUITMENT\b/g, "quyền tuyển dụng"],
  [/\bMANAGE_NOTIFICATIONS\b/g, "quyền gửi thông báo"],
  [/\bMANAGE_REPORTS\b/g, "quyền xem báo cáo"],
  [/\bMANAGE_CERTIFICATES\b/g, "quyền cấp chứng chỉ"],
  [/\bMANAGE_CERTIFICATE_TEMPLATES\b/g, "quyền sửa mẫu chứng chỉ"],
  [/\bPRESENT\b/g, "có mặt"],
  [/\bLATE\b/g, "đi muộn"],
  [/\bABSENT\b/g, "vắng"],
  [/\bLEAVE_REQUESTED\b/g, "đã xin nghỉ"],
  [/\bLEAVE_APPROVED\b/g, "nghỉ đã duyệt"],
  [/\bPUBLISHED\b/g, "đã xuất bản"],
  [/\bSYSTEM_ADMIN\b/g, "quản trị hệ thống"],
  [/\bTEACHER\b/g, "giáo viên"],
  [/\bJSON\b/g, "danh sách dữ liệu"],
  [/\bWON_COUNT\b/g, "số đăng ký thành công"],
  [/\bCONVERT_RATE\b/g, "tỷ lệ chuyển đổi"],
  [/\bRSVP\b/g, "phản hồi tham dự"],
  [/\bACCOUNTANT_MENU\b/g, "menu kế toán"],
  [/\bHR_MENU\b/g, "menu nhân sự"],
  [/\bNGAY\b/g, "ngày"],
  [/\bClassEntity\b/g, "hồ sơ lớp học"],
  [/\bplan_limits\b/g, "cấu hình giới hạn gói cước"],
  [/\bmax_programs\b/g, "số chương trình tối đa"],
  [/\bbranch_id\b/g, "mã chi nhánh"],
  [/\bzone_id\b/g, "mã khu"],
  [/\bzone\b/gi, "khu"],
  [/\bdelegation\b/gi, "uỷ quyền"],
  [/\bCENTER\b/g, "chủ trung tâm"],
  [/\bCOMPLEX\b/g, "chủ tổ hợp"],
  [/\bPARTNER\b/g, "quản lý chi nhánh"],
  [/\bACADEMIC\b/g, "học vụ"],
  [/\bRECEPTION\b/g, "lễ tân"],
  [/\bACCOUNTANT\b/g, "kế toán"],
  [/\bGATE_SCANNER\b/g, "nhân viên quét cổng"],
  [/\bSALES\b/g, "tư vấn tuyển sinh"],
  [/\bHR\b/g, "nhân sự"],
  [/\bcenter app\b/gi, "ứng dụng trung tâm"],
  [/\bteacher-web\b/gi, "ứng dụng giáo viên"],
  [/\bstaff\.moovpark\.com\b/gi, "ứng dụng nhân viên"],
];

function stripDiacritics(value) {
  return value.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
}

function replaceOperationalTerms(value) {
  let output = value;
  for (const [pattern, replacement] of replacements) {
    output = output.replace(pattern, replacement);
  }
  return output;
}

function friendlyText(value) {
  let output = replaceOperationalTerms(value);
  return output
    .replace(/\bhọc vụ\s*\(học vụ\)/gi, "học vụ")
    .replace(/\bchủ trung tâm\s*\(chủ trung tâm\)/gi, "chủ trung tâm")
    .replace(/\bchủ tổ hợp\s*\(chủ tổ hợp\)/gi, "chủ tổ hợp")
    .replace(/\bquản lý chi nhánh\s*\(quản lý chi nhánh\)/gi, "quản lý chi nhánh")
    .replace(/\buỷ quyền quyền\b/gi, "cấp quyền")
    .replace(/\bủy quyền quyền\b/gi, "cấp quyền")
    .replace(/\s+/g, " ")
    .trim();
}

function wordsFrom(value) {
  return stripDiacritics(value)
    .split(/[^a-z0-9]+/)
    .filter((word) => word.length > 2)
    .slice(0, 6);
}

function softenMarkdown(value) {
  let output = replaceOperationalTerms(value)
    .replace(/\bhọc vụ\s*\(học vụ\)/gi, "học vụ")
    .replace(/\bchủ trung tâm\s*\(chủ trung tâm\)/gi, "chủ trung tâm")
    .replace(/\bchủ tổ hợp\s*\(chủ tổ hợp\)/gi, "chủ tổ hợp")
    .replace(/\bquản lý chi nhánh\s*\(quản lý chi nhánh\)/gi, "quản lý chi nhánh")
    .replace(/\buỷ quyền quyền\b/gi, "cấp quyền")
    .replace(/\bủy quyền quyền\b/gi, "cấp quyền")
    .replace(/\nquản lý chi nhánh luôn/g, "\nTài khoản quản lý chi nhánh luôn")
    .replace(/\nchủ trung tâm luôn/g, "\nTài khoản chủ trung tâm luôn")
    .replace(/\nchủ tổ hợp luôn/g, "\nTài khoản chủ tổ hợp luôn")
    .replace(/`\/[^`]+`/g, "màn hình tương ứng")
    .replace(/\bMở sidebar\b/gi, "Mở menu bên trái")
    .replace(/\bsidebar\b/gi, "menu bên trái")
    .replace(/\brefresh\b/gi, "tải lại trang")
    .replace(/\baudit\b/gi, "kiểm tra lại")
    .replace(/\bapprove\b/gi, "duyệt")
    .replace(/\bpending\b/gi, "đang chờ")
    .replace(/\bscan\b/gi, "quét")
    .replace(/\bmode\b/gi, "chế độ")
    .replace(/\bread-only\b/gi, "chỉ xem")
    .replace(/\bpublic\b/gi, "công khai")
    .replace(/\bpool\b/gi, "nhóm dùng chung")
    .replace(/\bfallback\b/gi, "kế thừa khi chưa cài riêng")
    .replace(/\bworkflow\b/gi, "quy trình")
    .replace(/\bmeta\b/gi, "thông tin kèm theo")
    .replace(/\bslug\b/gi, "mã đường dẫn")
    .replace(/\bbulk import\b/gi, "nhập hàng loạt")
    .replace(/\bimport\b/gi, "nhập dữ liệu")
    .replace(/\bexport\b/gi, "xuất dữ liệu")
    .replace(/\btemplate\b/gi, "mẫu")
    .replace(/\bchecklist\b/gi, "danh sách kiểm tra")
    .replace(/\bcontext\b/gi, "ngữ cảnh")
    .replace(/\bscope\b/gi, "phạm vi")
    .replace(/\bstatus\b/gi, "trạng thái")
    .replace(/\baction\b/gi, "thao tác")
    .replace(/\bitem\b/gi, "mục")
    .replace(/\bdata\b/gi, "dữ liệu");

  output = output.replace(
    /Không gõ đường dẫn để thử[^.\n]*\./gi,
    "Không tự nhập đường dẫn lạ để thử; nếu thiếu mục cần làm, hãy xin cấp quyền đúng cách."
  );
  output = output.replace(
    /Khi một menu bị ẩn[^.\n]*\./gi,
    "Khi một mục bị ẩn, hãy hỏi người quản lý xem tài khoản chi nhánh đã được cấp quyền chưa."
  );
  output = output.replace(
    /Sau khi chủ chuỗi cấp quyền[^.\n]*\./gi,
    "Sau khi được cấp quyền, hãy đăng nhập lại hoặc tải lại trang để thấy mục mới."
  );
  output = output.replace(
    /Không tự bù số liệu bằng bảng tính riêng\./gi,
    "Không tự sửa số liệu bằng bảng tính riêng, vì ca sau sẽ không biết nguồn nào là đúng."
  );
  output = output.replace(
    /Đừng lấy tài khoản khác để làm thay cho nhanh\./gi,
    "Đừng mượn tài khoản người khác để làm nhanh."
  );
  output = output.replace(/\s+\n/g, "\n").replace(/\n{3,}/g, "\n\n").trim();
  return output;
}

for (const role of roles) {
  const file = path.join(contentDir, `${role}.mjs`);
  const href = pathToFileURL(file).href + `?t=${Date.now()}`;
  const { default: course } = await import(href);
  const seedCourse = parseRole(roleToSeedRole[role])[0];
  const seedModules = new Map(seedCourse.modules.map((module) => [module.order, module]));
  const seedLessons = new Map(seedCourse.modules.flatMap((module) => module.lessons.map((lesson) => [lesson.slug, lesson])));

  course.summary.vi = courseCopy[role].summary;
  course.description.vi = courseCopy[role].description;

  for (const [chapterIndex, chapter] of course.chapters.entries()) {
    const seedModule = seedModules.get(chapterIndex + 1);
    chapter.title.vi = friendlyText(seedModule?.titleI18n?.vi ?? chapter.title.vi);
    for (const lesson of chapter.lessons) {
      const seedLesson = seedLessons.get(lesson.slug);
      lesson.title.vi = friendlyText(seedLesson?.titleI18n?.vi ?? lesson.title.vi);
      lesson.content.vi = softenMarkdown(seedLesson?.contentHtmlI18n?.vi ?? seedLesson?.contentHtml ?? lesson.content.vi);
      if (lesson.practiceLabel?.vi) {
        lesson.practiceLabel.vi = friendlyText(seedLesson?.practiceLabelI18n?.vi ?? lesson.practiceLabel.vi);
      }
    }
  }

  await fs.writeFile(file, `export default ${JSON.stringify(course, null, 2)};\n`, "utf8");
  console.log(`softened ${file}`);
}
