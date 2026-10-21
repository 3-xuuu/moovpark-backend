param(
    [string]$OutputPath = (Join-Path $PSScriptRoot 'seed_academy_partner_courses_quizzes.sql')
)

$ErrorActionPreference = 'Stop'
$utf8 = [Text.UTF8Encoding]::new($false)

function L([string]$vi,[string]$en,[string]$zh,[string]$th,[string]$id,[string]$ms) {
    [ordered]@{vi=$vi;en=$en;zh=$zh;th=$th;id=$id;ms=$ms}
}
function Lit([AllowNull()][string]$value) {
    if ($null -eq $value) { return 'NULL' }
    return "'" + $value.Replace("'", "''") + "'"
}
function J($value) { return (($value | ConvertTo-Json -Compress -Depth 12)) }

$courses = @(
    @{slug='partner-branch-scope-and-delegation';sort=110;min=18;title=(L 'Khởi động chi nhánh và ranh giới quyền' 'Branch setup and permission boundaries' '分校启动与权限边界' 'เริ่มต้นสาขาและขอบเขตสิทธิ์' 'Memulai cabang dan batas izin' 'Memulakan cawangan dan sempadan kebenaran');summary=(L 'Hiểu dữ liệu nào thuộc chi nhánh và vì sao một số menu chỉ xuất hiện khi được uỷ quyền.' 'Understand branch data scope and why delegated menus may be hidden.' '了解分校数据范围，以及为何部分菜单仅在授权后显示。' 'เข้าใจขอบเขตข้อมูลสาขาและเหตุผลที่บางเมนูจะแสดงเมื่อได้รับสิทธิ์เท่านั้น' 'Pahami cakupan data cabang dan alasan menu delegasi dapat tersembunyi.' 'Fahami skop data cawangan dan sebab menu delegasi mungkin tersembunyi.')},
    @{slug='partner-program-course-class-setup';sort=120;min=22;title=(L 'Dựng sản phẩm học và mở lớp' 'Build learning products and open classes' '创建学习产品并开班' 'สร้างผลิตภัณฑ์การเรียนและเปิดชั้นเรียน' 'Membangun produk belajar dan membuka kelas' 'Membina produk pembelajaran dan membuka kelas');summary=(L 'Đi đúng chuỗi Chương trình → Khoá học → Lớp → Lịch và phân công giáo viên.' 'Follow Program → Course → Class → Schedule and assign teachers correctly.' '正确执行“项目→课程→班级→课表”并分配教师。' 'ทำตามลำดับโปรแกรม → คอร์ส → ชั้นเรียน → ตาราง และมอบหมายครูอย่างถูกต้อง' 'Ikuti Program → Kursus → Kelas → Jadwal dan tugaskan guru dengan benar.' 'Ikuti Program → Kursus → Kelas → Jadual dan tugaskan guru dengan betul.')},
    @{slug='partner-registration-student-attendance';sort=130;min=20;title=(L 'Đăng ký, học viên và vận hành buổi học' 'Registrations, students, and session operations' '报名、学员与课次运营' 'การสมัคร นักเรียน และการดำเนินคาบเรียน' 'Pendaftaran, siswa, dan operasi sesi' 'Pendaftaran, pelajar dan operasi sesi');summary=(L 'Nhận đăng ký, xác nhận tiền, quản lý học viên được giao và giữ điểm danh đúng.' 'Process registrations, confirm payments, manage delegated students, and keep attendance accurate.' '处理报名与付款，管理获授权学员并确保考勤准确。' 'จัดการการสมัคร ยืนยันการชำระ ดูแลนักเรียนที่ได้รับสิทธิ์ และรักษาข้อมูลการเข้าเรียนให้ถูกต้อง' 'Proses pendaftaran, konfirmasi pembayaran, kelola siswa yang didelegasikan, dan jaga kehadiran.' 'Proses pendaftaran, sahkan bayaran, urus pelajar yang diwakilkan dan pastikan kehadiran tepat.')},
    @{slug='partner-revenue-invoices-and-payroll';sort=140;min=20;title=(L 'Thu tiền và đối soát tại chi nhánh' 'Branch collections and reconciliation' '分校收款与对账' 'การรับเงินและกระทบยอดของสาขา' 'Penerimaan dan rekonsiliasi cabang' 'Kutipan dan padanan cawangan');summary=(L 'Đọc doanh thu, đối soát hoá đơn, tài khoản nhận tiền và chuẩn bị lương đúng ranh giới.' 'Read revenue, reconcile invoices, manage receiving accounts, and prepare payroll within scope.' '在权限范围内查看收入、核对发票、管理收款账户并准备薪资。' 'อ่านรายได้ กระทบยอดใบแจ้งหนี้ จัดการบัญชีรับเงิน และเตรียมเงินเดือนตามขอบเขต' 'Baca pendapatan, rekonsiliasi faktur, kelola rekening penerimaan, dan siapkan penggajian sesuai cakupan.' 'Baca hasil, padankan invois, urus akaun penerimaan dan sediakan gaji dalam skop.')},
    @{slug='partner-delegated-people-and-services';sort=150;min=20;title=(L 'Nguồn lực và dịch vụ được uỷ quyền' 'Delegated people and services' '获授权的人员与服务' 'บุคลากรและบริการที่ได้รับมอบสิทธิ์' 'Orang dan layanan yang didelegasikan' 'Kakitangan dan perkhidmatan diwakilkan');summary=(L 'Vận hành Staff, Recruitment, MoovPass và Notifications khi root cấp capability.' 'Operate Staff, Recruitment, MoovPass, and Notifications when capabilities are granted.' '在总部授权后运营员工、招聘、MoovPass 与通知。' 'ดำเนินงานพนักงาน การสรรหา MoovPass และการแจ้งเตือนเมื่อศูนย์มอบสิทธิ์' 'Operasikan Staf, Rekrutmen, MoovPass, dan Notifikasi setelah diberi kemampuan.' 'Operasikan Kakitangan, Pengambilan, MoovPass dan Pemberitahuan selepas diberi keupayaan.')},
    @{slug='partner-quality-reports-certificates';sort=160;min=18;title=(L 'Chất lượng, báo cáo và chứng nhận' 'Quality, reports, and certification' '质量、报表与认证' 'คุณภาพ รายงาน และการรับรอง' 'Kualitas, laporan, dan sertifikasi' 'Kualiti, laporan dan pensijilan');summary=(L 'Biến đánh giá thành hành động và dùng Reports, Certificates đúng quyền.' 'Turn reviews into action and use Reports and Certificates within permission boundaries.' '将评价转化为行动，并在权限范围内使用报表和证书。' 'เปลี่ยนรีวิวเป็นการลงมือทำ และใช้รายงานกับใบรับรองตามขอบเขตสิทธิ์' 'Ubah ulasan menjadi tindakan dan gunakan Laporan serta Sertifikat sesuai izin.' 'Tukar ulasan kepada tindakan dan gunakan Laporan serta Sijil mengikut kebenaran.')}
)

