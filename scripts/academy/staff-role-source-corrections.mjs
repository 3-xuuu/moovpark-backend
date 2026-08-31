// Corrections backed by the current product source (routes, visible controls and
// backend role guards).  The *.source.mjs files are retained as the historical
// long-form input; this overlay removes claims that are not implemented before
// courses, seeds and recording scripts are generated.

import { applyTeacherQuizCorrections } from "./teacher-quiz-corrections.mjs";
import { applySalesFriendlyCorrections } from "./sales-friendly-corrections.mjs";
import { applyAccountantFriendlyCorrections } from "./accountant-friendly-corrections.mjs";
import { applyHrFriendlyCorrections } from "./hr-friendly-corrections.mjs";
import { applyReceptionFriendlyCorrections } from "./reception-friendly-corrections.mjs";
import { applyTeacherFriendlyCorrections } from "./teacher-friendly-corrections.mjs";
import { applyAcademicFriendlyCorrections } from "./academic-friendly-corrections.mjs";

const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

const L = (vi, en, zh, th, id, ms) => {
  const viText = vi === en && String(vi).length >= 12 ? `Mục hệ thống: ${vi}` : vi;
  const zhText = zh ?? `中文说明：${en}`;
  const thText = th ?? `คำอธิบายภาษาไทย: ${en}`;
  return {
    vi: viText,
    en,
    zh: /\p{Script=Han}/u.test(zhText) ? zhText : `中文说明：${zhText}`,
    th: /\p{Script=Thai}/u.test(thText) ? thText : `คำอธิบายภาษาไทย: ${thText}`,
    id: id ?? `Bahasa Indonesia: ${en}`,
    ms: ms ?? `Bahasa Melayu: ${en}`,
  };
};

const HEADINGS = {
  vi: ["Phạm vi đã kiểm chứng", "Màn hình và thao tác thật", "Ranh giới quyền"],
  en: ["Verified scope", "Real screen and actions", "Permission boundary"],
  zh: ["已验证范围", "真实页面与操作", "权限边界"],
  th: ["ขอบเขตที่ตรวจสอบแล้ว", "หน้าจอและการทำงานจริง", "ขอบเขตสิทธิ์"],
  id: ["Cakupan terverifikasi", "Layar dan tindakan nyata", "Batas izin"],
  ms: ["Skop disahkan", "Skrin dan tindakan sebenar", "Sempadan kebenaran"],
};

function verifiedContent(title, route, scope, actions, boundary) {
  return Object.fromEntries(LANGS.map((lang) => {
    const [h1, h2, h3] = HEADINGS[lang];
    return [lang, [
      `## ${title[lang]}`,
      "",
      `### ${h1}`,
      scope[lang],
      "",
      `### ${h2}`,
      `Route: \`${route}\`. ${actions[lang]}`,
      "",
      `### ${h3}`,
      boundary[lang],
    ].join("\n")];
  }));
}

function setLesson(course, slug, patch) {
  const lesson = course.chapters.flatMap((chapter) => chapter.lessons).find((item) => item.slug === slug);
  if (!lesson) throw new Error(`${course.role}: lesson not found: ${slug}`);
  if (patch.title) lesson.title = patch.title;
  if (patch.practicePath) lesson.practicePath = patch.practicePath;
  if (patch.content) lesson.content = verifiedContent(
    lesson.title,
    patch.practicePath ?? lesson.practicePath,
    patch.content.scope,
    patch.content.actions,
    patch.content.boundary,
  );
}

function option(key, text, correct = false) {
  return { key, text, correct };
}

function question(prompt, correct, wrong1, wrong2, wrong3, explanation) {
  return {
    question: prompt,
    options: [
      option("A", correct, true),
      option("B", wrong1),
      option("C", wrong2),
      option("D", wrong3),
    ],
    explanation: Object.fromEntries(LANGS.map((lang) => [
      lang,
      `${explanation[lang]} ${prompt[lang]}`,
    ])),
  };
}

const EXPLAIN = L(
  "Đáp án bám theo route, control hiển thị và guard quyền hiện có trong source.",
  "The answer follows the routes, visible controls, and permission guards in the current source.",
  "答案依据当前源码中的路由、可见控件和权限守卫。",
  "คำตอบอิงตาม route, control ที่มองเห็น และ permission guard ใน source ปัจจุบัน",
  "Jawaban mengikuti route, kontrol yang terlihat, dan guard izin pada source saat ini.",
  "Jawapan mengikut route, kawalan yang kelihatan dan guard kebenaran dalam source semasa.",
);

const BASE_PATHS = {
  teacher: {
    "teacher-profile-and-login": "/profile/edit",
    "teacher-apply-to-center": "/",
    "teacher-center-invitations": "/",
    "teacher-account-scope": "/",
    "teacher-schedule-week": "/schedule",
    "teacher-photo-checkin": "/schedule",
    "teacher-session-attendance": "/attendance",
    "teacher-leave-requests": "/classes",
    "teacher-assigned-classes": "/classes",
    "teacher-course-lessons-materials": "/lessons",
    "teacher-pre-class-checklist": "/schedule",
    "teacher-post-class-checklist": "/classes",
    "teacher-close-a-session": "/classes",
    "teacher-create-assignment": "/assignment/new",
    "teacher-manage-assignment": "/assignments",
    "teacher-edit-or-close-an-assignment": "/assignments",
    "teacher-review-submissions": "/assignments",
    "teacher-grade-with-feedback": "/assignments",
    "teacher-read-submissions": "/assignments",
    "teacher-grade-feedback": "/assignments",
    "teacher-use-report-template": "/reports",
    "teacher-create-report": "/reports/new",
    "teacher-report-history": "/reports",
    "teacher-parent-chat": "/messages",
    "teacher-notifications": "/",
    "teacher-hybelive": "/live",
    "teacher-one-to-one-call": "/messages",
    "teacher-settings-security": "/settings",
  },
  reception: {
    "reception-what-reception-owns": "/admin",
    "reception-daily-checklist": "/admin/inbox",
    "reception-what-reception-does-not-do": "/admin",
    "reception-escalation-basics": "/admin/inbox",
    "reception-create-student-profile": "/admin/students",
    "reception-transfer-not-recreate": "/admin/students",
    "reception-bulk-import-basics": "/admin/students",
    "reception-bulk-import-dedupe-rules": "/admin/students",
    "reception-registration-intake": "/admin/registrations",
    "reception-payment-proof-required": "/admin/registrations",
    "reception-confirm-triggers-revenue-and-moovpass": "/admin/registrations",
    "reception-what-if-confirm-fails": "/admin/registrations",
    "reception-moovpass-basics": "/admin/moovpass?tab=keys",
    "reception-moovpass-expiry-first-scan": "/admin/moovpass?tab=keys",
    "reception-gate-issue-unconfirmed-registration": "/admin/moovpass?tab=history",
    "reception-gate-issue-expired-or-wrong-class": "/admin/moovpass?tab=history",
    "reception-inbox-three-sources": "/admin/inbox",
    "reception-inbox-response-discipline": "/admin/inbox",
    "reception-reply-in-inbox": "/admin/consultations",
    "reception-small-center-dual-role": "/admin/guest-orders",
    "reception-no-invoice-access": "/admin",
    "reception-no-certificates-no-full-attendance": "/admin/students",
    "reception-what-reception-can-check": "/admin/registrations",
    "reception-escalation-checklist": "/admin/inbox",
  },
  academic: {},
  sales: {},
  accountant: {},
  hr: {},
  "gate-scanner": {},
};

function normalizeBasePaths(course, role) {
  const explicit = BASE_PATHS[role] ?? {};
  for (const lesson of course.chapters.flatMap((chapter) => chapter.lessons)) {
    if (explicit[lesson.slug]) {
      lesson.practicePath = explicit[lesson.slug];
      continue;
    }
    if (role === "gate-scanner") lesson.practicePath = "https://staff.moovpark.com/";
    else if (lesson.practicePath.startsWith("/admin/")) lesson.practicePath = lesson.practicePath.split("?")[0];
    else if (role === "teacher") lesson.practicePath = lesson.practicePath.split("?")[0];
  }
}

function correctTeacher(course) {
  course.description = L(
    "Khoá này hướng dẫn giáo viên kiểm tra hồ sơ và phạm vi tài khoản, đọc lịch, vào đúng lớp, check-in, điểm danh, giao bài, chấm bài, gửi báo cáo, nhắn phụ huynh, dùng lớp học trực tuyến và bảo vệ tài khoản khi dạy.",
    "This course teaches teachers to verify their profile and account scope, use assigned schedules and classes, check in, record attendance, manage assignments and grading, send reports, communicate with parents, host live classes, and protect their account.",
    "本课程指导教师核对个人资料与账号权限，使用已分配的课表和班级，完成签到、考勤、作业、评分、报告、家长沟通、直播课堂和账号安全操作。",
    "คอร์สนี้สอนครูตรวจโปรไฟล์และขอบเขตบัญชี ใช้ตารางและชั้นที่ได้รับมอบหมาย เช็กอิน บันทึกการเข้าเรียน จัดการงานและคะแนน ส่งรายงาน ติดต่อผู้ปกครอง จัดชั้นเรียนสด และปกป้องบัญชี",
    "Kursus ini mengajarkan guru memeriksa profil dan cakupan akun, memakai jadwal serta kelas yang ditugaskan, check-in, mencatat kehadiran, mengelola tugas dan nilai, mengirim laporan, berkomunikasi dengan orang tua, mengadakan kelas live, dan melindungi akun.",
    "Kursus ini mengajar guru menyemak profil dan skop akaun, menggunakan jadual serta kelas ditugaskan, daftar masuk, merekod kehadiran, mengurus tugasan dan markah, menghantar laporan, berkomunikasi dengan ibu bapa, mengendalikan kelas langsung dan melindungi akaun.",
  );
  course.chapters[0].title = L(
    "Tài khoản, hồ sơ và phạm vi giáo viên",
    "Teacher account, profile, and scope",
    "教师账号、个人资料与权限范围",
    "บัญชี โปรไฟล์ และขอบเขตสิทธิ์ครู",
    "Akun, profil, dan cakupan guru",
    "Akaun, profil dan skop guru",
  );
  const firstChapterLessonSlugs = new Set([
    "teacher-secure-sign-in-and-profile",
    "teacher-understand-account-scope",
  ]);
  course.chapters[0].lessons = course.chapters[0].lessons.filter((lesson) => firstChapterLessonSlugs.has(lesson.slug));
  if (course.chapters[0].lessons.length !== firstChapterLessonSlugs.size) {
    throw new Error("TEACHER account chapter must contain profile and account-scope lessons");
  }
  setLesson(course, "teacher-secure-sign-in-and-profile", {
    title: L("Đăng nhập an toàn và hoàn thiện hồ sơ", "Secure sign-in and complete the profile"),
    practicePath: "/profile/edit",
    content: {
      scope: L(
        "Profile và Edit Profile lưu tên, bằng cấp, điện thoại, địa chỉ, ngày sinh, giới tính và file chứng chỉ của giáo viên đang đăng nhập.",
        "Profile and Edit Profile store the signed-in teacher's name, degree, phone, address, date of birth, gender, and certificate files.",
      ),
      actions: L(
        "Mở tab Tôi, vào Edit Profile, kiểm từng trường, chỉ tải ảnh/PDF chứng chỉ đúng người, bấm Save changes một lần rồi mở lại hồ sơ để xác nhận.",
        "Open Me, enter Edit Profile, verify each field, upload only the correct teacher's image/PDF certificate, save once, and reopen the profile to confirm.",
      ),
      boundary: L(
        "Không dùng dữ liệu giả trên tài khoản thật, không tải chứng chỉ của đồng nghiệp và không chia sẻ tài khoản trên thiết bị dùng chung.",
        "Do not use fabricated data on a real account, upload a colleague's certificate, or share an account on a common device.",
      ),
    },
  });
  setLesson(course, "teacher-understand-account-scope", {
    title: L("Hiểu phạm vi tài khoản giáo viên", "Understand teacher account scope"),
    practicePath: "/",
    content: {
      scope: L(
        "Home, Schedule, Lớp học, Assignments, Báo cáo, Messages và Thông báo chỉ tải dữ liệu thuộc giáo viên đang đăng nhập và trung tâm của tài khoản đó.",
        "Home, Schedule, Classes, Assignments, Reports, Messages, and Notifications load only data scoped to the signed-in teacher and that account's center.",
      ),
      actions: L(
        "Kiểm tên giáo viên và trung tâm trên Home, sau đó mở Schedule và Lớp học để xác nhận các lớp được phân công; khi thiếu lớp, gửi tên lớp và thời điểm cho academic hoặc quản lý kiểm tra.",
        "Verify the teacher and center on Home, then open Schedule and Classes to confirm assignments; when a class is missing, send its name and time to academic staff or a manager.",
      ),
      boundary: L(
        "Không tự truyền ID của giáo viên khác, không dùng tài khoản chung và không tạo bản ghi thay cho bộ phận có quyền phân công.",
        "Do not pass another teacher's ID, use a shared account, or create records on behalf of the team responsible for assignments.",
      ),
    },
  });
  setLesson(course, "teacher-edit-or-close-an-assignment", {
    title: L("Lọc và mở lại bài tập đã giao", "Filter and reopen assigned work", "筛选并重新打开已布置作业", "กรองและเปิดงานที่มอบหมายแล้ว", "Filter dan buka kembali tugas", "Tapis dan buka semula tugasan"),
    practicePath: "/assignments",
    content: {
      scope: L("Danh sách Assignments có bộ lọc To grade, Graded và All; mỗi thẻ mở Assignment detail.", "Assignments provides To grade, Graded, and All filters; each card opens Assignment detail."),
      actions: L("Giáo viên lọc danh sách, mở đúng bài, xem tiến độ nộp và đi vào chi tiết để chấm.", "Teachers filter the list, open the correct assignment, review submission progress, and grade from its detail."),
      boundary: L("UI hiện tại không có nút đóng, xoá hoặc chỉnh sửa bài đã giao; không hướng dẫn các thao tác đó.", "The current UI has no close, delete, or edit action for an assigned item; do not teach those actions."),
    },
  });
  applyTeacherQuizCorrections(course);
}

