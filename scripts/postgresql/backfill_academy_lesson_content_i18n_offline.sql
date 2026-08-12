-- Offline Academy lesson content translations (23 lessons x 5 target languages).
-- PostgreSQL / HeidiSQL safe: no dollar quoting, no parsing of existing JSON.
-- Source language: vi. Target languages: en, zh, th, id, ms.
BEGIN;

CREATE TEMP TABLE _academy_content_i18n (
    slug TEXT PRIMARY KEY,
    en TEXT NOT NULL,
    zh TEXT NOT NULL,
    th TEXT NOT NULL,
    id_lang TEXT NOT NULL,
    ms TEXT NOT NULL
) ON COMMIT DROP;

CREATE TEMP TABLE _academy_lesson_metadata_i18n (
    slug TEXT PRIMARY KEY,
    title_i18n JSONB NOT NULL,
    practice_label_i18n JSONB NOT NULL
) ON COMMIT DROP;

INSERT INTO _academy_lesson_metadata_i18n (slug, title_i18n, practice_label_i18n) VALUES
('why-you-dont-see-classes-menu', jsonb_build_object('vi','Vì sao bạn không thấy màn Lớp học','en','Why you do not see the Classes screen','zh','为什么您看不到班级页面','th','ทำไมคุณจึงไม่เห็นหน้าชั้นเรียน','id','Mengapa Anda tidak melihat layar Kelas','ms','Mengapa anda tidak melihat skrin Kelas'), jsonb_build_object('vi','Mở Dashboard','en','Open Dashboard','zh','打开仪表板','th','เปิดแดชบอร์ด','id','Buka Dashboard','ms','Buka Papan Pemuka')),
('reading-the-chain-dashboard', jsonb_build_object('vi','Đọc dashboard chuỗi','en','Read the chain dashboard','zh','阅读连锁仪表板','th','อ่านแดชบอร์ดเครือข่าย','id','Membaca dashboard jaringan','ms','Membaca papan pemuka rangkaian'), jsonb_build_object('vi','Mở Dashboard','en','Open Dashboard','zh','打开仪表板','th','เปิดแดชบอร์ด','id','Buka Dashboard','ms','Buka Papan Pemuka')),
('opening-a-new-branch', jsonb_build_object('vi','Mở chi nhánh mới','en','Open a new branch','zh','开设新分校','th','เปิดสาขาใหม่','id','Membuka cabang baru','ms','Membuka cawangan baharu'), jsonb_build_object('vi','Mở màn Chi nhánh','en','Open Branches','zh','打开分校页面','th','เปิดหน้าสาขา','id','Buka layar Cabang','ms','Buka skrin Cawangan')),
('delegating-modules-to-branches', jsonb_build_object('vi','Uỷ quyền từng phần cho chi nhánh','en','Delegate capabilities to branches','zh','向分校逐项授权','th','มอบสิทธิ์แต่ละส่วนให้สาขา','id','Delegasikan kemampuan ke cabang','ms','Wakilkan keupayaan kepada cawangan'), jsonb_build_object('vi','Mở cấu hình chi nhánh','en','Open branch settings','zh','打开分校设置','th','เปิดการตั้งค่าสาขา','id','Buka pengaturan cabang','ms','Buka tetapan cawangan')),
('teachers-and-students-belong-to-chain', jsonb_build_object('vi','Giáo viên và học viên thuộc chuỗi, không thuộc chi nhánh','en','Teachers and students belong to the chain','zh','教师和学员属于整个连锁','th','ครูและนักเรียนเป็นของทั้งเครือข่าย','id','Guru dan siswa milik jaringan','ms','Guru dan pelajar milik rangkaian'), jsonb_build_object('vi','Mở màn Giáo viên','en','Open Teachers','zh','打开教师页面','th','เปิดหน้าครู','id','Buka layar Guru','ms','Buka skrin Guru')),
('six-staff-roles', jsonb_build_object('vi','Sáu vai trò nhân viên, chọn cái nào','en','Six staff roles: which one to choose','zh','六种员工角色：如何选择','th','หกบทบาทพนักงาน: ควรเลือกแบบใด','id','Enam peran staf: mana yang dipilih','ms','Enam peranan kakitangan: yang mana dipilih'), jsonb_build_object('vi','Mở màn Nhân viên','en','Open Staff','zh','打开员工页面','th','เปิดหน้าพนักงาน','id','Buka layar Staf','ms','Buka skrin Kakitangan')),
('recruiting-via-moovpark-channel', jsonb_build_object('vi','Tuyển dụng qua kênh tuyển dụng MoovPark','en','Recruit through the MoovPark channel','zh','通过 MoovPark 渠道招聘','th','รับสมัครผ่านช่องทาง MoovPark','id','Rekrut melalui kanal MoovPark','ms','Ambil pekerja melalui saluran MoovPark'), jsonb_build_object('vi','Mở màn Tuyển dụng','en','Open Recruitment','zh','打开招聘页面','th','เปิดหน้าการสรรหา','id','Buka layar Rekrutmen','ms','Buka skrin Pengambilan')),
('self-authored-training-materials', jsonb_build_object('vi','Tự soạn tài liệu đào tạo cho nhân sự','en','Create your own staff training materials','zh','编写员工培训材料','th','สร้างสื่ออบรมพนักงาน','id','Buat materi pelatihan staf','ms','Cipta bahan latihan kakitangan'), jsonb_build_object('vi','Mở Academy nội bộ','en','Open internal Academy','zh','打开内部 Academy','th','เปิด Academy ภายใน','id','Buka Academy internal','ms','Buka Academy dalaman')),
('where-attendance-numbers-come-from', jsonb_build_object('vi','Số điểm danh hình thành từ đâu','en','Where attendance numbers come from','zh','考勤数字的来源','th','ที่มาของตัวเลขการเข้าเรียน','id','Asal angka kehadiran','ms','Asal angka kehadiran'), jsonb_build_object('vi','Mở màn Điểm danh','en','Open Attendance','zh','打开考勤页面','th','เปิดหน้าการเข้าเรียน','id','Buka layar Kehadiran','ms','Buka skrin Kehadiran')),
('four-attendance-report-tabs', jsonb_build_object('vi','Bốn tab báo cáo điểm danh','en','Four attendance report tabs','zh','四个考勤报表标签','th','สี่แท็บรายงานการเข้าเรียน','id','Empat tab laporan kehadiran','ms','Empat tab laporan kehadiran'), jsonb_build_object('vi','Mở báo cáo Điểm danh','en','Open Attendance reports','zh','打开考勤报表','th','เปิดรายงานการเข้าเรียน','id','Buka laporan Kehadiran','ms','Buka laporan Kehadiran')),
('where-moovpass-credits-come-from', jsonb_build_object('vi','Lượt MoovPass đến từ đâu','en','Where MoovPass credits come from','zh','MoovPass 点数的来源','th','ที่มาของเครดิต MoovPass','id','Asal kredit MoovPass','ms','Asal kredit MoovPass'), jsonb_build_object('vi','Mở màn MoovPass','en','Open MoovPass','zh','打开 MoovPass','th','เปิด MoovPass','id','Buka MoovPass','ms','Buka MoovPass')),
('three-common-gate-scan-issues', jsonb_build_object('vi','Ba sự cố quét cổng hay gặp','en','Three common gate-scan issues','zh','三种常见闸机扫码问题','th','สามปัญหาการสแกนประตูที่พบบ่อย','id','Tiga masalah pemindaian gerbang','ms','Tiga masalah imbasan pintu'), jsonb_build_object('vi','Xem lịch sử quét','en','View scan history','zh','查看扫码历史','th','ดูประวัติการสแกน','id','Lihat riwayat pemindaian','ms','Lihat sejarah imbasan')),
('chain-bank-accounts', jsonb_build_object('vi','Tài khoản ngân hàng của chuỗi','en','Chain bank accounts','zh','连锁银行账户','th','บัญชีธนาคารของเครือข่าย','id','Rekening bank jaringan','ms','Akaun bank rangkaian'), jsonb_build_object('vi','Mở màn Tài khoản ngân hàng','en','Open Bank Accounts','zh','打开银行账户页面','th','เปิดหน้าบัญชีธนาคาร','id','Buka layar Rekening Bank','ms','Buka skrin Akaun Bank')),
('two-types-of-invoices', jsonb_build_object('vi','Hai loại hoá đơn, đừng đọc nhầm','en','Two invoice types: do not confuse them','zh','两类发票，请勿混淆','th','ใบแจ้งหนี้สองประเภท อย่าสับสน','id','Dua jenis faktur: jangan tertukar','ms','Dua jenis invois: jangan keliru'), jsonb_build_object('vi','Mở màn Hoá đơn','en','Open Invoices','zh','打开发票页面','th','เปิดหน้าใบแจ้งหนี้','id','Buka layar Faktur','ms','Buka skrin Invois')),
('branch-payroll-preparation-and-root-approval', jsonb_build_object('vi','Chi nhánh chuẩn bị dữ liệu lương, trung tâm duyệt và chi','en','Branches prepare payroll; the center approves and pays','zh','分校准备薪资，中心审批并支付','th','สาขาเตรียมเงินเดือน ศูนย์อนุมัติและจ่าย','id','Cabang menyiapkan gaji; pusat menyetujui dan membayar','ms','Cawangan menyediakan gaji; pusat meluluskan dan membayar'), jsonb_build_object('vi','Mở màn Bảng lương','en','Open Payroll','zh','打开薪资页面','th','เปิดหน้าเงินเดือน','id','Buka layar Penggajian','ms','Buka skrin Gaji')),
('reading-chainwide-revenue', jsonb_build_object('vi','Đọc doanh thu toàn chuỗi','en','Read chain-wide revenue','zh','阅读全连锁收入','th','อ่านรายได้ทั้งเครือข่าย','id','Membaca pendapatan seluruh jaringan','ms','Membaca hasil seluruh rangkaian'), jsonb_build_object('vi','Mở màn Doanh thu','en','Open Revenue','zh','打开收入页面','th','เปิดหน้ารายได้','id','Buka layar Pendapatan','ms','Buka skrin Hasil')),
('limits-and-upgrades', jsonb_build_object('vi','Hạn mức, nâng gói và giới thiệu đối tác','en','Limits, upgrades, and partner referrals','zh','限额、升级与合作伙伴推荐','th','ขีดจำกัด การอัปเกรด และการแนะนำพันธมิตร','id','Batas, peningkatan paket, dan referensi mitra','ms','Had, naik taraf dan rujukan rakan kongsi'), jsonb_build_object('vi','Mở màn Gói cước','en','Open Plans','zh','打开套餐页面','th','เปิดหน้าแพ็กเกจ','id','Buka layar Paket','ms','Buka skrin Pelan')),
('inbox-where-every-request-lands', jsonb_build_object('vi','Inbox: nơi mọi yêu cầu đổ về','en','Inbox: where every request arrives','zh','Inbox：所有请求的入口','th','Inbox: จุดรวมทุกคำขอ','id','Inbox: tempat semua permintaan masuk','ms','Inbox: tempat semua permintaan masuk'), jsonb_build_object('vi','Mở Inbox','en','Open Inbox','zh','打开 Inbox','th','เปิด Inbox','id','Buka Inbox','ms','Buka Inbox')),
('banner-and-moov-ai', jsonb_build_object('vi','Banner và trợ lý Moov AI','en','Banner and the Moov AI assistant','zh','Banner 与 Moov AI 助手','th','Banner และผู้ช่วย Moov AI','id','Banner dan asisten Moov AI','ms','Banner dan pembantu Moov AI'), jsonb_build_object('vi','Mở Moov AI','en','Open Moov AI','zh','打开 Moov AI','th','เปิด Moov AI','id','Buka Moov AI','ms','Buka Moov AI')),
('sending-notifications-to-the-right-people', jsonb_build_object('vi','Gửi thông báo đúng người','en','Send notifications to the right people','zh','向正确对象发送通知','th','ส่งการแจ้งเตือนไปยังคนที่ถูกต้อง','id','Kirim notifikasi kepada orang yang tepat','ms','Hantar pemberitahuan kepada orang yang betul'), jsonb_build_object('vi','Mở màn Thông báo','en','Open Notifications','zh','打开通知页面','th','เปิดหน้าการแจ้งเตือน','id','Buka layar Notifikasi','ms','Buka skrin Pemberitahuan')),
('building-the-report-template', jsonb_build_object('vi','Dựng mẫu báo cáo học tập','en','Build a learning report template','zh','创建学习报表模板','th','สร้างแม่แบบรายงานการเรียนรู้','id','Buat templat laporan pembelajaran','ms','Bina templat laporan pembelajaran'), jsonb_build_object('vi','Mở màn Báo cáo','en','Open Reports','zh','打开报表页面','th','เปิดหน้ารายงาน','id','Buka layar Laporan','ms','Buka skrin Laporan')),
('course-completion-certificate', jsonb_build_object('vi','Chứng chỉ cuối khoá','en','Course completion certificate','zh','结课证书','th','ใบรับรองจบหลักสูตร','id','Sertifikat penyelesaian kursus','ms','Sijil tamat kursus'), jsonb_build_object('vi','Mở màn Chứng chỉ','en','Open Certificates','zh','打开证书页面','th','เปิดหน้าใบรับรอง','id','Buka layar Sertifikat','ms','Buka skrin Sijil')),
('reading-reviews-and-feedback', jsonb_build_object('vi','Đọc đánh giá và phản hồi','en','Read reviews and feedback','zh','阅读评价与反馈','th','อ่านรีวิวและข้อเสนอแนะ','id','Membaca ulasan dan masukan','ms','Membaca ulasan dan maklum balas'), jsonb_build_object('vi','Mở màn Đánh giá','en','Open Reviews','zh','打开评价页面','th','เปิดหน้ารีวิว','id','Buka layar Ulasan','ms','Buka skrin Ulasan'));

