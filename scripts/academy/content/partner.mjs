const LANGS = ["vi", "en", "zh", "th", "id", "ms"];

const tr = (vi, en, zh, th, id, ms) => ({ vi, en, zh, th, id, ms });

const practice = {
    dashboard: tr("Mở Dashboard chi nhánh", "Open branch Dashboard", "打开分校 Dashboard", "เปิด Dashboard สาขา", "Buka Dashboard cabang", "Buka Dashboard cawangan"),
    capabilities: tr("Kiểm tra menu được uỷ quyền", "Check delegated menus", "检查已授权菜单", "ตรวจเมนูที่ได้รับมอบสิทธิ์", "Periksa menu delegasi", "Semak menu pewakilan"),
    translations: tr("Mở Translation Review", "Open Translation Review", "打开 Translation Review", "เปิด Translation Review", "Buka Translation Review", "Buka Translation Review"),
    daily: tr("Mở checklist vận hành", "Open operations checklist", "打开运营清单", "เปิด checklist งานประจำ", "Buka checklist operasi", "Buka checklist operasi"),
    programs: tr("Mở Programs", "Open Programs", "打开 Programs", "เปิด Programs", "Buka Programs", "Buka Programs"),
    courses: tr("Mở Courses", "Open Courses", "打开 Courses", "เปิด Courses", "Buka Courses", "Buka Courses"),
    teacherAssignments: tr("Mở Teacher Assignments", "Open Teacher Assignments", "打开 Teacher Assignments", "เปิด Teacher Assignments", "Buka Teacher Assignments", "Buka Teacher Assignments"),
    schedules: tr("Mở Schedules", "Open Schedules", "打开 Schedules", "เปิด Schedules", "Buka Schedules", "Buka Schedules"),
    registrations: tr("Mở Registrations", "Open Registrations", "打开 Registrations", "เปิด Registrations", "Buka Registrations", "Buka Registrations"),
    students: tr("Mở Students", "Open Students", "打开 Students", "เปิด Students", "Buka Students", "Buka Students"),
    attendance: tr("Mở Attendance", "Open Attendance", "打开 Attendance", "เปิด Attendance", "Buka Attendance", "Buka Attendance"),
    events: tr("Mở Events", "Open Events", "打开 Events", "เปิด Events", "Buka Events", "Buka Events"),
    revenue: tr("Mở Revenue", "Open Revenue", "打开 Revenue", "เปิด Revenue", "Buka Revenue", "Buka Revenue"),
    invoices: tr("Mở Invoices", "Open Invoices", "打开 Invoices", "เปิด Invoices", "Buka Invoices", "Buka Invoices"),
    bank: tr("Mở Bank Accounts", "Open Bank Accounts", "打开 Bank Accounts", "เปิด Bank Accounts", "Buka Bank Accounts", "Buka Bank Accounts"),
    payroll: tr("Mở Payroll Preparation", "Open Payroll Preparation", "打开 Payroll Preparation", "เปิด Payroll Preparation", "Buka Payroll Preparation", "Buka Payroll Preparation"),
    staff: tr("Mở Staff", "Open Staff", "打开 Staff", "เปิด Staff", "Buka Staff", "Buka Staff"),
    recruitment: tr("Mở Recruitment", "Open Recruitment", "打开 Recruitment", "เปิด Recruitment", "Buka Recruitment", "Buka Recruitment"),
    moovpass: tr("Mở MoovPass", "Open MoovPass", "打开 MoovPass", "เปิด MoovPass", "Buka MoovPass", "Buka MoovPass"),
    notifications: tr("Mở Notifications", "Open Notifications", "打开 Notifications", "เปิด Notifications", "Buka Notifications", "Buka Notifications"),
    reviews: tr("Mở Reviews", "Open Reviews", "打开 Reviews", "เปิด Reviews", "Buka Reviews", "Buka Reviews"),
    reports: tr("Mở Reports", "Open Reports", "打开 Reports", "เปิด Reports", "Buka Reports", "Buka Reports"),
    certificates: tr("Mở Certificates", "Open Certificates", "打开 Certificates", "เปิด Certificates", "Buka Certificates", "Buka Certificates"),
    monthEnd: tr("Mở checklist cuối tháng", "Open month-end checklist", "打开月结清单", "เปิด checklist สิ้นเดือน", "Buka checklist akhir bulan", "Buka checklist akhir bulan"),
};

const templates = {
    en: {
        p1: (screen, purpose) => `On the ${screen} screen, a branch manager should work only inside the signed-in branch scope. ${purpose} The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.`,
        p2: (risk) => `This keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. ${risk} If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.`,
        ops: "Detailed workflow",
        trap: "Common trap",
        steps: ["Open the named admin screen from the sidebar.", "Check branch context and current filters.", "Use only visible actions granted to this branch.", "Save once, then refresh or reopen before retrying after an error."],
    },
    zh: {
        p1: (screen, purpose) => `在 ${screen} 页面，分校管理者只能在当前登录分校范围内操作。${purpose} 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。`,
        p2: (risk) => `这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。${risk} 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。`,
        ops: "详细操作",
        trap: "常见陷阱",
        steps: ["从侧边栏打开指定 admin 页面。", "检查分校上下文和当前筛选。", "只使用该分校可见且已授权的操作。", "只保存一次；出错后先刷新或重开再重试。"],
    },
    th: {
        p1: (screen, purpose) => `ในหน้าจอ ${screen} ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ ${purpose} แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก`,
        p2: (risk) => `สิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ${risk} หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL`,
        ops: "ขั้นตอนละเอียด",
        trap: "กับดักที่พบบ่อย",
        steps: ["เปิดหน้า admin ที่ระบุจาก sidebar", "ตรวจ branch context และตัวกรองปัจจุบัน", "ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้", "บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error"],
    },
    id: {
        p1: (screen, purpose) => `Di layar ${screen}, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. ${purpose} Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.`,
        p2: (risk) => `Ini menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. ${risk} Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.`,
        ops: "Alur rinci",
        trap: "Jebakan umum",
        steps: ["Buka layar admin yang disebutkan dari sidebar.", "Periksa konteks branch dan filter saat ini.", "Gunakan hanya aksi terlihat yang diberikan ke cabang ini.", "Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error."],
    },
    ms: {
        p1: (screen, purpose) => `Dalam skrin ${screen}, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. ${purpose} Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.`,
        p2: (risk) => `Ini memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. ${risk} Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.`,
        ops: "Aliran terperinci",
        trap: "Perangkap biasa",
        steps: ["Buka skrin admin yang dinamakan daripada sidebar.", "Semak konteks branch dan penapis semasa.", "Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.", "Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat."],
    },
};

const screen = (name) => tr(name, name, name, name, name, name);

function foreignContent(title, screenName, purpose, risk) {
    const out = {};
    for (const lang of ["en", "zh", "th", "id", "ms"]) {
        const t = templates[lang];
        out[lang] = [
            `## ${title[lang]}`,
            "",
            t.p1(screenName[lang], purpose[lang]),
            "",
            t.p2(risk[lang]),
            "",
            `### ${t.ops}`,
            "",
            ...t.steps.map((step) => `- ${step}`),
            "",
            `### ${t.trap}`,
            "",
            risk[lang],
        ].join("\n");
    }
    return out;
}

function viBody(title, opening, checklist, trap, closing) {
    return [
        `## ${title}`,
        "",
        opening,
        "",
        checklist,
        "",
        "### Quy trình thao tác",
        "",
        closing.steps.map((step) => `- ${step}`).join("\n"),
        "",
        "### Cạm bẫy thường gặp",
        "",
        trap,
        "",
        closing.note,
    ].join("\n");
}

function lesson({ slug, title, path, label, screenName, purpose, risk, vi, durationSec = 420 }) {
    return {
        slug,
        title,
        content: { vi, ...foreignContent(title, screenName, purpose, risk) },
        practicePath: path,
        practiceLabel: label,
        durationSec,
    };
}

function autoPurpose(title, screenName) {
    return {
        vi: title.vi,
        en: `This lesson focuses on ${title.en} in the ${screenName.en} workflow and explains how a branch manager should use that screen without leaving delegated scope.`,
        zh: `本课聚焦 ${screenName.zh} 流程中的「${title.zh}」，说明分校管理者如何在授权范围内使用该页面。`,
        th: `บทเรียนนี้เน้น ${title.th} ใน workflow ${screenName.th} และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย`,
        id: `Pelajaran ini berfokus pada ${title.id} di alur ${screenName.id} dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi.`,
        ms: `Pelajaran ini berfokus pada ${title.ms} dalam aliran ${screenName.ms} dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan.`,
    };
}

function autoRisk(title) {
    return {
        vi: title.vi,
        en: `A mistake in ${title.en} can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.`,
        zh: `${title.zh} 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。`,
        th: `ความผิดพลาดใน ${title.th} อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark`,
        id: `Kesalahan pada ${title.id} dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.`,
        ms: `Kesilapan pada ${title.ms} boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark.`,
    };
}

function q(question, options, correctKey, explanation) {
    return {
        question,
        options: options.map(([key, text]) => ({ key, text, correct: key === correctKey })),
        explanation,
    };
}

