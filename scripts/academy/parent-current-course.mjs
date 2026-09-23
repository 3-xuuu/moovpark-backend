// Nâng khóa PARENT 6 video (2026-08) lên luồng Family hiện hành 7 video.
// Các chapter học tập/lịch/chat được giữ nguyên; chỉ bổ sung hoặc thay phần đã đổi.
const LANGS = ["vi", "en", "zh", "th", "id", "ms"];
const i18n = (vi, en, zh, th, id, ms) => ({ vi, en, zh, th, id, ms });

const practiceLabel = i18n("Mở app Family", "Open Family app", "打开 Family 应用", "เปิดแอป Family", "Buka aplikasi Family", "Buka aplikasi Family");

function content(title, body) {
  const heading = { vi: "### Quy trình hiện tại", en: "### Current workflow", zh: "### 当前流程", th: "### ขั้นตอนปัจจุบัน", id: "### Alur saat ini", ms: "### Aliran semasa" };
  return Object.fromEntries(LANGS.map((lang) => [lang, `## ${title[lang]}\n\n${heading[lang]}\n\n${body[lang]}`]));
}
function option(key, text, correct = false) { return { key, text, correct }; }
function question(prompt, right, b, c, d, explanation) {
  return {
    question: prompt,
    options: [option("A", right, true), option("B", b), option("C", c), option("D", d)],
    explanation: Object.fromEntries(LANGS.map((lang) => [lang, `${explanation[lang]} ${prompt[lang]}`])),
  };
}

const registrationTitle = i18n(
  "Đăng ký lớp và chọn gói học phí", "Browse classes and choose a tuition plan", "浏览班级并选择学费方案",
  "ค้นหาคลาสและเลือกแพ็กค่าเรียน", "Mencari kelas dan memilih paket biaya", "Mencari kelas dan memilih pelan yuran",
);
const registrationBody = i18n(
  "Từ Trang chủ, mở Đăng ký lớp và chọn đúng con. Đọc tên lớp, giáo viên, số buổi, sức chứa và trạng thái còn chỗ trước khi gửi đơn. Các gói học phí niêm yết bên dưới lớp cho biết tên gói và số tiền; nếu chưa có gói, dòng “giá chưa xác định” không có nghĩa là miễn phí. Chạm Đăng ký một lần rồi chờ trạng thái Đã đăng ký. Đây là đơn gửi trung tâm xử lý, chưa phải xác nhận nhập học hoặc xác nhận đã thanh toán. Nếu gia đình có nhiều con, đổi bộ lọc và kiểm lại tên con trước mỗi đơn.",
  "From Home, open Class registration and select the correct child. Check class, teacher, sessions, capacity, availability, and listed tuition plans. “Price to be confirmed” does not mean free. Submit once and wait for Applied. The request still needs center processing and is not proof of enrollment or payment.",
  "从首页打开班级报名并选择正确的孩子。检查班级、教师、课次数、容量、余位和学费方案。“价格待定”不代表免费。只提交一次并等待“已报名”；该请求仍需中心处理，并不表示已入学或已付款。",
  "จากหน้าแรกเปิดสมัครคลาสและเลือกบุตรให้ถูก ตรวจคลาส ครู จำนวนคาบ ความจุ ที่ว่าง และแพ็กค่าเรียน “รอยืนยันราคา” ไม่ได้แปลว่าฟรี ส่งครั้งเดียวและรอสถานะสมัครแล้ว คำขอยังต้องให้ศูนย์ดำเนินการและไม่ใช่หลักฐานว่าชำระแล้ว",
  "Dari Beranda, buka Pendaftaran kelas dan pilih anak yang benar. Periksa kelas, guru, sesi, kapasitas, ketersediaan, dan paket biaya. “Harga belum ditentukan” bukan berarti gratis. Kirim sekali dan tunggu status Sudah mendaftar; permintaan masih diproses pusat dan bukan bukti pembayaran.",
  "Dari Laman utama, buka Pendaftaran kelas dan pilih anak yang betul. Semak kelas, guru, sesi, kapasiti, kekosongan dan pelan yuran. “Harga belum ditentukan” bukan bermakna percuma. Hantar sekali dan tunggu status Sudah mendaftar; permintaan masih diproses pusat dan bukan bukti pembayaran.",
);

