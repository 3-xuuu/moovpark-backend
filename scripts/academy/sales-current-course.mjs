// Nội dung SALES hiện hành. Không dạy Guest Orders/Event Registrations,
// quản trị target/ranking/SLA/social integration hoặc quản lý payroll.
const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

const ui = (vi, en) => ({
  vi,
  en,
  zh: `销售培训：${vi}`,
  th: `บทเรียนฝ่ายขาย: ${vi}`,
  id: `Pelatihan sales: ${vi}`,
  ms: `Latihan jualan: ${vi}`,
});

const practiceLabel = ui("Mở màn hình thực hành", "Open the practice screen");

function content(title, sections) {
  const localizedHeadings = {
    vi: ["Mục tiêu", "Màn hình và thao tác thật", "Quy trình thao tác", "Lỗi cần tránh"],
    en: ["Goal", "Screen and real actions", "Operating workflow", "Mistakes to avoid"],
    zh: ["目标", "页面与实际操作", "操作流程", "应避免的错误"],
    th: ["เป้าหมาย", "หน้าจอและการทำงานจริง", "ขั้นตอนการทำงาน", "ข้อผิดพลาดที่ควรหลีกเลี่ยง"],
    id: ["Tujuan", "Layar dan tindakan nyata", "Alur kerja", "Kesalahan yang dihindari"],
    ms: ["Matlamat", "Skrin dan tindakan sebenar", "Aliran kerja", "Kesilapan yang dielakkan"],
  };
  return Object.fromEntries(LANGS.map((lang) => {
    const bodies = lang === "en" ? sections.en : sections.vi;
    const lines = [`## ${title[lang]}`, ""];
    bodies.forEach((body, index) => lines.push(`### ${localizedHeadings[lang][index]}`, "", body, ""));
    return [lang, lines.join("\n").trim()];
  }));
}

function option(key, text, correct = false) { return { key, text: ui(text.vi, text.en), correct }; }

function question(index, vi, en, rightVi, rightEn, wrong) {
  const prompt = ui(vi, en);
  return {
    question: prompt,
    options: [
      option("A", { vi: rightVi, en: rightEn }, true),
      option("B", wrong[0]), option("C", wrong[1]), option("D", wrong[2]),
    ],
    explanation: ui(
      `Tình huống ${index}: ${rightVi} là đáp án đúng vì tuân thủ đúng phạm vi SALES và giữ dữ liệu trên MoovPark.`,
      `Scenario ${index}: ${rightEn} is correct because it respects the SALES scope and keeps the record in MoovPark.`,
    ),
  };
}

const wrong = {
  owner: [
    { vi: "Mở màn owner để tự cấu hình", en: "Open an owner screen and configure it" },
    { vi: "Ghi riêng ra file cá nhân", en: "Keep the record in a personal file" },
    { vi: "Bỏ qua trạng thái hiện tại", en: "Ignore the current status" },
  ],
  finance: [
    { vi: "Tự sửa giá gói học phí", en: "Edit tuition prices" },
    { vi: "Tự xác nhận đã thu tiền", en: "Confirm payment personally" },
    { vi: "Xóa đăng ký để làm lại", en: "Delete the registration and start over" },
  ],
  lead: [
    { vi: "Để lead ngoài hệ thống", en: "Keep the lead outside the system" },
    { vi: "Chuyển thẳng sang đã chốt", en: "Move it directly to won" },
    { vi: "Không đặt bước tiếp theo", en: "Leave no next step" },
  ],
};

function chapter(slug, lessonSlug, title, practicePath, sections, questions) {
  return {
    slug,
    title,
    lessons: [{ slug: lessonSlug, title, lessonType: "VIDEO", content: content(title, sections), practicePath, practiceLabel, durationSec: 480 }],
    quiz: { questions },
  };
}