const rights = {
    stayInBranch: tr("Giữ thao tác trong đúng chi nhánh đăng nhập", "Stay inside the signed-in branch", "保持在当前登录分校内", "ทำงานในสาขาที่เข้าสู่ระบบเท่านั้น", "Tetap di cabang yang sedang login", "Kekal dalam cawangan yang log masuk"),
    askRoot: tr("Gửi yêu cầu uỷ quyền cho CENTER/COMPLEX kèm lý do", "Ask CENTER/COMPLEX for delegation with a reason", "带原因向 CENTER/COMPLEX 申请授权", "ขอ delegation จาก CENTER/COMPLEX พร้อมเหตุผล", "Minta delegasi ke CENTER/COMPLEX dengan alasan", "Minta delegation daripada CENTER/COMPLEX bersama sebab"),
    useVisibleMenu: tr("Dùng menu và nút đang hiển thị trong sidebar", "Use visible menus and buttons in the sidebar", "使用侧边栏可见菜单和按钮", "ใช้เมนูและปุ่มที่เห็นใน sidebar", "Gunakan menu dan tombol yang terlihat", "Gunakan menu dan butang yang kelihatan"),
    reconcile: tr("Đối chiếu trạng thái trước khi lưu hoặc xác nhận", "Reconcile status before saving or confirming", "保存或确认前先对账状态", "เทียบสถานะก่อนบันทึกหรือยืนยัน", "Cocokkan status sebelum menyimpan atau konfirmasi", "Padankan status sebelum menyimpan atau mengesahkan"),
    prepareOnly: tr("Chỉ chuẩn bị đề xuất, để root duyệt bước cuối", "Prepare the proposal and let root approve the final step", "只准备提案，由 root 最终批准", "เตรียมข้อเสนอเท่านั้น ให้ root อนุมัติขั้นสุดท้าย", "Hanya siapkan proposal dan biarkan root menyetujui akhir", "Sediakan cadangan sahaja dan biarkan root meluluskan akhir"),
    classOnly: tr("Chỉ nhắm tới lớp thuộc chính chi nhánh", "Target only classes owned by this branch", "只面向本分校班级", "ส่งถึงเฉพาะชั้นของสาขานี้", "Targetkan hanya kelas milik cabang ini", "Sasarkan hanya kelas milik cawangan ini"),
};

const wrong = {
    directUrl: tr("Gõ URL trực tiếp để thử vượt quyền", "Type a direct URL to bypass permission", "输入 URL 绕过权限", "พิมพ์ URL เพื่อข้ามสิทธิ์", "Mengetik URL untuk melewati izin", "Menaip URL untuk memintas kebenaran"),
    otherBranch: tr("Mượn dữ liệu hoặc tài khoản của chi nhánh khác", "Borrow another branch's data or account", "借用其他分校数据或账号", "ยืมข้อมูลหรือบัญชีของสาขาอื่น", "Meminjam data atau akun cabang lain", "Meminjam data atau akaun cawangan lain"),
    outsideSheet: tr("Ghi file ngoài hệ thống rồi cập nhật sau", "Keep an outside spreadsheet and update later", "先记在外部表格再更新", "จดนอกระบบแล้วค่อยอัปเดต", "Mencatat di sheet luar lalu update nanti", "Merekod dalam sheet luar kemudian kemas kini"),
    deleteHistory: tr("Xoá lịch sử cũ sau khi quyền bị thu hồi", "Delete old history after permission is revoked", "权限收回后删除旧历史", "ลบประวัติเก่าหลังถูกถอนสิทธิ์", "Menghapus riwayat lama setelah izin dicabut", "Memadam sejarah lama selepas kebenaran ditarik balik"),
};

function chapterQuiz(chapterName, situations) {
    return situations.map((s, i) => q(
        tr(`${chapterName}: trong tình huống ${i + 1}, lựa chọn an toàn nhất là gì?`, `${chapterName}: in situation ${i + 1}, what is the safest choice?`, `${chapterName}：情境 ${i + 1} 中最安全的选择是什么？`, `${chapterName}: ในสถานการณ์ ${i + 1} ตัวเลือกใดปลอดภัยที่สุด?`, `${chapterName}: pada situasi ${i + 1}, pilihan paling aman apa?`, `${chapterName}: dalam situasi ${i + 1}, pilihan paling selamat apa?`),
        [["A", s.right], ["B", s.wrong1], ["C", s.wrong2], ["D", s.wrong3]],
        "A",
        tr(`Tình huống ${i + 1} của ${chapterName}: ${s.right.vi} là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.`, `Situation ${i + 1} in ${chapterName}: ${s.right.en} is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.`, `${chapterName} 情境 ${i + 1}：${s.right.zh} 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。`, `สถานการณ์ ${i + 1} ของ ${chapterName}: ${s.right.th} ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ`, `Situasi ${i + 1} pada ${chapterName}: ${s.right.id} benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.`, `Situasi ${i + 1} dalam ${chapterName}: ${s.right.ms} betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar.`)
    ));
}

