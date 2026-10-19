const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

const i18n = (vi, en, zh, th, id, ms) => ({ vi, en, zh, th, id, ms });

const practiceLabel = i18n(
  "Mở màn hình thực hành",
  "Open practice screen",
  "打开练习页面",
  "เปิดหน้าฝึกปฏิบัติ",
  "Buka layar latihan",
  "Buka skrin latihan",
);

const focusHeading = i18n("Thông tin cần nhìn", "What to check", "需要查看的信息", "ข้อมูลที่ต้องดู", "Informasi yang perlu dilihat", "Maklumat yang perlu dilihat");
const processHeading = i18n("Quy trình thao tác", "Operating steps", "操作步骤", "ขั้นตอนการทำงาน", "Langkah kerja", "Langkah kerja");
const avoidHeading = i18n("Lỗi cần tránh", "Mistake to avoid", "需要避免的错误", "ข้อผิดพลาดที่ควรหลีกเลี่ยง", "Kesalahan yang perlu dihindari", "Kesilapan yang perlu dielakkan");

function content(title, intro, focus, flow, avoid) {
  return Object.fromEntries(LANGS.map((lang) => [
    lang,
    [
      `## ${title[lang]}`,
      "",
      intro[lang],
      "",
      `### ${focusHeading[lang]}`,
      "",
      focus[lang],
      "",
      `### ${processHeading[lang]}`,
      "",
      flow[lang].map((step) => `- ${step}`).join("\n"),
      "",
      `### ${avoidHeading[lang]}`,
      "",
      avoid[lang],
    ].join("\n"),
  ]));
}

function lesson(slug, title, practicePath, intro, focus, flow, avoid, durationSec) {
  return {
    slug,
    title,
    lessonType: "VIDEO",
    content: content(title, intro, focus, flow, avoid),
    practicePath,
    practiceLabel,
    durationSec,
  };
}

function option(key, text, correct = false) {
  return { key, text, correct };
}

function question(prompt, correct, wrong1, wrong2, wrong3, explanation) {
  return {
    question: prompt,
    options: [option("A", correct, true), option("B", wrong1), option("C", wrong2), option("D", wrong3)],
    explanation: Object.fromEntries(LANGS.map((lang) => [lang, `${explanation[lang]} ${prompt[lang]}`])),
  };
}

const wrong = {
  payrollFinal: i18n("Tự duyệt lương cuối cùng", "Approve final salary alone", "自行最终批准工资", "อนุมัติเงินเดือนสุดท้ายเอง", "Menyetujui gaji akhir sendiri", "Meluluskan gaji akhir sendiri"),
  invoiceGuess: i18n("Đoán số tiền còn thiếu", "Guess the missing amount", "猜测缺少金额", "เดายอดเงินที่ขาด", "Menebak nominal yang kurang", "Meneka jumlah yang kurang"),
  delete: i18n("Xóa dữ liệu để làm lại", "Delete data and start over", "删除资料后重做", "ลบข้อมูลแล้วทำใหม่", "Menghapus data lalu mulai ulang", "Memadam data lalu mula semula"),
  otherBranch: i18n("Sửa dữ liệu chi nhánh khác", "Edit another branch's data", "修改其他分校资料", "แก้ข้อมูลสาขาอื่น", "Mengubah data cabang lain", "Mengubah data cawangan lain"),
  password: i18n("Hỏi mật khẩu của phụ huynh", "Ask for a parent's password", "询问家长密码", "ขอรหัสผ่านผู้ปกครอง", "Meminta kata sandi orang tua", "Meminta kata laluan ibu bapa"),
  recruitAny: i18n("Tuyển người ngoài phần việc được giao", "Recruit outside assigned work", "招聘超出分工范围的人员", "รับสมัครนอกงานที่ได้รับมอบหมาย", "Merekrut di luar tugas yang diberikan", "Merekrut di luar tugas yang diberi"),
  publishAll: i18n("Gửi thông báo cho toàn bộ hệ thống", "Send notices to everyone", "向所有人发送通知", "ส่งประกาศถึงทุกคน", "Mengirim pemberitahuan ke semua orang", "Menghantar notis kepada semua orang"),
  fakeButton: i18n("Làm theo nút không thấy trên màn hình", "Follow a button that is not visible", "操作页面上看不到的按钮", "ทำตามปุ่มที่มองไม่เห็นบนหน้า", "Mengikuti tombol yang tidak terlihat", "Mengikut butang yang tidak kelihatan"),
  guess: i18n("Tự đoán thông tin rồi lưu", "Guess the information and save it", "猜测资料后保存", "เดาข้อมูลแล้วบันทึก", "Menebak informasi lalu menyimpan", "Meneka maklumat lalu menyimpan"),
};

const explain = {
  branch: i18n(
    "Đáp án đúng giúp quản lý chi nhánh làm đúng phần việc được giao, đọc đúng dữ liệu chi nhánh và chuyển việc ngoài quyền cho người phụ trách.",
    "The correct answer helps branch managers work within assigned duties, read branch data correctly, and hand off work outside their authority.",
    "正确答案帮助分校管理者在分工范围内工作，正确读取分校资料，并把超出权限的事项交给负责人。",
    "คำตอบที่ถูกช่วยให้ผู้จัดการสาขาทำงานในหน้าที่ที่ได้รับ อ่านข้อมูลสาขาให้ถูก และส่งต่องานนอกสิทธิ์ให้ผู้รับผิดชอบ",
    "Jawaban benar membantu manajer cabang bekerja sesuai tugas, membaca data cabang dengan benar, dan menyerahkan hal di luar wewenang.",
    "Jawapan betul membantu pengurus cawangan bekerja ikut tugas, membaca data cawangan dengan betul dan menyerahkan hal di luar kuasa.",
  ),
  product: i18n(
    "Đáp án đúng giúp chi nhánh mở lớp dễ vận hành: chương trình rõ, khóa đúng, lớp đủ thông tin, giáo viên và lịch được kiểm trước.",
    "The correct answer helps the branch open classes that run well: clear programs, correct courses, enough class details, and checked teachers and schedules.",
    "正确答案帮助分校开设易运营的班级：项目清楚、课程正确、班级信息完整，并提前检查教师和课表。",
    "คำตอบที่ถูกช่วยให้สาขาเปิดคลาสที่เดินงานง่าย: โปรแกรมชัด คอร์สถูก ข้อมูลคลาสครบ และตรวจครูกับตารางก่อน",
    "Jawaban benar membantu cabang membuka kelas yang mudah dijalankan: program jelas, kursus tepat, detail kelas cukup, guru dan jadwal dicek.",
    "Jawapan betul membantu cawangan membuka kelas yang mudah dijalankan: program jelas, kursus tepat, butiran kelas cukup, guru dan jadual disemak.",
  ),
  student: i18n(
    "Đáp án đúng giữ dữ liệu học viên sạch: đăng ký đúng, hồ sơ đúng, điểm danh có căn cứ và sự kiện được theo dõi rõ.",
    "The correct answer keeps student data clean: correct registration, profile, evidence-based attendance, and clear event follow-up.",
    "正确答案保持学生资料清楚：报名正确、档案正确、考勤有依据，活动跟进清楚。",
    "คำตอบที่ถูกทำให้ข้อมูลนักเรียนสะอาด: สมัครถูก โปรไฟล์ถูก การเข้าเรียนมีหลักฐาน และติดตามกิจกรรมชัด",
    "Jawaban benar menjaga data siswa rapi: pendaftaran tepat, profil benar, absensi berdasar bukti, dan acara jelas.",
    "Jawapan betul menjaga data pelajar kemas: pendaftaran tepat, profil betul, kehadiran berdasarkan bukti dan acara jelas.",
  ),
  finance: i18n(
    "Đáp án đúng giúp đối soát tiền an toàn: dùng chứng từ, đọc đúng giao dịch, chuẩn bị lương nháp và chờ người có quyền duyệt cuối.",
    "The correct answer keeps money reconciliation safe: use evidence, read transactions correctly, prepare draft salary data, and wait for final approval.",
    "正确答案让对账更安全：使用凭证、正确读取交易、准备工资草稿，并等待最终审批。",
    "คำตอบที่ถูกทำให้การกระทบยอดเงินปลอดภัย: ใช้หลักฐาน อ่านธุรกรรมให้ถูก เตรียมร่างเงินเดือน และรอการอนุมัติสุดท้าย",
    "Jawaban benar menjaga rekonsiliasi uang aman: pakai bukti, baca transaksi tepat, siapkan draf gaji, dan tunggu persetujuan akhir.",
    "Jawapan betul menjaga rekonsiliasi wang selamat: guna bukti, baca transaksi tepat, sediakan draf gaji dan tunggu kelulusan akhir.",
  ),
  service: i18n(
    "Đáp án đúng giúp dùng phần được giao không vượt quyền: quản lý người, dịch vụ và thông báo theo đúng ranh giới chi nhánh.",
    "The correct answer uses delegated work without overreach: manage people, services, and notices within branch boundaries.",
    "正确答案帮助在授权范围内工作：按分校边界管理人员、服务和通知。",
    "คำตอบที่ถูกช่วยใช้งานที่ได้รับมอบหมายโดยไม่เกินสิทธิ์: จัดการคน บริการ และประกาศในขอบเขตสาขา",
    "Jawaban benar memakai tugas delegasi tanpa melewati wewenang: kelola orang, layanan, dan pemberitahuan dalam batas cabang.",
    "Jawapan betul menggunakan tugas wakilan tanpa melebihi kuasa: urus orang, perkhidmatan dan notis dalam batas cawangan.",
  ),
  quality: i18n(
    "Đáp án đúng giúp cuối tháng nhẹ hơn: đọc đánh giá, xem báo cáo, kiểm chứng chỉ và khóa lại các việc còn treo.",
    "The correct answer makes month-end easier: read reviews, check reports, verify certificates, and close pending items.",
    "正确答案让月末更轻松：阅读评价、查看报告、核验证书，并关闭未完成事项。",
    "คำตอบที่ถูกทำให้สิ้นเดือนเบาขึ้น: อ่านรีวิว ดูรายงาน ตรวจใบรับรอง และปิดงานที่ค้าง",
    "Jawaban benar membuat akhir bulan lebih ringan: baca ulasan, cek laporan, verifikasi sertifikat, dan tutup pekerjaan tertunda.",
    "Jawapan betul membuat akhir bulan lebih ringan: baca ulasan, semak laporan, sahkan sijil dan tutup kerja tertunda.",
  ),
};

