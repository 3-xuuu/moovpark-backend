const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

const i18n = (vi, en, zh, th, id, ms) => ({ vi, en, zh, th, id, ms });

const practiceLabel = i18n(
  "Mở màn hình quét cổng",
  "Open gate scanner screen",
  "打开门禁扫码页面",
  "เปิดหน้าสแกนประตู",
  "Buka layar pemindai gerbang",
  "Buka skrin pengimbas pintu",
);

const headings = {
  check: i18n("Thông tin cần nhìn", "What to check", "需要查看的信息", "ข้อมูลที่ต้องดู", "Informasi yang perlu dilihat", "Maklumat yang perlu dilihat"),
  steps: i18n("Quy trình thao tác", "Operating steps", "操作步骤", "ขั้นตอนการทำงาน", "Langkah kerja", "Langkah kerja"),
  avoid: i18n("Lỗi cần tránh", "Mistake to avoid", "需要避免的错误", "ข้อผิดพลาดที่ควรหลีกเลี่ยง", "Kesalahan yang perlu dihindari", "Kesilapan yang perlu dielakkan"),
};

function content(title, sections) {
  return Object.fromEntries(LANGS.map((lang) => [
    lang,
    [
      `## ${title[lang]}`,
      "",
      ...sections.flatMap((section) => [
        `### ${section.title[lang]}`,
        "",
        section.body[lang],
        "",
        `#### ${headings.check[lang]}`,
        "",
        section.check[lang],
        "",
        `#### ${headings.steps[lang]}`,
        "",
        section.steps[lang].map((step) => `- ${step}`).join("\n"),
        "",
        `#### ${headings.avoid[lang]}`,
        "",
        section.avoid[lang],
        "",
      ]),
    ].join("\n").replace(/\n{3,}/g, "\n\n").trim(),
  ]));
}

function lesson(slug, title, sections, durationSec) {
  return {
    slug,
    title,
    lessonType: "VIDEO",
    content: content(title, sections),
    practicePath: "https://staff.moovpark.com/",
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
    explanation,
  };
}

const wrong = {
  checkinForLook: i18n("Dùng check-in chỉ để xem thông tin", "Use check-in only to view information", "只为查看资料而使用签到", "ใช้เช็กอินเพื่อดูข้อมูลอย่างเดียว", "Memakai check-in hanya untuk melihat informasi", "Guna daftar masuk hanya untuk melihat maklumat"),
  guess: i18n("Tự đoán rồi cho qua", "Guess and let the person pass", "猜测后放行", "เดาแล้วให้ผ่าน", "Menebak lalu membiarkan masuk", "Meneka lalu membenarkan masuk"),
  delete: i18n("Xóa lịch sử quét", "Delete scan history", "删除扫码历史", "ลบประวัติการสแกน", "Menghapus riwayat pindai", "Memadam sejarah imbas"),
  payroll: i18n("Chuyển sang bảng lương", "Send to the salary desk", "转到工资表", "ส่งไปเรื่องเงินเดือน", "Kirim ke gaji", "Hantar ke gaji"),
  recruit: i18n("Chuyển sang tuyển dụng", "Send to the hiring desk", "转到招聘", "ส่งไปสรรหา", "Kirim ke rekrutmen", "Hantar ke rekrutmen"),
  keepScanning: i18n("Quét lại liên tục", "Keep scanning repeatedly", "连续反复扫码", "สแกนซ้ำต่อเนื่อง", "Memindai berulang-ulang", "Mengimbas berulang-ulang"),
};

const modeNames = {
  lookup: i18n("Chế độ xem thông tin", "Information lookup mode", "信息查看模式", "โหมดดูข้อมูล", "Mode lihat informasi", "Mod lihat maklumat"),
  checkin: i18n("Chế độ check-in vào lớp", "Class check-in mode", "班级签到模式", "โหมดเช็กอินเข้าคลาส", "Mode check-in kelas", "Mod daftar masuk kelas"),
  event: i18n("Chế độ vé sự kiện", "Event ticket mode", "活动票模式", "โหมดบัตรกิจกรรม", "Mode tiket acara", "Mod tiket acara"),
  history: i18n("Lịch sử quét", "Scan history", "扫码历史", "ประวัติการสแกน", "Riwayat pindai", "Sejarah imbas"),
};

const handoff = {
  receptionAccountant: i18n("Lễ tân hoặc kế toán", "Reception or accountant", "前台或会计", "พนักงานต้อนรับหรือนักบัญชี", "Resepsionis atau akuntan", "Penyambut tetamu atau akauntan"),
  academicReception: i18n("Học vụ hoặc lễ tân", "Academic staff or reception", "学务或前台", "ฝ่ายวิชาการหรือพนักงานต้อนรับ", "Akademik atau resepsionis", "Akademik atau penyambut tetamu"),
  supervisor: i18n("Người phụ trách ca trực", "Shift supervisor", "值班负责人", "หัวหน้ากะ", "Penanggung jawab shift", "Penanggungjawab syif"),
};