function correctReception(course) {
  course.chapters[4].title = L("Inbox và xử lý nguồn yêu cầu", "Inbox and intake handling", "收件箱与请求处理", "Inbox และการจัดการคำขอ", "Inbox dan penanganan permintaan", "Inbox dan pengendalian permintaan");
  setLesson(course, "reception-what-reception-owns", {
    title: L("Các màn Reception thực sự sử dụng", "Screens Reception actually uses", "前台实际使用的页面", "หน้าจอที่ Reception ใช้จริง", "Layar yang benar-benar digunakan Reception", "Skrin yang benar-benar digunakan Reception"),
    practicePath: "/admin",
    content: {
      scope: L("Menu Reception có Dashboard, MoovPass, Students, Classes, Schedules, Registrations và Inbox; route guard còn cho phép khu Scan/History.", "Reception's menu has Dashboard, MoovPass, Students, Classes, Schedules, Registrations, and Inbox; the route guard also allows Scan/History."),
      actions: L("Tạo/sửa học viên, tiếp nhận và xác nhận registration, tra MoovPass, đọc lịch/lớp và xử lý trạng thái các nguồn trong Inbox.", "Create/edit students, receive and confirm registrations, look up MoovPass, read Classes/Schedules, and process statuses for Inbox sources."),
      boundary: L("Classes và Schedules là view-only với Reception; Consultation không có ô gửi reply trực tiếp.", "Classes and Schedules are view-only for Reception; Consultation has no direct reply composer."),
    },
  });
  setLesson(course, "reception-daily-checklist", {
    title: L("Checklist đầu ca theo màn thật", "Start-of-shift checklist on real screens", "基于真实页面的开班检查", "เช็กลิสต์เริ่มกะบนหน้าจอจริง", "Checklist awal shift pada layar nyata", "Senarai semak mula syif pada skrin sebenar"),
    practicePath: "/admin/inbox",
    content: {
      scope: L("Inbox cho biết Consultation, Guest Orders và Event Registrations; Registrations cho biết đơn đang chờ; MoovPass History cho biết lượt quét gần đây.", "Inbox covers Consultations, Guest Orders, and Event Registrations; Registrations shows pending requests; MoovPass History shows recent scans."),
      actions: L("Đầu ca kiểm ba tab Inbox và cập nhật stage/status, sau đó xử lý registration chờ thanh toán và rà MoovPass History khi có sự cố.", "At shift start, check all three Inbox tabs and update stage/status, then handle registrations awaiting payment and review MoovPass History for incidents."),
      boundary: L("Không quay thao tác gửi tin từ Consultation vì màn này chỉ cho đọc thông tin/note và đổi stage.", "Do not record message sending from Consultation because this screen only reads details/notes and changes stage."),
    },
  });
  setLesson(course, "reception-escalation-basics", {
    title: L("Chuyển việc bằng dữ liệu có sẵn", "Escalate with available record data", "使用现有记录信息转交", "ส่งต่องานด้วยข้อมูลที่มี", "Eskalasi dengan data rekaman yang tersedia", "Eskalasi dengan data rekod tersedia"),
    practicePath: "/admin/inbox",
    content: {
      scope: L("Consultation cung cấp thông tin liên hệ, nội dung/note và stage; Registration có mã đơn, học viên, lớp, trạng thái và note đã lưu khi tạo.", "Consultation provides contact details, content/note, and stage; Registration has its ID, student, Class, status, and the note saved at creation."),
      actions: L("Khi cần chuyển Academic/Accountant/owner, dùng đúng mã bản ghi và thông tin đang hiển thị qua kênh vận hành của đơn vị, rồi cập nhật stage/status có sẵn.", "When escalating to Academic, Accountant, or owner, pass the visible record ID/details through the center's operating channel, then update the available stage/status."),
      boundary: L("Inbox không có trường ghi handoff note mới hay composer chung; không hướng dẫn nhập dữ liệu vào control không tồn tại.", "Inbox has no general handoff-note field or shared composer; do not teach input into a nonexistent control."),
    },
  });
  setLesson(course, "reception-transfer-not-recreate", {
    title: L("Tra cứu, sửa hồ sơ và đổi trạng thái học viên", "Find, edit, and update student status", "查找、编辑并更新学员状态", "ค้นหา แก้ไข และอัปเดตสถานะนักเรียน", "Cari, edit, dan perbarui status siswa", "Cari, edit dan kemas kini status pelajar"),
    practicePath: "/admin/students",
    content: {
      scope: L("Màn Học viên hiện có tìm kiếm, xem lớp đang học, sửa hồ sơ và đổi trạng thái.", "The Students screen currently supports search, current-class display, profile editing, and status changes."),
      actions: L("Tìm đúng học viên, mở Sửa để cập nhật hồ sơ hoặc dùng danh sách trạng thái khi cần.", "Find the correct student, open Edit for profile changes, or use the status selector when needed."),
      boundary: L("Nút Xếp lớp hàng loạt hiện chưa nối hành động trong UI; việc chuyển lớp phải xử lý qua luồng đăng ký/lớp đang có, không quay thao tác giả.", "The bulk Assign control is not wired in the current UI; class transfers must use an implemented registration/class workflow, not a fictional action."),
    },
  });
  setLesson(course, "reception-registration-intake", {
    title: L("Tạo Registration từ học viên đã có", "Create a Registration for an existing student", "为已有学员创建报名", "สร้าง Registration สำหรับนักเรียนที่มีอยู่", "Buat Registration untuk siswa yang sudah ada", "Cipta Registration untuk pelajar sedia ada"),
    practicePath: "/admin/registrations",
    content: {
      scope: L("Form Registration hiện chỉ có Học viên, Lớp và Ghi chú; học viên mới phải được tạo trước trên Students.", "The Registration form currently has Student, Class, and Note; a new student must be created first on Students."),
      actions: L("Nếu chưa có hồ sơ, sang Students tạo học viên; quay lại Registrations, chọn đúng học viên/lớp, thêm note cần thiết và tạo đơn.", "If no profile exists, create the student on Students; return to Registrations, choose the correct student/Class, add the needed note, and create the request."),
      boundary: L("Không có form tạo học viên nhúng trong modal Registration và không có trường gói/ưu đãi/ngày bắt đầu ở form này.", "There is no embedded student-create form in the Registration modal and no package, promotion, or start-date field in this form."),
    },
  });
  setLesson(course, "reception-reply-in-inbox", {
    title: L("Cập nhật trạng thái Consultation", "Update consultation status", "更新咨询状态", "อัปเดตสถานะ consultation", "Perbarui status konsultasi", "Kemas kini status konsultasi"),
    practicePath: "/admin/consultations",
    content: {
      scope: L("Inbox admin là hub ba tab; tab Consultations cho xem thông tin liên hệ, ghi chú và đổi stage.", "Admin Inbox is a three-tab hub; Consultations shows contact details, notes, and stage updates."),
      actions: L("Mở Consultation, đọc thông tin liên hệ và note, rồi cập nhật stage phù hợp sau khi xử lý.", "Open a consultation, read its contact details and note, then update the appropriate stage after handling it."),
      boundary: L("Màn này không có ô chat hoặc nút gửi trả lời. Không nói rằng lễ tân trả lời phụ huynh trực tiếp trong Inbox.", "This screen has no chat composer or send-reply action. Do not claim Reception replies to parents directly inside Inbox."),
    },
  });
  setLesson(course, "reception-inbox-response-discipline", {
    title: L("Cập nhật stage và status sau khi xử lý", "Update stage and status after handling", "处理后更新阶段与状态", "อัปเดต stage และ status หลังจัดการ", "Perbarui stage dan status setelah ditangani", "Kemas kini stage dan status selepas dikendalikan"),
    practicePath: "/admin/consultations",
    content: {
      scope: L("Mỗi nguồn Inbox có action trạng thái riêng: Consultation đổi stage, Guest Order xác nhận/hủy, Event Registration duyệt/từ chối theo trạng thái.", "Each Inbox source has its own status actions: Consultation changes stage, Guest Order confirms/cancels, and Event Registration approves/rejects by state."),
      actions: L("Mở đúng bản ghi, đọc chi tiết, thực hiện liên hệ ngoài màn nếu cần, rồi dùng action trạng thái đang hiển thị để danh sách phản ánh việc đã xử lý.", "Open the correct record, read its details, contact outside the screen if needed, then use the visible status action so the list reflects the work."),
      boundary: L("Không nói hệ thống lưu call note hoặc reply text nếu màn không có field/action tương ứng.", "Do not claim the system stores a call note or reply text when the screen has no corresponding field/action."),
    },
  });
  setLesson(course, "reception-small-center-dual-role", {
    title: L("Xử lý Guest Orders và Event Registrations", "Handle guest orders and event registrations", "处理访客订单与活动报名", "จัดการ Guest Orders และ Event Registrations", "Tangani guest order dan registrasi event", "Kendalikan guest order dan pendaftaran acara"),
    practicePath: "/admin/guest-orders",
    content: {
      scope: L("Reception được phép mở Guest Orders và Event Registrations từ Inbox hoặc route tương ứng.", "Reception can open Guest Orders and Event Registrations from Inbox or their direct routes."),
      actions: L("Lọc theo trạng thái, kiểm chi tiết và dùng đúng action đang hiển thị như xác nhận/hủy đơn hoặc duyệt/từ chối đăng ký sự kiện.", "Filter by status, inspect details, and use only visible actions such as confirming/cancelling an order or approving/rejecting an event registration."),
      boundary: L("Đây là quyền màn hình của Reception, không có nghĩa tài khoản tự biến thành SALES hoặc được dùng lead pipeline của người khác.", "This is Reception screen access; it does not change the account into SALES or grant ownership of another person's lead pipeline."),
    },
  });
  setLesson(course, "reception-escalation-checklist", {
    title: L("Checklist thông tin khi chuyển đúng người", "Information checklist for escalation", "转交时的信息清单", "เช็กลิสต์ข้อมูลสำหรับการส่งต่อ", "Checklist informasi untuk eskalasi", "Senarai maklumat untuk eskalasi"),
    practicePath: "/admin/inbox",
    content: {
      scope: L("Các màn nguồn cho Reception đọc mã bản ghi, người liên hệ/học viên, lớp hoặc event, trạng thái và nội dung/note đã có.", "Source screens let Reception read the record ID, contact/student, Class or event, status, and existing content/note."),
      actions: L("Khi báo đúng role, gửi kèm mã bản ghi, người liên quan, vấn đề và trạng thái hiện tại; sau đó quay lại kiểm stage/status để tránh bỏ sót.", "When escalating to the right role, include the record ID, person, issue, and current status; then revisit the stage/status to avoid losing the case."),
      boundary: L("Đây là checklist vận hành dựa trên dữ liệu đọc được, không phải chức năng tạo task/handoff note tự động trong Inbox.", "This is an operating checklist based on readable data, not an automatic task or handoff-note feature in Inbox."),
    },
  });

  const centerInboxTitle = L(
    "Phân biệt Admin Inbox và Center Inbox",
    "Distinguish Admin Inbox from Center Inbox",
    "区分管理后台 Inbox 与中心 Inbox",
    "แยก Admin Inbox กับ Center Inbox",
    "Bedakan Admin Inbox dan Center Inbox",
    "Bezakan Admin Inbox dan Center Inbox",
  );
  course.chapters[4].lessons.push({
    slug: "reception-center-inbox-and-catalog",
    title: centerInboxTitle,
    content: verifiedContent(
      centerInboxTitle,
      "https://center.moovpark.com/inbox",
      L(
        "Admin Inbox gom Consultations, Guest Orders và Event Registrations để xử lý trạng thái. Center Inbox là khu hội thoại thật: tin nhắn phụ huynh, phòng ban và hàng đợi Nhà trường dành cho Reception/owner; Catalog chỉ cho tra lớp và lịch.",
        "Admin Inbox groups Consultations, Guest Orders, and Event Registrations for status handling. Center Inbox is the real conversation workspace for parent messages, department rooms, and the School Desk queue available to Reception/owners; Catalog is read-only Class and schedule lookup.",
      ),
      L(
        "Dùng Admin Inbox để xử lý bản ghi nguồn; chuyển sang Center Inbox khi cần nhắn tin hoặc nhận hàng đợi Nhà trường, và mở Catalog để tra lớp, lịch hoặc chỗ trống trước khi trả lời.",
        "Use Admin Inbox for source records; switch to Center Inbox for messaging or the School Desk queue, and open Catalog to check Classes, schedules, or capacity before replying.",
      ),
      L(
        "Center Inbox không cấp quyền Sales Pipeline. Reception bị chuyển về Dashboard nếu gõ trực tiếp /pipeline, /follow-ups hoặc /leads.",
        "Center Inbox does not grant Sales Pipeline access. Reception is redirected to Dashboard when opening /pipeline, /follow-ups, or /leads directly.",
      ),
    ),
    practicePath: "https://center.moovpark.com/inbox",
    practiceLabel: course.chapters[0].lessons[0].practiceLabel,
    durationSec: 120,
  });
}