function buildBranchQuiz() {
  return { questions: [
    question(i18n("Quản lý chi nhánh nên kiểm gì ngay đầu ngày?", "What should a branch manager check at the start of the day?", "分校管理者每天开始应检查什么？", "ผู้จัดการสาขาควรตรวจอะไรตอนเริ่มวัน?", "Apa yang perlu dicek manajer cabang di awal hari?", "Apa yang perlu disemak pengurus cawangan pada awal hari?"), i18n("Lớp hôm nay, đăng ký chờ xử lý, doanh thu cần đối soát và việc còn treo", "Today's classes, pending registrations, income to reconcile, and pending work", "当天班级、待处理报名、需对账收入和未完成工作", "คลาสวันนี้ การสมัครค้าง รายได้ที่ต้องกระทบยอด และงานค้าง", "Kelas hari ini, pendaftaran tertunda, pendapatan yang perlu direkonsiliasi, dan kerja tertunda", "Kelas hari ini, pendaftaran tertunda, pendapatan perlu direkonsiliasi dan kerja tertunda"), wrong.otherBranch, wrong.password, wrong.recruitAny, explain.branch),
    question(i18n("Phần việc được giao nghĩa là gì?", "What do assigned duties mean?", "被分配的工作范围是什么意思？", "หน้าที่ที่ได้รับมอบหมายหมายถึงอะไร?", "Apa arti tugas yang diberikan?", "Apa maksud tugas yang diberi?"), i18n("Chỉ thao tác dữ liệu và chức năng mà chi nhánh được phép dùng", "Use only data and functions the branch is allowed to use", "只操作分校被允许使用的资料和功能", "ใช้เฉพาะข้อมูลและงานที่สาขาได้รับอนุญาต", "Hanya memakai data dan fungsi yang diizinkan untuk cabang", "Hanya menggunakan data dan fungsi yang dibenarkan untuk cawangan"), wrong.otherBranch, wrong.fakeButton, wrong.delete, explain.branch),
    question(i18n("Nếu không thấy một mục cần dùng, nên làm gì?", "If a needed item is not visible, what should be done?", "如果看不到需要的项目，应怎么做？", "ถ้าไม่เห็นรายการที่ต้องใช้ ควรทำอย่างไร?", "Jika item yang diperlukan tidak terlihat, apa yang dilakukan?", "Jika item diperlukan tidak kelihatan, apa yang dibuat?"), i18n("Hỏi người quản lý hệ thống hoặc chủ trung tâm trước khi làm vòng", "Ask the system manager or center owner before working around it", "先询问系统管理者或中心负责人，不要绕过流程", "ถามผู้ดูแลระบบหรือเจ้าของศูนย์ก่อนเลี่ยงวิธี", "Tanya pengelola sistem atau pemilik pusat sebelum mencari jalan pintas", "Tanya pengurus sistem atau pemilik pusat sebelum mencari jalan pintas"), wrong.fakeButton, wrong.guess, wrong.delete, explain.branch),
    question(i18n("Khi bàn giao việc ngoài quyền, cần gửi gì?", "When handing off work outside your assigned area, what should be sent?", "转交超出范围的工作时应发送什么？", "เมื่อส่งต่องานนอกสิทธิ์ ควรส่งอะไร?", "Saat menyerahkan kerja di luar bagian Anda, apa yang dikirim?", "Semasa menyerahkan kerja di luar bahagian anda, apa yang dihantar?"), i18n("Mã hoặc tên bản ghi, vấn đề, người liên quan và bước cần xử lý", "Record code or name, issue, related people, and needed next step", "记录编号或名称、问题、相关人员和下一步", "รหัสหรือชื่อข้อมูล ปัญหา คนเกี่ยวข้อง และขั้นตอนถัดไป", "Kode atau nama data, masalah, orang terkait, dan langkah berikutnya", "Kod atau nama data, isu, orang berkaitan dan langkah seterusnya"), wrong.password, wrong.guess, wrong.publishAll, explain.branch),
    question(i18n("Quản lý chi nhánh có nên sửa dữ liệu chi nhánh khác không?", "Should a branch manager edit another branch's data?", "分校管理者应修改其他分校资料吗？", "ผู้จัดการสาขาควรแก้ข้อมูลสาขาอื่นไหม?", "Apakah manajer cabang boleh mengubah data cabang lain?", "Adakah pengurus cawangan boleh mengubah data cawangan lain?"), i18n("Không, chỉ xử lý phần thuộc chi nhánh mình", "No, handle only the branch's own area", "不，应只处理本分校范围", "ไม่ควร จัดการเฉพาะส่วนของสาขาตน", "Tidak, tangani hanya area cabang sendiri", "Tidak, urus hanya kawasan cawangan sendiri"), wrong.otherBranch, wrong.delete, wrong.guess, explain.branch),
    question(i18n("Cách làm tốt nhất khi chưa chắc quyền thao tác là gì?", "What is best when unsure about permission?", "不确定权限时最好的做法是什么？", "เมื่อไม่แน่ใจสิทธิ์ วิธีที่ดีที่สุดคืออะไร?", "Apa cara terbaik saat ragu soal izin?", "Apa cara terbaik apabila ragu tentang kebenaran?"), i18n("Dừng lại, kiểm phần việc được giao rồi hỏi người phụ trách", "Pause, check assigned duties, then ask the responsible person", "先暂停，检查分工，再询问负责人", "หยุดก่อน ตรวจหน้าที่ที่ได้รับ แล้วถามผู้รับผิดชอบ", "Berhenti, cek tugas yang diberikan, lalu tanya penanggung jawab", "Berhenti, semak tugas yang diberi, lalu tanya penanggungjawab"), wrong.fakeButton, wrong.delete, wrong.password, explain.branch),
  ] };
}

function buildProductQuiz() {
  return { questions: [
    question(i18n("Trước khi tạo lớp, chi nhánh cần chuẩn bị gì?", "What should a branch prepare before creating a class?", "创建班级前分校应准备什么？", "ก่อนสร้างคลาส สาขาต้องเตรียมอะไร?", "Apa yang perlu disiapkan cabang sebelum membuat kelas?", "Apa yang perlu disediakan cawangan sebelum mencipta kelas?"), i18n("Tên lớp, sức chứa, số buổi, giáo viên đã được phân công và lịch dự kiến", "Class name, capacity, session count, an assigned teacher, and a planned schedule", "班级名称、容量、课次数、已分配教师和预计课表", "ชื่อคลาส ความจุ จำนวนคาบ ครูที่ได้รับมอบหมาย และตารางที่วางไว้", "Nama kelas, kapasitas, jumlah sesi, guru yang sudah ditugaskan, dan jadwal rencana", "Nama kelas, kapasiti, bilangan sesi, guru yang sudah ditugaskan dan jadual dirancang"), wrong.invoiceGuess, wrong.payrollFinal, wrong.password, explain.product),
    question(i18n("Tên khóa học nên viết thế nào?", "How should a course name be written?", "课程名称应如何书写？", "ชื่อคอร์สควรเขียนอย่างไร?", "Bagaimana menulis nama kursus?", "Bagaimana menulis nama kursus?"), i18n("Ngắn, rõ cấp độ hoặc mục tiêu để tư vấn và phụ huynh hiểu", "Short and clear about level or goal so advisors and families understand", "简短并清楚说明级别或目标，让顾问和家长理解", "สั้น ชัดเรื่องระดับหรือเป้าหมาย เพื่อให้ที่ปรึกษาและครอบครัวเข้าใจ", "Singkat, jelas tentang level atau tujuan agar konsultan dan keluarga paham", "Ringkas, jelas tentang tahap atau matlamat supaya penasihat dan keluarga faham"), wrong.guess, wrong.delete, wrong.otherBranch, explain.product),
    question(i18n("Khi mở lớp, thông tin nào cần kiểm trên biểu mẫu?", "Which fields should be checked on the class form?", "开班表单上应检查哪些字段？", "ในแบบฟอร์มเปิดคลาสควรตรวจข้อมูลใด?", "Kolom apa yang perlu dicek pada formulir kelas?", "Medan apa yang perlu disemak pada borang kelas?"), i18n("Tên lớp, sức chứa, số buổi, giáo viên chủ nhiệm và ghi chú", "Class name, capacity, session count, homeroom teacher, and notes", "班级名称、容量、课次数、班主任和备注", "ชื่อคลาส ความจุ จำนวนคาบ ครูประจำชั้น และหมายเหตุ", "Nama kelas, kapasitas, jumlah sesi, wali kelas, dan catatan", "Nama kelas, kapasiti, bilangan sesi, guru kelas dan nota"), wrong.password, wrong.recruitAny, wrong.invoiceGuess, explain.product),
    question(i18n("Nếu lịch giáo viên bị trùng, nên làm gì?", "If a teacher schedule overlaps, what should be done?", "如果教师时间冲突，应怎么办？", "ถ้าตารางครูชนกัน ควรทำอย่างไร?", "Jika jadwal guru bentrok, apa yang dilakukan?", "Jika jadual guru bertindih, apa yang dibuat?"), i18n("Kiểm lại thời gian và đổi lịch hoặc đổi giáo viên trước khi lưu", "Recheck time and change schedule or teacher before saving", "复查时间，并在保存前调整课表或教师", "ตรวจเวลาอีกครั้งและเปลี่ยนตารางหรือครูก่อนบันทึก", "Cek ulang waktu lalu ubah jadwal atau guru sebelum simpan", "Semak semula masa lalu ubah jadual atau guru sebelum simpan"), wrong.fakeButton, wrong.delete, wrong.guess, explain.product),
    question(i18n("Sau khi tạo lớp, nên kiểm lại ở đâu?", "After creating a class, where should it be checked?", "创建班级后应在哪里复查？", "หลังสร้างคลาส ควรตรวจที่ไหน?", "Setelah membuat kelas, di mana dicek?", "Selepas mencipta kelas, di mana disemak?"), i18n("Danh sách lớp và lịch liên quan của chi nhánh", "The branch class list and related schedule", "分校班级列表和相关课表", "รายการคลาสของสาขาและตารางที่เกี่ยวข้อง", "Daftar kelas cabang dan jadwal terkait", "Senarai kelas cawangan dan jadual berkaitan"), wrong.otherBranch, wrong.payrollFinal, wrong.password, explain.product),
    question(i18n("Không nên làm gì khi chưa chắc lớp đã đúng?", "What should not be done if the class is not confirmed?", "尚未确认班级正确时不应做什么？", "ถ้ายังไม่แน่ใจว่าคลาสถูก ไม่ควรทำอะไร?", "Apa yang tidak boleh dilakukan jika kelas belum pasti benar?", "Apa yang tidak patut dibuat jika kelas belum pasti betul?"), i18n("Mở đăng ký hàng loạt hoặc thông báo cho phụ huynh ngay", "Open mass registrations or notify families immediately", "立即开放大量报名或通知家长", "เปิดรับสมัครจำนวนมากหรือแจ้งครอบครัวทันที", "Membuka pendaftaran massal atau langsung memberi tahu keluarga", "Membuka pendaftaran pukal atau terus memberitahu keluarga"), i18n("Kiểm tên lớp", "Check class name", "检查班级名称", "ตรวจชื่อคลาส", "Cek nama kelas", "Semak nama kelas"), i18n("Kiểm giáo viên", "Check teacher", "检查教师", "ตรวจครู", "Cek guru", "Semak guru"), i18n("Kiểm lịch", "Check schedule", "检查课表", "ตรวจตาราง", "Cek jadwal", "Semak jadual"), explain.product),
  ] };
}

function buildStudentQuiz() {
  return { questions: [
    question(i18n("Đăng ký học nên được kiểm trước khi xác nhận điều gì?", "What should be checked before confirming a registration?", "确认报名前应检查什么？", "ก่อนยืนยันการสมัครควรตรวจอะไร?", "Apa yang dicek sebelum mengonfirmasi pendaftaran?", "Apa yang disemak sebelum mengesahkan pendaftaran?"), i18n("Đúng học viên, lớp, số tiền, chứng từ và trạng thái", "Correct student, class, amount, proof, and status", "学生、班级、金额、凭证和状态正确", "นักเรียน คลาส ยอดเงิน หลักฐาน และสถานะถูกต้อง", "Siswa, kelas, nominal, bukti, dan status benar", "Pelajar, kelas, jumlah, bukti dan status betul"), wrong.invoiceGuess, wrong.password, wrong.delete, explain.student),
    question(i18n("Trước khi tạo hồ sơ học viên mới, nên làm gì?", "Before creating a new student record, what should be done?", "创建新学生档案前应做什么？", "ก่อนสร้างข้อมูลนักเรียนใหม่ ควรทำอะไร?", "Sebelum membuat data siswa baru, apa yang dilakukan?", "Sebelum mencipta data pelajar baru, apa yang dibuat?"), i18n("Tìm trước để tránh tạo trùng", "Search first to avoid duplicates", "先搜索，避免重复", "ค้นหาก่อนเพื่อไม่สร้างซ้ำ", "Cari dulu agar tidak duplikat", "Cari dahulu supaya tidak duplikat"), wrong.delete, wrong.guess, wrong.otherBranch, explain.student),
    question(i18n("Điểm danh dùng để hiểu điều gì?", "What does attendance help explain?", "考勤帮助说明什么？", "การเข้าเรียนช่วยอธิบายอะไร?", "Absensi membantu menjelaskan apa?", "Kehadiran membantu menerangkan apa?"), i18n("Học viên có tham gia buổi học thật hay không", "Whether the student actually attended class", "学生是否实际参加课堂", "นักเรียนเข้าคลาสจริงหรือไม่", "Apakah siswa benar-benar hadir di kelas", "Sama ada pelajar benar-benar hadir di kelas"), wrong.payrollFinal, wrong.recruitAny, wrong.password, explain.student),
    question(i18n("Nếu phụ huynh báo sai điểm danh, chi nhánh nên gửi gì cho người xử lý?", "If a parent reports wrong attendance, what should the branch send?", "家长反馈考勤错误时，分校应发送什么？", "ถ้าผู้ปกครองแจ้งการเข้าเรียนผิด สาขาควรส่งอะไร?", "Jika orang tua melaporkan absensi salah, cabang mengirim apa?", "Jika ibu bapa melaporkan kehadiran salah, cawangan menghantar apa?"), i18n("Tên học viên, lớp, buổi học và ảnh hoặc ghi chú liên quan", "Student name, class, session, and related screenshot or note", "学生姓名、班级、课次和相关截图或备注", "ชื่อนักเรียน คลาส คาบ และภาพหรือหมายเหตุที่เกี่ยวข้อง", "Nama siswa, kelas, sesi, dan tangkapan layar atau catatan terkait", "Nama pelajar, kelas, sesi dan tangkapan skrin atau nota berkaitan"), wrong.password, wrong.guess, wrong.publishAll, explain.student),
    question(i18n("Sự kiện tại chi nhánh cần theo dõi gì?", "What should branch events track?", "分校活动需要跟进什么？", "กิจกรรมของสาขาต้องติดตามอะไร?", "Apa yang perlu diikuti pada acara cabang?", "Apa yang perlu diikuti pada acara cawangan?"), i18n("Tên sự kiện, người đăng ký, trạng thái và việc cần làm tiếp", "Event name, registrants, status, and next action", "活动名称、报名人员、状态和下一步", "ชื่อกิจกรรม ผู้ลงทะเบียน สถานะ และงานถัดไป", "Nama acara, pendaftar, status, dan langkah berikutnya", "Nama acara, pendaftar, status dan langkah seterusnya"), wrong.payrollFinal, wrong.otherBranch, wrong.delete, explain.student),
    question(i18n("Khi thông tin học viên chưa đủ, cách an toàn là gì?", "When student information is incomplete, what is safe?", "学生信息不完整时，安全做法是什么？", "เมื่อข้อมูลนักเรียนไม่ครบ วิธีปลอดภัยคืออะไร?", "Saat informasi siswa belum lengkap, cara aman apa?", "Apabila maklumat pelajar belum lengkap, cara selamat apa?"), i18n("Hỏi thêm hoặc ghi chú rõ, không tự đoán", "Ask for more details or note clearly; do not guess", "补充询问或清楚备注，不要猜测", "ถามเพิ่มหรือจดให้ชัด อย่าเดา", "Tanya lagi atau beri catatan jelas, jangan menebak", "Tanya lagi atau beri nota jelas, jangan meneka"), wrong.guess, wrong.delete, wrong.password, explain.student),
  ] };
}

