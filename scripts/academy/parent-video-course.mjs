// Clean 6-video PARENT course for the family app.  The old long source remains
// in content/parent.mjs for history, but this builder returns the recording-ready
// course directly so generated SQL does not inherit placeholder translations.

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
  account: i18n(
    "Đáp án đúng giúp gia đình tránh nhầm dữ liệu: luôn kiểm đúng tài khoản, đúng con và bảo vệ mật khẩu cá nhân.",
    "The correct answer prevents family data mistakes: verify the account, child, and protect the password.",
    "正确答案能避免家庭资料混淆：确认账号、孩子，并保护个人密码。",
    "คำตอบที่ถูกช่วยป้องกันข้อมูลครอบครัวสับสน: ตรวจบัญชี ตรวจบุตร และปกป้องรหัสผ่าน",
    "Jawaban benar mencegah data keluarga tertukar: cek akun, anak, dan lindungi kata sandi.",
    "Jawapan betul mencegah data keluarga tertukar: semak akaun, anak dan lindungi kata laluan.",
  ),
  schedule: i18n(
    "Đáp án đúng giúp phụ huynh theo dõi việc đi học rõ ràng: xem lịch, đọc điểm danh và gửi đơn nghỉ có đủ thông tin.",
    "The correct answer helps parents follow attendance clearly: read schedule, attendance, and submit leave with enough details.",
    "正确答案帮助家长清楚跟进到课情况：查看课表、考勤，并用完整信息提交请假。",
    "คำตอบที่ถูกช่วยให้ผู้ปกครองติดตามการมาเรียนชัดเจน: ดูตาราง อ่านการเข้าเรียน และส่งใบลาให้ครบข้อมูล",
    "Jawaban benar membantu orang tua mengikuti kehadiran: lihat jadwal, baca absensi, dan kirim izin dengan detail cukup.",
    "Jawapan betul membantu ibu bapa mengikuti kehadiran: lihat jadual, baca kehadiran dan hantar cuti dengan butiran cukup.",
  ),
  learning: i18n(
    "Đáp án đúng giúp phụ huynh hỗ trợ con học ở nhà: mở đúng bài, theo dõi báo cáo và giữ tài liệu riêng tư.",
    "The correct answer helps parents support learning at home: open the right work, follow reports, and keep documents private.",
    "正确答案帮助家长在家支持学习：打开正确作业、跟进报告，并保护文件隐私。",
    "คำตอบที่ถูกช่วยให้ผู้ปกครองสนับสนุนการเรียนที่บ้าน: เปิดงานให้ถูก ติดตามรายงาน และเก็บเอกสารให้เป็นส่วนตัว",
    "Jawaban benar membantu orang tua mendukung belajar di rumah: buka tugas tepat, ikuti laporan, dan jaga dokumen pribadi.",
    "Jawapan betul membantu ibu bapa menyokong belajar di rumah: buka tugasan tepat, ikuti laporan dan jaga dokumen peribadi.",
  ),
  wallet: i18n(
    "Đáp án đúng giúp gia đình dùng MoovPass và Ví an toàn: kiểm đúng con, đúng thẻ, đúng chứng từ và không hiểu nhầm nút hiển thị.",
    "The correct answer helps families use MoovPass and Wallet safely: check child, card, proof, and avoid mistaking display buttons for transactions.",
    "正确答案帮助家庭安全使用 MoovPass 和钱包：确认孩子、卡片、凭证，并避免把展示按钮误认为交易。",
    "คำตอบที่ถูกช่วยให้ครอบครัวใช้ MoovPass และกระเป๋าอย่างปลอดภัย: ตรวจบุตร บัตร หลักฐาน และไม่เข้าใจปุ่มแสดงผลว่าเป็นธุรกรรม",
    "Jawaban benar membantu keluarga memakai MoovPass dan Wallet dengan aman: cek anak, kartu, bukti, dan jangan salah memahami tombol tampilan.",
    "Jawapan betul membantu keluarga menggunakan MoovPass dan Wallet dengan selamat: semak anak, kad, bukti dan jangan salah faham butang paparan.",
  ),
  communication: i18n(
    "Đáp án đúng giữ trao đổi gọn và riêng tư: chọn đúng kênh, gửi đúng người và không đưa thông tin riêng vào nhóm chung.",
    "The correct answer keeps communication clear and private: choose the right channel, send to the right person, and keep private details out of groups.",
    "正确答案让沟通清楚且保护隐私：选择正确渠道、发送给正确人员，不把私人资料发到群里。",
    "คำตอบที่ถูกทำให้การสื่อสารชัดและเป็นส่วนตัว: เลือกช่องทางให้ถูก ส่งถึงคนที่ถูก และไม่ใส่ข้อมูลส่วนตัวในกลุ่มรวม",
    "Jawaban benar menjaga komunikasi jelas dan pribadi: pilih kanal tepat, kirim ke orang tepat, dan jangan taruh detail pribadi di grup.",
    "Jawapan betul menjaga komunikasi jelas dan peribadi: pilih saluran tepat, hantar kepada orang tepat dan jangan letak butiran peribadi dalam kumpulan.",
  ),
  safety: i18n(
    "Đáp án đúng giúp không bỏ lỡ tin quan trọng và bảo vệ dữ liệu trẻ: đọc thông báo, kiểm lại nguồn chính thức và không nhập dữ liệu nhạy cảm.",
    "The correct answer prevents missed notices and protects child data: read notices, verify official sources, and avoid entering sensitive data.",
    "正确答案避免错过重要信息并保护孩子资料：阅读通知、核对官方来源，不输入敏感资料。",
    "คำตอบที่ถูกช่วยไม่ให้พลาดข่าวสำคัญและปกป้องข้อมูลเด็ก: อ่านประกาศ ตรวจแหล่งข้อมูลทางการ และไม่กรอกข้อมูลละเอียดอ่อน",
    "Jawaban benar mencegah notifikasi terlewat dan melindungi data anak: baca pemberitahuan, cek sumber resmi, dan jangan memasukkan data sensitif.",
    "Jawapan betul mencegah notis terlepas dan melindungi data anak: baca notis, semak sumber rasmi dan jangan memasukkan data sensitif.",
  ),
};

const wrong = {
  teacherPassword: i18n("Mật khẩu của giáo viên", "Teacher password", "教师密码", "รหัสผ่านครู", "Kata sandi guru", "Kata laluan guru"),
  publicGroup: i18n("Gửi vào nhóm công khai", "Send to a public group", "发送到公开群组", "ส่งเข้ากลุ่มสาธารณะ", "Kirim ke grup publik", "Hantar ke kumpulan awam"),
  guess: i18n("Đoán thông tin còn thiếu", "Guess missing information", "猜测缺少的信息", "เดาข้อมูลที่ขาด", "Menebak informasi yang kurang", "Meneka maklumat yang kurang"),
  delete: i18n("Xóa dữ liệu để làm lại", "Delete data and start over", "删除资料后重做", "ลบข้อมูลแล้วทำใหม่", "Menghapus data lalu mulai ulang", "Memadam data lalu mula semula"),
  staffPayroll: i18n("Xem lương nhân viên", "View staff payroll", "查看员工工资", "ดูเงินเดือนพนักงาน", "Melihat payroll staf", "Melihat payroll staf"),
  adminPage: i18n("Mở trang quản trị trung tâm", "Open center admin pages", "打开中心管理页面", "เปิดหน้าผู้ดูแลศูนย์", "Membuka halaman admin pusat", "Membuka halaman admin pusat"),
  otherChild: i18n("Dùng dữ liệu của trẻ khác", "Use another child's data", "使用其他孩子资料", "ใช้ข้อมูลเด็กคนอื่น", "Memakai data anak lain", "Menggunakan data anak lain"),
  repeatedSubmit: i18n("Bấm gửi liên tục khi mạng chậm", "Submit repeatedly when the network is slow", "网络慢时连续提交", "กดส่งซ้ำหลายครั้งเมื่อเน็ตช้า", "Mengirim berulang saat jaringan lambat", "Menghantar berulang apabila rangkaian lambat"),
  fakeTransaction: i18n("Xem nút tắt như giao dịch đã hoàn tất", "Treat a shortcut as a completed transaction", "把快捷按钮当作已完成交易", "มองปุ่มลัดว่าเป็นธุรกรรมสำเร็จแล้ว", "Menganggap tombol pintas sebagai transaksi selesai", "Menganggap butang pintas sebagai transaksi selesai"),
  sharePassword: i18n("Chia sẻ mật khẩu hoặc mã xác thực", "Share password or verification code", "分享密码或验证码", "แชร์รหัสผ่านหรือรหัสยืนยัน", "Membagikan kata sandi atau kode verifikasi", "Berkongsi kata laluan atau kod pengesahan"),
};