function correctAcademic(course) {
  setLesson(course, "academic-role-overview", {
    title: L("Hai không gian làm việc của Học vụ", "Academic's two workspaces", "教务的两个工作空间", "พื้นที่ทำงานสองส่วนของ Academic", "Dua ruang kerja Academic", "Dua ruang kerja Academic"),
    practicePath: "https://center.moovpark.com/dashboard",
    content: {
      scope: L(
        "Admin Web là nơi ACADEMIC quản Programs, Courses, Classes, Schedules, giáo viên và báo cáo. Center Workspace bổ sung Dashboard cá nhân, Inbox hội thoại, Catalog tra lớp/lịch và Profile.",
        "Admin Web is where ACADEMIC manages Programs, Courses, Classes, Schedules, teachers, and reports. Center Workspace adds a personal Dashboard, conversation Inbox, read-only Class/schedule Catalog, and Profile.",
      ),
      actions: L(
        "Dùng Admin Web cho thao tác học vụ; dùng Center Dashboard để đọc KPI cá nhân, Center Inbox để trao đổi và Catalog để tra cứu nhanh lớp/lịch.",
        "Use Admin Web for academic operations; use Center Dashboard for personal KPIs, Center Inbox for conversations, and Catalog for quick Class/schedule lookup.",
      ),
      boundary: L(
        "Center Workspace không mở Sales Pipeline cho ACADEMIC; /pipeline, /follow-ups và /leads sẽ chuyển về Dashboard.",
        "Center Workspace does not grant Sales Pipeline access to ACADEMIC; /pipeline, /follow-ups, and /leads redirect to Dashboard.",
      ),
    },
  });
  setLesson(course, "academic-content-tree", {
    title: L("Cây học thuật: Chương trình, Khoá học, Lớp và Bài học", "Academic tree: programs, courses, classes, and lessons", "教学结构：项目、课程、班级与课时", "โครงสร้างวิชาการ: โปรแกรม คอร์ส คลาส และบทเรียน", "Pohon akademik: program, kursus, kelas, dan pelajaran", "Pokok akademik: program, kursus, kelas dan pelajaran"),
    practicePath: "/admin/programs",
    content: {
      scope: L("Chương trình chứa Khoá học. Lớp được mở từ Khoá học; Bài học cũng được quản lý dưới Khoá học.", "A Program contains Courses. Classes are opened from a Course, and Lessons are also managed under a Course."),
      actions: L("Đi từ Programs sang Courses; từ một Course mở danh sách Lessons hoặc tạo Class tham chiếu Course đó.", "Navigate from Programs to Courses; from a Course open its Lessons or create a Class that references it."),
      boundary: L("Không mô tả Bài học là con trực tiếp của Lớp: route thật là /admin/courses/{courseId}/lessons.", "Do not describe Lessons as direct Class children: the real route is /admin/courses/{courseId}/lessons."),
    },
  });
  setLesson(course, "academic-assign-teacher-to-class", {
    title: L("Gán giáo viên vào chi nhánh và chọn giáo viên cho Lớp", "Assign teachers to a branch and select one for a Class", "将教师分配到分校并为班级选择教师", "กำหนดครูให้สาขาและเลือกครูให้คลาส", "Tetapkan guru ke cabang dan pilih untuk Kelas", "Tetapkan guru ke cawangan dan pilih untuk Kelas"),
    practicePath: "/admin/teacher-assignments",
    content: {
      scope: L("Teacher Assignments bật/tắt giáo viên trong pool cho chi nhánh hiện tại. Form Lớp mới là nơi chọn giáo viên phụ trách Lớp.", "Teacher Assignments toggles pool membership for the current branch. The Class form is where the Class teacher is selected."),
      actions: L("Chọn đúng chi nhánh, Assign giáo viên vào zone; sau đó mở Classes và chọn giáo viên đã active khi tạo/sửa Lớp.", "Select the branch, assign the teacher to that zone, then choose an active teacher in the Classes create/edit form."),
      boundary: L("Màn Teacher Assignments không có bộ chọn Lớp và không tự ghi giáo viên vào một Lớp cụ thể.", "Teacher Assignments has no Class selector and does not directly attach a teacher to a specific Class."),
    },
  });
  setLesson(course, "academic-schedule-conflict", {
    title: L("Phát hiện trùng lịch khi xếp Schedule", "Detect conflicts while scheduling", "排课时检测冲突", "ตรวจตารางชนขณะจัด Schedule", "Deteksi konflik saat menjadwalkan", "Kesan konflik semasa menjadualkan"),
    practicePath: "/admin/schedules",
    content: {
      scope: L("Kiểm tra trùng giáo viên/lớp nằm trong form tạo Schedule và được backend kiểm lại khi lưu.", "Teacher and Class conflict checks live in the Schedule form and are validated again by the backend on save."),
      actions: L("Chọn lớp, thời gian và giáo viên; đọc cảnh báo conflict rồi đổi slot hoặc giáo viên trước khi lưu.", "Choose the Class, time, and teacher; read any conflict warning and change the slot or teacher before saving."),
      boundary: L("Không nói hệ thống cảnh báo trùng giờ ngay lúc Assign giáo viên vào zone; hai thao tác là hai màn khác nhau.", "Do not claim the zone-assignment action checks timetable conflicts; these are separate screens."),
    },
  });
  setLesson(course, "academic-class-schedule", {
    title: L("Xếp lịch học theo Lớp và giáo viên", "Schedule Classes and teachers", "按班级与教师排课", "จัดตารางคลาสและครู", "Jadwalkan Kelas dan guru", "Jadualkan Kelas dan guru"),
    practicePath: "/admin/schedules",
    content: {
      scope: L("Form Schedule hỗ trợ chọn một hoặc nhiều Lớp, khoảng ngày/ngày học, giờ bắt đầu-kết thúc và giáo viên; backend kiểm tra xung đột khi lưu.", "The Schedule form supports one or more Classes, a date range/date, start/end times, and a teacher; the backend checks conflicts on save."),
      actions: L("Chọn đúng Course/Lớp, giáo viên và thời gian, đọc preview/cảnh báo rồi lưu; khi lỗi conflict thì đổi giáo viên hoặc slot.", "Choose the correct Course/Class, teacher, and time, review the preview/warning, then save; change the teacher or slot when a conflict is reported."),
      boundary: L("Form hiện không có trường phòng học; không hướng dẫn kiểm hoặc đặt room trên màn Schedule.", "The current form has no room field; do not teach room selection or room-conflict controls on Schedule."),
    },
  });
  setLesson(course, "academic-teacher-workload", {
    title: L("Tra cứu pool và trạng thái phân công giáo viên", "Review teacher pool and assignment status", "查看教师池与分配状态", "ตรวจ pool ครูและสถานะการมอบหมาย", "Tinjau pool guru dan status penugasan", "Semak pool guru dan status tugasan"),
    practicePath: "/admin/teacher-assignments",
    content: {
      scope: L("Màn hiện tại hiển thị tổng pool, số đã gán và trạng thái Assigned của từng giáo viên.", "The current screen shows the pool total, assigned count, and each teacher's Assigned state."),
      actions: L("Tìm giáo viên, kiểm trạng thái rồi Assign hoặc Unassign trong chi nhánh đang chọn.", "Search for a teacher, inspect the state, then Assign or Unassign in the selected branch."),
      boundary: L("Source hiện không có dashboard đếm tổng số Lớp hay giờ dạy theo giáo viên; không gọi đây là màn workload.", "The current source has no dashboard of Classes or teaching hours per teacher; do not present this as a workload screen."),
    },
  });
  setLesson(course, "academic-create-lesson", {
    title: L("Soạn bài học trong Khoá học", "Create lessons inside a Course", "在课程中创建课时", "สร้างบทเรียนในคอร์ส", "Buat pelajaran di dalam Kursus", "Cipta pelajaran dalam Kursus"),
    practicePath: "/admin/courses",
    content: {
      scope: L("Bài học vận hành thuộc Course và được mở bằng nút quản lý Lessons trên dòng Course.", "Operational lessons belong to a Course and are opened from the Course row's Lessons action."),
      actions: L("Mở Courses, chọn Lessons ở đúng Course, rồi tạo tiêu đề, nội dung và bảng hoạt động.", "Open Courses, choose Lessons on the correct Course, then create the title, content, and activity table."),
      boundary: L("Không nói bài học được tạo trực tiếp trong Class; Class chỉ tham chiếu Course.", "Do not claim lessons are created directly inside a Class; a Class references a Course."),
    },
  });
  setLesson(course, "academic-lesson-vs-academy-lesson", {
    title: L("Phân biệt bài học Course và bài học Academy", "Distinguish Course lessons from Academy lessons", "区分课程课时与 Academy 课时", "แยกบทเรียน Course กับ Academy", "Bedakan pelajaran Course dan Academy", "Bezakan pelajaran Course dan Academy"),
    practicePath: "/admin/courses",
    content: {
      scope: L("Bài học vận hành cho học viên được quản lý dưới Course; Academy lesson là nội dung đào tạo nội bộ cho các role.", "Operational student lessons are managed under a Course; Academy lessons are internal role-training content."),
      actions: L("Từ Courses mở action Lessons để xem nội dung dạy; dùng academy.moovpark.com chỉ để học nội dung đào tạo nội bộ.", "From Courses, open the Lessons action for teaching content; use academy.moovpark.com only for internal training."),
      boundary: L("Không mô tả operational Lesson là con trực tiếp của ClassEntity; Class tham chiếu Course.", "Do not describe an operational Lesson as a direct child of ClassEntity; a Class references a Course."),
    },
  });
  setLesson(course, "academic-lesson-order", {
    title: L("Xem, sửa và xoá bài học của Khoá học", "View, edit, and delete Course lessons", "查看、编辑和删除课程课时", "ดู แก้ไข และลบบทเรียนของคอร์ส", "Lihat, edit, dan hapus pelajaran Kursus", "Lihat, edit dan padam pelajaran Kursus"),
    practicePath: "/admin/courses",
    content: {
      scope: L("Danh sách Lessons hiện có View, Edit và Delete; form hỗ trợ nội dung, bảng hoạt động và file đính kèm.", "The Lessons list currently provides View, Edit, and Delete; its form supports content, activity tables, and attachments."),
      actions: L("Mở đúng Course, xem chi tiết bài, sửa dữ liệu hoặc xoá sau khi đọc hộp xác nhận.", "Open the correct Course, view lesson detail, edit its data, or delete only after reading the confirmation."),
      boundary: L("UI hiện không có nút kéo/thả, lên/xuống hay API reorder; không hướng dẫn sắp thứ tự bài học.", "The current UI has no drag/drop, move up/down, or reorder API; do not teach lesson ordering."),
    },
  });

  // These implemented ACADEMIC routes were absent from the old course. Keep
  // them together in one additional video so the role stays below 10 videos.
  const operationsTitle = L(
    "Học viên, điểm danh, đánh giá, chứng chỉ và thông báo",
    "Students, attendance, reviews, certificates, and notifications",
    "学员、考勤、评价、证书与通知",
    "นักเรียน การเข้าเรียน รีวิว ใบรับรอง และการแจ้งเตือน",
    "Siswa, kehadiran, ulasan, sertifikat, dan notifikasi",
    "Pelajar, kehadiran, ulasan, sijil dan notifikasi",
  );
  const practiceLabel = course.chapters[0].lessons[0].practiceLabel;
  const lesson = (slug, title, route, scope, actions, boundary) => ({
    slug,
    title,
    content: verifiedContent(title, route, scope, actions, boundary),
    practicePath: route,
    practiceLabel,
    durationSec: 120,
  });
  course.chapters.push({
    slug: "academic-student-operations",
    title: operationsTitle,
    lessons: [
      lesson(
        "academic-student-records",
        L("Quản lý hồ sơ học viên", "Manage student records", "管理学员档案", "จัดการข้อมูลนักเรียน", "Kelola data siswa", "Urus rekod pelajar"),
        "/admin/students",
        L("ACADEMIC được route vào Students và không nằm trong nhóm view-only của module này.", "ACADEMIC is routed to Students and is not in that module's view-only matrix."),
        L("Tìm kiếm, tạo, sửa, đổi trạng thái và import hồ sơ bằng các control đang hiển thị.", "Search, create, edit, change status, and import records through the visible controls."),
        L("Nút Assign hàng loạt hiện chưa nối action; không quay thao tác xếp lớp bằng nút đó.", "The bulk Assign button is not wired; do not record a class-assignment flow through it."),
      ),
      lesson(
        "academic-attendance-reports",
        L("Đọc và xuất báo cáo điểm danh", "Read and export attendance reports", "查看并导出考勤报告", "อ่านและส่งออกรายงานการเข้าเรียน", "Baca dan ekspor laporan kehadiran", "Baca dan eksport laporan kehadiran"),
        "/admin/attendance",
        L("Attendance là báo cáo bốn tab: tổng quan, học viên, lớp và giáo viên.", "Attendance is a four-tab report: summary, students, Classes, and teachers."),
        L("Lọc khoảng ngày/lớp, đọc KPI và cảnh báo, rồi xuất Excel hoặc PDF khi cần.", "Filter by date range/Class, read KPIs and alerts, then export Excel or PDF when needed."),
        L("Đây là màn báo cáo; việc ghi điểm danh từng buổi nằm ở teacher flow.", "This is a reporting screen; per-session attendance entry belongs to the teacher flow."),
      ),
      lesson(
        "academic-reviews",
        L("Đọc đánh giá theo giáo viên, lớp và buổi học", "Read reviews by teacher, Class, and session", "按教师、班级和课次查看评价", "อ่านรีวิวตามครู คลาส และ session", "Baca ulasan berdasarkan guru, Kelas, dan sesi", "Baca ulasan mengikut guru, Kelas dan sesi"),
        "/admin/reviews",
        L("Reviews hiển thị điểm trung bình, tổng lượt đánh giá và danh sách review cho TEACHER, CLASS hoặc SESSION.", "Reviews shows the average rating, review count, and review list for TEACHER, CLASS, or SESSION targets."),
        L("Chọn bộ lọc All, Teacher, Class hoặc Session; đọc số sao, đối tượng, học viên/phụ huynh, nhận xét và ngày tạo.", "Choose All, Teacher, Class, or Session; read the stars, target, student/parent, comment, and creation date."),
        L("Màn hiện chỉ đọc và lọc; không có action trả lời, xoá, ẩn hay duyệt review.", "The current screen is read-and-filter only; it has no reply, delete, hide, or moderation action."),
      ),
      lesson(
        "academic-certificates",
        L("Quản lý chứng chỉ và mẫu chứng chỉ", "Manage certificates and certificate templates", "管理证书与证书模板", "จัดการใบรับรองและเทมเพลต", "Kelola sertifikat dan templat", "Urus sijil dan templat sijil"),
        "/admin/certificates",
        L("Certificates có tab chứng chỉ đã cấp và tab templates; tính năng còn chịu plan gate.", "Certificates has issued-certificate and template tabs; the feature is also plan-gated."),
        L("Cấp chứng chỉ, xem PDF/ảnh, tạo hoặc sửa template và xoá qua hộp xác nhận khi quyền/gói cho phép.", "Issue certificates, view PDF/images, create or edit templates, and delete through confirmation when permission and plan allow."),
        L("Không hứa nút tạo khi quota hoặc allowCertificates đang chặn.", "Do not promise creation controls when quota or allowCertificates blocks them."),
      ),
      lesson(
        "academic-notifications",
        L("Gửi và tra cứu thông báo", "Send and review notifications", "发送并查看通知", "ส่งและตรวจสอบการแจ้งเตือน", "Kirim dan tinjau notifikasi", "Hantar dan semak notifikasi"),
        "/admin/notifications",
        L("Notifications cho ACADEMIC xem lịch sử và gửi tới parent hoặc teacher; tính năng chịu plan gate.", "Notifications lets ACADEMIC review history and send to parents or teachers; the feature is plan-gated."),
        L("Chọn audience/target, nhập tiêu đề và nội dung, kiểm link nếu có rồi gửi.", "Choose audience/target, enter title and body, verify any link, then send."),
        L("Không dạy Recruitment cho ACADEMIC: menu và allow-list frontend không mở route này, đồng thời backend RECRUITMENT_ROUTES cũng loại ACADEMIC.", "Do not teach Recruitment to ACADEMIC: the frontend menu and allow-list do not expose it, and backend RECRUITMENT_ROUTES also excludes ACADEMIC."),
      ),
    ],
    quiz: {
      questions: [
        question(L("ACADEMIC có quyền mở Students không?", "Can ACADEMIC open Students?"), L("Có", "Yes"), L("Không", "No"), L("Chỉ HR", "HR only"), L("Chỉ Gate Scanner", "Gate Scanner only"), EXPLAIN),
        question(L("Attendance admin dùng để làm gì?", "What is admin Attendance for?"), L("Đọc báo cáo và xuất dữ liệu", "Read reports and export data"), L("Ghi điểm danh từng buổi như Teacher", "Enter per-session attendance like Teacher"), L("Thu học phí", "Collect tuition"), L("Tạo lead", "Create leads"), EXPLAIN),
        question(L("Reviews cho ACADEMIC làm gì?", "What does Reviews let ACADEMIC do?"), L("Đọc và lọc review theo Teacher, Class hoặc Session", "Read and filter reviews by Teacher, Class, or Session"), L("Trả lời hoặc xoá review", "Reply to or delete reviews"), L("Tạo lead", "Create a lead"), L("Duyệt bảng lương", "Approve payroll"), EXPLAIN),
        question(L("Certificates có thể bị chặn bởi gì?", "What can block Certificates?"), L("Plan/quota allowCertificates", "Plan/quota allowCertificates"), L("Lead stage", "Lead stage"), L("MoovPass scan", "MoovPass scan"), L("Chat status", "Chat status"), EXPLAIN),
        question(L("Notifications gửi tới audience nào?", "Which audiences can Notifications target?"), L("Parent hoặc teacher", "Parent or teacher"), L("Chỉ accountant", "Accountant only"), L("Chỉ gate", "Gate only"), L("Chỉ system admin", "System admin only"), EXPLAIN),
        question(L("Có nên dạy ACADEMIC dùng Recruitment lúc này không?", "Should ACADEMIC be taught Recruitment now?"), L("Không, backend đang chặn role này", "No, the backend currently blocks this role"), L("Có, vì menu có là đủ", "Yes, menu presence is enough"), L("Có, qua Gate Scanner", "Yes, through Gate Scanner"), L("Có, qua Subscription", "Yes, through Subscription"), EXPLAIN),
      ],
    },
  });
}