function registrationQuiz() {
  const commonExplain = i18n("Kiểm đúng con, lớp và giá trước khi gửi đơn.", "Check child, class, and price before applying.", "提交前核对孩子、班级和价格。", "ตรวจบุตร คลาส และราคาก่อนสมัคร", "Periksa anak, kelas, dan harga sebelum mendaftar.", "Semak anak, kelas dan harga sebelum mendaftar.");
  return { questions: [
    question(i18n("Trước khi đăng ký lớp cần kiểm gì?", "What should be checked before applying?", "报名前应检查什么？", "ก่อนสมัครต้องตรวจอะไร?", "Apa yang dicek sebelum mendaftar?", "Apa yang disemak sebelum mendaftar?"), i18n("Đúng con, lớp, số buổi, chỗ trống và gói học phí", "Child, class, sessions, availability, and tuition plan", "孩子、班级、课次数、余位和学费方案", "บุตร คลาส จำนวนคาบ ที่ว่าง และแพ็กค่าเรียน", "Anak, kelas, sesi, ketersediaan, dan paket biaya", "Anak, kelas, sesi, kekosongan dan pelan yuran"), i18n("Mật khẩu giáo viên", "Teacher password", "教师密码", "รหัสครู", "Password guru", "Kata laluan guru"), i18n("Lương nhân viên", "Staff payroll", "员工工资", "เงินเดือนพนักงาน", "Payroll staf", "Payroll staf"), i18n("Dữ liệu con khác", "Another child's data", "其他孩子资料", "ข้อมูลเด็กอื่น", "Data anak lain", "Data anak lain"), commonExplain),
    question(i18n("Lớp chưa có gói học phí nghĩa là gì?", "What does a class without a tuition plan mean?", "班级没有学费方案意味着什么？", "คลาสไม่มีแพ็กค่าเรียนหมายถึงอะไร?", "Apa arti kelas tanpa paket biaya?", "Apa maksud kelas tanpa pelan yuran?"), i18n("Giá chưa được niêm yết, cần chờ trung tâm", "Price is not listed yet; wait for the center", "价格尚未公布，需要等待中心", "ยังไม่ประกาศราคา ต้องรอศูนย์", "Harga belum dipublikasikan; tunggu pusat", "Harga belum diterbitkan; tunggu pusat"), i18n("Chắc chắn miễn phí", "It is definitely free", "一定免费", "ฟรีแน่นอน", "Pasti gratis", "Pasti percuma"), i18n("Đã thanh toán", "Already paid", "已付款", "จ่ายแล้ว", "Sudah dibayar", "Sudah dibayar"), i18n("Lớp đã hủy", "Class is cancelled", "班级已取消", "คลาสยกเลิก", "Kelas dibatalkan", "Kelas dibatalkan"), commonExplain),
    question(i18n("Trạng thái Đã đăng ký xác nhận điều gì?", "What does Applied confirm?", "“已报名”确认什么？", "สถานะสมัครแล้วหมายถึงอะไร?", "Apa yang dikonfirmasi status Sudah mendaftar?", "Apa yang disahkan status Sudah mendaftar?"), i18n("Đơn đã được gửi để trung tâm xử lý", "The request was sent for center processing", "请求已发送给中心处理", "ส่งคำขอให้ศูนย์ดำเนินการแล้ว", "Permintaan sudah dikirim untuk diproses pusat", "Permintaan sudah dihantar untuk diproses pusat"), i18n("Đã thanh toán đủ", "Payment is complete", "已全额付款", "จ่ายครบแล้ว", "Pembayaran selesai", "Pembayaran selesai"), i18n("Đã được cấp chứng chỉ", "Certificate was issued", "已发证书", "ได้ใบรับรองแล้ว", "Sertifikat diterbitkan", "Sijil dikeluarkan"), i18n("Đã có mặt mọi buổi", "All sessions attended", "已参加所有课次", "เข้าเรียนทุกคาบ", "Hadir semua sesi", "Hadir semua sesi"), commonExplain),
    question(i18n("Nếu nút báo lớp đầy thì nên làm gì?", "What should parents do when a class is full?", "班级已满时怎么办？", "ถ้าคลาสเต็มควรทำอย่างไร?", "Apa yang dilakukan saat kelas penuh?", "Apa dibuat apabila kelas penuh?"), i18n("Chọn lớp khác hoặc hỏi trung tâm", "Choose another class or contact the center", "选择其他班级或联系中心", "เลือกคลาสอื่นหรือติดต่อศูนย์", "Pilih kelas lain atau hubungi pusat", "Pilih kelas lain atau hubungi pusat"), i18n("Bấm liên tục", "Tap repeatedly", "反复点击", "กดซ้ำ", "Tekan berulang", "Tekan berulang"), i18n("Đổi dữ liệu con", "Change child data", "修改孩子资料", "เปลี่ยนข้อมูลบุตร", "Ubah data anak", "Ubah data anak"), i18n("Tự sửa sức chứa", "Edit capacity", "自行修改容量", "แก้ความจุเอง", "Ubah kapasitas", "Ubah kapasiti"), commonExplain),
    question(i18n("Gia đình có nhiều con phải làm gì trước khi gửi đơn?", "What should a family with multiple children do first?", "多孩家庭提交前应做什么？", "ครอบครัวมีหลายคนต้องทำอะไรก่อนส่ง?", "Apa yang dilakukan keluarga dengan beberapa anak?", "Apa dibuat keluarga dengan beberapa anak?"), i18n("Chọn và kiểm lại đúng tên con", "Select and recheck the correct child", "选择并再次核对正确孩子", "เลือกและตรวจชื่อบุตรให้ถูก", "Pilih dan cek ulang anak yang benar", "Pilih dan semak semula anak yang betul"), i18n("Dùng con đầu tiên", "Always use the first child", "总用第一个孩子", "ใช้คนแรกเสมอ", "Selalu gunakan anak pertama", "Sentiasa guna anak pertama"), i18n("Gửi cho mọi con", "Apply for every child", "为所有孩子提交", "สมัครให้ทุกคน", "Daftar semua anak", "Daftar semua anak"), i18n("Bỏ qua tên", "Ignore the name", "忽略姓名", "ไม่ดูชื่อ", "Abaikan nama", "Abaikan nama"), commonExplain),
    question(i18n("Có nên bấm Đăng ký nhiều lần khi đang tải không?", "Should Apply be tapped repeatedly while loading?", "加载时应重复点击报名吗？", "ควรกดสมัครซ้ำตอนกำลังโหลดไหม?", "Bolehkah menekan Daftar berulang saat memuat?", "Patutkah tekan Daftar berulang semasa memuat?"), i18n("Không, gửi một lần và chờ trạng thái", "No, submit once and wait", "不，应提交一次并等待", "ไม่ ส่งครั้งเดียวแล้วรอ", "Tidak, kirim sekali dan tunggu", "Tidak, hantar sekali dan tunggu"), i18n("Có, để nhanh hơn", "Yes, to make it faster", "可以，会更快", "ได้ เพื่อให้เร็ว", "Ya, agar lebih cepat", "Ya, supaya lebih cepat"), i18n("Đóng app ngay", "Close the app", "立即关闭应用", "ปิดแอปทันที", "Tutup aplikasi", "Tutup aplikasi"), i18n("Đổi mật khẩu", "Change password", "修改密码", "เปลี่ยนรหัส", "Ubah password", "Tukar kata laluan"), commonExplain),
  ]};
}