function buildAccountQuiz() {
  return { questions: [
    question(i18n("Sau khi đăng nhập, phụ huynh nên kiểm tra gì trước?", "After signing in, what should parents check first?", "登录后，家长应先检查什么？", "หลังเข้าสู่ระบบ ผู้ปกครองควรตรวจอะไรก่อน?", "Setelah masuk, apa yang perlu dicek orang tua dulu?", "Selepas log masuk, apa yang perlu disemak ibu bapa dahulu?"), i18n("Tên phụ huynh, tên con và dữ liệu đang hiển thị", "Parent name, child name, and visible data", "家长姓名、孩子姓名和当前显示资料", "ชื่อผู้ปกครอง ชื่อบุตร และข้อมูลที่แสดง", "Nama orang tua, nama anak, dan data yang tampil", "Nama ibu bapa, nama anak dan data yang terpapar"), wrong.adminPage, wrong.teacherPassword, wrong.staffPayroll, explain.account),
    question(i18n("Khi tài khoản có nhiều con, thói quen an toàn là gì?", "When an account has multiple children, what is the safe habit?", "一个账号有多个孩子时，安全习惯是什么？", "เมื่อบัญชีมีบุตรหลายคน นิสัยที่ปลอดภัยคืออะไร?", "Saat satu akun punya beberapa anak, kebiasaan aman apa?", "Apabila satu akaun ada beberapa anak, amalan selamat apa?"), i18n("Đọc tên con trên từng màn hình trước khi thao tác", "Read the child name on each screen before acting", "操作前在每个页面确认孩子姓名", "อ่านชื่อบุตรในแต่ละหน้าก่อนทำรายการ", "Baca nama anak di tiap layar sebelum bertindak", "Baca nama anak pada setiap skrin sebelum bertindak"), wrong.otherChild, wrong.guess, wrong.delete, explain.account),
    question(i18n("Thông tin nào phù hợp để cập nhật trong hồ sơ phụ huynh?", "Which information belongs in the parent profile?", "家长资料中适合更新什么信息？", "ข้อมูลใดเหมาะกับโปรไฟล์ผู้ปกครอง?", "Informasi apa yang sesuai untuk profil orang tua?", "Maklumat apa sesuai untuk profil ibu bapa?"), i18n("Thông tin liên hệ chính xác của chính phụ huynh", "The parent's own accurate contact details", "家长本人的正确联系方式", "ข้อมูลติดต่อจริงของผู้ปกครองเอง", "Kontak benar milik orang tua sendiri", "Kontak betul milik ibu bapa sendiri"), wrong.teacherPassword, wrong.otherChild, wrong.guess, explain.account),
    question(i18n("Nếu quên mật khẩu, phụ huynh nên làm gì?", "If the password is forgotten, what should parents do?", "如果忘记密码，家长应该怎么做？", "ถ้าลืมรหัสผ่าน ผู้ปกครองควรทำอย่างไร?", "Jika lupa kata sandi, apa yang orang tua lakukan?", "Jika lupa kata laluan, apa yang ibu bapa perlu buat?"), i18n("Dùng luồng khôi phục mật khẩu chính thức", "Use the official password recovery flow", "使用官方密码找回流程", "ใช้ขั้นตอนกู้คืนรหัสผ่านอย่างเป็นทางการ", "Gunakan alur pemulihan kata sandi resmi", "Gunakan aliran pemulihan kata laluan rasmi"), wrong.sharePassword, wrong.teacherPassword, wrong.publicGroup, explain.account),
    question(i18n("Trên thiết bị dùng chung, phụ huynh cần nhớ điều gì?", "On a shared device, what should parents remember?", "使用共用设备时，家长应记住什么？", "บนอุปกรณ์ที่ใช้ร่วมกัน ผู้ปกครองต้องจำอะไร?", "Di perangkat bersama, apa yang perlu diingat orang tua?", "Pada peranti bersama, apa yang perlu diingat ibu bapa?"), i18n("Không lưu mật khẩu và đăng xuất khi dùng xong", "Do not save the password and sign out after use", "不要保存密码，使用后退出登录", "ไม่บันทึกรหัสผ่านและออกจากระบบหลังใช้", "Jangan simpan kata sandi dan keluar setelah selesai", "Jangan simpan kata laluan dan log keluar selepas guna"), wrong.sharePassword, wrong.teacherPassword, wrong.adminPage, explain.account),
    question(i18n("Trang quyền riêng tư giúp phụ huynh hiểu điều gì?", "What does the privacy page help parents understand?", "隐私页面帮助家长理解什么？", "หน้าความเป็นส่วนตัวช่วยให้ผู้ปกครองเข้าใจอะไร?", "Hal apa yang dijelaskan halaman privasi?", "Perkara apa diterangkan halaman privasi?"), i18n("Cách dữ liệu gia đình được sử dụng và bảo vệ", "How family data is used and protected", "家庭资料如何被使用和保护", "วิธีใช้และปกป้องข้อมูลครอบครัว", "Cara data keluarga digunakan dan dilindungi", "Cara data keluarga digunakan dan dilindungi"), wrong.staffPayroll, wrong.adminPage, wrong.delete, explain.account),
  ] };
}

function buildScheduleQuiz() {
  return { questions: [
    question(i18n("Lịch tuần cho phụ huynh biết thông tin nào?", "What does the weekly schedule show parents?", "周课表向家长显示什么信息？", "ตารางรายสัปดาห์บอกข้อมูลอะไรกับผู้ปกครอง?", "Jadwal mingguan menunjukkan apa kepada orang tua?", "Jadual mingguan menunjukkan apa kepada ibu bapa?"), i18n("Ngày, giờ, lớp và con liên quan đến từng buổi học", "Date, time, class, and child for each session", "每节课的日期、时间、班级和孩子", "วัน เวลา คลาส และบุตรของแต่ละคาบ", "Tanggal, waktu, kelas, dan anak untuk tiap sesi", "Tarikh, masa, kelas dan anak untuk setiap sesi"), wrong.staffPayroll, wrong.teacherPassword, wrong.adminPage, explain.schedule),
    question(i18n("Nếu chưa thấy một buổi học trên lịch, bước đầu tiên là gì?", "If a session is missing from the schedule, what is the first step?", "如果课表中缺少一节课，第一步是什么？", "ถ้าไม่เห็นคาบเรียนในตาราง ขั้นแรกคืออะไร?", "Jika sesi tidak terlihat di jadwal, langkah pertama apa?", "Jika sesi tidak kelihatan pada jadual, langkah pertama apa?"), i18n("Kiểm tra đúng tuần hoặc ngày rồi làm mới dữ liệu", "Check the correct week or day and refresh data", "确认周或日期正确，然后刷新资料", "ตรวจสัปดาห์หรือวันให้ถูกแล้วรีเฟรชข้อมูล", "Cek minggu atau hari yang benar lalu segarkan data", "Semak minggu atau hari yang betul lalu segarkan data"), wrong.repeatedSubmit, wrong.delete, wrong.guess, explain.schedule),
    question(i18n("Màn Điểm danh của phụ huynh dùng để làm gì?", "What is the parent Attendance screen for?", "家长端考勤页面用于什么？", "หน้าการเข้าเรียนของผู้ปกครองใช้ทำอะไร?", "Untuk apa layar absensi orang tua?", "Untuk apa skrin kehadiran ibu bapa?"), i18n("Xem lịch sử đi học của con", "View the child's attendance history", "查看孩子的到课历史", "ดูประวัติการมาเรียนของบุตร", "Melihat riwayat kehadiran anak", "Melihat sejarah kehadiran anak"), wrong.delete, wrong.adminPage, wrong.staffPayroll, explain.schedule),
    question(i18n("Khi gửi đơn xin nghỉ, phụ huynh phải chọn đúng gì?", "When sending a leave request, what must parents choose correctly?", "提交请假时，家长必须正确选择什么？", "เมื่อส่งใบลา ผู้ปกครองต้องเลือกอะไรให้ถูก?", "Saat mengirim izin, apa yang harus dipilih dengan benar?", "Semasa menghantar cuti, apa yang mesti dipilih dengan betul?"), i18n("Con, lớp và buổi học cần nghỉ", "Child, class, and session to be missed", "要请假的孩子、班级和课次", "บุตร คลาส และคาบที่จะลา", "Anak, kelas, dan sesi yang izin", "Anak, kelas dan sesi yang cuti"), wrong.otherChild, wrong.teacherPassword, wrong.staffPayroll, explain.schedule),
    question(i18n("Sau khi gửi đơn nghỉ, thao tác an toàn là gì?", "After submitting leave, what is the safe action?", "提交请假后，安全做法是什么？", "หลังส่งใบลาแล้ว วิธีที่ปลอดภัยคืออะไร?", "Setelah mengirim izin, tindakan aman apa?", "Selepas menghantar cuti, tindakan selamat apa?"), i18n("Chờ phản hồi và kiểm tra trạng thái đơn", "Wait for response and check request status", "等待回复并查看申请状态", "รอคำตอบและตรวจสถานะใบลา", "Tunggu respons dan cek status izin", "Tunggu respons dan semak status cuti"), wrong.repeatedSubmit, wrong.delete, wrong.guess, explain.schedule),
    question(i18n("Nếu lịch và điểm danh mâu thuẫn, nên gửi gì cho trung tâm?", "If schedule and attendance conflict, what should be sent to the center?", "如果课表和考勤不一致，应发给中心什么？", "ถ้าตารางและการเข้าเรียนไม่ตรงกัน ควรส่งอะไรให้ศูนย์?", "Jika jadwal dan absensi bertentangan, apa yang dikirim ke pusat?", "Jika jadual dan kehadiran bercanggah, apa yang dihantar kepada pusat?"), i18n("Tên con, lớp, buổi học và ảnh màn hình riêng tư", "Child name, class, session, and a private screenshot", "孩子姓名、班级、课次和私下发送的截图", "ชื่อบุตร คลาส คาบเรียน และภาพหน้าจอแบบส่วนตัว", "Nama anak, kelas, sesi, dan tangkapan layar pribadi", "Nama anak, kelas, sesi dan tangkapan skrin peribadi"), wrong.sharePassword, wrong.publicGroup, wrong.guess, explain.schedule),
  ] };
}

function buildLearningQuiz() {
  return { questions: [
    question(i18n("Trước khi nộp bài, phụ huynh cần kiểm tra gì?", "Before submitting homework, what should parents check?", "提交作业前，家长应检查什么？", "ก่อนส่งงาน ผู้ปกครองควรตรวจอะไร?", "Sebelum mengirim tugas, apa yang perlu dicek?", "Sebelum menghantar tugasan, apa yang perlu disemak?"), i18n("Đúng con, đúng bài và đúng hạn nộp", "Correct child, assignment, and due time", "孩子、作业和截止时间正确", "บุตร งาน และกำหนดส่งถูกต้อง", "Anak, tugas, dan batas waktu sudah benar", "Anak, tugasan dan tarikh akhir sudah betul"), wrong.otherChild, wrong.staffPayroll, wrong.adminPage, explain.learning),
    question(i18n("Sau khi chọn file bài làm, nên làm gì?", "After choosing a homework file, what should parents do?", "选择作业文件后，家长应做什么？", "หลังเลือกไฟล์งานแล้ว ผู้ปกครองควรทำอะไร?", "Setelah memilih file tugas, apa yang dilakukan?", "Selepas memilih fail tugasan, apa yang dibuat?"), i18n("Kiểm tra tên file, gửi một lần và chờ trạng thái", "Check the file name, submit once, and wait for status", "检查文件名，提交一次并等待状态", "ตรวจชื่อไฟล์ ส่งครั้งเดียว และรอสถานะ", "Cek nama file, kirim sekali, dan tunggu status", "Semak nama fail, hantar sekali dan tunggu status"), wrong.repeatedSubmit, wrong.publicGroup, wrong.delete, explain.learning),
    question(i18n("Trạng thái bài tập giúp phụ huynh hiểu điều gì?", "What do assignment statuses help parents understand?", "作业状态帮助家长理解什么？", "สถานะงานช่วยให้ผู้ปกครองเข้าใจอะไร?", "Status tugas membantu orang tua memahami apa?", "Status tugasan membantu ibu bapa memahami apa?"), i18n("Bài nào cần làm, đã nộp hoặc đã được phản hồi", "Which work is pending, submitted, or reviewed", "哪些作业待完成、已提交或已反馈", "งานใดต้องทำ ส่งแล้ว หรือได้รับคำแนะนำแล้ว", "Tugas mana belum selesai, sudah dikirim, atau sudah diberi umpan balik", "Tugasan mana belum selesai, sudah dihantar atau sudah diberi maklum balas"), wrong.staffPayroll, wrong.adminPage, wrong.delete, explain.learning),
    question(i18n("Báo cáo học tập dùng để theo dõi điều gì?", "What is a learning report used to follow?", "学习报告用于跟进什么？", "รายงานการเรียนใช้ติดตามอะไร?", "Laporan belajar digunakan untuk mengikuti apa?", "Laporan belajar digunakan untuk mengikuti apa?"), i18n("Nhận xét và tiến bộ của đúng học viên", "Comments and progress for the correct student", "正确学生的评价和进步", "ความคิดเห็นและความก้าวหน้าของนักเรียนที่ถูกต้อง", "Komentar dan progres siswa yang tepat", "Komen dan progres pelajar yang tepat"), wrong.teacherPassword, wrong.staffPayroll, wrong.adminPage, explain.learning),
    question(i18n("Khi chứng chỉ đã được cấp, phụ huynh có thể làm gì?", "When a certificate is issued, what can parents do?", "证书签发后，家长可以做什么？", "เมื่อออกประกาศนียบัตรแล้ว ผู้ปกครองทำอะไรได้?", "Saat sertifikat diterbitkan, apa yang bisa dilakukan orang tua?", "Apabila sijil dikeluarkan, apa yang boleh dibuat ibu bapa?"), i18n("Mở hoặc tải chứng chỉ của đúng con", "Open or download the correct child's certificate", "打开或下载正确孩子的证书", "เปิดหรือดาวน์โหลดใบรับรองของบุตรที่ถูกต้อง", "Membuka atau mengunduh sertifikat anak yang tepat", "Membuka atau memuat turun sijil anak yang tepat"), wrong.otherChild, wrong.delete, wrong.publicGroup, explain.learning),
    question(i18n("Cách chia sẻ báo cáo hoặc chứng chỉ an toàn là gì?", "What is the safe way to share reports or certificates?", "安全分享报告或证书的方式是什么？", "วิธีแชร์รายงานหรือใบรับรองอย่างปลอดภัยคืออะไร?", "Bagaimana cara aman membagikan laporan atau sertifikat?", "Bagaimana cara selamat berkongsi laporan atau sijil?"), i18n("Chỉ gửi riêng cho người thật sự cần xem", "Send privately only to people who truly need it", "只私下发送给真正需要查看的人", "ส่งแบบส่วนตัวเฉพาะคนที่จำเป็นต้องดู", "Kirim pribadi hanya ke orang yang benar-benar perlu melihat", "Hantar secara peribadi hanya kepada orang yang benar-benar perlu melihat"), wrong.publicGroup, wrong.sharePassword, wrong.teacherPassword, explain.learning),
  ] };
}

