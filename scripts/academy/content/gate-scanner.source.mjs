export default {
  "role": "GATE_SCANNER",
  "slug": "moovpark-for-gate-scanner",
  "coverImageUrl": "https://storage.googleapis.com/moovpark-media/web/academy-banners/gate-scanning-checkin.webp",
  "accessMode": "ROLE_LOCKED",
  "level": "BEGINNER",
  "sortOrder": 100,
  "title": {
    "vi": "Quét cổng và xử lý check-in",
    "en": "Gate scanning and check-in handling",
    "zh": "闸机扫码与签到处理",
    "th": "สแกนประตูและจัดการ check-in",
    "id": "Pemindaian gerbang dan check-in",
    "ms": "Imbas pintu dan check-in"
  },
  "summary": {
    "vi": "Quét check-in, tra cứu MoovPass, quét vé sự kiện và xử lý lỗi tại cổng.",
    "en": "Use staff.moovpark.com to scan check-ins, look up MoovPass, scan event tickets, and handle gate issues.",
    "zh": "使用 staff.moovpark.com 扫描 check-in、查询 MoovPass、扫描活动票，并处理门口问题。",
    "th": "ใช้ staff.moovpark.com เพื่อสแกน check-in ค้นหา MoovPass สแกนบัตร event และจัดการปัญหาหน้าประตู",
    "id": "Gunakan staff.moovpark.com untuk scan check-in, lookup MoovPass, scan tiket event, dan menangani masalah gerbang.",
    "ms": "Gunakan staff.moovpark.com untuk scan check-in, lookup MoovPass, scan tiket event dan mengurus isu pintu."
  },
  "description": {
    "vi": "Khoá này dành cho nhân viên quét cổng: chọn đúng chế độ quét, kiểm tra lượt MoovPass, ghi nhận lịch sử ra vào, xử lý mất mạng, sai lớp, sai ca, hết lượt và chuyển trường hợp khó cho đúng bộ phận.",
    "en": "A GATE_SCANNER course covering checkin/lookup/event scanner modes, read-only lookup, history, dashboard, offline cases, wrong class/session, no credits, and handoff.",
    "zh": "GATE_SCANNER 课程涵盖 checkin/lookup/event 三种 scanner mode、只读 lookup、history、dashboard、离线情况、错班/错时段、无次数与交接。",
    "th": "คอร์ส GATE_SCANNER ครอบคลุมโหมด scanner checkin/lookup/event, lookup แบบอ่านอย่างเดียว, history, dashboard, กรณี offline, ผิดคลาส/ผิดรอบ, เครดิตหมด และ handoff",
    "id": "Kursus GATE_SCANNER mencakup mode scanner checkin/lookup/event, lookup read-only, history, dashboard, kasus offline, salah kelas/sesi, kredit habis, dan handoff.",
    "ms": "Kursus GATE_SCANNER merangkumi mode scanner checkin/lookup/event, lookup read-only, history, dashboard, kes offline, salah class/sesi, kredit habis dan handoff."
  },
  "chapters": [
    {
      "slug": "scan-correctly",
      "title": {
        "vi": "Quét đúng cách",
        "en": "Scanning correctly",
        "zh": "正确扫描",
        "th": "สแกนให้ถูกต้อง",
        "id": "Memindai dengan benar",
        "ms": "Mengimbas dengan betul"
      },
      "lessons": [
        {
          "slug": "scanner-three-modes",
          "title": {
            "vi": "Ba chế độ checkin, lookup và event",
            "en": "Three modes: checkin, lookup, event",
            "zh": "三种模式：checkin、lookup、event",
            "th": "สามโหมด: checkin, lookup, event",
            "id": "Tiga mode: checkin, lookup, event",
            "ms": "Tiga mode: checkin, lookup, event"
          },
          "content": {
            "vi": "## Ba chế độ checkin, lookup và event\nMàn Scanner có ba chế độ: `checkin`, `lookup` và `event`. Check-in dùng tại cổng lớp và trừ lượt sử dụng. Lookup chỉ đọc thông tin, không trừ lượt. Event dùng cho vé sự kiện hoặc nhóm.\n### Màn hình cần đọc\nTrên scanner, đọc chế độ hiện tại trước khi đưa camera vào QR. Hint dưới chế độ nói rõ tác động: check-in trừ lượt, lookup chỉ xem, event check-in vé sự kiện.\n### Quy trình thao tác\nNếu phụ huynh chỉ hỏi còn bao nhiêu lượt, chọn lookup. Nếu học viên vào lớp đúng ca, chọn checkin và chọn class nếu app yêu cầu. Nếu khách đến sự kiện, chọn event.\n### Lỗi cần tránh\nĐừng để app ở chế độ cũ sau khi xử lý case trước. Một lần quét sai chế độ có thể trừ lượt hoặc check-in sai loại vé.",
            "en": "## Three modes: checkin, lookup, event\n\nThis lesson is for gate scanner staff using staff.moovpark.com. The job is narrow but critical: scan the right mode, read the result, avoid consuming credits accidentally, and know who receives the case when a scan fails.\n\n### Screen focus\n\nUse Scanner, Lookup, History, Dashboard, and More to choose mode, confirm class or event context, read pass details, and check recent activity.\n\n### Operating workflow\n\nBefore scanning, choose checkin, lookup, or event. After scanning, read the result aloud enough to confirm the student, class, credit, or ticket status. If it fails, do not guess; use lookup and history.\n\n### Mistake to avoid\n\nDo not use check-in mode when you only want to inspect a pass. Lookup is read-only; check-in consumes usage.",
            "zh": "## 三种模式：checkin、lookup、event\n\n本课面向 staff.moovpark.com 的闸机扫码人员。工作范围小但很关键：选对模式、读懂结果、避免误扣次数，并知道扫码失败时交给谁处理。\n\n### 页面重点\n\n使用 Scanner、Lookup、History、Dashboard 和 More 选择模式、确认班级或活动、查看通行信息和近期记录。\n\n### 操作流程\n\n扫码前选择 checkin、lookup 或 event。扫码后确认学生、班级、课次或票券状态。失败时不要猜，用 lookup 和 history 查证。\n\n### 避免的错误\n\n只想查看时不要用 check-in。Lookup 是只读；check-in 会扣次数。",
            "th": "## สามโหมด: checkin, lookup, event\n\nบทเรียนนี้สำหรับพนักงานสแกนหน้าประตูใน staff.moovpark.com งานแคบแต่สำคัญ: เลือก mode ให้ถูก อ่านผลลัพธ์ ไม่ตัดเครดิตผิด และรู้ว่าต้องส่งต่อใครเมื่อ scan ล้มเหลว\n\n### จุดอ่านหน้าจอ\n\nใช้ Scanner, Lookup, History, Dashboard และ More เพื่อเลือก mode ยืนยัน class/event และตรวจประวัติล่าสุด\n\n### ขั้นตอนทำงาน\n\nก่อน scan เลือก checkin, lookup หรือ event หลัง scan อ่านผลให้ชัดเจน หากล้มเหลวให้ใช้ lookup และ history แทนการเดา\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าใช้ check-in mode ถ้าแค่ต้องการดูข้อมูล เพราะ lookup ไม่หักเครดิต แต่ check-in หักการใช้งาน",
            "id": "## Tiga mode: checkin, lookup, event\n\nPelajaran ini untuk petugas gate scanner di staff.moovpark.com. Tugasnya sempit tetapi kritis: pilih mode yang benar, baca hasil, hindari konsumsi kredit tidak sengaja, dan tahu handoff saat scan gagal.\n\n### Fokus layar\n\nGunakan Scanner, Lookup, History, Dashboard, dan More untuk memilih mode, memastikan class atau event, melihat detail pass, dan mengecek aktivitas terbaru.\n\n### Alur kerja\n\nSebelum scan, pilih checkin, lookup, atau event. Setelah scan, baca hasil untuk memastikan student, class, credit, atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesalahan yang dihindari\n\nJangan gunakan check-in saat hanya ingin memeriksa pass. Lookup read-only; check-in mengurangi penggunaan.",
            "ms": "## Tiga mode: checkin, lookup, event\n\nPelajaran ini untuk petugas gate scanner dalam staff.moovpark.com. Kerjanya sempit tetapi kritikal: pilih mode betul, baca keputusan, elak consume kredit tersilap dan tahu handoff apabila scan gagal.\n\n### Fokus skrin\n\nGunakan Scanner, Lookup, History, Dashboard dan More untuk memilih mode, sahkan class atau event, lihat detail pass dan semak aktiviti terkini.\n\n### Aliran kerja\n\nSebelum scan, pilih checkin, lookup atau event. Selepas scan, baca keputusan untuk sahkan student, class, credit atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesilapan yang dielakkan\n\nJangan guna check-in apabila hanya mahu semak pass. Lookup read-only; check-in mengurangkan usage."
          },
          "practicePath": "https://staff.moovpark.com/scanner?mode=checkin",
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
          "slug": "class-checkin-flow",
          "title": {
            "vi": "Check-in đúng lớp và đúng ca",
            "en": "Correct class and session check-in",
            "zh": "按正确班级与时段 check-in",
            "th": "check-in ให้ถูกคลาสและถูก session",
            "id": "Check-in kelas dan sesi yang benar",
            "ms": "Check-in class dan sesi yang betul"
          },
          "content": {
            "vi": "## Check-in đúng lớp và đúng ca\nCheck-in lớp cần đúng học viên, đúng lớp và đúng buổi. App tải danh sách class của Nhân sự rồi gửi màn hình tương ứng với staffId, code và classId. Nếu chọn sai class, kết quả có thể thất bại hoặc tạo lịch sử khó giải thích.\n### Màn hình cần đọc\nTrong chế độ checkin, kiểm class selector, tên lớp, khung giờ và thông tin học viên sau khi quét. Kết quả thành công thường hiển thị thông tin để Nhân sự xác nhận nhanh tại cổng.\n### Quy trình thao tác\nTrước giờ cao điểm, mở sẵn class đúng. Sau mỗi quét, đọc kết quả và bấm quét another khi đã chắc chắn. Nếu học viên nói đi bù hoặc đổi ca, dừng lại để reception/academic kiểm.\n### Lỗi cần tránh\nĐừng quét liên tục khi chưa đọc kết quả. Cổng đông không phải lý do bỏ qua xác nhận lớp.",
            "en": "## Correct class and session check-in\n\nThis lesson is for gate scanner staff using staff.moovpark.com. The job is narrow but critical: scan the right mode, read the result, avoid consuming credits accidentally, and know who receives the case when a scan fails.\n\n### Screen focus\n\nUse Scanner, Lookup, History, Dashboard, and More to choose mode, confirm class or event context, read pass details, and check recent activity.\n\n### Operating workflow\n\nBefore scanning, choose checkin, lookup, or event. After scanning, read the result aloud enough to confirm the student, class, credit, or ticket status. If it fails, do not guess; use lookup and history.\n\n### Mistake to avoid\n\nDo not use check-in mode when you only want to inspect a pass. Lookup is read-only; check-in consumes usage.",
            "zh": "## 按正确班级与时段 check-in\n\n本课面向 staff.moovpark.com 的闸机扫码人员。工作范围小但很关键：选对模式、读懂结果、避免误扣次数，并知道扫码失败时交给谁处理。\n\n### 页面重点\n\n使用 Scanner、Lookup、History、Dashboard 和 More 选择模式、确认班级或活动、查看通行信息和近期记录。\n\n### 操作流程\n\n扫码前选择 checkin、lookup 或 event。扫码后确认学生、班级、课次或票券状态。失败时不要猜，用 lookup 和 history 查证。\n\n### 避免的错误\n\n只想查看时不要用 check-in。Lookup 是只读；check-in 会扣次数。",
            "th": "## check-in ให้ถูกคลาสและถูก session\n\nบทเรียนนี้สำหรับพนักงานสแกนหน้าประตูใน staff.moovpark.com งานแคบแต่สำคัญ: เลือก mode ให้ถูก อ่านผลลัพธ์ ไม่ตัดเครดิตผิด และรู้ว่าต้องส่งต่อใครเมื่อ scan ล้มเหลว\n\n### จุดอ่านหน้าจอ\n\nใช้ Scanner, Lookup, History, Dashboard และ More เพื่อเลือก mode ยืนยัน class/event และตรวจประวัติล่าสุด\n\n### ขั้นตอนทำงาน\n\nก่อน scan เลือก checkin, lookup หรือ event หลัง scan อ่านผลให้ชัดเจน หากล้มเหลวให้ใช้ lookup และ history แทนการเดา\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าใช้ check-in mode ถ้าแค่ต้องการดูข้อมูล เพราะ lookup ไม่หักเครดิต แต่ check-in หักการใช้งาน",
            "id": "## Check-in kelas dan sesi yang benar\n\nPelajaran ini untuk petugas gate scanner di staff.moovpark.com. Tugasnya sempit tetapi kritis: pilih mode yang benar, baca hasil, hindari konsumsi kredit tidak sengaja, dan tahu handoff saat scan gagal.\n\n### Fokus layar\n\nGunakan Scanner, Lookup, History, Dashboard, dan More untuk memilih mode, memastikan class atau event, melihat detail pass, dan mengecek aktivitas terbaru.\n\n### Alur kerja\n\nSebelum scan, pilih checkin, lookup, atau event. Setelah scan, baca hasil untuk memastikan student, class, credit, atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesalahan yang dihindari\n\nJangan gunakan check-in saat hanya ingin memeriksa pass. Lookup read-only; check-in mengurangi penggunaan.",
            "ms": "## Check-in class dan sesi yang betul\n\nPelajaran ini untuk petugas gate scanner dalam staff.moovpark.com. Kerjanya sempit tetapi kritikal: pilih mode betul, baca keputusan, elak consume kredit tersilap dan tahu handoff apabila scan gagal.\n\n### Fokus skrin\n\nGunakan Scanner, Lookup, History, Dashboard dan More untuk memilih mode, sahkan class atau event, lihat detail pass dan semak aktiviti terkini.\n\n### Aliran kerja\n\nSebelum scan, pilih checkin, lookup atau event. Selepas scan, baca keputusan untuk sahkan student, class, credit atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesilapan yang dielakkan\n\nJangan guna check-in apabila hanya mahu semak pass. Lookup read-only; check-in mengurangkan usage."
          },
          "practicePath": "https://staff.moovpark.com/scanner?mode=checkin&class=select",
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
          "slug": "event-ticket-scan",
          "title": {
            "vi": "Quét vé sự kiện",
            "en": "Event ticket scan",
            "zh": "活动票扫描",
            "th": "สแกนบัตร event",
            "id": "Scan tiket event",
            "ms": "Scan tiket event"
          },
          "content": {
            "vi": "## Quét vé sự kiện\nEvent chế độ dùng endpoint khác với check-in lớp. Vé sự kiện có thể đại diện cho nhóm, số người hoặc trạng thái checked-in riêng. Nó không nên bị xử lý như MoovPass lượt học.\n### Màn hình cần đọc\nTrong chế độ event, đọc title sự kiện, checkedInNow nếu có, thông báo thành công/thất bại và tên vé. Nếu vé nhóm, xác nhận số người trước khi cho qua cổng.\n### Quy trình thao tác\nKhi khách đến sự kiện, chọn event trước khi quét. Nếu QR không phải vé sự kiện, chuyển sang lookup để kiểm mã thay vì cố quét lại nhiều lần.\n### Lỗi cần tránh\nĐừng dùng checkin chế độ cho vé sự kiện. Nó không cùng logic với lớp học và dễ tạo phản hồi sai cho khách.",
            "en": "## Event ticket scan\n\nThis lesson is for gate scanner staff using staff.moovpark.com. The job is narrow but critical: scan the right mode, read the result, avoid consuming credits accidentally, and know who receives the case when a scan fails.\n\n### Screen focus\n\nUse Scanner, Lookup, History, Dashboard, and More to choose mode, confirm class or event context, read pass details, and check recent activity.\n\n### Operating workflow\n\nBefore scanning, choose checkin, lookup, or event. After scanning, read the result aloud enough to confirm the student, class, credit, or ticket status. If it fails, do not guess; use lookup and history.\n\n### Mistake to avoid\n\nDo not use check-in mode when you only want to inspect a pass. Lookup is read-only; check-in consumes usage.",
            "zh": "## 活动票扫描\n\n本课面向 staff.moovpark.com 的闸机扫码人员。工作范围小但很关键：选对模式、读懂结果、避免误扣次数，并知道扫码失败时交给谁处理。\n\n### 页面重点\n\n使用 Scanner、Lookup、History、Dashboard 和 More 选择模式、确认班级或活动、查看通行信息和近期记录。\n\n### 操作流程\n\n扫码前选择 checkin、lookup 或 event。扫码后确认学生、班级、课次或票券状态。失败时不要猜，用 lookup 和 history 查证。\n\n### 避免的错误\n\n只想查看时不要用 check-in。Lookup 是只读；check-in 会扣次数。",
            "th": "## สแกนบัตร event\n\nบทเรียนนี้สำหรับพนักงานสแกนหน้าประตูใน staff.moovpark.com งานแคบแต่สำคัญ: เลือก mode ให้ถูก อ่านผลลัพธ์ ไม่ตัดเครดิตผิด และรู้ว่าต้องส่งต่อใครเมื่อ scan ล้มเหลว\n\n### จุดอ่านหน้าจอ\n\nใช้ Scanner, Lookup, History, Dashboard และ More เพื่อเลือก mode ยืนยัน class/event และตรวจประวัติล่าสุด\n\n### ขั้นตอนทำงาน\n\nก่อน scan เลือก checkin, lookup หรือ event หลัง scan อ่านผลให้ชัดเจน หากล้มเหลวให้ใช้ lookup และ history แทนการเดา\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าใช้ check-in mode ถ้าแค่ต้องการดูข้อมูล เพราะ lookup ไม่หักเครดิต แต่ check-in หักการใช้งาน",
            "id": "## Scan tiket event\n\nPelajaran ini untuk petugas gate scanner di staff.moovpark.com. Tugasnya sempit tetapi kritis: pilih mode yang benar, baca hasil, hindari konsumsi kredit tidak sengaja, dan tahu handoff saat scan gagal.\n\n### Fokus layar\n\nGunakan Scanner, Lookup, History, Dashboard, dan More untuk memilih mode, memastikan class atau event, melihat detail pass, dan mengecek aktivitas terbaru.\n\n### Alur kerja\n\nSebelum scan, pilih checkin, lookup, atau event. Setelah scan, baca hasil untuk memastikan student, class, credit, atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesalahan yang dihindari\n\nJangan gunakan check-in saat hanya ingin memeriksa pass. Lookup read-only; check-in mengurangi penggunaan.",
            "ms": "## Scan tiket event\n\nPelajaran ini untuk petugas gate scanner dalam staff.moovpark.com. Kerjanya sempit tetapi kritikal: pilih mode betul, baca keputusan, elak consume kredit tersilap dan tahu handoff apabila scan gagal.\n\n### Fokus skrin\n\nGunakan Scanner, Lookup, History, Dashboard dan More untuk memilih mode, sahkan class atau event, lihat detail pass dan semak aktiviti terkini.\n\n### Aliran kerja\n\nSebelum scan, pilih checkin, lookup atau event. Selepas scan, baca keputusan untuk sahkan student, class, credit atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesilapan yang dielakkan\n\nJangan guna check-in apabila hanya mahu semak pass. Lookup read-only; check-in mengurangkan usage."
          },
          "practicePath": "https://staff.moovpark.com/scanner?mode=event",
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
              "vi": "Mode nào chỉ đọc thông tin và không trừ lượt?",
              "en": "Mode nao chi doc thong tin va khong tru luot?",
              "zh": "闸机课程：Mode nao chi doc thong tin va khong tru luot?",
              "th": "บทเรียนสแกนประตู: Mode nao chi doc thong tin va khong tru luot?",
              "id": "Materi pemindaian gerbang: Mode nao chi doc thong tin va khong tru luot?",
              "ms": "Bahan imbas pintu: Mode nao chi doc thong tin va khong tru luot?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "checkin",
                  "en": "checkin",
                  "zh": "checkin",
                  "th": "checkin",
                  "id": "checkin",
                  "ms": "checkin"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "lookup",
                  "en": "lookup",
                  "zh": "lookup",
                  "th": "lookup",
                  "id": "lookup",
                  "ms": "lookup"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "event",
                  "en": "event",
                  "zh": "event",
                  "th": "event",
                  "id": "event",
                  "ms": "event"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "payroll",
                  "en": "payroll",
                  "zh": "payroll",
                  "th": "payroll",
                  "id": "payroll",
                  "ms": "payroll"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Lookup dùng để kiểm tra pass an toàn.",
              "en": "Lookup dung de kiem tra pass an toan.",
              "zh": "闸机课程：Lookup dung de kiem tra pass an toan.",
              "th": "บทเรียนสแกนประตู: Lookup dung de kiem tra pass an toan.",
              "id": "Materi pemindaian gerbang: Lookup dung de kiem tra pass an toan.",
              "ms": "Bahan imbas pintu: Lookup dung de kiem tra pass an toan."
            }
          },
          {
            "question": {
              "vi": "Mode checkin dùng khi nào?",
              "en": "Mode checkin dung khi nao?",
              "zh": "闸机课程：Mode checkin dung khi nao?",
              "th": "บทเรียนสแกนประตู: Mode checkin dung khi nao?",
              "id": "Materi pemindaian gerbang: Mode checkin dung khi nao?",
              "ms": "Bahan imbas pintu: Mode checkin dung khi nao?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Khi chỉ hỏi còn lượt",
                  "en": "Khi chi hoi con luot",
                  "zh": "闸机课程：Khi chi hoi con luot",
                  "th": "บทเรียนสแกนประตู: Khi chi hoi con luot",
                  "id": "Materi pemindaian gerbang: Khi chi hoi con luot",
                  "ms": "Bahan imbas pintu: Khi chi hoi con luot"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Khi học viên vào lớp đúng ca và cần trừ lượt",
                  "en": "Khi hoc vien vao lop dung ca va can tru luot",
                  "zh": "闸机课程：Khi hoc vien vao lop dung ca va can tru luot",
                  "th": "บทเรียนสแกนประตู: Khi hoc vien vao lop dung ca va can tru luot",
                  "id": "Materi pemindaian gerbang: Khi hoc vien vao lop dung ca va can tru luot",
                  "ms": "Bahan imbas pintu: Khi hoc vien vao lop dung ca va can tru luot"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Khi xem lịch sử",
                  "en": "Khi xem lich su",
                  "zh": "闸机课程：Khi xem lich su",
                  "th": "บทเรียนสแกนประตู: Khi xem lich su",
                  "id": "Materi pemindaian gerbang: Khi xem lich su",
                  "ms": "Bahan imbas pintu: Khi xem lich su"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Khi đăng tin tuyển dụng",
                  "en": "Khi dang tin tuyen dung",
                  "zh": "闸机课程：Khi dang tin tuyen dung",
                  "th": "บทเรียนสแกนประตู: Khi dang tin tuyen dung",
                  "id": "Materi pemindaian gerbang: Khi dang tin tuyen dung",
                  "ms": "Bahan imbas pintu: Khi dang tin tuyen dung"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Check-in là thao tác tiêu thụ lượt.",
              "en": "Check-in la thao tac tieu thu luot.",
              "zh": "闸机课程：Check-in la thao tac tieu thu luot.",
              "th": "บทเรียนสแกนประตู: Check-in la thao tac tieu thu luot.",
              "id": "Materi pemindaian gerbang: Check-in la thao tac tieu thu luot.",
              "ms": "Bahan imbas pintu: Check-in la thao tac tieu thu luot."
            }
          },
          {
            "question": {
              "vi": "Mode event dùng cho gì?",
              "en": "Mode event dung cho gi?",
              "zh": "闸机课程：Mode event dung cho gi?",
              "th": "บทเรียนสแกนประตู: Mode event dung cho gi?",
              "id": "Materi pemindaian gerbang: Mode event dung cho gi?",
              "ms": "Bahan imbas pintu: Mode event dung cho gi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Hóa đơn VAT",
                  "en": "Hóa đơn VAT",
                  "zh": "Hóa đơn VAT",
                  "th": "Hóa đơn VAT",
                  "id": "Hóa đơn VAT",
                  "ms": "Hóa đơn VAT"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Vé sự kiện hoặc nhóm khách sự kiện",
                  "en": "Ve su kien hoac nhom khach su kien",
                  "zh": "闸机课程：Ve su kien hoac nhom khach su kien",
                  "th": "บทเรียนสแกนประตู: Ve su kien hoac nhom khach su kien",
                  "id": "Materi pemindaian gerbang: Ve su kien hoac nhom khach su kien",
                  "ms": "Bahan imbas pintu: Ve su kien hoac nhom khach su kien"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Lead pipeline",
                  "en": "Lead pipeline item",
                  "zh": "闸机课程：Lead pipeline item",
                  "th": "บทเรียนสแกนประตู: Lead pipeline item",
                  "id": "Materi pemindaian gerbang: Lead pipeline item",
                  "ms": "Bahan imbas pintu: Lead pipeline item"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Job interview",
                  "en": "Job interview item",
                  "zh": "闸机课程：Job interview item",
                  "th": "บทเรียนสแกนประตู: Job interview item",
                  "id": "Materi pemindaian gerbang: Job interview item",
                  "ms": "Bahan imbas pintu: Job interview item"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Event mode gọi endpoint check-in sự kiện.",
              "en": "Event mode goi endpoint check-in su kien.",
              "zh": "闸机课程：Event mode goi endpoint check-in su kien.",
              "th": "บทเรียนสแกนประตู: Event mode goi endpoint check-in su kien.",
              "id": "Materi pemindaian gerbang: Event mode goi endpoint check-in su kien.",
              "ms": "Bahan imbas pintu: Event mode goi endpoint check-in su kien."
            }
          },
          {
            "question": {
              "vi": "Trước khi quét cần kiểm gì?",
              "en": "Truoc khi quet can kiem gi?",
              "zh": "闸机课程：Truoc khi quet can kiem gi?",
              "th": "บทเรียนสแกนประตู: Truoc khi quet can kiem gi?",
              "id": "Materi pemindaian gerbang: Truoc khi quet can kiem gi?",
              "ms": "Bahan imbas pintu: Truoc khi quet can kiem gi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Màu theme",
                  "en": "Màu theme",
                  "zh": "Màu theme",
                  "th": "Màu theme",
                  "id": "Màu theme",
                  "ms": "Màu theme"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Mode hiện tại và class/event context",
                  "en": "Mode hien tai va class/event context",
                  "zh": "闸机课程：Mode hien tai va class/event context",
                  "th": "บทเรียนสแกนประตู: Mode hien tai va class/event context",
                  "id": "Materi pemindaian gerbang: Mode hien tai va class/event context",
                  "ms": "Bahan imbas pintu: Mode hien tai va class/event context"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Bảng lương",
                  "en": "Bảng lương",
                  "zh": "Bảng lương",
                  "th": "Bảng lương",
                  "id": "Bảng lương",
                  "ms": "Bảng lương"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Target sales",
                  "en": "Target sales item",
                  "zh": "闸机课程：Target sales item",
                  "th": "บทเรียนสแกนประตู: Target sales item",
                  "id": "Materi pemindaian gerbang: Target sales item",
                  "ms": "Bahan imbas pintu: Target sales item"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Sai mode là lỗi cổng phổ biến.",
              "en": "Sai mode la loi cong pho bien.",
              "zh": "闸机课程：Sai mode la loi cong pho bien.",
              "th": "บทเรียนสแกนประตู: Sai mode la loi cong pho bien.",
              "id": "Materi pemindaian gerbang: Sai mode la loi cong pho bien.",
              "ms": "Bahan imbas pintu: Sai mode la loi cong pho bien."
            }
          }
        ]
      }
    },
    {
      "slug": "scan-failure-handling",
      "title": {
        "vi": "Khi quét không thành công",
        "en": "When scanning fails",
        "zh": "扫描失败时",
        "th": "เมื่อสแกนไม่สำเร็จ",
        "id": "Saat pemindaian gagal",
        "ms": "Apabila imbasan gagal"
      },
      "lessons": [
        {
          "slug": "no-credit-or-wrong-session",
          "title": {
            "vi": "Hết lượt, sai lớp hoặc sai ca",
            "en": "No credits, wrong class, or wrong session",
            "zh": "无次数、错班或错时段",
            "th": "เครดิตหมด ผิดคลาส หรือผิด session",
            "id": "Kredit habis, salah kelas, atau salah sesi",
            "ms": "Kredit habis, salah class atau salah sesi"
          },
          "content": {
            "vi": "## Hết lượt, sai lớp hoặc sai ca\nquét thất bại thường rơi vào ba nhóm: hết lượt, sai lớp/sai ca, hoặc mã không khớp học viên. Gate scanner không cần tự giải thích chính sách; nhiệm vụ là đọc kết quả, giữ dòng cổng trật tự và chuyển đúng người.\n### Màn hình cần đọc\nMở Lookup để tra mã MoovPass mà không trừ lượt. Kiểm tên học viên, gói/lượt còn lại, thông báo lỗi và lịch sử gần đây nếu có.\n### Quy trình thao tác\nNếu hết lượt, chuyển reception/accountant kiểm thanh toán hoặc top-up. Nếu sai lớp/sai ca, chuyển academic/reception kiểm lịch. Nếu mã không nhận, yêu cầu phụ huynh mở mã mới hoặc kiểm lại thẻ.\n### Lỗi cần tránh\nĐừng cho qua chỉ vì học viên nói đã đóng tiền. Nếu hệ thống chưa có lượt hoặc sai ca, phải có người có quyền xử lý.",
            "en": "## No credits, wrong class, or wrong session\n\nThis lesson is for gate scanner staff using staff.moovpark.com. The job is narrow but critical: scan the right mode, read the result, avoid consuming credits accidentally, and know who receives the case when a scan fails.\n\n### Screen focus\n\nUse Scanner, Lookup, History, Dashboard, and More to choose mode, confirm class or event context, read pass details, and check recent activity.\n\n### Operating workflow\n\nBefore scanning, choose checkin, lookup, or event. After scanning, read the result aloud enough to confirm the student, class, credit, or ticket status. If it fails, do not guess; use lookup and history.\n\n### Mistake to avoid\n\nDo not use check-in mode when you only want to inspect a pass. Lookup is read-only; check-in consumes usage.",
            "zh": "## 无次数、错班或错时段\n\n本课面向 staff.moovpark.com 的闸机扫码人员。工作范围小但很关键：选对模式、读懂结果、避免误扣次数，并知道扫码失败时交给谁处理。\n\n### 页面重点\n\n使用 Scanner、Lookup、History、Dashboard 和 More 选择模式、确认班级或活动、查看通行信息和近期记录。\n\n### 操作流程\n\n扫码前选择 checkin、lookup 或 event。扫码后确认学生、班级、课次或票券状态。失败时不要猜，用 lookup 和 history 查证。\n\n### 避免的错误\n\n只想查看时不要用 check-in。Lookup 是只读；check-in 会扣次数。",
            "th": "## เครดิตหมด ผิดคลาส หรือผิด session\n\nบทเรียนนี้สำหรับพนักงานสแกนหน้าประตูใน staff.moovpark.com งานแคบแต่สำคัญ: เลือก mode ให้ถูก อ่านผลลัพธ์ ไม่ตัดเครดิตผิด และรู้ว่าต้องส่งต่อใครเมื่อ scan ล้มเหลว\n\n### จุดอ่านหน้าจอ\n\nใช้ Scanner, Lookup, History, Dashboard และ More เพื่อเลือก mode ยืนยัน class/event และตรวจประวัติล่าสุด\n\n### ขั้นตอนทำงาน\n\nก่อน scan เลือก checkin, lookup หรือ event หลัง scan อ่านผลให้ชัดเจน หากล้มเหลวให้ใช้ lookup และ history แทนการเดา\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าใช้ check-in mode ถ้าแค่ต้องการดูข้อมูล เพราะ lookup ไม่หักเครดิต แต่ check-in หักการใช้งาน",
            "id": "## Kredit habis, salah kelas, atau salah sesi\n\nPelajaran ini untuk petugas gate scanner di staff.moovpark.com. Tugasnya sempit tetapi kritis: pilih mode yang benar, baca hasil, hindari konsumsi kredit tidak sengaja, dan tahu handoff saat scan gagal.\n\n### Fokus layar\n\nGunakan Scanner, Lookup, History, Dashboard, dan More untuk memilih mode, memastikan class atau event, melihat detail pass, dan mengecek aktivitas terbaru.\n\n### Alur kerja\n\nSebelum scan, pilih checkin, lookup, atau event. Setelah scan, baca hasil untuk memastikan student, class, credit, atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesalahan yang dihindari\n\nJangan gunakan check-in saat hanya ingin memeriksa pass. Lookup read-only; check-in mengurangi penggunaan.",
            "ms": "## Kredit habis, salah class atau salah sesi\n\nPelajaran ini untuk petugas gate scanner dalam staff.moovpark.com. Kerjanya sempit tetapi kritikal: pilih mode betul, baca keputusan, elak consume kredit tersilap dan tahu handoff apabila scan gagal.\n\n### Fokus skrin\n\nGunakan Scanner, Lookup, History, Dashboard dan More untuk memilih mode, sahkan class atau event, lihat detail pass dan semak aktiviti terkini.\n\n### Aliran kerja\n\nSebelum scan, pilih checkin, lookup atau event. Selepas scan, baca keputusan untuk sahkan student, class, credit atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesilapan yang dielakkan\n\nJangan guna check-in apabila hanya mahu semak pass. Lookup read-only; check-in mengurangkan usage."
          },
          "practicePath": "https://staff.moovpark.com/lookup",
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
          "slug": "paid-but-not-updated",
          "title": {
            "vi": "Phụ huynh nói đã đóng tiền",
            "en": "Parent says payment was made",
            "zh": "家长说已经付款",
            "th": "ผู้ปกครองบอกว่าชำระเงินแล้ว",
            "id": "Orang tua berkata sudah membayar",
            "ms": "Ibu bapa berkata sudah membayar"
          },
          "content": {
            "vi": "## Phụ huynh nói đã đóng tiền\nTại cổng, câu 'đã đóng tiền rồi' xảy ra thường xuyên. Gate scanner không đối soát tiền, nhưng cần biết cách giữ trải nghiệm: tra cứu, ghi nhận, và chuyển case kèm thông tin đủ để reception/accountant xử lý nhanh.\n### Màn hình cần đọc\nDùng Lookup để đọc pass hiện tại, rồi History để xem lần quét gần nhất. Nếu lượt chưa cập nhật, ghi lại tên học viên, mã pass, thời điểm, lớp, và lời phụ huynh nói.\n### Quy trình thao tác\nChuyển case cho reception/accountant. Nếu trung tâm có chính sách cho vào tạm, chỉ làm theo quy trình đã được owner ban hành, không tự quyết.\n### Lỗi cần tránh\nĐừng tranh luận tiền tại cổng. Cổng cần dữ liệu và người xử lý đúng quyền, không cần phán đoán.",
            "en": "## Parent says payment was made\n\nThis lesson is for gate scanner staff using staff.moovpark.com. The job is narrow but critical: scan the right mode, read the result, avoid consuming credits accidentally, and know who receives the case when a scan fails.\n\n### Screen focus\n\nUse Scanner, Lookup, History, Dashboard, and More to choose mode, confirm class or event context, read pass details, and check recent activity.\n\n### Operating workflow\n\nBefore scanning, choose checkin, lookup, or event. After scanning, read the result aloud enough to confirm the student, class, credit, or ticket status. If it fails, do not guess; use lookup and history.\n\n### Mistake to avoid\n\nDo not use check-in mode when you only want to inspect a pass. Lookup is read-only; check-in consumes usage.",
            "zh": "## 家长说已经付款\n\n本课面向 staff.moovpark.com 的闸机扫码人员。工作范围小但很关键：选对模式、读懂结果、避免误扣次数，并知道扫码失败时交给谁处理。\n\n### 页面重点\n\n使用 Scanner、Lookup、History、Dashboard 和 More 选择模式、确认班级或活动、查看通行信息和近期记录。\n\n### 操作流程\n\n扫码前选择 checkin、lookup 或 event。扫码后确认学生、班级、课次或票券状态。失败时不要猜，用 lookup 和 history 查证。\n\n### 避免的错误\n\n只想查看时不要用 check-in。Lookup 是只读；check-in 会扣次数。",
            "th": "## ผู้ปกครองบอกว่าชำระเงินแล้ว\n\nบทเรียนนี้สำหรับพนักงานสแกนหน้าประตูใน staff.moovpark.com งานแคบแต่สำคัญ: เลือก mode ให้ถูก อ่านผลลัพธ์ ไม่ตัดเครดิตผิด และรู้ว่าต้องส่งต่อใครเมื่อ scan ล้มเหลว\n\n### จุดอ่านหน้าจอ\n\nใช้ Scanner, Lookup, History, Dashboard และ More เพื่อเลือก mode ยืนยัน class/event และตรวจประวัติล่าสุด\n\n### ขั้นตอนทำงาน\n\nก่อน scan เลือก checkin, lookup หรือ event หลัง scan อ่านผลให้ชัดเจน หากล้มเหลวให้ใช้ lookup และ history แทนการเดา\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าใช้ check-in mode ถ้าแค่ต้องการดูข้อมูล เพราะ lookup ไม่หักเครดิต แต่ check-in หักการใช้งาน",
            "id": "## Orang tua berkata sudah membayar\n\nPelajaran ini untuk petugas gate scanner di staff.moovpark.com. Tugasnya sempit tetapi kritis: pilih mode yang benar, baca hasil, hindari konsumsi kredit tidak sengaja, dan tahu handoff saat scan gagal.\n\n### Fokus layar\n\nGunakan Scanner, Lookup, History, Dashboard, dan More untuk memilih mode, memastikan class atau event, melihat detail pass, dan mengecek aktivitas terbaru.\n\n### Alur kerja\n\nSebelum scan, pilih checkin, lookup, atau event. Setelah scan, baca hasil untuk memastikan student, class, credit, atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesalahan yang dihindari\n\nJangan gunakan check-in saat hanya ingin memeriksa pass. Lookup read-only; check-in mengurangi penggunaan.",
            "ms": "## Ibu bapa berkata sudah membayar\n\nPelajaran ini untuk petugas gate scanner dalam staff.moovpark.com. Kerjanya sempit tetapi kritikal: pilih mode betul, baca keputusan, elak consume kredit tersilap dan tahu handoff apabila scan gagal.\n\n### Fokus skrin\n\nGunakan Scanner, Lookup, History, Dashboard dan More untuk memilih mode, sahkan class atau event, lihat detail pass dan semak aktiviti terkini.\n\n### Aliran kerja\n\nSebelum scan, pilih checkin, lookup atau event. Selepas scan, baca keputusan untuk sahkan student, class, credit atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesilapan yang dielakkan\n\nJangan guna check-in apabila hanya mahu semak pass. Lookup read-only; check-in mengurangkan usage."
          },
          "practicePath": "https://staff.moovpark.com/history?case=payment",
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
          "slug": "network-and-history-recovery",
          "title": {
            "vi": "Mất mạng và tra lại lịch sử",
            "en": "Network issues and history recovery",
            "zh": "网络问题与历史记录恢复",
            "th": "ปัญหาเน็ตและการกู้คืนจาก history",
            "id": "Masalah jaringan dan pemulihan history",
            "ms": "Masalah rangkaian dan pemulihan history"
          },
          "content": {
            "vi": "## Mất mạng và tra lại lịch sử\nMất mạng giữa chừng có thể khiến Nhân sự không biết quét đã ghi nhận chưa. App có History để xem log hôm nay hoặc nhiều ngày gần đây, giúp tránh quét lại làm trùng hoặc bỏ sót.\n### Màn hình cần đọc\nTổng quan cho tổng quan trong ngày, History cho chi tiết quét gần đây. Nếu scanner báo lỗi mạng sau khi camera đọc QR, hãy kiểm History trước khi quét lại cùng mã.\n### Quy trình thao tác\nKhi mạng chập chờn, giữ học viên chờ ở làn xử lý, kiểm lại kết nối và lịch sử. Nếu không xác nhận được, ghi case thủ công tối thiểu rồi báo reception để đối chiếu sau.\n### Lỗi cần tránh\nĐừng bấm quét lại nhiều lần trong lúc mạng treo. Một request trễ có thể quay lại thành công và tạo lịch sử mà bạn chưa thấy ngay.",
            "en": "## Network issues and history recovery\n\nThis lesson is for gate scanner staff using staff.moovpark.com. The job is narrow but critical: scan the right mode, read the result, avoid consuming credits accidentally, and know who receives the case when a scan fails.\n\n### Screen focus\n\nUse Scanner, Lookup, History, Dashboard, and More to choose mode, confirm class or event context, read pass details, and check recent activity.\n\n### Operating workflow\n\nBefore scanning, choose checkin, lookup, or event. After scanning, read the result aloud enough to confirm the student, class, credit, or ticket status. If it fails, do not guess; use lookup and history.\n\n### Mistake to avoid\n\nDo not use check-in mode when you only want to inspect a pass. Lookup is read-only; check-in consumes usage.",
            "zh": "## 网络问题与历史记录恢复\n\n本课面向 staff.moovpark.com 的闸机扫码人员。工作范围小但很关键：选对模式、读懂结果、避免误扣次数，并知道扫码失败时交给谁处理。\n\n### 页面重点\n\n使用 Scanner、Lookup、History、Dashboard 和 More 选择模式、确认班级或活动、查看通行信息和近期记录。\n\n### 操作流程\n\n扫码前选择 checkin、lookup 或 event。扫码后确认学生、班级、课次或票券状态。失败时不要猜，用 lookup 和 history 查证。\n\n### 避免的错误\n\n只想查看时不要用 check-in。Lookup 是只读；check-in 会扣次数。",
            "th": "## ปัญหาเน็ตและการกู้คืนจาก history\n\nบทเรียนนี้สำหรับพนักงานสแกนหน้าประตูใน staff.moovpark.com งานแคบแต่สำคัญ: เลือก mode ให้ถูก อ่านผลลัพธ์ ไม่ตัดเครดิตผิด และรู้ว่าต้องส่งต่อใครเมื่อ scan ล้มเหลว\n\n### จุดอ่านหน้าจอ\n\nใช้ Scanner, Lookup, History, Dashboard และ More เพื่อเลือก mode ยืนยัน class/event และตรวจประวัติล่าสุด\n\n### ขั้นตอนทำงาน\n\nก่อน scan เลือก checkin, lookup หรือ event หลัง scan อ่านผลให้ชัดเจน หากล้มเหลวให้ใช้ lookup และ history แทนการเดา\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าใช้ check-in mode ถ้าแค่ต้องการดูข้อมูล เพราะ lookup ไม่หักเครดิต แต่ check-in หักการใช้งาน",
            "id": "## Masalah jaringan dan pemulihan history\n\nPelajaran ini untuk petugas gate scanner di staff.moovpark.com. Tugasnya sempit tetapi kritis: pilih mode yang benar, baca hasil, hindari konsumsi kredit tidak sengaja, dan tahu handoff saat scan gagal.\n\n### Fokus layar\n\nGunakan Scanner, Lookup, History, Dashboard, dan More untuk memilih mode, memastikan class atau event, melihat detail pass, dan mengecek aktivitas terbaru.\n\n### Alur kerja\n\nSebelum scan, pilih checkin, lookup, atau event. Setelah scan, baca hasil untuk memastikan student, class, credit, atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesalahan yang dihindari\n\nJangan gunakan check-in saat hanya ingin memeriksa pass. Lookup read-only; check-in mengurangi penggunaan.",
            "ms": "## Masalah rangkaian dan pemulihan history\n\nPelajaran ini untuk petugas gate scanner dalam staff.moovpark.com. Kerjanya sempit tetapi kritikal: pilih mode betul, baca keputusan, elak consume kredit tersilap dan tahu handoff apabila scan gagal.\n\n### Fokus skrin\n\nGunakan Scanner, Lookup, History, Dashboard dan More untuk memilih mode, sahkan class atau event, lihat detail pass dan semak aktiviti terkini.\n\n### Aliran kerja\n\nSebelum scan, pilih checkin, lookup atau event. Selepas scan, baca keputusan untuk sahkan student, class, credit atau ticket status. Jika gagal, gunakan lookup dan history.\n\n### Kesilapan yang dielakkan\n\nJangan guna check-in apabila hanya mahu semak pass. Lookup read-only; check-in mengurangkan usage."
          },
          "practicePath": "https://staff.moovpark.com/history?days=7",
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
              "vi": "Khi phụ huynh chỉ hỏi còn lượt, nên dùng gì?",
              "en": "Khi phu huynh chi hoi con luot, nen dung gi?",
              "zh": "闸机课程：Khi phu huynh chi hoi con luot, nen dung gi?",
              "th": "บทเรียนสแกนประตู: Khi phu huynh chi hoi con luot, nen dung gi?",
              "id": "Materi pemindaian gerbang: Khi phu huynh chi hoi con luot, nen dung gi?",
              "ms": "Bahan imbas pintu: Khi phu huynh chi hoi con luot, nen dung gi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Checkin",
                  "en": "Checkin",
                  "zh": "Checkin",
                  "th": "Checkin",
                  "id": "Checkin",
                  "ms": "Checkin"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Lookup",
                  "en": "Lookup",
                  "zh": "Lookup",
                  "th": "Lookup",
                  "id": "Lookup",
                  "ms": "Lookup"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Event",
                  "en": "Event",
                  "zh": "Event",
                  "th": "Event",
                  "id": "Event",
                  "ms": "Event"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Payroll",
                  "en": "Payroll",
                  "zh": "Payroll",
                  "th": "Payroll",
                  "id": "Payroll",
                  "ms": "Payroll"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Lookup không trừ lượt.",
              "en": "Lookup khong tru luot.",
              "zh": "闸机课程：Lookup khong tru luot.",
              "th": "บทเรียนสแกนประตู: Lookup khong tru luot.",
              "id": "Materi pemindaian gerbang: Lookup khong tru luot.",
              "ms": "Bahan imbas pintu: Lookup khong tru luot."
            }
          },
          {
            "question": {
              "vi": "Hết lượt tại cổng nên chuyển ai xử lý?",
              "en": "Het luot tai cong nen chuyen ai xu ly?",
              "zh": "闸机课程：Het luot tai cong nen chuyen ai xu ly?",
              "th": "บทเรียนสแกนประตู: Het luot tai cong nen chuyen ai xu ly?",
              "id": "Materi pemindaian gerbang: Het luot tai cong nen chuyen ai xu ly?",
              "ms": "Bahan imbas pintu: Het luot tai cong nen chuyen ai xu ly?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "HR",
                  "en": "HR",
                  "zh": "HR",
                  "th": "HR",
                  "id": "HR",
                  "ms": "HR"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Reception hoặc accountant tùy vấn đề thanh toán/top-up",
                  "en": "Reception hoac accountant tuy van de thanh toan/top-up",
                  "zh": "闸机课程：Reception hoac accountant tuy van de thanh toan/top-up",
                  "th": "บทเรียนสแกนประตู: Reception hoac accountant tuy van de thanh toan/top-up",
                  "id": "Materi pemindaian gerbang: Reception hoac accountant tuy van de thanh toan/top-up",
                  "ms": "Bahan imbas pintu: Reception hoac accountant tuy van de thanh toan/top-up"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ứng viên",
                  "en": "Ứng viên",
                  "zh": "Ứng viên",
                  "th": "Ứng viên",
                  "id": "Ứng viên",
                  "ms": "Ứng viên"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Designer",
                  "en": "Designer",
                  "zh": "Designer",
                  "th": "Designer",
                  "id": "Designer",
                  "ms": "Designer"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Gate scanner không đối soát tiền.",
              "en": "Gate scanner khong doi soat tien.",
              "zh": "闸机课程：Gate scanner khong doi soat tien.",
              "th": "บทเรียนสแกนประตู: Gate scanner khong doi soat tien.",
              "id": "Materi pemindaian gerbang: Gate scanner khong doi soat tien.",
              "ms": "Bahan imbas pintu: Gate scanner khong doi soat tien."
            }
          },
          {
            "question": {
              "vi": "Sai lớp hoặc sai ca nên chuyển ai?",
              "en": "Sai lop hoac sai ca nen chuyen ai?",
              "zh": "闸机课程：Sai lop hoac sai ca nen chuyen ai?",
              "th": "บทเรียนสแกนประตู: Sai lop hoac sai ca nen chuyen ai?",
              "id": "Materi pemindaian gerbang: Sai lop hoac sai ca nen chuyen ai?",
              "ms": "Bahan imbas pintu: Sai lop hoac sai ca nen chuyen ai?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Meta Lead Ads",
                  "en": "Meta Lead Ads item",
                  "zh": "闸机课程：Meta Lead Ads item",
                  "th": "บทเรียนสแกนประตู: Meta Lead Ads item",
                  "id": "Materi pemindaian gerbang: Meta Lead Ads item",
                  "ms": "Bahan imbas pintu: Meta Lead Ads item"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Academic hoặc reception kiểm lịch",
                  "en": "Academic hoac reception kiem lich",
                  "zh": "闸机课程：Academic hoac reception kiem lich",
                  "th": "บทเรียนสแกนประตู: Academic hoac reception kiem lich",
                  "id": "Materi pemindaian gerbang: Academic hoac reception kiem lich",
                  "ms": "Bahan imbas pintu: Academic hoac reception kiem lich"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Payroll owner",
                  "en": "Payroll owner item",
                  "zh": "闸机课程：Payroll owner item",
                  "th": "บทเรียนสแกนประตู: Payroll owner item",
                  "id": "Materi pemindaian gerbang: Payroll owner item",
                  "ms": "Bahan imbas pintu: Payroll owner item"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Tenant Map",
                  "en": "Tenant Map",
                  "zh": "Tenant Map",
                  "th": "Tenant Map",
                  "id": "Tenant Map",
                  "ms": "Tenant Map"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Lịch học thuộc học vụ/vận hành.",
              "en": "Lich hoc thuoc hoc vu/van hanh.",
              "zh": "闸机课程：Lich hoc thuoc hoc vu/van hanh.",
              "th": "บทเรียนสแกนประตู: Lich hoc thuoc hoc vu/van hanh.",
              "id": "Materi pemindaian gerbang: Lich hoc thuoc hoc vu/van hanh.",
              "ms": "Bahan imbas pintu: Lich hoc thuoc hoc vu/van hanh."
            }
          },
          {
            "question": {
              "vi": "Mạng lỗi sau khi đọc QR nên làm gì trước khi quét lại?",
              "en": "Mang loi sau khi doc QR nen lam gi truoc khi quet lai?",
              "zh": "闸机课程：Mang loi sau khi doc QR nen lam gi truoc khi quet lai?",
              "th": "บทเรียนสแกนประตู: Mang loi sau khi doc QR nen lam gi truoc khi quet lai?",
              "id": "Materi pemindaian gerbang: Mang loi sau khi doc QR nen lam gi truoc khi quet lai?",
              "ms": "Bahan imbas pintu: Mang loi sau khi doc QR nen lam gi truoc khi quet lai?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Quet lai lien tuc",
                  "zh": "闸机课程：Quet lai lien tuc",
                  "th": "บทเรียนสแกนประตู: Quet lai lien tuc",
                  "id": "Materi pemindaian gerbang: Quet lai lien tuc",
                  "ms": "Bahan imbas pintu: Quet lai lien tuc"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Kiểm History để xem scan đã ghi nhận chưa",
                  "en": "Kiem History de xem scan da ghi nhan chua",
                  "zh": "闸机课程：Kiem History de xem scan da ghi nhan chua",
                  "th": "บทเรียนสแกนประตู: Kiem History de xem scan da ghi nhan chua",
                  "id": "Materi pemindaian gerbang: Kiem History de xem scan da ghi nhan chua",
                  "ms": "Bahan imbas pintu: Kiem History de xem scan da ghi nhan chua"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Xóa app",
                  "en": "Xóa app",
                  "zh": "Xóa app",
                  "th": "Xóa app",
                  "id": "Xóa app",
                  "ms": "Xóa app"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Đổi role",
                  "en": "Đổi role",
                  "zh": "Đổi role",
                  "th": "Đổi role",
                  "id": "Đổi role",
                  "ms": "Đổi role"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "History giúp tránh trùng hoặc bỏ sót.",
              "en": "History giup tranh trung hoac bo sot.",
              "zh": "闸机课程：History giup tranh trung hoac bo sot.",
              "th": "บทเรียนสแกนประตู: History giup tranh trung hoac bo sot.",
              "id": "Materi pemindaian gerbang: History giup tranh trung hoac bo sot.",
              "ms": "Bahan imbas pintu: History giup tranh trung hoac bo sot."
            }
          },
          {
            "question": {
              "vi": "Gate scanner có nên tự cho qua vì phụ huynh nói đã đóng tiền không?",
              "en": "Gate scanner co nen tu cho qua vi phu huynh noi da dong tien khong?",
              "zh": "闸机课程：Gate scanner co nen tu cho qua vi phu huynh noi da dong tien khong?",
              "th": "บทเรียนสแกนประตู: Gate scanner co nen tu cho qua vi phu huynh noi da dong tien khong?",
              "id": "Materi pemindaian gerbang: Gate scanner co nen tu cho qua vi phu huynh noi da dong tien khong?",
              "ms": "Bahan imbas pintu: Gate scanner co nen tu cho qua vi phu huynh noi da dong tien khong?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Có, luôn cho qua",
                  "en": "Co, luon cho qua",
                  "zh": "闸机课程：Co, luon cho qua",
                  "th": "บทเรียนสแกนประตู: Co, luon cho qua",
                  "id": "Materi pemindaian gerbang: Co, luon cho qua",
                  "ms": "Bahan imbas pintu: Co, luon cho qua"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Không, phải theo dữ liệu hoặc chính sách đã ban hành",
                  "en": "Khong, phai theo du lieu hoac chinh sach da ban hanh",
                  "zh": "闸机课程：Khong, phai theo du lieu hoac chinh sach da ban hanh",
                  "th": "บทเรียนสแกนประตู: Khong, phai theo du lieu hoac chinh sach da ban hanh",
                  "id": "Materi pemindaian gerbang: Khong, phai theo du lieu hoac chinh sach da ban hanh",
                  "ms": "Bahan imbas pintu: Khong, phai theo du lieu hoac chinh sach da ban hanh"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Có, rồi xóa history",
                  "en": "Co, roi xoa history",
                  "zh": "闸机课程：Co, roi xoa history",
                  "th": "บทเรียนสแกนประตู: Co, roi xoa history",
                  "id": "Materi pemindaian gerbang: Co, roi xoa history",
                  "ms": "Bahan imbas pintu: Co, roi xoa history"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Chỉ khi đang ở event mode",
                  "en": "Chi khi dang o event mode",
                  "zh": "闸机课程：Chi khi dang o event mode",
                  "th": "บทเรียนสแกนประตู: Chi khi dang o event mode",
                  "id": "Materi pemindaian gerbang: Chi khi dang o event mode",
                  "ms": "Bahan imbas pintu: Chi khi dang o event mode"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Cổng không phải nơi đối soát tiền.",
              "en": "Cong khong phai noi doi soat tien.",
              "zh": "闸机课程：Cong khong phai noi doi soat tien.",
              "th": "บทเรียนสแกนประตู: Cong khong phai noi doi soat tien.",
              "id": "Materi pemindaian gerbang: Cong khong phai noi doi soat tien.",
              "ms": "Bahan imbas pintu: Cong khong phai noi doi soat tien."
            }
          }
        ]
      }
    }
  ]
};
