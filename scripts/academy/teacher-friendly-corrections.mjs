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

const focusHeading = i18n(
  "Thông tin cần nhìn",
  "What to check",
  "需要查看的信息",
  "ข้อมูลที่ต้องดู",
  "Informasi yang perlu dilihat",
  "Maklumat yang perlu dilihat",
);

const processHeading = i18n(
  "Quy trình thao tác",
  "Operating steps",
  "操作步骤",
  "ขั้นตอนการทำงาน",
  "Langkah kerja",
  "Langkah kerja",
);

const avoidHeading = i18n(
  "Lỗi cần tránh",
  "Mistake to avoid",
  "需要避免的错误",
  "ข้อผิดพลาดที่ควรหลีกเลี่ยง",
  "Kesalahan yang perlu dihindari",
  "Kesilapan yang perlu dielakkan",
);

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

function lesson(slug, title, practicePath, intro, focus, flow, avoid, durationSec = 420) {
  return {
    slug,
    title,
    lessonType: "ARTICLE",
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
    options: [
      option("A", correct, true),
      option("B", wrong1),
      option("C", wrong2),
      option("D", wrong3),
    ],
    explanation: Object.fromEntries(LANGS.map((lang) => [lang, `${explanation[lang]} ${prompt[lang]}`])),
  };
}

const explain = {
  scope: i18n(
    "Đáp án đúng giúp giáo viên làm việc trong đúng phạm vi: dùng tài khoản cá nhân, xem lớp được phân công và chuyển việc ngoài quyền cho người phụ trách.",
    "The correct answer keeps teachers in scope: use a personal account, view assigned classes, and hand off work outside their authority.",
    "正确答案能让教师保持在职责范围内：使用个人账号、查看已分配班级，并把超出权限的事项交给负责人。",
    "คำตอบที่ถูกช่วยให้ครูทำงานในขอบเขตของตน: ใช้บัญชีส่วนตัว ดูคลาสที่ได้รับมอบหมาย และส่งต่องานที่เกินสิทธิ์ให้ผู้รับผิดชอบ",
    "Jawaban benar menjaga guru tetap sesuai cakupan: memakai akun pribadi, melihat kelas yang ditugaskan, dan menyerahkan hal di luar wewenang.",
    "Jawapan betul memastikan guru bekerja dalam skop: guna akaun sendiri, lihat kelas ditugaskan dan serahkan perkara di luar kuasa.",
  ),
  schedule: i18n(
    "Đáp án đúng giúp buổi học không bị rối: đọc đúng lịch, vào đúng lớp, điểm danh theo thực tế và ghi chú khi có bất thường.",
    "The correct answer keeps sessions organized: read the right schedule, enter the right class, mark real attendance, and note exceptions.",
    "正确答案能让课堂安排清楚：看准课表、进入正确班级、按实际情况考勤，并记录异常。",
    "คำตอบที่ถูกช่วยให้คาบเรียนไม่สับสน: ดูตารางให้ถูก เข้าให้ถูกคลาส เช็กชื่อจากความจริง และจดบันทึกเมื่อมีสิ่งผิดปกติ",
    "Jawaban benar membuat sesi rapi: baca jadwal tepat, masuk kelas tepat, catat kehadiran nyata, dan beri catatan saat ada hal berbeda.",
    "Jawapan betul memastikan sesi tersusun: baca jadual tepat, masuk kelas tepat, catat kehadiran sebenar dan tulis nota jika ada perkara luar biasa.",
  ),
  classwork: i18n(
    "Đáp án đúng giúp giáo viên chuẩn bị bài rõ ràng: xem nội dung lớp, dạy theo bài được giao và ghi lại điều cần theo dõi sau buổi học.",
    "The correct answer helps teachers prepare clearly: review class content, teach the assigned material, and record follow-up needs after class.",
    "正确答案帮助教师清楚备课：查看班级内容、教授已安排的材料，并记录课后需要跟进的事项。",
    "คำตอบที่ถูกช่วยให้ครูเตรียมสอนได้ชัดเจน: ตรวจเนื้อหาคลาส สอนตามบทที่ได้รับ และจดสิ่งที่ต้องติดตามหลังเรียน",
    "Jawaban benar membantu guru menyiapkan kelas: lihat isi kelas, ajar materi yang ditugaskan, dan catat tindak lanjut setelah sesi.",
    "Jawapan betul membantu guru bersedia: semak kandungan kelas, ajar bahan ditugaskan dan catat susulan selepas sesi.",
  ),
  assignment: i18n(
    "Đáp án đúng giữ bài tập dễ theo dõi: giao rõ yêu cầu, xem bài nộp, chấm công bằng và phản hồi bằng lời dễ hiểu.",
    "The correct answer keeps assignments easy to follow: give clear requirements, review submissions, grade fairly, and write understandable feedback.",
    "正确答案让作业容易跟进：清楚布置要求、查看提交内容、公平评分，并写出易懂反馈。",
    "คำตอบที่ถูกทำให้งานติดตามง่าย: สั่งงานให้ชัด ตรวจงานที่ส่ง ให้คะแนนอย่างเป็นธรรม และเขียนคำแนะนำให้เข้าใจง่าย",
    "Jawaban benar membuat tugas mudah diikuti: beri instruksi jelas, lihat kiriman, nilai dengan adil, dan tulis umpan balik mudah dipahami.",
    "Jawapan betul menjadikan tugasan mudah diikuti: beri arahan jelas, semak hantaran, beri markah adil dan tulis maklum balas mudah faham.",
  ),
  report: i18n(
    "Đáp án đúng giúp phụ huynh hiểu tình hình học tập: ghi nhận cụ thể, dùng lời tôn trọng và không hứa điều ngoài phạm vi giáo viên.",
    "The correct answer helps families understand learning progress: record specifics, use respectful language, and avoid promises outside teacher scope.",
    "正确答案帮助家长理解学习进度：记录具体情况、使用尊重的表达，并避免承诺教师职责外的事项。",
    "คำตอบที่ถูกช่วยให้ครอบครัวเข้าใจพัฒนาการเรียน: บันทึกให้เฉพาะเจาะจง ใช้ถ้อยคำสุภาพ และไม่สัญญาเรื่องที่เกินหน้าที่ครู",
    "Jawaban benar membantu keluarga memahami perkembangan belajar: catat hal spesifik, gunakan bahasa sopan, dan jangan menjanjikan hal di luar tugas guru.",
    "Jawapan betul membantu keluarga faham perkembangan belajar: catat perkara khusus, guna bahasa hormat dan jangan berjanji perkara di luar tugas guru.",
  ),
  safety: i18n(
    "Đáp án đúng giữ thông tin lớp an toàn: đọc thông báo, dùng lớp trực tuyến đúng mục đích và bảo vệ tài khoản cá nhân.",
    "The correct answer keeps class information safe: read notices, use live class tools for learning, and protect the personal account.",
    "正确答案能保护班级信息：阅读通知、把直播课堂用于学习，并保护个人账号。",
    "คำตอบที่ถูกช่วยรักษาข้อมูลคลาสให้ปลอดภัย: อ่านประกาศ ใช้เครื่องมือเรียนสดเพื่อการเรียน และปกป้องบัญชีส่วนตัว",
    "Jawaban benar menjaga informasi kelas aman: baca pemberitahuan, gunakan kelas live untuk belajar, dan lindungi akun pribadi.",
    "Jawapan betul menjaga maklumat kelas selamat: baca notis, guna kelas langsung untuk pembelajaran dan lindungi akaun sendiri.",
  ),
};

const wrong = {
  payroll: i18n("Tính lương giáo viên", "Calculate teacher payroll", "计算教师工资", "คำนวณเงินเดือนครู", "Menghitung payroll guru", "Mengira payroll guru"),
  invoice: i18n("Xử lý hóa đơn học phí", "Handle tuition invoices", "处理学费发票", "จัดการใบแจ้งหนี้ค่าเรียน", "Menangani invoice biaya belajar", "Mengurus invois yuran belajar"),
  allClasses: i18n("Mở mọi lớp của trung tâm", "Open every class in the center", "查看中心所有班级", "เปิดทุกคลาสของศูนย์", "Membuka semua kelas pusat", "Membuka semua kelas pusat"),
  otherAccount: i18n("Dùng tài khoản của đồng nghiệp", "Use a colleague's account", "使用同事账号", "ใช้บัญชีของเพื่อนร่วมงาน", "Memakai akun rekan kerja", "Menggunakan akaun rakan sekerja"),
  guess: i18n("Đoán thông tin còn thiếu", "Guess missing information", "猜测缺少的信息", "เดาข้อมูลที่ยังขาด", "Menebak informasi yang kurang", "Meneka maklumat yang kurang"),
  delete: i18n("Xóa dữ liệu để làm lại", "Delete data and start over", "删除资料后重做", "ลบข้อมูลแล้วทำใหม่", "Menghapus data lalu mulai ulang", "Memadam data lalu mula semula"),
  parentPassword: i18n("Hỏi mật khẩu của phụ huynh", "Ask for the parent's password", "询问家长密码", "ขอรหัสผ่านของผู้ปกครอง", "Meminta kata sandi orang tua", "Meminta kata laluan ibu bapa"),
  fakeAttendance: i18n("Điểm danh cho đủ số", "Mark attendance just to fill the list", "为了凑数而考勤", "เช็กชื่อให้ครบจำนวนเท่านั้น", "Mengisi kehadiran hanya agar lengkap", "Mengisi kehadiran hanya supaya lengkap"),
  promiseFee: i18n("Hứa giảm phí hoặc hoàn tiền", "Promise discounts or refunds", "承诺折扣或退款", "สัญญาลดราคาหรือคืนเงิน", "Menjanjikan diskon atau pengembalian dana", "Berjanji diskaun atau pulangan wang"),
};