$modules = @(
@{c=0;o=1;t=(L 'Phạm vi và quyền' 'Scope and permissions' '范围与权限' 'ขอบเขตและสิทธิ์' 'Cakupan dan izin' 'Skop dan kebenaran')},@{c=0;o=2;t=(L 'Nhịp vận hành' 'Operating rhythm' '运营节奏' 'จังหวะการปฏิบัติงาน' 'Ritme operasional' 'Rentak operasi')},
@{c=1;o=1;t=(L 'Sản phẩm học' 'Learning products' '学习产品' 'ผลิตภัณฑ์การเรียน' 'Produk belajar' 'Produk pembelajaran')},@{c=1;o=2;t=(L 'Lớp và lịch' 'Classes and schedules' '班级与课表' 'ชั้นเรียนและตาราง' 'Kelas dan jadwal' 'Kelas dan jadual')},
@{c=2;o=1;t=(L 'Từ đăng ký đến buổi học' 'From registration to session' '从报名到上课' 'จากการสมัครถึงคาบเรียน' 'Dari pendaftaran ke sesi' 'Daripada pendaftaran ke sesi')},@{c=2;o=2;t=(L 'Dữ liệu học viên' 'Student data' '学员数据' 'ข้อมูลนักเรียน' 'Data siswa' 'Data pelajar')},
@{c=3;o=1;t=(L 'Thu và đối soát' 'Collect and reconcile' '收款与对账' 'รับเงินและกระทบยอด' 'Terima dan rekonsiliasi' 'Kutip dan padankan')},@{c=3;o=2;t=(L 'Ngân hàng và lương' 'Banking and payroll' '银行与薪资' 'ธนาคารและเงินเดือน' 'Perbankan dan penggajian' 'Perbankan dan gaji')},
@{c=4;o=1;t=(L 'Con người được giao' 'Delegated people' '获授权人员' 'บุคลากรที่ได้รับมอบสิทธิ์' 'Orang yang didelegasikan' 'Kakitangan diwakilkan')},@{c=4;o=2;t=(L 'Dịch vụ tại quầy' 'On-site services' '现场服务' 'บริการหน้างาน' 'Layanan di lokasi' 'Perkhidmatan di lokasi')},
@{c=5;o=1;t=(L 'Lắng nghe và đo lường' 'Listen and measure' '倾听与衡量' 'รับฟังและวัดผล' 'Dengar dan ukur' 'Dengar dan ukur')},@{c=5;o=2;t=(L 'Bằng chứng chất lượng' 'Quality evidence' '质量证明' 'หลักฐานคุณภาพ' 'Bukti kualitas' 'Bukti kualiti')}
)