const lessons = {
    l1: lesson({
        slug: "partner-dashboard-and-branch-scope",
        title: tr("Dashboard và phạm vi dữ liệu chi nhánh", "Dashboard and branch data scope", "Dashboard 与分校数据范围", "Dashboard และ scope ข้อมูลสาขา", "Dashboard dan scope data cabang", "Dashboard dan skop data cawangan"),
        path: "/admin?scope=branch",
        label: practice.dashboard,
        screenName: screen("Dashboard"),
        purpose: tr("Dashboard tổng hợp KPI của chi nhánh hiện tại: lớp, đăng ký, doanh thu, hoá đơn, lịch và các việc cần chú ý trong ngày.", "Dashboard summarizes the current branch's KPIs: classes, registrations, revenue, invoices, schedules, and daily attention items.", "Dashboard 汇总当前分校 KPI：班级、报名、收入、发票、课表和每日待关注事项。", "Dashboard สรุป KPI ของสาขาปัจจุบัน เช่น ชั้น สมัคร รายได้ invoice ตาราง และงานวันนี้", "Dashboard merangkum KPI cabang saat ini: kelas, pendaftaran, revenue, invoice, jadwal, dan perhatian harian.", "Dashboard merangkum KPI cawangan semasa: kelas, pendaftaran, revenue, invoice, jadual dan perhatian harian."),
        risk: tr("Đọc nhầm dashboard của branch khác sẽ làm sai quyết định mở lớp, thu tiền hoặc gọi phụ huynh.", "Reading another branch's dashboard leads to wrong class, collection, or parent follow-up decisions.", "读错分校 dashboard 会导致开班、收费或家长跟进决策错误。", "อ่าน dashboard ผิดสาขาทำให้ตัดสินใจเรื่องชั้น การรับเงิน หรือการติดตามผู้ปกครองผิด", "Membaca dashboard cabang lain membuat keputusan kelas, penagihan, atau follow-up orang tua salah.", "Membaca dashboard cawangan lain membuat keputusan kelas, kutipan atau susulan ibu bapa salah."),
        vi: viBody(
            "Dashboard và phạm vi dữ liệu chi nhánh",
            "Dashboard là màn đầu tiên để quản lý chi nhánh kiểm tra sức khoẻ vận hành trong ngày. Các số lớp đang chạy, đăng ký mới, lịch sắp diễn ra, doanh thu và hoá đơn chỉ có ý nghĩa khi chúng thuộc đúng branch đang đăng nhập. Vì vậy bước đầu tiên không phải bấm vào KPI, mà là nhìn lại tên chi nhánh, bộ lọc thời gian và các cảnh báo đang áp dụng.",
            "Một chi nhánh không được xem dữ liệu toàn chuỗi như CENTER/COMPLEX. Nếu bạn quản lý nhiều điểm vận hành bằng nhiều tài khoản, hãy đăng xuất và đăng nhập đúng tài khoản thay vì suy luận số liệu. Với quyết định nhạy cảm như mở thêm lớp, nhắc thanh toán hoặc điều giáo viên, chỉ dùng dữ liệu có trong dashboard của branch hiện tại.",
            "Cạm bẫy lớn nhất là coi dashboard như báo cáo toàn trung tâm. PARTNER chỉ là leaf trong cây tenant; số liệu thấp hoặc menu thiếu có thể do scope, không phải hệ thống mất dữ liệu.",
            { steps: ["Mở `/admin` từ sidebar.", "Kiểm tra tên branch và khoảng thời gian KPI.", "Bấm vào thẻ liên quan để đi tới màn chi tiết.", "Đối chiếu dữ liệu chi tiết trước khi ra quyết định vận hành."], note: "Nếu số liệu nhìn bất thường, ghi lại thời điểm, bộ lọc và ảnh màn hình rồi báo root. Không tự bù số liệu bằng bảng tính riêng." }
        ),
    }),
    l2: lesson({
        slug: "partner-understand-delegated-features",
        title: tr("Nhận biết chức năng được uỷ quyền", "Recognize delegated features", "识别授权功能", "รู้จักฟีเจอร์ที่ได้รับมอบสิทธิ์", "Mengenali fitur delegasi", "Mengenali fungsi pewakilan"),
        path: "/admin?capabilities=1",
        label: practice.capabilities,
        screenName: screen("Sidebar"),
        purpose: tr("Sidebar của PARTNER thay đổi theo delegated capability từ root, không phải chi nhánh nào cũng thấy cùng một bộ chức năng.", "The PARTNER sidebar changes by delegated capability from root; branches do not all see the same features.", "PARTNER 侧边栏会根据 root 授权变化；不同分校不会看到同一功能集。", "Sidebar ของ PARTNER เปลี่ยนตาม capability ที่ root มอบให้ แต่ละสาขาจึงเห็นไม่เท่ากัน", "Sidebar PARTNER berubah sesuai capability dari root; tiap cabang bisa berbeda.", "Sidebar PARTNER berubah mengikut capability daripada root; setiap cawangan boleh berbeza."),
        risk: tr("Hứa xử lý một nghiệp vụ chưa được uỷ quyền sẽ làm phụ huynh hoặc nhân viên chờ sai người.", "Promising work that has not been delegated makes parents or staff wait for the wrong owner.", "承诺未授权事项会让家长或员工等错负责人。", "รับปากงานที่ยังไม่ได้รับมอบสิทธิ์ทำให้ผู้ปกครองหรือทีมงานรอผิดคน", "Menjanjikan pekerjaan yang belum didelegasikan membuat orang tua atau staf menunggu pemilik yang salah.", "Berjanji kerja yang belum diwakilkan membuat ibu bapa atau staf menunggu pemilik yang salah."),
        vi: viBody(
            "Nhận biết chức năng được uỷ quyền",
            "PARTNER luôn có Dashboard, Teacher Assignments, Programs, Courses, Classes, Schedules, Registrations, Events, Revenue, Invoices, Attendance, Reviews, Translation Review và Settings. Các mục như Staff, Recruitment, Students, MoovPass, Bank Accounts, Payroll Preparation, Reports, Certificates và Notifications chỉ hiện khi CENTER/COMPLEX uỷ quyền capability tương ứng.",
            "Khi một menu bị ẩn, cách xử lý đúng là xác nhận với root xem branch đã được cấp quyền chưa. Không gõ URL để thử, vì route và service backend vẫn kiểm tra capability. Quyền được thu hồi cũng không xoá lịch sử cũ; nó chỉ chặn thao tác tiếp theo để giữ dấu vết vận hành.",
            "Đừng lấy tài khoản khác để làm thay cho nhanh. Khi audit phát sinh, hệ thống sẽ ghi nhận sai người, sai branch và làm mọi cuộc đối soát sau đó khó hơn.",
            { steps: ["Mở sidebar và rà các nhóm Operations, Shared Services, Insights.", "Ghi nhận menu nào đang có mặt trong tài khoản branch.", "Với việc ngoài menu, gửi yêu cầu uỷ quyền kèm lý do và thời hạn cần xử lý.", "Sau khi root cấp quyền, đăng nhập lại hoặc refresh để nhận delegatedCaps mới."], note: "Một chi nhánh vận hành tốt là chi nhánh biết rõ ranh giới của mình, không phải chi nhánh thấy nhiều menu nhất." }
        ),
    }),
    l3: lesson({
        slug: "partner-settings-and-translation-review",
        title: tr("Settings và Translation Review", "Settings and Translation Review", "Settings 与 Translation Review", "Settings และ Translation Review", "Settings dan Translation Review", "Settings dan Translation Review"),
        path: "/admin/translation-review?scope=branch",
        label: practice.translations,
        screenName: screen("Translation Review"),
        purpose: tr("Translation Review giúp branch rà nội dung đa ngôn ngữ được sinh tự động trước khi phụ huynh và nhân viên đọc.", "Translation Review lets the branch review generated multilingual content before parents and staff read it.", "Translation Review 让分校在家长和员工阅读前审核自动生成的多语言内容。", "Translation Review ให้สาขาตรวจเนื้อหาหลายภาษาก่อนผู้ปกครองและทีมงานอ่าน", "Translation Review membantu cabang meninjau konten multibahasa sebelum dibaca orang tua dan staf.", "Translation Review membantu cawangan menyemak kandungan pelbagai bahasa sebelum dibaca ibu bapa dan staf."),
        risk: tr("Bỏ qua bản dịch sai có thể làm phụ huynh hiểu nhầm lịch học, học phí hoặc thông báo an toàn.", "Ignoring a bad translation can make parents misunderstand schedules, fees, or safety notices.", "忽略错误翻译可能让家长误解课表、费用或安全通知。", "ละเลยคำแปลผิดอาจทำให้ผู้ปกครองเข้าใจตาราง ค่าเรียน หรือประกาศความปลอดภัยผิด", "Mengabaikan terjemahan buruk bisa membuat orang tua salah memahami jadwal, biaya, atau keamanan.", "Mengabaikan terjemahan buruk boleh membuat ibu bapa salah faham jadual, yuran atau keselamatan."),
        vi: viBody(
            "Settings và Translation Review",
            "Settings là nơi branch kiểm tra thông tin vận hành cơ bản, còn Translation Review là hàng rào chất lượng cho nội dung đa ngôn ngữ. Với môi trường có phụ huynh dùng nhiều ngôn ngữ, một câu dịch sai về giờ học, phí giữ chỗ hoặc điều kiện tham gia sự kiện có thể tạo ra tranh cãi dù dữ liệu gốc đúng.",
            "Khi duyệt bản dịch, hãy đọc theo ngữ cảnh nghiệp vụ chứ không chỉ so từ. Tên lớp, tuổi học viên, ngày giờ, giá tiền, chính sách hoàn phí và hướng dẫn an toàn cần giữ đúng ý. Nếu không chắc ngôn ngữ đích, đánh dấu cần root hoặc người bản ngữ kiểm tra thay vì bấm approve cho xong.",
            "Đừng sửa Settings để che lỗi nội dung. Cài đặt chi nhánh và bản dịch là hai lớp khác nhau; thay sai Settings có thể ảnh hưởng nhiều màn, trong khi lỗi dịch cần xử lý ở review item.",
            { steps: ["Mở Settings để kiểm tra thông tin branch cần công khai nội bộ.", "Vào Translation Review và lọc các item pending.", "So sánh bản dịch với nội dung nguồn tiếng Việt.", "Approve khi đúng ý hoặc gửi lại root nếu cần sửa nội dung gốc."], note: "Ưu tiên review các nội dung chạm phụ huynh trước: lịch, phí, thông báo lớp, sự kiện và chứng chỉ." }
        ),
    }),
    l4: lesson({
        slug: "partner-operational-day-checklist",
        title: tr("Checklist mở và đóng ngày vận hành", "Opening and closing day checklist", "开店与收店运营清单", "Checklist เปิดและปิดวันทำงาน", "Checklist buka dan tutup hari", "Checklist buka dan tutup hari"),
        path: "/admin?checklist=open-close",
        label: practice.daily,
        screenName: screen("Dashboard"),
        purpose: tr("Checklist biến dashboard thành nhịp kiểm tra sáng và cuối ngày cho lịch, lớp, đăng ký, hoá đơn và sự cố.", "A checklist turns Dashboard into a morning and closing rhythm for schedules, classes, registrations, invoices, and incidents.", "清单把 Dashboard 变成早晚检查课表、班级、报名、发票和事件的节奏。", "Checklist ทำให้ Dashboard เป็นจังหวะตรวจเช้าและปิดวันสำหรับตาราง ชั้น สมัคร invoice และ incident", "Checklist mengubah Dashboard menjadi ritme pagi dan tutup hari untuk jadwal, kelas, registrasi, invoice, dan insiden.", "Checklist menjadikan Dashboard ritma pagi dan tutup hari untuk jadual, kelas, pendaftaran, invoice dan insiden."),
        risk: tr("Bỏ sót cuối ngày khiến ngày mai bắt đầu bằng hoá đơn treo, lịch trùng hoặc phản hồi phụ huynh chưa đóng.", "Skipping closing checks makes tomorrow start with pending invoices, schedule conflicts, or unresolved parent feedback.", "漏掉收尾会让明天从挂起发票、冲突课表或未关闭家长反馈开始。", "ข้ามการปิดวันทำให้พรุ่งนี้เริ่มด้วย invoice ค้าง ตารางชน หรือ feedback ผู้ปกครองยังไม่จบ", "Melewati penutupan membuat besok dimulai dengan invoice pending, jadwal bentrok, atau feedback belum selesai.", "Melangkau penutupan membuat esok bermula dengan invoice pending, jadual bertindih atau feedback belum selesai."),
        vi: viBody(
            "Checklist mở và đóng ngày vận hành",
            "Một ngày vận hành của PARTNER nên có hai nhịp cố định. Đầu ngày, kiểm lịch, giáo viên, phòng, đăng ký mới và các lớp có nguy cơ thiếu người. Cuối ngày, kiểm điểm danh, hoá đơn, doanh thu, review, sự kiện và các lỗi cần chuyển root. Checklist giúp branch tránh phụ thuộc trí nhớ của một quản lý duy nhất.",
            "Không phải mọi việc đều cần xử lý ngay bởi PARTNER. Nếu thiếu capability, checklist vẫn ghi nhận tình trạng và người chịu trách nhiệm tiếp theo. Ví dụ lỗi Bank Accounts chuyển root tài chính, yêu cầu Staff chuyển root nếu chưa có MANAGE_STAFF, còn payroll chỉ dừng ở chuẩn bị đề xuất.",
            "Đừng đóng ngày chỉ bằng cảm giác quầy đã hết khách. MoovPark còn các dấu vết online: đăng ký pending, hoá đơn chưa khớp, thông báo chưa gửi, review chưa phản hồi và lịch ngày mai chưa khoá.",
            { steps: ["Đầu ngày mở Dashboard và Schedules.", "Soát lớp hôm nay, teacher assignment, phòng và đăng ký mới.", "Cuối ngày mở Attendance, Invoices, Revenue và Reviews.", "Tạo danh sách việc cần root duyệt hoặc hỗ trợ trước khi rời ca."], note: "Checklist tốt không làm ngày dài hơn; nó làm ngày mai ít bất ngờ hơn." }
        ),
    }),
};

