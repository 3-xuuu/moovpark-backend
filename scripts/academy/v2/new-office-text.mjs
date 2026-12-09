import { L, lesson, chapter } from "./new-text.mjs";

// ───────────────────────────── SALES ─────────────────────────────

export const salesChapters = {
    "sales-lookups-classes-and-tuition": chapter(
        "sales-lookups-classes-and-tuition",
        L(
            "Tra cứu học viên, lớp và học phí",
            "Student, class, and tuition lookup",
            "学员、班级与学费查询",
            "ค้นหาผู้เรียน คลาส และค่าเรียน",
            "Pencarian siswa, kelas, dan biaya",
            "Carian pelajar, kelas dan yuran",
            "Recherche élèves, classes et tarifs",
            "Búsqueda de alumnos, clases y tarifas",
        ),
        [lesson(
            "sales-lookups-classes-and-tuition",
            L(
                "Tra cứu trước khi tư vấn: học viên, lớp, lịch và học phí",
                "Look up before advising: students, classes, schedules, and tuition",
                "咨询前查询：学员、班级、课表与学费",
                "ค้นหาก่อนให้คำปรึกษา: ผู้เรียน คลาส ตารางเรียน และค่าเรียน",
                "Cari sebelum memberi saran: siswa, kelas, jadwal, dan biaya",
                "Cari sebelum menasihati: pelajar, kelas, jadual dan yuran",
                "Consultez avant de conseiller : élèves, classes, horaires et tarifs",
                "Consulte antes de asesorar: alumnos, clases, horarios y tarifas",
            ),
            "/admin/students",
            L("Mở học viên", "Open students", "打开学员", "เปิดผู้เรียน", "Buka siswa", "Buka pelajar", "Ouvrir les élèves", "Abrir alumnos"),
            L(
                "Trước khi hứa với phụ huynh, kiểm bốn thứ: hồ sơ học viên hiện có, lớp còn chỗ, lịch phù hợp và gói học phí đang áp dụng. SALES không mở màn học thử; khi khách muốn học thử, chuyển yêu cầu cho lễ tân hoặc học vụ và ghi chú vào lead.",
                "Before promising a parent anything, check four things: the existing student record, class availability, a suitable schedule, and the active tuition plan. SALES cannot open the trial screen; when a guest wants a trial, hand the request to reception or academic staff and note it on the lead.",
                "向家长承诺前先查四件事：现有学员档案、班级名额、合适课表和当前学费方案。SALES 不能打开试听页面；客户想试听时，把请求转给前台或教务，并写进线索。",
                "ก่อนสัญญากับผู้ปกครอง ให้ตรวจสี่อย่าง: โปรไฟล์ผู้เรียนเดิม ที่ว่างในคลาส ตารางที่เหมาะ และแพ็กเกจค่าเรียนที่ใช้อยู่ SALES เปิดหน้าทดลองเรียนไม่ได้ เมื่อลูกค้าต้องการทดลองเรียน ให้ส่งต่อให้เคาน์เตอร์หรือฝ่ายวิชาการและบันทึกในลีด",
                "Sebelum berjanji kepada orang tua, periksa empat hal: catatan siswa, ketersediaan kelas, jadwal yang cocok, dan paket biaya aktif. SALES tidak dapat membuka layar kelas percobaan; saat pelanggan ingin mencoba, teruskan ke resepsionis atau akademik dan catat di lead.",
                "Sebelum berjanji kepada ibu bapa, semak empat perkara: rekod pelajar, kekosongan kelas, jadual yang sesuai dan pelan yuran aktif. SALES tidak boleh membuka skrin kelas percubaan; apabila tetamu mahu mencuba, serahkan kepada kaunter atau akademik dan catat pada petunjuk.",
                "Avant de promettre, vérifiez quatre points : dossier élève, places disponibles, horaire adapté et forfait actif. SALES n’ouvre pas l’écran des essais ; si un client veut un essai, transmettez la demande à l’accueil ou à l’académique et notez-la sur le prospect.",
                "Antes de prometer, revise cuatro cosas: ficha del alumno, plazas, horario adecuado y plan activo. SALES no abre la pantalla de pruebas; si el cliente quiere una prueba, derive la solicitud a recepción o académico y anótela en el lead.",
            ),
            [
                L("Tra cứu học viên theo tên, số điện thoại hoặc mã để tránh tạo trùng.", "Search students by name, phone, or code to avoid duplicates.", "按姓名、电话或编号查询学员，避免重复创建。", "ค้นหาผู้เรียนด้วยชื่อ เบอร์โทร หรือรหัสเพื่อหลีกเลี่ยงข้อมูลซ้ำ", "Cari siswa berdasarkan nama, telepon, atau kode untuk menghindari duplikat.", "Cari pelajar mengikut nama, telefon atau kod untuk mengelakkan pendua.", "Recherchez un élève par nom, téléphone ou code pour éviter les doublons.", "Busque alumnos por nombre, teléfono o código para evitar duplicados."),
                L("Mở lớp, lịch và gói học phí để xác nhận còn chỗ, đúng trình độ, không trùng lịch và báo đúng giá.", "Open classes, schedules, and tuition plans to confirm availability, level, no clash, and the correct price.", "打开班级、课表和学费方案，确认名额、级别、不冲突并报对价格。", "เปิดคลาส ตารางเรียน และแพ็กเกจค่าเรียนเพื่อยืนยันที่ว่าง ระดับ ไม่ชนตาราง และราคาถูกต้อง", "Buka kelas, jadwal, dan paket biaya untuk memastikan ketersediaan, level, tidak bentrok, dan harga tepat.", "Buka kelas, jadual dan pelan yuran untuk memastikan kekosongan, tahap, tiada pertembungan dan harga betul.", "Ouvrez classes, horaires et forfaits pour vérifier places, niveau, absence de conflit et tarif correct.", "Abra clases, horarios y planes para confirmar plazas, nivel, ausencia de conflictos y precio correcto."),
                L("Khi phụ huynh đồng ý, tạo đăng ký đúng gói và ghi chú kết quả học thử do lễ tân/học vụ chuyển lại.", "When the parent agrees, create a registration with the right plan and note the trial outcome handed back by reception or academic staff.", "家长同意时按正确方案创建报名，并记录前台/教务转回的试听结果。", "เมื่อผู้ปกครองตกลง ให้สร้างการลงทะเบียนด้วยแพ็กเกจที่ถูกและบันทึกผลทดลองเรียนที่เคาน์เตอร์/ฝ่ายวิชาการส่งกลับ", "Saat orang tua setuju, buat pendaftaran dengan paket tepat dan catat hasil kelas percobaan dari resepsionis/akademik.", "Apabila ibu bapa bersetuju, cipta pendaftaran dengan pelan betul dan catat hasil kelas percubaan daripada kaunter/akademik.", "Quand le parent accepte, créez l’inscription au bon forfait et notez le résultat d’essai transmis par l’accueil ou l’académique.", "Cuando el padre acepte, cree la inscripción con el plan correcto y anote el resultado de la prueba remitido por recepción o académico."),
            ],
            [
                L("Đừng tự hứa lịch học thử hoặc mở màn /admin/trials; việc đó thuộc lễ tân/học vụ.", "Do not promise a trial slot or open /admin/trials; that belongs to reception or academic staff.", "不要自行承诺试听时间或打开 /admin/trials；这属于前台/教务。", "อย่าสัญญาคิวทดลองเรียนหรือเปิด /admin/trials งานนั้นเป็นของเคาน์เตอร์/ฝ่ายวิชาการ", "Jangan menjanjikan jadwal percobaan atau membuka /admin/trials; itu tugas resepsionis/akademik.", "Jangan janjikan slot percubaan atau membuka /admin/trials; itu tugas kaunter/akademik.", "Ne promettez pas de créneau d’essai et n’ouvrez pas /admin/trials ; cela relève de l’accueil ou de l’académique.", "No prometa una prueba ni abra /admin/trials; corresponde a recepción o académico."),
                L("Đừng báo giá theo bảng cũ, tự tính giảm giá hoặc xác nhận đã thu tiền.", "Do not quote from an old price list, invent a discount, or confirm payment.", "不要按旧价目表报价、自行计算折扣或确认收款。", "อย่าเสนอราคาจากตารางเก่า คิดส่วนลดเอง หรือยืนยันการรับเงิน", "Jangan mengutip daftar lama, mengarang diskon, atau mengonfirmasi pembayaran.", "Jangan sebut harga senarai lama, mencipta diskaun atau mengesahkan bayaran.", "Ne citez pas un ancien tarif, n’inventez pas de remise et ne validez pas un paiement.", "No cotice con listas antiguas, invente descuentos ni confirme pagos."),
            ],
            { durationSec: 330 },
        )],
    ),

    "sales-payslip-and-boundaries": chapter(
        "sales-payslip-and-boundaries",
        L(
            "Phiếu lương và giới hạn quyền SALES",
            "Payslip and SALES boundaries",
            "工资单与 SALES 权限边界",
            "สลิปเงินเดือนและขอบเขตสิทธิ์ SALES",
            "Slip gaji dan batas akses SALES",
            "Slip gaji dan had akses SALES",
            "Fiche de paie et limites SALES",
            "Nómina y límites de SALES",
        ),
        [lesson(
            "sales-payslip-and-boundaries",
            L(
                "Đọc phiếu lương cá nhân và biết việc nào phải chuyển người khác",
                "Read your payslip and know which tasks to hand off",
                "查看个人工资单并知道哪些工作要转交",
                "อ่านสลิปเงินเดือนและรู้งานที่ต้องส่งต่อ",
                "Membaca slip gaji dan mengetahui tugas yang harus dialihkan",
                "Membaca slip gaji dan mengetahui tugas yang perlu diserahkan",
                "Lire sa fiche de paie et savoir quoi transmettre",
                "Leer la nómina y saber qué derivar",
            ),
            "/admin/my-payslip",
            L("Mở phiếu lương", "Open payslip", "打开工资单", "เปิดสลิปเงินเดือน", "Buka slip gaji", "Buka slip gaji", "Ouvrir la fiche de paie", "Abrir nómina"),
            L(
                "SALES tập trung vào tư vấn, phễu và đăng ký. Xác nhận tiền, sửa giá, cấu hình MoovPass và thay đổi hồ sơ học viên ngoài phạm vi phải chuyển kế toán, chủ đơn vị hoặc học vụ. Phiếu lương cá nhân chỉ xem và tải cho chính mình.",
                "SALES focuses on consultation, pipeline, and registration. Payment confirmation, price changes, MoovPass configuration, and out-of-scope student edits must go to accounting, the owner, or academic staff. A personal payslip is view-and-download for yourself only.",
                "SALES 专注于咨询、漏斗和报名。收款确认、改价、MoovPass 配置和超范围的学员修改必须转给会计、业主或教务。个人工资单仅限本人查看和下载。",
                "SALES เน้นการให้คำปรึกษาไปป์ไลน์และการลงทะเบียน การยืนยันเงิน แก้ราคา ตั้งค่า MoovPass และแก้ข้อมูลผู้เรียนนอกขอบเขตต้องส่งให้บัญชี เจ้าของ หรือฝ่ายวิชาการ สลิปเงินเดือนส่วนตัวดูและดาวน์โหลดได้เฉพาะตนเอง",
                "SALES berfokus pada konsultasi, pipeline, dan pendaftaran. Konfirmasi pembayaran, perubahan harga, konfigurasi MoovPass, dan edit siswa di luar cakupan harus diserahkan ke akuntansi, pemilik, atau akademik. Slip gaji pribadi hanya untuk dilihat dan diunduh sendiri.",
                "SALES memberi tumpuan pada konsultasi, saluran jualan dan pendaftaran. Pengesahan bayaran, perubahan harga, konfigurasi MoovPass dan suntingan pelajar di luar skop mesti diserahkan kepada akauntan, pemilik atau akademik. Slip gaji peribadi hanya untuk dilihat dan dimuat turun sendiri.",
                "SALES se concentre sur le conseil, le pipeline et l’inscription. Validation de paiement, prix, configuration MoovPass et modifications hors périmètre vont à la comptabilité, au propriétaire ou à l’académique. La fiche de paie est personnelle.",
                "SALES se centra en asesoría, embudo e inscripción. Confirmación de pagos, precios, configuración de MoovPass y ediciones fuera de alcance van a contabilidad, propietario o académico. La nómina es personal.",
            ),
            [
                L("Mở phiếu lương, kiểm kỳ lương, số buổi và các khoản khấu trừ trước khi tải.", "Open the payslip, check the pay period, sessions, and deductions before downloading.", "打开工资单，先核对工资周期、课时和扣款再下载。", "เปิดสลิป ตรวจรอบเงินเดือน จำนวนคาบ และรายการหักก่อนดาวน์โหลด", "Buka slip gaji, periksa periode, sesi, dan potongan sebelum mengunduh.", "Buka slip gaji, semak tempoh, sesi dan potongan sebelum muat turun.", "Ouvrez la fiche, vérifiez la période, les séances et les retenues avant de télécharger.", "Abra la nómina, revise periodo, sesiones y deducciones antes de descargar."),
                L("Khi khách hỏi về công nợ hoặc hoá đơn, chuyển kế toán thay vì tự giải thích số liệu.", "When a guest asks about debt or invoices, hand off to accounting instead of interpreting figures yourself.", "客户问欠款或发票时转给会计，不要自行解释数字。", "เมื่อลูกค้าถามเรื่องหนี้หรือใบแจ้งหนี้ ให้ส่งต่อบัญชีแทนการอธิบายตัวเลขเอง", "Saat pelanggan bertanya tentang utang atau faktur, alihkan ke akuntansi alih-alih menjelaskan angka sendiri.", "Apabila tetamu bertanya tentang hutang atau invois, serahkan kepada akauntan daripada menjelaskan angka sendiri.", "Si un client demande des comptes ou factures, transmettez à la comptabilité.", "Si el cliente pregunta por deudas o facturas, derive a contabilidad."),
                L("Đổi mật khẩu định kỳ và không dùng chung tài khoản để giữ đúng dấu vết thao tác.", "Change your password periodically and never share an account so the audit trail stays accurate.", "定期改密码，不要共用账号，以保持操作记录准确。", "เปลี่ยนรหัสผ่านเป็นระยะและอย่าใช้บัญชีร่วมเพื่อให้บันทึกถูกต้อง", "Ganti kata sandi secara berkala dan jangan berbagi akun agar jejak audit akurat.", "Tukar kata laluan secara berkala dan jangan kongsi akaun supaya jejak audit tepat.", "Changez régulièrement votre mot de passe et ne partagez pas de compte.", "Cambie la contraseña y no comparta cuentas para mantener la auditoría."),
            ],
            [
                L("Đừng dùng tài khoản SALES để xem lương hoặc dữ liệu tài chính của người khác.", "Do not use a SALES account to view another person’s payslip or financial data.", "不要用 SALES 账号查看他人工资或财务数据。", "อย่าใช้บัญชี SALES ดูสลิปหรือข้อมูลการเงินของผู้อื่น", "Jangan pakai akun SALES untuk melihat slip atau data keuangan orang lain.", "Jangan guna akaun SALES untuk melihat slip atau data kewangan orang lain.", "N’utilisez pas un compte SALES pour voir la paie ou les finances d’autrui.", "No use una cuenta SALES para ver nóminas o finanzas ajenas."),
                L("Đừng hứa hoàn tiền hoặc chuyển lớp khi chưa có xác nhận của người có quyền.", "Do not promise a refund or class transfer without an authorized approval.", "未获授权批准前不要承诺退款或转班。", "อย่าสัญญาคืนเงินหรือย้ายคลาสก่อนได้รับการอนุมัติ", "Jangan menjanjikan refund atau pindah kelas tanpa persetujuan berwenang.", "Jangan janjikan bayaran balik atau pindah kelas tanpa kelulusan.", "Ne promettez pas de remboursement ou de transfert sans validation.", "No prometa reembolsos o cambios de clase sin aprobación."),
            ],
            { durationSec: 270 },
        )],
    ),
};

