const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

const i18n = (vi, en, zh, th, id, ms) => ({ vi, en, zh, th, id, ms });

const practiceLabel = i18n(
  "Mở màn hình thực hành",
  "Open practice screen",
  "打开练习页面",
  "เปิดหน้าฝึกปฏิบัติ",
  "Buka layar praktik",
  "Buka skrin latihan",
);

const focusHeading = i18n(
  "Thông tin cần kiểm tra",
  "What to check",
  "需要核对的信息",
  "ข้อมูลที่ต้องตรวจ",
  "Informasi yang perlu diperiksa",
  "Maklumat yang perlu disemak",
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

const explain = {
  hiring: i18n(
    "Câu đúng là câu giúp HR tuyển người rõ ràng: tin tuyển dụng dễ hiểu, hồ sơ ứng viên được cập nhật và quyết định tuyển có căn cứ.",
    "The correct answer helps HR hire clearly: job posts are understandable, candidate records stay updated, and hiring decisions have evidence.",
    "正确答案会帮助 HR 清楚招聘：招聘信息易懂，候选人资料及时更新，录用决定有依据。",
    "คำตอบที่ถูกช่วยให้ HR รับคนอย่างชัดเจน: ประกาศงานเข้าใจง่าย ข้อมูลผู้สมัครอัปเดต และการรับเข้ามีหลักฐาน",
    "Jawaban benar membantu HR merekrut dengan jelas: lowongan mudah dipahami, data kandidat diperbarui, dan keputusan hiring punya dasar.",
    "Jawapan betul membantu HR merekrut dengan jelas: iklan kerja mudah difahami, data calon dikemas kini dan keputusan hiring ada asas.",
  ),
  scope: i18n(
    "Câu đúng là câu giữ HR làm đúng phạm vi: tuyển dụng và hồ sơ nhân sự, không làm thay học vụ, sales, kế toán hoặc bảng lương.",
    "The correct answer keeps HR in the right scope: recruitment and staff records, not academic, sales, accounting, or payroll work.",
    "正确答案会让 HR 保持正确范围：招聘和员工资料，而不是学务、销售、会计或工资工作。",
    "คำตอบที่ถูกทำให้ HR อยู่ในขอบเขตที่ถูก: งานสรรหาและข้อมูลพนักงาน ไม่ใช่งานวิชาการ sales บัญชี หรือ payroll",
    "Jawaban benar menjaga HR pada cakupan yang tepat: rekrutmen dan data staf, bukan akademik, sales, akuntansi, atau payroll.",
    "Jawapan betul menjaga HR pada skop yang tepat: rekrutmen dan data staf, bukan akademik, sales, akaun atau payroll.",
  ),
  staff: i18n(
    "Câu đúng là câu giúp hồ sơ nhân sự sạch: thông tin liên hệ, vai trò, trạng thái làm việc và ghi chú phải đủ để người khác đọc tiếp.",
    "The correct answer keeps staff records clean: contact details, role, working status, and notes must be clear enough for another person to continue.",
    "正确答案会让员工资料保持清楚：联系方式、角色、在职状态和备注都要足够完整，方便他人接手。",
    "คำตอบที่ถูกทำให้ข้อมูลพนักงานเรียบร้อย: ข้อมูลติดต่อ บทบาท สถานะทำงาน และหมายเหตุต้องชัดพอให้คนอื่นทำต่อได้",
    "Jawaban benar menjaga data staf rapi: kontak, role, status kerja, dan catatan harus cukup jelas untuk dilanjutkan orang lain.",
    "Jawapan betul menjaga data staf kemas: kontak, role, status kerja dan nota mesti cukup jelas untuk disambung orang lain.",
  ),
};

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

function lesson(slug, title, practicePath, intro, focus, flow, avoid, durationSec = 150) {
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

function buildJobPostQuiz() {
  return {
    questions: [
      question(
        i18n("Tin tuyển dụng tốt cần rõ nhất điều gì?", "What should a good job post make clearest?", "一条好的招聘信息最需要说清什么？", "ประกาศงานที่ดีควรชัดเรื่องใดที่สุด?", "Apa yang paling perlu jelas dalam lowongan kerja?", "Apa yang paling perlu jelas dalam iklan kerja?"),
        i18n("Vị trí, nơi làm, ca làm, yêu cầu và quyền lợi", "Role, workplace, shift, requirements, and benefits", "岗位、工作地点、班次、要求和福利", "ตำแหน่ง สถานที่ทำงาน กะงาน เงื่อนไข และสวัสดิการ", "Posisi, lokasi kerja, shift, syarat, dan benefit", "Jawatan, lokasi kerja, syif, syarat dan faedah"),
        i18n("Mật khẩu quản trị", "Admin password", "管理员密码", "รหัสผ่านผู้ดูแล", "Kata sandi admin", "Kata laluan admin"),
        i18n("Số tiền học phí", "Tuition amount", "学费金额", "ยอดค่าเรียน", "Nominal biaya belajar", "Jumlah yuran"),
        i18n("Mục tiêu sales", "Sales target", "销售目标", "เป้าหมาย sales", "Target sales", "Sasaran sales"),
        explain.hiring,
      ),
      question(
        i18n("Trước khi đăng tin, HR nên kiểm điều gì?", "Before publishing, what should HR check?", "发布前 HR 应核对什么？", "ก่อนเผยแพร่ HR ควรตรวจอะไร?", "Sebelum publish, apa yang perlu HR cek?", "Sebelum publish, apa yang perlu HR semak?"),
        i18n("Nội dung đã đủ rõ để ứng viên tự đánh giá phù hợp", "The content is clear enough for candidates to judge fit", "内容足够清楚，候选人能自行判断是否合适", "เนื้อหาชัดพอให้ผู้สมัครประเมินตัวเองได้", "Isi cukup jelas agar kandidat menilai kecocokan", "Isi cukup jelas supaya calon menilai kesesuaian"),
        i18n("Tin càng ngắn càng tốt dù thiếu thông tin", "The shorter the post, even if details are missing", "越短越好，即使缺信息", "ยิ่งสั้นยิ่งดีแม้ข้อมูลขาด", "Semakin pendek meski kurang data", "Semakin pendek walau kurang maklumat"),
        i18n("Đăng nhiều tin trùng nhau", "Post many duplicates", "发布很多重复信息", "ลงประกาศซ้ำหลายอัน", "Memasang banyak lowongan duplikat", "Memasang banyak iklan duplikat"),
        i18n("Chỉ cần có tiêu đề", "Only the title is needed", "只需要标题", "มีแค่หัวข้อก็พอ", "Cukup judul saja", "Cukup tajuk sahaja"),
        explain.hiring,
      ),
      question(
        i18n("Nếu không đăng thêm tin được vì giới hạn gói, HR nên làm gì?", "If plan limits prevent another post, what should HR do?", "如果套餐限制导致不能再发布，HR 应怎么做？", "ถ้าแพ็กเกจจำกัดจนลงประกาศเพิ่มไม่ได้ HR ควรทำอย่างไร?", "Jika batas paket membuat lowongan baru tidak bisa dipasang, apa yang HR lakukan?", "Jika had pakej membuat iklan baru tidak boleh dipasang, apa yang HR lakukan?"),
        i18n("Ghi rõ nhu cầu tuyển và báo chủ trung tâm xem lại gói", "Record the hiring need and ask the owner to review the plan", "记录招聘需求，并请中心负责人检查套餐", "บันทึกความต้องการรับคนและแจ้งเจ้าของศูนย์ตรวจแพ็กเกจ", "Catat kebutuhan rekrutmen dan minta pemilik pusat meninjau paket", "Catat keperluan rekrutmen dan minta pemilik pusat menyemak pakej"),
        i18n("Tạo tin trùng để lách giới hạn", "Create duplicate posts to bypass the limit", "创建重复信息绕过限制", "สร้างประกาศซ้ำเพื่อเลี่ยงข้อจำกัด", "Membuat lowongan duplikat untuk mengakali batas", "Mencipta iklan duplikat untuk elak had"),
        i18n("Đưa ứng viên sang bảng lương", "Move candidates to payroll", "把候选人移到工资表", "ย้ายผู้สมัครไป payroll", "Memindahkan kandidat ke payroll", "Memindahkan calon ke payroll"),
        i18n("Xóa hồ sơ ứng viên cũ", "Delete old candidates", "删除旧候选人", "ลบผู้สมัครเก่า", "Menghapus kandidat lama", "Memadam calon lama"),
        explain.scope,
      ),
      question(
        i18n("Kênh Talent dùng để làm gì?", "What is the Talent channel for?", "Talent 渠道用来做什么？", "ช่องทาง Talent ใช้ทำอะไร?", "Untuk apa kanal Talent digunakan?", "Untuk apa saluran Talent digunakan?"),
        i18n("Hiển thị tin tuyển dụng công khai cho ứng viên", "Show public job posts to candidates", "向候选人展示公开招聘信息", "แสดงประกาศงานสาธารณะให้ผู้สมัครเห็น", "Menampilkan lowongan publik ke kandidat", "Memaparkan iklan kerja awam kepada calon"),
        i18n("Xác nhận học phí", "Confirm tuition payment", "确认学费", "ยืนยันค่าเรียน", "Mengonfirmasi biaya belajar", "Mengesahkan yuran"),
        i18n("Duyệt hóa đơn VAT", "Approve VAT invoices", "审批 VAT 发票", "อนุมัติใบแจ้งหนี้ VAT", "Menyetujui invoice VAT", "Meluluskan invois VAT"),
        i18n("Điểm danh lớp học", "Take class attendance", "课堂点名", "เช็กชื่อคลาส", "Mengabsen kelas", "Mengambil kehadiran kelas"),
        explain.hiring,
      ),
      question(
        i18n("Nếu nhiều ứng viên không phù hợp, HR nên ưu tiên xử lý gì?", "If many candidates are not suitable, what should HR prioritize?", "如果很多候选人不合适，HR 应优先处理什么？", "ถ้าผู้สมัครจำนวนมากไม่เหมาะ HR ควรทำอะไรก่อน?", "Jika banyak kandidat tidak cocok, apa yang HR prioritaskan?", "Jika ramai calon tidak sesuai, apa yang HR utamakan?"),
        i18n("Sửa lại mô tả tuyển dụng cho rõ hơn", "Improve the job description", "把招聘说明改得更清楚", "ปรับคำอธิบายงานให้ชัดขึ้น", "Memperbaiki deskripsi lowongan", "Memperbaiki deskripsi iklan kerja"),
        i18n("Loại hết mà không xem lý do", "Reject everyone without reviewing why", "不看原因全部拒绝", "ปฏิเสธทั้งหมดโดยไม่ดูเหตุผล", "Menolak semua tanpa melihat alasan", "Menolak semua tanpa melihat sebab"),
        i18n("Đổi thành tin bán hàng", "Turn it into a sales post", "改成销售信息", "เปลี่ยนเป็นประกาศขาย", "Mengubah jadi posting sales", "Mengubah jadi posting sales"),
        i18n("Bỏ qua kênh tuyển dụng", "Ignore the hiring channel", "忽略招聘渠道", "ละเลยช่องทางรับสมัคร", "Mengabaikan kanal rekrutmen", "Mengabaikan saluran rekrutmen"),
        explain.hiring,
      ),
      question(
        i18n("HR không nên dùng ngôn ngữ nào khi tuyển dụng?", "Which wording should HR avoid in hiring?", "HR 招聘时应避免哪种说法？", "HR ควรหลีกเลี่ยงคำแบบใดในการรับสมัคร?", "Bahasa seperti apa yang perlu HR hindari saat rekrutmen?", "Bahasa seperti apa yang perlu HR elakkan semasa rekrutmen?"),
        i18n("Mô tả nội bộ khó hiểu với ứng viên", "Internal wording candidates cannot understand", "候选人看不懂的内部说法", "คำภายในที่ผู้สมัครไม่เข้าใจ", "Istilah internal yang tidak dipahami kandidat", "Istilah dalaman yang calon tidak faham"),
        i18n("Mô tả ca làm", "Shift description", "班次说明", "คำอธิบายกะงาน", "Deskripsi shift", "Deskripsi syif"),
        i18n("Mô tả quyền lợi", "Benefit description", "福利说明", "คำอธิบายสวัสดิการ", "Deskripsi benefit", "Deskripsi faedah"),
        i18n("Yêu cầu công việc", "Job requirements", "工作要求", "เงื่อนไขงาน", "Syarat pekerjaan", "Syarat kerja"),
        explain.hiring,
      ),
    ],
  };
}

function buildCandidateQuiz() {
  return {
    questions: [
      question(
        i18n("Hồ sơ ứng viên cần thể hiện điều gì?", "What should a candidate record show?", "候选人资料应体现什么？", "ข้อมูลผู้สมัครควรแสดงอะไร?", "Apa yang perlu terlihat pada data kandidat?", "Apa yang perlu terlihat pada data calon?"),
        i18n("Ứng viên là ai, ứng tuyển vị trí nào, đang ở bước nào và cần quyết định gì", "Who they are, which role they applied for, current step, and next decision", "候选人是谁、申请哪个岗位、当前步骤和下一步决定", "ผู้สมัครคือใคร สมัครตำแหน่งใด อยู่ขั้นไหน และต้องตัดสินใจอะไร", "Siapa kandidat, posisi yang dilamar, tahap saat ini, dan keputusan berikutnya", "Siapa calon, jawatan dipohon, tahap semasa dan keputusan seterusnya"),
        i18n("Số dư ví MoovPass", "MoovPass wallet balance", "MoovPass 钱包余额", "ยอดกระเป๋า MoovPass", "Saldo dompet MoovPass", "Baki dompet MoovPass"),
        i18n("Điểm danh của lớp", "Class attendance", "课堂考勤", "การเช็กชื่อคลาส", "Absensi kelas", "Kehadiran kelas"),
        i18n("Doanh thu tháng", "Monthly revenue", "月收入", "รายได้รายเดือน", "Pendapatan bulanan", "Pendapatan bulanan"),
        explain.hiring,
      ),
      question(
        i18n("Sau mỗi lần liên hệ ứng viên, HR nên làm gì?", "After each candidate contact, what should HR do?", "每次联系候选人后，HR 应做什么？", "หลังติดต่อผู้สมัครแต่ละครั้ง HR ควรทำอะไร?", "Setelah setiap kontak kandidat, apa yang HR lakukan?", "Selepas setiap kontak calon, apa yang HR lakukan?"),
        i18n("Cập nhật bước hiện tại và ghi chú để người khác hiểu tiếp", "Update the current step and add notes others can follow", "更新当前步骤，并写下他人能接着看的备注", "อัปเดตขั้นตอนปัจจุบันและจดหมายเหตุให้คนอื่นอ่านต่อได้", "Perbarui tahap saat ini dan catatan yang bisa dipahami orang lain", "Kemas kini tahap semasa dan nota yang boleh difahami orang lain"),
        i18n("Đổi sang đã nhận ngay", "Mark hired immediately", "马上标记已录用", "เปลี่ยนเป็นรับแล้วทันที", "Menandai diterima langsung", "Menanda diterima terus"),
        i18n("Xóa hồ sơ nếu chưa trả lời", "Delete if no reply", "没回复就删除", "ลบถ้ายังไม่ตอบ", "Menghapus jika belum membalas", "Memadam jika belum balas"),
        i18n("Chuyển qua hóa đơn", "Move to invoices", "移到发票", "ย้ายไปใบแจ้งหนี้", "Memindahkan ke invoice", "Memindahkan ke invois"),
        explain.hiring,
      ),
      question(
        i18n("Khi đặt lịch phỏng vấn, thông tin nào cần rõ?", "When scheduling an interview, what must be clear?", "安排面试时，什么信息必须清楚？", "เมื่อนัดสัมภาษณ์ ข้อมูลใดต้องชัด?", "Saat menjadwalkan wawancara, informasi apa yang harus jelas?", "Semasa menjadualkan temu duga, maklumat apa mesti jelas?"),
        i18n("Thời gian, thời lượng, người tham gia và ghi chú cần chuẩn bị", "Time, duration, participants, and preparation notes", "时间、时长、参与人员和准备备注", "เวลา ระยะเวลา ผู้เข้าร่วม และหมายเหตุเตรียมตัว", "Waktu, durasi, peserta, dan catatan persiapan", "Masa, tempoh, peserta dan nota persediaan"),
        i18n("Thông tin VAT", "VAT details", "VAT 信息", "ข้อมูล VAT", "Detail VAT", "Butiran VAT"),
        i18n("Giá gói cước", "Plan price", "套餐价格", "ราคาแพ็กเกจ", "Harga paket", "Harga pakej"),
        i18n("Mật khẩu ứng viên", "Candidate password", "候选人密码", "รหัสผ่านผู้สมัคร", "Kata sandi kandidat", "Kata laluan calon"),
        explain.hiring,
      ),
      question(
        i18n("Khi nào mới nên tuyển ứng viên thành nhân sự?", "When should a candidate be hired into staff?", "什么时候才应把候选人录用为员工？", "เมื่อใดควรรับผู้สมัครเป็นพนักงาน?", "Kapan kandidat sebaiknya di-hire menjadi staf?", "Bila calon patut di-hire menjadi staf?"),
        i18n("Khi đã có quyết định nhận rõ ràng và thông tin hồ sơ đủ", "When the hiring decision is clear and profile details are complete", "录用决定明确且资料完整时", "เมื่อมีการตัดสินใจรับชัดเจนและข้อมูลครบ", "Saat keputusan diterima jelas dan data profil lengkap", "Apabila keputusan diterima jelas dan data profil lengkap"),
        i18n("Ngay khi ứng viên gửi CV", "As soon as the candidate sends a CV", "候选人刚发简历时", "ทันทีที่ผู้สมัครส่ง CV", "Begitu kandidat mengirim CV", "Sebaik calon menghantar CV"),
        i18n("Khi chưa phỏng vấn", "Before interviewing", "还没面试时", "ก่อนสัมภาษณ์", "Sebelum wawancara", "Sebelum temu duga"),
        i18n("Khi cần tăng số lượng nhân sự cho đẹp", "When staff count needs to look higher", "为了让人数好看时", "เมื่อต้องการให้จำนวนพนักงานดูเยอะ", "Saat jumlah staf ingin terlihat banyak", "Apabila jumlah staf mahu kelihatan ramai"),
        explain.hiring,
      ),
      question(
        i18n("Nếu vị trí không cần tài khoản hệ thống, HR nên hiểu thế nào?", "If a role needs no system account, how should HR understand it?", "如果岗位不需要系统账号，HR 应如何理解？", "ถ้าตำแหน่งไม่ต้องใช้บัญชีระบบ HR ควรเข้าใจอย่างไร?", "Jika posisi tidak membutuhkan akun sistem, bagaimana HR memahaminya?", "Jika jawatan tidak memerlukan akaun sistem, bagaimana HR memahaminya?"),
        i18n("Có thể ghi nhận tuyển mà không tạo tài khoản đăng nhập", "Hiring can be recorded without creating a login account", "可以记录录用，但不创建登录账号", "บันทึกการรับได้โดยไม่ต้องสร้างบัญชีเข้าใช้", "Hiring bisa dicatat tanpa membuat akun login", "Hiring boleh dicatat tanpa mencipta akaun login"),
        i18n("Bắt buộc tạo tài khoản kế toán", "Must create an accountant account", "必须创建会计账号", "ต้องสร้างบัญชีบัญชี", "Wajib membuat akun akuntan", "Wajib mencipta akaun akauntan"),
        i18n("Chuyển sang học viên", "Turn into a student", "转成学生", "เปลี่ยนเป็นนักเรียน", "Mengubah menjadi siswa", "Menukar menjadi pelajar"),
        i18n("Xóa tin tuyển dụng", "Delete the job post", "删除招聘信息", "ลบประกาศงาน", "Menghapus lowongan", "Memadam iklan kerja"),
        explain.scope,
      ),
      question(
        i18n("HR có nên chọn vai trò kế toán khi tuyển ứng viên không?", "Should HR choose the accountant role when hiring candidates?", "HR 招聘时应选择会计角色吗？", "HR ควรเลือกบทบาทบัญชีตอนรับผู้สมัครไหม?", "Apakah HR sebaiknya memilih role akuntan saat hiring?", "Adakah HR patut memilih role akauntan semasa hiring?"),
        i18n("Không, vai trò nhạy cảm cần đúng người có quyền xử lý", "No, sensitive roles must be handled by the proper authorized person", "不应该，敏感角色应由有权限的人处理", "ไม่ควร บทบาทละเอียดอ่อนต้องให้ผู้มีสิทธิ์ที่ถูกต้องจัดการ", "Tidak, role sensitif harus ditangani orang berwenang", "Tidak, role sensitif mesti diurus orang yang diberi kuasa"),
        i18n("Có, cứ chọn nếu ứng viên giỏi", "Yes, choose it if the candidate is good", "可以，只要候选人优秀", "ควร ถ้าผู้สมัครเก่ง", "Ya, pilih jika kandidat bagus", "Ya, pilih jika calon bagus"),
        i18n("Có, để thay bảng lương", "Yes, to replace payroll", "可以，用来替代工资表", "ควรเพื่อแทน payroll", "Ya, untuk mengganti payroll", "Ya, untuk mengganti payroll"),
        i18n("Có, nếu thiếu giáo viên", "Yes, if teachers are short", "可以，如果缺老师", "ควรถ้าขาดครู", "Ya, jika kekurangan guru", "Ya, jika kekurangan guru"),
        explain.scope,
      ),
    ],
  };
}

function buildStaffQuiz() {
  return {
    questions: [
      question(
        i18n("Trang Nhân sự dùng để quản lý gì?", "What is the Staff page used to manage?", "员工页面用来管理什么？", "หน้าพนักงานใช้จัดการอะไร?", "Halaman Staff dipakai untuk mengelola apa?", "Halaman Staff digunakan untuk mengurus apa?"),
        i18n("Hồ sơ người làm việc trong trung tâm", "Records of people working at the center", "中心工作人员资料", "ข้อมูลคนที่ทำงานในศูนย์", "Data orang yang bekerja di pusat", "Data orang yang bekerja di pusat"),
        i18n("Hóa đơn học phí", "Tuition invoices", "学费发票", "ใบแจ้งหนี้ค่าเรียน", "Invoice biaya belajar", "Invois yuran"),
        i18n("Lịch học của học viên", "Student class schedule", "学生课表", "ตารางเรียนนักเรียน", "Jadwal kelas siswa", "Jadual kelas pelajar"),
        i18n("Tin nhắn sales", "Sales messages", "销售消息", "ข้อความ sales", "Pesan sales", "Mesej sales"),
        explain.staff,
      ),
      question(
        i18n("Hồ sơ nhân sự sạch cần có gì?", "What should a clean staff record include?", "清楚的员工资料应包含什么？", "ข้อมูลพนักงานที่เรียบร้อยควรมีอะไร?", "Data staf yang rapi perlu berisi apa?", "Data staf yang kemas perlu ada apa?"),
        i18n("Tên, liên hệ, vai trò, trạng thái làm việc và ghi chú cần thiết", "Name, contact, role, working status, and needed notes", "姓名、联系方式、角色、在职状态和必要备注", "ชื่อ ติดต่อ บทบาท สถานะทำงาน และหมายเหตุที่จำเป็น", "Nama, kontak, role, status kerja, dan catatan penting", "Nama, kontak, role, status kerja dan nota penting"),
        i18n("Chỉ cần biệt danh", "Only a nickname", "只需要昵称", "มีแค่ชื่อเล่นก็พอ", "Cukup nama panggilan", "Cukup nama panggilan"),
        i18n("Số tiền VAT", "VAT amount", "VAT 金额", "ยอด VAT", "Nominal VAT", "Jumlah VAT"),
        i18n("Mục tiêu tuyển sinh", "Admissions target", "招生目标", "เป้าหมายรับสมัคร", "Target penerimaan", "Sasaran kemasukan"),
        explain.staff,
      ),
      question(
        i18n("Khi nhân sự đổi số điện thoại, HR nên làm gì?", "When staff change phone number, what should HR do?", "员工更换电话号码时，HR 应做什么？", "เมื่อพนักงานเปลี่ยนเบอร์โทร HR ควรทำอะไร?", "Saat staf mengganti nomor telepon, apa yang HR lakukan?", "Apabila staf menukar nombor telefon, apa yang HR lakukan?"),
        i18n("Cập nhật hồ sơ để các bộ phận liên hệ đúng", "Update the record so teams can contact correctly", "更新资料，方便各部门正确联系", "อัปเดตข้อมูลเพื่อให้ทีมต่าง ๆ ติดต่อถูก", "Memperbarui data agar tim bisa menghubungi dengan benar", "Mengemas kini data supaya pasukan boleh menghubungi dengan betul"),
        i18n("Bỏ qua nếu vẫn đi làm", "Ignore it if they still work", "只要还上班就忽略", "ละเลยถ้ายังมาทำงาน", "Mengabaikan jika masih bekerja", "Abaikan jika masih bekerja"),
        i18n("Tạo hồ sơ trùng", "Create a duplicate record", "创建重复资料", "สร้างข้อมูลซ้ำ", "Membuat data duplikat", "Mencipta data duplikat"),
        i18n("Chuyển người đó sang ứng viên mới", "Move them back to a new candidate", "转回新候选人", "ย้ายกลับเป็นผู้สมัครใหม่", "Memindahkan kembali ke kandidat baru", "Memindahkan semula kepada calon baru"),
        explain.staff,
      ),
      question(
        i18n("Khi nhân sự nghỉ việc, HR nên ưu tiên gì?", "When staff leave, what should HR prioritize?", "员工离职时，HR 应优先做什么？", "เมื่อพนักงานลาออก HR ควรให้ความสำคัญกับอะไร?", "Saat staf berhenti, apa prioritas HR?", "Apabila staf berhenti, apa keutamaan HR?"),
        i18n("Cập nhật trạng thái và ghi chú bàn giao rõ ràng", "Update status and record clear handover notes", "更新状态，并记录清楚交接备注", "อัปเดตสถานะและจดหมายเหตุส่งมอบให้ชัด", "Memperbarui status dan mencatat handover jelas", "Mengemas kini status dan mencatat serahan jelas"),
        i18n("Xóa ngay để mất lịch sử", "Delete immediately and lose history", "马上删除导致历史丢失", "ลบทันทีจนประวัติหาย", "Menghapus langsung hingga riwayat hilang", "Memadam terus hingga sejarah hilang"),
        i18n("Chuyển qua hóa đơn", "Move to invoices", "移到发票", "ย้ายไปใบแจ้งหนี้", "Memindahkan ke invoice", "Memindahkan ke invois"),
        i18n("Đánh dấu đã trả lương thay kế toán", "Mark salary paid for accounting", "代替会计标记工资已付", "ทำเครื่องหมายจ่ายเงินเดือนแทนบัญชี", "Menandai gaji dibayar menggantikan akuntan", "Menanda gaji dibayar menggantikan akauntan"),
        explain.staff,
      ),
      question(
        i18n("HR nên tránh thao tác nào trên Staff?", "What should HR avoid on Staff records?", "HR 在员工资料中应避免什么操作？", "HR ควรหลีกเลี่ยงการทำอะไรในข้อมูลพนักงาน?", "Apa yang perlu HR hindari pada data Staff?", "Apa yang perlu HR elakkan pada data Staff?"),
        i18n("Sửa vai trò hoặc trạng thái khi chưa có quyết định rõ", "Changing role or status without a clear decision", "没有明确决定就修改角色或状态", "แก้บทบาทหรือสถานะโดยยังไม่มีการตัดสินใจชัด", "Mengubah role atau status tanpa keputusan jelas", "Mengubah role atau status tanpa keputusan jelas"),
        i18n("Tìm kiếm nhân sự theo tên", "Search staff by name", "按姓名搜索员工", "ค้นหาพนักงานตามชื่อ", "Mencari staf berdasarkan nama", "Mencari staf mengikut nama"),
        i18n("Cập nhật thông tin liên hệ đúng", "Update correct contact details", "更新正确联系方式", "อัปเดตข้อมูลติดต่อที่ถูก", "Memperbarui kontak yang benar", "Mengemas kini kontak yang betul"),
        i18n("Ghi chú bàn giao", "Write handover notes", "写交接备注", "เขียนหมายเหตุส่งมอบ", "Menulis catatan handover", "Menulis nota serahan"),
        explain.staff,
      ),
      question(
        i18n("HR không phụ trách phần nào trong khóa này?", "Which area is outside HR scope in this course?", "本课程中哪一块不属于 HR 范围？", "ส่วนใดอยู่นอกขอบเขต HR ในคอร์สนี้?", "Area mana di luar cakupan HR dalam kursus ini?", "Bahagian mana di luar skop HR dalam kursus ini?"),
        i18n("Xác nhận học phí, hóa đơn và bảng lương", "Tuition confirmation, invoices, and payroll", "学费确认、发票和工资表", "ยืนยันค่าเรียน ใบแจ้งหนี้ และ payroll", "Konfirmasi biaya belajar, invoice, dan payroll", "Pengesahan yuran, invois dan payroll"),
        i18n("Hồ sơ ứng viên", "Candidate records", "候选人资料", "ข้อมูลผู้สมัคร", "Data kandidat", "Data calon"),
        i18n("Lịch phỏng vấn", "Interview schedule", "面试日程", "ตารางสัมภาษณ์", "Jadwal wawancara", "Jadual temu duga"),
        i18n("Thông tin nhân sự", "Staff information", "员工信息", "ข้อมูลพนักงาน", "Informasi staf", "Maklumat staf"),
        explain.scope,
      ),
    ],
  };
}

export function applyHrFriendlyCorrections(course) {
  course.title = i18n(
    "HR tuyển dụng và quản lý nhân sự dễ hiểu",
    "HR recruitment and staff management made simple",
    "HR 招聘与员工管理简明课程",
    "คู่มือ HR สำหรับสรรหาและจัดการพนักงานแบบเข้าใจง่าย",
    "Panduan HR untuk rekrutmen dan manajemen staf yang mudah",
    "Panduan HR untuk rekrutmen dan pengurusan staf yang mudah",
  );
  course.summary = i18n(
    "Học cách đăng tin tuyển dụng, theo dõi ứng viên, đặt lịch phỏng vấn, tuyển đúng người và giữ hồ sơ nhân sự rõ ràng.",
    "Learn how to publish job posts, follow candidates, schedule interviews, hire correctly, and keep staff records clear.",
    "学习如何发布招聘信息、跟进候选人、安排面试、正确录用，并保持员工资料清楚。",
    "เรียนรู้การลงประกาศงาน ติดตามผู้สมัคร นัดสัมภาษณ์ รับคนให้ถูก และเก็บข้อมูลพนักงานให้ชัด",
    "Pelajari cara memasang lowongan, mengikuti kandidat, menjadwalkan wawancara, hiring dengan benar, dan menjaga data staf jelas.",
    "Pelajari cara memasang iklan kerja, mengikuti calon, menjadualkan temu duga, hiring dengan betul dan menjaga data staf jelas.",
  );
  course.description = i18n(
    "Khóa này dành cho nhân sự của trung tâm. Nội dung dùng ngôn ngữ đời thường: tin tuyển dụng là lời mời ứng viên, hồ sơ ứng viên là nơi ghi lại từng bước trao đổi, phỏng vấn là lịch hẹn cần chuẩn bị, tuyển là quyết định nhận người vào làm, còn Staff là danh sách người đang hoặc từng làm việc với trung tâm. HR tập trung tuyển dụng và hồ sơ nhân sự, không làm thay phần học viên, lớp học, sales, hóa đơn hoặc bảng lương.",
    "This course is for center HR staff. It uses plain language: a job post invites candidates, a candidate record stores each contact step, an interview is a meeting to prepare, hiring is the decision to bring someone into work, and Staff is the list of people working or formerly working with the center. HR focuses on recruitment and staff records, not students, classes, sales, invoices, or payroll.",
    "本课程面向中心 HR，使用日常语言说明：招聘信息是给候选人的邀请，候选人资料记录每一步沟通，面试是需要准备的约定，录用是让人加入工作的决定，Staff 是中心现任或曾任人员名单。HR 重点负责招聘和员工资料，不代替处理学生、班级、销售、发票或工资。",
    "คอร์สนี้สำหรับ HR ของศูนย์ ใช้ภาษาทั่วไป: ประกาศงานคือคำเชิญผู้สมัคร ข้อมูลผู้สมัครคือที่บันทึกทุกขั้นตอนการติดต่อ การสัมภาษณ์คือนัดหมายที่ต้องเตรียม การรับเข้าทำงานคือการตัดสินใจรับคน และ Staff คือรายชื่อคนที่ทำงานหรือเคยทำงานกับศูนย์ HR เน้นสรรหาและข้อมูลพนักงาน ไม่ทำแทนเรื่องนักเรียน คลาส sales ใบแจ้งหนี้ หรือ payroll",
    "Kursus ini untuk staf HR pusat. Bahasanya sederhana: lowongan adalah undangan untuk kandidat, data kandidat menyimpan setiap langkah kontak, wawancara adalah janji temu yang perlu disiapkan, hiring adalah keputusan menerima orang bekerja, dan Staff adalah daftar orang yang bekerja atau pernah bekerja dengan pusat. HR fokus pada rekrutmen dan data staf, bukan siswa, kelas, sales, invoice, atau payroll.",
    "Kursus ini untuk staf HR pusat. Bahasanya mudah: iklan kerja ialah undangan untuk calon, data calon menyimpan setiap langkah kontak, temu duga ialah janji temu yang perlu disediakan, hiring ialah keputusan menerima orang bekerja dan Staff ialah senarai orang yang bekerja atau pernah bekerja dengan pusat. HR fokus pada rekrutmen dan data staf, bukan pelajar, kelas, sales, invois atau payroll.",
  );

  course.chapters = [
    {
      slug: "hr-job-posts-and-channels",
      title: i18n("Đăng tin tuyển dụng rõ ràng", "Publish clear job posts", "发布清楚的招聘信息", "ลงประกาศงานให้ชัดเจน", "Memasang lowongan kerja yang jelas", "Memasang iklan kerja yang jelas"),
      lessons: [
        lesson(
          "hr-job-posts-and-channels",
          i18n("Tin tuyển dụng là lời mời ứng viên", "A job post invites candidates", "招聘信息是给候选人的邀请", "ประกาศงานคือคำเชิญผู้สมัคร", "Lowongan adalah undangan untuk kandidat", "Iklan kerja ialah undangan untuk calon"),
          "/admin/recruitment",
          i18n(
            "Một tin tuyển dụng tốt giúp ứng viên tự trả lời câu hỏi: công việc này có phù hợp với mình không. Vì vậy HR không cần viết theo kiểu nội bộ khó hiểu; hãy viết như đang nói với người ngoài trung tâm. Ứng viên cần biết vị trí, địa điểm, ca làm, yêu cầu, quyền lợi, hạn ứng tuyển và cách nộp hồ sơ. Khi tin rõ, số hồ sơ sai sẽ giảm và người phỏng vấn đỡ mất thời gian.",
            "A good job post helps candidates answer: is this job right for me? HR should not write in internal wording that outsiders cannot understand. Candidates need to know the role, location, shift, requirements, benefits, deadline, and how to apply. Clear posts reduce poor-fit applications and save interview time.",
            "好的招聘信息能帮助候选人判断：这份工作适合我吗？HR 不应使用外部人员看不懂的内部说法，而应像在对中心外的人说明。候选人需要知道岗位、地点、班次、要求、福利、截止时间和申请方式。信息清楚时，不合适的简历会减少，面试时间也会更有效。",
            "ประกาศงานที่ดีช่วยให้ผู้สมัครตอบตัวเองได้ว่างานนี้เหมาะกับเขาหรือไม่ HR ไม่ควรใช้คำภายในที่คนนอกศูนย์ไม่เข้าใจ แต่ควรเขียนเหมือนกำลังอธิบายให้คนนอกฟัง ผู้สมัครต้องรู้ตำแหน่ง สถานที่ กะงาน เงื่อนไข สวัสดิการ วันปิดรับ และวิธีสมัคร เมื่อประกาศชัด ใบสมัครที่ไม่ตรงจะลดลงและผู้สัมภาษณ์ประหยัดเวลา",
            "Lowongan yang baik membantu kandidat menjawab: apakah pekerjaan ini cocok untuk saya? HR tidak perlu memakai istilah internal yang sulit dipahami orang luar. Kandidat perlu tahu posisi, lokasi, shift, syarat, benefit, batas waktu, dan cara melamar. Saat lowongan jelas, lamaran yang tidak cocok berkurang dan waktu wawancara lebih hemat.",
            "Iklan kerja yang baik membantu calon menjawab: adakah kerja ini sesuai untuk saya? HR tidak perlu memakai istilah dalaman yang sukar difahami orang luar. Calon perlu tahu jawatan, lokasi, syif, syarat, faedah, tarikh tutup dan cara memohon. Apabila iklan jelas, permohonan tidak sesuai berkurang dan masa temu duga lebih jimat.",
          ),
          i18n(
            "Kiểm tiêu đề, mô tả, địa điểm, ca làm, loại hợp đồng, mức lương hoặc quyền lợi, yêu cầu chính, hạn ứng tuyển và trạng thái đăng. Nếu hệ thống báo giới hạn gói, ghi nhận nhu cầu để chủ trung tâm xử lý.",
            "Check title, description, location, shift, contract type, salary or benefits, key requirements, deadline, and publishing status. If the system shows a plan limit, record the need for the center owner.",
            "核对标题、说明、地点、班次、合同类型、薪资或福利、主要要求、截止时间和发布状态。如果系统提示套餐限制，记录需求并交给中心负责人处理。",
            "ตรวจหัวข้อ คำอธิบาย สถานที่ กะงาน ประเภทสัญญา เงินเดือนหรือสวัสดิการ เงื่อนไขหลัก วันปิดรับ และสถานะเผยแพร่ หากระบบแจ้งข้อจำกัดแพ็กเกจ ให้บันทึกความต้องการเพื่อให้เจ้าของศูนย์จัดการ",
            "Cek judul, deskripsi, lokasi, shift, jenis kontrak, gaji atau benefit, syarat utama, deadline, dan status publish. Jika sistem menampilkan batas paket, catat kebutuhan untuk pemilik pusat.",
            "Semak tajuk, deskripsi, lokasi, syif, jenis kontrak, gaji atau faedah, syarat utama, tarikh tutup dan status publish. Jika sistem memaparkan had pakej, catat keperluan untuk pemilik pusat.",
          ),
          i18n(
            ["Mở trang Tuyển dụng.", "Tạo hoặc sửa tin tuyển dụng.", "Viết mô tả bằng ngôn ngữ ứng viên hiểu được.", "Kiểm lại thông tin quan trọng trước khi đăng.", "Sau khi đăng, theo dõi chất lượng hồ sơ và sửa tin nếu nhiều ứng viên không phù hợp."],
            ["Open Recruitment.", "Create or edit the job post.", "Write the description in wording candidates understand.", "Review important details before publishing.", "After publishing, watch candidate quality and improve the post if many candidates are not suitable."],
            ["打开招聘页面。", "创建或编辑招聘信息。", "用候选人能理解的语言写说明。", "发布前核对重要信息。", "发布后观察候选人质量，如果很多人不合适，就改进招聘信息。"],
            ["เปิดหน้ารับสมัคร", "สร้างหรือแก้ประกาศงาน", "เขียนคำอธิบายด้วยภาษาที่ผู้สมัครเข้าใจ", "ตรวจข้อมูลสำคัญก่อนเผยแพร่", "หลังเผยแพร่ ให้ดูคุณภาพผู้สมัคร และปรับประกาศถ้าผู้สมัครจำนวนมากไม่เหมาะ"],
            ["Buka Recruitment.", "Buat atau edit lowongan.", "Tulis deskripsi dengan bahasa yang kandidat pahami.", "Cek ulang detail penting sebelum publish.", "Setelah publish, pantau kualitas kandidat dan perbaiki lowongan jika banyak yang tidak cocok."],
            ["Buka Recruitment.", "Cipta atau edit iklan kerja.", "Tulis deskripsi dengan bahasa yang calon faham.", "Semak semula butiran penting sebelum publish.", "Selepas publish, pantau kualiti calon dan baiki iklan jika ramai tidak sesuai."],
          ),
          i18n(
            "Đừng tạo nhiều tin trùng nhau để né giới hạn hoặc làm tin nổi hơn. Cách đó làm dữ liệu tuyển dụng rối và khiến ứng viên không biết đâu là tin đúng.",
            "Do not create duplicate posts to bypass limits or make a post look more visible. That makes hiring data messy and leaves candidates unsure which post is correct.",
            "不要为了绕过限制或提高曝光而创建重复招聘信息。这样会让招聘数据混乱，也会让候选人不知道哪条才正确。",
            "อย่าสร้างประกาศซ้ำเพื่อเลี่ยงข้อจำกัดหรือทำให้ประกาศดูเด่นขึ้น วิธีนี้ทำให้ข้อมูลรับสมัครยุ่งและผู้สมัครไม่รู้ว่าประกาศไหนถูกต้อง",
            "Jangan membuat lowongan duplikat untuk melewati batas atau membuat lowongan terlihat lebih menonjol. Itu membuat data rekrutmen berantakan dan kandidat bingung mana yang benar.",
            "Jangan mencipta iklan duplikat untuk melepasi had atau membuat iklan lebih menonjol. Itu membuat data rekrutmen berselerak dan calon keliru mana yang betul.",
          ),
          360,
        ),
      ],
      quiz: buildJobPostQuiz(),
    },
    {
      slug: "hr-candidates-interviews-and-handoff",
      title: i18n("Theo dõi ứng viên, phỏng vấn và tuyển", "Follow candidates, interview, and hire", "跟进候选人、面试与录用", "ติดตามผู้สมัคร สัมภาษณ์ และรับเข้าทำงาน", "Mengikuti kandidat, wawancara, dan hiring", "Mengikuti calon, temu duga dan hiring"),
      lessons: [
        lesson(
          "hr-candidates-interviews-and-handoff",
          i18n("Mỗi ứng viên cần có bước tiếp theo", "Every candidate needs a next step", "每位候选人都需要下一步", "ผู้สมัครทุกคนต้องมีขั้นตอนถัดไป", "Setiap kandidat perlu langkah berikutnya", "Setiap calon perlu langkah seterusnya"),
          "/admin/recruitment",
          i18n(
            "Hồ sơ ứng viên giống một cuốn sổ theo dõi ngắn: người này ứng tuyển vị trí nào, đã liên hệ chưa, có lịch phỏng vấn không, kết quả đang nghiêng về nhận hay từ chối, và ai cần quyết định tiếp. HR làm tốt không phải là kéo thẻ thật nhanh, mà là để mỗi ứng viên có thông tin đủ rõ để người phỏng vấn hoặc quản lý đọc tiếp mà không phải hỏi lại từ đầu.",
            "A candidate record is like a short tracking notebook: which role they applied for, whether they were contacted, whether an interview is scheduled, whether the result is leaning toward hire or reject, and who decides next. Good HR work is not moving cards quickly; it is keeping enough context for interviewers or managers to continue without starting over.",
            "候选人资料就像一本简短的跟进记录：申请什么岗位、是否已联系、是否有面试安排、结果更接近录用还是拒绝，以及下一步由谁决定。好的 HR 工作不是快速移动卡片，而是保留足够背景，让面试官或管理者能接着处理，不必从头再问。",
            "ข้อมูลผู้สมัครเหมือนสมุดติดตามสั้น ๆ ว่าเขาสมัครตำแหน่งใด ติดต่อแล้วหรือยัง มีนัดสัมภาษณ์ไหม ผลเอนเอียงไปทางรับหรือปฏิเสธ และใครต้องตัดสินใจต่อ งาน HR ที่ดีไม่ใช่เลื่อนการ์ดเร็ว แต่คือเก็บบริบทพอให้ผู้สัมภาษณ์หรือผู้จัดการทำต่อได้โดยไม่ต้องถามใหม่ตั้งแต่ต้น",
            "Data kandidat seperti buku catatan singkat: posisi yang dilamar, apakah sudah dihubungi, apakah ada jadwal wawancara, hasilnya condong diterima atau ditolak, dan siapa yang memutuskan berikutnya. Kerja HR yang baik bukan memindahkan kartu cepat, tetapi menjaga konteks agar interviewer atau manajer bisa melanjutkan tanpa bertanya ulang dari awal.",
            "Data calon seperti buku catatan ringkas: jawatan dipohon, sama ada sudah dihubungi, sama ada ada jadual temu duga, keputusan cenderung diterima atau ditolak dan siapa membuat keputusan seterusnya. Kerja HR yang baik bukan memindahkan kad cepat, tetapi menjaga konteks supaya interviewer atau pengurus boleh sambung tanpa bertanya semula dari awal.",
          ),
          i18n(
            "Kiểm tên ứng viên, vị trí ứng tuyển, số liên hệ, bước hiện tại, lịch phỏng vấn, ghi chú và quyết định tiếp theo. Khi tuyển, kiểm đúng vị trí và chỉ tạo tài khoản khi vai trò đó thật sự cần.",
            "Check candidate name, applied role, contact, current step, interview schedule, notes, and next decision. When hiring, verify the role and create an account only when that role truly needs one.",
            "核对候选人姓名、申请岗位、联系方式、当前步骤、面试安排、备注和下一步决定。录用时要确认岗位正确，并且只有该岗位确实需要时才创建账号。",
            "ตรวจชื่อผู้สมัคร ตำแหน่งที่สมัคร เบอร์ติดต่อ ขั้นตอนปัจจุบัน ตารางสัมภาษณ์ หมายเหตุ และการตัดสินใจถัดไป เมื่อรับเข้าทำงาน ให้ตรวจตำแหน่งให้ถูก และสร้างบัญชีเฉพาะเมื่อบทบาทนั้นจำเป็นจริง",
            "Cek nama kandidat, posisi yang dilamar, kontak, tahap saat ini, jadwal wawancara, catatan, dan keputusan berikutnya. Saat hiring, pastikan role benar dan buat akun hanya jika role itu benar-benar perlu.",
            "Semak nama calon, jawatan dipohon, kontak, tahap semasa, jadual temu duga, nota dan keputusan seterusnya. Semasa hiring, pastikan role betul dan cipta akaun hanya jika role itu benar-benar perlu.",
          ),
          i18n(
            ["Mở tin tuyển dụng có ứng viên cần xử lý.", "Đọc từng hồ sơ và ưu tiên người cần phản hồi.", "Đặt lịch phỏng vấn với thời gian, người tham gia và ghi chú rõ.", "Sau phỏng vấn, cập nhật bước và ghi lý do.", "Chỉ tuyển khi quyết định đã rõ và hồ sơ đủ thông tin."],
            ["Open the job post with candidates to process.", "Read each record and prioritize people needing a response.", "Schedule interviews with clear time, participants, and notes.", "After the interview, update the step and record the reason.", "Hire only when the decision is clear and the profile has enough information."],
            ["打开需要处理候选人的招聘信息。", "阅读每份资料，优先处理需要回复的人。", "安排面试时写清时间、参与人员和备注。", "面试后更新步骤并记录原因。", "只有决定明确且资料足够时才录用。"],
            ["เปิดประกาศงานที่มีผู้สมัครต้องจัดการ", "อ่านแต่ละข้อมูลและให้ความสำคัญกับคนที่ต้องตอบกลับ", "นัดสัมภาษณ์โดยระบุเวลา ผู้เข้าร่วม และหมายเหตุให้ชัด", "หลังสัมภาษณ์ อัปเดตขั้นตอนและบันทึกเหตุผล", "รับเข้าทำงานเมื่อการตัดสินใจชัดและข้อมูลครบพอเท่านั้น"],
            ["Buka lowongan yang memiliki kandidat perlu diproses.", "Baca tiap data dan prioritaskan orang yang perlu respons.", "Jadwalkan wawancara dengan waktu, peserta, dan catatan jelas.", "Setelah wawancara, perbarui tahap dan catat alasan.", "Hire hanya saat keputusan jelas dan profil cukup lengkap."],
            ["Buka iklan kerja yang ada calon perlu diproses.", "Baca setiap data dan utamakan orang yang perlu respons.", "Jadualkan temu duga dengan masa, peserta dan nota jelas.", "Selepas temu duga, kemas kini tahap dan catat sebab.", "Hire hanya apabila keputusan jelas dan profil cukup lengkap."],
          ),
          i18n(
            "Đừng xem ứng viên như khách tuyển sinh. Ứng viên cần quy trình tuyển dụng, phỏng vấn và quyết định nhân sự; không dùng cách chăm sóc sales hoặc hóa đơn để xử lý hồ sơ này.",
            "Do not treat candidates like admissions leads. Candidates need a hiring process, interviews, and staff decisions; do not use sales follow-up or invoice habits for these records.",
            "不要把候选人当作招生客户。候选人需要招聘流程、面试和人事决定；不要用销售跟进或发票处理习惯来处理这些资料。",
            "อย่ามองผู้สมัครเหมือนลูกค้ารับสมัครเรียน ผู้สมัครต้องใช้กระบวนการรับคน การสัมภาษณ์ และการตัดสินใจด้านบุคลากร ไม่ใช่วิธีติดตามแบบ sales หรือใบแจ้งหนี้",
            "Jangan memperlakukan kandidat seperti lead penerimaan murid. Kandidat membutuhkan proses rekrutmen, wawancara, dan keputusan staf; jangan memakai kebiasaan sales follow-up atau invoice untuk data ini.",
            "Jangan melayan calon seperti lead kemasukan pelajar. Calon memerlukan proses rekrutmen, temu duga dan keputusan staf; jangan gunakan amalan sales follow-up atau invois untuk data ini.",
          ),
          480,
        ),
      ],
      quiz: buildCandidateQuiz(),
    },
    {
      slug: "hr-staff-management",
      title: i18n("Quản lý hồ sơ nhân sự", "Manage staff records", "管理员工资料", "จัดการข้อมูลพนักงาน", "Mengelola data staf", "Mengurus data staf"),
      lessons: [
        lesson(
          "hr-staff-management",
          i18n("Staff là danh sách người làm việc với trung tâm", "Staff is the center's people list", "Staff 是中心人员名单", "Staff คือรายชื่อคนทำงานกับศูนย์", "Staff adalah daftar orang di pusat", "Staff ialah senarai orang di pusat"),
          "/admin/staff",
          i18n(
            "Sau khi tuyển hoặc khi có thay đổi nhân sự, trang Staff là nơi HR giữ hồ sơ làm việc rõ ràng. Người mới cần hiểu đơn giản: đây không phải bảng lương, không phải danh sách học viên, cũng không phải pipeline bán hàng. Đây là nơi xem ai đang làm việc, vai trò gì, liên hệ thế nào, còn hoạt động hay đã nghỉ, và có ghi chú gì cần bàn giao.",
            "After hiring or when staff details change, Staff is where HR keeps work records clear. New staff should understand simply: this is not payroll, not a student list, and not a sales pipeline. It shows who works with the center, their role, contact, whether they are active or have left, and any handover notes.",
            "录用后或人员信息变化时，Staff 是 HR 保持工作资料清楚的地方。新同事只需简单理解：这里不是工资表，不是学生名单，也不是销售流程。这里显示谁在中心工作、担任什么角色、如何联系、是否仍在职，以及需要交接的备注。",
            "หลังรับคนหรือเมื่อข้อมูลพนักงานเปลี่ยน Staff คือที่ HR เก็บข้อมูลการทำงานให้ชัด พนักงานใหม่ควรเข้าใจง่าย ๆ ว่านี่ไม่ใช่ payroll ไม่ใช่รายชื่อนักเรียน และไม่ใช่กระบวนการ sales หน้านี้บอกว่าใครทำงานกับศูนย์ บทบาทอะไร ติดต่ออย่างไร ยังทำงานอยู่หรือออกแล้ว และมีหมายเหตุส่งมอบอะไร",
            "Setelah hiring atau saat data staf berubah, Staff adalah tempat HR menjaga data kerja tetap jelas. Staf baru cukup memahami: ini bukan payroll, bukan daftar siswa, dan bukan pipeline sales. Di sini terlihat siapa bekerja dengan pusat, role-nya, kontaknya, masih aktif atau sudah keluar, dan catatan handover yang perlu dibaca.",
            "Selepas hiring atau apabila data staf berubah, Staff ialah tempat HR menjaga data kerja tetap jelas. Staf baru cukup faham: ini bukan payroll, bukan senarai pelajar dan bukan pipeline sales. Di sini terlihat siapa bekerja dengan pusat, role, kontak, masih aktif atau sudah keluar dan nota serahan yang perlu dibaca.",
          ),
          i18n(
            "Kiểm tên, liên hệ, vai trò, trạng thái làm việc, chi nhánh nếu có và ghi chú bàn giao. Khi đổi trạng thái hoặc vai trò, cần có quyết định rõ để không ảnh hưởng quyền làm việc của người khác.",
            "Check name, contact, role, working status, branch if any, and handover notes. When changing status or role, there must be a clear decision so another person's access is not affected by mistake.",
            "核对姓名、联系方式、角色、在职状态、分支信息和交接备注。修改状态或角色时必须有明确决定，避免误影响他人的工作权限。",
            "ตรวจชื่อ ติดต่อ บทบาท สถานะทำงาน สาขาถ้ามี และหมายเหตุส่งมอบ เมื่อเปลี่ยนสถานะหรือบทบาท ต้องมีการตัดสินใจชัด เพื่อไม่กระทบสิทธิ์ทำงานของคนอื่นผิดพลาด",
            "Cek nama, kontak, role, status kerja, cabang jika ada, dan catatan handover. Saat mengubah status atau role, harus ada keputusan jelas agar akses kerja orang lain tidak terganggu karena salah.",
            "Semak nama, kontak, role, status kerja, cawangan jika ada dan nota serahan. Semasa mengubah status atau role, mesti ada keputusan jelas supaya akses kerja orang lain tidak terganggu kerana silap.",
          ),
          i18n(
            ["Mở trang Staff.", "Tìm đúng người bằng tên hoặc thông tin liên hệ.", "Cập nhật thông tin thay đổi có căn cứ.", "Khi nhân sự nghỉ hoặc đổi vai trò, ghi chú lý do và ngày hiệu lực.", "Sau khi sửa, kiểm lại để tránh tạo hồ sơ trùng."],
            ["Open Staff.", "Find the right person by name or contact.", "Update changed information with evidence.", "When someone leaves or changes role, note the reason and effective date.", "After editing, review to avoid duplicate records."],
            ["打开 Staff 页面。", "用姓名或联系方式找到正确人员。", "根据依据更新变更信息。", "人员离职或换角色时，记录原因和生效日期。", "修改后再检查，避免产生重复资料。"],
            ["เปิดหน้า Staff", "ค้นหาคนให้ถูกด้วยชื่อหรือข้อมูลติดต่อ", "อัปเดตข้อมูลที่เปลี่ยนโดยมีหลักฐาน", "เมื่อพนักงานออกหรือเปลี่ยนบทบาท ให้จดเหตุผลและวันที่มีผล", "หลังแก้ไข ตรวจอีกครั้งเพื่อหลีกเลี่ยงข้อมูลซ้ำ"],
            ["Buka Staff.", "Cari orang yang tepat dengan nama atau kontak.", "Perbarui informasi yang berubah dengan dasar jelas.", "Saat staf keluar atau berganti role, catat alasan dan tanggal berlaku.", "Setelah edit, cek ulang agar tidak membuat data duplikat."],
            ["Buka Staff.", "Cari orang yang tepat dengan nama atau kontak.", "Kemas kini maklumat berubah dengan asas jelas.", "Apabila staf keluar atau menukar role, catat sebab dan tarikh berkuat kuasa.", "Selepas edit, semak semula supaya tidak mencipta data duplikat."],
          ),
          i18n(
            "Đừng sửa vai trò, trạng thái hoặc thông tin liên hệ theo trí nhớ. Hồ sơ nhân sự ảnh hưởng tới cách các bộ phận phối hợp, nên thay đổi nào cũng cần dựa trên thông tin đã xác nhận.",
            "Do not change role, status, or contact from memory. Staff records affect how teams coordinate, so every change should be based on confirmed information.",
            "不要凭记忆修改角色、状态或联系方式。员工资料会影响各部门协作，因此每次变更都应基于已确认信息。",
            "อย่าแก้บทบาท สถานะ หรือข้อมูลติดต่อจากความจำ ข้อมูลพนักงานมีผลต่อการทำงานร่วมกันของแต่ละทีม ดังนั้นทุกการเปลี่ยนแปลงควรอิงข้อมูลที่ยืนยันแล้ว",
            "Jangan mengubah role, status, atau kontak berdasarkan ingatan. Data staf memengaruhi koordinasi tim, jadi setiap perubahan harus berdasarkan informasi yang sudah dikonfirmasi.",
            "Jangan mengubah role, status atau kontak berdasarkan ingatan. Data staf mempengaruhi koordinasi pasukan, jadi setiap perubahan mesti berdasarkan maklumat yang sudah disahkan.",
          ),
          420,
        ),
      ],
      quiz: buildStaffQuiz(),
    },
  ];

  return course;
}