const correctScanSections = [
  {
    title: i18n("Chọn đúng chế độ trước khi quét", "Choose the right mode before scanning", "扫码前选择正确模式", "เลือกโหมดให้ถูกก่อนสแกน", "Pilih mode yang tepat sebelum memindai", "Pilih mod yang tepat sebelum mengimbas"),
    body: i18n(
      "Nhân viên quét cổng chỉ cần nhớ ba việc chính. Nếu phụ huynh hoặc học viên chỉ hỏi còn bao nhiêu lượt, dùng chế độ xem thông tin để đọc mã mà không trừ lượt. Nếu học viên vào lớp đúng buổi, dùng chế độ check-in để ghi nhận lượt vào cổng. Nếu khách đến sự kiện, dùng chế độ vé sự kiện. Chọn đúng chế độ giúp dòng người đi qua cổng nhanh nhưng vẫn giữ dữ liệu chính xác.",
      "Gate staff need three simple choices. Use lookup to read a pass without consuming it, class check-in for a real class entry, and event mode for event tickets.",
      "门禁人员只需记住三个选择：查看信息不扣次数，班级签到用于真实入班，活动票模式用于活动入场。",
      "พนักงานประตูจำสามอย่างพอ: ดูข้อมูลไม่หักสิทธิ์ เช็กอินเมื่อเข้าเรียนจริง และใช้บัตรกิจกรรมเมื่อลูกค้ามางาน",
      "Petugas gerbang cukup mengingat tiga pilihan: lihat informasi tanpa mengurangi kuota, check-in kelas untuk masuk kelas, dan tiket acara untuk acara.",
      "Petugas pintu cukup mengingat tiga pilihan: lihat maklumat tanpa mengurangkan kuota, daftar masuk kelas untuk masuk kelas dan tiket acara untuk acara.",
    ),
    check: i18n(
      "Trước khi đưa camera vào mã, nhìn chế độ đang chọn, tên lớp nếu có, tên học viên sau khi quét, số lượt còn lại và thông báo thành công hoặc từ chối. Nếu chưa chắc, dừng lại dùng chế độ xem thông tin.",
      "Before scanning, check the selected mode, class if shown, student name, remaining passes, and success or rejection message.",
      "扫码前检查所选模式、班级、学生姓名、剩余次数以及成功或拒绝提示。",
      "ก่อนสแกนให้ดูโหมด คลาสถ้ามี ชื่อนักเรียน จำนวนคงเหลือ และข้อความสำเร็จหรือถูกปฏิเสธ",
      "Sebelum memindai, cek mode, kelas jika ada, nama siswa, sisa kuota, dan pesan berhasil atau ditolak.",
      "Sebelum mengimbas, semak mod, kelas jika ada, nama pelajar, baki kuota dan mesej berjaya atau ditolak.",
    ),
    steps: i18n(
      ["Mở trang quét cổng.", "Chọn chế độ theo mục đích thật.", "Đưa mã vào camera một lần rõ ràng.", "Đọc kết quả trước khi quét người tiếp theo.", "Nếu chỉ cần kiểm thông tin, quay về chế độ xem thông tin."],
      ["Open the scanner page.", "Choose the mode by real purpose.", "Scan the code once clearly.", "Read the result before the next person.", "Use lookup when only checking information."],
      ["打开扫码页面。", "按真实目的选择模式。", "清楚扫码一次。", "先读结果再扫下一位。", "只查资料时使用查看模式。"],
      ["เปิดหน้าสแกน", "เลือกโหมดตามจุดประสงค์จริง", "สแกนรหัสให้ชัดครั้งเดียว", "อ่านผลก่อนสแกนคนถัดไป", "ถ้าดูข้อมูลอย่างเดียวให้ใช้โหมดดูข้อมูล"],
      ["Buka halaman pemindai.", "Pilih mode sesuai tujuan nyata.", "Pindai kode sekali dengan jelas.", "Baca hasil sebelum orang berikutnya.", "Gunakan mode lihat informasi bila hanya mengecek."],
      ["Buka halaman pengimbas.", "Pilih mod ikut tujuan sebenar.", "Imbas kod sekali dengan jelas.", "Baca hasil sebelum orang seterusnya.", "Guna mod lihat maklumat jika hanya menyemak."],
    ),
    avoid: i18n(
      "Đừng để màn hình ở chế độ cũ sau khi xử lý người trước. Sai chế độ có thể làm trừ lượt nhầm hoặc khiến vé sự kiện bị xử lý như lượt học.",
      "Do not leave the previous mode active. The wrong mode can consume a pass or treat an event ticket like a class pass.",
      "不要沿用上一位的模式。错误模式可能误扣次数，或把活动票当成上课次数。",
      "อย่าปล่อยโหมดเดิมค้างไว้ โหมดผิดอาจหักสิทธิ์ผิดหรือเอาบัตรกิจกรรมไปนับเหมือนคลาส",
      "Jangan membiarkan mode orang sebelumnya. Mode salah bisa mengurangi kuota atau memperlakukan tiket acara seperti kuota kelas.",
      "Jangan biarkan mod orang sebelumnya. Mod salah boleh mengurangkan kuota atau melayan tiket acara seperti kuota kelas.",
    ),
  },
  {
    title: i18n("Quét đúng lớp, đúng buổi", "Scan the right class and session", "扫码到正确班级和课次", "สแกนให้ตรงคลาสและรอบเรียน", "Pindai kelas dan sesi yang benar", "Imbas kelas dan sesi yang betul"),
    body: i18n(
      "Khi học viên vào lớp, việc quan trọng nhất là đúng người, đúng lớp và đúng buổi. Nếu học viên học bù, đổi ca hoặc phụ huynh nói lịch đã đổi, nhân viên quét cổng không cần tự quyết. Hãy dùng màn hình để kiểm thông tin, rồi chuyển lễ tân hoặc học vụ nếu lịch không khớp. Một lần quét đúng giúp điểm danh, lượt MoovPass và báo cáo sau này khớp nhau.",
      "For class entry, the important match is student, class, and session. If a student changes session, gate staff should verify and hand off instead of deciding alone.",
      "入班时要匹配学生、班级和课次。若学生换课次，门禁人员应核实并转交，不要自行决定。",
      "เมื่อเข้าเรียน ต้องตรงนักเรียน คลาส และรอบ หากเปลี่ยนรอบ ให้ตรวจแล้วส่งต่อ ไม่ตัดสินใจเอง",
      "Saat masuk kelas, yang harus cocok adalah siswa, kelas, dan sesi. Jika siswa pindah sesi, petugas perlu memeriksa dan menyerahkan.",
      "Semasa masuk kelas, yang perlu padan ialah pelajar, kelas dan sesi. Jika pelajar tukar sesi, petugas perlu menyemak dan menyerahkan.",
    ),
    check: i18n(
      "Nhìn tên học viên, lớp đang chọn, thời gian buổi học, kết quả quét và lý do từ chối nếu có. Nếu lớp trên màn hình khác lớp học viên nói, hãy dừng lại để kiểm.",
      "Check student name, selected class, session time, scan result, and rejection reason.",
      "检查学生姓名、所选班级、课次时间、扫码结果和拒绝原因。",
      "ตรวจชื่อนักเรียน คลาสที่เลือก เวลาเรียน ผลสแกน และเหตุผลปฏิเสธ",
      "Cek nama siswa, kelas yang dipilih, waktu sesi, hasil pindai, dan alasan ditolak.",
      "Semak nama pelajar, kelas dipilih, masa sesi, hasil imbas dan sebab ditolak.",
    ),
    steps: i18n(
      ["Chọn lớp hoặc buổi học trước giờ cao điểm.", "Quét mã của đúng học viên.", "Đọc tên và kết quả trên màn hình.", "Nếu báo sai lớp hoặc sai buổi, chuyển người phụ trách kiểm lịch.", "Không quét tiếp cho đến khi đã hiểu kết quả."],
      ["Select class or session before rush time.", "Scan the student's code.", "Read the name and result.", "Hand off wrong class or session.", "Do not continue until the result is clear."],
      ["高峰前选择班级或课次。", "扫描学生本人的码。", "读取姓名和结果。", "班级或课次错误时转交。", "结果清楚前不要继续扫码。"],
      ["เลือกคลาสหรือรอบก่อนช่วงคนเยอะ", "สแกนรหัสของนักเรียน", "อ่านชื่อและผล", "ถ้าคลาสหรือรอบผิดให้ส่งต่อ", "อย่าสแกนต่อจนกว่าจะเข้าใจผล"],
      ["Pilih kelas atau sesi sebelum jam ramai.", "Pindai kode siswa.", "Baca nama dan hasil.", "Serahkan jika kelas atau sesi salah.", "Jangan lanjut sebelum hasil jelas."],
      ["Pilih kelas atau sesi sebelum waktu ramai.", "Imbas kod pelajar.", "Baca nama dan hasil.", "Serahkan jika kelas atau sesi salah.", "Jangan teruskan sebelum hasil jelas."],
    ),
    avoid: i18n(
      "Đừng cho học viên qua chỉ vì “em học lớp này mà”. Nếu hệ thống báo sai lớp hoặc sai buổi, cần có người phụ trách lịch xác nhận.",
      "Do not let a student pass only because they say it is their class. A schedule owner should confirm mismatches.",
      "不要只因学生说是这个班就放行。班级或课次不匹配时需要排课负责人确认。",
      "อย่าให้ผ่านเพียงเพราะนักเรียนบอกว่าเป็นคลาสตน ถ้าไม่ตรงต้องให้ผู้ดูแลตารางยืนยัน",
      "Jangan membiarkan masuk hanya karena siswa berkata itu kelasnya. Ketidaksesuaian perlu dikonfirmasi pengelola jadwal.",
      "Jangan membenarkan masuk hanya kerana pelajar berkata itu kelasnya. Ketidakpadanan perlu disahkan pengurus jadual.",
    ),
  },
  {
    title: i18n("Quét vé sự kiện", "Scan event tickets", "扫描活动票", "สแกนบัตรกิจกรรม", "Memindai tiket acara", "Mengimbas tiket acara"),
    body: i18n(
      "Vé sự kiện khác với lượt vào lớp. Một vé có thể đại diện cho một khách, một nhóm khách hoặc một lần tham dự sự kiện. Khi khách đến sự kiện, hãy chọn chế độ vé sự kiện trước khi quét. Nếu dùng nhầm chế độ check-in lớp, kết quả có thể báo lỗi hoặc làm nhân viên hiểu sai tình trạng vé.",
      "Event tickets are different from class passes. Choose event mode before scanning an event guest.",
      "活动票不同于上课次数。活动客人到场时，扫码前先选择活动票模式。",
      "บัตรกิจกรรมต่างจากสิทธิ์เข้าเรียน เมื่อลูกค้ามางานให้เลือกโหมดบัตรกิจกรรมก่อนสแกน",
      "Tiket acara berbeda dari kuota kelas. Pilih mode tiket acara sebelum memindai tamu acara.",
      "Tiket acara berbeza daripada kuota kelas. Pilih mod tiket acara sebelum mengimbas tetamu acara.",
    ),
    check: i18n(
      "Kiểm tên sự kiện, tên vé, số người nếu là vé nhóm, trạng thái đã vào hay chưa, và thông báo thành công hoặc từ chối.",
      "Check event name, ticket name, group size, entry status, and success or rejection message.",
      "检查活动名称、票名、团体人数、入场状态以及成功或拒绝提示。",
      "ตรวจชื่องาน ชื่อบัตร จำนวนคนถ้าเป็นกลุ่ม สถานะเข้า และข้อความสำเร็จหรือถูกปฏิเสธ",
      "Cek nama acara, nama tiket, jumlah orang bila grup, status masuk, dan pesan berhasil atau ditolak.",
      "Semak nama acara, nama tiket, bilangan orang jika kumpulan, status masuk dan mesej berjaya atau ditolak.",
    ),
    steps: i18n(
      ["Chọn chế độ vé sự kiện.", "Quét mã khách đưa.", "Đọc tên sự kiện và trạng thái vé.", "Nếu là vé nhóm, xác nhận số người.", "Nếu mã không đúng loại, chuyển sang xem thông tin để kiểm."],
      ["Choose event mode.", "Scan the guest code.", "Read event and ticket status.", "Confirm group size if needed.", "Use lookup if the code is unclear."],
      ["选择活动票模式。", "扫描客人提供的码。", "读取活动和票状态。", "必要时确认团体人数。", "码类型不清时用查看模式。"],
      ["เลือกโหมดบัตรกิจกรรม", "สแกนรหัสของลูกค้า", "อ่านงานและสถานะบัตร", "ยืนยันจำนวนคนถ้าเป็นกลุ่ม", "ถ้ารหัสไม่ชัดให้ใช้โหมดดูข้อมูล"],
      ["Pilih mode tiket acara.", "Pindai kode tamu.", "Baca acara dan status tiket.", "Konfirmasi jumlah orang bila perlu.", "Gunakan mode lihat informasi jika kode tidak jelas."],
      ["Pilih mod tiket acara.", "Imbas kod tetamu.", "Baca acara dan status tiket.", "Sahkan bilangan orang jika perlu.", "Guna mod lihat maklumat jika kod tidak jelas."],
    ),
    avoid: i18n(
      "Đừng xử lý vé sự kiện như lượt học. Vé sự kiện cần đọc tên sự kiện và trạng thái vé, không chỉ nhìn số lượt còn lại.",
      "Do not handle an event ticket like a class pass. Read the event and ticket status.",
      "不要把活动票当成上课次数处理。需要读取活动和票状态。",
      "อย่าจัดการบัตรกิจกรรมเหมือนสิทธิ์เข้าเรียน ต้องอ่านงานและสถานะบัตร",
      "Jangan menangani tiket acara seperti kuota kelas. Baca acara dan status tiket.",
      "Jangan mengurus tiket acara seperti kuota kelas. Baca acara dan status tiket.",
    ),
  },
];

