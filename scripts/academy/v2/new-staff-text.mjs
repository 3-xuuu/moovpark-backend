import { L, lesson, chapter } from "./new-text.mjs";

// ───────────────────────────── PARTNER (chi nhánh / khu) ─────────────────────────────

export const partnerChapters = {
    "partner-frontdesk-moovpass-points-trials": chapter(
        "partner-frontdesk-moovpass-points-trials",
        L(
            "MoovPass, ví điểm, quét cổng và học thử",
            "MoovPass, points, scanning, and trials",
            "MoovPass、积分、扫码与试听",
            "MoovPass แต้ม การสแกน และทดลองเรียน",
            "MoovPass, poin, pemindaian, dan kelas percobaan",
            "MoovPass, mata, pengimbasan dan kelas percubaan",
            "MoovPass, points, scan et cours d’essai",
            "MoovPass, puntos, escaneo y pruebas",
        ),
        [lesson(
            "partner-frontdesk-moovpass-points-trials",
            L(
                "Vận hành quầy: MoovPass, POS, quét cổng và lớp học thử",
                "Run the front desk: MoovPass, POS, scanning, and trial classes",
                "前台运营：MoovPass、POS、扫码与试听课",
                "งานหน้าร้าน: MoovPass, POS, สแกน และคลาสทดลอง",
                "Operasional front desk: MoovPass, POS, pemindaian, dan kelas percobaan",
                "Operasi kaunter: MoovPass, POS, pengimbasan dan kelas percubaan",
                "Gérer l’accueil : MoovPass, caisse, scan et cours d’essai",
                "Gestionar recepción: MoovPass, caja, escaneo y clases de prueba",
            ),
            "/admin/moovpass",
            L("Mở MoovPass", "Open MoovPass", "打开 MoovPass", "เปิด MoovPass", "Buka MoovPass", "Buka MoovPass", "Ouvrir MoovPass", "Abrir MoovPass"),
            L(
                "MoovPass và quét cổng chỉ mở khi đơn vị gốc giao đúng quyền; ví điểm chỉ có ở cây COMPLEX hoặc CENTER Hyper. MoovPass ở chi nhánh là thẻ buổi học, không phải vé cổng của tổ hợp. Lớp học thử do chi nhánh xử lý và phải chuyển thành đăng ký chính thức khi phụ huynh đồng ý.",
                "MoovPass and gate scanning open only when the root grants the matching capabilities; the points wallet exists only in the COMPLEX or Hyper CENTER tree. At branch level, MoovPass is a session card, not a complex gate ticket. The branch handles trial classes and must convert them to a formal registration when the parent agrees.",
                "MoovPass 和闸机扫码只有在根级授予相应权限后才开放；积分钱包只存在于 COMPLEX 或 Hyper CENTER 树。分支的 MoovPass 是课时卡，不是综合体门票。试听课由分支处理，家长同意后须转为正式报名。",
                "MoovPass และการสแกนประตูเปิดเมื่อ root ให้สิทธิ์ที่ตรงกัน ส่วนกระเป๋าแต้มมีเฉพาะโครงสร้าง COMPLEX หรือ Hyper CENTER MoovPass ของสาขาคือบัตรคาบเรียน ไม่ใช่ตั๋วประตูของคอมเพล็กซ์ คลาสทดลองจัดการโดยสาขาและต้องแปลงเป็นการลงทะเบียนจริงเมื่อผู้ปกครองตกลง",
                "MoovPass dan pemindaian gerbang terbuka hanya jika root memberi hak yang sesuai; dompet poin hanya ada di pohon COMPLEX atau Hyper CENTER. Di cabang, MoovPass adalah kartu sesi, bukan tiket gerbang kompleks. Kelas percobaan ditangani cabang dan harus dikonversi menjadi pendaftaran resmi saat orang tua setuju.",
                "MoovPass dan pengimbasan pintu dibuka hanya apabila root memberi hak yang sepadan; dompet mata hanya ada dalam pokok COMPLEX atau Hyper CENTER. Di cawangan, MoovPass ialah kad sesi, bukan tiket pintu kompleks. Kelas percubaan diurus cawangan dan mesti ditukar kepada pendaftaran rasmi apabila ibu bapa bersetuju.",
                "MoovPass et le scan des portiques ne s’ouvrent que si la racine accorde les droits correspondants ; le portefeuille de points n’existe que dans l’arbre COMPLEX ou Hyper CENTER. Au niveau d’une unité, MoovPass est une carte de séance, pas un billet de portique. Les cours d’essai doivent être convertis en inscription officielle.",
                "MoovPass y el escaneo de accesos solo se abren si la raíz concede los permisos; la cartera de puntos solo existe en el árbol COMPLEX o Hyper CENTER. En la sucursal, MoovPass es una tarjeta de sesiones, no una entrada del complejo. Las clases de prueba deben convertirse en inscripción formal.",
            ),
            [
                L("Kiểm quyền được giao trước khi hứa với khách; menu tự ẩn khi thiếu quyền.", "Check delegated rights before promising a service; the menu hides itself when a right is missing.", "先查被授予的权限再向客户承诺；缺权限时菜单会自动隐藏。", "ตรวจสิทธิ์ที่ได้รับก่อนสัญญากับลูกค้า เมนูจะซ่อนเมื่อขาดสิทธิ์", "Periksa hak delegasi sebelum menjanjikan layanan; menu akan tersembunyi jika hak kurang.", "Semak hak delegasi sebelum menjanjikan perkhidmatan; menu tersembunyi jika hak tiada.", "Vérifiez les droits délégués avant de promettre ; le menu se masque si le droit manque.", "Verifique permisos delegados antes de prometer; el menú se oculta si faltan."),
                L("Tại POS, nhận diện khách, kiểm số dư, trừ điểm, in biên lai và chỉ huỷ giao dịch do chính mình tạo.", "At POS, identify the customer, check the balance, redeem points, print the receipt, and cancel only your own transaction.", "在 POS 识别客户、核对余额、扣分、打印小票，并且只能取消自己创建的交易。", "ที่ POS ระบุลูกค้า ตรวจยอด ใช้แต้ม พิมพ์ใบเสร็จ และยกเลิกเฉพาะธุรกรรมที่ตนสร้าง", "Di POS, kenali pelanggan, cek saldo, potong poin, cetak struk, dan batalkan hanya transaksi sendiri.", "Di POS, kenal pelanggan, semak baki, potong mata, cetak resit dan batalkan hanya transaksi sendiri.", "Au POS, identifiez le client, vérifiez le solde, débitez, imprimez le reçu et annulez seulement vos transactions.", "En el POS, identifique al cliente, verifique saldo, canjee, imprima el recibo y anule solo sus transacciones."),
                L("Kết thúc học thử, ghi kết quả vào lead và tạo đăng ký hoặc đóng lead có lý do.", "After a trial, record the outcome on the lead and create a registration or close it with a reason.", "试听结束后在线索上记录结果，并创建报名或带原因关闭。", "หลังทดลองเรียน บันทึกผลบนลีดและสร้างการลงทะเบียนหรือปิดพร้อมเหตุผล", "Setelah percobaan, catat hasil pada lead dan buat pendaftaran atau tutup dengan alasan.", "Selepas percubaan, catat hasil pada petunjuk dan cipta pendaftaran atau tutup dengan sebab.", "Après l’essai, consignez le résultat et créez l’inscription ou clôturez avec un motif.", "Tras la prueba, registre el resultado y cree la inscripción o ciérrela con motivo."),
            ],
            [
                L("Đừng nạp điểm hoặc sửa ví khách nếu chi nhánh không được giao quyền.", "Do not top up points or edit a customer wallet without the delegated right.", "未获授权时不要为积分充值或修改客户钱包。", "อย่าเติมแต้มหรือแก้กระเป๋าลูกค้าถ้าไม่ได้รับสิทธิ์", "Jangan isi poin atau ubah dompet pelanggan tanpa hak delegasi.", "Jangan tambah mata atau ubah dompet pelanggan tanpa hak delegasi.", "N’ajoutez pas de points et ne modifiez pas un portefeuille sans droit délégué.", "No recargue puntos ni edite carteras sin permiso delegado."),
                L("Đừng dùng MoovPass của chi nhánh để soát vé sự kiện của tổ hợp.", "Do not use a branch MoovPass to validate complex event tickets.", "不要用分支 MoovPass 核验综合体活动票。", "อย่าใช้ MoovPass ของสาขาตรวจตั๋วกิจกรรมของคอมเพล็กซ์", "Jangan pakai MoovPass cabang untuk memvalidasi tiket acara kompleks.", "Jangan guna MoovPass cawangan untuk mengesahkan tiket acara kompleks.", "N’utilisez pas MoovPass d’une unité pour valider les billets d’un complexe.", "No use MoovPass de sucursal para validar entradas del complejo."),
            ],
            { durationSec: 360, accessPolicy: "INHERIT_COURSE" },
        )],
    ),

    "partner-notifications-settings-translation": chapter(
        "partner-notifications-settings-translation",
        L(
            "Thông báo, ngôn ngữ và cấu hình chi nhánh",
            "Notifications, language, and branch settings",
            "通知、语言与分支设置",
            "การแจ้งเตือน ภาษา และการตั้งค่าสาขา",
            "Notifikasi, bahasa, dan pengaturan cabang",
            "Notifikasi, bahasa dan tetapan cawangan",
            "Notifications, langues et paramètres",
            "Notificaciones, idioma y ajustes",
        ),
        [lesson(
            "partner-notifications-settings-translation",
            L(
                "Gửi thông báo đúng lớp và duyệt bản dịch",
                "Send class-scoped notifications and approve translations",
                "按班级发送通知并审核翻译",
                "ส่งการแจ้งเตือนตามคลาสและอนุมัติคำแปล",
                "Kirim notifikasi per kelas dan setujui terjemahan",
                "Hantar notifikasi mengikut kelas dan luluskan terjemahan",
                "Envoyer des notifications par classe et valider les traductions",
                "Enviar notificaciones por clase y aprobar traducciones",
            ),
            "/admin/notifications",
            L("Mở thông báo", "Open notifications", "打开通知", "เปิดการแจ้งเตือน", "Buka notifikasi", "Buka notifikasi", "Ouvrir les notifications", "Abrir notificaciones"),
            L(
                "Chi nhánh chỉ gửi thông báo cho lớp của mình; không gửi toàn hệ thống. Nội dung đa ngôn ngữ phải qua cổng duyệt bản dịch khi đơn vị gốc bật yêu cầu. Cấu hình chi nhánh gồm tên, liên hệ, giờ làm và các công tắc vận hành.",
                "A branch can send notifications only to its own classes, never system-wide. Multilingual content must pass translation review when the root enables it. Branch settings cover name, contact, hours, and operating switches.",
                "分支只能向自己的班级发送通知，不能全系统群发。根级开启要求时，多语言内容必须通过翻译审核。分支设置包括名称、联系方式、工作时间和运营开关。",
                "สาขาส่งการแจ้งเตือนได้เฉพาะคลาสของตน ไม่ทั่วระบบ เนื้อหาหลายภาษาต้องผ่านการตรวจแปลเมื่อ root เปิดใช้ การตั้งค่าสาขารวมชื่อ ช่องทางติดต่อ เวลาทำการ และสวิตช์การดำเนินงาน",
                "Cabang hanya mengirim notifikasi ke kelasnya sendiri, tidak ke seluruh sistem. Konten multibahasa harus melewati tinjauan terjemahan bila root mengaktifkannya. Pengaturan cabang mencakup nama, kontak, jam operasional, dan sakelar operasional.",
                "Cawangan hanya menghantar notifikasi kepada kelas sendiri, bukan seluruh sistem. Kandungan berbilang bahasa mesti melalui semakan terjemahan apabila root mengaktifkannya. Tetapan cawangan merangkumi nama, hubungan, waktu operasi dan suis operasi.",
                "Une unité n’envoie des notifications qu’à ses propres classes, jamais à tout le système. Les contenus multilingues passent par la validation si la racine l’exige. Les paramètres couvrent nom, contact, horaires et options.",
                "Una sucursal solo envía notificaciones a sus clases, nunca a todo el sistema. El contenido multilingüe pasa revisión si la raíz lo activa. Los ajustes cubren nombre, contacto, horario y opciones.",
            ),
            [
                L("Chọn đúng lớp, đúng nhóm người nhận và đọc lại bản nháp trước khi gửi.", "Choose the right class and audience, then reread the draft before sending.", "选对班级和收件人群，发送前重读草稿。", "เลือกคลาสและกลุ่มผู้รับให้ถูกต้อง แล้วอ่านร่างก่อนส่ง", "Pilih kelas dan audiens yang tepat, lalu baca ulang draf sebelum kirim.", "Pilih kelas dan audiens yang betul, kemudian baca semula draf sebelum hantar.", "Choisissez la classe et le public, puis relisez le brouillon avant l’envoi.", "Elija clase y destinatarios, y relea el borrador antes de enviar."),
                L("Duyệt hoặc từ chối bản dịch kèm lý do; bản bị từ chối sẽ quay lại người soạn.", "Approve or reject each translation with a reason; rejected items return to the author.", "审核翻译并写明理由；被拒绝的会回到编辑者。", "อนุมัติหรือปฏิเสธคำแปลพร้อมเหตุผล รายการที่ถูกปฏิเสธจะกลับไปยังผู้เขียน", "Setujui atau tolak terjemahan dengan alasan; yang ditolak kembali ke penulis.", "Luluskan atau tolak terjemahan dengan sebab; yang ditolak kembali kepada penulis.", "Validez ou refusez une traduction avec un motif ; l’élément refusé revient à l’auteur.", "Apruebe o rechace traducciones con motivo; lo rechazado vuelve al autor."),
                L("Cập nhật cấu hình chi nhánh sau khi đổi địa chỉ, số điện thoại hoặc giờ làm.", "Update branch settings after changing address, phone, or opening hours.", "地址、电话或营业时间变更后更新分支设置。", "อัปเดตการตั้งค่าสาขาเมื่อเปลี่ยนที่อยู่ เบอร์โทร หรือเวลาทำการ", "Perbarui pengaturan cabang setelah alamat, telepon, atau jam operasional berubah.", "Kemas kini tetapan cawangan selepas alamat, telefon atau waktu operasi berubah.", "Mettez à jour les paramètres après un changement d’adresse, de téléphone ou d’horaires.", "Actualice ajustes tras cambiar dirección, teléfono u horario."),
            ],
            [
                L("Đừng gửi thông báo toàn hệ thống từ tài khoản chi nhánh.", "Do not send system-wide notifications from a branch account.", "不要用分支账号发送全系统通知。", "อย่าส่งการแจ้งเตือนทั่วระบบจากบัญชีสาขา", "Jangan kirim notifikasi seluruh sistem dari akun cabang.", "Jangan hantar notifikasi seluruh sistem daripada akaun cawangan.", "N’envoyez pas de notification globale depuis un compte d’unité.", "No envíe notificaciones globales desde una cuenta de sucursal."),
                L("Đừng bỏ qua cổng duyệt bản dịch khi đơn vị gốc đang bật yêu cầu.", "Do not bypass translation review while the root requires it.", "根级要求开启时不要绕过翻译审核。", "อย่าข้ามการตรวจแปลเมื่อ root เปิดข้อกำหนด", "Jangan lewati tinjauan terjemahan saat root mewajibkannya.", "Jangan langkau semakan terjemahan semasa root mewajibkannya.", "Ne contournez pas la validation tant que la racine l’exige.", "No omita la revisión mientras la raíz la exija."),
            ],
            { durationSec: 300 },
        )],
    ),
};