function buildWalletQuiz() {
  return { questions: [
    question(i18n("Ví gia đình hiển thị thông tin chính nào?", "What main information does the family wallet show?", "家庭钱包主要显示什么信息？", "กระเป๋าครอบครัวแสดงข้อมูลหลักอะไร?", "Informasi utama apa yang tampil di Wallet keluarga?", "Maklumat utama apa yang terpapar dalam Wallet keluarga?"), i18n("Số dư và giao dịch đã ghi nhận của tài khoản", "Balance and recorded account transactions", "余额和已记录的账号交易", "ยอดคงเหลือและธุรกรรมที่บันทึกไว้", "Saldo dan transaksi akun yang tercatat", "Baki dan transaksi akaun yang direkod"), wrong.staffPayroll, wrong.adminPage, wrong.teacherPassword, explain.wallet),
    question(i18n("Trước khi dùng MoovPass, cần kiểm tra gì?", "Before using MoovPass, what should be checked?", "使用 MoovPass 前应检查什么？", "ก่อนใช้ MoovPass ต้องตรวจอะไร?", "Sebelum memakai MoovPass, apa yang perlu dicek?", "Sebelum menggunakan MoovPass, apa yang perlu disemak?"), i18n("Tên con, trạng thái thẻ và hạn dùng", "Child name, card status, and expiry", "孩子姓名、卡片状态和有效期", "ชื่อบุตร สถานะบัตร และวันหมดอายุ", "Nama anak, status kartu, dan masa berlaku", "Nama anak, status kad dan tempoh sah"), wrong.otherChild, wrong.teacherPassword, wrong.guess, explain.wallet),
    question(i18n("Luồng đúng để hiện QR của thẻ là gì?", "What is the correct flow to show a card QR?", "显示卡片 QR 的正确流程是什么？", "ขั้นตอนที่ถูกต้องเพื่อแสดง QR ของบัตรคืออะไร?", "Apa alur benar untuk menampilkan QR kartu?", "Apa aliran betul untuk memaparkan QR kad?"), i18n("Vào Ví, xem danh sách thẻ, chọn đúng thẻ rồi hiện QR", "Open Wallet, view cards, choose the correct card, then show QR", "进入钱包，查看卡片列表，选择正确卡片后显示 QR", "เข้า Wallet ดูรายการบัตร เลือกบัตรให้ถูก แล้วแสดง QR", "Buka Wallet, lihat daftar kartu, pilih kartu tepat, lalu tampilkan QR", "Buka Wallet, lihat senarai kad, pilih kad tepat, lalu paparkan QR"), wrong.fakeTransaction, wrong.adminPage, wrong.delete, explain.wallet),
    question(i18n("Các nút tắt trong khu Ví nên được hiểu thế nào?", "How should wallet shortcuts be understood?", "钱包区快捷按钮应如何理解？", "ปุ่มลัดในกระเป๋าควรเข้าใจอย่างไร?", "Bagaimana memahami pintasan di Wallet?", "Bagaimana memahami pintasan dalam Wallet?"), i18n("Chỉ thao tác khi màn hình thật sự mở quy trình rõ ràng", "Act only when the real screen opens a clear process", "只有真实页面打开明确流程时才操作", "ทำรายการเฉพาะเมื่อหน้าจอจริงเปิดขั้นตอนชัดเจน", "Bertindak hanya saat layar nyata membuka proses jelas", "Bertindak hanya apabila skrin sebenar membuka proses jelas"), wrong.fakeTransaction, wrong.repeatedSubmit, wrong.guess, explain.wallet),
    question(i18n("Đã thanh toán nhưng Ví chưa cập nhật, nên gửi gì?", "If payment was made but Wallet is not updated, what should be sent?", "已付款但钱包未更新，应发送什么？", "จ่ายแล้วแต่ Wallet ยังไม่อัปเดต ควรส่งอะไร?", "Sudah bayar tetapi Wallet belum diperbarui, apa yang dikirim?", "Sudah bayar tetapi Wallet belum dikemas kini, apa yang dihantar?"), i18n("Tên con, số tiền, thời điểm và chứng từ qua kênh riêng", "Child name, amount, time, and proof through a private channel", "孩子姓名、金额、时间和通过私密渠道发送的凭证", "ชื่อบุตร จำนวนเงิน เวลา และหลักฐานผ่านช่องทางส่วนตัว", "Nama anak, nominal, waktu, dan bukti lewat kanal pribadi", "Nama anak, jumlah, masa dan bukti melalui saluran peribadi"), wrong.publicGroup, wrong.sharePassword, wrong.repeatedSubmit, explain.wallet),
    question(i18n("Đánh giá sau buổi học nên có nội dung gì?", "What should a post-session review contain?", "课后评价应包含什么？", "รีวิวหลังเรียนควรมีเนื้อหาอะไร?", "Apa isi ulasan setelah sesi?", "Apa kandungan ulasan selepas sesi?"), i18n("Nhận xét cụ thể về đúng buổi học và trải nghiệm", "Specific feedback about the correct session and experience", "关于正确课次和体验的具体反馈", "ความคิดเห็นเฉพาะเกี่ยวกับคาบที่ถูกต้องและประสบการณ์", "Ulasan spesifik tentang sesi dan pengalaman yang tepat", "Ulasan khusus tentang sesi dan pengalaman yang tepat"), wrong.otherChild, wrong.teacherPassword, wrong.adminPage, explain.wallet),
  ] };
}

function buildCommunicationQuiz() {
  return { questions: [
    question(i18n("Ba kênh trao đổi chính trong Tin nhắn là gì?", "What are the three main message channels?", "消息中的三个主要沟通渠道是什么？", "ช่องทางข้อความหลักสามแบบคืออะไร?", "Apa tiga kanal utama di Pesan?", "Apa tiga saluran utama dalam Mesej?"), i18n("Nhà trường, nhóm lớp và hội thoại riêng", "School, class group, and private conversation", "学校、班级群和私人对话", "โรงเรียน กลุ่มคลาส และแชตส่วนตัว", "Sekolah, grup kelas, dan percakapan pribadi", "Sekolah, kumpulan kelas dan perbualan peribadi"), wrong.staffPayroll, wrong.adminPage, wrong.teacherPassword, explain.communication),
    question(i18n("Thông tin riêng của một học viên nên gửi ở đâu?", "Where should private information about one student be sent?", "单个学生的私人信息应发送到哪里？", "ข้อมูลส่วนตัวของนักเรียนหนึ่งคนควรส่งที่ไหน?", "Di mana informasi pribadi satu siswa dikirim?", "Di mana maklumat peribadi satu pelajar dihantar?"), i18n("Hội thoại riêng đúng người nhận", "The correct private conversation", "正确的私人对话", "แชตส่วนตัวกับผู้รับที่ถูกต้อง", "Percakapan pribadi dengan penerima yang tepat", "Perbualan peribadi dengan penerima yang tepat"), wrong.publicGroup, wrong.otherChild, wrong.sharePassword, explain.communication),
    question(i18n("Nhóm lớp phù hợp với nội dung nào?", "What content is suitable for a class group?", "班级群适合发送什么内容？", "กลุ่มคลาสเหมาะกับเนื้อหาแบบใด?", "Konten apa yang cocok untuk grup kelas?", "Kandungan apa sesuai untuk kumpulan kelas?"), i18n("Thông báo chung liên quan cả lớp", "General notices for the whole class", "与全班相关的一般通知", "ประกาศทั่วไปที่เกี่ยวกับทั้งคลาส", "Pengumuman umum untuk seluruh kelas", "Pengumuman umum untuk seluruh kelas"), wrong.teacherPassword, wrong.publicGroup, wrong.otherChild, explain.communication),
    question(i18n("Lịch họp lớp trong app giúp phụ huynh làm gì?", "What does a class meeting entry help parents do?", "应用里的班级会议条目帮助家长做什么？", "รายการประชุมคลาสในแอปช่วยผู้ปกครองทำอะไร?", "Entri rapat kelas membantu orang tua melakukan apa?", "Entri mesyuarat kelas membantu ibu bapa membuat apa?"), i18n("Xem thời gian và tham gia đúng cuộc họp", "See the time and join the correct meeting", "查看时间并加入正确会议", "ดูเวลาและเข้าประชุมให้ถูก", "Melihat waktu dan masuk rapat yang tepat", "Melihat masa dan masuk mesyuarat yang tepat"), wrong.staffPayroll, wrong.delete, wrong.adminPage, explain.communication),
    question(i18n("Trước khi tham gia Live, phụ huynh nên kiểm tra gì?", "Before joining Live, what should parents check?", "加入 Live 前，家长应检查什么？", "ก่อนเข้า Live ผู้ปกครองควรตรวจอะไร?", "Sebelum ikut Live, apa yang orang tua cek?", "Sebelum ikut Live, apa yang ibu bapa semak?"), i18n("Tên phòng, buổi học và đúng tài khoản gia đình", "Room name, session, and correct family account", "房间名称、课次和正确家庭账号", "ชื่อห้อง คาบเรียน และบัญชีครอบครัวที่ถูกต้อง", "Nama ruang, sesi, dan akun keluarga yang tepat", "Nama bilik, sesi dan akaun keluarga yang tepat"), wrong.sharePassword, wrong.otherChild, wrong.guess, explain.communication),
    question(i18n("Muốn gọi thoại cho giáo viên, phụ huynh bắt đầu ở đâu?", "Where should parents start a voice call to a teacher?", "想给教师语音通话时，家长应从哪里开始？", "ถ้าต้องการโทรหาครู ผู้ปกครองควรเริ่มที่ไหน?", "Jika ingin menelepon guru, orang tua mulai dari mana?", "Jika mahu menelefon guru, ibu bapa mula dari mana?"), i18n("Hội thoại riêng đúng giáo viên", "The private conversation with the correct teacher", "与正确教师的私人对话", "แชตส่วนตัวกับครูที่ถูกต้อง", "Percakapan pribadi dengan guru yang tepat", "Perbualan peribadi dengan guru yang tepat"), wrong.publicGroup, wrong.adminPage, wrong.staffPayroll, explain.communication),
  ] };
}