const moreLessons = [
    ["l5", "partner-build-program-structure", tr("Dựng Programs đúng cấu trúc", "Build program structure", "构建课程项目结构", "สร้างโครงสร้าง Programs", "Membangun struktur Programs", "Membina struktur Programs"), "/admin/programs?step=structure", practice.programs, "Programs", "Programs là khung học tập của chi nhánh: cấp độ, nhóm tuổi, mục tiêu, thứ tự học và cách phụ huynh hiểu lộ trình. Khi tạo chương trình, PARTNER cần dùng ngôn ngữ nhất quán với root để học viên chuyển lớp hoặc học bù không bị lệch tên gọi.", "Nếu mỗi branch đặt Program theo thói quen riêng, Courses và Classes phía sau sẽ rời rạc. Hãy mô tả mục tiêu, đầu ra và điều kiện tham gia rõ ràng; tránh nhồi lịch, học phí hoặc tên giáo viên vào Program vì các dữ liệu đó thuộc lớp sau.", "Đừng tạo Program mới chỉ để sửa một lỗi nhỏ trong mô tả. Việc nhân bản lung tung làm báo cáo enrollment bị chia nhỏ và phụ huynh khó so sánh lộ trình.", ["Mở Programs.", "Kiểm tra program hiện có trước khi tạo mới.", "Nhập tên, nhóm tuổi, mục tiêu và trạng thái.", "Lưu rồi dùng Course để triển khai nội dung cụ thể."], "Program là xương sống học thuật của branch, không phải nơi ghi chú tạm cho ca tư vấn."],
    ["l6", "partner-create-and-publish-course", tr("Tạo và xuất bản Courses", "Create and publish courses", "创建并发布 Courses", "สร้างและเผยแพร่ Courses", "Membuat dan publish Courses", "Mencipta dan publish Courses"), "/admin/courses?step=publish", practice.courses, "Courses", "Course là sản phẩm học cụ thể nằm dưới Program. PARTNER cần kiểm tên, mô tả, thời lượng, giá trị đầu ra, trạng thái publish và mối liên hệ với lớp dự kiến mở. Course chưa publish không nên được dùng để tư vấn như sản phẩm chính thức.", "Khi cập nhật Course, hãy nghĩ tới các lớp và đăng ký đang phụ thuộc vào nó. Sửa tên hoặc mô tả sau khi đã tuyển sinh cần có thông báo nội bộ để lễ tân, sales và giáo viên không dùng hai phiên bản lời hứa khác nhau.", "Đừng publish chỉ để xem thử ngoài hệ thống. Course publish là tín hiệu vận hành thật; nếu còn nháp, giữ draft và nhờ root/học vụ review trước.", ["Mở Courses.", "Chọn Program đúng.", "Hoàn thiện mô tả, thời lượng và trạng thái.", "Publish khi nội dung đã sẵn sàng cho tư vấn và mở lớp."], "Một Course tốt giúp lớp dễ bán hơn, nhưng quan trọng hơn là giúp giáo viên dạy đúng cam kết."],
    ["l7", "partner-open-class-and-assign-teacher", tr("Mở lớp và phân công giáo viên từ pool root", "Open classes and assign root-pool teachers", "开班并分配 root 教师池", "เปิดชั้นและมอบหมายครูจาก pool root", "Membuka kelas dan assign guru pool root", "Membuka kelas dan assign guru pool root"), "/admin/classes?step=assign-teacher", practice.teacherAssignments, "Classes", "PARTNER mở lớp trong branch của mình và phân công giáo viên đã thuộc pool của root qua Teacher Assignments. Chi nhánh không tạo giáo viên mới trong pool, không xoá giáo viên khỏi chuỗi và không dùng hồ sơ ngoài MoovPark để thay thế assignment.", "Trước khi mở lớp, hãy kiểm Course, sức chứa, độ tuổi, lịch dự kiến và teacher khả dụng. Nếu giáo viên phù hợp chưa có trong pool, branch gửi yêu cầu cho CENTER/COMPLEX xử lý hồ sơ giáo viên trước, sau đó mới assign vào branch.", "Cạm bẫy là nhập tên giáo viên vào ghi chú lớp thay vì dùng Teacher Assignments. Ghi chú không tạo quyền teacher-web, không hiện lịch dạy và không có audit trail.", ["Mở Teacher Assignments để kiểm giáo viên đã được root quản lý.", "Assign giáo viên vào branch nếu được phép.", "Mở Classes và chọn Course đúng.", "Gắn giáo viên, sức chứa và trạng thái lớp trước khi tuyển sinh."], "Teacher assignment đúng là điều kiện để lịch, điểm danh, báo cáo và payroll phía sau khớp nhau."],
    ["l8", "partner-build-conflict-free-schedule", tr("Xếp Schedules tránh trùng", "Build conflict-free schedules", "安排无冲突课表", "จัด Schedules ไม่ให้ชน", "Menyusun jadwal tanpa bentrok", "Menyusun jadual tanpa konflik"), "/admin/schedules?check=conflicts", practice.schedules, "Schedules", "Schedules biến lớp thành các buổi học cụ thể. PARTNER cần soát ngày, giờ, phòng, giáo viên, trạng thái nghỉ bù và giới hạn sức chứa trước khi lưu. Một lịch trùng không chỉ làm giáo viên khó xử mà còn kéo theo điểm danh, thông báo và doanh thu sai kỳ.", "Khi đổi lịch, hãy kiểm các đăng ký đang active và thông báo liên quan. Nếu đổi vì sự kiện, ngày lễ hoặc giáo viên nghỉ, ghi lý do rõ ràng trong hệ thống để người xem sau hiểu vì sao session thay đổi.", "Đừng xếp lịch dựa trên file cá nhân của quản lý. File ngoài có thể giúp nháp, nhưng lịch chính thức phải nằm trong Schedules để teacher-web và phụ huynh nhận đúng dữ liệu.", ["Mở Schedules.", "Lọc theo lớp hoặc giáo viên.", "Kiểm xung đột phòng, giờ và teacher.", "Lưu lịch chính thức rồi thông báo người liên quan theo quyền được cấp."], "Lịch sạch là nền móng cho attendance sạch; sửa lịch muộn luôn đắt hơn kiểm trước khi publish."],
    ["l9", "partner-process-registration", tr("Xử lý Registrations", "Process registrations", "处理 Registrations", "จัดการ Registrations", "Memproses Registrations", "Memproses Registrations"), "/admin/registrations?status=pending", practice.registrations, "Registrations", "Registrations là nơi branch chuyển nhu cầu học thành hồ sơ ghi danh có trạng thái. PARTNER cần kiểm lớp, học viên, gói học, số tiền, ghi chú tư vấn và bằng chứng thanh toán trước khi xác nhận. Một registration chưa rõ tiền hoặc lớp không nên được đẩy sang active chỉ để kịp chỉ tiêu.", "Khi phụ huynh thay đổi lớp hoặc lịch học, cập nhật trong registration theo trạng thái hiện tại thay vì tạo hồ sơ song song. Điều này giữ doanh thu, invoice và danh sách lớp cùng nói một câu chuyện.", "Đừng dùng registration như sổ nháp tư vấn. Lead chưa đủ thông tin nên nằm ở luồng tư vấn/sales; registration là cam kết vận hành cần kiểm soát.", ["Mở Registrations và lọc pending.", "Kiểm student, class, course và số tiền.", "Đối chiếu invoice hoặc payment note.", "Xác nhận, từ chối hoặc yêu cầu bổ sung thông tin theo trạng thái thật."], "Registration đúng giúp branch không phải tranh luận sau này về ai đã hứa gì với phụ huynh."],
    ["l10", "partner-manage-students-when-delegated", tr("Quản lý Students khi có MANAGE_STUDENTS", "Manage Students with MANAGE_STUDENTS", "拥有 MANAGE_STUDENTS 时管理 Students", "จัดการ Students เมื่อมี MANAGE_STUDENTS", "Mengelola Students dengan MANAGE_STUDENTS", "Mengurus Students dengan MANAGE_STUDENTS"), "/admin/students?capability=MANAGE_STUDENTS", practice.students, "Students", "Điều kiện quyền: cần `MANAGE_STUDENTS`. Nếu menu Students không hiện, PARTNER phải nhờ CENTER/COMPLEX cập nhật hồ sơ học viên hoặc cấp capability; không nhập URL trực tiếp và không mượn tài khoản staff/root. Khi có quyền, branch chỉ xử lý học viên thuộc phạm vi branch hoặc đang học lớp của branch.", "Hồ sơ học viên chứa dữ liệu trẻ em và phụ huynh, nên mọi chỉnh sửa cần rõ lý do: số điện thoại, ngày sinh, lớp đang học, trạng thái bảo lưu hoặc thông tin liên hệ. Nếu một học viên thuộc root pool nhưng chỉ học tạm ở branch, hãy cẩn thận trước khi sửa thông tin nền.", "Đừng tạo trùng học viên để né việc thiếu quyền. Hồ sơ trùng làm invoice, attendance, chứng chỉ và báo cáo học tập sai người.", ["Kiểm tra menu Students có hiển thị.", "Tìm học viên bằng tên, số điện thoại hoặc lớp.", "Sửa đúng trường cần thiết và ghi chú nếu là thay đổi nhạy cảm.", "Nếu không chắc ownership, chuyển root xác minh trước."], "Quyền Students mở thao tác, nhưng không xoá nghĩa vụ bảo vệ dữ liệu trẻ em."],
    ["l11", "partner-record-and-correct-attendance", tr("Ghi và sửa Attendance có dấu vết", "Record and correct auditable attendance", "记录并修正可审计考勤", "บันทึกและแก้ Attendance มีหลักฐาน", "Mencatat dan koreksi Attendance beraudit", "Merekod dan membetulkan Attendance beraudit"), "/admin/attendance?mode=correction", practice.attendance, "Attendance", "Attendance mở mặc định cho PARTNER vì đây là dữ liệu vận hành lớp của branch. Quản lý chi nhánh dùng màn này để kiểm giáo viên đã điểm danh, xử lý vắng mặt, ghi lý do sửa và theo dõi lớp có dấu hiệu rơi rụng.", "Khi sửa điểm danh, đừng thay đổi im lặng. Hãy đối chiếu lịch, giáo viên, bằng chứng check-in hoặc thông tin phụ huynh, sau đó ghi lý do đủ rõ để root hoặc học vụ đọc lại hiểu. Attendance là đầu vào cho báo cáo học tập và đôi khi ảnh hưởng payroll.", "Cạm bẫy là sửa hàng loạt vì một phụ huynh phàn nàn mà chưa kiểm session. Một lỗi nhỏ trong ngày giờ có thể biến thành sai lịch sử chuyên cần của cả lớp.", ["Mở Attendance và lọc theo lớp/ngày.", "Kiểm session, teacher và danh sách học viên.", "Sửa trạng thái từng học viên khi có căn cứ.", "Ghi lý do và kiểm lại báo cáo lớp sau khi lưu."], "Điểm danh sạch là bằng chứng vận hành, không chỉ là danh sách có mặt vắng mặt."],
    ["l12", "partner-run-events", tr("Tạo Events và kiểm soát người tham dự", "Run Events and control attendees", "运营 Events 并控制参与者", "จัด Events และควบคุมผู้เข้าร่วม", "Menjalankan Events dan mengontrol peserta", "Menjalankan Events dan mengawal peserta"), "/admin/events?mode=participants", practice.events, "Events", "Events có thể hiển thị tùy cây tenant và gói, nhưng với PARTNER được phép thấy menu thì mọi dữ liệu vẫn phải nằm trong branch. Sự kiện cần có tên, thời gian, sức chứa, đối tượng, trạng thái publish và cách xử lý đăng ký tham dự.", "Trước ngày diễn ra, branch kiểm danh sách người tham dự, lớp liên quan, nhân sự trực và thông điệp gửi phụ huynh. Nếu sự kiện dùng check-in hoặc MoovPass, chỉ thực hiện phần được uỷ quyền; thiếu MANAGE_MOOVPASS thì chuyển người có quyền xử lý quét.", "Đừng dùng Events để broadcast thông báo ngoài phạm vi. Event là hoạt động có ngữ cảnh; gửi nhầm toàn chuỗi hoặc nhầm branch sẽ tạo trải nghiệm rất khó thu hồi.", ["Mở Events.", "Tạo hoặc cập nhật sự kiện thuộc branch.", "Kiểm capacity, thời gian và danh sách đăng ký.", "Sau sự kiện, đối chiếu người tham dự với ghi chú vận hành."], "Một sự kiện tốt kết thúc bằng dữ liệu tham dự rõ ràng, không chỉ bằng ảnh đẹp trên nhóm chat."],
    ["l13", "partner-read-branch-revenue", tr("Đọc Revenue của chi nhánh", "Read branch Revenue", "读取分校 Revenue", "อ่าน Revenue ของสาขา", "Membaca Revenue cabang", "Membaca Revenue cawangan"), "/admin/revenue?period=month", practice.revenue, "Revenue", "Revenue của PARTNER phản ánh dòng tiền gắn với vận hành branch, không phải báo cáo tài chính toàn CENTER/COMPLEX. Khi xem doanh thu, hãy lọc đúng kỳ, loại giao dịch, lớp, trạng thái invoice và các khoản điều chỉnh để biết con số đã thu hay chỉ mới ghi nhận.", "Doanh thu nên được đọc cùng Invoices và Registrations. Một tháng có nhiều đăng ký pending có thể làm pipeline đẹp nhưng tiền thật chưa về. Ngược lại, refund hoặc chuyển lớp có thể làm số ngày hiện tại khác với cảm giác tại quầy.", "Đừng chụp một KPI Revenue rồi gửi như kết quả cuối tháng. Số liệu cần trạng thái, kỳ và phạm vi; thiếu ba thứ đó thì người nhận rất dễ hiểu sai.", ["Mở Revenue.", "Chọn kỳ ngày hoặc tháng.", "Đối chiếu lớp, invoice và registration liên quan.", "Ghi chú các khoản cần root kế toán xử lý tiếp."], "Revenue là nơi ra quyết định, nhưng quyết định tốt luôn đi kèm đối soát nguồn."],
    ["l14", "partner-reconcile-invoices", tr("Đối soát Invoices", "Reconcile Invoices", "对账 Invoices", "กระทบยอด Invoices", "Rekonsiliasi Invoices", "Rekonsiliasi Invoices"), "/admin/invoices?reconcile=1", practice.invoices, "Invoices", "Invoices là bằng chứng thu tiền và nghĩa vụ tài chính với phụ huynh. PARTNER cần kiểm trạng thái, số tiền, học viên, lớp, phương thức thanh toán và liên hệ với registration trước khi đánh dấu đã xử lý hoặc báo root hỗ trợ.", "Khi có lệch giữa tiền thực nhận và invoice, đừng sửa đại một bên. Hãy ghi nhận nguồn lệch: phụ huynh chuyển thiếu, chọn nhầm lớp, hoàn phí, đổi gói, hoặc thanh toán vào tài khoản root thay vì tài khoản branch. Sau đó chuyển đúng người có quyền quyết định.", "Cạm bẫy là coi invoice paid như mọi việc đã xong. Nếu registration chưa active hoặc attendance chưa gắn lớp, branch vẫn còn việc vận hành cần khớp.", ["Mở Invoices và lọc unpaid, paid, overdue.", "Mở chi tiết invoice có nghi vấn.", "Đối chiếu registration, student và bằng chứng thanh toán.", "Ghi chú sai lệch rồi xử lý trong đúng quyền của branch."], "Đối soát tốt làm giảm tranh cãi phụ huynh và giúp báo cáo revenue đáng tin."],
    ["l15", "partner-manage-bank-account-when-delegated", tr("Bank Accounts khi có MANAGE_BANK_ACCOUNTS", "Bank Accounts with MANAGE_BANK_ACCOUNTS", "拥有 MANAGE_BANK_ACCOUNTS 时管理 Bank Accounts", "Bank Accounts เมื่อมี MANAGE_BANK_ACCOUNTS", "Bank Accounts dengan MANAGE_BANK_ACCOUNTS", "Bank Accounts dengan MANAGE_BANK_ACCOUNTS"), "/admin/bank-accounts?capability=MANAGE_BANK_ACCOUNTS", practice.bank, "Bank Accounts", "Điều kiện quyền: cần `MANAGE_BANK_ACCOUNTS`. Nếu menu Bank Accounts không hiện, PARTNER phải dùng tài khoản nhận tiền do root cấu hình hoặc gửi yêu cầu uỷ quyền; không tự đưa số tài khoản ngoài MoovPark vào tin nhắn phụ huynh. Khi có quyền, branch khai báo tài khoản nhận học phí riêng theo quy định của root.", "Tài khoản ngân hàng là dữ liệu tài chính nhạy cảm. Mỗi thay đổi cần kiểm chủ tài khoản, ngân hàng, số tài khoản, trạng thái active và luồng fallback về root. Nếu nhập sai một chữ số, invoice và bằng chứng thanh toán phía phụ huynh có thể lệch nhiều ngày.", "Đừng sửa Bank Accounts trong lúc đang xử lý một đợt thanh toán lớn nếu chưa thông báo đội quầy. Phụ huynh có thể nhận hai hướng dẫn chuyển khoản khác nhau.", ["Kiểm tra menu Bank Accounts có hiển thị.", "Mở danh sách tài khoản của branch.", "Thêm hoặc cập nhật tài khoản theo dữ liệu xác minh.", "Đặt active/fallback rõ ràng và báo người xử lý invoice."], "Capability ngân hàng mở quyền cấu hình, nhưng root vẫn là nơi đặt quy tắc tài chính chung."],
    ["l16", "partner-prepare-payroll-for-approval", tr("Chuẩn bị Payroll Preparation", "Prepare Payroll Preparation", "准备 Payroll Preparation", "เตรียม Payroll Preparation", "Menyiapkan Payroll Preparation", "Menyediakan Payroll Preparation"), "/admin/payroll-prepare?period=current", practice.payroll, "Payroll Preparation", "Điều kiện quyền: cần `PREPARE_BRANCH_PAYROLL`. Nếu chưa được cấp, PARTNER chỉ tổng hợp dữ liệu attendance, lịch dạy và ghi chú gửi root; không nhập URL và không hứa ngày chi lương. Khi có quyền, branch chuẩn bị đề xuất bảng lương cho phần việc tại chi nhánh.", "PARTNER không duyệt và không chi payroll. Vai trò của branch là đối chiếu buổi dạy, vắng mặt, dạy bù, bonus/phạt theo quy định và ghi lý do rõ ràng để CENTER/COMPLEX duyệt cuối. Mọi khoản chưa chắc nên để trạng thái cần review.", "Cạm bẫy là coi payroll preparation như bảng lương cuối cùng. Nếu gửi thông tin đó cho giáo viên như cam kết chi trả, branch đã vượt quyền và dễ tạo tranh chấp.", ["Mở Payroll Preparation khi có capability.", "Chọn kỳ lương và lọc giáo viên/lớp của branch.", "Đối chiếu attendance, schedules và ghi chú điều chỉnh.", "Gửi proposal cho root duyệt; không tự đánh dấu đã chi."], "Một đề xuất payroll tốt giúp root duyệt nhanh hơn vì có đủ nguồn, không vì branch quyết thay root."],
    ["l17", "partner-manage-staff-when-delegated", tr("Staff khi có MANAGE_STAFF", "Staff with MANAGE_STAFF", "拥有 MANAGE_STAFF 时管理 Staff", "Staff เมื่อมี MANAGE_STAFF", "Staff dengan MANAGE_STAFF", "Staff dengan MANAGE_STAFF"), "/admin/staff?capability=MANAGE_STAFF", practice.staff, "Staff", "Điều kiện quyền: cần `MANAGE_STAFF`. Nếu menu Staff không hiện, PARTNER gửi yêu cầu nhân sự cho CENTER/COMPLEX; không tạo tài khoản bằng đường vòng và không dùng chung login tại quầy. Khi có quyền, branch quản staff phục vụ vận hành branch như lễ tân, học vụ hoặc sales theo phạm vi được root mở.", "Staff là người có thể chạm dữ liệu phụ huynh, học viên, lịch và hoá đơn. Khi thêm hoặc sửa staff, hãy chọn role đúng việc, trạng thái active đúng thời điểm, số điện thoại/email chính xác và thu hồi quyền khi nghỉ việc. Thu hồi quyền không xoá lịch sử thao tác cũ.", "Đừng cấp role cao hơn chỉ để staff thấy một menu nhanh hơn. Cấp thừa quyền làm hỏng mô hình phân tách trách nhiệm và tăng rủi ro dữ liệu.", ["Kiểm tra menu Staff có hiển thị.", "Tạo hoặc cập nhật staff theo hồ sơ đã xác minh.", "Chọn role sát công việc và branch scope.", "Khi nhân sự nghỉ, deactivate thay vì xoá dấu vết."], "Quản staff tốt là cân bằng giữa tốc độ vận hành và dấu vết trách nhiệm."],
    ["l18", "partner-recruit-when-delegated", tr("Recruitment khi có MANAGE_RECRUITMENT", "Recruitment with MANAGE_RECRUITMENT", "拥有 MANAGE_RECRUITMENT 时使用 Recruitment", "Recruitment เมื่อมี MANAGE_RECRUITMENT", "Recruitment dengan MANAGE_RECRUITMENT", "Recruitment dengan MANAGE_RECRUITMENT"), "/admin/recruitment?capability=MANAGE_RECRUITMENT", practice.recruitment, "Recruitment", "Điều kiện quyền: cần `MANAGE_RECRUITMENT`. Nếu menu Recruitment không hiện, chi nhánh gửi nhu cầu tuyển dụng cho root hoặc HR; không thu hồ sơ ứng viên bằng bảng riêng rồi hứa lịch phỏng vấn ngoài hệ thống. Khi được cấp, branch thao tác job post và ứng viên trong phạm vi branch.", "Tuyển dụng cần rõ vị trí, lịch làm, yêu cầu chứng chỉ, người phỏng vấn và trạng thái ứng viên. Với giáo viên, việc tuyển chưa đồng nghĩa đã thuộc teacher pool; root vẫn cần xử lý hồ sơ để người đó có thể được assign đúng cách.", "Đừng dùng Recruitment để thay thế Teacher Assignments. Ứng viên là người đang xét tuyển; teacher pool là người đã đủ điều kiện để branch phân công.", ["Mở Recruitment khi có capability.", "Tạo nhu cầu tuyển hoặc cập nhật ứng viên theo branch.", "Ghi trạng thái phỏng vấn và ghi chú chuyên môn.", "Khi ứng viên đạt, chuyển root/HR hoàn tất hồ sơ trước khi assign."], "Recruitment tốt tạo nguồn nhân lực, nhưng quyền dạy thật vẫn phải đi qua pool chính thức."],
    ["l19", "partner-operate-moovpass-when-delegated", tr("MoovPass khi có MANAGE_MOOVPASS", "MoovPass with MANAGE_MOOVPASS", "拥有 MANAGE_MOOVPASS 时运营 MoovPass", "MoovPass เมื่อมี MANAGE_MOOVPASS", "MoovPass dengan MANAGE_MOOVPASS", "MoovPass dengan MANAGE_MOOVPASS"), "/admin/moovpass?capability=MANAGE_MOOVPASS", practice.moovpass, "MoovPass", "Điều kiện quyền: cần `MANAGE_MOOVPASS` và tenant phải thuộc cây được mở MoovPass. Nếu menu MoovPass hoặc Scan không hiện, PARTNER chuyển ca quét/thẻ cho người có quyền; không lưu mã thẻ trong ghi chú ngoài hệ thống. Khi có quyền, branch quản thẻ và lịch sử quét trong phạm vi branch.", "MoovPass liên quan check-in, quyền vào lớp hoặc dịch vụ tại điểm vận hành. Khi xử lý lỗi quét, hãy kiểm học viên, trạng thái thẻ, thời điểm scan, thiết bị và kết nối. Nếu scan nhầm, ghi nhận sự cố thay vì xoá dấu vết.", "Cạm bẫy là xử lý thẻ như mã giảm giá tự do. MoovPass có lịch sử sử dụng; mọi lần cấp, khoá hoặc quét đều cần khớp người và branch.", ["Mở MoovPass hoặc Scan History khi có capability.", "Tìm học viên/thẻ cần xử lý.", "Kiểm trạng thái active, bị khoá hoặc lỗi scan.", "Ghi chú sự cố và báo root nếu vượt thẩm quyền."], "Dịch vụ quét tốt nhất là dịch vụ có lịch sử rõ, không phải dịch vụ sửa nhanh trong im lặng."],
    ["l20", "partner-send-class-notifications-when-delegated", tr("Notifications trong lớp của chi nhánh", "Notifications for branch classes", "向分校班级发送 Notifications", "Notifications สำหรับชั้นของสาขา", "Notifications untuk kelas cabang", "Notifications untuk kelas cawangan"), "/admin/notifications?capability=MANAGE_NOTIFICATIONS", practice.notifications, "Notifications", "Điều kiện quyền: cần `MANAGE_NOTIFICATIONS`. Nếu menu Notifications không hiện, PARTNER nhờ CENTER/COMPLEX hoặc học vụ gửi hộ; không dùng sự kiện, chat cá nhân hoặc tài khoản khác để broadcast. Khi có quyền, branch chỉ gửi thông báo tới lớp thuộc chính chi nhánh.", "Thông báo lớp cần có mục tiêu rõ: đổi lịch, nhắc học phí, chuẩn bị dụng cụ, sự kiện hoặc thông tin khẩn. Trước khi gửi, hãy kiểm class, audience, ngôn ngữ, thời gian gửi và người chịu trách nhiệm trả lời phụ huynh.", "Đừng chọn audience rộng hơn vì muốn chắc mọi người nhận được. Thông báo sai phạm vi khó thu hồi và có thể lộ thông tin lớp cho phụ huynh không liên quan.", ["Mở Notifications khi có capability.", "Chọn class thuộc branch.", "Soạn nội dung ngắn, đúng ngôn ngữ và đúng thời điểm.", "Gửi rồi kiểm lịch sử thông báo để tránh gửi lặp."], "Thông báo tốt là thông báo đúng người, đúng lớp, đúng lúc; không phải thông báo dài nhất."],
    ["l21", "partner-read-and-act-on-reviews", tr("Đọc Reviews và đóng vòng phản hồi", "Read Reviews and close feedback loops", "读取 Reviews 并闭环反馈", "อ่าน Reviews และปิด feedback loop", "Membaca Reviews dan menutup feedback", "Membaca Reviews dan menutup feedback"), "/admin/reviews?followup=1", practice.reviews, "Reviews", "Reviews là nguồn tín hiệu chất lượng trực tiếp từ phụ huynh hoặc học viên. PARTNER cần đọc theo lớp, giáo viên, thời điểm, nội dung và mức độ khẩn. Một review thấp không chỉ là điểm số; nó là lời nhắc kiểm lại lịch, chăm sóc, giáo viên hoặc kỳ vọng tư vấn.", "Khi phản hồi review, hãy ghi hành động cụ thể: gọi phụ huynh, quan sát lớp, đổi lịch học bù, nhắc giáo viên cập nhật report hoặc chuyển root nếu liên quan chính sách. Đóng vòng nghĩa là có hành động và người chịu trách nhiệm, không phải chỉ đánh dấu đã đọc.", "Đừng tranh luận với phụ huynh bằng cảm tính trong kênh ngoài hệ thống. Review cần được xử lý có dấu vết để lần sau branch biết vấn đề đã lặp hay đã cải thiện.", ["Mở Reviews và lọc theo thời gian/lớp.", "Ưu tiên review thấp hoặc có từ khoá khẩn.", "Ghi hành động follow-up và chủ sở hữu.", "Theo dõi lại sau buổi học kế tiếp."], "Chất lượng được cải thiện bằng vòng phản hồi đóng kín, không bằng việc tránh đọc đánh giá khó."],
    ["l22", "partner-use-reports-when-delegated", tr("Reports khi có MANAGE_REPORTS", "Reports with MANAGE_REPORTS", "拥有 MANAGE_REPORTS 时使用 Reports", "Reports เมื่อมี MANAGE_REPORTS", "Reports dengan MANAGE_REPORTS", "Reports dengan MANAGE_REPORTS"), "/admin/reports?capability=MANAGE_REPORTS", practice.reports, "Reports", "Điều kiện quyền: cần `MANAGE_REPORTS`. Nếu menu Reports không hiện, PARTNER xin root xuất hoặc cấp quyền; không chụp dữ liệu từ nhiều màn để ghép báo cáo ngoài. Khi có quyền, branch đọc báo cáo theo lớp, học viên, doanh thu hoặc vận hành trong phạm vi branch.", "Reports giúp phát hiện xu hướng: lớp sắp đầy, học viên nghỉ nhiều, doanh thu lệch kỳ, giáo viên chậm báo cáo hoặc event chuyển đổi thấp. Đọc report cần đi kèm câu hỏi vận hành cụ thể; nếu không, người xem dễ bị chìm trong số liệu.", "Cạm bẫy là coi Reports như quyền xem mọi thứ. Capability này mở báo cáo branch, không mở dữ liệu toàn chuỗi hoặc hồ sơ root ngoài phạm vi.", ["Mở Reports khi có capability.", "Chọn mẫu báo cáo và kỳ dữ liệu.", "Lọc theo lớp, course hoặc nhóm học viên.", "Ghi hành động tiếp theo từ insight chính."], "Report hữu ích nhất khi kết thúc bằng một quyết định nhỏ nhưng rõ ràng cho branch."],
    ["l23", "partner-issue-certificates-when-delegated", tr("Certificates và quyền mẫu tách biệt", "Certificates and separate template permission", "Certificates 与模板权限分离", "Certificates และสิทธิ์ template แยกกัน", "Certificates dan izin template terpisah", "Certificates dan kebenaran template berasingan"), "/admin/certificates?capability=MANAGE_CERTIFICATES", practice.certificates, "Certificates", "Điều kiện quyền: cần `MANAGE_CERTIFICATES` để cấp chứng chỉ; cần thêm `MANAGE_CERTIFICATE_TEMPLATES` nếu muốn quản lý mẫu trong trang Certificates. Nếu thiếu một trong hai quyền, PARTNER phải nhờ CENTER/COMPLEX hoặc học vụ xử lý phần tương ứng, không tự tạo mẫu ngoài MoovPark.", "Chứng chỉ là credential của trung tâm/root, nên branch phải kiểm đúng học viên, course, lớp, ngày hoàn thành, mẫu, ngôn ngữ và trạng thái phê duyệt trước khi cấp. Mẫu chứng chỉ sai logo hoặc sai điều kiện hoàn thành có thể làm ảnh hưởng uy tín toàn hệ thống.", "Đừng cấp chứng chỉ để làm hài lòng phụ huynh khi attendance hoặc course completion chưa đủ. Một chứng chỉ sai thường khó sửa hơn một lời giải thích chậm vài giờ.", ["Mở Certificates khi có capability.", "Chọn học viên và course đủ điều kiện.", "Kiểm template và dữ liệu hiển thị.", "Cấp chứng chỉ hoặc chuyển root/học vụ khi thiếu quyền mẫu."], "Quyền cấp và quyền sửa mẫu tách nhau để branch vận hành nhanh nhưng vẫn bảo vệ chuẩn credential."],
    ["l24", "partner-month-end-control-checklist", tr("Checklist kiểm soát cuối tháng", "Month-end control checklist", "月末控制清单", "Checklist ควบคุมสิ้นเดือน", "Checklist kontrol akhir bulan", "Checklist kawalan akhir bulan"), "/admin?checklist=month-end", practice.monthEnd, "Dashboard", "Cuối tháng là lúc PARTNER gom các luồng vận hành thành một bức tranh sạch: lớp đang chạy, attendance, registrations, invoices, revenue, payroll proposal, reviews, reports và các capability đang mở. Checklist cuối tháng giúp root duyệt nhanh và giúp branch bước sang kỳ mới không mang nợ dữ liệu.", "Hãy kiểm cả việc quyền có còn phù hợp không. Staff đã nghỉ cần deactivate, payroll đã gửi cần chờ root duyệt, bank account thay đổi cần đối soát, notifications quan trọng cần có lịch sử, certificates cần khớp điều kiện hoàn thành. Thu hồi capability chỉ chặn việc sau này, không xoá dấu vết đã phát sinh.", "Đừng dọn dữ liệu bằng cách xoá hoặc sửa lịch sử cho đẹp số. Cuối tháng cần trung thực để tháng sau vận hành tốt hơn, không phải làm dashboard trông sạch tạm thời.", ["Mở Dashboard cuối tháng và ghi kỳ kiểm soát.", "Soát Attendance, Invoices, Revenue và Reviews.", "Kiểm các màn capability-gated đang được branch dùng.", "Gửi root danh sách việc cần duyệt hoặc khoá trước kỳ mới."], "Một kỳ tháng khép lại tốt là kỳ mà người khác có thể đọc lại và hiểu branch đã làm gì."],
];