// ───────────────────────────── RECEPTION ─────────────────────────────

export const receptionChapters = {
    "reception-points-trials-catalog": chapter(
        "reception-points-trials-catalog",
        L(
            "Quầy điểm, học thử và tra cứu lớp",
            "Points POS, trials, and class lookup",
            "积分收银、试听与班级查询",
            "POS แต้ม ทดลองเรียน และค้นหาคลาส",
            "POS poin, kelas percobaan, dan pencarian kelas",
            "POS mata, kelas percubaan dan carian kelas",
            "Caisse de points, essais et recherche de classes",
            "Caja de puntos, pruebas y consulta de clases",
        ),
        [lesson(
            "reception-points-trials-catalog",
            L(
                "Trừ điểm tại quầy, xử lý học thử và tra cứu lớp–lịch–học phí",
                "Redeem points at the desk, handle trials, and look up classes, schedules, and tuition",
                "前台扣分、处理试听并查询班级、课表与学费",
                "ใช้แต้มที่เคาน์เตอร์ จัดการทดลองเรียน และค้นหาคลาส ตารางเรียน ค่าเรียน",
                "Potong poin di meja, tangani kelas percobaan, dan cari kelas, jadwal, biaya",
                "Potong mata di kaunter, urus kelas percubaan dan cari kelas, jadual, yuran",
                "Débiter des points, gérer les essais et consulter classes, horaires et tarifs",
                "Canjear puntos, gestionar pruebas y consultar clases, horarios y tarifas",
            ),
            "/admin/points/pos",
            L("Mở quầy điểm", "Open points POS", "打开积分收银台", "เปิด POS แต้ม", "Buka POS poin", "Buka POS mata", "Ouvrir la caisse de points", "Abrir caja de puntos"),
            L(
                "Quầy điểm chỉ dùng để trừ điểm bán hàng, không nạp điểm và không sửa số dư; quầy chỉ xuất hiện khi đơn vị có ví điểm. Lớp, lịch và gói học phí ở màn lễ tân là chỉ đọc để trả lời khách; mọi thay đổi giá thuộc chủ đơn vị hoặc kế toán.",
                "The points POS only redeems value for sales; it does not top up or edit balances, and appears only when the unit has the points wallet. Classes, schedules, and tuition plans are read-only at reception for answering guests; price changes belong to the owner or accountant.",
                "积分收银台只用于消费扣分，不能充值或改余额，并且只在单位有积分钱包时出现。前台的班级、课表、学费方案是只读，用于回答客户；改价属于业主或会计。",
                "POS แต้มใช้เฉพาะหักแต้มขายสินค้า ไม่เติมแต้มและไม่แก้ยอด และจะแสดงเมื่อหน่วยมีกระเป๋าแต้มเท่านั้น คลาส ตารางเรียน และแพ็กเกจค่าเรียนเป็นแบบอ่านอย่างเดียวสำหรับตอบลูกค้า การแก้ราคาเป็นของเจ้าของหรือบัญชี",
                "POS poin hanya memotong poin untuk penjualan; tidak mengisi ulang atau mengubah saldo, dan hanya muncul bila unit memiliki dompet poin. Kelas, jadwal, dan paket biaya bersifat hanya-baca di resepsionis; perubahan harga milik pemilik atau akuntan.",
                "POS mata hanya memotong mata untuk jualan; tidak menambah atau mengubah baki, dan hanya muncul apabila unit mempunyai dompet mata. Kelas, jadual dan pelan yuran hanya-baca di kaunter; perubahan harga milik pemilik atau akauntan.",
                "La caisse de points sert uniquement à débiter des ventes ; pas de recharge ni de modification de solde, et elle n’apparaît que si l’unité possède le portefeuille. Classes, horaires et forfaits sont en lecture seule à l’accueil ; les prix relèvent du propriétaire ou de la comptabilité.",
                "La caja de puntos solo canjea ventas; no recarga ni edita saldos, y solo aparece si la unidad tiene cartera de puntos. Clases, horarios y planes son de solo lectura en recepción; los precios son del propietario o contabilidad.",
            ),
            [
                L("Tại POS, quét hoặc nhập thẻ, đọc tên khách và số dư trước khi trừ điểm.", "At POS, scan or enter the card, read the customer name and balance before redeeming.", "在 POS 扫描或输入卡号，扣分前先读客户姓名和余额。", "ที่ POS สแกนหรือกรอกบัตร อ่านชื่อลูกค้าและยอดคงเหลือก่อนใช้แต้ม", "Di POS, pindai atau masukkan kartu, baca nama pelanggan dan saldo sebelum memotong poin.", "Di POS, imbas atau masukkan kad, baca nama pelanggan dan baki sebelum potong mata.", "Au POS, scannez la carte, lisez le nom et le solde avant de débiter.", "En el POS, escanee la tarjeta, lea nombre y saldo antes de canjear."),
                L("Tra cứu lớp và lịch để xác nhận còn chỗ; tra cứu gói học phí để báo giá đúng.", "Look up class schedules to confirm availability and tuition plans to quote correctly.", "查询班级和课表确认名额，查询学费方案正确报价。", "ค้นหาคลาสและตารางเรียนเพื่อยืนยันที่ว่าง และแพ็กเกจค่าเรียนเพื่อเสนอราคา", "Cari kelas dan jadwal untuk memastikan ketersediaan, serta paket biaya untuk mengutip harga.", "Cari kelas dan jadual untuk memastikan kekosongan, serta pelan yuran untuk sebut harga.", "Consultez classes et horaires pour vérifier les places, et les forfaits pour le bon tarif.", "Consulte clases y horarios para confirmar plazas, y planes para cotizar."),
                L("Chuyển yêu cầu học thử cho đúng người phụ trách và ghi lại kết quả.", "Route trial requests to the right owner and record the outcome.", "把试听请求转给正确负责人并记录结果。", "ส่งคำขอทดลองเรียนให้ผู้รับผิดชอบและบันทึกผล", "Teruskan permintaan kelas percobaan ke penanggung jawab dan catat hasilnya.", "Salurkan permintaan kelas percubaan kepada pemilik tugas dan catat hasil.", "Transmettez les demandes d’essai au bon responsable et consignez le résultat.", "Derive solicitudes de prueba al responsable y registre el resultado."),
            ],
            [
                L("Đừng nạp điểm hoặc điều chỉnh ví khách tại quầy lễ tân.", "Do not top up points or adjust a customer wallet at reception.", "不要在前台为积分充值或调整客户钱包。", "อย่าเติมแต้มหรือปรับกระเป๋าลูกค้าที่เคาน์เตอร์", "Jangan isi poin atau menyesuaikan dompet pelanggan di resepsionis.", "Jangan tambah mata atau melaras dompet pelanggan di kaunter.", "Ne rechargez pas de points et ne modifiez pas de portefeuille à l’accueil.", "No recargue puntos ni ajuste carteras en recepción."),
                L("Đừng sửa giá hoặc tạo gói học phí mới để chiều khách.", "Do not edit prices or create a new tuition plan to accommodate a guest.", "不要为了迁就客户而改价或新建学费方案。", "อย่าแก้ราคาหรือสร้างแพ็กเกจใหม่เพื่อเอาใจลูกค้า", "Jangan ubah harga atau buat paket biaya baru untuk menuruti pelanggan.", "Jangan ubah harga atau cipta pelan yuran baru untuk memenuhi permintaan tetamu.", "Ne modifiez pas les prix et ne créez pas de forfait pour arranger un client.", "No edite precios ni cree planes para complacer al cliente."),
            ],
            { durationSec: 300 },
        )],
    ),
};

