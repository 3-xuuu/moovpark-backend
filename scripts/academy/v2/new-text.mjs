/**
 * Nguồn 8 ngôn ngữ cho các chương mới của Academy v2.
 *
 * Chỉ viết phần CHÊNH LỆCH so với nội dung cũ: chương mới, chương đổi cấu trúc.
 * Nội dung cũ được tái sử dụng nguyên văn từ content/<role>.mjs + catalog dịch cũ,
 * nên video đã quay cho bài cũ vẫn dùng lại được nếu UI không đổi.
 */
export const L = (vi, en, zh, th, id, ms, fr, es) => ({ vi, en, zh, th, id, ms, fr, es });

const HEAD = {
    procedure: L("Quy trình thao tác", "Procedure", "操作步骤", "ขั้นตอนการใช้งาน", "Alur kerja", "Langkah kerja", "Procédure", "Procedimiento"),
    avoid: L("Lỗi cần tránh", "Avoid", "常见错误", "ข้อผิดพลาดที่ควรหลีกเลี่ยง", "Kesalahan umum", "Kesilapan biasa", "Erreurs à éviter", "Errores a evitar"),
};

const body = (lang, intro, steps, avoid) => [
    intro[lang],
    "",
    `### ${HEAD.procedure[lang]}`,
    ...steps.map((line) => `- ${line[lang]}`),
    "",
    `### ${HEAD.avoid[lang]}`,
    ...avoid.map((line) => `- ${line[lang]}`),
].join("\n");

export const lesson = (slug, title, practicePath, practiceLabel, intro, steps, avoid, opts = {}) => ({
    slug,
    title,
    lessonType: "VIDEO",
    content: Object.fromEntries(["vi", "en", "zh", "th", "id", "ms", "fr", "es"].map((lang) => [
        lang,
        `## ${title[lang]}\n\n${body(lang, intro, steps, avoid)}`,
    ])),
    practicePath,
    practiceLabel,
    durationSec: opts.durationSec ?? 300,
    accessPolicy: opts.accessPolicy ?? "INHERIT_COURSE",
    ...(opts.requiredCapabilities ? { requiredCapabilities: opts.requiredCapabilities } : {}),
});

export const chapter = (slug, title, lessons, opts = {}) => ({
    slug,
    title,
    accessPolicy: opts.accessPolicy ?? "INHERIT_COURSE",
    ...(opts.identityLessonSlug ? { identityLessonSlug: opts.identityLessonSlug } : {}),
    lessons,
    ...(opts.quiz ? { quiz: opts.quiz } : {}),
});

// ───────────────────────────── OPERATIONS (CENTER + COMPLEX) ─────────────────────────────

