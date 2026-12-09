export default {
  "role": "OPERATIONS",
  "audienceRoles": [
    "CENTER",
    "COMPLEX"
  ],
  "accessMode": "ROLE_LOCKED",
  "slug": "moovpark-operations-academy",
  "level": "BEGINNER",
  "sortOrder": 10,
  "title": {
    "vi": "Quản lý & vận hành MoovPark",
    "en": "MoovPark Management & Operations",
    "zh": "MoovPark 管理与运营",
    "th": "การบริหารและดำเนินงาน MoovPark",
    "id": "Manajemen & Operasional MoovPark",
    "ms": "Pengurusan & Operasi MoovPark",
    "fr": "MoovPark Gestion et exploitation",
    "es": "MoovPark Gestión y Operación"
  },
  "summary": {
    "vi": "Một lộ trình chung cho chủ Center Pro, Center Hyper Licensing và Complex; bài ngoài gói hoặc role được hiển thị ở trạng thái khóa.",
    "en": "One shared path for Center Pro, Center Hyper Licensing, and Complex owners, with unavailable lessons visibly locked.",
    "zh": "面向 Center Pro、Center Hyper Licensing 与 Complex 负责人的统一学习路径，无权限课程会显示为锁定。",
    "th": "เส้นทางการเรียนรู้ร่วมสำหรับ Center Pro, Center Hyper Licensing และเจ้าของ Complex โดยบทเรียนที่ไม่มีสิทธิ์จะถูกล็อก",
    "id": "Satu jalur bersama untuk Center Pro, Center Hyper Licensing, dan pemilik Complex; pelajaran tanpa izin ditampilkan terkunci.",
    "ms": "Satu laluan bersama untuk Center Pro, Center Hyper Licensing dan pemilik Complex; pelajaran tanpa kebenaran dipaparkan terkunci.",
    "fr": "Un chemin courant pour les propriétaires de Center Pro, Center Hyper Licensing et Complexes ; les postes ou rôles hors emballage sont affichés dans un état verrouillé.",
    "es": "Una ruta común para propietarios de Center Pro, Center Hyper Licensing y complejos; las publicaciones o roles fuera del paquete se muestran en un estado bloqueado."
  },
  "description": {
    "vi": "Course hợp nhất tài liệu vận hành root. Hệ thống tự mở bài theo role CENTER/COMPLEX và planName Professional hoặc Hyper License. Course Partner chi nhánh vẫn giữ riêng như hiện tại.",
    "en": "This course combines root-level operating guides. Lessons open by CENTER or COMPLEX role and Professional or Hyper License plan. The existing branch Partner course remains separate.",
    "zh": "本课程合并根级运营指南，并根据 CENTER/COMPLEX 角色及 Professional 或 Hyper License 套餐开放课程。现有 Partner 分校课程保持独立。",
    "th": "คอร์สนี้รวมคู่มือการดำเนินงานระดับ root และเปิดบทเรียนตามบทบาท CENTER/COMPLEX กับแพ็กเกจ Professional หรือ Hyper License ส่วนคอร์ส Partner สาขายังคงแยกเดิม",
    "id": "Kursus ini menggabungkan panduan operasional root dan membuka pelajaran menurut role CENTER/COMPLEX serta paket Professional atau Hyper License. Kursus Partner cabang tetap terpisah.",
    "ms": "Kursus ini menggabungkan panduan operasi root dan membuka pelajaran mengikut role CENTER/COMPLEX serta pelan Professional atau Hyper License. Kursus Partner cawangan kekal berasingan.",
    "fr": "Le cours consolide la documentation opérationnelle root. Le système s’ouvre selon le rôle CENTER/COMPLEX et planName Professional ou Hyper License. La branche Partenaire de cours reste séparée telle qu’actuelle.",
    "es": "El curso consolida la documentación operativa raíz. El sistema se abre según el rol CENTER/COMPLEX y la licencia planName Professional o Hyper. La rama Course Partner permanece separada tal y como está ahora."
  },
  "chapters": [
    {
      "slug": "chain-model-center-and-branches",
      "title": {
        "vi": "Mô hình chuỗi: trung tâm và chi nhánh",
        "en": "Chain model: center and branches",
        "zh": "连锁模式：总部与分校",
        "th": "โมเดลเครือข่าย: ศูนย์กลางและสาขา",
        "id": "Model rantai: pusat dan cabang",
        "ms": "Model rantaian: pusat dan cawangan",
        "fr": "Modèle de chaîne : central et branche",
        "es": "Modelo de cadena: central y ramal"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "center-root-overview",
          "title": {
            "vi": "Tổng quan chuỗi, hồ sơ trung tâm và màn Lớp học",
            "en": "Chain overview, centre profile, and the Classes menu",
            "zh": "连锁总览、中心资料与班级菜单",
            "th": "ภาพรวมเครือข่าย โปรไฟล์ศูนย์ และเมนูคลาส",
            "id": "Ringkasan rantai, profil pusat, dan menu Kelas",
            "ms": "Gambaran rantaian, profil pusat dan menu Kelas",
            "fr": "Vue d’ensemble, profil du centre et menu Classes",
            "es": "Resumen de la cadena, perfil del centro y menú Clases"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Vì sao bạn không thấy màn Lớp học\n\n### Vì sao bạn không thấy màn Lớp học\n\nTài khoản chủ trung tâm dùng để nhìn và điều phối cả chuỗi. Vì vậy bạn sẽ thấy các nhóm như Chi nhánh, Giáo viên, Học viên, Nhân sự, Báo cáo, Tài chính, Thông báo và Cài đặt. Những việc hằng ngày như mở lớp, xếp lịch, nhận đăng ký hoặc phân công giáo viên thường nằm ở tài khoản chi nhánh.\n\nĐiểm quan trọng là: không thấy menu Lớp học không có nghĩa là tài khoản bị lỗi. MoovPark đang tách hai tầng công việc. Trung tâm giữ dữ liệu gốc, cấp quyền và kiểm soát chất lượng. Chi nhánh xử lý lớp cụ thể: lớp nào học phòng nào, giáo viên nào dạy, học viên nào đăng ký.\n\n#### Khi nào dùng bài này\n\nDùng khi bạn hoặc nhân viên hỏi: \"Sao tài khoản chủ trung tâm không có màn Lớp học?\". Câu trả lời đúng là kiểm lại vai trò đăng nhập trước, sau đó chuyển sang tài khoản chi nhánh nếu cần thao tác lớp.\n\n#### Quy trình thao tác\n\n- Mở trang Tổng quan từ menu chính.\n- Rà menu bên trái để xác định đây là tài khoản chủ trung tâm.\n- Nếu cần mở lớp, vào tài khoản chi nhánh hoặc cấp tài khoản quản lý cho chi nhánh.\n- Không tự tìm đường dẫn lạ để vào màn không thuộc vai trò.\n\n#### Lỗi cần tránh\n\nĐừng tạo lớp ở nơi không đúng vai trò chỉ để làm nhanh. Dữ liệu lớp, đăng ký, lịch học và điểm danh cần nằm đúng chi nhánh để báo cáo sau này không bị lệch.\n\n### Hồ sơ trung tâm và mật khẩu\n\nMàn Cài đặt là nơi khai danh tính của trung tâm: logo, tên trung tâm, số điện thoại, địa chỉ và câu slogan. Nhìn thì nhỏ, nhưng đây là những thông tin đi ra ngoài nhiều nhất. Tên và logo ở đây xuất hiện trên chứng chỉ cấp cho học viên, trên báo cáo học tập gửi phụ huynh và trên trang giới thiệu của trung tâm. Khai sai một lần thì sai trên mọi giấy tờ về sau.\n\nVì vậy nên làm màn này ngay ngày đầu, trước khi mở chi nhánh và trước khi cấp chứng chỉ đầu tiên. Logo nên là file nền trong và đủ nét khi in. Tên trung tâm viết đúng như tên muốn xuất hiện trên chứng chỉ, không viết tắt cho nhanh.\n\nCùng trang còn có phần đổi mật khẩu. Tài khoản chủ trung tâm nhìn được toàn bộ tiền, lương và dữ liệu học viên của cả chuỗi, nên mật khẩu phải khác mật khẩu bạn dùng ở nơi khác và không chia cho nhân viên. Nhân viên cần vào hệ thống thì cấp tài khoản nhân sự riêng theo vai trò.\n\n#### Khi nào dùng bài này\n\nDùng trong ngày đầu tiên nhận tài khoản, và mỗi khi trung tâm đổi tên, đổi logo, đổi số điện thoại hoặc chuyển địa chỉ.\n\n#### Quy trình thao tác\n\n- Mở Cài đặt.\n- Tải logo lên và kiểm ảnh hiển thị đúng.\n- Điền tên trung tâm đúng như tên muốn in trên chứng chỉ.\n- Điền số điện thoại, địa chỉ và slogan.\n- Lưu lại, rồi mở một chứng chỉ hoặc báo cáo mẫu để xem thông tin mới đã lên chưa.\n- Đổi mật khẩu nếu tài khoản vẫn đang dùng mật khẩu được cấp lúc đầu.\n\n#### Lỗi cần tránh\n\nĐừng để tên trung tâm viết tắt hoặc sai dấu, vì tên đó in thẳng lên chứng chỉ của học viên. Đừng chia mật khẩu tài khoản chủ trung tâm cho nhân viên; cấp tài khoản theo vai trò mới là cách đúng.\n\n### Đọc Tổng quan chuỗi\n\nTổng quan là màn xem nhanh mỗi ngày. Với tài khoản chủ trung tâm, các con số thường phản ánh phạm vi toàn chuỗi hoặc phạm vi mà tài khoản đang quản lý, không phải một lớp riêng lẻ. Màn này giúp bạn phát hiện vấn đề sớm: chi nhánh nào ít hoạt động, doanh thu có giảm không, điểm danh có bất thường không.\n\nBạn không nên dùng Tổng quan làm báo cáo cuối cùng. Khi cần số chính thức để họp, tính lương, đối soát tiền hoặc đánh giá chi nhánh, hãy mở màn chi tiết như Báo cáo, Điểm danh, Doanh thu hoặc Hoá đơn.\n\n#### Khi nào dùng bài này\n\nDùng vào đầu ngày hoặc đầu tuần để biết chuỗi đang ổn hay cần kiểm tra sâu. Nếu thấy số tăng giảm bất thường, đừng kết luận ngay; hãy mở màn chi tiết để xem nguồn dữ liệu.\n\n#### Quy trình thao tác\n\n- Mở Tổng quan.\n- Kiểm bộ lọc thời gian nếu màn hình có.\n- Nhìn các nhóm số chính: chi nhánh, học viên, doanh thu, điểm danh hoặc cảnh báo.\n- Chọn một số bất thường rồi mở màn chi tiết liên quan để kiểm.\n\n#### Ví dụ dễ hiểu\n\nNếu doanh thu tăng nhưng điểm danh giảm, có thể trung tâm đang thu tiền tốt nhưng lớp học chưa diễn ra đều. Trường hợp này cần kiểm lịch, điểm danh và lớp đang hoạt động, không chỉ nhìn doanh thu.",
            "en": "## Why you do not see a Classes screen\n\n### Why you do not see a Classes screen\n\nIn MoovPark, the **center-owner** account administers the whole chain, while day-to-day teaching happens at the **branch**. That is why your menu has no Programs, Courses, Classes, Schedule, Registrations, or Teacher Assignment.\n\nYou are not missing a permission. Those screens live in the branch-manager account, because only there can specific questions be answered: who teaches this class, on what session, in which room.\n\n#### What you handle\n\n- Open branches and grant them manager accounts.\n- Keep the shared teacher and student records for the whole chain.\n- Recruit staff.\n- Hold bank accounts, invoices, and the subscription plan.\n- Read consolidated reports across every location.\n- Send notifications, manage Banners and the Moov AI assistant.\n\n#### What the branch handles\n\n- Build programs and courses.\n- Open classes and set the schedule.\n- Accept registrations, confirm payments.\n- Assign teachers to classes.\n- Record attendance session by session.\n\n#### What if the center has only one location\n\nYou still need a branch. A one-location chain is still a chain — create one branch and operate inside it. Do not wait until you open a second location, because data already generated would then need migrating.\n\n#### If you want to do branch work yourself\n\nLog in with that branch's manager account. One person holding two accounts is normal for a small center.\n\n### Center profile and password\n\nThe Settings screen holds your center's identity: logo, center name, phone number, address, and tagline. It looks like a small screen, but this is the information that travels furthest. The name and logo here appear on certificates issued to students, on progress reports sent to parents, and on your public page. Get it wrong once and it is wrong on every document afterwards.\n\nDo this on day one, before opening branches and before issuing the first certificate. Use a transparent-background logo that stays sharp in print. Write the center name exactly as you want it printed on certificates — no shortcuts, no abbreviations.\n\nThe same page holds the password change. The center-owner account can see all money, payroll, and student data across the chain, so its password must differ from passwords you use elsewhere, and must never be shared with staff. Staff who need access get their own role-based accounts.\n\n#### When to use this\n\nOn your first day with the account, and whenever the center changes its name, logo, phone number, or address.\n\n#### Steps\n\n- Open Settings.\n- Upload the logo and check how it renders.\n- Enter the center name exactly as it should appear on certificates.\n- Fill in phone number, address, and tagline.\n- Save, then open a sample certificate or report to confirm the new details came through.\n- Change the password if the account still uses the one issued at signup.\n\n#### Avoid\n\nDo not leave an abbreviated or misspelled center name — it prints straight onto student certificates. Do not share the center-owner password with staff; issuing role-based accounts is the correct route.\n\n### Reading the chain dashboard\n\nEvery figure in the center account is the root center plus every branch under it, added together. Someone standing at a branch only sees their own portion.\n\nThis scope comes from the *login account*, not from a filter on the screen. So there is no way to filter over to another center, and no way for a branch to expand its own view.\n\n#### Investigate unusual numbers in this order\n\n1. Did a newly opened branch pull the average down.\n2. Did a branch stop entering data — a zero usually means nobody entered anything, rarely that there are no students.\n3. Compare revenue against the attendance rate. A long-running gap between these two is a sign of an operational problem.\n\n#### Do not use the dashboard as a report\n\nThe dashboard is for a quick morning glance. When you need numbers for a meeting, open the Reports, Attendance, or Revenue screen — those are the ones that filter by period and by branch.",
            "zh": "## 为什么你看不到\"班级\"菜单\n\n### 为什么你看不到\"班级\"菜单\n\n在 MoovPark 中，**总部账号**管理整条连锁，而日常教学发生在**分校**。这就是为什么你的菜单没有\"项目\"\"课程\"\"班级\"\"课表\"\"报名\"和\"教师分配\"。\n\n不是你缺少权限。这些页面属于分校管理账号，因为只有在那里才能回答具体问题：这个班谁教、哪一节课、在哪个教室。\n\n#### 你负责的事\n\n- 开设分校并授予其管理账号。\n- 维护整条连锁共用的教师和学员档案。\n- 招聘员工。\n- 掌管银行账户、发票和订阅套餐。\n- 查看所有分校的汇总报表。\n- 发送通知，管理 Banner 和 Moov AI 助手。\n\n#### 分校负责的事\n\n- 搭建项目和课程。\n- 开班并排课。\n- 接受报名，确认付款。\n- 为班级分配教师。\n- 逐节课记录考勤。\n\n#### 如果总部只有一个校区\n\n仍需要一个分校。只有一个校区的连锁也是连锁——先建一个分校，再在其中运营。不要等到开第二个校区才建，否则已产生的数据还要迁移。\n\n#### 想亲自做分校的工作\n\n用该分校的管理账号登录。一个人持有两个账号，对小型总部来说很正常。\n\n#### 快速检查\n\n- 打开 打开仪表盘。\n- 将「为什么你看不到\"班级\"菜单」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 中心资料与密码\n\n「设置」页面存放中心的身份信息：标志、中心名称、电话、地址和标语。页面看似简单，但这些信息传播得最远。此处的名称和标志会出现在颁发给学员的证书上、发给家长的学习报告上，以及中心的介绍页上。填错一次，之后所有文件都会跟着错。\n\n因此请在第一天就完成这一步，在开设分校之前、在颁发第一张证书之前。标志建议使用透明背景、打印时依然清晰的文件。中心名称要按照希望印在证书上的样子填写，不要为了省事而缩写。\n\n同一页面还有修改密码。总部账号可以看到整条连锁的全部资金、工资和学员数据，因此密码必须与你在别处使用的密码不同，且绝不可分享给员工。员工需要进入系统时，应按角色单独开设人事账号。\n\n#### 何时使用\n\n拿到账号的第一天，以及中心更名、换标志、换电话或迁址时。\n\n#### 操作步骤\n\n- 打开「设置」。\n- 上传标志并检查显示效果。\n- 按照希望印在证书上的样子填写中心名称。\n- 填写电话、地址和标语。\n- 保存后，打开一份样本证书或报告，确认新信息已生效。\n- 如果账号仍在使用最初发放的密码，请修改密码。\n\n#### 需要避免\n\n不要留下缩写或写错的中心名称，因为它会直接印在学员证书上。不要把总部账号密码分享给员工；按角色开设账号才是正确做法。\n\n### 解读连锁仪表盘\n\n总部账号里的每一个数字，都是总部本身加上其下所有分校的合计。站在分校角度看，只能看到自己那部分。\n\n这个范围取决于*登录账号*，而不是屏幕上的筛选器。因此没有办法筛选查看其他总部，分校也无法自行扩大自己的可视范围。\n\n#### 数字异常时按这个顺序排查\n\n1. 是否有新开的分校拉低了平均值。\n2. 是否有分校停止录入数据——数字为零通常是没人录入，很少是真的没有学员。\n3. 把收入和出勤率放在一起比较。两个指标长期背离，是运营出问题的信号。\n\n#### 不要把仪表盘当报表用\n\n仪表盘用于每天早上快速一览。需要拿数字去开会时，打开报表、考勤或收入页面——只有那里能按周期和分校筛选。\n\n#### 快速检查\n\n- 打开 打开仪表盘。\n- 将「解读连锁仪表盘」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin`；请在该页面检查痕迹，不要用外部文件替代。",
            "th": "## ทำไมคุณไม่เห็นเมนูชั้นเรียน\n\n### ทำไมคุณไม่เห็นเมนูชั้นเรียน\n\nใน MoovPark บัญชี **เจ้าของศูนย์กลาง** บริหารทั้งเครือข่าย ส่วนการสอนประจำวันเกิดขึ้นที่ **สาขา** นี่คือเหตุผลที่เมนูของคุณไม่มีโปรแกรม คอร์ส ชั้นเรียน ตารางเรียน การลงทะเบียน และการมอบหมายครู\n\nไม่ใช่ว่าคุณขาดสิทธิ์ หน้าจอเหล่านั้นอยู่ในบัญชีผู้จัดการสาขา เพราะมีเพียงที่นั่นเท่านั้นที่ตอบคำถามเฉพาะเจาะจงได้ ว่าใครสอนชั้นนี้ คาบไหน ห้องไหน\n\n#### สิ่งที่คุณดูแล\n\n- เปิดสาขาและมอบบัญชีผู้จัดการให้\n- ดูแลข้อมูลครูและนักเรียนที่ใช้ร่วมกันทั้งเครือข่าย\n- สรรหาพนักงาน\n- ถือบัญชีธนาคาร ใบแจ้งหนี้ และแพ็กเกจสมาชิก\n- อ่านรายงานสรุปรวมของทุกสาขา\n- ส่งการแจ้งเตือน จัดการแบนเนอร์และผู้ช่วย Moov AI\n\n#### สิ่งที่สาขาดูแล\n\n- สร้างโปรแกรมและคอร์ส\n- เปิดชั้นเรียนและจัดตาราง\n- รับการลงทะเบียน ยืนยันการชำระเงิน\n- มอบหมายครูเข้าชั้นเรียน\n- บันทึกการเข้าเรียนในแต่ละคาบ\n\n#### ถ้าศูนย์กลางมีเพียงสาขาเดียว\n\nก็ยังต้องมีสาขาอยู่ดี เครือข่ายที่มีจุดเดียวก็ยังเป็นเครือข่าย — สร้างสาขาหนึ่งแล้วดำเนินงานภายในนั้น อย่ารอจนเปิดสาขาที่สองค่อยสร้าง เพราะข้อมูลที่เกิดขึ้นแล้วจะต้องย้าย\n\n#### ถ้าคุณอยากทำงานของสาขาเอง\n\nล็อกอินด้วยบัญชีผู้จัดการของสาขานั้น คนคนเดียวถือสองบัญชีเป็นเรื่องปกติสำหรับศูนย์ขนาดเล็ก\n\n### ข้อมูลศูนย์และรหัสผ่าน\n\nหน้าจอตั้งค่าคือที่เก็บอัตลักษณ์ของศูนย์ ได้แก่ โลโก้ ชื่อศูนย์ เบอร์โทร ที่อยู่ และสโลแกน หน้าจอดูเรียบง่ายแต่ข้อมูลเหล่านี้เดินทางไปไกลที่สุด ชื่อและโลโก้ตรงนี้จะปรากฏบนใบรับรองที่ออกให้นักเรียน บนรายงานการเรียนที่ส่งถึงผู้ปกครอง และบนหน้าแนะนำศูนย์ กรอกผิดครั้งเดียวก็ผิดในเอกสารทุกฉบับต่อจากนั้น\n\nจึงควรทำหน้านี้ตั้งแต่วันแรก ก่อนเปิดสาขาและก่อนออกใบรับรองใบแรก โลโก้ควรเป็นไฟล์พื้นหลังโปร่งใสและคมชัดเมื่อพิมพ์ ชื่อศูนย์ให้เขียนตรงตามที่ต้องการให้ปรากฏบนใบรับรอง ไม่ควรย่อเพื่อความรวดเร็ว\n\nหน้าเดียวกันยังมีส่วนเปลี่ยนรหัสผ่าน บัญชีเจ้าของศูนย์มองเห็นเงิน เงินเดือน และข้อมูลนักเรียนของทั้งเครือข่าย รหัสผ่านจึงต้องต่างจากที่ใช้ที่อื่น และห้ามแบ่งให้พนักงาน หากพนักงานต้องเข้าระบบ ให้เปิดบัญชีบุคลากรแยกตามบทบาท\n\n#### ใช้บทเรียนนี้เมื่อใด\n\nในวันแรกที่ได้รับบัญชี และทุกครั้งที่ศูนย์เปลี่ยนชื่อ เปลี่ยนโลโก้ เปลี่ยนเบอร์โทร หรือย้ายที่อยู่\n\n#### ขั้นตอน\n\n- เปิดหน้าตั้งค่า\n- อัปโหลดโลโก้และตรวจการแสดงผล\n- กรอกชื่อศูนย์ให้ตรงกับที่ต้องการพิมพ์บนใบรับรอง\n- กรอกเบอร์โทร ที่อยู่ และสโลแกน\n- บันทึก แล้วเปิดใบรับรองหรือรายงานตัวอย่างเพื่อยืนยันว่าข้อมูลใหม่ขึ้นแล้ว\n- เปลี่ยนรหัสผ่านหากบัญชียังใช้รหัสที่ได้รับตอนแรก\n\n#### สิ่งที่ต้องเลี่ยง\n\nอย่าปล่อยให้ชื่อศูนย์เป็นตัวย่อหรือสะกดผิด เพราะชื่อนั้นจะพิมพ์ลงใบรับรองของนักเรียนโดยตรง อย่าแบ่งรหัสผ่านบัญชีเจ้าของศูนย์ให้พนักงาน การเปิดบัญชีตามบทบาทคือวิธีที่ถูกต้อง\n\n### การอ่านแดชบอร์ดของเครือข่าย\n\nทุกตัวเลขในบัญชีศูนย์กลางคือผลรวมของศูนย์กลางบวกกับทุกสาขาที่อยู่ภายใต้สังกัด คนที่อยู่ที่สาขาจะเห็นเฉพาะส่วนของตัวเองเท่านั้น\n\nขอบเขตนี้มาจาก *บัญชีที่ล็อกอิน* ไม่ใช่จากตัวกรองบนหน้าจอ ดังนั้นจึงไม่มีทางกรองเพื่อดูข้ามไปยังศูนย์กลางอื่น และสาขาก็ไม่สามารถขยายมุมมองของตัวเองได้เช่นกัน\n\n#### เมื่อตัวเลขผิดปกติ ให้ตรวจตามลำดับนี้\n\n1. มีสาขาที่เพิ่งเปิดใหม่ดึงค่าเฉลี่ยลงหรือไม่\n2. มีสาขาที่หยุดกรอกข้อมูลหรือไม่ — เลขศูนย์มักหมายถึงไม่มีใครกรอก ไม่ใช่ไม่มีนักเรียน\n3. เทียบรายได้กับอัตราการเข้าเรียน สองตัวชี้วัดนี้เบี่ยงเบนกันนานเป็นสัญญาณของปัญหาด้านการดำเนินงาน\n\n#### อย่าใช้แดชบอร์ดแทนรายงาน\n\nแดชบอร์ดมีไว้ดูคร่าวๆ ทุกเช้า เมื่อต้องการตัวเลขไปใช้ในที่ประชุม ให้เปิดหน้ารายงาน การเข้าเรียน หรือรายได้ — ที่นั่นเท่านั้นที่กรองตามช่วงเวลาและตามสาขาได้",
            "id": "## Mengapa Anda tidak melihat menu Kelas\n\n### Mengapa Anda tidak melihat menu Kelas\n\nDi MoovPark, akun **pemilik pusat** mengelola seluruh rantai, sedangkan pengajaran sehari-hari berlangsung di **cabang**. Inilah sebabnya menu Anda tidak memiliki Program, Kursus, Kelas, Jadwal, Pendaftaran, dan Penugasan Guru.\n\nAnda bukan kekurangan izin. Layar-layar itu ada di akun manajer cabang, karena hanya di sanalah pertanyaan spesifik bisa dijawab: siapa yang mengajar kelas ini, sesi mana, ruang mana.\n\n#### Yang Anda tangani\n\n- Membuka cabang dan memberikan akun manajer.\n- Menyimpan data guru dan siswa bersama untuk seluruh rantai.\n- Merekrut staf.\n- Memegang rekening bank, faktur, dan paket langganan.\n- Membaca laporan gabungan dari semua lokasi.\n- Mengirim notifikasi, mengelola Banner dan asisten Moov AI.\n\n#### Yang cabang tangani\n\n- Membangun program dan kursus.\n- Membuka kelas dan menyusun jadwal.\n- Menerima pendaftaran, mengonfirmasi pembayaran.\n- Menugaskan guru ke kelas.\n- Mencatat kehadiran per sesi.\n\n#### Bagaimana jika pusat hanya punya satu lokasi\n\nAnda tetap perlu satu cabang. Rantai dengan satu lokasi tetaplah rantai — buat satu cabang lalu operasikan di dalamnya. Jangan menunggu sampai membuka lokasi kedua baru membuatnya, karena data yang sudah ada harus dipindahkan.\n\n#### Jika Anda ingin mengerjakan sendiri tugas cabang\n\nMasuk dengan akun manajer cabang tersebut. Satu orang memegang dua akun adalah hal biasa di pusat berskala kecil.\n\n### Profil pusat dan kata sandi\n\nLayar Pengaturan menyimpan identitas pusat Anda: logo, nama pusat, nomor telepon, alamat, dan slogan. Terlihat sederhana, tetapi inilah informasi yang paling jauh menyebar. Nama dan logo di sini muncul pada sertifikat siswa, pada laporan belajar yang dikirim ke orang tua, dan pada halaman perkenalan pusat. Salah sekali, salah pada semua dokumen berikutnya.\n\nKarena itu kerjakan layar ini pada hari pertama, sebelum membuka cabang dan sebelum menerbitkan sertifikat pertama. Gunakan logo berlatar transparan yang tetap tajam saat dicetak. Tulis nama pusat persis seperti yang ingin tercetak di sertifikat, jangan disingkat demi cepat.\n\nHalaman yang sama memuat penggantian kata sandi. Akun pemilik pusat dapat melihat seluruh uang, penggajian, dan data siswa satu rantai, sehingga kata sandinya harus berbeda dari yang Anda pakai di tempat lain dan tidak boleh dibagikan ke staf. Staf yang perlu masuk sistem diberi akun kepegawaian sendiri sesuai peran.\n\n#### Kapan memakai materi ini\n\nPada hari pertama menerima akun, dan setiap kali pusat berganti nama, logo, nomor telepon, atau pindah alamat.\n\n#### Langkah kerja\n\n- Buka Pengaturan.\n- Unggah logo dan periksa tampilannya.\n- Isi nama pusat persis seperti yang akan dicetak di sertifikat.\n- Isi nomor telepon, alamat, dan slogan.\n- Simpan, lalu buka contoh sertifikat atau laporan untuk memastikan data baru sudah muncul.\n- Ganti kata sandi jika akun masih memakai kata sandi awal.\n\n#### Hindari\n\nJangan biarkan nama pusat disingkat atau salah eja, karena nama itu langsung tercetak di sertifikat siswa. Jangan bagikan kata sandi akun pemilik pusat kepada staf; membuat akun sesuai peran adalah cara yang benar.\n\n### Membaca dashboard rantai\n\nSetiap angka di akun pusat merupakan gabungan dari pusat itu sendiri ditambah seluruh cabang di bawahnya. Orang yang berada di cabang hanya melihat bagiannya sendiri.\n\nCakupan ini berasal dari *akun login*, bukan dari filter di layar. Karena itu tidak ada cara memfilter untuk melihat ke pusat lain, dan cabang juga tidak bisa memperluas pandangannya sendiri.\n\n#### Urutan memeriksa angka yang tidak wajar\n\n1. Apakah ada cabang baru yang menarik rata-rata ke bawah.\n2. Apakah ada cabang yang berhenti memasukkan data — angka nol biasanya berarti tidak ada yang menginput, jarang berarti tidak ada siswa.\n3. Bandingkan pendapatan dengan tingkat kehadiran. Kesenjangan yang berlangsung lama antara dua angka ini adalah tanda masalah operasional.\n\n#### Jangan jadikan dashboard sebagai laporan\n\nDashboard untuk sekilas pandang tiap pagi. Saat butuh angka untuk rapat, buka layar Laporan, Kehadiran, atau Pendapatan — di sanalah baru bisa difilter per periode dan per cabang.",
            "ms": "## Mengapa anda tidak nampak menu Kelas\n\n### Mengapa anda tidak nampak menu Kelas\n\nDalam MoovPark, akaun **pemilik pusat** mentadbir seluruh rantaian, manakala pengajaran harian berlaku di **cawangan**. Inilah sebabnya menu anda tiada Program, Kursus, Kelas, Jadual, Pendaftaran, dan Penugasan Guru.\n\nAnda bukan kekurangan kebenaran. Skrin-skrin itu berada dalam akaun pengurus cawangan, kerana hanya di sanalah soalan khusus dapat dijawab: siapa mengajar kelas ini, sesi yang mana, bilik yang mana.\n\n#### Perkara yang anda uruskan\n\n- Membuka cawangan dan memberikan akaun pengurus.\n- Menyimpan rekod guru dan pelajar dikongsi untuk seluruh rantaian.\n- Mengambil kakitangan.\n- Memegang akaun bank, invois dan pakej langganan.\n- Membaca laporan gabungan bagi setiap lokasi.\n- Menghantar pemberitahuan, menguruskan Sepanduk dan pembantu Moov AI.\n\n#### Perkara yang cawangan uruskan\n\n- Membina program dan kursus.\n- Membuka kelas dan menetapkan jadual.\n- Menerima pendaftaran, mengesahkan pembayaran.\n- Menugaskan guru kepada kelas.\n- Merekod kehadiran mengikut sesi.\n\n#### Jika pusat hanya mempunyai satu lokasi\n\nAnda tetap memerlukan satu cawangan. Rantaian satu lokasi tetap rantaian — cipta satu cawangan kemudian beroperasi di dalamnya. Jangan tunggu sehingga membuka lokasi kedua baru mencipta, kerana data yang sudah terhasil perlu dipindahkan.\n\n#### Jika anda mahu membuat sendiri kerja cawangan\n\nLog masuk menggunakan akaun pengurus cawangan tersebut. Seorang memegang dua akaun adalah perkara biasa bagi pusat kecil.\n\n### Profil pusat dan kata laluan\n\nSkrin Tetapan menyimpan identiti pusat anda: logo, nama pusat, nombor telefon, alamat dan slogan. Nampak ringkas, tetapi inilah maklumat yang paling jauh tersebar. Nama dan logo di sini muncul pada sijil pelajar, pada laporan pembelajaran yang dihantar kepada ibu bapa, dan pada halaman pengenalan pusat. Silap sekali, silap pada semua dokumen selepas itu.\n\nOleh itu selesaikan skrin ini pada hari pertama, sebelum membuka cawangan dan sebelum mengeluarkan sijil pertama. Gunakan logo berlatar lutsinar yang kekal tajam apabila dicetak. Tulis nama pusat tepat seperti yang mahu dicetak pada sijil, jangan diringkaskan kerana tergesa-gesa.\n\nHalaman yang sama mengandungi tukar kata laluan. Akaun pemilik pusat boleh melihat semua wang, gaji dan data pelajar seluruh rantaian, jadi kata laluannya mesti berbeza daripada yang anda guna di tempat lain dan tidak boleh dikongsi dengan kakitangan. Kakitangan yang perlu masuk sistem diberi akaun kakitangan sendiri mengikut peranan.\n\n#### Bila guna bahan ini\n\nPada hari pertama menerima akaun, dan setiap kali pusat menukar nama, logo, nombor telefon atau berpindah alamat.\n\n#### Langkah kerja\n\n- Buka Tetapan.\n- Muat naik logo dan semak paparannya.\n- Isi nama pusat tepat seperti yang akan dicetak pada sijil.\n- Isi nombor telefon, alamat dan slogan.\n- Simpan, kemudian buka contoh sijil atau laporan untuk mengesahkan maklumat baharu sudah naik.\n- Tukar kata laluan jika akaun masih menggunakan kata laluan asal.\n\n#### Elakkan\n\nJangan biarkan nama pusat diringkaskan atau tersalah eja, kerana nama itu dicetak terus pada sijil pelajar. Jangan kongsi kata laluan akaun pemilik pusat dengan kakitangan; membuka akaun mengikut peranan barulah cara yang betul.\n\n### Membaca papan pemuka rantaian\n\nSetiap angka dalam akaun pusat ialah gabungan pusat itu sendiri ditambah semua cawangan di bawahnya. Orang yang berada di cawangan hanya nampak bahagian mereka sahaja.\n\nSkop ini datang daripada *akaun log masuk*, bukan daripada penapis pada skrin. Jadi tiada cara untuk menapis bagi melihat ke pusat lain, dan cawangan juga tidak boleh mengembangkan pandangan mereka sendiri.\n\n#### Semak angka luar biasa mengikut susunan ini\n\n1. Adakah cawangan yang baru dibuka menarik purata ke bawah.\n2. Adakah cawangan yang berhenti memasukkan data — angka sifar biasanya bermaksud tiada siapa memasukkan data, jarang bermaksud tiada pelajar.\n3. Bandingkan hasil dengan kadar kehadiran. Jurang berpanjangan antara kedua-dua penunjuk ini adalah tanda masalah operasi.\n\n#### Jangan gunakan papan pemuka sebagai laporan\n\nPapan pemuka untuk tinjauan pantas setiap pagi. Apabila memerlukan angka untuk mesyuarat, buka skrin Laporan, Kehadiran atau Hasil — di situlah baru boleh ditapis mengikut tempoh dan cawangan.",
            "fr": "## Pourquoi ne regardes-tu pas l’écran de la classe ?\n\n### Pourquoi ne regardes-tu pas l’écran de la salle de classe\n\nLe compte maître central sert à voir et coordonner toute la chaîne. Vous verrez donc des groupes tels que Affiliés, Enseignants, Élèves, Ressources Humaines, Rapports, Finances, Annonces et Réglages. Les tâches quotidiennes telles que l’ouverture des cours, la programmation, l’acceptation des inscriptions ou l’attribution des enseignants se trouvent généralement dans le compte de l’agence. \n\nLe point important est : ne pas voir le menu Classe ne signifie pas que le compte est défectueux. MoovPark sépare les deux couches de travail. Le centre conserve les données originales, accorde les autorisations et contrôle qualité. La branche gère la classe spécifique : quelle classe est dans quelle salle, quel enseignant enseigne, quel élève est inscrit. \n\n#### Quand utiliser cet article\n\nUtilisé lorsque vous ou un employé demandez : « Pourquoi le compte maître central n’a-t-il pas d’écran Classroom ? » La bonne réponse est de vérifier d’abord le rôle de connexion, puis de passer au compte de succursale si vous devez manipuler la classe. \n\n#### Processus d’opération\n\n- Ouvrir la page Aperçu depuis le menu principal. \n- Vérifiez le menu à gauche pour identifier ce compte comme le maître central. \n- Si vous devez ouvrir un cours, allez sur le compte d’agence ou accordez un compte de gestion à l’agence. \n- Ne pas trouver un chemin étrange pour entrer dans un niveau hors rôle. \n\n#### Erreurs à éviter\n\nNe créez pas une classe dans le mauvais rôle juste pour le faire rapidement. Les données de cours, l’inscription, les emplois du temps et la présence doivent être dans la bonne branche afin que les rapports futurs ne soient pas faussés. \n\n### Profil central et mot de passe\n\nL’écran des Paramètres est l’endroit où l’on peut déclarer l’identité du centre : logo, nom du centre, numéro de téléphone, adresse et slogan. Cela paraît petit, mais ce sont les informations qui ressortent le plus. Le nom et le logo apparaissent ici sur le certificat délivré aux élèves, sur le rapport d’apprentissage aux parents, et sur la page d’introduction du centre. Si vous déclarez incorrectement une fois, cela sera incorrect sur tous les documents futurs. \n\nIl est donc recommandé de le faire le premier jour, avant d’ouvrir une agence et avant d’émettre le premier certificat. Le logo doit être un fond transparent et suffisamment net lors de l’impression. Le nom du centre doit être écrit exactement comme le nom souhaite apparaître sur le certificat, et non abrégé pour la vitesse. \n\nSur la même page, il y a aussi une section sur le changement de mot de passe. Le titulaire du compte du centre peut voir tout l’argent, les salaires et les données des étudiants de toute la chaîne, donc le mot de passe doit être différent de celui utilisé ailleurs et ne pas être partagé avec les employés. Les employés qui doivent accéder au système se verront attribuer un compte RH séparé selon leur rôle. \n\n#### Quand utiliser cet article\n\nUtilisez le premier jour de la comptabilité, et chaque fois que le centre change de nom, de logo, de numéro de téléphone ou d’adresse. \n\n#### Processus d’opération\n\n- Ouvrir les paramètres. \n- Téléchargez votre logo et assurez-vous que l’image est bien affichée. \n- Remplissez le nom du centre exactement comme vous souhaitez l’imprimer sur le certificat. \n- Remplissez votre numéro de téléphone, votre adresse et votre slogan. \n- Sauvegardez-le, puis ouvrez un certificat ou un rapport d’exemple pour vérifier si les nouvelles informations ont été téléchargées. \n- Changer votre mot de passe si votre compte utilise toujours le mot de passe que vous avez émis à l’origine. \n\n#### Erreurs à éviter\n\nNe laissez pas le nom du centre être abrégé ou mal orthographié, car il est imprimé directement sur le certificat de l’étudiant. Ne partagez pas le mot de passe du compte maître du centre avec les employés ; attribuer des comptes selon les nouveaux rôles est la bonne méthode. \n\n### Lire la chaîne Aperçu\n\nL’aperçu est un instantané chaque jour. Avec un compte maître central, les chiffres reflètent généralement toute la chaîne ou l’étendue que le compte gère réellement, et non une couche individuelle. Cet écran vous aide à repérer les problèmes rapidement : quelles agences sous-opérent, y a-t-il des revenus en baisse, y a-t-il des irrégularités de fréquentation ? \n\nNous ne recommandons pas d’utiliser la Vue d’Ensemble comme rapport final. Lorsque vous avez besoin d’un numéro officiel pour les réunions, la paie, la conciliation ou les revues d’agences, ouvrez des détails tels que les rapports, la présence, le revenu ou les factures. \n\n#### Quand utiliser cet article\n\nUtilisez-le en début de journée ou en début de semaine pour voir si la série est correcte ou nécessite un contrôle approfondi. Si vous constatez une augmentation ou une diminution inhabituelle, ne tirez pas de conclusions hâtives ; ouvrez l’écran des détails pour voir la source des données. \n\n#### Processus d’opération\n\n- Aperçu ouvert. \n- Vérifiez le filtre temporel si l’écran en a un. \n- Regardez les principaux groupes de numéros : agences, étudiants, recettes, assiduité ou alertes. \n- Sélectionner un certain nombre d’anomalies puis ouvrir l’écran des détails associés pour vérifier. \n\n#### Exemples faciles à comprendre\n\nSi les revenus augmentent mais que la fréquentation diminue, il est possible que le centre collecte bien de l’argent mais que les cours ne se soient pas déroulés de manière régulière. Dans ce cas, il est nécessaire de vérifier le calendrier, la fréquentation et les cours actifs, pas seulement les revenus.",
            "es": "## ¿Por qué no ves la pantalla del aula?\n\n### ¿Por qué no ves la pantalla del aula?\n\nLa cuenta principal central se utiliza para ver y coordinar toda la cadena. Así que verás grupos como Afiliados, Profesores, Estudiantes, Recursos Humanos, Informes, Finanzas, Anuncios y Configuraciones. Las tareas diarias como abrir clases, programar, aceptar inscripciones o asignar profesores suelen estar en la cuenta de la sucursal. \n\nLo importante es: no ver el menú de Aulas no significa que la cuenta esté defectuosa. MoovPark es separar las dos capas de trabajo. El centro conserva los datos originales, otorga permisos y control de calidad. La sucursal gestiona la clase específica: qué clase está en qué aula, qué profesor enseña, qué alumno está matriculado. \n\n#### Cuándo usar este artículo\n\nSe usa cuando tú o un empleado preguntáis: \"¿Por qué la cuenta principal no tiene una pantalla de Aula?\" La respuesta correcta es comprobar primero el rol de inicio de sesión y luego cambiar a la cuenta de la sucursal si necesitas manipular la clase. \n\n#### Proceso de Operación\n\n- Abre la página de Resumen desde el menú principal. \n- Comproba el menú a la izquierda para identificar esto como la cuenta maestra central. \n- Si necesitas abrir una clase, ve a la cuenta de la sucursal o concede una cuenta de gestión a la sucursal. \n- No encontrar un camino extraño para entrar en un nivel que no sea de rol. \n\n#### Errores que evitar\n\nNo crees una clase en el rol equivocado solo para hacerlo rápido. Los datos de clase, la inscripción, los horarios y la asistencia deben estar en la rama correcta para que los informes futuros no se alteren. \n\n### Perfil central y contraseña\n\nLa pantalla de Configuración es el lugar donde se puede declarar la identidad del centro: logo, nombre del centro, número de teléfono, dirección y eslogan. Parece pequeño, pero esta es la información que más se transmite. El nombre y el logotipo aparecen aquí en el certificado emitido a los estudiantes, en el informe de aprendizaje a los padres y en la página de presentación del centro. Si declaras incorrectamente una vez, estará equivocado en todos los documentos futuros. \n\nPor ello, se recomienda hacerlo el primer día, antes de abrir una sucursal y antes de emitir el primer certificado. El logotipo debe ser un fondo transparente y lo suficientemente nítido cuando se imprima. El nombre del centro debe escribirse exactamente como quiere aparecer en el certificado, no abreviado por velocidad. \n\nEn la misma página, también hay una sección de cambio de contraseña. El propietario de la cuenta del centro puede ver todo el dinero, salarios y datos de estudiantes de toda la cadena, por lo que la contraseña debe ser diferente de la que usas en otros lugares y no compartirse con los empleados. A los empleados que necesiten acceder al sistema se les asignará una cuenta de RRHH separada según su función. \n\n#### Cuándo usar este artículo\n\nÚsalo el primer día de contabilidad, y cada vez que el centro cambia su nombre, logotipo, número de teléfono o dirección. \n\n#### Proceso de Operación\n\n- Abrir Configuración. \n- Sube tu logotipo y asegúrate de que la imagen se muestre correctamente. \n- Rellena el nombre del centro exactamente como quieres imprimir en el certificado. \n- Rellena tu número de teléfono, dirección y eslogan. \n- Guárdalo y luego abre un certificado o informe de muestra para ver si se ha subido la nueva información. \n- Cambiar tu contraseña si tu cuenta sigue usando la contraseña que emitiste originalmente. \n\n#### Errores que evitar\n\nNo permitas que el nombre del centro se abrevie o se escriba mal, ya que está impreso directamente en el certificado del estudiante. No compartas la contraseña de la cuenta principal del centro con los empleados; conceder cuentas según nuevos roles es la forma correcta. \n\n### Lee la cadena Resumen\n\nLa visión general es una instantánea diaria. Con una cuenta maestra central, los números suelen reflejar toda la cadena o alcance que gestiona la cuenta, no una capa individual. Esta pantalla te ayuda a detectar problemas desde el principio: ¿qué sucursales están infraoperando, hay ingresos en descenso, hay irregularidades en la asistencia? \n\nNo recomendamos usar Resumen como informe final. Cuando necesites un número oficial para reuniones, nóminas, conciliación o revisiones de sucursales, abre detalles como Informes, Asistencia, Ingresos o Facturas. \n\n#### Cuándo usar este artículo\n\nÚsalo al principio del día o al inicio de la semana para ver si la serie está bien o necesita una revisión en profundidad. Si ves un aumento o disminución inusual, no saques conclusiones precipitadas; abre la pantalla de detalles para ver la fuente de datos. \n\n#### Proceso de Operación\n\n- Visión general abierta. \n- Comprueba el filtro de tiempo si la pantalla tiene uno. \n- Observar los principales grupos numéricos: sucursales, estudiantes, ingresos, asistencia o alertas. \n- Seleccionar varias anomalías y luego abrir la pantalla de detalles relacionados para comprobarlo. \n\n#### Ejemplos fáciles de entender\n\nSi los ingresos aumentan pero la asistencia disminuye, es posible que el centro esté recaudando buen dinero pero las clases no se hayan impartido de forma uniforme. En este caso, es necesario consultar el calendario, la asistencia y las clases activas, no solo mirar los ingresos."
          },
          "practicePath": "/admin/settings",
          "practiceLabel": {
            "vi": "Mở cài đặt",
            "en": "Open settings",
            "zh": "打开设置",
            "th": "เปิดการตั้งค่า",
            "id": "Buka pengaturan",
            "ms": "Buka tetapan",
            "fr": "Ouvrir les paramètres",
            "es": "Abrir ajustes"
          },
          "durationSec": 600,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Vì sao bạn không thấy màn Lớp học",
                "en": "Why you do not see a Classes screen",
                "zh": "为什么你看不到\"班级\"菜单",
                "th": "ทำไมคุณไม่เห็นเมนูชั้นเรียน",
                "id": "Mengapa Anda tidak melihat menu Kelas",
                "ms": "Mengapa anda tidak nampak menu Kelas"
              },
              "practicePath": "/admin",
              "practiceLabel": {
                "vi": "Mở Tổng quan",
                "en": "Open Dashboard",
                "zh": "打开仪表盘",
                "th": "เปิดแดชบอร์ด",
                "id": "Buka Dashboard",
                "ms": "Buka Papan Pemuka"
              }
            },
            {
              "title": {
                "vi": "Hồ sơ trung tâm và mật khẩu",
                "en": "Center profile and password",
                "zh": "中心资料与密码",
                "th": "ข้อมูลศูนย์และรหัสผ่าน",
                "id": "Profil pusat dan kata sandi",
                "ms": "Profil pusat dan kata laluan"
              },
              "practicePath": "/admin/settings",
              "practiceLabel": {
                "vi": "Mở Cài đặt",
                "en": "Open Settings",
                "zh": "打开设置",
                "th": "เปิดหน้าตั้งค่า",
                "id": "Buka Pengaturan",
                "ms": "Buka Tetapan"
              }
            },
            {
              "title": {
                "vi": "Đọc Tổng quan chuỗi",
                "en": "Reading the chain dashboard",
                "zh": "解读连锁仪表盘",
                "th": "การอ่านแดชบอร์ดของเครือข่าย",
                "id": "Membaca dashboard rantai",
                "ms": "Membaca papan pemuka rantaian"
              },
              "practicePath": "/admin",
              "practiceLabel": {
                "vi": "Mở Tổng quan",
                "en": "Open Dashboard",
                "zh": "打开仪表盘",
                "th": "เปิดแดชบอร์ด",
                "id": "Buka Dashboard",
                "ms": "Buka Papan Pemuka"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        },
        {
          "slug": "branches-and-delegation",
          "title": {
            "vi": "Mở chi nhánh mới",
            "en": "Opening a new branch",
            "zh": "开设新分校",
            "th": "การเปิดสาขาใหม่",
            "id": "Membuka cabang baru",
            "ms": "Membuka cawangan baharu",
            "fr": "Ouvrir une nouvelle succursale",
            "es": "Abrir una nueva sucursal"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Mở chi nhánh mới\n\n### Mở chi nhánh mới\n\nMở chi nhánh mới là bước bắt đầu cho một điểm vận hành. Việc này không chỉ là tạo tên chi nhánh. Chi nhánh cần có thông tin cơ bản, trạng thái rõ ràng và người quản lý có thể đăng nhập để vận hành lớp, lịch, đăng ký và học viên.\n\nTrên màn Chi nhánh, bạn có thể xem tổng số chi nhánh, chi nhánh đang hoạt động, chi nhánh chờ xử lý hoặc tạm ngưng. Những số này giúp chủ trung tâm biết chuỗi đang mở rộng thật hay chỉ có dữ liệu nháp.\n\nTạo xong chi nhánh chưa phải là xong. Bước bắt buộc kế tiếp là cấp tài khoản quản lý cho chi nhánh đó, vì không có tài khoản thì không ai mở lớp, xếp lịch hay nhận đăng ký được, và chi nhánh chỉ là một cái tên trong danh sách. Khi một cơ sở ngừng hoạt động, cách xử lý đúng là dừng nhận đăng ký mới và đóng các lớp nhưng giữ nguyên bản ghi cũ; xoá đi là mất luôn hoá đơn, điểm danh và chứng chỉ đã cấp.\n\n#### Khi nào dùng bài này\n\nDùng khi trung tâm mở thêm cơ sở, chuyển một cơ sở thử nghiệm thành cơ sở chính thức hoặc cần tạo tài khoản quản lý cho một chi nhánh mới.\n\n#### Quy trình thao tác\n\n- Mở Chi nhánh.\n- Bấm thêm chi nhánh mới.\n- Nhập tên chi nhánh, thông tin liên hệ, địa chỉ và người quản lý nếu form yêu cầu.\n- Lưu lại rồi kiểm chi nhánh có xuất hiện trong danh sách.\n- Dùng tìm kiếm hoặc bộ lọc trạng thái để kiểm lại.\n\n#### Lỗi cần tránh\n\nĐừng xoá chi nhánh đã có học viên, hoá đơn, điểm danh hoặc lịch sử lớp. Nếu một cơ sở ngừng hoạt động, hãy đổi trạng thái và giữ dữ liệu để còn tra cứu.\n\n### Uỷ quyền từng phần cho chi nhánh\n\nUỷ quyền nghĩa là cho chi nhánh tự xử lý một phần công việc. Không phải chi nhánh nào cũng cần thấy tất cả menu. Có nơi chỉ cần tự quản học viên và đăng ký; có nơi cần thêm tuyển dụng, tài khoản ngân hàng, báo cáo, chứng chỉ, MoovPass, chuẩn bị bảng lương hoặc thông báo.\n\nMàn Chi nhánh có phần phân quyền cho từng chi nhánh. Khi bật một quyền, tài khoản chi nhánh mới thấy menu tương ứng hoặc được phép thao tác phần đó. Khi tắt quyền, lịch sử cũ vẫn giữ nguyên, nhưng chi nhánh không tiếp tục thao tác mới.\n\nCó vài luật uỷ quyền nên thuộc sẵn. Điểm danh mở mặc định cho mọi chi nhánh và chỉ trả dữ liệu của chính chi nhánh đó, nên không cần cấp thêm quyền Quản lý báo cáo chỉ để chi nhánh xem điểm danh lớp mình. Quyền Thông báo cho chi nhánh gửi tới các lớp của chính chi nhánh, không gửi ra toàn chuỗi. Chứng chỉ tách làm hai quyền riêng: cấp và thu hồi chứng chỉ là một quyền, quản lý mẫu chứng chỉ là quyền khác, nên chi nhánh có quyền cấp vẫn không sửa được mẫu. Quyền Chuẩn bị dữ liệu lương chỉ cho chi nhánh gửi đề xuất phụ cấp, thưởng, hoa hồng hoặc khoản trừ; duyệt và chi vẫn là việc của trung tâm. Riêng tuyển dụng, chi nhánh được uỷ quyền vẫn không tự tuyển người vào vai trò Kế toán, vì quyền kế toán do chủ trung tâm gốc quyết định.\n\n#### Khi nào dùng bài này\n\nDùng khi một chi nhánh xin thêm quyền, khi bạn mở chi nhánh mới, hoặc khi muốn thu hồi bớt quyền vì quy trình thay đổi.\n\n#### Quy trình thao tác\n\n- Mở Chi nhánh.\n- Chọn chi nhánh cần kiểm.\n- Mở phần phân quyền.\n- Bật đúng quyền theo công việc thực tế.\n- Lưu lại và nhắc chi nhánh tải lại trang hoặc đăng nhập lại.\n\n#### Lỗi cần tránh\n\nĐừng cấp quyền theo cảm tính. Với các phần nhạy cảm như tài khoản ngân hàng, bảng lương, chứng chỉ và thông báo, hãy xác định rõ ai chịu trách nhiệm trước khi bật.",
            "en": "## Opening a new branch\n\n### Opening a new branch\n\n1. **Create the branch** on the Branches screen, entering its name and address.\n2. **Grant a manager account** to that branch — this person will build programs and open classes.\n3. **Turn on delegation** for whichever areas you allow them to self-manage.\n\nSkipping step 2 is the most common mistake: the branch exists on the list but nobody can log in to open a class, and you sit waiting for numbers that never come.\n\n#### Branch limit\n\nHow many branches you can open depends on your subscription plan. Hitting the cap means the system **will not let you create another one** — not a warning you can click through. Need more, buy branch slots — see the plan lesson in the Finance course.\n\n#### Closing a location\n\nDo not delete a branch that already has data. All its tuition, attendance, and student history is anchored there. To stop operating, stop accepting new registrations and close the classes, keeping the records intact for future lookup.\n\n### Delegating capabilities to branches, piece by piece\n\nBy default, shared resources stay at the root center: staff, students, bank accounts, certificates, reports, MoovPass, notifications. You turn on **one area at a time, for each branch**, once you see they are trustworthy enough to self-manage.\n\nThis lets you open things up gradually over time, instead of deciding everything on day one.\n\n#### Two points that get misunderstood\n\n- **Bank accounts** — a branch without its own account automatically uses the root center's account. This is intentional fallback, not a bug. Once a branch starts keeping its own books, give it its own account; otherwise money from every location piles into one account and you lose the ability to reconcile.\n- **Notifications** — even a delegated branch can only send to its own classes. Blocked on purpose, so one location's messages do not spill into another's.\n- **Recruitment** — a branch posts and handles its own candidates; the root center still sees postings and candidates across the whole chain.\n\n#### Suggested order to open things up\n\n1. **Students and reports** first — low risk, and it cuts your workload the most. A branch's class attendance is visible by default, regardless of the Reports permission.\n2. **Staff, recruitment, and MoovPass** once the branch has run smoothly for a few terms.\n3. **Issue certificates** first; only add **Certificate template management** if the branch is genuinely allowed to design its own credential.\n4. **Bank accounts** last. A branch can only submit a proposal; a new account only starts receiving money after the root center approves it.\n5. **Prepare payroll data** if needed: a branch can only propose allowances, bonuses, commissions, or deductions. The root center still creates the period, approves, and disburses.",
            "zh": "## 开设新分校\n\n### 开设新分校\n\n1. 在\"分校\"页面**创建分校**，填写名称和地址。\n2. **授予该分校管理账号**——由这个人来搭建项目和开班。\n3. **开启授权**，针对你允许他们自行管理的模块。\n\n跳过第二步是最常见的错误：分校已经出现在列表上，但没有人能登录进去开班，结果你干等着数据一直不涨。\n\n#### 分校数量上限\n\n能开设多少分校取决于你的订阅套餐。达到上限后系统**不允许再创建**，不是提示一下还能继续。需要更多就购买分校名额——参见财务课程里的套餐那一课。\n\n#### 关闭一个校区\n\n不要删除已经有数据的分校。学费、考勤和学员的历史记录都挂在它下面。要停止运营，就停止接受新报名并关闭各个班级，保留记录以便日后查询。\n\n#### 快速检查\n\n- 打开 打开\"分校\"页面。\n- 将「开设新分校」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/partners`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 逐项授权给分校\n\n默认情况下，共享资源都归总部：员工、学员、银行账户、证书、报表、MoovPass、通知。你看到某个分校足够可靠、可以自行管理时，就**逐项、逐分校**地开放这些权限。\n\n这样做是为了让你随时间慢慢放开，而不必在第一天就一次性决定所有事情。\n\n#### 两个容易误解的地方\n\n- **银行账户** —— 分校没有单独申报账户时，会自动使用总部的账户。这是刻意留的后备方案，不是缺陷。分校一旦开始自行做账，就该单独申报，否则各处的钱汇入同一账户，就没法对账了。\n- **通知** —— 即使分校获得授权，也只能发给自己名下的班级。这是刻意的限制，防止一个校区的消息漏到另一个校区。\n- **招聘** —— 分校自行发布职位和处理自己的候选人；总部仍能看到整条连锁的职位和候选人。\n\n#### 建议的开放顺序\n\n1. **学员和报表**优先——风险最低，也最能减轻你的工作量。分校班级的考勤默认可见，不受\"报表\"权限限制。\n2. **人事、招聘和 MoovPass**，等分校稳定运行几个周期之后再开。\n3. 先开放**颁发证书**；只有在分校真的被允许自行设计凭证时，才额外开放**证书模板管理**。\n4. **银行账户**最后开放。分校只能提交申请；新账户要经总部审批后才能开始收款。\n5. 如有需要开放**准备薪资数据**：分校只能提议津贴、奖金、提成或扣款，薪资周期创建、审批和发放仍由总部完成。",
            "th": "## การเปิดสาขาใหม่\n\n### การเปิดสาขาใหม่\n\n1. **สร้างสาขา** ที่หน้าจอสาขา กรอกชื่อและที่อยู่\n2. **มอบบัญชีผู้จัดการ** ให้สาขานั้น — คนนี้จะเป็นผู้สร้างโปรแกรมและเปิดชั้นเรียน\n3. **เปิดการมอบสิทธิ์** สำหรับส่วนที่คุณอนุญาตให้พวกเขาดูแลเอง\n\nการข้ามขั้นตอนที่ 2 คือข้อผิดพลาดที่พบบ่อยที่สุด: สาขามีชื่ออยู่ในรายการ แต่ไม่มีใครล็อกอินเข้าไปเปิดชั้นเรียนได้ แล้วคุณก็นั่งรอตัวเลขที่ไม่มีวันขึ้น\n\n#### โควตาจำนวนสาขา\n\nจำนวนสาขาที่เปิดได้ขึ้นอยู่กับแพ็กเกจสมาชิก เมื่อถึงเพดานระบบ**จะไม่ให้สร้างเพิ่ม** ไม่ใช่แค่เตือนแล้วยังผ่านได้ ต้องการเพิ่มก็ซื้อโควตาสาขาเพิ่ม — ดูบทเรียนเรื่องแพ็กเกจในคอร์สการเงิน\n\n#### การปิดสาขาหนึ่ง\n\nอย่าลบสาขาที่มีข้อมูลอยู่แล้ว ประวัติค่าเล่าเรียน การเข้าเรียน และนักเรียนทั้งหมดผูกอยู่กับสาขานั้น หากจะหยุดดำเนินการ ให้หยุดรับลงทะเบียนใหม่และปิดชั้นเรียนต่างๆ โดยคงบันทึกไว้เพื่อการตรวจสอบในภายหลัง\n\n### การมอบสิทธิ์ให้สาขาทีละส่วน\n\nโดยค่าเริ่มต้น ทรัพยากรร่วมทั้งหมดอยู่ที่ศูนย์กลาง: พนักงาน นักเรียน บัญชีธนาคาร ใบรับรอง รายงาน MoovPass การแจ้งเตือน คุณเปิด**ทีละส่วน สำหรับแต่ละสาขา** เมื่อเห็นว่าพวกเขาน่าเชื่อถือพอที่จะดูแลตัวเองได้\n\nวิธีนี้ทำให้คุณค่อยๆ เปิดไปตามเวลา แทนที่จะต้องตัดสินใจทุกอย่างในวันแรก\n\n#### สองเรื่องที่มักเข้าใจผิด\n\n- **บัญชีธนาคาร** — สาขาที่ยังไม่ได้แจ้งบัญชีของตัวเองจะใช้บัญชีของศูนย์กลางโดยอัตโนมัติ นี่คือแผนสำรองที่ตั้งใจไว้ ไม่ใช่ข้อผิดพลาด เมื่อสาขาเริ่มทำบัญชีเอง ควรแจ้งบัญชีแยกต่างหาก ไม่เช่นนั้นเงินจากทุกที่จะไหลเข้าบัญชีเดียวกันและไม่สามารถกระทบยอดได้\n- **การแจ้งเตือน** — แม้สาขาจะได้รับมอบสิทธิ์ ก็ยังส่งได้เฉพาะชั้นเรียนของสาขานั้นเท่านั้น เป็นการจำกัดโดยตั้งใจ เพื่อไม่ให้ข้อความของสถานที่หนึ่งล้นไปยังอีกที่หนึ่ง\n- **การสรรหาบุคลากร** — สาขาโพสต์และจัดการผู้สมัครของตัวเอง ส่วนศูนย์กลางยังคงเห็นประกาศและผู้สมัครของทั้งเครือข่าย\n\n#### ลำดับที่แนะนำในการเปิดสิทธิ์\n\n1. **นักเรียนและรายงาน** ก่อน — ความเสี่ยงต่ำและลดภาระงานของคุณได้มากที่สุด การเข้าเรียนของชั้นเรียนในสาขาจะมองเห็นได้โดยค่าเริ่มต้น ไม่ขึ้นกับสิทธิ์รายงาน\n2. **พนักงาน การสรรหาบุคลากร และ MoovPass** เมื่อสาขาดำเนินงานได้อย่างมั่นคงมาหลายเทอมแล้ว\n3. เปิด**การออกใบรับรอง**ก่อน; เปิด**การจัดการแม่แบบใบรับรอง**เพิ่มเติมเฉพาะเมื่อสาขาได้รับอนุญาตให้ออกแบบเครดิตของตัวเองจริงๆ\n4. **บัญชีธนาคาร** เปิดสุดท้าย สาขาส่งได้เพียงข้อเสนอ บัญชีใหม่จะเริ่มรับเงินได้หลังจากศูนย์กลางอนุมัติเท่านั้น\n5. เปิด**การเตรียมข้อมูลเงินเดือน**หากจำเป็น: สาขาเสนอได้เฉพาะเบี้ยเลี้ยง โบนัส ค่าคอมมิชชั่น หรือรายการหัก ส่วนการสร้างงวดเงินเดือน อนุมัติ และเบิกจ่ายยังคงเป็นหน้าที่ของศูนย์กลาง",
            "id": "## Membuka cabang baru\n\n### Membuka cabang baru\n\n1. **Buat cabang** di layar Cabang, isi nama dan alamat.\n2. **Berikan akun manajer** untuk cabang tersebut — orang ini yang akan membangun program dan membuka kelas.\n3. **Aktifkan delegasi** untuk bagian-bagian yang Anda izinkan mereka kelola sendiri.\n\nMelewatkan langkah 2 adalah kesalahan yang paling sering terjadi: cabang muncul di daftar tapi tidak ada yang bisa masuk untuk membuka kelas, dan Anda menunggu angka yang tak kunjung naik.\n\n#### Batas jumlah cabang\n\nBerapa banyak cabang yang bisa dibuka tergantung paket langganan. Menyentuh batas berarti sistem **tidak mengizinkan membuat lagi**, bukan sekadar peringatan yang masih bisa dilewati. Butuh lebih banyak, beli slot cabang — lihat pelajaran paket di kursus Keuangan.\n\n#### Menutup satu lokasi\n\nJangan hapus cabang yang sudah memiliki data. Seluruh riwayat biaya kursus, kehadiran, dan siswa terikat di sana. Untuk berhenti beroperasi, hentikan penerimaan pendaftaran baru dan tutup kelas-kelasnya, sambil menjaga catatan tetap utuh untuk ditelusuri nanti.\n\n### Mendelegasikan wewenang ke cabang secara bertahap\n\nSecara default, sumber daya bersama berada di kantor pusat: staf, siswa, rekening bank, sertifikat, laporan, MoovPass, notifikasi. Anda mengaktifkan **satu bagian setiap kali, untuk tiap cabang**, saat melihat mereka cukup tepercaya untuk mengelola sendiri.\n\nCara ini membuat Anda bisa membuka secara bertahap seiring waktu, alih-alih memutuskan semuanya sekaligus di hari pertama.\n\n#### Dua hal yang sering disalahpahami\n\n- **Rekening bank** — cabang yang belum mendaftarkan rekening sendiri otomatis memakai rekening kantor pusat. Ini cadangan yang disengaja, bukan bug. Begitu cabang mulai membukukan sendiri, daftarkan rekening terpisah, kalau tidak uang dari semua lokasi menumpuk di satu rekening dan Anda kehilangan kemampuan rekonsiliasi.\n- **Notifikasi** — cabang yang sudah didelegasikan pun hanya bisa mengirim ke kelas-kelasnya sendiri. Ini dibatasi sengaja, supaya pesan satu lokasi tidak merembes ke lokasi lain.\n- **Rekrutmen** — cabang memasang lowongan dan menangani kandidatnya sendiri; kantor pusat tetap melihat lowongan dan kandidat di seluruh rantai.\n\n#### Urutan yang disarankan untuk membuka wewenang\n\n1. **Siswa dan laporan** dulu — risiko rendah dan paling banyak mengurangi beban kerja Anda. Kehadiran kelas cabang terlihat secara default, tidak tergantung izin Laporan.\n2. **Staf, rekrutmen, dan MoovPass** setelah cabang berjalan stabil beberapa periode.\n3. **Menerbitkan sertifikat** dulu; hanya tambahkan **Pengelolaan templat sertifikat** jika cabang benar-benar diizinkan merancang kredensialnya sendiri.\n4. **Rekening bank** terakhir. Cabang hanya bisa mengajukan usulan; rekening baru baru mulai menerima uang setelah disetujui kantor pusat.\n5. **Menyiapkan data penggajian** jika perlu: cabang hanya bisa mengusulkan tunjangan, bonus, komisi, atau potongan. Kantor pusat tetap yang membuat periode, menyetujui, dan mencairkan.",
            "ms": "## Membuka cawangan baharu\n\n### Membuka cawangan baharu\n\n1. **Cipta cawangan** di skrin Cawangan, isikan nama dan alamat.\n2. **Berikan akaun pengurus** kepada cawangan itu — orang ini akan membina program dan membuka kelas.\n3. **Aktifkan pewakilan** bagi bahagian yang anda benarkan mereka urus sendiri.\n\nMelangkau langkah 2 ialah kesilapan paling biasa: cawangan wujud dalam senarai tetapi tiada siapa boleh log masuk untuk membuka kelas, dan anda menunggu angka yang tidak pernah naik.\n\n#### Had bilangan cawangan\n\nBerapa banyak cawangan yang boleh dibuka bergantung kepada pakej langganan. Mencecah had bermaksud sistem **tidak membenarkan cipta lagi**, bukan sekadar amaran yang masih boleh diteruskan. Perlukan lebih, beli slot cawangan — lihat pelajaran pakej dalam kursus Kewangan.\n\n#### Menutup satu lokasi\n\nJangan padam cawangan yang sudah mempunyai data. Semua sejarah yuran, kehadiran dan pelajar berpaut di situ. Untuk berhenti beroperasi, hentikan penerimaan pendaftaran baharu dan tutup kelas-kelas, sambil mengekalkan rekod untuk rujukan kelak.\n\n### Mewakilkan keupayaan kepada cawangan sedikit demi sedikit\n\nSecara lalai, sumber dikongsi kekal di pusat: kakitangan, pelajar, akaun bank, sijil, laporan, MoovPass, pemberitahuan. Anda mengaktifkan **satu bahagian pada satu masa, bagi setiap cawangan**, apabila anda lihat mereka cukup dipercayai untuk mengurus sendiri.\n\nCara ini membolehkan anda membuka secara berperingkat mengikut masa, bukannya membuat keputusan untuk semuanya pada hari pertama.\n\n#### Dua perkara yang sering disalahfahami\n\n- **Akaun bank** — cawangan yang belum mendaftarkan akaun sendiri akan secara automatik menggunakan akaun pusat. Ini adalah sandaran yang disengajakan, bukan pepijat. Sebaik sahaja cawangan mula membuat akaun sendiri, daftarkan akaun berasingan; jika tidak, wang dari semua lokasi akan terkumpul dalam satu akaun dan anda kehilangan keupayaan untuk memadankan.\n- **Pemberitahuan** — walaupun cawangan telah diwakilkan, ia tetap hanya boleh menghantar kepada kelas-kelasnya sendiri. Ini disekat dengan sengaja, supaya mesej satu lokasi tidak melimpah ke lokasi lain.\n- **Pengambilan pekerja** — cawangan menyiarkan dan mengendalikan calon sendiri; pusat tetap melihat siaran dan calon di seluruh rantaian.\n\n#### Susunan dicadangkan untuk membuka keupayaan\n\n1. **Pelajar dan laporan** dahulu — risiko rendah dan paling banyak mengurangkan beban kerja anda. Kehadiran kelas cawangan boleh dilihat secara lalai, tidak bergantung kepada kebenaran Laporan.\n2. **Kakitangan, pengambilan pekerja dan MoovPass** apabila cawangan telah beroperasi dengan stabil selama beberapa penggal.\n3. **Mengeluarkan sijil** dahulu; hanya tambah **Pengurusan templat sijil** jika cawangan benar-benar dibenarkan mereka bentuk kelayakan mereka sendiri.\n4. **Akaun bank** yang terakhir. Cawangan hanya boleh menghantar cadangan; akaun baharu hanya mula menerima wang selepas diluluskan oleh pusat.\n5. **Menyediakan data gaji** jika perlu: cawangan hanya boleh mencadangkan elaun, bonus, komisen atau potongan. Pusat tetap mencipta tempoh, meluluskan dan membayar.",
            "fr": "## Ouvrir une nouvelle succursale\n\n### Ouvrir une nouvelle succursale\n\nL’ouverture d’une nouvelle agence marque le début d’un point d’opération. Il ne s’agit pas seulement de créer un nom d’agence. Les agences ont besoin d’informations de base, d’un statut clair, et les responsables peuvent se connecter pour gérer les cours, les calendriers, les inscriptions et les étudiants. \n\nSur l’écran des succursales, vous pouvez voir le nombre total de succursales, actives, succursales en attente ou suspendues. Ces chiffres aident le propriétaire du centre à savoir si la chaîne s’étend réellement ou si elle ne contient que des données de brouillon. \n\nLa création d’une agence n’est pas faite. L’étape suivante obligatoire est d’accorder un compte de gestion à cette agence, car sans compte, personne ne peut ouvrir de cours, programmer ou recevoir des inscriptions, et la succursale n’est qu’un nom sur la liste. Quand un établissement cesse d’opérer, la solution correcte est d’arrêter d’accepter de nouvelles inscriptions et de fermer les cours, mais de conserver les anciens dossiers ; les supprimer signifie perdre toutes les factures, assiduités et certificats délivrés. \n\n#### Quand utiliser cet article\n\nUtilisé lorsque le centre ouvre une installation supplémentaire, transforme un centre d’essai en une installation complète, ou doit créer un compte de gestion pour une nouvelle succursale. \n\n#### Processus d’opération\n\n- Ouvre une succursale. \n- Cliquez sur Ajouter une nouvelle branche. \n- Saisissez le nom de l’agence, les coordonnées, l’adresse et le responsable si le formulaire le demande. \n- Sauvegarder et vérifier si la branche apparaît dans la liste. \n- Utiliser un filtre de recherche ou de statut pour vérifier. \n\n#### Erreurs à éviter\n\nNe supprimez pas les agences qui ont déjà des étudiants, des factures, de la présence ou de l’historique des cours. Si une installation est hors service, changez le statut et conservez les données pour la recherche. \n\n### Autorisation partielle pour la branche\n\nDélégation signifie que la succursale s’occupe elle-même d’une partie du travail. Toutes les agences n’ont pas besoin de voir tous les menus. Certains endroits doivent simplement s’auto-gérer les étudiants et s’inscrire ; d’autres doivent ajouter le recrutement, les comptes bancaires, les rapports, les certificats, les MoovPass, la préparation à la paie ou les avis. \n\nL’écran de la branche comporte une section qui décentralise les permissions pour chaque branche. Lorsqu’une autorisation est activée, le compte de branche voit le menu correspondant ou est autorisé à exploiter cette section. Lorsque la permission est désactivée, l’historique ancien reste le même, mais la branche ne reprend pas la nouvelle opération. \n\nPlusieurs lois d’autorisation doivent être en place. La fréquentation ouverte est ouverte par défaut à toutes les agences et ne renvoie que les données de cette branche elle-même, il n’est donc pas nécessaire d’accorder des autorisations supplémentaires pour gérer les rapports afin que la succursale puisse consulter sa présence en cours. Le droit d’informer la succursale pour envoyer à ses propres classes, et non à toute la chaîne. Les certificats sont séparés en deux droits distincts : délivrer et révoquer des certificats est un droit, gérer les modèles de certificats en est un autre, donc les agences ayant le droit d’émettre ne peuvent toujours pas corriger le formulaire. Le droit de préparer les données salariales ne permet à la succursale de soumettre des propositions d’allocations, primes, commissions ou déductions ; l’approbation et les dépenses restent du travail du centre. En particulier pour le recrutement, les agences autorisées ne recrutent toujours pas de personnes pour le poste de comptables, car les droits comptables sont décidés par le propriétaire du centre d’origine. \n\n#### Quand utiliser cet article\n\nUtilisé lorsqu’une branche demande plus de permissions, lorsque vous ouvrez une nouvelle branche, ou lorsque vous souhaitez révoquer des permissions à cause d’un changement de processus. \n\n#### Processus d’opération\n\n- Ouvre une succursale. \n- Sélectionnez la branche à vérifier. \n- Ouvre la section des permissions. \n- Activer les autorisations appropriées selon la tâche réelle. \n- Sauvegarder et inviter l’affilié à recharger la page ou à se reconnecter. \n\n#### Erreurs à éviter\n\nN’accordez pas d’autorisations en fonction de l’émotion. Pour les parties sensibles comme les comptes bancaires, la paie, les certificats et les notifications, précisez clairement qui est responsable avant de l’activer.",
            "es": "## Abrir una nueva sucursal\n\n### Abrir una nueva sucursal\n\nAbrir una nueva sucursal es el inicio de un punto de operación. No se trata solo de crear el nombre de una sucursal. Las sucursales necesitan información básica, un estado claro y los responsables pueden iniciar sesión para gestionar clases, calendarios, inscripciones y estudiantes. \n\nEn la pantalla de Sucursales, puedes ver el número total de sucursales, activas, pendientes o suspendidas. Estos números ayudan al propietario del centro a saber si la cadena realmente se está expandiendo o solo tiene datos de borrador. \n\nNo se hace crear una sucursal. El siguiente paso obligatorio es conceder una cuenta de gestión a esa sucursal, porque sin una cuenta, nadie puede abrir clases, programar o recibir registros, y la sucursal es solo un nombre en la lista. Cuando una instalación deja de operar, la solución correcta es dejar de aceptar nuevas inscripciones y cerrar las clases, pero conservar los registros antiguos; eliminarlos implica perder todas las facturas, asistencia y certificados emitidos. \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando el centro abre una instalación adicional, convierte una instalación de pruebas en una instalación completa o necesita crear una cuenta de gestión para una nueva sucursal. \n\n#### Proceso de Operación\n\n- Abre una sucursal. \n- Haz clic Añadir nueva rama. \n- Introduce el nombre de la sucursal, información de contacto, dirección y gerente si el formulario lo solicita. \n- Guardar y comprueba si la rama aparece en la lista. \n- Utilizar un filtro de búsqueda o estado para volver a comprobar. \n\n#### Errores que evitar\n\nNo borres sucursales que ya tengan estudiantes, facturas, asistencia o historial de clases. Si una instalación está caída, cambia el estado y conserva los datos para consulta. \n\n### Autorización parcial para la sucursal\n\nDelegar significa que la sucursal se encargue de parte del trabajo por sí misma. No todas las sucursales necesitan ver todos los menús. Algunos sitios solo necesitan autogestionar a los estudiantes y registrarse; otros necesitan añadir reclutamiento, cuentas bancarias, informes, certificados, MoovPass, preparación de nóminas o avisos. \n\nLa pantalla de la sucursal tiene una sección que descentraliza los permisos para cada sucursal. Cuando se habilita un permiso, la cuenta de la sucursal ve el menú correspondiente o puede operar esa sección. Cuando el permiso se desactiva, el historial antiguo permanece igual, pero la sucursal no reanuda la nueva operación. \n\nExisten varias leyes de autorización que deberían estar en vigor. La asistencia abierta está abierta por defecto a todas las sucursales y solo devuelve los datos de esa sucursal, por lo que no es necesario conceder permisos adicionales para gestionar informes solo para que la sucursal pueda ver su asistencia a clase. El derecho a notificar a la sucursal que envíe a las propias clases de las sucursales, no a toda la cadena. Los certificados se dividen en dos derechos separados: emitir y revocar certificados es un derecho, gestionar las plantillas de certificados es otro, por lo que las sucursales con derecho a emitir aún no pueden corregir el formulario. El derecho a preparar datos salariales solo permite a la sucursal presentar propuestas de asignaciones, bonificaciones, comisiones o deducciones; la aprobación y el gasto siguen siendo trabajo del centro. Especialmente en el caso de reclutamiento, las sucursales autorizadas siguen sin contratar personas para el puesto de Contables, porque los derechos contables los decide el propietario del centro original. \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando una rama solicita más permisos, cuando abres una nueva o cuando quieres revocar permisos debido a un cambio de proceso. \n\n#### Proceso de Operación\n\n- Abre una sucursal. \n- Selecciona la rama para comprobar. \n- Abre la sección de permisos. \n- Habilitar los permisos correctos según el trabajo real. \n- Guardar y pedir al afiliado que recargue la página o inicie sesión de nuevo. \n\n#### Errores que evitar\n\nNo concedas permisos por motivos emocionales. Para partes sensibles como cuentas bancarias, nóminas, certificados y notificaciones, deja claro quién es responsable antes de activarlo."
          },
          "practicePath": "/admin/partners",
          "practiceLabel": {
            "vi": "Mở màn Chi nhánh",
            "en": "Open Branches screen",
            "zh": "打开\"分校\"页面",
            "th": "เปิดหน้าจอสาขา",
            "id": "Buka layar Cabang",
            "ms": "Buka skrin Cawangan",
            "fr": "Ouverture de la succursale",
            "es": "Apertura de la sucursal"
          },
          "durationSec": 540,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Mở chi nhánh mới",
                "en": "Opening a new branch",
                "zh": "开设新分校",
                "th": "การเปิดสาขาใหม่",
                "id": "Membuka cabang baru",
                "ms": "Membuka cawangan baharu"
              },
              "practicePath": "/admin/partners",
              "practiceLabel": {
                "vi": "Mở màn Chi nhánh",
                "en": "Open Branches screen",
                "zh": "打开\"分校\"页面",
                "th": "เปิดหน้าจอสาขา",
                "id": "Buka layar Cabang",
                "ms": "Buka skrin Cawangan"
              }
            },
            {
              "title": {
                "vi": "Uỷ quyền từng phần cho chi nhánh",
                "en": "Delegating capabilities to branches, piece by piece",
                "zh": "逐项授权给分校",
                "th": "การมอบสิทธิ์ให้สาขาทีละส่วน",
                "id": "Mendelegasikan wewenang ke cabang secara bertahap",
                "ms": "Mewakilkan keupayaan kepada cawangan sedikit demi sedikit"
              },
              "practicePath": "/admin/partners",
              "practiceLabel": {
                "vi": "Mở cấu hình chi nhánh",
                "en": "Open branch configuration",
                "zh": "打开分校配置",
                "th": "เปิดการตั้งค่าสาขา",
                "id": "Buka konfigurasi cabang",
                "ms": "Buka konfigurasi cawangan"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Vì sao tài khoản chủ trung tâm không có menu Lớp học?",
              "en": "Why does the center-owner account not have a Classes menu?",
              "zh": "为什么总部账号没有\"班级\"菜单？",
              "th": "ทำไมบัญชีเจ้าของศูนย์กลางถึงไม่มีเมนูชั้นเรียน?",
              "id": "Mengapa akun pemilik pusat tidak memiliki menu Kelas?",
              "ms": "Mengapa akaun pemilik pusat tiada menu Kelas?",
              "fr": "Pourquoi le compte Hub Master n’a-t-il pas de menu Classroom ?",
              "es": "¿Por qué la cuenta Hub Master no tiene un menú de Aula?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Do gói cước chưa mở tính năng đó",
                  "en": "Because the subscription plan has not unlocked that feature",
                  "zh": "因为订阅套餐还没解锁该功能",
                  "th": "เพราะแพ็กเกจสมาชิกยังไม่เปิดฟีเจอร์นั้น",
                  "id": "Karena paket langganan belum membuka fitur itu",
                  "ms": "Kerana pakej langganan belum membuka ciri itu",
                  "fr": "Parce que le plan n’a pas activé cette fonctionnalité",
                  "es": "Porque el plan no ha activado esa función"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Do thiết kế — việc mở lớp thuộc về chi nhánh",
                  "en": "By design — opening classes belongs to the branch",
                  "zh": "设计如此——开班属于分校的职责",
                  "th": "เป็นการออกแบบ — การเปิดชั้นเรียนเป็นหน้าที่ของสาขา",
                  "id": "Karena desain — membuka kelas adalah tugas cabang",
                  "ms": "Reka bentuk sengaja — membuka kelas adalah tugas cawangan",
                  "fr": "Par conception — l’ouverture de la classe appartient à la branche",
                  "es": "Por diseño, la apertura de la clase pertenece a la sucursal"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Do chưa có chi nhánh nào được tạo",
                  "en": "Because no branch has been created yet",
                  "zh": "因为还没有创建任何分校",
                  "th": "เพราะยังไม่มีการสร้างสาขาใดๆ",
                  "id": "Karena belum ada cabang yang dibuat",
                  "ms": "Kerana belum ada cawangan yang dicipta",
                  "fr": "Parce qu’aucune branche n’a encore été créée",
                  "es": "Porque aún no se han creado sucursales"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Do cần cấp thêm quyền cho tài khoản",
                  "en": "Because the account needs an additional permission granted",
                  "zh": "因为账号需要额外授权",
                  "th": "เพราะต้องให้สิทธิ์เพิ่มแก่บัญชี",
                  "id": "Karena akun perlu diberi izin tambahan",
                  "ms": "Kerana akaun perlu diberi kebenaran tambahan",
                  "fr": "En raison de la nécessité d’accorder des autorisations supplémentaires au compte",
                  "es": "Debido a la necesidad de conceder permisos adicionales a la cuenta"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chủ trung tâm quản trị chuỗi, chi nhánh vận hành dạy học. Không phải thiếu quyền và cũng không nâng gói để có được.",
              "en": "The center owner administers the chain; the branch runs day-to-day teaching. It is not a missing permission, and upgrading the plan would not grant it either.",
              "zh": "总部负责管理连锁，分校负责日常教学。这不是缺少权限，升级套餐也不会获得该功能。",
              "th": "เจ้าของศูนย์กลางบริหารเครือข่าย ส่วนสาขาดำเนินการสอน ไม่ใช่การขาดสิทธิ์ และอัปเกรดแพ็กเกจก็ไม่ได้ทำให้ได้ฟีเจอร์นี้",
              "id": "Pemilik pusat mengelola rantai, cabang menjalankan pengajaran sehari-hari. Ini bukan kekurangan izin, dan meningkatkan paket pun tidak akan memberikannya.",
              "ms": "Pemilik pusat mentadbir rantaian, cawangan menjalankan pengajaran harian. Ini bukan kekurangan kebenaran, dan menaik taraf pakej pun tidak akan memberikannya.",
              "fr": "Le propriétaire du centre de gestion de chaîne, branche d’exploitation enseignante. Ce n’est pas un manque de droits et il ne met pas non plus à jour le forfait pour l’obtenir.",
              "es": "El propietario del centro de gestión de cadenas, la rama de operaciones docentes. No es por falta de derechos y tampoco actualiza el paquete para conseguirlo."
            }
          },
          {
            "question": {
              "vi": "Trung tâm chỉ có duy nhất một cơ sở thì nên làm gì?",
              "en": "What should a center with only one location do?",
              "zh": "总部只有一个校区时应该怎么做？",
              "th": "หากศูนย์กลางมีเพียงสาขาเดียว ควรทำอย่างไร?",
              "id": "Apa yang harus dilakukan jika pusat hanya punya satu lokasi?",
              "ms": "Apa yang perlu dibuat jika pusat hanya mempunyai satu lokasi?",
              "fr": "Que doit faire le centre s’il n’y a qu’une seule installation ?",
              "es": "¿Qué debería hacer el centro si solo hay una instalación?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không cần tạo chi nhánh, vận hành thẳng ở tài khoản trung tâm",
                  "en": "No need to create a branch — operate directly from the center account",
                  "zh": "不需要建分校，直接在总部账号运营",
                  "th": "ไม่ต้องสร้างสาขา ดำเนินงานตรงที่บัญชีศูนย์กลาง",
                  "id": "Tidak perlu membuat cabang, langsung operasikan di akun pusat",
                  "ms": "Tidak perlu cipta cawangan, terus beroperasi di akaun pusat",
                  "fr": "Pas besoin de créer des succursales, d’opérer directement sur un compte central",
                  "es": "No es necesario crear sucursales, operar directamente en una cuenta central"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Vẫn tạo một chi nhánh rồi vận hành trong đó",
                  "en": "Still create a branch and operate inside it",
                  "zh": "仍然要建一个分校，在其中运营",
                  "th": "ยังคงสร้างสาขาหนึ่งแล้วดำเนินงานภายในนั้น",
                  "id": "Tetap buat satu cabang lalu operasikan di dalamnya",
                  "ms": "Tetap cipta satu cawangan kemudian beroperasi di dalamnya",
                  "fr": "Créer quand même une branche puis y opérer",
                  "es": "Aun así, crear una sucursal y luego operar en ella"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chờ tới khi mở cơ sở thứ hai mới tạo chi nhánh",
                  "en": "Wait until opening a second location to create a branch",
                  "zh": "等到开第二个校区再建分校",
                  "th": "รอจนเปิดสาขาที่สองค่อยสร้างสาขา",
                  "id": "Tunggu sampai membuka lokasi kedua baru membuat cabang",
                  "ms": "Tunggu sehingga membuka lokasi kedua baru cipta cawangan",
                  "fr": "Attendez que la deuxième branche s’ouvre pour en créer une",
                  "es": "Espera a que se abra la segunda rama para crear una rama"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Liên hệ MoovPark để bật chế độ một cơ sở",
                  "en": "Contact MoovPark to enable single-location mode",
                  "zh": "联系 MoovPark 开启单校区模式",
                  "th": "ติดต่อ MoovPark เพื่อเปิดโหมดสาขาเดียว",
                  "id": "Hubungi MoovPark untuk mengaktifkan mode satu lokasi",
                  "ms": "Hubungi MoovPark untuk mengaktifkan mod satu lokasi",
                  "fr": "Contactez MoovPark pour activer le mode mono-installation",
                  "es": "Contacta MoovPark para activar el modo de instalación única"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chuỗi một điểm vẫn là chuỗi. Tạo muộn thì dữ liệu đã phát sinh phải chuyển sang.",
              "en": "A one-location chain is still a chain. Creating it late means already-generated data has to be migrated.",
              "zh": "只有一个校区的连锁也是连锁。建晚了，已经产生的数据就得迁移。",
              "th": "เครือข่ายที่มีจุดเดียวก็ยังเป็นเครือข่าย สร้างช้าไปข้อมูลที่เกิดขึ้นแล้วต้องย้าย",
              "id": "Rantai dengan satu lokasi tetap rantai. Membuatnya terlambat berarti data yang sudah ada harus dipindahkan.",
              "ms": "Rantaian satu lokasi tetap rantaian. Mencipta lewat bermaksud data yang sudah terhasil perlu dipindahkan.",
              "fr": "Une série à points uniques reste une chaîne. Si elle est créée tardivement, les données qui sont apparues doivent y être transférées.",
              "es": "Una serie de un solo punto sigue siendo una cadena. Si se crea tarde, los datos que han surgido deben transferirse a ella."
            }
          },
          {
            "question": {
              "vi": "Chi nhánh chưa khai tài khoản ngân hàng riêng thì điều gì xảy ra?",
              "en": "What happens if a branch has not declared its own bank account?",
              "zh": "分校还没有单独申报银行账户会怎样？",
              "th": "หากสาขายังไม่ได้แจ้งบัญชีธนาคารของตัวเอง จะเกิดอะไรขึ้น?",
              "id": "Apa yang terjadi jika cabang belum mendaftarkan rekening banknya sendiri?",
              "ms": "Apa yang berlaku jika cawangan belum mendaftarkan akaun bank sendiri?",
              "fr": "Que se passe-t-il si la succursale n’a pas ouvert son propre compte bancaire ?",
              "es": "¿Qué ocurre si la sucursal no ha declarado su propia cuenta bancaria?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chi nhánh không xác nhận được đăng ký nào",
                  "en": "The branch cannot confirm any registration",
                  "zh": "分校无法确认任何报名",
                  "th": "สาขาจะยืนยันการลงทะเบียนไม่ได้เลย",
                  "id": "Cabang tidak bisa mengonfirmasi pendaftaran apa pun",
                  "ms": "Cawangan tidak dapat mengesahkan sebarang pendaftaran",
                  "fr": "La succursale n’a confirmé aucun enregistrement",
                  "es": "La sucursal no ha confirmado ningún registro"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Chi nhánh tự dùng tài khoản của trung tâm gốc",
                  "en": "The branch automatically uses the root center's account",
                  "zh": "分校自动使用总部的账户",
                  "th": "สาขาใช้บัญชีของศูนย์กลางโดยอัตโนมัติ",
                  "id": "Cabang otomatis memakai rekening kantor pusat",
                  "ms": "Cawangan secara automatik menggunakan akaun pusat",
                  "fr": "La branche utilise le compte du centre d’origine",
                  "es": "La rama utiliza la cuenta del centro original"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Hệ thống báo lỗi cấu hình khi mở lớp",
                  "en": "The system shows a configuration error when opening a class",
                  "zh": "开班时系统报配置错误",
                  "th": "ระบบแจ้งข้อผิดพลาดการตั้งค่าเมื่อเปิดชั้นเรียน",
                  "id": "Sistem menampilkan galat konfigurasi saat membuka kelas",
                  "ms": "Sistem memaparkan ralat konfigurasi apabila membuka kelas",
                  "fr": "Système d’erreur de configuration lors de l’ouverture d’une classe",
                  "es": "Sistema de errores de configuración al abrir una clase"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Tiền được giữ lại tới khi khai xong tài khoản",
                  "en": "Money is held until the account is declared",
                  "zh": "钱会被扣留，直到申报账户为止",
                  "th": "เงินจะถูกกักไว้จนกว่าจะแจ้งบัญชีเสร็จ",
                  "id": "Uang ditahan sampai rekening didaftarkan",
                  "ms": "Wang ditahan sehingga akaun didaftarkan",
                  "fr": "L’argent est retenu jusqu’à ce que le compte soit terminé",
                  "es": "El dinero se retiene hasta que se complete la cuenta"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Đây là dự phòng cố ý. Khi chi nhánh bắt đầu tự hạch toán thì mới cần khai riêng.",
              "en": "This is an intentional fallback. A branch only needs its own account once it starts keeping its own books.",
              "zh": "这是刻意留的后备方案。只有分校开始自行做账时，才需要单独申报。",
              "th": "นี่คือแผนสำรองที่ตั้งใจไว้ สาขาจะต้องแจ้งบัญชีแยกก็ต่อเมื่อเริ่มทำบัญชีเองเท่านั้น",
              "id": "Ini cadangan yang disengaja. Cabang baru perlu rekening sendiri saat mulai membukukan sendiri.",
              "ms": "Ini sandaran yang disengajakan. Cawangan hanya perlu akaun sendiri apabila mula membuat akaun sendiri.",
              "fr": "Il s’agit d’une réserve délibérée. Lorsque la branche commence à s’auto-compter, elle doit déclarer séparément.",
              "es": "Esto es una reserva deliberada. Cuando la sucursal empieza a auto-contar, debe declarar por separado."
            }
          },
          {
            "question": {
              "vi": "Một cơ sở ngừng hoạt động thì nên xử lý thế nào?",
              "en": "How should a location that stops operating be handled?",
              "zh": "一个校区停止运营，应该怎么处理？",
              "th": "สถานที่หนึ่งหยุดดำเนินการ ควรจัดการอย่างไร?",
              "id": "Bagaimana seharusnya menangani lokasi yang berhenti beroperasi?",
              "ms": "Bagaimana lokasi yang berhenti beroperasi patut diuruskan?",
              "fr": "Comment un établissement devrait-il cesser d’opérer ?",
              "es": "¿Cómo debería dejar de funcionar un establecimiento?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Xoá chi nhánh đó cho gọn danh sách",
                  "en": "Delete the branch to keep the list tidy",
                  "zh": "删掉这个分校，让列表清爽一些",
                  "th": "ลบสาขานั้นเพื่อให้รายการดูเรียบร้อย",
                  "id": "Hapus cabang itu agar daftar terlihat rapi",
                  "ms": "Padam cawangan itu supaya senarai kelihatan kemas",
                  "fr": "Supprimez la branche pour une liste étroite",
                  "es": "Elimina la sucursal para obtener una lista estrecha"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Dừng nhận đăng ký mới, đóng các lớp, giữ nguyên bản ghi",
                  "en": "Stop accepting new registrations, close the classes, keep the records",
                  "zh": "停止接受新报名，关闭班级，保留记录",
                  "th": "หยุดรับลงทะเบียนใหม่ ปิดชั้นเรียนต่างๆ คงบันทึกไว้",
                  "id": "Hentikan pendaftaran baru, tutup kelas-kelasnya, jaga catatannya",
                  "ms": "Hentikan pendaftaran baharu, tutup kelas-kelas, kekalkan rekod",
                  "fr": "Arrêter d’accepter de nouvelles inscriptions, fermer les cours, tenir des dossiers",
                  "es": "Deja de aceptar nuevas inscripciones, cierra las clases, lleva registros"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chuyển toàn bộ dữ liệu sang chi nhánh khác rồi xoá",
                  "en": "Move all data to another branch, then delete it",
                  "zh": "把数据全部转移到另一分校，再删除",
                  "th": "ย้ายข้อมูลทั้งหมดไปสาขาอื่นแล้วลบ",
                  "id": "Pindahkan semua data ke cabang lain lalu hapus",
                  "ms": "Pindahkan semua data ke cawangan lain kemudian padam",
                  "fr": "Transférez toutes les données vers une autre branche et supprimez-les",
                  "es": "Transfiere todos los datos a otra sucursal y elimínalos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Để nguyên, không cần làm gì",
                  "en": "Leave it as is, no action needed",
                  "zh": "保持原样，不需要处理",
                  "th": "ปล่อยไว้เฉยๆ ไม่ต้องทำอะไร",
                  "id": "Biarkan saja, tidak perlu bertindak",
                  "ms": "Biarkan sahaja, tiada tindakan diperlukan",
                  "fr": "Laisse ça comme c’est, pas besoin de faire quoi que ce soit",
                  "es": "Déjalo como está, no hace falta hacer nada"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Lịch sử học phí, điểm danh và học viên neo vào chi nhánh. Xoá là mất đường tra cứu.",
              "en": "Tuition, attendance, and student history are anchored to the branch. Deleting it loses the ability to look anything up.",
              "zh": "学费、考勤和学员历史记录都挂在分校下面。删除就等于失去日后查询的路径。",
              "th": "ประวัติค่าเล่าเรียน การเข้าเรียน และนักเรียนผูกอยู่กับสาขา การลบคือการสูญเสียช่องทางตรวจสอบย้อนหลัง",
              "id": "Riwayat biaya kursus, kehadiran, dan siswa terikat pada cabang. Menghapusnya berarti kehilangan cara untuk menelusurinya.",
              "ms": "Sejarah yuran, kehadiran dan pelajar berpaut kepada cawangan. Memadamnya bermaksud kehilangan cara untuk rujukan kelak.",
              "fr": "Historique des frais de scolarité, de la fréquentation et des étudiants ancrés dans la branche. Supprimer, c’est perdre le chemin de la recherche.",
              "es": "Historial de tasas de matrícula, asistencia y estudiantes anclados a la sucursal. Eliminar es perder el camino hacia la búsqueda."
            }
          },
          {
            "question": {
              "vi": "Chi nhánh gửi thay đổi tài khoản ngân hàng. Khi nào tài khoản mới bắt đầu nhận tiền?",
              "en": "A branch submits a bank account change. When does the new account start receiving money?",
              "zh": "分校提交了银行账户变更。新账户何时开始收款？",
              "th": "สาขาส่งการเปลี่ยนแปลงบัญชีธนาคาร บัญชีใหม่จะเริ่มรับเงินเมื่อไร?",
              "id": "Cabang mengirim perubahan rekening bank. Kapan rekening baru mulai menerima uang?",
              "ms": "Cawangan menghantar perubahan akaun bank. Bila akaun baharu mula menerima wang?",
              "fr": "La succursale envoie le changement de compte bancaire. Quand le nouveau compte commence-t-il à recevoir de l’argent ?",
              "es": "La sucursal envía el cambio de cuenta bancaria. ¿Cuándo empieza a recibir dinero la nueva cuenta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Ngay khi chi nhánh bấm Lưu",
                  "en": "Immediately when the branch clicks Save",
                  "zh": "分校一点击保存就立即生效",
                  "th": "ทันทีที่สาขากดบันทึก",
                  "id": "Segera saat cabang mengklik Simpan",
                  "ms": "Serta-merta apabila cawangan menekan Simpan",
                  "fr": "Dès que la branche clique Enregistrer",
                  "es": "En cuanto la rama haga clic en Guardar"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Sau 24 giờ",
                  "en": "After 24 hours",
                  "zh": "24 小时之后",
                  "th": "หลังผ่านไป 24 ชั่วโมง",
                  "id": "Setelah 24 jam",
                  "ms": "Selepas 24 jam",
                  "fr": "Après 24 heures",
                  "es": "Después de 24 horas"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Sau khi trung tâm gốc duyệt",
                  "en": "After the root center approves it",
                  "zh": "总部审批之后",
                  "th": "หลังจากศูนย์กลางอนุมัติ",
                  "id": "Setelah kantor pusat menyetujuinya",
                  "ms": "Selepas pusat meluluskannya",
                  "fr": "Après que le centre raciculaire ait approuvé",
                  "es": "Después de que el centro de la raíz lo apruebe"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Sau khi kế toán chi nhánh xác nhận",
                  "en": "After the branch's accountant confirms it",
                  "zh": "分校会计确认之后",
                  "th": "หลังจากฝ่ายบัญชีของสาขายืนยัน",
                  "id": "Setelah akuntan cabang mengonfirmasinya",
                  "ms": "Selepas akauntan cawangan mengesahkannya",
                  "fr": "Après confirmation par la succursale, le comptable",
                  "es": "Después de que el contable de la sucursal lo confirme"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Trong thời gian chờ, thanh toán vẫn dùng danh sách tài khoản đang hoạt động.",
              "en": "While pending, payments still use the currently active account list.",
              "zh": "在待审期间，收款仍使用当前生效的账户列表。",
              "th": "ระหว่างรอ การชำระเงินยังคงใช้รายการบัญชีที่ใช้งานอยู่เดิม",
              "id": "Selama masih menunggu, pembayaran tetap memakai daftar rekening yang sedang aktif.",
              "ms": "Semasa menunggu, pembayaran masih menggunakan senarai akaun yang sedang aktif.",
              "fr": "Pendant la période d’attente, le paiement sera toujours effectué en utilisant la liste des comptes actifs.",
              "es": "Durante el periodo de espera, el pago seguirá realizándose utilizando la lista de cuentas activas."
            }
          },
          {
            "question": {
              "vi": "Quyền Chuẩn bị dữ liệu lương cho phép chi nhánh làm gì?",
              "en": "What does the Payroll data preparation permission allow a branch to do?",
              "zh": "准备薪资数据'权限允许分校做什么？",
              "th": "สิทธิ์การเตรียมข้อมูลเงินเดือนอนุญาตให้สาขาทำอะไรได้?",
              "id": "Apa yang diizinkan cabang lakukan dengan izin Persiapan data penggajian?",
              "ms": "Apa yang dibenarkan cawangan lakukan dengan kebenaran Penyediaan data gaji?",
              "fr": "Que permet la permission de préparation des données de paie à la succursale ?",
              "es": "¿Qué permite hacer el permiso de Preparación de Datos de Nómina a la sucursal?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Sửa lương cứng và đánh dấu đã chi",
                  "en": "Edit base salary and mark it as disbursed",
                  "zh": "修改底薪并标记已发放",
                  "th": "แก้เงินเดือนพื้นฐานและทำเครื่องหมายว่าจ่ายแล้ว",
                  "id": "Mengedit gaji pokok dan menandai sudah dicairkan",
                  "ms": "Mengubah gaji pokok dan menandakan sudah dibayar",
                  "fr": "Fixez un salaire strict et notez les dépenses",
                  "es": "Fijar el salario fijo y marcar los gastos"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tạo kỳ lương và khoá kỳ",
                  "en": "Create a payroll period and lock it",
                  "zh": "创建薪资周期并锁定",
                  "th": "สร้างงวดเงินเดือนและล็อกงวด",
                  "id": "Membuat periode penggajian dan menguncinya",
                  "ms": "Mencipta tempoh gaji dan menguncinya",
                  "fr": "Créer un salaire et des périodes de mandat",
                  "es": "Crear salario y periodos de mandato"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gửi đề xuất phụ cấp, thưởng, hoa hồng, khoản trừ hoặc điều chỉnh",
                  "en": "Submit proposals for allowances, bonuses, commissions, deductions, or adjustments",
                  "zh": "提交津贴、奖金、提成、扣款或调整的提案",
                  "th": "ส่งข้อเสนอเบี้ยเลี้ยง โบนัส ค่าคอมมิชชั่น รายการหัก หรือการปรับปรุง",
                  "id": "Mengirim usulan tunjangan, bonus, komisi, potongan, atau penyesuaian",
                  "ms": "Menghantar cadangan elaun, bonus, komisen, potongan atau pelarasan",
                  "fr": "Soumettez des propositions pour des allocations, primes, commissions, déductions ou ajustements",
                  "es": "Presenta propuestas de asignaciones, bonificaciones, comisiones, deducciones o ajustes"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xem lương của toàn chuỗi",
                  "en": "View payroll across the whole chain",
                  "zh": "查看整条连锁的薪资",
                  "th": "ดูเงินเดือนของทั้งเครือข่าย",
                  "id": "Melihat penggajian seluruh rantai",
                  "ms": "Melihat gaji seluruh rantaian",
                  "fr": "Voir le salaire de toute la chaîne",
                  "es": "Consulta el salario de toda la cadena"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chủ trung tâm vẫn giữ hợp đồng lương, kỳ lương, quyền duyệt và quyền chi tiền.",
              "en": "Root still holds the employment contract, payroll period, approval, and disbursement.",
              "zh": "劳动合同、薪资周期、审批和发放仍由总部掌管。",
              "th": "root ยังคงถือสัญญาจ้าง งวดเงินเดือน การอนุมัติ และการจ่ายเงิน",
              "id": "Root tetap memegang kontrak gaji, periode penggajian, persetujuan, dan pencairan.",
              "ms": "Root tetap memegang kontrak gaji, tempoh gaji, kelulusan dan pembayaran.",
              "fr": "Le propriétaire du centre conserve toujours le contrat salarial, la période salariale, les droits d’approbation et de paiement.",
              "es": "El propietario del centro conserva el contrato salarial, el periodo salarial, los derechos de aprobación y pago."
            }
          }
        ]
      }
    },
    {
      "slug": "shared-resources-people-across-chain",
      "title": {
        "vi": "Nguồn lực dùng chung: người của cả chuỗi",
        "en": "Shared resources: people across the chain",
        "zh": "共享资源：属于整个连锁的人员",
        "th": "ทรัพยากรร่วม: บุคลากรของทั้งเครือข่าย",
        "id": "Sumber daya bersama: orang-orang di seluruh rantai",
        "ms": "Sumber dikongsi: orang bagi seluruh rantaian",
        "fr": "Ressources partagées : les personnes de toute la chaîne",
        "es": "Recursos compartidos: personas de toda la cadena"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "people-records-and-import",
          "title": {
            "vi": "Giáo viên và học viên thuộc chuỗi, không thuộc chi nhánh",
            "en": "Teachers and students belong to the chain, not the branch",
            "zh": "教师和学员属于整个连锁，而非单个分校",
            "th": "ครูและนักเรียนเป็นของเครือข่าย ไม่ใช่ของสาขา",
            "id": "Guru dan siswa milik rantai, bukan milik cabang",
            "ms": "Guru dan pelajar milik rantaian, bukan milik cawangan",
            "fr": "Les enseignants et les élèves appartiennent à la chaîne, pas à la branche",
            "es": "Los profesores y alumnos pertenecen a la cadena, no a la rama"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Giáo viên và học viên thuộc chuỗi, không thuộc chi nhánh\n\n### Giáo viên và học viên thuộc chuỗi, không thuộc chi nhánh\n\nGiáo viên và học viên là dữ liệu dùng chung của cả chuỗi. Một giáo viên có thể dạy ở nhiều chi nhánh. Một học viên có thể chuyển lớp, học thử ở cơ sở khác hoặc tham gia nhiều dịch vụ trong cùng hệ thống. Vì vậy MoovPark giữ hồ sơ người ở tầng trung tâm để tránh mất lịch sử.\n\nNếu mỗi chi nhánh tự tạo lại giáo viên hoặc học viên, hệ thống sẽ xuất hiện hồ sơ trùng. Khi đó điểm danh, chứng chỉ, báo cáo học tập, hoá đơn và lịch sử liên hệ có thể bị chia nhỏ, rất khó đối soát sau này.\n\nHồ sơ dùng chung cũng là lý do hạn mức học viên tính trên toàn chuỗi chứ không tính riêng từng chi nhánh. Hệ thống chỉ đếm học viên đang theo học, nên học viên đã kết thúc khoá không chiếm chỗ. Tạo hồ sơ trùng vì vậy không chỉ làm rối báo cáo, nó còn ăn vào hạn mức của gói.\n\n#### Khi nào dùng bài này\n\nDùng khi bạn chuẩn bị tạo giáo viên/học viên mới, hoặc khi chi nhánh báo không tìm thấy người trong danh sách.\n\n#### Quy trình thao tác\n\n- Mở Giáo viên và tìm bằng tên, số điện thoại hoặc email.\n- Mở Học viên và tìm trước khi tạo mới.\n- Nếu đã có hồ sơ, dùng hồ sơ đó để phân công, ghi danh hoặc cập nhật thông tin.\n- Chỉ tạo mới khi chắc chắn chưa có hồ sơ trùng.\n\n#### Lỗi cần tránh\n\nĐừng tạo người mới chỉ vì tìm lần đầu không thấy. Hãy thử nhiều từ khoá, hỏi lại chi nhánh và kiểm thông tin liên hệ trước khi tạo hồ sơ mới.\n\n### Nhập học viên hàng loạt bằng Excel\n\nTrung tâm mới lên MoovPark thường có sẵn vài trăm học viên trong file Excel. Nhập tay từng người mất nhiều ngày và rất dễ sai. Màn Học viên có chức năng nhập hàng loạt từ Excel; làm đúng thì nửa buổi là xong cả trường.\n\nViệc nhập chạy qua hai bước tách rời. Bước một là xem trước: hệ thống đọc file, đối chiếu với dữ liệu đang có, rồi báo dòng nào thêm mới, dòng nào trùng, dòng nào sai định dạng. Chưa có gì được ghi vào hệ thống ở bước này. Bước hai mới ghi thật, và chỉ ghi những dòng bạn đã xem qua. Nhờ tách hai bước nên nhập sai không thành thảm hoạ: sửa file rồi xem trước lại.\n\nĐiều quan trọng nhất là hiểu hệ thống gom trùng theo cái gì. Phụ huynh gom theo địa chỉ email, không gom theo tên. Hai phụ huynh trùng tên nhưng khác email sẽ thành hai hồ sơ; một phụ huynh khai hai email khác nhau cũng thành hai hồ sơ. Học viên thì gom theo bộ ba tên, ngày sinh và phụ huynh. Vì vậy cột email phụ huynh và cột ngày sinh là hai cột phải làm sạch trước khi nhập, quan trọng hơn mọi cột khác.\n\nLuôn tải file mẫu từ chính hệ thống rồi điền vào đó. Tiêu đề cột trong file mẫu đổi theo ngôn ngữ đang dùng, nên file lấy từ nơi khác hoặc tự gõ tiêu đề rất dễ bị đọc sai cột.\n\n#### Khi nào dùng bài này\n\nDùng khi mới chuyển dữ liệu lên MoovPark, khi nhận danh sách đầu kỳ từ chi nhánh, hoặc khi cần thêm một lớp học viên mới cùng lúc.\n\n#### Quy trình thao tác\n\n- Mở Học viên.\n- Tải file mẫu từ hệ thống và điền dữ liệu vào đúng cột.\n- Làm sạch cột email phụ huynh và cột ngày sinh trước khi tải lên.\n- Tải file lên và đọc kỹ bảng xem trước: thêm mới bao nhiêu, trùng bao nhiêu, lỗi bao nhiêu.\n- Sửa các dòng lỗi ngay trong file rồi xem trước lại.\n- Xác nhận ghi vào hệ thống, sau đó tìm vài học viên bất kỳ để kiểm đã vào đúng.\n\n#### Lỗi cần tránh\n\nĐừng bỏ qua bảng xem trước rồi bấm ghi thẳng, vì đó là lúc duy nhất phát hiện được trùng và sai định dạng. Đừng tự gõ tiêu đề cột theo trí nhớ. Và đừng để trống email phụ huynh, vì thiếu email thì mỗi lần nhập lại sẽ sinh thêm một hồ sơ phụ huynh mới.",
            "en": "## Teachers and students belong to the chain, not the branch\n\n### Teachers and students belong to the chain, not the branch\n\nTeacher and student records live at the **root center**. A branch draws from that pool to assign classes and enroll students — it does not create its own separate profiles.\n\nThe important consequence: a teacher covering three branches still has exactly one profile. Duplicating it into three splits their teaching schedule into three fragments, and you lose the ability to see their total workload to avoid double-booking.\n\n#### A student moving to another location\n\nNo need to recreate anything. The student stays one profile, just enrolled into the new branch's class. Their entire attendance history, reports, and certificates follow that profile.\n\n#### Limits are counted chainwide\n\n- Both students and teachers are capped by the subscription plan, counted across the whole chain, not per branch.\n- Students only count people **currently enrolled**. Those who finished a course do not occupy a slot — so cleaning up end-of-term status is genuinely useful, not just paperwork.\n\n#### Bulk-importing students\n\nThere is a two-step Excel import flow: upload the file to preview, check which rows create new records and which match existing ones, then confirm the write.\n\nThe system detects duplicates as follows:\n\n- **Parents** are grouped by *email*.\n- **Students** are grouped by *name + date of birth + parent*.\n\nBecause parents are grouped by email, that is the most important column in the file. Leave it blank and every row becomes a separate parent, and later they will have to log in with multiple accounts to see their children.\n\n### Bulk-import students from Excel\n\nA center joining MoovPark usually arrives with a few hundred students already sitting in a spreadsheet. Typing them in one by one takes days and invites mistakes. The Students screen imports them in bulk from Excel; done right, a whole school is loaded in half a morning.\n\nThe import runs in two separate steps. Step one is the preview: the system reads the file, compares it against existing data, and reports which rows are new, which are duplicates, and which are malformed. Nothing is written yet. Step two performs the actual write, and only for rows you have already reviewed. Because the steps are separated, a bad file is not a disaster — fix it and preview again.\n\nThe thing to understand is how the system detects duplicates. Parents are matched by email address, not by name. Two parents with the same name but different emails become two records; one parent listed under two emails also becomes two records. Students are matched on the trio of name, date of birth, and parent. That makes the parent-email column and the date-of-birth column the two you must clean before importing — more important than any other column.\n\nAlways download the template from the system itself and fill that in. Column headers in the template follow the interface language, so a file taken from elsewhere, or headers typed from memory, are easily read into the wrong columns.\n\n#### When to use this\n\nWhen first migrating data into MoovPark, when a branch sends the start-of-term roster, or when a whole new class of students joins at once.\n\n#### Steps\n\n- Open Students.\n- Download the template from the system and fill in the correct columns.\n- Clean the parent-email and date-of-birth columns before uploading.\n- Upload and read the preview carefully: how many new, how many duplicates, how many errors.\n- Fix the failing rows in the file and preview again.\n- Confirm the write, then search for a few students at random to verify they landed correctly.\n\n#### Avoid\n\nDo not skip the preview and write straight through — that table is your only chance to catch duplicates and format errors. Do not type column headers from memory. And do not leave the parent email blank: without it, every re-import spawns another parent record.",
            "zh": "## 教师和学员属于整个连锁，而非单个分校\n\n### 教师和学员属于整个连锁，而非单个分校\n\n教师和学员的档案存放在**总部**。分校从这个资源池里调取人员来分班和报名，而不是自己建立独立档案。\n\n重要后果：一位老师即使在三家分校授课，也应该只有一份档案。若重复建成三份，教学安排就被拆成三段，你也无法查看其总工作量以避免排课冲突。\n\n#### 学员转到其他校区\n\n不需要重新建档。学员仍是同一份档案，只需转报到新分校的班级即可。考勤记录、报表和证书历史都跟随这份档案。\n\n#### 名额按全链计算\n\n- 学员和教师数量都受订阅套餐限制，按整条连锁计算，而不是按单个分校计算。\n- 学员只统计**在读中**的人数。已结课的学员不占名额——因此在学期末清理状态确实有用，不只是走流程。\n\n#### 批量导入学员\n\n有一个两步式 Excel 导入流程：先上传文件预览，检查哪些行会新建、哪些行会匹配已有记录，确认无误后再正式写入。\n\n系统按以下方式识别重复：\n\n- **家长**按*邮箱*归并。\n- **学员**按*姓名 + 出生日期 + 家长*归并。\n\n正因为家长按邮箱归并，邮箱是文件中最重要的一列。留空的话，每一行都会变成独立的家长，日后他们要用多个账号才能查看各自的孩子。\n\n#### 快速检查\n\n- 打开 打开\"教师\"页面。\n- 将「教师和学员属于整个连锁，而非单个分校」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/teachers`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 用 Excel 批量导入学员\n\n刚上 MoovPark 的中心，手上通常已经有几百名学员的表格。逐个手工录入要花好几天，而且极易出错。「学员」页面支持从 Excel 批量导入，做对了半个上午就能导完整所学校。\n\n导入分为两个彼此独立的步骤。第一步是预览：系统读取文件，与现有数据比对，报告哪些行是新增、哪些是重复、哪些格式有误。此时尚未写入任何数据。第二步才真正写入，且只写入你已经看过的行。正因为分成两步，文件出错不会酿成灾难——改好再预览一次即可。\n\n最关键的是理解系统如何判定重复。家长按邮箱地址归并，不按姓名归并。两位同名但邮箱不同的家长会成为两条档案；同一位家长填了两个邮箱，同样成为两条档案。学员则按姓名、出生日期、家长这三项组合归并。因此家长邮箱列和出生日期列是导入前必须清洗的两列，比其他任何一列都重要。\n\n务必从系统本身下载模板再填写。模板中的列标题会跟随当前界面语言，所以从别处拿来的文件或凭记忆自行输入的标题，很容易被读到错误的列上。\n\n#### 何时使用\n\n首次把数据迁移到 MoovPark 时、分校送来学期初名单时，或一次性新增一整个班的学员时。\n\n#### 操作步骤\n\n- 打开「学员」。\n- 从系统下载模板，把数据填进对应的列。\n- 上传前先清洗家长邮箱列和出生日期列。\n- 上传后仔细阅读预览表：新增多少、重复多少、错误多少。\n- 直接在文件中修正出错的行，然后重新预览。\n- 确认写入，随后随机搜索几名学员，核对是否正确入库。\n\n#### 需要避免\n\n不要跳过预览直接写入，那张表是发现重复和格式错误的唯一机会。不要凭记忆自行输入列标题。也不要把家长邮箱留空，缺少邮箱时每次重新导入都会再生成一条家长档案。",
            "th": "## ครูและนักเรียนเป็นของเครือข่าย ไม่ใช่ของสาขา\n\n### ครูและนักเรียนเป็นของเครือข่าย ไม่ใช่ของสาขา\n\nข้อมูลครูและนักเรียนอยู่ที่ **ศูนย์กลาง** สาขาดึงจากพูลนั้นมาใช้เพื่อมอบหมายเข้าชั้นเรียนและลงทะเบียน ไม่ได้สร้างโปรไฟล์แยกของตัวเอง\n\nผลที่สำคัญ: ครูที่สอนสามสาขายังคงมีโปรไฟล์เดียวเท่านั้น หากสร้างซ้ำเป็นสามโปรไฟล์ ตารางสอนจะถูกแยกออกเป็นสามส่วน และคุณจะไม่สามารถเห็นภาระงานรวมของครูเพื่อหลีกเลี่ยงการจัดตารางซ้อนกันได้\n\n#### นักเรียนย้ายไปสาขาอื่น\n\nไม่ต้องสร้างใหม่ นักเรียนยังคงเป็นโปรไฟล์เดียว เพียงลงทะเบียนเข้าชั้นเรียนของสาขาใหม่เท่านั้น ประวัติการเข้าเรียน รายงาน และใบรับรองทั้งหมดจะติดตามไปกับโปรไฟล์นั้น\n\n#### โควตาคำนวณจากทั้งเครือข่าย\n\n- ทั้งนักเรียนและครูถูกจำกัดตามแพ็กเกจสมาชิก โดยคำนวณรวมทั้งเครือข่าย ไม่ใช่แยกตามสาขา\n- นักเรียนนับเฉพาะคนที่ **กำลังเรียนอยู่** เท่านั้น คนที่จบคอร์สแล้วจะไม่กินโควตา — ดังนั้นการจัดการสถานะเมื่อจบเทอมจึงมีประโยชน์จริง ไม่ใช่แค่พิธีการ\n\n#### การนำเข้านักเรียนแบบกลุ่ม\n\nมีขั้นตอนนำเข้าจาก Excel สองขั้นตอน: อัปโหลดไฟล์เพื่อดูตัวอย่างก่อน ตรวจสอบว่าแถวไหนจะสร้างใหม่ แถวไหนซ้ำ แล้วจึงยืนยันการบันทึก\n\nระบบตรวจจับความซ้ำซ้อนดังนี้\n\n- **ผู้ปกครอง** รวมกลุ่มตาม *อีเมล*\n- **นักเรียน** รวมกลุ่มตาม *ชื่อ + วันเกิด + ผู้ปกครอง*\n\nเนื่องจากผู้ปกครองถูกรวมกลุ่มตามอีเมล คอลัมน์นี้จึงสำคัญที่สุดในไฟล์ หากปล่อยว่าง แต่ละแถวจะกลายเป็นผู้ปกครองแยกกัน และภายหลังพวกเขาต้องล็อกอินหลายบัญชีเพื่อดูลูกแต่ละคน\n\n### นำเข้านักเรียนจำนวนมากด้วย Excel\n\nศูนย์ที่เพิ่งขึ้นระบบ MoovPark มักมีรายชื่อนักเรียนหลายร้อยคนอยู่ในไฟล์ Excel อยู่แล้ว การพิมพ์ทีละคนใช้เวลาหลายวันและผิดพลาดง่ายมาก หน้าจอนักเรียนมีฟังก์ชันนำเข้าจำนวนมากจาก Excel หากทำถูกวิธี ครึ่งเช้าก็เสร็จทั้งโรงเรียน\n\nการนำเข้าแบ่งเป็นสองขั้นตอนที่แยกจากกัน ขั้นแรกคือดูตัวอย่าง ระบบจะอ่านไฟล์ เทียบกับข้อมูลที่มีอยู่ แล้วรายงานว่าแถวใดเป็นข้อมูลใหม่ แถวใดซ้ำ แถวใดรูปแบบผิด ขั้นนี้ยังไม่มีการบันทึกอะไรลงระบบ ขั้นที่สองจึงบันทึกจริง และบันทึกเฉพาะแถวที่คุณตรวจแล้ว เพราะแยกสองขั้นตอน ไฟล์ผิดจึงไม่กลายเป็นหายนะ แก้ไฟล์แล้วดูตัวอย่างใหม่ได้\n\nสิ่งสำคัญที่สุดคือเข้าใจว่าระบบรวมข้อมูลซ้ำด้วยอะไร ผู้ปกครองรวมตามที่อยู่อีเมล ไม่ได้รวมตามชื่อ ผู้ปกครองสองคนชื่อเหมือนกันแต่อีเมลต่างกันจะกลายเป็นสองระเบียน ผู้ปกครองคนเดียวที่กรอกสองอีเมลก็กลายเป็นสองระเบียนเช่นกัน ส่วนนักเรียนรวมตามสามอย่างประกอบกัน คือ ชื่อ วันเกิด และผู้ปกครอง ดังนั้นคอลัมน์อีเมลผู้ปกครองและคอลัมน์วันเกิดคือสองคอลัมน์ที่ต้องทำความสะอาดก่อนนำเข้า สำคัญกว่าคอลัมน์อื่นทั้งหมด\n\nให้ดาวน์โหลดไฟล์ต้นแบบจากระบบเองเสมอแล้วกรอกลงในไฟล์นั้น หัวคอลัมน์ในไฟล์ต้นแบบเปลี่ยนตามภาษาที่ใช้งานอยู่ ไฟล์ที่เอามาจากที่อื่นหรือหัวคอลัมน์ที่พิมพ์เองจึงถูกอ่านผิดคอลัมน์ได้ง่าย\n\n#### ใช้บทเรียนนี้เมื่อใด\n\nเมื่อเพิ่งย้ายข้อมูลขึ้น MoovPark เมื่อได้รับรายชื่อต้นเทอมจากสาขา หรือเมื่อต้องเพิ่มนักเรียนทั้งชั้นพร้อมกัน\n\n#### ขั้นตอน\n\n- เปิดหน้านักเรียน\n- ดาวน์โหลดไฟล์ต้นแบบจากระบบ แล้วกรอกข้อมูลให้ตรงคอลัมน์\n- ทำความสะอาดคอลัมน์อีเมลผู้ปกครองและคอลัมน์วันเกิดก่อนอัปโหลด\n- อัปโหลดแล้วอ่านตารางดูตัวอย่างอย่างละเอียด ว่าใหม่กี่แถว ซ้ำกี่แถว ผิดกี่แถว\n- แก้แถวที่ผิดในไฟล์แล้วดูตัวอย่างอีกครั้ง\n- ยืนยันการบันทึก จากนั้นสุ่มค้นหานักเรียนสองสามคนเพื่อตรวจว่าเข้าถูกต้อง\n\n#### สิ่งที่ต้องเลี่ยง\n\nอย่าข้ามตารางดูตัวอย่างแล้วกดบันทึกทันที เพราะนั่นคือโอกาสเดียวที่จะพบข้อมูลซ้ำและรูปแบบผิด อย่าพิมพ์หัวคอลัมน์เองตามความจำ และอย่าปล่อยอีเมลผู้ปกครองว่าง เพราะเมื่อไม่มีอีเมล การนำเข้าซ้ำแต่ละครั้งจะสร้างระเบียนผู้ปกครองใหม่เพิ่มขึ้นอีก",
            "id": "## Guru dan siswa milik rantai, bukan milik cabang\n\n### Guru dan siswa milik rantai, bukan milik cabang\n\nData guru dan siswa berada di **kantor pusat**. Cabang mengambil dari pool tersebut untuk menugaskan ke kelas dan mendaftarkan siswa, bukan membuat profil terpisah sendiri.\n\nKonsekuensi pentingnya: seorang guru yang mengajar di tiga cabang tetap hanya punya satu profil. Membuat duplikat menjadi tiga akan memecah jadwal mengajarnya menjadi tiga bagian, dan Anda kehilangan kemampuan melihat total beban kerjanya untuk menghindari jadwal bentrok.\n\n#### Siswa pindah lokasi\n\nTidak perlu membuat ulang. Siswa tetap satu profil, hanya didaftarkan ke kelas cabang baru. Seluruh riwayat kehadiran, laporan, dan sertifikat mengikuti profil tersebut.\n\n#### Batas dihitung se-rantai\n\n- Siswa dan guru sama-sama dibatasi oleh paket langganan, dihitung untuk seluruh rantai, bukan per cabang.\n- Siswa hanya menghitung yang **sedang aktif belajar**. Yang sudah menyelesaikan kursus tidak menempati slot — sehingga membersihkan status akhir semester benar-benar berguna, bukan sekadar formalitas.\n\n#### Impor siswa massal\n\nAda alur impor Excel dua langkah: unggah file untuk pratinjau, periksa baris mana yang membuat data baru dan mana yang cocok dengan data lama, baru kemudian konfirmasi penyimpanan.\n\nSistem mendeteksi duplikat sebagai berikut:\n\n- **Orang tua** dikelompokkan berdasarkan *email*.\n- **Siswa** dikelompokkan berdasarkan *nama + tanggal lahir + orang tua*.\n\nKarena orang tua dikelompokkan berdasarkan email, itu adalah kolom terpenting dalam file. Jika dikosongkan, setiap baris menjadi orang tua terpisah, dan nanti mereka harus login dengan banyak akun untuk melihat masing-masing anaknya.\n\n### Impor siswa massal dari Excel\n\nPusat yang baru naik ke MoovPark biasanya sudah memegang ratusan siswa dalam berkas Excel. Mengetik satu per satu memakan berhari-hari dan mudah salah. Layar Siswa punya fungsi impor massal dari Excel; bila dikerjakan benar, setengah pagi selesai satu sekolah.\n\nImpor berjalan dalam dua langkah terpisah. Langkah pertama adalah pratinjau: sistem membaca berkas, membandingkannya dengan data yang ada, lalu melaporkan baris mana yang baru, mana yang duplikat, dan mana yang formatnya salah. Belum ada yang tertulis ke sistem pada tahap ini. Langkah kedua barulah menulis sungguhan, dan hanya untuk baris yang sudah Anda periksa. Karena dipisah dua langkah, berkas yang salah bukan bencana — perbaiki lalu pratinjau lagi.\n\nHal terpenting adalah memahami dasar penggabungan duplikat. Orang tua digabung berdasarkan alamat email, bukan nama. Dua orang tua bernama sama dengan email berbeda menjadi dua data; satu orang tua dengan dua email juga menjadi dua data. Siswa digabung berdasarkan tiga hal sekaligus: nama, tanggal lahir, dan orang tua. Karena itu kolom email orang tua dan kolom tanggal lahir wajib dibersihkan sebelum impor, lebih penting daripada kolom mana pun.\n\nSelalu unduh berkas contoh dari sistem lalu isi di situ. Judul kolom pada berkas contoh mengikuti bahasa antarmuka, sehingga berkas dari sumber lain atau judul yang diketik sendiri mudah terbaca ke kolom yang keliru.\n\n#### Kapan memakai materi ini\n\nSaat memindahkan data ke MoovPark pertama kali, saat cabang mengirim daftar awal semester, atau saat satu kelas siswa baru masuk sekaligus.\n\n#### Langkah kerja\n\n- Buka Siswa.\n- Unduh berkas contoh dari sistem dan isi pada kolom yang benar.\n- Bersihkan kolom email orang tua dan tanggal lahir sebelum mengunggah.\n- Unggah lalu baca tabel pratinjau dengan teliti: berapa baru, berapa duplikat, berapa error.\n- Perbaiki baris yang gagal di dalam berkas lalu pratinjau ulang.\n- Konfirmasi penulisan, kemudian cari beberapa siswa secara acak untuk memastikan datanya benar.\n\n#### Hindari\n\nJangan lewati pratinjau lalu langsung menulis, karena tabel itu satu-satunya kesempatan menangkap duplikat dan kesalahan format. Jangan mengetik judul kolom dari ingatan. Dan jangan mengosongkan email orang tua: tanpa email, setiap impor ulang melahirkan satu data orang tua baru lagi.",
            "ms": "## Guru dan pelajar milik rantaian, bukan milik cawangan\n\n### Guru dan pelajar milik rantaian, bukan milik cawangan\n\nRekod guru dan pelajar berada di **pusat**. Cawangan mengambil daripada kumpulan itu untuk ditugaskan ke kelas dan didaftarkan, bukan mencipta profil berasingan sendiri.\n\nKesan pentingnya: seorang guru yang mengajar di tiga cawangan tetap hanya mempunyai satu profil. Mencipta pendua menjadi tiga akan memecahkan jadual mengajarnya kepada tiga bahagian, dan anda kehilangan keupayaan melihat jumlah beban kerjanya untuk mengelakkan pertindihan jadual.\n\n#### Pelajar berpindah lokasi\n\nTidak perlu cipta semula. Pelajar kekal satu profil, hanya didaftarkan ke kelas cawangan baharu. Seluruh sejarah kehadiran, laporan dan sijil mengikut profil tersebut.\n\n#### Had dikira seluruh rantaian\n\n- Pelajar dan guru kedua-duanya dihadkan mengikut pakej langganan, dikira untuk seluruh rantaian, bukan setiap cawangan.\n- Pelajar hanya mengira yang **sedang belajar**. Mereka yang telah tamat kursus tidak menduduki slot — jadi mengemas kini status akhir penggal memang berguna, bukan sekadar formaliti.\n\n#### Import pelajar secara pukal\n\nTerdapat aliran import Excel dua langkah: muat naik fail untuk pratonton, semak baris mana mencipta rekod baharu dan mana sepadan dengan rekod sedia ada, kemudian sahkan penyimpanan.\n\nSistem mengesan pendua seperti berikut:\n\n- **Ibu bapa** dikumpulkan mengikut *e-mel*.\n- **Pelajar** dikumpulkan mengikut *nama + tarikh lahir + ibu bapa*.\n\nKerana ibu bapa dikumpulkan mengikut e-mel, itu ialah lajur paling penting dalam fail. Jika dibiarkan kosong, setiap baris menjadi ibu bapa berasingan, dan kemudian mereka perlu log masuk dengan pelbagai akaun untuk melihat setiap anak mereka.\n\n### Import pelajar pukal daripada Excel\n\nPusat yang baru naik ke MoovPark biasanya sudah memegang beberapa ratus pelajar dalam fail Excel. Menaip seorang demi seorang mengambil berhari-hari dan mudah tersilap. Skrin Pelajar mempunyai fungsi import pukal daripada Excel; jika dibuat betul, setengah pagi siap satu sekolah.\n\nImport berjalan dalam dua langkah berasingan. Langkah pertama ialah pratonton: sistem membaca fail, membandingkannya dengan data sedia ada, lalu melaporkan baris mana baharu, mana pendua, dan mana formatnya salah. Belum ada apa-apa ditulis ke sistem pada tahap ini. Langkah kedua barulah menulis sebenar, dan hanya bagi baris yang telah anda semak. Kerana dipisahkan dua langkah, fail yang salah bukan malapetaka — betulkan lalu pratonton semula.\n\nPerkara paling penting ialah memahami asas sistem mengesan pendua. Ibu bapa dicantum mengikut alamat e-mel, bukan mengikut nama. Dua ibu bapa bernama sama tetapi e-mel berbeza menjadi dua rekod; seorang ibu bapa dengan dua e-mel juga menjadi dua rekod. Pelajar pula dicantum mengikut tiga perkara serentak: nama, tarikh lahir dan ibu bapa. Justeru lajur e-mel ibu bapa dan lajur tarikh lahir wajib dibersihkan sebelum import, lebih penting daripada mana-mana lajur lain.\n\nSentiasa muat turun fail contoh daripada sistem itu sendiri lalu isikan di situ. Tajuk lajur pada fail contoh mengikut bahasa antara muka, jadi fail daripada sumber lain atau tajuk yang ditaip sendiri mudah terbaca ke lajur yang salah.\n\n#### Bila guna bahan ini\n\nSemasa mula memindahkan data ke MoovPark, apabila cawangan menghantar senarai awal penggal, atau apabila satu kelas pelajar baharu masuk serentak.\n\n#### Langkah kerja\n\n- Buka Pelajar.\n- Muat turun fail contoh daripada sistem dan isi pada lajur yang betul.\n- Bersihkan lajur e-mel ibu bapa dan tarikh lahir sebelum memuat naik.\n- Muat naik lalu baca jadual pratonton dengan teliti: berapa baharu, berapa pendua, berapa ralat.\n- Betulkan baris yang gagal di dalam fail lalu pratonton semula.\n- Sahkan penulisan, kemudian cari beberapa pelajar secara rawak untuk mengesahkan data masuk dengan betul.\n\n#### Elakkan\n\nJangan langkau pratonton lalu terus menulis, kerana jadual itu satu-satunya peluang menangkap pendua dan ralat format. Jangan taip tajuk lajur mengikut ingatan. Dan jangan biarkan e-mel ibu bapa kosong: tanpa e-mel, setiap import semula akan melahirkan satu rekod ibu bapa baharu lagi.",
            "fr": "## Les enseignants et les élèves appartiennent à la chaîne, pas à la branche\n\n### Enseignants et élèves appartenant à la chaîne, pas affiliés\n\nLes enseignants et les élèves sont les données partagées de toute la chaîne. Un enseignant peut enseigner dans plusieurs branches. Un élève peut changer de classe, essayer d’apprendre sur un autre campus, ou participer à plusieurs services dans le même système. Ainsi, MoovPark tenir un registre des personnes au rez-de-chaussée centrale pour éviter de perdre l’historique. \n\nSi chaque branche recrée les enseignants ou les élèves par elle-même, le système apparaîtra comme des documents en double. À ce moment-là, la présence, les certificats, les rapports académiques, les factures et l’historique des contacts peuvent être décomposés, ce qui est très difficile à concilier par la suite. \n\nLes enregistrements partagés sont aussi la raison pour laquelle le quota d’étudiants est calculé sur toute la chaîne, et non sur chaque branche. Le système ne compte que les étudiants qui étudient, donc ceux qui ont terminé le cours n’occupent pas d’espace. Créer des enregistrements en double pour non seulement embrouiller le rapport, mais aussi réduire la limite du paquet. \n\n#### Quand utiliser cet article\n\nUtilisé lorsque vous êtes sur le point de créer un nouvel enseignant/élève, ou lorsque la branche ne trouve personne sur la liste. \n\n#### Processus d’opération\n\n- Ouvrir Enseignant et rechercher par nom, numéro de téléphone ou e-mail. \n- Ouvrir l’Étudiant et le trouver avant d’en créer un nouveau. \n- Si vous avez déjà un profil, utilisez-le pour attribuer, s’inscrire ou mettre à jour des informations. \n- N’en créer de nouveaux que lorsqu’il est certain qu’il n’y a pas de doublons. \n\n#### Erreurs à éviter\n\nNe créez pas une nouvelle personne simplement parce que vous ne la trouvez pas la première fois. Essayez plusieurs mots-clés, demandez à nouveau à l’agence et vérifiez les coordonnées avant de créer un nouveau profil. \n\n### Promotion d’élèves importés avec Excel\n\nLe nouveau centre MoovPark compte généralement plusieurs centaines d’élèves disponibles dans des fichiers Excel. Saisir à la main prend de nombreux jours et il est très facile de faire des erreurs. La section Élèves a pour fonction d’importation massive depuis Excel ; si vous le faites correctement, la moitié du temps sera faite pour toute l’école. \n\nL’importation s’effectue en deux étapes distinctes. La première étape est une prévisualisation : le système lit le fichier, le compare aux données existantes, puis indique quelles lignes sont nouvelles, lesquelles sont identiques et lesquelles sont mal formatées. Rien n’a été enregistré dans le système à cette étape. La deuxième étape consiste à enregistrer réellement, et seules les lignes que vous avez vues sont enregistrées. Grâce à la séparation des deux étapes, une erreur de saisie ne devient pas un désastre : corrigez le fichier puis prévisualisez-le à nouveau. \n\nLa chose la plus importante est de comprendre ce qui est dupliqué par le système. Les parents sont collectés par adresse e-mail, et non par nom. Deux parents portant le même nom mais des emails différents formeront deux enregistrements ; un parent déclare deux e-mails différents dans deux enregistrements. Les élèves collectent par trois noms : date de naissance et parent. Par conséquent, la colonne email du parent et celle de l’anniversaire sont deux colonnes à nettoyer avant d’entrer, ce qui est plus important que toutes les autres colonnes. \n\nTéléchargez toujours le fichier exemple depuis le système lui-même et remplissez-le. Les en-têtes de colonne dans le fichier type changent selon la langue utilisée, donc les fichiers pris ailleurs ou tapés vous-même dans les en-têtes sont très faciles à mal lire les colonnes. \n\n#### Quand utiliser cet article\n\nUtilisé lorsque les données sont nouvellement transférées à la MoovPark, lors de la réception de la liste initiale de la branche, ou lorsqu’une nouvelle promotion d’étudiants est nécessaire en même temps. \n\n#### Processus d’opération\n\n- Étudiants ouverts. \n- Télécharger le fichier d’exemple depuis le système et remplir les données dans la bonne colonne. \n- Nettoyer la colonne des emails parent et la colonne de la date de naissance avant de télécharger. \n- Téléchargez le fichier et lisez attentivement la table d’aperçu : combien de nouvelles additions, combien de duplicates, combien d’erreurs. \n- Corrigez les lignes d’erreur directement dans le fichier et prévisualisez-les à nouveau. \n- Confirmer l’entrée dans le système, puis trouver quelques praticiens pour vérifier qu’ils ont bien saisi. \n\n#### Erreurs à éviter\n\nNe saute pas le panneau d’aperçu et ne clique pas directement sur écriture, car c’est la seule fois où des doublons et des mauvais formatages sont détectés. Ne tape pas les en-têtes de colonne par mémoire. Et ne laisse pas l’email du parent vide, car manquer un email générera un nouveau profil parent à chaque fois que tu le saisis.",
            "es": "## Los profesores y alumnos pertenecen a la cadena, no a la sucursal\n\n### Profesores y estudiantes pertenecientes a la cadena, no afiliados\n\nProfesores y estudiantes son los datos compartidos de toda la cadena. Un profesor puede enseñar en varias ramas. Un estudiante puede cambiar de clase, intentar aprender en otro campus o participar en varios servicios dentro del mismo sistema. Así MoovPark llevar un registro de las personas en la planta central para evitar perder historia. \n\nSi cada rama recrea a profesores o estudiantes por sí sola, el sistema aparecerá como registros duplicados. En ese momento, la asistencia, los certificados, los informes académicos, las facturas y el historial de contactos pueden desglosarse, lo cual es muy difícil de conciliar después. \n\nLos registros compartidos también son la razón por la que la cuota de estudiantes se calcula a lo largo de toda la cadena, no en cada rama. El sistema solo cuenta a los estudiantes que están estudiando, por lo que los estudiantes que han terminado el curso no ocupan espacio. Crear registros duplicados para que no solo confunda el informe, sino que también reduzca el límite del paquete. \n\n#### Cuándo usar este artículo\n\nSe usa cuando estás a punto de crear un nuevo profesor o alumno, o cuando la sucursal no encuentra a alguien en la lista. \n\n#### Proceso de Operación\n\n- Abrir Profesor y buscar por nombre, número de teléfono o correo electrónico. \n- Abre el Estudiante y búscalo antes de crear uno nuevo. \n- Si ya tienes un perfil, úsalo para asignar, inscribirte o actualizar información. \n- Solo crear nuevos cuando se asegure de que no hay registros duplicados. \n\n#### Errores que evitar\n\nNo crees a una persona nueva solo porque no la encuentres la primera vez. Prueba varias palabras clave, vuelve a preguntar a la sucursal y revisa la información de contacto antes de crear un perfil nuevo. \n\n### Estudiantes importados por lotes con Excel\n\nEl nuevo centro de MoovPark suele tener varios cientos de estudiantes disponibles en archivos de Excel. Introducir a mano lleva muchos días y es muy fácil cometer errores. La sección de Estudiantes tiene la función de importación masiva desde Excel; si lo haces bien, la mitad del tiempo se hará para todo el colegio. \n\nLa importación se realiza en dos pasos separados. El primer paso es una vista previa: el sistema lee el archivo, lo compara con los datos existentes y luego informa qué líneas son nuevas, cuáles son iguales y cuáles están mal formateadas. En este paso no se ha registrado nada en el sistema. El segundo paso es grabar realmente, y solo se registran las líneas que has visto. Gracias a la separación de los dos pasos, una entrada incorrecta no se convierte en un desastre: arregla el archivo y luego lo previsualiza de nuevo. \n\nLo más importante es entender con qué se duplica el sistema. Los padres se recogen por dirección de correo electrónico, no por nombre. Dos padres con el mismo nombre pero correos diferentes forman dos registros; uno de los padres declara dos correos diferentes en dos registros. Los estudiantes recogen por tres nombres, fecha de nacimiento y padre o madre. Por lo tanto, la columna de correo electrónico del padre y la columna de cumpleaños son dos columnas que deben limpiarse antes de introducir, más importantes que todas las demás columnas. \n\nDescarga siempre el archivo de muestra desde el propio sistema y rellenarlo. Las cabeceras de las columnas en el archivo de muestra cambian según el idioma que se utilice, así que los archivos tomados de otro sitio o los encabezados escritos tú mismo son muy fáciles de malinterpretar las columnas. \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando los datos se transfieren recientemente al MoovPark, al recibir la lista inicial de la sucursal o cuando se necesita una nueva clase de estudiantes al mismo tiempo. \n\n#### Proceso de Operación\n\n- Estudiantes abiertos. \n- Descargar el archivo de muestra del sistema y rellenar los datos en la columna correcta. \n- Limpiar la columna de correo padre y la columna de fecha de nacimiento antes de subir. \n- Sube el archivo y lee detenidamente la tabla de previsualización: cuántas nuevas adiciones, cuántos duplicados, cuántos errores. \n- Corregir las líneas de error directamente en el archivo y previsualizarlo de nuevo. \n- Confirmar la entrada en el sistema y luego buscar a unos pocos profesionales para comprobar que han introducido correctamente. \n\n#### Errores que evitar\n\nNo te saltes el panel de vista previa y hagas clic en escribir directamente, porque es la única vez que detectan duplicados y errores de formato. No escribas los encabezados de las columnas de memoria. Y no dejes el correo del padre en blanco, porque faltar un correo generará un nuevo perfil padre cada vez que lo vuelvas a introducir."
          },
          "practicePath": "/admin/teachers",
          "practiceLabel": {
            "vi": "Mở Giáo viên và Học viên",
            "en": "Open Teachers and Students screens",
            "zh": "打开教师和学员页面",
            "th": "เปิดหน้าครูและนักเรียน",
            "id": "Buka layar Guru dan Siswa",
            "ms": "Buka skrin Guru dan Pelajar",
            "fr": "Enseignants et élèves ouverts",
            "es": "Profesores y estudiantes abiertos"
          },
          "durationSec": 540,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Giáo viên và học viên thuộc chuỗi, không thuộc chi nhánh",
                "en": "Teachers and students belong to the chain, not the branch",
                "zh": "教师和学员属于整个连锁，而非单个分校",
                "th": "ครูและนักเรียนเป็นของเครือข่าย ไม่ใช่ของสาขา",
                "id": "Guru dan siswa milik rantai, bukan milik cabang",
                "ms": "Guru dan pelajar milik rantaian, bukan milik cawangan"
              },
              "practicePath": "/admin/teachers",
              "practiceLabel": {
                "vi": "Mở Giáo viên và Học viên",
                "en": "Open Teachers and Students screens",
                "zh": "打开教师和学员页面",
                "th": "เปิดหน้าครูและนักเรียน",
                "id": "Buka layar Guru dan Siswa",
                "ms": "Buka skrin Guru dan Pelajar"
              }
            },
            {
              "title": {
                "vi": "Nhập học viên hàng loạt bằng Excel",
                "en": "Bulk-import students from Excel",
                "zh": "用 Excel 批量导入学员",
                "th": "นำเข้านักเรียนจำนวนมากด้วย Excel",
                "id": "Impor siswa massal dari Excel",
                "ms": "Import pelajar pukal daripada Excel"
              },
              "practicePath": "/admin/students",
              "practiceLabel": {
                "vi": "Mở Học viên",
                "en": "Open Students",
                "zh": "打开学员",
                "th": "เปิดหน้านักเรียน",
                "id": "Buka Siswa",
                "ms": "Buka Pelajar"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        },
        {
          "slug": "staff-recruitment-and-training",
          "title": {
            "vi": "Sáu vai trò nhân viên, chọn cái nào",
            "en": "Six staff roles — which one to pick",
            "zh": "六种员工角色，该选哪一种",
            "th": "บทบาทพนักงานหกแบบ เลือกแบบไหนดี",
            "id": "Enam peran staf, pilih yang mana",
            "ms": "Enam peranan kakitangan, pilih yang mana",
            "fr": "Six postes d’employés, lequel choisir",
            "es": "Seis puestos de empleados, cuál elegir"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Sáu vai trò nhân viên, chọn cái nào\n\n### Sáu vai trò nhân viên, chọn cái nào\n\nVai trò nhân viên quyết định người đó thấy menu nào và được thao tác gì. Trong vận hành trung tâm, các vai trò thường gặp gồm lễ tân, học vụ, tư vấn tuyển sinh, kế toán, nhân sự và nhân viên quét cổng. Mỗi vai trò phục vụ một nhóm việc khác nhau.\n\nChọn vai trò theo công việc hằng ngày, không chọn theo chức danh ngoài đời. Ví dụ người xử lý đăng ký và hỗ trợ phụ huynh nên dùng vai trò lễ tân. Người tạo chương trình, khoá học và lớp nên dùng vai trò học vụ. Người kiểm hoá đơn và gói cước nên dùng vai trò kế toán.\n\n#### Khi nào dùng bài này\n\nDùng khi tạo nhân viên mới, đổi vị trí làm việc hoặc kiểm vì sao một nhân viên không thấy menu cần dùng.\n\n#### Quy trình thao tác\n\n- Mở Nhân sự.\n- Mở form tạo hoặc sửa nhân viên.\n- Chọn vai trò theo việc người đó làm trên MoovPark.\n- Lưu lại và yêu cầu nhân viên đăng nhập lại nếu menu chưa cập nhật.\n\n#### Lỗi cần tránh\n\nĐừng cấp vai trò cao hơn chỉ để tiện. Người thấy quá nhiều dữ liệu dễ thao tác nhầm, đặc biệt với hoá đơn, lương, chứng chỉ và thông tin học viên.\n\n### Tuyển dụng qua kênh tuyển dụng MoovPark\n\nMàn Tuyển dụng giúp trung tâm giữ tin tuyển dụng, hồ sơ ứng viên, lịch phỏng vấn và kết quả xử lý ở một nơi. Đây là cách tránh việc CV nằm rải rác trong email, tin nhắn cá nhân hoặc bảng tính riêng.\n\nMột quy trình tuyển dụng rõ ràng giúp ca sau biết ứng viên đang ở bước nào: mới nhận hồ sơ, đã hẹn phỏng vấn, đang chờ kết quả hay đã trúng tuyển. Khi ứng viên đạt, trung tâm mới chuyển họ thành giáo viên hoặc nhân viên chính thức.\n\n#### Khi nào dùng bài này\n\nDùng khi cần đăng tin tuyển giáo viên/nhân viên, nhận hồ sơ từ kênh tuyển dụng hoặc theo dõi ứng viên đang phỏng vấn.\n\n#### Quy trình thao tác\n\n- Mở Tuyển dụng.\n- Kiểm danh sách tin tuyển dụng và ứng viên.\n- Mở một hồ sơ ứng viên để xem nguồn, trạng thái, lịch phỏng vấn và ghi chú.\n- Cập nhật trạng thái sau mỗi lần liên hệ.\n- Chỉ tạo tài khoản nhân sự/giáo viên khi đã có quyết định rõ.\n\n#### Lỗi cần tránh\n\nĐừng để ứng viên tiềm năng chỉ nằm trong tin nhắn riêng của một người. Khi người đó nghỉ hoặc đổi ca, trung tâm sẽ mất lịch sử tuyển dụng.\n\n### Tự soạn tài liệu đào tạo cho nhân sự\n\nAcademy nội bộ là nơi trung tâm tự tạo khoá đào tạo riêng cho nhân sự của mình. Khoá này không nằm trong danh mục công khai trên academy.moovpark.com; nó dùng để hướng dẫn quy trình nội bộ như cách tiếp nhận khách, xử lý đăng ký, kiểm hoá đơn, quét cổng hoặc chăm sóc phụ huynh.\n\nMàn Academy nội bộ cho phép tạo khoá, đặt tên, đường dẫn ngắn, tóm tắt, mô tả, ảnh đại diện, đối tượng học, chế độ truy cập, cấp độ và trạng thái xuất bản. Trong chi tiết khoá, bạn có thể soạn chương, bài và gắn tài liệu cho nhân viên học.\n\n#### Khi nào dùng bài này\n\nDùng khi một quy trình phải hướng dẫn lặp đi lặp lại, hoặc khi trung tâm muốn hướng dẫn nhân sự mới nhanh hơn.\n\n#### Quy trình thao tác\n\n- Mở Academy nội bộ.\n- Tạo khoá hoặc sửa khoá hiện có.\n- Điền tên, mô tả, ảnh đại diện và đối tượng học.\n- Soạn ít nhất một chương và một bài học.\n- Kiểm nội dung trước khi bật trạng thái xuất bản.\n\n#### Lỗi cần tránh\n\nĐừng xuất bản khoá chỉ có tên nhưng chưa có bài học rõ ràng. Nhân viên cần biết phải làm gì sau khi mở khoá.",
            "en": "## Six staff roles — which one to pick\n\n### Six staff roles — which one to pick\n\n- **Reception** — students, registrations, MoovPass. The most-used role.\n- **Academic affairs** — programs, courses, classes, lessons.\n- **Sales** — the admissions funnel, following up with interested leads.\n- **Accounting** — tuition invoices and purchase history.\n- **HR** — job postings, candidate profiles, interviews.\n- **Gate scanner** — only scans MoovPass at the entry point.\n\n#### The principle\n\nGrant the narrowest role that still gets the job done. Do not hand out center-owner accounts to staff for convenience — when you need to trace who changed what, a broad permission destroys the trail.\n\n#### Staff who do not need an account\n\nYou can create a staff profile without granting a login account, for people who only need to appear on the list and in assignments. You can grant the account later, anytime.\n\n#### Staff also anchor to the root center\n\nSame as teachers and students. A branch only self-manages staff once you have turned on delegation for that area.\n\n#### Limit\n\nThe number of staff is capped by the plan, counted across the whole chain. Out of room means upgrading the plan — there is no other way to create more.\n\n### Recruiting through the MoovPark hiring channel\n\nYour job posting appears on MoovPark's shared hiring channel, where education-industry job seekers already are. When a candidate applies, their profile goes straight to your admin page, not mixed into a personal inbox.\n\n#### The standard flow\n\n1. Post the job, stating the work location and hours clearly — the two things candidates filter on first.\n2. When a profile arrives, mark it as viewed so colleagues do not process it twice.\n3. Move the candidate through the stages, scheduling interviews directly in the system.\n4. Once hired, create the corresponding teacher or staff profile.\n\n#### Limits worth knowing\n\nThere is a cap on how many postings can be live at once, and an even smaller cap on how many can be tagged urgent. This is intentional, so the urgent tag keeps its meaning — tag everything and candidates stop paying attention.\n\n#### Who should do this\n\nGrant the **HR** role to the person in charge. That role is enough to post jobs and process candidates without touching classes or tuition.\n\nIf Recruitment is delegated to a branch, postings the branch creates are anchored to that branch. The branch only handles its own postings, candidates, and interview schedule; the root center sees all postings across root and branches. The posting limit is still counted chainwide.\n\nWhen a branch marks a candidate hired, the new staff profile is also anchored to that branch. A branch **cannot be granted the Accounting role** through the recruitment flow; that financial permission is decided only by the root center's owner.\n\nRecruitment depends on the subscription plan; the Trial plan does not have it enabled.\n\n### Authoring your own training material for staff\n\nBeyond the courses MoovPark authors, you can create your own internal training courses: guest-greeting procedures, consultation scripts, classroom rules. This kind of course is **visible only to staff inside your own center** — it does not appear in the shared catalog, and other centers cannot read it.\n\nThis is the most useful tool when you open a new branch: write it once, and every location learns the same procedure, instead of each place passing it on differently by word of mouth.\n\n#### How to use it\n\n1. Create the course and set an appropriate *Access level*: leave it **Open** for general rules, choose **Restricted** when the material is meant for a single role only.\n2. Add modules and lessons. A lesson can be an article, video, PDF, or image — upload the file directly.\n3. Turn on Publish. Staff enter the Academy with their own MoovPark account.\n\n#### Limitations\n\nInternal courses have no quiz and cannot be marked mandatory — the mandatory-training gate only applies to MoovPark's own courses. This feature depends on the subscription plan; the Trial plan does not have it enabled.",
            "zh": "## 六种员工角色，该选哪一种\n\n### 六种员工角色，该选哪一种\n\n- **前台**——学员、报名、MoovPass。使用最多的角色。\n- **学务**——项目、课程、班级、课程内容。\n- **业务**——招生漏斗、跟进意向客户。\n- **财务**——学费发票和购买历史。\n- **人事**——招聘信息、候选人档案、面试。\n- **闸机员**——只在入口扫描 MoovPass。\n\n#### 原则\n\n授予刚好够用的最窄角色。不要为图方便把总部账号给员工用——需要追查是谁改了什么时，权限太宽会把线索一并抹掉。\n\n#### 不需要账号的员工\n\n可以只建立员工档案而不授予登录账号，适用于只需要出现在名单和分工里的人。之后随时都能补发账号。\n\n#### 员工档案也归属于总部\n\n和教师、学员一样。分校只有在你为该模块开启授权后，才能自行管理员工。\n\n#### 名额上限\n\n员工数量受套餐限制，按整条连锁计算。达到上限就升级套餐，没有别的办法能增加名额。\n\n#### 快速检查\n\n- 打开 打开\"员工\"页面。\n- 将「六种员工角色，该选哪一种」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/staff`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 通过 MoovPark 招聘渠道招人\n\n你发布的招聘信息会出现在 MoovPark 共用的招聘渠道上，教育行业的求职者本来就聚集在那里。候选人投递简历后，档案会直接进入你的管理页面，不会混进个人邮箱。\n\n#### 标准流程\n\n1. 发布职位，写清楚工作地点和时段——这是候选人首先筛选的两项。\n2. 简历到达后，标记为已查看，避免同事重复处理。\n3. 把候选人推进不同阶段，直接在系统里预约面试。\n4. 一旦录用，就建立对应的教师或员工档案。\n\n#### 需要知道的限制\n\n同时在线的职位数有上限，标注为紧急的职位数上限更低。这是刻意的限制，为的是让\"紧急\"标签保持意义——每条都标紧急，候选人就不会再在意了。\n\n#### 谁该负责\n\n授予负责人**人事**角色。这个角色足以发布职位、处理简历，而不会碰到班级和学费。\n\n如果把\"招聘\"授权给某个分校，分校发布的职位就归属于该分校。分校只能处理自己的职位、候选人和面试日程；总部能看到 root 和所有分校的全部职位。招聘名额仍按整条连锁统一计算。\n\n分校点击\"录用\"时，新建的员工档案也归属于该分校。分校**不能**通过招聘流程被授予**财务**角色；这项财务权限只能由总部负责人决定。\n\n招聘功能取决于订阅套餐，Trial 套餐尚未开放。\n\n#### 快速检查\n\n- 打开 打开\"招聘\"页面。\n- 将「通过 MoovPark 招聘渠道招人」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/recruitment`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 自建员工内部培训课程\n\n除了 MoovPark 编写的课程外，你还能自建内部培训课程：接待流程、咨询话术、班级守则。这类课程**只有你自己中心的员工能看到**——不会出现在公共目录里，其他中心也读不到。\n\n当你开设新分校时，这是最有用的工具：写一次，所有校区都学同一套流程，而不是各处口耳相传各说各的。\n\n#### 使用方法\n\n1. 创建课程，设置合适的*访问级别*：通用规定留**开放**；只面向单一角色的资料则选**限制**。\n2. 添加章节和课时。课时可以是文章、视频、PDF 或图片——直接上传文件即可。\n3. 开启发布。员工用自己的 MoovPark 账号进入 Academy。\n\n#### 限制\n\n内部课程没有测验，也不能标记为必修——强制培训门禁只适用于 MoovPark 自己的课程。此功能取决于订阅套餐，Trial 套餐尚未开放。\n\n#### 快速检查\n\n- 打开 打开内部 Academy。\n- 将「自建员工内部培训课程」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/academy-tenant`；请在该页面检查痕迹，不要用外部文件替代。",
            "th": "## บทบาทพนักงานหกแบบ เลือกแบบไหนดี\n\n### บทบาทพนักงานหกแบบ เลือกแบบไหนดี\n\n- **เจ้าหน้าที่ต้อนรับ** — นักเรียน การลงทะเบียน MoovPass บทบาทที่ใช้บ่อยที่สุด\n- **ฝ่ายวิชาการ** — โปรแกรม คอร์ส ชั้นเรียน บทเรียน\n- **ฝ่ายขาย** — ช่องทางการรับสมัคร การติดตามลีดที่สนใจ\n- **บัญชี** — ใบแจ้งหนี้ค่าเล่าเรียนและประวัติการซื้อแพ็กเกจ\n- **ฝ่ายบุคคล** — ประกาศรับสมัครงาน โปรไฟล์ผู้สมัคร การสัมภาษณ์\n- **พนักงานสแกนประตู** — สแกน MoovPass ที่จุดเข้าเท่านั้น\n\n#### หลักการ\n\nมอบบทบาทที่แคบที่สุดเท่าที่ยังทำงานได้ อย่ามอบบัญชีเจ้าของศูนย์กลางให้พนักงานเพื่อความสะดวก — เมื่อต้องตรวจสอบว่าใครแก้ไขอะไร สิทธิ์ที่กว้างเกินไปจะทำให้ร่องรอยหายไปด้วย\n\n#### พนักงานที่ไม่ต้องมีบัญชี\n\nสามารถสร้างโปรไฟล์พนักงานโดยไม่ต้องมอบบัญชีล็อกอิน สำหรับคนที่แค่ต้องปรากฏในรายชื่อและการมอบหมายงาน จะมอบบัญชีทีหลังเมื่อไรก็ได้\n\n#### บุคลากรก็ผูกอยู่กับศูนย์กลางเช่นกัน\n\nเหมือนครูและนักเรียน สาขาจะดูแลบุคลากรเองได้ก็ต่อเมื่อคุณเปิดการมอบสิทธิ์ในส่วนนั้นให้แล้วเท่านั้น\n\n#### โควตา\n\nจำนวนพนักงานถูกจำกัดตามแพ็กเกจ คำนวณรวมทั้งเครือข่าย เมื่อเต็มโควตาต้องอัปเกรดแพ็กเกจ ไม่มีวิธีอื่นในการสร้างเพิ่ม\n\n### การสรรหาบุคลากรผ่านช่องทางรับสมัครงานของ MoovPark\n\nประกาศรับสมัครงานของคุณจะปรากฏบนช่องทางรับสมัครงานร่วมของ MoovPark ที่ซึ่งผู้หางานในสายการศึกษาอยู่แล้ว เมื่อผู้สมัครส่งใบสมัคร ข้อมูลจะเข้าตรงหน้าจัดการของคุณเลย ไม่ปะปนกับกล่องข้อความส่วนตัว\n\n#### ขั้นตอนมาตรฐาน\n\n1. ประกาศรับสมัคร ระบุสถานที่ทำงานและช่วงเวลาให้ชัดเจน — สองสิ่งที่ผู้สมัครกรองเป็นอันดับแรก\n2. เมื่อใบสมัครเข้ามา ทำเครื่องหมายว่าดูแล้วเพื่อไม่ให้เพื่อนร่วมงานดำเนินการซ้ำ\n3. เลื่อนผู้สมัครผ่านแต่ละขั้นตอน นัดสัมภาษณ์ได้ในระบบเลย\n4. เมื่อรับเข้าทำงาน ให้สร้างโปรไฟล์ครูหรือพนักงานที่สอดคล้องกัน\n\n#### ข้อจำกัดที่ควรรู้\n\nจำนวนประกาศที่เปิดพร้อมกันมีเพดาน และจำนวนประกาศที่ติดป้าย \"ด่วน\" มีเพดานต่ำกว่านั้นอีก นี่คือการจำกัดโดยตั้งใจ เพื่อให้ป้ายด่วนยังคงมีความหมาย — ถ้าติดทุกประกาศ ผู้สมัครก็จะเลิกสนใจ\n\n#### ใครควรทำหน้าที่นี้\n\nมอบบทบาท **ฝ่ายบุคคล** ให้ผู้รับผิดชอบ บทบาทนี้เพียงพอสำหรับการประกาศรับสมัครและจัดการใบสมัคร โดยไม่แตะต้องชั้นเรียนหรือค่าเล่าเรียน\n\nหากมอบสิทธิ์การสรรหาบุคลากรให้สาขา ประกาศที่สาขาสร้างจะผูกอยู่กับสาขานั้น สาขาจัดการได้เฉพาะประกาศ ผู้สมัคร และตารางสัมภาษณ์ของตัวเองเท่านั้น ศูนย์กลางจะเห็นประกาศทั้งหมดของ root และทุกสาขา โควตาประกาศรับสมัครยังคงคำนวณรวมทั้งเครือข่าย\n\nเมื่อสาขากดรับเข้าทำงาน โปรไฟล์บุคลากรใหม่ก็จะผูกอยู่กับสาขานั้นด้วย สาขา**ไม่สามารถ**ได้รับบทบาท**บัญชี**ผ่านขั้นตอนการสรรหาบุคลากร สิทธิ์ด้านการเงินนี้ให้เจ้าของศูนย์กลางเป็นผู้ตัดสินใจเท่านั้น\n\nการสรรหาบุคลากรขึ้นอยู่กับแพ็กเกจสมาชิก แพ็กเกจ Trial ยังไม่เปิดใช้งาน\n\n### การสร้างสื่อฝึกอบรมของคุณเองสำหรับบุคลากร\n\nนอกเหนือจากคอร์สที่ MoovPark จัดทำแล้ว คุณยังสร้างคอร์สฝึกอบรมภายในของตัวเองได้: ขั้นตอนการต้อนรับลูกค้า สคริปต์การให้คำปรึกษา ระเบียบของชั้นเรียน คอร์สประเภทนี้ **บุคลากรในศูนย์กลางของคุณเท่านั้นที่มองเห็น** — จะไม่ปรากฏในแคตตาล็อกรวม และศูนย์อื่นอ่านไม่ได้\n\nนี่คือเครื่องมือที่มีประโยชน์ที่สุดเมื่อคุณเปิดสาขาใหม่: เขียนครั้งเดียว ทุกสาขาเรียนรู้ขั้นตอนเดียวกัน แทนที่แต่ละที่จะบอกต่อกันปากต่อปากแบบต่างคนต่างพูด\n\n#### วิธีใช้\n\n1. สร้างคอร์ส กำหนด *ระดับการเข้าถึง* ให้เหมาะสม: เลือก **เปิด** สำหรับระเบียบทั่วไป เลือก **จำกัด** เมื่อเนื้อหาสำหรับบทบาทเดียวเท่านั้น\n2. เพิ่มบทและบทเรียน บทเรียนอาจเป็นบทความ วิดีโอ PDF หรือรูปภาพ — อัปโหลดไฟล์ได้โดยตรง\n3. เปิดการเผยแพร่ บุคลากรเข้า Academy ด้วยบัญชี MoovPark ของตัวเอง\n\n#### ข้อจำกัด\n\nคอร์สภายในไม่มีแบบทดสอบและตั้งเป็นบังคับไม่ได้ — ด่านฝึกอบรมบังคับใช้ได้เฉพาะคอร์สของ MoovPark เท่านั้น ฟีเจอร์นี้ขึ้นอยู่กับแพ็กเกจสมาชิก แพ็กเกจ Trial ยังไม่เปิดใช้งาน",
            "id": "## Enam peran staf, pilih yang mana\n\n### Enam peran staf, pilih yang mana\n\n- **Resepsionis** — siswa, pendaftaran, MoovPass. Peran yang paling sering dipakai.\n- **Akademik** — program, kursus, kelas, pelajaran.\n- **Penjualan** — corong penerimaan siswa, menindaklanjuti prospek yang tertarik.\n- **Akuntansi** — faktur biaya kursus dan riwayat pembelian.\n- **SDM** — lowongan kerja, profil kandidat, wawancara.\n- **Petugas gerbang** — hanya memindai MoovPass di titik masuk.\n\n#### Prinsipnya\n\nBerikan peran paling sempit yang tetap cukup untuk menyelesaikan pekerjaan. Jangan membagikan akun pemilik pusat ke staf demi kepraktisan — saat perlu melacak siapa mengubah apa, izin yang terlalu luas menghilangkan jejaknya.\n\n#### Staf yang tidak perlu akun\n\nAnda bisa membuat profil staf tanpa memberikan akun login, untuk orang yang hanya perlu muncul di daftar dan penugasan. Akun bisa diberikan kapan saja setelahnya.\n\n#### Staf juga berpusat di kantor pusat\n\nSama seperti guru dan siswa. Cabang hanya bisa mengelola staf sendiri setelah Anda mengaktifkan delegasi untuk bagian itu.\n\n#### Batas\n\nJumlah staf dibatasi oleh paket, dihitung untuk seluruh rantai. Kehabisan slot berarti naik paket, tidak ada cara lain untuk menambah.\n\n### Merekrut lewat kanal perekrutan MoovPark\n\nLowongan Anda muncul di kanal perekrutan bersama MoovPark, tempat para pencari kerja di bidang pendidikan sudah berkumpul. Saat kandidat melamar, profilnya langsung masuk ke halaman admin Anda, tidak tercampur ke kotak masuk pribadi.\n\n#### Alur standar\n\n1. Pasang lowongan, sebutkan dengan jelas lokasi kerja dan jam kerja — dua hal yang paling dulu difilter kandidat.\n2. Saat lamaran masuk, tandai sudah dilihat agar rekan kerja tidak memprosesnya dua kali.\n3. Pindahkan kandidat melalui tahapan, jadwalkan wawancara langsung di sistem.\n4. Setelah diterima, buat profil guru atau staf yang sesuai.\n\n#### Batasan yang perlu diketahui\n\nAda batas jumlah lowongan yang bisa aktif bersamaan, dan batas yang lebih kecil lagi untuk lowongan berlabel mendesak. Ini dibatasi sengaja agar label mendesak tetap bermakna — jika semua lowongan dilabeli mendesak, kandidat akan berhenti memperhatikannya.\n\n#### Siapa yang sebaiknya menangani\n\nBerikan peran **SDM** kepada penanggung jawab. Peran itu cukup untuk memasang lowongan dan memproses lamaran tanpa menyentuh kelas atau biaya kursus.\n\nJika Rekrutmen didelegasikan ke sebuah cabang, lowongan yang dibuat cabang akan terikat ke cabang itu sendiri. Cabang hanya menangani lowongan, kandidat, dan jadwal wawancaranya sendiri; kantor pusat melihat semua lowongan dari root maupun cabang. Batas jumlah lowongan tetap dihitung untuk seluruh rantai.\n\nSaat cabang menandai kandidat diterima, profil staf baru juga terikat ke cabang tersebut. Cabang **tidak bisa diberikan peran Akuntansi** melalui alur rekrutmen; izin keuangan ini hanya diputuskan oleh pemilik kantor pusat.\n\nRekrutmen tergantung paket langganan; paket Trial belum membukanya.\n\n### Menyusun materi pelatihan sendiri untuk staf\n\nSelain kursus yang disusun MoovPark, Anda bisa membuat kursus pelatihan internal sendiri: prosedur menyambut tamu, skrip konsultasi, tata tertib kelas. Kursus jenis ini **hanya terlihat oleh staf di pusat Anda sendiri** — tidak muncul di katalog bersama, dan pusat lain tidak bisa membacanya.\n\nIni adalah alat paling berguna saat Anda membuka cabang baru: tulis sekali, semua lokasi belajar prosedur yang sama, alih-alih setiap tempat menyampaikannya secara lisan dengan caranya masing-masing.\n\n#### Cara memakainya\n\n1. Buat kursus, atur *Tingkat akses* yang sesuai: biarkan **Terbuka** untuk aturan umum, pilih **Terbatas** saat materi hanya untuk satu peran tertentu.\n2. Tambahkan modul dan pelajaran. Pelajaran bisa berupa artikel, video, PDF, atau gambar — unggah file langsung.\n3. Aktifkan Terbitkan. Staf masuk ke Academy dengan akun MoovPark mereka sendiri.\n\n#### Batasan\n\nKursus internal tidak memiliki kuis dan tidak bisa ditandai wajib — gerbang pelatihan wajib hanya berlaku untuk kursus milik MoovPark. Fitur ini tergantung paket langganan; paket Trial belum membukanya.",
            "ms": "## Enam peranan kakitangan, pilih yang mana\n\n### Enam peranan kakitangan, pilih yang mana\n\n- **Kaunter penerimaan** — pelajar, pendaftaran, MoovPass. Peranan yang paling kerap digunakan.\n- **Akademik** — program, kursus, kelas, pelajaran.\n- **Jualan** — corong kemasukan, susulan bakal pelanggan yang berminat.\n- **Perakaunan** — invois yuran dan sejarah pembelian.\n- **Sumber Manusia** — iklan jawatan, profil calon, temu duga.\n- **Kakitangan pengimbas pintu** — hanya mengimbas MoovPass di titik masuk.\n\n#### Prinsipnya\n\nBerikan peranan paling sempit yang masih mencukupi untuk kerja tersebut. Jangan berikan akaun pemilik pusat kepada kakitangan demi kemudahan — apabila perlu mengesan siapa mengubah apa, kebenaran yang terlalu luas turut menghapuskan jejak itu.\n\n#### Kakitangan yang tidak perlukan akaun\n\nAnda boleh mencipta profil kakitangan tanpa memberikan akaun log masuk, untuk orang yang hanya perlu muncul dalam senarai dan penugasan. Akaun boleh diberikan kemudian, bila-bila masa.\n\n#### Kakitangan turut berpaksi kepada pusat\n\nSama seperti guru dan pelajar. Cawangan hanya boleh mengurus kakitangan sendiri selepas anda mengaktifkan pewakilan bagi bahagian itu.\n\n#### Had\n\nBilangan kakitangan dihadkan mengikut pakej, dikira untuk seluruh rantaian. Kehabisan had bermaksud menaik taraf pakej, tiada cara lain untuk mencipta lagi.\n\n### Mengambil pekerja melalui saluran pengambilan pekerja MoovPark\n\nIklan jawatan anda muncul pada saluran pengambilan pekerja kongsi MoovPark, tempat pencari kerja dalam industri pendidikan sudah berada. Apabila calon memohon, profilnya terus masuk ke halaman pentadbiran anda, tidak bercampur dengan peti masuk peribadi.\n\n#### Aliran standard\n\n1. Siarkan jawatan, nyatakan lokasi kerja dan waktu kerja dengan jelas — dua perkara yang ditapis calon terlebih dahulu.\n2. Apabila profil tiba, tandakan sudah dilihat supaya rakan sekerja tidak memproses secara berulang.\n3. Pindahkan calon melalui peringkat, tetapkan janji temu duga terus dalam sistem.\n4. Apabila diterima bekerja, cipta profil guru atau kakitangan yang sepadan.\n\n#### Had yang perlu diketahui\n\nTerdapat had bilangan iklan yang boleh aktif serentak, dan had yang lebih kecil lagi untuk iklan berlabel segera. Ini disekat dengan sengaja supaya label segera kekal bermakna — jika semua iklan dilabel segera, calon akan berhenti mengambil perhatian.\n\n#### Siapa yang patut menguruskan\n\nBerikan peranan **Sumber Manusia** kepada orang yang bertanggungjawab. Peranan itu mencukupi untuk menyiarkan jawatan dan memproses profil tanpa menyentuh kelas atau yuran.\n\nJika Pengambilan Pekerja diwakilkan kepada satu cawangan, iklan yang dicipta cawangan berpaut kepada cawangan itu sendiri. Cawangan hanya mengendalikan iklan, calon dan jadual temu duga miliknya sendiri; pusat melihat semua iklan root dan cawangan. Had iklan jawatan tetap dikira untuk seluruh rantaian.\n\nApabila cawangan menandakan calon diterima bekerja, profil kakitangan baharu turut berpaut kepada cawangan itu. Cawangan **tidak boleh diberikan peranan Perakaunan** melalui aliran pengambilan pekerja; kebenaran kewangan ini hanya diputuskan oleh pemilik pusat.\n\nPengambilan pekerja bergantung kepada pakej langganan; pakej Trial belum dibuka.\n\n### Mengarang bahan latihan sendiri untuk kakitangan\n\nSelain kursus yang disusun oleh MoovPark, anda boleh mencipta kursus latihan dalaman sendiri: prosedur menyambut tetamu, skrip khidmat nasihat, peraturan kelas. Jenis kursus ini **hanya dapat dilihat oleh kakitangan dalam pusat anda sendiri** — tidak muncul dalam katalog kongsi, dan pusat lain tidak dapat membacanya.\n\nIni adalah alat paling berguna apabila anda membuka cawangan baharu: tulis sekali, semua lokasi mempelajari prosedur yang sama, berbanding setiap tempat menyampaikannya secara lisan dengan cara masing-masing.\n\n#### Cara menggunakannya\n\n1. Cipta kursus, tetapkan *Tahap akses* yang sesuai: biarkan **Terbuka** untuk peraturan umum, pilih **Terhad** apabila bahan itu hanya untuk satu peranan sahaja.\n2. Tambah modul dan pelajaran. Pelajaran boleh berupa artikel, video, PDF atau imej — muat naik fail terus.\n3. Aktifkan Terbitkan. Kakitangan masuk ke Academy menggunakan akaun MoovPark mereka sendiri.\n\n#### Had\n\nKursus dalaman tiada kuiz dan tidak boleh ditanda wajib — get latihan wajib hanya terpakai untuk kursus milik MoovPark. Ciri ini bergantung kepada pakej langganan; pakej Trial belum membukanya.",
            "fr": "## Six postes d’employés, lequel choisir\n\n### Six postes d’employés, lequel choisir\n\nLe rôle de l’employé détermine le menu que la personne voit et ce qu’elle peut utiliser. Dans le fonctionnement du centre, les rôles courants incluent réceptionniste, universitaire, conseiller en admissions, comptabilité, ressources humaines et balayeur de portails. Chaque poste remplit un ensemble de tâches différent. \n\nChoisissez les rôles en fonction du travail quotidien, pas des titres réels. Par exemple, les responsables d’inscription et le soutien aux parents doivent utiliser le rôle de réceptionniste. Les créateurs de programmes, cours et cours doivent jouer le rôle académique. Les auditeurs factures et colis doivent jouer le rôle de comptable. \n\n#### Quand utiliser cet article\n\nÀ utiliser lors de la création de nouveaux employés, du changement de lieu de travail ou de la vérification des raisons pour lesquelles un employé ne voit pas le menu dont il a besoin. \n\n#### Processus d’opération\n\n- Ressources humaines ouvrantes. \n- Ouvrir le formulaire de création ou d’édition de la portée. \n- Choisir un rôle en fonction de ce que la personne fait sur le MoovPark. \n- Sauvegarder et demander au membre du personnel de se reconnecter si le menu n’a pas été mis à jour. \n\n#### Erreurs à éviter\n\nNe donnez pas de postes plus élevés juste pour la commodité. Les personnes qui voient trop de données sont faciles à mal manipuler, surtout avec les factures, salaires, certificats et informations étudiantes. \n\n### Recrutement via MoovPark canaux de recrutement\n\nL’écran Carrière aide le centre à regrouper les offres d’emploi, les profils des candidats, les plannings d’entretiens et les résultats de traitement en un seul endroit. C’est un moyen d’éviter CV dispersés dans des e-mails, des messages privés ou des tableaux séparés. \n\nUn processus de recrutement clair aide le prochain service à savoir à quel stade se trouve le candidat : il vient de recevoir la candidature, a un rendez-vous pour un entretien, attend les résultats ou a été accepté. Lorsque le candidat réussit, le centre le convertit en enseignant ou employé à temps plein. \n\n#### Quand utiliser cet article\n\nUtilisez-le lorsque vous devez publier une offre d’emploi pour enseignants ou membres du personnel, obtenir des CV via un canal de recrutement, ou suivre un candidat en entretien. \n\n#### Processus d’opération\n\n- Recrutement ouvert. \n- Consultez les offres d’emploi et les candidats. \n- Ouvrir un profil candidat pour consulter les sources, statuts, plannings d’entretien et notes. \n- Mises à jour de statut après chaque contact. \n- Ne créer des comptes RH/enseignants que lorsqu’une décision claire a été prise. \n\n#### Erreurs à éviter\n\nNe laissez pas un candidat potentiel simplement se retrouver dans un message privé d’une personne. Quand cette personne fait une pause ou change de service, le centre perd son historique d’embauche. \n\n### Matériel de formation auto-composé pour les employés\n\nUne académie interne est l’endroit où le centre crée son propre cursus de formation pour ses employés. Ce cours n’est pas dans le catalogue public du academy.moovpark.com ; il sert à guider les processus internes tels que la réception des invités, le traitement des inscriptions, la vérification des factures, le scannement des portails ou la prise en charge des parents. \n\nL’écran interne de l’Académie vous permet de créer des clés, des noms de sets, de courts chemins, des résumés, des descriptions, des photos de profil, des objets d’apprentissage, des modes d’accès, des niveaux et des statuts de publication. Dans les détails du cours, vous pouvez composer des chapitres, des leçons et joindre des supports pour que le personnel puisse apprendre. \n\n#### Quand utiliser cet article\n\nUtilisé lorsqu’un processus nécessite des instructions répétitives, ou lorsque le centre souhaite intégrer plus rapidement le nouveau personnel. \n\n#### Processus d’opération\n\n- Ouvrez l’Académie Interne. \n- Créer une clé ou modifier une clé existante. \n- Complétez le nom, la description, la photo de profil et le sujet d’étude. \n- Composer au moins un chapitre et une leçon. \n- Vérifiez votre contenu avant d’activer votre statut de publication. \n\n#### Erreurs à éviter\n\nNe publiez pas une clé qui n’a qu’un nom mais aucune leçon claire. Les employés doivent savoir quoi faire après l’ouverture.",
            "es": "## Seis puestos de empleados, cuál elegir\n\n### Seis puestos de empleados, cuál elegir\n\nEl rol del empleado determina qué menú ve la persona y qué puede manejar. En la gestión del centro, los roles habituales incluyen recepcionista, académicos, orientador de admisiones, contabilidad, recursos humanos y barredor de puertas. Cada puesto cumple un conjunto diferente de tareas. \n\nElige los roles en función del trabajo diario, no de los títulos reales. Por ejemplo, los responsables de registro y el apoyo a los padres deben usar el rol de recepcionista. Los creadores de programas, cursos y clases deben emplear el rol académico. Los auditores de facturas y paquetes deben desempeñar el rol de contable. \n\n#### Cuándo usar este artículo\n\nUtilízalo al crear nuevos empleados, cambiar de lugar de trabajo o comprobar por qué un empleado no ve el menú que necesita. \n\n#### Proceso de Operación\n\n- Recursos Humanos abiertos. \n- Abrir el formulario de creación o edición del personal. \n- Elige un rol en función de lo que la persona haga en el MoovPark. \n- Guardar y pedir al miembro del personal que inicie sesión de nuevo si el menú no se ha actualizado. \n\n#### Errores que evitar\n\nNo des puestos superiores solo por comodidad. Las personas que ven demasiados datos son fáciles de manipular mal, especialmente con facturas, salarios, certificados e información de estudiantes. \n\n### Reclutamiento a través de canales de reclutamiento MoovPark\n\nLa pantalla de Carreras ayuda al centro a mantener las ofertas de empleo, los perfiles de los candidatos, los horarios de entrevistas y los resultados de procesamiento en un solo lugar. Esta es una forma de evitar CV dispersos por correos electrónicos, mensajes privados o hojas de cálculo separadas. \n\nUn proceso de selección claro ayuda al siguiente turno a saber en qué etapa se encuentra el candidato: acaba de recibir la solicitud, tiene una cita para una entrevista, está esperando los resultados o ha sido aceptado. Cuando el candidato aprueba, el centro lo convierte en profesor o empleado a tiempo completo. \n\n#### Cuándo usar este artículo\n\nÚsala cuando necesites publicar una oferta de trabajo para profesores o personales, conseguir currículums de un canal de selección o seguir a un candidato que esté en entrevistas. \n\n#### Proceso de Operación\n\n- Reclutamiento abierto. \n- Consulta ofertas de empleo y candidatos. \n- Abrir un perfil de candidato para ver fuentes, estados, calendarios de entrevistas y notas. \n- Actualizaciones de estado tras cada contacto. \n- Solo crear cuentas de RRHH/profesores cuando se haya tomado una decisión clara. \n\n#### Errores que evitar\n\nNo dejes que un candidato potencial aparezca solo en el mensaje privado de una persona. Cuando esa persona toma un descanso o cambia de turno, el centro pierde su historial de contratación. \n\n### Materiales de formación autocompuestos para empleados\n\nUna academia interna es donde el centro crea su propio curso de formación para sus empleados. Este curso no está en el catálogo público del academy.moovpark.com; se utiliza para guiar procesos internos como la recepción de invitados, tramitación de registros, revisión de facturas, escaneo de puertas o cuidado de los padres. \n\nLa pantalla interna de la Academia te permite crear claves, nombres de conjuntos, caminos cortos, resúmenes, descripciones, fotos de perfil, objetos de aprendizaje, modos de acceso, niveles y estados de publicación. En los detalles del curso, puedes componer capítulos, lecciones y adjuntar materiales para que el personal los aprenda. \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando un proceso requiere instrucción repetitiva o cuando el centro quiere incorporar nuevo personal más rápido. \n\n#### Proceso de Operación\n\n- Abrir la Academia Interna. \n- Crear una clave o editar una clave existente. \n- Rellena el nombre, descripción, foto de perfil y objeto de estudio. \n- Compone al menos un capítulo y una lección. \n- Revisa tu contenido antes de activar tu estado de publicación. \n\n#### Errores que evitar\n\nNo publiques una llave que solo tenga un nombre pero ninguna lección clara. Los empleados deben saber qué hacer después de abrirla."
          },
          "practicePath": "/admin/staff",
          "practiceLabel": {
            "vi": "Mở màn Nhân viên",
            "en": "Open Staff screen",
            "zh": "打开\"员工\"页面",
            "th": "เปิดหน้าจอพนักงาน",
            "id": "Buka layar Staf",
            "ms": "Buka skrin Kakitangan",
            "fr": "Ouverture du personnel",
            "es": "Apertura del personal"
          },
          "durationSec": 600,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Sáu vai trò nhân viên, chọn cái nào",
                "en": "Six staff roles — which one to pick",
                "zh": "六种员工角色，该选哪一种",
                "th": "บทบาทพนักงานหกแบบ เลือกแบบไหนดี",
                "id": "Enam peran staf, pilih yang mana",
                "ms": "Enam peranan kakitangan, pilih yang mana"
              },
              "practicePath": "/admin/staff",
              "practiceLabel": {
                "vi": "Mở màn Nhân viên",
                "en": "Open Staff screen",
                "zh": "打开\"员工\"页面",
                "th": "เปิดหน้าจอพนักงาน",
                "id": "Buka layar Staf",
                "ms": "Buka skrin Kakitangan"
              }
            },
            {
              "title": {
                "vi": "Tuyển dụng qua kênh tuyển dụng MoovPark",
                "en": "Recruiting through the MoovPark hiring channel",
                "zh": "通过 MoovPark 招聘渠道招人",
                "th": "การสรรหาบุคลากรผ่านช่องทางรับสมัครงานของ MoovPark",
                "id": "Merekrut lewat kanal perekrutan MoovPark",
                "ms": "Mengambil pekerja melalui saluran pengambilan pekerja MoovPark"
              },
              "practicePath": "/admin/recruitment",
              "practiceLabel": {
                "vi": "Mở màn Tuyển dụng",
                "en": "Open Recruitment screen",
                "zh": "打开\"招聘\"页面",
                "th": "เปิดหน้าจอการสรรหาบุคลากร",
                "id": "Buka layar Rekrutmen",
                "ms": "Buka skrin Pengambilan Pekerja"
              }
            },
            {
              "title": {
                "vi": "Tự soạn tài liệu đào tạo cho nhân sự",
                "en": "Authoring your own training material for staff",
                "zh": "自建员工内部培训课程",
                "th": "การสร้างสื่อฝึกอบรมของคุณเองสำหรับบุคลากร",
                "id": "Menyusun materi pelatihan sendiri untuk staf",
                "ms": "Mengarang bahan latihan sendiri untuk kakitangan"
              },
              "practicePath": "/admin/academy-tenant",
              "practiceLabel": {
                "vi": "Mở Academy nội bộ",
                "en": "Open internal Academy",
                "zh": "打开内部 Academy",
                "th": "เปิด Academy ภายใน",
                "id": "Buka Academy internal",
                "ms": "Buka Academy dalaman"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        }
      ]
    },
    {
      "slug": "root-overview-and-early-warning",
      "title": {
        "vi": "Bảng điều khiển gốc và cảnh báo sớm",
        "en": "Root dashboard and early warning",
        "zh": "总控看板与预警",
        "th": "แดชบอร์ดระดับรากและสัญญาณเตือน",
        "id": "Dasbor root dan peringatan dini",
        "ms": "Papan pemuka root dan amaran awal",
        "fr": "Tableau de bord racine et alertes",
        "es": "Panel raíz y alertas tempranas"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "root-overview-and-early-warning",
          "title": {
            "vi": "Đọc dashboard gốc, ma trận đơn vị và cảnh báo sớm",
            "en": "Read the root dashboard, unit matrix, and early warnings",
            "zh": "读懂总控看板、单位矩阵与预警",
            "th": "อ่านแดชบอร์ด root เมทริกซ์หน่วยและสัญญาณเตือน",
            "id": "Membaca dasbor root, matriks unit, dan peringatan dini",
            "ms": "Membaca papan pemuka root, matriks unit dan amaran awal",
            "fr": "Lire le tableau de bord racine, la matrice des unités et les alertes",
            "es": "Leer el panel raíz, la matriz de unidades y las alertas"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Đọc dashboard gốc, ma trận đơn vị và cảnh báo sớm\n\nDashboard gốc trả số theo phạm vi đang chọn ở header. Chọn Tất cả để xem gộp toàn chuỗi hoặc toàn tổ hợp; chọn một chi nhánh/khu để xem riêng đơn vị đó.\n\n### Quy trình thao tác\n- Mở Ma trận đơn vị tại /admin/overview để so sánh doanh thu, học viên, lớp và tỷ lệ lấp đầy.\n- Đọc Rủi ro nghỉ học, Mức hài lòng và Tái ghi danh mỗi tuần, rồi giao việc cho đúng chi nhánh hoặc học vụ.\n- Sau bảy ngày, quay lại cùng phạm vi để đo thay đổi thay vì chỉ nhìn con số tuyệt đối.\n\n### Lỗi cần tránh\n- Đừng so sánh số của hai phạm vi khác nhau.\n- Đừng coi cảnh báo là kết luận: luôn mở hồ sơ để kiểm nguyên nhân.",
            "en": "## Read the root dashboard, unit matrix, and early warnings\n\nThe root dashboard follows the scope selected in the header. Choose All for the whole chain or complex; choose one branch or zone for a single unit.\n\n### Procedure\n- Open the unit matrix at /admin/overview to compare revenue, students, classes, and fill rate.\n- Review churn risks, satisfaction, and renewals weekly, then assign follow-up to the right branch or academic team.\n- Return after seven days with the same scope to measure change, not just absolute numbers.\n\n### Avoid\n- Do not compare numbers captured under different scopes.\n- Do not treat a warning as a verdict: open the record and verify the cause.",
            "zh": "## 读懂总控看板、单位矩阵与预警\n\n总控看板按页眉选择的范围内统计。选择“全部”查看整个连锁或综合体，选择单个分支/区域只看该单位。\n\n### 操作步骤\n- 在 /admin/overview 打开单位矩阵，比较营收、学员、班级和满班率。\n- 每周查看流失风险、满意度和续报，再把跟进任务分给正确的分支或教务。\n- 七天后用同一范围回看变化，而不只看绝对数字。\n\n### 常见错误\n- 不要比较不同范围下的数字。\n- 不要把预警当结论：打开档案核实原因。",
            "th": "## อ่านแดชบอร์ด root เมทริกซ์หน่วยและสัญญาณเตือน\n\nแดชบอร์ด root ใช้ขอบเขตที่เลือกในส่วนหัว เลือกทั้งหมดเพื่อดูทั้งเครือข่ายหรือคอมเพล็กซ์ เลือกสาขา/โซนเพื่อดูเฉพาะหน่วยนั้น\n\n### ขั้นตอนการใช้งาน\n- เปิดเมทริกซ์หน่วยที่ /admin/overview เพื่อเปรียบเทียบรายได้ ผู้เรียน คลาส และอัตราการเต็ม\n- ตรวจความเสี่ยงเลิกเรียน ความพึงพอใจ และการต่ออายุทุกสัปดาห์ แล้วมอบหมายงานให้สาขาหรือฝ่ายวิชาการที่ถูกต้อง\n- กลับมาหลังเจ็ดวันด้วยขอบเขตเดิมเพื่อวัดการเปลี่ยนแปลง ไม่ใช่แค่ตัวเลขสัมบูรณ์\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าเปรียบเทียบตัวเลขจากคนละขอบเขต\n- อย่าถือสัญญาณเตือนเป็นข้อสรุป เปิดโปรไฟล์เพื่อตรวจสาเหตุ",
            "id": "## Membaca dasbor root, matriks unit, dan peringatan dini\n\nDasbor root mengikuti cakupan yang dipilih di header. Pilih Semua untuk seluruh rantai atau kompleks; pilih cabang/area untuk satu unit.\n\n### Alur kerja\n- Buka matriks unit di /admin/overview untuk membandingkan pendapatan, siswa, kelas, dan tingkat keterisian.\n- Tinjau risiko berhenti, kepuasan, dan perpanjangan setiap minggu, lalu tugaskan tindak lanjut ke cabang atau akademik yang tepat.\n- Kembali setelah tujuh hari dengan cakupan yang sama untuk mengukur perubahan, bukan hanya angka absolut.\n\n### Kesalahan umum\n- Jangan membandingkan angka dari cakupan berbeda.\n- Jangan anggap peringatan sebagai kesimpulan: buka catatan dan periksa penyebabnya.",
            "ms": "## Membaca papan pemuka root, matriks unit dan amaran awal\n\nPapan pemuka root mengikut skop yang dipilih pada header. Pilih Semua untuk seluruh rantaian atau kompleks; pilih cawangan/zon untuk satu unit.\n\n### Langkah kerja\n- Buka matriks unit di /admin/overview untuk membandingkan hasil, pelajar, kelas dan kadar penuh.\n- Semak risiko berhenti, kepuasan dan pembaharuan setiap minggu, kemudian tugaskan susulan kepada cawangan atau akademik yang betul.\n- Kembali selepas tujuh hari dengan skop yang sama untuk mengukur perubahan, bukan hanya angka mutlak.\n\n### Kesilapan biasa\n- Jangan bandingkan nombor daripada skop berbeza.\n- Jangan anggap amaran sebagai keputusan: buka rekod dan sahkan puncanya.",
            "fr": "## Lire le tableau de bord racine, la matrice des unités et les alertes\n\nLe tableau de bord racine suit le périmètre choisi dans l’en-tête. Choisissez Tout pour l’ensemble de la chaîne ou du complexe, ou une unité précise.\n\n### Procédure\n- Ouvrez la matrice des unités sur /admin/overview pour comparer revenus, élèves, classes et taux de remplissage.\n- Examinez chaque semaine les risques d’abandon, la satisfaction et les renouvellements, puis attribuez le suivi à la bonne équipe.\n- Revenez après sept jours avec le même périmètre pour mesurer l’évolution, pas seulement le chiffre absolu.\n\n### Erreurs à éviter\n- Ne comparez pas des chiffres issus de périmètres différents.\n- Ne prenez pas une alerte pour un verdict : ouvrez le dossier et vérifiez la cause.",
            "es": "## Leer el panel raíz, la matriz de unidades y las alertas\n\nEl panel raíz sigue el ámbito elegido en la cabecera. Elija Todo para toda la cadena o complejo, o una sucursal/zona concreta.\n\n### Procedimiento\n- Abra la matriz de unidades en /admin/overview para comparar ingresos, alumnos, clases y ocupación.\n- Revise cada semana los riesgos de abandono, la satisfacción y las renovaciones, y asigne el seguimiento al equipo correcto.\n- Vuelva a los siete días con el mismo ámbito para medir el cambio, no solo el dato absoluto.\n\n### Errores a evitar\n- No compare cifras de ámbitos distintos.\n- No tome una alerta como veredicto: abra el registro y verifique la causa."
          },
          "practicePath": "/admin",
          "practiceLabel": {
            "vi": "Mở dashboard",
            "en": "Open dashboard",
            "zh": "打开看板",
            "th": "เปิดแดชบอร์ด",
            "id": "Buka dasbor",
            "ms": "Buka papan pemuka",
            "fr": "Ouvrir le tableau de bord",
            "es": "Abrir panel"
          },
          "durationSec": 330,
          "accessPolicy": "INHERIT_COURSE"
        }
      ]
    },
    {
      "slug": "root-academic-operations",
      "title": {
        "vi": "Vận hành lớp ở cấp gốc",
        "en": "Class operations at root level",
        "zh": "根级班级运营",
        "th": "การดำเนินคลาสระดับราก",
        "id": "Operasional kelas di tingkat root",
        "ms": "Operasi kelas di peringkat root",
        "fr": "Opérations de classe au niveau racine",
        "es": "Operaciones de clase a nivel raíz"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "root-academic-operations",
          "title": {
            "vi": "Lớp, lịch, ngày nghỉ, ghi danh và pool giáo viên",
            "en": "Classes, schedules, holidays, registrations, and the teacher pool",
            "zh": "班级、课表、假期、报名与教师池",
            "th": "คลาส ตารางเรียน วันหยุด การลงทะเบียน และพูลครู",
            "id": "Kelas, jadwal, hari libur, pendaftaran, dan pool guru",
            "ms": "Kelas, jadual, cuti, pendaftaran dan pool guru",
            "fr": "Classes, horaires, congés, inscriptions et pool enseignants",
            "es": "Clases, horarios, festivos, inscripciones y pool de profesores"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Lớp, lịch, ngày nghỉ, ghi danh và pool giáo viên\n\nTrụ sở chọn chi nhánh hoặc khu ở header rồi mới thao tác lớp. Giáo viên thuộc pool của đơn vị gốc và được quản lý ở /admin/teachers; việc gán giáo viên vào chi nhánh, lớp hoặc lịch do học vụ hoặc chi nhánh đảm nhận.\n\n### Quy trình thao tác\n- Quản lý hồ sơ và trạng thái giáo viên trong pool ở /admin/teachers.\n- Tạo lớp, xếp lịch, khai ngày nghỉ và xử lý buổi rơi vào ngày nghỉ trước khi điểm danh.\n- Duyệt đăng ký, chọn gói học phí và kiểm lớp học thử trước khi chuyển thành học viên chính thức.\n\n### Lỗi cần tránh\n- Đừng mở màn /admin/teacher-assignments bằng tài khoản root; màn đó thuộc học vụ/chi nhánh.\n- Đừng xoá giáo viên khỏi pool chỉ vì họ rời một chi nhánh; hãy gỡ khỏi đơn vị đó.",
            "en": "## Classes, schedules, holidays, registrations, and the teacher pool\n\nChoose a branch or zone in the header before working on classes. Teachers belong to the root pool and are managed at /admin/teachers; assigning them to a branch, class, or schedule belongs to academic staff or the branch.\n\n### Procedure\n- Manage teacher profiles and status in the pool at /admin/teachers.\n- Create classes, schedule sessions, declare holidays, and resolve sessions that fall on holidays before attendance.\n- Approve registrations, choose a tuition plan, and review trial classes before converting to full students.\n\n### Avoid\n- Do not open /admin/teacher-assignments with a root account; that screen belongs to academic staff or the branch.\n- Do not delete a teacher from the pool because they left one branch; remove them from that unit instead.",
            "zh": "## 班级、课表、假期、报名与教师池\n\n先在页眉选择分支或区域，再操作班级。教师属于根级人才池，在 /admin/teachers 管理；把教师分配到分支、班级或课表由教务或分支负责。\n\n### 操作步骤\n- 在 /admin/teachers 管理教师档案和状态。\n- 创建班级、排课、登记假期，并在点名之前处理撞假期的课次。\n- 审批报名、选择学费方案，并在转为正式学员前检查试听课。\n\n### 常见错误\n- 不要用根级账号打开 /admin/teacher-assignments；该页面属于教务/分支。\n- 不要因教师离开某个分支就把其从人才池删除，应从该单位移除。",
            "th": "## คลาส ตารางเรียน วันหยุด การลงทะเบียน และพูลครู\n\nเลือกสาขาหรือโซนในส่วนหัวก่อนจัดการคลาส ครูอยู่ในพูลของ root และจัดการที่ /admin/teachers การมอบหมายครูให้สาขา คลาส หรือตารางเรียนเป็นของฝ่ายวิชาการหรือสาขา\n\n### ขั้นตอนการใช้งาน\n- จัดการโปรไฟล์และสถานะครูในพูลที่ /admin/teachers\n- สร้างคลาส จัดตาราง ประกาศวันหยุด และจัดการคาบที่ตรงวันหยุดก่อนเช็คชื่อ\n- อนุมัติการลงทะเบียน เลือกแพ็กเกจค่าเรียน และตรวจคลาสทดลองก่อนเปลี่ยนเป็นผู้เรียนเต็มตัว\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าเปิด /admin/teacher-assignments ด้วยบัญชี root หน้านั้นเป็นของฝ่ายวิชาการ/สาขา\n- อย่าลบครูออกจากพูลเพียงเพราะออกจากสาขาหนึ่ง ให้ถอดออกจากหน่วยนั้น",
            "id": "## Kelas, jadwal, hari libur, pendaftaran, dan pool guru\n\nPilih cabang atau area di header sebelum mengelola kelas. Guru berada di pool root dan dikelola di /admin/teachers; penugasan ke cabang, kelas, atau jadwal adalah tugas akademik atau cabang.\n\n### Alur kerja\n- Kelola profil dan status guru di pool pada /admin/teachers.\n- Buat kelas, susun jadwal, tetapkan hari libur, dan selesaikan sesi yang jatuh pada hari libur sebelum absensi.\n- Setujui pendaftaran, pilih paket biaya, dan tinjau kelas percobaan sebelum menjadi siswa penuh.\n\n### Kesalahan umum\n- Jangan membuka /admin/teacher-assignments dengan akun root; layar itu milik akademik atau cabang.\n- Jangan hapus guru dari pool hanya karena keluar dari satu cabang; lepaskan dari unit itu.",
            "ms": "## Kelas, jadual, cuti, pendaftaran dan pool guru\n\nPilih cawangan atau zon pada header sebelum mengurus kelas. Guru berada dalam pool root dan diurus di /admin/teachers; penugasan ke cawangan, kelas atau jadual ialah tugas akademik atau cawangan.\n\n### Langkah kerja\n- Urus profil dan status guru dalam pool di /admin/teachers.\n- Cipta kelas, susun jadual, tetapkan cuti dan selesaikan sesi yang jatuh pada hari cuti sebelum kehadiran.\n- Luluskan pendaftaran, pilih pelan yuran dan semak kelas percubaan sebelum menjadi pelajar penuh.\n\n### Kesilapan biasa\n- Jangan buka /admin/teacher-assignments dengan akaun root; skrin itu milik akademik atau cawangan.\n- Jangan hapus guru daripada pool hanya kerana keluar dari satu cawangan; lepaskan daripada unit itu.",
            "fr": "## Classes, horaires, congés, inscriptions et pool enseignants\n\nChoisissez une succursale ou une zone dans l’en-tête avant de gérer les classes. Les enseignants appartiennent au pool racine et se gèrent sur /admin/teachers ; leur affectation relève de l’académique ou de l’unité.\n\n### Procédure\n- Gérez les profils et statuts des enseignants sur /admin/teachers.\n- Créez les classes, planifiez les séances, déclarez les congés et traitez les séances concernées avant l’appel.\n- Validez les inscriptions, choisissez un forfait et vérifiez les cours d’essai avant de convertir en élève.\n\n### Erreurs à éviter\n- N’ouvrez pas /admin/teacher-assignments avec un compte racine ; cet écran relève de l’académique ou de l’unité.\n- Ne supprimez pas un enseignant du pool parce qu’il quitte une unité : retirez-le de cette unité.",
            "es": "## Clases, horarios, festivos, inscripciones y pool de profesores\n\nElija una sucursal o zona en la cabecera antes de gestionar clases. Los profesores pertenecen al pool raíz y se gestionan en /admin/teachers; su asignación corresponde a académico o a la unidad.\n\n### Procedimiento\n- Gestione perfiles y estados en /admin/teachers.\n- Cree clases, programe sesiones, declare festivos y resuelva las sesiones afectadas antes de la asistencia.\n- Apruebe inscripciones, elija un plan de matrícula y revise las clases de prueba antes de convertir en alumno.\n\n### Errores a evitar\n- No abra /admin/teacher-assignments con una cuenta raíz; esa pantalla es de académico o la sucursal.\n- No elimine un profesor del pool porque deja una sucursal; retírelo de esa unidad."
          },
          "practicePath": "/admin/classes",
          "practiceLabel": {
            "vi": "Mở lớp học",
            "en": "Open classes",
            "zh": "打开班级",
            "th": "เปิดคลาส",
            "id": "Buka kelas",
            "ms": "Buka kelas",
            "fr": "Ouvrir les classes",
            "es": "Abrir clases"
          },
          "durationSec": 360,
          "accessPolicy": "INHERIT_COURSE"
        }
      ]
    },
    {
      "slug": "attendance-and-moovpass-chainwide",
      "title": {
        "vi": "Điểm danh và MoovPass toàn chuỗi",
        "en": "Attendance and MoovPass chainwide",
        "zh": "全链考勤与 MoovPass",
        "th": "การเข้าเรียนและ MoovPass ทั้งเครือข่าย",
        "id": "Kehadiran dan MoovPass se-rantai",
        "ms": "Kehadiran dan MoovPass seluruh rantaian",
        "fr": "Fréquentation et MoovPass de toute la chaîne",
        "es": "Asistencia y MoovPass de toda la cadena"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "attendance-chainwide",
          "title": {
            "vi": "Số điểm danh hình thành từ đâu",
            "en": "Where attendance numbers come from",
            "zh": "考勤数字从何而来",
            "th": "ตัวเลขการเข้าเรียนมาจากไหน",
            "id": "Dari mana angka kehadiran berasal",
            "ms": "Dari mana angka kehadiran datang",
            "fr": "D’où vient la fréquentation",
            "es": "¿De dónde salió la asistencia"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Số điểm danh hình thành từ đâu\n\n### Số điểm danh hình thành từ đâu\n\nSố điểm danh không phải là con số nhập tay cuối tháng. Nó được tạo từ từng buổi học, từng học viên và từng trạng thái như có mặt, vắng, đi muộn hoặc xin nghỉ. Khi chủ trung tâm xem báo cáo, hệ thống đang cộng lại các bản ghi gốc này.\n\nVì vậy nếu số điểm danh lệch, cách xử lý đúng là tìm về buổi học hoặc bản ghi gốc. Không nên sửa bằng bảng tính riêng, vì bảng tính không giải thích được vì sao số trong MoovPark khác số bên ngoài.\n\n#### Khi nào dùng bài này\n\nDùng khi cần kiểm tỉ lệ đi học, tính lương theo buổi, xem chất lượng lớp hoặc giải thích với phụ huynh về lịch sử tham gia.\n\n#### Quy trình thao tác\n\n- Mở Điểm danh.\n- Chọn khoảng thời gian cần xem.\n- Lọc theo chi nhánh, lớp hoặc học viên nếu màn hình có.\n- Mở chi tiết để xem trạng thái từng buổi.\n- Nếu phát hiện sai, ghi lại ngày học, lớp và người cần kiểm.\n\n#### Lỗi cần tránh\n\nĐừng chỉ nhìn tổng số rồi kết luận giáo viên hoặc chi nhánh làm sai. Hãy kiểm bản ghi gốc trước khi phản hồi.\n\n### Bốn tab báo cáo điểm danh\n\nMàn Điểm danh có nhiều cách nhìn dữ liệu. Mỗi tab trả lời một câu hỏi khác nhau: hôm nay lớp nào có học, học viên nào vắng nhiều, chi nhánh nào nhập thiếu dữ liệu, hoặc giáo viên nào có buổi cần kiểm.\n\nThói quen đúng là bắt đầu bằng câu hỏi, rồi mới chọn tab. Nếu bạn muốn xem tình hình trong ngày, hãy dùng tab theo ngày. Nếu muốn kiểm một lớp, hãy lọc theo lớp. Nếu phụ huynh hỏi lịch sử của con, hãy tìm theo học viên.\n\nKhi phụ huynh khiếu nại về đúng một buổi cụ thể, tab theo buổi là chỗ trả lời nhanh nhất. Và nếu số lượt quét của một ngày trông lệch so với sĩ số thực tế, nguyên nhân thường gặp nhất không phải giáo viên ghi sai, mà là ca học muộn bị tính sang ngày kế tiếp theo múi giờ. Kiểm mốc giờ trước khi kết luận ai làm sai.\n\n#### Khi nào dùng bài này\n\nDùng khi bạn thấy số tổng bất thường hoặc cần chuẩn bị số liệu cho họp vận hành.\n\n#### Quy trình thao tác\n\n- Mở Điểm danh.\n- Bấm lần lượt các tab để hiểu mỗi tab đang nhóm dữ liệu theo gì.\n- Chọn bộ lọc thời gian trước.\n- Lọc chi nhánh/lớp/học viên theo câu hỏi đang cần trả lời.\n- Mở chi tiết thay vì chỉ nhìn tổng.\n\n#### Lỗi cần tránh\n\nĐừng dùng một tab để trả lời mọi câu hỏi. Đọc sai góc nhìn sẽ dẫn đến kết luận sai về lớp, giáo viên hoặc chi nhánh.",
            "en": "## Where attendance numbers come from\n\n### Where attendance numbers come from\n\nAn attendance record is tied to a class **session**, not to a date — if a class runs two sessions on the same day, those are two separate records.\n\nEach record stores a *source*:\n\n- Recorded by the teacher on the app.\n- Recorded by branch staff on the admin page.\n- Generated by a MoovPass scan at the gate.\n\nWhen the numbers look off, the source column is the first place to check — it usually points straight at which branch is not entering data.\n\n#### What parents see\n\nParents can see their child's attendance history in the app almost immediately after it is recorded. So remind branches: attendance is not a draft — record it wrong and fix it later, and the parent has already seen the wrong version.\n\n#### Late corrections\n\nA past session can still be corrected, and every report recalculates against the new number. If tuition was already finalized based on the month's absence count, reconcile the invoice again after correcting.\n\n### The four attendance report tabs\n\n- **Overview** — chainwide attendance rate by period. Answers \"is this month worse than last month.\"\n- **By class** — which class is unusually low. Usually reveals a teacher problem or a bad time slot.\n- **By student** — who is absent a lot. This is a call list, not a blame list.\n- **By session** — check one specific session, used when a parent complains about a particular day.\n\n#### Data scope\n\nYou see the root center plus every branch, combined. A branch only sees its own share. The scope comes from the login account, not a filter — so there is no way to filter across to another center.\n\n#### Numbers off by one day\n\nThe date is calculated using the country timezone you set for the center. A late-night session easily lands on the next day in the report. Check the country in Settings before reporting a bug.\n\n#### What to do with these numbers\n\nRead them alongside that same branch's revenue. Revenue holding steady while the attendance rate slides is the earliest sign of losing students next term.",
            "zh": "## 考勤数字从何而来\n\n### 考勤数字从何而来\n\n考勤记录绑定的是班级的**课次**，不是日期——同一天如果班级有两个时段，那就是两条独立记录。\n\n每条记录都保存*来源*：\n\n- 教师在 App 上记录。\n- 分校员工在管理页面记录。\n- 由闸机的 MoovPass 扫描自动生成。\n\n数字看起来不对时，来源列是首先该查的地方——它通常直接指向哪个分校没有录入数据。\n\n#### 家长能看到什么\n\n考勤一记录，家长几乎立刻就能在 App 里看到孩子的出勤历史。所以要提醒分校：考勤不是草稿——记错再改，家长早已看到错误版本。\n\n#### 补录/更正\n\n已经过去的课次仍可以修改，所有报表都会按新数字重新计算。如果学费已按当月缺勤次数结算完毕，改完之后要重新核对发票。\n\n#### 快速检查\n\n- 打开 打开\"考勤\"页面。\n- 将「考勤数字从何而来」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/attendance`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 考勤报表的四个标签页\n\n- **总览**——按周期看整条连锁的出勤率，回答\"这个月比上个月差吗\"。\n- **按班级**——哪个班的出勤率异常低。通常揭示老师有问题或时段安排不好。\n- **按学员**——谁经常缺席。这是一份该打电话的名单，不是用来问责的名单。\n- **按课次**——查某一次具体课程，用于家长针对某天投诉的情况。\n\n#### 数据范围\n\n你看到的是总部加上所有分校的合计。分校只看得到自己那部分。这个范围来自登录账号，不是筛选器——所以没办法筛选查看到其他总部。\n\n#### 数字差一天\n\n日期按你为该中心设置的国家时区计算。深夜的课次很容易在报表上落到第二天。报错之前先在\"设置\"里检查国家配置。\n\n#### 这些数字该怎么用\n\n要和同一分校的收入一起看。收入不变但出勤率下滑，是下学期即将流失学员最早的信号。\n\n#### 快速检查\n\n- 打开 打开考勤报表。\n- 将「考勤报表的四个标签页」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/attendance`；请在该页面检查痕迹，不要用外部文件替代。",
            "th": "## ตัวเลขการเข้าเรียนมาจากไหน\n\n### ตัวเลขการเข้าเรียนมาจากไหน\n\nบันทึกการเข้าเรียนผูกอยู่กับ **คาบเรียน** ของชั้นเรียน ไม่ใช่กับวันที่ — วันเดียวกันที่ชั้นเรียนมีสองรอบ ก็ถือเป็นสองคาบแยกจากกัน\n\nแต่ละบันทึกจะเก็บ *แหล่งที่มา* ไว้ด้วย:\n\n- ครูบันทึกผ่านแอป\n- พนักงานสาขาบันทึกผ่านหน้าจัดการ\n- เกิดจากการสแกน MoovPass ที่ประตู\n\nเมื่อตัวเลขดูผิดปกติ คอลัมน์แหล่งที่มาคือจุดแรกที่ควรดู — มักจะชี้ตรงไปยังสาขาที่ไม่ได้กรอกข้อมูล\n\n#### ผู้ปกครองเห็นอะไร\n\nผู้ปกครองดูประวัติการเข้าเรียนของลูกในแอปได้เกือบทันทีหลังบันทึก จึงต้องเตือนสาขาว่า การเข้าเรียนไม่ใช่ฉบับร่าง — บันทึกผิดแล้วค่อยแก้ ผู้ปกครองก็ทันเห็นเวอร์ชันที่ผิดไปแล้ว\n\n#### การแก้ไขย้อนหลัง\n\nคาบที่ผ่านไปแล้วยังแก้ไขได้ และรายงานทุกฉบับจะคำนวณใหม่ตามตัวเลขล่าสุด หากปิดค่าเล่าเรียนตามจำนวนวันขาดเรียนของเดือนไปแล้ว ต้องกระทบยอดใบแจ้งหนี้ใหม่หลังแก้ไข\n\n### สี่แท็บของรายงานการเข้าเรียน\n\n- **ภาพรวม** — อัตราการเข้าเรียนของทั้งเครือข่ายตามช่วงเวลา ตอบคำถาม \"เดือนนี้แย่กว่าเดือนที่แล้วไหม\"\n- **ตามชั้นเรียน** — ชั้นเรียนไหนต่ำผิดปกติ มักเผยให้เห็นปัญหาครูหรือช่วงเวลาที่ไม่ดี\n- **ตามนักเรียน** — ใครขาดเรียนบ่อย นี่คือรายชื่อที่ต้องโทรหา ไม่ใช่รายชื่อที่ใช้ตำหนิ\n- **ตามคาบเรียน** — ตรวจสอบคาบเรียนที่เจาะจง ใช้เมื่อผู้ปกครองร้องเรียนเกี่ยวกับวันใดวันหนึ่ง\n\n#### ขอบเขตข้อมูล\n\nคุณเห็นศูนย์กลางรวมกับทุกสาขา สาขาเห็นเฉพาะส่วนของตัวเอง ขอบเขตมาจากบัญชีที่ล็อกอิน ไม่ใช่จากตัวกรอง — จึงไม่มีทางกรองเพื่อดูข้ามไปยังศูนย์อื่นได้\n\n#### ตัวเลขเหลื่อมกันหนึ่งวัน\n\nวันที่คำนวณตามเขตเวลาประเทศที่คุณระบุไว้ให้ศูนย์กลาง คาบดึกมักตกไปอยู่วันถัดไปในรายงาน ตรวจสอบประเทศในการตั้งค่าก่อนจะแจ้งว่าเป็นข้อผิดพลาด\n\n#### ใช้ตัวเลขนี้ทำอะไร\n\nอ่านคู่กับรายได้ของสาขานั้นเอง รายได้คงที่แต่อัตราการเข้าเรียนลดลง เป็นสัญญาณเร็วที่สุดของการจะเสียนักเรียนในเทอมถัดไป",
            "id": "## Dari mana angka kehadiran berasal\n\n### Dari mana angka kehadiran berasal\n\nCatatan kehadiran terikat pada **sesi** kelas, bukan pada tanggal — jika kelas punya dua sesi di hari yang sama, itu dua catatan terpisah.\n\nSetiap catatan menyimpan *sumbernya*:\n\n- Dicatat guru lewat aplikasi.\n- Dicatat staf cabang lewat halaman admin.\n- Dihasilkan dari pemindaian MoovPass di gerbang.\n\nSaat angkanya terlihat aneh, kolom sumber adalah tempat pertama yang harus dilihat — biasanya langsung menunjukkan cabang mana yang tidak memasukkan data.\n\n#### Yang dilihat orang tua\n\nOrang tua bisa melihat riwayat kehadiran anaknya di aplikasi hampir seketika setelah dicatat. Karena itu ingatkan cabang: kehadiran bukan draf — salah catat lalu diperbaiki, orang tua sudah sempat melihat versi yang salah.\n\n#### Koreksi belakangan\n\nSesi yang sudah lewat tetap bisa dikoreksi, dan semua laporan dihitung ulang sesuai angka baru. Jika biaya kursus sudah difinalkan berdasarkan jumlah ketidakhadiran bulan itu, rekonsiliasi ulang fakturnya setelah dikoreksi.\n\n### Empat tab laporan kehadiran\n\n- **Ringkasan** — tingkat kehadiran se-rantai per periode. Menjawab \"apakah bulan ini lebih buruk dari bulan lalu.\"\n- **Per kelas** — kelas mana yang rendah secara tidak wajar. Biasanya mengungkap masalah guru atau jam yang buruk.\n- **Per siswa** — siapa yang sering absen. Ini daftar untuk ditelepon, bukan daftar untuk disalahkan.\n- **Per sesi** — memeriksa satu sesi tertentu, dipakai saat orang tua mengeluh soal hari tertentu.\n\n#### Cakupan data\n\nAnda melihat kantor pusat ditambah seluruh cabang, digabung. Cabang hanya melihat bagiannya sendiri. Cakupan ini berasal dari akun login, bukan filter — jadi tidak ada cara memfilter untuk melihat silang ke pusat lain.\n\n#### Angka meleset satu hari\n\nTanggal dihitung berdasarkan zona waktu negara yang Anda tetapkan untuk pusat. Sesi larut malam mudah jatuh ke hari berikutnya di laporan. Periksa negara di Pengaturan sebelum melaporkan bug.\n\n#### Untuk apa angka ini dipakai\n\nBaca bersamaan dengan pendapatan cabang yang sama. Pendapatan stabil sementara tingkat kehadiran menurun adalah tanda paling awal akan kehilangan siswa di periode berikutnya.",
            "ms": "## Dari mana angka kehadiran datang\n\n### Dari mana angka kehadiran datang\n\nRekod kehadiran berpaut kepada **sesi** kelas, bukan tarikh — jika kelas mempunyai dua sesi pada hari yang sama, itu dua rekod berasingan.\n\nSetiap rekod menyimpan *sumbernya*:\n\n- Direkod guru melalui aplikasi.\n- Direkod kakitangan cawangan melalui halaman pentadbiran.\n- Dihasilkan daripada imbasan MoovPass di pintu.\n\nApabila angka kelihatan pelik, lajur sumber ialah tempat pertama yang perlu disemak — ia biasanya menunjukkan terus cawangan mana yang tidak memasukkan data.\n\n#### Apa yang ibu bapa lihat\n\nIbu bapa dapat melihat sejarah kehadiran anak mereka dalam aplikasi hampir sejurus selepas direkod. Oleh itu perlu ingatkan cawangan: kehadiran bukan draf — rekod tersalah kemudian dibetulkan, ibu bapa sudah sempat melihat versi yang salah.\n\n#### Pembetulan lewat\n\nSesi yang telah berlalu masih boleh dibetulkan, dan semua laporan dikira semula mengikut angka baharu. Jika yuran sudah difinalkan berdasarkan bilangan ketidakhadiran bulan itu, padankan semula invois selepas pembetulan.\n\n### Empat tab laporan kehadiran\n\n- **Gambaran keseluruhan** — kadar kehadiran seluruh rantaian mengikut tempoh. Menjawab \"adakah bulan ini lebih teruk daripada bulan lepas.\"\n- **Mengikut kelas** — kelas mana yang rendah secara luar biasa. Selalunya mendedahkan masalah guru atau slot masa yang buruk.\n- **Mengikut pelajar** — siapa yang kerap tidak hadir. Ini senarai untuk ditelefon, bukan senarai untuk dipersalahkan.\n- **Mengikut sesi** — semak satu sesi tertentu, digunakan apabila ibu bapa mengadu tentang hari tertentu.\n\n#### Skop data\n\nAnda melihat pusat ditambah semua cawangan, digabungkan. Cawangan hanya melihat bahagian mereka sendiri. Skop ini datang daripada akaun log masuk, bukan penapis — jadi tiada cara menapis untuk melihat merentasi ke pusat lain.\n\n#### Angka tersasar sehari\n\nTarikh dikira mengikut zon waktu negara yang anda tetapkan untuk pusat. Sesi lewat malam mudah jatuh ke hari berikutnya dalam laporan. Semak negara dalam Tetapan sebelum melaporkan pepijat.\n\n#### Kegunaan angka ini\n\nBaca bersama hasil cawangan yang sama. Hasil kekal stabil tetapi kadar kehadiran menurun adalah tanda paling awal akan kehilangan pelajar pada penggal berikutnya.",
            "fr": "## D’où venait la présence\n\n### D’où viennent les chiffres d’affluence\n\nLa présence n’est pas un numéro d’entrée manuelle à la fin du mois. Elle est générée à partir de chaque cours, de chaque élève, et de chaque statut tel que la présence, l’absence, le retard ou le temps de congé. Lorsque le propriétaire du centre consulte le rapport, le système additionne ces documents originaux. \n\nPar conséquent, si le score de présence est écarté, la bonne façon de le gérer est de retrouver la leçon ou l’enregistrement original. Il n’est pas recommandé de corriger cela avec une fiche d’exercices séparée, car la fiche n’explique pas pourquoi le chiffre dans le MoovPark diffère du numéro extérieur. \n\n#### Quand utiliser cet article\n\nUtilisez-les lorsque vous devez vérifier les taux de présence, calculer les salaires par session, vérifier la qualité des cours ou expliquer aux parents l’historique de participation. \n\n#### Processus d’opération\n\n- Salle ouverte. \n- Sélectionnez la période à regarder. \n- Filtrer par branche, classe ou étudiant si l’écran est disponible. \n- Ouvrir les détails pour consulter l’état de chaque session. \n- Si une erreur est détectée, notez la journée scolaire, la classe et la personne à vérifier. \n\n#### Erreurs à éviter\n\nNe regardez pas simplement les totaux en concluant que l’enseignant ou la branche a fait une erreur. Vérifiez le relevé de notes original avant de répondre. \n\n### Quatre onglets de rapport de présence\n\nL’écran Présence offre plusieurs façons d’examiner les données. Chaque onglet répond à une question différente : quelle classe est en classe aujourd’hui, quels élèves sont souvent absents, quelle branche a des données manquantes, ou quel enseignant a une réunion à vérifier. \n\nC’est une bonne habitude de commencer par une question, puis de sélectionner un onglet. Si vous voulez voir comment se passe la journée, utilisez l’onglet par jour. Si vous voulez vérifier une classe, filtrez par classe. Si vous demandez l’historique de votre enfant, cherchez par élève. \n\nLorsqu’un parent se plaint d’une session particulière, l’onglet session est l’endroit le plus rapide pour répondre. Et si les scans d’une journée diffèrent de la taille réelle de la classe, la cause la plus fréquente n’est pas l’erreur de dossier de l’enseignant, mais le report du service de fin de soirée au lendemain dans le fuseau horaire. Vérifiez le calendrier avant de conclure qui s’est trompé. \n\n#### Quand utiliser cet article\n\nUtilisé lorsque vous constatez un total inhabituel ou devez préparer des indicateurs pour une réunion opérationnelle. \n\n#### Processus d’opération\n\n- Salle ouverte. \n- Cliquez sur les onglets un par un pour comprendre selon quoi chaque onglet regroupe les données. \n- Sélectionner le filtre pré-temps. \n- Filtrer les branches/classes/étudiants par questions à répondre. \n- Détails ouverts au lieu de simplement regarder le total. \n\n#### Erreurs à éviter\n\nN’utilisez pas un seul onglet pour répondre à chaque question. Lire la mauvaise perspective mènera à de mauvaises conclusions sur la classe, l’enseignant ou la branche.",
            "es": "## ¿De dónde salió la asistencia\n\n### ¿De dónde salieron las cifras de asistencia\n\nLa asistencia no es un número de entrada manual al final del mes. Se genera a partir de cada clase, de cada estudiante y de cada estado, como asistencia, ausencia, retraso o ausencia. Cuando el propietario del centro consulta el informe, el sistema está sumando estos registros originales. \n\nPor lo tanto, si la puntuación de asistencia se desvía, la forma correcta de gestionarlo es encontrar la lección o grabación original. No se recomienda corregirlo con una hoja de trabajo separada, porque la hoja no explica por qué el número en la MoovPark es diferente del número exterior. \n\n#### Cuándo usar este artículo\n\nUtilízalo cuando necesites comprobar las tasas de asistencia, calcular salarios por sesión, revisar la calidad de las clases o explicar a los padres el historial de participación. \n\n#### Proceso de Operación\n\n- Asistencia abierta. \n- Selecciona el periodo de tiempo a ver. \n- Filtrar por rama, clase o estudiante si la pantalla está disponible. \n- Abrir los detalles para ver el estado de cada sesión. \n- Si se detecta un error, registrar el día escolar, la clase y la persona a revisar. \n\n#### Errores que evitar\n\nNo mires solo los totales y concluyas que el profesor o la rama hicieron algo mal. Consulta el expediente original antes de responder. \n\n### Cuatro pestañas de informes de asistencia\n\nLa pantalla de Asistencia ofrece muchas formas de ver los datos. Cada pestaña responde a una pregunta diferente: qué clase está en clase hoy, qué alumnos faltan mucho, qué rama tiene datos faltantes o qué profesor tiene una reunión que revisar. \n\nEs buena costumbre empezar con una pregunta y luego seleccionar una pestaña. Si quieres ver cómo va el día, usa la pestaña por día. Si quieres comprobar una clase, filtra por clase. Si pides el historial de tu hijo, busca por alumno. \n\nCuando un padre se queja de una sesión concreta, la pestaña de sesiones es el lugar más rápido para responder. Y si los escaneos de un día son diferentes al tamaño real de la clase, la causa más común no es el error de registro del profesor, sino el turno de tarde que se traslada al día siguiente en la zona horaria. Consulta la cronología antes de concluir quién lo hizo mal. \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando ves un total inusual o necesitas preparar métricas para una reunión operativa. \n\n#### Proceso de Operación\n\n- Asistencia abierta. \n- Haz clic en las pestañas una a una para entender por qué agrupa cada pestaña los datos. \n- Seleccione el filtro de pre-tiempo. \n- Filtrar ramas/clases/estudiantes por preguntas que necesitan respuesta. \n- Abrir detalles en lugar de solo mirar el total. \n\n#### Errores que evitar\n\nNo uses una sola pestaña para responder a todas las preguntas. Leer la perspectiva equivocada llevará a conclusiones erróneas sobre la clase, el profesor o la rama."
          },
          "practicePath": "/admin/attendance",
          "practiceLabel": {
            "vi": "Mở màn Điểm danh",
            "en": "Open Attendance screen",
            "zh": "打开\"考勤\"页面",
            "th": "เปิดหน้าจอการเข้าเรียน",
            "id": "Buka layar Kehadiran",
            "ms": "Buka skrin Kehadiran",
            "fr": "Liste d’ouverture Affluence",
            "es": "Lista de Apertura Asistencia"
          },
          "durationSec": 540,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Số điểm danh hình thành từ đâu",
                "en": "Where attendance numbers come from",
                "zh": "考勤数字从何而来",
                "th": "ตัวเลขการเข้าเรียนมาจากไหน",
                "id": "Dari mana angka kehadiran berasal",
                "ms": "Dari mana angka kehadiran datang"
              },
              "practicePath": "/admin/attendance",
              "practiceLabel": {
                "vi": "Mở màn Điểm danh",
                "en": "Open Attendance screen",
                "zh": "打开\"考勤\"页面",
                "th": "เปิดหน้าจอการเข้าเรียน",
                "id": "Buka layar Kehadiran",
                "ms": "Buka skrin Kehadiran"
              }
            },
            {
              "title": {
                "vi": "Bốn tab báo cáo điểm danh",
                "en": "The four attendance report tabs",
                "zh": "考勤报表的四个标签页",
                "th": "สี่แท็บของรายงานการเข้าเรียน",
                "id": "Empat tab laporan kehadiran",
                "ms": "Empat tab laporan kehadiran"
              },
              "practicePath": "/admin/attendance",
              "practiceLabel": {
                "vi": "Mở báo cáo Điểm danh",
                "en": "Open Attendance report",
                "zh": "打开考勤报表",
                "th": "เปิดรายงานการเข้าเรียน",
                "id": "Buka laporan Kehadiran",
                "ms": "Buka laporan Kehadiran"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        },
        {
          "slug": "moovpass-and-gate-scans",
          "title": {
            "vi": "Lượt MoovPass đến từ đâu",
            "en": "Where MoovPass credits come from",
            "zh": "MoovPass 次数从何而来",
            "th": "โควตา MoovPass มาจากไหน",
            "id": "Dari mana kredit MoovPass berasal",
            "ms": "Dari mana kredit MoovPass datang",
            "fr": "D’où MoovPass viens",
            "es": "De dónde MoovPass vienen"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Lượt MoovPass đến từ đâu\n\n### MoovPass là gì\nMoovPass là thẻ hoặc số lượt sử dụng dịch vụ của học viên: lượt vào cổng, lượt buổi học hoặc gói dịch vụ mà trung tâm áp dụng. Lượt không nhập tay. Khi chi nhánh xác nhận một đăng ký, hệ thống lấy số buổi khai trong lớp để cấp lượt cho học viên.\n\n### MoovPass mở theo gói nào\nMoovPass là tính năng theo gói cước, không đi kèm Website add-on. Menu có thể hiện cho CENTER, CENTER Hyper và COMPLEX; nếu gói chưa bật MoovPass, trang hiện banner và backend chặn tạo mã. Website add-on chỉ mở website công khai, không mở MoovPass. Vé cổng hoặc vé ngày chỉ có ở cây COMPLEX.\n\n### Quy trình thao tác\n- Mở MoovPass và tìm theo mã, học viên hoặc phụ huynh.\n- Kiểm loại lượt, trạng thái, tổng lượt và lượt còn lại.\n- Nạp thêm lượt hoặc in lại QR cho đúng mã.\n- Đối chiếu Lịch sử quét khi phụ huynh báo không vào được.\n\n### Lỗi cần tránh\n- Không cộng lượt bằng tay ngoài hệ thống.\n- Không nói mua Website add-on là có MoovPass.\n- Lượt còn lại phải khớp mã MoovPass và lịch sử quét.\n\n### Ba sự cố quét cổng hay gặp\nLỗi quét thường thuộc ba nhóm: học viên chưa đủ điều kiện vào lớp, mã hết lượt hoặc hết hạn, hoặc đi sai lớp/sai thời điểm. Dùng Lịch sử quét để xác định nhóm lỗi rồi chuyển đúng bộ phận: lễ tân kiểm đăng ký, kế toán kiểm tiền, học vụ kiểm lớp/lịch.",
            "en": "## Where MoovPass credits come from\n\n### What MoovPass is\nMoovPass is the student's service card or credit count: gate entries, class sessions, or a service package used by the centre. Credits are not entered by hand. When a branch confirms a registration, the system takes the session count declared on the class and grants the matching credits.\n\n### Which plan enables MoovPass\nMoovPass is a plan feature, not part of the Website add-on. The menu can appear for CENTER, Hyper CENTER, and COMPLEX; if the plan does not enable MoovPass, the page shows a banner and the backend blocks new cards. The Website add-on only opens the public website, not MoovPass. Gate tickets or day passes exist only in the COMPLEX tree.\n\n### Procedure\n- Open MoovPass and search by code, student, or parent.\n- Check credit type, status, total, and remaining credits.\n- Top up credits or reprint the QR for the right card.\n- Check Scan History when a parent says entry failed.\n\n### Avoid\n- Do not add credits by hand outside the system.\n- Do not say buying the Website add-on enables MoovPass.\n- Remaining credits must match the MoovPass card and scan history.\n\n### Three common gate incidents\nScan failures usually fall into three groups: the student is not eligible for the class, the card has no credits or has expired, or the student is at the wrong class/time. Use Scan History to identify the group, then route it correctly: reception checks registration, accounting checks payment, academic checks class/schedule.",
            "zh": "## MoovPass 次数从何而来\n\n### 什么是 MoovPass\nMoovPass 是学员的服务卡或可用次数：闸机入场、上课次数或中心采用的服务套餐。次数不能手工录入。分支机构确认报名时，系统按班级声明的课次数发放对应次数。\n\n### MoovPass 由哪个套餐开通\nMoovPass 是套餐功能，不随 Website 附加项赠送。CENTER、Hyper CENTER 和 COMPLEX 都可能看到菜单；如果套餐未开通 MoovPass，页面会显示提示，后端会阻止新建卡。Website 附加项只开通公开网站，不开通 MoovPass。闸机票或日票只属于 COMPLEX 树。\n\n### 操作步骤\n- 打开 MoovPass，按卡号、学员或家长搜索。\n- 检查次数类型、状态、总数和剩余次数。\n- 为正确的卡充值次数或重新打印二维码。\n- 家长说无法入场时，核对扫码历史。\n\n### 常见错误\n- 不要在系统外手工加次数。\n- 不要说购买 Website 附加项就有 MoovPass。\n- 剩余次数必须与 MoovPass 卡和扫码历史一致。\n\n### 三种常见闸机问题\n扫码失败通常分三类：学员不符合进班条件、卡没有次数或已过期、走错班级或时间。用扫码历史判断类别，再转给正确部门：前台查报名，会计查付款，教务查班级/课表。",
            "th": "## โควตา MoovPass มาจากไหน\n\n### MoovPass คืออะไร\nMoovPass คือบัตรบริการหรือจำนวนครั้งที่ผู้เรียนใช้: เข้าประตู คาบเรียน หรือแพ็กเกจบริการที่ศูนย์ใช้ จำนวนครั้งไม่ได้กรอกด้วยมือ เมื่อสาขายืนยันการลงทะเบียน ระบบจะใช้จำนวนคาบที่ประกาศในคลาสเพื่อออกจำนวนครั้งให้ผู้เรียน\n\n### MoovPass เปิดตามแพ็กเกจใด\nMoovPass เป็นฟีเจอร์ของแพ็กเกจ ไม่ได้มาพร้อมส่วนเสริม Website เมนูอาจแสดงสำหรับ CENTER, Hyper CENTER และ COMPLEX หากแพ็กเกจยังไม่เปิด MoovPass หน้าจะแสดงแบนเนอร์และ backend จะบล็อกการสร้างบัตร ส่วนเสริม Website เปิดเฉพาะเว็บไซต์สาธารณะ ไม่ได้เปิด MoovPass ตั๋วประตูหรือตั๋วรายวันมีเฉพาะในโครงสร้าง COMPLEX\n\n### ขั้นตอนการใช้งาน\n- เปิด MoovPass แล้วค้นหาด้วยรหัส ผู้เรียน หรือผู้ปกครอง\n- ตรวจประเภทจำนวนครั้ง สถานะ ยอดรวม และยอดคงเหลือ\n- เติมจำนวนครั้งหรือพิมพ์ QR ใหม่ให้ถูกบัตร\n- ตรวจประวัติการสแกนเมื่อผู้ปกครองแจ้งว่าเข้าไม่ได้\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าเพิ่มจำนวนครั้งด้วยมือภายนอกระบบ\n- อย่าบอกว่าซื้อส่วนเสริม Website แล้วได้ MoovPass\n- จำนวนคงเหลือต้องตรงกับบัตร MoovPass และประวัติการสแกน\n\n### ปัญหาประตูที่พบบ่อยสามแบบ\nการสแกนล้มเหลวมักมีสามกลุ่ม: ผู้เรียนไม่เข้าเงื่อนไขเข้าคลาส บัตรหมดจำนวนหรือหมดอายุ หรือเข้าผิดคลาส/เวลา ใช้ประวัติการสแกนแยกกลุ่มแล้วส่งต่อให้ถูกฝ่าย: เคาน์เตอร์ตรวจการลงทะเบียน บัญชีตรวจการชำระเงิน วิชาการตรวจคลาส/ตาราง",
            "id": "## Dari mana kredit MoovPass berasal\n\n### Apa itu MoovPass\nMoovPass adalah kartu layanan atau jumlah kredit siswa: masuk gerbang, sesi kelas, atau paket layanan yang dipakai pusat. Kredit tidak diisi manual. Saat cabang mengonfirmasi pendaftaran, sistem mengambil jumlah sesi pada kelas untuk memberi kredit yang sesuai.\n\n### Paket mana yang membuka MoovPass\nMoovPass adalah fitur paket, bukan bagian dari add-on Website. Menu dapat muncul untuk CENTER, Hyper CENTER, dan COMPLEX; jika paket belum mengaktifkan MoovPass, halaman menampilkan banner dan backend memblokir pembuatan kartu. Add-on Website hanya membuka website publik, bukan MoovPass. Tiket gerbang atau tiket harian hanya ada di pohon COMPLEX.\n\n### Alur kerja\n- Buka MoovPass dan cari berdasarkan kode, siswa, atau orang tua.\n- Periksa jenis kredit, status, total, dan sisa kredit.\n- Isi ulang kredit atau cetak ulang QR untuk kartu yang benar.\n- Periksa Riwayat Pindai saat orang tua melaporkan gagal masuk.\n\n### Kesalahan umum\n- Jangan menambah kredit manual di luar sistem.\n- Jangan bilang membeli add-on Website akan mendapatkan MoovPass.\n- Sisa kredit harus cocok dengan kartu MoovPass dan riwayat pindai.\n\n### Tiga masalah gerbang umum\nKegagalan pindai biasanya masuk tiga kelompok: siswa tidak memenuhi syarat kelas, kartu habis atau kedaluwarsa, atau salah kelas/waktu. Gunakan Riwayat Pindai untuk menentukan kelompok, lalu teruskan ke bagian tepat: resepsionis cek pendaftaran, akuntansi cek pembayaran, akademik cek kelas/jadwal.",
            "ms": "## Dari mana kredit MoovPass datang\n\n### Apa itu MoovPass\nMoovPass ialah kad perkhidmatan atau bilangan kredit pelajar: masuk pintu, sesi kelas atau pakej perkhidmatan yang digunakan pusat. Kredit tidak dimasukkan secara manual. Apabila cawangan mengesahkan pendaftaran, sistem mengambil bilangan sesi pada kelas untuk memberi kredit yang sepadan.\n\n### Pakej mana membuka MoovPass\nMoovPass ialah ciri pakej, bukan sebahagian daripada add-on Website. Menu boleh muncul untuk CENTER, Hyper CENTER dan COMPLEX; jika pakej belum membuka MoovPass, halaman memaparkan sepanduk dan backend menyekat penciptaan kad. Add-on Website hanya membuka laman web awam, bukan MoovPass. Tiket pintu atau tiket harian hanya ada dalam pokok COMPLEX.\n\n### Langkah kerja\n- Buka MoovPass dan cari mengikut kod, pelajar atau ibu bapa.\n- Semak jenis kredit, status, jumlah dan baki kredit.\n- Tambah nilai atau cetak semula QR untuk kad yang betul.\n- Semak Sejarah Imbasan apabila ibu bapa melaporkan gagal masuk.\n\n### Kesilapan biasa\n- Jangan tambah kredit secara manual di luar sistem.\n- Jangan kata membeli add-on Website akan mendapat MoovPass.\n- Baki kredit mesti sepadan dengan kad MoovPass dan sejarah imbasan.\n\n### Tiga masalah pintu biasa\nKegagalan imbas biasanya tiga kumpulan: pelajar tidak layak masuk kelas, kad habis atau luput, atau salah kelas/masa. Gunakan Sejarah Imbasan untuk mengenal pasti kumpulan, kemudian salurkan kepada bahagian betul: kaunter semak pendaftaran, akauntan semak bayaran, akademik semak kelas/jadual.",
            "fr": "## D’où viennent les crédits MoovPass\n\n### Qu’est-ce que MoovPass\nMoovPass est la carte de service ou le nombre de crédits de l’élève : entrées au portique, séances de classe ou forfait de service utilisé par le centre. Les crédits ne se saisissent pas à la main. Quand une unité confirme une inscription, le système reprend le nombre de séances déclaré sur la classe et accorde les crédits correspondants.\n\n### Quel forfait ouvre MoovPass\nMoovPass est une fonction du forfait, pas un avantage du module Website. Le menu peut apparaître pour CENTER, Hyper CENTER et COMPLEX ; si le forfait n’ouvre pas MoovPass, la page affiche un bandeau et le serveur bloque la création de cartes. Le module Website n’ouvre que le site public, pas MoovPass. Les billets de portique ou de journée n’existent que dans l’arbre COMPLEX.\n\n### Procédure\n- Ouvrez MoovPass et recherchez par code, élève ou parent.\n- Vérifiez le type de crédit, le statut, le total et le solde.\n- Rechargez ou réimprimez le QR de la bonne carte.\n- Consultez l’historique des scans si un parent signale un refus d’entrée.\n\n### Erreurs à éviter\n- N’ajoutez pas de crédits à la main hors du système.\n- Ne dites pas que le module Website donne MoovPass.\n- Le solde doit correspondre à la carte MoovPass et à l’historique des scans.\n\n### Trois incidents de portique fréquents\nLes échecs de scan tombent souvent en trois groupes : élève non éligible à la classe, carte sans crédit ou expirée, ou mauvaise classe/horaire. Utilisez l’historique pour identifier le groupe, puis orientez : accueil pour l’inscription, comptabilité pour le paiement, académique pour la classe.",
            "es": "## De dónde vienen los créditos MoovPass\n\n### Qué es MoovPass\nMoovPass es la tarjeta de servicio o el número de créditos del alumno: entradas al acceso, sesiones de clase o un paquete de servicio del centro. Los créditos no se introducen a mano. Cuando una sucursal confirma una inscripción, el sistema toma las sesiones declaradas en la clase y concede los créditos correspondientes.\n\n### Qué plan abre MoovPass\nMoovPass es una función del plan, no parte del complemento Website. El menú puede aparecer para CENTER, Hyper CENTER y COMPLEX; si el plan no abre MoovPass, la página muestra un aviso y el backend bloquea la creación de tarjetas. El complemento Website solo abre la web pública, no MoovPass. Las entradas de acceso o pases diarios solo existen en el árbol COMPLEX.\n\n### Procedimiento\n- Abra MoovPass y busque por código, alumno o padre.\n- Revise tipo de crédito, estado, total y saldo.\n- Recargue créditos o reimprima el QR de la tarjeta correcta.\n- Consulte el Historial de escaneos si el padre dice que no pudo entrar.\n\n### Errores a evitar\n- No añada créditos a mano fuera del sistema.\n- No diga que comprar el complemento Website da MoovPass.\n- El saldo debe coincidir con la tarjeta MoovPass y el historial de escaneos.\n\n### Tres incidencias habituales de acceso\nLos fallos de escaneo suelen ser tres: alumno no elegible para la clase, tarjeta sin créditos o caducada, o clase/horario equivocados. Use el historial para identificar el grupo y derive: recepción para inscripción, contabilidad para pago, académico para clase."
          },
          "practicePath": "/admin/moovpass",
          "practiceLabel": {
            "vi": "Mở màn MoovPass",
            "en": "Open MoovPass screen",
            "zh": "打开 MoovPass 页面",
            "th": "เปิดหน้าจอ MoovPass",
            "id": "Buka layar MoovPass",
            "ms": "Buka skrin MoovPass",
            "fr": "Ouverture MoovPass",
            "es": "Apertura MoovPass"
          },
          "durationSec": 480,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Lượt MoovPass đến từ đâu",
                "en": "Where MoovPass credits come from",
                "zh": "MoovPass 次数从何而来",
                "th": "โควตา MoovPass มาจากไหน",
                "id": "Dari mana kredit MoovPass berasal",
                "ms": "Dari mana kredit MoovPass datang"
              },
              "practicePath": "/admin/moovpass",
              "practiceLabel": {
                "vi": "Mở màn MoovPass",
                "en": "Open MoovPass screen",
                "zh": "打开 MoovPass 页面",
                "th": "เปิดหน้าจอ MoovPass",
                "id": "Buka layar MoovPass",
                "ms": "Buka skrin MoovPass"
              }
            },
            {
              "title": {
                "vi": "Ba sự cố quét cổng hay gặp",
                "en": "Three common gate-scan issues",
                "zh": "三种常见的闸机扫描问题",
                "th": "สามปัญหาที่พบบ่อยในการสแกนที่ประตู",
                "id": "Tiga masalah umum pemindaian gerbang",
                "ms": "Tiga isu imbasan pintu yang biasa berlaku"
              },
              "practicePath": "/admin/moovpass?tab=history",
              "practiceLabel": {
                "vi": "Xem lịch sử quét",
                "en": "View scan history",
                "zh": "查看扫描历史",
                "th": "ดูประวัติการสแกน",
                "id": "Lihat riwayat pemindaian",
                "ms": "Lihat sejarah imbasan"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Bản ghi điểm danh gắn với đơn vị nào?",
              "en": "What unit is an attendance record tied to?",
              "zh": "考勤记录绑定的是哪个单位？",
              "th": "บันทึกการเข้าเรียนผูกอยู่กับหน่วยใด?",
              "id": "Catatan kehadiran terikat pada satuan apa?",
              "ms": "Rekod kehadiran berpaut kepada unit apa?",
              "fr": "À quelle unité le dossier de présence est-il rattaché ?",
              "es": "¿A qué unidad está vinculado el registro de asistencia?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Ngày",
                  "en": "Date",
                  "zh": "日期",
                  "th": "วันที่",
                  "id": "Tanggal",
                  "ms": "Tarikh",
                  "fr": "Date",
                  "es": "Fecha"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Buổi học của lớp",
                  "en": "A class session",
                  "zh": "班级的课次",
                  "th": "คาบเรียนของชั้นเรียน",
                  "id": "Sesi kelas",
                  "ms": "Sesi kelas",
                  "fr": "Sessions de cours",
                  "es": "Sesiones de clase"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tuần học",
                  "en": "A study week",
                  "zh": "学习周",
                  "th": "สัปดาห์การเรียน",
                  "id": "Minggu belajar",
                  "ms": "Minggu pembelajaran",
                  "fr": "Semaine scolaire",
                  "es": "Semana escolar"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Học viên",
                  "en": "The student",
                  "zh": "学员",
                  "th": "นักเรียน",
                  "id": "Siswa",
                  "ms": "Pelajar",
                  "fr": "Étudiants",
                  "es": "Estudiantes"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Cùng một ngày mà lớp có hai ca thì đó là hai buổi tách biệt.",
              "en": "If a class runs two sessions on the same day, those are two separate records.",
              "zh": "同一天如果班级有两个时段，那就是两条独立记录。",
              "th": "วันเดียวกันที่ชั้นเรียนมีสองรอบ ก็ถือเป็นสองคาบแยกจากกัน",
              "id": "Jika kelas punya dua sesi di hari yang sama, itu dua catatan terpisah.",
              "ms": "Jika kelas mempunyai dua sesi pada hari yang sama, itu dua rekod berasingan.",
              "fr": "Le même jour, la classe a deux shifts, ce sont deux séances séparées.",
              "es": "El mismo día, la clase tiene dos turnos, son dos sesiones separadas."
            }
          },
          {
            "question": {
              "vi": "Số lượt MoovPass của một học viên bằng gì?",
              "en": "What does a student's MoovPass credit count equal?",
              "zh": "学员的 MoovPass 次数等于什么？",
              "th": "จำนวนโควตา MoovPass ของนักเรียนคนหนึ่งเท่ากับอะไร?",
              "id": "Jumlah kredit MoovPass seorang siswa sama dengan apa?",
              "ms": "Bilangan kredit MoovPass seorang pelajar bersamaan dengan apa?",
              "fr": "Quel est le nombre de MoovPass d’un élève ?",
              "es": "¿Cuál es el número de MoovPass de un estudiante?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Số do lễ tân nhập tay khi phát thẻ",
                  "en": "A number reception types in by hand when issuing the card",
                  "zh": "发卡时前台手动输入的数字",
                  "th": "ตัวเลขที่เจ้าหน้าที่ต้อนรับป้อนด้วยมือตอนออกบัตร",
                  "id": "Angka yang diinput manual resepsionis saat menerbitkan kartu",
                  "ms": "Angka yang dimasukkan secara manual oleh kaunter penerimaan semasa mengeluarkan kad",
                  "fr": "Numéro saisi par la réceptionniste lors de la remise de la carte",
                  "es": "Número introducido por la recepcionista al entregar la tarjeta"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Số buổi của lớp mà học viên đăng ký",
                  "en": "The session count of the class the student registered for",
                  "zh": "学员报名班级的课次数",
                  "th": "จำนวนคาบเรียนของชั้นเรียนที่นักเรียนลงทะเบียน",
                  "id": "Jumlah sesi kelas yang didaftarkan siswa",
                  "ms": "Bilangan sesi kelas yang didaftarkan pelajar",
                  "fr": "Nombre de sessions de cours auxquelles les élèves sont inscrits",
                  "es": "Número de sesiones de clase en las que están matriculados los estudiantes"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Số ngày còn lại của khoá học",
                  "en": "The number of days left in the course",
                  "zh": "课程剩余天数",
                  "th": "จำนวนวันที่เหลือของคอร์ส",
                  "id": "Jumlah hari tersisa dari kursus",
                  "ms": "Bilangan hari yang tinggal bagi kursus",
                  "fr": "Les jours restants, bien sûr",
                  "es": "Días restantes, por supuesto"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Một con số cố định theo gói cước",
                  "en": "A fixed number set by the plan",
                  "zh": "由套餐固定设定的数字",
                  "th": "ตัวเลขคงที่ตามแพ็กเกจ",
                  "id": "Angka tetap sesuai paket",
                  "ms": "Angka tetap mengikut pakej",
                  "fr": "Un nombre fixe selon le plan",
                  "es": "Un número fijo según el plan"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Không nhập tay được. Muốn thêm lượt phải đi từ đăng ký, không phải sửa thẻ.",
              "en": "It cannot be entered by hand. Getting more credits must go through registration, not editing the card.",
              "zh": "无法手动输入。想要更多次数必须走报名流程，不能直接改卡。",
              "th": "ป้อนด้วยมือไม่ได้ หากต้องการโควตาเพิ่มต้องทำผ่านการลงทะเบียน ไม่ใช่แก้ที่บัตร",
              "id": "Tidak bisa diinput manual. Menambah kredit harus lewat pendaftaran, bukan mengedit kartu.",
              "ms": "Tidak boleh dimasukkan secara manual. Menambah kredit mesti melalui pendaftaran, bukan mengubah kad.",
              "fr": "Je ne peux pas entrer manuellement. Si vous voulez ajouter des tours, vous devez passer de l’enregistrement, pas de la correction de carte.",
              "es": "No puedo entrar manualmente. Si quieres añadir turnos, tienes que ir desde registro, no corrección de carta."
            }
          },
          {
            "question": {
              "vi": "Hạn dùng của thẻ MoovPass bắt đầu tính từ khi nào?",
              "en": "When does a MoovPass card's validity start counting from?",
              "zh": "MoovPass 卡的有效期从什么时候开始算？",
              "th": "วันหมดอายุของบัตร MoovPass เริ่มนับจากเมื่อไร?",
              "id": "Sejak kapan masa berlaku kartu MoovPass mulai dihitung?",
              "ms": "Bila tempoh sah kad MoovPass mula dikira?",
              "fr": "Quand commence la période de validité de MoovPass carte ?",
              "es": "¿Cuándo empieza el periodo de validez de MoovPass tarjeta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Ngày cấp thẻ",
                  "en": "The issue date",
                  "zh": "发卡当天",
                  "th": "วันที่ออกบัตร",
                  "id": "Tanggal terbit",
                  "ms": "Tarikh dikeluarkan",
                  "fr": "Date d’émission de la carte",
                  "es": "Fecha de emisión de la tarjeta"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ngày khai giảng lớp",
                  "en": "The class's start date",
                  "zh": "班级开课那天",
                  "th": "วันเปิดเรียนของชั้นเรียน",
                  "id": "Tanggal mulai kelas",
                  "ms": "Tarikh mula kelas",
                  "fr": "Jour d’ouverture des cours",
                  "es": "Día de apertura de clase"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Lần quét đầu tiên",
                  "en": "The first scan",
                  "zh": "首次扫描",
                  "th": "การสแกนครั้งแรก",
                  "id": "Pemindaian pertama",
                  "ms": "Imbasan pertama",
                  "fr": "Premier scan",
                  "es": "Primer escaneo"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Đầu tháng kế tiếp",
                  "en": "The start of the following month",
                  "zh": "下个月初",
                  "th": "ต้นเดือนถัดไป",
                  "id": "Awal bulan berikutnya",
                  "ms": "Awal bulan berikutnya",
                  "fr": "Début du mois prochain",
                  "es": "A principios del mes que viene"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Nhờ vậy học viên đóng tiền sớm rồi nghỉ hè hai tháng vẫn không mất hạn.",
              "en": "This is why a student who pays early and takes a two-month summer break still does not lose validity.",
              "zh": "正因如此，学员早早交了钱又放两个月暑假，也不会失效。",
              "th": "ด้วยเหตุนี้ นักเรียนที่จ่ายเงินก่อนแล้วหยุดพักร้อนสองเดือน จึงยังไม่หมดอายุ",
              "id": "Inilah sebabnya siswa yang membayar lebih awal lalu libur musim panas dua bulan tetap tidak kehilangan masa berlakunya.",
              "ms": "Inilah sebabnya pelajar yang membayar awal kemudian bercuti musim panas selama dua bulan masih tidak kehilangan tempoh sahnya.",
              "fr": "En conséquence, les étudiants paient en avance puis prennent deux mois de vacances d’été sans expiration.",
              "es": "Como resultado, los estudiantes pagan adelantado y luego toman unas vacaciones de verano de dos meses sin vencimiento."
            }
          },
          {
            "question": {
              "vi": "Học viên báo đã đóng tiền nhưng quét cổng không nhận. Kiểm tra gì trước tiên?",
              "en": "A student says they already paid, but the gate scan is not accepted. What do you check first?",
              "zh": "学员说已经付款了，但闸机扫描不通过。首先该检查什么？",
              "th": "นักเรียนบอกว่าจ่ายเงินแล้ว แต่สแกนที่ประตูไม่ผ่าน ควรตรวจสอบอะไรก่อน?",
              "id": "Siswa mengaku sudah membayar, tapi pemindaian di gerbang tidak diterima. Apa yang diperiksa lebih dulu?",
              "ms": "Pelajar berkata sudah membayar, tetapi imbasan di pintu tidak diterima. Apa yang perlu disemak dahulu?",
              "fr": "L’étudiant a rapporté avoir payé l’argent mais ne l’avoir pas reçu en scannant la porte. Que vérifier en premier ?",
              "es": "El estudiante informó que había pagado el dinero pero no lo recibió al escanear la puerta. ¿Qué comprobar primero?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Thẻ có bị hỏng không",
                  "en": "Whether the card is damaged",
                  "zh": "卡有没有损坏",
                  "th": "บัตรเสียหรือไม่",
                  "id": "Apakah kartunya rusak",
                  "ms": "Sama ada kad rosak",
                  "fr": "La carte est-elle endommagée",
                  "es": "¿Está dañada la tarjeta"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đăng ký đã được xác nhận chưa",
                  "en": "Whether the registration has been confirmed",
                  "zh": "报名是否已确认",
                  "th": "การลงทะเบียนได้รับการยืนยันแล้วหรือยัง",
                  "id": "Apakah pendaftaran sudah dikonfirmasi",
                  "ms": "Sama ada pendaftaran telah disahkan",
                  "fr": "L’abonnement a-t-il été confirmé",
                  "es": "¿Se ha confirmado la suscripción?"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Máy quét có kết nối mạng không",
                  "en": "Whether the scanner has a network connection",
                  "zh": "扫描机有没有连网",
                  "th": "เครื่องสแกนเชื่อมต่อเครือข่ายหรือไม่",
                  "id": "Apakah pemindai terhubung jaringan",
                  "ms": "Sama ada pengimbas mempunyai sambungan rangkaian",
                  "fr": "Le scanner a-t-il une connexion réseau",
                  "es": "¿El escáner tiene conexión de red?"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Học viên có đúng lịch học hôm nay không",
                  "en": "Whether the student is scheduled to have class today",
                  "zh": "学员今天是否有排课",
                  "th": "นักเรียนมีคาบเรียนวันนี้ตรงตามตารางหรือไม่",
                  "id": "Apakah siswa memang terjadwal kelas hari ini",
                  "ms": "Sama ada pelajar memang berjadual kelas hari ini",
                  "fr": "Les élèves sont-ils dans les horaires aujourd’hui ?",
                  "es": "¿Están los estudiantes en horario hoy?"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chưa xác nhận thì chưa có lượt nào được cấp, quét bao nhiêu lần cũng không nhận. Đây là nguyên nhân của phần lớn ca báo lỗi.",
              "en": "Without confirmation, no credit has been granted, and no number of scans will be accepted. This is the cause of most reported cases.",
              "zh": "未确认就意味着还没有发放任何次数，扫多少次也不会通过。这是绝大多数报错工单的原因。",
              "th": "หากยังไม่ยืนยัน จะยังไม่มีการให้โควตาใดๆ ต่อให้สแกนกี่ครั้งก็ไม่ผ่าน นี่คือสาเหตุของเคสแจ้งปัญหาส่วนใหญ่",
              "id": "Tanpa konfirmasi, belum ada kredit yang diberikan, dan berapa kali pun dipindai tidak akan diterima. Ini penyebab sebagian besar kasus yang dilaporkan.",
              "ms": "Tanpa pengesahan, tiada kredit diberikan, dan berapa kali pun diimbas ia tidak akan diterima. Ini punca kebanyakan kes yang dilaporkan.",
              "fr": "Si elle n’a pas été confirmée, aucun tour n’a été émis, peu importe combien de fois il est scanné, il ne sera pas reçu. C’est la cause de la majorité des cas de signalement d’erreurs.",
              "es": "Si no se ha confirmado, no se ha emitido ningún turno, por mucho que se escanee, no será recibido. Esta es la causa de la mayoría de los casos de reporte de errores."
            }
          },
          {
            "question": {
              "vi": "Số lượt quét của một ngày trông lệch so với sĩ số thực tế. Nguyên nhân thường gặp nhất?",
              "en": "The scan count for a day looks off compared to the actual headcount. What is the most common cause?",
              "zh": "某一天的扫描次数看起来和实际到场人数对不上。最常见的原因是什么？",
              "th": "จำนวนการสแกนของวันหนึ่งดูเหลื่อมกับจำนวนคนจริง สาเหตุที่พบบ่อยที่สุดคืออะไร?",
              "id": "Jumlah pindaian pada satu hari terlihat meleset dibanding jumlah kehadiran sebenarnya. Penyebab paling umum?",
              "ms": "Bilangan imbasan pada satu hari kelihatan tidak selari dengan jumlah kehadiran sebenar. Punca paling biasa?",
              "fr": "Le nombre de scans par jour semble différent de la taille réelle de la classe. Quelle est la cause la plus fréquente ?",
              "es": "El número de escaneos en un día es diferente al tamaño real de la clase. ¿Cuál es la causa más común?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Máy quét đếm trùng",
                  "en": "The scanner is double-counting",
                  "zh": "扫描机重复计数",
                  "th": "เครื่องสแกนนับซ้ำ",
                  "id": "Pemindai menghitung ganda",
                  "ms": "Pengimbas mengira dua kali",
                  "fr": "Scanner de comptage de vers",
                  "es": "Escáner de Conteo de Gusanos"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ca học muộn bị tính sang ngày kế tiếp theo múi giờ",
                  "en": "A late session gets counted into the next day by timezone",
                  "zh": "深夜的课次因时区被算到了第二天",
                  "th": "คาบดึกถูกนับเข้าวันถัดไปตามเขตเวลา",
                  "id": "Sesi larut malam tertanggal ke hari berikutnya karena zona waktu",
                  "ms": "Sesi lewat malam dikira ke hari berikutnya kerana zon waktu",
                  "fr": "Les shifts de fin de soirée sont reportés au lendemain selon le fuseau horaire",
                  "es": "Los turnos nocturnos se trasladan al día siguiente según la zona horaria"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Học viên quét hộ nhau",
                  "en": "Students are scanning for each other",
                  "zh": "学员互相代刷",
                  "th": "นักเรียนสแกนแทนกัน",
                  "id": "Siswa saling memindaikan kartu satu sama lain",
                  "ms": "Pelajar saling mengimbas untuk satu sama lain",
                  "fr": "Les praticiens s’examinent mutuellement",
                  "es": "Los practicantes se escanean entre sí"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Báo cáo cập nhật chậm một ngày",
                  "en": "The report updates a day late",
                  "zh": "报表延迟一天更新",
                  "th": "รายงานอัปเดตช้าไปหนึ่งวัน",
                  "id": "Laporan terlambat diperbarui satu hari",
                  "ms": "Laporan lewat dikemas kini sehari",
                  "fr": "Mise à jour du rapport avec un jour de retard",
                  "es": "Actualización del informe con un día de retraso"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Ngày tính theo múi giờ quốc gia khai trong Cài đặt. Kiểm tra chỗ đó trước khi báo lỗi.",
              "en": "The date is calculated using the country timezone set in Settings. Check that before reporting a bug.",
              "zh": "日期是按'设置'里配置的国家时区计算的。报错之前先检查这一点。",
              "th": "วันที่คำนวณตามเขตเวลาประเทศที่ตั้งไว้ในการตั้งค่า ตรวจสอบจุดนี้ก่อนแจ้งว่าเป็นข้อผิดพลาด",
              "id": "Tanggal dihitung berdasarkan zona waktu negara yang diatur di Pengaturan. Periksa itu dulu sebelum melaporkan bug.",
              "ms": "Tarikh dikira mengikut zon waktu negara yang ditetapkan dalam Tetapan. Semak itu dahulu sebelum melaporkan pepijat.",
              "fr": "La date est dans le fuseau horaire du pays indiqué dans les Paramètres. Vérifiez cet endroit avant de signaler une erreur.",
              "es": "La fecha está en el huso horario del país declarado en Configuración. Comprueba ese lugar antes de reportar un error."
            }
          },
          {
            "question": {
              "vi": "Phụ huynh khiếu nại về đúng một buổi cụ thể. Mở tab nào của báo cáo điểm danh?",
              "en": "A parent complains about one specific session. Which attendance report tab do you open?",
              "zh": "家长针对某一次具体课程投诉。该打开考勤报表哪个标签页？",
              "th": "ผู้ปกครองร้องเรียนเกี่ยวกับคาบเรียนคาบใดคาบหนึ่งโดยเฉพาะ ควรเปิดแท็บใดของรายงานการเข้าเรียน?",
              "id": "Orang tua mengeluh soal satu sesi tertentu. Tab laporan kehadiran mana yang dibuka?",
              "ms": "Ibu bapa mengadu tentang satu sesi tertentu. Tab laporan kehadiran mana yang perlu dibuka?",
              "fr": "Les parents se plaignent d’une seule session en particulier. Quel onglet du rapport d’assiduité est ouvert ?",
              "es": "Los padres se quejan exactamente de una sesión en particular. ¿Qué pestaña del informe de asistencia está abierta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tổng quan",
                  "en": "Overview",
                  "zh": "总览",
                  "th": "ภาพรวม",
                  "id": "Ringkasan",
                  "ms": "Gambaran keseluruhan",
                  "fr": "Aperçu",
                  "es": "Resumen"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Theo lớp",
                  "en": "By class",
                  "zh": "按班级",
                  "th": "ตามชั้นเรียน",
                  "id": "Per kelas",
                  "ms": "Mengikut kelas",
                  "fr": "Par classe",
                  "es": "Por clase"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Theo học viên",
                  "en": "By student",
                  "zh": "按学员",
                  "th": "ตามนักเรียน",
                  "id": "Per siswa",
                  "ms": "Mengikut pelajar",
                  "fr": "Par les étudiants",
                  "es": "Por estudiantes"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Theo buổi",
                  "en": "By session",
                  "zh": "按课次",
                  "th": "ตามคาบเรียน",
                  "id": "Per sesi",
                  "ms": "Mengikut sesi",
                  "fr": "Par session",
                  "es": "Por sesión"
                },
                "correct": true
              }
            ],
            "explanation": {
              "vi": "Mỗi tab trả lời một câu hỏi khác nhau; tab Theo buổi dùng để soát từng buổi.",
              "en": "Each tab answers a different question; the By session tab is for auditing one specific session.",
              "zh": "每个标签页回答不同的问题；'按课次'标签用于核查某一次具体课程。",
              "th": "แต่ละแท็บตอบคำถามที่ต่างกัน แท็บตามคาบเรียนใช้สำหรับตรวจสอบคาบเรียนที่เจาะจง",
              "id": "Setiap tab menjawab pertanyaan berbeda; tab Per sesi dipakai untuk memeriksa satu sesi tertentu.",
              "ms": "Setiap tab menjawab soalan berbeza; tab Mengikut sesi digunakan untuk menyemak satu sesi tertentu.",
              "fr": "Chaque onglet répond à une question différente ; L’onglet Par session est utilisé pour contrôler chaque session.",
              "es": "Cada pestaña responde a una pregunta diferente; La pestaña Por sesión se utiliza para controlar cada sesión."
            }
          }
        ]
      }
    },
    {
      "slug": "finance-and-subscription",
      "title": {
        "vi": "Tài chính và gói cước",
        "en": "Finance and subscription",
        "zh": "财务与订阅套餐",
        "th": "การเงินและแพ็กเกจสมาชิก",
        "id": "Keuangan dan langganan",
        "ms": "Kewangan dan langganan pakej",
        "fr": "Finance & Plans",
        "es": "Finanzas y planes"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "bank-and-online-payments",
          "title": {
            "vi": "Tài khoản ngân hàng của chuỗi",
            "en": "The chain's bank accounts",
            "zh": "连锁的银行账户",
            "th": "บัญชีธนาคารของเครือข่าย",
            "id": "Rekening bank rantai",
            "ms": "Akaun bank rantaian",
            "fr": "Compte bancaire de la chaîne",
            "es": "Cuenta bancaria de la cadena"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Tài khoản ngân hàng của chuỗi\n\n### Tài khoản ngân hàng của chuỗi\n\nTài khoản ngân hàng là thông tin nơi trung tâm nhận tiền. Mục này khác với Online Payment. Tài khoản ngân hàng giúp hiển thị và đối chiếu thông tin nhận tiền; Online Payment là kết nối cổng thanh toán tự động.\n\nKhi cập nhật tài khoản ngân hàng, hãy kiểm kỹ tên ngân hàng, số tài khoản, tên chủ tài khoản và phạm vi áp dụng. Một lỗi nhỏ ở số tài khoản có thể làm cả ca thu tiền bị lệch hoặc phụ huynh chuyển sai nơi.\n\nBa điều cần nhớ về hạn mức và phạm vi. Hạn mức tài khoản ngân hàng tính chung cho trung tâm và toàn bộ chi nhánh trực thuộc, không phải mỗi nơi một suất, và gói Trial hiện được một tài khoản. Chi nhánh chưa khai tài khoản riêng thì tự dùng tài khoản của trung tâm gốc, không bị treo việc thu tiền. Tài khoản mới do chi nhánh gửi lên chỉ bắt đầu nhận tiền sau khi trung tâm gốc duyệt, nên đừng công bố số tài khoản mới cho phụ huynh trước bước duyệt.\n\n#### Khi nào dùng bài này\n\nDùng khi trung tâm đổi tài khoản nhận tiền, thêm tài khoản cho chi nhánh được uỷ quyền, hoặc cần kiểm thông tin đối soát với hoá đơn.\n\n#### Quy trình thao tác\n\n- Mở Tài khoản ngân hàng.\n- Kiểm danh sách tài khoản và trạng thái đang dùng.\n- Mở form thêm hoặc sửa tài khoản.\n- Nhập thông tin theo chứng từ ngân hàng.\n- Lưu và kiểm lại một lần nữa trước khi thông báo cho phụ huynh/chi nhánh.\n\n#### Lỗi cần tránh\n\nĐừng xoá tài khoản cũ nếu nó còn liên quan đến hoá đơn hoặc lịch sử thanh toán. Hãy ngừng dùng hoặc đổi trạng thái nếu cần.\n\n### Thanh toán online khác gì tài khoản ngân hàng\n\nTrong MoovPark, Tài khoản ngân hàng và Thanh toán online đều liên quan đến tiền, nhưng không làm cùng một việc. Tài khoản ngân hàng là thông tin nơi trung tâm nhận tiền: tên ngân hàng, số tài khoản, tên chủ tài khoản. Phụ huynh có thể nhìn thông tin này để chuyển khoản thủ công hoặc để nhân viên đối chiếu.\n\nThanh toán online là phần kết nối cổng thanh toán tự động. Khi bật đúng, phụ huynh thanh toán qua đường dẫn hoặc mã thanh toán, hệ thống nhận kết quả trả về và cập nhật trạng thái nhanh hơn. Nói đơn giản: tài khoản ngân hàng trả lời câu hỏi \"tiền về đâu\", còn thanh toán online trả lời câu hỏi \"hệ thống có tự biết phụ huynh đã trả tiền chưa\".\n\n#### Khi nào dùng bài này\n\nDùng khi trung tâm muốn giảm việc kiểm chuyển khoản thủ công, muốn phụ huynh thanh toán nhanh hơn, hoặc khi kế toán cần hiểu vì sao một giao dịch online khác với một giao dịch chuyển khoản thường.\n\n#### Quy trình thao tác\n\n- Mở Thanh toán online.\n- Kiểm trạng thái đã kết nối hay chưa.\n- Nếu chưa kết nối, chuẩn bị thông tin nhà cung cấp thanh toán theo hướng dẫn của trung tâm.\n- Nếu đã kết nối, kiểm tên nhà cung cấp, mã định danh và đường dẫn nhận thông báo thanh toán.\n- Không bấm ngắt kết nối hoặc lưu cấu hình mới trên dữ liệu thật khi chưa được phép.\n\n#### Lỗi cần tránh\n\nĐừng nhầm Thanh toán online với Tài khoản ngân hàng. Có tài khoản ngân hàng chưa có nghĩa là hệ thống tự xác nhận tiền. Muốn tự động xác nhận, trung tâm phải cấu hình kết nối thanh toán đúng và kiểm thử trước khi cho phụ huynh dùng rộng rãi.",
            "en": "## The chain's bank accounts\n\n### The chain's bank accounts\n\nA branch cannot confirm any registration without a receiving account. The account is declared by you at the root center — so this has to be done on day one, before the branch even opens a class.\n\n#### Why confirmation must come with proof\n\nConfirming a registration both records revenue and grants the student a gate credit. One action produces two real consequences, so it needs evidence attached — otherwise, three months later, nobody can reconstruct what actually happened. That is why a branch must attach a transfer screenshot or receipt before it can confirm.\n\n#### A branch declaring its own account\n\nAllowed, if you have turned on delegation for this area. Without its own account, a branch automatically uses the root center's. Once a branch starts keeping its own books, give it its own account; otherwise money from every location piles into one account and you lose the ability to reconcile.\n\nChanges submitted by a branch **do not take effect immediately**. The root center must approve before the list of receiving accounts is replaced; if rejected, the system keeps the currently active list. This mechanism prevents a branch from silently changing where tuition is received without the chain owner knowing.\n\n#### Trial plan\n\nThe Trial plan currently caps you at **1 bank account** for the whole root tenant. That is enough to test the payment flow; wanting more accounts means moving to a plan with a higher limit.\n\n### Online payment versus bank account\n\nIn MoovPark, Bank Accounts and Online Payment both relate to money, but they do not do the same job. A bank account is the place where the center receives money: bank name, account number, and account holder. Parents can use it for manual transfers, and staff can use it for reconciliation.\n\nOnline Payment is the automatic payment connection. When configured correctly, a parent can pay through a payment link or payment code, and the system can receive the result and update the payment status faster. In simple words: bank account answers \"where does the money go\", while online payment answers \"can the system know the parent has paid\".\n\n#### When to use this lesson\n\nUse this when the center wants to reduce manual transfer checking, make parent payment easier, or help accounting understand the difference between an online payment and a normal transfer.\n\n#### Operating flow\n\n- Open Online Payment.\n- Check whether it is connected.\n- If it is not connected, prepare the provider information required by the center.\n- If it is connected, check the provider name, client identifier, and payment notification URL.\n- Do not disconnect or save a new configuration on real data unless you are allowed.\n\n#### Mistake to avoid\n\nDo not confuse Online Payment with Bank Accounts. Having a bank account does not mean the system can automatically confirm money. For automatic confirmation, the center must configure the payment connection and test it before parents use it broadly.",
            "zh": "## 连锁的银行账户\n\n### 连锁的银行账户\n\n分校如果没有收款账户，就无法确认任何报名。账户由你在总部申报——所以这件事必须在第一天就做好，甚至要在分校开班之前。\n\n#### 为什么确认必须附凭证\n\n确认报名同时会产生两个真实结果：记录收入、并给学员发放门禁次数。一个操作产生两个真实后果，就必须附带证据，否则三个月后没人能还原当时发生了什么。因此分校必须附上转账截图或收据才能确认。\n\n#### 分校单独申报账户\n\n可以，前提是你已经为这个模块开启了授权。如果分校还没有单独申报，就会自动使用总部的账户。分校一旦开始自行做账，就该给它单独的账户——否则各处的钱汇入同一个账户，你就没法对账了。\n\n分校提交的更改**不会立即生效**。必须经总部审批，收款账户列表才会被替换；如果被拒绝，系统保留当前生效的列表。这个机制防止分校在连锁负责人不知情的情况下擅自更改学费收款去向。\n\n#### Trial 套餐\n\nTrial 套餐目前对整个根租户最多允许 **1 个银行账户**。这个额度足够试用收款流程；想要更多账户，需要换成额度更高的套餐。\n\n#### 快速检查\n\n- 打开 打开\"银行账户\"页面。\n- 将「连锁的银行账户」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/bank-accounts`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 在线支付与银行账户的区别\n\n在 MoovPark 里，银行账户和在线支付都和收款有关，但作用不同。银行账户是中心收钱的地方，包括银行名称、账号和户名。家长可以按这些信息手动转账，员工也可以用它来对账。\n\n在线支付是自动收款连接。配置正确后，家长可以通过支付链接或支付码付款，系统收到结果后能更快更新支付状态。简单说，银行账户回答“钱到哪里”，在线支付回答“系统能不能自动知道家长已经付款”。\n\n#### 什么时候使用本课\n\n当中心想减少人工查转账、让家长付款更方便，或会计需要区分在线支付和普通转账时使用。\n\n#### 操作流程\n\n- 打开在线支付。\n- 检查是否已经连接。\n- 如果尚未连接，先准备中心要求的支付服务商资料。\n- 如果已经连接，检查服务商名称、客户识别信息和支付通知地址。\n- 未经允许，不要在真实数据上断开连接或保存新配置。\n\n#### 避免的错误\n\n不要把在线支付和银行账户混为一谈。有银行账户不代表系统会自动确认收款。要自动确认，中心必须正确配置支付连接，并先测试，再让家长大范围使用。",
            "th": "## บัญชีธนาคารของเครือข่าย\n\n### บัญชีธนาคารของเครือข่าย\n\nสาขาจะยืนยันการลงทะเบียนไม่ได้เลยถ้ายังไม่มีบัญชีรับเงิน บัญชีนี้คุณเป็นผู้แจ้งที่ศูนย์กลาง — ดังนั้นนี่คือสิ่งที่ต้องทำตั้งแต่วันแรก ก่อนที่สาขาจะเปิดชั้นเรียนด้วยซ้ำ\n\n#### ทำไมการยืนยันต้องมีหลักฐานประกอบ\n\nการยืนยันการลงทะเบียนทำให้เกิดผลจริงสองอย่างพร้อมกัน คือบันทึกรายได้และให้โควตาผ่านประตูแก่นักเรียน การกระทำเดียวที่ก่อผลจริงสองอย่างจึงต้องมีหลักฐานแนบ ไม่เช่นนั้นอีกสามเดือนต่อมาจะไม่มีใครสร้างเหตุการณ์ที่เกิดขึ้นจริงกลับมาได้ ด้วยเหตุนี้สาขาจึงต้องแนบภาพโอนเงินหรือใบเสร็จก่อนจึงจะยืนยันได้\n\n#### สาขาแจ้งบัญชีของตัวเอง\n\nทำได้ หากคุณเปิดการมอบสิทธิ์ในส่วนนี้แล้ว หากยังไม่ได้แจ้งบัญชีแยกต่างหาก สาขาจะใช้บัญชีของศูนย์กลางโดยอัตโนมัติ เมื่อสาขาเริ่มทำบัญชีเอง ควรแจ้งบัญชีแยกให้พวกเขา ไม่เช่นนั้นเงินจากทุกที่จะไหลเข้าบัญชีเดียวกันและคุณจะไม่สามารถกระทบยอดได้\n\nการเปลี่ยนแปลงที่สาขาส่งมา**จะยังไม่มีผลทันที** ศูนย์กลางต้องอนุมัติก่อนรายการบัญชีรับเงินจึงจะถูกแทนที่ หากปฏิเสธ ระบบจะคงรายการที่ใช้งานอยู่เดิมไว้ กลไกนี้ป้องกันไม่ให้สาขาแอบเปลี่ยนที่รับค่าเล่าเรียนโดยที่เจ้าของเครือข่ายไม่รู้\n\n#### แพ็กเกจ Trial\n\nแพ็กเกจ Trial ปัจจุบันมีสูงสุด **1 บัญชีธนาคาร** สำหรับทั้ง root tenant นี่คือโควตาที่เพียงพอสำหรับทดลองขั้นตอนการรับเงิน หากต้องการบัญชีมากกว่านี้ ต้องใช้แพ็กเกจที่มีโควตาสูงกว่า\n\n### การชำระเงินออนไลน์ต่างจากบัญชีธนาคารอย่างไร\n\nใน MoovPark บัญชีธนาคารและการชำระเงินออนไลน์เกี่ยวข้องกับเงินเหมือนกัน แต่ทำหน้าที่คนละอย่าง บัญชีธนาคารคือข้อมูลปลายทางรับเงินของศูนย์ เช่น ชื่อธนาคาร เลขบัญชี และชื่อเจ้าของบัญชี ผู้ปกครองใช้โอนเงินเองได้ และพนักงานใช้ตรวจสอบยอดได้\n\nการชำระเงินออนไลน์คือการเชื่อมต่อช่องทางรับเงินอัตโนมัติ เมื่อเชื่อมต่อถูกต้อง ผู้ปกครองชำระผ่านลิงก์หรือรหัสชำระเงิน และระบบรับผลกลับมาเพื่ออัปเดตสถานะได้เร็วขึ้น พูดง่าย ๆ บัญชีธนาคารตอบว่า \"เงินเข้าไหน\" ส่วนการชำระเงินออนไลน์ตอบว่า \"ระบบรู้เองไหมว่าจ่ายแล้ว\"\n\n#### ใช้บทนี้เมื่อไร\n\nใช้เมื่อศูนย์ต้องการลดการตรวจสลิปด้วยมือ ทำให้ผู้ปกครองจ่ายง่ายขึ้น หรือให้ฝ่ายบัญชีเข้าใจความต่างระหว่างการจ่ายออนไลน์กับการโอนปกติ\n\n#### ขั้นตอนทำงาน\n\n- เปิดการชำระเงินออนไลน์\n- ตรวจว่ายังไม่เชื่อมหรือเชื่อมแล้ว\n- หากยังไม่เชื่อม ให้เตรียมข้อมูลผู้ให้บริการตามที่ศูนย์กำหนด\n- หากเชื่อมแล้ว ให้ตรวจชื่อผู้ให้บริการ รหัสลูกค้า และลิงก์รับแจ้งผลชำระเงิน\n- อย่าตัดการเชื่อมหรือบันทึกค่าใหม่บนข้อมูลจริงถ้ายังไม่ได้รับอนุญาต\n\n#### ข้อผิดพลาดที่ควรเลี่ยง\n\nอย่าสับสนการชำระเงินออนไลน์กับบัญชีธนาคาร การมีบัญชีธนาคารไม่ได้แปลว่าระบบยืนยันเงินให้อัตโนมัติ หากต้องการยืนยันอัตโนมัติ ศูนย์ต้องตั้งค่าการเชื่อมต่อและทดสอบก่อนให้ผู้ปกครองใช้งานจริง",
            "id": "## Rekening bank rantai\n\n### Rekening bank rantai\n\nCabang tidak bisa mengonfirmasi pendaftaran apa pun tanpa rekening penerima. Rekening ini didaftarkan oleh Anda di kantor pusat — jadi ini harus dilakukan sejak hari pertama, bahkan sebelum cabang membuka kelas.\n\n#### Mengapa konfirmasi wajib disertai bukti\n\nMengonfirmasi pendaftaran sekaligus mencatat pendapatan dan memberikan kredit gerbang ke siswa. Satu tindakan menghasilkan dua konsekuensi nyata, jadi harus disertai bukti — kalau tidak, tiga bulan kemudian tidak ada yang bisa merekonstruksi apa yang sebenarnya terjadi. Karena itu cabang harus melampirkan tangkapan layar transfer atau kuitansi sebelum bisa mengonfirmasi.\n\n#### Cabang mendaftarkan rekening sendiri\n\nBoleh, jika Anda sudah mengaktifkan delegasi untuk bagian ini. Tanpa rekening sendiri, cabang otomatis memakai rekening kantor pusat. Begitu cabang mulai membukukan sendiri, daftarkan rekening terpisah untuknya — kalau tidak, uang dari semua lokasi menumpuk di satu rekening dan Anda kehilangan kemampuan rekonsiliasi.\n\nPerubahan yang dikirim cabang **tidak langsung berlaku**. Kantor pusat harus menyetujui dulu baru daftar rekening penerima diganti; jika ditolak, sistem tetap memakai daftar yang sedang aktif. Mekanisme ini mencegah cabang diam-diam mengubah tujuan penerimaan biaya kursus tanpa sepengetahuan pemilik rantai.\n\n#### Paket Trial\n\nPaket Trial saat ini membatasi maksimal **1 rekening bank** untuk seluruh tenant root. Ini batas yang cukup untuk mencoba alur pembayaran; ingin lebih banyak rekening berarti harus memakai paket dengan batas yang lebih tinggi.\n\n### Perbedaan pembayaran online dan rekening bank\n\nDi MoovPark, Rekening Bank dan Pembayaran Online sama-sama berhubungan dengan uang, tetapi tugasnya berbeda. Rekening bank adalah tempat pusat menerima uang: nama bank, nomor rekening, dan nama pemilik rekening. Orang tua bisa memakainya untuk transfer manual, dan staf bisa memakainya untuk mencocokkan pembayaran.\n\nPembayaran Online adalah koneksi pembayaran otomatis. Jika dikonfigurasi dengan benar, orang tua bisa membayar melalui tautan atau kode pembayaran, lalu sistem menerima hasilnya dan memperbarui status lebih cepat. Singkatnya: rekening bank menjawab \"uang masuk ke mana\", sedangkan pembayaran online menjawab \"apakah sistem bisa tahu orang tua sudah membayar\".\n\n#### Kapan memakai pelajaran ini\n\nGunakan saat pusat ingin mengurangi pemeriksaan transfer manual, membuat pembayaran orang tua lebih mudah, atau membantu akuntansi memahami perbedaan pembayaran online dan transfer biasa.\n\n#### Alur kerja\n\n- Buka Pembayaran Online.\n- Periksa apakah sudah terhubung.\n- Jika belum terhubung, siapkan informasi penyedia pembayaran sesuai arahan pusat.\n- Jika sudah terhubung, periksa nama penyedia, identitas klien, dan alamat pemberitahuan pembayaran.\n- Jangan memutus koneksi atau menyimpan konfigurasi baru pada data asli tanpa izin.\n\n#### Kesalahan yang perlu dihindari\n\nJangan samakan Pembayaran Online dengan Rekening Bank. Memiliki rekening bank belum berarti sistem bisa mengonfirmasi uang secara otomatis. Untuk konfirmasi otomatis, pusat harus mengatur koneksi pembayaran dengan benar dan mengujinya sebelum dipakai luas oleh orang tua.",
            "ms": "## Akaun bank rantaian\n\n### Akaun bank rantaian\n\nCawangan tidak dapat mengesahkan sebarang pendaftaran tanpa akaun penerima. Akaun ini didaftarkan oleh anda di pusat — jadi ini perlu dibuat pada hari pertama, malah sebelum cawangan membuka kelas.\n\n#### Mengapa pengesahan mesti disertakan bukti\n\nMengesahkan pendaftaran serentak merekod hasil dan memberikan kredit pintu kepada pelajar. Satu tindakan menghasilkan dua kesan sebenar, jadi mesti disertai bukti — jika tidak, tiga bulan kemudian tiada siapa dapat membina semula apa yang sebenarnya berlaku. Oleh itu cawangan mesti melampirkan tangkapan skrin pemindahan atau resit sebelum dapat mengesahkan.\n\n#### Cawangan mendaftarkan akaun sendiri\n\nBoleh, jika anda telah mengaktifkan pewakilan bagi bahagian ini. Tanpa akaun sendiri, cawangan secara automatik menggunakan akaun pusat. Sebaik sahaja cawangan mula membuat akaun sendiri, daftarkan akaun berasingan untuknya — jika tidak, wang dari semua lokasi akan terkumpul dalam satu akaun dan anda kehilangan keupayaan untuk memadankan.\n\nPerubahan yang dihantar cawangan **tidak berkuat kuasa serta-merta**. Pusat perlu meluluskan dahulu baru senarai akaun penerima digantikan; jika ditolak, sistem mengekalkan senarai yang sedang aktif. Mekanisme ini mengelakkan cawangan menukar destinasi penerimaan yuran secara senyap tanpa pengetahuan pemilik rantaian.\n\n#### Pakej Trial\n\nPakej Trial pada masa ini menghadkan maksimum **1 akaun bank** bagi keseluruhan tenant root. Ini had yang mencukupi untuk mencuba aliran kutipan bayaran; mahukan lebih banyak akaun bermaksud perlu menggunakan pakej dengan had lebih tinggi.\n\n### Perbezaan bayaran online dan akaun bank\n\nDalam MoovPark, Akaun Bank dan Bayaran Online sama-sama berkaitan dengan wang, tetapi tugasnya berbeza. Akaun bank ialah tempat pusat menerima wang: nama bank, nombor akaun dan nama pemilik akaun. Ibu bapa boleh menggunakannya untuk pindahan manual, dan staf boleh menggunakannya untuk semakan bayaran.\n\nBayaran Online ialah sambungan pembayaran automatik. Apabila dikonfigurasi dengan betul, ibu bapa boleh membayar melalui pautan atau kod bayaran, kemudian sistem menerima keputusan dan mengemas kini status dengan lebih cepat. Ringkasnya: akaun bank menjawab \"wang masuk ke mana\", manakala bayaran online menjawab \"adakah sistem boleh tahu ibu bapa sudah membayar\".\n\n#### Bila menggunakan pelajaran ini\n\nGunakan apabila pusat mahu mengurangkan semakan pindahan manual, memudahkan bayaran ibu bapa, atau membantu perakaunan memahami perbezaan bayaran online dan pindahan biasa.\n\n#### Aliran kerja\n\n- Buka Bayaran Online.\n- Semak sama ada ia sudah bersambung.\n- Jika belum bersambung, sediakan maklumat penyedia bayaran mengikut arahan pusat.\n- Jika sudah bersambung, semak nama penyedia, pengenalan klien dan alamat pemberitahuan bayaran.\n- Jangan putuskan sambungan atau simpan konfigurasi baharu pada data sebenar tanpa kebenaran.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan samakan Bayaran Online dengan Akaun Bank. Mempunyai akaun bank tidak bermaksud sistem boleh mengesahkan wang secara automatik. Untuk pengesahan automatik, pusat mesti menetapkan sambungan bayaran dengan betul dan mengujinya sebelum digunakan secara meluas oleh ibu bapa.",
            "fr": "## Compte bancaire de la chaîne\n\n### Compte bancaire en chaîne\n\nLe compte bancaire est l’information par laquelle le centre reçoit de l’argent. Cette section diffère du paiement en ligne. Le compte bancaire aide à afficher et comparer les informations sur les reçus d’argent ; Le paiement en ligne est une connexion automatique via passerelle de paiement. \n\nLors de la mise à jour de votre compte bancaire, vérifiez à nouveau le nom de la banque, le numéro de compte, le nom du titulaire du compte et le champ d’application de la demande. Une petite erreur dans le numéro de compte peut déséquilibrer tout le recouvrement ou déplacer le parent au mauvais endroit. \n\nTrois points à retenir concernant les limites et la portée. La limite du compte bancaire est calculée pour le centre et toutes les agences affiliées, pas pour un seul endroit par lieu, et le forfait d’essai est actuellement disponible pour un seul compte. Les agences qui n’ont pas ouvert leur propre compte peuvent utiliser le compte du centre d’origine, sans être suspendues de la collecte d’argent. Les nouveaux comptes envoyés par la succursale ne commenceront à recevoir de l’argent qu’après l’approbation du centre d’origine, donc ne déclarez pas le nouveau numéro de compte aux parents avant l’approbation. \n\n#### Quand utiliser cet article\n\nUtilisé lorsque le centre modifie le compte pour recevoir de l’argent, ajoute un compte à une agence autorisée ou doit vérifier les informations par rapport à la facture. \n\n#### Processus d’opération\n\n- Ouvre un compte bancaire. \n- Vérifiez la liste des comptes et du statut que vous utilisez. \n- Ouvrir le formulaire Ajouter ou Modifier le compte. \n- Saisissez les informations selon le document bancaire. \n- Sauvegarder et vérifier à nouveau avant d’en informer les parents/affiliés. \n\n#### Erreurs à éviter\n\nNe supprimez pas votre ancien compte s’il est encore lié à votre historique de facturation ou de paiement. Arrêtez de l’utiliser ou changez votre statut si nécessaire. \n\n### Le paiement en ligne est différent d’un compte bancaire\n\nDans MoovPark, les comptes bancaires et les paiements en ligne sont tous deux liés à l’argent, mais ils ne font pas la même chose. Les comptes bancaires sont les informations où le centre reçoit de l’argent : nom de la banque, numéro de compte, nom du titulaire de compte. Les parents peuvent consulter ces informations pour des transferts manuels ou pour que le personnel puisse comparer. \n\nLe paiement en ligne est la connexion de la passerelle de paiement automatique. Lorsque le paiement est correctement activé, les parents paient via le lien ou le code de paiement, le système reçoit le résultat du retour et met à jour le statut plus rapidement. En résumé : le compte bancaire répond à la question « où va l’argent », tandis que le paiement en ligne répond à la question « le système sait-il si le parent a payé ? » \n\n#### Quand utiliser cet article\n\nUtilisé lorsque le centre souhaite réduire les chèques de transfert manuels, souhaite que les parents paient plus rapidement, ou lorsque le comptable doit comprendre pourquoi une transaction en ligne diffère d’une transaction de transfert classique. \n\n#### Processus d’opération\n\n- Paiement en ligne ouvert. \n- Vérifiez l’état de la connexion. \n- Si vous n’êtes pas connecté, préparez les informations du fournisseur de paiement selon les instructions du centre. \n- Si connecté, vérifiez le nom du fournisseur, l’identifiant et le chemin de notification de paiement. \n- Ne cliquez pas sur déconnexion ni ne sauvegardez de nouvelles configurations sur des données réelles sans autorisation. \n\n#### Erreurs à éviter\n\nNe confondez pas le paiement en ligne avec le compte bancaire. Avoir un compte bancaire ne signifie pas que le système confirme l’argent lui-même. Pour confirmer automatiquement, le centre doit configurer la bonne connexion de paiement et la tester avant de permettre son utilisation généralisée par les parents.",
            "es": "## Cuenta bancaria de la cadena\n\n### Cadena bancaria\n\nLa cuenta bancaria es la información donde el centro recibe el dinero. Esta sección es diferente de Pago en Línea. La cuenta bancaria ayuda a mostrar y comparar la información de recibos de dinero; El Pago en Línea es una conexión automática de pasarela de pago. \n\nAl actualizar tu cuenta bancaria, revisa el nombre del banco, el número de cuenta, el nombre del titular y el alcance de la solicitud. Un pequeño error en el número de cuenta puede hacer que todo el cambio de cobro se altere o que el padre lo traslade al lugar equivocado. \n\nTres cosas a tener en cuenta sobre los límites y el alcance. El límite de cuenta bancaria se calcula para el centro y todas las sucursales afiliadas, no para un solo sitio por lugar, y el paquete de prueba está disponible actualmente para una cuenta. Las sucursales que no hayan abierto sus propias cuentas pueden usar la cuenta del centro original sin ser suspendidas por cobrar dinero. Las nuevas cuentas enviadas por la sucursal solo empezarán a recibir dinero después de que el centro original lo apruebe, así que no anuncies el nuevo número de cuenta a los padres antes de la aprobación. \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando el centro cambia la cuenta para recibir dinero, añade una cuenta a una sucursal autorizada o necesita comprobar la información con la factura. \n\n#### Proceso de Operación\n\n- Abre una cuenta bancaria. \n- Comprueba la lista de cuentas y estado que estás usando. \n- Abrir el formulario Añadir o Editar Cuenta. \n- Introduce la información según el documento bancario. \n- Guardar y revisar de nuevo antes de notificar a padres o afiliados. \n\n#### Errores que evitar\n\nNo borres tu cuenta antigua si sigue relacionada con tu historial de facturación o pagos. Deja de usarla o cambia tu estado si es necesario. \n\n### El pago online es diferente de una cuenta bancaria\n\nEn MoovPark, las cuentas bancarias y los pagos online están relacionados con el dinero, pero no hacen lo mismo. Las cuentas bancarias son información donde recibe el centro el dinero: nombre del banco, número de cuenta, nombre del titular de la cuenta. Los padres pueden consultar esta información para transferencias manuales o para que el personal compare. \n\nEl pago online es la conexión de la pasarela de pago automática. Cuando se activa correctamente, los padres pagan mediante el enlace o código de pago, el sistema recibe el resultado de la devolución y actualiza el estado más rápido. En pocas palabras: la cuenta bancaria responde a la pregunta \"¿dónde va el dinero?\", mientras que el pago online responde a la pregunta \"¿sabe el sistema si el padre ha pagado?\". \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando el centro quiere reducir los cheques de transferencia manuales, quiere que los padres paguen más rápido o cuando el contable necesita entender por qué una transacción online es diferente de una transferencia normal. \n\n#### Proceso de Operación\n\n- Pago abierto online. \n- Comprueba el estado de la conexión. \n- Si no está conectado, prepare la información del proveedor de pagos según las instrucciones del centro. \n- Si está conectado, comprueba el nombre del proveedor, el identificador y la ruta de notificación de pago. \n- No hacer clic en desconectar ni guardar nuevas configuraciones en datos reales sin permiso. \n\n#### Errores que evitar\n\nNo confundas el pago online con la cuenta bancaria. Tener una cuenta bancaria no significa que el sistema confirme el dinero en sí. Para confirmarlo automáticamente, el centro debe configurar la conexión de pago correcta y comprobarla antes de permitir que los padres la utilicen ampliamente."
          },
          "practicePath": "/admin/bank-accounts",
          "practiceLabel": {
            "vi": "Mở màn Tài khoản ngân hàng",
            "en": "Open Bank Accounts screen",
            "zh": "打开\"银行账户\"页面",
            "th": "เปิดหน้าจอบัญชีธนาคาร",
            "id": "Buka layar Rekening Bank",
            "ms": "Buka skrin Akaun Bank",
            "fr": "Compte bancaire ouvert",
            "es": "Cuenta bancaria abierta"
          },
          "durationSec": 540,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Tài khoản ngân hàng của chuỗi",
                "en": "The chain's bank accounts",
                "zh": "连锁的银行账户",
                "th": "บัญชีธนาคารของเครือข่าย",
                "id": "Rekening bank rantai",
                "ms": "Akaun bank rantaian"
              },
              "practicePath": "/admin/bank-accounts",
              "practiceLabel": {
                "vi": "Mở màn Tài khoản ngân hàng",
                "en": "Open Bank Accounts screen",
                "zh": "打开\"银行账户\"页面",
                "th": "เปิดหน้าจอบัญชีธนาคาร",
                "id": "Buka layar Rekening Bank",
                "ms": "Buka skrin Akaun Bank"
              }
            },
            {
              "title": {
                "vi": "Thanh toán online khác gì tài khoản ngân hàng",
                "en": "Online payment versus bank account",
                "zh": "在线支付与银行账户的区别",
                "th": "การชำระเงินออนไลน์ต่างจากบัญชีธนาคารอย่างไร",
                "id": "Perbedaan pembayaran online dan rekening bank",
                "ms": "Perbezaan bayaran online dan akaun bank"
              },
              "practicePath": "/admin/payment-provider",
              "practiceLabel": {
                "vi": "Mở màn Thanh toán online",
                "en": "Open Online Payment screen",
                "zh": "打开在线支付页面",
                "th": "เปิดหน้าชำระเงินออนไลน์",
                "id": "Buka layar Pembayaran Online",
                "ms": "Buka skrin Bayaran Online"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        },
        {
          "slug": "invoices-and-revenue",
          "title": {
            "vi": "Hai loại hoá đơn, đừng đọc nhầm",
            "en": "Two kinds of invoices, do not confuse them",
            "zh": "两种发票，别弄混了",
            "th": "ใบแจ้งหนี้สองประเภท อย่าอ่านผิด",
            "id": "Dua jenis faktur, jangan salah baca",
            "ms": "Dua jenis invois, jangan keliru",
            "fr": "Deux types de factures, ne vous méprenez pas",
            "es": "Dos tipos de facturas, no te equivoques"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Hai loại hoá đơn, đừng đọc nhầm\n\n### Hai loại hoá đơn, đừng đọc nhầm\n\nTrong MoovPark có hai nhóm hoá đơn dễ bị nhầm. Nhóm thứ nhất là hoá đơn vận hành với phụ huynh/học viên, ví dụ học phí, đăng ký hoặc MoovPass. Nhóm thứ hai là hoá đơn gói cước nền tảng, tức trung tâm trả tiền để dùng phần mềm.\n\nMàn Hoá đơn dùng cho tiền vận hành hằng ngày. Màn Gói cước dùng để xem gói cước, lịch sử mua gói hoặc nâng gói. Khi đối soát, hãy hỏi trước: đây là tiền phụ huynh trả cho trung tâm, hay tiền trung tâm trả cho MoovPark?\n\n#### Khi nào dùng bài này\n\nDùng khi kế toán hoặc quản lý cần kiểm tiền, xuất VAT, giải thích giao dịch hoặc so sánh doanh thu với gói cước.\n\n#### Quy trình thao tác\n\n- Mở Hoá đơn để kiểm học phí, đăng ký hoặc MoovPass.\n- Mở Gói cước để kiểm gói cước nền tảng.\n- Đối chiếu người trả tiền, số tiền, thời gian và trạng thái.\n- Ghi chú nếu cần người khác xử lý tiếp.\n\n#### Lỗi cần tránh\n\nĐừng lấy hoá đơn gói cước để giải thích tiền học phí, và đừng lấy hoá đơn học phí để đối soát tiền trung tâm trả cho nền tảng.\n\n### Đọc doanh thu toàn chuỗi\n\nDoanh thu cho biết tiền đang đến từ đâu, theo thời gian nào và từ chi nhánh nào. Với tài khoản chủ trung tâm, màn này dùng để nhìn sức khoẻ tài chính của toàn chuỗi, không chỉ một lớp hoặc một giao dịch đơn lẻ.\n\nKhi đọc doanh thu, đừng chỉ nhìn số lớn hay nhỏ. Hãy so với hoá đơn, đăng ký và điểm danh. Doanh thu tăng nhưng lớp vắng nhiều có thể là dấu hiệu lịch học chưa vận hành tốt. Doanh thu giảm nhưng đăng ký vẫn tăng có thể là dấu hiệu chưa thu tiền đúng quy trình.\n\nTrước khi đọc số, phải biết số đó sinh ra lúc nào. Doanh thu được ghi nhận tại thời điểm chi nhánh xác nhận đăng ký, không phải lúc tiền về tài khoản ngân hàng, và muốn xác nhận được một đăng ký thì tài khoản ngân hàng phải khai xong. Vì hai bên tính theo hai mốc khác nhau nên doanh thu trên báo cáo lệch với số tiền thực nhận là chuyện bình thường; chỉ khi chênh lệch kéo dài qua nhiều kỳ mới đáng ngồi soát.\n\n#### Khi nào dùng bài này\n\nDùng khi họp tuần/tháng, đánh giá chi nhánh hoặc kiểm xem tiền có khớp với vận hành không.\n\n#### Quy trình thao tác\n\n- Mở Doanh thu.\n- Chọn khoảng thời gian cần xem.\n- Lọc theo chi nhánh nếu màn hình hỗ trợ.\n- So sánh doanh thu với hoá đơn và điểm danh.\n- Ghi lại chi nhánh hoặc kỳ có số bất thường để kiểm sâu.\n\n#### Lỗi cần tránh\n\nĐừng kết luận \"chi nhánh tốt\" chỉ vì doanh thu cao. Cần xem tiền đó có đi kèm lớp học, học viên và chất lượng vận hành thật không.",
            "en": "## Two kinds of invoices, do not confuse them\n\n### Two kinds of invoices, do not confuse them\n\n- **Tuition invoice** — a parent pays you. Generated when a branch confirms a registration.\n- **Subscription invoice** — you pay MoovPark. Generated when you purchase or renew a plan.\n\nBoth live in the invoices area, but the money flows in opposite directions. Adding them together produces a wrong report.\n\n#### Need a VAT invoice for a subscription purchase\n\nSubmit the request right in the admin page, under purchase history. No need to call or email — a request submitted in the system leaves a trail, and MoovPark's accounting team processes it accordingly.\n\n#### Granting access to your accountant\n\nGrant the **Accounting** role to the person in charge instead of handing over the center-owner account. That role can see invoices without touching staff or branches.\n\n### Reading chainwide revenue\n\nIt is recorded at the moment of **registration confirmation**, not when the parent transfers money and not when the student finishes the course. If this month's figure looks unusually low, the first thing to do is ask branches whether any registration collected payment but was forgotten unconfirmed.\n\n#### Which dimensions to read it by\n\n- **By branch** — which locations are carrying the revenue, which only cost money. This is the dimension that matters most to a chain owner.\n- **By program** — which product is selling, to decide whether to expand or discontinue it.\n- **By period** — compared to the previous period, read together with the attendance rate for the real picture.\n\n#### The report figure differs from the bank account balance\n\nNormal, because the report counts by confirmation while the bank counts by money actually received. A gap that *persists* is the real signal of a false confirmation or an unrecorded receipt — that is when you audit branch by branch.",
            "zh": "## 两种发票，别弄混了\n\n### 两种发票，别弄混了\n\n- **学费发票**——家长付钱给你。在分校确认报名时生成。\n- **套餐发票**——你付钱给 MoovPark。在购买或续订套餐时生成。\n\n两者都出现在发票区域，但资金流向相反。把它们加在一起统计，报表就会算错。\n\n#### 需要套餐购买的增值税发票\n\n直接在管理页面的购买历史部分提交申请。不需要打电话或发邮件——在系统内提交的申请有记录可查，MoovPark 财务团队会按此处理。\n\n#### 给会计人员开权限\n\n给负责人授予**财务**角色，而不是把总部账号直接交给他。这个角色能查看发票，但碰不到人事和分校数据。\n\n#### 快速检查\n\n- 打开 打开\"发票\"页面。\n- 将「两种发票，别弄混了」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/invoices`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 解读全链收入\n\n在**报名确认**那一刻记账，不是家长转账的时候，也不是学员结课的时候。如果本月数字异常偏低，第一件要做的事，是问问分校有没有收了钱却忘记确认的报名。\n\n#### 该从哪几个维度看\n\n- **按分校**——哪个地点在贡献收入，哪个只是在花钱。这是连锁负责人最该关注的维度。\n- **按项目**——哪种产品卖得好，用来决定扩大还是停止。\n- **按周期**——与上一周期比较，配合出勤率一起读，才是真实全貌。\n\n#### 报表数字和银行账户数字对不上\n\n这属于正常现象，因为报表按\"确认\"计算，银行则按\"钱到账\"计算。差异*持续存在*才是虚假确认或收款未入账的信号——这时才要逐分校核查。\n\n#### 快速检查\n\n- 打开 打开\"收入\"页面。\n- 将「解读全链收入」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/revenue`；请在该页面检查痕迹，不要用外部文件替代。",
            "th": "## ใบแจ้งหนี้สองประเภท อย่าอ่านผิด\n\n### ใบแจ้งหนี้สองประเภท อย่าอ่านผิด\n\n- **ใบแจ้งหนี้ค่าเล่าเรียน** — ผู้ปกครองจ่ายเงินให้คุณ เกิดขึ้นเมื่อสาขายืนยันการลงทะเบียน\n- **ใบแจ้งหนี้แพ็กเกจสมาชิก** — คุณจ่ายเงินให้ MoovPark เกิดขึ้นเมื่อซื้อหรือต่ออายุแพ็กเกจ\n\nทั้งสองอย่างอยู่ในส่วนใบแจ้งหนี้เดียวกัน แต่เงินไหลไปคนละทิศทาง หากรวมกันจะได้รายงานที่ผิด\n\n#### ต้องการใบกำกับภาษีมูลค่าเพิ่มสำหรับแพ็กเกจ\n\nส่งคำขอได้เลยในหน้าจัดการ ที่ส่วนประวัติการซื้อแพ็กเกจ ไม่ต้องโทรหรือส่งอีเมล — คำขอที่ส่งในระบบมีร่องรอยตรวจสอบได้ และฝ่ายบัญชีของ MoovPark จะดำเนินการตามนั้น\n\n#### มอบสิทธิ์ให้ฝ่ายบัญชี\n\nมอบบทบาท **บัญชี** ให้ผู้รับผิดชอบ แทนการยกบัญชีเจ้าของศูนย์กลางให้ บทบาทนั้นดูใบแจ้งหนี้ได้โดยไม่แตะต้องบุคลากรและสาขา\n\n### การอ่านรายได้ทั้งเครือข่าย\n\nบันทึกในขณะที่ **ยืนยันการลงทะเบียน** ไม่ใช่ตอนที่ผู้ปกครองโอนเงิน และไม่ใช่ตอนที่นักเรียนเรียนจบ หากตัวเลขเดือนนี้ต่ำผิดปกติ สิ่งแรกที่ควรทำคือถามสาขาว่ามีการลงทะเบียนที่เก็บเงินแล้วแต่ลืมยืนยันหรือไม่\n\n#### ควรอ่านตามมิติไหน\n\n- **ตามสาขา** — ที่ไหนกำลังแบกรับรายได้ ที่ไหนแค่เสียค่าใช้จ่าย นี่คือมิติที่สำคัญที่สุดสำหรับเจ้าของเครือข่าย\n- **ตามโปรแกรม** — สินค้าไหนขายได้ เพื่อตัดสินใจว่าจะขยายหรือหยุด\n- **ตามช่วงเวลา** — เทียบกับช่วงก่อนหน้า อ่านคู่กับอัตราการเข้าเรียนจึงจะเห็นภาพจริง\n\n#### ตัวเลขในรายงานไม่ตรงกับยอดในบัญชีธนาคาร\n\nเป็นเรื่องปกติ เพราะรายงานคำนวณตามการยืนยัน ส่วนธนาคารคำนวณตามเงินที่เข้าจริง ส่วนต่างที่ *เกิดขึ้นต่อเนื่อง* ต่างหากที่เป็นสัญญาณของการยืนยันเท็จหรือการรับเงินที่ยังไม่บันทึก — ตอนนั้นค่อยตรวจสอบทีละสาขา",
            "id": "## Dua jenis faktur, jangan salah baca\n\n### Dua jenis faktur, jangan salah baca\n\n- **Faktur biaya kursus** — orang tua membayar Anda. Dibuat saat cabang mengonfirmasi pendaftaran.\n- **Faktur langganan** — Anda membayar MoovPark. Dibuat saat membeli atau memperpanjang paket.\n\nKeduanya berada di area faktur yang sama, tetapi arah aliran uangnya berlawanan. Menjumlahkan keduanya akan menghasilkan laporan yang salah.\n\n#### Butuh faktur PPN untuk pembelian paket\n\nKirim permintaan langsung di halaman admin, di bagian riwayat pembelian. Tidak perlu menelepon atau mengirim email — permintaan yang dikirim lewat sistem meninggalkan jejak, dan tim akuntansi MoovPark memprosesnya berdasarkan itu.\n\n#### Memberi akses ke akuntan Anda\n\nBerikan peran **Akuntansi** ke penanggung jawab, alih-alih menyerahkan akun pemilik pusat. Peran itu bisa melihat faktur tanpa menyentuh staf dan cabang.\n\n### Membaca pendapatan se-rantai\n\nDicatat pada saat **konfirmasi pendaftaran**, bukan saat orang tua mentransfer uang dan bukan saat siswa selesai kursus. Jika angka bulan ini terlihat rendah secara tidak wajar, hal pertama yang dilakukan adalah menanyakan cabang apakah ada pendaftaran yang sudah menerima pembayaran tapi lupa dikonfirmasi.\n\n#### Dibaca dari dimensi mana\n\n- **Per cabang** — lokasi mana yang menopang pendapatan, mana yang hanya menghabiskan biaya. Ini dimensi paling penting bagi pemilik rantai.\n- **Per program** — produk mana yang laku, untuk memutuskan memperluas atau menghentikan.\n- **Per periode** — dibandingkan dengan periode sebelumnya, dibaca bersama tingkat kehadiran untuk gambaran yang sebenarnya.\n\n#### Angka di laporan berbeda dari saldo rekening bank\n\nWajar, karena laporan menghitung berdasarkan konfirmasi sementara bank menghitung berdasarkan uang yang benar-benar diterima. Selisih yang *terus berlangsung* adalah tanda sebenarnya adanya konfirmasi palsu atau penerimaan yang belum tercatat — saat itulah waktunya memeriksa per cabang.",
            "ms": "## Dua jenis invois, jangan keliru\n\n### Dua jenis invois, jangan keliru\n\n- **Invois yuran** — ibu bapa membayar anda. Dijana apabila cawangan mengesahkan pendaftaran.\n- **Invois langganan** — anda membayar MoovPark. Dijana apabila membeli atau memperbaharui pakej.\n\nKedua-duanya berada dalam kawasan invois yang sama, tetapi wang mengalir ke arah bertentangan. Menjumlahkan kedua-duanya akan menghasilkan laporan yang salah.\n\n#### Memerlukan invois VAT untuk pembelian pakej\n\nHantar permintaan terus dalam halaman pentadbiran, di bahagian sejarah pembelian. Tidak perlu menelefon atau menghantar e-mel — permintaan yang dihantar dalam sistem meninggalkan jejak, dan pasukan perakaunan MoovPark memprosesnya berdasarkan itu.\n\n#### Memberikan akses kepada akauntan anda\n\nBerikan peranan **Perakaunan** kepada orang yang bertanggungjawab, dan bukannya menyerahkan akaun pemilik pusat. Peranan itu boleh melihat invois tanpa menyentuh kakitangan dan cawangan.\n\n### Membaca hasil seluruh rantaian\n\nDirekod pada saat **pengesahan pendaftaran**, bukan semasa ibu bapa memindahkan wang dan bukan semasa pelajar tamat kursus. Jika angka bulan ini kelihatan rendah secara luar biasa, perkara pertama yang perlu dibuat ialah bertanya kepada cawangan sama ada terdapat pendaftaran yang sudah menerima bayaran tetapi terlupa disahkan.\n\n#### Dimensi apa yang perlu dibaca\n\n- **Mengikut cawangan** — lokasi mana yang menanggung hasil, mana yang hanya membazir kos. Ini dimensi paling penting bagi pemilik rantaian.\n- **Mengikut program** — produk mana yang laku, untuk memutuskan sama ada mengembangkan atau menghentikan.\n- **Mengikut tempoh** — berbanding tempoh sebelumnya, dibaca bersama kadar kehadiran untuk mendapat gambaran sebenar.\n\n#### Angka pada laporan berbeza dengan baki dalam akaun bank\n\nIa normal, kerana laporan dikira berdasarkan pengesahan manakala bank dikira berdasarkan wang yang benar-benar diterima. Jurang yang *berterusan* barulah tanda sebenar pengesahan palsu atau penerimaan yang belum direkod — pada masa itulah perlu disemak mengikut setiap cawangan.",
            "fr": "## Deux types de factures, ne les lisez pas mal\n\n### Deux types de factures, ne les interprète pas mal\n\nEn MoovPark, il existe deux groupes de factures qui sont faciles à confondre. Le premier groupe concerne les factures pour travailler avec les parents/étudiants, par exemple, les frais de scolarité, l’inscription ou MoovPass. Le second groupe est la facture pour le package de la plateforme, c’est-à-dire que le centre paie pour utiliser le logiciel. \n\nL’écran de facturation est utilisé pour les dépenses d’exploitation quotidiennes. L’écran du forfait sert à consulter le colis, l’historique des achats ou la mise à niveau du colis. Lors du chèque, demandez-vous d’abord : est-ce l’argent versé par les parents au centre, ou l’argent versé par le centre à MoovPark ? \n\n#### Quand utiliser cet article\n\nUtilisé lorsqu’un comptable ou un manager doit compter de l’argent, exporter VAT, expliquer des transactions ou comparer le chiffre d’affaires avec un package. \n\n#### Processus d’opération\n\n- Ouvrir la facture pour vérifier les frais de scolarité, s’inscrire ou MoovPass. \n- Ouvrir le paquet pour vérifier le paquet de la plateforme. \n- Concilier les payeurs, montants, heures et statuts. \n- Prends des notes si tu as besoin que quelqu’un d’autre s’en occupe davantage. \n\n#### Erreurs à éviter\n\nNe prenez pas la facture du colis pour expliquer les frais de scolarité, et ne prenez pas la facture pour rapprocher le paiement central avec la plateforme. \n\n### Lire le chiffre d’affaires de la chaîne complète\n\nLe chiffre d’affaires indique d’où vient l’argent, à quel moment et de quelle agence. Avec un compte maître central, cet écran sert à voir la santé financière de toute la chaîne, pas seulement d’une couche ou d’une seule transaction. \n\nLorsque vous lisez les revenus, ne vous contentez pas de considérer les chiffres grands ou petits. Comparez les factures, les inscriptions et la fréquentation. Une augmentation des revenus mais l’absence de cours peut indiquer que le planning des cours ne fonctionne pas bien. Une baisse des revenus mais une augmentation continue des inscriptions peut indiquer que l’argent n’a pas été correctement collecté. \n\nAvant de lire le chiffre, vous devez savoir quand ce chiffre est né. Les revenus sont enregistrés au moment où la succursale confirme l’enregistrement, et non lorsque l’argent va sur le compte bancaire, et si vous souhaitez confirmer un enregistrement, le compte bancaire doit remplir la déclaration. Comme les deux parties calculent selon deux jalons différents, il est normal que les revenus sur le rapport dévergent du montant réel reçu ; ce n’est que lorsque la différence dure de nombreuses périodes que cela vaut la peine de vérifier. \n\n#### Quand utiliser cet article\n\nÀ utiliser pour des réunions hebdomadaires/mensuelles, des revues d’agence ou pour vérifier si l’argent correspond aux opérations. \n\n#### Processus d’opération\n\n- Revenus ouverts. \n- Sélectionnez la période à regarder. \n- Filtrer par branche si l’écran le supporte. \n- Comparer les revenus avec les factures et la fréquentation. \n- Enregistrer les branches ou périodes avec des chiffres inhabituels pour une inspection approfondie. \n\n#### Erreurs à éviter\n\nNe concluez pas que c’est une « bonne branche » simplement à cause de revenus élevés. Il est nécessaire de voir si cet argent vient avec les cours, les étudiants et une réelle qualité de fonctionnement.",
            "es": "## Dos tipos de facturas, no las leas mal\n\n### Dos tipos de facturas, no las malinterpretes\n\nEn MoovPark hay dos grupos de facturas que son fáciles de confundir. El primer grupo son las facturas para trabajar con padres/estudiantes, por ejemplo, tasas de matrícula, inscripción o MoovPass. El segundo grupo es la factura del paquete de plataforma, es decir, el centro paga por usar el software. \n\nLa pantalla de factura se utiliza para los gastos operativos diarios. La pantalla de Paquete se utiliza para ver el paquete, el historial de compras del paquete o la mejora del paquete. Al comprobarlo, pregunta primero: ¿es este el dinero que pagan los padres al centro, o el dinero que el centro paga a MoovPark? \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando un contable o gestor necesita contar dinero, exportar VAT, explicar transacciones o comparar ingresos con un paquete. \n\n#### Proceso de Operación\n\n- Abrir la factura para consultar las tasas de matrícula, registrarse o MoovPass. \n- Abrir Paquete para comprobar el paquete de la plataforma. \n- Conciliar pagadores, importes, horarios y estados. \n- Toma notas si necesitas que alguien más lo maneje. \n\n#### Errores que evitar\n\nNo aceptes la factura del paquete para explicar la tasa de matrícula, ni la factura para conciliar el pago central con la plataforma. \n\n### Leer ingresos completos de la cadena\n\nIngresos muestra de dónde proviene el dinero, a qué hora y desde qué sucursal. Con una cuenta maestra central, esta pantalla se utiliza para ver la salud financiera de toda la cadena, no solo una capa o una transacción. \n\nAl leer ingresos, no te limites a cifras grandes o pequeñas. Compara facturas, inscripciones y asistencia. El aumento de ingresos pero la ausencia de clases puede ser señal de que el horario de clases no funciona bien. Que los ingresos disminuyan pero la matrícula siga aumentando puede ser señal de que el dinero no se ha recaudado correctamente. \n\nAntes de leer el número, debes saber cuándo nació el número. Los ingresos se registran en el momento en que la sucursal confirma el registro, no cuando el dinero va a la cuenta bancaria, y si quieres confirmar un registro, la cuenta bancaria debe completar la declaración. Como ambas partes calculan según dos hitos diferentes, es normal que los ingresos en el informe se desvíen del importe real recibido; solo cuando la diferencia dura muchos periodos merece la pena comprobarlo. \n\n#### Cuándo usar este artículo\n\nUtilízalo para reuniones semanales/mensuales, revisiones de sucursales o para comprobar si el dinero se ajusta a las operaciones. \n\n#### Proceso de Operación\n\n- Ingresos abiertos. \n- Selecciona el periodo de tiempo a ver. \n- Filtrar por rama si la pantalla lo permite. \n- Comparar ingresos con facturas y asistencia. \n- Registrar ramas o periodos con números inusuales para una inspección en profundidad. \n\n#### Errores que evitar\n\nNo concluyas que es una \"buena sucursal\" solo por tener altos ingresos. Es necesario ver si ese dinero viene con clases, estudiantes y una verdadera calidad de funcionamiento."
          },
          "practicePath": "/admin/invoices",
          "practiceLabel": {
            "vi": "Mở màn Hoá đơn",
            "en": "Open Invoices screen",
            "zh": "打开\"发票\"页面",
            "th": "เปิดหน้าจอใบแจ้งหนี้",
            "id": "Buka layar Faktur",
            "ms": "Buka skrin Invois",
            "fr": "Ouverture de la facture",
            "es": "Apertura de la factura"
          },
          "durationSec": 480,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Hai loại hoá đơn, đừng đọc nhầm",
                "en": "Two kinds of invoices, do not confuse them",
                "zh": "两种发票，别弄混了",
                "th": "ใบแจ้งหนี้สองประเภท อย่าอ่านผิด",
                "id": "Dua jenis faktur, jangan salah baca",
                "ms": "Dua jenis invois, jangan keliru"
              },
              "practicePath": "/admin/invoices",
              "practiceLabel": {
                "vi": "Mở màn Hoá đơn",
                "en": "Open Invoices screen",
                "zh": "打开\"发票\"页面",
                "th": "เปิดหน้าจอใบแจ้งหนี้",
                "id": "Buka layar Faktur",
                "ms": "Buka skrin Invois"
              }
            },
            {
              "title": {
                "vi": "Đọc doanh thu toàn chuỗi",
                "en": "Reading chainwide revenue",
                "zh": "解读全链收入",
                "th": "การอ่านรายได้ทั้งเครือข่าย",
                "id": "Membaca pendapatan se-rantai",
                "ms": "Membaca hasil seluruh rantaian"
              },
              "practicePath": "/admin/revenue",
              "practiceLabel": {
                "vi": "Mở màn Doanh thu",
                "en": "Open Revenue screen",
                "zh": "打开\"收入\"页面",
                "th": "เปิดหน้าจอรายได้",
                "id": "Buka layar Pendapatan",
                "ms": "Buka skrin Hasil"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        },
        {
          "slug": "payroll-and-plan",
          "title": {
            "vi": "Chi nhánh chuẩn bị dữ liệu lương, trung tâm duyệt và chi",
            "en": "Branches prepare payroll data; the center approves and disburses",
            "zh": "分校准备薪资数据，总部审批发放",
            "th": "สาขาเตรียมข้อมูลเงินเดือน ศูนย์กลางอนุมัติและเบิกจ่าย",
            "id": "Cabang menyiapkan data penggajian, pusat menyetujui dan mencairkan",
            "ms": "Cawangan menyediakan data gaji, pusat meluluskan dan membayar",
            "fr": "Préparation des données de paie des agences, centre d’approbation, et",
            "es": "Preparación de datos de nómina de sucursal, centro de aprobación, y"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Chi nhánh chuẩn bị dữ liệu lương, trung tâm duyệt và chi\n\n### Bảng lương\nBảng lương quản lý lương cơ bản, kỳ lương tháng, khoản cộng/trừ, đề xuất từ chi nhánh, trạng thái duyệt/chi và phiếu lương PDF. Kỳ lương phải được tạo trước thì đề xuất chi nhánh mới duyệt được. Người duyệt và đánh dấu đã chi là chủ đơn vị gốc, không uỷ quyền xuống chi nhánh.\n\n### Gói cước, hạn mức và add-on\nMàn Gói cước cho biết gói hiện tại, hạn mức và tính năng đã mở. Hyper License do MoovPark cấp theo hợp đồng, không tự mua trong phần mềm. CENTER Professional có thể mua Website add-on để mở website công khai; Website add-on không mở MoovPass. MoovPass là tính năng riêng của gói, kiểm ở trang MoovPass hoặc PlanLimit. Moov AI có entitlement và credit riêng.\n\n### Quy trình thao tác\n- Mở Bảng lương, kiểm kỳ lương và trạng thái nháp/khoá/đã duyệt/đã chi.\n- Kiểm lương cơ bản, phụ cấp, hoa hồng, thưởng, khoản trừ và thực nhận.\n- Kiểm đề xuất chi nhánh trước khi duyệt; xuất PDF khi cần.\n- Mở Gói cước để kiểm hạn mức; chạm trần học viên thì mua thêm khối 500.\n- Cần Website thì mua Website add-on nếu tài khoản đủ điều kiện; MoovPass kiểm riêng theo gói.\n\n### Lỗi cần tránh\n- Không duyệt kỳ lương khi điểm danh, phụ cấp hoặc đề xuất còn nghi ngờ.\n- Không nói Website add-on mở MoovPass.\n- Không bảo khách tự tìm nút mua Hyper License trong phần mềm.",
            "en": "## Branch payroll preparation, root approval, and payout\n\n### Payroll\nPayroll manages base salary, monthly periods, additions/deductions, branch proposals, approval/payment status, and PDF payslips. A pay period must exist before a branch proposal can be approved. The root owner approves and marks payment; this is not delegated to the branch.\n\n### Plans, limits, and add-ons\nThe Plan screen shows the current plan, limits, and enabled features. Hyper License is provisioned by MoovPark under contract and cannot be bought in the app. Standard CENTER can buy the Website add-on for the public website; the Website add-on does not enable MoovPass. MoovPass is a separate plan feature, checked on the MoovPass page or PlanLimit. Moov AI has its own entitlement and credits.\n\n### Procedure\n- Open Payroll and check the period and draft/locked/approved/paid status.\n- Check base salary, allowances, commission, bonus, deductions, and net pay.\n- Review branch proposals before approval; export PDF when needed.\n- Open Plan to check limits; buy another 500-student block when capped.\n- Buy the Website add-on only for the website; check MoovPass separately by plan.\n\n### Avoid\n- Do not approve payroll while attendance, allowances, or proposals are uncertain.\n- Do not say the Website add-on enables MoovPass.\n- Do not tell customers to find a Hyper License purchase button in the app.",
            "zh": "## 分支机构准备工资、总部审批与支付\n\n### 工资\n工资管理基本工资、月度工资周期、加减项、分支机构提案、审批/支付状态和 PDF 工资单。必须先创建工资周期，才能审批分支机构提案。审批和标记已支付由根级业主完成，不授权给分支机构。\n\n### 套餐、限额与附加项\n套餐页面显示当前套餐、限额和已开通功能。Hyper License 由 MoovPark 按合同开通，不能在软件内购买。普通 CENTER 可购买 Website 附加项以开通公开网站；Website 附加项不会开通 MoovPass。MoovPass 是独立的套餐功能，在 MoovPass 页面或 PlanLimit 检查。Moov AI 有独立权益和额度。\n\n### 操作步骤\n- 打开工资，检查周期和草稿/锁定/已审批/已支付状态。\n- 检查基本工资、津贴、佣金、奖金、扣款和实发。\n- 审批前检查分支机构提案；需要时导出 PDF。\n- 打开套餐检查限额；学员达到上限时购买 500 人区块。\n- Website 附加项只用于网站；MoovPass 按套餐单独检查。\n\n### 常见错误\n- 考勤、津贴或提案未确认时不要审批工资。\n- 不要说 Website 附加项会开通 MoovPass。\n- 不要让客户在软件里自己找购买 Hyper License 的按钮。",
            "th": "## สาขาเตรียมเงินเดือน ส่วนกลางอนุมัติ และจ่าย\n\n### เงินเดือน\nเงินเดือนจัดการเงินเดือนพื้นฐาน รอบเดือน รายการบวก/หัก ข้อเสนอจากสาขา สถานะอนุมัติ/จ่าย และสลิป PDF ต้องสร้างรอบเงินเดือนก่อนจึงอนุมัติข้อเสนอสาขาได้ เจ้าของ root เป็นผู้อนุมัติและทำเครื่องหมายจ่าย ไม่มอบหมายให้สาขา\n\n### แพ็กเกจ วงเงิน และส่วนเสริม\nหน้าแพ็กเกจแสดงแพ็กเกจปัจจุบัน วงเงิน และฟีเจอร์ที่เปิด Hyper License ออกโดย MoovPark ตามสัญญา ไม่สามารถซื้อในแอปได้ CENTER ปกติซื้อส่วนเสริม Website เพื่อเปิดเว็บไซต์สาธารณะได้ ส่วนเสริม Website ไม่ได้เปิด MoovPass MoovPass เป็นฟีเจอร์แพ็กเกจแยก ตรวจที่หน้า MoovPass หรือ PlanLimit Moov AI มีสิทธิ์และเครดิตแยก\n\n### ขั้นตอนการใช้งาน\n- เปิดเงินเดือน ตรวจรอบและสถานะร่าง/ล็อก/อนุมัติ/จ่ายแล้ว\n- ตรวจเงินเดือนพื้นฐาน เบี้ยเลี้ยง คอมมิชชัน โบนัส รายการหัก และยอดสุทธิ\n- ตรวจข้อเสนอสาขาก่อนอนุมัติ ส่งออก PDF เมื่อจำเป็น\n- เปิดแพ็กเกจเพื่อตรวจวงเงิน ซื้อบล็อก 500 คนเมื่อเต็ม\n- ซื้อส่วนเสริม Website สำหรับเว็บไซต์เท่านั้น ตรวจ MoovPass แยกตามแพ็กเกจ\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าอนุมัติเงินเดือนเมื่อการเข้าเรียน เบี้ยเลี้ยง หรือข้อเสนอยังไม่ชัด\n- อย่าบอกว่าส่วนเสริม Website เปิด MoovPass\n- อย่าให้ลูกค้าหาปุ่มซื้อ Hyper License ในแอปเอง",
            "id": "## Cabang menyiapkan gaji, root menyetujui, dan membayar\n\n### Gaji\nGaji mengelola gaji pokok, periode bulanan, tambahan/potongan, usulan cabang, status persetujuan/pembayaran, dan slip PDF. Periode gaji harus dibuat sebelum usulan cabang dapat disetujui. Pemilik root menyetujui dan menandai pembayaran; tidak didelegasikan ke cabang.\n\n### Paket, batas, dan add-on\nLayar Paket menampilkan paket, batas, dan fitur aktif. Hyper License disediakan MoovPark lewat kontrak dan tidak dapat dibeli di aplikasi. CENTER standar dapat membeli add-on Website untuk situs publik; add-on Website tidak mengaktifkan MoovPass. MoovPass adalah fitur paket terpisah, dicek di halaman MoovPass atau PlanLimit. Moov AI punya entitlement dan kredit sendiri.\n\n### Alur kerja\n- Buka Gaji dan periksa periode serta status draf/terkunci/disetujui/dibayar.\n- Periksa gaji pokok, tunjangan, komisi, bonus, potongan, dan gaji bersih.\n- Tinjau usulan cabang sebelum menyetujui; ekspor PDF bila perlu.\n- Buka Paket untuk memeriksa batas; beli blok 500 siswa saat penuh.\n- Beli add-on Website hanya untuk situs; cek MoovPass terpisah menurut paket.\n\n### Kesalahan umum\n- Jangan menyetujui gaji saat absensi, tunjangan, atau usulan masih ragu.\n- Jangan bilang add-on Website mengaktifkan MoovPass.\n- Jangan suruh pelanggan mencari tombol beli Hyper License di aplikasi.",
            "ms": "## Cawangan sedia gaji, root lulus dan bayar\n\n### Gaji\nGaji mengurus gaji asas, tempoh bulanan, tambahan/potongan, cadangan cawangan, status kelulusan/bayaran dan slip PDF. Tempoh gaji mesti diwujudkan sebelum cadangan cawangan boleh diluluskan. Pemilik root meluluskan dan menanda bayaran; tidak diwakilkan kepada cawangan.\n\n### Pakej, had dan add-on\nSkrin Pakej memaparkan pakej, had dan ciri aktif. Hyper License disediakan MoovPark melalui kontrak dan tidak boleh dibeli dalam aplikasi. CENTER biasa boleh membeli add-on Website untuk laman awam; add-on Website tidak membuka MoovPass. MoovPass ialah ciri pakej berasingan, disemak di halaman MoovPass atau PlanLimit. Moov AI mempunyai entitlement dan kredit sendiri.\n\n### Langkah kerja\n- Buka Gaji dan semak tempoh serta status draf/berkunci/diluluskan/dibayar.\n- Semak gaji asas, elaun, komisen, bonus, potongan dan gaji bersih.\n- Semak cadangan cawangan sebelum meluluskan; eksport PDF jika perlu.\n- Buka Pakej untuk menyemak had; beli blok 500 pelajar apabila penuh.\n- Beli add-on Website hanya untuk laman web; semak MoovPass berasingan mengikut pakej.\n\n### Kesilapan biasa\n- Jangan luluskan gaji semasa kehadiran, elaun atau cadangan masih ragu.\n- Jangan kata add-on Website membuka MoovPass.\n- Jangan suruh pelanggan mencari butang beli Hyper License dalam aplikasi.",
            "fr": "## Préparation de la paie par l’unité, validation et paiement par la racine\n\n### Paie\nLa paie gère le salaire de base, les périodes mensuelles, les ajouts/déductions, les propositions des unités, le statut de validation/paiement et les fiches PDF. La période doit exister avant de valider une proposition. Le propriétaire racine valide et marque le paiement ; ce n’est pas délégué à l’unité.\n\n### Forfaits, limites et modules\nL’écran Forfait affiche le forfait, les limites et les fonctions actives. Hyper License est fourni par MoovPark sous contrat et ne s’achète pas dans l’application. Un CENTER standard peut acheter le module Website pour le site public ; ce module n’ouvre pas MoovPass. MoovPass est une fonction de forfait distincte, à vérifier sur la page MoovPass ou PlanLimit. Moov AI a ses propres droits et crédits.\n\n### Procédure\n- Ouvrez la paie et vérifiez la période et le statut brouillon/verrouillé/validé/payé.\n- Vérifiez salaire de base, indemnités, commission, bonus, retenues et net.\n- Contrôlez les propositions des unités avant validation ; exportez le PDF si besoin.\n- Ouvrez Forfait pour vérifier les limites ; achetez un bloc de 500 élèves au plafond.\n- Le module Website ne sert qu’au site ; vérifiez MoovPass séparément selon le forfait.\n\n### Erreurs à éviter\n- Ne validez pas la paie si présence, indemnités ou propositions sont incertaines.\n- Ne dites pas que le module Website ouvre MoovPass.\n- Ne demandez pas au client de chercher un bouton Hyper License dans l’application.",
            "es": "## La sucursal prepara la nómina, la raíz aprueba y paga\n\n### Nómina\nLa nómina gestiona salario base, periodos mensuales, sumas/deducciones, propuestas de sucursal, estado de aprobación/pago y nóminas PDF. El periodo debe existir antes de aprobar una propuesta. El propietario raíz aprueba y marca el pago; no se delega a la sucursal.\n\n### Planes, límites y complementos\nLa pantalla Plan muestra el plan, límites y funciones activas. Hyper License lo aprovisiona MoovPark por contrato y no se compra en la app. Un CENTER estándar puede comprar el complemento Website para la web pública; ese complemento no abre MoovPass. MoovPass es una función de plan distinta, se comprueba en la página MoovPass o PlanLimit. Moov AI tiene su propio derecho y créditos.\n\n### Procedimiento\n- Abra Nómina y revise el periodo y estado borrador/bloqueado/aprobado/pagado.\n- Revise salario base, complementos, comisión, bonus, deducciones y neto.\n- Revise propuestas de sucursal antes de aprobar; exporte PDF si hace falta.\n- Abra Plan para revisar límites; compre un bloque de 500 alumnos al llegar al tope.\n- El complemento Website solo sirve para la web; compruebe MoovPass aparte según el plan.\n\n### Errores a evitar\n- No apruebe la nómina con asistencia, complementos o propuestas dudosas.\n- No diga que el complemento Website abre MoovPass.\n- No pida al cliente buscar un botón de Hyper License en la app."
          },
          "practicePath": "/admin/payroll",
          "practiceLabel": {
            "vi": "Mở màn Bảng lương",
            "en": "Open Payroll screen",
            "zh": "打开\"薪资\"页面",
            "th": "เปิดหน้าจอเงินเดือน",
            "id": "Buka layar Penggajian",
            "ms": "Buka skrin Gaji",
            "fr": "Ouverture de la paie",
            "es": "Nómina inicial"
          },
          "durationSec": 600,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Chi nhánh chuẩn bị dữ liệu lương, trung tâm duyệt và chi",
                "en": "Branches prepare payroll data; the center approves and disburses",
                "zh": "分校准备薪资数据，总部审批发放",
                "th": "สาขาเตรียมข้อมูลเงินเดือน ศูนย์กลางอนุมัติและเบิกจ่าย",
                "id": "Cabang menyiapkan data penggajian, pusat menyetujui dan mencairkan",
                "ms": "Cawangan menyediakan data gaji, pusat meluluskan dan membayar"
              },
              "practicePath": "/admin/payroll",
              "practiceLabel": {
                "vi": "Mở màn Bảng lương",
                "en": "Open Payroll screen",
                "zh": "打开\"薪资\"页面",
                "th": "เปิดหน้าจอเงินเดือน",
                "id": "Buka layar Penggajian",
                "ms": "Buka skrin Gaji"
              }
            },
            {
              "title": {
                "vi": "Hạn mức, nâng gói và giới thiệu đối tác",
                "en": "Limits, upgrades, and partner referrals",
                "zh": "限额、升级套餐与推荐合作伙伴",
                "th": "โควตา การอัปเกรดแพ็กเกจ และการแนะนำพันธมิตร",
                "id": "Batas, peningkatan, dan referensi mitra",
                "ms": "Had, penaiktarafan dan rujukan rakan kongsi"
              },
              "practicePath": "/admin/subscription",
              "practiceLabel": {
                "vi": "Mở màn Gói cước",
                "en": "Open Subscription screen",
                "zh": "打开\"订阅套餐\"页面",
                "th": "เปิดหน้าจอแพ็กเกจสมาชิก",
                "id": "Buka layar Langganan",
                "ms": "Buka skrin Langganan"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Doanh thu được ghi nhận vào thời điểm nào?",
              "en": "At what moment is revenue recorded?",
              "zh": "收入是在什么时候记账的？",
              "th": "รายได้ถูกบันทึกในช่วงเวลาใด?",
              "id": "Kapan pendapatan dicatat?",
              "ms": "Bila hasil direkodkan?",
              "fr": "Quand les revenus sont-ils enregistrés ?",
              "es": "¿Cuándo se registran los ingresos?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Khi phụ huynh chuyển khoản",
                  "en": "When the parent transfers money",
                  "zh": "家长转账的时候",
                  "th": "ตอนที่ผู้ปกครองโอนเงิน",
                  "id": "Saat orang tua mentransfer uang",
                  "ms": "Semasa ibu bapa memindahkan wang",
                  "fr": "Quand les parents transfèrent de l’argent",
                  "es": "Cuando los padres transfieren dinero"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Khi chi nhánh xác nhận đăng ký",
                  "en": "When the branch confirms the registration",
                  "zh": "分校确认报名的时候",
                  "th": "ตอนที่สาขายืนยันการลงทะเบียน",
                  "id": "Saat cabang mengonfirmasi pendaftaran",
                  "ms": "Semasa cawangan mengesahkan pendaftaran",
                  "fr": "Lorsque la succursale confirme l’enregistrement",
                  "es": "Cuando la sucursal confirma el registro"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Khi học viên học xong khoá",
                  "en": "When the student finishes the course",
                  "zh": "学员结课的时候",
                  "th": "ตอนที่นักเรียนเรียนจบคอร์ส",
                  "id": "Saat siswa selesai kursus",
                  "ms": "Semasa pelajar tamat kursus",
                  "fr": "Lorsque les étudiants terminent le cours",
                  "es": "Cuando los estudiantes terminan el curso"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Cuối mỗi tháng",
                  "en": "At the end of every month",
                  "zh": "每月月底",
                  "th": "สิ้นเดือนทุกเดือน",
                  "id": "Di akhir setiap bulan",
                  "ms": "Pada penghujung setiap bulan",
                  "fr": "Fin de chaque mois",
                  "es": "Fin de cada mes"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Doanh thu tháng thấp bất thường thì việc đầu tiên là tìm đăng ký đã thu tiền mà quên xác nhận.",
              "en": "When monthly revenue looks unusually low, the first thing to do is find a registration that collected payment but was forgotten unconfirmed.",
              "zh": "月收入异常偏低时，第一件要做的事，是找出收了钱却忘记确认的报名。",
              "th": "เมื่อรายได้ประจำเดือนต่ำผิดปกติ สิ่งแรกที่ควรทำคือหาการลงทะเบียนที่เก็บเงินแล้วแต่ลืมยืนยัน",
              "id": "Saat pendapatan bulanan terlihat rendah secara tidak wajar, hal pertama yang dilakukan adalah mencari pendaftaran yang sudah menerima pembayaran tapi lupa dikonfirmasi.",
              "ms": "Apabila hasil bulanan kelihatan rendah secara luar biasa, perkara pertama yang perlu dibuat ialah mencari pendaftaran yang sudah menerima bayaran tetapi terlupa disahkan.",
              "fr": "Le chiffre d’affaires mensuel est anormalement bas, la première chose à faire est de trouver un enregistrement qui a été collecté mais dont j’ai oublié de confirmer.",
              "es": "Los ingresos mensuales son anormalmente bajos, lo primero es encontrar un registro que ya haya sido cobrado pero olvidé confirmarlo."
            }
          },
          {
            "question": {
              "vi": "Để xác nhận được một đăng ký, cần có đủ những gì? (chọn tất cả đáp án đúng)",
              "en": "What is needed to confirm a registration? (select all correct answers)",
              "zh": "确认一笔报名需要具备哪些条件？（选择所有正确答案）",
              "th": "การยืนยันการลงทะเบียนต้องมีอะไรครบถ้วน? (เลือกคำตอบที่ถูกทั้งหมด)",
              "id": "Untuk mengonfirmasi sebuah pendaftaran, apa saja yang harus lengkap? (pilih semua jawaban benar)",
              "ms": "Untuk mengesahkan satu pendaftaran, apa yang perlu lengkap? (pilih semua jawapan betul)",
              "fr": "Qu’est-ce qui est nécessaire pour confirmer une inscription ? (sélectionner toutes les bonnes réponses)",
              "es": "¿Qué se requiere para confirmar un registro? (seleccionar todas las respuestas correctas)"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tài khoản ngân hàng đã khai",
                  "en": "A declared bank account",
                  "zh": "已申报的银行账户",
                  "th": "บัญชีธนาคารที่แจ้งไว้แล้ว",
                  "id": "Rekening bank yang sudah didaftarkan",
                  "ms": "Akaun bank yang telah didaftarkan",
                  "fr": "Compte bancaire déclaré",
                  "es": "Cuenta bancaria declarada"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Chứng từ thanh toán đính kèm",
                  "en": "Attached payment proof",
                  "zh": "附带的付款凭证",
                  "th": "หลักฐานการชำระเงินที่แนบมา",
                  "id": "Bukti pembayaran yang dilampirkan",
                  "ms": "Bukti bayaran yang dilampirkan",
                  "fr": "Documents de paiement joints",
                  "es": "Documentos de pago adjuntos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chữ ký điện tử của phụ huynh",
                  "en": "The parent's electronic signature",
                  "zh": "家长的电子签名",
                  "th": "ลายเซ็นอิเล็กทรอนิกส์ของผู้ปกครอง",
                  "id": "Tanda tangan elektronik orang tua",
                  "ms": "Tandatangan elektronik ibu bapa",
                  "fr": "Signature électronique du parent",
                  "es": "Firma electrónica de la matriz"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Phê duyệt của trung tâm gốc",
                  "en": "Approval from the root center",
                  "zh": "总部的审批",
                  "th": "การอนุมัติจากศูนย์กลาง",
                  "id": "Persetujuan dari kantor pusat",
                  "ms": "Kelulusan daripada pusat",
                  "fr": "Approbation du centre racinaire",
                  "es": "Aprobación del centro radicular"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Xác nhận vừa ghi nhận doanh thu vừa cấp lượt vào cổng — một thao tác hai hệ quả thật thì phải có bằng chứng đi kèm.",
              "en": "Confirming both records revenue and grants a gate credit — one action with two real consequences needs evidence attached.",
              "zh": "确认既记录收入又发放门禁次数——一个操作产生两个真实后果，必须附带证据。",
              "th": "การยืนยันทำให้เกิดผลจริงสองอย่างพร้อมกัน คือบันทึกรายได้และให้โควตาผ่านประตู การกระทำเดียวที่ก่อผลจริงสองอย่างจึงต้องมีหลักฐานแนบ",
              "id": "Konfirmasi sekaligus mencatat pendapatan dan memberikan kredit gerbang — satu tindakan dengan dua konsekuensi nyata butuh bukti terlampir.",
              "ms": "Pengesahan serentak merekod hasil dan memberikan kredit pintu — satu tindakan dengan dua kesan sebenar memerlukan bukti dilampirkan.",
              "fr": "La confirmation permet à la fois de reconnaître les revenus et d’accorder l’admission — une opération à deux conséquences qui doit être accompagnée de preuves.",
              "es": "La confirmación tanto reconoce ingresos como concede admisión — una operación de dos consecuencias que debe ir acompañada de pruebas."
            }
          },
          {
            "question": {
              "vi": "'Hoá đơn gói cước' là loại nào?",
              "en": "What kind of invoice is a 'subscription invoice'?",
              "zh": "'套餐发票'属于哪一种？",
              "th": "'ใบแจ้งหนี้แพ็กเกจสมาชิก' เป็นประเภทใด?",
              "id": "'Faktur langganan' termasuk jenis apa?",
              "ms": "'Invois langganan' adalah jenis apa?",
              "fr": "Qu’est-ce qu’une « facture de colis » ?",
              "es": "¿Qué es una 'factura de paquete'?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Phụ huynh trả tiền cho trung tâm",
                  "en": "A parent pays the center",
                  "zh": "家长付钱给中心",
                  "th": "ผู้ปกครองจ่ายเงินให้ศูนย์กลาง",
                  "id": "Orang tua membayar pusat",
                  "ms": "Ibu bapa membayar pusat",
                  "fr": "Les parents paient le centre",
                  "es": "Los padres pagan el centro"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Trung tâm trả tiền cho MoovPark",
                  "en": "The center pays MoovPark",
                  "zh": "中心付钱给 MoovPark",
                  "th": "ศูนย์กลางจ่ายเงินให้ MoovPark",
                  "id": "Pusat membayar MoovPark",
                  "ms": "Pusat membayar MoovPark",
                  "fr": "Centre de paiement pour MoovPark",
                  "es": "Centro de Pagos para MoovPark"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chi nhánh trả tiền cho trung tâm gốc",
                  "en": "A branch pays the root center",
                  "zh": "分校付钱给总部",
                  "th": "สาขาจ่ายเงินให้ศูนย์กลาง",
                  "id": "Cabang membayar kantor pusat",
                  "ms": "Cawangan membayar pusat",
                  "fr": "Les affiliés paient pour le centre de racine",
                  "es": "Los afiliados pagan por el centro raíz"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Hoá đơn VAT do cơ quan thuế phát hành",
                  "en": "A VAT invoice issued by the tax authority",
                  "zh": "税务机关开具的增值税发票",
                  "th": "ใบกำกับภาษีมูลค่าเพิ่มที่ออกโดยกรมสรรพากร",
                  "id": "Faktur PPN yang diterbitkan otoritas pajak",
                  "ms": "Invois VAT yang dikeluarkan pihak berkuasa cukai",
                  "fr": "VAT factures émises par les autorités fiscales",
                  "es": "VAT facturas emitidas por las autoridades fiscales"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Hai loại hoá đơn chảy ngược chiều nhau, cộng gộp là ra báo cáo sai.",
              "en": "The two invoice types flow in opposite directions; adding them together produces a wrong report.",
              "zh": "两种发票资金流向相反，合并统计就会算错。",
              "th": "ใบแจ้งหนี้สองประเภทไหลไปคนละทิศทาง หากรวมกันจะได้รายงานที่ผิด",
              "id": "Kedua jenis faktur mengalir berlawanan arah; menjumlahkannya menghasilkan laporan yang salah.",
              "ms": "Kedua-dua jenis invois mengalir ke arah bertentangan; menjumlahkannya menghasilkan laporan yang salah.",
              "fr": "Les deux types de factures circulent dans des directions opposées, ce qui aboutit à de fausses déclarations.",
              "es": "Los dos tipos de facturas fluyen en direcciones opuestas, lo que suma la producción de informes falsos."
            }
          },
          {
            "question": {
              "vi": "Cách nào không giúp nới hạn mức?",
              "en": "Which option does NOT help expand the limit?",
              "zh": "哪种做法无助于扩大限额？",
              "th": "วิธีใดที่ไม่ช่วยขยายโควตา?",
              "id": "Cara mana yang TIDAK membantu memperluas batas?",
              "ms": "Cara manakah yang TIDAK membantu mengembangkan had?",
              "fr": "Comment cela ne peut-il pas aider à relâcher la limite ?",
              "es": "¿Cómo es que no ayuda relajar el límite?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mua thêm suất học viên",
                  "en": "Buying more student slots",
                  "zh": "购买更多学员名额",
                  "th": "ซื้อโควตานักเรียนเพิ่ม",
                  "id": "Membeli lebih banyak slot siswa",
                  "ms": "Membeli lebih banyak slot pelajar",
                  "fr": "Achetez des places supplémentaires pour les étudiants",
                  "es": "Compra plazas adicionales para estudiantes"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mua thêm suất chi nhánh",
                  "en": "Buying more branch slots",
                  "zh": "购买更多分校名额",
                  "th": "ซื้อโควตาสาขาเพิ่ม",
                  "id": "Membeli lebih banyak slot cabang",
                  "ms": "Membeli lebih banyak slot cawangan",
                  "fr": "Achetez plus de créneaux de succursales",
                  "es": "Compra más ranuras en las sucursales"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Nâng gói cước",
                  "en": "Upgrading the plan",
                  "zh": "升级套餐",
                  "th": "อัปเกรดแพ็กเกจ",
                  "id": "Meningkatkan paket",
                  "ms": "Menaik taraf pakej",
                  "fr": "Améliorez le pack",
                  "es": "Mejora el paquete"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Tạo thêm một tài khoản trung tâm khác",
                  "en": "Creating another separate center account",
                  "zh": "再开一个独立的总部账号",
                  "th": "สร้างบัญชีศูนย์กลางแยกต่างหากอีกบัญชี",
                  "id": "Membuat akun pusat terpisah lainnya",
                  "ms": "Mencipta akaun pusat berasingan yang lain",
                  "fr": "Créez un autre compte central",
                  "es": "Crea otra cuenta central"
                },
                "correct": true
              }
            ],
            "explanation": {
              "vi": "Tách trung tâm chỉ làm dữ liệu vụn ra và không báo cáo tổng hợp được.",
              "en": "Splitting into another center only fragments the data and breaks consolidated reporting.",
              "zh": "拆成另一个总部只会让数据碎片化，也无法做汇总报表。",
              "th": "การแยกศูนย์กลางออกไปมีแต่จะทำให้ข้อมูลกระจัดกระจายและไม่สามารถทำรายงานสรุปรวมได้",
              "id": "Memisahkan menjadi pusat lain hanya memecah data dan menggagalkan pelaporan gabungan.",
              "ms": "Memisahkan kepada pusat lain hanya memecahkan data dan menggagalkan pelaporan gabungan.",
              "fr": "Séparer le centre ne fait que supprimer les données et ne rapporte pas l’agrégat.",
              "es": "Separar el centro solo elimina los datos y no reporta agregados."
            }
          },
          {
            "question": {
              "vi": "Chi nhánh gửi đề xuất thưởng tháng 8 nhưng trung tâm chưa tạo kỳ lương tháng 8. Khi chủ trung tâm bấm duyệt thì sao?",
              "en": "A branch submits an August bonus proposal, but root has not created the August payroll period yet. What happens when root clicks approve?",
              "zh": "分校提交了 8 月的奖金提案，但总部还没创建 8 月的薪资周期。总部点审批时会怎样？",
              "th": "สาขาส่งข้อเสนอโบนัสเดือนสิงหาคม แต่ root ยังไม่ได้สร้างงวดเงินเดือนเดือนสิงหาคม เมื่อ root กดอนุมัติจะเกิดอะไรขึ้น?",
              "id": "Cabang mengirim usulan bonus bulan Agustus, tapi root belum membuat periode penggajian Agustus. Apa yang terjadi saat root mengklik setuju?",
              "ms": "Cawangan menghantar cadangan bonus Ogos, tetapi root belum mencipta tempoh gaji Ogos. Apa yang berlaku apabila root menekan lulus?",
              "fr": "La succursale envoie une proposition de prime en août, mais le centre n’a pas encore créé de période de salaire de 8 mois. Que se passerait-il si le propriétaire du centre cliquait pour approuver ?",
              "es": "La sucursal envía una propuesta de bonificación en agosto, pero el centro no ha establecido un periodo salarial de 8 meses. ¿Y si el propietario del centro hace clic para aprobar?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Hệ thống tự tạo kỳ lương",
                  "en": "The system automatically creates the payroll period",
                  "zh": "系统自动创建薪资周期",
                  "th": "ระบบสร้างงวดเงินเดือนให้อัตโนมัติ",
                  "id": "Sistem otomatis membuat periode penggajian",
                  "ms": "Sistem secara automatik mencipta tempoh gaji",
                  "fr": "Système d’auto-création par période de salaire",
                  "es": "Sistema de autocreación por periodo salarial"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đề xuất tự chuyển sang tháng gần nhất",
                  "en": "The proposal automatically shifts to the nearest month",
                  "zh": "提案自动转到最近的月份",
                  "th": "ข้อเสนอย้ายไปเดือนที่ใกล้ที่สุดโดยอัตโนมัติ",
                  "id": "Usulan otomatis pindah ke bulan terdekat",
                  "ms": "Cadangan berpindah secara automatik ke bulan terdekat",
                  "fr": "Suggestions pour transférer manuellement vers le dernier mois",
                  "es": "Sugerencias para transferir manualmente al mes más reciente"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Hệ thống yêu cầu tạo kỳ lương trước",
                  "en": "The system requires the payroll period to be created first",
                  "zh": "系统要求先创建薪资周期",
                  "th": "ระบบขอให้สร้างงวดเงินเดือนก่อน",
                  "id": "Sistem meminta periode penggajian dibuat terlebih dahulu",
                  "ms": "Sistem memerlukan tempoh gaji dicipta dahulu",
                  "fr": "Le système exige la création anticipée d’une période salariale",
                  "es": "El sistema exige la creación anticipada de un periodo salarial"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Đề xuất bị xoá",
                  "en": "The proposal gets deleted",
                  "zh": "提案被删除",
                  "th": "ข้อเสนอถูกลบ",
                  "id": "Usulan dihapus",
                  "ms": "Cadangan dipadam",
                  "fr": "Suggestions supprimées",
                  "es": "Sugerencias eliminadas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chỉ kỳ đúng tháng ở trạng thái Nháp mới nhận được dòng đề xuất.",
              "en": "Only a period for the correct month in Draft status can accept the proposal line.",
              "zh": "只有对应月份且处于'草稿'状态的周期，才能接收该提案条目。",
              "th": "เฉพาะงวดของเดือนที่ถูกต้องในสถานะร่างเท่านั้นที่จะรับรายการข้อเสนอได้",
              "id": "Hanya periode untuk bulan yang tepat dalam status Draf yang bisa menerima baris usulan.",
              "ms": "Hanya tempoh bagi bulan yang betul dalam status Draf boleh menerima baris cadangan.",
              "fr": "Seul le bon mois dans l’État de Draft recevra une ligne de suggestion.",
              "es": "Solo el mes correcto en el estado del Draft recibirá una línea de sugerencias."
            }
          },
          {
            "question": {
              "vi": "Hạn mức tài khoản ngân hàng được tính trên phạm vi nào?",
              "en": "What scope is the bank account limit counted over?",
              "zh": "银行账户限额是按什么范围计算的？",
              "th": "โควตาบัญชีธนาคารคำนวณตามขอบเขตใด?",
              "id": "Batas rekening bank dihitung dalam cakupan apa?",
              "ms": "Had akaun bank dikira dalam skop apa?",
              "fr": "Dans quelle mesure la limite du compte bancaire est-elle calculée ?",
              "es": "¿Hasta qué punto se calcula el límite de la cuenta bancaria?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Từng chi nhánh có một hạn mức riêng",
                  "en": "Each branch has its own separate limit",
                  "zh": "每个分校有各自独立的限额",
                  "th": "แต่ละสาขามีโควตาแยกต่างหากของตัวเอง",
                  "id": "Setiap cabang punya batas terpisah sendiri",
                  "ms": "Setiap cawangan mempunyai had berasingan sendiri",
                  "fr": "Chaque branche a sa propre limite",
                  "es": "Cada rama tiene su propio límite"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Trung tâm và các chi nhánh trực thuộc dùng chung hạn mức của gói",
                  "en": "Root and its branches share the tenant's single limit",
                  "zh": "总部与其分校共用同一个租户限额",
                  "th": "root และสาขาที่อยู่ในสังกัดใช้โควตาของ tenant ร่วมกัน",
                  "id": "Root dan cabang-cabangnya berbagi satu batas tenant yang sama",
                  "ms": "Root dan cawangan-cawangannya berkongsi satu had tenant yang sama",
                  "fr": "Le centre et ses antennes affiliées partagent le quota de forfaits",
                  "es": "El centro y sus sucursales afiliadas comparten la cuota de paquetes"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chỉ đếm tài khoản inactive",
                  "en": "It only counts inactive accounts",
                  "zh": "只统计未启用的账户",
                  "th": "นับเฉพาะบัญชีที่ไม่ใช้งาน",
                  "id": "Hanya menghitung rekening yang tidak aktif",
                  "ms": "Hanya mengira akaun yang tidak aktif",
                  "fr": "Ne compte que les comptes inactifs",
                  "es": "Solo cuenta cuentas inactivas"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Chỉ đếm tài khoản chi nhánh",
                  "en": "It only counts branch accounts",
                  "zh": "只统计分校的账户",
                  "th": "นับเฉพาะบัญชีของสาขา",
                  "id": "Hanya menghitung rekening cabang",
                  "ms": "Hanya mengira akaun cawangan",
                  "fr": "Comptes de succursales uniquement comptage",
                  "es": "Cuentas de sucursal solo contadas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Uỷ quyền cho nhiều chi nhánh không tạo đường vòng để vượt hạn mức gói.",
              "en": "Delegating to more branches does not create a workaround to exceed the plan's quota.",
              "zh": "授权给更多分校并不能作为超出套餐限额的旁路。",
              "th": "การมอบสิทธิ์ให้หลายสาขาไม่ได้เป็นทางลัดให้เกินโควตาของแพ็กเกจ",
              "id": "Mendelegasikan ke lebih banyak cabang bukan jalan pintas untuk melampaui kuota paket.",
              "ms": "Mewakilkan kepada lebih banyak cawangan bukan jalan pintas untuk melebihi kuota pakej.",
              "fr": "Autoriser plusieurs branches à ne pas créer de détours dépassant la limite prévue.",
              "es": "Autoriza a varias ramas a no crear desvíos que superen el límite del plan."
            }
          }
        ]
      }
    },
    {
      "slug": "root-revenue-settlements-permissions",
      "title": {
        "vi": "Doanh thu, đối soát và quyền xác nhận tiền",
        "en": "Revenue, settlements, and payment permissions",
        "zh": "营收、内部结算与收款权限",
        "th": "รายได้ การกระทบยอด และสิทธิ์ยืนยันเงิน",
        "id": "Pendapatan, penyelesaian, dan izin pembayaran",
        "ms": "Hasil, penyelesaian dan kebenaran pembayaran",
        "fr": "Revenus, règlements et droits de validation",
        "es": "Ingresos, liquidaciones y permisos de pago"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "root-revenue-settlements-permissions",
          "title": {
            "vi": "Đọc doanh thu gộp, đối soát nội bộ và cấu hình người xác nhận",
            "en": "Read consolidated revenue, internal settlements, and configure payment confirmers",
            "zh": "读取合并营收、内部结算并配置收款确认人",
            "th": "อ่านรายได้รวม การกระทบยอดภายใน และตั้งค่าผู้ยืนยันการรับเงิน",
            "id": "Membaca pendapatan konsolidasi, penyelesaian internal, dan mengatur konfirmasi pembayaran",
            "ms": "Membaca hasil konsolidasi, penyelesaian dalaman dan menetapkan pengesah pembayaran",
            "fr": "Lire les revenus consolidés, les règlements internes et configurer les validateurs",
            "es": "Leer ingresos consolidados, liquidaciones internas y configurar validadores"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Đọc doanh thu gộp, đối soát nội bộ và cấu hình người xác nhận\n\nDoanh thu ở /admin/revenue là số tổng hợp theo phạm vi header. Đối soát ở /admin/settlements giải thích tiền đang giữ hộ chi nhánh, hoa hồng nội bộ và royalty với MoovPark. Quyền xác nhận chuyển khoản đặt riêng tại /admin/payment-permissions.\n\n### Quy trình thao tác\n- Mở doanh thu, chọn đúng chi nhánh và đúng loại tiền trước khi đối chiếu.\n- Đối chiếu tiền giữ hộ và hoa hồng ở tab nội bộ; royalty MoovPark chỉ root mới thấy.\n- Chỉ bật quyền xác nhận cho người thật sự kiểm sao kê; kiểm lại sau khi đổi nhân sự.\n\n### Lỗi cần tránh\n- Đừng cộng doanh thu của nhiều loại tiền thành một con số duy nhất.\n- Đừng dùng quyền xác nhận tiền để sửa giá hoặc tạo giao dịch thay người khác.",
            "en": "## Read consolidated revenue, internal settlements, and configure payment confirmers\n\nRevenue at /admin/revenue is consolidated for the header scope. Settlements at /admin/settlements explain money held for branches, internal commission, and MoovPark royalty. Bank-transfer confirmation rights live at /admin/payment-permissions.\n\n### Procedure\n- Open revenue, select the right branch and currency before reconciling.\n- Reconcile held funds and commission in the internal tab; only root sees MoovPark royalty.\n- Grant confirmation rights only to people who actually check bank statements; review after staff changes.\n\n### Avoid\n- Do not add revenue in different currencies into one number.\n- Do not use payment confirmation rights to edit prices or create transactions for others.",
            "zh": "## 读取合并营收、内部结算并配置收款确认人\n\n营收页 /admin/revenue 按页眉范围汇总。结算页 /admin/settlements 说明代分支保管的钱、内部佣金和 MoovPark 版税。转账确认权限在 /admin/payment-permissions 单独设置。\n\n### 操作步骤\n- 打开营收，选对分支和币种后再对账。\n- 在内部标签核对代管资金和佣金；只有根级可见 MoovPark 版税。\n- 只为真正核对银行流水的人开启确认权限，人员变动后要复查。\n\n### 常见错误\n- 不要把不同币种的营收加成一个数字。\n- 不要用收款确认权限改价或替他人创建交易。",
            "th": "## อ่านรายได้รวม การกระทบยอดภายใน และตั้งค่าผู้ยืนยันการรับเงิน\n\nรายได้ที่ /admin/revenue รวมตามขอบเขตในส่วนหัว การกระทบยอดที่ /admin/settlements อธิบายเงินที่ถือแทนสาขา ค่าคอมมิชชันภายใน และค่าลิขสิทธิ์ MoovPark สิทธิ์ยืนยันการโอนอยู่ที่ /admin/payment-permissions\n\n### ขั้นตอนการใช้งาน\n- เปิดรายได้ เลือกสาขาและสกุลเงินให้ถูกต้องก่อนกระทบยอด\n- กระทบยอดเงินที่ถือไว้และค่าคอมมิชชันในแท็บภายใน เฉพาะ root ที่เห็นค่าลิขสิทธิ์ MoovPark\n- ให้สิทธิ์ยืนยันเฉพาะผู้ที่ตรวจ statement จริง และตรวจสอบใหม่เมื่อเปลี่ยนบุคลากร\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่ารวมรายได้ต่างสกุลเงินเป็นตัวเลขเดียว\n- อย่าใช้สิทธิ์ยืนยันเงินเพื่อแก้ราคาหรือสร้างธุรกรรมแทนผู้อื่น",
            "id": "## Membaca pendapatan konsolidasi, penyelesaian internal, dan mengatur konfirmasi pembayaran\n\nPendapatan di /admin/revenue dikonsolidasikan sesuai cakupan header. Penyelesaian di /admin/settlements menjelaskan uang yang ditahan untuk cabang, komisi internal, dan royalti MoovPark. Hak konfirmasi transfer ada di /admin/payment-permissions.\n\n### Alur kerja\n- Buka pendapatan, pilih cabang dan mata uang yang benar sebelum rekonsiliasi.\n- Rekonsiliasi dana yang ditahan dan komisi di tab internal; hanya root melihat royalti MoovPark.\n- Beri hak konfirmasi hanya kepada yang benar-benar memeriksa rekening koran; tinjau ulang setelah pergantian staf.\n\n### Kesalahan umum\n- Jangan menjumlahkan pendapatan berbagai mata uang menjadi satu angka.\n- Jangan gunakan hak konfirmasi untuk mengubah harga atau membuat transaksi orang lain.",
            "ms": "## Membaca hasil konsolidasi, penyelesaian dalaman dan menetapkan pengesah pembayaran\n\nHasil di /admin/revenue dikonsolidasi mengikut skop header. Penyelesaian di /admin/settlements menerangkan wang yang dipegang untuk cawangan, komisen dalaman dan royalti MoovPark. Hak pengesahan pindahan ada di /admin/payment-permissions.\n\n### Langkah kerja\n- Buka hasil, pilih cawangan dan mata wang yang betul sebelum pengiraan semula.\n- Rekonsiliasi dana dipegang dan komisen di tab dalaman; hanya root melihat royalti MoovPark.\n- Beri hak pengesahan hanya kepada yang benar-benar menyemak penyata bank; semak semula selepas perubahan kakitangan.\n\n### Kesilapan biasa\n- Jangan jumlahkan hasil pelbagai mata wang menjadi satu nombor.\n- Jangan guna hak pengesahan untuk mengubah harga atau mencipta transaksi orang lain.",
            "fr": "## Lire les revenus consolidés, les règlements internes et configurer les validateurs\n\nLes revenus sur /admin/revenue sont consolidés selon le périmètre. Les règlements sur /admin/settlements expliquent les fonds détenus pour les unités, les commissions internes et la redevance MoovPark. Les droits de validation sont sur /admin/payment-permissions.\n\n### Procédure\n- Ouvrez les revenus, choisissez la bonne unité et la bonne devise avant le rapprochement.\n- Rapprochez les fonds détenus et les commissions dans l’onglet interne ; seule la racine voit la redevance MoovPark.\n- N’accordez le droit de validation qu’aux personnes qui contrôlent réellement les relevés ; revoyez après tout changement.\n\n### Erreurs à éviter\n- N’additionnez pas des revenus en devises différentes.\n- N’utilisez pas le droit de validation pour modifier les prix ou créer des transactions.",
            "es": "## Leer ingresos consolidados, liquidaciones internas y configurar validadores\n\nLos ingresos en /admin/revenue se consolidan según el ámbito. Las liquidaciones en /admin/settlements explican el dinero retenido para sucursales, comisiones internas y regalías de MoovPark. Los permisos de validación están en /admin/payment-permissions.\n\n### Procedimiento\n- Abra ingresos, elija la sucursal y moneda correctas antes de conciliar.\n- Concilie fondos retenidos y comisiones en la pestaña interna; solo la raíz ve la regalía de MoovPark.\n- Conceda permisos solo a quienes revisan extractos; revíselos tras cambios de personal.\n\n### Errores a evitar\n- No sume ingresos de distintas monedas en una sola cifra.\n- No use los permisos de validación para cambiar precios o crear transacciones."
          },
          "practicePath": "/admin/settlements",
          "practiceLabel": {
            "vi": "Mở đối soát",
            "en": "Open settlements",
            "zh": "打开结算",
            "th": "เปิดการกระทบยอด",
            "id": "Buka penyelesaian",
            "ms": "Buka penyelesaian",
            "fr": "Ouvrir les règlements",
            "es": "Abrir liquidaciones"
          },
          "durationSec": 330,
          "accessPolicy": "INHERIT_COURSE"
        }
      ]
    },
    {
      "slug": "root-points-and-pos",
      "title": {
        "vi": "Ví điểm và quầy thu điểm",
        "en": "Points wallet and point of sale",
        "zh": "积分钱包与积分收银台",
        "th": "กระเป๋าแต้มและจุดขาย",
        "id": "Dompet poin dan POS",
        "ms": "Dompet mata dan POS",
        "fr": "Portefeuille de points et caisse",
        "es": "Cartera de puntos y punto de venta"
      },
      "accessPolicy": "HYPER_ROOT",
      "lessons": [
        {
          "slug": "root-points-and-pos",
          "title": {
            "vi": "Mở ví điểm, quầy POS và xử lý biên lai",
            "en": "Open the points wallet, POS, and handle receipts",
            "zh": "打开积分钱包、POS 并处理小票",
            "th": "เปิดกระเป๋าแต้ม POS และจัดการใบเสร็จ",
            "id": "Membuka dompet poin, POS, dan menangani struk",
            "ms": "Membuka dompet mata, POS dan mengendalikan resit",
            "fr": "Ouvrir le portefeuille, la caisse et gérer les reçus",
            "es": "Abrir la cartera, el POS y gestionar recibos"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Mở ví điểm, quầy POS và xử lý biên lai\n\nVí điểm mở cho COMPLEX và CENTER gói Hyper License. Đây là ví giá trị nội bộ dùng cho căng tin, đồng phục, sự kiện hoặc quà tặng; không phải ví tiền học phí và không phải MoovPass.\n\n### Quy trình thao tác\n- Cấu hình quy tắc nạp/trừ và hạn mức trước khi phát điểm cho khách.\n- Tại POS, quét hoặc nhập thẻ để nhận diện khách, kiểm số dư, trừ điểm và in biên lai.\n- Cuối ca, đối chiếu bảng kê POS với tiền mặt và lịch sử giao dịch trước khi bàn giao.\n\n### Lỗi cần tránh\n- Đừng dùng ví điểm để thu học phí hoặc cấn trừ công nợ.\n- Đừng sửa số dư trực tiếp khi chưa có chứng từ; dùng điều chỉnh có lý do.",
            "en": "## Open the points wallet, POS, and handle receipts\n\nThe points wallet is available to COMPLEX and CENTER on Hyper License. It stores internal value for canteen, uniforms, events, or gifts; it is not tuition money and not MoovPass.\n\n### Procedure\n- Configure earn/spend rules and limits before issuing points.\n- At POS, scan or enter the card to identify the customer, check the balance, redeem points, and print a receipt.\n- At shift end, reconcile the POS statement with cash and transaction history before handover.\n\n### Avoid\n- Do not use the points wallet for tuition or debt offset.\n- Do not edit a balance without evidence; use a documented adjustment.",
            "zh": "## 打开积分钱包、POS 并处理小票\n\n积分钱包面向 COMPLEX 和 Hyper License 的 CENTER。它保存校内消费价值，用于食堂、校服、活动或礼品，不是学费钱包，也不是 MoovPass。\n\n### 操作步骤\n- 先配置积分获取/使用规则和限额，再向客户发放。\n- 在 POS 扫描或输入卡号识别客户，核对余额、扣分并打印小票。\n- 班末将 POS 报表与现金和交易历史对账后再交接。\n\n### 常见错误\n- 不要用积分钱包收学费或抵扣欠款。\n- 无凭证不要直接改余额，应使用有原因的调整。",
            "th": "## เปิดกระเป๋าแต้ม POS และจัดการใบเสร็จ\n\nกระเป๋าแต้มเปิดสำหรับ COMPLEX และ CENTER แพ็ก Hyper License ใช้เก็บมูลค่าภายในสำหรับโรงอาหาร ชุดนักเรียน กิจกรรม หรือของขวัญ ไม่ใช่เงินค่าเรียนและไม่ใช่ MoovPass\n\n### ขั้นตอนการใช้งาน\n- ตั้งกฎการได้/ใช้แต้มและวงเงินก่อนออกแต้มให้ลูกค้า\n- ที่ POS สแกนหรือกรอกบัตรเพื่อระบุลูกค้า ตรวจยอด ใช้แต้ม และพิมพ์ใบเสร็จ\n- ตอนสิ้นกะ กระทบยอดรายงาน POS กับเงินสดและประวัติธุรกรรมก่อนส่งมอบ\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าใช้กระเป๋าแต้มรับค่าเรียนหรือหักหนี้\n- อย่าแก้ยอดโดยไม่มีเอกสาร ให้ใช้การปรับปรุงพร้อมเหตุผล",
            "id": "## Membuka dompet poin, POS, dan menangani struk\n\nDompet poin tersedia untuk COMPLEX dan CENTER paket Hyper License. Nilainya untuk kantin, seragam, acara, atau hadiah; bukan uang SPP dan bukan MoovPass.\n\n### Alur kerja\n- Atur aturan perolehan/penggunaan dan batas sebelum menerbitkan poin.\n- Di POS, pindai atau masukkan kartu untuk mengenali pelanggan, cek saldo, potong poin, dan cetak struk.\n- Di akhir shift, rekonsiliasi laporan POS dengan uang tunai dan riwayat transaksi sebelum serah terima.\n\n### Kesalahan umum\n- Jangan pakai dompet poin untuk SPP atau memotong utang.\n- Jangan ubah saldo tanpa bukti; gunakan penyesuaian berdokumen.",
            "ms": "## Membuka dompet mata, POS dan mengendalikan resit\n\nDompet mata tersedia untuk COMPLEX dan CENTER pelan Hyper License. Ia menyimpan nilai dalaman untuk kantin, pakaian seragam, acara atau hadiah; bukan yuran dan bukan MoovPass.\n\n### Langkah kerja\n- Tetapkan peraturan perolehan/penggunaan dan had sebelum mengeluarkan mata.\n- Di POS, imbas atau masukkan kad untuk mengenal pelanggan, semak baki, potong mata dan cetak resit.\n- Pada akhir syif, rekonsiliasi penyata POS dengan tunai dan sejarah transaksi sebelum serah tugas.\n\n### Kesilapan biasa\n- Jangan guna dompet mata untuk yuran atau potongan hutang.\n- Jangan ubah baki tanpa bukti; gunakan pelarasan berdokumen.",
            "fr": "## Ouvrir le portefeuille, la caisse et gérer les reçus\n\nLe portefeuille de points est disponible pour COMPLEX et CENTER sous Hyper License. Il sert à la cantine, aux uniformes, aux événements ou aux cadeaux ; ce n’est ni les frais de scolarité ni MoovPass.\n\n### Procédure\n- Configurez les règles d’attribution/dépense et les plafonds avant d’émettre des points.\n- Au POS, scannez ou saisissez la carte, vérifiez le solde, débitez les points et imprimez le reçu.\n- En fin de service, rapprochez l’état POS avec la caisse et l’historique avant la passation.\n\n### Erreurs à éviter\n- N’utilisez pas le portefeuille pour les frais de scolarité ou les dettes.\n- Ne modifiez pas un solde sans justificatif ; utilisez un ajustement documenté.",
            "es": "## Abrir la cartera, el POS y gestionar recibos\n\nLa cartera de puntos está disponible para COMPLEX y CENTER con Hyper License. Sirve para cantina, uniformes, eventos o regalos; no es matrícula ni MoovPass.\n\n### Procedimiento\n- Configure reglas de obtención/uso y límites antes de emitir puntos.\n- En el POS, escanee o introduzca la tarjeta, verifique el saldo, canjee puntos e imprima el recibo.\n- Al cerrar turno, concilie el estado del POS con efectivo e historial antes del relevo.\n\n### Errores a evitar\n- No use la cartera para matrícula o compensar deudas.\n- No edite un saldo sin justificante; use un ajuste documentado."
          },
          "practicePath": "/admin/points",
          "practiceLabel": {
            "vi": "Mở ví điểm",
            "en": "Open points wallet",
            "zh": "打开积分钱包",
            "th": "เปิดกระเป๋าแต้ม",
            "id": "Buka dompet poin",
            "ms": "Buka dompet mata",
            "fr": "Ouvrir le portefeuille",
            "es": "Abrir cartera"
          },
          "durationSec": 300,
          "accessPolicy": "HYPER_ROOT"
        }
      ]
    },
    {
      "slug": "admissions-and-communications",
      "title": {
        "vi": "Tuyển sinh và truyền thông",
        "en": "Admissions and communications",
        "zh": "招生与沟通",
        "th": "การรับสมัครและการสื่อสาร",
        "id": "Penerimaan siswa dan komunikasi",
        "ms": "Kemasukan pelajar dan komunikasi",
        "fr": "Admissions et Communication",
        "es": "Admisiones y Comunicación"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "hyper-inbox-banner-and-ai",
          "title": {
            "vi": "Hộp tin nhắn: nơi mọi yêu cầu đổ về",
            "en": "Inbox: where every request lands",
            "zh": "收件箱：所有请求的落脚点",
            "th": "กล่องข้อความ: ที่ที่ทุกคำขอมาถึง",
            "id": "Kotak masuk: tempat semua permintaan mendarat",
            "ms": "Peti masuk: tempat semua permintaan tiba",
            "fr": "Boîte de réception : d’où proviennent toutes les demandes",
            "es": "Bandeja de entrada: de donde provienen todas las solicitudes"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Hộp tin nhắn: nơi mọi yêu cầu đổ về\n\n### Hộp tin nhắn\nHộp tin nhắn gom yêu cầu khách gửi từ website hoặc trang giới thiệu: tư vấn, đặt dịch vụ, đăng ký sự kiện, hỏi thông tin lớp. Hộp tin nhắn mở cho CENTER và COMPLEX. Tab Tư vấn dùng được cho CENTER nói chung; tab Đơn khách và Đăng ký sự kiện chỉ xuất hiện khi tenant có website và nguồn dữ liệu tương ứng.\n\n### Banner và Moov AI\nBanner đi theo entitlement của gói. MoovPass là tính năng gói riêng, không đi kèm Website add-on. Màn quản trị Moov AI mở cho CENTER và COMPLEX để kiểm nội dung AI trả lời thay mặt trung tâm; quyền dùng và credit vẫn theo entitlement AI của tenant.\n\n### Quy trình thao tác\n- Mở Hộp tin nhắn, lọc theo nguồn hoặc trạng thái.\n- Mở yêu cầu, xác định loại và giao đúng người phụ trách.\n- Ghi chú kết quả và đổi trạng thái để ca sau theo dõi.\n- Kiểm banner, câu hỏi gợi ý và lịch sử chat của Moov AI định kỳ.\n\n### Lỗi cần tránh\n- Không trả lời khách trong tin nhắn cá nhân rồi để hệ thống trống.\n- Không hướng dẫn khách dùng form website khi trung tâm chưa có website.\n- Không nói Website add-on mở MoovPass hoặc Moov AI.",
            "en": "## Inbox: where every request lands\n\n### Inbox\nInbox collects guest requests from the website or landing page: consultation, service booking, event registration, and class information. Inbox is open to CENTER and COMPLEX. The Consultation tab works for CENTER generally; Guest Orders and Event Registrations appear only when the tenant has a website and the matching data source.\n\n### Banners and Moov AI\nBanners follow plan entitlement. MoovPass is a separate plan feature, not part of the Website add-on. The Moov AI admin screen is open to CENTER and COMPLEX so they can review what AI says on the centre's behalf; usage rights and credits still follow the tenant AI entitlement.\n\n### Procedure\n- Open Inbox and filter by source or status.\n- Open a request, identify its type, and assign the right owner.\n- Record the outcome and change status so the next shift can follow up.\n- Periodically review banners, suggested questions, and Moov AI chat history.\n\n### Avoid\n- Do not reply in personal messages and leave the system empty.\n- Do not tell guests to use a website form when the centre has no website.\n- Do not say the Website add-on enables MoovPass or Moov AI.",
            "zh": "## 消息箱：所有请求汇聚处\n\n### 消息箱\n消息箱收集来自网站或介绍页面的客户请求：咨询、服务预约、活动报名和课程信息。CENTER 和 COMPLEX 都可使用。咨询标签通常对 CENTER 开放；客户订单和活动报名只在租户有网站及对应数据源时出现。\n\n### 横幅与 Moov AI\n横幅按套餐权益显示。MoovPass 是独立的套餐功能，不随 Website 附加项赠送。Moov AI 管理页对 CENTER 和 COMPLEX 开放，用于检查 AI 代表中心回复的内容；使用权和额度仍按租户 AI 权益。\n\n### 操作步骤\n- 打开消息箱，按来源或状态筛选。\n- 打开请求，判断类型并分配给正确负责人。\n- 记录结果并更新状态，方便下一班跟进。\n- 定期检查横幅、建议问题和 Moov AI 聊天历史。\n\n### 常见错误\n- 不要在私人消息回复后让系统空白。\n- 中心没有网站时，不要让客户使用网站表单。\n- 不要说 Website 附加项会开通 MoovPass 或 Moov AI。",
            "th": "## Inbox: ที่รวมทุกคำขอ\n\n### Inbox\nInbox รวมคำขอจากเว็บไซต์หรือหน้าแนะนำ: ปรึกษา จองบริการ ลงทะเบียนกิจกรรม และข้อมูลคลาส เปิดสำหรับ CENTER และ COMPLEX แท็บ Consultations ใช้ได้กับ CENTER ทั่วไป ส่วน Guest Orders และ Event Registrations จะแสดงเมื่อ tenant มีเว็บไซต์และแหล่งข้อมูลที่ตรงกัน\n\n### แบนเนอร์และ Moov AI\nแบนเนอร์เป็นไปตามสิทธิ์ของแพ็กเกจ MoovPass เป็นฟีเจอร์แพ็กเกจแยก ไม่ได้มาพร้อมส่วนเสริม Website หน้าผู้ดูแล Moov AI เปิดสำหรับ CENTER และ COMPLEX เพื่อตรวจเนื้อหาที่ AI ตอบแทนศูนย์ สิทธิ์ใช้งานและเครดิตยังเป็นไปตาม entitlement AI ของ tenant\n\n### ขั้นตอนการใช้งาน\n- เปิด Inbox กรองตามแหล่งหรือสถานะ\n- เปิดคำขอ ระบุประเภท และมอบหมายผู้รับผิดชอบ\n- บันทึกผลและเปลี่ยนสถานะเพื่อให้กะถัดไปติดตาม\n- ตรวจแบนเนอร์ คำถามแนะนำ และประวัติแชท Moov AI เป็นระยะ\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าตอบลูกค้าในข้อความส่วนตัวแล้วปล่อยระบบว่าง\n- อย่าให้ลูกค้าใช้ฟอร์มเว็บไซต์เมื่อศูนย์ยังไม่มีเว็บไซต์\n- อย่าบอกว่าส่วนเสริม Website เปิด MoovPass หรือ Moov AI",
            "id": "## Inbox: tempat semua permintaan masuk\n\n### Inbox\nInbox mengumpulkan permintaan tamu dari website atau halaman pengantar: konsultasi, pemesanan layanan, pendaftaran acara, dan informasi kelas. Inbox terbuka untuk CENTER dan COMPLEX. Tab Konsultasi umumnya tersedia untuk CENTER; Guest Orders dan Event Registrations hanya muncul saat tenant memiliki website dan sumber data yang sesuai.\n\n### Banner dan Moov AI\nBanner mengikuti entitlement paket. MoovPass adalah fitur paket terpisah, bukan bagian dari add-on Website. Layar admin Moov AI terbuka untuk CENTER dan COMPLEX agar dapat meninjau jawaban AI atas nama pusat; hak pakai dan kredit tetap mengikuti entitlement AI tenant.\n\n### Alur kerja\n- Buka Inbox dan filter menurut sumber atau status.\n- Buka permintaan, tentukan jenis, dan tugaskan penanggung jawab.\n- Catat hasil dan ubah status agar shift berikutnya dapat menindaklanjuti.\n- Tinjau banner, pertanyaan saran, dan riwayat chat Moov AI secara berkala.\n\n### Kesalahan umum\n- Jangan membalas di pesan pribadi lalu membiarkan sistem kosong.\n- Jangan arahkan tamu memakai formulir website saat pusat belum punya website.\n- Jangan bilang add-on Website mengaktifkan MoovPass atau Moov AI.",
            "ms": "## Inbox: tempat semua permintaan masuk\n\n### Inbox\nInbox mengumpul permintaan tetamu dari laman web atau halaman pengenalan: konsultasi, tempahan perkhidmatan, pendaftaran acara dan maklumat kelas. Inbox terbuka untuk CENTER dan COMPLEX. Tab Konsultasi biasanya tersedia untuk CENTER; Guest Orders dan Event Registrations hanya muncul apabila tenant mempunyai laman web dan sumber data yang sepadan.\n\n### Sepanduk dan Moov AI\nSepanduk mengikut entitlement pakej. MoovPass ialah ciri pakej berasingan, bukan sebahagian daripada add-on Website. Skrin pentadbir Moov AI terbuka untuk CENTER dan COMPLEX supaya boleh menyemak jawapan AI bagi pihak pusat; hak penggunaan dan kredit masih mengikut entitlement AI tenant.\n\n### Langkah kerja\n- Buka Inbox dan tapis mengikut sumber atau status.\n- Buka permintaan, tentukan jenis dan beri kepada pemilik tugas.\n- Catat hasil dan ubah status supaya syif seterusnya boleh menyusul.\n- Semak sepanduk, soalan cadangan dan sejarah chat Moov AI secara berkala.\n\n### Kesilapan biasa\n- Jangan balas dalam mesej peribadi kemudian biarkan sistem kosong.\n- Jangan arahkan tetamu guna borang laman web apabila pusat belum ada laman web.\n- Jangan kata add-on Website membuka MoovPass atau Moov AI.",
            "fr": "## Boîte de réception : où arrivent toutes les demandes\n\n### Boîte de réception\nLa boîte collecte les demandes envoyées depuis le site ou la page de présentation : consultation, réservation de service, inscription à un événement et informations de classe. Elle est ouverte à CENTER et COMPLEX. L’onglet Consultation sert généralement à CENTER ; Guest Orders et Event Registrations n’apparaissent que si le tenant a un site et la source de données correspondante.\n\n### Bannières et Moov AI\nLes bannières suivent les droits du forfait. MoovPass est une fonction de forfait distincte, pas un avantage du module Website. L’écran d’administration Moov AI est ouvert à CENTER et COMPLEX pour vérifier les réponses de l’IA au nom du centre ; les droits et crédits restent liés à l’entitlement IA du tenant.\n\n### Procédure\n- Ouvrez la boîte et filtrez par source ou statut.\n- Ouvrez une demande, identifiez son type et affectez le bon responsable.\n- Consignez le résultat et changez le statut pour le service suivant.\n- Vérifiez régulièrement bannières, questions suggérées et historique Moov AI.\n\n### Erreurs à éviter\n- Ne répondez pas en message privé en laissant le système vide.\n- Ne dirigez pas les clients vers un formulaire si le centre n’a pas de site.\n- Ne dites pas que le module Website ouvre MoovPass ou Moov AI.",
            "es": "## Bandeja de entrada: donde llegan todas las solicitudes\n\n### Bandeja de entrada\nLa bandeja recoge solicitudes del sitio web o la página de presentación: consultas, reservas de servicio, inscripción a eventos e información de clases. Está abierta a CENTER y COMPLEX. La pestaña Consultas sirve para CENTER en general; Guest Orders y Event Registrations solo aparecen si el tenant tiene web y la fuente de datos correspondiente.\n\n### Banners y Moov AI\nLos banners siguen el derecho del plan. MoovPass es una función de plan distinta, no parte del complemento Website. La pantalla de administración de Moov AI está abierta a CENTER y COMPLEX para revisar lo que la IA responde en nombre del centro; el uso y los créditos siguen el entitlement de IA del tenant.\n\n### Procedimiento\n- Abra la bandeja y filtre por origen o estado.\n- Abra la solicitud, identifique el tipo y asigne al responsable.\n- Registre el resultado y cambie el estado para el siguiente turno.\n- Revise periódicamente banners, preguntas sugeridas e historial de Moov AI.\n\n### Errores a evitar\n- No responda por mensaje privado y deje el sistema vacío.\n- No envíe al cliente a un formulario si el centro no tiene web.\n- No diga que el complemento Website abre MoovPass o Moov AI."
          },
          "practicePath": "/admin/inbox",
          "practiceLabel": {
            "vi": "Mở Hộp tin nhắn",
            "en": "Open Inbox",
            "zh": "打开收件箱",
            "th": "เปิดกล่องข้อความ",
            "id": "Buka Kotak Masuk",
            "ms": "Buka Peti Masuk",
            "fr": "Ouvrez la boîte de message",
            "es": "Abre el cuadro de mensajes"
          },
          "durationSec": 480,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Hộp tin nhắn: nơi mọi yêu cầu đổ về",
                "en": "Inbox: where every request lands",
                "zh": "收件箱：所有请求的落脚点",
                "th": "กล่องข้อความ: ที่ที่ทุกคำขอมาถึง",
                "id": "Kotak masuk: tempat semua permintaan mendarat",
                "ms": "Peti masuk: tempat semua permintaan tiba"
              },
              "practicePath": "/admin/inbox",
              "practiceLabel": {
                "vi": "Mở Hộp tin nhắn",
                "en": "Open Inbox",
                "zh": "打开收件箱",
                "th": "เปิดกล่องข้อความ",
                "id": "Buka Kotak Masuk",
                "ms": "Buka Peti Masuk"
              }
            },
            {
              "title": {
                "vi": "Banner và trợ lý Moov AI",
                "en": "Banners and the Moov AI assistant",
                "zh": "Banner 与 Moov AI 助手",
                "th": "แบนเนอร์และผู้ช่วย Moov AI",
                "id": "Banner dan asisten Moov AI",
                "ms": "Sepanduk dan pembantu Moov AI"
              },
              "practicePath": "/admin/banners",
              "practiceLabel": {
                "vi": "Mở Banner và Moov AI",
                "en": "Open Banners and Moov AI",
                "zh": "打开 Banner 和 Moov AI",
                "th": "เปิด Banner และ Moov AI",
                "id": "Buka Banner dan Moov AI",
                "ms": "Buka Banner dan Moov AI"
              }
            }
          ],
          "extraVideoScreens": [
            "/admin/ai-assistant"
          ],
          "recordingScreens": []
        },
        {
          "slug": "targeted-notifications",
          "title": {
            "vi": "Gửi thông báo đúng người",
            "en": "Sending notifications to the right people",
            "zh": "精准把通知发给该收到的人",
            "th": "การส่งการแจ้งเตือนให้ถึงคนที่ถูกต้อง",
            "id": "Mengirim notifikasi ke orang yang tepat",
            "ms": "Menghantar pemberitahuan kepada orang yang betul",
            "fr": "Envoyez des notifications aux bonnes personnes",
            "es": "Envía notificaciones a las personas adecuadas"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Gửi thông báo đúng người\n\n### Gửi thông báo đúng người\n\nThông báo là kênh tác động nhanh tới phụ huynh, giáo viên, nhân viên hoặc học viên. Vì vậy lỗi gửi nhầm sẽ gây rối rất nhanh. Trước khi gửi, điều quan trọng nhất là kiểm người nhận: toàn chuỗi, một chi nhánh, một lớp, một nhóm nhân viên hay một nhóm phụ huynh.\n\nThông báo nên ngắn, rõ việc cần làm và có thời gian cụ thể nếu liên quan lịch học, sự kiện hoặc thanh toán. Nếu nội dung nhạy cảm, hãy dừng trước nút gửi cuối cùng và nhờ người phụ trách kiểm lại.\n\nThông báo nhắm được theo lớp và theo chi nhánh, nên gần như luôn có cách gửi hẹp hơn là gửi toàn chuỗi. Điều phải nhớ nhất: bấm gửi rồi thì không thu hồi được. Không có cửa sổ năm phút, không phụ thuộc người nhận đã mở hay chưa, và cũng không nhờ MoovPark gỡ giúp được. Vì vậy bước kiểm nhóm nhận phải làm trước khi bấm, không phải sau.\n\n#### Khi nào dùng bài này\n\nDùng khi cần báo đổi lịch, nhắc thanh toán, thông báo sự kiện, gửi nhắc nhở lớp hoặc cập nhật quy trình cho nhân sự.\n\n#### Quy trình thao tác\n\n- Mở Thông báo.\n- Chọn đúng nhóm người nhận.\n- Viết tiêu đề ngắn và nội dung rõ hành động.\n- Kiểm lại chi nhánh/lớp/thời gian.\n- Chỉ bấm gửi khi chắc người nhận đúng.\n\n#### Lỗi cần tránh\n\nĐừng gửi thông báo toàn chuỗi khi chỉ một lớp bị ảnh hưởng. Gửi nhầm nhóm làm phụ huynh và nhân viên mất niềm tin vào thông báo sau này.",
            "en": "## Sending notifications to the right people\n\n### Sending notifications to the right people\n\nNotifications can be targeted by class and by branch. Sending a message that only concerns two classes to every parent across the whole chain is the fastest way to make sure nobody reads the next one.\n\n#### Where the message lands\n\nRecipients see it inside the app, plus a push notification on their phone if they have not turned that off. The unread red dot clears itself once they open the message.\n\n#### A branch sending a message\n\nA branch can only send to its own classes, even after you have delegated the notifications area to it. Blocked on purpose, so one location's messages do not spill into another's.\n\n#### Before you hit send\n\n- Reread the title — that is the only part guaranteed to be seen.\n- Check the selected class list.\n- Once sent, a message cannot be recalled.\n\nNotifications depend on the subscription plan; the Trial plan does not have them enabled.",
            "zh": "## 精准把通知发给该收到的人\n\n### 精准把通知发给该收到的人\n\n通知可以按班级和按分校定位。把一条只关系两个班的消息发给整条连锁所有家长，是让下一条没人再读的最快方式。\n\n#### 消息发到哪里\n\n接收人在 App 里能看到，只要没关掉，还会收到手机推送。未读红点会在打开消息后自动消失。\n\n#### 分校发通知\n\n即使你已把通知模块授权给分校，分校也只能发给自己名下的班级。这是刻意的限制，防止一个校区的消息漏到另一个校区。\n\n#### 点发送之前\n\n- 重读标题——这是唯一保证会被看到的部分。\n- 检查选中的班级名单。\n- 一旦发出，就无法撤回。\n\n通知取决于订阅套餐，Trial 套餐尚未开放。\n\n#### 快速检查\n\n- 打开 打开\"通知\"页面。\n- 将「精准把通知发给该收到的人」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/notifications`；请在该页面检查痕迹，不要用外部文件替代。",
            "th": "## การส่งการแจ้งเตือนให้ถึงคนที่ถูกต้อง\n\n### การส่งการแจ้งเตือนให้ถึงคนที่ถูกต้อง\n\nการแจ้งเตือนสามารถกำหนดเป้าหมายตามชั้นเรียนและตามสาขาได้ การส่งข้อความที่เกี่ยวข้องกับแค่สองชั้นเรียนให้ผู้ปกครองทั้งเครือข่าย คือวิธีที่เร็วที่สุดที่จะทำให้ครั้งต่อไปไม่มีใครอ่านอีก\n\n#### ข้อความไปถึงที่ไหน\n\nผู้รับเห็นข้อความในแอป และได้รับการแจ้งเตือนแบบพุชบนโทรศัพท์เพิ่มด้วยหากยังไม่ได้ปิดไว้ จุดแดงที่ยังไม่อ่านจะหายไปเองเมื่อเปิดข้อความ\n\n#### สาขาส่งข้อความ\n\nสาขาส่งได้เฉพาะชั้นเรียนของตัวเองเท่านั้น แม้ว่าคุณจะมอบสิทธิ์ในส่วนการแจ้งเตือนให้แล้วก็ตาม เป็นการจำกัดโดยตั้งใจ เพื่อไม่ให้ข้อความของสถานที่หนึ่งล้นไปยังอีกที่หนึ่ง\n\n#### ก่อนกดส่ง\n\n- อ่านหัวข้อซ้ำอีกครั้ง — นั่นคือส่วนเดียวที่แน่ใจได้ว่าจะถูกมองเห็น\n- ตรวจสอบรายการชั้นเรียนที่เลือกไว้\n- เมื่อส่งไปแล้วจะเรียกคืนไม่ได้\n\nการแจ้งเตือนขึ้นอยู่กับแพ็กเกจสมาชิก แพ็กเกจ Trial ยังไม่เปิดใช้งาน",
            "id": "## Mengirim notifikasi ke orang yang tepat\n\n### Mengirim notifikasi ke orang yang tepat\n\nNotifikasi bisa ditargetkan berdasarkan kelas dan cabang. Mengirim pesan yang hanya relevan untuk dua kelas ke semua orang tua di seluruh rantai adalah cara tercepat membuat pesan berikutnya tidak dibaca siapa pun.\n\n#### Ke mana pesan itu masuk\n\nPenerima melihatnya di dalam aplikasi, ditambah notifikasi push di ponsel jika belum dimatikan. Titik merah belum dibaca hilang sendiri saat mereka membuka pesan.\n\n#### Cabang mengirim pesan\n\nCabang hanya bisa mengirim ke kelas-kelasnya sendiri, bahkan setelah Anda mendelegasikan bagian notifikasi ke sana. Dibatasi sengaja, supaya pesan satu lokasi tidak merembes ke lokasi lain.\n\n#### Sebelum menekan kirim\n\n- Baca ulang judulnya — itu satu-satunya bagian yang dijamin akan dilihat.\n- Periksa daftar kelas yang dipilih.\n- Setelah terkirim, pesan tidak bisa ditarik kembali.\n\nNotifikasi tergantung paket langganan; paket Trial belum membukanya.",
            "ms": "## Menghantar pemberitahuan kepada orang yang betul\n\n### Menghantar pemberitahuan kepada orang yang betul\n\nPemberitahuan boleh disasarkan mengikut kelas dan cawangan. Menghantar mesej yang hanya berkaitan dengan dua kelas kepada semua ibu bapa di seluruh rantaian adalah cara terpantas memastikan tiada siapa membaca mesej seterusnya.\n\n#### Ke mana mesej itu tiba\n\nPenerima melihatnya dalam aplikasi, ditambah pemberitahuan tolak pada telefon jika belum dimatikan. Titik merah belum dibaca akan hilang sendiri apabila mereka membuka mesej.\n\n#### Cawangan menghantar mesej\n\nCawangan hanya boleh menghantar kepada kelas-kelasnya sendiri, walaupun anda telah mewakilkan bahagian pemberitahuan kepadanya. Ini disekat dengan sengaja, supaya mesej satu lokasi tidak melimpah ke lokasi lain.\n\n#### Sebelum menekan hantar\n\n- Baca semula tajuk — itu satu-satunya bahagian yang dijamin akan dilihat.\n- Semak senarai kelas yang dipilih.\n- Setelah dihantar, mesej tidak boleh ditarik balik.\n\nPemberitahuan bergantung kepada pakej langganan; pakej Trial belum dibuka.",
            "fr": "## Envoyez des notifications aux bonnes personnes\n\n### Envoyez des notifications aux bonnes personnes\n\nLes notifications sont un canal qui a un impact rapide sur les parents, les enseignants, les employés ou les élèves. Par conséquent, les erreurs envoyées par erreur causent des problèmes très rapidement. Avant d’envoyer, la chose la plus importante est de vérifier le destinataire : toute la chaîne, une agence, une classe, un groupe d’employés ou un groupe de parents. \n\nLes notifications doivent être courtes, claires sur ce qui doit être fait, et indiquer un horaire précis s’il s’agit d’un emploi du temps de cours, d’un événement ou d’un paiement. Si le contenu est sensible, arrêtez-vous avant le dernier bouton de soumission et demandez à la personne responsable de le relire. \n\nLes notifications sont ciblées par classe et par branche, donc il y a presque toujours une façon plus étroite d’envoyer que d’envoyer toute la chaîne. La chose la plus importante à retenir : cliquez sur envoyer, elle ne peut pas être révoquée. Il n’y a pas de fenêtre de cinq minutes, cela ne dépend pas si le destinataire l’a ouverte ou non, et il ne faut pas MoovPark’aide pour la supprimer. Par conséquent, l’étape de vérification du groupe récepteur doit être effectuée avant de cliquer, pas après. \n\n#### Quand utiliser cet article\n\nUtilisez-le lorsque vous devez signaler des plannings, vous rappeler les paiements, annoncer des événements, envoyer des rappels de cours ou mettre à jour les processus pour les RH. \n\n#### Processus d’opération\n\n- Notifications ouvertes. \n- Sélectionner le bon groupe de destinataires. \n- Écrire de courts titres et du contenu chargé en action. \n- Vérifiez les branches/cours/horaires. \n- Ne clique sur envoyer que si tu es sûr que le destinataire a raison. \n\n#### Erreurs à éviter\n\nN’envoyez pas de notification complète lorsque seule une classe est concernée. Envoyer le mauvais groupe fait perdre confiance aux parents et au personnel dans les futures notifications.",
            "es": "## Envía notificaciones a las personas adecuadas\n\n### Envía notificaciones a las personas adecuadas\n\nLas notificaciones son un canal que tiene un impacto rápido en padres, profesores, empleados o estudiantes. Por lo tanto, los errores enviados por error causarán problemas muy rápidamente. Antes de enviar, lo más importante es comprobar al destinatario: toda la cadena, una sucursal, una clase, un grupo de empleados o un grupo de padres. \n\nLas notificaciones deben ser breves, claras sobre lo que hay que hacer y tener una hora específica si implica un horario de clases, un evento o un pago. Si el contenido es delicado, detente antes del último botón de enviar y pide a la persona responsable que lo revise. \n\nLas notificaciones están dirigidas por clase y por rama, así que casi siempre hay una forma más limitada de enviar que enviar toda la cadena. Lo más importante a recordar: haz clic en enviar, no se puede revocar. No hay una ventana de cinco minutos, no depende de si el destinatario la ha abierto o no, y no requiere ayuda MoovPark para eliminarla. Por lo tanto, el paso de comprobar el grupo receptor debe hacerse antes de hacer clic, no después. \n\n#### Cuándo usar este artículo\n\nÚsala cuando necesites informar sobre la programación, recordarte los pagos, anunciar eventos, enviar recordatorios de clase o actualizar procesos para RRHH. \n\n#### Proceso de Operación\n\n- Abre notificaciones. \n- Seleccionar el grupo correcto de destinatarios. \n- Escribir titulares breves y contenido lleno de acción. \n- Consulta sucursales/clases/horarios. \n- Solo haz clic en enviar cuando estés seguro de que el destinatario tiene razón. \n\n#### Errores que evitar\n\nNo envíes una notificación completa cuando solo una clase esté afectada. Enviar al grupo equivocado hace que padres y personal pierdan confianza en futuras notificaciones."
          },
          "practicePath": "/admin/notifications",
          "practiceLabel": {
            "vi": "Mở màn Thông báo",
            "en": "Open Notifications screen",
            "zh": "打开\"通知\"页面",
            "th": "เปิดหน้าจอการแจ้งเตือน",
            "id": "Buka layar Notifikasi",
            "ms": "Buka skrin Pemberitahuan",
            "fr": "Notifications ouvertes",
            "es": "Notificaciones abiertas"
          },
          "durationSec": 240,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Gửi thông báo đúng người",
                "en": "Sending notifications to the right people",
                "zh": "精准把通知发给该收到的人",
                "th": "การส่งการแจ้งเตือนให้ถึงคนที่ถูกต้อง",
                "id": "Mengirim notifikasi ke orang yang tepat",
                "ms": "Menghantar pemberitahuan kepada orang yang betul"
              },
              "practicePath": "/admin/notifications",
              "practiceLabel": {
                "vi": "Mở màn Thông báo",
                "en": "Open Notifications screen",
                "zh": "打开\"通知\"页面",
                "th": "เปิดหน้าจอการแจ้งเตือน",
                "id": "Buka layar Notifikasi",
                "ms": "Buka skrin Pemberitahuan"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Hộp tin nhắn gom những nguồn nào? (chọn tất cả đáp án đúng)",
              "en": "What sources does the Inbox gather? (select all correct answers)",
              "zh": "收件箱汇集了哪些来源？（选择所有正确答案）",
              "th": "กล่องข้อความรวมแหล่งที่มาใดบ้าง? (เลือกคำตอบที่ถูกทั้งหมด)",
              "id": "Sumber apa saja yang dikumpulkan Kotak Masuk? (pilih semua jawaban benar)",
              "ms": "Sumber apakah yang dikumpulkan Peti Masuk? (pilih semua jawapan betul)",
              "fr": "Quelles sources contient la boîte de message ? (sélectionner toutes les bonnes réponses)",
              "es": "¿Qué fuentes incluye el cuadro de mensajes? (selecciona todas las respuestas correctas)"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Yêu cầu tư vấn từ form đăng ký quan tâm",
                  "en": "Consultation requests from the interest form",
                  "zh": "来自意向登记表的咨询请求",
                  "th": "คำขอคำปรึกษาจากฟอร์มลงทะเบียนความสนใจ",
                  "id": "Permintaan konsultasi dari formulir minat",
                  "ms": "Permintaan khidmat nasihat daripada borang minat",
                  "fr": "Demandez des conseils via le formulaire d’inscription d’intérêt",
                  "es": "Solicita asesoramiento desde el formulario de registro de intereses"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đơn hàng của khách vãng lai",
                  "en": "Walk-in customer orders",
                  "zh": "散客订单",
                  "th": "คำสั่งซื้อของลูกค้าจร",
                  "id": "Pesanan pelanggan tamu",
                  "ms": "Pesanan pelanggan tanpa akaun",
                  "fr": "Commandes des clients actuels",
                  "es": "Pedidos de clientes actuales"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Đăng ký sự kiện",
                  "en": "Event registrations",
                  "zh": "活动报名",
                  "th": "การลงทะเบียนกิจกรรม",
                  "id": "Pendaftaran acara",
                  "ms": "Pendaftaran acara",
                  "fr": "Inscription à l’événement",
                  "es": "Inscripción en el evento"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Tin nhắn giữa giáo viên và phụ huynh",
                  "en": "Messages between teachers and parents",
                  "zh": "教师与家长之间的消息",
                  "th": "ข้อความระหว่างครูกับผู้ปกครอง",
                  "id": "Pesan antara guru dan orang tua",
                  "ms": "Mesej antara guru dan ibu bapa",
                  "fr": "Messages entre enseignants et parents",
                  "es": "Mensajes entre profesores y padres"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Ba nguồn đầu cùng một người xử lý và cùng một nhịp. Tin nhắn lớp là kênh khác.",
              "en": "The first three sources share the same handler and the same rhythm. Class messaging is a different channel.",
              "zh": "前三种来源由同一个人处理，节奏也一样。班级消息是另一个渠道。",
              "th": "สามแหล่งแรกดูแลโดยคนเดียวกันและจังหวะเดียวกัน ข้อความชั้นเรียนเป็นช่องทางที่ต่างออกไป",
              "id": "Tiga sumber pertama ditangani orang yang sama dengan ritme yang sama. Pesan kelas adalah kanal berbeda.",
              "ms": "Tiga sumber pertama dikendalikan orang yang sama dengan rentak yang sama. Mesej kelas adalah saluran berbeza.",
              "fr": "Les trois principales sources sont le même gestionnaire et le même beat. Le message de la classe est l’autre canal.",
              "es": "Las tres fuentes principales son el mismo manejador y el mismo ritmo. El mensaje de clase es el otro canal."
            }
          },
          {
            "question": {
              "vi": "Lỗi phổ biến nhất khi dùng Hộp tin nhắn là gì?",
              "en": "What is the most common mistake when using the Inbox?",
              "zh": "使用收件箱时最常见的错误是什么？",
              "th": "ข้อผิดพลาดที่พบบ่อยที่สุดในการใช้กล่องข้อความคืออะไร?",
              "id": "Apa kesalahan paling umum saat memakai Kotak Masuk?",
              "ms": "Apakah kesilapan paling biasa apabila menggunakan Peti Masuk?",
              "fr": "Quelle est l’erreur la plus courante lors de l’utilisation de la boîte de réception ?",
              "es": "¿Cuál es el error más común al usar la bandeja de entrada?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Xoá nhầm yêu cầu của khách",
                  "en": "Accidentally deleting a lead's request",
                  "zh": "不小心删掉了客户的请求",
                  "th": "ลบคำขอของลูกค้าโดยไม่ตั้งใจ",
                  "id": "Tidak sengaja menghapus permintaan prospek",
                  "ms": "Terpadam permintaan bakal pelanggan secara tidak sengaja",
                  "fr": "Supprimer par erreur une demande d’invité",
                  "es": "Eliminar una solicitud de invitado por error"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Không cập nhật trạng thái sau khi đã gọi",
                  "en": "Not updating the status after calling",
                  "zh": "打完电话后没更新状态",
                  "th": "ไม่อัปเดตสถานะหลังจากโทรแล้ว",
                  "id": "Tidak memperbarui status setelah menelepon",
                  "ms": "Tidak mengemas kini status selepas menelefon",
                  "fr": "Ne pas mettre à jour le statut après qu’un appel a été passé",
                  "es": "No actualizar el estado después de que se haya hecho una llamada"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Trả lời quá nhanh làm khách khó chịu",
                  "en": "Replying too fast, which annoys leads",
                  "zh": "回复太快让客户反感",
                  "th": "ตอบเร็วเกินไปจนลูกค้ารำคาญ",
                  "id": "Membalas terlalu cepat sehingga prospek jengkel",
                  "ms": "Membalas terlalu pantas sehingga bakal pelanggan berasa jengkel",
                  "fr": "Répondre trop vite met les clients mal à l’aise",
                  "es": "Responder demasiado rápido incomoda a los clientes"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gán sai nhân viên phụ trách",
                  "en": "Assigning the wrong staff member",
                  "zh": "指派错负责的员工",
                  "th": "มอบหมายพนักงานผิดคน",
                  "id": "Menugaskan staf yang salah",
                  "ms": "Menugaskan kakitangan yang salah",
                  "fr": "Assigner la mauvaise personne à la tête",
                  "es": "Asignar a la persona equivocada al mando"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Không ghi thì hôm sau người khác gọi lại lần nữa, còn khách thật sự cần gọi thì rơi mất. Đây là lỗi vận hành, không phải lỗi phần mềm.",
              "en": "Skip that and tomorrow someone else calls the same lead again, while the lead that genuinely needs a call slips through. An operational mistake, not a software bug.",
              "zh": "不记录的话，第二天别人又会重复打给同一个人，而真正需要跟进的客户却漏掉了。这是运营失误，不是软件缺陷。",
              "th": "หากไม่บันทึก วันถัดไปคนอื่นจะโทรซ้ำอีกครั้ง ส่วนลีดที่ต้องโทรจริงๆ กลับหลุดไป นี่คือข้อผิดพลาดในการดำเนินงาน ไม่ใช่ข้อผิดพลาดของซอฟต์แวร์",
              "id": "Kalau tidak dicatat, besoknya orang lain menelepon lagi ke orang yang sama, sementara prospek yang benar-benar perlu ditelepon justru terlewat. Kesalahan operasional, bukan bug perangkat lunak.",
              "ms": "Jika tidak dicatat, esoknya orang lain akan menelefon semula orang yang sama, manakala bakal pelanggan yang benar-benar perlu ditelefon pula terlepas. Kesilapan operasi, bukan pepijat perisian.",
              "fr": "Si ce n’est pas enregistré, le lendemain, quelqu’un d’autre rappellera, et le client qui a vraiment besoin d’appeler sera perdu. C’est une erreur de fonctionnement, pas une erreur logicielle.",
              "es": "Si no se registra, al día siguiente otra persona llamará de nuevo, y el cliente que realmente necesita llamar se perderá. Esto es un error de operación, no un error de software."
            }
          },
          {
            "question": {
              "vi": "Trung tâm đặt được tối đa bao nhiêu câu hỏi gợi ý cho Moov AI?",
              "en": "What is the maximum number of suggested questions a center can set for Moov AI?",
              "zh": "中心最多能为 Moov AI 设置多少条建议问题？",
              "th": "ศูนย์กลางตั้งคำถามแนะนำให้ Moov AI ได้สูงสุดกี่ข้อ?",
              "id": "Berapa maksimal pertanyaan saran yang bisa diatur pusat untuk Moov AI?",
              "ms": "Berapakah maksimum soalan cadangan yang boleh ditetapkan pusat untuk Moov AI?",
              "fr": "Combien de questions suggérées le centre peut-il placer pour Moov AI ?",
              "es": "¿Cuántas preguntas sugeridas puede poner el centro para Moov AI?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "3",
                  "en": "3",
                  "zh": "3",
                  "th": "3",
                  "id": "3",
                  "ms": "3",
                  "fr": "3",
                  "es": "3"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "5",
                  "en": "5",
                  "zh": "5",
                  "th": "5",
                  "id": "5",
                  "ms": "5",
                  "fr": "5",
                  "es": "5"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "10",
                  "en": "10",
                  "zh": "10",
                  "th": "10",
                  "id": "10",
                  "ms": "10",
                  "fr": "10",
                  "es": "10"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Không giới hạn",
                  "en": "Unlimited",
                  "zh": "不限",
                  "th": "ไม่จำกัด",
                  "id": "Tidak terbatas",
                  "ms": "Tidak terhad",
                  "fr": "Illimité",
                  "es": "Ilimitado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chọn đúng những câu khách hay hỏi nhất thì tỉ lệ khách mở lời tăng rõ.",
              "en": "Pick the questions people ask most and the rate at which visitors open a conversation rises noticeably.",
              "zh": "选对访客最常问的问题，访客主动开口的比例会明显提升。",
              "th": "เลือกคำถามที่ลูกค้าถามบ่อยที่สุดให้ตรง อัตราที่ลูกค้าเปิดบทสนทนาจะเพิ่มขึ้นชัดเจน",
              "id": "Pilih pertanyaan yang paling sering ditanyakan dan tingkat pengunjung memulai percakapan akan naik jelas.",
              "ms": "Pilih soalan yang paling kerap ditanya dan kadar pelawat memulakan perbualan akan meningkat dengan ketara.",
              "fr": "Choisir les bonnes questions que les clients posent le plus souvent augmentera le nombre d’ouvrir.",
              "es": "Elegir las preguntas adecuadas que los clientes hacen con más frecuencia aumentará la frecuencia con la que abren la boca."
            }
          },
          {
            "question": {
              "vi": "Việc nên làm định kỳ với Moov AI là gì?",
              "en": "What should you do regularly with Moov AI?",
              "zh": "对 Moov AI 应该定期做什么？",
              "th": "สิ่งที่ควรทำเป็นประจำกับ Moov AI คืออะไร?",
              "id": "Apa yang sebaiknya dilakukan secara berkala dengan Moov AI?",
              "ms": "Apakah yang patut dibuat secara berkala dengan Moov AI?",
              "fr": "Que devrais-je faire de façon récurrente avec Moov AI ?",
              "es": "¿Qué debería hacer de forma recurrente con Moov AI?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Xoá lịch sử chat cho nhẹ hệ thống",
                  "en": "Delete chat history to lighten the system",
                  "zh": "删除聊天记录以减轻系统负担",
                  "th": "ลบประวัติแชทเพื่อลดภาระระบบ",
                  "id": "Menghapus riwayat chat agar sistem lebih ringan",
                  "ms": "Padam sejarah sembang untuk meringankan sistem",
                  "fr": "Supprime légèrement l’historique des discussions du système",
                  "es": "Elimina el historial de chat del sistema de forma ligera"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đọc lịch sử chat, thấy câu trả lời sai thì bổ sung thông tin trung tâm",
                  "en": "Read the chat history, and add to the center's information whenever it answers wrong",
                  "zh": "阅读聊天记录，发现答错就补充进中心信息",
                  "th": "อ่านประวัติแชท เจอคำตอบผิดก็เพิ่มข้อมูลศูนย์กลาง",
                  "id": "Membaca riwayat chat, dan menambahkan info pusat setiap kali jawabannya salah",
                  "ms": "Baca sejarah sembang, tambah maklumat pusat setiap kali jawapannya salah",
                  "fr": "Lire l’historique du chat, voir la mauvaise réponse, ajouter l’information centrale",
                  "es": "Lee el historial de chat, ve la respuesta incorrecta, añade la información central"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Đổi câu hỏi gợi ý mỗi tuần",
                  "en": "Change the suggested questions every week",
                  "zh": "每周更换建议问题",
                  "th": "เปลี่ยนคำถามแนะนำทุกสัปดาห์",
                  "id": "Mengganti pertanyaan saran setiap minggu",
                  "ms": "Tukar soalan cadangan setiap minggu",
                  "fr": "Changez la question suggérée chaque semaine",
                  "es": "Cambia la pregunta sugerida cada semana"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Tắt trợ lý ngoài giờ hành chính",
                  "en": "Turn off the assistant outside business hours",
                  "zh": "在非营业时间关闭助手",
                  "th": "ปิดผู้ช่วยนอกเวลาทำการ",
                  "id": "Mematikan asisten di luar jam kerja",
                  "ms": "Matikan pembantu di luar waktu operasi",
                  "fr": "Éteignez l’assistant en dehors des heures de bureau",
                  "es": "Apaga el asistente fuera del horario de oficina"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Bổ sung thông tin là cách duy nhất để trợ lý khá lên.",
              "en": "Adding information is the only way the assistant gets better.",
              "zh": "补充信息是让助手变聪明的唯一方法。",
              "th": "การเพิ่มข้อมูลเป็นวิธีเดียวที่จะทำให้ผู้ช่วยฉลาดขึ้น",
              "id": "Menambahkan informasi adalah satu-satunya cara membuat asisten menjadi lebih baik.",
              "ms": "Menambah maklumat ialah satu-satunya cara menjadikan pembantu lebih baik.",
              "fr": "Ajouter des informations est la seule façon pour l’assistant de s’améliorer.",
              "es": "Añadir información es la única forma de que el asistente mejore."
            }
          },
          {
            "question": {
              "vi": "Sau khi bấm gửi thông báo, có thu hồi được không?",
              "en": "After clicking send on a notification, can it be recalled?",
              "zh": "点击发送通知后，能撤回吗？",
              "th": "หลังจากกดส่งการแจ้งเตือนแล้ว เรียกคืนได้หรือไม่?",
              "id": "Setelah mengklik kirim pada notifikasi, bisakah ditarik kembali?",
              "ms": "Selepas menekan hantar pemberitahuan, bolehkah ia ditarik balik?",
              "fr": "Après avoir cliqué sur envoyer une notification, peut-elle être révoquée ?",
              "es": "Después de hacer clic en enviar notificación, ¿se puede revocar?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Được, trong vòng 5 phút",
                  "en": "Yes, within 5 minutes",
                  "zh": "能，5 分钟内可以",
                  "th": "ได้ ภายใน 5 นาที",
                  "id": "Bisa, dalam 5 menit",
                  "ms": "Boleh, dalam masa 5 minit",
                  "fr": "Oui, en moins de 5 minutes",
                  "es": "Sí, en menos de 5 minutos"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Được, nếu người nhận chưa mở",
                  "en": "Yes, if the recipient has not opened it yet",
                  "zh": "能，只要接收人还没打开",
                  "th": "ได้ หากผู้รับยังไม่ได้เปิด",
                  "id": "Bisa, jika penerima belum membukanya",
                  "ms": "Boleh, jika penerima belum membukanya",
                  "fr": "Oui, si le destinataire ne l’a pas ouvert",
                  "es": "Sí, si el destinatario no lo ha abierto"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Không thu hồi được",
                  "en": "It cannot be recalled",
                  "zh": "无法撤回",
                  "th": "เรียกคืนไม่ได้",
                  "id": "Tidak bisa ditarik kembali",
                  "ms": "Tidak boleh ditarik balik",
                  "fr": "Irrévocable",
                  "es": "Irrevocable"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Được, nhưng phải nhờ MoovPark",
                  "en": "Yes, but only through MoovPark",
                  "zh": "能，但需要联系 MoovPark",
                  "th": "ได้ แต่ต้องขอความช่วยเหลือจาก MoovPark",
                  "id": "Bisa, tapi harus lewat MoovPark",
                  "ms": "Boleh, tetapi mesti melalui MoovPark",
                  "fr": "D’accord, mais tu dois demander à MoovPark",
                  "es": "Vale, pero tienes que preguntar a MoovPark"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Vì vậy phải đọc lại tiêu đề và kiểm tra danh sách lớp trước khi gửi.",
              "en": "That is why you must reread the title and check the class list before sending.",
              "zh": "所以发送前必须重读标题并核对班级名单。",
              "th": "ด้วยเหตุนี้จึงต้องอ่านหัวข้อซ้ำและตรวจสอบรายการชั้นเรียนก่อนส่ง",
              "id": "Karena itu harus membaca ulang judul dan memeriksa daftar kelas sebelum mengirim.",
              "ms": "Itulah sebabnya perlu membaca semula tajuk dan menyemak senarai kelas sebelum menghantar.",
              "fr": "Par conséquent, le titre doit être relu et vérifier la liste des cours avant de soumettre.",
              "es": "Por lo tanto, el título debe ser revisado y revisar la lista de clases antes de enviarlo."
            }
          },
          {
            "question": {
              "vi": "Banner của trung tâm hiển thị ở đâu?",
              "en": "Where does a center's banner display?",
              "zh": "中心的 Banner 显示在哪里？",
              "th": "แบนเนอร์ของศูนย์กลางแสดงที่ไหน?",
              "id": "Di mana banner pusat ditampilkan?",
              "ms": "Di mana sepanduk pusat dipaparkan?",
              "fr": "Où apparaît la bannière du hub ?",
              "es": "¿Dónde aparece el banner del hub?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Trên trang chủ moovpark.com",
                  "en": "On the moovpark.com homepage",
                  "zh": "moovpark.com 首页",
                  "th": "หน้าแรกของ moovpark.com",
                  "id": "Di halaman utama moovpark.com",
                  "ms": "Pada halaman utama moovpark.com",
                  "fr": "Sur la page d’accueil moovpark.com",
                  "es": "En la página principal de moovpark.com"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Trong ứng dụng của phụ huynh",
                  "en": "Inside the parent app",
                  "zh": "家长端 App 里",
                  "th": "ในแอปของผู้ปกครอง",
                  "id": "Di dalam aplikasi orang tua",
                  "ms": "Dalam aplikasi ibu bapa",
                  "fr": "Dans l’application parentale",
                  "es": "En la aplicación principal"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Trên kênh tuyển dụng",
                  "en": "On the hiring channel",
                  "zh": "招聘渠道上",
                  "th": "บนช่องทางการสรรหาบุคลากร",
                  "id": "Di kanal perekrutan",
                  "ms": "Pada saluran pengambilan pekerja",
                  "fr": "Sur la chaîne de recrutement",
                  "es": "En el canal de reclutamiento"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Trong trang quản trị của nhân viên",
                  "en": "In the staff admin page",
                  "zh": "员工管理页面里",
                  "th": "ในหน้าจัดการของพนักงาน",
                  "id": "Di halaman admin staf",
                  "ms": "Dalam halaman pentadbiran kakitangan",
                  "fr": "Dans l’administration du personnel",
                  "es": "En la administración de personal"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Đây là kênh vào thẳng màn hình khách hàng hiện tại, nên đừng dùng cho tin vụn.",
              "en": "This is a channel straight into the screen of current customers, so do not use it for minor updates.",
              "zh": "这是直接触达现有客户屏幕的渠道，所以不要用来放琐碎信息。",
              "th": "นี่คือช่องทางที่เข้าตรงหน้าจอลูกค้าปัจจุบัน จึงอย่าใช้กับข่าวสารเล็กๆ น้อยๆ",
              "id": "Ini kanal yang langsung masuk ke layar pelanggan yang sudah ada, jadi jangan pakai untuk info sepele.",
              "ms": "Ini saluran yang terus masuk ke skrin pelanggan sedia ada, jadi jangan gunakan untuk berita remeh.",
              "fr": "C’est un canal qui va directement à l’écran du client actuel, donc ne l’utilisez pas pour des informations inutiles.",
              "es": "Este es un canal que va directamente a la pantalla del cliente actual, así que no lo uses para noticias de desecho."
            }
          }
        ]
      }
    },
    {
      "slug": "root-events-scan-trials",
      "title": {
        "vi": "Sự kiện, quét cổng và lớp học thử",
        "en": "Events, gate scanning, and trial classes",
        "zh": "活动、闸机扫码与试听课",
        "th": "กิจกรรม การสแกนประตู และคลาสทดลอง",
        "id": "Acara, pemindaian gerbang, dan kelas percobaan",
        "ms": "Acara, pengimbasan pintu dan kelas percubaan",
        "fr": "Événements, scan des portiques et cours d’essai",
        "es": "Eventos, escaneo de accesos y clases de prueba"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "root-events-scan-trials",
          "title": {
            "vi": "Vận hành sự kiện, quét cổng và chuyển lớp học thử",
            "en": "Run events, gate scanning, and convert trial classes",
            "zh": "运营活动、闸机扫码并转化试听课",
            "th": "ดำเนินกิจกรรม สแกนประตู และแปลงคลาสทดลอง",
            "id": "Menjalankan acara, pemindaian gerbang, dan konversi kelas percobaan",
            "ms": "Menjalankan acara, pengimbasan pintu dan penukaran kelas percubaan",
            "fr": "Gérer les événements, le scan et convertir les cours d’essai",
            "es": "Gestionar eventos, escaneo y convertir clases de prueba"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Vận hành sự kiện, quét cổng và chuyển lớp học thử\n\nSự kiện cần website đang bật; khách đăng ký từ trang công khai và đơn đổ về Hộp tin nhắn. Quét cổng chỉ có ở cây COMPLEX. Lớp học thử nằm ở /admin/trials và phải được chuyển thành đăng ký chính thức khi phụ huynh đồng ý.\n\n### Quy trình thao tác\n- Tạo sự kiện, đặt sức chứa và kiểm đơn đăng ký trước ngày diễn ra.\n- Tại cổng, quét MoovPass và đọc lý do từ chối trước khi cho khách qua.\n- Kết thúc học thử, ghi kết quả và tạo đăng ký hoặc đóng lead kèm lý do.\n\n### Lỗi cần tránh\n- Đừng bán vé sự kiện khi website chưa xuất bản hoặc chưa bật đăng ký.\n- Đừng cho qua cổng chỉ vì khách nói đã mua; luôn kiểm trạng thái quét.",
            "en": "## Run events, gate scanning, and convert trial classes\n\nEvents require an active website; guests register from the public page and requests arrive in Inbox. Gate scanning exists only in the COMPLEX tree. Trial classes live at /admin/trials and must be converted to a formal registration when the parent agrees.\n\n### Procedure\n- Create the event, set capacity, and review registrations before the event date.\n- At the gate, scan MoovPass and read the rejection reason before admitting a guest.\n- After a trial, record the result and create a registration or close the lead with a reason.\n\n### Avoid\n- Do not sell event tickets while the website is unpublished or registration is off.\n- Do not admit a guest just because they say they paid; always check the scan status.",
            "zh": "## 运营活动、闸机扫码并转化试听课\n\n活动需要已启用的网站；访客从公开页报名，申请进入收件箱。闸机扫码仅限 COMPLEX 树。试听课在 /admin/trials，家长同意后必须转为正式报名。\n\n### 操作步骤\n- 创建活动、设置容量，并在活动前检查报名。\n- 在闸机扫描 MoovPass，先读拒绝原因再放行。\n- 试听结束后记录结果，并创建报名或带原因关闭线索。\n\n### 常见错误\n- 网站未发布或未开启报名时不要卖活动票。\n- 不要仅凭客户说已购买就放行，必须看扫码状态。",
            "th": "## ดำเนินกิจกรรม สแกนประตู และแปลงคลาสทดลอง\n\nกิจกรรมต้องเปิดเว็บไซต์ แขกลงทะเบียนจากหน้าสาธารณะและคำขอเข้าสู่ Inbox การสแกนประตูมีเฉพาะ COMPLEX คลาสทดลองอยู่ที่ /admin/trials และต้องแปลงเป็นการลงทะเบียนจริงเมื่อผู้ปกครองตกลง\n\n### ขั้นตอนการใช้งาน\n- สร้างกิจกรรม กำหนดความจุ และตรวจการลงทะเบียนก่อนวันงาน\n- ที่ประตู สแกน MoovPass และอ่านเหตุผลที่ถูกปฏิเสธก่อนให้เข้า\n- หลังทดลองเรียน บันทึกผลและสร้างการลงทะเบียนหรือปิดลีดพร้อมเหตุผล\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าขายตั๋วกิจกรรมเมื่อเว็บไซต์ยังไม่เผยแพร่หรือยังไม่เปิดลงทะเบียน\n- อย่าให้เข้าประตูเพียงเพราะลูกค้าบอกว่าซื้อแล้ว ต้องตรวจสถานะการสแกน",
            "id": "## Menjalankan acara, pemindaian gerbang, dan konversi kelas percobaan\n\nAcara memerlukan website aktif; tamu mendaftar dari halaman publik dan permintaan masuk ke Inbox. Pemindaian gerbang hanya ada di pohon COMPLEX. Kelas percobaan ada di /admin/trials dan harus dikonversi menjadi pendaftaran resmi saat orang tua setuju.\n\n### Alur kerja\n- Buat acara, tetapkan kapasitas, dan tinjau pendaftaran sebelum hari acara.\n- Di gerbang, pindai MoovPass dan baca alasan penolakan sebelum mengizinkan masuk.\n- Setelah percobaan, catat hasil dan buat pendaftaran atau tutup lead dengan alasan.\n\n### Kesalahan umum\n- Jangan jual tiket acara saat website belum terbit atau pendaftaran mati.\n- Jangan izinkan masuk hanya karena pelanggan bilang sudah membeli; selalu cek status pindai.",
            "ms": "## Menjalankan acara, pengimbasan pintu dan penukaran kelas percubaan\n\nAcara memerlukan laman web aktif; tetamu mendaftar dari halaman awam dan permintaan masuk ke Inbox. Pengimbasan pintu hanya ada dalam pokok COMPLEX. Kelas percubaan di /admin/trials dan mesti ditukar kepada pendaftaran rasmi apabila ibu bapa bersetuju.\n\n### Langkah kerja\n- Cipta acara, tetapkan kapasiti dan semak pendaftaran sebelum hari acara.\n- Di pintu, imbas MoovPass dan baca sebab penolakan sebelum membenarkan masuk.\n- Selepas percubaan, catat hasil dan cipta pendaftaran atau tutup petunjuk dengan sebab.\n\n### Kesilapan biasa\n- Jangan jual tiket acara semasa laman web belum terbit atau pendaftaran dimatikan.\n- Jangan benarkan masuk hanya kerana tetamu kata sudah beli; sentiasa semak status imbasan.",
            "fr": "## Gérer les événements, le scan et convertir les cours d’essai\n\nLes événements nécessitent un site actif ; les invités s’inscrivent depuis la page publique et les demandes arrivent dans Inbox. Le scan des portiques n’existe que dans l’arbre COMPLEX. Les cours d’essai sont sur /admin/trials et doivent être convertis en inscription officielle.\n\n### Procédure\n- Créez l’événement, fixez la capacité et vérifiez les inscriptions avant la date.\n- Au portique, scannez MoovPass et lisez le motif de refus avant de laisser passer.\n- Après l’essai, consignez le résultat et créez une inscription ou clôturez le prospect avec un motif.\n\n### Erreurs à éviter\n- Ne vendez pas de billets tant que le site n’est pas publié ou l’inscription désactivée.\n- Ne laissez pas entrer sur simple déclaration ; vérifiez toujours le statut du scan.",
            "es": "## Gestionar eventos, escaneo y convertir clases de prueba\n\nLos eventos requieren web activo; los invitados se inscriben desde la página pública y las solicitudes llegan a Inbox. El escaneo de accesos solo existe en COMPLEX. Las clases de prueba están en /admin/trials y deben convertirse en inscripción formal.\n\n### Procedimiento\n- Cree el evento, fije el aforo y revise las inscripciones antes de la fecha.\n- En el acceso, escanee MoovPass y lea el motivo de rechazo antes de permitir el paso.\n- Tras la prueba, registre el resultado y cree la inscripción o cierre el lead con motivo.\n\n### Errores a evitar\n- No venda entradas si la web no está publicada o la inscripción está desactivada.\n- No permita el paso solo porque el invitado dice que pagó; verifique el escaneo."
          },
          "practicePath": "/admin/events",
          "practiceLabel": {
            "vi": "Mở sự kiện",
            "en": "Open events",
            "zh": "打开活动",
            "th": "เปิดกิจกรรม",
            "id": "Buka acara",
            "ms": "Buka acara",
            "fr": "Ouvrir les événements",
            "es": "Abrir eventos"
          },
          "durationSec": 330,
          "accessPolicy": "INHERIT_COURSE"
        }
      ]
    },
    {
      "slug": "reports-certificates-and-reviews",
      "title": {
        "vi": "Báo cáo, chứng chỉ và đánh giá",
        "en": "Reports, certificates, and reviews",
        "zh": "报告、证书与评价",
        "th": "รายงาน ใบรับรอง และรีวิว",
        "id": "Laporan, sertifikat, dan ulasan",
        "ms": "Laporan, sijil dan ulasan",
        "fr": "Rapports, certifications et évaluations",
        "es": "Informes, certificaciones y evaluaciones"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "reports-certificates-and-reviews",
          "title": {
            "vi": "Dựng mẫu báo cáo học tập",
            "en": "Building the progress report template",
            "zh": "搭建学习报告模板",
            "th": "การสร้างแม่แบบรายงานผลการเรียน",
            "id": "Membangun templat laporan belajar",
            "ms": "Membina templat laporan pembelajaran",
            "fr": "Créer un modèle de rapport d’apprentissage",
            "es": "Crear una plantilla de informe de aprendizaje"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Dựng mẫu báo cáo học tập\n\n### Dựng mẫu báo cáo học tập\n\nMẫu báo cáo giúp giáo viên và học vụ ghi nhận tiến bộ học viên theo cùng một cấu trúc. Nếu mỗi người viết một kiểu, phụ huynh sẽ khó hiểu con đang tiến bộ ở đâu và cần hỗ trợ gì tiếp theo.\n\nỞ màn Báo cáo, trung tâm có thể quản lý mẫu hoặc báo cáo học tập tuỳ cấu hình. Một mẫu tốt nên có các phần dễ điền: nhận xét chung, kỹ năng đã đạt, điểm cần cải thiện, đề xuất luyện tập và ghi chú cho phụ huynh.\n\nMột mẫu báo cáo dùng được thường có khoảng tám đến mười tiêu chí: đủ để phụ huynh thấy bức tranh, chưa đủ nhiều để giáo viên ngại điền. Tiêu chí nên viết thành thứ quan sát được, ví dụ hoàn thành bài tập về nhà, thay vì lời khen chung chung như học tốt. Phép thử đơn giản: hai giáo viên khác nhau chấm cùng một học viên phải ra kết quả giống nhau.\n\n#### Khi nào dùng bài này\n\nDùng khi trung tâm muốn chuẩn hoá báo cáo cuối buổi, cuối tháng hoặc cuối khoá.\n\n#### Quy trình thao tác\n\n- Mở Báo cáo.\n- Mở danh sách mẫu hoặc báo cáo hiện có.\n- Kiểm tên mẫu, trạng thái xuất bản và nội dung từng phần.\n- Tạo hoặc chỉnh mẫu theo ngôn ngữ phụ huynh dễ hiểu.\n- Cho giáo viên/học vụ dùng thử trước khi áp dụng rộng.\n\n#### Lỗi cần tránh\n\nĐừng tạo mẫu quá dài khiến giáo viên ngại điền. Mẫu tốt là mẫu đủ rõ, dễ dùng và giúp phụ huynh hiểu được hành động tiếp theo.\n\n### Chứng chỉ cuối khoá\n\nChứng chỉ là xác nhận chính thức của trung tâm, nên cần được quản lý ở tầng gốc để giữ đúng logo, mẫu, ngôn ngữ và điều kiện hoàn thành. Trước khi cấp chứng chỉ, cần kiểm đúng học viên, khoá học, lớp, ngày hoàn thành và trạng thái học tập.\n\nChi nhánh có thể vận hành lớp, nhưng chứng chỉ đại diện cho uy tín toàn trung tâm. Vì vậy nếu chi nhánh cần cấp chứng chỉ mà không có quyền, chủ trung tâm hoặc học vụ nên kiểm và cấp theo mẫu chuẩn.\n\nMặc định an toàn là trung tâm quản lý mẫu chứng chỉ chung, chỉ chi nhánh nào được cấp quyền riêng mới tự quản mẫu của mình. Quyền cấp và thu hồi chứng chỉ tách khỏi quyền quản lý mẫu: chi nhánh chỉ có quyền cấp thì cấp và thu hồi được trong phạm vi mình, đọc và dùng được mẫu có sẵn, nhưng không tạo, sửa hay xoá mẫu. Trước khi cấp hàng loạt cho cả lớp, hãy xuất thử một bản cho học viên có tên dài và nhiều dấu, vì lỗi tràn chữ và mất dấu chỉ lộ ra ở trường hợp đó. Phụ huynh nhận chứng chỉ bằng cách tải PDF trực tiếp trong ứng dụng, trung tâm không phải gửi email từng người.\n\n#### Khi nào dùng bài này\n\nDùng khi học viên hoàn thành khoá, phụ huynh yêu cầu chứng chỉ hoặc trung tâm cần kiểm mẫu chứng chỉ trước khi phát hành.\n\n#### Quy trình thao tác\n\n- Mở Chứng chỉ.\n- Tìm học viên hoặc chứng chỉ cần kiểm.\n- Kiểm khoá học, ngày hoàn thành, mẫu chứng chỉ và ngôn ngữ.\n- Chỉ cấp khi điều kiện học tập đã đủ.\n- Lưu lại lịch sử để sau này tra cứu.\n\n#### Lỗi cần tránh\n\nĐừng cấp chứng chỉ chỉ vì phụ huynh hỏi gấp. Một chứng chỉ sai thường khó sửa hơn việc giải thích chậm vài giờ.\n\n### Đọc đánh giá và phản hồi\n\nĐánh giá không chỉ là điểm sao. Nội dung phản hồi cho biết chi nhánh nào đang làm tốt, phần nào phụ huynh chưa hài lòng và vấn đề nên chuyển cho bộ phận nào xử lý. Chủ trung tâm nên đọc phản hồi theo hướng cải thiện vận hành, không chỉ xem điểm cao hay thấp.\n\nMột phản hồi có thể liên quan đến lễ tân, học vụ, giáo viên, kế toán hoặc cơ sở vật chất. Nếu chỉ bấm đã xem mà không phân loại, vấn đề dễ lặp lại ở nhiều lớp hoặc nhiều chi nhánh.\n\nĐánh giá thấp nên được xử lý trong vòng bốn mươi tám giờ. Để lâu hơn thì phụ huynh đã kể cho người khác nghe trước khi trung tâm kịp trả lời. Và khi cùng một ý kiến lặp lại ở nhiều chi nhánh khác nhau, đó không còn là chuyện của một nhân viên: đó là vấn đề quy trình của cả chuỗi, nên sửa bằng tài liệu đào tạo nội bộ chứ không bằng cách nhắc riêng từng người.\n\n#### Khi nào dùng bài này\n\nDùng hằng tuần hoặc sau sự kiện/khoá học để xem phụ huynh và học viên đang phản hồi gì.\n\n#### Quy trình thao tác\n\n- Mở Đánh giá.\n- Lọc theo thời gian hoặc chi nhánh nếu có.\n- Mở một phản hồi để đọc nội dung cụ thể.\n- Xác định bộ phận cần xử lý.\n- Ghi chú hoặc giao việc để theo dõi lại.\n\n#### Lỗi cần tránh\n\nĐừng chỉ nhìn điểm số trung bình. Một phản hồi chi tiết có thể chỉ ra lỗi vận hành mà màn Tổng quan không thể hiện ngay.",
            "en": "## Building the progress report template\n\n### Building the progress report template\n\nYou build the **template** once: the assessment sections, the criteria within each section, the center's logo and colors. Teachers at every branch just fill it in per student.\n\nThis split exists so every report that goes out looks like it came from the same brand, instead of each location having its own presentation style.\n\n#### How to set criteria that actually work\n\n- A criterion must be observable in class. \"Diligent\" gets scored differently by every person; \"completed homework\" gets the same result no matter who scores it.\n- Do not exceed 8–10 criteria. Any longer and teachers rush through scoring, and parents will not read all of it either.\n- Leave room for a free-text comment — that is the section parents read most closely.\n\n#### How parents receive the report\n\nThey can view it right in the app and download a PDF. The PDF is built from your own template, so a wrong logo or color in the template is wrong on every report issued at every branch.\n\n### The course-completion certificate\n\nCertificates use the center's own template: background, logo, signature, seal. The system automatically fills in the student's name, class name, course name, and issue date, then exports a PDF.\n\nSince the variable part is filled in by the system, do not design a template with anyone's name baked into the background image — you would have to redo the image every time the person changes.\n\n#### The certificate is the center's credential\n\nThe template is anchored at the root center, not at each individual branch. The logo, director's signature, and seal belong to the shared brand — so you build one template and the whole chain uses it.\n\nBranch permission is split in two:\n\n- **Issue certificates** — issue or revoke certificates for students/classes within the branch's own scope.\n- **Manage certificate templates** — create, edit, or delete the branch's own template.\n\nYou should grant only the first permission in day-to-day operation. Only open template management when a branch is genuinely allowed to design its own credential; otherwise it can still read and use the root-supplied template but cannot edit it.\n\n#### Check before issuing in bulk\n\n1. Export a test copy for a student with a long, diacritic-heavy name.\n2. See whether the name overflows the frame, or the diacritics get cut off.\n3. Adjust the template before issuing to the whole class.\n\n#### Where parents get it\n\nIn the app, downloaded as a PDF directly. No need for you to send the file over chat.\n\nCertificates depend on the subscription plan; the Trial plan does not have them enabled.\n\n### Reading reviews and feedback\n\nRead reviews together with that same class's attendance rate. A low-scoring class that also has a high absence rate almost certainly has a problem with the class itself, not with one difficult parent.\n\n#### The rhythm worth keeping\n\n- Skim new reviews across the whole chain every week.\n- A low review means asking the branch to call back within 48 hours — call late, and the parent has already told someone else.\n- The same complaint recurring across *multiple different branches* is a chainwide process problem, not one teacher's issue. Fix it with internal training material, not by reminding people one at a time.\n\n#### Good reviews have a job too\n\nA good review is source material for sales pitches and marketing. Ask the parent one question about whether they consent to being quoted, then reuse it.",
            "zh": "## 搭建学习报告模板\n\n### 搭建学习报告模板\n\n你搭建一次**模板**：评价部分、每个部分下的评分标准、中心的 logo 和配色。每家分校的教师只需按这个模板逐个学员填写。\n\n这样拆分是为了让每一份发出的报告看起来都出自同一个品牌，而不是每个校区各有各的排版风格。\n\n#### 怎么设定评分标准才好用\n\n- 标准必须是课堂里能观察到的。\"认真\"每个人评分标准都不一样；\"完成家庭作业\"不管谁评，结果都是一致的。\n- 标准不要超过 8–10 项。太多了老师会草草打分，家长也不会全部看完。\n- 留一段自由评语——这是家长读得最仔细的部分。\n\n#### 家长怎么拿到报告\n\n在 App 里直接查看，也能下载 PDF。PDF 是从你的模板生成的，所以模板里的 logo 或配色如果有误，所有分校发出的每一份都会跟着错。\n\n#### 快速检查\n\n- 打开 打开\"报表\"页面。\n- 将「搭建学习报告模板」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/reports`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 结课证书\n\n证书使用中心自己的模板：背景、logo、签名、印章。系统自动填入学员姓名、班级名、课程名和颁发日期，然后导出 PDF。\n\n因为可变部分是系统自动填的，不要在背景图里预先设计好某个人的名字——一旦换人，你又得重新做一次图。\n\n#### 证书是中心的凭证\n\n模板归属于总部，而不是各个分校。logo、负责人签名和印章都属于统一品牌——所以你只需搭建一个模板，整条连锁一起用。\n\n分校的权限拆成两块：\n\n- **颁发证书**——在分校自身范围内为学员/班级颁发或撤销证书。\n- **管理证书模板**——创建、编辑或删除分校自己的模板。\n\n日常运营中，建议只授予第一项权限。只有分校确实被允许自行设计凭证时，才开放模板管理；否则分校仍能读取并使用总部提供的模板，但不能修改。\n\n#### 批量颁发前先检查\n\n1. 为一个姓名较长、带声调符号的学员先导出一份试样。\n2. 查看姓名是否超出边框，声调符号是否被截断。\n3. 调整模板，然后再颁发给整个班级。\n\n#### 家长在哪里领取\n\n在 App 里直接下载 PDF。不需要你通过消息发送文件。\n\n证书取决于订阅套餐，Trial 套餐尚未开放。\n\n#### 快速检查\n\n- 打开 打开\"证书\"页面。\n- 将「结课证书」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/certificates`；请在该页面检查痕迹，不要用外部文件替代。\n\n### 解读评价与反馈\n\n要把评价和同一个班的出勤率放在一起看。一个评分低、缺勤率又高的班，问题几乎可以确定出在班级本身，而不是某个挑剔的家长。\n\n#### 应该保持的节奏\n\n- 每周浏览一遍整条连锁的新评价。\n- 收到差评就要求分校在 48 小时内回电——回得晚，家长早已跟别人说过了。\n- 同样的意见在*多个不同分校*反复出现，那就是整条连锁的流程问题，不是某一位老师的事。要用内部培训资料来纠正，而不是逐个提醒。\n\n#### 好评也有用武之地\n\n好评是做营销和推荐话术的素材来源。问家长一句是否同意被引用，然后再拿来用。\n\n#### 快速检查\n\n- 打开 打开\"评价\"页面。\n- 将「解读评价与反馈」与 MoovPark 中当前显示的数据核对。\n- 如果事项超出角色范围，请留下简短备注并转给正确负责人。\n\n运营备注: 本课练习路径是 `/admin/reviews`；请在该页面检查痕迹，不要用外部文件替代。",
            "th": "## การสร้างแม่แบบรายงานผลการเรียน\n\n### การสร้างแม่แบบรายงานผลการเรียน\n\nคุณสร้าง **แม่แบบ** ครั้งเดียว: ส่วนการประเมิน เกณฑ์ในแต่ละส่วน โลโก้และสีของศูนย์กลาง ครูในทุกสาขาเพียงกรอกตามแม่แบบนั้นให้นักเรียนแต่ละคน\n\nแยกแบบนี้เพื่อให้รายงานที่ออกไปทุกฉบับดูเป็นแบรนด์เดียวกัน แทนที่แต่ละสาขาจะมีสไตล์การนำเสนอของตัวเอง\n\n#### กำหนดเกณฑ์อย่างไรให้ใช้ได้จริง\n\n- เกณฑ์ต้องสังเกตได้ในห้องเรียน \"ขยัน\" แต่ละคนให้คะแนนไม่เหมือนกัน \"ทำการบ้านเสร็จ\" ใครให้คะแนนก็ได้ผลเหมือนกัน\n- อย่าเกิน 8–10 เกณฑ์ ถ้ายาวกว่านั้นครูจะให้คะแนนแบบขอไปที และผู้ปกครองก็ไม่อ่านหมดเช่นกัน\n- เว้นส่วนความเห็นแบบอิสระไว้ — นั่นคือส่วนที่ผู้ปกครองอ่านละเอียดที่สุด\n\n#### ผู้ปกครองรับรายงานอย่างไร\n\nดูได้ทันทีในแอปและดาวน์โหลดเป็น PDF ได้ ไฟล์ PDF สร้างจากแม่แบบของคุณเอง ดังนั้นหากโลโก้หรือสีในแม่แบบผิด ก็จะผิดในทุกฉบับที่ออกจากทุกสาขา\n\n### ใบรับรองจบหลักสูตร\n\nใบรับรองใช้แม่แบบของศูนย์กลางเอง: พื้นหลัง โลโก้ ลายเซ็น ตราประทับ ระบบจะกรอกชื่อนักเรียน ชื่อชั้นเรียน ชื่อคอร์ส และวันที่ออกให้อัตโนมัติ แล้วส่งออกเป็น PDF\n\nเนื่องจากส่วนที่แปรผันถูกกรอกโดยระบบ อย่าออกแบบแม่แบบที่มีชื่อใครฝังอยู่ในภาพพื้นหลัง — เพราะทุกครั้งที่เปลี่ยนคน คุณต้องทำภาพใหม่\n\n#### ใบรับรองคือเครดิตของศูนย์กลาง\n\nแม่แบบผูกอยู่กับศูนย์กลาง ไม่ใช่แต่ละสาขา โลโก้ ลายเซ็นผู้บริหาร และตราประทับเป็นของแบรนด์ร่วม — ดังนั้นคุณสร้างแม่แบบเดียว ทั้งเครือข่ายใช้ร่วมกัน\n\nสิทธิ์ของสาขาแยกเป็นสองส่วน:\n\n- **ออกใบรับรอง** — ออกหรือเพิกถอนใบรับรองให้นักเรียน/ชั้นเรียนในขอบเขตของสาขา\n- **จัดการแม่แบบใบรับรอง** — สร้าง แก้ไข หรือลบแม่แบบของสาขาเอง\n\nในการดำเนินงานประจำวัน ควรมอบสิทธิ์แรกเท่านั้น เปิดสิทธิ์การจัดการแม่แบบเฉพาะเมื่อสาขาได้รับอนุญาตจริงให้ออกแบบเครดิตของตัวเอง มิเช่นนั้นสาขาก็ยังอ่านและใช้แม่แบบที่ root ให้มาได้ แต่แก้ไขแม่แบบไม่ได้\n\n#### ตรวจสอบก่อนออกให้เป็นชุดใหญ่\n\n1. ส่งออกทดลองหนึ่งฉบับสำหรับนักเรียนที่มีชื่อยาวและมีวรรณยุกต์\n2. ดูว่าชื่อล้นกรอบหรือไม่ วรรณยุกต์ถูกตัดหรือไม่\n3. ปรับแม่แบบก่อน แล้วจึงออกให้ทั้งชั้นเรียน\n\n#### ผู้ปกครองรับที่ไหน\n\nในแอป ดาวน์โหลด PDF ได้โดยตรง ไม่ต้องให้คุณส่งไฟล์ผ่านข้อความ\n\nใบรับรองขึ้นอยู่กับแพ็กเกจสมาชิก แพ็กเกจ Trial ยังไม่เปิดใช้งาน\n\n### การอ่านรีวิวและความคิดเห็น\n\nอ่านรีวิวคู่กับอัตราการเข้าเรียนของชั้นเรียนเดียวกัน ชั้นเรียนที่คะแนนต่ำและอัตราขาดเรียนสูงด้วย ปัญหาแทบจะแน่นอนว่าอยู่ที่ชั้นเรียน ไม่ใช่ผู้ปกครองที่จู้จี้คนหนึ่ง\n\n#### จังหวะที่ควรรักษาไว้\n\n- เลื่อนดูรีวิวใหม่ของทั้งเครือข่ายทุกสัปดาห์\n- รีวิวต่ำต้องให้สาขาโทรกลับภายใน 48 ชั่วโมง — โทรช้าไป ผู้ปกครองก็บอกต่อคนอื่นไปแล้ว\n- ความเห็นเดิมที่เกิดซ้ำใน *หลายสาขาที่แตกต่างกัน* คือปัญหากระบวนการของทั้งเครือข่าย ไม่ใช่เรื่องของครูคนเดียว แก้ด้วยสื่อฝึกอบรมภายใน ไม่ใช่เตือนทีละคน\n\n#### รีวิวดีก็มีหน้าที่เช่นกัน\n\nรีวิวดีเป็นแหล่งเนื้อหาสำหรับการให้คำปรึกษาและการสื่อสารการตลาด ถามผู้ปกครองสักคำถามว่ายินยอมให้อ้างอิงหรือไม่ แล้วนำกลับมาใช้",
            "id": "## Membangun templat laporan belajar\n\n### Membangun templat laporan belajar\n\nAnda membangun **templat** sekali saja: bagian-bagian penilaian, kriteria di tiap bagian, logo dan warna pusat. Guru di setiap cabang tinggal mengisinya sesuai templat itu untuk masing-masing siswa.\n\nPemisahan ini dibuat supaya setiap laporan yang keluar terlihat berasal dari merek yang sama, bukan tiap lokasi punya gaya tampilannya sendiri.\n\n#### Cara menetapkan kriteria agar benar-benar berguna\n\n- Kriteria harus bisa diamati di kelas. \"Rajin\" dinilai berbeda oleh tiap orang; \"menyelesaikan PR\" hasilnya sama siapa pun yang menilai.\n- Jangan lebih dari 8–10 kriteria. Lebih dari itu guru akan buru-buru menilai, dan orang tua juga tidak membaca semuanya.\n- Sisakan ruang untuk komentar bebas — itu bagian yang paling teliti dibaca orang tua.\n\n#### Cara orang tua menerima laporan\n\nBisa dilihat langsung di aplikasi dan diunduh sebagai PDF. PDF-nya dibangun dari templat Anda sendiri, jadi logo atau warna yang salah di templat akan salah di setiap laporan yang diterbitkan di setiap cabang.\n\n### Sertifikat kelulusan kursus\n\nSertifikat memakai templat milik pusat sendiri: latar belakang, logo, tanda tangan, cap. Sistem otomatis mengisi nama siswa, nama kelas, nama kursus, dan tanggal terbit, lalu mengekspor PDF.\n\nKarena bagian yang berubah diisi sistem, jangan mendesain templat dengan nama seseorang tertanam di gambar latar belakang — setiap kali ganti orang, Anda harus membuat ulang gambarnya.\n\n#### Sertifikat adalah kredensial pusat\n\nTemplat tersimpan di kantor pusat, bukan di masing-masing cabang. Logo, tanda tangan direktur, dan cap adalah milik merek bersama — jadi Anda membangun satu templat, dipakai seluruh rantai.\n\nIzin cabang dipisah menjadi dua:\n\n- **Menerbitkan sertifikat** — menerbitkan atau mencabut sertifikat untuk siswa/kelas dalam cakupan cabang.\n- **Mengelola templat sertifikat** — membuat, mengedit, atau menghapus templat milik cabang sendiri.\n\nSebaiknya hanya berikan izin pertama dalam operasional sehari-hari. Buka izin pengelolaan templat hanya jika cabang memang diizinkan merancang kredensialnya sendiri; jika tidak, cabang tetap bisa membaca dan memakai templat yang disediakan root tapi tidak bisa mengeditnya.\n\n#### Periksa sebelum menerbitkan massal\n\n1. Ekspor satu contoh untuk siswa dengan nama panjang dan berdiakritik.\n2. Lihat apakah nama meluber dari bingkai, atau diakritiknya terpotong.\n3. Sesuaikan templat sebelum diterbitkan untuk seluruh kelas.\n\n#### Di mana orang tua mengambilnya\n\nDi aplikasi, unduh PDF langsung. Anda tidak perlu mengirim file lewat pesan.\n\nSertifikat tergantung paket langganan; paket Trial belum membukanya.\n\n### Membaca ulasan dan umpan balik\n\nBaca ulasan bersamaan dengan tingkat kehadiran kelas yang sama. Kelas dengan skor rendah dan tingkat absensi tinggi juga hampir pasti masalahnya ada di kelas itu sendiri, bukan pada satu orang tua yang rewel.\n\n#### Ritme yang perlu dijaga\n\n- Telusuri ulasan baru se-rantai setiap minggu.\n- Ulasan rendah berarti minta cabang menelepon balik dalam 48 jam — telat menelepon, orang tua sudah keburu bercerita ke orang lain.\n- Keluhan yang sama berulang di *beberapa cabang berbeda* adalah masalah proses se-rantai, bukan urusan satu guru. Perbaiki dengan materi pelatihan internal, bukan dengan mengingatkan orang satu per satu.\n\n#### Ulasan bagus juga ada gunanya\n\nUlasan bagus adalah bahan sumber untuk materi konsultasi dan pemasaran. Tanyakan satu pertanyaan ke orang tua apakah mereka setuju dikutip, lalu pakai lagi.",
            "ms": "## Membina templat laporan pembelajaran\n\n### Membina templat laporan pembelajaran\n\nAnda membina **templat** sekali sahaja: bahagian penilaian, kriteria dalam setiap bahagian, logo dan warna pusat. Guru di setiap cawangan hanya perlu mengisinya mengikut templat itu bagi setiap pelajar.\n\nPemisahan ini dibuat supaya setiap laporan yang dikeluarkan kelihatan berasal daripada jenama yang sama, bukannya setiap lokasi mempunyai gaya persembahan sendiri.\n\n#### Cara menetapkan kriteria supaya benar-benar berguna\n\n- Kriteria mesti dapat diperhatikan dalam kelas. \"Rajin\" dinilai berbeza oleh setiap orang; \"menyiapkan kerja rumah\" hasilnya sama tidak kira siapa yang menilai.\n- Jangan melebihi 8–10 kriteria. Lebih daripada itu guru akan menilai secara terburu-buru, dan ibu bapa juga tidak akan membaca semuanya.\n- Sisakan ruang untuk ulasan bebas — itu bahagian yang paling teliti dibaca ibu bapa.\n\n#### Cara ibu bapa menerima laporan\n\nBoleh dilihat terus dalam aplikasi dan dimuat turun sebagai PDF. PDF dibina daripada templat anda sendiri, jadi logo atau warna yang salah pada templat akan salah pada setiap laporan yang dikeluarkan di setiap cawangan.\n\n### Sijil penamatan kursus\n\nSijil menggunakan templat milik pusat sendiri: latar belakang, logo, tandatangan, cop. Sistem secara automatik mengisi nama pelajar, nama kelas, nama kursus, dan tarikh dikeluarkan, kemudian mengeksport PDF.\n\nKerana bahagian berubah diisi sistem, jangan reka templat dengan nama sesiapa terbenam dalam imej latar belakang — setiap kali menukar orang, anda perlu membuat semula imej itu.\n\n#### Sijil ialah kelayakan pusat\n\nTemplat berpaut kepada pusat, bukan setiap cawangan. Logo, tandatangan pengarah dan cop adalah milik jenama bersama — jadi anda bina satu templat, digunakan seluruh rantaian.\n\nKebenaran cawangan dipisahkan kepada dua:\n\n- **Mengeluarkan sijil** — mengeluarkan atau membatalkan sijil untuk pelajar/kelas dalam skop cawangan.\n- **Mengurus templat sijil** — mencipta, mengubah atau memadam templat milik cawangan sendiri.\n\nDalam operasi harian, sebaiknya berikan hanya kebenaran pertama. Buka kebenaran pengurusan templat hanya apabila cawangan benar-benar dibenarkan mereka bentuk kelayakan sendiri; jika tidak, cawangan tetap boleh membaca dan menggunakan templat yang disediakan root tetapi tidak boleh mengubahnya.\n\n#### Semak sebelum mengeluarkan secara pukal\n\n1. Eksport satu contoh untuk pelajar bernama panjang dan bertanda diakritik.\n2. Lihat sama ada nama melimpah keluar bingkai, atau tanda diakritik terpotong.\n3. Laraskan templat sebelum dikeluarkan untuk keseluruhan kelas.\n\n#### Di mana ibu bapa mendapatkannya\n\nDalam aplikasi, muat turun PDF terus. Anda tidak perlu menghantar fail melalui mesej.\n\nSijil bergantung kepada pakej langganan; pakej Trial belum dibuka.\n\n### Membaca ulasan dan maklum balas\n\nBaca ulasan bersama kadar kehadiran kelas yang sama. Kelas berskor rendah yang juga mempunyai kadar ketidakhadiran tinggi hampir pasti masalahnya ada pada kelas itu sendiri, bukan pada seorang ibu bapa yang cerewet.\n\n#### Rentak yang perlu dikekalkan\n\n- Imbas ulasan baharu seluruh rantaian setiap minggu.\n- Ulasan rendah bermaksud minta cawangan telefon semula dalam 48 jam — telefon lewat, ibu bapa sudah sempat bercerita kepada orang lain.\n- Aduan yang sama berulang di *beberapa cawangan berbeza* ialah masalah proses seluruh rantaian, bukan hal seorang guru. Betulkan dengan bahan latihan dalaman, bukan dengan mengingatkan seorang demi seorang.\n\n#### Ulasan baik juga ada gunanya\n\nUlasan baik ialah bahan sumber untuk khidmat nasihat dan pemasaran. Tanya ibu bapa satu soalan sama ada mereka bersetuju untuk dipetik, kemudian guna semula.",
            "fr": "## Créer un modèle de rapport d’apprentissage\n\n### Créer un modèle de rapport d’apprentissage\n\nLe modèle de rapport aide les enseignants et les universitaires à documenter les progrès des élèves dans la même structure. Si chaque personne rédige un formulaire, il sera difficile pour les parents de comprendre où progresse leur enfant et quel soutien sera nécessaire ensuite. \n\nDans l’écran des rapports, le centre peut gérer le modèle ou le rapport d’apprentissage selon la configuration. Un bon modèle doit comporter des sections faciles à remplir : commentaires généraux, compétences acquises, points d’amélioration, suggestions pratiques et notes pour les parents. \n\nUn modèle de rapport utilisable comporte généralement environ huit à dix critères : assez pour que les parents voient l’image, pas assez pour que les enseignants aient peur de compléter. Les critères doivent être rédigés en termes observables, comme faire les devoirs, plutôt que par des compliments génériques comme réussir. Le test est simple : deux enseignants différents qui notent le même élève doivent obtenir le même résultat. \n\n#### Quand utiliser cet article\n\nUtilisé lorsque le centre souhaite standardiser le rapport à la fin de la session, à la fin du mois ou à la fin du cours. \n\n#### Processus d’opération\n\n- Rapports ouverts. \n- Ouvrir une liste existante de modèles ou de rapports. \n- Vérifier le nom du modèle, le statut de publication et le contenu de la section. \n- Créer ou personnaliser des modèles dans un langage facile à comprendre pour les parents. \n- Offrir aux enseignants/universitaires une chance avant une adoption généralisée. \n\n#### Erreurs à éviter\n\nNe créez pas un modèle trop long que les enseignants ont peur de le remplir. Un bon modèle est un modèle suffisamment clair, facile à utiliser, et qui aide les parents à comprendre la prochaine étape. \n\n### Certificat final\n\nLe certificat est l’endossement officiel du centre, il doit donc être géré au niveau de base afin de conserver le bon logo, le modèle, la langue et les conditions de complétion. Avant de délivrer un certificat, il est nécessaire de vérifier les bons étudiants, cours, cours, dates de fin d’études et statut d’apprentissage. \n\nLa branche peut gérer la classe, mais le certificat représente le prestige de l’ensemble du centre. Par conséquent, si la succursale doit délivrer un certificat sans autorisation, le propriétaire du centre ou le personnel académique doit vérifier et délivrer selon le formulaire standard. \n\nLa règle par défaut est que le centre gère les modèles de certificats communs, seules les branches ayant obtenu leurs propres autorisations peuvent gérer leurs propres modèles. Le droit d’émettre et de révoquer des certificats est distinct de l’autorisation de gérer les échantillons : la branche n’a le droit que de les émettre et de les révoquer dans son champ d’application, de lire et d’utiliser les modèles existants, mais de ne pas créer, modifier ou supprimer de modèles. Avant d’émettre une copie en bloc à toute la classe, veuillez exporter une copie aux élèves ayant des noms longs et de nombreux accents, car des points de débordement et manquants sont visibles dans ce cas. Les parents reçoivent le certificat en téléchargeant le PDF directement dans l’application, le centre n’a pas à envoyer un e-mail à chaque personne. \n\n#### Quand utiliser cet article\n\nUtilisé lorsque les étudiants terminent le cours, les parents demandent un certificat ou le centre doit vérifier l’échantillon de certificat avant la délivrance. \n\n#### Processus d’opération\n\n- Certificats ouverts. \n- Trouver des étudiants ou des certifications à vérifier. \n- Vérifier les cours, les dates de fin d’études, les modèles de certificats et les langues. \n- Accorder uniquement lorsque les conditions d’étude sont suffisantes. \n- Sauvegardez l’historique pour une recherche ultérieure. \n\n#### Erreurs à éviter\n\nNe délivrez pas de certificat simplement parce qu’un parent demande en urgence. Un mauvais certificat est souvent plus difficile à corriger que quelques heures d’explication retardée. \n\n### Lisez les avis et les retours\n\nL’évaluation n’est pas seulement une note en étoile. Le contenu des retours indique quelle succursale réussit, laquelle les parents ne sont pas satisfaits et quel service doit être traité. Les propriétaires de centres devraient lire les retours dans le but d’améliorer les opérations, et pas seulement de se concentrer sur les scores élevés ou faibles. \n\nUne réponse peut être liée à la réception, aux affaires académiques, aux enseignants, à la comptabilité ou aux installations. Si vous cliquez simplement sur « vu sans catégoriser, le problème est facile à répéter dans plusieurs classes ou antennes ». \n\nLes notes faibles doivent être traitées dans les quarante-huit heures. Pendant plus longtemps, les parents en ont informé les autres avant que le centre ne puisse répondre. Et lorsque la même opinion se répète dans de nombreuses branches différentes, il ne s’agit plus d’un seul employé : il s’agit de toute la chaîne, qui doit être corrigée par des supports de formation internes et non par un rappel individuel à chaque personne. \n\n#### Quand utiliser cet article\n\nUtilisez-le chaque semaine ou après l’événement/cours pour voir à quoi les parents et les élèves réagissent. \n\n#### Processus d’opération\n\n- Avis ouverts. \n- Filtrer par temps ou branchement si applicable. \n- Ouvrir une réponse pour lire un contenu spécifique. \n- Identifier la pièce à traiter. \n- Prendre des notes ou assigner des tâches à relever. \n\n#### Erreurs à éviter\n\nNe regardez pas seulement la moyenne. Une réponse détaillée peut indiquer une erreur opérationnelle que l’écran d’Aperçu ne montre pas immédiatement.",
            "es": "## Crea una plantilla de informe de aprendizaje\n\n### Crea una plantilla de informe de aprendizaje\n\nLa plantilla de informe ayuda a profesores y académicos a documentar el progreso de los estudiantes en la misma estructura. Si cada persona escribe un formulario, será difícil para los padres entender en qué progreso está su hijo y qué apoyo necesita a continuación. \n\nEn la pantalla de Informes, el centro puede gestionar la plantilla o el informe de aprendizaje según la configuración. Una buena plantilla debe tener secciones fáciles de rellenar: comentarios generales, habilidades alcanzadas, puntos de mejora, sugerencias de práctica y notas para los padres. \n\nUna plantilla de informe útil suele tener entre ocho y diez criterios: suficiente para que los padres vean la imagen, no suficiente para que los profesores tengan miedo de completar. Los criterios deben redactarse en términos observables, como hacer los deberes, en lugar de elogios genéricos como hacerlo bien. La prueba es sencilla: dos profesores diferentes que califican al mismo alumno deben obtener el mismo resultado. \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando el centro quiere estandarizar el informe al final de la sesión, al final del mes o al final del curso. \n\n#### Proceso de Operación\n\n- Informes abiertos. \n- Abrir una lista existente de plantillas o informes. \n- Comprobar el nombre de la plantilla, el estado de publicación y el contenido de la sección. \n- Crear o personalizar plantillas en un lenguaje que sea fácil de entender para los padres. \n- Dar a los profesores y académicos una oportunidad antes de su adopción generalizada. \n\n#### Errores que evitar\n\nNo crees una plantilla demasiado larga que los profesores tengan miedo de rellenar. Una buena plantilla es una plantilla lo suficientemente clara, fácil de usar y que ayude a los padres a entender el siguiente paso. \n\n### Certificado Final\n\nEl certificado es la avalación oficial del centro, por lo que debe gestionarse a nivel básico para mantener el logotipo, la plantilla, el idioma y las condiciones correctas de finalización. Antes de emitir un certificado, es necesario comprobar los estudiantes, cursos, asignaturas, fechas de finalización y estado de aprendizaje correctos. \n\nLa sucursal puede gestionar la clase, pero el certificado representa el prestigio de todo el centro. Por lo tanto, si la sucursal necesita emitir un certificado sin permiso, el propietario del centro o el personal académico deben comprobarlo y emitirlo según el formulario estándar. \n\nEl valor seguro por defecto es que el centro gestiona las plantillas de certificados comunes, solo las sucursales que tengan permisos propios pueden gestionar sus propias plantillas. El derecho a emitir y revocar certificados es independiente del permiso para gestionar las muestras: la sucursal solo tiene derecho a emitirlas y revocarlas dentro de su ámbito, leer y usar plantillas existentes, pero no crear, editar ni eliminar plantillas. Antes de enviar una copia en masa a toda la clase, por favor exporta una copia a estudiantes con nombres largos y muchos acentos, ya que en ese caso se pueden ver marcas excedentes y faltantes. Los padres reciben el certificado descargando el PDF directamente en la aplicación, el centro no tiene por qué enviar un correo electrónico a cada persona. \n\n#### Cuándo usar este artículo\n\nSe utiliza cuando los estudiantes terminan el curso, los padres solicitan un certificado o el centro debe revisar la muestra del certificado antes de la emisión. \n\n#### Proceso de Operación\n\n- Certificados abiertos. \n- Buscar estudiantes o certificaciones para comprobar. \n- Comprobar cursos, fechas de finalización, plantillas de certificados e idiomas. \n- Conceder solo cuando las condiciones de estudio sean suficientes. \n- Guarda el historial para una consulta posterior. \n\n#### Errores que evitar\n\nNo emitas un certificado solo porque un padre lo pida con urgencia. Un certificado incorrecto suele ser más difícil de corregir que unas horas de explicación demorada. \n\n### Lee opiniones y comentarios\n\nLa evaluación no es solo una puntuación con estrellas. El contenido de feedback indica qué rama está funcionando bien, con qué padres no están satisfechos y con qué departamento debe tratarse. Los propietarios del centro deberían leer los comentarios con el objetivo de mejorar las operaciones, no solo fijarse en puntuaciones altas o bajas. \n\nUna respuesta puede estar relacionada con recepción, asuntos académicos, profesores, contabilidad o instalaciones. Si simplemente haces clic en visto sin categorizar, el problema es fácil de repetir en varias clases o ramas. \n\nLas bajas calificaciones deben tratarse en cuarenta y ocho horas. Durante más tiempo, los padres han informado a otros antes de que el centro pueda responder. Y cuando la misma opinión se repite en muchas ramas diferentes, ya no se trata de un solo empleado: es cuestión de toda la cadena, que debe corregirse con materiales de formación interna y no recordando a cada persona individualmente. \n\n#### Cuándo usar este artículo\n\nÚsalo semanalmente o después del evento/curso para ver a qué responden padres y alumnos. \n\n#### Proceso de Operación\n\n- Reseñas abiertas. \n- Filtrar por tiempo o rama si corresponde. \n- Abrir una respuesta para leer contenido específico. \n- Identificar la pieza a procesar. \n- Toma notas o asigna tareas para hacer seguimiento. \n\n#### Errores que evitar\n\nNo te limites a mirar la puntuación media. Una respuesta detallada puede indicar un error operativo que la pantalla de Resumen no muestra de inmediato."
          },
          "practicePath": "/admin/reports",
          "practiceLabel": {
            "vi": "Mở màn Báo cáo",
            "en": "Open Reports screen",
            "zh": "打开\"报表\"页面",
            "th": "เปิดหน้าจอรายงาน",
            "id": "Buka layar Laporan",
            "ms": "Buka skrin Laporan",
            "fr": "Rapports d’ouverture",
            "es": "Informes de apertura"
          },
          "durationSec": 600,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Dựng mẫu báo cáo học tập",
                "en": "Building the progress report template",
                "zh": "搭建学习报告模板",
                "th": "การสร้างแม่แบบรายงานผลการเรียน",
                "id": "Membangun templat laporan belajar",
                "ms": "Membina templat laporan pembelajaran"
              },
              "practicePath": "/admin/reports",
              "practiceLabel": {
                "vi": "Mở màn Báo cáo",
                "en": "Open Reports screen",
                "zh": "打开\"报表\"页面",
                "th": "เปิดหน้าจอรายงาน",
                "id": "Buka layar Laporan",
                "ms": "Buka skrin Laporan"
              }
            },
            {
              "title": {
                "vi": "Chứng chỉ cuối khoá",
                "en": "The course-completion certificate",
                "zh": "结课证书",
                "th": "ใบรับรองจบหลักสูตร",
                "id": "Sertifikat kelulusan kursus",
                "ms": "Sijil penamatan kursus"
              },
              "practicePath": "/admin/certificates",
              "practiceLabel": {
                "vi": "Mở màn Chứng chỉ",
                "en": "Open Certificates screen",
                "zh": "打开\"证书\"页面",
                "th": "เปิดหน้าจอใบรับรอง",
                "id": "Buka layar Sertifikat",
                "ms": "Buka skrin Sijil"
              }
            },
            {
              "title": {
                "vi": "Đọc đánh giá và phản hồi",
                "en": "Reading reviews and feedback",
                "zh": "解读评价与反馈",
                "th": "การอ่านรีวิวและความคิดเห็น",
                "id": "Membaca ulasan dan umpan balik",
                "ms": "Membaca ulasan dan maklum balas"
              },
              "practicePath": "/admin/reviews",
              "practiceLabel": {
                "vi": "Mở màn Đánh giá",
                "en": "Open Reviews screen",
                "zh": "打开\"评价\"页面",
                "th": "เปิดหน้าจอรีวิว",
                "id": "Buka layar Ulasan",
                "ms": "Buka skrin Ulasan"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        }
      ]
    },
    {
      "slug": "complex-zone-foundation",
      "title": {
        "vi": "Chủ tổ hợp và khu vận hành",
        "en": "Complex owner and operating areas",
        "zh": "综合体负责人和运营区域",
        "th": "เจ้าของคอมเพล็กซ์และพื้นที่ปฏิบัติงาน",
        "id": "Pemilik kompleks dan area operasional",
        "ms": "Pemilik kompleks dan kawasan operasi",
        "fr": "Propriétaire du complexe et de la zone d’exploitation",
        "es": "Propietario del complejo y de la zona de explotación"
      },
      "accessPolicy": "COMPLEX_ROOT",
      "lessons": [
        {
          "slug": "complex-tree-foundation",
          "title": {
            "vi": "Hiểu cây tổ hợp và khu",
            "en": "Understand the complex area tree",
            "zh": "理解综合体区域树",
            "th": "เข้าใจโครงสร้างพื้นที่ของคอมเพล็กซ์",
            "id": "Memahami pohon area kompleks",
            "ms": "Memahami susunan kawasan kompleks",
            "fr": "Comprendre les arbres et zones complexes",
            "es": "Comprensión de árboles y zonas complejas"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Hiểu cây tổ hợp và khu\n\n### Hiểu cây tổ hợp và khu\n\nChủ tổ hợp là người nhìn toàn bộ khu vận hành dưới một thương hiệu chung. Mỗi khu có thể là một tòa, một tầng, một cổng, một sân hoặc một cụm dịch vụ. Điều quan trọng là không xem từng khu như một trung tâm độc lập. Chủ tổ hợp cần biết dữ liệu nào thuộc toàn chuỗi, dữ liệu nào chỉ dùng cho một khu, và ai đang chịu trách nhiệm vận hành khu đó. Khi hiểu đúng cây này, việc mở khu mới, giao người phụ trách, xem báo cáo và xử lý phản hồi sẽ ít bị nhầm.\n\n#### Thông tin cần nhìn\n\nTrên màn hình khu, hãy nhìn tên khu, trạng thái hoạt động, người phụ trách, dữ liệu đang dùng chung và dữ liệu chỉ thuộc khu đó. Nếu khu chưa có người chịu trách nhiệm, đừng vội mở nhận khách. Nếu khu đã dừng, cần kiểm xem còn lớp, học viên, doanh thu hoặc phản hồi nào chưa xử lý. Màn hình này không chỉ là danh sách địa điểm; nó là bản đồ trách nhiệm.\n\n#### Quy trình thao tác\n\n- Mở danh sách khu vận hành.\n- Kiểm khu đang hoạt động và khu đang tạm dừng.\n- Xác định người phụ trách từng khu.\n- Đọc dữ liệu chung trước, rồi mới đọc dữ liệu riêng.\n- Ghi lại khu nào cần xử lý tiếp.\n\n#### Lỗi cần tránh\n\nĐừng mở thêm khu chỉ vì có chỗ trống trên bản đồ. Một khu mới cần người phụ trách, luồng thu tiền, lịch vận hành và cách nhận phản hồi rõ ràng.\n\n### Khu không mua gói riêng\n\nTrong mô hình tổ hợp, gói sử dụng nằm ở chủ tổ hợp, không nằm ở từng khu. Khu không tự mua gói, không tự nâng cấp và không tự quyết tính năng nền tảng. Nếu một khu thiếu chức năng, câu hỏi đúng là khu đó đã được giao phần việc chưa, dữ liệu đã đủ chưa, hay chức năng đó vốn chỉ dành cho chủ tổ hợp. Cách giải thích này giúp đội vận hành không hướng nhân viên khu đi xử lý sai chỗ.\n\n#### Thông tin cần nhìn\n\nHãy nhìn trạng thái gói ở chủ tổ hợp, phần việc đã giao cho khu, và các chức năng đang bật. Nếu khu hỏi về tính năng không thấy, ghi rõ tên khu, màn hình cần dùng và lý do cần dùng. Người xử lý sẽ quyết định bật quyền, bổ sung dữ liệu hay giữ chức năng ở cấp chủ tổ hợp.\n\n#### Quy trình thao tác\n\n- Không hướng khu tự mua gói.\n- Ghi màn hình mà khu cần dùng.\n- Kiểm chức năng thuộc chủ tổ hợp hay khu.\n- Nếu cần, gửi yêu cầu bật quyền đúng người.\n- Sau khi xử lý, báo lại khu bằng ngôn ngữ dễ hiểu.\n\n#### Lỗi cần tránh\n\nĐừng tạo quy trình thu phí phần mềm riêng cho từng khu. Làm vậy khiến báo cáo tổng, trách nhiệm hỗ trợ và chi phí vận hành bị lệch.\n\n### Nhân sự dùng chung toàn tổ hợp\n\nNhân sự, giáo viên và học viên nên được hiểu là hồ sơ dùng chung trong tổ hợp. Một giáo viên có thể dạy ở nhiều khu, một học viên có thể tham gia hoạt động ở nhiều điểm, và một nhân viên vận hành có thể hỗ trợ nhiều khu. Vì vậy chủ tổ hợp cần giữ hồ sơ người thật sạch: không tạo trùng chỉ vì người đó đổi khu, không dùng số điện thoại giả, và không gán vai trò khi chưa biết phạm vi làm việc.\n\n#### Thông tin cần nhìn\n\nKhi mở nhân sự, hãy kiểm tên, số điện thoại, email, vai trò, trạng thái làm việc và khu đang phụ trách. Với giáo viên, kiểm lớp nào thuộc khu nào. Với học viên, kiểm hồ sơ đang được dùng trong lớp hoặc dịch vụ nào. Nếu thấy trùng, cần xử lý từ hồ sơ gốc.\n\n#### Quy trình thao tác\n\n- Tìm người trước khi tạo mới.\n- Kiểm thông tin liên hệ có trùng không.\n- Gán khu hoặc lớp phù hợp.\n- Chỉ cấp vai trò theo phần việc thật.\n- Khi chuyển khu, cập nhật phạm vi thay vì tạo hồ sơ mới.\n\n#### Lỗi cần tránh\n\nĐừng tạo một giáo viên mới cho mỗi khu mà giáo viên đi qua. Hồ sơ trùng làm lịch dạy, lương nháp và báo cáo chất lượng khó đối chiếu.\n\n### Kiểm sức chứa trước khi mở khu\n\nSố lượng khu không chỉ là con số trên hệ thống. Mỗi khu mới kéo theo người trực, lịch lớp, điểm danh, mã vào cổng, phản hồi phụ huynh, chứng từ thanh toán và báo cáo cuối tháng. Chủ tổ hợp cần nhìn sức chứa vận hành trước khi mở thêm. Nếu khu có tên trên bản đồ nhưng chưa có người phụ trách hoặc chưa có quy trình tiền, dữ liệu sẽ đổ về chủ tổ hợp nhưng không ai chịu trách nhiệm xử lý.\n\n#### Thông tin cần nhìn\n\nHãy kiểm khu tối đa được mở, khu đang hoạt động, khu tạm dừng, người phụ trách, luồng tài chính và kênh hỗ trợ. Một khu chỉ nên mở khi có người chịu trách nhiệm rõ và các bước vận hành tối thiểu đã sẵn sàng.\n\n#### Quy trình thao tác\n\n- Đếm khu đang hoạt động thật.\n- Kiểm khu nào còn thiếu người phụ trách.\n- Xem khu nào có vấn đề tiền hoặc hỗ trợ.\n- Chỉ duyệt khu mới khi quy trình tối thiểu đã đủ.\n- Ghi lý do nếu tạm dừng hoặc mở lại khu.\n\n#### Lỗi cần tránh\n\nĐừng nhìn sức chứa như giới hạn kỹ thuật đơn thuần. Nếu con người, tiền và hỗ trợ chưa sẵn sàng, khu mới sẽ tạo thêm việc tồn.",
            "en": "## Understand the complex area tree\n\n### Understand the complex area tree\n\nA complex owner views all operating areas under one shared brand. Each area may be a building, floor, gate, court, or service cluster. The key is not to treat each area as a separate center.\n\n#### What to check\n\nCheck area name, status, responsible person, shared data, and area-only data.\n\n#### Operating steps\n\n- Open the area list.\n- Check active and paused areas.\n- Identify the owner of each area.\n- Read shared data before area data.\n- Record areas needing follow-up.\n\n#### Mistake to avoid\n\nDo not open a new area only because there is space on the map. It needs an owner, payment flow, schedule, and feedback path.\n\n### Areas do not buy separate plans\n\nIn a complex, the plan belongs to the complex owner, not each area. If an area lacks a feature, check assignment, data readiness, and whether the feature belongs to the owner level.\n\n#### What to check\n\nCheck owner plan status, assigned area duties, and enabled functions.\n\n#### Operating steps\n\n- Do not send the area to buy a plan.\n- Record the needed screen.\n- Check owner-level or area-level function.\n- Ask the right person to enable access.\n- Explain the result clearly.\n\n#### Mistake to avoid\n\nDo not create separate software billing per area. It distorts reporting, support ownership, and operating cost.\n\n### Shared people across the complex\n\nStaff, teachers, and students are shared records across the complex. Keep profiles clean and assign working areas instead of duplicating people.\n\n#### What to check\n\nCheck name, phone, email, role, work status, and assigned areas.\n\n#### Operating steps\n\n- Search before creating.\n- Check duplicate contact details.\n- Assign suitable area or class.\n- Grant roles by real duty.\n- Update scope when people move.\n\n#### Mistake to avoid\n\nDo not create a new teacher record for every area. Duplicates make schedules, salary drafts, and quality reports hard to reconcile.\n\n### Check capacity before opening an area\n\nArea capacity is not just a number. New areas bring people, schedules, attendance, gate passes, payments, and reports.\n\n#### What to check\n\nCheck allowed areas, active areas, paused areas, owners, finance flow, and support channel.\n\n#### Operating steps\n\n- Count truly active areas.\n- Find areas missing an owner.\n- Check payment or support issues.\n- Approve new areas only when ready.\n- Record reasons for pausing or reopening.\n\n#### Mistake to avoid\n\nDo not read capacity as a purely technical limit. Without people, money flow, and support, a new area creates backlog.",
            "zh": "## 理解综合体区域树\n\n### 理解综合体区域树\n\n综合体负责人要在同一品牌下查看所有运营区域。每个区域可以是一栋楼、楼层、入口、场地或服务组，重点是不要把区域当成独立中心。\n\n#### 需要查看的信息\n\n查看区域名称、状态、负责人、共享资料和仅属于该区域的资料。\n\n#### 操作步骤\n\n- 打开区域列表。\n- 检查启用和暂停的区域。\n- 确认每个区域负责人。\n- 先看共享资料，再看区域资料。\n- 记录需要跟进的区域。\n\n#### 需要避免的错误\n\n不要只因地图上还有位置就新增区域。新区需要负责人、收款流程、运营时间和反馈路径。\n\n### 区域不单独购买套餐\n\n在综合体中，套餐属于综合体负责人，不属于每个区域。区域缺少功能时，应检查分工、资料是否完整，以及该功能是否只属于负责人层级。\n\n#### 需要查看的信息\n\n查看负责人套餐状态、区域分工和已启用功能。\n\n#### 操作步骤\n\n- 不要让区域自行购买套餐。\n- 记录需要的页面。\n- 判断功能属于负责人层级还是区域层级。\n- 请正确人员开通。\n- 用清楚语言回复区域。\n\n#### 需要避免的错误\n\n不要为每个区域建立单独软件收费流程，否则会扭曲报表、支持责任和运营成本。\n\n### 综合体共享人员\n\n员工、教师和学生是综合体共享档案。应保持档案清楚，并分配工作区域，而不是重复建立人员。\n\n#### 需要查看的信息\n\n检查姓名、电话、邮箱、角色、工作状态和负责区域。\n\n#### 操作步骤\n\n- 创建前先搜索。\n- 检查联系方式是否重复。\n- 分配合适区域或班级。\n- 按真实职责授予角色。\n- 人员移动时更新范围。\n\n#### 需要避免的错误\n\n不要为教师经过的每个区域都新建档案。重复档案会让课表、工资草稿和质量报告难以核对。\n\n### 开区域前检查承载能力\n\n区域容量不只是数字。新区会带来人员、课表、考勤、入场码、付款和报表。\n\n#### 需要查看的信息\n\n检查可开区域、启用区域、暂停区域、负责人、财务流程和支持渠道。\n\n#### 操作步骤\n\n- 统计真正启用的区域。\n- 找出缺少负责人的区域。\n- 检查付款或支持问题。\n- 准备好后才批准新区。\n- 记录暂停或重开的原因。\n\n#### 需要避免的错误\n\n不要把容量只看成技术限制。人员、收款和支持未准备好，新区会制造积压。",
            "th": "## เข้าใจโครงสร้างพื้นที่ของคอมเพล็กซ์\n\n### เข้าใจโครงสร้างพื้นที่ของคอมเพล็กซ์\n\nเจ้าของคอมเพล็กซ์ต้องมองทุกพื้นที่ภายใต้แบรนด์เดียวกัน พื้นที่อาจเป็นอาคาร ชั้น ประตู สนาม หรือกลุ่มบริการ และไม่ควรมองเป็นศูนย์อิสระ\n\n#### ข้อมูลที่ต้องดู\n\nตรวจชื่อพื้นที่ สถานะ ผู้รับผิดชอบ ข้อมูลใช้ร่วม และข้อมูลเฉพาะพื้นที่\n\n#### ขั้นตอนการทำงาน\n\n- เปิดรายการพื้นที่\n- ตรวจพื้นที่ที่เปิดใช้และหยุดชั่วคราว\n- ระบุผู้รับผิดชอบแต่ละพื้นที่\n- อ่านข้อมูลร่วมก่อนข้อมูลเฉพาะพื้นที่\n- จดพื้นที่ที่ต้องติดตามต่อ\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าเปิดพื้นที่ใหม่เพียงเพราะแผนที่ยังมีที่ว่าง ต้องมีผู้รับผิดชอบ การรับเงิน ตาราง และช่องทางรับความเห็น\n\n### พื้นที่ไม่ซื้อแพ็กเกจแยก\n\nในคอมเพล็กซ์ แพ็กเกจอยู่ที่เจ้าของคอมเพล็กซ์ ไม่ใช่แต่ละพื้นที่ หากพื้นที่ขาดฟังก์ชัน ให้ตรวจหน้าที่ ข้อมูล และระดับที่ใช้ฟังก์ชันนั้น\n\n#### ข้อมูลที่ต้องดู\n\nตรวจสถานะแพ็กเกจของเจ้าของ งานที่มอบให้พื้นที่ และฟังก์ชันที่เปิดอยู่\n\n#### ขั้นตอนการทำงาน\n\n- อย่าให้พื้นที่ไปซื้อแพ็กเกจเอง\n- จดหน้าที่ต้องใช้\n- ดูว่าเป็นฟังก์ชันระดับเจ้าของหรือพื้นที่\n- ส่งให้คนที่ถูกเปิดสิทธิ์\n- อธิบายผลให้ชัด\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าสร้างการเก็บค่าโปรแกรมแยกตามพื้นที่ เพราะรายงาน ความรับผิดชอบ และต้นทุนจะเพี้ยน\n\n### บุคลากรใช้ร่วมทั้งคอมเพล็กซ์\n\nพนักงาน ครู และนักเรียนเป็นข้อมูลใช้ร่วมทั้งคอมเพล็กซ์ ควรรักษาโปรไฟล์ให้สะอาดและมอบพื้นที่ทำงานแทนการสร้างซ้ำ\n\n#### ข้อมูลที่ต้องดู\n\nตรวจชื่อ โทรศัพท์ อีเมล บทบาท สถานะงาน และพื้นที่ที่รับผิดชอบ\n\n#### ขั้นตอนการทำงาน\n\n- ค้นหาก่อนสร้างใหม่\n- ตรวจข้อมูลติดต่อซ้ำ\n- มอบพื้นที่หรือคลาสที่เหมาะ\n- ให้บทบาทตามงานจริง\n- เมื่อย้ายพื้นที่ให้แก้ขอบเขต\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าสร้างโปรไฟล์ครูใหม่สำหรับทุกพื้นที่ ข้อมูลซ้ำทำให้ตาราง ร่างเงินเดือน และรายงานคุณภาพตรวจยาก\n\n### ตรวจความพร้อมก่อนเปิดพื้นที่\n\nความจุของพื้นที่ไม่ใช่แค่ตัวเลข พื้นที่ใหม่พาคน ตาราง เช็กชื่อ บัตรเข้า เงิน และรายงานมาด้วย\n\n#### ข้อมูลที่ต้องดู\n\nตรวจพื้นที่ที่เปิดได้ พื้นที่ใช้งาน พื้นที่พัก ผู้รับผิดชอบ การเงิน และช่องทางช่วยเหลือ\n\n#### ขั้นตอนการทำงาน\n\n- นับพื้นที่ที่ใช้งานจริง\n- หาพื้นที่ที่ยังไม่มีผู้รับผิดชอบ\n- ตรวจปัญหาเงินหรือการช่วยเหลือ\n- อนุมัติพื้นที่ใหม่เมื่อพร้อม\n- จดเหตุผลเมื่อพักหรือเปิดใหม่\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่ามองความจุเป็นข้อจำกัดทางเทคนิคเท่านั้น ถ้าคน เงิน และการช่วยเหลือยังไม่พร้อม พื้นที่ใหม่จะสร้างงานค้าง",
            "id": "## Memahami pohon area kompleks\n\n### Memahami pohon area kompleks\n\nPemilik kompleks melihat semua area operasional di bawah satu merek. Area bisa berupa gedung, lantai, gerbang, lapangan, atau kelompok layanan, bukan pusat terpisah.\n\n#### Informasi yang perlu dilihat\n\nCek nama area, status, penanggung jawab, data bersama, dan data khusus area.\n\n#### Langkah kerja\n\n- Buka daftar area.\n- Cek area aktif dan dijeda.\n- Tentukan pemilik tiap area.\n- Baca data bersama sebelum data area.\n- Catat area yang perlu tindak lanjut.\n\n#### Kesalahan yang perlu dihindari\n\nJangan membuka area baru hanya karena peta masih kosong. Area perlu pemilik, alur pembayaran, jadwal, dan jalur umpan balik.\n\n### Area tidak membeli paket sendiri\n\nDi kompleks, paket berada pada pemilik kompleks, bukan tiap area. Jika area tidak melihat fitur, cek penugasan, kelengkapan data, dan tingkat fitur itu.\n\n#### Informasi yang perlu dilihat\n\nCek status paket pemilik, tugas area, dan fungsi yang aktif.\n\n#### Langkah kerja\n\n- Jangan meminta area membeli paket.\n- Catat layar yang dibutuhkan.\n- Cek fungsi tingkat pemilik atau area.\n- Minta orang tepat membuka akses.\n- Jelaskan hasil dengan mudah.\n\n#### Kesalahan yang perlu dihindari\n\nJangan membuat tagihan perangkat lunak terpisah per area. Laporan, tanggung jawab, dan biaya akan meleset.\n\n### Orang dipakai bersama di kompleks\n\nStaf, guru, dan siswa adalah data bersama di kompleks. Jaga profil rapi dan beri area kerja, bukan membuat orang duplikat.\n\n#### Informasi yang perlu dilihat\n\nCek nama, telepon, email, peran, status kerja, dan area tugas.\n\n#### Langkah kerja\n\n- Cari sebelum membuat baru.\n- Cek kontak duplikat.\n- Tetapkan area atau kelas sesuai.\n- Beri peran sesuai tugas nyata.\n- Perbarui cakupan saat pindah area.\n\n#### Kesalahan yang perlu dihindari\n\nJangan membuat profil guru baru untuk tiap area. Duplikat membuat jadwal, draf gaji, dan laporan mutu sulit dicocokkan.\n\n### Cek kapasitas sebelum membuka area\n\nKapasitas area bukan sekadar angka. Area baru membawa orang, jadwal, absensi, kartu masuk, pembayaran, dan laporan.\n\n#### Informasi yang perlu dilihat\n\nCek batas area, area aktif, area dijeda, pemilik, alur keuangan, dan kanal bantuan.\n\n#### Langkah kerja\n\n- Hitung area yang benar aktif.\n- Cari area tanpa pemilik.\n- Cek masalah pembayaran atau bantuan.\n- Setujui area baru saat siap.\n- Catat alasan jeda atau buka ulang.\n\n#### Kesalahan yang perlu dihindari\n\nJangan melihat kapasitas sebagai batas teknis saja. Tanpa orang, alur uang, dan bantuan, area baru menambah tunggakan.",
            "ms": "## Memahami susunan kawasan kompleks\n\n### Memahami susunan kawasan kompleks\n\nPemilik kompleks melihat semua kawasan operasi di bawah satu jenama. Kawasan boleh berupa bangunan, tingkat, pintu, gelanggang atau kumpulan perkhidmatan, bukan pusat berasingan.\n\n#### Maklumat yang perlu dilihat\n\nSemak nama kawasan, status, penanggungjawab, data bersama dan data khusus kawasan.\n\n#### Langkah kerja\n\n- Buka senarai kawasan.\n- Semak kawasan aktif dan dijeda.\n- Tentukan pemilik setiap kawasan.\n- Baca data bersama sebelum data kawasan.\n- Catat kawasan yang perlu susulan.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan membuka kawasan baru hanya kerana peta masih kosong. Kawasan perlu pemilik, aliran bayaran, jadual dan laluan maklum balas.\n\n### Kawasan tidak membeli pakej sendiri\n\nDalam kompleks, pakej berada pada pemilik kompleks, bukan setiap kawasan. Jika kawasan tidak melihat ciri, semak tugasan, kelengkapan data dan tahap ciri itu.\n\n#### Maklumat yang perlu dilihat\n\nSemak status pakej pemilik, tugas kawasan dan fungsi yang aktif.\n\n#### Langkah kerja\n\n- Jangan minta kawasan membeli pakej.\n- Catat skrin yang diperlukan.\n- Semak fungsi tahap pemilik atau kawasan.\n- Minta orang tepat membuka akses.\n- Terangkan hasil dengan mudah.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan membuat bil perisian berasingan mengikut kawasan. Laporan, tanggungjawab dan kos akan tersasar.\n\n### Orang dikongsi dalam kompleks\n\nStaf, guru dan pelajar ialah data bersama dalam kompleks. Jaga profil kemas dan beri kawasan kerja, bukan mencipta orang berganda.\n\n#### Maklumat yang perlu dilihat\n\nSemak nama, telefon, emel, peranan, status kerja dan kawasan tugas.\n\n#### Langkah kerja\n\n- Cari sebelum mencipta baru.\n- Semak kontak berganda.\n- Tetapkan kawasan atau kelas sesuai.\n- Beri peranan ikut tugas sebenar.\n- Kemas kini skop apabila berpindah kawasan.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan mencipta profil guru baru untuk setiap kawasan. Data berganda membuat jadual, draf gaji dan laporan kualiti sukar dipadankan.\n\n### Semak kapasiti sebelum membuka kawasan\n\nKapasiti kawasan bukan sekadar angka. Kawasan baru membawa orang, jadual, kehadiran, pas masuk, bayaran dan laporan.\n\n#### Maklumat yang perlu dilihat\n\nSemak had kawasan, kawasan aktif, kawasan dijeda, pemilik, aliran kewangan dan saluran bantuan.\n\n#### Langkah kerja\n\n- Kira kawasan yang benar aktif.\n- Cari kawasan tanpa pemilik.\n- Semak isu bayaran atau bantuan.\n- Luluskan kawasan baru apabila siap.\n- Catat sebab jeda atau buka semula.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan melihat kapasiti sebagai had teknikal sahaja. Tanpa orang, aliran wang dan bantuan, kawasan baru menambah tunggakan.",
            "fr": "## Comprendre les arbres et zones complexes\n\n### Comprendre les arbres et zones complexes\n\nUn propriétaire complexe est quelqu’un qui voit l’ensemble de la zone fonctionner sous une même marque. Chaque zone peut être un bâtiment, un étage, une porte, une cour ou un cluster de services. Il est important de ne pas traiter chaque zone comme un hub indépendant. Le propriétaire du complexe doit savoir quelles données se trouvent dans toute la chaîne, quelles données sont réservées à une seule zone, et qui est responsable de l’exploitation de cette zone. Lorsque cet arbre est bien compris, ouvrir une nouvelle zone, assigner une personne responsable, consulter les rapports et traiter les retours sera moins susceptible de faire des erreurs. \n\n#### Informations à examiner\n\nSur l’écran de la zone, regardez le nom de la zone, le statut de l’activité, la personne responsable, les données partagées et les données qui n’appartiennent qu’à cette zone. Si la zone n’a pas encore de personne responsable, ne vous précipitez pas pour l’ouvrir à l’admission. Si la zone est arrêtée, il est important de vérifier s’il reste des cours, des étudiants, des revenus ou des retours qui n’ont pas été traités. Cet écran n’est pas simplement une liste des lieux ; c’est une carte des responsabilités. \n\n#### Processus d’opération\n\n- Ouvrir la liste des zones d’exploitation. \n- Zones actives et suspendues. \n- Identifier la personne responsable de chaque zone. \n- Lire d’abord les données générales, puis les données individuelles. \n- Consigner quelles zones doivent être traitées davantage. \n\n#### Erreurs à éviter\n\nN’ouvrez pas plus de circonscriptions simplement parce qu’il y a de la place sur la carte. Un nouveau district a besoin d’une personne responsable, d’un flux de collecte, d’un planning opérationnel et d’un moyen clair d’obtenir des retours. \n\n### Les zones n’achètent pas de forfaits séparés\n\nDans le modèle complexe, le package utilisé est situé dans le propriétaire du complexe, et non dans chaque zone. Le district n’achète pas le package lui-même, ne le met pas à jour lui-même, et ne décide pas seul des fonctionnalités de la plateforme. Si une zone manque de fonctionnalité, la bonne question est de savoir si la zone a reçu la tâche, si les données sont suffisantes, ou si la fonction est initialement destinée uniquement au propriétaire du complexe. Cette explication aide l’équipe d’exploitation à ne pas diriger le personnel de la zone au mauvais endroit. \n\n#### Informations à examiner\n\nRegardez le statut du package chez le propriétaire du compositeur, la partie de l’œuvre attribuée à la zone, et les fonctions activées. Si la zone vous demande une fonctionnalité que vous ne voyez pas, spécifiez le nom de la zone, l’écran à utiliser et la raison de son utilisation. Le gestionnaire décidera s’il permet d’activer les permissions, d’ajouter des données ou de garder la fonctionnalité au niveau maître du compositeur. \n\n#### Processus d’opération\n\n- Ne demandez pas au district d’acheter le forfait vous-même. \n- Enregistrement d’écran que la zone doit utiliser. \n- Vérifier la fonction du propriétaire du complexe ou de la zone. \n- Si nécessaire, soumettre une demande pour accorder les autorisations à la bonne personne. \n- Après la manipulation, signaler la zone dans un langage facile à comprendre. \n\n#### Erreurs à éviter\n\nNe créez pas un processus de collecte des frais logiciels séparé pour chaque zone. Cela fausse le rapport global, les responsabilités de support et les coûts d’exploitation. \n\n### Personnel partagé pour tout le complexe\n\nLe personnel, les enseignants et les élèves doivent être compris comme des documents partagés dans le complexe. Un enseignant peut enseigner dans plusieurs zones, un élève peut participer à des activités sur plusieurs sites, et un opérateur peut aider dans plusieurs zones. Par conséquent, le propriétaire du complexe doit garder un profil propre de la personne : ne pas créer de doublons simplement parce que la personne a changé de zone, ne pas utiliser de faux numéros de téléphone et ne pas attribuer de rôles sans connaître le périmètre du travail. \n\n#### Informations à examiner\n\nLors de l’ouverture du personnel, vérifiez votre nom, numéro de téléphone, e-mail, poste, statut de travail et la zone responsable. Pour les enseignants, vérifiez à quelle classe appartient à quelle zone. Pour les élèves, vérifiez quelle classe ou service est utilisé. Si vous trouvez une correspondance, vous devez la traiter à partir du dossier original. \n\n#### Processus d’opération\n\n- Trouver des gens avant d’en créer un nouveau. \n- Vérifier s’il y a des informations de contact en double. \n- Attribuer des zones ou classes appropriées. \n- Attribuer les rôles uniquement selon le travail réel. \n- Lors du rezonage, mettez à jour la plage au lieu de créer un nouveau profil. \n\n#### Erreurs à éviter\n\nNe créez pas un nouvel enseignant pour chaque district par lequel il passe. Les dossiers en double rendent les plannings d’enseignement, les salaires de brouillon et les rapports de qualité difficiles à comparer. \n\n### Vérifie la capacité avant d’ouvrir la zone\n\nLe nombre de zones n’est pas seulement un chiffre sur le système. Chaque nouvelle zone comprend une personne de service, des horaires de cours, des présences, des codes d’entrée, des retours parents, des bons de paiement et des rapports de fin de mois. Le propriétaire du complexe doit voir la capacité opérationnelle avant d’en ouvrir davantage. Si la zone est nommée sur la carte mais qu’il n’y a pas de personne responsable ou qu’il n’y a pas de traitement financier, les données seront transférées au propriétaire du complexe mais personne n’est responsable du traitement. \n\n#### Informations à examiner\n\nVérifiez le nombre maximal d’ouvertures, les zones actives, les zones de pause, les personnes responsables, les flux financiers et les canaux de soutien. Une zone ne doit être ouverte que lorsqu’une personne claire est responsable et que les étapes opérationnelles minimales sont en place. \n\n#### Processus d’opération\n\n- Compter les zones réellement actives. \n- Quelle zone procureure manque encore de personne responsable ? \n- Voir quels districts ont des problèmes d’argent ou de soutien. \n- Approuver de nouvelles zones uniquement lorsque le processus minimum est suffisant. \n- Écrire la raison de la pause ou de la réouverture de la zone. \n\n#### Erreurs à éviter\n\nNe considérez pas la capacité comme une simple limite technique. Si les gens, l’argent et le soutien ne sont pas prêts, le nouveau quartier créera plus d’emplois.",
            "es": "## Entiende árboles y zonas complejas\n\n### Entendiendo árboles y zonas complejas\n\nUn propietario de complejo es alguien que ve toda la zona operando bajo una marca común. Cada zona puede ser un edificio, una planta, una puerta, un patio o un clúster de servicios. Es importante no tratar cada zona como un centro independiente. El propietario del complejo necesita saber qué datos hay en toda la cadena, qué datos son solo para una zona y quién es responsable de operar esa zona. Cuando este árbol se entiende correctamente, abrir una nueva zona, asignar a una persona responsable, ver informes y procesar retroalimentación será menos probable que cometa errores. \n\n#### Información a tener en cuenta\n\nEn la pantalla de la zona, mira el nombre de la zona, el estado de la actividad, la persona responsable, los datos compartidos y los datos que pertenecen solo a esa zona. Si la zona aún no tiene una persona responsable, no te apresures a abrirla para la admisión. Si la zona ha cesado, es importante comprobar si quedan clases, estudiantes, ingresos o comentarios que no hayan sido procesados. Esta pantalla no es solo una lista de lugares; es un mapa de responsabilidades. \n\n#### Proceso de Operación\n\n- Abrir la lista de zonas de operación. \n- Zonas activas y suspendidas. \n- Identificar a la persona responsable de cada zona. \n- Lee primero los datos generales y luego los datos individuales. \n- Registrar qué áreas deben ser tratadas más a fondo. \n\n#### Errores que evitar\n\nNo abras más distritos solo porque haya espacio en el mapa. Un nuevo distrito necesita a una persona responsable, un flujo de recaudación, un calendario operativo y una forma clara de obtener feedback. \n\n### Las zonas no compran paquetes separados\n\nEn el modelo complejo, el paquete utilizado se encuentra en el propietario del complejo, no en cada zona. El distrito no compra el paquete en sí, no lo actualiza por sí mismo y no decide por sí mismo las características de la plataforma. Si una zona carece de funcionalidad, la pregunta correcta es si la zona ha sido asignada a la tarea, si los datos son suficientes o si la función está originalmente destinada solo al propietario del complejo. Esta explicación ayuda al equipo operativo a no dirigir al personal de la zona al lugar equivocado. \n\n#### Información a tener en cuenta\n\nMira el estado del paquete en el propietario del compositor, la parte de la obra asignada a la zona y las funciones que están habilitadas. Si la zona pregunta por la función que no ves, especifica el nombre de la zona, la pantalla que usar y el motivo de su uso. El gestor decidirá si habilitar permisos, añadir datos o mantener la funcionalidad a nivel maestro del compositor. \n\n#### Proceso de Operación\n\n- No ordenes al distrito que compre el paquete tú solo. \n- Grabación de pantalla que la zona necesita usar. \n- Comprobar la función del propietario del complejo o zona. \n- Si es necesario, enviar una solicitud para habilitar permisos a la persona adecuada. \n- Tras el manejo, informar el área en un lenguaje fácil de entender. \n\n#### Errores que evitar\n\nNo crees un proceso separado de recaudación de tarifas para cada zona. Hacerlo distorsiona el informe general, las responsabilidades de soporte y los costes operativos. \n\n### Personal compartido para todo el complejo\n\nEl personal, los profesores y los estudiantes deben entenderse como registros compartidos en el complejo. Un profesor puede enseñar en varias zonas, un estudiante puede participar en actividades en varios centros y un operador puede ayudar en varias zonas. Por lo tanto, el propietario del complejo debe mantener un perfil limpio de la persona: no crear duplicados solo porque la persona haya cambiado de zona, no usar números de teléfono falsos y no asignar roles sin conocer el alcance del trabajo. \n\n#### Información a tener en cuenta\n\nAl abrir personal, comprueba tu nombre, número de teléfono, correo electrónico, puesto, estado laboral y el área responsable. Para los profesores, comprueba qué clase pertenece a qué área. Para los estudiantes, comprueba qué clase o servicio se está utilizando. Si encuentras una coincidencia, tienes que procesarla desde el registro original. \n\n#### Proceso de Operación\n\n- Encuentra gente antes de crear una nueva. \n- Comprueba la información de contacto duplicada. \n- Asignar zonas o clases apropiadas. \n- Asignar roles solo según el trabajo real. \n- Al rezonificar, actualiza el rango en lugar de crear un nuevo perfil. \n\n#### Errores que evitar\n\nNo crees un nuevo profesor para cada distrito por el que el profesor pasa. Los registros duplicados dificultan la comparación de horarios de enseñanza, borradores de salarios e informes de calidad. \n\n### Comprueba la capacidad antes de abrir la zona\n\nEl número de zonas no es solo un número en el sistema. Cada nueva zona incluye a una persona de guardia, horarios de clase, asistencia, códigos de entrada, comentarios de los padres, vales de pago e informes de fin de mes. El propietario del complejo necesita ver la capacidad operativa antes de abrir más. Si la zona aparece nombrada en el mapa pero no hay persona a cargo o no hay un proceso financiero, los datos llegarán al propietario del complejo, pero nadie será responsable del procesamiento. \n\n#### Información a tener en cuenta\n\nComprueba el número máximo de vacantes, zonas activas, zonas de pausa, personas responsables, flujos financieros y canales de apoyo. Una zona solo debe estar abierta cuando haya una persona clara al mando y se establezcan los pasos operativos mínimos. \n\n#### Proceso de Operación\n\n- Contar las zonas activas reales. \n- ¿Qué zona fiscal aún carece de persona al mando? \n- Ver qué distritos tienen problemas económicos o de apoyo. \n- Aprobar nuevas zonas solo cuando el proceso mínimo sea suficiente. \n- Escribe el motivo de pausar o reabrir la zona. \n\n#### Errores que evitar\n\nNo veas la capacidad como un simple límite técnico. Si la gente, el dinero y el apoyo no están preparados, el nuevo barrio creará más empleos."
          },
          "practicePath": "/admin/partners",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 600,
          "accessPolicy": "COMPLEX_ROOT",
          "videoSections": [
            {
              "title": {
                "vi": "Hiểu cây tổ hợp và khu",
                "en": "Understand the complex area tree",
                "zh": "理解综合体区域树",
                "th": "เข้าใจโครงสร้างพื้นที่ของคอมเพล็กซ์",
                "id": "Memahami pohon area kompleks",
                "ms": "Memahami susunan kawasan kompleks"
              },
              "practicePath": "/admin/partners",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Khu không mua gói riêng",
                "en": "Areas do not buy separate plans",
                "zh": "区域不单独购买套餐",
                "th": "พื้นที่ไม่ซื้อแพ็กเกจแยก",
                "id": "Area tidak membeli paket sendiri",
                "ms": "Kawasan tidak membeli pakej sendiri"
              },
              "practicePath": "/admin/partners",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Nhân sự dùng chung toàn tổ hợp",
                "en": "Shared people across the complex",
                "zh": "综合体共享人员",
                "th": "บุคลากรใช้ร่วมทั้งคอมเพล็กซ์",
                "id": "Orang dipakai bersama di kompleks",
                "ms": "Orang dikongsi dalam kompleks"
              },
              "practicePath": "/admin/staff",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Kiểm sức chứa trước khi mở khu",
                "en": "Check capacity before opening an area",
                "zh": "开区域前检查承载能力",
                "th": "ตรวจความพร้อมก่อนเปิดพื้นที่",
                "id": "Cek kapasitas sebelum membuka area",
                "ms": "Semak kapasiti sebelum membuka kawasan"
              },
              "practicePath": "/admin/partners",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Chủ tổ hợp và khu vận hành: tình huống 1, lựa chọn đúng là gì?",
              "en": "Complex owner and operating areas: in situation 1, what is the right choice?",
              "zh": "综合体负责人和运营区域：情境 1，正确做法是什么？",
              "th": "เจ้าของคอมเพล็กซ์และพื้นที่ปฏิบัติงาน: สถานการณ์ 1 ควรเลือกอะไร?",
              "id": "Pemilik kompleks dan area operasional: pada situasi 1, pilihan yang benar apa?",
              "ms": "Pemilik kompleks dan kawasan operasi: dalam situasi 1, pilihan yang betul apa?",
              "fr": "Propriétaire du complexe et de la zone d’exploitation : situation 1, quel est le bon choix ?",
              "es": "Propietario del complejo y de la zona de operación: situación 1, ¿cuál es la decisión correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tự đoán rồi lưu",
                  "en": "Guess and save",
                  "zh": "猜测后保存",
                  "th": "เดาแล้วบันทึก",
                  "id": "Menebak lalu menyimpan",
                  "ms": "Meneka lalu menyimpan",
                  "fr": "Devinez et sauvez-vous",
                  "es": "Adivina y sálvate"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đọc khu như bản đồ trách nhiệm",
                  "en": "Read areas as a responsibility map",
                  "zh": "把区域当作责任地图阅读",
                  "th": "อ่านพื้นที่เป็นแผนที่ความรับผิดชอบ",
                  "id": "Baca area sebagai peta tanggung jawab",
                  "ms": "Baca kawasan sebagai peta tanggungjawab",
                  "fr": "Lisez la zone comme une carte de responsabilité",
                  "es": "Lee la zona como un mapa de responsabilidades"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xóa dữ liệu cũ để làm lại",
                  "en": "Delete old data and restart",
                  "zh": "删除旧资料后重做",
                  "th": "ลบข้อมูลเก่าแล้วเริ่มใหม่",
                  "id": "Menghapus data lama lalu mulai ulang",
                  "ms": "Memadam data lama lalu mula semula",
                  "fr": "Supprimer les anciennes données pour la refonte",
                  "es": "Eliminar datos antiguos para rehacer"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Thu tiền ngoài hệ thống",
                  "en": "Collect money outside the system",
                  "zh": "在系统外收款",
                  "th": "เก็บเงินนอกระบบ",
                  "id": "Menerima uang di luar sistem",
                  "ms": "Menerima wang di luar sistem",
                  "fr": "Collecter de l’argent en dehors du système",
                  "es": "Recaudación de dinero fuera del sistema"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Đọc khu như bản đồ trách nhiệm — chủ tổ hợp cần biết ai phụ trách từng khu",
              "en": "Read areas as a responsibility map — the owner must know who handles each area",
              "zh": "把区域当作责任地图阅读 — 负责人必须知道每个区域由谁处理",
              "th": "อ่านพื้นที่เป็นแผนที่ความรับผิดชอบ — เจ้าของต้องรู้ว่าใครดูแลพื้นที่ใด",
              "id": "Baca area sebagai peta tanggung jawab — pemilik perlu tahu siapa menangani tiap area",
              "ms": "Baca kawasan sebagai peta tanggungjawab — pemilik perlu tahu siapa mengurus setiap kawasan",
              "fr": "Lisez les circonscriptions comme une carte de responsabilités—les propriétaires complexes doivent savoir qui est responsable de chaque zone",
              "es": "Lee los distritos como un mapa de responsabilidades: los propietarios de complejos necesitan saber quién está a cargo de cada zona"
            }
          },
          {
            "question": {
              "vi": "Chủ tổ hợp và khu vận hành: tình huống 2, lựa chọn đúng là gì?",
              "en": "Complex owner and operating areas: in situation 2, what is the right choice?",
              "zh": "综合体负责人和运营区域：情境 2，正确做法是什么？",
              "th": "เจ้าของคอมเพล็กซ์และพื้นที่ปฏิบัติงาน: สถานการณ์ 2 ควรเลือกอะไร?",
              "id": "Pemilik kompleks dan area operasional: pada situasi 2, pilihan yang benar apa?",
              "ms": "Pemilik kompleks dan kawasan operasi: dalam situasi 2, pilihan yang betul apa?",
              "fr": "Propriétaire du complexe et de la zone d’exploitation : situation 2, quel est le bon choix ?",
              "es": "Propietario del complejo y de la zona de operaciones: situación 2, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Sửa mọi khu cùng lúc",
                  "en": "Edit every area at once",
                  "zh": "一次修改所有区域",
                  "th": "แก้ทุกพื้นที่พร้อมกัน",
                  "id": "Mengubah semua area sekaligus",
                  "ms": "Mengubah semua kawasan serentak",
                  "fr": "Corrigez toutes les zones en même temps",
                  "es": "Arregla todas las zonas a la vez"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đăng công khai khi chưa kiểm",
                  "en": "Publish before checking",
                  "zh": "未检查就公开发布",
                  "th": "เผยแพร่ก่อนตรวจ",
                  "id": "Menerbitkan sebelum memeriksa",
                  "ms": "Menerbitkan sebelum menyemak",
                  "fr": "Publié publiquement lorsqu’il n’est pas vérifié",
                  "es": "Publicado públicamente cuando no se revisa"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Không để khu tự mua gói riêng",
                  "en": "Do not let areas buy separate plans",
                  "zh": "不要让区域单独购买套餐",
                  "th": "ไม่ให้พื้นที่ซื้อแพ็กเกจเอง",
                  "id": "Jangan biarkan area membeli paket sendiri",
                  "ms": "Jangan biarkan kawasan membeli pakej sendiri",
                  "fr": "Ne laissez pas le district acheter son propre forfait",
                  "es": "No permitas que el distrito compre su propio paquete"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua vì chưa ai hỏi",
                  "en": "Ignore it because nobody asked",
                  "zh": "没人问就忽略",
                  "th": "ไม่สนใจเพราะยังไม่มีใครถาม",
                  "id": "Mengabaikan karena belum ada yang bertanya",
                  "ms": "Mengabaikan kerana belum ada yang bertanya",
                  "fr": "Passez votre tour car personne ne vous a demandé",
                  "es": "Sáltalo porque nadie ha preguntado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Không để khu tự mua gói riêng — gói sử dụng nằm ở chủ tổ hợp",
              "en": "Do not let areas buy separate plans — the plan belongs to the complex owner",
              "zh": "不要让区域单独购买套餐 — 套餐属于综合体负责人",
              "th": "ไม่ให้พื้นที่ซื้อแพ็กเกจเอง — แพ็กเกจอยู่ที่เจ้าของคอมเพล็กซ์",
              "id": "Jangan biarkan area membeli paket sendiri — paket berada pada pemilik kompleks",
              "ms": "Jangan biarkan kawasan membeli pakej sendiri — pakej berada pada pemilik kompleks",
              "fr": "Ne laissez pas le district acheter son propre forfait — le forfait est dans le propriétaire du complexe",
              "es": "No dejes que el distrito compre su propio paquete — el paquete está en el propietario del complejo"
            }
          },
          {
            "question": {
              "vi": "Chủ tổ hợp và khu vận hành: tình huống 3, lựa chọn đúng là gì?",
              "en": "Complex owner and operating areas: in situation 3, what is the right choice?",
              "zh": "综合体负责人和运营区域：情境 3，正确做法是什么？",
              "th": "เจ้าของคอมเพล็กซ์และพื้นที่ปฏิบัติงาน: สถานการณ์ 3 ควรเลือกอะไร?",
              "id": "Pemilik kompleks dan area operasional: pada situasi 3, pilihan yang benar apa?",
              "ms": "Pemilik kompleks dan kawasan operasi: dalam situasi 3, pilihan yang betul apa?",
              "fr": "Propriétaire du complexe et de la zone d’exploitation : situation 3, quel est le bon choix ?",
              "es": "Propietario del complejo y de la zona de operaciones: situación 3, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Xóa dữ liệu cũ để làm lại",
                  "en": "Delete old data and restart",
                  "zh": "删除旧资料后重做",
                  "th": "ลบข้อมูลเก่าแล้วเริ่มใหม่",
                  "id": "Menghapus data lama lalu mulai ulang",
                  "ms": "Memadam data lama lalu mula semula",
                  "fr": "Supprimer les anciennes données pour la refonte",
                  "es": "Eliminar datos antiguos para rehacer"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Thu tiền ngoài hệ thống",
                  "en": "Collect money outside the system",
                  "zh": "在系统外收款",
                  "th": "เก็บเงินนอกระบบ",
                  "id": "Menerima uang di luar sistem",
                  "ms": "Menerima wang di luar sistem",
                  "fr": "Collecter de l’argent en dehors du système",
                  "es": "Recaudación de dinero fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự đoán rồi lưu",
                  "en": "Guess and save",
                  "zh": "猜测后保存",
                  "th": "เดาแล้วบันทึก",
                  "id": "Menebak lalu menyimpan",
                  "ms": "Meneka lalu menyimpan",
                  "fr": "Devinez et sauvez-vous",
                  "es": "Adivina y sálvate"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Giữ hồ sơ người dùng chung",
                  "en": "Keep shared people records",
                  "zh": "保留共享人员档案",
                  "th": "เก็บข้อมูลบุคลากรร่วม",
                  "id": "Jaga data orang bersama",
                  "ms": "Jaga data orang bersama",
                  "fr": "Conservez une trace d’un utilisateur commun",
                  "es": "Lleva un registro de un usuario común"
                },
                "correct": true
              }
            ],
            "explanation": {
              "vi": "Giữ hồ sơ người dùng chung — tránh trùng nhân sự, giáo viên và học viên",
              "en": "Keep shared people records — it avoids duplicate staff, teachers, and students",
              "zh": "保留共享人员档案 — 这样避免员工、教师和学生重复",
              "th": "เก็บข้อมูลบุคลากรร่วม — ช่วยเลี่ยงข้อมูลคน ครู และนักเรียนซ้ำ",
              "id": "Jaga data orang bersama — ini mencegah data staf, guru, dan siswa ganda",
              "ms": "Jaga data orang bersama — ini mencegah data staf, guru dan pelajar berganda",
              "fr": "Conservez des enregistrements utilisateurs partagés — évitez la duplication du personnel, des enseignants et des élèves",
              "es": "Mantén registros compartidos de usuarios: evita la duplicación de personal, profesores y estudiantes"
            }
          },
          {
            "question": {
              "vi": "Chủ tổ hợp và khu vận hành: tình huống 4, lựa chọn đúng là gì?",
              "en": "Complex owner and operating areas: in situation 4, what is the right choice?",
              "zh": "综合体负责人和运营区域：情境 4，正确做法是什么？",
              "th": "เจ้าของคอมเพล็กซ์และพื้นที่ปฏิบัติงาน: สถานการณ์ 4 ควรเลือกอะไร?",
              "id": "Pemilik kompleks dan area operasional: pada situasi 4, pilihan yang benar apa?",
              "ms": "Pemilik kompleks dan kawasan operasi: dalam situasi 4, pilihan yang betul apa?",
              "fr": "Propriétaire du complexe et de la zone d’exploitation : situation 4, quel est le bon choix ?",
              "es": "Propietario del complejo y de la zona de operación: situación 4, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Kiểm sức chứa vận hành trước",
                  "en": "Check operating capacity first",
                  "zh": "先检查运营承载能力",
                  "th": "ตรวจความพร้อมปฏิบัติงานก่อน",
                  "id": "Cek kapasitas operasional lebih dulu",
                  "ms": "Semak kapasiti operasi dahulu",
                  "fr": "Test de capacité préopératoire",
                  "es": "Prueba de capacidad preoperatoria"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đăng công khai khi chưa kiểm",
                  "en": "Publish before checking",
                  "zh": "未检查就公开发布",
                  "th": "เผยแพร่ก่อนตรวจ",
                  "id": "Menerbitkan sebelum memeriksa",
                  "ms": "Menerbitkan sebelum menyemak",
                  "fr": "Publié publiquement lorsqu’il n’est pas vérifié",
                  "es": "Publicado públicamente cuando no se revisa"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Bỏ qua vì chưa ai hỏi",
                  "en": "Ignore it because nobody asked",
                  "zh": "没人问就忽略",
                  "th": "ไม่สนใจเพราะยังไม่มีใครถาม",
                  "id": "Mengabaikan karena belum ada yang bertanya",
                  "ms": "Mengabaikan kerana belum ada yang bertanya",
                  "fr": "Passez votre tour car personne ne vous a demandé",
                  "es": "Sáltalo porque nadie ha preguntado"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Sửa mọi khu cùng lúc",
                  "en": "Edit every area at once",
                  "zh": "一次修改所有区域",
                  "th": "แก้ทุกพื้นที่พร้อมกัน",
                  "id": "Mengubah semua area sekaligus",
                  "ms": "Mengubah semua kawasan serentak",
                  "fr": "Corrigez toutes les zones en même temps",
                  "es": "Arregla todas las zonas a la vez"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Kiểm sức chứa vận hành trước — khu mới cần người, tiền và hỗ trợ",
              "en": "Check operating capacity first — a new area needs people, money flow, and support",
              "zh": "先检查运营承载能力 — 新区需要人员、收款和支持",
              "th": "ตรวจความพร้อมปฏิบัติงานก่อน — พื้นที่ใหม่ต้องมีคน เงิน และการช่วยเหลือ",
              "id": "Cek kapasitas operasional lebih dulu — area baru perlu orang, alur uang, dan bantuan",
              "ms": "Semak kapasiti operasi dahulu — kawasan baru perlu orang, aliran wang dan bantuan",
              "fr": "Inspection préopérationnelle de la capacité — Nouvelle zone a besoin de personnel, d’argent et de soutien",
              "es": "Inspección de capacidad preoperatoria — Nueva Zona necesita personal, dinero y apoyo"
            }
          },
          {
            "question": {
              "vi": "Chủ tổ hợp và khu vận hành: tình huống 5, lựa chọn đúng là gì?",
              "en": "Complex owner and operating areas: in situation 5, what is the right choice?",
              "zh": "综合体负责人和运营区域：情境 5，正确做法是什么？",
              "th": "เจ้าของคอมเพล็กซ์และพื้นที่ปฏิบัติงาน: สถานการณ์ 5 ควรเลือกอะไร?",
              "id": "Pemilik kompleks dan area operasional: pada situasi 5, pilihan yang benar apa?",
              "ms": "Pemilik kompleks dan kawasan operasi: dalam situasi 5, pilihan yang betul apa?",
              "fr": "Propriétaire du complexe et de la zone d’exploitation : situation 5, quel est le bon choix ?",
              "es": "Propietario del complejo y de la zona operativa: situación 5, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Thu tiền ngoài hệ thống",
                  "en": "Collect money outside the system",
                  "zh": "在系统外收款",
                  "th": "เก็บเงินนอกระบบ",
                  "id": "Menerima uang di luar sistem",
                  "ms": "Menerima wang di luar sistem",
                  "fr": "Collecter de l’argent en dehors du système",
                  "es": "Recaudación de dinero fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tạm dừng khu có lý do rõ",
                  "en": "Pause an area with a clear reason",
                  "zh": "暂停区域要有明确原因",
                  "th": "พักพื้นที่พร้อมเหตุผลชัด",
                  "id": "Jeda area dengan alasan jelas",
                  "ms": "Jeda kawasan dengan sebab jelas",
                  "fr": "Suspension de la zone pour une raison claire",
                  "es": "Suspensión de la zona por una razón clara"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự đoán rồi lưu",
                  "en": "Guess and save",
                  "zh": "猜测后保存",
                  "th": "เดาแล้วบันทึก",
                  "id": "Menebak lalu menyimpan",
                  "ms": "Meneka lalu menyimpan",
                  "fr": "Devinez et sauvez-vous",
                  "es": "Adivina y sálvate"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xóa dữ liệu cũ để làm lại",
                  "en": "Delete old data and restart",
                  "zh": "删除旧资料后重做",
                  "th": "ลบข้อมูลเก่าแล้วเริ่มใหม่",
                  "id": "Menghapus data lama lalu mulai ulang",
                  "ms": "Memadam data lama lalu mula semula",
                  "fr": "Supprimer les anciennes données pour la refonte",
                  "es": "Eliminar datos antiguos para rehacer"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tạm dừng khu có lý do rõ — người sau biết vì sao khu chưa nhận khách",
              "en": "Pause an area with a clear reason — the next person knows why it is not receiving customers",
              "zh": "暂停区域要有明确原因 — 后续人员会知道为何暂不接待客户",
              "th": "พักพื้นที่พร้อมเหตุผลชัด — คนถัดไปรู้ว่าทำไมยังไม่รับลูกค้า",
              "id": "Jeda area dengan alasan jelas — orang berikutnya tahu mengapa belum menerima pelanggan",
              "ms": "Jeda kawasan dengan sebab jelas — orang seterusnya tahu mengapa belum menerima pelanggan",
              "fr": "Mettez la zone en pause pour une bonne raison — ce dernier sait pourquoi le district n’a pas accepté de visiteurs",
              "es": "Pausa la zona por una buena razón: esta última sabe por qué el distrito no ha aceptado visitas"
            }
          },
          {
            "question": {
              "vi": "Chủ tổ hợp và khu vận hành: tình huống 6, lựa chọn đúng là gì?",
              "en": "Complex owner and operating areas: in situation 6, what is the right choice?",
              "zh": "综合体负责人和运营区域：情境 6，正确做法是什么？",
              "th": "เจ้าของคอมเพล็กซ์และพื้นที่ปฏิบัติงาน: สถานการณ์ 6 ควรเลือกอะไร?",
              "id": "Pemilik kompleks dan area operasional: pada situasi 6, pilihan yang benar apa?",
              "ms": "Pemilik kompleks dan kawasan operasi: dalam situasi 6, pilihan yang betul apa?",
              "fr": "Propriétaire du complexe et de la zone d’exploitation : situation 6, quel est le bon choix ?",
              "es": "Propietario del complejo y de la zona operativa: situación 6, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Bỏ qua vì chưa ai hỏi",
                  "en": "Ignore it because nobody asked",
                  "zh": "没人问就忽略",
                  "th": "ไม่สนใจเพราะยังไม่มีใครถาม",
                  "id": "Mengabaikan karena belum ada yang bertanya",
                  "ms": "Mengabaikan kerana belum ada yang bertanya",
                  "fr": "Passez votre tour car personne ne vous a demandé",
                  "es": "Sáltalo porque nadie ha preguntado"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Sửa mọi khu cùng lúc",
                  "en": "Edit every area at once",
                  "zh": "一次修改所有区域",
                  "th": "แก้ทุกพื้นที่พร้อมกัน",
                  "id": "Mengubah semua area sekaligus",
                  "ms": "Mengubah semua kawasan serentak",
                  "fr": "Corrigez toutes les zones en même temps",
                  "es": "Arregla todas las zonas a la vez"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gắn mỗi khu với người phụ trách",
                  "en": "Link each area to an owner",
                  "zh": "给每个区域绑定负责人",
                  "th": "ผูกทุกพื้นที่กับผู้รับผิดชอบ",
                  "id": "Hubungkan tiap area dengan pemilik",
                  "ms": "Hubungkan setiap kawasan dengan pemilik",
                  "fr": "Attachez chaque zone à la personne responsable",
                  "es": "Adjunta cada zona a la persona responsable"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Đăng công khai khi chưa kiểm",
                  "en": "Publish before checking",
                  "zh": "未检查就公开发布",
                  "th": "เผยแพร่ก่อนตรวจ",
                  "id": "Menerbitkan sebelum memeriksa",
                  "ms": "Menerbitkan sebelum menyemak",
                  "fr": "Publié publiquement lorsqu’il n’est pas vérifié",
                  "es": "Publicado públicamente cuando no se revisa"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Gắn mỗi khu với người phụ trách — mọi phản hồi cần nơi chịu trách nhiệm",
              "en": "Link each area to an owner — every issue needs an accountable place",
              "zh": "给每个区域绑定负责人 — 每个问题都需要责任归属",
              "th": "ผูกทุกพื้นที่กับผู้รับผิดชอบ — ทุกปัญหาต้องมีผู้รับผิดชอบ",
              "id": "Hubungkan tiap area dengan pemilik — setiap masalah perlu penanggung jawab",
              "ms": "Hubungkan setiap kawasan dengan pemilik — setiap isu perlu penanggungjawab",
              "fr": "Attachez chaque quartier à la personne responsable — chaque réponse a besoin d’un lieu responsable",
              "es": "Vincula cada barrio a la persona responsable: toda respuesta necesita un lugar responsable"
            }
          }
        ]
      }
    },
    {
      "slug": "zone-delegation-capabilities",
      "title": {
        "vi": "Giao việc an toàn cho khu",
        "en": "Safe area delegation",
        "zh": "安全分配区域工作",
        "th": "มอบหมายงานพื้นที่อย่างปลอดภัย",
        "id": "Delegasi area yang aman",
        "ms": "Delegasi kawasan yang selamat",
        "fr": "Attribuer le travail en toute sécurité à la zone",
        "es": "Asignar trabajo de forma segura a la zona"
      },
      "accessPolicy": "COMPLEX_ROOT",
      "lessons": [
        {
          "slug": "zone-delegation-and-guardrails",
          "title": {
            "vi": "Bản đồ phần việc được giao",
            "en": "Map assigned duties",
            "zh": "分配职责地图",
            "th": "แผนที่หน้าที่ที่มอบหมาย",
            "id": "Peta tugas yang diberikan",
            "ms": "Peta tugas yang diberi",
            "fr": "Carte des tâches assignées",
            "es": "Mapa de tareas asignadas"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Bản đồ phần việc được giao\n\n### Bản đồ phần việc được giao\n\nKhu chỉ nên làm những phần việc đã được chủ tổ hợp giao rõ. Có khu được xử lý lịch và điểm danh, có khu được xem doanh thu, có khu chỉ nhận thông báo và phản hồi. Bản đồ phần việc giúp chủ tổ hợp nói chuyện dễ hiểu với từng đội: ai được làm gì, làm đến đâu, và việc nào phải chuyển lên chủ tổ hợp. Đây không phải câu chuyện kỹ thuật; đây là cách chia trách nhiệm để không ai làm quá quyền.\n\n#### Thông tin cần nhìn\n\nHãy đọc từng nhóm việc: lớp, học viên, điểm danh, tài chính, thông báo, báo cáo và chứng chỉ. Với mỗi nhóm, kiểm khu nào được thao tác, khu nào chỉ được xem, và ai duyệt khi cần thay đổi lớn.\n\n#### Quy trình thao tác\n\n- Chọn khu cần kiểm.\n- Mở nhóm phần việc được giao.\n- Xác định quyền xem và quyền thao tác.\n- Ghi việc cần chủ tổ hợp duyệt.\n- Thông báo lại cho khu bằng câu dễ hiểu.\n\n#### Lỗi cần tránh\n\nĐừng cấp một lần quá rộng để khỏi phải quay lại. Quyền rộng làm khu dễ sửa nhầm dữ liệu, còn chủ tổ hợp khó biết ai đã đổi điều gì.\n\n### Kiểm quyền ngay khi thao tác\n\nNgười vận hành không cần hiểu cơ chế kỹ thuật phía sau. Chỉ cần hiểu rằng hệ thống sẽ kiểm quyền ngay lúc họ mở màn hình, bấm lưu hoặc xác nhận. Nếu thao tác bị chặn, đó thường là dấu hiệu khu chưa được giao phần việc, dữ liệu chưa thuộc khu, hoặc chức năng phải do chủ tổ hợp xử lý. Cách phản hồi tốt là ghi màn hình, khu, việc muốn làm và gửi người có quyền.\n\n#### Thông tin cần nhìn\n\nKhi bị chặn, cần nhìn thông báo, tên khu, màn hình đang mở, bản ghi liên quan và người có thể duyệt. Đừng xem lỗi quyền như lỗi máy ngay lập tức; trước tiên hãy kiểm xem thao tác có đúng phần việc được giao không.\n\n#### Quy trình thao tác\n\n- Đọc thông báo bị chặn.\n- Ghi khu và màn hình đang thao tác.\n- Kiểm việc đó có thuộc khu không.\n- Nếu đúng nhu cầu, gửi người có quyền duyệt.\n- Không thử vòng bằng tài khoản khác.\n\n#### Lỗi cần tránh\n\nĐừng chia sẻ mật khẩu hoặc mượn tài khoản chủ tổ hợp để làm nhanh. Làm vậy mất dấu trách nhiệm và khiến lỗi nhỏ thành rủi ro lớn.\n\n### Mở thêm phần việc theo thứ tự\n\nKhi một khu vận hành tốt hơn, chủ tổ hợp có thể giao thêm phần việc. Nhưng mở quyền nên đi theo thứ tự: trước hết cho xem dữ liệu, sau đó cho cập nhật việc hằng ngày, cuối cùng mới cho xác nhận các việc ảnh hưởng tiền, chứng chỉ hoặc thông báo rộng. Thứ tự này giúp khu học dần và giúp chủ tổ hợp vẫn kiểm soát được rủi ro.\n\n#### Thông tin cần nhìn\n\nHãy nhìn mức độ ổn định của khu: dữ liệu có sạch không, nhân sự có ghi chú đủ không, phản hồi có được xử lý đúng hạn không, và các sai lệch tiền có được gửi lên đúng người không. Nếu chưa ổn, đừng mở phần việc nhạy cảm.\n\n#### Quy trình thao tác\n\n- Bắt đầu bằng quyền xem.\n- Cho cập nhật việc hằng ngày khi dữ liệu ổn.\n- Giữ việc tiền và chứng chỉ ở bước duyệt.\n- Theo dõi lỗi trong tuần đầu.\n- Thu hẹp lại nếu khu chưa sẵn sàng.\n\n#### Lỗi cần tránh\n\nĐừng mở tất cả quyền trong một ngày rồi mới đào tạo sau. Người mới sẽ bối rối, còn chủ tổ hợp khó biết lỗi đến từ thiếu kỹ năng hay thiếu quy trình.\n\n### Gửi thông báo đúng khu\n\nThông báo trong tổ hợp rất dễ gửi nhầm vì chủ tổ hợp nhìn được nhiều khu. Một tin nghỉ học, đổi cổng vào, đổi sân hoặc nhắc thanh toán chỉ nên đến đúng phụ huynh, học viên hoặc nhân sự liên quan. Trước khi gửi, người vận hành cần tự hỏi: tin này thuộc khu nào, lớp nào, nhóm người nào, và có thông tin riêng tư nào không. Cẩn thận ở bước này giúp tránh làm phiền toàn bộ tổ hợp.\n\n#### Thông tin cần nhìn\n\nKiểm tiêu đề, nội dung, khu nhận, lớp nhận, nhóm người nhận, thời gian gửi và dữ liệu riêng tư. Nếu tin liên quan tiền, lịch cá nhân hoặc hồ sơ học viên, cần gửi càng hẹp càng tốt.\n\n#### Quy trình thao tác\n\n- Chọn đúng khu trước.\n- Lọc lớp hoặc nhóm người nhận.\n- Đọc lại nội dung có dữ liệu riêng tư không.\n- Gửi thử nội bộ nếu tin quan trọng.\n- Sau khi gửi, kiểm phản hồi đầu tiên.\n\n#### Lỗi cần tránh\n\nĐừng dùng thông báo toàn tổ hợp để xử lý việc của một lớp. Tin càng rộng, khả năng gây hiểu nhầm càng cao.",
            "en": "## Map assigned duties\n\n### Map assigned duties\n\nEach area should handle only clearly assigned duties. The map explains who can do what and what must return to the complex owner.\n\n#### What to check\n\nCheck classes, students, attendance, finance, notices, reports, and certificates by area.\n\n#### Operating steps\n\n- Choose the area.\n- Open assigned duty groups.\n- Separate view and action rights.\n- Record owner approvals needed.\n- Explain clearly to the area.\n\n#### Mistake to avoid\n\nDo not grant broad access just to avoid follow-up. Broad access makes mistaken edits harder to trace.\n\n### Check access during work\n\nUsers do not need technical details. They should know access is checked when opening, saving, or confirming work.\n\n#### What to check\n\nCheck the message, area, screen, related record, and approver.\n\n#### Operating steps\n\n- Read the blocked message.\n- Record area and screen.\n- Check whether the work belongs to the area.\n- Ask the approver if needed.\n- Do not bypass with another account.\n\n#### Mistake to avoid\n\nDo not share passwords or borrow the owner account. It hides accountability and turns small issues into major risk.\n\n### Add duties in the right order\n\nWhen an area matures, duties can grow step by step: view, daily updates, then sensitive confirmations.\n\n#### What to check\n\nCheck data quality, staff notes, timely responses, and money differences.\n\n#### Operating steps\n\n- Start with view access.\n- Allow daily updates when data is stable.\n- Keep money and certificates approved.\n- Watch errors in the first week.\n- Reduce access if not ready.\n\n#### Mistake to avoid\n\nDo not open every duty in one day and train later. It creates confusion and unclear accountability.\n\n### Send notices to the right area\n\nNotices are easy to mis-send because the owner sees many areas. Always choose the right area, class, and audience.\n\n#### What to check\n\nCheck title, content, area, class, audience, time, and private data.\n\n#### Operating steps\n\n- Choose the area first.\n- Filter class or audience.\n- Review private data.\n- Test internally if important.\n- Check first responses.\n\n#### Mistake to avoid\n\nDo not use a whole-complex notice for one class. The broader the notice, the higher the confusion risk.",
            "zh": "## 分配职责地图\n\n### 分配职责地图\n\n每个区域只应处理明确分配的职责。职责地图说明谁能做什么，哪些事项必须交回综合体负责人。\n\n#### 需要查看的信息\n\n按区域检查班级、学生、考勤、财务、通知、报表和证书。\n\n#### 操作步骤\n\n- 选择区域。\n- 打开分配职责组。\n- 区分查看和操作权限。\n- 记录需负责人批准的事项。\n- 清楚回复区域。\n\n#### 需要避免的错误\n\n不要为了省事而一次开太宽权限。权限过宽会让误改更难追踪。\n\n### 操作时检查权限\n\n使用者不需要理解技术细节，只需知道打开、保存或确认时都会检查权限。\n\n#### 需要查看的信息\n\n查看提示、区域、页面、相关记录和审批人。\n\n#### 操作步骤\n\n- 阅读拦截提示。\n- 记录区域和页面。\n- 检查工作是否属于该区域。\n- 必要时请审批人处理。\n- 不要用其他账号绕过。\n\n#### 需要避免的错误\n\n不要共享密码或借用负责人账号。这样会隐藏责任，让小问题变成大风险。\n\n### 按顺序增加职责\n\n区域成熟后可以逐步增加职责：先查看，再日常更新，最后处理敏感确认。\n\n#### 需要查看的信息\n\n检查资料质量、人员备注、回复是否及时，以及金额差异处理。\n\n#### 操作步骤\n\n- 先开放查看。\n- 资料稳定后允许日常更新。\n- 金钱和证书保留审批。\n- 第一周观察错误。\n- 未准备好则收窄权限。\n\n#### 需要避免的错误\n\n不要一天内开完所有职责再培训。这样会造成混乱，也难以判断责任。\n\n### 向正确区域发送通知\n\n负责人能看到多个区域，因此通知容易误发。务必选择正确区域、班级和对象。\n\n#### 需要查看的信息\n\n检查标题、内容、区域、班级、对象、时间和隐私资料。\n\n#### 操作步骤\n\n- 先选区域。\n- 筛选班级或对象。\n- 检查隐私资料。\n- 重要通知先内部测试。\n- 发送后查看最早反馈。\n\n#### 需要避免的错误\n\n不要用全综合体通知处理一个班的问题。通知越广，误解风险越高。",
            "th": "## แผนที่หน้าที่ที่มอบหมาย\n\n### แผนที่หน้าที่ที่มอบหมาย\n\nแต่ละพื้นที่ควรทำเฉพาะงานที่ได้รับมอบชัดเจน แผนที่หน้าที่บอกว่าใครทำอะไรได้และเรื่องใดต้องส่งกลับเจ้าของ\n\n#### ข้อมูลที่ต้องดู\n\nตรวจคลาส นักเรียน เช็กชื่อ การเงิน ประกาศ รายงาน และใบรับรองตามพื้นที่\n\n#### ขั้นตอนการทำงาน\n\n- เลือกพื้นที่\n- เปิดกลุ่มหน้าที่ที่มอบ\n- แยกสิทธิ์ดูและสิทธิ์ทำ\n- จดงานที่ต้องให้เจ้าของอนุมัติ\n- อธิบายกลับให้ชัด\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าเปิดสิทธิ์กว้างเพียงเพื่อไม่ต้องกลับมาแก้ สิทธิ์กว้างทำให้ตามรอยการแก้ผิดยาก\n\n### ตรวจสิทธิ์ขณะทำงาน\n\nผู้ใช้ไม่ต้องรู้เทคนิค แค่รู้ว่าระบบตรวจสิทธิ์เมื่อเปิด บันทึก หรือยืนยันงาน\n\n#### ข้อมูลที่ต้องดู\n\nตรวจข้อความ พื้นที่ หน้า ข้อมูลที่เกี่ยวข้อง และผู้อนุมัติ\n\n#### ขั้นตอนการทำงาน\n\n- อ่านข้อความที่ถูกบล็อก\n- จดพื้นที่และหน้า\n- ตรวจว่างานอยู่ในพื้นที่หรือไม่\n- ถ้าจำเป็นให้ขอผู้อนุมัติ\n- อย่าใช้บัญชีอื่นเลี่ยง\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าแชร์รหัสผ่านหรือยืมบัญชีเจ้าของ เพราะทำให้ความรับผิดชอบหายและเสี่ยงมากขึ้น\n\n### เพิ่มหน้าที่ตามลำดับ\n\nเมื่อพื้นที่พร้อมขึ้น ให้เพิ่มหน้าที่ทีละขั้น: ดูข้อมูล อัปเดตประจำวัน แล้วค่อยยืนยันเรื่องสำคัญ\n\n#### ข้อมูลที่ต้องดู\n\nตรวจคุณภาพข้อมูล โน้ตพนักงาน การตอบตรงเวลา และส่วนต่างเงิน\n\n#### ขั้นตอนการทำงาน\n\n- เริ่มจากสิทธิ์ดู\n- เมื่อข้อมูลนิ่งจึงให้แก้ประจำวัน\n- เรื่องเงินและใบรับรองให้มีอนุมัติ\n- ดูข้อผิดพลาดสัปดาห์แรก\n- ถ้ายังไม่พร้อมให้ลดสิทธิ์\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าเปิดทุกหน้าที่ในวันเดียวแล้วค่อยสอน จะทำให้สับสนและหาความรับผิดชอบยาก\n\n### ส่งประกาศให้ถูกพื้นที่\n\nเจ้าของเห็นหลายพื้นที่จึงส่งประกาศผิดได้ง่าย ต้องเลือกพื้นที่ คลาส และผู้รับให้ถูก\n\n#### ข้อมูลที่ต้องดู\n\nตรวจหัวข้อ เนื้อหา พื้นที่ คลาส ผู้รับ เวลา และข้อมูลส่วนตัว\n\n#### ขั้นตอนการทำงาน\n\n- เลือกพื้นที่ก่อน\n- กรองคลาสหรือผู้รับ\n- ตรวจข้อมูลส่วนตัว\n- เรื่องสำคัญให้ทดสอบภายใน\n- หลังส่งดูการตอบแรก\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าใช้ประกาศทั้งคอมเพล็กซ์กับเรื่องของคลาสเดียว ยิ่งกว้างยิ่งเสี่ยงสับสน",
            "id": "## Peta tugas yang diberikan\n\n### Peta tugas yang diberikan\n\nSetiap area hanya menangani tugas yang diberikan jelas. Peta tugas menjelaskan siapa boleh melakukan apa dan apa yang kembali ke pemilik.\n\n#### Informasi yang perlu dilihat\n\nCek kelas, siswa, absensi, keuangan, pemberitahuan, laporan, dan sertifikat per area.\n\n#### Langkah kerja\n\n- Pilih area.\n- Buka kelompok tugas.\n- Pisahkan hak lihat dan hak tindakan.\n- Catat persetujuan pemilik yang dibutuhkan.\n- Jelaskan ke area dengan mudah.\n\n#### Kesalahan yang perlu dihindari\n\nJangan memberi akses luas hanya agar tidak perlu kembali. Akses luas membuat salah ubah sulit dilacak.\n\n### Cek akses saat bekerja\n\nPengguna tidak perlu detail teknis. Akses dicek saat membuka, menyimpan, atau mengonfirmasi pekerjaan.\n\n#### Informasi yang perlu dilihat\n\nCek pesan, area, layar, data terkait, dan pemberi persetujuan.\n\n#### Langkah kerja\n\n- Baca pesan yang diblokir.\n- Catat area dan layar.\n- Cek apakah kerja milik area.\n- Minta persetujuan bila perlu.\n- Jangan melewati dengan akun lain.\n\n#### Kesalahan yang perlu dihindari\n\nJangan berbagi sandi atau meminjam akun pemilik. Tanggung jawab hilang dan risiko membesar.\n\n### Menambah tugas dengan urutan benar\n\nSaat area makin siap, tugas ditambah bertahap: melihat, memperbarui harian, lalu konfirmasi sensitif.\n\n#### Informasi yang perlu dilihat\n\nCek kualitas data, catatan staf, respons tepat waktu, dan selisih uang.\n\n#### Langkah kerja\n\n- Mulai dari akses lihat.\n- Izinkan pembaruan harian saat data stabil.\n- Uang dan sertifikat tetap disetujui.\n- Pantau kesalahan minggu pertama.\n- Kurangi akses jika belum siap.\n\n#### Kesalahan yang perlu dihindari\n\nJangan membuka semua tugas dalam satu hari lalu melatih belakangan. Itu membuat bingung dan tanggung jawab kabur.\n\n### Mengirim pemberitahuan ke area tepat\n\nPemberitahuan mudah salah kirim karena pemilik melihat banyak area. Pilih area, kelas, dan penerima yang tepat.\n\n#### Informasi yang perlu dilihat\n\nCek judul, isi, area, kelas, penerima, waktu, dan data pribadi.\n\n#### Langkah kerja\n\n- Pilih area dulu.\n- Saring kelas atau penerima.\n- Tinjau data pribadi.\n- Uji internal bila penting.\n- Cek respons pertama.\n\n#### Kesalahan yang perlu dihindari\n\nJangan memakai pemberitahuan seluruh kompleks untuk satu kelas. Makin luas, makin mudah bingung.",
            "ms": "## Peta tugas yang diberi\n\n### Peta tugas yang diberi\n\nSetiap kawasan hanya mengurus tugas yang diberi jelas. Peta tugas menerangkan siapa boleh membuat apa dan apa yang kembali kepada pemilik.\n\n#### Maklumat yang perlu dilihat\n\nSemak kelas, pelajar, kehadiran, kewangan, notis, laporan dan sijil mengikut kawasan.\n\n#### Langkah kerja\n\n- Pilih kawasan.\n- Buka kumpulan tugas.\n- Pisahkan hak lihat dan hak tindakan.\n- Catat kelulusan pemilik yang diperlukan.\n- Terangkan kepada kawasan dengan mudah.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan memberi akses luas hanya supaya tidak perlu kembali. Akses luas membuat salah ubah sukar dikesan.\n\n### Semak akses semasa bekerja\n\nPengguna tidak perlu butiran teknikal. Akses disemak semasa membuka, menyimpan atau mengesahkan kerja.\n\n#### Maklumat yang perlu dilihat\n\nSemak mesej, kawasan, skrin, data berkaitan dan pemberi kelulusan.\n\n#### Langkah kerja\n\n- Baca mesej yang disekat.\n- Catat kawasan dan skrin.\n- Semak sama ada kerja milik kawasan.\n- Minta kelulusan jika perlu.\n- Jangan memintas dengan akaun lain.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan berkongsi kata laluan atau meminjam akaun pemilik. Tanggungjawab hilang dan risiko membesar.\n\n### Menambah tugas dengan urutan betul\n\nApabila kawasan makin siap, tugas ditambah berperingkat: melihat, mengemas kini harian, lalu pengesahan sensitif.\n\n#### Maklumat yang perlu dilihat\n\nSemak kualiti data, nota staf, respons tepat masa dan beza wang.\n\n#### Langkah kerja\n\n- Mula dengan akses lihat.\n- Benarkan kemas kini harian apabila data stabil.\n- Wang dan sijil tetap diluluskan.\n- Pantau kesalahan minggu pertama.\n- Kurangkan akses jika belum siap.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan membuka semua tugas dalam satu hari lalu melatih kemudian. Itu membuat keliru dan tanggungjawab kabur.\n\n### Menghantar notis ke kawasan tepat\n\nNotis mudah tersalah hantar kerana pemilik melihat banyak kawasan. Pilih kawasan, kelas dan penerima yang tepat.\n\n#### Maklumat yang perlu dilihat\n\nSemak tajuk, isi, kawasan, kelas, penerima, masa dan data peribadi.\n\n#### Langkah kerja\n\n- Pilih kawasan dahulu.\n- Tapis kelas atau penerima.\n- Semak data peribadi.\n- Uji dalaman jika penting.\n- Semak respons pertama.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan guna notis seluruh kompleks untuk satu kelas. Makin luas, makin mudah keliru.",
            "fr": "## Carte des tâches assignées\n\n### Carte des tâches assignées\n\nLa zone ne doit effectuer que les parties du travail clairement attribuées par le propriétaire du complexe. Certaines zones sont traitées avec des calendriers et des fréquentations, d’autres peuvent consulter les revenus, et certaines ne reçoivent que des notifications et des retours. La carte des tâches aide le propriétaire du complexe à communiquer facilement avec chaque équipe : qui peut faire quoi, jusqu’où et quoi doit être transféré au propriétaire du complexe. Ce n’est pas une histoire technique ; c’est une manière de répartir les responsabilités afin que personne ne dépasse son autorité. \n\n#### Informations à examiner\n\nLisez chaque groupe de travail : cours, élèves, assiduité, finances, avis, rapports et certificats. Pour chaque groupe, quels districts sont manipulés, lesquels ne sont consultés que et qui approuve quand des changements majeurs sont nécessaires. \n\n#### Processus d’opération\n\n- Sélectionne la zone à vérifier. \n- Ouvrir le groupe de tâches assigné. \n- Définir les permissions de vue et d’opération. \n- Notez les tâches qui doivent être approuvées par le propriétaire du complexe. \n- Notifier le district par des phrases faciles à comprendre. \n\n#### Erreurs à éviter\n\nN’accordez pas un seul temps trop large pour éviter de devoir revenir en arrière. Les permissions larges facilitent la correction des données erronées, et il est difficile pour le propriétaire du complexe de savoir qui a changé quoi. \n\n### Contrôle direct dès que tu opères\n\nL’opérateur n’a pas besoin de comprendre le mécanisme technique qui la sous-tend. Il faut simplement comprendre que le système vérifiera l’autorisation dès qu’il ouvrira l’écran, cliquera sur enregistrer ou confirmera. Si l’opération est bloquée, c’est généralement un signe que la zone n’a pas été assignée à la tâche, que les données ne sont pas dans la zone, ou que la fonction doit être prise en charge par le propriétaire du complexe. Une bonne façon de répondre est d’enregistrer l’écran, la zone et la tâche que vous souhaitez effectuer, puis de l’envoyer à la personne ayant l’autorisation. \n\n#### Informations à examiner\n\nEn cas de blocage, regardez la notification, le nom de la zone, l’écran ouvert, l’enregistrement associé, et qui peut naviguer. Ne considérez pas immédiatement les erreurs d’autorisation comme des erreurs de machine ; vérifiez d’abord que l’opération est correcte pour le travail assigné. \n\n#### Processus d’opération\n\n- Lire les notifications bloquées. \n- Enregistrez la zone et l’écran fonctionne. \n- Si le poste est dans la région. \n- Si le besoin est nécessaire, envoyez-le à la personne qui a le droit d’approuver. \n- Ne tentez pas la partie avec un autre compte. \n\n#### Erreurs à éviter\n\nNe partagez pas de mots de passe ni n’empruntez un compte maître combiné pour le faire rapidement. Cela fait perdre de vue la responsabilité et transforme de petites erreurs en gros risques. \n\n### Ouvrez plus de tâches dans l’ordre\n\nQuand une zone fonctionne mieux, le propriétaire du complexe peut attribuer plus de travail. Mais l’ouverture des autorisations doit être nécessaire : d’abord pour consulter les données, puis pour mettre à jour le travail quotidien, et enfin pour confirmer les éléments qui affectent l’argent, les certificats ou les avis publics. Cet ordre aide progressivement le district scolaire et permet au propriétaire du complexe de continuer à contrôler le risque. \n\n#### Informations à examiner\n\nRegardez la stabilité du district : les données sont-elles propres, le personnel prend-il suffisamment de notes, les retours sont traités à temps, et la différence d’argent est-elle envoyée aux bonnes personnes. Si ce n’est pas correct, n’ouvrez pas la section sensible. \n\n#### Processus d’opération\n\n- Commencez par les autorisations de visionnage. \n- Donner des mises à jour quotidiennes lorsque les données sont en ordre. \n- Garder l’argent et les certificats à l’étape d’approbation. \n- Erreurs de suivi la première semaine. \n- Rétrécis si la zone n’est pas prête. \n\n#### Erreurs à éviter\n\nN’ouvrez pas toutes les permissions en une journée puis ne formez pas plus tard. Les débutants seront confus, et les propriétaires complexes auront du mal à comprendre que les erreurs viennent d’un manque de compétences ou de processus. \n\n### Envoyez des notifications dans la bonne zone\n\nLes notifications dans le complexe sont faciles à envoyer par erreur car le propriétaire du complexe peut voir de nombreuses zones. Un message d’absence, de changement d’entrée, de changement de cour ou un rappel de paiement ne doit être adressé qu’au bon parent, élève ou personnel concerné. Avant d’envoyer, l’opérateur doit se demander : quelle zone, classe, groupe de personnes, et s’il contient des informations privées. Être prudent à cette étape permet d’éviter de perturber l’ensemble du complexe. \n\n#### Informations à examiner\n\nVérifiez le titre, le contenu, la zone d’accueil, la classe d’accueil, le groupe de destinataires, l’heure d’envoi et les données privées. Si l’actualité concerne l’argent, des calendriers personnels ou des profils d’étudiants, envoyez aussi précisément que possible. \n\n#### Processus d’opération\n\n- Choisissez d’abord la bonne zone. \n- Filtrer les classes ou groupes des destinataires. \n- Relire le contenu contenant des données privées. \n- Envoyer un test interne si la nouvelle est importante. \n- Après soumission, vérifiez la première réponse. \n\n#### Erreurs à éviter\n\nN’utilisez pas une combinaison de messages pour gérer le travail d’une classe. Plus l’histoire est large, plus le risque de malentendu est élevé.",
            "es": "## Mapa de tareas asignadas\n\n### Mapa de tareas asignadas\n\nLa zona solo debe realizar las partes del trabajo que hayan sido claramente asignadas por el propietario del complejo. Algunas áreas se procesan con calendarios y asistencia, otras pueden ver los ingresos y otras solo reciben notificaciones y retroalimentación. El mapa de tareas ayuda al propietario del complejo a comunicarse fácilmente con cada equipo: quién puede hacer qué, hasta dónde y qué debe transferirse al propietario del complejo. Esto no es una historia técnica; es una forma de dividir responsabilidades para que nadie sobrepase su autoridad. \n\n#### Información a tener en cuenta\n\nLee cada grupo de trabajo: clases, estudiantes, asistencia, finanzas, avisos, informes y certificados. Para cada grupo, qué distritos se manipulan, cuáles solo se ven y quién aprueba cuando se necesitan cambios importantes. \n\n#### Proceso de Operación\n\n- Selecciona la zona para comprobar. \n- Abrir el grupo de tareas asignado. \n- Definir permisos de vista y operación. \n- Anotar las tareas que deben ser aprobadas por el propietario del complejo. \n- Notificar al distrito con frases fáciles de entender. \n\n#### Errores que evitar\n\nNo concedas un solo tiempo demasiado amplio para evitar tener que volver atrás. Los permisos amplios facilitan corregir datos erróneos, y es difícil para el propietario del complejo saber quién ha cambiado qué. \n\n### Control correcto en cuanto operes\n\nEl operador no necesita entender el mecanismo técnico detrás de ella. Solo entiende que el sistema comprobará el permiso en cuanto abra la pantalla, haga clic en guardar o confirme. Si la operación está bloqueada, normalmente es una señal de que la zona no ha sido asignada a la tarea, los datos no están en la zona o la función debe ser gestionada por el propietario del complejo. Una buena forma de responder es grabar la pantalla, la zona y la tarea que quieres realizar, y enviarla a la persona con el permiso. \n\n#### Información a tener en cuenta\n\nCuando esté bloqueado, mira la notificación, el nombre de la zona, la pantalla abierta, el registro relacionado y quién puede navegar. No trates los errores de permiso como errores de máquina de inmediato; primero comprueba que la operación sea correcta para el trabajo asignado. \n\n#### Proceso de Operación\n\n- Lee notificaciones bloqueadas. \n- Graba el área y la pantalla funciona. \n- Si el trabajo es en la zona. \n- Si la necesidad es adecuada, envíala a la persona que tiene derecho a aprobar. \n- No intentes la ronda con otra cuenta. \n\n#### Errores que evitar\n\nNo compartas contraseñas ni pidas prestada una cuenta maestra combinada para hacerlo rápidamente. Hacerlo pierde de vista la responsabilidad y convierte pequeños errores en grandes riesgos. \n\n### Abre más tareas en orden\n\nCuando una zona funciona mejor, el propietario del complejo puede asignar más trabajo. Pero la apertura de permisos debe ser necesaria: primero para ver los datos, luego para actualizar el trabajo diario y finalmente para confirmar las cosas que afectan al dinero, certificados o avisos públicos. Esta orden ayuda al distrito escolar de forma gradual y ayuda al propietario del complejo a seguir controlando el riesgo. \n\n#### Información a tener en cuenta\n\nMira lo estable que es el distrito: si los datos están limpios, si el personal toma suficientes notas, si los comentarios se procesan a tiempo y si la diferencia de dinero se envía a las personas adecuadas. Si no es correcto, no abras la sección sensible. \n\n#### Proceso de Operación\n\n- Empieza con permisos de visualización. \n- Proporcionar actualizaciones diarias cuando los datos estén bien. \n- Conserva el dinero y los certificados en la fase de aprobación. \n- Errores de seguimiento en la primera semana. \n- Encoge si la zona no está lista. \n\n#### Errores que evitar\n\nNo abras todos los permisos en un día y luego formes. Los principiantes se confundirán y los propietarios complejos tendrán dificultades para saber que los errores vienen de una falta de habilidades o procesos. \n\n### Envía notificaciones a la zona correcta\n\nLas notificaciones en el complejo son fáciles de enviar por error porque el propietario del complejo puede ver muchas zonas. Un mensaje de ausencia, cambio de entrada, cambio de patio o recordatorio de pago solo debe ir al padre, estudiante o personal correspondiente correcto. Antes de enviar, el operador debe preguntarse: qué zona, clase, grupo de personas y si contiene información privada. Tener cuidado en este paso ayuda a evitar perturbar todo el complejo. \n\n#### Información a tener en cuenta\n\nComprueba el título, contenido, área de recepción, clase de recibimiento, grupo de destinatarios, hora de envío y datos privados. Si la noticia está relacionada con dinero, calendarios personales o perfiles de estudiantes, envía lo más restringido posible. \n\n#### Proceso de Operación\n\n- Elige primero la zona correcta. \n- Filtrar clases o grupos receptores. \n- Releer contenido con datos privados. \n- Envía una prueba interna si la noticia es importante. \n- Después de la entrega, comprueba la primera respuesta. \n\n#### Errores que evitar\n\nNo uses una combinación de mensajes para manejar el trabajo de una clase. Cuanto más amplia sea la historia, mayor será el potencial de malentendidos."
          },
          "practicePath": "/admin/partners",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 600,
          "accessPolicy": "COMPLEX_ROOT",
          "videoSections": [
            {
              "title": {
                "vi": "Bản đồ phần việc được giao",
                "en": "Map assigned duties",
                "zh": "分配职责地图",
                "th": "แผนที่หน้าที่ที่มอบหมาย",
                "id": "Peta tugas yang diberikan",
                "ms": "Peta tugas yang diberi"
              },
              "practicePath": "/admin/partners",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Kiểm quyền ngay khi thao tác",
                "en": "Check access during work",
                "zh": "操作时检查权限",
                "th": "ตรวจสิทธิ์ขณะทำงาน",
                "id": "Cek akses saat bekerja",
                "ms": "Semak akses semasa bekerja"
              },
              "practicePath": "/admin/partners",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Mở thêm phần việc theo thứ tự",
                "en": "Add duties in the right order",
                "zh": "按顺序增加职责",
                "th": "เพิ่มหน้าที่ตามลำดับ",
                "id": "Menambah tugas dengan urutan benar",
                "ms": "Menambah tugas dengan urutan betul"
              },
              "practicePath": "/admin/partners",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Gửi thông báo đúng khu",
                "en": "Send notices to the right area",
                "zh": "向正确区域发送通知",
                "th": "ส่งประกาศให้ถูกพื้นที่",
                "id": "Mengirim pemberitahuan ke area tepat",
                "ms": "Menghantar notis ke kawasan tepat"
              },
              "practicePath": "/admin/notifications",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        }
      ]
    },
    {
      "slug": "complex-finance",
      "title": {
        "vi": "Tài chính toàn tổ hợp",
        "en": "Whole-complex finance",
        "zh": "综合体整体财务",
        "th": "การเงินทั้งคอมเพล็กซ์",
        "id": "Keuangan seluruh kompleks",
        "ms": "Kewangan seluruh kompleks",
        "fr": "Finance intégrée",
        "es": "Finanzas integradas"
      },
      "identityLessonSlug": "complex-finance-control",
      "accessPolicy": "COMPLEX_ROOT",
      "lessons": [
        {
          "slug": "complex-finance-control",
          "title": {
            "vi": "Kiểm soát tài chính và rà soát tháng",
            "en": "Financial control and monthly review",
            "zh": "财务管控与月度复盘",
            "th": "ควบคุมการเงินและทบทวนรายเดือน",
            "id": "Kontrol keuangan dan tinjauan bulanan",
            "ms": "Kawalan kewangan dan semakan bulanan",
            "fr": "Contrôle financier et examen mensuel",
            "es": "Control financiero y revisión mensual"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Kiểm soát tài chính và rà soát tháng\n\n### Tài khoản nhận tiền của khu\n\nMột số khu có tài khoản nhận tiền riêng, một số khu dùng tài khoản chung của chủ tổ hợp. Điều này cần rõ trước khi phụ huynh thanh toán. Nếu khu chưa cài tài khoản riêng, tiền có thể đi về tài khoản chung, nhưng báo cáo vẫn phải cho biết tiền thuộc khu nào. Chủ tổ hợp cần kiểm cách nhận tiền để tránh tình trạng thu đúng tiền nhưng không biết phân bổ cho khu nào.\n\n#### Thông tin cần nhìn\n\nKiểm tên tài khoản, khu áp dụng, trạng thái sử dụng, người xác nhận và giao dịch gần nhất. Nếu có thay đổi tài khoản nhận tiền, cần thông báo cho đội tư vấn và lễ tân để không hướng dẫn phụ huynh sai.\n\n#### Quy trình thao tác\n\n- Mở danh sách tài khoản nhận tiền.\n- Lọc theo khu cần kiểm.\n- Xem khu dùng tài khoản riêng hay tài khoản chung.\n- Đối chiếu giao dịch mới nhất.\n- Ghi chú khi có thay đổi để đội liên quan biết.\n\n#### Lỗi cần tránh\n\nĐừng đổi tài khoản nhận tiền mà không báo người đang tư vấn hoặc thu ngân. Một hướng dẫn sai có thể làm cả phụ huynh và kế toán mất thời gian đối soát.\n\n### Doanh thu gộp vẫn phải thấy từng khu\n\nChủ tổ hợp cần nhìn tổng doanh thu để biết toàn bộ mô hình đang đi lên hay đi xuống. Nhưng tổng số thôi chưa đủ. Báo cáo tốt phải tách được từng khu, từng lớp hoặc từng dịch vụ để biết nơi nào đang tăng, nơi nào cần hỗ trợ. Nếu chỉ nhìn số gộp, một khu mạnh có thể che mất một khu đang gặp vấn đề.\n\n#### Thông tin cần nhìn\n\nKiểm khoảng thời gian, khu, lớp, dịch vụ, phương thức thanh toán, trạng thái chứng từ và khoản còn lệch. Khi số không khớp, cần quay về giao dịch gốc thay vì sửa tay trên báo cáo.\n\n#### Quy trình thao tác\n\n- Chọn khoảng thời gian trước.\n- Xem tổng doanh thu toàn tổ hợp.\n- Tách theo khu để tìm điểm lệch.\n- Mở giao dịch gốc khi số không khớp.\n- Ghi khu cần hỗ trợ trong cuộc họp tháng.\n\n#### Lỗi cần tránh\n\nĐừng sửa số báo cáo để làm đẹp kết quả. Báo cáo đẹp nhưng giao dịch gốc sai sẽ làm tháng sau khó kiểm hơn.\n\n### Phân biệt hóa đơn học phí và phí nền tảng\n\nTrong tổ hợp có thể có hóa đơn học phí của phụ huynh và hóa đơn chi phí nền tảng của đơn vị vận hành. Hai loại này không nên trộn với nhau. Học phí liên quan đến học viên, lớp, khu và chứng từ thanh toán. Phí nền tảng liên quan đến quyền sử dụng hệ thống và hợp đồng vận hành. Khi phân biệt rõ, kế toán và chủ tổ hợp sẽ đối soát nhanh hơn.\n\n#### Thông tin cần nhìn\n\nKiểm loại hóa đơn, người trả, khu liên quan, lớp hoặc dịch vụ, kỳ thanh toán, trạng thái và chứng từ. Nếu không chắc loại hóa đơn, dừng lại hỏi kế toán trước khi xác nhận.\n\n#### Quy trình thao tác\n\n- Mở danh sách hóa đơn.\n- Lọc theo loại hóa đơn.\n- Đối chiếu học viên hoặc hợp đồng liên quan.\n- Kiểm chứng từ trước khi xác nhận.\n- Ghi chú rõ nếu cần chuyển kế toán xử lý.\n\n#### Lỗi cần tránh\n\nĐừng dùng hóa đơn học phí để ghi phí nền tảng cho tiện. Sau này khi xem doanh thu theo khu, số liệu sẽ bị sai ý nghĩa.\n\n### Lương nháp nhận dữ liệu từ khu\n\nChủ tổ hợp có thể xem và chuẩn bị lương nháp dựa trên dữ liệu từ nhiều khu: lịch dạy, điểm danh, ca làm, doanh thu hoặc thỏa thuận nội bộ. Khu có thể gửi dữ liệu đề xuất, nhưng bước chốt cuối cần người có quyền. Cách làm đúng là giữ nguồn dữ liệu rõ để khi giáo viên hoặc nhân viên hỏi, chủ tổ hợp có thể chỉ ra dữ liệu đến từ buổi nào, khu nào và ai xác nhận.\n\n#### Thông tin cần nhìn\n\nKiểm kỳ lương, người nhận, khu phát sinh công việc, dữ liệu chấm công hoặc lịch dạy, khoản cộng trừ và người xác nhận. Nếu dữ liệu thiếu, đừng tự đoán số tiền.\n\n#### Quy trình thao tác\n\n- Chọn kỳ lương cần kiểm.\n- Lọc theo người hoặc khu.\n- Đối chiếu lịch và điểm danh.\n- Ghi khoản cần xác nhận thêm.\n- Chỉ gửi duyệt khi dữ liệu đã rõ.\n\n#### Lỗi cần tránh\n\nĐừng tự duyệt lương cuối chỉ vì khu gửi số liệu gấp. Lương liên quan niềm tin nội bộ, nên mọi khoản lệch cần có nguồn và người xác nhận.\n\n### Họp rà soát tháng của chủ tổ hợp\n\nCuối tháng, chủ tổ hợp không chỉ xem doanh thu. Cần nhìn cả khu nào tăng, khu nào vắng khách, phản hồi nào lặp lại, chứng chỉ nào còn chờ, thông báo nào gửi sai, và đội nào cần được đào tạo lại. Một cuộc họp tốt kết thúc bằng việc cụ thể: ai làm, làm cho khu nào, kiểm trên màn hình nào và ngày nào xong.\n\n#### Thông tin cần nhìn\n\nKiểm tổng quan, doanh thu theo khu, điểm danh, MoovPass, hộp tin nhắn, báo cáo, chứng chỉ và nội dung công khai. Mỗi nhóm dữ liệu nên dẫn đến một quyết định rõ.\n\n#### Quy trình thao tác\n\n- Mở tổng quan đầu tiên.\n- Đi qua từng khu có vấn đề.\n- Ghi nguyên nhân thay vì chỉ ghi con số.\n- Chốt người phụ trách và hạn xử lý.\n- Tháng sau mở lại danh sách này để kiểm kết quả.\n\n#### Lỗi cần tránh\n\nĐừng kết thúc họp bằng nhận xét chung chung như “cần cải thiện”. Nếu không có người phụ trách và hạn xử lý, tháng sau vấn đề sẽ quay lại.",
            "en": "## Financial control and monthly review\n\n### Area receiving account\n\nSome areas have their own receiving account, while others use the owner's shared account. Reports must still show which area the money belongs to.\n\n#### What to check\n\nCheck account name, area, status, confirmer, and latest transactions.\n\n#### Operating steps\n\n- Open receiving accounts.\n- Filter by area.\n- Check own or shared account.\n- Compare latest transactions.\n- Note changes for related teams.\n\n#### Mistake to avoid\n\nDo not change a receiving account without informing advisors or cashiers. Wrong instructions create reconciliation work.\n\n### Consolidated income still shows each area\n\nThe owner needs total income and area-level income. A strong area can hide a weak one if only the total is read.\n\n#### What to check\n\nCheck period, area, class, service, payment method, proof status, and differences.\n\n#### Operating steps\n\n- Choose the period first.\n- View total income.\n- Split by area.\n- Open original transactions when mismatched.\n- Record areas needing support.\n\n#### Mistake to avoid\n\nDo not adjust report numbers to look better. Pretty reports with wrong source transactions make next month harder.\n\n### Separate tuition and platform invoices\n\nTuition invoices and platform invoices should not be mixed. One follows students and classes; the other follows operating agreements.\n\n#### What to check\n\nCheck invoice type, payer, area, class or service, period, status, and proof.\n\n#### Operating steps\n\n- Open invoices.\n- Filter by type.\n- Match student or agreement.\n- Check proof before confirming.\n- Note if accounting must handle it.\n\n#### Mistake to avoid\n\nDo not use a tuition invoice for platform cost. Area income reports will become misleading.\n\n### Draft salary uses area inputs\n\nDraft salary may use schedules, attendance, shifts, income, or internal rules from many areas. Final approval needs the right person.\n\n#### What to check\n\nCheck salary period, person, area, attendance or teaching data, adjustments, and confirmer.\n\n#### Operating steps\n\n- Choose the salary period.\n- Filter by person or area.\n- Compare schedule and attendance.\n- Note items needing confirmation.\n- Submit only when clear.\n\n#### Mistake to avoid\n\nDo not approve final salary only because an area is urgent. Every difference needs a source and confirmer.\n\n### Monthly review for the complex owner\n\nMonth-end review covers income, area growth, repeated feedback, pending certificates, notice mistakes, and training needs.\n\n#### What to check\n\nCheck overview, area income, attendance, MoovPass, inbox, reports, certificates, and public content.\n\n#### Operating steps\n\n- Open overview first.\n- Review areas with issues.\n- Record causes, not only numbers.\n- Set owner and due date.\n- Reopen next month to check results.\n\n#### Mistake to avoid\n\nDo not end with vague comments like “improve”. Without owner and due date, the issue returns next month.",
            "zh": "## 财务管控与月度复盘\n\n### 区域收款账户\n\n有些区域有自己的收款账户，有些使用负责人共享账户。报表仍必须显示款项属于哪个区域。\n\n#### 需要查看的信息\n\n检查账户名、区域、状态、确认人和最新交易。\n\n#### 操作步骤\n\n- 打开收款账户。\n- 按区域筛选。\n- 检查独立或共享账户。\n- 核对最新交易。\n- 记录变更给相关团队。\n\n#### 需要避免的错误\n\n不要在未通知顾问或收银人员时更改收款账户。错误指引会增加对账工作。\n\n### 汇总收入仍需看到各区域\n\n负责人需要总收入和区域收入。如果只看总数，强区域可能掩盖弱区域。\n\n#### 需要查看的信息\n\n检查期间、区域、班级、服务、付款方式、凭证状态和差异。\n\n#### 操作步骤\n\n- 先选择期间。\n- 查看总收入。\n- 按区域拆分。\n- 不匹配时打开原始交易。\n- 记录需要支持的区域。\n\n#### 需要避免的错误\n\n不要为了好看而修改报表数字。源交易错误会让下个月更难核对。\n\n### 区分学费和平台费用发票\n\n学费发票和平台费用发票不能混在一起。一个跟随学生和班级，另一个跟随运营协议。\n\n#### 需要查看的信息\n\n检查发票类型、付款人、区域、班级或服务、期间、状态和凭证。\n\n#### 操作步骤\n\n- 打开发票列表。\n- 按类型筛选。\n- 匹配学生或协议。\n- 确认前检查凭证。\n- 需要会计处理时清楚备注。\n\n#### 需要避免的错误\n\n不要用学费发票记录平台费用，否则区域收入报表会误导判断。\n\n### 工资草稿使用区域资料\n\n工资草稿可使用多个区域的课表、考勤、班次、收入或内部规则。最终批准需要正确人员。\n\n#### 需要查看的信息\n\n检查工资期间、人员、区域、考勤或教学资料、调整项和确认人。\n\n#### 操作步骤\n\n- 选择工资期间。\n- 按人员或区域筛选。\n- 核对课表和考勤。\n- 记录需确认项目。\n- 资料清楚后再提交。\n\n#### 需要避免的错误\n\n不要因为区域催促就最终批准工资。每个差异都需要来源和确认人。\n\n### 综合体负责人月度复盘\n\n月度复盘包括收入、区域增长、重复反馈、待处理证书、通知错误和培训需求。\n\n#### 需要查看的信息\n\n检查总览、区域收入、考勤、MoovPass、收件箱、报表、证书和公开内容。\n\n#### 操作步骤\n\n- 先打开总览。\n- 查看有问题的区域。\n- 记录原因而非只有数字。\n- 设定负责人和期限。\n- 下月再打开检查结果。\n\n#### 需要避免的错误\n\n不要以“需要改进”这类模糊话结束。没有负责人和期限，问题下月会回来。",
            "th": "## ควบคุมการเงินและทบทวนรายเดือน\n\n### บัญชีรับเงินของพื้นที่\n\nบางพื้นที่มีบัญชีรับเงินเอง บางพื้นที่ใช้บัญชีร่วมของเจ้าของ รายงานยังต้องบอกว่าเงินเป็นของพื้นที่ใด\n\n#### ข้อมูลที่ต้องดู\n\nตรวจชื่อบัญชี พื้นที่ สถานะ ผู้ยืนยัน และธุรกรรมล่าสุด\n\n#### ขั้นตอนการทำงาน\n\n- เปิดบัญชีรับเงิน\n- กรองตามพื้นที่\n- ดูว่าใช้บัญชีตนเองหรือบัญชีร่วม\n- เทียบธุรกรรมล่าสุด\n- จดการเปลี่ยนแปลงให้ทีมรู้\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าเปลี่ยนบัญชีรับเงินโดยไม่แจ้งที่ปรึกษาหรือแคชเชียร์ คำแนะนำผิดทำให้ต้องกระทบยอดเพิ่ม\n\n### รายได้รวมยังต้องเห็นแต่ละพื้นที่\n\nเจ้าของต้องดูรายได้รวมและรายได้รายพื้นที่ ถ้าดูแต่ยอดรวม พื้นที่ที่ดีอาจบังพื้นที่ที่มีปัญหา\n\n#### ข้อมูลที่ต้องดู\n\nตรวจช่วงเวลา พื้นที่ คลาส บริการ วิธีชำระ หลักฐาน และส่วนต่าง\n\n#### ขั้นตอนการทำงาน\n\n- เลือกช่วงเวลาก่อน\n- ดูรายได้รวม\n- แยกตามพื้นที่\n- เปิดธุรกรรมต้นทางเมื่อไม่ตรง\n- จดพื้นที่ที่ต้องช่วย\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าแก้ตัวเลขรายงานให้ดูดี ถ้าธุรกรรมต้นทางผิด เดือนหน้าจะตรวจยากขึ้น\n\n### แยกใบแจ้งหนี้ค่าเรียนกับค่าแพลตฟอร์ม\n\nใบแจ้งหนี้ค่าเรียนกับค่าแพลตฟอร์มไม่ควรปนกัน อันหนึ่งตามนักเรียนและคลาส อีกอันตามข้อตกลงปฏิบัติงาน\n\n#### ข้อมูลที่ต้องดู\n\nตรวจประเภทใบแจ้งหนี้ ผู้จ่าย พื้นที่ คลาสหรือบริการ รอบ สถานะ และหลักฐาน\n\n#### ขั้นตอนการทำงาน\n\n- เปิดรายการใบแจ้งหนี้\n- กรองตามประเภท\n- เทียบนักเรียนหรือข้อตกลง\n- ตรวจหลักฐานก่อนยืนยัน\n- จดชัดหากต้องส่งบัญชี\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าใช้ใบแจ้งหนี้ค่าเรียนบันทึกค่าแพลตฟอร์ม เพราะรายได้รายพื้นที่จะผิดความหมาย\n\n### ร่างเงินเดือนใช้ข้อมูลจากพื้นที่\n\nร่างเงินเดือนอาจใช้ตาราง เช็กชื่อ กะ รายได้ หรือกติกาภายในจากหลายพื้นที่ การอนุมัติสุดท้ายต้องเป็นคนที่มีสิทธิ์\n\n#### ข้อมูลที่ต้องดู\n\nตรวจรอบเงินเดือน คน พื้นที่ ข้อมูลเช็กชื่อหรือสอน รายการปรับ และผู้ยืนยัน\n\n#### ขั้นตอนการทำงาน\n\n- เลือกรอบเงินเดือน\n- กรองตามคนหรือพื้นที่\n- เทียบตารางกับเช็กชื่อ\n- จดรายการที่ต้องยืนยัน\n- ส่งอนุมัติเมื่อข้อมูลชัด\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าอนุมัติเงินเดือนสุดท้ายเพียงเพราะพื้นที่เร่ง ทุกส่วนต่างต้องมีแหล่งข้อมูลและผู้ยืนยัน\n\n### ประชุมทบทวนรายเดือนของเจ้าของ\n\nทบทวนสิ้นเดือนดูรายได้ การเติบโต ความเห็นซ้ำ ใบรับรองค้าง ประกาศผิด และการฝึกอบรม\n\n#### ข้อมูลที่ต้องดู\n\nตรวจภาพรวม รายได้รายพื้นที่ เช็กชื่อ MoovPass กล่องข้อความ รายงาน ใบรับรอง และเนื้อหาสาธารณะ\n\n#### ขั้นตอนการทำงาน\n\n- เปิดภาพรวมก่อน\n- ดูพื้นที่ที่มีปัญหา\n- จดสาเหตุไม่ใช่แค่ตัวเลข\n- กำหนดผู้รับผิดชอบและวันครบ\n- เดือนหน้ากลับมาตรวจผล\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าจบด้วยคำกว้าง ๆ เช่น ต้องปรับปรุง หากไม่มีผู้รับผิดชอบและกำหนด ปัญหาจะกลับมาเดือนหน้า",
            "id": "## Kontrol keuangan dan tinjauan bulanan\n\n### Rekening penerima area\n\nSebagian area punya rekening sendiri, sebagian memakai rekening bersama pemilik. Laporan tetap harus menunjukkan uang milik area mana.\n\n#### Informasi yang perlu dilihat\n\nCek nama rekening, area, status, pengonfirmasi, dan transaksi terbaru.\n\n#### Langkah kerja\n\n- Buka rekening penerima.\n- Saring berdasarkan area.\n- Cek rekening sendiri atau bersama.\n- Cocokkan transaksi terbaru.\n- Catat perubahan untuk tim terkait.\n\n#### Kesalahan yang perlu dihindari\n\nJangan mengganti rekening penerima tanpa memberi tahu konsultan atau kasir. Instruksi salah menambah kerja rekonsiliasi.\n\n### Pendapatan gabungan tetap terlihat per area\n\nPemilik perlu pendapatan total dan per area. Area kuat bisa menutupi area bermasalah jika hanya melihat total.\n\n#### Informasi yang perlu dilihat\n\nCek periode, area, kelas, layanan, metode bayar, status bukti, dan selisih.\n\n#### Langkah kerja\n\n- Pilih periode dulu.\n- Lihat pendapatan total.\n- Pisah per area.\n- Buka transaksi asli jika tidak cocok.\n- Catat area yang perlu bantuan.\n\n#### Kesalahan yang perlu dihindari\n\nJangan mengubah angka laporan agar terlihat bagus. Transaksi sumber yang salah membuat bulan depan lebih sulit.\n\n### Pisahkan tagihan kursus dan platform\n\nTagihan kursus dan platform tidak boleh dicampur. Satu mengikuti siswa dan kelas; satu mengikuti perjanjian operasional.\n\n#### Informasi yang perlu dilihat\n\nCek jenis tagihan, pembayar, area, kelas atau layanan, periode, status, dan bukti.\n\n#### Langkah kerja\n\n- Buka daftar tagihan.\n- Saring berdasarkan jenis.\n- Cocokkan siswa atau perjanjian.\n- Cek bukti sebelum konfirmasi.\n- Catat jelas bila perlu akuntansi.\n\n#### Kesalahan yang perlu dihindari\n\nJangan memakai tagihan kursus untuk biaya platform. Laporan pendapatan area akan menyesatkan.\n\n### Draf gaji memakai masukan area\n\nDraf gaji bisa memakai jadwal, absensi, shift, pendapatan, atau aturan internal dari banyak area. Persetujuan akhir perlu orang tepat.\n\n#### Informasi yang perlu dilihat\n\nCek periode gaji, orang, area, data absensi atau mengajar, penyesuaian, dan pengonfirmasi.\n\n#### Langkah kerja\n\n- Pilih periode gaji.\n- Saring orang atau area.\n- Cocokkan jadwal dan absensi.\n- Catat item perlu konfirmasi.\n- Kirim saat data jelas.\n\n#### Kesalahan yang perlu dihindari\n\nJangan menyetujui gaji akhir hanya karena area mendesak. Setiap selisih perlu sumber dan pengonfirmasi.\n\n### Tinjauan bulanan pemilik kompleks\n\nTinjauan akhir bulan melihat pendapatan, pertumbuhan area, umpan balik berulang, sertifikat tertunda, kesalahan pemberitahuan, dan kebutuhan pelatihan.\n\n#### Informasi yang perlu dilihat\n\nCek ringkasan, pendapatan area, absensi, MoovPass, kotak pesan, laporan, sertifikat, dan konten publik.\n\n#### Langkah kerja\n\n- Buka ringkasan dulu.\n- Tinjau area bermasalah.\n- Catat sebab, bukan hanya angka.\n- Tetapkan pemilik dan tenggat.\n- Buka lagi bulan depan untuk hasil.\n\n#### Kesalahan yang perlu dihindari\n\nJangan selesai dengan komentar samar seperti “perlu membaik”. Tanpa pemilik dan tenggat, masalah kembali bulan depan.",
            "ms": "## Kawalan kewangan dan semakan bulanan\n\n### Akaun penerima kawasan\n\nSebahagian kawasan punya akaun sendiri, sebahagian guna akaun bersama pemilik. Laporan tetap perlu menunjukkan wang milik kawasan mana.\n\n#### Maklumat yang perlu dilihat\n\nSemak nama akaun, kawasan, status, pengesah dan transaksi terbaru.\n\n#### Langkah kerja\n\n- Buka akaun penerima.\n- Tapis mengikut kawasan.\n- Semak akaun sendiri atau bersama.\n- Padankan transaksi terbaru.\n- Catat perubahan untuk pasukan berkaitan.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan menukar akaun penerima tanpa memberitahu penasihat atau juruwang. Arahan salah menambah kerja rekonsiliasi.\n\n### Pendapatan gabungan tetap terlihat setiap kawasan\n\nPemilik perlu pendapatan jumlah dan setiap kawasan. Kawasan kuat boleh menutup kawasan bermasalah jika hanya melihat jumlah.\n\n#### Maklumat yang perlu dilihat\n\nSemak tempoh, kawasan, kelas, perkhidmatan, kaedah bayar, status bukti dan beza.\n\n#### Langkah kerja\n\n- Pilih tempoh dahulu.\n- Lihat pendapatan jumlah.\n- Pisah setiap kawasan.\n- Buka transaksi asal jika tidak padan.\n- Catat kawasan yang perlu bantuan.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan mengubah angka laporan supaya nampak bagus. Transaksi sumber yang salah membuat bulan depan lebih sukar.\n\n### Pisahkan invois kelas dan platform\n\nInvois kelas dan platform tidak patut dicampur. Satu ikut pelajar dan kelas; satu ikut perjanjian operasi.\n\n#### Maklumat yang perlu dilihat\n\nSemak jenis invois, pembayar, kawasan, kelas atau perkhidmatan, tempoh, status dan bukti.\n\n#### Langkah kerja\n\n- Buka senarai invois.\n- Tapis mengikut jenis.\n- Padankan pelajar atau perjanjian.\n- Semak bukti sebelum mengesahkan.\n- Catat jelas jika perlu akaun.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan guna invois kelas untuk kos platform. Laporan pendapatan kawasan akan mengelirukan.\n\n### Draf gaji menggunakan input kawasan\n\nDraf gaji boleh guna jadual, kehadiran, syif, pendapatan atau aturan dalaman dari banyak kawasan. Kelulusan akhir perlu orang tepat.\n\n#### Maklumat yang perlu dilihat\n\nSemak tempoh gaji, orang, kawasan, data kehadiran atau mengajar, pelarasan dan pengesah.\n\n#### Langkah kerja\n\n- Pilih tempoh gaji.\n- Tapis orang atau kawasan.\n- Padankan jadual dan kehadiran.\n- Catat item perlu pengesahan.\n- Hantar apabila data jelas.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan meluluskan gaji akhir hanya kerana kawasan mendesak. Setiap beza perlu sumber dan pengesah.\n\n### Semakan bulanan pemilik kompleks\n\nSemakan akhir bulan melihat pendapatan, pertumbuhan kawasan, maklum balas berulang, sijil tertunda, kesalahan notis dan keperluan latihan.\n\n#### Maklumat yang perlu dilihat\n\nSemak ringkasan, pendapatan kawasan, kehadiran, MoovPass, peti mesej, laporan, sijil dan kandungan awam.\n\n#### Langkah kerja\n\n- Buka ringkasan dahulu.\n- Semak kawasan bermasalah.\n- Catat punca, bukan hanya angka.\n- Tetapkan pemilik dan tarikh akhir.\n- Buka lagi bulan depan untuk hasil.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan selesai dengan komen samar seperti “perlu membaik”. Tanpa pemilik dan tarikh akhir, isu kembali bulan depan.",
            "fr": "## Contrôle financier et revue mensuelle\n\n### Compte de réception d’argent du district\n\nCertains districts ont des comptes séparés pour recevoir l’argent, d’autres utilisent le compte joint du propriétaire du complexe. Cela doit être clair avant que les parents ne piennent. Si le district n’a pas ouvert de compte séparé, l’argent peut aller sur le compte joint, mais le rapport doit tout de même indiquer à quel district appartient l’argent. Le propriétaire du complexe doit vérifier comment recevoir l’argent pour éviter de collecter le bon fonds sans savoir à quel district allouer. \n\n#### Informations à examiner\n\nVérifiez le nom du compte, la zone de demande, l’état d’utilisation, le confirmateur et la transaction la plus proche. En cas de changement dans le compte récepteur, il est nécessaire d’en informer l’équipe de conseil et la réception afin de ne pas mal donner d’instructions aux parents. \n\n#### Processus d’opération\n\n- Ouvrir la liste des comptes récepteurs. \n- Filtrez par la zone à vérifier. \n- Voyez où vous utilisez des comptes privés ou joints. \n- Concilier la dernière transaction. \n- Prendre des notes lors des modifications pour informer l’équipe concernée. \n\n#### Erreurs à éviter\n\nNe changez pas votre compte sans en informer la personne qui conseille ou le caissier. Une instruction incorrecte peut coûter du temps à la fois aux parents et aux comptables pour vérifier. \n\n### Les recettes brutes doivent encore être observées dans chaque zone\n\nLe propriétaire du complexe doit examiner le chiffre d’affaires total pour savoir si le modèle global augmente ou descend. Mais le total n’est pas suffisant. Un bon reporting doit pouvoir séparer chaque zone, classe ou service pour savoir où cela augmente et où le soutien est nécessaire. Si l’on ne regarde que les chiffres agrégés, une zone forte peut couvrir une zone problématique. \n\n#### Informations à examiner\n\nVérifiez la période de temps, la zone, la classe, le service, le mode de paiement, le statut du document et le montant déviant. Lorsque le montant ne correspond pas, il est nécessaire de revenir à la transaction initiale au lieu de corriger le manuel sur le rapport. \n\n#### Processus d’opération\n\n- Sélectionnez la période précédente. \n- Voir le chiffre d’affaires total de l’ensemble de la combinaison. \n- Diviser par zone pour trouver les écarts. \n- Ouvrir la transaction originale lorsque le chiffre ne correspond pas. \n- Notez la zone nécessitant du soutien lors de la réunion mensuelle. \n\n#### Erreurs à éviter\n\nNe corrigez pas le numéro de rapport pour embellir les résultats. De beaux rapports, mais des transactions initiales erronées rendront la vérification du mois à venir plus difficile. \n\n### Différencier les frais de scolarité des frais de plateforme\n\nDans cette combinaison, il peut y avoir une facture de frais de scolarité parentale et une facture de coût de plateforme d’une unité opérationnelle. Ces deux types ne doivent pas être combinés. Les frais de scolarité sont liés aux étudiants, aux cours, aux zones et aux bons de paiement. Les frais de plateforme sont liés au droit d’utiliser le système et aux contrats d’exploitation. Lorsqu’ils sont clairement différenciés, les comptables et les propriétaires de complexes se concilient plus rapidement. \n\n#### Informations à examiner\n\nVérifiez le type de facture, le payeur, la zone associée, la classe ou le service, la période de facturation, le statut et les documents. Si vous n’êtes pas sûr du type de facture, arrêtez de demander au comptable avant de confirmer. \n\n#### Processus d’opération\n\n- Ouvre la liste des factures. \n- Filtrer par type de facture. \n- Concilier les stagiaires ou les contrats associés. \n- Vérifiez le mot avant de confirmer. \n- Prendre des notes claires s’il est nécessaire de transférer le comptable pour la gestion. \n\n#### Erreurs à éviter\n\nN’utilisez pas la facture des frais de scolarité pour enregistrer les frais de la plateforme par commodité. Plus tard, en regardant les revenus par zone, les données seront égarées. \n\n### Le salaire de la conscription reçoit des données du district\n\nLes propriétaires de complexes peuvent consulter et préparer des ébauches de salaires en se basant sur des données provenant de plusieurs districts : horaires d’enseignement, assiduité, équipes, revenus ou accords internes. Les districts peuvent soumettre des données de proposition, mais la dernière étape nécessite quelqu’un d’autorité. La bonne façon de procéder est de garder la source de données claire afin que, lorsqu’un enseignant ou un membre du personnel demande, le propriétaire puisse indiquer de quelle session proviennent les données, quel district et qui les a confirmées. \n\n#### Informations à examiner\n\nVérifiez les périodes de salaire, les bénéficiaires, les zones de travail, les données de présence ou d’emploi du temps d’enseignement, les ajouts et soustraitions, ainsi que les validateurs. Si les données manquent, ne devine pas le montant vous-même. \n\n#### Processus d’opération\n\n- Sélectionnez la période de salaire à vérifier. \n- Filtrez par personne ou par zone. \n- Concilier les calendriers et la fréquentation. \n- Notez le montant qui nécessite une confirmation supplémentaire. \n- Ne soumettre pour approbation que lorsque les données sont claires. \n\n#### Erreurs à éviter\n\nN’approuvez pas vous-même le salaire final simplement parce que le district envoie les données en urgence. Le salaire est lié à la confiance interne, donc toute déviation doit avoir une source et un validateur. \n\n### Réunion mensuelle de révision du propriétaire du complexe\n\nÀ la fin du mois, le propriétaire du complexe ne se contente pas de regarder les revenus. Il est nécessaire de regarder quels districts ont augmenté, quelles zones ont été absentes, quels retours ont été répétés, quels certificats étaient en attente, quelles notifications étaient mal envoyées et quelles équipes devaient être requalifiées. Une bonne réunion se termine par des détails précis : qui le fait, qui le fait, les vérifications sur quels écrans, et quand c’est fait. \n\n#### Informations à examiner\n\nConsultez la synthèse, les revenus par zone, la fréquentation, le MoovPass, les boîtes de message, les rapports, les certificats et le contenu public. Chaque groupe de données doit conduire à une décision claire. \n\n#### Processus d’opération\n\n- Ouvre la première vue d’ensemble. \n- Passez en revue chaque zone problématique. \n- Écrire la cause au lieu de seulement le chiffre. \n- Finaliser la personne responsable et la date limite de traitement. \n- Le mois prochain, rouvrez cette liste pour vérifier les résultats. \n\n#### Erreurs à éviter\n\nNe terminez pas la réunion par un commentaire générique du genre « besoin d’amélioration ». S’il n’y a pas de personne responsable et de date limite, le problème reviendra le mois prochain.",
            "es": "## Control financiero y revisión mensual\n\n### Cuenta de recepción de dinero del distrito\n\nAlgunos distritos tienen cuentas separadas para recibir el dinero, otras zonas utilizan la cuenta conjunta del propietario del complejo. Esto debe quedar claro antes de que los padres paguen. Si el distrito no ha abierto una cuenta separada, el dinero puede ir a la cuenta conjunta, pero el informe debe indicar a qué distrito pertenece el dinero. El propietario del complejo debe comprobar cómo recibir el dinero para evitar cobrar el dinero correcto sin saber a qué distrito asignar. \n\n#### Información a tener en cuenta\n\nComprueba el nombre de la cuenta, área de solicitud, estado de uso, confirmador y la transacción más cercana. Si hay un cambio en la cuenta receptora, es necesario notificar al equipo de orientación y a la recepción para no instruir erróneamente a los padres. \n\n#### Proceso de Operación\n\n- Abrir la lista de cuentas receptoras. \n- Filtra por el área a revisar. \n- Mira dónde usas cuentas privadas o conjuntas. \n- Conciliar la última transacción. \n- Toma notas cuando se realicen cambios para informar al equipo correspondiente. \n\n#### Errores que evitar\n\nNo cambies tu cuenta sin avisar a la persona que asesora o al cajero. Una instrucción incorrecta puede costar tiempo tanto a padres como a contables para comprobarlos. \n\n### Los ingresos brutos aún deben verse en cada área\n\nEl propietario del complejo necesita mirar los ingresos totales para saber si el modelo completo sube o baja. Pero el total no es suficiente. Un buen informe debe ser capaz de separar cada zona, clase o servicio para saber dónde está aumentando y dónde se necesita soporte. Si solo miras los números agregados, una zona fuerte puede cubrir un área problemática. \n\n#### Información a tener en cuenta\n\nComprueba el periodo de tiempo, zona, clase, servicio, método de pago, estado del documento y cantidad desviada. Cuando el número no coincide, es necesario volver a la transacción original en lugar de corregir el manual en el informe. \n\n#### Proceso de Operación\n\n- Seleccione el periodo anterior. \n- Ver el ingreso total de toda la combinación. \n- Divide por zona para encontrar desviaciones. \n- Abrir la operación original cuando el número no coincida. \n- Anotar el área que necesita apoyo durante la reunión mensual. \n\n#### Errores que evitar\n\nNo corrijas el número del informe para embellecer los resultados. Informes preciosos, pero las transacciones originales erróneas harán que el próximo mes sea más difícil de revisar. \n\n### Diferencia entre las facturas de matrícula y las tasas de plataforma\n\nEn la combinación, puede haber la factura de matrícula de los padres y la factura de costes de la plataforma de una unidad operativa. Estos dos tipos no deben combinarse. Las tasas de matrícula están relacionadas con estudiantes, clases, zonas y vales de pago. Las tasas de plataforma están relacionadas con el derecho a usar el sistema y los contratos operativos. Cuando se diferencian claramente, los contables y los propietarios de complejos se concilian más rápido. \n\n#### Información a tener en cuenta\n\nComprueba el tipo de factura, el pagador, la zona relacionada, la clase o servicio, el periodo de facturación, el estado y los documentos. Si no estás seguro del tipo de factura, deja de preguntar al contable antes de confirmar. \n\n#### Proceso de Operación\n\n- Abre la lista de facturas. \n- Filtrar por tipo de factura. \n- Reconciliar los aprendices o contratos relacionados. \n- Verifica la palabra antes de confirmar. \n- Tomar notas claras si es necesario transferir al contable para su gestión. \n\n#### Errores que evitar\n\nNo uses la factura de matrícula para registrar la tasa de la plataforma por comodidad. Más adelante, al mirar los ingresos por zona, los datos se perderán. \n\n### El salario del reclutamiento recibe datos del distrito\n\nLos propietarios de complejos pueden ver y preparar borradores de salarios basándose en datos de varios distritos: horarios de enseñanza, asistencia, turnos, ingresos o acuerdos internos. Los distritos pueden enviar datos de propuestas, pero el paso final requiere a alguien con autoridad. La forma correcta de hacerlo es mantener la fuente de datos limpia para que, cuando un profesor o miembro del personal pregunte, el propietario pueda indicar de qué sesión provienen los datos, de qué distrito y quién los confirmó. \n\n#### Información a tener en cuenta\n\nConsulta los periodos salariales, los beneficiarios, las zonas de trabajo, los datos de horario de asistencia o clases, las adiciones y saques, y los validadores. Si faltan datos, no adivines la cantidad tú mismo. \n\n#### Proceso de Operación\n\n- Seleccionar el periodo salarial a comprobar. \n- Filtrar por persona o área. \n- Reconciliar calendarios y asistencia. \n- Anota la cantidad que necesita confirmación adicional. \n- Solo presentar la solicitud de aprobación cuando los datos estén limpios. \n\n#### Errores que evitar\n\nNo apruebes tú mismo el salario final solo porque el distrito envíe los datos con urgencia. El salario está relacionado con la confianza interna, así que cualquier desviación debe tener una fuente y un validador. \n\n### Reunión mensual de revisión del propietario del complejo\n\nAl final del mes, el propietario del complejo no solo mira los ingresos. Es necesario analizar qué distritos aumentaron, qué zonas estuvieron ausentes, qué retroalimentación se repitió, qué certificados estaban pendientes, qué notificaciones se enviaron mal y qué equipos necesitaban ser reciclados. Una buena reunión termina con detalles específicos: quién lo hace, quién lo hace, comproba en qué pantallas y cuándo está hecho. \n\n#### Información a tener en cuenta\n\nConsulta la visión general, ingresos por zona, asistencia, MoovPass, buzones de mensajes, informes, certificados y contenido público. Cada grupo de datos debería conducir a una decisión clara. \n\n#### Proceso de Operación\n\n- Abre la primera vista general. \n- Revisa cada área problemática. \n- Escribe la causa en lugar de solo el número. \n- Finalizar la persona responsable y el plazo de tramitación. \n- El mes que viene, reabre esta lista para comprobar los resultados. \n\n#### Errores que evitar\n\nNo termines la reunión con un comentario genérico como \"necesita mejora\". Si no hay persona a cargo y una fecha límite, el problema volverá el mes que viene."
          },
          "practicePath": "/admin/bank-accounts",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 600,
          "accessPolicy": "COMPLEX_ROOT",
          "videoSections": [
            {
              "title": {
                "vi": "Tài khoản nhận tiền của khu",
                "en": "Area receiving account",
                "zh": "区域收款账户",
                "th": "บัญชีรับเงินของพื้นที่",
                "id": "Rekening penerima area",
                "ms": "Akaun penerima kawasan"
              },
              "practicePath": "/admin/bank-accounts",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Doanh thu gộp vẫn phải thấy từng khu",
                "en": "Consolidated income still shows each area",
                "zh": "汇总收入仍需看到各区域",
                "th": "รายได้รวมยังต้องเห็นแต่ละพื้นที่",
                "id": "Pendapatan gabungan tetap terlihat per area",
                "ms": "Pendapatan gabungan tetap terlihat setiap kawasan"
              },
              "practicePath": "/admin/revenue",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Phân biệt hóa đơn học phí và phí nền tảng",
                "en": "Separate tuition and platform invoices",
                "zh": "区分学费和平台费用发票",
                "th": "แยกใบแจ้งหนี้ค่าเรียนกับค่าแพลตฟอร์ม",
                "id": "Pisahkan tagihan kursus dan platform",
                "ms": "Pisahkan invois kelas dan platform"
              },
              "practicePath": "/admin/invoices",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Lương nháp nhận dữ liệu từ khu",
                "en": "Draft salary uses area inputs",
                "zh": "工资草稿使用区域资料",
                "th": "ร่างเงินเดือนใช้ข้อมูลจากพื้นที่",
                "id": "Draf gaji memakai masukan area",
                "ms": "Draf gaji menggunakan input kawasan"
              },
              "practicePath": "/admin/payroll",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Họp rà soát tháng của chủ tổ hợp",
                "en": "Monthly review for the complex owner",
                "zh": "综合体负责人月度复盘",
                "th": "ประชุมทบทวนรายเดือนของเจ้าของ",
                "id": "Tinjauan bulanan pemilik kompleks",
                "ms": "Semakan bulanan pemilik kompleks"
              },
              "practicePath": "/admin",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        }
      ]
    },
    {
      "slug": "tenant-brand-and-map",
      "title": {
        "vi": "Thương hiệu và bản đồ tổ hợp",
        "en": "Brand and complex map",
        "zh": "品牌与综合体地图",
        "th": "แบรนด์และแผนที่คอมเพล็กซ์",
        "id": "Merek dan peta kompleks",
        "ms": "Jenama dan peta kompleks",
        "fr": "Carte de marque et de combinaisons",
        "es": "Mapa de marca y combinaciones"
      },
      "identityLessonSlug": "public-tenant-content",
      "accessPolicy": "COMPLEX_ROOT",
      "lessons": [
        {
          "slug": "flagship-complex-map",
          "title": {
            "vi": "Bản đồ giúp khách tìm đúng khu",
            "en": "Map helps families find the right area",
            "zh": "地图帮助家长找到正确区域",
            "th": "แผนที่ช่วยให้ครอบครัวหาพื้นที่ถูก",
            "id": "Peta membantu keluarga menemukan area tepat",
            "ms": "Peta membantu keluarga mencari kawasan tepat",
            "fr": "Des cartes pour aider les visiteurs à trouver la bonne zone",
            "es": "Mapas para ayudar a los huéspedes a encontrar la zona adecuada"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Bản đồ giúp khách tìm đúng khu\n\n### Bản đồ giúp khách tìm đúng khu\n\nBản đồ tổ hợp không chỉ để đẹp. Nó giúp phụ huynh biết nên đi cổng nào, khu nào có lớp, dịch vụ nào nằm ở đâu và khi đến nơi cần hỏi ai. Với mô hình có nhiều tòa, nhiều sân hoặc nhiều cổng, bản đồ sai sẽ tạo rất nhiều câu hỏi ở lễ tân và hộp tin nhắn. Chủ tổ hợp cần kiểm bản đồ như một phần của trải nghiệm khách hàng.\n\n#### Thông tin cần nhìn\n\nKiểm tên khu, vị trí trên bản đồ, cổng vào, ghi chú chỉ đường, dịch vụ trong khu và trạng thái hiển thị. Nếu khu đang tạm dừng, cần tránh để khách đặt lịch vào đó.\n\n#### Quy trình thao tác\n\n- Mở bản đồ tổ hợp.\n- Đối chiếu từng khu với thực tế.\n- Kiểm cổng vào và ghi chú chỉ đường.\n- Ẩn khu chưa sẵn sàng nhận khách.\n- Xem lại trên giao diện khách trước khi quay video.\n\n#### Lỗi cần tránh\n\nĐừng để bản đồ hiển thị khu đã đóng hoặc sai cổng vào. Khách đi nhầm nơi thường đánh giá trải nghiệm xấu dù lớp học bên trong vẫn tốt.",
            "en": "## Map helps families find the right area\n\n### Map helps families find the right area\n\nThe map is not decoration. It helps families find gates, areas, classes, services, and support points.\n\n#### What to check\n\nCheck area name, position, entrance, direction note, service, and visibility.\n\n#### Operating steps\n\n- Open the map.\n- Compare each area with reality.\n- Check entrance and directions.\n- Hide areas not ready.\n- Preview as a family.\n\n#### Mistake to avoid\n\nDo not show closed areas or wrong entrances. A family sent to the wrong place may rate the whole experience poorly.",
            "zh": "## 地图帮助家长找到正确区域\n\n### 地图帮助家长找到正确区域\n\n地图不是装饰。它帮助家长找到入口、区域、班级、服务和支持点。\n\n#### 需要查看的信息\n\n检查区域名称、位置、入口、路线说明、服务和显示状态。\n\n#### 操作步骤\n\n- 打开地图。\n- 核对每个区域实际情况。\n- 检查入口和路线。\n- 隐藏未准备好的区域。\n- 以家长视角预览。\n\n#### 需要避免的错误\n\n不要显示已关闭区域或错误入口。家长走错地方会影响整个体验评价。",
            "th": "## แผนที่ช่วยให้ครอบครัวหาพื้นที่ถูก\n\n### แผนที่ช่วยให้ครอบครัวหาพื้นที่ถูก\n\nแผนที่ไม่ใช่ของตกแต่ง แต่ช่วยครอบครัวหาประตู พื้นที่ คลาส บริการ และจุดช่วยเหลือ\n\n#### ข้อมูลที่ต้องดู\n\nตรวจชื่อพื้นที่ ตำแหน่ง ทางเข้า คำแนะนำ บริการ และสถานะแสดง\n\n#### ขั้นตอนการทำงาน\n\n- เปิดแผนที่\n- เทียบทุกพื้นที่กับของจริง\n- ตรวจทางเข้าและคำแนะนำ\n- ซ่อนพื้นที่ที่ยังไม่พร้อม\n- ดูตัวอย่างแบบผู้ปกครอง\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าแสดงพื้นที่ปิดหรือทางเข้าผิด ครอบครัวที่ไปผิดที่อาจให้คะแนนประสบการณ์ต่ำ",
            "id": "## Peta membantu keluarga menemukan area tepat\n\n### Peta membantu keluarga menemukan area tepat\n\nPeta bukan hiasan. Peta membantu keluarga menemukan gerbang, area, kelas, layanan, dan titik bantuan.\n\n#### Informasi yang perlu dilihat\n\nCek nama area, posisi, pintu masuk, arahan, layanan, dan visibilitas.\n\n#### Langkah kerja\n\n- Buka peta.\n- Cocokkan tiap area dengan nyata.\n- Cek pintu dan arahan.\n- Sembunyikan area belum siap.\n- Pratinjau sebagai keluarga.\n\n#### Kesalahan yang perlu dihindari\n\nJangan menampilkan area tutup atau pintu salah. Keluarga yang salah tempat bisa menilai buruk.",
            "ms": "## Peta membantu keluarga mencari kawasan tepat\n\n### Peta membantu keluarga mencari kawasan tepat\n\nPeta bukan hiasan. Peta membantu keluarga mencari pintu, kawasan, kelas, perkhidmatan dan titik bantuan.\n\n#### Maklumat yang perlu dilihat\n\nSemak nama kawasan, posisi, pintu masuk, arahan, perkhidmatan dan paparan.\n\n#### Langkah kerja\n\n- Buka peta.\n- Padankan setiap kawasan dengan keadaan sebenar.\n- Semak pintu dan arahan.\n- Sembunyikan kawasan belum siap.\n- Pratonton sebagai keluarga.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan memaparkan kawasan tutup atau pintu salah. Keluarga yang salah tempat boleh menilai buruk.",
            "fr": "## Cartes pour aider les invités à trouver le bon endroit\n\n### Cartes pour aider les invités à trouver le bon endroit\n\nLes cartes complexes ne sont pas qu’une chose pour être jolie. Cela aide les parents à savoir à quel portail aller, dans quelle zone il y a des cours, où se trouvent les services et à qui demander à leur arrivée. Avec un modèle avec plusieurs courts, cours ou portails, une mauvaise carte créera beaucoup de questions à l’accueil et dans la boîte de messages. Les propriétaires complexes doivent consulter la carte dans le cadre de l’expérience client. \n\n#### Informations à examiner\n\nVérifiez le nom de la zone, l’emplacement de la carte, l’entrée, les notes de direction, les services de la zone et l’affichage du statut. Si la zone est en pause, évitez que les invités la réservent. \n\n#### Processus d’opération\n\n- Ouvre la carte combinée. \n- Comparer chaque zone à la réalité. \n- Vérifiez la porte d’entrée et prenez des notes pour les itinéraires. \n- La zone cachée n’est pas prête à accueillir des invités. \n- Examinez-la sur le client avant d’enregistrer la vidéo. \n\n#### Erreurs à éviter\n\nNe laissez pas la carte indiquer la zone fermée ou la mauvaise entrée. Les visiteurs qui se trompent d’endroit considèrent souvent l’expérience comme mauvaise même si la salle de classe à l’intérieur est toujours bonne.",
            "es": "## Mapas para ayudar a los huéspedes a encontrar la zona adecuada\n\n### Mapas para ayudar a los huéspedes a encontrar la zona adecuada\n\nLos mapas complejos no son solo para lo bonito. Ayudan a los padres a saber a qué puerta ir, en qué zona hay clases, dónde están los servicios y a quién preguntar cuando llegan. Con un modelo con varias pistas, patios o puertas, el mapa equivocado generará muchas preguntas en la recepción y en el buzón de mensajes. Los propietarios de complejos deben consultar el mapa como parte de la experiencia del cliente. \n\n#### Información a tener en cuenta\n\nConsulta el nombre de la zona, la ubicación del mapa, la entrada, las notas de direcciones, los servicios de la zona y el estado de la pantalla. Si la zona está en pausa, evita que los huéspedes la reserven. \n\n#### Proceso de Operación\n\n- Abre el mapa de combos. \n- Comparar cada zona con la realidad. \n- Revisa la puerta de entrada y toma notas para las indicaciones. \n- La zona oculta no está lista para recibir visitas. \n- Revísalo en el cliente antes de grabar el vídeo. \n\n#### Errores que evitar\n\nNo dejes que el mapa muestre la zona cerrada o la entrada equivocada. Los visitantes que van al lugar equivocado suelen calificar la experiencia como mala, aunque el aula interior siga siendo buena."
          },
          "practicePath": "/admin/tenant-map",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 360,
          "accessPolicy": "COMPLEX_ROOT",
          "videoSections": [
            {
              "title": {
                "vi": "Bản đồ giúp khách tìm đúng khu",
                "en": "Map helps families find the right area",
                "zh": "地图帮助家长找到正确区域",
                "th": "แผนที่ช่วยให้ครอบครัวหาพื้นที่ถูก",
                "id": "Peta membantu keluarga menemukan area tepat",
                "ms": "Peta membantu keluarga mencari kawasan tepat"
              },
              "practicePath": "/admin/tenant-map",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            }
          ],
          "extraVideoScreens": [],
          "recordingScreens": []
        },
        {
          "slug": "public-tenant-content",
          "title": {
            "vi": "Thiết lập và xuất bản Tenant Page",
            "en": "Set up and publish the Tenant Page",
            "zh": "设置并发布租户页面",
            "th": "ตั้งค่าและเผยแพร่ Tenant Page",
            "id": "Siapkan dan terbitkan Tenant Page",
            "ms": "Sediakan dan terbitkan Tenant Page",
            "fr": "Créer et publier une page locataire",
            "es": "Crear y publicar una Página de Inquilinos"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Thiết lập và xuất bản Tenant Page\n\n### Trang công khai do chủ tenant có Website giữ\n\nTrang công khai là mặt tiền của cả tổ hợp, không phải bảng tin riêng của từng khu. Chủ tổ hợp cần giữ giọng thương hiệu thống nhất: tên, mô tả, hình ảnh, thông tin liên hệ, giờ hoạt động và lời hứa với phụ huynh. Khu có thể góp thông tin thực tế, nhưng bản cuối nên được kiểm ở chủ tổ hợp để tránh mỗi khu nói một kiểu.\n\n#### Thông tin cần nhìn\n\nKiểm tên thương hiệu, mô tả, ảnh chính, số liên hệ, giờ hoạt động, đường dẫn đăng ký và khu nào đang được giới thiệu. Nội dung càng công khai càng cần đọc lại chậm.\n\n#### Quy trình thao tác\n\n- Mở trang công khai.\n- Đọc như một phụ huynh mới.\n- Kiểm thông tin liên hệ và giờ hoạt động.\n- So lại các khu đang hiển thị.\n- Chỉ xuất bản khi nội dung đã thống nhất.\n\n#### Lỗi cần tránh\n\nĐừng để từng khu tự sửa lời giới thiệu công khai theo cảm tính. Một câu sai có thể làm phụ huynh hiểu nhầm về dịch vụ của cả tổ hợp.\n\n### Nội dung công khai phải thống nhất\n\nFAQ, hình ảnh, đánh giá và câu chuyện thương hiệu là các phần phụ huynh đọc trước khi quyết định liên hệ. Chủ tổ hợp cần gom chúng thành một giọng nói chung, đồng thời vẫn cho thấy từng khu có nét riêng. Nội dung tốt không cần dùng từ hoa mỹ; nó cần trả lời đúng câu hỏi của phụ huynh: học ở đâu, học gì, ai hỗ trợ, chi phí hỏi thế nào và khi có vấn đề thì liên hệ ai.\n\n#### Thông tin cần nhìn\n\nKiểm câu hỏi thường gặp, thư viện ảnh, đánh giá nổi bật, bài giới thiệu và trạng thái xuất bản. Nếu nội dung có ngày giờ, giá hoặc cam kết, cần chắc rằng nó còn đúng.\n\n#### Quy trình thao tác\n\n- Mở từng tab nội dung.\n- Đọc câu chữ theo góc nhìn phụ huynh.\n- Xóa thông tin đã cũ hoặc chưa chắc.\n- Cập nhật ảnh đại diện cho đúng khu.\n- Nhờ người phụ trách duyệt trước khi đăng.\n\n#### Lỗi cần tránh\n\nĐừng copy nội dung của một khu cho toàn bộ tổ hợp nếu khu khác không có dịch vụ đó. Nội dung chung phải đúng với toàn bộ trải nghiệm.\n\n### Kể câu chuyện tổ hợp dễ hiểu\n\nBài giới thiệu và blog giúp phụ huynh hiểu vì sao tổ hợp đáng tin, không chỉ biết tổ hợp có bao nhiêu khu. Câu chuyện tốt nên nói rõ ai vận hành, tổ hợp phục vụ nhóm tuổi nào, khu nào phù hợp nhu cầu nào, và phụ huynh sẽ được hỗ trợ ra sao. Với người không rành công nghệ, chữ càng rõ càng tốt: tránh nói cấu hình, nói trải nghiệm thật.\n\n#### Thông tin cần nhìn\n\nKiểm tiêu đề, đoạn mở đầu, hình ảnh, khu được nhắc, lời kêu gọi liên hệ và thông tin đã cũ. Nội dung nên trả lời câu hỏi thật của phụ huynh, không chỉ khoe tính năng.\n\n#### Quy trình thao tác\n\n- Chọn chủ đề phụ huynh quan tâm.\n- Viết bằng lời đời thường.\n- Liên kết đúng khu hoặc dịch vụ.\n- Kiểm thông tin ngày giờ trước khi đăng.\n- Sau khi đăng, xem phản hồi để chỉnh tiếp.\n\n#### Lỗi cần tránh\n\nĐừng dùng bài viết để giải thích thuật ngữ nội bộ. Phụ huynh cần biết lợi ích và cách tham gia, không cần biết cấu trúc hệ thống phía sau.",
            "en": "## Set up and publish the Tenant Page\n\n### Public page belongs to the owner\n\nThe public page is the front door of the whole complex, not a separate board for each area.\n\n#### What to check\n\nCheck brand name, description, main image, contact, hours, registration link, and featured areas.\n\n#### Operating steps\n\n- Open the public page.\n- Read like a new family.\n- Check contact and hours.\n- Compare displayed areas.\n- Publish only when aligned.\n\n#### Mistake to avoid\n\nDo not let each area rewrite public wording casually. One wrong sentence can confuse families about the whole complex.\n\n### Keep public content consistent\n\nFAQ, images, reviews, and brand story should share one voice while still showing each area's character.\n\n#### What to check\n\nCheck FAQ, gallery, featured reviews, story, and publish status.\n\n#### Operating steps\n\n- Open each content tab.\n- Read from a family view.\n- Remove old or uncertain information.\n- Update representative images.\n- Ask approval before publishing.\n\n#### Mistake to avoid\n\nDo not copy one area's content to the whole complex if other areas do not offer that service.\n\n### Tell the complex story simply\n\nAbout and blog content help families understand trust, audience, area fit, and support.\n\n#### What to check\n\nCheck headline, opening, images, mentioned areas, contact call, and old details.\n\n#### Operating steps\n\n- Choose a family-focused topic.\n- Write in plain words.\n- Link the right area or service.\n- Check time details.\n- Use feedback to improve.\n\n#### Mistake to avoid\n\nDo not use public writing to explain internal terms. Families need benefits and how to join.",
            "zh": "## 设置并发布租户页面\n\n### 公开页面由负责人管理\n\n公开页面是整个综合体的门面，不是每个区域的独立公告栏。\n\n#### 需要查看的信息\n\n检查品牌名、描述、主图、联系方式、营业时间、报名链接和展示区域。\n\n#### 操作步骤\n\n- 打开公开页面。\n- 像新家长一样阅读。\n- 检查联系方式和时间。\n- 核对展示区域。\n- 内容一致后才发布。\n\n#### 需要避免的错误\n\n不要让每个区域随意改公开文案。一句话错误会让家长误解整个综合体服务。\n\n### 保持公开内容一致\n\n常见问题、图片、评价和品牌故事应保持同一声音，同时呈现各区域特色。\n\n#### 需要查看的信息\n\n检查常见问题、图库、精选评价、故事和发布状态。\n\n#### 操作步骤\n\n- 打开每个内容页签。\n- 从家长视角阅读。\n- 移除旧或不确定资料。\n- 更新代表图片。\n- 发布前请负责人确认。\n\n#### 需要避免的错误\n\n如果其他区域没有该服务，不要把一个区域的内容复制给整个综合体。\n\n### 简单讲清综合体故事\n\n介绍和博客帮助家长理解信任、适合对象、区域匹配和支持方式。\n\n#### 需要查看的信息\n\n检查标题、开头、图片、提到的区域、联系引导和旧信息。\n\n#### 操作步骤\n\n- 选择家长关心的主题。\n- 用日常语言写。\n- 连接正确区域或服务。\n- 检查时间信息。\n- 根据反馈继续改进。\n\n#### 需要避免的错误\n\n不要用公开文章解释内部术语。家长需要知道好处和如何参与。",
            "th": "## ตั้งค่าและเผยแพร่ Tenant Page\n\n### หน้าสาธารณะอยู่กับเจ้าของ\n\nหน้าสาธารณะคือหน้าร้านของทั้งคอมเพล็กซ์ ไม่ใช่กระดานของแต่ละพื้นที่\n\n#### ข้อมูลที่ต้องดู\n\nตรวจชื่อแบรนด์ คำอธิบาย รูปหลัก ติดต่อ เวลา ลิงก์สมัคร และพื้นที่ที่แนะนำ\n\n#### ขั้นตอนการทำงาน\n\n- เปิดหน้าสาธารณะ\n- อ่านเหมือนผู้ปกครองใหม่\n- ตรวจติดต่อและเวลา\n- เทียบพื้นที่ที่แสดง\n- เผยแพร่เมื่อเนื้อหาตรงกัน\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าให้แต่ละพื้นที่แก้ข้อความสาธารณะตามใจ ประโยคเดียวที่ผิดอาจทำให้ครอบครัวเข้าใจบริการทั้งคอมเพล็กซ์ผิด\n\n### ทำให้เนื้อหาสาธารณะสอดคล้อง\n\nคำถาม รูป รีวิว และเรื่องแบรนด์ควรเป็นเสียงเดียวกัน แต่ยังเห็นเอกลักษณ์แต่ละพื้นที่\n\n#### ข้อมูลที่ต้องดู\n\nตรวจคำถาม รูป รีวิวเด่น เรื่องราว และสถานะเผยแพร่\n\n#### ขั้นตอนการทำงาน\n\n- เปิดแต่ละแท็บเนื้อหา\n- อ่านจากมุมผู้ปกครอง\n- เอาข้อมูลเก่าหรือไม่แน่ออก\n- อัปเดตรูปตัวแทน\n- ขออนุมัติก่อนเผยแพร่\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าคัดลอกเนื้อหาพื้นที่หนึ่งไปทั้งคอมเพล็กซ์ถ้าพื้นที่อื่นไม่มีบริการนั้น\n\n### เล่าเรื่องคอมเพล็กซ์ให้ง่าย\n\nบทแนะนำและบล็อกช่วยให้ครอบครัวเข้าใจความน่าเชื่อ กลุ่มเป้าหมาย พื้นที่ที่เหมาะ และการช่วยเหลือ\n\n#### ข้อมูลที่ต้องดู\n\nตรวจหัวข้อ เปิดเรื่อง รูป พื้นที่ที่กล่าวถึง คำชวนติดต่อ และข้อมูลเก่า\n\n#### ขั้นตอนการทำงาน\n\n- เลือกหัวข้อที่ครอบครัวสนใจ\n- เขียนด้วยภาษาง่าย\n- เชื่อมพื้นที่หรือบริการให้ถูก\n- ตรวจเวลาวันที่\n- ใช้ความเห็นมาปรับต่อ\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าใช้บทความสาธารณะอธิบายคำภายใน ครอบครัวต้องรู้ประโยชน์และวิธีเข้าร่วม",
            "id": "## Siapkan dan terbitkan Tenant Page\n\n### Halaman publik milik pemilik\n\nHalaman publik adalah pintu depan seluruh kompleks, bukan papan terpisah tiap area.\n\n#### Informasi yang perlu dilihat\n\nCek nama merek, deskripsi, gambar utama, kontak, jam, tautan daftar, dan area yang ditampilkan.\n\n#### Langkah kerja\n\n- Buka halaman publik.\n- Baca seperti orang tua baru.\n- Cek kontak dan jam.\n- Cocokkan area tampil.\n- Terbitkan saat selaras.\n\n#### Kesalahan yang perlu dihindari\n\nJangan biarkan tiap area mengubah teks publik sesuka hati. Satu kalimat salah bisa membingungkan keluarga.\n\n### Jaga konten publik tetap selaras\n\nFAQ, gambar, ulasan, dan cerita merek perlu satu suara sambil tetap menunjukkan ciri tiap area.\n\n#### Informasi yang perlu dilihat\n\nCek FAQ, galeri, ulasan pilihan, cerita, dan status terbit.\n\n#### Langkah kerja\n\n- Buka tiap tab konten.\n- Baca dari sudut orang tua.\n- Hapus info lama atau belum pasti.\n- Perbarui gambar wakil.\n- Minta persetujuan sebelum terbit.\n\n#### Kesalahan yang perlu dihindari\n\nJangan menyalin konten satu area ke seluruh kompleks jika area lain tidak punya layanan itu.\n\n### Ceritakan kompleks dengan sederhana\n\nTentang dan blog membantu keluarga memahami kepercayaan, sasaran, area yang cocok, dan bantuan.\n\n#### Informasi yang perlu dilihat\n\nCek judul, pembuka, gambar, area disebut, ajakan kontak, dan info lama.\n\n#### Langkah kerja\n\n- Pilih topik yang penting bagi keluarga.\n- Tulis dengan bahasa biasa.\n- Hubungkan area atau layanan tepat.\n- Cek waktu dan tanggal.\n- Pakai umpan balik untuk memperbaiki.\n\n#### Kesalahan yang perlu dihindari\n\nJangan memakai tulisan publik untuk istilah internal. Keluarga perlu manfaat dan cara ikut.",
            "ms": "## Sediakan dan terbitkan Tenant Page\n\n### Halaman awam milik pemilik\n\nHalaman awam ialah pintu depan seluruh kompleks, bukan papan berasingan setiap kawasan.\n\n#### Maklumat yang perlu dilihat\n\nSemak nama jenama, penerangan, gambar utama, kontak, jam, pautan daftar dan kawasan yang ditampilkan.\n\n#### Langkah kerja\n\n- Buka halaman awam.\n- Baca seperti ibu bapa baru.\n- Semak kontak dan jam.\n- Padankan kawasan tampil.\n- Terbitkan apabila selaras.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan biarkan setiap kawasan mengubah teks awam sesuka hati. Satu ayat salah boleh mengelirukan keluarga.\n\n### Jaga kandungan awam tetap selaras\n\nFAQ, gambar, ulasan dan cerita jenama perlu satu suara sambil tetap menunjukkan ciri setiap kawasan.\n\n#### Maklumat yang perlu dilihat\n\nSemak FAQ, galeri, ulasan pilihan, cerita dan status terbit.\n\n#### Langkah kerja\n\n- Buka setiap tab kandungan.\n- Baca dari sudut ibu bapa.\n- Padam info lama atau belum pasti.\n- Kemas kini gambar wakil.\n- Minta kelulusan sebelum terbit.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan menyalin kandungan satu kawasan ke seluruh kompleks jika kawasan lain tiada perkhidmatan itu.\n\n### Ceritakan kompleks dengan mudah\n\nTentang dan blog membantu keluarga memahami kepercayaan, sasaran, kawasan yang sesuai dan bantuan.\n\n#### Maklumat yang perlu dilihat\n\nSemak tajuk, pembuka, gambar, kawasan disebut, ajakan kontak dan info lama.\n\n#### Langkah kerja\n\n- Pilih topik yang penting bagi keluarga.\n- Tulis dengan bahasa biasa.\n- Hubungkan kawasan atau perkhidmatan tepat.\n- Semak masa dan tarikh.\n- Guna maklum balas untuk membaiki.\n\n#### Kesilapan yang perlu dielakkan\n\nJangan guna tulisan awam untuk istilah dalaman. Keluarga perlu manfaat dan cara ikut.",
            "fr": "## Créer et publier la page locataire\n\n### Page publique maintenue par le propriétaire locataire avec site web\n\nLa page publique est la façade de l’ensemble du complexe, et non le tableau individuel de chaque zone. Le propriétaire du complexe doit maintenir la cohérence du ton de la marque : nom, description, image, coordonnées, horaires d’ouverture et promesses aux parents. Le district peut fournir des informations factuelles, mais la version finale doit être vérifiée par le propriétaire du complexe afin d’éviter que chaque district ne se prononce dans un sens. \n\n#### Informations à examiner\n\nVérifiez le nom de la marque, la description, la photo principale, le numéro de contact, les horaires d’ouverture, le lien d’inscription, et le district qui est mis en avant. Plus le contenu est public, plus il faut le relire lentement. \n\n#### Processus d’opération\n\n- Ouvre la page publique. \n- Lisez comme un nouveau parent. \n- Vérifier les coordonnées et les horaires d’ouverture. \n- Comparez les districts indiqués. \n- Publier uniquement lorsque le contenu a été accepté. \n\n#### Erreurs à éviter\n\nNe laissez pas chaque district corriger sa propre introduction publique en fonction de ses sentiments. Une seule mauvaise phrase peut induire les parents en erreur sur les services de l’ensemble du complexe. \n\n### Le contenu public doit être cohérent\n\nFAQ, images, critiques et articles de marque sont des sections que les parents lisent avant de décider de les contacter. Le propriétaire du complexe doit les rassembler en une voix commune, tout en montrant que chaque quartier a ses propres caractéristiques. Un bon contenu n’a pas besoin d’utiliser des mots sophistiqués ; il doit répondre correctement aux questions des parents : où étudier, quoi étudier, qui soutenir, comment demander et qui contacter en cas de problème. \n\n#### Informations à examiner\n\nConsultez les FAQ, la galerie photo, les critiques en vedette, les démonstrations et le statut de publication. Si le contenu a une date, une heure, un prix ou un engagement, assurez-vous qu’il est correct. \n\n#### Processus d’opération\n\n- Ouvrir chaque onglet de contenu. \n- Lire la phrase du point de vue d’un parent. \n- Supprimer les informations anciennes ou incertaines. \n- Mise à jour de la photo de profil pour la zone correcte. \n- Demandez à la personne responsable de vérifier avant de publier. \n\n#### Erreurs à éviter\n\nNe copiez pas le contenu d’un quartier pour l’ensemble du complexe si l’autre district n’a pas ce service. Le contenu général doit être vrai pour toute l’expérience. \n\n### Raconter une histoire composite facile à comprendre\n\nLes introductions et les blogs aident les parents à comprendre pourquoi le complexe est fiable, et pas seulement le nombre de zones qu’il comporte. Un bon article doit clairement indiquer qui opère, à quel groupe d’âge le complexe est desservi, à quelle zone convient à quels besoins, et comment les parents seront soutenus. Pour ceux qui ne connaissent pas la technologie, plus le choix est clair : évitez de parler de configurations, d’expériences réelles. \n\n#### Informations à examiner\n\nVérifiez les titres, prologues, images, zones suggestives, appels à contact et informations obsolètes. Le contenu doit répondre aux vraies questions parentales, pas seulement mettre en valeur des caractéristiques. \n\n#### Processus d’opération\n\n- Sélectionner un sujet qui intéresse le parent. \n- Écrire avec des mots du quotidien. \n- Mettre en relation le bon district ou service. \n- Vérifiez les informations de date et d’heure avant de publier. \n- Après publication, consultez les retours pour effectuer d’autres ajustements. \n\n#### Erreurs à éviter\n\nN’utilisez pas l’article pour expliquer la terminologie interne. Les parents doivent connaître les avantages et comment participer, peu importe comment comprendre la structure du système qui les sous-tend.",
            "es": "## Configurar y publicar la página de inquilinos\n\n### Página pública mantenida por el propietario del inquilino con sitio web\n\nLa página pública es la fachada de todo el complejo, no el foro individual de cada zona. El propietario del complejo debe mantener el tono de la marca coherente: nombre, descripción, imagen, información de contacto, horario de funcionamiento y promesa a los padres. El distrito puede aportar información factual, pero la versión final debe ser revisada por el propietario del complejo para evitar que cada distrito diga una sola opinión. \n\n#### Información a tener en cuenta\n\nConsulta el nombre de la marca, descripción, foto principal, número de contacto, horario de apertura, enlace de registro y qué distrito se va a destacar. Cuanto más público sea el contenido, más lento será necesario releerlo. \n\n#### Proceso de Operación\n\n- Abre la página pública. \n- Lee como un padre primerizo. \n- Consulta la información de contacto y el horario de apertura. \n- Comparar los distritos que se muestran. \n- Publicar solo cuando el contenido haya sido acordado. \n\n#### Errores que evitar\n\nNo permitas que cada distrito corrija su propia presentación pública basándose en sentimientos. Una frase equivocada puede engañar a los padres sobre los servicios de todo el complejo. \n\n### El contenido público debe ser consistente\n\nFAQ, imágenes, reseñas e historias de marca son secciones que los padres leen antes de decidir contactar. El propietario del complejo debe reunirlos en una voz común, mostrando al mismo tiempo que cada barrio tiene sus propias características. El buen contenido no necesita usar palabras sofisticadas; debe responder correctamente a las preguntas de los padres: dónde estudiar, qué estudiar, a quién apoyar, cómo preguntar y a quién contactar cuando surja un problema. \n\n#### Información a tener en cuenta\n\nConsulta las preguntas frecuentes, la galería de fotos, las reseñas destacadas, las demostraciones y el estado de la publicación. Si el contenido tiene fecha, hora, precio o compromiso, asegúrate de que sea correcto. \n\n#### Proceso de Operación\n\n- Abre cada pestaña de contenido. \n- Lee la frase desde la perspectiva de un padre. \n- Eliminar información antigua o incierta. \n- Actualizado la foto de perfil para la zona correcta. \n- Pide a la persona responsable que revise antes de publicar. \n\n#### Errores que evitar\n\nNo copies el contenido de un barrio para todo el complejo si el otro distrito no tiene ese servicio. El contenido general debería ser válido para toda la experiencia. \n\n### Contando una historia compuesta fácil de entender\n\nLas introducciones y blogs ayudan a los padres a entender por qué el complejo es de fiar, no solo cuántas zonas tiene. Una buena historia debe indicar claramente quién opera, a qué grupo de edad sirve el complejo, qué zona se adapta a qué necesidades y cómo se apoyará a los padres. Para quienes no sean expertos en tecnología, cuanto más clara sea la redacción: evitar hablar de configuraciones y experiencias reales. \n\n#### Información a tener en cuenta\n\nRevisa títulos, prólogos, imágenes, áreas sugeridas, llamadas a contactos e información desactualizada. El contenido debe responder a preguntas reales de los padres, no solo mostrar características. \n\n#### Proceso de Operación\n\n- Seleccionar un tema que interese al progenitor. \n- Escribe con palabras cotidianas. \n- Vincula el distrito o servicio correcto. \n- Comprueba la fecha y hora antes de publicar. \n- Después de publicar, consulta los comentarios para hacer ajustes adicionales. \n\n#### Errores que evitar\n\nNo utilices el artículo para explicar la terminología interna. Los padres necesitan conocer los beneficios y cómo participar, sin importar cómo conozcan la estructura del sistema que hay detrás."
          },
          "practicePath": "/admin/tenant-page",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 600,
          "accessPolicy": "WEBSITE_ROOT",
          "videoSections": [
            {
              "title": {
                "vi": "Trang công khai do chủ tổ hợp giữ",
                "en": "Public page belongs to the owner",
                "zh": "公开页面由负责人管理",
                "th": "หน้าสาธารณะอยู่กับเจ้าของ",
                "id": "Halaman publik milik pemilik",
                "ms": "Halaman awam milik pemilik"
              },
              "practicePath": "/admin/tenant-page",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Nội dung công khai phải thống nhất",
                "en": "Keep public content consistent",
                "zh": "保持公开内容一致",
                "th": "ทำให้เนื้อหาสาธารณะสอดคล้อง",
                "id": "Jaga konten publik tetap selaras",
                "ms": "Jaga kandungan awam tetap selaras"
              },
              "practicePath": "/admin/tenant-content?tab=faqs",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            },
            {
              "title": {
                "vi": "Kể câu chuyện tổ hợp dễ hiểu",
                "en": "Tell the complex story simply",
                "zh": "简单讲清综合体故事",
                "th": "เล่าเรื่องคอมเพล็กซ์ให้ง่าย",
                "id": "Ceritakan kompleks dengan sederhana",
                "ms": "Ceritakan kompleks dengan mudah"
              },
              "practicePath": "/admin/tenant-content?tab=blog",
              "practiceLabel": {
                "vi": "Mở màn hình thực hành",
                "en": "Open practice screen",
                "zh": "打开练习页面",
                "th": "เปิดหน้าฝึกปฏิบัติ",
                "id": "Buka layar latihan",
                "ms": "Buka skrin latihan"
              }
            }
          ],
          "extraVideoScreens": [
            "/admin/tenant-content?tab=aboutPage"
          ],
          "recordingScreens": [
            "/admin/tenant-page"
          ]
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Thương hiệu và bản đồ tổ hợp: tình huống 1, lựa chọn đúng là gì?",
              "en": "Brand and complex map: in situation 1, what is the right choice?",
              "zh": "品牌与综合体地图：情境 1，正确做法是什么？",
              "th": "แบรนด์และแผนที่คอมเพล็กซ์: สถานการณ์ 1 ควรเลือกอะไร?",
              "id": "Merek dan peta kompleks: pada situasi 1, pilihan yang benar apa?",
              "ms": "Jenama dan peta kompleks: dalam situasi 1, pilihan yang betul apa?",
              "fr": "Carte de marque et de combo : scénario 1, quel est le bon choix ?",
              "es": "Mapa de marca y combinación: escenario 1, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tự đoán rồi lưu",
                  "en": "Guess and save",
                  "zh": "猜测后保存",
                  "th": "เดาแล้วบันทึก",
                  "id": "Menebak lalu menyimpan",
                  "ms": "Meneka lalu menyimpan",
                  "fr": "Devinez et sauvez-vous",
                  "es": "Adivina y sálvate"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Chủ tổ hợp kiểm trang công khai",
                  "en": "The owner checks the public page",
                  "zh": "负责人检查公开页面",
                  "th": "เจ้าของตรวจหน้าสาธารณะ",
                  "id": "Pemilik mengecek halaman publik",
                  "ms": "Pemilik menyemak halaman awam",
                  "fr": "Le propriétaire du complexe consulte la page publique",
                  "es": "El propietario del complejo consulta la página pública"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xóa dữ liệu cũ để làm lại",
                  "en": "Delete old data and restart",
                  "zh": "删除旧资料后重做",
                  "th": "ลบข้อมูลเก่าแล้วเริ่มใหม่",
                  "id": "Menghapus data lama lalu mulai ulang",
                  "ms": "Memadam data lama lalu mula semula",
                  "fr": "Supprimer les anciennes données pour la refonte",
                  "es": "Eliminar datos antiguos para rehacer"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Thu tiền ngoài hệ thống",
                  "en": "Collect money outside the system",
                  "zh": "在系统外收款",
                  "th": "เก็บเงินนอกระบบ",
                  "id": "Menerima uang di luar sistem",
                  "ms": "Menerima wang di luar sistem",
                  "fr": "Collecter de l’argent en dehors du système",
                  "es": "Recaudación de dinero fuera del sistema"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chủ tổ hợp kiểm trang công khai — trang này đại diện cho toàn thương hiệu",
              "en": "The owner checks the public page — it represents the whole brand",
              "zh": "负责人检查公开页面 — 它代表整个品牌",
              "th": "เจ้าของตรวจหน้าสาธารณะ — หน้านี้แทนทั้งแบรนด์",
              "id": "Pemilik mengecek halaman publik — halaman ini mewakili seluruh merek",
              "ms": "Pemilik menyemak halaman awam — halaman ini mewakili seluruh jenama",
              "fr": "Propriétaire du complexe de caisse publique — cette page représente l’ensemble de la marque",
              "es": "Propietario del complejo de caja pública — esta página representa toda la marca"
            }
          },
          {
            "question": {
              "vi": "Thương hiệu và bản đồ tổ hợp: tình huống 2, lựa chọn đúng là gì?",
              "en": "Brand and complex map: in situation 2, what is the right choice?",
              "zh": "品牌与综合体地图：情境 2，正确做法是什么？",
              "th": "แบรนด์และแผนที่คอมเพล็กซ์: สถานการณ์ 2 ควรเลือกอะไร?",
              "id": "Merek dan peta kompleks: pada situasi 2, pilihan yang benar apa?",
              "ms": "Jenama dan peta kompleks: dalam situasi 2, pilihan yang betul apa?",
              "fr": "Carte de marque et de combo : scénario 2, quel est le bon choix ?",
              "es": "Mapa de marca y combinación: escenario 2, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Sửa mọi khu cùng lúc",
                  "en": "Edit every area at once",
                  "zh": "一次修改所有区域",
                  "th": "แก้ทุกพื้นที่พร้อมกัน",
                  "id": "Mengubah semua area sekaligus",
                  "ms": "Mengubah semua kawasan serentak",
                  "fr": "Corrigez toutes les zones en même temps",
                  "es": "Arregla todas las zonas a la vez"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đăng công khai khi chưa kiểm",
                  "en": "Publish before checking",
                  "zh": "未检查就公开发布",
                  "th": "เผยแพร่ก่อนตรวจ",
                  "id": "Menerbitkan sebelum memeriksa",
                  "ms": "Menerbitkan sebelum menyemak",
                  "fr": "Publié publiquement lorsqu’il n’est pas vérifié",
                  "es": "Publicado públicamente cuando no se revisa"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Giữ FAQ và hình ảnh thống nhất",
                  "en": "Keep FAQ and images aligned",
                  "zh": "保持常见问题和图片一致",
                  "th": "ทำให้คำถามและรูปสอดคล้อง",
                  "id": "Jaga FAQ dan gambar selaras",
                  "ms": "Jaga FAQ dan gambar selaras",
                  "fr": "Gardez FAQ et images cohérentes",
                  "es": "Mantén FAQ y las imágenes coherentes"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua vì chưa ai hỏi",
                  "en": "Ignore it because nobody asked",
                  "zh": "没人问就忽略",
                  "th": "ไม่สนใจเพราะยังไม่มีใครถาม",
                  "id": "Mengabaikan karena belum ada yang bertanya",
                  "ms": "Mengabaikan kerana belum ada yang bertanya",
                  "fr": "Passez votre tour car personne ne vous a demandé",
                  "es": "Sáltalo porque nadie ha preguntado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Giữ FAQ và hình ảnh thống nhất — phụ huynh đọc trước khi liên hệ",
              "en": "Keep FAQ and images aligned — families read them before contacting",
              "zh": "保持常见问题和图片一致 — 家长联系前会阅读",
              "th": "ทำให้คำถามและรูปสอดคล้อง — ครอบครัวอ่านก่อนติดต่อ",
              "id": "Jaga FAQ dan gambar selaras — keluarga membacanya sebelum kontak",
              "ms": "Jaga FAQ dan gambar selaras — keluarga membacanya sebelum kontak",
              "fr": "Gardez FAQ cohérents et images — les parents lisent avant de contacter",
              "es": "Mantén FAQ y las imágenes coherentes: los padres leen antes de contactar"
            }
          },
          {
            "question": {
              "vi": "Thương hiệu và bản đồ tổ hợp: tình huống 3, lựa chọn đúng là gì?",
              "en": "Brand and complex map: in situation 3, what is the right choice?",
              "zh": "品牌与综合体地图：情境 3，正确做法是什么？",
              "th": "แบรนด์และแผนที่คอมเพล็กซ์: สถานการณ์ 3 ควรเลือกอะไร?",
              "id": "Merek dan peta kompleks: pada situasi 3, pilihan yang benar apa?",
              "ms": "Jenama dan peta kompleks: dalam situasi 3, pilihan yang betul apa?",
              "fr": "Marques et cartes combinées : scénario 3, quel est le bon choix ?",
              "es": "Marcas y mapas de combinación: escenario 3, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Xóa dữ liệu cũ để làm lại",
                  "en": "Delete old data and restart",
                  "zh": "删除旧资料后重做",
                  "th": "ลบข้อมูลเก่าแล้วเริ่มใหม่",
                  "id": "Menghapus data lama lalu mulai ulang",
                  "ms": "Memadam data lama lalu mula semula",
                  "fr": "Supprimer les anciennes données pour la refonte",
                  "es": "Eliminar datos antiguos para rehacer"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Thu tiền ngoài hệ thống",
                  "en": "Collect money outside the system",
                  "zh": "在系统外收款",
                  "th": "เก็บเงินนอกระบบ",
                  "id": "Menerima uang di luar sistem",
                  "ms": "Menerima wang di luar sistem",
                  "fr": "Collecter de l’argent en dehors du système",
                  "es": "Recaudación de dinero fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự đoán rồi lưu",
                  "en": "Guess and save",
                  "zh": "猜测后保存",
                  "th": "เดาแล้วบันทึก",
                  "id": "Menebak lalu menyimpan",
                  "ms": "Meneka lalu menyimpan",
                  "fr": "Devinez et sauvez-vous",
                  "es": "Adivina y sálvate"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Cập nhật bản đồ theo thực tế",
                  "en": "Update the map to match reality",
                  "zh": "按实际情况更新地图",
                  "th": "อัปเดตแผนที่ตามของจริง",
                  "id": "Perbarui peta sesuai kenyataan",
                  "ms": "Kemas kini peta ikut keadaan sebenar",
                  "fr": "Mise à jour des cartes selon la réalité",
                  "es": "Actualización de mapas según la realidad"
                },
                "correct": true
              }
            ],
            "explanation": {
              "vi": "Cập nhật bản đồ theo thực tế — khách cần tìm đúng cổng và khu",
              "en": "Update the map to match reality — families need the right gate and area",
              "zh": "按实际情况更新地图 — 家长需要找到正确入口和区域",
              "th": "อัปเดตแผนที่ตามของจริง — ครอบครัวต้องหาประตูและพื้นที่ถูก",
              "id": "Perbarui peta sesuai kenyataan — keluarga perlu gerbang dan area yang benar",
              "ms": "Kemas kini peta ikut keadaan sebenar — keluarga perlu pintu dan kawasan yang betul",
              "fr": "Mettez les cartes à jour de façon réaliste — les visiteurs doivent trouver les bonnes portes et zones",
              "es": "Actualiza los mapas de forma realista: los visitantes deben encontrar las puertas y zonas adecuadas"
            }
          },
          {
            "question": {
              "vi": "Thương hiệu và bản đồ tổ hợp: tình huống 4, lựa chọn đúng là gì?",
              "en": "Brand and complex map: in situation 4, what is the right choice?",
              "zh": "品牌与综合体地图：情境 4，正确做法是什么？",
              "th": "แบรนด์และแผนที่คอมเพล็กซ์: สถานการณ์ 4 ควรเลือกอะไร?",
              "id": "Merek dan peta kompleks: pada situasi 4, pilihan yang benar apa?",
              "ms": "Jenama dan peta kompleks: dalam situasi 4, pilihan yang betul apa?",
              "fr": "Cartes de marque et de combo : scénario 4, quel est le bon choix ?",
              "es": "Mapas de marca y combinación: escenario 4, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Ẩn khu chưa sẵn sàng",
                  "en": "Hide areas not ready",
                  "zh": "隐藏未准备好的区域",
                  "th": "ซ่อนพื้นที่ที่ยังไม่พร้อม",
                  "id": "Sembunyikan area belum siap",
                  "ms": "Sembunyikan kawasan belum siap",
                  "fr": "La zone cachée n’est pas prête",
                  "es": "La zona oculta no está lista"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đăng công khai khi chưa kiểm",
                  "en": "Publish before checking",
                  "zh": "未检查就公开发布",
                  "th": "เผยแพร่ก่อนตรวจ",
                  "id": "Menerbitkan sebelum memeriksa",
                  "ms": "Menerbitkan sebelum menyemak",
                  "fr": "Publié publiquement lorsqu’il n’est pas vérifié",
                  "es": "Publicado públicamente cuando no se revisa"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Bỏ qua vì chưa ai hỏi",
                  "en": "Ignore it because nobody asked",
                  "zh": "没人问就忽略",
                  "th": "ไม่สนใจเพราะยังไม่มีใครถาม",
                  "id": "Mengabaikan karena belum ada yang bertanya",
                  "ms": "Mengabaikan kerana belum ada yang bertanya",
                  "fr": "Passez votre tour car personne ne vous a demandé",
                  "es": "Sáltalo porque nadie ha preguntado"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Sửa mọi khu cùng lúc",
                  "en": "Edit every area at once",
                  "zh": "一次修改所有区域",
                  "th": "แก้ทุกพื้นที่พร้อมกัน",
                  "id": "Mengubah semua area sekaligus",
                  "ms": "Mengubah semua kawasan serentak",
                  "fr": "Corrigez toutes les zones en même temps",
                  "es": "Arregla todas las zonas a la vez"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Ẩn khu chưa sẵn sàng — tránh khách đặt lịch nhầm",
              "en": "Hide areas not ready — it avoids wrong bookings",
              "zh": "隐藏未准备好的区域 — 这样避免错误预约",
              "th": "ซ่อนพื้นที่ที่ยังไม่พร้อม — ช่วยเลี่ยงการจองผิด",
              "id": "Sembunyikan area belum siap — ini mencegah pemesanan salah",
              "ms": "Sembunyikan kawasan belum siap — ini mencegah tempahan salah",
              "fr": "Se cacher n’est pas prêt — cela évite les invités qui prennent le mauvais rendez-vous",
              "es": "Esconderse no está listo — evita a los invitados que hacen la cita equivocada"
            }
          },
          {
            "question": {
              "vi": "Thương hiệu và bản đồ tổ hợp: tình huống 5, lựa chọn đúng là gì?",
              "en": "Brand and complex map: in situation 5, what is the right choice?",
              "zh": "品牌与综合体地图：情境 5，正确做法是什么？",
              "th": "แบรนด์และแผนที่คอมเพล็กซ์: สถานการณ์ 5 ควรเลือกอะไร?",
              "id": "Merek dan peta kompleks: pada situasi 5, pilihan yang benar apa?",
              "ms": "Jenama dan peta kompleks: dalam situasi 5, pilihan yang betul apa?",
              "fr": "Marques et cartes combinées : scénario 5, quel est le bon choix ?",
              "es": "Marcas y combinaciones: escenario 5, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Thu tiền ngoài hệ thống",
                  "en": "Collect money outside the system",
                  "zh": "在系统外收款",
                  "th": "เก็บเงินนอกระบบ",
                  "id": "Menerima uang di luar sistem",
                  "ms": "Menerima wang di luar sistem",
                  "fr": "Collecter de l’argent en dehors du système",
                  "es": "Recaudación de dinero fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Viết câu chuyện bằng lời dễ hiểu",
                  "en": "Write the story in plain words",
                  "zh": "用简单语言写故事",
                  "th": "เขียนเรื่องด้วยภาษาง่าย",
                  "id": "Tulis cerita dengan bahasa sederhana",
                  "ms": "Tulis cerita dengan bahasa mudah",
                  "fr": "Écrivez des histoires avec des mots faciles à comprendre",
                  "es": "Escribe historias con palabras fáciles de entender"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự đoán rồi lưu",
                  "en": "Guess and save",
                  "zh": "猜测后保存",
                  "th": "เดาแล้วบันทึก",
                  "id": "Menebak lalu menyimpan",
                  "ms": "Meneka lalu menyimpan",
                  "fr": "Devinez et sauvez-vous",
                  "es": "Adivina y sálvate"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xóa dữ liệu cũ để làm lại",
                  "en": "Delete old data and restart",
                  "zh": "删除旧资料后重做",
                  "th": "ลบข้อมูลเก่าแล้วเริ่มใหม่",
                  "id": "Menghapus data lama lalu mulai ulang",
                  "ms": "Memadam data lama lalu mula semula",
                  "fr": "Supprimer les anciennes données pour la refonte",
                  "es": "Eliminar datos antiguos para rehacer"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Viết câu chuyện bằng lời dễ hiểu — phụ huynh cần hiểu lợi ích thật",
              "en": "Write the story in plain words — families need real benefits",
              "zh": "用简单语言写故事 — 家长需要理解真实好处",
              "th": "เขียนเรื่องด้วยภาษาง่าย — ครอบครัวต้องเข้าใจประโยชน์จริง",
              "id": "Tulis cerita dengan bahasa sederhana — keluarga perlu manfaat nyata",
              "ms": "Tulis cerita dengan bahasa mudah — keluarga perlu manfaat sebenar",
              "fr": "Écrivez l’histoire avec des mots faciles à comprendre — les parents doivent comprendre les vrais bénéfices",
              "es": "Escribe la historia con palabras fáciles de entender — los padres deben comprender los beneficios reales"
            }
          },
          {
            "question": {
              "vi": "Thương hiệu và bản đồ tổ hợp: tình huống 6, lựa chọn đúng là gì?",
              "en": "Brand and complex map: in situation 6, what is the right choice?",
              "zh": "品牌与综合体地图：情境 6，正确做法是什么？",
              "th": "แบรนด์และแผนที่คอมเพล็กซ์: สถานการณ์ 6 ควรเลือกอะไร?",
              "id": "Merek dan peta kompleks: pada situasi 6, pilihan yang benar apa?",
              "ms": "Jenama dan peta kompleks: dalam situasi 6, pilihan yang betul apa?",
              "fr": "Marques et cartes combinées : scénario 6, quel est le bon choix ?",
              "es": "Marcas y mapas combinados: escenario 6, ¿cuál es la elección correcta?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Bỏ qua vì chưa ai hỏi",
                  "en": "Ignore it because nobody asked",
                  "zh": "没人问就忽略",
                  "th": "ไม่สนใจเพราะยังไม่มีใครถาม",
                  "id": "Mengabaikan karena belum ada yang bertanya",
                  "ms": "Mengabaikan kerana belum ada yang bertanya",
                  "fr": "Passez votre tour car personne ne vous a demandé",
                  "es": "Sáltalo porque nadie ha preguntado"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Sửa mọi khu cùng lúc",
                  "en": "Edit every area at once",
                  "zh": "一次修改所有区域",
                  "th": "แก้ทุกพื้นที่พร้อมกัน",
                  "id": "Mengubah semua area sekaligus",
                  "ms": "Mengubah semua kawasan serentak",
                  "fr": "Corrigez toutes les zones en même temps",
                  "es": "Arregla todas las zonas a la vez"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Duyệt trước khi xuất bản",
                  "en": "Review before publishing",
                  "zh": "发布前审核",
                  "th": "ตรวจสอบก่อนเผยแพร่",
                  "id": "Tinjau sebelum menerbitkan",
                  "ms": "Semak sebelum menerbitkan",
                  "fr": "Parcourez avant de publier",
                  "es": "Navega antes de publicar"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Đăng công khai khi chưa kiểm",
                  "en": "Publish before checking",
                  "zh": "未检查就公开发布",
                  "th": "เผยแพร่ก่อนตรวจ",
                  "id": "Menerbitkan sebelum memeriksa",
                  "ms": "Menerbitkan sebelum menyemak",
                  "fr": "Publié publiquement lorsqu’il n’est pas vérifié",
                  "es": "Publicado públicamente cuando no se revisa"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Duyệt trước khi xuất bản — nội dung công khai khó sửa hậu quả",
              "en": "Review before publishing — public mistakes are costly to fix",
              "zh": "发布前审核 — 公开错误修正成本高",
              "th": "ตรวจสอบก่อนเผยแพร่ — ความผิดพลาดสาธารณะแก้ยาก",
              "id": "Tinjau sebelum menerbitkan — kesalahan publik mahal diperbaiki",
              "ms": "Semak sebelum menerbitkan — kesalahan awam sukar dibaiki",
              "fr": "Parcourez avant de publier — contenu public dont les conséquences sont difficiles à corriger",
              "es": "Navega antes de publicar — contenido público cuyas consecuencias son difíciles de corregir"
            }
          }
        ]
      }
    },
    {
      "slug": "root-billing-addons-and-governance",
      "title": {
        "vi": "Gói, add-on và quản trị dữ liệu",
        "en": "Plans, add-ons, and data governance",
        "zh": "套餐、附加项与数据治理",
        "th": "แพ็กเกจ ส่วนเสริม และธรรมาภิบาลข้อมูล",
        "id": "Paket, add-on, dan tata kelola data",
        "ms": "Pelan, add-on dan tadbir urus data",
        "fr": "Forfaits, modules et gouvernance des données",
        "es": "Planes, complementos y gobierno de datos"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "root-billing-addons-and-governance",
          "title": {
            "vi": "Mua add-on, đọc hoá đơn gói và kiểm soát dữ liệu",
            "en": "Buy add-ons, read plan invoices, and control data",
            "zh": "购买附加项、查看套餐发票并管控数据",
            "th": "ซื้อส่วนเสริม อ่านใบแจ้งแพ็กเกจ และควบคุมข้อมูล",
            "id": "Membeli add-on, membaca tagihan paket, dan mengendalikan data",
            "ms": "Membeli add-on, membaca invois pelan dan mengawal data",
            "fr": "Acheter des modules, lire les factures et contrôler les données",
            "es": "Comprar complementos, leer facturas y controlar datos"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Mua add-on, đọc hoá đơn gói và kiểm soát dữ liệu\n\nCENTER thường tự mua Website add-on, Talent và AI Suite tại /admin/subscription; CENTER Hyper và COMPLEX được cấp theo hợp đồng nên không thấy mục mua gói. Hoá đơn gói nằm trong cùng màn. MoovPass là tính năng gói riêng, kiểm ở trang MoovPass hoặc PlanLimit; Website add-on không mở MoovPass. Quyền dữ liệu gồm yêu cầu xoá dữ liệu, nhật ký thao tác, cài đặt và cổng duyệt bản dịch.\n\n### Quy trình thao tác\n- Kiểm entitlement trước khi hứa tính năng: Website mở Tenant Page và các tab công khai của Inbox; Talent mở tuyển dụng và ví Talent; MoovPass là tính năng gói riêng.\n- Xử lý yêu cầu xoá dữ liệu theo đúng danh tính và phạm vi; thao tác này không hoàn tác.\n- Dùng nhật ký thao tác để truy nguyên thay đổi quan trọng; duyệt bản dịch trước khi nội dung ra công khai.\n\n### Lỗi cần tránh\n- Đừng nói Professional mặc định có Website hoặc MoovPass: Website cần add-on, MoovPass theo entitlement gói.\n- Đừng xoá dữ liệu để sửa một lỗi nhập liệu; dùng công cụ sửa đúng phạm vi.",
            "en": "## Buy add-ons, read plan invoices, and control data\n\nStandard CENTER buys Website, Talent, and AI Suite add-ons at /admin/subscription; Hyper CENTER and COMPLEX are provisioned by contract, so they do not see plan purchase. Plan invoices are in the same screen. MoovPass is a separate plan feature, checked on the MoovPass page or PlanLimit; the Website add-on does not enable MoovPass. Data controls include deletion requests, audit log, settings, and translation review.\n\n### Procedure\n- Check entitlement before promising features: Website unlocks Tenant Page and the public Inbox tabs; Talent unlocks recruitment and the Talent wallet; MoovPass is a separate plan feature.\n- Process deletion requests with verified identity and scope; the action cannot be undone.\n- Use the audit log to trace important changes; approve translations before content goes public.\n\n### Avoid\n- Do not say Professional includes Website or MoovPass by default: Website needs the add-on, MoovPass follows plan entitlement.\n- Do not delete data to fix an import mistake; use the correct scoped correction tool.",
            "zh": "## 购买附加项、查看套餐发票并管控数据\n\n普通 CENTER 在 /admin/subscription 购买 Website、Talent 和 AI Suite 附加项；Hyper CENTER 和 COMPLEX 按合同开通，不显示购买套餐。套餐发票也在同一页。MoovPass 是独立的套餐功能，在 MoovPass 页面或 PlanLimit 检查；Website 附加项不会开通 MoovPass。数据管控包括删除请求、操作日志、设置和翻译审核。\n\n### 操作步骤\n- 承诺功能前先查权益：Website 开通租户页面和公开收件箱标签；Talent 开通招聘和 Talent 钱包；MoovPass 是独立套餐功能。\n- 按已核实身份和范围处理删除请求，操作不可撤销。\n- 用操作日志追溯重要变更；内容公开前先审核翻译。\n\n### 常见错误\n- 不要说 Professional 默认包含 Website 或 MoovPass：Website 需要附加项，MoovPass 按套餐权益。\n- 不要用删除数据来修正导入错误，应使用正确的范围修正工具。",
            "th": "## ซื้อส่วนเสริม อ่านใบแจ้งแพ็กเกจ และควบคุมข้อมูล\n\nCENTER ปกติซื้อส่วนเสริม Website, Talent และ AI Suite ที่ /admin/subscription ส่วน Hyper CENTER และ COMPLEX เปิดตามสัญญาจึงไม่เห็นการซื้อแพ็กเกจ ใบแจ้งแพ็กเกจอยู่ในหน้าเดียวกัน MoovPass เป็นฟีเจอร์แพ็กเกจแยก ตรวจที่หน้า MoovPass หรือ PlanLimit ส่วนเสริม Website ไม่ได้เปิด MoovPass การควบคุมข้อมูลรวมคำขอลบ บันทึกการใช้งาน การตั้งค่า และการตรวจแปล\n\n### ขั้นตอนการใช้งาน\n- ตรวจสิทธิ์ก่อนสัญญาฟีเจอร์: Website เปิด Tenant Page และแท็บสาธารณะของ Inbox; Talent เปิดการรับสมัครและกระเป๋า Talent; MoovPass เป็นฟีเจอร์แพ็กเกจแยก\n- ดำเนินการคำขอลบตามตัวตนและขอบเขตที่ยืนยันแล้ว การกระทำนี้ย้อนกลับไม่ได้\n- ใช้บันทึกการใช้งานเพื่อติดตามการเปลี่ยนแปลงสำคัญ และอนุมัติคำแปลก่อนเผยแพร่\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าบอกว่า Professional มี Website หรือ MoovPass โดยปริยาย: Website ต้องมีส่วนเสริม MoovPass ตามสิทธิ์แพ็กเกจ\n- อย่าลบข้อมูลเพื่อแก้ข้อผิดพลาดการนำเข้า ให้ใช้เครื่องมือแก้ไขตามขอบเขต",
            "id": "## Membeli add-on, membaca tagihan paket, dan mengendalikan data\n\nCENTER standar membeli add-on Website, Talent, dan AI Suite di /admin/subscription; Hyper CENTER dan COMPLEX disediakan lewat kontrak sehingga tidak melihat pembelian paket. Tagihan paket ada di layar yang sama. MoovPass adalah fitur paket terpisah, dicek di halaman MoovPass atau PlanLimit; add-on Website tidak mengaktifkan MoovPass. Kontrol data mencakup permintaan penghapusan, audit log, pengaturan, dan tinjauan terjemahan.\n\n### Alur kerja\n- Periksa entitlement sebelum menjanjikan fitur: Website membuka Tenant Page dan tab Inbox publik; Talent membuka rekrutmen dan dompet Talent; MoovPass adalah fitur paket terpisah.\n- Proses permintaan penghapusan dengan identitas dan cakupan terverifikasi; tindakan ini tidak dapat dibatalkan.\n- Gunakan audit log untuk melacak perubahan penting; setujui terjemahan sebelum terbit.\n\n### Kesalahan umum\n- Jangan bilang Professional otomatis punya Website atau MoovPass: Website butuh add-on, MoovPass mengikuti entitlement paket.\n- Jangan hapus data untuk memperbaiki kesalahan impor; gunakan alat koreksi yang tepat.",
            "ms": "## Membeli add-on, membaca invois pelan dan mengawal data\n\nCENTER biasa membeli add-on Website, Talent dan AI Suite di /admin/subscription; Hyper CENTER dan COMPLEX disediakan melalui kontrak jadi tidak melihat pembelian pelan. Invois pelan ada pada skrin yang sama. MoovPass ialah ciri pakej berasingan, disemak di halaman MoovPass atau PlanLimit; add-on Website tidak membuka MoovPass. Kawalan data merangkumi permintaan pemadaman, log audit, tetapan dan semakan terjemahan.\n\n### Langkah kerja\n- Semak entitlement sebelum menjanjikan ciri: Website membuka Tenant Page dan tab Inbox awam; Talent membuka pengambilan dan dompet Talent; MoovPass ialah ciri pakej berasingan.\n- Proses permintaan pemadaman dengan identiti dan skop disahkan; tindakan ini tidak boleh dibatalkan.\n- Gunakan log audit untuk menjejak perubahan penting; luluskan terjemahan sebelum terbit.\n\n### Kesilapan biasa\n- Jangan kata Professional sudah ada Website atau MoovPass: Website perlu add-on, MoovPass mengikut entitlement pakej.\n- Jangan hapus data untuk membetulkan kesilapan import; guna alat pembetulan berskop.",
            "fr": "## Acheter des modules, lire les factures et contrôler les données\n\nUn CENTER standard achète les modules Website, Talent et AI Suite sur /admin/subscription ; Hyper CENTER et COMPLEX sont provisionnés par contrat et ne voient pas l’achat. Les factures sont sur le même écran. MoovPass est une fonction de forfait distincte, à vérifier sur la page MoovPass ou PlanLimit ; le module Website n’ouvre pas MoovPass. Les contrôles de données incluent les demandes de suppression, le journal d’audit, les paramètres et la validation des traductions.\n\n### Procédure\n- Vérifiez les droits avant de promettre : Website ouvre la page Tenant et les onglets publics d’Inbox ; Talent ouvre le recrutement et le portefeuille Talent ; MoovPass est une fonction de forfait distincte.\n- Traitez les demandes de suppression après vérification d’identité et de périmètre ; l’action est irréversible.\n- Utilisez le journal pour tracer les changements importants ; validez les traductions avant publication.\n\n### Erreurs à éviter\n- Ne dites pas que Professional inclut Website ou MoovPass : Website exige le module, MoovPass suit les droits du forfait.\n- Ne supprimez pas de données pour corriger une erreur d’import ; utilisez l’outil adapté.",
            "es": "## Comprar complementos, leer facturas y controlar datos\n\nUn CENTER estándar compra complementos Website, Talent y AI Suite en /admin/subscription; Hyper CENTER y COMPLEX se aprovisionan por contrato y no ven la compra. Las facturas están en la misma pantalla. MoovPass es una función de plan distinta, se comprueba en la página MoovPass o PlanLimit; el complemento Website no abre MoovPass. Los controles incluyen solicitudes de borrado, auditoría, ajustes y revisión de traducciones.\n\n### Procedimiento\n- Verifique derechos antes de prometer: Website abre Tenant Page y las pestañas públicas de Inbox; Talent abre reclutamiento y cartera Talent; MoovPass es una función de plan distinta.\n- Procese solicitudes de borrado con identidad y ámbito verificados; la acción es irreversible.\n- Use la auditoría para rastrear cambios; apruebe traducciones antes de publicar.\n\n### Errores a evitar\n- No diga que Professional incluye Website o MoovPass: Website requiere complemento, MoovPass sigue el derecho del plan.\n- No borre datos para corregir un error de importación; use la herramienta adecuada."
          },
          "practicePath": "/admin/subscription",
          "practiceLabel": {
            "vi": "Mở gói & add-on",
            "en": "Open plans & add-ons",
            "zh": "打开套餐与附加项",
            "th": "เปิดแพ็กเกจและส่วนเสริม",
            "id": "Buka paket & add-on",
            "ms": "Buka pelan & add-on",
            "fr": "Ouvrir les forfaits",
            "es": "Abrir planes"
          },
          "durationSec": 330,
          "accessPolicy": "INHERIT_COURSE"
        }
      ]
    },
    {
      "slug": "migration-and-moov-ai",
      "title": {
        "vi": "Migration Center và Moov AI",
        "en": "Migration Center and Moov AI",
        "zh": "移民中心与穆夫 AI",
        "th": "ศูนย์อพยพและAIมอฟ",
        "id": "Pusat Migrasi dan Moov AI",
        "ms": "Pusat Migrasi dan Moov AI",
        "fr": "Centre de migration et Moov AI",
        "es": "Centro de Migración y Moov AI"
      },
      "accessPolicy": "ROOT_COMMON",
      "lessons": [
        {
          "slug": "migration-center-and-moov-ai",
          "title": {
            "vi": "Chuyển dữ liệu an toàn và vận hành Moov AI",
            "en": "Migrate data safely and operate Moov AI",
            "zh": "安全数据传输与MoovAI操作",
            "th": "การถ่ายโอนข้อมูลที่ปลอดภัยและการใช้งาน Moov AI",
            "id": "Transfer data yang aman dan operasi Moov AI",
            "ms": "Pemindahan data yang selamat dan operasi Moov AI",
            "fr": "Transfert sécurisé de données et opération Moov AI",
            "es": "Transferencia segura de datos y operación de Moov AI"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Chuyển dữ liệu an toàn và vận hành Moov AI\n\n### Migration Center\n\nMigration Center tại `/admin/migration` dành cho chủ CENTER và COMPLEX chuyển dữ liệu từ Excel, CSV hoặc phần mềm cũ vào MoovPark. Đây là wizard nhập dữ liệu có mapping, preview và đối soát; không phải nút import nhanh trong danh sách Học viên. Hãy chạy trên file sao lưu, chọn đúng chi nhánh đích và tuyệt đối không đưa dữ liệu thật vào tenant demo.\n\n#### Quy trình thao tác\n\n- Mở Migration Center, tải file lên và chọn chi nhánh đích nếu dữ liệu thuộc một cơ sở cụ thể.\n- Kiểm từng sheet và mapping cột; sửa cột bị ghép sai rồi chỉ lưu mapping dùng lại khi cấu trúc file thật sự ổn định.\n- Chạy Preview trước. Preview chỉ phân tích, chưa ghi dữ liệu vào hệ thống.\n- Đọc các trạng thái CREATE, LINK, DUPLICATE, ERROR và SKIPPED; ưu tiên sửa ERROR và rà kỹ bản ghi trùng.\n- Tải file có chú thích Result và Reason để sửa nguồn. Khi cần an toàn tối đa, giữ Strict mode để từ chối chạy nếu preview còn lỗi.\n- Chỉ bấm chạy sau khi tổng số học viên, phụ huynh, đăng ký, công nợ và số buổi dự kiến đã khớp.\n- Sau khi hoàn tất, mở Reconcile để so sánh số dự kiến với dữ liệu đã tạo, rồi mới gửi mã kích hoạt cho phụ huynh.\n- Rollback chỉ dùng từ đúng job và sau khi đọc kỹ cảnh báo; dữ liệu đã phát sinh liên kết hoặc giao dịch sau migration có thể không còn phù hợp để hoàn tác.\n\n#### Lỗi cần tránh\n\nKhông bỏ qua Preview, không ép chạy khi chưa hiểu lỗi, không chọn nhầm chi nhánh và không gửi mã kích hoạt trước khi Reconcile đạt yêu cầu. Migration tạo nhiều hồ sơ liên quan; một file sai có thể làm lệch học viên, công nợ, đăng ký và lượt MoovPass cùng lúc.\n\n### Moov AI\n\nTrang `/admin/ai-assistant` mở cho chủ CENTER và COMPLEX, không phụ thuộc việc tenant có Website hay Hyper License. Tuy nhiên nhìn thấy màn quản trị không có nghĩa AI được dùng không giới hạn: khả năng gọi AI phụ thuộc entitlement và số dư credit của tenant. Credit được dùng chung cho trợ lý website, trợ lý gia đình và nháp đánh giá.\n\n#### Quy trình thao tác\n\n- Ở tab Câu hỏi gợi ý, đặt tối đa năm câu sát với điều phụ huynh và khách hàng thường hỏi.\n- Ở tab Tài liệu, tải nguồn kiến thức đúng, còn hiệu lực và không chứa dữ liệu cá nhân không cần thiết; xoá hoặc thay tài liệu đã lỗi thời.\n- Dùng Chat thử/Sandbox để kiểm câu trả lời trước khi đưa nội dung vào vận hành. Sandbox dùng để thử nghiệm, không thay thế việc đọc lịch sử trò chuyện thật.\n- Ở Cài đặt AI, rà cách trả lời và phạm vi thông tin; không cấu hình AI hứa giá, lịch học hoặc chính sách chưa được trung tâm xác nhận.\n- Đọc Lịch sử trò chuyện để tìm câu trả lời thiếu hoặc sai, sau đó sửa nguồn kiến thức thay vì chỉ xoá hội thoại.\n- Ở Thống kê, theo dõi lượt dùng, lead, câu chưa trả lời, số dư và lịch sử tiêu credit. Hệ thống cảnh báo khi dùng khoảng 80% và khi hết credit.\n- Trial có lượng credit dùng thử. Muốn mua gói AI theo tháng hoặc credit một lần thì tenant phải đủ điều kiện thanh toán; credit mua một lần có hạn dùng và được dùng sau phần credit tháng.\n- Khi dùng AI tạo nháp báo cáo học tập, chọn đúng ngôn ngữ phụ huynh, so sánh kỳ trước/radar nếu có, rồi người phụ trách phải đọc, chỉnh và duyệt trước khi gửi. AI không tự chịu trách nhiệm và không được tự gửi bản nháp cho phụ huynh.\n\n#### Lỗi cần tránh\n\nKhông nói Moov AI chỉ có ở CENTER Hyper, không hứa AI không giới hạn và không xem bản nháp AI là báo cáo đã duyệt. Khi câu trả lời sai, hãy kiểm knowledge, settings, lịch sử và credit trước khi kết luận hệ thống lỗi.",
            "en": "## Migrate data safely and operate Moov AI\n\n### Migration Center\n\nMigration Center at `/admin/migration` lets CENTER and COMPLEX owners move data from Excel, CSV, or legacy software into MoovPark. It is a mapped, previewed, and reconciled migration wizard, not the quick import action in the Students list.\n\n#### Operating workflow\n\n- Upload the file and select the correct destination branch.\n- Review every sheet and column mapping.\n- Run Preview first; preview does not write business data.\n- Review CREATE, LINK, DUPLICATE, ERROR, and SKIPPED rows.\n- Download the annotated Result/Reason file and keep Strict mode on when errors must block the run.\n- Run only after expected students, parents, registrations, receivables, and remaining sessions match.\n- Reconcile after completion, then send parent activation codes.\n- Use rollback only from the correct job and after reading its warning.\n\n#### Avoid\n\nDo not skip preview, force unclear errors, select the wrong branch, or invite parents before reconciliation.\n\n### Moov AI\n\nThe `/admin/ai-assistant` administration page is available to CENTER and COMPLEX owners and is not gated by Website or Hyper License. Actual AI use still depends on the tenant entitlement and available credits. Credits are shared by the website assistant, family assistant, and assessment drafts.\n\n#### Operating workflow\n\n- Set up to five useful suggested questions.\n- Maintain current, appropriate Knowledge Base documents.\n- Test answers in Sandbox before relying on new content.\n- Review AI Settings, real chat history, unanswered questions, usage, credit balance, and ledger.\n- Treat 80-percent and exhausted-credit alerts as operating warnings.\n- Eligible paid tenants can buy a monthly AI tier or one-off credits; one-off credits expire and are consumed after monthly credits.\n- For AI-assisted learning reports, choose the parent's language, review previous-period/radar context, and have a responsible person edit and approve the draft before sending it.\n\n#### Avoid\n\nDo not claim Moov AI is Hyper-only or unlimited, and never treat an AI draft as an approved report.",
            "zh": "## 安全数据传输与Moov AI操作  \n\n### 移民中心\n\n `/admin/migration` 的迁移中心用于 CENTER 和 COMPLEX 从 Excel、 CSV 或遗留软件传输数据到 MoovPark。这是一个数据导入向导，包含映射、预览和对账功能;不是学习者列表中的快速导入按钮。在备份文件上运行，选择正确的目标分支，且永远不要将真实数据放入演示租户。 \n\n#### 操作流程\n\n- 打开迁移中心，上传文件，如果数据属于特定设施，选择目标分支。 \n- 检查每个工作表和列的映射;修复不匹配的列，只有在文件结构真正稳定时才保存映射。 \n- 先运行预览。预览仅分析，不记录系统中的数据。 \n- 阅读 CREATE、 LINK、 DUPLICATE、 ERROR 和 SKIPPED状态;优先 ERROR 纠正和对重复记录的全面审查。 \n- 下载带有结果和理由注释的文件以纠正源代码。当需要最大安全时，保持严格模式，如果预览仍然有问题，则拒绝运行。 \n- 仅在学生、家长、注册人数、债务和预期课程总数匹配后才点击运行。 \n- 完成后，打开Reconcile，将期望数与生成数据进行比较，然后将激活码发送给父用户。 \n- 回滚仅使用正确的作业，并且在仔细阅读警告后;迁移后产生链接或事务的数据可能不再适合撤销。 \n\n#### 要避免的错误\n\n不要跳过预览，不要在不理解错误的情况下强制运行，不要选择错误分支，也不要在对账满意前发送激活码。迁移会创建多个相关记录;一个错误的文件可能会同时影响学生、债务、注册和 MoovPass 。 \n\n### 穆夫 AI \n\n `/admin/ai-assistant` 页面对 CENTER 和 COMPLEX业主开放，无论租户是否有网站或超级许可。但看到管理员界面并不意味着 AI 可以无限使用：拨打 AI 的能力取决于权限和租户的信用余额。网站助理、家庭助理和审核草稿的积分会共享。 \n\n#### 操作流程\n\n- 在“建议问题”标签中，设置最多五个与家长和客户常问的问题相近的问题。 \n- 在文档标签页中，下载正确的知识来源，该信息有效且不含不必要的个人数据;删除或替换过时文档。 \n- 在将内容投入使用前，使用测试聊天/沙盒检查答案。沙盒用于测试，不能替代阅读真实聊天记录。 \n- 在 AI设置中，查看回复方式及信息范围;请勿配置 AI 未经中心确认的价格、课程安排或政策。 \n- 阅读聊天记录以发现缺失或错误的答案，然后纠正知识来源，而不是直接删除对话内容。 \n- 在统计中，跟踪用户、潜在客户、未解之谜、余额和信用支出历史。系统会在约80%用完信用点时提醒你。 \n- 试用有试用积分。如果你想购买月度 AI 或一次性信用额度，租户必须有资格获得付款;一次性购买信用额度有效，可以在月度信用额度后使用。 \n- 使用 AI 创建学术报告草稿时，选择正确的母语言，如果有的话比较上一时期/雷达，然后负责人必须阅读、编辑并批准后提交。 AI 不对自己负责，也不允许自行向家长发送草稿。 \n\n#### 要避免的错误\n\n别说Moov AI 只在 CENTER Hyper上有，不保证无限 AI ，也不把草稿 AI 当作批准的报告。如果答案错了，先检查你的知识、设置、历史和信用记录，再断定系统有问题。",
            "th": "## การถ่ายโอนข้อมูลที่ปลอดภัยและการใช้งาน Moov AI \n\n### ศูนย์อพยพ\n\nศูนย์ย้ายข้อมูลที่ `/admin/migration` มีไว้สําหรับ CENTER และ COMPLEX โอนย้ายข้อมูลจาก Excel, CSV หรือซอฟต์แวร์รุ่นเก่าไปยัง MoovParkนี่คือตัวช่วยนําเข้าข้อมูลที่มีการแมป พรีวิว และกระทบยอด;ไม่ใช่ปุ่มนําเข้าด่วนในรายการผู้เรียนรันไฟล์สํารองข้อมูล เลือกสาขาเป้าหมายที่ถูกต้อง และอย่าใส่ข้อมูลจริงลงในผู้เช่าตัวอย่างเดโม \n\n#### กระบวนการปฏิบัติการ\n\n- เปิดศูนย์ย้ายข้อมูล อัปโหลดไฟล์ และเลือกสาขาปลายทางหากข้อมูลเป็นของสถานที่เฉพาะ \n- ตรวจสอบการแมปแต่ละชีตและคอลัมน์;แก้ไขคอลัมน์ที่ไม่ตรงกันและบันทึกการแมปเฉพาะเมื่อโครงสร้างไฟล์มีความเสถียรจริง ๆ \n- รันการแสดงตัวอย่างก่อนการแสดงตัวอย่างจะวิเคราะห์เท่านั้น ไม่ได้บันทึกข้อมูลในระบบ \n- อ่านสถานะ CREATE, LINK, DUPLICATE, ERROR และ SKIPPED;ให้ความสําคัญกับการแก้ไขและตรวจสอบข้อมูลซ้ํา ERROR อย่างละเอียด \n- ดาวน์โหลดไฟล์ที่มีคําอธิบายผลลัพธ์และเหตุผลเพื่อแก้ไขแหล่งที่มาเมื่อจําเป็นต้องมีความปลอดภัยสูงสุด ให้ใช้โหมด Strict เพื่อปฏิเสธการทํางานหากการแสดงตัวอย่างยังมีข้อผิดพลาด \n- คลิกทํางานเฉพาะหลังจากจํานวนนักเรียน ผู้ปกครอง การลงทะเบียน หนี้ และเซสชันที่คาดว่าจะเข้าร่วมครบถ้วนแล้ว \n- เมื่อเสร็จสิ้นแล้ว ให้เปิด Reconcile เพื่อเปรียบเทียบจํานวนที่คาดหวังกับข้อมูลที่สร้างขึ้น จากนั้นส่งรหัสเปิดใช้งานไปยังแอปหลัก \n- การย้อนกลับจะใช้งานที่ถูกต้องเท่านั้น และหลังจากอ่านคําเตือนอย่างละเอียด;ข้อมูลที่สร้างลิงก์หรือธุรกรรมหลังการย้ายข้อมูลอาจไม่เหมาะสมสําหรับการย้อนกลับอีกต่อไป \n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าข้าม Preview อย่าบังคับให้รันโดยไม่เข้าใจข้อผิดพลาด อย่าเลือกสาขาผิด และอย่าส่งรหัสเปิดใช้งานก่อนที่ Reconcile จะน่าพอใจการย้ายข้อมูลจะสร้างระเบียนที่เกี่ยวข้องหลายรายการ;ไฟล์ผิดเพียงไฟล์เดียวอาจทําให้นักเรียน หนี้สิน การลงทะเบียน และ MoovPass เบี่ยงเบนไปพร้อมกัน \n\n### มอฟ AI \n\nหน้า `/admin/ai-assistant` เปิดให้เจ้าของ CENTER และเจ้าของ COMPLEXไม่ว่าจะมีเว็บไซต์หรือ Hyper License ก็ตามอย่างไรก็ตาม การเห็นหน้าจอผู้ดูแลระบบไม่ได้หมายความว่า AI สามารถใช้ได้ไม่จํากัด: ความสามารถในการโทรหา AI ขึ้นอยู่กับสิทธิ์และยอดเครดิตของผู้เช่าเครดิตจะถูกแบ่งปันสําหรับผู้ช่วยเว็บไซต์ ผู้ช่วยบ้าน และร่างตรวจสอบ \n\n#### กระบวนการปฏิบัติการ\n\n- ในแท็บคําถามแนะนํา ให้ตั้งคําถามได้สูงสุดห้าข้อที่ใกล้เคียงกับสิ่งที่ผู้ปกครองและลูกค้ามักถาม \n- ในแท็บเอกสาร ดาวน์โหลดแหล่งข้อมูลที่ถูกต้องและไม่มีข้อมูลส่วนบุคคลที่ไม่จําเป็น;ลบหรือแทนที่เอกสารที่ล้าสมัย \n- ใช้ Test Chat/Sandbox เพื่อตรวจสอบคําตอบก่อนนําเนื้อหาไปใช้งานจริง Sandbox มีไว้สําหรับทดสอบ ไม่ใช่ทดแทนการอ่านประวัติแชทจริง \n- ในการตั้งค่า AIให้ตรวจสอบวิธีการตอบกลับและขอบเขตของข้อมูล;อย่ากําหนดค่าราคา ตารางเรียน หรือนโยบายที่ศูนย์ยังไม่ได้รับการยืนยัน AI สัญญา \n- อ่านประวัติแชทเพื่อค้นหาคําตอบที่ขาดหรือผิด จากนั้นแก้ไขแหล่งความรู้แทนที่จะลบบทสนทนา \n- ในสถิติ ติดตามผู้ใช้ ลูกค้าเป้าหมาย คําถามที่ยังไม่ได้รับคําตอบ ยอดคงเหลือ และประวัติการใช้จ่ายเครดิตระบบจะเตือนคุณเมื่อมีการใช้เครดิตประมาณ 80% และเมื่อเครดิตหมด \n- การทดลองใช้มีเครดิตทดลองใช้หากคุณต้องการซื้อ AI รายเดือนหรือเครดิตครั้งเดียว ผู้เช่าต้องมีสิทธิ์ได้รับการชําระเงิน;เครดิตการซื้อครั้งเดียวนั้นใช้ได้และสามารถใช้ได้หลังจากเครดิตรายเดือน \n- เมื่อใช้ AI เพื่อสร้างรายงานวิชาการร่าง ให้เลือกภาษาหลักที่ถูกต้อง เปรียบเทียบคาบเรียนก่อนหน้า/เรดาร์ถ้ามี จากนั้นผู้รับผิดชอบต้องอ่าน แก้ไข และอนุมัติก่อนส่ง AI ไม่รับผิดชอบต่อตนเองและไม่ได้รับอนุญาตให้ส่งร่างรายงานไปยังผู้ปกครองด้วยตนเอง \n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nอย่าบอกว่า Moov AI มีเฉพาะใน CENTER Hyper เท่านั้น ไม่ได้สัญญาว่าจะ AI ได้ไม่จํากัด และไม่ถือว่าร่าง AI เป็นรายงานที่ได้รับการอนุมัติถ้าคําตอบผิด ให้ตรวจสอบความรู้ การตั้งค่า ประวัติ และเครดิตก่อนจะสรุปว่าระบบมีปัญหา",
            "id": "## Transfer data aman dan operasi Moov AI \n\n### Pusat Migrasi\n\nMigration Center di `/admin/migration` digunakan untuk CENTER dan COMPLEX mentransfer data dari Excel, CSV , atau perangkat lunak lama ke MoovPark. Ini adalah wizard impor data dengan pemetaan, pratinjau, dan rekonsiliasi; bukan tombol impor cepat di daftar Learners. Jalankan pada file cadangan, pilih cabang target yang benar, dan jangan pernah memasukkan data nyata ke tenant demo. \n\n#### Proses Operasi\n\n- Buka Migration Center, unggah file, dan pilih cabang tujuan jika data tersebut milik fasilitas tertentu. \n- Periksa setiap pemetaan lembar dan kolom; perbaiki kolom yang tidak cocok dan simpan pemetaan hanya ketika struktur file benar-benar stabil. \n- Jalankan Pratinjau terlebih dahulu. Pratinjau hanya menganalisis, tidak merekam data dalam sistem. \n- Membaca status CREATE, LINK, DUPLICATE, ERROR , dan SKIPPED; memprioritaskan koreksi ERROR dan tinjauan menyeluruh terhadap catatan duplikat. \n- Unduh file dengan anotasi Result dan Reason untuk memperbaiki sumber. Jika keamanan maksimal diperlukan, pertahankan mode Strict untuk menolak dijalankan jika pratinjau masih bermasalah. \n- Klik jalankan hanya setelah total jumlah siswa, orang tua, pendaftaran, utang, dan sesi yang diharapkan telah cocok. \n- Setelah selesai, buka Reconcile untuk membandingkan angka yang diharapkan dengan data yang dihasilkan, lalu kirim kode aktivasi ke induk. \n- Rollback hanya menggunakan pekerjaan yang benar dan setelah membaca peringatan dengan cermat; data yang telah menghasilkan tautan atau transaksi setelah migrasi mungkin tidak lagi cocok untuk dibatalkan. \n\n#### Kesalahan yang harus dihindari\n\nJangan lewati Pratinjau, jangan paksa dijalankan tanpa memahami kesalahan, jangan pilih cabang yang salah, dan jangan kirim kode aktivasi sebelum Reconcile memuaskan. Migrasi membuat beberapa catatan terkait; satu file yang salah dapat memihak mahasiswa, utang, registrasi, dan MoovPass secara bersamaan. \n\n### Moov AI \n\nHalaman `/admin/ai-assistant` terbuka untuk pemilik CENTER dan COMPLEX, terlepas dari apakah penyewa memiliki Situs Web atau Lisensi Hyper. Namun, melihat layar admin tidak berarti AI dapat digunakan tanpa batas: kemampuan untuk menelepon AI bergantung pada hak dan saldo kredit penyewa. Kredit dibagikan untuk asisten situs web, asisten rumah, dan draft review. \n\n#### Proses Operasi\n\n- Di tab Pertanyaan yang Disarankan, atur hingga lima pertanyaan yang mendekati apa yang sering diajukan orang tua dan pelanggan. \n- Di tab Dokumen, unduh sumber pengetahuan yang benar, yang valid dan tidak berisi data pribadi yang tidak perlu; hapus atau ganti dokumen yang sudah usang. \n- Gunakan Test Chat/Sandbox untuk memeriksa jawaban sebelum menerapkan konten. Sandbox digunakan untuk pengujian, bukan pengganti membaca riwayat obrolan yang sebenarnya. \n- Di Pengaturan AI, tinjau cara membalas dan cakupan informasi; jangan mengonfigurasi harga janji AI , jadwal kelas, atau kebijakan yang belum dikonfirmasi oleh pusat. \n- Baca Riwayat Obrolan untuk menemukan jawaban yang hilang atau salah, lalu koreksi sumber pengetahuan daripada hanya menghapus percakapan. \n- Di Statistik, lacak pengguna, prospek, pertanyaan yang belum terjawab, saldo, dan riwayat pengeluaran kredit. Sistem akan memperingatkan Anda saat sekitar 80% digunakan dan ketika kredit Anda habis. \n- Kredit percobaan memiliki kredit percobaan. Jika Anda ingin membeli kredit AI bulanan atau satu kali, penyewa harus memenuhi syarat untuk pembayaran; kredit pembelian satu kali berlaku dan dapat digunakan setelah kredit bulanan. \n- Saat menggunakan AI untuk membuat draf laporan akademik, pilih bahasa induk yang benar, bandingkan periode/radar sebelumnya jika tersedia, dan kemudian orang yang bertanggung jawab harus membaca, mengedit, dan menyetujui sebelum mengirimkan. AI tidak bertanggung jawab atas diri sendiri dan tidak diperbolehkan mengirimkan draf langsung kepada orang tua. \n\n#### Kesalahan yang harus dihindari\n\nJangan bilang Moov hanya AI tersedia di CENTER Hyper, tidak menjanjikan AI tanpa batas, dan tidak memperlakukan draft AI sebagai laporan yang disetujui. Jika jawabannya salah, periksa pengetahuan, pengaturan, riwayat, dan kredit Anda sebelum menyimpulkan bahwa sistemnya bermasalah.",
            "ms": "## Pemindahan data yang selamat dan operasi Moov AI \n\n### Pusat Migrasi\n\nPusat Migrasi di `/admin/migration` adalah untuk CENTER dan COMPLEX memindahkan data dari Excel, CSV atau perisian warisan ke MoovPark. Ini adalah wizard import data dengan pemetaan, pratonton, dan penyelarasan; bukan butang import pantas dalam senarai Pelajar. Jalankan pada fail sandaran, pilih cabang sasaran yang betul, dan jangan sekali-kali masukkan data sebenar ke dalam penyewa demo. \n\n#### Proses Operasi\n\n- Buka Pusat Migrasi, muat naik fail, dan pilih cawangan destinasi jika data tersebut milik kemudahan tertentu. \n- Semak pemetaan setiap helaian dan lajur; betulkan lajur yang tidak sepadan dan simpan pemetaan hanya apabila struktur fail benar-benar stabil. \n- Jalankan Pratonton terlebih dahulu. Pratonton hanya menganalisis, tidak merekod data dalam sistem. \n- Membaca status CREATE, LINK, DUPLICATE, ERROR dan SKIPPED; mengutamakan pembetulan ERROR dan semakan menyeluruh terhadap rekod pendua. \n- Muat turun fail dengan anotasi Result dan Reason untuk membetulkan sumber. Apabila keselamatan maksimum diperlukan, kekalkan mod Strict supaya enggan dijalankan jika pratonton masih rosak. \n- Klik jalankan hanya selepas jumlah pelajar, ibu bapa, pendaftaran, hutang, dan sesi yang dijangka dipadankan. \n- Apabila anda selesai, buka Reconcile untuk membandingkan nombor yang dijangka dengan data yang dijana, kemudian hantar kod pengaktifan kepada induk. \n- Rollback hanya menggunakan tugas yang betul dan selepas membaca amaran dengan teliti; data yang telah menjana pautan atau transaksi selepas migrasi mungkin tidak lagi sesuai untuk dibatalkan. \n\n#### Kesilapan yang perlu dielakkan\n\nJangan langkau Pratonton, jangan paksa ia dijalankan tanpa memahami ralat, jangan pilih cabang yang salah, dan jangan hantar kod pengaktifan sebelum Reconcile memuaskan. Migrasi mencipta pelbagai rekod berkaitan; satu fail yang salah boleh mempengaruhi pelajar, hutang, pendaftaran, dan MoovPass pada masa yang sama. \n\n### Moov AI \n\nHalaman `/admin/ai-assistant` terbuka kepada pemilik CENTER dan COMPLEX, tanpa mengira sama ada penyewa mempunyai Laman Web atau Lesen Hiper. Walau bagaimanapun, melihat skrin pentadbir tidak bermakna AI boleh digunakan tanpa had: keupayaan untuk menghubungi AI bergantung pada kelayakan dan baki kredit penyewa. Kredit dikongsi untuk pembantu laman web, pembantu rumah, dan draf semakan. \n\n#### Proses Operasi\n\n- Dalam tab Soalan Cadangan, tetapkan sehingga lima soalan yang hampir sama dengan apa yang sering ditanya oleh ibu bapa dan pelanggan. \n- Dalam tab Dokumen, muat turun sumber pengetahuan yang betul, yang sah dan tidak mengandungi data peribadi yang tidak perlu; padam atau gantikan dokumen yang sudah lapuk. \n- Gunakan Test Chat/Sandbox untuk menyemak jawapan sebelum melaksanakan kandungan. Sandbox adalah untuk ujian, bukan pengganti untuk membaca sejarah sembang sebenar. \n- Dalam Tetapan AI, semak cara membalas dan skop maklumat; jangan konfigurasikan harga janji AI , jadual kelas, atau polisi yang belum disahkan oleh pusat. \n- Baca Sejarah Sembang untuk mencari jawapan yang hilang atau salah, kemudian betulkan sumber pengetahuan dan bukannya hanya memadam perbualan. \n- Dalam Statistik, jejak pengguna, prospek, soalan yang belum terjawab, baki, dan sejarah perbelanjaan kredit. Sistem memberi amaran apabila kira-kira 80% digunakan dan apabila kredit anda habis. \n- Percubaan mempunyai kredit percubaan. Jika anda ingin membeli AI bulanan atau kredit sekali sahaja, penyewa mesti layak untuk pembayaran; kredit pembelian sekali sahaja adalah sah dan boleh digunakan selepas kredit bulanan. \n- Apabila menggunakan AI untuk menyediakan draf laporan akademik, pilih bahasa induk yang betul, bandingkan tempoh atau radar sebelumnya jika ada, dan kemudian orang yang bertanggungjawab mesti membaca, mengedit dan meluluskan sebelum menghantar. AI tidak bertanggungjawab ke atas diri sendiri dan tidak dibenarkan menghantar draf kepada ibu bapa sendiri. \n\n#### Kesilapan yang perlu dielakkan\n\nJangan kata Moov hanya AI tersedia dalam CENTER Hyper, tidak menjanjikan AI tanpa had, dan tidak menganggap draf AI sebagai laporan yang diluluskan. Apabila jawapan salah, semak pengetahuan, tetapan, sejarah, dan kredit anda sebelum membuat kesimpulan bahawa sistem itu rosak.",
            "fr": "## Transfert sécurisé de données et opération Moov AI \n\n### Centre de migration\n\nLe Centre de migration à `/admin/migration` est destiné à CENTER et COMPLEX transférer des données depuis Excel, CSV ou des logiciels hérités vers MoovPark. Il s’agit d’un assistant d’importation de données avec mappage, aperçu et rapprochement ; pas un bouton d’importation rapide dans la liste des apprenants. Exécutez sur le fichier de sauvegarde, sélectionnez la branche cible correcte, et ne mettez jamais de données réelles dans le locataire de démo. \n\n#### Processus d’opération\n\n- Ouvrir le Centre de migration, télécharger le fichier et sélectionner la branche de destination si les données appartiennent à une installation spécifique. \n- Vérifier chaque mappage de feuille et de colonne ; corriger les colonnes incompatibles et enregistrer le mappage uniquement lorsque la structure du fichier est vraiment stable. \n- Exécutez d’abord l’Aperçu. L’Aperçu ne fait qu’analyser, n’enregistre pas les données dans le système. \n- Lire les statuts CREATE, LINK, DUPLICATE, ERROR et SKIPPED; prioriser la correction ERROR et l’examen approfondi des documents en double. \n- Télécharger un fichier avec les annotations Résultat et Raison pour corriger la source. Lorsque la sécurité maximale est requise, maintenir le mode Strict pour refuser de s’exécuter si l’aperçu est encore défectueux. \n- Cliquez sur exécuter uniquement après que le nombre total d’élèves, parents, inscriptions, dettes et sessions attendues a été correspondant. \n- Une fois terminé, ouvrez Reconcile pour comparer le nombre attendu aux données générées, puis envoyez le code d’activation au parent. \n- Le retour en arrière n’utilise que la bonne tâche et, après avoir lu attentivement l’avertissement ; les données ayant généré des liens ou des transactions après migration peuvent ne plus être adaptées à l’annulation. \n\n#### Erreurs à éviter\n\nNe pas passer l’Aperçu, ne forcez pas l’exécution sans comprendre l’erreur, ne sélectionnez pas la mauvaise branche, et n’envoyez pas le code d’activation avant que le Concili ne soit satisfaisant. La migration crée plusieurs dossiers liés ; un seul fichier erroné peut fausser les étudiants, les dettes, les inscriptions et MoovPass en même temps. \n\n### Moov AI \n\nLa page `/admin/ai-assistant` est ouverte aux CENTER et COMPLEXpropriétaires, que le locataire possède un site web ou une licence Hyper. Cependant, voir l’écran d’administration ne signifie pas que AI peut être utilisé illimitément : la possibilité d’appeler AI dépend du droit et du solde de crédit du locataire. Les crédits sont partagés pour les assistants de site web, les assistants à domicile et les brouillons de révision. \n\n#### Processus d’opération\n\n- Dans l’onglet Questions suggérées, configurez jusqu’à cinq questions proches de ce que les parents et clients demandent souvent. \n- Dans l’onglet Documents, télécharger la source de connaissance correcte, valide et ne contenant pas de données personnelles inutiles ; supprimer ou remplacer les documents obsolètes. \n- Utiliser le chat de test / bac à sable pour vérifier les réponses avant de mettre le contenu en action. Le bac à sable sert à tester, pas à lire l’historique réel du chat. \n- Dans AIParamètres, revoir la manière de répondre et la portée des informations ; ne pas configurer AI promettre de prix, de calendriers de cours ou de politiques qui n’ont pas été confirmés par le centre. \n- Lire l’historique du chat pour trouver des réponses manquantes ou incorrectes, puis corriger la source des connaissances au lieu de simplement supprimer la conversation. \n- Dans Statistiques, suivez les utilisateurs, prospects, questions sans réponse, soldes et historique de dépenses de crédit. Le système vous avertit lorsqu’environ 80 % est utilisé et que vous épuisez vos crédits. \n- L’essai comporte un crédit d’essai. Si vous souhaitez acheter un AI mensuel ou un crédit unique, le locataire doit être éligible au paiement ; le crédit d’achat unique est valide et peut être utilisé après le crédit mensuel. \n- Lors de l’utilisation du AI pour créer un projet de rapport académique, sélectionnez la bonne langue parente, comparez la période ou le radar précédent si disponible, puis la personne responsable doit lire, éditer et approuver avant de soumettre. AI ne sont pas responsables d’eux-mêmes et ne sont pas autorisés à envoyer eux-mêmes les brouillons aux parents. \n\n#### Erreurs à éviter\n\nNe dites pas que Moov AI disponible uniquement dans CENTER Hyper, ne promet pas de AI illimités, et ne considère pas les brouillons AI comme des rapports approuvés. Quand la réponse est erronée, vérifiez vos connaissances, vos paramètres, votre historique et vos crédits avant de conclure que le système est défectueux.",
            "es": "## Transferencia segura de datos y operación Moov AI \n\n### Centro de Migración\n\nEl Centro de Migración en `/admin/migration` es para CENTER y COMPLEX transferir datos desde Excel, CSV o software heredado a MoovPark. Este es un asistente de importación de datos con mapeo, vista previa y conciliación; no un botón de importación rápida en la lista de Aprendices. Ejecuta en el archivo de respaldo, selecciona la rama de destino correcta y nunca metas datos reales en el inquilino de demostración. \n\n#### Proceso de Operación\n\n- Abrir el Centro de Migración, subir el archivo y seleccionar la rama de destino si los datos pertenecen a una instalación específica. \n- Revisar cada mapeo de hojas y columnas; corregir columnas desajustadas y guardar el mapeo solo cuando la estructura del archivo sea realmente estable. \n- Ejecuta primero la Vista Previa. La Vista previa solo analiza, no registra datos en el sistema. \n- Leer los estados de CREATE, LINK, DUPLICATE, ERROR y SKIPPED; priorizar la corrección ERROR y la revisión exhaustiva de los registros duplicados. \n- Descargar un archivo con anotaciones de Resultado y Razón para corregir la fuente. Cuando se requiera máxima seguridad, mantener el modo Estricto para negarse a ejecutarse si la vista previa sigue defectuosa. \n- Haz clic en ejecutar solo después de que el número total de estudiantes, padres, matriculaciones, deudas y sesiones previstas haya coincidido. \n- Cuando termines, abre Reconcile para comparar el número esperado con los datos generados, y luego envía el código de activación al padre. \n- El rollback solo utiliza el trabajo correcto y, tras leer detenidamente la advertencia; los datos que han generado enlaces o transacciones tras la migración pueden ya no ser aptos para deshacerse. \n\n#### Errores que evitar\n\nNo te saltes la vista previa, no la fuerces a ejecutarse sin entender el error, no selecciones la rama incorrecta y no envíes el código de activación antes de que la Reconciliación sea satisfactoria. La migración crea múltiples registros relacionados; un archivo incorrecto puede desequilibrar estudiantes, deudas, inscripciones y MoovPass al mismo tiempo. \n\n### Moov AI \n\nLa página de `/admin/ai-assistant` está abierta a propietarios de CENTER y COMPLEX, independientemente de si el inquilino tiene una Página Web o una Hiperlicencia. Sin embargo, ver la pantalla de administración no significa que AI pueda usarse ilimitadamente: la posibilidad de llamar a AI depende del derecho y del saldo crediticio del inquilino. Los créditos se comparten para asistentes de página web, asistentes domésticos y borradores de revisión. \n\n#### Proceso de Operación\n\n- En la pestaña de Preguntas Sugiridas, configura hasta cinco preguntas que se acerquen a lo que suelen preguntar padres y clientes. \n- En la pestaña Documentos, descargar la fuente correcta de conocimiento, que sea válida y no contenga datos personales innecesarios; eliminar o reemplazar documentos obsoletos. \n- Utiliza el chat de prueba/Sandbox para comprobar las respuestas antes de poner el contenido en acción. El Sandbox es para evaluar, no para leer el historial real del chat. \n- En AIConfiguración, revisar cómo responder y el alcance de la información; no configurar AI prometer precios, horarios de clases ni políticas que no hayan sido confirmados por el centro. \n- Lee el historial del chat para encontrar respuestas faltantes o incorrectas, y luego corrige la fuente del conocimiento en lugar de simplemente borrar la conversación. \n- En Estadística, haz un seguimiento de usuarios, pistas, preguntas sin respuesta, saldos e historial de gastos crediticios. El sistema te avisa cuando se usa alrededor del 80% y cuando te quedas sin créditos. \n- La prueba tiene un crédito de prueba. Si quieres comprar un crédito mensual AI o un crédito único, el inquilino debe ser elegible para el pago; el crédito por compra única es válido y puede utilizarse después del crédito mensual. \n- Al utilizar el AI para crear un borrador de informe académico, seleccionar el idioma correcto de los padres, comparar el periodo/radar anterior si está disponible, y luego la persona responsable debe leer, editar y aprobar antes de enviarlo. AI no se hacen responsables de sí mismos y no pueden enviar borradores a los padres por sí mismos. \n\n#### Errores que evitar\n\nNo digas que Moov solo AI disponible en CENTER Hyper, no promete AI ilimitada y no trata los borradores AI como informes aprobados. Cuando la respuesta sea incorrecta, revisa tus conocimientos, configuraciones, historial y créditos antes de concluir que el sistema está defectuoso."
          },
          "practicePath": "/admin/migration",
          "practiceLabel": {
            "vi": "Mở Migration Center",
            "en": "Open Migration Center",
            "zh": "开设移民中心",
            "th": "เปิดศูนย์ย้ายข้อมูล",
            "id": "Buka Pusat Migrasi",
            "ms": "Buka Pusat Migrasi",
            "fr": "Ouvrir le Centre de Migration",
            "es": "Abrir el Centro de Migración"
          },
          "durationSec": 600,
          "accessPolicy": "ROOT_COMMON",
          "videoSections": [
            {
              "title": {
                "vi": "Migration Center: chuyển dữ liệu có kiểm soát",
                "en": "Migration Center: controlled data migration",
                "zh": "Migration Center: controlled data migration",
                "th": "Migration Center: controlled data migration",
                "id": "Migration Center: controlled data migration",
                "ms": "Migration Center: controlled data migration"
              },
              "practicePath": "/admin/migration",
              "practiceLabel": {
                "vi": "Mở Migration Center",
                "en": "Open Migration Center",
                "zh": "Open Migration Center",
                "th": "Open Migration Center",
                "id": "Open Migration Center",
                "ms": "Open Migration Center"
              }
            },
            {
              "title": {
                "vi": "Moov AI: nội dung, thử nghiệm, thống kê và credit",
                "en": "Moov AI: knowledge, testing, usage, and credits",
                "zh": "Moov AI: knowledge, testing, usage, and credits",
                "th": "Moov AI: knowledge, testing, usage, and credits",
                "id": "Moov AI: knowledge, testing, usage, and credits",
                "ms": "Moov AI: knowledge, testing, usage, and credits"
              },
              "practicePath": "/admin/ai-assistant",
              "practiceLabel": {
                "vi": "Mở Moov AI",
                "en": "Open Moov AI",
                "zh": "Open Moov AI",
                "th": "Open Moov AI",
                "id": "Open Moov AI",
                "ms": "Open Moov AI"
              }
            }
          ],
          "extraVideoScreens": [
            "/admin/reports"
          ]
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Bước nào bắt buộc phải làm trước khi Migration ghi dữ liệu thật?",
              "en": "What must happen before Migration writes live data?",
              "zh": "迁移写入真实数据前需要哪些步骤？",
              "th": "ขั้นตอนใดบ้างที่ต้องทําก่อนจะย้ายข้อมูลจริง?",
              "id": "Langkah apa saja yang diperlukan sebelum migrasi menulis data nyata?",
              "ms": "Apakah langkah yang diperlukan sebelum migrasi menulis data sebenar?",
              "fr": "Quelles étapes sont nécessaires avant que la migration n’écrive de vraies données ?",
              "es": "¿Qué pasos se requieren antes de que la migración escriba datos reales?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gửi mã kích hoạt",
                  "en": "Send activation codes",
                  "zh": "发送激活码",
                  "th": "ส่งรหัสเปิดใช้งาน",
                  "id": "Kirim kode aktivasi",
                  "ms": "Hantar kod pengaktifan",
                  "fr": "Envoyez un code d’activation",
                  "es": "Envía un código de activación"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Chạy Preview và kiểm kết quả",
                  "en": "Run Preview and review the result",
                  "zh": "运行预览并查看结果",
                  "th": "รันดูตัวอย่างและตรวจสอบผลลัพธ์",
                  "id": "Jalankan Pratinjau dan periksa hasilnya",
                  "ms": "Jalankan Pratonton dan semak hasilnya",
                  "fr": "Lance l’aperçu et vérifie les résultats",
                  "es": "Ejecuta la vista previa y revisa los resultados"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mua Website add-on",
                  "en": "Buy the Website add-on",
                  "zh": "购买网站附加组件",
                  "th": "ซื้อส่วนเสริมเว็บไซต์",
                  "id": "Beli add-on Situs Web",
                  "ms": "Beli aksesori laman web",
                  "fr": "Acheter des extensions pour le site web",
                  "es": "Comprar complementos para la web"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xoá toàn bộ hồ sơ cũ",
                  "en": "Delete all old records",
                  "zh": "删除所有旧账号",
                  "th": "ลบโปรไฟล์เก่าทั้งหมด",
                  "id": "Hapus semua profil lama",
                  "ms": "Padam semua profil lama",
                  "fr": "Supprimer tous les anciens profils",
                  "es": "Elimina todos los perfiles antiguos"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Preview là dry-run: giúp kiểm mapping, lỗi và bản ghi trùng trước khi ghi dữ liệu.",
              "en": "Preview is a dry run that exposes mapping issues, errors, and duplicates before writing data.",
              "zh": "预览是预演：在记录数据前检查映射、错误和重复记录有助于。",
              "th": "Preview เป็นแบบทดลอง: ช่วยตรวจสอบการแมป ข้อผิดพลาด และบันทึกซ้ําก่อนบันทึกข้อมูล",
              "id": "Pratinjau adalah proses uji coba kering: membantu memeriksa pemetaan, kesalahan, dan catatan duplikat sebelum merekam data.",
              "ms": "Pratonton adalah latihan kering: ia membantu memeriksa pemetaan, ralat, dan rekod pendua sebelum merekod data.",
              "fr": "L’aperçu est un essai à blanc : il aide de vérifier la correspondance, les erreurs et les enregistrements doublés avant d’enregistrer les données.",
              "es": "La vista previa es un ensayo en seco: ayuda a comprobar el mapeo, errores y registros duplicados antes de registrar datos."
            }
          },
          {
            "question": {
              "vi": "Sau khi migration chạy xong, khi nào nên gửi mã kích hoạt cho phụ huynh?",
              "en": "When should parent activation codes be sent after migration?",
              "zh": "迁移完成后，激活码应该什么时候发送给母公司？",
              "th": "เมื่อการย้ายข้อมูลเสร็จสิ้น รหัสเปิดใช้งานควรส่งไปยังบริษัทแม่เมื่อใด?",
              "id": "Setelah migrasi selesai, kapan kode aktivasi harus dikirim ke induk?",
              "ms": "Setelah migrasi selesai, bilakah kod pengaktifan harus dihantar kepada induk?",
              "fr": "Une fois la migration terminée, quand le code d’activation doit-il être envoyé au parent ?",
              "es": "Una vez completada la migración, ¿cuándo debe enviarse el código de activación al padre?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Ngay khi upload file",
                  "en": "Immediately after upload",
                  "zh": "文件上传后立刻",
                  "th": "ทันทีที่ไฟล์ถูกอัปโหลด",
                  "id": "Segera setelah file diunggah",
                  "ms": "Sebaik sahaja fail dimuat naik",
                  "fr": "Dès que le fichier est téléchargé",
                  "es": "En cuanto se suba el archivo"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ngay khi lưu mapping",
                  "en": "Immediately after saving mappings",
                  "zh": "一旦你保存了映射",
                  "th": "ทันทีที่คุณบันทึกแผนที่",
                  "id": "Begitu Anda menyimpan pemetaan",
                  "ms": "Sebaik sahaja anda menyimpan pemetaan",
                  "fr": "Dès que vous sauvegardez la cartographie",
                  "es": "En cuanto guardes el mapeo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Sau khi Reconcile xác nhận dữ liệu đạt yêu cầu",
                  "en": "After Reconcile confirms the data is acceptable",
                  "zh": "Reconcile确认数据令人满意后",
                  "th": "หลังจาก Reconcile ยืนยันว่าข้อมูลเป็นที่น่าพอใจ",
                  "id": "Setelah Reconcile mengonfirmasi data memuaskan",
                  "ms": "Selepas Reconcile mengesahkan data adalah memuaskan",
                  "fr": "Après que Reconcile confirme que les données sont satisfaisantes",
                  "es": "Después de que Reconcile confirma que los datos son satisfactorios"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Trước khi xem các dòng lỗi",
                  "en": "Before reviewing error rows",
                  "zh": "在查看误差线之前",
                  "th": "ก่อนดูบรรทัดข้อผิดพลาด",
                  "id": "Sebelum melihat garis kesalahan",
                  "ms": "Sebelum melihat garis ralat",
                  "fr": "Avant de visualiser les lignes d’erreur",
                  "es": "Antes de ver las líneas de error"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Reconcile phải được kiểm trước để tránh mời phụ huynh vào hồ sơ sai hoặc thiếu.",
              "en": "Reconcile first so parents are not invited into incorrect or incomplete records.",
              "zh": "必须提前检查和解，以避免邀请父母进入错误或缺失的个人资料。",
              "th": "ต้องตรวจสอบ Reconcile ล่วงหน้าเพื่อหลีกเลี่ยงการเชิญผู้ปกครองไปยังโปรไฟล์ที่ผิดหรือขาดหายไป",
              "id": "Rekonsiliasi harus diperiksa sebelumnya agar tidak mengundang orang tua ke profil yang salah atau hilang.",
              "ms": "Reconcile mesti disemak terlebih dahulu untuk mengelakkan menjemput ibu bapa ke profil yang salah atau hilang.",
              "fr": "La réconciliation doit être vérifiée à l’avance pour éviter d’inviter les parents à un profil incorrect ou manquant.",
              "es": "La reconciliación debe comprobarse con antelación para evitar invitar a los padres al perfil equivocado o ausente."
            }
          },
          {
            "question": {
              "vi": "Ai nhìn thấy trang quản trị Moov AI trong course OPERATIONS?",
              "en": "Who can access the Moov AI administration page in the OPERATIONS course?",
              "zh": "谁能看到OPERATIONS课程中的MoovAI管理员页面？",
              "th": "ใครเห็นหน้าผู้ดูแลระบบ Moov AI ในคอร์ส OPERATIONS?",
              "id": "Siapa yang melihat halaman admin Moov AI di kursus OPERATIONS?",
              "ms": "Siapa yang melihat halaman admin Moov AI dalam kursus OPERATIONS?",
              "fr": "Qui voit la page d’administration Moov AI dans le cours OPERATIONS?",
              "es": "¿Quién ve la página de administración de Moov AI en el curso OPERATIONS?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ tài khoản trung tâm thuộc gói cao nhất",
                  "en": "Only center accounts on the highest tier",
                  "zh": "只有最高平面的中央叙述",
                  "th": "เฉพาะบัญชีกลางของแผนสูงสุดเท่านั้น",
                  "id": "Hanya akun pusat dari rencana tertinggi",
                  "ms": "Hanya akaun pusat pelan tertinggi",
                  "fr": "Seul le compte central du plan le plus élevé",
                  "es": "Solo la cuenta central del plan más alto"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Chỉ COMPLEX",
                  "en": "COMPLEX only",
                  "zh": "只有 COMPLEX",
                  "th": "แค่ COMPLEX",
                  "id": "Hanya COMPLEX",
                  "ms": "Hanya COMPLEX",
                  "fr": "Seulement COMPLEX",
                  "es": "Solo COMPLEX"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chủ CENTER và COMPLEX",
                  "en": "CENTER and COMPLEX owners",
                  "zh": "CENTER和COMPLEX",
                  "th": "CENTERและCOMPLEX",
                  "id": "CENTER dan COMPLEX",
                  "ms": "CENTER dan COMPLEX",
                  "fr": "CENTER et COMPLEX",
                  "es": "CENTER y COMPLEX"
                },
                "correct": true
              },
              {
                "key": "D",
                "text": {
                  "vi": "Chỉ tenant có Website",
                  "en": "Only tenants with Website",
                  "zh": "只有租户才有网站",
                  "th": "มีเพียงผู้เช่าเท่านั้นที่มีเว็บไซต์",
                  "id": "Hanya penyewa yang memiliki situs web",
                  "ms": "Hanya penyewa yang mempunyai laman web",
                  "fr": "Seuls les locataires ont un site web",
                  "es": "Solo los inquilinos tienen una página web"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Trang quản trị mở cho CENTER và COMPLEX; entitlement và credit quyết định khả năng sử dụng AI thực tế.",
              "en": "The page is available to CENTER and COMPLEX owners; entitlement and credits determine actual AI use.",
              "zh": "管理页面对 CENTER 开放， COMPLEX;权利和署名决定了实际 AI 的可用性。",
              "th": "หน้าผู้ดูแลระบบเปิดให้ CENTER และ COMPLEX;สิทธิ์และเครดิตเป็นตัวกําหนดการใช้งานของ AI จริง",
              "id": "Halaman admin terbuka untuk CENTER dan COMPLEX; hak dan kredit menentukan kegunaan AI sebenarnya.",
              "ms": "Halaman pentadbir terbuka kepada CENTER dan COMPLEX; kelayakan dan kredit menentukan kebolehgunaan AI sebenar.",
              "fr": "La page d’administration est ouverte à CENTER et COMPLEX; les droits et le crédit déterminent l’utilisabilité réelle de la AI .",
              "es": "La página de administración está abierta a CENTER y COMPLEX; los derechos y el crédito determinan la usabilidad del AI real."
            }
          },
          {
            "question": {
              "vi": "Khi Moov AI trả lời sai, cách xử lý đúng là gì?",
              "en": "What is the correct response when Moov AI gives a wrong answer?",
              "zh": "当Moov AI 答错时，正确的处理方式是什么？",
              "th": "เมื่อ Moov AI ตอบผิด วิธีจัดการที่ถูกต้องคืออะไร?",
              "id": "Ketika Moov AI menjawab dengan salah, apa penanganan yang benar?",
              "ms": "Apabila Moov AI menjawab dengan salah, apakah pengendalian yang betul?",
              "fr": "Quand Moov AI mal répondu, quelle est la bonne prise en charge ?",
              "es": "Cuando Moov AI respondido mal, ¿cuál es la forma correcta de manejar?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ xoá lịch sử chat",
                  "en": "Only delete chat history",
                  "zh": "只删除聊天记录",
                  "th": "ลบประวัติแชทเท่านั้น",
                  "id": "Hanya hapus riwayat obrolan",
                  "ms": "Padam sejarah sembang sahaja",
                  "fr": "Supprimer uniquement l’historique des discussions",
                  "es": "Borrar solo el historial de chats"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Kiểm lịch sử, knowledge và settings rồi sửa nguồn",
                  "en": "Review history, knowledge, and settings, then fix the source",
                  "zh": "检查你的历史记录、知识和设置，编辑源代码",
                  "th": "ตรวจสอบประวัติ ความรู้ และการตั้งค่าของคุณ แล้วแก้ไขซอร์สโค้ด",
                  "id": "Periksa riwayat, pengetahuan, dan pengaturan Anda serta edit sumbernya",
                  "ms": "Semak sejarah, pengetahuan, dan tetapan anda serta sunting sumber",
                  "fr": "Vérifiez votre historique, vos connaissances et vos paramètres, puis modifiez la source",
                  "es": "Revisa tu historial, conocimientos y configuraciones y edita la fuente"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tăng ngay năm câu hỏi gợi ý",
                  "en": "Immediately add five suggested questions",
                  "zh": "增加五个建议问题",
                  "th": "เพิ่มคําถามที่แนะนําห้าข้อ",
                  "id": "Tingkatkan lima pertanyaan yang disarankan",
                  "ms": "Tingkatkan lima soalan yang dicadangkan",
                  "fr": "Augmentez les cinq questions suggérées",
                  "es": "Aumenta las cinco preguntas sugeridas"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Chuyển tenant sang Hyper",
                  "en": "Move the tenant to Hyper",
                  "zh": "将租户转移到 Hyper",
                  "th": "โอนย้ายผู้เช่าไปยัง Hyper",
                  "id": "Pindahkan tenant ke Hyper",
                  "ms": "Pindahkan penyewa ke Hyper",
                  "fr": "Transfert du locataire vers Hyper",
                  "es": "Transferir inquilino a Hyper"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chất lượng câu trả lời được cải thiện từ nguồn kiến thức và cấu hình đúng, không phải bằng cách che lịch sử.",
              "en": "Answer quality improves through accurate knowledge and settings, not by hiding history.",
              "zh": "答案质量的提升来自正确的知识来源和配置，而非掩盖历史。",
              "th": "คุณภาพของคําตอบจะดีขึ้นจากแหล่งความรู้และการจัดวางที่ถูกต้อง ไม่ใช่โดยการปกปิดประวัติศาสตร์",
              "id": "Kualitas jawaban meningkat dari sumber pengetahuan dan konfigurasi yang tepat, bukan dengan menyembunyikan sejarah.",
              "ms": "Kualiti jawapan dipertingkatkan daripada sumber pengetahuan dan konfigurasi yang betul, bukan dengan menyembunyikan sejarah.",
              "fr": "La qualité des réponses s’améliore grâce à la bonne source de connaissance et de configuration, et non en masquant l’histoire.",
              "es": "La calidad de las respuestas mejora con la fuente adecuada de conocimiento y configuración, no enmascarando la historia."
            }
          },
          {
            "question": {
              "vi": "Credit Moov AI được dùng chung cho nhóm nào?",
              "en": "Which features share Moov AI credits?",
              "zh": "Credit Moov AI 分享对象是哪个群体？",
              "th": "Credit Moov AI แชร์กับกลุ่มใด?",
              "id": "Kelompok mana Credit Moov AI dibagikan?",
              "ms": "Kumpulan mana Credit Moov AI dikongsi?",
              "fr": "À quel groupe Credit Moov est-il AI partagé ?",
              "es": "¿A qué grupo se comparte Credit Moov AI ?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ chatbot Website",
                  "en": "Website chatbot only",
                  "zh": "仅网站聊天机器人",
                  "th": "เฉพาะแชทบอทบนเว็บไซต์เท่านั้น",
                  "id": "Hanya chatbot situs web",
                  "ms": "Chatbot laman web sahaja",
                  "fr": "Chatbot web uniquement",
                  "es": "Solo chatbot web"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Website, trợ lý gia đình và nháp đánh giá",
                  "en": "Website assistant, family assistant, and assessment drafts",
                  "zh": "网站、家庭助理和审阅草稿",
                  "th": "เว็บไซต์ ผู้ช่วยดูแลบ้าน และร่างรีวิว",
                  "id": "Situs web, asisten rumah, dan draf ulasan",
                  "ms": "Laman web, pembantu rumah, dan draf ulasan",
                  "fr": "Sites web, assistants à domicile et brouillons de critique",
                  "es": "Sitios web, asistentes a domicilio y borradores de revisión"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Migration và MoovPass",
                  "en": "Migration and MoovPass",
                  "zh": "迁徙与 MoovPass",
                  "th": "การอพยพและ MoovPass",
                  "id": "Migrasi dan MoovPass",
                  "ms": "Migrasi dan MoovPass",
                  "fr": "Migration et MoovPass",
                  "es": "Migración y MoovPass"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Thông báo và bảng lương",
                  "en": "Notifications and payroll",
                  "zh": "通知与工资",
                  "th": "ประกาศและเงินเดือน",
                  "id": "Pemberitahuan dan penggajian",
                  "ms": "Notis dan gaji",
                  "fr": "Avis et paie",
                  "es": "Avisos y nóminas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Các trải nghiệm AI của tenant dùng chung ví credit; vì vậy cần theo dõi Usage và ledger.",
              "en": "The tenant AI experiences share one credit wallet, so Usage and the ledger must be monitored.",
              "zh": "租户 AI 体验共享一个信用钱包;因此需要使用和账本监控。",
              "th": "ประสบการณ์ AI ผู้เช่าใช้กระเป๋าเงินเครดิตร่วมกัน;ดังนั้นจึงจําเป็นต้องมีการตรวจสอบการใช้งานและบัญชีแยกประเภท",
              "id": "Pengalaman AI tenant berbagi dompet kredit; jadi penggunaan dan pemantauan buku besar diperlukan.",
              "ms": "Pengalaman AI penyewa berkongsi dompet kredit; jadi pemantauan penggunaan dan lejar diperlukan.",
              "fr": "Les expériences locataires AI partagent un portefeuille de crédit ; donc la surveillance de l’utilisation et du registre est requise.",
              "es": "Las experiencias de los inquilinos AI comparten una cartera de crédito; por lo tanto, se requiere el seguimiento del uso y del libro mayor."
            }
          },
          {
            "question": {
              "vi": "Nháp báo cáo do AI tạo được gửi cho phụ huynh khi nào?",
              "en": "When may an AI-generated report draft be sent to a parent?",
              "zh": "AI生成的报告草稿什么时候会发送给家长？",
              "th": "ร่างรายงานที่สร้างโดย AI จะถูกส่งไปยังผู้ปกครองเมื่อใด?",
              "id": "Kapan draf laporan yang dihasilkan AI dikirim ke orang tua?",
              "ms": "Bilakah draf laporan yang dijana AI dihantar kepada ibu bapa?",
              "fr": "Quand les brouillons de rapports générés par AI sont-ils envoyés aux parents ?",
              "es": "¿Cuándo se envían los borradores de informes generados por AI a los padres?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Ngay khi AI tạo xong",
                  "en": "As soon as AI generates it",
                  "zh": "AI一完成创作",
                  "th": "ทันทีที่ AI สร้างเสร็จ",
                  "id": "Begitu AI selesai membuat",
                  "ms": "Sebaik sahaja AI selesai mencipta",
                  "fr": "Dès que AI avez fini de créer",
                  "es": "En cuanto AI termines de crear"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Sau khi người phụ trách đọc, chỉnh và duyệt",
                  "en": "After a responsible person reviews, edits, and approves it",
                  "zh": "负责人阅读、纠正并批准后",
                  "th": "หลังจากผู้รับผิดชอบอ่าน แก้ไข และอนุมัติ",
                  "id": "Setelah orang yang bertanggung jawab membaca, mengoreksi, dan menyetujui",
                  "ms": "Selepas orang yang bertanggungjawab membaca, membetulkan, dan meluluskan",
                  "fr": "Après que la personne responsable ait lu, corrigé et approuvé",
                  "es": "Después de que la persona responsable lea, corrige y aprueba"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Khi còn trên 80% credit",
                  "en": "When more than 80% of credits remain",
                  "zh": "当剩余信用额度超过80%时",
                  "th": "เมื่อมีเครดิตเหลือมากกว่า 80%",
                  "id": "Ketika lebih dari 80% kredit tersisa",
                  "ms": "Apabila lebih daripada 80% kredit tinggal",
                  "fr": "Quand plus de 80 % de crédit reste",
                  "es": "Cuando queda más del 80% de crédito"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Khi tenant có Website",
                  "en": "When the tenant has Website",
                  "zh": "当租户拥有网站时",
                  "th": "เมื่อผู้เช่ามีเว็บไซต์",
                  "id": "Ketika penyewa memiliki Situs Web",
                  "ms": "Apabila penyewa mempunyai Laman Web",
                  "fr": "Lorsque le locataire dispose d’un site web",
                  "es": "Cuando el inquilino tiene una página web"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "AI chỉ tạo nháp; con người vẫn chịu trách nhiệm kiểm tra và phê duyệt trước khi gửi.",
              "en": "AI creates a draft; a person remains responsible for review and approval before sending.",
              "zh": "AI 只会创建草稿;提交前仍需人工审核和批准。",
              "th": "AI แค่สร้างร่างเท่านั้นมนุษย์ยังคงมีหน้าที่ตรวจสอบและอนุมัติก่อนส่ง",
              "id": "AI hanya membuat draf; manusia tetap bertanggung jawab untuk memeriksa dan menyetujui sebelum mengirimkan.",
              "ms": "AI hanya membuat draf; manusia masih bertanggungjawab untuk memeriksa dan meluluskan sebelum menghantar.",
              "fr": "AI ne créent que des brouillons ; les humains sont toujours responsables de vérifier et d’approuver avant de soumettre.",
              "es": "AI solo crear borradores; los humanos siguen siendo responsables de revisar y aprobar antes de enviarlos."
            }
          }
        ]
      }
    }
  ]
};