const failureSections = [
  {
    title: i18n("Khi mã hết lượt, sai lớp hoặc sai buổi", "When a code has no passes or wrong class/session", "次数用完或班级课次不对时", "เมื่อหมดสิทธิ์หรือคลาส/รอบไม่ถูก", "Saat kuota habis atau kelas/sesi salah", "Apabila kuota habis atau kelas/sesi salah"),
    body: i18n(
      "Quét không thành công không có nghĩa là nhân viên cổng phải giải quyết mọi thứ ngay tại chỗ. Nhiệm vụ chính là đọc đúng lý do, giữ hàng chờ trật tự và chuyển đúng người. Hết lượt thường liên quan lễ tân hoặc kế toán. Sai lớp hoặc sai buổi thường liên quan lễ tân hoặc học vụ. Mã không khớp học viên thì cần kiểm lại mã của phụ huynh.",
      "A failed scan does not mean gate staff must solve everything. Read the reason, keep the queue calm, and hand off to the right role.",
      "扫码失败不代表门禁人员要当场解决全部问题。要读清原因、维持队伍，并转交正确角色。",
      "สแกนไม่ผ่านไม่ได้แปลว่าพนักงานประตูต้องแก้ทุกอย่าง ให้ดูเหตุผล คุมแถว และส่งต่อให้ถูกคน",
      "Pindai gagal bukan berarti petugas gerbang menyelesaikan semua. Baca alasan, jaga antrean, dan serahkan ke peran tepat.",
      "Imbas gagal bukan bermaksud petugas pintu menyelesaikan semua. Baca sebab, jaga barisan dan serahkan kepada peranan tepat.",
    ),
    check: i18n(
      "Nhìn lý do từ chối, tên học viên, lớp, buổi học, số lượt còn lại và thời điểm quét. Nếu người học đang đứng ở cổng, nói ngắn gọn trạng thái và hướng họ đến quầy phù hợp.",
      "Check rejection reason, student, class, session, remaining passes, and scan time.",
      "查看拒绝原因、学生、班级、课次、剩余次数和扫码时间。",
      "ตรวจเหตุผลปฏิเสธ นักเรียน คลาส รอบเรียน จำนวนคงเหลือ และเวลาสแกน",
      "Cek alasan ditolak, siswa, kelas, sesi, sisa kuota, dan waktu pindai.",
      "Semak sebab ditolak, pelajar, kelas, sesi, baki kuota dan masa imbas.",
    ),
    steps: i18n(
      ["Đọc thông báo lỗi trên màn hình.", "Dùng chế độ xem thông tin để kiểm lại mã.", "Nếu hết lượt, chuyển lễ tân hoặc kế toán.", "Nếu sai lớp hoặc sai buổi, chuyển lễ tân hoặc học vụ.", "Ghi lại trường hợp nếu cần người phụ trách xử lý tiếp."],
      ["Read the error message.", "Use lookup to recheck the code.", "No passes goes to reception or accountant.", "Wrong class or session goes to reception or academic staff.", "Record the case if follow-up is needed."],
      ["读取错误提示。", "用查看模式复查码。", "次数用完转前台或会计。", "班级或课次错误转前台或学务。", "需要跟进时记录情况。"],
      ["อ่านข้อความผิดพลาด", "ใช้โหมดดูข้อมูลตรวจรหัสอีกครั้ง", "หมดสิทธิ์ให้ส่งต่อพนักงานต้อนรับหรือนักบัญชี", "คลาสหรือรอบผิดให้ส่งต่อพนักงานต้อนรับหรือวิชาการ", "ถ้าต้องตามต่อให้บันทึกไว้"],
      ["Baca pesan error.", "Gunakan mode lihat informasi untuk cek ulang kode.", "Kuota habis ke resepsionis atau akuntan.", "Kelas atau sesi salah ke resepsionis atau akademik.", "Catat kasus bila perlu tindak lanjut."],
      ["Baca mesej ralat.", "Guna mod lihat maklumat untuk semak semula kod.", "Kuota habis kepada penyambut tetamu atau akauntan.", "Kelas atau sesi salah kepada penyambut tetamu atau akademik.", "Catat kes jika perlu susulan."],
    ),
    avoid: i18n(
      "Đừng tự cho qua chỉ vì phụ huynh nói đã đóng tiền. Nếu không có xác nhận trên hệ thống, việc cho qua sẽ làm lệch lịch sử quét và khó đối soát sau đó.",
      "Do not let someone pass only because a parent says payment was made. Without system confirmation, history and reconciliation become wrong.",
      "不要只因家长说已付款就放行。没有系统确认会导致扫码历史和对账错误。",
      "อย่าให้ผ่านเพียงเพราะผู้ปกครองบอกว่าจ่ายแล้ว หากไม่มีข้อมูลยืนยัน ประวัติและการกระทบยอดจะผิด",
      "Jangan membiarkan masuk hanya karena orang tua berkata sudah bayar. Tanpa konfirmasi sistem, riwayat dan rekonsiliasi salah.",
      "Jangan membenarkan masuk hanya kerana ibu bapa berkata sudah bayar. Tanpa pengesahan sistem, sejarah dan rekonsiliasi salah.",
    ),
  },
  {
    title: i18n("Khi mạng hoặc thiết bị gặp sự cố", "When network or device has an issue", "网络或设备出问题时", "เมื่อเครือข่ายหรืออุปกรณ์มีปัญหา", "Saat jaringan atau perangkat bermasalah", "Apabila rangkaian atau peranti bermasalah"),
    body: i18n(
      "Có lúc mã đúng nhưng điện thoại, camera hoặc mạng làm quét không ổn định. Khi đó đừng quét liên tục làm phụ huynh sốt ruột. Hãy kiểm kết nối, lau camera, tăng sáng mã QR, và thử lại một lần rõ ràng. Nếu vẫn lỗi, ghi thời gian, mã hoặc tên học viên, rồi chuyển người phụ trách ca để quyết định cách xử lý tạm thời.",
      "Sometimes the code is valid but the phone, camera, or network is unstable. Check basics before repeated scans.",
      "有时码是对的，但手机、相机或网络不稳定。反复扫码前先检查基本情况。",
      "บางครั้งรหัสถูกแต่โทรศัพท์ กล้อง หรือเครือข่ายไม่เสถียร ให้ตรวจพื้นฐานก่อนสแกนซ้ำ",
      "Kadang kode benar tetapi ponsel, kamera, atau jaringan tidak stabil. Cek hal dasar sebelum memindai ulang berkali-kali.",
      "Kadang kod betul tetapi telefon, kamera atau rangkaian tidak stabil. Semak perkara asas sebelum mengimbas berulang kali.",
    ),
    check: i18n(
      "Kiểm mạng, quyền camera, độ sáng màn hình QR, camera có bẩn không, và trang có đang tải xong chưa. Nếu thiết bị khác hoạt động bình thường, vấn đề có thể nằm ở máy đang dùng.",
      "Check network, camera permission, QR brightness, camera cleanliness, and page loading.",
      "检查网络、相机权限、二维码亮度、镜头是否干净以及页面是否加载完成。",
      "ตรวจเครือข่าย สิทธิ์กล้อง ความสว่าง QR ความสะอาดกล้อง และหน้าโหลดเสร็จหรือยัง",
      "Cek jaringan, izin kamera, kecerahan QR, kebersihan kamera, dan halaman sudah selesai dimuat.",
      "Semak rangkaian, izin kamera, kecerahan QR, kebersihan kamera dan halaman sudah selesai dimuat.",
    ),
    steps: i18n(
      ["Dừng quét liên tục.", "Kiểm mạng và quyền camera.", "Lau camera hoặc yêu cầu phụ huynh tăng sáng mã.", "Thử lại một lần rõ ràng.", "Nếu vẫn lỗi, ghi thông tin và gọi người phụ trách ca."],
      ["Stop repeated scans.", "Check network and camera access.", "Clean camera or ask for brighter QR.", "Try once clearly.", "If still failing, record details and call the supervisor."],
      ["停止反复扫码。", "检查网络和相机权限。", "清洁镜头或请家长调亮二维码。", "清楚重试一次。", "仍失败时记录并联系值班负责人。"],
      ["หยุดสแกนซ้ำ", "ตรวจเครือข่ายและสิทธิ์กล้อง", "เช็ดกล้องหรือให้ผู้ปกครองเพิ่มความสว่าง QR", "ลองใหม่ให้ชัดหนึ่งครั้ง", "ถ้ายังไม่ได้ให้จดข้อมูลและเรียกหัวหน้ากะ"],
      ["Berhenti memindai berulang.", "Cek jaringan dan akses kamera.", "Bersihkan kamera atau minta QR lebih terang.", "Coba sekali dengan jelas.", "Jika masih gagal, catat detail dan panggil penanggung jawab shift."],
      ["Berhenti mengimbas berulang.", "Semak rangkaian dan akses kamera.", "Bersihkan kamera atau minta QR lebih terang.", "Cuba sekali dengan jelas.", "Jika masih gagal, catat butiran dan panggil penanggungjawab syif."],
    ),
    avoid: i18n(
      "Đừng vừa mất mạng vừa cho qua miệng mà không ghi nhận. Nếu cần xử lý tạm, phải có người phụ trách ca đồng ý và ghi lại để cập nhật sau.",
      "Do not allow entry verbally during an outage without recording it. Temporary handling needs supervisor approval and a note.",
      "断网时不要口头放行却不记录。临时处理需要值班负责人同意并备注。",
      "ตอนเน็ตล่มอย่าให้ผ่านด้วยคำพูดโดยไม่บันทึก การจัดการชั่วคราวต้องมีหัวหน้ากะเห็นชอบและจดไว้",
      "Saat jaringan mati, jangan mengizinkan masuk tanpa catatan. Penanganan sementara perlu persetujuan supervisor dan catatan.",
      "Semasa rangkaian putus, jangan benarkan masuk tanpa catatan. Pengendalian sementara perlu persetujuan penyelia dan nota.",
    ),
  },
  {
    title: i18n("Ghi nhận và chuyển đúng người", "Record and hand off correctly", "记录并正确转交", "บันทึกและส่งต่อให้ถูกคน", "Catat dan serahkan dengan tepat", "Catat dan serahkan dengan tepat"),
    body: i18n(
      "Nhân viên quét cổng không cần xử lý thanh toán, đổi lịch học hay sửa hồ sơ. Nhưng nhân viên cổng là người thấy sự cố đầu tiên, nên thông tin ghi lại rất quan trọng. Một ghi chú tốt gồm tên học viên, mã hoặc ảnh mã nếu được phép, thời gian quét, thông báo lỗi, lớp hoặc sự kiện liên quan và người đã nhận xử lý tiếp.",
      "Gate staff do not handle payment, schedule changes, or profile edits, but their first note is important.",
      "门禁人员不处理付款、改课或修改档案，但第一手记录非常重要。",
      "พนักงานประตูไม่จัดการเงิน เปลี่ยนตาราง หรือแก้โปรไฟล์ แต่บันทึกแรกสำคัญมาก",
      "Petugas gerbang tidak menangani pembayaran, perubahan jadwal, atau edit profil, tetapi catatan pertama sangat penting.",
      "Petugas pintu tidak mengurus bayaran, perubahan jadual atau edit profil, tetapi catatan pertama sangat penting.",
    ),
    check: i18n(
      "Cần có tên học viên hoặc khách, thời gian, chế độ quét, kết quả, lý do lỗi, lớp hoặc sự kiện, và bộ phận đã nhận xử lý. Ghi càng rõ thì phụ huynh càng ít phải kể lại.",
      "Record person, time, mode, result, reason, class or event, and receiving team.",
      "记录人员、时间、模式、结果、原因、班级或活动以及接收团队。",
      "บันทึกคน เวลา โหมด ผล เหตุผล คลาสหรืองาน และทีมที่รับต่อ",
      "Catat orang, waktu, mode, hasil, alasan, kelas atau acara, dan tim penerima.",
      "Catat orang, masa, mod, hasil, sebab, kelas atau acara dan pasukan penerima.",
    ),
    steps: i18n(
      ["Nói ngắn gọn tình trạng cho phụ huynh.", "Ghi thông tin chính của lần quét.", "Chuyển đúng quầy hoặc người phụ trách.", "Không hứa điều ngoài phạm vi.", "Cuối ca xem lại các ca chưa xong."],
      ["Explain the status briefly.", "Record scan details.", "Hand off to the right desk or owner.", "Do not promise outside your scope.", "Review unfinished cases at shift end."],
      ["简短说明状态。", "记录扫码细节。", "转交正确柜台或负责人。", "不要承诺职责外事项。", "班次结束复查未完成案例。"],
      ["อธิบายสถานะสั้น ๆ", "บันทึกรายละเอียดการสแกน", "ส่งต่อเคาน์เตอร์หรือผู้รับผิดชอบถูก", "อย่าสัญญานอกหน้าที่", "ท้ายกะทบทวนเคสที่ยังไม่จบ"],
      ["Jelaskan status singkat.", "Catat detail pindai.", "Serahkan ke meja atau pemilik tepat.", "Jangan menjanjikan hal di luar tugas.", "Tinjau kasus belum selesai di akhir shift."],
      ["Terangkan status ringkas.", "Catat butiran imbas.", "Serahkan ke kaunter atau pemilik tepat.", "Jangan menjanjikan hal di luar tugas.", "Semak kes belum selesai pada akhir syif."],
    ),
    avoid: i18n(
      "Đừng nói “cứ vào đi rồi tính sau” nếu chưa có ghi nhận. Câu nói đó làm phụ huynh yên tâm trong vài phút nhưng khiến đội sau khó xử lý.",
      "Do not say “go in first, we will fix later” without a record. It helps for minutes but hurts follow-up.",
      "没有记录时不要说“先进去，之后再处理”。这会让后续团队难处理。",
      "อย่าพูดว่า เข้าไปก่อนเดี๋ยวค่อยแก้ หากยังไม่บันทึก จะทำให้ทีมถัดไปจัดการยาก",
      "Jangan berkata “masuk dulu, nanti diperbaiki” tanpa catatan. Itu menyulitkan tindak lanjut.",
      "Jangan berkata “masuk dahulu, nanti dibaiki” tanpa catatan. Itu menyukarkan susulan.",
    ),
  },
];