function correctSales(course) {
  course.chapters[2].title = L(
    "Phễu lead, chăm sóc và chốt WON",
    "Lead pipeline, follow-up, and WON conversion",
    "线索漏斗、跟进与 WON 转化",
    "Pipeline lead การติดตาม และการปิด WON",
    "Pipeline lead, tindak lanjut, dan konversi WON",
    "Pipeline lead, susulan dan penukaran WON",
  );
  course.chapters[3].title = L("KPI cá nhân, lead được giao và SLA", "Personal KPIs, assigned leads, and SLA", "个人 KPI、已分配线索与 SLA", "KPI ส่วนตัว lead ที่ได้รับมอบหมาย และ SLA", "KPI pribadi, lead yang ditugaskan, dan SLA", "KPI peribadi, lead ditugaskan dan SLA");
  setLesson(course, "sales-menu-boundaries", {
    title: L("Phạm vi màn hình thật của Sales", "Real Sales screen scope", "销售的真实页面范围", "ขอบเขตหน้าจอจริงของ Sales", "Cakupan layar Sales yang nyata", "Skop skrin Sales sebenar"),
    practicePath: "/admin/students",
    content: {
      scope: L("Sales có Students, Inbox, Registrations, Classes và Schedules trên admin; đồng thời có Center Workspace cho Dashboard, Inbox hội thoại, Pipeline, Follow-ups, Catalog và Profile.", "Sales has Students, Inbox, Registrations, Classes, and Schedules in admin, plus Center Workspace for Dashboard, conversation Inbox, Pipeline, Follow-ups, Catalog, and Profile."),
      actions: L("Tạo hoặc sửa hồ sơ học viên trên Students, xử lý lead ở center app, tạo registration khi chốt và dùng Classes/Schedules để tra cứu phương án tư vấn.", "Create or edit student profiles on Students, work leads in the center app, create a registration after closing, and use Classes/Schedules for consultation lookup."),
      boundary: L("Classes và Schedules là view-only với Sales; Sales không có Programs, Courses, Invoices, Payroll hoặc các trang quản trị owner.", "Classes and Schedules are view-only for Sales; Sales has no Programs, Courses, Invoices, Payroll, or owner administration pages."),
    },
  });
  setLesson(course, "sales-daily-rhythm", {
    title: L("Nhịp xử lý lead trong ngày", "Daily lead-handling rhythm", "每日线索处理节奏", "จังหวะการจัดการ lead รายวัน", "Ritme penanganan lead harian", "Rentak pengendalian lead harian"),
    practicePath: "/admin/inbox",
    content: {
      scope: L("Sales dùng Admin Inbox để phân loại nguồn vào, sau đó dùng Dashboard cá nhân, Center Inbox, Pipeline và Follow-ups trên center.moovpark.com.", "Sales uses Admin Inbox to triage intake, then the personal Dashboard, Center Inbox, Pipeline, and Follow-ups on center.moovpark.com."),
      actions: L("Đầu ca xử lý follow-up quá hạn, lead mới và hội thoại chưa đọc; sau mỗi liên hệ ghi activity, cập nhật stage và đặt next follow-up.", "At shift start, handle overdue follow-ups, new leads, and unread conversations; after each contact, log activity, update stage, and set the next follow-up."),
      boundary: L("Sales chỉ theo dõi KPI/target cá nhân; không mở Workload, Leaderboard hoặc Targets của owner.", "Sales only tracks personal KPIs/targets; it does not open owner-only Workload, Leaderboard, or Targets."),
    },
  });
  setLesson(course, "consultation-to-lead", {
    title: L("Tạo lead từ thông tin Consultation", "Create a lead from Consultation details", "根据咨询信息创建线索", "สร้าง lead จากข้อมูล Consultation", "Buat lead dari detail Consultation", "Cipta lead daripada butiran Consultation"),
    practicePath: "/admin/consultations",
    content: {
      scope: L("Consultations cho đọc thông tin liên hệ, nội dung/ghi chú và stage; Pipeline có form Create Lead với tên phụ huynh, điện thoại, tên trẻ, source, expected value và note.", "Consultations exposes contact details, content/notes, and stage; Pipeline has a Create Lead form for parent name, phone, child name, source, expected value, and note."),
      actions: L("Đọc Consultation, sang Pipeline tạo lead thủ công với đúng source và thông tin liên hệ, rồi đặt follow-up; sau khi xử lý thì cập nhật stage Consultation.", "Read the Consultation, create a manual lead in Pipeline with the correct source/contact details, set a follow-up, then update the Consultation stage after handling it."),
      boundary: L("Source hiện không có nút liên kết Consultation với lead đã tồn tại; không quay thao tác link tự động.", "The current source has no action that links a Consultation to an existing lead; do not record an automatic-link flow."),
    },
  });
  setLesson(course, "registration-payment-handoff", {
    title: L("Tạo Registration và bàn giao bước thanh toán", "Create a Registration and hand off payment", "创建报名并移交付款步骤", "สร้าง Registration และส่งต่องานชำระเงิน", "Buat Registration dan serahkan pembayaran", "Cipta Registration dan serahkan pembayaran"),
    practicePath: "/admin/registrations",
    content: {
      scope: L("Form tạo Registration hiện có Học viên, Lớp và Ghi chú. SALES được tạo đơn nhưng backend chặn các action settlement.", "The Registration create form currently has Student, Class, and Note. SALES may create the request, but backend blocks settlement actions."),
      actions: L("Chọn đúng học viên và lớp, ghi note cần thiết rồi tạo đơn; bàn giao mã đơn và chứng từ cho Reception/role được phép xác nhận.", "Choose the correct student and Class, add the needed note, create the request, then hand off its ID and proof to Reception or another role allowed to settle it."),
      boundary: L("SALES không confirm payment, tạo payment link, huỷ đơn đã confirmed hoặc tự gọi API settlement.", "SALES cannot confirm payment, create a payment link, cancel a confirmed registration, or call settlement APIs directly."),
    },
  });
  setLesson(course, "center-dashboard-sales", {
    title: L("Đọc Dashboard cá nhân của Sales", "Read the personal Sales Dashboard", "查看销售个人仪表板", "อ่าน Dashboard ส่วนตัวของ Sales", "Baca Dashboard pribadi Sales", "Baca Dashboard peribadi Sales"),
    practicePath: "https://center.moovpark.com/dashboard",
    content: {
      scope: L("Dashboard của staff hiển thị KPI, tiến độ target và tín hiệu công việc của chính người đang đăng nhập.", "The staff Dashboard shows the signed-in person's KPIs, target progress, and work signals."),
      actions: L("Đọc lead cần xử lý, activity, conversion, response time và target cá nhân, rồi mở Pipeline hoặc Follow-ups để làm việc.", "Read actionable leads, activity, conversion, response time, and personal targets, then continue in Pipeline or Follow-ups."),
      boundary: L("Số liệu toàn đội, Workload và drill-down từng staff chỉ dành cho owner; video Sales không quay các phần đó.", "Team metrics, Workload, and per-staff drill-down are owner-only; the Sales video must not record them."),
    },
  });
  const centerInboxTitle = L(
    "Trao đổi trong Center Inbox",
    "Communicate in Center Inbox",
    "在中心 Inbox 中沟通",
    "สื่อสารใน Center Inbox",
    "Berkomunikasi di Center Inbox",
    "Berkomunikasi dalam Center Inbox",
  );
  course.chapters[2].lessons.splice(1, 0, {
    slug: "center-inbox-sales",
    title: centerInboxTitle,
    content: verifiedContent(
      centerInboxTitle,
      "https://center.moovpark.com/inbox",
      L(
        "Center Inbox hiển thị hội thoại phụ huynh và phòng ban của người đang đăng nhập. Sales không có hàng đợi Nhà trường dành riêng cho Reception/owner.",
        "Center Inbox shows the signed-in user's parent conversations and department rooms. Sales does not get the School Desk queue reserved for Reception/owners.",
      ),
      L(
        "Mở hội thoại cần xử lý, đọc lịch sử trước khi trả lời và chuyển sang Lead detail/Pipeline khi nội dung cần cập nhật stage, activity hoặc follow-up.",
        "Open the relevant conversation, read its history before replying, and move to Lead detail/Pipeline when the work requires a stage, activity, or follow-up update.",
      ),
      L(
        "Tin nhắn không thay thế activity log và follow-up của lead; Sales vẫn phải cập nhật hồ sơ lead ở đúng màn.",
        "Messages do not replace a lead's activity log and follow-up; Sales must still update the lead on the correct screen.",
      ),
    ),
    practicePath: "https://center.moovpark.com/inbox",
    practiceLabel: course.chapters[0].lessons[0].practiceLabel,
    durationSec: 120,
  });
  setLesson(course, "parent-profile-catalog-templates", {
    title: L("Hồ sơ phụ huynh, catalog và dùng template", "Parent profile, catalog, and template use", "家长档案、目录与模板使用", "โปรไฟล์ผู้ปกครอง catalog และการใช้ template", "Profil orang tua, katalog, dan penggunaan template", "Profil ibu bapa, katalog dan penggunaan template"),
    practicePath: "https://center.moovpark.com/catalog",
    content: {
      scope: L("Sales xem Parent profile trong Lead detail, tra lớp ở Catalog và chèn template đang active khi ghi activity/chat.", "Sales sees Parent profile in Lead detail, looks up Classes in Catalog, and inserts active templates while logging activity or chatting."),
      actions: L("Mở lead để đọc hồ sơ 360, dùng Catalog kiểm lớp/lịch/còn chỗ, rồi chọn template có sẵn khi cần.", "Open a lead for the 360 profile, use Catalog to check Class schedule/capacity, and pick an existing template when needed."),
      boundary: L("Trang /templates dùng tạo và sửa template là owner-only; Sales chỉ dùng template đã được xuất bản.", "The /templates management page is owner-only; Sales can only use templates already made available."),
    },
  });
  const convertTitle = L(
    "Chốt WON và sinh Registration PENDING",
    "Close WON and create a PENDING Registration",
    "关闭 WON 并创建 PENDING 报名",
    "ปิด WON และสร้าง Registration PENDING",
    "Tutup WON dan buat Registration PENDING",
    "Tutup WON dan cipta Registration PENDING",
  );
  course.chapters[2].lessons.push({
    slug: "sales-convert-won-registration",
    title: convertTitle,
    content: verifiedContent(
      convertTitle,
      "https://center.moovpark.com/pipeline",
      L(
        "Trên Lead detail, UI chỉ cho hoàn tất WON khi lead có học viên thật — đã liên kết hoặc tạo mới với tên học viên và email phụ huynh — đồng thời chọn một lớp còn mở.",
        "On Lead detail, the UI completes WON only when the lead has a real student—already linked or newly created with student name and parent email—and an open Class is selected.",
      ),
      L(
        "Mở đúng lead, chọn WON, kiểm expected value, hoàn thiện thông tin học viên/phụ huynh, chọn lớp còn mở và xác nhận; sau đó bàn giao Registration PENDING cho role được phép xử lý thanh toán.",
        "Open the correct lead, choose WON, verify expected value, complete student/parent details, select an open Class, and confirm; then hand the PENDING Registration to a role allowed to settle payment.",
      ),
      L(
        "Expected value là doanh thu kỳ vọng, không phải tiền đã thu. SALES không Approve, Confirm Payment, tạo payment link hoặc tự hoàn tất settlement của Registration vừa sinh.",
        "Expected value is expected revenue, not collected money. SALES cannot Approve, Confirm Payment, create a payment link, or settle the generated Registration.",
      ),
    ),
    practicePath: "https://center.moovpark.com/pipeline",
    practiceLabel: course.chapters[0].lessons[0].practiceLabel,
    durationSec: 120,
  });
  setLesson(course, "targets-metrics", {
    title: L("Đọc chỉ tiêu và KPI cá nhân trên Dashboard", "Read personal targets and KPIs on Dashboard", "在仪表板查看个人目标与 KPI", "อ่านเป้าหมายและ KPI ส่วนตัวบน Dashboard", "Baca target dan KPI pribadi di Dashboard", "Baca sasaran dan KPI peribadi di Dashboard"),
    practicePath: "https://center.moovpark.com/dashboard",
    content: {
      scope: L("Dashboard của staff hiển thị KPI cá nhân và các target áp cho người đang đăng nhập.", "The staff Dashboard shows personal KPIs and targets resolved for the signed-in staff member."),
      actions: L("Đọc revenue kỳ vọng, conversion, activity, response time và thanh tiến độ target của chính mình.", "Read expected revenue, conversion, activity, response time, and personal target progress."),
      boundary: L("Sales không đặt target tại /targets; route đó chuyển staff về Dashboard vì chỉ owner được quản lý target.", "Sales does not set targets at /targets; that owner-only route redirects staff to Dashboard."),
    },
  });
  setLesson(course, "leaderboard-role-sales", {
    title: L("Tự theo dõi kết quả cá nhân, không mở Leaderboard", "Track personal results without opening Leaderboard", "跟踪个人结果而非打开排行榜", "ติดตามผลงานส่วนตัวโดยไม่เปิด Leaderboard", "Pantau hasil pribadi tanpa membuka Leaderboard", "Pantau hasil peribadi tanpa membuka Leaderboard"),
    practicePath: "https://center.moovpark.com/dashboard",
    content: {
      scope: L("Sales có Dashboard KPI của mình. Leaderboard và trang chi tiết từng staff chỉ hiển thị cho owner.", "Sales has a personal KPI Dashboard. Leaderboard and per-staff drill-down pages are owner-only."),
      actions: L("Dùng KPI cá nhân và Follow-ups để tự kiểm tra chất lượng xử lý lead.", "Use personal KPIs and Follow-ups to review lead-handling quality."),
      boundary: L("Không hướng dẫn Sales vào /leaderboard hoặc xem số liệu của đồng nghiệp.", "Do not instruct Sales to open /leaderboard or view colleagues' metrics."),
    },
  });
  setLesson(course, "workload-and-rebalance", {
    title: L("Làm việc với lead được giao", "Work with assigned leads", "处理分配给自己的线索", "ทำงานกับ lead ที่ได้รับมอบหมาย", "Kerjakan lead yang ditugaskan", "Urus lead yang ditugaskan"),
    practicePath: "https://center.moovpark.com/pipeline",
    content: {
      scope: L("Sales thấy lead của mình và có thể claim lead chưa gán. Việc gán lại hàng loạt nằm ở /workload cho owner.", "Sales sees owned leads and may claim an unassigned lead. Bulk reassignment lives on owner-only /workload."),
      actions: L("Mở Pipeline, nhận lead chưa gán nếu phù hợp, rồi cập nhật stage, activity và follow-up của lead mình phụ trách.", "Open Pipeline, claim a suitable unassigned lead, then maintain stage, activity, and follow-up for owned leads."),
      boundary: L("Sales không chuyển lead giữa các nhân viên và không dùng màn cân tải.", "Sales cannot rebalance leads between staff and does not use the workload screen."),
    },
  });
  setLesson(course, "sla-meta-lead-ads", {
    title: L("Nhận biết nguồn lead và SLA phản hồi", "Recognize lead sources and response SLA", "识别线索来源与响应 SLA", "รู้แหล่งที่มา lead และ SLA การตอบกลับ", "Kenali sumber lead dan SLA respons", "Kenal pasti sumber lead dan SLA respons"),
    practicePath: "https://center.moovpark.com/pipeline",
    content: {
      scope: L("Sales đọc source trên lead và dùng response time/lead quá hạn để ưu tiên follow-up.", "Sales reads the lead source and uses response-time and overdue signals to prioritize follow-up."),
      actions: L("Mở lead mới, kiểm source, liên hệ sớm, ghi contact activity và đặt next follow-up.", "Open a new lead, check its source, contact promptly, log a contact activity, and set the next follow-up."),
      boundary: L("Webhook token, Meta connection, SLA setting và intake configuration nằm trên /targets cho owner; Sales không cấu hình chúng.", "Webhook tokens, Meta connections, SLA settings, and intake configuration are on owner-only /targets; Sales does not configure them."),
    },
  });
}

