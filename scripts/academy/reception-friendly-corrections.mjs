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
  desk: i18n(
    "Câu đúng là câu giúp lễ tân giữ quầy vận hành trơn tru: đọc đúng thông tin, xử lý việc trong phạm vi và chuyển việc ngoài phạm vi cho đúng người.",
    "The correct answer keeps the front desk running smoothly: read the right information, handle in-scope work, and hand off out-of-scope work.",
    "正确答案会让前台运转顺畅：读对信息，处理职责内工作，并把超出范围的事项交给合适人员。",
    "คำตอบที่ถูกช่วยให้เคาน์เตอร์ทำงานราบรื่น: อ่านข้อมูลให้ถูก จัดการงานในขอบเขต และส่งต่องานนอกขอบเขตให้ถูกคน",
    "Jawaban benar membuat front desk berjalan lancar: baca informasi tepat, kerjakan yang sesuai cakupan, dan serahkan yang di luar cakupan.",
    "Jawapan betul membuat kaunter berjalan lancar: baca maklumat tepat, buat kerja dalam skop dan serahkan kerja di luar skop.",
  ),
  student: i18n(
    "Câu đúng là câu giữ hồ sơ học viên sạch: tìm trước khi tạo, nhập đủ thông tin liên hệ và tránh tạo hồ sơ trùng.",
    "The correct answer keeps student records clean: search before creating, enter enough contact details, and avoid duplicates.",
    "正确答案会保持学员资料干净：创建前先搜索，填写足够联系方式，并避免重复资料。",
    "คำตอบที่ถูกทำให้ข้อมูลนักเรียนเรียบร้อย: ค้นหาก่อนสร้าง ใส่ข้อมูลติดต่อให้พอ และหลีกเลี่ยงข้อมูลซ้ำ",
    "Jawaban benar menjaga data siswa rapi: cari sebelum membuat, isi kontak cukup, dan hindari duplikat.",
    "Jawapan betul menjaga data pelajar kemas: cari sebelum mencipta, isi kontak cukup dan elakkan duplikat.",
  ),
  payment: i18n(
    "Câu đúng là câu bảo vệ tiền và chứng từ: chỉ xác nhận khi hồ sơ, số tiền và bằng chứng thanh toán khớp nhau.",
    "The correct answer protects money and evidence: confirm only when the record, amount, and payment proof match.",
    "正确答案会保护收款和凭证：只有记录、金额和付款凭证一致时才确认。",
    "คำตอบที่ถูกปกป้องเงินและหลักฐาน: ยืนยันเฉพาะเมื่อข้อมูล ยอดเงิน และหลักฐานชำระตรงกัน",
    "Jawaban benar melindungi uang dan bukti: konfirmasi hanya saat data, nominal, dan bukti pembayaran cocok.",
    "Jawapan betul melindungi wang dan bukti: sahkan hanya apabila data, jumlah dan bukti bayaran padan.",
  ),
  moovpass: i18n(
    "Câu đúng là câu giúp xử lý MoovPass có căn cứ: kiểm người dùng, gói, hạn dùng và lịch sử quét trước khi kết luận.",
    "The correct answer handles MoovPass with evidence: check user, package, expiry, and scan history before concluding.",
    "正确答案会有依据地处理 MoovPass：先检查使用者、套餐、有效期和扫码历史，再下结论。",
    "คำตอบที่ถูกจัดการ MoovPass อย่างมีหลักฐาน: ตรวจผู้ใช้ แพ็กเกจ วันหมดอายุ และประวัติสแกนก่อนสรุป",
    "Jawaban benar menangani MoovPass dengan bukti: cek pengguna, paket, masa berlaku, dan riwayat pindai sebelum menyimpulkan.",
    "Jawapan betul mengurus MoovPass dengan bukti: semak pengguna, pakej, tempoh sah dan sejarah imbas sebelum membuat kesimpulan.",
  ),
  inbox: i18n(
    "Câu đúng là câu giúp không bỏ sót yêu cầu: đọc nguồn, cập nhật trạng thái và ghi lại bước tiếp theo rõ ràng.",
    "The correct answer prevents missed requests: read the source, update status, and record a clear next step.",
    "正确答案会避免遗漏请求：查看来源，更新状态，并记录清楚下一步。",
    "คำตอบที่ถูกช่วยไม่ให้พลาดคำขอ: อ่านแหล่งที่มา อัปเดตสถานะ และบันทึกขั้นตอนถัดไปให้ชัด",
    "Jawaban benar mencegah permintaan terlewat: baca sumber, perbarui status, dan catat langkah berikutnya.",
    "Jawapan betul mencegah permintaan terlepas: baca sumber, kemas kini status dan catat langkah seterusnya.",
  ),
};