function buildScopeQuiz() {
  return { questions: [
    question(i18n("Khi bắt đầu dùng tài khoản giáo viên, việc đầu tiên nên làm là gì?", "When starting with a teacher account, what should be done first?", "开始使用教师账号时，第一件事应该做什么？", "เมื่อเริ่มใช้บัญชีครู ควรทำอะไรก่อน?", "Saat mulai memakai akun guru, apa yang perlu dilakukan dulu?", "Apabila mula menggunakan akaun guru, apa yang perlu dibuat dahulu?"), i18n("Kiểm tra hồ sơ cá nhân và thông tin liên hệ của mình", "Check the personal profile and contact details", "检查个人资料和联系方式", "ตรวจโปรไฟล์ส่วนตัวและข้อมูลติดต่อ", "Memeriksa profil pribadi dan kontak", "Menyemak profil peribadi dan kontak"), wrong.otherAccount, wrong.payroll, wrong.invoice, explain.scope),
    question(i18n("Giáo viên nên dùng tài khoản nào để dạy và ghi nhận buổi học?", "Which account should a teacher use for teaching and records?", "教师应该用哪个账号上课并记录课堂？", "ครูควรใช้บัญชีใดในการสอนและบันทึกคาบเรียน?", "Akun mana yang dipakai guru untuk mengajar dan mencatat sesi?", "Akaun mana patut digunakan guru untuk mengajar dan merekod sesi?"), i18n("Tài khoản cá nhân được cấp cho chính giáo viên đó", "The personal account assigned to that teacher", "分配给该教师本人的个人账号", "บัญชีส่วนตัวที่มอบให้ครูคนนั้น", "Akun pribadi yang diberikan kepada guru tersebut", "Akaun peribadi yang diberikan kepada guru tersebut"), wrong.otherAccount, wrong.allClasses, wrong.guess, explain.scope),
    question(i18n("Nếu không thấy lớp mình phụ trách, giáo viên nên làm gì?", "If an assigned class is missing, what should the teacher do?", "如果看不到自己负责的班级，教师应该怎么做？", "ถ้าไม่เห็นคลาสที่ตนรับผิดชอบ ครูควรทำอย่างไร?", "Jika kelas yang ditugaskan tidak terlihat, apa yang guru lakukan?", "Jika kelas ditugaskan tidak kelihatan, apa yang guru perlu buat?"), i18n("Báo tên lớp và thời gian cho học vụ hoặc quản lý kiểm tra", "Report the class name and time to academic staff or a manager", "把班级名称和时间告知教务或管理者检查", "แจ้งชื่อคลาสและเวลาให้ฝ่ายวิชาการหรือผู้จัดการตรวจ", "Melaporkan nama kelas dan waktu ke akademik atau manajer", "Melaporkan nama kelas dan masa kepada akademik atau pengurus"), wrong.guess, wrong.allClasses, wrong.delete, explain.scope),
    question(i18n("Giáo viên có cần tự xử lý học phí của học viên không?", "Should teachers handle student tuition?", "教师需要自己处理学生学费吗？", "ครูต้องจัดการค่าเรียนของนักเรียนเองไหม?", "Apakah guru perlu menangani biaya belajar siswa?", "Adakah guru perlu mengurus yuran belajar pelajar?"), i18n("Không, việc đó thuộc bộ phận phù hợp khác", "No, that belongs to the appropriate team", "不需要，那属于相应团队处理", "ไม่ต้อง เรื่องนั้นเป็นหน้าที่ของทีมที่เกี่ยวข้อง", "Tidak, itu milik tim yang sesuai", "Tidak, itu tugas pasukan yang sesuai"), wrong.invoice, wrong.payroll, wrong.guess, explain.scope),
    question(i18n("Thông tin nào không nên chia sẻ khi nhờ hỗ trợ?", "What information should not be shared when asking for help?", "寻求协助时不应该分享什么信息？", "เมื่อขอความช่วยเหลือ ไม่ควรแชร์ข้อมูลใด?", "Informasi apa yang tidak boleh dibagikan saat meminta bantuan?", "Maklumat apa tidak patut dikongsi semasa meminta bantuan?"), i18n("Mật khẩu hoặc mã đăng nhập cá nhân", "Password or personal sign-in code", "密码或个人登录码", "รหัสผ่านหรือรหัสเข้าสู่ระบบส่วนตัว", "Kata sandi atau kode masuk pribadi", "Kata laluan atau kod log masuk peribadi"), wrong.guess, wrong.invoice, wrong.allClasses, explain.scope),
    question(i18n("Phạm vi tài khoản giáo viên dùng để nhắc điều gì?", "What does teacher account scope remind us?", "教师账号范围提醒我们什么？", "ขอบเขตบัญชีครูเตือนเรื่องอะไร?", "Cakupan akun guru mengingatkan hal apa?", "Skop akaun guru mengingatkan perkara apa?"), i18n("Chỉ làm dữ liệu của lớp và học viên được phân công", "Work only with assigned class and student data", "只处理已分配班级和学生资料", "ทำเฉพาะข้อมูลของคลาสและนักเรียนที่ได้รับมอบหมาย", "Hanya mengerjakan data kelas dan siswa yang ditugaskan", "Hanya mengurus data kelas dan pelajar yang ditugaskan"), wrong.allClasses, wrong.payroll, wrong.delete, explain.scope),
  ] };
}

function buildScheduleQuiz() {
  return { questions: [
    question(i18n("Trước buổi dạy, giáo viên nên kiểm tra gì trên lịch?", "Before teaching, what should the teacher check on the schedule?", "上课前，教师应在课表查看什么？", "ก่อนสอน ครูควรดูอะไรในตาราง?", "Sebelum mengajar, apa yang guru cek di jadwal?", "Sebelum mengajar, apa yang guru semak pada jadual?"), i18n("Tên lớp, giờ học, học viên và ghi chú cần chuẩn bị", "Class name, time, students, and preparation notes", "班级名称、时间、学生和备课备注", "ชื่อคลาส เวลา นักเรียน และหมายเหตุที่ต้องเตรียม", "Nama kelas, waktu, siswa, dan catatan persiapan", "Nama kelas, masa, pelajar dan nota persediaan"), wrong.payroll, wrong.invoice, wrong.allClasses, explain.schedule),
    question(i18n("Điểm danh đúng nghĩa là gì?", "What does proper attendance mean?", "正确考勤是什么意思？", "การเช็กชื่อที่ถูกต้องหมายถึงอะไร?", "Apa arti absensi yang benar?", "Apa maksud kehadiran yang betul?"), i18n("Ghi theo tình hình có mặt thực tế của từng học viên", "Record each student's real presence", "按每位学生实际到课情况记录", "บันทึกตามการมาเรียนจริงของนักเรียนแต่ละคน", "Mencatat kehadiran nyata setiap siswa", "Mencatat kehadiran sebenar setiap pelajar"), wrong.fakeAttendance, wrong.guess, wrong.delete, explain.schedule),
    question(i18n("Nếu học viên đến muộn hoặc nghỉ có lý do, giáo viên nên làm gì?", "If a student is late or absent with a reason, what should the teacher do?", "如果学生迟到或请假，教师应该怎么做？", "ถ้านักเรียนมาสายหรือขาดโดยมีเหตุผล ครูควรทำอย่างไร?", "Jika siswa terlambat atau absen dengan alasan, apa yang guru lakukan?", "Jika pelajar lewat atau tidak hadir dengan sebab, apa yang guru perlu buat?"), i18n("Cập nhật trạng thái đúng và ghi chú ngắn gọn", "Set the correct status and add a short note", "设置正确状态并写简短备注", "ตั้งสถานะให้ถูกและเพิ่มหมายเหตุสั้น ๆ", "Mengatur status tepat dan menulis catatan singkat", "Menetapkan status tepat dan menulis nota ringkas"), wrong.fakeAttendance, wrong.parentPassword, wrong.invoice, explain.schedule),
    question(i18n("Khi lịch trên hệ thống khác với thông tin ngoài đời, nên xử lý thế nào?", "When the schedule differs from real-life information, what should be done?", "当系统课表和实际信息不一致时，应如何处理？", "เมื่อตารางในระบบไม่ตรงกับข้อมูลจริง ควรทำอย่างไร?", "Saat jadwal sistem berbeda dari informasi nyata, apa yang dilakukan?", "Apabila jadual sistem berbeza daripada maklumat sebenar, apa yang dibuat?"), i18n("Dừng lại, xác nhận với người phụ trách rồi mới ghi nhận", "Pause, confirm with the responsible person, then record", "先暂停，向负责人确认后再记录", "หยุดก่อน ยืนยันกับผู้รับผิดชอบ แล้วจึงบันทึก", "Berhenti dulu, konfirmasi ke penanggung jawab, lalu catat", "Berhenti dahulu, sahkan dengan penanggungjawab, kemudian catat"), wrong.guess, wrong.delete, wrong.allClasses, explain.schedule),
    question(i18n("Sau khi điểm danh, giáo viên nên kiểm tra lại điều gì?", "After attendance, what should the teacher recheck?", "考勤后，教师应再次检查什么？", "หลังเช็กชื่อ ครูควรตรวจซ้ำเรื่องอะไร?", "Setelah absensi, apa yang guru cek ulang?", "Selepas kehadiran, apa yang guru semak semula?"), i18n("Số học viên và trạng thái đã khớp với buổi học", "Student count and statuses match the session", "学生人数和状态与本节课一致", "จำนวนและสถานะนักเรียนตรงกับคาบเรียน", "Jumlah siswa dan status cocok dengan sesi", "Bilangan pelajar dan status sepadan dengan sesi"), wrong.invoice, wrong.payroll, wrong.otherAccount, explain.schedule),
    question(i18n("Nếu không chắc trạng thái điểm danh, giáo viên nên chọn cách nào?", "If unsure about attendance status, what should the teacher choose?", "如果不确定考勤状态，教师应选择什么做法？", "ถ้าไม่แน่ใจสถานะเช็กชื่อ ครูควรเลือกวิธีใด?", "Jika tidak yakin status absensi, apa yang guru pilih?", "Jika tidak pasti status kehadiran, apa yang guru pilih?"), i18n("Hỏi lại hoặc ghi chú rõ, không tự đoán", "Ask again or note clearly; do not guess", "再次询问或清楚备注，不要猜测", "ถามอีกครั้งหรือจดให้ชัด อย่าเดา", "Tanya lagi atau beri catatan jelas, jangan menebak", "Tanya lagi atau beri nota jelas, jangan meneka"), wrong.guess, wrong.fakeAttendance, wrong.delete, explain.schedule),
  ] };
}

function buildClassworkQuiz() {
  return { questions: [
    question(i18n("Trước khi vào lớp, giáo viên nên đọc phần nào?", "Before class, what should the teacher read?", "上课前教师应阅读什么？", "ก่อนเข้าเรียน ครูควรอ่านส่วนใด?", "Sebelum masuk kelas, apa yang guru baca?", "Sebelum masuk kelas, apa yang guru baca?"), i18n("Nội dung bài, mục tiêu buổi học và ghi chú của lớp", "Lesson content, session goal, and class notes", "课程内容、课堂目标和班级备注", "เนื้อหาบทเรียน เป้าหมายคาบ และหมายเหตุของคลาส", "Isi pelajaran, tujuan sesi, dan catatan kelas", "Kandungan pelajaran, matlamat sesi dan nota kelas"), wrong.payroll, wrong.invoice, wrong.allClasses, explain.classwork),
    question(i18n("Nếu nội dung bài học chưa rõ, giáo viên nên làm gì?", "If lesson content is unclear, what should the teacher do?", "如果课程内容不清楚，教师应该怎么做？", "ถ้าเนื้อหาบทเรียนไม่ชัด ครูควรทำอย่างไร?", "Jika isi pelajaran belum jelas, apa yang guru lakukan?", "Jika kandungan pelajaran belum jelas, apa yang guru perlu buat?"), i18n("Hỏi học vụ hoặc người quản lý lớp trước khi dạy", "Ask academic staff or the class manager before teaching", "上课前询问教务或班级管理者", "ถามฝ่ายวิชาการหรือผู้ดูแลคลาสก่อนสอน", "Bertanya ke akademik atau pengelola kelas sebelum mengajar", "Bertanya kepada akademik atau pengurus kelas sebelum mengajar"), wrong.guess, wrong.delete, wrong.otherAccount, explain.classwork),
    question(i18n("Trong lớp, giáo viên nên ghi lại điều gì?", "During class, what should the teacher record?", "课堂中教师应记录什么？", "ระหว่างเรียน ครูควรบันทึกอะไร?", "Selama kelas, apa yang guru catat?", "Semasa kelas, apa yang guru catat?"), i18n("Điểm học viên cần luyện thêm và điều cần theo dõi buổi sau", "What students need to practice and what to follow next session", "学生需要加强的内容和下节课要跟进的事项", "สิ่งที่นักเรียนต้องฝึกเพิ่มและเรื่องที่ต้องติดตามคาบหน้า", "Hal yang perlu siswa latih dan tindak lanjut sesi berikutnya", "Perkara yang perlu pelajar latih dan susulan sesi seterusnya"), wrong.invoice, wrong.payroll, wrong.fakeAttendance, explain.classwork),
    question(i18n("Giáo viên có nên dạy khác hẳn nội dung lớp mà không báo ai không?", "Should a teacher teach completely different content without telling anyone?", "教师可以不告知任何人而教授完全不同的内容吗？", "ครูควรสอนเนื้อหาที่ต่างไปมากโดยไม่บอกใครไหม?", "Apakah guru boleh mengajar materi sangat berbeda tanpa memberi tahu siapa pun?", "Adakah guru boleh mengajar kandungan sangat berbeza tanpa memberitahu sesiapa?"), i18n("Không, cần bám mục tiêu lớp hoặc trao đổi trước", "No, follow class goals or discuss first", "不可以，应遵循班级目标或先沟通", "ไม่ควร ต้องยึดเป้าหมายคลาสหรือคุยก่อน", "Tidak, ikuti tujuan kelas atau diskusikan dulu", "Tidak, ikut matlamat kelas atau bincang dahulu"), wrong.guess, wrong.allClasses, wrong.delete, explain.classwork),
    question(i18n("Sau buổi học, ghi chú tốt nên giúp ai?", "After class, who should a good note help?", "课后好的备注应该帮助谁？", "หลังเรียน หมายเหตุที่ดีควรช่วยใคร?", "Setelah kelas, catatan yang baik membantu siapa?", "Selepas kelas, nota baik membantu siapa?"), i18n("Giáo viên buổi sau, học vụ và phụ huynh khi cần xem tiến độ", "Next teacher, academic staff, and families who need progress context", "下一位教师、教务以及需要了解进度的家长", "ครูคาบถัดไป ฝ่ายวิชาการ และครอบครัวที่ต้องดูความคืบหน้า", "Guru berikutnya, akademik, dan keluarga yang perlu konteks progres", "Guru seterusnya, akademik dan keluarga yang perlukan konteks progres"), wrong.invoice, wrong.payroll, wrong.parentPassword, explain.classwork),
    question(i18n("Khi gặp vấn đề trong lớp, cách ghi nhận nào dễ hiểu nhất?", "When there is a class issue, which record is easiest to understand?", "课堂出现问题时，哪种记录最容易理解？", "เมื่อมีปัญหาในคลาส การบันทึกแบบใดเข้าใจง่ายที่สุด?", "Saat ada masalah kelas, catatan mana paling mudah dipahami?", "Apabila ada isu kelas, nota mana paling mudah difahami?"), i18n("Ghi ai liên quan, chuyện gì xảy ra và bước tiếp theo", "Record who is involved, what happened, and the next step", "记录相关人员、发生的事情和下一步", "จดว่าเกี่ยวกับใคร เกิดอะไรขึ้น และขั้นตอนถัดไป", "Catat siapa terkait, apa yang terjadi, dan langkah berikutnya", "Catat siapa terlibat, apa berlaku dan langkah seterusnya"), wrong.guess, wrong.delete, wrong.fakeAttendance, explain.classwork),
  ] };
}