const financeTitle = i18n("Học phí, MoovPass và đánh giá", "Tuition, MoovPass, and reviews", "学费、MoovPass 与评价", "ค่าเรียน MoovPass และรีวิว", "Biaya belajar, MoovPass, dan ulasan", "Yuran, MoovPass dan ulasan");
const financeBody = i18n(
  "Mở Học phí từ Trang chủ để xem đúng con, lớp, gói, số tiền và hạn trả. Có hai cách thanh toán thật: mở checkout online của cổng thanh toán, hoặc chọn Chuyển khoản để xem tài khoản/QR/nội dung, tải ảnh chứng từ và thông tin người gửi. Mở checkout chưa có nghĩa đã trả; chỉ trạng thái do hệ thống xác nhận mới là kết quả. Chứng từ Pending phải chờ trung tâm duyệt và không trả lại lần nữa; nếu Rejected, đọc lý do rồi nộp lại đúng. Trong Ví, số dư Poin và bốn nút nhanh không phải luồng học phí. Danh sách thẻ MoovPass cho phép xem lượt, lịch sử và gửi top-up; kiểm báo giá, số buổi, hóa đơn và trạng thái trước khi thanh toán. Không có lượt mới cho tới khi yêu cầu đủ điều kiện. Chỉ gửi đánh giá sau trải nghiệm thật.",
  "Open Tuition from Home to check child, class, plan, amount, and due date. Pay through the hosted checkout or manual transfer with bank/QR/reference and proof. Opening checkout is not payment confirmation; wait for system status. A pending proof must be reviewed and must not be paid again. Wallet Poin and its static quick buttons are separate from tuition. In MoovPass cards, review balance, history, quote, requested sessions, invoice, and status before paying a top-up. Sessions are not added before approval conditions are met. Review only real experiences.",
  "从首页打开学费，核对孩子、班级、方案、金额和期限。可通过托管 checkout 或银行转账并上传凭证付款。打开 checkout 不等于付款成功，必须等待系统状态。凭证待审核时不要重复付款；被拒绝时先阅读原因。钱包 Poin 与静态快捷按钮不同于学费。MoovPass 卡中应查看次数、历史、报价、充值次数、发票和状态；满足审批条件前不会增加次数。只对真实体验评价。",
  "เปิดค่าเรียนจากหน้าแรก ตรวจบุตร คลาส แพ็ก ยอด และกำหนดชำระ จ่ายผ่าน checkout หรือโอนธนาคารพร้อมหลักฐาน การเปิด checkout ไม่ใช่การยืนยันว่าจ่ายแล้ว ต้องรอสถานะระบบ หลักฐาน Pending ห้ามจ่ายซ้ำ ถ้า Rejected ให้อ่านเหตุผล Wallet Poin และปุ่มลัดแบบคงที่แยกจากค่าเรียน ใน MoovPass ให้ตรวจยอด ประวัติ ราคา จำนวนเติม invoice และสถานะก่อนจ่าย จะยังไม่เพิ่มครั้งจนผ่านเงื่อนไข รีวิวเฉพาะประสบการณ์จริง",
  "Buka Biaya belajar dari Beranda dan cek anak, kelas, paket, nominal, serta jatuh tempo. Bayar lewat checkout atau transfer manual dengan rekening/QR/referensi dan bukti. Membuka checkout bukan konfirmasi pembayaran; tunggu status sistem. Bukti Pending harus ditinjau dan jangan bayar ulang. Wallet Poin serta tombol cepat statis terpisah dari biaya belajar. Pada kartu MoovPass, cek saldo sesi, riwayat, penawaran, jumlah top-up, invoice, dan status sebelum membayar. Sesi belum bertambah sebelum syarat persetujuan terpenuhi. Kirim ulasan dari pengalaman nyata.",
  "Buka Yuran dari Laman utama dan semak anak, kelas, pelan, jumlah serta tarikh akhir. Bayar melalui checkout atau pindahan manual dengan akaun/QR/rujukan dan bukti. Membuka checkout bukan pengesahan pembayaran; tunggu status sistem. Bukti Pending mesti disemak dan jangan bayar semula. Wallet Poin serta butang pantas statik berasingan daripada yuran. Pada kad MoovPass, semak baki sesi, sejarah, sebut harga, jumlah top-up, invois dan status sebelum membayar. Sesi belum ditambah sebelum syarat kelulusan dipenuhi. Hantar ulasan berdasarkan pengalaman sebenar.",
);

