// Lớp hiệu chỉnh nghiệp vụ PARTNER hiện hành. Tách khỏi source24 để có thể
// tái sinh course 8 bài mà không sửa tay file partner.mjs được generate.
const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

const i18n = (vi, en, zh, th, id, ms) => ({ vi, en, zh, th, id, ms });

const updates = {
  "partner-account-scope-and-delegation": i18n(
    "## Ba lớp điều kiện quyền hiện tại\n\nPARTNER cần phân biệt role, capability do root uỷ quyền và entitlement của tenant cha. Học viên, nhân sự, tuyển dụng, ngân hàng, cổng thanh toán, lương nháp, báo cáo, chứng chỉ, MoovPass và thông báo dùng capability riêng. Website, Guest Orders, Event Registrations, Sự kiện và MoovPass chỉ đủ điều kiện khi tenant cha là COMPLEX, CENTER Hyper hoặc CENTER thường có Website add-on. Riêng MoovPass còn cần `MANAGE_MOOVPASS`.",
    "## Three current access layers\n\nA PARTNER must distinguish the role, capabilities delegated by root, and the parent tenant entitlement. Students, staff, recruitment, bank accounts, payment providers, payroll preparation, reports, certificates, MoovPass, and notifications use separate capabilities. Website, Guest Orders, Event Registrations, Events, and MoovPass are eligible only when the parent is COMPLEX, CENTER Hyper, or a regular CENTER with the Website add-on. MoovPass also requires `MANAGE_MOOVPASS`.",
    "## 当前三层访问条件\n\nPARTNER 必须区分角色、root 授予的 capability，以及父租户 entitlement。学员、员工、招聘、银行账户、支付网关、薪资准备、报表、证书、MoovPass 和通知分别使用独立 capability。Website、Guest Orders、Event Registrations、活动和 MoovPass 仅在父租户为 COMPLEX、CENTER Hyper，或购买 Website add-on 的普通 CENTER 时可用；MoovPass 还需要 `MANAGE_MOOVPASS`。",
    "## เงื่อนไขสิทธิ์สามชั้น\n\nPARTNER ต้องแยก role, capability ที่ root มอบ และ entitlement ของ tenant แม่ นักเรียน บุคลากร รับสมัคร บัญชีธนาคาร payment provider เตรียม payroll รายงาน ใบรับรอง MoovPass และการแจ้งเตือนใช้ capability แยกกัน Website, Guest Orders, Event Registrations, Events และ MoovPass ใช้ได้เมื่อ tenant แม่เป็น COMPLEX, CENTER Hyper หรือ CENTER ปกติที่ซื้อ Website add-on และ MoovPass ยังต้องมี `MANAGE_MOOVPASS`",
    "## Tiga lapis akses saat ini\n\nPARTNER harus membedakan role, capability dari root, dan entitlement tenant induk. Siswa, staf, rekrutmen, rekening bank, payment provider, persiapan payroll, laporan, sertifikat, MoovPass, dan notifikasi memakai capability terpisah. Website, Guest Orders, Event Registrations, Events, dan MoovPass hanya tersedia bila induknya COMPLEX, CENTER Hyper, atau CENTER biasa dengan Website add-on. MoovPass juga memerlukan `MANAGE_MOOVPASS`.",
    "## Tiga lapis akses semasa\n\nPARTNER mesti membezakan role, capability daripada root dan entitlement tenant induk. Pelajar, staf, pengambilan, akaun bank, payment provider, penyediaan payroll, laporan, sijil, MoovPass dan notifikasi menggunakan capability berasingan. Website, Guest Orders, Event Registrations, Events dan MoovPass hanya layak jika induk ialah COMPLEX, CENTER Hyper atau CENTER biasa dengan Website add-on. MoovPass juga memerlukan `MANAGE_MOOVPASS`."
  ),
  "partner-programs-and-courses": i18n(
    "## Dữ liệu nối sang đăng ký\n\nSố buổi của khóa học là nguồn cấp số lượt MoovPass khi đăng ký được xác nhận, nên phải nhập đúng kế hoạch thực tế. Giá và đợt thu nằm ở Gói học phí, không suy ra từ tên khóa học. Sau import học thuật, luôn đọc kết quả theo từng dòng thay vì giả định cả file thành công.",
    "## Data carried into registration\n\nThe course session count supplies the MoovPass session balance when a registration is confirmed, so enter the real plan. Prices and collection schedules belong to Tuition Plans, not the course name. After an academic import, review every row instead of assuming the whole file succeeded.",
    "## 传递到报名的数据\n\n课程课次数决定报名确认时发放的 MoovPass 次数，因此必须填写真实计划。价格和收款期次属于 Tuition Plans，不能从课程名称推断。学术资料导入后应逐行查看结果，不要假定整个文件成功。",
    "## ข้อมูลที่ส่งต่อไปการสมัคร\n\nจำนวนคาบของคอร์สเป็นจำนวนครั้ง MoovPass เมื่อยืนยันการสมัคร จึงต้องกรอกตามแผนจริง ราคาและงวดชำระอยู่ใน Tuition Plans ไม่ได้อนุมานจากชื่อคอร์ส หลัง import ให้ตรวจผลทีละแถว",
    "## Data yang dibawa ke pendaftaran\n\nJumlah sesi kursus menjadi saldo sesi MoovPass saat pendaftaran dikonfirmasi, jadi isi sesuai rencana nyata. Harga dan jadwal penagihan berada di Tuition Plans, bukan pada nama kursus. Setelah import akademik, periksa hasil tiap baris.",
    "## Data yang dibawa ke pendaftaran\n\nBilangan sesi kursus menjadi baki sesi MoovPass apabila pendaftaran disahkan, jadi isi pelan sebenar. Harga dan jadual kutipan berada dalam Tuition Plans, bukan nama kursus. Selepas import akademik, semak hasil setiap baris."
  ),
  "partner-registrations-students-attendance-and-events": i18n(
    "## Gói học phí, import và Website\n\nTrước khi xác nhận đăng ký, đối chiếu Gói học phí, lớp, học viên, số tiền và trạng thái. Import học viên được kiểm theo từng dòng: sửa hết dòng lỗi. Tài khoản mới không có mật khẩu mặc định; có email thì gửi link đặt mật khẩu, không có email thì cấp activation code từ Pending activation. Điểm danh là nghiệp vụ mặc định, còn màn Học viên cần `MANAGE_STUDENTS`. Inbox Tư vấn luôn có; Guest Orders, Event Registrations và Sự kiện chỉ có khi tenant cha có Website, gồm cả CENTER thường mua Website add-on.",
    "## Tuition plans, import, and Website\n\nBefore confirming registration, match the Tuition Plan, class, student, amount, and status. Student imports are validated row by row, so resolve every failed row. New accounts have no default password: email users receive a set-password link; otherwise issue an activation code from Pending activation. Attendance is a default operation, while Students requires `MANAGE_STUDENTS`. Consultation Inbox is always available; Guest Orders, Event Registrations, and Events require Website entitlement, including a regular CENTER with the Website add-on.",
    "## 学费方案、导入与 Website\n\n确认报名之前，核对 Tuition Plan、班级、学员、金额和状态。学员导入按行校验，必须处理所有错误行。新账号没有默认密码：有邮箱时发送设置密码链接，否则从 Pending activation 发放 activation code。考勤是默认业务，学员页面需要 `MANAGE_STUDENTS`。咨询 Inbox 始终可用；Guest Orders、Event Registrations 和活动需要父租户具备 Website entitlement，包括购买 Website add-on 的普通 CENTER。",
    "## Tuition Plans, import และ Website\n\nก่อนยืนยันการสมัครให้เทียบแพ็กค่าเรียน คลาส นักเรียน ยอดเงิน และสถานะ Import นักเรียนตรวจทีละแถวจึงต้องแก้ทุกแถวที่ผิด บัญชีใหม่ไม่มีรหัสผ่านเริ่มต้น: มีอีเมลจะได้รับลิงก์ตั้งรหัส มิฉะนั้นออก activation code จาก Pending activation Attendance ใช้ได้ตาม role ส่วน Students ต้องมี `MANAGE_STUDENTS` Inbox ปรึกษามีเสมอ แต่ Guest Orders, Event Registrations และ Events ต้องมี Website entitlement รวม CENTER ปกติที่ซื้อ Website add-on",
    "## Tuition Plans, import, dan Website\n\nSebelum konfirmasi pendaftaran, cocokkan Tuition Plan, kelas, siswa, nominal, dan status. Import siswa divalidasi per baris; selesaikan semua baris gagal. Akun baru tidak memiliki password default: bila ada email kirim tautan set-password, bila tidak gunakan activation code dari Pending activation. Attendance tersedia secara default, sedangkan Students memerlukan `MANAGE_STUDENTS`. Consultation Inbox selalu ada; Guest Orders, Event Registrations, dan Events memerlukan Website entitlement, termasuk CENTER biasa dengan Website add-on.",
    "## Tuition Plans, import dan Website\n\nSebelum mengesahkan pendaftaran, padankan Tuition Plan, kelas, pelajar, jumlah dan status. Import pelajar disahkan setiap baris; selesaikan semua baris gagal. Akaun baharu tiada kata laluan lalai: jika ada e-mel hantar pautan set-password, jika tiada gunakan activation code daripada Pending activation. Attendance tersedia secara lalai, manakala Students memerlukan `MANAGE_STUDENTS`. Consultation Inbox sentiasa ada; Guest Orders, Event Registrations dan Events memerlukan Website entitlement, termasuk CENTER biasa dengan Website add-on."
  ),
  "partner-finance-and-reconciliation": i18n(
    "## Hub Thu tiền hiện tại\n\nĐi theo thứ tự Công nợ → Giao dịch → Hóa đơn; dùng Doanh thu để đọc kết quả đã ghi nhận. Chứng từ chuyển vào tài khoản riêng của chi nhánh do chi nhánh đối soát; chứng từ chuyển vào tài khoản root được định tuyến về root. `MANAGE_BANK_ACCOUNTS` chỉ quản lý tài khoản nhận tiền. `MANAGE_PAYMENT_PROVIDER` là quyền độc lập để kết nối PayOS, VNPAY hoặc Stripe; khi kế thừa cổng root, tiền về root. `PREPARE_BRANCH_PAYROLL` chỉ cho chuẩn bị và gửi bảng lương nháp, root mới duyệt chính thức.",
    "## Current collection hub\n\nFollow Receivables → Transactions → Invoices; use Revenue to read recorded results. Proof sent to a branch-owned account is reconciled by the branch, while proof sent to the root account is routed to root. `MANAGE_BANK_ACCOUNTS` manages receiving accounts only. `MANAGE_PAYMENT_PROVIDER` separately controls PayOS, VNPAY, or Stripe; inherited root processing sends funds to root. `PREPARE_BRANCH_PAYROLL` only prepares and submits a draft; root gives final approval.",
    "## 当前收款中心\n\n按 Receivables → Transactions → Invoices 的顺序处理，并用 Revenue 查看已入账结果。转入分校自有账户的凭证由分校对账；转入 root 账户的凭证会路由给 root。`MANAGE_BANK_ACCOUNTS` 只管理收款账户；`MANAGE_PAYMENT_PROVIDER` 独立控制 PayOS、VNPAY 或 Stripe，继承 root 网关时资金进入 root。`PREPARE_BRANCH_PAYROLL` 仅用于准备和提交工资草稿，最终由 root 审批。",
    "## ศูนย์รับชำระปัจจุบัน\n\nทำตาม Receivables → Transactions → Invoices และใช้ Revenue อ่านผลที่บันทึกแล้ว หลักฐานเข้าบัญชีสาขาให้สาขากระทบยอด ส่วนที่เข้าบัญชี root จะส่งให้ root `MANAGE_BANK_ACCOUNTS` จัดการบัญชีรับเงินเท่านั้น ส่วน `MANAGE_PAYMENT_PROVIDER` แยกสำหรับ PayOS, VNPAY หรือ Stripe หากสืบทอด gateway ของ root เงินจะเข้า root `PREPARE_BRANCH_PAYROLL` ใช้เตรียมและส่งร่าง ส่วน root อนุมัติสุดท้าย",
    "## Hub penagihan saat ini\n\nIkuti Receivables → Transactions → Invoices dan gunakan Revenue untuk hasil tercatat. Bukti ke rekening cabang direkonsiliasi cabang; bukti ke rekening root dirutekan ke root. `MANAGE_BANK_ACCOUNTS` hanya mengelola rekening penerima. `MANAGE_PAYMENT_PROVIDER` terpisah untuk PayOS, VNPAY, atau Stripe; bila mewarisi gateway root, dana masuk ke root. `PREPARE_BRANCH_PAYROLL` hanya menyiapkan dan mengirim draf; root memberi persetujuan akhir.",
    "## Hub kutipan semasa\n\nIkut Receivables → Transactions → Invoices dan gunakan Revenue untuk hasil direkod. Bukti ke akaun cawangan direkonsiliasi cawangan; bukti ke akaun root diarahkan ke root. `MANAGE_BANK_ACCOUNTS` hanya mengurus akaun penerima. `MANAGE_PAYMENT_PROVIDER` berasingan untuk PayOS, VNPAY atau Stripe; jika mewarisi gateway root, dana masuk ke root. `PREPARE_BRANCH_PAYROLL` hanya menyediakan dan menghantar draf; root memberi kelulusan akhir."
  ),
  "partner-delegated-people-and-services": i18n(
    "## MoovPass được uỷ quyền\n\nMoovPass tại PARTNER cần đồng thời tenant cha có Website/MoovPass và chi nhánh có `MANAGE_MOOVPASS`. Thẻ có thể được cấp kèm khi xác nhận đăng ký, dựa trên số buổi của khóa. Khi xử lý yêu cầu nạp thêm, kiểm đúng học viên, thẻ, số lượt, giá, hóa đơn và trạng thái thanh toán; không cộng lượt trước khi đủ điều kiện duyệt. Lịch sử quét là căn cứ kiểm số lượt đã dùng.",
    "## Delegated MoovPass\n\nPARTNER MoovPass requires both parent Website/MoovPass entitlement and branch `MANAGE_MOOVPASS`. A bundled pass may be issued when registration is confirmed using the course session count. For a top-up request, verify student, pass, sessions, price, invoice, and payment status; do not add sessions before approval conditions are met. Scan history is the evidence for consumed sessions.",
    "## 授权的 MoovPass\n\nPARTNER 使用 MoovPass 必须同时满足父租户具备 Website/MoovPass entitlement，且分校拥有 `MANAGE_MOOVPASS`。报名确认时可按课程课次数发放 bundled pass。处理充值请求时核对学员、卡、次数、价格、发票和付款状态；未满足审批条件前不得增加次数。扫码历史是已使用次数的依据。",
    "## MoovPass ที่ได้รับมอบสิทธิ์\n\nMoovPass ของ PARTNER ต้องมีทั้ง Website/MoovPass entitlement ของ tenant แม่และ `MANAGE_MOOVPASS` ของสาขา เมื่อยืนยันการสมัครอาจออก bundled pass ตามจำนวนคอร์ส การเติมครั้งต้องตรวจนักเรียน บัตร จำนวน ราคา invoice และสถานะชำระ ห้ามเพิ่มครั้งก่อนผ่านเงื่อนไขอนุมัติ ประวัติสแกนเป็นหลักฐานการใช้",
    "## MoovPass yang didelegasikan\n\nMoovPass PARTNER memerlukan entitlement Website/MoovPass induk dan `MANAGE_MOOVPASS` cabang. Bundled pass dapat diterbitkan saat pendaftaran dikonfirmasi berdasarkan jumlah sesi kursus. Untuk top-up, periksa siswa, kartu, sesi, harga, invoice, dan pembayaran; jangan tambah sesi sebelum syarat persetujuan terpenuhi. Riwayat scan menjadi bukti sesi terpakai.",
    "## MoovPass yang diwakilkan\n\nMoovPass PARTNER memerlukan entitlement Website/MoovPass induk dan `MANAGE_MOOVPASS` cawangan. Bundled pass boleh dikeluarkan apabila pendaftaran disahkan berdasarkan bilangan sesi kursus. Untuk top-up, semak pelajar, kad, sesi, harga, invois dan pembayaran; jangan tambah sesi sebelum syarat kelulusan dipenuhi. Sejarah imbasan menjadi bukti sesi digunakan."
  ),
  "partner-certificates-and-month-end": i18n(
    "## Checklist cuối tháng mở rộng\n\nNgoài lớp, lịch, học viên và chứng chỉ, cần rà công nợ, giao dịch chờ đối soát, hóa đơn, yêu cầu nạp MoovPass, payroll đang chờ root và nội dung dịch thuật cần duyệt. `MANAGE_CERTIFICATES` dùng để cấp hoặc thu hồi chứng chỉ; `MANAGE_CERTIFICATE_TEMPLATES` là quyền riêng để quản lý mẫu.",
    "## Expanded month-end checklist\n\nIn addition to classes, schedules, students, and certificates, review receivables, unreconciled transactions, invoices, MoovPass top-ups, payroll awaiting root, and translations awaiting review. `MANAGE_CERTIFICATES` issues or revokes certificates; `MANAGE_CERTIFICATE_TEMPLATES` separately manages templates.",
    "## 扩展月末清单\n\n除班级、课表、学员和证书外，还要检查应收款、待对账交易、发票、MoovPass 充值、等待 root 的工资单以及待审核翻译。`MANAGE_CERTIFICATES` 用于发放或撤销证书；`MANAGE_CERTIFICATE_TEMPLATES` 是独立的模板管理权限。",
    "## เช็กลิสต์สิ้นเดือนแบบขยาย\n\nนอกจากคลาส ตาราง นักเรียน และใบรับรอง ให้ตรวจ receivables ธุรกรรมที่ยังไม่กระทบยอด invoice MoovPass top-up payroll ที่รอ root และคำแปลที่รอตรวจ `MANAGE_CERTIFICATES` ใช้ออกหรือถอนใบรับรอง ส่วน `MANAGE_CERTIFICATE_TEMPLATES` แยกสำหรับจัดการแม่แบบ",
    "## Checklist akhir bulan yang diperluas\n\nSelain kelas, jadwal, siswa, dan sertifikat, periksa receivables, transaksi belum direkonsiliasi, invoice, top-up MoovPass, payroll menunggu root, dan terjemahan menunggu review. `MANAGE_CERTIFICATES` menerbitkan atau mencabut sertifikat; `MANAGE_CERTIFICATE_TEMPLATES` terpisah untuk templat.",
    "## Senarai akhir bulan diperluas\n\nSelain kelas, jadual, pelajar dan sijil, semak receivables, transaksi belum direkonsiliasi, invois, top-up MoovPass, payroll menunggu root dan terjemahan menunggu semakan. `MANAGE_CERTIFICATES` mengeluarkan atau menarik sijil; `MANAGE_CERTIFICATE_TEMPLATES` berasingan untuk templat."
  ),
};