function buildAssignmentQuiz() {
  return { questions: [
    question(i18n("Một bài tập dễ hiểu cần có gì?", "What should an understandable assignment include?", "一份清楚的作业应包含什么？", "งานที่เข้าใจง่ายควรมีอะไร?", "Tugas yang mudah dipahami perlu berisi apa?", "Tugasan yang mudah difahami perlu ada apa?"), i18n("Yêu cầu rõ, hạn nộp và cách học viên biết mình cần làm gì", "Clear requirements, due time, and what students need to do", "清楚要求、截止时间，以及学生需要做什么", "คำสั่งชัด กำหนดส่ง และสิ่งที่นักเรียนต้องทำ", "Instruksi jelas, batas waktu, dan apa yang perlu dikerjakan siswa", "Arahan jelas, tarikh akhir dan apa yang perlu dibuat pelajar"), wrong.guess, wrong.invoice, wrong.payroll, explain.assignment),
    question(i18n("Khi xem bài nộp, giáo viên nên kiểm tra gì?", "When reviewing a submission, what should the teacher check?", "查看作业提交时教师应检查什么？", "เมื่อตรวจงานที่ส่ง ครูควรดูอะไร?", "Saat melihat kiriman tugas, apa yang guru cek?", "Semasa menyemak hantaran tugasan, apa yang guru semak?"), i18n("Đúng học viên, đúng bài và nội dung đã nộp", "Correct student, correct assignment, and submitted content", "学生正确、作业正确、内容已提交", "นักเรียนถูก งานถูก และเนื้อหาที่ส่งมา", "Siswa benar, tugas benar, dan isi yang dikirim", "Pelajar betul, tugasan betul dan kandungan dihantar"), wrong.allClasses, wrong.parentPassword, wrong.delete, explain.assignment),
    question(i18n("Phản hồi tốt nên viết như thế nào?", "How should good feedback be written?", "好的反馈应如何书写？", "คำแนะนำที่ดีควรเขียนอย่างไร?", "Bagaimana umpan balik yang baik ditulis?", "Bagaimana maklum balas baik ditulis?"), i18n("Cụ thể, lịch sự và chỉ ra học viên nên cải thiện gì", "Specific, respectful, and clear about what to improve", "具体、有礼貌，并指出应改进的内容", "เฉพาะเจาะจง สุภาพ และบอกว่าควรพัฒนาอะไร", "Spesifik, sopan, dan jelas tentang hal yang perlu diperbaiki", "Khusus, hormat dan jelas tentang perkara yang perlu diperbaiki"), wrong.guess, wrong.fakeAttendance, wrong.invoice, explain.assignment),
    question(i18n("Nếu bài nộp thiếu file hoặc sai yêu cầu, giáo viên nên làm gì?", "If a submission misses a file or misses requirements, what should the teacher do?", "如果提交缺少文件或不符合要求，教师应怎么做？", "ถ้างานที่ส่งขาดไฟล์หรือไม่ตรงคำสั่ง ครูควรทำอย่างไร?", "Jika kiriman kurang file atau tidak sesuai instruksi, apa yang guru lakukan?", "Jika hantaran kurang fail atau tidak ikut arahan, apa yang guru perlu buat?"), i18n("Ghi rõ thiếu gì và hướng dẫn học viên nộp lại đúng cách", "State what is missing and guide the student to resubmit correctly", "说明缺少什么，并指导学生正确重新提交", "ระบุว่าขาดอะไร และแนะนำให้นักเรียนส่งใหม่ให้ถูก", "Tulis apa yang kurang dan arahkan siswa mengirim ulang dengan benar", "Tulis apa yang kurang dan pandu pelajar hantar semula dengan betul"), wrong.delete, wrong.guess, wrong.payroll, explain.assignment),
    question(i18n("Khi chấm điểm, giáo viên nên dựa vào đâu?", "When grading, what should the teacher rely on?", "评分时教师应依据什么？", "เมื่อตรวจให้คะแนน ครูควรอิงอะไร?", "Saat memberi nilai, guru perlu berpegang pada apa?", "Semasa memberi markah, guru perlu berdasarkan apa?"), i18n("Tiêu chí bài tập và nội dung học viên đã nộp", "Assignment criteria and what the student submitted", "作业标准和学生提交内容", "เกณฑ์งานและสิ่งที่นักเรียนส่ง", "Kriteria tugas dan isi yang dikirim siswa", "Kriteria tugasan dan kandungan yang dihantar pelajar"), wrong.guess, wrong.parentPassword, wrong.invoice, explain.assignment),
    question(i18n("Giáo viên có nên xóa bài nộp vì chấm nhầm không?", "Should a teacher delete a submission because of a grading mistake?", "教师应因为评分错误而删除提交内容吗？", "ครูควรลบงานที่ส่งเพราะให้คะแนนผิดไหม?", "Apakah guru perlu menghapus kiriman karena salah nilai?", "Adakah guru perlu memadam hantaran kerana tersalah markah?"), i18n("Không, nên kiểm tra lại và sửa phản hồi hoặc điểm theo quy trình", "No, recheck and correct feedback or score according to process", "不应，应复核后按流程修改反馈或分数", "ไม่ควร ควรตรวจซ้ำและแก้คำแนะนำหรือคะแนนตามขั้นตอน", "Tidak, cek ulang lalu perbaiki umpan balik atau nilai sesuai proses", "Tidak, semak semula lalu betulkan maklum balas atau markah ikut proses"), wrong.delete, wrong.guess, wrong.otherAccount, explain.assignment),
  ] };
}

function buildReportQuiz() {
  return { questions: [
    question(i18n("Báo cáo học tập nên nói về điều gì?", "What should a learning report describe?", "学习报告应说明什么？", "รายงานการเรียนควรพูดถึงอะไร?", "Laporan belajar sebaiknya menjelaskan apa?", "Laporan belajar patut menerangkan apa?"), i18n("Tiến độ, điểm mạnh, điểm cần luyện và gợi ý tiếp theo", "Progress, strengths, practice needs, and next suggestions", "进度、优点、需要练习的地方和下一步建议", "ความคืบหน้า จุดแข็ง จุดที่ต้องฝึก และคำแนะนำถัดไป", "Progres, kelebihan, hal yang perlu dilatih, dan saran berikutnya", "Progres, kekuatan, perkara perlu dilatih dan cadangan seterusnya"), wrong.invoice, wrong.payroll, wrong.parentPassword, explain.report),
    question(i18n("Khi nhắn phụ huynh, giọng văn nào phù hợp?", "When messaging families, what tone is suitable?", "给家长发消息时，什么语气合适？", "เมื่อติดต่อครอบครัว ควรใช้น้ำเสียงแบบใด?", "Saat mengirim pesan ke keluarga, nada seperti apa yang tepat?", "Semasa menghantar mesej kepada keluarga, nada apa yang sesuai?"), i18n("Rõ ràng, tôn trọng và tập trung vào việc học", "Clear, respectful, and focused on learning", "清楚、尊重，并聚焦学习", "ชัดเจน สุภาพ และเน้นเรื่องการเรียน", "Jelas, sopan, dan fokus pada belajar", "Jelas, hormat dan fokus kepada pembelajaran"), wrong.promiseFee, wrong.parentPassword, wrong.guess, explain.report),
    question(i18n("Giáo viên không nên hứa điều gì với phụ huynh?", "What should teachers avoid promising families?", "教师应避免向家长承诺什么？", "ครูไม่ควรสัญญาอะไรกับครอบครัว?", "Apa yang tidak boleh dijanjikan guru kepada keluarga?", "Apa yang tidak patut dijanjikan guru kepada keluarga?"), i18n("Giảm phí, hoàn tiền hoặc thay đổi lớp ngoài quyền", "Discounts, refunds, or class changes outside authority", "折扣、退款或超出权限的换班", "ส่วนลด คืนเงิน หรือเปลี่ยนคลาสที่เกินสิทธิ์", "Diskon, pengembalian dana, atau perubahan kelas di luar wewenang", "Diskaun, pulangan wang atau perubahan kelas di luar kuasa"), wrong.invoice, wrong.payroll, wrong.fakeAttendance, explain.report),
    question(i18n("Nếu phụ huynh hỏi chuyện ngoài chuyên môn dạy học, giáo viên nên làm gì?", "If a family asks about matters outside teaching, what should the teacher do?", "如果家长询问教学以外的事项，教师应怎么做？", "ถ้าครอบครัวถามเรื่องนอกเหนือการสอน ครูควรทำอย่างไร?", "Jika keluarga bertanya hal di luar pengajaran, apa yang guru lakukan?", "Jika keluarga bertanya perkara di luar pengajaran, apa yang guru perlu buat?"), i18n("Ghi nhận câu hỏi và chuyển người phụ trách phù hợp", "Record the question and hand it to the right person", "记录问题并交给合适负责人", "บันทึกคำถามและส่งต่อให้ผู้รับผิดชอบที่เหมาะสม", "Catat pertanyaan dan serahkan ke orang yang tepat", "Catat pertanyaan dan serahkan kepada orang yang tepat"), wrong.guess, wrong.promiseFee, wrong.parentPassword, explain.report),
    question(i18n("Thông tin nào giúp báo cáo dễ tin hơn?", "What makes a report more trustworthy?", "什么信息让报告更可信？", "ข้อมูลใดทำให้รายงานน่าเชื่อถือขึ้น?", "Informasi apa yang membuat laporan lebih dipercaya?", "Maklumat apa membuat laporan lebih dipercayai?"), i18n("Ví dụ cụ thể từ buổi học và nhận xét có căn cứ", "Specific examples from class and evidence-based comments", "课堂中的具体例子和有依据的评价", "ตัวอย่างจริงจากคาบเรียนและความเห็นที่มีหลักฐาน", "Contoh nyata dari kelas dan komentar berdasar bukti", "Contoh nyata daripada kelas dan komen berdasarkan bukti"), wrong.guess, wrong.invoice, wrong.delete, explain.report),
    question(i18n("Trước khi gửi báo cáo, giáo viên nên kiểm tra lại gì?", "Before sending a report, what should the teacher recheck?", "发送报告前，教师应再次检查什么？", "ก่อนส่งรายงาน ครูควรตรวจซ้ำเรื่องอะไร?", "Sebelum mengirim laporan, apa yang guru cek ulang?", "Sebelum menghantar laporan, apa yang guru semak semula?"), i18n("Đúng học viên, đúng lớp, nội dung lịch sự và không lộ dữ liệu người khác", "Correct student, correct class, respectful content, and no other person's data", "学生正确、班级正确、内容得体，并且没有泄露他人资料", "นักเรียนถูก คลาสถูก เนื้อหาสุภาพ และไม่เปิดเผยข้อมูลคนอื่น", "Siswa benar, kelas benar, isi sopan, dan tidak membuka data orang lain", "Pelajar betul, kelas betul, kandungan sopan dan tidak mendedahkan data orang lain"), wrong.allClasses, wrong.parentPassword, wrong.guess, explain.report),
  ] };
}

