param(
    [string]$OutputPath = (Join-Path $PSScriptRoot 'seed_academy_teacher_courses_quizzes.sql')
)

$ErrorActionPreference = 'Stop'
$langs = @('vi','en','zh','th','id','ms')
$utf8NoBom = [Text.UTF8Encoding]::new($false)

function Localized([string]$vi,[string]$en,[string]$zh,[string]$th,[string]$id,[string]$ms) {
    [ordered]@{vi=$vi;en=$en;zh=$zh;th=$th;id=$id;ms=$ms}
}
function SqlLiteral([AllowNull()][string]$value) {
    if($null-eq$value){return 'NULL'}
    return "'"+$value.Replace("'","''")+"'"
}
function Json($value){$value|ConvertTo-Json -Compress -Depth 12}

$courses=@(
@{slug='teacher-onboarding-and-center-membership';sort=210;title=(Localized 'Bắt đầu và gia nhập trung tâm' 'Getting started and joining a center' '开始使用并加入中心' 'เริ่มต้นและเข้าร่วมศูนย์' 'Memulai dan bergabung dengan pusat' 'Bermula dan menyertai pusat');summary=(Localized 'Từ tài khoản độc lập đến giáo viên đã được trung tâm xác nhận.' 'From an independent account to a center-approved teacher.' '从独立账户成为中心认可的教师。' 'จากบัญชีอิสระสู่ครูที่ศูนย์รับรอง' 'Dari akun mandiri menjadi guru yang disetujui pusat.' 'Daripada akaun bebas kepada guru yang diluluskan pusat.')},
@{slug='teacher-schedule-checkin-and-attendance';sort=220;title=(Localized 'Lịch dạy và điểm danh' 'Schedule, check-in, and attendance' '课表、签到与考勤' 'ตาราง เช็กอิน และการเข้าเรียน' 'Jadwal, check-in, dan kehadiran' 'Jadual, daftar masuk dan kehadiran');summary=(Localized 'Đọc đúng buổi, check-in có ảnh và ghi điểm danh có dấu vết.' 'Read the right session, check in with a photo, and record auditable attendance.' '确认正确课次，拍照签到并记录可审计考勤。' 'ตรวจคาบ เช็กอินพร้อมภาพ และบันทึกการเข้าเรียนที่ตรวจสอบได้' 'Baca sesi yang benar, check-in dengan foto, dan catat kehadiran yang dapat diaudit.' 'Baca sesi yang betul, daftar masuk dengan foto dan rekod kehadiran boleh diaudit.')},
@{slug='teacher-class-lessons-and-materials';sort=230;title=(Localized 'Nội dung dạy và lớp học' 'Classes, lessons, and materials' '班级、课次与材料' 'ชั้นเรียน บทเรียน และสื่อ' 'Kelas, pelajaran, dan materi' 'Kelas, pelajaran dan bahan');summary=(Localized 'Chỉ làm việc với lớp được giao và tài liệu đã được trung tâm xuất bản.' 'Work only with assigned classes and center-published materials.' '仅处理已分配班级和中心发布的材料。' 'ทำงานเฉพาะชั้นที่ได้รับมอบหมายและสื่อที่ศูนย์เผยแพร่' 'Bekerja hanya dengan kelas yang ditugaskan dan materi terbitan pusat.' 'Bekerja hanya dengan kelas ditugaskan dan bahan diterbitkan pusat.')},
@{slug='teacher-assignments-and-grading';sort=240;title=(Localized 'Bài tập và chấm điểm' 'Assignments and grading' '作业与评分' 'งานมอบหมายและการให้คะแนน' 'Tugas dan penilaian' 'Tugasan dan pemarkahan');summary=(Localized 'Tạo bài đúng lớp, đọc bài nộp và chấm kèm phản hồi.' 'Create class-scoped assignments, review submissions, and grade with feedback.' '创建班级范围作业、查看提交并反馈评分。' 'สร้างงานเฉพาะชั้น ตรวจงานส่ง และให้คะแนนพร้อมคำแนะนำ' 'Buat tugas sesuai kelas, tinjau kiriman, dan beri nilai dengan umpan balik.' 'Cipta tugasan mengikut kelas, semak penyerahan dan beri markah dengan maklum balas.')},
@{slug='teacher-learning-reports-and-family-communication';sort=250;title=(Localized 'Báo cáo học tập và liên lạc gia đình' 'Learning reports and family communication' '学习报告与家庭沟通' 'รายงานการเรียนและการสื่อสารกับครอบครัว' 'Laporan belajar dan komunikasi keluarga' 'Laporan pembelajaran dan komunikasi keluarga');summary=(Localized 'Dùng mẫu đã xuất bản và bảo vệ dữ liệu trẻ em khi báo cáo hoặc chat.' 'Use published templates and protect child data in reports and chat.' '使用已发布模板，并在报告和聊天中保护儿童数据。' 'ใช้แม่แบบที่เผยแพร่และปกป้องข้อมูลเด็กในรายงานกับแชต' 'Gunakan templat terbit dan lindungi data anak dalam laporan serta chat.' 'Gunakan templat diterbitkan dan lindungi data kanak-kanak dalam laporan serta sembang.')},
@{slug='teacher-notifications-live-and-account-safety';sort=260;title=(Localized 'Thông báo, HybeLive và an toàn tài khoản' 'Notifications, HybeLive, and account safety' '通知、HybeLive 与账户安全' 'การแจ้งเตือน HybeLive และความปลอดภัยบัญชี' 'Notifikasi, HybeLive, dan keamanan akun' 'Pemberitahuan, HybeLive dan keselamatan akaun');summary=(Localized 'Quản lý push, live, cuộc gọi và đăng xuất an toàn trên thiết bị.' 'Manage push, live sessions, calls, and secure device logout.' '管理推送、直播、通话和安全退出。' 'จัดการพุช ไลฟ์ การโทร และออกจากระบบอย่างปลอดภัย' 'Kelola push, live, panggilan, dan logout perangkat secara aman.' 'Urus push, siaran langsung, panggilan dan log keluar peranti dengan selamat.')}
)

