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

function lesson(slug, title, practicePath, intro, focus, flow, avoid, durationSec = 420) {
  return { slug, title, lessonType: "ARTICLE", content: content(title, intro, focus, flow, avoid), practicePath, practiceLabel, durationSec };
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
  payroll: i18n("Tính lương nhân viên", "Calculate staff payroll", "计算员工工资", "คำนวณเงินเดือนพนักงาน", "Menghitung payroll staf", "Mengira payroll staf"),
  invoice: i18n("Xác nhận hóa đơn học phí", "Confirm tuition invoices", "确认学费发票", "ยืนยันใบแจ้งหนี้ค่าเรียน", "Mengonfirmasi invoice biaya belajar", "Mengesahkan invois yuran belajar"),
  sales: i18n("Chăm sóc khách tuyển sinh", "Follow admissions leads", "跟进招生客户", "ติดตามลูกค้ารับสมัครเรียน", "Menindaklanjuti lead penerimaan siswa", "Menindaklanjuti lead kemasukan pelajar"),
  recruitment: i18n("Tuyển nhân sự", "Recruit staff", "招聘人员", "รับสมัครพนักงาน", "Merekrut staf", "Merekrut staf"),
  guess: i18n("Đoán thông tin còn thiếu", "Guess missing information", "猜测缺少的信息", "เดาข้อมูลที่ขาด", "Menebak informasi yang kurang", "Meneka maklumat yang kurang"),
  delete: i18n("Xóa dữ liệu để làm lại", "Delete data and start over", "删除资料后重做", "ลบข้อมูลแล้วทำใหม่", "Menghapus data lalu mulai ulang", "Memadam data lalu mula semula"),
  password: i18n("Hỏi mật khẩu của phụ huynh", "Ask for a parent's password", "询问家长密码", "ขอรหัสผ่านผู้ปกครอง", "Meminta kata sandi orang tua", "Meminta kata laluan ibu bapa"),
  allCenters: i18n("Sửa dữ liệu của trung tâm khác", "Edit another center's data", "修改其他中心资料", "แก้ข้อมูลของศูนย์อื่น", "Mengubah data pusat lain", "Mengubah data pusat lain"),
};

const explain = {
  role: i18n(
    "Đáp án đúng giữ học vụ làm đúng phạm vi: chuẩn bị nội dung học, lớp, lịch, giáo viên và chất lượng học tập; việc ngoài phạm vi cần chuyển đúng bộ phận.",
    "The correct answer keeps academic work in scope: learning content, classes, schedules, teachers, and learning quality; other matters should be handed off.",
    "正确答案让教务保持在职责范围内：学习内容、班级、课表、教师和学习质量；其他事项应转交相应团队。",
    "คำตอบที่ถูกช่วยให้ฝ่ายวิชาการทำงานในขอบเขต: เนื้อหาการเรียน คลาส ตาราง ครู และคุณภาพการเรียน เรื่องอื่นควรส่งต่อทีมที่เหมาะสม",
    "Jawaban benar menjaga akademik sesuai cakupan: isi belajar, kelas, jadwal, guru, dan kualitas belajar; hal lain diserahkan ke tim tepat.",
    "Jawapan betul menjaga akademik dalam skop: kandungan belajar, kelas, jadual, guru dan kualiti belajar; perkara lain diserahkan kepada pasukan tepat.",
  ),
  program: i18n(
    "Đáp án đúng giúp cây học tập sạch: chương trình nói mục tiêu lớn, khóa học nói nội dung cụ thể, còn lớp là nơi học viên thật sự học.",
    "The correct answer keeps the learning structure clean: programs hold big goals, courses hold concrete content, and classes are where students study.",
    "正确答案让学习结构清楚：项目说明大目标，课程说明具体内容，班级是学生实际学习的地方。",
    "คำตอบที่ถูกทำให้โครงสร้างการเรียนชัด: โปรแกรมคือเป้าหมายใหญ่ คอร์สคือเนื้อหาเฉพาะ และคลาสคือที่นักเรียนเรียนจริง",
    "Jawaban benar menjaga struktur belajar rapi: program berisi tujuan besar, kursus berisi isi konkret, dan kelas tempat siswa belajar.",
    "Jawapan betul menjaga struktur belajar kemas: program berisi matlamat besar, kursus berisi kandungan khusus dan kelas ialah tempat pelajar belajar.",
  ),
  class: i18n(
    "Đáp án đúng giúp lớp chạy trơn tru: mở lớp đúng khóa, nhập đủ thông tin, xếp lịch rõ và kiểm tra xung đột trước khi lưu.",
    "The correct answer keeps classes running smoothly: open the class under the right course, fill enough details, schedule clearly, and check conflicts before saving.",
    "正确答案让班级顺利运行：在正确课程下开班，填写足够信息，清楚排课，并在保存前检查冲突。",
    "คำตอบที่ถูกช่วยให้คลาสดำเนินราบรื่น: เปิดคลาสใต้คอร์สที่ถูก ใส่ข้อมูลครบ จัดตารางชัด และตรวจชนกันก่อนบันทึก",
    "Jawaban benar membuat kelas berjalan lancar: buka kelas pada kursus tepat, isi detail cukup, jadwalkan jelas, dan cek bentrok sebelum simpan.",
    "Jawapan betul membuat kelas berjalan lancar: buka kelas pada kursus tepat, isi butiran cukup, jadualkan jelas dan semak pertindihan sebelum simpan.",
  ),
  teacher: i18n(
    "Đáp án đúng giúp phân công giáo viên có trách nhiệm: kiểm người, lớp, thời gian và bàn giao rõ khi giáo viên thiếu hoặc trùng lịch.",
    "The correct answer makes teacher assignment responsible: check teacher, class, time, and hand off clearly when teachers are missing or overlapping.",
    "正确答案让教师安排更负责：确认教师、班级、时间，并在缺教师或时间冲突时清楚交接。",
    "คำตอบที่ถูกทำให้การมอบหมายครูรับผิดชอบได้: ตรวจครู คลาส เวลา และส่งต่อให้ชัดเมื่อครูขาดหรือเวลาชนกัน",
    "Jawaban benar membuat penugasan guru bertanggung jawab: cek guru, kelas, waktu, dan serahkan jelas saat guru kurang atau jadwal bentrok.",
    "Jawapan betul membuat penugasan guru bertanggungjawab: semak guru, kelas, masa dan serahkan jelas apabila guru kurang atau jadual bertindih.",
  ),
  lesson: i18n(
    "Đáp án đúng giúp bài học dễ dạy: nội dung rõ, tài liệu đúng, thứ tự hợp lý và không xóa nhầm phần đang dùng.",
    "The correct answer makes lessons teachable: clear content, correct materials, sensible order, and no accidental deletion of active content.",
    "正确答案让课节更容易教学：内容清楚、资料正确、顺序合理，并避免误删正在使用的内容。",
    "คำตอบที่ถูกทำให้บทเรียนสอนได้ง่าย: เนื้อหาชัด เอกสารถูก ลำดับเหมาะสม และไม่ลบส่วนที่กำลังใช้งานผิดพลาด",
    "Jawaban benar membuat pelajaran mudah diajar: isi jelas, materi tepat, urutan masuk akal, dan tidak salah menghapus bagian aktif.",
    "Jawapan betul membuat pelajaran mudah diajar: kandungan jelas, bahan tepat, susunan masuk akal dan tidak tersalah padam bahagian aktif.",
  ),
  import: i18n(
    "Đáp án đúng giúp nhập dữ liệu ít lỗi: kiểm mẫu, kiểm cột, thử một phần nhỏ và rà lại kết quả trước khi dùng rộng.",
    "The correct answer reduces import mistakes: check the template, columns, a small sample, and the result before wide use.",
    "正确答案减少导入错误：检查模板、栏位、小样本和结果，然后再大范围使用。",
    "คำตอบที่ถูกลดข้อผิดพลาดตอนนำเข้า: ตรวจแม่แบบ คอลัมน์ ตัวอย่างเล็ก ๆ และผลลัพธ์ก่อนใช้กว้าง",
    "Jawaban benar mengurangi salah impor: cek template, kolom, contoh kecil, dan hasil sebelum dipakai luas.",
    "Jawapan betul mengurangkan salah import: semak templat, lajur, contoh kecil dan hasil sebelum digunakan luas.",
  ),
  quality: i18n(
    "Đáp án đúng giúp theo dõi chất lượng học tập: đọc đúng học viên, đúng lớp, đúng nhận xét và gửi thông báo đúng người.",
    "The correct answer supports learning quality: read the right student, class, comments, and send notices to the right people.",
    "正确答案支持学习质量跟进：查看正确学生、班级、评价，并把通知发送给正确对象。",
    "คำตอบที่ถูกช่วยติดตามคุณภาพการเรียน: อ่านนักเรียน คลาส ความเห็นให้ถูก และส่งประกาศถึงคนที่ถูก",
    "Jawaban benar mendukung kualitas belajar: baca siswa, kelas, komentar yang tepat, dan kirim pemberitahuan ke orang tepat.",
    "Jawapan betul menyokong kualiti belajar: baca pelajar, kelas, komen yang tepat dan hantar notis kepada orang tepat.",
  ),
};

function buildRoleQuiz() {
  return { questions: [
    question(i18n("Công việc chính của Học vụ là gì?", "What is the main work of Academic?", "教务的主要工作是什么？", "งานหลักของฝ่ายวิชาการคืออะไร?", "Apa pekerjaan utama akademik?", "Apa kerja utama akademik?"), i18n("Chuẩn bị nội dung học, lớp, lịch, giáo viên và chất lượng học tập", "Prepare learning content, classes, schedules, teachers, and learning quality", "准备学习内容、班级、课表、教师和学习质量", "เตรียมเนื้อหาเรียน คลาส ตาราง ครู และคุณภาพการเรียน", "Menyiapkan isi belajar, kelas, jadwal, guru, dan kualitas belajar", "Menyediakan kandungan belajar, kelas, jadual, guru dan kualiti belajar"), wrong.payroll, wrong.sales, wrong.invoice, explain.role),
    question(i18n("Việc nào không nên đưa vào khóa Học vụ?", "Which work should not be taught as Academic work?", "哪项不应作为教务工作来教？", "งานใดไม่ควรสอนเป็นงานฝ่ายวิชาการ?", "Pekerjaan mana tidak perlu diajarkan sebagai kerja akademik?", "Kerja mana tidak patut diajar sebagai kerja akademik?"), i18n("Tính lương, xác nhận học phí hoặc chăm sóc khách tuyển sinh", "Payroll, tuition confirmation, or admissions lead follow-up", "工资、学费确认或招生客户跟进", "เงินเดือน การยืนยันค่าเรียน หรือการติดตามลูกค้ารับสมัคร", "Payroll, konfirmasi biaya belajar, atau follow-up penerimaan siswa", "Payroll, pengesahan yuran belajar atau follow-up kemasukan pelajar"), i18n("Quản lý khóa học", "Manage courses", "管理课程", "จัดการคอร์ส", "Mengelola kursus", "Mengurus kursus"), i18n("Xếp lịch lớp", "Schedule classes", "安排班级课表", "จัดตารางคลาส", "Menjadwalkan kelas", "Menjadualkan kelas"), i18n("Theo dõi chất lượng học tập", "Follow learning quality", "跟进学习质量", "ติดตามคุณภาพการเรียน", "Mengikuti kualitas belajar", "Mengikuti kualiti belajar"), explain.role),
    question(i18n("Khi thấy dữ liệu lớp không đúng, Học vụ nên làm gì trước?", "When class data looks wrong, what should Academic do first?", "班级资料看起来不对时，教务应先做什么？", "เมื่อข้อมูลคลาสดูไม่ถูก ฝ่ายวิชาการควรทำอะไรก่อน?", "Saat data kelas terlihat salah, apa yang akademik lakukan dulu?", "Apabila data kelas kelihatan salah, apa yang akademik buat dahulu?"), i18n("Kiểm lớp, khóa, lịch và ghi chú trước khi sửa", "Check class, course, schedule, and notes before editing", "修改前检查班级、课程、课表和备注", "ตรวจก่อนแก้: คลาส คอร์ส ตาราง และหมายเหตุ", "Cek kelas, kursus, jadwal, dan catatan sebelum mengubah", "Semak kelas, kursus, jadual dan nota sebelum mengubah"), wrong.delete, wrong.guess, wrong.allCenters, explain.role),
    question(i18n("Thông tin bàn giao cho bộ phận khác nên có gì?", "What should a handoff to another team include?", "转交其他团队时应包含什么？", "การส่งต่องานให้ทีมอื่นควรมีอะไร?", "Apa yang perlu ada saat menyerahkan ke tim lain?", "Apa yang perlu ada semasa menyerahkan kepada pasukan lain?"), i18n("Tên lớp, người liên quan, vấn đề và bước cần xử lý tiếp", "Class name, people involved, issue, and next needed step", "班级名称、相关人员、问题和下一步", "ชื่อคลาส คนที่เกี่ยวข้อง ปัญหา และขั้นตอนถัดไป", "Nama kelas, orang terkait, masalah, dan langkah berikutnya", "Nama kelas, orang berkaitan, isu dan langkah seterusnya"), wrong.password, wrong.guess, wrong.delete, explain.role),
    question(i18n("Học vụ có nên tự sửa mọi dữ liệu của trung tâm khác không?", "Should Academic edit data from other centers freely?", "教务可以随意修改其他中心资料吗？", "ฝ่ายวิชาการควรแก้ข้อมูลศูนย์อื่นเองไหม?", "Apakah akademik boleh bebas mengubah data pusat lain?", "Adakah akademik boleh bebas mengubah data pusat lain?"), i18n("Không, chỉ làm trong phạm vi được phân công", "No, work only within assigned scope", "不可以，只处理分配范围内的资料", "ไม่ควร ทำเฉพาะขอบเขตที่ได้รับมอบหมาย", "Tidak, kerjakan hanya dalam cakupan tugas", "Tidak, urus hanya dalam skop tugas"), wrong.allCenters, wrong.guess, wrong.delete, explain.role),
    question(i18n("Mục tiêu của học vụ khi dùng hệ thống là gì?", "What is Academic's goal when using the system?", "教务使用系统的目标是什么？", "เป้าหมายของฝ่ายวิชาการเมื่อใช้ระบบคืออะไร?", "Apa tujuan akademik memakai sistem?", "Apa matlamat akademik menggunakan sistem?"), i18n("Để lớp học diễn ra đúng kế hoạch và có dữ liệu rõ", "Classes run as planned and data stays clear", "让班级按计划运行且资料清楚", "ให้คลาสเดินตามแผนและข้อมูลชัดเจน", "Kelas berjalan sesuai rencana dan data tetap jelas", "Kelas berjalan ikut rancangan dan data tetap jelas"), wrong.sales, wrong.payroll, wrong.invoice, explain.role),
  ] };
}