$lessonDefs = @(
@{c=0;m=1;o=1;s='partner-dashboard-and-branch-scope';p='/admin';cap='';t=(L 'Dashboard và phạm vi dữ liệu chi nhánh' 'Dashboard and branch data scope' '仪表板与分校数据范围' 'แดชบอร์ดและขอบเขตข้อมูลสาขา' 'Dashboard dan cakupan data cabang' 'Papan pemuka dan skop data cawangan')},
@{c=0;m=1;o=2;s='partner-understand-delegated-features';p='/admin';cap='';t=(L 'Nhận biết chức năng được uỷ quyền' 'Understand delegated features' '识别获授权功能' 'เข้าใจฟังก์ชันที่ได้รับมอบสิทธิ์' 'Memahami fitur yang didelegasikan' 'Memahami ciri yang diwakilkan')},
@{c=0;m=2;o=1;s='partner-settings-and-translation-review';p='/admin/translation-review';cap='';t=(L 'Cài đặt và duyệt bản dịch' 'Settings and translation review' '设置与翻译审核' 'การตั้งค่าและตรวจคำแปล' 'Pengaturan dan tinjauan terjemahan' 'Tetapan dan semakan terjemahan')},
@{c=0;m=2;o=2;s='partner-operational-day-checklist';p='/admin';cap='';t=(L 'Checklist mở và đóng ngày vận hành' 'Opening and closing checklist' '每日开闭店检查表' 'รายการตรวจเปิดและปิดวัน' 'Daftar buka dan tutup operasional' 'Senarai buka dan tutup operasi')},
@{c=1;m=1;o=1;s='partner-build-program-structure';p='/admin/programs';cap='';t=(L 'Dựng Chương trình đúng cấu trúc' 'Build the correct program structure' '正确构建项目结构' 'สร้างโครงสร้างโปรแกรมที่ถูกต้อง' 'Membangun struktur program yang benar' 'Membina struktur program yang betul')},
@{c=1;m=1;o=2;s='partner-create-and-publish-course';p='/admin/courses';cap='';t=(L 'Tạo và xuất bản Khoá học' 'Create and publish a course' '创建并发布课程' 'สร้างและเผยแพร่คอร์ส' 'Membuat dan menerbitkan kursus' 'Mencipta dan menerbitkan kursus')},
@{c=1;m=2;o=1;s='partner-open-class-and-assign-teacher';p='/admin/classes';cap='';t=(L 'Mở lớp và phân công giáo viên' 'Open a class and assign a teacher' '开班并分配教师' 'เปิดชั้นและมอบหมายครู' 'Membuka kelas dan menugaskan guru' 'Membuka kelas dan menugaskan guru')},
@{c=1;m=2;o=2;s='partner-build-conflict-free-schedule';p='/admin/schedules';cap='';t=(L 'Xếp lịch không trùng' 'Build a conflict-free schedule' '创建无冲突课表' 'จัดตารางไม่ให้ชนกัน' 'Menyusun jadwal tanpa bentrok' 'Menyusun jadual tanpa konflik')},
@{c=2;m=1;o=1;s='partner-process-registration';p='/admin/registrations';cap='';t=(L 'Xử lý đăng ký và thanh toán' 'Process registrations and payments' '处理报名与付款' 'จัดการการสมัครและการชำระ' 'Memproses pendaftaran dan pembayaran' 'Memproses pendaftaran dan bayaran')},
@{c=2;m=1;o=2;s='partner-manage-students-when-delegated';p='/admin/students';cap='MANAGE_STUDENTS';t=(L 'Quản lý học viên khi được uỷ quyền' 'Manage students when delegated' '获授权后管理学员' 'จัดการนักเรียนเมื่อได้รับสิทธิ์' 'Mengelola siswa ketika didelegasikan' 'Mengurus pelajar apabila diwakilkan')},
@{c=2;m=2;o=1;s='partner-record-and-correct-attendance';p='/admin/attendance';cap='';t=(L 'Ghi và sửa điểm danh có dấu vết' 'Record and correct attendance with an audit trail' '记录并可审计地更正考勤' 'บันทึกและแก้ไขการเข้าเรียนแบบตรวจสอบได้' 'Mencatat dan mengoreksi kehadiran dengan jejak audit' 'Merekod dan membetulkan kehadiran dengan jejak audit')},
@{c=2;m=2;o=2;s='partner-run-events';p='/admin/events';cap='';t=(L 'Tổ chức sự kiện tại chi nhánh' 'Run branch events' '举办分校活动' 'จัดกิจกรรมที่สาขา' 'Menjalankan acara cabang' 'Menjalankan acara cawangan')},
@{c=3;m=1;o=1;s='partner-read-branch-revenue';p='/admin/revenue';cap='';t=(L 'Đọc doanh thu chi nhánh' 'Read branch revenue' '查看分校收入' 'อ่านรายได้สาขา' 'Membaca pendapatan cabang' 'Membaca hasil cawangan')},
@{c=3;m=1;o=2;s='partner-reconcile-invoices';p='/admin/invoices';cap='';t=(L 'Đối soát hoá đơn' 'Reconcile invoices' '核对发票' 'กระทบยอดใบแจ้งหนี้' 'Merekonsiliasi faktur' 'Memadankan invois')},
@{c=3;m=2;o=1;s='partner-manage-bank-account-when-delegated';p='/admin/bank-accounts';cap='MANAGE_BANK_ACCOUNTS';t=(L 'Tài khoản ngân hàng khi được uỷ quyền' 'Bank accounts when delegated' '获授权后的银行账户' 'บัญชีธนาคารเมื่อได้รับสิทธิ์' 'Rekening bank ketika didelegasikan' 'Akaun bank apabila diwakilkan')},
@{c=3;m=2;o=2;s='partner-prepare-payroll-for-approval';p='/admin/payroll-prepare';cap='PREPARE_BRANCH_PAYROLL';t=(L 'Chuẩn bị bảng lương để root duyệt' 'Prepare payroll for root approval' '准备薪资供总部审批' 'เตรียมเงินเดือนให้ศูนย์อนุมัติ' 'Menyiapkan penggajian untuk persetujuan pusat' 'Menyediakan gaji untuk kelulusan pusat')},
@{c=4;m=1;o=1;s='partner-manage-staff-when-delegated';p='/admin/staff';cap='MANAGE_STAFF';t=(L 'Quản lý nhân viên khi được uỷ quyền' 'Manage staff when delegated' '获授权后管理员工' 'จัดการพนักงานเมื่อได้รับสิทธิ์' 'Mengelola staf ketika didelegasikan' 'Mengurus kakitangan apabila diwakilkan')},
@{c=4;m=1;o=2;s='partner-recruit-when-delegated';p='/admin/recruitment';cap='MANAGE_RECRUITMENT';t=(L 'Tuyển dụng khi được uỷ quyền' 'Recruit when delegated' '获授权后开展招聘' 'รับสมัครเมื่อได้รับสิทธิ์' 'Merekrut ketika didelegasikan' 'Mengambil pekerja apabila diwakilkan')},
@{c=4;m=2;o=1;s='partner-operate-moovpass-when-delegated';p='/admin/moovpass';cap='MANAGE_MOOVPASS';t=(L 'Vận hành MoovPass khi được uỷ quyền' 'Operate MoovPass when delegated' '获授权后运营 MoovPass' 'ใช้งาน MoovPass เมื่อได้รับสิทธิ์' 'Mengoperasikan MoovPass ketika didelegasikan' 'Mengendalikan MoovPass apabila diwakilkan')},
@{c=4;m=2;o=2;s='partner-send-class-notifications-when-delegated';p='/admin/notifications';cap='MANAGE_NOTIFICATIONS';t=(L 'Gửi thông báo đúng lớp khi được uỷ quyền' 'Send class-scoped notifications when delegated' '获授权后发送班级范围通知' 'ส่งการแจ้งเตือนเฉพาะชั้นเมื่อได้รับสิทธิ์' 'Mengirim notifikasi lingkup kelas ketika didelegasikan' 'Menghantar pemberitahuan skop kelas apabila diwakilkan')},
@{c=5;m=1;o=1;s='partner-read-and-act-on-reviews';p='/admin/reviews';cap='';t=(L 'Đọc đánh giá và đóng vòng phản hồi' 'Read reviews and close the feedback loop' '阅读评价并闭环反馈' 'อ่านรีวิวและปิดวงจรข้อเสนอแนะ' 'Membaca ulasan dan menutup siklus umpan balik' 'Membaca ulasan dan menutup kitaran maklum balas')},
@{c=5;m=1;o=2;s='partner-use-reports-when-delegated';p='/admin/reports';cap='MANAGE_REPORTS';t=(L 'Dùng báo cáo khi được uỷ quyền' 'Use reports when delegated' '获授权后使用报表' 'ใช้รายงานเมื่อได้รับสิทธิ์' 'Menggunakan laporan ketika didelegasikan' 'Menggunakan laporan apabila diwakilkan')},
@{c=5;m=2;o=1;s='partner-issue-certificates-when-delegated';p='/admin/certificates';cap='MANAGE_CERTIFICATES';t=(L 'Cấp chứng chỉ khi được uỷ quyền' 'Issue certificates when delegated' '获授权后颁发证书' 'ออกใบรับรองเมื่อได้รับสิทธิ์' 'Menerbitkan sertifikat ketika didelegasikan' 'Mengeluarkan sijil apabila diwakilkan')},
@{c=5;m=2;o=2;s='partner-month-end-control-checklist';p='/admin';cap='';t=(L 'Checklist kiểm soát cuối tháng' 'Month-end control checklist' '月末控制检查表' 'รายการควบคุมสิ้นเดือน' 'Daftar kontrol akhir bulan' 'Senarai kawalan hujung bulan')}
)