function buildFinanceQuiz() {
  return { questions: [
    question(i18n("Đối soát doanh thu cần dựa vào gì?", "What should income matching rely on?", "收入对账应依据什么？", "การกระทบยอดรายได้ควรอิงอะไร?", "Rekonsiliasi pendapatan berdasar apa?", "Rekonsiliasi pendapatan berdasarkan apa?"), i18n("Giao dịch, chứng từ, lớp hoặc học viên liên quan", "Transactions, proof, and related class or student", "交易、凭证以及相关班级或学生", "ธุรกรรม หลักฐาน และคลาสหรือนักเรียนที่เกี่ยวข้อง", "Transaksi, bukti, dan kelas atau siswa terkait", "Transaksi, bukti dan kelas atau pelajar berkaitan"), wrong.invoiceGuess, wrong.password, wrong.delete, explain.finance),
    question(i18n("Khi số tiền không khớp, không nên làm gì?", "When amounts do not match, what should not be done?", "金额不一致时不应做什么？", "เมื่อยอดเงินไม่ตรงกัน ไม่ควรทำอะไร?", "Saat nominal tidak cocok, apa yang tidak boleh dilakukan?", "Apabila jumlah tidak padan, apa yang tidak patut dibuat?"), i18n("Tự đoán rồi sửa cho đẹp số", "Guess and adjust the number to look right", "自行猜测并改成看起来正确", "เดาแล้วแก้ตัวเลขให้ดูดี", "Menebak lalu mengubah angka agar terlihat cocok", "Meneka lalu mengubah angka supaya kelihatan padan"), i18n("Kiểm chứng từ", "Check proof", "检查凭证", "ตรวจหลักฐาน", "Cek bukti", "Semak bukti"), i18n("Kiểm giao dịch", "Check transaction", "检查交易", "ตรวจธุรกรรม", "Cek transaksi", "Semak transaksi"), i18n("Hỏi người phụ trách", "Ask the responsible person", "询问负责人", "ถามผู้รับผิดชอบ", "Tanya penanggung jawab", "Tanya penanggungjawab"), explain.finance),
    question(i18n("Chuẩn bị lương nháp khác gì duyệt lương cuối?", "How is draft salary preparation different from final approval?", "准备工资草稿和最终审批有什么不同？", "การเตรียมร่างเงินเดือนต่างจากอนุมัติสุดท้ายอย่างไร?", "Apa beda menyiapkan draf gaji dan persetujuan akhir?", "Apa beza menyediakan draf gaji dan kelulusan akhir?"), i18n("Chi nhánh tổng hợp dữ liệu; người có quyền mới duyệt cuối", "The branch summarizes data; an authorized person gives final approval", "分校汇总资料，由有权限人员最终审批", "สาขารวบรวมข้อมูล ผู้มีสิทธิ์จึงอนุมัติสุดท้าย", "Cabang merangkum data; orang berwenang menyetujui akhir", "Cawangan merumus data; orang berkuasa meluluskan akhir"), wrong.payrollFinal, wrong.invoiceGuess, wrong.fakeButton, explain.finance),
    question(i18n("Chứng từ thanh toán nên được xử lý thế nào?", "How should payment proof be handled?", "付款凭证应如何处理？", "หลักฐานการชำระเงินควรจัดการอย่างไร?", "Bagaimana bukti pembayaran ditangani?", "Bagaimana bukti bayaran dikendalikan?"), i18n("Lưu đúng hồ sơ và chỉ chia sẻ qua kênh riêng cần thiết", "Attach to the correct record and share only through needed private channels", "保存到正确记录，只通过必要私密渠道分享", "เก็บกับข้อมูลที่ถูกต้องและแชร์ผ่านช่องทางส่วนตัวที่จำเป็นเท่านั้น", "Simpan pada data yang tepat dan bagikan hanya lewat kanal pribadi yang perlu", "Simpan pada data yang tepat dan kongsi hanya melalui saluran peribadi yang perlu"), wrong.publishAll, wrong.password, wrong.delete, explain.finance),
    question(i18n("Báo cáo doanh thu chi nhánh giúp hiểu điều gì?", "What does a branch income report help explain?", "分校收入报告帮助理解什么？", "รายงานรายได้สาขาช่วยเข้าใจอะไร?", "Laporan pendapatan cabang membantu menjelaskan apa?", "Laporan pendapatan cawangan membantu menerangkan apa?"), i18n("Tiền đến từ lớp, đăng ký hoặc dịch vụ nào", "Which class, registration, or service the money came from", "收入来自哪个班级、报名或服务", "เงินมาจากคลาส การสมัคร หรือบริการใด", "Uang berasal dari kelas, pendaftaran, atau layanan mana", "Wang datang daripada kelas, pendaftaran atau perkhidmatan mana"), wrong.recruitAny, wrong.otherBranch, wrong.password, explain.finance),
    question(i18n("Nếu cần chỉnh số liệu tài chính đã chốt, nên làm gì?", "If finalized finance data needs correction, what should be done?", "已结算财务数据需要修改时，应怎么办？", "ถ้าต้องแก้ข้อมูลการเงินที่ปิดแล้ว ควรทำอย่างไร?", "Jika data finansial final perlu diperbaiki, apa yang dilakukan?", "Jika data kewangan final perlu dibetulkan, apa yang dibuat?"), i18n("Ghi lý do, kèm chứng từ và xin người có quyền xử lý", "Record the reason, attach proof, and ask an authorized person to handle it", "记录原因、附上凭证，并请有权限人员处理", "จดเหตุผล แนบหลักฐาน และขอให้ผู้มีสิทธิ์จัดการ", "Catat alasan, lampirkan bukti, dan minta orang berwenang menangani", "Catat sebab, lampirkan bukti dan minta orang berkuasa menangani"), wrong.delete, wrong.invoiceGuess, wrong.fakeButton, explain.finance),
  ] };
}

function buildServiceQuiz() {
  return { questions: [
    question(i18n("Khi quản lý nhân sự chi nhánh, cần kiểm gì?", "When managing branch people, what should be checked?", "管理分校人员时应检查什么？", "เมื่อจัดการบุคลากรสาขาต้องตรวจอะไร?", "Saat mengelola SDM cabang, apa yang dicek?", "Semasa mengurus orang cawangan, apa yang disemak?"), i18n("Tên, vai trò, trạng thái làm việc và phần việc được giao", "Name, role, work status, and assigned duties", "姓名、角色、工作状态和分工", "ชื่อ บทบาท สถานะงาน และหน้าที่ที่ได้รับ", "Nama, peran, status kerja, dan tugas yang diberikan", "Nama, peranan, status kerja dan tugas yang diberi"), wrong.password, wrong.otherBranch, wrong.delete, explain.service),
    question(i18n("Dịch vụ được giao nên được hiểu thế nào?", "How should assigned services be understood?", "应如何理解被分配的服务？", "ควรเข้าใจบริการที่ได้รับมอบหมายอย่างไร?", "Bagaimana memahami layanan yang diberikan?", "Bagaimana memahami perkhidmatan yang diberi?"), i18n("Chi nhánh chỉ vận hành phần đã được cho phép", "The branch operates only the allowed part", "分校只运营被允许的部分", "สาขาดำเนินเฉพาะส่วนที่ได้รับอนุญาต", "Cabang menjalankan hanya bagian yang diizinkan", "Cawangan menjalankan hanya bahagian dibenarkan"), wrong.fakeButton, wrong.otherBranch, wrong.recruitAny, explain.service),
    question(i18n("Thông báo chi nhánh nên gửi cho ai?", "Who should branch notices be sent to?", "分校通知应发送给谁？", "ประกาศสาขาควรส่งถึงใคร?", "Pemberitahuan cabang dikirim ke siapa?", "Notis cawangan dihantar kepada siapa?"), i18n("Đúng phụ huynh, học viên hoặc nhân sự liên quan", "The related families, students, or staff", "相关家长、学生或员工", "ครอบครัว นักเรียน หรือพนักงานที่เกี่ยวข้อง", "Keluarga, siswa, atau staf terkait", "Keluarga, pelajar atau staf berkaitan"), wrong.publishAll, wrong.password, wrong.otherBranch, explain.service),
    question(i18n("Nếu muốn tuyển thêm người cho chi nhánh, cần nhớ gì?", "If hiring more people for the branch, what should be remembered?", "如果分校想增加人员，应记住什么？", "ถ้าต้องการรับคนเพิ่มให้สาขา ต้องจำอะไร?", "Jika ingin menambah orang di cabang, apa yang perlu diingat?", "Jika mahu menambah orang di cawangan, apa yang perlu diingat?"), i18n("Chỉ làm theo quy trình và phần việc đã được giao", "Follow only the assigned process and duties", "只按已分配流程和职责处理", "ทำตามขั้นตอนและหน้าที่ที่ได้รับเท่านั้น", "Ikuti hanya proses dan tugas yang diberikan", "Ikut hanya proses dan tugas yang diberi"), wrong.recruitAny, wrong.guess, wrong.delete, explain.service),
    question(i18n("Khi đổi trạng thái nhân sự, nên có gì?", "When changing staff status, what should exist?", "更改人员状态时应有什么？", "เมื่อเปลี่ยนสถานะพนักงานควรมีอะไร?", "Saat mengubah status staf, apa yang perlu ada?", "Semasa mengubah status staf, apa yang perlu ada?"), i18n("Lý do rõ và người chịu trách nhiệm xác nhận", "A clear reason and a responsible confirmer", "清楚原因和负责确认的人", "เหตุผลชัดและผู้รับผิดชอบยืนยัน", "Alasan jelas dan penanggung jawab yang mengonfirmasi", "Sebab jelas dan penanggungjawab yang mengesahkan"), wrong.guess, wrong.password, wrong.delete, explain.service),
    question(i18n("Không nên gửi thông báo kiểu nào?", "What kind of notice should not be sent?", "哪类通知不应发送？", "ไม่ควรส่งประกาศแบบใด?", "Pemberitahuan seperti apa tidak boleh dikirim?", "Notis seperti apa tidak patut dihantar?"), i18n("Thông báo chứa dữ liệu riêng nhưng gửi quá rộng", "A notice with private data sent too broadly", "包含私人资料却发送过广的通知", "ประกาศที่มีข้อมูลส่วนตัวแต่ส่งกว้างเกินไป", "Pemberitahuan berisi data pribadi tetapi dikirim terlalu luas", "Notis berisi data peribadi tetapi dihantar terlalu luas"), i18n("Thông báo đổi phòng cho đúng lớp", "Room change notice for the right class", "发给正确班级的换教室通知", "ประกาศเปลี่ยนห้องให้คลาสที่ถูก", "Pemberitahuan pindah ruang untuk kelas tepat", "Notis tukar bilik untuk kelas tepat"), i18n("Nhắc lịch sự kiện cho người đăng ký", "Event reminder for registrants", "发送给报名者的活动提醒", "เตือนกิจกรรมให้ผู้ลงทะเบียน", "Pengingat acara untuk pendaftar", "Peringatan acara untuk pendaftar"), i18n("Báo lịch nghỉ cho nhóm liên quan", "Leave schedule notice to the related group", "给相关群体的放假通知", "แจ้งวันหยุดให้กลุ่มที่เกี่ยวข้อง", "Pemberitahuan libur ke grup terkait", "Notis cuti kepada kumpulan berkaitan"), explain.service),
  ] };
}