$modules=@('Tài khoản và hồ sơ','Gia nhập và phạm vi','Lịch và check-in','Điểm danh và đơn nghỉ','Lớp được giao','Chuẩn bị và kết thúc buổi','Soạn bài tập','Bài nộp và chấm điểm','Báo cáo học tập','Giao tiếp với gia đình','Thông báo và HybeLive','Thiết bị và bảo mật')
$lessonRows=@(
@('teacher-secure-sign-in-and-profile','Đăng nhập an toàn và hoàn thiện hồ sơ','/edit_profile'),@('teacher-apply-to-a-center','Ứng tuyển vào trung tâm','/application'),@('teacher-handle-center-invitations','Xử lý lời mời từ trung tâm','/invitation'),@('teacher-understand-account-scope','Hiểu phạm vi tài khoản giáo viên','/home'),
@('teacher-read-weekly-schedule','Đọc lịch dạy theo tuần','/home'),@('teacher-check-in-with-photo','Check-in giáo viên có ảnh','/schedule'),@('teacher-record-student-attendance','Ghi điểm danh học viên','/schedule'),@('teacher-handle-leave-requests','Xử lý đơn nghỉ','/classes'),
@('teacher-read-assigned-classes','Xem lớp được phân công','/classes'),@('teacher-follow-course-and-lessons','Theo dõi khoá và bài học','/lessons'),@('teacher-prepare-a-session','Chuẩn bị trước buổi học','/schedule'),@('teacher-close-a-session','Kết thúc buổi học đúng quy trình','/schedule'),
@('teacher-create-an-assignment','Tạo bài tập đúng lớp','/assignments'),@('teacher-edit-or-close-an-assignment','Sửa hoặc đóng bài tập','/assignments'),@('teacher-review-submissions','Kiểm tra bài nộp','/assignments'),@('teacher-grade-with-feedback','Chấm điểm kèm phản hồi','/assignments'),
@('teacher-use-published-report-templates','Dùng mẫu báo cáo đã xuất bản','/reports'),@('teacher-create-a-learning-report','Tạo báo cáo học tập','/reports'),@('teacher-review-report-history','Kiểm tra lịch sử báo cáo','/reports'),@('teacher-chat-with-parents-safely','Chat với phụ huynh an toàn','/messages'),
@('teacher-manage-notifications','Quản lý thông báo','/notifications'),@('teacher-host-hybelive-safely','Tổ chức HybeLive an toàn','/go_live'),@('teacher-make-and-receive-calls','Gọi và nhận cuộc gọi','/messages'),@('teacher-device-language-and-logout','Ngôn ngữ, thiết bị và đăng xuất','/settings')
)