function correctAccountant(course) {
  course.title = L(
    "Quản trị hóa đơn, VAT và bảng lương",
    "Invoice, VAT, and payroll operations",
    "发票、VAT 与工资管理",
    "การจัดการ invoice, VAT และ payroll",
    "Operasi invoice, VAT, dan payroll",
    "Operasi invois, VAT dan payroll",
  );
  course.summary = L(
    "Tra cứu hóa đơn, xử lý VAT và chuẩn bị bảng lương đúng phạm vi kế toán.",
    "Review invoices, handle VAT details, and prepare payroll within accountant scope.",
    "在会计权限内查看发票、处理 VAT 并准备工资单。",
    "ตรวจ invoice จัดการ VAT และเตรียม payroll ภายในขอบเขตบัญชี",
    "Tinjau invoice, tangani VAT, dan siapkan payroll dalam cakupan akuntan.",
    "Semak invois, urus VAT dan sediakan payroll dalam skop akauntan.",
  );
  course.description = L(
    "Khoá này dành cho ACCOUNTANT: root tra cứu invoice toàn cây, chuẩn bị, duyệt và đánh dấu đã chi bảng lương; ACCOUNTANT chi nhánh có PREPARE_BRANCH_PAYROLL gửi đề xuất lương lên root. Accountant không tự mua/nâng gói.",
    "This ACCOUNTANT course covers tree-wide invoice review plus preparing, approving, and marking root payroll paid; a branch ACCOUNTANT with PREPARE_BRANCH_PAYROLL submits branch proposals to the root. Accountants do not buy or upgrade plans.",
    "本课程面向 ACCOUNTANT：根节点会计查看整棵租户树的发票，并准备、审批和标记总工资单已支付；获得 PREPARE_BRANCH_PAYROLL 的分支会计向根节点提交工资建议。会计不能购买或升级套餐。",
    "คอร์ส ACCOUNTANT ครอบคลุมการดู invoice ทั้งโครงสร้าง รวมถึงเตรียม อนุมัติ และทำเครื่องหมายว่า payroll ที่ root จ่ายแล้ว ส่วน ACCOUNTANT สาขาที่ได้รับ PREPARE_BRANCH_PAYROLL จะส่งข้อเสนอไปยัง root โดยไม่ซื้อหรืออัปเกรดแพ็กเกจ",
    "Kursus ACCOUNTANT mencakup peninjauan invoice seluruh pohon serta menyiapkan, menyetujui, dan menandai payroll root dibayar; ACCOUNTANT cabang dengan PREPARE_BRANCH_PAYROLL mengirim proposal ke root. Akuntan tidak membeli atau upgrade paket.",
    "Kursus ACCOUNTANT merangkumi semakan invois seluruh pokok serta menyediakan, meluluskan dan menandakan payroll root telah dibayar; ACCOUNTANT cawangan dengan PREPARE_BRANCH_PAYROLL menghantar cadangan kepada root. Akauntan tidak membeli atau menaik taraf pelan.",
  );
  course.chapters[1].title = L(
    "Lịch sử mua gói và hóa đơn VAT",
    "Subscription purchase history and VAT invoices",
    "订阅购买历史与 VAT 发票",
    "ประวัติการซื้อ subscription และ invoice VAT",
    "Riwayat pembelian subscription dan invoice VAT",
    "Sejarah pembelian subscription dan invois VAT",
  );
  const invoiceBoundary = L("ACCOUNTANT chỉ cập nhật trạng thái xuất HĐ VAT từ PENDING sang ISSUED sau khi đã xuất thật; không xác nhận thanh toán, ghi note hoặc sửa dữ liệu nguồn.", "ACCOUNTANT only changes the VAT e-invoice state from PENDING to ISSUED after actual issuance; it cannot confirm payment, add notes, or edit source data.");
  setLesson(course, "tuition-invoice-source", {
    title: L("Tra cứu invoice học phí từ Registration", "Look up tuition invoices from registrations", "查询报名产生的学费发票", "ค้นหา invoice ค่าเรียนจาก Registration", "Cari invoice biaya sekolah dari registrasi", "Cari invoice yuran daripada pendaftaran"),
    practicePath: "/admin/invoices",
    content: {
      scope: L("Invoice nguồn REGISTRATION hiển thị học viên, lớp, số tiền, trạng thái và thời điểm xác nhận.", "REGISTRATION invoices show the student, Class, amount, status, and confirmation time."),
      actions: L("Lọc source Registration, mở yêu cầu VAT, đối chiếu pháp nhân và bấm Đánh dấu đã xuất sau khi nhà cung cấp HĐĐT phát hành thành công.", "Filter Registration, open the VAT request, verify legal-entity details, and mark it issued only after the e-invoice provider succeeds."),
      boundary: invoiceBoundary,
    },
  });
  setLesson(course, "moovpass-payment-proof", {
    title: L("Tra cứu invoice MoovPass top-up", "Look up MoovPass top-up invoices", "查询 MoovPass 充值发票", "ค้นหา invoice MoovPass top-up", "Cari invoice top-up MoovPass", "Cari invoice tambah nilai MoovPass"),
    practicePath: "/admin/invoices",
    content: {
      scope: L("Invoice nguồn MOOVPASS_TOPUP hiển thị mã key, học viên, số tiền và trạng thái liên quan.", "MOOVPASS_TOPUP invoices show the key code, student, amount, and related status."),
      actions: L("Lọc đúng source, dùng mã nguồn/mã key để đối chiếu, kiểm thông tin VAT và đánh dấu đã xuất khi chứng từ điện tử đã phát hành.", "Filter the correct source, reconcile by source/key code, verify VAT details, and mark issued once the electronic document has been released."),
      boundary: invoiceBoundary,
    },
  });
  setLesson(course, "zone-invoice-scope", {
    title: L("Lọc invoice theo nguồn, VAT và thời gian", "Filter invoices by source, VAT, and date", "按来源、VAT 与日期筛选发票", "กรอง invoice ตาม source, VAT และวันที่", "Filter invoice berdasarkan sumber, VAT, dan tanggal", "Tapis invoice mengikut sumber, VAT dan tarikh"),
    practicePath: "/admin/invoices",
    content: {
      scope: L("Bộ lọc thật gồm source type, chỉ invoice yêu cầu VAT, from date và to date.", "The implemented filters are source type, VAT-requested only, from date, and to date."),
      actions: L("Đặt bộ lọc, Refresh, mở detail và Clear dates khi cần quay lại toàn kỳ.", "Set filters, Refresh, open detail, and Clear dates when returning to the full period."),
      boundary: L("UI hiện không có bộ lọc chi nhánh/khu hoặc bank account trên trang Invoices; không quay các control đó.", "The current Invoices page has no branch/zone or bank-account filter; do not record those controls."),
    },
  });
  setLesson(course, "subscription-approval-handoff", {
    title: L("Giới hạn quyền trên Subscription", "Subscription permission boundary", "订阅权限边界", "ขอบเขตสิทธิ์ Subscription", "Batas izin Subscription", "Sempadan kebenaran Subscription"),
    practicePath: "/admin/subscription",
    content: {
      scope: L("ACCOUNTANT được mở Subscription nhưng UI chỉ render Purchase History và phần yêu cầu/cập nhật thông tin VAT.", "ACCOUNTANT can open Subscription, but the UI renders only Purchase History and VAT request/update controls."),
      actions: L("Tra đúng order, đọc trạng thái và chứng từ; chỉ mở Request/Update Invoice khi cần bổ sung thông tin VAT.", "Find the correct order, read its status and documents, and open Request/Update Invoice only when VAT details need updating."),
      boundary: L("ACCOUNTANT không thấy pricing, top-up, upgrade hoặc checkout và không được khởi tạo thanh toán gói. Việc mua/nâng gói thuộc CENTER thường có quyền quản lý subscription.", "ACCOUNTANT does not see pricing, top-up, upgrade, or checkout and cannot initiate plan payment. Buying/upgrading belongs to a regular CENTER account allowed to manage subscription."),
    },
  });
  setLesson(course, "subscription-history", {
    title: L("Tra cứu lịch sử mua gói", "Review subscription purchase history", "查看订阅购买历史", "ตรวจประวัติการซื้อ subscription", "Tinjau riwayat pembelian subscription", "Semak sejarah pembelian subscription"),
    practicePath: "/admin/subscription",
    content: {
      scope: L("Với ACCOUNTANT, trang Subscription chỉ hiển thị Purchase History của tenant và trạng thái e-invoice liên quan.", "For ACCOUNTANT, Subscription displays only the tenant's Purchase History and related e-invoice status."),
      actions: L("Tìm đúng order theo thời gian/trạng thái, đọc số tiền và trạng thái thanh toán hoặc hóa đơn điện tử trước khi đối soát.", "Find the correct order by date/status and read its amount, payment status, and e-invoice status before reconciliation."),
      boundary: L("Không hướng dẫn ACCOUNTANT xem pricing hoặc gói hiện tại vì nhánh UI của role này không render các phần đó.", "Do not teach ACCOUNTANT to review pricing or the current plan because this role's UI branch does not render those sections."),
    },
  });
  setLesson(course, "vat-request-in-app", {
    title: L("Yêu cầu hoặc cập nhật thông tin VAT cho đơn mua gói", "Request or update VAT details for a subscription order", "为订阅订单申请或更新 VAT 信息", "ขอหรืออัปเดตข้อมูล VAT สำหรับคำสั่งซื้อแพ็กเกจ", "Minta atau perbarui detail VAT untuk pesanan langganan", "Minta atau kemas kini butiran VAT untuk pesanan langganan"),
    practicePath: "/admin/subscription",
    content: {
      scope: L("Purchase History có action Request/Update Invoice và form Company Name, Tax Code, Invoice Email, Address; trang hiển thị trạng thái e-invoice.", "Purchase History has a Request/Update Invoice action and a form for Company Name, Tax Code, Invoice Email, and Address; it also shows e-invoice status."),
      actions: L("Chọn đúng order, mở Request/Update Invoice, nhập và kiểm bốn trường pháp nhân rồi gửi; đọc badge trạng thái sau khi lưu.", "Choose the correct order, open Request/Update Invoice, enter and verify the four legal-entity fields, submit, and read the status badge afterward."),
      boundary: L("Accountant chỉnh thông tin ngay trong modal khi order còn cho phép; source không bắt chuyển owner cập nhật trước.", "Accountant edits the details directly in the modal while the order allows it; source does not require an owner to update them first."),
    },
  });

  const payrollTitle = L(
    "Chuẩn bị bảng lương tại root",
    "Prepare payroll at the root",
    "在根节点准备工资单",
    "เตรียม payroll ที่ root",
    "Siapkan payroll di root",
    "Sediakan payroll di root",
  );
  const practiceLabel = course.chapters[0].lessons[0].practiceLabel;
  const payrollLesson = (slug, title, route, scope, actions, boundary) => ({
    slug,
    title,
    content: verifiedContent(title, route, scope, actions, boundary),
    practicePath: route,
    practiceLabel,
    durationSec: 120,
  });
  course.chapters.push({
    slug: "accountant-root-payroll",
    title: payrollTitle,
    lessons: [
      payrollLesson(
        "accountant-payroll-scope",
        L("Điều kiện mở Payroll", "Payroll access conditions", "工资功能访问条件", "เงื่อนไขการเปิด Payroll", "Syarat akses Payroll", "Syarat akses Payroll"),
        "/admin/payroll",
        L("Payroll chỉ mở cho root owner hoặc ACCOUNTANT có isRootNode=true. Accountant ở chi nhánh bị chuyển về Invoices.", "Payroll is available only to a root owner or an ACCOUNTANT with isRootNode=true. A branch accountant is redirected to Invoices."),
        L("Đăng nhập Admin Web bằng ACCOUNTANT root, kiểm mục Payroll xuất hiện trong Finance rồi xác nhận đúng tenant trước khi thao tác.", "Sign in to Admin Web as a root ACCOUNTANT, confirm Payroll is visible under Finance, and verify the tenant before acting."),
        L("Role ACCOUNTANT không tự chứng minh quyền Payroll; điều kiện root được kiểm lại ở cả frontend và backend.", "The ACCOUNTANT role alone does not prove Payroll access; root scope is checked by both frontend and backend."),
      ),
      payrollLesson(
        "accountant-set-compensation",
        L("Thiết lập mức lương hiệu lực", "Set effective compensation", "设置生效薪酬", "ตั้งค่าค่าตอบแทนที่มีผล", "Atur kompensasi efektif", "Tetapkan pampasan berkuat kuasa"),
        "/admin/payroll",
        L("Tab Compensation hiển thị mức lương cơ bản hiện hành và ngày hiệu lực của staff trong danh bạ hỗ trợ.", "The Compensation tab shows current base compensation and effective dates for staff in the supported directory."),
        L("Chọn đúng nhân viên, nhập base amount, ngày hiệu lực/note nếu cần và lưu; mở lại danh sách để kiểm kết quả.", "Choose the correct staff member, enter the base amount and optional effective date/note, save, then recheck the list."),
        L("Không tự tạo hồ sơ nhân sự ngoài danh bạ Payroll và không dùng Compensation để ghi phụ cấp một lần; các khoản theo kỳ nằm trong kỳ lương DRAFT.", "Do not invent staff outside the Payroll directory or use Compensation for one-off allowances; period-specific items belong in a DRAFT payroll period."),
      ),
      payrollLesson(
        "accountant-generate-and-adjust-payroll",
        L("Tạo kỳ lương và điều chỉnh dòng lương", "Generate a payroll period and adjust items", "生成工资周期并调整项目", "สร้างงวด payroll และปรับรายการ", "Buat periode payroll dan sesuaikan item", "Jana tempoh payroll dan laras item"),
        "/admin/payroll",
        L("ACCOUNTANT root được tạo kỳ theo tháng, xem gross/deduction/net, thêm ALLOWANCE, COMMISSION, BONUS, DEDUCTION hoặc ADJUSTMENT khi kỳ còn DRAFT và tải payslip.", "A root ACCOUNTANT can generate a monthly period, review gross/deduction/net totals, add ALLOWANCE, COMMISSION, BONUS, DEDUCTION, or ADJUSTMENT while it is DRAFT, and download payslips."),
        L("Chọn tháng, tạo kỳ, kiểm từng staff và tổng tiền; thêm đúng loại/số tiền/nhãn/note, rồi tải payslip để rà lại trước khi khoá.", "Choose the month, generate the period, check each staff row and totals, add the correct type/amount/label/note, then download payslips for review before locking."),
        L("BASE được sinh từ Compensation và không nhập tay. DEDUCTION nhập số dương trên form; UI/backend xử lý thành khoản trừ.", "BASE comes from Compensation and is not entered manually. Enter DEDUCTION as a positive number; the UI/backend applies it as a deduction."),
      ),
      payrollLesson(
        "accountant-branch-payroll-preparation",
        L("Gửi đề xuất lương từ chi nhánh", "Submit branch payroll proposals", "提交分支工资建议", "ส่งข้อเสนอ payroll จากสาขา", "Kirim proposal payroll cabang", "Hantar cadangan payroll cawangan"),
        "/admin/payroll-prepare",
        L("ACCOUNTANT ở chi nhánh chỉ thấy Payroll Preparation khi root đã cấp PREPARE_BRANCH_PAYROLL; phạm vi nhân sự và lịch sử đề xuất chỉ thuộc chi nhánh hiện tại.", "A branch ACCOUNTANT sees Payroll Preparation only after the root grants PREPARE_BRANCH_PAYROLL; staff and proposal history remain scoped to the current branch."),
        L("Chọn staff, tháng, loại khoản và số tiền rồi gửi đề xuất; theo dõi trạng thái PENDING, APPROVED hoặc REJECTED trước khi đối soát với root.", "Choose the staff member, month, item type, and amount, submit the proposal, then track PENDING, APPROVED, or REJECTED before reconciling with the root."),
        L("Chi nhánh không đề xuất BASE, không mở bảng lương tổng và không Lock, Approve hoặc Mark Paid; ACCOUNTANT root tiếp nhận đề xuất và xử lý kỳ lương tổng.", "A branch cannot propose BASE, open consolidated payroll, or Lock, Approve, or Mark Paid; the root ACCOUNTANT receives proposals and completes the consolidated payroll."),
      ),
      payrollLesson(
        "accountant-lock-and-handoff-payroll",
        L("Khoá, duyệt và đánh dấu đã chi", "Lock, approve, and mark payroll paid", "锁定、审批并标记工资已支付", "ล็อก อนุมัติ และทำเครื่องหมายว่าจ่ายแล้ว", "Kunci, setujui, dan tandai payroll dibayar", "Kunci, luluskan dan tandakan payroll dibayar"),
        "/admin/payroll",
        L("ACCOUNTANT root được Lock kỳ DRAFT, Approve kỳ LOCKED và Mark Paid kỳ APPROVED sau khi đối soát.", "A root ACCOUNTANT may Lock a DRAFT period, Approve a LOCKED period, and Mark Paid after it reaches APPROVED."),
        L("Kiểm gross/deduction/net và payslip, Lock kỳ, kiểm lại lần cuối, Approve rồi chỉ Mark Paid sau khi giao dịch chi lương đã hoàn tất.", "Verify gross/deduction/net and payslips, Lock the period, perform a final review, Approve it, and Mark Paid only after payroll payment completes."),
        L("Các bước phải đi đúng thứ tự DRAFT → LOCKED → APPROVED → PAID; không đánh dấu đã chi trước khi tiền thực tế được chuyển.", "Follow DRAFT → LOCKED → APPROVED → PAID in order; never mark paid before funds are actually transferred."),
      ),
    ],
    quiz: {
      questions: [
        question(L("ACCOUNTANT nào được mở Payroll?", "Which ACCOUNTANT can open Payroll?"), L("ACCOUNTANT ở root", "A root-level ACCOUNTANT"), L("Mọi ACCOUNTANT chi nhánh", "Every branch ACCOUNTANT"), L("SYSTEM_ACCOUNTANT", "SYSTEM_ACCOUNTANT"), L("GATE_SCANNER", "GATE_SCANNER"), EXPLAIN),
        question(L("Compensation dùng để thiết lập gì?", "What does Compensation set?"), L("Mức lương cơ bản và ngày hiệu lực", "Base compensation and effective date"), L("Trạng thái lead", "Lead status"), L("Giá gói cước", "Plan price"), L("Lịch học", "Class schedule"), EXPLAIN),
        question(L("Khoản nào không được nhập tay trong kỳ lương?", "Which payroll item is not entered manually?"), L("BASE", "BASE"), L("ALLOWANCE", "ALLOWANCE"), L("BONUS", "BONUS"), L("DEDUCTION", "DEDUCTION"), EXPLAIN),
        question(L("Khi kỳ còn DRAFT, ACCOUNTANT root có thể làm gì?", "What can a root ACCOUNTANT do while a period is DRAFT?"), L("Thêm dòng điều chỉnh và tải payslip", "Add payroll items and download payslips"), L("Đánh dấu đã chi", "Mark it paid"), L("Mở Sales Pipeline", "Open Sales Pipeline"), L("Nâng gói subscription", "Upgrade the subscription"), EXPLAIN),
        question(L("ACCOUNTANT root kết thúc luồng kỳ lương ở bước nào?", "Where does the root ACCOUNTANT payroll workflow end?"), L("Mark Paid sau khi đã chi thực tế", "Mark Paid after funds are actually transferred"), L("Lock", "Lock"), L("Approve khi kỳ còn DRAFT", "Approve while still DRAFT"), L("Xoá kỳ", "Delete the period"), EXPLAIN),
        question(L("Ai được Approve và Mark Paid bảng lương tổng?", "Who may Approve and Mark Paid consolidated payroll?"), L("Root owner hoặc ACCOUNTANT root", "The root owner or root ACCOUNTANT"), L("ACCOUNTANT chi nhánh", "A branch ACCOUNTANT"), L("RECEPTION", "RECEPTION"), L("ACADEMIC", "ACADEMIC"), EXPLAIN),
        question(L("ACCOUNTANT chi nhánh cần gì để mở Payroll Preparation?", "What does a branch ACCOUNTANT need to open Payroll Preparation?"), L("Capability PREPARE_BRANCH_PAYROLL từ root", "The PREPARE_BRANCH_PAYROLL capability from the root"), L("Quyền Approve", "Approve permission"), L("Gói subscription mới", "A new subscription plan"), L("Role SYSTEM_ACCOUNTANT", "The SYSTEM_ACCOUNTANT role"), EXPLAIN),
      ],
    },
  });
}