$practice = @{
vi='Mở màn hình thực hành';en='Open practice screen';zh='打开练习页面';th='เปิดหน้าฝึกปฏิบัติ';id='Buka layar praktik';ms='Buka skrin latihan'
}
$contentIntro = @{
vi='Bài này hướng dẫn **{0}** trong đúng phạm vi của chi nhánh đang đăng nhập.'
en='This lesson explains **{0}** within the scope of the signed-in branch.'
zh='本课讲解如何在当前登录分校的范围内完成**{0}**。'
th='บทนี้อธิบาย **{0}** ภายในขอบเขตของสาขาที่เข้าสู่ระบบ'
id='Pelajaran ini menjelaskan **{0}** dalam cakupan cabang yang sedang masuk.'
ms='Pelajaran ini menerangkan **{0}** dalam skop cawangan yang sedang log masuk.'
}
$capNotice = @{
vi='### Điều kiện quyền  Chức năng này cần capability `{0}` do CENTER/COMPLEX cấp. Nếu menu chưa xuất hiện, hãy yêu cầu root cấp quyền; không truy cập URL trực tiếp để vượt quyền.'
en='### Permission requirement  This feature requires `{0}` from CENTER/COMPLEX. If the menu is hidden, ask the root owner to grant it; never use a direct URL to bypass authorization.'
zh='### 权限要求  此功能需要 CENTER/COMPLEX 授予 `{0}`。若菜单未显示，请联系总部授权；不得通过直接网址绕过权限。'
th='### เงื่อนไขสิทธิ์  ฟังก์ชันนี้ต้องได้รับ `{0}` จาก CENTER/COMPLEX หากไม่เห็นเมนู ให้ขอศูนย์มอบสิทธิ์ ห้ามใช้ URL โดยตรงเพื่อข้ามสิทธิ์'
id='### Persyaratan izin  Fitur ini memerlukan `{0}` dari CENTER/COMPLEX. Jika menu tersembunyi, minta root memberikan izin; jangan memakai URL langsung untuk melewati otorisasi.'
ms='### Keperluan kebenaran  Ciri ini memerlukan `{0}` daripada CENTER/COMPLEX. Jika menu tersembunyi, minta root memberikannya; jangan gunakan URL terus untuk memintas kebenaran.'
}
$steps = @{
vi="### Quy trình an toàn  1. Kiểm tra chi nhánh, kỳ dữ liệu và trạng thái. 2. Chỉ nhập dữ liệu có nguồn kiểm chứng. 3. Xem lại kết quả, xung đột và người chịu trách nhiệm. 4. Giữ lịch sử bằng thao tác điều chỉnh.  Khi scope hoặc quyền sai, hãy dừng, ghi bằng chứng và chuyển CENTER/COMPLEX xử lý."
en="### Safe workflow  1. Verify branch, period, and status. 2. Use only verifiable source data. 3. Review results, conflicts, and ownership. 4. Preserve history through adjustments.  When scope or permission is wrong, stop, record evidence, and escalate to CENTER/COMPLEX."
zh="### 安全流程  1. 核对分校、期间和状态。 2. 仅使用可验证的来源数据。 3. 复核结果、冲突和负责人。 4. 通过调整保留历史。  范围或权限错误时，应停止操作、记录证据并提交 CENTER/COMPLEX。"
th="### ขั้นตอนที่ปลอดภัย  1. ตรวจสาขา รอบเวลา และสถานะ 2. ใช้ข้อมูลต้นทางที่ตรวจสอบได้เท่านั้น 3. ตรวจผล ความขัดแย้ง และผู้รับผิดชอบ 4. เก็บประวัติด้วยรายการปรับ  เมื่อขอบเขตหรือสิทธิ์ผิด ให้หยุด บันทึกหลักฐาน และส่งต่อ CENTER/COMPLEX"
id="### Alur aman  1. Periksa cabang, periode, dan status. 2. Gunakan hanya data sumber yang dapat diverifikasi. 3. Tinjau hasil, konflik, dan penanggung jawab. 4. Pertahankan riwayat melalui penyesuaian.  Jika cakupan atau izin salah, berhenti, catat bukti, dan eskalasikan ke CENTER/COMPLEX."
ms="### Aliran selamat  1. Semak cawangan, tempoh dan status. 2. Gunakan hanya data sumber yang boleh disahkan. 3. Semak hasil, konflik dan pemilik. 4. Kekalkan sejarah melalui pelarasan.  Jika skop atau kebenaran salah, berhenti, rekod bukti dan eskalasi kepada CENTER/COMPLEX."
}