// ───────────────────────────── ACADEMIC ─────────────────────────────

export const academicChapters = {
    "academic-teacher-assignments-holidays": chapter(
        "academic-teacher-assignments-holidays",
        L(
            "Phân công giáo viên và ngày nghỉ",
            "Teacher assignments and holidays",
            "教师分配与假期",
            "การมอบหมายครูและวันหยุด",
            "Penugasan guru dan hari libur",
            "Penugasan guru dan cuti",
            "Affectation des enseignants et congés",
            "Asignación de profesores y festivos",
        ),
        [lesson(
            "academic-teacher-assignments-holidays",
            L(
                "Gán giáo viên vào chi nhánh, lớp và lịch; xử lý ngày nghỉ",
                "Assign teachers to branches, classes, and schedules; handle holidays",
                "把教师分配到分支、班级和课表；处理假期",
                "มอบหมายครูให้สาขา คลาส และตารางเรียน จัดการวันหยุด",
                "Tugaskan guru ke cabang, kelas, dan jadwal; tangani hari libur",
                "Tugaskan guru ke cawangan, kelas dan jadual; urus cuti",
                "Affecter les enseignants aux unités, classes et horaires ; gérer les congés",
                "Asignar profesores a unidades, clases y horarios; gestionar festivos",
            ),
            "/admin/teacher-assignments",
            L("Mở phân công", "Open assignments", "打开分配", "เปิดการมอบหมาย", "Buka penugasan", "Buka penugasan", "Ouvrir les affectations", "Abrir asignaciones"),
            L(
                "Giáo viên thuộc pool của đơn vị gốc. Học vụ gán giáo viên vào chi nhánh trước, rồi vào lớp hoặc lịch cụ thể. Ngày nghỉ khai ở /admin/holidays sẽ chặn tạo buổi mới và cảnh báo buổi đã xếp trùng ngày nghỉ.",
                "Teachers belong to the root pool. Academic staff first assign a teacher to a branch, then to a class or schedule. Holidays declared at /admin/holidays block new sessions and warn about existing sessions on those dates.",
                "教师属于根级人才池。教务先把教师分配到分支，再分配到班级或课表。/admin/holidays 中的假期会阻止新建课次，并提醒已排课次撞假。",
                "ครูอยู่ในพูลของ root ฝ่ายวิชาการมอบหมายครูให้สาขาก่อน แล้วจึงให้คลาสหรือตารางเรียน วันหยุดที่ /admin/holidays จะบล็อกการสร้างคาบใหม่และเตือนคาบที่จัดไว้ตรงวันหยุด",
                "Guru berada di pool root. Akademik menugaskan guru ke cabang dulu, lalu ke kelas atau jadwal. Hari libur di /admin/holidays memblokir sesi baru dan memperingatkan sesi yang sudah terjadwal.",
                "Guru berada dalam pool root. Akademik menugaskan guru ke cawangan dahulu, kemudian ke kelas atau jadual. Cuti di /admin/holidays menyekat sesi baharu dan memberi amaran sesi sedia ada.",
                "Les enseignants appartiennent au pool racine. L’équipe académique les affecte d’abord à une unité, puis à une classe ou un horaire. Les congés sur /admin/holidays bloquent les nouvelles séances et alertent sur les séances existantes.",
                "Los profesores pertenecen al pool raíz. Académico los asigna primero a una unidad y luego a clase u horario. Los festivos en /admin/holidays bloquean sesiones nuevas y avisan de las existentes.",
            ),
            [
                L("Gán giáo viên vào đúng chi nhánh trước khi gán lớp; kiểm giáo viên dạy nhiều đơn vị.", "Assign the teacher to the right branch before assigning classes; check multi-unit teachers.", "先把教师分到正确分支，再分班级；检查跨单位教师。", "มอบหมายครูให้สาขาที่ถูกต้องก่อนมอบคลาส ตรวจครูที่สอนหลายหน่วย", "Tugaskan guru ke cabang yang benar sebelum kelas; periksa guru multi-unit.", "Tugaskan guru ke cawangan betul sebelum kelas; semak guru berbilang unit.", "Affectez l’enseignant à la bonne unité avant les classes ; vérifiez les multi-sites.", "Asigne el profesor a la sucursal correcta antes de clases; revise multiunidad."),
                L("Khai ngày nghỉ trước khi xếp lịch tháng mới và xử lý buổi trùng bằng đổi lịch hoặc học bù.", "Declare holidays before scheduling the new month and resolve clashes by rescheduling or makeup.", "排下月课表前先登记假期，冲突课次用改期或补课处理。", "ประกาศวันหยุดก่อนจัดตารางเดือนใหม่ และแก้คาบชนด้วยการเลื่อนหรือเรียนชดเชย", "Tetapkan hari libur sebelum menyusun jadwal bulan baru dan selesaikan benturan dengan reschedule atau kelas pengganti.", "Tetapkan cuti sebelum menyusun jadual bulan baharu dan selesaikan pertembungan dengan jadual semula atau kelas ganti.", "Déclarez les congés avant de planifier le mois et réglez les conflits par report ou rattrapage.", "Declare festivos antes de programar el mes y resuelva conflictos con reprogramación o recuperación."),
                L("Sau khi đổi phân công, mở lịch giáo viên để kiểm không trùng buổi hoặc trùng lớp.", "After changing assignments, open the teacher schedule to check for overlapping sessions or classes.", "调整分配后打开教师课表，检查课次或班级是否重叠。", "หลังเปลี่ยนการมอบหมาย เปิดตารางครูเพื่อตรวจคาบหรือคลาสซ้ำ", "Setelah mengubah penugasan, buka jadwal guru untuk memeriksa sesi atau kelas bertumpuk.", "Selepas mengubah penugasan, buka jadual guru untuk menyemak sesi atau kelas bertindih.", "Après un changement, ouvrez l’emploi du temps pour détecter les chevauchements.", "Tras cambiar asignaciones, abra el horario del profesor para detectar solapamientos."),
            ],
            [
                L("Đừng xoá giáo viên khỏi pool khi chỉ muốn gỡ khỏi một chi nhánh.", "Do not delete a teacher from the pool just to remove them from one branch.", "只想从某分支移除时不要从人才池删除教师。", "อย่าลบครูออกจากพูลเพียงเพื่อถอดออกจากสาขาเดียว", "Jangan hapus guru dari pool hanya untuk melepas dari satu cabang.", "Jangan hapus guru daripada pool hanya untuk melepaskan dari satu cawangan.", "Ne supprimez pas un enseignant du pool pour le retirer d’une seule unité.", "No elimine al profesor del pool solo para quitarlo de una sucursal."),
                L("Đừng xếp lịch vào ngày nghỉ rồi sửa sau; hệ thống đã cảnh báo trước.", "Do not schedule on a holiday and fix it later; the system already warns you.", "不要先排到假期再修；系统已提前警告。", "อย่าจัดตารางในวันหยุดแล้วค่อยแก้ ระบบเตือนแล้ว", "Jangan menjadwalkan pada hari libur lalu memperbaikinya; sistem sudah memperingatkan.", "Jangan jadualkan pada hari cuti kemudian betulkan; sistem sudah memberi amaran.", "Ne planifiez pas un congé pour corriger ensuite ; le système vous prévient.", "No programe en festivo para corregir después; el sistema ya avisa."),
            ],
            { durationSec: 330 },
        )],
    ),

    "academic-trials-churn-renewals": chapter(
        "academic-trials-churn-renewals",
        L(
            "Học thử, rủi ro nghỉ học và tái ghi danh",
            "Trials, churn risk, and renewals",
            "试听、流失风险与续报",
            "ทดลองเรียน ความเสี่ยงเลิกเรียน และการต่ออายุ",
            "Kelas percobaan, risiko berhenti, dan perpanjangan",
            "Kelas percubaan, risiko berhenti dan pembaharuan",
            "Essais, risque d’abandon et renouvellements",
            "Pruebas, riesgo de abandono y renovaciones",
        ),
        [lesson(
            "academic-trials-churn-renewals",
            L(
                "Theo dõi học thử, cảnh báo nghỉ học và chuẩn bị tái ghi danh",
                "Track trials, churn warnings, and prepare renewals",
                "跟踪试听、流失预警并准备续报",
                "ติดตามทดลองเรียน แจ้งเตือนเลิกเรียน และเตรียมต่ออายุ",
                "Lacak kelas percobaan, peringatan berhenti, dan siapkan perpanjangan",
                "Jejak kelas percubaan, amaran berhenti dan sedia pembaharuan",
                "Suivre les essais, les alertes d’abandon et préparer les renouvellements",
                "Seguir pruebas, alertas de abandono y preparar renovaciones",
            ),
            "/admin/trials",
            L("Mở học thử", "Open trials", "打开试听", "เปิดทดลองเรียน", "Buka kelas percobaan", "Buka kelas percubaan", "Ouvrir les essais", "Abrir pruebas"),
            L(
                "Ba màn này dùng chung dữ liệu lớp và học viên nhưng trả lời ba câu khác nhau: học thử đã chuyển thành đăng ký chưa, học viên nào có nguy cơ nghỉ, và ai cần được mời tái ghi danh. Học vụ không có màn gói học phí và không sửa giá; khi cần đối chiếu gói, xem thông tin gắn với lớp hoặc hỏi kinh doanh/chủ đơn vị.",
                "These three screens share class and student data but answer different questions: whether a trial became a registration, which students are at risk, and who should be invited to renew. Academic staff have no tuition-plan screen and cannot edit prices; to check a plan, use the plan attached to the class or ask sales/the owner.",
                "这三个页面共享班级和学员数据，但回答不同问题：试听是否转为报名、哪些学员有流失风险、谁应被邀请续报。教务没有学费方案页面，也不能改价；需要核对方案时，查看班级关联信息或询问销售/业主。",
                "สามหน้าจอใช้ข้อมูลคลาสและผู้เรียนร่วมกันแต่ตอบคำถามต่างกัน: ทดลองเรียนกลายเป็นการลงทะเบียนหรือยัง ผู้เรียนคนใดเสี่ยงเลิก และใครควรถูกเชิญต่ออายุ ฝ่ายวิชาการไม่มีหน้าจอแพ็กเกจค่าเรียนและแก้ราคาไม่ได้ หากต้องตรวจแพ็กเกจ ให้ดูข้อมูลที่ผูกกับคลาสหรือถามฝ่ายขาย/เจ้าของ",
                "Tiga layar berbagi data kelas dan siswa tetapi menjawab pertanyaan berbeda: apakah kelas percobaan menjadi pendaftaran, siswa mana yang berisiko, dan siapa yang perlu diundang memperpanjang. Akademik tidak memiliki layar paket biaya dan tidak dapat mengubah harga; untuk memeriksa paket, lihat data yang terhubung ke kelas atau tanyakan sales/pemilik.",
                "Tiga skrin berkongsi data kelas dan pelajar tetapi menjawab soalan berbeza: adakah kelas percubaan menjadi pendaftaran, pelajar mana berisiko, dan siapa perlu dijemput memperbaharui. Akademik tiada skrin pelan yuran dan tidak boleh mengubah harga; untuk menyemak pelan, lihat data berkaitan kelas atau tanya sales/pemilik.",
                "Ces trois écrans partagent les données mais répondent à des questions différentes : essai converti, élèves à risque et renouvellements à proposer. L’équipe académique n’a pas d’écran de forfaits et ne modifie pas les prix ; pour vérifier un forfait, consultez les données de la classe ou demandez au commercial/propriétaire.",
                "Estas tres pantallas comparten datos pero responden preguntas distintas: prueba convertida, alumnos en riesgo y renovaciones. Académico no tiene pantalla de planes ni edita precios; para comprobar un plan, use los datos de la clase o pregunte a ventas/propietario.",
            ),
            [
                L("Mỗi tuần mở Rủi ro nghỉ học, lọc theo chi nhánh và xử lý các ca có điểm danh giảm.", "Each week open churn risk, filter by branch, and handle cases with falling attendance.", "每周打开流失风险，按分支筛选并处理出勤下降的学员。", "ทุกสัปดาห์เปิดความเสี่ยงเลิกเรียน กรองตามสาขา และจัดการรายที่การเข้าเรียนลดลง", "Setiap minggu buka risiko berhenti, filter per cabang, dan tangani kasus dengan absensi menurun.", "Setiap minggu buka risiko berhenti, tapis mengikut cawangan dan urus kes dengan kehadiran menurun.", "Chaque semaine, ouvrez les risques, filtrez par unité et traitez les baisses de présence.", "Cada semana abra riesgos, filtre por sucursal y trate casos con asistencia descendente."),
                L("Trước khi hết khoá, mở Tái ghi danh, phối hợp kinh doanh và ghi chú cuộc gọi với phụ huynh.", "Before a course ends, open renewals, coordinate with sales, and note the parent conversation.", "结课前打开续报，与销售配合并记录与家长的沟通。", "ก่อนจบคอร์ส เปิดการต่ออายุ ประสานฝ่ายขาย และบันทึกการคุยกับผู้ปกครอง", "Sebelum kursus berakhir, buka perpanjangan, koordinasi dengan sales, dan catat percakapan dengan orang tua.", "Sebelum kursus tamat, buka pembaharuan, selaras dengan sales dan catat perbualan dengan ibu bapa.", "Avant la fin, ouvrez les renouvellements, coordonnez avec le commercial et notez l’échange avec le parent.", "Antes de terminar, abra renovaciones, coordine con ventas y registre la conversación."),
                L("Với học thử, ghi rõ kết quả và chuyển thành đăng ký hoặc đóng lead để không treo dữ liệu.", "For trials, record the outcome and either create a registration or close the lead so no data is left hanging.", "试听要写清结果，并转为报名或关闭线索，避免悬空。", "สำหรับทดลองเรียน บันทึกผลให้ชัดและสร้างการลงทะเบียนหรือปิดลีดเพื่อไม่ให้ค้าง", "Untuk kelas percobaan, catat hasil dan buat pendaftaran atau tutup lead agar tidak menggantung.", "Untuk kelas percubaan, catat hasil dan cipta pendaftaran atau tutup petunjuk supaya tidak tergantung.", "Pour un essai, consignez le résultat et créez l’inscription ou clôturez le prospect.", "En pruebas, registre el resultado y cree la inscripción o cierre el lead."),
            ],
            [
                L("Đừng sửa giá hoặc tạo gói học phí; việc đó thuộc kinh doanh/chủ đơn vị.", "Do not edit prices or create tuition plans; that belongs to sales or the owner.", "不要改价或创建学费方案；这属于销售/业主。", "อย่าแก้ราคาหรือสร้างแพ็กเกจค่าเรียน งานนั้นเป็นของฝ่ายขาย/เจ้าของ", "Jangan ubah harga atau membuat paket biaya; itu tugas sales atau pemilik.", "Jangan ubah harga atau cipta pelan yuran; itu tugas sales atau pemilik.", "Ne modifiez pas les prix et ne créez pas de forfait ; cela relève du commercial ou du propriétaire.", "No edite precios ni cree planes; corresponde a ventas o al propietario."),
                L("Đừng đóng lead học thử mà không ghi lý do; báo cáo sẽ mất nguyên nhân.", "Do not close a trial lead without a reason; reporting loses the cause.", "关闭试听线索时不要不写原因，否则报表会丢失原因。", "อย่าปิดลีดทดลองเรียนโดยไม่ระบุเหตุผล รายงานจะขาดสาเหตุ", "Jangan tutup lead percobaan tanpa alasan; laporan kehilangan penyebabnya.", "Jangan tutup petunjuk percubaan tanpa sebab; laporan kehilangan puncanya.", "Ne clôturez pas un prospect d’essai sans motif ; les rapports perdraient la cause.", "No cierre un lead de prueba sin motivo; los informes pierden la causa."),
            ],
            { durationSec: 330 },
        )],
    ),
};