function buildSafetyQuiz() {
  return { questions: [
    question(i18n("Thông báo quan trọng nên được xử lý thế nào?", "How should important notices be handled?", "重要通知应如何处理？", "ประกาศสำคัญควรจัดการอย่างไร?", "Bagaimana menangani pemberitahuan penting?", "Bagaimana mengendalikan notis penting?"), i18n("Đọc kỹ, làm việc cần thiết và ghi nhớ hạn hoặc thay đổi liên quan", "Read carefully, take needed action, and note deadlines or changes", "仔细阅读，完成必要事项，并记住期限或相关变化", "อ่านให้ละเอียด ทำสิ่งที่จำเป็น และจำกำหนดเวลาหรือการเปลี่ยนแปลง", "Baca teliti, lakukan tindakan perlu, dan catat tenggat atau perubahan", "Baca teliti, buat tindakan perlu dan catat tarikh akhir atau perubahan"), wrong.delete, wrong.invoice, wrong.payroll, explain.safety),
    question(i18n("HybeLive nên dùng cho mục đích gì?", "What should HybeLive be used for?", "HybeLive 应用于什么目的？", "HybeLive ควรใช้เพื่ออะไร?", "HybeLive dipakai untuk tujuan apa?", "HybeLive digunakan untuk tujuan apa?"), i18n("Tổ chức buổi học trực tuyến đúng lớp và đúng học viên", "Run the correct online class for the correct students", "为正确班级和学生进行线上课程", "จัดคาบเรียนออนไลน์ให้ถูกคลาสและถูกนักเรียน", "Mengadakan kelas online untuk kelas dan siswa yang tepat", "Mengendalikan kelas dalam talian untuk kelas dan pelajar yang tepat"), wrong.parentPassword, wrong.invoice, wrong.allClasses, explain.safety),
    question(i18n("Trước khi vào lớp trực tuyến, giáo viên nên kiểm tra gì?", "Before joining an online class, what should the teacher check?", "进入线上课堂前，教师应检查什么？", "ก่อนเข้าคลาสออนไลน์ ครูควรตรวจอะไร?", "Sebelum masuk kelas online, apa yang guru cek?", "Sebelum masuk kelas dalam talian, apa yang guru semak?"), i18n("Đúng lớp, giờ học, thiết bị và tài liệu cần dùng", "Correct class, time, device, and needed materials", "班级、时间、设备和所需资料正确", "คลาส เวลา อุปกรณ์ และสื่อที่ต้องใช้ถูกต้อง", "Kelas, waktu, perangkat, dan bahan yang diperlukan sudah benar", "Kelas, masa, peranti dan bahan diperlukan sudah betul"), wrong.guess, wrong.payroll, wrong.invoice, explain.safety),
    question(i18n("Nếu nghi ngờ tài khoản bị lộ, giáo viên nên làm gì?", "If an account may be exposed, what should the teacher do?", "如果怀疑账号泄露，教师应怎么做？", "ถ้าสงสัยว่าบัญชีรั่วไหล ครูควรทำอย่างไร?", "Jika curiga akun bocor, apa yang guru lakukan?", "Jika curiga akaun terdedah, apa yang guru perlu buat?"), i18n("Đổi mật khẩu nếu có thể và báo quản lý ngay", "Change the password if possible and notify a manager immediately", "如可行先改密码，并立即通知管理者", "เปลี่ยนรหัสผ่านถ้าทำได้และแจ้งผู้จัดการทันที", "Ganti kata sandi jika bisa dan segera beri tahu manajer", "Tukar kata laluan jika boleh dan segera beritahu pengurus"), wrong.otherAccount, wrong.guess, wrong.delete, explain.safety),
    question(i18n("Khi dùng thiết bị chung, giáo viên cần nhớ gì?", "When using a shared device, what must the teacher remember?", "使用共用设备时，教师必须记住什么？", "เมื่อใช้เครื่องร่วม ครูต้องจำเรื่องอะไร?", "Saat memakai perangkat bersama, apa yang guru ingat?", "Semasa menggunakan peranti bersama, apa yang guru perlu ingat?"), i18n("Đăng xuất sau khi dùng và không lưu mật khẩu", "Sign out after use and do not save the password", "使用后退出账号，并且不要保存密码", "ออกจากระบบหลังใช้และไม่บันทึกรหัสผ่าน", "Keluar setelah selesai dan jangan simpan kata sandi", "Log keluar selepas guna dan jangan simpan kata laluan"), wrong.parentPassword, wrong.otherAccount, wrong.invoice, explain.safety),
    question(i18n("Thông tin lớp học nên được chia sẻ với ai?", "Who should class information be shared with?", "班级信息应分享给谁？", "ข้อมูลคลาสควรแชร์กับใคร?", "Informasi kelas sebaiknya dibagikan kepada siapa?", "Maklumat kelas patut dikongsi dengan siapa?"), i18n("Người có liên quan đến lớp và có quyền xem", "People related to the class who are allowed to view it", "与班级相关且有查看权限的人", "คนที่เกี่ยวข้องกับคลาสและมีสิทธิ์ดู", "Orang yang terkait kelas dan berhak melihat", "Orang berkaitan kelas dan dibenarkan melihat"), wrong.allClasses, wrong.parentPassword, wrong.guess, explain.safety),
  ] };
}