function correctHr(course) {
  course.summary = L(
    "HR quản lý tin tuyển dụng, ứng viên, phỏng vấn, Hire và nhân sự nội bộ trên Recruitment và Staff.",
    "HR manages job posts, candidates, interviews, Hire, and internal personnel through Recruitment and Staff.",
    "HR 通过招聘与员工模块管理招聘信息、候选人、面试、录用和内部人员。",
    "HR จัดการประกาศงาน ผู้สมัคร การสัมภาษณ์ การ Hire และบุคลากรภายในผ่าน Recruitment และ Staff",
    "HR mengelola lowongan, kandidat, wawancara, Hire, dan personel internal melalui Recruitment dan Staff.",
    "HR mengurus iklan kerja, calon, temu duga, Hire dan kakitangan dalaman melalui Recruitment dan Staff.",
  );
  course.description = L(
    "Khoá này dành cho HR: tạo, sửa, publish và close job post; xử lý Kanban ứng viên; xếp lịch phỏng vấn; export danh sách; Hire đúng job category; đồng thời quản lý nhân sự trên Staff. HR không có Students, Classes, Sales Pipeline, Invoices hoặc Payroll.",
    "This HR course covers creating, editing, publishing, and closing job posts; processing candidate Kanban; scheduling interviews; exporting candidates; hiring through the correct job category; and managing personnel in Staff. HR has no Students, Classes, Sales Pipeline, Invoices, or Payroll.",
    "本 HR 课程涵盖职位发布、候选人看板、面试安排、名单导出、按职位类别录用，以及在员工模块管理人员。HR 无权访问学员、班级、销售管道、发票或薪资。",
    "คอร์ส HR นี้ครอบคลุมการสร้าง แก้ไข publish และ close ประกาศงาน จัดการ Kanban ผู้สมัคร นัดสัมภาษณ์ export รายชื่อ Hire ตาม job category และจัดการบุคลากรใน Staff โดย HR ไม่มี Students, Classes, Sales Pipeline, Invoices หรือ Payroll",
    "Kursus HR ini mencakup pembuatan, pengeditan, publish dan close lowongan; Kanban kandidat; jadwal wawancara; export; Hire sesuai job category; serta pengelolaan personel di Staff. HR tidak memiliki Students, Classes, Sales Pipeline, Invoices, atau Payroll.",
    "Kursus HR ini merangkumi penciptaan, suntingan, publish dan close iklan kerja; Kanban calon; jadual temu duga; export; Hire mengikut job category; serta pengurusan kakitangan dalam Staff. HR tidak mempunyai Students, Classes, Sales Pipeline, Invoices atau Payroll.",
  );
  course.chapters[0].title = L(
    "Đăng tin tuyển dụng và kênh Talent",
    "Job posts and Talent channel",
    "职位发布与 Talent 渠道",
    "ประกาศงานและช่องทาง Talent",
    "Lowongan dan kanal Talent",
    "Iklan kerja dan saluran Talent",
  );
  course.chapters[1].title = L(
    "Hồ sơ ứng viên, phỏng vấn và Hire",
    "Candidates, interviews, and Hire",
    "候选人、面试与录用",
    "ผู้สมัคร การสัมภาษณ์ และ Hire",
    "Kandidat, wawancara, dan Hire",
    "Calon, temu duga dan Hire",
  );
  setLesson(course, "hr-menu-only-recruitment", {
    title: L("HR sử dụng Recruitment và Staff", "HR uses Recruitment and Staff", "HR 使用招聘与员工模块", "HR ใช้ Recruitment และ Staff", "HR menggunakan Recruitment dan Staff", "HR menggunakan Recruitment dan Staff"),
    practicePath: "/admin/recruitment",
    content: {
      scope: L("Allow-list và menu của HR mở /admin/recruitment, các trang chi tiết job/application/interview và /admin/staff.", "The HR allow-list and menu expose /admin/recruitment, its job/application/interview detail pages, and /admin/staff."),
      actions: L("Quản lý job post, Kanban ứng viên, lịch phỏng vấn và Hire trong Recruitment; quản lý nhân sự nội bộ trong Staff.", "Manage job posts, applicant Kanban, interviews, and Hire in Recruitment; manage internal personnel in Staff."),
      boundary: L("HR không có Students, Classes, Sales Pipeline, Invoices hoặc Payroll.", "HR has no Students, Classes, Sales Pipeline, Invoices, or Payroll."),
    },
  });
  setLesson(course, "candidate-status-kanban", {
    title: L("Kanban ứng viên và stage thật", "Applicant Kanban and real stages", "候选人看板与真实阶段", "Kanban ผู้สมัครและ stage จริง", "Kanban kandidat dan stage nyata", "Kanban calon dan stage sebenar"),
    practicePath: "/admin/recruitment",
    content: {
      scope: L("Stage hiện có: NEW, SCREENING, INTERVIEW, OFFER, HIRED và REJECTED.", "Implemented stages are NEW, SCREENING, INTERVIEW, OFFER, HIRED, and REJECTED."),
      actions: L("Mở một job post, chuyển stage đơn lẻ hoặc hàng loạt; HIRED chỉ đi qua action Hire vì có side effect tạo hồ sơ/tài khoản.", "Open a job post and move a single or bulk stage; HIRED is only reached through Hire because it creates records/accounts."),
      boundary: L("Không dùng stage lưu trữ hoặc đạt chung chung nếu UI không có; dùng đúng sáu giá trị đang triển khai.", "Do not teach archive or generic pass stages that the UI does not have; use the six implemented values."),
    },
  });
  setLesson(course, "interview-notes", {
    title: L("Xếp lịch và mở phòng phỏng vấn", "Schedule and host an interview", "安排并主持面试", "กำหนดเวลาและเปิดห้องสัมภาษณ์", "Jadwalkan dan host wawancara", "Jadualkan dan hos temu duga"),
    practicePath: "/admin/recruitment",
    content: {
      scope: L("Kanban có action Interview; modal nhận thời điểm, thời lượng và note. Interview đã tạo có nút Join mở trang host video.", "The Kanban has an Interview action; its modal accepts date/time, duration, and note. A scheduled interview has a Join action that opens the video host page."),
      actions: L("Chọn ứng viên, đặt lịch/thời lượng/note, lưu, rồi dùng Join ở đúng interview để mở phòng khi tới giờ.", "Choose the applicant, set the schedule/duration/note, save, then use Join on the correct interview to open the room at the scheduled time."),
      boundary: L("Note này thuộc lần xếp lịch; không nói có form đánh giá sau phỏng vấn riêng nếu UI chưa có.", "This note belongs to scheduling; do not claim a separate post-interview evaluation form when the UI does not have one."),
    },
  });
  setLesson(course, "hire-to-staff-teacher", {
    title: L("Hire ứng viên thành giáo viên hoặc nhân viên", "Hire a candidate as a teacher or staff member", "将候选人录用为教师或员工", "Hire ผู้สมัครเป็นครูหรือพนักงาน", "Hire kandidat sebagai guru atau staf", "Hire calon sebagai guru atau kakitangan"),
    practicePath: "/admin/recruitment",
    content: {
      scope: L("Action Hire có thể tạo mới hoặc dùng lại account, tạo Teacher/Staff theo job category và chuyển application sang HIRED.", "Hire can create or reuse an account, create the Teacher/Staff record from the job category, and move the application to HIRED."),
      actions: L("Kiểm job category, bấm Hire; chỉ chọn Staff role khi category cần account nhưng chưa có default role.", "Check the job category and press Hire; choose a Staff role only when an account is needed and the category has no default role."),
      boundary: L("Tài khoản HR không được chọn ACCOUNTANT khi Hire; category không cần system account sẽ được tuyển mà không tạo tài khoản.", "An HR account cannot select ACCOUNTANT during Hire; a category that needs no system account is hired without creating one."),
    },
  });

  const staffTitle = L(
    "Quản lý nhân sự trên Staff",
    "Staff management",
    "员工管理",
    "การจัดการพนักงาน",
    "Manajemen staf",
    "Pengurusan kakitangan",
  );
  const staffScope = L(
    "Màn Staff hiển thị nhân sự nội bộ với tên, email, điện thoại, role, category, branch và trạng thái active.",
    "Staff lists internal personnel with name, email, phone, role, category, branch, and active status.",
  );
  const staffActions = L(
    "HR có thể tìm kiếm, lọc, tạo và sửa Staff; category quyết định có cần system account hay không. Nếu cần account thì email và role là bắt buộc; trạng thái active dùng để vô hiệu hoá hoặc kích hoạt lại nhân sự.",
    "HR can search, filter, create, and edit Staff. Category determines whether a system account is needed; email and role are required when it is. Active status disables or re-enables a staff member.",
  );
  const staffBoundary = L(
    "Staff chỉ dành cho nhân sự nội bộ; không dùng màn này để tạo học viên, phụ huynh hoặc sales lead và không xoá dữ liệu nhân sự chỉ vì họ tạm nghỉ.",
    "Staff is for internal personnel only; do not create students, parents, or sales leads here, and do not delete personnel data merely because someone temporarily leaves.",
  );
  course.chapters.push({
    slug: "hr-staff-management",
    title: staffTitle,
    lessons: [{
      slug: "hr-staff-management-source",
      title: staffTitle,
      content: verifiedContent(staffTitle, "/admin/staff", staffScope, staffActions, staffBoundary),
      practicePath: "/admin/staff",
      practiceLabel: course.chapters[0].lessons[0].practiceLabel,
      durationSec: 420,
    }],
    quiz: {
      questions: [
        question(L("HR có thể làm gì trên Staff?", "What can HR do in Staff?"), L("Xem, lọc, tạo, sửa và đổi trạng thái active của nhân sự", "View, filter, create, edit, and change personnel active status"), L("Tạo học viên", "Create students"), L("Xác nhận học phí", "Confirm tuition"), L("Quản lý Payroll", "Manage Payroll"), EXPLAIN),
        question(L("Category trong Staff dùng để làm gì?", "What is Staff category used for?"), L("Xác định chức danh và có cần system account hay không", "Define the position and whether a system account is needed"), L("Tạo hoá đơn học phí", "Create tuition invoices"), L("Xác nhận thanh toán", "Confirm payments"), L("Tạo sales lead", "Create sales leads"), EXPLAIN),
        question(L("Category cần system account thì trường nào bắt buộc?", "Which fields are required when a category needs a system account?"), L("Email và role", "Email and role"), L("Mã học viên", "Student code"), L("Invoice", "Invoice"), L("Course", "Course"), EXPLAIN),
        question(L("HR nên làm gì khi nhân sự tạm dừng hoặc nghỉ việc?", "What should HR do when staff pauses or leaves?"), L("Vô hiệu hoá hoặc kích hoạt lại trạng thái Staff", "Disable or re-enable the Staff status"), L("Xoá database", "Delete the database"), L("Tạo invoice", "Create an invoice"), L("Chuyển thành student", "Convert to a student"), EXPLAIN),
        question(L("Staff không dùng để tạo dữ liệu nào?", "What should Staff not be used to create?"), L("Học viên, phụ huynh hoặc sales lead", "Students, parents, or sales leads"), L("Nhân sự nội bộ", "Internal personnel"), L("Staff có category", "Staff with a category"), L("Staff không cần account", "Staff who do not need an account"), EXPLAIN),
      ],
    },
  });
}