function option(key, text, correct = false) { return { key, text, correct }; }
function q(question, correct, wrong1, wrong2, wrong3, explanation) {
  return { question, options: [option("A", correct, true), option("B", wrong1), option("C", wrong2), option("D", wrong3)], explanation };
}

const extraQuestions = {
  "partner-branch-scope-and-delegation": q(
    i18n("PARTNER dưới CENTER thường muốn quản lý MoovPass cần gì?", "What does a PARTNER under a regular CENTER need to manage MoovPass?", "普通 CENTER 下的 PARTNER 管理 MoovPass 需要什么？", "PARTNER ใต้ CENTER ปกติต้องมีอะไรเพื่อจัดการ MoovPass?", "Apa syarat PARTNER di bawah CENTER biasa untuk mengelola MoovPass?", "Apa syarat PARTNER di bawah CENTER biasa untuk mengurus MoovPass?"),
    i18n("CENTER có Website add-on và chi nhánh có MANAGE_MOOVPASS", "CENTER Website add-on plus branch MANAGE_MOOVPASS", "CENTER 有 Website add-on，且分校有 MANAGE_MOOVPASS", "CENTER มี Website add-on และสาขามี MANAGE_MOOVPASS", "CENTER punya Website add-on dan cabang punya MANAGE_MOOVPASS", "CENTER mempunyai Website add-on dan cawangan mempunyai MANAGE_MOOVPASS"),
    i18n("Chỉ cần role PARTNER", "Only the PARTNER role", "只需要 PARTNER 角色", "มีแค่ role PARTNER", "Cukup role PARTNER", "Cukup role PARTNER"),
    i18n("Chỉ cần Website add-on", "Only the Website add-on", "只需要 Website add-on", "มีแค่ Website add-on", "Cukup Website add-on", "Cukup Website add-on"),
    i18n("Chỉ cần biết URL", "Only knowing the URL", "只需知道 URL", "แค่รู้ URL", "Cukup tahu URL", "Cukup tahu URL"),
    i18n("Phải có cả entitlement của tenant cha và capability của chi nhánh.", "Both parent entitlement and branch capability are required.", "必须同时具备父租户 entitlement 和分校 capability。", "ต้องมีทั้ง entitlement ของ tenant แม่และ capability ของสาขา", "Entitlement induk dan capability cabang sama-sama wajib.", "Entitlement induk dan capability cawangan kedua-duanya wajib.")
  ),
  "partner-revenue-invoices-and-payroll": q(
    i18n("Quyền nào cho phép PARTNER kết nối cổng thanh toán riêng?", "Which capability lets PARTNER connect its own payment provider?", "哪个 capability 允许 PARTNER 连接自己的支付网关？", "capability ใดให้ PARTNER เชื่อม payment provider ของตน?", "Capability mana yang mengizinkan PARTNER menghubungkan payment provider sendiri?", "Capability mana membenarkan PARTNER menyambung payment provider sendiri?"),
    i18n("MANAGE_PAYMENT_PROVIDER", "MANAGE_PAYMENT_PROVIDER", "MANAGE_PAYMENT_PROVIDER", "MANAGE_PAYMENT_PROVIDER", "MANAGE_PAYMENT_PROVIDER", "MANAGE_PAYMENT_PROVIDER"),
    i18n("MANAGE_BANK_ACCOUNTS", "MANAGE_BANK_ACCOUNTS", "MANAGE_BANK_ACCOUNTS", "MANAGE_BANK_ACCOUNTS", "MANAGE_BANK_ACCOUNTS", "MANAGE_BANK_ACCOUNTS"),
    i18n("MANAGE_REPORTS", "MANAGE_REPORTS", "MANAGE_REPORTS", "MANAGE_REPORTS", "MANAGE_REPORTS", "MANAGE_REPORTS"),
    i18n("PREPARE_BRANCH_PAYROLL", "PREPARE_BRANCH_PAYROLL", "PREPARE_BRANCH_PAYROLL", "PREPARE_BRANCH_PAYROLL", "PREPARE_BRANCH_PAYROLL", "PREPARE_BRANCH_PAYROLL"),
    i18n("Cổng thanh toán và tài khoản ngân hàng là hai quyền độc lập.", "Payment providers and bank accounts use separate capabilities.", "支付网关与银行账户使用独立权限。", "payment provider และบัญชีธนาคารใช้สิทธิ์แยกกัน", "Payment provider dan rekening bank memakai capability terpisah.", "Payment provider dan akaun bank menggunakan capability berasingan.")
  ),
};

export function applyPartnerCurrentCorrections(course) {
  for (const chapter of course.chapters) {
    for (const lesson of chapter.lessons) {
      const update = updates[lesson.slug];
      if (!update) continue;
      for (const lang of LANGS) lesson.content[lang] = `${lesson.content[lang]}\n\n${update[lang]}`;
    }
    const extra = extraQuestions[chapter.slug];
    if (extra) chapter.quiz.questions.push(extra);
  }
  return course;
}
