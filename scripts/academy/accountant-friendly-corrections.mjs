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
  document: i18n(
    "Câu đúng là câu giúp kế toán đối chiếu chứng từ rõ ràng: xem đúng màn hình, kiểm đủ thông tin và chuyển việc ngoài phạm vi cho đúng người.",
    "The correct answer helps accountants reconcile documents clearly: use the right screen, check enough information, and hand off work outside scope.",
    "正确答案会帮助会计清楚核对单据：进入正确页面、检查足够信息，并把超出范围的事项交给合适人员。",
    "คำตอบที่ถูกช่วยให้นักบัญชีตรวจเอกสารชัดเจน: ใช้หน้าจอที่ถูก ตรวจข้อมูลให้ครบ และส่งต่องานนอกขอบเขตให้คนที่เหมาะสม",
    "Jawaban benar membantu akuntan mencocokkan dokumen dengan jelas: buka layar yang tepat, periksa informasi cukup, dan serahkan pekerjaan di luar cakupan.",
    "Jawapan betul membantu akauntan memadankan dokumen dengan jelas: buka skrin yang betul, semak maklumat cukup dan serahkan kerja di luar skop.",
  ),
  vat: i18n(
    "Câu đúng là câu giữ chứng từ VAT sạch: chỉ ghi nhận khi thông tin hợp lệ và không tự ý sửa nội dung thuộc người thu tiền hoặc chủ trung tâm.",
    "The correct answer keeps VAT records clean: record only valid information and do not change work owned by payment handlers or owners.",
    "正确答案会保持税务资料干净：只记录有效信息，不擅自修改收款人员或负责人负责的内容。",
    "คำตอบที่ถูกช่วยให้ข้อมูลภาษีเรียบร้อย: บันทึกเฉพาะข้อมูลที่ถูกต้อง และไม่แก้งานของผู้รับเงินหรือเจ้าของศูนย์เอง",
    "Jawaban benar menjaga data pajak tetap rapi: catat hanya informasi valid dan jangan mengubah pekerjaan milik penerima pembayaran atau pemilik pusat.",
    "Jawapan betul menjaga data cukai kemas: catat hanya maklumat sah dan jangan ubah kerja milik penerima bayaran atau pemilik pusat.",
  ),
  payroll: i18n(
    "Câu đúng là câu giữ bảng lương có thể kiểm lại: chuẩn bị số liệu, kiểm khoản cộng trừ, duyệt đúng bước và chỉ đánh dấu đã trả sau khi tiền đã chuyển thật.",
    "The correct answer keeps payroll reviewable: prepare figures, check additions and deductions, approve in order, and mark paid only after transfer.",
    "正确答案会让工资表可复查：准备数据、核对增减项、按顺序审批，并且只在实际转账后标记已支付。",
    "คำตอบที่ถูกทำให้เงินเดือนตรวจย้อนหลังได้: เตรียมตัวเลข ตรวจรายการเพิ่มหัก อนุมัติตามลำดับ และทำเครื่องหมายจ่ายแล้วหลังโอนจริง",
    "Jawaban benar membuat payroll mudah diperiksa ulang: siapkan angka, cek tambahan dan potongan, setujui berurutan, dan tandai dibayar setelah transfer.",
    "Jawapan betul membuat payroll mudah disemak semula: sediakan angka, semak tambahan dan potongan, luluskan ikut urutan dan tanda dibayar selepas pindahan.",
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

function buildInvoiceQuiz() {
  return {
    questions: [
      question(
        i18n("Kế toán bắt đầu kiểm hóa đơn học phí ở đâu?", "Where should accountants start checking tuition invoices?", "会计应从哪里开始核对学费发票？", "นักบัญชีควรเริ่มตรวจใบแจ้งหนี้ค่าเรียนที่ไหน?", "Di mana akuntan mulai memeriksa invoice biaya belajar?", "Di mana akauntan mula menyemak invois yuran?"),
        i18n("Trang Hóa đơn", "The Invoices page", "发票页面", "หน้าใบแจ้งหนี้", "Halaman Invoice", "Halaman Invois"),
        i18n("Lịch dạy giáo viên", "Teacher schedule", "教师课表", "ตารางสอนครู", "Jadwal guru", "Jadual guru"),
        i18n("Cấu hình quảng cáo", "Advertising settings", "广告设置", "การตั้งค่าโฆษณา", "Pengaturan iklan", "Tetapan iklan"),
        i18n("Bảng điểm học viên", "Student scorebook", "学生成绩册", "สมุดคะแนนนักเรียน", "Buku nilai siswa", "Buku markah pelajar"),
        explain.document,
      ),
      question(
        i18n("Khi xem một hóa đơn, thông tin nào cần đối chiếu trước?", "When opening an invoice, what should be checked first?", "打开一张发票时，先核对什么？", "เมื่อเปิดใบแจ้งหนี้ ควรตรวจอะไรก่อน?", "Saat membuka invoice, apa yang perlu dicek dulu?", "Apabila membuka invois, apa yang perlu disemak dahulu?"),
        i18n("Người trả, số tiền, loại hóa đơn và trạng thái", "Payer, amount, invoice type, and status", "付款人、金额、发票类型和状态", "ผู้จ่าย ยอดเงิน ประเภทใบแจ้งหนี้ และสถานะ", "Pembayar, nominal, jenis invoice, dan status", "Pembayar, jumlah, jenis invois dan status"),
        i18n("Màu nền của màn hình", "The screen background color", "页面背景颜色", "สีพื้นหลังของหน้าจอ", "Warna latar layar", "Warna latar skrin"),
        i18n("Mật khẩu của phụ huynh", "Parent password", "家长密码", "รหัสผ่านผู้ปกครอง", "Kata sandi orang tua", "Kata laluan ibu bapa"),
        i18n("Số buổi điểm danh hôm nay", "Today attendance count", "今天的考勤次数", "จำนวนเช็กชื่อวันนี้", "Jumlah absensi hari ini", "Jumlah kehadiran hari ini"),
        explain.document,
      ),
      question(
        i18n("Bộ lọc nguồn hóa đơn giúp phân biệt điều gì?", "What does the invoice source filter distinguish?", "发票来源筛选用来区分什么？", "ตัวกรองแหล่งใบแจ้งหนี้ช่วยแยกอะไร?", "Filter sumber invoice membedakan apa?", "Penapis sumber invois membezakan apa?"),
        i18n("Học phí đăng ký và nạp MoovPass", "Tuition registration and MoovPass top-up", "报名学费和 MoovPass 充值", "ค่าเรียนจากการสมัครและการเติม MoovPass", "Biaya registrasi dan top-up MoovPass", "Yuran pendaftaran dan tambah nilai MoovPass"),
        i18n("Giáo viên và nhân sự", "Teachers and staff", "教师和员工", "ครูและพนักงาน", "Guru dan staf", "Guru dan staf"),
        i18n("Chiến dịch quảng cáo", "Advertising campaigns", "广告活动", "แคมเปญโฆษณา", "Kampanye iklan", "Kempen iklan"),
        i18n("Lớp học online và offline", "Online and offline classes", "线上和线下课程", "คลาสออนไลน์และออฟไลน์", "Kelas online dan offline", "Kelas dalam talian dan fizikal"),
        explain.document,
      ),
      question(
        i18n("Nếu hóa đơn yêu cầu VAT nhưng thiếu thông tin công ty, kế toán nên làm gì?", "If a VAT invoice lacks company details, what should accountants do?", "如果 VAT 发票缺少公司信息，会计应怎么做？", "ถ้าใบแจ้งหนี้ VAT ขาดข้อมูลบริษัท นักบัญชีควรทำอย่างไร?", "Jika invoice VAT kurang data perusahaan, apa yang akuntan lakukan?", "Jika invois VAT kurang maklumat syarikat, apa yang akauntan lakukan?"),
        i18n("Giữ lại để kiểm tra và nhờ người phụ trách bổ sung", "Hold it for checking and ask the owner to add details", "先保留核对，并请负责人补充资料", "พักไว้เพื่อตรวจและขอให้ผู้รับผิดชอบเติมข้อมูล", "Tahan untuk dicek dan minta penanggung jawab melengkapi", "Tahan untuk semakan dan minta penanggungjawab lengkapkan"),
        i18n("Tự điền đại mã số thuế", "Enter a random tax code", "随便填写税号", "ใส่เลขภาษีแบบสุ่ม", "Mengisi kode pajak sembarang", "Mengisi nombor cukai rawak"),
        i18n("Đánh dấu đã xuất ngay", "Mark it issued immediately", "马上标记已开具", "ทำเครื่องหมายออกแล้วทันที", "Menandai sudah diterbitkan", "Menanda sudah dikeluarkan"),
        i18n("Xóa hóa đơn khỏi danh sách", "Remove the invoice from the list", "从列表删除发票", "ลบใบแจ้งหนี้จากรายการ", "Menghapus invoice dari daftar", "Memadam invois daripada senarai"),
        explain.vat,
      ),
      question(
        i18n("Khi nào mới đánh dấu hóa đơn VAT là đã xuất?", "When should a VAT invoice be marked as issued?", "什么时候才把 VAT 发票标记为已开具？", "ควรทำเครื่องหมายใบแจ้งหนี้ VAT ว่าออกแล้วเมื่อใด?", "Kapan invoice VAT ditandai sudah diterbitkan?", "Bila invois VAT ditanda sudah dikeluarkan?"),
        i18n("Sau khi chứng từ điện tử đã phát hành thành công", "After the electronic invoice is issued successfully", "电子发票成功开具之后", "หลังจากเอกสารอิเล็กทรอนิกส์ออกสำเร็จแล้ว", "Setelah e-invoice berhasil diterbitkan", "Selepas e-invois berjaya dikeluarkan"),
        i18n("Ngay khi khách vừa hỏi", "As soon as the customer asks", "客户刚提出时", "ทันทีที่ลูกค้าถาม", "Begitu pelanggan meminta", "Sebaik pelanggan meminta"),
        i18n("Trước khi kiểm số tiền", "Before checking the amount", "核对金额之前", "ก่อนตรวจยอดเงิน", "Sebelum mengecek nominal", "Sebelum menyemak jumlah"),
        i18n("Khi chưa có thông tin công ty", "When company details are missing", "公司信息缺失时", "เมื่อยังไม่มีข้อมูลบริษัท", "Saat data perusahaan belum ada", "Apabila maklumat syarikat belum ada"),
        explain.vat,
      ),
      question(
        i18n("Trang Hóa đơn có phải nơi xác nhận tiền học phí không?", "Is the Invoices page where tuition payment is confirmed?", "发票页面是不是确认学费收款的地方？", "หน้าใบแจ้งหนี้เป็นที่ยืนยันเงินค่าเรียนหรือไม่?", "Apakah halaman Invoice tempat mengonfirmasi pembayaran biaya belajar?", "Adakah halaman Invois tempat mengesahkan bayaran yuran?"),
        i18n("Không, trang này dùng để tra cứu và kiểm chứng từ", "No, it is for lookup and document checking", "不是，它用于查询和核对单据", "ไม่ใช่ ใช้สำหรับค้นหาและตรวจเอกสาร", "Tidak, halaman ini untuk melihat dan memeriksa dokumen", "Tidak, halaman ini untuk rujukan dan semakan dokumen"),
        i18n("Có, bấm xác nhận tại đó", "Yes, confirm there", "是，在那里确认", "ใช่ ยืนยันที่นั่น", "Ya, konfirmasi di sana", "Ya, sahkan di situ"),
        i18n("Có, nhưng chỉ khi là MoovPass", "Yes, but only for MoovPass", "是，但只限 MoovPass", "ใช่ แต่เฉพาะ MoovPass", "Ya, tetapi hanya MoovPass", "Ya, tetapi hanya MoovPass"),
        i18n("Có, nếu đổi màu trạng thái", "Yes, if the status color changes", "是，如果状态颜色改变", "ใช่ ถ้าสีสถานะเปลี่ยน", "Ya, jika warna status berubah", "Ya, jika warna status berubah"),
        explain.document,
      ),
    ],
  };
}

function buildSubscriptionQuiz() {
  return {
    questions: [
      question(
        i18n("Trang Gói cước giúp kế toán xem gì?", "What does the Subscription page help accountants see?", "订阅页面帮助会计查看什么？", "หน้าสมัครแพ็กเกจช่วยให้นักบัญชีดูอะไร?", "Halaman Subscription membantu akuntan melihat apa?", "Halaman Subscription membantu akauntan melihat apa?"),
        i18n("Lịch sử mua gói và thông tin VAT", "Purchase history and VAT details", "购买历史和 VAT 信息", "ประวัติการซื้อแพ็กเกจและข้อมูล VAT", "Riwayat pembelian dan detail VAT", "Sejarah pembelian dan butiran VAT"),
        i18n("Danh sách học viên vắng", "Absent student list", "缺勤学生名单", "รายชื่อนักเรียนขาดเรียน", "Daftar siswa absen", "Senarai pelajar tidak hadir"),
        i18n("Nguồn khách tuyển sinh", "Admissions lead sources", "招生客户来源", "แหล่งลูกค้ารับสมัคร", "Sumber lead penerimaan", "Sumber lead kemasukan"),
        i18n("Lịch phỏng vấn giáo viên", "Teacher interview schedule", "教师面试日程", "ตารางสัมภาษณ์ครู", "Jadwal wawancara guru", "Jadual temu duga guru"),
        explain.vat,
      ),
      question(
        i18n("Hóa đơn học phí và hóa đơn gói cước có nên xử lý chung một chỗ không?", "Should tuition invoices and subscription invoices be handled in one place?", "学费发票和订阅发票应不应该在同一处处理？", "ควรจัดการใบแจ้งหนี้ค่าเรียนและแพ็กเกจรวมกันไหม?", "Apakah invoice biaya belajar dan subscription ditangani di satu tempat?", "Adakah invois yuran dan subscription diurus di satu tempat?"),
        i18n("Không, mỗi loại có màn hình và người chịu trách nhiệm riêng", "No, each type has its own screen and owner", "不应该，每种都有自己的页面和负责人", "ไม่ควร แต่ละแบบมีหน้าจอและผู้รับผิดชอบของตัวเอง", "Tidak, tiap jenis punya layar dan penanggung jawab sendiri", "Tidak, setiap jenis ada skrin dan pemilik kerja sendiri"),
        i18n("Có, cứ gom hết vào bảng lương", "Yes, put all into payroll", "应该，全部放进工资表", "ควรรวมทั้งหมดเข้า payroll", "Ya, masukkan semua ke payroll", "Ya, masukkan semua ke payroll"),
        i18n("Có, miễn cùng số tiền", "Yes, if the amount is the same", "应该，只要金额一样", "ควรถ้ายอดเงินเท่ากัน", "Ya, asal nominal sama", "Ya, asalkan jumlah sama"),
        i18n("Có, nếu phụ huynh yêu cầu", "Yes, if the parent requests it", "应该，如果家长要求", "ควรถ้าผู้ปกครองขอ", "Ya, jika orang tua meminta", "Ya, jika ibu bapa meminta"),
        explain.document,
      ),
      question(
        i18n("Nếu thông tin VAT của đơn gói cước còn sửa được, kế toán có thể làm gì?", "If VAT details on a subscription order are still editable, what may accountants do?", "如果订阅订单的 VAT 信息仍可编辑，会计可以做什么？", "ถ้าข้อมูล VAT ของคำสั่งซื้อแพ็กเกจยังแก้ได้ นักบัญชีทำอะไรได้?", "Jika detail VAT order subscription masih bisa diedit, apa yang akuntan boleh lakukan?", "Jika butiran VAT pesanan subscription masih boleh diedit, apa yang akauntan boleh lakukan?"),
        i18n("Gửi yêu cầu hóa đơn hoặc cập nhật thông tin hóa đơn", "Request an invoice or update invoice details", "申请发票或更新发票信息", "ขอใบกำกับภาษีหรืออัปเดตข้อมูลใบแจ้งหนี้", "Meminta invoice atau memperbarui detail invoice", "Meminta invois atau mengemas kini butiran invois"),
        i18n("Đổi giá gói cước", "Change plan pricing", "修改套餐价格", "เปลี่ยนราคาแพ็กเกจ", "Mengubah harga paket", "Mengubah harga pakej"),
        i18n("Tạo lớp học mới", "Create a new class", "新建班级", "สร้างคลาสใหม่", "Membuat kelas baru", "Mencipta kelas baru"),
        i18n("Duyệt bảng lương", "Approve payroll", "审批工资表", "อนุมัติ payroll", "Menyetujui payroll", "Meluluskan payroll"),
        explain.vat,
      ),
      question(
        i18n("Ai thường quyết định mua hoặc nâng gói dịch vụ?", "Who usually decides to buy or upgrade a service plan?", "通常谁决定购买或升级服务套餐？", "โดยปกติใครตัดสินใจซื้อหรืออัปเกรดแพ็กเกจ?", "Siapa biasanya memutuskan membeli atau menaikkan paket layanan?", "Siapa biasanya memutuskan membeli atau menaik taraf pakej?"),
        i18n("Chủ trung tâm hoặc người quản lý được giao quyền", "The center owner or authorized manager", "中心负责人或被授权的管理人员", "เจ้าของศูนย์หรือผู้จัดการที่ได้รับสิทธิ์", "Pemilik pusat atau manajer yang diberi izin", "Pemilik pusat atau pengurus yang diberi kebenaran"),
        i18n("Bất kỳ kế toán nào", "Any accountant", "任何会计", "นักบัญชีคนใดก็ได้", "Akuntan siapa saja", "Mana-mana akauntan"),
        i18n("Học viên", "Student", "学生", "นักเรียน", "Siswa", "Pelajar"),
        i18n("Người quét cổng", "Gate scanner", "门禁扫码员", "ผู้สแกนประตู", "Pemindai gerbang", "Pengimbas pintu"),
        explain.document,
      ),
      question(
        i18n("Khi đối chiếu một đơn gói cước, thông tin nào nên xem cùng nhau?", "When reconciling a subscription order, what should be reviewed together?", "核对订阅订单时，应一起查看哪些信息？", "เมื่อตรวจคำสั่งซื้อแพ็กเกจ ควรดูข้อมูลใดร่วมกัน?", "Saat mencocokkan order subscription, informasi apa yang dicek bersama?", "Semasa memadankan pesanan subscription, maklumat apa yang disemak bersama?"),
        i18n("Gói đã mua, số tiền, ngày thanh toán và trạng thái VAT", "Purchased plan, amount, payment date, and VAT status", "已购套餐、金额、付款日期和 VAT 状态", "แพ็กเกจที่ซื้อ ยอดเงิน วันที่จ่าย และสถานะ VAT", "Paket yang dibeli, nominal, tanggal bayar, dan status VAT", "Pakej dibeli, jumlah, tarikh bayaran dan status VAT"),
        i18n("Màu logo của trung tâm", "Center logo color", "中心标志颜色", "สีโลโก้ของศูนย์", "Warna logo pusat", "Warna logo pusat"),
        i18n("Lịch nghỉ của giáo viên", "Teacher leave calendar", "教师休假日历", "ปฏิทินลาครู", "Kalender cuti guru", "Kalendar cuti guru"),
        i18n("Tin nhắn tuyển sinh", "Admissions messages", "招生消息", "ข้อความรับสมัคร", "Pesan penerimaan", "Mesej kemasukan"),
        explain.vat,
      ),
      question(
        i18n("Nếu đơn gói cước đã khóa không còn cho sửa thông tin hóa đơn, kế toán nên làm gì?", "If a subscription order is locked and invoice details cannot be edited, what should accountants do?", "如果订阅订单已锁定且不能修改发票信息，会计应怎么做？", "ถ้าคำสั่งซื้อแพ็กเกจถูกล็อกและแก้ข้อมูลใบแจ้งหนี้ไม่ได้ นักบัญชีควรทำอย่างไร?", "Jika order subscription terkunci dan detail invoice tidak bisa diedit, apa yang akuntan lakukan?", "Jika pesanan subscription dikunci dan butiran invois tidak boleh diedit, apa yang akauntan lakukan?"),
        i18n("Không sửa bừa; báo người phụ trách xử lý theo quy trình", "Do not force changes; report it to the responsible person", "不要强行修改；报告负责人按流程处理", "อย่าฝืนแก้ ให้แจ้งผู้รับผิดชอบตามขั้นตอน", "Jangan memaksa ubah; laporkan ke penanggung jawab", "Jangan paksa ubah; laporkan kepada penanggungjawab"),
        i18n("Đổi sang tên công ty khác", "Change to another company name", "改成另一家公司名", "เปลี่ยนเป็นชื่อบริษัทอื่น", "Mengganti nama perusahaan lain", "Menukar kepada nama syarikat lain"),
        i18n("Tạo đơn mới để thay thế", "Create a new order to replace it", "新建订单替代", "สร้างคำสั่งซื้อใหม่แทน", "Membuat order baru pengganti", "Mencipta pesanan baru sebagai ganti"),
        i18n("Đánh dấu đã trả tiền lần nữa", "Mark paid again", "再次标记已付款", "ทำเครื่องหมายจ่ายแล้วอีกครั้ง", "Menandai dibayar lagi", "Menanda dibayar sekali lagi"),
        explain.vat,
      ),
    ],
  };
}

function buildPayrollQuiz() {
  return {
    questions: [
      question(
        i18n("Bảng lương dành cho kế toán dùng để làm gì?", "What is payroll used for by accountants?", "会计使用工资表来做什么？", "นักบัญชีใช้ payroll เพื่ออะไร?", "Untuk apa payroll digunakan oleh akuntan?", "Untuk apa payroll digunakan oleh akauntan?"),
        i18n("Tổng hợp lương, khoản cộng trừ và trạng thái chi trả", "Summarize pay, additions, deductions, and payment status", "汇总薪资、增减项和支付状态", "สรุปเงินเดือน รายการเพิ่ม รายการหัก และสถานะการจ่าย", "Merangkum gaji, tambahan, potongan, dan status pembayaran", "Meringkaskan gaji, tambahan, potongan dan status bayaran"),
        i18n("Tạo khách tuyển sinh", "Create admissions leads", "创建招生客户", "สร้าง lead รับสมัคร", "Membuat lead penerimaan", "Mencipta lead kemasukan"),
        i18n("Điểm danh học viên", "Take student attendance", "学生点名", "เช็กชื่อนักเรียน", "Mengabsen siswa", "Mengambil kehadiran pelajar"),
        i18n("Sửa giáo án", "Edit lesson plans", "编辑教案", "แก้แผนการสอน", "Mengubah rencana pelajaran", "Mengubah rancangan pelajaran"),
        explain.payroll,
      ),
      question(
        i18n("Khoản cộng trừ lương nên được nhập thế nào?", "How should payroll additions and deductions be entered?", "工资增减项应如何录入？", "ควรใส่รายการเพิ่มหักเงินเดือนอย่างไร?", "Bagaimana tambahan dan potongan payroll dimasukkan?", "Bagaimana tambahan dan potongan payroll dimasukkan?"),
        i18n("Có lý do rõ ràng và kiểm được lại", "With a clear reason that can be reviewed", "写明可复查的原因", "มีเหตุผลชัดเจนและตรวจย้อนหลังได้", "Dengan alasan jelas dan bisa diperiksa ulang", "Dengan sebab jelas dan boleh disemak semula"),
        i18n("Nhập tròn số cho nhanh", "Round numbers for speed", "为了快而随意取整", "ปัดตัวเลขเพื่อความเร็ว", "Membulatkan angka agar cepat", "Membulatkan angka supaya cepat"),
        i18n("Nhập theo cảm tính", "Enter by feeling", "凭感觉录入", "ใส่ตามความรู้สึก", "Mengisi berdasarkan perasaan", "Mengisi mengikut rasa"),
        i18n("Không cần ghi chú", "No note is needed", "不需要备注", "ไม่ต้องมีหมายเหตุ", "Tidak perlu catatan", "Tidak perlu nota"),
        explain.payroll,
      ),
      question(
        i18n("Trước khi duyệt bảng lương, bước quan trọng nhất là gì?", "Before approving payroll, what is the most important step?", "审批工资表前，最重要的步骤是什么？", "ก่อนอนุมัติ payroll ขั้นตอนสำคัญที่สุดคืออะไร?", "Sebelum menyetujui payroll, langkah terpenting apa?", "Sebelum meluluskan payroll, langkah paling penting apa?"),
        i18n("Kiểm tổng tiền, người nhận và các khoản cộng trừ", "Check total amount, payee, additions, and deductions", "核对总额、收款人和增减项", "ตรวจยอดรวม ผู้รับเงิน รายการเพิ่ม และรายการหัก", "Cek total, penerima, tambahan, dan potongan", "Semak jumlah, penerima, tambahan dan potongan"),
        i18n("Đổi màu trạng thái cho đẹp", "Change status color for appearance", "为了好看改状态颜色", "เปลี่ยนสีสถานะให้สวย", "Mengubah warna status agar bagus", "Menukar warna status supaya cantik"),
        i18n("Xóa dòng khó hiểu", "Delete unclear rows", "删除看不懂的行", "ลบแถวที่ไม่เข้าใจ", "Menghapus baris yang membingungkan", "Memadam baris yang mengelirukan"),
        i18n("Gửi cho học viên xác nhận", "Send to students for confirmation", "发给学生确认", "ส่งให้นักเรียนยืนยัน", "Mengirim ke siswa untuk konfirmasi", "Menghantar kepada pelajar untuk pengesahan"),
        explain.payroll,
      ),
      question(
        i18n("Khi nào được đánh dấu bảng lương là đã trả?", "When may payroll be marked as paid?", "什么时候可以把工资表标记为已支付？", "เมื่อใดจึงทำเครื่องหมาย payroll ว่าจ่ายแล้วได้?", "Kapan payroll boleh ditandai sudah dibayar?", "Bila payroll boleh ditanda sudah dibayar?"),
        i18n("Sau khi tiền đã chuyển thật và có thể đối chiếu", "After money has actually been transferred and can be reconciled", "实际转账且可以核对之后", "หลังโอนเงินจริงและตรวจสอบได้", "Setelah uang benar-benar ditransfer dan bisa dicocokkan", "Selepas wang benar-benar dipindahkan dan boleh dipadankan"),
        i18n("Ngay khi tạo kỳ lương", "As soon as the pay period is created", "刚创建工资期时", "ทันทีที่สร้างรอบเงินเดือน", "Begitu periode payroll dibuat", "Sebaik tempoh payroll dibuat"),
        i18n("Khi còn thiếu chứng từ", "When documents are still missing", "资料仍缺失时", "เมื่อเอกสารยังขาด", "Saat dokumen masih kurang", "Apabila dokumen masih kurang"),
        i18n("Khi giáo viên hỏi lương", "When a teacher asks about pay", "老师询问工资时", "เมื่อครูถามเรื่องเงินเดือน", "Saat guru bertanya gaji", "Apabila guru bertanya gaji"),
        explain.payroll,
      ),
      question(
        i18n("Kế toán chi nhánh nên hiểu phần bảng lương thế nào?", "How should branch accountants understand payroll work?", "分支会计应如何理解工资工作？", "นักบัญชีสาขาควรเข้าใจงาน payroll อย่างไร?", "Bagaimana akuntan cabang memahami pekerjaan payroll?", "Bagaimana akauntan cawangan memahami kerja payroll?"),
        i18n("Chuẩn bị số liệu trong phạm vi được giao và chờ cấp phù hợp duyệt", "Prepare assigned figures and wait for the proper level to approve", "准备被分配范围内的数据，并等待相应层级审批", "เตรียมตัวเลขในขอบเขตที่ได้รับมอบหมายและรอระดับที่เหมาะสมอนุมัติ", "Menyiapkan angka sesuai tugas dan menunggu level yang tepat menyetujui", "Menyediakan angka mengikut tugasan dan menunggu tahap sesuai meluluskan"),
        i18n("Tự duyệt toàn bộ trung tâm", "Approve the whole center alone", "自行审批整个中心", "อนุมัติทั้งศูนย์เอง", "Menyetujui seluruh pusat sendiri", "Meluluskan seluruh pusat sendiri"),
        i18n("Bỏ qua bước kiểm số", "Skip number checking", "跳过核对数字", "ข้ามการตรวจตัวเลข", "Melewati pengecekan angka", "Melangkau semakan angka"),
        i18n("Đổi gói dịch vụ để mở quyền", "Change service plan to unlock permission", "通过更改服务套餐开权限", "เปลี่ยนแพ็กเกจเพื่อเปิดสิทธิ์", "Mengubah paket untuk membuka izin", "Mengubah pakej untuk membuka kebenaran"),
        explain.payroll,
      ),
      question(
        i18n("Nếu phát hiện số lương sai sau khi kiểm, kế toán nên làm gì?", "If payroll numbers look wrong after checking, what should accountants do?", "如果检查后发现工资数字不对，会计应怎么做？", "ถ้าพบว่าตัวเลข payroll ผิดหลังตรวจ นักบัญชีควรทำอย่างไร?", "Jika angka payroll terlihat salah setelah dicek, apa yang akuntan lakukan?", "Jika angka payroll kelihatan salah selepas disemak, apa yang akauntan lakukan?"),
        i18n("Dừng duyệt, ghi rõ điểm sai và nhờ người liên quan xác nhận lại", "Pause approval, record the issue, and ask the related person to confirm", "暂停审批、记录问题，并请相关人员重新确认", "หยุดอนุมัติ บันทึกจุดผิด และขอให้ผู้เกี่ยวข้องยืนยันอีกครั้ง", "Tunda persetujuan, catat masalah, dan minta pihak terkait memastikan ulang", "Tangguh kelulusan, catat isu dan minta pihak berkaitan sahkan semula"),
        i18n("Duyệt trước rồi sửa sau", "Approve first and fix later", "先审批再修正", "อนุมัติก่อนแล้วค่อยแก้", "Setujui dulu lalu perbaiki nanti", "Luluskan dahulu lalu betulkan kemudian"),
        i18n("Xóa cả kỳ lương", "Delete the whole pay period", "删除整个工资期", "ลบรอบเงินเดือนทั้งหมด", "Menghapus seluruh periode payroll", "Memadam seluruh tempoh payroll"),
        i18n("Đổi tên người nhận", "Change the payee name", "更改收款人姓名", "เปลี่ยนชื่อผู้รับเงิน", "Mengganti nama penerima", "Menukar nama penerima"),
        explain.payroll,
      ),
    ],
  };
}

export function applyAccountantFriendlyCorrections(course) {
  course.title = i18n(
    "Kế toán vận hành hóa đơn, VAT và bảng lương",
    "Accounting operations for invoices, VAT, and payroll",
    "发票、VAT 与工资的会计操作",
    "งานบัญชีสำหรับใบแจ้งหนี้ VAT และ payroll",
    "Operasi akuntansi untuk invoice, VAT, dan payroll",
    "Operasi akaun untuk invois, VAT dan payroll",
  );
  course.summary = i18n(
    "Học cách tra cứu hóa đơn, kiểm thông tin VAT, theo dõi gói cước và chuẩn bị bảng lương bằng ngôn ngữ dễ hiểu.",
    "Learn how to look up invoices, check VAT details, review subscriptions, and prepare payroll in simple language.",
    "学习用简单语言查询发票、核对 VAT 信息、查看订阅记录并准备工资表。",
    "เรียนรู้การค้นหาใบแจ้งหนี้ ตรวจข้อมูล VAT ดูแพ็กเกจ และเตรียม payroll ด้วยภาษาง่าย",
    "Pelajari cara melihat invoice, memeriksa VAT, meninjau subscription, dan menyiapkan payroll dengan bahasa sederhana.",
    "Pelajari cara melihat invois, menyemak VAT, meninjau subscription dan menyediakan payroll dengan bahasa mudah.",
  );
  course.description = i18n(
    "Khóa này dành cho kế toán của trung tâm. Nội dung không yêu cầu hiểu kỹ thuật: hóa đơn là chứng từ cần đối chiếu, VAT là thông tin thuế cần kiểm đúng, gói cước là chi phí dịch vụ của trung tâm, còn bảng lương là nơi gom số tiền cần chi trả cho nhân sự. Kế toán tập trung kiểm tra chứng từ, ghi nhận rõ ràng và không làm thay phần mua gói, thu tiền hoặc duyệt ngoài phạm vi.",
    "This course is for center accountants. It does not require technical knowledge: invoices are documents to reconcile, VAT is tax information to verify, subscriptions are service costs, and payroll gathers staff payments. Accountants focus on checking evidence, recording clearly, and not taking over plan purchases, payment collection, or approvals outside scope.",
    "本课程面向中心会计，不要求技术背景。发票是需要核对的单据，VAT 是需要确认的税务信息，订阅是中心的服务费用，工资表用于汇总员工应付款。会计的重点是核对凭证、记录清楚，不代替他人购买套餐、收款或进行超出范围的审批。",
    "คอร์สนี้สำหรับนักบัญชีของศูนย์ ไม่ต้องมีพื้นฐานเทคนิค ใบแจ้งหนี้คือเอกสารที่ต้องตรวจ VAT คือข้อมูลภาษีที่ต้องถูกต้อง subscription คือค่าใช้บริการของศูนย์ และ payroll คือที่รวมยอดจ่ายให้พนักงาน นักบัญชีเน้นตรวจหลักฐาน บันทึกให้ชัด และไม่ทำแทนงานซื้อแพ็กเกจ รับเงิน หรืออนุมัตินอกขอบเขต",
    "Kursus ini untuk akuntan pusat. Tidak perlu pengetahuan teknis: invoice adalah dokumen untuk dicocokkan, VAT adalah data pajak yang perlu benar, subscription adalah biaya layanan pusat, dan payroll mengumpulkan pembayaran staf. Akuntan fokus memeriksa bukti, mencatat jelas, dan tidak mengambil alih pembelian paket, penerimaan uang, atau approval di luar cakupan.",
    "Kursus ini untuk akauntan pusat. Tidak perlu pengetahuan teknikal: invois ialah dokumen untuk dipadankan, VAT ialah data cukai yang perlu betul, subscription ialah kos perkhidmatan pusat dan payroll mengumpulkan bayaran staf. Akauntan fokus menyemak bukti, mencatat jelas dan tidak mengambil alih pembelian pakej, penerimaan wang atau kelulusan di luar skop.",
  );

  course.chapters = [
    {
      slug: "accountant-tuition-and-moovpass-invoices",
      title: i18n("Tra cứu hóa đơn học phí và MoovPass", "Look up tuition and MoovPass invoices", "查询学费与 MoovPass 发票", "ค้นหาใบแจ้งหนี้ค่าเรียนและ MoovPass", "Melihat invoice biaya belajar dan MoovPass", "Melihat invois yuran dan MoovPass"),
      lessons: [
        lesson(
          "accountant-tuition-and-moovpass-invoices",
          i18n("Đọc hóa đơn như một chứng từ", "Read invoices as documents", "把发票当作单据来读", "อ่านใบแจ้งหนี้เหมือนเอกสารหลักฐาน", "Membaca invoice sebagai dokumen", "Membaca invois sebagai dokumen"),
          "/admin/invoices",
          i18n(
            "Với kế toán, trang Hóa đơn không phải nơi bấm cho nhanh mà là nơi đọc chứng từ. Mỗi dòng cần được xem như một hồ sơ nhỏ: ai trả tiền, trả cho nội dung gì, số tiền bao nhiêu, đã yêu cầu VAT chưa và trạng thái hiện tại là gì. Khi nhìn theo cách này, người mới không cần biết hệ thống chạy ra sao phía sau; chỉ cần biết chứng từ nào cần kiểm trước và chứng từ nào cần hỏi lại.",
            "For accountants, the Invoices page is not a place to click quickly; it is where documents are read. Each row is a small record: who paid, what it was for, how much, whether VAT was requested, and the current status. With this view, new staff do not need to know how the system works behind the scenes; they only need to know which document to check first and which document needs clarification.",
            "对会计来说，发票页面不是快速点击的地方，而是阅读单据的地方。每一行都是一份小记录：谁付款、为什么付款、金额多少、是否要求 VAT、当前状态是什么。这样理解后，新同事不需要知道系统背后的技术，只要知道哪张单据先检查，哪张单据需要追问。",
            "สำหรับนักบัญชี หน้าใบแจ้งหนี้ไม่ใช่ที่กดให้เร็ว แต่เป็นที่อ่านเอกสาร แต่ละแถวคือบันทึกเล็ก ๆ ว่าใครจ่าย จ่ายเรื่องอะไร จำนวนเท่าไร ขอ VAT หรือไม่ และสถานะตอนนี้คืออะไร เมื่อมองแบบนี้ พนักงานใหม่ไม่ต้องรู้เบื้องหลังเทคนิค แค่รู้ว่าเอกสารใดต้องตรวจก่อนและเอกสารใดต้องถามเพิ่ม",
            "Bagi akuntan, halaman Invoice bukan tempat klik cepat, tetapi tempat membaca dokumen. Setiap baris adalah catatan kecil: siapa membayar, untuk apa, berapa nominalnya, apakah meminta VAT, dan status saat ini. Dengan cara pandang ini, staf baru tidak perlu tahu teknis di belakang sistem; cukup tahu dokumen mana dicek dulu dan mana yang perlu ditanyakan.",
            "Bagi akauntan, halaman Invois bukan tempat klik cepat, tetapi tempat membaca dokumen. Setiap baris ialah rekod kecil: siapa membayar, untuk apa, berapa jumlahnya, sama ada meminta VAT dan status semasa. Dengan cara ini, staf baru tidak perlu tahu teknikal belakang sistem; cukup tahu dokumen mana disemak dahulu dan mana yang perlu ditanya semula.",
          ),
          i18n(
            "Ưu tiên đọc người trả, học viên hoặc MoovPass liên quan, loại hóa đơn, số tiền, ngày phát sinh, yêu cầu VAT và trạng thái. Nếu thông tin chưa khớp với chứng từ bên ngoài, đừng vội đánh dấu hoàn tất.",
            "Check payer, related student or MoovPass, invoice type, amount, date, VAT request, and status. If the information does not match outside evidence, do not mark it complete yet.",
            "优先查看付款人、相关学员或 MoovPass、发票类型、金额、日期、VAT 请求和状态。如果信息与外部凭证不一致，不要急着标记完成。",
            "ให้ดูผู้จ่าย นักเรียนหรือ MoovPass ที่เกี่ยวข้อง ประเภทใบแจ้งหนี้ ยอดเงิน วันที่ คำขอ VAT และสถานะก่อน หากข้อมูลไม่ตรงกับหลักฐานภายนอก อย่าเพิ่งทำเครื่องหมายเสร็จ",
            "Periksa pembayar, siswa atau MoovPass terkait, jenis invoice, nominal, tanggal, permintaan VAT, dan status. Jika informasi belum cocok dengan bukti luar, jangan tandai selesai.",
            "Semak pembayar, pelajar atau MoovPass berkaitan, jenis invois, jumlah, tarikh, permintaan VAT dan status. Jika maklumat belum padan dengan bukti luar, jangan tanda selesai.",
          ),
          i18n(
            ["Mở trang Hóa đơn.", "Lọc đúng loại chứng từ cần kiểm.", "Mở chi tiết để đối chiếu số tiền và người trả.", "Nếu có VAT, kiểm đủ tên công ty, mã số thuế và thông tin liên hệ.", "Ghi nhận điểm cần hỏi lại cho người phụ trách thu thập chứng từ."],
            ["Open the Invoices page.", "Filter the document type to review.", "Open details and reconcile amount and payer.", "If VAT is requested, check company name, tax code, and contact details.", "Record any missing point for the person collecting evidence."],
            ["打开发票页面。", "筛选需要核对的单据类型。", "打开详情，核对金额和付款人。", "如果要求 VAT，检查公司名称、税号和联系方式。", "记录缺失点，交给收集凭证的负责人。"],
            ["เปิดหน้าใบแจ้งหนี้", "กรองประเภทเอกสารที่ต้องตรวจ", "เปิดรายละเอียดเพื่อตรวจยอดเงินและผู้จ่าย", "ถ้ามี VAT ให้ตรวจชื่อบริษัท เลขภาษี และข้อมูลติดต่อ", "บันทึกจุดที่ต้องถามเพิ่มให้ผู้รวบรวมหลักฐาน"],
            ["Buka halaman Invoice.", "Filter jenis dokumen yang perlu diperiksa.", "Buka detail untuk mencocokkan nominal dan pembayar.", "Jika ada VAT, cek nama perusahaan, nomor pajak, dan kontak.", "Catat bagian yang perlu ditanyakan ke penanggung jawab bukti."],
            ["Buka halaman Invois.", "Tapis jenis dokumen yang perlu disemak.", "Buka butiran untuk memadankan jumlah dan pembayar.", "Jika ada VAT, semak nama syarikat, nombor cukai dan kontak.", "Catat bahagian yang perlu ditanya kepada penanggungjawab bukti."],
          ),
          i18n(
            "Đừng dùng trang Hóa đơn để thay người khác xác nhận thu tiền. Nếu chứng từ thanh toán còn thiếu hoặc thuộc quy trình khác, hãy chuyển lại đúng người thay vì tự đổi trạng thái cho đẹp số liệu.",
            "Do not use the Invoices page to confirm payment on behalf of another role. If payment evidence is missing or belongs to another process, hand it back instead of changing status to make numbers look neat.",
            "不要用发票页面代替其他角色确认收款。如果付款凭证缺失，或属于其他流程，应交回合适人员，而不是为了让数字好看而改状态。",
            "อย่าใช้หน้าใบแจ้งหนี้เพื่อยืนยันการรับเงินแทนบทบาทอื่น หากหลักฐานการจ่ายยังขาดหรือเป็นขั้นตอนของคนอื่น ให้ส่งกลับคนที่ถูกต้อง ไม่ใช่เปลี่ยนสถานะให้ตัวเลขดูดี",
            "Jangan memakai halaman Invoice untuk mengonfirmasi pembayaran atas nama role lain. Jika bukti pembayaran kurang atau milik proses lain, serahkan kembali alih-alih mengubah status agar angka terlihat rapi.",
            "Jangan gunakan halaman Invois untuk mengesahkan bayaran bagi pihak role lain. Jika bukti bayaran kurang atau milik proses lain, serahkan semula dan jangan ubah status hanya supaya angka kelihatan kemas.",
          ),
          420,
        ),
      ],
      quiz: buildInvoiceQuiz(),
    },
    {
      slug: "accountant-subscription-and-vat",
      title: i18n("Theo dõi gói cước và hóa đơn VAT", "Review subscriptions and VAT invoices", "查看订阅与 VAT 发票", "ตรวจ subscription และใบแจ้งหนี้ VAT", "Meninjau subscription dan invoice VAT", "Menyemak subscription dan invois VAT"),
      lessons: [
        lesson(
          "accountant-subscription-and-vat",
          i18n("Kiểm lịch sử mua gói của trung tâm", "Check center subscription history", "核对中心订阅购买历史", "ตรวจประวัติซื้อแพ็กเกจของศูนย์", "Memeriksa riwayat subscription pusat", "Menyemak sejarah subscription pusat"),
          "/admin/subscription",
          i18n(
            "Gói cước là phần chi phí dịch vụ của trung tâm, khác với học phí của học viên. Khi quay hoặc hướng dẫn kế toán, hãy nói đơn giản: trang này cho biết trung tâm đã mua gói nào, thanh toán lúc nào, hóa đơn VAT đang ở trạng thái nào và thông tin nào còn cần bổ sung. Kế toán đọc để đối chiếu, không biến bài học thành hướng dẫn mua gói hay cấu hình hệ thống.",
            "A subscription is the center's service cost, different from student tuition. When recording or training accountants, keep it simple: this page shows which plan the center bought, when it was paid, the VAT invoice status, and what information still needs completion. Accountants review and reconcile; this lesson should not become a guide for purchasing plans or configuring the system.",
            "订阅是中心的服务费用，不同于学生学费。录制或培训会计时，请简单说明：这个页面显示中心购买了哪个套餐、何时付款、VAT 发票处于什么状态，以及哪些信息还需要补充。会计负责查看和核对，本课不应变成购买套餐或设置系统的教程。",
            "subscription คือค่าใช้บริการของศูนย์ ไม่ใช่ค่าเรียนของนักเรียน เวลาถ่ายหรือสอนนักบัญชี ให้พูดง่าย ๆ ว่าหน้านี้บอกว่าศูนย์ซื้อแพ็กเกจใด จ่ายเมื่อไร ใบแจ้งหนี้ VAT อยู่สถานะใด และข้อมูลใดยังต้องเติม นักบัญชีมีหน้าที่ตรวจและเทียบ ไม่ใช่สอนซื้อแพ็กเกจหรือตั้งค่าระบบ",
            "Subscription adalah biaya layanan pusat, berbeda dari biaya belajar siswa. Saat merekam atau melatih akuntan, jelaskan sederhana: halaman ini menunjukkan paket yang dibeli pusat, kapan dibayar, status invoice VAT, dan informasi apa yang masih perlu dilengkapi. Akuntan membaca dan mencocokkan; pelajaran ini bukan panduan membeli paket atau mengatur sistem.",
            "Subscription ialah kos perkhidmatan pusat, berbeza daripada yuran pelajar. Semasa merakam atau melatih akauntan, terangkan mudah: halaman ini menunjukkan pakej yang dibeli pusat, bila dibayar, status invois VAT dan maklumat apa masih perlu dilengkapkan. Akauntan membaca dan memadankan; pelajaran ini bukan panduan membeli pakej atau menetapkan sistem.",
          ),
          i18n(
            "Đọc tên gói, kỳ hạn, số tiền, ngày thanh toán, trạng thái hóa đơn và thông tin VAT. Nếu đơn còn cho cập nhật hóa đơn, kế toán có thể bổ sung thông tin đúng chứng từ.",
            "Read plan name, period, amount, payment date, invoice status, and VAT details. If the order still allows invoice updates, accountants may complete details based on valid evidence.",
            "查看套餐名称、周期、金额、付款日期、发票状态和 VAT 信息。如果订单仍允许更新发票，会计可以根据有效凭证补充资料。",
            "ดูชื่อแพ็กเกจ รอบเวลา ยอดเงิน วันที่จ่าย สถานะใบแจ้งหนี้ และข้อมูล VAT หากคำสั่งซื้อยังให้อัปเดตใบแจ้งหนี้ได้ นักบัญชีเติมข้อมูลตามหลักฐานที่ถูกต้องได้",
            "Baca nama paket, periode, nominal, tanggal bayar, status invoice, dan detail VAT. Jika order masih bisa memperbarui invoice, akuntan boleh melengkapi berdasarkan bukti valid.",
            "Baca nama pakej, tempoh, jumlah, tarikh bayaran, status invois dan butiran VAT. Jika pesanan masih boleh kemas kini invois, akauntan boleh melengkapkan berdasarkan bukti sah.",
          ),
          i18n(
            ["Mở trang Gói cước.", "Vào phần lịch sử mua hoặc hóa đơn.", "Đối chiếu số tiền và ngày thanh toán với chứng từ.", "Kiểm trạng thái VAT và thông tin công ty.", "Nếu không còn sửa được, ghi nhận và báo người phụ trách thay vì tự xử lý vòng ngoài."],
            ["Open the Subscription page.", "Go to purchase history or invoices.", "Reconcile amount and payment date with evidence.", "Check VAT status and company details.", "If it is no longer editable, record the issue and report it instead of forcing a workaround."],
            ["打开订阅页面。", "进入购买历史或发票区域。", "用凭证核对金额和付款日期。", "检查 VAT 状态和公司信息。", "如果不能再编辑，记录问题并报告负责人，不要强行绕过。"],
            ["เปิดหน้า Subscription", "เข้าไปดูประวัติซื้อหรือใบแจ้งหนี้", "ตรวจยอดเงินและวันที่จ่ายกับหลักฐาน", "ตรวจสถานะ VAT และข้อมูลบริษัท", "ถ้าแก้ไม่ได้แล้ว ให้บันทึกปัญหาและแจ้งผู้รับผิดชอบ ไม่ต้องหาทางลัดเอง"],
            ["Buka halaman Subscription.", "Masuk ke riwayat pembelian atau invoice.", "Cocokkan nominal dan tanggal bayar dengan bukti.", "Cek status VAT dan data perusahaan.", "Jika tidak bisa diedit lagi, catat masalah dan laporkan, jangan memaksa jalan pintas."],
            ["Buka halaman Subscription.", "Masuk ke sejarah pembelian atau invois.", "Padankan jumlah dan tarikh bayaran dengan bukti.", "Semak status VAT dan data syarikat.", "Jika tidak boleh diedit lagi, catat isu dan laporkan, jangan paksa jalan pintas."],
          ),
          i18n(
            "Đừng trộn hóa đơn gói cước với hóa đơn học phí. Một bên là chi phí dịch vụ của trung tâm, một bên là khoản thu từ phụ huynh hoặc học viên; nhầm hai phần này sẽ làm người xem rất khó hiểu.",
            "Do not mix subscription invoices with tuition invoices. One is the center's service cost; the other is income from parents or students. Mixing them makes the lesson confusing.",
            "不要混淆订阅发票和学费发票。前者是中心的服务费用，后者是来自家长或学生的收入；混在一起会让学习者很困惑。",
            "อย่าสับสนใบแจ้งหนี้ subscription กับใบแจ้งหนี้ค่าเรียน อย่างแรกคือค่าบริการของศูนย์ อย่างหลังคือรายรับจากผู้ปกครองหรือนักเรียน ถ้าปนกันผู้เรียนจะงงมาก",
            "Jangan mencampur invoice subscription dengan invoice biaya belajar. Yang satu biaya layanan pusat, yang lain pemasukan dari orang tua atau siswa. Jika dicampur, materi jadi membingungkan.",
            "Jangan campur invois subscription dengan invois yuran. Satu ialah kos perkhidmatan pusat, satu lagi ialah pendapatan daripada ibu bapa atau pelajar. Jika dicampur, pelajaran jadi mengelirukan.",
          ),
          360,
        ),
      ],
      quiz: buildSubscriptionQuiz(),
    },
    {
      slug: "accountant-root-payroll",
      title: i18n("Chuẩn bị bảng lương đúng phạm vi", "Prepare payroll within scope", "在职责范围内准备工资表", "เตรียม payroll ตามขอบเขตงาน", "Menyiapkan payroll sesuai cakupan", "Menyediakan payroll mengikut skop"),
      lessons: [
        lesson(
          "accountant-root-payroll",
          i18n("Bảng lương: kiểm số trước khi duyệt", "Payroll: check numbers before approval", "工资表：审批前先核对数字", "Payroll: ตรวจตัวเลขก่อนอนุมัติ", "Payroll: cek angka sebelum persetujuan", "Payroll: semak angka sebelum kelulusan"),
          "/admin/payroll",
          i18n(
            "Bảng lương là phần nhạy cảm vì liên quan trực tiếp đến tiền của nhân sự. Cách giải thích dễ hiểu nhất là: trước khi ai đó được trả lương, kế toán cần gom đúng số liệu, kiểm khoản cộng trừ, chắc chắn người nhận và số tiền đúng, rồi mới đi qua các bước duyệt. Nếu tài khoản ở chi nhánh chỉ được giao chuẩn bị số liệu, hãy nói rõ đó là chuẩn bị, không phải quyền duyệt cuối cùng.",
            "Payroll is sensitive because it directly affects staff money. The simplest explanation is: before anyone is paid, accountants gather the right figures, check additions and deductions, make sure the payee and amount are correct, and then move through approval steps. If a branch account is only assigned to prepare figures, make clear that this is preparation, not final approval.",
            "工资表很敏感，因为它直接关系到员工收入。最简单的解释是：在任何人拿到工资前，会计要汇总正确数据、核对增减项、确认收款人和金额正确，然后再进入审批步骤。如果分支账号只被分配准备数据，要说明这是准备工作，不是最终审批权。",
            "Payroll เป็นเรื่องละเอียดอ่อนเพราะเกี่ยวกับเงินของพนักงานโดยตรง วิธีอธิบายง่ายที่สุดคือ ก่อนจ่ายเงินให้ใคร นักบัญชีต้องรวมตัวเลขให้ถูก ตรวจรายการเพิ่มหัก ให้แน่ใจว่าผู้รับและยอดเงินถูก แล้วค่อยผ่านขั้นอนุมัติ หากบัญชีสาขาถูกมอบหมายแค่เตรียมตัวเลข ต้องพูดให้ชัดว่านั่นคือการเตรียม ไม่ใช่สิทธิ์อนุมัติสุดท้าย",
            "Payroll sensitif karena langsung terkait uang staf. Penjelasan paling mudah: sebelum seseorang dibayar, akuntan mengumpulkan angka yang benar, memeriksa tambahan dan potongan, memastikan penerima serta nominal tepat, lalu masuk ke langkah persetujuan. Jika akun cabang hanya diberi tugas menyiapkan angka, jelaskan bahwa itu persiapan, bukan hak approval akhir.",
            "Payroll sensitif kerana berkait langsung dengan wang staf. Penjelasan paling mudah: sebelum seseorang dibayar, akauntan mengumpulkan angka betul, menyemak tambahan dan potongan, memastikan penerima serta jumlah tepat, lalu masuk ke langkah kelulusan. Jika akaun cawangan hanya diberi tugas menyediakan angka, jelaskan bahawa itu persediaan, bukan hak kelulusan akhir.",
          ),
          i18n(
            "Đọc kỳ lương, danh sách người nhận, tổng tiền, khoản cộng, khoản trừ, trạng thái duyệt và trạng thái chi trả. Một dòng lương chỉ nên đi tiếp khi có lý do rõ ràng và có thể kiểm lại.",
            "Read the pay period, payees, total amount, additions, deductions, approval status, and payment status. A payroll row should move forward only when the reason is clear and reviewable.",
            "查看工资期、收款人、总额、增项、扣项、审批状态和支付状态。只有原因清楚且可复查时，一行工资才应继续推进。",
            "ดูรอบเงินเดือน ผู้รับเงิน ยอดรวม รายการเพิ่ม รายการหัก สถานะอนุมัติ และสถานะจ่ายเงิน แถวเงินเดือนควรไปต่อเมื่อเหตุผลชัดเจนและตรวจย้อนหลังได้",
            "Baca periode payroll, penerima, total, tambahan, potongan, status persetujuan, dan status pembayaran. Satu baris payroll hanya maju jika alasannya jelas dan bisa diperiksa ulang.",
            "Baca tempoh payroll, penerima, jumlah, tambahan, potongan, status kelulusan dan status bayaran. Satu baris payroll hanya maju jika sebabnya jelas dan boleh disemak semula.",
          ),
          i18n(
            ["Mở bảng lương đúng kỳ.", "Kiểm danh sách người nhận và số tiền từng người.", "Xem kỹ khoản cộng, khoản trừ và lý do.", "Nếu số liệu ổn, chuyển qua bước duyệt theo đúng quyền.", "Chỉ đánh dấu đã trả khi tiền đã chuyển thật và có căn cứ đối chiếu."],
            ["Open the correct pay period.", "Check each payee and amount.", "Review additions, deductions, and reasons.", "If figures are correct, move to approval according to permission.", "Mark paid only after money has actually been transferred and can be reconciled."],
            ["打开正确的工资期。", "核对每位收款人和金额。", "仔细查看增项、扣项和原因。", "如果数字正确，按权限进入审批。", "只有实际转账且可核对后，才标记已支付。"],
            ["เปิดรอบเงินเดือนที่ถูกต้อง", "ตรวจผู้รับเงินและยอดเงินแต่ละคน", "ดูรายการเพิ่ม รายการหัก และเหตุผลให้ละเอียด", "ถ้าตัวเลขถูก ให้เข้าสู่ขั้นอนุมัติตามสิทธิ์", "ทำเครื่องหมายจ่ายแล้วเฉพาะหลังโอนเงินจริงและตรวจสอบได้"],
            ["Buka periode payroll yang benar.", "Cek setiap penerima dan nominalnya.", "Tinjau tambahan, potongan, dan alasannya.", "Jika angka benar, lanjut ke persetujuan sesuai izin.", "Tandai dibayar hanya setelah uang benar-benar ditransfer dan bisa dicocokkan."],
            ["Buka tempoh payroll yang betul.", "Semak setiap penerima dan jumlahnya.", "Semak tambahan, potongan dan sebabnya.", "Jika angka betul, lanjut ke kelulusan mengikut kebenaran.", "Tanda dibayar hanya selepas wang benar-benar dipindahkan dan boleh dipadankan."],
          ),
          i18n(
            "Đừng duyệt bảng lương chỉ vì muốn đóng kỳ cho xong. Với tiền lương, sai một khoản nhỏ cũng làm nhân sự mất niềm tin; nếu thấy số liệu lạ, dừng lại và xác minh trước.",
            "Do not approve payroll just to close the period. With staff pay, even a small error can damage trust; if a number looks unusual, pause and verify first.",
            "不要为了结束周期而审批工资表。工资哪怕小错也会影响员工信任；如果数字看起来异常，先暂停并核实。",
            "อย่าอนุมัติ payroll เพียงเพราะอยากปิดรอบให้เสร็จ เรื่องเงินเดือน ผิดเล็กน้อยก็ทำให้พนักงานเสียความเชื่อใจ ถ้าตัวเลขแปลก ให้หยุดและตรวจสอบก่อน",
            "Jangan menyetujui payroll hanya agar periode selesai. Dalam urusan gaji, kesalahan kecil bisa merusak kepercayaan staf; jika angka terlihat aneh, berhenti dan verifikasi dulu.",
            "Jangan luluskan payroll hanya supaya tempoh selesai. Dalam gaji staf, kesalahan kecil boleh merosakkan kepercayaan; jika angka kelihatan pelik, berhenti dan sahkan dahulu.",
          ),
          540,
        ),
      ],
      quiz: buildPayrollQuiz(),
    },
  ];

  return course;
}