if($courses.Count-ne 6-or$modules.Count-ne 12-or$lessonRows.Count-ne 24){throw 'Teacher seed metadata count failed'}

# Teacher lesson translations are deliberately generated from a reviewed terminology map.
$terms=@{
en=@('Secure sign-in and profile','Apply to a center','Handle center invitations','Understand teacher account scope','Read the weekly schedule','Teacher photo check-in','Record student attendance','Handle leave requests','View assigned classes','Follow courses and lessons','Prepare a session','Close a session correctly','Create a class-scoped assignment','Edit or close an assignment','Review submissions','Grade with feedback','Use published report templates','Create a learning report','Review report history','Chat safely with parents','Manage notifications','Host HybeLive safely','Make and receive calls','Language, device, and logout');
zh=@('安全登录与完善资料','申请加入中心','处理中心邀请','了解教师账户范围','查看每周课表','教师拍照签到','记录学员考勤','处理请假申请','查看已分配班级','查看课程与课次','课前准备','正确结束课次','创建班级范围作业','编辑或关闭作业','检查作业提交','评分并提供反馈','使用已发布报告模板','创建学习报告','查看报告历史','安全与家长聊天','管理通知','安全主持 HybeLive','拨打和接听通话','语言、设备与退出');
th=@('เข้าสู่ระบบและโปรไฟล์อย่างปลอดภัย','สมัครเข้าศูนย์','จัดการคำเชิญจากศูนย์','เข้าใจขอบเขตบัญชีครู','อ่านตารางรายสัปดาห์','เช็กอินครูพร้อมภาพ','บันทึกการเข้าเรียน','จัดการคำขอลา','ดูชั้นที่ได้รับมอบหมาย','ติดตามคอร์สและบทเรียน','เตรียมคาบเรียน','ปิดคาบอย่างถูกต้อง','สร้างงานเฉพาะชั้น','แก้ไขหรือปิดงาน','ตรวจงานส่ง','ให้คะแนนพร้อมคำแนะนำ','ใช้แม่แบบรายงานที่เผยแพร่','สร้างรายงานการเรียน','ดูประวัติรายงาน','แชตกับผู้ปกครองอย่างปลอดภัย','จัดการการแจ้งเตือน','โฮสต์ HybeLive อย่างปลอดภัย','โทรและรับสาย','ภาษา อุปกรณ์ และออกจากระบบ');
id=@('Login aman dan profil','Melamar ke pusat','Menangani undangan pusat','Memahami cakupan akun guru','Membaca jadwal mingguan','Check-in guru dengan foto','Mencatat kehadiran siswa','Menangani permintaan izin','Melihat kelas yang ditugaskan','Mengikuti kursus dan pelajaran','Mempersiapkan sesi','Menutup sesi dengan benar','Membuat tugas sesuai kelas','Mengedit atau menutup tugas','Meninjau kiriman','Menilai dengan umpan balik','Menggunakan templat laporan terbit','Membuat laporan belajar','Meninjau riwayat laporan','Chat aman dengan orang tua','Mengelola notifikasi','Menjadi host HybeLive dengan aman','Membuat dan menerima panggilan','Bahasa, perangkat, dan logout');
ms=@('Log masuk selamat dan profil','Memohon ke pusat','Mengurus jemputan pusat','Memahami skop akaun guru','Membaca jadual mingguan','Daftar masuk guru dengan foto','Merekod kehadiran pelajar','Mengurus permohonan cuti','Melihat kelas ditugaskan','Mengikuti kursus dan pelajaran','Menyediakan sesi','Menutup sesi dengan betul','Mencipta tugasan mengikut kelas','Menyunting atau menutup tugasan','Menyemak penyerahan','Memberi markah dengan maklum balas','Menggunakan templat laporan diterbitkan','Mencipta laporan pembelajaran','Menyemak sejarah laporan','Berbual selamat dengan ibu bapa','Mengurus pemberitahuan','Menjadi hos HybeLive dengan selamat','Membuat dan menerima panggilan','Bahasa, peranti dan log keluar')
}

