export default {
  "role": "PARTNER",
  "slug": "moovpark-for-branch-manager",
  "title": {
    "vi": "Điều hành chi nhánh hiệu quả",
    "en": "Run branches effectively",
    "zh": "高效管理分校",
    "th": "บริหารสาขาอย่างมีประสิทธิภาพ",
    "id": "Mengelola cabang secara efektif",
    "ms": "Mengurus cawangan dengan berkesan"
  },
  "summary": {
    "vi": "Điều hành chi nhánh trong phạm vi được giao, từ lớp học, đăng ký, tài chính đến chất lượng.",
    "en": "Operate a branch within delegated scope, from classes, registrations, finance, to quality.",
    "zh": "在授权范围内运营分校，涵盖班级、报名、财务和质量。",
    "th": "ดำเนินงานสาขาภายในขอบเขตที่ได้รับมอบหมาย ตั้งแต่ชั้น สมัคร การเงิน ถึงคุณภาพ",
    "id": "Mengoperasikan cabang dalam scope delegasi, dari kelas, registrasi, finansial, hingga mutu.",
    "ms": "Mengendalikan cawangan dalam skop pewakilan, daripada kelas, pendaftaran, kewangan hingga kualiti."
  },
  "description": {
    "vi": "Khoá này hướng dẫn quản lý chi nhánh dùng MoovPark hằng ngày: xem đúng dữ liệu chi nhánh, biết mục nào mình được thao tác, mở lớp, xử lý đăng ký, đối soát doanh thu, chuẩn bị bảng lương và kiểm tra chất lượng cuối tháng.",
    "en": "This course teaches PARTNER users to run the admin dashboard as branch managers: data boundaries, root-delegated capabilities, program/course/class setup, registrations, revenue reconciliation, payroll preparation, delegated services, and month-end quality controls.",
    "zh": "本课程指导 PARTNER 作为分校管理者使用 admin dashboard：数据边界、root 授权能力、项目/课程/班级设置、报名、收入对账、薪资准备、授权服务和月末质量控制。",
    "th": "คอร์สนี้สอนผู้ใช้ PARTNER ใช้ admin dashboard ในฐานะผู้จัดการสาขา: ขอบเขตข้อมูล capability ที่ root มอบให้ การตั้ง program/course/class การสมัคร กระทบยอดรายได้ เตรียม payroll บริการที่ได้รับมอบสิทธิ์ และควบคุมคุณภาพสิ้นเดือน",
    "id": "Kursus ini mengajarkan pengguna PARTNER menjalankan admin dashboard sebagai manajer cabang: batas data, capability dari root, setup program/course/class, registrasi, rekonsiliasi revenue, payroll preparation, layanan delegasi, dan kontrol mutu akhir bulan.",
    "ms": "Kursus ini mengajar pengguna PARTNER menjalankan admin dashboard sebagai pengurus cawangan: sempadan data, capability daripada root, setup program/course/class, pendaftaran, rekonsiliasi revenue, payroll preparation, perkhidmatan delegasi dan kawalan kualiti akhir bulan."
  },
  "chapters": [
    {
      "slug": "partner-branch-scope-and-delegation",
      "title": {
        "vi": "Khởi động chi nhánh và ranh giới quyền",
        "en": "Branch startup and permission boundaries",
        "zh": "分校启动与权限边界",
        "th": "เริ่มสาขาและขอบเขตสิทธิ์",
        "id": "Awal cabang dan batas izin",
        "ms": "Permulaan cawangan dan batas kebenaran"
      },
      "lessons": [
        {
          "slug": "partner-dashboard-and-branch-scope",
          "title": {
            "vi": "Tổng quan và phạm vi dữ liệu chi nhánh",
            "en": "Dashboard and branch data scope",
            "zh": "Dashboard 与分校数据范围",
            "th": "Dashboard และ scope ข้อมูลสาขา",
            "id": "Dashboard dan scope data cabang",
            "ms": "Dashboard dan skop data cawangan"
          },
          "content": {
            "vi": "## Tổng quan và phạm vi dữ liệu chi nhánh\nTổng quan là màn đầu tiên để quản lý chi nhánh kiểm tra sức khoẻ vận hành trong ngày. Các số lớp đang chạy, đăng ký mới, lịch sắp diễn ra, doanh thu và hoá đơn chỉ có ý nghĩa khi chúng thuộc đúng chi nhánh đang đăng nhập. Vì vậy bước đầu tiên không phải bấm vào số liệu chính, mà là nhìn lại tên chi nhánh, bộ lọc thời gian và các cảnh báo đang áp dụng.\nMột chi nhánh không được xem dữ liệu toàn chuỗi như chủ trung tâm/chủ tổ hợp. Nếu bạn quản lý nhiều điểm vận hành bằng nhiều tài khoản, hãy đăng xuất và đăng nhập đúng tài khoản thay vì suy luận số liệu. Với quyết định nhạy cảm như mở thêm lớp, nhắc thanh toán hoặc điều giáo viên, chỉ dùng dữ liệu có trong Tổng quan của chi nhánh hiện tại.\n### Quy trình thao tác\n- Mở màn hình tương ứng từ menu bên trái.\n- Kiểm tra tên chi nhánh và khoảng thời gian số liệu chính.\n- Bấm vào thẻ liên quan để đi tới màn chi tiết.\n- Đối chiếu dữ liệu chi tiết trước khi ra quyết định vận hành.\n### Cạm bẫy thường gặp\nCạm bẫy lớn nhất là coi Tổng quan như báo cáo toàn trung tâm. quản lý chi nhánh chỉ là chi nhánh con trong cây đơn vị vận hành; số liệu thấp hoặc menu thiếu có thể do phạm vi, không phải hệ thống mất dữ liệu.\nNếu số liệu nhìn bất thường, ghi lại thời điểm, bộ lọc và ảnh màn hình rồi báo chủ chuỗi. Không tự sửa số liệu bằng bảng tính riêng, vì ca sau sẽ không biết nguồn nào là đúng.",
            "en": "## Dashboard and branch data scope\n\nOn the Dashboard screen, a branch manager should work only inside the signed-in branch scope. Dashboard summarizes the current branch's KPIs: classes, registrations, revenue, invoices, schedules, and daily attention items. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. Reading another branch's dashboard leads to wrong class, collection, or parent follow-up decisions. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nReading another branch's dashboard leads to wrong class, collection, or parent follow-up decisions.",
            "zh": "## Dashboard 与分校数据范围\n\n在 Dashboard 页面，分校管理者只能在当前登录分校范围内操作。Dashboard 汇总当前分校 KPI：班级、报名、收入、发票、课表和每日待关注事项。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。读错分校 dashboard 会导致开班、收费或家长跟进决策错误。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n读错分校 dashboard 会导致开班、收费或家长跟进决策错误。",
            "th": "## Dashboard และ scope ข้อมูลสาขา\n\nในหน้าจอ Dashboard ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ Dashboard สรุป KPI ของสาขาปัจจุบัน เช่น ชั้น สมัคร รายได้ invoice ตาราง และงานวันนี้ แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant อ่าน dashboard ผิดสาขาทำให้ตัดสินใจเรื่องชั้น การรับเงิน หรือการติดตามผู้ปกครองผิด หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nอ่าน dashboard ผิดสาขาทำให้ตัดสินใจเรื่องชั้น การรับเงิน หรือการติดตามผู้ปกครองผิด",
            "id": "## Dashboard dan scope data cabang\n\nDi layar Dashboard, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Dashboard merangkum KPI cabang saat ini: kelas, pendaftaran, revenue, invoice, jadwal, dan perhatian harian. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Membaca dashboard cabang lain membuat keputusan kelas, penagihan, atau follow-up orang tua salah. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMembaca dashboard cabang lain membuat keputusan kelas, penagihan, atau follow-up orang tua salah.",
            "ms": "## Dashboard dan skop data cawangan\n\nDalam skrin Dashboard, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Dashboard merangkum KPI cawangan semasa: kelas, pendaftaran, revenue, invoice, jadual dan perhatian harian. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Membaca dashboard cawangan lain membuat keputusan kelas, kutipan atau susulan ibu bapa salah. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nMembaca dashboard cawangan lain membuat keputusan kelas, kutipan atau susulan ibu bapa salah."
          },
          "practicePath": "/admin?scope=branch",
          "practiceLabel": {
            "vi": "Mở Tổng quan chi nhánh",
            "en": "Open branch Dashboard",
            "zh": "打开分校 Dashboard",
            "th": "เปิด Dashboard สาขา",
            "id": "Buka Dashboard cabang",
            "ms": "Buka Dashboard cawangan"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-understand-delegated-features",
          "title": {
            "vi": "Nhận biết chức năng được uỷ quyền",
            "en": "Recognize delegated features",
            "zh": "识别授权功能",
            "th": "รู้จักฟีเจอร์ที่ได้รับมอบสิทธิ์",
            "id": "Mengenali fitur delegasi",
            "ms": "Mengenali fungsi pewakilan"
          },
          "content": {
            "vi": "## Nhận biết chức năng được uỷ quyền\nTài khoản quản lý chi nhánh luôn có Tổng quan, Phân công giáo viên, Chương trình, Khoá học, Lớp học, Lịch học, Đăng ký, Sự kiện, Doanh thu, Hoá đơn, Điểm danh, Đánh giá, Duyệt bản dịch và Cài đặt. Các mục như Nhân sự, Tuyển dụng, Học viên, MoovPass, Tài khoản ngân hàng, Chuẩn bị bảng lương, Báo cáo, Chứng chỉ và Thông báo chỉ hiện khi chủ trung tâm/chủ tổ hợp cấp quyền tương ứng.\nKhi một mục bị ẩn, hãy hỏi người quản lý xem tài khoản chi nhánh đã được cấp quyền chưa. Không tự nhập đường dẫn lạ để thử; nếu thiếu mục cần làm, hãy xin cấp quyền đúng cách. Quyền được thu hồi cũng không xoá lịch sử cũ; nó chỉ chặn thao tác tiếp theo để giữ dấu vết vận hành.\n### Quy trình thao tác\n- Mở menu bên trái và rà các nhóm Vận hành, Dịch vụ dùng chung, Báo cáo nhanh.\n- Ghi nhận menu nào đang có mặt trong tài khoản chi nhánh.\n- Với việc ngoài menu, gửi yêu cầu uỷ quyền kèm lý do và thời hạn cần xử lý.\n- Sau khi được cấp quyền, hãy đăng nhập lại hoặc tải lại trang để thấy mục mới.\n### Cạm bẫy thường gặp\nĐừng mượn tài khoản người khác để làm nhanh. Khi kiểm tra lại phát sinh, hệ thống sẽ ghi nhận sai người, sai chi nhánh và làm mọi cuộc đối soát sau đó khó hơn.\nMột chi nhánh vận hành tốt là chi nhánh biết rõ ranh giới của mình, không phải chi nhánh thấy nhiều menu nhất.",
            "en": "## Recognize delegated features\n\nOn the Sidebar screen, a branch manager should work only inside the signed-in branch scope. The PARTNER sidebar changes by delegated capability from root; branches do not all see the same features. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. Promising work that has not been delegated makes parents or staff wait for the wrong owner. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nPromising work that has not been delegated makes parents or staff wait for the wrong owner.",
            "zh": "## 识别授权功能\n\n在 Sidebar 页面，分校管理者只能在当前登录分校范围内操作。PARTNER 侧边栏会根据 root 授权变化；不同分校不会看到同一功能集。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。承诺未授权事项会让家长或员工等错负责人。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n承诺未授权事项会让家长或员工等错负责人。",
            "th": "## รู้จักฟีเจอร์ที่ได้รับมอบสิทธิ์\n\nในหน้าจอ Sidebar ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ Sidebar ของ PARTNER เปลี่ยนตาม capability ที่ root มอบให้ แต่ละสาขาจึงเห็นไม่เท่ากัน แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant รับปากงานที่ยังไม่ได้รับมอบสิทธิ์ทำให้ผู้ปกครองหรือทีมงานรอผิดคน หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nรับปากงานที่ยังไม่ได้รับมอบสิทธิ์ทำให้ผู้ปกครองหรือทีมงานรอผิดคน",
            "id": "## Mengenali fitur delegasi\n\nDi layar Sidebar, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Sidebar PARTNER berubah sesuai capability dari root; tiap cabang bisa berbeda. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Menjanjikan pekerjaan yang belum didelegasikan membuat orang tua atau staf menunggu pemilik yang salah. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMenjanjikan pekerjaan yang belum didelegasikan membuat orang tua atau staf menunggu pemilik yang salah.",
            "ms": "## Mengenali fungsi pewakilan\n\nDalam skrin Sidebar, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Sidebar PARTNER berubah mengikut capability daripada root; setiap cawangan boleh berbeza. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Berjanji kerja yang belum diwakilkan membuat ibu bapa atau staf menunggu pemilik yang salah. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nBerjanji kerja yang belum diwakilkan membuat ibu bapa atau staf menunggu pemilik yang salah."
          },
          "practicePath": "/admin?capabilities=1",
          "practiceLabel": {
            "vi": "Kiểm tra menu được uỷ quyền",
            "en": "Check delegated menus",
            "zh": "检查已授权菜单",
            "th": "ตรวจเมนูที่ได้รับมอบสิทธิ์",
            "id": "Periksa menu delegasi",
            "ms": "Semak menu pewakilan"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-settings-and-translation-review",
          "title": {
            "vi": "Cài đặt và Duyệt bản dịch",
            "en": "Settings and Translation Review",
            "zh": "Settings 与 Translation Review",
            "th": "Settings และ Translation Review",
            "id": "Settings dan Translation Review",
            "ms": "Settings dan Translation Review"
          },
          "content": {
            "vi": "## Cài đặt và Duyệt bản dịch\nCài đặt là nơi chi nhánh kiểm tra thông tin vận hành cơ bản, còn Duyệt bản dịch là hàng rào chất lượng cho nội dung đa ngôn ngữ. Với môi trường có phụ huynh dùng nhiều ngôn ngữ, một câu dịch sai về giờ học, phí giữ chỗ hoặc điều kiện tham gia sự kiện có thể tạo ra tranh cãi dù dữ liệu gốc đúng.\nKhi duyệt bản dịch, hãy đọc theo ngữ cảnh nghiệp vụ chứ không chỉ so từ. Tên lớp, tuổi học viên, ngày giờ, giá tiền, chính sách hoàn phí và hướng dẫn an toàn cần giữ đúng ý. Nếu không chắc ngôn ngữ đích, đánh dấu cần chủ chuỗi hoặc người bản ngữ kiểm tra thay vì bấm duyệt cho xong.\n### Quy trình thao tác\n- Mở Cài đặt để kiểm tra thông tin chi nhánh cần công khai nội bộ.\n- Vào Duyệt bản dịch và lọc các mục đang chờ.\n- So sánh bản dịch với nội dung nguồn tiếng Việt.\n- duyệt khi đúng ý hoặc gửi lại chủ chuỗi nếu cần sửa nội dung gốc.\n### Cạm bẫy thường gặp\nĐừng sửa Cài đặt để che lỗi nội dung. Cài đặt chi nhánh và bản dịch là hai lớp khác nhau; thay sai Cài đặt có thể ảnh hưởng nhiều màn, trong khi lỗi dịch cần xử lý ở review mục.\nƯu tiên review các nội dung chạm phụ huynh trước: lịch, phí, thông báo lớp, sự kiện và chứng chỉ.",
            "en": "## Settings and Translation Review\n\nOn the Translation Review screen, a branch manager should work only inside the signed-in branch scope. Translation Review lets the branch review generated multilingual content before parents and staff read it. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. Ignoring a bad translation can make parents misunderstand schedules, fees, or safety notices. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nIgnoring a bad translation can make parents misunderstand schedules, fees, or safety notices.",
            "zh": "## Settings 与 Translation Review\n\n在 Translation Review 页面，分校管理者只能在当前登录分校范围内操作。Translation Review 让分校在家长和员工阅读前审核自动生成的多语言内容。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。忽略错误翻译可能让家长误解课表、费用或安全通知。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n忽略错误翻译可能让家长误解课表、费用或安全通知。",
            "th": "## Settings และ Translation Review\n\nในหน้าจอ Translation Review ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ Translation Review ให้สาขาตรวจเนื้อหาหลายภาษาก่อนผู้ปกครองและทีมงานอ่าน แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ละเลยคำแปลผิดอาจทำให้ผู้ปกครองเข้าใจตาราง ค่าเรียน หรือประกาศความปลอดภัยผิด หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nละเลยคำแปลผิดอาจทำให้ผู้ปกครองเข้าใจตาราง ค่าเรียน หรือประกาศความปลอดภัยผิด",
            "id": "## Settings dan Translation Review\n\nDi layar Translation Review, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Translation Review membantu cabang meninjau konten multibahasa sebelum dibaca orang tua dan staf. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Mengabaikan terjemahan buruk bisa membuat orang tua salah memahami jadwal, biaya, atau keamanan. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMengabaikan terjemahan buruk bisa membuat orang tua salah memahami jadwal, biaya, atau keamanan.",
            "ms": "## Settings dan Translation Review\n\nDalam skrin Translation Review, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Translation Review membantu cawangan menyemak kandungan pelbagai bahasa sebelum dibaca ibu bapa dan staf. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Mengabaikan terjemahan buruk boleh membuat ibu bapa salah faham jadual, yuran atau keselamatan. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nMengabaikan terjemahan buruk boleh membuat ibu bapa salah faham jadual, yuran atau keselamatan."
          },
          "practicePath": "/admin/translation-review?scope=branch",
          "practiceLabel": {
            "vi": "Mở Duyệt bản dịch",
            "en": "Open Translation Review",
            "zh": "打开 Translation Review",
            "th": "เปิด Translation Review",
            "id": "Buka Translation Review",
            "ms": "Buka Translation Review"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-operational-day-checklist",
          "title": {
            "vi": "Checklist mở và đóng ngày vận hành",
            "en": "Opening and closing day checklist",
            "zh": "开店与收店运营清单",
            "th": "Checklist เปิดและปิดวันทำงาน",
            "id": "Checklist buka dan tutup hari",
            "ms": "Checklist buka dan tutup hari"
          },
          "content": {
            "vi": "## danh sách kiểm tra mở và đóng ngày vận hành\nMột ngày vận hành của quản lý chi nhánh nên có hai nhịp cố định. Đầu ngày, kiểm lịch, giáo viên, phòng, đăng ký mới và các lớp có nguy cơ thiếu người. Cuối ngày, kiểm điểm danh, hoá đơn, doanh thu, review, sự kiện và các lỗi cần chuyển chủ chuỗi. danh sách kiểm tra giúp chi nhánh tránh phụ thuộc trí nhớ của một quản lý duy nhất.\nKhông phải mọi việc đều cần xử lý ngay bởi quản lý chi nhánh. Nếu thiếu quyền, danh sách kiểm tra vẫn ghi nhận tình trạng và người chịu trách nhiệm tiếp theo. Ví dụ lỗi Tài khoản ngân hàng chuyển chủ chuỗi tài chính, yêu cầu Nhân sự chuyển chủ chuỗi nếu chưa có quyền quản lý nhân sự, còn payroll chỉ dừng ở chuẩn bị đề xuất.\n### Quy trình thao tác\n- Đầu ngày mở Tổng quan và Lịch học.\n- Soát lớp hôm nay, teacher assignment, phòng và đăng ký mới.\n- Cuối ngày mở Điểm danh, Hoá đơn, Doanh thu và Đánh giá.\n- Tạo danh sách việc cần chủ chuỗi duyệt hoặc hỗ trợ trước khi rời ca.\n### Cạm bẫy thường gặp\nĐừng đóng ngày chỉ bằng cảm giác quầy đã hết khách. MoovPark còn các dấu vết online: đăng ký đang chờ, hoá đơn chưa khớp, thông báo chưa gửi, review chưa phản hồi và lịch ngày mai chưa khoá.\ndanh sách kiểm tra tốt không làm ngày dài hơn; nó làm ngày mai ít bất ngờ hơn.",
            "en": "## Opening and closing day checklist\n\nOn the Dashboard screen, a branch manager should work only inside the signed-in branch scope. A checklist turns Dashboard into a morning and closing rhythm for schedules, classes, registrations, invoices, and incidents. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. Skipping closing checks makes tomorrow start with pending invoices, schedule conflicts, or unresolved parent feedback. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nSkipping closing checks makes tomorrow start with pending invoices, schedule conflicts, or unresolved parent feedback.",
            "zh": "## 开店与收店运营清单\n\n在 Dashboard 页面，分校管理者只能在当前登录分校范围内操作。清单把 Dashboard 变成早晚检查课表、班级、报名、发票和事件的节奏。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。漏掉收尾会让明天从挂起发票、冲突课表或未关闭家长反馈开始。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n漏掉收尾会让明天从挂起发票、冲突课表或未关闭家长反馈开始。",
            "th": "## Checklist เปิดและปิดวันทำงาน\n\nในหน้าจอ Dashboard ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ Checklist ทำให้ Dashboard เป็นจังหวะตรวจเช้าและปิดวันสำหรับตาราง ชั้น สมัคร invoice และ incident แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ข้ามการปิดวันทำให้พรุ่งนี้เริ่มด้วย invoice ค้าง ตารางชน หรือ feedback ผู้ปกครองยังไม่จบ หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nข้ามการปิดวันทำให้พรุ่งนี้เริ่มด้วย invoice ค้าง ตารางชน หรือ feedback ผู้ปกครองยังไม่จบ",
            "id": "## Checklist buka dan tutup hari\n\nDi layar Dashboard, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Checklist mengubah Dashboard menjadi ritme pagi dan tutup hari untuk jadwal, kelas, registrasi, invoice, dan insiden. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Melewati penutupan membuat besok dimulai dengan invoice pending, jadwal bentrok, atau feedback belum selesai. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nMelewati penutupan membuat besok dimulai dengan invoice pending, jadwal bentrok, atau feedback belum selesai.",
            "ms": "## Checklist buka dan tutup hari\n\nDalam skrin Dashboard, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Checklist menjadikan Dashboard ritma pagi dan tutup hari untuk jadual, kelas, pendaftaran, invoice dan insiden. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Melangkau penutupan membuat esok bermula dengan invoice pending, jadual bertindih atau feedback belum selesai. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nMelangkau penutupan membuat esok bermula dengan invoice pending, jadual bertindih atau feedback belum selesai."
          },
          "practicePath": "/admin?checklist=open-close",
          "practiceLabel": {
            "vi": "Mở checklist vận hành",
            "en": "Open operations checklist",
            "zh": "打开运营清单",
            "th": "เปิด checklist งานประจำ",
            "id": "Buka checklist operasi",
            "ms": "Buka checklist operasi"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Phạm vi chi nhánh: trong tình huống 1, lựa chọn an toàn nhất là gì?",
              "en": "Phạm vi chi nhánh: in situation 1, what is the safest choice?",
              "zh": "Phạm vi chi nhánh：情境 1 中最安全的选择是什么？",
              "th": "Phạm vi chi nhánh: ในสถานการณ์ 1 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Phạm vi chi nhánh: pada situasi 1, pilihan paling aman apa?",
              "ms": "Phạm vi chi nhánh: dalam situasi 1, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Giữ thao tác trong đúng chi nhánh đăng nhập",
                  "en": "Stay inside the signed-in branch",
                  "zh": "保持在当前登录分校内",
                  "th": "ทำงานในสาขาที่เข้าสู่ระบบเท่านั้น",
                  "id": "Tetap di cabang yang sedang login",
                  "ms": "Kekal dalam cawangan yang log masuk"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1 của Phạm vi chi nhánh: Giữ thao tác trong đúng chi nhánh đăng nhập là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 1 in Phạm vi chi nhánh: Stay inside the signed-in branch is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Phạm vi chi nhánh 情境 1：保持在当前登录分校内 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1 ของ Phạm vi chi nhánh: ทำงานในสาขาที่เข้าสู่ระบบเท่านั้น ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 1 pada Phạm vi chi nhánh: Tetap di cabang yang sedang login benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 1 dalam Phạm vi chi nhánh: Kekal dalam cawangan yang log masuk betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Phạm vi chi nhánh: trong tình huống 2, lựa chọn an toàn nhất là gì?",
              "en": "Phạm vi chi nhánh: in situation 2, what is the safest choice?",
              "zh": "Phạm vi chi nhánh：情境 2 中最安全的选择是什么？",
              "th": "Phạm vi chi nhánh: ในสถานการณ์ 2 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Phạm vi chi nhánh: pada situasi 2, pilihan paling aman apa?",
              "ms": "Phạm vi chi nhánh: dalam situasi 2, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gửi yêu cầu uỷ quyền cho CENTER/COMPLEX kèm lý do",
                  "en": "Ask CENTER/COMPLEX for delegation with a reason",
                  "zh": "带原因向 CENTER/COMPLEX 申请授权",
                  "th": "ขอ delegation จาก CENTER/COMPLEX พร้อมเหตุผล",
                  "id": "Minta delegasi ke CENTER/COMPLEX dengan alasan",
                  "ms": "Minta delegation daripada CENTER/COMPLEX bersama sebab"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2 của Phạm vi chi nhánh: Gửi yêu cầu uỷ quyền cho CENTER/COMPLEX kèm lý do là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 2 in Phạm vi chi nhánh: Ask CENTER/COMPLEX for delegation with a reason is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Phạm vi chi nhánh 情境 2：带原因向 CENTER/COMPLEX 申请授权 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2 ของ Phạm vi chi nhánh: ขอ delegation จาก CENTER/COMPLEX พร้อมเหตุผล ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 2 pada Phạm vi chi nhánh: Minta delegasi ke CENTER/COMPLEX dengan alasan benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 2 dalam Phạm vi chi nhánh: Minta delegation daripada CENTER/COMPLEX bersama sebab betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Phạm vi chi nhánh: trong tình huống 3, lựa chọn an toàn nhất là gì?",
              "en": "Phạm vi chi nhánh: in situation 3, what is the safest choice?",
              "zh": "Phạm vi chi nhánh：情境 3 中最安全的选择是什么？",
              "th": "Phạm vi chi nhánh: ในสถานการณ์ 3 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Phạm vi chi nhánh: pada situasi 3, pilihan paling aman apa?",
              "ms": "Phạm vi chi nhánh: dalam situasi 3, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng menu và nút đang hiển thị trong sidebar",
                  "en": "Use visible menus and buttons in the sidebar",
                  "zh": "使用侧边栏可见菜单和按钮",
                  "th": "ใช้เมนูและปุ่มที่เห็นใน sidebar",
                  "id": "Gunakan menu dan tombol yang terlihat",
                  "ms": "Gunakan menu dan butang yang kelihatan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3 của Phạm vi chi nhánh: Dùng menu và nút đang hiển thị trong sidebar là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 3 in Phạm vi chi nhánh: Use visible menus and buttons in the sidebar is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Phạm vi chi nhánh 情境 3：使用侧边栏可见菜单和按钮 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3 ของ Phạm vi chi nhánh: ใช้เมนูและปุ่มที่เห็นใน sidebar ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 3 pada Phạm vi chi nhánh: Gunakan menu dan tombol yang terlihat benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 3 dalam Phạm vi chi nhánh: Gunakan menu dan butang yang kelihatan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Phạm vi chi nhánh: trong tình huống 4, lựa chọn an toàn nhất là gì?",
              "en": "Phạm vi chi nhánh: in situation 4, what is the safest choice?",
              "zh": "Phạm vi chi nhánh：情境 4 中最安全的选择是什么？",
              "th": "Phạm vi chi nhánh: ในสถานการณ์ 4 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Phạm vi chi nhánh: pada situasi 4, pilihan paling aman apa?",
              "ms": "Phạm vi chi nhánh: dalam situasi 4, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đối chiếu trạng thái trước khi lưu hoặc xác nhận",
                  "en": "Reconcile status before saving or confirming",
                  "zh": "保存或确认前先对账状态",
                  "th": "เทียบสถานะก่อนบันทึกหรือยืนยัน",
                  "id": "Cocokkan status sebelum menyimpan atau konfirmasi",
                  "ms": "Padankan status sebelum menyimpan atau mengesahkan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4 của Phạm vi chi nhánh: Đối chiếu trạng thái trước khi lưu hoặc xác nhận là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 4 in Phạm vi chi nhánh: Reconcile status before saving or confirming is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Phạm vi chi nhánh 情境 4：保存或确认前先对账状态 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4 ของ Phạm vi chi nhánh: เทียบสถานะก่อนบันทึกหรือยืนยัน ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 4 pada Phạm vi chi nhánh: Cocokkan status sebelum menyimpan atau konfirmasi benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 4 dalam Phạm vi chi nhánh: Padankan status sebelum menyimpan atau mengesahkan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Phạm vi chi nhánh: trong tình huống 5, lựa chọn an toàn nhất là gì?",
              "en": "Phạm vi chi nhánh: in situation 5, what is the safest choice?",
              "zh": "Phạm vi chi nhánh：情境 5 中最安全的选择是什么？",
              "th": "Phạm vi chi nhánh: ในสถานการณ์ 5 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Phạm vi chi nhánh: pada situasi 5, pilihan paling aman apa?",
              "ms": "Phạm vi chi nhánh: dalam situasi 5, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gửi yêu cầu uỷ quyền cho CENTER/COMPLEX kèm lý do",
                  "en": "Ask CENTER/COMPLEX for delegation with a reason",
                  "zh": "带原因向 CENTER/COMPLEX 申请授权",
                  "th": "ขอ delegation จาก CENTER/COMPLEX พร้อมเหตุผล",
                  "id": "Minta delegasi ke CENTER/COMPLEX dengan alasan",
                  "ms": "Minta delegation daripada CENTER/COMPLEX bersama sebab"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5 của Phạm vi chi nhánh: Gửi yêu cầu uỷ quyền cho CENTER/COMPLEX kèm lý do là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 5 in Phạm vi chi nhánh: Ask CENTER/COMPLEX for delegation with a reason is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Phạm vi chi nhánh 情境 5：带原因向 CENTER/COMPLEX 申请授权 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5 ของ Phạm vi chi nhánh: ขอ delegation จาก CENTER/COMPLEX พร้อมเหตุผล ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 5 pada Phạm vi chi nhánh: Minta delegasi ke CENTER/COMPLEX dengan alasan benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 5 dalam Phạm vi chi nhánh: Minta delegation daripada CENTER/COMPLEX bersama sebab betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Phạm vi chi nhánh: trong tình huống 6, lựa chọn an toàn nhất là gì?",
              "en": "Phạm vi chi nhánh: in situation 6, what is the safest choice?",
              "zh": "Phạm vi chi nhánh：情境 6 中最安全的选择是什么？",
              "th": "Phạm vi chi nhánh: ในสถานการณ์ 6 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Phạm vi chi nhánh: pada situasi 6, pilihan paling aman apa?",
              "ms": "Phạm vi chi nhánh: dalam situasi 6, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng menu và nút đang hiển thị trong sidebar",
                  "en": "Use visible menus and buttons in the sidebar",
                  "zh": "使用侧边栏可见菜单和按钮",
                  "th": "ใช้เมนูและปุ่มที่เห็นใน sidebar",
                  "id": "Gunakan menu dan tombol yang terlihat",
                  "ms": "Gunakan menu dan butang yang kelihatan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6 của Phạm vi chi nhánh: Dùng menu và nút đang hiển thị trong sidebar là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 6 in Phạm vi chi nhánh: Use visible menus and buttons in the sidebar is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Phạm vi chi nhánh 情境 6：使用侧边栏可见菜单和按钮 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6 ของ Phạm vi chi nhánh: ใช้เมนูและปุ่มที่เห็นใน sidebar ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 6 pada Phạm vi chi nhánh: Gunakan menu dan tombol yang terlihat benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 6 dalam Phạm vi chi nhánh: Gunakan menu dan butang yang kelihatan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          }
        ]
      }
    },
    {
      "slug": "partner-program-course-class-setup",
      "title": {
        "vi": "Dựng sản phẩm học và mở lớp",
        "en": "Learning products and class opening",
        "zh": "学习产品与开班",
        "th": "ผลิตภัณฑ์การเรียนและเปิดชั้น",
        "id": "Produk belajar dan pembukaan kelas",
        "ms": "Produk pembelajaran dan pembukaan kelas"
      },
      "lessons": [
        {
          "slug": "partner-build-program-structure",
          "title": {
            "vi": "Dựng Chương trình đúng cấu trúc",
            "en": "Build program structure",
            "zh": "构建课程项目结构",
            "th": "สร้างโครงสร้าง Programs",
            "id": "Membangun struktur Programs",
            "ms": "Membina struktur Programs"
          },
          "content": {
            "vi": "## Dựng Chương trình đúng cấu trúc\nChương trình là khung học tập của chi nhánh: cấp độ, nhóm tuổi, mục tiêu, thứ tự học và cách phụ huynh hiểu lộ trình. Khi tạo chương trình, quản lý chi nhánh cần dùng ngôn ngữ nhất quán với chủ chuỗi để học viên chuyển lớp hoặc học bù không bị lệch tên gọi.\nNếu mỗi chi nhánh đặt Program theo thói quen riêng, Khoá học và Lớp học phía sau sẽ rời rạc. Hãy mô tả mục tiêu, đầu ra và điều kiện tham gia rõ ràng; tránh nhồi lịch, học phí hoặc tên giáo viên vào Program vì các dữ liệu đó thuộc lớp sau.\n### Quy trình thao tác\n- Mở Chương trình.\n- Kiểm tra program hiện có trước khi tạo mới.\n- Nhập tên, nhóm tuổi, mục tiêu và trạng thái.\n- Lưu rồi dùng Course để triển khai nội dung cụ thể.\n### Cạm bẫy thường gặp\nĐừng tạo Program mới chỉ để sửa một lỗi nhỏ trong mô tả. Việc nhân bản lung tung làm báo cáo enrollment bị chia nhỏ và phụ huynh khó so sánh lộ trình.\nProgram là xương sống học thuật của chi nhánh, không phải nơi ghi chú tạm cho ca tư vấn.",
            "en": "## Build program structure\n\nOn the Programs screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Build program structure in the Programs workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Build program structure can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Build program structure can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 构建课程项目结构\n\n在 Programs 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Programs 流程中的「构建课程项目结构」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。构建课程项目结构 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n构建课程项目结构 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## สร้างโครงสร้าง Programs\n\nในหน้าจอ Programs ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น สร้างโครงสร้าง Programs ใน workflow Programs และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน สร้างโครงสร้าง Programs อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน สร้างโครงสร้าง Programs อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Membangun struktur Programs\n\nDi layar Programs, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Membangun struktur Programs di alur Programs dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Membangun struktur Programs dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Membangun struktur Programs dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Membina struktur Programs\n\nDalam skrin Programs, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Membina struktur Programs dalam aliran Programs dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Membina struktur Programs boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Membina struktur Programs boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/programs?step=structure",
          "practiceLabel": {
            "vi": "Mở Chương trình",
            "en": "Open Programs",
            "zh": "打开 Programs",
            "th": "เปิด Programs",
            "id": "Buka Programs",
            "ms": "Buka Programs"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-create-and-publish-course",
          "title": {
            "vi": "Tạo và xuất bản Khoá học",
            "en": "Create and publish courses",
            "zh": "创建并发布 Courses",
            "th": "สร้างและเผยแพร่ Courses",
            "id": "Membuat dan publish Courses",
            "ms": "Mencipta dan publish Courses"
          },
          "content": {
            "vi": "## Tạo và xuất bản Khoá học\nCourse là sản phẩm học cụ thể nằm dưới Program. quản lý chi nhánh cần kiểm tên, mô tả, thời lượng, giá trị đầu ra, trạng thái publish và mối liên hệ với lớp dự kiến mở. Course chưa publish không nên được dùng để tư vấn như sản phẩm chính thức.\nKhi cập nhật Course, hãy nghĩ tới các lớp và đăng ký đang phụ thuộc vào nó. Sửa tên hoặc mô tả sau khi đã tuyển sinh cần có thông báo nội bộ để lễ tân, sales và giáo viên không dùng hai phiên bản lời hứa khác nhau.\n### Quy trình thao tác\n- Mở Khoá học.\n- Chọn Program đúng.\n- Hoàn thiện mô tả, thời lượng và trạng thái.\n- Publish khi nội dung đã sẵn sàng cho tư vấn và mở lớp.\n### Cạm bẫy thường gặp\nĐừng publish chỉ để xem thử ngoài hệ thống. Course publish là tín hiệu vận hành thật; nếu còn nháp, giữ draft và nhờ chủ chuỗi/học vụ review trước.\nMột Course tốt giúp lớp dễ bán hơn, nhưng quan trọng hơn là giúp giáo viên dạy đúng cam kết.",
            "en": "## Create and publish courses\n\nOn the Courses screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Create and publish courses in the Courses workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Create and publish courses can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Create and publish courses can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 创建并发布 Courses\n\n在 Courses 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Courses 流程中的「创建并发布 Courses」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。创建并发布 Courses 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n创建并发布 Courses 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## สร้างและเผยแพร่ Courses\n\nในหน้าจอ Courses ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น สร้างและเผยแพร่ Courses ใน workflow Courses และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน สร้างและเผยแพร่ Courses อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน สร้างและเผยแพร่ Courses อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Membuat dan publish Courses\n\nDi layar Courses, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Membuat dan publish Courses di alur Courses dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Membuat dan publish Courses dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Membuat dan publish Courses dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Mencipta dan publish Courses\n\nDalam skrin Courses, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Mencipta dan publish Courses dalam aliran Courses dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Mencipta dan publish Courses boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Mencipta dan publish Courses boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/courses?step=publish",
          "practiceLabel": {
            "vi": "Mở Khoá học",
            "en": "Open Courses",
            "zh": "打开 Courses",
            "th": "เปิด Courses",
            "id": "Buka Courses",
            "ms": "Buka Courses"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-open-class-and-assign-teacher",
          "title": {
            "vi": "Mở lớp và phân công giáo viên từ pool chủ chuỗi",
            "en": "Open classes and assign root-pool teachers",
            "zh": "开班并分配 root 教师池",
            "th": "เปิดชั้นและมอบหมายครูจาก pool root",
            "id": "Membuka kelas dan assign guru pool root",
            "ms": "Membuka kelas dan assign guru pool root"
          },
          "content": {
            "vi": "## Mở lớp và phân công giáo viên từ nhóm dùng chung chủ chuỗi\nquản lý chi nhánh mở lớp trong chi nhánh của mình và phân công giáo viên đã thuộc nhóm dùng chung của chủ chuỗi qua Phân công giáo viên. Chi nhánh không tạo giáo viên mới trong nhóm dùng chung, không xoá giáo viên khỏi chuỗi và không dùng hồ sơ ngoài MoovPark để thay thế assignment.\nTrước khi mở lớp, hãy kiểm Course, sức chứa, độ tuổi, lịch dự kiến và teacher khả dụng. Nếu giáo viên phù hợp chưa có trong nhóm dùng chung, chi nhánh gửi yêu cầu cho chủ trung tâm/chủ tổ hợp xử lý hồ sơ giáo viên trước, sau đó mới assign vào chi nhánh.\n### Quy trình thao tác\n- Mở Phân công giáo viên để kiểm giáo viên đã được chủ chuỗi quản lý.\n- Assign giáo viên vào chi nhánh nếu được phép.\n- Mở Lớp học và chọn Course đúng.\n- Gắn giáo viên, sức chứa và trạng thái lớp trước khi tuyển sinh.\n### Cạm bẫy thường gặp\nCạm bẫy là nhập tên giáo viên vào ghi chú lớp thay vì dùng Phân công giáo viên. Ghi chú không tạo quyền ứng dụng giáo viên, không hiện lịch dạy và không có kiểm tra lại trail.\nTeacher assignment đúng là điều kiện để lịch, điểm danh, báo cáo và payroll phía sau khớp nhau.",
            "en": "## Open classes and assign root-pool teachers\n\nOn the Classes screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Open classes and assign root-pool teachers in the Classes workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Open classes and assign root-pool teachers can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Open classes and assign root-pool teachers can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 开班并分配 root 教师池\n\n在 Classes 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Classes 流程中的「开班并分配 root 教师池」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。开班并分配 root 教师池 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n开班并分配 root 教师池 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## เปิดชั้นและมอบหมายครูจาก pool root\n\nในหน้าจอ Classes ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น เปิดชั้นและมอบหมายครูจาก pool root ใน workflow Classes และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน เปิดชั้นและมอบหมายครูจาก pool root อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน เปิดชั้นและมอบหมายครูจาก pool root อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Membuka kelas dan assign guru pool root\n\nDi layar Classes, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Membuka kelas dan assign guru pool root di alur Classes dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Membuka kelas dan assign guru pool root dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Membuka kelas dan assign guru pool root dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Membuka kelas dan assign guru pool root\n\nDalam skrin Classes, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Membuka kelas dan assign guru pool root dalam aliran Classes dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Membuka kelas dan assign guru pool root boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Membuka kelas dan assign guru pool root boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/classes?step=assign-teacher",
          "practiceLabel": {
            "vi": "Mở Phân công giáo viên",
            "en": "Open Teacher Assignments",
            "zh": "打开 Teacher Assignments",
            "th": "เปิด Teacher Assignments",
            "id": "Buka Teacher Assignments",
            "ms": "Buka Teacher Assignments"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-build-conflict-free-schedule",
          "title": {
            "vi": "Xếp Lịch học tránh trùng",
            "en": "Build conflict-free schedules",
            "zh": "安排无冲突课表",
            "th": "จัด Schedules ไม่ให้ชน",
            "id": "Menyusun jadwal tanpa bentrok",
            "ms": "Menyusun jadual tanpa konflik"
          },
          "content": {
            "vi": "## Xếp Lịch học tránh trùng\nLịch học biến lớp thành các buổi học cụ thể. quản lý chi nhánh cần soát ngày, giờ, phòng, giáo viên, trạng thái nghỉ bù và giới hạn sức chứa trước khi lưu. Một lịch trùng không chỉ làm giáo viên khó xử mà còn kéo theo điểm danh, thông báo và doanh thu sai kỳ.\nKhi đổi lịch, hãy kiểm các đăng ký đang active và thông báo liên quan. Nếu đổi vì sự kiện, ngày lễ hoặc giáo viên nghỉ, ghi lý do rõ ràng trong hệ thống để người xem sau hiểu vì sao buổi học thay đổi.\n### Quy trình thao tác\n- Mở Lịch học.\n- Lọc theo lớp hoặc giáo viên.\n- Kiểm xung đột phòng, giờ và teacher.\n- Lưu lịch chính thức rồi thông báo người liên quan theo quyền được cấp.\n### Cạm bẫy thường gặp\nĐừng xếp lịch dựa trên file cá nhân của quản lý. File ngoài có thể giúp nháp, nhưng lịch chính thức phải nằm trong Lịch học để ứng dụng giáo viên và phụ huynh nhận đúng dữ liệu.\nLịch sạch là nền móng cho Điểm danh sạch; sửa lịch muộn luôn đắt hơn kiểm trước khi publish.",
            "en": "## Build conflict-free schedules\n\nOn the Schedules screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Build conflict-free schedules in the Schedules workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Build conflict-free schedules can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Build conflict-free schedules can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 安排无冲突课表\n\n在 Schedules 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Schedules 流程中的「安排无冲突课表」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。安排无冲突课表 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n安排无冲突课表 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## จัด Schedules ไม่ให้ชน\n\nในหน้าจอ Schedules ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น จัด Schedules ไม่ให้ชน ใน workflow Schedules และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน จัด Schedules ไม่ให้ชน อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน จัด Schedules ไม่ให้ชน อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Menyusun jadwal tanpa bentrok\n\nDi layar Schedules, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Menyusun jadwal tanpa bentrok di alur Schedules dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Menyusun jadwal tanpa bentrok dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Menyusun jadwal tanpa bentrok dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Menyusun jadual tanpa konflik\n\nDalam skrin Schedules, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Menyusun jadual tanpa konflik dalam aliran Schedules dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Menyusun jadual tanpa konflik boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Menyusun jadual tanpa konflik boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/schedules?check=conflicts",
          "practiceLabel": {
            "vi": "Mở Lịch học",
            "en": "Open Schedules",
            "zh": "打开 Schedules",
            "th": "เปิด Schedules",
            "id": "Buka Schedules",
            "ms": "Buka Schedules"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Dựng lớp học: trong tình huống 1, lựa chọn an toàn nhất là gì?",
              "en": "Dựng lớp học: in situation 1, what is the safest choice?",
              "zh": "Dựng lớp học：情境 1 中最安全的选择是什么？",
              "th": "Dựng lớp học: ในสถานการณ์ 1 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dựng lớp học: pada situasi 1, pilihan paling aman apa?",
              "ms": "Dựng lớp học: dalam situasi 1, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tạo Program trước rồi gắn Course đúng cấu trúc",
                  "en": "Create Program first, then attach Course correctly",
                  "zh": "先创建 Program，再正确关联 Course",
                  "th": "สร้าง Program ก่อนแล้วผูก Course ให้ถูก",
                  "id": "Buat Program dulu lalu hubungkan Course benar",
                  "ms": "Cipta Program dahulu kemudian pautkan Course betul"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1 của Dựng lớp học: Tạo Program trước rồi gắn Course đúng cấu trúc là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 1 in Dựng lớp học: Create Program first, then attach Course correctly is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dựng lớp học 情境 1：先创建 Program，再正确关联 Course 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1 ของ Dựng lớp học: สร้าง Program ก่อนแล้วผูก Course ให้ถูก ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 1 pada Dựng lớp học: Buat Program dulu lalu hubungkan Course benar benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 1 dalam Dựng lớp học: Cipta Program dahulu kemudian pautkan Course betul betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dựng lớp học: trong tình huống 2, lựa chọn an toàn nhất là gì?",
              "en": "Dựng lớp học: in situation 2, what is the safest choice?",
              "zh": "Dựng lớp học：情境 2 中最安全的选择是什么？",
              "th": "Dựng lớp học: ในสถานการณ์ 2 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dựng lớp học: pada situasi 2, pilihan paling aman apa?",
              "ms": "Dựng lớp học: dalam situasi 2, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ publish Course khi nội dung đã sẵn sàng tư vấn",
                  "en": "Publish Course only when ready for advising",
                  "zh": "Course 准备好咨询后才 publish",
                  "th": "publish Course เมื่อพร้อมให้คำปรึกษาเท่านั้น",
                  "id": "Publish Course hanya saat siap untuk konsultasi",
                  "ms": "Publish Course hanya apabila sedia untuk konsultasi"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2 của Dựng lớp học: Chỉ publish Course khi nội dung đã sẵn sàng tư vấn là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 2 in Dựng lớp học: Publish Course only when ready for advising is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dựng lớp học 情境 2：Course 准备好咨询后才 publish 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2 ของ Dựng lớp học: publish Course เมื่อพร้อมให้คำปรึกษาเท่านั้น ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 2 pada Dựng lớp học: Publish Course hanya saat siap untuk konsultasi benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 2 dalam Dựng lớp học: Publish Course hanya apabila sedia untuk konsultasi betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dựng lớp học: trong tình huống 3, lựa chọn an toàn nhất là gì?",
              "en": "Dựng lớp học: in situation 3, what is the safest choice?",
              "zh": "Dựng lớp học：情境 3 中最安全的选择是什么？",
              "th": "Dựng lớp học: ในสถานการณ์ 3 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dựng lớp học: pada situasi 3, pilihan paling aman apa?",
              "ms": "Dựng lớp học: dalam situasi 3, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Assign giáo viên đã thuộc pool root",
                  "en": "Assign teachers already in the root pool",
                  "zh": "分配已在 root 池中的教师",
                  "th": "assign ครูที่อยู่ใน pool root แล้ว",
                  "id": "Assign guru yang sudah ada di pool root",
                  "ms": "Assign guru yang sudah ada dalam pool root"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tạo giáo viên mới trong branch",
                  "en": "Create a new teacher in the branch",
                  "zh": "在分校新建教师",
                  "th": "สร้างครูใหม่ใน branch",
                  "id": "Membuat guru baru di branch",
                  "ms": "Mencipta guru baharu dalam branch"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3 của Dựng lớp học: Assign giáo viên đã thuộc pool root là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 3 in Dựng lớp học: Assign teachers already in the root pool is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dựng lớp học 情境 3：分配已在 root 池中的教师 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3 ของ Dựng lớp học: assign ครูที่อยู่ใน pool root แล้ว ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 3 pada Dựng lớp học: Assign guru yang sudah ada di pool root benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 3 dalam Dựng lớp học: Assign guru yang sudah ada dalam pool root betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dựng lớp học: trong tình huống 4, lựa chọn an toàn nhất là gì?",
              "en": "Dựng lớp học: in situation 4, what is the safest choice?",
              "zh": "Dựng lớp học：情境 4 中最安全的选择是什么？",
              "th": "Dựng lớp học: ในสถานการณ์ 4 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dựng lớp học: pada situasi 4, pilihan paling aman apa?",
              "ms": "Dựng lớp học: dalam situasi 4, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Kiểm xung đột giáo viên, phòng và thời gian",
                  "en": "Check teacher, room, and time conflicts",
                  "zh": "检查教师、教室和时间冲突",
                  "th": "ตรวจครู ห้อง และเวลาไม่ให้ชน",
                  "id": "Cek bentrok guru, ruangan, dan waktu",
                  "ms": "Semak konflik guru, bilik dan masa"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4 của Dựng lớp học: Kiểm xung đột giáo viên, phòng và thời gian là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 4 in Dựng lớp học: Check teacher, room, and time conflicts is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dựng lớp học 情境 4：检查教师、教室和时间冲突 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4 ของ Dựng lớp học: ตรวจครู ห้อง และเวลาไม่ให้ชน ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 4 pada Dựng lớp học: Cek bentrok guru, ruangan, dan waktu benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 4 dalam Dựng lớp học: Semak konflik guru, bilik dan masa betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dựng lớp học: trong tình huống 5, lựa chọn an toàn nhất là gì?",
              "en": "Dựng lớp học: in situation 5, what is the safest choice?",
              "zh": "Dựng lớp học：情境 5 中最安全的选择是什么？",
              "th": "Dựng lớp học: ในสถานการณ์ 5 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dựng lớp học: pada situasi 5, pilihan paling aman apa?",
              "ms": "Dựng lớp học: dalam situasi 5, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đối chiếu trạng thái trước khi lưu hoặc xác nhận",
                  "en": "Reconcile status before saving or confirming",
                  "zh": "保存或确认前先对账状态",
                  "th": "เทียบสถานะก่อนบันทึกหรือยืนยัน",
                  "id": "Cocokkan status sebelum menyimpan atau konfirmasi",
                  "ms": "Padankan status sebelum menyimpan atau mengesahkan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5 của Dựng lớp học: Đối chiếu trạng thái trước khi lưu hoặc xác nhận là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 5 in Dựng lớp học: Reconcile status before saving or confirming is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dựng lớp học 情境 5：保存或确认前先对账状态 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5 ของ Dựng lớp học: เทียบสถานะก่อนบันทึกหรือยืนยัน ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 5 pada Dựng lớp học: Cocokkan status sebelum menyimpan atau konfirmasi benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 5 dalam Dựng lớp học: Padankan status sebelum menyimpan atau mengesahkan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dựng lớp học: trong tình huống 6, lựa chọn an toàn nhất là gì?",
              "en": "Dựng lớp học: in situation 6, what is the safest choice?",
              "zh": "Dựng lớp học：情境 6 中最安全的选择是什么？",
              "th": "Dựng lớp học: ในสถานการณ์ 6 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dựng lớp học: pada situasi 6, pilihan paling aman apa?",
              "ms": "Dựng lớp học: dalam situasi 6, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng menu và nút đang hiển thị trong sidebar",
                  "en": "Use visible menus and buttons in the sidebar",
                  "zh": "使用侧边栏可见菜单和按钮",
                  "th": "ใช้เมนูและปุ่มที่เห็นใน sidebar",
                  "id": "Gunakan menu dan tombol yang terlihat",
                  "ms": "Gunakan menu dan butang yang kelihatan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6 của Dựng lớp học: Dùng menu và nút đang hiển thị trong sidebar là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 6 in Dựng lớp học: Use visible menus and buttons in the sidebar is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dựng lớp học 情境 6：使用侧边栏可见菜单和按钮 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6 ของ Dựng lớp học: ใช้เมนูและปุ่มที่เห็นใน sidebar ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 6 pada Dựng lớp học: Gunakan menu dan tombol yang terlihat benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 6 dalam Dựng lớp học: Gunakan menu dan butang yang kelihatan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          }
        ]
      }
    },
    {
      "slug": "partner-registration-student-attendance",
      "title": {
        "vi": "Đăng ký, học viên và vận hành buổi học",
        "en": "Registrations, students, and sessions",
        "zh": "报名、学员与课次运营",
        "th": "สมัคร นักเรียน และ session",
        "id": "Registrasi, siswa, dan sesi",
        "ms": "Pendaftaran, pelajar dan sesi"
      },
      "lessons": [
        {
          "slug": "partner-process-registration",
          "title": {
            "vi": "Xử lý Đăng ký",
            "en": "Process registrations",
            "zh": "处理 Registrations",
            "th": "จัดการ Registrations",
            "id": "Memproses Registrations",
            "ms": "Memproses Registrations"
          },
          "content": {
            "vi": "## Xử lý Đăng ký\nMan hinh Đăng ký là nơi chi nhánh chuyển nhu cầu học thành hồ sơ ghi danh có trạng thái. quản lý chi nhánh cần kiểm lớp, học viên, gói học, số tiền, ghi chú tư vấn và bằng chứng thanh toán trước khi xác nhận. Một registration chưa rõ tiền hoặc lớp không nên được đẩy sang active chỉ để kịp chỉ tiêu.\nKhi phụ huynh thay đổi lớp hoặc lịch học, cập nhật trong registration theo trạng thái hiện tại thay vì tạo hồ sơ song song. Điều này giữ doanh thu, invoice và danh sách lớp cùng nói một câu chuyện.\n### Quy trình thao tác\n- Mở Đăng ký và lọc đang chờ.\n- Kiểm student, class, course và số tiền.\n- Đối chiếu invoice hoặc payment note.\n- Xác nhận, từ chối hoặc yêu cầu bổ sung thông tin theo trạng thái thật.\n### Cạm bẫy thường gặp\nĐừng dùng registration như sổ nháp tư vấn. Lead chưa đủ thông tin nên nằm ở luồng tư vấn/sales; registration là cam kết vận hành cần kiểm soát.\nRegistration đúng giúp chi nhánh không phải tranh luận sau này về ai đã hứa gì với phụ huynh.",
            "en": "## Process registrations\n\nOn the Registrations screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Process registrations in the Registrations workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Process registrations can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Process registrations can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 处理 Registrations\n\n在 Registrations 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Registrations 流程中的「处理 Registrations」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。处理 Registrations 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n处理 Registrations 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## จัดการ Registrations\n\nในหน้าจอ Registrations ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น จัดการ Registrations ใน workflow Registrations และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน จัดการ Registrations อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน จัดการ Registrations อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Memproses Registrations\n\nDi layar Registrations, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Memproses Registrations di alur Registrations dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Memproses Registrations dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Memproses Registrations dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Memproses Registrations\n\nDalam skrin Registrations, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Memproses Registrations dalam aliran Registrations dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Memproses Registrations boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Memproses Registrations boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/registrations?status=pending",
          "practiceLabel": {
            "vi": "Mở Đăng ký",
            "en": "Open Registrations",
            "zh": "打开 Registrations",
            "th": "เปิด Registrations",
            "id": "Buka Registrations",
            "ms": "Buka Registrations"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-manage-students-when-delegated",
          "title": {
            "vi": "Quản lý Học viên khi có quyền quản lý học viên",
            "en": "Manage Students with MANAGE_STUDENTS",
            "zh": "拥有 MANAGE_STUDENTS 时管理 Students",
            "th": "จัดการ Students เมื่อมี MANAGE_STUDENTS",
            "id": "Mengelola Students dengan MANAGE_STUDENTS",
            "ms": "Mengurus Students dengan MANAGE_STUDENTS"
          },
          "content": {
            "vi": "## Quản lý Học viên khi có quyền quản lý học viên\nĐiều kiện quyền: cần `quyền quản lý học viên`. Nếu menu Học viên không hiện, quản lý chi nhánh phải nhờ chủ trung tâm/chủ tổ hợp cập nhật hồ sơ học viên hoặc cấp quyền; không nhập đường dẫn trực tiếp và không mượn tài khoản Nhân sự/chủ chuỗi. Khi có quyền, chi nhánh chỉ xử lý học viên thuộc phạm vi chi nhánh hoặc đang học lớp của chi nhánh.\nHồ sơ học viên chứa dữ liệu trẻ em và phụ huynh, nên mọi chỉnh sửa cần rõ lý do: số điện thoại, ngày sinh, lớp đang học, trạng thái bảo lưu hoặc thông tin liên hệ. Nếu một học viên thuộc chủ chuỗi nhóm dùng chung nhưng chỉ học tạm ở chi nhánh, hãy cẩn thận trước khi sửa thông tin nền.\n### Quy trình thao tác\n- Kiểm tra menu Học viên có hiển thị.\n- Tìm học viên bằng tên, số điện thoại hoặc lớp.\n- Sửa đúng trường cần thiết và ghi chú nếu là thay đổi nhạy cảm.\n- Nếu không chắc ownership, chuyển chủ chuỗi xác minh trước.\n### Cạm bẫy thường gặp\nĐừng tạo trùng học viên để né việc thiếu quyền. Hồ sơ trùng làm invoice, Điểm danh, chứng chỉ và báo cáo học tập sai người.\nQuyền Học viên mở thao tác, nhưng không xoá nghĩa vụ bảo vệ dữ liệu trẻ em.",
            "en": "## Manage Students with MANAGE_STUDENTS\n\nOn the Students screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Manage Students with MANAGE_STUDENTS in the Students workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Manage Students with MANAGE_STUDENTS can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Manage Students with MANAGE_STUDENTS can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 拥有 MANAGE_STUDENTS 时管理 Students\n\n在 Students 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Students 流程中的「拥有 MANAGE_STUDENTS 时管理 Students」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。拥有 MANAGE_STUDENTS 时管理 Students 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n拥有 MANAGE_STUDENTS 时管理 Students 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## จัดการ Students เมื่อมี MANAGE_STUDENTS\n\nในหน้าจอ Students ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น จัดการ Students เมื่อมี MANAGE_STUDENTS ใน workflow Students และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน จัดการ Students เมื่อมี MANAGE_STUDENTS อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน จัดการ Students เมื่อมี MANAGE_STUDENTS อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Mengelola Students dengan MANAGE_STUDENTS\n\nDi layar Students, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Mengelola Students dengan MANAGE_STUDENTS di alur Students dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Mengelola Students dengan MANAGE_STUDENTS dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Mengelola Students dengan MANAGE_STUDENTS dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Mengurus Students dengan MANAGE_STUDENTS\n\nDalam skrin Students, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Mengurus Students dengan MANAGE_STUDENTS dalam aliran Students dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Mengurus Students dengan MANAGE_STUDENTS boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Mengurus Students dengan MANAGE_STUDENTS boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/students?capability=MANAGE_STUDENTS",
          "practiceLabel": {
            "vi": "Mở Học viên",
            "en": "Open Students",
            "zh": "打开 Students",
            "th": "เปิด Students",
            "id": "Buka Students",
            "ms": "Buka Students"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-record-and-correct-attendance",
          "title": {
            "vi": "Ghi và sửa Điểm danh có dấu vết",
            "en": "Record and correct auditable attendance",
            "zh": "记录并修正可审计考勤",
            "th": "บันทึกและแก้ Attendance มีหลักฐาน",
            "id": "Mencatat dan koreksi Attendance beraudit",
            "ms": "Merekod dan membetulkan Attendance beraudit"
          },
          "content": {
            "vi": "## Ghi và sửa Điểm danh có dấu vết\nĐiểm danh mở mặc định cho quản lý chi nhánh vì đây là dữ liệu vận hành lớp của chi nhánh. Quản lý chi nhánh dùng màn này để kiểm giáo viên đã điểm danh, xử lý vắng mặt, ghi lý do sửa và theo dõi lớp có dấu hiệu rơi rụng.\nKhi sửa điểm danh, đừng thay đổi im lặng. Hãy đối chiếu lịch, giáo viên, bằng chứng check-in hoặc thông tin phụ huynh, sau đó ghi lý do đủ rõ để chủ chuỗi hoặc học vụ đọc lại hiểu. Điểm danh là đầu vào cho báo cáo học tập và đôi khi ảnh hưởng payroll.\n### Quy trình thao tác\n- Mở Điểm danh và lọc theo lớp/ngày.\n- Kiểm buổi học, teacher và danh sách học viên.\n- Sửa trạng thái từng học viên khi có căn cứ.\n- Ghi lý do và kiểm lại báo cáo lớp sau khi lưu.\n### Cạm bẫy thường gặp\nCạm bẫy là sửa hàng loạt vì một phụ huynh phàn nàn mà chưa kiểm buổi học. Một lỗi nhỏ trong ngày giờ có thể biến thành sai lịch sử chuyên cần của cả lớp.\nĐiểm danh sạch là bằng chứng vận hành, không chỉ là danh sách có mặt vắng mặt.",
            "en": "## Record and correct auditable attendance\n\nOn the Attendance screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Record and correct auditable attendance in the Attendance workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Record and correct auditable attendance can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Record and correct auditable attendance can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 记录并修正可审计考勤\n\n在 Attendance 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Attendance 流程中的「记录并修正可审计考勤」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。记录并修正可审计考勤 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n记录并修正可审计考勤 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## บันทึกและแก้ Attendance มีหลักฐาน\n\nในหน้าจอ Attendance ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น บันทึกและแก้ Attendance มีหลักฐาน ใน workflow Attendance และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน บันทึกและแก้ Attendance มีหลักฐาน อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน บันทึกและแก้ Attendance มีหลักฐาน อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Mencatat dan koreksi Attendance beraudit\n\nDi layar Attendance, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Mencatat dan koreksi Attendance beraudit di alur Attendance dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Mencatat dan koreksi Attendance beraudit dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Mencatat dan koreksi Attendance beraudit dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Merekod dan membetulkan Attendance beraudit\n\nDalam skrin Attendance, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Merekod dan membetulkan Attendance beraudit dalam aliran Attendance dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Merekod dan membetulkan Attendance beraudit boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Merekod dan membetulkan Attendance beraudit boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/attendance?mode=correction",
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
          "slug": "partner-run-events",
          "title": {
            "vi": "Tạo Sự kiện và kiểm soát người tham dự",
            "en": "Run Events and control attendees",
            "zh": "运营 Events 并控制参与者",
            "th": "จัด Events และควบคุมผู้เข้าร่วม",
            "id": "Menjalankan Events dan mengontrol peserta",
            "ms": "Menjalankan Events dan mengawal peserta"
          },
          "content": {
            "vi": "## Tạo Sự kiện và kiểm soát người tham dự\nSự kiện có thể hiển thị tùy cây đơn vị vận hành và gói, nhưng với quản lý chi nhánh được phép thấy menu thì mọi dữ liệu vẫn phải nằm trong chi nhánh. Sự kiện cần có tên, thời gian, sức chứa, đối tượng, trạng thái publish và cách xử lý đăng ký tham dự.\nTrước ngày diễn ra, chi nhánh kiểm danh sách người tham dự, lớp liên quan, nhân sự trực và thông điệp gửi phụ huynh. Nếu sự kiện dùng check-in hoặc MoovPass, chỉ thực hiện phần được uỷ quyền; thiếu quyền quản lý MoovPass thì chuyển người có quyền xử lý quét.\n### Quy trình thao tác\n- Mở Sự kiện.\n- Tạo hoặc cập nhật sự kiện thuộc chi nhánh.\n- Kiểm capacity, thời gian và danh sách đăng ký.\n- Sau sự kiện, đối chiếu người tham dự với ghi chú vận hành.\n### Cạm bẫy thường gặp\nĐừng dùng Sự kiện để broadcast thông báo ngoài phạm vi. Event là hoạt động có ngữ cảnh; gửi nhầm toàn chuỗi hoặc nhầm chi nhánh sẽ tạo trải nghiệm rất khó thu hồi.\nMột sự kiện tốt kết thúc bằng dữ liệu tham dự rõ ràng, không chỉ bằng ảnh đẹp trên nhóm chat.",
            "en": "## Run Events and control attendees\n\nOn the Events screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Run Events and control attendees in the Events workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Run Events and control attendees can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Run Events and control attendees can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 运营 Events 并控制参与者\n\n在 Events 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Events 流程中的「运营 Events 并控制参与者」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。运营 Events 并控制参与者 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n运营 Events 并控制参与者 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## จัด Events และควบคุมผู้เข้าร่วม\n\nในหน้าจอ Events ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น จัด Events และควบคุมผู้เข้าร่วม ใน workflow Events และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน จัด Events และควบคุมผู้เข้าร่วม อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน จัด Events และควบคุมผู้เข้าร่วม อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Menjalankan Events dan mengontrol peserta\n\nDi layar Events, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Menjalankan Events dan mengontrol peserta di alur Events dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Menjalankan Events dan mengontrol peserta dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Menjalankan Events dan mengontrol peserta dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Menjalankan Events dan mengawal peserta\n\nDalam skrin Events, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Menjalankan Events dan mengawal peserta dalam aliran Events dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Menjalankan Events dan mengawal peserta boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Menjalankan Events dan mengawal peserta boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/events?mode=participants",
          "practiceLabel": {
            "vi": "Mở Sự kiện",
            "en": "Open Events",
            "zh": "打开 Events",
            "th": "เปิด Events",
            "id": "Buka Events",
            "ms": "Buka Events"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Đăng ký và buổi học: trong tình huống 1, lựa chọn an toàn nhất là gì?",
              "en": "Đăng ký và buổi học: in situation 1, what is the safest choice?",
              "zh": "Đăng ký và buổi học：情境 1 中最安全的选择是什么？",
              "th": "Đăng ký và buổi học: ในสถานการณ์ 1 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Đăng ký và buổi học: pada situasi 1, pilihan paling aman apa?",
              "ms": "Đăng ký và buổi học: dalam situasi 1, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Xác nhận registration sau khi khớp lớp, tiền và học viên",
                  "en": "Confirm registration after class, money, and student match",
                  "zh": "班级、金额和学员匹配后确认报名",
                  "th": "ยืนยัน registration หลังชั้น เงิน และนักเรียนตรงกัน",
                  "id": "Konfirmasi registration setelah kelas, uang, dan siswa cocok",
                  "ms": "Sahkan registration selepas kelas, wang dan pelajar padan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1 của Đăng ký và buổi học: Xác nhận registration sau khi khớp lớp, tiền và học viên là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 1 in Đăng ký và buổi học: Confirm registration after class, money, and student match is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Đăng ký và buổi học 情境 1：班级、金额和学员匹配后确认报名 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1 ของ Đăng ký và buổi học: ยืนยัน registration หลังชั้น เงิน และนักเรียนตรงกัน ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 1 pada Đăng ký và buổi học: Konfirmasi registration setelah kelas, uang, dan siswa cocok benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 1 dalam Đăng ký và buổi học: Sahkan registration selepas kelas, wang dan pelajar padan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Đăng ký và buổi học: trong tình huống 2, lựa chọn an toàn nhất là gì?",
              "en": "Đăng ký và buổi học: in situation 2, what is the safest choice?",
              "zh": "Đăng ký và buổi học：情境 2 中最安全的选择是什么？",
              "th": "Đăng ký và buổi học: ในสถานการณ์ 2 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Đăng ký và buổi học: pada situasi 2, pilihan paling aman apa?",
              "ms": "Đăng ký và buổi học: dalam situasi 2, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Với Students bị ẩn, xin MANAGE_STUDENTS hoặc nhờ root xử lý",
                  "en": "If Students is hidden, ask for MANAGE_STUDENTS or root help",
                  "zh": "Students 隐藏时申请 MANAGE_STUDENTS 或请 root 处理",
                  "th": "ถ้า Students ถูกซ่อน ให้ขอ MANAGE_STUDENTS หรือให้ root ช่วย",
                  "id": "Jika Students tersembunyi, minta MANAGE_STUDENTS atau bantuan root",
                  "ms": "Jika Students tersembunyi, minta MANAGE_STUDENTS atau bantuan root"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2 của Đăng ký và buổi học: Với Students bị ẩn, xin MANAGE_STUDENTS hoặc nhờ root xử lý là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 2 in Đăng ký và buổi học: If Students is hidden, ask for MANAGE_STUDENTS or root help is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Đăng ký và buổi học 情境 2：Students 隐藏时申请 MANAGE_STUDENTS 或请 root 处理 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2 ของ Đăng ký và buổi học: ถ้า Students ถูกซ่อน ให้ขอ MANAGE_STUDENTS หรือให้ root ช่วย ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 2 pada Đăng ký và buổi học: Jika Students tersembunyi, minta MANAGE_STUDENTS atau bantuan root benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 2 dalam Đăng ký và buổi học: Jika Students tersembunyi, minta MANAGE_STUDENTS atau bantuan root betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Đăng ký và buổi học: trong tình huống 3, lựa chọn an toàn nhất là gì?",
              "en": "Đăng ký và buổi học: in situation 3, what is the safest choice?",
              "zh": "Đăng ký và buổi học：情境 3 中最安全的选择是什么？",
              "th": "Đăng ký và buổi học: ในสถานการณ์ 3 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Đăng ký và buổi học: pada situasi 3, pilihan paling aman apa?",
              "ms": "Đăng ký và buổi học: dalam situasi 3, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Sửa attendance với lý do và căn cứ session",
                  "en": "Correct attendance with reason and session evidence",
                  "zh": "带理由和课次依据修正考勤",
                  "th": "แก้ attendance พร้อมเหตุผลและหลักฐาน session",
                  "id": "Koreksi attendance dengan alasan dan bukti session",
                  "ms": "Betulkan attendance dengan sebab dan bukti session"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3 của Đăng ký và buổi học: Sửa attendance với lý do và căn cứ session là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 3 in Đăng ký và buổi học: Correct attendance with reason and session evidence is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Đăng ký và buổi học 情境 3：带理由和课次依据修正考勤 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3 ของ Đăng ký và buổi học: แก้ attendance พร้อมเหตุผลและหลักฐาน session ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 3 pada Đăng ký và buổi học: Koreksi attendance dengan alasan dan bukti session benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 3 dalam Đăng ký và buổi học: Betulkan attendance dengan sebab dan bukti session betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Đăng ký và buổi học: trong tình huống 4, lựa chọn an toàn nhất là gì?",
              "en": "Đăng ký và buổi học: in situation 4, what is the safest choice?",
              "zh": "Đăng ký và buổi học：情境 4 中最安全的选择是什么？",
              "th": "Đăng ký và buổi học: ในสถานการณ์ 4 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Đăng ký và buổi học: pada situasi 4, pilihan paling aman apa?",
              "ms": "Đăng ký và buổi học: dalam situasi 4, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Quản Events trong phạm vi branch và capacity thật",
                  "en": "Manage Events within branch scope and real capacity",
                  "zh": "在分校范围和真实容量内管理 Events",
                  "th": "จัด Events ใน scope branch และ capacity จริง",
                  "id": "Kelola Events dalam scope branch dan kapasitas nyata",
                  "ms": "Urus Events dalam skop branch dan kapasiti sebenar"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4 của Đăng ký và buổi học: Quản Events trong phạm vi branch và capacity thật là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 4 in Đăng ký và buổi học: Manage Events within branch scope and real capacity is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Đăng ký và buổi học 情境 4：在分校范围和真实容量内管理 Events 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4 ของ Đăng ký và buổi học: จัด Events ใน scope branch และ capacity จริง ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 4 pada Đăng ký và buổi học: Kelola Events dalam scope branch dan kapasitas nyata benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 4 dalam Đăng ký và buổi học: Urus Events dalam skop branch dan kapasiti sebenar betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Đăng ký và buổi học: trong tình huống 5, lựa chọn an toàn nhất là gì?",
              "en": "Đăng ký và buổi học: in situation 5, what is the safest choice?",
              "zh": "Đăng ký và buổi học：情境 5 中最安全的选择是什么？",
              "th": "Đăng ký và buổi học: ในสถานการณ์ 5 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Đăng ký và buổi học: pada situasi 5, pilihan paling aman apa?",
              "ms": "Đăng ký và buổi học: dalam situasi 5, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đối chiếu trạng thái trước khi lưu hoặc xác nhận",
                  "en": "Reconcile status before saving or confirming",
                  "zh": "保存或确认前先对账状态",
                  "th": "เทียบสถานะก่อนบันทึกหรือยืนยัน",
                  "id": "Cocokkan status sebelum menyimpan atau konfirmasi",
                  "ms": "Padankan status sebelum menyimpan atau mengesahkan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5 của Đăng ký và buổi học: Đối chiếu trạng thái trước khi lưu hoặc xác nhận là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 5 in Đăng ký và buổi học: Reconcile status before saving or confirming is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Đăng ký và buổi học 情境 5：保存或确认前先对账状态 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5 ของ Đăng ký và buổi học: เทียบสถานะก่อนบันทึกหรือยืนยัน ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 5 pada Đăng ký và buổi học: Cocokkan status sebelum menyimpan atau konfirmasi benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 5 dalam Đăng ký và buổi học: Padankan status sebelum menyimpan atau mengesahkan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Đăng ký và buổi học: trong tình huống 6, lựa chọn an toàn nhất là gì?",
              "en": "Đăng ký và buổi học: in situation 6, what is the safest choice?",
              "zh": "Đăng ký và buổi học：情境 6 中最安全的选择是什么？",
              "th": "Đăng ký và buổi học: ในสถานการณ์ 6 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Đăng ký và buổi học: pada situasi 6, pilihan paling aman apa?",
              "ms": "Đăng ký và buổi học: dalam situasi 6, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Giữ thao tác trong đúng chi nhánh đăng nhập",
                  "en": "Stay inside the signed-in branch",
                  "zh": "保持在当前登录分校内",
                  "th": "ทำงานในสาขาที่เข้าสู่ระบบเท่านั้น",
                  "id": "Tetap di cabang yang sedang login",
                  "ms": "Kekal dalam cawangan yang log masuk"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6 của Đăng ký và buổi học: Giữ thao tác trong đúng chi nhánh đăng nhập là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 6 in Đăng ký và buổi học: Stay inside the signed-in branch is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Đăng ký và buổi học 情境 6：保持在当前登录分校内 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6 ของ Đăng ký và buổi học: ทำงานในสาขาที่เข้าสู่ระบบเท่านั้น ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 6 pada Đăng ký và buổi học: Tetap di cabang yang sedang login benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 6 dalam Đăng ký và buổi học: Kekal dalam cawangan yang log masuk betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          }
        ]
      }
    },
    {
      "slug": "partner-revenue-invoices-and-payroll",
      "title": {
        "vi": "Thu tiền và đối soát tại chi nhánh",
        "en": "Branch collection and reconciliation",
        "zh": "分校收款与对账",
        "th": "รับเงินและกระทบยอดสาขา",
        "id": "Penagihan dan rekonsiliasi cabang",
        "ms": "Kutipan dan rekonsiliasi cawangan"
      },
      "lessons": [
        {
          "slug": "partner-read-branch-revenue",
          "title": {
            "vi": "Đọc Doanh thu của chi nhánh",
            "en": "Read branch Revenue",
            "zh": "读取分校 Revenue",
            "th": "อ่าน Revenue ของสาขา",
            "id": "Membaca Revenue cabang",
            "ms": "Membaca Revenue cawangan"
          },
          "content": {
            "vi": "## Đọc Doanh thu của chi nhánh\nDoanh thu của quản lý chi nhánh phản ánh dòng tiền gắn với vận hành chi nhánh, không phải báo cáo tài chính toàn chủ trung tâm/chủ tổ hợp. Khi xem doanh thu, hãy lọc đúng kỳ, loại giao dịch, lớp, trạng thái invoice và các khoản điều chỉnh để biết con số đã thu hay chỉ mới ghi nhận.\nDoanh thu nên được đọc cùng Hoá đơn và Đăng ký. Một tháng có nhiều đăng ký đang chờ có thể làm pipeline đẹp nhưng tiền thật chưa về. Ngược lại, refund hoặc chuyển lớp có thể làm số ngày hiện tại khác với cảm giác tại quầy.\n### Quy trình thao tác\n- Mở Doanh thu.\n- Chọn kỳ ngày hoặc tháng.\n- Đối chiếu lớp, invoice và registration liên quan.\n- Ghi chú các khoản cần chủ chuỗi kế toán xử lý tiếp.\n### Cạm bẫy thường gặp\nĐừng chụp một số liệu chính Doanh thu rồi gửi như kết quả cuối tháng. Số liệu cần trạng thái, kỳ và phạm vi; thiếu ba thứ đó thì người nhận rất dễ hiểu sai.\nDoanh thu là nơi ra quyết định, nhưng quyết định tốt luôn đi kèm đối soát nguồn.",
            "en": "## Read branch Revenue\n\nOn the Revenue screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Read branch Revenue in the Revenue workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Read branch Revenue can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Read branch Revenue can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 读取分校 Revenue\n\n在 Revenue 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Revenue 流程中的「读取分校 Revenue」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。读取分校 Revenue 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n读取分校 Revenue 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## อ่าน Revenue ของสาขา\n\nในหน้าจอ Revenue ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น อ่าน Revenue ของสาขา ใน workflow Revenue และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน อ่าน Revenue ของสาขา อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน อ่าน Revenue ของสาขา อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Membaca Revenue cabang\n\nDi layar Revenue, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Membaca Revenue cabang di alur Revenue dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Membaca Revenue cabang dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Membaca Revenue cabang dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Membaca Revenue cawangan\n\nDalam skrin Revenue, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Membaca Revenue cawangan dalam aliran Revenue dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Membaca Revenue cawangan boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Membaca Revenue cawangan boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/revenue?period=month",
          "practiceLabel": {
            "vi": "Mở Doanh thu",
            "en": "Open Revenue",
            "zh": "打开 Revenue",
            "th": "เปิด Revenue",
            "id": "Buka Revenue",
            "ms": "Buka Revenue"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-reconcile-invoices",
          "title": {
            "vi": "Đối soát Hoá đơn",
            "en": "Reconcile Invoices",
            "zh": "对账 Invoices",
            "th": "กระทบยอด Invoices",
            "id": "Rekonsiliasi Invoices",
            "ms": "Rekonsiliasi Invoices"
          },
          "content": {
            "vi": "## Đối soát Hoá đơn\nMan hinh Hoá đơn là bằng chứng thu tiền và nghĩa vụ tài chính với phụ huynh. quản lý chi nhánh cần kiểm trạng thái, số tiền, học viên, lớp, phương thức thanh toán và liên hệ với registration trước khi đánh dấu đã xử lý hoặc báo chủ chuỗi hỗ trợ.\nKhi có lệch giữa tiền thực nhận và invoice, đừng sửa đại một bên. Hãy ghi nhận nguồn lệch: phụ huynh chuyển thiếu, chọn nhầm lớp, hoàn phí, đổi gói, hoặc thanh toán vào tài khoản chủ chuỗi thay vì tài khoản chi nhánh. Sau đó chuyển đúng người có quyền quyết định.\n### Quy trình thao tác\n- Mở Hoá đơn và lọc unpaid, paid, overdue.\n- Mở chi tiết invoice có nghi vấn.\n- Đối chiếu registration, student và bằng chứng thanh toán.\n- Ghi chú sai lệch rồi xử lý trong đúng quyền của chi nhánh.\n### Cạm bẫy thường gặp\nCạm bẫy là coi invoice paid như mọi việc đã xong. Nếu registration chưa active hoặc Điểm danh chưa gắn lớp, chi nhánh vẫn còn việc vận hành cần khớp.\nĐối soát tốt làm giảm tranh cãi phụ huynh và giúp báo cáo Doanh thu đáng tin.",
            "en": "## Reconcile Invoices\n\nOn the Invoices screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Reconcile Invoices in the Invoices workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Reconcile Invoices can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Reconcile Invoices can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 对账 Invoices\n\n在 Invoices 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Invoices 流程中的「对账 Invoices」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。对账 Invoices 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n对账 Invoices 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## กระทบยอด Invoices\n\nในหน้าจอ Invoices ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น กระทบยอด Invoices ใน workflow Invoices และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน กระทบยอด Invoices อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน กระทบยอด Invoices อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Rekonsiliasi Invoices\n\nDi layar Invoices, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Rekonsiliasi Invoices di alur Invoices dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Rekonsiliasi Invoices dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Rekonsiliasi Invoices dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Rekonsiliasi Invoices\n\nDalam skrin Invoices, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Rekonsiliasi Invoices dalam aliran Invoices dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Rekonsiliasi Invoices boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Rekonsiliasi Invoices boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/invoices?reconcile=1",
          "practiceLabel": {
            "vi": "Mở Hoá đơn",
            "en": "Open Invoices",
            "zh": "打开 Invoices",
            "th": "เปิด Invoices",
            "id": "Buka Invoices",
            "ms": "Buka Invoices"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-manage-bank-account-when-delegated",
          "title": {
            "vi": "Tài khoản ngân hàng khi có quyền quản lý tài khoản ngân hàng",
            "en": "Bank Accounts with MANAGE_BANK_ACCOUNTS",
            "zh": "拥有 MANAGE_BANK_ACCOUNTS 时管理 Bank Accounts",
            "th": "Bank Accounts เมื่อมี MANAGE_BANK_ACCOUNTS",
            "id": "Bank Accounts dengan MANAGE_BANK_ACCOUNTS",
            "ms": "Bank Accounts dengan MANAGE_BANK_ACCOUNTS"
          },
          "content": {
            "vi": "## Tài khoản ngân hàng khi có quyền quản lý tài khoản ngân hàng\nĐiều kiện quyền: cần `quyền quản lý tài khoản ngân hàng`. Nếu menu Tài khoản ngân hàng không hiện, quản lý chi nhánh phải dùng tài khoản nhận tiền do chủ chuỗi cấu hình hoặc gửi yêu cầu uỷ quyền; không tự đưa số tài khoản ngoài MoovPark vào tin nhắn phụ huynh. Khi có quyền, chi nhánh khai báo tài khoản nhận học phí riêng theo quy định của chủ chuỗi.\nTài khoản ngân hàng là dữ liệu tài chính nhạy cảm. Mỗi thay đổi cần kiểm chủ tài khoản, ngân hàng, số tài khoản, trạng thái active và luồng kế thừa khi chưa cài riêng về chủ chuỗi. Nếu nhập sai một chữ số, invoice và bằng chứng thanh toán phía phụ huynh có thể lệch nhiều ngày.\n### Quy trình thao tác\n- Kiểm tra menu Tài khoản ngân hàng có hiển thị.\n- Mở danh sách tài khoản của chi nhánh.\n- Thêm hoặc cập nhật tài khoản theo dữ liệu xác minh.\n- Đặt active/kế thừa khi chưa cài riêng rõ ràng và báo người xử lý invoice.\n### Cạm bẫy thường gặp\nĐừng sửa Tài khoản ngân hàng trong lúc đang xử lý một đợt thanh toán lớn nếu chưa thông báo đội quầy. Phụ huynh có thể nhận hai hướng dẫn chuyển khoản khác nhau.\nquyền ngân hàng mở quyền cấu hình, nhưng chủ chuỗi vẫn là nơi đặt quy tắc tài chính chung.",
            "en": "## Bank Accounts with MANAGE_BANK_ACCOUNTS\n\nOn the Bank Accounts screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Bank Accounts with MANAGE_BANK_ACCOUNTS in the Bank Accounts workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Bank Accounts with MANAGE_BANK_ACCOUNTS can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Bank Accounts with MANAGE_BANK_ACCOUNTS can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 拥有 MANAGE_BANK_ACCOUNTS 时管理 Bank Accounts\n\n在 Bank Accounts 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Bank Accounts 流程中的「拥有 MANAGE_BANK_ACCOUNTS 时管理 Bank Accounts」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。拥有 MANAGE_BANK_ACCOUNTS 时管理 Bank Accounts 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n拥有 MANAGE_BANK_ACCOUNTS 时管理 Bank Accounts 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## Bank Accounts เมื่อมี MANAGE_BANK_ACCOUNTS\n\nในหน้าจอ Bank Accounts ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น Bank Accounts เมื่อมี MANAGE_BANK_ACCOUNTS ใน workflow Bank Accounts และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน Bank Accounts เมื่อมี MANAGE_BANK_ACCOUNTS อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน Bank Accounts เมื่อมี MANAGE_BANK_ACCOUNTS อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Bank Accounts dengan MANAGE_BANK_ACCOUNTS\n\nDi layar Bank Accounts, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Bank Accounts dengan MANAGE_BANK_ACCOUNTS di alur Bank Accounts dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Bank Accounts dengan MANAGE_BANK_ACCOUNTS dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Bank Accounts dengan MANAGE_BANK_ACCOUNTS dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Bank Accounts dengan MANAGE_BANK_ACCOUNTS\n\nDalam skrin Bank Accounts, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Bank Accounts dengan MANAGE_BANK_ACCOUNTS dalam aliran Bank Accounts dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Bank Accounts dengan MANAGE_BANK_ACCOUNTS boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Bank Accounts dengan MANAGE_BANK_ACCOUNTS boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/bank-accounts?capability=MANAGE_BANK_ACCOUNTS",
          "practiceLabel": {
            "vi": "Mở Tài khoản ngân hàng",
            "en": "Open Bank Accounts",
            "zh": "打开 Bank Accounts",
            "th": "เปิด Bank Accounts",
            "id": "Buka Bank Accounts",
            "ms": "Buka Bank Accounts"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-prepare-payroll-for-approval",
          "title": {
            "vi": "Chuẩn bị Chuẩn bị bảng lương",
            "en": "Prepare Payroll Preparation",
            "zh": "准备 Payroll Preparation",
            "th": "เตรียม Payroll Preparation",
            "id": "Menyiapkan Payroll Preparation",
            "ms": "Menyediakan Payroll Preparation"
          },
          "content": {
            "vi": "## Chuẩn bị Chuẩn bị bảng lương\nĐiều kiện quyền: cần `quyền chuẩn bị bảng lương chi nhánh`. Nếu chưa được cấp, quản lý chi nhánh chỉ tổng hợp dữ liệu Điểm danh, lịch dạy và ghi chú gửi chủ chuỗi; không nhập đường dẫn và không hứa ngày chi lương. Khi có quyền, chi nhánh chuẩn bị đề xuất bảng lương cho phần việc tại chi nhánh.\nquản lý chi nhánh không duyệt và không chi payroll. Vai trò của chi nhánh là đối chiếu buổi dạy, vắng mặt, dạy bù, bonus/phạt theo quy định và ghi lý do rõ ràng để chủ trung tâm/chủ tổ hợp duyệt cuối. Mọi khoản chưa chắc nên để trạng thái cần review.\n### Quy trình thao tác\n- Mở Chuẩn bị bảng lương khi có quyền.\n- Chọn kỳ lương và lọc giáo viên/lớp của chi nhánh.\n- Đối chiếu Điểm danh, Lịch học và ghi chú điều chỉnh.\n- Gửi proposal cho chủ chuỗi duyệt; không tự đánh dấu đã chi.\n### Cạm bẫy thường gặp\nCạm bẫy là coi Chuẩn bị bảng lương như bảng lương cuối cùng. Nếu gửi thông tin đó cho giáo viên như cam kết chi trả, chi nhánh đã vượt quyền và dễ tạo tranh chấp.\nMột đề xuất payroll tốt giúp chủ chuỗi duyệt nhanh hơn vì có đủ nguồn, không vì chi nhánh quyết thay chủ chuỗi.",
            "en": "## Prepare Payroll Preparation\n\nOn the Payroll Preparation screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Prepare Payroll Preparation in the Payroll Preparation workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Prepare Payroll Preparation can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Prepare Payroll Preparation can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 准备 Payroll Preparation\n\n在 Payroll Preparation 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Payroll Preparation 流程中的「准备 Payroll Preparation」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。准备 Payroll Preparation 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n准备 Payroll Preparation 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## เตรียม Payroll Preparation\n\nในหน้าจอ Payroll Preparation ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น เตรียม Payroll Preparation ใน workflow Payroll Preparation และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน เตรียม Payroll Preparation อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน เตรียม Payroll Preparation อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Menyiapkan Payroll Preparation\n\nDi layar Payroll Preparation, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Menyiapkan Payroll Preparation di alur Payroll Preparation dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Menyiapkan Payroll Preparation dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Menyiapkan Payroll Preparation dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Menyediakan Payroll Preparation\n\nDalam skrin Payroll Preparation, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Menyediakan Payroll Preparation dalam aliran Payroll Preparation dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Menyediakan Payroll Preparation boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Menyediakan Payroll Preparation boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/payroll-prepare?period=current",
          "practiceLabel": {
            "vi": "Mở Chuẩn bị bảng lương",
            "en": "Open Payroll Preparation",
            "zh": "打开 Payroll Preparation",
            "th": "เปิด Payroll Preparation",
            "id": "Buka Payroll Preparation",
            "ms": "Buka Payroll Preparation"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Tài chính chi nhánh: trong tình huống 1, lựa chọn an toàn nhất là gì?",
              "en": "Tài chính chi nhánh: in situation 1, what is the safest choice?",
              "zh": "Tài chính chi nhánh：情境 1 中最安全的选择是什么？",
              "th": "Tài chính chi nhánh: ในสถานการณ์ 1 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Tài chính chi nhánh: pada situasi 1, pilihan paling aman apa?",
              "ms": "Tài chính chi nhánh: dalam situasi 1, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đọc Revenue cùng kỳ, trạng thái và phạm vi branch",
                  "en": "Read Revenue with period, status, and branch scope",
                  "zh": "按期间、状态和分校范围读 Revenue",
                  "th": "อ่าน Revenue พร้อมรอบ สถานะ และ scope branch",
                  "id": "Baca Revenue dengan periode, status, dan scope cabang",
                  "ms": "Baca Revenue dengan tempoh, status dan skop cawangan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1 của Tài chính chi nhánh: Đọc Revenue cùng kỳ, trạng thái và phạm vi branch là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 1 in Tài chính chi nhánh: Read Revenue with period, status, and branch scope is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Tài chính chi nhánh 情境 1：按期间、状态和分校范围读 Revenue 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1 ของ Tài chính chi nhánh: อ่าน Revenue พร้อมรอบ สถานะ และ scope branch ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 1 pada Tài chính chi nhánh: Baca Revenue dengan periode, status, dan scope cabang benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 1 dalam Tài chính chi nhánh: Baca Revenue dengan tempoh, status dan skop cawangan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Tài chính chi nhánh: trong tình huống 2, lựa chọn an toàn nhất là gì?",
              "en": "Tài chính chi nhánh: in situation 2, what is the safest choice?",
              "zh": "Tài chính chi nhánh：情境 2 中最安全的选择是什么？",
              "th": "Tài chính chi nhánh: ในสถานการณ์ 2 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Tài chính chi nhánh: pada situasi 2, pilihan paling aman apa?",
              "ms": "Tài chính chi nhánh: dalam situasi 2, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đối soát Invoice với registration và bằng chứng thanh toán",
                  "en": "Reconcile Invoice with registration and payment evidence",
                  "zh": "用报名和付款凭证对账 Invoice",
                  "th": "กระทบยอด Invoice กับ registration และหลักฐานชำระเงิน",
                  "id": "Cocokkan Invoice dengan registration dan bukti pembayaran",
                  "ms": "Padankan Invoice dengan registration dan bukti bayaran"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2 của Tài chính chi nhánh: Đối soát Invoice với registration và bằng chứng thanh toán là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 2 in Tài chính chi nhánh: Reconcile Invoice with registration and payment evidence is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Tài chính chi nhánh 情境 2：用报名和付款凭证对账 Invoice 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2 ของ Tài chính chi nhánh: กระทบยอด Invoice กับ registration และหลักฐานชำระเงิน ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 2 pada Tài chính chi nhánh: Cocokkan Invoice dengan registration dan bukti pembayaran benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 2 dalam Tài chính chi nhánh: Padankan Invoice dengan registration dan bukti bayaran betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Tài chính chi nhánh: trong tình huống 3, lựa chọn an toàn nhất là gì?",
              "en": "Tài chính chi nhánh: in situation 3, what is the safest choice?",
              "zh": "Tài chính chi nhánh：情境 3 中最安全的选择是什么？",
              "th": "Tài chính chi nhánh: ในสถานการณ์ 3 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Tài chính chi nhánh: pada situasi 3, pilihan paling aman apa?",
              "ms": "Tài chính chi nhánh: dalam situasi 3, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ sửa Bank Accounts khi có MANAGE_BANK_ACCOUNTS",
                  "en": "Edit Bank Accounts only with MANAGE_BANK_ACCOUNTS",
                  "zh": "仅在拥有 MANAGE_BANK_ACCOUNTS 时修改 Bank Accounts",
                  "th": "แก้ Bank Accounts เฉพาะเมื่อมี MANAGE_BANK_ACCOUNTS",
                  "id": "Edit Bank Accounts hanya dengan MANAGE_BANK_ACCOUNTS",
                  "ms": "Edit Bank Accounts hanya dengan MANAGE_BANK_ACCOUNTS"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3 của Tài chính chi nhánh: Chỉ sửa Bank Accounts khi có MANAGE_BANK_ACCOUNTS là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 3 in Tài chính chi nhánh: Edit Bank Accounts only with MANAGE_BANK_ACCOUNTS is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Tài chính chi nhánh 情境 3：仅在拥有 MANAGE_BANK_ACCOUNTS 时修改 Bank Accounts 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3 ของ Tài chính chi nhánh: แก้ Bank Accounts เฉพาะเมื่อมี MANAGE_BANK_ACCOUNTS ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 3 pada Tài chính chi nhánh: Edit Bank Accounts hanya dengan MANAGE_BANK_ACCOUNTS benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 3 dalam Tài chính chi nhánh: Edit Bank Accounts hanya dengan MANAGE_BANK_ACCOUNTS betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Tài chính chi nhánh: trong tình huống 4, lựa chọn an toàn nhất là gì?",
              "en": "Tài chính chi nhánh: in situation 4, what is the safest choice?",
              "zh": "Tài chính chi nhánh：情境 4 中最安全的选择是什么？",
              "th": "Tài chính chi nhánh: ในสถานการณ์ 4 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Tài chính chi nhánh: pada situasi 4, pilihan paling aman apa?",
              "ms": "Tài chính chi nhánh: dalam situasi 4, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ chuẩn bị đề xuất, để root duyệt bước cuối",
                  "en": "Prepare the proposal and let root approve the final step",
                  "zh": "只准备提案，由 root 最终批准",
                  "th": "เตรียมข้อเสนอเท่านั้น ให้ root อนุมัติขั้นสุดท้าย",
                  "id": "Hanya siapkan proposal dan biarkan root menyetujui akhir",
                  "ms": "Sediakan cadangan sahaja dan biarkan root meluluskan akhir"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự duyệt và chi payroll",
                  "en": "Approve and pay payroll directly",
                  "zh": "自行批准并支付 payroll",
                  "th": "อนุมัติและจ่าย payroll เอง",
                  "id": "Menyetujui dan membayar payroll sendiri",
                  "ms": "Meluluskan dan membayar payroll sendiri"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4 của Tài chính chi nhánh: Chỉ chuẩn bị đề xuất, để root duyệt bước cuối là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 4 in Tài chính chi nhánh: Prepare the proposal and let root approve the final step is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Tài chính chi nhánh 情境 4：只准备提案，由 root 最终批准 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4 ของ Tài chính chi nhánh: เตรียมข้อเสนอเท่านั้น ให้ root อนุมัติขั้นสุดท้าย ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 4 pada Tài chính chi nhánh: Hanya siapkan proposal dan biarkan root menyetujui akhir benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 4 dalam Tài chính chi nhánh: Sediakan cadangan sahaja dan biarkan root meluluskan akhir betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Tài chính chi nhánh: trong tình huống 5, lựa chọn an toàn nhất là gì?",
              "en": "Tài chính chi nhánh: in situation 5, what is the safest choice?",
              "zh": "Tài chính chi nhánh：情境 5 中最安全的选择是什么？",
              "th": "Tài chính chi nhánh: ในสถานการณ์ 5 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Tài chính chi nhánh: pada situasi 5, pilihan paling aman apa?",
              "ms": "Tài chính chi nhánh: dalam situasi 5, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gửi yêu cầu uỷ quyền cho CENTER/COMPLEX kèm lý do",
                  "en": "Ask CENTER/COMPLEX for delegation with a reason",
                  "zh": "带原因向 CENTER/COMPLEX 申请授权",
                  "th": "ขอ delegation จาก CENTER/COMPLEX พร้อมเหตุผล",
                  "id": "Minta delegasi ke CENTER/COMPLEX dengan alasan",
                  "ms": "Minta delegation daripada CENTER/COMPLEX bersama sebab"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5 của Tài chính chi nhánh: Gửi yêu cầu uỷ quyền cho CENTER/COMPLEX kèm lý do là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 5 in Tài chính chi nhánh: Ask CENTER/COMPLEX for delegation with a reason is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Tài chính chi nhánh 情境 5：带原因向 CENTER/COMPLEX 申请授权 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5 ของ Tài chính chi nhánh: ขอ delegation จาก CENTER/COMPLEX พร้อมเหตุผล ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 5 pada Tài chính chi nhánh: Minta delegasi ke CENTER/COMPLEX dengan alasan benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 5 dalam Tài chính chi nhánh: Minta delegation daripada CENTER/COMPLEX bersama sebab betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Tài chính chi nhánh: trong tình huống 6, lựa chọn an toàn nhất là gì?",
              "en": "Tài chính chi nhánh: in situation 6, what is the safest choice?",
              "zh": "Tài chính chi nhánh：情境 6 中最安全的选择是什么？",
              "th": "Tài chính chi nhánh: ในสถานการณ์ 6 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Tài chính chi nhánh: pada situasi 6, pilihan paling aman apa?",
              "ms": "Tài chính chi nhánh: dalam situasi 6, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đối chiếu trạng thái trước khi lưu hoặc xác nhận",
                  "en": "Reconcile status before saving or confirming",
                  "zh": "保存或确认前先对账状态",
                  "th": "เทียบสถานะก่อนบันทึกหรือยืนยัน",
                  "id": "Cocokkan status sebelum menyimpan atau konfirmasi",
                  "ms": "Padankan status sebelum menyimpan atau mengesahkan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6 của Tài chính chi nhánh: Đối chiếu trạng thái trước khi lưu hoặc xác nhận là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 6 in Tài chính chi nhánh: Reconcile status before saving or confirming is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Tài chính chi nhánh 情境 6：保存或确认前先对账状态 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6 ของ Tài chính chi nhánh: เทียบสถานะก่อนบันทึกหรือยืนยัน ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 6 pada Tài chính chi nhánh: Cocokkan status sebelum menyimpan atau konfirmasi benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 6 dalam Tài chính chi nhánh: Padankan status sebelum menyimpan atau mengesahkan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          }
        ]
      }
    },
    {
      "slug": "partner-delegated-people-and-services",
      "title": {
        "vi": "Nguồn lực và dịch vụ được uỷ quyền",
        "en": "Delegated people and services",
        "zh": "授权人员与服务",
        "th": "บุคลากรและบริการที่ได้รับมอบสิทธิ์",
        "id": "SDM dan layanan delegasi",
        "ms": "Orang dan perkhidmatan pewakilan"
      },
      "lessons": [
        {
          "slug": "partner-manage-staff-when-delegated",
          "title": {
            "vi": "Nhân sự khi có quyền quản lý nhân sự",
            "en": "Staff with MANAGE_STAFF",
            "zh": "拥有 MANAGE_STAFF 时管理 Staff",
            "th": "Staff เมื่อมี MANAGE_STAFF",
            "id": "Staff dengan MANAGE_STAFF",
            "ms": "Staff dengan MANAGE_STAFF"
          },
          "content": {
            "vi": "## Nhân sự khi có quyền quản lý nhân sự\nĐiều kiện quyền: cần `quyền quản lý nhân sự`. Nếu menu Nhân sự không hiện, quản lý chi nhánh gửi yêu cầu nhân sự cho chủ trung tâm/chủ tổ hợp; không tạo tài khoản bằng đường vòng và không dùng chung login tại quầy. Khi có quyền, chi nhánh quản Nhân sự phục vụ vận hành chi nhánh như lễ tân, học vụ hoặc sales theo phạm vi được chủ chuỗi mở.\nNhân sự là người có thể chạm dữ liệu phụ huynh, học viên, lịch và hoá đơn. Khi thêm hoặc sửa Nhân sự, hãy chọn role đúng việc, trạng thái active đúng thời điểm, số điện thoại/email chính xác và thu hồi quyền khi nghỉ việc. Thu hồi quyền không xoá lịch sử thao tác cũ.\n### Quy trình thao tác\n- Kiểm tra menu Nhân sự có hiển thị.\n- Tạo hoặc cập nhật Nhân sự theo hồ sơ đã xác minh.\n- Chọn role sát công việc và chi nhánh phạm vi.\n- Khi nhân sự nghỉ, deactivate thay vì xoá dấu vết.\n### Cạm bẫy thường gặp\nĐừng cấp role cao hơn chỉ để Nhân sự thấy một menu nhanh hơn. Cấp thừa quyền làm hỏng mô hình phân tách trách nhiệm và tăng rủi ro dữ liệu.\nQuản Nhân sự tốt là cân bằng giữa tốc độ vận hành và dấu vết trách nhiệm.",
            "en": "## Staff with MANAGE_STAFF\n\nOn the Staff screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Staff with MANAGE_STAFF in the Staff workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Staff with MANAGE_STAFF can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Staff with MANAGE_STAFF can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 拥有 MANAGE_STAFF 时管理 Staff\n\n在 Staff 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Staff 流程中的「拥有 MANAGE_STAFF 时管理 Staff」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。拥有 MANAGE_STAFF 时管理 Staff 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n拥有 MANAGE_STAFF 时管理 Staff 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## Staff เมื่อมี MANAGE_STAFF\n\nในหน้าจอ Staff ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น Staff เมื่อมี MANAGE_STAFF ใน workflow Staff และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน Staff เมื่อมี MANAGE_STAFF อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน Staff เมื่อมี MANAGE_STAFF อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Staff dengan MANAGE_STAFF\n\nDi layar Staff, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Staff dengan MANAGE_STAFF di alur Staff dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Staff dengan MANAGE_STAFF dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Staff dengan MANAGE_STAFF dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Staff dengan MANAGE_STAFF\n\nDalam skrin Staff, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Staff dengan MANAGE_STAFF dalam aliran Staff dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Staff dengan MANAGE_STAFF boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Staff dengan MANAGE_STAFF boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/staff?capability=MANAGE_STAFF",
          "practiceLabel": {
            "vi": "Mở Nhân sự",
            "en": "Open Staff",
            "zh": "打开 Staff",
            "th": "เปิด Staff",
            "id": "Buka Staff",
            "ms": "Buka Staff"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-recruit-when-delegated",
          "title": {
            "vi": "Tuyển dụng khi có quyền tuyển dụng",
            "en": "Recruitment with MANAGE_RECRUITMENT",
            "zh": "拥有 MANAGE_RECRUITMENT 时使用 Recruitment",
            "th": "Recruitment เมื่อมี MANAGE_RECRUITMENT",
            "id": "Recruitment dengan MANAGE_RECRUITMENT",
            "ms": "Recruitment dengan MANAGE_RECRUITMENT"
          },
          "content": {
            "vi": "## Tuyển dụng khi có quyền tuyển dụng\nĐiều kiện quyền: cần `quyền tuyển dụng`. Nếu menu Tuyển dụng không hiện, chi nhánh gửi nhu cầu tuyển dụng cho chủ chuỗi hoặc nhân sự; không thu hồ sơ ứng viên bằng bảng riêng rồi hứa lịch phỏng vấn ngoài hệ thống. Khi được cấp, chi nhánh thao tác job post và ứng viên trong phạm vi chi nhánh.\nTuyển dụng cần rõ vị trí, lịch làm, yêu cầu chứng chỉ, người phỏng vấn và trạng thái ứng viên. Với giáo viên, việc tuyển chưa đồng nghĩa đã thuộc teacher nhóm dùng chung; chủ chuỗi vẫn cần xử lý hồ sơ để người đó có thể được assign đúng cách.\n### Quy trình thao tác\n- Mở Tuyển dụng khi có quyền.\n- Tạo nhu cầu tuyển hoặc cập nhật ứng viên theo chi nhánh.\n- Ghi trạng thái phỏng vấn và ghi chú chuyên môn.\n- Khi ứng viên đạt, chuyển chủ chuỗi/nhân sự hoàn tất hồ sơ trước khi assign.\n### Cạm bẫy thường gặp\nĐừng dùng Tuyển dụng để thay thế Phân công giáo viên. Ứng viên là người đang xét tuyển; teacher nhóm dùng chung là người đã đủ điều kiện để chi nhánh phân công.\nTuyển dụng tốt tạo nguồn nhân lực, nhưng quyền dạy thật vẫn phải đi qua nhóm dùng chung chính thức.",
            "en": "## Recruitment with MANAGE_RECRUITMENT\n\nOn the Recruitment screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Recruitment with MANAGE_RECRUITMENT in the Recruitment workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Recruitment with MANAGE_RECRUITMENT can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Recruitment with MANAGE_RECRUITMENT can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 拥有 MANAGE_RECRUITMENT 时使用 Recruitment\n\n在 Recruitment 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Recruitment 流程中的「拥有 MANAGE_RECRUITMENT 时使用 Recruitment」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。拥有 MANAGE_RECRUITMENT 时使用 Recruitment 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n拥有 MANAGE_RECRUITMENT 时使用 Recruitment 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## Recruitment เมื่อมี MANAGE_RECRUITMENT\n\nในหน้าจอ Recruitment ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น Recruitment เมื่อมี MANAGE_RECRUITMENT ใน workflow Recruitment และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน Recruitment เมื่อมี MANAGE_RECRUITMENT อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน Recruitment เมื่อมี MANAGE_RECRUITMENT อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Recruitment dengan MANAGE_RECRUITMENT\n\nDi layar Recruitment, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Recruitment dengan MANAGE_RECRUITMENT di alur Recruitment dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Recruitment dengan MANAGE_RECRUITMENT dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Recruitment dengan MANAGE_RECRUITMENT dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Recruitment dengan MANAGE_RECRUITMENT\n\nDalam skrin Recruitment, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Recruitment dengan MANAGE_RECRUITMENT dalam aliran Recruitment dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Recruitment dengan MANAGE_RECRUITMENT boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Recruitment dengan MANAGE_RECRUITMENT boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/recruitment?capability=MANAGE_RECRUITMENT",
          "practiceLabel": {
            "vi": "Mở Tuyển dụng",
            "en": "Open Recruitment",
            "zh": "打开 Recruitment",
            "th": "เปิด Recruitment",
            "id": "Buka Recruitment",
            "ms": "Buka Recruitment"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-operate-moovpass-when-delegated",
          "title": {
            "vi": "MoovPass khi có quyền quản lý MoovPass",
            "en": "MoovPass with MANAGE_MOOVPASS",
            "zh": "拥有 MANAGE_MOOVPASS 时运营 MoovPass",
            "th": "MoovPass เมื่อมี MANAGE_MOOVPASS",
            "id": "MoovPass dengan MANAGE_MOOVPASS",
            "ms": "MoovPass dengan MANAGE_MOOVPASS"
          },
          "content": {
            "vi": "## MoovPass khi có quyền quản lý MoovPass\nĐiều kiện quyền: cần `quyền quản lý MoovPass` và đơn vị vận hành phải thuộc cây được mở MoovPass. Nếu menu MoovPass hoặc quét không hiện, quản lý chi nhánh chuyển ca quét/thẻ cho người có quyền; không lưu mã thẻ trong ghi chú ngoài hệ thống. Khi có quyền, chi nhánh quản thẻ và lịch sử quét trong phạm vi chi nhánh.\nMoovPass liên quan check-in, quyền vào lớp hoặc dịch vụ tại điểm vận hành. Khi xử lý lỗi quét, hãy kiểm học viên, trạng thái thẻ, thời điểm quét, thiết bị và kết nối. Nếu quét nhầm, ghi nhận sự cố thay vì xoá dấu vết.\n### Quy trình thao tác\n- Mở MoovPass hoặc quét History khi có quyền.\n- Tìm học viên/thẻ cần xử lý.\n- Kiểm trạng thái active, bị khoá hoặc lỗi quét.\n- Ghi chú sự cố và báo chủ chuỗi nếu vượt thẩm quyền.\n### Cạm bẫy thường gặp\nCạm bẫy là xử lý thẻ như mã giảm giá tự do. MoovPass có lịch sử sử dụng; mọi lần cấp, khoá hoặc quét đều cần khớp người và chi nhánh.\nDịch vụ quét tốt nhất là dịch vụ có lịch sử rõ, không phải dịch vụ sửa nhanh trong im lặng.",
            "en": "## MoovPass with MANAGE_MOOVPASS\n\nOn the MoovPass screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on MoovPass with MANAGE_MOOVPASS in the MoovPass workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in MoovPass with MANAGE_MOOVPASS can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in MoovPass with MANAGE_MOOVPASS can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 拥有 MANAGE_MOOVPASS 时运营 MoovPass\n\n在 MoovPass 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 MoovPass 流程中的「拥有 MANAGE_MOOVPASS 时运营 MoovPass」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。拥有 MANAGE_MOOVPASS 时运营 MoovPass 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n拥有 MANAGE_MOOVPASS 时运营 MoovPass 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## MoovPass เมื่อมี MANAGE_MOOVPASS\n\nในหน้าจอ MoovPass ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น MoovPass เมื่อมี MANAGE_MOOVPASS ใน workflow MoovPass และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน MoovPass เมื่อมี MANAGE_MOOVPASS อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน MoovPass เมื่อมี MANAGE_MOOVPASS อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## MoovPass dengan MANAGE_MOOVPASS\n\nDi layar MoovPass, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada MoovPass dengan MANAGE_MOOVPASS di alur MoovPass dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada MoovPass dengan MANAGE_MOOVPASS dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada MoovPass dengan MANAGE_MOOVPASS dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## MoovPass dengan MANAGE_MOOVPASS\n\nDalam skrin MoovPass, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada MoovPass dengan MANAGE_MOOVPASS dalam aliran MoovPass dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada MoovPass dengan MANAGE_MOOVPASS boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada MoovPass dengan MANAGE_MOOVPASS boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/moovpass?capability=MANAGE_MOOVPASS",
          "practiceLabel": {
            "vi": "Mở MoovPass",
            "en": "Open MoovPass",
            "zh": "打开 MoovPass",
            "th": "เปิด MoovPass",
            "id": "Buka MoovPass",
            "ms": "Buka MoovPass"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-send-class-notifications-when-delegated",
          "title": {
            "vi": "Thông báo trong lớp của chi nhánh",
            "en": "Notifications for branch classes",
            "zh": "向分校班级发送 Notifications",
            "th": "Notifications สำหรับชั้นของสาขา",
            "id": "Notifications untuk kelas cabang",
            "ms": "Notifications untuk kelas cawangan"
          },
          "content": {
            "vi": "## Thông báo trong lớp của chi nhánh\nĐiều kiện quyền: cần `quyền gửi thông báo`. Nếu menu Thông báo không hiện, quản lý chi nhánh nhờ chủ trung tâm/chủ tổ hợp hoặc học vụ gửi hộ; không dùng sự kiện, chat cá nhân hoặc tài khoản khác để broadcast. Khi có quyền, chi nhánh chỉ gửi thông báo tới lớp thuộc chính chi nhánh.\nThông báo lớp cần có mục tiêu rõ: đổi lịch, nhắc học phí, chuẩn bị dụng cụ, sự kiện hoặc thông tin khẩn. Trước khi gửi, hãy kiểm class, audience, ngôn ngữ, thời gian gửi và người chịu trách nhiệm trả lời phụ huynh.\n### Quy trình thao tác\n- Mở Thông báo khi có quyền.\n- Chọn class thuộc chi nhánh.\n- Soạn nội dung ngắn, đúng ngôn ngữ và đúng thời điểm.\n- Gửi rồi kiểm lịch sử thông báo để tránh gửi lặp.\n### Cạm bẫy thường gặp\nĐừng chọn audience rộng hơn vì muốn chắc mọi người nhận được. Thông báo sai phạm vi khó thu hồi và có thể lộ thông tin lớp cho phụ huynh không liên quan.\nThông báo tốt là thông báo đúng người, đúng lớp, đúng lúc; không phải thông báo dài nhất.",
            "en": "## Notifications for branch classes\n\nOn the Notifications screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Notifications for branch classes in the Notifications workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Notifications for branch classes can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Notifications for branch classes can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 向分校班级发送 Notifications\n\n在 Notifications 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Notifications 流程中的「向分校班级发送 Notifications」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。向分校班级发送 Notifications 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n向分校班级发送 Notifications 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## Notifications สำหรับชั้นของสาขา\n\nในหน้าจอ Notifications ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น Notifications สำหรับชั้นของสาขา ใน workflow Notifications และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน Notifications สำหรับชั้นของสาขา อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน Notifications สำหรับชั้นของสาขา อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Notifications untuk kelas cabang\n\nDi layar Notifications, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Notifications untuk kelas cabang di alur Notifications dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Notifications untuk kelas cabang dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Notifications untuk kelas cabang dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Notifications untuk kelas cawangan\n\nDalam skrin Notifications, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Notifications untuk kelas cawangan dalam aliran Notifications dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Notifications untuk kelas cawangan boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Notifications untuk kelas cawangan boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/notifications?capability=MANAGE_NOTIFICATIONS",
          "practiceLabel": {
            "vi": "Mở Thông báo",
            "en": "Open Notifications",
            "zh": "打开 Notifications",
            "th": "เปิด Notifications",
            "id": "Buka Notifications",
            "ms": "Buka Notifications"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Dịch vụ uỷ quyền: trong tình huống 1, lựa chọn an toàn nhất là gì?",
              "en": "Dịch vụ uỷ quyền: in situation 1, what is the safest choice?",
              "zh": "Dịch vụ uỷ quyền：情境 1 中最安全的选择是什么？",
              "th": "Dịch vụ uỷ quyền: ในสถานการณ์ 1 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dịch vụ uỷ quyền: pada situasi 1, pilihan paling aman apa?",
              "ms": "Dịch vụ uỷ quyền: dalam situasi 1, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Cấp Staff theo role sát công việc khi có MANAGE_STAFF",
                  "en": "Grant Staff by job-fit role with MANAGE_STAFF",
                  "zh": "拥有 MANAGE_STAFF 时按岗位授予 Staff",
                  "th": "ให้ Staff ตาม role งานเมื่อมี MANAGE_STAFF",
                  "id": "Berikan Staff sesuai peran kerja dengan MANAGE_STAFF",
                  "ms": "Berikan Staff mengikut role kerja dengan MANAGE_STAFF"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1 của Dịch vụ uỷ quyền: Cấp Staff theo role sát công việc khi có MANAGE_STAFF là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 1 in Dịch vụ uỷ quyền: Grant Staff by job-fit role with MANAGE_STAFF is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dịch vụ uỷ quyền 情境 1：拥有 MANAGE_STAFF 时按岗位授予 Staff 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1 ของ Dịch vụ uỷ quyền: ให้ Staff ตาม role งานเมื่อมี MANAGE_STAFF ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 1 pada Dịch vụ uỷ quyền: Berikan Staff sesuai peran kerja dengan MANAGE_STAFF benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 1 dalam Dịch vụ uỷ quyền: Berikan Staff mengikut role kerja dengan MANAGE_STAFF betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dịch vụ uỷ quyền: trong tình huống 2, lựa chọn an toàn nhất là gì?",
              "en": "Dịch vụ uỷ quyền: in situation 2, what is the safest choice?",
              "zh": "Dịch vụ uỷ quyền：情境 2 中最安全的选择是什么？",
              "th": "Dịch vụ uỷ quyền: ในสถานการณ์ 2 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dịch vụ uỷ quyền: pada situasi 2, pilihan paling aman apa?",
              "ms": "Dịch vụ uỷ quyền: dalam situasi 2, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng Recruitment cho ứng viên, Teacher Assignments cho teacher pool",
                  "en": "Use Recruitment for candidates and Teacher Assignments for teacher pool",
                  "zh": "Recruitment 管候选人，Teacher Assignments 管教师池",
                  "th": "ใช้ Recruitment กับผู้สมัคร และ Teacher Assignments กับ teacher pool",
                  "id": "Gunakan Recruitment untuk kandidat dan Teacher Assignments untuk pool guru",
                  "ms": "Gunakan Recruitment untuk calon dan Teacher Assignments untuk pool guru"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2 của Dịch vụ uỷ quyền: Dùng Recruitment cho ứng viên, Teacher Assignments cho teacher pool là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 2 in Dịch vụ uỷ quyền: Use Recruitment for candidates and Teacher Assignments for teacher pool is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dịch vụ uỷ quyền 情境 2：Recruitment 管候选人，Teacher Assignments 管教师池 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2 ของ Dịch vụ uỷ quyền: ใช้ Recruitment กับผู้สมัคร และ Teacher Assignments กับ teacher pool ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 2 pada Dịch vụ uỷ quyền: Gunakan Recruitment untuk kandidat dan Teacher Assignments untuk pool guru benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 2 dalam Dịch vụ uỷ quyền: Gunakan Recruitment untuk calon dan Teacher Assignments untuk pool guru betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dịch vụ uỷ quyền: trong tình huống 3, lựa chọn an toàn nhất là gì?",
              "en": "Dịch vụ uỷ quyền: in situation 3, what is the safest choice?",
              "zh": "Dịch vụ uỷ quyền：情境 3 中最安全的选择是什么？",
              "th": "Dịch vụ uỷ quyền: ในสถานการณ์ 3 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dịch vụ uỷ quyền: pada situasi 3, pilihan paling aman apa?",
              "ms": "Dịch vụ uỷ quyền: dalam situasi 3, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Xử lý MoovPass trong lịch sử thẻ và scan của branch",
                  "en": "Handle MoovPass in branch card and scan history",
                  "zh": "在分校卡和扫描历史中处理 MoovPass",
                  "th": "จัด MoovPass ในประวัติบัตรและ scan ของ branch",
                  "id": "Tangani MoovPass pada riwayat kartu dan scan branch",
                  "ms": "Urus MoovPass pada sejarah kad dan scan branch"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3 của Dịch vụ uỷ quyền: Xử lý MoovPass trong lịch sử thẻ và scan của branch là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 3 in Dịch vụ uỷ quyền: Handle MoovPass in branch card and scan history is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dịch vụ uỷ quyền 情境 3：在分校卡和扫描历史中处理 MoovPass 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3 ของ Dịch vụ uỷ quyền: จัด MoovPass ในประวัติบัตรและ scan ของ branch ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 3 pada Dịch vụ uỷ quyền: Tangani MoovPass pada riwayat kartu dan scan branch benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 3 dalam Dịch vụ uỷ quyền: Urus MoovPass pada sejarah kad dan scan branch betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dịch vụ uỷ quyền: trong tình huống 4, lựa chọn an toàn nhất là gì?",
              "en": "Dịch vụ uỷ quyền: in situation 4, what is the safest choice?",
              "zh": "Dịch vụ uỷ quyền：情境 4 中最安全的选择是什么？",
              "th": "Dịch vụ uỷ quyền: ในสถานการณ์ 4 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dịch vụ uỷ quyền: pada situasi 4, pilihan paling aman apa?",
              "ms": "Dịch vụ uỷ quyền: dalam situasi 4, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ nhắm tới lớp thuộc chính chi nhánh",
                  "en": "Target only classes owned by this branch",
                  "zh": "只面向本分校班级",
                  "th": "ส่งถึงเฉพาะชั้นของสาขานี้",
                  "id": "Targetkan hanya kelas milik cabang ini",
                  "ms": "Sasarkan hanya kelas milik cawangan ini"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Broadcast toàn chuỗi từ tài khoản branch",
                  "en": "Broadcast to the whole chain from a branch account",
                  "zh": "用分校账号广播全链",
                  "th": "broadcast ทั้งเครือข่ายจากบัญชี branch",
                  "id": "Broadcast seluruh chain dari akun branch",
                  "ms": "Broadcast seluruh chain daripada akaun branch"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4 của Dịch vụ uỷ quyền: Chỉ nhắm tới lớp thuộc chính chi nhánh là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 4 in Dịch vụ uỷ quyền: Target only classes owned by this branch is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dịch vụ uỷ quyền 情境 4：只面向本分校班级 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4 ของ Dịch vụ uỷ quyền: ส่งถึงเฉพาะชั้นของสาขานี้ ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 4 pada Dịch vụ uỷ quyền: Targetkan hanya kelas milik cabang ini benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 4 dalam Dịch vụ uỷ quyền: Sasarkan hanya kelas milik cawangan ini betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dịch vụ uỷ quyền: trong tình huống 5, lựa chọn an toàn nhất là gì?",
              "en": "Dịch vụ uỷ quyền: in situation 5, what is the safest choice?",
              "zh": "Dịch vụ uỷ quyền：情境 5 中最安全的选择是什么？",
              "th": "Dịch vụ uỷ quyền: ในสถานการณ์ 5 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dịch vụ uỷ quyền: pada situasi 5, pilihan paling aman apa?",
              "ms": "Dịch vụ uỷ quyền: dalam situasi 5, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gửi yêu cầu uỷ quyền cho CENTER/COMPLEX kèm lý do",
                  "en": "Ask CENTER/COMPLEX for delegation with a reason",
                  "zh": "带原因向 CENTER/COMPLEX 申请授权",
                  "th": "ขอ delegation จาก CENTER/COMPLEX พร้อมเหตุผล",
                  "id": "Minta delegasi ke CENTER/COMPLEX dengan alasan",
                  "ms": "Minta delegation daripada CENTER/COMPLEX bersama sebab"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5 của Dịch vụ uỷ quyền: Gửi yêu cầu uỷ quyền cho CENTER/COMPLEX kèm lý do là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 5 in Dịch vụ uỷ quyền: Ask CENTER/COMPLEX for delegation with a reason is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dịch vụ uỷ quyền 情境 5：带原因向 CENTER/COMPLEX 申请授权 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5 ของ Dịch vụ uỷ quyền: ขอ delegation จาก CENTER/COMPLEX พร้อมเหตุผล ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 5 pada Dịch vụ uỷ quyền: Minta delegasi ke CENTER/COMPLEX dengan alasan benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 5 dalam Dịch vụ uỷ quyền: Minta delegation daripada CENTER/COMPLEX bersama sebab betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Dịch vụ uỷ quyền: trong tình huống 6, lựa chọn an toàn nhất là gì?",
              "en": "Dịch vụ uỷ quyền: in situation 6, what is the safest choice?",
              "zh": "Dịch vụ uỷ quyền：情境 6 中最安全的选择是什么？",
              "th": "Dịch vụ uỷ quyền: ในสถานการณ์ 6 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Dịch vụ uỷ quyền: pada situasi 6, pilihan paling aman apa?",
              "ms": "Dịch vụ uỷ quyền: dalam situasi 6, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng menu và nút đang hiển thị trong sidebar",
                  "en": "Use visible menus and buttons in the sidebar",
                  "zh": "使用侧边栏可见菜单和按钮",
                  "th": "ใช้เมนูและปุ่มที่เห็นใน sidebar",
                  "id": "Gunakan menu dan tombol yang terlihat",
                  "ms": "Gunakan menu dan butang yang kelihatan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6 của Dịch vụ uỷ quyền: Dùng menu và nút đang hiển thị trong sidebar là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 6 in Dịch vụ uỷ quyền: Use visible menus and buttons in the sidebar is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Dịch vụ uỷ quyền 情境 6：使用侧边栏可见菜单和按钮 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6 ของ Dịch vụ uỷ quyền: ใช้เมนูและปุ่มที่เห็นใน sidebar ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 6 pada Dịch vụ uỷ quyền: Gunakan menu dan tombol yang terlihat benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 6 dalam Dịch vụ uỷ quyền: Gunakan menu dan butang yang kelihatan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          }
        ]
      }
    },
    {
      "slug": "partner-quality-reports-certificates",
      "title": {
        "vi": "Chất lượng, báo cáo và chứng nhận",
        "en": "Quality, reports, and certificates",
        "zh": "质量、报表与证书",
        "th": "คุณภาพ รายงาน และใบรับรอง",
        "id": "Mutu, reports, dan certificates",
        "ms": "Kualiti, reports dan certificates"
      },
      "lessons": [
        {
          "slug": "partner-read-and-act-on-reviews",
          "title": {
            "vi": "Đọc Đánh giá và đóng vòng phản hồi",
            "en": "Read Reviews and close feedback loops",
            "zh": "读取 Reviews 并闭环反馈",
            "th": "อ่าน Reviews และปิด feedback loop",
            "id": "Membaca Reviews dan menutup feedback",
            "ms": "Membaca Reviews dan menutup feedback"
          },
          "content": {
            "vi": "## Đọc Đánh giá và đóng vòng phản hồi\nĐánh giá là nguồn tín hiệu chất lượng trực tiếp từ phụ huynh hoặc học viên. quản lý chi nhánh cần đọc theo lớp, giáo viên, thời điểm, nội dung và mức độ khẩn. Một review thấp không chỉ là điểm số; nó là lời nhắc kiểm lại lịch, chăm sóc, giáo viên hoặc kỳ vọng tư vấn.\nKhi phản hồi review, hãy ghi hành động cụ thể: gọi phụ huynh, quan sát lớp, đổi lịch học bù, nhắc giáo viên cập nhật report hoặc chuyển chủ chuỗi nếu liên quan chính sách. Đóng vòng nghĩa là có hành động và người chịu trách nhiệm, không phải chỉ đánh dấu đã đọc.\n### Quy trình thao tác\n- Mở Đánh giá và lọc theo thời gian/lớp.\n- Ưu tiên review thấp hoặc có từ khoá khẩn.\n- Ghi hành động follow-up và chủ sở hữu.\n- Theo dõi lại sau buổi học kế tiếp.\n### Cạm bẫy thường gặp\nĐừng tranh luận với phụ huynh bằng cảm tính trong kênh ngoài hệ thống. Review cần được xử lý có dấu vết để lần sau chi nhánh biết vấn đề đã lặp hay đã cải thiện.\nChất lượng được cải thiện bằng vòng phản hồi đóng kín, không bằng việc tránh đọc đánh giá khó.",
            "en": "## Read Reviews and close feedback loops\n\nOn the Reviews screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Read Reviews and close feedback loops in the Reviews workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Read Reviews and close feedback loops can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Read Reviews and close feedback loops can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 读取 Reviews 并闭环反馈\n\n在 Reviews 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Reviews 流程中的「读取 Reviews 并闭环反馈」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。读取 Reviews 并闭环反馈 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n读取 Reviews 并闭环反馈 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## อ่าน Reviews และปิด feedback loop\n\nในหน้าจอ Reviews ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น อ่าน Reviews และปิด feedback loop ใน workflow Reviews และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน อ่าน Reviews และปิด feedback loop อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน อ่าน Reviews และปิด feedback loop อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Membaca Reviews dan menutup feedback\n\nDi layar Reviews, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Membaca Reviews dan menutup feedback di alur Reviews dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Membaca Reviews dan menutup feedback dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Membaca Reviews dan menutup feedback dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Membaca Reviews dan menutup feedback\n\nDalam skrin Reviews, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Membaca Reviews dan menutup feedback dalam aliran Reviews dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Membaca Reviews dan menutup feedback boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Membaca Reviews dan menutup feedback boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/reviews?followup=1",
          "practiceLabel": {
            "vi": "Mở Đánh giá",
            "en": "Open Reviews",
            "zh": "打开 Reviews",
            "th": "เปิด Reviews",
            "id": "Buka Reviews",
            "ms": "Buka Reviews"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-use-reports-when-delegated",
          "title": {
            "vi": "Báo cáo khi có quyền xem báo cáo",
            "en": "Reports with MANAGE_REPORTS",
            "zh": "拥有 MANAGE_REPORTS 时使用 Reports",
            "th": "Reports เมื่อมี MANAGE_REPORTS",
            "id": "Reports dengan MANAGE_REPORTS",
            "ms": "Reports dengan MANAGE_REPORTS"
          },
          "content": {
            "vi": "## Báo cáo khi có quyền xem báo cáo\nĐiều kiện quyền: cần `quyền xem báo cáo`. Nếu menu Báo cáo không hiện, quản lý chi nhánh xin chủ chuỗi xuất hoặc cấp quyền; không chụp dữ liệu từ nhiều màn để ghép báo cáo ngoài. Khi có quyền, chi nhánh đọc báo cáo theo lớp, học viên, doanh thu hoặc vận hành trong phạm vi chi nhánh.\nBáo cáo giúp phát hiện xu hướng: lớp sắp đầy, học viên nghỉ nhiều, doanh thu lệch kỳ, giáo viên chậm báo cáo hoặc event chuyển đổi thấp. Đọc report cần đi kèm câu hỏi vận hành cụ thể; nếu không, người xem dễ bị chìm trong số liệu.\n### Quy trình thao tác\n- Mở Báo cáo khi có quyền.\n- Chọn mẫu báo cáo và kỳ dữ liệu.\n- Lọc theo lớp, course hoặc nhóm học viên.\n- Ghi hành động tiếp theo từ insight chính.\n### Cạm bẫy thường gặp\nCạm bẫy là coi Báo cáo như quyền xem mọi thứ. quyền này mở báo cáo chi nhánh, không mở dữ liệu toàn chuỗi hoặc hồ sơ chủ chuỗi ngoài phạm vi.\nReport hữu ích nhất khi kết thúc bằng một quyết định nhỏ nhưng rõ ràng cho chi nhánh.",
            "en": "## Reports with MANAGE_REPORTS\n\nOn the Reports screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Reports with MANAGE_REPORTS in the Reports workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Reports with MANAGE_REPORTS can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Reports with MANAGE_REPORTS can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 拥有 MANAGE_REPORTS 时使用 Reports\n\n在 Reports 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Reports 流程中的「拥有 MANAGE_REPORTS 时使用 Reports」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。拥有 MANAGE_REPORTS 时使用 Reports 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n拥有 MANAGE_REPORTS 时使用 Reports 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## Reports เมื่อมี MANAGE_REPORTS\n\nในหน้าจอ Reports ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น Reports เมื่อมี MANAGE_REPORTS ใน workflow Reports และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน Reports เมื่อมี MANAGE_REPORTS อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน Reports เมื่อมี MANAGE_REPORTS อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Reports dengan MANAGE_REPORTS\n\nDi layar Reports, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Reports dengan MANAGE_REPORTS di alur Reports dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Reports dengan MANAGE_REPORTS dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Reports dengan MANAGE_REPORTS dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Reports dengan MANAGE_REPORTS\n\nDalam skrin Reports, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Reports dengan MANAGE_REPORTS dalam aliran Reports dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Reports dengan MANAGE_REPORTS boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Reports dengan MANAGE_REPORTS boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/reports?capability=MANAGE_REPORTS",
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
          "slug": "partner-issue-certificates-when-delegated",
          "title": {
            "vi": "Chứng chỉ và quyền mẫu tách biệt",
            "en": "Certificates and separate template permission",
            "zh": "Certificates 与模板权限分离",
            "th": "Certificates และสิทธิ์ template แยกกัน",
            "id": "Certificates dan izin template terpisah",
            "ms": "Certificates dan kebenaran template berasingan"
          },
          "content": {
            "vi": "## Chứng chỉ và quyền mẫu tách biệt\nĐiều kiện quyền: cần `quyền cấp chứng chỉ` để cấp chứng chỉ; cần thêm `quyền sửa mẫu chứng chỉ` nếu muốn quản lý mẫu trong trang Chứng chỉ. Nếu thiếu một trong hai quyền, quản lý chi nhánh phải nhờ chủ trung tâm/chủ tổ hợp hoặc học vụ xử lý phần tương ứng, không tự tạo mẫu ngoài MoovPark.\nChứng chỉ là credential của trung tâm/chủ chuỗi, nên chi nhánh phải kiểm đúng học viên, course, lớp, ngày hoàn thành, mẫu, ngôn ngữ và trạng thái phê duyệt trước khi cấp. Mẫu chứng chỉ sai logo hoặc sai điều kiện hoàn thành có thể làm ảnh hưởng uy tín toàn hệ thống.\n### Quy trình thao tác\n- Mở Chứng chỉ khi có quyền.\n- Chọn học viên và course đủ điều kiện.\n- Kiểm mẫu và dữ liệu hiển thị.\n- Cấp chứng chỉ hoặc chuyển chủ chuỗi/học vụ khi thiếu quyền mẫu.\n### Cạm bẫy thường gặp\nĐừng cấp chứng chỉ để làm hài lòng phụ huynh khi Điểm danh hoặc course completion chưa đủ. Một chứng chỉ sai thường khó sửa hơn một lời giải thích chậm vài giờ.\nQuyền cấp và quyền sửa mẫu tách nhau để chi nhánh vận hành nhanh nhưng vẫn bảo vệ chuẩn credential.",
            "en": "## Certificates and separate template permission\n\nOn the Certificates screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Certificates and separate template permission in the Certificates workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Certificates and separate template permission can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Certificates and separate template permission can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## Certificates 与模板权限分离\n\n在 Certificates 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Certificates 流程中的「Certificates 与模板权限分离」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。Certificates 与模板权限分离 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\nCertificates 与模板权限分离 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## Certificates และสิทธิ์ template แยกกัน\n\nในหน้าจอ Certificates ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น Certificates และสิทธิ์ template แยกกัน ใน workflow Certificates และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน Certificates และสิทธิ์ template แยกกัน อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน Certificates และสิทธิ์ template แยกกัน อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Certificates dan izin template terpisah\n\nDi layar Certificates, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Certificates dan izin template terpisah di alur Certificates dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Certificates dan izin template terpisah dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Certificates dan izin template terpisah dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Certificates dan kebenaran template berasingan\n\nDalam skrin Certificates, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Certificates dan kebenaran template berasingan dalam aliran Certificates dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Certificates dan kebenaran template berasingan boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Certificates dan kebenaran template berasingan boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin/certificates?capability=MANAGE_CERTIFICATES",
          "practiceLabel": {
            "vi": "Mở Chứng chỉ",
            "en": "Open Certificates",
            "zh": "打开 Certificates",
            "th": "เปิด Certificates",
            "id": "Buka Certificates",
            "ms": "Buka Certificates"
          },
          "durationSec": 420
        },
        {
          "slug": "partner-month-end-control-checklist",
          "title": {
            "vi": "Checklist kiểm soát cuối tháng",
            "en": "Month-end control checklist",
            "zh": "月末控制清单",
            "th": "Checklist ควบคุมสิ้นเดือน",
            "id": "Checklist kontrol akhir bulan",
            "ms": "Checklist kawalan akhir bulan"
          },
          "content": {
            "vi": "## danh sách kiểm tra kiểm soát cuối tháng\nCuối tháng là lúc quản lý chi nhánh gom các luồng vận hành thành một bức tranh sạch: lớp đang chạy, Điểm danh, Đăng ký, Hoá đơn, Doanh thu, payroll proposal, Đánh giá, Báo cáo và các quyền đang mở. danh sách kiểm tra cuối tháng giúp chủ chuỗi duyệt nhanh và giúp chi nhánh bước sang kỳ mới không mang nợ dữ liệu.\nHãy kiểm cả việc quyền có còn phù hợp không. Nhân sự đã nghỉ cần deactivate, payroll đã gửi cần chờ chủ chuỗi duyệt, bank account thay đổi cần đối soát, Thông báo quan trọng cần có lịch sử, Chứng chỉ cần khớp điều kiện hoàn thành. Thu hồi quyền chỉ chặn việc sau này, không xoá dấu vết đã phát sinh.\n### Quy trình thao tác\n- Mở Tổng quan cuối tháng và ghi kỳ kiểm soát.\n- Soát Điểm danh, Hoá đơn, Doanh thu và Đánh giá.\n- Kiểm các màn quyền-gated đang được chi nhánh dùng.\n- Gửi chủ chuỗi danh sách việc cần duyệt hoặc khoá trước kỳ mới.\n### Cạm bẫy thường gặp\nĐừng dọn dữ liệu bằng cách xoá hoặc sửa lịch sử cho đẹp số. Cuối tháng cần trung thực để tháng sau vận hành tốt hơn, không phải làm Tổng quan trông sạch tạm thời.\nMột kỳ tháng khép lại tốt là kỳ mà người khác có thể đọc lại và hiểu chi nhánh đã làm gì.",
            "en": "## Month-end control checklist\n\nOn the Dashboard screen, a branch manager should work only inside the signed-in branch scope. This lesson focuses on Month-end control checklist in the Dashboard workflow and explains how a branch manager should use that screen without leaving delegated scope. The safe habit is to confirm branch context, visible permissions, class or finance status, and the next responsible owner before saving.\n\nThis keeps registrations, classes, invoices, attendance, reports, and delegated services consistent with the root tenant. A mistake in Month-end control checklist can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark. If a menu is missing, request delegation from CENTER or COMPLEX instead of typing a guessed URL.\n\n### Detailed workflow\n\n- Open the named admin screen from the sidebar.\n- Check branch context and current filters.\n- Use only visible actions granted to this branch.\n- Save once, then refresh or reopen before retrying after an error.\n\n### Common trap\n\nA mistake in Month-end control checklist can affect branch records, parent communication, finance reconciliation, or root approval, so the action must stay visible and auditable in MoovPark.",
            "zh": "## 月末控制清单\n\n在 Dashboard 页面，分校管理者只能在当前登录分校范围内操作。本课聚焦 Dashboard 流程中的「月末控制清单」，说明分校管理者如何在授权范围内使用该页面。 安全习惯是先确认分校上下文、可见权限、班级或财务状态，以及下一位责任人。\n\n这样能让报名、班级、发票、考勤、报表和授权服务与 root tenant 保持一致。月末控制清单 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。 如果菜单缺失，应向 CENTER 或 COMPLEX 申请授权，不要猜 URL。\n\n### 详细操作\n\n- 从侧边栏打开指定 admin 页面。\n- 检查分校上下文和当前筛选。\n- 只使用该分校可见且已授权的操作。\n- 只保存一次；出错后先刷新或重开再重试。\n\n### 常见陷阱\n\n月末控制清单 出错会影响分校记录、家长沟通、财务对账或 root 审批，因此操作必须留在 MoovPark 内并可审计。",
            "th": "## Checklist ควบคุมสิ้นเดือน\n\nในหน้าจอ Dashboard ผู้จัดการสาขาต้องทำงานเฉพาะใน scope ของ branch ที่เข้าสู่ระบบ บทเรียนนี้เน้น Checklist ควบคุมสิ้นเดือน ใน workflow Dashboard และอธิบายวิธีที่ผู้จัดการสาขาใช้หน้าจอนี้โดยไม่ออกนอก scope ที่ได้รับมอบหมาย แนวทางปลอดภัยคือยืนยัน branch context สิทธิ์ที่เห็น สถานะชั้นหรือการเงิน และเจ้าของงานถัดไปก่อนบันทึก\n\nสิ่งนี้ทำให้ registrations, classes, invoices, attendance, reports และ delegated services ตรงกับ root tenant ความผิดพลาดใน Checklist ควบคุมสิ้นเดือน อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark หากเมนูหาย ให้ขอ delegation จาก CENTER หรือ COMPLEX แทนการเดา URL\n\n### ขั้นตอนละเอียด\n\n- เปิดหน้า admin ที่ระบุจาก sidebar\n- ตรวจ branch context และตัวกรองปัจจุบัน\n- ใช้เฉพาะ action ที่เห็นและได้รับสิทธิ์ของ branch นี้\n- บันทึกครั้งเดียว แล้ว refresh หรือเปิดใหม่ก่อนลองซ้ำหลัง error\n\n### กับดักที่พบบ่อย\n\nความผิดพลาดใน Checklist ควบคุมสิ้นเดือน อาจกระทบบันทึกสาขา การสื่อสารกับผู้ปกครอง การกระทบยอดการเงิน หรือการอนุมัติของ root ดังนั้น action ต้องเห็นได้และตรวจสอบได้ใน MoovPark",
            "id": "## Checklist kontrol akhir bulan\n\nDi layar Dashboard, manajer cabang harus bekerja hanya dalam scope branch yang sedang login. Pelajaran ini berfokus pada Checklist kontrol akhir bulan di alur Dashboard dan menjelaskan cara manajer cabang memakai layar itu tanpa keluar dari scope delegasi. Kebiasaan aman adalah memeriksa konteks cabang, izin yang terlihat, status kelas atau finansial, dan pemilik langkah berikutnya sebelum menyimpan.\n\nIni menjaga registrations, classes, invoices, attendance, reports, dan layanan delegasi tetap selaras dengan root tenant. Kesalahan pada Checklist kontrol akhir bulan dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark. Jika menu hilang, minta delegasi dari CENTER atau COMPLEX, bukan mengetik URL tebakan.\n\n### Alur rinci\n\n- Buka layar admin yang disebutkan dari sidebar.\n- Periksa konteks branch dan filter saat ini.\n- Gunakan hanya aksi terlihat yang diberikan ke cabang ini.\n- Simpan sekali, lalu refresh atau buka ulang sebelum mencoba lagi setelah error.\n\n### Jebakan umum\n\nKesalahan pada Checklist kontrol akhir bulan dapat memengaruhi catatan cabang, komunikasi orang tua, rekonsiliasi finansial, atau persetujuan root, jadi aksi harus terlihat dan dapat diaudit di MoovPark.",
            "ms": "## Checklist kawalan akhir bulan\n\nDalam skrin Dashboard, pengurus cawangan mesti bekerja hanya dalam skop branch yang sedang log masuk. Pelajaran ini berfokus pada Checklist kawalan akhir bulan dalam aliran Dashboard dan menerangkan cara pengurus cawangan menggunakan skrin itu tanpa keluar daripada skop pewakilan. Amalan selamat ialah menyemak konteks cawangan, kebenaran yang kelihatan, status kelas atau kewangan, dan pemilik langkah seterusnya sebelum menyimpan.\n\nIni memastikan registrations, classes, invoices, attendance, reports dan perkhidmatan delegasi sejajar dengan root tenant. Kesilapan pada Checklist kawalan akhir bulan boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark. Jika menu tiada, minta delegation daripada CENTER atau COMPLEX, bukan menaip URL tekaan.\n\n### Aliran terperinci\n\n- Buka skrin admin yang dinamakan daripada sidebar.\n- Semak konteks branch dan penapis semasa.\n- Gunakan hanya tindakan kelihatan yang diberi kepada cawangan ini.\n- Simpan sekali, kemudian refresh atau buka semula sebelum mencuba lagi selepas ralat.\n\n### Perangkap biasa\n\nKesilapan pada Checklist kawalan akhir bulan boleh menjejaskan rekod cawangan, komunikasi ibu bapa, rekonsiliasi kewangan atau kelulusan root, jadi tindakan mesti kelihatan dan boleh diaudit dalam MoovPark."
          },
          "practicePath": "/admin?checklist=month-end",
          "practiceLabel": {
            "vi": "Mở checklist cuối tháng",
            "en": "Open month-end checklist",
            "zh": "打开月结清单",
            "th": "เปิด checklist สิ้นเดือน",
            "id": "Buka checklist akhir bulan",
            "ms": "Buka checklist akhir bulan"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Chất lượng và chứng nhận: trong tình huống 1, lựa chọn an toàn nhất là gì?",
              "en": "Chất lượng và chứng nhận: in situation 1, what is the safest choice?",
              "zh": "Chất lượng và chứng nhận：情境 1 中最安全的选择是什么？",
              "th": "Chất lượng và chứng nhận: ในสถานการณ์ 1 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Chất lượng và chứng nhận: pada situasi 1, pilihan paling aman apa?",
              "ms": "Chất lượng và chứng nhận: dalam situasi 1, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đóng vòng Reviews bằng hành động follow-up rõ chủ sở hữu",
                  "en": "Close Reviews with owned follow-up actions",
                  "zh": "用明确负责人和跟进动作闭环 Reviews",
                  "th": "ปิด Reviews ด้วย action follow-up ที่มีเจ้าของ",
                  "id": "Tutup Reviews dengan aksi follow-up berpemilik",
                  "ms": "Tutup Reviews dengan tindakan follow-up berpemilik"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1 của Chất lượng và chứng nhận: Đóng vòng Reviews bằng hành động follow-up rõ chủ sở hữu là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 1 in Chất lượng và chứng nhận: Close Reviews with owned follow-up actions is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Chất lượng và chứng nhận 情境 1：用明确负责人和跟进动作闭环 Reviews 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 1 ของ Chất lượng và chứng nhận: ปิด Reviews ด้วย action follow-up ที่มีเจ้าของ ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 1 pada Chất lượng và chứng nhận: Tutup Reviews dengan aksi follow-up berpemilik benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 1 dalam Chất lượng và chứng nhận: Tutup Reviews dengan tindakan follow-up berpemilik betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Chất lượng và chứng nhận: trong tình huống 2, lựa chọn an toàn nhất là gì?",
              "en": "Chất lượng và chứng nhận: in situation 2, what is the safest choice?",
              "zh": "Chất lượng và chứng nhận：情境 2 中最安全的选择是什么？",
              "th": "Chất lượng và chứng nhận: ในสถานการณ์ 2 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Chất lượng và chứng nhận: pada situasi 2, pilihan paling aman apa?",
              "ms": "Chất lượng và chứng nhận: dalam situasi 2, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng Reports trong scope branch khi có MANAGE_REPORTS",
                  "en": "Use Reports inside branch scope with MANAGE_REPORTS",
                  "zh": "拥有 MANAGE_REPORTS 时在分校范围使用 Reports",
                  "th": "ใช้ Reports ใน scope branch เมื่อมี MANAGE_REPORTS",
                  "id": "Gunakan Reports dalam scope branch dengan MANAGE_REPORTS",
                  "ms": "Gunakan Reports dalam skop branch dengan MANAGE_REPORTS"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2 của Chất lượng và chứng nhận: Dùng Reports trong scope branch khi có MANAGE_REPORTS là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 2 in Chất lượng và chứng nhận: Use Reports inside branch scope with MANAGE_REPORTS is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Chất lượng và chứng nhận 情境 2：拥有 MANAGE_REPORTS 时在分校范围使用 Reports 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 2 ของ Chất lượng và chứng nhận: ใช้ Reports ใน scope branch เมื่อมี MANAGE_REPORTS ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 2 pada Chất lượng và chứng nhận: Gunakan Reports dalam scope branch dengan MANAGE_REPORTS benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 2 dalam Chất lượng và chứng nhận: Gunakan Reports dalam skop branch dengan MANAGE_REPORTS betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Chất lượng và chứng nhận: trong tình huống 3, lựa chọn an toàn nhất là gì?",
              "en": "Chất lượng và chứng nhận: in situation 3, what is the safest choice?",
              "zh": "Chất lượng và chứng nhận：情境 3 中最安全的选择是什么？",
              "th": "Chất lượng và chứng nhận: ในสถานการณ์ 3 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Chất lượng và chứng nhận: pada situasi 3, pilihan paling aman apa?",
              "ms": "Chất lượng và chứng nhận: dalam situasi 3, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Cấp Certificates khi đủ điều kiện và đúng quyền",
                  "en": "Issue Certificates only when eligible and permitted",
                  "zh": "满足条件且有权限时才发 Certificates",
                  "th": "ออก Certificates เมื่อผ่านเงื่อนไขและมีสิทธิ์",
                  "id": "Terbitkan Certificates hanya saat memenuhi syarat dan izin",
                  "ms": "Terbitkan Certificates hanya apabila layak dan berizin"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3 của Chất lượng và chứng nhận: Cấp Certificates khi đủ điều kiện và đúng quyền là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 3 in Chất lượng và chứng nhận: Issue Certificates only when eligible and permitted is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Chất lượng và chứng nhận 情境 3：满足条件且有权限时才发 Certificates 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 3 ของ Chất lượng và chứng nhận: ออก Certificates เมื่อผ่านเงื่อนไขและมีสิทธิ์ ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 3 pada Chất lượng và chứng nhận: Terbitkan Certificates hanya saat memenuhi syarat dan izin benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 3 dalam Chất lượng và chứng nhận: Terbitkan Certificates hanya apabila layak dan berizin betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Chất lượng và chứng nhận: trong tình huống 4, lựa chọn an toàn nhất là gì?",
              "en": "Chất lượng và chứng nhận: in situation 4, what is the safest choice?",
              "zh": "Chất lượng và chứng nhận：情境 4 中最安全的选择是什么？",
              "th": "Chất lượng và chứng nhận: ในสถานการณ์ 4 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Chất lượng và chứng nhận: pada situasi 4, pilihan paling aman apa?",
              "ms": "Chất lượng và chứng nhận: dalam situasi 4, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tách quyền cấp chứng chỉ và quyền sửa template",
                  "en": "Separate issuing certificates from editing templates",
                  "zh": "区分发证权限和模板编辑权限",
                  "th": "แยกสิทธิ์ออกใบรับรองกับแก้ template",
                  "id": "Pisahkan penerbitan sertifikat dari edit template",
                  "ms": "Pisahkan penerbitan sijil daripada edit template"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4 của Chất lượng và chứng nhận: Tách quyền cấp chứng chỉ và quyền sửa template là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 4 in Chất lượng và chứng nhận: Separate issuing certificates from editing templates is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Chất lượng và chứng nhận 情境 4：区分发证权限和模板编辑权限 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 4 ของ Chất lượng và chứng nhận: แยกสิทธิ์ออกใบรับรองกับแก้ template ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 4 pada Chất lượng và chứng nhận: Pisahkan penerbitan sertifikat dari edit template benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 4 dalam Chất lượng và chứng nhận: Pisahkan penerbitan sijil daripada edit template betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Chất lượng và chứng nhận: trong tình huống 5, lựa chọn an toàn nhất là gì?",
              "en": "Chất lượng và chứng nhận: in situation 5, what is the safest choice?",
              "zh": "Chất lượng và chứng nhận：情境 5 中最安全的选择是什么？",
              "th": "Chất lượng và chứng nhận: ในสถานการณ์ 5 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Chất lượng và chứng nhận: pada situasi 5, pilihan paling aman apa?",
              "ms": "Chất lượng và chứng nhận: dalam situasi 5, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Cuối tháng kiểm dữ liệu thay vì xoá lịch sử",
                  "en": "At month end, check data instead of deleting history",
                  "zh": "月末检查数据而不是删除历史",
                  "th": "สิ้นเดือนตรวจข้อมูลแทนการลบประวัติ",
                  "id": "Akhir bulan periksa data, bukan hapus riwayat",
                  "ms": "Akhir bulan semak data, bukan padam sejarah"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gõ URL trực tiếp để thử vượt quyền",
                  "en": "Type a direct URL to bypass permission",
                  "zh": "输入 URL 绕过权限",
                  "th": "พิมพ์ URL เพื่อข้ามสิทธิ์",
                  "id": "Mengetik URL untuk melewati izin",
                  "ms": "Menaip URL untuk memintas kebenaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5 của Chất lượng và chứng nhận: Cuối tháng kiểm dữ liệu thay vì xoá lịch sử là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 5 in Chất lượng và chứng nhận: At month end, check data instead of deleting history is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Chất lượng và chứng nhận 情境 5：月末检查数据而不是删除历史 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 5 ของ Chất lượng và chứng nhận: สิ้นเดือนตรวจข้อมูลแทนการลบประวัติ ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 5 pada Chất lượng và chứng nhận: Akhir bulan periksa data, bukan hapus riwayat benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 5 dalam Chất lượng và chứng nhận: Akhir bulan semak data, bukan padam sejarah betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          },
          {
            "question": {
              "vi": "Chất lượng và chứng nhận: trong tình huống 6, lựa chọn an toàn nhất là gì?",
              "en": "Chất lượng và chứng nhận: in situation 6, what is the safest choice?",
              "zh": "Chất lượng và chứng nhận：情境 6 中最安全的选择是什么？",
              "th": "Chất lượng và chứng nhận: ในสถานการณ์ 6 ตัวเลือกใดปลอดภัยที่สุด?",
              "id": "Chất lượng và chứng nhận: pada situasi 6, pilihan paling aman apa?",
              "ms": "Chất lượng và chứng nhận: dalam situasi 6, pilihan paling selamat apa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đối chiếu trạng thái trước khi lưu hoặc xác nhận",
                  "en": "Reconcile status before saving or confirming",
                  "zh": "保存或确认前先对账状态",
                  "th": "เทียบสถานะก่อนบันทึกหรือยืนยัน",
                  "id": "Cocokkan status sebelum menyimpan atau konfirmasi",
                  "ms": "Padankan status sebelum menyimpan atau mengesahkan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ghi file ngoài hệ thống rồi cập nhật sau",
                  "en": "Keep an outside spreadsheet and update later",
                  "zh": "先记在外部表格再更新",
                  "th": "จดนอกระบบแล้วค่อยอัปเดต",
                  "id": "Mencatat di sheet luar lalu update nanti",
                  "ms": "Merekod dalam sheet luar kemudian kemas kini"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá lịch sử cũ sau khi quyền bị thu hồi",
                  "en": "Delete old history after permission is revoked",
                  "zh": "权限收回后删除旧历史",
                  "th": "ลบประวัติเก่าหลังถูกถอนสิทธิ์",
                  "id": "Menghapus riwayat lama setelah izin dicabut",
                  "ms": "Memadam sejarah lama selepas kebenaran ditarik balik"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Mượn dữ liệu hoặc tài khoản của chi nhánh khác",
                  "en": "Borrow another branch's data or account",
                  "zh": "借用其他分校数据或账号",
                  "th": "ยืมข้อมูลหรือบัญชีของสาขาอื่น",
                  "id": "Meminjam data atau akun cabang lain",
                  "ms": "Meminjam data atau akaun cawangan lain"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6 của Chất lượng và chứng nhận: Đối chiếu trạng thái trước khi lưu hoặc xác nhận là đúng vì bám scope chi nhánh và dấu vết MoovPark; các lựa chọn còn lại hoặc vượt quyền, hoặc bỏ qua trạng thái, hoặc tạo dữ liệu ngoài hệ thống.",
              "en": "Situation 6 in Chất lượng và chứng nhận: Reconcile status before saving or confirming is correct because it follows branch scope and MoovPark audit trail; the other choices bypass permission, ignore status, or create outside records.",
              "zh": "Chất lượng và chứng nhận 情境 6：保存或确认前先对账状态 正确，因为它遵守分校范围和 MoovPark 审计痕迹；其他选项会越权、忽略状态或产生外部记录。",
              "th": "สถานการณ์ 6 ของ Chất lượng và chứng nhận: เทียบสถานะก่อนบันทึกหรือยืนยัน ถูกต้องเพราะยึด scope สาขาและ audit trail ของ MoovPark ตัวเลือกอื่นข้ามสิทธิ์ มองข้ามสถานะ หรือสร้างข้อมูลนอกระบบ",
              "id": "Situasi 6 pada Chất lượng và chứng nhận: Cocokkan status sebelum menyimpan atau konfirmasi benar karena mengikuti scope cabang dan audit trail MoovPark; pilihan lain melewati izin, mengabaikan status, atau membuat catatan luar.",
              "ms": "Situasi 6 dalam Chất lượng và chứng nhận: Padankan status sebelum menyimpan atau mengesahkan betul kerana mengikut skop cawangan dan audit trail MoovPark; pilihan lain memintas kebenaran, mengabaikan status atau mencipta rekod luar."
            }
          }
        ]
      }
    }
  ],
  "coverImageUrl": "https://storage.googleapis.com/moovpark-media/web/academy-banners/branch-management.webp"
};