function buildSafetyQuiz() {
  return { questions: [
    question(i18n("Khi có thông báo mới, phụ huynh nên làm gì?", "When a new notice appears, what should parents do?", "出现新通知时，家长应该怎么做？", "เมื่อมีประกาศใหม่ ผู้ปกครองควรทำอะไร?", "Saat ada pemberitahuan baru, apa yang orang tua lakukan?", "Apabila ada notis baru, apa yang ibu bapa perlu buat?"), i18n("Mở và đọc nội dung cần xử lý", "Open and read the item that needs attention", "打开并阅读需要处理的内容", "เปิดและอ่านข้อความที่ต้องจัดการ", "Buka dan baca hal yang perlu ditangani", "Buka dan baca perkara yang perlu dikendalikan"), wrong.delete, wrong.adminPage, wrong.staffPayroll, explain.safety),
    question(i18n("Khi nào nên dùng Đánh dấu tất cả đã đọc?", "When should Mark all read be used?", "什么时候应使用全部标记为已读？", "ควรใช้ทำเครื่องหมายว่าอ่านทั้งหมดเมื่อไร?", "Kapan tanda semua sudah dibaca digunakan?", "Bila tanda semua sudah dibaca digunakan?"), i18n("Sau khi đã rà các thông báo cần xử lý", "After reviewing notices that need action", "查看完需要处理的通知之后", "หลังตรวจประกาศที่ต้องจัดการแล้ว", "Setelah meninjau pemberitahuan yang perlu tindakan", "Selepas menyemak notis yang perlu tindakan"), wrong.guess, wrong.repeatedSubmit, wrong.delete, explain.safety),
    question(i18n("Trợ lý AI trong app nên được dùng như thế nào?", "How should the in-app AI assistant be used?", "应用内 AI 助手应如何使用？", "ผู้ช่วย AI ในแอปควรใช้อย่างไร?", "Bagaimana asisten AI di aplikasi digunakan?", "Bagaimana pembantu AI dalam aplikasi digunakan?"), i18n("Dùng để giải thích và gợi ý, rồi kiểm lại nguồn chính thức", "Use it for explanation and suggestions, then verify official sources", "用于解释和建议，然后核对官方来源", "ใช้เพื่ออธิบายและแนะนำ แล้วตรวจแหล่งข้อมูลทางการอีกครั้ง", "Dipakai untuk penjelasan dan saran, lalu cek sumber resmi", "Digunakan untuk penjelasan dan cadangan, lalu semak sumber rasmi"), wrong.sharePassword, wrong.adminPage, wrong.delete, explain.safety),
    question(i18n("Thông tin nào không nên nhập vào trợ lý AI?", "Which information should not be entered into the AI assistant?", "哪些信息不应输入 AI 助手？", "ข้อมูลใดไม่ควรกรอกในผู้ช่วย AI?", "Informasi apa yang tidak boleh dimasukkan ke asisten AI?", "Maklumat apa tidak boleh dimasukkan kepada pembantu AI?"), i18n("Mật khẩu, mã xác thực và dữ liệu nhạy cảm của trẻ", "Password, verification code, and sensitive child data", "密码、验证码和孩子敏感资料", "รหัสผ่าน รหัสยืนยัน และข้อมูลละเอียดอ่อนของเด็ก", "Kata sandi, kode verifikasi, dan data sensitif anak", "Kata laluan, kod pengesahan dan data sensitif anak"), wrong.sharePassword, wrong.publicGroup, wrong.guess, explain.safety),
    question(i18n("Đổi ngôn ngữ trong app làm thay đổi điều gì?", "What changes when the app language is changed?", "更改应用语言会改变什么？", "การเปลี่ยนภาษาในแอปเปลี่ยนอะไร?", "Apa yang berubah saat bahasa aplikasi diganti?", "Apa yang berubah apabila bahasa aplikasi ditukar?"), i18n("Cách hiển thị chữ, không đổi dữ liệu thật", "Text display, not the real data", "文字显示方式，而不是实际资料", "การแสดงข้อความ ไม่ใช่ข้อมูลจริง", "Tampilan teks, bukan data sebenarnya", "Paparan teks, bukan data sebenar"), wrong.otherChild, wrong.staffPayroll, wrong.adminPage, explain.safety),
    question(i18n("Kết thúc sử dụng trên thiết bị chung, cần làm gì?", "After using a shared device, what should parents do?", "使用共用设备后，家长应做什么？", "หลังใช้อุปกรณ์ร่วม ผู้ปกครองควรทำอะไร?", "Setelah memakai perangkat bersama, apa yang dilakukan orang tua?", "Selepas menggunakan peranti bersama, apa yang ibu bapa perlu buat?"), i18n("Đăng xuất và không lưu mật khẩu", "Sign out and do not save the password", "退出登录并不要保存密码", "ออกจากระบบและไม่บันทึกรหัสผ่าน", "Keluar dan jangan simpan kata sandi", "Log keluar dan jangan simpan kata laluan"), wrong.sharePassword, wrong.publicGroup, wrong.teacherPassword, explain.safety),
  ] };
}