$lessons = foreach ($d in $lessonDefs) {
    $content = [ordered]@{}
    foreach ($lang in @('vi','en','zh','th','id','ms')) {
        $body = [string]::Format($contentIntro[$lang], $d.t[$lang]) + "  "
        if ($d.cap) { $body += [string]::Format($capNotice[$lang], $d.cap) + "  " }
        $body += $steps[$lang]
        $content[$lang] = $body
    }
    @{c=$d.c;m=$d.m;o=$d.o;s=$d.s;p=$d.p;t=$d.t;content=$content;practice=$practice}
}

$quizPrompts = @(
    @{q=(L 'Trước khi thao tác, việc đầu tiên cần xác nhận là gì?' 'What must be confirmed before taking action?' '操作前首先应确认什么？' 'ก่อนดำเนินการต้องยืนยันอะไรเป็นอันดับแรก?' 'Apa yang harus dikonfirmasi sebelum bertindak?' 'Apakah yang mesti disahkan sebelum bertindak?'); correct=(L 'Đúng chi nhánh, quyền và kỳ dữ liệu' 'The correct branch, permission, and data period' '正确的分校、权限和数据期间' 'สาขา สิทธิ์ และรอบข้อมูลที่ถูกต้อง' 'Cabang, izin, dan periode data yang benar' 'Cawangan, kebenaran dan tempoh data yang betul')},
    @{q=(L 'Khi menu cần uỷ quyền không xuất hiện, bạn nên làm gì?' 'What should you do when a delegated menu is hidden?' '需要授权的菜单未显示时应怎么办？' 'ควรทำอย่างไรเมื่อเมนูที่ต้องมอบสิทธิ์ไม่แสดง?' 'Apa yang dilakukan saat menu delegasi tersembunyi?' 'Apakah perlu dilakukan apabila menu delegasi tersembunyi?'); correct=(L 'Yêu cầu CENTER/COMPLEX cấp capability' 'Ask CENTER/COMPLEX to grant the capability' '请求 CENTER/COMPLEX 授予 capability' 'ขอ CENTER/COMPLEX มอบ capability' 'Minta CENTER/COMPLEX memberikan capability' 'Minta CENTER/COMPLEX memberikan capability')},
    @{q=(L 'Cách sửa dữ liệu nào giữ được dấu vết kiểm toán?' 'Which correction preserves an audit trail?' '哪种更正方式能保留审计记录？' 'การแก้ไขแบบใดเก็บร่องรอยตรวจสอบ?' 'Koreksi mana yang mempertahankan jejak audit?' 'Pembetulan manakah mengekalkan jejak audit?'); correct=(L 'Tạo điều chỉnh có lý do thay vì xoá lịch sử' 'Create a reasoned adjustment instead of deleting history' '创建带原因的调整，而不是删除历史' 'สร้างรายการปรับพร้อมเหตุผลแทนการลบประวัติ' 'Buat penyesuaian beralasan, bukan menghapus riwayat' 'Cipta pelarasan bersebab, bukan memadam sejarah')},
    @{q=(L 'Dữ liệu PARTNER được giới hạn theo yếu tố nào?' 'What limits PARTNER data scope?' 'PARTNER 数据范围由什么限制？' 'อะไรจำกัดขอบเขตข้อมูลของ PARTNER?' 'Apa yang membatasi cakupan data PARTNER?' 'Apakah yang mengehadkan skop data PARTNER?'); correct=(L 'Chi nhánh gắn với tài khoản đăng nhập' 'The branch attached to the signed-in account' '登录账户所绑定的分校' 'สาขาที่ผูกกับบัญชีที่เข้าสู่ระบบ' 'Cabang yang terhubung ke akun masuk' 'Cawangan yang terikat pada akaun log masuk')},
    @{q=(L 'Trước khi xác nhận thay đổi, cần kiểm tra gì?' 'What should be reviewed before confirming a change?' '确认更改前应检查什么？' 'ควรตรวจอะไร ก่อนยืนยันการเปลี่ยนแปลง?' 'Apa yang ditinjau sebelum mengonfirmasi perubahan?' 'Apakah yang disemak sebelum mengesahkan perubahan?'); correct=(L 'Kết quả, xung đột và người chịu trách nhiệm' 'Results, conflicts, and ownership' '结果、冲突与负责人' 'ผลลัพธ์ ความขัดแย้ง และผู้รับผิดชอบ' 'Hasil, konflik, dan penanggung jawab' 'Hasil, konflik dan pemilik')},
    @{q=(L 'Khi scope không đúng, hành động an toàn là gì?' 'What is the safe action when scope is wrong?' '范围不正确时，安全做法是什么？' 'การกระทำที่ปลอดภัยเมื่อขอบเขตผิดคืออะไร?' 'Apa tindakan aman saat cakupan salah?' 'Apakah tindakan selamat apabila skop salah?'); correct=(L 'Dừng, ghi bằng chứng và chuyển cấp xử lý' 'Stop, record evidence, and escalate' '停止操作、记录证据并升级处理' 'หยุด บันทึกหลักฐาน และส่งต่อ' 'Berhenti, catat bukti, dan eskalasikan' 'Berhenti, rekod bukti dan eskalasi')}
)
$wrong = @(
(L 'Xoá dữ liệu rồi tạo lại' 'Delete the data and recreate it' '删除数据后重建' 'ลบข้อมูลแล้วสร้างใหม่' 'Hapus data lalu buat ulang' 'Padam data kemudian cipta semula'),
(L 'Đi thẳng URL để bỏ qua menu' 'Use a direct URL to bypass the menu' '通过直接网址绕过菜单' 'ใช้ URL โดยตรงเพื่อข้ามเมนู' 'Gunakan URL langsung untuk melewati menu' 'Gunakan URL terus untuk memintas menu'),
(L 'Dùng dữ liệu của chi nhánh khác' 'Use data from another branch' '使用其他分校的数据' 'ใช้ข้อมูลของสาขาอื่น' 'Gunakan data cabang lain' 'Gunakan data cawangan lain')
)

