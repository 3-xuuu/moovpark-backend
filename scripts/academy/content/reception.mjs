export default {
    "role": "RECEPTION",
    "slug": "moovpark-for-reception",
    "title": {
        "vi": "MoovPark cho lễ tân",
        "en": "MoovPark for reception",
        "zh": "面向前台的 MoovPark",
        "th": "MoovPark สำหรับแผนกต้อนรับ",
        "id": "MoovPark untuk resepsionis",
        "ms": "MoovPark untuk penyambut tetamu"
    },
    "summary": {
        "vi": "Tiếp nhận khách, theo dõi đăng ký, hỗ trợ MoovPass và chuyển việc đúng người trong chi nhánh.",
        "en": "Receive leads, track registrations, support MoovPass, and hand work to the right branch owner.",
        "zh": "接待客户、跟踪报名、支持 MoovPass，并把事务转给分校内正确负责人。",
        "th": "รับลูกค้า ติดตาม registrations สนับสนุน MoovPass และส่งต่องานให้เจ้าของงานที่ถูกต้องในสาขา",
        "id": "Menerima prospek, melacak registrations, mendukung MoovPass, dan meneruskan pekerjaan ke pemilik yang tepat di cabang.",
        "ms": "Menerima prospek, menjejak registrations, menyokong MoovPass dan menyerahkan kerja kepada pemilik yang betul di cawangan."
    },
    "description": {
        "vi": "Khoá này hướng dẫn RECEPTION làm đúng phạm vi quầy: đọc dashboard, xử lý Inbox, tạo và kiểm hồ sơ học viên, theo dõi đăng ký, xác nhận thanh toán có chứng từ, hỗ trợ MoovPass/scan và chuyển việc ngoài quyền cho đúng người.",
        "en": "This course teaches RECEPTION users to work within front-desk scope: dashboard, Inbox, student profiles, registrations, payment proof, MoovPass/scan support, and proper escalation.",
        "zh": "本课程指导 RECEPTION 在前台范围内工作：dashboard、Inbox、学员档案、报名、付款凭证、MoovPass/扫码支持和正确升级处理。",
        "th": "คอร์สนี้สอน RECEPTION ทำงานใน scope เคาน์เตอร์: dashboard, Inbox, student profiles, registrations, payment proof, MoovPass/scan support และ escalation ที่ถูกต้อง",
        "id": "Kursus ini mengajarkan RECEPTION bekerja dalam scope front desk: dashboard, Inbox, profil siswa, registrations, bukti pembayaran, dukungan MoovPass/scan, dan eskalasi yang tepat.",
        "ms": "Kursus ini mengajar RECEPTION bekerja dalam skop front desk: dashboard, Inbox, profil pelajar, registrations, bukti bayaran, sokongan MoovPass/scan dan eskalasi yang betul."
    },
    "chapters": [
        {
            "slug": "reception-role-and-daily-rhythm",
            "title": {
                "vi": "Vai trò lễ tân và nhịp làm việc trong ngày",
                "en": "The receptionist role and the daily work rhythm",
                "zh": "前台角色与每日工作节奏",
                "th": "บทบาทพนักงานต้อนรับและจังหวะการทำงานประจำวัน",
                "id": "Peran resepsionis dan ritme kerja harian",
                "ms": "Peranan penyambut tetamu dan rentak kerja harian"
            },
            "lessons": [
                {
                    "slug": "reception-what-reception-owns",
                    "title": {
                        "vi": "Lễ tân sở hữu mảng nào",
                        "en": "What reception owns",
                        "zh": "前台负责哪些模块",
                        "th": "พนักงานต้อนรับดูแลส่วนใดบ้าง",
                        "id": "Apa yang menjadi tanggung jawab resepsionis",
                        "ms": "Apa yang diuruskan penyambut tetamu"
                    },
                    "content": {
                        "vi": "## Lễ tân sở hữu mảng nào\n\nMenu của RECEPTION chỉ gồm: **Dashboard, MoovPass, Students, Classes, Schedules, Registrations, Inbox**. Đây là 4 việc lễ tân làm hằng ngày: quản lý hồ sơ học viên, xử lý đăng ký mới, cấp/kiểm MoovPass tại cổng, và trả lời yêu cầu trong Inbox.\n\n### Vì sao chỉ chừng đó menu Hệ thống giới hạn menu theo vai trò để lễ tân không lạc vào màn hình không thuộc việc của mình. Nếu bạn không thấy một menu nào đó (ví dụ Programs, Invoices), đó không phải lỗi — đó là thiết kế.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Lễ tân sở hữu mảng nào\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin?role=reception`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## What reception owns\n\nThe RECEPTION menu only contains: **Dashboard, MoovPass, Students, Classes, Schedules, Registrations, Inbox**. These map to the four daily jobs: managing student records, processing new registrations, issuing/checking MoovPass at the gate, and answering Inbox requests.\n\n### Why only these menus The system limits menus by role so reception doesn't wander into screens outside the job. If a menu is missing (e.g. Programs, Invoices), that's by design, not a bug.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"What reception owns\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin?role=reception`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 前台负责哪些模块\n\n前台的菜单只包含：**仪表板、MoovPass、学员、班级、课表、报名、收件箱**。这对应前台每天的四件事：管理学员档案、处理新报名、在闸机处发放/查验 MoovPass、回复收件箱请求。\n\n### 为何只有这些菜单 系统按角色限制菜单，避免前台进入不属于自己职责的页面。如果你看不到某个菜单（例如项目管理、发票），那不是故障，而是有意设计。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「前台负责哪些模块」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin?role=reception`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## พนักงานต้อนรับดูแลส่วนใดบ้าง\n\nเมนูของ RECEPTION มีเพียง **แดชบอร์ด, MoovPass, นักเรียน, ชั้นเรียน, ตารางเรียน, การสมัคร, กล่องข้อความ** นี่คืองานประจำวัน 4 อย่างของพนักงานต้อนรับ ได้แก่ การจัดการข้อมูลนักเรียน การดำเนินการสมัครใหม่ การออก/ตรวจ MoovPass ที่ประตู และการตอบกล่องข้อความ\n\n### เหตุใดจึงมีเมนูเท่านี้ ระบบจำกัดเมนูตามบทบาทเพื่อไม่ให้พนักงานต้อนรับหลงเข้าไปในหน้าจอที่ไม่ใช่งานของตน หากคุณไม่เห็นเมนูบางอย่าง (เช่น โปรแกรม ใบแจ้งหนี้) นั่นไม่ใช่ข้อผิดพลาด แต่เป็นการออกแบบ\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"พนักงานต้อนรับดูแลส่วนใดบ้าง\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin?role=reception`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Apa yang menjadi tanggung jawab resepsionis\n\nMenu RECEPTION hanya berisi: **Dashboard, MoovPass, Siswa, Kelas, Jadwal, Pendaftaran, Inbox**. Ini adalah 4 pekerjaan harian resepsionis: mengelola data siswa, memproses pendaftaran baru, menerbitkan/memeriksa MoovPass di gerbang, dan menjawab permintaan di Inbox.\n\n### Mengapa hanya menu segitu Sistem membatasi menu berdasarkan peran agar resepsionis tidak masuk ke layar di luar tugasnya. Jika suatu menu tidak muncul (misalnya Program, Faktur), itu bukan bug — itu memang dirancang begitu.\n\n### Cek cepat\n\n- Buka Buka layar praktik.\n- Cocokkan \"Apa yang menjadi tanggung jawab resepsionis\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin?role=reception`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Apa yang diuruskan penyambut tetamu\n\nMenu RECEPTION hanya mengandungi: **Papan Pemuka, MoovPass, Pelajar, Kelas, Jadual, Pendaftaran, Peti Masuk**. Ini mewakili 4 tugas harian penyambut tetamu: mengurus rekod pelajar, memproses pendaftaran baharu, mengeluarkan/menyemak MoovPass di pintu pagar, dan menjawab permintaan di Peti Masuk.\n\n### Sebab hanya menu ini Sistem menghadkan menu mengikut peranan supaya penyambut tetamu tidak tersesat ke skrin di luar tugasnya. Jika sesuatu menu tiada (contohnya Program, Invois), itu bukan pepijat — ia memang direka begitu.\n\n### Semakan cepat\n\n- Buka Buka skrin latihan.\n- Padankan \"Apa yang diuruskan penyambut tetamu\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\nNota operasi: Laluan latihan pelajaran ini ialah `/admin?role=reception`; gunakan skrin itu untuk menyemak jejak, bukan fail luar."
                    },
                    "practicePath": "/admin?role=reception",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-daily-checklist",
                    "title": {
                        "vi": "Nhịp làm việc trong một buổi",
                        "en": "The work rhythm of a shift",
                        "zh": "一个班次的工作节奏",
                        "th": "จังหวะการทำงานในหนึ่งกะ",
                        "id": "Ritme kerja dalam satu shift",
                        "ms": "Rentak kerja dalam satu syif"
                    },
                    "content": {
                        "vi": "## Nhịp làm việc trong một buổi\n\nThứ tự việc nên làm mỗi khi vào ca:\n1. Mở **Inbox**, xem có yêu cầu tư vấn/đơn khách/đăng ký sự kiện mới không.\n2. Vào **Registrations**, xử lý các đăng ký đang chờ xác nhận thanh toán.\n3. Kiểm Scan History trong **MoovPass** để biết đêm/ca trước có sự cố quét cổng nào chưa giải quyết.\n4. Sẵn sàng đón khách vãng lai tại quầy.\n\n### Vì sao theo đúng thứ tự Inbox và Registrations là nơi phát sinh việc mới liên tục; nếu để dồn, phụ huynh chờ lâu và đăng ký có thể trôi qua giờ học đầu tiên mà vẫn chưa xác nhận.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Nhịp làm việc trong một buổi\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/inbox?queue=today`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## The work rhythm of a shift\n\nRecommended order at the start of a shift:\n1. Open **Inbox** and check for new consultation requests, guest orders, or event registrations.\n2. Go to **Registrations** and process pending payment confirmations.\n3. Check Scan History under **MoovPass** for any unresolved gate issues from the previous shift.\n4. Be ready to greet walk-in visitors at the counter.\n\n### Why this order matters Inbox and Registrations generate new work constantly; letting them pile up means parents wait longer, and a registration may reach its first class session still unconfirmed.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"The work rhythm of a shift\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/inbox?queue=today`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 一个班次的工作节奏\n\n开班时建议的顺序：1. 打开**收件箱**，查看是否有新的咨询请求、访客订单或活动报名。2. 前往**报名**，处理待确认付款的报名。3. 在 **MoovPass** 中查看扫描历史，确认上一班是否有未解决的闸机问题。4. 随时准备在前台接待到访客人。\n\n### 为何要按此顺序 收件箱和报名会持续产生新任务，一旦积压，家长等待时间变长，报名甚至可能到了第一节课仍未确认。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「一个班次的工作节奏」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/inbox?queue=today`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## จังหวะการทำงานในหนึ่งกะ\n\nลำดับที่แนะนำเมื่อเริ่มกะ:\n1. เปิด **กล่องข้อความ** ตรวจสอบคำขอปรึกษา คำสั่งซื้อของลูกค้าทั่วไป หรือการลงทะเบียนกิจกรรมใหม่\n2. ไปที่ **การสมัคร** จัดการรายการที่รอยืนยันการชำระเงิน\n3. ตรวจสอบประวัติการสแกนใน **MoovPass** ว่ามีปัญหาประตูที่ยังไม่แก้จากกะก่อนหรือไม่\n4. เตรียมพร้อมต้อนรับลูกค้าที่มาติดต่อที่เคาน์เตอร์\n\n### เหตุใดต้องเรียงลำดับนี้ กล่องข้อความและการสมัครเกิดงานใหม่ตลอดเวลา หากปล่อยค้าง ผู้ปกครองจะรอนานขึ้น และการสมัครอาจถึงคาบเรียนแรกโดยยังไม่ได้รับการยืนยัน\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"จังหวะการทำงานในหนึ่งกะ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/inbox?queue=today`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Ritme kerja dalam satu shift\n\nUrutan yang disarankan saat mulai shift:\n1. Buka **Inbox**, periksa apakah ada permintaan konsultasi, pesanan tamu, atau pendaftaran acara baru.\n2. Buka **Pendaftaran**, proses yang masih menunggu konfirmasi pembayaran.\n3. Periksa Riwayat Pemindaian di **MoovPass** untuk masalah gerbang yang belum terselesaikan dari shift sebelumnya.\n4. Siap menyambut pengunjung yang datang langsung ke meja depan.\n\n### Mengapa urutan ini penting Inbox dan Pendaftaran terus menghasilkan pekerjaan baru; jika dibiarkan menumpuk, orang tua menunggu lebih lama, dan pendaftaran bisa sampai ke sesi kelas pertama tanpa konfirmasi.",
                        "ms": "## Rentak kerja dalam satu syif\n\nSusunan yang disyorkan semasa memulakan syif:\n1. Buka **Peti Masuk**, semak permintaan runding, pesanan pelawat, atau pendaftaran acara baharu.\n2. Pergi ke **Pendaftaran**, proses yang menunggu pengesahan bayaran.\n3. Semak Sejarah Imbasan dalam **MoovPass** untuk sebarang isu pintu pagar yang belum selesai dari syif sebelumnya.\n4. Bersedia menyambut pelawat yang datang terus ke kaunter.\n\n### Sebab susunan ini penting Peti Masuk dan Pendaftaran sentiasa menjana kerja baharu; jika dibiarkan bertimbun, ibu bapa menunggu lebih lama, dan pendaftaran mungkin sampai ke sesi kelas pertama tanpa pengesahan."
                    },
                    "practicePath": "/admin/inbox?queue=today",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-what-reception-does-not-do",
                    "title": {
                        "vi": "Việc lễ tân KHÔNG làm",
                        "en": "What reception does NOT do",
                        "zh": "前台不做的事",
                        "th": "สิ่งที่พนักงานต้อนรับไม่ทำ",
                        "id": "Apa yang TIDAK dilakukan resepsionis",
                        "ms": "Apa yang TIDAK dilakukan penyambut tetamu"
                    },
                    "content": {
                        "vi": "## Việc lễ tân KHÔNG làm\n\nLễ tân **không** tạo Chương trình/Khoá học/Lớp mới, không sửa lịch dạy, không xem hoá đơn gói cước hay báo cáo tài chính, không tạo chứng chỉ. Những việc này thuộc ACADEMIC (dựng chương trình, lớp, lịch) hoặc ACCOUNTANT/chủ trung tâm (tài chính).\n\n### Vì sao phải phân tách rõ Mỗi vai trò chỉ thấy đúng menu của mình. Việc phân tách giúp tránh sai sót: lễ tân xử lý hàng trăm đăng ký mỗi tháng, không nên đồng thời chịu trách nhiệm cấu trúc học thuật hay số liệu tài chính vốn cần người khác kiểm soát.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Việc lễ tân KHÔNG làm\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin?boundary=reception`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## What reception does NOT do\n\nReception does **not** create new Programs/Courses/Classes, does not edit teaching schedules, cannot view subscription invoices or financial reports, and does not issue certificates. Those belong to ACADEMIC (programs, classes, schedules) or ACCOUNTANT/the center owner (finance).\n\n### Why the separation matters Each role only sees its own menu. Separation prevents mistakes: reception handles hundreds of registrations a month and shouldn't also own academic structure or financial figures that need a different control owner.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"What reception does NOT do\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin?boundary=reception`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 前台不做的事\n\n前台**不**创建新的项目/课程/班级，不修改教学课表，无法查看订阅套餐发票或财务报表，也不能签发证书。这些属于 ACADEMIC（项目、班级、课表）或 ACCOUNTANT/中心负责人（财务）。\n\n### 为何要如此划分 每个角色只能看到自己的菜单。这种划分能避免出错：前台每月处理数百个报名，不应同时负责需要另一套控制机制的学术结构或财务数据。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「前台不做的事」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin?boundary=reception`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## สิ่งที่พนักงานต้อนรับไม่ทำ\n\nพนักงานต้อนรับ **ไม่** สร้างโปรแกรม/คอร์ส/ชั้นเรียนใหม่ ไม่แก้ไขตารางสอน ไม่สามารถดูใบแจ้งหนี้แพ็กเกจสมาชิกหรือรายงานการเงิน และไม่ออกใบรับรอง สิ่งเหล่านี้เป็นของ ACADEMIC (โปรแกรม ชั้นเรียน ตารางเรียน) หรือ ACCOUNTANT/เจ้าของศูนย์ (การเงิน)\n\n### เหตุใดจึงต้องแยกให้ชัด แต่ละบทบาทเห็นเฉพาะเมนูของตนเอง การแยกนี้ช่วยลดข้อผิดพลาด พนักงานต้อนรับจัดการการสมัครหลายร้อยรายการต่อเดือน จึงไม่ควรรับผิดชอบโครงสร้างวิชาการหรือตัวเลขการเงินที่ต้องมีผู้ควบคุมต่างหาก\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"สิ่งที่พนักงานต้อนรับไม่ทำ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin?boundary=reception`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Apa yang TIDAK dilakukan resepsionis\n\nResepsionis **tidak** membuat Program/Kursus/Kelas baru, tidak mengedit jadwal mengajar, tidak dapat melihat faktur langganan paket atau laporan keuangan, dan tidak menerbitkan sertifikat. Hal-hal itu milik ACADEMIC (program, kelas, jadwal) atau ACCOUNTANT/pemilik pusat (keuangan).\n\n### Mengapa pemisahan ini penting Setiap peran hanya melihat menunya sendiri. Pemisahan ini mencegah kesalahan: resepsionis menangani ratusan pendaftaran per bulan dan sebaiknya tidak sekaligus bertanggung jawab atas struktur akademik atau angka keuangan yang butuh pengawas berbeda.",
                        "ms": "## Apa yang TIDAK dilakukan penyambut tetamu\n\nPenyambut tetamu **tidak** mencipta Program/Kursus/Kelas baharu, tidak mengedit jadual mengajar, tidak dapat melihat invois pakej langganan atau laporan kewangan, dan tidak mengeluarkan sijil. Perkara ini adalah milik ACADEMIC (program, kelas, jadual) atau ACCOUNTANT/pemilik pusat (kewangan).\n\n### Sebab pemisahan ini penting Setiap peranan hanya melihat menunya sendiri. Pemisahan ini mengelakkan kesilapan: penyambut tetamu mengendalikan ratusan pendaftaran sebulan dan tidak sepatutnya turut bertanggungjawab ke atas struktur akademik atau angka kewangan yang memerlukan pengawal berbeza."
                    },
                    "practicePath": "/admin?boundary=reception",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-escalation-basics",
                    "title": {
                        "vi": "Khi nào phải chuyển việc",
                        "en": "When to escalate",
                        "zh": "何时应转交",
                        "th": "เมื่อใดควรส่งต่องาน",
                        "id": "Kapan harus eskalasi",
                        "ms": "Bila perlu eskalasi"
                    },
                    "content": {
                        "vi": "## Khi nào phải chuyển việc\n\nKhi phụ huynh hỏi điều ngoài quyền của lễ tân (ví dụ muốn đổi ngày học trong tuần, muốn xuất hoá đơn VAT), đừng cố tự xử lý. Ghi lại yêu cầu ngay trong **Inbox** hoặc ghi chú tại bản ghi **Registrations** liên quan, rồi báo đúng người: ACADEMIC cho việc học thuật/lịch, ACCOUNTANT hoặc chủ trung tâm cho việc tài chính.\n\n### Vì sao không nên tự quyết Nếu tự đổi lịch hay tự hứa hoàn tiền mà không có thẩm quyền, dữ liệu hệ thống sẽ lệch với thực tế đã hứa với phụ huynh, gây khó xử lý về sau.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Khi nào phải chuyển việc\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/inbox?handoff=1`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## When to escalate\n\nWhen a parent asks about something outside reception's scope (e.g. changing weekly class days, requesting a VAT invoice), don't try to handle it alone. Log the request right away in **Inbox** or as a note on the related **Registrations** record, then route it to the right person: ACADEMIC for academic/schedule matters, ACCOUNTANT or the center owner for finance.\n\n### Why not decide it yourself Making schedule changes or refund promises without authority creates a mismatch between the system and what was promised to the parent, which is hard to untangle later.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"When to escalate\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/inbox?handoff=1`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 何时应转交\n\n当家长询问超出前台权限的事项（例如想调整每周上课日、想开具增值税发票）时，不要自行处理。立即在**收件箱**中记录该请求，或在相关**报名**记录中添加备注，然后转交给正确的人：学术/课表问题给 ACADEMIC，财务问题给 ACCOUNTANT 或中心负责人。\n\n### 为何不应自行决定 若在无权限的情况下自行更改课表或承诺退款，系统数据将与对家长的承诺不一致，日后难以处理。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「何时应转交」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/inbox?handoff=1`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## เมื่อใดควรส่งต่องาน\n\nเมื่อผู้ปกครองถามเรื่องที่อยู่นอกเหนืออำนาจของพนักงานต้อนรับ (เช่น ต้องการเปลี่ยนวันเรียนประจำสัปดาห์ หรือขอใบกำกับภาษี) อย่าพยายามจัดการเอง ให้บันทึกคำขอทันทีใน **กล่องข้อความ** หรือเป็นบันทึกในรายการ **การสมัคร** ที่เกี่ยวข้อง แล้วส่งต่อให้ถูกคน: ACADEMIC สำหรับเรื่องวิชาการ/ตารางเรียน ACCOUNTANT หรือเจ้าของศูนย์สำหรับเรื่องการเงิน\n\n### เหตุใดจึงไม่ควรตัดสินใจเอง หากเปลี่ยนตารางเรียนหรือสัญญาคืนเงินโดยไม่มีอำนาจ ข้อมูลในระบบจะไม่ตรงกับสิ่งที่สัญญากับผู้ปกครอง ทำให้แก้ไขภายหลังยาก\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"เมื่อใดควรส่งต่องาน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/inbox?handoff=1`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Kapan harus eskalasi\n\nSaat orang tua bertanya hal di luar wewenang resepsionis (misalnya ingin mengubah hari kelas mingguan, meminta faktur PPN), jangan mencoba menanganinya sendiri. Segera catat permintaan itu di **Inbox** atau sebagai catatan pada data **Pendaftaran** terkait, lalu teruskan ke orang yang tepat: ACADEMIC untuk urusan akademik/jadwal, ACCOUNTANT atau pemilik pusat untuk keuangan.\n\n### Mengapa jangan memutuskan sendiri Mengubah jadwal atau menjanjikan pengembalian dana tanpa wewenang membuat data sistem tidak sesuai dengan apa yang dijanjikan ke orang tua, yang sulit diurai kemudian.",
                        "ms": "## Bila perlu eskalasi\n\nApabila ibu bapa bertanya perkara di luar kuasa penyambut tetamu (contohnya mahu menukar hari kelas mingguan, mahu invois VAT), jangan cuba uruskan sendiri. Catat permintaan itu segera dalam **Peti Masuk** atau sebagai nota pada rekod **Pendaftaran** berkaitan, kemudian salurkan kepada orang yang betul: ACADEMIC untuk hal akademik/jadual, ACCOUNTANT atau pemilik pusat untuk kewangan.\n\n### Sebab tidak sepatutnya buat keputusan sendiri Menukar jadual atau menjanjikan bayaran balik tanpa kuasa menyebabkan data sistem tidak sepadan dengan apa yang dijanjikan kepada ibu bapa, yang sukar diselesaikan kemudian."
                    },
                    "practicePath": "/admin/inbox?handoff=1",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Menu của RECEPTION gồm những mục nào?",
                            "en": "What does the RECEPTION menu contain?",
                            "zh": "RECEPTION 的菜单包含哪些项目？",
                            "th": "เมนูของ RECEPTION มีรายการใดบ้าง?",
                            "id": "Apa saja isi menu RECEPTION?",
                            "ms": "Apakah kandungan menu RECEPTION?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Dashboard, MoovPass, Students, Classes, Schedules, Registrations, Inbox",
                                    "en": "Dashboard, MoovPass, Students, Classes, Schedules, Registrations, Inbox",
                                    "zh": "仪表板、MoovPass、学员、班级、课表、报名、收件箱",
                                    "th": "แดชบอร์ด, MoovPass, นักเรียน, ชั้นเรียน, ตารางเรียน, การสมัคร, กล่องข้อความ",
                                    "id": "Dashboard, MoovPass, Siswa, Kelas, Jadwal, Pendaftaran, Inbox",
                                    "ms": "Papan Pemuka, MoovPass, Pelajar, Kelas, Jadual, Pendaftaran, Peti Masuk"
                                },
                                "correct": true
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Programs, Courses, Payroll, Reports",
                                    "en": "Programs, Courses, Payroll, Reports",
                                    "zh": "项目、课程、薪资、报表",
                                    "th": "โปรแกรม, คอร์ส, เงินเดือน, รายงาน",
                                    "id": "Program, Kursus, Penggajian, Laporan",
                                    "ms": "Program, Kursus, Penggajian, Laporan"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Invoices, Certificates, Subscription",
                                    "en": "Invoices, Certificates, Subscription",
                                    "zh": "发票、证书、订阅",
                                    "th": "ใบแจ้งหนี้, ใบรับรอง, การสมัครสมาชิก",
                                    "id": "Faktur, Sertifikat, Langganan",
                                    "ms": "Invois, Sijil, Langganan"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Bank Accounts, Recruitment, Notifications",
                                    "en": "Bank Accounts, Recruitment, Notifications",
                                    "zh": "银行账户、招聘、通知",
                                    "th": "บัญชีธนาคาร, การสรรหา, การแจ้งเตือน",
                                    "id": "Rekening Bank, Rekrutmen, Notifikasi",
                                    "ms": "Akaun Bank, Pengambilan, Pemberitahuan"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Menu RECEPTION chỉ gồm 7 mục vận hành hằng ngày: Dashboard, MoovPass, Students, Classes, Schedules, Registrations, Inbox.",
                            "en": "The RECEPTION menu has only these 7 daily-operations items: Dashboard, MoovPass, Students, Classes, Schedules, Registrations, Inbox.",
                            "zh": "RECEPTION 菜单仅包含以下 7 个日常运营项目：仪表板、MoovPass、学员、班级、课表、报名、收件箱。",
                            "th": "เมนู RECEPTION มีเพียง 7 รายการสำหรับงานประจำวัน ได้แก่ แดชบอร์ด, MoovPass, นักเรียน, ชั้นเรียน, ตารางเรียน, การสมัคร, กล่องข้อความ",
                            "id": "Menu RECEPTION hanya berisi 7 item operasional harian: Dashboard, MoovPass, Siswa, Kelas, Jadwal, Pendaftaran, Inbox.",
                            "ms": "Menu RECEPTION hanya mengandungi 7 item operasi harian: Papan Pemuka, MoovPass, Pelajar, Kelas, Jadual, Pendaftaran, Peti Masuk."
                        }
                    },
                    {
                        "question": {
                            "vi": "Vì sao lễ tân không thấy menu Programs?",
                            "en": "Why doesn't reception see the Programs menu?",
                            "zh": "为何前台看不到项目管理菜单？",
                            "th": "เหตุใดพนักงานต้อนรับจึงไม่เห็นเมนูโปรแกรม?",
                            "id": "Mengapa resepsionis tidak melihat menu Program?",
                            "ms": "Sebab penyambut tetamu tidak melihat menu Program?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Vì hệ thống bị lỗi",
                                    "en": "Because the system is broken",
                                    "zh": "因为系统出错了",
                                    "th": "เพราะระบบขัดข้อง",
                                    "id": "Karena sistemnya rusak",
                                    "ms": "Kerana sistem rosak"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Vì hệ thống giới hạn menu theo vai trò, đó là thiết kế có chủ đích",
                                    "en": "Because the system limits menus by role — it's intentional design",
                                    "zh": "因为系统按角色限制菜单，这是有意的设计",
                                    "th": "เพราะระบบจำกัดเมนูตามบทบาท เป็นการออกแบบที่ตั้งใจ",
                                    "id": "Karena sistem membatasi menu berdasarkan peran — itu memang dirancang begitu",
                                    "ms": "Kerana sistem menghadkan menu mengikut peranan — ia direka dengan sengaja"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Vì lễ tân chưa đăng nhập đúng cách",
                                    "en": "Because reception hasn't logged in properly",
                                    "zh": "因为前台没有正确登录",
                                    "th": "เพราะพนักงานต้อนรับยังเข้าสู่ระบบไม่ถูกต้อง",
                                    "id": "Karena resepsionis belum login dengan benar",
                                    "ms": "Kerana penyambut tetamu belum log masuk dengan betul"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Vì Programs đã bị xoá khỏi hệ thống",
                                    "en": "Because Programs was removed from the system",
                                    "zh": "因为项目管理模块已从系统中移除",
                                    "th": "เพราะโปรแกรมถูกลบออกจากระบบแล้ว",
                                    "id": "Karena Program sudah dihapus dari sistem",
                                    "ms": "Kerana Program telah dibuang daripada sistem"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Hệ thống giới hạn menu theo vai trò để mỗi người chỉ thấy đúng việc của mình, không phải lỗi kỹ thuật.",
                            "en": "The system limits menus by role so each person only sees their own job — not a technical error.",
                            "zh": "系统按角色限制菜单，让每个人只看到自己的工作范围，这不是技术故障。",
                            "th": "ระบบจำกัดเมนูตามบทบาทเพื่อให้แต่ละคนเห็นเฉพาะงานของตน ไม่ใช่ข้อผิดพลาดทางเทคนิค",
                            "id": "Sistem membatasi menu berdasarkan peran agar setiap orang hanya melihat tugasnya sendiri — bukan kesalahan teknis.",
                            "ms": "Sistem menghadkan menu mengikut peranan supaya setiap orang hanya melihat tugasnya sendiri — bukan ralat teknikal."
                        }
                    },
                    {
                        "question": {
                            "vi": "Thứ tự việc nên làm đầu ca là gì?",
                            "en": "What's the right order of tasks at the start of a shift?",
                            "zh": "开班时应遵循的正确顺序是什么？",
                            "th": "ลำดับงานที่ควรทำเมื่อเริ่มกะคืออะไร?",
                            "id": "Apa urutan tugas yang benar di awal shift?",
                            "ms": "Apakah susunan tugas yang betul pada awal syif?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Đón khách trước, kiểm Inbox sau cùng ngày",
                                    "en": "Greet visitors first, check Inbox at the end of the day",
                                    "zh": "先接待访客，收件箱留到当天最后",
                                    "th": "ต้อนรับลูกค้าก่อน แล้วค่อยตรวจกล่องข้อความตอนสิ้นวัน",
                                    "id": "Menyambut pengunjung dulu, cek Inbox di akhir hari",
                                    "ms": "Menyambut pelawat dahulu, semak Peti Masuk pada akhir hari"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Kiểm Inbox → xử lý Registrations chờ xác nhận → kiểm Scan History → đón khách",
                                    "en": "Check Inbox → process pending Registrations → check Scan History → greet visitors",
                                    "zh": "查收件箱 → 处理待确认报名 → 查扫描历史 → 接待访客",
                                    "th": "ตรวจกล่องข้อความ → จัดการการสมัครที่รอยืนยัน → ตรวจประวัติการสแกน → ต้อนรับลูกค้า",
                                    "id": "Cek Inbox → proses Pendaftaran yang tertunda → cek Riwayat Pemindaian → sambut pengunjung",
                                    "ms": "Semak Peti Masuk → proses Pendaftaran yang tertangguh → semak Sejarah Imbasan → sambut pelawat"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Chỉ cần đón khách, các việc khác không quan trọng",
                                    "en": "Just greet visitors — other tasks don't matter",
                                    "zh": "只需接待访客，其他事项不重要",
                                    "th": "แค่ต้อนรับลูกค้าก็พอ งานอื่นไม่สำคัญ",
                                    "id": "Cukup menyambut pengunjung — tugas lain tidak penting",
                                    "ms": "Cukup menyambut pelawat — tugas lain tidak penting"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Xử lý Registrations trước khi mở Inbox",
                                    "en": "Process Registrations before ever opening Inbox",
                                    "zh": "在打开收件箱之前先处理报名",
                                    "th": "จัดการการสมัครก่อนเปิดกล่องข้อความ",
                                    "id": "Proses Pendaftaran sebelum membuka Inbox",
                                    "ms": "Proses Pendaftaran sebelum membuka Peti Masuk"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Inbox và Registrations phát sinh việc liên tục; để dồn sẽ làm phụ huynh chờ lâu và đăng ký trôi qua buổi học đầu mà chưa xác nhận.",
                            "en": "Inbox and Registrations generate work constantly; letting them pile up makes parents wait longer and a registration may reach its first session unconfirmed.",
                            "zh": "收件箱和报名会持续产生新任务，积压会导致家长等待更久，报名甚至可能到了第一节课仍未确认。",
                            "th": "กล่องข้อความและการสมัครเกิดงานใหม่ตลอดเวลา หากปล่อยค้างจะทำให้ผู้ปกครองรอนานขึ้นและการสมัครอาจถึงคาบเรียนแรกโดยยังไม่ยืนยัน",
                            "id": "Inbox dan Pendaftaran terus menghasilkan pekerjaan baru; jika dibiarkan menumpuk, orang tua menunggu lebih lama dan pendaftaran bisa sampai sesi pertama tanpa konfirmasi.",
                            "ms": "Peti Masuk dan Pendaftaran sentiasa menjana kerja baharu; jika dibiarkan bertimbun, ibu bapa menunggu lebih lama dan pendaftaran mungkin sampai sesi pertama tanpa pengesahan."
                        }
                    },
                    {
                        "question": {
                            "vi": "Việc nào KHÔNG thuộc lễ tân? (chọn tất cả đáp án đúng)",
                            "en": "Which tasks are NOT reception's job? (select all correct answers)",
                            "zh": "以下哪些不属于前台的工作？（选择所有正确答案）",
                            "th": "งานใดไม่ใช่หน้าที่ของพนักงานต้อนรับ? (เลือกคำตอบที่ถูกทั้งหมด)",
                            "id": "Tugas mana yang BUKAN pekerjaan resepsionis? (pilih semua jawaban benar)",
                            "ms": "Tugas manakah BUKAN kerja penyambut tetamu? (pilih semua jawapan betul)"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Tạo Chương trình/Khoá học/Lớp mới",
                                    "en": "Creating new Programs/Courses/Classes",
                                    "zh": "创建新的项目/课程/班级",
                                    "th": "สร้างโปรแกรม/คอร์ส/ชั้นเรียนใหม่",
                                    "id": "Membuat Program/Kursus/Kelas baru",
                                    "ms": "Mencipta Program/Kursus/Kelas baharu"
                                },
                                "correct": true
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Xem báo cáo tài chính/hoá đơn gói cước",
                                    "en": "Viewing financial reports/subscription invoices",
                                    "zh": "查看财务报表/订阅套餐发票",
                                    "th": "ดูรายงานการเงิน/ใบแจ้งหนี้แพ็กเกจสมาชิก",
                                    "id": "Melihat laporan keuangan/faktur langganan",
                                    "ms": "Melihat laporan kewangan/invois langganan"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Tạo hồ sơ học viên mới trong Students",
                                    "en": "Creating a new student profile in Students",
                                    "zh": "在学员中创建新学员档案",
                                    "th": "สร้างข้อมูลนักเรียนใหม่ใน นักเรียน",
                                    "id": "Membuat profil siswa baru di Siswa",
                                    "ms": "Mencipta profil pelajar baharu dalam Pelajar"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Xác nhận thanh toán một đăng ký",
                                    "en": "Confirming payment on a registration",
                                    "zh": "确认某个报名的付款",
                                    "th": "ยืนยันการชำระเงินของการสมัคร",
                                    "id": "Mengonfirmasi pembayaran suatu pendaftaran",
                                    "ms": "Mengesahkan bayaran sesuatu pendaftaran"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Dựng chương trình/lớp thuộc ACADEMIC, xem tài chính thuộc ACCOUNTANT/CENTER — cả hai đều ngoài quyền RECEPTION.",
                            "en": "Building programs/classes belongs to ACADEMIC, viewing finance belongs to ACCOUNTANT/CENTER — both are outside RECEPTION's scope.",
                            "zh": "构建项目/班级属于 ACADEMIC，查看财务属于 ACCOUNTANT/CENTER——两者都超出 RECEPTION 的权限范围。",
                            "th": "การสร้างโปรแกรม/ชั้นเรียนเป็นของ ACADEMIC การดูการเงินเป็นของ ACCOUNTANT/CENTER — ทั้งสองอย่างอยู่นอกขอบเขตของ RECEPTION",
                            "id": "Membangun program/kelas adalah tugas ACADEMIC, melihat keuangan adalah tugas ACCOUNTANT/CENTER — keduanya di luar cakupan RECEPTION.",
                            "ms": "Membina program/kelas adalah tugas ACADEMIC, melihat kewangan adalah tugas ACCOUNTANT/CENTER — kedua-duanya di luar skop RECEPTION."
                        }
                    },
                    {
                        "question": {
                            "vi": "Khi phụ huynh hỏi điều ngoài quyền, lễ tân nên làm gì?",
                            "en": "What should reception do when a parent asks something outside its scope?",
                            "zh": "当家长询问超出权限的事项时，前台应该怎么做？",
                            "th": "เมื่อผู้ปกครองถามเรื่องที่อยู่นอกเหนืออำนาจ พนักงานต้อนรับควรทำอย่างไร?",
                            "id": "Apa yang harus dilakukan resepsionis saat orang tua bertanya hal di luar wewenangnya?",
                            "ms": "Apakah yang perlu dilakukan penyambut tetamu apabila ibu bapa bertanya perkara di luar kuasanya?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Tự hứa với phụ huynh rồi tính sau",
                                    "en": "Make a promise to the parent and figure it out later",
                                    "zh": "先答应家长，之后再说",
                                    "th": "รับปากผู้ปกครองไปก่อนแล้วค่อยคิด",
                                    "id": "Berjanji dulu ke orang tua lalu dipikirkan nanti",
                                    "ms": "Berjanji dahulu kepada ibu bapa kemudian fikir kemudian"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Ghi lại yêu cầu trong Inbox/ghi chú Registrations rồi báo đúng người phụ trách",
                                    "en": "Log the request in Inbox/a Registrations note, then notify the right person",
                                    "zh": "在收件箱/报名备注中记录请求，然后通知正确负责人",
                                    "th": "บันทึกคำขอในกล่องข้อความ/บันทึกการสมัคร แล้วแจ้งผู้รับผิดชอบที่ถูกต้อง",
                                    "id": "Catat permintaan di Inbox/catatan Pendaftaran, lalu beri tahu orang yang tepat",
                                    "ms": "Catat permintaan dalam Peti Masuk/nota Pendaftaran, kemudian maklumkan orang yang betul"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Bỏ qua vì không thuộc việc của mình",
                                    "en": "Ignore it since it's not their job",
                                    "zh": "因为不属于自己的职责而忽略",
                                    "th": "เพิกเฉยเพราะไม่ใช่งานของตน",
                                    "id": "Mengabaikannya karena bukan tugasnya",
                                    "ms": "Mengabaikannya kerana bukan tugasnya"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Tự đổi lịch học trong hệ thống cho phụ huynh",
                                    "en": "Change the class schedule in the system for the parent themselves",
                                    "zh": "自行在系统中为家长更改课表",
                                    "th": "เปลี่ยนตารางเรียนในระบบให้ผู้ปกครองเอง",
                                    "id": "Mengubah jadwal kelas di sistem sendiri untuk orang tua",
                                    "ms": "Menukar jadual kelas dalam sistem sendiri untuk ibu bapa"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Tự quyết định ngoài thẩm quyền làm dữ liệu hệ thống lệch với điều đã hứa với phụ huynh — luôn ghi lại và chuyển đúng người.",
                            "en": "Deciding outside your authority creates a mismatch between system data and what was promised — always log it and route it correctly.",
                            "zh": "在权限之外自行决定会使系统数据与对家长的承诺不符——务必记录并转交给正确的人。",
                            "th": "การตัดสินใจนอกอำนาจทำให้ข้อมูลระบบไม่ตรงกับสิ่งที่สัญญากับผู้ปกครอง — ต้องบันทึกและส่งต่อให้ถูกคนเสมอ",
                            "id": "Memutuskan di luar wewenang membuat data sistem tidak sesuai dengan yang dijanjikan ke orang tua — selalu catat dan teruskan ke orang yang tepat.",
                            "ms": "Membuat keputusan di luar kuasa menyebabkan data sistem tidak sepadan dengan apa yang dijanjikan kepada ibu bapa — sentiasa catat dan salurkan kepada orang yang betul."
                        }
                    },
                    {
                        "question": {
                            "vi": "Điều nào đúng về vai trò RECEPTION?",
                            "en": "Which statement about the RECEPTION role is correct?",
                            "zh": "关于 RECEPTION 角色，以下哪项正确？",
                            "th": "ข้อใดถูกต้องเกี่ยวกับบทบาท RECEPTION?",
                            "id": "Pernyataan mana yang benar tentang peran RECEPTION?",
                            "ms": "Pernyataan manakah betul tentang peranan RECEPTION?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "RECEPTION có quyền như ACADEMIC nhưng menu bị ẩn bớt",
                                    "en": "RECEPTION has the same rights as ACADEMIC but with a hidden menu",
                                    "zh": "RECEPTION 拥有与 ACADEMIC 相同的权限，只是菜单被隐藏",
                                    "th": "RECEPTION มีสิทธิ์เหมือน ACADEMIC แต่ซ่อนเมนูบางส่วน",
                                    "id": "RECEPTION memiliki hak yang sama dengan ACADEMIC tapi menunya disembunyikan",
                                    "ms": "RECEPTION mempunyai hak yang sama dengan ACADEMIC tetapi menunya disembunyikan"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "RECEPTION là vai trò nhân viên dùng nhiều nhất tại một trung tâm, tập trung vào học viên/đăng ký/MoovPass/Inbox",
                                    "en": "RECEPTION is the most-used staff role at a center, focused on students/registrations/MoovPass/Inbox",
                                    "zh": "RECEPTION 是中心使用最频繁的员工角色，专注于学员/报名/MoovPass/收件箱",
                                    "th": "RECEPTION เป็นบทบาทพนักงานที่ใช้งานมากที่สุดในศูนย์ เน้นที่นักเรียน/การสมัคร/MoovPass/กล่องข้อความ",
                                    "id": "RECEPTION adalah peran staf yang paling banyak digunakan di sebuah pusat, berfokus pada siswa/pendaftaran/MoovPass/Inbox",
                                    "ms": "RECEPTION ialah peranan kakitangan yang paling banyak digunakan di sebuah pusat, tertumpu kepada pelajar/pendaftaran/MoovPass/Peti Masuk"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "RECEPTION có thể tự cấp quyền cho mình khi cần",
                                    "en": "RECEPTION can grant itself extra permissions when needed",
                                    "zh": "RECEPTION 在需要时可以自行授予权限",
                                    "th": "RECEPTION สามารถให้สิทธิ์ตัวเองได้เมื่อจำเป็น",
                                    "id": "RECEPTION dapat memberikan izin ke dirinya sendiri saat diperlukan",
                                    "ms": "RECEPTION boleh memberikan kebenaran kepada dirinya sendiri apabila perlu"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "RECEPTION chỉ tồn tại ở Complex, không có ở Center",
                                    "en": "RECEPTION only exists at Complex, not at Center",
                                    "zh": "RECEPTION 只存在于 Complex，不存在于 Center",
                                    "th": "RECEPTION มีอยู่เฉพาะใน Complex ไม่มีใน Center",
                                    "id": "RECEPTION hanya ada di Complex, tidak ada di Center",
                                    "ms": "RECEPTION hanya wujud di Complex, tiada di Center"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "RECEPTION là StaffRole trong Java enum, là vai trò dùng nhiều nhất ở một trung tâm, phạm vi công việc tập trung vào 4 mảng: học viên, đăng ký, MoovPass, Inbox.",
                            "en": "RECEPTION is a StaffRole in the Java enum and the most-used role at a center, with scope focused on 4 areas: students, registrations, MoovPass, Inbox.",
                            "zh": "RECEPTION 是 Java 枚举中的 StaffRole，是中心中使用最多的角色，工作范围集中在 4 个方面：学员、报名、MoovPass、收件箱。",
                            "th": "RECEPTION เป็น StaffRole ใน Java enum เป็นบทบาทที่ใช้งานมากที่สุดในศูนย์ ขอบเขตงานเน้น 4 ด้าน ได้แก่ นักเรียน การสมัคร MoovPass กล่องข้อความ",
                            "id": "RECEPTION adalah StaffRole dalam enum Java, peran yang paling banyak digunakan di sebuah pusat, cakupan kerjanya fokus pada 4 area: siswa, pendaftaran, MoovPass, Inbox.",
                            "ms": "RECEPTION ialah StaffRole dalam enum Java, peranan paling banyak digunakan di sebuah pusat, skop kerjanya tertumpu pada 4 bidang: pelajar, pendaftaran, MoovPass, Peti Masuk."
                        }
                    }
                ]
            }
        },
        {
            "slug": "reception-students-and-parents",
            "title": {
                "vi": "Hồ sơ học viên và phụ huynh",
                "en": "Student and parent records",
                "zh": "学员与家长档案",
                "th": "ข้อมูลนักเรียนและผู้ปกครอง",
                "id": "Data siswa dan orang tua",
                "ms": "Rekod pelajar dan ibu bapa"
            },
            "lessons": [
                {
                    "slug": "reception-create-student-profile",
                    "title": {
                        "vi": "Tạo hồ sơ học viên và phụ huynh",
                        "en": "Creating student and parent profiles",
                        "zh": "创建学员与家长档案",
                        "th": "การสร้างข้อมูลนักเรียนและผู้ปกครอง",
                        "id": "Membuat profil siswa dan orang tua",
                        "ms": "Mencipta profil pelajar dan ibu bapa"
                    },
                    "content": {
                        "vi": "## Tạo hồ sơ học viên và phụ huynh\n\nTạo mới tại **Students**: nhập thông tin học viên (họ tên, ngày sinh) và thông tin phụ huynh (họ tên, số điện thoại, **email**). Email phụ huynh là trường quan trọng nhất — nó là khoá để hệ thống nhận diện phụ huynh khi có nhiều con học tại trung tâm.\n\n### Vì sao email quan trọng ngay từ lúc tạo tay Nếu bỏ trống hoặc gõ sai email, phụ huynh có con thứ hai đăng ký sau này có thể bị tạo thành một tài khoản phụ huynh riêng biệt, mất liên kết xem chung các con.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Tạo hồ sơ học viên và phụ huynh\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/students?action=create`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Creating student and parent profiles\n\nCreate new records in **Students**: enter student info (full name, date of birth) and parent info (full name, phone, **email**). Parent email is the most important field — it's the key the system uses to recognize the same parent across multiple children.\n\n### Why email matters from the very first manual entry If email is left blank or mistyped, a parent who registers a second child later may end up with a separate parent account, losing the link to view both children together.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Creating student and parent profiles\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/students?action=create`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 创建学员与家长档案\n\n在**学员**中新建记录：填写学员信息（姓名、出生日期）和家长信息（姓名、电话、**邮箱**）。家长邮箱是最重要的字段——它是系统在同一家长有多个孩子在中心就读时用来识别该家长的关键。\n\n### 为何从手动录入的第一步起邮箱就很重要 若邮箱留空或输入错误，后续为第二个孩子报名的同一家长可能会被系统建成另一个独立的家长账户，导致无法一并查看所有孩子。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「创建学员与家长档案」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/students?action=create`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## การสร้างข้อมูลนักเรียนและผู้ปกครอง\n\nสร้างข้อมูลใหม่ใน **นักเรียน**: กรอกข้อมูลนักเรียน (ชื่อเต็ม วันเกิด) และข้อมูลผู้ปกครอง (ชื่อเต็ม เบอร์โทร **อีเมล**) อีเมลผู้ปกครองเป็นฟิลด์ที่สำคัญที่สุด — เป็นกุญแจที่ระบบใช้จดจำผู้ปกครองคนเดียวกันเมื่อมีบุตรหลายคนเรียนที่ศูนย์\n\n### เหตุใดอีเมลจึงสำคัญตั้งแต่การกรอกข้อมูลด้วยมือครั้งแรก หากเว้นว่างหรือพิมพ์อีเมลผิด ผู้ปกครองที่สมัครบุตรคนที่สองภายหลังอาจถูกสร้างเป็นบัญชีผู้ปกครองแยกต่างหาก ทำให้เสียการเชื่อมโยงในการดูบุตรทุกคนร่วมกัน\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"การสร้างข้อมูลนักเรียนและผู้ปกครอง\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/students?action=create`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Membuat profil siswa dan orang tua\n\nBuat data baru di **Siswa**: masukkan info siswa (nama lengkap, tanggal lahir) dan info orang tua (nama lengkap, telepon, **email**). Email orang tua adalah kolom terpenting — ini adalah kunci yang digunakan sistem untuk mengenali orang tua yang sama saat memiliki beberapa anak di pusat.\n\n### Mengapa email penting sejak entri manual pertama Jika email dikosongkan atau salah ketik, orang tua yang mendaftarkan anak kedua nanti bisa berakhir dengan akun orang tua terpisah, kehilangan tautan untuk melihat semua anak bersama.\n\n### Cek cepat\n\n- Buka Buka layar praktik.\n- Cocokkan \"Membuat profil siswa dan orang tua\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/students?action=create`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Mencipta profil pelajar dan ibu bapa\n\nCipta data baharu di **Pelajar**: masukkan maklumat pelajar (nama penuh, tarikh lahir) dan maklumat ibu bapa (nama penuh, telefon, **e-mel**). E-mel ibu bapa ialah medan paling penting — ia kunci yang digunakan sistem untuk mengenal pasti ibu bapa yang sama apabila mempunyai beberapa anak di pusat.\n\n### Sebab e-mel penting sejak kemasukan manual pertama Jika e-mel dibiarkan kosong atau salah taip, ibu bapa yang mendaftarkan anak kedua kemudian mungkin berakhir dengan akaun ibu bapa berasingan, kehilangan pautan untuk melihat semua anak bersama.\n\n### Semakan cepat\n\n- Buka Buka skrin latihan.\n- Padankan \"Mencipta profil pelajar dan ibu bapa\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\nNota operasi: Laluan latihan pelajaran ini ialah `/admin/students?action=create`; gunakan skrin itu untuk menyemak jejak, bukan fail luar."
                    },
                    "practicePath": "/admin/students?action=create",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-transfer-not-recreate",
                    "title": {
                        "vi": "Chuyển lớp không tạo hồ sơ mới",
                        "en": "Transferring, not recreating, records",
                        "zh": "转班不重建档案",
                        "th": "การย้ายชั้นเรียนโดยไม่สร้างข้อมูลใหม่",
                        "id": "Pindah kelas tanpa membuat data baru",
                        "ms": "Berpindah kelas tanpa mencipta rekod baharu"
                    },
                    "content": {
                        "vi": "## Chuyển lớp không tạo hồ sơ mới\n\nKhi học viên chuyển lớp hoặc chuyển sang cơ sở khác trong cùng hệ thống, **không tạo hồ sơ học viên mới**. Dùng đúng thao tác chuyển lớp/chuyển cơ sở trên hồ sơ hiện có để giữ nguyên lịch sử điểm danh, MoovPass và hoá đơn cũ.\n\n### Vì sao không tạo mới Tạo hồ sơ trùng làm phụ huynh bị tách thành nhiều tài khoản hoặc học viên mất lịch sử học tập, gây khó khăn khi tra cứu sau này và sai lệch số liệu báo cáo của trung tâm.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Chuyển lớp không tạo hồ sơ mới\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/students?mode=transfer`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Transferring, not recreating, records\n\nWhen a student transfers to another class or another branch within the same system, **do not create a new student profile**. Use the proper transfer action on the existing profile so attendance history, MoovPass, and past invoices stay linked.\n\n### Why not create a new one Duplicate profiles split a parent across multiple accounts or make a student lose their learning history, causing lookup problems later and skewing the center's reports.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Transferring, not recreating, records\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/students?mode=transfer`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 转班不重建档案\n\n当学员转班或转到同一体系内的其他分校时，**不要创建新的学员档案**。在现有档案上使用正确的转班/转校操作，以保留考勤历史、MoovPass 和以往发票的关联。\n\n### 为何不应新建 重复档案会使家长被拆分成多个账户，或让学员丢失学习历史，导致日后查询困难，也会使中心的报表数据出现偏差。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「转班不重建档案」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/students?mode=transfer`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## การย้ายชั้นเรียนโดยไม่สร้างข้อมูลใหม่\n\nเมื่อนักเรียนย้ายชั้นเรียนหรือย้ายไปสาขาอื่นในระบบเดียวกัน **ห้ามสร้างข้อมูลนักเรียนใหม่** ให้ใช้การดำเนินการย้ายชั้นเรียน/ย้ายสาขาที่ถูกต้องบนข้อมูลเดิม เพื่อรักษาประวัติการเข้าเรียน MoovPass และใบแจ้งหนี้เดิมไว้\n\n### เหตุใดจึงไม่ควรสร้างใหม่ ข้อมูลซ้ำทำให้ผู้ปกครองถูกแยกเป็นหลายบัญชี หรือทำให้นักเรียนสูญเสียประวัติการเรียน ก่อให้เกิดปัญหาในการค้นหาภายหลัง และทำให้ตัวเลขรายงานของศูนย์คลาดเคลื่อน\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"การย้ายชั้นเรียนโดยไม่สร้างข้อมูลใหม่\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/students?mode=transfer`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Pindah kelas tanpa membuat data baru\n\nSaat siswa pindah kelas atau pindah ke cabang lain dalam sistem yang sama, **jangan membuat profil siswa baru**. Gunakan tindakan pindah kelas/cabang yang benar pada profil yang ada agar riwayat kehadiran, MoovPass, dan faktur lama tetap terhubung.\n\n### Mengapa jangan membuat baru Profil duplikat memecah orang tua menjadi beberapa akun atau membuat siswa kehilangan riwayat belajarnya, menyulitkan pencarian di kemudian hari dan membuat data laporan pusat menjadi tidak akurat.\n\n### Cek cepat\n\n- Buka Buka layar praktik.\n- Cocokkan \"Pindah kelas tanpa membuat data baru\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/students?mode=transfer`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Berpindah kelas tanpa mencipta rekod baharu\n\nApabila pelajar berpindah kelas atau berpindah ke cawangan lain dalam sistem yang sama, **jangan cipta profil pelajar baharu**. Gunakan tindakan pindah kelas/cawangan yang betul pada profil sedia ada supaya sejarah kehadiran, MoovPass dan invois lama kekal berkaitan.\n\n### Sebab tidak sepatutnya cipta baharu Profil pendua memecahkan ibu bapa kepada beberapa akaun atau menyebabkan pelajar kehilangan sejarah pembelajaran, menyukarkan carian kemudian dan menjadikan data laporan pusat tidak tepat.\n\n### Semakan cepat\n\n- Buka Buka skrin latihan.\n- Padankan \"Berpindah kelas tanpa mencipta rekod baharu\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\nNota operasi: Laluan latihan pelajaran ini ialah `/admin/students?mode=transfer`; gunakan skrin itu untuk menyemak jejak, bukan fail luar."
                    },
                    "practicePath": "/admin/students?mode=transfer",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-bulk-import-basics",
                    "title": {
                        "vi": "Nhập Excel hàng loạt: 2 pha",
                        "en": "Bulk Excel import: two phases",
                        "zh": "批量导入 Excel：两个阶段",
                        "th": "การนำเข้า Excel จำนวนมาก: 2 ขั้นตอน",
                        "id": "Impor Excel massal: dua tahap",
                        "ms": "Import Excel pukal: dua fasa"
                    },
                    "content": {
                        "vi": "## Nhập Excel hàng loạt: 2 pha\n\nNhập học viên hàng loạt qua **Students → Import Excel** chạy theo 2 pha: **Preview** (hệ thống đọc file, hiển thị dòng nào hợp lệ/lỗi/trùng để bạn kiểm tra trước) rồi **Commit** (chỉ khi bạn xác nhận mới thực sự ghi vào database).\n\n### Vì sao tách 2 pha Import hàng loạt dễ sai nếu file có lỗi định dạng hoặc thiếu cột bắt buộc. Pha Preview cho phép sửa file gốc và tải lại trước khi có bất kỳ dữ liệu nào bị ghi sai vào hệ thống.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Nhập Excel hàng loạt: 2 pha\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/students?import=preview`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Bulk Excel import: two phases\n\nBulk-import students via **Students → Import Excel** runs in two phases: **Preview** (the system reads the file and shows which rows are valid/erroneous/duplicate before anything is saved) then **Commit** (data is only written to the database after you confirm).\n\n### Why two phases Bulk imports are error-prone when files have formatting issues or missing required columns. The Preview phase lets you fix the source file and re-upload before any bad data is ever written.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Bulk Excel import: two phases\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/students?import=preview`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 批量导入 Excel：两个阶段\n\n通过**学员 → 导入 Excel** 批量导入分为两个阶段：**预览**（系统读取文件，在写入前展示哪些行有效/有错误/重复以供检查），然后**提交**（仅在你确认后才真正写入数据库）。\n\n### 为何分为两个阶段 当文件存在格式问题或缺少必填列时，批量导入很容易出错。预览阶段可以让你在任何错误数据写入系统之前先修正原始文件并重新上传。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「批量导入 Excel：两个阶段」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/students?import=preview`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## การนำเข้า Excel จำนวนมาก: 2 ขั้นตอน\n\nการนำเข้านักเรียนจำนวนมากผ่าน **นักเรียน → นำเข้า Excel** ทำงานเป็น 2 ขั้นตอน: **ดูตัวอย่าง** (ระบบอ่านไฟล์และแสดงว่าแถวใดถูกต้อง/มีข้อผิดพลาด/ซ้ำ ก่อนบันทึกจริง) จากนั้น **ยืนยันบันทึก** (ข้อมูลจะถูกเขียนลงฐานข้อมูลก็ต่อเมื่อคุณยืนยันเท่านั้น)\n\n### เหตุใดจึงแยกเป็น 2 ขั้นตอน การนำเข้าจำนวนมากมีโอกาสผิดพลาดสูงหากไฟล์มีปัญหารูปแบบหรือขาดคอลัมน์ที่จำเป็น ขั้นตอนดูตัวอย่างช่วยให้แก้ไขไฟล์ต้นฉบับและอัปโหลดใหม่ได้ก่อนที่ข้อมูลผิดจะถูกบันทึกลงระบบ\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"การนำเข้า Excel จำนวนมาก: 2 ขั้นตอน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/students?import=preview`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Impor Excel massal: dua tahap\n\nImpor siswa massal melalui **Siswa → Impor Excel** berjalan dalam dua tahap: **Preview** (sistem membaca file dan menampilkan baris mana yang valid/error/duplikat sebelum disimpan) lalu **Commit** (data baru benar-benar ditulis ke database setelah Anda mengonfirmasi).\n\n### Mengapa dua tahap Impor massal rentan kesalahan jika file bermasalah format atau kolom wajib hilang. Tahap Preview memungkinkan Anda memperbaiki file sumber dan mengunggah ulang sebelum ada data salah yang tertulis ke sistem.\n\n### Cek cepat\n\n- Buka Buka layar praktik.\n- Cocokkan \"Impor Excel massal: dua tahap\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/students?import=preview`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Import Excel pukal: dua fasa\n\nImport pelajar pukal melalui **Pelajar → Import Excel** berjalan dalam dua fasa: **Pratonton** (sistem membaca fail dan memaparkan baris mana yang sah/ralat/pendua sebelum disimpan) kemudian **Komit** (data hanya benar-benar ditulis ke pangkalan data selepas anda mengesahkan).\n\n### Sebab dua fasa Import pukal mudah tersilap jika fail bermasalah format atau lajur wajib hilang. Fasa Pratonton membolehkan anda membetulkan fail sumber dan memuat naik semula sebelum sebarang data salah ditulis ke sistem.\n\n### Semakan cepat\n\n- Buka Buka skrin latihan.\n- Padankan \"Import Excel pukal: dua fasa\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\nNota operasi: Laluan latihan pelajaran ini ialah `/admin/students?import=preview`; gunakan skrin itu untuk menyemak jejak, bukan fail luar."
                    },
                    "practicePath": "/admin/students?import=preview",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-bulk-import-dedupe-rules",
                    "title": {
                        "vi": "Quy tắc gom trùng khi import",
                        "en": "Dedupe rules during import",
                        "zh": "导入时的去重规则",
                        "th": "กฎการรวมข้อมูลซ้ำขณะนำเข้า",
                        "id": "Aturan dedupe saat impor",
                        "ms": "Peraturan dedupe semasa import"
                    },
                    "content": {
                        "vi": "## Quy tắc gom trùng khi import\n\nKhi import, **phụ huynh gom trùng theo email** (không theo họ tên hay số điện thoại). **Học viên gom trùng theo tên + ngày sinh + phụ huynh**. Vì vậy cột email trong file Excel là cột quan trọng nhất.\n\n### Vì sao gom theo email chứ không theo tên Tên trùng rất phổ biến (nhiều học viên/phụ huynh trùng họ tên) nên không đủ để phân biệt. Nếu để trống email, mỗi dòng sẽ bị hệ thống hiểu thành một phụ huynh riêng biệt, và sau này phụ huynh phải đăng nhập nhiều tài khoản mới xem được đủ các con.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Quy tắc gom trùng khi import\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/students?import=dedupe`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Dedupe rules during import\n\nDuring import, **parents are deduped by email** (not by name or phone). **Students are deduped by name + date of birth + parent**. That's why the email column in the Excel file is the most important one.\n\n### Why dedupe by email, not name Duplicate names are common (many students/parents share the same name), so name alone isn't reliable. Leaving email blank makes the system treat each row as a separate parent, forcing that parent to log into multiple accounts later just to see all their children.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Dedupe rules during import\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/students?import=dedupe`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 导入时的去重规则\n\n导入时，**家长按邮箱去重**（不按姓名或电话）。**学员按姓名 + 出生日期 + 家长去重**。因此 Excel 文件中的邮箱列是最重要的一列。\n\n### 为何按邮箱而非姓名去重 重名非常常见（许多学员/家长姓名相同），仅凭姓名不足以区分。若邮箱留空，系统会把每一行都识别为不同的家长，导致该家长日后需要登录多个账户才能看全所有孩子。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「导入时的去重规则」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/students?import=dedupe`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## กฎการรวมข้อมูลซ้ำขณะนำเข้า\n\nขณะนำเข้า **ผู้ปกครองจะถูกรวมข้อมูลซ้ำตามอีเมล** (ไม่ใช่ชื่อหรือเบอร์โทร) **นักเรียนจะถูกรวมข้อมูลซ้ำตามชื่อ + วันเกิด + ผู้ปกครอง** ดังนั้นคอลัมน์อีเมลในไฟล์ Excel จึงสำคัญที่สุด\n\n### เหตุใดจึงรวมตามอีเมลไม่ใช่ชื่อ ชื่อซ้ำเป็นเรื่องปกติมาก (นักเรียน/ผู้ปกครองหลายคนมีชื่อซ้ำกัน) จึงไม่เพียงพอที่จะแยกแยะ หากเว้นอีเมลว่าง ระบบจะเข้าใจว่าแต่ละแถวเป็นผู้ปกครองคนละคน ทำให้ผู้ปกครองต้องเข้าสู่ระบบหลายบัญชีในภายหลังเพื่อดูบุตรทุกคน\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"กฎการรวมข้อมูลซ้ำขณะนำเข้า\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/students?import=dedupe`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Aturan dedupe saat impor\n\nSaat impor, **orang tua di-dedupe berdasarkan email** (bukan nama atau telepon). **Siswa di-dedupe berdasarkan nama + tanggal lahir + orang tua**. Karena itu kolom email di file Excel adalah yang paling penting.\n\n### Mengapa dedupe berdasarkan email, bukan nama Nama yang sama sangat umum (banyak siswa/orang tua memiliki nama yang sama), jadi nama saja tidak cukup andal. Membiarkan email kosong membuat sistem menganggap setiap baris sebagai orang tua terpisah, memaksa orang tua tersebut login ke beberapa akun nanti hanya untuk melihat semua anaknya.\n\n### Cek cepat\n\n- Buka Buka layar praktik.\n- Cocokkan \"Aturan dedupe saat impor\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/students?import=dedupe`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Peraturan dedupe semasa import\n\nSemasa import, **ibu bapa di-dedupe mengikut e-mel** (bukan nama atau telefon). **Pelajar di-dedupe mengikut nama + tarikh lahir + ibu bapa**. Oleh itu lajur e-mel dalam fail Excel ialah yang paling penting.\n\n### Sebab dedupe mengikut e-mel bukan nama Nama sama sangat lazim (ramai pelajar/ibu bapa berkongsi nama yang sama), jadi nama sahaja tidak boleh dipercayai. Membiarkan e-mel kosong menyebabkan sistem menganggap setiap baris sebagai ibu bapa berasingan, memaksa ibu bapa itu log masuk ke beberapa akaun kemudian hanya untuk melihat semua anaknya.\n\n### Semakan cepat\n\n- Buka Buka skrin latihan.\n- Padankan \"Peraturan dedupe semasa import\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\nNota operasi: Laluan latihan pelajaran ini ialah `/admin/students?import=dedupe`; gunakan skrin itu untuk menyemak jejak, bukan fail luar."
                    },
                    "practicePath": "/admin/students?import=dedupe",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Trường nào quan trọng nhất khi tạo hồ sơ phụ huynh?",
                            "en": "Which field matters most when creating a parent profile?",
                            "zh": "创建家长档案时最重要的字段是什么？",
                            "th": "ฟิลด์ใดสำคัญที่สุดเมื่อสร้างข้อมูลผู้ปกครอง?",
                            "id": "Kolom mana yang paling penting saat membuat profil orang tua?",
                            "ms": "Medan manakah paling penting semasa mencipta profil ibu bapa?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Địa chỉ nhà",
                                    "en": "Home address",
                                    "zh": "家庭地址",
                                    "th": "ที่อยู่บ้าน",
                                    "id": "Alamat rumah",
                                    "ms": "Alamat rumah"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Email",
                                    "en": "Email",
                                    "zh": "邮箱",
                                    "th": "อีเมล",
                                    "id": "Email",
                                    "ms": "E-mel"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Nghề nghiệp",
                                    "en": "Occupation",
                                    "zh": "职业",
                                    "th": "อาชีพ",
                                    "id": "Pekerjaan",
                                    "ms": "Pekerjaan"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Số CMND/CCCD",
                                    "en": "National ID number",
                                    "zh": "身份证号",
                                    "th": "เลขบัตรประชาชน",
                                    "id": "Nomor KTP",
                                    "ms": "Nombor kad pengenalan"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Email là khoá hệ thống dùng để nhận diện cùng một phụ huynh khi có nhiều con học tại trung tâm.",
                            "en": "Email is the key the system uses to recognize the same parent across multiple children.",
                            "zh": "邮箱是系统用来识别同一家长有多个孩子在中心就读的关键字段。",
                            "th": "อีเมลเป็นกุญแจที่ระบบใช้จดจำผู้ปกครองคนเดียวกันเมื่อมีบุตรหลายคนเรียนที่ศูนย์",
                            "id": "Email adalah kunci yang digunakan sistem untuk mengenali orang tua yang sama saat memiliki beberapa anak di pusat.",
                            "ms": "E-mel ialah kunci yang digunakan sistem untuk mengenal pasti ibu bapa yang sama apabila mempunyai beberapa anak di pusat."
                        }
                    },
                    {
                        "question": {
                            "vi": "Học viên chuyển sang cơ sở khác trong hệ thống, lễ tân nên làm gì?",
                            "en": "A student transfers to another branch in the system — what should reception do?",
                            "zh": "学员转到系统内其他分校，前台应该怎么做？",
                            "th": "นักเรียนย้ายไปสาขาอื่นในระบบ พนักงานต้อนรับควรทำอย่างไร?",
                            "id": "Siswa pindah ke cabang lain dalam sistem, apa yang harus dilakukan resepsionis?",
                            "ms": "Pelajar berpindah ke cawangan lain dalam sistem, apakah yang perlu dilakukan penyambut tetamu?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Tạo hồ sơ học viên mới ở cơ sở đích",
                                    "en": "Create a brand-new student profile at the destination branch",
                                    "zh": "在目标分校创建新的学员档案",
                                    "th": "สร้างข้อมูลนักเรียนใหม่ที่สาขาปลายทาง",
                                    "id": "Membuat profil siswa baru di cabang tujuan",
                                    "ms": "Mencipta profil pelajar baharu di cawangan destinasi"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Dùng thao tác chuyển lớp/cơ sở trên hồ sơ hiện có",
                                    "en": "Use the transfer action on the existing profile",
                                    "zh": "在现有档案上使用转班/转校操作",
                                    "th": "ใช้การดำเนินการย้ายชั้นเรียน/สาขาบนข้อมูลเดิม",
                                    "id": "Menggunakan tindakan pindah kelas/cabang pada profil yang sudah ada",
                                    "ms": "Menggunakan tindakan pindah kelas/cawangan pada profil sedia ada"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Xoá hồ sơ cũ rồi tạo hồ sơ mới",
                                    "en": "Delete the old profile then create a new one",
                                    "zh": "删除旧档案后创建新档案",
                                    "th": "ลบข้อมูลเดิมแล้วสร้างใหม่",
                                    "id": "Menghapus profil lama lalu membuat yang baru",
                                    "ms": "Memadam profil lama kemudian mencipta yang baharu"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Không cần làm gì, hệ thống tự chuyển",
                                    "en": "Do nothing — the system transfers it automatically",
                                    "zh": "什么都不用做，系统会自动转移",
                                    "th": "ไม่ต้องทำอะไร ระบบจะย้ายให้เอง",
                                    "id": "Tidak perlu melakukan apa-apa, sistem akan memindahkannya otomatis",
                                    "ms": "Tidak perlu buat apa-apa, sistem akan memindahkannya secara automatik"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Tạo hồ sơ trùng làm mất lịch sử điểm danh, MoovPass và hoá đơn cũ — luôn dùng thao tác chuyển trên hồ sơ hiện có.",
                            "en": "Duplicate profiles lose attendance history, MoovPass, and past invoices — always use the transfer action on the existing profile.",
                            "zh": "重复档案会丢失考勤历史、MoovPass 和以往发票——务必在现有档案上使用转移操作。",
                            "th": "ข้อมูลซ้ำจะทำให้เสียประวัติการเข้าเรียน MoovPass และใบแจ้งหนี้เดิม — ใช้การดำเนินการย้ายบนข้อมูลเดิมเสมอ",
                            "id": "Profil duplikat menghilangkan riwayat kehadiran, MoovPass, dan faktur lama — selalu gunakan tindakan pindah pada profil yang sudah ada.",
                            "ms": "Profil pendua kehilangan sejarah kehadiran, MoovPass dan invois lama — sentiasa gunakan tindakan pindah pada profil sedia ada."
                        }
                    },
                    {
                        "question": {
                            "vi": "Nhập Excel hàng loạt gồm mấy pha?",
                            "en": "How many phases does bulk Excel import have?",
                            "zh": "批量导入 Excel 分为几个阶段？",
                            "th": "การนำเข้า Excel จำนวนมากมีกี่ขั้นตอน?",
                            "id": "Impor Excel massal punya berapa tahap?",
                            "ms": "Import Excel pukal mempunyai berapa fasa?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "1 pha, ghi thẳng vào database",
                                    "en": "1 phase, writes straight to the database",
                                    "zh": "1 个阶段，直接写入数据库",
                                    "th": "1 ขั้นตอน บันทึกลงฐานข้อมูลทันที",
                                    "id": "1 tahap, langsung tertulis ke database",
                                    "ms": "1 fasa, terus ditulis ke pangkalan data"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "2 pha: Preview rồi Commit",
                                    "en": "2 phases: Preview then Commit",
                                    "zh": "2 个阶段：预览然后提交",
                                    "th": "2 ขั้นตอน: ดูตัวอย่างแล้วยืนยันบันทึก",
                                    "id": "2 tahap: Preview lalu Commit",
                                    "ms": "2 fasa: Pratonton kemudian Komit"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "3 pha gồm cả duyệt của CENTER",
                                    "en": "3 phases including CENTER approval",
                                    "zh": "包含 CENTER 审批的 3 个阶段",
                                    "th": "3 ขั้นตอนรวมการอนุมัติของ CENTER",
                                    "id": "3 tahap termasuk persetujuan CENTER",
                                    "ms": "3 fasa termasuk kelulusan CENTER"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Không có pha nào, phải nhập tay từng dòng",
                                    "en": "No phases — every row must be entered manually",
                                    "zh": "没有阶段，必须逐行手动输入",
                                    "th": "ไม่มีขั้นตอนใดๆ ต้องกรอกทีละแถวด้วยมือ",
                                    "id": "Tidak ada tahap, harus input manual per baris",
                                    "ms": "Tiada fasa, mesti dimasukkan secara manual setiap baris"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Preview cho kiểm tra dòng lỗi/trùng trước, Commit mới thực sự ghi vào database.",
                            "en": "Preview lets you check error/duplicate rows first; Commit is what actually writes to the database.",
                            "zh": "预览可先检查错误/重复的行，提交才会真正写入数据库。",
                            "th": "ดูตัวอย่างช่วยให้ตรวจแถวที่ผิด/ซ้ำก่อน ยืนยันบันทึกจึงจะเขียนลงฐานข้อมูลจริง",
                            "id": "Preview memungkinkan Anda memeriksa baris error/duplikat dulu; Commit yang benar-benar menulis ke database.",
                            "ms": "Pratonton membolehkan anda menyemak baris ralat/pendua dahulu; Komit yang sebenarnya menulis ke pangkalan data."
                        }
                    },
                    {
                        "question": {
                            "vi": "Học viên được gom trùng theo tiêu chí nào khi import?",
                            "en": "What criteria dedupe students during import?",
                            "zh": "导入时学员按什么标准去重？",
                            "th": "นักเรียนถูกรวมข้อมูลซ้ำตามเกณฑ์ใดเมื่อนำเข้า?",
                            "id": "Kriteria apa yang men-dedupe siswa saat impor?",
                            "ms": "Kriteria apakah yang men-dedupe pelajar semasa import?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Chỉ theo họ tên",
                                    "en": "Name alone",
                                    "zh": "仅按姓名",
                                    "th": "ตามชื่อเท่านั้น",
                                    "id": "Hanya berdasarkan nama",
                                    "ms": "Hanya berdasarkan nama"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Tên + ngày sinh + phụ huynh",
                                    "en": "Name + date of birth + parent",
                                    "zh": "姓名 + 出生日期 + 家长",
                                    "th": "ชื่อ + วันเกิด + ผู้ปกครอง",
                                    "id": "Nama + tanggal lahir + orang tua",
                                    "ms": "Nama + tarikh lahir + ibu bapa"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Chỉ theo số điện thoại",
                                    "en": "Phone number alone",
                                    "zh": "仅按电话号码",
                                    "th": "ตามเบอร์โทรเท่านั้น",
                                    "id": "Hanya berdasarkan nomor telepon",
                                    "ms": "Hanya berdasarkan nombor telefon"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Chỉ theo mã học viên tự sinh",
                                    "en": "Auto-generated student ID alone",
                                    "zh": "仅按自动生成的学员编号",
                                    "th": "ตามรหัสนักเรียนที่ระบบสร้างอัตโนมัติเท่านั้น",
                                    "id": "Hanya berdasarkan ID siswa yang dibuat otomatis",
                                    "ms": "Hanya berdasarkan ID pelajar yang dijana automatik"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Tên trùng rất phổ biến nên hệ thống kết hợp thêm ngày sinh và phụ huynh để xác định đúng một học viên.",
                            "en": "Duplicate names are common, so the system combines date of birth and parent to correctly identify one student.",
                            "zh": "重名很常见，因此系统结合出生日期和家长信息来准确识别同一学员。",
                            "th": "ชื่อซ้ำเป็นเรื่องปกติ ระบบจึงรวมวันเกิดและผู้ปกครองเพื่อระบุนักเรียนคนเดียวกันให้ถูกต้อง",
                            "id": "Nama yang sama itu umum, jadi sistem menggabungkan tanggal lahir dan orang tua untuk mengidentifikasi satu siswa dengan benar.",
                            "ms": "Nama sama adalah lazim, jadi sistem menggabungkan tarikh lahir dan ibu bapa untuk mengenal pasti seorang pelajar dengan betul."
                        }
                    },
                    {
                        "question": {
                            "vi": "Nếu để trống cột email khi import, hậu quả gì?",
                            "en": "What happens if the email column is left blank during import?",
                            "zh": "导入时若邮箱列留空，会有什么后果？",
                            "th": "หากเว้นคอลัมน์อีเมลว่างเมื่อนำเข้า จะเกิดอะไรขึ้น?",
                            "id": "Apa akibatnya jika kolom email dikosongkan saat impor?",
                            "ms": "Apakah akibatnya jika lajur e-mel dibiarkan kosong semasa import?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Không ảnh hưởng gì",
                                    "en": "No effect at all",
                                    "zh": "没有任何影响",
                                    "th": "ไม่มีผลกระทบใดๆ",
                                    "id": "Tidak ada pengaruh sama sekali",
                                    "ms": "Tiada kesan sama sekali"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Mỗi dòng bị hiểu thành một phụ huynh riêng biệt",
                                    "en": "Each row is treated as a separate parent",
                                    "zh": "每一行都会被识别为不同的家长",
                                    "th": "แต่ละแถวจะถูกเข้าใจว่าเป็นผู้ปกครองคนละคน",
                                    "id": "Setiap baris dianggap sebagai orang tua yang terpisah",
                                    "ms": "Setiap baris dianggap sebagai ibu bapa yang berasingan"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Hệ thống tự điền email mặc định",
                                    "en": "The system auto-fills a default email",
                                    "zh": "系统会自动填入默认邮箱",
                                    "th": "ระบบจะกรอกอีเมลค่าเริ่มต้นให้เอง",
                                    "id": "Sistem otomatis mengisi email default",
                                    "ms": "Sistem secara automatik mengisi e-mel lalai"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "File bị từ chối nhập hoàn toàn",
                                    "en": "The whole file is rejected outright",
                                    "zh": "整个文件会被完全拒绝",
                                    "th": "ไฟล์จะถูกปฏิเสธการนำเข้าทั้งหมด",
                                    "id": "Seluruh file ditolak sepenuhnya",
                                    "ms": "Seluruh fail ditolak sepenuhnya"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Bỏ trống email khiến hệ thống không gom trùng được, phụ huynh sau này phải đăng nhập nhiều tài khoản mới xem đủ các con.",
                            "en": "Leaving email blank prevents dedup, forcing the parent to log into multiple accounts later just to see all their children.",
                            "zh": "邮箱留空会导致系统无法去重，家长日后需要登录多个账户才能看全所有孩子。",
                            "th": "การเว้นอีเมลว่างทำให้ระบบรวมข้อมูลซ้ำไม่ได้ ผู้ปกครองต้องเข้าสู่ระบบหลายบัญชีในภายหลังเพื่อดูบุตรทุกคน",
                            "id": "Mengosongkan email membuat sistem tidak bisa dedupe, memaksa orang tua login ke beberapa akun nanti hanya untuk melihat semua anaknya.",
                            "ms": "Mengosongkan e-mel menyebabkan sistem tidak dapat dedupe, memaksa ibu bapa log masuk ke beberapa akaun kemudian hanya untuk melihat semua anaknya."
                        }
                    },
                    {
                        "question": {
                            "vi": "Điều nào đúng khi tạo hồ sơ học viên thủ công? (chọn tất cả đáp án đúng)",
                            "en": "Which are true when manually creating a student profile? (select all correct answers)",
                            "zh": "手动创建学员档案时，以下哪些正确？（选择所有正确答案）",
                            "th": "ข้อใดถูกต้องเมื่อสร้างข้อมูลนักเรียนด้วยตนเอง? (เลือกคำตอบที่ถูกทั้งหมด)",
                            "id": "Mana yang benar saat membuat profil siswa secara manual? (pilih semua jawaban benar)",
                            "ms": "Manakah betul semasa mencipta profil pelajar secara manual? (pilih semua jawapan betul)"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Cần nhập họ tên và ngày sinh học viên",
                                    "en": "Student full name and date of birth are required",
                                    "zh": "需要填写学员姓名和出生日期",
                                    "th": "ต้องกรอกชื่อเต็มและวันเกิดของนักเรียน",
                                    "id": "Nama lengkap dan tanggal lahir siswa wajib diisi",
                                    "ms": "Nama penuh dan tarikh lahir pelajar wajib diisi"
                                },
                                "correct": true
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Cần nhập email phụ huynh chính xác",
                                    "en": "Parent email must be entered accurately",
                                    "zh": "需要准确填写家长邮箱",
                                    "th": "ต้องกรอกอีเมลผู้ปกครองให้ถูกต้อง",
                                    "id": "Email orang tua harus diisi dengan akurat",
                                    "ms": "E-mel ibu bapa mesti diisi dengan tepat"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Không cần nhập thông tin phụ huynh",
                                    "en": "Parent information is not needed",
                                    "zh": "不需要填写家长信息",
                                    "th": "ไม่ต้องกรอกข้อมูลผู้ปกครอง",
                                    "id": "Informasi orang tua tidak diperlukan",
                                    "ms": "Maklumat ibu bapa tidak diperlukan"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Chỉ ACADEMIC mới được tạo hồ sơ học viên",
                                    "en": "Only ACADEMIC is allowed to create student profiles",
                                    "zh": "只有 ACADEMIC 才能创建学员档案",
                                    "th": "มีเพียง ACADEMIC เท่านั้นที่สร้างข้อมูลนักเรียนได้",
                                    "id": "Hanya ACADEMIC yang boleh membuat profil siswa",
                                    "ms": "Hanya ACADEMIC yang boleh mencipta profil pelajar"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Hồ sơ học viên cần đủ thông tin học viên và phụ huynh (đặc biệt email) — tạo hồ sơ là việc lễ tân làm thường xuyên.",
                            "en": "A student profile needs both student and parent info (especially email) — creating profiles is routine work for reception.",
                            "zh": "学员档案需要学员和家长的完整信息（尤其是邮箱）——创建档案是前台的日常工作。",
                            "th": "ข้อมูลนักเรียนต้องมีข้อมูลนักเรียนและผู้ปกครองครบถ้วน (โดยเฉพาะอีเมล) — การสร้างข้อมูลเป็นงานประจำของพนักงานต้อนรับ",
                            "id": "Profil siswa membutuhkan info siswa dan orang tua lengkap (terutama email) — membuat profil adalah tugas rutin resepsionis.",
                            "ms": "Profil pelajar memerlukan maklumat pelajar dan ibu bapa yang lengkap (terutamanya e-mel) — mencipta profil ialah tugas rutin penyambut tetamu."
                        }
                    }
                ]
            }
        },
        {
            "slug": "reception-registrations-and-payment-confirmation",
            "title": {
                "vi": "Đăng ký và xác nhận thanh toán",
                "en": "Registrations and payment confirmation",
                "zh": "报名与付款确认",
                "th": "การสมัครและการยืนยันการชำระเงิน",
                "id": "Pendaftaran dan konfirmasi pembayaran",
                "ms": "Pendaftaran dan pengesahan bayaran"
            },
            "lessons": [
                {
                    "slug": "reception-registration-intake",
                    "title": {
                        "vi": "Nhận đăng ký mới",
                        "en": "Taking a new registration",
                        "zh": "接受新报名",
                        "th": "การรับสมัครใหม่",
                        "id": "Menerima pendaftaran baru",
                        "ms": "Menerima pendaftaran baharu"
                    },
                    "content": {
                        "vi": "## Nhận đăng ký mới\n\nTạo đăng ký mới tại **Registrations**: chọn học viên (hoặc tạo hồ sơ nếu chưa có), chọn lớp/gói học, ghi nhận thông tin. Trạng thái ban đầu là **chưa xác nhận** — đăng ký chỉ là ý định, chưa có giá trị sử dụng cho tới khi xác nhận thanh toán.\n\n### Vì sao có bước trung gian này Tách bước tạo đăng ký khỏi bước xác nhận cho phép lễ tân ghi nhận nhu cầu ngay cả khi phụ huynh chưa chuyển khoản xong, mà không làm sai lệch doanh thu hay cấp nhầm MoovPass.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Nhận đăng ký mới\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/registrations?status=new`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Taking a new registration\n\nCreate a new registration in **Registrations**: pick the student (or create a profile if none exists), choose the class/package, and record the details. The initial status is **unconfirmed** — a registration is only an intent, with no usable value until payment is confirmed.\n\n### Why this intermediate step exists Separating registration creation from confirmation lets reception log demand even before a parent finishes transferring money, without distorting revenue or issuing MoovPass prematurely.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Taking a new registration\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/registrations?status=new`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 接受新报名\n\n在**报名**中新建报名：选择学员（若无档案则先创建），选择班级/课程包，记录相关信息。初始状态为**未确认**——报名只是意向，在付款确认前没有实际使用价值。\n\n### 为何要有这个中间步骤 将创建报名与确认分开，可以让前台在家长尚未完成转账时就先记录需求，同时不会扭曲收入数据或过早发放 MoovPass。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「接受新报名」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/registrations?status=new`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## การรับสมัครใหม่\n\nสร้างการสมัครใหม่ใน **การสมัคร**: เลือกนักเรียน (หรือสร้างข้อมูลหากยังไม่มี) เลือกชั้นเรียน/แพ็กเกจ บันทึกรายละเอียด สถานะเริ่มต้นคือ **ยังไม่ยืนยัน** — การสมัครเป็นเพียงความตั้งใจ ยังไม่มีค่าใช้งานจนกว่าจะยืนยันการชำระเงิน\n\n### เหตุใดจึงมีขั้นตอนกลางนี้ การแยกขั้นตอนสร้างการสมัครออกจากการยืนยัน ช่วยให้พนักงานต้อนรับบันทึกความต้องการได้แม้ผู้ปกครองยังโอนเงินไม่เสร็จ โดยไม่ทำให้รายได้คลาดเคลื่อนหรือออก MoovPass ก่อนเวลา\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"การรับสมัครใหม่\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/registrations?status=new`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Menerima pendaftaran baru\n\nBuat pendaftaran baru di **Pendaftaran**: pilih siswa (atau buat profil jika belum ada), pilih kelas/paket, catat detailnya. Status awal adalah **belum dikonfirmasi** — pendaftaran hanyalah niat, belum bernilai guna sampai pembayaran dikonfirmasi.\n\n### Mengapa ada langkah antara ini Memisahkan pembuatan pendaftaran dari konfirmasi memungkinkan resepsionis mencatat permintaan bahkan sebelum orang tua selesai transfer, tanpa mendistorsi pendapatan atau menerbitkan MoovPass sebelum waktunya.\n\n### Cek cepat\n\n- Buka Buka layar praktik.\n- Cocokkan \"Menerima pendaftaran baru\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/registrations?status=new`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Menerima pendaftaran baharu\n\nCipta pendaftaran baharu di **Pendaftaran**: pilih pelajar (atau cipta profil jika belum ada), pilih kelas/pakej, catat butirannya. Status awal ialah **belum disahkan** — pendaftaran hanyalah niat, belum bernilai guna sehingga bayaran disahkan.\n\n### Sebab langkah perantaraan ini wujud Memisahkan penciptaan pendaftaran daripada pengesahan membolehkan penyambut tetamu mencatat permintaan walaupun ibu bapa belum selesai memindahkan wang, tanpa memesongkan hasil atau mengeluarkan MoovPass sebelum masanya.\n\n### Semakan cepat\n\n- Buka Buka skrin latihan.\n- Padankan \"Menerima pendaftaran baharu\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\nNota operasi: Laluan latihan pelajaran ini ialah `/admin/registrations?status=new`; gunakan skrin itu untuk menyemak jejak, bukan fail luar."
                    },
                    "practicePath": "/admin/registrations?status=new",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-payment-proof-required",
                    "title": {
                        "vi": "Xác nhận thanh toán bắt buộc kèm chứng từ",
                        "en": "Payment confirmation requires proof",
                        "zh": "付款确认必须附凭证",
                        "th": "การยืนยันการชำระเงินต้องมีหลักฐาน",
                        "id": "Konfirmasi pembayaran wajib disertai bukti",
                        "ms": "Pengesahan bayaran mesti disertai bukti"
                    },
                    "content": {
                        "vi": "## Xác nhận thanh toán bắt buộc kèm chứng từ\n\nKhi xác nhận đăng ký, hệ thống **buộc phải** chọn tài khoản ngân hàng đã nhận tiền và đính kèm chứng từ (ảnh chuyển khoản hoặc phiếu thu). Thiếu một trong hai, hệ thống chặn thao tác — không có cách nào xác nhận 'tạm' mà bỏ qua bước này.\n\n### Vì sao bị chặn cứng phía máy chủ Đây là quy tắc chặn ở tầng server, không thể bấm tắt qua giao diện hay gọi thẳng API. Việc này bảo vệ trung tâm khỏi tình trạng ghi nhận doanh thu khống hoặc cấp MoovPass cho đăng ký chưa thực sự thanh toán.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Xác nhận thanh toán bắt buộc kèm chứng từ\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/registrations?payment-proof=required`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Payment confirmation requires proof\n\nWhen confirming a registration, the system **requires** selecting the bank account that received the money and attaching proof (a transfer screenshot or a receipt). Missing either one blocks the action — there is no way to confirm 'temporarily' and skip this step.\n\n### Why this is a hard server-side block This rule is enforced at the server layer, so it can't be bypassed through the UI or by calling the API directly. It protects the center from recording phantom revenue or issuing MoovPass for a registration that was never actually paid.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Payment confirmation requires proof\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/registrations?payment-proof=required`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 付款确认必须附凭证\n\n确认报名时，系统**强制要求**选择已收款的银行账户并附上凭证（转账截图或收据照片）。缺少任一项，系统都会拦截该操作——没有办法'临时'确认而跳过此步骤。\n\n### 为何是服务端强制拦截 该规则在服务端强制执行，无法通过界面或直接调用接口绕过。这能保护中心，避免记录虚假收入或为实际尚未付款的报名发放 MoovPass。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「付款确认必须附凭证」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/registrations?payment-proof=required`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## การยืนยันการชำระเงินต้องมีหลักฐาน\n\nเมื่อยืนยันการสมัคร ระบบ **บังคับ** ให้เลือกบัญชีธนาคารที่รับเงินและแนบหลักฐาน (ภาพหน้าจอการโอนหรือใบเสร็จ) หากขาดอย่างใดอย่างหนึ่ง ระบบจะปิดกั้นการดำเนินการ — ไม่มีวิธียืนยัน 'ชั่วคราว' โดยข้ามขั้นตอนนี้ได้\n\n### เหตุใดจึงถูกปิดกั้นจากฝั่งเซิร์ฟเวอร์อย่างเข้มงวด กฎนี้บังคับใช้ที่ชั้นเซิร์ฟเวอร์ จึงไม่สามารถข้ามผ่านหน้าจอหรือเรียก API โดยตรงได้ สิ่งนี้ปกป้องศูนย์จากการบันทึกรายได้ปลอมหรือออก MoovPass ให้การสมัครที่ยังไม่ได้ชำระเงินจริง\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"การยืนยันการชำระเงินต้องมีหลักฐาน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/registrations?payment-proof=required`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Konfirmasi pembayaran wajib disertai bukti\n\nSaat mengonfirmasi pendaftaran, sistem **mewajibkan** memilih rekening bank yang menerima uang dan melampirkan bukti (tangkapan layar transfer atau kuitansi). Jika salah satu tidak ada, sistem memblokir tindakan tersebut — tidak ada cara untuk konfirmasi 'sementara' sambil melewati langkah ini.\n\n### Mengapa ini diblokir ketat di sisi server Aturan ini diberlakukan di lapisan server, sehingga tidak bisa dilewati lewat antarmuka atau memanggil API langsung. Ini melindungi pusat dari pencatatan pendapatan palsu atau penerbitan MoovPass untuk pendaftaran yang sebenarnya belum dibayar.",
                        "ms": "## Pengesahan bayaran mesti disertai bukti\n\nApabila mengesahkan pendaftaran, sistem **mewajibkan** pemilihan akaun bank yang menerima wang dan melampirkan bukti (tangkapan skrin pemindahan atau resit). Jika salah satu tiada, sistem menyekat tindakan itu — tiada cara untuk mengesahkan 'sementara' sambil melangkau langkah ini.\n\n### Sebab ini disekat ketat di pihak pelayan Peraturan ini dikuatkuasakan di lapisan pelayan, jadi tidak boleh dipintas melalui antara muka atau memanggil API terus. Ini melindungi pusat daripada merekod hasil palsu atau mengeluarkan MoovPass untuk pendaftaran yang sebenarnya belum dibayar."
                    },
                    "practicePath": "/admin/registrations?payment-proof=required",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-confirm-triggers-revenue-and-moovpass",
                    "title": {
                        "vi": "Xác nhận = doanh thu + MoovPass cùng lúc",
                        "en": "Confirming = revenue + MoovPass at once",
                        "zh": "确认 = 同时记录收入并发放 MoovPass",
                        "th": "การยืนยัน = รายได้ + MoovPass พร้อมกัน",
                        "id": "Konfirmasi = pendapatan + MoovPass sekaligus",
                        "ms": "Pengesahan = hasil + MoovPass serentak"
                    },
                    "content": {
                        "vi": "## Xác nhận = doanh thu + MoovPass cùng lúc\n\nBấm xác nhận trong **Registrations** thực hiện đồng thời hai việc trong cùng một giao dịch: (1) ghi nhận doanh thu và tạo hoá đơn, (2) cấp lượt MoovPass tương ứng số buổi lớp cho học viên. Hai việc này **atomic** — hoặc cùng thành công, hoặc cùng thất bại, không có trạng thái lưng chừng 'đã xác nhận nhưng chưa có thẻ'.\n\n### Vì sao thiết kế atomic Nếu tách rời, có thể xảy ra tình huống doanh thu đã ghi nhưng học viên chưa quét cổng được (hoặc ngược lại) — rất khó đối soát. Gộp lại một giao dịch giúp dữ liệu luôn nhất quán.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Xác nhận = doanh thu + MoovPass cùng lúc\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/registrations?confirm=effects`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Confirming = revenue + MoovPass at once\n\nClicking confirm in **Registrations** does two things at once, in a single transaction: (1) records revenue and creates an invoice, (2) issues MoovPass credits matching the class's number of sessions. These two are **atomic** — they either both succeed or both fail; there is no in-between state of 'confirmed but no pass yet.'\n\n### Why atomic design If split apart, revenue could be recorded while the student still can't scan the gate (or the reverse) — very hard to reconcile. Bundling them into one transaction keeps the data always consistent.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Confirming = revenue + MoovPass at once\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/registrations?confirm=effects`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 确认 = 同时记录收入并发放 MoovPass\n\n在**报名**中点击确认会在同一事务中同时完成两件事：（1）记录收入并创建发票，（2）根据班级课次数为学员发放相应数量的 MoovPass 次数。这两件事是**原子性**的——要么同时成功，要么同时失败，不存在'已确认但尚未拿到卡'的中间状态。\n\n### 为何要采用原子性设计 若拆分开，可能出现收入已记录但学员仍无法刷闸机（或相反）的情况——极难核对。合并为一个事务能保持数据始终一致。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「确认 = 同时记录收入并发放 MoovPass」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/registrations?confirm=effects`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## การยืนยัน = รายได้ + MoovPass พร้อมกัน\n\nการกดยืนยันใน **การสมัคร** จะทำสองอย่างพร้อมกันในธุรกรรมเดียว: (1) บันทึกรายได้และสร้างใบแจ้งหนี้ (2) ออกเครดิต MoovPass ตามจำนวนคาบเรียนของชั้นเรียนให้นักเรียน สองสิ่งนี้เป็น **อะตอมิก** — สำเร็จพร้อมกันหรือล้มเหลวพร้อมกัน ไม่มีสถานะกึ่งกลางแบบ 'ยืนยันแล้วแต่ยังไม่มีบัตร'\n\n### เหตุใดจึงออกแบบให้เป็นอะตอมิก หากแยกออกจากกัน อาจเกิดกรณีที่บันทึกรายได้แล้วแต่นักเรียนยังสแกนประตูไม่ได้ (หรือกลับกัน) ซึ่งกระทบยอดได้ยากมาก การรวมเป็นธุรกรรมเดียวช่วยให้ข้อมูลสอดคล้องกันเสมอ\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"การยืนยัน = รายได้ + MoovPass พร้อมกัน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/registrations?confirm=effects`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Konfirmasi = pendapatan + MoovPass sekaligus\n\nMengklik konfirmasi di **Pendaftaran** melakukan dua hal sekaligus dalam satu transaksi: (1) mencatat pendapatan dan membuat faktur, (2) menerbitkan kredit MoovPass sesuai jumlah sesi kelas untuk siswa. Kedua hal ini **atomik** — keduanya berhasil bersama atau gagal bersama, tidak ada status di tengah seperti 'sudah dikonfirmasi tapi belum punya kartu.'\n\n### Mengapa desain atomik Jika dipisah, bisa terjadi pendapatan sudah tercatat tapi siswa masih belum bisa scan gerbang (atau sebaliknya) — sangat sulit direkonsiliasi. Menggabungkannya dalam satu transaksi menjaga data selalu konsisten.",
                        "ms": "## Pengesahan = hasil + MoovPass serentak\n\nMengklik sahkan dalam **Pendaftaran** melakukan dua perkara serentak dalam satu transaksi: (1) merekod hasil dan mencipta invois, (2) mengeluarkan kredit MoovPass mengikut bilangan sesi kelas untuk pelajar. Kedua-duanya **atomik** — kedua-duanya berjaya bersama atau gagal bersama, tiada status pertengahan 'sudah disahkan tetapi belum ada kad.'\n\n### Sebab reka bentuk atomik Jika dipisahkan, hasil mungkin telah direkod tetapi pelajar masih tidak boleh mengimbas pintu pagar (atau sebaliknya) — amat sukar dipadankan. Menggabungkan dalam satu transaksi mengekalkan data sentiasa konsisten."
                    },
                    "practicePath": "/admin/registrations?confirm=effects",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-what-if-confirm-fails",
                    "title": {
                        "vi": "Khi xác nhận bị từ chối",
                        "en": "When confirmation is rejected",
                        "zh": "确认被拒绝时",
                        "th": "เมื่อการยืนยันถูกปฏิเสธ",
                        "id": "Ketika konfirmasi ditolak",
                        "ms": "Apabila pengesahan ditolak"
                    },
                    "content": {
                        "vi": "## Khi xác nhận bị từ chối\n\nNếu bạn quên chọn tài khoản nhận tiền hoặc quên đính chứng từ, hệ thống báo lỗi và không lưu gì cả — không tạo hoá đơn, không cấp MoovPass. Việc cần làm là bổ sung đủ thông tin rồi bấm xác nhận lại từ đầu.\n\n### Vì sao không có 'xác nhận tạm' hay 'xác nhận thiếu' Cho phép xác nhận thiếu sẽ tạo ra khoảng trống: học viên có thể quét cổng dù trung tâm chưa thực nhận tiền. Bắt buộc đủ hồ sơ trước khi xác nhận giữ cho quét cổng và doanh thu luôn khớp với thực tế.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Khi xác nhận bị từ chối\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/registrations?error=confirm`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## When confirmation is rejected\n\nIf you forget to select the receiving bank account or forget to attach proof, the system throws an error and saves nothing — no invoice, no MoovPass. The fix is to fill in the missing information and confirm again from scratch.\n\n### Why there's no 'partial' or 'tentative' confirmation Allowing an incomplete confirmation would create a gap: a student could scan the gate even though the center hasn't actually received the money. Requiring a complete record before confirming keeps gate access and revenue always matching reality.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"When confirmation is rejected\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/registrations?error=confirm`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 确认被拒绝时\n\n如果你忘记选择收款银行账户或忘记附凭证，系统会报错且不保存任何内容——不创建发票，也不发放 MoovPass。需要做的是补齐缺失信息，然后重新从头点击确认。\n\n### 为何没有'临时确认'或'不完整确认' 允许不完整确认会造成漏洞：学员可能在中心尚未实际收到款项的情况下就能刷闸机。要求提交完整信息后才能确认，能让闸机通行和收入始终与实际情况一致。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「确认被拒绝时」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/registrations?error=confirm`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## เมื่อการยืนยันถูกปฏิเสธ\n\nหากคุณลืมเลือกบัญชีธนาคารที่รับเงินหรือลืมแนบหลักฐาน ระบบจะแจ้งข้อผิดพลาดและไม่บันทึกสิ่งใดเลย — ไม่สร้างใบแจ้งหนี้ ไม่ออก MoovPass สิ่งที่ต้องทำคือกรอกข้อมูลที่ขาดให้ครบแล้วกดยืนยันใหม่ตั้งแต่ต้น\n\n### เหตุใดจึงไม่มี 'การยืนยันชั่วคราว' หรือ 'การยืนยันที่ไม่ครบ' การอนุญาตให้ยืนยันแบบไม่ครบจะสร้างช่องโหว่: นักเรียนอาจสแกนประตูได้ทั้งที่ศูนย์ยังไม่ได้รับเงินจริง การบังคับให้ข้อมูลครบก่อนยืนยันช่วยให้การผ่านประตูและรายได้ตรงกับความจริงเสมอ\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"เมื่อการยืนยันถูกปฏิเสธ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/registrations?error=confirm`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Ketika konfirmasi ditolak\n\nJika Anda lupa memilih rekening bank penerima atau lupa melampirkan bukti, sistem akan menampilkan error dan tidak menyimpan apa pun — tidak ada faktur, tidak ada MoovPass. Yang perlu dilakukan adalah melengkapi informasi yang kurang lalu konfirmasi ulang dari awal.\n\n### Mengapa tidak ada konfirmasi 'sementara' atau 'tidak lengkap' Mengizinkan konfirmasi tidak lengkap akan menciptakan celah: siswa bisa scan gerbang meski pusat belum benar-benar menerima uangnya. Mewajibkan data lengkap sebelum konfirmasi menjaga akses gerbang dan pendapatan selalu sesuai kenyataan.",
                        "ms": "## Apabila pengesahan ditolak\n\nJika anda terlupa memilih akaun bank penerima atau terlupa melampirkan bukti, sistem akan memaparkan ralat dan tidak menyimpan apa-apa — tiada invois, tiada MoovPass. Perkara yang perlu dilakukan ialah melengkapkan maklumat yang kurang kemudian sahkan semula dari awal.\n\n### Sebab tiada 'pengesahan sementara' atau 'pengesahan tidak lengkap' Membenarkan pengesahan tidak lengkap akan mencipta jurang: pelajar mungkin dapat mengimbas pintu pagar walaupun pusat belum benar-benar menerima wang. Mewajibkan rekod lengkap sebelum pengesahan mengekalkan akses pintu pagar dan hasil sentiasa sepadan dengan realiti."
                    },
                    "practicePath": "/admin/registrations?error=confirm",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Trạng thái ban đầu của một đăng ký mới tạo là gì?",
                            "en": "What is the initial status of a newly created registration?",
                            "zh": "新创建的报名初始状态是什么？",
                            "th": "สถานะเริ่มต้นของการสมัครที่เพิ่งสร้างคืออะไร?",
                            "id": "Apa status awal pendaftaran yang baru dibuat?",
                            "ms": "Apakah status awal pendaftaran yang baru dicipta?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Chưa xác nhận",
                                    "en": "Unconfirmed",
                                    "zh": "未确认",
                                    "th": "ยังไม่ยืนยัน",
                                    "id": "Belum dikonfirmasi",
                                    "ms": "Belum disahkan"
                                },
                                "correct": true
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Đã cấp MoovPass",
                                    "en": "MoovPass already issued",
                                    "zh": "已发放 MoovPass",
                                    "th": "ออก MoovPass แล้ว",
                                    "id": "MoovPass sudah diterbitkan",
                                    "ms": "MoovPass sudah dikeluarkan"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Đã ghi doanh thu",
                                    "en": "Revenue already recorded",
                                    "zh": "已记录收入",
                                    "th": "บันทึกรายได้แล้ว",
                                    "id": "Pendapatan sudah tercatat",
                                    "ms": "Hasil sudah direkod"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Hoàn tất",
                                    "en": "Completed",
                                    "zh": "已完成",
                                    "th": "เสร็จสมบูรณ์",
                                    "id": "Selesai",
                                    "ms": "Selesai"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Đăng ký mới tạo chỉ là ý định, chưa có giá trị sử dụng cho tới khi được xác nhận thanh toán.",
                            "en": "A newly created registration is only an intent, with no usable value until payment is confirmed.",
                            "zh": "新创建的报名只是意向，在付款确认之前没有实际使用价值。",
                            "th": "การสมัครที่เพิ่งสร้างเป็นเพียงความตั้งใจ ยังไม่มีค่าใช้งานจนกว่าจะยืนยันการชำระเงิน",
                            "id": "Pendaftaran yang baru dibuat hanyalah niat, belum bernilai guna sampai pembayaran dikonfirmasi.",
                            "ms": "Pendaftaran yang baru dicipta hanyalah niat, belum bernilai guna sehingga bayaran disahkan."
                        }
                    },
                    {
                        "question": {
                            "vi": "Xác nhận đăng ký bắt buộc phải có gì? (chọn tất cả đáp án đúng)",
                            "en": "What must be present to confirm a registration? (select all correct answers)",
                            "zh": "确认报名必须具备什么？（选择所有正确答案）",
                            "th": "การยืนยันการสมัครต้องมีอะไรบ้าง? (เลือกคำตอบที่ถูกทั้งหมด)",
                            "id": "Apa yang wajib ada untuk mengonfirmasi pendaftaran? (pilih semua jawaban benar)",
                            "ms": "Apakah yang wajib ada untuk mengesahkan pendaftaran? (pilih semua jawapan betul)"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Tài khoản ngân hàng đã nhận tiền",
                                    "en": "The bank account that received the money",
                                    "zh": "已收款的银行账户",
                                    "th": "บัญชีธนาคารที่รับเงิน",
                                    "id": "Rekening bank yang menerima uang",
                                    "ms": "Akaun bank yang menerima wang"
                                },
                                "correct": true
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Chứng từ thanh toán (ảnh chuyển khoản/phiếu thu)",
                                    "en": "Payment proof (transfer screenshot/receipt)",
                                    "zh": "付款凭证（转账截图/收据）",
                                    "th": "หลักฐานการชำระเงิน (ภาพหน้าจอโอน/ใบเสร็จ)",
                                    "id": "Bukti pembayaran (tangkapan layar transfer/kuitansi)",
                                    "ms": "Bukti bayaran (tangkapan skrin pemindahan/resit)"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Chữ ký tay của phụ huynh trên giấy",
                                    "en": "The parent's handwritten signature on paper",
                                    "zh": "家长在纸质文件上的手写签名",
                                    "th": "ลายเซ็นลายมือของผู้ปกครองบนกระดาษ",
                                    "id": "Tanda tangan tulisan tangan orang tua di atas kertas",
                                    "ms": "Tandatangan tulisan tangan ibu bapa di atas kertas"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Video xác nhận của phụ huynh",
                                    "en": "A video confirmation from the parent",
                                    "zh": "家长的视频确认",
                                    "th": "วิดีโอยืนยันจากผู้ปกครอง",
                                    "id": "Video konfirmasi dari orang tua",
                                    "ms": "Pengesahan video daripada ibu bapa"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Thiếu tài khoản nhận tiền hoặc chứng từ, hệ thống chặn cứng ở tầng server, không có cách nào xác nhận tạm.",
                            "en": "Missing either the receiving account or the proof gets hard-blocked at the server layer — there's no way to confirm partially.",
                            "zh": "缺少收款账户或凭证任一项，都会在服务端被强制拦截，没有办法临时确认。",
                            "th": "หากขาดบัญชีรับเงินหรือหลักฐาน ระบบจะปิดกั้นอย่างเข้มงวดที่ฝั่งเซิร์ฟเวอร์ ไม่มีวิธียืนยันชั่วคราวได้",
                            "id": "Jika rekening penerima atau bukti tidak ada, sistem memblokir ketat di sisi server — tidak ada cara konfirmasi sebagian.",
                            "ms": "Jika akaun penerima atau bukti tiada, sistem menyekat ketat di lapisan pelayan — tiada cara untuk mengesahkan sebahagian."
                        }
                    },
                    {
                        "question": {
                            "vi": "Xác nhận đăng ký thành công sẽ đồng thời làm gì?",
                            "en": "What does a successful confirmation do at the same time?",
                            "zh": "报名确认成功后会同时做什么？",
                            "th": "การยืนยันการสมัครสำเร็จจะทำอะไรพร้อมกัน?",
                            "id": "Apa yang dilakukan sekaligus saat konfirmasi berhasil?",
                            "ms": "Apakah yang dilakukan serentak apabila pengesahan berjaya?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Chỉ ghi doanh thu, MoovPass cấp riêng sau",
                                    "en": "Only records revenue; MoovPass is issued separately later",
                                    "zh": "只记录收入，MoovPass 之后单独发放",
                                    "th": "บันทึกรายได้อย่างเดียว MoovPass จะออกทีหลังแยกต่างหาก",
                                    "id": "Hanya mencatat pendapatan, MoovPass diterbitkan terpisah nanti",
                                    "ms": "Hanya merekod hasil, MoovPass dikeluarkan berasingan kemudian"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Ghi nhận doanh thu (tạo hoá đơn) và cấp MoovPass trong cùng một giao dịch",
                                    "en": "Records revenue (creates an invoice) and issues MoovPass in the same transaction",
                                    "zh": "在同一事务中记录收入（创建发票）并发放 MoovPass",
                                    "th": "บันทึกรายได้ (สร้างใบแจ้งหนี้) และออก MoovPass ในธุรกรรมเดียวกัน",
                                    "id": "Mencatat pendapatan (membuat faktur) dan menerbitkan MoovPass dalam satu transaksi yang sama",
                                    "ms": "Merekod hasil (mencipta invois) dan mengeluarkan MoovPass dalam transaksi yang sama"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Chỉ cấp MoovPass, không liên quan doanh thu",
                                    "en": "Only issues MoovPass, unrelated to revenue",
                                    "zh": "只发放 MoovPass，与收入无关",
                                    "th": "ออก MoovPass เท่านั้น ไม่เกี่ยวกับรายได้",
                                    "id": "Hanya menerbitkan MoovPass, tidak terkait pendapatan",
                                    "ms": "Hanya mengeluarkan MoovPass, tidak berkaitan hasil"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Gửi hoá đơn VAT tự động cho phụ huynh",
                                    "en": "Automatically sends a VAT invoice to the parent",
                                    "zh": "自动向家长发送增值税发票",
                                    "th": "ส่งใบกำกับภาษีให้ผู้ปกครองอัตโนมัติ",
                                    "id": "Otomatis mengirim faktur PPN ke orang tua",
                                    "ms": "Menghantar invois VAT secara automatik kepada ibu bapa"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Đây là 1 giao dịch atomic: ghi doanh thu và cấp MoovPass cùng thành công hoặc cùng thất bại, không có trạng thái lưng chừng.",
                            "en": "This is one atomic transaction: revenue recording and MoovPass issuance succeed or fail together — no in-between state.",
                            "zh": "这是一个原子事务：记录收入和发放 MoovPass 要么同时成功，要么同时失败，没有中间状态。",
                            "th": "นี่คือธุรกรรมอะตอมิกเดียว: การบันทึกรายได้และการออก MoovPass สำเร็จหรือล้มเหลวพร้อมกัน ไม่มีสถานะกึ่งกลาง",
                            "id": "Ini adalah satu transaksi atomik: pencatatan pendapatan dan penerbitan MoovPass berhasil atau gagal bersama — tidak ada status di tengah.",
                            "ms": "Ini ialah satu transaksi atomik: rekod hasil dan pengeluaran MoovPass berjaya atau gagal bersama — tiada status pertengahan."
                        }
                    },
                    {
                        "question": {
                            "vi": "Nếu quên đính chứng từ khi xác nhận, điều gì xảy ra?",
                            "en": "What happens if proof is forgotten during confirmation?",
                            "zh": "确认时若忘记附凭证会发生什么？",
                            "th": "หากลืมแนบหลักฐานตอนยืนยัน จะเกิดอะไรขึ้น?",
                            "id": "Apa yang terjadi jika lupa melampirkan bukti saat konfirmasi?",
                            "ms": "Apakah yang berlaku jika terlupa melampirkan bukti semasa pengesahan?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Hệ thống vẫn xác nhận nhưng đánh dấu thiếu",
                                    "en": "The system still confirms but flags it as incomplete",
                                    "zh": "系统仍会确认，但标记为不完整",
                                    "th": "ระบบจะยืนยันแต่ทำเครื่องหมายว่าไม่ครบ",
                                    "id": "Sistem tetap konfirmasi tapi menandainya belum lengkap",
                                    "ms": "Sistem tetap mengesahkan tetapi menandainya tidak lengkap"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Hệ thống báo lỗi, không lưu gì cả — không tạo hoá đơn, không cấp MoovPass",
                                    "en": "The system errors out and saves nothing — no invoice, no MoovPass",
                                    "zh": "系统报错且不保存任何内容——不创建发票，也不发放 MoovPass",
                                    "th": "ระบบแจ้งข้อผิดพลาดและไม่บันทึกสิ่งใดเลย — ไม่สร้างใบแจ้งหนี้ ไม่ออก MoovPass",
                                    "id": "Sistem error dan tidak menyimpan apa pun — tidak ada faktur, tidak ada MoovPass",
                                    "ms": "Sistem menunjukkan ralat dan tidak menyimpan apa-apa — tiada invois, tiada MoovPass"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "MoovPass vẫn được cấp, chỉ thiếu hoá đơn",
                                    "en": "MoovPass is still issued, just no invoice",
                                    "zh": "MoovPass 仍会发放，只是没有发票",
                                    "th": "MoovPass ยังคงออกให้ ขาดเพียงใบแจ้งหนี้",
                                    "id": "MoovPass tetap diterbitkan, hanya fakturnya tidak ada",
                                    "ms": "MoovPass tetap dikeluarkan, hanya invois tiada"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Hoá đơn vẫn tạo, chỉ thiếu MoovPass",
                                    "en": "The invoice is still created, just no MoovPass",
                                    "zh": "发票仍会创建，只是没有 MoovPass",
                                    "th": "ใบแจ้งหนี้ยังคงสร้าง ขาดเพียง MoovPass",
                                    "id": "Faktur tetap dibuat, hanya MoovPass tidak ada",
                                    "ms": "Invois tetap dicipta, hanya MoovPass tiada"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Vì tính atomic, thiếu chứng từ khiến toàn bộ thao tác bị chặn — không có trạng thái xác nhận một phần.",
                            "en": "Because of atomicity, missing proof blocks the entire action — there is no partially-confirmed state.",
                            "zh": "由于原子性，缺少凭证会导致整个操作被拦截——不存在部分确认的状态。",
                            "th": "เนื่องจากความเป็นอะตอมิก การขาดหลักฐานทำให้การดำเนินการทั้งหมดถูกปิดกั้น — ไม่มีสถานะยืนยันบางส่วน",
                            "id": "Karena sifat atomik, bukti yang hilang memblokir seluruh tindakan — tidak ada status konfirmasi sebagian.",
                            "ms": "Kerana sifat atomik, bukti yang hilang menyekat seluruh tindakan — tiada status pengesahan sebahagian."
                        }
                    },
                    {
                        "question": {
                            "vi": "Vì sao đăng ký được tách khỏi xác nhận thanh toán thành 2 bước riêng?",
                            "en": "Why is registration creation separated from payment confirmation into two steps?",
                            "zh": "为何将创建报名与确认付款分为两个独立步骤？",
                            "th": "เหตุใดการสมัครจึงถูกแยกออกจากการยืนยันการชำระเงินเป็น 2 ขั้นตอน?",
                            "id": "Mengapa pembuatan pendaftaran dipisahkan dari konfirmasi pembayaran menjadi dua langkah?",
                            "ms": "Sebab pendaftaran dipisahkan daripada pengesahan bayaran kepada dua langkah?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Để tăng số bước cho phức tạp",
                                    "en": "Just to make the process more complex",
                                    "zh": "只是为了让流程更复杂",
                                    "th": "เพื่อเพิ่มขั้นตอนให้ซับซ้อน",
                                    "id": "Hanya untuk membuat prosesnya lebih rumit",
                                    "ms": "Hanya untuk menjadikan proses lebih rumit"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Để lễ tân ghi nhận nhu cầu ngay cả khi phụ huynh chưa chuyển khoản xong, mà không làm sai doanh thu/MoovPass",
                                    "en": "So reception can log demand even before payment is finished, without distorting revenue/MoovPass",
                                    "zh": "让前台能在家长尚未完成转账时先记录需求，同时不扭曲收入/MoovPass 数据",
                                    "th": "เพื่อให้พนักงานต้อนรับบันทึกความต้องการได้แม้ผู้ปกครองยังโอนเงินไม่เสร็จ โดยไม่ทำให้รายได้/MoovPass ผิดพลาด",
                                    "id": "Agar resepsionis dapat mencatat permintaan bahkan sebelum pembayaran selesai, tanpa mendistorsi pendapatan/MoovPass",
                                    "ms": "Supaya penyambut tetamu dapat mencatat permintaan walaupun bayaran belum selesai, tanpa memesongkan hasil/MoovPass"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Vì hệ thống không thể xử lý cả hai cùng lúc",
                                    "en": "Because the system can't process both at once",
                                    "zh": "因为系统无法同时处理两者",
                                    "th": "เพราะระบบไม่สามารถประมวลผลทั้งสองอย่างพร้อมกันได้",
                                    "id": "Karena sistem tidak bisa memproses keduanya sekaligus",
                                    "ms": "Kerana sistem tidak boleh memproses kedua-duanya serentak"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Để yêu cầu phụ huynh trả tiền hai lần",
                                    "en": "To require the parent to pay twice",
                                    "zh": "为了要求家长支付两次",
                                    "th": "เพื่อให้ผู้ปกครองต้องจ่ายเงินสองครั้ง",
                                    "id": "Untuk mewajibkan orang tua membayar dua kali",
                                    "ms": "Untuk mewajibkan ibu bapa membayar dua kali"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Tách bước giúp ghi nhận nhu cầu sớm mà không làm lệch số liệu doanh thu hay cấp nhầm MoovPass trước khi tiền thực về.",
                            "en": "Separating the steps captures early demand without distorting revenue figures or issuing MoovPass before the money actually arrives.",
                            "zh": "分步能尽早捕捉需求，同时不会扭曲收入数据，也不会在款项实际到账前误发 MoovPass。",
                            "th": "การแยกขั้นตอนช่วยบันทึกความต้องการได้เร็วโดยไม่ทำให้ตัวเลขรายได้ผิดเพี้ยนหรือออก MoovPass ก่อนเงินเข้าจริง",
                            "id": "Memisahkan langkah menangkap permintaan lebih awal tanpa mendistorsi angka pendapatan atau menerbitkan MoovPass sebelum uang benar-benar masuk.",
                            "ms": "Memisahkan langkah menangkap permintaan lebih awal tanpa memesongkan angka hasil atau mengeluarkan MoovPass sebelum wang benar-benar masuk."
                        }
                    },
                    {
                        "question": {
                            "vi": "MoovPass được tạo tại thời điểm nào?",
                            "en": "At what point is MoovPass created?",
                            "zh": "MoovPass 在何时创建？",
                            "th": "MoovPass ถูกสร้างขึ้นในช่วงเวลาใด?",
                            "id": "Pada titik mana MoovPass dibuat?",
                            "ms": "Pada titik manakah MoovPass dicipta?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Ngay khi tạo đăng ký, trước khi thanh toán",
                                    "en": "Right when the registration is created, before payment",
                                    "zh": "在创建报名的那一刻，付款之前",
                                    "th": "ทันทีที่สร้างการสมัคร ก่อนการชำระเงิน",
                                    "id": "Tepat saat pendaftaran dibuat, sebelum pembayaran",
                                    "ms": "Sejurus pendaftaran dicipta, sebelum bayaran"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Chỉ khi đăng ký được xác nhận thanh toán",
                                    "en": "Only when the registration's payment is confirmed",
                                    "zh": "仅当报名的付款被确认时",
                                    "th": "เมื่อการชำระเงินของการสมัครได้รับการยืนยันเท่านั้น",
                                    "id": "Hanya saat pembayaran pendaftaran dikonfirmasi",
                                    "ms": "Hanya apabila bayaran pendaftaran disahkan"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Khi học viên quét cổng lần đầu",
                                    "en": "When the student first scans the gate",
                                    "zh": "当学员首次刷闸机时",
                                    "th": "เมื่อนักเรียนสแกนประตูครั้งแรก",
                                    "id": "Saat siswa pertama kali scan gerbang",
                                    "ms": "Apabila pelajar mengimbas pintu pagar buat kali pertama"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Vào ngày khai giảng của lớp",
                                    "en": "On the class's first day",
                                    "zh": "在班级开课当天",
                                    "th": "ในวันเปิดคอร์สของชั้นเรียน",
                                    "id": "Pada hari pertama kelas dimulai",
                                    "ms": "Pada hari pertama kelas bermula"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "MoovPass chỉ được tạo lúc xác nhận đăng ký — đây là lý do đăng ký chưa xác nhận sẽ khiến quét cổng bị từ chối.",
                            "en": "MoovPass is only created upon registration confirmation — this is why an unconfirmed registration causes gate scans to be rejected.",
                            "zh": "MoovPass 只在报名被确认时创建——这就是为何未确认的报名会导致闸机扫描被拒绝。",
                            "th": "MoovPass ถูกสร้างขึ้นเฉพาะตอนที่การสมัครได้รับการยืนยัน — นี่คือเหตุผลที่การสมัครที่ยังไม่ยืนยันจะทำให้การสแกนประตูถูกปฏิเสธ",
                            "id": "MoovPass hanya dibuat saat pendaftaran dikonfirmasi — inilah alasan pendaftaran yang belum dikonfirmasi menyebabkan scan gerbang ditolak.",
                            "ms": "MoovPass hanya dicipta apabila pendaftaran disahkan — inilah sebab pendaftaran yang belum disahkan menyebabkan imbasan pintu pagar ditolak."
                        }
                    }
                ]
            }
        },
        {
            "slug": "reception-moovpass-and-gate-issues",
            "title": {
                "vi": "MoovPass và sự cố quét cổng",
                "en": "MoovPass and gate-scan issues",
                "zh": "MoovPass 与闸机扫描问题",
                "th": "MoovPass และปัญหาการสแกนประตู",
                "id": "MoovPass dan masalah pemindaian gerbang",
                "ms": "MoovPass dan isu imbasan pintu pagar"
            },
            "lessons": [
                {
                    "slug": "reception-moovpass-basics",
                    "title": {
                        "vi": "Lượt MoovPass tính từ đâu",
                        "en": "Where MoovPass credits come from",
                        "zh": "MoovPass 次数从何而来",
                        "th": "เครดิต MoovPass มาจากไหน",
                        "id": "Dari mana kredit MoovPass berasal",
                        "ms": "Dari mana kredit MoovPass berasal"
                    },
                    "content": {
                        "vi": "## Lượt MoovPass tính từ đâu\n\nSố lượt MoovPass cấp cho học viên bằng **số buổi học của lớp** (numberOfSessions), và được cấp ngay khi đăng ký được xác nhận thanh toán — không phải cấp trước, không phải cấp sau. Mỗi lần quét cổng vào buổi học trừ đi một lượt.\n\n### Vì sao gắn số lượt với số buổi lớp Gắn trực tiếp với số buổi giúp lượt MoovPass phản ánh đúng những gì phụ huynh đã trả tiền — không thừa, không thiếu, và tự động khớp khi lớp học theo kỳ đóng lại và mở lớp mới.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Lượt MoovPass tính từ đâu\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/moovpass?tab=cards`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Where MoovPass credits come from\n\nThe number of MoovPass credits issued to a student equals the class's **number of sessions**, and they are issued the moment the registration's payment is confirmed — not before, not after. Each gate scan for a session consumes one credit.\n\n### Why credits are tied to session count Tying credits directly to session count keeps MoovPass in sync with exactly what the parent paid for — no more, no less — and it automatically works out when a term-based class closes and a new one opens.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Where MoovPass credits come from\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/moovpass?tab=cards`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## MoovPass 次数从何而来\n\n发放给学员的 MoovPass 次数等于**该班级的课次数**（numberOfSessions），并在报名的付款被确认的那一刻立即发放——不是提前发放，也不是延后发放。每次为某节课刷闸机会扣除一次。\n\n### 为何将次数与课次数绑定 将次数直接与课次数绑定，能让 MoovPass 准确反映家长实际付费的内容——不多不少，并且当按学期开班的课程结课、开新班时能自动对应。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「MoovPass 次数从何而来」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/moovpass?tab=cards`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## เครดิต MoovPass มาจากไหน\n\nจำนวนเครดิต MoovPass ที่ออกให้นักเรียนเท่ากับ **จำนวนคาบเรียนของชั้นเรียน** (numberOfSessions) และจะออกให้ทันทีที่การชำระเงินของการสมัครได้รับการยืนยัน — ไม่ใช่ก่อนหน้านั้น ไม่ใช่หลังจากนั้น การสแกนประตูแต่ละครั้งสำหรับคาบเรียนจะหักเครดิตไปหนึ่งครั้ง\n\n### เหตุใดจึงผูกเครดิตกับจำนวนคาบเรียน การผูกเครดิตโดยตรงกับจำนวนคาบเรียนทำให้ MoovPass สอดคล้องกับสิ่งที่ผู้ปกครองจ่ายเงินไปพอดี — ไม่มากไม่น้อย และจะสอดคล้องอัตโนมัติเมื่อชั้นเรียนแบบตามภาคเรียนปิดคอร์สและเปิดคอร์สใหม่\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"เครดิต MoovPass มาจากไหน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/moovpass?tab=cards`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Dari mana kredit MoovPass berasal\n\nJumlah kredit MoovPass yang diterbitkan untuk siswa sama dengan **jumlah sesi kelas** (numberOfSessions), dan diterbitkan tepat saat pembayaran pendaftaran dikonfirmasi — bukan sebelumnya, bukan sesudahnya. Setiap pemindaian gerbang untuk satu sesi mengurangi satu kredit.\n\n### Mengapa kredit terikat pada jumlah sesi Mengaitkan kredit langsung dengan jumlah sesi menjaga MoovPass tetap sesuai dengan apa yang benar-benar dibayar orang tua — tidak lebih, tidak kurang — dan otomatis cocok saat kelas berbasis semester ditutup dan kelas baru dibuka.\n\n### Cek cepat\n\n- Buka Buka layar praktik.\n- Cocokkan \"Dari mana kredit MoovPass berasal\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/moovpass?tab=cards`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Dari mana kredit MoovPass berasal\n\nBilangan kredit MoovPass yang dikeluarkan untuk pelajar bersamaan dengan **bilangan sesi kelas** (numberOfSessions), dan dikeluarkan sebaik sahaja bayaran pendaftaran disahkan — bukan sebelumnya, bukan selepasnya. Setiap imbasan pintu pagar untuk satu sesi menolak satu kredit.\n\n### Sebab kredit terikat pada bilangan sesi Mengaitkan kredit terus dengan bilangan sesi mengekalkan MoovPass sentiasa sepadan dengan apa yang dibayar oleh ibu bapa — tidak lebih, tidak kurang — dan secara automatik bertepatan apabila kelas berasaskan semester ditutup dan kelas baharu dibuka."
                    },
                    "practicePath": "/admin/moovpass?tab=cards",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-moovpass-expiry-first-scan",
                    "title": {
                        "vi": "Hạn dùng tính từ lần quét đầu tiên",
                        "en": "Expiry counts from the first scan",
                        "zh": "有效期从首次扫描起算",
                        "th": "วันหมดอายุนับจากการสแกนครั้งแรก",
                        "id": "Masa berlaku dihitung sejak pemindaian pertama",
                        "ms": "Tempoh sah dikira dari imbasan pertama"
                    },
                    "content": {
                        "vi": "## Hạn dùng tính từ lần quét đầu tiên\n\nHạn dùng của MoovPass **không** tính từ ngày cấp (lúc xác nhận đăng ký), mà tính từ **lần quét cổng đầu tiên** của học viên. Nếu học viên chưa từng quét, hạn dùng chưa bắt đầu chạy.\n\n### Vì sao không tính từ ngày cấp Phụ huynh có thể đăng ký và xác nhận thanh toán trước ngày khai giảng khá lâu. Nếu tính hạn từ ngày cấp, học viên có thể mất oan vài buổi học đầu chỉ vì đăng ký sớm. Tính từ lần quét đầu tiên đảm bảo học viên dùng đủ số buổi đã trả tiền.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Hạn dùng tính từ lần quét đầu tiên\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/moovpass?rule=first-scan`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Expiry counts from the first scan\n\nMoovPass expiry does **not** count from the issue date (when the registration was confirmed), but from the student's **first gate scan**. If the student has never scanned, the expiry clock hasn't started.\n\n### Why not count from the issue date A parent may register and confirm payment well before the course actually starts. Counting expiry from the issue date could unfairly cost a student their first few sessions just for registering early. Counting from the first scan ensures the student gets the full number of sessions they paid for.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Expiry counts from the first scan\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/moovpass?rule=first-scan`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 有效期从首次扫描起算\n\nMoovPass 的有效期**不**从发放日期（报名被确认时）起算，而是从学员**首次在闸机扫描**的那一刻起算。如果学员从未扫描过，有效期计时尚未开始。\n\n### 为何不从发放日期起算 家长可能在课程实际开始前很久就完成报名和付款确认。如果从发放日期起算有效期，学员可能会因为提前报名而白白错过最初的几节课。从首次扫描起算能确保学员用满已付费的全部课次。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「有效期从首次扫描起算」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/moovpass?rule=first-scan`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## วันหมดอายุนับจากการสแกนครั้งแรก\n\nวันหมดอายุของ MoovPass **ไม่ได้** นับจากวันที่ออก (ตอนยืนยันการสมัคร) แต่นับจาก **การสแกนประตูครั้งแรก** ของนักเรียน หากนักเรียนยังไม่เคยสแกน วันหมดอายุก็ยังไม่เริ่มนับ\n\n### เหตุใดจึงไม่นับจากวันที่ออก ผู้ปกครองอาจสมัครและยืนยันการชำระเงินไว้ล่วงหน้านานก่อนวันเปิดคอร์สจริง หากนับวันหมดอายุจากวันที่ออก นักเรียนอาจเสียคาบเรียนแรกๆ ไปอย่างไม่เป็นธรรมเพียงเพราะสมัครเร็ว การนับจากการสแกนครั้งแรกช่วยให้นักเรียนได้ใช้ครบจำนวนคาบที่จ่ายเงินไป\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"วันหมดอายุนับจากการสแกนครั้งแรก\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/moovpass?rule=first-scan`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Masa berlaku dihitung sejak pemindaian pertama\n\nMasa berlaku MoovPass **tidak** dihitung dari tanggal penerbitan (saat pendaftaran dikonfirmasi), melainkan dari **pemindaian gerbang pertama** siswa. Jika siswa belum pernah scan, hitungan masa berlaku belum dimulai.\n\n### Mengapa tidak dihitung dari tanggal penerbitan Orang tua bisa mendaftar dan mengonfirmasi pembayaran jauh sebelum kursus benar-benar dimulai. Jika masa berlaku dihitung dari tanggal penerbitan, siswa bisa dirugikan kehilangan beberapa sesi pertama hanya karena mendaftar lebih awal. Menghitung dari pemindaian pertama memastikan siswa mendapat seluruh jumlah sesi yang telah dibayar.",
                        "ms": "## Tempoh sah dikira dari imbasan pertama\n\nTempoh sah MoovPass **tidak** dikira dari tarikh pengeluaran (semasa pendaftaran disahkan), sebaliknya dari **imbasan pintu pagar pertama** pelajar. Jika pelajar belum pernah mengimbas, kiraan tempoh sah belum bermula.\n\n### Sebab tidak dikira dari tarikh pengeluaran Ibu bapa mungkin mendaftar dan mengesahkan bayaran jauh sebelum kursus sebenarnya bermula. Jika tempoh sah dikira dari tarikh pengeluaran, pelajar mungkin kehilangan beberapa sesi pertama secara tidak adil hanya kerana mendaftar awal. Mengira dari imbasan pertama memastikan pelajar mendapat jumlah penuh sesi yang telah dibayar."
                    },
                    "practicePath": "/admin/moovpass?rule=first-scan",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-gate-issue-unconfirmed-registration",
                    "title": {
                        "vi": "Sự cố 1: đăng ký chưa xác nhận",
                        "en": "Issue 1: unconfirmed registration",
                        "zh": "问题一：报名尚未确认",
                        "th": "ปัญหาที่ 1: การสมัครยังไม่ยืนยัน",
                        "id": "Masalah 1: pendaftaran belum dikonfirmasi",
                        "ms": "Isu 1: pendaftaran belum disahkan"
                    },
                    "content": {
                        "vi": "## Sự cố 1: đăng ký chưa xác nhận\n\nSự cố phổ biến nhất tại cổng: phụ huynh đã đăng ký nhưng **chưa xác nhận thanh toán** (thiếu chứng từ hoặc lễ tân chưa xử lý kịp) — quét cổng báo lỗi kiểu 'không tìm thấy thẻ'. Đây là hệ quả trực tiếp của việc MoovPass chỉ được tạo lúc xác nhận đăng ký, không phải lúc tạo đăng ký.\n\n### Cách xử lý tại quầy Kiểm tra bản ghi đăng ký của học viên trong **Registrations**: nếu đúng là chưa xác nhận, xin chứng từ thanh toán từ phụ huynh (hoặc xác minh đã chuyển khoản) rồi xác nhận ngay để cấp MoovPass, thay vì mở cổng thủ công.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Sự cố 1: đăng ký chưa xác nhận\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/scan?issue=unconfirmed-registration`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Issue 1: unconfirmed registration\n\nThe most common gate issue: a parent has registered but **payment hasn't been confirmed yet** (missing proof, or reception hasn't processed it) — the gate scan fails with something like 'card not found.' This is a direct consequence of MoovPass only being created at confirmation, not at registration creation.\n\n### How to handle it at the counter Check the student's record in **Registrations**: if it truly is unconfirmed, ask the parent for payment proof (or verify the transfer) and confirm right away so MoovPass gets issued, rather than manually opening the gate.",
                        "zh": "## 问题一：报名尚未确认\n\n闸机处最常见的问题：家长已报名但**尚未确认付款**（缺凭证，或前台还未来得及处理）——刷闸机时报错，提示类似'未找到卡'。这是 MoovPass 只在确认时创建、而非在创建报名时创建的直接结果。\n\n### 前台处理方法 在**报名**中查看该学员的报名记录：如果确实尚未确认，向家长索取付款凭证（或核实转账已完成），然后立即确认以发放 MoovPass，而不是手动放行闸机。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「问题一：报名尚未确认」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/scan?issue=unconfirmed-registration`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ปัญหาที่ 1: การสมัครยังไม่ยืนยัน\n\nปัญหาที่พบบ่อยที่สุดที่ประตู: ผู้ปกครองสมัครแล้วแต่ **ยังไม่ได้ยืนยันการชำระเงิน** (ขาดหลักฐาน หรือพนักงานต้อนรับยังดำเนินการไม่ทัน) — การสแกนประตูจะแจ้งข้อผิดพลาดประมาณ 'ไม่พบบัตร' นี่เป็นผลโดยตรงจากการที่ MoovPass ถูกสร้างเฉพาะตอนยืนยัน ไม่ใช่ตอนสร้างการสมัคร\n\n### วิธีจัดการที่เคาน์เตอร์ ตรวจสอบรายการสมัครของนักเรียนใน **การสมัคร**: หากยังไม่ยืนยันจริง ให้ขอหลักฐานการชำระเงินจากผู้ปกครอง (หรือตรวจสอบว่าโอนแล้ว) แล้วยืนยันทันทีเพื่อออก MoovPass แทนการเปิดประตูด้วยมือ\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"ปัญหาที่ 1: การสมัครยังไม่ยืนยัน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/scan?issue=unconfirmed-registration`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Masalah 1: pendaftaran belum dikonfirmasi\n\nMasalah paling umum di gerbang: orang tua sudah mendaftar tapi **pembayaran belum dikonfirmasi** (bukti kurang, atau resepsionis belum sempat memprosesnya) — scan gerbang gagal dengan pesan semacam 'kartu tidak ditemukan.' Ini akibat langsung dari MoovPass yang hanya dibuat saat konfirmasi, bukan saat pendaftaran dibuat.\n\n### Cara menanganinya di meja depan Periksa data pendaftaran siswa di **Pendaftaran**: jika memang belum dikonfirmasi, minta bukti pembayaran dari orang tua (atau verifikasi transfernya) lalu segera konfirmasi agar MoovPass diterbitkan, alih-alih membuka gerbang secara manual.",
                        "ms": "## Isu 1: pendaftaran belum disahkan\n\nIsu paling biasa di pintu pagar: ibu bapa sudah mendaftar tetapi **bayaran belum disahkan** (bukti kurang, atau penyambut tetamu belum sempat memprosesnya) — imbasan pintu pagar gagal dengan mesej seperti 'kad tidak dijumpai.' Ini kesan langsung daripada MoovPass yang hanya dicipta semasa pengesahan, bukan semasa pendaftaran dicipta.\n\n### Cara mengendalikannya di kaunter Semak rekod pendaftaran pelajar di **Pendaftaran**: jika memang belum disahkan, minta bukti bayaran daripada ibu bapa (atau sahkan pemindahan telah dibuat) kemudian sahkan segera supaya MoovPass dikeluarkan, bukannya membuka pintu pagar secara manual."
                    },
                    "practicePath": "/admin/scan?issue=unconfirmed-registration",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-gate-issue-expired-or-wrong-class",
                    "title": {
                        "vi": "Sự cố 2 và 3: hết lượt và sai lớp",
                        "en": "Issues 2 and 3: no credits left, wrong class",
                        "zh": "问题二与三：次数用尽、班级不符",
                        "th": "ปัญหาที่ 2 และ 3: เครดิตหมดและชั้นเรียนไม่ตรง",
                        "id": "Masalah 2 dan 3: kredit habis dan kelas salah",
                        "ms": "Isu 2 dan 3: kredit habis dan kelas salah"
                    },
                    "content": {
                        "vi": "## Sự cố 2 và 3: hết lượt và sai lớp\n\nHai sự cố quét cổng khác lễ tân hay gặp: (2) **hết lượt MoovPass** — học viên đã dùng hết số buổi đã trả tiền và cần đăng ký kỳ mới; (3) **quét nhầm cơ sở/lớp** — thẻ được cấp cho lớp/cơ sở khác, không dùng được ở đây.\n\n### Cách xử lý Với hết lượt: kiểm tra lịch sử tại **MoovPass**, giải thích rõ cho phụ huynh và hướng dẫn đăng ký kỳ mới nếu muốn học tiếp. Với sai lớp/cơ sở: xác nhận đúng lớp học viên đang theo trong **Students**, tránh tự ý 'mở cổng' thay cho hệ thống vì sẽ làm sai lệch dữ liệu điểm danh.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Sự cố 2 và 3: hết lượt và sai lớp\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/scan?issue=expired-or-wrong-class`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Issues 2 and 3: no credits left, wrong class\n\nTwo other common gate-scan issues reception faces: (2) **credits exhausted** — the student has used up the sessions they paid for and needs a new-term registration; (3) **scanning at the wrong branch/class** — the pass was issued for a different class/branch and doesn't work here.\n\n### How to handle them For exhausted credits: check history in **MoovPass**, explain clearly to the parent, and guide them to register for a new term if they want to continue. For wrong class/branch: confirm the student's actual class in **Students**, and avoid manually 'opening the gate' in place of the system, since that would distort attendance data.",
                        "zh": "## 问题二与三：次数用尽、班级不符\n\n前台还常遇到另外两种闸机扫描问题：（2）**MoovPass 次数用尽**——学员已用完已付费的课次，需要报名新一期；（3）**扫描到错误的分校/班级**——该卡是为其他班级/分校发放的，在此处无法使用。\n\n### 处理方法 次数用尽时：在 **MoovPass** 中查看历史记录，向家长清楚解释，并引导其如需继续上课需报名新一期。班级/分校不符时：在**学员**中确认该学员实际所在的班级，避免自行'手动放行'代替系统操作，因为这会使考勤数据失真。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「问题二与三：次数用尽、班级不符」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/scan?issue=expired-or-wrong-class`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ปัญหาที่ 2 และ 3: เครดิตหมดและชั้นเรียนไม่ตรง\n\nปัญหาการสแกนประตูอีก 2 อย่างที่พนักงานต้อนรับพบบ่อย: (2) **เครดิต MoovPass หมด** — นักเรียนใช้คาบเรียนที่จ่ายเงินไปหมดแล้วและต้องสมัครภาคเรียนใหม่; (3) **สแกนผิดสาขา/ชั้นเรียน** — บัตรถูกออกให้ชั้นเรียน/สาขาอื่น ใช้ที่นี่ไม่ได้\n\n### วิธีจัดการ กรณีเครดิตหมด: ตรวจสอบประวัติใน **MoovPass** อธิบายให้ผู้ปกครองเข้าใจชัดเจน และแนะนำให้สมัครภาคเรียนใหม่หากต้องการเรียนต่อ กรณีชั้นเรียน/สาขาไม่ตรง: ยืนยันชั้นเรียนที่แท้จริงของนักเรียนใน **นักเรียน** หลีกเลี่ยงการ 'เปิดประตู' ด้วยตนเองแทนระบบ เพราะจะทำให้ข้อมูลการเข้าเรียนคลาดเคลื่อน\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"ปัญหาที่ 2 และ 3: เครดิตหมดและชั้นเรียนไม่ตรง\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/scan?issue=expired-or-wrong-class`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Masalah 2 dan 3: kredit habis dan kelas salah\n\nDua masalah pemindaian gerbang lain yang sering dihadapi resepsionis: (2) **kredit MoovPass habis** — siswa telah menghabiskan sesi yang dibayar dan perlu mendaftar semester baru; (3) **scan di cabang/kelas yang salah** — kartu diterbitkan untuk kelas/cabang lain dan tidak berfungsi di sini.\n\n### Cara menanganinya Untuk kredit habis: periksa riwayat di **MoovPass**, jelaskan dengan jelas ke orang tua, dan arahkan untuk mendaftar semester baru jika ingin melanjutkan. Untuk kelas/cabang salah: konfirmasi kelas sebenarnya siswa di **Siswa**, hindari 'membuka gerbang' secara manual menggantikan sistem karena akan membuat data kehadiran menjadi tidak akurat.",
                        "ms": "## Isu 2 dan 3: kredit habis dan kelas salah\n\nDua isu imbasan pintu pagar lain yang kerap dihadapi penyambut tetamu: (2) **kredit MoovPass habis** — pelajar telah menghabiskan sesi yang dibayar dan perlu mendaftar semester baharu; (3) **mengimbas di cawangan/kelas yang salah** — kad dikeluarkan untuk kelas/cawangan lain dan tidak berfungsi di sini.\n\n### Cara mengendalikannya Untuk kredit habis: semak sejarah dalam **MoovPass**, terangkan dengan jelas kepada ibu bapa, dan bimbing mereka mendaftar semester baharu jika mahu meneruskan. Untuk kelas/cawangan salah: sahkan kelas sebenar pelajar dalam **Pelajar**, elakkan 'membuka pintu pagar' secara manual menggantikan sistem kerana ia akan memesongkan data kehadiran."
                    },
                    "practicePath": "/admin/scan?issue=expired-or-wrong-class",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Số lượt MoovPass cấp cho học viên bằng gì?",
                            "en": "What determines the number of MoovPass credits issued to a student?",
                            "zh": "发放给学员的 MoovPass 次数由什么决定？",
                            "th": "จำนวนเครดิต MoovPass ที่ออกให้นักเรียนขึ้นอยู่กับอะไร?",
                            "id": "Apa yang menentukan jumlah kredit MoovPass yang diterbitkan untuk siswa?",
                            "ms": "Apakah yang menentukan bilangan kredit MoovPass yang dikeluarkan untuk pelajar?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Số buổi học của lớp (numberOfSessions)",
                                    "en": "The class's number of sessions (numberOfSessions)",
                                    "zh": "班级的课次数（numberOfSessions）",
                                    "th": "จำนวนคาบเรียนของชั้นเรียน (numberOfSessions)",
                                    "id": "Jumlah sesi kelas (numberOfSessions)",
                                    "ms": "Bilangan sesi kelas (numberOfSessions)"
                                },
                                "correct": true
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Số tiền phụ huynh đã trả",
                                    "en": "The amount of money the parent paid",
                                    "zh": "家长已支付的金额",
                                    "th": "จำนวนเงินที่ผู้ปกครองจ่าย",
                                    "id": "Jumlah uang yang dibayar orang tua",
                                    "ms": "Jumlah wang yang dibayar ibu bapa"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Số ngày trong tháng",
                                    "en": "The number of days in the month",
                                    "zh": "当月的天数",
                                    "th": "จำนวนวันในเดือน",
                                    "id": "Jumlah hari dalam sebulan",
                                    "ms": "Bilangan hari dalam sebulan"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Do lễ tân tự chọn mỗi lần cấp",
                                    "en": "Whatever reception chooses each time it issues",
                                    "zh": "由前台每次自行选择",
                                    "th": "พนักงานต้อนรับเลือกเองทุกครั้งที่ออก",
                                    "id": "Ditentukan resepsionis setiap kali menerbitkan",
                                    "ms": "Dipilih sendiri oleh penyambut tetamu setiap kali mengeluarkan"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Lượt MoovPass gắn trực tiếp với số buổi của lớp để phản ánh đúng những gì phụ huynh đã trả tiền.",
                            "en": "MoovPass credits are tied directly to the class's session count to accurately reflect what the parent paid for.",
                            "zh": "MoovPass 次数直接与班级课次数绑定，以准确反映家长实际付费的内容。",
                            "th": "เครดิต MoovPass ผูกโดยตรงกับจำนวนคาบเรียนของชั้นเรียนเพื่อสะท้อนสิ่งที่ผู้ปกครองจ่ายเงินไปอย่างถูกต้อง",
                            "id": "Kredit MoovPass terikat langsung dengan jumlah sesi kelas untuk mencerminkan dengan akurat apa yang dibayar orang tua.",
                            "ms": "Kredit MoovPass terikat terus dengan bilangan sesi kelas untuk mencerminkan dengan tepat apa yang dibayar oleh ibu bapa."
                        }
                    },
                    {
                        "question": {
                            "vi": "Hạn dùng MoovPass tính từ đâu?",
                            "en": "What does MoovPass expiry count from?",
                            "zh": "MoovPass 有效期从哪里开始计算？",
                            "th": "วันหมดอายุของ MoovPass นับจากอะไร?",
                            "id": "Masa berlaku MoovPass dihitung dari apa?",
                            "ms": "Tempoh sah MoovPass dikira dari apa?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Ngày đăng ký được tạo",
                                    "en": "The date the registration was created",
                                    "zh": "报名创建的日期",
                                    "th": "วันที่สร้างการสมัคร",
                                    "id": "Tanggal pendaftaran dibuat",
                                    "ms": "Tarikh pendaftaran dicipta"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Ngày đăng ký được xác nhận (ngày cấp thẻ)",
                                    "en": "The date the registration was confirmed (issue date)",
                                    "zh": "报名被确认的日期（发卡日期）",
                                    "th": "วันที่การสมัครได้รับการยืนยัน (วันที่ออกบัตร)",
                                    "id": "Tanggal pendaftaran dikonfirmasi (tanggal penerbitan)",
                                    "ms": "Tarikh pendaftaran disahkan (tarikh pengeluaran)"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Lần quét cổng đầu tiên của học viên",
                                    "en": "The student's first gate scan",
                                    "zh": "学员首次闸机扫描",
                                    "th": "การสแกนประตูครั้งแรกของนักเรียน",
                                    "id": "Pemindaian gerbang pertama siswa",
                                    "ms": "Imbasan pintu pagar pertama pelajar"
                                },
                                "correct": true
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Ngày khai giảng ghi trong Chương trình",
                                    "en": "The course-open date recorded in the Program",
                                    "zh": "项目中记录的开课日期",
                                    "th": "วันเปิดคอร์สที่บันทึกในโปรแกรม",
                                    "id": "Tanggal pembukaan kursus yang tercatat di Program",
                                    "ms": "Tarikh pembukaan kursus yang direkodkan dalam Program"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Tính từ lần quét đầu tiên đảm bảo học viên dùng đủ số buổi đã trả, kể cả khi đăng ký sớm trước ngày khai giảng.",
                            "en": "Counting from the first scan ensures the student gets the full sessions paid for, even if they registered well before the course started.",
                            "zh": "从首次扫描起算能确保学员用满已付费的全部课次，即使提前很久报名也不受影响。",
                            "th": "การนับจากการสแกนครั้งแรกช่วยให้นักเรียนได้ใช้ครบจำนวนคาบที่จ่ายเงินไป แม้จะสมัครล่วงหน้าก่อนวันเปิดคอร์สก็ตาม",
                            "id": "Menghitung dari pemindaian pertama memastikan siswa mendapat seluruh sesi yang dibayar, meski mendaftar jauh sebelum kursus dimulai.",
                            "ms": "Mengira dari imbasan pertama memastikan pelajar mendapat sepenuhnya sesi yang dibayar, walaupun mendaftar jauh sebelum kursus bermula."
                        }
                    },
                    {
                        "question": {
                            "vi": "Sự cố phổ biến nhất tại cổng là gì?",
                            "en": "What is the most common gate-scan issue?",
                            "zh": "闸机处最常见的问题是什么？",
                            "th": "ปัญหาที่พบบ่อยที่สุดที่ประตูคืออะไร?",
                            "id": "Apa masalah pemindaian gerbang yang paling umum?",
                            "ms": "Apakah isu imbasan pintu pagar paling biasa?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Đăng ký chưa xác nhận thanh toán nên chưa có MoovPass",
                                    "en": "The registration isn't payment-confirmed yet, so no MoovPass exists",
                                    "zh": "报名尚未确认付款，因此还没有 MoovPass",
                                    "th": "การสมัครยังไม่ยืนยันการชำระเงิน จึงยังไม่มี MoovPass",
                                    "id": "Pendaftaran belum dikonfirmasi pembayarannya, sehingga MoovPass belum ada",
                                    "ms": "Pendaftaran belum disahkan bayarannya, jadi MoovPass belum wujud"
                                },
                                "correct": true
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Cổng quét bị mất điện",
                                    "en": "The gate scanner lost power",
                                    "zh": "闸机断电",
                                    "th": "ประตูสแกนไฟดับ",
                                    "id": "Gerbang scan kehilangan daya",
                                    "ms": "Pengimbas pintu pagar kehilangan kuasa"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Wifi trung tâm bị chậm",
                                    "en": "The center's wifi is slow",
                                    "zh": "中心的 WiFi 速度慢",
                                    "th": "วายฟายของศูนย์ช้า",
                                    "id": "Wifi pusat lambat",
                                    "ms": "Wifi pusat perlahan"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Học viên quên mang thẻ giấy",
                                    "en": "The student forgot a paper card",
                                    "zh": "学员忘带纸质卡",
                                    "th": "นักเรียนลืมนำบัตรกระดาษมา",
                                    "id": "Siswa lupa membawa kartu kertas",
                                    "ms": "Pelajar terlupa membawa kad kertas"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Vì MoovPass chỉ tạo lúc xác nhận đăng ký, đăng ký chưa xác nhận là nguyên nhân phổ biến nhất khiến quét cổng báo không tìm thấy thẻ.",
                            "en": "Since MoovPass is only created at confirmation, an unconfirmed registration is the most common reason a gate scan reports no card found.",
                            "zh": "由于 MoovPass 只在确认时创建，未确认的报名是导致闸机扫描报'未找到卡'的最常见原因。",
                            "th": "เนื่องจาก MoovPass ถูกสร้างเฉพาะตอนยืนยัน การสมัครที่ยังไม่ยืนยันจึงเป็นสาเหตุที่พบบ่อยที่สุดที่ทำให้การสแกนประตูแจ้งว่าไม่พบบัตร",
                            "id": "Karena MoovPass hanya dibuat saat konfirmasi, pendaftaran yang belum dikonfirmasi adalah alasan paling umum scan gerbang melaporkan kartu tidak ditemukan.",
                            "ms": "Kerana MoovPass hanya dicipta semasa pengesahan, pendaftaran yang belum disahkan adalah sebab paling biasa imbasan pintu pagar melaporkan kad tidak dijumpai."
                        }
                    },
                    {
                        "question": {
                            "vi": "Khi học viên hết lượt MoovPass, lễ tân nên làm gì?",
                            "en": "When a student runs out of MoovPass credits, what should reception do?",
                            "zh": "当学员 MoovPass 次数用尽时，前台应该怎么做？",
                            "th": "เมื่อนักเรียนใช้เครดิต MoovPass หมด พนักงานต้อนรับควรทำอย่างไร?",
                            "id": "Saat kredit MoovPass siswa habis, apa yang harus dilakukan resepsionis?",
                            "ms": "Apabila kredit MoovPass pelajar habis, apakah yang perlu dilakukan penyambut tetamu?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Tự mở cổng thủ công thay hệ thống",
                                    "en": "Manually open the gate themselves, bypassing the system",
                                    "zh": "自行手动放行闸机，绕过系统",
                                    "th": "เปิดประตูด้วยตนเองแทนระบบ",
                                    "id": "Membuka gerbang secara manual sendiri, melewati sistem",
                                    "ms": "Membuka pintu pagar secara manual sendiri, melangkau sistem"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Kiểm tra lịch sử tại MoovPass, giải thích cho phụ huynh và hướng dẫn đăng ký kỳ mới",
                                    "en": "Check history in MoovPass, explain to the parent, and guide them to register a new term",
                                    "zh": "在 MoovPass 中查看历史记录，向家长解释并引导报名新一期",
                                    "th": "ตรวจประวัติใน MoovPass อธิบายให้ผู้ปกครองเข้าใจ และแนะนำให้สมัครภาคเรียนใหม่",
                                    "id": "Memeriksa riwayat di MoovPass, menjelaskan ke orang tua, dan mengarahkan mendaftar semester baru",
                                    "ms": "Menyemak sejarah dalam MoovPass, menerangkan kepada ibu bapa, dan membimbing mendaftar semester baharu"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Xoá lịch sử quét để reset",
                                    "en": "Delete scan history to reset it",
                                    "zh": "删除扫描历史以重置",
                                    "th": "ลบประวัติการสแกนเพื่อรีเซ็ต",
                                    "id": "Menghapus riwayat scan untuk mereset",
                                    "ms": "Memadam sejarah imbasan untuk menetapkan semula"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Cấp thêm lượt mà không cần đăng ký mới",
                                    "en": "Grant extra credits without a new registration",
                                    "zh": "在没有新报名的情况下增发次数",
                                    "th": "ให้เครดิตเพิ่มโดยไม่ต้องสมัครใหม่",
                                    "id": "Memberikan kredit tambahan tanpa pendaftaran baru",
                                    "ms": "Memberikan kredit tambahan tanpa pendaftaran baharu"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Không tự ý mở cổng hay cấp thêm lượt ngoài quy trình — luôn dựa vào lịch sử thật và hướng dẫn đăng ký kỳ mới đúng quy trình.",
                            "en": "Never manually open the gate or grant extra credits outside the process — always rely on actual history and guide a proper new-term registration.",
                            "zh": "不要自行放行闸机或在流程之外增发次数——务必依据真实历史记录，并按正规流程引导报名新一期。",
                            "th": "อย่าเปิดประตูเองหรือให้เครดิตเพิ่มนอกขั้นตอน — ต้องอ้างอิงประวัติจริงเสมอและแนะนำการสมัครภาคเรียนใหม่ตามขั้นตอนที่ถูกต้อง",
                            "id": "Jangan membuka gerbang sendiri atau memberi kredit tambahan di luar proses — selalu andalkan riwayat yang sebenarnya dan arahkan pendaftaran semester baru sesuai prosedur.",
                            "ms": "Jangan membuka pintu pagar sendiri atau memberi kredit tambahan di luar proses — sentiasa bergantung pada sejarah sebenar dan bimbing pendaftaran semester baharu mengikut prosedur."
                        }
                    },
                    {
                        "question": {
                            "vi": "Học viên quét nhầm ở cơ sở khác, lỗi này gọi là gì?",
                            "en": "A student scans at the wrong branch — what is this issue called?",
                            "zh": "学员在错误的分校扫描，这个问题叫什么？",
                            "th": "นักเรียนสแกนผิดสาขา ปัญหานี้เรียกว่าอะไร?",
                            "id": "Siswa scan di cabang yang salah, masalah ini disebut apa?",
                            "ms": "Pelajar mengimbas di cawangan yang salah, isu ini dipanggil apa?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Hết lượt MoovPass",
                                    "en": "Credits exhausted",
                                    "zh": "MoovPass 次数用尽",
                                    "th": "เครดิต MoovPass หมด",
                                    "id": "Kredit MoovPass habis",
                                    "ms": "Kredit MoovPass habis"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Đăng ký chưa xác nhận",
                                    "en": "Unconfirmed registration",
                                    "zh": "报名尚未确认",
                                    "th": "การสมัครยังไม่ยืนยัน",
                                    "id": "Pendaftaran belum dikonfirmasi",
                                    "ms": "Pendaftaran belum disahkan"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Quét nhầm cơ sở/lớp — thẻ cấp cho lớp/cơ sở khác",
                                    "en": "Wrong-branch/class scan — the pass was issued for a different class/branch",
                                    "zh": "扫描到错误的分校/班级——该卡是为其他班级/分校发放的",
                                    "th": "สแกนผิดสาขา/ชั้นเรียน — บัตรถูกออกให้ชั้นเรียน/สาขาอื่น",
                                    "id": "Scan di kelas/cabang salah — kartu diterbitkan untuk kelas/cabang lain",
                                    "ms": "Imbasan kelas/cawangan salah — kad dikeluarkan untuk kelas/cawangan lain"
                                },
                                "correct": true
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Lỗi kết nối mạng",
                                    "en": "Network connection error",
                                    "zh": "网络连接错误",
                                    "th": "ข้อผิดพลาดการเชื่อมต่อเครือข่าย",
                                    "id": "Kesalahan koneksi jaringan",
                                    "ms": "Ralat sambungan rangkaian"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Đây là sự cố thứ ba lễ tân hay gặp: thẻ được cấp cho một lớp/cơ sở cụ thể, không dùng chéo được ở nơi khác.",
                            "en": "This is the third common issue reception faces: the pass is issued for a specific class/branch and can't be used elsewhere.",
                            "zh": "这是前台常遇到的第三种问题：卡是为特定班级/分校发放的，不能跨点使用。",
                            "th": "นี่คือปัญหาที่สามที่พนักงานต้อนรับพบบ่อย: บัตรถูกออกให้ชั้นเรียน/สาขาเฉพาะ ใช้ข้ามที่อื่นไม่ได้",
                            "id": "Ini adalah masalah ketiga yang sering dihadapi resepsionis: kartu diterbitkan untuk kelas/cabang tertentu dan tidak bisa dipakai di tempat lain.",
                            "ms": "Ini ialah isu ketiga yang kerap dihadapi penyambut tetamu: kad dikeluarkan untuk kelas/cawangan tertentu dan tidak boleh digunakan di tempat lain."
                        }
                    },
                    {
                        "question": {
                            "vi": "Vì sao lễ tân không nên tự ý 'mở cổng' thay hệ thống khi gặp sự cố?",
                            "en": "Why shouldn't reception manually 'open the gate' in place of the system during an issue?",
                            "zh": "为何前台在遇到问题时不应自行'放行闸机'代替系统？",
                            "th": "เหตุใดพนักงานต้อนรับจึงไม่ควร 'เปิดประตู' เองแทนระบบเมื่อเจอปัญหา?",
                            "id": "Mengapa resepsionis tidak boleh 'membuka gerbang' sendiri menggantikan sistem saat ada masalah?",
                            "ms": "Sebab penyambut tetamu tidak sepatutnya 'membuka pintu pagar' sendiri menggantikan sistem apabila menghadapi isu?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Vì sẽ làm sai lệch dữ liệu điểm danh và lượt MoovPass thực tế",
                                    "en": "Because it distorts real attendance data and MoovPass credit counts",
                                    "zh": "因为这会使实际考勤数据和 MoovPass 次数产生偏差",
                                    "th": "เพราะจะทำให้ข้อมูลการเข้าเรียนและจำนวนเครดิต MoovPass ที่แท้จริงคลาดเคลื่อน",
                                    "id": "Karena akan mendistorsi data kehadiran dan jumlah kredit MoovPass yang sebenarnya",
                                    "ms": "Kerana akan memesongkan data kehadiran dan bilangan kredit MoovPass sebenar"
                                },
                                "correct": true
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Vì lễ tân không có chìa khoá cổng",
                                    "en": "Because reception doesn't have a gate key",
                                    "zh": "因为前台没有闸机钥匙",
                                    "th": "เพราะพนักงานต้อนรับไม่มีกุญแจประตู",
                                    "id": "Karena resepsionis tidak punya kunci gerbang",
                                    "ms": "Kerana penyambut tetamu tidak mempunyai kunci pintu pagar"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Vì cổng chỉ mở được bằng vân tay chủ trung tâm",
                                    "en": "Because the gate only opens with the owner's fingerprint",
                                    "zh": "因为闸机只能用中心负责人的指纹开启",
                                    "th": "เพราะประตูเปิดได้ด้วยลายนิ้วมือเจ้าของศูนย์เท่านั้น",
                                    "id": "Karena gerbang hanya bisa dibuka dengan sidik jari pemilik pusat",
                                    "ms": "Kerana pintu pagar hanya boleh dibuka dengan cap jari pemilik pusat"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Vì việc đó thuộc quyền của ACADEMIC",
                                    "en": "Because that's ACADEMIC's job",
                                    "zh": "因为那是 ACADEMIC 的职责",
                                    "th": "เพราะเป็นหน้าที่ของ ACADEMIC",
                                    "id": "Karena itu tugas ACADEMIC",
                                    "ms": "Kerana itu tugas ACADEMIC"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Quét cổng là nguồn dữ liệu điểm danh và tiêu hao lượt MoovPass thật; can thiệp thủ công phá vỡ tính chính xác của dữ liệu này.",
                            "en": "Gate scans are the real source of attendance data and MoovPass credit consumption; manual intervention breaks the accuracy of that data.",
                            "zh": "闸机扫描是考勤数据和 MoovPass 次数消耗的真实来源；手动干预会破坏这些数据的准确性。",
                            "th": "การสแกนประตูเป็นแหล่งข้อมูลการเข้าเรียนและการใช้เครดิต MoovPass ที่แท้จริง การแทรกแซงด้วยมือจะทำลายความถูกต้องของข้อมูลนี้",
                            "id": "Scan gerbang adalah sumber data kehadiran dan konsumsi kredit MoovPass yang sebenarnya; intervensi manual merusak akurasi data tersebut.",
                            "ms": "Imbasan pintu pagar ialah sumber sebenar data kehadiran dan penggunaan kredit MoovPass; campur tangan manual merosakkan ketepatan data tersebut."
                        }
                    }
                ]
            }
        },
        {
            "slug": "reception-inbox-and-communication",
            "title": {
                "vi": "Inbox và giao tiếp với phụ huynh",
                "en": "Inbox and communication with parents",
                "zh": "收件箱与家长沟通",
                "th": "กล่องข้อความและการสื่อสารกับผู้ปกครอง",
                "id": "Inbox dan komunikasi dengan orang tua",
                "ms": "Peti masuk dan komunikasi dengan ibu bapa"
            },
            "lessons": [
                {
                    "slug": "reception-inbox-three-sources",
                    "title": {
                        "vi": "3 nguồn gộp trong Inbox",
                        "en": "The 3 sources merged into Inbox",
                        "zh": "汇总到收件箱的三种来源",
                        "th": "3 แหล่งข้อมูลที่รวมในกล่องข้อความ",
                        "id": "3 sumber yang digabung di Inbox",
                        "ms": "3 sumber yang digabung dalam Peti Masuk"
                    },
                    "content": {
                        "vi": "## 3 nguồn gộp trong Inbox\n\n**Inbox** gộp chung 3 loại yêu cầu có màn hình quản lý riêng phía sau: **yêu cầu tư vấn** (Consultations — phụ huynh hỏi thông tin trước khi đăng ký), **đơn hàng khách vãng lai** (Guest orders — khách mua tại chỗ, chưa phải học viên chính thức), và **đăng ký sự kiện** (Event registrations — đăng ký tham gia sự kiện/hoạt động của trung tâm).\n\n### Vì sao gộp vào một nơi Ba loại này đều là điểm chạm đầu tiên với khách hàng tiềm năng. Gộp vào Inbox giúp lễ tân không phải mở nhiều màn hình để không bỏ sót yêu cầu nào.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"3 nguồn gộp trong Inbox\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/inbox?sources=3`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## The 3 sources merged into Inbox\n\n**Inbox** merges three request types that each have their own management screen underneath: **consultation requests** (Consultations — parents asking for information before registering), **walk-in customer orders** (Guest orders — customers buying on the spot, not yet formal students), and **event registrations** (sign-ups for the center's events/activities).\n\n### Why merge them into one place All three are first touchpoints with potential customers. Merging into Inbox means reception doesn't have to open multiple screens to avoid missing a request.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"The 3 sources merged into Inbox\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/inbox?sources=3`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 汇总到收件箱的三种来源\n\n**收件箱**汇总了三种各自拥有独立管理页面的请求：**咨询请求**（Consultations——家长在报名前询问信息）、**访客订单**（Guest orders——现场购买、尚非正式学员的顾客）以及**活动报名**（Event registrations——报名参加中心的活动）。\n\n### 为何汇总到一处 这三类都是与潜在客户的首次接触点。汇总到收件箱能让前台无需打开多个页面，避免漏掉任何请求。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「汇总到收件箱的三种来源」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/inbox?sources=3`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## 3 แหล่งข้อมูลที่รวมในกล่องข้อความ\n\n**กล่องข้อความ** รวมคำขอ 3 ประเภทที่แต่ละประเภทมีหน้าจอจัดการของตัวเองอยู่เบื้องหลัง ได้แก่ **คำขอปรึกษา** (Consultations — ผู้ปกครองสอบถามข้อมูลก่อนสมัคร) **คำสั่งซื้อของลูกค้าทั่วไป** (Guest orders — ลูกค้าที่ซื้อทันทีที่ศูนย์ ยังไม่ใช่นักเรียนอย่างเป็นทางการ) และ **การลงทะเบียนกิจกรรม** (Event registrations — ลงทะเบียนเข้าร่วมกิจกรรมของศูนย์)\n\n### เหตุใดจึงรวมไว้ที่เดียว ทั้งสามอย่างเป็นจุดสัมผัสแรกกับลูกค้าเป้าหมาย การรวมไว้ในกล่องข้อความช่วยให้พนักงานต้อนรับไม่ต้องเปิดหลายหน้าจอเพื่อไม่ให้พลาดคำขอใดๆ\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"3 แหล่งข้อมูลที่รวมในกล่องข้อความ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/inbox?sources=3`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## 3 sumber yang digabung di Inbox\n\n**Inbox** menggabungkan 3 jenis permintaan yang masing-masing punya layar pengelolaan sendiri di baliknya: **permintaan konsultasi** (Consultations — orang tua bertanya info sebelum mendaftar), **pesanan tamu** (Guest orders — pelanggan yang membeli langsung, belum jadi siswa resmi), dan **pendaftaran acara** (Event registrations — pendaftaran mengikuti acara/kegiatan pusat).\n\n### Mengapa digabung jadi satu Ketiganya adalah titik sentuh pertama dengan calon pelanggan. Menggabungkannya ke Inbox membuat resepsionis tidak perlu membuka banyak layar agar tidak ada permintaan yang terlewat.",
                        "ms": "## 3 sumber yang digabung dalam Peti Masuk\n\n**Peti Masuk** menggabungkan 3 jenis permintaan yang masing-masing mempunyai skrin pengurusan sendiri di sebaliknya: **permintaan runding** (Consultations — ibu bapa bertanya maklumat sebelum mendaftar), **pesanan pelawat** (Guest orders — pelanggan yang membeli terus, belum menjadi pelajar rasmi), dan **pendaftaran acara** (Event registrations — pendaftaran menyertai acara/aktiviti pusat).\n\n### Sebab digabungkan menjadi satu Ketiga-tiganya adalah titik sentuh pertama dengan bakal pelanggan. Menggabungkannya ke Peti Masuk membolehkan penyambut tetamu tidak perlu membuka banyak skrin supaya tiada permintaan tercicir."
                    },
                    "practicePath": "/admin/inbox?sources=3",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-inbox-response-discipline",
                    "title": {
                        "vi": "Kỷ luật ghi trạng thái xử lý",
                        "en": "Discipline in logging status",
                        "zh": "记录处理状态的纪律",
                        "th": "วินัยการบันทึกสถานะการดำเนินการ",
                        "id": "Disiplin mencatat status penanganan",
                        "ms": "Disiplin mencatat status pengendalian"
                    },
                    "content": {
                        "vi": "## Kỷ luật ghi trạng thái xử lý\n\nViệc quan trọng nhất khi xử lý một yêu cầu trong Inbox không phải là trả lời nhanh, mà là **ghi lại đúng trạng thái đã gọi/đã xử lý** ngay trong hệ thống. Một yêu cầu bị bỏ sót trạng thái sẽ trông như 'chưa ai làm' dù thực ra bạn đã gọi điện tư vấn xong.\n\n### Vì sao trạng thái quan trọng hơn tốc độ Nhiều lễ tân/nhân viên có thể cùng nhìn vào một danh sách Inbox. Nếu không ghi trạng thái, hai người có thể gọi trùng cùng một phụ huynh, hoặc tệ hơn — không ai gọi vì tưởng người khác đã làm.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Kỷ luật ghi trạng thái xử lý\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/inbox?status-discipline=1`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Discipline in logging status\n\nThe most important part of handling an Inbox request isn't replying fast — it's **correctly logging that you called/handled it** right in the system. A request with a missed status update looks like 'nobody has touched it' even if you already finished the consultation call.\n\n### Why status matters more than speed Multiple reception staff may look at the same Inbox list. Without logged status, two people might call the same parent twice, or worse — nobody calls because each assumes someone else already did.\n\n### Quick check\n\n- Open Open practice screen.\n- Compare \"Discipline in logging status\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/inbox?status-discipline=1`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 记录处理状态的纪律\n\n处理收件箱请求时，最重要的不是快速回复，而是**在系统中准确记录已联系/已处理**的状态。若漏记状态，即使你已经打完咨询电话，该请求看起来也会像'没人处理过'。\n\n### 为何状态比速度更重要 可能有多名前台/员工同时查看同一个收件箱列表。若不记录状态，两个人可能重复联系同一位家长，或更糟——没人联系，因为每个人都以为别人已经处理了。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「记录处理状态的纪律」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/inbox?status-discipline=1`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## วินัยการบันทึกสถานะการดำเนินการ\n\nสิ่งสำคัญที่สุดเมื่อจัดการคำขอในกล่องข้อความไม่ใช่การตอบเร็ว แต่คือ **การบันทึกสถานะที่ถูกต้องว่าโทรแล้ว/ดำเนินการแล้ว** ในระบบทันที คำขอที่ไม่ได้บันทึกสถานะจะดูเหมือน 'ยังไม่มีใครทำ' ทั้งที่จริงคุณได้โทรให้คำปรึกษาเสร็จแล้ว\n\n### เหตุใดสถานะจึงสำคัญกว่าความเร็ว พนักงานต้อนรับหลายคนอาจดูรายการกล่องข้อความเดียวกัน หากไม่บันทึกสถานะ อาจมีสองคนโทรหาผู้ปกครองคนเดียวกันซ้ำ หรือแย่กว่านั้น — ไม่มีใครโทรเพราะต่างคิดว่าอีกคนทำแล้ว\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"วินัยการบันทึกสถานะการดำเนินการ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/inbox?status-discipline=1`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Disiplin mencatat status penanganan\n\nHal terpenting saat menangani permintaan di Inbox bukanlah membalas cepat, melainkan **mencatat status sudah ditelepon/ditangani** dengan benar langsung di sistem. Permintaan yang statusnya terlewat akan terlihat seperti 'belum ada yang menangani' padahal Anda sudah selesai menelepon konsultasi.\n\n### Mengapa status lebih penting daripada kecepatan Beberapa staf resepsionis mungkin melihat daftar Inbox yang sama. Tanpa status tercatat, dua orang bisa menelepon orang tua yang sama dua kali, atau lebih buruk — tidak ada yang menelepon karena masing-masing mengira sudah ditangani orang lain.",
                        "ms": "## Disiplin mencatat status pengendalian\n\nPerkara paling penting semasa mengendalikan permintaan dalam Peti Masuk bukanlah membalas dengan pantas, tetapi **mencatat status telah menelefon/mengendalikan** dengan betul terus dalam sistem. Permintaan yang terlepas status akan kelihatan seperti 'belum ada yang mengendalikannya' walaupun anda sudah selesai membuat panggilan runding.\n\n### Sebab status lebih penting daripada kelajuan Beberapa kakitangan penyambut tetamu mungkin melihat senarai Peti Masuk yang sama. Tanpa status dicatat, dua orang mungkin menelefon ibu bapa yang sama dua kali, atau lebih teruk — tiada siapa menelefon kerana masing-masing menyangka orang lain sudah mengendalikannya."
                    },
                    "practicePath": "/admin/inbox?status-discipline=1",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-reply-in-inbox",
                    "title": {
                        "vi": "Trả lời trong hệ thống, không ra ngoài",
                        "en": "Reply inside the system, not outside",
                        "zh": "在系统内回复，而非在系统外",
                        "th": "ตอบในระบบ ไม่ใช่นอกระบบ",
                        "id": "Balas di dalam sistem, bukan di luar",
                        "ms": "Balas dalam sistem, bukan di luar"
                    },
                    "content": {
                        "vi": "## Trả lời trong hệ thống, không ra ngoài\n\nƯu tiên trả lời và ghi chú ngay trong luồng của từng yêu cầu (Consultations/Guest orders/Event registrations), thay vì chuyển hẳn ra Zalo/điện thoại cá nhân không lưu vết trong hệ thống. Nếu buộc phải gọi điện, hãy tóm tắt nội dung cuộc gọi lại vào ghi chú trong hệ thống.\n\n### Vì sao phải giữ lịch sử trong hệ thống Khi phụ huynh gọi lại hỏi tiếp, hoặc khi cần bàn giao ca, người xử lý tiếp theo phải đọc được toàn bộ lịch sử trao đổi ngay trong hồ sơ — không phải dò lại tin nhắn cá nhân của người trước.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Trả lời trong hệ thống, không ra ngoài\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/inbox?reply=in-system`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Reply inside the system, not outside\n\nPrioritize replying and noting directly inside each request's thread (Consultations/Guest orders/Event registrations) instead of moving the conversation entirely to personal Zalo/phone calls that leave no trace in the system. If a call is unavoidable, summarize it back into the system's notes afterward.\n\n### Why keeping history in the system matters When a parent calls back with a follow-up question, or when a shift handover happens, the next person handling it needs to read the entire exchange history right in the record — not dig through the previous person's personal messages.",
                        "zh": "## 在系统内回复，而非在系统外\n\n优先在每个请求的对话流（咨询/访客订单/活动报名）中直接回复并记录备注，而不是把沟通完全转到个人 Zalo/电话上、在系统中不留痕迹。如果必须打电话，事后要把通话内容摘要补记到系统备注中。\n\n### 为何要在系统内保留记录 当家长回电继续询问，或需要交接班时，接手的人必须能直接在该记录中读到完整的沟通历史——而不是去翻查前一位同事的个人消息。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「在系统内回复，而非在系统外」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/inbox?reply=in-system`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ตอบในระบบ ไม่ใช่นอกระบบ\n\nให้ความสำคัญกับการตอบและบันทึกโดยตรงในลำดับของแต่ละคำขอ (คำขอปรึกษา/คำสั่งซื้อของลูกค้าทั่วไป/การลงทะเบียนกิจกรรม) แทนที่จะย้ายบทสนทนาไปที่ Zalo/โทรศัพท์ส่วนตัวทั้งหมดซึ่งไม่ทิ้งร่องรอยไว้ในระบบ หากจำเป็นต้องโทร ให้สรุปเนื้อหาการโทรกลับมาบันทึกในระบบภายหลัง\n\n### เหตุใดจึงต้องเก็บประวัติไว้ในระบบ เมื่อผู้ปกครองโทรกลับมาถามต่อ หรือเมื่อต้องส่งต่อกะ ผู้ดำเนินการคนถัดไปต้องอ่านประวัติการสื่อสารทั้งหมดได้จากในบันทึกโดยตรง — ไม่ใช่ค้นหาข้อความส่วนตัวของคนก่อนหน้า\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"ตอบในระบบ ไม่ใช่นอกระบบ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/inbox?reply=in-system`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Balas di dalam sistem, bukan di luar\n\nPrioritaskan membalas dan mencatat langsung di dalam thread setiap permintaan (Consultations/Guest orders/Event registrations), alih-alih memindahkan percakapan sepenuhnya ke Zalo/telepon pribadi yang tidak meninggalkan jejak di sistem. Jika terpaksa menelepon, rangkum isi panggilan itu kembali ke catatan sistem setelahnya.\n\n### Mengapa menyimpan riwayat di sistem itu penting Saat orang tua menelepon kembali untuk bertanya lanjut, atau saat serah terima shift terjadi, orang berikutnya yang menangani harus bisa membaca seluruh riwayat percakapan langsung di data tersebut — bukan menggali pesan pribadi orang sebelumnya.",
                        "ms": "## Balas dalam sistem, bukan di luar\n\nUtamakan membalas dan mencatat terus dalam aliran setiap permintaan (Consultations/Guest orders/Event registrations), bukannya memindahkan perbualan sepenuhnya ke Zalo/telefon peribadi yang tidak meninggalkan jejak dalam sistem. Jika terpaksa menelefon, ringkaskan kandungan panggilan itu semula ke dalam nota sistem selepas itu.\n\n### Sebab menyimpan sejarah dalam sistem itu penting Apabila ibu bapa menelefon semula untuk bertanya lanjut, atau apabila serah tugas syif berlaku, orang seterusnya yang mengendalikan mesti dapat membaca seluruh sejarah pertukaran terus dalam rekod itu — bukan menggali mesej peribadi orang sebelumnya."
                    },
                    "practicePath": "/admin/inbox?reply=in-system",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-small-center-dual-role",
                    "title": {
                        "vi": "Trung tâm nhỏ: lễ tân kiêm Kinh doanh",
                        "en": "Small centers: reception doubling as Sales",
                        "zh": "小型中心：前台兼任销售",
                        "th": "ศูนย์ขนาดเล็ก: พนักงานต้อนรับทำงานขายด้วย",
                        "id": "Pusat kecil: resepsionis merangkap Sales",
                        "ms": "Pusat kecil: penyambut tetamu merangkap Jualan"
                    },
                    "content": {
                        "vi": "## Trung tâm nhỏ: lễ tân kiêm Kinh doanh\n\nỞ trung tâm nhỏ chưa có nhân sự SALES riêng, lễ tân thường là người trực tiếp biến **đơn khách vãng lai** và **đăng ký sự kiện** thành đăng ký học chính thức — gọi lại tư vấn, giới thiệu lớp phù hợp, rồi tạo đăng ký trong Registrations.\n\n### Vì sao cần hiểu rõ ranh giới ngay cả khi kiêm nhiệm Dù kiêm việc Kinh doanh, lễ tân vẫn chỉ thao tác trong đúng các màn hình mình có quyền (Inbox, Registrations, Students) — không có nghĩa được cấp thêm quyền xem báo cáo doanh thu hay tài chính của trung tâm.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Trung tâm nhỏ: lễ tân kiêm Kinh doanh\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/guest-orders?dual-role=sales`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Small centers: reception doubling as Sales\n\nAt small centers without a dedicated SALES person, reception is often the one who converts **guest orders** and **event registrations** into actual class registrations — calling back to consult, recommending the right class, then creating the registration in Registrations.\n\n### Why the boundary still matters even when doubling up Even while covering Sales work, reception still only operates within the screens it has permission for (Inbox, Registrations, Students) — doing extra work doesn't grant extra access to the center's revenue or financial reports.",
                        "zh": "## 小型中心：前台兼任销售\n\n在尚无专职 SALES 人员的小型中心，前台通常直接负责把**访客订单**和**活动报名**转化为正式的报名——回电咨询、推荐合适的班级，然后在报名中创建报名记录。\n\n### 为何即使兼任也要清楚边界 即使兼做销售工作，前台仍然只能在自己有权限的页面内操作（收件箱、报名、学员）——兼任并不意味着获得查看中心营收或财务报表的额外权限。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「小型中心：前台兼任销售」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/guest-orders?dual-role=sales`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ศูนย์ขนาดเล็ก: พนักงานต้อนรับทำงานขายด้วย\n\nที่ศูนย์ขนาดเล็กที่ยังไม่มีพนักงาน SALES โดยเฉพาะ พนักงานต้อนรับมักเป็นผู้เปลี่ยน **คำสั่งซื้อของลูกค้าทั่วไป** และ **การลงทะเบียนกิจกรรม** ให้กลายเป็นการสมัครเรียนจริง — โทรกลับให้คำปรึกษา แนะนำชั้นเรียนที่เหมาะสม แล้วสร้างการสมัครในการสมัคร\n\n### เหตุใดขอบเขตจึงยังสำคัญแม้ทำงานควบ แม้จะทำงานขายควบคู่ พนักงานต้อนรับก็ยังคงดำเนินการได้เฉพาะในหน้าจอที่ตนมีสิทธิ์ (กล่องข้อความ การสมัคร นักเรียน) — การทำงานเพิ่มไม่ได้หมายความว่าจะได้สิทธิ์เพิ่มในการดูรายงานรายได้หรือการเงินของศูนย์\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"ศูนย์ขนาดเล็ก: พนักงานต้อนรับทำงานขายด้วย\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/guest-orders?dual-role=sales`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Pusat kecil: resepsionis merangkap Sales\n\nDi pusat kecil tanpa staf SALES khusus, resepsionis sering menjadi orang yang mengubah **pesanan tamu** dan **pendaftaran acara** menjadi pendaftaran kelas resmi — menelepon balik untuk konsultasi, merekomendasikan kelas yang tepat, lalu membuat pendaftaran di Pendaftaran.\n\n### Mengapa batasan tetap penting meski merangkap Meski merangkap tugas Sales, resepsionis tetap hanya beroperasi di layar yang punya izin (Inbox, Pendaftaran, Siswa) — merangkap pekerjaan tidak berarti mendapat akses tambahan ke laporan pendapatan atau keuangan pusat.\n\n### Cek cepat\n\n- Buka Buka layar praktik.\n- Cocokkan \"Pusat kecil: resepsionis merangkap Sales\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/guest-orders?dual-role=sales`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Pusat kecil: penyambut tetamu merangkap Jualan\n\nDi pusat kecil tanpa kakitangan SALES khusus, penyambut tetamu selalunya menjadi orang yang menukar **pesanan pelawat** dan **pendaftaran acara** menjadi pendaftaran kelas rasmi — menelefon semula untuk runding, mengesyorkan kelas yang sesuai, kemudian mencipta pendaftaran dalam Pendaftaran.\n\n### Sebab sempadan masih penting walaupun merangkap Walaupun merangkap tugas Jualan, penyambut tetamu tetap hanya beroperasi dalam skrin yang mempunyai kebenaran (Peti Masuk, Pendaftaran, Pelajar) — merangkap kerja tidak bermakna mendapat akses tambahan kepada laporan hasil atau kewangan pusat."
                    },
                    "practicePath": "/admin/guest-orders?dual-role=sales",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Inbox gộp bao nhiêu nguồn khách khác nhau?",
                            "en": "How many different customer sources does Inbox merge?",
                            "zh": "收件箱汇总了多少种不同的客户来源？",
                            "th": "กล่องข้อความรวมแหล่งลูกค้าต่างกันกี่แหล่ง?",
                            "id": "Berapa banyak sumber pelanggan berbeda yang digabung Inbox?",
                            "ms": "Berapakah sumber pelanggan berbeza yang digabungkan oleh Peti Masuk?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "2 nguồn",
                                    "en": "2 sources",
                                    "zh": "2 种来源",
                                    "th": "2 แหล่ง",
                                    "id": "2 sumber",
                                    "ms": "2 sumber"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "3 nguồn: tư vấn, đơn khách vãng lai, đăng ký sự kiện",
                                    "en": "3 sources: consultations, guest orders, event registrations",
                                    "zh": "3 种来源：咨询、访客订单、活动报名",
                                    "th": "3 แหล่ง: คำขอปรึกษา คำสั่งซื้อของลูกค้าทั่วไป การลงทะเบียนกิจกรรม",
                                    "id": "3 sumber: konsultasi, pesanan tamu, pendaftaran acara",
                                    "ms": "3 sumber: runding, pesanan pelawat, pendaftaran acara"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "4 nguồn",
                                    "en": "4 sources",
                                    "zh": "4 种来源",
                                    "th": "4 แหล่ง",
                                    "id": "4 sumber",
                                    "ms": "4 sumber"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "1 nguồn duy nhất",
                                    "en": "Just 1 single source",
                                    "zh": "仅 1 种来源",
                                    "th": "แหล่งเดียว",
                                    "id": "Hanya 1 sumber",
                                    "ms": "Hanya 1 sumber"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Inbox gộp 3 loại yêu cầu có màn hình quản lý riêng phía sau: Consultations, Guest orders, Event registrations.",
                            "en": "Inbox merges 3 request types that each have their own management screen underneath: Consultations, Guest orders, Event registrations.",
                            "zh": "收件箱汇总了三种各自拥有独立管理页面的请求：咨询、访客订单、活动报名。",
                            "th": "กล่องข้อความรวมคำขอ 3 ประเภทที่มีหน้าจอจัดการของตัวเองอยู่เบื้องหลัง ได้แก่ คำขอปรึกษา คำสั่งซื้อของลูกค้าทั่วไป การลงทะเบียนกิจกรรม",
                            "id": "Inbox menggabungkan 3 jenis permintaan yang masing-masing punya layar pengelolaan sendiri: Consultations, Guest orders, Event registrations.",
                            "ms": "Peti Masuk menggabungkan 3 jenis permintaan yang masing-masing mempunyai skrin pengurusan sendiri: Consultations, Guest orders, Event registrations."
                        }
                    },
                    {
                        "question": {
                            "vi": "Việc quan trọng nhất khi xử lý một yêu cầu trong Inbox là gì?",
                            "en": "What's the most important part of handling an Inbox request?",
                            "zh": "处理收件箱请求时最重要的是什么？",
                            "th": "สิ่งสำคัญที่สุดในการจัดการคำขอในกล่องข้อความคืออะไร?",
                            "id": "Apa hal terpenting saat menangani permintaan di Inbox?",
                            "ms": "Apakah perkara paling penting semasa mengendalikan permintaan dalam Peti Masuk?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Trả lời càng nhanh càng tốt, không cần ghi gì thêm",
                                    "en": "Reply as fast as possible, no need to log anything else",
                                    "zh": "尽快回复，不需要额外记录",
                                    "th": "ตอบให้เร็วที่สุด ไม่ต้องบันทึกอะไรเพิ่ม",
                                    "id": "Membalas secepat mungkin, tanpa perlu mencatat apa pun",
                                    "ms": "Membalas secepat mungkin, tanpa perlu mencatat apa-apa"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Ghi lại đúng trạng thái đã gọi/đã xử lý ngay trong hệ thống",
                                    "en": "Correctly logging that you called/handled it right in the system",
                                    "zh": "在系统中准确记录已联系/已处理的状态",
                                    "th": "บันทึกสถานะที่ถูกต้องว่าโทรแล้ว/ดำเนินการแล้วในระบบทันที",
                                    "id": "Mencatat status sudah ditelepon/ditangani dengan benar langsung di sistem",
                                    "ms": "Mencatat status telah menelefon/mengendalikan dengan betul terus dalam sistem"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Chuyển hết ra Zalo cá nhân để tiện nhắn tin",
                                    "en": "Move everything to personal Zalo for convenience",
                                    "zh": "全部转到个人 Zalo 以便沟通",
                                    "th": "ย้ายทุกอย่างไปที่ Zalo ส่วนตัวเพื่อความสะดวก",
                                    "id": "Memindahkan semuanya ke Zalo pribadi agar mudah",
                                    "ms": "Memindahkan semuanya ke Zalo peribadi untuk kemudahan"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Chỉ xử lý yêu cầu tư vấn, bỏ qua đơn khách vãng lai",
                                    "en": "Only handle consultation requests, ignore guest orders",
                                    "zh": "只处理咨询请求，忽略访客订单",
                                    "th": "จัดการเฉพาะคำขอปรึกษา ละเลยคำสั่งซื้อของลูกค้าทั่วไป",
                                    "id": "Hanya menangani permintaan konsultasi, mengabaikan pesanan tamu",
                                    "ms": "Hanya mengendalikan permintaan runding, mengabaikan pesanan pelawat"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Nếu bỏ sót trạng thái, một yêu cầu đã xử lý sẽ trông như chưa ai làm, dễ gây trùng lặp hoặc bỏ sót khi nhiều người cùng nhìn Inbox.",
                            "en": "Missing a status update makes a handled request look untouched, risking duplicate or missed follow-up when multiple staff view the same Inbox.",
                            "zh": "若漏记状态，已处理的请求会看起来像没人处理过，当多人查看同一收件箱时容易导致重复或遗漏。",
                            "th": "หากไม่บันทึกสถานะ คำขอที่จัดการแล้วจะดูเหมือนยังไม่มีใครทำ เสี่ยงต่อการทำซ้ำหรือพลาดเมื่อหลายคนดูกล่องข้อความเดียวกัน",
                            "id": "Status yang terlewat membuat permintaan yang sudah ditangani terlihat belum tersentuh, berisiko duplikat atau terlewat saat beberapa staf melihat Inbox yang sama.",
                            "ms": "Status yang terlepas menjadikan permintaan yang telah dikendalikan kelihatan belum disentuh, berisiko pendua atau tercicir apabila beberapa kakitangan melihat Peti Masuk yang sama."
                        }
                    },
                    {
                        "question": {
                            "vi": "Vì sao nên trả lời trong luồng của hệ thống thay vì Zalo cá nhân?",
                            "en": "Why reply inside the system's thread instead of personal Zalo?",
                            "zh": "为何应在系统的对话流中回复而非个人 Zalo？",
                            "th": "เหตุใดจึงควรตอบในลำดับของระบบแทน Zalo ส่วนตัว?",
                            "id": "Mengapa harus membalas di thread sistem, bukan Zalo pribadi?",
                            "ms": "Sebab perlu membalas dalam aliran sistem bukannya Zalo peribadi?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Vì Zalo bị chặn ở trung tâm",
                                    "en": "Because Zalo is blocked at the center",
                                    "zh": "因为中心屏蔽了 Zalo",
                                    "th": "เพราะ Zalo ถูกบล็อกที่ศูนย์",
                                    "id": "Karena Zalo diblokir di pusat",
                                    "ms": "Kerana Zalo disekat di pusat"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Để người xử lý tiếp theo (khi bàn giao ca) đọc được toàn bộ lịch sử trao đổi trong hồ sơ",
                                    "en": "So the next person handling it (on shift handover) can read the entire exchange history in the record",
                                    "zh": "以便下一位处理者（交接班时）能在记录中读到完整的沟通历史",
                                    "th": "เพื่อให้ผู้ดำเนินการคนถัดไป (เมื่อส่งต่อกะ) อ่านประวัติการสื่อสารทั้งหมดได้จากบันทึก",
                                    "id": "Agar orang berikutnya yang menangani (saat serah terima shift) bisa membaca seluruh riwayat percakapan di data tersebut",
                                    "ms": "Supaya orang seterusnya yang mengendalikan (semasa serah tugas syif) dapat membaca seluruh sejarah pertukaran dalam rekod"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Vì hệ thống trả lời nhanh hơn Zalo",
                                    "en": "Because the system replies faster than Zalo",
                                    "zh": "因为系统回复比 Zalo 更快",
                                    "th": "เพราะระบบตอบเร็วกว่า Zalo",
                                    "id": "Karena sistem membalas lebih cepat dari Zalo",
                                    "ms": "Kerana sistem membalas lebih pantas daripada Zalo"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Vì phụ huynh không dùng Zalo",
                                    "en": "Because parents don't use Zalo",
                                    "zh": "因为家长不用 Zalo",
                                    "th": "เพราะผู้ปกครองไม่ใช้ Zalo",
                                    "id": "Karena orang tua tidak memakai Zalo",
                                    "ms": "Kerana ibu bapa tidak menggunakan Zalo"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Giữ lịch sử trao đổi trong hệ thống đảm bảo tính liên tục khi bàn giao ca hoặc khi phụ huynh gọi lại hỏi tiếp.",
                            "en": "Keeping the exchange history in the system ensures continuity during shift handovers or when a parent calls back with a follow-up.",
                            "zh": "把沟通历史保留在系统内，能确保交接班或家长回电追问时的连贯性。",
                            "th": "การเก็บประวัติการสื่อสารไว้ในระบบช่วยให้เกิดความต่อเนื่องเมื่อส่งต่อกะหรือเมื่อผู้ปกครองโทรกลับมาถามต่อ",
                            "id": "Menyimpan riwayat percakapan di sistem menjamin kesinambungan saat serah terima shift atau saat orang tua menelepon kembali.",
                            "ms": "Menyimpan sejarah pertukaran dalam sistem menjamin kesinambungan semasa serah tugas syif atau apabila ibu bapa menelefon semula untuk bertanya lanjut."
                        }
                    },
                    {
                        "question": {
                            "vi": "Ở trung tâm nhỏ chưa có SALES riêng, ai thường xử lý đơn khách vãng lai/đăng ký sự kiện?",
                            "en": "At a small center without dedicated SALES, who usually handles guest orders/event registrations?",
                            "zh": "在尚无专职 SALES 的小型中心，通常由谁处理访客订单/活动报名？",
                            "th": "ที่ศูนย์ขนาดเล็กที่ยังไม่มี SALES โดยเฉพาะ ใครมักจัดการคำสั่งซื้อของลูกค้าทั่วไป/การลงทะเบียนกิจกรรม?",
                            "id": "Di pusat kecil tanpa SALES khusus, siapa yang biasanya menangani pesanan tamu/pendaftaran acara?",
                            "ms": "Di pusat kecil tanpa SALES khusus, siapakah yang biasanya mengendalikan pesanan pelawat/pendaftaran acara?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "ACCOUNTANT",
                                    "en": "ACCOUNTANT",
                                    "zh": "ACCOUNTANT",
                                    "th": "ACCOUNTANT",
                                    "id": "ACCOUNTANT",
                                    "ms": "ACCOUNTANT"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "ACADEMIC",
                                    "en": "ACADEMIC",
                                    "zh": "ACADEMIC",
                                    "th": "ACADEMIC",
                                    "id": "ACADEMIC",
                                    "ms": "ACADEMIC"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "RECEPTION (kiêm luôn việc kinh doanh)",
                                    "en": "RECEPTION (also doubling as Sales)",
                                    "zh": "RECEPTION（同时兼任销售）",
                                    "th": "RECEPTION (ทำงานขายควบคู่)",
                                    "id": "RECEPTION (merangkap tugas Sales)",
                                    "ms": "RECEPTION (merangkap tugas Jualan)"
                                },
                                "correct": true
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "SYSTEM_ADMIN",
                                    "en": "SYSTEM_ADMIN",
                                    "zh": "SYSTEM_ADMIN",
                                    "th": "SYSTEM_ADMIN",
                                    "id": "SYSTEM_ADMIN",
                                    "ms": "SYSTEM_ADMIN"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Trung tâm nhỏ thường chưa có nhân sự SALES riêng nên lễ tân trực tiếp biến các nguồn này thành đăng ký chính thức.",
                            "en": "Small centers often lack a dedicated SALES person, so reception directly converts these sources into formal registrations.",
                            "zh": "小型中心通常还没有专职 SALES 人员，因此前台会直接把这些来源转化为正式报名。",
                            "th": "ศูนย์ขนาดเล็กมักยังไม่มีพนักงาน SALES โดยเฉพาะ พนักงานต้อนรับจึงเปลี่ยนแหล่งเหล่านี้ให้เป็นการสมัครอย่างเป็นทางการโดยตรง",
                            "id": "Pusat kecil sering belum punya staf SALES khusus, jadi resepsionis langsung mengubah sumber-sumber ini menjadi pendaftaran resmi.",
                            "ms": "Pusat kecil selalunya belum mempunyai kakitangan SALES khusus, jadi penyambut tetamu terus menukar sumber-sumber ini menjadi pendaftaran rasmi."
                        }
                    },
                    {
                        "question": {
                            "vi": "Dù kiêm việc Kinh doanh, lễ tân vẫn bị giới hạn thế nào?",
                            "en": "Even while doubling as Sales, how is reception still limited?",
                            "zh": "即使兼任销售，前台仍受到怎样的限制？",
                            "th": "แม้ทำงานขายควบคู่ พนักงานต้อนรับยังคงถูกจำกัดอย่างไร?",
                            "id": "Meski merangkap Sales, bagaimana resepsionis tetap dibatasi?",
                            "ms": "Walaupun merangkap Jualan, bagaimanakah penyambut tetamu tetap dihadkan?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Được cấp thêm quyền xem báo cáo doanh thu",
                                    "en": "Gets granted extra access to revenue reports",
                                    "zh": "会被授予查看营收报表的额外权限",
                                    "th": "ได้รับสิทธิ์เพิ่มในการดูรายงานรายได้",
                                    "id": "Mendapat akses tambahan ke laporan pendapatan",
                                    "ms": "Mendapat akses tambahan kepada laporan hasil"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Vẫn chỉ thao tác trong đúng các màn hình mình có quyền (Inbox, Registrations, Students)",
                                    "en": "Still only operates within the screens it has permission for (Inbox, Registrations, Students)",
                                    "zh": "仍然只能在自己有权限的页面内操作（收件箱、报名、学员）",
                                    "th": "ยังคงดำเนินการได้เฉพาะในหน้าจอที่ตนมีสิทธิ์เท่านั้น (กล่องข้อความ การสมัคร นักเรียน)",
                                    "id": "Tetap hanya beroperasi di layar yang punya izin (Inbox, Pendaftaran, Siswa)",
                                    "ms": "Tetap hanya beroperasi dalam skrin yang mempunyai kebenaran (Peti Masuk, Pendaftaran, Pelajar)"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Được tự cấp quyền xem tài chính khi cần",
                                    "en": "Can self-grant financial access when needed",
                                    "zh": "在需要时可以自行授予财务查看权限",
                                    "th": "สามารถให้สิทธิ์ตัวเองในการดูการเงินได้เมื่อจำเป็น",
                                    "id": "Dapat memberikan diri sendiri akses keuangan saat perlu",
                                    "ms": "Boleh memberikan diri sendiri akses kewangan apabila perlu"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Không còn giới hạn gì cả",
                                    "en": "No longer has any limits at all",
                                    "zh": "不再有任何限制",
                                    "th": "ไม่มีข้อจำกัดใดๆ อีกต่อไป",
                                    "id": "Tidak lagi memiliki batasan apa pun",
                                    "ms": "Tidak lagi mempunyai sebarang had"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Kiêm nhiệm không đồng nghĩa được cấp thêm quyền — lễ tân vẫn giới hạn đúng trong menu RECEPTION dù làm thêm việc Kinh doanh.",
                            "en": "Doubling up on duties doesn't grant extra permissions — reception is still confined to the RECEPTION menu even while also doing Sales work.",
                            "zh": "兼任并不意味着获得额外权限——即使兼做销售工作，前台仍然仅限于 RECEPTION 菜单范围内操作。",
                            "th": "การทำงานควบไม่ได้หมายความว่าจะได้สิทธิ์เพิ่ม — พนักงานต้อนรับยังคงถูกจำกัดอยู่ในเมนู RECEPTION แม้จะทำงานขายเพิ่มก็ตาม",
                            "id": "Merangkap tugas tidak berarti mendapat izin tambahan — resepsionis tetap terbatas pada menu RECEPTION meski juga mengerjakan tugas Sales.",
                            "ms": "Merangkap tugas tidak bermakna mendapat kebenaran tambahan — penyambut tetamu tetap terhad kepada menu RECEPTION walaupun turut melakukan tugas Jualan."
                        }
                    },
                    {
                        "question": {
                            "vi": "Nếu buộc phải gọi điện ngoài hệ thống, lễ tân nên làm gì sau đó?",
                            "en": "If a phone call outside the system is unavoidable, what should reception do afterward?",
                            "zh": "如果不得不在系统外打电话，前台之后应该怎么做？",
                            "th": "หากจำเป็นต้องโทรนอกระบบ พนักงานต้อนรับควรทำอะไรหลังจากนั้น?",
                            "id": "Jika terpaksa menelepon di luar sistem, apa yang harus dilakukan resepsionis setelahnya?",
                            "ms": "Jika terpaksa menelefon di luar sistem, apakah yang perlu dilakukan penyambut tetamu selepas itu?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Không cần làm gì thêm",
                                    "en": "Nothing else is needed",
                                    "zh": "无需再做任何事",
                                    "th": "ไม่ต้องทำอะไรเพิ่ม",
                                    "id": "Tidak perlu melakukan apa-apa lagi",
                                    "ms": "Tidak perlu berbuat apa-apa lagi"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Tóm tắt nội dung cuộc gọi lại vào ghi chú trong hệ thống",
                                    "en": "Summarize the call back into the system's notes",
                                    "zh": "把通话内容摘要记录到系统备注中",
                                    "th": "สรุปเนื้อหาการโทรกลับมาบันทึกในระบบ",
                                    "id": "Merangkum isi panggilan kembali ke catatan sistem",
                                    "ms": "Meringkaskan kandungan panggilan semula ke dalam nota sistem"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Xoá yêu cầu đó khỏi Inbox vì đã xử lý xong",
                                    "en": "Delete the request from Inbox since it's handled",
                                    "zh": "因为已处理，把该请求从收件箱删除",
                                    "th": "ลบคำขอนั้นออกจากกล่องข้อความเพราะจัดการเสร็จแล้ว",
                                    "id": "Menghapus permintaan itu dari Inbox karena sudah ditangani",
                                    "ms": "Memadam permintaan itu daripada Peti Masuk kerana telah dikendalikan"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Chuyển toàn bộ liên hệ sau này qua điện thoại cá nhân",
                                    "en": "Move all future contact to a personal phone",
                                    "zh": "此后所有联系都转到个人电话",
                                    "th": "ย้ายการติดต่อทั้งหมดในอนาคตไปที่โทรศัพท์ส่วนตัว",
                                    "id": "Memindahkan semua kontak selanjutnya ke telepon pribadi",
                                    "ms": "Memindahkan semua hubungan seterusnya ke telefon peribadi"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Tóm tắt lại vào hệ thống giữ cho lịch sử trao đổi đầy đủ dù một phần cuộc trò chuyện diễn ra ngoài hệ thống.",
                            "en": "Summarizing back into the system keeps the exchange history complete even though part of the conversation happened outside it.",
                            "zh": "将通话内容摘要记入系统，能让沟通历史保持完整，即使部分对话发生在系统之外。",
                            "th": "การสรุปกลับเข้าระบบช่วยให้ประวัติการสื่อสารครบถ้วนแม้บางส่วนของบทสนทนาจะเกิดขึ้นนอกระบบ",
                            "id": "Merangkum kembali ke sistem menjaga riwayat percakapan tetap lengkap meski sebagian percakapan terjadi di luar sistem.",
                            "ms": "Meringkaskan semula ke dalam sistem mengekalkan sejarah pertukaran lengkap walaupun sebahagian perbualan berlaku di luar sistem."
                        }
                    }
                ]
            }
        },
        {
            "slug": "reception-scope-boundaries-and-escalation",
            "title": {
                "vi": "Ranh giới quyền và chuyển việc đúng người",
                "en": "Scope boundaries and escalating to the right person",
                "zh": "权限边界与正确转交",
                "th": "ขอบเขตสิทธิ์และการส่งต่องานให้ถูกคน",
                "id": "Batas wewenang dan eskalasi ke orang yang tepat",
                "ms": "Sempadan kuasa dan eskalasi kepada orang yang betul"
            },
            "lessons": [
                {
                    "slug": "reception-no-invoice-access",
                    "title": {
                        "vi": "Không xem được hoá đơn học phí lẫn gói cước",
                        "en": "No access to tuition or subscription invoices",
                        "zh": "无法查看学费或套餐发票",
                        "th": "ดูใบแจ้งหนี้ค่าเล่าเรียนและแพ็กเกจไม่ได้",
                        "id": "Tidak bisa akses faktur SPP maupun langganan",
                        "ms": "Tiada akses kepada invois yuran atau langganan"
                    },
                    "content": {
                        "vi": "## Không xem được hoá đơn học phí lẫn gói cước\n\nLễ tân **không** có menu để xem hoá đơn học phí (tuition invoices của từng học viên) và **cũng không** xem được hoá đơn gói cước (subscription invoices — hoá đơn trung tâm mua gói phần mềm MoovPark). Cả hai đều chỉ dành cho CENTER/COMPLEX/PARTNER + ACCOUNTANT (hoặc SYSTEM_ADMIN với gói cước).\n\n### Vì sao lễ tân là người thu chứng từ nhưng lại không xem được hoá đơn Lễ tân đính chứng từ thanh toán lúc xác nhận đăng ký, nhưng đó là *đầu vào*. Hoá đơn và số liệu tài chính tổng hợp là *đầu ra* dành cho người có trách nhiệm đối soát sổ sách — tách bạch để giảm rủi ro sai lệch số liệu.",
                        "en": "## No access to tuition or subscription invoices\n\nReception has **no** menu to view tuition invoices (per-student billing) and also **cannot** view subscription invoices (the center's own MoovPark software plan invoices). Both are reserved for CENTER/COMPLEX/PARTNER + ACCOUNTANT (or SYSTEM_ADMIN for subscription invoices).\n\n### Why reception collects the proof but can't see the invoice Reception attaches payment proof when confirming a registration, but that's the *input* side. Invoices and consolidated financial figures are the *output* side, reserved for whoever is accountable for reconciling the books — kept separate to reduce the risk of data drift.",
                        "zh": "## 无法查看学费或套餐发票\n\n前台**没有**查看学费发票（按学员计费）的菜单，也**不能**查看订阅套餐发票（中心自己购买 MoovPark 软件套餐的发票）。这两者都仅限 CENTER/COMPLEX/PARTNER + ACCOUNTANT（订阅套餐发票则仅限 SYSTEM_ADMIN）查看。\n\n### 为何前台收凭证却看不到发票 前台在确认报名时附上付款凭证，但那是*输入*端。发票和汇总的财务数据是*输出*端，留给对账簿负责的人查看——这样分开能降低数据出错的风险。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「无法查看学费或套餐发票」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin?boundary=no-invoices`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ดูใบแจ้งหนี้ค่าเล่าเรียนและแพ็กเกจไม่ได้\n\nพนักงานต้อนรับ **ไม่มี** เมนูดูใบแจ้งหนี้ค่าเล่าเรียน (คิดตามนักเรียนแต่ละคน) และ **ยังดูไม่ได้** ใบแจ้งหนี้แพ็กเกจสมาชิก (ใบแจ้งหนี้ของศูนย์เองที่ซื้อแพ็กเกจซอฟต์แวร์ MoovPark) ทั้งสองอย่างสงวนไว้สำหรับ CENTER/COMPLEX/PARTNER + ACCOUNTANT (หรือ SYSTEM_ADMIN สำหรับใบแจ้งหนี้แพ็กเกจสมาชิก)\n\n### เหตุใดพนักงานต้อนรับเก็บหลักฐานแต่ดูใบแจ้งหนี้ไม่ได้ พนักงานต้อนรับแนบหลักฐานการชำระเงินตอนยืนยันการสมัคร แต่นั่นคือฝั่ง *นำเข้า* ใบแจ้งหนี้และตัวเลขการเงินรวมเป็นฝั่ง *ผลลัพธ์* ที่สงวนไว้สำหรับผู้รับผิดชอบกระทบยอดบัญชี — แยกออกจากกันเพื่อลดความเสี่ยงข้อมูลคลาดเคลื่อน",
                        "id": "## Tidak bisa akses faktur SPP maupun langganan\n\nResepsionis **tidak** memiliki menu untuk melihat faktur SPP (per siswa) dan **juga tidak bisa** melihat faktur langganan (faktur paket software MoovPark milik pusat sendiri). Keduanya dikhususkan untuk CENTER/COMPLEX/PARTNER + ACCOUNTANT (atau SYSTEM_ADMIN untuk faktur langganan).\n\n### Mengapa resepsionis mengumpulkan bukti tapi tidak bisa melihat faktur Resepsionis melampirkan bukti pembayaran saat mengonfirmasi pendaftaran, tapi itu adalah sisi *input*. Faktur dan angka keuangan gabungan adalah sisi *output*, dikhususkan bagi siapa pun yang bertanggung jawab merekonsiliasi pembukuan — dipisah untuk mengurangi risiko data meleset.",
                        "ms": "## Tiada akses kepada invois yuran atau langganan\n\nPenyambut tetamu **tidak** mempunyai menu untuk melihat invois yuran (per pelajar) dan **juga tidak boleh** melihat invois langganan (invois pakej perisian MoovPark milik pusat sendiri). Kedua-duanya dikhaskan untuk CENTER/COMPLEX/PARTNER + ACCOUNTANT (atau SYSTEM_ADMIN untuk invois langganan).\n\n### Sebab penyambut tetamu mengumpul bukti tetapi tidak boleh melihat invois Penyambut tetamu melampirkan bukti bayaran semasa mengesahkan pendaftaran, tetapi itu adalah sisi *input*. Invois dan angka kewangan gabungan adalah sisi *output*, dikhaskan untuk sesiapa yang bertanggungjawab memadankan buku akaun — dipisahkan untuk mengurangkan risiko data tersasar."
                    },
                    "practicePath": "/admin?boundary=no-invoices",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-no-certificates-no-full-attendance",
                    "title": {
                        "vi": "Không có màn Chứng chỉ và Báo cáo điểm danh",
                        "en": "No Certificates screen or full attendance reports",
                        "zh": "没有证书页面和完整考勤报表",
                        "th": "ไม่มีหน้าจอใบรับรองและรายงานการเข้าเรียนแบบเต็ม",
                        "id": "Tidak ada layar Sertifikat dan laporan kehadiran lengkap",
                        "ms": "Tiada skrin Sijil dan laporan kehadiran penuh"
                    },
                    "content": {
                        "vi": "## Không có màn Chứng chỉ và Báo cáo điểm danh\n\nMenu của lễ tân không có **Certificates** hay **Attendance** report riêng. Khi phụ huynh hỏi về chứng chỉ đã cấp cho con hoặc muốn xem báo cáo điểm danh chi tiết, lễ tân không có màn hình chuyên dụng để tra cứu đầy đủ.\n\n### Việc lễ tân vẫn tra được Lễ tân vẫn tra được thông tin cơ bản qua hồ sơ trong **Students** (lớp đang học, trạng thái đăng ký) và lịch sử quét trong **MoovPass** (những buổi đã quét cổng) — đủ để trả lời phần lớn câu hỏi thường gặp mà không cần đụng đến báo cáo tài chính hay học thuật chi tiết. Câu hỏi sâu hơn về nội dung chứng chỉ hay phân tích điểm danh thì chuyển ACADEMIC/CENTER.",
                        "en": "## No Certificates screen or full attendance reports\n\nReception's menu has no dedicated **Certificates** or **Attendance** report screen. When a parent asks about a certificate issued to their child or wants a detailed attendance report, reception has no dedicated screen to look that up in full.\n\n### What reception can still check Reception can still look up basic information via **Students** (current class, registration status) and scan history under **MoovPass** (which sessions were scanned) — enough to answer most common questions without touching detailed financial or academic reports. Deeper questions about certificate content or attendance analysis go to ACADEMIC/CENTER.",
                        "zh": "## 没有证书页面和完整考勤报表\n\n前台的菜单中没有专门的**证书**或**考勤**报表页面。当家长询问已为孩子颁发的证书，或想查看详细的考勤报表时，前台没有专用页面可以完整查询。\n\n### 前台仍可查到的内容 前台仍可以通过**学员**（当前所在班级、报名状态）以及 **MoovPass** 中的扫描历史（哪些课次已刷闸机）查到基本信息——足以回答大部分常见问题，而无需接触详细的财务或学术报表。更深入的证书内容或考勤分析问题则转交给 ACADEMIC/CENTER。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「没有证书页面和完整考勤报表」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/students?boundary=certificates-attendance`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ไม่มีหน้าจอใบรับรองและรายงานการเข้าเรียนแบบเต็ม\n\nเมนูของพนักงานต้อนรับไม่มีหน้าจอ **ใบรับรอง** หรือรายงาน **การเข้าเรียน** โดยเฉพาะ เมื่อผู้ปกครองถามเกี่ยวกับใบรับรองที่ออกให้บุตร หรือต้องการดูรายงานการเข้าเรียนแบบละเอียด พนักงานต้อนรับไม่มีหน้าจอเฉพาะสำหรับค้นหาข้อมูลแบบครบถ้วน\n\n### สิ่งที่พนักงานต้อนรับยังตรวจสอบได้ พนักงานต้อนรับยังสามารถตรวจสอบข้อมูลพื้นฐานผ่าน **นักเรียน** (ชั้นเรียนปัจจุบัน สถานะการสมัคร) และประวัติการสแกนใน **MoovPass** (คาบที่สแกนประตูแล้ว) — เพียงพอสำหรับตอบคำถามที่พบบ่อยส่วนใหญ่โดยไม่ต้องแตะรายงานการเงินหรือวิชาการแบบละเอียด คำถามที่ลึกกว่านั้นเกี่ยวกับเนื้อหาใบรับรองหรือการวิเคราะห์การเข้าเรียนให้ส่งต่อ ACADEMIC/CENTER",
                        "id": "## Tidak ada layar Sertifikat dan laporan kehadiran lengkap\n\nMenu resepsionis tidak memiliki layar **Sertifikat** atau laporan **Kehadiran** khusus. Saat orang tua bertanya tentang sertifikat yang diterbitkan untuk anaknya atau ingin melihat laporan kehadiran rinci, resepsionis tidak punya layar khusus untuk mencarinya secara lengkap.\n\n### Apa yang masih bisa diperiksa resepsionis Resepsionis tetap bisa melihat info dasar lewat **Siswa** (kelas saat ini, status pendaftaran) dan riwayat scan di **MoovPass** (sesi mana yang sudah di-scan) — cukup untuk menjawab sebagian besar pertanyaan umum tanpa menyentuh laporan keuangan atau akademik rinci. Pertanyaan lebih dalam soal isi sertifikat atau analisis kehadiran diteruskan ke ACADEMIC/CENTER.",
                        "ms": "## Tiada skrin Sijil dan laporan kehadiran penuh\n\nMenu penyambut tetamu tidak mempunyai skrin **Sijil** atau laporan **Kehadiran** khusus. Apabila ibu bapa bertanya tentang sijil yang dikeluarkan untuk anak mereka atau mahu melihat laporan kehadiran terperinci, penyambut tetamu tiada skrin khusus untuk mencarinya secara lengkap.\n\n### Apa yang masih boleh disemak penyambut tetamu Penyambut tetamu masih boleh menyemak maklumat asas melalui **Pelajar** (kelas semasa, status pendaftaran) dan sejarah imbasan dalam **MoovPass** (sesi mana yang telah diimbas) — cukup untuk menjawab kebanyakan soalan lazim tanpa menyentuh laporan kewangan atau akademik terperinci. Soalan yang lebih mendalam tentang kandungan sijil atau analisis kehadiran diteruskan kepada ACADEMIC/CENTER."
                    },
                    "practicePath": "/admin/students?boundary=certificates-attendance",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-what-reception-can-check",
                    "title": {
                        "vi": "Những gì lễ tân vẫn tra cứu được",
                        "en": "What reception can still look up",
                        "zh": "前台仍可查询的内容",
                        "th": "สิ่งที่พนักงานต้อนรับยังค้นหาได้",
                        "id": "Apa yang masih bisa dicari resepsionis",
                        "ms": "Apa yang masih boleh dicari penyambut tetamu"
                    },
                    "content": {
                        "vi": "## Những gì lễ tân vẫn tra cứu được\n\nTrước khi chuyển việc cho người khác, hãy tự tra thử trong phạm vi quyền của mình: trạng thái đăng ký (đã/chưa xác nhận) tại **Registrations**, số lượt và lịch sử quét MoovPass tại **MoovPass**, thông tin lớp/lịch học tại **Classes/Schedules**. Phần lớn câu hỏi của phụ huynh giải quyết được chỉ bằng ba màn hình này.\n\n### Vì sao nên tra trước khi chuyển việc Chuyển việc ngay cả khi câu hỏi có thể tự trả lời làm chậm trải nghiệm của phụ huynh và tạo thêm việc không cần thiết cho ACADEMIC/ACCOUNTANT vốn đã bận với việc thuộc đúng chuyên môn của họ.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Những gì lễ tân vẫn tra cứu được\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/registrations?checkable=1`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## What reception can still look up\n\nBefore escalating to someone else, try looking it up first within your own permissions: registration status (confirmed/unconfirmed) in **Registrations**, MoovPass credit count and scan history in **MoovPass**, class/schedule details in **Classes/Schedules**. Most parent questions can be resolved with just these three screens.\n\n### Why check first before escalating Escalating a question you could answer yourself slows down the parent's experience and creates unnecessary extra work for ACADEMIC/ACCOUNTANT, who are already busy with matters in their own specialty.",
                        "zh": "## 前台仍可查询的内容\n\n在转交给他人之前，先在自己的权限范围内查一查：在**报名**中查看报名状态（已确认/未确认），在 **MoovPass** 中查看剩余次数和扫描历史，在**班级/课表**中查看班级/课表信息。绝大多数家长问题仅靠这三个页面就能解决。\n\n### 为何转交前应先自行查询 即使问题自己能回答，也直接转交，会拖慢家长的体验，并给本已忙于自己专业事务的 ACADEMIC/ACCOUNTANT 带来不必要的额外工作。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「前台仍可查询的内容」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/registrations?checkable=1`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## สิ่งที่พนักงานต้อนรับยังค้นหาได้\n\nก่อนส่งต่อให้คนอื่น ให้ลองค้นหาก่อนภายในสิทธิ์ของตนเอง: สถานะการสมัคร (ยืนยันแล้ว/ยังไม่ยืนยัน) ใน **การสมัคร** จำนวนเครดิตและประวัติการสแกน MoovPass ใน **MoovPass** รายละเอียดชั้นเรียน/ตารางเรียนใน **ชั้นเรียน/ตารางเรียน** คำถามส่วนใหญ่ของผู้ปกครองแก้ได้ด้วยหน้าจอทั้งสามนี้เท่านั้น\n\n### เหตุใดจึงควรค้นหาก่อนส่งต่อ การส่งต่อคำถามที่ตอบเองได้ทำให้ประสบการณ์ของผู้ปกครองช้าลง และสร้างงานเพิ่มโดยไม่จำเป็นให้ ACADEMIC/ACCOUNTANT ซึ่งยุ่งอยู่กับงานในความเชี่ยวชาญของตนเองอยู่แล้ว\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"สิ่งที่พนักงานต้อนรับยังค้นหาได้\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/registrations?checkable=1`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Apa yang masih bisa dicari resepsionis\n\nSebelum mengeskalasi ke orang lain, coba cari dulu dalam batas wewenang Anda sendiri: status pendaftaran (dikonfirmasi/belum) di **Pendaftaran**, jumlah kredit dan riwayat scan MoovPass di **MoovPass**, detail kelas/jadwal di **Kelas/Jadwal**. Sebagian besar pertanyaan orang tua bisa diselesaikan hanya dengan tiga layar ini.\n\n### Mengapa perlu memeriksa dulu sebelum eskalasi Mengeskalasi pertanyaan yang sebenarnya bisa Anda jawab sendiri memperlambat pengalaman orang tua dan menciptakan pekerjaan tambahan yang tidak perlu bagi ACADEMIC/ACCOUNTANT, yang sudah sibuk dengan urusan di bidang keahlian mereka sendiri.",
                        "ms": "## Apa yang masih boleh dicari penyambut tetamu\n\nSebelum eskalasi kepada orang lain, cuba cari dahulu dalam had kuasa anda sendiri: status pendaftaran (disahkan/belum) dalam **Pendaftaran**, jumlah kredit dan sejarah imbasan MoovPass dalam **MoovPass**, butiran kelas/jadual dalam **Kelas/Jadual**. Kebanyakan soalan ibu bapa dapat diselesaikan hanya dengan tiga skrin ini.\n\n### Sebab perlu menyemak dahulu sebelum eskalasi Mengeskalasi soalan yang sebenarnya boleh anda jawab sendiri memperlahankan pengalaman ibu bapa dan mencipta kerja tambahan yang tidak perlu untuk ACADEMIC/ACCOUNTANT, yang sudah sibuk dengan urusan dalam kepakaran mereka sendiri."
                    },
                    "practicePath": "/admin/registrations?checkable=1",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "reception-escalation-checklist",
                    "title": {
                        "vi": "Checklist khi chuyển việc",
                        "en": "Checklist for escalating",
                        "zh": "转交时的检查清单",
                        "th": "รายการตรวจสอบเมื่อส่งต่องาน",
                        "id": "Daftar periksa saat eskalasi",
                        "ms": "Senarai semak untuk eskalasi"
                    },
                    "content": {
                        "vi": "## Checklist khi chuyển việc\n\nKhi thực sự cần chuyển việc, ghi đủ 4 thứ trong ghi chú **Inbox**: (1) học viên/phụ huynh liên quan, (2) lớp hoặc đăng ký liên quan, (3) nội dung yêu cầu cụ thể, (4) người bạn đã báo (ACADEMIC/ACCOUNTANT/CENTER). Sau đó theo dõi tới khi có phản hồi, không coi như xong việc ngay khi vừa báo xong.\n\n### Vì sao phải theo dõi tới cùng Với phụ huynh, người họ tiếp xúc đầu tiên là lễ tân — nếu yêu cầu bị 'rơi' sau khi chuyển đi, họ vẫn quay lại hỏi lễ tân trước. Theo dõi tới khi có phản hồi giữ trải nghiệm phụ huynh liền mạch dù công việc đã đổi người xử lý.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở màn hình thực hành.\n- Đối chiếu bài \"Checklist khi chuyển việc\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/inbox?handoff-checklist=1`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Checklist for escalating\n\nWhen escalation is truly needed, log four things in the **Inbox** note: (1) the student/parent involved, (2) the related class or registration, (3) the specific content of the request, (4) who you notified (ACADEMIC/ACCOUNTANT/CENTER). Then follow up until there's a response — don't consider it done the moment you've notified someone.\n\n### Why follow through to the end Reception is the parent's first point of contact — if a request 'falls through the cracks' after being escalated, the parent will still come back to reception first. Following up until resolved keeps the parent's experience seamless even though the work changed hands.",
                        "zh": "## 转交时的检查清单\n\n确实需要转交时，在**收件箱**备注中记录齐全 4 项内容：（1）相关学员/家长，（2）相关班级或报名，（3）具体请求内容，（4）你已通知的人（ACADEMIC/ACCOUNTANT/CENTER）。之后要持续跟进直到有回应，不能认为通知完就算完事。\n\n### 为何要跟进到底 家长最初接触的就是前台——如果请求转交出去后被'漏接'，家长仍然会先回来问前台。跟进到有回应，能让家长的体验保持连贯，即便处理人已经换了。\n\n### 快速检查\n\n- 打开 打开练习页面。\n- 将「转交时的检查清单」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/inbox?handoff-checklist=1`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## รายการตรวจสอบเมื่อส่งต่องาน\n\nเมื่อจำเป็นต้องส่งต่องานจริงๆ ให้บันทึก 4 สิ่งในบันทึก **กล่องข้อความ**: (1) นักเรียน/ผู้ปกครองที่เกี่ยวข้อง (2) ชั้นเรียนหรือการสมัครที่เกี่ยวข้อง (3) เนื้อหาคำขอที่เจาะจง (4) ผู้ที่คุณแจ้งไป (ACADEMIC/ACCOUNTANT/CENTER) จากนั้นติดตามจนกว่าจะได้รับการตอบกลับ อย่าคิดว่างานเสร็จทันทีที่แจ้งไปแล้ว\n\n### เหตุใดจึงต้องติดตามจนจบ จุดสัมผัสแรกของผู้ปกครองคือพนักงานต้อนรับ — หากคำขอ 'ตกหล่น' หลังส่งต่อไปแล้ว ผู้ปกครองก็ยังคงกลับมาถามพนักงานต้อนรับก่อนอยู่ดี การติดตามจนได้รับการตอบกลับช่วยรักษาประสบการณ์ของผู้ปกครองให้ต่อเนื่องแม้งานจะเปลี่ยนมือ\n\n### ตรวจเร็ว\n\n- เปิด เปิดหน้าฝึกปฏิบัติ\n- เทียบ \"รายการตรวจสอบเมื่อส่งต่องาน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/inbox?handoff-checklist=1`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Daftar periksa saat eskalasi\n\nSaat eskalasi benar-benar diperlukan, catat 4 hal di catatan **Inbox**: (1) siswa/orang tua terkait, (2) kelas atau pendaftaran terkait, (3) isi permintaan secara spesifik, (4) siapa yang Anda beri tahu (ACADEMIC/ACCOUNTANT/CENTER). Lalu tindak lanjuti sampai ada respons — jangan anggap selesai begitu saja setelah memberi tahu seseorang.\n\n### Mengapa harus ditindaklanjuti sampai tuntas Resepsionis adalah titik kontak pertama orang tua — jika permintaan 'terjatuh' setelah dieskalasi, orang tua tetap akan kembali bertanya ke resepsionis dulu. Menindaklanjuti sampai ada respons menjaga pengalaman orang tua tetap mulus meski pekerjaan sudah berpindah tangan.",
                        "ms": "## Senarai semak untuk eskalasi\n\nApabila eskalasi benar-benar diperlukan, catat 4 perkara dalam nota **Peti Masuk**: (1) pelajar/ibu bapa yang berkaitan, (2) kelas atau pendaftaran berkaitan, (3) kandungan permintaan secara khusus, (4) siapa yang anda maklumkan (ACADEMIC/ACCOUNTANT/CENTER). Kemudian susuli sehingga ada maklum balas — jangan anggap selesai sebaik sahaja anda memaklumkan seseorang.\n\n### Sebab perlu disusuli sehingga selesai Penyambut tetamu ialah titik hubungan pertama ibu bapa — jika permintaan 'tercicir' selepas dieskalasi, ibu bapa tetap akan kembali bertanya kepada penyambut tetamu dahulu. Menyusuli sehingga ada maklum balas mengekalkan pengalaman ibu bapa lancar walaupun tugas telah bertukar tangan."
                    },
                    "practicePath": "/admin/inbox?handoff-checklist=1",
                    "practiceLabel": {
                        "vi": "Mở màn hình thực hành",
                        "en": "Open practice screen",
                        "zh": "打开练习页面",
                        "th": "เปิดหน้าฝึกปฏิบัติ",
                        "id": "Buka layar praktik",
                        "ms": "Buka skrin latihan"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Lễ tân có xem được hoá đơn học phí của học viên không?",
                            "en": "Can reception view a student's tuition invoice?",
                            "zh": "前台能查看学员的学费发票吗？",
                            "th": "พนักงานต้อนรับดูใบแจ้งหนี้ค่าเล่าเรียนของนักเรียนได้หรือไม่?",
                            "id": "Bisakah resepsionis melihat faktur SPP siswa?",
                            "ms": "Bolehkah penyambut tetamu melihat invois yuran pelajar?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Có, vì lễ tân là người thu tiền",
                                    "en": "Yes, because reception is the one collecting payment",
                                    "zh": "可以，因为前台是收款人",
                                    "th": "ได้ เพราะพนักงานต้อนรับเป็นผู้รับเงิน",
                                    "id": "Ya, karena resepsionis yang menerima pembayaran",
                                    "ms": "Ya, kerana penyambut tetamu ialah orang yang menerima bayaran"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Không, chỉ CENTER/COMPLEX/PARTNER và ACCOUNTANT mới xem được",
                                    "en": "No, only CENTER/COMPLEX/PARTNER and ACCOUNTANT can view it",
                                    "zh": "不能，只有 CENTER/COMPLEX/PARTNER 和 ACCOUNTANT 才能查看",
                                    "th": "ไม่ได้ มีเพียง CENTER/COMPLEX/PARTNER และ ACCOUNTANT เท่านั้นที่ดูได้",
                                    "id": "Tidak, hanya CENTER/COMPLEX/PARTNER dan ACCOUNTANT yang bisa melihatnya",
                                    "ms": "Tidak, hanya CENTER/COMPLEX/PARTNER dan ACCOUNTANT boleh melihatnya"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Có, nhưng chỉ xem được của học viên mình phụ trách",
                                    "en": "Yes, but only for students they personally handle",
                                    "zh": "可以，但只能查看自己负责的学员",
                                    "th": "ได้ แต่ดูได้เฉพาะนักเรียนที่ตนดูแล",
                                    "id": "Ya, tapi hanya untuk siswa yang mereka tangani sendiri",
                                    "ms": "Ya, tetapi hanya untuk pelajar yang mereka kendalikan sendiri"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Có, nếu được CENTER cấp thêm quyền tạm thời",
                                    "en": "Yes, if CENTER grants temporary extra access",
                                    "zh": "可以，如果 CENTER 授予临时额外权限",
                                    "th": "ได้ หากศูนย์ให้สิทธิ์เพิ่มเติมชั่วคราว",
                                    "id": "Ya, jika CENTER memberikan akses tambahan sementara",
                                    "ms": "Ya, jika CENTER memberikan akses tambahan sementara"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "RECEPTION không nằm trong nhóm được xem hoá đơn học phí, dù là người trực tiếp thu chứng từ thanh toán lúc xác nhận đăng ký.",
                            "en": "RECEPTION is not among the roles that can view tuition invoices, even though it directly collects payment proof when confirming registrations.",
                            "zh": "RECEPTION 不属于可查看学费发票的角色，尽管它在确认报名时直接收取付款凭证。",
                            "th": "RECEPTION ไม่ได้อยู่ในกลุ่มที่ดูใบแจ้งหนี้ค่าเล่าเรียนได้ แม้จะเป็นผู้เก็บหลักฐานการชำระเงินโดยตรงตอนยืนยันการสมัคร",
                            "id": "RECEPTION tidak termasuk peran yang bisa melihat faktur SPP, meski secara langsung mengumpulkan bukti pembayaran saat mengonfirmasi pendaftaran.",
                            "ms": "RECEPTION tidak termasuk peranan yang boleh melihat invois yuran, walaupun secara langsung mengumpul bukti bayaran semasa mengesahkan pendaftaran."
                        }
                    },
                    {
                        "question": {
                            "vi": "Hoá đơn gói cước (subscription) của trung tâm dành cho ai xem?",
                            "en": "Who can view the center's subscription invoices?",
                            "zh": "中心的订阅套餐发票由谁查看？",
                            "th": "ใบแจ้งหนี้แพ็กเกจสมาชิก (subscription) ของศูนย์ให้ใครดู?",
                            "id": "Siapa yang bisa melihat faktur langganan pusat?",
                            "ms": "Siapakah yang boleh melihat invois langganan pusat?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "RECEPTION và ACADEMIC",
                                    "en": "RECEPTION and ACADEMIC",
                                    "zh": "RECEPTION 和 ACADEMIC",
                                    "th": "RECEPTION และ ACADEMIC",
                                    "id": "RECEPTION dan ACADEMIC",
                                    "ms": "RECEPTION dan ACADEMIC"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Bất kỳ nhân viên nào của trung tâm",
                                    "en": "Any staff member of the center",
                                    "zh": "中心的任何员工",
                                    "th": "พนักงานของศูนย์คนใดก็ได้",
                                    "id": "Semua staf pusat",
                                    "ms": "Mana-mana kakitangan pusat"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "SYSTEM_ADMIN (đây là hoá đơn mua gói phần mềm MoovPark)",
                                    "en": "SYSTEM_ADMIN (this is the invoice for the MoovPark software plan)",
                                    "zh": "SYSTEM_ADMIN（这是购买 MoovPark 软件套餐的发票）",
                                    "th": "SYSTEM_ADMIN (นี่คือใบแจ้งหนี้สำหรับการซื้อแพ็กเกจซอฟต์แวร์ MoovPark)",
                                    "id": "SYSTEM_ADMIN (ini faktur untuk paket software MoovPark)",
                                    "ms": "SYSTEM_ADMIN (ini invois untuk pakej perisian MoovPark)"
                                },
                                "correct": true
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Phụ huynh học viên",
                                    "en": "Parents of students",
                                    "zh": "学员家长",
                                    "th": "ผู้ปกครองนักเรียน",
                                    "id": "Orang tua siswa",
                                    "ms": "Ibu bapa pelajar"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Hoá đơn gói cước là hoá đơn trung tâm mua gói phần mềm MoovPark, chỉ SYSTEM_ADMIN quản lý qua AdminInvoiceController.",
                            "en": "Subscription invoices are for the center's purchase of the MoovPark software plan, managed only by SYSTEM_ADMIN via AdminInvoiceController.",
                            "zh": "订阅套餐发票是中心购买 MoovPark 软件套餐的发票，仅由 SYSTEM_ADMIN 通过 AdminInvoiceController 管理。",
                            "th": "ใบแจ้งหนี้แพ็กเกจสมาชิกคือใบแจ้งหนี้ที่ศูนย์ซื้อแพ็กเกจซอฟต์แวร์ MoovPark จัดการโดย SYSTEM_ADMIN ผ่าน AdminInvoiceController เท่านั้น",
                            "id": "Faktur langganan adalah untuk pembelian paket software MoovPark oleh pusat, hanya dikelola SYSTEM_ADMIN lewat AdminInvoiceController.",
                            "ms": "Invois langganan adalah untuk pembelian pakej perisian MoovPark oleh pusat, hanya diuruskan oleh SYSTEM_ADMIN melalui AdminInvoiceController."
                        }
                    },
                    {
                        "question": {
                            "vi": "Lễ tân KHÔNG có màn hình chuyên dụng nào? (chọn tất cả đáp án đúng)",
                            "en": "Which dedicated screens does reception NOT have? (select all correct answers)",
                            "zh": "前台没有哪些专用页面？（选择所有正确答案）",
                            "th": "พนักงานต้อนรับไม่มีหน้าจอเฉพาะใดบ้าง? (เลือกคำตอบที่ถูกทั้งหมด)",
                            "id": "Layar khusus mana yang TIDAK dimiliki resepsionis? (pilih semua jawaban benar)",
                            "ms": "Skrin khusus manakah TIDAK dimiliki penyambut tetamu? (pilih semua jawapan betul)"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Certificates",
                                    "en": "Certificates",
                                    "zh": "证书",
                                    "th": "ใบรับรอง",
                                    "id": "Sertifikat",
                                    "ms": "Sijil"
                                },
                                "correct": true
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Attendance report đầy đủ",
                                    "en": "Full Attendance report",
                                    "zh": "完整的考勤报表",
                                    "th": "รายงานการเข้าเรียนแบบเต็ม",
                                    "id": "Laporan Kehadiran lengkap",
                                    "ms": "Laporan Kehadiran penuh"
                                },
                                "correct": false
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Students",
                                    "en": "Students",
                                    "zh": "学员",
                                    "th": "นักเรียน",
                                    "id": "Siswa",
                                    "ms": "Pelajar"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Registrations",
                                    "en": "Registrations",
                                    "zh": "报名",
                                    "th": "การสมัคร",
                                    "id": "Pendaftaran",
                                    "ms": "Pendaftaran"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Certificates và Attendance report đầy đủ không có trong menu RECEPTION; Students và Registrations thì có.",
                            "en": "Certificates and the full Attendance report are not in the RECEPTION menu; Students and Registrations are.",
                            "zh": "证书和完整的考勤报表不在 RECEPTION 菜单中；学员和报名则在。",
                            "th": "ใบรับรองและรายงานการเข้าเรียนแบบเต็มไม่มีอยู่ในเมนู RECEPTION ส่วนนักเรียนและการสมัครมีอยู่",
                            "id": "Sertifikat dan laporan Kehadiran lengkap tidak ada di menu RECEPTION; Siswa dan Pendaftaran ada.",
                            "ms": "Sijil dan laporan Kehadiran penuh tiada dalam menu RECEPTION; Pelajar dan Pendaftaran ada."
                        }
                    },
                    {
                        "question": {
                            "vi": "Khi phụ huynh hỏi về điểm danh của con, lễ tân nên làm gì trước tiên?",
                            "en": "When a parent asks about their child's attendance, what should reception do first?",
                            "zh": "当家长询问孩子的考勤情况时，前台应该先做什么？",
                            "th": "เมื่อผู้ปกครองถามเกี่ยวกับการเข้าเรียนของบุตร พนักงานต้อนรับควรทำอะไรก่อน?",
                            "id": "Saat orang tua bertanya soal kehadiran anaknya, apa yang harus dilakukan resepsionis lebih dulu?",
                            "ms": "Apabila ibu bapa bertanya tentang kehadiran anak mereka, apakah yang perlu dilakukan penyambut tetamu dahulu?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Từ chối trả lời và chuyển thẳng lên CENTER",
                                    "en": "Refuse to answer and escalate straight to CENTER",
                                    "zh": "拒绝回答并直接转交 CENTER",
                                    "th": "ปฏิเสธที่จะตอบและส่งต่อไปยัง CENTER ทันที",
                                    "id": "Menolak menjawab dan langsung eskalasi ke CENTER",
                                    "ms": "Menolak menjawab dan terus eskalasi kepada CENTER"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Tra thông tin cơ bản qua hồ sơ Students và lịch sử quét MoovPass trước",
                                    "en": "Look up basic info via the Students profile and MoovPass scan history first",
                                    "zh": "先通过学员档案和 MoovPass 扫描历史查询基本信息",
                                    "th": "ตรวจสอบข้อมูลพื้นฐานผ่านข้อมูลนักเรียนและประวัติการสแกน MoovPass ก่อน",
                                    "id": "Mencari info dasar lewat profil Siswa dan riwayat scan MoovPass dulu",
                                    "ms": "Mencari maklumat asas melalui profil Pelajar dan sejarah imbasan MoovPass dahulu"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Bịa ra một câu trả lời hợp lý",
                                    "en": "Make up a plausible-sounding answer",
                                    "zh": "编造一个听起来合理的答案",
                                    "th": "สร้างคำตอบที่ฟังดูสมเหตุสมผลขึ้นมาเอง",
                                    "id": "Mengarang jawaban yang terdengar masuk akal",
                                    "ms": "Mereka jawapan yang kedengaran munasabah"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Yêu cầu phụ huynh tự đăng nhập kiểm tra",
                                    "en": "Tell the parent to log in and check themselves",
                                    "zh": "让家长自行登录查看",
                                    "th": "ให้ผู้ปกครองเข้าสู่ระบบตรวจสอบเอง",
                                    "id": "Menyuruh orang tua login dan cek sendiri",
                                    "ms": "Menyuruh ibu bapa log masuk dan semak sendiri"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Students và Scan History trong MoovPass đủ để trả lời phần lớn câu hỏi cơ bản mà không cần báo cáo điểm danh chuyên sâu.",
                            "en": "Students and MoovPass Scan History are enough to answer most basic questions without needing a deep attendance report.",
                            "zh": "学员和 MoovPass 扫描历史足以回答大多数基本问题，无需深入的考勤报表。",
                            "th": "นักเรียนและประวัติการสแกนใน MoovPass เพียงพอสำหรับตอบคำถามพื้นฐานส่วนใหญ่โดยไม่ต้องใช้รายงานการเข้าเรียนเชิงลึก",
                            "id": "Siswa dan Riwayat Scan MoovPass cukup untuk menjawab sebagian besar pertanyaan dasar tanpa perlu laporan kehadiran mendalam.",
                            "ms": "Pelajar dan Sejarah Imbasan MoovPass cukup untuk menjawab kebanyakan soalan asas tanpa memerlukan laporan kehadiran mendalam."
                        }
                    },
                    {
                        "question": {
                            "vi": "Checklist chuyển việc trong Inbox cần ghi đủ mấy thứ?",
                            "en": "How many things must the Inbox escalation note include?",
                            "zh": "收件箱转交备注需要记录几项内容？",
                            "th": "รายการตรวจสอบการส่งต่องานในกล่องข้อความต้องบันทึกกี่อย่าง?",
                            "id": "Berapa hal yang harus dicatat dalam catatan eskalasi Inbox?",
                            "ms": "Berapakah perkara yang perlu dicatat dalam nota eskalasi Peti Masuk?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "2: học viên và nội dung",
                                    "en": "2: student and content",
                                    "zh": "2 项：学员和内容",
                                    "th": "2: นักเรียนและเนื้อหา",
                                    "id": "2: siswa dan konten",
                                    "ms": "2: pelajar dan kandungan"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "4: học viên/phụ huynh, lớp hoặc đăng ký liên quan, nội dung yêu cầu, người đã báo",
                                    "en": "4: student/parent, related class or registration, specific request content, who was notified",
                                    "zh": "4 项：相关学员/家长、相关班级或报名、具体请求内容、已通知的人",
                                    "th": "4: นักเรียน/ผู้ปกครอง ชั้นเรียนหรือการสมัครที่เกี่ยวข้อง เนื้อหาคำขอ ผู้ที่แจ้งไป",
                                    "id": "4: siswa/orang tua, kelas atau pendaftaran terkait, isi permintaan, siapa yang diberi tahu",
                                    "ms": "4: pelajar/ibu bapa, kelas atau pendaftaran berkaitan, kandungan permintaan, siapa yang dimaklumkan"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "1: chỉ cần tên phụ huynh",
                                    "en": "1: just the parent's name",
                                    "zh": "1 项：只需家长姓名",
                                    "th": "1: ชื่อผู้ปกครองเท่านั้น",
                                    "id": "1: hanya nama orang tua",
                                    "ms": "1: hanya nama ibu bapa"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Không cần ghi gì, chỉ cần gọi điện báo miệng",
                                    "en": "Nothing written — a verbal notice by phone is enough",
                                    "zh": "无需记录，口头电话通知即可",
                                    "th": "ไม่ต้องบันทึกอะไร แค่โทรแจ้งด้วยวาจาก็พอ",
                                    "id": "Tidak perlu mencatat apa pun, cukup memberi tahu lewat telepon",
                                    "ms": "Tidak perlu mencatat apa-apa, cukup memaklumkan melalui telefon"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Ghi đủ 4 thứ giúp người tiếp nhận hiểu ngay bối cảnh mà không cần hỏi lại lễ tân hay phụ huynh lần nữa.",
                            "en": "Logging all four lets the receiving person understand the context immediately, without re-asking reception or the parent.",
                            "zh": "记录齐全这 4 项能让接手人立即了解上下文，无需再次询问前台或家长。",
                            "th": "การบันทึกครบ 4 อย่างช่วยให้ผู้รับเรื่องเข้าใจบริบททันทีโดยไม่ต้องถามพนักงานต้อนรับหรือผู้ปกครองซ้ำอีก",
                            "id": "Mencatat keempat hal ini membuat penerima langsung memahami konteksnya tanpa perlu bertanya ulang ke resepsionis atau orang tua.",
                            "ms": "Mencatat keempat-empat perkara ini membolehkan penerima segera memahami konteksnya tanpa perlu bertanya semula kepada penyambut tetamu atau ibu bapa."
                        }
                    },
                    {
                        "question": {
                            "vi": "Vì sao lễ tân phải theo dõi tới khi có phản hồi sau khi chuyển việc?",
                            "en": "Why must reception follow up until there's a response after escalating?",
                            "zh": "为何前台在转交后必须跟进直到有回应？",
                            "th": "เหตุใดพนักงานต้อนรับต้องติดตามจนกว่าจะได้รับการตอบกลับหลังส่งต่องาน?",
                            "id": "Mengapa resepsionis harus menindaklanjuti sampai ada respons setelah eskalasi?",
                            "ms": "Sebab penyambut tetamu perlu menyusuli sehingga ada maklum balas selepas eskalasi?"
                        },
                        "options": [
                            {
                                "key": "A",
                                "text": {
                                    "vi": "Vì hệ thống tự động xoá yêu cầu sau 24 giờ",
                                    "en": "Because the system auto-deletes requests after 24 hours",
                                    "zh": "因为系统会在 24 小时后自动删除请求",
                                    "th": "เพราะระบบจะลบคำขออัตโนมัติหลัง 24 ชั่วโมง",
                                    "id": "Karena sistem otomatis menghapus permintaan setelah 24 jam",
                                    "ms": "Kerana sistem memadam permintaan secara automatik selepas 24 jam"
                                },
                                "correct": false
                            },
                            {
                                "key": "B",
                                "text": {
                                    "vi": "Vì lễ tân là điểm chạm đầu tiên của phụ huynh — nếu yêu cầu bị rơi, họ vẫn quay lại hỏi lễ tân trước",
                                    "en": "Because reception is the parent's first point of contact — if a request falls through, they'll come back to reception first",
                                    "zh": "因为前台是家长的第一接触点——如果请求被漏接，家长仍会先回来问前台",
                                    "th": "เพราะพนักงานต้อนรับคือจุดสัมผัสแรกของผู้ปกครอง — หากคำขอตกหล่น ผู้ปกครองก็ยังกลับมาถามพนักงานต้อนรับก่อน",
                                    "id": "Karena resepsionis adalah titik kontak pertama orang tua — jika permintaan terjatuh, mereka akan kembali bertanya ke resepsionis dulu",
                                    "ms": "Kerana penyambut tetamu ialah titik hubungan pertama ibu bapa — jika permintaan tercicir, mereka akan kembali bertanya kepada penyambut tetamu dahulu"
                                },
                                "correct": true
                            },
                            {
                                "key": "C",
                                "text": {
                                    "vi": "Vì ACADEMIC/ACCOUNTANT không bao giờ trả lời",
                                    "en": "Because ACADEMIC/ACCOUNTANT never reply",
                                    "zh": "因为 ACADEMIC/ACCOUNTANT 从不回复",
                                    "th": "เพราะ ACADEMIC/ACCOUNTANT ไม่เคยตอบกลับ",
                                    "id": "Karena ACADEMIC/ACCOUNTANT tidak pernah membalas",
                                    "ms": "Kerana ACADEMIC/ACCOUNTANT tidak pernah membalas"
                                },
                                "correct": false
                            },
                            {
                                "key": "D",
                                "text": {
                                    "vi": "Vì đó là cách duy nhất để được tính lương thưởng",
                                    "en": "Because it's the only way to earn a bonus",
                                    "zh": "因为那是获得奖金的唯一方式",
                                    "th": "เพราะเป็นวิธีเดียวที่จะได้โบนัส",
                                    "id": "Karena itu satu-satunya cara mendapatkan bonus",
                                    "ms": "Kerana itu satu-satunya cara untuk mendapatkan bonus"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Trải nghiệm phụ huynh liền mạch phụ thuộc vào việc lễ tân theo dõi tới cùng, dù công việc đã đổi người xử lý.",
                            "en": "A seamless parent experience depends on reception following through, even though the work has changed hands.",
                            "zh": "家长体验的连贯性取决于前台能否跟进到底，即便处理人已经换了。",
                            "th": "ประสบการณ์ของผู้ปกครองที่ต่อเนื่องขึ้นอยู่กับการที่พนักงานต้อนรับติดตามจนจบ แม้งานจะเปลี่ยนมือไปแล้ว",
                            "id": "Pengalaman orang tua yang mulus bergantung pada resepsionis yang menindaklanjuti sampai tuntas, meski pekerjaan sudah berpindah tangan.",
                            "ms": "Pengalaman ibu bapa yang lancar bergantung kepada penyambut tetamu yang menyusuli sehingga selesai, walaupun tugas telah bertukar tangan."
                        }
                    }
                ]
            }
        }
    ]
};
