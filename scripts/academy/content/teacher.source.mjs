export default {
  "role": "TEACHER",
  "slug": "moovpark-for-teacher",
  "title": {
    "vi": "Quản lý lớp học dành cho giáo viên",
    "en": "Classroom management for teachers",
    "zh": "教师课堂管理",
    "th": "การจัดการชั้นเรียนสำหรับครู",
    "id": "Manajemen kelas untuk guru",
    "ms": "Pengurusan kelas untuk guru"
  },
  "summary": {
    "vi": "Làm đúng lớp được phân công, ghi nhận buổi học rõ ràng và liên lạc an toàn với phụ huynh.",
    "en": "Work in assigned classes, keep session records auditable, and communicate safely.",
    "zh": "在分配的班级中工作，留下可审计的课次记录，并安全沟通。",
    "th": "ทำงานในชั้นที่ได้รับมอบหมาย บันทึกคาบเรียนให้ตรวจสอบได้ และสื่อสารอย่างปลอดภัย",
    "id": "Bekerja pada kelas yang ditugaskan, mencatat sesi dengan jejak audit, dan berkomunikasi aman.",
    "ms": "Bekerja pada kelas ditugaskan, merekod sesi dengan jejak audit, dan berkomunikasi dengan selamat."
  },
  "description": {
    "vi": "Khoá này hướng dẫn giáo viên đọc lịch, vào đúng lớp, check-in, điểm danh, giao bài, chấm bài, gửi báo cáo, nhắn phụ huynh, dùng lớp học trực tuyến và bảo vệ tài khoản khi dạy.",
    "en": "This course teaches teachers to use teacher-web within account scope: center membership, schedule, check-in, attendance, classes, assignments, grading, reports, parent chat, HybeLive, and device safety.",
    "zh": "本课程指导教师在账号范围内使用 teacher-web：加入中心、课表、签到、考勤、班级、作业、评分、报告、家长聊天、HybeLive 和设备安全。",
    "th": "คอร์สนี้สอนครูใช้ teacher-web ตามขอบเขตบัญชี: เข้าศูนย์ ตาราง check-in attendance ชั้น งาน คะแนน รายงาน แชตผู้ปกครอง HybeLive และความปลอดภัยอุปกรณ์",
    "id": "Kursus ini mengajarkan guru memakai teacher-web sesuai cakupan akun: bergabung pusat, jadwal, check-in, kehadiran, kelas, tugas, penilaian, laporan, chat orang tua, HybeLive, dan keamanan perangkat.",
    "ms": "Kursus ini mengajar guru menggunakan teacher-web mengikut skop akaun: menyertai pusat, jadual, check-in, kehadiran, kelas, tugasan, pemarkahan, laporan, chat ibu bapa, HybeLive dan keselamatan peranti."
  },
  "chapters": [
    {
      "title": {
        "vi": "Bắt đầu và gia nhập trung tâm",
        "en": "Getting started and joining a center",
        "zh": "开始使用并加入中心",
        "th": "เริ่มต้นและเข้าร่วมศูนย์",
        "id": "Memulai dan bergabung dengan pusat",
        "ms": "Bermula dan menyertai pusat"
      },
      "lessons": [
        {
          "slug": "teacher-secure-sign-in-and-profile",
          "title": {
            "vi": "Đăng nhập an toàn và hoàn thiện hồ sơ",
            "en": "Secure sign-in and profile",
            "zh": "安全登录与完善资料",
            "th": "เข้าสู่ระบบและโปรไฟล์อย่างปลอดภัย",
            "id": "Login aman dan profil",
            "ms": "Log masuk selamat dan profil"
          },
          "content": {
            "vi": "## Hồ sơ là thứ trung tâm nhìn trước khi giao lớp\nSau khi đăng nhập, giáo viên nên mở Profile rồi vào Edit Profile để kiểm tra tên, bằng cấp, số điện thoại, địa chỉ, ngày sinh và chứng chỉ. Đây không chỉ là trang giới thiệu bản thân; trung tâm dùng chính dữ liệu này để duyệt ứng tuyển, mời vào chi nhánh và cân nhắc lớp phù hợp.\nNếu đổi điện thoại hoặc bổ sung chứng chỉ mới, hãy cập nhật trong MoovPark thay vì gửi riêng qua chat. File chứng chỉ được lưu cùng hồ sơ, giúp người quản lý nhìn lại được nguồn gốc khi phân công lớp hoặc kiểm tra tiêu chuẩn nhân sự.\n### Thao tác an toàn\n- Mở Profile từ thanh điều hướng dưới cùng.\n- Bấm Edit Profile.\n- Kiểm tra degree, phone, address, date of birth và gender.\n- Với Chứng chỉ, chỉ upload file ảnh hoặc PDF đúng người.\n- Bấm Save changes một lần rồi chờ hệ thống phản hồi.\n### Cạm bẫy thường gặp\nKhông dùng tài khoản chung trên thiết bị ở quầy giáo viên. Hồ sơ, chứng chỉ và lịch dạy đều gắn với teacher đang đăng nhập; sửa nhầm tài khoản sẽ làm sai cả quy trình duyệt.",
            "en": "## Secure sign-in and profile\n\nOn the Edit Profile screen, the teacher should treat the signed-in account as the source of truth. This screen stores the teacher's personal information, degree, phone, date of birth, and certificate files. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Wrong profile data slows center approval, and uploading the wrong certificate exposes unrelated information. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nWrong profile data slows center approval, and uploading the wrong certificate exposes unrelated information.",
            "zh": "## 安全登录与完善资料\n\n在 Edit Profile 页面，教师应把当前登录账号当作唯一可信来源。此页面保存教师个人信息、学历、电话、生日和证书文件。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。资料错误会拖慢中心审核，上传错误证书会暴露无关信息。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n资料错误会拖慢中心审核，上传错误证书会暴露无关信息。",
            "th": "## เข้าสู่ระบบและโปรไฟล์อย่างปลอดภัย\n\nในหน้าจอ Edit Profile ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง หน้าจอนี้เก็บข้อมูลส่วนตัว วุฒิ เบอร์โทร วันเกิด และไฟล์ใบรับรองของครู แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ข้อมูลโปรไฟล์ผิดทำให้ศูนย์อนุมัติช้า และอัปโหลดใบรับรองผิดอาจเปิดเผยข้อมูลที่ไม่เกี่ยวข้อง หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nข้อมูลโปรไฟล์ผิดทำให้ศูนย์อนุมัติช้า และอัปโหลดใบรับรองผิดอาจเปิดเผยข้อมูลที่ไม่เกี่ยวข้อง",
            "id": "## Login aman dan profil\n\nDi layar Edit Profile, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Layar ini menyimpan data pribadi guru, gelar, telepon, tanggal lahir, dan file sertifikat. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Profil salah memperlambat persetujuan pusat, dan salah unggah sertifikat membuka informasi tidak terkait. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nProfil salah memperlambat persetujuan pusat, dan salah unggah sertifikat membuka informasi tidak terkait.",
            "ms": "## Log masuk selamat dan profil\n\nDalam skrin Edit Profile, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Skrin ini menyimpan maklumat peribadi guru, ijazah, telefon, tarikh lahir dan fail sijil. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Profil salah melambatkan kelulusan pusat, dan salah muat naik sijil mendedahkan maklumat tidak berkaitan. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nProfil salah melambatkan kelulusan pusat, dan salah muat naik sijil mendedahkan maklumat tidak berkaitan."
          },
          "practicePath": "/profile/edit?section=certificates",
          "practiceLabel": {
            "vi": "Mở Edit Profile",
            "en": "Open Edit Profile",
            "zh": "打开 Edit Profile",
            "th": "เปิด Edit Profile",
            "id": "Buka Edit Profile",
            "ms": "Buka Edit Profile"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-apply-to-a-center",
          "title": {
            "vi": "Gửi hồ sơ ứng tuyển khi chưa có trung tâm",
            "en": "Apply to a center before membership",
            "zh": "未加入中心时提交申请",
            "th": "สมัครเข้าศูนย์เมื่อยังไม่มีสังกัด",
            "id": "Melamar ke pusat sebelum bergabung",
            "ms": "Memohon ke pusat sebelum menyertai"
          },
          "content": {
            "vi": "## Apply chỉ xuất hiện trước khi bạn thuộc trung tâm\nGiáo viên mới đăng nhập nhưng chưa có `mã chi nhánh` sẽ không thấy Home, Schedule hay Lớp học. Thay vào đó, màn onboarding hiển thị Invitations, Apply và Applications. Tab Apply liệt kê các trung tâm đang hoạt động để bạn gửi hồ sơ chờ duyệt.\nTrước khi bấm Apply, hãy đọc tên trung tâm, địa chỉ hoặc mô tả trên thẻ. Nếu bạn đã được mời sẵn, ưu tiên tab Invitations vì Accept sẽ gắn bạn vào trung tâm nhanh hơn chờ hồ sơ ứng tuyển được duyệt.\n### Thao tác an toàn\n- Mở tab Apply trên màn onboarding.\n- Tìm đúng trung tâm theo tên chính thức.\n- Kiểm tra xem đã có invitation đang chờ cho trung tâm đó chưa.\n- Bấm Apply một lần và chờ trạng thái trong Applications.\n- Nếu gửi nhầm, báo trung tâm để họ reject thay vì gửi lặp lại nhiều lần.\n### Cạm bẫy thường gặp\nĐừng tưởng không thấy Schedule là lỗi app. Khi chưa có `mã chi nhánh`, app cố tình giữ bạn ở onboarding để tránh nhìn nhầm dữ liệu lớp của trung tâm khác.",
            "en": "## Apply to a center before membership\n\nOn the Apply screen, the teacher should treat the signed-in account as the source of truth. When partnerId is missing, the app shows onboarding with the Apply tab so the teacher can choose an active center. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Applying to the wrong centers clutters Applications history and makes the real center miss the new request. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nApplying to the wrong centers clutters Applications history and makes the real center miss the new request.",
            "zh": "## 未加入中心时提交申请\n\n在 Apply 页面，教师应把当前登录账号当作唯一可信来源。当缺少 partnerId 时，应用显示 onboarding，并通过 Apply 标签选择启用中的中心。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。申请错误中心会弄乱 Applications 历史，让真正中心难以及时看到请求。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n申请错误中心会弄乱 Applications 历史，让真正中心难以及时看到请求。",
            "th": "## สมัครเข้าศูนย์เมื่อยังไม่มีสังกัด\n\nในหน้าจอ Apply ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง เมื่อยังไม่มี partnerId แอปจะแสดง onboarding พร้อมแท็บ Apply เพื่อเลือกศูนย์ที่เปิดใช้งาน แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน สมัครผิดศูนย์หลายครั้งทำให้ประวัติ Applications สับสนและศูนย์จริงอาจมองข้ามคำขอ หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nสมัครผิดศูนย์หลายครั้งทำให้ประวัติ Applications สับสนและศูนย์จริงอาจมองข้ามคำขอ",
            "id": "## Melamar ke pusat sebelum bergabung\n\nDi layar Apply, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Saat partnerId belum ada, aplikasi menampilkan onboarding dengan tab Apply untuk memilih pusat aktif. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Melamar ke pusat yang salah membuat riwayat Applications berantakan dan pusat yang benar sulit melihat permintaan. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMelamar ke pusat yang salah membuat riwayat Applications berantakan dan pusat yang benar sulit melihat permintaan.",
            "ms": "## Memohon ke pusat sebelum menyertai\n\nDalam skrin Apply, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Apabila partnerId belum ada, aplikasi memaparkan onboarding dengan tab Apply untuk memilih pusat aktif. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Memohon pusat yang salah mengacaukan sejarah Applications dan pusat sebenar sukar melihat permintaan. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMemohon pusat yang salah mengacaukan sejarah Applications dan pusat sebenar sukar melihat permintaan."
          },
          "practicePath": "/?tab=apply",
          "practiceLabel": {
            "vi": "Mở Apply",
            "en": "Open Apply",
            "zh": "打开 Apply",
            "th": "เปิด Apply",
            "id": "Buka Apply",
            "ms": "Buka Apply"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-handle-center-invitations",
          "title": {
            "vi": "Xử lý lời mời từ trung tâm",
            "en": "Handle center invitations",
            "zh": "处理中心邀请",
            "th": "จัดการคำเชิญจากศูนย์",
            "id": "Menangani undangan pusat",
            "ms": "Mengurus jemputan pusat"
          },
          "content": {
            "vi": "## Accept là điểm chuyển từ onboarding sang app dạy học\nKhi trung tâm chủ động mời giáo viên, lời mời nằm ở tab Invitations. Mỗi thẻ hiển thị trung tâm, trạng thái đang chờ và hai hành động Accept hoặc Reject. Sau khi Accept thành công, app refetch hồ sơ giáo viên; nếu `mã chi nhánh` đã được gắn, bạn sẽ vào Home và các menu dạy học.\nVì Accept đổi toàn bộ phạm vi dữ liệu, hãy kiểm tra kỹ tên trung tâm trước khi bấm. Nếu bạn làm cho nhiều cơ sở thuộc cùng chuỗi, chỉ nhận lời mời đúng đơn vị đã phân công; các lời mời khác cần hỏi lại quản lý.\n### Thao tác an toàn\n- Mở tab Invitations.\n- Đọc tên trung tâm trên từng invitation card.\n- Bấm Accept nếu đúng nơi làm việc đã xác nhận.\n- Bấm Reject khi lời mời sai hoặc không còn hiệu lực.\n- Sau khi Accept, chờ app reload rồi kiểm tra Home, Schedule và Lớp học.\n### Cạm bẫy thường gặp\nKhông bấm Accept chỉ để thử. Nếu lời mời sai, dữ liệu app sẽ chuyển sang trung tâm đó và mọi lịch, lớp, chat đều thay đổi theo phạm vi mới.",
            "en": "## Handle center invitations\n\nOn the Invitations screen, the teacher should treat the signed-in account as the source of truth. The Invitations tab shows pending invitations with Accept or Reject for each center. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Accepting the wrong center changes the whole app data scope; rejecting the wrong invitation forces the manager to resend it. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nAccepting the wrong center changes the whole app data scope; rejecting the wrong invitation forces the manager to resend it.",
            "zh": "## 处理中心邀请\n\n在 Invitations 页面，教师应把当前登录账号当作唯一可信来源。Invitations 标签显示待处理邀请，并为每个中心提供 Accept 或 Reject。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。接受错误中心会改变整个应用的数据范围；误拒邀请会让管理员重新发送。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n接受错误中心会改变整个应用的数据范围；误拒邀请会让管理员重新发送。",
            "th": "## จัดการคำเชิญจากศูนย์\n\nในหน้าจอ Invitations ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง แท็บ Invitations แสดงคำเชิญ pending พร้อมปุ่ม Accept หรือ Reject ของแต่ละศูนย์ แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน Accept ผิดศูนย์จะเปลี่ยนขอบเขตข้อมูลทั้งแอป ส่วน Reject ผิดทำให้ผู้จัดการต้องส่งคำเชิญใหม่ หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nAccept ผิดศูนย์จะเปลี่ยนขอบเขตข้อมูลทั้งแอป ส่วน Reject ผิดทำให้ผู้จัดการต้องส่งคำเชิญใหม่",
            "id": "## Menangani undangan pusat\n\nDi layar Invitations, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Tab Invitations menampilkan undangan pending dengan tombol Accept atau Reject untuk tiap pusat. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Accept pusat yang salah mengubah cakupan data seluruh app; Reject salah memaksa manajer mengirim ulang. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nAccept pusat yang salah mengubah cakupan data seluruh app; Reject salah memaksa manajer mengirim ulang.",
            "ms": "## Mengurus jemputan pusat\n\nDalam skrin Invitations, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Tab Invitations memaparkan jemputan pending dengan butang Accept atau Reject untuk setiap pusat. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Accept pusat yang salah menukar skop data seluruh app; Reject salah memaksa pengurus menghantar semula. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nAccept pusat yang salah menukar skop data seluruh app; Reject salah memaksa pengurus menghantar semula."
          },
          "practicePath": "/?tab=invitations",
          "practiceLabel": {
            "vi": "Mở Invitations",
            "en": "Open Invitations",
            "zh": "打开 Invitations",
            "th": "เปิด Invitations",
            "id": "Buka Invitations",
            "ms": "Buka Invitations"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-understand-account-scope",
          "title": {
            "vi": "Hiểu phạm vi tài khoản giáo viên",
            "en": "Understand teacher account scope",
            "zh": "了解教师账号范围",
            "th": "เข้าใจขอบเขตบัญชีครู",
            "id": "Memahami cakupan akun guru",
            "ms": "Memahami skop akaun guru"
          },
          "content": {
            "vi": "## Teacher chỉ thấy phần được giao cho chính mình\nSau onboarding, app dùng `mã giáo viên` và `mã chi nhánh` của hồ sơ đang đăng nhập để gọi Schedule, Lớp học, Assignments, Báo cáo, Messages và Thông báo. Điều đó có nghĩa là giáo viên không cần chọn chi nhánh thủ công, cũng không được truyền ID của giáo viên khác để xem thêm lớp.\nNếu một lớp chưa hiện, nguyên nhân thường là trung tâm chưa phân công hoặc lịch chưa nằm trong khoảng thời gian app đang tải. Cách xử lý đúng là báo academic hoặc quản lý chi nhánh kiểm tra phân công, không tự tạo bản ghi thay cho người khác.\n### Thao tác an toàn\n- Kiểm tra Home sau khi nhận lời mời để chắc app đã vào đúng trung tâm.\n- Mở Schedule và Lớp học để xác nhận lớp được giao.\n- Khi thiếu lớp, gửi tên lớp và thời điểm cho trung tâm kiểm tra.\n- Chỉ thao tác trên buổi học, học viên và bài tập xuất hiện trong app.\n- Sau khi đổi trung tâm hoặc đăng nhập lại, tải lại trang trước khi kết luận dữ liệu mất.\n### Cạm bẫy thường gặp\nĐừng chia sẻ tài khoản giữa nhiều giáo viên trong cùng lớp. Dấu vết check-in, điểm danh, chấm điểm và chat sẽ bị gắn sai người.",
            "en": "## Understand teacher account scope\n\nOn the Profile screen, the teacher should treat the signed-in account as the source of truth. Home and the main tabs work fully only when the teacher has both teacherId and partnerId. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Class data is scoped to the signed-in teacher; using another teacherId is a security mistake and is usually blocked by the backend. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nClass data is scoped to the signed-in teacher; using another teacherId is a security mistake and is usually blocked by the backend.",
            "zh": "## 了解教师账号范围\n\n在 Profile 页面，教师应把当前登录账号当作唯一可信来源。只有同时具备 teacherId 和 partnerId，Home 与主标签才完整工作。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。班级数据按当前教师限制；使用他人 teacherId 是安全错误，通常会被后端拦截。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n班级数据按当前教师限制；使用他人 teacherId 是安全错误，通常会被后端拦截。",
            "th": "## เข้าใจขอบเขตบัญชีครู\n\nในหน้าจอ Profile ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Home และแท็บหลักทำงานเต็มที่เมื่อครูมีทั้ง teacherId และ partnerId แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ข้อมูลชั้นถูกจำกัดตามครูที่เข้าสู่ระบบ การใช้ teacherId คนอื่นเป็นข้อผิดพลาดด้านความปลอดภัยและมักถูก backend บล็อก หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nข้อมูลชั้นถูกจำกัดตามครูที่เข้าสู่ระบบ การใช้ teacherId คนอื่นเป็นข้อผิดพลาดด้านความปลอดภัยและมักถูก backend บล็อก",
            "id": "## Memahami cakupan akun guru\n\nDi layar Profile, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Home dan tab utama bekerja penuh hanya saat guru memiliki teacherId dan partnerId. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Data kelas dicakup oleh guru yang login; memakai teacherId orang lain adalah kesalahan keamanan dan biasanya diblokir backend. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nData kelas dicakup oleh guru yang login; memakai teacherId orang lain adalah kesalahan keamanan dan biasanya diblokir backend.",
            "ms": "## Memahami skop akaun guru\n\nDalam skrin Profile, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Home dan tab utama berfungsi penuh hanya apabila guru mempunyai teacherId dan partnerId. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Data kelas diskopkan kepada guru yang log masuk; menggunakan teacherId orang lain ialah kesilapan keselamatan dan biasanya disekat backend. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nData kelas diskopkan kepada guru yang log masuk; menggunakan teacherId orang lain ialah kesilapan keselamatan dan biasanya disekat backend."
          },
          "practicePath": "/?scope=home",
          "practiceLabel": {
            "vi": "Mở Home",
            "en": "Open Home",
            "zh": "打开 Home",
            "th": "เปิด Home",
            "id": "Buka Home",
            "ms": "Buka Home"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Khi chưa có `partnerId`, vì sao giáo viên chưa thấy Schedule?",
              "en": "When partnerId is missing, why does the teacher not see Schedule?",
              "zh": "缺少 partnerId 时，为什么教师看不到 Schedule？",
              "th": "เมื่อไม่มี partnerId ทำไมครูไม่เห็น Schedule?",
              "id": "Saat partnerId belum ada, mengapa guru belum melihat Schedule?",
              "ms": "Apabila partnerId belum ada, mengapa guru belum melihat Schedule?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Vì app giữ giáo viên ở onboarding cho tới khi thuộc trung tâm",
                  "en": "Because the app keeps the teacher in onboarding until center membership exists",
                  "zh": "因为应用会让教师停留在 onboarding，直到加入中心",
                  "th": "เพราะแอปให้ครูอยู่ใน onboarding จนกว่าจะมีสังกัดศูนย์",
                  "id": "Karena app menahan guru di onboarding sampai punya pusat",
                  "ms": "Kerana app menahan guru di onboarding sehingga mempunyai pusat"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mượn `teacherId` của giáo viên khác",
                  "en": "Borrow another teacher's teacherId",
                  "zh": "借用其他教师的 teacherId",
                  "th": "ยืม teacherId ของครูคนอื่น",
                  "id": "Meminjam teacherId guru lain",
                  "ms": "Meminjam teacherId guru lain"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tạo dữ liệu ngoài MoovPark rồi gửi sau",
                  "en": "Create data outside MoovPark and send it later",
                  "zh": "在 MoovPark 外创建数据之后再发",
                  "th": "สร้างข้อมูลนอก MoovPark แล้วค่อยส่ง",
                  "id": "Membuat data di luar MoovPark lalu mengirim nanti",
                  "ms": "Mencipta data di luar MoovPark kemudian menghantar kemudian"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Nhập URL đoán tay để mở màn bị thiếu",
                  "en": "Type a guessed URL to open a missing screen",
                  "zh": "手工猜 URL 打开缺失页面",
                  "th": "พิมพ์ URL เดาเพื่อเปิดหน้าที่ไม่มี",
                  "id": "Mengetik URL tebakan untuk membuka layar hilang",
                  "ms": "Menaip URL tekaan untuk membuka skrin hilang"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Schedule chỉ hoạt động sau khi hồ sơ có partnerId; các cách còn lại đều phá scope hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Schedule works only after partnerId is present; the other choices break scope or create external records.",
              "zh": "Schedule 只有在有 partnerId 后才工作；其他方式都会破坏范围或制造外部记录。",
              "th": "Schedule ทำงานหลังมี partnerId เท่านั้น ตัวเลือกอื่นทำลาย scope หรือสร้างข้อมูลนอกระบบ",
              "id": "Schedule bekerja setelah partnerId ada; pilihan lain merusak scope atau membuat catatan luar.",
              "ms": "Schedule berfungsi selepas partnerId ada; pilihan lain merosakkan skop atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Trước khi bấm Accept lời mời, giáo viên cần kiểm tra gì?",
              "en": "Before accepting an invitation, what should the teacher check?",
              "zh": "接受邀请前教师应检查什么？",
              "th": "ก่อน Accept คำเชิญ ครูควรตรวจอะไร?",
              "id": "Sebelum Accept undangan, apa yang perlu dicek guru?",
              "ms": "Sebelum Accept jemputan, apa yang perlu disemak guru?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tên trung tâm trên invitation card",
                  "en": "The center name on the invitation card",
                  "zh": "邀请卡上的中心名称",
                  "th": "ชื่อศูนย์บน invitation card",
                  "id": "Nama pusat pada invitation card",
                  "ms": "Nama pusat pada invitation card"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Màu của nút Accept",
                  "en": "The color of the Accept button",
                  "zh": "Accept 按钮颜色",
                  "th": "สีของปุ่ม Accept",
                  "id": "Warna tombol Accept",
                  "ms": "Warna butang Accept"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Số thông báo chưa đọc",
                  "en": "Unread notification count",
                  "zh": "未读通知数量",
                  "th": "จำนวนแจ้งเตือนยังไม่อ่าน",
                  "id": "Jumlah notifikasi belum dibaca",
                  "ms": "Bilangan pemberitahuan belum dibaca"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Lớp của giáo viên khác",
                  "en": "Another teacher's class",
                  "zh": "其他教师的班级",
                  "th": "ชั้นของครูคนอื่น",
                  "id": "Kelas guru lain",
                  "ms": "Kelas guru lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Accept gắn tài khoản vào trung tâm đó, nên tên trung tâm là dữ kiện cần xác nhận trước.",
              "en": "Accept links the account to that center, so the center name must be verified first.",
              "zh": "Accept 会把账号绑定到该中心，因此必须先确认中心名称。",
              "th": "Accept ผูกบัญชีกับศูนย์นั้น จึงต้องยืนยันชื่อศูนย์ก่อน",
              "id": "Accept menghubungkan akun ke pusat tersebut, jadi nama pusat harus dipastikan dulu.",
              "ms": "Accept memautkan akaun kepada pusat itu, jadi nama pusat mesti disahkan dahulu."
            }
          },
          {
            "question": {
              "vi": "Cách xử lý đúng khi lớp chưa xuất hiện sau khi đã vào trung tâm là gì?",
              "en": "What is correct when a class does not appear after center membership?",
              "zh": "加入中心后班级仍未出现，应如何处理？",
              "th": "ถ้าเข้าศูนย์แล้วแต่ชั้นยังไม่ขึ้น ควรทำอย่างไร?",
              "id": "Jika sudah bergabung tetapi kelas belum muncul, apa yang benar?",
              "ms": "Jika sudah menyertai tetapi kelas belum muncul, apa yang betul?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Báo academic hoặc quản lý kiểm tra phân công teacher",
                  "en": "Ask academic or manager to check teacher assignment",
                  "zh": "请教务或管理者检查教师分配",
                  "th": "แจ้ง academic หรือผู้จัดการตรวจการมอบหมายครู",
                  "id": "Minta akademik atau manajer memeriksa penugasan guru",
                  "ms": "Minta akademik atau pengurus menyemak tugasan guru"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mượn `teacherId` của giáo viên khác",
                  "en": "Borrow another teacher's teacherId",
                  "zh": "借用其他教师的 teacherId",
                  "th": "ยืม teacherId ของครูคนอื่น",
                  "id": "Meminjam teacherId guru lain",
                  "ms": "Meminjam teacherId guru lain"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tạo dữ liệu ngoài MoovPark rồi gửi sau",
                  "en": "Create data outside MoovPark and send it later",
                  "zh": "在 MoovPark 外创建数据之后再发",
                  "th": "สร้างข้อมูลนอก MoovPark แล้วค่อยส่ง",
                  "id": "Membuat data di luar MoovPark lalu mengirim nanti",
                  "ms": "Mencipta data di luar MoovPark kemudian menghantar kemudian"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Nhập URL đoán tay để mở màn bị thiếu",
                  "en": "Type a guessed URL to open a missing screen",
                  "zh": "手工猜 URL 打开缺失页面",
                  "th": "พิมพ์ URL เดาเพื่อเปิดหน้าที่ไม่มี",
                  "id": "Mengetik URL tebakan untuk membuka layar hilang",
                  "ms": "Menaip URL tekaan untuk membuka skrin hilang"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Classes được scope theo phân công; thiếu lớp phải sửa nguồn phân công, không thao tác vòng.",
              "en": "Classes are scoped by assignment; missing classes must be fixed at assignment source.",
              "zh": "Classes 按分配限制；缺班级应从分配源头修正。",
              "th": "Classes ถูก scope ตามการมอบหมาย ต้องแก้ที่ต้นทาง",
              "id": "Classes dicakup oleh penugasan; kelas hilang diperbaiki di sumber penugasan.",
              "ms": "Classes diskopkan oleh tugasan; kelas hilang dibaiki pada sumber tugasan."
            }
          },
          {
            "question": {
              "vi": "Khi cập nhật chứng chỉ, lựa chọn nào an toàn?",
              "en": "When updating certificates, which choice is safe?",
              "zh": "更新证书时哪项安全？",
              "th": "เมื่ออัปเดตใบรับรอง ตัวเลือกใดปลอดภัย?",
              "id": "Saat memperbarui sertifikat, pilihan mana aman?",
              "ms": "Apabila mengemas kini sijil, pilihan mana selamat?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Upload file đúng người trong Edit Profile",
                  "en": "Upload the correct person's file in Edit Profile",
                  "zh": "在 Edit Profile 上传本人正确文件",
                  "th": "อัปโหลดไฟล์ของตัวเองที่ถูกต้องใน Edit Profile",
                  "id": "Unggah file orang yang benar di Edit Profile",
                  "ms": "Muat naik fail orang yang betul dalam Edit Profile"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gửi file qua chat riêng cho quản lý",
                  "en": "Send the file privately to the manager",
                  "zh": "通过私聊发给管理者",
                  "th": "ส่งไฟล์ส่วนตัวให้ผู้จัดการ",
                  "id": "Kirim file lewat chat pribadi ke manajer",
                  "ms": "Hantar fail melalui chat peribadi kepada pengurus"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dùng file của đồng nghiệp cùng bằng cấp",
                  "en": "Use a colleague's certificate file",
                  "zh": "使用同事证书文件",
                  "th": "ใช้ไฟล์ใบรับรองของเพื่อนร่วมงาน",
                  "id": "Memakai file sertifikat rekan",
                  "ms": "Menggunakan fail sijil rakan"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Để trống rồi nói miệng khi nhận lớp",
                  "en": "Leave it empty and explain verbally",
                  "zh": "留空后口头说明",
                  "th": "ปล่อยว่างแล้วบอกปากเปล่า",
                  "id": "Biarkan kosong lalu jelaskan lisan",
                  "ms": "Biarkan kosong lalu jelaskan lisan"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Hồ sơ chính thức phải nằm trong Edit Profile; các kênh riêng không tạo dấu vết duyệt ổn định.",
              "en": "The official profile belongs in Edit Profile; private channels do not create a stable review trail.",
              "zh": "正式档案应在 Edit Profile；私有渠道没有稳定审核痕迹。",
              "th": "โปรไฟล์ทางการต้องอยู่ใน Edit Profile ช่องทางส่วนตัวไม่มีร่องรอยอนุมัติที่มั่นคง",
              "id": "Profil resmi harus ada di Edit Profile; kanal pribadi tidak memberi jejak review stabil.",
              "ms": "Profil rasmi mesti dalam Edit Profile; saluran peribadi tidak memberi jejak semakan stabil."
            }
          },
          {
            "question": {
              "vi": "Vì sao không nên chia sẻ tài khoản giữa nhiều giáo viên?",
              "en": "Why should teachers not share one account?",
              "zh": "为什么教师不应共用账号？",
              "th": "ทำไมครูไม่ควรใช้บัญชีร่วมกัน?",
              "id": "Mengapa guru tidak boleh berbagi akun?",
              "ms": "Mengapa guru tidak patut berkongsi akaun?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dấu vết check-in, điểm danh, chấm điểm và chat sẽ gắn sai người",
                  "en": "Check-in, attendance, grading, and chat traces attach to the wrong person",
                  "zh": "签到、考勤、评分和聊天痕迹会挂错人",
                  "th": "ร่องรอย check-in, attendance, grading และ chat จะผูกผิดคน",
                  "id": "Jejak check-in, attendance, grading, dan chat menempel pada orang salah",
                  "ms": "Jejak check-in, attendance, grading dan chat melekat pada orang salah"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Vì app không có Profile",
                  "en": "Because the app has no Profile",
                  "zh": "因为应用没有 Profile",
                  "th": "เพราะแอปไม่มี Profile",
                  "id": "Karena app tidak punya Profile",
                  "ms": "Kerana app tiada Profile"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Vì Schedule sẽ tải nhanh hơn",
                  "en": "Because Schedule loads faster",
                  "zh": "因为 Schedule 会更快",
                  "th": "เพราะ Schedule จะโหลดเร็วขึ้น",
                  "id": "Karena Schedule akan lebih cepat",
                  "ms": "Kerana Schedule akan lebih cepat"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Vì sẽ tự tạo lớp mới",
                  "en": "Because it automatically creates new classes",
                  "zh": "因为会自动创建新班级",
                  "th": "เพราะจะสร้างชั้นใหม่อัตโนมัติ",
                  "id": "Karena akan membuat kelas baru otomatis",
                  "ms": "Kerana akan mencipta kelas baharu automatik"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tất cả thao tác nghiệp vụ gắn với teacher đang đăng nhập, nên dùng chung tài khoản làm sai audit trail.",
              "en": "All operational actions attach to the signed-in teacher, so shared accounts corrupt the audit trail.",
              "zh": "所有业务操作都挂在当前教师下，共用账号会破坏审计轨迹。",
              "th": "ทุกงานผูกกับครูที่ login บัญชีร่วมทำให้ audit trail ผิด",
              "id": "Semua aksi melekat pada guru login; akun bersama merusak audit trail.",
              "ms": "Semua aksi melekat pada guru login; akaun bersama merosakkan audit trail."
            }
          },
          {
            "question": {
              "vi": "Nếu gửi nhầm hồ sơ Apply, giáo viên nên làm gì?",
              "en": "If an Apply request was sent to the wrong center, what should the teacher do?",
              "zh": "Apply 申请发错中心后应怎么做？",
              "th": "ถ้าส่ง Apply ผิดศูนย์ควรทำอย่างไร?",
              "id": "Jika Apply terkirim ke pusat salah, apa yang harus dilakukan?",
              "ms": "Jika Apply dihantar ke pusat salah, apa yang perlu dibuat?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Báo trung tâm để họ reject hoặc xử lý hồ sơ sai",
                  "en": "Tell the center so they can reject or handle the wrong request",
                  "zh": "通知中心拒绝或处理错误申请",
                  "th": "แจ้งศูนย์ให้ reject หรือจัดการคำขอผิด",
                  "id": "Beri tahu pusat agar mereka reject atau menangani permintaan salah",
                  "ms": "Maklumkan pusat supaya mereka reject atau mengurus permintaan salah"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gửi lặp lại thật nhiều lần",
                  "en": "Send it again many times",
                  "zh": "反复提交很多次",
                  "th": "ส่งซ้ำหลายครั้ง",
                  "id": "Kirim berulang kali",
                  "ms": "Hantar berulang kali"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tạo tài khoản mới",
                  "en": "Create a new account",
                  "zh": "新建账号",
                  "th": "สร้างบัญชีใหม่",
                  "id": "Buat akun baru",
                  "ms": "Cipta akaun baharu"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Nhập URL Schedule để bỏ qua onboarding",
                  "en": "Type the Schedule URL to skip onboarding",
                  "zh": "输入 Schedule URL 跳过 onboarding",
                  "th": "พิมพ์ URL Schedule เพื่อข้าม onboarding",
                  "id": "Ketik URL Schedule untuk melewati onboarding",
                  "ms": "Taip URL Schedule untuk melangkau onboarding"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Hồ sơ sai cần được xử lý ở luồng duyệt; gửi lặp hoặc tạo tài khoản mới chỉ làm dữ liệu rối hơn.",
              "en": "The wrong request should be handled in the approval flow; repeats or new accounts make data messier.",
              "zh": "错误申请应在审核流程处理；重复提交或新账号只会让数据更乱。",
              "th": "คำขอผิดควรจัดการใน flow อนุมัติ การส่งซ้ำหรือสร้างบัญชีใหม่ทำให้ข้อมูลยุ่ง",
              "id": "Permintaan salah perlu ditangani di alur approval; pengulangan atau akun baru membuat data kacau.",
              "ms": "Permintaan salah perlu diurus dalam aliran approval; ulangan atau akaun baharu membuat data kacau."
            }
          }
        ]
      }
    },
    {
      "title": {
        "vi": "Lịch dạy và điểm danh",
        "en": "Schedule, check-in, and attendance",
        "zh": "课表、签到与考勤",
        "th": "ตาราง เช็กอิน และการเข้าเรียน",
        "id": "Jadwal, check-in, dan kehadiran",
        "ms": "Jadual, daftar masuk dan kehadiran"
      },
      "lessons": [
        {
          "slug": "teacher-read-weekly-schedule",
          "title": {
            "vi": "Đọc lịch tuần và chi tiết buổi",
            "en": "Read weekly schedule and session detail",
            "zh": "查看周课表和课次详情",
            "th": "อ่านตารางสัปดาห์และรายละเอียดคาบ",
            "id": "Membaca jadwal mingguan dan detail sesi",
            "ms": "Membaca jadual mingguan dan butiran sesi"
          },
          "content": {
            "vi": "## Schedule là bản đồ làm việc trong tuần\nMàn Schedule hiển thị dải ngày từ thứ hai đến chủ nhật, nút Previous week, Next week và nút Today. Mỗi ngày có số buổi bằng chấm nhỏ; bấm vào ngày sẽ thấy các ScheduleCard của lớp trong ngày đó.\nTrên mỗi card, giáo viên cần đọc tên lớp, giờ học và trạng thái trước khi mở chi tiết. Bấm card để vào Class detail của lớp hoặc bấm Điểm danh để đi thẳng sang màn điểm danh với `scheduleId`, `classId`, `className` và `time` đã truyền sẵn.\n### Thao tác an toàn\n- Bấm Today để quay về tuần hiện tại khi bị lạc lịch.\n- Dùng Previous week hoặc Next week khi cần xem lịch bù.\n- Chọn đúng ngày trên dải 7 ngày.\n- Đọc ScheduleCard trước khi bấm Điểm danh.\n- Mở Class detail nếu cần xem học viên, báo cáo hoặc bài tập của buổi.\n### Cạm bẫy thường gặp\nKhông điểm danh dựa trên thói quen “thứ ba lớp này luôn học giờ đó”. Lịch bù và đổi ca làm các buổi có tên giống nhau nhưng `scheduleId` khác nhau.",
            "en": "## Read weekly schedule and session detail\n\nOn the Schedule screen, the teacher should treat the signed-in account as the source of truth. Schedule has week navigation, a seven-day strip, and ScheduleCard entries for each session. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Choosing the wrong week or day makes the teacher open attendance for another session, especially with make-up lessons that share a class name. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nChoosing the wrong week or day makes the teacher open attendance for another session, especially with make-up lessons that share a class name.",
            "zh": "## 查看周课表和课次详情\n\n在 Schedule 页面，教师应把当前登录账号当作唯一可信来源。Schedule 提供周切换、七天日期条和每节课的 ScheduleCard。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。选错周或日期会打开其他课次的考勤，尤其是同名补课。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n选错周或日期会打开其他课次的考勤，尤其是同名补课。",
            "th": "## อ่านตารางสัปดาห์และรายละเอียดคาบ\n\nในหน้าจอ Schedule ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Schedule มีตัวเปลี่ยนสัปดาห์ แถบเจ็ดวัน และ ScheduleCard ของแต่ละคาบ แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน เลือกสัปดาห์หรือวันผิดทำให้เปิด attendance ของคาบอื่น โดยเฉพาะคาบชดเชยที่ชื่อชั้นเหมือนกัน หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nเลือกสัปดาห์หรือวันผิดทำให้เปิด attendance ของคาบอื่น โดยเฉพาะคาบชดเชยที่ชื่อชั้นเหมือนกัน",
            "id": "## Membaca jadwal mingguan dan detail sesi\n\nDi layar Schedule, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Schedule memiliki navigasi minggu, strip tujuh hari, dan ScheduleCard untuk setiap sesi. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Memilih minggu atau hari yang salah membuat guru membuka attendance sesi lain, terutama sesi pengganti dengan nama kelas sama. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMemilih minggu atau hari yang salah membuat guru membuka attendance sesi lain, terutama sesi pengganti dengan nama kelas sama.",
            "ms": "## Membaca jadual mingguan dan butiran sesi\n\nDalam skrin Schedule, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Schedule mempunyai navigasi minggu, jalur tujuh hari dan ScheduleCard bagi setiap sesi. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Memilih minggu atau hari yang salah membuat guru membuka attendance sesi lain, terutama sesi ganti dengan nama kelas sama. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMemilih minggu atau hari yang salah membuat guru membuka attendance sesi lain, terutama sesi ganti dengan nama kelas sama."
          },
          "practicePath": "/schedule?view=week",
          "practiceLabel": {
            "vi": "Mở Schedule",
            "en": "Open Schedule",
            "zh": "打开 Schedule",
            "th": "เปิด Schedule",
            "id": "Buka Schedule",
            "ms": "Buka Schedule"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-check-in-with-photo",
          "title": {
            "vi": "Check-in giáo viên có ảnh",
            "en": "Check in with a photo",
            "zh": "用照片签到",
            "th": "เช็กอินพร้อมภาพ",
            "id": "Check-in dengan foto",
            "ms": "Daftar masuk dengan foto"
          },
          "content": {
            "vi": "## Check-in là bằng chứng bạn có mặt ở buổi dạy\nTrong ScheduleCard, nút check-in mở CheckinSheet. Sheet này yêu cầu ảnh và gửi lên hệ thống xử lý phía sau cùng `scheduleId` và `mã giáo viên` của phiên đăng nhập. Lịch sử check-in được tải lại khi mở Schedule, nên buổi đã check-in sẽ hiển thị trạng thái tương ứng.\nẢnh check-in nên là bằng chứng đủ rõ cho trung tâm đối chiếu, không phải ảnh màn hình hoặc file cũ trong máy. Nếu đang đứng lớp thay, vẫn dùng tài khoản của chính mình; trung tâm cần thấy đúng ai có mặt ở buổi đó.\n### Thao tác an toàn\n- Mở đúng ngày và đúng ScheduleCard.\n- Bấm check-in trên buổi sắp dạy.\n- Chọn hoặc chụp ảnh rõ, đúng thời điểm.\n- Gửi một lần và chờ phản hồi.\n- Nếu lỗi mạng, quay lại Schedule xem buổi đã được đánh dấu chưa rồi mới gửi lại.\n### Cạm bẫy thường gặp\nKhông gửi ảnh qua chat để nhờ lễ tân check-in hộ. Check-in hộ làm mất dấu vết mã giáo viên và có thể ảnh hưởng bảng lương hoặc kiểm tra vận hành.",
            "en": "## Check in with a photo\n\nOn the Schedule screen, the teacher should treat the signed-in account as the source of truth. CheckinSheet opens from ScheduleCard and uploads the image file with scheduleId and teacherId. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Retrying repeatedly after network errors can make check-in look duplicated; reopen the session to confirm status. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nRetrying repeatedly after network errors can make check-in look duplicated; reopen the session to confirm status.",
            "zh": "## 用照片签到\n\n在 Schedule 页面，教师应把当前登录账号当作唯一可信来源。CheckinSheet 从 ScheduleCard 打开，并上传图片、scheduleId 与 teacherId。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。网络错误后反复重试可能造成重复签到感；应回到课次确认状态。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n网络错误后反复重试可能造成重复签到感；应回到课次确认状态。",
            "th": "## เช็กอินพร้อมภาพ\n\nในหน้าจอ Schedule ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง CheckinSheet เปิดจาก ScheduleCard และอัปโหลดภาพพร้อม scheduleId กับ teacherId แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ส่งซ้ำหลายครั้งหลังเครือข่ายผิดพลาดอาจทำให้ดูเหมือนเช็กอินซ้ำ ต้องกลับไปตรวจสถานะคาบ หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nส่งซ้ำหลายครั้งหลังเครือข่ายผิดพลาดอาจทำให้ดูเหมือนเช็กอินซ้ำ ต้องกลับไปตรวจสถานะคาบ",
            "id": "## Check-in dengan foto\n\nDi layar Schedule, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. CheckinSheet dibuka dari ScheduleCard dan mengunggah gambar dengan scheduleId serta teacherId. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Mencoba ulang berkali-kali setelah error jaringan dapat membuat check-in tampak ganda; buka ulang sesi untuk memastikan status. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMencoba ulang berkali-kali setelah error jaringan dapat membuat check-in tampak ganda; buka ulang sesi untuk memastikan status.",
            "ms": "## Daftar masuk dengan foto\n\nDalam skrin Schedule, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. CheckinSheet dibuka daripada ScheduleCard dan memuat naik imej bersama scheduleId dan teacherId. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Mencuba semula berkali-kali selepas ralat rangkaian boleh membuat daftar masuk kelihatan berganda; buka semula sesi untuk mengesahkan status. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMencuba semula berkali-kali selepas ralat rangkaian boleh membuat daftar masuk kelihatan berganda; buka semula sesi untuk mengesahkan status."
          },
          "practicePath": "/schedule?action=checkin",
          "practiceLabel": {
            "vi": "Mở Schedule",
            "en": "Open Schedule",
            "zh": "打开 Schedule",
            "th": "เปิด Schedule",
            "id": "Buka Schedule",
            "ms": "Buka Schedule"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-record-student-attendance",
          "title": {
            "vi": "Ghi điểm danh đúng buổi và đúng học viên",
            "en": "Record attendance for the right session and students",
            "zh": "为正确课次和学员记录考勤",
            "th": "บันทึกการเข้าเรียนให้ถูกคาบและนักเรียน",
            "id": "Mencatat kehadiran untuk sesi dan siswa yang benar",
            "ms": "Merekod kehadiran untuk sesi dan pelajar yang betul"
          },
          "content": {
            "vi": "## Điểm danh phải kết thúc trạng thái đang chờ\nMàn Điểm danh tải danh sách học viên của lớp, bản ghi Điểm danh cũ và leave request của đúng `scheduleId`. Mỗi học viên bắt đầu ở đang chờ nếu chưa có dữ liệu. Giáo viên phải chọn có mặt, đi muộn hoặc vắng cho từng em; học viên có leave request đang chờ hoặc approved được hiển thị riêng và không nên ghi đè.\nNút All Present và All Absent chỉ là công cụ tăng tốc, không thay cho việc đọc danh sách. Trước khi Submit Điểm danh, hãy nhìn số đang chờ ở thanh tổng kết. Nếu còn đang chờ, màn hình sẽ báo lỗi và không gửi.\n### Thao tác an toàn\n- Vào Điểm danh từ ScheduleCard của đúng buổi.\n- Đọc tên lớp và giờ ở phần đầu màn hình.\n- Xử lý học viên có badge leave trước.\n- Dùng có mặt, đi muộn, vắng cho từng học viên còn lại.\n- Chỉ bấm Submit Điểm danh khi pendingCount bằng 0.\n### Cạm bẫy thường gặp\nĐừng sửa điểm danh của buổi khác để “bù” cho hôm nay. Báo cáo học tập và MoovPass dựa vào đúng `scheduleId`, nên sửa nhầm ngày sẽ làm lệch nhiều nơi.",
            "en": "## Record attendance for the right session and students\n\nOn the Attendance screen, the teacher should treat the signed-in account as the source of truth. Attendance receives scheduleId and classId from ScheduleCard, then loads students, existing attendance, and leave requests. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Submit is blocked while students remain PENDING; using All Present without reading leave requests corrupts data. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nSubmit is blocked while students remain PENDING; using All Present without reading leave requests corrupts data.",
            "zh": "## 为正确课次和学员记录考勤\n\n在 Attendance 页面，教师应把当前登录账号当作唯一可信来源。Attendance 从 ScheduleCard 接收 scheduleId 与 classId，然后加载学员、已有考勤和请假。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。仍有 PENDING 学员时 Submit 会被拦截；不看请假就 All Present 会破坏数据。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n仍有 PENDING 学员时 Submit 会被拦截；不看请假就 All Present 会破坏数据。",
            "th": "## บันทึกการเข้าเรียนให้ถูกคาบและนักเรียน\n\nในหน้าจอ Attendance ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Attendance รับ scheduleId และ classId จาก ScheduleCard แล้วโหลดนักเรียน attendance เดิม และ leave requests แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน Submit จะถูกบล็อกเมื่อยังมีนักเรียน PENDING การกด All Present โดยไม่อ่าน leave request ทำให้ข้อมูลผิด หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nSubmit จะถูกบล็อกเมื่อยังมีนักเรียน PENDING การกด All Present โดยไม่อ่าน leave request ทำให้ข้อมูลผิด",
            "id": "## Mencatat kehadiran untuk sesi dan siswa yang benar\n\nDi layar Attendance, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Attendance menerima scheduleId dan classId dari ScheduleCard, lalu memuat siswa, attendance lama, dan leave requests. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Submit diblokir jika masih ada siswa PENDING; All Present tanpa membaca leave request merusak data. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nSubmit diblokir jika masih ada siswa PENDING; All Present tanpa membaca leave request merusak data.",
            "ms": "## Merekod kehadiran untuk sesi dan pelajar yang betul\n\nDalam skrin Attendance, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Attendance menerima scheduleId dan classId daripada ScheduleCard, lalu memuat pelajar, attendance lama dan leave requests. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Submit disekat jika masih ada pelajar PENDING; All Present tanpa membaca leave request merosakkan data. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nSubmit disekat jika masih ada pelajar PENDING; All Present tanpa membaca leave request merosakkan data."
          },
          "practicePath": "/attendance?mode=session",
          "practiceLabel": {
            "vi": "Mở Điểm danh",
            "en": "Open Attendance",
            "zh": "打开 Attendance",
            "th": "เปิด Attendance",
            "id": "Buka Attendance",
            "ms": "Buka Attendance"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-handle-leave-requests",
          "title": {
            "vi": "Xem và xử lý đơn nghỉ trong lớp phụ trách",
            "en": "Handle leave requests in assigned classes",
            "zh": "处理负责班级的请假",
            "th": "จัดการคำขอลาในชั้นที่รับผิดชอบ",
            "id": "Menangani izin di kelas yang ditugaskan",
            "ms": "Mengurus cuti dalam kelas ditugaskan"
          },
          "content": {
            "vi": "## Leave request không phải một ghi chú bên lề\nTrong Điểm danh, học viên có đơn nghỉ sẽ hiện trạng thái đã xin nghỉ hoặc nghỉ đã duyệt. Giáo viên cần đọc trạng thái này trước khi bấm All Present hoặc All Absent. Nếu đơn đã approved, đó là thông tin chính thức để giải thích vì sao học viên không có mặt.\nVới đơn đang chờ, giáo viên không tự biến thành approved nếu quy trình của trung tâm yêu cầu academic hoặc lễ tân xử lý. Việc của giáo viên là ghi nhận thực tế buổi học và để trạng thái đơn nghỉ được thể hiện rõ trong báo cáo.\n### Thao tác an toàn\n- Mở Điểm danh của đúng buổi học.\n- Nhìn badge leave bên dưới tên học viên.\n- Không ghi đè học viên đang nghỉ đã duyệt.\n- Với đã xin nghỉ, hỏi quy trình trung tâm trước khi kết luận vắng.\n- Submit sau khi mọi học viên còn lại đã có trạng thái rõ.\n### Cạm bẫy thường gặp\nĐừng dùng All Absent khi lớp có nhiều đơn nghỉ. Một cú bấm nhanh có thể biến dữ liệu hợp lệ của phụ huynh thành vắng không lý do.",
            "en": "## Handle leave requests in assigned classes\n\nOn the Attendance screen, the teacher should treat the signed-in account as the source of truth. Leave requests load inside Attendance and appear as LEAVE_REQUESTED or LEAVE_APPROVED. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Marking an approved-leave student absent makes parent reports conflict with the leave request. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nMarking an approved-leave student absent makes parent reports conflict with the leave request.",
            "zh": "## 处理负责班级的请假\n\n在 Attendance 页面，教师应把当前登录账号当作唯一可信来源。请假请求在 Attendance 中加载，并显示为 LEAVE_REQUESTED 或 LEAVE_APPROVED。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。把已批准请假的学员标为缺勤，会让家长报告与请假单冲突。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n把已批准请假的学员标为缺勤，会让家长报告与请假单冲突。",
            "th": "## จัดการคำขอลาในชั้นที่รับผิดชอบ\n\nในหน้าจอ Attendance ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Leave requests โหลดใน Attendance และแสดงเป็น LEAVE_REQUESTED หรือ LEAVE_APPROVED แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ทำเครื่องหมาย absent ให้เด็กที่ leave approved แล้วทำให้รายงานผู้ปกครองขัดกับคำขอลา หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nทำเครื่องหมาย absent ให้เด็กที่ leave approved แล้วทำให้รายงานผู้ปกครองขัดกับคำขอลา",
            "id": "## Menangani izin di kelas yang ditugaskan\n\nDi layar Attendance, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Leave requests dimuat di Attendance dan muncul sebagai LEAVE_REQUESTED atau LEAVE_APPROVED. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Menandai siswa yang izinnya disetujui sebagai absent membuat laporan orang tua bertentangan dengan izin. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMenandai siswa yang izinnya disetujui sebagai absent membuat laporan orang tua bertentangan dengan izin.",
            "ms": "## Mengurus cuti dalam kelas ditugaskan\n\nDalam skrin Attendance, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Leave requests dimuat dalam Attendance dan muncul sebagai LEAVE_REQUESTED atau LEAVE_APPROVED. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Menanda pelajar leave approved sebagai absent membuat laporan ibu bapa bercanggah dengan cuti. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMenanda pelajar leave approved sebagai absent membuat laporan ibu bapa bercanggah dengan cuti."
          },
          "practicePath": "/attendance?filter=leave",
          "practiceLabel": {
            "vi": "Mở Điểm danh",
            "en": "Open Attendance",
            "zh": "打开 Attendance",
            "th": "เปิด Attendance",
            "id": "Buka Attendance",
            "ms": "Buka Attendance"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Lịch dạy: lựa chọn an toàn nhất ở tình huống 1 là gì?",
              "en": "Lịch dạy: what is the safest choice in situation 1?",
              "zh": "Lịch dạy：情境 1 中最安全的选择是什么？",
              "th": "Lịch dạy: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 1 คืออะไร?",
              "id": "Lịch dạy: pilihan paling aman pada situasi 1 apa?",
              "ms": "Lịch dạy: pilihan paling selamat dalam situasi 1 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mở ScheduleCard đúng ngày rồi mới vào Attendance",
                  "en": "Open the correct day's ScheduleCard before Attendance",
                  "zh": "先打开正确日期的 ScheduleCard 再进 Attendance",
                  "th": "เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance",
                  "id": "Buka ScheduleCard hari yang benar sebelum Attendance",
                  "ms": "Buka ScheduleCard hari betul sebelum Attendance"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Điểm danh theo trí nhớ",
                  "en": "Take attendance from memory",
                  "zh": "凭记忆点名",
                  "th": "เช็กชื่อตามความจำ",
                  "id": "Mencatat dari ingatan",
                  "ms": "Merekod daripada ingatan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi đè học viên có leave approved",
                  "en": "Override an approved leave",
                  "zh": "覆盖已批准请假",
                  "th": "ทับ leave approved",
                  "id": "Menimpa izin approved",
                  "ms": "Menimpa cuti approved"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi lại check-in liên tục sau lỗi mạng",
                  "en": "Retry check-in repeatedly after network error",
                  "zh": "网络错误后不断重试签到",
                  "th": "ส่ง check-in ซ้ำหลังเน็ตล้ม",
                  "id": "Mengulang check-in berkali-kali",
                  "ms": "Mengulang check-in berkali-kali"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1: Mở ScheduleCard đúng ngày rồi mới vào Attendance là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 1: Open the correct day's ScheduleCard before Attendance is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 1：先打开正确日期的 ScheduleCard 再进 Attendance 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1: เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 1: Buka ScheduleCard hari yang benar sebelum Attendance benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 1: Buka ScheduleCard hari betul sebelum Attendance betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lịch dạy: lựa chọn an toàn nhất ở tình huống 2 là gì?",
              "en": "Lịch dạy: what is the safest choice in situation 2?",
              "zh": "Lịch dạy：情境 2 中最安全的选择是什么？",
              "th": "Lịch dạy: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 2 คืออะไร?",
              "id": "Lịch dạy: pilihan paling aman pada situasi 2 apa?",
              "ms": "Lịch dạy: pilihan paling selamat dalam situasi 2 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mở ScheduleCard đúng ngày rồi mới vào Attendance",
                  "en": "Open the correct day's ScheduleCard before Attendance",
                  "zh": "先打开正确日期的 ScheduleCard 再进 Attendance",
                  "th": "เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance",
                  "id": "Buka ScheduleCard hari yang benar sebelum Attendance",
                  "ms": "Buka ScheduleCard hari betul sebelum Attendance"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Điểm danh theo trí nhớ",
                  "en": "Take attendance from memory",
                  "zh": "凭记忆点名",
                  "th": "เช็กชื่อตามความจำ",
                  "id": "Mencatat dari ingatan",
                  "ms": "Merekod daripada ingatan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi đè học viên có leave approved",
                  "en": "Override an approved leave",
                  "zh": "覆盖已批准请假",
                  "th": "ทับ leave approved",
                  "id": "Menimpa izin approved",
                  "ms": "Menimpa cuti approved"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi lại check-in liên tục sau lỗi mạng",
                  "en": "Retry check-in repeatedly after network error",
                  "zh": "网络错误后不断重试签到",
                  "th": "ส่ง check-in ซ้ำหลังเน็ตล้ม",
                  "id": "Mengulang check-in berkali-kali",
                  "ms": "Mengulang check-in berkali-kali"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2: Mở ScheduleCard đúng ngày rồi mới vào Attendance là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 2: Open the correct day's ScheduleCard before Attendance is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 2：先打开正确日期的 ScheduleCard 再进 Attendance 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2: เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 2: Buka ScheduleCard hari yang benar sebelum Attendance benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 2: Buka ScheduleCard hari betul sebelum Attendance betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lịch dạy: lựa chọn an toàn nhất ở tình huống 3 là gì?",
              "en": "Lịch dạy: what is the safest choice in situation 3?",
              "zh": "Lịch dạy：情境 3 中最安全的选择是什么？",
              "th": "Lịch dạy: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 3 คืออะไร?",
              "id": "Lịch dạy: pilihan paling aman pada situasi 3 apa?",
              "ms": "Lịch dạy: pilihan paling selamat dalam situasi 3 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mở ScheduleCard đúng ngày rồi mới vào Attendance",
                  "en": "Open the correct day's ScheduleCard before Attendance",
                  "zh": "先打开正确日期的 ScheduleCard 再进 Attendance",
                  "th": "เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance",
                  "id": "Buka ScheduleCard hari yang benar sebelum Attendance",
                  "ms": "Buka ScheduleCard hari betul sebelum Attendance"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Điểm danh theo trí nhớ",
                  "en": "Take attendance from memory",
                  "zh": "凭记忆点名",
                  "th": "เช็กชื่อตามความจำ",
                  "id": "Mencatat dari ingatan",
                  "ms": "Merekod daripada ingatan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi đè học viên có leave approved",
                  "en": "Override an approved leave",
                  "zh": "覆盖已批准请假",
                  "th": "ทับ leave approved",
                  "id": "Menimpa izin approved",
                  "ms": "Menimpa cuti approved"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi lại check-in liên tục sau lỗi mạng",
                  "en": "Retry check-in repeatedly after network error",
                  "zh": "网络错误后不断重试签到",
                  "th": "ส่ง check-in ซ้ำหลังเน็ตล้ม",
                  "id": "Mengulang check-in berkali-kali",
                  "ms": "Mengulang check-in berkali-kali"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3: Mở ScheduleCard đúng ngày rồi mới vào Attendance là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 3: Open the correct day's ScheduleCard before Attendance is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 3：先打开正确日期的 ScheduleCard 再进 Attendance 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3: เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 3: Buka ScheduleCard hari yang benar sebelum Attendance benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 3: Buka ScheduleCard hari betul sebelum Attendance betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lịch dạy: lựa chọn an toàn nhất ở tình huống 4 là gì?",
              "en": "Lịch dạy: what is the safest choice in situation 4?",
              "zh": "Lịch dạy：情境 4 中最安全的选择是什么？",
              "th": "Lịch dạy: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 4 คืออะไร?",
              "id": "Lịch dạy: pilihan paling aman pada situasi 4 apa?",
              "ms": "Lịch dạy: pilihan paling selamat dalam situasi 4 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mở ScheduleCard đúng ngày rồi mới vào Attendance",
                  "en": "Open the correct day's ScheduleCard before Attendance",
                  "zh": "先打开正确日期的 ScheduleCard 再进 Attendance",
                  "th": "เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance",
                  "id": "Buka ScheduleCard hari yang benar sebelum Attendance",
                  "ms": "Buka ScheduleCard hari betul sebelum Attendance"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Điểm danh theo trí nhớ",
                  "en": "Take attendance from memory",
                  "zh": "凭记忆点名",
                  "th": "เช็กชื่อตามความจำ",
                  "id": "Mencatat dari ingatan",
                  "ms": "Merekod daripada ingatan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi đè học viên có leave approved",
                  "en": "Override an approved leave",
                  "zh": "覆盖已批准请假",
                  "th": "ทับ leave approved",
                  "id": "Menimpa izin approved",
                  "ms": "Menimpa cuti approved"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi lại check-in liên tục sau lỗi mạng",
                  "en": "Retry check-in repeatedly after network error",
                  "zh": "网络错误后不断重试签到",
                  "th": "ส่ง check-in ซ้ำหลังเน็ตล้ม",
                  "id": "Mengulang check-in berkali-kali",
                  "ms": "Mengulang check-in berkali-kali"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4: Mở ScheduleCard đúng ngày rồi mới vào Attendance là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 4: Open the correct day's ScheduleCard before Attendance is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 4：先打开正确日期的 ScheduleCard 再进 Attendance 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4: เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 4: Buka ScheduleCard hari yang benar sebelum Attendance benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 4: Buka ScheduleCard hari betul sebelum Attendance betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lịch dạy: lựa chọn an toàn nhất ở tình huống 5 là gì?",
              "en": "Lịch dạy: what is the safest choice in situation 5?",
              "zh": "Lịch dạy：情境 5 中最安全的选择是什么？",
              "th": "Lịch dạy: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 5 คืออะไร?",
              "id": "Lịch dạy: pilihan paling aman pada situasi 5 apa?",
              "ms": "Lịch dạy: pilihan paling selamat dalam situasi 5 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mở ScheduleCard đúng ngày rồi mới vào Attendance",
                  "en": "Open the correct day's ScheduleCard before Attendance",
                  "zh": "先打开正确日期的 ScheduleCard 再进 Attendance",
                  "th": "เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance",
                  "id": "Buka ScheduleCard hari yang benar sebelum Attendance",
                  "ms": "Buka ScheduleCard hari betul sebelum Attendance"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Điểm danh theo trí nhớ",
                  "en": "Take attendance from memory",
                  "zh": "凭记忆点名",
                  "th": "เช็กชื่อตามความจำ",
                  "id": "Mencatat dari ingatan",
                  "ms": "Merekod daripada ingatan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi đè học viên có leave approved",
                  "en": "Override an approved leave",
                  "zh": "覆盖已批准请假",
                  "th": "ทับ leave approved",
                  "id": "Menimpa izin approved",
                  "ms": "Menimpa cuti approved"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi lại check-in liên tục sau lỗi mạng",
                  "en": "Retry check-in repeatedly after network error",
                  "zh": "网络错误后不断重试签到",
                  "th": "ส่ง check-in ซ้ำหลังเน็ตล้ม",
                  "id": "Mengulang check-in berkali-kali",
                  "ms": "Mengulang check-in berkali-kali"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5: Mở ScheduleCard đúng ngày rồi mới vào Attendance là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 5: Open the correct day's ScheduleCard before Attendance is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 5：先打开正确日期的 ScheduleCard 再进 Attendance 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5: เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 5: Buka ScheduleCard hari yang benar sebelum Attendance benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 5: Buka ScheduleCard hari betul sebelum Attendance betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lịch dạy: lựa chọn an toàn nhất ở tình huống 6 là gì?",
              "en": "Lịch dạy: what is the safest choice in situation 6?",
              "zh": "Lịch dạy：情境 6 中最安全的选择是什么？",
              "th": "Lịch dạy: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 6 คืออะไร?",
              "id": "Lịch dạy: pilihan paling aman pada situasi 6 apa?",
              "ms": "Lịch dạy: pilihan paling selamat dalam situasi 6 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mở ScheduleCard đúng ngày rồi mới vào Attendance",
                  "en": "Open the correct day's ScheduleCard before Attendance",
                  "zh": "先打开正确日期的 ScheduleCard 再进 Attendance",
                  "th": "เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance",
                  "id": "Buka ScheduleCard hari yang benar sebelum Attendance",
                  "ms": "Buka ScheduleCard hari betul sebelum Attendance"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Điểm danh theo trí nhớ",
                  "en": "Take attendance from memory",
                  "zh": "凭记忆点名",
                  "th": "เช็กชื่อตามความจำ",
                  "id": "Mencatat dari ingatan",
                  "ms": "Merekod daripada ingatan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi đè học viên có leave approved",
                  "en": "Override an approved leave",
                  "zh": "覆盖已批准请假",
                  "th": "ทับ leave approved",
                  "id": "Menimpa izin approved",
                  "ms": "Menimpa cuti approved"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi lại check-in liên tục sau lỗi mạng",
                  "en": "Retry check-in repeatedly after network error",
                  "zh": "网络错误后不断重试签到",
                  "th": "ส่ง check-in ซ้ำหลังเน็ตล้ม",
                  "id": "Mengulang check-in berkali-kali",
                  "ms": "Mengulang check-in berkali-kali"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6: Mở ScheduleCard đúng ngày rồi mới vào Attendance là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 6: Open the correct day's ScheduleCard before Attendance is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 6：先打开正确日期的 ScheduleCard 再进 Attendance 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6: เปิด ScheduleCard วันที่ถูกต้องก่อนเข้า Attendance ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 6: Buka ScheduleCard hari yang benar sebelum Attendance benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 6: Buka ScheduleCard hari betul sebelum Attendance betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          }
        ]
      }
    },
    {
      "title": {
        "vi": "Nội dung dạy và lớp học",
        "en": "Classes, lessons, and materials",
        "zh": "班级、课次与材料",
        "th": "ชั้นเรียน บทเรียน และสื่อ",
        "id": "Kelas, pelajaran, dan materi",
        "ms": "Kelas, pelajaran dan bahan"
      },
      "lessons": [
        {
          "slug": "teacher-read-assigned-classes",
          "title": {
            "vi": "Đọc danh sách lớp được phân công",
            "en": "Read assigned classes",
            "zh": "查看已分配班级",
            "th": "อ่านชั้นที่ได้รับมอบหมาย",
            "id": "Membaca kelas yang ditugaskan",
            "ms": "Membaca kelas yang ditugaskan"
          },
          "content": {
            "vi": "## Lớp học là danh sách lớp thật của giáo viên\nMàn Lớp học không phải danh mục toàn trung tâm. Nó gọi dữ liệu theo `mã giáo viên` và `mã chi nhánh`, rồi hiển thị những lớp bạn được phân công. Ô search chỉ lọc trong danh sách đang có; nó không tìm sang lớp của giáo viên khác.\nBấm một class card sẽ mở Class detail, nơi có học viên, lịch gần đây, báo cáo và bài tập theo buổi học. Đây là điểm xuất phát đúng khi bạn muốn chat với phụ huynh của học viên, tạo report cho một buổi hoặc xem bài tập gắn với lớp.\n### Thao tác an toàn\n- Mở Lớp học từ thanh điều hướng dưới cùng.\n- Dùng search theo tên lớp nếu danh sách dài.\n- Bấm đúng class card để vào Class detail.\n- Kiểm tra số học viên và subtitle trước khi thao tác tiếp.\n- Nếu lớp thiếu, báo academic kiểm tra phân công teacher.\n### Cạm bẫy thường gặp\nKhông dùng đường dẫn class của đồng nghiệp gửi qua chat. Nếu hệ thống xử lý phía sau chặn thì bạn mất thời gian; nếu đường dẫn trùng dạng nhưng khác phạm vi, bạn vẫn không có quyền xử lý dữ liệu đó.",
            "en": "## Read assigned classes\n\nOn the Classes screen, the teacher should treat the signed-in account as the source of truth. Classes lists the current teacher's classes, with search and class cards that open Class detail. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. A missing class usually means assignment or scope needs checking, not manual data creation. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA missing class usually means assignment or scope needs checking, not manual data creation.",
            "zh": "## 查看已分配班级\n\n在 Classes 页面，教师应把当前登录账号当作唯一可信来源。Classes 列出当前教师的班级，带搜索和打开 Class detail 的卡片。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。看不到班级通常表示分配或范围需要检查，而不是手工造数据。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n看不到班级通常表示分配或范围需要检查，而不是手工造数据。",
            "th": "## อ่านชั้นที่ได้รับมอบหมาย\n\nในหน้าจอ Classes ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Classes แสดงชั้นของครูปัจจุบัน มี search และการ์ดที่เปิด Class detail แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ไม่เห็นชั้นมักแปลว่าต้องตรวจการมอบหมายหรือ scope ไม่ใช่สร้างข้อมูลเอง หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nไม่เห็นชั้นมักแปลว่าต้องตรวจการมอบหมายหรือ scope ไม่ใช่สร้างข้อมูลเอง",
            "id": "## Membaca kelas yang ditugaskan\n\nDi layar Classes, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Classes menampilkan kelas guru saat ini, dengan search dan kartu yang membuka Class detail. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Kelas hilang biasanya berarti penugasan atau scope perlu dicek, bukan membuat data manual. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKelas hilang biasanya berarti penugasan atau scope perlu dicek, bukan membuat data manual.",
            "ms": "## Membaca kelas yang ditugaskan\n\nDalam skrin Classes, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Classes memaparkan kelas guru semasa, dengan search dan kad yang membuka Class detail. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Kelas hilang biasanya bermaksud tugasan atau skop perlu disemak, bukan mencipta data manual. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nKelas hilang biasanya bermaksud tugasan atau skop perlu disemak, bukan mencipta data manual."
          },
          "practicePath": "/classes",
          "practiceLabel": {
            "vi": "Mở Lớp học",
            "en": "Open Classes",
            "zh": "打开 Classes",
            "th": "เปิด Classes",
            "id": "Buka Classes",
            "ms": "Buka Classes"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-follow-course-and-lessons",
          "title": {
            "vi": "Xem chương trình, khoá, bài và file đính kèm",
            "en": "Follow programs, courses, lessons, and attachments",
            "zh": "查看项目、课程、课次和附件",
            "th": "ดูโปรแกรม คอร์ส บทเรียน และไฟล์แนบ",
            "id": "Mengikuti program, kursus, pelajaran, dan lampiran",
            "ms": "Mengikuti program, kursus, pelajaran dan lampiran"
          },
          "content": {
            "vi": "## Lessons là nơi tra giáo án đã xuất bản\nMàn Lessons bắt đầu bằng dropdown Select your program. Sau khi chọn program, app tải danh sách Khoá học; bấm course sẽ mở Lesson detail với lesson dropdown và nội dung bài. Giáo viên nên dùng màn này để đọc nội dung đã được trung tâm xuất bản, thay vì lấy file rời từ nguồn không kiểm soát.\nNếu một program không có Khoá học hoặc bài chưa hiện, hãy hỏi academic xem nội dung đã được publish chưa. Không tự sửa giáo trình trong tài khoản giáo viên; ứng dụng giáo viên là bề mặt đọc và dạy, không phải nơi quản trị chương trình.\n### Thao tác an toàn\n- Mở Lessons từ menu.\n- Chọn đúng program của lớp đang dạy.\n- Bấm course phù hợp cấp độ.\n- Trong Lesson detail, chọn lesson theo buổi học.\n- Tải hoặc mở attachment nếu bài có file đính kèm.\n### Cạm bẫy thường gặp\nĐừng dùng giáo án cũ trong máy khi Lessons đã có bản mới. Phụ huynh và báo cáo học tập sẽ kỳ vọng nội dung khớp chương trình đang publish.",
            "en": "## Follow programs, courses, lessons, and attachments\n\nOn the Lessons screen, the teacher should treat the signed-in account as the source of truth. Lessons lets the teacher choose a program, load courses by program, and open Lesson detail. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Choosing the wrong program makes the teacher prepare the wrong material even when the class name looks familiar. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nChoosing the wrong program makes the teacher prepare the wrong material even when the class name looks familiar.",
            "zh": "## 查看项目、课程、课次和附件\n\n在 Lessons 页面，教师应把当前登录账号当作唯一可信来源。Lessons 可选择 program，按 program 加载 courses，并打开 Lesson detail。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。选错 program 会让教师准备错误材料，即使班名看起来熟悉。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n选错 program 会让教师准备错误材料，即使班名看起来熟悉。",
            "th": "## ดูโปรแกรม คอร์ส บทเรียน และไฟล์แนบ\n\nในหน้าจอ Lessons ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Lessons ให้เลือก program โหลด courses ตาม program และเปิด Lesson detail แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน เลือก program ผิดทำให้ครูเตรียมสื่อผิด แม้ชื่อชั้นดูคุ้น หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nเลือก program ผิดทำให้ครูเตรียมสื่อผิด แม้ชื่อชั้นดูคุ้น",
            "id": "## Mengikuti program, kursus, pelajaran, dan lampiran\n\nDi layar Lessons, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Lessons memungkinkan memilih program, memuat courses berdasarkan program, dan membuka Lesson detail. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Memilih program salah membuat guru menyiapkan materi salah meski nama kelas familiar. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMemilih program salah membuat guru menyiapkan materi salah meski nama kelas familiar.",
            "ms": "## Mengikuti program, kursus, pelajaran dan lampiran\n\nDalam skrin Lessons, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Lessons membolehkan memilih program, memuat courses mengikut program dan membuka Lesson detail. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Memilih program salah membuat guru menyediakan bahan salah walaupun nama kelas biasa. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMemilih program salah membuat guru menyediakan bahan salah walaupun nama kelas biasa."
          },
          "practicePath": "/lessons?pick=program",
          "practiceLabel": {
            "vi": "Mở Lessons",
            "en": "Open Lessons",
            "zh": "打开 Lessons",
            "th": "เปิด Lessons",
            "id": "Buka Lessons",
            "ms": "Buka Lessons"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-prepare-a-session",
          "title": {
            "vi": "Checklist chuẩn bị trước buổi học",
            "en": "Prepare a session checklist",
            "zh": "课前准备清单",
            "th": "เช็กลิสต์ก่อนคาบเรียน",
            "id": "Checklist persiapan sesi",
            "ms": "Senarai semak persediaan sesi"
          },
          "content": {
            "vi": "## Chuẩn bị tốt bắt đầu từ buổi học cụ thể\nTrước mỗi buổi, mở Schedule và bấm đúng ScheduleCard để xem lớp, giờ, phòng và đường vào Class detail. Sau đó kiểm tra Lessons để biết bài dạy, file đính kèm, yêu cầu chuẩn bị dụng cụ hoặc nội dung cần nhắc phụ huynh.\nNếu lớp có học viên mới, hãy mở Class detail để đọc danh sách và nút chat phụ huynh nếu cần xác nhận thông tin. Chuẩn bị trong MoovPark giúp mọi trao đổi nằm đúng lớp, đúng buổi học, không bị rơi vào tin nhắn cá nhân.\n### Thao tác an toàn\n- Mở Schedule của ngày dạy.\n- Bấm Class detail từ ScheduleCard.\n- Kiểm tra danh sách học viên và buổi học gần nhất.\n- Mở Lessons để đọc bài tương ứng.\n- Dùng Messages hoặc chat lớp nếu cần nhắc phụ huynh trước buổi.\n### Cạm bẫy thường gặp\nKhông chuẩn bị bằng cách hỏi lại trong nhóm riêng mỗi lần. Dữ liệu lớp đã có trong MoovPark; hỏi rời rạc làm mất dấu vết và dễ thiếu học viên mới.",
            "en": "## Prepare a session checklist\n\nOn the Schedule screen, the teacher should treat the signed-in account as the source of truth. Session preparation starts from Schedule, then moves to Lessons, Class detail, and Messages when needed. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Skipping preparation leads to missing files, new students, or class announcements. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nSkipping preparation leads to missing files, new students, or class announcements.",
            "zh": "## 课前准备清单\n\n在 Schedule 页面，教师应把当前登录账号当作唯一可信来源。课前准备从 Schedule 开始，再根据需要进入 Lessons、Class detail 和 Messages。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。跳过准备会漏文件、新学员或班级通知。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n跳过准备会漏文件、新学员或班级通知。",
            "th": "## เช็กลิสต์ก่อนคาบเรียน\n\nในหน้าจอ Schedule ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง การเตรียมคาบเริ่มจาก Schedule แล้วไป Lessons, Class detail และ Messages เมื่อจำเป็น แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ข้ามการเตรียมทำให้ขาดไฟล์ นักเรียนใหม่ หรือประกาศชั้น หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nข้ามการเตรียมทำให้ขาดไฟล์ นักเรียนใหม่ หรือประกาศชั้น",
            "id": "## Checklist persiapan sesi\n\nDi layar Schedule, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Persiapan sesi dimulai dari Schedule, lalu ke Lessons, Class detail, dan Messages bila perlu. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Melewati persiapan membuat file, siswa baru, atau pengumuman kelas terlewat. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMelewati persiapan membuat file, siswa baru, atau pengumuman kelas terlewat.",
            "ms": "## Senarai semak persediaan sesi\n\nDalam skrin Schedule, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Persediaan sesi bermula daripada Schedule, kemudian ke Lessons, Class detail dan Messages jika perlu. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Melangkau persediaan membuat fail, pelajar baharu atau pengumuman kelas tertinggal. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMelangkau persediaan membuat fail, pelajar baharu atau pengumuman kelas tertinggal."
          },
          "practicePath": "/schedule?prepare=1",
          "practiceLabel": {
            "vi": "Mở Schedule",
            "en": "Open Schedule",
            "zh": "打开 Schedule",
            "th": "เปิด Schedule",
            "id": "Buka Schedule",
            "ms": "Buka Schedule"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-close-a-session",
          "title": {
            "vi": "Checklist kết thúc buổi học",
            "en": "Close a session checklist",
            "zh": "课后收尾清单",
            "th": "เช็กลิสต์หลังจบคาบ",
            "id": "Checklist menutup sesi",
            "ms": "Senarai semak menutup sesi"
          },
          "content": {
            "vi": "## Buổi học chưa đóng nếu dữ liệu chính chưa đủ\nSau khi dạy xong, giáo viên nên quay lại Class detail hoặc Schedule để kiểm tra ba việc: Điểm danh đã submit, bài tập cần giao đã tạo, và báo cáo hoặc ghi chú học tập đã được chuẩn bị nếu trung tâm yêu cầu. Class detail có tab Báo cáo và assignments theo buổi học để bạn nhìn nhanh thiếu gì.\nKết thúc buổi trong MoovPark không có nghĩa bấm một nút “đóng lớp”. Nó là thói quen hoàn tất các bản ghi chính để ca sau, academic và phụ huynh đều đọc được cùng một sự thật.\n### Thao tác an toàn\n- Kiểm tra Điểm danh đã không còn đang chờ.\n- Tạo assignment nếu buổi học có bài về nhà.\n- Tạo report nếu trung tâm yêu cầu phản hồi sau buổi.\n- Xem lại tab assignments và Báo cáo trong Class detail.\n- Chỉ rời lớp khi các việc đã có trạng thái rõ.\n### Cạm bẫy thường gặp\nĐừng hẹn “tối cô gửi sau” rồi để ngoài hệ thống. Báo cáo và bài tập gửi muộn làm phụ huynh tưởng buổi học chưa được cập nhật.",
            "en": "## Close a session checklist\n\nOn the Class detail screen, the teacher should treat the signed-in account as the source of truth. Class detail gathers attendance, reports, and assignments by session so the teacher can close the lesson with traceability. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Ending the lesson without submitting attendance or report leaves parents seeing empty data after class. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nEnding the lesson without submitting attendance or report leaves parents seeing empty data after class.",
            "zh": "## 课后收尾清单\n\n在 Class detail 页面，教师应把当前登录账号当作唯一可信来源。Class detail 按课次汇总考勤、报告和作业，方便教师留痕收尾。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。课后未提交考勤或报告，会让家长课后看到空数据。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n课后未提交考勤或报告，会让家长课后看到空数据。",
            "th": "## เช็กลิสต์หลังจบคาบ\n\nในหน้าจอ Class detail ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Class detail รวม attendance, reports และ assignments ตาม session เพื่อให้ครูปิดคาบพร้อมร่องรอย แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน จบคาบโดยไม่ submit attendance หรือ report ทำให้ผู้ปกครองเห็นข้อมูลว่างหลังเรียน หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nจบคาบโดยไม่ submit attendance หรือ report ทำให้ผู้ปกครองเห็นข้อมูลว่างหลังเรียน",
            "id": "## Checklist menutup sesi\n\nDi layar Class detail, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Class detail mengumpulkan attendance, reports, dan assignments per session agar guru menutup sesi dengan jejak. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Menutup sesi tanpa submit attendance atau report membuat orang tua melihat data kosong setelah kelas. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMenutup sesi tanpa submit attendance atau report membuat orang tua melihat data kosong setelah kelas.",
            "ms": "## Senarai semak menutup sesi\n\nDalam skrin Class detail, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Class detail mengumpulkan attendance, reports dan assignments mengikut session supaya guru menutup sesi dengan jejak. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Menutup sesi tanpa submit attendance atau report membuat ibu bapa melihat data kosong selepas kelas. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMenutup sesi tanpa submit attendance atau report membuat ibu bapa melihat data kosong selepas kelas."
          },
          "practicePath": "/class/0?tab=overview",
          "practiceLabel": {
            "vi": "Mở Class detail",
            "en": "Open Class detail",
            "zh": "打开 Class detail",
            "th": "เปิด Class detail",
            "id": "Buka Class detail",
            "ms": "Buka Class detail"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Lớp học: lựa chọn an toàn nhất ở tình huống 1 là gì?",
              "en": "Lớp học: what is the safest choice in situation 1?",
              "zh": "Lớp học：情境 1 中最安全的选择是什么？",
              "th": "Lớp học: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 1 คืออะไร?",
              "id": "Lớp học: pilihan paling aman pada situasi 1 apa?",
              "ms": "Lớp học: pilihan paling selamat dalam situasi 1 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish",
                  "en": "Use Classes and Lessons to check class, students, and published material",
                  "zh": "使用 Classes 和 Lessons 检查班级、学员和已发布材料",
                  "th": "ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish",
                  "id": "Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published",
                  "ms": "Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Dùng URL lớp của đồng nghiệp",
                  "en": "Use a colleague's class URL",
                  "zh": "使用同事班级 URL",
                  "th": "ใช้ URL ชั้นของเพื่อนร่วมงาน",
                  "id": "Memakai URL kelas rekan",
                  "ms": "Menggunakan URL kelas rakan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dạy theo file cũ ngoài hệ thống",
                  "en": "Teach from old files outside the system",
                  "zh": "用系统外旧文件授课",
                  "th": "สอนจากไฟล์เก่านอกระบบ",
                  "id": "Mengajar dari file lama luar sistem",
                  "ms": "Mengajar daripada fail lama luar sistem"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua Class detail cuối buổi",
                  "en": "Skip Class detail after the session",
                  "zh": "课后跳过 Class detail",
                  "th": "ข้าม Class detail หลังจบคาบ",
                  "id": "Melewati Class detail setelah sesi",
                  "ms": "Melangkau Class detail selepas sesi"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1: Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 1: Use Classes and Lessons to check class, students, and published material is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 1：使用 Classes 和 Lessons 检查班级、学员和已发布材料 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1: ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 1: Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 1: Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lớp học: lựa chọn an toàn nhất ở tình huống 2 là gì?",
              "en": "Lớp học: what is the safest choice in situation 2?",
              "zh": "Lớp học：情境 2 中最安全的选择是什么？",
              "th": "Lớp học: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 2 คืออะไร?",
              "id": "Lớp học: pilihan paling aman pada situasi 2 apa?",
              "ms": "Lớp học: pilihan paling selamat dalam situasi 2 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish",
                  "en": "Use Classes and Lessons to check class, students, and published material",
                  "zh": "使用 Classes 和 Lessons 检查班级、学员和已发布材料",
                  "th": "ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish",
                  "id": "Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published",
                  "ms": "Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Dùng URL lớp của đồng nghiệp",
                  "en": "Use a colleague's class URL",
                  "zh": "使用同事班级 URL",
                  "th": "ใช้ URL ชั้นของเพื่อนร่วมงาน",
                  "id": "Memakai URL kelas rekan",
                  "ms": "Menggunakan URL kelas rakan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dạy theo file cũ ngoài hệ thống",
                  "en": "Teach from old files outside the system",
                  "zh": "用系统外旧文件授课",
                  "th": "สอนจากไฟล์เก่านอกระบบ",
                  "id": "Mengajar dari file lama luar sistem",
                  "ms": "Mengajar daripada fail lama luar sistem"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua Class detail cuối buổi",
                  "en": "Skip Class detail after the session",
                  "zh": "课后跳过 Class detail",
                  "th": "ข้าม Class detail หลังจบคาบ",
                  "id": "Melewati Class detail setelah sesi",
                  "ms": "Melangkau Class detail selepas sesi"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2: Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 2: Use Classes and Lessons to check class, students, and published material is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 2：使用 Classes 和 Lessons 检查班级、学员和已发布材料 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2: ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 2: Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 2: Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lớp học: lựa chọn an toàn nhất ở tình huống 3 là gì?",
              "en": "Lớp học: what is the safest choice in situation 3?",
              "zh": "Lớp học：情境 3 中最安全的选择是什么？",
              "th": "Lớp học: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 3 คืออะไร?",
              "id": "Lớp học: pilihan paling aman pada situasi 3 apa?",
              "ms": "Lớp học: pilihan paling selamat dalam situasi 3 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish",
                  "en": "Use Classes and Lessons to check class, students, and published material",
                  "zh": "使用 Classes 和 Lessons 检查班级、学员和已发布材料",
                  "th": "ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish",
                  "id": "Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published",
                  "ms": "Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Dùng URL lớp của đồng nghiệp",
                  "en": "Use a colleague's class URL",
                  "zh": "使用同事班级 URL",
                  "th": "ใช้ URL ชั้นของเพื่อนร่วมงาน",
                  "id": "Memakai URL kelas rekan",
                  "ms": "Menggunakan URL kelas rakan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dạy theo file cũ ngoài hệ thống",
                  "en": "Teach from old files outside the system",
                  "zh": "用系统外旧文件授课",
                  "th": "สอนจากไฟล์เก่านอกระบบ",
                  "id": "Mengajar dari file lama luar sistem",
                  "ms": "Mengajar daripada fail lama luar sistem"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua Class detail cuối buổi",
                  "en": "Skip Class detail after the session",
                  "zh": "课后跳过 Class detail",
                  "th": "ข้าม Class detail หลังจบคาบ",
                  "id": "Melewati Class detail setelah sesi",
                  "ms": "Melangkau Class detail selepas sesi"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3: Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 3: Use Classes and Lessons to check class, students, and published material is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 3：使用 Classes 和 Lessons 检查班级、学员和已发布材料 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3: ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 3: Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 3: Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lớp học: lựa chọn an toàn nhất ở tình huống 4 là gì?",
              "en": "Lớp học: what is the safest choice in situation 4?",
              "zh": "Lớp học：情境 4 中最安全的选择是什么？",
              "th": "Lớp học: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 4 คืออะไร?",
              "id": "Lớp học: pilihan paling aman pada situasi 4 apa?",
              "ms": "Lớp học: pilihan paling selamat dalam situasi 4 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish",
                  "en": "Use Classes and Lessons to check class, students, and published material",
                  "zh": "使用 Classes 和 Lessons 检查班级、学员和已发布材料",
                  "th": "ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish",
                  "id": "Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published",
                  "ms": "Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Dùng URL lớp của đồng nghiệp",
                  "en": "Use a colleague's class URL",
                  "zh": "使用同事班级 URL",
                  "th": "ใช้ URL ชั้นของเพื่อนร่วมงาน",
                  "id": "Memakai URL kelas rekan",
                  "ms": "Menggunakan URL kelas rakan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dạy theo file cũ ngoài hệ thống",
                  "en": "Teach from old files outside the system",
                  "zh": "用系统外旧文件授课",
                  "th": "สอนจากไฟล์เก่านอกระบบ",
                  "id": "Mengajar dari file lama luar sistem",
                  "ms": "Mengajar daripada fail lama luar sistem"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua Class detail cuối buổi",
                  "en": "Skip Class detail after the session",
                  "zh": "课后跳过 Class detail",
                  "th": "ข้าม Class detail หลังจบคาบ",
                  "id": "Melewati Class detail setelah sesi",
                  "ms": "Melangkau Class detail selepas sesi"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4: Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 4: Use Classes and Lessons to check class, students, and published material is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 4：使用 Classes 和 Lessons 检查班级、学员和已发布材料 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4: ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 4: Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 4: Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lớp học: lựa chọn an toàn nhất ở tình huống 5 là gì?",
              "en": "Lớp học: what is the safest choice in situation 5?",
              "zh": "Lớp học：情境 5 中最安全的选择是什么？",
              "th": "Lớp học: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 5 คืออะไร?",
              "id": "Lớp học: pilihan paling aman pada situasi 5 apa?",
              "ms": "Lớp học: pilihan paling selamat dalam situasi 5 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish",
                  "en": "Use Classes and Lessons to check class, students, and published material",
                  "zh": "使用 Classes 和 Lessons 检查班级、学员和已发布材料",
                  "th": "ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish",
                  "id": "Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published",
                  "ms": "Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Dùng URL lớp của đồng nghiệp",
                  "en": "Use a colleague's class URL",
                  "zh": "使用同事班级 URL",
                  "th": "ใช้ URL ชั้นของเพื่อนร่วมงาน",
                  "id": "Memakai URL kelas rekan",
                  "ms": "Menggunakan URL kelas rakan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dạy theo file cũ ngoài hệ thống",
                  "en": "Teach from old files outside the system",
                  "zh": "用系统外旧文件授课",
                  "th": "สอนจากไฟล์เก่านอกระบบ",
                  "id": "Mengajar dari file lama luar sistem",
                  "ms": "Mengajar daripada fail lama luar sistem"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua Class detail cuối buổi",
                  "en": "Skip Class detail after the session",
                  "zh": "课后跳过 Class detail",
                  "th": "ข้าม Class detail หลังจบคาบ",
                  "id": "Melewati Class detail setelah sesi",
                  "ms": "Melangkau Class detail selepas sesi"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5: Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 5: Use Classes and Lessons to check class, students, and published material is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 5：使用 Classes 和 Lessons 检查班级、学员和已发布材料 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5: ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 5: Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 5: Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Lớp học: lựa chọn an toàn nhất ở tình huống 6 là gì?",
              "en": "Lớp học: what is the safest choice in situation 6?",
              "zh": "Lớp học：情境 6 中最安全的选择是什么？",
              "th": "Lớp học: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 6 คืออะไร?",
              "id": "Lớp học: pilihan paling aman pada situasi 6 apa?",
              "ms": "Lớp học: pilihan paling selamat dalam situasi 6 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish",
                  "en": "Use Classes and Lessons to check class, students, and published material",
                  "zh": "使用 Classes 和 Lessons 检查班级、学员和已发布材料",
                  "th": "ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish",
                  "id": "Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published",
                  "ms": "Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Dùng URL lớp của đồng nghiệp",
                  "en": "Use a colleague's class URL",
                  "zh": "使用同事班级 URL",
                  "th": "ใช้ URL ชั้นของเพื่อนร่วมงาน",
                  "id": "Memakai URL kelas rekan",
                  "ms": "Menggunakan URL kelas rakan"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dạy theo file cũ ngoài hệ thống",
                  "en": "Teach from old files outside the system",
                  "zh": "用系统外旧文件授课",
                  "th": "สอนจากไฟล์เก่านอกระบบ",
                  "id": "Mengajar dari file lama luar sistem",
                  "ms": "Mengajar daripada fail lama luar sistem"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua Class detail cuối buổi",
                  "en": "Skip Class detail after the session",
                  "zh": "课后跳过 Class detail",
                  "th": "ข้าม Class detail หลังจบคาบ",
                  "id": "Melewati Class detail setelah sesi",
                  "ms": "Melangkau Class detail selepas sesi"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6: Dùng Classes và Lessons để kiểm tra lớp, học viên và giáo án publish là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 6: Use Classes and Lessons to check class, students, and published material is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 6：使用 Classes 和 Lessons 检查班级、学员和已发布材料 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6: ใช้ Classes และ Lessons ตรวจชั้น นักเรียน และสื่อที่ publish ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 6: Gunakan Classes dan Lessons untuk mengecek kelas, siswa, dan materi published benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 6: Gunakan Classes dan Lessons untuk menyemak kelas, pelajar dan bahan published betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          }
        ]
      }
    },
    {
      "title": {
        "vi": "Bài tập và chấm điểm",
        "en": "Assignments and grading",
        "zh": "作业与评分",
        "th": "งานมอบหมายและการให้คะแนน",
        "id": "Tugas dan penilaian",
        "ms": "Tugasan dan pemarkahan"
      },
      "lessons": [
        {
          "slug": "teacher-create-an-assignment",
          "title": {
            "vi": "Tạo bài tập đúng lớp, hạn và file",
            "en": "Create an assignment with class, due date, and files",
            "zh": "创建含班级、截止时间和文件的作业",
            "th": "สร้างงานพร้อมชั้น กำหนดส่ง และไฟล์",
            "id": "Membuat tugas dengan kelas, tenggat, dan file",
            "ms": "Mencipta tugasan dengan kelas, tarikh akhir dan fail"
          },
          "content": {
            "vi": "## Assignment phải gắn vào class buổi học\nMàn New assignment có thể mở trực tiếp từ Class detail với `classScheduleId` đã khoá, hoặc mở từ Assignments rồi chọn buổi học trong 30 ngày tới. Trường bắt buộc là Title và Class buổi học; Description, Due date và Attach files giúp học viên hiểu yêu cầu rõ hơn.\nKhi upload file, hãy kiểm tra tên file và nội dung trước khi bấm Assign. Assignment tạo xong sẽ xuất hiện ở danh sách Assignments và trong tab assignments của lớp tương ứng, kèm số bài đã nộp trên tổng học viên.\n### Thao tác an toàn\n- Mở New assignment từ đúng buổi học nếu có thể.\n- Nếu phải chọn tay, đọc giờ và tên lớp trong dropdown Class buổi học.\n- Nhập Title cụ thể, không dùng tên chung như Homework.\n- Thêm Due date nếu trung tâm cần theo dõi trễ hạn.\n- Attach files đúng bài rồi bấm Assign một lần.\n### Cạm bẫy thường gặp\nĐừng tạo assignment cho lớp gần giống chỉ vì dropdown đứng cạnh nhau. Khi sai `classScheduleId`, học viên lớp thật không thấy bài, còn lớp khác nhận nội dung không liên quan.",
            "en": "## Create an assignment with class, due date, and files\n\nOn the New assignment screen, the teacher should treat the signed-in account as the source of truth. New assignment uses classScheduleId, title, description, due date, and multipart files. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Without a session, the assignment cannot attach to the lesson; wrong files send students the wrong material. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nWithout a session, the assignment cannot attach to the lesson; wrong files send students the wrong material.",
            "zh": "## 创建含班级、截止时间和文件的作业\n\n在 New assignment 页面，教师应把当前登录账号当作唯一可信来源。New assignment 使用 classScheduleId、标题、描述、截止时间和 multipart 文件。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。未选 session 作业无法关联课次；文件错误会让学员收到错误资料。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n未选 session 作业无法关联课次；文件错误会让学员收到错误资料。",
            "th": "## สร้างงานพร้อมชั้น กำหนดส่ง และไฟล์\n\nในหน้าจอ New assignment ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง New assignment ใช้ classScheduleId, title, description, due date และไฟล์ multipart แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ไม่เลือก session ทำให้งานไม่ผูกกับคาบ ไฟล์ผิดทำให้นักเรียนได้สื่อผิด หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nไม่เลือก session ทำให้งานไม่ผูกกับคาบ ไฟล์ผิดทำให้นักเรียนได้สื่อผิด",
            "id": "## Membuat tugas dengan kelas, tenggat, dan file\n\nDi layar New assignment, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. New assignment memakai classScheduleId, title, description, due date, dan file multipart. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Tanpa session, tugas tidak terhubung ke pelajaran; file salah mengirim materi salah ke siswa. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nTanpa session, tugas tidak terhubung ke pelajaran; file salah mengirim materi salah ke siswa.",
            "ms": "## Mencipta tugasan dengan kelas, tarikh akhir dan fail\n\nDalam skrin New assignment, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. New assignment menggunakan classScheduleId, title, description, due date dan fail multipart. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Tanpa session, tugasan tidak dipautkan kepada pelajaran; fail salah menghantar bahan salah kepada pelajar. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nTanpa session, tugasan tidak dipautkan kepada pelajaran; fail salah menghantar bahan salah kepada pelajar."
          },
          "practicePath": "/assignment/new",
          "practiceLabel": {
            "vi": "Mở New assignment",
            "en": "Open New assignment",
            "zh": "打开 New assignment",
            "th": "เปิด New assignment",
            "id": "Buka New assignment",
            "ms": "Buka New assignment"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-edit-or-close-an-assignment",
          "title": {
            "vi": "Sửa hoặc đóng bài mà không mất lịch sử",
            "en": "Edit or close an assignment without losing history",
            "zh": "修改或关闭作业但保留历史",
            "th": "แก้หรือปิดงานโดยไม่เสียประวัติ",
            "id": "Mengedit atau menutup tugas tanpa kehilangan riwayat",
            "ms": "Mengedit atau menutup tugasan tanpa kehilangan sejarah"
          },
          "content": {
            "vi": "## Sửa bài tập là giữ lại bối cảnh đã giao\nDanh sách Assignments chia bài thành To grade, Graded và All. Mỗi thẻ hiển thị title, lớp, due date, trạng thái và tiến độ nộp. Khi cần sửa đề, đổi hạn hoặc đóng bài, hãy mở Assignment detail từ thẻ cũ để giữ cùng một luồng nộp.\nNếu tạo bài mới thay cho bài cũ, học viên có thể nộp vào hai nơi khác nhau, còn giáo viên phải chấm hai danh sách. Chỉ tạo lại khi bài cũ thật sự sai buổi học hoặc file không thể dùng được và trung tâm đã thống nhất cách xử lý.\n### Thao tác an toàn\n- Mở Assignments từ menu.\n- Dùng filter Active để tìm bài đang cần xử lý.\n- Bấm đúng assignment card.\n- Đọc class, due và submission count trước khi sửa.\n- Nếu phải đóng bài, ghi chú lý do trong phản hồi hoặc thông báo lớp.\n### Cạm bẫy thường gặp\nĐừng đổi deadline sau khi nhiều học viên đã nộp mà không báo lớp. Các em nhìn due date mới nhưng lịch sử nộp cũ vẫn phản ánh thời điểm trước đó.",
            "en": "## Edit or close an assignment without losing history\n\nOn the Assignments screen, the teacher should treat the signed-in account as the source of truth. Assignments has active, done, and all filters; each card opens Assignment detail. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Deleting or recreating work to fix a mistake breaks submission history; edit the existing assignment when possible. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nDeleting or recreating work to fix a mistake breaks submission history; edit the existing assignment when possible.",
            "zh": "## 修改或关闭作业但保留历史\n\n在 Assignments 页面，教师应把当前登录账号当作唯一可信来源。Assignments 有 active、done 和 all 筛选，每张卡打开 Assignment detail。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。为修错而删除或重建作业会破坏提交历史；应尽量编辑现有作业。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n为修错而删除或重建作业会破坏提交历史；应尽量编辑现有作业。",
            "th": "## แก้หรือปิดงานโดยไม่เสียประวัติ\n\nในหน้าจอ Assignments ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Assignments มีตัวกรอง active, done และ all และการ์ดเปิด Assignment detail แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ลบหรือสร้างงานใหม่เพื่อแก้ผิดทำให้ประวัติ submission ขาด ควรแก้งานเดิมเมื่อทำได้ หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nลบหรือสร้างงานใหม่เพื่อแก้ผิดทำให้ประวัติ submission ขาด ควรแก้งานเดิมเมื่อทำได้",
            "id": "## Mengedit atau menutup tugas tanpa kehilangan riwayat\n\nDi layar Assignments, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Assignments memiliki filter active, done, dan all; tiap kartu membuka Assignment detail. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Menghapus atau membuat ulang tugas memutus riwayat submission; edit tugas yang ada jika mungkin. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMenghapus atau membuat ulang tugas memutus riwayat submission; edit tugas yang ada jika mungkin.",
            "ms": "## Mengedit atau menutup tugasan tanpa kehilangan sejarah\n\nDalam skrin Assignments, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Assignments mempunyai filter active, done dan all; setiap kad membuka Assignment detail. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Memadam atau mencipta semula tugasan memutuskan sejarah submission; edit tugasan sedia ada jika boleh. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMemadam atau mencipta semula tugasan memutuskan sejarah submission; edit tugasan sedia ada jika boleh."
          },
          "practicePath": "/assignments?filter=active",
          "practiceLabel": {
            "vi": "Mở Assignments",
            "en": "Open Assignments",
            "zh": "打开 Assignments",
            "th": "เปิด Assignments",
            "id": "Buka Assignments",
            "ms": "Buka Assignments"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-review-submissions",
          "title": {
            "vi": "Đọc bài nộp và file đính kèm an toàn",
            "en": "Review submissions and attachments safely",
            "zh": "安全查看提交和附件",
            "th": "ตรวจงานส่งและไฟล์แนบอย่างปลอดภัย",
            "id": "Meninjau kiriman dan lampiran dengan aman",
            "ms": "Menyemak penyerahan dan lampiran dengan selamat"
          },
          "content": {
            "vi": "## Submission cần được đọc trong đúng assignment\nAssignment detail hiển thị từng submission cùng file đính kèm nếu học viên nộp file. Giáo viên nên mở file từ đúng dòng học viên, kiểm tra nội dung và trạng thái trước khi chấm. Danh sách tổng Assignments chỉ cho biết số đã nộp; quyết định chấm phải dựa trên detail.\nVới file lạ hoặc không mở được, không tải về máy cá nhân rồi gửi vòng qua ứng dụng khác. Hãy ghi nhận lỗi, yêu cầu học viên nộp lại hoặc báo trung tâm nếu nghi ngờ file không an toàn.\n### Thao tác an toàn\n- Mở assignment card từ danh sách hoặc Class detail.\n- Tải submissions trong Assignment detail.\n- Mở file đúng dòng học viên.\n- Kiểm tra file có khớp yêu cầu bài không.\n- Ghi chú trường hợp file lỗi trước khi chấm hoặc yêu cầu nộp lại.\n### Cạm bẫy thường gặp\nKhông chấm dựa trên ảnh học viên gửi riêng qua chat nếu submission trong MoovPark đang trống. Điểm phải bám vào bài nộp chính thức.",
            "en": "## Review submissions and attachments safely\n\nOn the Assignments screen, the teacher should treat the signed-in account as the source of truth. Assignment detail loads submissions separately so the list view does not carry all files. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Downloading unknown files externally or resharing through private channels loses control of student data. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nDownloading unknown files externally or resharing through private channels loses control of student data.",
            "zh": "## 安全查看提交和附件\n\n在 Assignments 页面，教师应把当前登录账号当作唯一可信来源。Assignment detail 单独加载提交，避免列表页携带所有文件。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。把陌生文件下载到外部或通过私有渠道转发，会失去对学员数据的控制。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n把陌生文件下载到外部或通过私有渠道转发，会失去对学员数据的控制。",
            "th": "## ตรวจงานส่งและไฟล์แนบอย่างปลอดภัย\n\nในหน้าจอ Assignments ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Assignment detail โหลด submissions แยกเพื่อไม่ให้หน้ารวมถือไฟล์ทั้งหมด แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ดาวน์โหลดไฟล์แปลกออกนอกระบบหรือแชร์ต่อส่วนตัวทำให้ควบคุมข้อมูลนักเรียนไม่ได้ หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nดาวน์โหลดไฟล์แปลกออกนอกระบบหรือแชร์ต่อส่วนตัวทำให้ควบคุมข้อมูลนักเรียนไม่ได้",
            "id": "## Meninjau kiriman dan lampiran dengan aman\n\nDi layar Assignments, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Assignment detail memuat submissions terpisah agar daftar tidak membawa semua file. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Mengunduh file asing ke luar atau membagikan ulang lewat kanal pribadi menghilangkan kontrol data siswa. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMengunduh file asing ke luar atau membagikan ulang lewat kanal pribadi menghilangkan kontrol data siswa.",
            "ms": "## Menyemak penyerahan dan lampiran dengan selamat\n\nDalam skrin Assignments, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Assignment detail memuat submissions berasingan supaya senarai tidak membawa semua fail. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Memuat turun fail asing ke luar atau berkongsi semula melalui saluran peribadi menghilangkan kawalan data pelajar. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMemuat turun fail asing ke luar atau berkongsi semula melalui saluran peribadi menghilangkan kawalan data pelajar."
          },
          "practicePath": "/assignment?id=0&tab=submissions",
          "practiceLabel": {
            "vi": "Mở Assignment detail",
            "en": "Open Assignment detail",
            "zh": "打开 Assignment detail",
            "th": "เปิด Assignment detail",
            "id": "Buka Assignment detail",
            "ms": "Buka Assignment detail"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-grade-with-feedback",
          "title": {
            "vi": "Chấm điểm kèm phản hồi",
            "en": "Grade with feedback",
            "zh": "评分并反馈",
            "th": "ให้คะแนนพร้อมคำแนะนำ",
            "id": "Memberi nilai dengan umpan balik",
            "ms": "Memberi markah dengan maklum balas"
          },
          "content": {
            "vi": "## Điểm số cần đi cùng lời giải thích đủ ngắn\nKhi mở submission, giáo viên dùng GradeSheet để nhập điểm và phản hồi. Phản hồi nên nói rõ học viên làm tốt gì, cần sửa gì và bước tiếp theo là gì. Đây là thông tin phụ huynh đọc được, nên ngôn ngữ phải chuyên nghiệp và không nêu chuyện riêng của học viên khác.\nTrước khi lưu, kiểm tra lại đúng học viên và đúng assignment. Nếu mạng lỗi sau khi bấm lưu, quay lại detail xem trạng thái đã cập nhật chưa rồi mới gửi lại để tránh ghi đè phản hồi.\n### Thao tác an toàn\n- Mở đúng submission trong Assignment detail.\n- Đọc file hoặc nội dung nộp trước khi nhập điểm.\n- Viết feedback cụ thể, không chỉ “Good”.\n- Kiểm tra tên học viên và assignment title.\n- Bấm lưu một lần, sau lỗi mạng thì reload trước khi thao tác lại.\n### Cạm bẫy thường gặp\nĐừng copy cùng một feedback cho cả lớp. Phụ huynh dễ nhận ra phản hồi máy móc, và học viên không biết chính xác mình cần sửa phần nào.",
            "en": "## Grade with feedback\n\nOn the Assignments screen, the teacher should treat the signed-in account as the source of truth. GradeSheet lets teachers save score and feedback while the parent screen owns the API call and reload. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. A score without feedback is hard for parents to understand; overly private feedback can expose child data. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA score without feedback is hard for parents to understand; overly private feedback can expose child data.",
            "zh": "## 评分并反馈\n\n在 Assignments 页面，教师应把当前登录账号当作唯一可信来源。GradeSheet 让教师保存分数和反馈，由父页面负责 API 与刷新。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。只有分数无反馈，家长难以理解进步；过度私密反馈可能暴露儿童数据。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n只有分数无反馈，家长难以理解进步；过度私密反馈可能暴露儿童数据。",
            "th": "## ให้คะแนนพร้อมคำแนะนำ\n\nในหน้าจอ Assignments ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง GradeSheet ให้ครูบันทึกคะแนนและ feedback โดยหน้าหลักเรียก API และ reload แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน คะแนน बिना feedback ทำให้ผู้ปกครองเข้าใจพัฒนาการยาก ส่วน feedback ส่วนตัวเกินไปอาจเปิดเผยข้อมูลเด็ก หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nคะแนน बिना feedback ทำให้ผู้ปกครองเข้าใจพัฒนาการยาก ส่วน feedback ส่วนตัวเกินไปอาจเปิดเผยข้อมูลเด็ก",
            "id": "## Memberi nilai dengan umpan balik\n\nDi layar Assignments, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. GradeSheet memungkinkan guru menyimpan skor dan feedback, sementara layar induk memanggil API dan reload. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Nilai tanpa feedback sulit dipahami orang tua; feedback terlalu pribadi bisa mengekspos data anak. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nNilai tanpa feedback sulit dipahami orang tua; feedback terlalu pribadi bisa mengekspos data anak.",
            "ms": "## Memberi markah dengan maklum balas\n\nDalam skrin Assignments, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. GradeSheet membolehkan guru menyimpan skor dan feedback, sementara skrin induk memanggil API dan reload. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Markah tanpa feedback sukar difahami ibu bapa; feedback terlalu peribadi boleh mendedahkan data kanak-kanak. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMarkah tanpa feedback sukar difahami ibu bapa; feedback terlalu peribadi boleh mendedahkan data kanak-kanak."
          },
          "practicePath": "/assignment?id=0&tab=grading",
          "practiceLabel": {
            "vi": "Mở Assignment detail",
            "en": "Open Assignment detail",
            "zh": "打开 Assignment detail",
            "th": "เปิด Assignment detail",
            "id": "Buka Assignment detail",
            "ms": "Buka Assignment detail"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Bài tập: lựa chọn an toàn nhất ở tình huống 1 là gì?",
              "en": "Bài tập: what is the safest choice in situation 1?",
              "zh": "Bài tập：情境 1 中最安全的选择是什么？",
              "th": "Bài tập: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 1 คืออะไร?",
              "id": "Bài tập: pilihan paling aman pada situasi 1 apa?",
              "ms": "Bài tập: pilihan paling selamat dalam situasi 1 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail",
                  "en": "Attach the assignment to the right classScheduleId and grade in Assignment detail",
                  "zh": "把作业关联正确 classScheduleId，并在 Assignment detail 评分",
                  "th": "ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail",
                  "id": "Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail",
                  "ms": "Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tạo bài mới mỗi khi sửa lỗi nhỏ",
                  "en": "Create a new assignment for every small edit",
                  "zh": "每次小修都新建作业",
                  "th": "สร้างงานใหม่ทุกครั้งที่แก้นิดเดียว",
                  "id": "Membuat tugas baru untuk tiap revisi kecil",
                  "ms": "Mencipta tugasan baharu untuk setiap suntingan kecil"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chấm dựa trên ảnh gửi riêng",
                  "en": "Grade from a private photo",
                  "zh": "根据私发照片评分",
                  "th": "ให้คะแนนจากรูปที่ส่งส่วนตัว",
                  "id": "Menilai dari foto pribadi",
                  "ms": "Menilai daripada foto peribadi"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Copy feedback giống nhau cho cả lớp",
                  "en": "Copy identical feedback for the whole class",
                  "zh": "全班复制相同反馈",
                  "th": "คัดลอก feedback เดียวกันทั้งชั้น",
                  "id": "Menyalin feedback sama untuk seluruh kelas",
                  "ms": "Menyalin feedback sama untuk seluruh kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1: Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 1: Attach the assignment to the right classScheduleId and grade in Assignment detail is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 1：把作业关联正确 classScheduleId，并在 Assignment detail 评分 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1: ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 1: Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 1: Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Bài tập: lựa chọn an toàn nhất ở tình huống 2 là gì?",
              "en": "Bài tập: what is the safest choice in situation 2?",
              "zh": "Bài tập：情境 2 中最安全的选择是什么？",
              "th": "Bài tập: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 2 คืออะไร?",
              "id": "Bài tập: pilihan paling aman pada situasi 2 apa?",
              "ms": "Bài tập: pilihan paling selamat dalam situasi 2 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail",
                  "en": "Attach the assignment to the right classScheduleId and grade in Assignment detail",
                  "zh": "把作业关联正确 classScheduleId，并在 Assignment detail 评分",
                  "th": "ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail",
                  "id": "Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail",
                  "ms": "Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tạo bài mới mỗi khi sửa lỗi nhỏ",
                  "en": "Create a new assignment for every small edit",
                  "zh": "每次小修都新建作业",
                  "th": "สร้างงานใหม่ทุกครั้งที่แก้นิดเดียว",
                  "id": "Membuat tugas baru untuk tiap revisi kecil",
                  "ms": "Mencipta tugasan baharu untuk setiap suntingan kecil"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chấm dựa trên ảnh gửi riêng",
                  "en": "Grade from a private photo",
                  "zh": "根据私发照片评分",
                  "th": "ให้คะแนนจากรูปที่ส่งส่วนตัว",
                  "id": "Menilai dari foto pribadi",
                  "ms": "Menilai daripada foto peribadi"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Copy feedback giống nhau cho cả lớp",
                  "en": "Copy identical feedback for the whole class",
                  "zh": "全班复制相同反馈",
                  "th": "คัดลอก feedback เดียวกันทั้งชั้น",
                  "id": "Menyalin feedback sama untuk seluruh kelas",
                  "ms": "Menyalin feedback sama untuk seluruh kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2: Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 2: Attach the assignment to the right classScheduleId and grade in Assignment detail is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 2：把作业关联正确 classScheduleId，并在 Assignment detail 评分 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2: ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 2: Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 2: Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Bài tập: lựa chọn an toàn nhất ở tình huống 3 là gì?",
              "en": "Bài tập: what is the safest choice in situation 3?",
              "zh": "Bài tập：情境 3 中最安全的选择是什么？",
              "th": "Bài tập: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 3 คืออะไร?",
              "id": "Bài tập: pilihan paling aman pada situasi 3 apa?",
              "ms": "Bài tập: pilihan paling selamat dalam situasi 3 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail",
                  "en": "Attach the assignment to the right classScheduleId and grade in Assignment detail",
                  "zh": "把作业关联正确 classScheduleId，并在 Assignment detail 评分",
                  "th": "ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail",
                  "id": "Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail",
                  "ms": "Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tạo bài mới mỗi khi sửa lỗi nhỏ",
                  "en": "Create a new assignment for every small edit",
                  "zh": "每次小修都新建作业",
                  "th": "สร้างงานใหม่ทุกครั้งที่แก้นิดเดียว",
                  "id": "Membuat tugas baru untuk tiap revisi kecil",
                  "ms": "Mencipta tugasan baharu untuk setiap suntingan kecil"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chấm dựa trên ảnh gửi riêng",
                  "en": "Grade from a private photo",
                  "zh": "根据私发照片评分",
                  "th": "ให้คะแนนจากรูปที่ส่งส่วนตัว",
                  "id": "Menilai dari foto pribadi",
                  "ms": "Menilai daripada foto peribadi"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Copy feedback giống nhau cho cả lớp",
                  "en": "Copy identical feedback for the whole class",
                  "zh": "全班复制相同反馈",
                  "th": "คัดลอก feedback เดียวกันทั้งชั้น",
                  "id": "Menyalin feedback sama untuk seluruh kelas",
                  "ms": "Menyalin feedback sama untuk seluruh kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3: Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 3: Attach the assignment to the right classScheduleId and grade in Assignment detail is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 3：把作业关联正确 classScheduleId，并在 Assignment detail 评分 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3: ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 3: Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 3: Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Bài tập: lựa chọn an toàn nhất ở tình huống 4 là gì?",
              "en": "Bài tập: what is the safest choice in situation 4?",
              "zh": "Bài tập：情境 4 中最安全的选择是什么？",
              "th": "Bài tập: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 4 คืออะไร?",
              "id": "Bài tập: pilihan paling aman pada situasi 4 apa?",
              "ms": "Bài tập: pilihan paling selamat dalam situasi 4 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail",
                  "en": "Attach the assignment to the right classScheduleId and grade in Assignment detail",
                  "zh": "把作业关联正确 classScheduleId，并在 Assignment detail 评分",
                  "th": "ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail",
                  "id": "Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail",
                  "ms": "Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tạo bài mới mỗi khi sửa lỗi nhỏ",
                  "en": "Create a new assignment for every small edit",
                  "zh": "每次小修都新建作业",
                  "th": "สร้างงานใหม่ทุกครั้งที่แก้นิดเดียว",
                  "id": "Membuat tugas baru untuk tiap revisi kecil",
                  "ms": "Mencipta tugasan baharu untuk setiap suntingan kecil"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chấm dựa trên ảnh gửi riêng",
                  "en": "Grade from a private photo",
                  "zh": "根据私发照片评分",
                  "th": "ให้คะแนนจากรูปที่ส่งส่วนตัว",
                  "id": "Menilai dari foto pribadi",
                  "ms": "Menilai daripada foto peribadi"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Copy feedback giống nhau cho cả lớp",
                  "en": "Copy identical feedback for the whole class",
                  "zh": "全班复制相同反馈",
                  "th": "คัดลอก feedback เดียวกันทั้งชั้น",
                  "id": "Menyalin feedback sama untuk seluruh kelas",
                  "ms": "Menyalin feedback sama untuk seluruh kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4: Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 4: Attach the assignment to the right classScheduleId and grade in Assignment detail is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 4：把作业关联正确 classScheduleId，并在 Assignment detail 评分 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4: ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 4: Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 4: Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Bài tập: lựa chọn an toàn nhất ở tình huống 5 là gì?",
              "en": "Bài tập: what is the safest choice in situation 5?",
              "zh": "Bài tập：情境 5 中最安全的选择是什么？",
              "th": "Bài tập: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 5 คืออะไร?",
              "id": "Bài tập: pilihan paling aman pada situasi 5 apa?",
              "ms": "Bài tập: pilihan paling selamat dalam situasi 5 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail",
                  "en": "Attach the assignment to the right classScheduleId and grade in Assignment detail",
                  "zh": "把作业关联正确 classScheduleId，并在 Assignment detail 评分",
                  "th": "ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail",
                  "id": "Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail",
                  "ms": "Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tạo bài mới mỗi khi sửa lỗi nhỏ",
                  "en": "Create a new assignment for every small edit",
                  "zh": "每次小修都新建作业",
                  "th": "สร้างงานใหม่ทุกครั้งที่แก้นิดเดียว",
                  "id": "Membuat tugas baru untuk tiap revisi kecil",
                  "ms": "Mencipta tugasan baharu untuk setiap suntingan kecil"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chấm dựa trên ảnh gửi riêng",
                  "en": "Grade from a private photo",
                  "zh": "根据私发照片评分",
                  "th": "ให้คะแนนจากรูปที่ส่งส่วนตัว",
                  "id": "Menilai dari foto pribadi",
                  "ms": "Menilai daripada foto peribadi"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Copy feedback giống nhau cho cả lớp",
                  "en": "Copy identical feedback for the whole class",
                  "zh": "全班复制相同反馈",
                  "th": "คัดลอก feedback เดียวกันทั้งชั้น",
                  "id": "Menyalin feedback sama untuk seluruh kelas",
                  "ms": "Menyalin feedback sama untuk seluruh kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5: Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 5: Attach the assignment to the right classScheduleId and grade in Assignment detail is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 5：把作业关联正确 classScheduleId，并在 Assignment detail 评分 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5: ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 5: Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 5: Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Bài tập: lựa chọn an toàn nhất ở tình huống 6 là gì?",
              "en": "Bài tập: what is the safest choice in situation 6?",
              "zh": "Bài tập：情境 6 中最安全的选择是什么？",
              "th": "Bài tập: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 6 คืออะไร?",
              "id": "Bài tập: pilihan paling aman pada situasi 6 apa?",
              "ms": "Bài tập: pilihan paling selamat dalam situasi 6 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail",
                  "en": "Attach the assignment to the right classScheduleId and grade in Assignment detail",
                  "zh": "把作业关联正确 classScheduleId，并在 Assignment detail 评分",
                  "th": "ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail",
                  "id": "Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail",
                  "ms": "Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tạo bài mới mỗi khi sửa lỗi nhỏ",
                  "en": "Create a new assignment for every small edit",
                  "zh": "每次小修都新建作业",
                  "th": "สร้างงานใหม่ทุกครั้งที่แก้นิดเดียว",
                  "id": "Membuat tugas baru untuk tiap revisi kecil",
                  "ms": "Mencipta tugasan baharu untuk setiap suntingan kecil"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chấm dựa trên ảnh gửi riêng",
                  "en": "Grade from a private photo",
                  "zh": "根据私发照片评分",
                  "th": "ให้คะแนนจากรูปที่ส่งส่วนตัว",
                  "id": "Menilai dari foto pribadi",
                  "ms": "Menilai daripada foto peribadi"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Copy feedback giống nhau cho cả lớp",
                  "en": "Copy identical feedback for the whole class",
                  "zh": "全班复制相同反馈",
                  "th": "คัดลอก feedback เดียวกันทั้งชั้น",
                  "id": "Menyalin feedback sama untuk seluruh kelas",
                  "ms": "Menyalin feedback sama untuk seluruh kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6: Gắn assignment vào đúng classScheduleId và chấm trong Assignment detail là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 6: Attach the assignment to the right classScheduleId and grade in Assignment detail is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 6：把作业关联正确 classScheduleId，并在 Assignment detail 评分 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6: ผูก assignment กับ classScheduleId ที่ถูกและให้คะแนนใน Assignment detail ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 6: Hubungkan assignment ke classScheduleId yang benar dan nilai di Assignment detail benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 6: Pautkan assignment kepada classScheduleId betul dan beri markah dalam Assignment detail betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          }
        ]
      }
    },
    {
      "title": {
        "vi": "Báo cáo học tập và liên lạc gia đình",
        "en": "Learning reports and family communication",
        "zh": "学习报告与家庭沟通",
        "th": "รายงานการเรียนและการสื่อสารกับครอบครัว",
        "id": "Laporan belajar dan komunikasi keluarga",
        "ms": "Laporan pembelajaran dan komunikasi keluarga"
      },
      "lessons": [
        {
          "slug": "teacher-use-published-report-templates",
          "title": {
            "vi": "Dùng template đã xuất bản của trung tâm",
            "en": "Use center-published report templates",
            "zh": "使用中心发布的报告模板",
            "th": "ใช้เทมเพลตรายงานที่ศูนย์เผยแพร่",
            "id": "Menggunakan template laporan yang dipublikasikan pusat",
            "ms": "Menggunakan templat laporan yang diterbitkan pusat"
          },
          "content": {
            "vi": "## mẫu là chuẩn chung trước khi giáo viên viết nhận xét\nMàn Báo cáo có khu Start from a mẫu và danh sách history. mẫu do trung tâm hoặc academic publish để giáo viên dùng cùng một cấu trúc báo cáo. Khi bấm Use mẫu, app mở New report với nội dung được điền sẵn.\nNếu không thấy mẫu cần dùng, đừng tự tạo một mẫu riêng trong nội dung report. Hãy báo trung tâm kiểm tra trạng thái publish hoặc quyền truy cập mẫu. Báo cáo gửi phụ huynh là sản phẩm đại diện cho cả chi nhánh, nên format phải thống nhất.\n### Thao tác an toàn\n- Mở Báo cáo từ menu.\n- Tìm khu Start from a mẫu.\n- Chỉ bấm Use mẫu trên mẫu phù hợp lớp và kỳ.\n- Nếu không có mẫu, hỏi academic trước khi gửi tự luận.\n- Sau khi gửi, kiểm tra report xuất hiện trong history.\n### Cạm bẫy thường gặp\nĐừng copy mẫu từ file cũ ngoài hệ thống. mẫu publish trong MoovPark mới là bản trung tâm đã duyệt và sẽ khớp PDF hoặc giao diện phụ huynh.",
            "en": "## Use center-published report templates\n\nOn the Reports screen, the teacher should treat the signed-in account as the source of truth. Reports loads report templates and history; teachers start from published templates. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Using draft templates or free text when the center requires templates creates inconsistent reports. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nUsing draft templates or free text when the center requires templates creates inconsistent reports.",
            "zh": "## 使用中心发布的报告模板\n\n在 Reports 页面，教师应把当前登录账号当作唯一可信来源。Reports 加载报告模板和历史；教师从已发布模板开始。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。中心要求模板时使用草稿或自由文本，会造成报告不统一。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n中心要求模板时使用草稿或自由文本，会造成报告不统一。",
            "th": "## ใช้เทมเพลตรายงานที่ศูนย์เผยแพร่\n\nในหน้าจอ Reports ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Reports โหลด report templates และ history ครูเริ่มจาก template ที่ publish แล้ว แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ใช้ template ร่างหรือข้อความอิสระเมื่อศูนย์กำหนด template ทำให้รายงานไม่เป็นมาตรฐาน หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nใช้ template ร่างหรือข้อความอิสระเมื่อศูนย์กำหนด template ทำให้รายงานไม่เป็นมาตรฐาน",
            "id": "## Menggunakan template laporan yang dipublikasikan pusat\n\nDi layar Reports, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Reports memuat report templates dan history; guru mulai dari template yang published. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Memakai template draft atau teks bebas saat pusat mewajibkan template membuat laporan tidak konsisten. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMemakai template draft atau teks bebas saat pusat mewajibkan template membuat laporan tidak konsisten.",
            "ms": "## Menggunakan templat laporan yang diterbitkan pusat\n\nDalam skrin Reports, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Reports memuat report templates dan history; guru bermula daripada template published. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Menggunakan templat draf atau teks bebas apabila pusat mewajibkan templat membuat laporan tidak konsisten. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMenggunakan templat draf atau teks bebas apabila pusat mewajibkan templat membuat laporan tidak konsisten."
          },
          "practicePath": "/reports?section=templates",
          "practiceLabel": {
            "vi": "Mở Báo cáo",
            "en": "Open Reports",
            "zh": "打开 Reports",
            "th": "เปิด Reports",
            "id": "Buka Reports",
            "ms": "Buka Reports"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-create-a-learning-report",
          "title": {
            "vi": "Soạn báo cáo đúng học viên, lớp và kỳ",
            "en": "Create a report for the right student, class, and period",
            "zh": "为正确学员、班级和周期创建报告",
            "th": "สร้างรายงานให้ถูกนักเรียน ชั้น และช่วงเวลา",
            "id": "Membuat laporan untuk siswa, kelas, dan periode yang benar",
            "ms": "Mencipta laporan untuk pelajar, kelas dan tempoh yang betul"
          },
          "content": {
            "vi": "## Report phải neo vào đúng học viên và buổi học\nMàn New report có Class, Student, Program, Report type, Level, Term, mẫu, buổi học và Content. Với báo cáo theo buổi, buổi học là trường rất quan trọng vì Class detail dùng nó để nhóm report vào đúng tab của buổi học.\nKhi mở New report từ Class detail, app có thể truyền sẵn class và buổi học. Nếu mở từ Báo cáo, giáo viên phải chọn tay. Trước khi gửi, đọc lại tên học viên, lớp, kỳ và nội dung để tránh gửi nhận xét của em này sang phụ huynh em khác.\n### Thao tác an toàn\n- Chọn Class trước để danh sách Student tải đúng.\n- Chọn đúng Student.\n- Chọn Report type là By buổi học hoặc By term theo yêu cầu.\n- Với By buổi học, chọn buổi học tương ứng buổi học.\n- Nhập Content, attach file nếu cần rồi bấm Send report.\n### Cạm bẫy thường gặp\nKhông dùng cùng nội dung report cho anh chị em hoặc học viên cùng tên. ID học viên khác nhau, phụ huynh nhận khác nhau và lỗi này rất khó giải thích sau khi đã gửi.",
            "en": "## Create a report for the right student, class, and period\n\nOn the New report screen, the teacher should treat the signed-in account as the source of truth. New report requires Class, Student, report type, session or term, content, and optional files. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Missing sessionDate makes the report fail to match the class Reports tab and parents cannot find the right lesson. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nMissing sessionDate makes the report fail to match the class Reports tab and parents cannot find the right lesson.",
            "zh": "## 为正确学员、班级和周期创建报告\n\n在 New report 页面，教师应把当前登录账号当作唯一可信来源。New report 需要 Class、Student、报告类型、课次或学期、内容和可选文件。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。缺少 sessionDate 会让报告无法匹配班级 Reports 标签，家长难找对应课次。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n缺少 sessionDate 会让报告无法匹配班级 Reports 标签，家长难找对应课次。",
            "th": "## สร้างรายงานให้ถูกนักเรียน ชั้น และช่วงเวลา\n\nในหน้าจอ New report ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง New report ต้องมี Class, Student, report type, session หรือ term, content และไฟล์ถ้ามี แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ไม่มี sessionDate ทำให้ report ไม่ตรงแท็บ Reports ของชั้นและผู้ปกครองหาไม่เจอ หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nไม่มี sessionDate ทำให้ report ไม่ตรงแท็บ Reports ของชั้นและผู้ปกครองหาไม่เจอ",
            "id": "## Membuat laporan untuk siswa, kelas, dan periode yang benar\n\nDi layar New report, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. New report membutuhkan Class, Student, jenis laporan, session atau term, content, dan file opsional. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Tanpa sessionDate, report tidak cocok dengan tab Reports kelas dan orang tua sulit menemukan sesi. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nTanpa sessionDate, report tidak cocok dengan tab Reports kelas dan orang tua sulit menemukan sesi.",
            "ms": "## Mencipta laporan untuk pelajar, kelas dan tempoh yang betul\n\nDalam skrin New report, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. New report memerlukan Class, Student, jenis laporan, session atau term, content dan fail pilihan. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Tanpa sessionDate, report tidak sepadan dengan tab Reports kelas dan ibu bapa sukar mencari sesi. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nTanpa sessionDate, report tidak sepadan dengan tab Reports kelas dan ibu bapa sukar mencari sesi."
          },
          "practicePath": "/reports/new",
          "practiceLabel": {
            "vi": "Mở New report",
            "en": "Open New report",
            "zh": "打开 New report",
            "th": "เปิด New report",
            "id": "Buka New report",
            "ms": "Buka New report"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-review-report-history",
          "title": {
            "vi": "Kiểm tra lịch sử và trạng thái báo cáo",
            "en": "Review report history and status",
            "zh": "检查报告历史和状态",
            "th": "ตรวจประวัติและสถานะรายงาน",
            "id": "Meninjau riwayat dan status laporan",
            "ms": "Menyemak sejarah dan status laporan"
          },
          "content": {
            "vi": "## History là nơi kiểm tra report đã đi tới đâu\nSau khi gửi report, quay lại Báo cáo để xem lịch sử. Mỗi dòng cho biết lớp, học viên, thời điểm và số người đã mở. Search giúp tìm theo tên; filter theo lớp giúp kiểm tra nhanh những báo cáo của một nhóm học viên.\nNếu phụ huynh nói chưa thấy report, đừng gửi lại ngay. Trước hết kiểm tra history xem report đã tạo chưa, opened là bao nhiêu và nội dung có đúng học viên không. Khi cần hỗ trợ, gửi ID hoặc thông tin report cho trung tâm thay vì tạo bản thứ hai.\n### Thao tác an toàn\n- Mở Báo cáo sau khi gửi.\n- Dùng search theo tên học viên hoặc từ khoá.\n- Lọc theo lớp khi cần soát cả nhóm.\n- Kiểm tra trạng thái opened và số người nhận.\n- Chỉ gửi lại khi chắc bản cũ sai hoặc chưa tạo.\n### Cạm bẫy thường gặp\nĐừng coi opened bằng 0 là lỗi gửi. Có thể phụ huynh chưa mở app; hãy kiểm tra thông báo hoặc liên hệ đúng kênh trước khi tạo report trùng.",
            "en": "## Review report history and status\n\nOn the Reports screen, the teacher should treat the signed-in account as the source of truth. Reports history has search, class filters, and opened counts on each report. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Resending because history was not checked can create duplicate reports for parents. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nResending because history was not checked can create duplicate reports for parents.",
            "zh": "## 检查报告历史和状态\n\n在 Reports 页面，教师应把当前登录账号当作唯一可信来源。Reports history 提供搜索、班级筛选和每份报告的 opened 统计。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。未查历史就重发，可能给家长生成重复报告。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n未查历史就重发，可能给家长生成重复报告。",
            "th": "## ตรวจประวัติและสถานะรายงาน\n\nในหน้าจอ Reports ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Reports history มี search, filter ตามชั้น และจำนวน opened ของแต่ละ report แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ส่ง report ซ้ำเพราะไม่ตรวจ history อาจสร้างรายงานซ้ำให้ผู้ปกครอง หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nส่ง report ซ้ำเพราะไม่ตรวจ history อาจสร้างรายงานซ้ำให้ผู้ปกครอง",
            "id": "## Meninjau riwayat dan status laporan\n\nDi layar Reports, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Reports history memiliki search, filter kelas, dan hitungan opened pada tiap report. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Mengirim ulang karena tidak mengecek history dapat membuat laporan duplikat untuk orang tua. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMengirim ulang karena tidak mengecek history dapat membuat laporan duplikat untuk orang tua.",
            "ms": "## Menyemak sejarah dan status laporan\n\nDalam skrin Reports, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Reports history mempunyai search, filter kelas dan kiraan opened pada setiap report. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Menghantar semula kerana tidak menyemak history boleh mencipta laporan pendua kepada ibu bapa. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMenghantar semula kerana tidak menyemak history boleh mencipta laporan pendua kepada ibu bapa."
          },
          "practicePath": "/reports?section=history",
          "practiceLabel": {
            "vi": "Mở Báo cáo",
            "en": "Open Reports",
            "zh": "打开 Reports",
            "th": "เปิด Reports",
            "id": "Buka Reports",
            "ms": "Buka Reports"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-chat-with-parents-safely",
          "title": {
            "vi": "Chat với phụ huynh an toàn",
            "en": "Chat with parents safely",
            "zh": "安全与家长聊天",
            "th": "แชตกับผู้ปกครองอย่างปลอดภัย",
            "id": "Chat dengan orang tua secara aman",
            "ms": "Chat dengan ibu bapa dengan selamat"
          },
          "content": {
            "vi": "## Chat là kênh chính thức, không phải nơi đổ mọi dữ liệu\nTab Messages hiển thị hội thoại, group chat lớp và badge tin chưa đọc. Từ Class detail, giáo viên có thể bấm chat phụ huynh của từng học viên hoặc mở nhóm lớp. Mọi tin nhắn cần bám đúng người nhận và đúng bối cảnh lớp.\nKhi gửi ảnh, file hoặc nhận xét học viên, hãy kiểm tra header chat trước. Group lớp phù hợp thông báo chung; trao đổi riêng về tiến bộ hoặc hành vi của một học viên nên dùng 1-1 với phụ huynh liên quan.\n### Thao tác an toàn\n- Mở Messages để xem hội thoại chưa đọc.\n- Từ Class detail, bấm chat đúng phụ huynh của học viên.\n- Kiểm tra tên người nhận ở header trước khi gửi.\n- Dùng group chat cho thông báo chung của lớp.\n- Chỉ attach file cần thiết và phù hợp người nhận.\n### Cạm bẫy thường gặp\nKhông gửi bảng điểm hoặc ảnh riêng của một em vào group lớp. Đây là lỗi riêng tư, dù nội dung ban đầu chỉ nhằm trao đổi nhanh.",
            "en": "## Chat with parents safely\n\nOn the Messages screen, the teacher should treat the signed-in account as the source of truth. Messages has one-to-one chats, class group chat, and unread badges; Class detail has parent chat buttons. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Sending one student's data to another parent is a privacy incident; chat files also have their own storage lifecycle. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nSending one student's data to another parent is a privacy incident; chat files also have their own storage lifecycle.",
            "zh": "## 安全与家长聊天\n\n在 Messages 页面，教师应把当前登录账号当作唯一可信来源。Messages 有一对一聊天、班级群聊和未读标记；Class detail 有家长聊天按钮。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。把一个学员资料发给其他家长是隐私事故；聊天文件也有独立存储生命周期。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n把一个学员资料发给其他家长是隐私事故；聊天文件也有独立存储生命周期。",
            "th": "## แชตกับผู้ปกครองอย่างปลอดภัย\n\nในหน้าจอ Messages ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Messages มีแชต 1-1 กลุ่มชั้น และ badge unread; Class detail มีปุ่มแชตผู้ปกครอง แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ส่งข้อมูลเด็กคนหนึ่งให้ผู้ปกครองคนอื่นคือเหตุการณ์ความเป็นส่วนตัว และไฟล์ chat มี lifecycle จัดเก็บของตัวเอง หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nส่งข้อมูลเด็กคนหนึ่งให้ผู้ปกครองคนอื่นคือเหตุการณ์ความเป็นส่วนตัว และไฟล์ chat มี lifecycle จัดเก็บของตัวเอง",
            "id": "## Chat dengan orang tua secara aman\n\nDi layar Messages, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Messages memiliki chat 1-1, group chat kelas, dan badge unread; Class detail punya tombol chat orang tua. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Mengirim data satu siswa ke orang tua lain adalah insiden privasi; file chat juga punya lifecycle penyimpanan sendiri. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMengirim data satu siswa ke orang tua lain adalah insiden privasi; file chat juga punya lifecycle penyimpanan sendiri.",
            "ms": "## Chat dengan ibu bapa dengan selamat\n\nDalam skrin Messages, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Messages mempunyai chat 1-1, group chat kelas dan badge unread; Class detail ada butang chat ibu bapa. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Menghantar data seorang pelajar kepada ibu bapa lain ialah insiden privasi; fail chat juga ada lifecycle storan sendiri. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMenghantar data seorang pelajar kepada ibu bapa lain ialah insiden privasi; fail chat juga ada lifecycle storan sendiri."
          },
          "practicePath": "/messages",
          "practiceLabel": {
            "vi": "Mở Messages",
            "en": "Open Messages",
            "zh": "打开 Messages",
            "th": "เปิด Messages",
            "id": "Buka Messages",
            "ms": "Buka Messages"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Báo cáo: lựa chọn an toàn nhất ở tình huống 1 là gì?",
              "en": "Báo cáo: what is the safest choice in situation 1?",
              "zh": "Báo cáo：情境 1 中最安全的选择是什么？",
              "th": "Báo cáo: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 1 คืออะไร?",
              "id": "Báo cáo: pilihan paling aman pada situasi 1 apa?",
              "ms": "Báo cáo: pilihan paling selamat dalam situasi 1 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng template published, chọn đúng Student và Session trước khi gửi",
                  "en": "Use a published template and choose the right Student and Session before sending",
                  "zh": "使用已发布模板，并在发送前选择正确 Student 与 Session",
                  "th": "ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง",
                  "id": "Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim",
                  "ms": "Gunakan templat published dan pilih Student serta Session betul sebelum menghantar"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gửi report tự do khi trung tâm yêu cầu template",
                  "en": "Send free text when the center requires a template",
                  "zh": "中心要求模板时发送自由文本",
                  "th": "ส่งข้อความอิสระเมื่อศูนย์ต้องใช้ template",
                  "id": "Mengirim teks bebas saat pusat mewajibkan template",
                  "ms": "Menghantar teks bebas apabila pusat mewajibkan templat"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gửi lại mà chưa xem history",
                  "en": "Resend without checking history",
                  "zh": "不查历史就重发",
                  "th": "ส่งซ้ำโดยไม่ดู history",
                  "id": "Mengirim ulang tanpa cek history",
                  "ms": "Menghantar semula tanpa semak history"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi thông tin riêng vào group lớp",
                  "en": "Send private data into class group chat",
                  "zh": "把私密信息发到班级群",
                  "th": "ส่งข้อมูลส่วนตัวเข้ากลุ่มชั้น",
                  "id": "Mengirim data pribadi ke group kelas",
                  "ms": "Menghantar data peribadi ke group kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1: Dùng template published, chọn đúng Student và Session trước khi gửi là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 1: Use a published template and choose the right Student and Session before sending is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 1：使用已发布模板，并在发送前选择正确 Student 与 Session 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1: ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 1: Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 1: Gunakan templat published dan pilih Student serta Session betul sebelum menghantar betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Báo cáo: lựa chọn an toàn nhất ở tình huống 2 là gì?",
              "en": "Báo cáo: what is the safest choice in situation 2?",
              "zh": "Báo cáo：情境 2 中最安全的选择是什么？",
              "th": "Báo cáo: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 2 คืออะไร?",
              "id": "Báo cáo: pilihan paling aman pada situasi 2 apa?",
              "ms": "Báo cáo: pilihan paling selamat dalam situasi 2 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng template published, chọn đúng Student và Session trước khi gửi",
                  "en": "Use a published template and choose the right Student and Session before sending",
                  "zh": "使用已发布模板，并在发送前选择正确 Student 与 Session",
                  "th": "ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง",
                  "id": "Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim",
                  "ms": "Gunakan templat published dan pilih Student serta Session betul sebelum menghantar"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gửi report tự do khi trung tâm yêu cầu template",
                  "en": "Send free text when the center requires a template",
                  "zh": "中心要求模板时发送自由文本",
                  "th": "ส่งข้อความอิสระเมื่อศูนย์ต้องใช้ template",
                  "id": "Mengirim teks bebas saat pusat mewajibkan template",
                  "ms": "Menghantar teks bebas apabila pusat mewajibkan templat"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gửi lại mà chưa xem history",
                  "en": "Resend without checking history",
                  "zh": "不查历史就重发",
                  "th": "ส่งซ้ำโดยไม่ดู history",
                  "id": "Mengirim ulang tanpa cek history",
                  "ms": "Menghantar semula tanpa semak history"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi thông tin riêng vào group lớp",
                  "en": "Send private data into class group chat",
                  "zh": "把私密信息发到班级群",
                  "th": "ส่งข้อมูลส่วนตัวเข้ากลุ่มชั้น",
                  "id": "Mengirim data pribadi ke group kelas",
                  "ms": "Menghantar data peribadi ke group kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2: Dùng template published, chọn đúng Student và Session trước khi gửi là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 2: Use a published template and choose the right Student and Session before sending is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 2：使用已发布模板，并在发送前选择正确 Student 与 Session 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2: ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 2: Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 2: Gunakan templat published dan pilih Student serta Session betul sebelum menghantar betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Báo cáo: lựa chọn an toàn nhất ở tình huống 3 là gì?",
              "en": "Báo cáo: what is the safest choice in situation 3?",
              "zh": "Báo cáo：情境 3 中最安全的选择是什么？",
              "th": "Báo cáo: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 3 คืออะไร?",
              "id": "Báo cáo: pilihan paling aman pada situasi 3 apa?",
              "ms": "Báo cáo: pilihan paling selamat dalam situasi 3 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng template published, chọn đúng Student và Session trước khi gửi",
                  "en": "Use a published template and choose the right Student and Session before sending",
                  "zh": "使用已发布模板，并在发送前选择正确 Student 与 Session",
                  "th": "ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง",
                  "id": "Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim",
                  "ms": "Gunakan templat published dan pilih Student serta Session betul sebelum menghantar"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gửi report tự do khi trung tâm yêu cầu template",
                  "en": "Send free text when the center requires a template",
                  "zh": "中心要求模板时发送自由文本",
                  "th": "ส่งข้อความอิสระเมื่อศูนย์ต้องใช้ template",
                  "id": "Mengirim teks bebas saat pusat mewajibkan template",
                  "ms": "Menghantar teks bebas apabila pusat mewajibkan templat"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gửi lại mà chưa xem history",
                  "en": "Resend without checking history",
                  "zh": "不查历史就重发",
                  "th": "ส่งซ้ำโดยไม่ดู history",
                  "id": "Mengirim ulang tanpa cek history",
                  "ms": "Menghantar semula tanpa semak history"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi thông tin riêng vào group lớp",
                  "en": "Send private data into class group chat",
                  "zh": "把私密信息发到班级群",
                  "th": "ส่งข้อมูลส่วนตัวเข้ากลุ่มชั้น",
                  "id": "Mengirim data pribadi ke group kelas",
                  "ms": "Menghantar data peribadi ke group kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3: Dùng template published, chọn đúng Student và Session trước khi gửi là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 3: Use a published template and choose the right Student and Session before sending is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 3：使用已发布模板，并在发送前选择正确 Student 与 Session 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3: ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 3: Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 3: Gunakan templat published dan pilih Student serta Session betul sebelum menghantar betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Báo cáo: lựa chọn an toàn nhất ở tình huống 4 là gì?",
              "en": "Báo cáo: what is the safest choice in situation 4?",
              "zh": "Báo cáo：情境 4 中最安全的选择是什么？",
              "th": "Báo cáo: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 4 คืออะไร?",
              "id": "Báo cáo: pilihan paling aman pada situasi 4 apa?",
              "ms": "Báo cáo: pilihan paling selamat dalam situasi 4 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng template published, chọn đúng Student và Session trước khi gửi",
                  "en": "Use a published template and choose the right Student and Session before sending",
                  "zh": "使用已发布模板，并在发送前选择正确 Student 与 Session",
                  "th": "ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง",
                  "id": "Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim",
                  "ms": "Gunakan templat published dan pilih Student serta Session betul sebelum menghantar"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gửi report tự do khi trung tâm yêu cầu template",
                  "en": "Send free text when the center requires a template",
                  "zh": "中心要求模板时发送自由文本",
                  "th": "ส่งข้อความอิสระเมื่อศูนย์ต้องใช้ template",
                  "id": "Mengirim teks bebas saat pusat mewajibkan template",
                  "ms": "Menghantar teks bebas apabila pusat mewajibkan templat"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gửi lại mà chưa xem history",
                  "en": "Resend without checking history",
                  "zh": "不查历史就重发",
                  "th": "ส่งซ้ำโดยไม่ดู history",
                  "id": "Mengirim ulang tanpa cek history",
                  "ms": "Menghantar semula tanpa semak history"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi thông tin riêng vào group lớp",
                  "en": "Send private data into class group chat",
                  "zh": "把私密信息发到班级群",
                  "th": "ส่งข้อมูลส่วนตัวเข้ากลุ่มชั้น",
                  "id": "Mengirim data pribadi ke group kelas",
                  "ms": "Menghantar data peribadi ke group kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4: Dùng template published, chọn đúng Student và Session trước khi gửi là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 4: Use a published template and choose the right Student and Session before sending is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 4：使用已发布模板，并在发送前选择正确 Student 与 Session 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4: ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 4: Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 4: Gunakan templat published dan pilih Student serta Session betul sebelum menghantar betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Báo cáo: lựa chọn an toàn nhất ở tình huống 5 là gì?",
              "en": "Báo cáo: what is the safest choice in situation 5?",
              "zh": "Báo cáo：情境 5 中最安全的选择是什么？",
              "th": "Báo cáo: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 5 คืออะไร?",
              "id": "Báo cáo: pilihan paling aman pada situasi 5 apa?",
              "ms": "Báo cáo: pilihan paling selamat dalam situasi 5 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng template published, chọn đúng Student và Session trước khi gửi",
                  "en": "Use a published template and choose the right Student and Session before sending",
                  "zh": "使用已发布模板，并在发送前选择正确 Student 与 Session",
                  "th": "ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง",
                  "id": "Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim",
                  "ms": "Gunakan templat published dan pilih Student serta Session betul sebelum menghantar"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gửi report tự do khi trung tâm yêu cầu template",
                  "en": "Send free text when the center requires a template",
                  "zh": "中心要求模板时发送自由文本",
                  "th": "ส่งข้อความอิสระเมื่อศูนย์ต้องใช้ template",
                  "id": "Mengirim teks bebas saat pusat mewajibkan template",
                  "ms": "Menghantar teks bebas apabila pusat mewajibkan templat"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gửi lại mà chưa xem history",
                  "en": "Resend without checking history",
                  "zh": "不查历史就重发",
                  "th": "ส่งซ้ำโดยไม่ดู history",
                  "id": "Mengirim ulang tanpa cek history",
                  "ms": "Menghantar semula tanpa semak history"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi thông tin riêng vào group lớp",
                  "en": "Send private data into class group chat",
                  "zh": "把私密信息发到班级群",
                  "th": "ส่งข้อมูลส่วนตัวเข้ากลุ่มชั้น",
                  "id": "Mengirim data pribadi ke group kelas",
                  "ms": "Menghantar data peribadi ke group kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5: Dùng template published, chọn đúng Student và Session trước khi gửi là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 5: Use a published template and choose the right Student and Session before sending is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 5：使用已发布模板，并在发送前选择正确 Student 与 Session 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5: ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 5: Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 5: Gunakan templat published dan pilih Student serta Session betul sebelum menghantar betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "Báo cáo: lựa chọn an toàn nhất ở tình huống 6 là gì?",
              "en": "Báo cáo: what is the safest choice in situation 6?",
              "zh": "Báo cáo：情境 6 中最安全的选择是什么？",
              "th": "Báo cáo: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 6 คืออะไร?",
              "id": "Báo cáo: pilihan paling aman pada situasi 6 apa?",
              "ms": "Báo cáo: pilihan paling selamat dalam situasi 6 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng template published, chọn đúng Student và Session trước khi gửi",
                  "en": "Use a published template and choose the right Student and Session before sending",
                  "zh": "使用已发布模板，并在发送前选择正确 Student 与 Session",
                  "th": "ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง",
                  "id": "Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim",
                  "ms": "Gunakan templat published dan pilih Student serta Session betul sebelum menghantar"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gửi report tự do khi trung tâm yêu cầu template",
                  "en": "Send free text when the center requires a template",
                  "zh": "中心要求模板时发送自由文本",
                  "th": "ส่งข้อความอิสระเมื่อศูนย์ต้องใช้ template",
                  "id": "Mengirim teks bebas saat pusat mewajibkan template",
                  "ms": "Menghantar teks bebas apabila pusat mewajibkan templat"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gửi lại mà chưa xem history",
                  "en": "Resend without checking history",
                  "zh": "不查历史就重发",
                  "th": "ส่งซ้ำโดยไม่ดู history",
                  "id": "Mengirim ulang tanpa cek history",
                  "ms": "Menghantar semula tanpa semak history"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi thông tin riêng vào group lớp",
                  "en": "Send private data into class group chat",
                  "zh": "把私密信息发到班级群",
                  "th": "ส่งข้อมูลส่วนตัวเข้ากลุ่มชั้น",
                  "id": "Mengirim data pribadi ke group kelas",
                  "ms": "Menghantar data peribadi ke group kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6: Dùng template published, chọn đúng Student và Session trước khi gửi là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 6: Use a published template and choose the right Student and Session before sending is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 6：使用已发布模板，并在发送前选择正确 Student 与 Session 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6: ใช้ template published และเลือก Student กับ Session ให้ถูกก่อนส่ง ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 6: Gunakan template published dan pilih Student serta Session yang benar sebelum mengirim benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 6: Gunakan templat published dan pilih Student serta Session betul sebelum menghantar betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          }
        ]
      }
    },
    {
      "title": {
        "vi": "Thông báo, HybeLive và an toàn tài khoản",
        "en": "Notifications, HybeLive, and account safety",
        "zh": "通知、HybeLive 与账号安全",
        "th": "การแจ้งเตือน HybeLive และความปลอดภัยบัญชี",
        "id": "Notifikasi, HybeLive, dan keamanan akun",
        "ms": "Pemberitahuan, HybeLive dan keselamatan akaun"
      },
      "lessons": [
        {
          "slug": "teacher-manage-notifications",
          "title": {
            "vi": "Đọc và đánh dấu thông báo",
            "en": "Read and mark notifications",
            "zh": "阅读并标记通知",
            "th": "อ่านและทำเครื่องหมายแจ้งเตือน",
            "id": "Membaca dan menandai notifikasi",
            "ms": "Membaca dan menanda pemberitahuan"
          },
          "content": {
            "vi": "## Bell sheet là hàng đợi việc mới từ trung tâm\nTrong shell của ứng dụng giáo viên, nút chuông mở NotificationsSheet. Sheet tải danh sách thông báo theo `mã giáo viên` và `mã chi nhánh`, hiển thị trạng thái unread, thời gian, tiêu đề và nội dung. Bạn có thể bấm từng dòng để mark read hoặc dùng Mark all read khi đã xử lý hết.\nThông báo thường liên quan đổi lịch, phân công lớp, yêu cầu báo cáo hoặc nhắc buổi Lớp học trực tuyến. Đọc xong nên hành động ở màn tương ứng, không chỉ xoá badge cho sạch.\n### Thao tác an toàn\n- Mở chuông thông báo từ khung ứng dụng.\n- Đọc thông báo unread trước.\n- Bấm vào dòng đã xử lý để mark read.\n- Dùng Mark all read chỉ khi đã xem toàn bộ danh sách.\n- Nếu thông báo nói đổi lịch, quay lại Schedule để kiểm tra buổi học mới.\n### Cạm bẫy thường gặp\nĐừng mark all read đầu ngày khi chưa đọc. Badge biến mất nhưng lịch hoặc yêu cầu mới vẫn có thể cần bạn xử lý ngay.",
            "en": "## Read and mark notifications\n\nOn the Profile screen, the teacher should treat the signed-in account as the source of truth. The bell sheet loads notifications, with Mark all read and row click to mark one notification read. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Ignoring center notifications makes teachers miss schedule changes, live sessions, or report requests. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nIgnoring center notifications makes teachers miss schedule changes, live sessions, or report requests.",
            "zh": "## 阅读并标记通知\n\n在 Profile 页面，教师应把当前登录账号当作唯一可信来源。铃铛面板加载通知，支持 Mark all read 和点击单条标记已读。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。忽略中心通知会错过调课、直播或报告要求。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n忽略中心通知会错过调课、直播或报告要求。",
            "th": "## อ่านและทำเครื่องหมายแจ้งเตือน\n\nในหน้าจอ Profile ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง ชีตกระดิ่งโหลด notifications มี Mark all read และกดแถวเพื่อ mark read ทีละรายการ แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ละเลยแจ้งเตือนจากศูนย์ทำให้ครูพลาดการเปลี่ยนตาราง live หรือคำขอรายงาน หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nละเลยแจ้งเตือนจากศูนย์ทำให้ครูพลาดการเปลี่ยนตาราง live หรือคำขอรายงาน",
            "id": "## Membaca dan menandai notifikasi\n\nDi layar Profile, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Sheet bel memuat notifications, dengan Mark all read dan klik baris untuk menandai satu notifikasi. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Mengabaikan notifikasi pusat membuat guru melewatkan perubahan jadwal, live, atau permintaan laporan. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMengabaikan notifikasi pusat membuat guru melewatkan perubahan jadwal, live, atau permintaan laporan.",
            "ms": "## Membaca dan menanda pemberitahuan\n\nDalam skrin Profile, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Sheet loceng memuat notifications, dengan Mark all read dan klik baris untuk menanda satu pemberitahuan. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Mengabaikan pemberitahuan pusat membuat guru terlepas perubahan jadual, live atau permintaan laporan. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMengabaikan pemberitahuan pusat membuat guru terlepas perubahan jadual, live atau permintaan laporan."
          },
          "practicePath": "/?notifications=1",
          "practiceLabel": {
            "vi": "Mở Home",
            "en": "Open Home",
            "zh": "打开 Home",
            "th": "เปิด Home",
            "id": "Buka Home",
            "ms": "Buka Home"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-host-hybelive-safely",
          "title": {
            "vi": "Tổ chức HybeLive an toàn",
            "en": "Host HybeLive safely",
            "zh": "安全主持 HybeLive",
            "th": "จัด HybeLive อย่างปลอดภัย",
            "id": "Mengadakan HybeLive dengan aman",
            "ms": "Mengendalikan HybeLive dengan selamat"
          },
          "content": {
            "vi": "## HybeLive phải gắn với đúng lớp và thời điểm\nMàn Lớp học trực tuyến phục vụ buổi học trực tuyến hoặc hoạt động cần phát trực tiếp. Trước khi mở phòng, giáo viên cần kiểm tra lớp, thời gian và nhóm người nhận thông báo. Nếu Lớp học trực tuyến dùng cho buổi học cụ thể, hãy đối chiếu với Schedule để tránh mở sai lớp.\nKhi kết thúc, cần rời và đóng phòng đúng cách để học viên không tiếp tục vào link cũ. Nếu có sự cố âm thanh, camera hoặc mạng, thông báo trong chat lớp bằng câu ngắn và quay lại Lớp học trực tuyến khi đã ổn định.\n### Thao tác an toàn\n- Mở Lớp học trực tuyến từ menu hoặc đường dẫn /Lớp học trực tuyến.\n- Chọn đúng lớp hoặc ngữ cảnh buổi học.\n- Kiểm tra camera, microphone và đường truyền trước khi báo lớp.\n- Gửi thông báo lớp bằng kênh chính thức nếu cần.\n- Kết thúc phòng khi buổi Lớp học trực tuyến đã xong.\n### Cạm bẫy thường gặp\nKhông dùng link Lớp học trực tuyến cũ cho buổi mới. Link cũ có thể gắn sai buổi học hoặc nhóm người nhận, khiến báo cáo tham gia không khớp.",
            "en": "## Host HybeLive safely\n\nOn the HybeLive screen, the teacher should treat the signed-in account as the source of truth. The /live route is code-split separately and serves the teacher live workflow. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Starting live for the wrong class or forgetting to end the room sends parents and students the wrong signal. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nStarting live for the wrong class or forgetting to end the room sends parents and students the wrong signal.",
            "zh": "## 安全主持 HybeLive\n\n在 HybeLive 页面，教师应把当前登录账号当作唯一可信来源。/live 路由单独拆包，用于教师直播流程。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。给错误班级开直播或忘记结束房间，会向家长和学员发出错误信号。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n给错误班级开直播或忘记结束房间，会向家长和学员发出错误信号。",
            "th": "## จัด HybeLive อย่างปลอดภัย\n\nในหน้าจอ HybeLive ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง route /live ถูก code-split แยกและใช้กับ workflow live ของครู แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน เปิด live ผิดชั้นหรือ忘记ปิดห้องทำให้ผู้ปกครองและนักเรียนได้รับสัญญาณผิด หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nเปิด live ผิดชั้นหรือ忘记ปิดห้องทำให้ผู้ปกครองและนักเรียนได้รับสัญญาณผิด",
            "id": "## Mengadakan HybeLive dengan aman\n\nDi layar HybeLive, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Route /live dipisah bundle dan melayani alur live guru. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Membuka live untuk kelas salah atau lupa mengakhiri room mengirim sinyal salah ke orang tua dan siswa. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMembuka live untuk kelas salah atau lupa mengakhiri room mengirim sinyal salah ke orang tua dan siswa.",
            "ms": "## Mengendalikan HybeLive dengan selamat\n\nDalam skrin HybeLive, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Route /live dipisah bundle dan melayani aliran live guru. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Membuka live untuk kelas salah atau lupa menamatkan room menghantar isyarat salah kepada ibu bapa dan pelajar. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMembuka live untuk kelas salah atau lupa menamatkan room menghantar isyarat salah kepada ibu bapa dan pelajar."
          },
          "practicePath": "/live",
          "practiceLabel": {
            "vi": "Mở HybeLive",
            "en": "Open HybeLive",
            "zh": "打开 HybeLive",
            "th": "เปิด HybeLive",
            "id": "Buka HybeLive",
            "ms": "Buka HybeLive"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-make-and-receive-calls",
          "title": {
            "vi": "Gọi 1-1 và quyền riêng tư",
            "en": "One-to-one calls and privacy",
            "zh": "一对一通话与隐私",
            "th": "การโทร 1-1 และความเป็นส่วนตัว",
            "id": "Panggilan 1-1 dan privasi",
            "ms": "Panggilan 1-1 dan privasi"
          },
          "content": {
            "vi": "## Cuộc gọi nhanh vẫn cần kiểm tra người nhận\nTeacher app có lớp voice call overlay cho HybeLive 1-1. Khi có cuộc gọi đến, màn hình hiển thị tên, trạng thái và các nút hành động. Khi gọi đi từ ngữ cảnh chat, giáo viên cần chắc người nhận là đúng phụ huynh hoặc người liên hệ của học viên.\nVì cuộc gọi diễn ra thời gian thực, sai người nhận khó thu hồi hơn tin nhắn. Trước khi nói nội dung riêng, xác nhận danh tính người nghe và tránh trao đổi dữ liệu học viên ở nơi có người khác nghe thấy.\n### Thao tác an toàn\n- Gọi từ đúng conversation hoặc học viên trong Class detail.\n- Kiểm tra tên người nhận trên overlay.\n- Từ chối hoặc hủy nếu không chắc đúng người.\n- Khi nghe máy, xác nhận ngắn người đang trao đổi.\n- Kết thúc cuộc gọi rồi ghi chú cần thiết trong MoovPark nếu có việc phải theo dõi.\n### Cạm bẫy thường gặp\nKhông đọc điểm số, sức khoẻ hoặc hành vi của học viên qua loa ngoài ở văn phòng đông người. Dù gọi đúng phụ huynh, môi trường nghe cũng là một phần của quyền riêng tư.",
            "en": "## One-to-one calls and privacy\n\nOn the Messages screen, the teacher should treat the signed-in account as the source of truth. The voice call overlay belongs to HybeLive one-to-one calls, with call state and accept, reject, or end actions. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Calling the wrong parent or discussing student data in public is a privacy issue even if calls are not stored like chat. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nCalling the wrong parent or discussing student data in public is a privacy issue even if calls are not stored like chat.",
            "zh": "## 一对一通话与隐私\n\n在 Messages 页面，教师应把当前登录账号当作唯一可信来源。语音通话浮层属于 HybeLive 一对一通话，含状态和接听、拒绝或结束操作。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。打给错误家长或在公共场所讨论学员数据，都是隐私问题，即使通话不像聊天那样保存。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n打给错误家长或在公共场所讨论学员数据，都是隐私问题，即使通话不像聊天那样保存。",
            "th": "## การโทร 1-1 และความเป็นส่วนตัว\n\nในหน้าจอ Messages ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง voice call overlay เป็นของ HybeLive 1-1 มีสถานะและปุ่มรับ ปฏิเสธ หรือจบสาย แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน โทรผิดผู้ปกครองหรือคุยข้อมูลนักเรียนในที่สาธารณะเป็นปัญหาความเป็นส่วนตัว แม้การโทรจะไม่เก็บเหมือน chat หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nโทรผิดผู้ปกครองหรือคุยข้อมูลนักเรียนในที่สาธารณะเป็นปัญหาความเป็นส่วนตัว แม้การโทรจะไม่เก็บเหมือน chat",
            "id": "## Panggilan 1-1 dan privasi\n\nDi layar Messages, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Overlay voice call milik HybeLive 1-1, dengan status panggilan dan tombol terima, tolak, atau akhiri. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Menelepon orang tua yang salah atau membahas data siswa di tempat umum adalah masalah privasi meski panggilan tidak disimpan seperti chat. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMenelepon orang tua yang salah atau membahas data siswa di tempat umum adalah masalah privasi meski panggilan tidak disimpan seperti chat.",
            "ms": "## Panggilan 1-1 dan privasi\n\nDalam skrin Messages, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Overlay voice call milik HybeLive 1-1, dengan status panggilan dan butang terima, tolak atau tamat. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Menelefon ibu bapa yang salah atau membincangkan data pelajar di tempat awam ialah isu privasi walaupun panggilan tidak disimpan seperti chat. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nMenelefon ibu bapa yang salah atau membincangkan data pelajar di tempat awam ialah isu privasi walaupun panggilan tidak disimpan seperti chat."
          },
          "practicePath": "/messages?mode=call",
          "practiceLabel": {
            "vi": "Mở Chat",
            "en": "Open Chat",
            "zh": "打开 Chat",
            "th": "เปิด Chat",
            "id": "Buka Chat",
            "ms": "Buka Chat"
          },
          "durationSec": 420
        },
        {
          "slug": "teacher-device-language-and-logout",
          "title": {
            "vi": "Ngôn ngữ, push token, logout và thiết bị chung",
            "en": "Language, push token, logout, and shared devices",
            "zh": "语言、推送 token、退出和共享设备",
            "th": "ภาษา push token logout และอุปกรณ์ใช้ร่วมกัน",
            "id": "Bahasa, push token, logout, dan perangkat bersama",
            "ms": "Bahasa, push token, logout dan peranti kongsi"
          },
          "content": {
            "vi": "## Thiết bị của giáo viên cũng là một phần bảo mật\nCài đặt là nơi kiểm tra cài đặt cá nhân như ngôn ngữ hoặc đổi mật khẩu. khung ứng dụng còn đăng ký web push theo `userId`, nên thiết bị đang đăng nhập có thể nhận thông báo từ trung tâm, tin chat và nhắc lịch học.\nNếu dùng máy tính hoặc điện thoại chung ở trung tâm, giáo viên phải sign out sau ca dạy. Chỉ tắt tab trình duyệt không đủ, vì phiên đăng nhập hoặc push token có thể vẫn còn hiệu lực cho người mở sau.\n### Thao tác an toàn\n- Mở Cài đặt để kiểm tra ngôn ngữ và cài đặt cá nhân.\n- Dùng Change password khi nghi ngờ mật khẩu lộ.\n- Không lưu mật khẩu trên thiết bị dùng chung.\n- Sau ca dạy, mở menu và bấm Sign out.\n- Khi đổi thiết bị, kiểm tra lại thông báo push hoạt động đúng tài khoản.\n### Cạm bẫy thường gặp\nĐừng để tài khoản giáo viên mở trên máy phòng học. Người sau có thể thấy chat phụ huynh, report và lịch dạy mà không cần biết mật khẩu.",
            "en": "## Language, push token, logout, and shared devices\n\nOn the Settings screen, the teacher should treat the signed-in account as the source of truth. Settings contains account preferences; the shell also registers web push by userId and has sign out in the drawer. The app scopes data by the current teacher and center, so the safe habit is to check the visible class, session, student, and status before saving anything.\n\nThis workflow protects children data and keeps reports, attendance, assignments, chat, and payroll aligned. Failing to log out on shared devices leaves notifications, chat, and schedules open to the next user. If something looks missing, refresh the screen or ask the center to check assignment, rather than borrowing another teacher's ID or keeping records outside MoovPark.\n\n### Detailed workflow\n\n- Open the named screen from the teacher app.\n- Check the center, class, session, and student context.\n- Use the visible button or form field instead of a guessed URL.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nFailing to log out on shared devices leaves notifications, chat, and schedules open to the next user.",
            "zh": "## 语言、推送 token、退出和共享设备\n\n在 Settings 页面，教师应把当前登录账号当作唯一可信来源。Settings 保存账号偏好；shell 还按 userId 注册 web push，并在 drawer 提供退出。 系统会按当前教师和中心限制数据范围，因此保存前必须核对可见的班级、课次、学员和状态。\n\n这个流程能保护儿童数据，并让报告、考勤、作业、聊天和薪资保持一致。共享设备不退出，会把通知、聊天和课表暴露给下一个使用者。 如果看起来缺少内容，请刷新页面或请中心检查分配，不要借用其他教师 ID，也不要把记录放在 MoovPark 外。\n\n### 详细操作\n\n- 从教师应用打开指定页面。\n- 核对中心、班级、课次和学员上下文。\n- 使用页面上可见的按钮或表单字段，不要猜 URL。\n- 只保存一次；出错后先刷新或重开，再决定是否重试。\n\n### 常见陷阱\n\n共享设备不退出，会把通知、聊天和课表暴露给下一个使用者。",
            "th": "## ภาษา push token logout และอุปกรณ์ใช้ร่วมกัน\n\nในหน้าจอ Settings ครูควรมองบัญชีที่เข้าสู่ระบบเป็นแหล่งข้อมูลจริง Settings มีค่าบัญชี; shell ยังลงทะเบียน web push ตาม userId และมี sign out ใน drawer แอปจำกัดข้อมูลตามครูและศูนย์ปัจจุบัน ดังนั้นก่อนบันทึกต้องตรวจชั้น session นักเรียน และสถานะที่เห็นอยู่\n\nขั้นตอนนี้ช่วยปกป้องข้อมูลเด็ก และทำให้รายงาน การเข้าเรียน งานมอบหมาย แชต และเงินเดือนตรงกัน ไม่ logout บนอุปกรณ์ร่วมทำให้ notifications, chat และ schedule เปิดให้คนถัดไป หากข้อมูลเหมือนหาย ให้รีเฟรชหรือขอให้ศูนย์ตรวจการมอบหมาย แทนการยืม teacherId ของคนอื่นหรือจดไว้นอก MoovPark\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้าจอที่ระบุจากแอปครู\n- ตรวจศูนย์ ชั้น session และบริบทนักเรียน\n- ใช้ปุ่มหรือช่องฟอร์มที่เห็นจริง ไม่เดา URL\n- บันทึกครั้งเดียว แล้วรีเฟรชหรือลองเปิดใหม่ก่อนส่งซ้ำหลังเกิดข้อผิดพลาด\n\n### กับดักที่พบบ่อย\n\nไม่ logout บนอุปกรณ์ร่วมทำให้ notifications, chat และ schedule เปิดให้คนถัดไป",
            "id": "## Bahasa, push token, logout, dan perangkat bersama\n\nDi layar Settings, guru harus menganggap akun yang sedang masuk sebagai sumber kebenaran. Settings berisi preferensi akun; shell juga mendaftarkan web push berdasarkan userId dan punya sign out di drawer. Aplikasi membatasi data berdasarkan guru dan pusat saat ini, jadi kebiasaan aman adalah memeriksa kelas, session, siswa, dan status yang terlihat sebelum menyimpan apa pun.\n\nAlur ini melindungi data anak dan menjaga laporan, kehadiran, tugas, chat, serta payroll tetap selaras. Tidak logout di perangkat bersama membuat notifikasi, chat, dan jadwal terbuka untuk pengguna berikutnya. Jika ada yang tampak hilang, segarkan layar atau minta pusat memeriksa penugasan, bukan meminjam teacherId guru lain atau menyimpan catatan di luar MoovPark.\n\n### Alur rinci\n\n- Buka layar yang disebutkan dari aplikasi guru.\n- Periksa konteks pusat, kelas, session, dan siswa.\n- Gunakan tombol atau field yang terlihat, bukan URL tebakan.\n- Simpan sekali, lalu segarkan atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nTidak logout di perangkat bersama membuat notifikasi, chat, dan jadwal terbuka untuk pengguna berikutnya.",
            "ms": "## Bahasa, push token, logout dan peranti kongsi\n\nDalam skrin Settings, guru perlu menganggap akaun yang sedang log masuk sebagai sumber kebenaran. Settings mengandungi pilihan akaun; shell juga mendaftarkan web push mengikut userId dan ada sign out dalam drawer. Aplikasi mengehadkan data mengikut guru dan pusat semasa, jadi amalan selamat ialah menyemak kelas, session, pelajar dan status yang kelihatan sebelum menyimpan apa-apa.\n\nAliran ini melindungi data kanak-kanak dan memastikan laporan, kehadiran, tugasan, chat dan gaji kekal selaras. Tidak logout pada peranti kongsi membuat pemberitahuan, chat dan jadual terbuka kepada pengguna seterusnya. Jika sesuatu kelihatan hilang, segarkan skrin atau minta pusat menyemak tugasan, bukan meminjam teacherId guru lain atau menyimpan rekod di luar MoovPark.\n\n### Aliran terperinci\n\n- Buka skrin yang dinamakan daripada aplikasi guru.\n- Semak konteks pusat, kelas, session dan pelajar.\n- Gunakan butang atau medan yang kelihatan, bukan URL yang diteka.\n- Simpan sekali, kemudian segar semula atau buka semula sebelum mencuba selepas ralat.\n\n### Perangkap biasa\n\nTidak logout pada peranti kongsi membuat pemberitahuan, chat dan jadual terbuka kepada pengguna seterusnya."
          },
          "practicePath": "/settings",
          "practiceLabel": {
            "vi": "Mở Cài đặt",
            "en": "Open Settings",
            "zh": "打开 Settings",
            "th": "เปิด Settings",
            "id": "Buka Settings",
            "ms": "Buka Settings"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "An toàn tài khoản: lựa chọn an toàn nhất ở tình huống 1 là gì?",
              "en": "An toàn tài khoản: what is the safest choice in situation 1?",
              "zh": "An toàn tài khoản：情境 1 中最安全的选择是什么？",
              "th": "An toàn tài khoản: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 1 คืออะไร?",
              "id": "An toàn tài khoản: pilihan paling aman pada situasi 1 apa?",
              "ms": "An toàn tài khoản: pilihan paling selamat dalam situasi 1 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung",
                  "en": "Read notifications, open the right Live or Chat, and log out on shared devices",
                  "zh": "阅读通知，打开正确 Live 或 Chat，并在共享设备退出",
                  "th": "อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม",
                  "id": "Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama",
                  "ms": "Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mark all read khi chưa đọc",
                  "en": "Mark all read before reading",
                  "zh": "未读就全部标已读",
                  "th": "Mark all read ก่อนอ่าน",
                  "id": "Mark all read sebelum membaca",
                  "ms": "Mark all read sebelum membaca"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dùng link live cũ cho buổi mới",
                  "en": "Reuse an old live link for a new session",
                  "zh": "新课次复用旧直播链接",
                  "th": "ใช้ link live เก่าสำหรับคาบใหม่",
                  "id": "Memakai link live lama untuk sesi baru",
                  "ms": "Menggunakan link live lama untuk sesi baharu"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Để tài khoản mở trên máy phòng học",
                  "en": "Leave the account open on a classroom device",
                  "zh": "在教室设备上保持账号登录",
                  "th": "ทิ้งบัญชีไว้บนเครื่องห้องเรียน",
                  "id": "Membiarkan akun terbuka di perangkat kelas",
                  "ms": "Membiarkan akaun terbuka pada peranti kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1: Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 1: Read notifications, open the right Live or Chat, and log out on shared devices is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 1：阅读通知，打开正确 Live 或 Chat，并在共享设备退出 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1: อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 1: Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 1: Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "An toàn tài khoản: lựa chọn an toàn nhất ở tình huống 2 là gì?",
              "en": "An toàn tài khoản: what is the safest choice in situation 2?",
              "zh": "An toàn tài khoản：情境 2 中最安全的选择是什么？",
              "th": "An toàn tài khoản: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 2 คืออะไร?",
              "id": "An toàn tài khoản: pilihan paling aman pada situasi 2 apa?",
              "ms": "An toàn tài khoản: pilihan paling selamat dalam situasi 2 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung",
                  "en": "Read notifications, open the right Live or Chat, and log out on shared devices",
                  "zh": "阅读通知，打开正确 Live 或 Chat，并在共享设备退出",
                  "th": "อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม",
                  "id": "Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama",
                  "ms": "Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mark all read khi chưa đọc",
                  "en": "Mark all read before reading",
                  "zh": "未读就全部标已读",
                  "th": "Mark all read ก่อนอ่าน",
                  "id": "Mark all read sebelum membaca",
                  "ms": "Mark all read sebelum membaca"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dùng link live cũ cho buổi mới",
                  "en": "Reuse an old live link for a new session",
                  "zh": "新课次复用旧直播链接",
                  "th": "ใช้ link live เก่าสำหรับคาบใหม่",
                  "id": "Memakai link live lama untuk sesi baru",
                  "ms": "Menggunakan link live lama untuk sesi baharu"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Để tài khoản mở trên máy phòng học",
                  "en": "Leave the account open on a classroom device",
                  "zh": "在教室设备上保持账号登录",
                  "th": "ทิ้งบัญชีไว้บนเครื่องห้องเรียน",
                  "id": "Membiarkan akun terbuka di perangkat kelas",
                  "ms": "Membiarkan akaun terbuka pada peranti kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2: Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 2: Read notifications, open the right Live or Chat, and log out on shared devices is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 2：阅读通知，打开正确 Live 或 Chat，并在共享设备退出 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2: อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 2: Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 2: Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "An toàn tài khoản: lựa chọn an toàn nhất ở tình huống 3 là gì?",
              "en": "An toàn tài khoản: what is the safest choice in situation 3?",
              "zh": "An toàn tài khoản：情境 3 中最安全的选择是什么？",
              "th": "An toàn tài khoản: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 3 คืออะไร?",
              "id": "An toàn tài khoản: pilihan paling aman pada situasi 3 apa?",
              "ms": "An toàn tài khoản: pilihan paling selamat dalam situasi 3 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung",
                  "en": "Read notifications, open the right Live or Chat, and log out on shared devices",
                  "zh": "阅读通知，打开正确 Live 或 Chat，并在共享设备退出",
                  "th": "อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม",
                  "id": "Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama",
                  "ms": "Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mark all read khi chưa đọc",
                  "en": "Mark all read before reading",
                  "zh": "未读就全部标已读",
                  "th": "Mark all read ก่อนอ่าน",
                  "id": "Mark all read sebelum membaca",
                  "ms": "Mark all read sebelum membaca"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dùng link live cũ cho buổi mới",
                  "en": "Reuse an old live link for a new session",
                  "zh": "新课次复用旧直播链接",
                  "th": "ใช้ link live เก่าสำหรับคาบใหม่",
                  "id": "Memakai link live lama untuk sesi baru",
                  "ms": "Menggunakan link live lama untuk sesi baharu"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Để tài khoản mở trên máy phòng học",
                  "en": "Leave the account open on a classroom device",
                  "zh": "在教室设备上保持账号登录",
                  "th": "ทิ้งบัญชีไว้บนเครื่องห้องเรียน",
                  "id": "Membiarkan akun terbuka di perangkat kelas",
                  "ms": "Membiarkan akaun terbuka pada peranti kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3: Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 3: Read notifications, open the right Live or Chat, and log out on shared devices is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 3：阅读通知，打开正确 Live 或 Chat，并在共享设备退出 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3: อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 3: Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 3: Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "An toàn tài khoản: lựa chọn an toàn nhất ở tình huống 4 là gì?",
              "en": "An toàn tài khoản: what is the safest choice in situation 4?",
              "zh": "An toàn tài khoản：情境 4 中最安全的选择是什么？",
              "th": "An toàn tài khoản: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 4 คืออะไร?",
              "id": "An toàn tài khoản: pilihan paling aman pada situasi 4 apa?",
              "ms": "An toàn tài khoản: pilihan paling selamat dalam situasi 4 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung",
                  "en": "Read notifications, open the right Live or Chat, and log out on shared devices",
                  "zh": "阅读通知，打开正确 Live 或 Chat，并在共享设备退出",
                  "th": "อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม",
                  "id": "Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama",
                  "ms": "Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mark all read khi chưa đọc",
                  "en": "Mark all read before reading",
                  "zh": "未读就全部标已读",
                  "th": "Mark all read ก่อนอ่าน",
                  "id": "Mark all read sebelum membaca",
                  "ms": "Mark all read sebelum membaca"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dùng link live cũ cho buổi mới",
                  "en": "Reuse an old live link for a new session",
                  "zh": "新课次复用旧直播链接",
                  "th": "ใช้ link live เก่าสำหรับคาบใหม่",
                  "id": "Memakai link live lama untuk sesi baru",
                  "ms": "Menggunakan link live lama untuk sesi baharu"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Để tài khoản mở trên máy phòng học",
                  "en": "Leave the account open on a classroom device",
                  "zh": "在教室设备上保持账号登录",
                  "th": "ทิ้งบัญชีไว้บนเครื่องห้องเรียน",
                  "id": "Membiarkan akun terbuka di perangkat kelas",
                  "ms": "Membiarkan akaun terbuka pada peranti kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4: Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 4: Read notifications, open the right Live or Chat, and log out on shared devices is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 4：阅读通知，打开正确 Live 或 Chat，并在共享设备退出 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4: อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 4: Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 4: Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "An toàn tài khoản: lựa chọn an toàn nhất ở tình huống 5 là gì?",
              "en": "An toàn tài khoản: what is the safest choice in situation 5?",
              "zh": "An toàn tài khoản：情境 5 中最安全的选择是什么？",
              "th": "An toàn tài khoản: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 5 คืออะไร?",
              "id": "An toàn tài khoản: pilihan paling aman pada situasi 5 apa?",
              "ms": "An toàn tài khoản: pilihan paling selamat dalam situasi 5 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung",
                  "en": "Read notifications, open the right Live or Chat, and log out on shared devices",
                  "zh": "阅读通知，打开正确 Live 或 Chat，并在共享设备退出",
                  "th": "อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม",
                  "id": "Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama",
                  "ms": "Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mark all read khi chưa đọc",
                  "en": "Mark all read before reading",
                  "zh": "未读就全部标已读",
                  "th": "Mark all read ก่อนอ่าน",
                  "id": "Mark all read sebelum membaca",
                  "ms": "Mark all read sebelum membaca"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dùng link live cũ cho buổi mới",
                  "en": "Reuse an old live link for a new session",
                  "zh": "新课次复用旧直播链接",
                  "th": "ใช้ link live เก่าสำหรับคาบใหม่",
                  "id": "Memakai link live lama untuk sesi baru",
                  "ms": "Menggunakan link live lama untuk sesi baharu"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Để tài khoản mở trên máy phòng học",
                  "en": "Leave the account open on a classroom device",
                  "zh": "在教室设备上保持账号登录",
                  "th": "ทิ้งบัญชีไว้บนเครื่องห้องเรียน",
                  "id": "Membiarkan akun terbuka di perangkat kelas",
                  "ms": "Membiarkan akaun terbuka pada peranti kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5: Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 5: Read notifications, open the right Live or Chat, and log out on shared devices is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 5：阅读通知，打开正确 Live 或 Chat，并在共享设备退出 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5: อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 5: Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 5: Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          },
          {
            "question": {
              "vi": "An toàn tài khoản: lựa chọn an toàn nhất ở tình huống 6 là gì?",
              "en": "An toàn tài khoản: what is the safest choice in situation 6?",
              "zh": "An toàn tài khoản：情境 6 中最安全的选择是什么？",
              "th": "An toàn tài khoản: ตัวเลือกที่ปลอดภัยที่สุดในสถานการณ์ 6 คืออะไร?",
              "id": "An toàn tài khoản: pilihan paling aman pada situasi 6 apa?",
              "ms": "An toàn tài khoản: pilihan paling selamat dalam situasi 6 apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung",
                  "en": "Read notifications, open the right Live or Chat, and log out on shared devices",
                  "zh": "阅读通知，打开正确 Live 或 Chat，并在共享设备退出",
                  "th": "อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม",
                  "id": "Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama",
                  "ms": "Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mark all read khi chưa đọc",
                  "en": "Mark all read before reading",
                  "zh": "未读就全部标已读",
                  "th": "Mark all read ก่อนอ่าน",
                  "id": "Mark all read sebelum membaca",
                  "ms": "Mark all read sebelum membaca"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dùng link live cũ cho buổi mới",
                  "en": "Reuse an old live link for a new session",
                  "zh": "新课次复用旧直播链接",
                  "th": "ใช้ link live เก่าสำหรับคาบใหม่",
                  "id": "Memakai link live lama untuk sesi baru",
                  "ms": "Menggunakan link live lama untuk sesi baharu"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Để tài khoản mở trên máy phòng học",
                  "en": "Leave the account open on a classroom device",
                  "zh": "在教室设备上保持账号登录",
                  "th": "ทิ้งบัญชีไว้บนเครื่องห้องเรียน",
                  "id": "Membiarkan akun terbuka di perangkat kelas",
                  "ms": "Membiarkan akaun terbuka pada peranti kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6: Đọc notification, mở đúng Live hoặc Chat, và logout trên thiết bị chung là đúng vì bám dữ liệu trong MoovPark; các lựa chọn còn lại dùng nhầm phạm vi, bỏ qua trạng thái hoặc tạo dấu vết ngoài hệ thống.",
              "en": "Situation 6: Read notifications, open the right Live or Chat, and log out on shared devices is correct because it stays inside MoovPark data; the other choices use the wrong scope, ignore status, or create records outside the system.",
              "zh": "情境 6：阅读通知，打开正确 Live 或 Chat，并在共享设备退出 是正确的，因为它留在 MoovPark 数据内；其他选项会用错范围、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6: อ่าน notification เปิด Live หรือ Chat ที่ถูก และ logout บนอุปกรณ์ร่วม ถูกต้องเพราะอยู่ในข้อมูล MoovPark ตัวเลือกอื่นใช้ scope ผิด มองข้ามสถานะ หรือสร้างร่องรอยนอกระบบ",
              "id": "Situasi 6: Baca notification, buka Live atau Chat yang benar, dan logout di perangkat bersama benar karena tetap di data MoovPark; pilihan lain memakai scope salah, mengabaikan status, atau membuat jejak luar sistem.",
              "ms": "Situasi 6: Baca notification, buka Live atau Chat betul dan logout pada peranti kongsi betul kerana kekal dalam data MoovPark; pilihan lain menggunakan skop salah, mengabaikan status atau mencipta jejak luar sistem."
            }
          }
        ]
      }
    }
  ],
  "coverImageUrl": "https://storage.googleapis.com/moovpark-media/web/academy-banners/teacher-classroom.webp"
};