export function buildParentVideoCourse(source) {
  return {
    role: "PARENT",
    slug: "moovpark-for-parent",
    coverImageUrl: source?.coverImageUrl ?? "https://storage.googleapis.com/moovpark-media/web/academy-banners/parent-learning-portal.webp",
    accessMode: "OPEN",
    level: "BEGINNER",
    sortOrder: 90,
    title: i18n(
      "Cổng học tập dành cho phụ huynh",
      "Parent learning portal",
      "家长学习门户",
      "พอร์ทัลการเรียนรู้สำหรับผู้ปกครอง",
      "Portal belajar untuk orang tua",
      "Portal pembelajaran untuk ibu bapa",
    ),
    summary: i18n(
      "Dùng app gia đình để xem lịch, điểm danh, bài tập, MoovPass, ví, tin nhắn, báo cáo và chứng chỉ của con.",
      "Use the family app to follow schedule, attendance, assignments, MoovPass, wallet, messages, reports, and certificates.",
      "使用家庭应用查看孩子的课表、考勤、作业、MoovPass、钱包、消息、报告和证书。",
      "ใช้แอปครอบครัวเพื่อติดตามตาราง การเข้าเรียน งาน MoovPass กระเป๋า ข้อความ รายงาน และใบรับรองของบุตร",
      "Gunakan aplikasi keluarga untuk mengikuti jadwal, absensi, tugas, MoovPass, Wallet, pesan, laporan, dan sertifikat anak.",
      "Gunakan aplikasi keluarga untuk mengikuti jadual, kehadiran, tugasan, MoovPass, Wallet, mesej, laporan dan sijil anak.",
    ),
    description: i18n(
      "Khóa này dành cho phụ huynh dùng MoovPark Family. Nội dung tập trung vào việc hằng ngày: đăng nhập đúng tài khoản, kiểm đúng con khi gia đình có nhiều bé, xem lịch và điểm danh, gửi đơn xin nghỉ, nộp bài, đọc báo cáo, mở chứng chỉ, dùng MoovPass và Ví, nhắn trung tâm hoặc giáo viên đúng kênh, tham gia họp lớp hoặc Live, đọc thông báo, dùng trợ lý AI cẩn thận và bảo vệ dữ liệu của trẻ.",
      "This course is for parents using MoovPark Family. It focuses on daily work: signing in with the right account, checking the correct child when a family has multiple children, reading schedule and attendance, submitting leave, sending assignments, reading reports, opening certificates, using MoovPass and Wallet, messaging the center or teacher through the right channel, joining meetings or Live, reading notices, using the AI assistant carefully, and protecting child data.",
      "本课程面向使用 MoovPark Family 的家长，重点是日常操作：使用正确账号登录，家庭有多个孩子时确认孩子，查看课表和考勤，提交请假，提交作业，阅读报告，打开证书，使用 MoovPass 和钱包，通过正确渠道联系中心或教师，参加会议或 Live，阅读通知，谨慎使用 AI 助手，并保护孩子资料。",
      "คอร์สนี้สำหรับผู้ปกครองที่ใช้ MoovPark Family โดยเน้นงานประจำวัน: เข้าสู่ระบบด้วยบัญชีที่ถูก ตรวจบุตรให้ถูกเมื่อครอบครัวมีหลายคน ดูตารางและการเข้าเรียน ส่งใบลา ส่งงาน อ่านรายงาน เปิดใบรับรอง ใช้ MoovPass และ Wallet ส่งข้อความถึงศูนย์หรือครูผ่านช่องทางที่ถูก เข้าร่วมประชุมหรือ Live อ่านประกาศ ใช้ผู้ช่วย AI อย่างระวัง และปกป้องข้อมูลเด็ก",
      "Kursus ini untuk orang tua yang memakai MoovPark Family. Fokusnya pekerjaan harian: masuk dengan akun yang tepat, memilih anak yang benar saat keluarga punya beberapa anak, membaca jadwal dan absensi, mengirim izin, mengirim tugas, membaca laporan, membuka sertifikat, memakai MoovPass dan Wallet, mengirim pesan ke pusat atau guru melalui kanal yang tepat, ikut rapat atau Live, membaca pemberitahuan, memakai asisten AI dengan hati-hati, dan melindungi data anak.",
      "Kursus ini untuk ibu bapa yang menggunakan MoovPark Family. Fokusnya kerja harian: log masuk dengan akaun yang tepat, memilih anak yang betul apabila keluarga ada beberapa anak, membaca jadual dan kehadiran, menghantar cuti, menghantar tugasan, membaca laporan, membuka sijil, menggunakan MoovPass dan Wallet, menghantar mesej kepada pusat atau guru melalui saluran tepat, ikut mesyuarat atau Live, membaca notis, menggunakan pembantu AI dengan berhati-hati dan melindungi data anak.",
    ),
    chapters: [
      {
        slug: "parent-account-and-children",
        title: i18n("Đăng nhập, hồ sơ và quản lý nhiều con", "Sign-in, profile, and multiple children", "登录、个人资料与多子女管理", "การเข้าสู่ระบบ โปรไฟล์ และบุตรหลายคน", "Login, profil, dan beberapa anak", "Log masuk, profil dan beberapa anak"),
        lessons: [lesson(
          "parent-account-and-children",
          i18n("Kiểm đúng tài khoản gia đình trước khi thao tác", "Verify the family account before acting", "操作前确认家庭账号", "ตรวจก่อนว่าบัญชีครอบครัวถูกต้อง", "Pastikan akun keluarga sebelum bertindak", "Pastikan akaun keluarga sebelum bertindak"),
          "https://family.moovpark.com/?screen=more",
          i18n(
            "Tài khoản gia đình là nơi phụ huynh theo dõi mọi việc học của con. Nếu đăng nhập nhầm hoặc chọn nhầm con, lịch, bài tập, ví và tin nhắn đều có thể bị hiểu sai. Vì vậy, bài đầu tiên không cần thao tác phức tạp; chỉ cần tạo thói quen kiểm đúng tên phụ huynh, đúng tên con và đúng thông tin đang hiển thị trước khi bấm tiếp.",
            "The family account is where parents follow a child's learning. If the wrong account or child is selected, schedules, homework, wallet, and messages may be misunderstood. This first lesson is simple: build the habit of checking the parent name, child name, and visible information before continuing.",
            "家庭账号是家长跟进孩子学习的地方。如果登录错误账号或选错孩子，课表、作业、钱包和消息都可能被误解。本课很简单：继续操作前先确认家长姓名、孩子姓名和当前显示信息。",
            "บัญชีครอบครัวคือที่ที่ผู้ปกครองติดตามการเรียนของบุตร หากเข้าผิดบัญชีหรือเลือกบุตรผิด ตาราง งาน กระเป๋า และข้อความอาจถูกเข้าใจผิด บทแรกนี้ไม่ซับซ้อน แค่ฝึกตรวจชื่อผู้ปกครอง ชื่อบุตร และข้อมูลที่แสดงก่อนทำต่อ",
            "Akun keluarga adalah tempat orang tua mengikuti belajar anak. Jika akun atau anak salah, jadwal, tugas, Wallet, dan pesan bisa dipahami keliru. Pelajaran pertama sederhana: biasakan mengecek nama orang tua, nama anak, dan informasi yang tampil sebelum lanjut.",
            "Akaun keluarga ialah tempat ibu bapa mengikuti pembelajaran anak. Jika akaun atau anak salah, jadual, tugasan, Wallet dan mesej boleh disalah faham. Pelajaran pertama mudah: biasakan semak nama ibu bapa, nama anak dan maklumat yang terpapar sebelum teruskan.",
          ),
          i18n(
            "Nhìn khu hồ sơ, danh sách con, thông tin liên hệ và các mục như lịch, bài tập, điểm danh. Với gia đình có nhiều con, mỗi màn hình đều cần kiểm lại tên con vì dữ liệu có thể khác nhau.",
            "Check the profile area, child list, contact details, and items such as schedule, assignments, and attendance. For families with multiple children, recheck the child name on every screen because the data can differ.",
            "查看资料区域、孩子列表、联系方式，以及课表、作业、考勤等项目。多子女家庭应在每个页面再次确认孩子姓名，因为资料可能不同。",
            "ดูส่วนโปรไฟล์ รายชื่อบุตร ข้อมูลติดต่อ และรายการอย่างตาราง งาน และการเข้าเรียน สำหรับครอบครัวที่มีบุตรหลายคน ให้ตรวจชื่อบุตรในทุกหน้า เพราะข้อมูลอาจต่างกัน",
            "Lihat area profil, daftar anak, kontak, serta bagian seperti jadwal, tugas, dan absensi. Untuk keluarga dengan beberapa anak, cek ulang nama anak di tiap layar karena data bisa berbeda.",
            "Lihat bahagian profil, senarai anak, kontak serta bahagian seperti jadual, tugasan dan kehadiran. Untuk keluarga dengan beberapa anak, semak semula nama anak pada setiap skrin kerana data boleh berbeza.",
          ),
          i18n(
            ["Đăng nhập bằng tài khoản gia đình được cấp.", "Đọc tên phụ huynh và tên con đang hiển thị.", "Nếu có nhiều con, chọn đúng con trước khi xem dữ liệu.", "Cập nhật thông tin liên hệ thật của phụ huynh khi cần.", "Khi dùng thiết bị chung, đăng xuất sau khi xem xong."],
            ["Sign in with the family account.", "Read the displayed parent and child names.", "If there are multiple children, choose the correct child before viewing data.", "Update the parent's real contact details when needed.", "On shared devices, sign out after use."],
            ["使用家庭账号登录。", "阅读当前显示的家长和孩子姓名。", "如有多个孩子，查看资料前先选择正确孩子。", "需要时更新家长真实联系方式。", "使用共用设备时，看完后退出登录。"],
            ["เข้าสู่ระบบด้วยบัญชีครอบครัว", "อ่านชื่อผู้ปกครองและชื่อบุตรที่แสดง", "ถ้ามีบุตรหลายคน ให้เลือกบุตรให้ถูกก่อนดูข้อมูล", "อัปเดตข้อมูลติดต่อจริงของผู้ปกครองเมื่อจำเป็น", "เมื่อใช้เครื่องร่วม ให้ออกจากระบบหลังใช้งาน"],
            ["Masuk dengan akun keluarga.", "Baca nama orang tua dan anak yang tampil.", "Jika ada beberapa anak, pilih anak yang tepat sebelum melihat data.", "Perbarui kontak asli orang tua bila perlu.", "Di perangkat bersama, keluar setelah selesai."],
            ["Log masuk dengan akaun keluarga.", "Baca nama ibu bapa dan anak yang terpapar.", "Jika ada beberapa anak, pilih anak yang tepat sebelum melihat data.", "Kemas kini kontak sebenar ibu bapa apabila perlu.", "Pada peranti bersama, log keluar selepas selesai."],
          ),
          i18n(
            "Đừng mượn tài khoản của người khác hoặc lưu mật khẩu trên máy dùng chung. Chỉ một lần đăng nhập nhầm cũng có thể khiến bạn xem sai lịch, nộp nhầm bài hoặc gửi tin nhắn sai người.",
            "Do not borrow another account or save the password on a shared device. One wrong sign-in can lead to the wrong schedule, homework, or message recipient.",
            "不要借用他人账号，也不要在共用设备保存密码。一次错误登录就可能看错课表、交错作业或发错消息。",
            "อย่ายืมบัญชีคนอื่นหรือบันทึกรหัสผ่านบนเครื่องร่วม การเข้าผิดครั้งเดียวอาจทำให้ดูตารางผิด ส่งงานผิด หรือส่งข้อความผิดคน",
            "Jangan meminjam akun orang lain atau menyimpan kata sandi di perangkat bersama. Satu kali salah masuk bisa membuat jadwal, tugas, atau penerima pesan keliru.",
            "Jangan meminjam akaun orang lain atau menyimpan kata laluan pada peranti bersama. Satu kali salah log masuk boleh membuat jadual, tugasan atau penerima mesej keliru.",
          ),
          560,
        )],
        quiz: buildAccountQuiz(),
      },
      {
        slug: "parent-schedule-attendance-and-leave",
        title: i18n("Lịch học, điểm danh và xin nghỉ", "Schedule, attendance, and leave requests", "课表、考勤与请假", "ตารางเรียน การเข้าเรียน และการลา", "Jadwal, absensi, dan izin", "Jadual, kehadiran dan cuti"),
        lessons: [lesson(
          "parent-schedule-attendance-and-leave",
          i18n("Theo dõi lịch học và gửi đơn nghỉ rõ ràng", "Follow schedule and submit clear leave requests", "跟进课表并清楚提交请假", "ติดตามตารางและส่งใบลาให้ชัดเจน", "Ikuti jadwal dan kirim izin dengan jelas", "Ikuti jadual dan hantar cuti dengan jelas"),
          "https://family.moovpark.com/?screen=schedule&view=week",
          i18n(
            "Lịch học giúp phụ huynh biết con học ngày nào, giờ nào và lớp nào. Điểm danh giúp nhìn lại con đã tham gia ra sao. Xin nghỉ giúp trung tâm biết trước khi con vắng. Ba việc này nên được xem cùng nhau: lịch cho biết buổi học dự kiến, điểm danh cho biết thực tế, còn đơn nghỉ giải thích lý do nếu con không tham gia.",
            "Schedule shows when and where the child studies. Attendance shows what actually happened. Leave requests tell the center before an absence. These three should be read together: schedule is the plan, attendance is the record, and leave explains an absence.",
            "课表说明孩子何时上课、在哪个班上课。考勤显示实际到课情况。请假让中心提前知道孩子会缺席。这三项应一起看：课表是计划，考勤是记录，请假说明缺席原因。",
            "ตารางบอกว่าบุตรเรียนวันไหน เวลาใด และคลาสใด การเข้าเรียนบอกว่าเกิดขึ้นจริงอย่างไร ใบลาช่วยให้ศูนย์รู้ก่อนเมื่อบุตรขาดเรียน สามอย่างนี้ควรอ่านร่วมกัน: ตารางคือแผน การเข้าเรียนคือบันทึก และใบลาคือเหตุผลของการขาด",
            "Jadwal menunjukkan kapan dan di kelas mana anak belajar. Absensi menunjukkan yang terjadi sebenarnya. Izin memberi tahu pusat sebelum anak absen. Tiga hal ini perlu dibaca bersama: jadwal adalah rencana, absensi adalah catatan, dan izin menjelaskan ketidakhadiran.",
            "Jadual menunjukkan bila dan di kelas mana anak belajar. Kehadiran menunjukkan perkara sebenar. Cuti memberitahu pusat sebelum anak tidak hadir. Tiga perkara ini perlu dibaca bersama: jadual ialah rancangan, kehadiran ialah rekod dan cuti menjelaskan ketidakhadiran.",
          ),
          i18n(
            "Kiểm ngày, giờ, tên lớp, tên con, trạng thái điểm danh và trạng thái đơn nghỉ. Nếu có mâu thuẫn, hãy gửi thông tin cụ thể cho trung tâm thay vì gửi nhiều đơn lặp lại.",
            "Check date, time, class name, child name, attendance status, and leave request status. If something conflicts, send specific details to the center instead of repeating requests.",
            "检查日期、时间、班级名称、孩子姓名、考勤状态和请假状态。如有冲突，应向中心发送具体信息，而不是重复提交。",
            "ตรวจวัน เวลา ชื่อคลาส ชื่อบุตร สถานะการเข้าเรียน และสถานะใบลา หากข้อมูลขัดกัน ให้ส่งรายละเอียดชัดเจนให้ศูนย์ แทนการส่งซ้ำหลายครั้ง",
            "Cek tanggal, waktu, nama kelas, nama anak, status absensi, dan status izin. Jika ada konflik, kirim detail spesifik ke pusat, bukan mengirim permintaan berulang.",
            "Semak tarikh, masa, nama kelas, nama anak, status kehadiran dan status cuti. Jika ada konflik, hantar butiran khusus kepada pusat, bukan menghantar permintaan berulang.",
          ),
          i18n(
            ["Mở lịch tuần hoặc ngày cần xem.", "Đọc đúng tên con và lớp trong từng buổi.", "Mở điểm danh để xem trạng thái đã ghi nhận.", "Nếu con nghỉ, gửi đơn với đúng buổi học và lý do ngắn gọn.", "Sau khi gửi, chờ trạng thái phản hồi trước khi gửi lại."],
            ["Open the week or day schedule.", "Read the correct child and class for each session.", "Open attendance to view recorded status.", "If the child is absent, submit leave for the correct session with a short reason.", "After submitting, wait for the response status before sending again."],
            ["打开要查看的周或日课表。", "阅读每节课对应的孩子和班级。", "打开考勤查看已记录状态。", "如孩子缺席，为正确课次提交请假并写简短原因。", "提交后等待状态回复，再决定是否需要再次联系。"],
            ["เปิดตารางรายสัปดาห์หรือรายวันที่ต้องดู", "อ่านชื่อบุตรและคลาสให้ถูกในแต่ละคาบ", "เปิดการเข้าเรียนเพื่อดูสถานะที่บันทึกไว้", "ถ้าบุตรลา ให้ส่งใบลาของคาบที่ถูกพร้อมเหตุผลสั้น ๆ", "หลังส่งแล้ว รอสถานะตอบกลับก่อนส่งซ้ำ"],
            ["Buka jadwal minggu atau hari yang perlu dilihat.", "Baca anak dan kelas yang tepat pada tiap sesi.", "Buka absensi untuk melihat status tercatat.", "Jika anak absen, kirim izin untuk sesi tepat dengan alasan singkat.", "Setelah mengirim, tunggu status respons sebelum mengirim lagi."],
            ["Buka jadual minggu atau hari yang perlu dilihat.", "Baca anak dan kelas yang tepat pada setiap sesi.", "Buka kehadiran untuk melihat status direkod.", "Jika anak tidak hadir, hantar cuti untuk sesi tepat dengan sebab ringkas.", "Selepas menghantar, tunggu status respons sebelum menghantar lagi."],
          ),
          i18n(
            "Đừng coi lịch và điểm danh là một thứ giống nhau. Lịch là kế hoạch, điểm danh là kết quả đã ghi nhận; nếu hai phần khác nhau, cần hỏi trung tâm bằng thông tin rõ ràng.",
            "Do not treat schedule and attendance as the same thing. Schedule is the plan, attendance is the recorded result; if they differ, ask the center with clear details.",
            "不要把课表和考勤当成同一件事。课表是计划，考勤是已记录结果；如果不一致，应带着清楚信息询问中心。",
            "อย่ามองตารางและการเข้าเรียนว่าเป็นอย่างเดียวกัน ตารางคือแผน การเข้าเรียนคือผลที่บันทึกแล้ว หากต่างกันให้ถามศูนย์ด้วยข้อมูลที่ชัด",
            "Jangan menganggap jadwal dan absensi sebagai hal yang sama. Jadwal adalah rencana, absensi adalah hasil tercatat; jika berbeda, tanyakan ke pusat dengan detail jelas.",
            "Jangan menganggap jadual dan kehadiran perkara sama. Jadual ialah rancangan, kehadiran ialah hasil direkod; jika berbeza, tanya pusat dengan butiran jelas.",
          ),
          580,
        )],
        quiz: buildScheduleQuiz(),
      },
      {
        slug: "parent-assignments-reports-and-certificates",
        title: i18n("Bài tập, báo cáo và chứng chỉ", "Assignments, reports, and certificates", "作业、报告与证书", "งาน รายงาน และใบรับรอง", "Tugas, laporan, dan sertifikat", "Tugasan, laporan dan sijil"),
        lessons: [lesson(
          "parent-assignments-reports-and-certificates",
          i18n("Hỗ trợ con học ở nhà và đọc kết quả đúng cách", "Support learning at home and read results correctly", "在家支持学习并正确阅读结果", "ช่วยเรียนที่บ้านและอ่านผลให้ถูกต้อง", "Dukung belajar di rumah dan baca hasil dengan benar", "Sokong belajar di rumah dan baca hasil dengan betul"),
          "https://family.moovpark.com/?screen=assignments",
          i18n(
            "Phụ huynh không cần làm thay bài cho con, nhưng cần biết mở đúng bài, đọc yêu cầu và kiểm tra trạng thái nộp. Báo cáo và chứng chỉ là tài liệu học tập riêng của trẻ, nên cần đọc kỹ và chia sẻ có chọn lọc. Khi hiểu đúng ba phần này, gia đình có thể hỗ trợ con luyện thêm mà không làm rối dữ liệu lớp.",
            "Parents do not need to do homework for the child, but they should open the right assignment, read requirements, and check submission status. Reports and certificates are private learning documents, so they should be read carefully and shared selectively. Understanding these areas helps the family support practice without confusing class records.",
            "家长不需要替孩子完成作业，但应打开正确作业、阅读要求并检查提交状态。报告和证书是孩子的私人学习文件，应仔细阅读并有选择地分享。理解这三部分后，家庭能支持练习，同时不扰乱班级记录。",
            "ผู้ปกครองไม่จำเป็นต้องทำงานแทนบุตร แต่ควรรู้วิธีเปิดงานให้ถูก อ่านคำสั่ง และตรวจสถานะการส่ง รายงานและใบรับรองเป็นเอกสารการเรียนส่วนตัวของเด็ก จึงควรอ่านให้ละเอียดและแชร์อย่างระมัดระวัง เมื่อเข้าใจสามส่วนนี้ ครอบครัวจะช่วยฝึกที่บ้านได้โดยไม่ทำให้ข้อมูลคลาสสับสน",
            "Orang tua tidak perlu mengerjakan tugas anak, tetapi perlu membuka tugas yang tepat, membaca instruksi, dan mengecek status kirim. Laporan dan sertifikat adalah dokumen belajar pribadi anak, jadi perlu dibaca teliti dan dibagikan selektif. Memahami bagian ini membantu keluarga mendukung latihan tanpa mengacaukan data kelas.",
            "Ibu bapa tidak perlu membuat tugasan anak, tetapi perlu membuka tugasan yang tepat, membaca arahan dan menyemak status hantar. Laporan dan sijil ialah dokumen belajar peribadi anak, jadi perlu dibaca teliti dan dikongsi secara terpilih. Memahami bahagian ini membantu keluarga menyokong latihan tanpa mengelirukan data kelas.",
          ),
          i18n(
            "Nhìn tên con, tên bài, hạn nộp, file đã chọn, trạng thái bài nộp, nội dung báo cáo và chứng chỉ được cấp. Với tài liệu riêng tư, chỉ gửi cho người thật sự cần xem.",
            "Check child name, assignment name, due time, selected file, submission status, report content, and issued certificates. Share private documents only with people who truly need them.",
            "检查孩子姓名、作业名称、截止时间、已选文件、提交状态、报告内容和已签发证书。私人文件只发给真正需要查看的人。",
            "ดูชื่อบุตร ชื่องาน กำหนดส่ง ไฟล์ที่เลือก สถานะส่งงาน เนื้อหารายงาน และใบรับรองที่ออกแล้ว เอกสารส่วนตัวควรส่งเฉพาะคนที่จำเป็นต้องดูจริง ๆ",
            "Cek nama anak, nama tugas, batas waktu, file yang dipilih, status kirim, isi laporan, dan sertifikat yang diterbitkan. Dokumen pribadi hanya dikirim ke orang yang benar-benar perlu melihat.",
            "Semak nama anak, nama tugasan, tarikh akhir, fail dipilih, status hantar, kandungan laporan dan sijil yang dikeluarkan. Dokumen peribadi hanya dihantar kepada orang yang benar-benar perlu melihat.",
          ),
          i18n(
            ["Mở danh sách bài tập của đúng con.", "Đọc yêu cầu và hạn nộp trước khi chọn file.", "Gửi một lần rồi chờ trạng thái cập nhật.", "Mở báo cáo để xem nhận xét và điểm cần luyện.", "Mở chứng chỉ được cấp và lưu riêng nếu cần."],
            ["Open the assignment list for the correct child.", "Read requirements and due time before choosing a file.", "Submit once and wait for status update.", "Open reports to read comments and practice needs.", "Open issued certificates and save privately if needed."],
            ["打开正确孩子的作业列表。", "选择文件前阅读要求和截止时间。", "提交一次并等待状态更新。", "打开报告阅读评价和需要练习的地方。", "打开已签发证书，需要时私下保存。"],
            ["เปิดรายการงานของบุตรที่ถูกต้อง", "อ่านคำสั่งและกำหนดส่งก่อนเลือกไฟล์", "ส่งครั้งเดียวแล้วรอสถานะอัปเดต", "เปิดรายงานเพื่ออ่านความเห็นและจุดที่ต้องฝึก", "เปิดใบรับรองที่ออกแล้วและเก็บแบบส่วนตัวหากจำเป็น"],
            ["Buka daftar tugas untuk anak yang tepat.", "Baca instruksi dan batas waktu sebelum memilih file.", "Kirim sekali lalu tunggu status diperbarui.", "Buka laporan untuk membaca komentar dan hal yang perlu dilatih.", "Buka sertifikat yang diterbitkan dan simpan pribadi bila perlu."],
            ["Buka senarai tugasan untuk anak yang tepat.", "Baca arahan dan tarikh akhir sebelum memilih fail.", "Hantar sekali lalu tunggu status dikemas kini.", "Buka laporan untuk membaca komen dan perkara perlu dilatih.", "Buka sijil yang dikeluarkan dan simpan secara peribadi jika perlu."],
          ),
          i18n(
            "Đừng đăng báo cáo, chứng chỉ hoặc bài làm của trẻ lên nơi công khai. Những tài liệu này có tên, lớp và kết quả học tập nên cần được xem như dữ liệu riêng tư.",
            "Do not post a child's reports, certificates, or homework publicly. These documents contain names, classes, and learning results, so they should be treated as private data.",
            "不要公开发布孩子的报告、证书或作业。这些文件包含姓名、班级和学习结果，应被视为私人资料。",
            "อย่าโพสต์รายงาน ใบรับรอง หรืองานของเด็กในที่สาธารณะ เอกสารเหล่านี้มีชื่อ คลาส และผลการเรียน จึงควรถูกมองเป็นข้อมูลส่วนตัว",
            "Jangan mengunggah laporan, sertifikat, atau tugas anak ke tempat publik. Dokumen ini berisi nama, kelas, dan hasil belajar sehingga perlu dianggap sebagai data pribadi.",
            "Jangan memuat naik laporan, sijil atau tugasan anak ke tempat awam. Dokumen ini ada nama, kelas dan hasil belajar, jadi perlu dianggap sebagai data peribadi.",
          ),
          600,
        )],
        quiz: buildLearningQuiz(),
      },
      {
        slug: "parent-moovpass-wallet-and-reviews",
        title: i18n("MoovPass, Ví và đánh giá", "MoovPass, Wallet, and reviews", "MoovPass、钱包与评价", "MoovPass กระเป๋า และรีวิว", "MoovPass, Wallet, dan ulasan", "MoovPass, Wallet dan ulasan"),
        lessons: [lesson(
          "parent-moovpass-wallet-and-reviews",
          i18n("Xem thẻ, kiểm ví và gửi phản hồi có căn cứ", "Check cards, review Wallet, and send evidence-based feedback", "查看卡片、核对钱包并发送有依据反馈", "ดูบัตร ตรวจ Wallet และส่งความคิดเห็นที่มีหลักฐาน", "Cek kartu, lihat Wallet, dan kirim ulasan berdasar bukti", "Semak kad, lihat Wallet dan hantar ulasan berdasarkan bukti"),
          "https://family.moovpark.com/?screen=wallet",
          i18n(
            "MoovPass và Ví liên quan trực tiếp đến việc ra vào, số dư và giao dịch của gia đình. Phụ huynh nên kiểm đúng tên con, trạng thái thẻ và hạn dùng trước khi đưa mã QR để quét. Với Ví, hãy phân biệt rõ thông tin đang hiển thị với một giao dịch đã hoàn tất. Nếu đã thanh toán nhưng chưa thấy cập nhật, gửi chứng từ qua kênh riêng để trung tâm đối chiếu.",
            "MoovPass and Wallet relate to access, balance, and family transactions. Parents should check the child name, card status, and expiry before showing a QR for scanning. In Wallet, distinguish displayed information from a completed transaction. If payment was made but not updated, send proof through a private channel for checking.",
            "MoovPass 和钱包关系到进出、余额和家庭交易。家长在出示 QR 前，应确认孩子姓名、卡片状态和有效期。在钱包中，要区分当前显示信息和已完成交易。如果已经付款但未更新，应通过私密渠道发送凭证给中心核对。",
            "MoovPass และ Wallet เกี่ยวกับการเข้าออก ยอดเงิน และธุรกรรมของครอบครัว ผู้ปกครองควรตรวจชื่อบุตร สถานะบัตร และวันหมดอายุก่อนแสดง QR ให้สแกน ใน Wallet ให้แยกข้อมูลที่แสดงออกจากธุรกรรมที่เสร็จแล้ว หากจ่ายแล้วแต่ยังไม่อัปเดต ให้ส่งหลักฐานผ่านช่องทางส่วนตัวให้ศูนย์ตรวจ",
            "MoovPass dan Wallet terkait akses, saldo, dan transaksi keluarga. Orang tua perlu cek nama anak, status kartu, dan masa berlaku sebelum menampilkan QR untuk dipindai. Di Wallet, bedakan informasi tampilan dari transaksi yang selesai. Jika sudah bayar tetapi belum diperbarui, kirim bukti lewat kanal pribadi untuk dicek pusat.",
            "MoovPass dan Wallet berkaitan akses, baki dan transaksi keluarga. Ibu bapa perlu semak nama anak, status kad dan tempoh sah sebelum memaparkan QR untuk diimbas. Dalam Wallet, bezakan maklumat paparan daripada transaksi selesai. Jika sudah bayar tetapi belum dikemas kini, hantar bukti melalui saluran peribadi untuk disemak pusat.",
          ),
          i18n(
            "Nhìn số dư, giao dịch, tên con trên thẻ, hạn dùng, trạng thái thẻ, QR và nội dung đánh giá sau buổi học. Chứng từ thanh toán không nên gửi vào nhóm đông người.",
            "Check balance, transactions, child name on the card, expiry, card status, QR, and review content after class. Payment proof should not be sent to large groups.",
            "查看余额、交易、卡片上的孩子姓名、有效期、卡片状态、QR 和课后评价内容。付款凭证不应发到大群。",
            "ดูยอดคงเหลือ ธุรกรรม ชื่อบุตรบนบัตร วันหมดอายุ สถานะบัตร QR และเนื้อหารีวิวหลังเรียน หลักฐานการชำระเงินไม่ควรส่งเข้ากลุ่มใหญ่",
            "Lihat saldo, transaksi, nama anak pada kartu, masa berlaku, status kartu, QR, dan isi ulasan setelah kelas. Bukti pembayaran tidak boleh dikirim ke grup besar.",
            "Lihat baki, transaksi, nama anak pada kad, tempoh sah, status kad, QR dan kandungan ulasan selepas kelas. Bukti bayaran tidak patut dihantar ke kumpulan besar.",
          ),
          i18n(
            ["Mở Ví của tài khoản gia đình.", "Kiểm số dư và giao dịch gần đây.", "Vào danh sách thẻ để chọn đúng MoovPass của con.", "Kiểm trạng thái và hạn dùng trước khi hiện QR.", "Khi gửi đánh giá, viết đúng buổi học và trải nghiệm thật."],
            ["Open the family Wallet.", "Check balance and recent transactions.", "Open the card list and choose the correct child's MoovPass.", "Check status and expiry before showing QR.", "When reviewing, write about the correct session and real experience."],
            ["打开家庭钱包。", "检查余额和近期交易。", "进入卡片列表，选择正确孩子的 MoovPass。", "显示 QR 前检查状态和有效期。", "填写评价时，针对正确课次和真实体验。"],
            ["เปิด Wallet ของบัญชีครอบครัว", "ตรวจยอดคงเหลือและธุรกรรมล่าสุด", "เข้ารายการบัตรเพื่อเลือก MoovPass ของบุตรให้ถูก", "ตรวจสถานะและวันหมดอายุก่อนแสดง QR", "เมื่อเขียนรีวิว ให้เขียนถึงคาบที่ถูกและประสบการณ์จริง"],
            ["Buka Wallet akun keluarga.", "Cek saldo dan transaksi terbaru.", "Buka daftar kartu dan pilih MoovPass anak yang tepat.", "Cek status dan masa berlaku sebelum menampilkan QR.", "Saat memberi ulasan, tulis sesi yang tepat dan pengalaman nyata."],
            ["Buka Wallet akaun keluarga.", "Semak baki dan transaksi terkini.", "Buka senarai kad dan pilih MoovPass anak yang tepat.", "Semak status dan tempoh sah sebelum memaparkan QR.", "Semasa memberi ulasan, tulis sesi yang tepat dan pengalaman sebenar."],
          ),
          i18n(
            "Đừng xem mọi nút tắt trong khu Ví là giao dịch đã hoạt động. Chỉ tin vào quy trình có màn hình xác nhận rõ, trạng thái rõ và thông tin giao dịch rõ.",
            "Do not treat every Wallet shortcut as an active transaction. Trust only flows with a clear confirmation screen, clear status, and clear transaction details.",
            "不要把钱包里的每个快捷按钮都当成已生效交易。只有出现清楚确认页面、状态和交易详情的流程才可作为依据。",
            "อย่ามองทุกปุ่มลัดใน Wallet ว่าเป็นธุรกรรมที่ทำงานแล้ว ให้เชื่อเฉพาะขั้นตอนที่มีหน้ายืนยัน สถานะ และรายละเอียดธุรกรรมชัดเจน",
            "Jangan menganggap semua pintasan Wallet sebagai transaksi aktif. Percayai hanya alur dengan layar konfirmasi, status, dan detail transaksi yang jelas.",
            "Jangan menganggap semua pintasan Wallet sebagai transaksi aktif. Percayai hanya aliran dengan skrin pengesahan, status dan butiran transaksi yang jelas.",
          ),
          550,
        )],
        quiz: buildWalletQuiz(),
      },
      {
        slug: "parent-messages-calls-and-live",
        title: i18n("Tin nhắn, gọi thoại, họp lớp và Live", "Messages, calls, class meetings, and Live", "消息、通话、班级会议和 Live", "ข้อความ การโทร ประชุมคลาส และ Live", "Pesan, panggilan, rapat kelas, dan Live", "Mesej, panggilan, mesyuarat kelas dan Live"),
        lessons: [lesson(
          "parent-messages-calls-and-live",
          i18n("Chọn đúng kênh khi cần trao đổi với trung tâm", "Choose the right channel when communicating with the center", "与中心沟通时选择正确渠道", "เลือกช่องทางให้ถูกเมื่อต้องสื่อสารกับศูนย์", "Pilih kanal tepat saat berkomunikasi dengan pusat", "Pilih saluran tepat semasa berkomunikasi dengan pusat"),
          "https://family.moovpark.com/?screen=chat",
          i18n(
            "Tin nhắn trong app có nhiều mục đích: nhận thông báo từ nhà trường, trao đổi trong nhóm lớp hoặc nói riêng với giáo viên. Chọn đúng kênh giúp câu hỏi đi tới đúng người và bảo vệ thông tin của trẻ. Họp lớp và Live cũng vậy: trước khi tham gia, hãy nhìn đúng tên phòng, đúng buổi và đúng tài khoản gia đình.",
            "Messages in the app have different purposes: school notices, class group discussion, or private teacher conversation. Choosing the right channel sends questions to the right person and protects child information. Meetings and Live are similar: before joining, check the room, session, and family account.",
            "应用里的消息有不同用途：学校通知、班级群讨论或与教师私聊。选择正确渠道能让问题到达正确人员，并保护孩子信息。会议和 Live 也一样：加入前确认房间、课次和家庭账号。",
            "ข้อความในแอปมีหลายจุดประสงค์: ประกาศจากโรงเรียน คุยในกลุ่มคลาส หรือคุยส่วนตัวกับครู การเลือกช่องทางถูกช่วยให้คำถามถึงคนที่ถูกและปกป้องข้อมูลเด็ก การประชุมและ Live ก็เช่นกัน ก่อนเข้าร่วมให้ตรวจชื่อห้อง คาบ และบัญชีครอบครัวให้ถูก",
            "Pesan di aplikasi punya beberapa tujuan: pemberitahuan sekolah, diskusi grup kelas, atau percakapan pribadi dengan guru. Memilih kanal tepat membuat pertanyaan sampai ke orang tepat dan melindungi data anak. Rapat dan Live juga sama: sebelum ikut, cek ruang, sesi, dan akun keluarga.",
            "Mesej dalam aplikasi ada beberapa tujuan: notis sekolah, perbincangan kumpulan kelas atau perbualan peribadi dengan guru. Memilih saluran tepat membuat soalan sampai kepada orang tepat dan melindungi data anak. Mesyuarat dan Live juga sama: sebelum ikut, semak bilik, sesi dan akaun keluarga.",
          ),
          i18n(
            "Nhìn loại hội thoại, người nhận, tên lớp, nội dung cần gửi, thời gian họp và phòng Live. Thông tin riêng của một học viên nên ở hội thoại riêng, không ở nhóm đông người.",
            "Check conversation type, recipient, class name, message content, meeting time, and Live room. Private information about one student belongs in a private conversation, not a large group.",
            "查看对话类型、收件人、班级名称、消息内容、会议时间和 Live 房间。单个学生的私人信息应放在私聊里，不应发到大群。",
            "ดูประเภทแชต ผู้รับ ชื่อคลาส เนื้อหาที่จะส่ง เวลาประชุม และห้อง Live ข้อมูลส่วนตัวของนักเรียนหนึ่งคนควรอยู่ในแชตส่วนตัว ไม่ใช่กลุ่มใหญ่",
            "Cek jenis percakapan, penerima, nama kelas, isi pesan, waktu rapat, dan ruang Live. Informasi pribadi satu siswa sebaiknya di percakapan pribadi, bukan grup besar.",
            "Semak jenis perbualan, penerima, nama kelas, kandungan mesej, masa mesyuarat dan bilik Live. Maklumat peribadi satu pelajar patut dalam perbualan peribadi, bukan kumpulan besar.",
          ),
          i18n(
            ["Mở Tin nhắn và chọn đúng kênh.", "Nếu là việc riêng của một con, chọn hội thoại riêng.", "Nếu là thông báo chung, đọc trong nhóm lớp hoặc kênh nhà trường.", "Muốn gọi thoại, bắt đầu từ hội thoại riêng đúng người.", "Trước khi vào họp hoặc Live, kiểm đúng tên phòng và thời gian."],
            ["Open Messages and choose the right channel.", "For one child's private matter, choose a private conversation.", "For general notices, read the class group or school channel.", "For a voice call, start from the correct private conversation.", "Before joining a meeting or Live, check room name and time."],
            ["打开消息并选择正确渠道。", "如是一名孩子的私人事项，选择私聊。", "如是一般通知，查看班级群或学校渠道。", "如要语音通话，从正确私聊开始。", "参加会议或 Live 前，确认房间名称和时间。"],
            ["เปิดข้อความและเลือกช่องทางให้ถูก", "ถ้าเป็นเรื่องส่วนตัวของบุตรหนึ่งคน ให้เลือกแชตส่วนตัว", "ถ้าเป็นประกาศทั่วไป ให้อ่านในกลุ่มคลาสหรือช่องทางโรงเรียน", "ถ้าต้องการโทร ให้เริ่มจากแชตส่วนตัวกับคนที่ถูก", "ก่อนเข้าประชุมหรือ Live ให้ตรวจชื่อห้องและเวลา"],
            ["Buka Pesan dan pilih kanal yang tepat.", "Untuk urusan pribadi satu anak, pilih percakapan pribadi.", "Untuk pengumuman umum, baca grup kelas atau kanal sekolah.", "Untuk panggilan suara, mulai dari percakapan pribadi yang tepat.", "Sebelum ikut rapat atau Live, cek nama ruang dan waktu."],
            ["Buka Mesej dan pilih saluran yang tepat.", "Untuk urusan peribadi satu anak, pilih perbualan peribadi.", "Untuk pengumuman umum, baca kumpulan kelas atau saluran sekolah.", "Untuk panggilan suara, mula daripada perbualan peribadi yang tepat.", "Sebelum ikut mesyuarat atau Live, semak nama bilik dan masa."],
          ),
          i18n(
            "Đừng đưa chứng từ, tình trạng học riêng hoặc thông tin nhạy cảm của con vào nhóm lớp. Nhóm lớp phù hợp với thông tin chung, còn chuyện riêng cần gửi riêng.",
            "Do not put receipts, private learning status, or sensitive child information into the class group. Class groups are for general information; private matters should be private.",
            "不要把凭证、个人学习情况或孩子敏感资料发到班级群。班级群适合一般信息，私人事项应私下发送。",
            "อย่าส่งหลักฐาน สถานะการเรียนส่วนตัว หรือข้อมูลละเอียดอ่อนของบุตรในกลุ่มคลาส กลุ่มคลาสเหมาะกับข้อมูลทั่วไป ส่วนเรื่องส่วนตัวควรส่งแยก",
            "Jangan memasukkan bukti pembayaran, kondisi belajar pribadi, atau data sensitif anak ke grup kelas. Grup kelas untuk informasi umum; urusan pribadi perlu dikirim pribadi.",
            "Jangan memasukkan bukti bayaran, keadaan belajar peribadi atau data sensitif anak ke kumpulan kelas. Kumpulan kelas untuk maklumat umum; urusan peribadi perlu dihantar peribadi.",
          ),
          590,
        )],
        quiz: buildCommunicationQuiz(),
      },
      {
        slug: "parent-notifications-assistant-and-security",
        title: i18n("Thông báo, trợ lý AI và an toàn tài khoản", "Notifications, AI assistant, and account safety", "通知、AI 助手与账号安全", "ประกาศ ผู้ช่วย AI และความปลอดภัยบัญชี", "Pemberitahuan, asisten AI, dan keamanan akun", "Notis, pembantu AI dan keselamatan akaun"),
        lessons: [lesson(
          "parent-notifications-assistant-and-security",
          i18n("Đọc thông báo và dùng trợ lý AI có kiểm chứng", "Read notices and use the AI assistant with verification", "阅读通知并核对 AI 助手建议", "อ่านประกาศและใช้ผู้ช่วย AI โดยตรวจสอบซ้ำ", "Baca pemberitahuan dan gunakan asisten AI dengan verifikasi", "Baca notis dan gunakan pembantu AI dengan pengesahan"),
          "https://family.moovpark.com/?screen=home&panel=notifications",
          i18n(
            "Thông báo giúp gia đình không bỏ lỡ lịch học, yêu cầu từ trung tâm hoặc cập nhật quan trọng. Trợ lý AI có thể giúp giải thích cách dùng app hoặc gợi ý nên mở màn hình nào, nhưng không thay thế xác nhận chính thức của trung tâm. Với thông tin ảnh hưởng tới học phí, điểm danh, lịch hoặc hồ sơ của trẻ, phụ huynh nên kiểm lại trên màn hình gốc hoặc hỏi trung tâm.",
            "Notifications help families avoid missing schedules, center requests, or important updates. The AI assistant can explain app usage or suggest a screen, but it does not replace official center confirmation. For information that affects fees, attendance, schedule, or child records, parents should verify on the source screen or ask the center.",
            "通知帮助家庭不错过课表、中心请求或重要更新。AI 助手可以解释应用用法或建议打开哪个页面，但不能替代中心的正式确认。涉及费用、考勤、课表或孩子档案的信息，应在原页面核对或询问中心。",
            "ประกาศช่วยให้ครอบครัวไม่พลาดตาราง คำขอจากศูนย์ หรือข้อมูลสำคัญ ผู้ช่วย AI ช่วยอธิบายวิธีใช้แอปหรือแนะนำหน้าที่ควรเปิดได้ แต่ไม่แทนการยืนยันอย่างเป็นทางการจากศูนย์ ข้อมูลที่มีผลต่อค่าเรียน การเข้าเรียน ตาราง หรือประวัติเด็ก ควรตรวจในหน้าต้นทางหรือถามศูนย์",
            "Pemberitahuan membantu keluarga tidak melewatkan jadwal, permintaan pusat, atau pembaruan penting. Asisten AI dapat menjelaskan cara memakai aplikasi atau menyarankan layar, tetapi tidak menggantikan konfirmasi resmi pusat. Untuk informasi yang memengaruhi biaya, absensi, jadwal, atau data anak, orang tua perlu cek layar sumber atau bertanya ke pusat.",
            "Notis membantu keluarga tidak terlepas jadual, permintaan pusat atau kemas kini penting. Pembantu AI boleh menerangkan cara menggunakan aplikasi atau mencadangkan skrin, tetapi tidak menggantikan pengesahan rasmi pusat. Untuk maklumat yang mempengaruhi yuran, kehadiran, jadual atau data anak, ibu bapa perlu semak skrin asal atau tanya pusat.",
          ),
          i18n(
            "Nhìn badge thông báo, nội dung từng tin, thời hạn cần xử lý, câu hỏi gửi cho AI và dữ liệu đang nhập. Không nhập mật khẩu, mã xác thực, số thẻ hoặc thông tin nhạy cảm của trẻ vào trợ lý AI.",
            "Check notification badge, each notice, deadlines, the question sent to AI, and data being entered. Do not enter passwords, verification codes, card numbers, or sensitive child information into the AI assistant.",
            "查看通知标记、每条通知、处理期限、发送给 AI 的问题和正在输入的数据。不要把密码、验证码、卡号或孩子敏感信息输入 AI 助手。",
            "ดูสัญลักษณ์ประกาศ เนื้อหาแต่ละรายการ กำหนดเวลาที่ต้องทำ คำถามที่จะส่งให้ AI และข้อมูลที่กำลังกรอก อย่ากรอกรหัสผ่าน รหัสยืนยัน เลขบัตร หรือข้อมูลละเอียดอ่อนของเด็กในผู้ช่วย AI",
            "Cek tanda pemberitahuan, isi tiap notifikasi, tenggat, pertanyaan untuk AI, dan data yang dimasukkan. Jangan memasukkan kata sandi, kode verifikasi, nomor kartu, atau data sensitif anak ke asisten AI.",
            "Semak tanda notis, kandungan setiap notis, tarikh akhir, soalan untuk AI dan data yang dimasukkan. Jangan memasukkan kata laluan, kod pengesahan, nombor kad atau data sensitif anak kepada pembantu AI.",
          ),
          i18n(
            ["Mở thông báo mới thay vì chỉ nhìn số badge.", "Đọc từng tin có việc cần xử lý.", "Chỉ đánh dấu đã đọc sau khi đã rà xong.", "Dùng AI để hỏi cách dùng app bằng thông tin chung.", "Với dữ liệu quan trọng, kiểm lại nguồn chính thức trước khi quyết định."],
            ["Open new notices instead of only viewing the badge count.", "Read each item that needs action.", "Mark read only after reviewing.", "Use AI for general app questions.", "For important data, verify the official source before deciding."],
            ["打开新通知，不只看数字标记。", "阅读每条需要处理的内容。", "全部查看后再标记已读。", "用一般信息向 AI 询问应用用法。", "重要数据在决定前先核对官方来源。"],
            ["เปิดประกาศใหม่ ไม่ใช่ดูแค่จำนวน badge", "อ่านข้อความแต่ละรายการที่ต้องจัดการ", "ทำเครื่องหมายว่าอ่านแล้วหลังตรวจครบ", "ใช้ AI ถามวิธีใช้แอปด้วยข้อมูลทั่วไป", "ข้อมูลสำคัญต้องตรวจแหล่งทางการก่อนตัดสินใจ"],
            ["Buka pemberitahuan baru, bukan hanya melihat jumlah badge.", "Baca tiap item yang perlu tindakan.", "Tandai sudah dibaca hanya setelah meninjau.", "Gunakan AI untuk pertanyaan umum tentang aplikasi.", "Untuk data penting, verifikasi sumber resmi sebelum memutuskan."],
            ["Buka notis baru, bukan hanya melihat jumlah badge.", "Baca setiap item yang perlu tindakan.", "Tanda sudah dibaca hanya selepas menyemak.", "Gunakan AI untuk soalan umum tentang aplikasi.", "Untuk data penting, sahkan sumber rasmi sebelum membuat keputusan."],
          ),
          i18n(
            "Đừng để AI hoặc thông báo thay bạn ra quyết định nhạy cảm. AI hỗ trợ giải thích, còn dữ liệu chính thức vẫn nằm ở màn hình gốc và phản hồi của trung tâm.",
            "Do not let AI or notifications make sensitive decisions for you. AI helps explain; official data remains on the source screen and in center responses.",
            "不要让 AI 或通知替你做敏感决定。AI 用来辅助解释，正式资料仍以原页面和中心回复为准。",
            "อย่าให้ AI หรือประกาศตัดสินใจเรื่องละเอียดอ่อนแทนคุณ AI ช่วยอธิบาย ส่วนข้อมูลทางการยังอยู่ที่หน้าต้นทางและคำตอบจากศูนย์",
            "Jangan biarkan AI atau notifikasi mengambil keputusan sensitif untuk Anda. AI membantu menjelaskan; data resmi tetap di layar sumber dan respons pusat.",
            "Jangan biarkan AI atau notis membuat keputusan sensitif untuk anda. AI membantu menerangkan; data rasmi tetap pada skrin asal dan respons pusat.",
          ),
          570,
        )],
        quiz: buildSafetyQuiz(),
      },
    ],
  };
}