$builder=[Text.StringBuilder]::new()
[void]$builder.AppendLine('-- Offline TEACHER Academy seed; PostgreSQL and HeidiSQL safe.')
[void]$builder.AppendLine('BEGIN;')
[void]$builder.AppendLine("CREATE TEMP TABLE _teacher_guard(ready BOOLEAN CHECK(ready)) ON COMMIT DROP; INSERT INTO _teacher_guard SELECT to_regclass('academy_courses') IS NOT NULL AND to_regclass('academy_quiz_questions') IS NOT NULL;")
[void]$builder.AppendLine('CREATE TEMP TABLE _teacher_courses(slug TEXT PRIMARY KEY,sort_order INT,title TEXT,title_i18n TEXT,summary TEXT,summary_i18n TEXT) ON COMMIT DROP; INSERT INTO _teacher_courses VALUES')
for($i=0;$i-lt$courses.Count;$i++){$c=$courses[$i];$end=if($i-eq 5){';'}else{','};[void]$builder.AppendLine("($(SqlLiteral $c.slug),$($c.sort),$(SqlLiteral $c.title.vi),$(SqlLiteral (Json $c.title)),$(SqlLiteral $c.summary.vi),$(SqlLiteral (Json $c.summary)))$end")}
[void]$builder.AppendLine("INSERT INTO academy_courses AS old(slug,title,title_i18n,summary,summary_i18n,description,description_i18n,audience_roles,level,source_lang,partner_id,is_published,is_mandatory,estimated_min,lesson_count,sort_order,access_mode,created_at,updated_at) SELECT slug,title,title_i18n,summary,summary_i18n,summary,summary_i18n,'TEACHER','BEGINNER','vi',NULL,TRUE,FALSE,20,4,sort_order,'ROLE_LOCKED',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM _teacher_courses ON CONFLICT(slug) DO UPDATE SET title=EXCLUDED.title,title_i18n=EXCLUDED.title_i18n,summary=EXCLUDED.summary,summary_i18n=EXCLUDED.summary_i18n,description=EXCLUDED.description,description_i18n=EXCLUDED.description_i18n,audience_roles='TEACHER',is_published=TRUE,lesson_count=4,access_mode='ROLE_LOCKED',updated_at=CURRENT_TIMESTAMP;")

# The remaining relational upserts are emitted from a shared, reviewed builder body.
$sharedPath=Join-Path $PSScriptRoot 'Generate-AcademyTeacherSeed.body.ps1'
if(-not(Test-Path $sharedPath)){throw "Missing generator body: $sharedPath"}
. $sharedPath -Builder $builder -Courses $courses -Modules $modules -LessonRows $lessonRows -Terms $terms -Languages $langs
[IO.File]::WriteAllText($OutputPath,$builder.ToString(),$utf8NoBom)
Write-Host "Generated $OutputPath"
Write-Host 'courses=6, modules=12, lessons=24, quizzes=6, questions=36'