INSERT INTO _academy_content_i18n (slug, en, zh, th, id_lang, ms) VALUES
('why-you-dont-see-classes-menu',
'## The center manages; branches teach

The Center Owner manages the whole chain, while daily teaching happens at branches. Programs, courses, classes, schedules, enrollments, and teacher assignments therefore belong to branch accounts. This is intentional, not a missing permission.

### Your responsibilities
- Open branches and issue manager accounts.
- Manage shared teachers, students, recruitment, finance, reports, and communications.

### Branch responsibilities
- Build programs and classes, schedule sessions, enroll students, assign teachers, and record attendance.

Even a one-location center should create one branch. Use that branch manager account when performing branch operations.',
'## 中心负责管理，分校负责教学

中心负责人管理整个连锁体系，日常教学则在分校进行。因此，课程体系、课程、班级、课表、报名和教师分配都属于分校账户。这是系统设计，并非缺少权限。

### 中心的职责
- 开设分校并创建管理账户。
- 管理共享教师、学员、招聘、财务、报表和沟通。

### 分校的职责
- 创建课程和班级、安排课表、办理报名、分配教师并记录考勤。

即使只有一个校区，也应创建一个分校；处理分校业务时请使用该分校的管理账户。',
'## ศูนย์บริหาร ส่วนสาขาจัดการเรียนการสอน

เจ้าของศูนย์ดูแลทั้งเครือข่าย ส่วนการสอนประจำวันเกิดขึ้นที่สาขา ดังนั้นหลักสูตร คอร์ส ชั้นเรียน ตารางเรียน การสมัคร และการมอบหมายครูจึงอยู่ในบัญชีสาขา นี่คือการออกแบบของระบบ ไม่ใช่สิทธิ์ที่หายไป

### หน้าที่ของศูนย์
- เปิดสาขาและสร้างบัญชีผู้จัดการ
- ดูแลครู นักเรียน การสรรหา การเงิน รายงาน และการสื่อสารร่วมกัน

### หน้าที่ของสาขา
- สร้างคอร์สและชั้นเรียน จัดตาราง รับสมัคร มอบหมายครู และบันทึกการเข้าเรียน

แม้มีสถานที่เดียวก็ควรสร้างหนึ่งสาขา และใช้บัญชีผู้จัดการสาขาเมื่อต้องทำงานระดับสาขา',
'## Pusat mengelola, cabang mengajar

Pemilik Pusat mengelola seluruh jaringan, sedangkan kegiatan belajar harian berlangsung di cabang. Karena itu program, kursus, kelas, jadwal, pendaftaran, dan penugasan guru berada pada akun cabang. Ini memang desain sistem, bukan kekurangan izin.

### Tugas pusat
- Membuka cabang dan membuat akun pengelola.
- Mengelola guru, siswa, rekrutmen, keuangan, laporan, dan komunikasi bersama.

### Tugas cabang
- Membuat kursus dan kelas, menyusun jadwal, menerima pendaftaran, menugaskan guru, dan mencatat kehadiran.

Walau hanya punya satu lokasi, tetap buat satu cabang dan gunakan akun pengelolanya untuk operasi cabang.',
'## Pusat mengurus, cawangan mengajar

Pemilik Pusat mengurus seluruh rangkaian, manakala pengajaran harian berlaku di cawangan. Oleh itu program, kursus, kelas, jadual, pendaftaran dan penugasan guru berada dalam akaun cawangan. Ini reka bentuk sistem, bukan kekurangan kebenaran.

### Tugas pusat
- Membuka cawangan dan menyediakan akaun pengurus.
- Mengurus guru, pelajar, pengambilan, kewangan, laporan dan komunikasi bersama.

### Tugas cawangan
- Membina kursus dan kelas, menyusun jadual, menerima pendaftaran, menugaskan guru dan merekod kehadiran.

Walaupun hanya satu lokasi, tetap cipta satu cawangan dan gunakan akaun pengurusnya untuk operasi cawangan.'),
('reading-the-chain-dashboard',
'## Dashboard numbers are chain totals

Center dashboards aggregate the root center and all child branches. A branch sees only its own data; scope comes from the signed-in account, not a screen filter.

When a number looks unusual, check newly opened branches, branches that stopped entering data, and the relationship between revenue and attendance. Use the dashboard for a quick daily view; use Reports, Attendance, or Revenue when you need period and branch filters.',
'## 仪表板显示全连锁汇总

中心仪表板汇总总部及所有下属分校的数据。分校只能看到自己的数据；数据范围由登录账户决定，而不是页面筛选器。

数字异常时，请检查新开分校、停止录入数据的分校，以及收入与出勤率是否匹配。仪表板适合每日快速查看；需要按时期或分校筛选时，请使用报表、考勤或收入页面。',
'## ตัวเลขบนแดชบอร์ดคือยอดรวมทั้งเครือข่าย

แดชบอร์ดของศูนย์รวมข้อมูลจากศูนย์หลักและทุกสาขา แต่ละสาขาเห็นเฉพาะข้อมูลของตน ขอบเขตข้อมูลมาจากบัญชีที่เข้าสู่ระบบ ไม่ใช่ตัวกรองบนหน้าจอ

หากตัวเลขผิดปกติ ให้ตรวจสาขาที่เพิ่งเปิด สาขาที่หยุดบันทึกข้อมูล และความสัมพันธ์ระหว่างรายได้กับการเข้าเรียน ใช้แดชบอร์ดเพื่อดูภาพรวมรายวัน และใช้รายงาน การเข้าเรียน หรือรายได้เมื่อต้องกรองตามช่วงเวลาและสาขา',
'## Angka dashboard adalah total jaringan

Dashboard pusat menggabungkan data pusat utama dan semua cabang. Cabang hanya melihat datanya sendiri; cakupan ditentukan oleh akun yang masuk, bukan filter layar.

Jika angka terlihat janggal, periksa cabang baru, cabang yang berhenti memasukkan data, serta hubungan pendapatan dan kehadiran. Gunakan dashboard untuk tinjauan harian; gunakan Laporan, Kehadiran, atau Pendapatan untuk filter periode dan cabang.',
'## Angka papan pemuka ialah jumlah seluruh rangkaian

Papan pemuka pusat menggabungkan data pusat induk dan semua cawangan. Cawangan hanya melihat datanya sendiri; skop ditentukan oleh akaun yang log masuk, bukan penapis skrin.

Jika angka kelihatan pelik, semak cawangan baharu, cawangan yang berhenti memasukkan data, serta hubungan hasil dengan kehadiran. Gunakan papan pemuka untuk gambaran harian; gunakan Laporan, Kehadiran atau Hasil bagi penapisan tempoh dan cawangan.'),
('opening-a-new-branch',
'## Open a branch in the correct order

1. Create the branch with its name and address.
2. Issue a branch manager account so someone can create programs and classes.
3. Grant only the self-management permissions that branch needs.

Branch count is limited by the subscription. Do not delete a branch that already owns enrollment, payment, attendance, or student history. Stop new enrollments and close classes while retaining the record for audit and lookup.',
'## 按正确顺序开设分校

1. 创建分校并填写名称和地址。
2. 创建分校管理员账户，以便有人建立课程和班级。
3. 只授予该分校需要的自主管理权限。

可开设的分校数量受订阅套餐限制。不要删除已有报名、付款、考勤或学员历史的分校。应停止新报名并关闭班级，同时保留记录供审计和查询。',
'## เปิดสาขาตามลำดับที่ถูกต้อง

1. สร้างสาขาพร้อมชื่อและที่อยู่
2. ออกบัญชีผู้จัดการสาขาเพื่อให้มีผู้สร้างหลักสูตรและชั้นเรียน
3. มอบเฉพาะสิทธิ์การจัดการตนเองที่สาขาจำเป็นต้องใช้

จำนวนสาขาถูกจำกัดตามแพ็กเกจ อย่าลบสาขาที่มีประวัติการสมัคร ชำระเงิน เข้าเรียน หรือนักเรียนแล้ว ให้หยุดรับสมัครใหม่และปิดชั้นเรียน แต่เก็บข้อมูลไว้ตรวจสอบย้อนหลัง',
'## Buka cabang dengan urutan yang benar

1. Buat cabang beserta nama dan alamatnya.
2. Terbitkan akun pengelola cabang agar ada yang dapat membuat program dan kelas.
3. Berikan hanya izin pengelolaan mandiri yang diperlukan.

Jumlah cabang dibatasi paket langganan. Jangan hapus cabang yang sudah memiliki riwayat pendaftaran, pembayaran, kehadiran, atau siswa. Hentikan pendaftaran baru dan tutup kelas, tetapi simpan catatannya untuk audit.',
'## Buka cawangan mengikut urutan yang betul

1. Cipta cawangan bersama nama dan alamatnya.
2. Sediakan akaun pengurus cawangan supaya program dan kelas boleh diwujudkan.
3. Berikan hanya kebenaran pengurusan kendiri yang diperlukan.

Bilangan cawangan dihadkan oleh pelan langganan. Jangan padam cawangan yang mempunyai sejarah pendaftaran, bayaran, kehadiran atau pelajar. Hentikan pendaftaran baharu dan tutup kelas, tetapi simpan rekod untuk audit.'),
('delegating-modules-to-branches',
'## Delegate one capability at a time

Shared resources default to the root center. Grant each branch only the capabilities it is ready to manage: staff, students, MoovPass, certificates, reports, bank accounts, notifications, recruitment, or payroll.

Start with lower-risk student and reporting access, then staff and recruitment. Delegate bank accounts, notifications, and payroll only with a named owner and an audit process. Revoking a permission hides the feature and blocks future actions; it must not erase historical data.',
'## 逐项授权，而不是一次全部开放

共享资源默认由总部管理。应根据分校的成熟度，逐项授权员工、学员、MoovPass、证书、报表、银行账户、通知、招聘或薪资功能。

先开放风险较低的学员和报表，再开放员工与招聘。银行账户、通知和薪资只有在明确负责人及审计流程后才授权。撤销权限应隐藏功能并阻止后续操作，但不能删除历史数据。',
'## มอบสิทธิ์ทีละความสามารถ

ทรัพยากรร่วมถูกดูแลโดยศูนย์หลักเป็นค่าเริ่มต้น ให้แต่ละสาขาเฉพาะสิ่งที่พร้อมจัดการ เช่น พนักงาน นักเรียน MoovPass ใบรับรอง รายงาน บัญชีธนาคาร การแจ้งเตือน การสรรหา หรือเงินเดือน

เริ่มจากนักเรียนและรายงานที่มีความเสี่ยงต่ำ แล้วจึงพนักงานและการสรรหา บัญชีธนาคาร การแจ้งเตือน และเงินเดือนควรเปิดเมื่อมีผู้รับผิดชอบและกระบวนการตรวจสอบ การถอนสิทธิ์ต้องซ่อนฟังก์ชันและหยุดการทำงานใหม่ แต่ไม่ลบประวัติ',
'## Delegasikan satu kemampuan setiap kali

Sumber daya bersama secara bawaan dikelola pusat utama. Berikan tiap cabang hanya kemampuan yang siap dikelola: staf, siswa, MoovPass, sertifikat, laporan, rekening bank, notifikasi, rekrutmen, atau penggajian.

Mulai dari siswa dan laporan yang berisiko rendah, lalu staf dan rekrutmen. Rekening bank, notifikasi, dan penggajian hanya diberikan jika ada penanggung jawab dan proses audit. Pencabutan izin harus menyembunyikan fitur dan mencegah tindakan baru, bukan menghapus riwayat.',
'## Wakilkan satu keupayaan pada satu masa

Sumber dikongsi secara lalai diurus pusat induk. Berikan setiap cawangan hanya keupayaan yang sedia diurus: kakitangan, pelajar, MoovPass, sijil, laporan, akaun bank, pemberitahuan, pengambilan atau gaji.

Mulakan dengan pelajar dan laporan yang berisiko rendah, kemudian kakitangan dan pengambilan. Akaun bank, pemberitahuan dan gaji hanya dibuka apabila ada pemilik dan proses audit. Penarikan kebenaran mesti menyembunyikan ciri dan menyekat tindakan baharu, bukan memadam sejarah.'),
('teachers-and-students-belong-to-chain','## Shared people across the chain

Teacher and student profiles belong to the center and can be reused by branches. Search before creating a new profile to avoid duplicates. Branch access must be scoped to permitted records, while the center keeps the complete chain view. Preserve history when a person moves between branches.','## 全连锁共享人员资料

教师和学员档案属于中心，可供各分校复用。新建前先搜索，避免重复。分校只能访问获准范围内的记录，中心保留全连锁视图。人员转校时应保留历史。','## ใช้ข้อมูลบุคคลร่วมกันทั้งเครือข่าย

ประวัติครูและนักเรียนเป็นของศูนย์และใช้ซ้ำได้ในสาขา ค้นหาก่อนสร้างใหม่เพื่อป้องกันข้อมูลซ้ำ สาขาเห็นเฉพาะข้อมูลที่ได้รับอนุญาต ส่วนศูนย์เห็นภาพรวมทั้งหมด และต้องเก็บประวัติเมื่อย้ายสาขา','## Data orang digunakan bersama dalam jaringan

Profil guru dan siswa milik pusat dan dapat dipakai ulang oleh cabang. Cari sebelum membuat profil agar tidak duplikat. Cabang hanya mengakses data yang diizinkan, sedangkan pusat melihat seluruh jaringan. Pertahankan riwayat saat seseorang berpindah cabang.','## Data individu dikongsi seluruh rangkaian

Profil guru dan pelajar milik pusat dan boleh digunakan semula oleh cawangan. Cari sebelum mencipta profil bagi mengelakkan pendua. Cawangan hanya mengakses rekod yang dibenarkan, sementara pusat melihat seluruh rangkaian. Kekalkan sejarah apabila seseorang berpindah cawangan.'),
('six-staff-roles','## Assign the smallest suitable role

Use the six staff roles according to actual duties and avoid sharing accounts. Separate teaching, operations, finance, and management responsibilities. Review access when duties change or employment ends. A role controls available actions; branch scope controls which organization data those actions apply to.','## 分配最小适用角色

根据实际职责使用六种员工角色，不要共用账户。教学、运营、财务和管理职责应分离。职责变更或离职时及时复核权限。角色决定可执行的操作，分校范围决定这些操作适用于哪些组织数据。','## กำหนดบทบาทขั้นต่ำที่เหมาะสม

ใช้บทบาทพนักงานทั้งหกตามหน้าที่จริงและไม่ใช้บัญชีร่วมกัน แยกงานสอน ปฏิบัติการ การเงิน และบริหาร ทบทวนสิทธิ์เมื่อหน้าที่เปลี่ยนหรือพ้นสภาพ บทบาทกำหนดสิ่งที่ทำได้ ส่วนขอบเขตสาขากำหนดข้อมูลที่เข้าถึงได้','## Berikan peran minimum yang sesuai

Gunakan enam peran staf sesuai tugas nyata dan jangan berbagi akun. Pisahkan tanggung jawab pengajaran, operasional, keuangan, dan pengelolaan. Tinjau akses saat tugas berubah atau pegawai keluar. Peran menentukan tindakan; cakupan cabang menentukan data organisasinya.','## Berikan peranan minimum yang sesuai

Gunakan enam peranan kakitangan mengikut tugas sebenar dan jangan berkongsi akaun. Asingkan tanggungjawab pengajaran, operasi, kewangan dan pengurusan. Semak akses apabila tugas berubah atau pekerja berhenti. Peranan menentukan tindakan; skop cawangan menentukan data organisasi.'),
('recruiting-via-moovpark-channel','## Recruit through the MoovPark channel

Publish a vacancy with a clear branch, role, requirements, and owner. Track each candidate through a consistent pipeline, record decisions, and protect personal data. Branches may process their own candidates when recruitment is delegated; the center retains chain-wide oversight and standards.','## 通过 MoovPark 渠道招聘

发布职位时明确分校、角色、要求和负责人。使用统一流程跟踪候选人、记录决定并保护个人资料。授权招聘后，分校可处理自己的候选人；中心仍保留全连锁监督和标准。','## รับสมัครผ่านช่องทาง MoovPark

ประกาศตำแหน่งโดยระบุสาขา บทบาท คุณสมบัติ และผู้รับผิดชอบ ติดตามผู้สมัครด้วยขั้นตอนเดียวกัน บันทึกการตัดสินใจ และปกป้องข้อมูลส่วนบุคคล เมื่อมอบสิทธิ์ สาขาจัดการผู้สมัครของตนได้ ส่วนศูนย์ยังคงกำกับมาตรฐานทั้งเครือข่าย','## Rekrut melalui kanal MoovPark

Terbitkan lowongan dengan cabang, peran, persyaratan, dan penanggung jawab yang jelas. Lacak kandidat dalam alur yang konsisten, catat keputusan, dan lindungi data pribadi. Jika didelegasikan, cabang menangani kandidatnya; pusat tetap mengawasi standar jaringan.','## Ambil pekerja melalui saluran MoovPark

Terbitkan kekosongan dengan cawangan, peranan, syarat dan pemilik yang jelas. Jejaki calon melalui aliran yang konsisten, rekod keputusan dan lindungi data peribadi. Jika diwakilkan, cawangan mengurus calonnya; pusat terus mengawasi standard rangkaian.'),
('self-authored-training-materials','## Build internal training materials

Use Academy for repeatable operational knowledge. Give each lesson one outcome, short steps, examples, and a review date. Keep confidential information out of screenshots. Publish to the intended roles, test with a learner account, and update lessons when the product workflow changes.','## 编写内部培训材料

使用 Academy 沉淀可重复的运营知识。每课应有一个学习目标、简短步骤、示例和复核日期。截图中不要包含机密信息。只发布给目标角色，用学员账户测试，并在产品流程变化时更新。','## สร้างสื่ออบรมภายใน

ใช้ Academy เก็บความรู้การปฏิบัติงานที่ทำซ้ำได้ แต่ละบทควรมีผลลัพธ์เดียว ขั้นตอนสั้น ตัวอย่าง และวันที่ทบทวน อย่าใส่ข้อมูลลับในภาพหน้าจอ เผยแพร่ให้บทบาทเป้าหมาย ทดสอบด้วยบัญชีผู้เรียน และอัปเดตเมื่อขั้นตอนผลิตภัณฑ์เปลี่ยน','## Buat materi pelatihan internal

Gunakan Academy untuk pengetahuan operasional yang dapat diulang. Setiap pelajaran memiliki satu hasil, langkah singkat, contoh, dan tanggal tinjau. Jangan tampilkan informasi rahasia pada tangkapan layar. Publikasikan ke peran tujuan, uji dengan akun peserta, dan perbarui saat alur produk berubah.','## Bina bahan latihan dalaman

Gunakan Academy untuk pengetahuan operasi yang boleh diulang. Setiap pelajaran mempunyai satu hasil, langkah ringkas, contoh dan tarikh semakan. Jangan paparkan maklumat sulit dalam tangkap layar. Terbitkan kepada peranan sasaran, uji dengan akaun pelajar dan kemas kini apabila aliran produk berubah.'),
('where-attendance-numbers-come-from','## Where attendance totals come from

Attendance is recorded per class session at a branch, then aggregated for the center. Missing sessions, unmarked students, or late data entry make totals incomplete. Verify the class schedule and session status before treating zero as absence. Use branch and period filters for reconciliation.','## 考勤数字的来源

考勤由分校按每次上课记录，再汇总到中心。缺少课次、未标记学员或延迟录入都会导致汇总不完整。不要直接把零视为缺勤，应先检查班级课表和课次状态，并按分校及期间核对。','## ที่มาของตัวเลขการเข้าเรียน

สาขาบันทึกการเข้าเรียนในแต่ละคาบ แล้วระบบรวมให้ศูนย์ คาบที่หาย นักเรียนที่ยังไม่ถูกทำเครื่องหมาย หรือการบันทึกล่าช้าทำให้ยอดไม่ครบ ก่อนตีความศูนย์ว่าเป็นการขาดเรียน ให้ตรวจตารางและสถานะคาบ แล้วกระทบยอดตามสาขาและช่วงเวลา','## Asal angka kehadiran

Kehadiran dicatat per sesi kelas di cabang lalu dijumlahkan untuk pusat. Sesi yang hilang, siswa yang belum ditandai, atau input terlambat membuat total tidak lengkap. Periksa jadwal dan status sesi sebelum menganggap nol sebagai absen, lalu rekonsiliasi per cabang dan periode.','## Asal angka kehadiran

Kehadiran direkod bagi setiap sesi kelas di cawangan lalu digabungkan untuk pusat. Sesi hilang, pelajar belum ditanda atau input lewat menyebabkan jumlah tidak lengkap. Semak jadual dan status sesi sebelum menganggap sifar sebagai tidak hadir, kemudian padankan mengikut cawangan dan tempoh.'),
('four-attendance-report-tabs','## Use the four attendance views

Each tab answers a different question: overall trend, branch comparison, class or session detail, and student history. Start broad, then drill down to the underlying session. Keep the same date range when comparing tabs and export only after filters and time zone are confirmed.','## 使用四个考勤视图

每个标签回答不同问题：总体趋势、分校比较、班级或课次明细、学员历史。先看全局，再下钻到具体课次。比较标签时保持相同日期范围，确认筛选条件和时区后再导出。','## ใช้มุมมองรายงานการเข้าเรียนทั้งสี่

แต่ละแท็บตอบคำถามต่างกัน ได้แก่ แนวโน้มรวม เปรียบเทียบสาขา รายละเอียดชั้นหรือคาบ และประวัตินักเรียน เริ่มจากภาพกว้างแล้วเจาะถึงคาบต้นทาง ใช้ช่วงวันที่เดียวกันเมื่อเปรียบเทียบ และส่งออกหลังตรวจตัวกรองกับเขตเวลา','## Gunakan empat tampilan laporan kehadiran

Setiap tab menjawab pertanyaan berbeda: tren umum, perbandingan cabang, detail kelas atau sesi, dan riwayat siswa. Mulai dari gambaran luas lalu telusuri sesi sumber. Gunakan rentang tanggal yang sama dan ekspor setelah filter serta zona waktu dipastikan.','## Gunakan empat paparan laporan kehadiran

Setiap tab menjawab soalan berbeza: trend keseluruhan, perbandingan cawangan, butiran kelas atau sesi dan sejarah pelajar. Mulakan secara luas kemudian teliti sesi asal. Gunakan julat tarikh sama dan eksport selepas penapis serta zon waktu disahkan.'),
('where-moovpass-credits-come-from','## Understand MoovPass credit flow

Credits originate from configured packages or approved adjustments and are consumed by eligible attendance or services. Check the ledger instead of editing totals. Every correction needs a reason, actor, and reference. Reconcile issued, used, expired, and remaining credits by branch.','## 了解 MoovPass 点数流向

点数来自已配置的套餐或获批调整，并由符合条件的考勤或服务扣除。应检查流水账，不要直接修改余额。每次更正都要记录原因、操作者和依据，并按分校核对发放、使用、过期及剩余点数。','## เข้าใจการไหลของเครดิต MoovPass

เครดิตมาจากแพ็กเกจที่ตั้งค่าไว้หรือการปรับที่อนุมัติ และถูกใช้กับการเข้าเรียนหรือบริการที่เข้าเงื่อนไข ตรวจบัญชีรายการแทนการแก้ยอดตรง ๆ ทุกการแก้ไขต้องมีเหตุผล ผู้ดำเนินการ และเอกสารอ้างอิง พร้อมกระทบยอดเครดิตที่ออก ใช้ หมดอายุ และคงเหลือตามสาขา','## Pahami aliran kredit MoovPass

Kredit berasal dari paket yang dikonfigurasi atau penyesuaian yang disetujui, lalu digunakan untuk kehadiran atau layanan yang memenuhi syarat. Periksa buku transaksi, jangan mengubah saldo langsung. Setiap koreksi memerlukan alasan, pelaku, dan referensi; rekonsiliasi per cabang.','## Fahami aliran kredit MoovPass

Kredit berasal daripada pakej dikonfigurasi atau pelarasan diluluskan dan digunakan untuk kehadiran atau perkhidmatan layak. Semak lejar, jangan ubah baki secara terus. Setiap pembetulan memerlukan sebab, pelaku dan rujukan; padankan kredit dikeluarkan, digunakan, luput dan berbaki mengikut cawangan.'),
('three-common-gate-scan-issues','## Resolve three common gate-scan problems

If a scan fails, check identity or QR validity, the scanner device and network, then the class, branch, and time eligibility. Do not repeatedly create a new student or credit. Record the failure and use a controlled manual attendance correction when service cannot be restored immediately.','## 处理三种常见闸机扫码问题

扫码失败时，依次检查身份或二维码有效性、扫描设备与网络，以及班级、分校和时间是否符合条件。不要反复新建学员或点数。记录故障；若无法立即恢复服务，使用受控的人工考勤更正。','## แก้ปัญหาการสแกนประตูสามกรณีทั่วไป

เมื่อสแกนไม่ผ่าน ให้ตรวจตัวตนหรือ QR อุปกรณ์และเครือข่าย แล้วตรวจสิทธิ์ตามชั้น สาขา และเวลา อย่าสร้างนักเรียนหรือเครดิตใหม่ซ้ำ ๆ ให้บันทึกเหตุขัดข้อง และใช้การแก้ไขการเข้าเรียนแบบควบคุมเมื่อยังคืนบริการไม่ได้','## Atasi tiga masalah pemindaian gerbang

Jika pemindaian gagal, periksa identitas atau QR, perangkat dan jaringan, lalu kelayakan kelas, cabang, dan waktu. Jangan berulang kali membuat siswa atau kredit baru. Catat kegagalan dan gunakan koreksi kehadiran manual yang terkendali bila layanan belum pulih.','## Selesaikan tiga masalah imbasan pintu

Jika imbasan gagal, semak identiti atau QR, peranti dan rangkaian, kemudian kelayakan kelas, cawangan dan waktu. Jangan berulang kali mencipta pelajar atau kredit baharu. Rekod kegagalan dan gunakan pembetulan kehadiran manual terkawal jika perkhidmatan belum pulih.'),
('chain-bank-accounts','## Control chain bank accounts

Define which account belongs to the center and which belongs to each branch. A branch without its own account may inherit the center account by design. Before delegating access, name an owner and approver, limit who can edit details, and test payment mapping. Never replace an account without preserving reconciliation history.','## 管理连锁银行账户

明确哪些账户属于中心、哪些属于各分校。没有独立账户的分校可按设计继承中心账户。授权前应指定负责人和审批人，限制资料编辑权限，并测试付款映射。更换账户时必须保留对账历史。','## ควบคุมบัญชีธนาคารของเครือข่าย

กำหนดให้ชัดว่าบัญชีใดเป็นของศูนย์และบัญชีใดเป็นของแต่ละสาขา สาขาที่ไม่มีบัญชีอาจใช้บัญชีศูนย์ตามการออกแบบ ก่อนมอบสิทธิ์ให้ระบุเจ้าของ ผู้อนุมัติ จำกัดผู้แก้ไข และทดสอบการจับคู่การชำระเงิน ห้ามเปลี่ยนบัญชีโดยไม่เก็บประวัติกระทบยอด','## Kendalikan rekening bank jaringan

Tentukan rekening milik pusat dan tiap cabang. Cabang tanpa rekening sendiri dapat mewarisi rekening pusat sesuai desain. Sebelum mendelegasikan akses, tetapkan pemilik dan penyetuju, batasi pengeditan, serta uji pemetaan pembayaran. Jangan mengganti rekening tanpa menyimpan riwayat rekonsiliasi.','## Kawal akaun bank rangkaian

Tentukan akaun milik pusat dan setiap cawangan. Cawangan tanpa akaun sendiri boleh mewarisi akaun pusat mengikut reka bentuk. Sebelum mewakilkan akses, tetapkan pemilik dan pelulus, hadkan penyuntingan serta uji pemetaan bayaran. Jangan ganti akaun tanpa mengekalkan sejarah padanan.'),
('two-types-of-invoices','## Distinguish two invoice flows

Customer invoices document sales to students or payers; service invoices document charges between MoovPark and the organization. They have different owners, numbering, tax handling, and reconciliation. Confirm invoice type, legal entity, branch, period, and payment status before correcting or exporting it.','## 区分两类发票流程

客户发票记录向学员或付款方的销售；服务发票记录 MoovPark 与机构之间的费用。两者的负责人、编号、税务处理和对账方式不同。更正或导出前，请确认发票类型、法律主体、分校、期间及付款状态。','## แยกกระบวนการใบแจ้งหนี้สองประเภท

ใบแจ้งหนี้ลูกค้าบันทึกการขายให้นักเรียนหรือผู้ชำระ ส่วนใบแจ้งหนี้บริการบันทึกค่าบริการระหว่าง MoovPark กับองค์กร ทั้งสองมีผู้รับผิดชอบ เลขที่ ภาษี และการกระทบยอดต่างกัน ก่อนแก้ไขหรือส่งออกให้ตรวจประเภท นิติบุคคล สาขา รอบเวลา และสถานะชำระเงิน','## Bedakan dua alur faktur

Faktur pelanggan mencatat penjualan kepada siswa atau pembayar; faktur layanan mencatat biaya antara MoovPark dan organisasi. Pemilik, penomoran, pajak, dan rekonsiliasinya berbeda. Pastikan jenis, badan hukum, cabang, periode, dan status pembayaran sebelum mengoreksi atau mengekspor.','## Bezakan dua aliran invois

Invois pelanggan merekod jualan kepada pelajar atau pembayar; invois perkhidmatan merekod caj antara MoovPark dengan organisasi. Pemilik, penomboran, cukai dan padanannya berbeza. Sahkan jenis, entiti sah, cawangan, tempoh dan status bayaran sebelum membetulkan atau mengeksport.'),
('branch-payroll-preparation-and-root-approval','## Branch prepares; center approves payroll

When payroll is delegated, the branch prepares attendance, shifts, allowances, deductions, and a proposal. The center reviews exceptions, supporting evidence, totals, and bank details before approval. Preparation and approval should be performed by different people. Lock the approved period; corrections must create an auditable adjustment rather than rewriting history.','## 分校制表，中心审批薪资

授权薪资后，分校准备考勤、班次、补贴、扣款和薪资方案。中心在审批前核查异常、凭证、总额和银行资料。制表与审批应由不同人员完成。已审批期间必须锁定；更正应生成可审计调整，不能改写历史。','## สาขาเตรียม ศูนย์อนุมัติเงินเดือน

เมื่อมอบสิทธิ์เงินเดือน สาขาจัดเตรียมการเข้าเรียน กะ เบี้ยเลี้ยง การหัก และข้อเสนอ ศูนย์ตรวจข้อยกเว้น หลักฐาน ยอดรวม และข้อมูลธนาคารก่อนอนุมัติ ผู้เตรียมกับผู้อนุมัติควรเป็นคนละคน ล็อกรอบที่อนุมัติแล้ว และแก้ไขด้วยรายการปรับที่ตรวจสอบได้แทนการเขียนทับประวัติ','## Cabang menyiapkan; pusat menyetujui penggajian

Saat penggajian didelegasikan, cabang menyiapkan kehadiran, shift, tunjangan, potongan, dan usulan. Pusat meninjau pengecualian, bukti, total, dan data bank sebelum menyetujui. Penyusun dan penyetuju harus berbeda. Kunci periode yang disetujui; koreksi dibuat sebagai penyesuaian yang dapat diaudit.','## Cawangan menyediakan; pusat meluluskan gaji

Apabila gaji diwakilkan, cawangan menyediakan kehadiran, syif, elaun, potongan dan cadangan. Pusat menyemak pengecualian, bukti, jumlah dan butiran bank sebelum meluluskan. Penyedia dan pelulus mestilah berlainan. Kunci tempoh diluluskan; pembetulan dibuat sebagai pelarasan boleh diaudit.'),
('reading-chainwide-revenue','## Read revenue across the chain

Compare the same period, currency, payment status, and recognition basis. Start with the chain total, compare branches, then drill into transactions. Separate collected cash from invoiced or expected revenue. Investigate refunds, reversals, duplicate payments, and unmapped bank transfers before publishing figures.','## 阅读全连锁收入

比较时必须使用相同期间、币种、付款状态和确认口径。先看全连锁总额，再比较分校并下钻交易。区分已收现金、已开票收入和预期收入。发布数字前检查退款、冲正、重复付款和未匹配转账。','## อ่านรายได้ทั้งเครือข่าย

เปรียบเทียบด้วยช่วงเวลา สกุลเงิน สถานะชำระ และเกณฑ์รับรู้เดียวกัน เริ่มจากยอดรวมทั้งเครือข่าย เปรียบเทียบสาขา แล้วเจาะรายการ แยกเงินรับจริงออกจากยอดออกใบแจ้งหนี้หรือคาดการณ์ และตรวจคืนเงิน กลับรายการ ชำระซ้ำ และเงินโอนที่ยังไม่จับคู่ก่อนเผยแพร่','## Baca pendapatan seluruh jaringan

Bandingkan periode, mata uang, status pembayaran, dan dasar pengakuan yang sama. Mulai dari total jaringan, bandingkan cabang, lalu telusuri transaksi. Pisahkan kas diterima dari pendapatan tertagih atau perkiraan. Periksa refund, pembalikan, pembayaran ganda, dan transfer belum terpetakan.','## Baca hasil seluruh rangkaian

Bandingkan tempoh, mata wang, status bayaran dan asas pengiktirafan yang sama. Mulakan dengan jumlah rangkaian, bandingkan cawangan, kemudian teliti transaksi. Asingkan tunai diterima daripada hasil diinvois atau dijangka. Siasat bayaran balik, pembalikan, bayaran pendua dan pindahan belum dipadankan.'),
('limits-and-upgrades','## Understand limits before upgrading

Plans may limit branches, users, storage, or capabilities. A hard limit blocks creation; it does not silently delete data. Check current usage, growth, renewal date, and the exact feature needed before upgrading. Hyper License allocations may be centrally provisioned and may not expose self-service subscription controls.','## 升级前了解限制

套餐可能限制分校数、用户数、存储或功能。硬限制会阻止新建，不会静默删除数据。升级前检查当前用量、增长、续费日期和真正需要的功能。Hyper License 可能由平台统一分配，因此不会显示自助订阅控制。','## เข้าใจข้อจำกัดก่อนอัปเกรด

แพ็กเกจอาจจำกัดจำนวนสาขา ผู้ใช้ พื้นที่ หรือความสามารถ ขีดจำกัดแบบแข็งจะหยุดการสร้างใหม่ ไม่ลบข้อมูลเงียบ ๆ ก่อนอัปเกรดให้ตรวจการใช้งาน การเติบโต วันต่ออายุ และฟังก์ชันที่ต้องการ Hyper License อาจถูกจัดสรรจากส่วนกลางจึงไม่มีหน้าควบคุมแพ็กเกจด้วยตนเอง','## Pahami batas sebelum meningkatkan paket

Paket dapat membatasi cabang, pengguna, penyimpanan, atau kemampuan. Batas keras memblokir pembuatan baru dan tidak menghapus data diam-diam. Periksa pemakaian, pertumbuhan, tanggal perpanjangan, dan fitur yang benar-benar diperlukan. Hyper License mungkin dialokasikan terpusat tanpa kontrol langganan mandiri.','## Fahami had sebelum menaik taraf

Pelan boleh mengehadkan cawangan, pengguna, storan atau keupayaan. Had keras menyekat penciptaan baharu dan tidak memadam data secara senyap. Semak penggunaan, pertumbuhan, tarikh pembaharuan dan ciri sebenar sebelum naik taraf. Hyper License mungkin diperuntukkan pusat tanpa kawalan langganan kendiri.'),
('inbox-where-every-request-lands','## Inbox is the operational queue

Requests from students, branches, payments, and system workflows arrive in Inbox. Assign an owner, category, priority, and due time; do not resolve an item without a recorded outcome. Use status and filters for handover, and avoid moving sensitive conversations to personal channels.','## Inbox 是运营工作队列

来自学员、分校、付款和系统流程的请求都会进入 Inbox。为每项请求指定负责人、类别、优先级和期限；没有记录处理结果时不要关闭。使用状态与筛选进行交接，避免把敏感沟通转移到私人渠道。','## Inbox คือคิวงานปฏิบัติการ

คำขอจากนักเรียน สาขา การชำระเงิน และขั้นตอนระบบเข้าสู่ Inbox ให้กำหนดผู้รับผิดชอบ หมวด ความสำคัญ และกำหนดเวลา อย่าปิดงานโดยไม่มีผลลัพธ์ที่บันทึก ใช้สถานะและตัวกรองเพื่อส่งต่องาน และอย่าย้ายบทสนทนาลับไปช่องทางส่วนตัว','## Inbox adalah antrean operasional

Permintaan dari siswa, cabang, pembayaran, dan alur sistem masuk ke Inbox. Tetapkan pemilik, kategori, prioritas, dan tenggat; jangan selesaikan item tanpa hasil tercatat. Gunakan status dan filter untuk serah terima, serta hindari memindahkan percakapan sensitif ke kanal pribadi.','## Inbox ialah barisan kerja operasi

Permintaan daripada pelajar, cawangan, bayaran dan aliran sistem masuk ke Inbox. Tetapkan pemilik, kategori, keutamaan dan masa siap; jangan tutup item tanpa hasil direkod. Gunakan status dan penapis untuk serahan tugas, serta elakkan memindahkan perbualan sensitif ke saluran peribadi.'),
('banner-and-moov-ai','## Use Banner and Moov AI responsibly

Banners broadcast approved, time-bound messages; Moov AI assists with drafting and routine questions. Define audience, owner, start and end dates, and review links before publishing. Never paste secrets or unnecessary personal data into AI prompts. A human remains responsible for accuracy and final publication.','## 负责任地使用 Banner 与 Moov AI

Banner 用于发布已审批且有时效的消息；Moov AI 辅助起草和回答常规问题。发布前明确受众、负责人、起止日期并检查链接。不要在 AI 提示中粘贴机密或不必要的个人资料。准确性和最终发布仍由人工负责。','## ใช้ Banner และ Moov AI อย่างรับผิดชอบ

Banner ใช้กระจายข้อความที่อนุมัติและมีช่วงเวลา ส่วน Moov AI ช่วยร่างและตอบคำถามทั่วไป ระบุกลุ่มเป้าหมาย เจ้าของ วันเริ่มสิ้นสุด และตรวจลิงก์ก่อนเผยแพร่ ห้ามใส่ความลับหรือข้อมูลส่วนบุคคลที่ไม่จำเป็นในพรอมป์ มนุษย์ยังรับผิดชอบความถูกต้องและการเผยแพร่สุดท้าย','## Gunakan Banner dan Moov AI secara bertanggung jawab

Banner menyiarkan pesan yang disetujui dan berbatas waktu; Moov AI membantu penyusunan dan pertanyaan rutin. Tentukan audiens, pemilik, tanggal mulai dan selesai, serta tinjau tautan. Jangan masukkan rahasia atau data pribadi yang tidak perlu ke prompt AI. Manusia tetap bertanggung jawab.','## Gunakan Banner dan Moov AI secara bertanggungjawab

Banner menyiarkan mesej diluluskan dan bertempoh; Moov AI membantu draf dan soalan rutin. Tentukan khalayak, pemilik, tarikh mula dan tamat serta semak pautan sebelum terbit. Jangan masukkan rahsia atau data peribadi tidak perlu dalam prom AI. Manusia kekal bertanggungjawab.'),
('sending-notifications-to-the-right-people','## Send notifications to the right audience

Choose recipients by role, branch, class, or explicit list and preview the resulting audience before sending. Use a clear subject, action, deadline, and contact point. Branch-delegated notifications must remain inside that branch. For urgent messages, define a follow-up channel and keep an audit record.','## 向正确对象发送通知

按角色、分校、班级或明确名单选择收件人，并在发送前预览最终受众。主题、行动要求、截止时间和联系人必须清楚。分校获授权发送的通知只能留在该分校范围内。紧急消息应指定后续渠道并保留审计记录。','## ส่งการแจ้งเตือนไปยังคนที่ถูกต้อง

เลือกผู้รับตามบทบาท สาขา ชั้นเรียน หรือรายชื่อ และดูตัวอย่างกลุ่มเป้าหมายก่อนส่ง ระบุหัวข้อ สิ่งที่ต้องทำ กำหนดเวลา และผู้ติดต่อให้ชัด การแจ้งเตือนที่สาขาได้รับสิทธิ์ต้องอยู่ภายในสาขานั้น ข้อความเร่งด่วนควรมีช่องทางติดตามและบันทึกตรวจสอบ','## Kirim notifikasi kepada orang yang tepat

Pilih penerima berdasarkan peran, cabang, kelas, atau daftar dan pratinjau audiens sebelum mengirim. Cantumkan subjek, tindakan, tenggat, dan kontak yang jelas. Notifikasi yang didelegasikan ke cabang harus tetap dalam cabang tersebut. Pesan mendesak memerlukan kanal tindak lanjut dan jejak audit.','## Hantar pemberitahuan kepada orang yang betul

Pilih penerima mengikut peranan, cawangan, kelas atau senarai dan pratonton khalayak sebelum menghantar. Nyatakan subjek, tindakan, tarikh akhir dan pihak hubungan. Pemberitahuan diwakilkan mesti kekal dalam cawangan itu. Mesej segera memerlukan saluran susulan dan rekod audit.'),
('building-the-report-template','## Build a reusable report template

Start with the business question, owner, audience, period, and source fields. Define each metric and filter so branches interpret it consistently. Test against a small known sample, document exclusions, and version changes. A good template reduces manual spreadsheet work without hiding the underlying data.','## 构建可复用报表模板

先明确业务问题、负责人、受众、期间和来源字段。定义每个指标与筛选条件，使各分校采用一致解释。用已知小样本测试，记录排除项并对变更进行版本管理。好的模板能减少手工表格工作，同时不隐藏底层数据。','## สร้างแม่แบบรายงานที่ใช้ซ้ำได้

เริ่มจากคำถามธุรกิจ ผู้รับผิดชอบ ผู้ใช้ ช่วงเวลา และฟิลด์ต้นทาง กำหนดตัวชี้วัดกับตัวกรองให้ทุกสาขาตีความตรงกัน ทดสอบกับตัวอย่างเล็กที่ทราบผล บันทึกข้อยกเว้นและเวอร์ชันการเปลี่ยนแปลง แม่แบบที่ดีลดงานสเปรดชีตโดยไม่ซ่อนข้อมูลต้นทาง','## Bangun templat laporan yang dapat digunakan ulang

Mulai dari pertanyaan bisnis, pemilik, audiens, periode, dan bidang sumber. Definisikan setiap metrik dan filter agar cabang menafsirkannya konsisten. Uji dengan sampel kecil yang diketahui, dokumentasikan pengecualian, dan versikan perubahan. Templat yang baik mengurangi pekerjaan spreadsheet tanpa menyembunyikan data.','## Bina templat laporan boleh guna semula

Mulakan dengan soalan perniagaan, pemilik, khalayak, tempoh dan medan sumber. Takrifkan setiap metrik dan penapis supaya cawangan mentafsirkannya secara konsisten. Uji dengan sampel kecil diketahui, dokumentasikan pengecualian dan versikan perubahan. Templat baik mengurangkan kerja hamparan tanpa menyembunyikan data.'),
('course-completion-certificate','## Issue completion certificates safely

Define eligibility from completed required lessons, passing score, learner identity, and course version. Preview names and dates before issuing. Certificates need a unique reference and verification path. Revocation should preserve the record and reason. When course requirements change, decide explicitly whether existing certificates remain valid.','## 安全签发结课证书

资格应依据必修课完成情况、及格分数、学员身份和课程版本。签发前预览姓名和日期。证书需要唯一编号和验证方式。撤销时应保留记录与原因。课程要求变化后，必须明确决定既有证书是否继续有效。','## ออกใบรับรองจบหลักสูตรอย่างปลอดภัย

กำหนดสิทธิ์จากบทบังคับที่เรียนครบ คะแนนผ่าน ตัวตนผู้เรียน และเวอร์ชันหลักสูตร ตรวจชื่อและวันที่ก่อนออก ใบรับรองต้องมีเลขอ้างอิงเฉพาะและช่องทางตรวจสอบ การเพิกถอนต้องเก็บบันทึกกับเหตุผล เมื่อข้อกำหนดเปลี่ยนให้ตัดสินชัดเจนว่าใบเดิมยังใช้ได้หรือไม่','## Terbitkan sertifikat penyelesaian dengan aman

Tentukan kelayakan dari pelajaran wajib yang selesai, nilai lulus, identitas peserta, dan versi kursus. Pratinjau nama dan tanggal sebelum menerbitkan. Sertifikat memerlukan referensi unik dan cara verifikasi. Pencabutan tetap menyimpan catatan dan alasan. Putuskan validitas sertifikat lama saat syarat berubah.','## Keluarkan sijil tamat kursus dengan selamat

Tentukan kelayakan daripada pelajaran wajib selesai, markah lulus, identiti pelajar dan versi kursus. Pratonton nama dan tarikh sebelum dikeluarkan. Sijil memerlukan rujukan unik dan cara pengesahan. Pembatalan mengekalkan rekod serta sebab. Tentukan kesahan sijil lama apabila syarat berubah.'),
('reading-reviews-and-feedback','## Turn reviews into action

Separate rating trends from individual comments and compare equivalent branches and periods. Protect reviewer identity and do not retaliate against negative feedback. Classify recurring themes, assign an owner and due date, then communicate the change. Close the loop by measuring whether the issue improves.','## 把评价转化为行动

将评分趋势与单条评论分开，并比较条件相当的分校和期间。保护评价者身份，不得因负面反馈报复。归类重复主题，指定负责人和期限，再沟通改进措施。最后通过数据确认问题是否改善。','## เปลี่ยนรีวิวให้เป็นการลงมือทำ

แยกแนวโน้มคะแนนออกจากความคิดเห็นรายบุคคล และเปรียบเทียบสาขากับช่วงเวลาที่เทียบกันได้ ปกป้องตัวตนผู้รีวิวและไม่ตอบโต้คำวิจารณ์ จัดกลุ่มประเด็นซ้ำ มอบเจ้าของกับกำหนดเวลา สื่อสารการเปลี่ยนแปลง และวัดว่าปัญหาดีขึ้นหรือไม่','## Ubah ulasan menjadi tindakan

Pisahkan tren nilai dari komentar individu dan bandingkan cabang serta periode yang setara. Lindungi identitas pemberi ulasan dan jangan membalas negatif. Kelompokkan tema berulang, tetapkan pemilik dan tenggat, lalu komunikasikan perubahan. Ukur kembali apakah masalah membaik.','## Tukar ulasan kepada tindakan

Asingkan trend penarafan daripada komen individu dan bandingkan cawangan serta tempoh setara. Lindungi identiti pengulas dan jangan bertindak balas terhadap kritikan. Kelaskan tema berulang, tetapkan pemilik dan tarikh siap, kemudian maklumkan perubahan. Ukur semula sama ada isu bertambah baik.');

-- Replace lesson titles and practice labels as one complete offline translation set.
UPDATE academy_lessons AS lesson
SET title_i18n = metadata.title_i18n::text,
    practice_label_i18n = CASE
        WHEN lesson.practice_label IS NULL THEN NULL
        ELSE metadata.practice_label_i18n::text
    END,
    updated_at = CURRENT_TIMESTAMP
FROM _academy_lesson_metadata_i18n AS metadata
WHERE lesson.slug = metadata.slug;

-- Preserve Vietnamese source and replace all target content translations atomically.
UPDATE academy_lessons AS lesson
SET content_html_i18n = jsonb_build_object(
        'vi', lesson.content_html,
        'en', translation.en,
        'zh', translation.zh,
        'th', translation.th,
        'id', translation.id_lang,
        'ms', translation.ms
    )::text,
    updated_at = CURRENT_TIMESTAMP
FROM _academy_content_i18n AS translation
WHERE lesson.slug = translation.slug;

CREATE TEMP TABLE _academy_content_i18n_verification (
    translated_lessons INTEGER NOT NULL CONSTRAINT academy_content_expected_23 CHECK (translated_lessons = 23),
    missing_lessons INTEGER NOT NULL CONSTRAINT academy_content_missing_0 CHECK (missing_lessons = 0),
    invalid_translations INTEGER NOT NULL CONSTRAINT academy_content_invalid_0 CHECK (invalid_translations = 0),
    invalid_metadata INTEGER NOT NULL CONSTRAINT academy_metadata_invalid_0 CHECK (invalid_metadata = 0)
) ON COMMIT DROP;

INSERT INTO _academy_content_i18n_verification
SELECT
    COUNT(lesson.id),
    (SELECT COUNT(*) FROM _academy_content_i18n translation
     WHERE NOT EXISTS (SELECT 1 FROM academy_lessons lesson WHERE lesson.slug = translation.slug)),
    COUNT(*) FILTER (WHERE
        lesson.content_html_i18n IS NULL
        OR NOT (lesson.content_html_i18n::jsonb ?& ARRAY['vi', 'en', 'zh', 'th', 'id', 'ms'])
        OR EXISTS (
            SELECT 1 FROM unnest(ARRAY['vi', 'en', 'zh', 'th', 'id', 'ms']) lang
            WHERE NULLIF(BTRIM(lesson.content_html_i18n::jsonb ->> lang), '') IS NULL
        )
    ),
    COUNT(*) FILTER (WHERE
        lesson.title_i18n IS NULL
        OR NOT (lesson.title_i18n::jsonb ?& ARRAY['vi', 'en', 'zh', 'th', 'id', 'ms'])
        OR lesson.practice_label_i18n IS NULL
        OR NOT (lesson.practice_label_i18n::jsonb ?& ARRAY['vi', 'en', 'zh', 'th', 'id', 'ms'])
        OR EXISTS (
            SELECT 1 FROM unnest(ARRAY['vi', 'en', 'zh', 'th', 'id', 'ms']) lang
            WHERE NULLIF(BTRIM(lesson.title_i18n::jsonb ->> lang), '') IS NULL
               OR NULLIF(BTRIM(lesson.practice_label_i18n::jsonb ->> lang), '') IS NULL
        )
    )
FROM academy_lessons lesson
JOIN _academy_content_i18n translation ON translation.slug = lesson.slug;

SELECT 'Academy lesson content i18n OK' AS status,
       translated_lessons, missing_lessons, invalid_translations, invalid_metadata
FROM _academy_content_i18n_verification;

COMMIT;