function buildProgramQuiz() {
  return { questions: [
    question(i18n("Chương trình dùng để mô tả điều gì?", "What does a program describe?", "项目用来说明什么？", "โปรแกรมใช้อธิบายอะไร?", "Program menjelaskan apa?", "Program menerangkan apa?"), i18n("Mục tiêu học lớn và nhóm khóa học liên quan", "Big learning goal and related courses", "大的学习目标和相关课程", "เป้าหมายการเรียนใหญ่และคอร์สที่เกี่ยวข้อง", "Tujuan belajar besar dan kursus terkait", "Matlamat belajar besar dan kursus berkaitan"), wrong.invoice, wrong.payroll, wrong.sales, explain.program),
    question(i18n("Khóa học nên chứa thông tin nào?", "What should a course contain?", "课程应包含什么信息？", "คอร์สควรมีข้อมูลใด?", "Kursus sebaiknya berisi apa?", "Kursus patut mengandungi apa?"), i18n("Tên khóa, mô tả, nội dung học và điều kiện phù hợp", "Course name, description, learning content, and suitable conditions", "课程名称、说明、学习内容和适用条件", "ชื่อคอร์ส คำอธิบาย เนื้อหาเรียน และเงื่อนไขที่เหมาะสม", "Nama kursus, deskripsi, isi belajar, dan kondisi yang sesuai", "Nama kursus, penerangan, kandungan belajar dan syarat sesuai"), wrong.password, wrong.recruitment, wrong.payroll, explain.program),
    question(i18n("Trước khi tạo khóa mới, Học vụ nên kiểm gì?", "Before creating a new course, what should Academic check?", "创建新课程前，教务应检查什么？", "ก่อนสร้างคอร์สใหม่ ฝ่ายวิชาการควรตรวจอะไร?", "Sebelum membuat kursus baru, apa yang akademik cek?", "Sebelum mencipta kursus baru, apa yang akademik semak?"), i18n("Đã có chương trình đúng và khóa trùng hay chưa", "Whether the right program exists and whether a duplicate course exists", "是否已有正确项目以及是否有重复课程", "มีโปรแกรมที่ถูกต้องแล้วหรือยัง และมีคอร์สซ้ำหรือไม่", "Apakah program tepat sudah ada dan apakah kursus duplikat ada", "Sama ada program tepat sudah ada dan sama ada kursus duplikat wujud"), wrong.guess, wrong.delete, wrong.invoice, explain.program),
    question(i18n("Nếu tên khóa quá mơ hồ, rủi ro là gì?", "What is the risk of a vague course name?", "课程名称太模糊有什么风险？", "ชื่อคอร์สที่คลุมเครือมีความเสี่ยงอะไร?", "Apa risiko nama kursus yang terlalu samar?", "Apa risiko nama kursus terlalu kabur?"), i18n("Tư vấn, xếp lớp và phụ huynh đều dễ hiểu nhầm", "Advising, class placement, and families may misunderstand", "咨询、分班和家长都容易误解", "ที่ปรึกษา การจัดคลาส และครอบครัวอาจเข้าใจผิด", "Konsultasi, penempatan kelas, dan keluarga mudah salah paham", "Konsultasi, penempatan kelas dan keluarga mudah salah faham"), wrong.payroll, wrong.password, wrong.recruitment, explain.program),
    question(i18n("Khóa học và lớp học khác nhau thế nào?", "How are a course and a class different?", "课程和班级有什么不同？", "คอร์สกับคลาสต่างกันอย่างไร?", "Apa beda kursus dan kelas?", "Apa beza kursus dan kelas?"), i18n("Khóa là nội dung; lớp là nhóm học viên học nội dung đó", "A course is content; a class is the student group studying it", "课程是内容，班级是学习该内容的学生组", "คอร์สคือเนื้อหา คลาสคือกลุ่มนักเรียนที่เรียนเนื้อหานั้น", "Kursus adalah isi; kelas adalah kelompok siswa yang belajar isi itu", "Kursus ialah kandungan; kelas ialah kumpulan pelajar yang belajar kandungan itu"), wrong.invoice, wrong.sales, wrong.payroll, explain.program),
    question(i18n("Sau khi sửa chương trình hoặc khóa, nên kiểm lại gì?", "After editing a program or course, what should be rechecked?", "修改项目或课程后应复查什么？", "หลังแก้โปรแกรมหรือคอร์ส ควรตรวจซ้ำอะไร?", "Setelah mengubah program atau kursus, apa yang dicek ulang?", "Selepas mengubah program atau kursus, apa yang disemak semula?"), i18n("Tên, mô tả, trạng thái và lớp đang dùng nội dung đó", "Name, description, status, and classes using that content", "名称、说明、状态以及正在使用该内容的班级", "ชื่อ คำอธิบาย สถานะ และคลาสที่ใช้เนื้อหานั้น", "Nama, deskripsi, status, dan kelas yang memakai isi itu", "Nama, penerangan, status dan kelas yang menggunakan kandungan itu"), wrong.delete, wrong.guess, wrong.password, explain.program),
  ] };
}

function buildClassQuiz() {
  return { questions: [
    question(i18n("Lớp học dùng để quản lý điều gì?", "What does a class manage?", "班级用来管理什么？", "คลาสใช้จัดการอะไร?", "Kelas mengelola apa?", "Kelas mengurus apa?"), i18n("Nhóm học viên, lịch học, giáo viên và tiến độ học", "Student group, schedule, teacher, and learning progress", "学生组、课表、教师和学习进度", "กลุ่มนักเรียน ตาราง ครู และความคืบหน้าการเรียน", "Kelompok siswa, jadwal, guru, dan progres belajar", "Kumpulan pelajar, jadual, guru dan progres belajar"), wrong.payroll, wrong.invoice, wrong.recruitment, explain.class),
    question(i18n("Trước khi mở lớp mới, cần kiểm tra gì?", "Before opening a new class, what should be checked?", "开新班前应检查什么？", "ก่อนเปิดคลาสใหม่ต้องตรวจอะไร?", "Sebelum membuka kelas baru, apa yang dicek?", "Sebelum membuka kelas baru, apa yang disemak?"), i18n("Đúng khóa học, số lượng học viên, thời gian và giáo viên dự kiến", "Correct course, student count, time, and planned teacher", "正确课程、学生人数、时间和预计教师", "คอร์สถูก จำนวนเรียน เวลา และครูที่วางไว้", "Kursus tepat, jumlah siswa, waktu, dan guru rencana", "Kursus tepat, bilangan pelajar, masa dan guru dirancang"), wrong.guess, wrong.password, wrong.sales, explain.class),
    question(i18n("Khi xếp lịch, điều nào quan trọng nhất?", "When scheduling, what matters most?", "排课时最重要的是什么？", "ตอนจัดตาราง สิ่งสำคัญที่สุดคืออะไร?", "Saat menjadwalkan, apa yang paling penting?", "Semasa menjadualkan, apa yang paling penting?"), i18n("Đúng lớp, đúng thời gian và không trùng lịch quan trọng", "Correct class, correct time, and no important overlap", "班级正确、时间正确，并避免重要冲突", "คลาสถูก เวลาใช่ และไม่ชนกับตารางสำคัญ", "Kelas tepat, waktu tepat, dan tidak bentrok penting", "Kelas tepat, masa tepat dan tidak bertindih penting"), wrong.recruitment, wrong.invoice, wrong.payroll, explain.class),
    question(i18n("Nếu phụ huynh báo lịch bị sai, Học vụ nên làm gì?", "If a parent reports a wrong schedule, what should Academic do?", "家长反馈课表错误时，教务应怎么做？", "ถ้าผู้ปกครองแจ้งว่าตารางผิด ฝ่ายวิชาการควรทำอย่างไร?", "Jika orang tua melaporkan jadwal salah, apa yang akademik lakukan?", "Jika ibu bapa melaporkan jadual salah, apa yang akademik buat?"), i18n("Đối chiếu tên con, lớp, ngày giờ rồi mới chỉnh", "Compare child, class, date, and time before editing", "核对孩子、班级、日期和时间后再修改", "เทียบชื่อบุตร คลาส วันเวลา แล้วจึงแก้", "Cocokkan anak, kelas, tanggal, dan waktu sebelum mengubah", "Padankan anak, kelas, tarikh dan masa sebelum mengubah"), wrong.guess, wrong.delete, wrong.password, explain.class),
    question(i18n("Không nên làm gì khi lớp bị trùng lịch?", "What should not be done when a class overlaps?", "班级时间冲突时不应做什么？", "เมื่อคลาสตารางชนกัน ไม่ควรทำอะไร?", "Apa yang tidak boleh dilakukan saat kelas bentrok?", "Apa yang tidak patut dibuat apabila kelas bertindih?"), i18n("Bỏ qua cảnh báo và lưu cho xong", "Ignore the warning and save anyway", "忽略提醒直接保存", "ข้ามคำเตือนแล้วบันทึกให้จบ", "Mengabaikan peringatan dan tetap simpan", "Mengabaikan amaran dan tetap simpan"), i18n("Kiểm tra giáo viên", "Check the teacher", "检查教师", "ตรวจครู", "Cek guru", "Semak guru"), i18n("Kiểm tra phòng hoặc giờ", "Check room or time", "检查教室或时间", "ตรวจห้องหรือเวลา", "Cek ruang atau waktu", "Semak bilik atau masa"), i18n("Báo người phụ trách", "Notify the responsible person", "通知负责人", "แจ้งผู้รับผิดชอบ", "Beri tahu penanggung jawab", "Beritahu penanggungjawab"), explain.class),
    question(i18n("Sau khi tạo lịch, nên kiểm lại ở đâu?", "After creating a schedule, where should it be rechecked?", "创建课表后应在哪里复查？", "หลังสร้างตาราง ควรตรวจซ้ำที่ไหน?", "Setelah membuat jadwal, di mana dicek ulang?", "Selepas membuat jadual, di mana disemak semula?"), i18n("Trong danh sách lịch hoặc màn hình lớp liên quan", "In the schedule list or related class screen", "在课表列表或相关班级页面", "ในรายการตารางหรือหน้าคลาสที่เกี่ยวข้อง", "Di daftar jadwal atau layar kelas terkait", "Dalam senarai jadual atau skrin kelas berkaitan"), wrong.sales, wrong.payroll, wrong.invoice, explain.class),
  ] };
}