function buildCorrectQuiz() {
  return {
    questions: [
      question(
        i18n("Khi chỉ cần xem mã còn bao nhiêu lượt, nên dùng chế độ nào?", "When only checking remaining passes, which mode should be used?", "只查看剩余次数时应使用哪种模式？", "ถ้าต้องดูจำนวนคงเหลือเท่านั้น ควรใช้โหมดใด?", "Saat hanya mengecek sisa kuota, mode apa yang dipakai?", "Apabila hanya menyemak baki kuota, mod apa digunakan?"),
        modeNames.lookup,
        modeNames.checkin,
        modeNames.event,
        wrong.payroll,
        i18n("Chế độ xem thông tin chỉ đọc dữ liệu và không trừ lượt.", "Lookup only reads data and does not consume a pass.", "查看模式只读取资料，不扣次数。", "โหมดดูข้อมูลอ่านอย่างเดียวและไม่หักสิทธิ์", "Mode lihat informasi hanya membaca data dan tidak mengurangi kuota.", "Mod lihat maklumat hanya membaca data dan tidak mengurangkan kuota."),
      ),
      question(
        i18n("Khi học viên vào lớp đúng buổi và cần ghi nhận lượt vào, dùng chế độ nào?", "When a student enters the correct class session, which mode records entry?", "学生进入正确课次时，哪种模式记录入场？", "เมื่อนักเรียนเข้าเรียนตรงรอบ โหมดใดบันทึกการเข้า?", "Saat siswa masuk sesi kelas yang benar, mode apa mencatat masuk?", "Apabila pelajar masuk sesi kelas yang betul, mod apa mencatat masuk?"),
        modeNames.checkin,
        modeNames.lookup,
        modeNames.event,
        wrong.recruit,
        i18n("Check-in dùng cho lượt vào lớp thật và có thể trừ lượt.", "Class check-in is for real class entry and may consume a pass.", "班级签到用于真实入班，并可能扣次数。", "เช็กอินใช้เมื่อเข้าเรียนจริงและอาจหักสิทธิ์", "Check-in kelas dipakai untuk masuk kelas nyata dan bisa mengurangi kuota.", "Daftar masuk kelas digunakan untuk masuk kelas sebenar dan boleh mengurangkan kuota."),
      ),
      question(
        i18n("Khách đến sự kiện nên quét bằng chế độ nào?", "Which mode should be used for an event guest?", "活动客人应使用哪种模式扫码？", "ลูกค้าที่มางานควรใช้โหมดใด?", "Tamu acara dipindai dengan mode apa?", "Tetamu acara diimbas dengan mod apa?"),
        modeNames.event,
        modeNames.lookup,
        modeNames.checkin,
        wrong.delete,
        i18n("Vé sự kiện khác lượt học nên cần chế độ vé sự kiện.", "Event tickets are different from class passes and need event mode.", "活动票不同于上课次数，需要活动票模式。", "บัตรกิจกรรมต่างจากสิทธิ์เรียน จึงต้องใช้โหมดกิจกรรม", "Tiket acara berbeda dari kuota kelas sehingga perlu mode acara.", "Tiket acara berbeza daripada kuota kelas, jadi perlu mod acara."),
      ),
      question(
        i18n("Trước khi quét người tiếp theo, nhân viên cổng cần làm gì?", "Before scanning the next person, what should gate staff do?", "扫码下一位前，门禁人员应做什么？", "ก่อนสแกนคนถัดไป พนักงานประตูควรทำอะไร?", "Sebelum memindai orang berikutnya, petugas perlu apa?", "Sebelum mengimbas orang seterusnya, petugas perlu apa?"),
        i18n("Đọc kết quả quét hiện tại", "Read the current scan result", "读取当前扫码结果", "อ่านผลสแกนปัจจุบัน", "Membaca hasil pindai saat ini", "Membaca hasil imbas semasa"),
        wrong.keepScanning,
        wrong.guess,
        wrong.delete,
        i18n("Đọc kết quả giúp tránh cho qua nhầm hoặc trừ lượt nhầm.", "Reading the result prevents wrong entry or wrong pass consumption.", "读取结果可避免误放行或误扣次数。", "การอ่านผลช่วยเลี่ยงให้ผ่านผิดหรือหักสิทธิ์ผิด", "Membaca hasil mencegah salah masuk atau salah pengurangan kuota.", "Membaca hasil mencegah salah masuk atau salah pengurangan kuota."),
      ),
    ],
  };
}