function buildQualityQuiz() {
  return { questions: [
    question(i18n("Đánh giá của phụ huynh nên được đọc theo gì?", "Family reviews should be read by what context?", "家长评价应按什么背景阅读？", "ควรอ่านรีวิวครอบครัวตามบริบทใด?", "Ulasan keluarga dibaca berdasarkan konteks apa?", "Ulasan keluarga dibaca berdasarkan konteks apa?"), i18n("Đúng lớp, buổi học, giáo viên và nội dung phản hồi", "Correct class, session, teacher, and feedback content", "正确班级、课次、教师和反馈内容", "คลาส คาบ ครู และเนื้อหาความเห็นที่ถูก", "Kelas, sesi, guru, dan isi umpan balik yang tepat", "Kelas, sesi, guru dan kandungan maklum balas yang tepat"), wrong.guess, wrong.otherBranch, wrong.delete, explain.quality),
    question(i18n("Báo cáo chi nhánh cuối tháng nên nhìn gì?", "What should month-end branch reports show?", "分校月末报告应看什么？", "รายงานสิ้นเดือนของสาขาควรดูอะไร?", "Apa yang dilihat pada laporan akhir bulan cabang?", "Apa yang dilihat pada laporan akhir bulan cawangan?"), i18n("Lớp, doanh thu, học viên, chất lượng và việc chưa xong", "Classes, income, students, quality, and unfinished work", "班级、收入、学生、质量和未完成事项", "คลาส รายได้ นักเรียน คุณภาพ และงานที่ยังไม่เสร็จ", "Kelas, pendapatan, siswa, kualitas, dan pekerjaan belum selesai", "Kelas, pendapatan, pelajar, kualiti dan kerja belum selesai"), wrong.password, wrong.recruitAny, wrong.fakeButton, explain.quality),
    question(i18n("Trước khi cấp chứng chỉ, cần kiểm gì?", "Before issuing a certificate, what should be checked?", "签发证书前应检查什么？", "ก่อนออกใบรับรอง ต้องตรวจอะไร?", "Sebelum menerbitkan sertifikat, apa yang dicek?", "Sebelum mengeluarkan sijil, apa yang disemak?"), i18n("Đúng học viên, đúng khóa và đủ điều kiện hoàn thành", "Correct student, course, and completion condition", "学生、课程正确，并满足完成条件", "นักเรียนถูก คอร์สถูก และครบเงื่อนไขจบ", "Siswa tepat, kursus tepat, dan syarat selesai terpenuhi", "Pelajar tepat, kursus tepat dan syarat selesai dipenuhi"), wrong.otherBranch, wrong.invoiceGuess, wrong.password, explain.quality),
    question(i18n("Nếu chứng chỉ sai tên học viên, nên làm gì?", "If a certificate has the wrong student name, what should be done?", "如果证书学生姓名错误，应怎么办？", "ถ้าใบรับรองชื่อนักเรียนผิด ควรทำอย่างไร?", "Jika sertifikat salah nama siswa, apa yang dilakukan?", "Jika sijil salah nama pelajar, apa yang dibuat?"), i18n("Dừng phát hành, kiểm hồ sơ và nhờ người phụ trách sửa", "Stop issuing, check the profile, and ask the responsible person to correct it", "停止发放，检查档案，并请负责人修正", "หยุดออก ตรวจโปรไฟล์ และขอให้ผู้รับผิดชอบแก้", "Hentikan penerbitan, cek profil, dan minta penanggung jawab memperbaiki", "Hentikan pengeluaran, semak profil dan minta penanggungjawab membetulkan"), wrong.delete, wrong.guess, wrong.publishAll, explain.quality),
    question(i18n("Danh sách kiểm cuối tháng giúp chi nhánh điều gì?", "What does a month-end checklist help the branch do?", "月末清单帮助分校做什么？", "เช็กลิสต์สิ้นเดือนช่วยสาขาเรื่องอะไร?", "Daftar periksa akhir bulan membantu cabang apa?", "Senarai semak akhir bulan membantu cawangan apa?"), i18n("Không bỏ sót doanh thu, lớp, chứng chỉ, phản hồi và việc còn treo", "Avoid missing income, classes, certificates, feedback, and pending work", "避免遗漏收入、班级、证书、反馈和未完成事项", "ไม่พลาดรายได้ คลาส ใบรับรอง ความเห็น และงานค้าง", "Tidak melewatkan pendapatan, kelas, sertifikat, umpan balik, dan kerja tertunda", "Tidak terlepas pendapatan, kelas, sijil, maklum balas dan kerja tertunda"), wrong.password, wrong.fakeButton, wrong.otherBranch, explain.quality),
    question(i18n("Khi có phản hồi xấu lặp lại, chi nhánh nên làm gì?", "When bad feedback repeats, what should the branch do?", "负面反馈重复出现时，分校应怎么做？", "เมื่อมีความเห็นไม่ดีซ้ำ สาขาควรทำอะไร?", "Saat umpan balik buruk berulang, apa yang cabang lakukan?", "Apabila maklum balas buruk berulang, apa yang cawangan buat?"), i18n("Ghi mẫu vấn đề, xác định người phụ trách và theo dõi hành động sửa", "Record the pattern, identify the owner, and track the fix", "记录问题规律，确定负责人，并跟进行动", "จดรูปแบบปัญหา ระบุผู้รับผิดชอบ และติดตามการแก้", "Catat pola masalah, tentukan penanggung jawab, dan ikuti perbaikan", "Catat pola isu, tentukan penanggungjawab dan ikuti pembetulan"), wrong.delete, wrong.guess, wrong.payrollFinal, explain.quality),
  ] };
}

