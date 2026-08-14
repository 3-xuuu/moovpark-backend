export default {
    "role": "ACADEMIC",
    "slug": "moovpark-for-academic",
    "title": {
        "vi": "MoovPark cho học vụ",
        "en": "MoovPark for academic teams",
        "zh": "面向教务团队的 MoovPark",
        "th": "MoovPark สำหรับทีมวิชาการ",
        "id": "MoovPark untuk tim akademik",
        "ms": "MoovPark untuk pasukan akademik"
    },
    "summary": {
        "vi": "Quản lý chương trình, khoá học, lớp, giáo viên, tài liệu và chất lượng học tập.",
        "en": "Manage programs, courses, classes, teachers, materials, and learning quality.",
        "zh": "管理项目、课程、班级、教师、材料和学习质量。",
        "th": "จัดการ programs, courses, classes, teachers, materials และคุณภาพการเรียน",
        "id": "Mengelola programs, courses, classes, teachers, materials, dan kualitas belajar.",
        "ms": "Mengurus programs, courses, classes, teachers, materials dan kualiti pembelajaran."
    },
    "description": {
        "vi": "Khoá này hướng dẫn ACADEMIC kiểm soát cây nội dung học thuật: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates và notifications trong phạm vi học vụ.",
        "en": "This course teaches ACADEMIC users to control the academic content tree: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates, and notifications.",
        "zh": "本课程指导 ACADEMIC 控制教学内容树：Programs、Courses、Classes、Schedules、Teacher Assignments、Lessons、批量导入、报告模板、考勤、证书和通知。",
        "th": "คอร์สนี้สอน ACADEMIC ควบคุม academic content tree: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates และ notifications",
        "id": "Kursus ini mengajarkan ACADEMIC mengontrol pohon konten akademik: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates, dan notifications.",
        "ms": "Kursus ini mengajar ACADEMIC mengawal pokok kandungan akademik: Programs, Courses, Classes, Schedules, Teacher Assignments, Lessons, bulk import, report templates, attendance, certificates dan notifications."
    },
    "chapters": [
        {
            "slug": "academic-role-and-content-tree",
            "title": {
                "vi": "Vai trò Học vụ và cây nội dung",
                "en": "The Academic role and the content tree",
                "zh": "学务角色与内容树",
                "th": "บทบาทฝ่ายวิชาการและโครงสร้างเนื้อหา",
                "id": "Peran Akademik dan pohon konten",
                "ms": "Peranan Akademik dan pokok kandungan"
            },
            "lessons": [
                {
                    "slug": "academic-role-overview",
                    "title": {
                        "vi": "Học vụ (ACADEMIC) làm gì",
                        "en": "What the Academic role does",
                        "zh": "学务角色（ACADEMIC）负责什么",
                        "th": "บทบาท ACADEMIC ทำอะไรบ้าง",
                        "id": "Apa yang dilakukan peran Akademik (ACADEMIC)",
                        "ms": "Apakah yang dilakukan peranan Akademik (ACADEMIC)"
                    },
                    "content": {
                        "vi": "## Học vụ (ACADEMIC) làm gì\n\nHọc vụ (StaffRole.ACADEMIC) là nhân sự quản lý nội dung học: Chương trình, Khoá học, Lớp và Bài học.\n\n### Việc chính\n1. Dựng Chương trình và Khoá học đúng cấu trúc.\n2. Mở Lớp từ Khoá học, xếp lịch và phân công giáo viên.\n3. Soạn bài học và gắn tài liệu.\n4. Import hàng loạt cây học thuật khi cần lên dữ liệu nhanh. Học vụ dùng chung một entity Staff với các vai trò khác (RECEPTION, SALES, ACCOUNTANT...), phân biệt bằng cột role — không có bảng riêng.\n\n### Cách kiểm tra nhanh\n\n- Mở Xem menu Học vụ.\n- Đối chiếu bài \"Học vụ (ACADEMIC) làm gì\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/programs?role=academic`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## What the Academic role does\n\nThe Academic role (StaffRole.ACADEMIC) manages learning content: Programs, Courses, Classes, and Lessons.\n\n### Core duties\n1. Build Programs and Courses with the correct structure.\n2. Open Classes from Courses, set schedules, and assign teachers.\n3. Write lessons and attach materials.\n4. Bulk-import the academic tree when data needs to go in fast. Academic shares one Staff entity with other roles (RECEPTION, SALES, ACCOUNTANT...), distinguished only by a role column — there is no separate table.\n\n### Quick check\n\n- Open View the Academic menu.\n- Compare \"What the Academic role does\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/programs?role=academic`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 学务角色（ACADEMIC）负责什么\n\n学务角色（StaffRole.ACADEMIC）负责管理学习内容：项目、课程、班级与课节。### 主要工作\n1. 按正确结构创建项目与课程。2. 从课程开班、排课并分配教师。3. 撰写课节内容并附加资料。4. 需要快速录入数据时批量导入学术树。 学务与其他角色（RECEPTION、SALES、ACCOUNTANT 等）共用同一个 Staff 实体，仅通过角色列区分，并没有独立数据表。\n\n### 运营备注\n\n学务角色（ACADEMIC）负责什么\n\n### 快速检查\n\n- 打开 查看学务菜单。\n- 将「学务角色（ACADEMIC）负责什么」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/programs?role=academic`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## บทบาท ACADEMIC ทำอะไรบ้าง\n\nบทบาทฝ่ายวิชาการ (StaffRole.ACADEMIC) ดูแลเนื้อหาการเรียน ได้แก่ โปรแกรม คอร์ส ชั้นเรียน และบทเรียน\n\n### งานหลัก\n1. สร้างโปรแกรมและคอร์สให้มีโครงสร้างถูกต้อง\n2. เปิดชั้นเรียนจากคอร์ส จัดตารางเรียน และมอบหมายครู\n3. เขียนเนื้อหาบทเรียนและแนบเอกสาร\n4. นำเข้าโครงสร้างวิชาการเป็นชุดใหญ่เมื่อต้องใส่ข้อมูลเร็ว ฝ่ายวิชาการใช้ตาราง Staff ร่วมกับบทบาทอื่น (RECEPTION, SALES, ACCOUNTANT ฯลฯ) แยกกันด้วยคอลัมน์ role เท่านั้น ไม่มีตารางแยก\n\n### ตรวจเร็ว\n\n- เปิด ดูเมนูฝ่ายวิชาการ\n- เทียบ \"บทบาท ACADEMIC ทำอะไรบ้าง\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/programs?role=academic`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Apa yang dilakukan peran Akademik (ACADEMIC)\n\nPeran Akademik (StaffRole.ACADEMIC) mengelola konten belajar: Program, Kursus, Kelas, dan Pelajaran.\n\n### Tugas utama\n1. Membangun Program dan Kursus dengan struktur yang benar.\n2. Membuka Kelas dari Kursus, mengatur jadwal, dan menugaskan guru.\n3. Menulis pelajaran dan melampirkan materi.\n4. Mengimpor massal pohon akademik saat data perlu masuk cepat. Akademik berbagi satu entitas Staff dengan peran lain (RECEPTION, SALES, ACCOUNTANT...), dibedakan hanya lewat kolom role — tidak ada tabel terpisah.\n\n### Cek cepat\n\n- Buka Lihat menu Akademik.\n- Cocokkan \"Apa yang dilakukan peran Akademik (ACADEMIC)\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/programs?role=academic`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Apakah yang dilakukan peranan Akademik (ACADEMIC)\n\nPeranan Akademik (StaffRole.ACADEMIC) menguruskan kandungan pembelajaran: Program, Kursus, Kelas dan Pelajaran.\n\n### Tugas utama\n1. Bina Program dan Kursus dengan struktur yang betul.\n2. Buka Kelas daripada Kursus, atur jadual dan tugaskan guru.\n3. Tulis pelajaran dan lampirkan bahan.\n4. Import pukal pokok akademik apabila data perlu dimasukkan dengan cepat. Akademik berkongsi satu entiti Staff dengan peranan lain (RECEPTION, SALES, ACCOUNTANT...), dibezakan hanya melalui lajur role — tiada jadual berasingan.\n\n### Semakan cepat\n\n- Buka Lihat menu Akademik.\n- Padankan \"Apakah yang dilakukan peranan Akademik (ACADEMIC)\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\nNota operasi: Laluan latihan pelajaran ini ialah `/admin/programs?role=academic`; gunakan skrin itu untuk menyemak jejak, bukan fail luar."
                    },
                    "practicePath": "/admin/programs?role=academic",
                    "practiceLabel": {
                        "vi": "Xem menu Học vụ",
                        "en": "View the Academic menu",
                        "zh": "查看学务菜单",
                        "th": "ดูเมนูฝ่ายวิชาการ",
                        "id": "Lihat menu Akademik",
                        "ms": "Lihat menu Akademik"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-content-tree",
                    "title": {
                        "vi": "Cây nội dung: Chương trình → Khoá học → Lớp → Bài học",
                        "en": "The content tree: Program → Course → Class → Lesson",
                        "zh": "内容树：项目 → 课程 → 班级 → 课节",
                        "th": "โครงสร้างเนื้อหา: โปรแกรม → คอร์ส → ชั้นเรียน → บทเรียน",
                        "id": "Pohon konten: Program → Kursus → Kelas → Pelajaran",
                        "ms": "Pokok kandungan: Program → Kursus → Kelas → Pelajaran"
                    },
                    "content": {
                        "vi": "## Cây nội dung: Chương trình → Khoá học → Lớp → Bài học\n\nCây nội dung có 4 tầng, mỗi tầng phục vụ một mục đích khác nhau.\n\n### Bốn tầng\n1. Chương trình (AcademicProgram): nhóm lớn, ví dụ \"Tiếng Anh thiếu nhi\".\n2. Khoá học (Course): một khoá cụ thể trong chương trình, ví dụ \"Starters A1\".\n3. Lớp (ClassEntity): một lớp thực tế mở từ khoá học, có sĩ số và lịch riêng.\n4. Bài học (Lesson): nội dung buổi học trong lớp. Không được tạo Lớp trực tiếp mà bỏ qua Khoá học — Lớp luôn phải thuộc một Khoá học, và Khoá học luôn thuộc một Chương trình.\n\n### Cách kiểm tra nhanh\n\n- Mở Xem cây Chương trình → Khoá học.\n- Đối chiếu bài \"Cây nội dung: Chương trình → Khoá học → Lớp → Bài học\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/programs?tree=program-course-class-lesson`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## The content tree: Program → Course → Class → Lesson\n\nThe content tree has four layers, each serving a different purpose.\n\n### The four layers\n1. Program (AcademicProgram): a broad group, e.g. \"Kids English\".\n2. Course: a specific course inside the program, e.g. \"Starters A1\".\n3. Class (ClassEntity): an actual class opened from a course, with its own capacity and schedule.\n4. Lesson: the session content inside a class. Never create a Class directly while skipping Course — a Class must always belong to a Course, and a Course must always belong to a Program.\n\n### Quick check\n\n- Open Browse the Program → Course tree.\n- Compare \"The content tree: Program → Course → Class → Lesson\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/programs?tree=program-course-class-lesson`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 内容树：项目 → 课程 → 班级 → 课节\n\n内容树共有四层，每层有不同用途。### 四个层级\n1. 项目（AcademicProgram）：大分类，例如“少儿英语”。2. 课程（Course）：项目下的具体课程，例如“Starters A1”。3. 班级（ClassEntity）：从课程开设的实际班级，有自己的名额与课表。4. 课节（Lesson）：班级中每堂课的内容。 不能跳过课程直接建班级——班级必须属于某个课程，课程也必须属于某个项目。\n\n### 运营备注\n\n内容树：项目 → 课程 → 班级 → 课节\n\n### 快速检查\n\n- 打开 查看项目 → 课程结构。\n- 将「内容树：项目 → 课程 → 班级 → 课节」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/programs?tree=program-course-class-lesson`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## โครงสร้างเนื้อหา: โปรแกรม → คอร์ส → ชั้นเรียน → บทเรียน\n\nโครงสร้างเนื้อหามี 4 ระดับ แต่ละระดับมีจุดประสงค์ต่างกัน\n\n### สี่ระดับ\n1. โปรแกรม (AcademicProgram): กลุ่มใหญ่ เช่น \"ภาษาอังกฤษเด็ก\"\n2. คอร์ส (Course): คอร์สเฉพาะภายในโปรแกรม เช่น \"Starters A1\"\n3. ชั้นเรียน (ClassEntity): ชั้นเรียนจริงที่เปิดจากคอร์ส มีจำนวนที่นั่งและตารางของตัวเอง\n4. บทเรียน (Lesson): เนื้อหาของแต่ละคาบในชั้นเรียน ห้ามสร้างชั้นเรียนตรง ๆ โดยข้ามคอร์ส ชั้นเรียนต้องอยู่ภายใต้คอร์สเสมอ และคอร์สต้องอยู่ภายใต้โปรแกรมเสมอ\n\n### ตรวจเร็ว\n\n- เปิด ดูโครงสร้างโปรแกรม → คอร์ส\n- เทียบ \"โครงสร้างเนื้อหา: โปรแกรม → คอร์ส → ชั้นเรียน → บทเรียน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/programs?tree=program-course-class-lesson`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Pohon konten: Program → Kursus → Kelas → Pelajaran\n\nPohon konten memiliki empat lapisan, masing-masing dengan tujuan berbeda.\n\n### Empat lapisan\n1. Program (AcademicProgram): kelompok besar, misalnya \"Bahasa Inggris Anak\".\n2. Kursus (Course): kursus spesifik dalam program, misalnya \"Starters A1\".\n3. Kelas (ClassEntity): kelas nyata yang dibuka dari kursus, dengan kapasitas dan jadwal sendiri.\n4. Pelajaran (Lesson): konten sesi di dalam kelas. Jangan pernah membuat Kelas langsung sambil melewati Kursus — Kelas harus selalu berada di bawah Kursus, dan Kursus harus selalu berada di bawah Program.",
                        "ms": "## Pokok kandungan: Program → Kursus → Kelas → Pelajaran\n\nPokok kandungan mempunyai empat lapisan, setiap satu untuk tujuan berbeza.\n\n### Empat lapisan\n1. Program (AcademicProgram): kumpulan besar, contohnya \"Bahasa Inggeris Kanak-kanak\".\n2. Kursus (Course): kursus khusus dalam program, contohnya \"Starters A1\".\n3. Kelas (ClassEntity): kelas sebenar yang dibuka daripada kursus, dengan kapasiti dan jadual sendiri.\n4. Pelajaran (Lesson): kandungan sesi dalam kelas. Jangan sekali-kali cipta Kelas terus tanpa melalui Kursus — Kelas mesti sentiasa dimiliki oleh satu Kursus, dan Kursus mesti sentiasa dimiliki oleh satu Program."
                    },
                    "practicePath": "/admin/programs?tree=program-course-class-lesson",
                    "practiceLabel": {
                        "vi": "Xem cây Chương trình → Khoá học",
                        "en": "Browse the Program → Course tree",
                        "zh": "查看项目 → 课程结构",
                        "th": "ดูโครงสร้างโปรแกรม → คอร์ส",
                        "id": "Jelajahi pohon Program → Kursus",
                        "ms": "Semak imbas pokok Program → Kursus"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-not-reception",
                    "title": {
                        "vi": "Học vụ không thu tiền, không xác nhận đăng ký",
                        "en": "Academic does not collect payments or confirm registrations",
                        "zh": "学务不收款、不确认报名",
                        "th": "ฝ่ายวิชาการไม่รับเงินและไม่ยืนยันการสมัคร",
                        "id": "Akademik tidak menerima pembayaran atau mengonfirmasi pendaftaran",
                        "ms": "Akademik tidak menerima bayaran atau mengesahkan pendaftaran"
                    },
                    "content": {
                        "vi": "## Học vụ không thu tiền, không xác nhận đăng ký\n\nĐăng ký học viên và xác nhận thanh toán là việc của lễ tân (RECEPTION), không phải học vụ.\n\n### Vì sao tách\n1. Xác nhận đăng ký gắn với hoá đơn và trạng thái thanh toán — cần kiểm tra tiền trước.\n2. Học vụ chỉ chuẩn bị \"sản phẩm học\" (Chương trình, Khoá học, Lớp) để lễ tân bán và ghi danh vào.\n3. Nếu học vụ thấy học viên chưa được xếp lớp dù đã đăng ký, đó là việc cần báo lễ tân xử lý, không tự ghi danh thay. Học vụ vẫn thấy được sĩ số lớp và danh sách học viên đã ghi danh, chỉ không phải người bấm xác nhận đăng ký.\n\n### Cách kiểm tra nhanh\n\n- Mở Xem danh sách đăng ký (chỉ xem).\n- Đối chiếu bài \"Học vụ không thu tiền, không xác nhận đăng ký\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/classes?boundary=not-reception`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Academic does not collect payments or confirm registrations\n\nRegistering students and confirming payments belongs to Reception (RECEPTION), not Academic.\n\n### Why they are separate\n1. Confirming a registration is tied to an invoice and payment status — money must be checked first.\n2. Academic only prepares the \"learning product\" (Program, Course, Class) for Reception to sell and enroll students into.\n3. If Academic notices a paid student not yet placed in a class, that is something to flag to Reception, not to enroll directly. Academic can still see class rosters and enrolled students, just is not the one who clicks confirm on a registration.",
                        "zh": "## 学务不收款、不确认报名\n\n学生报名与付款确认属于前台（RECEPTION）的工作，不是学务。### 为何要分开\n1. 确认报名与发票和付款状态相关——必须先核实付款。2. 学务只负责准备“学习产品”（项目、课程、班级），供前台销售并将学生排入。3. 如果学务发现已付款学生尚未排班，应通知前台处理，而不是自行录入。 学务仍可查看班级名额和已报名学生名单，只是不负责点击确认报名。\n\n### 运营备注\n\n学务不收款、不确认报名\n\n### 快速检查\n\n- 打开 查看报名列表（仅查看）。\n- 将「学务不收款、不确认报名」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/classes?boundary=not-reception`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ฝ่ายวิชาการไม่รับเงินและไม่ยืนยันการสมัคร\n\nการลงทะเบียนนักเรียนและยืนยันการชำระเงินเป็นหน้าที่ของฝ่ายต้อนรับ (RECEPTION) ไม่ใช่ฝ่ายวิชาการ\n\n### เหตุผลที่แยกกัน\n1. การยืนยันการสมัครเกี่ยวข้องกับใบแจ้งหนี้และสถานะการชำระเงิน ต้องตรวจสอบเงินก่อน\n2. ฝ่ายวิชาการเตรียมเพียง \"สินค้าการเรียน\" (โปรแกรม คอร์ส ชั้นเรียน) ให้ฝ่ายต้อนรับขายและลงทะเบียนนักเรียนเข้าไป\n3. หากฝ่ายวิชาการพบว่านักเรียนจ่ายเงินแล้วแต่ยังไม่ได้จัดเข้าชั้นเรียน ต้องแจ้งฝ่ายต้อนรับ ไม่ใช่ลงทะเบียนเอง ฝ่ายวิชาการยังเห็นจำนวนที่นั่งและรายชื่อนักเรียนที่ลงทะเบียนได้ เพียงแต่ไม่ใช่ผู้กดยืนยันการสมัคร\n\n### ตรวจเร็ว\n\n- เปิด ดูรายการสมัคร (ดูอย่างเดียว)\n- เทียบ \"ฝ่ายวิชาการไม่รับเงินและไม่ยืนยันการสมัคร\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/classes?boundary=not-reception`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Akademik tidak menerima pembayaran atau mengonfirmasi pendaftaran\n\nMendaftarkan siswa dan mengonfirmasi pembayaran adalah tugas Resepsionis (RECEPTION), bukan Akademik.\n\n### Mengapa dipisah\n1. Konfirmasi pendaftaran terkait faktur dan status pembayaran — uang harus diperiksa dulu.\n2. Akademik hanya menyiapkan \"produk belajar\" (Program, Kursus, Kelas) agar Resepsionis dapat menjual dan mendaftarkan siswa.\n3. Jika Akademik melihat siswa yang sudah bayar tapi belum ditempatkan di kelas, itu harus dilaporkan ke Resepsionis, bukan didaftarkan sendiri. Akademik tetap dapat melihat daftar kelas dan siswa terdaftar, hanya bukan yang mengklik konfirmasi pendaftaran.",
                        "ms": "## Akademik tidak menerima bayaran atau mengesahkan pendaftaran\n\nMendaftarkan pelajar dan mengesahkan bayaran adalah tugas Penyambut Tetamu (RECEPTION), bukan Akademik.\n\n### Sebab dipisahkan\n1. Pengesahan pendaftaran berkait dengan invois dan status bayaran — wang mesti disemak dahulu.\n2. Akademik hanya menyediakan \"produk pembelajaran\" (Program, Kursus, Kelas) untuk dijual dan didaftarkan pelajar oleh Penyambut Tetamu.\n3. Jika Akademik mendapati pelajar sudah bayar tetapi belum ditempatkan dalam kelas, ini perlu dilaporkan kepada Penyambut Tetamu, bukan didaftarkan sendiri. Akademik masih boleh melihat senarai kelas dan pelajar berdaftar, cuma bukan pihak yang mengesahkan pendaftaran."
                    },
                    "practicePath": "/admin/classes?boundary=not-reception",
                    "practiceLabel": {
                        "vi": "Xem danh sách đăng ký (chỉ xem)",
                        "en": "View registrations (read-only)",
                        "zh": "查看报名列表（仅查看）",
                        "th": "ดูรายการสมัคร (ดูอย่างเดียว)",
                        "id": "Lihat daftar pendaftaran (hanya lihat)",
                        "ms": "Lihat senarai pendaftaran (hanya lihat)"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-not-accountant",
                    "title": {
                        "vi": "Học vụ không xem lương, không quản hoá đơn thuê bao",
                        "en": "Academic does not view payroll or manage subscription invoices",
                        "zh": "学务不查看薪资，不管理订阅发票",
                        "th": "ฝ่ายวิชาการไม่ดูเงินเดือนและไม่จัดการใบแจ้งหนี้แพ็กเกจ",
                        "id": "Akademik tidak melihat penggajian atau mengelola faktur langganan",
                        "ms": "Akademik tidak melihat gaji atau menguruskan invois langganan"
                    },
                    "content": {
                        "vi": "## Học vụ không xem lương, không quản hoá đơn thuê bao\n\nBảng lương và hoá đơn gói thuê bao (subscription) thuộc quyền kế toán (ACCOUNTANT), học vụ không truy cập được các màn hình đó.\n\n### Ranh giới rõ\n1. Học vụ tập trung 100% vào nội dung học và vận hành lớp.\n2. Doanh thu, đối soát, lương nhân sự là phạm vi tài chính — sai vai trò dễ dẫn tới lộ thông tin nhạy cảm.\n3. Nếu cần biết lớp có đủ chi phí vận hành hay không, hỏi ACCOUNTANT hoặc chủ trung tâm, đừng cố tìm cách xem qua báo cáo khác. Ghi nhớ: mỗi StaffRole chỉ thấy đúng phạm vi menu của mình, phân quyền được kiểm ở tầng API (@PreAuthorize) chứ không chỉ ẩn ở giao diện.",
                        "en": "## Academic does not view payroll or manage subscription invoices\n\nPayroll and subscription invoices belong to the Accountant (ACCOUNTANT); Academic cannot access those screens.\n\n### Clear boundary\n1. Academic focuses entirely on learning content and class operations.\n2. Revenue, reconciliation, and staff payroll are financial territory — the wrong role there risks exposing sensitive information.\n3. If you need to know whether a class covers its operating cost, ask the ACCOUNTANT or center owner, don't look for a workaround through other reports. Remember: each StaffRole only sees its own menu scope, enforced at the API layer (@PreAuthorize), not just hidden in the UI.",
                        "zh": "## 学务不查看薪资，不管理订阅发票\n\n薪资和订阅套餐发票属于会计（ACCOUNTANT）的权限，学务无法访问这些界面。### 明确边界\n1. 学务专注于学习内容和班级运营。2. 收入、对账、员工薪资属于财务范畴——角色错配容易泄露敏感信息。3. 如果需要知道某班级是否覆盖运营成本，应询问 ACCOUNTANT 或中心负责人，不要试图通过其他报表绕过查看。 切记：每个 StaffRole 只能看到自己权限范围的菜单，权限在 API 层（@PreAuthorize）强制执行，不仅仅是界面隐藏。\n\n### 运营备注\n\n学务不查看薪资，不管理订阅发票\n\n### 快速检查\n\n- 打开 对比学务菜单与其他角色。\n- 将「学务不查看薪资，不管理订阅发票」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/programs?boundary=not-accountant`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ฝ่ายวิชาการไม่ดูเงินเดือนและไม่จัดการใบแจ้งหนี้แพ็กเกจ\n\nเงินเดือนและใบแจ้งหนี้แพ็กเกจสมาชิกเป็นสิทธิ์ของฝ่ายบัญชี (ACCOUNTANT) ฝ่ายวิชาการเข้าหน้าจอเหล่านั้นไม่ได้\n\n### ขอบเขตที่ชัดเจน\n1. ฝ่ายวิชาการมุ่งเน้นเนื้อหาการเรียนและการดำเนินงานชั้นเรียนเต็มที่\n2. รายได้ การกระทบยอด และเงินเดือนพนักงานเป็นขอบเขตด้านการเงิน หากใช้บทบาทผิดอาจทำให้ข้อมูลอ่อนไหวรั่วไหล\n3. หากต้องการทราบว่าชั้นเรียนคุ้มต้นทุนดำเนินงานหรือไม่ ให้ถาม ACCOUNTANT หรือเจ้าของศูนย์ อย่าพยายามหาทางดูผ่านรายงานอื่น จำไว้ว่าแต่ละ StaffRole เห็นเฉพาะขอบเขตเมนูของตน ถูกบังคับที่ชั้น API (@PreAuthorize) ไม่ใช่แค่ซ่อนในหน้าจอ\n\n### ตรวจเร็ว\n\n- เปิด เปรียบเทียบเมนูฝ่ายวิชาการกับบทบาทอื่น\n- เทียบ \"ฝ่ายวิชาการไม่ดูเงินเดือนและไม่จัดการใบแจ้งหนี้แพ็กเกจ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/programs?boundary=not-accountant`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Akademik tidak melihat penggajian atau mengelola faktur langganan\n\nPenggajian dan faktur langganan adalah milik Akuntan (ACCOUNTANT); Akademik tidak dapat mengakses layar tersebut.\n\n### Batasan yang jelas\n1. Akademik berfokus penuh pada konten belajar dan operasi kelas.\n2. Pendapatan, rekonsiliasi, dan penggajian staf adalah wilayah keuangan — peran yang salah di sana berisiko membocorkan informasi sensitif.\n3. Jika perlu tahu apakah kelas menutupi biaya operasionalnya, tanyakan ke ACCOUNTANT atau pemilik pusat, jangan mencari cara lain untuk melihatnya lewat laporan lain. Ingat: setiap StaffRole hanya melihat cakupan menunya sendiri, ditegakkan di lapisan API (@PreAuthorize), bukan hanya disembunyikan di antarmuka.",
                        "ms": "## Akademik tidak melihat gaji atau menguruskan invois langganan\n\nPenggajian dan invois langganan adalah milik Akauntan (ACCOUNTANT); Akademik tidak boleh mengakses skrin tersebut.\n\n### Sempadan yang jelas\n1. Akademik memberi tumpuan sepenuhnya kepada kandungan pembelajaran dan operasi kelas.\n2. Hasil, padanan akaun, dan gaji kakitangan adalah wilayah kewangan — peranan yang salah di situ berisiko mendedahkan maklumat sensitif.\n3. Jika perlu tahu sama ada kelas menampung kos operasinya, tanya ACCOUNTANT atau pemilik pusat, jangan cuba cari jalan lain untuk melihatnya melalui laporan lain. Ingat: setiap StaffRole hanya melihat skop menunya sendiri, dikuatkuasakan di lapisan API (@PreAuthorize), bukan sekadar disembunyikan pada antara muka."
                    },
                    "practicePath": "/admin/programs?boundary=not-accountant",
                    "practiceLabel": {
                        "vi": "So sánh menu Học vụ với các vai trò khác",
                        "en": "Compare the Academic menu with other roles",
                        "zh": "对比学务菜单与其他角色",
                        "th": "เปรียบเทียบเมนูฝ่ายวิชาการกับบทบาทอื่น",
                        "id": "Bandingkan menu Akademik dengan peran lain",
                        "ms": "Bandingkan menu Akademik dengan peranan lain"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Học vụ (ACADEMIC) chịu trách nhiệm chính về việc gì?",
                            "en": "What is the Academic role primarily responsible for?",
                            "zh": "学务（ACADEMIC）主要负责什么？",
                            "th": "ฝ่ายวิชาการ (ACADEMIC) รับผิดชอบหลักด้านใด",
                            "id": "Apa tanggung jawab utama peran Akademik (ACADEMIC)?",
                            "ms": "Apakah tanggungjawab utama peranan Akademik (ACADEMIC)?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Chương trình, Khoá học, Lớp và Bài học",
                                    "en": "Programs, Courses, Classes, and Lessons",
                                    "zh": "项目、课程、班级与课节",
                                    "th": "โปรแกรม คอร์ส ชั้นเรียน และบทเรียน",
                                    "id": "Program, Kursus, Kelas, dan Pelajaran",
                                    "ms": "Program, Kursus, Kelas dan Pelajaran"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Thu tiền học phí và xác nhận đăng ký",
                                    "en": "Collecting tuition and confirming registrations",
                                    "zh": "收取学费并确认报名",
                                    "th": "เก็บค่าเล่าเรียนและยืนยันการสมัคร",
                                    "id": "Mengumpulkan uang sekolah dan mengonfirmasi pendaftaran",
                                    "ms": "Mengumpul yuran dan mengesahkan pendaftaran"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Chuẩn bị bảng lương nhân viên",
                                    "en": "Preparing staff payroll",
                                    "zh": "准备员工薪资",
                                    "th": "เตรียมเงินเดือนพนักงาน",
                                    "id": "Menyiapkan penggajian staf",
                                    "ms": "Menyediakan penggajian kakitangan"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Đối soát hoá đơn gói thuê bao",
                                    "en": "Reconciling subscription invoices",
                                    "zh": "核对订阅套餐发票",
                                    "th": "กระทบยอดใบแจ้งหนี้แพ็กเกจ",
                                    "id": "Merekonsiliasi faktur langganan",
                                    "ms": "Memadankan invois langganan"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Học vụ quản lý nội dung học; thu tiền là lễ tân, lương và hoá đơn thuê bao là kế toán.",
                            "en": "Academic manages learning content; payment collection is Reception's job, and payroll/subscription invoices belong to Accountant.",
                            "zh": "学务管理学习内容；收款是前台的工作，薪资和订阅发票属于会计。",
                            "th": "ฝ่ายวิชาการดูแลเนื้อหาการเรียน การรับเงินเป็นหน้าที่ฝ่ายต้อนรับ ส่วนเงินเดือนและใบแจ้งหนี้แพ็กเกจเป็นหน้าที่ฝ่ายบัญชี",
                            "id": "Akademik mengelola konten belajar; pengumpulan pembayaran adalah tugas Resepsionis, dan penggajian/faktur langganan adalah milik Akuntan.",
                            "ms": "Akademik menguruskan kandungan pembelajaran; kutipan bayaran adalah tugas Penyambut Tetamu, dan penggajian/invois langganan adalah milik Akauntan."
                        }
                    },
                    {
                        "question": {
                            "vi": "Thứ tự đúng của cây nội dung là gì?",
                            "en": "What is the correct order of the content tree?",
                            "zh": "内容树的正确顺序是什么？",
                            "th": "ลำดับที่ถูกต้องของโครงสร้างเนื้อหาคืออะไร",
                            "id": "Apa urutan pohon konten yang benar?",
                            "ms": "Apakah susunan pokok kandungan yang betul?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Chương trình → Khoá học → Lớp → Bài học",
                                    "en": "Program → Course → Class → Lesson",
                                    "zh": "项目 → 课程 → 班级 → 课节",
                                    "th": "โปรแกรม → คอร์ส → ชั้นเรียน → บทเรียน",
                                    "id": "Program → Kursus → Kelas → Pelajaran",
                                    "ms": "Program → Kursus → Kelas → Pelajaran"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Lớp → Chương trình → Bài học → Khoá học",
                                    "en": "Class → Program → Lesson → Course",
                                    "zh": "班级 → 项目 → 课节 → 课程",
                                    "th": "ชั้นเรียน → โปรแกรม → บทเรียน → คอร์ส",
                                    "id": "Kelas → Program → Pelajaran → Kursus",
                                    "ms": "Kelas → Program → Pelajaran → Kursus"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Bài học → Lớp → Khoá học → Chương trình",
                                    "en": "Lesson → Class → Course → Program",
                                    "zh": "课节 → 班级 → 课程 → 项目",
                                    "th": "บทเรียน → ชั้นเรียน → คอร์ส → โปรแกรม",
                                    "id": "Pelajaran → Kelas → Kursus → Program",
                                    "ms": "Pelajaran → Kelas → Kursus → Program"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Khoá học → Bài học → Chương trình → Lớp",
                                    "en": "Course → Lesson → Program → Class",
                                    "zh": "课程 → 课节 → 项目 → 班级",
                                    "th": "คอร์ส → บทเรียน → โปรแกรม → ชั้นเรียน",
                                    "id": "Kursus → Pelajaran → Program → Kelas",
                                    "ms": "Kursus → Pelajaran → Program → Kelas"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Lớp luôn thuộc một Khoá học, Khoá học luôn thuộc một Chương trình — không được tạo Lớp bỏ qua Khoá học.",
                            "en": "A Class must always belong to a Course, and a Course must always belong to a Program — never create a Class while skipping Course.",
                            "zh": "班级必须属于某个课程，课程必须属于某个项目——不能跳过课程直接建班级。",
                            "th": "ชั้นเรียนต้องอยู่ภายใต้คอร์สเสมอ และคอร์สต้องอยู่ภายใต้โปรแกรมเสมอ ห้ามสร้างชั้นเรียนโดยข้ามคอร์ส",
                            "id": "Kelas harus selalu berada di bawah Kursus, dan Kursus harus selalu berada di bawah Program — jangan pernah membuat Kelas sambil melewati Kursus.",
                            "ms": "Kelas mesti sentiasa dimiliki oleh satu Kursus, dan Kursus mesti sentiasa dimiliki oleh satu Program — jangan sekali-kali cipta Kelas tanpa melalui Kursus."
                        }
                    },
                    {
                        "question": {
                            "vi": "Ai là người xác nhận đăng ký và thu tiền học viên?",
                            "en": "Who confirms registrations and collects student payments?",
                            "zh": "谁负责确认报名并收取学员费用？",
                            "th": "ใครเป็นผู้ยืนยันการสมัครและรับเงินจากนักเรียน",
                            "id": "Siapa yang mengonfirmasi pendaftaran dan menerima pembayaran siswa?",
                            "ms": "Siapakah yang mengesahkan pendaftaran dan menerima bayaran pelajar?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Lễ tân (RECEPTION)",
                                    "en": "Reception (RECEPTION)",
                                    "zh": "前台（RECEPTION）",
                                    "th": "ฝ่ายต้อนรับ (RECEPTION)",
                                    "id": "Resepsionis (RECEPTION)",
                                    "ms": "Penyambut Tetamu (RECEPTION)"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Học vụ (ACADEMIC)",
                                    "en": "Academic (ACADEMIC)",
                                    "zh": "学务（ACADEMIC）",
                                    "th": "ฝ่ายวิชาการ (ACADEMIC)",
                                    "id": "Akademik (ACADEMIC)",
                                    "ms": "Akademik (ACADEMIC)"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Kế toán (ACCOUNTANT)",
                                    "en": "Accountant (ACCOUNTANT)",
                                    "zh": "会计（ACCOUNTANT）",
                                    "th": "ฝ่ายบัญชี (ACCOUNTANT)",
                                    "id": "Akuntan (ACCOUNTANT)",
                                    "ms": "Akauntan (ACCOUNTANT)"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Nhân sự (HR)",
                                    "en": "HR (HR)",
                                    "zh": "人力资源（HR）",
                                    "th": "ฝ่ายบุคคล (HR)",
                                    "id": "SDM (HR)",
                                    "ms": "SDM (HR)"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Xác nhận đăng ký gắn với hoá đơn và thanh toán, thuộc phạm vi lễ tân.",
                            "en": "Confirming registrations ties to invoices and payment, which is Reception's scope.",
                            "zh": "确认报名与发票和付款相关，属于前台的范围。",
                            "th": "การยืนยันการสมัครเกี่ยวข้องกับใบแจ้งหนี้และการชำระเงิน อยู่ในขอบเขตของฝ่ายต้อนรับ",
                            "id": "Konfirmasi pendaftaran terkait faktur dan pembayaran, yang merupakan cakupan Resepsionis.",
                            "ms": "Pengesahan pendaftaran berkait dengan invois dan bayaran, iaitu skop Penyambut Tetamu."
                        }
                    },
                    {
                        "question": {
                            "vi": "Học vụ có được xem bảng lương nhân viên không?",
                            "en": "Can Academic view staff payroll?",
                            "zh": "学务能查看员工薪资吗？",
                            "th": "ฝ่ายวิชาการดูเงินเดือนพนักงานได้หรือไม่",
                            "id": "Bisakah Akademik melihat penggajian staf?",
                            "ms": "Bolehkah Akademik melihat penggajian kakitangan?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Không, đó là phạm vi của kế toán",
                                    "en": "No, that is Accountant's scope",
                                    "zh": "不能，那是会计的职责范围",
                                    "th": "ไม่ได้ นั่นเป็นขอบเขตของฝ่ายบัญชี",
                                    "id": "Tidak, itu cakupan Akuntan",
                                    "ms": "Tidak, itu skop Akauntan"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Có, vì học vụ quản lý nhân sự lớp",
                                    "en": "Yes, because Academic manages class staff",
                                    "zh": "能，因为学务管理班级人员",
                                    "th": "ได้ เพราะฝ่ายวิชาการดูแลบุคลากรของชั้นเรียน",
                                    "id": "Ya, karena Akademik mengelola staf kelas",
                                    "ms": "Ya, kerana Akademik menguruskan kakitangan kelas"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Có, nhưng chỉ xem được của giáo viên",
                                    "en": "Yes, but only for teachers",
                                    "zh": "能，但只能查看教师的薪资",
                                    "th": "ได้ แต่ดูได้เฉพาะของครู",
                                    "id": "Ya, tapi hanya untuk guru",
                                    "ms": "Ya, tetapi hanya untuk guru"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Có, sau khi được CENTER phê duyệt riêng lẻ mỗi lần",
                                    "en": "Yes, after CENTER approves it case by case",
                                    "zh": "能，但每次都需要 CENTER 单独批准",
                                    "th": "ได้ หลังจากได้รับอนุมัติจาก CENTER เป็นรายกรณี",
                                    "id": "Ya, setelah disetujui CENTER kasus per kasus",
                                    "ms": "Ya, selepas diluluskan oleh CENTER kes demi kes"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Bảng lương thuộc quyền kế toán (ACCOUNTANT), bị chặn ở tầng API cho vai trò học vụ.",
                            "en": "Payroll belongs to Accountant (ACCOUNTANT) and is blocked at the API layer for the Academic role.",
                            "zh": "薪资属于会计（ACCOUNTANT）的权限，在 API 层对学务角色进行了拦截。",
                            "th": "เงินเดือนเป็นสิทธิ์ของฝ่ายบัญชี (ACCOUNTANT) และถูกปิดกั้นที่ชั้น API สำหรับบทบาทฝ่ายวิชาการ",
                            "id": "Penggajian adalah milik Akuntan (ACCOUNTANT) dan diblokir di lapisan API untuk peran Akademik.",
                            "ms": "Penggajian adalah milik Akauntan (ACCOUNTANT) dan disekat di lapisan API untuk peranan Akademik."
                        }
                    },
                    {
                        "question": {
                            "vi": "Học vụ dùng chung entity Staff với vai trò khác như thế nào?",
                            "en": "How does Academic share the Staff entity with other roles?",
                            "zh": "学务如何与其他角色共用 Staff 实体？",
                            "th": "ฝ่ายวิชาการใช้ตาราง Staff ร่วมกับบทบาทอื่นอย่างไร",
                            "id": "Bagaimana Akademik berbagi entitas Staff dengan peran lain?",
                            "ms": "Bagaimanakah Akademik berkongsi entiti Staff dengan peranan lain?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Cùng một bảng Staff, phân biệt bằng cột role",
                                    "en": "Same Staff table, distinguished by a role column",
                                    "zh": "同一张 Staff 表，用角色列区分",
                                    "th": "ตาราง Staff เดียวกัน แยกด้วยคอลัมน์ role",
                                    "id": "Tabel Staff yang sama, dibedakan lewat kolom role",
                                    "ms": "Jadual Staff yang sama, dibezakan melalui lajur role"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Mỗi vai trò có bảng riêng như legacy .NET",
                                    "en": "Each role has its own table like the legacy .NET system",
                                    "zh": "每个角色都有独立的表，如同旧版 .NET 系统",
                                    "th": "แต่ละบทบาทมีตารางแยกเหมือนระบบ .NET เดิม",
                                    "id": "Setiap peran punya tabel sendiri seperti sistem .NET lama",
                                    "ms": "Setiap peranan mempunyai jadual sendiri seperti sistem .NET lama"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Học vụ không phải là StaffRole",
                                    "en": "Academic is not a StaffRole",
                                    "zh": "学务不是一个 StaffRole",
                                    "th": "ฝ่ายวิชาการไม่ใช่ StaffRole",
                                    "id": "Akademik bukan StaffRole",
                                    "ms": "Akademik bukan StaffRole"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Học vụ dùng bảng User thay vì Staff",
                                    "en": "Academic uses the User table instead of Staff",
                                    "zh": "学务使用 User 表而非 Staff 表",
                                    "th": "ฝ่ายวิชาการใช้ตาราง User แทน Staff",
                                    "id": "Akademik menggunakan tabel User, bukan Staff",
                                    "ms": "Akademik menggunakan jadual User, bukan Staff"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Java gộp 4 bảng legacy (Staff/Reception/Academic/Sales) thành 1 entity Staff + enum StaffRole để giảm code lặp.",
                            "en": "Java merged 4 legacy tables (Staff/Reception/Academic/Sales) into one Staff entity + StaffRole enum to cut duplicate code.",
                            "zh": "Java 将 4 张旧表（Staff/Reception/Academic/Sales）合并为一个 Staff 实体 + StaffRole 枚举，以减少重复代码。",
                            "th": "Java รวม 4 ตารางเดิม (Staff/Reception/Academic/Sales) เป็นเอนทิตี Staff เดียว + enum StaffRole เพื่อลดโค้ดซ้ำซ้อน",
                            "id": "Java menggabungkan 4 tabel lama (Staff/Reception/Academic/Sales) menjadi satu entitas Staff + enum StaffRole untuk mengurangi kode duplikat.",
                            "ms": "Java menggabungkan 4 jadual lama (Staff/Reception/Academic/Sales) menjadi satu entiti Staff + enum StaffRole untuk mengurangkan kod berulang."
                        }
                    },
                    {
                        "question": {
                            "vi": "Nếu học vụ thấy học viên đã thanh toán nhưng chưa được xếp lớp, nên làm gì?",
                            "en": "If Academic notices a paid student not yet placed in a class, what should they do?",
                            "zh": "若学务发现已付款学生尚未排班，应该怎么做？",
                            "th": "หากฝ่ายวิชาการพบว่านักเรียนจ่ายเงินแล้วแต่ยังไม่ได้จัดชั้นเรียน ควรทำอย่างไร",
                            "id": "Jika Akademik melihat siswa yang sudah bayar tapi belum ditempatkan di kelas, apa yang harus dilakukan?",
                            "ms": "Jika Akademik mendapati pelajar sudah bayar tetapi belum ditempatkan dalam kelas, apakah yang perlu dilakukan?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Báo lễ tân xử lý, không tự ghi danh thay",
                                    "en": "Flag it to Reception, not enroll the student directly",
                                    "zh": "通知前台处理，不自行代为录入",
                                    "th": "แจ้งฝ่ายต้อนรับให้จัดการ ไม่ลงทะเบียนแทนเอง",
                                    "id": "Laporkan ke Resepsionis, jangan mendaftarkan siswa secara langsung",
                                    "ms": "Laporkan kepada Penyambut Tetamu, jangan daftarkan pelajar secara terus"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Tự ghi danh học viên vào lớp ngay lập tức",
                                    "en": "Enroll the student into the class immediately themselves",
                                    "zh": "立即自行将学生排入班级",
                                    "th": "ลงทะเบียนนักเรียนเข้าชั้นเรียนเองทันที",
                                    "id": "Mendaftarkan siswa ke kelas sendiri saat itu juga",
                                    "ms": "Daftarkan pelajar ke kelas sendiri dengan segera"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Bỏ qua vì không thuộc trách nhiệm",
                                    "en": "Ignore it since it is not their responsibility",
                                    "zh": "忽略，因为不属于自己的职责",
                                    "th": "เพิกเฉยเพราะไม่ใช่ความรับผิดชอบ",
                                    "id": "Mengabaikannya karena bukan tanggung jawabnya",
                                    "ms": "Abaikan kerana bukan tanggungjawabnya"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Xoá đăng ký của học viên đó",
                                    "en": "Delete that student's registration",
                                    "zh": "删除该学生的报名记录",
                                    "th": "ลบการสมัครของนักเรียนคนนั้น",
                                    "id": "Menghapus pendaftaran siswa tersebut",
                                    "ms": "Padamkan pendaftaran pelajar tersebut"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Học vụ có thể quan sát nhưng xác nhận/ghi danh vẫn phải qua đúng luồng lễ tân để giữ đúng dấu vết thanh toán.",
                            "en": "Academic can observe, but confirmation/enrollment must still go through Reception's proper flow to preserve the payment trail.",
                            "zh": "学务可以观察，但确认/排班仍须通过前台的正确流程，以保持付款记录的完整性。",
                            "th": "ฝ่ายวิชาการสังเกตได้ แต่การยืนยัน/ลงทะเบียนต้องผ่านขั้นตอนที่ถูกต้องของฝ่ายต้อนรับเพื่อรักษาร่องรอยการชำระเงิน",
                            "id": "Akademik boleh mengamati, tetapi konfirmasi/pendaftaran tetap harus melalui alur Resepsionis yang benar untuk menjaga jejak pembayaran.",
                            "ms": "Akademik boleh memerhati, tetapi pengesahan/pendaftaran mesti tetap melalui aliran Penyambut Tetamu yang betul untuk mengekalkan jejak bayaran."
                        }
                    }
                ]
            }
        },
        {
            "slug": "academic-programs-and-courses",
            "title": {
                "vi": "Dựng Chương trình và Khoá học",
                "en": "Building Programs and Courses",
                "zh": "创建项目与课程",
                "th": "สร้างโปรแกรมและคอร์ส",
                "id": "Membangun Program dan Kursus",
                "ms": "Membina Program dan Kursus"
            },
            "lessons": [
                {
                    "slug": "academic-create-program",
                    "title": {
                        "vi": "Tạo Chương trình mới",
                        "en": "Creating a new Program",
                        "zh": "创建新项目",
                        "th": "สร้างโปรแกรมใหม่",
                        "id": "Membuat Program baru",
                        "ms": "Mencipta Program baharu"
                    },
                    "content": {
                        "vi": "## Tạo Chương trình mới\n\nChương trình (AcademicProgram) là lớp gom nhóm cao nhất trong cây học thuật, ví dụ \"Tiếng Anh thiếu nhi\" hoặc \"Kỹ năng sống\".\n\n### Cách dựng\n1. Đặt tên Chương trình rõ ràng, dễ phân biệt với chương trình khác.\n2. Chọn mô tả ngắn để phụ huynh và giáo viên hiểu mục tiêu.\n3. Chương trình chưa có Khoá học bên trong thì chưa bán được — phải tạo tiếp Khoá học. Một trung tâm nên gom các khoá học liên quan vào cùng một Chương trình thay vì tạo Chương trình rời rạc cho từng khoá, để giữ cây học thuật gọn.\n\n### Cách kiểm tra nhanh\n\n- Mở Tạo một Chương trình mới.\n- Đối chiếu bài \"Tạo Chương trình mới\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/programs?action=create`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Creating a new Program\n\nA Program (AcademicProgram) is the top grouping layer in the academic tree, e.g. \"Kids English\" or \"Life Skills\".\n\n### How to build one\n1. Give the Program a clear name, distinct from other programs.\n2. Add a short description so parents and teachers understand its goal.\n3. A Program with no Courses inside cannot be sold yet — you must create Courses next. A center should group related courses under the same Program rather than creating a separate Program per course, to keep the academic tree tidy.\n\n### Quick check\n\n- Open Create a new Program.\n- Compare \"Creating a new Program\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/programs?action=create`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 创建新项目\n\n项目（AcademicProgram）是学术树中最高的分组层级，例如“少儿英语”或“生活技能”。### 创建方法\n1. 为项目取一个清晰、易与其他项目区分的名称。2. 添加简短描述，方便家长和教师理解目标。3. 项目内没有课程时无法销售——必须继续创建课程。 中心应将相关课程归入同一个项目，而不是为每个课程单独建项目，以保持学术树整洁。\n\n### 运营备注\n\n创建新项目\n\n### 快速检查\n\n- 打开 创建一个新项目。\n- 将「创建新项目」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/programs?action=create`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## สร้างโปรแกรมใหม่\n\nโปรแกรม (AcademicProgram) เป็นชั้นการจัดกลุ่มสูงสุดในโครงสร้างวิชาการ เช่น \"ภาษาอังกฤษเด็ก\" หรือ \"ทักษะชีวิต\"\n\n### วิธีสร้าง\n1. ตั้งชื่อโปรแกรมให้ชัดเจน แยกจากโปรแกรมอื่นได้\n2. ใส่คำอธิบายสั้น ๆ เพื่อให้ผู้ปกครองและครูเข้าใจเป้าหมาย\n3. โปรแกรมที่ยังไม่มีคอร์สข้างในยังขายไม่ได้ ต้องสร้างคอร์สต่อ ศูนย์ควรจัดกลุ่มคอร์สที่เกี่ยวข้องไว้ในโปรแกรมเดียวกัน แทนที่จะสร้างโปรแกรมแยกสำหรับแต่ละคอร์ส เพื่อให้โครงสร้างวิชาการเป็นระเบียบ\n\n### ตรวจเร็ว\n\n- เปิด สร้างโปรแกรมใหม่หนึ่งรายการ\n- เทียบ \"สร้างโปรแกรมใหม่\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/programs?action=create`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Membuat Program baru\n\nProgram (AcademicProgram) adalah lapisan pengelompokan tertinggi dalam pohon akademik, misalnya \"Bahasa Inggris Anak\" atau \"Keterampilan Hidup\".\n\n### Cara membuatnya\n1. Beri nama Program yang jelas, berbeda dari program lain.\n2. Tambahkan deskripsi singkat agar orang tua dan guru memahami tujuannya.\n3. Program tanpa Kursus di dalamnya belum bisa dijual — Anda harus membuat Kursus selanjutnya. Pusat sebaiknya mengelompokkan kursus terkait di bawah Program yang sama, bukan membuat Program terpisah untuk setiap kursus, agar pohon akademik tetap rapi.\n\n### Cek cepat\n\n- Buka Buat satu Program baru.\n- Cocokkan \"Membuat Program baru\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/programs?action=create`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Mencipta Program baharu\n\nProgram (AcademicProgram) ialah lapisan pengelompokan tertinggi dalam pokok akademik, contohnya \"Bahasa Inggeris Kanak-kanak\" atau \"Kemahiran Hidup\".\n\n### Cara membina\n1. Beri nama Program yang jelas, berbeza daripada program lain.\n2. Tambah penerangan ringkas supaya ibu bapa dan guru faham matlamatnya.\n3. Program tanpa Kursus di dalamnya belum boleh dijual — anda perlu cipta Kursus seterusnya. Sebuah pusat sebaiknya mengumpulkan kursus berkaitan di bawah Program yang sama dan bukan mencipta Program berasingan untuk setiap kursus, supaya pokok akademik kekal kemas.\n\n### Semakan cepat\n\n- Buka Cipta satu Program baharu.\n- Padankan \"Mencipta Program baharu\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\nNota operasi: Laluan latihan pelajaran ini ialah `/admin/programs?action=create`; gunakan skrin itu untuk menyemak jejak, bukan fail luar."
                    },
                    "practicePath": "/admin/programs?action=create",
                    "practiceLabel": {
                        "vi": "Tạo một Chương trình mới",
                        "en": "Create a new Program",
                        "zh": "创建一个新项目",
                        "th": "สร้างโปรแกรมใหม่หนึ่งรายการ",
                        "id": "Buat satu Program baru",
                        "ms": "Cipta satu Program baharu"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-program-course-relation",
                    "title": {
                        "vi": "Một Chương trình chứa nhiều Khoá học",
                        "en": "A Program contains many Courses",
                        "zh": "一个项目包含多个课程",
                        "th": "โปรแกรมหนึ่งมีหลายคอร์ส",
                        "id": "Satu Program berisi banyak Kursus",
                        "ms": "Satu Program mengandungi banyak Kursus"
                    },
                    "content": {
                        "vi": "## Một Chương trình chứa nhiều Khoá học\n\nQuan hệ giữa Chương trình và Khoá học là 1-nhiều: một Chương trình có thể chứa nhiều Khoá học, nhưng mỗi Khoá học chỉ thuộc đúng một Chương trình.\n\n### Ứng dụng thực tế\n1. Chương trình \"Tiếng Anh thiếu nhi\" có thể chứa các khoá \"Starters A1\", \"Movers A2\", \"Flyers B1\".\n2. Khi phụ huynh chọn Chương trình trên trang tuyển sinh, hệ thống hiển thị danh sách Khoá học bên trong để chọn tiếp.\n3. Xoá một Khoá học không ảnh hưởng Khoá học khác trong cùng Chương trình, nhưng xoá Chương trình cần xử lý các Khoá học con trước. Đặt tên Khoá học theo trình độ hoặc chủ đề giúp phụ huynh dễ so sánh trong cùng Chương trình.",
                        "en": "## A Program contains many Courses\n\nThe relationship between Program and Course is one-to-many: a Program can contain many Courses, but each Course belongs to exactly one Program.\n\n### Real usage\n1. The \"Kids English\" Program might contain the courses \"Starters A1\", \"Movers A2\", \"Flyers B1\".\n2. When parents pick a Program on the enrollment page, the system shows the list of Courses inside it to choose from next.\n3. Deleting one Course does not affect other Courses in the same Program, but deleting a Program requires handling its child Courses first. Naming Courses by level or topic helps parents compare options within the same Program.",
                        "zh": "## 一个项目包含多个课程\n\n项目与课程的关系是一对多：一个项目可以包含多个课程，但每个课程只属于一个项目。### 实际应用\n1. “少儿英语”项目可能包含“Starters A1”“Movers A2”“Flyers B1”等课程。2. 家长在招生页面选择项目后，系统会显示其中的课程列表供进一步选择。3. 删除某个课程不影响同一项目下的其他课程，但删除项目前需先处理其下的子课程。 按级别或主题给课程命名，有助于家长在同一项目内比较选项。\n\n### 运营备注\n\n一个项目包含多个课程\n\n### 快速检查\n\n- 打开 向项目中添加一个课程。\n- 将「一个项目包含多个课程」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/courses?relation=program`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## โปรแกรมหนึ่งมีหลายคอร์ส\n\nความสัมพันธ์ระหว่างโปรแกรมกับคอร์สเป็นแบบหนึ่งต่อกลุ่ม โปรแกรมหนึ่งมีได้หลายคอร์ส แต่แต่ละคอร์สอยู่ในโปรแกรมเดียวเท่านั้น\n\n### การใช้งานจริง\n1. โปรแกรม \"ภาษาอังกฤษเด็ก\" อาจมีคอร์ส \"Starters A1\" \"Movers A2\" \"Flyers B1\"\n2. เมื่อผู้ปกครองเลือกโปรแกรมในหน้าสมัครเรียน ระบบจะแสดงรายการคอร์สข้างในให้เลือกต่อ\n3. การลบคอร์สหนึ่งไม่กระทบคอร์สอื่นในโปรแกรมเดียวกัน แต่การลบโปรแกรมต้องจัดการคอร์สลูกก่อน การตั้งชื่อคอร์สตามระดับหรือหัวข้อช่วยให้ผู้ปกครองเปรียบเทียบตัวเลือกในโปรแกรมเดียวกันได้ง่ายขึ้น\n\n### ตรวจเร็ว\n\n- เปิด เพิ่มคอร์สในโปรแกรม\n- เทียบ \"โปรแกรมหนึ่งมีหลายคอร์ส\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/courses?relation=program`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Satu Program berisi banyak Kursus\n\nHubungan antara Program dan Kursus bersifat satu-ke-banyak: satu Program dapat berisi banyak Kursus, tetapi setiap Kursus hanya milik satu Program.\n\n### Penggunaan nyata\n1. Program \"Bahasa Inggris Anak\" mungkin berisi kursus \"Starters A1\", \"Movers A2\", \"Flyers B1\".\n2. Saat orang tua memilih Program di halaman pendaftaran, sistem menampilkan daftar Kursus di dalamnya untuk dipilih selanjutnya.\n3. Menghapus satu Kursus tidak memengaruhi Kursus lain dalam Program yang sama, tetapi menghapus Program memerlukan penanganan Kursus turunannya terlebih dahulu. Menamai Kursus berdasarkan level atau topik membantu orang tua membandingkan pilihan dalam Program yang sama.",
                        "ms": "## Satu Program mengandungi banyak Kursus\n\nHubungan antara Program dan Kursus adalah satu-ke-banyak: satu Program boleh mengandungi banyak Kursus, tetapi setiap Kursus hanya milik satu Program.\n\n### Penggunaan sebenar\n1. Program \"Bahasa Inggeris Kanak-kanak\" mungkin mengandungi kursus \"Starters A1\", \"Movers A2\", \"Flyers B1\".\n2. Apabila ibu bapa memilih Program di halaman pendaftaran, sistem memaparkan senarai Kursus di dalamnya untuk dipilih seterusnya.\n3. Memadam satu Kursus tidak menjejaskan Kursus lain dalam Program yang sama, tetapi memadam Program memerlukan Kursus anaknya diuruskan dahulu. Menamakan Kursus mengikut tahap atau topik membantu ibu bapa membandingkan pilihan dalam Program yang sama."
                    },
                    "practicePath": "/admin/courses?relation=program",
                    "practiceLabel": {
                        "vi": "Thêm một Khoá học vào Chương trình",
                        "en": "Add a Course to a Program",
                        "zh": "向项目中添加一个课程",
                        "th": "เพิ่มคอร์สในโปรแกรม",
                        "id": "Tambahkan Kursus ke dalam Program",
                        "ms": "Tambah Kursus ke dalam Program"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-program-quota",
                    "title": {
                        "vi": "Hạn mức Chương trình theo gói cước",
                        "en": "Program limits by subscription plan",
                        "zh": "按订阅套餐限制项目数量",
                        "th": "ขีดจำกัดโปรแกรมตามแพ็กเกจสมาชิก",
                        "id": "Batas Program berdasarkan paket langganan",
                        "ms": "Had Program mengikut pakej langganan"
                    },
                    "content": {
                        "vi": "## Hạn mức Chương trình theo gói cước\n\nSố Chương trình được tạo bị giới hạn theo gói cước qua bảng plan_limits, cột max_programs.\n\n### Cách hoạt động\n1. Gói Trial giới hạn số Chương trình tối đa — tạo thêm sẽ bị chặn khi chạm hạn mức.\n2. Gói Pro/Plus có hạn mức cao hơn hoặc không giới hạn (max_programs = -1 nghĩa là unlimited).\n3. Việc kiểm tra hạn mức chạy ở PlanQuotaValidator khi tạo Chương trình mới, không phải khi tạo Khoá học. WHY: hạn mức trước đây gắn vào Khoá học (Course), sau đổi sang gắn vào Chương trình (Program) để một Chương trình có thể chứa nhiều Khoá học mà không tốn thêm hạn mức.",
                        "en": "## Program limits by subscription plan\n\nThe number of Programs you can create is limited by subscription plan via the plan_limits table, column max_programs.\n\n### How it works\n1. The Trial plan caps the maximum number of Programs — creating more is blocked once the limit is hit.\n2. Pro/Plus plans have a higher or unlimited cap (max_programs = -1 means unlimited).\n3. The limit check runs in PlanQuotaValidator when creating a new Program, not when creating a Course. WHY: the limit used to be tied to Course, then moved to Program so one Program can hold many Courses without consuming extra quota.",
                        "zh": "## 按订阅套餐限制项目数量\n\n可创建的项目数量受订阅套餐限制，通过 plan_limits 表的 max_programs 列控制。### 运作方式\n1. Trial 套餐限制项目数量上限——达到上限后再创建会被拦截。2. Pro/Plus 套餐上限更高或不受限（max_programs = -1 表示无限制）。3. 配额检查在创建新项目时由 PlanQuotaValidator 执行，而不是在创建课程时。 原因：该配额过去挂在课程（Course）上，后来改为挂在项目（Program）上，这样一个项目可以包含多个课程而不额外消耗配额。\n\n### 运营备注\n\n按订阅套餐限制项目数量\n\n### 快速检查\n\n- 打开 查看当前项目配额。\n- 将「按订阅套餐限制项目数量」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/programs?quota=plan`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ขีดจำกัดโปรแกรมตามแพ็กเกจสมาชิก\n\nจำนวนโปรแกรมที่สร้างได้ถูกจำกัดตามแพ็กเกจสมาชิกผ่านตาราง plan_limits คอลัมน์ max_programs\n\n### วิธีการทำงาน\n1. แพ็กเกจ Trial จำกัดจำนวนโปรแกรมสูงสุด เมื่อถึงขีดจำกัดจะสร้างเพิ่มไม่ได้\n2. แพ็กเกจ Pro/Plus มีขีดจำกัดสูงกว่าหรือไม่จำกัด (max_programs = -1 หมายถึงไม่จำกัด)\n3. การตรวจสอบขีดจำกัดทำงานที่ PlanQuotaValidator เมื่อสร้างโปรแกรมใหม่ ไม่ใช่ตอนสร้างคอร์ส เหตุผล: เดิมขีดจำกัดผูกกับคอร์ส (Course) ภายหลังย้ายไปผูกกับโปรแกรม (Program) เพื่อให้โปรแกรมหนึ่งมีคอร์สได้หลายคอร์สโดยไม่กินโควตาเพิ่ม\n\n### ตรวจเร็ว\n\n- เปิด ตรวจสอบขีดจำกัดโปรแกรมปัจจุบัน\n- เทียบ \"ขีดจำกัดโปรแกรมตามแพ็กเกจสมาชิก\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/programs?quota=plan`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Batas Program berdasarkan paket langganan\n\nJumlah Program yang dapat dibuat dibatasi berdasarkan paket langganan lewat tabel plan_limits, kolom max_programs.\n\n### Cara kerjanya\n1. Paket Trial membatasi jumlah maksimum Program — membuat lebih banyak akan diblokir setelah batas tercapai.\n2. Paket Pro/Plus memiliki batas lebih tinggi atau tak terbatas (max_programs = -1 berarti tak terbatas).\n3. Pemeriksaan batas berjalan di PlanQuotaValidator saat membuat Program baru, bukan saat membuat Kursus. MENGAPA: batas ini dulunya melekat pada Kursus, lalu dipindah ke Program agar satu Program dapat menampung banyak Kursus tanpa memakan kuota tambahan.",
                        "ms": "## Had Program mengikut pakej langganan\n\nBilangan Program yang boleh dicipta dihadkan mengikut pakej langganan melalui jadual plan_limits, lajur max_programs.\n\n### Cara ia berfungsi\n1. Pakej Trial mengehadkan bilangan maksimum Program — mencipta lagi akan disekat apabila had dicapai.\n2. Pakej Pro/Plus mempunyai had lebih tinggi atau tidak terhad (max_programs = -1 bermaksud tidak terhad).\n3. Semakan had berjalan di PlanQuotaValidator semasa mencipta Program baharu, bukan semasa mencipta Kursus. SEBAB: had ini dahulunya melekat pada Kursus, kemudian dipindahkan ke Program supaya satu Program boleh mengandungi banyak Kursus tanpa menggunakan kuota tambahan."
                    },
                    "practicePath": "/admin/programs?quota=plan",
                    "practiceLabel": {
                        "vi": "Xem hạn mức Chương trình hiện tại",
                        "en": "Check the current Program limit",
                        "zh": "查看当前项目配额",
                        "th": "ตรวจสอบขีดจำกัดโปรแกรมปัจจุบัน",
                        "id": "Periksa batas Program saat ini",
                        "ms": "Semak had Program semasa"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-course-unlimited",
                    "title": {
                        "vi": "Khoá học không giới hạn số lượng",
                        "en": "Courses have no quantity limit",
                        "zh": "课程数量不受限制",
                        "th": "คอร์สไม่มีขีดจำกัดจำนวน",
                        "id": "Kursus tidak memiliki batas jumlah",
                        "ms": "Kursus tiada had bilangan"
                    },
                    "content": {
                        "vi": "## Khoá học không giới hạn số lượng\n\nKhác với Chương trình, Khoá học (Course) không bị giới hạn theo gói cước — trung tâm ở gói Trial vẫn tạo được bao nhiêu Khoá học tuỳ ý bên trong số Chương trình đã có.\n\n### Vì sao thiết kế vậy\n1. Hạn mức nhằm kiểm soát \"độ rộng\" sản phẩm (bao nhiêu mảng học khác nhau), không phải \"độ sâu\" (bao nhiêu khoá trong một mảng).\n2. Một Chương trình có thể chia nhỏ theo trình độ hoặc học kỳ thành nhiều Khoá học mà không cần nâng gói.\n3. Nếu cần thêm Chương trình mới ngoài hạn mức, phải nâng gói hoặc liên hệ CENTER/COMPLEX. Học vụ nên tận dụng Khoá học để chia trình độ chi tiết thay vì cố nhồi hết nội dung vào một Khoá học dài.",
                        "en": "## Courses have no quantity limit\n\nUnlike Programs, Courses are not limited by subscription plan — even on the Trial plan, a center can create as many Courses as needed inside the Programs it already has.\n\n### Why it is designed this way\n1. The limit controls product \"breadth\" (how many different learning tracks), not \"depth\" (how many courses within one track).\n2. A Program can be split by level or term into many Courses without upgrading the plan.\n3. If more Programs are needed beyond the limit, the plan must be upgraded, or CENTER/COMPLEX must be contacted. Academic should use Courses to split levels in detail rather than cramming everything into one long Course.",
                        "zh": "## 课程数量不受限制\n\n与项目不同，课程（Course）不受订阅套餐限制——即使在 Trial 套餐下，中心也可以在已有项目内创建任意数量的课程。### 为何这样设计\n1. 该配额控制的是产品的“广度”（有多少不同学习方向），而非“深度”（一个方向下有多少课程）。2. 一个项目可以按级别或学期拆分成多个课程，而无需升级套餐。3. 若需要超出配额的更多项目，则必须升级套餐或联系 CENTER/COMPLEX。 学务应善用课程细分级别，而不是把所有内容硬塞进一个冗长的课程里。\n\n### 运营备注\n\n课程数量不受限制\n\n### 快速检查\n\n- 打开 在一个项目中创建多个课程。\n- 将「课程数量不受限制」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/courses?limit=unlimited`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## คอร์สไม่มีขีดจำกัดจำนวน\n\nต่างจากโปรแกรม คอร์ส (Course) ไม่ถูกจำกัดตามแพ็กเกจสมาชิก แม้แต่แพ็กเกจ Trial ศูนย์ก็ยังสร้างคอร์สได้ตามต้องการภายในโปรแกรมที่มีอยู่\n\n### เหตุผลของการออกแบบนี้\n1. ขีดจำกัดควบคุม \"ความกว้าง\" ของสินค้า (มีสายการเรียนกี่แบบ) ไม่ใช่ \"ความลึก\" (แต่ละสายมีกี่คอร์ส)\n2. โปรแกรมหนึ่งสามารถแบ่งตามระดับหรือภาคเรียนเป็นหลายคอร์สได้โดยไม่ต้องอัปเกรดแพ็กเกจ\n3. หากต้องการโปรแกรมเพิ่มเกินขีดจำกัด ต้องอัปเกรดแพ็กเกจหรือติดต่อ CENTER/COMPLEX ฝ่ายวิชาการควรใช้คอร์สแบ่งระดับอย่างละเอียด แทนที่จะยัดทุกอย่างไว้ในคอร์สเดียวที่ยาวเกินไป\n\n### ตรวจเร็ว\n\n- เปิด สร้างหลายคอร์สในโปรแกรมเดียว\n- เทียบ \"คอร์สไม่มีขีดจำกัดจำนวน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/courses?limit=unlimited`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Kursus tidak memiliki batas jumlah\n\nBerbeda dari Program, Kursus tidak dibatasi oleh paket langganan — bahkan pada paket Trial, pusat tetap dapat membuat sebanyak apa pun Kursus di dalam Program yang sudah ada.\n\n### Mengapa dirancang begini\n1. Batas ini mengontrol \"keluasan\" produk (berapa banyak jalur belajar berbeda), bukan \"kedalaman\" (berapa banyak kursus dalam satu jalur).\n2. Satu Program dapat dipecah berdasarkan level atau semester menjadi banyak Kursus tanpa perlu upgrade paket.\n3. Jika perlu Program baru melebihi batas, paket harus di-upgrade atau hubungi CENTER/COMPLEX. Akademik sebaiknya memanfaatkan Kursus untuk memecah level secara rinci, bukan menjejalkan semua konten ke satu Kursus yang panjang.",
                        "ms": "## Kursus tiada had bilangan\n\nBerbeza daripada Program, Kursus tidak dihadkan oleh pakej langganan — walaupun pada pakej Trial, pusat masih boleh mencipta seberapa banyak Kursus yang diperlukan di dalam Program yang sedia ada.\n\n### Sebab ia direka begini\n1. Had ini mengawal \"keluasan\" produk (berapa banyak trek pembelajaran berbeza), bukan \"kedalaman\" (berapa banyak kursus dalam satu trek).\n2. Satu Program boleh dipecahkan mengikut tahap atau semester menjadi banyak Kursus tanpa perlu menaik taraf pakej.\n3. Jika Program tambahan diperlukan melebihi had, pakej mesti dinaik taraf atau hubungi CENTER/COMPLEX. Akademik sebaiknya memanfaatkan Kursus untuk memecahkan tahap secara terperinci, bukan memuatkan semua kandungan ke dalam satu Kursus yang panjang."
                    },
                    "practicePath": "/admin/courses?limit=unlimited",
                    "practiceLabel": {
                        "vi": "Tạo nhiều Khoá học trong một Chương trình",
                        "en": "Create multiple Courses in one Program",
                        "zh": "在一个项目中创建多个课程",
                        "th": "สร้างหลายคอร์สในโปรแกรมเดียว",
                        "id": "Buat beberapa Kursus dalam satu Program",
                        "ms": "Cipta beberapa Kursus dalam satu Program"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Quan hệ giữa Chương trình và Khoá học là gì?",
                            "en": "What is the relationship between Program and Course?",
                            "zh": "项目与课程之间的关系是什么？",
                            "th": "ความสัมพันธ์ระหว่างโปรแกรมกับคอร์สคืออะไร",
                            "id": "Apa hubungan antara Program dan Kursus?",
                            "ms": "Apakah hubungan antara Program dan Kursus?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Một Chương trình có nhiều Khoá học, mỗi Khoá học thuộc một Chương trình",
                                    "en": "One Program has many Courses, each Course belongs to one Program",
                                    "zh": "一个项目有多个课程，每个课程属于一个项目",
                                    "th": "โปรแกรมหนึ่งมีหลายคอร์ส แต่ละคอร์สอยู่ในโปรแกรมเดียว",
                                    "id": "Satu Program memiliki banyak Kursus, setiap Kursus milik satu Program",
                                    "ms": "Satu Program mempunyai banyak Kursus, setiap Kursus milik satu Program"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Một Khoá học có nhiều Chương trình",
                                    "en": "One Course has many Programs",
                                    "zh": "一个课程有多个项目",
                                    "th": "คอร์สหนึ่งมีหลายโปรแกรม",
                                    "id": "Satu Kursus memiliki banyak Program",
                                    "ms": "Satu Kursus mempunyai banyak Program"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Chương trình và Khoá học là cùng một khái niệm",
                                    "en": "Program and Course are the same concept",
                                    "zh": "项目与课程是同一个概念",
                                    "th": "โปรแกรมและคอร์สเป็นแนวคิดเดียวกัน",
                                    "id": "Program dan Kursus adalah konsep yang sama",
                                    "ms": "Program dan Kursus adalah konsep yang sama"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Không có quan hệ nào giữa hai thực thể",
                                    "en": "There is no relationship between the two entities",
                                    "zh": "两者之间没有任何关系",
                                    "th": "ไม่มีความสัมพันธ์ระหว่างสองสิ่งนี้",
                                    "id": "Tidak ada hubungan antara kedua entitas",
                                    "ms": "Tiada hubungan antara kedua-dua entiti"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Chương trình 1-nhiều Khoá học; mỗi Khoá học chỉ thuộc đúng một Chương trình.",
                            "en": "Program is one-to-many with Course; each Course belongs to exactly one Program.",
                            "zh": "项目与课程是一对多关系；每个课程只属于一个项目。",
                            "th": "โปรแกรมมีความสัมพันธ์แบบหนึ่งต่อกลุ่มกับคอร์ส แต่ละคอร์สอยู่ในโปรแกรมเดียวเท่านั้น",
                            "id": "Program bersifat satu-ke-banyak dengan Kursus; setiap Kursus hanya milik satu Program.",
                            "ms": "Program bersifat satu-ke-banyak dengan Kursus; setiap Kursus hanya milik satu Program."
                        }
                    },
                    {
                        "question": {
                            "vi": "Gói Trial giới hạn số lượng gì trong cây học thuật?",
                            "en": "What does the Trial plan limit in the academic tree?",
                            "zh": "Trial 套餐在学术树中限制的是什么？",
                            "th": "แพ็กเกจ Trial จำกัดจำนวนอะไรในโครงสร้างวิชาการ",
                            "id": "Apa yang dibatasi paket Trial dalam pohon akademik?",
                            "ms": "Apakah yang dihadkan oleh pakej Trial dalam pokok akademik?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Số Chương trình (max_programs)",
                                    "en": "Number of Programs (max_programs)",
                                    "zh": "项目数量（max_programs）",
                                    "th": "จำนวนโปรแกรม (max_programs)",
                                    "id": "Jumlah Program (max_programs)",
                                    "ms": "Bilangan Program (max_programs)"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Số Khoá học trong mỗi Chương trình",
                                    "en": "Number of Courses per Program",
                                    "zh": "每个项目的课程数量",
                                    "th": "จำนวนคอร์สในแต่ละโปรแกรม",
                                    "id": "Jumlah Kursus per Program",
                                    "ms": "Bilangan Kursus setiap Program"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Số bài học trong mỗi Lớp",
                                    "en": "Number of lessons per Class",
                                    "zh": "每个班级的课节数量",
                                    "th": "จำนวนบทเรียนในแต่ละชั้นเรียน",
                                    "id": "Jumlah pelajaran per Kelas",
                                    "ms": "Bilangan pelajaran setiap Kelas"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Số giáo viên được phân công",
                                    "en": "Number of assigned teachers",
                                    "zh": "分配的教师数量",
                                    "th": "จำนวนครูที่มอบหมาย",
                                    "id": "Jumlah guru yang ditugaskan",
                                    "ms": "Bilangan guru yang ditugaskan"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Hạn mức áp cho cột max_programs trong plan_limits, không áp cho Khoá học hay Bài học.",
                            "en": "The limit applies to the max_programs column in plan_limits, not to Courses or Lessons.",
                            "zh": "该配额应用于 plan_limits 表的 max_programs 列，不适用于课程或课节。",
                            "th": "ขีดจำกัดใช้กับคอลัมน์ max_programs ใน plan_limits ไม่ใช่กับคอร์สหรือบทเรียน",
                            "id": "Batas berlaku pada kolom max_programs di plan_limits, bukan pada Kursus atau Pelajaran.",
                            "ms": "Had terpakai pada lajur max_programs dalam plan_limits, bukan pada Kursus atau Pelajaran."
                        }
                    },
                    {
                        "question": {
                            "vi": "Khoá học (Course) có bị giới hạn theo gói cước không?",
                            "en": "Are Courses limited by subscription plan?",
                            "zh": "课程（Course）是否受套餐限制？",
                            "th": "คอร์ส (Course) ถูกจำกัดตามแพ็กเกจหรือไม่",
                            "id": "Apakah Kursus dibatasi oleh paket langganan?",
                            "ms": "Adakah Kursus dihadkan oleh pakej langganan?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Không, Khoá học không giới hạn số lượng",
                                    "en": "No, Courses have no quantity limit",
                                    "zh": "不受限，课程数量不受限制",
                                    "th": "ไม่จำกัด คอร์สไม่มีขีดจำกัดจำนวน",
                                    "id": "Tidak, Kursus tidak memiliki batas jumlah",
                                    "ms": "Tidak, Kursus tiada had bilangan"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Có, giống hệt hạn mức Chương trình",
                                    "en": "Yes, identical to the Program limit",
                                    "zh": "受限，与项目配额完全相同",
                                    "th": "จำกัด เหมือนกับขีดจำกัดโปรแกรมทุกประการ",
                                    "id": "Ya, sama persis dengan batas Program",
                                    "ms": "Ya, sama seperti had Program"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Có, nhưng chỉ ở gói Trial",
                                    "en": "Yes, but only on the Trial plan",
                                    "zh": "受限，但仅限 Trial 套餐",
                                    "th": "จำกัด แต่เฉพาะแพ็กเกจ Trial",
                                    "id": "Ya, tapi hanya di paket Trial",
                                    "ms": "Ya, tetapi hanya pada pakej Trial"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Có, tối đa 5 Khoá học mỗi Chương trình",
                                    "en": "Yes, capped at 5 Courses per Program",
                                    "zh": "受限，每个项目最多 5 个课程",
                                    "th": "จำกัด สูงสุด 5 คอร์สต่อโปรแกรม",
                                    "id": "Ya, maksimal 5 Kursus per Program",
                                    "ms": "Ya, maksimum 5 Kursus setiap Program"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Hạn mức chỉ áp cho Chương trình; Khoá học bên trong không giới hạn số lượng.",
                            "en": "The limit only applies to Programs; Courses inside them are unlimited.",
                            "zh": "配额只适用于项目；项目内的课程数量不受限制。",
                            "th": "ขีดจำกัดใช้กับโปรแกรมเท่านั้น คอร์สข้างในไม่มีขีดจำกัดจำนวน",
                            "id": "Batas hanya berlaku pada Program; Kursus di dalamnya tidak terbatas.",
                            "ms": "Had hanya terpakai pada Program; Kursus di dalamnya tidak terhad."
                        }
                    },
                    {
                        "question": {
                            "vi": "Giá trị max_programs = -1 nghĩa là gì?",
                            "en": "What does max_programs = -1 mean?",
                            "zh": "max_programs = -1 表示什么？",
                            "th": "ค่า max_programs = -1 หมายความว่าอย่างไร",
                            "id": "Apa arti max_programs = -1?",
                            "ms": "Apakah maksud max_programs = -1?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Không giới hạn số Chương trình",
                                    "en": "Unlimited number of Programs",
                                    "zh": "项目数量不受限制",
                                    "th": "จำนวนโปรแกรมไม่จำกัด",
                                    "id": "Jumlah Program tidak terbatas",
                                    "ms": "Bilangan Program tidak terhad"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Không được tạo Chương trình nào",
                                    "en": "No Programs can be created at all",
                                    "zh": "完全不能创建任何项目",
                                    "th": "สร้างโปรแกรมไม่ได้เลย",
                                    "id": "Tidak dapat membuat Program sama sekali",
                                    "ms": "Tidak boleh mencipta Program langsung"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Chỉ được tạo đúng 1 Chương trình",
                                    "en": "Only exactly 1 Program can be created",
                                    "zh": "只能创建正好 1 个项目",
                                    "th": "สร้างได้แค่ 1 โปรแกรมเท่านั้น",
                                    "id": "Hanya dapat membuat tepat 1 Program",
                                    "ms": "Hanya boleh mencipta tepat 1 Program"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Lỗi cấu hình, cần sửa lại",
                                    "en": "A configuration error that needs fixing",
                                    "zh": "配置错误，需要修正",
                                    "th": "ข้อผิดพลาดการตั้งค่า ต้องแก้ไข",
                                    "id": "Kesalahan konfigurasi yang perlu diperbaiki",
                                    "ms": "Ralat konfigurasi yang perlu dibetulkan"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "-1 là giá trị sentinel quy ước cho \"không giới hạn\" trong plan_limits, tương tự cách max_students dùng -2 cho metered.",
                            "en": "-1 is the sentinel value meaning \"unlimited\" in plan_limits, similar to how max_students uses -2 for metered billing.",
                            "zh": "-1 是 plan_limits 中约定表示“无限制”的哨兵值，类似 max_students 用 -2 表示按量计费。",
                            "th": "-1 คือค่าที่ตกลงกันไว้เพื่อหมายถึง \"ไม่จำกัด\" ใน plan_limits คล้ายกับ max_students ที่ใช้ -2 สำหรับการคิดตามการใช้งาน",
                            "id": "-1 adalah nilai sentinel yang berarti \"tak terbatas\" di plan_limits, mirip dengan max_students yang menggunakan -2 untuk penagihan terukur.",
                            "ms": "-1 ialah nilai sentinel yang bermaksud \"tidak terhad\" dalam plan_limits, serupa dengan max_students yang menggunakan -2 untuk pengebilan bermeter."
                        }
                    },
                    {
                        "question": {
                            "vi": "Việc kiểm tra hạn mức Chương trình xảy ra ở đâu?",
                            "en": "Where does the Program limit check happen?",
                            "zh": "项目配额检查发生在哪里？",
                            "th": "การตรวจสอบขีดจำกัดโปรแกรมเกิดขึ้นที่ไหน",
                            "id": "Di mana pemeriksaan batas Program terjadi?",
                            "ms": "Di manakah semakan had Program berlaku?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "PlanQuotaValidator khi tạo Chương trình mới",
                                    "en": "PlanQuotaValidator, when creating a new Program",
                                    "zh": "创建新项目时的 PlanQuotaValidator",
                                    "th": "PlanQuotaValidator เมื่อสร้างโปรแกรมใหม่",
                                    "id": "PlanQuotaValidator, saat membuat Program baru",
                                    "ms": "PlanQuotaValidator, semasa mencipta Program baharu"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Chỉ ở giao diện, không kiểm tra ở server",
                                    "en": "Only in the UI, no server-side check",
                                    "zh": "仅在界面上检查，服务器端不检查",
                                    "th": "ตรวจสอบเฉพาะหน้าจอ ไม่ตรวจที่เซิร์ฟเวอร์",
                                    "id": "Hanya di UI, tanpa pemeriksaan di server",
                                    "ms": "Hanya pada UI, tiada semakan di pelayan"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Khi tạo Khoá học",
                                    "en": "When creating a Course",
                                    "zh": "创建课程时",
                                    "th": "เมื่อสร้างคอร์ส",
                                    "id": "Saat membuat Kursus",
                                    "ms": "Semasa mencipta Kursus"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Khi tạo Lớp học",
                                    "en": "When creating a Class",
                                    "zh": "创建班级时",
                                    "th": "เมื่อสร้างชั้นเรียน",
                                    "id": "Saat membuat Kelas",
                                    "ms": "Semasa mencipta Kelas"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "PlanQuotaValidator chạy ở server khi tạo Chương trình mới — kiểm tra chỉ ở FE sẽ dễ bị bypass.",
                            "en": "PlanQuotaValidator runs server-side when creating a new Program — a UI-only check would be easy to bypass.",
                            "zh": "PlanQuotaValidator 在服务器端于创建新项目时运行——仅在前端检查很容易被绕过。",
                            "th": "PlanQuotaValidator ทำงานที่เซิร์ฟเวอร์เมื่อสร้างโปรแกรมใหม่ การตรวจสอบเฉพาะฝั่งหน้าจอจะถูกข้ามได้ง่าย",
                            "id": "PlanQuotaValidator berjalan di sisi server saat membuat Program baru — pemeriksaan hanya di UI mudah dilewati.",
                            "ms": "PlanQuotaValidator berjalan di sisi pelayan semasa mencipta Program baharu — semakan hanya pada UI mudah dipintas."
                        }
                    },
                    {
                        "question": {
                            "vi": "Vì sao thiết kế cho Khoá học không giới hạn nhưng Chương trình lại giới hạn?",
                            "en": "Why are Courses unlimited while Programs are limited?",
                            "zh": "为何课程不受限但项目受限？",
                            "th": "เหตุใดคอร์สไม่มีขีดจำกัดแต่โปรแกรมมีขีดจำกัด",
                            "id": "Mengapa Kursus tidak terbatas sementara Program dibatasi?",
                            "ms": "Mengapakah Kursus tidak terhad tetapi Program dihadkan?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Hạn mức kiểm soát độ rộng sản phẩm, không phải độ sâu bên trong",
                                    "en": "The limit controls product breadth, not depth inside it",
                                    "zh": "该配额控制产品的广度，而非内部深度",
                                    "th": "ขีดจำกัดควบคุมความกว้างของสินค้า ไม่ใช่ความลึกภายใน",
                                    "id": "Batas mengontrol keluasan produk, bukan kedalaman di dalamnya",
                                    "ms": "Had mengawal keluasan produk, bukan kedalaman di dalamnya"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Khoá học không quan trọng bằng Chương trình",
                                    "en": "Courses are less important than Programs",
                                    "zh": "课程不如项目重要",
                                    "th": "คอร์สสำคัญน้อยกว่าโปรแกรม",
                                    "id": "Kursus kurang penting dibanding Program",
                                    "ms": "Kursus kurang penting berbanding Program"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Đó là lỗi hệ thống chưa được sửa",
                                    "en": "It is an unfixed system bug",
                                    "zh": "那是尚未修复的系统缺陷",
                                    "th": "นั่นเป็นข้อบกพร่องของระบบที่ยังไม่ได้แก้ไข",
                                    "id": "Itu adalah bug sistem yang belum diperbaiki",
                                    "ms": "Itu adalah pepijat sistem yang belum dibaiki"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Khoá học được tính riêng theo từng chi nhánh",
                                    "en": "Courses are counted separately per branch",
                                    "zh": "课程按各分校单独计算",
                                    "th": "คอร์สถูกนับแยกตามแต่ละสาขา",
                                    "id": "Kursus dihitung terpisah per cabang",
                                    "ms": "Kursus dikira berasingan mengikut setiap cawangan"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Chương trình đại diện cho \"bao nhiêu mảng học khác nhau\" — đó là điều gói cước muốn giới hạn; số Khoá học bên trong 1 mảng thì tự do.",
                            "en": "Program represents \"how many different learning tracks\" — that is what the plan limits; the number of Courses within one track is free.",
                            "zh": "项目代表“有多少个不同的学习方向”——这是套餐要限制的内容；一个方向内的课程数量是自由的。",
                            "th": "โปรแกรมแสดงถึง \"มีสายการเรียนกี่แบบ\" ซึ่งเป็นสิ่งที่แพ็กเกจต้องการจำกัด ส่วนจำนวนคอร์สภายในสายเดียวนั้นอิสระ",
                            "id": "Program mewakili \"berapa banyak jalur belajar berbeda\" — itulah yang dibatasi paket; jumlah Kursus dalam satu jalur bebas.",
                            "ms": "Program mewakili \"berapa banyak trek pembelajaran berbeza\" — itulah yang dihadkan oleh pakej; bilangan Kursus dalam satu trek adalah bebas."
                        }
                    }
                ]
            }
        },
        {
            "slug": "academic-classes-and-scheduling",
            "title": {
                "vi": "Mở Lớp và xếp lịch",
                "en": "Opening Classes and scheduling",
                "zh": "开班与排课",
                "th": "เปิดชั้นเรียนและจัดตาราง",
                "id": "Membuka Kelas dan penjadwalan",
                "ms": "Membuka Kelas dan penjadualan"
            },
            "lessons": [
                {
                    "slug": "academic-open-class-from-course",
                    "title": {
                        "vi": "Mở Lớp từ Khoá học",
                        "en": "Opening a Class from a Course",
                        "zh": "从课程开班",
                        "th": "เปิดชั้นเรียนจากคอร์ส",
                        "id": "Membuka Kelas dari Kursus",
                        "ms": "Membuka Kelas daripada Kursus"
                    },
                    "content": {
                        "vi": "## Mở Lớp từ Khoá học\n\nLớp (ClassEntity) là đơn vị vận hành thực tế — nơi học viên ngồi học, có sĩ số và lịch cụ thể.\n\n### Các bước mở Lớp\n1. Chọn Khoá học làm nền cho Lớp mới.\n2. Đặt tên Lớp, sĩ số tối đa và ngày khai giảng.\n3. Nhập số buổi học (numberOfSessions) cho trọn khoá.\n4. Xếp lịch học và phân công giáo viên trước khi mở đăng ký. Một Khoá học có thể mở nhiều Lớp song song (ví dụ nhiều ca học khác giờ), mỗi Lớp độc lập về sĩ số và tiến độ.\n\n### Cách kiểm tra nhanh\n\n- Mở Mở một Lớp mới từ Khoá học.\n- Đối chiếu bài \"Mở Lớp từ Khoá học\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/classes?action=create-from-course`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Opening a Class from a Course\n\nA Class (ClassEntity) is the real operating unit — where students actually sit, with its own capacity and schedule.\n\n### Steps to open a Class\n1. Pick the Course the new Class is based on.\n2. Set the Class name, maximum capacity, and start date.\n3. Enter the number of sessions (numberOfSessions) for the whole run.\n4. Set the schedule and assign a teacher before opening registration. One Course can have several Classes running in parallel (e.g. different time slots), each independent in capacity and progress.\n\n### Quick check\n\n- Open Open a new Class from a Course.\n- Compare \"Opening a Class from a Course\" with the data currently visible in MoovPark.\n- If the task is outside the role scope, leave a short note and hand it to the right owner.\n\nOperational note: This lesson's practice path is `/admin/classes?action=create-from-course`; use that screen to check the audit trail, not an outside file.",
                        "zh": "## 从课程开班\n\n班级（ClassEntity）是真正的运营单位——学生实际上课的地方，有自己的名额和课表。### 开班步骤\n1. 选择新班级所依据的课程。2. 设置班级名称、最大人数和开课日期。3. 输入整个课程的课次数（numberOfSessions）。4. 在开放报名前排好课表并分配教师。 一个课程可以同时开设多个班级（例如不同时段），各班级在名额和进度上相互独立。\n\n### 运营备注\n\n从课程开班\n\n### 快速检查\n\n- 打开 从课程开设一个新班级。\n- 将「从课程开班」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/classes?action=create-from-course`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## เปิดชั้นเรียนจากคอร์ส\n\nชั้นเรียน (ClassEntity) คือหน่วยดำเนินงานจริง ที่นักเรียนนั่งเรียน มีจำนวนที่นั่งและตารางเฉพาะ\n\n### ขั้นตอนเปิดชั้นเรียน\n1. เลือกคอร์สที่เป็นฐานของชั้นเรียนใหม่\n2. ตั้งชื่อชั้นเรียน จำนวนที่นั่งสูงสุด และวันเปิดเรียน\n3. กรอกจำนวนคาบเรียน (numberOfSessions) ตลอดคอร์ส\n4. จัดตารางเรียนและมอบหมายครูก่อนเปิดรับสมัคร คอร์สหนึ่งสามารถเปิดหลายชั้นเรียนพร้อมกันได้ (เช่น ต่างรอบเวลา) แต่ละชั้นเรียนแยกอิสระด้านจำนวนที่นั่งและความคืบหน้า\n\n### ตรวจเร็ว\n\n- เปิด เปิดชั้นเรียนใหม่จากคอร์ส\n- เทียบ \"เปิดชั้นเรียนจากคอร์ส\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/classes?action=create-from-course`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Membuka Kelas dari Kursus\n\nKelas (ClassEntity) adalah unit operasi nyata — tempat siswa benar-benar belajar, dengan kapasitas dan jadwal sendiri.\n\n### Langkah membuka Kelas\n1. Pilih Kursus yang menjadi dasar Kelas baru.\n2. Atur nama Kelas, kapasitas maksimum, dan tanggal mulai.\n3. Masukkan jumlah sesi (numberOfSessions) untuk seluruh masa berjalan.\n4. Atur jadwal dan tugaskan guru sebelum membuka pendaftaran. Satu Kursus dapat memiliki beberapa Kelas berjalan paralel (misalnya slot waktu berbeda), masing-masing independen dalam kapasitas dan kemajuan.\n\n### Cek cepat\n\n- Buka Buka Kelas baru dari Kursus.\n- Cocokkan \"Membuka Kelas dari Kursus\" dengan data yang sedang terlihat di MoovPark.\n- Jika pekerjaan di luar scope peran, tinggalkan catatan singkat dan teruskan ke pemilik yang benar.\n\nCatatan operasional: Path latihan pelajaran ini adalah `/admin/classes?action=create-from-course`; gunakan layar itu untuk memeriksa jejak, bukan file luar.",
                        "ms": "## Membuka Kelas daripada Kursus\n\nKelas (ClassEntity) ialah unit operasi sebenar — tempat pelajar benar-benar belajar, dengan kapasiti dan jadual sendiri.\n\n### Langkah membuka Kelas\n1. Pilih Kursus yang menjadi asas Kelas baharu.\n2. Tetapkan nama Kelas, kapasiti maksimum, dan tarikh mula.\n3. Masukkan bilangan sesi (numberOfSessions) untuk keseluruhan tempoh.\n4. Atur jadual dan tugaskan guru sebelum membuka pendaftaran. Satu Kursus boleh mempunyai beberapa Kelas berjalan serentak (contohnya slot masa berbeza), setiap satu bebas dari segi kapasiti dan kemajuan.\n\n### Semakan cepat\n\n- Buka Buka Kelas baharu daripada Kursus.\n- Padankan \"Membuka Kelas daripada Kursus\" dengan data yang sedang kelihatan dalam MoovPark.\n- Jika kerja melebihi skop peranan, tinggalkan nota ringkas dan serahkan kepada pemilik yang betul.\n\nNota operasi: Laluan latihan pelajaran ini ialah `/admin/classes?action=create-from-course`; gunakan skrin itu untuk menyemak jejak, bukan fail luar."
                    },
                    "practicePath": "/admin/classes?action=create-from-course",
                    "practiceLabel": {
                        "vi": "Mở một Lớp mới từ Khoá học",
                        "en": "Open a new Class from a Course",
                        "zh": "从课程开设一个新班级",
                        "th": "เปิดชั้นเรียนใหม่จากคอร์ส",
                        "id": "Buka Kelas baru dari Kursus",
                        "ms": "Buka Kelas baharu daripada Kursus"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-class-schedule",
                    "title": {
                        "vi": "Xếp lịch học và tránh trùng",
                        "en": "Scheduling classes and avoiding overlaps",
                        "zh": "排课与避免冲突",
                        "th": "จัดตารางเรียนและหลีกเลี่ยงการซ้อนทับ",
                        "id": "Menjadwalkan kelas dan menghindari tumpang tindih",
                        "ms": "Menjadualkan kelas dan mengelakkan pertindihan"
                    },
                    "content": {
                        "vi": "## Xếp lịch học và tránh trùng\n\nLịch học của Lớp xác định ngày trong tuần, giờ bắt đầu/kết thúc, và phòng học (nếu có).\n\n### Nguyên tắc xếp lịch\n1. Kiểm tra phòng học không bị hai Lớp dùng trùng khung giờ.\n2. Kiểm tra giáo viên phân công không dạy hai Lớp cùng lúc — hệ thống có cảnh báo trùng lịch giáo viên.\n3. Lịch học nên chừa khoảng đệm giữa các ca để tránh học viên đến trễ dồn ca. Nếu phát hiện trùng lịch sau khi Lớp đã có học viên đăng ký, phải đổi giờ sớm và báo phụ huynh qua lễ tân, không tự ý đổi ngày khai giảng khi Lớp đã public.\n\n### Cách kiểm tra nhanh\n\n- Mở Xếp lịch cho một Lớp.\n- Đối chiếu bài \"Xếp lịch học và tránh trùng\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/schedules?check=conflicts`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Scheduling classes and avoiding overlaps\n\nA Class schedule defines days of the week, start/end times, and room (if applicable).\n\n### Scheduling rules\n1. Check that no two Classes share the same room in the same time slot.\n2. Check that an assigned teacher is not teaching two Classes at once — the system warns about teacher schedule conflicts.\n3. Leave a buffer between time slots so late arrivals don't pile into the next class. If a conflict is found after a Class already has registered students, reschedule promptly and notify parents through Reception — don't change the start date unilaterally once the Class is public.",
                        "zh": "## 排课与避免冲突\n\n班级课表定义了每周上课的日子、开始/结束时间以及教室（如适用）。### 排课原则\n1. 检查同一时段没有两个班级共用同一教室。2. 检查被分配的教师不会同时教两个班级——系统会对教师排课冲突发出警告。3. 各时段之间应留出缓冲，避免迟到学生冲入下一堂课。 若在班级已有学生报名后发现排课冲突，应尽快调整时间并通过前台通知家长，班级公开后不得擅自更改开课日期。\n\n### 运营备注\n\n排课与避免冲突\n\n### 快速检查\n\n- 打开 为一个班级排课。\n- 将「排课与避免冲突」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/schedules?check=conflicts`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## จัดตารางเรียนและหลีกเลี่ยงการซ้อนทับ\n\nตารางเรียนของชั้นเรียนกำหนดวันในสัปดาห์ เวลาเริ่ม/สิ้นสุด และห้องเรียน (ถ้ามี)\n\n### หลักการจัดตาราง\n1. ตรวจสอบว่าไม่มีสองชั้นเรียนใช้ห้องเดียวกันในช่วงเวลาเดียวกัน\n2. ตรวจสอบว่าครูที่มอบหมายไม่สอนสองชั้นเรียนพร้อมกัน ระบบมีการแจ้งเตือนตารางครูซ้อนทับ\n3. ควรเว้นช่วงพักระหว่างรอบเวลาเพื่อไม่ให้นักเรียนที่มาสายชนกับรอบถัดไป หากพบตารางซ้อนทับหลังจากชั้นเรียนมีนักเรียนสมัครแล้ว ต้องรีบเปลี่ยนเวลาและแจ้งผู้ปกครองผ่านฝ่ายต้อนรับ ห้ามเปลี่ยนวันเปิดเรียนเองเมื่อชั้นเรียนเผยแพร่แล้ว\n\n### ตรวจเร็ว\n\n- เปิด จัดตารางเรียนสำหรับชั้นเรียนหนึ่ง\n- เทียบ \"จัดตารางเรียนและหลีกเลี่ยงการซ้อนทับ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/schedules?check=conflicts`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Menjadwalkan kelas dan menghindari tumpang tindih\n\nJadwal Kelas menentukan hari dalam seminggu, waktu mulai/selesai, dan ruangan (jika ada).\n\n### Aturan penjadwalan\n1. Pastikan tidak ada dua Kelas yang berbagi ruangan yang sama pada slot waktu yang sama.\n2. Pastikan guru yang ditugaskan tidak mengajar dua Kelas sekaligus — sistem memperingatkan konflik jadwal guru.\n3. Sisakan jeda antar slot waktu agar siswa yang terlambat tidak menumpuk ke kelas berikutnya. Jika konflik ditemukan setelah Kelas sudah memiliki siswa terdaftar, segera jadwalkan ulang dan beri tahu orang tua lewat Resepsionis — jangan mengubah tanggal mulai sepihak setelah Kelas dipublikasikan.",
                        "ms": "## Menjadualkan kelas dan mengelakkan pertindihan\n\nJadual Kelas menentukan hari dalam seminggu, waktu mula/tamat, dan bilik (jika berkenaan).\n\n### Prinsip penjadualan\n1. Pastikan tiada dua Kelas berkongsi bilik yang sama pada slot masa yang sama.\n2. Pastikan guru yang ditugaskan tidak mengajar dua Kelas serentak — sistem memberi amaran konflik jadual guru.\n3. Sisakan jarak antara slot masa supaya pelajar yang lewat tidak bertindih dengan kelas seterusnya. Jika konflik ditemui selepas Kelas sudah mempunyai pelajar berdaftar, segera jadualkan semula dan maklumkan ibu bapa melalui Penyambut Tetamu — jangan tukar tarikh mula secara sepihak selepas Kelas diumumkan."
                    },
                    "practicePath": "/admin/schedules?check=conflicts",
                    "practiceLabel": {
                        "vi": "Xếp lịch cho một Lớp",
                        "en": "Set the schedule for a Class",
                        "zh": "为一个班级排课",
                        "th": "จัดตารางเรียนสำหรับชั้นเรียนหนึ่ง",
                        "id": "Atur jadwal untuk satu Kelas",
                        "ms": "Atur jadual untuk satu Kelas"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-number-of-sessions-moovpass",
                    "title": {
                        "vi": "numberOfSessions là nguồn cấp MoovPass chính",
                        "en": "numberOfSessions is the main source for granting MoovPass",
                        "zh": "numberOfSessions 是发放 MoovPass 的主要依据",
                        "th": "numberOfSessions คือแหล่งหลักในการออก MoovPass",
                        "id": "numberOfSessions adalah sumber utama pemberian MoovPass",
                        "ms": "numberOfSessions ialah sumber utama pemberian MoovPass"
                    },
                    "content": {
                        "vi": "## numberOfSessions là nguồn cấp MoovPass chính\n\nSố buổi học (numberOfSessions) trên Lớp không chỉ để hiển thị — nó là nguồn cấp MoovPass chính khi lễ tân xác nhận đăng ký.\n\n### Vì sao quan trọng\n1. Khi xác nhận đăng ký (ConfirmInvoiceRequest), hệ thống ưu tiên lấy class.numberOfSessions để tính số lượt quét MoovPass cấp cho học viên.\n2. Nếu numberOfSessions để trống, hệ thống mới rơi về đếm theo lịch (schedule) rồi tới giá trị cấu hình mặc định (10).\n3. Nhập sai số buổi khi mở Lớp sẽ khiến học viên được cấp thừa hoặc thiếu lượt MoovPass — lỗi này rất khó phát hiện sau khi đã xác nhận. Học vụ phải nhập numberOfSessions chính xác NGAY khi mở Lớp, đừng để trống rồi sửa sau khi đã có học viên xác nhận.",
                        "en": "## numberOfSessions is the main source for granting MoovPass\n\nA Class's number of sessions (numberOfSessions) is not just for display — it is the main source used to grant MoovPass when Reception confirms a registration.\n\n### Why it matters\n1. When confirming a registration (ConfirmInvoiceRequest), the system prioritizes class.numberOfSessions to calculate how many MoovPass scans to grant the student.\n2. If numberOfSessions is blank, the system falls back to counting the schedule, then to a default configured value (10).\n3. Entering the wrong session count when opening a Class causes students to receive too many or too few MoovPass scans — very hard to catch after confirmation. Academic must enter numberOfSessions accurately RIGHT WHEN opening a Class, not leave it blank to fix later once students have already confirmed.",
                        "zh": "## numberOfSessions 是发放 MoovPass 的主要依据\n\n班级的课次数（numberOfSessions）不仅用于显示——它是前台确认报名时发放 MoovPass 的主要依据。### 为何重要\n1. 在确认报名（ConfirmInvoiceRequest）时，系统优先使用 class.numberOfSessions 来计算给学生发放的 MoovPass 扫码次数。2. 若 numberOfSessions 为空，系统才会退而按课表（schedule）计数，再退到默认配置值（10）。3. 开班时课次数填错会导致学生获得的 MoovPass 次数过多或过少——这种错误在确认后很难发现。 学务必须在开班时就准确填写 numberOfSessions，不要留空等有学生确认后再修正。\n\n### 运营备注\n\nnumberOfSessions 是发放 MoovPass 的主要依据\n\n### 快速检查\n\n- 打开 检查某班级的课次数。\n- 将「numberOfSessions 是发放 MoovPass 的主要依据」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/classes?field=numberOfSessions`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## numberOfSessions คือแหล่งหลักในการออก MoovPass\n\nจำนวนคาบเรียน (numberOfSessions) ของชั้นเรียนไม่ได้มีไว้แสดงผลอย่างเดียว แต่เป็นแหล่งหลักที่ใช้ออก MoovPass เมื่อฝ่ายต้อนรับยืนยันการสมัคร\n\n### เหตุผลที่สำคัญ\n1. เมื่อยืนยันการสมัคร (ConfirmInvoiceRequest) ระบบจะให้ความสำคัญกับ class.numberOfSessions เพื่อคำนวณจำนวนครั้งสแกน MoovPass ที่จะมอบให้นักเรียน\n2. หาก numberOfSessions ว่างเปล่า ระบบจะย้อนไปนับจากตาราง (schedule) แล้วจึงใช้ค่าเริ่มต้นที่ตั้งไว้ (10)\n3. การกรอกจำนวนคาบผิดตอนเปิดชั้นเรียนจะทำให้นักเรียนได้รับ MoovPass มากหรือน้อยเกินไป ซึ่งตรวจพบได้ยากหลังยืนยันแล้ว ฝ่ายวิชาการต้องกรอก numberOfSessions ให้ถูกต้องทันทีตอนเปิดชั้นเรียน อย่าปล่อยว่างแล้วมาแก้ทีหลังเมื่อมีนักเรียนยืนยันแล้ว",
                        "id": "## numberOfSessions adalah sumber utama pemberian MoovPass\n\nJumlah sesi (numberOfSessions) sebuah Kelas bukan sekadar untuk tampilan — itu adalah sumber utama yang dipakai untuk memberikan MoovPass saat Resepsionis mengonfirmasi pendaftaran.\n\n### Mengapa ini penting\n1. Saat mengonfirmasi pendaftaran (ConfirmInvoiceRequest), sistem memprioritaskan class.numberOfSessions untuk menghitung berapa kali pindaian MoovPass yang diberikan ke siswa.\n2. Jika numberOfSessions kosong, sistem baru beralih menghitung dari jadwal (schedule), lalu ke nilai default yang dikonfigurasi (10).\n3. Salah memasukkan jumlah sesi saat membuka Kelas menyebabkan siswa mendapat kuota MoovPass yang terlalu banyak atau terlalu sedikit — kesalahan ini sangat sulit dideteksi setelah dikonfirmasi. Akademik harus memasukkan numberOfSessions dengan akurat TEPAT saat membuka Kelas, jangan dibiarkan kosong lalu diperbaiki setelah ada siswa yang mengonfirmasi.",
                        "ms": "## numberOfSessions ialah sumber utama pemberian MoovPass\n\nBilangan sesi (numberOfSessions) sesebuah Kelas bukan sekadar untuk paparan — ia adalah sumber utama yang digunakan untuk memberikan MoovPass apabila Penyambut Tetamu mengesahkan pendaftaran.\n\n### Sebab ia penting\n1. Semasa mengesahkan pendaftaran (ConfirmInvoiceRequest), sistem mengutamakan class.numberOfSessions untuk mengira berapa kali imbasan MoovPass yang diberikan kepada pelajar.\n2. Jika numberOfSessions kosong, sistem baharu beralih mengira daripada jadual (schedule), kemudian ke nilai lalai yang dikonfigurasi (10).\n3. Memasukkan bilangan sesi yang salah semasa membuka Kelas menyebabkan pelajar menerima kuota MoovPass yang terlalu banyak atau terlalu sedikit — kesilapan ini sangat sukar dikesan selepas pengesahan. Akademik mesti memasukkan numberOfSessions dengan tepat SEBAIK sahaja membuka Kelas, jangan biarkan kosong dan dibetulkan kemudian selepas pelajar mengesahkan."
                    },
                    "practicePath": "/admin/classes?field=numberOfSessions",
                    "practiceLabel": {
                        "vi": "Kiểm tra số buổi học của một Lớp",
                        "en": "Check a Class's number of sessions",
                        "zh": "检查某班级的课次数",
                        "th": "ตรวจสอบจำนวนคาบเรียนของชั้นเรียน",
                        "id": "Periksa jumlah sesi sebuah Kelas",
                        "ms": "Semak bilangan sesi sesebuah Kelas"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-term-based-class",
                    "title": {
                        "vi": "Học theo kỳ: đóng lớp cũ, mở lớp mới",
                        "en": "Term-based classes: close the old, open a new one",
                        "zh": "按学期上课：关闭旧班，开设新班",
                        "th": "เรียนตามภาคเรียน: ปิดชั้นเรียนเก่า เปิดชั้นเรียนใหม่",
                        "id": "Kelas berbasis semester: tutup kelas lama, buka kelas baru",
                        "ms": "Kelas berasaskan semester: tutup kelas lama, buka kelas baharu"
                    },
                    "content": {
                        "vi": "## Học theo kỳ: đóng lớp cũ, mở lớp mới\n\nHệ thống không có khái niệm \"gia hạn kỳ học\" cho một Lớp — \"học theo kỳ\" được mô phỏng bằng cách đóng Lớp cũ và mở một Lớp mới.\n\n### Vì sao thiết kế vậy\n1. Guard chống đăng ký trùng kiểm tra theo cặp (studentId, classId) — học viên đã đăng ký một Lớp thì không đăng ký lại được chính Lớp đó.\n2. Nếu kỳ mới dùng lại cùng classId, học viên kỳ cũ mặc định bị coi là \"đã đăng ký\" nên không ghi danh lại được — đây là chủ đích, không phải bug.\n3. Vì vậy khi hết kỳ, học vụ tạo Lớp mới (classId mới) cho kỳ tiếp theo, dù nội dung Khoá học và giáo viên có thể giữ nguyên. Học viên muốn học tiếp kỳ sau phải được đăng ký lại vào Lớp mới đó — không tự động chuyển.",
                        "en": "## Term-based classes: close the old, open a new one\n\nThe system has no concept of \"extending a term\" on a Class — \"term-based\" study is simulated by closing the old Class and opening a new one.\n\n### Why it is designed this way\n1. The duplicate-registration guard checks the (studentId, classId) pair — a student who already registered for a Class cannot register for that same Class again.\n2. If a new term reused the same classId, previous-term students would already be marked \"registered\" and could not re-enroll — this is intentional, not a bug.\n3. So when a term ends, Academic creates a new Class (new classId) for the next term, even if the Course content and teacher stay the same. Students who want to continue into the next term must be re-registered into that new Class — there is no automatic carryover.",
                        "zh": "## 按学期上课：关闭旧班，开设新班\n\n系统没有为班级“延长学期”的概念——“按学期上课”是通过关闭旧班级、开设新班级来模拟的。### 为何这样设计\n1. 防重复报名的保护逻辑检查的是（学生ID，班级ID）这一组合——已报名某班级的学生无法再次报名同一班级。2. 如果新学期沿用同一个 classId，旧学期的学生就会被视为“已报名”而无法重新入学——这是刻意设计，不是缺陷。3. 因此学期结束后，学务需要为下一学期创建新班级（新的 classId），即便课程内容和教师保持不变。 想继续下一学期的学生必须重新报名到那个新班级——不会自动转移。\n\n### 运营备注\n\n按学期上课：关闭旧班，开设新班\n\n### 快速检查\n\n- 打开 关闭一个班级并为新学期开设下一个班级。\n- 将「按学期上课：关闭旧班，开设新班」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/classes?mode=term`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## เรียนตามภาคเรียน: ปิดชั้นเรียนเก่า เปิดชั้นเรียนใหม่\n\nระบบไม่มีแนวคิด \"ต่ออายุภาคเรียน\" สำหรับชั้นเรียน การ \"เรียนตามภาคเรียน\" จำลองขึ้นโดยการปิดชั้นเรียนเก่าและเปิดชั้นเรียนใหม่\n\n### เหตุผลของการออกแบบนี้\n1. ระบบป้องกันการสมัครซ้ำตรวจสอบคู่ (studentId, classId) นักเรียนที่สมัครชั้นเรียนแล้วจะสมัครชั้นเรียนเดิมซ้ำไม่ได้\n2. หากภาคเรียนใหม่ใช้ classId เดิม นักเรียนภาคเรียนเก่าจะถูกถือว่า \"สมัครแล้ว\" ทำให้ลงทะเบียนซ้ำไม่ได้ ซึ่งเป็นความตั้งใจ ไม่ใช่บั๊ก\n3. ดังนั้นเมื่อจบภาคเรียน ฝ่ายวิชาการต้องสร้างชั้นเรียนใหม่ (classId ใหม่) สำหรับภาคเรียนถัดไป แม้เนื้อหาคอร์สและครูจะเหมือนเดิม นักเรียนที่ต้องการเรียนต่อภาคเรียนถัดไปต้องถูกลงทะเบียนใหม่เข้าชั้นเรียนใหม่นั้น ไม่มีการย้ายอัตโนมัติ",
                        "id": "## Kelas berbasis semester: tutup kelas lama, buka kelas baru\n\nSistem tidak memiliki konsep \"memperpanjang semester\" pada satu Kelas — belajar \"berbasis semester\" disimulasikan dengan menutup Kelas lama dan membuka Kelas baru.\n\n### Mengapa dirancang begini\n1. Penjaga anti-duplikat mendaftar memeriksa pasangan (studentId, classId) — siswa yang sudah mendaftar suatu Kelas tidak dapat mendaftar lagi ke Kelas yang sama.\n2. Jika semester baru memakai ulang classId yang sama, siswa semester lama sudah dianggap \"terdaftar\" sehingga tidak bisa mendaftar ulang — ini disengaja, bukan bug.\n3. Karena itu saat semester berakhir, Akademik membuat Kelas baru (classId baru) untuk semester berikutnya, meski konten Kursus dan guru tetap sama. Siswa yang ingin lanjut ke semester berikutnya harus didaftarkan ulang ke Kelas baru itu — tidak ada perpindahan otomatis.",
                        "ms": "## Kelas berasaskan semester: tutup kelas lama, buka kelas baharu\n\nSistem tidak mempunyai konsep \"melanjutkan semester\" pada satu Kelas — pembelajaran \"berasaskan semester\" disimulasikan dengan menutup Kelas lama dan membuka Kelas baharu.\n\n### Sebab ia direka begini\n1. Pengawal anti-pendaftaran berganda menyemak pasangan (studentId, classId) — pelajar yang sudah mendaftar suatu Kelas tidak boleh mendaftar semula ke Kelas yang sama.\n2. Jika semester baharu menggunakan semula classId yang sama, pelajar semester lama sudah dianggap \"berdaftar\" sehingga tidak boleh mendaftar semula — ini disengajakan, bukan pepijat.\n3. Oleh itu apabila semester tamat, Akademik mencipta Kelas baharu (classId baharu) untuk semester seterusnya, walaupun kandungan Kursus dan guru kekal sama. Pelajar yang ingin meneruskan ke semester seterusnya mesti didaftarkan semula ke Kelas baharu itu — tiada pemindahan automatik."
                    },
                    "practicePath": "/admin/classes?mode=term",
                    "practiceLabel": {
                        "vi": "Đóng một Lớp và mở Lớp kế tiếp cho kỳ mới",
                        "en": "Close a Class and open the next one for a new term",
                        "zh": "关闭一个班级并为新学期开设下一个班级",
                        "th": "ปิดชั้นเรียนหนึ่งและเปิดชั้นเรียนถัดไปสำหรับภาคเรียนใหม่",
                        "id": "Tutup satu Kelas dan buka Kelas berikutnya untuk semester baru",
                        "ms": "Tutup satu Kelas dan buka Kelas seterusnya untuk semester baharu"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Lớp (ClassEntity) khác Khoá học (Course) ở điểm nào?",
                            "en": "How does a Class (ClassEntity) differ from a Course?",
                            "zh": "班级（ClassEntity）与课程（Course）有何不同？",
                            "th": "ชั้นเรียน (ClassEntity) ต่างจากคอร์ส (Course) อย่างไร",
                            "id": "Apa bedanya Kelas (ClassEntity) dengan Kursus (Course)?",
                            "ms": "Apakah perbezaan Kelas (ClassEntity) dengan Kursus (Course)?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Lớp là đơn vị vận hành thực tế có sĩ số và lịch cụ thể",
                                    "en": "A Class is the real operating unit with its own capacity and schedule",
                                    "zh": "班级是有具体名额和课表的真实运营单位",
                                    "th": "ชั้นเรียนคือหน่วยดำเนินงานจริงที่มีจำนวนที่นั่งและตารางเฉพาะ",
                                    "id": "Kelas adalah unit operasi nyata dengan kapasitas dan jadwal sendiri",
                                    "ms": "Kelas ialah unit operasi sebenar dengan kapasiti dan jadual sendiri"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Không có khác biệt, hai khái niệm là một",
                                    "en": "There is no difference, they are the same concept",
                                    "zh": "没有区别，两者是同一个概念",
                                    "th": "ไม่มีความแตกต่าง เป็นแนวคิดเดียวกัน",
                                    "id": "Tidak ada bedanya, keduanya konsep yang sama",
                                    "ms": "Tiada perbezaan, kedua-duanya konsep yang sama"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Lớp chứa nhiều Khoá học bên trong",
                                    "en": "A Class contains many Courses inside it",
                                    "zh": "班级内部包含多个课程",
                                    "th": "ชั้นเรียนมีหลายคอร์สข้างใน",
                                    "id": "Kelas berisi banyak Kursus di dalamnya",
                                    "ms": "Kelas mengandungi banyak Kursus di dalamnya"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Khoá học có sĩ số, Lớp thì không",
                                    "en": "Courses have capacity, Classes do not",
                                    "zh": "课程有名额限制，班级没有",
                                    "th": "คอร์สมีจำนวนที่นั่ง ชั้นเรียนไม่มี",
                                    "id": "Kursus memiliki kapasitas, Kelas tidak",
                                    "ms": "Kursus mempunyai kapasiti, Kelas tidak"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Khoá học là sản phẩm học trừu tượng; Lớp là nơi học viên thực sự học, có sĩ số và lịch riêng.",
                            "en": "A Course is the abstract learning product; a Class is where students actually study, with its own capacity and schedule.",
                            "zh": "课程是抽象的学习产品；班级是学生实际上课的地方，有自己的名额和课表。",
                            "th": "คอร์สคือสินค้าการเรียนเชิงนามธรรม ส่วนชั้นเรียนคือที่ที่นักเรียนเรียนจริง มีจำนวนที่นั่งและตารางของตัวเอง",
                            "id": "Kursus adalah produk belajar abstrak; Kelas adalah tempat siswa benar-benar belajar, dengan kapasitas dan jadwal sendiri.",
                            "ms": "Kursus ialah produk pembelajaran abstrak; Kelas ialah tempat pelajar benar-benar belajar, dengan kapasiti dan jadual sendiri."
                        }
                    },
                    {
                        "question": {
                            "vi": "numberOfSessions của một Lớp dùng để làm gì là chính?",
                            "en": "What is numberOfSessions on a Class mainly used for?",
                            "zh": "班级的 numberOfSessions 主要用于什么？",
                            "th": "numberOfSessions ของชั้นเรียนใช้เพื่ออะไรเป็นหลัก",
                            "id": "Untuk apa numberOfSessions pada Kelas terutama digunakan?",
                            "ms": "Untuk apakah numberOfSessions pada Kelas terutamanya digunakan?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Nguồn cấp số lượt quét MoovPass khi xác nhận đăng ký",
                                    "en": "The source for how many MoovPass scans to grant on registration confirmation",
                                    "zh": "确认报名时发放 MoovPass 扫码次数的依据",
                                    "th": "แหล่งกำหนดจำนวนครั้งสแกน MoovPass เมื่อยืนยันการสมัคร",
                                    "id": "Sumber untuk jumlah pindaian MoovPass yang diberikan saat konfirmasi pendaftaran",
                                    "ms": "Sumber untuk bilangan imbasan MoovPass yang diberikan semasa pengesahan pendaftaran"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Chỉ để hiển thị thông tin cho phụ huynh, không ảnh hưởng dữ liệu khác",
                                    "en": "Only for display to parents, with no effect on other data",
                                    "zh": "仅用于向家长展示，不影响其他数据",
                                    "th": "ใช้แสดงข้อมูลให้ผู้ปกครองดูเท่านั้น ไม่กระทบข้อมูลอื่น",
                                    "id": "Hanya untuk ditampilkan ke orang tua, tanpa memengaruhi data lain",
                                    "ms": "Hanya untuk dipaparkan kepada ibu bapa, tanpa menjejaskan data lain"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Quyết định số Khoá học trong Chương trình",
                                    "en": "It determines the number of Courses in a Program",
                                    "zh": "决定项目中的课程数量",
                                    "th": "กำหนดจำนวนคอร์สในโปรแกรม",
                                    "id": "Menentukan jumlah Kursus dalam Program",
                                    "ms": "Menentukan bilangan Kursus dalam Program"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Tính lương giáo viên đứng lớp",
                                    "en": "It calculates the teacher's salary",
                                    "zh": "计算授课教师的薪资",
                                    "th": "คำนวณเงินเดือนครูผู้สอน",
                                    "id": "Menghitung gaji guru yang mengajar",
                                    "ms": "Mengira gaji guru yang mengajar"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Hệ thống ưu tiên class.numberOfSessions để tính lượt MoovPass khi lễ tân xác nhận đăng ký.",
                            "en": "The system prioritizes class.numberOfSessions to calculate MoovPass scans when Reception confirms a registration.",
                            "zh": "系统在前台确认报名时优先使用 class.numberOfSessions 来计算 MoovPass 次数。",
                            "th": "ระบบให้ความสำคัญกับ class.numberOfSessions เพื่อคำนวณจำนวนครั้ง MoovPass เมื่อฝ่ายต้อนรับยืนยันการสมัคร",
                            "id": "Sistem memprioritaskan class.numberOfSessions untuk menghitung pindaian MoovPass saat Resepsionis mengonfirmasi pendaftaran.",
                            "ms": "Sistem mengutamakan class.numberOfSessions untuk mengira imbasan MoovPass semasa Penyambut Tetamu mengesahkan pendaftaran."
                        }
                    },
                    {
                        "question": {
                            "vi": "Nếu numberOfSessions để trống, hệ thống làm gì?",
                            "en": "If numberOfSessions is left blank, what does the system do?",
                            "zh": "若 numberOfSessions 留空，系统会怎样处理？",
                            "th": "หาก numberOfSessions ว่างเปล่า ระบบจะทำอย่างไร",
                            "id": "Jika numberOfSessions dikosongkan, apa yang dilakukan sistem?",
                            "ms": "Jika numberOfSessions dibiarkan kosong, apakah yang dilakukan sistem?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Rơi về đếm theo lịch, rồi tới giá trị mặc định cấu hình",
                                    "en": "It falls back to counting the schedule, then to a configured default value",
                                    "zh": "退而按课表计数，再退到配置的默认值",
                                    "th": "ย้อนไปนับจากตาราง แล้วจึงใช้ค่าเริ่มต้นที่ตั้งไว้",
                                    "id": "Beralih menghitung dari jadwal, lalu ke nilai default yang dikonfigurasi",
                                    "ms": "Beralih mengira daripada jadual, kemudian ke nilai lalai yang dikonfigurasi"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Chặn không cho xác nhận đăng ký",
                                    "en": "It blocks registration confirmation entirely",
                                    "zh": "完全阻止确认报名",
                                    "th": "ปิดกั้นไม่ให้ยืนยันการสมัครโดยสิ้นเชิง",
                                    "id": "Memblokir konfirmasi pendaftaran sepenuhnya",
                                    "ms": "Menyekat pengesahan pendaftaran sepenuhnya"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Cấp MoovPass với số lượt = 0",
                                    "en": "It grants MoovPass with a count of 0",
                                    "zh": "以 0 次发放 MoovPass",
                                    "th": "ออก MoovPass ด้วยจำนวนครั้ง = 0",
                                    "id": "Memberikan MoovPass dengan jumlah 0",
                                    "ms": "Memberikan MoovPass dengan bilangan 0"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Tự động xoá Lớp đó",
                                    "en": "It automatically deletes that Class",
                                    "zh": "自动删除该班级",
                                    "th": "ลบชั้นเรียนนั้นโดยอัตโนมัติ",
                                    "id": "Secara otomatis menghapus Kelas itu",
                                    "ms": "Secara automatik memadamkan Kelas itu"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Thứ tự fallback là numberOfSessions → đếm schedule → giá trị cấu hình mặc định (10).",
                            "en": "The fallback order is numberOfSessions → count schedule → configured default value (10).",
                            "zh": "回退顺序是 numberOfSessions → 按课表计数 → 配置的默认值（10）。",
                            "th": "ลำดับสำรองคือ numberOfSessions → นับจากตาราง → ค่าเริ่มต้นที่ตั้งไว้ (10)",
                            "id": "Urutan fallback adalah numberOfSessions → hitung jadwal → nilai default yang dikonfigurasi (10).",
                            "ms": "Susunan fallback ialah numberOfSessions → kira jadual → nilai lalai yang dikonfigurasi (10)."
                        }
                    },
                    {
                        "question": {
                            "vi": "Guard chống đăng ký trùng kiểm tra dựa trên cặp giá trị nào?",
                            "en": "What pair of values does the duplicate-registration guard check?",
                            "zh": "防重复报名保护逻辑基于哪对数值检查？",
                            "th": "ระบบป้องกันการสมัครซ้ำตรวจสอบด้วยคู่ค่าใด",
                            "id": "Pasangan nilai apa yang diperiksa oleh penjaga anti-duplikat pendaftaran?",
                            "ms": "Pasangan nilai manakah yang disemak oleh pengawal anti-pendaftaran berganda?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "(studentId, classId)",
                                    "en": "(studentId, classId)",
                                    "zh": "(studentId, classId)",
                                    "th": "(studentId, classId)",
                                    "id": "(studentId, classId)",
                                    "ms": "(studentId, classId)"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "(studentId, courseSlug)",
                                    "en": "(studentId, courseSlug)",
                                    "zh": "(studentId, courseSlug)",
                                    "th": "(studentId, courseSlug)",
                                    "id": "(studentId, courseSlug)",
                                    "ms": "(studentId, courseSlug)"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "(parentId, classId)",
                                    "en": "(parentId, classId)",
                                    "zh": "(parentId, classId)",
                                    "th": "(parentId, classId)",
                                    "id": "(parentId, classId)",
                                    "ms": "(parentId, classId)"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "(teacherId, classId)",
                                    "en": "(teacherId, classId)",
                                    "zh": "(teacherId, classId)",
                                    "th": "(teacherId, classId)",
                                    "id": "(teacherId, classId)",
                                    "ms": "(teacherId, classId)"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "registrationRepository.existsByStudentIdAndClassId kiểm tra đúng cặp (studentId, classId) để chặn đăng ký trùng.",
                            "en": "registrationRepository.existsByStudentIdAndClassId checks exactly the (studentId, classId) pair to block duplicate registration.",
                            "zh": "registrationRepository.existsByStudentIdAndClassId 正是检查 (studentId, classId) 这一对，以阻止重复报名。",
                            "th": "registrationRepository.existsByStudentIdAndClassId ตรวจสอบคู่ (studentId, classId) เพื่อป้องกันการสมัครซ้ำ",
                            "id": "registrationRepository.existsByStudentIdAndClassId memeriksa tepat pasangan (studentId, classId) untuk memblokir pendaftaran duplikat.",
                            "ms": "registrationRepository.existsByStudentIdAndClassId menyemak tepat pasangan (studentId, classId) untuk menyekat pendaftaran berganda."
                        }
                    },
                    {
                        "question": {
                            "vi": "Vì sao \"học theo kỳ\" phải mở Lớp mới thay vì gia hạn Lớp cũ?",
                            "en": "Why must \"term-based\" study open a new Class instead of extending the old one?",
                            "zh": "为何“按学期上课”必须开新班而不是延长旧班？",
                            "th": "เหตุใด \"เรียนตามภาคเรียน\" ต้องเปิดชั้นเรียนใหม่แทนการต่ออายุชั้นเรียนเดิม",
                            "id": "Mengapa belajar \"berbasis semester\" harus membuka Kelas baru, bukan memperpanjang Kelas lama?",
                            "ms": "Mengapakah pembelajaran \"berasaskan semester\" mesti membuka Kelas baharu berbanding melanjutkan Kelas lama?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Vì guard chặn đăng ký trùng theo classId cũ sẽ khiến học viên kỳ cũ không đăng ký lại được",
                                    "en": "Because the duplicate-registration guard on the old classId would prevent previous-term students from re-registering",
                                    "zh": "因为对旧 classId 的防重复报名保护会导致旧学期学生无法重新报名",
                                    "th": "เพราะระบบป้องกันการสมัครซ้ำด้วย classId เดิมจะทำให้นักเรียนภาคเรียนเก่าลงทะเบียนซ้ำไม่ได้",
                                    "id": "Karena penjaga anti-duplikat pada classId lama akan mencegah siswa semester lama mendaftar ulang",
                                    "ms": "Kerana pengawal anti-pendaftaran berganda pada classId lama akan menghalang pelajar semester lama mendaftar semula"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Vì hệ thống không cho phép sửa lịch của Lớp đã tồn tại",
                                    "en": "Because the system does not allow editing the schedule of an existing Class",
                                    "zh": "因为系统不允许修改已有班级的课表",
                                    "th": "เพราะระบบไม่อนุญาตให้แก้ไขตารางของชั้นเรียนที่มีอยู่แล้ว",
                                    "id": "Karena sistem tidak mengizinkan pengeditan jadwal Kelas yang sudah ada",
                                    "ms": "Kerana sistem tidak membenarkan pengeditan jadual Kelas yang sedia ada"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Vì mỗi Lớp chỉ tồn tại đúng 1 kỳ theo cấu hình cứng",
                                    "en": "Because each Class only exists for exactly 1 term by hardcoded config",
                                    "zh": "因为每个班级按硬编码配置只存在一个学期",
                                    "th": "เพราะแต่ละชั้นเรียนมีอยู่ได้แค่ 1 ภาคเรียนตามการตั้งค่าที่ล็อกไว้",
                                    "id": "Karena setiap Kelas hanya ada untuk 1 semester berdasarkan konfigurasi yang di-hardcode",
                                    "ms": "Kerana setiap Kelas hanya wujud untuk 1 semester mengikut konfigurasi yang dikodkan keras"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Vì Khoá học cần đổi tên mỗi kỳ",
                                    "en": "Because the Course needs to be renamed every term",
                                    "zh": "因为课程每学期都需要改名",
                                    "th": "เพราะคอร์สต้องเปลี่ยนชื่อทุกภาคเรียน",
                                    "id": "Karena Kursus perlu diganti nama setiap semester",
                                    "ms": "Kerana Kursus perlu ditukar nama setiap semester"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Đây là guard cố ý: existsByStudentIdAndClassId khiến classId cũ bị coi là \"đã đăng ký\" mãi mãi cho học viên đó, nên kỳ mới cần classId mới.",
                            "en": "This is an intentional guard: existsByStudentIdAndClassId permanently marks the old classId as \"already registered\" for that student, so a new term needs a new classId.",
                            "zh": "这是刻意设计的保护逻辑：existsByStudentIdAndClassId 会让该学生对旧 classId 永远被视为“已报名”，因此新学期需要新的 classId。",
                            "th": "นี่คือการป้องกันที่ตั้งใจ: existsByStudentIdAndClassId ทำให้ classId เดิมถูกมองว่า \"สมัครแล้ว\" ตลอดไปสำหรับนักเรียนคนนั้น ภาคเรียนใหม่จึงต้องใช้ classId ใหม่",
                            "id": "Ini adalah penjaga yang disengaja: existsByStudentIdAndClassId membuat classId lama secara permanen ditandai \"sudah terdaftar\" untuk siswa itu, jadi semester baru butuh classId baru.",
                            "ms": "Ini adalah pengawal yang disengajakan: existsByStudentIdAndClassId menandakan classId lama secara kekal sebagai \"sudah berdaftar\" untuk pelajar itu, jadi semester baharu memerlukan classId baharu."
                        }
                    },
                    {
                        "question": {
                            "vi": "Khi hết kỳ và mở Lớp mới, học viên kỳ cũ muốn học tiếp cần làm gì?",
                            "en": "When a term ends and a new Class opens, what must a continuing student do?",
                            "zh": "学期结束开新班后，续读学生需要做什么？",
                            "th": "เมื่อจบภาคเรียนและเปิดชั้นเรียนใหม่ นักเรียนที่ต้องการเรียนต่อต้องทำอย่างไร",
                            "id": "Saat semester berakhir dan Kelas baru dibuka, apa yang harus dilakukan siswa yang ingin lanjut?",
                            "ms": "Apabila semester tamat dan Kelas baharu dibuka, apakah yang perlu dilakukan pelajar yang ingin meneruskan?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Được đăng ký lại (ghi danh mới) vào Lớp mới, không tự động chuyển",
                                    "en": "Be re-registered (newly enrolled) into the new Class — there is no automatic carryover",
                                    "zh": "需要重新报名（新登记）到新班级，不会自动转移",
                                    "th": "ต้องลงทะเบียนใหม่ (สมัครใหม่) เข้าชั้นเรียนใหม่ ไม่มีการย้ายอัตโนมัติ",
                                    "id": "Didaftarkan ulang (pendaftaran baru) ke Kelas baru, tidak ada perpindahan otomatis",
                                    "ms": "Perlu didaftarkan semula (pendaftaran baharu) ke Kelas baharu, tiada pemindahan automatik"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Hệ thống tự động chuyển học viên sang Lớp mới",
                                    "en": "The system automatically moves the student to the new Class",
                                    "zh": "系统会自动将学生转入新班级",
                                    "th": "ระบบจะย้ายนักเรียนไปชั้นเรียนใหม่โดยอัตโนมัติ",
                                    "id": "Sistem otomatis memindahkan siswa ke Kelas baru",
                                    "ms": "Sistem secara automatik memindahkan pelajar ke Kelas baharu"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Không cần làm gì, MoovPass tự gia hạn",
                                    "en": "Nothing is needed, MoovPass renews itself",
                                    "zh": "什么都不用做，MoovPass 会自动续期",
                                    "th": "ไม่ต้องทำอะไร MoovPass ต่ออายุเอง",
                                    "id": "Tidak perlu apa-apa, MoovPass memperpanjang sendiri",
                                    "ms": "Tidak perlu buat apa-apa, MoovPass memanjangkan sendiri"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Lớp cũ tự động đổi tên thành Lớp mới cho kỳ tiếp theo",
                                    "en": "The old Class automatically renames itself into the new Class for the next term",
                                    "zh": "旧班级会自动改名成下一学期的新班级",
                                    "th": "ชั้นเรียนเดิมเปลี่ยนชื่อเป็นชั้นเรียนใหม่สำหรับภาคเรียนถัดไปโดยอัตโนมัติ",
                                    "id": "Kelas lama otomatis berganti nama menjadi Kelas baru untuk semester berikutnya",
                                    "ms": "Kelas lama secara automatik menukar nama menjadi Kelas baharu untuk semester seterusnya"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Vì classId đổi, học viên phải được ghi danh lại thủ công (qua lễ tân) vào Lớp mới của kỳ tiếp theo.",
                            "en": "Because the classId changes, the student must be manually re-enrolled (via Reception) into the new Class for the next term.",
                            "zh": "由于 classId 改变，学生必须（通过前台）手动重新登记到下一学期的新班级。",
                            "th": "เนื่องจาก classId เปลี่ยน นักเรียนต้องถูกลงทะเบียนใหม่ด้วยตนเอง (ผ่านฝ่ายต้อนรับ) เข้าชั้นเรียนใหม่ของภาคเรียนถัดไป",
                            "id": "Karena classId berubah, siswa harus didaftarkan ulang secara manual (lewat Resepsionis) ke Kelas baru untuk semester berikutnya.",
                            "ms": "Kerana classId berubah, pelajar mesti didaftarkan semula secara manual (melalui Penyambut Tetamu) ke Kelas baharu untuk semester seterusnya."
                        }
                    }
                ]
            }
        },
        {
            "slug": "academic-teacher-assignment",
            "title": {
                "vi": "Phân công giáo viên",
                "en": "Teacher assignment",
                "zh": "教师排课",
                "th": "การมอบหมายครู",
                "id": "Penugasan guru",
                "ms": "Penugasan guru"
            },
            "lessons": [
                {
                    "slug": "academic-teacher-pool",
                    "title": {
                        "vi": "Giáo viên thuộc pool toàn chuỗi, không theo chi nhánh",
                        "en": "Teachers belong to the chain-wide pool, not per branch",
                        "zh": "教师属于全连锁师资池，不按分校划分",
                        "th": "ครูอยู่ในพูลทั้งเครือ ไม่แยกตามสาขา",
                        "id": "Guru berada di pool seluruh rantai, bukan per cabang",
                        "ms": "Guru berada dalam kumpulan seluruh rantaian, bukan mengikut cawangan"
                    },
                    "content": {
                        "vi": "## Giáo viên thuộc pool toàn chuỗi, không theo chi nhánh\n\nGiáo viên trong MoovPark thuộc về cả chuỗi (root Complex/Center), không tạo hồ sơ riêng theo từng chi nhánh.\n\n### Ý nghĩa thực tế\n1. Một giáo viên có thể được phân công dạy Lớp ở nhiều chi nhánh khác nhau trong cùng chuỗi, không cần tạo tài khoản mới mỗi chi nhánh.\n2. Khi tìm giáo viên để gán vào Lớp, học vụ thấy toàn bộ giáo viên của chuỗi, không chỉ riêng chi nhánh mình đang thao tác.\n3. Tương tự, học viên (Student) cũng thuộc chuỗi, không tạo hồ sơ riêng theo chi nhánh. WHY: tránh trùng lặp dữ liệu và cho phép giáo viên/học viên di chuyển linh hoạt giữa các chi nhánh trong cùng chuỗi mà không phải nhập lại hồ sơ.",
                        "en": "## Teachers belong to the chain-wide pool, not per branch\n\nTeachers in MoovPark belong to the whole chain (root Complex/Center), not created as separate profiles per branch.\n\n### What this means in practice\n1. A teacher can be assigned to Classes across multiple branches within the same chain, without needing a new account per branch.\n2. When searching for a teacher to assign to a Class, Academic sees the entire chain's teachers, not just the branch currently being worked in.\n3. Similarly, students belong to the chain too, not created as separate profiles per branch. WHY: this avoids data duplication and lets teachers/students move flexibly between branches in the same chain without re-entering profiles.",
                        "zh": "## 教师属于全连锁师资池，不按分校划分\n\n在 MoovPark 中，教师归属于整个连锁（根 Complex/Center），并不会按分校单独建立档案。### 实际含义\n1. 一名教师可以被分配到同一连锁内多个分校的班级，无需为每个分校新建账号。2. 学务在为班级寻找教师时，看到的是整个连锁的教师，而不仅是当前操作的分校。3. 同理，学员（Student）也属于连锁，不按分校单独建档。 原因：避免数据重复，并让教师/学员能在同一连锁的各分校之间灵活流动，而无需重新录入资料。\n\n### 运营备注\n\n教师属于全连锁师资池，不按分校划分\n\n### 快速检查\n\n- 打开 查看全连锁教师名单。\n- 将「教师属于全连锁师资池，不按分校划分」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/teachers?scope=root-pool`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ครูอยู่ในพูลทั้งเครือ ไม่แยกตามสาขา\n\nครูใน MoovPark เป็นของทั้งเครือ (Complex/Center ราก) ไม่ได้สร้างโปรไฟล์แยกตามแต่ละสาขา\n\n### ความหมายในทางปฏิบัติ\n1. ครูคนหนึ่งสามารถถูกมอบหมายให้สอนชั้นเรียนในหลายสาขาภายในเครือเดียวกันได้ โดยไม่ต้องสร้างบัญชีใหม่ในแต่ละสาขา\n2. เมื่อค้นหาครูเพื่อมอบหมายเข้าชั้นเรียน ฝ่ายวิชาการจะเห็นครูทั้งหมดของเครือ ไม่ใช่แค่สาขาที่กำลังทำงานอยู่\n3. เช่นเดียวกัน นักเรียน (Student) ก็เป็นของทั้งเครือ ไม่สร้างโปรไฟล์แยกตามสาขา เหตุผล: เพื่อหลีกเลี่ยงข้อมูลซ้ำซ้อน และให้ครู/นักเรียนเคลื่อนย้ายระหว่างสาขาในเครือเดียวกันได้อย่างยืดหยุ่นโดยไม่ต้องกรอกโปรไฟล์ใหม่\n\n### ตรวจเร็ว\n\n- เปิด ดูรายชื่อครูทั้งเครือ\n- เทียบ \"ครูอยู่ในพูลทั้งเครือ ไม่แยกตามสาขา\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/teachers?scope=root-pool`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Guru berada di pool seluruh rantai, bukan per cabang\n\nGuru di MoovPark adalah milik seluruh rantai (Complex/Center akar), tidak dibuat sebagai profil terpisah per cabang.\n\n### Artinya dalam praktik\n1. Seorang guru dapat ditugaskan ke Kelas di berbagai cabang dalam rantai yang sama, tanpa perlu akun baru di setiap cabang.\n2. Saat mencari guru untuk ditugaskan ke Kelas, Akademik melihat seluruh guru rantai, bukan hanya cabang yang sedang dikerjakan.\n3. Demikian pula, siswa (Student) juga milik rantai, tidak dibuat profil terpisah per cabang. MENGAPA: ini menghindari duplikasi data dan memungkinkan guru/siswa berpindah secara fleksibel antar cabang dalam rantai yang sama tanpa perlu memasukkan ulang profil.",
                        "ms": "## Guru berada dalam kumpulan seluruh rantaian, bukan mengikut cawangan\n\nGuru dalam MoovPark adalah milik seluruh rantaian (Complex/Center akar), tidak dicipta sebagai profil berasingan mengikut cawangan.\n\n### Maksudnya dalam praktik\n1. Seorang guru boleh ditugaskan ke Kelas merentasi pelbagai cawangan dalam rantaian yang sama, tanpa memerlukan akaun baharu bagi setiap cawangan.\n2. Apabila mencari guru untuk ditugaskan ke Kelas, Akademik melihat semua guru rantaian, bukan hanya cawangan yang sedang dikendalikan.\n3. Begitu juga, pelajar (Student) juga milik rantaian, tidak dicipta profil berasingan mengikut cawangan. SEBAB: ini mengelakkan pertindihan data dan membolehkan guru/pelajar berpindah secara fleksibel antara cawangan dalam rantaian yang sama tanpa perlu memasukkan semula profil."
                    },
                    "practicePath": "/admin/teachers?scope=root-pool",
                    "practiceLabel": {
                        "vi": "Xem danh sách giáo viên toàn chuỗi",
                        "en": "View the chain-wide teacher list",
                        "zh": "查看全连锁教师名单",
                        "th": "ดูรายชื่อครูทั้งเครือ",
                        "id": "Lihat daftar guru seluruh rantai",
                        "ms": "Lihat senarai guru seluruh rantaian"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-assign-teacher-to-class",
                    "title": {
                        "vi": "Gán giáo viên vào Lớp",
                        "en": "Assigning a teacher to a Class",
                        "zh": "将教师分配到班级",
                        "th": "มอบหมายครูเข้าชั้นเรียน",
                        "id": "Menugaskan guru ke Kelas",
                        "ms": "Menugaskan guru ke Kelas"
                    },
                    "content": {
                        "vi": "## Gán giáo viên vào Lớp\n\nMỗi Lớp cần ít nhất một giáo viên phụ trách trước khi công khai cho phụ huynh đăng ký.\n\n### Quy trình gán\n1. Vào màn hình phân công giáo viên, chọn Lớp cần gán.\n2. Chọn giáo viên phù hợp từ pool toàn chuỗi (ưu tiên đúng chuyên môn với Khoá học).\n3. Xác nhận gán — hệ thống ghi nhận giáo viên chính của Lớp đó.\n4. Có thể đổi giáo viên sau này, nhưng nên thông báo trước cho phụ huynh nếu Lớp đã khai giảng. Gán sai giáo viên (thiếu chuyên môn hoặc đã kín lịch) ảnh hưởng trực tiếp tới chất lượng buổi học, nên kiểm tra kỹ trước khi xác nhận.\n\n### Cách kiểm tra nhanh\n\n- Mở Gán giáo viên cho một Lớp.\n- Đối chiếu bài \"Gán giáo viên vào Lớp\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/teacher-assignments?action=assign`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Assigning a teacher to a Class\n\nEvery Class needs at least one assigned teacher before it is opened for parents to register.\n\n### Assignment steps\n1. Go to the teacher assignment screen and pick the Class to assign.\n2. Choose a suitable teacher from the chain-wide pool (prioritize matching expertise with the Course).\n3. Confirm the assignment — the system records the main teacher for that Class.\n4. The teacher can be changed later, but parents should be notified in advance if the Class has already started. Assigning the wrong teacher (mismatched expertise or an already-full schedule) directly hurts class quality, so check carefully before confirming.",
                        "zh": "## 将教师分配到班级\n\n每个班级在向家长公开报名前，至少需要一位负责教师。### 分配流程\n1. 进入教师分配界面，选择需要分配的班级。2. 从全连锁师资池中选择合适的教师（优先匹配课程所需专业）。3. 确认分配——系统会记录该班级的主责教师。4. 之后可以更换教师，但若班级已开课，应提前通知家长。 分配错误的教师（专业不符或课表已满）会直接影响课堂质量，因此确认前须仔细核实。\n\n### 运营备注\n\n将教师分配到班级\n\n### 快速检查\n\n- 打开 为班级分配教师。\n- 将「将教师分配到班级」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/teacher-assignments?action=assign`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## มอบหมายครูเข้าชั้นเรียน\n\nทุกชั้นเรียนต้องมีครูรับผิดชอบอย่างน้อยหนึ่งคนก่อนเปิดให้ผู้ปกครองสมัคร\n\n### ขั้นตอนการมอบหมาย\n1. เข้าหน้าจอมอบหมายครู เลือกชั้นเรียนที่ต้องการมอบหมาย\n2. เลือกครูที่เหมาะสมจากพูลทั้งเครือ (ให้ความสำคัญกับความเชี่ยวชาญที่ตรงกับคอร์ส)\n3. ยืนยันการมอบหมาย ระบบจะบันทึกครูหลักของชั้นเรียนนั้น\n4. สามารถเปลี่ยนครูภายหลังได้ แต่ควรแจ้งผู้ปกครองล่วงหน้าหากชั้นเรียนเปิดสอนแล้ว การมอบหมายครูผิด (ความเชี่ยวชาญไม่ตรงหรือตารางเต็มแล้ว) ส่งผลโดยตรงต่อคุณภาพการเรียน จึงควรตรวจสอบให้ดีก่อนยืนยัน\n\n### ตรวจเร็ว\n\n- เปิด มอบหมายครูให้ชั้นเรียน\n- เทียบ \"มอบหมายครูเข้าชั้นเรียน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/teacher-assignments?action=assign`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Menugaskan guru ke Kelas\n\nSetiap Kelas membutuhkan minimal satu guru yang ditugaskan sebelum dibuka untuk pendaftaran orang tua.\n\n### Langkah penugasan\n1. Masuk ke layar penugasan guru, pilih Kelas yang akan ditugaskan.\n2. Pilih guru yang sesuai dari pool seluruh rantai (utamakan keahlian yang cocok dengan Kursus).\n3. Konfirmasi penugasan — sistem mencatat guru utama Kelas tersebut.\n4. Guru dapat diganti kemudian, tetapi orang tua sebaiknya diberi tahu terlebih dahulu jika Kelas sudah dimulai. Menugaskan guru yang salah (keahlian tidak cocok atau jadwal sudah penuh) langsung memengaruhi kualitas kelas, jadi periksa dengan teliti sebelum konfirmasi.",
                        "ms": "## Menugaskan guru ke Kelas\n\nSetiap Kelas memerlukan sekurang-kurangnya seorang guru yang ditugaskan sebelum dibuka untuk pendaftaran ibu bapa.\n\n### Langkah penugasan\n1. Masuk ke skrin penugasan guru, pilih Kelas yang perlu ditugaskan.\n2. Pilih guru yang sesuai daripada kumpulan seluruh rantaian (utamakan kepakaran yang sepadan dengan Kursus).\n3. Sahkan penugasan — sistem merekodkan guru utama Kelas tersebut.\n4. Guru boleh ditukar kemudian, tetapi ibu bapa perlu dimaklumkan terlebih dahulu jika Kelas sudah bermula. Menugaskan guru yang salah (kepakaran tidak sepadan atau jadual sudah penuh) menjejaskan kualiti kelas secara langsung, jadi semak dengan teliti sebelum mengesahkan."
                    },
                    "practicePath": "/admin/teacher-assignments?action=assign",
                    "practiceLabel": {
                        "vi": "Gán giáo viên cho một Lớp",
                        "en": "Assign a teacher to a Class",
                        "zh": "为班级分配教师",
                        "th": "มอบหมายครูให้ชั้นเรียน",
                        "id": "Tugaskan guru untuk satu Kelas",
                        "ms": "Tugaskan guru untuk satu Kelas"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-schedule-conflict",
                    "title": {
                        "vi": "Phát hiện và tránh trùng lịch giáo viên",
                        "en": "Detecting and avoiding teacher schedule conflicts",
                        "zh": "发现并避免教师排课冲突",
                        "th": "ตรวจจับและหลีกเลี่ยงตารางครูซ้อนทับ",
                        "id": "Mendeteksi dan menghindari konflik jadwal guru",
                        "ms": "Mengesan dan mengelakkan konflik jadual guru"
                    },
                    "content": {
                        "vi": "## Phát hiện và tránh trùng lịch giáo viên\n\nMột giáo viên không thể dạy hai Lớp cùng khung giờ — hệ thống cảnh báo khi phát hiện trùng lịch lúc gán.\n\n### Cách xử lý khi gặp cảnh báo\n1. Đổi giờ học của một trong hai Lớp nếu còn linh hoạt.\n2. Đổi sang giáo viên khác trong pool có cùng chuyên môn và trống lịch.\n3. Nếu bắt buộc giữ nguyên giờ và giáo viên, cần xác nhận rõ đây là dạy kèm/dạy online song song (trường hợp đặc biệt), không phải lỗi nhập liệu. Đừng bỏ qua cảnh báo trùng lịch chỉ để gán nhanh — hậu quả là giáo viên vắng mặt một trong hai Lớp vào giờ dạy thực tế.\n\n### Cách kiểm tra nhanh\n\n- Mở Kiểm tra cảnh báo trùng lịch giáo viên.\n- Đối chiếu bài \"Phát hiện và tránh trùng lịch giáo viên\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/teacher-assignments?check=schedule-conflict`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Detecting and avoiding teacher schedule conflicts\n\nA teacher cannot teach two Classes in the same time slot — the system warns when a conflict is detected during assignment.\n\n### How to handle a warning\n1. Change the time of one of the two Classes if there is still flexibility.\n2. Switch to a different teacher in the pool with matching expertise and a free schedule.\n3. If the same time and teacher must be kept, confirm clearly that this is intentional parallel tutoring/online teaching (a special case), not a data-entry mistake. Don't dismiss a schedule-conflict warning just to assign quickly — the result is the teacher missing one of the two Classes at the actual teaching time.",
                        "zh": "## 发现并避免教师排课冲突\n\n一名教师不能在同一时段教两个班级——分配时系统检测到冲突会发出警告。### 遇到警告时的处理方法\n1. 如果时间还有调整空间，更改其中一个班级的上课时间。2. 换成师资池中专业匹配且时间空闲的另一位教师。3. 若必须保留同一时间和同一教师，需明确确认这是刻意的并行辅导/线上教学（特殊情况），而非录入错误。 不要为了快速分配而忽略排课冲突警告——后果是教师在实际上课时间会缺席其中一个班级。\n\n### 运营备注\n\n发现并避免教师排课冲突\n\n### 快速检查\n\n- 打开 检查教师排课冲突警告。\n- 将「发现并避免教师排课冲突」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/teacher-assignments?check=schedule-conflict`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ตรวจจับและหลีกเลี่ยงตารางครูซ้อนทับ\n\nครูคนหนึ่งสอนสองชั้นเรียนในช่วงเวลาเดียวกันไม่ได้ ระบบจะแจ้งเตือนเมื่อพบตารางซ้อนทับตอนมอบหมาย\n\n### วิธีจัดการเมื่อพบคำเตือน\n1. เปลี่ยนเวลาเรียนของชั้นเรียนใดชั้นเรียนหนึ่งหากยังยืดหยุ่นได้\n2. เปลี่ยนไปใช้ครูคนอื่นในพูลที่มีความเชี่ยวชาญตรงกันและว่างตาราง\n3. หากจำเป็นต้องคงเวลาและครูเดิม ต้องยืนยันชัดเจนว่าเป็นการสอนเสริม/สอนออนไลน์คู่ขนานโดยตั้งใจ (กรณีพิเศษ) ไม่ใช่ข้อผิดพลาดจากการกรอกข้อมูล อย่าเพิกเฉยคำเตือนตารางซ้อนทับเพียงเพื่อมอบหมายให้เร็ว ผลที่ตามมาคือครูจะขาดจากชั้นเรียนหนึ่งในสองชั้นเรียนในเวลาสอนจริง\n\n### ตรวจเร็ว\n\n- เปิด ตรวจสอบคำเตือนตารางครูซ้อนทับ\n- เทียบ \"ตรวจจับและหลีกเลี่ยงตารางครูซ้อนทับ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/teacher-assignments?check=schedule-conflict`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Mendeteksi dan menghindari konflik jadwal guru\n\nSeorang guru tidak dapat mengajar dua Kelas pada slot waktu yang sama — sistem memperingatkan saat konflik terdeteksi ketika menugaskan.\n\n### Cara menangani peringatan\n1. Ubah waktu salah satu dari dua Kelas jika masih fleksibel.\n2. Ganti ke guru lain di pool yang memiliki keahlian cocok dan jadwal kosong.\n3. Jika waktu dan guru yang sama harus dipertahankan, konfirmasikan dengan jelas bahwa ini adalah les/pengajaran daring paralel yang disengaja (kasus khusus), bukan kesalahan input data. Jangan abaikan peringatan konflik jadwal hanya untuk menugaskan dengan cepat — akibatnya guru akan absen dari salah satu Kelas pada waktu mengajar sebenarnya.",
                        "ms": "## Mengesan dan mengelakkan konflik jadual guru\n\nSeorang guru tidak boleh mengajar dua Kelas pada slot masa yang sama — sistem memberi amaran apabila konflik dikesan semasa penugasan.\n\n### Cara mengendalikan amaran\n1. Tukar waktu salah satu daripada dua Kelas jika masih fleksibel.\n2. Tukar kepada guru lain dalam kumpulan yang mempunyai kepakaran sepadan dan jadual kosong.\n3. Jika waktu dan guru yang sama mesti dikekalkan, sahkan dengan jelas bahawa ini adalah pengajaran tuisyen/dalam talian selari yang disengajakan (kes khas), bukan kesilapan input data. Jangan abaikan amaran konflik jadual hanya untuk menugaskan dengan cepat — akibatnya guru akan tiada pada salah satu Kelas pada waktu mengajar sebenar."
                    },
                    "practicePath": "/admin/teacher-assignments?check=schedule-conflict",
                    "practiceLabel": {
                        "vi": "Kiểm tra cảnh báo trùng lịch giáo viên",
                        "en": "Check a teacher schedule-conflict warning",
                        "zh": "检查教师排课冲突警告",
                        "th": "ตรวจสอบคำเตือนตารางครูซ้อนทับ",
                        "id": "Periksa peringatan konflik jadwal guru",
                        "ms": "Semak amaran konflik jadual guru"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-teacher-workload",
                    "title": {
                        "vi": "Theo dõi khối lượng dạy của giáo viên",
                        "en": "Tracking teacher workload",
                        "zh": "跟踪教师授课量",
                        "th": "ติดตามภาระงานสอนของครู",
                        "id": "Melacak beban mengajar guru",
                        "ms": "Menjejaki beban mengajar guru"
                    },
                    "content": {
                        "vi": "## Theo dõi khối lượng dạy của giáo viên\n\nNgoài tránh trùng giờ, học vụ nên theo dõi tổng số Lớp mỗi giáo viên đang phụ trách để cân đối khối lượng công việc.\n\n### Vì sao cần theo dõi\n1. Một giáo viên nhận quá nhiều Lớp cùng lúc dễ giảm chất lượng giảng dạy dù không trùng giờ về mặt kỹ thuật.\n2. Khi mở Lớp mới, ưu tiên giáo viên còn ít Lớp thay vì luôn chọn giáo viên quen tay.\n3. Khối lượng dạy cũng ảnh hưởng gián tiếp tới việc chuẩn bị bảng lương của kế toán — dữ liệu Lớp-giáo viên đúng giúp tính lương chính xác hơn. Học vụ không tính lương, nhưng dữ liệu phân công chính xác là đầu vào quan trọng cho phần đó.",
                        "en": "## Tracking teacher workload\n\nBeyond avoiding time conflicts, Academic should track the total number of Classes each teacher is handling to balance workload.\n\n### Why tracking matters\n1. A teacher taking on too many Classes at once can hurt teaching quality even without a technical time conflict.\n2. When opening a new Class, prefer a teacher with a lighter load rather than always picking a familiar one.\n3. Teaching workload also indirectly affects the Accountant's payroll preparation — accurate Class-teacher data leads to more accurate payroll. Academic does not calculate payroll, but accurate assignment data is an important input for that process.",
                        "zh": "## 跟踪教师授课量\n\n除了避免时间冲突，学务还应跟踪每位教师负责的班级总数，以平衡工作量。### 为何需要跟踪\n1. 一位教师同时承担过多班级，即使技术上没有时间冲突，也容易降低教学质量。2. 开新班时，应优先考虑负荷较轻的教师，而不是总是选择熟悉的那位。3. 授课量也间接影响会计准备薪资——准确的班级-教师数据有助于更精确地计算薪资。 学务不负责计算薪资，但准确的分配数据是该环节的重要输入。\n\n### 运营备注\n\n跟踪教师授课量\n\n### 快速检查\n\n- 打开 查看各教师的班级负荷。\n- 将「跟踪教师授课量」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/teachers?view=workload`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ติดตามภาระงานสอนของครู\n\nนอกจากหลีกเลี่ยงเวลาซ้อนทับ ฝ่ายวิชาการควรติดตามจำนวนชั้นเรียนรวมที่ครูแต่ละคนรับผิดชอบ เพื่อสมดุลภาระงาน\n\n### เหตุผลที่ต้องติดตาม\n1. ครูที่รับชั้นเรียนมากเกินไปพร้อมกันอาจทำให้คุณภาพการสอนลดลง แม้จะไม่ซ้อนทับเวลาในทางเทคนิค\n2. เมื่อเปิดชั้นเรียนใหม่ ควรให้ความสำคัญกับครูที่มีภาระงานน้อยกว่า แทนที่จะเลือกครูคุ้นเคยเสมอ\n3. ภาระงานสอนยังส่งผลทางอ้อมต่อการเตรียมเงินเดือนของฝ่ายบัญชี ข้อมูลชั้นเรียน-ครูที่ถูกต้องช่วยให้คำนวณเงินเดือนแม่นยำขึ้น ฝ่ายวิชาการไม่คำนวณเงินเดือน แต่ข้อมูลการมอบหมายที่ถูกต้องเป็นข้อมูลนำเข้าสำคัญสำหรับขั้นตอนนั้น\n\n### ตรวจเร็ว\n\n- เปิด ดูภาระชั้นเรียนของครูแต่ละคน\n- เทียบ \"ติดตามภาระงานสอนของครู\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/teachers?view=workload`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Melacak beban mengajar guru\n\nSelain menghindari konflik waktu, Akademik sebaiknya melacak total Kelas yang ditangani setiap guru untuk menyeimbangkan beban kerja.\n\n### Mengapa pelacakan penting\n1. Guru yang menangani terlalu banyak Kelas sekaligus dapat menurunkan kualitas pengajaran meski tidak ada konflik waktu secara teknis.\n2. Saat membuka Kelas baru, utamakan guru dengan beban lebih ringan daripada selalu memilih guru yang familiar.\n3. Beban mengajar juga secara tidak langsung memengaruhi persiapan penggajian oleh Akuntan — data Kelas-guru yang akurat menghasilkan penggajian yang lebih tepat. Akademik tidak menghitung penggajian, tetapi data penugasan yang akurat adalah input penting untuk proses itu.",
                        "ms": "## Menjejaki beban mengajar guru\n\nSelain mengelakkan konflik waktu, Akademik sebaiknya menjejaki jumlah Kelas keseluruhan yang dikendalikan setiap guru untuk mengimbangkan beban kerja.\n\n### Sebab penjejakan penting\n1. Guru yang mengambil terlalu banyak Kelas serentak boleh menjejaskan kualiti pengajaran walaupun tiada konflik waktu secara teknikal.\n2. Semasa membuka Kelas baharu, utamakan guru dengan beban lebih ringan berbanding sentiasa memilih guru yang biasa.\n3. Beban mengajar juga secara tidak langsung menjejaskan penyediaan penggajian oleh Akauntan — data Kelas-guru yang tepat menghasilkan penggajian yang lebih tepat. Akademik tidak mengira penggajian, tetapi data penugasan yang tepat adalah input penting untuk proses itu."
                    },
                    "practicePath": "/admin/teachers?view=workload",
                    "practiceLabel": {
                        "vi": "Xem khối lượng Lớp của từng giáo viên",
                        "en": "View each teacher's Class workload",
                        "zh": "查看各教师的班级负荷",
                        "th": "ดูภาระชั้นเรียนของครูแต่ละคน",
                        "id": "Lihat beban Kelas tiap guru",
                        "ms": "Lihat beban Kelas setiap guru"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Giáo viên trong MoovPark thuộc về đâu?",
                            "en": "Where do teachers in MoovPark belong?",
                            "zh": "MoovPark 中的教师归属于哪里？",
                            "th": "ครูใน MoovPark เป็นของอะไร",
                            "id": "Di mana guru di MoovPark berada?",
                            "ms": "Di manakah guru di MoovPark tergolong?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Toàn chuỗi (root Complex/Center), không theo từng chi nhánh",
                                    "en": "The whole chain (root Complex/Center), not per branch",
                                    "zh": "整个连锁（根 Complex/Center），不按分校划分",
                                    "th": "ทั้งเครือ (Complex/Center ราก) ไม่แยกตามสาขา",
                                    "id": "Seluruh rantai (Complex/Center akar), bukan per cabang",
                                    "ms": "Seluruh rantaian (Complex/Center akar), bukan mengikut cawangan"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Từng chi nhánh riêng, mỗi chi nhánh có hồ sơ giáo viên khác nhau",
                                    "en": "Each branch separately, with different teacher profiles per branch",
                                    "zh": "各分校独立，每个分校都有不同的教师档案",
                                    "th": "แต่ละสาขาแยกกัน แต่ละสาขามีโปรไฟล์ครูต่างกัน",
                                    "id": "Setiap cabang terpisah, setiap cabang punya profil guru berbeda",
                                    "ms": "Setiap cawangan berasingan, setiap cawangan mempunyai profil guru berbeza"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Chỉ chi nhánh gốc (root), không chia sẻ với chi nhánh con",
                                    "en": "Only the root branch, not shared with sub-branches",
                                    "zh": "仅归属根分校，不与子分校共享",
                                    "th": "เฉพาะสาขาราก ไม่แชร์กับสาขาย่อย",
                                    "id": "Hanya cabang akar, tidak dibagikan ke sub-cabang",
                                    "ms": "Hanya cawangan akar, tidak dikongsi dengan sub-cawangan"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Từng Khoá học riêng, mỗi Khoá học có giáo viên cố định",
                                    "en": "Each Course individually, with a fixed teacher per Course",
                                    "zh": "按各课程分开，每个课程有固定教师",
                                    "th": "แยกตามแต่ละคอร์ส แต่ละคอร์สมีครูประจำ",
                                    "id": "Per Kursus, dengan guru tetap untuk setiap Kursus",
                                    "ms": "Mengikut setiap Kursus, dengan guru tetap bagi setiap Kursus"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Giáo viên và học viên đều thuộc chuỗi (root), dùng chung một pool cho mọi chi nhánh, không tạo hồ sơ riêng theo chi nhánh.",
                            "en": "Both teachers and students belong to the chain (root) and share one pool across all branches, without separate per-branch profiles.",
                            "zh": "教师和学员都归属于连锁（root），在所有分校共用同一个师资池，不按分校单独建档。",
                            "th": "ทั้งครูและนักเรียนเป็นของเครือ (root) ใช้พูลเดียวกันในทุกสาขา ไม่สร้างโปรไฟล์แยกตามสาขา",
                            "id": "Baik guru maupun siswa milik rantai (root) dan berbagi satu pool di semua cabang, tanpa profil terpisah per cabang.",
                            "ms": "Kedua-dua guru dan pelajar adalah milik rantaian (root) dan berkongsi satu kumpulan merentasi semua cawangan, tanpa profil berasingan mengikut cawangan."
                        }
                    },
                    {
                        "question": {
                            "vi": "Điều gì xảy ra khi hệ thống phát hiện trùng lịch giáo viên lúc gán vào Lớp?",
                            "en": "What happens when the system detects a teacher schedule conflict during assignment?",
                            "zh": "系统在分配时检测到教师排课冲突会怎样？",
                            "th": "เกิดอะไรขึ้นเมื่อระบบตรวจพบตารางครูซ้อนทับตอนมอบหมายเข้าชั้นเรียน",
                            "id": "Apa yang terjadi saat sistem mendeteksi konflik jadwal guru saat penugasan?",
                            "ms": "Apakah yang berlaku apabila sistem mengesan konflik jadual guru semasa penugasan ke Kelas?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Hệ thống cảnh báo để học vụ xử lý (đổi giờ hoặc đổi giáo viên)",
                                    "en": "The system warns so Academic can handle it (change time or teacher)",
                                    "zh": "系统发出警告，供学务处理（更改时间或教师）",
                                    "th": "ระบบแจ้งเตือนให้ฝ่ายวิชาการจัดการ (เปลี่ยนเวลาหรือเปลี่ยนครู)",
                                    "id": "Sistem memberi peringatan agar Akademik dapat menanganinya (ubah waktu atau guru)",
                                    "ms": "Sistem memberi amaran supaya Akademik boleh menanganinya (tukar waktu atau guru)"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Hệ thống tự động huỷ Lớp đó",
                                    "en": "The system automatically cancels that Class",
                                    "zh": "系统会自动取消该班级",
                                    "th": "ระบบยกเลิกชั้นเรียนนั้นโดยอัตโนมัติ",
                                    "id": "Sistem otomatis membatalkan Kelas itu",
                                    "ms": "Sistem secara automatik membatalkan Kelas itu"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Hệ thống tự chọn giáo viên khác thay thế",
                                    "en": "The system automatically picks a replacement teacher",
                                    "zh": "系统会自动选择替补教师",
                                    "th": "ระบบเลือกครูคนอื่นแทนโดยอัตโนมัติ",
                                    "id": "Sistem otomatis memilih guru pengganti",
                                    "ms": "Sistem secara automatik memilih guru gantian"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Không có cảnh báo nào, hệ thống chấp nhận mọi phân công",
                                    "en": "No warning at all, the system accepts any assignment",
                                    "zh": "没有任何警告，系统接受任何分配",
                                    "th": "ไม่มีการแจ้งเตือนใด ๆ ระบบยอมรับการมอบหมายทุกแบบ",
                                    "id": "Tidak ada peringatan sama sekali, sistem menerima penugasan apa pun",
                                    "ms": "Tiada amaran langsung, sistem menerima sebarang penugasan"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Hệ thống chỉ cảnh báo, học vụ vẫn phải tự quyết định cách xử lý phù hợp.",
                            "en": "The system only warns; Academic must still decide how to resolve it.",
                            "zh": "系统只会发出警告，学务仍需自行决定合适的处理方式。",
                            "th": "ระบบแจ้งเตือนเท่านั้น ฝ่ายวิชาการยังต้องตัดสินใจวิธีจัดการที่เหมาะสมเอง",
                            "id": "Sistem hanya memberi peringatan; Akademik tetap harus memutuskan cara penanganan yang tepat.",
                            "ms": "Sistem hanya memberi amaran; Akademik masih perlu memutuskan cara penanganan yang sesuai."
                        }
                    },
                    {
                        "question": {
                            "vi": "Vì sao nên theo dõi khối lượng dạy của mỗi giáo viên?",
                            "en": "Why should each teacher's workload be tracked?",
                            "zh": "为何要跟踪每位教师的授课量？",
                            "th": "เหตุใดจึงควรติดตามภาระงานสอนของครูแต่ละคน",
                            "id": "Mengapa beban mengajar setiap guru harus dilacak?",
                            "ms": "Mengapakah beban mengajar setiap guru perlu dijejaki?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Quá nhiều Lớp cùng lúc dễ giảm chất lượng dạy dù không trùng giờ kỹ thuật",
                                    "en": "Too many Classes at once can hurt teaching quality even without a technical time conflict",
                                    "zh": "即使技术上没有时间冲突，同时承担过多班级也容易降低教学质量",
                                    "th": "ชั้นเรียนมากเกินไปพร้อมกันอาจลดคุณภาพการสอนได้ แม้จะไม่ซ้อนทับเวลาทางเทคนิค",
                                    "id": "Terlalu banyak Kelas sekaligus dapat menurunkan kualitas mengajar meski tidak ada konflik waktu teknis",
                                    "ms": "Terlalu banyak Kelas serentak boleh menjejaskan kualiti pengajaran walaupun tiada konflik waktu teknikal"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Để tính lương giáo viên trực tiếp trong màn hình học vụ",
                                    "en": "To calculate teacher salary directly in the Academic screen",
                                    "zh": "为了在学务界面中直接计算教师薪资",
                                    "th": "เพื่อคำนวณเงินเดือนครูโดยตรงในหน้าจอฝ่ายวิชาการ",
                                    "id": "Untuk menghitung gaji guru langsung di layar Akademik",
                                    "ms": "Untuk mengira gaji guru secara terus di skrin Akademik"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Vì hệ thống giới hạn cứng mỗi giáo viên chỉ 1 Lớp",
                                    "en": "Because the system hard-limits each teacher to 1 Class",
                                    "zh": "因为系统硬性限制每位教师只能带 1 个班级",
                                    "th": "เพราะระบบล็อกจำนวนไว้ที่ครูละ 1 ชั้นเรียนเท่านั้น",
                                    "id": "Karena sistem membatasi keras setiap guru hanya 1 Kelas",
                                    "ms": "Kerana sistem menghadkan secara keras setiap guru hanya 1 Kelas"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Để xoá bớt giáo viên dạy nhiều Lớp khỏi hệ thống",
                                    "en": "To remove teachers who teach many Classes from the system",
                                    "zh": "为了将教授多个班级的教师从系统中删除",
                                    "th": "เพื่อลบครูที่สอนหลายชั้นเรียนออกจากระบบ",
                                    "id": "Untuk menghapus guru yang mengajar banyak Kelas dari sistem",
                                    "ms": "Untuk mengeluarkan guru yang mengajar banyak Kelas daripada sistem"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Cân bằng khối lượng giúp giữ chất lượng dạy đồng đều; đây là quyết định vận hành, không phải giới hạn cứng của hệ thống.",
                            "en": "Balancing workload helps keep teaching quality consistent; this is an operational decision, not a hard system limit.",
                            "zh": "平衡工作量有助于保持教学质量的一致性；这是运营决策，不是系统的硬性限制。",
                            "th": "การสมดุลภาระงานช่วยรักษาคุณภาพการสอนให้สม่ำเสมอ นี่เป็นการตัดสินใจเชิงปฏิบัติการ ไม่ใช่ขีดจำกัดตายตัวของระบบ",
                            "id": "Menyeimbangkan beban kerja membantu menjaga kualitas mengajar tetap konsisten; ini adalah keputusan operasional, bukan batas keras sistem.",
                            "ms": "Mengimbangkan beban kerja membantu mengekalkan kualiti pengajaran yang konsisten; ini adalah keputusan operasi, bukan had keras sistem."
                        }
                    },
                    {
                        "question": {
                            "vi": "Học vụ có tính lương giáo viên không?",
                            "en": "Does Academic calculate teacher payroll?",
                            "zh": "学务是否计算教师薪资？",
                            "th": "ฝ่ายวิชาการคำนวณเงินเดือนครูหรือไม่",
                            "id": "Apakah Akademik menghitung penggajian guru?",
                            "ms": "Adakah Akademik mengira penggajian guru?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Không, nhưng dữ liệu phân công chính xác là đầu vào quan trọng cho kế toán",
                                    "en": "No, but accurate assignment data is an important input for Accountant",
                                    "zh": "不计算，但准确的分配数据是会计的重要输入",
                                    "th": "ไม่ แต่ข้อมูลการมอบหมายที่ถูกต้องเป็นข้อมูลนำเข้าสำคัญสำหรับฝ่ายบัญชี",
                                    "id": "Tidak, tapi data penugasan yang akurat adalah input penting untuk Akuntan",
                                    "ms": "Tidak, tetapi data penugasan yang tepat adalah input penting untuk Akauntan"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Có, học vụ trực tiếp duyệt bảng lương giáo viên",
                                    "en": "Yes, Academic directly approves teacher payroll",
                                    "zh": "是的，学务直接审批教师薪资",
                                    "th": "ใช่ ฝ่ายวิชาการอนุมัติเงินเดือนครูโดยตรง",
                                    "id": "Ya, Akademik langsung menyetujui penggajian guru",
                                    "ms": "Ya, Akademik terus meluluskan penggajian guru"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Có, nhưng chỉ cho giáo viên mới",
                                    "en": "Yes, but only for new teachers",
                                    "zh": "是的，但仅限新教师",
                                    "th": "ใช่ แต่เฉพาะครูใหม่",
                                    "id": "Ya, tapi hanya untuk guru baru",
                                    "ms": "Ya, tetapi hanya untuk guru baharu"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Không liên quan gì tới bảng lương",
                                    "en": "It has no relation to payroll at all",
                                    "zh": "与薪资毫无关系",
                                    "th": "ไม่เกี่ยวข้องกับเงินเดือนเลย",
                                    "id": "Tidak ada hubungan dengan penggajian sama sekali",
                                    "ms": "Tiada kaitan dengan penggajian langsung"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Học vụ không tính lương (đó là ACCOUNTANT), nhưng dữ liệu Lớp-giáo viên đúng giúp bảng lương chính xác hơn.",
                            "en": "Academic does not calculate payroll (that is Accountant), but accurate Class-teacher data leads to more accurate payroll.",
                            "zh": "学务不计算薪资（那是 ACCOUNTANT 的职责），但准确的班级-教师数据有助于薪资更精确。",
                            "th": "ฝ่ายวิชาการไม่คำนวณเงินเดือน (เป็นหน้าที่ ACCOUNTANT) แต่ข้อมูลชั้นเรียน-ครูที่ถูกต้องช่วยให้เงินเดือนแม่นยำขึ้น",
                            "id": "Akademik tidak menghitung penggajian (itu tugas Akuntan), tetapi data Kelas-guru yang akurat membuat penggajian lebih tepat.",
                            "ms": "Akademik tidak mengira penggajian (itu tugas Akauntan), tetapi data Kelas-guru yang tepat menjadikan penggajian lebih tepat."
                        }
                    },
                    {
                        "question": {
                            "vi": "Trước khi công khai Lớp cho phụ huynh đăng ký, điều kiện tối thiểu nào cần có?",
                            "en": "Before a Class is opened for parent registration, what is the minimum requirement?",
                            "zh": "班级向家长开放报名前，最低要求是什么？",
                            "th": "ก่อนเปิดชั้นเรียนให้ผู้ปกครองสมัคร ต้องมีเงื่อนไขขั้นต่ำอะไร",
                            "id": "Sebelum Kelas dibuka untuk pendaftaran orang tua, apa syarat minimalnya?",
                            "ms": "Sebelum Kelas dibuka untuk pendaftaran ibu bapa, apakah syarat minimum yang diperlukan?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Có ít nhất một giáo viên phụ trách được gán",
                                    "en": "At least one teacher must be assigned",
                                    "zh": "必须至少分配一位负责教师",
                                    "th": "ต้องมอบหมายครูรับผิดชอบอย่างน้อยหนึ่งคน",
                                    "id": "Setidaknya satu guru yang bertanggung jawab harus ditugaskan",
                                    "ms": "Sekurang-kurangnya seorang guru bertanggungjawab mesti ditugaskan"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Phải có ít nhất 10 học viên đăng ký trước",
                                    "en": "At least 10 students must already be registered",
                                    "zh": "必须已有至少 10 名学生预先报名",
                                    "th": "ต้องมีนักเรียนสมัครล่วงหน้าอย่างน้อย 10 คน",
                                    "id": "Setidaknya 10 siswa harus sudah terdaftar terlebih dahulu",
                                    "ms": "Sekurang-kurangnya 10 pelajar mesti sudah berdaftar terlebih dahulu"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Phải được kế toán duyệt giá học phí trước",
                                    "en": "Accountant must approve the tuition price first",
                                    "zh": "必须先由会计审批学费价格",
                                    "th": "ต้องได้รับอนุมัติราคาค่าเล่าเรียนจากฝ่ายบัญชีก่อน",
                                    "id": "Akuntan harus menyetujui harga uang sekolah terlebih dahulu",
                                    "ms": "Akauntan mesti meluluskan harga yuran terlebih dahulu"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Không cần điều kiện gì, mở Lớp là công khai ngay",
                                    "en": "No requirement at all, a Class is public as soon as it is opened",
                                    "zh": "无需任何条件，班级一开设就自动公开",
                                    "th": "ไม่ต้องมีเงื่อนไขใด ๆ เปิดชั้นเรียนแล้วเผยแพร่ทันที",
                                    "id": "Tidak perlu syarat apa pun, Kelas langsung publik begitu dibuka",
                                    "ms": "Tiada syarat diperlukan, Kelas terus awam sebaik dibuka"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Lớp cần ít nhất một giáo viên phụ trách trước khi công khai cho phụ huynh đăng ký, để đảm bảo có người dạy thật sự.",
                            "en": "A Class needs at least one assigned teacher before being opened for parent registration, to ensure there is an actual instructor.",
                            "zh": "班级在向家长公开报名前必须至少分配一位负责教师，以确保确实有人授课。",
                            "th": "ชั้นเรียนต้องมีครูรับผิดชอบอย่างน้อยหนึ่งคนก่อนเปิดให้ผู้ปกครองสมัคร เพื่อให้แน่ใจว่ามีผู้สอนจริง",
                            "id": "Kelas membutuhkan minimal satu guru yang ditugaskan sebelum dibuka untuk pendaftaran orang tua, guna memastikan ada pengajar sungguhan.",
                            "ms": "Kelas memerlukan sekurang-kurangnya seorang guru yang ditugaskan sebelum dibuka untuk pendaftaran ibu bapa, bagi memastikan terdapat pengajar sebenar."
                        }
                    },
                    {
                        "question": {
                            "vi": "Khi chọn giáo viên để gán vào Lớp mới, học vụ nên ưu tiên điều gì?",
                            "en": "When choosing a teacher to assign to a new Class, what should Academic prioritize?",
                            "zh": "为新班级选择教师时，学务应优先考虑什么？",
                            "th": "เมื่อเลือกครูมอบหมายเข้าชั้นเรียนใหม่ ฝ่ายวิชาการควรให้ความสำคัญกับอะไร",
                            "id": "Saat memilih guru untuk ditugaskan ke Kelas baru, apa yang harus diprioritaskan Akademik?",
                            "ms": "Semasa memilih guru untuk ditugaskan ke Kelas baharu, apakah yang perlu diutamakan oleh Akademik?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Chuyên môn phù hợp với Khoá học và lịch còn trống",
                                    "en": "Matching expertise with the Course and a free schedule",
                                    "zh": "与课程相符的专业以及空闲的时间表",
                                    "th": "ความเชี่ยวชาญที่ตรงกับคอร์สและตารางที่ยังว่าง",
                                    "id": "Keahlian yang cocok dengan Kursus dan jadwal yang kosong",
                                    "ms": "Kepakaran yang sepadan dengan Kursus dan jadual yang masih kosong"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Giáo viên có thâm niên cao nhất bất kể chuyên môn",
                                    "en": "The most senior teacher regardless of expertise",
                                    "zh": "资历最深的教师，不论专业是否相符",
                                    "th": "ครูที่มีอาวุโสสูงสุดโดยไม่คำนึงถึงความเชี่ยวชาญ",
                                    "id": "Guru paling senior terlepas dari keahlian",
                                    "ms": "Guru paling kanan tanpa mengira kepakaran"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Giáo viên đang rảnh nhất dù không đúng chuyên môn",
                                    "en": "Whichever teacher is free even without matching expertise",
                                    "zh": "最空闲的教师，即使专业不符",
                                    "th": "ครูที่ว่างที่สุดแม้ความเชี่ยวชาญจะไม่ตรง",
                                    "id": "Guru yang paling luang meski keahliannya tidak cocok",
                                    "ms": "Guru yang paling lapang walaupun kepakarannya tidak sepadan"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Giáo viên được phụ huynh yêu cầu đích danh duy nhất",
                                    "en": "Only the specific teacher a parent requested by name",
                                    "zh": "仅限家长指名要求的那位教师",
                                    "th": "ครูที่ผู้ปกครองระบุชื่อขอมาเท่านั้น",
                                    "id": "Hanya guru yang diminta orang tua secara spesifik",
                                    "ms": "Hanya guru yang diminta ibu bapa secara khusus sahaja"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Ưu tiên đúng chuyên môn với Khoá học và lịch trống tránh trùng giờ — đây là hai tiêu chí chính khi gán giáo viên.",
                            "en": "Prioritize expertise matching the Course and a free schedule to avoid conflicts — these are the two main criteria for assignment.",
                            "zh": "应优先考虑与课程相符的专业以及空闲的时间表以避免冲突——这是分配教师的两个主要标准。",
                            "th": "ให้ความสำคัญกับความเชี่ยวชาญที่ตรงกับคอร์สและตารางที่ว่างเพื่อหลีกเลี่ยงการซ้อนทับ นี่คือสองเกณฑ์หลักในการมอบหมาย",
                            "id": "Prioritaskan keahlian yang cocok dengan Kursus dan jadwal yang kosong untuk menghindari konflik — ini dua kriteria utama saat menugaskan.",
                            "ms": "Utamakan kepakaran yang sepadan dengan Kursus dan jadual yang kosong untuk mengelakkan konflik — ini dua kriteria utama semasa menugaskan."
                        }
                    }
                ]
            }
        },
        {
            "slug": "academic-lessons-and-materials",
            "title": {
                "vi": "Soạn bài học và tài liệu trong Lớp",
                "en": "Writing lessons and materials in a Class",
                "zh": "在班级中撰写课节与资料",
                "th": "เขียนบทเรียนและเอกสารในชั้นเรียน",
                "id": "Menulis pelajaran dan materi dalam Kelas",
                "ms": "Menulis pelajaran dan bahan dalam Kelas"
            },
            "lessons": [
                {
                    "slug": "academic-lesson-vs-academy-lesson",
                    "title": {
                        "vi": "Phân biệt bài học Khoá học và bài học Academy",
                        "en": "Distinguishing course lessons from Academy lessons",
                        "zh": "区分课程课节与 Academy 课节",
                        "th": "แยกความแตกต่างบทเรียนของคอร์สกับบทเรียนของ Academy",
                        "id": "Membedakan pelajaran kursus dengan pelajaran Academy",
                        "ms": "Membezakan pelajaran kursus dengan pelajaran Academy"
                    },
                    "content": {
                        "vi": "## Phân biệt bài học Khoá học và bài học Academy\n\nMoovPark có hai khái niệm \"bài học\" hoàn toàn khác nhau, dễ nhầm nếu không phân biệt rõ.\n\n### Hai loại bài học\n1. Bài học Khoá học (Lesson trong ClassEntity): nội dung buổi học của Lớp trong trung tâm, dành cho học viên nhỏ tuổi đang theo học. Đây là phần học vụ quản lý.\n2. Bài học Academy (academy_lessons): nội dung đào tạo NỘI BỘ cho nhân viên MoovPark (CENTER, PARTNER, TEACHER, ACADEMIC...), nằm trong academy.moovpark.com, không liên quan gì tới học viên. Bạn đang học chính bài học Academy ngay lúc này — đừng nhầm nó với bài học của Khoá học mà bạn sẽ soạn cho học viên.",
                        "en": "## Distinguishing course lessons from Academy lessons\n\nMoovPark has two completely different \"lesson\" concepts that are easy to confuse if not distinguished clearly.\n\n### Two kinds of lessons\n1. Course lesson (Lesson under ClassEntity): the session content of a center Class, for the young students enrolled. This is what Academic manages.\n2. Academy lesson (academy_lessons): INTERNAL training content for MoovPark staff (CENTER, PARTNER, TEACHER, ACADEMIC...), living on academy.moovpark.com, with nothing to do with students. You are studying an Academy lesson right now — don't confuse it with the Course lessons you will write for students.",
                        "zh": "## 区分课程课节与 Academy 课节\n\nMoovPark 有两个完全不同的“课节”概念，若不加区分很容易混淆。### 两种课节\n1. 课程课节（ClassEntity 下的 Lesson）：中心班级的课堂内容，面向就读的年幼学生。这是学务管理的部分。2. Academy 课节（academy_lessons）：面向 MoovPark 员工（CENTER、PARTNER、TEACHER、ACADEMIC 等）的内部培训内容，位于 academy.moovpark.com，与学员毫无关系。 你现在正在学习的正是一节 Academy 课节——不要将它与你将为学员撰写的课程课节混淆。\n\n### 运营备注\n\n区分课程课节与 Academy 课节\n\n### 快速检查\n\n- 打开 对比系统中两种课节概念。\n- 将「区分课程课节与 Academy 课节」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/classes?concept=lesson-vs-academy`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## แยกความแตกต่างบทเรียนของคอร์สกับบทเรียนของ Academy\n\nMoovPark มีแนวคิด \"บทเรียน\" สองแบบที่แตกต่างกันโดยสิ้นเชิง หากไม่แยกให้ชัดเจนอาจสับสนได้ง่าย\n\n### บทเรียนสองประเภท\n1. บทเรียนของคอร์ส (Lesson ภายใต้ ClassEntity): เนื้อหาคาบเรียนของชั้นเรียนในศูนย์ สำหรับนักเรียนตัวน้อยที่กำลังเรียนอยู่ นี่คือส่วนที่ฝ่ายวิชาการดูแล\n2. บทเรียนของ Academy (academy_lessons): เนื้อหาฝึกอบรมภายในสำหรับพนักงาน MoovPark (CENTER, PARTNER, TEACHER, ACADEMIC ฯลฯ) อยู่ใน academy.moovpark.com ไม่เกี่ยวข้องกับนักเรียนเลย คุณกำลังเรียนบทเรียนของ Academy อยู่ตอนนี้ อย่าสับสนกับบทเรียนของคอร์สที่คุณจะเขียนให้นักเรียน\n\n### ตรวจเร็ว\n\n- เปิด เปรียบเทียบสองแนวคิดบทเรียนในระบบ\n- เทียบ \"แยกความแตกต่างบทเรียนของคอร์สกับบทเรียนของ Academy\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/classes?concept=lesson-vs-academy`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Membedakan pelajaran kursus dengan pelajaran Academy\n\nMoovPark memiliki dua konsep \"pelajaran\" yang sama sekali berbeda, mudah tertukar jika tidak dibedakan dengan jelas.\n\n### Dua jenis pelajaran\n1. Pelajaran kursus (Lesson di bawah ClassEntity): konten sesi Kelas di pusat, untuk siswa muda yang sedang belajar. Ini yang dikelola Akademik.\n2. Pelajaran Academy (academy_lessons): konten pelatihan INTERNAL untuk staf MoovPark (CENTER, PARTNER, TEACHER, ACADEMIC...), berada di academy.moovpark.com, tidak ada hubungannya dengan siswa. Anda sedang mempelajari pelajaran Academy saat ini — jangan tertukar dengan pelajaran Kursus yang akan Anda tulis untuk siswa.",
                        "ms": "## Membezakan pelajaran kursus dengan pelajaran Academy\n\nMoovPark mempunyai dua konsep \"pelajaran\" yang sama sekali berbeza, mudah keliru jika tidak dibezakan dengan jelas.\n\n### Dua jenis pelajaran\n1. Pelajaran kursus (Lesson di bawah ClassEntity): kandungan sesi Kelas di pusat, untuk pelajar muda yang sedang belajar. Inilah yang diuruskan oleh Akademik.\n2. Pelajaran Academy (academy_lessons): kandungan latihan DALAMAN untuk kakitangan MoovPark (CENTER, PARTNER, TEACHER, ACADEMIC...), berada di academy.moovpark.com, tiada kaitan dengan pelajar. Anda sedang mempelajari pelajaran Academy sekarang — jangan keliru dengannya berbanding pelajaran Kursus yang akan anda tulis untuk pelajar."
                    },
                    "practicePath": "/admin/classes?concept=lesson-vs-academy",
                    "practiceLabel": {
                        "vi": "So sánh 2 khái niệm bài học trong hệ thống",
                        "en": "Compare the two lesson concepts in the system",
                        "zh": "对比系统中两种课节概念",
                        "th": "เปรียบเทียบสองแนวคิดบทเรียนในระบบ",
                        "id": "Bandingkan dua konsep pelajaran dalam sistem",
                        "ms": "Bandingkan dua konsep pelajaran dalam sistem"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-create-lesson",
                    "title": {
                        "vi": "Soạn bài học trong Khoá học",
                        "en": "Writing a lesson inside a Course",
                        "zh": "在课程中撰写课节",
                        "th": "เขียนบทเรียนในคอร์ส",
                        "id": "Menulis pelajaran di dalam Kursus",
                        "ms": "Menulis pelajaran di dalam Kursus"
                    },
                    "content": {
                        "vi": "## Soạn bài học trong Khoá học\n\nBài học trong Lớp mô tả nội dung sẽ dạy trong một buổi cụ thể, giúp giáo viên chuẩn bị và phụ huynh biết con học gì.\n\n### Cách soạn tốt\n1. Đặt tên bài học ngắn gọn, đúng chủ đề buổi học đó.\n2. Viết nội dung theo mục tiêu học tập rõ ràng (ví dụ: từ vựng, kỹ năng, hoạt động).\n3. Sắp bài học theo đúng thứ tự tiến độ của Lớp — bài trước là nền cho bài sau.\n4. Tránh viết bài học quá dài khiến giáo viên khó bám theo trong một buổi. Nội dung bài học có thể chỉnh sửa liên tục theo phản hồi thực tế từ giáo viên đứng lớp.\n\n### Cách kiểm tra nhanh\n\n- Mở Soạn một bài học mới cho Lớp.\n- Đối chiếu bài \"Soạn bài học trong Khoá học\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/courses?lessons=create`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Writing a lesson inside a Course\n\nA lesson inside a Class describes what will be taught in a specific session, helping the teacher prepare and letting parents know what their child is learning.\n\n### How to write a good one\n1. Give the lesson a short name matching that session's topic.\n2. Write content with clear learning goals (e.g. vocabulary, skills, activities).\n3. Order lessons to match the Class's actual progression — earlier lessons build the foundation for later ones.\n4. Avoid writing an overly long lesson that a teacher can't realistically cover in one session. Lesson content can be revised continuously based on real feedback from the teacher running the class.",
                        "zh": "## 在课程中撰写课节\n\n班级中的课节描述某一具体课堂将要教授的内容，帮助教师备课，也让家长了解孩子在学什么。### 如何撰写得好\n1. 课节名称简短，紧扣该堂课的主题。2. 撰写内容时设定清晰的学习目标（例如词汇、技能、活动）。3. 按班级实际进度顺序排列课节——前面的课节为后面打基础。4. 避免课节内容过长，导致教师在一堂课内难以完成。 课节内容可以根据授课教师的实际反馈持续修改。\n\n### 运营备注\n\n在课程中撰写课节\n\n### 快速检查\n\n- 打开 为班级撰写一节新课。\n- 将「在课程中撰写课节」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/courses?lessons=create`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## เขียนบทเรียนในคอร์ส\n\nบทเรียนในชั้นเรียนอธิบายเนื้อหาที่จะสอนในคาบเฉพาะ ช่วยให้ครูเตรียมตัวและผู้ปกครองรู้ว่าลูกกำลังเรียนอะไร\n\n### วิธีเขียนให้ดี\n1. ตั้งชื่อบทเรียนให้กระชับ ตรงกับหัวข้อของคาบนั้น\n2. เขียนเนื้อหาโดยมีเป้าหมายการเรียนรู้ที่ชัดเจน (เช่น คำศัพท์ ทักษะ กิจกรรม)\n3. เรียงบทเรียนตามลำดับความคืบหน้าจริงของชั้นเรียน บทก่อนหน้าเป็นพื้นฐานของบทถัดไป\n4. หลีกเลี่ยงการเขียนบทเรียนยาวเกินไปจนครูสอนไม่ทันในหนึ่งคาบ เนื้อหาบทเรียนสามารถแก้ไขต่อเนื่องได้ตามความคิดเห็นจริงจากครูผู้สอน\n\n### ตรวจเร็ว\n\n- เปิด เขียนบทเรียนใหม่สำหรับชั้นเรียน\n- เทียบ \"เขียนบทเรียนในคอร์ส\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/courses?lessons=create`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Menulis pelajaran di dalam Kursus\n\nPelajaran di dalam Kelas menjelaskan apa yang akan diajarkan pada sesi tertentu, membantu guru mempersiapkan diri dan membiarkan orang tua tahu apa yang dipelajari anaknya.\n\n### Cara menulis yang baik\n1. Beri nama pelajaran yang singkat, sesuai topik sesi tersebut.\n2. Tulis konten dengan tujuan belajar yang jelas (misalnya kosakata, keterampilan, aktivitas).\n3. Urutkan pelajaran sesuai progres nyata Kelas — pelajaran awal menjadi dasar bagi pelajaran berikutnya.\n4. Hindari menulis pelajaran yang terlalu panjang sehingga guru sulit mengikutinya dalam satu sesi. Konten pelajaran dapat direvisi terus-menerus berdasarkan umpan balik nyata dari guru yang mengajar kelas.",
                        "ms": "## Menulis pelajaran di dalam Kursus\n\nPelajaran di dalam Kelas menerangkan apa yang akan diajar pada sesi tertentu, membantu guru bersedia dan membolehkan ibu bapa tahu apa yang dipelajari anak mereka.\n\n### Cara menulis dengan baik\n1. Beri nama pelajaran yang ringkas, sesuai topik sesi itu.\n2. Tulis kandungan dengan matlamat pembelajaran yang jelas (contohnya kosa kata, kemahiran, aktiviti).\n3. Susun pelajaran mengikut kemajuan sebenar Kelas — pelajaran awal menjadi asas bagi pelajaran seterusnya.\n4. Elakkan menulis pelajaran yang terlalu panjang sehingga guru sukar mengikutinya dalam satu sesi. Kandungan pelajaran boleh disemak semula secara berterusan berdasarkan maklum balas sebenar daripada guru yang mengendalikan kelas."
                    },
                    "practicePath": "/admin/courses?lessons=create",
                    "practiceLabel": {
                        "vi": "Soạn một bài học mới cho Lớp",
                        "en": "Write a new lesson for a Class",
                        "zh": "为班级撰写一节新课",
                        "th": "เขียนบทเรียนใหม่สำหรับชั้นเรียน",
                        "id": "Tulis pelajaran baru untuk Kelas",
                        "ms": "Tulis pelajaran baharu untuk Kelas"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-attach-materials",
                    "title": {
                        "vi": "Gắn tài liệu/file cho bài học",
                        "en": "Attaching materials/files to a lesson",
                        "zh": "为课节附加资料/文件",
                        "th": "แนบเอกสาร/ไฟล์ให้บทเรียน",
                        "id": "Melampirkan materi/file ke pelajaran",
                        "ms": "Melampirkan bahan/fail kepada pelajaran"
                    },
                    "content": {
                        "vi": "## Gắn tài liệu/file cho bài học\n\nBài học có thể đính kèm tài liệu (file, hình ảnh, tài liệu tham khảo) để giáo viên và phụ huynh dùng trong buổi học.\n\n### Nguyên tắc gắn tài liệu\n1. Chỉ tải lên tài liệu liên quan trực tiếp tới nội dung bài học đó, tránh gắn nhầm file của Lớp khác.\n2. Đặt tên file rõ ràng để giáo viên tìm nhanh khi đang đứng lớp.\n3. Với tài liệu dùng lại nhiều buổi (ví dụ giáo trình chung), cân nhắc gắn ở cấp Khoá học thay vì lặp lại ở từng bài học. Tài liệu tải lên đi qua endpoint upload chung của hệ thống, không upload trực tiếp ra ngoài rồi dán link tay.\n\n### Cách kiểm tra nhanh\n\n- Mở Gắn một tài liệu vào bài học.\n- Đối chiếu bài \"Gắn tài liệu/file cho bài học\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/courses?lessons=materials`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Attaching materials/files to a lesson\n\nA lesson can have materials attached (files, images, reference documents) for teachers and parents to use in the session.\n\n### Rules for attaching materials\n1. Only upload materials directly relevant to that specific lesson, avoid attaching files meant for a different Class.\n2. Name files clearly so teachers can find them quickly while running the class.\n3. For materials reused across many sessions (e.g. a shared syllabus), consider attaching it at the Course level instead of repeating it in every lesson. Uploaded materials go through the system's shared upload endpoint, not uploaded elsewhere and manually linked.",
                        "zh": "## 为课节附加资料/文件\n\n课节可以附加资料（文件、图片、参考文档），供教师和家长在课堂中使用。### 附加资料的原则\n1. 只上传与该具体课节直接相关的资料，避免误附其他班级的文件。2. 文件命名要清晰，方便教师在上课时快速找到。3. 对于多堂课重复使用的资料（例如通用教材），可考虑挂在课程级别，而不是在每节课重复附加。 上传的资料通过系统统一的上传端点，而不是上传到别处再手动粘贴链接。\n\n### 运营备注\n\n为课节附加资料/文件\n\n### 快速检查\n\n- 打开 为课节附加一份资料。\n- 将「为课节附加资料/文件」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/courses?lessons=materials`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## แนบเอกสาร/ไฟล์ให้บทเรียน\n\nบทเรียนสามารถแนบเอกสาร (ไฟล์ รูปภาพ เอกสารอ้างอิง) ให้ครูและผู้ปกครองใช้ในคาบเรียนได้\n\n### หลักการแนบเอกสาร\n1. อัปโหลดเฉพาะเอกสารที่เกี่ยวข้องโดยตรงกับบทเรียนนั้น หลีกเลี่ยงการแนบไฟล์ของชั้นเรียนอื่นผิด\n2. ตั้งชื่อไฟล์ให้ชัดเจนเพื่อให้ครูค้นหาได้เร็วขณะสอนอยู่\n3. สำหรับเอกสารที่ใช้ซ้ำหลายคาบ (เช่น หลักสูตรร่วม) ควรพิจารณาแนบไว้ที่ระดับคอร์สแทนการแนบซ้ำในทุกบทเรียน เอกสารที่อัปโหลดจะผ่านช่องทางอัปโหลดกลางของระบบ ไม่ใช่อัปโหลดที่อื่นแล้วแปะลิงก์เอง\n\n### ตรวจเร็ว\n\n- เปิด แนบเอกสารเข้าบทเรียน\n- เทียบ \"แนบเอกสาร/ไฟล์ให้บทเรียน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/courses?lessons=materials`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Melampirkan materi/file ke pelajaran\n\nPelajaran dapat memiliki materi terlampir (file, gambar, dokumen referensi) untuk digunakan guru dan orang tua dalam sesi tersebut.\n\n### Aturan melampirkan materi\n1. Hanya unggah materi yang benar-benar relevan dengan pelajaran spesifik itu, hindari melampirkan file yang seharusnya untuk Kelas lain.\n2. Beri nama file yang jelas agar guru dapat menemukannya dengan cepat saat mengajar.\n3. Untuk materi yang dipakai berulang di banyak sesi (misalnya silabus bersama), pertimbangkan melampirkannya di tingkat Kursus daripada mengulanginya di setiap pelajaran. Materi yang diunggah melewati endpoint unggah bersama sistem, bukan diunggah di tempat lain lalu ditautkan manual.",
                        "ms": "## Melampirkan bahan/fail kepada pelajaran\n\nPelajaran boleh mempunyai bahan lampiran (fail, gambar, dokumen rujukan) untuk digunakan guru dan ibu bapa dalam sesi tersebut.\n\n### Prinsip melampirkan bahan\n1. Hanya muat naik bahan yang benar-benar berkaitan dengan pelajaran spesifik itu, elakkan melampirkan fail yang sepatutnya untuk Kelas lain.\n2. Beri nama fail yang jelas supaya guru dapat mencarinya dengan cepat semasa mengajar.\n3. Untuk bahan yang digunakan berulang kali dalam banyak sesi (contohnya silibus bersama), pertimbangkan melampirkannya di peringkat Kursus dan bukan mengulanginya pada setiap pelajaran. Bahan yang dimuat naik melalui titik akhir muat naik bersama sistem, bukan dimuat naik di tempat lain kemudian dipautkan secara manual."
                    },
                    "practicePath": "/admin/courses?lessons=materials",
                    "practiceLabel": {
                        "vi": "Gắn một tài liệu vào bài học",
                        "en": "Attach a material to a lesson",
                        "zh": "为课节附加一份资料",
                        "th": "แนบเอกสารเข้าบทเรียน",
                        "id": "Lampirkan materi ke pelajaran",
                        "ms": "Lampirkan bahan ke pelajaran"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-lesson-order",
                    "title": {
                        "vi": "Sắp thứ tự bài học trong Lớp",
                        "en": "Ordering lessons within a Class",
                        "zh": "排列班级中课节的顺序",
                        "th": "จัดลำดับบทเรียนในชั้นเรียน",
                        "id": "Mengurutkan pelajaran dalam Kelas",
                        "ms": "Menyusun urutan pelajaran dalam Kelas"
                    },
                    "content": {
                        "vi": "## Sắp thứ tự bài học trong Lớp\n\nThứ tự bài học quyết định tiến độ giảng dạy thực tế của Lớp, không phải thứ tự ngẫu nhiên theo ngày tạo.\n\n### Cách sắp xếp\n1. Sắp theo tiến trình học tập hợp lý: kiến thức nền trước, nâng cao sau.\n2. Khi chèn thêm bài học giữa chừng, kiểm tra lại toàn bộ thứ tự để không bị đảo lộn tiến độ.\n3. Nếu đổi thứ tự sau khi Lớp đã khai giảng, cân nhắc kỹ vì giáo viên có thể đã chuẩn bị theo thứ tự cũ. Sắp bài học đúng thứ tự giúp phụ huynh theo dõi lộ trình học của con rõ ràng hơn khi xem trên ứng dụng.\n\n### Cách kiểm tra nhanh\n\n- Mở Sắp lại thứ tự bài học trong một Lớp.\n- Đối chiếu bài \"Sắp thứ tự bài học trong Lớp\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/courses?lessons=order`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Ordering lessons within a Class\n\nLesson order determines the Class's actual teaching progression, not a random order based on creation date.\n\n### How to order them\n1. Follow a logical learning progression: foundational knowledge first, advanced material later.\n2. When inserting a lesson in the middle, re-check the whole order so the progression doesn't get scrambled.\n3. If reordering after the Class has already started, think carefully — the teacher may have already prepared based on the old order. Correctly ordered lessons help parents track their child's learning path more clearly in the app.",
                        "zh": "## 排列班级中课节的顺序\n\n课节顺序决定班级实际的授课进度，而不是按创建日期随意排列。### 排序方法\n1. 按合理的学习进程排列：基础知识在前，进阶内容在后。2. 在中间插入新课节时，须重新检查整体顺序，避免打乱进度。3. 若在班级已开课后调整顺序，需谨慎考虑，因为教师可能已按旧顺序备课。 正确排序课节有助于家长在应用中更清晰地追踪孩子的学习路径。\n\n### 运营备注\n\n排列班级中课节的顺序\n\n### 快速检查\n\n- 打开 重新排列班级中的课节顺序。\n- 将「排列班级中课节的顺序」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/courses?lessons=order`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## จัดลำดับบทเรียนในชั้นเรียน\n\nลำดับบทเรียนกำหนดความคืบหน้าการสอนจริงของชั้นเรียน ไม่ใช่ลำดับแบบสุ่มตามวันที่สร้าง\n\n### วิธีจัดลำดับ\n1. จัดตามลำดับการเรียนรู้ที่สมเหตุสมผล ความรู้พื้นฐานมาก่อน ขั้นสูงมาทีหลัง\n2. เมื่อแทรกบทเรียนเพิ่มระหว่างทาง ตรวจสอบลำดับทั้งหมดใหม่เพื่อไม่ให้ความคืบหน้าสับสน\n3. หากเปลี่ยนลำดับหลังจากชั้นเรียนเปิดสอนแล้ว ควรพิจารณาให้รอบคอบ เพราะครูอาจเตรียมตามลำดับเดิมไปแล้ว การจัดลำดับบทเรียนที่ถูกต้องช่วยให้ผู้ปกครองติดตามเส้นทางการเรียนของลูกได้ชัดเจนขึ้นในแอป\n\n### ตรวจเร็ว\n\n- เปิด จัดลำดับบทเรียนในชั้นเรียนใหม่\n- เทียบ \"จัดลำดับบทเรียนในชั้นเรียน\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/courses?lessons=order`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Mengurutkan pelajaran dalam Kelas\n\nUrutan pelajaran menentukan progres pengajaran nyata Kelas, bukan urutan acak berdasarkan tanggal pembuatan.\n\n### Cara mengurutkannya\n1. Ikuti progres belajar yang logis: pengetahuan dasar dulu, materi lanjutan kemudian.\n2. Saat menyisipkan pelajaran di tengah, periksa ulang seluruh urutan agar progresnya tidak kacau.\n3. Jika mengubah urutan setelah Kelas sudah dimulai, pertimbangkan dengan hati-hati karena guru mungkin sudah mempersiapkan berdasarkan urutan lama. Pelajaran yang terurut dengan benar membantu orang tua melacak jalur belajar anak mereka lebih jelas di aplikasi.",
                        "ms": "## Menyusun urutan pelajaran dalam Kelas\n\nSusunan pelajaran menentukan kemajuan pengajaran sebenar Kelas, bukan susunan rawak berdasarkan tarikh dicipta.\n\n### Cara menyusunnya\n1. Ikut kemajuan pembelajaran yang logik: pengetahuan asas dahulu, bahan lanjutan kemudian.\n2. Apabila menyisipkan pelajaran di tengah, semak semula keseluruhan susunan supaya kemajuan tidak bercelaru.\n3. Jika menukar susunan selepas Kelas sudah bermula, pertimbangkan dengan teliti kerana guru mungkin sudah bersedia mengikut susunan lama. Pelajaran yang tersusun dengan betul membantu ibu bapa menjejaki laluan pembelajaran anak mereka dengan lebih jelas dalam aplikasi."
                    },
                    "practicePath": "/admin/courses?lessons=order",
                    "practiceLabel": {
                        "vi": "Sắp lại thứ tự bài học trong một Lớp",
                        "en": "Reorder lessons within a Class",
                        "zh": "重新排列班级中的课节顺序",
                        "th": "จัดลำดับบทเรียนในชั้นเรียนใหม่",
                        "id": "Urutkan ulang pelajaran dalam Kelas",
                        "ms": "Susun semula pelajaran dalam Kelas"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Bài học của Khoá học trung tâm khác bài học Academy ở điểm nào?",
                            "en": "How does a center Course lesson differ from an Academy lesson?",
                            "zh": "中心课程课节与 Academy 课节有何区别？",
                            "th": "บทเรียนของคอร์สในศูนย์ต่างจากบทเรียนของ Academy อย่างไร",
                            "id": "Apa bedanya pelajaran Kursus pusat dengan pelajaran Academy?",
                            "ms": "Apakah perbezaan pelajaran Kursus pusat dengan pelajaran Academy?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Bài học Khoá học dành cho học viên, bài học Academy đào tạo nội bộ nhân viên",
                                    "en": "Course lessons are for students, Academy lessons are internal staff training",
                                    "zh": "课程课节面向学员，Academy 课节是内部员工培训",
                                    "th": "บทเรียนของคอร์สมีไว้สำหรับนักเรียน บทเรียนของ Academy คือการฝึกอบรมพนักงานภายใน",
                                    "id": "Pelajaran Kursus untuk siswa, pelajaran Academy adalah pelatihan internal staf",
                                    "ms": "Pelajaran Kursus untuk pelajar, pelajaran Academy adalah latihan dalaman kakitangan"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Không có khác biệt, cùng một bảng dữ liệu",
                                    "en": "No difference, same data table",
                                    "zh": "没有区别，是同一张数据表",
                                    "th": "ไม่มีความแตกต่าง เป็นตารางข้อมูลเดียวกัน",
                                    "id": "Tidak ada bedanya, tabel data yang sama",
                                    "ms": "Tiada perbezaan, jadual data yang sama"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Bài học Academy dành cho học viên nhỏ tuổi",
                                    "en": "Academy lessons are for young students",
                                    "zh": "Academy 课节面向年幼学员",
                                    "th": "บทเรียนของ Academy มีไว้สำหรับนักเรียนตัวน้อย",
                                    "id": "Pelajaran Academy untuk siswa muda",
                                    "ms": "Pelajaran Academy untuk pelajar muda"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Bài học Khoá học nằm ở academy.moovpark.com",
                                    "en": "Course lessons live on academy.moovpark.com",
                                    "zh": "课程课节位于 academy.moovpark.com",
                                    "th": "บทเรียนของคอร์สอยู่ที่ academy.moovpark.com",
                                    "id": "Pelajaran Kursus berada di academy.moovpark.com",
                                    "ms": "Pelajaran Kursus berada di academy.moovpark.com"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Hai khái niệm hoàn toàn tách biệt: một cho học viên trung tâm, một cho nhân viên MoovPark trên academy.moovpark.com.",
                            "en": "The two concepts are entirely separate: one for center students, one for MoovPark staff on academy.moovpark.com.",
                            "zh": "两个概念完全独立：一个面向中心学员，一个面向 academy.moovpark.com 上的 MoovPark 员工。",
                            "th": "สองแนวคิดนี้แยกจากกันโดยสิ้นเชิง หนึ่งสำหรับนักเรียนของศูนย์ อีกหนึ่งสำหรับพนักงาน MoovPark บน academy.moovpark.com",
                            "id": "Kedua konsep ini sepenuhnya terpisah: satu untuk siswa pusat, satu untuk staf MoovPark di academy.moovpark.com.",
                            "ms": "Kedua-dua konsep ini sepenuhnya berasingan: satu untuk pelajar pusat, satu untuk kakitangan MoovPark di academy.moovpark.com."
                        }
                    },
                    {
                        "question": {
                            "vi": "Nguyên tắc nào đúng khi sắp thứ tự bài học trong Lớp?",
                            "en": "Which principle is correct for ordering lessons within a Class?",
                            "zh": "排列班级课节顺序时哪个原则是正确的？",
                            "th": "หลักการใดถูกต้องในการจัดลำดับบทเรียนในชั้นเรียน",
                            "id": "Prinsip mana yang benar untuk mengurutkan pelajaran dalam Kelas?",
                            "ms": "Prinsip manakah yang betul untuk menyusun pelajaran dalam Kelas?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Sắp theo tiến trình học hợp lý, nền tảng trước nâng cao sau",
                                    "en": "Follow a logical progression, foundation before advanced material",
                                    "zh": "按合理的学习进程排列，基础在前进阶在后",
                                    "th": "จัดตามลำดับการเรียนรู้ที่สมเหตุสมผล พื้นฐานมาก่อนขั้นสูงมาทีหลัง",
                                    "id": "Ikuti progres belajar yang logis, dasar sebelum lanjutan",
                                    "ms": "Ikut kemajuan pembelajaran yang logik, asas sebelum lanjutan"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Sắp theo thứ tự ngày tạo bài học ngẫu nhiên",
                                    "en": "Order randomly by lesson creation date",
                                    "zh": "按创建日期随意排列",
                                    "th": "จัดตามวันที่สร้างบทเรียนแบบสุ่ม",
                                    "id": "Urutkan secara acak berdasarkan tanggal pembuatan pelajaran",
                                    "ms": "Susun secara rawak mengikut tarikh pelajaran dicipta"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Sắp theo bảng chữ cái tên bài học",
                                    "en": "Order alphabetically by lesson name",
                                    "zh": "按课节名称字母顺序排列",
                                    "th": "จัดตามลำดับตัวอักษรของชื่อบทเรียน",
                                    "id": "Urutkan alfabetis berdasarkan nama pelajaran",
                                    "ms": "Susun mengikut abjad nama pelajaran"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Thứ tự không quan trọng vì giáo viên tự sắp lại",
                                    "en": "Order doesn't matter since the teacher rearranges it themselves",
                                    "zh": "顺序不重要，因为教师会自行重新排列",
                                    "th": "ลำดับไม่สำคัญเพราะครูจะจัดใหม่เอง",
                                    "id": "Urutan tidak penting karena guru akan mengatur ulang sendiri",
                                    "ms": "Susunan tidak penting kerana guru akan menyusun semula sendiri"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Thứ tự bài học phản ánh tiến độ giảng dạy thực tế và ảnh hưởng trực tiếp tới trải nghiệm theo dõi của phụ huynh.",
                            "en": "Lesson order reflects the actual teaching progression and directly affects the parent tracking experience.",
                            "zh": "课节顺序反映实际的教学进度，并直接影响家长的跟踪体验。",
                            "th": "ลำดับบทเรียนสะท้อนความคืบหน้าการสอนจริงและส่งผลโดยตรงต่อประสบการณ์การติดตามของผู้ปกครอง",
                            "id": "Susunan pelajaran mencerminkan progres pengajaran nyata dan secara langsung memengaruhi pengalaman pemantauan orang tua.",
                            "ms": "Susunan pelajaran mencerminkan kemajuan pengajaran sebenar dan secara langsung menjejaskan pengalaman pemantauan ibu bapa."
                        }
                    },
                    {
                        "question": {
                            "vi": "Khi nào nên gắn tài liệu ở cấp Khoá học thay vì từng bài học?",
                            "en": "When should materials be attached at the Course level instead of per lesson?",
                            "zh": "什么情况下应该在课程级别而非逐个课节附加资料？",
                            "th": "ควรแนบเอกสารระดับคอร์สแทนแต่ละบทเรียนเมื่อใด",
                            "id": "Kapan materi sebaiknya dilampirkan di tingkat Kursus, bukan per pelajaran?",
                            "ms": "Bilakah bahan perlu dilampirkan di peringkat Kursus dan bukan setiap pelajaran?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Khi tài liệu dùng lại nhiều buổi, ví dụ giáo trình chung",
                                    "en": "When the material is reused across many sessions, e.g. a shared syllabus",
                                    "zh": "当资料在多堂课中重复使用时，例如通用教材",
                                    "th": "เมื่อเอกสารถูกใช้ซ้ำหลายคาบ เช่น หลักสูตรร่วม",
                                    "id": "Saat materi dipakai berulang di banyak sesi, misalnya silabus bersama",
                                    "ms": "Apabila bahan digunakan berulang kali dalam banyak sesi, contohnya silibus bersama"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Khi tài liệu chỉ dùng cho đúng một buổi học duy nhất",
                                    "en": "When the material is only for one single session",
                                    "zh": "当资料仅用于唯一一堂课时",
                                    "th": "เมื่อเอกสารใช้สำหรับคาบเดียวเท่านั้น",
                                    "id": "Saat materi hanya untuk satu sesi tunggal",
                                    "ms": "Apabila bahan hanya untuk satu sesi sahaja"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Không bao giờ nên gắn ở cấp Khoá học",
                                    "en": "It should never be attached at the Course level",
                                    "zh": "绝对不应挂在课程级别",
                                    "th": "ไม่ควรแนบระดับคอร์สเลย",
                                    "id": "Tidak boleh dilampirkan di tingkat Kursus sama sekali",
                                    "ms": "Tidak sekali-kali patut dilampirkan di peringkat Kursus"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Luôn luôn gắn ở cấp Khoá học, không bao giờ gắn theo bài học",
                                    "en": "Always attach at the Course level, never per lesson",
                                    "zh": "始终挂在课程级别，绝不按课节附加",
                                    "th": "แนบระดับคอร์สเสมอ ไม่แนบตามบทเรียนเลย",
                                    "id": "Selalu lampirkan di tingkat Kursus, tidak pernah per pelajaran",
                                    "ms": "Sentiasa lampirkan di peringkat Kursus, tidak pernah mengikut pelajaran"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Tài liệu dùng lại nhiều buổi nên gắn ở Khoá học để tránh lặp lại; tài liệu riêng của buổi thì gắn ở bài học đó.",
                            "en": "Materials reused across sessions should be attached at the Course level to avoid duplication; session-specific materials go on that lesson.",
                            "zh": "多堂课重复使用的资料应挂在课程级别以避免重复；某堂课专属的资料则附加在该课节上。",
                            "th": "เอกสารที่ใช้ซ้ำหลายคาบควรแนบที่ระดับคอร์สเพื่อไม่ให้ซ้ำซ้อน ส่วนเอกสารเฉพาะของคาบนั้นแนบไว้ที่บทเรียนนั้น",
                            "id": "Materi yang dipakai berulang di banyak sesi sebaiknya dilampirkan di tingkat Kursus untuk menghindari duplikasi; materi khusus sesi dilampirkan di pelajaran itu.",
                            "ms": "Bahan yang digunakan berulang kali dalam banyak sesi sebaiknya dilampirkan di peringkat Kursus untuk mengelakkan pertindihan; bahan khusus sesi dilampirkan pada pelajaran itu."
                        }
                    },
                    {
                        "question": {
                            "vi": "Đâu là điều KHÔNG nên làm khi soạn nội dung bài học?",
                            "en": "What should NOT be done when writing lesson content?",
                            "zh": "撰写课节内容时不应该做的是什么？",
                            "th": "ข้อใดที่ไม่ควรทำเมื่อเขียนเนื้อหาบทเรียน",
                            "id": "Apa yang TIDAK boleh dilakukan saat menulis konten pelajaran?",
                            "ms": "Apakah yang TIDAK patut dilakukan semasa menulis kandungan pelajaran?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Viết bài học quá dài khiến giáo viên khó dạy trong một buổi",
                                    "en": "Writing an overly long lesson a teacher can't realistically cover in one session",
                                    "zh": "把课节写得过长，导致教师难以在一堂课内完成",
                                    "th": "เขียนบทเรียนยาวเกินไปจนครูสอนไม่ทันในหนึ่งคาบ",
                                    "id": "Menulis pelajaran yang terlalu panjang sehingga guru sulit mengajarkannya dalam satu sesi",
                                    "ms": "Menulis pelajaran yang terlalu panjang sehingga guru sukar mengajar dalam satu sesi"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Đặt mục tiêu học tập rõ ràng cho từng bài",
                                    "en": "Setting clear learning goals for each lesson",
                                    "zh": "为每节课设定清晰的学习目标",
                                    "th": "ตั้งเป้าหมายการเรียนรู้ที่ชัดเจนสำหรับแต่ละบทเรียน",
                                    "id": "Menetapkan tujuan belajar yang jelas untuk setiap pelajaran",
                                    "ms": "Menetapkan matlamat pembelajaran yang jelas untuk setiap pelajaran"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Đặt tên bài học ngắn gọn đúng chủ đề",
                                    "en": "Giving lessons short names matching the topic",
                                    "zh": "课节命名简洁并契合主题",
                                    "th": "ตั้งชื่อบทเรียนให้กระชับตรงหัวข้อ",
                                    "id": "Memberi nama pelajaran yang singkat sesuai topik",
                                    "ms": "Memberikan nama pelajaran yang ringkas sesuai topik"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Sắp bài học theo tiến trình học tập hợp lý",
                                    "en": "Ordering lessons in a logical learning progression",
                                    "zh": "按合理的学习进程排列课节",
                                    "th": "จัดบทเรียนตามลำดับการเรียนรู้ที่สมเหตุสมผล",
                                    "id": "Mengurutkan pelajaran sesuai progres belajar yang logis",
                                    "ms": "Menyusun pelajaran mengikut kemajuan pembelajaran yang logik"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Bài học quá dài khiến giáo viên khó bám theo trong một buổi thực tế — nên chia nhỏ thành nhiều bài.",
                            "en": "An overly long lesson is hard for a teacher to realistically cover in one session — it should be split into multiple lessons.",
                            "zh": "课节过长会让教师在实际一堂课内难以完成——应拆分为多节课。",
                            "th": "บทเรียนที่ยาวเกินไปทำให้ครูสอนตามไม่ทันในคาบจริง ควรแบ่งเป็นหลายบทเรียน",
                            "id": "Pelajaran yang terlalu panjang sulit dicakup guru secara nyata dalam satu sesi — sebaiknya dipecah menjadi beberapa pelajaran.",
                            "ms": "Pelajaran yang terlalu panjang sukar dilaksanakan guru secara nyata dalam satu sesi — sebaiknya dipecahkan kepada beberapa pelajaran."
                        }
                    },
                    {
                        "question": {
                            "vi": "Bạn đang học bài học Academy hiện tại thuộc về đâu?",
                            "en": "Where does the Academy lesson you are studying right now belong?",
                            "zh": "你现在正在学习的这节 Academy 课节属于哪里？",
                            "th": "บทเรียน Academy ที่คุณกำลังเรียนอยู่ตอนนี้เป็นของอะไร",
                            "id": "Pelajaran Academy yang sedang Anda pelajari sekarang ini milik siapa?",
                            "ms": "Pelajaran Academy yang sedang anda pelajari sekarang ini milik siapa?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Nội dung đào tạo nội bộ trên academy.moovpark.com",
                                    "en": "Internal training content on academy.moovpark.com",
                                    "zh": "academy.moovpark.com 上的内部培训内容",
                                    "th": "เนื้อหาฝึกอบรมภายในบน academy.moovpark.com",
                                    "id": "Konten pelatihan internal di academy.moovpark.com",
                                    "ms": "Kandungan latihan dalaman di academy.moovpark.com"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Bài học của một Lớp trung tâm cho học viên",
                                    "en": "A center Class lesson for students",
                                    "zh": "面向学员的中心班级课节",
                                    "th": "บทเรียนของชั้นเรียนศูนย์สำหรับนักเรียน",
                                    "id": "Pelajaran Kelas pusat untuk siswa",
                                    "ms": "Pelajaran Kelas pusat untuk pelajar"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Tài liệu đính kèm của một Khoá học",
                                    "en": "A material attached to a Course",
                                    "zh": "某课程的附加资料",
                                    "th": "เอกสารแนบของคอร์ส",
                                    "id": "Materi lampiran suatu Kursus",
                                    "ms": "Bahan lampiran suatu Kursus"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Mẫu báo cáo học tập của học viên",
                                    "en": "A student report template",
                                    "zh": "学员的学习报告模板",
                                    "th": "แม่แบบรายงานการเรียนของนักเรียน",
                                    "id": "Templat laporan belajar siswa",
                                    "ms": "Templat laporan pembelajaran pelajar"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Bài học Academy là nội dung đào tạo nhân sự MoovPark, hoàn toàn tách biệt với bài học của Khoá học trung tâm.",
                            "en": "An Academy lesson is MoovPark staff training content, entirely separate from a center Course lesson.",
                            "zh": "Academy 课节是 MoovPark 员工的培训内容，与中心课程课节完全独立。",
                            "th": "บทเรียนของ Academy คือเนื้อหาฝึกอบรมพนักงาน MoovPark แยกจากบทเรียนของคอร์สในศูนย์โดยสิ้นเชิง",
                            "id": "Pelajaran Academy adalah konten pelatihan staf MoovPark, sepenuhnya terpisah dari pelajaran Kursus pusat.",
                            "ms": "Pelajaran Academy ialah kandungan latihan kakitangan MoovPark, sepenuhnya berasingan daripada pelajaran Kursus pusat."
                        }
                    },
                    {
                        "question": {
                            "vi": "Tài liệu đính kèm bài học nên được tải lên qua đâu?",
                            "en": "Where should lesson materials be uploaded through?",
                            "zh": "课节资料应通过哪里上传？",
                            "th": "เอกสารแนบบทเรียนควรอัปโหลดผ่านช่องทางใด",
                            "id": "Melalui mana materi pelajaran seharusnya diunggah?",
                            "ms": "Melalui mana bahan pelajaran sepatutnya dimuat naik?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Endpoint upload chung của hệ thống, không dán link tay từ nơi khác",
                                    "en": "The system's shared upload endpoint, not manually pasted links from elsewhere",
                                    "zh": "系统统一的上传端点，而不是从别处手动粘贴链接",
                                    "th": "ช่องทางอัปโหลดกลางของระบบ ไม่ใช่แปะลิงก์เองจากที่อื่น",
                                    "id": "Endpoint unggah bersama sistem, bukan tautan yang ditempel manual dari tempat lain",
                                    "ms": "Titik akhir muat naik bersama sistem, bukan pautan yang ditampal secara manual dari tempat lain"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Bất kỳ dịch vụ lưu trữ file ngoài nào tuỳ ý học vụ",
                                    "en": "Any external file storage service Academic prefers",
                                    "zh": "学务可自行选用任意外部文件存储服务",
                                    "th": "บริการเก็บไฟล์ภายนอกใดก็ได้ตามที่ฝ่ายวิชาการต้องการ",
                                    "id": "Layanan penyimpanan file eksternal apa pun sesuai keinginan Akademik",
                                    "ms": "Sebarang perkhidmatan penyimpanan fail luaran mengikut pilihan Akademik"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Gửi email cho quản trị viên để họ tải lên hộ",
                                    "en": "Emailing an admin to upload it on their behalf",
                                    "zh": "发邮件给管理员代为上传",
                                    "th": "ส่งอีเมลให้ผู้ดูแลระบบอัปโหลดให้",
                                    "id": "Mengirim email ke admin untuk mengunggahkannya",
                                    "ms": "Menghantar e-mel kepada pentadbir untuk memuat naik bagi pihak"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Không cần tải lên, chỉ mô tả bằng lời trong nội dung bài học",
                                    "en": "No upload needed, just describe it in words within the lesson content",
                                    "zh": "无需上传，只需在课节内容中用文字描述",
                                    "th": "ไม่ต้องอัปโหลด แค่บรรยายด้วยคำพูดในเนื้อหาบทเรียน",
                                    "id": "Tidak perlu diunggah, cukup dijelaskan dengan kata-kata di konten pelajaran",
                                    "ms": "Tidak perlu dimuat naik, hanya diterangkan dengan perkataan dalam kandungan pelajaran"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Tài liệu tải lên đi qua endpoint upload chung của hệ thống để đảm bảo lưu trữ và truy xuất nhất quán, không upload ngoài rồi dán link tay.",
                            "en": "Materials go through the system's shared upload endpoint to ensure consistent storage and retrieval, not uploaded elsewhere and manually linked.",
                            "zh": "资料通过系统统一的上传端点上传，以确保存储和读取的一致性，而不是上传到别处再手动粘贴链接。",
                            "th": "เอกสารต้องผ่านช่องทางอัปโหลดกลางของระบบเพื่อความสม่ำเสมอในการจัดเก็บและเรียกดู ไม่ใช่อัปโหลดที่อื่นแล้วแปะลิงก์เอง",
                            "id": "Materi melewati endpoint unggah bersama sistem untuk memastikan penyimpanan dan pengambilan yang konsisten, bukan diunggah di tempat lain lalu ditautkan manual.",
                            "ms": "Bahan melalui titik akhir muat naik bersama sistem untuk memastikan penyimpanan dan pengambilan yang konsisten, bukan dimuat naik di tempat lain kemudian dipautkan secara manual."
                        }
                    }
                ]
            }
        },
        {
            "slug": "academic-bulk-import-and-report-templates",
            "title": {
                "vi": "Import hàng loạt và mẫu báo cáo",
                "en": "Bulk import and report templates",
                "zh": "批量导入与报告模板",
                "th": "นำเข้าเป็นชุดใหญ่และแม่แบบรายงาน",
                "id": "Impor massal dan templat laporan",
                "ms": "Import pukal dan templat laporan"
            },
            "lessons": [
                {
                    "slug": "academic-bulk-import-overview",
                    "title": {
                        "vi": "Import hàng loạt: 3 sheet nối bằng tên",
                        "en": "Bulk import: 3 sheets joined by name",
                        "zh": "批量导入：3 张表按名称关联",
                        "th": "นำเข้าเป็นชุดใหญ่: เชื่อม 3 ชีตด้วยชื่อ",
                        "id": "Impor massal: 3 sheet dihubungkan berdasarkan nama",
                        "ms": "Import pukal: 3 helaian dihubungkan mengikut nama"
                    },
                    "content": {
                        "vi": "## Import hàng loạt: 3 sheet nối bằng tên\n\nKhi cần lên dữ liệu nhanh cho một chuỗi mới, học vụ có thể import Excel thay vì tạo tay từng Chương trình, Khoá học, Lớp.\n\n### Cấu trúc file Excel\n1. Sheet \"Chương trình\": danh sách tên Chương trình.\n2. Sheet \"Khoá học\": mỗi dòng ghi tên Khoá học và tên Chương trình chứa nó (nối bằng TÊN, không phải ID).\n3. Sheet \"Lớp\": mỗi dòng ghi tên Lớp và tên Khoá học tương ứng, cộng thêm số buổi, sĩ số. Vì nối bằng tên, phải gõ tên Chương trình/Khoá học GIỐNG HỆT giữa các sheet — sai một ký tự (thừa khoảng trắng, viết hoa khác) sẽ khiến dòng đó không khớp được vào cây.",
                        "en": "## Bulk import: 3 sheets joined by name\n\nWhen data for a new chain needs to go in fast, Academic can bulk-import via Excel instead of manually creating each Program, Course, and Class.\n\n### Excel file structure\n1. \"Program\" sheet: list of Program names.\n2. \"Course\" sheet: each row has a Course name and the Program name it belongs to (joined by NAME, not ID).\n3. \"Class\" sheet: each row has a Class name and its corresponding Course name, plus session count and capacity. Because the join is by name, the Program/Course name must be typed EXACTLY the same across sheets — a single character mismatch (extra space, different capitalization) will make that row fail to match into the tree.",
                        "zh": "## 批量导入：3 张表按名称关联\n\n当需要为新连锁快速录入数据时，学务可以通过 Excel 批量导入，而不是逐一手动创建项目、课程、班级。### Excel 文件结构\n1. “项目”表：项目名称列表。2. “课程”表：每行填写课程名称及其所属的项目名称（按名称而非 ID 关联）。3. “班级”表：每行填写班级名称及对应的课程名称，加上课次数和名额。 由于是按名称关联，各表中的项目/课程名称必须完全一致——哪怕差一个字符（多个空格、大小写不同）都会导致该行无法匹配到学术树中。\n\n### 运营备注\n\n批量导入：3 张表按名称关联\n\n### 快速检查\n\n- 打开 下载学术树导入 Excel 模板。\n- 将「批量导入：3 张表按名称关联」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/programs?import=overview`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## นำเข้าเป็นชุดใหญ่: เชื่อม 3 ชีตด้วยชื่อ\n\nเมื่อต้องใส่ข้อมูลให้เครือใหม่อย่างรวดเร็ว ฝ่ายวิชาการสามารถนำเข้า Excel แทนการสร้างแต่ละโปรแกรม คอร์ส ชั้นเรียนด้วยมือ\n\n### โครงสร้างไฟล์ Excel\n1. ชีต \"โปรแกรม\": รายชื่อโปรแกรม\n2. ชีต \"คอร์ส\": แต่ละแถวระบุชื่อคอร์สและชื่อโปรแกรมที่สังกัด (เชื่อมด้วยชื่อ ไม่ใช่ ID)\n3. ชีต \"ชั้นเรียน\": แต่ละแถวระบุชื่อชั้นเรียนและชื่อคอร์สที่สอดคล้อง พร้อมจำนวนคาบและจำนวนที่นั่ง เนื่องจากเชื่อมด้วยชื่อ ชื่อโปรแกรม/คอร์สต้องพิมพ์ให้ตรงกันทุกตัวอักษรระหว่างชีต ผิดแม้แต่ตัวเดียว (เว้นวรรคเกิน ตัวพิมพ์ใหญ่เล็กต่างกัน) จะทำให้แถวนั้นจับคู่เข้าโครงสร้างไม่ได้\n\n### ตรวจเร็ว\n\n- เปิด ดาวน์โหลดแม่แบบ Excel นำเข้าโครงสร้างวิชาการ\n- เทียบ \"นำเข้าเป็นชุดใหญ่: เชื่อม 3 ชีตด้วยชื่อ\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/programs?import=overview`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Impor massal: 3 sheet dihubungkan berdasarkan nama\n\nSaat data untuk rantai baru perlu masuk cepat, Akademik dapat mengimpor Excel alih-alih membuat setiap Program, Kursus, Kelas secara manual.\n\n### Struktur file Excel\n1. Sheet \"Program\": daftar nama Program.\n2. Sheet \"Kursus\": setiap baris berisi nama Kursus dan nama Program tempatnya bernaung (dihubungkan berdasarkan NAMA, bukan ID).\n3. Sheet \"Kelas\": setiap baris berisi nama Kelas dan nama Kursus terkait, ditambah jumlah sesi dan kapasitas. Karena penghubungnya adalah nama, nama Program/Kursus harus diketik PERSIS SAMA di semua sheet — satu karakter berbeda (spasi ekstra, huruf besar/kecil berbeda) akan membuat baris itu gagal cocok ke pohon.",
                        "ms": "## Import pukal: 3 helaian dihubungkan mengikut nama\n\nApabila data untuk rantaian baharu perlu dimasukkan dengan cepat, Akademik boleh mengimport Excel dan bukannya mencipta setiap Program, Kursus, Kelas secara manual.\n\n### Struktur fail Excel\n1. Helaian \"Program\": senarai nama Program.\n2. Helaian \"Kursus\": setiap baris mengandungi nama Kursus dan nama Program yang menempatinya (dihubungkan mengikut NAMA, bukan ID).\n3. Helaian \"Kelas\": setiap baris mengandungi nama Kelas dan nama Kursus berkaitan, ditambah bilangan sesi dan kapasiti. Kerana penghubungnya adalah nama, nama Program/Kursus mesti ditaip TEPAT SAMA merentasi helaian — satu aksara berbeza (ruang tambahan, huruf besar/kecil berbeza) akan menyebabkan baris itu gagal sepadan ke dalam pokok."
                    },
                    "practicePath": "/admin/programs?import=overview",
                    "practiceLabel": {
                        "vi": "Tải mẫu Excel import cây học thuật",
                        "en": "Download the academic tree import Excel template",
                        "zh": "下载学术树导入 Excel 模板",
                        "th": "ดาวน์โหลดแม่แบบ Excel นำเข้าโครงสร้างวิชาการ",
                        "id": "Unduh templat Excel impor pohon akademik",
                        "ms": "Muat turun templat Excel import pokok akademik"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-bulk-import-preview-commit",
                    "title": {
                        "vi": "Xem trước và commit dữ liệu import",
                        "en": "Previewing and committing import data",
                        "zh": "预览与提交导入数据",
                        "th": "ดูตัวอย่างและยืนยันข้อมูลนำเข้า",
                        "id": "Meninjau dan mengonfirmasi data impor",
                        "ms": "Meninjau dan mengesahkan data import"
                    },
                    "content": {
                        "vi": "## Xem trước và commit dữ liệu import\n\nImport chạy theo 2 pha: xem trước (preview) rồi mới commit thật vào cơ sở dữ liệu.\n\n### Quy trình 2 pha\n1. Tải file lên, hệ thống đọc và hiển thị bản xem trước: dòng nào hợp lệ, dòng nào lỗi (thiếu tên Chương trình khớp, thiếu số buổi...).\n2. Sửa file gốc nếu có lỗi, tải lại cho tới khi bản xem trước sạch.\n3. Bấm commit — lúc này dữ liệu mới thực sự ghi vào Chương trình/Khoá học/Lớp. Không commit khi bản xem trước còn lỗi — dòng lỗi sẽ bị bỏ qua nhưng có thể tạo cây học thuật không đầy đủ như ý muốn.\n\n### Cách kiểm tra nhanh\n\n- Mở Xem trước và commit một file import mẫu.\n- Đối chiếu bài \"Xem trước và commit dữ liệu import\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/classes?import=preview-commit`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Previewing and committing import data\n\nImport runs in two phases: preview first, then a real commit into the database.\n\n### The two-phase process\n1. Upload the file; the system reads it and shows a preview: which rows are valid, which have errors (missing matching Program name, missing session count...).\n2. Fix the original file if there are errors, and re-upload until the preview is clean.\n3. Click commit — only then does the data actually get written into Programs/Courses/Classes. Don't commit while the preview still has errors — error rows get skipped, but this can leave the academic tree incomplete in ways you didn't intend.",
                        "zh": "## 预览与提交导入数据\n\n导入分两个阶段进行：先预览，再真正提交到数据库。### 两阶段流程\n1. 上传文件后，系统读取并显示预览：哪些行有效，哪些行有错误（找不到匹配的项目名称、缺少课次数等）。2. 若有错误则修改原文件，重新上传，直到预览无误。3. 点击提交——此时数据才真正写入项目/课程/班级。 预览仍有错误时不要提交——错误行会被跳过，但可能导致学术树不完整，不符合预期。\n\n### 运营备注\n\n预览与提交导入数据\n\n### 快速检查\n\n- 打开 预览并提交一个示例导入文件。\n- 将「预览与提交导入数据」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/classes?import=preview-commit`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ดูตัวอย่างและยืนยันข้อมูลนำเข้า\n\nการนำเข้าทำงานเป็น 2 ขั้นตอน: ดูตัวอย่างก่อน แล้วจึงยืนยันจริงลงฐานข้อมูล\n\n### กระบวนการ 2 ขั้นตอน\n1. อัปโหลดไฟล์ ระบบจะอ่านและแสดงตัวอย่าง แถวไหนถูกต้อง แถวไหนมีข้อผิดพลาด (หาชื่อโปรแกรมที่ตรงกันไม่เจอ ขาดจำนวนคาบ ฯลฯ)\n2. แก้ไขไฟล์ต้นฉบับหากมีข้อผิดพลาด อัปโหลดใหม่จนกว่าตัวอย่างจะไม่มีปัญหา\n3. กดยืนยัน ตอนนี้ข้อมูลจะถูกบันทึกจริงลงในโปรแกรม/คอร์ส/ชั้นเรียน อย่ายืนยันขณะที่ตัวอย่างยังมีข้อผิดพลาด แถวที่ผิดจะถูกข้าม แต่อาจทำให้โครงสร้างวิชาการไม่สมบูรณ์ตามที่ตั้งใจ\n\n### ตรวจเร็ว\n\n- เปิด ดูตัวอย่างและยืนยันไฟล์นำเข้าตัวอย่าง\n- เทียบ \"ดูตัวอย่างและยืนยันข้อมูลนำเข้า\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/classes?import=preview-commit`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Meninjau dan mengonfirmasi data impor\n\nImpor berjalan dalam dua fase: pratinjau terlebih dahulu, lalu commit sungguhan ke basis data.\n\n### Proses dua fase\n1. Unggah file; sistem membaca dan menampilkan pratinjau: baris mana yang valid, baris mana yang bermasalah (nama Program yang cocok tidak ditemukan, jumlah sesi hilang...).\n2. Perbaiki file asli jika ada kesalahan, unggah ulang sampai pratinjau bersih.\n3. Klik commit — barulah data benar-benar ditulis ke Program/Kursus/Kelas. Jangan commit saat pratinjau masih ada kesalahan — baris bermasalah akan dilewati, tetapi ini bisa membuat pohon akademik tidak lengkap sesuai keinginan.",
                        "ms": "## Meninjau dan mengesahkan data import\n\nImport berjalan dalam dua fasa: pratonton dahulu, kemudian commit sebenar ke pangkalan data.\n\n### Proses dua fasa\n1. Muat naik fail; sistem membaca dan memaparkan pratonton: baris mana yang sah, baris mana yang bermasalah (nama Program yang sepadan tidak dijumpai, bilangan sesi tiada...).\n2. Betulkan fail asal jika ada ralat, muat naik semula sehingga pratonton bersih.\n3. Klik commit — barulah data sebenarnya ditulis ke dalam Program/Kursus/Kelas. Jangan commit semasa pratonton masih ada ralat — baris bermasalah akan dilangkau, tetapi ini boleh menyebabkan pokok akademik tidak lengkap seperti yang dikehendaki."
                    },
                    "practicePath": "/admin/classes?import=preview-commit",
                    "practiceLabel": {
                        "vi": "Xem trước và commit một file import mẫu",
                        "en": "Preview and commit a sample import file",
                        "zh": "预览并提交一个示例导入文件",
                        "th": "ดูตัวอย่างและยืนยันไฟล์นำเข้าตัวอย่าง",
                        "id": "Tinjau dan commit file impor contoh",
                        "ms": "Tinjau dan sahkan fail import contoh"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-report-templates-access",
                    "title": {
                        "vi": "Học vụ có thể dựng mẫu báo cáo học tập",
                        "en": "Academic can build learning report templates",
                        "zh": "学务可以构建学习报告模板",
                        "th": "ฝ่ายวิชาการสามารถสร้างแม่แบบรายงานการเรียนได้",
                        "id": "Akademik dapat membangun templat laporan belajar",
                        "ms": "Akademik boleh membina templat laporan pembelajaran"
                    },
                    "content": {
                        "vi": "## Học vụ có thể dựng mẫu báo cáo học tập\n\nMẫu báo cáo (report_templates) không chỉ dành cho trung tâm gốc — học vụ cũng có quyền tạo và chỉnh sửa mẫu báo cáo học tập.\n\n### Ai làm gì\n1. Học vụ dựng cấu trúc mẫu: các mục (section) và tiêu chí (criteria) mà giáo viên sẽ điền khi đánh giá học viên.\n2. Giáo viên chỉ điền kết quả theo mẫu có sẵn, không tự tạo mẫu mới.\n3. Phụ huynh xem báo cáo đã hoàn thành qua ứng dụng gia đình, ở dạng PDF hoặc structured. Việc phân quyền tạo mẫu cho học vụ thay vì chỉ trung tâm gốc giúp mỗi Chương trình có mẫu đánh giá phù hợp với đặc thù riêng.\n\n### Cách kiểm tra nhanh\n\n- Mở Xem danh sách mẫu báo cáo hiện có.\n- Đối chiếu bài \"Học vụ có thể dựng mẫu báo cáo học tập\" với dữ liệu đang hiển thị trong MoovPark.\n- Nếu việc vượt khỏi phạm vi vai trò, ghi chú ngắn và chuyển đúng người xử lý.\n\nGhi chú vận hành: Đường thực hành của bài này là `/admin/reports?templates=access`; dùng màn hình đó để kiểm tra dấu vết, không ghi tắt bằng file ngoài hệ thống.",
                        "en": "## Academic can build learning report templates\n\nReport templates (report_templates) are not only for the root center — Academic also has permission to create and edit learning report templates.\n\n### Who does what\n1. Academic builds the template structure: sections and criteria that teachers will fill in when evaluating students.\n2. Teachers only fill in results using the existing template, they don't create new templates themselves.\n3. Parents view the completed report through the family app, as PDF or structured data. Granting template-creation rights to Academic, not just the root center, lets each Program have an evaluation template suited to its own specifics.",
                        "zh": "## 学务可以构建学习报告模板\n\n报告模板（report_templates）不仅面向根中心——学务也拥有创建和编辑学习报告模板的权限。### 分工\n1. 学务构建模板结构：教师在评估学员时需填写的板块（section）和标准（criteria）。2. 教师只按现有模板填写结果，不自行创建新模板。3. 家长通过家庭端应用以 PDF 或结构化形式查看已完成的报告。 将模板创建权限授予学务而非仅限根中心，让每个项目都能拥有符合自身特点的评估模板。\n\n### 运营备注\n\n学务可以构建学习报告模板\n\n### 快速检查\n\n- 打开 查看现有报告模板列表。\n- 将「学务可以构建学习报告模板」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/reports?templates=access`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## ฝ่ายวิชาการสามารถสร้างแม่แบบรายงานการเรียนได้\n\nแม่แบบรายงาน (report_templates) ไม่ได้มีไว้เฉพาะศูนย์รากเท่านั้น ฝ่ายวิชาการก็มีสิทธิ์สร้างและแก้ไขแม่แบบรายงานการเรียนด้วย\n\n### ใครทำอะไร\n1. ฝ่ายวิชาการสร้างโครงสร้างแม่แบบ: หัวข้อ (section) และเกณฑ์ (criteria) ที่ครูจะกรอกเมื่อประเมินนักเรียน\n2. ครูกรอกผลลัพธ์ตามแม่แบบที่มีอยู่เท่านั้น ไม่สร้างแม่แบบใหม่เอง\n3. ผู้ปกครองดูรายงานที่เสร็จสมบูรณ์ผ่านแอปครอบครัว ในรูปแบบ PDF หรือแบบมีโครงสร้าง การให้สิทธิ์สร้างแม่แบบแก่ฝ่ายวิชาการ ไม่ใช่แค่ศูนย์รากเท่านั้น ช่วยให้แต่ละโปรแกรมมีแม่แบบประเมินที่เหมาะกับลักษณะเฉพาะของตน\n\n### ตรวจเร็ว\n\n- เปิด ดูรายการแม่แบบรายงานที่มีอยู่\n- เทียบ \"ฝ่ายวิชาการสามารถสร้างแม่แบบรายงานการเรียนได้\" กับข้อมูลที่แสดงใน MoovPark\n- หากงานเกิน scope ของ role ให้เขียนโน้ตสั้นและส่งต่อเจ้าของงานที่ถูกต้อง\n\nบันทึกการปฏิบัติงาน: path ฝึกของบทนี้คือ `/admin/reports?templates=access`; ใช้หน้าจอนี้ตรวจ audit trail ไม่จดแทนด้วยไฟล์นอกระบบ",
                        "id": "## Akademik dapat membangun templat laporan belajar\n\nTemplat laporan (report_templates) bukan hanya untuk pusat akar — Akademik juga memiliki izin membuat dan mengedit templat laporan belajar.\n\n### Siapa melakukan apa\n1. Akademik membangun struktur templat: bagian (section) dan kriteria yang akan diisi guru saat mengevaluasi siswa.\n2. Guru hanya mengisi hasil menggunakan templat yang sudah ada, mereka tidak membuat templat baru sendiri.\n3. Orang tua melihat laporan yang sudah selesai lewat aplikasi keluarga, dalam bentuk PDF atau data terstruktur. Memberikan hak pembuatan templat kepada Akademik, bukan hanya pusat akar, memungkinkan setiap Program memiliki templat evaluasi yang sesuai dengan kekhasannya sendiri.",
                        "ms": "## Akademik boleh membina templat laporan pembelajaran\n\nTemplat laporan (report_templates) bukan sahaja untuk pusat akar — Akademik juga mempunyai kebenaran mencipta dan menyunting templat laporan pembelajaran.\n\n### Siapa melakukan apa\n1. Akademik membina struktur templat: bahagian (section) dan kriteria yang akan diisi guru semasa menilai pelajar.\n2. Guru hanya mengisi keputusan menggunakan templat sedia ada, mereka tidak mencipta templat baharu sendiri.\n3. Ibu bapa melihat laporan yang telah lengkap melalui aplikasi keluarga, dalam bentuk PDF atau data berstruktur. Memberikan hak mencipta templat kepada Akademik, bukan hanya pusat akar, membolehkan setiap Program mempunyai templat penilaian yang sesuai dengan ciri khususnya sendiri."
                    },
                    "practicePath": "/admin/reports?templates=access",
                    "practiceLabel": {
                        "vi": "Xem danh sách mẫu báo cáo hiện có",
                        "en": "View the existing report template list",
                        "zh": "查看现有报告模板列表",
                        "th": "ดูรายการแม่แบบรายงานที่มีอยู่",
                        "id": "Lihat daftar templat laporan yang ada",
                        "ms": "Lihat senarai templat laporan sedia ada"
                    },
                    "durationSec": 300
                },
                {
                    "slug": "academic-report-templates-usage",
                    "title": {
                        "vi": "Cấu trúc mẫu báo cáo: section, tiêu chí",
                        "en": "Report template structure: sections and criteria",
                        "zh": "报告模板结构：板块与标准",
                        "th": "โครงสร้างแม่แบบรายงาน: หัวข้อและเกณฑ์",
                        "id": "Struktur templat laporan: bagian dan kriteria",
                        "ms": "Struktur templat laporan: bahagian dan kriteria"
                    },
                    "content": {
                        "vi": "## Cấu trúc mẫu báo cáo: section, tiêu chí\n\nMột mẫu báo cáo học tập gồm nhiều mục (section), mỗi mục chứa nhiều tiêu chí (criteria) để giáo viên chấm hoặc nhận xét.\n\n### Cách dựng mẫu hiệu quả\n1. Chia mục theo khía cạnh đánh giá, ví dụ \"Kỹ năng nghe nói\", \"Thái độ học tập\", \"Bài tập về nhà\".\n2. Mỗi tiêu chí nên có thang đánh giá rõ ràng (ví dụ 1-5 sao hoặc đạt/chưa đạt) để giáo viên điền nhanh, nhất quán.\n3. Có thể thêm branding của trung tâm (logo, màu sắc) để báo cáo PDF chuyên nghiệp khi gửi phụ huynh. Mẫu báo cáo dùng chung hạ tầng render PDF với chứng chỉ (certificate) — cùng cách xử lý font và ảnh, nên khi đổi mẫu cần kiểm tra bản PDF xuất ra có hiển thị đúng không.",
                        "en": "## Report template structure: sections and criteria\n\nA learning report template consists of multiple sections, each containing multiple criteria for a teacher to score or comment on.\n\n### How to build an effective template\n1. Split sections by evaluation aspect, e.g. \"Listening/speaking skills\", \"Learning attitude\", \"Homework\".\n2. Each criterion should have a clear rating scale (e.g. 1-5 stars or pass/not yet) so teachers can fill it in quickly and consistently.\n3. Center branding (logo, colors) can be added for a professional PDF report sent to parents. Report templates share the same PDF rendering infrastructure as certificates — the same font and image handling — so when changing a template, check that the exported PDF still renders correctly.",
                        "zh": "## 报告模板结构：板块与标准\n\n一个学习报告模板包含多个板块（section），每个板块又包含多个供教师打分或评语的标准（criteria）。### 如何构建有效的模板\n1. 按评估维度划分板块，例如“听说技能”“学习态度”“家庭作业”。2. 每个标准应有清晰的评分尺度（例如 1-5 星或及格/未及格），方便教师快速、一致地填写。3. 可以加入中心品牌元素（logo、色彩），使发送给家长的 PDF 报告更专业。 报告模板与证书（certificate）共用同一套 PDF 渲染基础设施——相同的字体和图片处理方式——因此更改模板后，需检查导出的 PDF 是否仍正确显示。\n\n### 运营备注\n\n报告模板结构：板块与标准\n\n### 快速检查\n\n- 打开 构建一个包含 2 个板块的新报告模板。\n- 将「报告模板结构：板块与标准」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/reports?templates=builder`；请在该页面检查痕迹，不要用外部文件替代。",
                        "th": "## โครงสร้างแม่แบบรายงาน: หัวข้อและเกณฑ์\n\nแม่แบบรายงานการเรียนหนึ่งชุดประกอบด้วยหลายหัวข้อ (section) แต่ละหัวข้อมีหลายเกณฑ์ (criteria) ให้ครูให้คะแนนหรือแสดงความคิดเห็น\n\n### วิธีสร้างแม่แบบที่มีประสิทธิภาพ\n1. แบ่งหัวข้อตามมิติการประเมิน เช่น \"ทักษะฟังพูด\" \"ทัศนคติการเรียน\" \"การบ้าน\"\n2. แต่ละเกณฑ์ควรมีมาตรวัดที่ชัดเจน (เช่น 1-5 ดาวหรือผ่าน/ยังไม่ผ่าน) เพื่อให้ครูกรอกได้เร็วและสม่ำเสมอ\n3. สามารถเพิ่มแบรนด์ของศูนย์ (โลโก้ สี) เพื่อให้รายงาน PDF ที่ส่งผู้ปกครองดูเป็นมืออาชีพ แม่แบบรายงานใช้โครงสร้างพื้นฐานการเรนเดอร์ PDF ร่วมกับใบรับรอง (certificate) วิธีจัดการฟอนต์และรูปภาพเดียวกัน ดังนั้นเมื่อเปลี่ยนแม่แบบต้องตรวจสอบว่าไฟล์ PDF ที่ส่งออกยังแสดงผลถูกต้องหรือไม่",
                        "id": "## Struktur templat laporan: bagian dan kriteria\n\nTemplat laporan belajar terdiri dari beberapa bagian, masing-masing berisi beberapa kriteria untuk dinilai atau dikomentari guru.\n\n### Cara membangun templat yang efektif\n1. Bagi bagian menurut aspek evaluasi, misalnya \"Keterampilan mendengar-berbicara\", \"Sikap belajar\", \"Pekerjaan rumah\".\n2. Setiap kriteria sebaiknya memiliki skala penilaian yang jelas (misalnya 1-5 bintang atau lulus/belum) agar guru dapat mengisinya dengan cepat dan konsisten.\n3. Branding pusat (logo, warna) dapat ditambahkan agar laporan PDF yang dikirim ke orang tua terlihat profesional. Templat laporan berbagi infrastruktur rendering PDF yang sama dengan sertifikat — penanganan font dan gambar yang sama — jadi saat mengubah templat, periksa apakah PDF hasil ekspor masih tampil dengan benar.",
                        "ms": "## Struktur templat laporan: bahagian dan kriteria\n\nTemplat laporan pembelajaran terdiri daripada beberapa bahagian, setiap satu mengandungi beberapa kriteria untuk dinilai atau diberi ulasan oleh guru.\n\n### Cara membina templat yang berkesan\n1. Bahagikan mengikut aspek penilaian, contohnya \"Kemahiran mendengar-bertutur\", \"Sikap pembelajaran\", \"Kerja rumah\".\n2. Setiap kriteria sebaiknya mempunyai skala penilaian yang jelas (contohnya 1-5 bintang atau lulus/belum) supaya guru boleh mengisinya dengan cepat dan konsisten.\n3. Jenama pusat (logo, warna) boleh ditambah supaya laporan PDF yang dihantar kepada ibu bapa kelihatan profesional. Templat laporan berkongsi infrastruktur pemaparan PDF yang sama dengan sijil (certificate) — pengendalian fon dan imej yang sama — jadi apabila menukar templat, semak sama ada PDF yang dieksport masih dipaparkan dengan betul."
                    },
                    "practicePath": "/admin/reports?templates=builder",
                    "practiceLabel": {
                        "vi": "Dựng một mẫu báo cáo mới với 2 mục",
                        "en": "Build a new report template with 2 sections",
                        "zh": "构建一个包含 2 个板块的新报告模板",
                        "th": "สร้างแม่แบบรายงานใหม่ที่มี 2 หัวข้อ",
                        "id": "Bangun templat laporan baru dengan 2 bagian",
                        "ms": "Bina templat laporan baharu dengan 2 bahagian"
                    },
                    "durationSec": 300
                }
            ],
            "quiz": {
                "questions": [
                    {
                        "question": {
                            "vi": "Trong file Excel import cây học thuật, 3 sheet được nối với nhau bằng gì?",
                            "en": "In the academic tree import Excel file, how are the 3 sheets joined?",
                            "zh": "在学术树导入 Excel 文件中，3 张表是通过什么关联的？",
                            "th": "ในไฟล์ Excel นำเข้าโครงสร้างวิชาการ 3 ชีตเชื่อมกันด้วยอะไร",
                            "id": "Dalam file Excel impor pohon akademik, bagaimana 3 sheet dihubungkan?",
                            "ms": "Dalam fail Excel import pokok akademik, bagaimanakah 3 helaian dihubungkan?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Bằng TÊN (Program/Course), không phải ID",
                                    "en": "By NAME (Program/Course), not ID",
                                    "zh": "按名称（Program/Course）关联，而非 ID",
                                    "th": "ด้วยชื่อ (Program/Course) ไม่ใช่ ID",
                                    "id": "Berdasarkan NAMA (Program/Course), bukan ID",
                                    "ms": "Mengikut NAMA (Program/Course), bukan ID"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Bằng ID số tự tăng của database",
                                    "en": "By the database's auto-increment ID",
                                    "zh": "按数据库的自增 ID 关联",
                                    "th": "ด้วย ID ตัวเลขที่เพิ่มอัตโนมัติของฐานข้อมูล",
                                    "id": "Berdasarkan ID auto-increment basis data",
                                    "ms": "Mengikut ID auto-increment pangkalan data"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Bằng số thứ tự dòng trong file Excel",
                                    "en": "By the row number in the Excel file",
                                    "zh": "按 Excel 文件中的行号关联",
                                    "th": "ด้วยลำดับแถวในไฟล์ Excel",
                                    "id": "Berdasarkan nomor baris dalam file Excel",
                                    "ms": "Mengikut nombor baris dalam fail Excel"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Không cần nối, mỗi sheet độc lập hoàn toàn",
                                    "en": "No joining needed, each sheet is fully independent",
                                    "zh": "无需关联，各表完全独立",
                                    "th": "ไม่ต้องเชื่อม แต่ละชีตแยกอิสระโดยสมบูรณ์",
                                    "id": "Tidak perlu dihubungkan, setiap sheet sepenuhnya independen",
                                    "ms": "Tidak perlu dihubungkan, setiap helaian sepenuhnya bebas"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Sheet Khoá học và Lớp ghi tên Chương trình/Khoá học cha để hệ thống khớp vào đúng cây — vì vậy tên phải khớp tuyệt đối.",
                            "en": "The Course and Class sheets record the parent Program/Course name so the system can match into the correct tree — so names must match exactly.",
                            "zh": "课程表和班级表记录父级项目/课程的名称，以便系统匹配到正确的树结构——因此名称必须完全一致。",
                            "th": "ชีตคอร์สและชั้นเรียนบันทึกชื่อโปรแกรม/คอร์สแม่ เพื่อให้ระบบจับคู่เข้าโครงสร้างที่ถูกต้อง ดังนั้นชื่อต้องตรงกันทุกประการ",
                            "id": "Sheet Kursus dan Kelas mencatat nama Program/Kursus induk agar sistem dapat mencocokkan ke pohon yang benar — jadi nama harus cocok persis.",
                            "ms": "Helaian Kursus dan Kelas merekodkan nama Program/Kursus induk supaya sistem dapat memadankan ke pokok yang betul — jadi nama mesti sepadan tepat."
                        }
                    },
                    {
                        "question": {
                            "vi": "Nếu bản xem trước (preview) còn dòng lỗi, nên làm gì?",
                            "en": "If the preview still has error rows, what should be done?",
                            "zh": "若预览中仍有错误行，应该怎么做？",
                            "th": "หากตัวอย่าง (preview) ยังมีแถวที่ผิดพลาด ควรทำอย่างไร",
                            "id": "Jika pratinjau masih memiliki baris bermasalah, apa yang harus dilakukan?",
                            "ms": "Jika pratonton masih mempunyai baris bermasalah, apakah yang perlu dilakukan?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Sửa file gốc và tải lại tới khi bản xem trước sạch, rồi mới commit",
                                    "en": "Fix the original file and re-upload until the preview is clean, then commit",
                                    "zh": "修改原文件并重新上传，直到预览无误后再提交",
                                    "th": "แก้ไขไฟล์ต้นฉบับและอัปโหลดใหม่จนกว่าตัวอย่างจะไม่มีปัญหา แล้วจึงยืนยัน",
                                    "id": "Perbaiki file asli dan unggah ulang sampai pratinjau bersih, baru commit",
                                    "ms": "Betulkan fail asal dan muat naik semula sehingga pratonton bersih, kemudian sahkan"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Commit ngay, dòng lỗi tự sửa sau",
                                    "en": "Commit right away, error rows fix themselves later",
                                    "zh": "立即提交，错误行以后会自动修正",
                                    "th": "ยืนยันทันที แถวผิดพลาดจะแก้ไขเองภายหลัง",
                                    "id": "Commit segera, baris bermasalah akan diperbaiki sendiri nanti",
                                    "ms": "Sahkan segera, baris bermasalah akan dibetulkan sendiri kemudian"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Xoá toàn bộ file và bỏ import",
                                    "en": "Delete the whole file and abandon the import",
                                    "zh": "删除整个文件，放弃导入",
                                    "th": "ลบไฟล์ทั้งหมดและยกเลิกการนำเข้า",
                                    "id": "Hapus seluruh file dan batalkan impor",
                                    "ms": "Padamkan seluruh fail dan batalkan import"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Commit từng dòng đúng một, bỏ qua toàn bộ dòng lỗi mà không kiểm tra lại",
                                    "en": "Commit only the valid rows one by one, skipping error rows without rechecking",
                                    "zh": "逐行只提交正确的数据，跳过所有错误行且不再核查",
                                    "th": "ยืนยันทีละแถวที่ถูกต้อง ข้ามแถวผิดพลาดทั้งหมดโดยไม่ตรวจสอบซ้ำ",
                                    "id": "Commit baris valid satu per satu, melewati semua baris bermasalah tanpa memeriksa ulang",
                                    "ms": "Sahkan baris yang sah satu demi satu, langkau semua baris bermasalah tanpa menyemak semula"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Sửa và tải lại tới khi preview sạch là cách an toàn nhất để tránh cây học thuật bị thiếu dữ liệu ngoài ý muốn.",
                            "en": "Fixing and re-uploading until the preview is clean is the safest way to avoid an unintentionally incomplete academic tree.",
                            "zh": "修改并重新上传直到预览无误，是避免学术树意外缺失数据的最安全方法。",
                            "th": "การแก้ไขและอัปโหลดใหม่จนกว่าตัวอย่างจะไม่มีปัญหาเป็นวิธีที่ปลอดภัยที่สุดเพื่อไม่ให้โครงสร้างวิชาการขาดข้อมูลโดยไม่ตั้งใจ",
                            "id": "Memperbaiki dan mengunggah ulang sampai pratinjau bersih adalah cara paling aman untuk menghindari pohon akademik yang tidak lengkap secara tidak sengaja.",
                            "ms": "Membetulkan dan memuat naik semula sehingga pratonton bersih adalah cara paling selamat untuk mengelakkan pokok akademik tidak lengkap secara tidak sengaja."
                        }
                    },
                    {
                        "question": {
                            "vi": "Học vụ có quyền tạo mẫu báo cáo học tập (report_templates) không?",
                            "en": "Does Academic have permission to create learning report templates (report_templates)?",
                            "zh": "学务是否有权创建学习报告模板（report_templates）？",
                            "th": "ฝ่ายวิชาการมีสิทธิ์สร้างแม่แบบรายงานการเรียน (report_templates) หรือไม่",
                            "id": "Apakah Akademik berwenang membuat templat laporan belajar (report_templates)?",
                            "ms": "Adakah Akademik berkuasa mencipta templat laporan pembelajaran (report_templates)?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Có, không chỉ trung tâm gốc mới có quyền này",
                                    "en": "Yes, this permission is not limited to the root center only",
                                    "zh": "有，此权限不仅限于根中心",
                                    "th": "มี ไม่ได้จำกัดเฉพาะศูนย์รากเท่านั้น",
                                    "id": "Ya, izin ini tidak terbatas hanya untuk pusat akar",
                                    "ms": "Ya, kebenaran ini tidak terhad kepada pusat akar sahaja"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Không, chỉ CENTER/COMPLEX gốc mới tạo được",
                                    "en": "No, only the root CENTER/COMPLEX can create them",
                                    "zh": "不能，只有根 CENTER/COMPLEX 才能创建",
                                    "th": "ไม่ได้ เฉพาะ CENTER/COMPLEX รากเท่านั้นที่สร้างได้",
                                    "id": "Tidak, hanya CENTER/COMPLEX akar yang dapat membuatnya",
                                    "ms": "Tidak, hanya CENTER/COMPLEX akar yang boleh menciptanya"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Chỉ được xem, không được tạo hay sửa",
                                    "en": "Only viewing is allowed, not creating or editing",
                                    "zh": "只能查看，不能创建或编辑",
                                    "th": "ดูได้อย่างเดียว สร้างหรือแก้ไขไม่ได้",
                                    "id": "Hanya dapat melihat, tidak membuat atau mengedit",
                                    "ms": "Hanya boleh melihat, tidak boleh mencipta atau menyunting"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Chỉ TEACHER mới tạo được mẫu báo cáo",
                                    "en": "Only TEACHER can create report templates",
                                    "zh": "只有 TEACHER 才能创建报告模板",
                                    "th": "เฉพาะ TEACHER เท่านั้นที่สร้างแม่แบบรายงานได้",
                                    "id": "Hanya TEACHER yang dapat membuat templat laporan",
                                    "ms": "Hanya TEACHER yang boleh mencipta templat laporan"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "ReportTemplateController cho phép ACADEMIC (cùng CENTER/COMPLEX/PARTNER/RECEPTION/SALES) tạo, sửa mẫu; TEACHER chỉ được GET để đọc khi soạn report.",
                            "en": "ReportTemplateController allows ACADEMIC (along with CENTER/COMPLEX/PARTNER/RECEPTION/SALES) to create and edit templates; TEACHER only gets GET access to read while filling in a report.",
                            "zh": "ReportTemplateController 允许 ACADEMIC（连同 CENTER/COMPLEX/PARTNER/RECEPTION/SALES）创建和编辑模板；TEACHER 仅有 GET 权限用于填写报告时读取。",
                            "th": "ReportTemplateController อนุญาตให้ ACADEMIC (พร้อมกับ CENTER/COMPLEX/PARTNER/RECEPTION/SALES) สร้างและแก้ไขแม่แบบ ส่วน TEACHER มีสิทธิ์ GET เพื่ออ่านตอนกรอกรายงานเท่านั้น",
                            "id": "ReportTemplateController mengizinkan ACADEMIC (bersama CENTER/COMPLEX/PARTNER/RECEPTION/SALES) membuat dan mengedit templat; TEACHER hanya mendapat akses GET untuk membaca saat mengisi laporan.",
                            "ms": "ReportTemplateController membenarkan ACADEMIC (bersama CENTER/COMPLEX/PARTNER/RECEPTION/SALES) mencipta dan menyunting templat; TEACHER hanya mendapat akses GET untuk membaca semasa mengisi laporan."
                        }
                    },
                    {
                        "question": {
                            "vi": "Một mẫu báo cáo học tập được cấu tạo từ những gì?",
                            "en": "What is a learning report template made up of?",
                            "zh": "学习报告模板由什么构成？",
                            "th": "แม่แบบรายงานการเรียนประกอบด้วยอะไรบ้าง",
                            "id": "Templat laporan belajar terdiri dari apa?",
                            "ms": "Templat laporan pembelajaran terdiri daripada apa?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Nhiều mục (section), mỗi mục có nhiều tiêu chí (criteria)",
                                    "en": "Multiple sections, each with multiple criteria",
                                    "zh": "多个板块（section），每个板块包含多个标准（criteria）",
                                    "th": "หลายหัวข้อ (section) แต่ละหัวข้อมีหลายเกณฑ์ (criteria)",
                                    "id": "Beberapa bagian, masing-masing dengan beberapa kriteria",
                                    "ms": "Beberapa bahagian, setiap satu dengan beberapa kriteria"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Chỉ một đoạn văn nhận xét tự do duy nhất",
                                    "en": "Just a single free-text comment paragraph",
                                    "zh": "只有一段自由文本评语",
                                    "th": "มีแค่ย่อหน้าความเห็นแบบอิสระย่อหน้าเดียว",
                                    "id": "Hanya satu paragraf komentar bebas",
                                    "ms": "Hanya satu perenggan ulasan bebas"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Danh sách điểm số môn học như học bạ phổ thông",
                                    "en": "A list of subject scores like a school transcript",
                                    "zh": "像学校成绩单一样的科目分数列表",
                                    "th": "รายการคะแนนวิชาแบบสมุดพกโรงเรียนทั่วไป",
                                    "id": "Daftar nilai mata pelajaran seperti rapor sekolah",
                                    "ms": "Senarai markah mata pelajaran seperti buku rekod sekolah"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Chỉ ảnh và video của học viên trong lớp",
                                    "en": "Only photos and videos of students in class",
                                    "zh": "只有学员在课堂中的照片和视频",
                                    "th": "เฉพาะรูปภาพและวิดีโอของนักเรียนในชั้นเรียนเท่านั้น",
                                    "id": "Hanya foto dan video siswa di kelas",
                                    "ms": "Hanya foto dan video pelajar dalam kelas"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Cấu trúc structured gồm section + criteria giúp giáo viên chấm nhất quán và hệ thống render PDF/structured đúng khuôn.",
                            "en": "A structured layout of sections + criteria helps teachers score consistently and lets the system render PDF/structured output correctly.",
                            "zh": "由板块+标准组成的结构化布局，有助于教师评分一致，并让系统正确渲染 PDF/结构化输出。",
                            "th": "โครงสร้างแบบมีหัวข้อ + เกณฑ์ ช่วยให้ครูให้คะแนนสม่ำเสมอ และให้ระบบเรนเดอร์ PDF/โครงสร้างได้ถูกต้อง",
                            "id": "Struktur bagian + kriteria membantu guru menilai secara konsisten dan memungkinkan sistem merender PDF/terstruktur dengan benar.",
                            "ms": "Struktur bahagian + kriteria membantu guru menilai secara konsisten dan membolehkan sistem memaparkan PDF/berstruktur dengan betul."
                        }
                    },
                    {
                        "question": {
                            "vi": "Mẫu báo cáo học tập dùng chung hạ tầng render PDF với gì?",
                            "en": "What does the report template share PDF rendering infrastructure with?",
                            "zh": "报告模板与什么共用 PDF 渲染基础设施？",
                            "th": "แม่แบบรายงานการเรียนใช้โครงสร้างพื้นฐานเรนเดอร์ PDF ร่วมกับอะไร",
                            "id": "Templat laporan berbagi infrastruktur rendering PDF dengan apa?",
                            "ms": "Templat laporan berkongsi infrastruktur pemaparan PDF dengan apa?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "Chứng chỉ (certificate)",
                                    "en": "Certificates (certificate)",
                                    "zh": "证书（certificate）",
                                    "th": "ใบรับรอง (certificate)",
                                    "id": "Sertifikat (certificate)",
                                    "ms": "Sijil (certificate)"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
                                "text": {
                                    "vi": "Hoá đơn subscription",
                                    "en": "Subscription invoices",
                                    "zh": "订阅套餐发票",
                                    "th": "ใบแจ้งหนี้แพ็กเกจสมาชิก",
                                    "id": "Faktur langganan",
                                    "ms": "Invois langganan"
                                },
                                "correct": false
                            },
                            {
                                "key": "c",
                                "text": {
                                    "vi": "Bảng lương nhân viên",
                                    "en": "Staff payroll",
                                    "zh": "员工薪资",
                                    "th": "เงินเดือนพนักงาน",
                                    "id": "Penggajian staf",
                                    "ms": "Penggajian kakitangan"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "Trang tuyển sinh công khai",
                                    "en": "The public enrollment page",
                                    "zh": "公开招生页面",
                                    "th": "หน้าสมัครเรียนสาธารณะ",
                                    "id": "Halaman pendaftaran publik",
                                    "ms": "Halaman pendaftaran awam"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Report template và Certificate builder dùng chung cách xử lý font (DejaVu Sans) và resolveImageSrc khi render PDF.",
                            "en": "The report template and certificate builder share the same font handling (DejaVu Sans) and resolveImageSrc when rendering PDF.",
                            "zh": "报告模板与证书构建器在渲染 PDF 时共用相同的字体处理（DejaVu Sans）和 resolveImageSrc。",
                            "th": "แม่แบบรายงานและตัวสร้างใบรับรองใช้วิธีจัดการฟอนต์ (DejaVu Sans) และ resolveImageSrc เดียวกันตอนเรนเดอร์ PDF",
                            "id": "Templat laporan dan pembuat sertifikat berbagi penanganan font yang sama (DejaVu Sans) dan resolveImageSrc saat merender PDF.",
                            "ms": "Templat laporan dan pembina sijil berkongsi pengendalian fon yang sama (DejaVu Sans) dan resolveImageSrc semasa memaparkan PDF."
                        }
                    },
                    {
                        "question": {
                            "vi": "Vai trò nào chỉ được ĐỌC mẫu báo cáo (GET) để soạn kết quả, không được tạo mẫu mới?",
                            "en": "Which role can only READ report templates (GET) to fill in results, not create new templates?",
                            "zh": "哪个角色只能读取（GET）报告模板以填写结果，不能创建新模板？",
                            "th": "บทบาทใดที่อ่านแม่แบบรายงานได้อย่างเดียว (GET) เพื่อกรอกผลลัพธ์ ไม่สามารถสร้างแม่แบบใหม่ได้",
                            "id": "Peran mana yang hanya dapat MEMBACA templat laporan (GET) untuk mengisi hasil, tidak dapat membuat templat baru?",
                            "ms": "Peranan manakah yang hanya boleh MEMBACA templat laporan (GET) untuk mengisi keputusan, tidak boleh mencipta templat baharu?"
                        },
                        "options": [
                            {
                                "key": "a",
                                "text": {
                                    "vi": "TEACHER",
                                    "en": "TEACHER",
                                    "zh": "TEACHER",
                                    "th": "TEACHER",
                                    "id": "TEACHER",
                                    "ms": "TEACHER"
                                },
                                "correct": true
                            },
                            {
                                "key": "b",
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
                                "key": "c",
                                "text": {
                                    "vi": "CENTER",
                                    "en": "CENTER",
                                    "zh": "CENTER",
                                    "th": "CENTER",
                                    "id": "CENTER",
                                    "ms": "CENTER"
                                },
                                "correct": false
                            },
                            {
                                "key": "d",
                                "text": {
                                    "vi": "COMPLEX",
                                    "en": "COMPLEX",
                                    "zh": "COMPLEX",
                                    "th": "COMPLEX",
                                    "id": "COMPLEX",
                                    "ms": "COMPLEX"
                                },
                                "correct": false
                            }
                        ],
                        "explanation": {
                            "vi": "Comment trong ReportTemplateController ghi rõ: GET mở cho TEACHER (teacher-web đọc để soạn report), còn mutation builder chỉ dành cho staff như ACADEMIC.",
                            "en": "A comment in ReportTemplateController states clearly: GET is open to TEACHER (teacher-web reads it to fill in reports), while the mutation builder is only for staff like ACADEMIC.",
                            "zh": "ReportTemplateController 中的注释明确说明：GET 对 TEACHER 开放（teacher-web 读取以填写报告），而变更构建器仅限 ACADEMIC 等员工角色使用。",
                            "th": "คอมเมนต์ใน ReportTemplateController ระบุชัดเจนว่า GET เปิดให้ TEACHER (teacher-web อ่านเพื่อกรอกรายงาน) ส่วนตัวสร้างที่แก้ไขข้อมูลมีไว้สำหรับพนักงานอย่าง ACADEMIC เท่านั้น",
                            "id": "Komentar di ReportTemplateController menyatakan dengan jelas: GET terbuka untuk TEACHER (teacher-web membacanya untuk mengisi laporan), sedangkan pembuat mutasi hanya untuk staf seperti ACADEMIC.",
                            "ms": "Komen dalam ReportTemplateController menyatakan dengan jelas: GET terbuka untuk TEACHER (teacher-web membacanya untuk mengisi laporan), manakala pembina mutasi hanya untuk kakitangan seperti ACADEMIC."
                        }
                    }
                ]
            }
        }
    ]
};