function buildTeacherQuiz() {
  return { questions: [
    question(i18n("Phân công giáo viên cần dựa trên thông tin nào?", "Teacher assignment should be based on what information?", "安排教师应依据哪些信息？", "การมอบหมายครูควรอิงข้อมูลใด?", "Penugasan guru perlu berdasar informasi apa?", "Penugasan guru perlu berdasarkan maklumat apa?"), i18n("Đúng giáo viên, đúng lớp, đúng thời gian và năng lực phù hợp", "Correct teacher, class, time, and suitable ability", "教师、班级、时间正确，并能力匹配", "ครูถูก คลาสถูก เวลาใช่ และความสามารถเหมาะ", "Guru tepat, kelas tepat, waktu tepat, dan kemampuan sesuai", "Guru tepat, kelas tepat, masa tepat dan kemampuan sesuai"), wrong.payroll, wrong.invoice, wrong.sales, explain.teacher),
    question(i18n("Nếu chưa có giáo viên phù hợp, Học vụ nên làm gì?", "If no suitable teacher is available, what should Academic do?", "如果没有合适教师，教务应怎么做？", "ถ้ายังไม่มีครูเหมาะสม ฝ่ายวิชาการควรทำอย่างไร?", "Jika belum ada guru yang sesuai, apa yang akademik lakukan?", "Jika belum ada guru sesuai, apa yang akademik buat?"), i18n("Ghi rõ nhu cầu lớp và báo người phụ trách phân bổ", "Record the class need and notify the person in charge", "记录班级需求并通知负责人安排", "จดความต้องการของคลาสและแจ้งผู้รับผิดชอบจัดสรร", "Catat kebutuhan kelas dan beri tahu penanggung jawab", "Catat keperluan kelas dan beritahu penanggungjawab"), wrong.guess, wrong.delete, wrong.password, explain.teacher),
    question(i18n("Trước khi đổi giáo viên của lớp, cần kiểm tra gì?", "Before changing a class teacher, what should be checked?", "更换班级教师前应检查什么？", "ก่อนเปลี่ยนครูของคลาส ต้องตรวจอะไร?", "Sebelum mengganti guru kelas, apa yang dicek?", "Sebelum menukar guru kelas, apa yang disemak?"), i18n("Lịch hiện tại, buổi đã học và thông tin cần bàn giao", "Current schedule, completed sessions, and handover notes", "当前课表、已上课次和交接信息", "ตารางปัจจุบัน คาบที่เรียนแล้ว และข้อมูลส่งต่อ", "Jadwal saat ini, sesi selesai, dan catatan serah terima", "Jadual semasa, sesi selesai dan nota serahan"), wrong.invoice, wrong.recruitment, wrong.payroll, explain.teacher),
    question(i18n("Thông tin bàn giao cho giáo viên mới nên có gì?", "What should be handed to a new teacher?", "应向新教师交接什么信息？", "ควรส่งข้อมูลอะไรให้ครูใหม่?", "Apa yang diserahkan ke guru baru?", "Apa yang diserahkan kepada guru baru?"), i18n("Mục tiêu lớp, tiến độ, học viên cần chú ý và buổi tiếp theo", "Class goal, progress, students needing attention, and next session", "班级目标、进度、需关注学生和下一课次", "เป้าหมายคลาส ความคืบหน้า นักเรียนที่ต้องดูแล และคาบถัดไป", "Tujuan kelas, progres, siswa yang perlu diperhatikan, dan sesi berikutnya", "Matlamat kelas, progres, pelajar perlu perhatian dan sesi seterusnya"), wrong.password, wrong.invoice, wrong.sales, explain.teacher),
    question(i18n("Phân công sai giáo viên có thể gây hậu quả gì?", "What can wrong teacher assignment cause?", "教师安排错误可能造成什么后果？", "การมอบหมายครูผิดอาจทำให้เกิดอะไร?", "Apa akibat penugasan guru yang salah?", "Apa akibat penugasan guru salah?"), i18n("Lịch rối, phụ huynh hiểu sai và giáo viên không chuẩn bị kịp", "Confused schedule, family misunderstanding, and poor preparation", "课表混乱、家长误解和教师准备不足", "ตารางสับสน ครอบครัวเข้าใจผิด และครูเตรียมไม่ทัน", "Jadwal kacau, keluarga salah paham, dan guru tidak siap", "Jadual keliru, keluarga salah faham dan guru tidak sempat bersedia"), wrong.payroll, wrong.recruitment, wrong.delete, explain.teacher),
    question(i18n("Sau khi phân công, Học vụ nên kiểm lại gì?", "After assignment, what should Academic recheck?", "安排后教务应复查什么？", "หลังมอบหมายแล้ว ฝ่ายวิชาการควรตรวจซ้ำอะไร?", "Setelah penugasan, apa yang akademik cek ulang?", "Selepas penugasan, apa yang akademik semak semula?"), i18n("Giáo viên đã hiện đúng trong lớp và lịch liên quan", "The teacher appears correctly in the class and related schedule", "教师在班级和相关课表中显示正确", "ครูแสดงถูกในคลาสและตารางที่เกี่ยวข้อง", "Guru tampil benar di kelas dan jadwal terkait", "Guru terpapar betul dalam kelas dan jadual berkaitan"), wrong.guess, wrong.payroll, wrong.invoice, explain.teacher),
  ] };
}

function buildLessonQuiz() {
  return { questions: [
    question(i18n("Bài học trong khóa nên giúp giáo viên điều gì?", "What should course lessons help teachers do?", "课程课节应帮助教师做什么？", "บทเรียนในคอร์สควรช่วยครูเรื่องอะไร?", "Pelajaran dalam kursus membantu guru apa?", "Pelajaran dalam kursus membantu guru apa?"), i18n("Biết dạy nội dung nào và chuẩn bị tài liệu gì", "Know what to teach and what materials to prepare", "知道教什么内容和准备哪些资料", "รู้ว่าจะสอนอะไรและเตรียมเอกสารใด", "Tahu materi yang diajar dan bahan yang disiapkan", "Tahu bahan diajar dan bahan disediakan"), wrong.invoice, wrong.payroll, wrong.recruitment, explain.lesson),
    question(i18n("Trước khi sửa bài học, cần kiểm gì?", "Before editing a lesson, what should be checked?", "修改课节前应检查什么？", "ก่อนแก้บทเรียน ต้องตรวจอะไร?", "Sebelum mengubah pelajaran, apa yang dicek?", "Sebelum mengubah pelajaran, apa yang disemak?"), i18n("Đúng khóa, đúng bài, nội dung đang dùng và tài liệu liên quan", "Correct course, lesson, active content, and related materials", "正确课程、课节、正在使用的内容和相关资料", "คอร์สถูก บทถูก เนื้อหาที่ใช้อยู่ และเอกสารที่เกี่ยวข้อง", "Kursus tepat, pelajaran tepat, isi aktif, dan materi terkait", "Kursus tepat, pelajaran tepat, kandungan aktif dan bahan berkaitan"), wrong.guess, wrong.delete, wrong.password, explain.lesson),
    question(i18n("Tài liệu đính kèm nên được đặt thế nào?", "How should attached materials be prepared?", "附件资料应如何准备？", "เอกสารแนบควรเตรียมอย่างไร?", "Bagaimana bahan lampiran disiapkan?", "Bagaimana bahan lampiran disediakan?"), i18n("Tên rõ, đúng bài và dễ nhận biết khi giáo viên mở", "Clear name, correct lesson, and easy for teachers to recognize", "名称清楚、对应正确课节，教师容易识别", "ชื่อชัด ตรงบท และครูเปิดแล้วรู้ทันที", "Nama jelas, sesuai pelajaran, dan mudah dikenali guru", "Nama jelas, sesuai pelajaran dan mudah dikenali guru"), wrong.invoice, wrong.payroll, wrong.sales, explain.lesson),
    question(i18n("Khi muốn xóa bài học, cách an toàn là gì?", "When deleting a lesson, what is the safe approach?", "要删除课节时，安全做法是什么？", "เมื่อต้องการลบบทเรียน วิธีปลอดภัยคืออะไร?", "Saat ingin menghapus pelajaran, cara aman apa?", "Apabila mahu memadam pelajaran, cara selamat apa?"), i18n("Đọc xác nhận và chắc chắn bài không còn cần dùng", "Read confirmation and make sure it is no longer needed", "阅读确认，并确定该课节不再需要", "อ่านคำยืนยันและแน่ใจว่าไม่ต้องใช้บทนั้นแล้ว", "Baca konfirmasi dan pastikan tidak diperlukan lagi", "Baca pengesahan dan pastikan tidak diperlukan lagi"), wrong.delete, wrong.guess, wrong.password, explain.lesson),
    question(i18n("Bài học quá dài và không chia ý rõ gây vấn đề gì?", "What problem comes from a lesson that is too long and unclear?", "课节太长且不清楚会造成什么问题？", "บทเรียนยาวเกินและไม่แบ่งชัดทำให้เกิดปัญหาอะไร?", "Apa masalah dari pelajaran terlalu panjang dan tidak jelas?", "Apa masalah daripada pelajaran terlalu panjang dan tidak jelas?"), i18n("Giáo viên khó chuẩn bị và học viên khó theo kịp", "Teachers struggle to prepare and students struggle to follow", "教师难以准备，学生难以跟上", "ครูเตรียมยากและนักเรียนตามยาก", "Guru sulit menyiapkan dan siswa sulit mengikuti", "Guru sukar menyediakan dan pelajar sukar mengikuti"), wrong.payroll, wrong.invoice, wrong.recruitment, explain.lesson),
    question(i18n("Sau khi cập nhật tài liệu, nên báo ai?", "After updating materials, who should be informed?", "更新资料后应通知谁？", "หลังอัปเดตเอกสาร ควรแจ้งใคร?", "Setelah memperbarui materi, siapa yang diberi tahu?", "Selepas mengemas kini bahan, siapa yang diberitahu?"), i18n("Giáo viên hoặc lớp đang dùng tài liệu đó", "Teachers or classes using those materials", "正在使用这些资料的教师或班级", "ครูหรือคลาสที่ใช้เอกสารนั้น", "Guru atau kelas yang memakai materi itu", "Guru atau kelas yang menggunakan bahan itu"), wrong.payroll, wrong.sales, wrong.invoice, explain.lesson),
  ] };
}