function append(lesson, extra) {
  for (const lang of LANGS) lesson.content[lang] += `\n\n${extra[lang]}`;
}

export function upgradeParentCourse(course) {
  course.title = i18n("Dùng Moov Family mỗi ngày", "Using Moov Family every day", "每天使用 Moov Family", "ใช้ Moov Family ทุกวัน", "Menggunakan Moov Family setiap hari", "Menggunakan Moov Family setiap hari");
  course.summary = i18n("Kích hoạt tài khoản, đăng ký lớp, theo dõi học tập, thanh toán và liên lạc an toàn với trung tâm.", "Activate the account, register for classes, follow learning, pay, and communicate safely with the center.", "激活账号、报名班级、跟踪学习、安全付款并与中心沟通。", "เปิดบัญชี สมัครคลาส ติดตามการเรียน ชำระเงิน และสื่อสารกับศูนย์อย่างปลอดภัย", "Aktivasi akun, daftar kelas, ikuti belajar, bayar, dan berkomunikasi aman dengan pusat.", "Aktifkan akaun, daftar kelas, ikuti pembelajaran, bayar dan berkomunikasi dengan pusat secara selamat.");

  const account = course.chapters[0].lessons[0];
  append(account, i18n(
    "## Kích hoạt trước lần đăng nhập đầu\n\nTài khoản mới không có mật khẩu mặc định. Nếu nhận link email, mở link và đặt mật khẩu. Nếu trung tâm cấp activation code, mở Kích hoạt tài khoản, nhập thông tin nhận diện, mã, mật khẩu mới và xác nhận. Mã sai/hết hạn cần gửi lại theo luồng chính thức; không nhờ nhân viên đọc hoặc đặt hộ mật khẩu. Có thể cài app dạng PWA; Android/Chromium dùng nút Cài đặt, iOS dùng Add to Home Screen.",
    "## Activate before first sign-in\n\nNew accounts have no default password. Use the email link or open Account activation with the identifier and activation code, then set and confirm a new password. Resend through the official flow if needed. The app can also be installed as a PWA; Chromium uses Install and iOS uses Add to Home Screen.",
    "## 首次登录前激活\n\n新账号没有默认密码。使用邮件链接，或在账号激活页输入身份信息和 activation code，再设置并确认新密码。需要时通过官方流程重新发送。应用可作为 PWA 安装；Chromium 使用“安装”，iOS 使用 Add to Home Screen。",
    "## เปิดบัญชีก่อนเข้าสู่ระบบครั้งแรก\n\nบัญชีใหม่ไม่มีรหัสเริ่มต้น ใช้ลิงก์อีเมลหรือหน้าเปิดบัญชีพร้อมข้อมูลและ activation code แล้วตั้งรหัสใหม่ หากจำเป็นให้ส่งรหัสใหม่ผ่านระบบ แอปติดตั้งเป็น PWA ได้; Chromium ใช้ Install และ iOS ใช้ Add to Home Screen",
    "## Aktivasi sebelum masuk pertama\n\nAkun baru tidak punya password default. Gunakan tautan email atau halaman Aktivasi dengan identitas dan activation code, lalu buat password baru. Kirim ulang lewat alur resmi bila perlu. Aplikasi dapat dipasang sebagai PWA; Chromium memakai Install dan iOS memakai Add to Home Screen.",
    "## Aktifkan sebelum log masuk pertama\n\nAkaun baharu tiada kata laluan lalai. Gunakan pautan e-mel atau halaman Pengaktifan dengan identiti dan activation code, kemudian tetapkan kata laluan baharu. Hantar semula melalui aliran rasmi jika perlu. Aplikasi boleh dipasang sebagai PWA; Chromium guna Install dan iOS guna Add to Home Screen."
  ));

  const registrationChapter = {
    slug: "parent-class-registration-and-tuition-plans",
    title: registrationTitle,
    lessons: [{ slug: "parent-class-registration-and-tuition-plans", title: registrationTitle, lessonType: "VIDEO", content: content(registrationTitle, registrationBody), practicePath: "https://family.moovpark.com/?screen=class-browse", practiceLabel, durationSec: 330 }],
    quiz: registrationQuiz(),
  };
  course.chapters.splice(1, 0, registrationChapter);

  const financeChapter = course.chapters.find((c) => c.slug === "parent-moovpass-wallet-and-reviews");
  financeChapter.slug = "parent-tuition-moovpass-and-reviews";
  financeChapter.title = financeTitle;
  financeChapter.lessons[0] = { ...financeChapter.lessons[0], slug: "parent-tuition-moovpass-and-reviews", title: financeTitle, content: content(financeTitle, financeBody), practicePath: "https://family.moovpark.com/?screen=tuition-payments", durationSec: 480 };
  financeChapter.quiz.questions.push(question(
    i18n("Mở checkout thanh toán có nghĩa là đã trả thành công chưa?", "Does opening checkout mean payment succeeded?", "打开 checkout 是否代表付款成功？", "เปิด checkout แปลว่าจ่ายสำเร็จแล้วไหม?", "Apakah membuka checkout berarti pembayaran berhasil?", "Adakah membuka checkout bermakna pembayaran berjaya?"),
    i18n("Chưa, phải chờ trạng thái xác nhận của hệ thống", "No, wait for system confirmation", "不是，必须等待系统确认", "ยัง ต้องรอสถานะยืนยันจากระบบ", "Belum, tunggu konfirmasi sistem", "Belum, tunggu pengesahan sistem"),
    i18n("Có, ngay khi tab mở", "Yes, as soon as it opens", "是，页面打开即成功", "ใช่ ทันทีที่เปิด", "Ya, begitu terbuka", "Ya, sebaik dibuka"),
    i18n("Có nếu chụp màn hình", "Yes if a screenshot is taken", "截图即可", "ใช่ถ้าถ่ายภาพ", "Ya jika mengambil screenshot", "Ya jika ambil tangkapan skrin"),
    i18n("Có nếu đóng app", "Yes if the app is closed", "关闭应用即可", "ใช่ถ้าปิดแอป", "Ya jika aplikasi ditutup", "Ya jika aplikasi ditutup"),
    i18n("Webhook/trạng thái hệ thống mới là nguồn xác nhận thanh toán.", "System status/webhook is the payment source of truth.", "系统状态/webhook 才是付款依据。", "สถานะระบบ/webhook คือแหล่งยืนยัน", "Status sistem/webhook adalah sumber kebenaran pembayaran.", "Status sistem/webhook ialah sumber pengesahan pembayaran.")
  ));

  const notify = course.chapters.find((c) => c.slug === "parent-notifications-assistant-and-security")?.lessons[0];
  append(notify, i18n(
    "## Thông báo và lời mời thời gian thực\n\nChuông hiển thị badge chưa đọc; có thể đánh dấu từng tin hoặc tất cả đã đọc. Khi app đang mở, thông báo mới có toast và lớp đang Live có banner Vào xem. Khi app đóng, Web Push chỉ hoạt động sau khi phụ huynh cho phép. AI chỉ hướng dẫn và giải thích; học phí, điểm danh, lịch và hồ sơ phải kiểm trên màn gốc hoặc xác nhận với trung tâm.",
    "## Realtime notifications and invites\n\nThe bell shows unread count and supports marking one or all as read. While open, the app shows toasts and a Watch banner for a live class; with permission, Web Push works when closed. AI provides guidance only; verify tuition, attendance, schedule, and records on their source screens or with the center.",
    "## 实时通知与邀请\n\n铃铛显示未读数，可标记一条或全部已读。应用打开时会显示 toast 和 Live 观看横幅；授权后，应用关闭时可接收 Web Push。AI 仅提供指引；学费、考勤、课表和档案必须在原始页面或向中心确认。",
    "## การแจ้งเตือนและคำเชิญแบบ realtime\n\nกระดิ่งแสดงจำนวนยังไม่อ่านและทำเครื่องหมายทีละรายการหรือทั้งหมดได้ ขณะเปิดแอปมี toast และแบนเนอร์ดู Live; เมื่ออนุญาต Web Push ทำงานตอนปิดแอป AI ใช้แนะนำเท่านั้น ค่าเรียน การเข้าเรียน ตาราง และข้อมูลต้องตรวจที่หน้าต้นทางหรือกับศูนย์",
    "## Notifikasi dan undangan realtime\n\nLonceng menampilkan jumlah belum dibaca dan dapat menandai satu atau semua. Saat aplikasi terbuka ada toast dan banner Tonton untuk kelas Live; dengan izin, Web Push bekerja saat aplikasi tertutup. AI hanya memberi panduan; verifikasi biaya, kehadiran, jadwal, dan data pada layar sumber atau pusat.",
    "## Notifikasi dan jemputan realtime\n\nLoceng memaparkan jumlah belum dibaca dan boleh menanda satu atau semua. Semasa aplikasi dibuka ada toast dan banner Tonton untuk kelas Live; dengan izin, Web Push berfungsi semasa aplikasi ditutup. AI hanya memberi panduan; sahkan yuran, kehadiran, jadual dan rekod pada skrin sumber atau pusat."
  ));
  return course;
}