function correctQuizzes(course, role) {
  if (role === "reception") {
    course.chapters[0].quiz.questions = [
      question(L("Reception có những màn chính nào?", "Which main screens does Reception have?"), L("Dashboard, MoovPass, Students, Classes, Schedules, Registrations và Inbox", "Dashboard, MoovPass, Students, Classes, Schedules, Registrations, and Inbox"), L("Programs, Courses và Payroll", "Programs, Courses, and Payroll"), L("Invoices và Subscription", "Invoices and Subscription"), L("Recruitment và Certificates", "Recruitment and Certificates"), EXPLAIN),
      question(L("Reception được sửa Classes hoặc Schedules không?", "May Reception edit Classes or Schedules?"), L("Không, hai module này view-only", "No, both modules are view-only"), L("Có toàn quyền", "Yes, full access"), L("Chỉ khi có MoovPass", "Only with MoovPass"), L("Chỉ khi là Sales", "Only as Sales"), EXPLAIN),
      question(L("Đầu ca nên kiểm các nguồn yêu cầu ở đâu?", "Where should intake sources be checked at shift start?"), L("Ba tab trong Inbox", "The three Inbox tabs"), L("Payroll", "Payroll"), L("Academy authoring", "Academy authoring"), L("Subscription", "Subscription"), EXPLAIN),
      question(L("Consultation có nút gửi reply trực tiếp không?", "Does Consultation have a direct reply action?"), L("Không", "No"), L("Có", "Yes"), L("Chỉ trên desktop", "Only on desktop"), L("Chỉ sau khi confirm payment", "Only after payment confirmation"), EXPLAIN),
      question(L("Khi chuyển việc ngoài quyền, Reception nên gửi gì?", "What should Reception include when escalating?"), L("Mã bản ghi, người liên quan, vấn đề và trạng thái hiện tại", "Record ID, person, issue, and current status"), L("Mật khẩu tài khoản", "Account password"), L("Một URL tự đoán", "A guessed URL"), L("Dữ liệu của tenant khác", "Another tenant's data"), EXPLAIN),
      question(L("Inbox có tự tạo task handoff hoặc note mới dùng chung không?", "Does Inbox automatically create a shared handoff task or new note?"), L("Không, chỉ dùng dữ liệu và status/stage đang có", "No, use the existing data and status/stage"), L("Có task tự động", "Yes, an automatic task"), L("Có bảng Payroll", "Yes, a Payroll board"), L("Có ticket Jira", "Yes, a Jira ticket"), EXPLAIN),
    ];
    course.chapters[1].quiz.questions = [
      question(L("Khi cần tìm một học viên đã có, Reception nên làm gì trước?", "What should Reception do first for an existing student?"), L("Tìm trên Students và mở đúng hồ sơ", "Search Students and open the correct profile"), L("Tạo hồ sơ mới ngay", "Create a new profile immediately"), L("Dùng tài khoản phụ huynh", "Use the parent's account"), L("Mở Invoices", "Open Invoices"), EXPLAIN),
      question(L("Students hiện hỗ trợ thao tác nào?", "Which action does Students currently support?"), L("Sửa hồ sơ và đổi trạng thái", "Edit the profile and change status"), L("Chuyển lớp hàng loạt bằng nút Assign", "Bulk-transfer classes with Assign"), L("Xác nhận thanh toán", "Confirm payment"), L("Cấp chứng chỉ", "Issue certificates"), EXPLAIN),
      question(L("Nút Assign hàng loạt trên Students hiện có dùng để quay quy trình xếp lớp không?", "Can the bulk Assign control currently be used to record a class-assignment workflow?"), L("Không, control chưa nối hành động", "No, the control is not wired"), L("Có, đã hoạt động đầy đủ", "Yes, it is fully implemented"), L("Chỉ với HR", "Only for HR"), L("Chỉ với Gate Scanner", "Only for Gate Scanner"), EXPLAIN),
      question(L("Import học viên phải dùng control nào?", "Which control should be used for student import?"), L("Import hiển thị trên trang Students", "The visible Import action on Students"), L("Upload vào Lessons", "Upload into Lessons"), L("Nhắn trong Inbox", "Send it in Inbox"), L("Dùng Subscription", "Use Subscription"), EXPLAIN),
      question(L("Sau khi import, cách kiểm tra an toàn là gì?", "What is the safe check after import?"), L("Tìm lại hồ sơ trên Students", "Search for the record again on Students"), L("Tạo bản thứ hai để so sánh", "Create a second record to compare"), L("Mở Leaderboard", "Open Leaderboard"), L("Quét MoovPass", "Scan a MoovPass"), EXPLAIN),
      question(L("Khi việc xếp/chuyển lớp không có action đã triển khai trên Students, Reception nên làm gì?", "What should Reception do when Students has no implemented class-transfer action?"), L("Dùng luồng registration/class đang có hoặc chuyển đúng bộ phận", "Use an implemented registration/class flow or escalate to the right role"), L("Mô phỏng một nút không tồn tại", "Pretend a nonexistent button exists"), L("Sửa trực tiếp database", "Edit the database directly"), L("Tạo học viên trùng", "Create a duplicate student"), EXPLAIN),
    ];
    course.chapters[4].quiz.questions = [
      question(L("Admin Inbox gộp những nguồn nào?", "Which sources are grouped in Admin Inbox?"), L("Consultations, Guest Orders và Event Registrations", "Consultations, Guest Orders, and Event Registrations"), L("Invoices, Payroll và Certificates", "Invoices, Payroll, and Certificates"), L("Programs, Courses và Lessons", "Programs, Courses, and Lessons"), L("Schedule, Attendance và Reports", "Schedule, Attendance, and Reports"), EXPLAIN),
      question(L("Consultations cho Reception xem gì?", "What does Consultations show Reception?"), L("Thông tin liên hệ, ghi chú và stage", "Contact details, notes, and stage"), L("Khung chat gửi tin", "A message composer"), L("Bảng lương", "Payroll"), L("Teacher workload", "Teacher workload"), EXPLAIN),
      question(L("Reception có gửi reply trực tiếp từ Consultation không?", "Can Reception send a direct reply from Consultation?"), L("Không, màn hiện không có composer hay send action", "No, the screen has no composer or send action"), L("Có, bằng nút Reply", "Yes, with Reply"), L("Có, bằng HybeLive", "Yes, with HybeLive"), L("Có, bằng Invoice detail", "Yes, with Invoice detail"), EXPLAIN),
      question(L("Sau khi xử lý Consultation, action phù hợp là gì?", "What is the appropriate action after handling a Consultation?"), L("Cập nhật stage đang hiển thị", "Update the visible stage"), L("Tạo Course", "Create a Course"), L("Đổi role thành SALES", "Change the role to SALES"), L("Xoá phụ huynh", "Delete the parent"), EXPLAIN),
      question(L("Quyền mở Guest Orders có tự biến Reception thành SALES không?", "Does Guest Orders access turn Reception into SALES?"), L("Không", "No"), L("Có", "Yes"), L("Chỉ khi order được confirm", "Only after an order is confirmed"), L("Chỉ trong ca sáng", "Only on morning shifts"), EXPLAIN),
      question(L("Reception nên dùng action nào trên Guest Orders/Event Registrations?", "Which actions should Reception use on Guest Orders/Event Registrations?"), L("Chỉ các action xác nhận, huỷ, duyệt hoặc từ chối đang hiển thị", "Only the visible confirm, cancel, approve, or reject actions"), L("Cân lại lead của đồng nghiệp", "Rebalance colleagues' leads"), L("Đặt target đội Sales", "Set team Sales targets"), L("Sửa webhook Meta", "Edit Meta webhooks"), EXPLAIN),
    ];
    course.chapters[2].quiz.questions = [
      question(L("Form tạo Registration hiện có những trường chính nào?", "Which main fields are in the Registration create form?"), L("Học viên, Lớp và Ghi chú", "Student, Class, and Note"), L("Ưu đãi, ngày bắt đầu và gói", "Promotion, start date, and package"), L("VAT và mã số thuế", "VAT and tax code"), L("Teacher workload", "Teacher workload"), EXPLAIN),
      question(L("Học viên chưa có hồ sơ thì Reception làm gì?", "What does Reception do when the student has no profile?"), L("Tạo trên Students trước rồi quay lại Registration", "Create it on Students first, then return to Registration"), L("Tạo ngay trong modal Registration", "Create it inside the Registration modal"), L("Dùng Invoice detail", "Use Invoice detail"), L("Dùng Scan History", "Use Scan History"), EXPLAIN),
      question(L("Xác nhận thanh toán thủ công cần gì?", "What is required for manual payment confirmation?"), L("Tài khoản nhận tiền và chứng từ thanh toán", "Receiving bank account and payment proof"), L("Chỉ một ghi chú", "Only a note"), L("Chỉ email phụ huynh", "Only the parent's email"), L("Không cần dữ liệu", "No data"), EXPLAIN),
      question(L("Xác nhận thành công tạo ra điều gì?", "What does successful confirmation create?"), L("Invoice/doanh thu và MoovPass theo giao dịch", "Invoice/revenue and MoovPass through the transaction"), L("Job post", "A job post"), L("Lead target", "A lead target"), L("Report template", "A report template"), EXPLAIN),
      question(L("Thiếu chứng từ thì kết quả nào đúng?", "What happens when proof is missing?"), L("Không hoàn tất xác nhận", "Confirmation does not complete"), L("Vẫn cấp MoovPass", "MoovPass is still issued"), L("Vẫn tạo Certificate", "A Certificate is still created"), L("Tự chuyển sang Sales", "It changes to Sales"), EXPLAIN),
      question(L("Reception có được confirm registration payment không?", "May Reception confirm a registration payment?"), L("Có, bằng action và dữ liệu bắt buộc trên Registrations", "Yes, with the Registrations action and required data"), L("Không bao giờ", "Never"), L("Chỉ qua Invoices", "Only through Invoices"), L("Chỉ qua Recruitment", "Only through Recruitment"), EXPLAIN),
    ];
    course.chapters[5].quiz.questions = [
      question(L("Reception có route /admin/invoices không?", "Does Reception have the /admin/invoices route?"), L("Không", "No"), L("Có", "Yes"), L("Chỉ khi có VAT", "Only with VAT"), L("Chỉ khi dùng center app", "Only in the center app"), EXPLAIN),
      question(L("Role staff nào trong nhóm này được route vào Subscription?", "Which staff role here is routed to Subscription?"), L("ACCOUNTANT", "ACCOUNTANT"), L("RECEPTION", "RECEPTION"), L("SALES", "SALES"), L("GATE_SCANNER", "GATE_SCANNER"), EXPLAIN),
      question(L("Reception có màn Certificates hoặc Attendance report đầy đủ không?", "Does Reception have Certificates or the full Attendance report?"), L("Không", "No"), L("Có cả hai", "Yes, both"), L("Chỉ Certificates", "Certificates only"), L("Chỉ khi dùng QR", "Only when using QR"), EXPLAIN),
      question(L("Reception có thể tra lịch/lớp bằng cách nào?", "How can Reception check Class/Schedule data?"), L("Mở Classes và Schedules ở chế độ view-only", "Open Classes and Schedules in view-only mode"), L("Tự sửa Schedule", "Edit the Schedule"), L("Tạo Course", "Create a Course"), L("Mở Payroll", "Open Payroll"), EXPLAIN),
      question(L("Dữ liệu nào nên kèm theo khi chuyển case?", "Which data should accompany an escalated case?"), L("Mã bản ghi và ngữ cảnh đang hiển thị", "The record ID and visible context"), L("Mật khẩu user", "The user's password"), L("Dữ liệu tenant khác", "Another tenant's data"), L("Một chức năng tự tưởng tượng", "An imagined feature"), EXPLAIN),
      question(L("Sau khi báo người phụ trách, Reception kiểm lại gì?", "What should Reception recheck after escalation?"), L("Stage/status của bản ghi nguồn", "The source record's stage/status"), L("Leaderboard", "Leaderboard"), L("Teacher payroll", "Teacher payroll"), L("Program quota", "Program quota"), EXPLAIN),
    ];
  }
  if (role === "academic") {
    course.chapters[0].quiz.questions = [
      question(L("Quan hệ nội dung đúng trong source là gì?", "What content relationship exists in source?"), L("Program chứa Course; Class tham chiếu Course; Lesson được quản lý dưới Course", "Program contains Course; Class references Course; Lesson is managed under Course"), L("Lesson nằm trực tiếp dưới Class", "Lesson sits directly under Class"), L("Class chứa Program", "Class contains Program"), L("Teacher chứa Course", "Teacher contains Course"), EXPLAIN),
      question(L("Route quản lý bài học được mở từ đâu?", "Where is lesson management opened from?"), L("Dòng Course tại /admin/courses", "The Course row at /admin/courses"), L("Invoice detail", "Invoice detail"), L("Recruitment Kanban", "Recruitment Kanban"), L("Sales Pipeline", "Sales Pipeline"), EXPLAIN),
      question(L("ACADEMIC có dùng Registrations để xác nhận thanh toán không?", "Does ACADEMIC use Registrations to confirm payment?"), L("Không, đó không phải luồng ACADEMIC được dạy", "No, that is not an ACADEMIC workflow"), L("Có, luôn luôn", "Yes, always"), L("Chỉ khi có VAT", "Only for VAT"), L("Chỉ trên staff app", "Only in staff app"), EXPLAIN),
      question(L("ACADEMIC có được dạy Recruitment theo source hiện tại không?", "Should ACADEMIC be taught Recruitment in the current source?"), L("Không, frontend không mở route và backend cũng chặn ACADEMIC", "No, the frontend does not expose it and the backend also blocks ACADEMIC"), L("Có vì gõ URL trực tiếp được", "Yes, by typing the URL directly"), L("Có nếu dùng Center Inbox", "Yes, through Center Inbox"), L("Có nếu là Trial", "Yes, on Trial"), EXPLAIN),
      question(L("Khi thao tác học thuật, phải kiểm tra ngữ cảnh nào?", "Which context must be checked for academic operations?"), L("Đúng Program, Course, Class hoặc branch liên quan", "The correct related Program, Course, Class, or branch"), L("Tài khoản của đồng nghiệp", "A colleague's account"), L("Webhook Sales", "Sales webhook"), L("Invoice subscription", "Subscription invoice"), EXPLAIN),
      question(L("Điều nào không nên mô tả trong video?", "What should not be described in the video?"), L("Control hoặc quan hệ không tồn tại trong UI/API", "A control or relationship absent from UI/API"), L("Route thật", "A real route"), L("Nút đang hiển thị", "A visible button"), L("Guard quyền thật", "A real permission guard"), EXPLAIN),
    ];
    course.chapters[3].quiz.questions = [
      question(L("Teacher Assignments thực sự gán giáo viên vào đâu?", "What does Teacher Assignments actually assign a teacher to?"), L("Pool của branch/zone hiện tại", "The current branch/zone pool"), L("Một Class cụ thể", "A specific Class"), L("Một Invoice", "An Invoice"), L("Một lead", "A lead"), EXPLAIN),
      question(L("Giáo viên phụ trách Class được chọn ở đâu?", "Where is the teacher for a Class selected?"), L("Form tạo/sửa Class", "The Class create/edit form"), L("Teacher Assignments mà không cần Class", "Teacher Assignments without a Class"), L("Subscription", "Subscription"), L("Inbox", "Inbox"), EXPLAIN),
      question(L("Kiểm tra trùng lịch nằm ở luồng nào?", "Which workflow checks scheduling conflicts?"), L("Form Schedule và backend khi lưu", "The Schedule form and backend on save"), L("Khi assign vào zone", "When assigning to a zone"), L("Khi import Student", "When importing Students"), L("Khi tạo Certificate", "When creating a Certificate"), EXPLAIN),
      question(L("Teacher Assignments hiện hiển thị số liệu nào?", "What does Teacher Assignments currently show?"), L("Tổng pool, số đã gán và trạng thái từng giáo viên", "Pool total, assigned count, and each teacher's state"), L("Tổng giờ dạy và số Class mỗi giáo viên", "Teaching hours and Classes per teacher"), L("Lương giáo viên", "Teacher payroll"), L("Điểm KPI Sales", "Sales KPIs"), EXPLAIN),
      question(L("Có dashboard workload giáo viên theo giờ dạy trong source hiện tại không?", "Is there a teacher workload dashboard by teaching hours in current source?"), L("Không", "No"), L("Có tại Teacher Assignments", "Yes, at Teacher Assignments"), L("Có tại Invoices", "Yes, at Invoices"), L("Có tại Recruitment", "Yes, at Recruitment"), EXPLAIN),
      question(L("Trước khi xếp Schedule, Academic nên kiểm gì?", "What should Academic check before saving a Schedule?"), L("Đúng Class, thời gian, giáo viên và cảnh báo conflict", "The Class, time, teacher, and conflict warnings"), L("Sales target", "Sales target"), L("VAT request", "VAT request"), L("Guest Order status", "Guest Order status"), EXPLAIN),
    ];
    course.chapters[4].quiz.questions = [
      question(L("Lesson vận hành thuộc entity nào?", "Which entity owns operational Lessons?"), L("Course", "Course"), L("Class trực tiếp", "Class directly"), L("Staff", "Staff"), L("Invoice", "Invoice"), EXPLAIN),
      question(L("Danh sách Lessons hiện có action nào?", "Which actions does the Lessons list currently provide?"), L("View, Edit và Delete", "View, Edit, and Delete"), L("Drag/drop reorder", "Drag/drop reorder"), L("Move up/down", "Move up/down"), L("Assign Sales", "Assign Sales"), EXPLAIN),
      question(L("Có UI/API sắp lại thứ tự Lesson trong source hiện tại không?", "Does current source have a Lesson reorder UI/API?"), L("Không", "No"), L("Có drag/drop", "Yes, drag/drop"), L("Có nút Move Up", "Yes, Move Up"), L("Có trong Schedule", "Yes, in Schedule"), EXPLAIN),
      question(L("Form Lesson hỗ trợ nội dung nào?", "What does the Lesson form support?"), L("Nội dung, bảng hoạt động và file đính kèm", "Content, activity tables, and attachments"), L("Invoice checkout", "Invoice checkout"), L("Lead rebalance", "Lead rebalance"), L("Interview scheduling", "Interview scheduling"), EXPLAIN),
      question(L("Muốn mở Lessons của Course, Academic làm gì?", "How does Academic open a Course's Lessons?"), L("Chọn action Lessons trên đúng dòng Course", "Choose Lessons on the correct Course row"), L("Mở Class attendance", "Open Class attendance"), L("Mở Teacher profile", "Open Teacher profile"), L("Mở Inbox", "Open Inbox"), EXPLAIN),
      question(L("Khi xoá Lesson cần làm gì?", "What should be done before deleting a Lesson?"), L("Đọc xác nhận và chắc chắn đúng Course/Lesson", "Read the confirmation and verify the Course/Lesson"), L("Xoá thử rồi hoàn tác", "Delete first and undo"), L("Đổi role", "Change role"), L("Tạo Invoice", "Create an Invoice"), EXPLAIN),
    ];
  }
  if (role === "hr") {
    course.chapters[1].quiz.questions = [
      question(L("Các stage ứng viên đã triển khai là gì?", "Which applicant stages are implemented?"), L("NEW, SCREENING, INTERVIEW, OFFER, HIRED, REJECTED", "NEW, SCREENING, INTERVIEW, OFFER, HIRED, REJECTED"), L("DRAFT, PASS, ARCHIVED", "DRAFT, PASS, ARCHIVED"), L("PAID, UNPAID", "PAID, UNPAID"), L("OPEN, CLOSED", "OPEN, CLOSED"), EXPLAIN),
      question(L("Ứng viên được chuyển sang HIRED bằng cách nào?", "How is an applicant moved to HIRED?"), L("Dùng action Hire", "Use the Hire action"), L("Kéo thẻ trực tiếp sang HIRED", "Drag directly to HIRED"), L("Sửa database", "Edit the database"), L("Xác nhận Invoice", "Confirm an Invoice"), EXPLAIN),
      question(L("Hire có thể làm gì với account?", "What can Hire do with an account?"), L("Tạo mới hoặc dùng lại account theo job category", "Create or reuse an account based on job category"), L("Luôn bắt HR bàn giao cho Owner tạo", "Always require HR to hand off account creation to Owner"), L("Luôn tạo ACCOUNTANT", "Always create ACCOUNTANT"), L("Không bao giờ tạo account", "Never create an account"), EXPLAIN),
      question(L("HR có được chọn ACCOUNTANT trong Hire không?", "May HR select ACCOUNTANT during Hire?"), L("Không", "No"), L("Có", "Yes"), L("Chỉ với Teacher", "Only for Teacher"), L("Chỉ khi Trial", "Only on Trial"), EXPLAIN),
      question(L("Category không cần system account được xử lý thế nào?", "How is a category that needs no system account handled?"), L("Hire mà không tạo account", "Hire without creating an account"), L("Bắt buộc tạo Staff account", "Always create a Staff account"), L("Chuyển sang Sales", "Move to Sales"), L("Tạo Subscription", "Create a Subscription"), EXPLAIN),
      question(L("Modal xếp phỏng vấn nhận dữ liệu nào?", "Which data does the interview scheduling modal accept?"), L("Thời điểm, thời lượng và note", "Date/time, duration, and note"), L("Invoice và VAT", "Invoice and VAT"), L("Class và Course", "Class and Course"), L("Sales target", "Sales target"), EXPLAIN),
    ];
  }
  if (role === "sales") {
    course.chapters[2].quiz.questions[5] = question(
      L("Center Inbox của Sales dùng cho việc gì?", "What is Sales Center Inbox used for?"),
      L("Đọc và trả lời hội thoại; cập nhật stage/activity/follow-up ở hồ sơ lead", "Read and reply to conversations; update stage/activity/follow-up on the lead record"),
      L("Thay thế toàn bộ activity log", "Replace the entire activity log"),
      L("Mở hàng đợi Nhà trường của Reception", "Open Reception's School Desk queue"),
      L("Quản lý Payroll", "Manage Payroll"),
      EXPLAIN,
    );
    course.chapters[3].quiz.questions = [
      question(L("Sales xem target cá nhân ở đâu?", "Where does Sales see personal targets?"), L("Dashboard", "Dashboard"), L("Trang owner /targets", "Owner /targets page"), L("Payroll", "Payroll"), L("Admin Invoices", "Admin Invoices"), EXPLAIN),
      question(L("Sales có mở Leaderboard của cả đội không?", "Can Sales open the team Leaderboard?"), L("Không, Leaderboard là owner-only", "No, Leaderboard is owner-only"), L("Có, luôn xem được", "Yes, always"), L("Chỉ khi có lead WON", "Only after a WON lead"), L("Chỉ trên admin web", "Only on admin web"), EXPLAIN),
      question(L("Sales được làm gì với lead chưa gán?", "What may Sales do with an unassigned lead?"), L("Claim lead phù hợp", "Claim an appropriate lead"), L("Chuyển hàng loạt lead của đồng nghiệp", "Bulk-move colleagues' leads"), L("Đặt target cho cả đội", "Set team targets"), L("Sửa webhook token", "Edit webhook tokens"), EXPLAIN),
      question(L("Ai dùng màn /workload để cân lead?", "Who uses /workload to rebalance leads?"), L("Owner", "Owner"), L("Sales staff", "Sales staff"), L("Gate scanner", "Gate scanner"), L("Teacher", "Teacher"), EXPLAIN),
      question(L("Sales dùng template theo cách nào?", "How does Sales use templates?"), L("Chèn template active khi chat hoặc ghi activity", "Insert an active template while chatting or logging activity"), L("Quản lý template tại /templates", "Manage templates at /templates"), L("Xoá template chung", "Delete shared templates"), L("Tự publish template", "Publish templates"), EXPLAIN),
      question(L("Ai cấu hình webhook, Meta và SLA?", "Who configures webhook, Meta, and SLA settings?"), L("Owner trên /targets", "Owner on /targets"), L("Sales trên Pipeline", "Sales on Pipeline"), L("Reception trong Inbox", "Reception in Inbox"), L("Accountant trong Subscription", "Accountant in Subscription"), EXPLAIN),
    ];
  }
  if (role === "accountant") {
    course.chapters[0].quiz.questions = [
      question(L("Trang Invoices của Accountant hỗ trợ gì?", "What does Accountant Invoices support?"), L("Lọc, xem danh sách và mở chi tiết", "Filter, list, and open detail"), L("Xác nhận thanh toán", "Confirm payment"), L("Ghi note", "Write notes"), L("Đổi trạng thái", "Change status"), EXPLAIN),
      question(L("Bộ lọc source dùng phân biệt gì?", "What does the source filter distinguish?"), L("Registration và MoovPass top-up", "Registration and MoovPass top-up"), L("Teacher và Parent", "Teacher and Parent"), L("Program và Course", "Program and Course"), L("Chat và Call", "Chat and Call"), EXPLAIN),
      question(L("Có bộ lọc chi nhánh trên Invoices không?", "Is there a branch filter on Invoices?"), L("Không", "No"), L("Có", "Yes"), L("Chỉ với HR", "Only for HR"), L("Chỉ khi VAT", "Only for VAT"), EXPLAIN),
      question(L("Accountant xem thông tin VAT ở đâu?", "Where does Accountant read VAT information?"), L("Invoice detail và bộ lọc invoice yêu cầu VAT", "Invoice detail and the VAT-requested filter"), L("Teacher profile", "Teacher profile"), L("Schedule", "Schedule"), L("Scan history", "Scan history"), EXPLAIN),
      question(L("Trang Invoices hiện có action ghi note không?", "Does Invoices currently have a note action?"), L("Không", "No"), L("Có", "Yes"), L("Chỉ cho MoovPass", "Only for MoovPass"), L("Chỉ cho Registration", "Only for Registration"), EXPLAIN),
      question(L("Khi nào ACCOUNTANT bấm Đánh dấu đã xuất?", "When should ACCOUNTANT mark an invoice as issued?"), L("Sau khi nhà cung cấp HĐĐT đã phát hành thành công", "After the e-invoice provider has successfully issued it"), L("Ngay khi khách yêu cầu", "As soon as the customer requests it"), L("Trước khi xác nhận thanh toán", "Before payment confirmation"), L("Khi chưa có mã số thuế", "When the tax code is missing"), EXPLAIN),
      question(L("Khi cần xử lý payment registration, Accountant dùng trang Invoices để confirm được không?", "Can Accountant confirm a registration payment from Invoices?"), L("Không, trang này chỉ tra cứu", "No, this page is lookup-only"), L("Có, bằng nút Confirm", "Yes, with Confirm"), L("Có, bằng đổi status", "Yes, by changing status"), L("Có, bằng thêm note", "Yes, by adding a note"), EXPLAIN),
    ];
    course.chapters[1].quiz.questions = [
      question(L("Subscription hiển thị gì cho ACCOUNTANT?", "What does Subscription show ACCOUNTANT?"), L("Purchase History và thông tin VAT", "Purchase History and VAT information"), L("Pricing và checkout", "Pricing and checkout"), L("Điểm danh", "Attendance"), L("Lead pipeline", "Lead pipeline"), EXPLAIN),
      question(L("Accountant có thể yêu cầu VAT cho đơn subscription nào?", "Which subscription order can Accountant request VAT for?"), L("Đơn của tenant đang đăng nhập và còn editable", "An editable order owned by the signed-in tenant"), L("Bất kỳ center nào", "Any center"), L("Đơn học phí", "A tuition order"), L("Lead WON", "A WON lead"), EXPLAIN),
      question(L("ACCOUNTANT có thấy pricing, top-up hoặc checkout không?", "Does ACCOUNTANT see pricing, top-up, or checkout?"), L("Không", "No"), L("Có đầy đủ", "Yes, all of them"), L("Chỉ checkout", "Checkout only"), L("Chỉ top-up", "Top-up only"), EXPLAIN),
      question(L("Ai khởi tạo mua hoặc nâng gói self-service?", "Who initiates self-service plan purchase or upgrade?"), L("Tài khoản CENTER thường có quyền quản lý subscription", "A regular CENTER account allowed to manage subscription"), L("ACCOUNTANT", "ACCOUNTANT"), L("RECEPTION", "RECEPTION"), L("GATE_SCANNER", "GATE_SCANNER"), EXPLAIN),
      question(L("Tuition invoice và subscription invoice có phải một màn không?", "Are tuition and subscription invoices the same screen?"), L("Không", "No"), L("Có", "Yes"), L("Chỉ khác màu", "Only the color differs"), L("Chỉ khác ngôn ngữ", "Only the language differs"), EXPLAIN),
      question(L("ACCOUNTANT được làm gì với thông tin VAT của order còn editable?", "What may ACCOUNTANT do with VAT information on an editable order?"), L("Request hoặc Update Invoice", "Request or Update Invoice"), L("Đổi giá gói", "Change plan pricing"), L("Tạo promotion", "Create a promotion"), L("Xác nhận học phí", "Confirm tuition payment"), EXPLAIN),
    ];
  }
}

export function applyStaffRoleSourceCorrections(course, role) {
  normalizeBasePaths(course, role);
  if (role === "teacher") applyTeacherFriendlyCorrections(course);
  if (role === "reception") applyReceptionFriendlyCorrections(course);
  if (role === "academic") applyAcademicFriendlyCorrections(course);
  if (role === "sales") applySalesFriendlyCorrections(course);
  if (role === "accountant") applyAccountantFriendlyCorrections(course);
  if (role === "hr") applyHrFriendlyCorrections(course);
  if (!["sales", "accountant", "hr", "reception", "teacher", "academic"].includes(role)) correctQuizzes(course, role);
  return course;
}