function buildImportQuiz() {
  return { questions: [
    question(i18n("Trước khi import dữ liệu, bước đầu tiên là gì?", "Before importing data, what is the first step?", "导入资料前第一步是什么？", "ก่อนนำเข้าข้อมูล ขั้นแรกคืออะไร?", "Sebelum impor data, langkah pertama apa?", "Sebelum import data, langkah pertama apa?"), i18n("Tải hoặc mở đúng mẫu dữ liệu cần dùng", "Open the correct data template", "打开正确的数据模板", "เปิดแม่แบบข้อมูลที่ถูกต้อง", "Buka template data yang tepat", "Buka templat data yang tepat"), wrong.guess, wrong.delete, wrong.password, explain.import),
    question(i18n("Vì sao nên thử với một phần nhỏ trước?", "Why test with a small sample first?", "为什么应先用小样本测试？", "ทำไมควรลองกับตัวอย่างเล็กก่อน?", "Mengapa perlu mencoba contoh kecil dulu?", "Mengapa perlu mencuba contoh kecil dahulu?"), i18n("Để phát hiện lỗi cột, tên hoặc định dạng trước khi ảnh hưởng nhiều dữ liệu", "To catch column, name, or format issues before affecting many records", "在影响大量资料前发现栏位、名称或格式问题", "เพื่อเจอปัญหาคอลัมน์ ชื่อ หรือรูปแบบก่อนกระทบข้อมูลมาก", "Agar kesalahan kolom, nama, atau format terlihat sebelum berdampak banyak data", "Supaya kesalahan lajur, nama atau format terlihat sebelum menjejaskan banyak data"), wrong.repeatedSubmit ?? wrong.guess, wrong.payroll, wrong.invoice, explain.import),
    question(i18n("Mẫu báo cáo dùng để làm gì?", "What are report templates used for?", "报告模板用于什么？", "แม่แบบรายงานใช้ทำอะไร?", "Template laporan digunakan untuk apa?", "Templat laporan digunakan untuk apa?"), i18n("Giúp giáo viên nhận xét học viên thống nhất và dễ hiểu", "Help teachers write consistent and understandable student comments", "帮助教师写出统一且易懂的学生评价", "ช่วยให้ครูเขียนความเห็นนักเรียนให้สม่ำเสมอและเข้าใจง่าย", "Membantu guru menulis komentar siswa yang konsisten dan mudah dipahami", "Membantu guru menulis komen pelajar yang konsisten dan mudah difahami"), wrong.invoice, wrong.payroll, wrong.sales, explain.import),
    question(i18n("Khi import báo lỗi, không nên làm gì?", "When import reports an error, what should not be done?", "导入报错时不应做什么？", "เมื่อนำเข้าแล้วแจ้งข้อผิดพลาด ไม่ควรทำอะไร?", "Saat impor memberi error, apa yang tidak boleh dilakukan?", "Semasa import memberi ralat, apa yang tidak patut dibuat?"), i18n("Gửi lại liên tục mà không đọc lỗi", "Submit repeatedly without reading the error", "不读错误就反复提交", "ส่งซ้ำโดยไม่อ่านข้อความผิดพลาด", "Mengirim ulang terus tanpa membaca error", "Menghantar semula berulang tanpa membaca ralat"), i18n("Đọc dòng lỗi", "Read the error line", "阅读错误行", "อ่านข้อความผิดพลาด", "Membaca baris error", "Membaca baris ralat"), i18n("Sửa file mẫu", "Fix the template file", "修正模板文件", "แก้ไฟล์แม่แบบ", "Memperbaiki file template", "Membaiki fail templat"), i18n("Kiểm tra lại kết quả", "Recheck the result", "复查结果", "ตรวจผลซ้ำ", "Mengecek hasil lagi", "Menyemak hasil semula"), explain.import),
    question(i18n("Sau khi import thành công, cần làm gì?", "After a successful import, what should be done?", "导入成功后应做什么？", "หลังนำเข้าสำเร็จควรทำอะไร?", "Setelah impor berhasil, apa yang dilakukan?", "Selepas import berjaya, apa yang dibuat?"), i18n("Mở lại danh sách để kiểm vài bản ghi mẫu", "Reopen the list and check a few sample records", "重新打开列表并检查几条样本记录", "เปิดรายการอีกครั้งและตรวจข้อมูลตัวอย่างบางรายการ", "Buka ulang daftar dan cek beberapa data contoh", "Buka semula senarai dan semak beberapa data contoh"), wrong.delete, wrong.guess, wrong.password, explain.import),
    question(i18n("Mẫu báo cáo quá chung chung sẽ gây gì?", "What happens if a report template is too vague?", "报告模板太笼统会怎样？", "ถ้าแม่แบบรายงานกว้างเกินไปจะเกิดอะไร?", "Apa yang terjadi jika template laporan terlalu umum?", "Apa berlaku jika templat laporan terlalu umum?"), i18n("Phụ huynh khó hiểu con đang tiến bộ hay cần luyện gì", "Families cannot tell what improved or what needs practice", "家长难以知道孩子哪里进步、哪里需要练习", "ครอบครัวไม่เข้าใจว่าบุตรพัฒนาตรงไหนหรือต้องฝึกอะไร", "Keluarga sulit tahu apa yang membaik atau perlu dilatih", "Keluarga sukar tahu apa yang bertambah baik atau perlu dilatih"), wrong.payroll, wrong.invoice, wrong.recruitment, explain.import),
  ] };
}

function buildQualityQuiz() {
  return { questions: [
    question(i18n("Trang học viên giúp Học vụ theo dõi gì?", "What does the Students area help Academic follow?", "学生页面帮助教务跟进什么？", "หน้าข้อมูลนักเรียนช่วยฝ่ายวิชาการติดตามอะไร?", "Area siswa membantu akademik mengikuti apa?", "Bahagian pelajar membantu akademik mengikuti apa?"), i18n("Hồ sơ, lớp đang học và thông tin cần hỗ trợ", "Profile, current classes, and support needs", "档案、当前班级和需要支持的信息", "โปรไฟล์ คลาสที่เรียน และข้อมูลที่ต้องสนับสนุน", "Profil, kelas saat ini, dan kebutuhan dukungan", "Profil, kelas semasa dan keperluan sokongan"), wrong.payroll, wrong.invoice, wrong.sales, explain.quality),
    question(i18n("Báo cáo điểm danh dùng để xem gì?", "What is attendance reporting used to see?", "考勤报告用于查看什么？", "รายงานการเข้าเรียนใช้ดูอะไร?", "Laporan absensi digunakan untuk melihat apa?", "Laporan kehadiran digunakan untuk melihat apa?"), i18n("Tình hình tham gia lớp theo học viên hoặc lớp", "Class participation by student or class", "按学生或班级查看到课情况", "การเข้าร่วมคลาสตามนักเรียนหรือคลาส", "Partisipasi kelas berdasarkan siswa atau kelas", "Penyertaan kelas berdasarkan pelajar atau kelas"), wrong.payroll, wrong.recruitment, wrong.password, explain.quality),
    question(i18n("Đánh giá của phụ huynh nên được đọc thế nào?", "How should family reviews be read?", "家长评价应如何阅读？", "ควรอ่านรีวิวจากครอบครัวอย่างไร?", "Bagaimana membaca ulasan keluarga?", "Bagaimana membaca ulasan keluarga?"), i18n("Đọc theo đúng lớp, buổi học và nội dung phản hồi", "Read by correct class, session, and feedback content", "按正确班级、课次和反馈内容阅读", "อ่านตามคลาส คาบ และเนื้อหาความเห็นที่ถูกต้อง", "Baca berdasarkan kelas, sesi, dan isi umpan balik yang tepat", "Baca berdasarkan kelas, sesi dan kandungan maklum balas yang tepat"), wrong.delete, wrong.guess, wrong.invoice, explain.quality),
    question(i18n("Trước khi cấp hoặc gửi chứng chỉ, cần kiểm gì?", "Before issuing or sending certificates, what should be checked?", "签发或发送证书前应检查什么？", "ก่อนออกหรือส่งใบรับรองต้องตรวจอะไร?", "Sebelum menerbitkan atau mengirim sertifikat, apa yang dicek?", "Sebelum mengeluarkan atau menghantar sijil, apa yang disemak?"), i18n("Đúng học viên, đúng khóa và đủ điều kiện hoàn thành", "Correct student, course, and completion condition", "学生、课程正确，并满足完成条件", "นักเรียนถูก คอร์สถูก และครบเงื่อนไขจบ", "Siswa tepat, kursus tepat, dan syarat selesai terpenuhi", "Pelajar tepat, kursus tepat dan syarat selesai dipenuhi"), wrong.otherChild ?? wrong.allCenters, wrong.invoice, wrong.password, explain.quality),
    question(i18n("Thông báo học vụ nên gửi cho ai?", "Who should academic notices be sent to?", "教务通知应发送给谁？", "ประกาศฝ่ายวิชาการควรส่งถึงใคร?", "Pemberitahuan akademik dikirim ke siapa?", "Notis akademik dihantar kepada siapa?"), i18n("Đúng nhóm phụ huynh hoặc giáo viên liên quan", "The related parent or teacher group", "相关家长或教师群体", "กลุ่มผู้ปกครองหรือครูที่เกี่ยวข้อง", "Grup orang tua atau guru terkait", "Kumpulan ibu bapa atau guru berkaitan"), wrong.publicGroup ?? wrong.allCenters, wrong.payroll, wrong.sales, explain.quality),
    question(i18n("Khi chất lượng lớp có vấn đề, Học vụ nên ghi nhận gì?", "When class quality has an issue, what should Academic record?", "班级质量有问题时，教务应记录什么？", "เมื่อคุณภาพคลาสมีปัญหา ฝ่ายวิชาการควรบันทึกอะไร?", "Saat kualitas kelas bermasalah, apa yang akademik catat?", "Apabila kualiti kelas bermasalah, apa yang akademik catat?"), i18n("Lớp, buổi học, phản hồi, người phụ trách và bước tiếp theo", "Class, session, feedback, owner, and next step", "班级、课次、反馈、负责人和下一步", "คลาส คาบ ความเห็น ผู้รับผิดชอบ และขั้นตอนถัดไป", "Kelas, sesi, umpan balik, penanggung jawab, dan langkah berikutnya", "Kelas, sesi, maklum balas, penanggungjawab dan langkah seterusnya"), wrong.guess, wrong.delete, wrong.payroll, explain.quality),
  ] };
}