function buildFailureQuiz() {
  return {
    questions: [
      question(
        i18n("Mã hết lượt tại cổng nên chuyển ai kiểm tiếp?", "Who should check a no-pass case at the gate?", "门口次数用完应转给谁继续检查？", "กรณีหมดสิทธิ์ที่ประตูควรส่งให้ใครตรวจต่อ?", "Kasus kuota habis di gerbang diserahkan ke siapa?", "Kes kuota habis di pintu diserahkan kepada siapa?"),
        handoff.receptionAccountant,
        handoff.academicReception,
        wrong.payroll,
        wrong.recruit,
        i18n("Hết lượt thường liên quan đăng ký, nạp thêm hoặc thanh toán.", "No passes usually relates to registration, top-up, or payment.", "次数用完通常与报名、充值或付款有关。", "หมดสิทธิ์มักเกี่ยวกับการสมัคร เติมสิทธิ์ หรือการชำระเงิน", "Kuota habis biasanya terkait pendaftaran, tambah kuota, atau pembayaran.", "Kuota habis biasanya berkaitan pendaftaran, tambah kuota atau bayaran."),
      ),
      question(
        i18n("Sai lớp hoặc sai buổi nên chuyển ai?", "Who should receive a wrong class or session case?", "班级或课次错误应转给谁？", "คลาสหรือรอบผิดควรส่งให้ใคร?", "Kelas atau sesi salah diserahkan ke siapa?", "Kelas atau sesi salah diserahkan kepada siapa?"),
        handoff.academicReception,
        handoff.receptionAccountant,
        wrong.payroll,
        wrong.delete,
        i18n("Sai lớp hoặc sai buổi cần người nắm lịch học kiểm lại.", "Wrong class or session needs someone who manages schedules.", "班级或课次错误需要负责课表的人复查。", "คลาสหรือรอบผิดต้องให้คนดูตารางตรวจ", "Kelas atau sesi salah perlu diperiksa pengelola jadwal.", "Kelas atau sesi salah perlu disemak pengurus jadual."),
      ),
      question(
        i18n("Nếu mạng lỗi sau khi đọc QR, bước an toàn đầu tiên là gì?", "If the network fails after reading QR, what is the first safe step?", "读取二维码后网络错误，第一步安全做法是什么？", "ถ้าเครือข่ายผิดพลาดหลังอ่าน QR ขั้นแรกที่ปลอดภัยคืออะไร?", "Jika jaringan gagal setelah membaca QR, langkah aman pertama apa?", "Jika rangkaian gagal selepas membaca QR, langkah selamat pertama apa?"),
        i18n("Dừng quét liên tục và kiểm mạng", "Stop repeated scans and check the network", "停止反复扫码并检查网络", "หยุดสแกนซ้ำและตรวจเครือข่าย", "Berhenti memindai berulang dan cek jaringan", "Berhenti mengimbas berulang dan semak rangkaian"),
        wrong.keepScanning,
        wrong.guess,
        wrong.delete,
        i18n("Quét liên tục khi mạng lỗi dễ tạo nhầm lẫn tại cổng.", "Repeated scans during network issues create confusion at the gate.", "网络错误时反复扫码容易造成门口混乱。", "สแกนซ้ำตอนเน็ตมีปัญหาทำให้สับสนที่ประตู", "Memindai berulang saat jaringan bermasalah membuat bingung di gerbang.", "Mengimbas berulang semasa rangkaian bermasalah membuat keliru di pintu."),
      ),
      question(
        i18n("Phụ huynh nói đã đóng tiền nhưng hệ thống chưa xác nhận, nên làm gì?", "A parent says payment was made but the system does not confirm it. What should be done?", "家长说已付款但系统未确认，应怎么办？", "ผู้ปกครองบอกว่าจ่ายแล้วแต่ระบบยังไม่ยืนยัน ควรทำอย่างไร?", "Orang tua berkata sudah bayar tetapi sistem belum konfirmasi. Apa yang dilakukan?", "Ibu bapa berkata sudah bayar tetapi sistem belum sahkan. Apa yang dibuat?"),
        i18n("Giải thích trạng thái và chuyển quầy phù hợp", "Explain the status and send to the right desk", "说明状态并转到合适柜台", "อธิบายสถานะและส่งไปเคาน์เตอร์ที่ถูก", "Jelaskan status dan arahkan ke meja tepat", "Terangkan status dan arahkan ke kaunter tepat"),
        wrong.guess,
        wrong.delete,
        wrong.payroll,
        i18n("Nhân viên cổng không đối soát tiền; cần chuyển đúng người xử lý.", "Gate staff do not reconcile payments; the right team should handle it.", "门禁人员不对账，应交给正确团队处理。", "พนักงานประตูไม่กระทบยอดเงิน ต้องส่งให้ทีมที่ถูก", "Petugas gerbang tidak merekonsiliasi pembayaran; tim tepat yang menangani.", "Petugas pintu tidak merekonsiliasi bayaran; pasukan tepat yang mengurus."),
      ),
      question(
        i18n("Một ghi chú chuyển việc tốt cần có gì?", "What should a good transfer note include?", "好的转交备注应包含什么？", "โน้ตส่งต่อที่ดีควรมีอะไร?", "Catatan serah kerja yang baik berisi apa?", "Nota serah kerja yang baik mengandungi apa?"),
        i18n("Tên, thời gian, kết quả quét và lý do lỗi", "Name, time, scan result, and error reason", "姓名、时间、扫码结果和错误原因", "ชื่อ เวลา ผลสแกน และเหตุผลผิดพลาด", "Nama, waktu, hasil pindai, dan alasan error", "Nama, masa, hasil imbas dan sebab ralat"),
        wrong.guess,
        wrong.delete,
        wrong.recruit,
        i18n("Ghi rõ giúp phụ huynh không phải kể lại và người sau xử lý nhanh hơn.", "Clear notes prevent repeated explanations and speed up follow-up.", "清楚备注可避免家长重复说明，并加快后续处理。", "โน้ตชัดช่วยให้ผู้ปกครองไม่ต้องเล่าซ้ำและทีมต่อไปทำงานเร็วขึ้น", "Catatan jelas membuat orang tua tidak mengulang cerita dan tindak lanjut lebih cepat.", "Nota jelas membuat ibu bapa tidak mengulang cerita dan susulan lebih cepat."),
      ),
    ],
  };
}