const wrong = {
  payroll: i18n("Bảng lương", "Payroll", "工资表", "payroll", "Payroll", "Payroll"),
  invoices: i18n("Hóa đơn kế toán", "Accounting invoices", "会计发票", "ใบแจ้งหนี้บัญชี", "Invoice akuntansi", "Invois akaun"),
  recruitment: i18n("Tuyển dụng", "Recruitment", "招聘", "รับสมัครงาน", "Rekrutmen", "Rekrutmen"),
  salesTarget: i18n("Mục tiêu sales", "Sales targets", "销售目标", "เป้าหมาย sales", "Target sales", "Sasaran sales"),
  deleteRecord: i18n("Xóa hồ sơ để làm lại", "Delete the record and start over", "删除资料重新做", "ลบข้อมูลแล้วทำใหม่", "Hapus data dan mulai ulang", "Padam data dan mula semula"),
  guess: i18n("Đoán thông tin còn thiếu", "Guess the missing information", "猜测缺失信息", "เดาข้อมูลที่ขาด", "Menebak informasi yang kurang", "Meneka maklumat yang kurang"),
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

const yes = i18n("Có", "Yes", "是", "ใช่", "Ya", "Ya");
const no = i18n("Không", "No", "不是", "ไม่ใช่", "Tidak", "Tidak");

function buildRoleQuiz() {
  return { questions: [
    question(i18n("Đầu ca lễ tân nên kiểm gì trước?", "What should reception check first at shift start?", "前台开班时应先检查什么？", "เริ่มกะพนักงานต้อนรับควรตรวจอะไรก่อน?", "Apa yang perlu dicek resepsionis saat mulai shift?", "Apa yang perlu disemak penyambut tetamu semasa mula syif?"), i18n("Yêu cầu mới, đăng ký chờ xử lý và sự cố cần theo dõi", "New requests, pending registrations, and issues to follow", "新请求、待处理报名和需要跟进的问题", "คำขอใหม่ การสมัครที่รอจัดการ และปัญหาที่ต้องติดตาม", "Permintaan baru, pendaftaran tertunda, dan masalah yang perlu diikuti", "Permintaan baru, pendaftaran tertunda dan isu yang perlu disusuli"), wrong.payroll, wrong.recruitment, wrong.salesTarget, explain.desk),
    question(i18n("Lễ tân có nên tự sửa lịch dạy không?", "Should reception edit teaching schedules?", "前台应自行修改课表吗？", "พนักงานต้อนรับควรแก้ตารางสอนเองไหม?", "Apakah resepsionis boleh mengubah jadwal mengajar sendiri?", "Adakah penyambut tetamu patut mengubah jadual mengajar sendiri?"), i18n("Không, phần này cần chuyển cho học vụ", "No, this should go to academic staff", "不应，这部分应交给学务", "ไม่ควร ควรส่งให้ฝ่ายวิชาการ", "Tidak, bagian ini diserahkan ke akademik", "Tidak, bahagian ini diserahkan kepada akademik"), yes, wrong.guess, wrong.deleteRecord, explain.desk),
    question(i18n("Việc chính của lễ tân là gì?", "What is the main job of reception?", "前台的主要工作是什么？", "งานหลักของพนักงานต้อนรับคืออะไร?", "Apa tugas utama resepsionis?", "Apa tugas utama penyambut tetamu?"), i18n("Đón yêu cầu, cập nhật hồ sơ và chuyển việc đúng người", "Receive requests, update records, and hand work to the right person", "接收请求、更新资料，并把事项交给合适人员", "รับคำขอ อัปเดตข้อมูล และส่งต่องานให้ถูกคน", "Menerima permintaan, memperbarui data, dan menyerahkan kerja ke orang tepat", "Menerima permintaan, mengemas kini data dan menyerahkan kerja kepada orang tepat"), wrong.invoices, wrong.payroll, wrong.recruitment, explain.desk),
    question(i18n("Khi gặp việc ngoài quyền, lễ tân nên làm gì?", "When work is outside scope, what should reception do?", "遇到超出权限的事项时，前台应怎么做？", "เมื่องานอยู่นอกขอบเขต พนักงานต้อนรับควรทำอะไร?", "Saat pekerjaan di luar cakupan, apa yang resepsionis lakukan?", "Apabila kerja di luar skop, apa yang penyambut tetamu lakukan?"), i18n("Ghi rõ thông tin rồi chuyển đúng bộ phận", "Record clear details and hand off to the right team", "记录清楚信息，然后转给正确部门", "บันทึกข้อมูลให้ชัดแล้วส่งต่อทีมที่ถูกต้อง", "Catat detail jelas lalu serahkan ke tim yang tepat", "Catat butiran jelas lalu serahkan kepada pasukan yang tepat"), wrong.guess, wrong.deleteRecord, wrong.salesTarget, explain.desk),
    question(i18n("Thông tin bàn giao nên gồm gì?", "What should a handoff include?", "交接信息应包含什么？", "การส่งต่องานควรมีอะไร?", "Apa yang perlu ada dalam handoff?", "Apa yang perlu ada dalam serahan?"), i18n("Người liên quan, vấn đề, trạng thái hiện tại và việc cần làm tiếp", "Person involved, issue, current status, and next action", "相关人员、问题、当前状态和下一步", "คนที่เกี่ยวข้อง ปัญหา สถานะปัจจุบัน และงานถัดไป", "Orang terkait, masalah, status saat ini, dan langkah berikutnya", "Orang berkaitan, isu, status semasa dan langkah seterusnya"), i18n("Mật khẩu tài khoản", "Account password", "账号密码", "รหัสผ่านบัญชี", "Kata sandi akun", "Kata laluan akaun"), wrong.guess, wrong.deleteRecord, explain.desk),
    question(i18n("Lễ tân có cần hiểu kỹ thuật hệ thống không?", "Does reception need technical system knowledge?", "前台需要懂系统技术吗？", "พนักงานต้อนรับต้องรู้เทคนิคระบบไหม?", "Apakah resepsionis perlu paham teknis sistem?", "Adakah penyambut tetamu perlu faham teknikal sistem?"), i18n("Không, chỉ cần đọc đúng dữ liệu và làm đúng quy trình", "No, they need to read data correctly and follow process", "不需要，只需读对数据并按流程处理", "ไม่ต้อง แค่อ่านข้อมูลถูกและทำตามขั้นตอน", "Tidak, cukup membaca data benar dan mengikuti proses", "Tidak, cukup membaca data betul dan mengikuti proses"), yes, wrong.guess, wrong.deleteRecord, explain.desk),
  ] };
}

function buildStudentQuiz() {
  return { questions: [
    question(i18n("Trước khi tạo hồ sơ học viên mới, cần làm gì?", "Before creating a new student record, what should be done?", "创建新学员资料前应做什么？", "ก่อนสร้างข้อมูลนักเรียนใหม่ควรทำอะไร?", "Sebelum membuat data siswa baru, apa yang perlu dilakukan?", "Sebelum mencipta data pelajar baru, apa yang perlu dibuat?"), i18n("Tìm trước để tránh tạo trùng", "Search first to avoid duplicates", "先搜索，避免重复", "ค้นหาก่อนเพื่อหลีกเลี่ยงข้อมูลซ้ำ", "Cari dulu agar tidak duplikat", "Cari dahulu supaya tidak duplikat"), wrong.deleteRecord, wrong.guess, wrong.payroll, explain.student),
    question(i18n("Hồ sơ học viên nên có thông tin nào?", "What should a student record include?", "学员资料应包含什么？", "ข้อมูลนักเรียนควรมีอะไร?", "Data siswa perlu berisi apa?", "Data pelajar perlu ada apa?"), i18n("Tên học viên, phụ huynh, liên hệ và ghi chú cần thiết", "Student name, parent, contact, and needed notes", "学员姓名、家长、联系方式和必要备注", "ชื่อนักเรียน ผู้ปกครอง ติดต่อ และหมายเหตุจำเป็น", "Nama siswa, orang tua, kontak, dan catatan penting", "Nama pelajar, ibu bapa, kontak dan nota penting"), wrong.salesTarget, wrong.invoices, wrong.recruitment, explain.student),
    question(i18n("Khi phụ huynh báo đổi số điện thoại, lễ tân nên làm gì?", "When a parent changes phone number, what should reception do?", "家长更换电话时，前台应做什么？", "เมื่อผู้ปกครองเปลี่ยนเบอร์โทร พนักงานต้อนรับควรทำอะไร?", "Saat orang tua mengganti nomor telepon, apa yang resepsionis lakukan?", "Apabila ibu bapa menukar nombor telefon, apa yang penyambut tetamu lakukan?"), i18n("Cập nhật đúng hồ sơ để lần sau liên hệ không sai", "Update the right record so future contact is correct", "更新正确资料，避免下次联系错误", "อัปเดตข้อมูลที่ถูกเพื่อให้ติดต่อครั้งหน้าไม่ผิด", "Perbarui data yang tepat agar kontak berikutnya benar", "Kemas kini data yang tepat supaya kontak seterusnya betul"), wrong.deleteRecord, wrong.guess, wrong.payroll, explain.student),
    question(i18n("Nếu tìm thấy hai hồ sơ giống nhau, nên xử lý thế nào?", "If two similar records are found, what should be done?", "发现两份相似资料时应怎么做？", "ถ้าพบข้อมูลคล้ายกันสองรายการควรทำอย่างไร?", "Jika ditemukan dua data mirip, apa yang perlu dilakukan?", "Jika ditemukan dua data mirip, apa yang perlu dibuat?"), i18n("Dừng lại, kiểm chứng và báo người phụ trách trước khi sửa", "Pause, verify, and ask the responsible person before changing", "先暂停、核实，并在修改前请负责人确认", "หยุด ตรวจสอบ และแจ้งผู้รับผิดชอบก่อนแก้", "Berhenti, verifikasi, dan minta penanggung jawab sebelum mengubah", "Berhenti, sahkan dan minta penanggungjawab sebelum mengubah"), wrong.deleteRecord, wrong.guess, wrong.salesTarget, explain.student),
    question(i18n("Hồ sơ phụ huynh dùng để làm gì?", "What is parent information used for?", "家长信息用来做什么？", "ข้อมูลผู้ปกครองใช้ทำอะไร?", "Untuk apa informasi orang tua digunakan?", "Untuk apa maklumat ibu bapa digunakan?"), i18n("Liên hệ, xác nhận thông tin và hỗ trợ đăng ký", "Contact, verify information, and support registration", "联系、确认信息并支持报名", "ติดต่อ ยืนยันข้อมูล และช่วยสมัคร", "Menghubungi, memastikan informasi, dan membantu pendaftaran", "Menghubungi, mengesahkan maklumat dan membantu pendaftaran"), wrong.invoices, wrong.payroll, wrong.recruitment, explain.student),
    question(i18n("Khi chưa chắc học viên là người cũ hay mới, nên làm gì?", "When unsure if a student is new or existing, what should be done?", "不确定学员是新还是旧时应做什么？", "เมื่อไม่แน่ใจว่านักเรียนใหม่หรือเก่า ควรทำอะไร?", "Jika belum yakin siswa baru atau lama, apa yang perlu dilakukan?", "Jika belum pasti pelajar baru atau lama, apa yang perlu dibuat?"), i18n("Tìm theo tên, số điện thoại và phụ huynh trước", "Search by name, phone, and parent first", "先按姓名、电话和家长搜索", "ค้นหาด้วยชื่อ เบอร์โทร และผู้ปกครองก่อน", "Cari berdasarkan nama, telepon, dan orang tua dulu", "Cari berdasarkan nama, telefon dan ibu bapa dahulu"), wrong.guess, wrong.deleteRecord, wrong.salesTarget, explain.student),
  ] };
}

function buildPaymentQuiz() {
  return { questions: [
    question(i18n("Đăng ký học nên bắt đầu từ thông tin nào?", "What information should a registration start from?", "报名应从哪些信息开始？", "การสมัครควรเริ่มจากข้อมูลใด?", "Pendaftaran sebaiknya dimulai dari informasi apa?", "Pendaftaran patut bermula daripada maklumat apa?"), i18n("Học viên, lớp/gói học, số tiền và người trả", "Student, class or package, amount, and payer", "学员、班级或学习包、金额和付款人", "นักเรียน คลาสหรือแพ็กเกจ ยอดเงิน และผู้จ่าย", "Siswa, kelas atau paket, nominal, dan pembayar", "Pelajar, kelas atau pakej, jumlah dan pembayar"), wrong.payroll, wrong.recruitment, wrong.salesTarget, explain.payment),
    question(i18n("Khi nào mới xác nhận thanh toán?", "When should payment be confirmed?", "什么时候才确认付款？", "ควรยืนยันการชำระเงินเมื่อใด?", "Kapan pembayaran dikonfirmasi?", "Bila bayaran disahkan?"), i18n("Khi số tiền, người trả và chứng từ khớp nhau", "When amount, payer, and proof match", "金额、付款人和凭证一致时", "เมื่อยอดเงิน ผู้จ่าย และหลักฐานตรงกัน", "Saat nominal, pembayar, dan bukti cocok", "Apabila jumlah, pembayar dan bukti padan"), wrong.guess, wrong.deleteRecord, wrong.invoices, explain.payment),
    question(i18n("Nếu chứng từ thanh toán bị mờ, lễ tân nên làm gì?", "If payment proof is unclear, what should reception do?", "付款凭证不清楚时前台应做什么？", "ถ้าหลักฐานชำระเงินไม่ชัด พนักงานต้อนรับควรทำอะไร?", "Jika bukti pembayaran tidak jelas, apa yang resepsionis lakukan?", "Jika bukti bayaran tidak jelas, apa yang penyambut tetamu lakukan?"), i18n("Yêu cầu bổ sung hoặc kiểm lại trước khi xác nhận", "Ask for clearer proof or recheck before confirming", "要求补充或先重新核对再确认", "ขอหลักฐานเพิ่มหรือเช็กใหม่ก่อนยืนยัน", "Minta bukti lebih jelas atau cek ulang sebelum konfirmasi", "Minta bukti lebih jelas atau semak semula sebelum sahkan"), wrong.guess, wrong.deleteRecord, yes, explain.payment),
    question(i18n("Xác nhận sai thanh toán có thể gây hậu quả gì?", "What can wrong payment confirmation cause?", "错误确认付款可能造成什么后果？", "การยืนยันชำระเงินผิดอาจเกิดอะไรขึ้น?", "Apa akibat konfirmasi pembayaran yang salah?", "Apa akibat pengesahan bayaran yang salah?"), i18n("Sai doanh thu, sai quyền học và khó đối chiếu lại", "Wrong revenue, wrong learning access, and hard reconciliation", "收入错误、学习权限错误，并且难以复查", "รายได้ผิด สิทธิ์เรียนผิด และตรวจย้อนหลังยาก", "Pendapatan salah, akses belajar salah, dan sulit dicocokkan", "Pendapatan salah, akses belajar salah dan sukar dipadankan"), wrong.recruitment, wrong.salesTarget, wrong.payroll, explain.payment),
    question(i18n("Nếu phụ huynh hỏi hóa đơn VAT, lễ tân nên làm gì?", "If a parent asks about VAT invoice, what should reception do?", "家长询问 VAT 发票时前台应做什么？", "ถ้าผู้ปกครองถามเรื่องใบแจ้งหนี้ VAT พนักงานต้อนรับควรทำอะไร?", "Jika orang tua bertanya invoice VAT, apa yang resepsionis lakukan?", "Jika ibu bapa bertanya invois VAT, apa yang penyambut tetamu lakukan?"), i18n("Ghi nhận yêu cầu và chuyển cho kế toán xử lý", "Record the request and hand it to accounting", "记录请求并交给会计处理", "บันทึกคำขอและส่งให้บัญชีจัดการ", "Catat permintaan dan serahkan ke akuntansi", "Catat permintaan dan serahkan kepada akaun"), wrong.guess, wrong.deleteRecord, wrong.recruitment, explain.desk),
    question(i18n("Sau khi tạo đăng ký, vì sao cần ghi chú rõ?", "Why are clear notes needed after creating a registration?", "创建报名后为什么需要清楚备注？", "หลังสร้างการสมัคร ทำไมต้องจดหมายเหตุให้ชัด?", "Mengapa perlu catatan jelas setelah membuat pendaftaran?", "Mengapa perlu nota jelas selepas mencipta pendaftaran?"), i18n("Để người tiếp theo hiểu lớp, số tiền và tình trạng thanh toán", "So the next person understands class, amount, and payment status", "让接手者理解班级、金额和付款状态", "เพื่อให้คนต่อไปเข้าใจคลาส ยอดเงิน และสถานะชำระ", "Agar orang berikutnya memahami kelas, nominal, dan status pembayaran", "Supaya orang seterusnya faham kelas, jumlah dan status bayaran"), wrong.guess, wrong.deleteRecord, wrong.salesTarget, explain.payment),
  ] };
}

function buildMoovPassQuiz() {
  return { questions: [
    question(i18n("Khi phụ huynh hỏi MoovPass còn dùng được không, cần kiểm gì?", "When a parent asks if MoovPass is usable, what should be checked?", "家长问 MoovPass 是否还能用时，应检查什么？", "เมื่อผู้ปกครองถามว่า MoovPass ยังใช้ได้ไหม ควรตรวจอะไร?", "Saat orang tua bertanya MoovPass masih bisa dipakai, apa yang dicek?", "Apabila ibu bapa bertanya MoovPass masih boleh digunakan, apa yang disemak?"), i18n("Người dùng, gói, hạn dùng và trạng thái", "User, package, expiry, and status", "使用者、套餐、有效期和状态", "ผู้ใช้ แพ็กเกจ วันหมดอายุ และสถานะ", "Pengguna, paket, masa berlaku, dan status", "Pengguna, pakej, tempoh sah dan status"), wrong.invoices, wrong.payroll, wrong.recruitment, explain.moovpass),
    question(i18n("Khi cổng không quét được, nên kiểm trước điều gì?", "When gate scan fails, what should be checked first?", "闸机扫码失败时应先检查什么？", "เมื่อสแกนประตูไม่ได้ ควรตรวจอะไรก่อน?", "Saat scan gerbang gagal, apa yang dicek dulu?", "Apabila imbas pintu gagal, apa yang disemak dahulu?"), i18n("Lịch sử quét, đúng học viên, hạn dùng và đúng buổi học", "Scan history, correct student, expiry, and correct session", "扫码历史、正确学员、有效期和正确课次", "ประวัติสแกน นักเรียนถูกต้อง วันหมดอายุ และคาบเรียนถูกต้อง", "Riwayat pindai, siswa benar, masa berlaku, dan sesi benar", "Sejarah imbas, pelajar betul, tempoh sah dan sesi betul"), wrong.guess, wrong.deleteRecord, wrong.salesTarget, explain.moovpass),
    question(i18n("Nếu MoovPass hết hạn, lễ tân nên làm gì?", "If MoovPass is expired, what should reception do?", "MoovPass 过期时前台应做什么？", "ถ้า MoovPass หมดอายุ พนักงานต้อนรับควรทำอะไร?", "Jika MoovPass kedaluwarsa, apa yang resepsionis lakukan?", "Jika MoovPass tamat tempoh, apa yang penyambut tetamu lakukan?"), i18n("Báo rõ tình trạng và hướng phụ huynh xử lý theo quy trình", "Explain the status and guide the parent through the process", "说明状态，并按流程引导家长处理", "แจ้งสถานะให้ชัดและแนะนำผู้ปกครองตามขั้นตอน", "Jelaskan status dan arahkan orang tua sesuai proses", "Jelaskan status dan arahkan ibu bapa mengikut proses"), wrong.guess, wrong.deleteRecord, yes, explain.moovpass),
    question(i18n("Lễ tân có nên tự sửa dữ liệu gói MoovPass nếu chưa rõ nguyên nhân không?", "Should reception change MoovPass data before knowing the cause?", "未弄清原因前前台应修改 MoovPass 数据吗？", "พนักงานต้อนรับควรแก้ข้อมูล MoovPass ก่อนรู้สาเหตุไหม?", "Apakah resepsionis boleh mengubah data MoovPass sebelum tahu penyebab?", "Adakah penyambut tetamu boleh mengubah data MoovPass sebelum tahu punca?"), i18n("Không, cần kiểm chứng và chuyển đúng người nếu ngoài phạm vi", "No, verify first and hand off if outside scope", "不应，先核实，超出范围再转交", "ไม่ควร ต้องตรวจสอบก่อนและส่งต่อถ้านอกขอบเขต", "Tidak, verifikasi dulu dan serahkan jika di luar cakupan", "Tidak, sahkan dahulu dan serahkan jika di luar skop"), yes, wrong.guess, wrong.deleteRecord, explain.moovpass),
    question(i18n("Lịch sử quét cổng giúp hiểu điều gì?", "What does gate scan history help explain?", "闸机扫码历史能帮助说明什么？", "ประวัติสแกนประตูช่วยอธิบายอะไร?", "Riwayat scan gerbang membantu menjelaskan apa?", "Sejarah imbas pintu membantu menjelaskan apa?"), i18n("Ai đã quét, lúc nào, kết quả ra sao và có lỗi gì", "Who scanned, when, result, and possible issue", "谁扫码、何时扫码、结果如何以及可能的问题", "ใครสแกน เมื่อไร ผลเป็นอย่างไร และมีปัญหาอะไร", "Siapa memindai, kapan, hasilnya, dan masalah yang mungkin ada", "Siapa mengimbas, bila, hasilnya dan isu yang mungkin ada"), wrong.invoices, wrong.payroll, wrong.salesTarget, explain.moovpass),
    question(i18n("Khi sự cố cổng liên quan lớp học sai, nên chuyển cho ai?", "If a gate issue relates to a wrong class, who should receive it?", "如果闸机问题与班级错误有关，应转给谁？", "ถ้าปัญหาประตูเกี่ยวกับคลาสผิด ควรส่งให้ใคร?", "Jika masalah gerbang terkait kelas yang salah, diserahkan ke siapa?", "Jika isu pintu berkaitan kelas yang salah, diserahkan kepada siapa?"), i18n("Học vụ hoặc người quản lý lớp", "Academic staff or class manager", "学务或班级管理人员", "ฝ่ายวิชาการหรือผู้ดูแลคลาส", "Akademik atau pengelola kelas", "Akademik atau pengurus kelas"), wrong.invoices, wrong.payroll, wrong.recruitment, explain.desk),
  ] };
}

function buildInboxQuiz() {
  return { questions: [
    question(i18n("Hộp yêu cầu giúp lễ tân làm gì?", "What does the request inbox help reception do?", "请求收件箱帮助前台做什么？", "กล่องคำขอช่วยพนักงานต้อนรับทำอะไร?", "Kotak permintaan membantu resepsionis melakukan apa?", "Kotak permintaan membantu penyambut tetamu membuat apa?"), i18n("Không bỏ sót câu hỏi, đơn khách và đăng ký sự kiện", "Avoid missing questions, guest orders, and event registrations", "避免遗漏咨询、访客订单和活动报名", "ไม่พลาดคำถาม คำสั่งของแขก และการสมัครกิจกรรม", "Tidak melewatkan pertanyaan, pesanan tamu, dan pendaftaran acara", "Tidak terlepas pertanyaan, pesanan tetamu dan pendaftaran acara"), wrong.payroll, wrong.recruitment, wrong.invoices, explain.inbox),
    question(i18n("Khi đọc một yêu cầu mới, cần nhìn gì trước?", "When reading a new request, what should be checked first?", "阅读新请求时应先看什么？", "เมื่ออ่านคำขอใหม่ควรดูก่อนอะไร?", "Saat membaca permintaan baru, apa yang dicek dulu?", "Semasa membaca permintaan baru, apa yang disemak dahulu?"), i18n("Nguồn yêu cầu, người liên hệ, nội dung và trạng thái", "Source, contact person, message, and status", "来源、联系人、内容和状态", "แหล่งที่มา ผู้ติดต่อ เนื้อหา และสถานะ", "Sumber, orang kontak, isi, dan status", "Sumber, orang kontak, isi dan status"), wrong.guess, wrong.deleteRecord, wrong.salesTarget, explain.inbox),
    question(i18n("Sau khi đã xử lý một yêu cầu, nên làm gì?", "After handling a request, what should be done?", "处理完请求后应做什么？", "หลังจัดการคำขอแล้วควรทำอะไร?", "Setelah menangani permintaan, apa yang perlu dilakukan?", "Selepas mengendalikan permintaan, apa yang perlu dibuat?"), i18n("Cập nhật trạng thái để ca sau biết đã xử lý tới đâu", "Update status so the next shift knows progress", "更新状态，让下一班知道进度", "อัปเดตสถานะเพื่อให้กะถัดไปรู้ว่าถึงไหนแล้ว", "Perbarui status agar shift berikutnya tahu progres", "Kemas kini status supaya syif seterusnya tahu progres"), wrong.deleteRecord, wrong.guess, wrong.payroll, explain.inbox),
    question(i18n("Nếu cần trả lời phụ huynh ngoài hệ thống, cần ghi lại gì?", "If replying to a parent outside the system, what should be recorded?", "如果在系统外回复家长，应记录什么？", "ถ้าตอบผู้ปกครองนอกระบบ ควรบันทึกอะไร?", "Jika membalas orang tua di luar sistem, apa yang dicatat?", "Jika membalas ibu bapa di luar sistem, apa yang dicatat?"), i18n("Đã nói gì, hẹn gì và bước tiếp theo là gì", "What was said, what was promised, and the next step", "说了什么、约定什么、下一步是什么", "พูดอะไร นัดอะไร และขั้นตอนถัดไปคืออะไร", "Apa yang dibahas, apa yang dijanjikan, dan langkah berikutnya", "Apa yang dibincang, apa yang dijanjikan dan langkah seterusnya"), wrong.guess, wrong.deleteRecord, wrong.invoices, explain.inbox),
    question(i18n("Một yêu cầu chưa rõ nên được xử lý thế nào?", "How should an unclear request be handled?", "不清楚的请求应如何处理？", "คำขอที่ไม่ชัดควรจัดการอย่างไร?", "Bagaimana menangani permintaan yang belum jelas?", "Bagaimana mengendalikan permintaan yang belum jelas?"), i18n("Hỏi thêm hoặc chuyển người phụ trách, không tự đoán", "Ask for more details or hand off; do not guess", "补充询问或转交负责人，不要猜", "ถามเพิ่มหรือส่งต่อผู้รับผิดชอบ อย่าเดาเอง", "Tanya lagi atau serahkan ke penanggung jawab, jangan menebak", "Tanya lagi atau serahkan kepada penanggungjawab, jangan meneka"), wrong.guess, wrong.deleteRecord, yes, explain.inbox),
    question(i18n("Vì sao không nên để yêu cầu quan trọng không ai phụ trách?", "Why should important requests not be left without an owner?", "为什么重要请求不能没人负责？", "ทำไมคำขอสำคัญไม่ควรถูกทิ้งโดยไม่มีคนรับผิดชอบ?", "Mengapa permintaan penting tidak boleh tanpa penanggung jawab?", "Mengapa permintaan penting tidak boleh tanpa penanggungjawab?"), i18n("Vì khách sẽ bị bỏ quên và ca sau không biết làm tiếp", "Because the customer may be forgotten and the next shift cannot continue", "因为客户会被遗忘，下一班也不知道如何继续", "เพราะลูกค้าอาจถูกลืมและกะถัดไปทำต่อไม่ได้", "Karena pelanggan bisa terlupa dan shift berikutnya tidak bisa lanjut", "Kerana pelanggan boleh terlepas dan syif seterusnya tidak boleh sambung"), wrong.payroll, wrong.recruitment, wrong.invoices, explain.inbox),
  ] };
}

function buildBoundaryQuiz() {
  return { questions: [
    question(i18n("Phần nào không thuộc phạm vi lễ tân?", "Which area is outside reception scope?", "哪一项不属于前台范围？", "ส่วนใดอยู่นอกขอบเขตพนักงานต้อนรับ?", "Area mana di luar cakupan resepsionis?", "Bahagian mana di luar skop penyambut tetamu?"), i18n("Bảng lương, hóa đơn kế toán và cấu trúc học thuật", "Payroll, accounting invoices, and academic structure", "工资表、会计发票和教学结构", "payroll ใบแจ้งหนี้บัญชี และโครงสร้างวิชาการ", "Payroll, invoice akuntansi, dan struktur akademik", "Payroll, invois akaun dan struktur akademik"), i18n("Hồ sơ học viên", "Student records", "学员资料", "ข้อมูลนักเรียน", "Data siswa", "Data pelajar"), i18n("Đăng ký học", "Registrations", "报名", "การสมัครเรียน", "Pendaftaran", "Pendaftaran"), i18n("Yêu cầu tại quầy", "Front desk requests", "前台请求", "คำขอหน้าเคาน์เตอร์", "Permintaan front desk", "Permintaan kaunter"), explain.desk),
    question(i18n("Khi phụ huynh hỏi vấn đề tài chính chi tiết, lễ tân nên làm gì?", "When a parent asks detailed finance questions, what should reception do?", "家长询问详细财务问题时前台应做什么？", "เมื่อผู้ปกครองถามเรื่องการเงินละเอียด พนักงานต้อนรับควรทำอะไร?", "Saat orang tua bertanya detail keuangan, apa yang resepsionis lakukan?", "Apabila ibu bapa bertanya butiran kewangan, apa yang penyambut tetamu lakukan?"), i18n("Ghi nhận câu hỏi và chuyển kế toán hoặc chủ trung tâm", "Record the question and hand it to accounting or the owner", "记录问题并转给会计或中心负责人", "บันทึกคำถามและส่งให้บัญชีหรือเจ้าของศูนย์", "Catat pertanyaan dan serahkan ke akuntansi atau pemilik", "Catat pertanyaan dan serahkan kepada akaun atau pemilik"), wrong.guess, wrong.deleteRecord, yes, explain.desk),
    question(i18n("Nếu lịch lớp cần sửa, lễ tân nên chuyển cho ai?", "If a class schedule needs editing, who should receive it?", "如果课表需要修改，应转给谁？", "ถ้าตารางคลาสต้องแก้ ควรส่งให้ใคร?", "Jika jadwal kelas perlu diubah, diserahkan ke siapa?", "Jika jadual kelas perlu diubah, diserahkan kepada siapa?"), i18n("Học vụ hoặc người quản lý lớp", "Academic staff or class manager", "学务或班级管理人员", "ฝ่ายวิชาการหรือผู้ดูแลคลาส", "Akademik atau pengelola kelas", "Akademik atau pengurus kelas"), wrong.invoices, wrong.payroll, wrong.recruitment, explain.desk),
    question(i18n("Khi chuyển việc, điều gì quan trọng nhất?", "What matters most during handoff?", "交接时最重要的是什么？", "สิ่งสำคัญที่สุดตอนส่งต่องานคืออะไร?", "Apa yang paling penting saat handoff?", "Apa yang paling penting semasa serahan?"), i18n("Thông tin đủ rõ để người nhận làm tiếp ngay", "Information clear enough for the receiver to continue", "信息足够清楚，让接收者能马上继续", "ข้อมูลชัดพอให้ผู้รับทำต่อได้ทันที", "Informasi cukup jelas agar penerima bisa lanjut", "Maklumat cukup jelas supaya penerima boleh sambung"), wrong.guess, wrong.deleteRecord, wrong.salesTarget, explain.desk),
    question(i18n("Nếu không chắc ai phụ trách việc đó, lễ tân nên làm gì?", "If unsure who owns an issue, what should reception do?", "不确定谁负责时前台应做什么？", "ถ้าไม่แน่ใจว่าใครรับผิดชอบ พนักงานต้อนรับควรทำอะไร?", "Jika tidak yakin siapa penanggung jawabnya, apa yang resepsionis lakukan?", "Jika tidak pasti siapa penanggungjawabnya, apa yang penyambut tetamu lakukan?"), i18n("Hỏi quản lý ca hoặc chủ trung tâm trước khi xử lý", "Ask the shift manager or center owner before acting", "处理前先问班次管理者或中心负责人", "ถามหัวหน้ากะหรือเจ้าของศูนย์ก่อนทำ", "Tanya manajer shift atau pemilik pusat sebelum bertindak", "Tanya pengurus syif atau pemilik pusat sebelum bertindak"), wrong.guess, wrong.deleteRecord, yes, explain.desk),
    question(i18n("Lễ tân làm tốt giúp trung tâm điều gì?", "What does good reception work help the center achieve?", "好的前台工作能帮助中心什么？", "งานต้อนรับที่ดีช่วยศูนย์เรื่องอะไร?", "Kerja resepsionis yang baik membantu pusat mencapai apa?", "Kerja penyambut tetamu yang baik membantu pusat mencapai apa?"), i18n("Khách không bị bỏ quên, hồ sơ sạch và việc được chuyển đúng người", "Customers are not forgotten, records stay clean, and work reaches the right person", "客户不被遗忘，资料保持干净，事项交给正确人员", "ลูกค้าไม่ถูกลืม ข้อมูลเรียบร้อย และงานถึงคนที่ถูก", "Pelanggan tidak terlupa, data rapi, dan pekerjaan sampai ke orang tepat", "Pelanggan tidak terlepas, data kemas dan kerja sampai kepada orang tepat"), wrong.payroll, wrong.recruitment, wrong.invoices, explain.desk),
  ] };
}

export function applyReceptionFriendlyCorrections(course) {
  course.title = i18n(
    "Lễ tân vận hành quầy dễ hiểu",
    "Front desk operations made simple",
    "前台运营简明课程",
    "คู่มือเคาน์เตอร์ต้อนรับแบบเข้าใจง่าย",
    "Panduan resepsionis yang mudah",
    "Panduan penyambut tetamu yang mudah",
  );
  course.summary = i18n(
    "Học cách đón yêu cầu, quản lý hồ sơ học viên, xử lý đăng ký, kiểm thanh toán, hỗ trợ MoovPass và chuyển việc đúng người.",
    "Learn how to receive requests, manage student records, handle registrations, check payment proof, support MoovPass, and hand off correctly.",
    "学习如何接收请求、管理学员资料、处理报名、核对付款凭证、支持 MoovPass，并正确转交工作。",
    "เรียนรู้การรับคำขอ จัดการข้อมูลนักเรียน จัดการการสมัคร ตรวจหลักฐานชำระเงิน สนับสนุน MoovPass และส่งต่องานให้ถูกคน",
    "Pelajari cara menerima permintaan, mengelola data siswa, menangani pendaftaran, memeriksa bukti pembayaran, mendukung MoovPass, dan handoff dengan benar.",
    "Pelajari cara menerima permintaan, mengurus data pelajar, mengendalikan pendaftaran, menyemak bukti bayaran, menyokong MoovPass dan serahan dengan betul.",
  );
  course.description = i18n(
    "Khóa này dành cho lễ tân tại trung tâm. Nội dung dùng ngôn ngữ đời thường: yêu cầu là việc khách hoặc phụ huynh nhờ xử lý, hồ sơ học viên là thông tin cần giữ đúng, đăng ký là bước ghi nhận học, thanh toán cần chứng từ khớp, MoovPass cần kiểm hạn dùng và lịch sử quét, còn việc ngoài quyền phải chuyển đúng người. Lễ tân không cần hiểu kỹ thuật hệ thống; chỉ cần đọc đúng dữ liệu và thao tác cẩn thận.",
    "This course is for front desk staff at a center. It uses plain language: a request is something a customer or parent needs help with, a student record must stay accurate, a registration records learning, payment needs matching proof, MoovPass needs expiry and scan history checks, and out-of-scope work must be handed off. Reception does not need technical system knowledge; the key is reading data correctly and working carefully.",
    "本课程面向中心前台，使用日常语言说明：请求是客户或家长需要协助的事项，学员资料必须保持正确，报名记录学习安排，付款需要凭证一致，MoovPass 要检查有效期和扫码历史，超出范围的工作要交给合适人员。前台不需要懂系统技术，重点是读对数据并谨慎操作。",
    "คอร์สนี้สำหรับพนักงานต้อนรับของศูนย์ ใช้ภาษาทั่วไป: คำขอคือเรื่องที่ลูกค้าหรือผู้ปกครองต้องการให้ช่วย ข้อมูลนักเรียนต้องถูกต้อง การสมัครคือการบันทึกการเรียน การชำระเงินต้องมีหลักฐานตรงกัน MoovPass ต้องตรวจวันหมดอายุและประวัติสแกน และงานนอกขอบเขตต้องส่งต่อให้ถูกคน พนักงานต้อนรับไม่ต้องรู้เทคนิคระบบ แค่ต้องอ่านข้อมูลถูกและทำงานรอบคอบ",
    "Kursus ini untuk staf front desk di pusat. Bahasanya sederhana: permintaan adalah hal yang perlu dibantu, data siswa harus tetap benar, pendaftaran mencatat kegiatan belajar, pembayaran perlu bukti yang cocok, MoovPass perlu cek masa berlaku dan riwayat pindai, dan pekerjaan di luar cakupan harus diserahkan. Resepsionis tidak perlu tahu teknis sistem; kuncinya membaca data benar dan bekerja hati-hati.",
    "Kursus ini untuk staf kaunter di pusat. Bahasanya mudah: permintaan ialah hal yang perlu dibantu, data pelajar mesti tetap betul, pendaftaran mencatat pembelajaran, bayaran perlu bukti yang padan, MoovPass perlu semak tempoh sah dan sejarah imbas, dan kerja di luar skop mesti diserahkan. Penyambut tetamu tidak perlu tahu teknikal sistem; kuncinya membaca data betul dan bekerja cermat.",
  );

  course.chapters = [
    {
      slug: "reception-role-and-daily-rhythm",
      title: i18n("Vai trò lễ tân và nhịp làm việc", "Reception role and daily rhythm", "前台角色与每日节奏", "บทบาทต้อนรับและจังหวะงานประจำวัน", "Peran resepsionis dan ritme harian", "Peranan penyambut tetamu dan rentak harian"),
      lessons: [lesson(
        "reception-role-and-daily-rhythm",
        i18n("Đầu ca biết việc nào cần ưu tiên", "Start the shift with the right priorities", "开班先看优先事项", "เริ่มกะด้วยงานที่ต้องมาก่อน", "Mulai shift dengan prioritas tepat", "Mula syif dengan keutamaan tepat"),
        "/admin",
        i18n(
          "Lễ tân là người giữ nhịp quầy. Một ngày làm việc tốt bắt đầu bằng việc xem có yêu cầu nào mới, đăng ký nào đang chờ, phụ huynh nào cần phản hồi và sự cố nào cần theo dõi. Lễ tân không phải người xử lý mọi thứ trong trung tâm, nhưng là người giúp thông tin không bị rơi mất giữa các bộ phận.",
          "Reception keeps the front desk rhythm. A good day starts by checking new requests, pending registrations, parents who need responses, and issues to follow. Reception does not solve everything in the center, but helps information move without being lost between teams.",
          "前台负责维持柜台节奏。一天的好开始，是先查看新请求、待处理报名、需要回复的家长，以及需要跟进的问题。前台不负责解决中心所有事情，但要帮助信息在部门之间不丢失。",
          "พนักงานต้อนรับเป็นคนคุมจังหวะหน้าเคาน์เตอร์ วันทำงานที่ดีเริ่มจากดูคำขอใหม่ การสมัครที่รออยู่ ผู้ปกครองที่ต้องตอบกลับ และปัญหาที่ต้องติดตาม พนักงานต้อนรับไม่ได้แก้ทุกเรื่องในศูนย์ แต่ช่วยไม่ให้ข้อมูลตกหล่นระหว่างทีม",
          "Resepsionis menjaga ritme front desk. Hari kerja yang baik dimulai dengan melihat permintaan baru, pendaftaran tertunda, orang tua yang perlu dibalas, dan masalah yang perlu diikuti. Resepsionis tidak menyelesaikan semua hal di pusat, tetapi memastikan informasi tidak hilang antar tim.",
          "Penyambut tetamu menjaga rentak kaunter. Hari kerja yang baik bermula dengan melihat permintaan baru, pendaftaran tertunda, ibu bapa yang perlu dibalas dan isu yang perlu disusuli. Penyambut tetamu tidak menyelesaikan semua perkara di pusat, tetapi memastikan maklumat tidak hilang antara pasukan.",
        ),
        i18n(
          "Kiểm yêu cầu mới, đăng ký chờ xử lý, hồ sơ cần bổ sung, MoovPass hoặc quét cổng có sự cố, và việc cần chuyển cho học vụ, kế toán hoặc quản lý.",
          "Check new requests, pending registrations, records needing more details, MoovPass or gate-scan issues, and work to hand to academic, accounting, or management.",
          "检查新请求、待处理报名、需要补充的资料、MoovPass 或扫码问题，以及需要交给学务、会计或管理者的事项。",
          "ตรวจคำขอใหม่ การสมัครที่รอจัดการ ข้อมูลที่ต้องเติม ปัญหา MoovPass หรือสแกนประตู และงานที่ต้องส่งให้วิชาการ บัญชี หรือผู้จัดการ",
          "Cek permintaan baru, pendaftaran tertunda, data yang perlu dilengkapi, masalah MoovPass atau scan gerbang, dan pekerjaan untuk akademik, akuntansi, atau manajemen.",
          "Semak permintaan baru, pendaftaran tertunda, data yang perlu dilengkapkan, isu MoovPass atau imbas pintu dan kerja untuk akademik, akaun atau pengurusan.",
        ),
        i18n(
          ["Mở màn hình làm việc đầu ca.", "Xem các việc đang chờ và việc mới phát sinh.", "Ưu tiên việc có phụ huynh đang đợi hoặc ảnh hưởng buổi học hôm nay.", "Cập nhật trạng thái sau khi xử lý.", "Việc ngoài quyền thì ghi đủ thông tin và chuyển đúng người."],
          ["Open the work screen at shift start.", "Review pending and new work.", "Prioritize parents waiting and issues affecting today's class.", "Update status after handling.", "For out-of-scope work, record details and hand off correctly."],
          ["开班时打开工作页面。", "查看待处理和新发生事项。", "优先处理正在等待的家长和影响今天上课的问题。", "处理后更新状态。", "超出范围的工作要记录清楚并正确转交。"],
          ["เปิดหน้าทำงานตอนเริ่มกะ", "ดูงานที่รอและงานใหม่", "ให้ความสำคัญกับผู้ปกครองที่รอและปัญหาที่กระทบคลาสวันนี้", "อัปเดตสถานะหลังจัดการ", "งานนอกขอบเขตให้บันทึกข้อมูลและส่งต่อให้ถูกคน"],
          ["Buka layar kerja saat mulai shift.", "Lihat pekerjaan tertunda dan baru.", "Prioritaskan orang tua yang menunggu dan masalah yang memengaruhi kelas hari ini.", "Perbarui status setelah ditangani.", "Untuk kerja di luar cakupan, catat detail dan serahkan dengan benar."],
          ["Buka skrin kerja semasa mula syif.", "Lihat kerja tertunda dan baru.", "Utamakan ibu bapa yang menunggu dan isu yang mempengaruhi kelas hari ini.", "Kemas kini status selepas dikendalikan.", "Untuk kerja di luar skop, catat butiran dan serahkan dengan betul."],
        ),
        i18n(
          "Đừng ôm mọi việc chỉ vì phụ huynh hỏi tại quầy. Lễ tân giỏi là người biết xử lý phần của mình và chuyển việc đủ thông tin để người khác làm tiếp nhanh.",
          "Do not take every task just because a parent asks at the desk. A strong receptionist handles their part and hands off enough information for others to continue quickly.",
          "不要因为家长在柜台询问就把所有事都揽下。好的前台会处理自己的部分，并把足够信息交给别人继续。",
          "อย่ารับทุกเรื่องไว้เองเพียงเพราะผู้ปกครองถามที่เคาน์เตอร์ พนักงานต้อนรับที่ดีทำส่วนของตนและส่งต่อข้อมูลพอให้คนอื่นทำต่อได้เร็ว",
          "Jangan mengambil semua pekerjaan hanya karena orang tua bertanya di meja depan. Resepsionis yang baik menangani bagiannya dan menyerahkan informasi cukup agar orang lain cepat melanjutkan.",
          "Jangan mengambil semua kerja hanya kerana ibu bapa bertanya di kaunter. Penyambut tetamu yang baik mengendalikan bahagiannya dan menyerahkan maklumat cukup supaya orang lain cepat sambung.",
        ),
      )],
      quiz: buildRoleQuiz(),
    },
    {
      slug: "reception-students-and-parents",
      title: i18n("Hồ sơ học viên và phụ huynh", "Student and parent records", "学员与家长资料", "ข้อมูลนักเรียนและผู้ปกครอง", "Data siswa dan orang tua", "Data pelajar dan ibu bapa"),
      lessons: [lesson(
        "reception-students-and-parents",
        i18n("Tìm trước, tạo sau", "Search first, create after", "先搜索，再创建", "ค้นหาก่อน แล้วค่อยสร้าง", "Cari dulu, buat setelahnya", "Cari dahulu, cipta selepas itu"),
        "/admin/students",
        i18n(
          "Hồ sơ học viên là nơi trung tâm dựa vào để liên hệ, đăng ký lớp và hỗ trợ phụ huynh. Với lễ tân, nguyên tắc dễ nhớ nhất là tìm trước, tạo sau. Nếu tạo trùng hồ sơ, người sau có thể nhìn nhầm lịch học, phụ huynh, số điện thoại hoặc lịch sử đăng ký. Một hồ sơ sạch giúp cả quầy, học vụ và kế toán làm việc nhẹ hơn.",
          "Student records are used for contact, class registration, and parent support. For reception, the easiest rule is search first, create after. Duplicate records can confuse later staff about class history, parent, phone number, or registrations. Clean records help the front desk, academic staff, and accounting work more easily.",
          "学员资料用于联系、报名和支持家长。对前台来说，最容易记的原则是：先搜索，再创建。重复资料会让后续同事看错上课历史、家长、电话或报名记录。资料干净能让前台、学务和会计都更轻松。",
          "ข้อมูลนักเรียนใช้สำหรับติดต่อ สมัครเรียน และช่วยผู้ปกครอง สำหรับพนักงานต้อนรับ กฎจำง่ายคือค้นหาก่อนแล้วค่อยสร้าง ข้อมูลซ้ำทำให้คนถัดไปดูประวัติเรียน ผู้ปกครอง เบอร์โทร หรือการสมัครผิด ข้อมูลที่เรียบร้อยช่วยทั้งเคาน์เตอร์ วิชาการ และบัญชีทำงานง่ายขึ้น",
          "Data siswa dipakai untuk kontak, pendaftaran kelas, dan dukungan orang tua. Untuk resepsionis, aturan paling mudah adalah cari dulu, buat setelahnya. Data duplikat bisa membuat staf berikutnya salah membaca riwayat kelas, orang tua, nomor telepon, atau pendaftaran. Data rapi membantu front desk, akademik, dan akuntansi bekerja lebih ringan.",
          "Data pelajar digunakan untuk kontak, pendaftaran kelas dan sokongan ibu bapa. Untuk penyambut tetamu, aturan paling mudah ialah cari dahulu, cipta selepas itu. Data duplikat boleh membuat staf seterusnya salah membaca sejarah kelas, ibu bapa, nombor telefon atau pendaftaran. Data kemas membantu kaunter, akademik dan akaun bekerja lebih mudah.",
        ),
        i18n(
          "Kiểm tên học viên, ngày sinh nếu có, phụ huynh, số điện thoại, ghi chú, lớp hoặc đăng ký liên quan. Khi có thay đổi, chỉ sửa hồ sơ đúng người.",
          "Check student name, birth date if any, parent, phone, notes, and related class or registration. When details change, edit only the correct record.",
          "核对学员姓名、生日、家长、电话、备注，以及相关班级或报名。信息变化时，只修改正确资料。",
          "ตรวจชื่อนักเรียน วันเกิดถ้ามี ผู้ปกครอง เบอร์โทร หมายเหตุ และคลาสหรือการสมัครที่เกี่ยวข้อง เมื่อข้อมูลเปลี่ยน แก้เฉพาะข้อมูลของคนที่ถูกต้อง",
          "Cek nama siswa, tanggal lahir jika ada, orang tua, telepon, catatan, serta kelas atau pendaftaran terkait. Saat data berubah, edit hanya record yang tepat.",
          "Semak nama pelajar, tarikh lahir jika ada, ibu bapa, telefon, nota serta kelas atau pendaftaran berkaitan. Apabila data berubah, edit hanya rekod yang tepat.",
        ),
        i18n(
          ["Tìm theo tên, số điện thoại hoặc phụ huynh.", "Nếu đã có hồ sơ, mở hồ sơ đó thay vì tạo mới.", "Nếu chưa có, tạo hồ sơ với thông tin liên hệ đủ dùng.", "Sau khi lưu, kiểm lại tên và số điện thoại.", "Nếu phát hiện trùng, dừng lại và báo người phụ trách dữ liệu."],
          ["Search by name, phone, or parent.", "If a record exists, open it instead of creating a new one.", "If none exists, create a record with usable contact details.", "After saving, recheck name and phone.", "If duplicates appear, pause and inform the data owner."],
          ["按姓名、电话或家长搜索。", "如果已有资料，就打开它，不要新建。", "如果没有，创建包含可用联系方式的资料。", "保存后重新检查姓名和电话。", "如果发现重复，暂停并通知资料负责人。"],
          ["ค้นหาด้วยชื่อ เบอร์โทร หรือผู้ปกครอง", "ถ้ามีข้อมูลแล้ว ให้เปิดข้อมูลนั้นแทนการสร้างใหม่", "ถ้าไม่มี ให้สร้างข้อมูลพร้อมช่องทางติดต่อที่ใช้ได้", "หลังบันทึก ตรวจชื่อและเบอร์โทรอีกครั้ง", "ถ้าพบข้อมูลซ้ำ ให้หยุดและแจ้งผู้ดูแลข้อมูล"],
          ["Cari berdasarkan nama, telepon, atau orang tua.", "Jika data sudah ada, buka data itu bukan membuat baru.", "Jika belum ada, buat data dengan kontak yang bisa dipakai.", "Setelah simpan, cek ulang nama dan telepon.", "Jika ada duplikat, berhenti dan beri tahu pemilik data."],
          ["Cari berdasarkan nama, telefon atau ibu bapa.", "Jika data sudah ada, buka data itu bukan mencipta baru.", "Jika belum ada, cipta data dengan kontak yang boleh digunakan.", "Selepas simpan, semak semula nama dan telefon.", "Jika ada duplikat, berhenti dan beritahu pemilik data."],
        ),
        i18n(
          "Đừng tạo hồ sơ mới chỉ vì tìm lần đầu không thấy. Hãy thử thêm số điện thoại, tên phụ huynh hoặc cách viết khác của tên học viên trước khi tạo.",
          "Do not create a new record just because the first search finds nothing. Try phone number, parent name, or another spelling before creating.",
          "不要因为第一次搜索不到就马上新建。创建前先尝试电话号码、家长姓名或学员姓名的其他写法。",
          "อย่าสร้างข้อมูลใหม่เพียงเพราะค้นครั้งแรกไม่เจอ ให้ลองเบอร์โทร ชื่อผู้ปกครอง หรือการสะกดชื่อแบบอื่นก่อนสร้าง",
          "Jangan membuat data baru hanya karena pencarian pertama tidak menemukan hasil. Coba nomor telepon, nama orang tua, atau ejaan nama lain sebelum membuat.",
          "Jangan mencipta data baru hanya kerana carian pertama tidak menemukan hasil. Cuba nombor telefon, nama ibu bapa atau ejaan nama lain sebelum mencipta.",
        ),
      )],
      quiz: buildStudentQuiz(),
    },
    {
      slug: "reception-registrations-and-payment-confirmation",
      title: i18n("Đăng ký và xác nhận thanh toán", "Registrations and payment confirmation", "报名与付款确认", "การสมัครและยืนยันการชำระเงิน", "Pendaftaran dan konfirmasi pembayaran", "Pendaftaran dan pengesahan bayaran"),
      lessons: [lesson(
        "reception-registrations-and-payments",
        i18n("Chỉ xác nhận khi chứng từ khớp", "Confirm only when proof matches", "凭证一致才确认", "ยืนยันเมื่อหลักฐานตรงกันเท่านั้น", "Konfirmasi hanya saat bukti cocok", "Sahkan hanya apabila bukti padan"),
        "/admin/registrations",
        i18n(
          "Đăng ký là bước ghi nhận học viên sẽ học lớp hoặc gói nào. Thanh toán là phần nhạy cảm hơn, vì một lần xác nhận sai có thể làm sai doanh thu, sai quyền học và gây khó cho kế toán khi đối chiếu. Lễ tân không cần hiểu sổ sách phức tạp; chỉ cần nhớ ba điểm: đúng học viên, đúng số tiền, đúng chứng từ.",
          "Registration records which class or package a student will attend. Payment is more sensitive because a wrong confirmation can affect revenue, learning access, and accounting reconciliation. Reception does not need complex bookkeeping knowledge; remember three things: correct student, correct amount, correct proof.",
          "报名记录学员要学习哪个班级或套餐。付款更敏感，因为错误确认会影响收入、学习权限和会计核对。前台不需要懂复杂账务，只需记住三点：学员正确、金额正确、凭证正确。",
          "การสมัครคือการบันทึกว่านักเรียนจะเรียนคลาสหรือแพ็กเกจใด การชำระเงินละเอียดอ่อนกว่า เพราะยืนยันผิดครั้งเดียวอาจทำให้รายได้ผิด สิทธิ์เรียนผิด และบัญชีตรวจยาก พนักงานต้อนรับไม่ต้องรู้บัญชีซับซ้อน แค่จำสามเรื่อง: นักเรียนถูก ยอดเงินถูก หลักฐานถูก",
          "Pendaftaran mencatat siswa akan belajar di kelas atau paket mana. Pembayaran lebih sensitif karena konfirmasi salah dapat mengganggu pendapatan, akses belajar, dan rekonsiliasi akuntansi. Resepsionis tidak perlu paham pembukuan rumit; ingat tiga hal: siswa benar, nominal benar, bukti benar.",
          "Pendaftaran mencatat pelajar akan belajar kelas atau pakej mana. Bayaran lebih sensitif kerana pengesahan salah boleh mengganggu pendapatan, akses belajar dan padanan akaun. Penyambut tetamu tidak perlu faham pembukuan rumit; ingat tiga perkara: pelajar betul, jumlah betul, bukti betul.",
        ),
        i18n(
          "Kiểm học viên, lớp hoặc gói học, số tiền, người trả, hình thức thanh toán, chứng từ và trạng thái hiện tại. Nếu chứng từ mờ hoặc thiếu, chưa xác nhận.",
          "Check student, class or package, amount, payer, payment method, proof, and current status. If proof is unclear or missing, do not confirm yet.",
          "核对学员、班级或套餐、金额、付款人、付款方式、凭证和当前状态。凭证不清或缺失时，不要确认。",
          "ตรวจนักเรียน คลาสหรือแพ็กเกจ ยอดเงิน ผู้จ่าย วิธีชำระ หลักฐาน และสถานะปัจจุบัน หากหลักฐานไม่ชัดหรือขาด อย่าเพิ่งยืนยัน",
          "Cek siswa, kelas atau paket, nominal, pembayar, metode pembayaran, bukti, dan status saat ini. Jika bukti tidak jelas atau kurang, jangan konfirmasi dulu.",
          "Semak pelajar, kelas atau pakej, jumlah, pembayar, kaedah bayaran, bukti dan status semasa. Jika bukti tidak jelas atau kurang, jangan sahkan dahulu.",
        ),
        i18n(
          ["Mở danh sách đăng ký.", "Chọn đúng đơn của học viên.", "Đối chiếu số tiền với chứng từ.", "Kiểm người trả và nội dung chuyển khoản nếu có.", "Chỉ xác nhận khi thông tin đã khớp; nếu chưa, hỏi lại hoặc chuyển người phụ trách."],
          ["Open registrations.", "Select the correct student order.", "Match the amount with proof.", "Check payer and transfer message if any.", "Confirm only when details match; otherwise ask again or hand off."],
          ["打开报名列表。", "选择正确的学员订单。", "用凭证核对金额。", "检查付款人和转账备注。", "只有信息一致才确认；否则继续询问或转交。"],
          ["เปิดรายการสมัคร", "เลือกคำสั่งของนักเรียนให้ถูก", "เทียบยอดเงินกับหลักฐาน", "ตรวจผู้จ่ายและข้อความโอนถ้ามี", "ยืนยันเมื่อข้อมูลตรงกันเท่านั้น ถ้ายังไม่ตรงให้ถามเพิ่มหรือส่งต่อ"],
          ["Buka daftar pendaftaran.", "Pilih order siswa yang benar.", "Cocokkan nominal dengan bukti.", "Cek pembayar dan pesan transfer jika ada.", "Konfirmasi hanya saat detail cocok; jika belum, tanya lagi atau serahkan."],
          ["Buka senarai pendaftaran.", "Pilih pesanan pelajar yang betul.", "Padankan jumlah dengan bukti.", "Semak pembayar dan mesej pindahan jika ada.", "Sahkan hanya apabila butiran padan; jika belum, tanya lagi atau serahkan."],
        ),
        i18n(
          "Đừng xác nhận vì phụ huynh nói đã chuyển nhưng chưa có chứng từ rõ. Lời nói giúp mình biết cần kiểm, còn xác nhận phải dựa trên bằng chứng.",
          "Do not confirm only because a parent says money was sent without clear proof. The statement tells you to check; confirmation must rely on evidence.",
          "不要只因为家长说已付款但没有清楚凭证就确认。口头说明只是提醒要检查，确认必须基于证据。",
          "อย่ายืนยันเพียงเพราะผู้ปกครองบอกว่าโอนแล้วแต่ยังไม่มีหลักฐานชัด คำพูดช่วยให้รู้ว่าต้องตรวจ แต่การยืนยันต้องอิงหลักฐาน",
          "Jangan konfirmasi hanya karena orang tua berkata sudah transfer tanpa bukti jelas. Ucapan membantu kita tahu perlu cek, tetapi konfirmasi harus berdasarkan bukti.",
          "Jangan sahkan hanya kerana ibu bapa berkata sudah pindah tanpa bukti jelas. Ucapan membantu kita tahu perlu semak, tetapi pengesahan mesti berdasarkan bukti.",
        ),
      )],
      quiz: buildPaymentQuiz(),
    },
    {
      slug: "reception-moovpass-and-gate-issues",
      title: i18n("MoovPass và sự cố quét cổng", "MoovPass and gate scan issues", "MoovPass 与扫码问题", "MoovPass และปัญหาสแกนประตู", "MoovPass dan masalah scan gerbang", "MoovPass dan isu imbas pintu"),
      lessons: [lesson(
        "reception-moovpass-and-gate-issues",
        i18n("Kiểm hạn dùng và lịch sử trước khi kết luận", "Check expiry and history before concluding", "先查有效期和历史再判断", "ตรวจวันหมดอายุและประวัติก่อนสรุป", "Cek masa berlaku dan riwayat sebelum menyimpulkan", "Semak tempoh sah dan sejarah sebelum membuat kesimpulan"),
        "/admin/moovpass?tab=keys",
        i18n(
          "MoovPass thường được hỏi tại quầy vì phụ huynh muốn biết vì sao học viên vào cổng được hoặc không được. Cách xử lý dễ hiểu là không đoán lỗi ngay. Hãy kiểm MoovPass thuộc về ai, gói còn hạn không, buổi học có đúng không và lịch sử quét gần đây nói gì. Khi có đủ dấu vết, lễ tân mới biết nên giải thích cho phụ huynh hay chuyển cho người quản lý lớp.",
          "MoovPass questions often come to the desk because parents want to know why a student can or cannot enter. The simple approach is not to guess. Check who owns the MoovPass, whether it is still valid, whether the session is correct, and what recent scan history shows. With evidence, reception can explain or hand off to the class owner.",
          "MoovPass 问题常在柜台出现，因为家长想知道学员为什么能进或不能进。简单做法是不要马上猜原因。先检查 MoovPass 属于谁、是否仍有效、课次是否正确，以及最近扫码历史显示什么。有了依据后，前台才能解释或转交班级负责人。",
          "คำถามเรื่อง MoovPass มักมาที่เคาน์เตอร์ เพราะผู้ปกครองอยากรู้ว่าทำไมนักเรียนเข้าประตูได้หรือไม่ได้ วิธีง่ายคืออย่าเดาทันที ให้ตรวจว่า MoovPass เป็นของใคร ยังใช้ได้ไหม คาบเรียนถูกไหม และประวัติสแกนล่าสุดบอกอะไร เมื่อมีหลักฐาน พนักงานต้อนรับจึงอธิบายหรือส่งต่อผู้ดูแลคลาสได้",
          "Pertanyaan MoovPass sering datang ke meja depan karena orang tua ingin tahu mengapa siswa bisa atau tidak bisa masuk gerbang. Cara mudahnya adalah jangan menebak dulu. Cek pemilik MoovPass, apakah masih berlaku, apakah sesi benar, dan apa kata riwayat scan terbaru. Dengan bukti, resepsionis bisa menjelaskan atau menyerahkan ke pengelola kelas.",
          "Pertanyaan MoovPass sering datang ke kaunter kerana ibu bapa ingin tahu mengapa pelajar boleh atau tidak boleh masuk pintu. Cara mudah ialah jangan meneka dahulu. Semak pemilik MoovPass, sama ada masih sah, sama ada sesi betul dan apa kata sejarah imbas terbaru. Dengan bukti, penyambut tetamu boleh menjelaskan atau menyerahkan kepada pengurus kelas.",
        ),
        i18n(
          "Kiểm học viên, MoovPass đang dùng, hạn dùng, trạng thái, lớp hoặc buổi học liên quan và lịch sử quét. Với lỗi phức tạp, ghi lại thời điểm và thông báo hiển thị.",
          "Check student, active MoovPass, expiry, status, related class or session, and scan history. For complex issues, record time and the message shown.",
          "核对学员、正在使用的 MoovPass、有效期、状态、相关班级或课次，以及扫码历史。复杂问题要记录时间和显示信息。",
          "ตรวจนักเรียน MoovPass ที่ใช้ วันหมดอายุ สถานะ คลาสหรือคาบเรียนที่เกี่ยวข้อง และประวัติสแกน สำหรับปัญหาซับซ้อน ให้บันทึกเวลาและข้อความที่แสดง",
          "Cek siswa, MoovPass aktif, masa berlaku, status, kelas atau sesi terkait, dan riwayat scan. Untuk masalah rumit, catat waktu dan pesan yang muncul.",
          "Semak pelajar, MoovPass aktif, tempoh sah, status, kelas atau sesi berkaitan dan sejarah imbas. Untuk isu rumit, catat masa dan mesej yang muncul.",
        ),
        i18n(
          ["Tìm MoovPass của học viên.", "Kiểm hạn dùng và trạng thái.", "Mở lịch sử quét nếu có sự cố cổng.", "Đối chiếu với lớp hoặc buổi học hôm nay.", "Nếu lỗi nằm ngoài phần lễ tân, chuyển kèm thời điểm và nội dung lỗi."],
          ["Find the student's MoovPass.", "Check expiry and status.", "Open scan history for gate issues.", "Compare with today's class or session.", "If outside reception scope, hand off with time and error details."],
          ["找到学员的 MoovPass。", "检查有效期和状态。", "遇到闸机问题时打开扫码历史。", "与今天的班级或课次核对。", "如果超出前台范围，带上时间和错误内容转交。"],
          ["หา MoovPass ของนักเรียน", "ตรวจวันหมดอายุและสถานะ", "เปิดประวัติสแกนถ้ามีปัญหาประตู", "เทียบกับคลาสหรือคาบเรียนวันนี้", "ถ้าอยู่นอกขอบเขตต้อนรับ ให้ส่งต่อพร้อมเวลาและรายละเอียดข้อผิดพลาด"],
          ["Cari MoovPass siswa.", "Cek masa berlaku dan status.", "Buka riwayat scan jika ada masalah gerbang.", "Cocokkan dengan kelas atau sesi hari ini.", "Jika di luar cakupan resepsionis, serahkan dengan waktu dan detail error."],
          ["Cari MoovPass pelajar.", "Semak tempoh sah dan status.", "Buka sejarah imbas jika ada isu pintu.", "Padankan dengan kelas atau sesi hari ini.", "Jika di luar skop penyambut tetamu, serahkan dengan masa dan butiran ralat."],
        ),
        i18n(
          "Đừng tự sửa gói hoặc nói hệ thống lỗi khi chưa xem lịch sử. Phụ huynh cần câu trả lời có căn cứ, không phải phỏng đoán.",
          "Do not change a package or say the system is wrong before checking history. Parents need an evidence-based answer, not a guess.",
          "不要在查看历史前就修改套餐或说系统出错。家长需要有依据的回答，而不是猜测。",
          "อย่าแก้แพ็กเกจหรือบอกว่าระบบผิดก่อนดูประวัติ ผู้ปกครองต้องการคำตอบที่มีหลักฐาน ไม่ใช่การเดา",
          "Jangan mengubah paket atau mengatakan sistem salah sebelum melihat riwayat. Orang tua perlu jawaban berbasis bukti, bukan tebakan.",
          "Jangan mengubah pakej atau mengatakan sistem salah sebelum melihat sejarah. Ibu bapa perlukan jawapan berdasarkan bukti, bukan tekaan.",
        ),
      )],
      quiz: buildMoovPassQuiz(),
    },
    {
      slug: "reception-inbox-and-communication",
      title: i18n("Hộp yêu cầu và giao tiếp với phụ huynh", "Request inbox and parent communication", "请求箱与家长沟通", "กล่องคำขอและการสื่อสารกับผู้ปกครอง", "Kotak permintaan dan komunikasi orang tua", "Kotak permintaan dan komunikasi ibu bapa"),
      lessons: [lesson(
        "reception-inbox-and-parent-communication",
        i18n("Mỗi yêu cầu cần có trạng thái rõ", "Every request needs a clear status", "每个请求都需要清楚状态", "ทุกคำขอต้องมีสถานะชัดเจน", "Setiap permintaan perlu status jelas", "Setiap permintaan perlu status jelas"),
        "/admin/inbox",
        i18n(
          "Hộp yêu cầu là nơi lễ tân xem các việc khách hoặc phụ huynh gửi tới trung tâm. Điều quan trọng không phải là mở thật nhiều mục, mà là không để yêu cầu nào rơi vào trạng thái không ai biết đang ở đâu. Khi đọc một yêu cầu, hãy hiểu nguồn đến từ đâu, ai đang chờ phản hồi, nội dung cần gì và bước tiếp theo là gì.",
          "The request inbox is where reception sees what customers or parents send to the center. The goal is not opening many items; it is avoiding requests that nobody knows how to continue. When reading a request, understand the source, who is waiting, what is needed, and the next step.",
          "请求箱是前台查看客户或家长发给中心事项的地方。重点不是打开很多条，而是不要让任何请求变成没人知道进度。阅读请求时，要知道来源、谁在等回复、需要什么，以及下一步是什么。",
          "กล่องคำขอคือที่พนักงานต้อนรับดูเรื่องที่ลูกค้าหรือผู้ปกครองส่งถึงศูนย์ เป้าหมายไม่ใช่เปิดหลายรายการ แต่คือไม่ให้คำขอหลุดไปโดยไม่มีใครรู้ว่าต้องทำต่ออย่างไร เมื่ออ่านคำขอ ให้เข้าใจแหล่งที่มา ใครรอคำตอบ ต้องการอะไร และขั้นตอนถัดไปคืออะไร",
          "Kotak permintaan adalah tempat resepsionis melihat hal yang dikirim pelanggan atau orang tua ke pusat. Tujuannya bukan membuka banyak item, tetapi mencegah permintaan yang tidak jelas kelanjutannya. Saat membaca permintaan, pahami sumber, siapa yang menunggu, apa yang dibutuhkan, dan langkah berikutnya.",
          "Kotak permintaan ialah tempat penyambut tetamu melihat hal yang dihantar pelanggan atau ibu bapa ke pusat. Tujuannya bukan membuka banyak item, tetapi mencegah permintaan yang tidak jelas sambungannya. Semasa membaca permintaan, fahami sumber, siapa menunggu, apa diperlukan dan langkah seterusnya.",
        ),
        i18n(
          "Kiểm nguồn yêu cầu, tên người liên hệ, số điện thoại, nội dung, trạng thái hiện tại và người cần xử lý tiếp. Nếu trả lời ngoài hệ thống, ghi lại kết quả để ca sau biết.",
          "Check request source, contact name, phone, message, current status, and who should handle next. If replying outside the system, record the outcome for the next shift.",
          "检查请求来源、联系人姓名、电话、内容、当前状态和下一步处理人。如果在系统外回复，要记录结果，方便下一班了解。",
          "ตรวจแหล่งคำขอ ชื่อผู้ติดต่อ เบอร์โทร เนื้อหา สถานะปัจจุบัน และคนที่ต้องจัดการต่อ หากตอบนอกระบบ ให้บันทึกผลเพื่อให้กะถัดไปรู้",
          "Cek sumber permintaan, nama kontak, telepon, isi, status saat ini, dan siapa yang menangani berikutnya. Jika membalas di luar sistem, catat hasil untuk shift berikutnya.",
          "Semak sumber permintaan, nama kontak, telefon, isi, status semasa dan siapa yang mengendalikan seterusnya. Jika membalas di luar sistem, catat hasil untuk syif seterusnya.",
        ),
        i18n(
          ["Mở hộp yêu cầu đầu ca và trước khi hết ca.", "Đọc yêu cầu mới theo nguồn.", "Cập nhật trạng thái sau mỗi lần xử lý.", "Ghi lại điều đã hẹn với phụ huynh.", "Yêu cầu không thuộc lễ tân thì chuyển đúng người kèm nội dung."],
          ["Open the request inbox at shift start and before shift end.", "Read new requests by source.", "Update status after each handling step.", "Record what was promised to the parent.", "For out-of-scope requests, hand off with the message included."],
          ["开班和下班前打开请求箱。", "按来源阅读新请求。", "每次处理后更新状态。", "记录与家长约定的内容。", "不属于前台的请求，要带上内容转交正确人员。"],
          ["เปิดกล่องคำขอตอนเริ่มกะและก่อนจบกะ", "อ่านคำขอใหม่ตามแหล่งที่มา", "อัปเดตสถานะหลังจัดการแต่ละครั้ง", "บันทึกสิ่งที่นัดกับผู้ปกครอง", "คำขอที่ไม่ใช่งานต้อนรับ ให้ส่งต่อพร้อมเนื้อหา"],
          ["Buka kotak permintaan saat mulai shift dan sebelum selesai.", "Baca permintaan baru berdasarkan sumber.", "Perbarui status setelah tiap penanganan.", "Catat hal yang dijanjikan ke orang tua.", "Untuk permintaan di luar cakupan, serahkan dengan isi pesannya."],
          ["Buka kotak permintaan semasa mula syif dan sebelum selesai.", "Baca permintaan baru berdasarkan sumber.", "Kemas kini status selepas setiap kendalian.", "Catat hal yang dijanjikan kepada ibu bapa.", "Untuk permintaan di luar skop, serahkan bersama isi mesej."],
        ),
        i18n(
          "Đừng chỉ đọc rồi để nguyên trạng thái. Với lễ tân, một yêu cầu chưa cập nhật giống như một tờ giấy nhắn bị bỏ quên trên quầy.",
          "Do not read a request and leave the status unchanged. For reception, an unupdated request is like a note forgotten on the desk.",
          "不要只读请求却不更新状态。对前台来说，未更新的请求就像被遗忘在柜台上的纸条。",
          "อย่าอ่านคำขอแล้วปล่อยสถานะไว้เหมือนเดิม สำหรับพนักงานต้อนรับ คำขอที่ไม่อัปเดตเหมือนกระดาษโน้ตที่ถูกลืมบนเคาน์เตอร์",
          "Jangan hanya membaca permintaan lalu membiarkan status tetap sama. Bagi resepsionis, permintaan yang tidak diperbarui seperti catatan yang terlupa di meja depan.",
          "Jangan hanya membaca permintaan lalu membiarkan status sama. Bagi penyambut tetamu, permintaan yang tidak dikemas kini seperti nota yang terlupa di kaunter.",
        ),
      )],
      quiz: buildInboxQuiz(),
    },
    {
      slug: "reception-scope-boundaries-and-escalation",
      title: i18n("Ranh giới quyền và chuyển việc đúng người", "Scope boundaries and proper handoff", "职责边界与正确交接", "ขอบเขตงานและการส่งต่อที่ถูกต้อง", "Batas cakupan dan handoff yang tepat", "Sempadan skop dan serahan yang tepat"),
      lessons: [lesson(
        "reception-boundaries-and-escalation",
        i18n("Biết dừng đúng lúc cũng là làm tốt", "Knowing when to stop is good work", "知道何时停止也是好工作", "รู้ว่าเมื่อไรควรหยุดก็เป็นงานที่ดี", "Tahu kapan berhenti juga bagian dari kerja baik", "Tahu bila berhenti juga sebahagian kerja baik"),
        "/admin",
        i18n(
          "Lễ tân là điểm chạm đầu tiên nên thường nghe rất nhiều loại yêu cầu. Nhưng không phải yêu cầu nào cũng nên tự xử lý. Có việc thuộc học vụ như lịch lớp, việc thuộc kế toán như hóa đơn hoặc thanh toán phức tạp, việc thuộc quản lý như chính sách hoàn tiền hoặc khiếu nại. Làm đúng không phải là làm hết; làm đúng là biết phần nào mình xử lý được và phần nào cần chuyển đi với thông tin rõ ràng.",
          "Reception is the first touchpoint, so many different requests arrive there. Not every request should be handled by reception. Some belong to academic staff, such as class schedules; some belong to accounting, such as invoices or complex payments; some belong to management, such as refund policy or complaints. Doing well does not mean doing everything; it means knowing what to handle and what to hand off clearly.",
          "前台是第一个接触点，所以会收到很多类型的请求。但不是所有请求都应由前台处理。有些属于学务，例如课表；有些属于会计，例如发票或复杂付款；有些属于管理层，例如退款政策或投诉。做好不是把所有事都做完，而是知道哪些能处理，哪些要带着清楚信息转交。",
          "พนักงานต้อนรับเป็นจุดสัมผัสแรก จึงได้รับคำขอหลายแบบ แต่ไม่ใช่ทุกคำขอควรจัดการเอง บางเรื่องเป็นของวิชาการ เช่น ตารางคลาส บางเรื่องเป็นของบัญชี เช่น ใบแจ้งหนี้หรือการชำระเงินซับซ้อน บางเรื่องเป็นของผู้จัดการ เช่น นโยบายคืนเงินหรือข้อร้องเรียน ทำงานดีไม่ใช่ทำทุกอย่าง แต่คือรู้ว่าอะไรทำได้และอะไรต้องส่งต่อพร้อมข้อมูลชัด",
          "Resepsionis adalah titik kontak pertama, jadi banyak jenis permintaan datang ke sana. Tidak semua perlu ditangani sendiri. Ada yang milik akademik seperti jadwal kelas, ada yang milik akuntansi seperti invoice atau pembayaran rumit, ada yang milik manajemen seperti kebijakan refund atau komplain. Kerja baik bukan melakukan semuanya; kerja baik adalah tahu mana yang ditangani dan mana yang diserahkan jelas.",
          "Penyambut tetamu ialah titik kontak pertama, jadi banyak jenis permintaan datang ke situ. Tidak semua perlu dikendalikan sendiri. Ada yang milik akademik seperti jadual kelas, ada yang milik akaun seperti invois atau bayaran rumit, ada yang milik pengurusan seperti polisi refund atau aduan. Kerja baik bukan melakukan semuanya; kerja baik ialah tahu mana yang dikendalikan dan mana yang diserahkan jelas.",
        ),
        i18n(
          "Kiểm loại yêu cầu, người liên quan, hồ sơ hoặc đơn đăng ký liên quan, trạng thái hiện tại, bằng chứng đang có và bộ phận nên nhận tiếp.",
          "Check request type, person involved, related record or registration, current status, available evidence, and the team that should receive it.",
          "检查请求类型、相关人员、相关资料或报名、当前状态、已有证据，以及应接收的部门。",
          "ตรวจประเภทคำขอ คนที่เกี่ยวข้อง ข้อมูลหรือการสมัครที่เกี่ยวข้อง สถานะปัจจุบัน หลักฐานที่มี และทีมที่ควรรับต่อ",
          "Cek jenis permintaan, orang terkait, data atau pendaftaran terkait, status saat ini, bukti yang ada, dan tim penerima berikutnya.",
          "Semak jenis permintaan, orang berkaitan, data atau pendaftaran berkaitan, status semasa, bukti yang ada dan pasukan penerima seterusnya.",
        ),
        i18n(
          ["Xác định yêu cầu thuộc nhóm nào.", "Nếu trong phạm vi lễ tân, xử lý và cập nhật trạng thái.", "Nếu ngoài phạm vi, gom thông tin cần thiết.", "Chuyển cho đúng người hoặc đúng bộ phận.", "Theo dõi lại nếu phụ huynh vẫn đang chờ phản hồi."],
          ["Identify the request type.", "If it is in reception scope, handle it and update status.", "If outside scope, gather needed details.", "Hand off to the right person or team.", "Follow up if the parent is still waiting."],
          ["判断请求属于哪一类。", "如果在前台范围内，就处理并更新状态。", "如果超出范围，收集必要信息。", "转交给正确人员或部门。", "如果家长仍在等待，要继续跟进。"],
          ["ระบุว่าคำขออยู่ในกลุ่มใด", "ถ้าอยู่ในขอบเขตต้อนรับ ให้จัดการและอัปเดตสถานะ", "ถ้านอกขอบเขต ให้รวบรวมข้อมูลจำเป็น", "ส่งต่อให้คนหรือทีมที่ถูกต้อง", "ติดตามอีกครั้งถ้าผู้ปกครองยังรอคำตอบ"],
          ["Tentukan jenis permintaan.", "Jika dalam cakupan resepsionis, tangani dan perbarui status.", "Jika di luar cakupan, kumpulkan detail yang diperlukan.", "Serahkan ke orang atau tim yang tepat.", "Follow up jika orang tua masih menunggu respons."],
          ["Tentukan jenis permintaan.", "Jika dalam skop penyambut tetamu, kendalikan dan kemas kini status.", "Jika di luar skop, kumpulkan butiran diperlukan.", "Serahkan kepada orang atau pasukan yang tepat.", "Susuli jika ibu bapa masih menunggu respons."],
        ),
        i18n(
          "Đừng chuyển việc bằng câu quá chung như “chị xem giúp em”. Hãy chuyển kèm tên người, vấn đề, trạng thái và thứ cần quyết định để người nhận làm tiếp ngay.",
          "Do not hand off with a vague message like “please check this.” Include the person, issue, status, and decision needed so the receiver can continue.",
          "不要用“帮我看一下”这样笼统的话交接。要附上人员、问题、状态和需要决定的事项，让接收者能继续处理。",
          "อย่าส่งต่องานด้วยข้อความกว้าง ๆ เช่น “ช่วยดูหน่อย” ให้แนบชื่อคน ปัญหา สถานะ และสิ่งที่ต้องตัดสินใจ เพื่อให้ผู้รับทำต่อได้ทันที",
          "Jangan handoff dengan kalimat terlalu umum seperti “tolong cek ini”. Sertakan orang, masalah, status, dan keputusan yang dibutuhkan agar penerima bisa lanjut.",
          "Jangan serahan dengan ayat terlalu umum seperti “tolong semak ini”. Sertakan orang, isu, status dan keputusan diperlukan supaya penerima boleh sambung.",
        ),
      )],
      quiz: buildBoundaryQuiz(),
    },
  ];

  return course;
}