export function buildPartnerFriendlyCourse(source = {}) {
  return {
    role: "PARTNER",
    slug: "moovpark-partner-branch-operations",
    coverImageUrl: source.coverImageUrl ?? "https://storage.googleapis.com/moovpark-media/web/academy-banners/branch-management.webp",
    accessMode: "ROLE_LOCKED",
    level: "BEGINNER",
    sortOrder: 20,
    title: i18n("Điều hành chi nhánh dễ hiểu", "Branch operations made simple", "分校运营简明课程", "คู่มือบริหารสาขาแบบเข้าใจง่าย", "Panduan cabang yang mudah", "Panduan cawangan yang mudah"),
    summary: i18n(
      "Quản lý chi nhánh theo phần việc được giao: lớp học, đăng ký, học viên, doanh thu, nhân sự, dịch vụ, báo cáo và chất lượng.",
      "Manage a branch within assigned duties: classes, registrations, students, income, people, services, reports, and quality.",
      "按分工管理分校：班级、报名、学生、收入、人员、服务、报告和质量。",
      "จัดการสาขาตามหน้าที่ที่ได้รับ: คลาส การสมัคร นักเรียน รายได้ บุคลากร บริการ รายงาน และคุณภาพ",
      "Mengelola cabang sesuai tugas: kelas, pendaftaran, siswa, pendapatan, orang, layanan, laporan, dan kualitas.",
      "Mengurus cawangan ikut tugas: kelas, pendaftaran, pelajar, pendapatan, orang, perkhidmatan, laporan dan kualiti.",
    ),
    description: i18n(
      "Khóa này dành cho người quản lý chi nhánh hoặc đối tác được giao vận hành một phần trung tâm. Nội dung dùng ngôn ngữ đời thường: kiểm đúng dữ liệu chi nhánh, mở lớp, xếp lịch, xử lý đăng ký, theo dõi học viên, đối soát doanh thu, chuẩn bị lương nháp, quản lý nhân sự và dịch vụ được giao, đọc đánh giá, xem báo cáo, kiểm chứng chỉ và chốt danh sách kiểm cuối tháng. Khóa không dạy thao tác vượt quyền như sửa dữ liệu chi nhánh khác, duyệt lương cuối cùng khi chưa được giao, hoặc gửi thông báo quá rộng.",
      "This course is for branch managers or partners assigned to operate part of a center. It uses plain language: check branch data, open classes, schedule, handle registrations, follow students, reconcile income, prepare draft salary data, manage assigned people and services, read reviews, check reports, verify certificates, and close month-end checklists. It does not teach overreach such as editing another branch, approving final salary without authority, or sending notices too broadly.",
      "本课程面向被分配运营中心部分工作的分校管理者或合作伙伴。内容使用日常语言：检查分校资料、开班、排课、处理报名、跟进学生、对账收入、准备工资草稿、管理被分配的人员和服务、阅读评价、查看报告、核验证书，并完成月末清单。本课程不教授越权操作，例如修改其他分校资料、未授权最终批准工资，或过度发送通知。",
      "คอร์สนี้สำหรับผู้จัดการสาขาหรือผู้ร่วมดูแลที่ได้รับมอบหมายให้ดูแลส่วนหนึ่งของศูนย์ ใช้ภาษาง่าย: ตรวจข้อมูลสาขา เปิดคลาส จัดตาราง จัดการการสมัคร ติดตามนักเรียน กระทบยอดรายได้ เตรียมร่างเงินเดือน จัดการบุคลากรและบริการที่ได้รับมอบ อ่านรีวิว ดูรายงาน ตรวจใบรับรอง และปิดเช็กลิสต์สิ้นเดือน คอร์สนี้ไม่สอนการทำเกินสิทธิ์ เช่น แก้ข้อมูลสาขาอื่น อนุมัติเงินเดือนสุดท้ายโดยไม่ได้รับมอบหมาย หรือส่งประกาศกว้างเกินไป",
      "Kursus ini untuk manajer cabang atau mitra yang ditugaskan menjalankan sebagian pusat. Bahasanya sederhana: cek data cabang, buka kelas, buat jadwal, tangani pendaftaran, ikuti siswa, cocokkan pendapatan, siapkan draf gaji, kelola orang dan layanan yang diberikan, baca ulasan, cek laporan, verifikasi sertifikat, dan tutup daftar periksa akhir bulan. Kursus ini tidak mengajarkan tindakan melewati wewenang seperti mengubah cabang lain, menyetujui gaji akhir tanpa tugas, atau mengirim pemberitahuan terlalu luas.",
      "Kursus ini untuk pengurus cawangan atau rakan kongsi yang ditugaskan menjalankan sebahagian pusat. Bahasanya mudah: semak data cawangan, buka kelas, buat jadual, kendalikan pendaftaran, ikuti pelajar, padankan pendapatan, sediakan draf gaji, urus orang dan perkhidmatan diberi, baca ulasan, semak laporan, sahkan sijil dan tutup senarai semak akhir bulan. Kursus ini tidak mengajar tindakan melebihi kuasa seperti mengubah cawangan lain, meluluskan gaji akhir tanpa tugas atau menghantar notis terlalu luas.",
    ),
    chapters: [
      {
        slug: "partner-branch-scope-and-delegation",
        title: i18n("Khởi động chi nhánh và ranh giới quyền", "Branch startup and boundaries", "分校启动与边界", "เริ่มสาขาและขอบเขตงาน", "Awal cabang dan batas kerja", "Permulaan cawangan dan batas kerja"),
        lessons: [lesson("partner-account-scope-and-delegation", i18n("Tài khoản chi nhánh và phần việc được giao", "Branch account and assigned duties", "分校账号与分配职责", "บัญชีสาขาและหน้าที่ที่ได้รับ", "Akun cabang dan tugas yang diberikan", "Akaun cawangan dan tugas yang diberi"), "/admin", i18n(
          "Tài khoản đối tác giống chìa khóa vận hành chi nhánh. Chìa khóa này không mở mọi thứ trong hệ thống, mà chỉ mở phần công việc chi nhánh được giao. Người quản lý cần bắt đầu ngày làm việc bằng cách nhìn lớp hôm nay, đăng ký chờ xử lý, doanh thu cần đối soát và các việc còn treo. Khi gặp việc không thuộc phần mình, cách tốt nhất là ghi rõ tình huống rồi chuyển đúng người.",
          "A partner account is like a key for branch operations. It does not open everything in the system; it opens the work assigned to that branch. Managers should start the day by checking today's classes, pending registrations, income to match, and open issues. When work is outside the assigned area, record the situation and hand it to the right person.",
          "合作伙伴账号像分校运营钥匙。它不会打开系统中的所有内容，只打开分校被分配的工作。管理者应从查看当天班级、待处理报名、需对账收入和未完成事项开始。遇到不属于自己的工作时，应记录情况并转交正确人员。",
          "บัญชีผู้ร่วมดูแลเหมือนกุญแจสำหรับดำเนินงานสาขา กุญแจนี้ไม่ได้เปิดทุกอย่างในระบบ แต่เปิดเฉพาะงานที่สาขาได้รับมอบหมาย ผู้จัดการควรเริ่มวันด้วยการดูคลาสวันนี้ การสมัครค้าง รายได้ที่ต้องกระทบยอด และงานที่ยังค้าง เมื่องานอยู่นอกขอบเขต ให้จดสถานการณ์แล้วส่งต่อคนที่ถูก",
          "Akun mitra seperti kunci operasional cabang. Kunci ini tidak membuka semua hal di sistem, tetapi membuka pekerjaan yang diberikan ke cabang. Manajer memulai hari dengan melihat kelas hari ini, pendaftaran tertunda, pendapatan yang perlu dicocokkan, dan pekerjaan terbuka. Jika pekerjaan di luar bagian yang diberikan, catat situasi lalu serahkan ke orang tepat.",
          "Akaun rakan kongsi seperti kunci operasi cawangan. Kunci ini tidak membuka semua hal dalam sistem, tetapi membuka kerja yang diberi kepada cawangan. Pengurus memulakan hari dengan melihat kelas hari ini, pendaftaran tertunda, pendapatan perlu dipadankan dan kerja terbuka. Jika kerja di luar bahagian diberi, catat situasi lalu serahkan kepada orang tepat.",
        ), i18n(
          "Kiểm tên chi nhánh, lớp, đăng ký, học viên, doanh thu, thông báo và các việc cần xử lý. Nếu màn hình không có mục bạn cần, đó có thể là phần chưa được giao, không phải lỗi để tự đi đường vòng.",
          "Check branch name, classes, registrations, students, income, notices, and pending work. If a needed item is not visible, it may not be assigned to the branch; do not work around it.",
          "检查分校名称、班级、报名、学生、收入、通知和待办。如果看不到需要的项目，可能是尚未分配给分校，不要绕过流程。",
          "ตรวจชื่อสาขา คลาส การสมัคร นักเรียน รายได้ ประกาศ และงานค้าง หากไม่เห็นรายการที่ต้องใช้ อาจเป็นส่วนที่ยังไม่ได้รับมอบ ไม่ควรเลี่ยงวิธี",
          "Cek nama cabang, kelas, pendaftaran, siswa, pendapatan, pemberitahuan, dan pekerjaan tertunda. Jika item tidak terlihat, mungkin belum diberikan ke cabang; jangan mencari jalan pintas.",
          "Semak nama cawangan, kelas, pendaftaran, pelajar, pendapatan, notis dan kerja tertunda. Jika item tidak kelihatan, mungkin belum diberi kepada cawangan; jangan mencari jalan pintas.",
        ), i18n(
          ["Mở trang chính của khu quản lý chi nhánh.", "Đọc các số liệu trong phạm vi chi nhánh mình.", "Ghi lại việc cần xử lý trong ngày.", "Khi thiếu quyền, hỏi người phụ trách thay vì đoán.", "Cuối ca, rà lại việc nào đã xong và việc nào cần bàn giao."],
          ["Open the branch management home.", "Read figures within your branch.", "Record work to handle today.", "When permission is missing, ask instead of guessing.", "At shift end, review completed and handoff items."],
          ["打开分校管理首页。", "阅读本分校范围内的数据。", "记录当天需要处理的工作。", "权限不足时询问负责人，不要猜测。", "班次结束时复查已完成事项和需交接事项。"],
          ["เปิดหน้าหลักการจัดการสาขา", "อ่านตัวเลขในขอบเขตสาขาของตน", "จดงานที่ต้องจัดการวันนี้", "เมื่อไม่มีสิทธิ์ ให้ถามแทนการเดา", "ท้ายกะ ตรวจงานที่เสร็จและงานที่ต้องส่งต่อ"],
          ["Buka halaman utama pengelolaan cabang.", "Baca angka dalam cakupan cabang sendiri.", "Catat pekerjaan yang perlu ditangani hari ini.", "Saat izin tidak ada, tanya daripada menebak.", "Akhir shift, cek yang selesai dan yang perlu handoff."],
          ["Buka halaman utama pengurusan cawangan.", "Baca angka dalam skop cawangan sendiri.", "Catat kerja yang perlu dikendalikan hari ini.", "Apabila kebenaran tiada, tanya daripada meneka.", "Akhir syif, semak yang selesai dan yang perlu serahan."],
        ), i18n(
          "Đừng xem tài khoản đối tác như tài khoản toàn quyền. Nếu cố xử lý dữ liệu ngoài chi nhánh, báo cáo và trách nhiệm vận hành sẽ bị lệch.",
          "Do not treat a partner account as full access. Handling data outside the branch can distort reports and responsibility.",
          "不要把合作伙伴账号当作全权限账号。处理分校外资料会让报告和责任边界失真。",
          "อย่ามองบัญชีผู้ร่วมดูแลว่าเป็นบัญชีสิทธิ์เต็ม หากจัดการข้อมูลนอกสาขา รายงานและความรับผิดชอบจะคลาดเคลื่อน",
          "Jangan menganggap akun mitra sebagai akses penuh. Mengelola data di luar cabang membuat laporan dan tanggung jawab meleset.",
          "Jangan menganggap akaun rakan kongsi sebagai akses penuh. Mengurus data luar cawangan membuat laporan dan tanggungjawab tersasar.",
          ), 330)],
        quiz: buildBranchQuiz(),
      },
      {
        slug: "partner-program-course-class-setup",
        title: i18n("Dựng sản phẩm học và mở lớp", "Learning products and class opening", "学习产品与开班", "ผลิตภัณฑ์การเรียนและเปิดคลาส", "Produk belajar dan pembukaan kelas", "Produk belajar dan pembukaan kelas"),
        lessons: [
          lesson("partner-programs-and-courses", i18n("Xây chương trình và khóa học", "Build programs and courses", "创建项目与课程", "สร้างโปรแกรมและคอร์ส", "Membangun program dan kursus", "Membina program dan kursus"), "/admin/programs", i18n(
            "Chi nhánh chỉ mở lớp tốt khi sản phẩm học được đặt nền rõ. Chương trình là nhóm mục tiêu lớn, khóa học là nội dung cụ thể, còn lớp là nơi học viên thật sự tham gia. Khi tên khóa rõ và mô tả dễ hiểu, đội tư vấn nói đúng, giáo viên chuẩn bị đúng và phụ huynh hiểu con sẽ học gì.",
            "A branch opens classes well when the learning product is clear. A program is the big goal group, a course is concrete content, and a class is where students join. Clear course names and descriptions help advisors explain, teachers prepare, and families understand what children will learn.",
            "分校要顺利开班，学习产品必须清楚。项目是大的目标组，课程是具体内容，班级是学生实际参加的地方。清楚的课程名称和说明能帮助顾问说明、教师准备，也让家长知道孩子会学什么。",
            "สาขาจะเปิดคลาสได้ดีเมื่อผลิตภัณฑ์การเรียนชัด โปรแกรมคือกลุ่มเป้าหมายใหญ่ คอร์สคือเนื้อหาเฉพาะ และคลาสคือที่นักเรียนเข้าร่วมจริง ชื่อคอร์สและคำอธิบายที่ชัดช่วยให้ที่ปรึกษาพูดถูก ครูเตรียมถูก และครอบครัวเข้าใจว่าบุตรจะเรียนอะไร",
            "Cabang membuka kelas dengan baik saat produk belajar jelas. Program adalah kelompok tujuan besar, kursus adalah isi konkret, dan kelas tempat siswa ikut. Nama dan deskripsi kursus yang jelas membantu konsultan menjelaskan, guru menyiapkan, dan keluarga memahami yang dipelajari anak.",
            "Cawangan membuka kelas dengan baik apabila produk belajar jelas. Program ialah kumpulan matlamat besar, kursus ialah kandungan khusus dan kelas tempat pelajar ikut. Nama dan penerangan kursus yang jelas membantu penasihat menerangkan, guru menyediakan dan keluarga memahami apa yang anak belajar.",
          ), i18n(
            "Ở Chương trình, kiểm tên, mô tả và ảnh bìa. Ở Khóa học, kiểm đúng Chương trình, tên khóa, số bài dự kiến, cấp độ và tài liệu nguồn nếu có. Tránh tạo trùng vì dữ liệu sẽ bị chia nhỏ.",
            "For a program, check name, description, and cover image. For a course, check its program, title, planned lesson count, level, and optional source file. Avoid duplicates because data will split.",
            "项目需检查名称、说明和封面图。课程需检查所属项目、名称、预计课次数、级别和可选源文件。避免重复创建，以免资料分散。",
            "ในโปรแกรมให้ตรวจชื่อ คำอธิบาย และภาพปก ในคอร์สให้ตรวจโปรแกรม ชื่อ จำนวนบทเรียน ระดับ และไฟล์ต้นฉบับถ้ามี หลีกเลี่ยงการสร้างซ้ำเพราะข้อมูลจะแยกกัน",
            "Pada program, cek nama, deskripsi, dan gambar sampul. Pada kursus, cek program, judul, jumlah pelajaran rencana, level, dan file sumber jika ada. Hindari duplikat agar data tidak terpecah.",
            "Pada program, semak nama, penerangan dan imej muka depan. Pada kursus, semak program, tajuk, bilangan pelajaran dirancang, tahap dan fail sumber jika ada. Elakkan duplikat supaya data tidak berpecah.",
          ), i18n(
            ["Tìm chương trình hoặc khóa đã có.", "Tạo Chương trình với tên, mô tả và ảnh bìa nếu cần.", "Mở Cấu hình Khóa học của đúng Chương trình.", "Tạo Khóa học với tên, số bài, cấp độ và tài liệu nguồn nếu có.", "Kiểm kết quả trong danh sách trước khi chuyển bước."],
            ["Search existing programs and courses.", "Create the program with name, description, and optional cover.", "Open Course Configuration from the correct program.", "Create the course with title, lesson count, level, and optional source file.", "Check the list before moving on."],
            ["先搜索已有项目和课程。", "用名称、说明和可选封面创建项目。", "从正确项目打开课程配置。", "用名称、课次数、级别和可选源文件创建课程。", "继续前在列表中检查结果。"],
            ["ค้นหาโปรแกรมหรือคอร์สที่มีอยู่", "สร้างโปรแกรมด้วยชื่อ คำอธิบาย และภาพปกถ้าต้องการ", "เปิดตั้งค่าคอร์สจากโปรแกรมที่ถูก", "สร้างคอร์สด้วยชื่อ จำนวนบทเรียน ระดับ และไฟล์ต้นฉบับถ้ามี", "ตรวจผลในรายการก่อนทำต่อ"],
            ["Cari program dan kursus yang sudah ada.", "Buat program dengan nama, deskripsi, dan sampul opsional.", "Buka konfigurasi kursus dari program yang tepat.", "Buat kursus dengan judul, jumlah pelajaran, level, dan file sumber opsional.", "Cek hasil di daftar sebelum lanjut."],
            ["Cari program dan kursus yang sudah ada.", "Cipta program dengan nama, penerangan dan muka depan pilihan.", "Buka konfigurasi kursus daripada program yang betul.", "Cipta kursus dengan tajuk, bilangan pelajaran, tahap dan fail sumber pilihan.", "Semak hasil dalam senarai sebelum teruskan."],
          ), i18n(
            "Đừng đặt tên khóa theo thói quen nội bộ quá khó hiểu. Người mới, giáo viên và phụ huynh cần đọc tên là đoán được mục tiêu học.",
            "Do not name courses with internal shorthand that is hard to understand. New staff, teachers, and families should understand the learning goal from the name.",
            "不要用难懂的内部简称给课程命名。新人、教师和家长应能从名称理解学习目标。",
            "อย่าตั้งชื่อคอร์สด้วยคำย่อภายในที่เข้าใจยาก คนใหม่ ครู และครอบครัวควรอ่านชื่อแล้วพอเข้าใจเป้าหมายการเรียน",
            "Jangan memberi nama kursus dengan singkatan internal yang sulit dipahami. Staf baru, guru, dan keluarga perlu memahami tujuan belajar dari nama.",
            "Jangan memberi nama kursus dengan singkatan dalaman yang sukar difahami. Staf baru, guru dan keluarga perlu memahami matlamat belajar daripada nama.",
          ), 300),
          lesson("partner-classes-teachers-and-schedules", i18n("Mở lớp, phân công và xếp lịch", "Open classes, assign teachers, and schedule", "开班、安排教师与排课", "เปิดคลาส มอบหมายครู และจัดตาราง", "Membuka kelas, menugaskan guru, dan menjadwalkan", "Membuka kelas, menugaskan guru dan menjadualkan"), "/admin/classes", i18n(
            "Sau khi có khóa học, chi nhánh mới biến nhu cầu thành lớp thật. Lớp cần có giáo viên, lịch, số lượng học viên và ghi chú vận hành. Một lớp mở vội mà thiếu lịch hoặc sai giáo viên sẽ làm phụ huynh hỏi nhiều, giáo viên khó chuẩn bị và lễ tân khó hỗ trợ.",
            "After a course exists, the branch turns demand into a real class. A class needs teacher, schedule, student count, and operating notes. A rushed class with missing schedule or wrong teacher creates family questions, teacher confusion, and front desk issues.",
            "有了课程后，分校才把需求变成真实班级。班级需要教师、课表、学生人数和运营备注。匆忙开班、课表缺失或教师错误，会让家长疑问、教师难准备、前台难支持。",
            "หลังมีคอร์ส สาขาจึงเปลี่ยนความต้องการเป็นคลาสจริง คลาสต้องมีครู ตาราง จำนวนผู้เรียน และหมายเหตุดำเนินงาน คลาสที่เปิดรีบโดยไม่มีตารางหรือครูผิด จะทำให้ครอบครัวถามมาก ครูเตรียมยาก และเคาน์เตอร์ช่วยยาก",
            "Setelah kursus ada, cabang mengubah kebutuhan menjadi kelas nyata. Kelas perlu guru, jadwal, jumlah siswa, dan catatan operasional. Kelas yang terburu-buru tanpa jadwal atau salah guru membuat keluarga banyak bertanya, guru sulit siap, dan front desk sulit membantu.",
            "Selepas kursus ada, cawangan mengubah keperluan menjadi kelas sebenar. Kelas perlu guru, jadual, bilangan pelajar dan nota operasi. Kelas tergesa tanpa jadual atau salah guru membuat keluarga banyak bertanya, guru sukar bersedia dan kaunter sukar membantu.",
          ), i18n(
            "Trước tiên kiểm giáo viên đã được gán vào chi nhánh. Khi mở lớp, kiểm tên lớp, sức chứa, số buổi, giáo viên chủ nhiệm và ghi chú. Khóa học và bài học được chọn ở bước xếp lịch, cùng ngày giờ, rồi kiểm xung đột trước khi lưu.",
            "First confirm the teacher is assigned to the branch. On the class form, check class name, capacity, session count, homeroom teacher, and notes. Select course and lesson during scheduling, together with date and time, then check conflicts before saving.",
            "先确认教师已分配到分校。开班表单需检查班级名称、容量、课次数、班主任和备注。课程与课时内容在排课时连同日期时间选择，并在保存前检查冲突。",
            "ก่อนอื่นตรวจว่าครูถูกมอบหมายให้สาขาแล้ว แบบฟอร์มคลาสให้ตรวจชื่อ ความจุ จำนวนคาบ ครูประจำชั้น และหมายเหตุ เลือกคอร์สและบทเรียนตอนจัดตารางพร้อมวันเวลา แล้วตรวจเวลาชนก่อนบันทึก",
            "Pastikan dulu guru sudah ditugaskan ke cabang. Pada formulir kelas, cek nama, kapasitas, jumlah sesi, wali kelas, dan catatan. Pilih kursus dan pelajaran saat membuat jadwal bersama tanggal dan waktu, lalu cek bentrok sebelum simpan.",
            "Pastikan dahulu guru sudah ditugaskan kepada cawangan. Pada borang kelas, semak nama, kapasiti, bilangan sesi, guru kelas dan nota. Pilih kursus dan pelajaran semasa membuat jadual bersama tarikh dan masa, lalu semak pertindihan sebelum simpan.",
          ), i18n(
            ["Gán giáo viên vào chi nhánh ở Phân công Giáo viên.", "Mở lớp với tên, sức chứa, số buổi, giáo viên và ghi chú.", "Bấm Xếp lịch cho lớp vừa tạo.", "Chọn thời gian, Chương trình, Khóa học và bài học.", "Xem trước, xử lý cảnh báo trùng rồi mới lưu."],
            ["Assign the teacher to the branch in Teacher Assignments.", "Create the class with name, capacity, session count, teacher, and notes.", "Open scheduling for the new class.", "Choose time, program, course, and lesson.", "Preview, resolve conflicts, then save."],
            ["在教师分配中把教师分配到分校。", "用名称、容量、课次数、教师和备注创建班级。", "为新班级打开排课。", "选择时间、项目、课程和课时内容。", "预览并解决冲突后再保存。"],
            ["มอบหมายครูให้สาขาในหน้ามอบหมายครู", "สร้างคลาสด้วยชื่อ ความจุ จำนวนคาบ ครู และหมายเหตุ", "เปิดจัดตารางสำหรับคลาสใหม่", "เลือกเวลา โปรแกรม คอร์ส และบทเรียน", "ดูตัวอย่าง แก้เวลาชน แล้วจึงบันทึก"],
            ["Tugaskan guru ke cabang di Penugasan Guru.", "Buat kelas dengan nama, kapasitas, jumlah sesi, guru, dan catatan.", "Buka penjadwalan untuk kelas baru.", "Pilih waktu, program, kursus, dan pelajaran.", "Pratinjau, selesaikan bentrok, lalu simpan."],
            ["Tugaskan guru kepada cawangan di Penugasan Guru.", "Cipta kelas dengan nama, kapasiti, bilangan sesi, guru dan nota.", "Buka penjadualan untuk kelas baru.", "Pilih masa, program, kursus dan pelajaran.", "Pratonton, selesaikan pertindihan, kemudian simpan."],
          ), i18n(
            "Đừng mở lớp rồi mới đi tìm giáo viên hoặc lịch. Thứ tự ngược này làm lớp dễ bị đổi nhiều lần và phụ huynh mất niềm tin.",
            "Do not open a class first and search for teacher or time later. That reversed order causes repeated changes and reduces family trust.",
            "不要先开班再找教师或时间。顺序颠倒会造成反复变更，降低家长信任。",
            "อย่าเปิดคลาสก่อนแล้วค่อยหาครูหรือเวลา ลำดับที่กลับกันนี้ทำให้คลาสเปลี่ยนบ่อยและครอบครัวเสียความเชื่อมั่น",
            "Jangan membuka kelas dulu lalu mencari guru atau waktu belakangan. Urutan terbalik membuat kelas sering berubah dan keluarga kurang percaya.",
            "Jangan membuka kelas dahulu lalu mencari guru atau masa kemudian. Urutan terbalik membuat kelas sering berubah dan keluarga kurang percaya.",
          ), 360),
        ],
        quiz: buildProductQuiz(),
      },
      {
        slug: "partner-registration-student-attendance",
        title: i18n("Đăng ký, học viên và vận hành buổi học", "Registrations, students, and sessions", "报名、学生与课次运营", "การสมัคร นักเรียน และการจัดคาบเรียน", "Pendaftaran, siswa, dan sesi", "Pendaftaran, pelajar dan sesi"),
        lessons: [lesson("partner-registrations-students-attendance-and-events", i18n("Đăng ký, học viên, điểm danh và sự kiện", "Registrations, students, attendance, and events", "报名、学生、考勤与活动", "การสมัคร นักเรียน การเข้าเรียน และกิจกรรม", "Pendaftaran, siswa, absensi, dan acara", "Pendaftaran, pelajar, kehadiran dan acara"), "/admin/registrations", i18n(
          "Khi lớp bắt đầu có học viên, chi nhánh cần giữ dữ liệu sạch từ đăng ký tới điểm danh. Một đăng ký đúng giúp tiền và lớp khớp nhau. Một hồ sơ học viên đúng giúp giáo viên và phụ huynh trao đổi dễ hơn. Điểm danh đúng giúp hiểu buổi học thật sự diễn ra như thế nào. Sự kiện cũng cần theo dõi người đăng ký và trạng thái rõ ràng.",
          "When students join, the branch must keep data clean from registration to attendance. A correct registration connects payment and class. A correct student record helps teachers and families communicate. Accurate attendance shows what happened in class. Events also need clear registrants and statuses.",
          "当学生加入后，分校需要从报名到考勤保持资料清楚。正确报名让费用和班级对应。正确学生档案帮助教师和家长沟通。准确考勤说明课堂实际情况。活动也需要清楚跟进报名人员和状态。",
          "เมื่อนักเรียนเริ่มเข้าคลาส สาขาต้องรักษาข้อมูลให้สะอาดตั้งแต่การสมัครถึงการเข้าเรียน การสมัครที่ถูกทำให้เงินและคลาสตรงกัน โปรไฟล์นักเรียนที่ถูกช่วยให้ครูและครอบครัวสื่อสารง่าย การเข้าเรียนที่ถูกบอกว่าคาบเกิดขึ้นจริงอย่างไร กิจกรรมก็ต้องติดตามผู้ลงทะเบียนและสถานะให้ชัด",
          "Saat siswa mulai ikut, cabang perlu menjaga data rapi dari pendaftaran sampai absensi. Pendaftaran tepat menghubungkan pembayaran dan kelas. Data siswa tepat membantu guru dan keluarga berkomunikasi. Absensi tepat menunjukkan yang terjadi di kelas. Acara juga perlu pendaftar dan status jelas.",
          "Apabila pelajar mula ikut, cawangan perlu menjaga data kemas daripada pendaftaran sampai kehadiran. Pendaftaran tepat menghubungkan bayaran dan kelas. Data pelajar tepat membantu guru dan keluarga berkomunikasi. Kehadiran tepat menunjukkan perkara berlaku dalam kelas. Acara juga perlu pendaftar dan status jelas.",
        ), i18n(
          "Kiểm tên học viên, lớp đăng ký, chứng từ, số tiền, trạng thái đăng ký, hồ sơ học viên, điểm danh và danh sách sự kiện. Khi thông tin thiếu, hỏi thêm thay vì tự điền.",
          "Check student name, registered class, proof, amount, registration status, student record, attendance, and event list. When information is missing, ask instead of filling it yourself.",
          "检查学生姓名、报名班级、凭证、金额、报名状态、学生档案、考勤和活动列表。信息缺失时应询问，不要自行填写。",
          "ตรวจชื่อนักเรียน คลาสที่สมัคร หลักฐาน ยอดเงิน สถานะสมัคร โปรไฟล์นักเรียน การเข้าเรียน และรายการกิจกรรม เมื่อข้อมูลขาด ให้ถามเพิ่มแทนการกรอกเอง",
          "Cek nama siswa, kelas terdaftar, bukti, nominal, status pendaftaran, data siswa, absensi, dan daftar acara. Jika informasi kurang, tanya lagi daripada mengisi sendiri.",
          "Semak nama pelajar, kelas didaftar, bukti, jumlah, status pendaftaran, data pelajar, kehadiran dan senarai acara. Jika maklumat kurang, tanya lagi daripada mengisi sendiri.",
        ), i18n(
          ["Mở danh sách đăng ký chờ xử lý.", "Đối chiếu lớp, học viên, số tiền và chứng từ.", "Tạo hoặc cập nhật hồ sơ học viên khi có đủ thông tin.", "Theo dõi điểm danh theo buổi học thật.", "Với sự kiện, kiểm người đăng ký và bước tiếp theo."],
          ["Open pending registrations.", "Compare class, student, amount, and proof.", "Create or update student record when details are enough.", "Follow attendance by real session.", "For events, check registrants and next step."],
          ["打开待处理报名列表。", "核对班级、学生、金额和凭证。", "信息足够时创建或更新学生档案。", "按真实课次跟进考勤。", "对于活动，检查报名人员和下一步。"],
          ["เปิดรายการสมัครที่รอดำเนินการ", "เทียบคลาส นักเรียน ยอดเงิน และหลักฐาน", "สร้างหรืออัปเดตโปรไฟล์นักเรียนเมื่อข้อมูลครบ", "ติดตามการเข้าเรียนตามคาบจริง", "สำหรับกิจกรรม ตรวจผู้ลงทะเบียนและขั้นตอนถัดไป"],
          ["Buka pendaftaran yang tertunda.", "Cocokkan kelas, siswa, nominal, dan bukti.", "Buat atau perbarui data siswa saat detail cukup.", "Ikuti absensi berdasarkan sesi nyata.", "Untuk acara, cek pendaftar dan langkah berikutnya."],
          ["Buka pendaftaran tertunda.", "Padankan kelas, pelajar, jumlah dan bukti.", "Cipta atau kemas kini data pelajar apabila butiran cukup.", "Ikuti kehadiran berdasarkan sesi sebenar.", "Untuk acara, semak pendaftar dan langkah seterusnya."],
        ), i18n(
          "Đừng tạo hồ sơ mới khi chưa tìm hồ sơ cũ. Hồ sơ trùng làm lịch sử học, thanh toán và liên lạc bị chia làm nhiều mảnh.",
          "Do not create a new record before searching existing ones. Duplicates split learning history, payments, and communication.",
          "不要在搜索旧档案前创建新档案。重复档案会把学习历史、付款和沟通拆散。",
          "อย่าสร้างโปรไฟล์ใหม่ก่อนค้นหาโปรไฟล์เดิม ข้อมูลซ้ำทำให้ประวัติเรียน การชำระเงิน และการสื่อสารถูกแบ่งออก",
          "Jangan membuat data baru sebelum mencari data lama. Duplikat memecah riwayat belajar, pembayaran, dan komunikasi.",
          "Jangan mencipta data baru sebelum mencari data lama. Duplikat memecah sejarah belajar, bayaran dan komunikasi.",
        ), 420)],
        quiz: buildStudentQuiz(),
      },
      {
        slug: "partner-revenue-invoices-and-payroll",
        title: i18n("Thu tiền và đối soát tại chi nhánh", "Branch collection and reconciliation", "分校收款与对账", "รับเงินและกระทบยอดที่สาขา", "Penagihan dan rekonsiliasi cabang", "Kutipan dan rekonsiliasi cawangan"),
        lessons: [lesson("partner-finance-and-reconciliation", i18n("Tài chính, đối soát và chuẩn bị lương nháp", "Finance, reconciliation, and draft salary data", "财务、对账与工资草稿", "การเงิน กระทบยอด และร่างเงินเดือน", "Keuangan, rekonsiliasi, dan draf gaji", "Kewangan, rekonsiliasi dan draf gaji"), "/admin/revenue", i18n(
          "Tài chính chi nhánh cần rõ và có chứng từ. Quản lý chi nhánh có thể theo dõi doanh thu, đối chiếu giao dịch, kiểm hóa đơn liên quan và chuẩn bị dữ liệu lương nháp. Phần quan trọng là hiểu ranh giới: chuẩn bị dữ liệu không đồng nghĩa với tự duyệt cuối cùng. Khi có lệch số, cần chứng từ và người có quyền xác nhận.",
          "Branch finance needs clarity and proof. Branch managers can follow income, compare transactions, check related invoices, and prepare draft salary data. The important boundary is that preparing data is not the same as final approval. When numbers differ, proof and an authorized confirmer are needed.",
          "分校财务需要清楚且有凭证。分校管理者可以跟进收入、核对交易、检查相关发票，并准备工资草稿资料。重要边界是：准备资料不等于最终审批。数字不一致时，需要凭证和有权限人员确认。",
          "การเงินสาขาต้องชัดและมีหลักฐาน ผู้จัดการสาขาติดตามรายได้ เทียบธุรกรรม ตรวจใบแจ้งหนี้ที่เกี่ยวข้อง และเตรียมข้อมูลร่างเงินเดือนได้ ขอบเขตสำคัญคือ การเตรียมข้อมูลไม่ใช่การอนุมัติสุดท้าย เมื่อตัวเลขไม่ตรง ต้องมีหลักฐานและผู้มีสิทธิ์ยืนยัน",
          "Keuangan cabang perlu jelas dan berbukti. Manajer cabang dapat mengikuti pendapatan, mencocokkan transaksi, mengecek tagihan terkait, dan menyiapkan data draf gaji. Batas pentingnya: menyiapkan data tidak sama dengan persetujuan akhir. Saat angka berbeda, perlu bukti dan konfirmasi orang berwenang.",
          "Kewangan cawangan perlu jelas dan berbukti. Pengurus cawangan boleh mengikuti pendapatan, memadankan transaksi, menyemak invois berkaitan dan menyediakan data draf gaji. Batas penting: menyediakan data tidak sama dengan kelulusan akhir. Apabila angka berbeza, perlu bukti dan pengesahan orang berkuasa.",
        ), i18n(
          "Kiểm giao dịch, số tiền, chứng từ, lớp hoặc học viên liên quan, trạng thái hóa đơn và dữ liệu lương nháp. Nếu đã chốt tháng, mọi chỉnh sửa nên có lý do và người xác nhận.",
          "Check transactions, amount, proof, related class or student, invoice status, and draft salary data. If the month is closed, every correction should have a reason and confirmer.",
          "检查交易、金额、凭证、相关班级或学生、发票状态和工资草稿资料。如果月份已结算，每次修改都应有原因和确认人。",
          "ตรวจธุรกรรม ยอดเงิน หลักฐาน คลาสหรือนักเรียนที่เกี่ยวข้อง สถานะใบแจ้งหนี้ และข้อมูลร่างเงินเดือน หากปิดเดือนไปแล้ว ทุกการแก้ควรมีเหตุผลและผู้ยืนยัน",
          "Cek transaksi, nominal, bukti, kelas atau siswa terkait, status tagihan, dan data draf gaji. Jika bulan sudah ditutup, setiap koreksi perlu alasan dan konfirmasi.",
          "Semak transaksi, jumlah, bukti, kelas atau pelajar berkaitan, status invois dan data draf gaji. Jika bulan sudah ditutup, setiap pembetulan perlu sebab dan pengesahan.",
        ), i18n(
          ["Mở báo cáo doanh thu của chi nhánh.", "Đối chiếu từng khoản với chứng từ.", "Gắn khoản thu với lớp hoặc học viên đúng.", "Chuẩn bị dữ liệu lương nháp nếu được giao.", "Gửi lệch số cho người có quyền xác nhận."],
          ["Open the branch income report.", "Compare each amount with proof.", "Connect income to the correct class or student.", "Prepare draft salary data if assigned.", "Send differences to an authorized confirmer."],
          ["打开分校收入报告。", "把每笔金额与凭证核对。", "把收入关联到正确班级或学生。", "如被分配，准备工资草稿资料。", "把差异发送给有权限确认的人。"],
          ["เปิดรายงานรายได้ของสาขา", "เทียบแต่ละยอดกับหลักฐาน", "ผูกรายได้กับคลาสหรือนักเรียนที่ถูก", "เตรียมข้อมูลร่างเงินเดือนถ้าได้รับมอบหมาย", "ส่งยอดที่ต่างให้ผู้มีสิทธิ์ยืนยัน"],
          ["Buka laporan pendapatan cabang.", "Cocokkan tiap nominal dengan bukti.", "Hubungkan pendapatan ke kelas atau siswa tepat.", "Siapkan data draf gaji jika ditugaskan.", "Kirim selisih ke orang berwenang."],
          ["Buka laporan pendapatan cawangan.", "Padankan setiap jumlah dengan bukti.", "Hubungkan pendapatan kepada kelas atau pelajar tepat.", "Sediakan data draf gaji jika ditugaskan.", "Hantar perbezaan kepada orang berkuasa."],
        ), i18n(
          "Đừng sửa số tiền theo cảm giác để báo cáo nhìn đẹp. Tiền luôn cần chứng từ; nếu thiếu chứng từ, việc đúng là ghi nhận thiếu và nhờ đối chiếu.",
          "Do not adjust money by feeling to make reports look good. Money needs proof; if proof is missing, record the gap and request checking.",
          "不要凭感觉修改金额让报告好看。钱款必须有凭证；缺凭证时应记录缺口并请求核对。",
          "อย่าแก้ยอดเงินตามความรู้สึกเพื่อให้รายงานดูดี เงินต้องมีหลักฐาน หากขาดหลักฐาน ให้บันทึกว่ายังขาดและขอให้ตรวจ",
          "Jangan mengubah nominal berdasarkan perasaan agar laporan terlihat bagus. Uang perlu bukti; jika bukti kurang, catat kekurangan dan minta pengecekan.",
          "Jangan mengubah jumlah berdasarkan rasa supaya laporan kelihatan baik. Wang perlu bukti; jika bukti kurang, catat kekurangan dan minta semakan.",
        ), 420)],
        quiz: buildFinanceQuiz(),
      },
      {
        slug: "partner-delegated-people-and-services",
        title: i18n("Nguồn lực và dịch vụ được giao", "Assigned people and services", "被分配的人员与服务", "บุคลากรและบริการที่ได้รับ", "Orang dan layanan yang diberikan", "Orang dan perkhidmatan yang diberi"),
        lessons: [lesson("partner-delegated-people-and-services", i18n("Quản lý người và dịch vụ trong đúng phần việc", "Manage people and services within assigned work", "在分工范围内管理人员和服务", "จัดการคนและบริการในหน้าที่ที่ได้รับ", "Kelola orang dan layanan sesuai tugas", "Urus orang dan perkhidmatan ikut tugas"), "/admin/staff", i18n(
          "Một chi nhánh có thể được giao quản lý nhân sự, dịch vụ, MoovPass, thông báo hoặc một số việc vận hành khác. Điều quan trọng không phải là có bao nhiêu mục trên menu, mà là mục nào thật sự thuộc trách nhiệm của chi nhánh. Khi quản lý người hoặc dịch vụ, mọi thay đổi cần có lý do rõ vì nó ảnh hưởng tới quyền làm việc và trải nghiệm của khách.",
          "A branch may be assigned people, services, MoovPass, notices, or other operations. The important point is not how many menu items exist, but which ones are truly the branch's responsibility. Changes to people or services need clear reasons because they affect work access and customer experience.",
          "分校可能被分配管理人员、服务、MoovPass、通知或其他运营事项。重点不是菜单有多少项，而是哪一项真正属于分校责任。修改人员或服务时需要清楚原因，因为会影响工作权限和客户体验。",
          "สาขาอาจได้รับมอบหมายให้ดูแลบุคลากร บริการ MoovPass ประกาศ หรือการดำเนินงานอื่น จุดสำคัญไม่ใช่มีเมนูกี่รายการ แต่คือรายการใดเป็นความรับผิดชอบของสาขาจริง การเปลี่ยนคนหรือบริการต้องมีเหตุผลชัด เพราะกระทบสิทธิ์ทำงานและประสบการณ์ลูกค้า",
          "Cabang bisa diberi tugas mengelola orang, layanan, MoovPass, pemberitahuan, atau operasi lain. Yang penting bukan jumlah menu, tetapi mana yang benar-benar tanggung jawab cabang. Perubahan pada orang atau layanan perlu alasan jelas karena memengaruhi akses kerja dan pengalaman pelanggan.",
          "Cawangan boleh diberi tugas mengurus orang, perkhidmatan, MoovPass, notis atau operasi lain. Yang penting bukan jumlah menu, tetapi mana yang benar-benar tanggungjawab cawangan. Perubahan pada orang atau perkhidmatan perlu sebab jelas kerana mempengaruhi akses kerja dan pengalaman pelanggan.",
        ), i18n(
          "Kiểm tên nhân sự, vai trò, trạng thái, dịch vụ được giao, người nhận thông báo và nhóm bị ảnh hưởng. Nếu không chắc một việc có thuộc chi nhánh không, hỏi trước khi sửa.",
          "Check staff name, role, status, assigned service, notice recipients, and affected group. If unsure whether something belongs to the branch, ask before editing.",
          "检查人员姓名、角色、状态、被分配服务、通知对象和受影响群体。如不确定某项是否属于分校，修改前先问。",
          "ตรวจชื่อบุคลากร บทบาท สถานะ บริการที่ได้รับ ผู้รับประกาศ และกลุ่มที่ได้รับผล หากไม่แน่ใจว่างานเป็นของสาขาหรือไม่ ให้ถามก่อนแก้",
          "Cek nama staf, peran, status, layanan yang diberikan, penerima pemberitahuan, dan grup terdampak. Jika ragu apakah suatu hal milik cabang, tanya sebelum mengubah.",
          "Semak nama staf, peranan, status, perkhidmatan diberi, penerima notis dan kumpulan terjejas. Jika ragu sama ada sesuatu milik cawangan, tanya sebelum mengubah.",
        ), i18n(
          ["Mở danh sách nhân sự hoặc dịch vụ được giao.", "Tìm đúng người hoặc đúng dịch vụ.", "Đọc trạng thái hiện tại trước khi sửa.", "Ghi lý do nếu thay đổi ảnh hưởng quyền làm việc.", "Gửi thông báo đúng nhóm liên quan, không gửi quá rộng."],
          ["Open assigned people or services.", "Find the correct person or service.", "Read current status before editing.", "Record a reason if work access changes.", "Send notices to the right group, not too broadly."],
          ["打开被分配的人员或服务。", "找到正确人员或服务。", "修改前阅读当前状态。", "如影响工作权限，记录原因。", "把通知发送给正确群体，不要过度发送。"],
          ["เปิดบุคลากรหรือบริการที่ได้รับมอบหมาย", "หาคนหรือบริการให้ถูก", "อ่านสถานะปัจจุบันก่อนแก้", "จดเหตุผลถ้ากระทบสิทธิ์ทำงาน", "ส่งประกาศให้กลุ่มที่ถูก ไม่ส่งกว้างเกิน"],
          ["Buka orang atau layanan yang diberikan.", "Cari orang atau layanan yang tepat.", "Baca status saat ini sebelum mengubah.", "Catat alasan jika akses kerja berubah.", "Kirim pemberitahuan ke grup tepat, jangan terlalu luas."],
          ["Buka orang atau perkhidmatan diberi.", "Cari orang atau perkhidmatan yang tepat.", "Baca status semasa sebelum mengubah.", "Catat sebab jika akses kerja berubah.", "Hantar notis kepada kumpulan tepat, jangan terlalu luas."],
        ), i18n(
          "Đừng tuyển, khóa tài khoản hoặc gửi thông báo hàng loạt chỉ vì thấy nút thao tác. Quyết định liên quan con người và dữ liệu riêng cần có căn cứ.",
          "Do not recruit, disable accounts, or send mass notices just because a button is visible. Decisions about people and private data need evidence.",
          "不要因为看到按钮就招聘、停用账号或群发通知。涉及人员和私人资料的决定必须有依据。",
          "อย่ารับสมัคร ปิดบัญชี หรือส่งประกาศจำนวนมากเพียงเพราะเห็นปุ่ม การตัดสินใจเกี่ยวกับคนและข้อมูลส่วนตัวต้องมีหลักฐาน",
          "Jangan merekrut, menonaktifkan akun, atau mengirim massal hanya karena tombol terlihat. Keputusan tentang orang dan data pribadi perlu dasar.",
          "Jangan merekrut, menyahaktifkan akaun atau menghantar massal hanya kerana butang kelihatan. Keputusan tentang orang dan data peribadi perlu asas.",
        ), 420)],
        quiz: buildServiceQuiz(),
      },
      {
        slug: "partner-quality-reports-certificates",
        title: i18n("Chất lượng, báo cáo và chứng nhận", "Quality, reports, and certificates", "质量、报告与证书", "คุณภาพ รายงาน และใบรับรอง", "Kualitas, laporan, dan sertifikat", "Kualiti, laporan dan sijil"),
        lessons: [
          lesson("partner-reviews-and-reports", i18n("Đánh giá và báo cáo chi nhánh", "Branch reviews and reports", "分校评价与报告", "รีวิวและรายงานสาขา", "Ulasan dan laporan cabang", "Ulasan dan laporan cawangan"), "/admin/reviews", i18n(
            "Đánh giá và báo cáo là cách chi nhánh nhìn lại chất lượng. Một phản hồi lẻ có thể chỉ là cảm nhận của một phụ huynh, nhưng nhiều phản hồi giống nhau là tín hiệu cần xử lý. Báo cáo cuối tháng giúp quản lý thấy lớp nào ổn, lớp nào cần hỗ trợ, doanh thu có khớp không và việc nào còn treo.",
            "Reviews and reports help the branch review quality. One review may be one family's feeling, but repeated similar feedback is a signal to act. Month-end reports help managers see stable classes, classes needing support, whether income matches records, and pending work.",
            "评价和报告帮助分校回看质量。单条反馈可能只是一个家庭的感受，但相似反馈重复出现就是需要处理的信号。月末报告帮助管理者看到哪些班稳定、哪些班需支持、收入是否匹配以及还有哪些未完成工作。",
            "รีวิวและรายงานช่วยให้สาขามองคุณภาพย้อนหลัง รีวิวหนึ่งรายการอาจเป็นความรู้สึกของครอบครัวเดียว แต่ความเห็นคล้ายกันหลายครั้งคือสัญญาณที่ต้องจัดการ รายงานสิ้นเดือนช่วยให้ผู้จัดการเห็นว่าคลาสใดดี คลาสใดต้องช่วย รายได้ตรงไหม และงานใดยังค้าง",
            "Ulasan dan laporan membantu cabang melihat kualitas. Satu ulasan bisa hanya perasaan satu keluarga, tetapi umpan balik serupa yang berulang adalah sinyal untuk bertindak. Laporan akhir bulan membantu manajer melihat kelas stabil, kelas perlu bantuan, pendapatan cocok, dan kerja tertunda.",
            "Ulasan dan laporan membantu cawangan melihat kualiti. Satu ulasan mungkin hanya rasa satu keluarga, tetapi maklum balas serupa berulang ialah isyarat untuk bertindak. Laporan akhir bulan membantu pengurus melihat kelas stabil, kelas perlu bantuan, pendapatan padan dan kerja tertunda.",
          ), i18n(
            "Kiểm lớp, giáo viên, buổi học, nội dung phản hồi, xu hướng lặp lại và người phụ trách xử lý. Báo cáo nên được đọc cùng dữ liệu lớp và doanh thu để thấy toàn cảnh.",
            "Check class, teacher, session, feedback content, repeated patterns, and owner. Reports should be read with class and income data for the full picture.",
            "检查班级、教师、课次、反馈内容、重复趋势和负责人。报告应结合班级和收入资料一起阅读，才能看到全貌。",
            "ตรวจคลาส ครู คาบ เนื้อหาความเห็น รูปแบบที่ซ้ำ และผู้รับผิดชอบ ควรอ่านรายงานร่วมกับข้อมูลคลาสและรายได้เพื่อเห็นภาพรวม",
            "Cek kelas, guru, sesi, isi umpan balik, pola berulang, dan penanggung jawab. Laporan perlu dibaca bersama data kelas dan pendapatan agar terlihat utuh.",
            "Semak kelas, guru, sesi, kandungan maklum balas, pola berulang dan penanggungjawab. Laporan perlu dibaca bersama data kelas dan pendapatan supaya terlihat lengkap.",
          ), i18n(
            ["Mở đánh giá mới của chi nhánh.", "Đọc theo lớp, giáo viên và buổi học.", "Ghi lại phản hồi lặp lại nhiều lần.", "Mở báo cáo cuối tháng để nhìn toàn cảnh.", "Giao việc cải thiện cho người phụ trách rõ ràng."],
            ["Open new branch reviews.", "Read by class, teacher, and session.", "Record feedback that repeats.", "Open month-end reports for the big picture.", "Assign improvement work to a clear owner."],
            ["打开分校新评价。", "按班级、教师和课次阅读。", "记录重复出现的反馈。", "打开月末报告查看全局。", "把改进工作明确交给负责人。"],
            ["เปิดรีวิวใหม่ของสาขา", "อ่านตามคลาส ครู และคาบ", "จดความเห็นที่เกิดซ้ำ", "เปิดรายงานสิ้นเดือนเพื่อดูภาพรวม", "มอบงานปรับปรุงให้ผู้รับผิดชอบชัดเจน"],
            ["Buka ulasan baru cabang.", "Baca berdasarkan kelas, guru, dan sesi.", "Catat umpan balik yang berulang.", "Buka laporan akhir bulan untuk gambaran besar.", "Berikan pekerjaan perbaikan ke penanggung jawab jelas."],
            ["Buka ulasan baru cawangan.", "Baca berdasarkan kelas, guru dan sesi.", "Catat maklum balas berulang.", "Buka laporan akhir bulan untuk gambaran besar.", "Berikan kerja penambahbaikan kepada penanggungjawab jelas."],
          ), i18n(
            "Đừng chỉ xem điểm sao rồi bỏ qua nội dung chữ. Lý do phía sau đánh giá mới là phần giúp chi nhánh cải thiện thật.",
            "Do not look only at stars and ignore the text. The reason behind a review is what helps the branch improve.",
            "不要只看星级而忽略文字。评价背后的原因才真正帮助分校改进。",
            "อย่าดูแค่ดาวแล้วข้ามข้อความ เหตุผลหลังรีวิวคือส่วนที่ช่วยให้สาขาปรับปรุงจริง",
            "Jangan hanya melihat bintang lalu mengabaikan teks. Alasan di balik ulasan adalah bagian yang membantu cabang membaik.",
            "Jangan hanya melihat bintang lalu mengabaikan teks. Sebab di balik ulasan ialah bahagian yang membantu cawangan bertambah baik.",
          ), 240),
          lesson("partner-certificates-and-month-end", i18n("Chứng chỉ và kiểm soát cuối tháng", "Certificates and month-end control", "证书与月末检查", "ใบรับรองและการตรวจสิ้นเดือน", "Sertifikat dan kontrol akhir bulan", "Sijil dan kawalan akhir bulan"), "/admin/certificates", i18n(
            "Chứng chỉ là tài liệu có giá trị với học viên và phụ huynh, nên không được cấp vội. Cuối tháng, chi nhánh cần rà lại lớp, học viên, doanh thu, phản hồi, chứng chỉ và việc còn treo. Checklist cuối tháng không phải giấy tờ cho có; nó giúp tháng sau không phải sửa lại những lỗi cũ.",
            "Certificates matter to students and families, so they should not be issued carelessly. At month end, the branch should review classes, students, income, feedback, certificates, and pending work. The checklist is not paperwork; it prevents the next month from repeating old mistakes.",
            "证书对学生和家长有价值，因此不能草率发放。月末时，分校应复查班级、学生、收入、反馈、证书和未完成事项。月末清单不是形式文件；它帮助下个月避免重复旧错误。",
            "ใบรับรองมีคุณค่ากับนักเรียนและครอบครัว จึงไม่ควรออกอย่างรีบเร่ง สิ้นเดือน สาขาควรตรวจคลาส นักเรียน รายได้ ความเห็น ใบรับรอง และงานค้าง เช็กลิสต์สิ้นเดือนไม่ใช่เอกสารทำไปงั้น แต่ช่วยให้เดือนถัดไปไม่ต้องแก้ข้อผิดพลาดเดิม",
            "Sertifikat penting bagi siswa dan keluarga, jadi tidak boleh diterbitkan sembarangan. Akhir bulan, cabang perlu meninjau kelas, siswa, pendapatan, umpan balik, sertifikat, dan kerja tertunda. Daftar periksa bukan formalitas; itu mencegah bulan berikutnya mengulang kesalahan lama.",
            "Sijil penting bagi pelajar dan keluarga, jadi tidak boleh dikeluarkan sembarangan. Akhir bulan, cawangan perlu menyemak kelas, pelajar, pendapatan, maklum balas, sijil dan kerja tertunda. Senarai semak bukan formaliti; ia mencegah bulan seterusnya mengulang kesalahan lama.",
          ), i18n(
            "Kiểm tên học viên, khóa hoàn thành, điều kiện cấp, mẫu chứng chỉ, ngày cấp và người nhận. Với danh sách kiểm cuối tháng, kiểm việc đã chốt, việc còn treo và người chịu trách nhiệm.",
            "Check student name, completed course, issue condition, certificate template, issue date, and recipient. For month-end, check closed work, pending work, and owner.",
            "检查学生姓名、完成课程、发放条件、证书模板、发放日期和接收人。月末时检查已关闭事项、未完成事项和负责人。",
            "ตรวจชื่อนักเรียน คอร์สที่จบ เงื่อนไขออกใบรับรอง แม่แบบใบรับรอง วันที่ออก และผู้รับ สำหรับสิ้นเดือน ตรวจงานที่ปิดแล้ว งานค้าง และผู้รับผิดชอบ",
            "Cek nama siswa, kursus selesai, syarat penerbitan, templat sertifikat, tanggal terbit, dan penerima. Untuk akhir bulan, cek kerja tertutup, kerja tertunda, dan penanggung jawab.",
            "Semak nama pelajar, kursus selesai, syarat pengeluaran, templat sijil, tarikh keluar dan penerima. Untuk akhir bulan, semak kerja ditutup, kerja tertunda dan penanggungjawab.",
          ), i18n(
            ["Mở danh sách chứng chỉ cần xử lý.", "Đối chiếu học viên và khóa hoàn thành.", "Kiểm mẫu trước khi cấp hoặc gửi.", "Rà danh sách kiểm cuối tháng theo từng nhóm việc.", "Ghi người phụ trách cho các việc còn treo."],
            ["Open certificates to handle.", "Compare student and completed course.", "Check the template before issuing or sending.", "Review the month-end checklist by work group.", "Record the owner for pending work."],
            ["打开需要处理的证书列表。", "核对学生和已完成课程。", "发放或发送前检查模板。", "按工作组复查月末清单。", "记录未完成事项负责人。"],
            ["เปิดรายการใบรับรองที่ต้องจัดการ", "เทียบนักเรียนและคอร์สที่จบ", "ตรวจแม่แบบก่อนออกหรือส่ง", "ตรวจเช็กลิสต์สิ้นเดือนตามกลุ่มงาน", "จดผู้รับผิดชอบสำหรับงานค้าง"],
            ["Buka sertifikat yang perlu ditangani.", "Cocokkan siswa dan kursus selesai.", "Cek templat sebelum menerbitkan atau mengirim.", "Tinjau daftar periksa akhir bulan per kelompok kerja.", "Catat penanggung jawab untuk kerja tertunda."],
            ["Buka sijil yang perlu dikendalikan.", "Padankan pelajar dan kursus selesai.", "Semak templat sebelum mengeluarkan atau menghantar.", "Semak senarai akhir bulan mengikut kumpulan kerja.", "Catat penanggungjawab untuk kerja tertunda."],
          ), i18n(
            "Đừng cấp chứng chỉ chỉ vì phụ huynh hỏi gấp. Cấp sai tên hoặc sai khóa sẽ làm chi nhánh mất thời gian sửa và giảm độ tin cậy.",
            "Do not issue a certificate only because a family asks urgently. Wrong name or course creates rework and lowers trust.",
            "不要仅因家长催促就发证。姓名或课程错误会造成返工，并降低信任。",
            "อย่าออกใบรับรองเพียงเพราะครอบครัวเร่ง ถ้าชื่อหรือคอร์สผิด สาขาต้องเสียเวลาแก้และความน่าเชื่อถือลดลง",
            "Jangan menerbitkan sertifikat hanya karena keluarga mendesak. Nama atau kursus salah membuat cabang bekerja ulang dan kepercayaan turun.",
            "Jangan mengeluarkan sijil hanya kerana keluarga mendesak. Nama atau kursus salah membuat cawangan kerja ulang dan kepercayaan turun.",
          ), 210),
        ],
        quiz: buildQualityQuiz(),
      },
    ],
  };
}