export function applyAcademicFriendlyCorrections(course) {
  course.title = i18n("Học vụ vận hành chương trình dễ hiểu", "Academic operations made simple", "教务运营简明课程", "คู่มือฝ่ายวิชาการแบบเข้าใจง่าย", "Panduan akademik yang mudah", "Panduan akademik yang mudah");
  course.summary = i18n(
    "Quản lý chương trình, khóa học, lớp, lịch, giáo viên, bài học, import dữ liệu và chất lượng học tập theo cách dễ hiểu.",
    "Manage programs, courses, classes, schedules, teachers, lessons, imports, and learning quality in a simple way.",
    "用简单方式管理项目、课程、班级、课表、教师、课节、导入和学习质量。",
    "จัดการโปรแกรม คอร์ส คลาส ตาราง ครู บทเรียน การนำเข้า และคุณภาพการเรียนแบบเข้าใจง่าย",
    "Mengelola program, kursus, kelas, jadwal, guru, pelajaran, impor, dan kualitas belajar dengan mudah.",
    "Mengurus program, kursus, kelas, jadual, guru, pelajaran, import dan kualiti belajar dengan mudah.",
  );
  course.description = i18n(
    "Khóa này dành cho nhân sự học vụ. Nội dung tập trung vào công việc hằng ngày: hiểu phạm vi học vụ, dựng chương trình và khóa học, mở lớp, xếp lịch, phân công giáo viên, soạn bài, gắn tài liệu, nhập dữ liệu hàng loạt, chuẩn bị mẫu báo cáo, theo dõi học viên, điểm danh, đánh giá, chứng chỉ và thông báo. Khóa không dạy học vụ xử lý lương, hóa đơn, tuyển sinh hoặc tuyển dụng.",
    "This course is for academic staff. It focuses on daily work: understanding academic scope, building programs and courses, opening classes, scheduling, assigning teachers, writing lessons, attaching materials, importing data, preparing report templates, and following students, attendance, reviews, certificates, and notices. It does not teach payroll, invoices, admissions sales, or recruitment.",
    "本课程面向教务人员，重点是日常工作：理解教务范围，建立项目和课程，开班，排课，安排教师，编写课节，添加资料，导入数据，准备报告模板，并跟进学生、考勤、评价、证书和通知。本课程不教授工资、发票、招生销售或招聘。",
    "คอร์สนี้สำหรับเจ้าหน้าที่วิชาการ เน้นงานประจำวัน: เข้าใจขอบเขตวิชาการ สร้างโปรแกรมและคอร์ส เปิดคลาส จัดตาราง มอบหมายครู เขียนบทเรียน แนบเอกสาร นำเข้าข้อมูล เตรียมแม่แบบรายงาน และติดตามนักเรียน การเข้าเรียน รีวิว ใบรับรอง และประกาศ คอร์สนี้ไม่สอนเรื่องเงินเดือน ใบแจ้งหนี้ งานขายรับสมัคร หรือการรับสมัครพนักงาน",
    "Kursus ini untuk staf akademik. Fokusnya pekerjaan harian: memahami cakupan akademik, membuat program dan kursus, membuka kelas, menjadwalkan, menugaskan guru, menulis pelajaran, melampirkan materi, mengimpor data, menyiapkan template laporan, serta mengikuti siswa, absensi, ulasan, sertifikat, dan pemberitahuan. Kursus ini tidak mengajarkan payroll, invoice, sales penerimaan siswa, atau rekrutmen.",
    "Kursus ini untuk staf akademik. Fokusnya kerja harian: memahami skop akademik, mencipta program dan kursus, membuka kelas, menjadualkan, menugaskan guru, menulis pelajaran, melampirkan bahan, mengimport data, menyediakan templat laporan, serta mengikuti pelajar, kehadiran, ulasan, sijil dan notis. Kursus ini tidak mengajar payroll, invois, sales kemasukan pelajar atau rekrutmen.",
  );
  course.chapters = [
    {
      slug: "academic-role-and-content-tree",
      title: i18n("Vai trò Học vụ và cây nội dung", "Academic role and learning structure", "教务角色与学习结构", "บทบาทฝ่ายวิชาการและโครงสร้างการเรียน", "Peran akademik dan struktur belajar", "Peranan akademik dan struktur belajar"),
      lessons: [lesson("academic-role-and-content-tree", i18n("Hiểu phạm vi Học vụ trước khi thao tác", "Understand Academic scope before acting", "操作前理解教务范围", "เข้าใจขอบเขตฝ่ายวิชาการก่อนทำงาน", "Pahami cakupan akademik sebelum bertindak", "Fahami skop akademik sebelum bertindak"), "/admin", i18n(
        "Học vụ là người giữ cho sản phẩm học tập chạy đúng: chương trình rõ, khóa học đúng nội dung, lớp mở đúng nhu cầu, lịch không rối, giáo viên biết việc và dữ liệu học tập đủ để theo dõi chất lượng. Người mới không cần hiểu kỹ thuật phía sau; chỉ cần nhớ rằng mọi thay đổi học vụ đều ảnh hưởng tới lớp, giáo viên, học viên và phụ huynh.",
        "Academic keeps learning operations on track: clear programs, correct course content, classes opened for real needs, schedules that do not confuse people, teachers who know their work, and learning data that supports quality. New staff do not need deep technical knowledge; every academic change affects classes, teachers, students, and families.",
        "教务负责让学习运营保持正确：项目清楚，课程内容正确，按真实需求开班，课表不混乱，教师知道任务，学习资料足以跟进质量。新人不需要懂后台技术；只要记住每个教务修改都会影响班级、教师、学生和家长。",
        "ฝ่ายวิชาการทำให้การเรียนเดินถูกทาง: โปรแกรมชัด คอร์สเนื้อหาถูก เปิดคลาสตอบความต้องการจริง ตารางไม่สับสน ครูรู้หน้าที่ และข้อมูลการเรียนพอติดตามคุณภาพ คนใหม่ไม่ต้องรู้เทคนิคเบื้องหลัง แค่จำว่าการแก้ไขด้านวิชาการกระทบคลาส ครู นักเรียน และครอบครัว",
        "Akademik menjaga operasi belajar tetap benar: program jelas, isi kursus tepat, kelas dibuka sesuai kebutuhan nyata, jadwal tidak membingungkan, guru tahu tugasnya, dan data belajar cukup untuk mengikuti kualitas. Staf baru tidak perlu paham teknis belakang; setiap perubahan akademik memengaruhi kelas, guru, siswa, dan keluarga.",
        "Akademik menjaga operasi belajar tetap betul: program jelas, kandungan kursus tepat, kelas dibuka ikut keperluan sebenar, jadual tidak mengelirukan, guru tahu tugas dan data belajar cukup untuk mengikuti kualiti. Staf baru tidak perlu faham teknikal belakang; setiap perubahan akademik mempengaruhi kelas, guru, pelajar dan keluarga.",
      ), i18n(
        "Nhìn đúng trung tâm, chương trình, khóa, lớp, lịch, giáo viên và học viên liên quan. Nếu vấn đề thuộc tiền, hóa đơn, tuyển sinh hoặc nhân sự, ghi nhận rồi chuyển đúng bộ phận.",
        "Check the correct center, program, course, class, schedule, teacher, and student. If the issue is money, invoices, admissions, or staffing, record it and hand it to the right team.",
        "查看正确的中心、项目、课程、班级、课表、教师和学生。如问题属于费用、发票、招生或人事，应记录并转交正确团队。",
        "ตรวจศูนย์ โปรแกรม คอร์ส คลาส ตาราง ครู และนักเรียนให้ถูก หากปัญหาเกี่ยวกับเงิน ใบแจ้งหนี้ การรับสมัครเรียน หรือบุคลากร ให้บันทึกแล้วส่งต่อทีมที่ถูก",
        "Cek pusat, program, kursus, kelas, jadwal, guru, dan siswa yang tepat. Jika masalah tentang uang, invoice, penerimaan siswa, atau staf, catat lalu serahkan ke tim tepat.",
        "Semak pusat, program, kursus, kelas, jadual, guru dan pelajar yang tepat. Jika isu tentang wang, invois, kemasukan pelajar atau staf, catat lalu serahkan kepada pasukan tepat.",
      ), i18n(
        ["Mở khu quản trị học vụ.", "Xác định việc đang làm thuộc chương trình, khóa, lớp hay lịch.", "Kiểm người liên quan trước khi sửa.", "Ghi chú lý do thay đổi nếu ảnh hưởng lớp đang chạy.", "Chuyển việc ngoài phạm vi cho đúng bộ phận."],
        ["Open the academic work area.", "Identify whether the work belongs to program, course, class, or schedule.", "Check related people before editing.", "Note the reason when a running class is affected.", "Hand off out-of-scope work to the correct team."],
        ["打开教务工作区。", "判断工作属于项目、课程、班级还是课表。", "修改前检查相关人员。", "如影响正在运行的班级，记录修改原因。", "把超出范围的事项转交正确团队。"],
        ["เปิดพื้นที่งานวิชาการ", "ระบุว่างานเกี่ยวกับโปรแกรม คอร์ส คลาส หรือตาราง", "ตรวจคนที่เกี่ยวข้องก่อนแก้", "ถ้ากระทบคลาสที่กำลังเรียน ให้จดเหตุผลการเปลี่ยน", "ส่งต่องานนอกขอบเขตให้ทีมที่ถูก"],
        ["Buka area kerja akademik.", "Tentukan apakah pekerjaan terkait program, kursus, kelas, atau jadwal.", "Cek orang terkait sebelum mengubah.", "Catat alasan perubahan jika kelas aktif terdampak.", "Serahkan kerja di luar cakupan ke tim tepat."],
        ["Buka kawasan kerja akademik.", "Tentukan sama ada kerja berkaitan program, kursus, kelas atau jadual.", "Semak orang berkaitan sebelum mengubah.", "Catat sebab perubahan jika kelas aktif terjejas.", "Serahkan kerja di luar skop kepada pasukan tepat."],
      ), i18n(
        "Đừng sửa theo trí nhớ hoặc theo lời nhắn thiếu thông tin. Với học vụ, một thay đổi nhỏ có thể làm sai lịch, sai giáo viên hoặc sai nội dung cho cả lớp.",
        "Do not edit from memory or from an incomplete message. In academic work, a small change can make the schedule, teacher, or content wrong for a whole class.",
        "不要凭记忆或不完整消息修改。教务工作中，一个小改动可能让整个班的课表、教师或内容出错。",
        "อย่าแก้จากความจำหรือข้อความที่ข้อมูลไม่ครบ ในงานวิชาการ การเปลี่ยนเล็กน้อยอาจทำให้ตาราง ครู หรือเนื้อหาของทั้งคลาสผิด",
        "Jangan mengubah berdasarkan ingatan atau pesan yang kurang lengkap. Dalam akademik, perubahan kecil bisa membuat jadwal, guru, atau isi seluruh kelas salah.",
        "Jangan mengubah berdasarkan ingatan atau mesej yang kurang lengkap. Dalam akademik, perubahan kecil boleh membuat jadual, guru atau kandungan seluruh kelas salah.",
      ))],
      quiz: buildRoleQuiz(),
    },
    {
      slug: "academic-programs-and-courses",
      title: i18n("Dựng Chương trình và Khóa học", "Build programs and courses", "建立项目与课程", "สร้างโปรแกรมและคอร์ส", "Membangun program dan kursus", "Membina program dan kursus"),
      lessons: [lesson("academic-programs-and-courses", i18n("Tạo khung học tập rõ để mở lớp đúng", "Create a clear learning structure before classes", "先建立清楚学习结构再开班", "สร้างโครงสร้างการเรียนให้ชัดก่อนเปิดคลาส", "Buat struktur belajar jelas sebelum membuka kelas", "Bina struktur belajar jelas sebelum membuka kelas"), "/admin/programs", i18n(
        "Chương trình và khóa học là phần nền của học vụ. Có thể hiểu đơn giản: chương trình là nhóm mục tiêu lớn, khóa học là nội dung cụ thể nằm trong chương trình, còn lớp học sẽ dùng khóa đó để tổ chức cho học viên thật học. Nếu phần nền đặt tên mơ hồ hoặc trùng lặp, các bước sau như tư vấn, xếp lớp, dạy học và báo cáo đều dễ bị sai.",
        "Programs and courses are the academic foundation. A program is a broad goal group, a course is concrete content inside it, and a class uses that course for real students. If this foundation is vague or duplicated, advising, class placement, teaching, and reporting can all go wrong.",
        "项目和课程是教务基础。简单说，项目是一组大的学习目标，课程是项目中的具体内容，班级使用课程来组织真实学生学习。如果基础命名模糊或重复，咨询、分班、教学和报告都容易出错。",
        "โปรแกรมและคอร์สคือฐานของงานวิชาการ เข้าใจง่าย ๆ คือ โปรแกรมเป็นกลุ่มเป้าหมายใหญ่ คอร์สเป็นเนื้อหาเฉพาะในโปรแกรม และคลาสใช้คอร์สนั้นจัดให้นักเรียนเรียนจริง หากฐานนี้ตั้งชื่อคลุมเครือหรือซ้ำ ขั้นต่อไปอย่างให้คำปรึกษา จัดคลาส สอน และรายงานจะผิดง่าย",
        "Program dan kursus adalah dasar akademik. Program adalah kelompok tujuan besar, kursus adalah isi konkret di dalamnya, dan kelas memakai kursus itu untuk siswa nyata. Jika dasar ini samar atau duplikat, konsultasi, penempatan kelas, mengajar, dan laporan mudah salah.",
        "Program dan kursus ialah asas akademik. Program ialah kumpulan matlamat besar, kursus ialah kandungan khusus di dalamnya dan kelas menggunakan kursus itu untuk pelajar sebenar. Jika asas ini kabur atau duplikat, konsultasi, penempatan kelas, mengajar dan laporan mudah salah.",
      ), i18n(
        "Kiểm tên chương trình, mục tiêu, tên khóa, mô tả, trạng thái và các lớp đang dùng khóa đó. Tên nên đủ rõ để người tư vấn, giáo viên và phụ huynh hiểu cùng một nghĩa.",
        "Check program name, goal, course name, description, status, and classes using that course. Names should be clear enough for advisors, teachers, and families to understand the same meaning.",
        "检查项目名称、目标、课程名称、说明、状态以及使用该课程的班级。名称应足够清楚，让顾问、教师和家长理解一致。",
        "ตรวจชื่อโปรแกรม เป้าหมาย ชื่อคอร์ส คำอธิบาย สถานะ และคลาสที่ใช้คอร์สนั้น ชื่อควรชัดพอให้ที่ปรึกษา ครู และครอบครัวเข้าใจตรงกัน",
        "Cek nama program, tujuan, nama kursus, deskripsi, status, dan kelas yang memakai kursus itu. Nama harus cukup jelas agar konsultan, guru, dan keluarga memahami sama.",
        "Semak nama program, matlamat, nama kursus, penerangan, status dan kelas yang menggunakan kursus itu. Nama mesti cukup jelas supaya penasihat, guru dan keluarga faham sama.",
      ), i18n(
        ["Tìm xem chương trình hoặc khóa đã tồn tại chưa.", "Tạo chương trình với mục tiêu dễ hiểu.", "Tạo khóa học dưới đúng chương trình.", "Viết mô tả ngắn, nói rõ học viên sẽ học gì.", "Kiểm lại trạng thái trước khi dùng khóa để mở lớp."],
        ["Search whether the program or course already exists.", "Create the program with an understandable goal.", "Create the course under the correct program.", "Write a short description of what students will learn.", "Recheck status before using the course for classes."],
        ["先搜索项目或课程是否已存在。", "用易懂目标创建项目。", "在正确项目下创建课程。", "写简短说明，说明学生会学什么。", "用课程开班前复查状态。"],
        ["ค้นหาว่าโปรแกรมหรือคอร์สมีอยู่แล้วหรือยัง", "สร้างโปรแกรมด้วยเป้าหมายที่เข้าใจง่าย", "สร้างคอร์สใต้โปรแกรมที่ถูกต้อง", "เขียนคำอธิบายสั้นว่าผู้เรียนจะเรียนอะไร", "ตรวจสถานะอีกครั้งก่อนใช้คอร์สเปิดคลาส"],
        ["Cari apakah program atau kursus sudah ada.", "Buat program dengan tujuan mudah dipahami.", "Buat kursus di bawah program yang tepat.", "Tulis deskripsi singkat tentang yang akan dipelajari siswa.", "Cek ulang status sebelum memakai kursus untuk kelas."],
        ["Cari sama ada program atau kursus sudah ada.", "Cipta program dengan matlamat mudah difahami.", "Cipta kursus di bawah program yang tepat.", "Tulis penerangan ringkas tentang apa yang pelajar akan belajar.", "Semak semula status sebelum menggunakan kursus untuk kelas."],
      ), i18n(
        "Đừng tạo khóa mới chỉ vì không tìm thấy ngay. Hãy tìm theo vài từ khóa trước, vì khóa trùng sẽ làm lớp và báo cáo bị rải ở nhiều nơi.",
        "Do not create a new course just because it was not found immediately. Search with a few keywords first; duplicate courses scatter classes and reports.",
        "不要因为一时找不到就创建新课程。先用几个关键词搜索；重复课程会让班级和报告分散到多处。",
        "อย่าสร้างคอร์สใหม่เพียงเพราะหาไม่เจอทันที ให้ค้นด้วยคำหลักหลายคำก่อน เพราะคอร์สซ้ำจะทำให้คลาสและรายงานกระจาย",
        "Jangan membuat kursus baru hanya karena tidak langsung ditemukan. Cari dengan beberapa kata kunci dulu; kursus duplikat membuat kelas dan laporan tersebar.",
        "Jangan mencipta kursus baru hanya kerana tidak terus ditemui. Cari dengan beberapa kata kunci dahulu; kursus duplikat membuat kelas dan laporan berselerak.",
      ))],
      quiz: buildProgramQuiz(),
    },
    {
      slug: "academic-classes-and-scheduling",
      title: i18n("Mở Lớp và xếp lịch", "Open classes and schedule", "开班与排课", "เปิดคลาสและจัดตาราง", "Membuka kelas dan menjadwalkan", "Membuka kelas dan menjadualkan"),
      lessons: [lesson("academic-classes-and-scheduling", i18n("Biến khóa học thành lớp học có lịch rõ", "Turn a course into a class with a clear schedule", "把课程变成有清楚课表的班级", "เปลี่ยนคอร์สเป็นคลาสที่มีตารางชัด", "Ubah kursus menjadi kelas dengan jadwal jelas", "Ubah kursus menjadi kelas dengan jadual jelas"), "/admin/classes", i18n(
        "Lớp học là nơi chương trình trở thành hoạt động thật. Khi mở lớp, Học vụ cần biết lớp thuộc khóa nào, có bao nhiêu học viên, học lúc nào, ai dạy và lịch có bị trùng không. Lịch đúng giúp giáo viên chuẩn bị, phụ huynh theo dõi và lễ tân hỗ trợ học viên đúng buổi.",
        "A class is where the learning plan becomes real activity. When opening a class, Academic must know the course, number of students, time, teacher, and whether the schedule conflicts. A correct schedule helps teachers prepare, families follow, and reception support students.",
        "班级是学习计划变成实际活动的地方。开班时，教务要知道课程、学生人数、时间、教师以及课表是否冲突。正确课表帮助教师准备、家长跟进，也让前台正确协助学生。",
        "คลาสคือที่แผนการเรียนกลายเป็นกิจกรรมจริง เมื่อเปิดคลาส ฝ่ายวิชาการต้องรู้ว่าคลาสอยู่ในคอร์สใด มีนักเรียนกี่คน เรียนเวลาใด ใครสอน และตารางชนกันไหม ตารางที่ถูกช่วยให้ครูเตรียม ครอบครัวติดตาม และเคาน์เตอร์ช่วยนักเรียนถูกคาบ",
        "Kelas adalah tempat rencana belajar menjadi aktivitas nyata. Saat membuka kelas, akademik perlu tahu kursus, jumlah siswa, waktu, guru, dan apakah jadwal bentrok. Jadwal tepat membantu guru siap, keluarga mengikuti, dan resepsionis membantu siswa.",
        "Kelas ialah tempat rancangan belajar menjadi aktiviti sebenar. Semasa membuka kelas, akademik perlu tahu kursus, bilangan pelajar, masa, guru dan sama ada jadual bertindih. Jadual tepat membantu guru bersedia, keluarga mengikuti dan penyambut tetamu membantu pelajar.",
      ), i18n(
        "Kiểm tên lớp, khóa học, số lượng học viên, ngày bắt đầu, khung giờ, giáo viên dự kiến và ghi chú. Khi có thay đổi, cần xem thay đổi đó ảnh hưởng lịch của ai.",
        "Check class name, course, student count, start date, time slot, planned teacher, and notes. When changing anything, see whose schedule is affected.",
        "检查班级名称、课程、学生人数、开始日期、时间段、预计教师和备注。任何修改都要看会影响谁的课表。",
        "ตรวจชื่อคลาส คอร์ส จำนวนผู้เรียน วันเริ่ม เวลา ครูที่วางไว้ และหมายเหตุ เมื่อเปลี่ยนอะไร ต้องดูว่ากระทบตารางของใคร",
        "Cek nama kelas, kursus, jumlah siswa, tanggal mulai, jam, guru rencana, dan catatan. Saat mengubah apa pun, lihat jadwal siapa yang terdampak.",
        "Semak nama kelas, kursus, bilangan pelajar, tarikh mula, masa, guru dirancang dan nota. Semasa mengubah apa-apa, lihat jadual siapa yang terjejas.",
      ), i18n(
        ["Chọn đúng khóa học trước khi mở lớp.", "Nhập tên lớp và thông tin cần thiết.", "Xếp lịch theo ngày giờ rõ ràng.", "Kiểm trùng lịch giáo viên hoặc phòng nếu có.", "Sau khi lưu, mở lại danh sách để kiểm lớp đã hiện đúng."],
        ["Choose the correct course before opening a class.", "Enter class name and required details.", "Schedule with clear date and time.", "Check teacher or room overlap when relevant.", "After saving, reopen the list to confirm the class."],
        ["开班前选择正确课程。", "输入班级名称和必要信息。", "用清楚日期和时间排课。", "必要时检查教师或教室冲突。", "保存后重新打开列表确认班级显示正确。"],
        ["เลือกคอร์สให้ถูกก่อนเปิดคลาส", "ใส่ชื่อคลาสและข้อมูลที่จำเป็น", "จัดตารางด้วยวันและเวลาชัดเจน", "ตรวจตารางครูหรือห้องชนกันถ้ามี", "หลังบันทึก เปิดรายการอีกครั้งเพื่อตรวจว่าคลาสแสดงถูก"],
        ["Pilih kursus yang tepat sebelum membuka kelas.", "Masukkan nama kelas dan detail wajib.", "Jadwalkan dengan tanggal dan waktu jelas.", "Cek bentrok guru atau ruang bila perlu.", "Setelah simpan, buka ulang daftar untuk memastikan kelas benar."],
        ["Pilih kursus yang tepat sebelum membuka kelas.", "Masukkan nama kelas dan butiran wajib.", "Jadualkan dengan tarikh dan masa jelas.", "Semak pertindihan guru atau bilik jika perlu.", "Selepas simpan, buka semula senarai untuk memastikan kelas betul."],
      ), i18n(
        "Đừng bỏ qua cảnh báo trùng lịch chỉ để lưu nhanh. Một lịch sai thường kéo theo xin nghỉ, điểm danh và phản hồi phụ huynh bị sai theo.",
        "Do not ignore schedule overlap just to save quickly. One wrong schedule often causes leave, attendance, and family feedback problems.",
        "不要为了快速保存而忽略时间冲突。一个错误课表常会带来请假、考勤和家长反馈问题。",
        "อย่าข้ามคำเตือนตารางชนเพื่อบันทึกเร็ว ตารางผิดหนึ่งรายการมักทำให้ใบลา การเข้าเรียน และความเห็นจากครอบครัวผิดตาม",
        "Jangan mengabaikan bentrok jadwal hanya agar cepat simpan. Satu jadwal salah sering membuat izin, absensi, dan umpan balik keluarga ikut salah.",
        "Jangan mengabaikan jadual bertindih hanya mahu cepat simpan. Satu jadual salah sering membuat cuti, kehadiran dan maklum balas keluarga turut salah.",
      ))],
      quiz: buildClassQuiz(),
    },
    {
      slug: "academic-teacher-assignment",
      title: i18n("Phân công giáo viên", "Teacher assignment", "教师安排", "การมอบหมายครู", "Penugasan guru", "Penugasan guru"),
      lessons: [lesson("academic-teacher-assignment", i18n("Gắn giáo viên đúng lớp và bàn giao rõ", "Assign teachers to the right class with clear handover", "把教师安排到正确班级并清楚交接", "มอบหมายครูให้ถูกคลาสและส่งต่อชัดเจน", "Tugaskan guru ke kelas tepat dengan serah terima jelas", "Tugaskan guru kepada kelas tepat dengan serahan jelas"), "/admin/teachers", i18n(
        "Phân công giáo viên không chỉ là chọn một cái tên. Học vụ cần cân bằng chuyên môn, thời gian, lớp đang chạy và thông tin bàn giao. Giáo viên được phân công đúng sẽ biết chuẩn bị bài gì, gặp nhóm học viên nào và cần chú ý điều gì trong buổi đầu hoặc buổi tiếp theo.",
        "Teacher assignment is not just picking a name. Academic must balance expertise, time, active classes, and handover context. A correctly assigned teacher knows what to prepare, which students to meet, and what to watch in the first or next session.",
        "安排教师不只是选择一个名字。教务需要平衡专业能力、时间、正在运行的班级和交接信息。安排正确的教师会知道要准备什么、面对哪组学生以及下节课要注意什么。",
        "การมอบหมายครูไม่ใช่แค่เลือกชื่อ ฝ่ายวิชาการต้องดูความเชี่ยวชาญ เวลา คลาสที่กำลังเรียน และข้อมูลส่งต่อ ครูที่ถูกมอบหมายถูกจะรู้ว่าต้องเตรียมอะไร พบกลุ่มนักเรียนใด และต้องระวังอะไรในคาบแรกหรือคาบถัดไป",
        "Menugaskan guru bukan sekadar memilih nama. Akademik perlu menyeimbangkan keahlian, waktu, kelas aktif, dan konteks handover. Guru yang ditugaskan dengan benar tahu apa yang disiapkan, siswa mana yang ditemui, dan apa yang perlu diperhatikan.",
        "Menugaskan guru bukan sekadar memilih nama. Akademik perlu menyeimbangkan kepakaran, masa, kelas aktif dan konteks serahan. Guru yang ditugaskan dengan betul tahu apa yang disediakan, pelajar mana ditemui dan apa yang perlu diperhatikan.",
      ), i18n(
        "Kiểm tên giáo viên, lớp, lịch, tình trạng lớp, ghi chú học viên và lý do đổi giáo viên nếu có. Khi thiếu giáo viên phù hợp, ghi rõ nhu cầu thay vì gán tạm một người không phù hợp.",
        "Check teacher name, class, schedule, class status, student notes, and reason for any teacher change. If no suitable teacher is available, record the need instead of assigning an unsuitable person.",
        "检查教师姓名、班级、课表、班级状态、学生备注以及更换教师原因。如没有合适教师，应记录需求，而不是临时安排不合适人员。",
        "ตรวจชื่อครู คลาส ตาราง สถานะคลาส หมายเหตุนักเรียน และเหตุผลเปลี่ยนครูถ้ามี หากยังไม่มีครูเหมาะ ให้จดความต้องการแทนการมอบหมายคนที่ไม่เหมาะ",
        "Cek nama guru, kelas, jadwal, status kelas, catatan siswa, dan alasan pergantian guru bila ada. Jika belum ada guru sesuai, catat kebutuhan, bukan menugaskan orang yang tidak cocok.",
        "Semak nama guru, kelas, jadual, status kelas, nota pelajar dan sebab tukar guru jika ada. Jika belum ada guru sesuai, catat keperluan, bukan menugaskan orang yang tidak sesuai.",
      ), i18n(
        ["Mở danh sách giáo viên hoặc lớp cần phân công.", "Đối chiếu lịch và năng lực phù hợp.", "Gắn giáo viên vào đúng lớp hoặc lịch.", "Ghi chú bàn giao nếu giáo viên mới tiếp quản.", "Kiểm lại lớp và lịch sau khi lưu."],
        ["Open the teacher list or class needing assignment.", "Compare schedule and suitable ability.", "Assign the teacher to the correct class or schedule.", "Add handover notes if a new teacher takes over.", "Recheck the class and schedule after saving."],
        ["打开教师列表或需要安排的班级。", "核对课表和能力是否合适。", "把教师安排到正确班级或课表。", "如新教师接手，添加交接备注。", "保存后复查班级和课表。"],
        ["เปิดรายชื่อครูหรือคลาสที่ต้องมอบหมาย", "เทียบตารางและความสามารถที่เหมาะสม", "มอบหมายครูเข้าคลาสหรือตารางให้ถูก", "เพิ่มหมายเหตุส่งต่อถ้าครูใหม่รับช่วง", "ตรวจคลาสและตารางหลังบันทึก"],
        ["Buka daftar guru atau kelas yang perlu penugasan.", "Cocokkan jadwal dan kemampuan yang sesuai.", "Tugaskan guru ke kelas atau jadwal yang tepat.", "Tambahkan catatan handover jika guru baru mengambil alih.", "Cek ulang kelas dan jadwal setelah simpan."],
        ["Buka senarai guru atau kelas yang perlu penugasan.", "Padankan jadual dan kemampuan sesuai.", "Tugaskan guru kepada kelas atau jadual yang tepat.", "Tambah nota serahan jika guru baru mengambil alih.", "Semak semula kelas dan jadual selepas simpan."],
      ), i18n(
        "Đừng đổi giáo viên mà không báo người đang dạy hoặc không ghi lý do. Việc đổi âm thầm làm giáo viên mới thiếu bối cảnh và phụ huynh dễ thắc mắc.",
        "Do not change teachers without informing the current teacher or recording the reason. Silent changes leave the new teacher without context and confuse families.",
        "不要在不通知当前教师或不记录原因的情况下更换教师。悄悄更换会让新教师缺少背景，也让家长困惑。",
        "อย่าเปลี่ยนครูโดยไม่แจ้งครูเดิมหรือไม่จดเหตุผล การเปลี่ยนเงียบ ๆ ทำให้ครูใหม่ขาดบริบทและครอบครัวสงสัย",
        "Jangan mengganti guru tanpa memberi tahu guru saat ini atau mencatat alasan. Perubahan diam-diam membuat guru baru kurang konteks dan keluarga bingung.",
        "Jangan menukar guru tanpa memberitahu guru semasa atau mencatat sebab. Perubahan senyap membuat guru baru kurang konteks dan keluarga keliru.",
      ))],
      quiz: buildTeacherQuiz(),
    },
    {
      slug: "academic-lessons-and-materials",
      title: i18n("Soạn bài học và tài liệu", "Lessons and materials", "课节与资料", "บทเรียนและเอกสาร", "Pelajaran dan materi", "Pelajaran dan bahan"),
      lessons: [lesson("academic-lessons-and-materials", i18n("Soạn nội dung để giáo viên dạy dễ và học viên theo kịp", "Prepare content that teachers can teach and students can follow", "准备便于教师教学和学生跟上的内容", "เตรียมเนื้อหาที่ครูสอนได้ง่ายและนักเรียนตามทัน", "Siapkan isi yang mudah diajar guru dan diikuti siswa", "Sediakan kandungan yang mudah diajar guru dan diikuti pelajar"), "/admin/courses", i18n(
        "Bài học và tài liệu là phần giáo viên dùng trực tiếp khi lên lớp. Nội dung tốt không nhất thiết dài, nhưng phải rõ mục tiêu, thứ tự và tài liệu cần dùng. Khi bài học được soạn cẩn thận, giáo viên thay ca vẫn hiểu lớp đang học tới đâu và học viên không bị nhảy nội dung.",
        "Lessons and materials are what teachers use directly in class. Good content does not have to be long, but it must have clear goals, order, and materials. Carefully prepared lessons help substitute teachers understand the class position and prevent students from jumping between topics.",
        "课节和资料是教师上课时直接使用的内容。好的内容不一定很长，但目标、顺序和所需资料必须清楚。认真准备的课节能让代课教师理解班级进度，也避免学生内容跳跃。",
        "บทเรียนและเอกสารคือสิ่งที่ครูใช้จริงในคลาส เนื้อหาที่ดีไม่จำเป็นต้องยาว แต่ต้องมีเป้าหมาย ลำดับ และเอกสารที่ต้องใช้ชัดเจน เมื่อเตรียมดี ครูที่สอนแทนจะเข้าใจว่าคลาสอยู่ตรงไหน และนักเรียนไม่ข้ามเนื้อหา",
        "Pelajaran dan materi adalah bagian yang dipakai guru langsung di kelas. Isi yang baik tidak harus panjang, tetapi tujuan, urutan, dan bahan harus jelas. Pelajaran yang disiapkan rapi membantu guru pengganti memahami posisi kelas dan mencegah siswa lompat materi.",
        "Pelajaran dan bahan ialah bahagian yang digunakan guru terus dalam kelas. Kandungan baik tidak perlu panjang, tetapi matlamat, susunan dan bahan mesti jelas. Pelajaran yang disediakan rapi membantu guru ganti faham kedudukan kelas dan mencegah pelajar melompat kandungan.",
      ), i18n(
        "Kiểm tên bài, mục tiêu, nội dung chính, tài liệu đính kèm, trạng thái đang dùng và lớp/khóa liên quan. Khi sửa, cần biết ai đang dùng bài đó.",
        "Check lesson name, goal, main content, attachments, active status, and related class or course. Before editing, know who is using that lesson.",
        "检查课节名称、目标、主要内容、附件、启用状态以及相关班级或课程。修改前要知道谁正在使用该课节。",
        "ตรวจชื่อบท เป้าหมาย เนื้อหาหลัก เอกสารแนบ สถานะใช้งาน และคลาสหรือคอร์สที่เกี่ยวข้อง ก่อนแก้ต้องรู้ว่าใครกำลังใช้บทนั้น",
        "Cek nama pelajaran, tujuan, isi utama, lampiran, status aktif, dan kelas atau kursus terkait. Sebelum mengubah, ketahui siapa yang memakai pelajaran itu.",
        "Semak nama pelajaran, matlamat, kandungan utama, lampiran, status aktif dan kelas atau kursus berkaitan. Sebelum mengubah, tahu siapa yang menggunakan pelajaran itu.",
      ), i18n(
        ["Mở đúng khóa hoặc bài học cần soạn.", "Viết mục tiêu ngắn gọn cho buổi học.", "Sắp nội dung theo thứ tự dễ dạy.", "Gắn tài liệu với tên rõ ràng.", "Sau khi lưu, mở lại để kiểm nội dung và file."],
        ["Open the correct course or lesson.", "Write a short learning goal.", "Arrange content in a teachable order.", "Attach materials with clear names.", "After saving, reopen to check content and files."],
        ["打开正确课程或课节。", "写简短学习目标。", "按便于教学的顺序安排内容。", "用清楚名称添加资料。", "保存后重新打开检查内容和文件。"],
        ["เปิดคอร์สหรือบทเรียนที่ถูกต้อง", "เขียนเป้าหมายการเรียนสั้น ๆ", "จัดเนื้อหาตามลำดับที่สอนได้ง่าย", "แนบเอกสารด้วยชื่อชัดเจน", "หลังบันทึก เปิดซ้ำเพื่อตรวจเนื้อหาและไฟล์"],
        ["Buka kursus atau pelajaran yang tepat.", "Tulis tujuan belajar singkat.", "Susun isi dengan urutan mudah diajar.", "Lampirkan materi dengan nama jelas.", "Setelah simpan, buka ulang untuk cek isi dan file."],
        ["Buka kursus atau pelajaran yang tepat.", "Tulis matlamat belajar ringkas.", "Susun kandungan dengan urutan mudah diajar.", "Lampirkan bahan dengan nama jelas.", "Selepas simpan, buka semula untuk semak kandungan dan fail."],
      ), i18n(
        "Đừng xóa bài hoặc file chỉ vì thấy cũ. Có thể lớp đang chạy vẫn cần tài liệu đó, nên phải kiểm liên kết và hỏi người phụ trách trước.",
        "Do not delete a lesson or file just because it looks old. A running class may still need it, so check usage and ask the owner first.",
        "不要因为看起来旧就删除课节或文件。正在运行的班级可能仍需要它，应先检查使用情况并询问负责人。",
        "อย่าลบบทหรือไฟล์เพียงเพราะดูเก่า คลาสที่กำลังเรียนอาจยังต้องใช้ จึงต้องตรวจการใช้งานและถามผู้รับผิดชอบก่อน",
        "Jangan menghapus pelajaran atau file hanya karena terlihat lama. Kelas aktif mungkin masih membutuhkannya, jadi cek penggunaan dan tanya penanggung jawab dulu.",
        "Jangan memadam pelajaran atau fail hanya kerana kelihatan lama. Kelas aktif mungkin masih memerlukannya, jadi semak penggunaan dan tanya penanggungjawab dahulu.",
      ))],
      quiz: buildLessonQuiz(),
    },
    {
      slug: "academic-import-and-report-templates",
      title: i18n("Import hàng loạt và mẫu báo cáo", "Bulk import and report templates", "批量导入与报告模板", "นำเข้าข้อมูลจำนวนมากและแม่แบบรายงาน", "Impor massal dan template laporan", "Import pukal dan templat laporan"),
      lessons: [lesson("academic-import-and-report-templates", i18n("Nhập dữ liệu có kiểm soát và chuẩn hóa nhận xét", "Import carefully and standardize comments", "谨慎导入并统一评价", "นำเข้าอย่างระวังและทำความเห็นให้เป็นมาตรฐาน", "Impor dengan hati-hati dan standarkan komentar", "Import dengan berhati-hati dan seragamkan komen"), "/admin/programs", i18n(
        "Import hàng loạt giúp tiết kiệm thời gian, nhưng cũng có thể nhân lỗi rất nhanh nếu file sai. Mẫu báo cáo giúp giáo viên viết nhận xét thống nhất, nhưng nếu mẫu quá chung chung thì phụ huynh không hiểu con cần luyện gì. Vì vậy, Học vụ cần kiểm mẫu, thử nhỏ và đọc kết quả trước khi dùng rộng.",
        "Bulk import saves time, but it can multiply mistakes quickly when the file is wrong. Report templates help teachers write consistent comments, but vague templates do not help families understand practice needs. Academic should check the template, test small, and review results before wide use.",
        "批量导入能节省时间，但文件错误时也会快速放大错误。报告模板帮助教师写出统一评价，但太笼统的模板不能帮助家长理解练习重点。教务应检查模板、小范围测试，并在大范围使用前复查结果。",
        "การนำเข้าจำนวนมากช่วยประหยัดเวลา แต่ถ้าไฟล์ผิดก็ทำให้ผิดเร็วมาก แม่แบบรายงานช่วยให้ครูเขียนความเห็นสม่ำเสมอ แต่ถ้าแม่แบบกว้างเกิน ครอบครัวจะไม่เข้าใจว่าบุตรต้องฝึกอะไร ฝ่ายวิชาการจึงควรตรวจแม่แบบ ทดลองเล็ก ๆ และอ่านผลก่อนใช้กว้าง",
        "Impor massal menghemat waktu, tetapi bisa memperbanyak kesalahan cepat jika file salah. Template laporan membantu guru menulis komentar konsisten, tetapi template yang terlalu umum tidak membantu keluarga memahami latihan. Akademik perlu cek template, coba kecil, dan baca hasil sebelum dipakai luas.",
        "Import pukal menjimatkan masa, tetapi boleh memperbanyak kesalahan cepat jika fail salah. Templat laporan membantu guru menulis komen konsisten, tetapi templat terlalu umum tidak membantu keluarga memahami latihan. Akademik perlu semak templat, cuba kecil dan baca hasil sebelum digunakan luas.",
      ), i18n(
        "Kiểm file mẫu, tên cột, dữ liệu bắt buộc, lỗi trả về, vài bản ghi sau import và nội dung mẫu báo cáo. Một file tốt phải giúp người sau hiểu dữ liệu đến từ đâu.",
        "Check the template file, column names, required data, returned errors, sample records after import, and report template text. A good file helps the next person understand where the data came from.",
        "检查模板文件、栏位名称、必填资料、错误信息、导入后的样本记录和报告模板文字。好的文件应让后来的人知道资料来源。",
        "ตรวจไฟล์แม่แบบ ชื่อคอลัมน์ ข้อมูลที่จำเป็น ข้อผิดพลาดที่แจ้ง ข้อมูลตัวอย่างหลังนำเข้า และข้อความแม่แบบรายงาน ไฟล์ที่ดีต้องช่วยให้คนถัดไปรู้ว่าข้อมูลมาจากไหน",
        "Cek file template, nama kolom, data wajib, error yang muncul, beberapa data setelah impor, dan teks template laporan. File yang baik membantu orang berikutnya tahu asal data.",
        "Semak fail templat, nama lajur, data wajib, ralat yang muncul, beberapa data selepas import dan teks templat laporan. Fail baik membantu orang seterusnya tahu asal data.",
      ), i18n(
        ["Tải hoặc mở đúng mẫu cần dùng.", "Điền dữ liệu theo cột có sẵn, không tự đổi tên cột.", "Thử với vài dòng trước khi nhập toàn bộ.", "Đọc lỗi nếu hệ thống báo lỗi.", "Sau import, mở danh sách để kiểm vài bản ghi mẫu."],
        ["Open the correct template.", "Fill data according to existing columns; do not rename them yourself.", "Test a few rows before importing all.", "Read errors if the system reports them.", "After import, open the list and check sample records."],
        ["打开正确模板。", "按现有栏位填写资料，不要自行改名。", "全部导入前先测试几行。", "如系统报错，阅读错误内容。", "导入后打开列表检查样本记录。"],
        ["เปิดแม่แบบที่ถูกต้อง", "กรอกข้อมูลตามคอลัมน์เดิม อย่าเปลี่ยนชื่อเอง", "ลองไม่กี่แถวก่อนนำเข้าทั้งหมด", "อ่านข้อความผิดพลาดถ้าระบบแจ้ง", "หลังนำเข้า เปิดรายการเพื่อตรวจข้อมูลตัวอย่าง"],
        ["Buka template yang tepat.", "Isi data sesuai kolom yang ada, jangan mengganti nama sendiri.", "Coba beberapa baris sebelum impor semua.", "Baca error jika sistem memberi tahu.", "Setelah impor, buka daftar dan cek data contoh."],
        ["Buka templat yang tepat.", "Isi data ikut lajur sedia ada, jangan menukar nama sendiri.", "Cuba beberapa baris sebelum import semua.", "Baca ralat jika sistem memberitahu.", "Selepas import, buka senarai dan semak data contoh."],
      ), i18n(
        "Đừng import đi import lại khi chưa đọc lỗi. Lỗi nhỏ ở một cột có thể tạo ra rất nhiều dữ liệu sai nếu cứ gửi lại.",
        "Do not import repeatedly before reading the error. One small column mistake can create many wrong records if resubmitted again and again.",
        "不要在未阅读错误前反复导入。一个小栏位错误如果反复提交，可能产生大量错误资料。",
        "อย่านำเข้าซ้ำ ๆ ก่อนอ่านข้อความผิดพลาด ความผิดเล็กในคอลัมน์เดียวอาจสร้างข้อมูลผิดจำนวนมากถ้าส่งซ้ำ",
        "Jangan impor berulang sebelum membaca error. Kesalahan kecil pada satu kolom bisa membuat banyak data salah jika dikirim terus.",
        "Jangan import berulang sebelum membaca ralat. Kesalahan kecil pada satu lajur boleh membuat banyak data salah jika dihantar terus.",
      ))],
      quiz: buildImportQuiz(),
    },
    {
      slug: "academic-students-attendance-certificates-notifications",
      title: i18n("Học viên, điểm danh, đánh giá, chứng chỉ và thông báo", "Students, attendance, reviews, certificates, and notices", "学生、考勤、评价、证书与通知", "นักเรียน การเข้าเรียน รีวิว ใบรับรอง และประกาศ", "Siswa, absensi, ulasan, sertifikat, dan pemberitahuan", "Pelajar, kehadiran, ulasan, sijil dan notis"),
      lessons: [lesson("academic-students-attendance-certificates-notifications", i18n("Theo dõi chất lượng lớp và gửi thông tin đúng người", "Follow class quality and send information to the right people", "跟进班级质量并把信息发给正确对象", "ติดตามคุณภาพคลาสและส่งข้อมูลให้คนที่ถูก", "Ikuti kualitas kelas dan kirim informasi ke orang tepat", "Ikuti kualiti kelas dan hantar maklumat kepada orang tepat"), "/admin/students", i18n(
        "Sau khi lớp đã chạy, công việc của Học vụ là theo dõi chất lượng: học viên có tham gia không, phụ huynh phản hồi gì, giáo viên cần hỗ trợ gì, báo cáo và chứng chỉ đã đúng chưa. Thông báo cũng cần gửi đúng nhóm, vì gửi sai người có thể làm phụ huynh hiểu nhầm hoặc lộ thông tin học tập của trẻ.",
        "After classes are running, Academic follows quality: whether students attend, what families say, what teachers need, and whether reports and certificates are correct. Notices must also reach the right group, because sending to the wrong people can confuse families or expose learning data.",
        "班级运行后，教务要跟进质量：学生是否到课、家长反馈什么、教师需要什么支持、报告和证书是否正确。通知也必须发送给正确群体，因为发错对象会让家长误解或泄露学习资料。",
        "หลังคลาสเริ่มแล้ว งานของฝ่ายวิชาการคือการติดตามคุณภาพ: นักเรียนเข้าร่วมไหม ครอบครัวสะท้อนอะไร ครูต้องการความช่วยเหลืออะไร รายงานและใบรับรองถูกไหม ประกาศก็ต้องส่งให้กลุ่มที่ถูก เพราะส่งผิดคนอาจทำให้ครอบครัวเข้าใจผิดหรือข้อมูลการเรียนของเด็กหลุด",
        "Setelah kelas berjalan, akademik mengikuti kualitas: apakah siswa hadir, apa komentar keluarga, apa yang guru butuhkan, dan apakah laporan serta sertifikat benar. Pemberitahuan juga harus sampai ke kelompok tepat karena salah kirim bisa membuat keluarga bingung atau membuka data belajar anak.",
        "Selepas kelas berjalan, akademik mengikuti kualiti: sama ada pelajar hadir, apa komen keluarga, apa yang guru perlukan dan sama ada laporan serta sijil betul. Notis juga mesti sampai kepada kumpulan tepat kerana salah hantar boleh membuat keluarga keliru atau mendedahkan data belajar anak.",
      ), i18n(
        "Kiểm hồ sơ học viên, lớp đang học, lịch sử điểm danh, phản hồi, báo cáo, chứng chỉ và nhóm nhận thông báo. Khi có vấn đề chất lượng, ghi rõ lớp, buổi học, người phụ trách và bước tiếp theo.",
        "Check student profiles, current classes, attendance history, feedback, reports, certificates, and notice recipients. When quality issues appear, record class, session, owner, and next step.",
        "检查学生档案、当前班级、考勤历史、反馈、报告、证书和通知对象。出现质量问题时，记录班级、课次、负责人和下一步。",
        "ตรวจโปรไฟล์นักเรียน คลาสที่เรียน ประวัติการเข้าเรียน ความเห็น รายงาน ใบรับรอง และผู้รับประกาศ เมื่อมีปัญหาคุณภาพ ให้จดคลาส คาบ ผู้รับผิดชอบ และขั้นตอนถัดไป",
        "Cek profil siswa, kelas aktif, riwayat absensi, umpan balik, laporan, sertifikat, dan penerima pemberitahuan. Saat ada masalah kualitas, catat kelas, sesi, penanggung jawab, dan langkah berikutnya.",
        "Semak profil pelajar, kelas aktif, sejarah kehadiran, maklum balas, laporan, sijil dan penerima notis. Apabila ada isu kualiti, catat kelas, sesi, penanggungjawab dan langkah seterusnya.",
      ), i18n(
        ["Mở hồ sơ hoặc danh sách học viên cần kiểm.", "Đối chiếu lớp, điểm danh và phản hồi liên quan.", "Kiểm báo cáo hoặc chứng chỉ trước khi gửi.", "Khi gửi thông báo, chọn đúng nhóm nhận.", "Theo dõi lại sau khi đã xử lý vấn đề chất lượng."],
        ["Open the student record or list to review.", "Compare class, attendance, and related feedback.", "Check reports or certificates before sending.", "When sending notices, choose the right audience.", "Follow up after a quality issue is handled."],
        ["打开要查看的学生档案或列表。", "核对班级、考勤和相关反馈。", "发送前检查报告或证书。", "发送通知时选择正确对象。", "质量问题处理后继续跟进。"],
        ["เปิดโปรไฟล์หรือรายชื่อนักเรียนที่ต้องตรวจ", "เทียบคลาส การเข้าเรียน และความเห็นที่เกี่ยวข้อง", "ตรวจรายงานหรือใบรับรองก่อนส่ง", "เมื่อส่งประกาศ ให้เลือกกลุ่มผู้รับให้ถูก", "ติดตามหลังจัดการปัญหาคุณภาพแล้ว"],
        ["Buka data atau daftar siswa yang perlu dicek.", "Cocokkan kelas, absensi, dan umpan balik terkait.", "Cek laporan atau sertifikat sebelum mengirim.", "Saat mengirim pemberitahuan, pilih penerima yang tepat.", "Tindak lanjuti setelah masalah kualitas ditangani."],
        ["Buka data atau senarai pelajar yang perlu disemak.", "Padankan kelas, kehadiran dan maklum balas berkaitan.", "Semak laporan atau sijil sebelum menghantar.", "Semasa menghantar notis, pilih penerima yang tepat.", "Susuli selepas isu kualiti dikendalikan."],
      ), i18n(
        "Đừng gửi thông báo chung khi nội dung chỉ liên quan một lớp hoặc một học viên. Gửi rộng quá mức làm người nhận rối và có thể lộ dữ liệu riêng.",
        "Do not send a general notice when the content concerns only one class or one student. Over-sending confuses recipients and may expose private data.",
        "当内容只涉及一个班或一名学生时，不要发送全体通知。过度发送会让收件人困惑，也可能泄露私人资料。",
        "อย่าส่งประกาศทั่วไปเมื่อเนื้อหาเกี่ยวกับคลาสเดียวหรือนักเรียนคนเดียว การส่งกว้างเกินทำให้ผู้รับสับสนและอาจเปิดเผยข้อมูลส่วนตัว",
        "Jangan mengirim pemberitahuan umum saat isi hanya tentang satu kelas atau satu siswa. Terlalu luas membuat penerima bingung dan bisa membuka data pribadi.",
        "Jangan menghantar notis umum apabila kandungan hanya tentang satu kelas atau satu pelajar. Terlalu luas membuat penerima keliru dan boleh mendedahkan data peribadi.",
      ), 480)],
      quiz: buildQualityQuiz(),
    },
  ];
  return course;
}