$langs = @('vi','en','zh','th','id','ms')
if($courses.Count-ne 6 -or $modules.Count-ne 12 -or $lessons.Count-ne 24 -or $quizPrompts.Count-ne 6){throw 'PARTNER seed count invariant failed'}
foreach($map in @($courses.title)+@($courses.summary)+@($modules.t)+@($lessons.t)+@($lessons.content)){
 foreach($lang in $langs){if([string]::IsNullOrWhiteSpace($map[$lang])){throw "Missing PARTNER translation: $lang"}}
}
$slugs=@($lessons.s);if(($slugs|Select-Object -Unique).Count-ne 24){throw 'PARTNER lesson slugs must be unique'}

$sql = [Text.StringBuilder]::new()
[void]$sql.AppendLine('-- Generated by Generate-AcademyPartnerSeed.ps1')
[void]$sql.AppendLine('-- PostgreSQL, HeidiSQL-safe, idempotent, offline 6-language seed.')
[void]$sql.AppendLine('-- Creates 6 PARTNER courses, 12 modules, 24 lessons, 6 final quizzes, 36 questions.')
[void]$sql.AppendLine('BEGIN;')
[void]$sql.AppendLine()
[void]$sql.AppendLine('CREATE TEMP TABLE _partner_schema_guard (ready BOOLEAN NOT NULL CHECK (ready)) ON COMMIT DROP;')
[void]$sql.AppendLine("INSERT INTO _partner_schema_guard SELECT to_regclass('academy_courses') IS NOT NULL AND to_regclass('academy_quiz_questions') IS NOT NULL AND EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='academy_quiz_questions' AND column_name='options_i18n');")
[void]$sql.AppendLine()
[void]$sql.AppendLine('CREATE TEMP TABLE _partner_courses (slug TEXT PRIMARY KEY, sort_order INT, estimated_min INT, title TEXT, title_i18n TEXT, summary TEXT, summary_i18n TEXT) ON COMMIT DROP;')
[void]$sql.AppendLine('INSERT INTO _partner_courses VALUES')
for($i=0;$i-lt$courses.Count;$i++){
 $x=$courses[$i];$end=if($i-eq$courses.Count-1){';'}else{','}
 [void]$sql.AppendLine("($(Lit $x.slug),$($x.sort),$($x.min),$(Lit $x.title.vi),$(Lit (J $x.title)),$(Lit $x.summary.vi),$(Lit (J $x.summary)))$end")
}
[void]$sql.AppendLine(@'
INSERT INTO academy_courses AS old (slug,title,title_i18n,summary,summary_i18n,description,description_i18n,audience_roles,level,source_lang,partner_id,is_published,is_mandatory,estimated_min,lesson_count,sort_order,access_mode,created_at,updated_at)
SELECT slug,title,title_i18n,summary,summary_i18n,summary,summary_i18n,'PARTNER','BEGINNER','vi',NULL,TRUE,FALSE,estimated_min,4,sort_order,'ROLE_LOCKED',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM _partner_courses
ON CONFLICT (slug) DO UPDATE SET title=EXCLUDED.title,title_i18n=EXCLUDED.title_i18n,summary=EXCLUDED.summary,summary_i18n=EXCLUDED.summary_i18n,description=EXCLUDED.description,description_i18n=EXCLUDED.description_i18n,audience_roles='PARTNER',level=EXCLUDED.level,source_lang='vi',partner_id=NULL,is_published=TRUE,is_mandatory=FALSE,estimated_min=EXCLUDED.estimated_min,lesson_count=4,sort_order=EXCLUDED.sort_order,access_mode='ROLE_LOCKED',updated_at=CURRENT_TIMESTAMP;
'@
)
[void]$sql.AppendLine('CREATE TEMP TABLE _partner_modules (course_slug TEXT, sort_order INT, title TEXT, title_i18n TEXT) ON COMMIT DROP;')
[void]$sql.AppendLine('INSERT INTO _partner_modules VALUES')
for($i=0;$i-lt$modules.Count;$i++){
 $x=$modules[$i];$end=if($i-eq$modules.Count-1){';'}else{','};$cs=$courses[$x.c].slug
 [void]$sql.AppendLine("($(Lit $cs),$($x.o),$(Lit $x.t.vi),$(Lit (J $x.t)))$end")
}
[void]$sql.AppendLine(@'
UPDATE academy_modules m SET title=s.title,title_i18n=s.title_i18n,updated_at=CURRENT_TIMESTAMP FROM _partner_modules s JOIN academy_courses c ON c.slug=s.course_slug WHERE m.id=(SELECT id FROM academy_modules x WHERE x.course_id=c.id AND x.sort_order=s.sort_order ORDER BY id LIMIT 1);
INSERT INTO academy_modules(course_id,title,title_i18n,sort_order,created_at,updated_at) SELECT c.id,s.title,s.title_i18n,s.sort_order,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM _partner_modules s JOIN academy_courses c ON c.slug=s.course_slug WHERE NOT EXISTS(SELECT 1 FROM academy_modules m WHERE m.course_id=c.id AND m.sort_order=s.sort_order);
'@
)
[void]$sql.AppendLine('CREATE TEMP TABLE _partner_lessons (course_slug TEXT,module_order INT,sort_order INT,slug TEXT,title TEXT,title_i18n TEXT,content TEXT,content_i18n TEXT,path TEXT,practice TEXT,practice_i18n TEXT) ON COMMIT DROP;')
[void]$sql.AppendLine('INSERT INTO _partner_lessons VALUES')
for($i=0;$i-lt$lessons.Count;$i++){
 $x=$lessons[$i];$end=if($i-eq$lessons.Count-1){';'}else{','};$cs=$courses[$x.c].slug
 [void]$sql.AppendLine("($(Lit $cs),$($x.m),$($x.o),$(Lit $x.s),$(Lit $x.t.vi),$(Lit (J $x.t)),$(Lit $x.content.vi),$(Lit (J $x.content)),$(Lit $x.p),$(Lit $x.practice.vi),$(Lit (J $x.practice)))$end")
}
[void]$sql.AppendLine(@'
INSERT INTO academy_lessons AS old(module_id,slug,title,title_i18n,lesson_type,content_html,content_html_i18n,video_url,attachment_id,practice_path,practice_label,practice_label_i18n,duration_sec,is_free_preview,sort_order,created_at,updated_at)
SELECT m.id,s.slug,s.title,s.title_i18n,'ARTICLE',s.content,s.content_i18n,NULL,NULL,s.path,s.practice,s.practice_i18n,300,FALSE,s.sort_order,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM _partner_lessons s JOIN academy_courses c ON c.slug=s.course_slug JOIN academy_modules m ON m.id=(SELECT id FROM academy_modules x WHERE x.course_id=c.id AND x.sort_order=s.module_order ORDER BY id LIMIT 1)
ON CONFLICT(module_id,slug) DO UPDATE SET title=EXCLUDED.title,title_i18n=EXCLUDED.title_i18n,lesson_type='ARTICLE',content_html=EXCLUDED.content_html,content_html_i18n=EXCLUDED.content_html_i18n,practice_path=EXCLUDED.practice_path,practice_label=EXCLUDED.practice_label,practice_label_i18n=EXCLUDED.practice_label_i18n,duration_sec=EXCLUDED.duration_sec,sort_order=EXCLUDED.sort_order,updated_at=CURRENT_TIMESTAMP;
INSERT INTO academy_quizzes AS old(lesson_id,course_id,pass_score,max_attempts,created_at,updated_at) SELECT NULL,c.id,70,0,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM academy_courses c JOIN _partner_courses s ON s.slug=c.slug ON CONFLICT(course_id) DO UPDATE SET lesson_id=NULL,pass_score=70,max_attempts=0,updated_at=CURRENT_TIMESTAMP;
'@
)