for (const [key, slug, title, path, label, screenName, opening, checklist, trap, steps, note] of moreLessons) {
    lessons[key] = lesson({
        slug,
        title,
        path,
        label,
        screenName: screen(screenName),
        purpose: autoPurpose(title, screen(screenName)),
        risk: autoRisk(title),
        vi: viBody(title.vi, opening, checklist, trap, { steps, note }),
    });
}

const quiz = {
    scope: chapterQuiz("Phạm vi chi nhánh", [
        { right: rights.stayInBranch, wrong1: wrong.directUrl, wrong2: wrong.otherBranch, wrong3: wrong.outsideSheet },
        { right: rights.askRoot, wrong1: wrong.directUrl, wrong2: wrong.otherBranch, wrong3: wrong.deleteHistory },
        { right: rights.useVisibleMenu, wrong1: wrong.directUrl, wrong2: wrong.outsideSheet, wrong3: wrong.otherBranch },
        { right: rights.reconcile, wrong1: wrong.outsideSheet, wrong2: wrong.deleteHistory, wrong3: wrong.directUrl },
        { right: rights.askRoot, wrong1: wrong.otherBranch, wrong2: wrong.directUrl, wrong3: wrong.outsideSheet },
        { right: rights.useVisibleMenu, wrong1: wrong.deleteHistory, wrong2: wrong.directUrl, wrong3: wrong.otherBranch },
    ]),
    setup: chapterQuiz("Dựng lớp học", [
        { right: tr("Tạo Program trước rồi gắn Course đúng cấu trúc", "Create Program first, then attach Course correctly", "先创建 Program，再正确关联 Course", "สร้าง Program ก่อนแล้วผูก Course ให้ถูก", "Buat Program dulu lalu hubungkan Course benar", "Cipta Program dahulu kemudian pautkan Course betul"), wrong1: wrong.outsideSheet, wrong2: wrong.otherBranch, wrong3: wrong.directUrl },
        { right: tr("Chỉ publish Course khi nội dung đã sẵn sàng tư vấn", "Publish Course only when ready for advising", "Course 准备好咨询后才 publish", "publish Course เมื่อพร้อมให้คำปรึกษาเท่านั้น", "Publish Course hanya saat siap untuk konsultasi", "Publish Course hanya apabila sedia untuk konsultasi"), wrong1: wrong.outsideSheet, wrong2: wrong.deleteHistory, wrong3: wrong.directUrl },
        { right: tr("Assign giáo viên đã thuộc pool root", "Assign teachers already in the root pool", "分配已在 root 池中的教师", "assign ครูที่อยู่ใน pool root แล้ว", "Assign guru yang sudah ada di pool root", "Assign guru yang sudah ada dalam pool root"), wrong1: tr("Tạo giáo viên mới trong branch", "Create a new teacher in the branch", "在分校新建教师", "สร้างครูใหม่ใน branch", "Membuat guru baru di branch", "Mencipta guru baharu dalam branch"), wrong2: wrong.outsideSheet, wrong3: wrong.otherBranch },
        { right: tr("Kiểm xung đột giáo viên, phòng và thời gian", "Check teacher, room, and time conflicts", "检查教师、教室和时间冲突", "ตรวจครู ห้อง และเวลาไม่ให้ชน", "Cek bentrok guru, ruangan, dan waktu", "Semak konflik guru, bilik dan masa"), wrong1: wrong.outsideSheet, wrong2: wrong.deleteHistory, wrong3: wrong.directUrl },
        { right: rights.reconcile, wrong1: wrong.otherBranch, wrong2: wrong.directUrl, wrong3: wrong.outsideSheet },
        { right: rights.useVisibleMenu, wrong1: wrong.directUrl, wrong2: wrong.otherBranch, wrong3: wrong.deleteHistory },
    ]),
    operations: chapterQuiz("Đăng ký và buổi học", [
        { right: tr("Xác nhận registration sau khi khớp lớp, tiền và học viên", "Confirm registration after class, money, and student match", "班级、金额和学员匹配后确认报名", "ยืนยัน registration หลังชั้น เงิน และนักเรียนตรงกัน", "Konfirmasi registration setelah kelas, uang, dan siswa cocok", "Sahkan registration selepas kelas, wang dan pelajar padan"), wrong1: wrong.outsideSheet, wrong2: wrong.deleteHistory, wrong3: wrong.directUrl },
        { right: tr("Với Students bị ẩn, xin MANAGE_STUDENTS hoặc nhờ root xử lý", "If Students is hidden, ask for MANAGE_STUDENTS or root help", "Students 隐藏时申请 MANAGE_STUDENTS 或请 root 处理", "ถ้า Students ถูกซ่อน ให้ขอ MANAGE_STUDENTS หรือให้ root ช่วย", "Jika Students tersembunyi, minta MANAGE_STUDENTS atau bantuan root", "Jika Students tersembunyi, minta MANAGE_STUDENTS atau bantuan root"), wrong1: wrong.directUrl, wrong2: wrong.otherBranch, wrong3: wrong.outsideSheet },
        { right: tr("Sửa attendance với lý do và căn cứ session", "Correct attendance with reason and session evidence", "带理由和课次依据修正考勤", "แก้ attendance พร้อมเหตุผลและหลักฐาน session", "Koreksi attendance dengan alasan dan bukti session", "Betulkan attendance dengan sebab dan bukti session"), wrong1: wrong.deleteHistory, wrong2: wrong.outsideSheet, wrong3: wrong.otherBranch },
        { right: tr("Quản Events trong phạm vi branch và capacity thật", "Manage Events within branch scope and real capacity", "在分校范围和真实容量内管理 Events", "จัด Events ใน scope branch และ capacity จริง", "Kelola Events dalam scope branch dan kapasitas nyata", "Urus Events dalam skop branch dan kapasiti sebenar"), wrong1: wrong.otherBranch, wrong2: wrong.directUrl, wrong3: wrong.deleteHistory },
        { right: rights.reconcile, wrong1: wrong.outsideSheet, wrong2: wrong.directUrl, wrong3: wrong.otherBranch },
        { right: rights.stayInBranch, wrong1: wrong.otherBranch, wrong2: wrong.deleteHistory, wrong3: wrong.directUrl },
    ]),
    finance: chapterQuiz("Tài chính chi nhánh", [
        { right: tr("Đọc Revenue cùng kỳ, trạng thái và phạm vi branch", "Read Revenue with period, status, and branch scope", "按期间、状态和分校范围读 Revenue", "อ่าน Revenue พร้อมรอบ สถานะ และ scope branch", "Baca Revenue dengan periode, status, dan scope cabang", "Baca Revenue dengan tempoh, status dan skop cawangan"), wrong1: wrong.outsideSheet, wrong2: wrong.otherBranch, wrong3: wrong.directUrl },
        { right: tr("Đối soát Invoice với registration và bằng chứng thanh toán", "Reconcile Invoice with registration and payment evidence", "用报名和付款凭证对账 Invoice", "กระทบยอด Invoice กับ registration และหลักฐานชำระเงิน", "Cocokkan Invoice dengan registration dan bukti pembayaran", "Padankan Invoice dengan registration dan bukti bayaran"), wrong1: wrong.deleteHistory, wrong2: wrong.otherBranch, wrong3: wrong.outsideSheet },
        { right: tr("Chỉ sửa Bank Accounts khi có MANAGE_BANK_ACCOUNTS", "Edit Bank Accounts only with MANAGE_BANK_ACCOUNTS", "仅在拥有 MANAGE_BANK_ACCOUNTS 时修改 Bank Accounts", "แก้ Bank Accounts เฉพาะเมื่อมี MANAGE_BANK_ACCOUNTS", "Edit Bank Accounts hanya dengan MANAGE_BANK_ACCOUNTS", "Edit Bank Accounts hanya dengan MANAGE_BANK_ACCOUNTS"), wrong1: wrong.directUrl, wrong2: wrong.outsideSheet, wrong3: wrong.otherBranch },
        { right: rights.prepareOnly, wrong1: tr("Tự duyệt và chi payroll", "Approve and pay payroll directly", "自行批准并支付 payroll", "อนุมัติและจ่าย payroll เอง", "Menyetujui dan membayar payroll sendiri", "Meluluskan dan membayar payroll sendiri"), wrong2: wrong.deleteHistory, wrong3: wrong.outsideSheet },
        { right: rights.askRoot, wrong1: wrong.directUrl, wrong2: wrong.otherBranch, wrong3: wrong.outsideSheet },
        { right: rights.reconcile, wrong1: wrong.deleteHistory, wrong2: wrong.directUrl, wrong3: wrong.otherBranch },
    ]),
    services: chapterQuiz("Dịch vụ uỷ quyền", [
        { right: tr("Cấp Staff theo role sát công việc khi có MANAGE_STAFF", "Grant Staff by job-fit role with MANAGE_STAFF", "拥有 MANAGE_STAFF 时按岗位授予 Staff", "ให้ Staff ตาม role งานเมื่อมี MANAGE_STAFF", "Berikan Staff sesuai peran kerja dengan MANAGE_STAFF", "Berikan Staff mengikut role kerja dengan MANAGE_STAFF"), wrong1: wrong.directUrl, wrong2: wrong.otherBranch, wrong3: wrong.deleteHistory },
        { right: tr("Dùng Recruitment cho ứng viên, Teacher Assignments cho teacher pool", "Use Recruitment for candidates and Teacher Assignments for teacher pool", "Recruitment 管候选人，Teacher Assignments 管教师池", "ใช้ Recruitment กับผู้สมัคร และ Teacher Assignments กับ teacher pool", "Gunakan Recruitment untuk kandidat dan Teacher Assignments untuk pool guru", "Gunakan Recruitment untuk calon dan Teacher Assignments untuk pool guru"), wrong1: wrong.outsideSheet, wrong2: wrong.otherBranch, wrong3: wrong.directUrl },
        { right: tr("Xử lý MoovPass trong lịch sử thẻ và scan của branch", "Handle MoovPass in branch card and scan history", "在分校卡和扫描历史中处理 MoovPass", "จัด MoovPass ในประวัติบัตรและ scan ของ branch", "Tangani MoovPass pada riwayat kartu dan scan branch", "Urus MoovPass pada sejarah kad dan scan branch"), wrong1: wrong.outsideSheet, wrong2: wrong.deleteHistory, wrong3: wrong.otherBranch },
        { right: rights.classOnly, wrong1: tr("Broadcast toàn chuỗi từ tài khoản branch", "Broadcast to the whole chain from a branch account", "用分校账号广播全链", "broadcast ทั้งเครือข่ายจากบัญชี branch", "Broadcast seluruh chain dari akun branch", "Broadcast seluruh chain daripada akaun branch"), wrong2: wrong.otherBranch, wrong3: wrong.directUrl },
        { right: rights.askRoot, wrong1: wrong.directUrl, wrong2: wrong.outsideSheet, wrong3: wrong.deleteHistory },
        { right: rights.useVisibleMenu, wrong1: wrong.otherBranch, wrong2: wrong.directUrl, wrong3: wrong.outsideSheet },
    ]),
    quality: chapterQuiz("Chất lượng và chứng nhận", [
        { right: tr("Đóng vòng Reviews bằng hành động follow-up rõ chủ sở hữu", "Close Reviews with owned follow-up actions", "用明确负责人和跟进动作闭环 Reviews", "ปิด Reviews ด้วย action follow-up ที่มีเจ้าของ", "Tutup Reviews dengan aksi follow-up berpemilik", "Tutup Reviews dengan tindakan follow-up berpemilik"), wrong1: wrong.deleteHistory, wrong2: wrong.outsideSheet, wrong3: wrong.otherBranch },
        { right: tr("Dùng Reports trong scope branch khi có MANAGE_REPORTS", "Use Reports inside branch scope with MANAGE_REPORTS", "拥有 MANAGE_REPORTS 时在分校范围使用 Reports", "ใช้ Reports ใน scope branch เมื่อมี MANAGE_REPORTS", "Gunakan Reports dalam scope branch dengan MANAGE_REPORTS", "Gunakan Reports dalam skop branch dengan MANAGE_REPORTS"), wrong1: wrong.directUrl, wrong2: wrong.otherBranch, wrong3: wrong.outsideSheet },
        { right: tr("Cấp Certificates khi đủ điều kiện và đúng quyền", "Issue Certificates only when eligible and permitted", "满足条件且有权限时才发 Certificates", "ออก Certificates เมื่อผ่านเงื่อนไขและมีสิทธิ์", "Terbitkan Certificates hanya saat memenuhi syarat dan izin", "Terbitkan Certificates hanya apabila layak dan berizin"), wrong1: wrong.deleteHistory, wrong2: wrong.outsideSheet, wrong3: wrong.otherBranch },
        { right: tr("Tách quyền cấp chứng chỉ và quyền sửa template", "Separate issuing certificates from editing templates", "区分发证权限和模板编辑权限", "แยกสิทธิ์ออกใบรับรองกับแก้ template", "Pisahkan penerbitan sertifikat dari edit template", "Pisahkan penerbitan sijil daripada edit template"), wrong1: wrong.directUrl, wrong2: wrong.outsideSheet, wrong3: wrong.deleteHistory },
        { right: tr("Cuối tháng kiểm dữ liệu thay vì xoá lịch sử", "At month end, check data instead of deleting history", "月末检查数据而不是删除历史", "สิ้นเดือนตรวจข้อมูลแทนการลบประวัติ", "Akhir bulan periksa data, bukan hapus riwayat", "Akhir bulan semak data, bukan padam sejarah"), wrong1: wrong.deleteHistory, wrong2: wrong.otherBranch, wrong3: wrong.directUrl },
        { right: rights.reconcile, wrong1: wrong.outsideSheet, wrong2: wrong.deleteHistory, wrong3: wrong.otherBranch },
    ]),
};