export function buildGateScannerFriendlyCourse(source = {}) {
  return {
    role: "GATE_SCANNER",
    slug: source.slug ?? "moovpark-for-gate-scanner",
    coverImageUrl: source.coverImageUrl ?? "https://storage.googleapis.com/moovpark-media/web/academy-banners/gate-scanning-checkin.webp",
    accessMode: "ROLE_LOCKED",
    level: "BEGINNER",
    sortOrder: 100,
    title: i18n("Quét cổng dễ hiểu", "Gate scanning made simple", "门禁扫码简明课程", "คู่มือสแกนประตูแบบเข้าใจง่าย", "Pemindaian gerbang yang mudah", "Imbas pintu yang mudah"),
    summary: i18n(
      "Hướng dẫn nhân viên cổng chọn đúng chế độ quét, đọc kết quả, xử lý lỗi thường gặp và chuyển đúng người khi ngoài phạm vi.",
      "Guide gate staff to choose the right scan mode, read results, handle common failures, and hand off correctly.",
      "指导门禁人员选择正确扫码模式、读取结果、处理常见失败并正确转交。",
      "แนะนำพนักงานประตูเลือกโหมดสแกน อ่านผล แก้ปัญหาพบบ่อย และส่งต่อให้ถูกคน",
      "Panduan petugas gerbang memilih mode pindai, membaca hasil, menangani kegagalan umum, dan menyerahkan dengan tepat.",
      "Panduan petugas pintu memilih mod imbas, membaca hasil, mengurus kegagalan umum dan menyerahkan dengan tepat.",
    ),
    description: i18n(
      "Khóa này dành cho nhân viên đứng cổng hoặc người hỗ trợ check-in. Nội dung dùng ngôn ngữ thực tế: khi nào dùng chế độ xem thông tin, khi nào check-in vào lớp, khi nào quét vé sự kiện, cách đọc lỗi hết lượt, sai lớp, sai buổi, mất mạng, và cách ghi chú để lễ tân, học vụ hoặc kế toán xử lý tiếp.",
      "This course is for gate staff or check-in helpers. It explains lookup, class check-in, event tickets, no passes, wrong class/session, network issues, and transfer notes.",
      "本课程面向门禁人员或签到协助人员，说明查看资料、班级签到、活动票、次数用完、班级课次错误、网络问题和转交备注。",
      "คอร์สนี้สำหรับพนักงานประตูหรือผู้ช่วยเช็กอิน อธิบายการดูข้อมูล เช็กอินคลาส บัตรกิจกรรม หมดสิทธิ์ คลาสหรือรอบผิด ปัญหาเครือข่าย และโน้ตส่งต่อ",
      "Kursus ini untuk petugas gerbang atau pembantu check-in. Isinya menjelaskan lihat informasi, check-in kelas, tiket acara, kuota habis, kelas/sesi salah, masalah jaringan, dan catatan serah kerja.",
      "Kursus ini untuk petugas pintu atau pembantu daftar masuk. Isinya menerangkan lihat maklumat, daftar masuk kelas, tiket acara, kuota habis, kelas/sesi salah, isu rangkaian dan nota serah kerja.",
    ),
    chapters: [
      {
        slug: "scan-correctly",
        title: i18n("Quét đúng cách", "Scan correctly", "正确扫码", "สแกนให้ถูกต้อง", "Memindai dengan benar", "Mengimbas dengan betul"),
        lessons: [
          lesson("gate-scanner-correct-scan-flows", i18n("Quét đúng cách", "Scan correctly", "正确扫码", "สแกนให้ถูกต้อง", "Memindai dengan benar", "Mengimbas dengan betul"), correctScanSections, 360),
        ],
        quiz: buildCorrectQuiz(),
      },
      {
        slug: "scan-failure-handling",
        title: i18n("Khi quét không thành công", "When scanning fails", "扫码不成功时", "เมื่อสแกนไม่สำเร็จ", "Saat pemindaian gagal", "Apabila imbasan gagal"),
        lessons: [
          lesson("gate-scanner-failure-and-recovery", i18n("Khi quét không thành công", "When scanning fails", "扫码不成功时", "เมื่อสแกนไม่สำเร็จ", "Saat pemindaian gagal", "Apabila imbasan gagal"), failureSections, 390),
        ],
        quiz: buildFailureQuiz(),
      },
    ],
  };
}
