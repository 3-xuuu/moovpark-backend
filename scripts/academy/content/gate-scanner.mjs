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
    "zh": "门禁扫码培训：Quét cổng và xử lý check-in",
    "th": "บทเรียนสแกนประตู: Quét cổng và xử lý check-in",
    "id": "Pelatihan pemindai gerbang: Quét cổng và xử lý check-in",
    "ms": "Latihan pengimbas pintu: Quét cổng và xử lý check-in"
  },
  "summary": {
    "vi": "Dùng Dashboard, Scan và History để quét đúng, tránh consume trùng và bàn giao lỗi an toàn.",
    "en": "Use Dashboard, Scan, and History for correct scanning, duplicate prevention, and safe handoff.",
    "zh": "门禁扫码培训：Dùng Dashboard, Scan và History để quét đúng, tránh consume trùng và bàn giao lỗi an toàn.",
    "th": "บทเรียนสแกนประตู: Dùng Dashboard, Scan và History để quét đúng, tránh consume trùng và bàn giao lỗi an toàn.",
    "id": "Pelatihan pemindai gerbang: Dùng Dashboard, Scan và History để quét đúng, tránh consume trùng và bàn giao lỗi an toàn.",
    "ms": "Latihan pengimbas pintu: Dùng Dashboard, Scan và History để quét đúng, tránh consume trùng và bàn giao lỗi an toàn."
  },
  "description": {
    "vi": "Khóa hiện hành cho GATE_SCANNER trên Staff Web/PWA: ba mode, result modal, History 7 ngày, lỗi mạng và ranh giới read-only.",
    "en": "Current GATE_SCANNER course for Staff Web/PWA: three modes, result modal, seven-day History, network recovery, and read-only boundaries.",
    "zh": "门禁扫码培训：Khóa hiện hành cho GATE_SCANNER trên Staff Web/PWA: ba mode, result modal, History 7 ngày, lỗi mạng và ranh giới read-only.",
    "th": "บทเรียนสแกนประตู: Khóa hiện hành cho GATE_SCANNER trên Staff Web/PWA: ba mode, result modal, History 7 ngày, lỗi mạng và ranh giới read-only.",
    "id": "Pelatihan pemindai gerbang: Khóa hiện hành cho GATE_SCANNER trên Staff Web/PWA: ba mode, result modal, History 7 ngày, lỗi mạng và ranh giới read-only.",
    "ms": "Latihan pengimbas pintu: Khóa hiện hành cho GATE_SCANNER trên Staff Web/PWA: ba mode, result modal, History 7 ngày, lỗi mạng và ranh giới read-only."
  },
  "chapters": [
    {
      "slug": "gate-scanner-correct-scan-flows",
      "title": {
        "vi": "Dashboard, ba chế độ và quét đúng",
        "en": "Dashboard, three modes, and correct scanning",
        "zh": "门禁扫码培训：Dashboard, ba chế độ và quét đúng",
        "th": "บทเรียนสแกนประตู: Dashboard, ba chế độ và quét đúng",
        "id": "Pelatihan pemindai gerbang: Dashboard, ba chế độ và quét đúng",
        "ms": "Latihan pengimbas pintu: Dashboard, ba chế độ và quét đúng"
      },
      "lessons": [
        {
          "slug": "gate-scanner-correct-scan-flows",
          "title": {
            "vi": "Dashboard, ba chế độ và quét đúng",
            "en": "Dashboard, three modes, and correct scanning",
            "zh": "门禁扫码培训：Dashboard, ba chế độ và quét đúng",
            "th": "บทเรียนสแกนประตู: Dashboard, ba chế độ và quét đúng",
            "id": "Pelatihan pemindai gerbang: Dashboard, ba chế độ và quét đúng",
            "ms": "Latihan pengimbas pintu: Dashboard, ba chế độ và quét đúng"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Dashboard, ba chế độ và quét đúng\n\n### Dashboard, ba chế độ và quét đúng\n\n#### Mục tiêu\n\nStaff Web dành cho GATE_SCANNER có Dashboard, nút Scan trung tâm và History. Lookup không còn là tab riêng mà là một mode trong Scan; cài đặt, ngôn ngữ và đăng xuất nằm trong Drawer trên header. Dashboard giúp chuẩn bị ca nhưng KPI tổng có thể gồm lượt của nhân viên khác trong cùng partner.\n\n#### Màn hình và dữ liệu\n\nScanner mặc định ở `checkin` và có ba mode: `checkin` consume lượt học, `lookup` chỉ đọc không consume, `event` check-in vé sự kiện/nhóm. Class selector trong check-in là tùy chọn, có thể để Tất cả lớp; khi biết lớp/ca thì nên chọn đúng lớp. Sau khi đọc QR, camera tạm dừng và result modal hiển thị kết quả.\n\n#### Quy trình thao tác\n\n- Đăng nhập đúng tài khoản ca trực và kiểm camera, mạng, pin.\n- Đọc số quét hôm nay và lượt gần đây trên Dashboard.\n- Bấm Scan, kiểm lại mode trước khi đưa QR vào camera.\n- Với check-in, chọn lớp khi biết chính xác rồi quét một lần.\n- Đọc học viên, trạng thái, thời gian và số lượt trước khi bấm Quét mã khác.\n- Dùng lookup khi chỉ cần xem; dùng event cho vé sự kiện và kiểm `checkedInNow` của vé nhóm.\n\n### Lỗi cần tránh\n\n- Không coi mọi KPI Dashboard là thành tích cá nhân.",
            "en": "## Dashboard, three modes, and correct scanning\n\n### Dashboard, three modes, and correct scanning\n\n#### Goal\n\nStaff Web provides Dashboard, a central Scan action, History, and a header Drawer. Lookup is a Scan mode, not a navigation tab. Dashboard is for shift awareness; partner aggregates may include other staff.\n\n#### Screen and data\n\nScanner defaults to checkin. Checkin consumes a learning pass, lookup is read-only, and event handles event/group tickets. Class selection is optional. QR decoding pauses the camera and opens a result modal.\n\n#### Operating workflow\n\n- Sign in with the shift account and check camera, network, and battery.\n- Read today's scans and recent activity.\n- Open Scan and verify mode.\n- Select the known Class and scan once.\n- Read identity, status, time, and credit before Scan another.\n- Use lookup for inspection and event for tickets, including checkedInNow.\n\n#### Mistakes to avoid\n\nDo not treat partner KPIs as personal, use checkin for inspection, claim Class is mandatory, guess QR type across modes, or continue before reading the result.",
            "zh": "## 门禁扫码培训：Dashboard, ba chế độ và quét đúng\n\n### 门禁扫码培训：Dashboard, ba chế độ và quét đúng\n\n#### 目标\n\nStaff Web dành cho GATE_SCANNER có Dashboard, nút Scan trung tâm và History. Lookup không còn là tab riêng mà là một mode trong Scan; cài đặt, ngôn ngữ và đăng xuất nằm trong Drawer trên header. Dashboard giúp chuẩn bị ca nhưng KPI tổng có thể gồm lượt của nhân viên khác trong cùng partner.\n\n#### 页面与数据\n\nScanner mặc định ở `checkin` và có ba mode: `checkin` consume lượt học, `lookup` chỉ đọc không consume, `event` check-in vé sự kiện/nhóm. Class selector trong check-in là tùy chọn, có thể để Tất cả lớp; khi biết lớp/ca thì nên chọn đúng lớp. Sau khi đọc QR, camera tạm dừng và result modal hiển thị kết quả.\n\n#### 操作流程\n\n- Đăng nhập đúng tài khoản ca trực và kiểm camera, mạng, pin.\n- Đọc số quét hôm nay và lượt gần đây trên Dashboard.\n- Bấm Scan, kiểm lại mode trước khi đưa QR vào camera.\n- Với check-in, chọn lớp khi biết chính xác rồi quét một lần.\n- Đọc học viên, trạng thái, thời gian và số lượt trước khi bấm Quét mã khác.\n- Dùng lookup khi chỉ cần xem; dùng event cho vé sự kiện và kiểm `checkedInNow` của vé nhóm.\n\n#### 应避免的错误\n\nKhông coi mọi KPI Dashboard là thành tích cá nhân. Không dùng check-in để tra cứu, không gọi class selector là bắt buộc, không thử nhiều mode để đoán loại QR và không quét người tiếp theo trước khi đọc xong result modal. Event ticket không phải lượt học MoovPass.",
            "th": "## บทเรียนสแกนประตู: Dashboard, ba chế độ và quét đúng\n\n### บทเรียนสแกนประตู: Dashboard, ba chế độ và quét đúng\n\n#### เป้าหมาย\n\nStaff Web dành cho GATE_SCANNER có Dashboard, nút Scan trung tâm và History. Lookup không còn là tab riêng mà là một mode trong Scan; cài đặt, ngôn ngữ và đăng xuất nằm trong Drawer trên header. Dashboard giúp chuẩn bị ca nhưng KPI tổng có thể gồm lượt của nhân viên khác trong cùng partner.\n\n#### หน้าจอและข้อมูล\n\nScanner mặc định ở `checkin` và có ba mode: `checkin` consume lượt học, `lookup` chỉ đọc không consume, `event` check-in vé sự kiện/nhóm. Class selector trong check-in là tùy chọn, có thể để Tất cả lớp; khi biết lớp/ca thì nên chọn đúng lớp. Sau khi đọc QR, camera tạm dừng và result modal hiển thị kết quả.\n\n#### ขั้นตอนการทำงาน\n\n- Đăng nhập đúng tài khoản ca trực và kiểm camera, mạng, pin.\n- Đọc số quét hôm nay và lượt gần đây trên Dashboard.\n- Bấm Scan, kiểm lại mode trước khi đưa QR vào camera.\n- Với check-in, chọn lớp khi biết chính xác rồi quét một lần.\n- Đọc học viên, trạng thái, thời gian và số lượt trước khi bấm Quét mã khác.\n- Dùng lookup khi chỉ cần xem; dùng event cho vé sự kiện và kiểm `checkedInNow` của vé nhóm.\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nKhông coi mọi KPI Dashboard là thành tích cá nhân. Không dùng check-in để tra cứu, không gọi class selector là bắt buộc, không thử nhiều mode để đoán loại QR và không quét người tiếp theo trước khi đọc xong result modal. Event ticket không phải lượt học MoovPass.",
            "id": "## Pelatihan pemindai gerbang: Dashboard, ba chế độ và quét đúng\n\n### Pelatihan pemindai gerbang: Dashboard, ba chế độ và quét đúng\n\n#### Tujuan\n\nStaff Web dành cho GATE_SCANNER có Dashboard, nút Scan trung tâm và History. Lookup không còn là tab riêng mà là một mode trong Scan; cài đặt, ngôn ngữ và đăng xuất nằm trong Drawer trên header. Dashboard giúp chuẩn bị ca nhưng KPI tổng có thể gồm lượt của nhân viên khác trong cùng partner.\n\n#### Layar dan data\n\nScanner mặc định ở `checkin` và có ba mode: `checkin` consume lượt học, `lookup` chỉ đọc không consume, `event` check-in vé sự kiện/nhóm. Class selector trong check-in là tùy chọn, có thể để Tất cả lớp; khi biết lớp/ca thì nên chọn đúng lớp. Sau khi đọc QR, camera tạm dừng và result modal hiển thị kết quả.\n\n#### Alur kerja\n\n- Đăng nhập đúng tài khoản ca trực và kiểm camera, mạng, pin.\n- Đọc số quét hôm nay và lượt gần đây trên Dashboard.\n- Bấm Scan, kiểm lại mode trước khi đưa QR vào camera.\n- Với check-in, chọn lớp khi biết chính xác rồi quét một lần.\n- Đọc học viên, trạng thái, thời gian và số lượt trước khi bấm Quét mã khác.\n- Dùng lookup khi chỉ cần xem; dùng event cho vé sự kiện và kiểm `checkedInNow` của vé nhóm.\n\n#### Kesalahan yang dihindari\n\nKhông coi mọi KPI Dashboard là thành tích cá nhân. Không dùng check-in để tra cứu, không gọi class selector là bắt buộc, không thử nhiều mode để đoán loại QR và không quét người tiếp theo trước khi đọc xong result modal. Event ticket không phải lượt học MoovPass.",
            "ms": "## Latihan pengimbas pintu: Dashboard, ba chế độ và quét đúng\n\n### Latihan pengimbas pintu: Dashboard, ba chế độ và quét đúng\n\n#### Matlamat\n\nStaff Web dành cho GATE_SCANNER có Dashboard, nút Scan trung tâm và History. Lookup không còn là tab riêng mà là một mode trong Scan; cài đặt, ngôn ngữ và đăng xuất nằm trong Drawer trên header. Dashboard giúp chuẩn bị ca nhưng KPI tổng có thể gồm lượt của nhân viên khác trong cùng partner.\n\n#### Skrin dan data\n\nScanner mặc định ở `checkin` và có ba mode: `checkin` consume lượt học, `lookup` chỉ đọc không consume, `event` check-in vé sự kiện/nhóm. Class selector trong check-in là tùy chọn, có thể để Tất cả lớp; khi biết lớp/ca thì nên chọn đúng lớp. Sau khi đọc QR, camera tạm dừng và result modal hiển thị kết quả.\n\n#### Aliran kerja\n\n- Đăng nhập đúng tài khoản ca trực và kiểm camera, mạng, pin.\n- Đọc số quét hôm nay và lượt gần đây trên Dashboard.\n- Bấm Scan, kiểm lại mode trước khi đưa QR vào camera.\n- Với check-in, chọn lớp khi biết chính xác rồi quét một lần.\n- Đọc học viên, trạng thái, thời gian và số lượt trước khi bấm Quét mã khác.\n- Dùng lookup khi chỉ cần xem; dùng event cho vé sự kiện và kiểm `checkedInNow` của vé nhóm.\n\n#### Kesilapan yang dielakkan\n\nKhông coi mọi KPI Dashboard là thành tích cá nhân. Không dùng check-in để tra cứu, không gọi class selector là bắt buộc, không thử nhiều mode để đoán loại QR và không quét người tiếp theo trước khi đọc xong result modal. Event ticket không phải lượt học MoovPass."
          },
          "practicePath": "https://staff.moovpark.com/",
          "practiceLabel": {
            "vi": "Mở Staff Web",
            "en": "Open Staff Web",
            "zh": "门禁扫码培训：Mở Staff Web",
            "th": "บทเรียนสแกนประตู: Mở Staff Web",
            "id": "Pelatihan pemindai gerbang: Mở Staff Web",
            "ms": "Latihan pengimbas pintu: Mở Staff Web"
          },
          "durationSec": 390
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Thanh dưới hiện có gì?",
              "en": "What is in the bottom navigation?",
              "zh": "门禁扫码培训：Thanh dưới hiện có gì?",
              "th": "บทเรียนสแกนประตู: Thanh dưới hiện có gì?",
              "id": "Pelatihan pemindai gerbang: Thanh dưới hiện có gì?",
              "ms": "Latihan pengimbas pintu: Thanh dưới hiện có gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dashboard, Scan và History",
                  "en": "Dashboard, Scan, and History",
                  "zh": "门禁扫码培训：Dashboard, Scan và History",
                  "th": "บทเรียนสแกนประตู: Dashboard, Scan và History",
                  "id": "Pelatihan pemindai gerbang: Dashboard, Scan và History",
                  "ms": "Latihan pengimbas pintu: Dashboard, Scan và History"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1: Dashboard, Scan và History giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 1: Dashboard, Scan, and History prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 1: Dashboard, Scan và History giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 1: Dashboard, Scan và History giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 1: Dashboard, Scan và History giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 1: Dashboard, Scan và History giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "Lookup nằm ở đâu?",
              "en": "Where is Lookup now?",
              "zh": "门禁扫码培训：Lookup nằm ở đâu?",
              "th": "บทเรียนสแกนประตู: Lookup nằm ở đâu?",
              "id": "Pelatihan pemindai gerbang: Lookup nằm ở đâu?",
              "ms": "Latihan pengimbas pintu: Lookup nằm ở đâu?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Một mode trong màn Scan",
                  "en": "A mode inside Scan",
                  "zh": "门禁扫码培训：Một mode trong màn Scan",
                  "th": "บทเรียนสแกนประตู: Một mode trong màn Scan",
                  "id": "Pelatihan pemindai gerbang: Một mode trong màn Scan",
                  "ms": "Latihan pengimbas pintu: Một mode trong màn Scan"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2: Một mode trong màn Scan giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 2: A mode inside Scan prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 2: Một mode trong màn Scan giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 2: Một mode trong màn Scan giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 2: Một mode trong màn Scan giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 2: Một mode trong màn Scan giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "Mode nào consume lượt?",
              "en": "Which mode consumes a pass?",
              "zh": "门禁扫码培训：Mode nào consume lượt?",
              "th": "บทเรียนสแกนประตู: Mode nào consume lượt?",
              "id": "Pelatihan pemindai gerbang: Mode nào consume lượt?",
              "ms": "Latihan pengimbas pintu: Mode nào consume lượt?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "checkin",
                  "en": "checkin",
                  "zh": "门禁扫码培训：checkin",
                  "th": "บทเรียนสแกนประตู: checkin",
                  "id": "Pelatihan pemindai gerbang: checkin",
                  "ms": "Latihan pengimbas pintu: checkin"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3: checkin giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 3: checkin prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 3: checkin giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 3: checkin giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 3: checkin giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 3: checkin giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "Class selector có luôn bắt buộc không?",
              "en": "Is Class selection always required?",
              "zh": "门禁扫码培训：Class selector có luôn bắt buộc không?",
              "th": "บทเรียนสแกนประตู: Class selector có luôn bắt buộc không?",
              "id": "Pelatihan pemindai gerbang: Class selector có luôn bắt buộc không?",
              "ms": "Latihan pengimbas pintu: Class selector có luôn bắt buộc không?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không, hiện là tùy chọn",
                  "en": "No, it is optional",
                  "zh": "门禁扫码培训：Không, hiện là tùy chọn",
                  "th": "บทเรียนสแกนประตู: Không, hiện là tùy chọn",
                  "id": "Pelatihan pemindai gerbang: Không, hiện là tùy chọn",
                  "ms": "Latihan pengimbas pintu: Không, hiện là tùy chọn"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4: Không, hiện là tùy chọn giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 4: No, it is optional prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 4: Không, hiện là tùy chọn giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 4: Không, hiện là tùy chọn giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 4: Không, hiện là tùy chọn giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 4: Không, hiện là tùy chọn giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "Sau khi camera đọc QR cần làm gì?",
              "en": "What follows QR decoding?",
              "zh": "门禁扫码培训：Sau khi camera đọc QR cần làm gì?",
              "th": "บทเรียนสแกนประตู: Sau khi camera đọc QR cần làm gì?",
              "id": "Pelatihan pemindai gerbang: Sau khi camera đọc QR cần làm gì?",
              "ms": "Latihan pengimbas pintu: Sau khi camera đọc QR cần làm gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đọc result modal trước khi quét tiếp",
                  "en": "Read the result modal before continuing",
                  "zh": "门禁扫码培训：Đọc result modal trước khi quét tiếp",
                  "th": "บทเรียนสแกนประตู: Đọc result modal trước khi quét tiếp",
                  "id": "Pelatihan pemindai gerbang: Đọc result modal trước khi quét tiếp",
                  "ms": "Latihan pengimbas pintu: Đọc result modal trước khi quét tiếp"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5: Đọc result modal trước khi quét tiếp giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 5: Read the result modal before continuing prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 5: Đọc result modal trước khi quét tiếp giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 5: Đọc result modal trước khi quét tiếp giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 5: Đọc result modal trước khi quét tiếp giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 5: Đọc result modal trước khi quét tiếp giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "Vé nhóm cần kiểm gì?",
              "en": "What must be checked for a group ticket?",
              "zh": "门禁扫码培训：Vé nhóm cần kiểm gì?",
              "th": "บทเรียนสแกนประตู: Vé nhóm cần kiểm gì?",
              "id": "Pelatihan pemindai gerbang: Vé nhóm cần kiểm gì?",
              "ms": "Latihan pengimbas pintu: Vé nhóm cần kiểm gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tên sự kiện và checkedInNow",
                  "en": "Event name and checkedInNow",
                  "zh": "门禁扫码培训：Tên sự kiện và checkedInNow",
                  "th": "บทเรียนสแกนประตู: Tên sự kiện và checkedInNow",
                  "id": "Pelatihan pemindai gerbang: Tên sự kiện và checkedInNow",
                  "ms": "Latihan pengimbas pintu: Tên sự kiện và checkedInNow"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6: Tên sự kiện và checkedInNow giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 6: Event name and checkedInNow prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 6: Tên sự kiện và checkedInNow giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 6: Tên sự kiện và checkedInNow giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 6: Tên sự kiện và checkedInNow giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 6: Tên sự kiện và checkedInNow giúp tránh consume sai và giữ được dấu vết."
            }
          }
        ]
      }
    },
    {
      "slug": "gate-scanner-failure-and-recovery",
      "title": {
        "vi": "History, lỗi mạng và bàn giao tại cổng",
        "en": "History, network errors, and gate handoff",
        "zh": "门禁扫码培训：History, lỗi mạng và bàn giao tại cổng",
        "th": "บทเรียนสแกนประตู: History, lỗi mạng và bàn giao tại cổng",
        "id": "Pelatihan pemindai gerbang: History, lỗi mạng và bàn giao tại cổng",
        "ms": "Latihan pengimbas pintu: History, lỗi mạng và bàn giao tại cổng"
      },
      "lessons": [
        {
          "slug": "gate-scanner-failure-and-recovery",
          "title": {
            "vi": "History, lỗi mạng và bàn giao tại cổng",
            "en": "History, network errors, and gate handoff",
            "zh": "门禁扫码培训：History, lỗi mạng và bàn giao tại cổng",
            "th": "บทเรียนสแกนประตู: History, lỗi mạng và bàn giao tại cổng",
            "id": "Pelatihan pemindai gerbang: History, lỗi mạng và bàn giao tại cổng",
            "ms": "Latihan pengimbas pintu: History, lỗi mạng và bàn giao tại cổng"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## History, lỗi mạng và bàn giao tại cổng\n\n### History, lỗi mạng và bàn giao tại cổng\n\n#### Mục tiêu\n\nKhi quét không thành công, Gate Scanner đọc đúng thông báo, giữ hàng chờ trật tự và chuyển đúng người; không tự sửa lớp, số lượt hoặc thanh toán. History là lịch sử check-in theo `staffId` trong 7 ngày gần nhất, không phải audit MoovPass toàn tenant ở Admin Web.\n\n#### Màn hình và dữ liệu\n\nHistory lọc All, pass theo buổi, theo ngày hoặc theo lượt vào; nhóm bản ghi thành Hôm nay, Hôm qua và Trước đó. Mỗi dòng có mã, loại pass, lượt đã dùng/tổng lượt, partner và thời gian. Lookup trong Scan có thể cho biết học viên, lớp, loại pass, lượt còn lại, lần quét gần nhất và thông tin liên hệ cần bảo mật. Event scan không được mặc định là sẽ xuất hiện trong cùng History.\n\n#### Quy trình thao tác\n\n- Hết lượt: chuyển RECEPTION/ACCOUNTANT kiểm khoản và top-up; không tự cộng lượt.\n- Sai lớp/sai ca: dùng lookup rồi chuyển RECEPTION/ACADEMIC xác minh lịch.\n- Phụ huynh nói đã trả tiền: ghi mã, học viên, lớp, thời điểm và thông báo; không đối soát tại cổng.\n- Khi lỗi mạng, dừng quét, khôi phục kết nối rồi kiểm History/Dashboard recent scans trước khi thử lại.\n- Nếu trạng thái vẫn không rõ, ghi lại case và gọi người phụ trách ca.\n- Mở Drawer để đổi ngôn ngữ khi cần và đăng xuất cuối ca.\n\n### Lỗi cần tránh\n\n- Staff Web chưa có offline queue được xác nhận, nên không hứa tự đồng bộ.",
            "en": "## History, network errors, and gate handoff\n\n### History, network errors, and gate handoff\n\n#### Goal\n\nOn failure, Gate Scanner reads the server message, controls the queue, and hands off without editing classes, credits, or payments. History is staff-scoped for the latest seven days, not tenant-wide Admin audit.\n\n#### Screen and data\n\nHistory filters All, session, day, and entry passes and groups Today, Yesterday, and Earlier. Lookup may show learner, Class, pass balance, last scan, and protected contact data. Event scans are not assumed to share this history.\n\n#### Operating workflow\n\n- Send no-credit cases to Reception/Accounting.\n- Use lookup and hand wrong Class/session to Reception/Academic.\n- Record payment claims without reconciling at the gate.\n- On network failure, stop, restore connectivity, and check History/recent scans before retrying.\n- Escalate unclear status with precise details.\n- Use Drawer and sign out after the shift.\n\n#### Mistakes to avoid\n\nThere is no confirmed offline queue. Do not repeat a pending request, admit from QR recognition alone, share accounts/data, or bypass Staff Web permissions.",
            "zh": "## 门禁扫码培训：History, lỗi mạng và bàn giao tại cổng\n\n### 门禁扫码培训：History, lỗi mạng và bàn giao tại cổng\n\n#### 目标\n\nKhi quét không thành công, Gate Scanner đọc đúng thông báo, giữ hàng chờ trật tự và chuyển đúng người; không tự sửa lớp, số lượt hoặc thanh toán. History là lịch sử check-in theo `staffId` trong 7 ngày gần nhất, không phải audit MoovPass toàn tenant ở Admin Web.\n\n#### 页面与数据\n\nHistory lọc All, pass theo buổi, theo ngày hoặc theo lượt vào; nhóm bản ghi thành Hôm nay, Hôm qua và Trước đó. Mỗi dòng có mã, loại pass, lượt đã dùng/tổng lượt, partner và thời gian. Lookup trong Scan có thể cho biết học viên, lớp, loại pass, lượt còn lại, lần quét gần nhất và thông tin liên hệ cần bảo mật. Event scan không được mặc định là sẽ xuất hiện trong cùng History.\n\n#### 操作流程\n\n- Hết lượt: chuyển RECEPTION/ACCOUNTANT kiểm khoản và top-up; không tự cộng lượt.\n- Sai lớp/sai ca: dùng lookup rồi chuyển RECEPTION/ACADEMIC xác minh lịch.\n- Phụ huynh nói đã trả tiền: ghi mã, học viên, lớp, thời điểm và thông báo; không đối soát tại cổng.\n- Khi lỗi mạng, dừng quét, khôi phục kết nối rồi kiểm History/Dashboard recent scans trước khi thử lại.\n- Nếu trạng thái vẫn không rõ, ghi lại case và gọi người phụ trách ca.\n- Mở Drawer để đổi ngôn ngữ khi cần và đăng xuất cuối ca.\n\n#### 应避免的错误\n\nStaff Web chưa có offline queue được xác nhận, nên không hứa tự đồng bộ. Không quét lặp trong lúc request treo, không cho qua chỉ vì camera đọc được QR hoặc phụ huynh nói đã thanh toán. Không dùng chung tài khoản, không phát tán QR/thông tin liên hệ và không tìm cách vào Admin Web hay quản trị MoovPass.",
            "th": "## บทเรียนสแกนประตู: History, lỗi mạng và bàn giao tại cổng\n\n### บทเรียนสแกนประตู: History, lỗi mạng và bàn giao tại cổng\n\n#### เป้าหมาย\n\nKhi quét không thành công, Gate Scanner đọc đúng thông báo, giữ hàng chờ trật tự và chuyển đúng người; không tự sửa lớp, số lượt hoặc thanh toán. History là lịch sử check-in theo `staffId` trong 7 ngày gần nhất, không phải audit MoovPass toàn tenant ở Admin Web.\n\n#### หน้าจอและข้อมูล\n\nHistory lọc All, pass theo buổi, theo ngày hoặc theo lượt vào; nhóm bản ghi thành Hôm nay, Hôm qua và Trước đó. Mỗi dòng có mã, loại pass, lượt đã dùng/tổng lượt, partner và thời gian. Lookup trong Scan có thể cho biết học viên, lớp, loại pass, lượt còn lại, lần quét gần nhất và thông tin liên hệ cần bảo mật. Event scan không được mặc định là sẽ xuất hiện trong cùng History.\n\n#### ขั้นตอนการทำงาน\n\n- Hết lượt: chuyển RECEPTION/ACCOUNTANT kiểm khoản và top-up; không tự cộng lượt.\n- Sai lớp/sai ca: dùng lookup rồi chuyển RECEPTION/ACADEMIC xác minh lịch.\n- Phụ huynh nói đã trả tiền: ghi mã, học viên, lớp, thời điểm và thông báo; không đối soát tại cổng.\n- Khi lỗi mạng, dừng quét, khôi phục kết nối rồi kiểm History/Dashboard recent scans trước khi thử lại.\n- Nếu trạng thái vẫn không rõ, ghi lại case và gọi người phụ trách ca.\n- Mở Drawer để đổi ngôn ngữ khi cần và đăng xuất cuối ca.\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nStaff Web chưa có offline queue được xác nhận, nên không hứa tự đồng bộ. Không quét lặp trong lúc request treo, không cho qua chỉ vì camera đọc được QR hoặc phụ huynh nói đã thanh toán. Không dùng chung tài khoản, không phát tán QR/thông tin liên hệ và không tìm cách vào Admin Web hay quản trị MoovPass.",
            "id": "## Pelatihan pemindai gerbang: History, lỗi mạng và bàn giao tại cổng\n\n### Pelatihan pemindai gerbang: History, lỗi mạng và bàn giao tại cổng\n\n#### Tujuan\n\nKhi quét không thành công, Gate Scanner đọc đúng thông báo, giữ hàng chờ trật tự và chuyển đúng người; không tự sửa lớp, số lượt hoặc thanh toán. History là lịch sử check-in theo `staffId` trong 7 ngày gần nhất, không phải audit MoovPass toàn tenant ở Admin Web.\n\n#### Layar dan data\n\nHistory lọc All, pass theo buổi, theo ngày hoặc theo lượt vào; nhóm bản ghi thành Hôm nay, Hôm qua và Trước đó. Mỗi dòng có mã, loại pass, lượt đã dùng/tổng lượt, partner và thời gian. Lookup trong Scan có thể cho biết học viên, lớp, loại pass, lượt còn lại, lần quét gần nhất và thông tin liên hệ cần bảo mật. Event scan không được mặc định là sẽ xuất hiện trong cùng History.\n\n#### Alur kerja\n\n- Hết lượt: chuyển RECEPTION/ACCOUNTANT kiểm khoản và top-up; không tự cộng lượt.\n- Sai lớp/sai ca: dùng lookup rồi chuyển RECEPTION/ACADEMIC xác minh lịch.\n- Phụ huynh nói đã trả tiền: ghi mã, học viên, lớp, thời điểm và thông báo; không đối soát tại cổng.\n- Khi lỗi mạng, dừng quét, khôi phục kết nối rồi kiểm History/Dashboard recent scans trước khi thử lại.\n- Nếu trạng thái vẫn không rõ, ghi lại case và gọi người phụ trách ca.\n- Mở Drawer để đổi ngôn ngữ khi cần và đăng xuất cuối ca.\n\n#### Kesalahan yang dihindari\n\nStaff Web chưa có offline queue được xác nhận, nên không hứa tự đồng bộ. Không quét lặp trong lúc request treo, không cho qua chỉ vì camera đọc được QR hoặc phụ huynh nói đã thanh toán. Không dùng chung tài khoản, không phát tán QR/thông tin liên hệ và không tìm cách vào Admin Web hay quản trị MoovPass.",
            "ms": "## Latihan pengimbas pintu: History, lỗi mạng và bàn giao tại cổng\n\n### Latihan pengimbas pintu: History, lỗi mạng và bàn giao tại cổng\n\n#### Matlamat\n\nKhi quét không thành công, Gate Scanner đọc đúng thông báo, giữ hàng chờ trật tự và chuyển đúng người; không tự sửa lớp, số lượt hoặc thanh toán. History là lịch sử check-in theo `staffId` trong 7 ngày gần nhất, không phải audit MoovPass toàn tenant ở Admin Web.\n\n#### Skrin dan data\n\nHistory lọc All, pass theo buổi, theo ngày hoặc theo lượt vào; nhóm bản ghi thành Hôm nay, Hôm qua và Trước đó. Mỗi dòng có mã, loại pass, lượt đã dùng/tổng lượt, partner và thời gian. Lookup trong Scan có thể cho biết học viên, lớp, loại pass, lượt còn lại, lần quét gần nhất và thông tin liên hệ cần bảo mật. Event scan không được mặc định là sẽ xuất hiện trong cùng History.\n\n#### Aliran kerja\n\n- Hết lượt: chuyển RECEPTION/ACCOUNTANT kiểm khoản và top-up; không tự cộng lượt.\n- Sai lớp/sai ca: dùng lookup rồi chuyển RECEPTION/ACADEMIC xác minh lịch.\n- Phụ huynh nói đã trả tiền: ghi mã, học viên, lớp, thời điểm và thông báo; không đối soát tại cổng.\n- Khi lỗi mạng, dừng quét, khôi phục kết nối rồi kiểm History/Dashboard recent scans trước khi thử lại.\n- Nếu trạng thái vẫn không rõ, ghi lại case và gọi người phụ trách ca.\n- Mở Drawer để đổi ngôn ngữ khi cần và đăng xuất cuối ca.\n\n#### Kesilapan yang dielakkan\n\nStaff Web chưa có offline queue được xác nhận, nên không hứa tự đồng bộ. Không quét lặp trong lúc request treo, không cho qua chỉ vì camera đọc được QR hoặc phụ huynh nói đã thanh toán. Không dùng chung tài khoản, không phát tán QR/thông tin liên hệ và không tìm cách vào Admin Web hay quản trị MoovPass."
          },
          "practicePath": "https://staff.moovpark.com/",
          "practiceLabel": {
            "vi": "Mở Staff Web",
            "en": "Open Staff Web",
            "zh": "门禁扫码培训：Mở Staff Web",
            "th": "บทเรียนสแกนประตู: Mở Staff Web",
            "id": "Pelatihan pemindai gerbang: Mở Staff Web",
            "ms": "Latihan pengimbas pintu: Mở Staff Web"
          },
          "durationSec": 420
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "History mặc định xem bao lâu?",
              "en": "What is the default History window?",
              "zh": "门禁扫码培训：History mặc định xem bao lâu?",
              "th": "บทเรียนสแกนประตู: History mặc định xem bao lâu?",
              "id": "Pelatihan pemindai gerbang: History mặc định xem bao lâu?",
              "ms": "Latihan pengimbas pintu: History mặc định xem bao lâu?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "7 ngày gần nhất",
                  "en": "The latest seven days",
                  "zh": "门禁扫码培训：7 ngày gần nhất",
                  "th": "บทเรียนสแกนประตู: 7 ngày gần nhất",
                  "id": "Pelatihan pemindai gerbang: 7 ngày gần nhất",
                  "ms": "Latihan pengimbas pintu: 7 ngày gần nhất"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 7: 7 ngày gần nhất giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 7: The latest seven days prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 7: 7 ngày gần nhất giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 7: 7 ngày gần nhất giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 7: 7 ngày gần nhất giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 7: 7 ngày gần nhất giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "History này thuộc phạm vi nào?",
              "en": "What is this History scoped to?",
              "zh": "门禁扫码培训：History này thuộc phạm vi nào?",
              "th": "บทเรียนสแกนประตู: History này thuộc phạm vi nào?",
              "id": "Pelatihan pemindai gerbang: History này thuộc phạm vi nào?",
              "ms": "Latihan pengimbas pintu: History này thuộc phạm vi nào?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Nhân viên đang đăng nhập",
                  "en": "The signed-in staff member",
                  "zh": "门禁扫码培训：Nhân viên đang đăng nhập",
                  "th": "บทเรียนสแกนประตู: Nhân viên đang đăng nhập",
                  "id": "Pelatihan pemindai gerbang: Nhân viên đang đăng nhập",
                  "ms": "Latihan pengimbas pintu: Nhân viên đang đăng nhập"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 8: Nhân viên đang đăng nhập giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 8: The signed-in staff member prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 8: Nhân viên đang đăng nhập giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 8: Nhân viên đang đăng nhập giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 8: Nhân viên đang đăng nhập giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 8: Nhân viên đang đăng nhập giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "Mất mạng sau khi quét nên làm gì?",
              "en": "What follows a network error after scanning?",
              "zh": "门禁扫码培训：Mất mạng sau khi quét nên làm gì?",
              "th": "บทเรียนสแกนประตู: Mất mạng sau khi quét nên làm gì?",
              "id": "Pelatihan pemindai gerbang: Mất mạng sau khi quét nên làm gì?",
              "ms": "Latihan pengimbas pintu: Mất mạng sau khi quét nên làm gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Khôi phục mạng và kiểm History trước khi thử lại",
                  "en": "Restore connectivity and check History before retrying",
                  "zh": "门禁扫码培训：Khôi phục mạng và kiểm History trước khi thử lại",
                  "th": "บทเรียนสแกนประตู: Khôi phục mạng và kiểm History trước khi thử lại",
                  "id": "Pelatihan pemindai gerbang: Khôi phục mạng và kiểm History trước khi thử lại",
                  "ms": "Latihan pengimbas pintu: Khôi phục mạng và kiểm History trước khi thử lại"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 9: Khôi phục mạng và kiểm History trước khi thử lại giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 9: Restore connectivity and check History before retrying prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 9: Khôi phục mạng và kiểm History trước khi thử lại giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 9: Khôi phục mạng và kiểm History trước khi thử lại giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 9: Khôi phục mạng và kiểm History trước khi thử lại giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 9: Khôi phục mạng và kiểm History trước khi thử lại giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "Hết lượt chuyển ai?",
              "en": "Who handles no-credit cases?",
              "zh": "门禁扫码培训：Hết lượt chuyển ai?",
              "th": "บทเรียนสแกนประตู: Hết lượt chuyển ai?",
              "id": "Pelatihan pemindai gerbang: Hết lượt chuyển ai?",
              "ms": "Latihan pengimbas pintu: Hết lượt chuyển ai?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "RECEPTION hoặc ACCOUNTANT",
                  "en": "RECEPTION or ACCOUNTANT",
                  "zh": "门禁扫码培训：RECEPTION hoặc ACCOUNTANT",
                  "th": "บทเรียนสแกนประตู: RECEPTION hoặc ACCOUNTANT",
                  "id": "Pelatihan pemindai gerbang: RECEPTION hoặc ACCOUNTANT",
                  "ms": "Latihan pengimbas pintu: RECEPTION hoặc ACCOUNTANT"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 10: RECEPTION hoặc ACCOUNTANT giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 10: RECEPTION or ACCOUNTANT prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 10: RECEPTION hoặc ACCOUNTANT giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 10: RECEPTION hoặc ACCOUNTANT giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 10: RECEPTION hoặc ACCOUNTANT giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 10: RECEPTION hoặc ACCOUNTANT giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "Sai lớp hoặc ca chuyển ai?",
              "en": "Who handles wrong Class/session?",
              "zh": "门禁扫码培训：Sai lớp hoặc ca chuyển ai?",
              "th": "บทเรียนสแกนประตู: Sai lớp hoặc ca chuyển ai?",
              "id": "Pelatihan pemindai gerbang: Sai lớp hoặc ca chuyển ai?",
              "ms": "Latihan pengimbas pintu: Sai lớp hoặc ca chuyển ai?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "RECEPTION hoặc ACADEMIC",
                  "en": "RECEPTION or ACADEMIC",
                  "zh": "门禁扫码培训：RECEPTION hoặc ACADEMIC",
                  "th": "บทเรียนสแกนประตู: RECEPTION hoặc ACADEMIC",
                  "id": "Pelatihan pemindai gerbang: RECEPTION hoặc ACADEMIC",
                  "ms": "Latihan pengimbas pintu: RECEPTION hoặc ACADEMIC"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 11: RECEPTION hoặc ACADEMIC giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 11: RECEPTION or ACADEMIC prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 11: RECEPTION hoặc ACADEMIC giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 11: RECEPTION hoặc ACADEMIC giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 11: RECEPTION hoặc ACADEMIC giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 11: RECEPTION hoặc ACADEMIC giúp tránh consume sai và giữ được dấu vết."
            }
          },
          {
            "question": {
              "vi": "GATE_SCANNER có quản trị key không?",
              "en": "Can GATE_SCANNER administer keys?",
              "zh": "门禁扫码培训：GATE_SCANNER có quản trị key không?",
              "th": "บทเรียนสแกนประตู: GATE_SCANNER có quản trị key không?",
              "id": "Pelatihan pemindai gerbang: GATE_SCANNER có quản trị key không?",
              "ms": "Latihan pengimbas pintu: GATE_SCANNER có quản trị key không?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không, chỉ scan và lookup theo quyền",
                  "en": "No, only authorized scan and lookup",
                  "zh": "门禁扫码培训：Không, chỉ scan và lookup theo quyền",
                  "th": "บทเรียนสแกนประตู: Không, chỉ scan và lookup theo quyền",
                  "id": "Pelatihan pemindai gerbang: Không, chỉ scan và lookup theo quyền",
                  "ms": "Latihan pengimbas pintu: Không, chỉ scan và lookup theo quyền"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "门禁扫码培训：Quét lại liên tục",
                  "th": "บทเรียนสแกนประตู: Quét lại liên tục",
                  "id": "Pelatihan pemindai gerbang: Quét lại liên tục",
                  "ms": "Latihan pengimbas pintu: Quét lại liên tục"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "门禁扫码培训：Tự sửa dữ liệu hoặc số lượt",
                  "th": "บทเรียนสแกนประตู: Tự sửa dữ liệu hoặc số lượt",
                  "id": "Pelatihan pemindai gerbang: Tự sửa dữ liệu hoặc số lượt",
                  "ms": "Latihan pengimbas pintu: Tự sửa dữ liệu hoặc số lượt"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "门禁扫码培训：Bỏ qua kết quả trên màn hình",
                  "th": "บทเรียนสแกนประตู: Bỏ qua kết quả trên màn hình",
                  "id": "Pelatihan pemindai gerbang: Bỏ qua kết quả trên màn hình",
                  "ms": "Latihan pengimbas pintu: Bỏ qua kết quả trên màn hình"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 12: Không, chỉ scan và lookup theo quyền giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 12: No, only authorized scan and lookup prevents incorrect consumption and preserves an audit trail.",
              "zh": "门禁扫码培训：Tình huống 12: Không, chỉ scan và lookup theo quyền giúp tránh consume sai và giữ được dấu vết.",
              "th": "บทเรียนสแกนประตู: Tình huống 12: Không, chỉ scan và lookup theo quyền giúp tránh consume sai và giữ được dấu vết.",
              "id": "Pelatihan pemindai gerbang: Tình huống 12: Không, chỉ scan và lookup theo quyền giúp tránh consume sai và giữ được dấu vết.",
              "ms": "Latihan pengimbas pintu: Tình huống 12: Không, chỉ scan và lookup theo quyền giúp tránh consume sai và giữ được dấu vết."
            }
          }
        ]
      }
    }
  ]
};