export default {
    role: "PARTNER",
    slug: "moovpark-for-branch-manager",
    title: tr("MoovPark cho quản lý chi nhánh", "MoovPark for branch managers", "面向分校管理者的 MoovPark", "MoovPark สำหรับผู้จัดการสาขา", "MoovPark untuk manajer cabang", "MoovPark untuk pengurus cawangan"),
    summary: tr("Vận hành chi nhánh trong phạm vi được uỷ quyền, từ lớp học, đăng ký, tài chính đến chất lượng.", "Operate a branch within delegated scope, from classes, registrations, finance, to quality.", "在授权范围内运营分校，涵盖班级、报名、财务和质量。", "ดำเนินงานสาขาภายในขอบเขตที่ได้รับมอบหมาย ตั้งแต่ชั้น สมัคร การเงิน ถึงคุณภาพ", "Mengoperasikan cabang dalam scope delegasi, dari kelas, registrasi, finansial, hingga mutu.", "Mengendalikan cawangan dalam skop pewakilan, daripada kelas, pendaftaran, kewangan hingga kualiti."),
    description: tr("Khoá này hướng dẫn PARTNER dùng admin dashboard như quản lý chi nhánh: hiểu ranh giới dữ liệu, nhận biết capability được root uỷ quyền, dựng program/course/class, xử lý đăng ký, đối soát doanh thu, chuẩn bị payroll, vận hành dịch vụ được uỷ quyền và kiểm soát chất lượng cuối tháng.", "This course teaches PARTNER users to run the admin dashboard as branch managers: data boundaries, root-delegated capabilities, program/course/class setup, registrations, revenue reconciliation, payroll preparation, delegated services, and month-end quality controls.", "本课程指导 PARTNER 作为分校管理者使用 admin dashboard：数据边界、root 授权能力、项目/课程/班级设置、报名、收入对账、薪资准备、授权服务和月末质量控制。", "คอร์สนี้สอนผู้ใช้ PARTNER ใช้ admin dashboard ในฐานะผู้จัดการสาขา: ขอบเขตข้อมูล capability ที่ root มอบให้ การตั้ง program/course/class การสมัคร กระทบยอดรายได้ เตรียม payroll บริการที่ได้รับมอบสิทธิ์ และควบคุมคุณภาพสิ้นเดือน", "Kursus ini mengajarkan pengguna PARTNER menjalankan admin dashboard sebagai manajer cabang: batas data, capability dari root, setup program/course/class, registrasi, rekonsiliasi revenue, payroll preparation, layanan delegasi, dan kontrol mutu akhir bulan.", "Kursus ini mengajar pengguna PARTNER menjalankan admin dashboard sebagai pengurus cawangan: sempadan data, capability daripada root, setup program/course/class, pendaftaran, rekonsiliasi revenue, payroll preparation, perkhidmatan delegasi dan kawalan kualiti akhir bulan."),
    chapters: [
        { slug: "partner-branch-scope-and-delegation", title: tr("Khởi động chi nhánh và ranh giới quyền", "Branch startup and permission boundaries", "分校启动与权限边界", "เริ่มสาขาและขอบเขตสิทธิ์", "Awal cabang dan batas izin", "Permulaan cawangan dan batas kebenaran"), lessons: [lessons.l1, lessons.l2, lessons.l3, lessons.l4], quiz: { questions: quiz.scope } },
        { slug: "partner-program-course-class-setup", title: tr("Dựng sản phẩm học và mở lớp", "Learning products and class opening", "学习产品与开班", "ผลิตภัณฑ์การเรียนและเปิดชั้น", "Produk belajar dan pembukaan kelas", "Produk pembelajaran dan pembukaan kelas"), lessons: [lessons.l5, lessons.l6, lessons.l7, lessons.l8], quiz: { questions: quiz.setup } },
        { slug: "partner-registration-student-attendance", title: tr("Đăng ký, học viên và vận hành buổi học", "Registrations, students, and sessions", "报名、学员与课次运营", "สมัคร นักเรียน และ session", "Registrasi, siswa, dan sesi", "Pendaftaran, pelajar dan sesi"), lessons: [lessons.l9, lessons.l10, lessons.l11, lessons.l12], quiz: { questions: quiz.operations } },
        { slug: "partner-revenue-invoices-and-payroll", title: tr("Thu tiền và đối soát tại chi nhánh", "Branch collection and reconciliation", "分校收款与对账", "รับเงินและกระทบยอดสาขา", "Penagihan dan rekonsiliasi cabang", "Kutipan dan rekonsiliasi cawangan"), lessons: [lessons.l13, lessons.l14, lessons.l15, lessons.l16], quiz: { questions: quiz.finance } },
        { slug: "partner-delegated-people-and-services", title: tr("Nguồn lực và dịch vụ được uỷ quyền", "Delegated people and services", "授权人员与服务", "บุคลากรและบริการที่ได้รับมอบสิทธิ์", "SDM dan layanan delegasi", "Orang dan perkhidmatan pewakilan"), lessons: [lessons.l17, lessons.l18, lessons.l19, lessons.l20], quiz: { questions: quiz.services } },
        { slug: "partner-quality-reports-certificates", title: tr("Chất lượng, báo cáo và chứng nhận", "Quality, reports, and certificates", "质量、报表与证书", "คุณภาพ รายงาน และใบรับรอง", "Mutu, reports, dan certificates", "Kualiti, reports dan certificates"), lessons: [lessons.l21, lessons.l22, lessons.l23, lessons.l24], quiz: { questions: quiz.quality } },
    ],
};