const chapters = [
  chapter(
    "sales-scope-catalog",
    "sales-scope-catalog-and-pricing",
    ui("Phạm vi SALES và tra cứu để tư vấn", "SALES scope and consultation lookup"),
    "https://center.moovpark.com/catalog",
    {
      vi: [
        "SALES phụ trách nhu cầu tuyển sinh, tư vấn phụ huynh, chăm sóc lead và bàn giao đăng ký. Admin Web dùng để tra học viên, lớp, lịch, gói học phí và đăng ký; Center Workspace dùng để trò chuyện, xem Catalog và vận hành pipeline. SALES không dựng chương trình, không sửa giá và không xác nhận tiền thay bộ phận chuyên trách.",
        "Ở Center Workspace, mở Catalog để xem lớp đang mở, lịch học, độ tuổi phù hợp, trạng thái và chỗ trống. Ở Admin Web, đối chiếu Students, Classes, Schedules và Tuition Plans. Tuition Plans là dữ liệu chỉ đọc đối với SALES: dùng để tư vấn và chọn đúng gói, không dùng để thay đổi bảng giá.",
        "- Đọc nhu cầu về độ tuổi, mục tiêu và thời gian học.\n- Tra Catalog trước khi hứa với phụ huynh.\n- Đối chiếu lịch và gói học phí trên Admin Web.\n- Ghi rõ điều đã tư vấn cùng bước tiếp theo vào lead.\n- Chuyển câu hỏi học thuật cho học vụ và câu hỏi thu tiền cho kế toán.",
        "Không hứa một lớp chưa tồn tại, không sửa dữ liệu học thuật để vừa nhu cầu và không báo một mức phí chưa kiểm tra. Nếu thông tin chưa chắc chắn, ghi câu hỏi cụ thể và hẹn thời điểm phản hồi thay vì cam kết miệng.",
      ],
      en: [
        "SALES owns admissions enquiries, parent consultation, lead follow-up, and registration handoff. Admin Web provides student, class, schedule, tuition-plan, and registration lookup; Center Workspace provides conversations, Catalog, and pipeline work. SALES does not build academic structures, edit prices, or confirm money for another team.",
        "Use Catalog to inspect open classes, schedules, suitable ages, status, and available capacity. Cross-check Students, Classes, Schedules, and Tuition Plans in Admin Web. Tuition Plans are read-only for SALES and support accurate consultation and package selection.",
        "- Clarify age, goal, and preferred time.\n- Check Catalog before making a promise.\n- Verify schedule and tuition plan in Admin Web.\n- Record the advice and next step on the lead.\n- Hand academic questions to Academic and payment questions to Accounting.",
        "Do not promise a class that does not exist, change academic data to fit a request, or quote an unchecked fee. Record a precise question and response deadline when information is uncertain.",
      ],
    },
    [
      question(1, "SALES dùng Catalog để làm gì?", "What does SALES use Catalog for?", "Tra lớp, lịch và chỗ trống để tư vấn", "Check classes, schedules, and capacity for consultation", wrong.owner),
      question(2, "Quyền của SALES trên Tuition Plans là gì?", "What is the SALES permission on Tuition Plans?", "Xem và chọn gói phù hợp, không sửa giá", "View and select a suitable plan without editing prices", wrong.finance),
      question(3, "Ai sở hữu việc cấu hình chương trình học?", "Who owns academic-program configuration?", "Học vụ hoặc quản lý được phân quyền", "Academic staff or an authorized manager", wrong.owner),
      question(4, "Khi chưa chắc lớp sẽ mở, SALES nên làm gì?", "What should SALES do when a class opening is uncertain?", "Ghi câu hỏi và hẹn thời điểm phản hồi", "Record the question and promise a response time", wrong.lead),
      question(5, "Thông tin nào cần hỏi trước khi tra lớp?", "What should be clarified before looking up a class?", "Độ tuổi, mục tiêu và thời gian phù hợp", "Age, learning goal, and suitable time", wrong.owner),
      question(6, "Câu hỏi xác nhận tiền cần bàn giao cho ai?", "Who receives a payment-confirmation question?", "Kế toán hoặc người có quyền tài chính", "Accounting or an authorized finance user", wrong.finance),
    ],
  ),
  chapter(
    "sales-consultation-intake",
    "sales-consultation-inbox-to-lead",
    ui("Từ Consultation trong Inbox thành lead", "From Inbox consultation to lead"),
    "/admin/inbox",
    {
      vi: [
        "Inbox của SALES chỉ phục vụ Consultation/Lead. Guest Orders và Event Registrations thuộc role khác, kể cả khi trung tâm có website hoặc subdomain. Mục tiêu của bước tiếp nhận là hiểu nhu cầu, xác định người phụ trách và tạo hồ sơ có bước tiếp theo rõ ràng.",
        "Đọc tên, số điện thoại, ghi chú, nguồn và thời điểm gửi trong Admin Inbox. Sang Center Workspace để kiểm tra hội thoại liên quan và Pipeline. Badge Inbox cho biết tin chưa đọc; badge Pipeline cho biết lead chưa được phân công đang cần nhận xử lý.",
        "- Mở Consultation và kiểm tra đủ thông tin liên hệ.\n- Phản hồi câu hỏi ban đầu trong đúng hội thoại.\n- Tìm lead trùng trước khi tạo mới.\n- Tạo hoặc nối Consultation vào lead đúng người.\n- Ghi nguồn, nhu cầu, owner, stage và lịch follow-up đầu tiên.",
        "Không xử lý Guest Order hay Event Registration bằng tài khoản SALES. Không tạo nhiều lead cho cùng một phụ huynh chỉ vì họ nhắn nhiều lần và không đóng hội thoại khi chưa có owner hoặc bước tiếp theo.",
      ],
      en: [
        "The SALES Inbox is limited to Consultations and Leads. Guest Orders and Event Registrations belong to other roles even when the center has a website or subdomain. Intake should identify the need, assign ownership, and leave a clear next step.",
        "Read the contact name, phone, note, source, and received time in Admin Inbox. Use Center Workspace to inspect the conversation and Pipeline. The Inbox badge shows unread messages; the Pipeline badge shows unassigned leads waiting to be claimed.",
        "- Open the consultation and verify contact details.\n- Reply in the correct conversation.\n- Search for an existing lead before creating one.\n- Create or connect the consultation to the right lead.\n- Record source, need, owner, stage, and first follow-up.",
        "Do not process Guest Orders or Event Registrations with SALES access. Do not duplicate a parent because of repeated messages, and do not finish intake without an owner and next step.",
      ],
    },
    [
      question(7, "SALES xử lý nhóm nào trong Admin Inbox?", "Which Admin Inbox group does SALES handle?", "Consultations/Leads", "Consultations and Leads", wrong.owner),
      question(8, "SALES có xử lý Guest Order không?", "Does SALES process Guest Orders?", "Không, đó là luồng của role khác", "No, it belongs to another role", wrong.owner),
      question(9, "Trước khi tạo lead mới cần làm gì?", "What should happen before creating a lead?", "Tìm hồ sơ trùng theo thông tin liên hệ", "Search for duplicates by contact details", wrong.lead),
      question(10, "Badge Pipeline cảnh báo điều gì?", "What does the Pipeline badge indicate?", "Lead chưa được phân công", "Unassigned leads", wrong.owner),
      question(11, "Một hồ sơ intake hoàn chỉnh cần gì?", "What completes an intake record?", "Owner, stage và lịch follow-up", "An owner, stage, and follow-up", wrong.lead),
      question(12, "Phụ huynh nhắn nhiều lần thì nên làm gì?", "What should happen when a parent messages repeatedly?", "Cập nhật lead hiện có nếu đúng người", "Update the existing lead when it is the same person", wrong.lead),
    ],
  ),
  chapter(
    "sales-pipeline-followup",
    "sales-pipeline-activity-and-followup",
    ui("Chăm sóc lead hằng ngày", "Daily lead care"),
    "https://center.moovpark.com/pipeline",
    {
      vi: [
        "Pipeline là danh sách công việc có thứ tự, không chỉ là báo cáo. SALES thấy lead được giao và lead chưa có người phụ trách trong phạm vi của mình. Mỗi lần liên hệ phải để lại activity, kết quả và một lịch follow-up hợp lý để đồng đội hiểu trạng thái thật.",
        "Mở Pipeline để lọc theo stage và mức ưu tiên; nhận lead chưa phân công khi sẵn sàng chịu trách nhiệm. Trong lead detail, đọc hồ sơ 360 độ gồm phụ huynh, học viên, lớp, hóa đơn và lịch sử tư vấn nếu có. Follow-ups tổng hợp lead đến hạn, quá hạn hoặc lâu chưa tương tác.",
        "- Ưu tiên lead quá hạn rồi tới lead đến hạn hôm nay.\n- Nhận lead chưa phân công trước khi liên hệ.\n- Gọi hoặc nhắn từ đúng hồ sơ.\n- Ghi activity ngay sau tương tác.\n- Cập nhật stage theo kết quả thực tế và đặt lịch follow-up mới.",
        "Không nhận hàng loạt lead rồi để quá hạn, không đổi stage để làm đẹp số và không ghi note mơ hồ như 'đã gọi'. Activity tốt phải nêu kênh liên hệ, kết quả, điều phụ huynh quan tâm và bước kế tiếp.",
      ],
      en: [
        "Pipeline is an ordered work list, not merely a report. SALES sees assigned and eligible unassigned leads. Every contact should leave an activity, an outcome, and a sensible follow-up so the team can understand the real state.",
        "Filter Pipeline by stage and priority, then claim an unassigned lead before taking responsibility. Lead detail provides a 360-degree view of parent, students, classes, invoices, and prior enquiries when available. Follow-ups groups due, overdue, and stale leads.",
        "- Work overdue leads before those due today.\n- Claim an unassigned lead before contacting it.\n- Call or message from the correct record.\n- Log the activity immediately.\n- Update stage from the actual outcome and schedule the next follow-up.",
        "Do not claim more leads than can be handled, change stages to improve metrics, or write vague notes. A useful activity records channel, outcome, interest, and next action.",
      ],
    },
    [
      question(13, "Lead nào nên ưu tiên trước?", "Which lead should be prioritized first?", "Lead đã quá hạn follow-up", "A lead with an overdue follow-up", wrong.lead),
      question(14, "Trước khi liên hệ lead chưa phân công cần làm gì?", "What comes before contacting an unassigned lead?", "Nhận lead để xác lập người phụ trách", "Claim it to establish ownership", wrong.lead),
      question(15, "Activity tốt cần ghi gì?", "What belongs in a useful activity?", "Kênh, kết quả, nhu cầu và bước tiếp theo", "Channel, outcome, need, and next action", wrong.lead),
      question(16, "Khi nào cập nhật stage?", "When should the stage be updated?", "Sau kết quả thực tế của lần tương tác", "After the actual interaction outcome", wrong.lead),
      question(17, "Lead detail 360 độ giúp xem gì?", "What does the 360-degree lead detail show?", "Bối cảnh phụ huynh, học viên và lịch sử liên quan", "Parent, student, and related history context", wrong.owner),
      question(18, "Sau mỗi lần liên hệ cần đặt gì?", "What should be set after each contact?", "Bước và thời điểm follow-up tiếp theo", "The next follow-up action and time", wrong.lead),
    ],
  ),
  chapter(
    "sales-conversion-handoff",
    "sales-convert-and-registration-handoff",
    ui("Chuyển đổi lead và bàn giao đăng ký", "Lead conversion and registration handoff"),
    "/admin/registrations",
    {
      vi: [
        "Chỉ chuyển đổi khi phụ huynh đã chốt người học, lớp và gói phù hợp. Convert không đồng nghĩa đã thu tiền. SALES chịu trách nhiệm dữ liệu tư vấn và đăng ký chính xác; kế toán hoặc người có quyền tài chính chịu trách nhiệm kiểm chứng tiền và đổi trạng thái thanh toán.",
        "Trong lead detail, kiểm tra thông tin phụ huynh và học viên rồi dùng Convert; hệ thống có thể hỗ trợ tạo học viên khi chưa có. Sang Admin Registrations để kiểm tra lớp, Tuition Plan, ghi chú và trạng thái. Tuition Plan vẫn chỉ đọc đối với SALES.",
        "- Kiểm tra trùng phụ huynh và học viên.\n- Xác nhận lớp còn phù hợp trên Catalog.\n- Chọn Tuition Plan đúng với điều đã tư vấn.\n- Convert lead và tạo học viên nếu luồng yêu cầu.\n- Kiểm tra registration, ghi bàn giao và chuyển chứng từ cho kế toán.",
        "Không đánh dấu đã thanh toán theo lời nói hoặc ảnh chưa được kiểm chứng, không tự sửa giá để khớp lời hứa và không tạo lại học viên khi hồ sơ đã tồn tại. Nếu dữ liệu lệch, dừng bàn giao và sửa đúng nguồn trước.",
      ],
      en: [
        "Convert only after the learner, class, and suitable plan are confirmed. Conversion does not mean payment was received. SALES owns accurate consultation and registration data; Accounting or an authorized finance user verifies money and updates payment status.",
        "Verify parent and learner details in lead detail, then use Convert; the flow can create a student when needed. In Admin Registrations, check class, Tuition Plan, note, and status. Tuition Plans remain read-only for SALES.",
        "- Check for duplicate parents and students.\n- Confirm the class remains suitable in Catalog.\n- Select the Tuition Plan that matches the consultation.\n- Convert the lead and create a learner only when needed.\n- Verify the registration, leave a handoff note, and send evidence to Accounting.",
        "Do not mark paid from a verbal claim or unverified image, edit a price to match a promise, or recreate an existing learner. Stop the handoff and correct the source record when data differs.",
      ],
    },
    [
      question(19, "Khi nào nên convert lead?", "When should a lead be converted?", "Khi người học, lớp và gói đã được chốt", "When learner, class, and plan are confirmed", wrong.lead),
      question(20, "Convert lead có nghĩa đã thanh toán không?", "Does lead conversion mean payment is complete?", "Không, đó là hai trạng thái khác nhau", "No, they are separate states", wrong.finance),
      question(21, "Ai xác nhận trạng thái thanh toán?", "Who confirms payment status?", "Kế toán hoặc người có quyền tài chính", "Accounting or an authorized finance user", wrong.finance),
      question(22, "Trước khi tạo học viên cần kiểm tra gì?", "What should be checked before creating a student?", "Hồ sơ trùng của phụ huynh và học viên", "Duplicate parent and student records", wrong.lead),
      question(23, "SALES làm gì với Tuition Plan khi đăng ký?", "What does SALES do with a Tuition Plan during registration?", "Chọn đúng gói đã tư vấn", "Select the plan that was agreed", wrong.finance),
      question(24, "Bàn giao đăng ký cần ghi gì?", "What belongs in a registration handoff?", "Nội dung đã chốt, trạng thái và việc còn lại", "What was agreed, current status, and remaining action", wrong.lead),
    ],
  ),
  chapter(
    "sales-priorities-self-service",
    "sales-priorities-notifications-and-payslip",
    ui("Ưu tiên công việc và tiện ích cá nhân", "Work priorities and personal tools"),
    "https://center.moovpark.com/dashboard",
    {
      vi: [
        "Dashboard giúp SALES nhìn việc của chính mình: lead cần xử lý, kết quả cá nhân và cảnh báo chậm phản hồi. Leaderboard quản lý, cấu hình target, workload/routing, SLA và kết nối social lead thuộc chủ trung tâm; SALES không mở các màn đó để tự điều chỉnh chỉ tiêu hoặc phân công.",
        "Dùng badge Inbox và Pipeline cùng chuông thông báo để phản hồi kịp thời. Center Workspace có thể cài dạng PWA nhưng việc cài không tự cấp quyền push. Profile dùng cho tùy chọn cá nhân. Phiếu lương của SALES nằm ở Admin Web `/admin/my-payslip`, không phải màn quản lý `/payroll` của Center Workspace.",
        "- Mở Dashboard và xử lý cảnh báo cá nhân theo mức khẩn cấp.\n- Đọc tin chưa xem và nhận lead phù hợp.\n- Cho phép thông báo trên đúng thiết bị nếu cần.\n- Mở My Payslip, chọn kỳ đã công bố và đối chiếu từng khoản.\n- Chỉ xem hoặc tải PDF của mình; báo kỳ và tên khoản nếu có sai lệch.",
        "Không dùng chung tài khoản, không tải phiếu lương trên máy công cộng rồi để lại file và không hiểu APPROVED là đã trả tiền: PAID mới xác nhận đã trả. SALES không tạo kỳ lương, sửa khoản lương, duyệt hoặc đánh dấu đã trả.",
      ],
      en: [
        "Dashboard shows the SALES user's own work, personal results, and slow-response alerts. Management leaderboard, target configuration, workload routing, SLA setup, and social-lead connections belong to the center owner; SALES does not use those screens to alter targets or assignments.",
        "Use Inbox and Pipeline badges plus notifications for timely response. Center Workspace can be installed as a PWA, but installation does not grant push permission automatically. Profile stores personal preferences. SALES payslips are in Admin Web `/admin/my-payslip`, not the Center Workspace payroll-management screen.",
        "- Open Dashboard and address personal alerts by urgency.\n- Read unread conversations and claim suitable leads.\n- Allow notifications on the intended device if needed.\n- Open My Payslip, select a published period, and reconcile each item.\n- View or download only your own PDF and report the period and item when something differs.",
        "Do not share accounts or leave a payslip on a public device. APPROVED means figures are approved; PAID confirms payment. SALES cannot generate payroll, edit items, approve a period, or mark it paid.",
      ],
    },
    [
      question(25, "Dashboard SALES dùng để xem gì?", "What is the SALES Dashboard for?", "Việc và cảnh báo cá nhân cần ưu tiên", "Personal work and alerts to prioritize", wrong.owner),
      question(26, "Ai cấu hình target, routing và SLA?", "Who configures targets, routing, and SLA?", "Chủ trung tâm hoặc người quản lý được quyền", "The center owner or an authorized manager", wrong.owner),
      question(27, "Cài PWA có tự cấp quyền push không?", "Does PWA installation grant push permission?", "Không, phải cho phép thông báo riêng", "No, notification permission is separate", wrong.owner),
      question(28, "SALES xem phiếu lương ở đâu?", "Where does SALES view personal payslips?", "Admin Web /admin/my-payslip", "Open Admin Web at /admin/my-payslip", wrong.owner),
      question(29, "APPROVED có đồng nghĩa đã trả lương không?", "Does APPROVED mean payroll was paid?", "Không, PAID mới xác nhận đã trả", "No, PAID confirms payment", wrong.finance),
      question(30, "Sau khi tải phiếu lương trên máy dùng chung nên làm gì?", "What should happen after downloading a payslip on a shared device?", "Xóa file và đăng xuất", "Delete the file and sign out", wrong.owner),
    ],
  ),
];

export function currentSalesCourse(course) {
  return {
    ...course,
    summary: ui("Từ Consultation đến lead, đăng ký và bàn giao đúng quyền.", "From consultation to lead, registration, and a permission-safe handoff."),
    description: ui("Khóa học SALES hiện hành về Catalog, Consultation Inbox, pipeline, follow-up, chuyển đổi, đăng ký và tiện ích cá nhân; không lấn sang quyền owner, học vụ hoặc kế toán.", "Current SALES training for Catalog, consultation intake, pipeline, follow-up, conversion, registration, and personal tools without crossing owner, academic, or accounting permissions."),
    chapters,
  };
}