export function applyTeacherFriendlyCorrections(course) {
  course.title = i18n(
    "Giáo viên quản lý lớp học dễ hiểu",
    "Teacher classroom work made simple",
    "教师课堂工作简明课程",
    "คู่มือครูสำหรับจัดการคลาสแบบเข้าใจง่าย",
    "Panduan kerja guru yang mudah",
    "Panduan kerja guru yang mudah",
  );

  course.summary = i18n(
    "Học cách xem lịch, vào đúng lớp, điểm danh, quản lý bài học, giao/chấm bài, báo cáo tiến độ và liên lạc phụ huynh an toàn.",
    "Learn how to read schedules, enter the right class, record attendance, manage lessons, handle assignments, report progress, and contact families safely.",
    "学习如何查看课表、进入正确班级、记录考勤、管理课堂内容、处理作业、汇报进度并安全联系家长。",
    "เรียนรู้วิธีดูตาราง เข้าให้ถูกคลาส เช็กชื่อ จัดการบทเรียน ดูแลงาน รายงานความคืบหน้า และติดต่อครอบครัวอย่างปลอดภัย",
    "Belajar membaca jadwal, masuk kelas yang tepat, mencatat kehadiran, mengelola pelajaran, menangani tugas, melaporkan progres, dan menghubungi keluarga dengan aman.",
    "Belajar membaca jadual, masuk kelas yang tepat, mencatat kehadiran, mengurus pelajaran, mengendalikan tugasan, melaporkan progres dan menghubungi keluarga dengan selamat.",
  );

  course.description = i18n(
    "Khóa này dành cho giáo viên đang dạy trên MoovPark. Nội dung tập trung vào việc hằng ngày: kiểm tra hồ sơ cá nhân, xem lịch, vào đúng lớp được phân công, điểm danh theo thực tế, đọc nội dung bài học, giao và chấm bài, viết báo cáo dễ hiểu, nhắn phụ huynh đúng mực, dùng HybeLive cho lớp trực tuyến và bảo vệ tài khoản. Khóa không dạy giáo viên xử lý học phí, hóa đơn, bảng lương, tuyển sinh, tuyển dụng hoặc tạo lớp ngoài phạm vi được giao.",
    "This course is for teachers working in MoovPark. It focuses on daily work: checking the personal profile, reading the schedule, entering assigned classes, recording real attendance, reviewing lesson content, assigning and grading work, writing clear reports, messaging families respectfully, using HybeLive for online class, and protecting the account. It does not teach teachers to handle tuition, invoices, payroll, admissions, recruitment, or classes outside their assigned scope.",
    "本课程面向在 MoovPark 工作的教师，重点是日常教学工作：检查个人资料、查看课表、进入已分配班级、按实际情况考勤、阅读课程内容、布置和批改作业、写清楚学习报告、得体联系家长、使用 HybeLive 进行线上课堂，并保护账号。本课程不教授教师处理学费、发票、工资、招生、招聘或超出分配范围的班级。",
    "คอร์สนี้สำหรับครูที่ทำงานใน MoovPark โดยเน้นงานประจำวัน: ตรวจโปรไฟล์ส่วนตัว อ่านตาราง เข้าเฉพาะคลาสที่ได้รับมอบหมาย บันทึกการเข้าเรียนตามจริง อ่านเนื้อหาบทเรียน สั่งงานและตรวจงาน เขียนรายงานให้เข้าใจง่าย ติดต่อครอบครัวอย่างสุภาพ ใช้ HybeLive สำหรับคลาสออนไลน์ และปกป้องบัญชี คอร์สนี้ไม่สอนให้ครูจัดการค่าเรียน ใบแจ้งหนี้ payroll งานรับสมัครนักเรียน งานรับสมัครพนักงาน หรือคลาสที่อยู่นอกขอบเขตของตน",
    "Kursus ini untuk guru yang bekerja di MoovPark. Fokusnya pekerjaan harian: memeriksa profil pribadi, membaca jadwal, masuk kelas yang ditugaskan, mencatat kehadiran nyata, membaca isi pelajaran, memberi dan menilai tugas, menulis laporan jelas, mengirim pesan ke keluarga dengan sopan, memakai HybeLive untuk kelas online, dan menjaga akun. Kursus ini tidak mengajarkan guru mengurus biaya belajar, invoice, payroll, penerimaan siswa, rekrutmen, atau kelas di luar cakupan tugas.",
    "Kursus ini untuk guru yang bekerja di MoovPark. Fokusnya kerja harian: menyemak profil peribadi, membaca jadual, masuk kelas ditugaskan, mencatat kehadiran sebenar, membaca kandungan pelajaran, memberi dan menilai tugasan, menulis laporan jelas, menghantar mesej kepada keluarga dengan sopan, menggunakan HybeLive untuk kelas dalam talian dan menjaga akaun. Kursus ini tidak mengajar guru mengurus yuran belajar, invois, payroll, kemasukan pelajar, rekrutmen atau kelas di luar skop tugas.",
  );

  course.chapters = [
    {
      slug: "teacher-account-profile-and-scope",
      title: i18n("Tài khoản, hồ sơ và phạm vi giáo viên", "Teacher account, profile, and scope", "教师账号、资料和职责范围", "บัญชี โปรไฟล์ และขอบเขตของครู", "Akun, profil, dan cakupan guru", "Akaun, profil dan skop guru"),
      lessons: [
        lesson(
          "teacher-account-profile-and-scope",
          i18n("Dùng đúng tài khoản và hiểu mình được làm gì", "Use the right account and understand your scope", "使用正确账号并理解自己的范围", "ใช้บัญชีให้ถูกและเข้าใจขอบเขตของตน", "Gunakan akun tepat dan pahami cakupan kerja", "Gunakan akaun tepat dan fahami skop kerja"),
          "/profile/edit",
          i18n(
            "Tài khoản giáo viên giống thẻ tên khi đi dạy: hệ thống dựa vào tài khoản này để biết bạn là ai, lớp nào thuộc bạn và thông tin nào bạn được xem. Vì vậy, trước khi dạy, hãy kiểm tra hồ sơ cá nhân và chỉ làm việc trên dữ liệu được phân công. Nếu thấy thiếu lớp, sai tên hoặc sai thông tin liên hệ, đừng tự đoán; hãy báo người phụ trách để chỉnh đúng.",
            "A teacher account is like a name badge for teaching: the system uses it to know who you are, which classes belong to you, and what information you may view. Before teaching, check your personal profile and work only on assigned data. If a class is missing or your details are wrong, do not guess; report it to the responsible person.",
            "教师账号就像上课时的名牌：系统用它识别你是谁、哪些班级属于你、你可以查看哪些信息。因此上课前要检查个人资料，并只处理已分配的数据。如果班级缺失、姓名或联系方式错误，不要猜测，应通知负责人修正。",
            "บัญชีครูเหมือนป้ายชื่อเวลาสอน ระบบใช้บัญชีนี้เพื่อรู้ว่าคุณคือใคร คลาสใดเป็นของคุณ และข้อมูลใดที่คุณมีสิทธิ์ดู ดังนั้นก่อนสอนให้ตรวจโปรไฟล์ส่วนตัว และทำงานเฉพาะข้อมูลที่ได้รับมอบหมาย หากไม่เห็นคลาสหรือข้อมูลติดต่อผิด อย่าเดา ให้แจ้งผู้รับผิดชอบแก้ให้ถูก",
            "Akun guru seperti tanda nama saat mengajar: sistem memakai akun ini untuk tahu siapa Anda, kelas mana milik Anda, dan data apa yang boleh dilihat. Sebelum mengajar, cek profil pribadi dan kerjakan hanya data yang ditugaskan. Jika kelas hilang atau kontak salah, jangan menebak; laporkan ke penanggung jawab.",
            "Akaun guru seperti tanda nama semasa mengajar: sistem menggunakan akaun ini untuk tahu siapa anda, kelas mana milik anda dan data apa yang boleh dilihat. Sebelum mengajar, semak profil peribadi dan urus hanya data ditugaskan. Jika kelas hilang atau kontak salah, jangan meneka; laporkan kepada penanggungjawab.",
          ),
          i18n(
            "Kiểm tra tên hiển thị, số điện thoại, email, bằng cấp hoặc chứng chỉ nếu có, rồi đối chiếu lớp và lịch được phân công. Phạm vi giáo viên là dạy, ghi nhận học tập và liên lạc học tập; không phải xử lý tiền, hóa đơn, bảng lương hay tuyển sinh.",
            "Check display name, phone, email, degree or certificates if any, then compare assigned classes and schedule. Teacher scope is teaching, learning records, and learning communication; it is not money, invoices, payroll, or admissions.",
            "检查显示姓名、电话、邮箱、学历或证书，然后核对已分配班级和课表。教师范围是教学、学习记录和学习沟通；不包括收款、发票、工资或招生。",
            "ตรวจชื่อที่แสดง เบอร์โทร อีเมล วุฒิหรือใบรับรองถ้ามี แล้วเทียบกับคลาสและตารางที่ได้รับมอบหมาย ขอบเขตครูคือการสอน การบันทึกการเรียน และการสื่อสารเรื่องการเรียน ไม่ใช่เรื่องเงิน ใบแจ้งหนี้ payroll หรือการรับสมัครนักเรียน",
            "Cek nama tampilan, telepon, email, gelar atau sertifikat jika ada, lalu cocokkan kelas dan jadwal yang ditugaskan. Cakupan guru adalah mengajar, catatan belajar, dan komunikasi belajar; bukan uang, invoice, payroll, atau penerimaan siswa.",
            "Semak nama paparan, telefon, email, kelayakan atau sijil jika ada, kemudian padankan kelas dan jadual ditugaskan. Skop guru ialah mengajar, rekod belajar dan komunikasi belajar; bukan wang, invois, payroll atau kemasukan pelajar.",
          ),
          i18n(
            ["Mở hồ sơ cá nhân của bạn.", "Kiểm tra từng thông tin quan trọng trước khi dạy.", "Mở lịch hoặc danh sách lớp để xem đúng lớp được giao.", "Nếu thiếu dữ liệu, ghi rõ lớp, thời gian và vấn đề để báo người phụ trách.", "Sau khi được chỉnh, kiểm tra lại trước khi ghi nhận buổi học."],
            ["Open your personal profile.", "Check each important detail before teaching.", "View the schedule or class list for assigned classes.", "If data is missing, note the class, time, and issue for the responsible person.", "After correction, recheck before recording the session."],
            ["打开个人资料。", "上课前检查每项重要信息。", "查看课表或班级列表，确认已分配班级。", "如果资料缺失，记录班级、时间和问题后告知负责人。", "修正后，再检查一次再记录课堂。"],
            ["เปิดโปรไฟล์ส่วนตัวของคุณ", "ตรวจข้อมูลสำคัญแต่ละส่วนก่อนสอน", "ดูตารางหรือรายชื่อคลาสที่ได้รับมอบหมาย", "หากข้อมูลขาด ให้จดชื่อคลาส เวลา และปัญหาเพื่อแจ้งผู้รับผิดชอบ", "หลังแก้แล้ว ตรวจอีกครั้งก่อนบันทึกคาบเรียน"],
            ["Buka profil pribadi Anda.", "Cek tiap detail penting sebelum mengajar.", "Lihat jadwal atau daftar kelas yang ditugaskan.", "Jika data kurang, catat kelas, waktu, dan masalah untuk penanggung jawab.", "Setelah diperbaiki, cek ulang sebelum mencatat sesi."],
            ["Buka profil peribadi anda.", "Semak setiap butiran penting sebelum mengajar.", "Lihat jadual atau senarai kelas ditugaskan.", "Jika data kurang, catat kelas, masa dan isu untuk penanggungjawab.", "Selepas dibetulkan, semak semula sebelum merekod sesi."],
          ),
          i18n(
            "Đừng dùng tài khoản của người khác để vào lớp, dù chỉ để làm nhanh. Khi dùng sai tài khoản, điểm danh, bài tập và báo cáo có thể gắn nhầm người, khiến cả lớp và phụ huynh bị hiểu sai.",
            "Do not use someone else's account to enter class, even for speed. The wrong account can attach attendance, assignments, and reports to the wrong person, confusing the class and families.",
            "不要使用他人账号进入班级，即使只是为了更快。错误账号可能让考勤、作业和报告关联到错误人员，影响班级和家长理解。",
            "อย่าใช้บัญชีของคนอื่นเข้าเรียนแม้จะคิดว่าเร็วกว่า เพราะบัญชีผิดอาจทำให้การเช็กชื่อ งาน และรายงานผูกกับคนผิด ทำให้คลาสและครอบครัวสับสน",
            "Jangan memakai akun orang lain untuk masuk kelas meski agar cepat. Akun yang salah bisa membuat absensi, tugas, dan laporan melekat ke orang yang salah sehingga kelas dan keluarga bingung.",
            "Jangan guna akaun orang lain untuk masuk kelas walaupun mahu cepat. Akaun salah boleh menyebabkan kehadiran, tugasan dan laporan tersambung kepada orang salah lalu mengelirukan kelas dan keluarga.",
          ),
          420,
        ),
      ],
      quiz: buildScopeQuiz(),
    },
    {
      slug: "teacher-schedule-and-attendance",
      title: i18n("Lịch dạy và điểm danh", "Schedule and attendance", "课表和考勤", "ตารางสอนและการเช็กชื่อ", "Jadwal dan absensi", "Jadual dan kehadiran"),
      lessons: [
        lesson(
          "teacher-schedule-and-attendance",
          i18n("Đọc lịch, vào đúng lớp và điểm danh đúng thực tế", "Read schedule, enter the right class, and record real attendance", "查看课表、进入正确班级并按实际考勤", "อ่านตาราง เข้าให้ถูกคลาส และเช็กชื่อตามจริง", "Baca jadwal, masuk kelas tepat, dan catat absensi nyata", "Baca jadual, masuk kelas tepat dan catat kehadiran sebenar"),
          "/schedule",
          i18n(
            "Lịch dạy là bản đồ trong ngày của giáo viên. Trên đó bạn cần biết lớp nào, giờ nào, học viên nào và có ghi chú gì cần chuẩn bị. Điểm danh không phải là thao tác cho đủ ô; đó là bằng chứng buổi học đã diễn ra thế nào. Khi điểm danh đúng, học vụ biết tình hình lớp, phụ huynh hiểu con có tham gia không, và giáo viên buổi sau có thông tin để tiếp tục.",
            "The schedule is the teacher's map for the day. It shows which class, what time, which students, and what notes need preparation. Attendance is not box-ticking; it is evidence of how the session happened. Accurate attendance helps academic staff, families, and the next teacher continue with context.",
            "课表是教师当天的地图，说明哪个班、什么时间、哪些学生以及需要准备的备注。考勤不是填满表格，而是课堂实际情况的证据。准确考勤能帮助教务、家长和下一位教师理解情况。",
            "ตารางสอนคือแผนที่ประจำวันของครู บอกว่าคลาสใด เวลาใด นักเรียนคนใด และมีหมายเหตุที่ต้องเตรียมอะไร การเช็กชื่อไม่ใช่แค่กรอกให้ครบ แต่เป็นหลักฐานว่าคาบเรียนเกิดขึ้นอย่างไร เมื่อบันทึกถูก ฝ่ายวิชาการ ครอบครัว และครูคาบถัดไปจะต่อเนื่องได้",
            "Jadwal adalah peta harian guru. Di sana terlihat kelas apa, jam berapa, siswa siapa, dan catatan apa yang perlu disiapkan. Absensi bukan sekadar mengisi kotak; itu bukti bagaimana sesi berlangsung. Absensi tepat membantu akademik, keluarga, dan guru berikutnya memahami konteks.",
            "Jadual ialah peta harian guru. Di situ terlihat kelas apa, pukul berapa, pelajar siapa dan nota apa yang perlu disediakan. Kehadiran bukan sekadar isi kotak; ia bukti bagaimana sesi berlaku. Rekod tepat membantu akademik, keluarga dan guru seterusnya faham konteks.",
          ),
          i18n(
            "Nhìn tên lớp, thời gian, danh sách học viên, trạng thái hiện tại và ghi chú. Nếu học viên đến muộn, nghỉ có phép hoặc có sự cố, hãy ghi ngắn gọn theo sự thật để người sau đọc hiểu ngay.",
            "Check class name, time, student list, current status, and notes. If a student is late, excused, or there is an issue, write a short factual note so the next person understands.",
            "查看班级名称、时间、学生名单、当前状态和备注。如果学生迟到、请假或出现问题，应写简短事实备注，方便后来的人理解。",
            "ดูชื่อคลาส เวลา รายชื่อนักเรียน สถานะปัจจุบัน และหมายเหตุ หากนักเรียนมาสาย ลา หรือมีปัญหา ให้จดสั้น ๆ ตามความจริงเพื่อให้คนถัดไปอ่านเข้าใจ",
            "Lihat nama kelas, waktu, daftar siswa, status saat ini, dan catatan. Jika siswa terlambat, izin, atau ada masalah, tulis catatan faktual singkat agar orang berikutnya paham.",
            "Lihat nama kelas, masa, senarai pelajar, status semasa dan nota. Jika pelajar lewat, izin atau ada isu, tulis nota fakta ringkas supaya orang seterusnya faham.",
          ),
          i18n(
            ["Mở lịch dạy trong ngày hoặc tuần.", "Chọn đúng buổi học trước khi vào lớp.", "Đối chiếu danh sách học viên với lớp thực tế.", "Ghi điểm danh theo tình hình thật.", "Thêm ghi chú khi có học viên vắng, trễ hoặc cần theo dõi."],
            ["View the day or week schedule.", "Choose the correct session before class.", "Compare the student list with the real class.", "Record attendance based on reality.", "Add notes for absence, lateness, or follow-up needs."],
            ["查看当天或本周课表。", "上课前选择正确课堂。", "把学生名单和实际课堂核对。", "按真实情况记录考勤。", "对缺勤、迟到或需要跟进的学生添加备注。"],
            ["ดูตารางของวันหรือสัปดาห์", "เลือกคาบเรียนให้ถูกก่อนเข้าเรียน", "เทียบรายชื่อนักเรียนกับคลาสจริง", "บันทึกการเข้าเรียนตามความจริง", "เพิ่มหมายเหตุเมื่อมีนักเรียนขาด มาสาย หรือต้องติดตาม"],
            ["Buka jadwal harian atau mingguan.", "Pilih sesi yang tepat sebelum kelas.", "Cocokkan daftar siswa dengan kelas nyata.", "Catat absensi sesuai kenyataan.", "Tambahkan catatan untuk absen, terlambat, atau perlu tindak lanjut."],
            ["Buka jadual harian atau mingguan.", "Pilih sesi yang tepat sebelum kelas.", "Padankan senarai pelajar dengan kelas sebenar.", "Catat kehadiran mengikut keadaan sebenar.", "Tambah nota untuk tidak hadir, lewat atau perlu susulan."],
          ),
          i18n(
            "Đừng điểm danh theo trí nhớ hoặc để cuối ngày mới đoán lại. Chỉ cần sai một vài trạng thái, báo cáo lớp và trao đổi với phụ huynh sẽ bị lệch.",
            "Do not mark attendance from memory or guess at the end of the day. A few wrong statuses can distort class reports and family communication.",
            "不要凭记忆考勤，也不要到一天结束后再猜。几个状态错误就可能影响班级报告和家校沟通。",
            "อย่าเช็กชื่อจากความจำหรือค่อยเดาตอนจบวัน แค่สถานะผิดไม่กี่คน รายงานคลาสและการสื่อสารกับครอบครัวก็คลาดเคลื่อนได้",
            "Jangan mengisi absensi dari ingatan atau menebak di akhir hari. Beberapa status salah bisa membuat laporan kelas dan komunikasi keluarga meleset.",
            "Jangan isi kehadiran daripada ingatan atau meneka pada hujung hari. Beberapa status salah boleh membuat laporan kelas dan komunikasi keluarga tersasar.",
          ),
          420,
        ),
      ],
      quiz: buildScheduleQuiz(),
    },
    {
      slug: "teacher-classes-and-session-content",
      title: i18n("Nội dung dạy và lớp học", "Class content and teaching flow", "班级内容和教学流程", "เนื้อหาคลาสและลำดับการสอน", "Isi kelas dan alur mengajar", "Kandungan kelas dan aliran mengajar"),
      lessons: [
        lesson(
          "teacher-classes-and-session-content",
          i18n("Chuẩn bị bài dạy và ghi lại điều cần theo dõi", "Prepare class content and record follow-up", "准备教学内容并记录后续事项", "เตรียมเนื้อหาสอนและบันทึกสิ่งที่ต้องติดตาม", "Siapkan isi pelajaran dan catat tindak lanjut", "Sediakan kandungan pelajaran dan catat susulan"),
          "/classes",
          i18n(
            "Mỗi lớp có mục tiêu học, nội dung cần dạy và tình hình học viên riêng. Giáo viên không cần hiểu kỹ thuật hệ thống; chỉ cần biết đọc đúng thông tin, chuẩn bị đúng bài và ghi lại điều quan trọng sau buổi học. Ghi chú tốt giúp lớp không bị đứt mạch khi đổi giáo viên, nghỉ bù hoặc cần học vụ xem lại.",
            "Each class has its own learning goal, content, and student situation. Teachers do not need technical system knowledge; they need to read the right information, prepare the right material, and record important points after class. Good notes keep the class continuous when another teacher steps in or academic staff review it.",
            "每个班都有自己的学习目标、教学内容和学生情况。教师不需要懂系统技术；只要能读准信息、准备正确材料，并在课后记录重要事项。好的备注能让换老师、补课或教务复查时保持连续。",
            "แต่ละคลาสมีเป้าหมาย เนื้อหา และสภาพนักเรียนไม่เหมือนกัน ครูไม่จำเป็นต้องรู้เทคนิคระบบ เพียงอ่านข้อมูลให้ถูก เตรียมบทให้ถูก และบันทึกเรื่องสำคัญหลังเรียน หมายเหตุที่ดีช่วยให้คลาสต่อเนื่องเมื่อเปลี่ยนครู มีคาบชดเชย หรือฝ่ายวิชาการต้องตรวจย้อนหลัง",
            "Setiap kelas punya tujuan belajar, isi, dan kondisi siswa masing-masing. Guru tidak perlu paham teknis sistem; cukup membaca informasi benar, menyiapkan materi tepat, dan mencatat hal penting setelah kelas. Catatan baik menjaga kelas tetap nyambung saat guru lain menggantikan atau akademik meninjau.",
            "Setiap kelas ada matlamat belajar, kandungan dan keadaan pelajar tersendiri. Guru tidak perlu faham teknikal sistem; cukup membaca maklumat betul, menyediakan bahan tepat dan mencatat perkara penting selepas kelas. Nota baik menjaga kelas bersambung apabila guru lain mengganti atau akademik menyemak.",
          ),
          i18n(
            "Xem mục tiêu buổi học, bài cần dạy, tài liệu, danh sách học viên và ghi chú từ buổi trước. Nếu có khác biệt giữa nội dung trên hệ thống và lớp thật, hãy xác nhận trước khi tự thay đổi hướng dạy.",
            "Check session goal, material to teach, resources, student list, and previous notes. If system content differs from the real class situation, confirm before changing direction.",
            "查看课堂目标、要教的内容、资料、学生名单和上节课备注。如果系统内容与实际课堂不同，应先确认再调整。",
            "ดูเป้าหมายคาบ บทที่จะสอน สื่อ รายชื่อนักเรียน และหมายเหตุจากคาบก่อน หากเนื้อหาในระบบต่างจากสภาพคลาสจริง ให้ยืนยันก่อนเปลี่ยนแนวสอนเอง",
            "Lihat tujuan sesi, materi yang diajar, bahan, daftar siswa, dan catatan sebelumnya. Jika isi sistem berbeda dari kondisi kelas nyata, konfirmasi sebelum mengubah arah mengajar.",
            "Lihat matlamat sesi, bahan diajar, sumber, senarai pelajar dan nota sebelumnya. Jika kandungan sistem berbeza daripada keadaan kelas sebenar, sahkan sebelum mengubah arah mengajar.",
          ),
          i18n(
            ["Mở danh sách lớp được phân công.", "Chọn đúng lớp sẽ dạy.", "Đọc mục tiêu, nội dung và ghi chú trước buổi học.", "Trong lúc dạy, để ý học viên cần hỗ trợ thêm.", "Sau buổi học, ghi lại điểm đã học và điều cần theo dõi."],
            ["View assigned classes.", "Select the class to teach.", "Read goals, content, and notes before class.", "During class, notice students needing extra help.", "After class, record what was covered and what needs follow-up."],
            ["查看已分配班级。", "选择要上的正确班级。", "课前阅读目标、内容和备注。", "上课时留意需要额外帮助的学生。", "课后记录已学内容和需要跟进的事项。"],
            ["ดูคลาสที่ได้รับมอบหมาย", "เลือกคลาสที่จะสอนให้ถูก", "อ่านเป้าหมาย เนื้อหา และหมายเหตุก่อนเรียน", "ระหว่างสอน สังเกตนักเรียนที่ต้องการความช่วยเหลือเพิ่ม", "หลังเรียน บันทึกสิ่งที่เรียนแล้วและสิ่งที่ต้องติดตาม"],
            ["Buka kelas yang ditugaskan.", "Pilih kelas yang akan diajar.", "Baca tujuan, isi, dan catatan sebelum kelas.", "Saat mengajar, perhatikan siswa yang perlu bantuan tambahan.", "Setelah kelas, catat yang sudah dipelajari dan tindak lanjut."],
            ["Buka kelas yang ditugaskan.", "Pilih kelas yang akan diajar.", "Baca matlamat, kandungan dan nota sebelum kelas.", "Semasa mengajar, perhatikan pelajar yang perlu bantuan tambahan.", "Selepas kelas, catat yang sudah dipelajari dan susulan."],
          ),
          i18n(
            "Đừng chỉ dạy theo cảm giác mà bỏ qua nội dung lớp. Nếu buổi học đi lệch mục tiêu nhưng không ghi chú, người sau sẽ không biết lớp đang ở đâu.",
            "Do not teach only by feeling while ignoring class content. If a session moves away from the goal without notes, the next person will not know where the class stands.",
            "不要只凭感觉上课而忽略班级内容。如果课堂偏离目标却没有备注，后来的人会不知道班级进度。",
            "อย่าสอนตามความรู้สึกอย่างเดียวจนไม่ดูเนื้อหาคลาส หากคาบเรียนหลุดจากเป้าหมายแต่ไม่มีหมายเหตุ คนถัดไปจะไม่รู้ว่าคลาสอยู่ตรงไหน",
            "Jangan mengajar hanya berdasarkan perasaan sampai mengabaikan isi kelas. Jika sesi keluar dari tujuan tanpa catatan, orang berikutnya tidak tahu posisi kelas.",
            "Jangan mengajar hanya ikut rasa sehingga mengabaikan kandungan kelas. Jika sesi lari daripada matlamat tanpa nota, orang seterusnya tidak tahu kedudukan kelas.",
          ),
          420,
        ),
      ],
      quiz: buildClassworkQuiz(),
    },
    {
      slug: "teacher-assignments-and-grading",
      title: i18n("Bài tập và chấm điểm", "Assignments and grading", "作业和评分", "งานและการให้คะแนน", "Tugas dan penilaian", "Tugasan dan pemarkahan"),
      lessons: [
        lesson(
          "teacher-assignments-and-grading",
          i18n("Giao bài rõ ràng, xem bài nộp và phản hồi dễ hiểu", "Assign clearly, review submissions, and give understandable feedback", "清楚布置作业、查看提交并给出易懂反馈", "สั่งงานให้ชัด ตรวจงานที่ส่ง และให้คำแนะนำเข้าใจง่าย", "Beri tugas jelas, cek kiriman, dan beri umpan balik mudah", "Beri tugasan jelas, semak hantaran dan beri maklum balas mudah"),
          "/assignment/new",
          i18n(
            "Bài tập là cách nối buổi học với phần tự luyện ở nhà. Một bài tập tốt không cần dài, nhưng phải rõ học viên cần làm gì, nộp khi nào và giáo viên sẽ nhìn vào tiêu chí nào để chấm. Khi phản hồi, giáo viên nên viết như đang chỉ đường: cụ thể, tôn trọng và giúp học viên biết bước tiếp theo.",
            "Assignments connect class time with home practice. A good assignment does not need to be long, but it must clearly say what students should do, when to submit, and what criteria will be used. Feedback should work like directions: specific, respectful, and helpful for the next step.",
            "作业把课堂学习和课后练习连接起来。好的作业不一定很长，但必须说明学生要做什么、何时提交，以及教师按什么标准评价。反馈应像指路一样：具体、尊重，并帮助学生知道下一步。",
            "งานเชื่อมคาบเรียนกับการฝึกที่บ้าน งานที่ดีไม่จำเป็นต้องยาว แต่ต้องบอกชัดว่านักเรียนต้องทำอะไร ส่งเมื่อไร และครูจะดูเกณฑ์ใด ตอนให้คำแนะนำควรเหมือนการชี้ทาง: เฉพาะเจาะจง สุภาพ และช่วยให้นักเรียนรู้ขั้นตอนถัดไป",
            "Tugas menghubungkan waktu kelas dengan latihan di rumah. Tugas yang baik tidak harus panjang, tetapi harus jelas siswa perlu melakukan apa, kapan mengumpulkan, dan kriteria apa yang dipakai. Umpan balik sebaiknya seperti petunjuk arah: spesifik, sopan, dan membantu langkah berikutnya.",
            "Tugasan menghubungkan masa kelas dengan latihan di rumah. Tugasan baik tidak perlu panjang, tetapi mesti jelas pelajar perlu buat apa, bila hantar dan kriteria apa digunakan. Maklum balas patut seperti panduan arah: khusus, hormat dan membantu langkah seterusnya.",
          ),
          i18n(
            "Kiểm tra đúng lớp, đúng bài, hạn nộp, yêu cầu, bài học viên đã gửi và phần phản hồi. Khi chấm, hãy dựa vào nội dung nộp thật, không dựa vào ấn tượng hoặc trí nhớ ngoài hệ thống.",
            "Check the right class, assignment, due time, requirements, submitted work, and feedback. Grade based on the actual submission, not impressions or memory outside the system.",
            "检查班级、作业、截止时间、要求、学生提交内容和反馈是否正确。评分应基于实际提交内容，而不是印象或系统外记忆。",
            "ตรวจคลาส งาน กำหนดส่ง คำสั่ง งานที่นักเรียนส่ง และคำแนะนำให้ถูก เมื่อตรวจคะแนนให้อิงงานที่ส่งจริง ไม่ใช่ความรู้สึกหรือความจำข้างนอกระบบ",
            "Cek kelas, tugas, batas waktu, instruksi, kiriman siswa, dan umpan balik. Nilai berdasarkan kiriman nyata, bukan kesan atau ingatan di luar sistem.",
            "Semak kelas, tugasan, tarikh akhir, arahan, hantaran pelajar dan maklum balas. Beri markah berdasarkan hantaran sebenar, bukan tanggapan atau ingatan luar sistem.",
          ),
          i18n(
            ["Tạo hoặc mở bài tập đúng lớp.", "Viết yêu cầu bằng câu ngắn, rõ kết quả cần nộp.", "Kiểm tra hạn nộp trước khi gửi.", "Khi học viên nộp bài, mở đúng bài nộp để xem.", "Chấm điểm và viết phản hồi giúp học viên biết cần luyện gì."],
            ["Create or open the assignment for the right class.", "Write short requirements with a clear expected output.", "Check the due time before sending.", "When a student submits, view the correct submission.", "Grade and write feedback that shows what to practice."],
            ["为正确班级创建或打开作业。", "用简短语句写清楚要求和提交结果。", "发送前检查截止时间。", "学生提交后，打开正确提交内容查看。", "评分并写反馈，让学生知道需要练习什么。"],
            ["สร้างหรือเปิดงานของคลาสให้ถูก", "เขียนคำสั่งสั้นและบอกผลงานที่ต้องส่งให้ชัด", "ตรวจกำหนดส่งก่อนส่งงาน", "เมื่อนักเรียนส่ง ให้เปิดงานที่ส่งให้ถูก", "ให้คะแนนและเขียนคำแนะนำว่านักเรียนควรฝึกอะไร"],
            ["Buat atau buka tugas untuk kelas yang tepat.", "Tulis instruksi pendek dengan hasil yang jelas.", "Cek batas waktu sebelum mengirim.", "Saat siswa mengumpulkan, buka kiriman yang benar.", "Nilai dan tulis umpan balik tentang hal yang perlu dilatih."],
            ["Cipta atau buka tugasan untuk kelas yang tepat.", "Tulis arahan pendek dengan hasil yang jelas.", "Semak tarikh akhir sebelum menghantar.", "Apabila pelajar menghantar, buka hantaran yang betul.", "Beri markah dan tulis maklum balas tentang perkara perlu dilatih."],
          ),
          i18n(
            "Đừng phản hồi chung chung như “tốt” hoặc “sai” mà không giải thích. Học viên và phụ huynh cần biết cụ thể phần nào làm được, phần nào cần luyện thêm.",
            "Do not give vague feedback such as “good” or “wrong” without explanation. Students and families need to know what was done well and what needs more practice.",
            "不要只写“好”或“错”却不解释。学生和家长需要知道具体哪里做得好、哪里还要练习。",
            "อย่าให้คำแนะนำกว้าง ๆ เช่น “ดี” หรือ “ผิด” โดยไม่อธิบาย นักเรียนและครอบครัวต้องรู้ว่าทำส่วนใดได้ดี และส่วนใดต้องฝึกเพิ่ม",
            "Jangan memberi umpan balik umum seperti “bagus” atau “salah” tanpa penjelasan. Siswa dan keluarga perlu tahu bagian mana sudah baik dan mana perlu latihan lagi.",
            "Jangan beri maklum balas umum seperti “bagus” atau “salah” tanpa penjelasan. Pelajar dan keluarga perlu tahu bahagian mana sudah baik dan mana perlu latihan lagi.",
          ),
          420,
        ),
      ],
      quiz: buildAssignmentQuiz(),
    },
    {
      slug: "teacher-reports-and-family-contact",
      title: i18n("Báo cáo học tập và liên lạc gia đình", "Learning reports and family communication", "学习报告和家校沟通", "รายงานการเรียนและการสื่อสารกับครอบครัว", "Laporan belajar dan komunikasi keluarga", "Laporan belajar dan komunikasi keluarga"),
      lessons: [
        lesson(
          "teacher-reports-and-family-contact",
          i18n("Viết báo cáo dễ hiểu và nhắn phụ huynh đúng mực", "Write clear reports and message families respectfully", "写清楚报告并得体联系家长", "เขียนรายงานให้เข้าใจง่ายและสื่อสารกับครอบครัวอย่างสุภาพ", "Tulis laporan jelas dan hubungi keluarga dengan sopan", "Tulis laporan jelas dan hubungi keluarga dengan hormat"),
          "/reports",
          i18n(
            "Phụ huynh không ngồi trong lớp nên báo cáo của giáo viên là cửa sổ để họ hiểu con đang học thế nào. Báo cáo tốt cần cụ thể nhưng không nặng thuật ngữ: hôm nay học gì, làm tốt điểm nào, cần luyện thêm gì và giáo viên đề xuất bước tiếp theo ra sao. Khi nhắn phụ huynh, hãy giữ giọng tôn trọng và chỉ nói trong phạm vi dạy học.",
            "Families are not in the classroom, so the teacher report is their window into learning progress. A good report is specific without heavy jargon: what was studied, what went well, what needs practice, and the next suggestion. Messages should stay respectful and within teaching scope.",
            "家长不在课堂里，所以教师报告是他们了解学习进度的窗口。好的报告要具体但不堆术语：今天学了什么、哪里做得好、哪里需要练习、下一步建议是什么。联系家长时应保持尊重，并只谈教学范围内的事项。",
            "ครอบครัวไม่ได้อยู่ในห้องเรียน รายงานของครูจึงเป็นหน้าต่างให้เห็นพัฒนาการเรียน รายงานที่ดีต้องเฉพาะเจาะจงแต่ไม่ใช้คำยากมาก: วันนี้เรียนอะไร ทำอะไรได้ดี ต้องฝึกอะไร และแนะนำขั้นตอนถัดไปอย่างไร เมื่อติดต่อครอบครัว ให้ใช้น้ำเสียงสุภาพและพูดเฉพาะเรื่องการสอน",
            "Keluarga tidak berada di kelas, jadi laporan guru menjadi jendela untuk memahami progres belajar. Laporan baik harus spesifik tanpa istilah berat: hari ini belajar apa, bagian mana baik, apa yang perlu dilatih, dan saran berikutnya. Saat mengirim pesan, tetap sopan dan dalam cakupan pengajaran.",
            "Keluarga tidak berada di kelas, jadi laporan guru menjadi jendela untuk memahami progres belajar. Laporan baik mesti khusus tanpa istilah berat: hari ini belajar apa, bahagian mana baik, apa perlu dilatih dan cadangan seterusnya. Semasa menghantar mesej, kekal hormat dan dalam skop pengajaran.",
          ),
          i18n(
            "Nhìn đúng học viên, đúng lớp, nội dung buổi học, nhận xét, điểm cần luyện và kênh liên lạc. Nếu phụ huynh hỏi học phí, hoàn tiền, đổi lớp hoặc vấn đề ngoài dạy học, hãy ghi nhận rồi chuyển người phụ trách.",
            "Check the correct student, class, session content, comments, practice needs, and communication channel. If families ask about fees, refunds, class changes, or matters outside teaching, record the question and hand it off.",
            "查看学生、班级、课堂内容、评价、需要练习的地方和沟通渠道是否正确。如果家长询问费用、退款、换班或教学外事项，应记录并转交。",
            "ดูนักเรียน คลาส เนื้อหาคาบ ความเห็น จุดที่ต้องฝึก และช่องทางติดต่อให้ถูก หากครอบครัวถามเรื่องค่าเรียน คืนเงิน เปลี่ยนคลาส หรือเรื่องนอกการสอน ให้บันทึกแล้วส่งต่อผู้รับผิดชอบ",
            "Cek siswa, kelas, isi sesi, komentar, kebutuhan latihan, dan kanal komunikasi. Jika keluarga bertanya soal biaya, pengembalian dana, pindah kelas, atau hal di luar pengajaran, catat lalu serahkan.",
            "Semak pelajar, kelas, kandungan sesi, komen, keperluan latihan dan saluran komunikasi. Jika keluarga bertanya tentang yuran, pulangan wang, tukar kelas atau perkara luar pengajaran, catat lalu serahkan.",
          ),
          i18n(
            ["Mở danh sách báo cáo hoặc hồ sơ học viên cần viết.", "Kiểm tra đúng lớp và đúng buổi học.", "Viết nhận xét theo ví dụ cụ thể.", "Thêm gợi ý luyện tập ngắn, dễ làm.", "Trước khi gửi, đọc lại để tránh lộ thông tin của học viên khác."],
            ["Open the report list or student record.", "Check the correct class and session.", "Write comments with specific examples.", "Add short and doable practice suggestions.", "Before sending, reread to avoid exposing another student's information."],
            ["打开报告列表或学生资料。", "确认班级和课堂正确。", "用具体例子写评价。", "添加简短可执行的练习建议。", "发送前重读，避免泄露其他学生资料。"],
            ["เปิดรายการรายงานหรือข้อมูลนักเรียน", "ตรวจคลาสและคาบเรียนให้ถูก", "เขียนความเห็นพร้อมตัวอย่างเฉพาะ", "เพิ่มคำแนะนำฝึกสั้น ๆ ที่ทำได้", "ก่อนส่ง อ่านซ้ำเพื่อไม่ให้เปิดเผยข้อมูลนักเรียนคนอื่น"],
            ["Buka daftar laporan atau data siswa.", "Cek kelas dan sesi yang tepat.", "Tulis komentar dengan contoh spesifik.", "Tambahkan saran latihan singkat dan mudah dilakukan.", "Sebelum mengirim, baca ulang agar tidak membuka data siswa lain."],
            ["Buka senarai laporan atau data pelajar.", "Semak kelas dan sesi yang tepat.", "Tulis komen dengan contoh khusus.", "Tambah cadangan latihan ringkas dan mudah dibuat.", "Sebelum menghantar, baca semula supaya tidak mendedahkan data pelajar lain."],
          ),
          i18n(
            "Đừng biến tin nhắn phụ huynh thành nơi hứa giảm phí, hoàn tiền hoặc đổi lịch. Giáo viên có thể giải thích tình hình học tập, còn các quyết định vận hành khác cần chuyển đúng người.",
            "Do not turn family messages into promises about discounts, refunds, or schedule changes. Teachers can explain learning progress; other operational decisions should go to the right person.",
            "不要在家长消息中承诺折扣、退款或改课。教师可以说明学习情况，其他运营决定应交给合适人员。",
            "อย่าใช้ข้อความถึงครอบครัวเป็นที่สัญญาเรื่องส่วนลด คืนเงิน หรือเปลี่ยนตาราง ครูอธิบายพัฒนาการเรียนได้ ส่วนการตัดสินใจด้านการจัดการอื่นควรส่งให้คนที่ถูกต้อง",
            "Jangan menjadikan pesan keluarga sebagai tempat berjanji soal diskon, pengembalian dana, atau perubahan jadwal. Guru boleh menjelaskan progres belajar; keputusan operasional lain perlu diserahkan ke orang tepat.",
            "Jangan jadikan mesej keluarga tempat berjanji tentang diskaun, pulangan wang atau perubahan jadual. Guru boleh menerangkan progres belajar; keputusan operasi lain perlu diserahkan kepada orang tepat.",
          ),
          420,
        ),
      ],
      quiz: buildReportQuiz(),
    },
    {
      slug: "teacher-notifications-live-and-security",
      title: i18n("Thông báo, HybeLive và an toàn tài khoản", "Notices, HybeLive, and account safety", "通知、HybeLive 和账号安全", "ประกาศ HybeLive และความปลอดภัยบัญชี", "Pemberitahuan, HybeLive, dan keamanan akun", "Notis, HybeLive dan keselamatan akaun"),
      lessons: [
        lesson(
          "teacher-notifications-live-and-security",
          i18n("Theo dõi thông báo, dạy trực tuyến và bảo vệ tài khoản", "Follow notices, teach online, and protect the account", "跟进通知、线上教学并保护账号", "ติดตามประกาศ สอนออนไลน์ และปกป้องบัญชี", "Ikuti pemberitahuan, mengajar online, dan jaga akun", "Ikuti notis, mengajar dalam talian dan jaga akaun"),
          "/",
          i18n(
            "Ngoài lớp học trực tiếp, giáo viên còn cần chú ý thông báo, lớp trực tuyến và an toàn tài khoản. Thông báo giúp biết thay đổi lịch hoặc việc cần làm. HybeLive giúp dạy từ xa khi lớp cần học trực tuyến. An toàn tài khoản giúp bảo vệ thông tin học viên, phụ huynh và nội dung lớp. Ba việc này nghe nhỏ, nhưng nếu bỏ qua sẽ dễ gây nhầm lịch, lộ dữ liệu hoặc làm gián đoạn buổi học.",
            "Besides in-person class, teachers must watch notices, online classes, and account safety. Notices show schedule changes or required actions. HybeLive supports remote teaching when a class meets online. Account safety protects student, family, and class information. These sound small, but ignoring them can cause schedule confusion, data exposure, or class interruption.",
            "除了线下课堂，教师还要关注通知、线上课堂和账号安全。通知说明课表变化或待办事项。HybeLive 支持需要线上学习的班级。账号安全保护学生、家长和班级信息。这些看似小事，但忽略后可能造成课表混乱、资料泄露或课堂中断。",
            "นอกจากคลาสเจอหน้ากัน ครูยังต้องใส่ใจประกาศ คลาสออนไลน์ และความปลอดภัยบัญชี ประกาศช่วยให้รู้การเปลี่ยนตารางหรือสิ่งที่ต้องทำ HybeLive ช่วยสอนทางไกลเมื่อคลาสเรียนออนไลน์ ความปลอดภัยบัญชีช่วยปกป้องข้อมูลนักเรียน ครอบครัว และเนื้อหาคลาส เรื่องเหล่านี้ดูเล็ก แต่ถ้าละเลยอาจทำให้ตารางสับสน ข้อมูลรั่ว หรือคาบเรียนสะดุด",
            "Selain kelas tatap muka, guru perlu memperhatikan pemberitahuan, kelas online, dan keamanan akun. Pemberitahuan memberi tahu perubahan jadwal atau tindakan yang perlu. HybeLive membantu mengajar jarak jauh saat kelas online. Keamanan akun melindungi data siswa, keluarga, dan isi kelas. Hal kecil ini bisa menyebabkan jadwal kacau, data terbuka, atau kelas terganggu jika diabaikan.",
            "Selain kelas bersemuka, guru perlu memberi perhatian kepada notis, kelas dalam talian dan keselamatan akaun. Notis memberitahu perubahan jadual atau tindakan perlu. HybeLive membantu mengajar jarak jauh semasa kelas dalam talian. Keselamatan akaun melindungi data pelajar, keluarga dan kandungan kelas. Perkara kecil ini boleh menyebabkan jadual keliru, data terdedah atau kelas terganggu jika diabaikan.",
          ),
          i18n(
            "Kiểm tra thông báo mới, lịch lớp trực tuyến, đúng lớp trên HybeLive, thiết bị dạy học và trạng thái đăng nhập. Khi dùng máy chung, luôn đăng xuất sau khi dạy và không lưu mật khẩu.",
            "Check new notices, online class timing, the correct HybeLive class, teaching device, and sign-in state. On shared devices, always sign out after teaching and never save the password.",
            "检查新通知、线上课堂时间、正确的 HybeLive 班级、教学设备和登录状态。使用共用设备时，课后一定退出账号，不要保存密码。",
            "ตรวจประกาศใหม่ เวลาเรียนออนไลน์ คลาส HybeLive ให้ถูก อุปกรณ์สอน และสถานะเข้าสู่ระบบ เมื่อใช้เครื่องร่วม ให้ออกจากระบบหลังสอนและไม่บันทึกรหัสผ่าน",
            "Cek pemberitahuan baru, waktu kelas online, kelas HybeLive yang tepat, perangkat mengajar, dan status masuk. Pada perangkat bersama, selalu keluar setelah mengajar dan jangan simpan kata sandi.",
            "Semak notis baru, masa kelas dalam talian, kelas HybeLive yang tepat, peranti mengajar dan status log masuk. Pada peranti bersama, sentiasa log keluar selepas mengajar dan jangan simpan kata laluan.",
          ),
          i18n(
            ["Đọc thông báo đầu ngày hoặc trước buổi dạy.", "Nếu có lớp trực tuyến, kiểm tra đúng lớp và giờ.", "Chuẩn bị camera, micro, tài liệu và đường truyền.", "Sau buổi học, ghi lại điểm cần theo dõi như lớp thường.", "Đăng xuất khỏi thiết bị chung và báo quản lý nếu nghi ngờ tài khoản bị lộ."],
            ["Read notices at the start of the day or before class.", "For online class, check the correct class and time.", "Prepare camera, microphone, materials, and connection.", "After class, record follow-up points as with regular class.", "Sign out of shared devices and notify a manager if the account may be exposed."],
            ["在每天开始或上课前阅读通知。", "如有线上课，确认班级和时间正确。", "准备摄像头、麦克风、资料和网络。", "课后像普通课堂一样记录跟进事项。", "退出共用设备；如怀疑账号泄露，通知管理者。"],
            ["อ่านประกาศตอนเริ่มวันหรือก่อนสอน", "ถ้ามีคลาสออนไลน์ ตรวจคลาสและเวลาให้ถูก", "เตรียมกล้อง ไมค์ เอกสาร และสัญญาณ", "หลังเรียน บันทึกสิ่งที่ต้องติดตามเหมือนคลาสปกติ", "ออกจากระบบบนเครื่องร่วม และแจ้งผู้จัดการหากสงสัยว่าบัญชีรั่วไหล"],
            ["Baca pemberitahuan awal hari atau sebelum kelas.", "Untuk kelas online, cek kelas dan waktu yang tepat.", "Siapkan kamera, mikrofon, materi, dan koneksi.", "Setelah kelas, catat tindak lanjut seperti kelas biasa.", "Keluar dari perangkat bersama dan beri tahu manajer jika akun mungkin bocor."],
            ["Baca notis awal hari atau sebelum kelas.", "Untuk kelas dalam talian, semak kelas dan masa yang tepat.", "Sediakan kamera, mikrofon, bahan dan sambungan.", "Selepas kelas, catat susulan seperti kelas biasa.", "Log keluar daripada peranti bersama dan beritahu pengurus jika akaun mungkin terdedah."],
          ),
          i18n(
            "Đừng gửi đường vào lớp, hình ảnh học viên hoặc thông tin lớp cho người không liên quan. Lớp trực tuyến vẫn là lớp học thật, nên cần giữ riêng tư như khi dạy trực tiếp.",
            "Do not send class access, student images, or class information to unrelated people. Online class is still real class, so privacy matters just as much as in-person teaching.",
            "不要把课堂入口、学生照片或班级信息发给无关人员。线上课堂仍然是真实课堂，隐私保护和线下教学一样重要。",
            "อย่าส่งทางเข้าคลาส รูปนักเรียน หรือข้อมูลคลาสให้คนที่ไม่เกี่ยวข้อง คลาสออนไลน์ก็เป็นคลาสจริง จึงต้องรักษาความเป็นส่วนตัวเหมือนการสอนต่อหน้า",
            "Jangan mengirim akses kelas, foto siswa, atau informasi kelas ke orang yang tidak terkait. Kelas online tetap kelas nyata, jadi privasi sama pentingnya dengan tatap muka.",
            "Jangan hantar akses kelas, gambar pelajar atau maklumat kelas kepada orang tidak berkaitan. Kelas dalam talian tetap kelas sebenar, jadi privasi sama penting seperti kelas bersemuka.",
          ),
          420,
        ),
      ],
      quiz: buildSafetyQuiz(),
    },
  ];

  return course;
}