// ───────────────────────────── ACCOUNTANT ─────────────────────────────

export const accountantChapters = {
    "accountant-revenue-settlements": chapter(
        "accountant-revenue-settlements",
        L(
            "Doanh thu và đối soát nội bộ",
            "Revenue and internal settlements",
            "营收与内部结算",
            "รายได้และการกระทบยอดภายใน",
            "Pendapatan dan penyelesaian internal",
            "Hasil dan penyelesaian dalaman",
            "Revenus et règlements internes",
            "Ingresos y liquidaciones internas",
        ),
        [lesson(
            "accountant-revenue-settlements",
            L(
                "Đọc doanh thu, tiền giữ hộ và công nợ nội bộ",
                "Read revenue, held funds, and internal balances",
                "读取营收、代管资金与内部往来",
                "อ่านรายได้ เงินที่ถือไว้ และยอดภายใน",
                "Membaca pendapatan, dana ditahan, dan saldo internal",
                "Membaca hasil, dana dipegang dan baki dalaman",
                "Lire revenus, fonds détenus et soldes internes",
                "Leer ingresos, fondos retenidos y saldos internos",
            ),
            "/admin/revenue",
            L("Mở doanh thu", "Open revenue", "打开营收", "เปิดรายได้", "Buka pendapatan", "Buka hasil", "Ouvrir les revenus", "Abrir ingresos"),
            L(
                "Doanh thu và đối soát là hai góc nhìn của cùng dòng tiền. Doanh thu cho biết đã phát sinh bao nhiêu; đối soát cho biết tiền đang nằm ở đâu, ai giữ hộ và còn nợ nội bộ bao nhiêu. Kế toán gắn chi nhánh chỉ thấy phạm vi chi nhánh; gắn root thấy cả chuỗi hoặc tổ hợp.",
                "Revenue and settlements are two views of the same cash. Revenue shows what was earned; settlements show where the money sits, who holds it, and how much internal balance remains. A branch accountant sees only that branch; a root accountant sees the whole chain or complex.",
                "营收和结算是同一笔资金的两个视角。营收显示已经产生多少；结算显示钱在哪里、谁代管、内部还欠多少。分支会计只看分支，根级会计看整个连锁或综合体。",
                "รายได้และการกระทบยอดเป็นสองมุมของเงินเดียวกัน รายได้บอกว่าเกิดเท่าไร การกระทบยอดบอกว่าเงินอยู่ที่ใด ใครถือ และมียอดภายในค้างเท่าไร นักบัญชีสาขาเห็นเฉพาะสาขา นักบัญชี root เห็นทั้งเครือข่ายหรือคอมเพล็กซ์",
                "Pendapatan dan penyelesaian adalah dua sudut pandang arus kas yang sama. Pendapatan menunjukkan yang dihasilkan; penyelesaian menunjukkan lokasi dana, pihak yang menahan, dan sisa saldo internal. Akuntan cabang hanya melihat cabangnya; akuntan root melihat seluruh rantai atau kompleks.",
                "Hasil dan penyelesaian ialah dua sudut pandang aliran tunai yang sama. Hasil menunjukkan yang dijana; penyelesaian menunjukkan lokasi dana, pihak yang memegang dan baki dalaman. Akauntan cawangan hanya melihat cawangannya; akauntan root melihat seluruh rantaian atau kompleks.",
                "Revenus et règlements sont deux vues du même flux. Les revenus montrent ce qui est gagné ; les règlements montrent où se trouve l’argent, qui le détient et le solde interne. Un comptable d’unité voit son unité ; un comptable racine voit tout.",
                "Ingresos y liquidaciones son dos vistas del mismo flujo. Ingresos muestra lo generado; liquidaciones muestra dónde está el dinero, quién lo retiene y el saldo interno. Un contador de sucursal ve su sucursal; uno raíz ve todo.",
            ),
            [
                L("Chọn đúng phạm vi và đúng loại tiền trước khi đối chiếu; không cộng nhiều loại tiền làm một.", "Choose the right scope and currency before reconciling; never add different currencies together.", "对账前选对范围和币种，绝不要混加不同币种。", "เลือกขอบเขตและสกุลเงินให้ถูกก่อนกระทบยอด ห้ามรวมต่างสกุล", "Pilih cakupan dan mata uang yang benar sebelum rekonsiliasi; jangan menjumlahkan mata uang berbeda.", "Pilih skop dan mata wang betul sebelum rekonsiliasi; jangan jumlah mata wang berbeza.", "Choisissez le périmètre et la devise avant le rapprochement ; n’additionnez pas les devises.", "Elija ámbito y moneda antes de conciliar; no sume monedas distintas."),
                L("Đối chiếu tiền giữ hộ, hoa hồng và số phải thu nội bộ theo từng kỳ rồi mới chốt.", "Reconcile held funds, commission, and internal receivables per period before closing.", "按周期核对代管资金、佣金和内部应收后再结账。", "กระทบยอดเงินถือไว้ ค่าคอมมิชชัน และลูกหนี้ภายในรายงวดก่อนปิด", "Rekonsiliasi dana ditahan, komisi, dan piutang internal per periode sebelum menutup.", "Rekonsiliasi dana dipegang, komisen dan belum terima dalaman setiap tempoh sebelum tutup.", "Rapprochez fonds détenus, commissions et créances internes par période avant clôture.", "Concilie fondos, comisiones y cuentas internas por periodo antes de cerrar."),
                L("Khi lệch, truy nguyên theo giao dịch gốc thay vì sửa số tổng.", "When figures differ, trace the original transaction instead of editing the total.", "数字不一致时追到原始交易，不要改总数。", "เมื่อตัวเลขต่าง ให้ตามธุรกรรมต้นทางแทนการแก้ยอดรวม", "Saat selisih, lacak transaksi asal alih-alih mengubah total.", "Apabila beza, jejak transaksi asal daripada mengubah jumlah.", "En cas d’écart, remontez à la transaction d’origine au lieu de corriger le total.", "Si hay diferencias, rastree la transacción original en vez de editar el total."),
            ],
            [
                L("Đừng dùng royalty MoovPark để suy ra công nợ chi nhánh; hai quan hệ khác nhau.", "Do not use MoovPark royalty to infer branch balances; they are different relationships.", "不要用 MoovPark 版税推断分支往来，两者关系不同。", "อย่าใช้ค่าลิขสิทธิ์ MoovPark อนุมานยอดสาขา คนละความสัมพันธ์", "Jangan pakai royalti MoovPark untuk menyimpulkan saldo cabang; hubungannya berbeda.", "Jangan guna royalti MoovPark untuk menyimpulkan baki cawangan; hubungan berbeza.", "N’utilisez pas la redevance MoovPark pour déduire les soldes d’une unité.", "No use regalías para inferir saldos de sucursal; son relaciones distintas."),
                L("Đừng chốt kỳ khi còn giao dịch chưa xác nhận hoặc chưa gắn chi nhánh.", "Do not close a period while transactions remain unconfirmed or unassigned.", "还有未确认或未归属分支的交易时不要结账。", "อย่าปิดงวดขณะยังมีธุรกรรมรอยืนยันหรือไม่ระบุสาขา", "Jangan tutup periode saat transaksi belum dikonfirmasi atau belum ditetapkan cabang.", "Jangan tutup tempoh semasa transaksi belum disahkan atau belum ditetapkan cawangan.", "Ne clôturez pas une période avec des transactions non validées ou non affectées.", "No cierre un periodo con transacciones sin confirmar o sin asignar."),
            ],
            { durationSec: 330 },
        )],
    ),

    "accountant-points-and-permissions": chapter(
        "accountant-points-and-permissions",
        L(
            "Ví điểm và kiểm soát quyền xác nhận tiền",
            "Points wallet and payment-confirmation control",
            "积分钱包与收款确认权限管控",
            "กระเป๋าแต้มและการควบคุมสิทธิ์ยืนยันเงิน",
            "Dompet poin dan kontrol konfirmasi pembayaran",
            "Dompet mata dan kawalan pengesahan bayaran",
            "Portefeuille de points et contrôle des validations",
            "Cartera de puntos y control de validaciones",
        ),
        [lesson(
            "accountant-points-and-permissions",
            L(
                "Đối soát ví điểm và kiểm soát người xác nhận tiền",
                "Reconcile the points wallet and review payment confirmers",
                "核对积分钱包并检查收款确认人",
                "กระทบยอดกระเป๋าแต้มและตรวจผู้ยืนยันเงิน",
                "Rekonsiliasi dompet poin dan tinjau konfirmasi pembayaran",
                "Rekonsiliasi dompet mata dan semak pengesah bayaran",
                "Rapprocher le portefeuille et contrôler les validateurs",
                "Conciliar la cartera y revisar validadores",
            ),
            "/admin/points",
            L("Mở ví điểm", "Open points wallet", "打开积分钱包", "เปิดกระเป๋าแต้ม", "Buka dompet poin", "Buka dompet mata", "Ouvrir le portefeuille", "Abrir cartera"),
            L(
                "Kế toán đối soát ví điểm theo bảng kê và chứng từ, không sửa số dư trực tiếp. Quyền xác nhận chuyển khoản do chủ đơn vị cấu hình tại /admin/payment-permissions; kế toán kiểm danh sách người có quyền và tách nhiệm vụ, không tự mở quyền nếu không được giao. Ví điểm chỉ mở với COMPLEX và CENTER Hyper License.",
                "Accounting reconciles the points wallet from statements and evidence, never by editing balances directly. The owner configures bank-transfer confirmation at /admin/payment-permissions; accounting reviews who holds the right and checks separation of duties, without granting rights it does not own. The points wallet is available to COMPLEX and Hyper CENTER only.",
                "会计按报表和凭证核对积分钱包，不直接改余额。转账确认权限由业主在 /admin/payment-permissions 配置；会计检查持有人和职责分离，无授权不自行开通。积分钱包仅面向 COMPLEX 和 Hyper CENTER。",
                "บัญชีกระทบยอดกระเป๋าแต้มจากรายงานและเอกสาร ไม่แก้ยอดโดยตรง เจ้าของตั้งค่าสิทธิ์ยืนยันการโอนที่ /admin/payment-permissions บัญชีตรวจผู้ถือสิทธิ์และการแยกหน้าที่ ไม่เปิดสิทธิ์เองหากไม่ได้รับมอบหมาย กระเป๋าแต้มเปิดเฉพาะ COMPLEX และ Hyper CENTER",
                "Akuntansi merekonsiliasi dompet poin dari laporan dan bukti, bukan mengubah saldo langsung. Pemilik mengatur konfirmasi transfer di /admin/payment-permissions; akuntansi meninjau siapa yang memegang hak dan pemisahan tugas, tanpa memberikan hak yang bukan wewenangnya. Dompet poin hanya untuk COMPLEX dan Hyper CENTER.",
                "Akauntan merekonsiliasi dompet mata daripada penyata dan bukti, bukan mengubah baki terus. Pemilik menetapkan pengesahan pindahan di /admin/payment-permissions; akauntan menyemak pemegang hak dan pemisahan tugas, tanpa memberi hak yang bukan bidangnya. Dompet mata hanya untuk COMPLEX dan Hyper CENTER.",
                "La comptabilité rapproche le portefeuille à partir des relevés, sans modifier les soldes. Le propriétaire configure la validation des virements sur /admin/payment-permissions ; la comptabilité contrôle les détenteurs et la séparation des tâches, sans accorder de droits hors de son périmètre. Le portefeuille est réservé à COMPLEX et Hyper CENTER.",
                "Contabilidad concilia la cartera con extractos y justificantes, sin editar saldos. El propietario configura la validación de transferencias en /admin/payment-permissions; contabilidad revisa quién tiene el permiso y la separación de funciones, sin conceder permisos que no le corresponden. La cartera es solo para COMPLEX y Hyper CENTER.",
            ),
            [
                L("Đối chiếu tổng phát hành, tổng sử dụng và tổng điều chỉnh theo kỳ.", "Reconcile total issued, total redeemed, and total adjustments per period.", "按周期核对发行总量、使用总量和调整总量。", "กระทบยอดยอดออกทั้งหมด ยอดใช้ และการปรับปรุงรายงวด", "Rekonsiliasi total terbit, total terpakai, dan total penyesuaian per periode.", "Rekonsiliasi jumlah dikeluarkan, digunakan dan pelarasan setiap tempoh.", "Rapprochez les points émis, utilisés et ajustés par période.", "Concilie puntos emitidos, canjeados y ajustados por periodo."),
                L("Kiểm danh sách người xác nhận với chủ đơn vị; gỡ quyền ngay khi họ đổi vai trò.", "Review the confirmer list with the owner; revoke access immediately when a role changes.", "与业主核对确认人名单；角色变更时立即撤销权限。", "ตรวจรายชื่อผู้ยืนยันกับเจ้าของ และถอดสิทธิ์ทันทีเมื่อเปลี่ยนบทบาท", "Tinjau daftar konfirmasi bersama pemilik; cabut akses segera saat peran berubah.", "Semak senarai pengesah bersama pemilik; tarik akses segera apabila peranan berubah.", "Revoyez la liste des validateurs avec le propriétaire ; retirez l’accès dès un changement de rôle.", "Revise la lista de validadores con el propietario; retire el acceso al cambiar el rol."),
                L("Khi có chênh lệch, lập chứng từ điều chỉnh có lý do thay vì sửa tay.", "For any discrepancy, create a documented adjustment instead of editing manually.", "出现差异时创建有理由的调整凭证，不要手工改。", "เมื่อมียอดต่าง ให้สร้างเอกสารปรับปรุงพร้อมเหตุผลแทนการแก้มือ", "Saat ada selisih, buat penyesuaian berdokumen alih-alih mengedit manual.", "Apabila ada beza, cipta pelarasan berdokumen daripada mengedit manual.", "En cas d’écart, créez un ajustement documenté au lieu de corriger à la main.", "Si hay diferencias, cree un ajuste documentado en vez de editar a mano."),
            ],
            [
                L("Đừng dùng ví điểm để trả lương hoặc cấn trừ học phí.", "Do not use the points wallet for payroll or tuition offset.", "不要用积分钱包发工资或抵扣学费。", "อย่าใช้กระเป๋าแต้มจ่ายเงินเดือนหรือหักค่าเรียน", "Jangan pakai dompet poin untuk gaji atau potong biaya.", "Jangan guna dompet mata untuk gaji atau potongan yuran.", "N’utilisez pas le portefeuille pour la paie ou les frais.", "No use la cartera para nómina o matrícula."),
                L("Đừng tự cấp quyền xác nhận tiền hoặc để một người vừa tạo vừa xác nhận cùng giao dịch.", "Do not grant payment-confirmation rights yourself or let one person create and confirm the same transaction.", "不要自行授予收款确认权限，也不要让同一人创建并确认同一交易。", "อย่ามอบสิทธิ์ยืนยันเงินเองหรือให้คนเดียวสร้างและยืนยันธุรกรรมเดียวกัน", "Jangan memberikan hak konfirmasi sendiri atau membiarkan satu orang membuat dan mengonfirmasi transaksi yang sama.", "Jangan beri hak pengesahan sendiri atau biarkan satu orang mencipta dan mengesahkan transaksi sama.", "N’accordez pas vous-même les droits de validation et ne laissez pas une personne créer et valider la même transaction.", "No conceda permisos de validación ni deje que una persona cree y valide la misma transacción."),
            ],
            { durationSec: 300, accessPolicy: "HYPER_ROOT" },
        )],
        { accessPolicy: "HYPER_ROOT" },
    ),
};