export const operationsChapters = {
    "root-overview-and-early-warning": chapter(
        "root-overview-and-early-warning",
        L(
            "Bảng điều khiển gốc và cảnh báo sớm",
            "Root dashboard and early warning",
            "总控看板与预警",
            "แดชบอร์ดระดับรากและสัญญาณเตือน",
            "Dasbor root dan peringatan dini",
            "Papan pemuka root dan amaran awal",
            "Tableau de bord racine et alertes",
            "Panel raíz y alertas tempranas",
        ),
        [lesson(
            "root-overview-and-early-warning",
            L(
                "Đọc dashboard gốc, ma trận đơn vị và cảnh báo sớm",
                "Read the root dashboard, unit matrix, and early warnings",
                "读懂总控看板、单位矩阵与预警",
                "อ่านแดชบอร์ด root เมทริกซ์หน่วยและสัญญาณเตือน",
                "Membaca dasbor root, matriks unit, dan peringatan dini",
                "Membaca papan pemuka root, matriks unit dan amaran awal",
                "Lire le tableau de bord racine, la matrice des unités et les alertes",
                "Leer el panel raíz, la matriz de unidades y las alertas",
            ),
            "/admin",
            L("Mở dashboard", "Open dashboard", "打开看板", "เปิดแดชบอร์ด", "Buka dasbor", "Buka papan pemuka", "Ouvrir le tableau de bord", "Abrir panel"),
            L(
                "Dashboard gốc trả số theo phạm vi đang chọn ở header. Chọn Tất cả để xem gộp toàn chuỗi hoặc toàn tổ hợp; chọn một chi nhánh/khu để xem riêng đơn vị đó.",
                "The root dashboard follows the scope selected in the header. Choose All for the whole chain or complex; choose one branch or zone for a single unit.",
                "总控看板按页眉选择的范围内统计。选择“全部”查看整个连锁或综合体，选择单个分支/区域只看该单位。",
                "แดชบอร์ด root ใช้ขอบเขตที่เลือกในส่วนหัว เลือกทั้งหมดเพื่อดูทั้งเครือข่ายหรือคอมเพล็กซ์ เลือกสาขา/โซนเพื่อดูเฉพาะหน่วยนั้น",
                "Dasbor root mengikuti cakupan yang dipilih di header. Pilih Semua untuk seluruh rantai atau kompleks; pilih cabang/area untuk satu unit.",
                "Papan pemuka root mengikut skop yang dipilih pada header. Pilih Semua untuk seluruh rantaian atau kompleks; pilih cawangan/zon untuk satu unit.",
                "Le tableau de bord racine suit le périmètre choisi dans l’en-tête. Choisissez Tout pour l’ensemble de la chaîne ou du complexe, ou une unité précise.",
                "El panel raíz sigue el ámbito elegido en la cabecera. Elija Todo para toda la cadena o complejo, o una sucursal/zona concreta.",
            ),
            [
                L("Mở Ma trận đơn vị tại /admin/overview để so sánh doanh thu, học viên, lớp và tỷ lệ lấp đầy.", "Open the unit matrix at /admin/overview to compare revenue, students, classes, and fill rate.", "在 /admin/overview 打开单位矩阵，比较营收、学员、班级和满班率。", "เปิดเมทริกซ์หน่วยที่ /admin/overview เพื่อเปรียบเทียบรายได้ ผู้เรียน คลาส และอัตราการเต็ม", "Buka matriks unit di /admin/overview untuk membandingkan pendapatan, siswa, kelas, dan tingkat keterisian.", "Buka matriks unit di /admin/overview untuk membandingkan hasil, pelajar, kelas dan kadar penuh.", "Ouvrez la matrice des unités sur /admin/overview pour comparer revenus, élèves, classes et taux de remplissage.", "Abra la matriz de unidades en /admin/overview para comparar ingresos, alumnos, clases y ocupación."),
                L("Đọc Rủi ro nghỉ học, Mức hài lòng và Tái ghi danh mỗi tuần, rồi giao việc cho đúng chi nhánh hoặc học vụ.", "Review churn risks, satisfaction, and renewals weekly, then assign follow-up to the right branch or academic team.", "每周查看流失风险、满意度和续报，再把跟进任务分给正确的分支或教务。", "ตรวจความเสี่ยงเลิกเรียน ความพึงพอใจ และการต่ออายุทุกสัปดาห์ แล้วมอบหมายงานให้สาขาหรือฝ่ายวิชาการที่ถูกต้อง", "Tinjau risiko berhenti, kepuasan, dan perpanjangan setiap minggu, lalu tugaskan tindak lanjut ke cabang atau akademik yang tepat.", "Semak risiko berhenti, kepuasan dan pembaharuan setiap minggu, kemudian tugaskan susulan kepada cawangan atau akademik yang betul.", "Examinez chaque semaine les risques d’abandon, la satisfaction et les renouvellements, puis attribuez le suivi à la bonne équipe.", "Revise cada semana los riesgos de abandono, la satisfacción y las renovaciones, y asigne el seguimiento al equipo correcto."),
                L("Sau bảy ngày, quay lại cùng phạm vi để đo thay đổi thay vì chỉ nhìn con số tuyệt đối.", "Return after seven days with the same scope to measure change, not just absolute numbers.", "七天后用同一范围回看变化，而不只看绝对数字。", "กลับมาหลังเจ็ดวันด้วยขอบเขตเดิมเพื่อวัดการเปลี่ยนแปลง ไม่ใช่แค่ตัวเลขสัมบูรณ์", "Kembali setelah tujuh hari dengan cakupan yang sama untuk mengukur perubahan, bukan hanya angka absolut.", "Kembali selepas tujuh hari dengan skop yang sama untuk mengukur perubahan, bukan hanya angka mutlak.", "Revenez après sept jours avec le même périmètre pour mesurer l’évolution, pas seulement le chiffre absolu.", "Vuelva a los siete días con el mismo ámbito para medir el cambio, no solo el dato absoluto."),
            ],
            [
                L("Đừng so sánh số của hai phạm vi khác nhau.", "Do not compare numbers captured under different scopes.", "不要比较不同范围下的数字。", "อย่าเปรียบเทียบตัวเลขจากคนละขอบเขต", "Jangan membandingkan angka dari cakupan berbeda.", "Jangan bandingkan nombor daripada skop berbeza.", "Ne comparez pas des chiffres issus de périmètres différents.", "No compare cifras de ámbitos distintos."),
                L("Đừng coi cảnh báo là kết luận: luôn mở hồ sơ để kiểm nguyên nhân.", "Do not treat a warning as a verdict: open the record and verify the cause.", "不要把预警当结论：打开档案核实原因。", "อย่าถือสัญญาณเตือนเป็นข้อสรุป เปิดโปรไฟล์เพื่อตรวจสาเหตุ", "Jangan anggap peringatan sebagai kesimpulan: buka catatan dan periksa penyebabnya.", "Jangan anggap amaran sebagai keputusan: buka rekod dan sahkan puncanya.", "Ne prenez pas une alerte pour un verdict : ouvrez le dossier et vérifiez la cause.", "No tome una alerta como veredicto: abra el registro y verifique la causa."),
            ],
            { durationSec: 330 },
        )],
        { accessPolicy: "ROOT_COMMON" },
    ),

    "root-academic-operations": chapter(
        "root-academic-operations",
        L(
            "Vận hành lớp ở cấp gốc",
            "Class operations at root level",
            "根级班级运营",
            "การดำเนินคลาสระดับราก",
            "Operasional kelas di tingkat root",
            "Operasi kelas di peringkat root",
            "Opérations de classe au niveau racine",
            "Operaciones de clase a nivel raíz",
        ),
        [lesson(
            "root-academic-operations",
            L(
                "Lớp, lịch, ngày nghỉ, ghi danh và pool giáo viên",
                "Classes, schedules, holidays, registrations, and the teacher pool",
                "班级、课表、假期、报名与教师池",
                "คลาส ตารางเรียน วันหยุด การลงทะเบียน และพูลครู",
                "Kelas, jadwal, hari libur, pendaftaran, dan pool guru",
                "Kelas, jadual, cuti, pendaftaran dan pool guru",
                "Classes, horaires, congés, inscriptions et pool enseignants",
                "Clases, horarios, festivos, inscripciones y pool de profesores",
            ),
            "/admin/classes",
            L("Mở lớp học", "Open classes", "打开班级", "เปิดคลาส", "Buka kelas", "Buka kelas", "Ouvrir les classes", "Abrir clases"),
            L(
                "Trụ sở chọn chi nhánh hoặc khu ở header rồi mới thao tác lớp. Giáo viên thuộc pool của đơn vị gốc và được quản lý ở /admin/teachers; việc gán giáo viên vào chi nhánh, lớp hoặc lịch do học vụ hoặc chi nhánh đảm nhận.",
                "Choose a branch or zone in the header before working on classes. Teachers belong to the root pool and are managed at /admin/teachers; assigning them to a branch, class, or schedule belongs to academic staff or the branch.",
                "先在页眉选择分支或区域，再操作班级。教师属于根级人才池，在 /admin/teachers 管理；把教师分配到分支、班级或课表由教务或分支负责。",
                "เลือกสาขาหรือโซนในส่วนหัวก่อนจัดการคลาส ครูอยู่ในพูลของ root และจัดการที่ /admin/teachers การมอบหมายครูให้สาขา คลาส หรือตารางเรียนเป็นของฝ่ายวิชาการหรือสาขา",
                "Pilih cabang atau area di header sebelum mengelola kelas. Guru berada di pool root dan dikelola di /admin/teachers; penugasan ke cabang, kelas, atau jadwal adalah tugas akademik atau cabang.",
                "Pilih cawangan atau zon pada header sebelum mengurus kelas. Guru berada dalam pool root dan diurus di /admin/teachers; penugasan ke cawangan, kelas atau jadual ialah tugas akademik atau cawangan.",
                "Choisissez une succursale ou une zone dans l’en-tête avant de gérer les classes. Les enseignants appartiennent au pool racine et se gèrent sur /admin/teachers ; leur affectation relève de l’académique ou de l’unité.",
                "Elija una sucursal o zona en la cabecera antes de gestionar clases. Los profesores pertenecen al pool raíz y se gestionan en /admin/teachers; su asignación corresponde a académico o a la unidad.",
            ),
            [
                L("Quản lý hồ sơ và trạng thái giáo viên trong pool ở /admin/teachers.", "Manage teacher profiles and status in the pool at /admin/teachers.", "在 /admin/teachers 管理教师档案和状态。", "จัดการโปรไฟล์และสถานะครูในพูลที่ /admin/teachers", "Kelola profil dan status guru di pool pada /admin/teachers.", "Urus profil dan status guru dalam pool di /admin/teachers.", "Gérez les profils et statuts des enseignants sur /admin/teachers.", "Gestione perfiles y estados en /admin/teachers."),
                L("Tạo lớp, xếp lịch, khai ngày nghỉ và xử lý buổi rơi vào ngày nghỉ trước khi điểm danh.", "Create classes, schedule sessions, declare holidays, and resolve sessions that fall on holidays before attendance.", "创建班级、排课、登记假期，并在点名之前处理撞假期的课次。", "สร้างคลาส จัดตาราง ประกาศวันหยุด และจัดการคาบที่ตรงวันหยุดก่อนเช็คชื่อ", "Buat kelas, susun jadwal, tetapkan hari libur, dan selesaikan sesi yang jatuh pada hari libur sebelum absensi.", "Cipta kelas, susun jadual, tetapkan cuti dan selesaikan sesi yang jatuh pada hari cuti sebelum kehadiran.", "Créez les classes, planifiez les séances, déclarez les congés et traitez les séances concernées avant l’appel.", "Cree clases, programe sesiones, declare festivos y resuelva las sesiones afectadas antes de la asistencia."),
                L("Duyệt đăng ký, chọn gói học phí và kiểm lớp học thử trước khi chuyển thành học viên chính thức.", "Approve registrations, choose a tuition plan, and review trial classes before converting to full students.", "审批报名、选择学费方案，并在转为正式学员前检查试听课。", "อนุมัติการลงทะเบียน เลือกแพ็กเกจค่าเรียน และตรวจคลาสทดลองก่อนเปลี่ยนเป็นผู้เรียนเต็มตัว", "Setujui pendaftaran, pilih paket biaya, dan tinjau kelas percobaan sebelum menjadi siswa penuh.", "Luluskan pendaftaran, pilih pelan yuran dan semak kelas percubaan sebelum menjadi pelajar penuh.", "Validez les inscriptions, choisissez un forfait et vérifiez les cours d’essai avant de convertir en élève.", "Apruebe inscripciones, elija un plan de matrícula y revise las clases de prueba antes de convertir en alumno."),
            ],
            [
                L("Đừng mở màn /admin/teacher-assignments bằng tài khoản root; màn đó thuộc học vụ/chi nhánh.", "Do not open /admin/teacher-assignments with a root account; that screen belongs to academic staff or the branch.", "不要用根级账号打开 /admin/teacher-assignments；该页面属于教务/分支。", "อย่าเปิด /admin/teacher-assignments ด้วยบัญชี root หน้านั้นเป็นของฝ่ายวิชาการ/สาขา", "Jangan membuka /admin/teacher-assignments dengan akun root; layar itu milik akademik atau cabang.", "Jangan buka /admin/teacher-assignments dengan akaun root; skrin itu milik akademik atau cawangan.", "N’ouvrez pas /admin/teacher-assignments avec un compte racine ; cet écran relève de l’académique ou de l’unité.", "No abra /admin/teacher-assignments con una cuenta raíz; esa pantalla es de académico o la sucursal."),
                L("Đừng xoá giáo viên khỏi pool chỉ vì họ rời một chi nhánh; hãy gỡ khỏi đơn vị đó.", "Do not delete a teacher from the pool because they left one branch; remove them from that unit instead.", "不要因教师离开某个分支就把其从人才池删除，应从该单位移除。", "อย่าลบครูออกจากพูลเพียงเพราะออกจากสาขาหนึ่ง ให้ถอดออกจากหน่วยนั้น", "Jangan hapus guru dari pool hanya karena keluar dari satu cabang; lepaskan dari unit itu.", "Jangan hapus guru daripada pool hanya kerana keluar dari satu cawangan; lepaskan daripada unit itu.", "Ne supprimez pas un enseignant du pool parce qu’il quitte une unité : retirez-le de cette unité.", "No elimine un profesor del pool porque deja una sucursal; retírelo de esa unidad."),
            ],
            { durationSec: 360 },
        )],
        { accessPolicy: "ROOT_COMMON" },
    ),

    "root-revenue-settlements-permissions": chapter(
        "root-revenue-settlements-permissions",
        L(
            "Doanh thu, đối soát và quyền xác nhận tiền",
            "Revenue, settlements, and payment permissions",
            "营收、内部结算与收款权限",
            "รายได้ การกระทบยอด และสิทธิ์ยืนยันเงิน",
            "Pendapatan, penyelesaian, dan izin pembayaran",
            "Hasil, penyelesaian dan kebenaran pembayaran",
            "Revenus, règlements et droits de validation",
            "Ingresos, liquidaciones y permisos de pago",
        ),
        [lesson(
            "root-revenue-settlements-permissions",
            L(
                "Đọc doanh thu gộp, đối soát nội bộ và cấu hình người xác nhận",
                "Read consolidated revenue, internal settlements, and configure payment confirmers",
                "读取合并营收、内部结算并配置收款确认人",
                "อ่านรายได้รวม การกระทบยอดภายใน และตั้งค่าผู้ยืนยันการรับเงิน",
                "Membaca pendapatan konsolidasi, penyelesaian internal, dan mengatur konfirmasi pembayaran",
                "Membaca hasil konsolidasi, penyelesaian dalaman dan menetapkan pengesah pembayaran",
                "Lire les revenus consolidés, les règlements internes et configurer les validateurs",
                "Leer ingresos consolidados, liquidaciones internas y configurar validadores",
            ),
            "/admin/settlements",
            L("Mở đối soát", "Open settlements", "打开结算", "เปิดการกระทบยอด", "Buka penyelesaian", "Buka penyelesaian", "Ouvrir les règlements", "Abrir liquidaciones"),
            L(
                "Doanh thu ở /admin/revenue là số tổng hợp theo phạm vi header. Đối soát ở /admin/settlements giải thích tiền đang giữ hộ chi nhánh, hoa hồng nội bộ và royalty với MoovPark. Quyền xác nhận chuyển khoản đặt riêng tại /admin/payment-permissions.",
                "Revenue at /admin/revenue is consolidated for the header scope. Settlements at /admin/settlements explain money held for branches, internal commission, and MoovPark royalty. Bank-transfer confirmation rights live at /admin/payment-permissions.",
                "营收页 /admin/revenue 按页眉范围汇总。结算页 /admin/settlements 说明代分支保管的钱、内部佣金和 MoovPark 版税。转账确认权限在 /admin/payment-permissions 单独设置。",
                "รายได้ที่ /admin/revenue รวมตามขอบเขตในส่วนหัว การกระทบยอดที่ /admin/settlements อธิบายเงินที่ถือแทนสาขา ค่าคอมมิชชันภายใน และค่าลิขสิทธิ์ MoovPark สิทธิ์ยืนยันการโอนอยู่ที่ /admin/payment-permissions",
                "Pendapatan di /admin/revenue dikonsolidasikan sesuai cakupan header. Penyelesaian di /admin/settlements menjelaskan uang yang ditahan untuk cabang, komisi internal, dan royalti MoovPark. Hak konfirmasi transfer ada di /admin/payment-permissions.",
                "Hasil di /admin/revenue dikonsolidasi mengikut skop header. Penyelesaian di /admin/settlements menerangkan wang yang dipegang untuk cawangan, komisen dalaman dan royalti MoovPark. Hak pengesahan pindahan ada di /admin/payment-permissions.",
                "Les revenus sur /admin/revenue sont consolidés selon le périmètre. Les règlements sur /admin/settlements expliquent les fonds détenus pour les unités, les commissions internes et la redevance MoovPark. Les droits de validation sont sur /admin/payment-permissions.",
                "Los ingresos en /admin/revenue se consolidan según el ámbito. Las liquidaciones en /admin/settlements explican el dinero retenido para sucursales, comisiones internas y regalías de MoovPark. Los permisos de validación están en /admin/payment-permissions.",
            ),
            [
                L("Mở doanh thu, chọn đúng chi nhánh và đúng loại tiền trước khi đối chiếu.", "Open revenue, select the right branch and currency before reconciling.", "打开营收，选对分支和币种后再对账。", "เปิดรายได้ เลือกสาขาและสกุลเงินให้ถูกต้องก่อนกระทบยอด", "Buka pendapatan, pilih cabang dan mata uang yang benar sebelum rekonsiliasi.", "Buka hasil, pilih cawangan dan mata wang yang betul sebelum pengiraan semula.", "Ouvrez les revenus, choisissez la bonne unité et la bonne devise avant le rapprochement.", "Abra ingresos, elija la sucursal y moneda correctas antes de conciliar."),
                L("Đối chiếu tiền giữ hộ và hoa hồng ở tab nội bộ; royalty MoovPark chỉ root mới thấy.", "Reconcile held funds and commission in the internal tab; only root sees MoovPark royalty.", "在内部标签核对代管资金和佣金；只有根级可见 MoovPark 版税。", "กระทบยอดเงินที่ถือไว้และค่าคอมมิชชันในแท็บภายใน เฉพาะ root ที่เห็นค่าลิขสิทธิ์ MoovPark", "Rekonsiliasi dana yang ditahan dan komisi di tab internal; hanya root melihat royalti MoovPark.", "Rekonsiliasi dana dipegang dan komisen di tab dalaman; hanya root melihat royalti MoovPark.", "Rapprochez les fonds détenus et les commissions dans l’onglet interne ; seule la racine voit la redevance MoovPark.", "Concilie fondos retenidos y comisiones en la pestaña interna; solo la raíz ve la regalía de MoovPark."),
                L("Chỉ bật quyền xác nhận cho người thật sự kiểm sao kê; kiểm lại sau khi đổi nhân sự.", "Grant confirmation rights only to people who actually check bank statements; review after staff changes.", "只为真正核对银行流水的人开启确认权限，人员变动后要复查。", "ให้สิทธิ์ยืนยันเฉพาะผู้ที่ตรวจ statement จริง และตรวจสอบใหม่เมื่อเปลี่ยนบุคลากร", "Beri hak konfirmasi hanya kepada yang benar-benar memeriksa rekening koran; tinjau ulang setelah pergantian staf.", "Beri hak pengesahan hanya kepada yang benar-benar menyemak penyata bank; semak semula selepas perubahan kakitangan.", "N’accordez le droit de validation qu’aux personnes qui contrôlent réellement les relevés ; revoyez après tout changement.", "Conceda permisos solo a quienes revisan extractos; revíselos tras cambios de personal."),
            ],
            [
                L("Đừng cộng doanh thu của nhiều loại tiền thành một con số duy nhất.", "Do not add revenue in different currencies into one number.", "不要把不同币种的营收加成一个数字。", "อย่ารวมรายได้ต่างสกุลเงินเป็นตัวเลขเดียว", "Jangan menjumlahkan pendapatan berbagai mata uang menjadi satu angka.", "Jangan jumlahkan hasil pelbagai mata wang menjadi satu nombor.", "N’additionnez pas des revenus en devises différentes.", "No sume ingresos de distintas monedas en una sola cifra."),
                L("Đừng dùng quyền xác nhận tiền để sửa giá hoặc tạo giao dịch thay người khác.", "Do not use payment confirmation rights to edit prices or create transactions for others.", "不要用收款确认权限改价或替他人创建交易。", "อย่าใช้สิทธิ์ยืนยันเงินเพื่อแก้ราคาหรือสร้างธุรกรรมแทนผู้อื่น", "Jangan gunakan hak konfirmasi untuk mengubah harga atau membuat transaksi orang lain.", "Jangan guna hak pengesahan untuk mengubah harga atau mencipta transaksi orang lain.", "N’utilisez pas le droit de validation pour modifier les prix ou créer des transactions.", "No use los permisos de validación para cambiar precios o crear transacciones."),
            ],
            { durationSec: 330 },
        )],
        { accessPolicy: "ROOT_COMMON" },
    ),

    "root-points-and-pos": chapter(
        "root-points-and-pos",
        L(
            "Ví điểm và quầy thu điểm",
            "Points wallet and point of sale",
            "积分钱包与积分收银台",
            "กระเป๋าแต้มและจุดขาย",
            "Dompet poin dan POS",
            "Dompet mata dan POS",
            "Portefeuille de points et caisse",
            "Cartera de puntos y punto de venta",
        ),
        [lesson(
            "root-points-and-pos",
            L(
                "Mở ví điểm, quầy POS và xử lý biên lai",
                "Open the points wallet, POS, and handle receipts",
                "打开积分钱包、POS 并处理小票",
                "เปิดกระเป๋าแต้ม POS และจัดการใบเสร็จ",
                "Membuka dompet poin, POS, dan menangani struk",
                "Membuka dompet mata, POS dan mengendalikan resit",
                "Ouvrir le portefeuille, la caisse et gérer les reçus",
                "Abrir la cartera, el POS y gestionar recibos",
            ),
            "/admin/points",
            L("Mở ví điểm", "Open points wallet", "打开积分钱包", "เปิดกระเป๋าแต้ม", "Buka dompet poin", "Buka dompet mata", "Ouvrir le portefeuille", "Abrir cartera"),
            L(
                "Ví điểm mở cho COMPLEX và CENTER gói Hyper License. Đây là ví giá trị nội bộ dùng cho căng tin, đồng phục, sự kiện hoặc quà tặng; không phải ví tiền học phí và không phải MoovPass.",
                "The points wallet is available to COMPLEX and CENTER on Hyper License. It stores internal value for canteen, uniforms, events, or gifts; it is not tuition money and not MoovPass.",
                "积分钱包面向 COMPLEX 和 Hyper License 的 CENTER。它保存校内消费价值，用于食堂、校服、活动或礼品，不是学费钱包，也不是 MoovPass。",
                "กระเป๋าแต้มเปิดสำหรับ COMPLEX และ CENTER แพ็ก Hyper License ใช้เก็บมูลค่าภายในสำหรับโรงอาหาร ชุดนักเรียน กิจกรรม หรือของขวัญ ไม่ใช่เงินค่าเรียนและไม่ใช่ MoovPass",
                "Dompet poin tersedia untuk COMPLEX dan CENTER paket Hyper License. Nilainya untuk kantin, seragam, acara, atau hadiah; bukan uang SPP dan bukan MoovPass.",
                "Dompet mata tersedia untuk COMPLEX dan CENTER pelan Hyper License. Ia menyimpan nilai dalaman untuk kantin, pakaian seragam, acara atau hadiah; bukan yuran dan bukan MoovPass.",
                "Le portefeuille de points est disponible pour COMPLEX et CENTER sous Hyper License. Il sert à la cantine, aux uniformes, aux événements ou aux cadeaux ; ce n’est ni les frais de scolarité ni MoovPass.",
                "La cartera de puntos está disponible para COMPLEX y CENTER con Hyper License. Sirve para cantina, uniformes, eventos o regalos; no es matrícula ni MoovPass.",
            ),
            [
                L("Cấu hình quy tắc nạp/trừ và hạn mức trước khi phát điểm cho khách.", "Configure earn/spend rules and limits before issuing points.", "先配置积分获取/使用规则和限额，再向客户发放。", "ตั้งกฎการได้/ใช้แต้มและวงเงินก่อนออกแต้มให้ลูกค้า", "Atur aturan perolehan/penggunaan dan batas sebelum menerbitkan poin.", "Tetapkan peraturan perolehan/penggunaan dan had sebelum mengeluarkan mata.", "Configurez les règles d’attribution/dépense et les plafonds avant d’émettre des points.", "Configure reglas de obtención/uso y límites antes de emitir puntos."),
                L("Tại POS, quét hoặc nhập thẻ để nhận diện khách, kiểm số dư, trừ điểm và in biên lai.", "At POS, scan or enter the card to identify the customer, check the balance, redeem points, and print a receipt.", "在 POS 扫描或输入卡号识别客户，核对余额、扣分并打印小票。", "ที่ POS สแกนหรือกรอกบัตรเพื่อระบุลูกค้า ตรวจยอด ใช้แต้ม และพิมพ์ใบเสร็จ", "Di POS, pindai atau masukkan kartu untuk mengenali pelanggan, cek saldo, potong poin, dan cetak struk.", "Di POS, imbas atau masukkan kad untuk mengenal pelanggan, semak baki, potong mata dan cetak resit.", "Au POS, scannez ou saisissez la carte, vérifiez le solde, débitez les points et imprimez le reçu.", "En el POS, escanee o introduzca la tarjeta, verifique el saldo, canjee puntos e imprima el recibo."),
                L("Cuối ca, đối chiếu bảng kê POS với tiền mặt và lịch sử giao dịch trước khi bàn giao.", "At shift end, reconcile the POS statement with cash and transaction history before handover.", "班末将 POS 报表与现金和交易历史对账后再交接。", "ตอนสิ้นกะ กระทบยอดรายงาน POS กับเงินสดและประวัติธุรกรรมก่อนส่งมอบ", "Di akhir shift, rekonsiliasi laporan POS dengan uang tunai dan riwayat transaksi sebelum serah terima.", "Pada akhir syif, rekonsiliasi penyata POS dengan tunai dan sejarah transaksi sebelum serah tugas.", "En fin de service, rapprochez l’état POS avec la caisse et l’historique avant la passation.", "Al cerrar turno, concilie el estado del POS con efectivo e historial antes del relevo."),
            ],
            [
                L("Đừng dùng ví điểm để thu học phí hoặc cấn trừ công nợ.", "Do not use the points wallet for tuition or debt offset.", "不要用积分钱包收学费或抵扣欠款。", "อย่าใช้กระเป๋าแต้มรับค่าเรียนหรือหักหนี้", "Jangan pakai dompet poin untuk SPP atau memotong utang.", "Jangan guna dompet mata untuk yuran atau potongan hutang.", "N’utilisez pas le portefeuille pour les frais de scolarité ou les dettes.", "No use la cartera para matrícula o compensar deudas."),
                L("Đừng sửa số dư trực tiếp khi chưa có chứng từ; dùng điều chỉnh có lý do.", "Do not edit a balance without evidence; use a documented adjustment.", "无凭证不要直接改余额，应使用有原因的调整。", "อย่าแก้ยอดโดยไม่มีเอกสาร ให้ใช้การปรับปรุงพร้อมเหตุผล", "Jangan ubah saldo tanpa bukti; gunakan penyesuaian berdokumen.", "Jangan ubah baki tanpa bukti; gunakan pelarasan berdokumen.", "Ne modifiez pas un solde sans justificatif ; utilisez un ajustement documenté.", "No edite un saldo sin justificante; use un ajuste documentado."),
            ],
            { durationSec: 300, accessPolicy: "HYPER_ROOT" },
        )],
        { accessPolicy: "HYPER_ROOT" },
    ),

    "root-events-scan-trials": chapter(
        "root-events-scan-trials",
        L(
            "Sự kiện, quét cổng và lớp học thử",
            "Events, gate scanning, and trial classes",
            "活动、闸机扫码与试听课",
            "กิจกรรม การสแกนประตู และคลาสทดลอง",
            "Acara, pemindaian gerbang, dan kelas percobaan",
            "Acara, pengimbasan pintu dan kelas percubaan",
            "Événements, scan des portiques et cours d’essai",
            "Eventos, escaneo de accesos y clases de prueba",
        ),
        [lesson(
            "root-events-scan-trials",
            L(
                "Vận hành sự kiện, quét cổng và chuyển lớp học thử",
                "Run events, gate scanning, and convert trial classes",
                "运营活动、闸机扫码并转化试听课",
                "ดำเนินกิจกรรม สแกนประตู และแปลงคลาสทดลอง",
                "Menjalankan acara, pemindaian gerbang, dan konversi kelas percobaan",
                "Menjalankan acara, pengimbasan pintu dan penukaran kelas percubaan",
                "Gérer les événements, le scan et convertir les cours d’essai",
                "Gestionar eventos, escaneo y convertir clases de prueba",
            ),
            "/admin/events",
            L("Mở sự kiện", "Open events", "打开活动", "เปิดกิจกรรม", "Buka acara", "Buka acara", "Ouvrir les événements", "Abrir eventos"),
            L(
                "Sự kiện cần website đang bật; khách đăng ký từ trang công khai và đơn đổ về Hộp tin nhắn. Quét cổng chỉ có ở cây COMPLEX. Lớp học thử nằm ở /admin/trials và phải được chuyển thành đăng ký chính thức khi phụ huynh đồng ý.",
                "Events require an active website; guests register from the public page and requests arrive in Inbox. Gate scanning exists only in the COMPLEX tree. Trial classes live at /admin/trials and must be converted to a formal registration when the parent agrees.",
                "活动需要已启用的网站；访客从公开页报名，申请进入收件箱。闸机扫码仅限 COMPLEX 树。试听课在 /admin/trials，家长同意后必须转为正式报名。",
                "กิจกรรมต้องเปิดเว็บไซต์ แขกลงทะเบียนจากหน้าสาธารณะและคำขอเข้าสู่ Inbox การสแกนประตูมีเฉพาะ COMPLEX คลาสทดลองอยู่ที่ /admin/trials และต้องแปลงเป็นการลงทะเบียนจริงเมื่อผู้ปกครองตกลง",
                "Acara memerlukan website aktif; tamu mendaftar dari halaman publik dan permintaan masuk ke Inbox. Pemindaian gerbang hanya ada di pohon COMPLEX. Kelas percobaan ada di /admin/trials dan harus dikonversi menjadi pendaftaran resmi saat orang tua setuju.",
                "Acara memerlukan laman web aktif; tetamu mendaftar dari halaman awam dan permintaan masuk ke Inbox. Pengimbasan pintu hanya ada dalam pokok COMPLEX. Kelas percubaan di /admin/trials dan mesti ditukar kepada pendaftaran rasmi apabila ibu bapa bersetuju.",
                "Les événements nécessitent un site actif ; les invités s’inscrivent depuis la page publique et les demandes arrivent dans Inbox. Le scan des portiques n’existe que dans l’arbre COMPLEX. Les cours d’essai sont sur /admin/trials et doivent être convertis en inscription officielle.",
                "Los eventos requieren web activo; los invitados se inscriben desde la página pública y las solicitudes llegan a Inbox. El escaneo de accesos solo existe en COMPLEX. Las clases de prueba están en /admin/trials y deben convertirse en inscripción formal.",
            ),
            [
                L("Tạo sự kiện, đặt sức chứa và kiểm đơn đăng ký trước ngày diễn ra.", "Create the event, set capacity, and review registrations before the event date.", "创建活动、设置容量，并在活动前检查报名。", "สร้างกิจกรรม กำหนดความจุ และตรวจการลงทะเบียนก่อนวันงาน", "Buat acara, tetapkan kapasitas, dan tinjau pendaftaran sebelum hari acara.", "Cipta acara, tetapkan kapasiti dan semak pendaftaran sebelum hari acara.", "Créez l’événement, fixez la capacité et vérifiez les inscriptions avant la date.", "Cree el evento, fije el aforo y revise las inscripciones antes de la fecha."),
                L("Tại cổng, quét MoovPass và đọc lý do từ chối trước khi cho khách qua.", "At the gate, scan MoovPass and read the rejection reason before admitting a guest.", "在闸机扫描 MoovPass，先读拒绝原因再放行。", "ที่ประตู สแกน MoovPass และอ่านเหตุผลที่ถูกปฏิเสธก่อนให้เข้า", "Di gerbang, pindai MoovPass dan baca alasan penolakan sebelum mengizinkan masuk.", "Di pintu, imbas MoovPass dan baca sebab penolakan sebelum membenarkan masuk.", "Au portique, scannez MoovPass et lisez le motif de refus avant de laisser passer.", "En el acceso, escanee MoovPass y lea el motivo de rechazo antes de permitir el paso."),
                L("Kết thúc học thử, ghi kết quả và tạo đăng ký hoặc đóng lead kèm lý do.", "After a trial, record the result and create a registration or close the lead with a reason.", "试听结束后记录结果，并创建报名或带原因关闭线索。", "หลังทดลองเรียน บันทึกผลและสร้างการลงทะเบียนหรือปิดลีดพร้อมเหตุผล", "Setelah percobaan, catat hasil dan buat pendaftaran atau tutup lead dengan alasan.", "Selepas percubaan, catat hasil dan cipta pendaftaran atau tutup petunjuk dengan sebab.", "Après l’essai, consignez le résultat et créez une inscription ou clôturez le prospect avec un motif.", "Tras la prueba, registre el resultado y cree la inscripción o cierre el lead con motivo."),
            ],
            [
                L("Đừng bán vé sự kiện khi website chưa xuất bản hoặc chưa bật đăng ký.", "Do not sell event tickets while the website is unpublished or registration is off.", "网站未发布或未开启报名时不要卖活动票。", "อย่าขายตั๋วกิจกรรมเมื่อเว็บไซต์ยังไม่เผยแพร่หรือยังไม่เปิดลงทะเบียน", "Jangan jual tiket acara saat website belum terbit atau pendaftaran mati.", "Jangan jual tiket acara semasa laman web belum terbit atau pendaftaran dimatikan.", "Ne vendez pas de billets tant que le site n’est pas publié ou l’inscription désactivée.", "No venda entradas si la web no está publicada o la inscripción está desactivada."),
                L("Đừng cho qua cổng chỉ vì khách nói đã mua; luôn kiểm trạng thái quét.", "Do not admit a guest just because they say they paid; always check the scan status.", "不要仅凭客户说已购买就放行，必须看扫码状态。", "อย่าให้เข้าประตูเพียงเพราะลูกค้าบอกว่าซื้อแล้ว ต้องตรวจสถานะการสแกน", "Jangan izinkan masuk hanya karena pelanggan bilang sudah membeli; selalu cek status pindai.", "Jangan benarkan masuk hanya kerana tetamu kata sudah beli; sentiasa semak status imbasan.", "Ne laissez pas entrer sur simple déclaration ; vérifiez toujours le statut du scan.", "No permita el paso solo porque el invitado dice que pagó; verifique el escaneo."),
            ],
            { durationSec: 330 },
        )],
        { accessPolicy: "ROOT_COMMON" },
    ),

    "root-billing-addons-and-governance": chapter(
        "root-billing-addons-and-governance",
        L(
            "Gói, add-on và quản trị dữ liệu",
            "Plans, add-ons, and data governance",
            "套餐、附加项与数据治理",
            "แพ็กเกจ ส่วนเสริม และธรรมาภิบาลข้อมูล",
            "Paket, add-on, dan tata kelola data",
            "Pelan, add-on dan tadbir urus data",
            "Forfaits, modules et gouvernance des données",
            "Planes, complementos y gobierno de datos",
        ),
        [lesson(
            "root-billing-addons-and-governance",
            L(
                "Mua add-on, đọc hoá đơn gói và kiểm soát dữ liệu",
                "Buy add-ons, read plan invoices, and control data",
                "购买附加项、查看套餐发票并管控数据",
                "ซื้อส่วนเสริม อ่านใบแจ้งแพ็กเกจ และควบคุมข้อมูล",
                "Membeli add-on, membaca tagihan paket, dan mengendalikan data",
                "Membeli add-on, membaca invois pelan dan mengawal data",
                "Acheter des modules, lire les factures et contrôler les données",
                "Comprar complementos, leer facturas y controlar datos",
            ),
            "/admin/subscription",
            L("Mở gói & add-on", "Open plans & add-ons", "打开套餐与附加项", "เปิดแพ็กเกจและส่วนเสริม", "Buka paket & add-on", "Buka pelan & add-on", "Ouvrir les forfaits", "Abrir planes"),
            L(
                "CENTER thường tự mua Website add-on, Talent và AI Suite tại /admin/subscription; CENTER Hyper và COMPLEX được cấp theo hợp đồng nên không thấy mục mua gói. Hoá đơn gói nằm trong cùng màn. MoovPass là tính năng gói riêng, kiểm ở trang MoovPass hoặc PlanLimit; Website add-on không mở MoovPass. Quyền dữ liệu gồm yêu cầu xoá dữ liệu, nhật ký thao tác, cài đặt và cổng duyệt bản dịch.",
                "Standard CENTER buys Website, Talent, and AI Suite add-ons at /admin/subscription; Hyper CENTER and COMPLEX are provisioned by contract, so they do not see plan purchase. Plan invoices are in the same screen. MoovPass is a separate plan feature, checked on the MoovPass page or PlanLimit; the Website add-on does not enable MoovPass. Data controls include deletion requests, audit log, settings, and translation review.",
                "普通 CENTER 在 /admin/subscription 购买 Website、Talent 和 AI Suite 附加项；Hyper CENTER 和 COMPLEX 按合同开通，不显示购买套餐。套餐发票也在同一页。MoovPass 是独立的套餐功能，在 MoovPass 页面或 PlanLimit 检查；Website 附加项不会开通 MoovPass。数据管控包括删除请求、操作日志、设置和翻译审核。",
                "CENTER ปกติซื้อส่วนเสริม Website, Talent และ AI Suite ที่ /admin/subscription ส่วน Hyper CENTER และ COMPLEX เปิดตามสัญญาจึงไม่เห็นการซื้อแพ็กเกจ ใบแจ้งแพ็กเกจอยู่ในหน้าเดียวกัน MoovPass เป็นฟีเจอร์แพ็กเกจแยก ตรวจที่หน้า MoovPass หรือ PlanLimit ส่วนเสริม Website ไม่ได้เปิด MoovPass การควบคุมข้อมูลรวมคำขอลบ บันทึกการใช้งาน การตั้งค่า และการตรวจแปล",
                "CENTER standar membeli add-on Website, Talent, dan AI Suite di /admin/subscription; Hyper CENTER dan COMPLEX disediakan lewat kontrak sehingga tidak melihat pembelian paket. Tagihan paket ada di layar yang sama. MoovPass adalah fitur paket terpisah, dicek di halaman MoovPass atau PlanLimit; add-on Website tidak mengaktifkan MoovPass. Kontrol data mencakup permintaan penghapusan, audit log, pengaturan, dan tinjauan terjemahan.",
                "CENTER biasa membeli add-on Website, Talent dan AI Suite di /admin/subscription; Hyper CENTER dan COMPLEX disediakan melalui kontrak jadi tidak melihat pembelian pelan. Invois pelan ada pada skrin yang sama. MoovPass ialah ciri pakej berasingan, disemak di halaman MoovPass atau PlanLimit; add-on Website tidak membuka MoovPass. Kawalan data merangkumi permintaan pemadaman, log audit, tetapan dan semakan terjemahan.",
                "Un CENTER standard achète les modules Website, Talent et AI Suite sur /admin/subscription ; Hyper CENTER et COMPLEX sont provisionnés par contrat et ne voient pas l’achat. Les factures sont sur le même écran. MoovPass est une fonction de forfait distincte, à vérifier sur la page MoovPass ou PlanLimit ; le module Website n’ouvre pas MoovPass. Les contrôles de données incluent les demandes de suppression, le journal d’audit, les paramètres et la validation des traductions.",
                "Un CENTER estándar compra complementos Website, Talent y AI Suite en /admin/subscription; Hyper CENTER y COMPLEX se aprovisionan por contrato y no ven la compra. Las facturas están en la misma pantalla. MoovPass es una función de plan distinta, se comprueba en la página MoovPass o PlanLimit; el complemento Website no abre MoovPass. Los controles incluyen solicitudes de borrado, auditoría, ajustes y revisión de traducciones.",
            ),
            [
                L("Kiểm entitlement trước khi hứa tính năng: Website mở Tenant Page và các tab công khai của Inbox; Talent mở tuyển dụng và ví Talent; MoovPass là tính năng gói riêng.", "Check entitlement before promising features: Website unlocks Tenant Page and the public Inbox tabs; Talent unlocks recruitment and the Talent wallet; MoovPass is a separate plan feature.", "承诺功能前先查权益：Website 开通租户页面和公开收件箱标签；Talent 开通招聘和 Talent 钱包；MoovPass 是独立套餐功能。", "ตรวจสิทธิ์ก่อนสัญญาฟีเจอร์: Website เปิด Tenant Page และแท็บสาธารณะของ Inbox; Talent เปิดการรับสมัครและกระเป๋า Talent; MoovPass เป็นฟีเจอร์แพ็กเกจแยก", "Periksa entitlement sebelum menjanjikan fitur: Website membuka Tenant Page dan tab Inbox publik; Talent membuka rekrutmen dan dompet Talent; MoovPass adalah fitur paket terpisah.", "Semak entitlement sebelum menjanjikan ciri: Website membuka Tenant Page dan tab Inbox awam; Talent membuka pengambilan dan dompet Talent; MoovPass ialah ciri pakej berasingan.", "Vérifiez les droits avant de promettre : Website ouvre la page Tenant et les onglets publics d’Inbox ; Talent ouvre le recrutement et le portefeuille Talent ; MoovPass est une fonction de forfait distincte.", "Verifique derechos antes de prometer: Website abre Tenant Page y las pestañas públicas de Inbox; Talent abre reclutamiento y cartera Talent; MoovPass es una función de plan distinta."),
                L("Xử lý yêu cầu xoá dữ liệu theo đúng danh tính và phạm vi; thao tác này không hoàn tác.", "Process deletion requests with verified identity and scope; the action cannot be undone.", "按已核实身份和范围处理删除请求，操作不可撤销。", "ดำเนินการคำขอลบตามตัวตนและขอบเขตที่ยืนยันแล้ว การกระทำนี้ย้อนกลับไม่ได้", "Proses permintaan penghapusan dengan identitas dan cakupan terverifikasi; tindakan ini tidak dapat dibatalkan.", "Proses permintaan pemadaman dengan identiti dan skop disahkan; tindakan ini tidak boleh dibatalkan.", "Traitez les demandes de suppression après vérification d’identité et de périmètre ; l’action est irréversible.", "Procese solicitudes de borrado con identidad y ámbito verificados; la acción es irreversible."),
                L("Dùng nhật ký thao tác để truy nguyên thay đổi quan trọng; duyệt bản dịch trước khi nội dung ra công khai.", "Use the audit log to trace important changes; approve translations before content goes public.", "用操作日志追溯重要变更；内容公开前先审核翻译。", "ใช้บันทึกการใช้งานเพื่อติดตามการเปลี่ยนแปลงสำคัญ และอนุมัติคำแปลก่อนเผยแพร่", "Gunakan audit log untuk melacak perubahan penting; setujui terjemahan sebelum terbit.", "Gunakan log audit untuk menjejak perubahan penting; luluskan terjemahan sebelum terbit.", "Utilisez le journal pour tracer les changements importants ; validez les traductions avant publication.", "Use la auditoría para rastrear cambios; apruebe traducciones antes de publicar."),
            ],
            [
                L("Đừng nói Professional mặc định có Website hoặc MoovPass: Website cần add-on, MoovPass theo entitlement gói.", "Do not say Professional includes Website or MoovPass by default: Website needs the add-on, MoovPass follows plan entitlement.", "不要说 Professional 默认包含 Website 或 MoovPass：Website 需要附加项，MoovPass 按套餐权益。", "อย่าบอกว่า Professional มี Website หรือ MoovPass โดยปริยาย: Website ต้องมีส่วนเสริม MoovPass ตามสิทธิ์แพ็กเกจ", "Jangan bilang Professional otomatis punya Website atau MoovPass: Website butuh add-on, MoovPass mengikuti entitlement paket.", "Jangan kata Professional sudah ada Website atau MoovPass: Website perlu add-on, MoovPass mengikut entitlement pakej.", "Ne dites pas que Professional inclut Website ou MoovPass : Website exige le module, MoovPass suit les droits du forfait.", "No diga que Professional incluye Website o MoovPass: Website requiere complemento, MoovPass sigue el derecho del plan."),
                L("Đừng xoá dữ liệu để sửa một lỗi nhập liệu; dùng công cụ sửa đúng phạm vi.", "Do not delete data to fix an import mistake; use the correct scoped correction tool.", "不要用删除数据来修正导入错误，应使用正确的范围修正工具。", "อย่าลบข้อมูลเพื่อแก้ข้อผิดพลาดการนำเข้า ให้ใช้เครื่องมือแก้ไขตามขอบเขต", "Jangan hapus data untuk memperbaiki kesalahan impor; gunakan alat koreksi yang tepat.", "Jangan hapus data untuk membetulkan kesilapan import; guna alat pembetulan berskop.", "Ne supprimez pas de données pour corriger une erreur d’import ; utilisez l’outil adapté.", "No borre datos para corregir un error de importación; use la herramienta adecuada."),
            ],
            { durationSec: 330 },
        )],
        { accessPolicy: "ROOT_COMMON" },
    ),
};