[void]$sql.AppendLine('CREATE TEMP TABLE _partner_questions (course_slug TEXT,sort_order INT,question TEXT,question_i18n TEXT,options_json TEXT,options_i18n TEXT,explanation TEXT,explanation_i18n TEXT) ON COMMIT DROP;')
[void]$sql.AppendLine('INSERT INTO _partner_questions VALUES')
$questionRows=@()
foreach($course in $courses){
 for($qi=0;$qi-lt$quizPrompts.Count;$qi++){
  $q=$quizPrompts[$qi];$opts=@();$oi=[ordered]@{}
  $correctKey=@('a','b','c','d')[$qi%4];$wrongIndex=0
  foreach($key in @('a','b','c','d')){
   $text=if($key-eq$correctKey){$q.correct}else{$w=$wrong[$wrongIndex];$wrongIndex++;$w}
   $opts += [ordered]@{key=$key;text=$text.vi;correct=($key-eq$correctKey)}
   $oi["option.$key"]=$text
  }
  $ex=(L 'Đáp án đúng giữ đúng scope, quyền và dấu vết kiểm toán.' 'The correct answer preserves scope, authorization, and the audit trail.' '正确答案符合数据范围、权限和审计记录要求。' 'คำตอบที่ถูกต้องรักษาขอบเขต สิทธิ์ และร่องรอยตรวจสอบ' 'Jawaban benar mempertahankan cakupan, izin, dan jejak audit.' 'Jawapan betul mengekalkan skop, kebenaran dan jejak audit.')
  $questionRows += "($(Lit $course.slug),$($qi+1),$(Lit $q.q.vi),$(Lit (J $q.q)),$(Lit (J $opts)),$(Lit (J $oi)),$(Lit $ex.vi),$(Lit (J $ex)))"
 }
}
for($i=0;$i-lt$questionRows.Count;$i++){[void]$sql.AppendLine($questionRows[$i]+$(if($i-eq$questionRows.Count-1){';'}else{','}))}
[void]$sql.AppendLine(@'
UPDATE academy_quiz_questions q SET question=s.question,question_i18n=s.question_i18n,options_json=s.options_json,options_i18n=s.options_i18n,explanation=s.explanation,explanation_i18n=s.explanation_i18n,updated_at=CURRENT_TIMESTAMP FROM _partner_questions s JOIN academy_courses c ON c.slug=s.course_slug JOIN academy_quizzes z ON z.course_id=c.id WHERE q.id=(SELECT id FROM academy_quiz_questions x WHERE x.quiz_id=z.id AND x.sort_order=s.sort_order ORDER BY id LIMIT 1);
INSERT INTO academy_quiz_questions(quiz_id,question,question_i18n,options_json,options_i18n,explanation,explanation_i18n,sort_order,created_at,updated_at) SELECT z.id,s.question,s.question_i18n,s.options_json,s.options_i18n,s.explanation,s.explanation_i18n,s.sort_order,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM _partner_questions s JOIN academy_courses c ON c.slug=s.course_slug JOIN academy_quizzes z ON z.course_id=c.id WHERE NOT EXISTS(SELECT 1 FROM academy_quiz_questions q WHERE q.quiz_id=z.id AND q.sort_order=s.sort_order);

CREATE TEMP TABLE _partner_verify(courses INT CHECK(courses=6),modules INT CHECK(modules=12),lessons INT CHECK(lessons=24),quizzes INT CHECK(quizzes=6),questions INT CHECK(questions=36),invalid_i18n INT CHECK(invalid_i18n=0)) ON COMMIT DROP;
INSERT INTO _partner_verify
WITH bad AS (
 SELECT 'c'||c.id ref FROM academy_courses c JOIN _partner_courses s ON s.slug=c.slug WHERE NOT(c.title_i18n::jsonb ?& ARRAY['vi','en','zh','th','id','ms']) OR NOT(c.summary_i18n::jsonb ?& ARRAY['vi','en','zh','th','id','ms']) OR NOT(c.description_i18n::jsonb ?& ARRAY['vi','en','zh','th','id','ms'])
 UNION ALL SELECT 'm'||m.id FROM academy_modules m JOIN academy_courses c ON c.id=m.course_id JOIN _partner_courses s ON s.slug=c.slug WHERE NOT(m.title_i18n::jsonb ?& ARRAY['vi','en','zh','th','id','ms'])
 UNION ALL SELECT 'l'||l.id FROM academy_lessons l JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN _partner_courses s ON s.slug=c.slug WHERE NOT(l.title_i18n::jsonb ?& ARRAY['vi','en','zh','th','id','ms']) OR NOT(l.content_html_i18n::jsonb ?& ARRAY['vi','en','zh','th','id','ms']) OR NOT(l.practice_label_i18n::jsonb ?& ARRAY['vi','en','zh','th','id','ms'])
 UNION ALL SELECT 'q'||q.id FROM academy_quiz_questions q JOIN academy_quizzes z ON z.id=q.quiz_id JOIN academy_courses c ON c.id=z.course_id JOIN _partner_courses s ON s.slug=c.slug WHERE NOT(q.question_i18n::jsonb ?& ARRAY['vi','en','zh','th','id','ms']) OR NOT(q.explanation_i18n::jsonb ?& ARRAY['vi','en','zh','th','id','ms']) OR EXISTS(SELECT 1 FROM jsonb_each(q.options_i18n::jsonb) e WHERE NOT(e.value ?& ARRAY['vi','en','zh','th','id','ms']))
)
SELECT (SELECT COUNT(*) FROM academy_courses c JOIN _partner_courses s ON s.slug=c.slug),(SELECT COUNT(*) FROM academy_modules m JOIN academy_courses c ON c.id=m.course_id JOIN _partner_courses s ON s.slug=c.slug),(SELECT COUNT(*) FROM academy_lessons l JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN _partner_courses s ON s.slug=c.slug),(SELECT COUNT(*) FROM academy_quizzes z JOIN academy_courses c ON c.id=z.course_id JOIN _partner_courses s ON s.slug=c.slug WHERE z.lesson_id IS NULL),(SELECT COUNT(*) FROM academy_quiz_questions q JOIN academy_quizzes z ON z.id=q.quiz_id JOIN academy_courses c ON c.id=z.course_id JOIN _partner_courses s ON s.slug=c.slug),(SELECT COUNT(*) FROM bad);
SELECT 'Academy PARTNER seed OK' status,courses,modules,lessons,quizzes,questions,invalid_i18n FROM _partner_verify;
COMMIT;
'@
)

[IO.File]::WriteAllText($OutputPath,$sql.ToString(),$utf8)
Write-Host "Generated $OutputPath"
Write-Host "courses=$($courses.Count), modules=$($modules.Count), lessons=$($lessons.Count), questions=$($questionRows.Count)"
