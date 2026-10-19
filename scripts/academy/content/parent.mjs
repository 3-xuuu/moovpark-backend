import { buildParentVideoCourse } from "../parent-video-course.mjs";
import { upgradeParentCourse } from "../parent-current-course.mjs";

const source = {
  "role": "PARENT",
  "slug": "moovpark-for-parent",
  "coverImageUrl": "https://storage.googleapis.com/moovpark-media/web/academy-banners/parent-learning-portal.webp",
  "accessMode": "OPEN",
  "level": "BEGINNER",
  "sortOrder": 90,
  "title": {
    "vi": "Cổng học tập dành cho phụ huynh",
    "en": "Parent learning portal",
    "zh": "家长学习门户",
    "th": "พอร์ทัลการเรียนรู้สำหรับผู้ปกครอง",
    "id": "Portal belajar untuk orang tua",
    "ms": "Portal pembelajaran untuk ibu bapa"
  },
  "summary": {
    "vi": "Dùng cổng gia đình để xem lịch, bài tập, điểm danh, ví MoovPass, chat, báo cáo và chứng chỉ của con.",
    "en": "Use the family app to follow schedule, assignments, attendance, MoovPass wallet, chat, reports, and certificates.",
    "zh": "使用家庭应用查看孩子的课表、作业、考勤、MoovPass 钱包、聊天、报告和证书。",
    "th": "ใช้แอปครอบครัวเพื่อติดตามตารางเรียน งานที่ได้รับมอบหมาย การเข้าเรียน กระเป๋า MoovPass แชต รายงาน และ certificates ของบุตร",
    "id": "Gunakan aplikasi keluarga untuk mengikuti jadwal, tugas, kehadiran, wallet MoovPass, chat, laporan, dan sertifikat anak.",
    "ms": "Gunakan aplikasi keluarga untuk mengikuti jadual, tugasan, kehadiran, wallet MoovPass, chat, laporan dan sijil anak."
  },
  "description": {
    "vi": "Khoá này dành cho phụ huynh: đăng nhập tài khoản gia đình, theo dõi việc học mỗi ngày, xem ví và MoovPass, nhận thông báo, trao đổi với trung tâm, đọc báo cáo, chứng chỉ và đánh giá của con.",
    "en": "An open parent course covering family account setup, daily learning, wallet and MoovPass, plus school communication through chat, reports, certificates, and reviews.",
    "zh": "一门面向家长的公开课程，涵盖家庭账号设置、日常学习、钱包与 MoovPass，以及通过聊天、报告、证书和评价与学校沟通。",
    "th": "คอร์สเปิดสำหรับผู้ปกครอง ครอบคลุมการตั้งค่าบัญชีครอบครัว การเรียนรายวัน wallet และ MoovPass รวมถึงการสื่อสารกับโรงเรียนผ่าน chat, reports, certificates และ reviews",
    "id": "Kursus terbuka untuk orang tua tentang pengaturan akun keluarga, belajar harian, wallet dan MoovPass, serta komunikasi sekolah melalui chat, laporan, sertifikat, dan review.",
    "ms": "Kursus terbuka untuk ibu bapa tentang setup akaun keluarga, pembelajaran harian, wallet dan MoovPass, serta komunikasi sekolah melalui chat, laporan, sijil dan review."
  },
  "chapters": [
    {
      "slug": "parent-getting-started",
      "title": {
        "vi": "Bắt đầu với app gia đình",
        "en": "Getting started with the family app",
        "zh": "开始使用家庭应用",
        "th": "เริ่มต้นใช้แอปครอบครัว",
        "id": "Memulai aplikasi keluarga",
        "ms": "Bermula dengan aplikasi keluarga"
      },
      "lessons": [
        {
          "slug": "parent-sign-in-first-check",
          "title": {
            "vi": "Đăng nhập và kiểm tra đúng tài khoản",
            "en": "Sign in and check the account",
            "zh": "登录并检查账号",
            "th": "เข้าสู่ระบบและตรวจบัญชี",
            "id": "Masuk dan periksa akun",
            "ms": "Log masuk dan semak akaun"
          },
          "content": {
            "vi": "## Đăng nhập và kiểm tra đúng tài khoản\nSau khi đăng nhập, phụ huynh cần nhìn nhanh tên của mình, tên trung tâm và các thông tin đầu tiên trên Home. Việc này nghe đơn giản nhưng rất quan trọng nếu gia đình có nhiều số điện thoại, nhiều con hoặc từng dùng tài khoản cũ.\n### Màn hình cần xem\nHome có banner của trường, lịch hôm nay, hoạt động gần đây và các nút truy cập nhanh. Nếu màn hình chưa có dữ liệu, hãy kiểm tra kết nối mạng, thử kéo làm mới hoặc đăng nhập lại trước khi kết luận trường chưa cập nhật.\n### Cách làm từng bước\nMở app, đăng nhập bằng tài khoản trường cấp, đọc tên phụ huynh ở khu hồ sơ và xem lịch hôm nay. Nếu thấy sai tên hoặc không thấy con nào, chụp màn hình và nhắn nhà trường qua kênh hỗ trợ.\n### Điều nên nhớ\nĐừng dùng tài khoản của người khác trong gia đình để kiểm tra thay. Dữ liệu học, tin nhắn và ví có thể khác nhau theo người đăng nhập.",
            "en": "## Sign in and check the account\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 登录并检查账号\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## เข้าสู่ระบบและตรวจบัญชี\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Masuk dan periksa akun\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Log masuk dan semak akaun\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=home",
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
          "slug": "parent-many-children",
          "title": {
            "vi": "Theo dõi nhiều con trong một tài khoản",
            "en": "Follow multiple children",
            "zh": "跟踪多个孩子",
            "th": "ติดตามบุตรหลายคน",
            "id": "Mengikuti beberapa anak",
            "ms": "Mengikuti beberapa anak"
          },
          "content": {
            "vi": "## Theo dõi nhiều con trong một tài khoản\nMột phụ huynh có thể có nhiều con học cùng trường hoặc khác lớp. App không yêu cầu bạn nhớ từng mã học viên; điều cần làm là đọc tên con xuất hiện trên lịch, bài tập, xin nghỉ, báo cáo và chứng chỉ trước khi thao tác.\n### Màn hình cần xem\nSchedule và các màn chi tiết lọc theo danh sách học viên thuộc tài khoản. Một ngày có thể có hai buổi học trùng giờ cho hai con khác nhau, hoặc cùng một lớp nhưng giáo viên giao bài riêng theo buổi.\n### Cách làm từng bước\nKhi xem lịch hoặc bài tập, nhìn tên con trong danh sách học viên của buổi. Nếu gửi bài, xin nghỉ hoặc hỏi giáo viên, ghi rõ con nào để trường xử lý đúng hồ sơ.\n### Điều nên nhớ\nĐừng nghĩ mọi thông tin trên màn hình luôn thuộc về đứa trẻ bạn đang nghĩ tới. Với gia đình có anh chị em cùng học, sai tên con là lỗi dễ gặp nhất.",
            "en": "## Follow multiple children\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 跟踪多个孩子\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## ติดตามบุตรหลายคน\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Mengikuti beberapa anak\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Mengikuti beberapa anak\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=schedule",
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
          "slug": "parent-language-notifications",
          "title": {
            "vi": "Đổi ngôn ngữ và đọc thông báo",
            "en": "Change language and read notifications",
            "zh": "更改语言并阅读通知",
            "th": "เปลี่ยนภาษาและอ่านการแจ้งเตือน",
            "id": "Mengubah bahasa dan membaca notifikasi",
            "ms": "Menukar bahasa dan membaca notifikasi"
          },
          "content": {
            "vi": "## Đổi ngôn ngữ và đọc thông báo\nApp gia đình hỗ trợ nhiều ngôn ngữ để phụ huynh đọc thông báo thuận tiện hơn. Ngôn ngữ chỉ đổi cách hiển thị chữ; lịch học, điểm danh, ví và tin nhắn vẫn là cùng một dữ liệu thật của trường.\n### Màn hình cần xem\nỞ phần đầu app có nút chọn ngôn ngữ và chuông thông báo. Home cũng hiển thị vài hoạt động gần đây để bạn không bỏ lỡ tin mới về lớp, lịch, thanh toán hoặc nội dung trường gửi.\n### Cách làm từng bước\nChọn ngôn ngữ bạn dễ đọc, mở chuông thông báo, xem tin mới nhất rồi bấm vào mục liên quan nếu cần. Nếu thông báo đã đọc nhưng vẫn cần xử lý, hãy mở màn hình gốc như Schedule, Wallet hoặc Chat.\n### Điều nên nhớ\nĐừng chỉ đọc preview rồi bỏ qua. Một thông báo có thể cần bạn xác nhận lịch họp, xem chứng từ hoặc trả lời tin nhắn.",
            "en": "## Change language and read notifications\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 更改语言并阅读通知\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## เปลี่ยนภาษาและอ่านการแจ้งเตือน\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Mengubah bahasa dan membaca notifikasi\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Menukar bahasa dan membaca notifikasi\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=home&panel=notifications",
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
          "slug": "parent-profile-security",
          "title": {
            "vi": "Hồ sơ, mật khẩu và quyền riêng tư",
            "en": "Profile, password, and privacy",
            "zh": "档案、密码与隐私",
            "th": "โปรไฟล์ รหัสผ่าน และความเป็นส่วนตัว",
            "id": "Profil, kata sandi, dan privasi",
            "ms": "Profil, kata laluan dan privasi"
          },
          "content": {
            "vi": "## Hồ sơ, mật khẩu và quyền riêng tư\nTab More là nơi phụ huynh quản lý hồ sơ cá nhân, đổi mật khẩu, xem quyền riêng tư và đăng xuất. Đây là phần bảo vệ thông tin của gia đình, đặc biệt khi điện thoại dùng chung hoặc đổi người chăm sóc chính.\n### Màn hình cần xem\nMàn More hiển thị thẻ hồ sơ, nút Privacy, Change Password, đổi giao diện sáng tối và Logout. Profile Edit cho phép cập nhật thông tin liên hệ để trường tìm đúng phụ huynh khi có việc khẩn cấp.\n### Cách làm từng bước\nMở More, kiểm tên, email hoặc số điện thoại, cập nhật nếu thiếu. Khi đổi mật khẩu, nhập mật khẩu cũ, mật khẩu mới đủ mạnh và xác nhận lại; sau đó đăng xuất khỏi thiết bị không còn dùng.\n### Điều nên nhớ\nĐừng gửi mật khẩu qua chat hoặc nhờ người khác giữ hộ. Nếu quên mật khẩu, dùng luồng quên mật khẩu thay vì chia sẻ tài khoản.",
            "en": "## Profile, password, and privacy\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 档案、密码与隐私\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## โปรไฟล์ รหัสผ่าน และความเป็นส่วนตัว\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Profil, kata sandi, dan privasi\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Profil, kata laluan dan privasi\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=more",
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
              "vi": "Khi mới mở MoovPark Family, phụ huynh nên kiểm gì trước?",
              "en": "When opening MoovPark Family for the first time, what should parents check first?",
              "zh": "首次打开 MoovPark Family 时，家长应先检查什么？",
              "th": "เมื่อเปิด MoovPark Family ครั้งแรก ผู้ปกครองควรตรวจอะไรก่อน?",
              "id": "Saat pertama membuka MoovPark Family, apa yang harus diperiksa orang tua terlebih dahulu?",
              "ms": "Apabila mula membuka MoovPark Family, apa yang patut ibu bapa semak dahulu?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Bảng lương giáo viên",
                  "en": "Teacher payroll table",
                  "zh": "教师工资表",
                  "th": "ตารางเงินเดือนครู",
                  "id": "Tabel payroll guru",
                  "ms": "Jadual payroll guru"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tài khoản, tên con và trung tâm đang hiển thị",
                  "en": "Account, child name, and center currently shown",
                  "zh": "当前显示的账号、孩子姓名和中心",
                  "th": "บัญชี ชื่อบุตร และศูนย์ที่กำลังแสดง",
                  "id": "Akun, nama anak, dan pusat yang sedang ditampilkan",
                  "ms": "Akaun, nama anak dan pusat yang sedang dipaparkan"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Menu quản trị lớp",
                  "en": "Class administration menu",
                  "zh": "班级管理菜单",
                  "th": "เมนูจัดการชั้นเรียน",
                  "id": "Menu administrasi kelas",
                  "ms": "Menu pentadbiran kelas"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Trang tạo khoá học",
                  "en": "Course creation page",
                  "zh": "课程创建页面",
                  "th": "หน้าสร้างคอร์ส",
                  "id": "Halaman membuat kursus",
                  "ms": "Halaman mencipta kursus"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Đúng tài khoản và đúng con là nền trước khi xem lịch hay gửi yêu cầu.",
              "en": "The correct account and child are the foundation before viewing schedule or sending requests.",
              "zh": "正确账号和正确孩子，是查看课表或发送请求前的基础。",
              "th": "บัญชีที่ถูกต้องและบุตรที่ถูกต้องคือพื้นฐานก่อนดูตารางหรือส่งคำขอ",
              "id": "Akun dan anak yang tepat adalah dasar sebelum melihat jadwal atau mengirim permintaan.",
              "ms": "Akaun dan anak yang betul ialah asas sebelum melihat jadual atau menghantar permintaan."
            }
          },
          {
            "question": {
              "vi": "Nếu một tài khoản có nhiều con, thao tác an toàn là gì?",
              "en": "If one account has multiple children, what is the safe action?",
              "zh": "如果一个账号有多个孩子，安全操作是什么？",
              "th": "หากบัญชีหนึ่งมีบุตรหลายคน การทำงานที่ปลอดภัยคืออะไร?",
              "id": "Jika satu akun memiliki beberapa anak, tindakan aman apa?",
              "ms": "Jika satu akaun mempunyai beberapa anak, apakah tindakan selamat?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mặc định mọi dữ liệu là của con lớn nhất",
                  "en": "Assume all data belongs to the eldest child",
                  "zh": "默认所有数据都属于最大的孩子",
                  "th": "ถือว่าข้อมูลทั้งหมดเป็นของบุตรคนโต",
                  "id": "Menganggap semua data milik anak tertua",
                  "ms": "Menganggap semua data milik anak sulung"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đọc tên con trên từng lịch, bài tập hoặc báo cáo",
                  "en": "Read the child name on each schedule, assignment, or report",
                  "zh": "在每个课表、作业或报告上核对孩子姓名",
                  "th": "อ่านชื่อบุตรในแต่ละตาราง งาน หรือรายงาน",
                  "id": "Baca nama anak pada setiap jadwal, tugas, atau laporan",
                  "ms": "Baca nama anak pada setiap jadual, tugasan atau laporan"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tạo thêm tài khoản khác ngay",
                  "en": "Create another account immediately",
                  "zh": "立即创建另一个账号",
                  "th": "สร้างบัญชีเพิ่มทันที",
                  "id": "Membuat akun lain segera",
                  "ms": "Mencipta akaun lain segera"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua tên lớp",
                  "en": "Ignore the class name",
                  "zh": "忽略班级名称",
                  "th": "ข้ามชื่อชั้นเรียน",
                  "id": "Mengabaikan nama kelas",
                  "ms": "Mengabaikan nama kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Nhiều con có thể học khác lịch nên luôn kiểm tên con.",
              "en": "Multiple children can have different schedules, so always check the child name.",
              "zh": "多个孩子可能课表不同，所以始终检查孩子姓名。",
              "th": "บุตรหลายคนอาจมีตารางต่างกัน จึงต้องตรวจชื่อบุตรเสมอ",
              "id": "Beberapa anak bisa memiliki jadwal berbeda, jadi selalu periksa nama anak.",
              "ms": "Beberapa anak boleh mempunyai jadual berbeza, jadi sentiasa semak nama anak."
            }
          },
          {
            "question": {
              "vi": "Đổi ngôn ngữ giúp gì cho phụ huynh?",
              "en": "How does changing language help parents?",
              "zh": "更改语言如何帮助家长？",
              "th": "การเปลี่ยนภาษาช่วยผู้ปกครองอย่างไร?",
              "id": "Bagaimana mengganti bahasa membantu orang tua?",
              "ms": "Bagaimana menukar bahasa membantu ibu bapa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Thay đổi học phí",
                  "en": "Change tuition",
                  "zh": "更改学费",
                  "th": "เปลี่ยนค่าเรียน",
                  "id": "Mengubah biaya belajar",
                  "ms": "Menukar yuran belajar"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đọc hướng dẫn và thông báo bằng ngôn ngữ quen thuộc hơn",
                  "en": "Read instructions and notifications in a more familiar language",
                  "zh": "用更熟悉的语言阅读说明和通知",
                  "th": "อ่านคำแนะนำและการแจ้งเตือนด้วยภาษาที่คุ้นเคยกว่า",
                  "id": "Membaca panduan dan notifikasi dalam bahasa yang lebih dikenal",
                  "ms": "Membaca panduan dan notifikasi dalam bahasa yang lebih biasa"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá lịch cũ",
                  "en": "Delete old schedules",
                  "zh": "删除旧课表",
                  "th": "ลบตารางเก่า",
                  "id": "Menghapus jadwal lama",
                  "ms": "Memadam jadual lama"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Tạo lớp mới",
                  "en": "Create a new class",
                  "zh": "创建新班级",
                  "th": "สร้างชั้นเรียนใหม่",
                  "id": "Membuat kelas baru",
                  "ms": "Mencipta kelas baharu"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Ngôn ngữ chỉ đổi cách hiển thị nội dung, không đổi dữ liệu học.",
              "en": "Language changes only how content is displayed, not learning data.",
              "zh": "语言只改变内容显示方式，不改变学习数据。",
              "th": "ภาษาเปลี่ยนแค่การแสดงผลเนื้อหา ไม่เปลี่ยนข้อมูลการเรียน",
              "id": "Bahasa hanya mengubah tampilan konten, bukan data belajar.",
              "ms": "Bahasa hanya menukar paparan kandungan, bukan data pembelajaran."
            }
          },
          {
            "question": {
              "vi": "Khi chỉnh hồ sơ, phụ huynh nên nhập gì?",
              "en": "When editing profile, what should parents enter?",
              "zh": "编辑档案时，家长应填写什么？",
              "th": "เมื่อแก้โปรไฟล์ ผู้ปกครองควรใส่อะไร?",
              "id": "Saat mengedit profil, apa yang harus dimasukkan orang tua?",
              "ms": "Apabila mengedit profil, apa yang patut ibu bapa masukkan?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tên giáo viên thay thế",
                  "en": "Replacement teacher name",
                  "zh": "代课老师姓名",
                  "th": "ชื่อครูสำรอง",
                  "id": "Nama guru pengganti",
                  "ms": "Nama guru ganti"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Thông tin liên hệ đúng để nhà trường gọi hoặc nhắn khi cần",
                  "en": "Correct contact details so the school can call or message when needed",
                  "zh": "正确联系方式，方便学校需要时电话或消息联系",
                  "th": "ข้อมูลติดต่อที่ถูกต้องเพื่อให้โรงเรียนโทรหรือส่งข้อความเมื่อจำเป็น",
                  "id": "Informasi kontak yang benar agar sekolah dapat menelepon atau mengirim pesan saat perlu",
                  "ms": "Maklumat kontak yang betul supaya sekolah boleh menelefon atau menghantar mesej apabila perlu"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mã lớp tự nghĩ",
                  "en": "A self-made class code",
                  "zh": "自编班级代码",
                  "th": "รหัสชั้นเรียนที่คิดเอง",
                  "id": "Kode kelas buatan sendiri",
                  "ms": "Kod kelas rekaan sendiri"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Số buổi học muốn thêm",
                  "en": "Number of extra lessons wanted",
                  "zh": "想增加的课次数",
                  "th": "จำนวนคาบที่อยากเพิ่ม",
                  "id": "Jumlah sesi tambahan yang diinginkan",
                  "ms": "Bilangan sesi tambahan yang diingini"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Hồ sơ liên hệ giúp trường tìm đúng phụ huynh.",
              "en": "Contact profile helps the school reach the right parent.",
              "zh": "联系档案帮助学校找到正确家长。",
              "th": "โปรไฟล์ติดต่อช่วยให้โรงเรียนหาผู้ปกครองที่ถูกต้อง",
              "id": "Profil kontak membantu sekolah menemukan orang tua yang tepat.",
              "ms": "Profil kontak membantu sekolah mencari ibu bapa yang betul."
            }
          },
          {
            "question": {
              "vi": "Mật khẩu mới nên được xử lý thế nào?",
              "en": "How should a new password be handled?",
              "zh": "新密码应如何处理？",
              "th": "ควรจัดการรหัสผ่านใหม่อย่างไร?",
              "id": "Bagaimana kata sandi baru harus dikelola?",
              "ms": "Bagaimana kata laluan baharu patut diurus?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng ngày sinh của con cho dễ nhớ",
                  "en": "Use the child's birthday for easy memory",
                  "zh": "使用孩子生日方便记忆",
                  "th": "ใช้วันเกิดบุตรเพื่อจำง่าย",
                  "id": "Memakai tanggal lahir anak agar mudah diingat",
                  "ms": "Menggunakan tarikh lahir anak supaya mudah ingat"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đặt đủ mạnh và không gửi qua nhóm chat",
                  "en": "Make it strong and do not send it through group chat",
                  "zh": "设置足够强，不要通过群聊发送",
                  "th": "ตั้งให้แข็งแรงและไม่ส่งผ่านกลุ่มแชต",
                  "id": "Buat cukup kuat dan jangan kirim lewat grup chat",
                  "ms": "Tetapkan cukup kuat dan jangan hantar melalui group chat"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gửi cho lễ tân giữ hộ",
                  "en": "Send it to reception to keep",
                  "zh": "发给前台代管",
                  "th": "ส่งให้ reception เก็บไว้",
                  "id": "Mengirim ke resepsionis untuk disimpan",
                  "ms": "Menghantar kepada reception untuk disimpan"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Dùng chung với học viên",
                  "en": "Share it with the student",
                  "zh": "与学员共用",
                  "th": "ใช้ร่วมกับนักเรียน",
                  "id": "Memakainya bersama siswa",
                  "ms": "Menggunakannya bersama pelajar"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Mật khẩu bảo vệ thông tin học tập và ví.",
              "en": "Password protects learning and wallet information.",
              "zh": "密码保护学习和钱包信息。",
              "th": "รหัสผ่านปกป้องข้อมูลการเรียนและ wallet",
              "id": "Kata sandi melindungi informasi belajar dan wallet.",
              "ms": "Kata laluan melindungi maklumat pembelajaran dan wallet."
            }
          },
          {
            "question": {
              "vi": "Trang quyền riêng tư dùng để làm gì?",
              "en": "What is the privacy page for?",
              "zh": "隐私页面用来做什么？",
              "th": "หน้าความเป็นส่วนตัวใช้ทำอะไร?",
              "id": "Untuk apa halaman privasi digunakan?",
              "ms": "Untuk apa halaman privasi digunakan?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tự xoá học phí",
                  "en": "Delete tuition yourself",
                  "zh": "自行删除学费",
                  "th": "ลบค่าเรียนเอง",
                  "id": "Menghapus biaya belajar sendiri",
                  "ms": "Memadam yuran belajar sendiri"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Hiểu dữ liệu nào được dùng trong app gia đình",
                  "en": "Understand which data is used in the family app",
                  "zh": "了解家庭应用使用哪些数据",
                  "th": "เข้าใจว่าข้อมูลใดถูกใช้ในแอปครอบครัว",
                  "id": "Memahami data apa yang digunakan dalam aplikasi keluarga",
                  "ms": "Memahami data apa yang digunakan dalam aplikasi keluarga"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chấm điểm giáo viên",
                  "en": "Score teachers",
                  "zh": "给老师评分",
                  "th": "ให้คะแนนครู",
                  "id": "Menilai guru",
                  "ms": "Menilai guru"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Sửa lịch lớp",
                  "en": "Edit class schedule",
                  "zh": "修改班级课表",
                  "th": "แก้ตารางชั้นเรียน",
                  "id": "Mengedit jadwal kelas",
                  "ms": "Mengedit jadual kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Quyền riêng tư giúp phụ huynh biết app đang lưu và hiển thị gì.",
              "en": "Privacy helps parents know what the app stores and displays.",
              "zh": "隐私说明帮助家长了解应用存储和显示什么。",
              "th": "ความเป็นส่วนตัวช่วยให้ผู้ปกครองรู้ว่าแอปเก็บและแสดงอะไร",
              "id": "Privasi membantu orang tua mengetahui apa yang disimpan dan ditampilkan aplikasi.",
              "ms": "Privasi membantu ibu bapa mengetahui apa yang disimpan dan dipaparkan aplikasi."
            }
          }
        ]
      }
    },
    {
      "slug": "parent-daily-learning",
      "title": {
        "vi": "Học tập hằng ngày",
        "en": "Daily learning",
        "zh": "日常学习",
        "th": "การเรียนประจำวัน",
        "id": "Belajar harian",
        "ms": "Pembelajaran harian"
      },
      "lessons": [
        {
          "slug": "parent-weekly-schedule",
          "title": {
            "vi": "Xem lịch tuần và buổi học hôm nay",
            "en": "Read weekly schedule",
            "zh": "查看每周课表",
            "th": "อ่านตารางรายสัปดาห์",
            "id": "Membaca jadwal mingguan",
            "ms": "Membaca jadual mingguan"
          },
          "content": {
            "vi": "## Xem lịch tuần và buổi học hôm nay\nSchedule là nơi phụ huynh xem tuần học của con. Màn hình có nút tuần trước, tuần sau, Today và dải ngày trong tuần. Mỗi ngày có các buổi học được sắp theo giờ để bạn biết con học lớp nào, với giáo viên nào.\n### Màn hình cần xem\nMỗi thẻ lịch có tên lớp, giờ bắt đầu, giờ kết thúc, giáo viên và trạng thái theo thời gian. Khi bấm một buổi, app mở thông tin chi tiết để bạn xem nội dung học và các nút liên quan.\n### Cách làm từng bước\nBắt đầu từ tuần hiện tại, chọn đúng ngày, đọc từng thẻ lịch và bấm buổi học cần xem. Nếu đang tìm lịch bù, dùng nút tuần trước hoặc tuần sau rồi quay về Today khi xong.\n### Điều nên nhớ\nĐừng chỉ nhớ lịch cũ rồi đưa con đi học. Lịch bù hoặc đổi ca có thể làm cùng một lớp xuất hiện vào ngày khác.",
            "en": "## Read weekly schedule\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 查看每周课表\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## อ่านตารางรายสัปดาห์\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Membaca jadwal mingguan\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Membaca jadual mingguan\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=schedule&view=week",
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
          "slug": "parent-attendance-history",
          "title": {
            "vi": "Xem điểm danh của con",
            "en": "Check attendance history",
            "zh": "查看考勤历史",
            "th": "ตรวจประวัติการเข้าเรียน",
            "id": "Memeriksa riwayat kehadiran",
            "ms": "Menyemak sejarah kehadiran"
          },
          "content": {
            "vi": "## Xem điểm danh của con\nĐiểm danh giúp phụ huynh biết con có mặt, vắng, trễ hoặc đã xin nghỉ trong từng buổi. Đây là lịch sử để gia đình và trường cùng nhìn lại, không phải nơi tự sửa điểm danh.\n### Màn hình cần xem\nMàn điểm danh có tỷ lệ tham dự và các trạng thái theo màu. Danh sách thường được xem theo từng con để không trộn dữ liệu giữa anh chị em trong cùng tài khoản.\n### Cách làm từng bước\nMở Điểm danh, chọn con nếu app hiển thị lựa chọn, đọc trạng thái từng buổi và so với lịch học. Nếu có buổi sai, ghi ngày, lớp, giờ và gửi cho trường kiểm tra.\n### Điều nên nhớ\nĐừng kết luận thiếu buổi khi bạn đang xem nhầm khoảng thời gian hoặc nhầm con. Hãy kiểm ngày và tên lớp trước khi nhắn trường.",
            "en": "## Check attendance history\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 查看考勤历史\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## ตรวจประวัติการเข้าเรียน\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Memeriksa riwayat kehadiran\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Menyemak sejarah kehadiran\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=attendance",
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
          "slug": "parent-submit-leave",
          "title": {
            "vi": "Gửi xin nghỉ đúng buổi",
            "en": "Submit a leave request",
            "zh": "提交请假申请",
            "th": "ส่งคำขอลา",
            "id": "Mengirim permintaan izin",
            "ms": "Menghantar permintaan cuti"
          },
          "content": {
            "vi": "## Gửi xin nghỉ đúng buổi\nLeave dùng khi con cần nghỉ một buổi cụ thể. Đơn xin nghỉ phải gắn với đúng con và đúng lịch học, vì trường cần biết buổi nào cần xử lý điểm danh hoặc sắp xếp hỗ trợ.\n### Màn hình cần xem\nMàn Leave có danh sách đơn đã gửi và nút New Request. Form chọn con, chọn buổi học sắp tới trong vài tuần gần nhất, chọn lý do, nhập ghi chú và có thể đính kèm file nếu cần.\n### Cách làm từng bước\nBấm New Request, chọn đúng con, chọn đúng buổi, chọn lý do như ốm, việc gia đình hoặc lý do khác. Viết ghi chú ngắn, gửi đơn, rồi theo dõi trạng thái đang chờ, approved hoặc rejected.\n### Điều nên nhớ\nĐừng gửi xin nghỉ chung chung như 'tuần này nghỉ' nếu con chỉ nghỉ một buổi. Đơn càng cụ thể thì trường càng xử lý nhanh.",
            "en": "## Submit a leave request\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 提交请假申请\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## ส่งคำขอลา\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Mengirim permintaan izin\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Menghantar permintaan cuti\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=leave",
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
          "slug": "parent-assignments",
          "title": {
            "vi": "Xem và gửi bài tập",
            "en": "View and submit assignments",
            "zh": "查看并提交作业",
            "th": "ดูและส่งงาน",
            "id": "Melihat dan mengirim tugas",
            "ms": "Melihat dan menghantar tugasan"
          },
          "content": {
            "vi": "## Xem và gửi bài tập\nAssignments là nơi phụ huynh xem bài giáo viên giao và hỗ trợ con nộp bài nếu lớp yêu cầu. Một bài có thể thuộc một buổi học cụ thể, nên cần đọc tên lớp và hạn nộp trước khi gửi.\n### Màn hình cần xem\nMàn bài tập gom các bài theo buổi hoặc theo tuần. App có thể tách bài sắp đến hạn, bài đã nộp và bài còn cần làm. Chi tiết bài cho biết yêu cầu, file đính kèm và phần nộp câu trả lời.\n### Cách làm từng bước\nMở Assignments, chọn đúng bài, đọc yêu cầu, nhập câu trả lời hoặc chọn file, kiểm lại đúng con rồi gửi. Sau khi gửi, chờ app báo thành công trước khi đóng màn hình.\n### Điều nên nhớ\nĐừng tải nhầm file hoặc nộp cùng một ảnh cho nhiều bài nếu giáo viên yêu cầu nội dung khác nhau. Nếu gửi sai, nhắn giáo viên kèm tên bài.",
            "en": "## View and submit assignments\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 查看并提交作业\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## ดูและส่งงาน\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Melihat dan mengirim tugas\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Melihat dan menghantar tugasan\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=assignments",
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
              "vi": "Tab Schedule cho phụ huynh biết điều gì?",
              "en": "What does the Schedule tab show parents?",
              "zh": "Schedule 标签向家长显示什么？",
              "th": "แท็บ Schedule บอกอะไรกับผู้ปกครอง?",
              "id": "Apa yang ditunjukkan tab Schedule kepada orang tua?",
              "ms": "Apa yang ditunjukkan tab Schedule kepada ibu bapa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Lương nhân sự",
                  "en": "Staff salary",
                  "zh": "员工薪资",
                  "th": "เงินเดือนบุคลากร",
                  "id": "Gaji staf",
                  "ms": "Gaji staf"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Ngày, giờ, lớp và giáo viên của các buổi học",
                  "en": "Date, time, class, and teacher for lessons",
                  "zh": "每节课的日期、时间、班级和老师",
                  "th": "วัน เวลา ชั้นเรียน และครูของแต่ละบทเรียน",
                  "id": "Tanggal, waktu, kelas, dan guru setiap sesi",
                  "ms": "Tarikh, masa, kelas dan guru setiap sesi"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Danh sách tuyển dụng",
                  "en": "Recruitment list",
                  "zh": "招聘列表",
                  "th": "รายการรับสมัครงาน",
                  "id": "Daftar rekrutmen",
                  "ms": "Senarai pengambilan"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Cấu hình chi nhánh",
                  "en": "Branch settings",
                  "zh": "分校设置",
                  "th": "การตั้งค่าสาขา",
                  "id": "Pengaturan cabang",
                  "ms": "Tetapan cawangan"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Schedule là nơi xem lịch học của con theo tuần.",
              "en": "Schedule is where parents view the child's weekly classes.",
              "zh": "Schedule 是家长查看孩子每周课程的地方。",
              "th": "Schedule คือที่ดูตารางเรียนรายสัปดาห์ของบุตร",
              "id": "Schedule adalah tempat melihat jadwal belajar anak per minggu.",
              "ms": "Schedule ialah tempat melihat jadual belajar anak mengikut minggu."
            }
          },
          {
            "question": {
              "vi": "Khi một buổi học chưa thấy trên lịch, nên làm gì trước?",
              "en": "When a lesson is not visible on the schedule, what should parents do first?",
              "zh": "当课表中看不到某节课时，家长应先做什么？",
              "th": "เมื่อยังไม่เห็นบทเรียนในตาราง ควรทำอะไรก่อน?",
              "id": "Saat satu sesi belum terlihat di jadwal, apa yang harus dilakukan dulu?",
              "ms": "Apabila satu sesi belum kelihatan pada jadual, apa yang patut dibuat dahulu?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tạo buổi học mới",
                  "en": "Create a new lesson session",
                  "zh": "创建新的上课场次",
                  "th": "สร้างคาบเรียนใหม่",
                  "id": "Membuat sesi belajar baru",
                  "ms": "Mencipta sesi pembelajaran baharu"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Bấm về tuần đúng và mở lại màn hình để kiểm tra",
                  "en": "Go to the correct week and reopen the screen to check",
                  "zh": "切换到正确周并重新打开页面检查",
                  "th": "ไปยังสัปดาห์ที่ถูกต้องและเปิดหน้าจอใหม่เพื่อตรวจ",
                  "id": "Pilih minggu yang benar dan buka ulang layar untuk memeriksa",
                  "ms": "Pilih minggu yang betul dan buka semula skrin untuk menyemak"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự đổi giáo viên",
                  "en": "Change the teacher yourself",
                  "zh": "自行更换老师",
                  "th": "เปลี่ยนครูเอง",
                  "id": "Mengganti guru sendiri",
                  "ms": "Menukar guru sendiri"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi đánh giá một sao ngay",
                  "en": "Send a one-star review immediately",
                  "zh": "立即发送一星评价",
                  "th": "ส่งรีวิวหนึ่งดาวทันที",
                  "id": "Mengirim ulasan satu bintang segera",
                  "ms": "Menghantar review satu bintang segera"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Lịch có thể đang ở tuần khác hoặc dữ liệu vừa cập nhật.",
              "en": "The schedule may be on another week or the data may have just updated.",
              "zh": "课表可能在另一周，或数据刚更新。",
              "th": "ตารางอาจอยู่คนละสัปดาห์หรือข้อมูลเพิ่งอัปเดต",
              "id": "Jadwal mungkin ada di minggu lain atau data baru saja diperbarui.",
              "ms": "Jadual mungkin berada pada minggu lain atau data baru sahaja dikemas kini."
            }
          },
          {
            "question": {
              "vi": "Attendance cho biết gì?",
              "en": "What does Attendance show?",
              "zh": "Attendance 显示什么？",
              "th": "Attendance แสดงอะไร?",
              "id": "Apa yang ditunjukkan Attendance?",
              "ms": "Apa yang ditunjukkan Attendance?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Số tiền thuê bao của trường",
                  "en": "The school's subscription fee",
                  "zh": "学校的软件订阅费用",
                  "th": "ค่า subscription ของโรงเรียน",
                  "id": "Biaya subscription sekolah",
                  "ms": "Yuran subscription sekolah"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Trạng thái có mặt, vắng, trễ hoặc xin nghỉ của con",
                  "en": "The child's present, absent, late, or leave status",
                  "zh": "孩子的出勤、缺席、迟到或请假状态",
                  "th": "สถานะมาเรียน ขาด สาย หรือขอลาของบุตร",
                  "id": "Status hadir, absen, terlambat, atau izin anak",
                  "ms": "Status hadir, tidak hadir, lewat atau cuti anak"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Lịch phỏng vấn HR",
                  "en": "HR interview schedule",
                  "zh": "HR 面试日程",
                  "th": "ตารางสัมภาษณ์ HR",
                  "id": "Jadwal wawancara HR",
                  "ms": "Jadual temu duga HR"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bảng xếp hạng tư vấn",
                  "en": "Sales ranking table",
                  "zh": "咨询顾问排行榜",
                  "th": "ตารางอันดับที่ปรึกษา",
                  "id": "Peringkat konsultan",
                  "ms": "Ranking konsultasi"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Điểm danh là lịch sử tham dự lớp.",
              "en": "Attendance is the history of class participation.",
              "zh": "考勤是孩子上课参与历史。",
              "th": "Attendance คือประวัติการเข้าเรียน",
              "id": "Kehadiran adalah riwayat mengikuti kelas.",
              "ms": "Kehadiran ialah sejarah menyertai kelas."
            }
          },
          {
            "question": {
              "vi": "Xin nghỉ cần chọn gì?",
              "en": "What must be selected for a leave request?",
              "zh": "请假时必须选择什么？",
              "th": "คำขอลาต้องเลือกอะไร?",
              "id": "Apa yang harus dipilih saat meminta izin?",
              "ms": "Apa yang mesti dipilih semasa meminta cuti?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ chọn màu lớp",
                  "en": "Only choose class color",
                  "zh": "只选择班级颜色",
                  "th": "เลือกเฉพาะสีชั้นเรียน",
                  "id": "Hanya memilih warna kelas",
                  "ms": "Hanya memilih warna kelas"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đúng con, đúng buổi học và lý do nghỉ",
                  "en": "Correct child, correct session, and leave reason",
                  "zh": "正确孩子、正确课次和请假原因",
                  "th": "บุตรถูกต้อง คาบเรียนถูกต้อง และเหตุผลการลา",
                  "id": "Anak yang benar, sesi yang benar, dan alasan izin",
                  "ms": "Anak yang betul, sesi yang betul dan sebab cuti"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chọn bảng lương",
                  "en": "Choose payroll table",
                  "zh": "选择工资表",
                  "th": "เลือกตาราง payroll",
                  "id": "Memilih tabel payroll",
                  "ms": "Memilih jadual payroll"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Chọn học phí tháng sau",
                  "en": "Choose next month's tuition",
                  "zh": "选择下月学费",
                  "th": "เลือกค่าเรียนเดือนหน้า",
                  "id": "Memilih biaya belajar bulan depan",
                  "ms": "Memilih yuran bulan depan"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Đơn xin nghỉ gắn với một buổi học cụ thể.",
              "en": "A leave request is linked to a specific lesson session.",
              "zh": "请假申请关联到具体一节课。",
              "th": "คำขอลาผูกกับคาบเรียนเฉพาะ",
              "id": "Permintaan izin terkait satu sesi belajar tertentu.",
              "ms": "Permintaan cuti berkait satu sesi pembelajaran tertentu."
            }
          },
          {
            "question": {
              "vi": "Assignments dùng khi nào?",
              "en": "When are Assignments used?",
              "zh": "Assignments 何时使用？",
              "th": "Assignments ใช้เมื่อใด?",
              "id": "Kapan Assignments digunakan?",
              "ms": "Bilakah Assignments digunakan?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tạo chương trình đào tạo",
                  "en": "Create a training program",
                  "zh": "创建培训项目",
                  "th": "สร้างโปรแกรมฝึกอบรม",
                  "id": "Membuat program pelatihan",
                  "ms": "Mencipta program latihan"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xem bài tập và gửi bài làm nếu giáo viên giao",
                  "en": "View assignments and submit work if the teacher assigns it",
                  "zh": "查看作业，并在老师布置时提交作业",
                  "th": "ดูงานและส่งงานหากครูมอบหมาย",
                  "id": "Melihat tugas dan mengirim jawaban jika guru memberi tugas",
                  "ms": "Melihat tugasan dan menghantar kerja jika guru memberi tugasan"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Quét cổng check-in",
                  "en": "Scan gate check-in",
                  "zh": "扫描入校 check-in",
                  "th": "สแกน check-in ที่ประตู",
                  "id": "Memindai check-in gerbang",
                  "ms": "Mengimbas check-in pintu"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Đổi gói thuê bao",
                  "en": "Change subscription plan",
                  "zh": "更改订阅套餐",
                  "th": "เปลี่ยนแพ็กเกจ subscription",
                  "id": "Mengubah paket subscription",
                  "ms": "Menukar pakej subscription"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Bài tập là phần học tập hằng ngày giữa giáo viên và học viên.",
              "en": "Assignments are part of daily learning between teacher and student.",
              "zh": "作业是老师与学员日常学习互动的一部分。",
              "th": "Assignments เป็นส่วนหนึ่งของการเรียนรายวันระหว่างครูกับนักเรียน",
              "id": "Tugas adalah bagian belajar harian antara guru dan siswa.",
              "ms": "Tugasan ialah bahagian pembelajaran harian antara guru dan pelajar."
            }
          },
          {
            "question": {
              "vi": "Khi gửi bài làm kèm file, phụ huynh nên kiểm gì?",
              "en": "When submitting work with a file, what should parents check?",
              "zh": "提交带文件的作业时，家长应检查什么？",
              "th": "เมื่อส่งงานพร้อมไฟล์ ผู้ปกครองควรตรวจอะไร?",
              "id": "Saat mengirim tugas dengan file, apa yang harus diperiksa orang tua?",
              "ms": "Apabila menghantar tugasan dengan fail, apa yang patut ibu bapa semak?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Số nhân viên trong chi nhánh",
                  "en": "Number of branch staff",
                  "zh": "分校员工数量",
                  "th": "จำนวนพนักงานสาขา",
                  "id": "Jumlah staf cabang",
                  "ms": "Bilangan staf cawangan"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đúng bài, đúng con và file đã tải lên xong",
                  "en": "Correct assignment, correct child, and uploaded file completed",
                  "zh": "正确作业、正确孩子，且文件已上传完成",
                  "th": "งานถูกต้อง บุตรถูกต้อง และไฟล์อัปโหลดเสร็จแล้ว",
                  "id": "Tugas yang benar, anak yang benar, dan file selesai diunggah",
                  "ms": "Tugasan yang betul, anak yang betul dan fail selesai dimuat naik"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Mã tuyển dụng",
                  "en": "Recruitment code",
                  "zh": "招聘代码",
                  "th": "รหัสรับสมัครงาน",
                  "id": "Kode rekrutmen",
                  "ms": "Kod pengambilan"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bảng doanh thu",
                  "en": "Revenue table",
                  "zh": "收入表",
                  "th": "ตารางรายได้",
                  "id": "Tabel revenue",
                  "ms": "Jadual revenue"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Gửi sai bài hoặc sai con làm giáo viên khó chấm đúng.",
              "en": "Submitting the wrong assignment or child makes grading difficult for the teacher.",
              "zh": "提交错作业或错孩子，会让老师难以正确评分。",
              "th": "ส่งผิดงานหรือผิดบุตรทำให้ครูตรวจได้ยาก",
              "id": "Mengirim tugas atau anak yang salah membuat guru sulit menilai dengan benar.",
              "ms": "Menghantar tugasan atau anak yang salah menyukarkan guru menilai dengan betul."
            }
          }
        ]
      }
    },
    {
      "slug": "parent-wallet-moovpass",
      "title": {
        "vi": "MoovPass và ví",
        "en": "MoovPass and wallet",
        "zh": "MoovPass 与钱包",
        "th": "MoovPass และ wallet",
        "id": "MoovPass dan wallet",
        "ms": "MoovPass dan wallet"
      },
      "lessons": [
        {
          "slug": "parent-wallet-overview",
          "title": {
            "vi": "Đọc số dư ví và giao dịch",
            "en": "Read wallet balance and transactions",
            "zh": "查看钱包余额与交易",
            "th": "อ่านยอด wallet และธุรกรรม",
            "id": "Membaca saldo wallet dan transaksi",
            "ms": "Membaca baki wallet dan transaksi"
          },
          "content": {
            "vi": "## Đọc số dư ví và giao dịch\nWallet cho phụ huynh biết số dư ví của gia đình và lịch sử giao dịch gần đây. Đây là nơi kiểm tra tiền đã nạp, khoản đã dùng hoặc các thay đổi liên quan tới dịch vụ của trường.\n### Màn hình cần xem\nMàn Wallet có thẻ số dư, nút ẩn hiện số tiền, các hành động nhanh và danh sách Transactions. Số dư thuộc tài khoản phụ huynh tại trường, không phải bảng thu chi nội bộ của nhà trường.\n### Cách làm từng bước\nMở Wallet, đọc số dư, xem giao dịch mới nhất, kiểm mô tả và thời gian. Nếu vừa chuyển khoản nhưng chưa thấy cập nhật, chờ trường xác nhận hoặc gửi chứng từ qua Chat.\n### Điều nên nhớ\nĐừng tự hiểu mọi giao dịch trừ tiền là lỗi. Một khoản có thể là thanh toán lớp, dịch vụ hoặc điều chỉnh theo chính sách của trường.",
            "en": "## Read wallet balance and transactions\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 查看钱包余额与交易\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## อ่านยอด wallet และธุรกรรม\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Membaca saldo wallet dan transaksi\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Membaca baki wallet dan transaksi\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=wallet",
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
          "slug": "parent-moovpass-card",
          "title": {
            "vi": "Hiểu thẻ MoovPass",
            "en": "Understand MoovPass cards",
            "zh": "了解 MoovPass 卡",
            "th": "เข้าใจบัตร MoovPass",
            "id": "Memahami kartu MoovPass",
            "ms": "Memahami kad MoovPass"
          },
          "content": {
            "vi": "## Hiểu thẻ MoovPass\nThẻ này là mã gắn với lượt học/dịch vụ của con. Khi con đến trường, nhân viên có thể kiểm tra mã để xác nhận quyền vào lớp hoặc sự kiện theo số lượt còn lại.\n### Màn hình cần xem\nTrên Wallet, thẻ MoovPass hiển thị trạng thái, mã rút gọn và thông tin liên quan. Nếu cần xem đầy đủ các thẻ, nút View all cards mở danh sách quản lý thẻ chi tiết hơn.\n### Cách làm từng bước\nKhi trường yêu cầu, mở Wallet hoặc Cards List, đưa đúng mã/thẻ cho nhân viên quét. Sau khi dùng, kiểm lại lượt còn lại hoặc giao dịch nếu app có cập nhật.\n### Điều nên nhớ\nĐừng chụp và gửi mã thẻ công khai trong nhóm đông người. Mã dùng để kiểm tra lượt học nên chỉ chia sẻ khi trường yêu cầu.",
            "en": "## Understand MoovPass cards\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 了解 MoovPass 卡\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## เข้าใจบัตร MoovPass\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Memahami kartu MoovPass\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Memahami kad MoovPass\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=wallet&card=moovpass",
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
          "slug": "parent-cards-list",
          "title": {
            "vi": "Xem danh sách thẻ của gia đình",
            "en": "View all family cards",
            "zh": "查看所有家庭卡",
            "th": "ดูบัตรครอบครัวทั้งหมด",
            "id": "Melihat semua kartu keluarga",
            "ms": "Melihat semua kad keluarga"
          },
          "content": {
            "vi": "## Xem danh sách thẻ của gia đình\nCards List phù hợp khi gia đình có nhiều thẻ hoặc nhiều con. Thay vì chỉ nhìn thẻ đầu tiên trên Wallet, màn này cho bạn xem danh sách thẻ, trạng thái và lượt còn lại rõ hơn.\n### Màn hình cần xem\nMàn Cards List có thống kê tổng số thẻ, số thẻ còn hoạt động và bộ lọc theo con nếu dữ liệu cho phép. Mỗi thẻ hiển thị mã, trạng thái, lượt còn lại và thông tin liên quan tới học viên.\n### Cách làm từng bước\nMở Wallet, bấm View all cards, lọc theo con nếu cần, rồi đọc thẻ đang active. Nếu một thẻ hết lượt, ghi mã cuối thẻ và hỏi trường cách nạp/gia hạn.\n### Điều nên nhớ\nĐừng dùng thẻ hết lượt để đưa con vào lớp rồi xử lý sau. Trường cần xác nhận trước để tránh thiếu lượt hoặc sai thanh toán.",
            "en": "## View all family cards\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 查看所有家庭卡\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## ดูบัตรครอบครัวทั้งหมด\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Melihat semua kartu keluarga\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Melihat semua kad keluarga\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=cards-list",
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
          "slug": "parent-payment-proof",
          "title": {
            "vi": "Khi đã thanh toán nhưng app chưa cập nhật",
            "en": "When payment is not updated yet",
            "zh": "付款尚未更新时",
            "th": "เมื่อการชำระเงินยังไม่อัปเดต",
            "id": "Saat pembayaran belum diperbarui",
            "ms": "Apabila bayaran belum dikemas kini"
          },
          "content": {
            "vi": "## Khi đã thanh toán nhưng app chưa cập nhật\nĐôi khi phụ huynh đã chuyển tiền nhưng ví, thẻ hoặc lượt học chưa cập nhật ngay. Việc đúng lúc này là gửi thông tin rõ ràng để trường đối soát, không tự tạo thêm yêu cầu trùng lặp.\n### Màn hình cần xem\nBạn có thể dùng Chat với nhà trường để gửi mã giao dịch, ảnh chứng từ, số tiền, thời gian chuyển và tên con. Wallet và Transactions là nơi kiểm tra lại sau khi trường xác nhận.\n### Cách làm từng bước\nMở Chat, chọn nhà trường, viết ngắn: tên con, lớp, số tiền, thời gian chuyển, nội dung chuyển khoản. Đính kèm ảnh chứng từ nếu có, rồi chờ phản hồi trước khi gửi lại nhiều lần.\n### Điều nên nhớ\nĐừng gửi mật khẩu ngân hàng hoặc thông tin thẻ cá nhân. Trường chỉ cần chứng từ chuyển khoản đủ đọc và thông tin học viên để đối soát.",
            "en": "## When payment is not updated yet\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 付款尚未更新时\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## เมื่อการชำระเงินยังไม่อัปเดต\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Saat pembayaran belum diperbarui\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Apabila bayaran belum dikemas kini\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=chat&topic=payment",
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
              "vi": "Wallet trong app gia đình hiển thị gì?",
              "en": "What does Wallet show in the family app?",
              "zh": "家庭应用中的 Wallet 显示什么？",
              "th": "Wallet ในแอปครอบครัวแสดงอะไร?",
              "id": "Apa yang ditampilkan Wallet dalam aplikasi keluarga?",
              "ms": "Apa yang dipaparkan Wallet dalam aplikasi keluarga?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "KPI của trung tâm",
                  "en": "Center KPI",
                  "zh": "中心 KPI",
                  "th": "KPI ของศูนย์",
                  "id": "KPI pusat",
                  "ms": "KPI pusat"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Số dư ví, giao dịch và thẻ MoovPass",
                  "en": "Wallet balance, transactions, and MoovPass card",
                  "zh": "钱包余额、交易和 MoovPass 卡",
                  "th": "ยอด wallet ธุรกรรม และบัตร MoovPass",
                  "id": "Saldo wallet, transaksi, dan kartu MoovPass",
                  "ms": "Baki wallet, transaksi dan kad MoovPass"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Danh sách ứng viên",
                  "en": "Candidate list",
                  "zh": "候选人列表",
                  "th": "รายชื่อผู้สมัคร",
                  "id": "Daftar kandidat",
                  "ms": "Senarai calon"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Lương giáo viên",
                  "en": "Teacher salary",
                  "zh": "教师工资",
                  "th": "เงินเดือนครู",
                  "id": "Gaji guru",
                  "ms": "Gaji guru"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Wallet là nơi phụ huynh theo dõi tiền và lượt học.",
              "en": "Wallet is where parents track money and lesson credits.",
              "zh": "Wallet 是家长跟踪金额和课次的地方。",
              "th": "Wallet คือที่ผู้ปกครองติดตามเงินและจำนวนครั้งเรียน",
              "id": "Wallet adalah tempat orang tua memantau uang dan kuota belajar.",
              "ms": "Wallet ialah tempat ibu bapa memantau wang dan kredit belajar."
            }
          },
          {
            "question": {
              "vi": "MoovPass liên quan gì tới cổng trường?",
              "en": "How is MoovPass related to the school gate?",
              "zh": "MoovPass 与校门有什么关系？",
              "th": "MoovPass เกี่ยวข้องกับประตูโรงเรียนอย่างไร?",
              "id": "Apa hubungan MoovPass dengan gerbang sekolah?",
              "ms": "Apa kaitan MoovPass dengan pintu sekolah?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Nó dùng để tuyển dụng giáo viên",
                  "en": "It is used to recruit teachers",
                  "zh": "它用于招聘老师",
                  "th": "ใช้เพื่อรับสมัครครู",
                  "id": "Digunakan untuk merekrut guru",
                  "ms": "Digunakan untuk mengambil guru"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Thẻ hoặc mã được dùng để kiểm tra lượt khi con vào học",
                  "en": "Card or code used to check credits when the child enters class",
                  "zh": "孩子进校上课时用于检查课次的卡或代码",
                  "th": "บัตรหรือรหัสที่ใช้ตรวจจำนวนครั้งเมื่อบุตรเข้าเรียน",
                  "id": "Kartu atau kode untuk memeriksa kuota saat anak masuk belajar",
                  "ms": "Kad atau kod untuk menyemak kredit apabila anak masuk belajar"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Nó là chứng chỉ tốt nghiệp",
                  "en": "It is a graduation certificate",
                  "zh": "它是毕业证书",
                  "th": "เป็น certificate จบหลักสูตร",
                  "id": "Itu sertifikat kelulusan",
                  "ms": "Itu sijil tamat"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Nó thay đổi thời khoá biểu",
                  "en": "It changes the timetable",
                  "zh": "它会更改课表",
                  "th": "เปลี่ยนตารางเรียน",
                  "id": "Mengubah jadwal belajar",
                  "ms": "Menukar jadual belajar"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "MoovPass giúp trường xác nhận lượt học khi check-in.",
              "en": "MoovPass helps the school confirm lesson credits at check-in.",
              "zh": "MoovPass 帮助学校在 check-in 时确认课次。",
              "th": "MoovPass ช่วยโรงเรียนยืนยันจำนวนครั้งเรียนตอน check-in",
              "id": "MoovPass membantu sekolah mengonfirmasi kuota belajar saat check-in.",
              "ms": "MoovPass membantu sekolah mengesahkan kredit belajar semasa check-in."
            }
          },
          {
            "question": {
              "vi": "Khi thấy lượt còn lại ít, phụ huynh nên làm gì?",
              "en": "What should parents do when remaining credits are low?",
              "zh": "看到剩余课次少时，家长应做什么？",
              "th": "เมื่อเห็นจำนวนครั้งเหลือน้อย ผู้ปกครองควรทำอะไร?",
              "id": "Apa yang harus dilakukan orang tua saat sisa kuota sedikit?",
              "ms": "Apa yang patut ibu bapa lakukan apabila baki kredit sedikit?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tự sửa số lượt trên app",
                  "en": "Edit the credit count yourself in the app",
                  "zh": "在应用中自行修改课次数",
                  "th": "แก้จำนวนครั้งเองในแอป",
                  "id": "Mengubah jumlah kuota sendiri di app",
                  "ms": "Mengubah jumlah kredit sendiri dalam app"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Kiểm giao dịch và hỏi trường cách nạp hoặc gia hạn",
                  "en": "Check transactions and ask the school how to top up or renew",
                  "zh": "检查交易，并询问学校如何充值或续期",
                  "th": "ตรวจธุรกรรมและถามโรงเรียนวิธีเติมหรือขยายเวลา",
                  "id": "Periksa transaksi dan tanya sekolah cara top up atau memperpanjang",
                  "ms": "Semak transaksi dan tanya sekolah cara tambah nilai atau memperbaharui"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xoá thẻ cũ",
                  "en": "Delete the old card",
                  "zh": "删除旧卡",
                  "th": "ลบบัตรเก่า",
                  "id": "Menghapus kartu lama",
                  "ms": "Memadam kad lama"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Đổi tên lớp",
                  "en": "Change class name",
                  "zh": "更改班级名称",
                  "th": "เปลี่ยนชื่อชั้นเรียน",
                  "id": "Mengubah nama kelas",
                  "ms": "Menukar nama kelas"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Số lượt phải khớp giao dịch và xác nhận của trường.",
              "en": "Credits must match transactions and school confirmation.",
              "zh": "课次必须与交易和学校确认一致。",
              "th": "จำนวนครั้งต้องตรงกับธุรกรรมและการยืนยันของโรงเรียน",
              "id": "Kuota harus cocok dengan transaksi dan konfirmasi sekolah.",
              "ms": "Kredit mesti sepadan dengan transaksi dan pengesahan sekolah."
            }
          },
          {
            "question": {
              "vi": "Cards List khác màn Wallet ở điểm nào?",
              "en": "How is Cards List different from Wallet?",
              "zh": "Cards List 与 Wallet 有什么不同？",
              "th": "Cards List ต่างจาก Wallet อย่างไร?",
              "id": "Apa beda Cards List dengan Wallet?",
              "ms": "Apa beza Cards List dengan Wallet?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Nó dùng để nhắn tin",
                  "en": "It is used for messaging",
                  "zh": "它用于发消息",
                  "th": "ใช้สำหรับส่งข้อความ",
                  "id": "Digunakan untuk mengirim pesan",
                  "ms": "Digunakan untuk menghantar mesej"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Nó cho xem danh sách thẻ MoovPass đầy đủ hơn",
                  "en": "It shows a fuller list of MoovPass cards",
                  "zh": "它显示更完整的 MoovPass 卡列表",
                  "th": "แสดงรายการบัตร MoovPass ได้ครบกว่า",
                  "id": "Menampilkan daftar kartu MoovPass lebih lengkap",
                  "ms": "Memaparkan senarai kad MoovPass yang lebih lengkap"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Nó là trang xin nghỉ",
                  "en": "It is the leave request page",
                  "zh": "它是请假页面",
                  "th": "เป็นหน้าขอลา",
                  "id": "Itu halaman izin",
                  "ms": "Itu halaman cuti"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Nó tạo báo cáo học tập",
                  "en": "It creates learning reports",
                  "zh": "它创建学习报告",
                  "th": "สร้างรายงานการเรียน",
                  "id": "Membuat laporan belajar",
                  "ms": "Mencipta laporan pembelajaran"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Wallet là tổng quan, Cards List giúp xem từng thẻ.",
              "en": "Wallet is the overview; Cards List shows each card.",
              "zh": "Wallet 是总览，Cards List 可查看每张卡。",
              "th": "Wallet คือภาพรวม ส่วน Cards List ช่วยดูบัตรแต่ละใบ",
              "id": "Wallet adalah ringkasan; Cards List menampilkan tiap kartu.",
              "ms": "Wallet ialah ringkasan; Cards List memaparkan setiap kad."
            }
          },
          {
            "question": {
              "vi": "Nếu phụ huynh đã chuyển tiền nhưng ví chưa đổi, nên gửi gì?",
              "en": "If parents paid but Wallet has not updated, what should they send?",
              "zh": "如果家长已转账但 Wallet 未更新，应发送什么？",
              "th": "หากผู้ปกครองโอนเงินแล้วแต่ Wallet ยังไม่เปลี่ยน ควรส่งอะไร?",
              "id": "Jika orang tua sudah membayar tetapi Wallet belum berubah, apa yang harus dikirim?",
              "ms": "Jika ibu bapa sudah membayar tetapi Wallet belum berubah, apa yang patut dihantar?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mật khẩu tài khoản",
                  "en": "Account password",
                  "zh": "账号密码",
                  "th": "รหัสผ่านบัญชี",
                  "id": "Kata sandi akun",
                  "ms": "Kata laluan akaun"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mã giao dịch hoặc ảnh chứng từ kèm tên con",
                  "en": "Transaction code or proof image with the child's name",
                  "zh": "交易码或凭证图片，并附孩子姓名",
                  "th": "รหัสธุรกรรมหรือภาพหลักฐานพร้อมชื่อบุตร",
                  "id": "Kode transaksi atau foto bukti dengan nama anak",
                  "ms": "Kod transaksi atau gambar bukti bersama nama anak"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "ID của giáo viên khác",
                  "en": "Another teacher's ID",
                  "zh": "其他老师的 ID",
                  "th": "ID ของครูคนอื่น",
                  "id": "ID guru lain",
                  "ms": "ID guru lain"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Một đường link không liên quan",
                  "en": "An unrelated link",
                  "zh": "无关链接",
                  "th": "ลิงก์ที่ไม่เกี่ยวข้อง",
                  "id": "Link yang tidak terkait",
                  "ms": "Pautan yang tidak berkaitan"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chứng từ rõ giúp trường đối soát nhanh.",
              "en": "Clear proof helps the school reconcile quickly.",
              "zh": "清楚凭证帮助学校快速对账。",
              "th": "หลักฐานชัดช่วยให้โรงเรียนกระทบยอดเร็ว",
              "id": "Bukti yang jelas membantu sekolah merekonsiliasi cepat.",
              "ms": "Bukti yang jelas membantu sekolah membuat rekonsiliasi dengan cepat."
            }
          },
          {
            "question": {
              "vi": "Nút quét QR trong khu ví nên được hiểu thế nào?",
              "en": "How should the QR scan button in Wallet be understood?",
              "zh": "Wallet 中的 QR 扫描按钮应如何理解？",
              "th": "ปุ่มสแกน QR ในส่วน Wallet ควรเข้าใจอย่างไร?",
              "id": "Bagaimana tombol scan QR di Wallet sebaiknya dipahami?",
              "ms": "Bagaimana butang imbas QR dalam Wallet patut difahami?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng để tự chấm điểm",
                  "en": "Use it to grade yourself",
                  "zh": "用于自行评分",
                  "th": "ใช้ให้คะแนนเอง",
                  "id": "Digunakan untuk menilai sendiri",
                  "ms": "Digunakan untuk menilai sendiri"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Dùng khi trường yêu cầu mở mã hoặc thẻ để kiểm tra",
                  "en": "Use it when the school asks to open a code or card for checking",
                  "zh": "当学校要求打开代码或卡进行检查时使用",
                  "th": "ใช้เมื่อโรงเรียนขอให้เปิดรหัสหรือบัตรเพื่อตรวจ",
                  "id": "Digunakan saat sekolah meminta membuka kode atau kartu untuk dicek",
                  "ms": "Digunakan apabila sekolah meminta membuka kod atau kad untuk diperiksa"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Dùng để xoá lịch",
                  "en": "Use it to delete schedules",
                  "zh": "用于删除课表",
                  "th": "ใช้ลบตาราง",
                  "id": "Digunakan untuk menghapus jadwal",
                  "ms": "Digunakan untuk memadam jadual"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Dùng để đổi chi nhánh",
                  "en": "Use it to change branch",
                  "zh": "用于更换分校",
                  "th": "ใช้เปลี่ยนสาขา",
                  "id": "Digunakan untuk mengganti cabang",
                  "ms": "Digunakan untuk menukar cawangan"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "QR và thẻ chỉ nên dùng theo hướng dẫn của trường.",
              "en": "QR and cards should be used only according to school instructions.",
              "zh": "QR 和卡应只按学校指引使用。",
              "th": "QR และบัตรควรใช้ตามคำแนะนำของโรงเรียนเท่านั้น",
              "id": "QR dan kartu hanya sebaiknya digunakan sesuai arahan sekolah.",
              "ms": "QR dan kad hanya patut digunakan mengikut arahan sekolah."
            }
          }
        ]
      }
    },
    {
      "slug": "parent-school-connection",
      "title": {
        "vi": "Kết nối với nhà trường",
        "en": "Connect with the school",
        "zh": "连接学校",
        "th": "เชื่อมต่อกับโรงเรียน",
        "id": "Terhubung dengan sekolah",
        "ms": "Berhubung dengan sekolah"
      },
      "lessons": [
        {
          "slug": "parent-chat-school-teacher",
          "title": {
            "vi": "Chat với lớp, giáo viên và nhà trường",
            "en": "Chat with class, teacher, and school",
            "zh": "与班级、老师和学校聊天",
            "th": "แชตกับชั้นเรียน ครู และโรงเรียน",
            "id": "Chat dengan kelas, guru, dan sekolah",
            "ms": "Chat dengan kelas, guru dan sekolah"
          },
          "content": {
            "vi": "## Chat với lớp, giáo viên và nhà trường\nChat là kênh phụ huynh dùng để hỏi giáo viên, trao đổi với nhóm lớp hoặc gửi câu hỏi chung cho nhà trường. Danh sách hội thoại được tạo theo lớp và thông tin liên hệ của tài khoản.\n### Màn hình cần xem\nMàn Chat có ô tìm kiếm, hội thoại một-một, nhóm lớp và hàng nhà trường. Huy hiệu đỏ cho biết tin chưa đọc. Khi mở một thread, app tải lịch sử và cập nhật tin mới theo thời gian thực nếu kết nối ổn.\n### Cách làm từng bước\nChọn đúng cuộc trò chuyện, viết rõ tên con, lớp, ngày và vấn đề. Nếu gửi file, dùng ảnh hoặc tài liệu liên quan, chờ tin gửi xong rồi mới rời màn hình.\n### Điều nên nhớ\nĐừng gửi cùng một vấn đề vào nhiều nơi nếu chưa cần. Một tin rõ ràng ở đúng phòng thường được xử lý nhanh hơn nhiều tin rời rạc.",
            "en": "## Chat with class, teacher, and school\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 与班级、老师和学校聊天\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## แชตกับชั้นเรียน ครู และโรงเรียน\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Chat dengan kelas, guru, dan sekolah\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Chat dengan kelas, guru dan sekolah\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=chat",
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
          "slug": "parent-class-meetings-live",
          "title": {
            "vi": "Lịch họp lớp và buổi học trực tuyến",
            "en": "Class meetings and live sessions",
            "zh": "班会与在线课堂",
            "th": "ประชุมชั้นเรียนและ live sessions",
            "id": "Pertemuan kelas dan sesi live",
            "ms": "Mesyuarat kelas dan sesi live"
          },
          "content": {
            "vi": "## Lịch họp lớp và buổi học trực tuyến\nMột số lớp có lịch họp phụ huynh hoặc buổi học trực tuyến. App có thể hiển thị thẻ họp trong chat, nút phản hồi tham dự và màn Lớp học trực tuyến Entry hoặc Lớp học trực tuyến Join khi trường gửi mã tham gia.\n### Màn hình cần xem\nChat thread có thể chứa card lịch họp lớp để phụ huynh xác nhận tham gia. Lớp học trực tuyến Entry dùng khi bạn cần nhập mã hoặc mở lời mời Lớp học trực tuyến; Lớp học trực tuyến Join là màn vào phòng sau khi mã hợp lệ.\n### Cách làm từng bước\nKhi nhận lịch họp, mở card, đọc thời gian và phản hồi tham gia nếu có nút. Với buổi Lớp học trực tuyến, dùng link hoặc mã trường gửi, kiểm âm thanh/mạng trước giờ bắt đầu.\n### Điều nên nhớ\nĐừng chuyển mã Lớp học trực tuyến cho người không liên quan. Buổi họp và lớp trực tuyến thường gắn với lớp của con.",
            "en": "## Class meetings and live sessions\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 班会与在线课堂\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## ประชุมชั้นเรียนและ live sessions\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Pertemuan kelas dan sesi live\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Mesyuarat kelas dan sesi live\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=live-entry",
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
          "slug": "parent-reports-certificates",
          "title": {
            "vi": "Đọc báo cáo và tải chứng chỉ",
            "en": "Read reports and download certificates",
            "zh": "查看报告并下载证书",
            "th": "อ่าน reports และดาวน์โหลด certificates",
            "id": "Membaca laporan dan mengunduh sertifikat",
            "ms": "Membaca laporan dan memuat turun sijil"
          },
          "content": {
            "vi": "## Đọc báo cáo và tải chứng chỉ\nBáo cáo và Chứng chỉ giúp phụ huynh theo dõi kết quả học tập dài hơn một buổi học. Báo cáo thường có nhận xét hoặc kết quả chi tiết; chứng chỉ là tài liệu trường đã phát hành cho học viên.\n### Màn hình cần xem\nBáo cáo lấy danh sách theo các con trong tài khoản và có thể mở chi tiết hoặc PDF. Chứng chỉ hiển thị chứng chỉ đã cấp, thông tin học viên và nút mở/tải PDF nếu có quyền xem.\n### Cách làm từng bước\nMở Báo cáo để xem báo cáo mới, đọc nhận xét chính, tải PDF nếu cần lưu. Sau đó mở Chứng chỉ khi muốn kiểm chứng chỉ của con hoặc gửi bản PDF cho gia đình.\n### Điều nên nhớ\nĐừng tự sửa file PDF báo cáo hoặc chứng chỉ. Nếu tên, lớp hoặc nội dung sai, nhắn nhà trường để phát hành lại bản đúng.",
            "en": "## Read reports and download certificates\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 查看报告并下载证书\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## อ่าน reports และดาวน์โหลด certificates\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Membaca laporan dan mengunduh sertifikat\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Membaca laporan dan memuat turun sijil\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=reports",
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
          "slug": "parent-reviews-feedback",
          "title": {
            "vi": "Gửi đánh giá sau buổi học",
            "en": "Send reviews after a lesson",
            "zh": "课后发送评价",
            "th": "ส่ง reviews หลังบทเรียน",
            "id": "Mengirim review setelah pelajaran",
            "ms": "Menghantar review selepas pelajaran"
          },
          "content": {
            "vi": "## Gửi đánh giá sau buổi học\nĐánh giá là nơi phụ huynh phản hồi về lớp, giáo viên hoặc trải nghiệm học của con. Đánh giá tốt nhất là đánh giá cụ thể, dựa trên buổi học thật, giúp trường biết điều gì cần giữ và điều gì cần cải thiện.\n### Màn hình cần xem\nMàn Đánh giá có thể mở từ quick access hoặc từ ngữ cảnh buổi học. App kiểm đánh giá hiện tại để phụ huynh gửi mới hoặc chỉnh lại, gồm điểm sao và nhận xét.\n### Cách làm từng bước\nChọn đúng con và đúng mục cần đánh giá, chọn số sao, viết nhận xét ngắn nhưng rõ. Nếu vấn đề cần xử lý ngay, gửi thêm chat cho nhà trường thay vì chỉ để trong review.\n### Điều nên nhớ\nĐừng dùng review để báo việc khẩn cấp như con nghỉ ốm, sai học phí hoặc không vào được lớp. Những việc đó cần Chat hoặc Leave để người phụ trách thấy kịp thời.",
            "en": "## Send reviews after a lesson\n\nThis lesson is for parents using the MoovPark family app. It explains what to look at on the phone screen, how to complete the action, and what to check before asking the school for help.\n\n### Screen focus\n\nOpen the named tab or screen, read the child, class, date, status, and message shown there, then use the visible button instead of guessing another link.\n\n### Step by step\n\nCheck the current child or class context, complete the visible form or action, wait for the result, and reopen the screen once if the data looks stale.\n\n### Remember\n\nUse the app as the shared record between your family and the school. If money, attendance, or class information looks wrong, send a clear message with the child name and class.",
            "zh": "## 课后发送评价\n\n本课面向使用 MoovPark 家庭应用的家长。请按手机屏幕上的信息操作，确认孩子、课程、日期、状态和消息后再继续。\n\n### 页面重点\n\n打开对应标签或页面，阅读孩子、班级、日期、状态和提示文字，并使用页面上可见的按钮。\n\n### 操作步骤\n\n先确认当前孩子或课程，再完成表单或操作，等待结果；如果数据看起来未刷新，重新打开页面检查一次。\n\n### 需要记住\n\n请把应用当作家庭与学校之间的共同记录。若费用、考勤或课程信息不对，请发送孩子姓名和班级，方便学校核对。",
            "th": "## ส่ง reviews หลังบทเรียน\n\nบทเรียนนี้สำหรับผู้ปกครองที่ใช้แอปครอบครัว MoovPark ให้ดูข้อมูลบนหน้าจอโทรศัพท์ เช่น ชื่อเด็ก ชั้นเรียน วันที่ สถานะ และข้อความก่อนดำเนินการ\n\n### จุดที่ต้องดูบนหน้าจอ\n\nเปิดแท็บหรือหน้าที่ระบุ อ่านชื่อเด็ก ชั้นเรียน วันที่ และสถานะ แล้วใช้ปุ่มที่เห็นบนหน้าจอ\n\n### ขั้นตอน\n\nตรวจบริบทของเด็กหรือชั้นเรียน ทำรายการในฟอร์ม รอผลลัพธ์ และเปิดหน้าจอใหม่อีกครั้งหากข้อมูลดูยังไม่อัปเดต\n\n### สิ่งที่ควรจำ\n\nใช้แอปเป็นบันทึกร่วมระหว่างครอบครัวและโรงเรียน หากข้อมูลเงิน เวลาเรียน หรือชั้นเรียนไม่ถูกต้อง ให้ส่งชื่อเด็กและชั้นเรียนให้โรงเรียนตรวจสอบ",
            "id": "## Mengirim review setelah pelajaran\n\nPelajaran ini untuk orang tua yang memakai aplikasi keluarga MoovPark. Periksa nama anak, kelas, tanggal, status, dan pesan di layar sebelum bertindak.\n\n### Fokus layar\n\nBuka tab atau layar yang disebutkan, baca anak, kelas, tanggal, dan status, lalu gunakan tombol yang terlihat di aplikasi.\n\n### Langkah\n\nPastikan konteks anak atau kelas, isi formulir atau lakukan tindakan, tunggu hasilnya, lalu buka ulang layar bila data tampak belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai catatan bersama antara keluarga dan sekolah. Jika uang, kehadiran, atau kelas tampak salah, kirim nama anak dan kelas agar sekolah bisa mengecek.",
            "ms": "## Menghantar review selepas pelajaran\n\nPelajaran ini untuk ibu bapa yang menggunakan aplikasi keluarga MoovPark. Semak nama anak, kelas, tarikh, status dan mesej pada skrin sebelum bertindak.\n\n### Fokus skrin\n\nBuka tab atau skrin yang dinamakan, baca anak, kelas, tarikh dan status, kemudian gunakan butang yang kelihatan dalam aplikasi.\n\n### Langkah\n\nSahkan konteks anak atau kelas, lengkapkan borang atau tindakan, tunggu keputusan dan buka semula skrin jika data kelihatan belum segar.\n\n### Ingat\n\nGunakan aplikasi sebagai rekod bersama antara keluarga dan sekolah. Jika wang, kehadiran atau kelas kelihatan salah, hantar nama anak dan kelas supaya sekolah boleh menyemak."
          },
          "practicePath": "https://family.moovpark.com/?screen=reviews",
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
              "vi": "Chat trong app có những kiểu trao đổi nào?",
              "en": "What kinds of conversation does Chat support in the app?",
              "zh": "应用中的 Chat 支持哪些交流？",
              "th": "Chat ในแอปรองรับการสื่อสารแบบใด?",
              "id": "Jenis percakapan apa yang ada di Chat aplikasi?",
              "ms": "Jenis perbualan apa yang ada dalam Chat app?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ nhắn với kế toán nội bộ",
                  "en": "Only message internal accounting",
                  "zh": "只与内部会计发消息",
                  "th": "ส่งข้อความเฉพาะกับบัญชีภายใน",
                  "id": "Hanya mengirim pesan ke akuntansi internal",
                  "ms": "Hanya menghantar mesej kepada accounting dalaman"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Nhắn với lớp, giáo viên hoặc nhà trường tuỳ danh sách hiện ra",
                  "en": "Message the class, teacher, or school depending on the visible list",
                  "zh": "根据显示列表，与班级、老师或学校发消息",
                  "th": "ส่งข้อความถึงชั้นเรียน ครู หรือโรงเรียนตามรายการที่แสดง",
                  "id": "Mengirim pesan ke kelas, guru, atau sekolah sesuai daftar yang tampil",
                  "ms": "Menghantar mesej kepada kelas, guru atau sekolah mengikut senarai yang kelihatan"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chỉ tạo bài học",
                  "en": "Only create lessons",
                  "zh": "只创建课程",
                  "th": "สร้างบทเรียนเท่านั้น",
                  "id": "Hanya membuat pelajaran",
                  "ms": "Hanya mencipta pelajaran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Chỉ xem payroll",
                  "en": "Only view payroll",
                  "zh": "只查看 payroll",
                  "th": "ดูเฉพาะ payroll",
                  "id": "Hanya melihat payroll",
                  "ms": "Hanya melihat payroll"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Danh sách chat được lọc theo lớp và liên hệ của phụ huynh.",
              "en": "The chat list is filtered by the parent's classes and contacts.",
              "zh": "聊天列表会按家长相关班级和联系人筛选。",
              "th": "รายชื่อ chat ถูกกรองตามชั้นเรียนและผู้ติดต่อของผู้ปกครอง",
              "id": "Daftar chat difilter menurut kelas dan kontak orang tua.",
              "ms": "Senarai chat ditapis mengikut kelas dan kontak ibu bapa."
            }
          },
          {
            "question": {
              "vi": "Khi gửi câu hỏi cho nhà trường, nên viết thế nào?",
              "en": "How should parents write questions to the school?",
              "zh": "向学校提问时应如何写？",
              "th": "เมื่อส่งคำถามถึงโรงเรียน ควรเขียนอย่างไร?",
              "id": "Bagaimana orang tua sebaiknya menulis pertanyaan ke sekolah?",
              "ms": "Bagaimana ibu bapa patut menulis soalan kepada sekolah?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chỉ gửi một chữ hỏi",
                  "en": "Send only one question word",
                  "zh": "只发送一个“问”字",
                  "th": "ส่งแค่คำถามคำเดียว",
                  "id": "Mengirim satu kata tanya saja",
                  "ms": "Menghantar satu perkataan tanya sahaja"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Nêu tên con, lớp, ngày và vấn đề cụ thể",
                  "en": "State the child name, class, date, and specific issue",
                  "zh": "说明孩子姓名、班级、日期和具体问题",
                  "th": "ระบุชื่อบุตร ชั้นเรียน วันที่ และปัญหาเฉพาะ",
                  "id": "Sebutkan nama anak, kelas, tanggal, dan masalah spesifik",
                  "ms": "Nyatakan nama anak, kelas, tarikh dan isu khusus"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gửi nhiều phòng cùng lúc không nội dung",
                  "en": "Message many rooms at once with no content",
                  "zh": "同时向多个房间发送无内容消息",
                  "th": "ส่งหลายห้องพร้อมกันโดยไม่มีเนื้อหา",
                  "id": "Mengirim ke banyak ruang sekaligus tanpa isi",
                  "ms": "Menghantar ke banyak bilik serentak tanpa kandungan"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi mật khẩu",
                  "en": "Send the password",
                  "zh": "发送密码",
                  "th": "ส่งรหัสผ่าน",
                  "id": "Mengirim kata sandi",
                  "ms": "Menghantar kata laluan"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Thông tin rõ giúp người nhận xử lý đúng.",
              "en": "Clear information helps the recipient handle it correctly.",
              "zh": "清楚信息帮助接收人正确处理。",
              "th": "ข้อมูลชัดช่วยให้ผู้รับจัดการได้ถูกต้อง",
              "id": "Informasi jelas membantu penerima menangani dengan benar.",
              "ms": "Maklumat jelas membantu penerima mengendalikan dengan betul."
            }
          },
          {
            "question": {
              "vi": "Lịch họp lớp trong chat dùng để làm gì?",
              "en": "What is the class meeting schedule in Chat for?",
              "zh": "Chat 中的班会日程用于什么？",
              "th": "ตารางประชุมชั้นเรียนใน Chat ใช้ทำอะไร?",
              "id": "Untuk apa jadwal rapat kelas di Chat?",
              "ms": "Untuk apa jadual mesyuarat kelas dalam Chat?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tạo hoá đơn",
                  "en": "Create an invoice",
                  "zh": "创建发票",
                  "th": "สร้าง invoice",
                  "id": "Membuat invoice",
                  "ms": "Mencipta invois"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xem cuộc họp và phản hồi tham gia hoặc không",
                  "en": "View the meeting and respond whether attending or not",
                  "zh": "查看会议并回复是否参加",
                  "th": "ดูการประชุมและตอบว่าจะเข้าร่วมหรือไม่",
                  "id": "Melihat pertemuan dan menjawab hadir atau tidak",
                  "ms": "Melihat mesyuarat dan menjawab hadir atau tidak"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Đổi mã MoovPass",
                  "en": "Change MoovPass code",
                  "zh": "更改 MoovPass 代码",
                  "th": "เปลี่ยนรหัส MoovPass",
                  "id": "Mengubah kode MoovPass",
                  "ms": "Menukar kod MoovPass"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Chấm công giáo viên",
                  "en": "Record teacher attendance",
                  "zh": "记录教师考勤",
                  "th": "บันทึกเวลาครู",
                  "id": "Mencatat absensi guru",
                  "ms": "Merekod kehadiran guru"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "RSVP giúp lớp biết phụ huynh có tham dự không.",
              "en": "RSVP helps the class know whether parents will attend.",
              "zh": "RSVP 帮助班级了解家长是否参加。",
              "th": "RSVP ช่วยให้ชั้นเรียนรู้ว่าผู้ปกครองจะเข้าร่วมหรือไม่",
              "id": "RSVP membantu kelas mengetahui apakah orang tua akan hadir.",
              "ms": "RSVP membantu kelas mengetahui sama ada ibu bapa akan hadir."
            }
          },
          {
            "question": {
              "vi": "Reports giúp phụ huynh theo dõi gì?",
              "en": "What do Reports help parents follow?",
              "zh": "Reports 帮助家长跟踪什么？",
              "th": "Reports ช่วยผู้ปกครองติดตามอะไร?",
              "id": "Apa yang dibantu Reports untuk dipantau orang tua?",
              "ms": "Apa yang Reports bantu ibu bapa pantau?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chi phí thuê bao hệ thống",
                  "en": "System subscription cost",
                  "zh": "系统订阅费用",
                  "th": "ค่า subscription ระบบ",
                  "id": "Biaya subscription sistem",
                  "ms": "Kos subscription sistem"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Kết quả học tập và nhận xét của con",
                  "en": "The child's learning results and comments",
                  "zh": "孩子的学习结果与评语",
                  "th": "ผลการเรียนและความคิดเห็นของบุตร",
                  "id": "Hasil belajar dan komentar anak",
                  "ms": "Keputusan pembelajaran dan komen anak"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Pipeline tuyển sinh",
                  "en": "Admissions pipeline",
                  "zh": "招生 pipeline",
                  "th": "pipeline รับสมัคร",
                  "id": "Pipeline penerimaan",
                  "ms": "Pipeline admissions"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ca trực cổng",
                  "en": "Gate duty shift",
                  "zh": "门口值班班次",
                  "th": "กะเฝ้าประตู",
                  "id": "Shift jaga gerbang",
                  "ms": "Syif pintu masuk"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Báo cáo là nguồn chính để xem tiến độ học.",
              "en": "Reports are the main source for learning progress.",
              "zh": "报告是查看学习进度的主要来源。",
              "th": "Reports คือแหล่งหลักสำหรับดูความก้าวหน้าการเรียน",
              "id": "Laporan adalah sumber utama untuk melihat kemajuan belajar.",
              "ms": "Laporan ialah sumber utama untuk melihat kemajuan pembelajaran."
            }
          },
          {
            "question": {
              "vi": "Certificates dùng khi nào?",
              "en": "When are Certificates used?",
              "zh": "Certificates 何时使用？",
              "th": "Certificates ใช้เมื่อใด?",
              "id": "Kapan Certificates digunakan?",
              "ms": "Bilakah Certificates digunakan?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tự cấp chứng chỉ mới",
                  "en": "Issue a new certificate yourself",
                  "zh": "自行签发新证书",
                  "th": "ออก certificate ใหม่เอง",
                  "id": "Menerbitkan sertifikat baru sendiri",
                  "ms": "Mengeluarkan sijil baharu sendiri"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Xem hoặc tải chứng chỉ đã được trường cấp",
                  "en": "View or download a certificate issued by the school",
                  "zh": "查看或下载学校已签发的证书",
                  "th": "ดูหรือดาวน์โหลด certificate ที่โรงเรียนออกให้",
                  "id": "Melihat atau mengunduh sertifikat yang diterbitkan sekolah",
                  "ms": "Melihat atau memuat turun sijil yang dikeluarkan sekolah"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Sửa điểm danh",
                  "en": "Edit attendance",
                  "zh": "修改考勤",
                  "th": "แก้ไข attendance",
                  "id": "Mengedit kehadiran",
                  "ms": "Mengedit kehadiran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Đăng tuyển giáo viên",
                  "en": "Post teacher recruitment",
                  "zh": "发布教师招聘",
                  "th": "ประกาศรับสมัครครู",
                  "id": "Memasang lowongan guru",
                  "ms": "Menyiarkan pengambilan guru"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chứng chỉ là bản ghi đã phát hành từ trường.",
              "en": "Certificates are records issued by the school.",
              "zh": "证书是学校已签发的记录。",
              "th": "Certificates คือบันทึกที่โรงเรียนออกให้",
              "id": "Sertifikat adalah catatan yang diterbitkan sekolah.",
              "ms": "Sijil ialah rekod yang dikeluarkan sekolah."
            }
          },
          {
            "question": {
              "vi": "Reviews nên gửi sau khi nào?",
              "en": "When should Reviews be sent?",
              "zh": "Reviews 应在什么时候发送？",
              "th": "ควรส่ง Reviews หลังจากเมื่อใด?",
              "id": "Kapan Reviews sebaiknya dikirim?",
              "ms": "Bilakah Reviews patut dihantar?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Ngay khi chưa mở lớp",
                  "en": "Immediately before the class even opens",
                  "zh": "课程尚未开班就立即发送",
                  "th": "ทันทีทั้งที่ยังไม่เปิดชั้นเรียน",
                  "id": "Segera meskipun kelas belum dibuka",
                  "ms": "Segera walaupun kelas belum dibuka"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Sau khi phụ huynh có trải nghiệm đủ rõ về lớp, buổi học hoặc giáo viên",
                  "en": "After parents have enough clear experience with the class, lesson, or teacher",
                  "zh": "在家长对班级、课次或老师有足够清楚体验之后",
                  "th": "หลังผู้ปกครองมีประสบการณ์ชัดเจนพอเกี่ยวกับชั้นเรียน คาบเรียน หรือครู",
                  "id": "Setelah orang tua memiliki pengalaman cukup jelas tentang kelas, sesi, atau guru",
                  "ms": "Selepas ibu bapa mempunyai pengalaman cukup jelas tentang kelas, sesi atau guru"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Để thay học phí",
                  "en": "To change tuition",
                  "zh": "用于更改学费",
                  "th": "เพื่อเปลี่ยนค่าเรียน",
                  "id": "Untuk mengubah biaya belajar",
                  "ms": "Untuk menukar yuran"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Để xin nghỉ",
                  "en": "To request leave",
                  "zh": "用于请假",
                  "th": "เพื่อขอลา",
                  "id": "Untuk meminta izin",
                  "ms": "Untuk meminta cuti"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Đánh giá rõ ràng giúp trường cải thiện dịch vụ.",
              "en": "Clear reviews help the school improve service.",
              "zh": "清楚评价帮助学校改善服务。",
              "th": "review ที่ชัดช่วยโรงเรียนปรับปรุงบริการ",
              "id": "Review yang jelas membantu sekolah meningkatkan layanan.",
              "ms": "Review yang jelas membantu sekolah meningkatkan perkhidmatan."
            }
          }
        ]
      }
    }
  ]
};

export default upgradeParentCourse(buildParentVideoCourse(source));
