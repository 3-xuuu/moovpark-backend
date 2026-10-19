export default {
  "role": "ACCOUNTANT",
  "slug": "moovpark-for-accountant",
  "coverImageUrl": "https://storage.googleapis.com/moovpark-media/web/academy-banners/accounting-finance.webp",
  "accessMode": "ROLE_LOCKED",
  "level": "BEGINNER",
  "sortOrder": 70,
  "title": {
    "vi": "Quản trị hóa đơn và gói cước",
    "en": "Invoices and subscription control",
    "zh": "发票与订阅管理",
    "th": "จัดการ invoice และ subscription",
    "id": "Kontrol invoice dan subscription",
    "ms": "Kawalan invois dan subscription"
  },
  "summary": {
    "vi": "Xử lý hoá đơn học phí, MoovPass, VAT và gói cước theo đúng chứng từ.",
    "en": "Handle tuition, MoovPass, VAT, and subscription invoices without relying on Dashboard.",
    "zh": "处理学费、MoovPass、VAT 和 subscription 发票，不依赖 Dashboard。",
    "th": "จัดการ invoice ค่าเรียน MoovPass VAT และ subscription โดยไม่ต้องพึ่ง Dashboard",
    "id": "Menangani invoice biaya belajar, MoovPass, VAT, dan subscription tanpa bergantung pada Dashboard.",
    "ms": "Mengurus invois yuran, MoovPass, VAT dan subscription tanpa bergantung pada Dashboard."
  },
  "description": {
    "vi": "Khoá này dành cho kế toán: kiểm tra hoá đơn học phí, lượt MoovPass, thanh toán, VAT và gói cước của trung tâm. Nội dung tập trung vào đối soát rõ ràng, không thao tác thay lễ tân hay học vụ.",
    "en": "A course for ACCOUNTANT users covering the two real work areas: `/admin/invoices` for tuition/MoovPass and `/admin/subscription` for subscription/VAT.",
    "zh": "面向 ACCOUNTANT 的课程，涵盖两个真实工作区：`/admin/invoices` 处理学费/MoovPass，`/admin/subscription` 处理 subscription/VAT。",
    "th": "คอร์สสำหรับ ACCOUNTANT ครอบคลุมพื้นที่ทำงานจริงสองส่วน: `/admin/invoices` สำหรับค่าเรียน/MoovPass และ `/admin/subscription` สำหรับ subscription/VAT",
    "id": "Kursus untuk ACCOUNTANT yang mencakup dua area kerja nyata: `/admin/invoices` untuk biaya belajar/MoovPass dan `/admin/subscription` untuk subscription/VAT.",
    "ms": "Kursus untuk ACCOUNTANT yang merangkumi dua ruang kerja sebenar: `/admin/invoices` untuk yuran/MoovPass dan `/admin/subscription` untuk subscription/VAT."
  },
  "chapters": [
    {
      "slug": "tuition-moovpass-invoices",
      "title": {
        "vi": "Hóa đơn học phí và MoovPass",
        "en": "Tuition and MoovPass invoices",
        "zh": "学费与 MoovPass 发票",
        "th": "invoice ค่าเรียนและ MoovPass",
        "id": "Invoice biaya belajar dan MoovPass",
        "ms": "Invois yuran dan MoovPass"
      },
      "lessons": [
        {
          "slug": "accountant-no-dashboard",
          "title": {
            "vi": "Vì sao kế toán không có Tổng quan",
            "en": "Why accountant has no Dashboard",
            "zh": "为什么会计没有 Dashboard",
            "th": "ทำไมบัญชีไม่มี Dashboard",
            "id": "Mengapa akuntan tidak memiliki Dashboard",
            "ms": "Mengapa akauntan tiada Dashboard"
          },
          "content": {
            "vi": "## Vì sao kế toán không có Tổng quan\nmenu kế toán cố ý không có Tổng quan. Trang màn hình tương ứng hiển thị số liệu chính cho chủ trung tâm/chủ tổ hợp/Nhân sự; kế toán không thuộc nhóm đó nên vào Tổng quan dễ thấy trống hoặc sai ngữ cảnh. Công việc kế toán bắt đầu ở chứng từ, không bắt đầu ở biểu đồ tổng quan.\n### Màn hình cần đọc\nMở Hoá đơn để đọc danh sách chứng từ cần xử lý: trạng thái, loại invoice, người trả, số tiền, học viên hoặc MoovPass liên quan.\n### Quy trình thao tác\nMỗi ngày ưu tiên invoice đang chờ, invoice yêu cầu VAT và invoice có chứng từ mới. Ghi note khi thiếu thông tin, rồi trả về đúng người thu thập chứng từ.\n### Lỗi cần tránh\nĐừng cố dạy hoặc dùng Tổng quan cho kế toán. Nó không phải bề mặt thật của role này.",
            "en": "## Why accountant has no Dashboard\n\nThis lesson is for the accountant role. The menu is intentionally small: Invoices and Subscription. Do not use a blank Dashboard as a workaround; accounting work starts from documents, evidence, invoice status, and approval responsibility.\n\n### Screen focus\n\nUse the named screen to identify the invoice type, payer, student or tenant, amount, evidence, VAT request, status, and the person who can approve the next step.\n\n### Operating workflow\n\nCompare system records with submitted proof, leave a traceable note, and move the invoice only when the evidence matches the policy. When the issue belongs to reception or owner, hand off with the invoice code.\n\n### Mistake to avoid\n\nDo not mix tuition invoices with software subscription invoices. They answer different questions and involve different approvers.",
            "zh": "## 为什么会计没有 Dashboard\n\n本课面向财务会计。菜单故意很小：Invoices 和 Subscription。不要使用空 Dashboard 作为替代；会计工作从单据、凭证、发票状态和审批责任开始。\n\n### 页面重点\n\n确认发票类型、付款方、学员或 tenant、金额、凭证、VAT 请求、状态和下一步审批人。\n\n### 操作流程\n\n用系统记录对照凭证，留下可追踪备注，只有证据符合政策时才推进状态。需要前台或负责人处理时，带上 invoice code 转交。\n\n### 避免的错误\n\n不要混淆学费发票和软件套餐发票。两者问题不同，审批人也不同。",
            "th": "## ทำไมบัญชีไม่มี Dashboard\n\nบทเรียนนี้สำหรับบัญชี เมนูมีเจตนาให้เล็ก: Invoices และ Subscription อย่าใช้ Dashboard ที่ว่างเป็นทางลัด งานบัญชีเริ่มจากเอกสาร หลักฐาน สถานะ invoice และผู้อนุมัติ\n\n### จุดอ่านหน้าจอ\n\nตรวจประเภท invoice ผู้จ่าย นักเรียนหรือ tenant ยอดเงิน หลักฐาน คำขอ VAT สถานะ และผู้อนุมัติขั้นต่อไป\n\n### ขั้นตอนทำงาน\n\nเทียบข้อมูลในระบบกับหลักฐาน เขียน note ที่ตรวจสอบย้อนหลังได้ และเปลี่ยนสถานะเมื่อหลักฐานครบ หากเป็นงาน reception หรือ owner ให้ส่งต่อพร้อม invoice code\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าสับสน invoice ค่าเรียนกับ invoice subscription software",
            "id": "## Mengapa akuntan tidak memiliki Dashboard\n\nPelajaran ini untuk akuntan. Menu sengaja kecil: Invoices dan Subscription. Jangan memakai Dashboard kosong sebagai jalan pintas; pekerjaan akuntansi dimulai dari dokumen, bukti, status invoice, dan penanggung jawab approval.\n\n### Fokus layar\n\nIdentifikasi jenis invoice, pembayar, siswa atau tenant, nominal, bukti, permintaan VAT, status, dan siapa yang menyetujui langkah berikutnya.\n\n### Alur kerja\n\nBandingkan record sistem dengan bukti, tinggalkan catatan audit, dan ubah status hanya saat sesuai kebijakan. Jika perlu reception atau owner, handoff dengan kode invoice.\n\n### Kesalahan yang dihindari\n\nJangan campur invoice biaya belajar dengan invoice subscription software.",
            "ms": "## Mengapa akauntan tiada Dashboard\n\nPelajaran ini untuk akauntan. Menu sengaja kecil: Invoices dan Subscription. Jangan gunakan Dashboard kosong sebagai jalan pintas; kerja akaun bermula daripada dokumen, bukti, status invois dan pemilik approval.\n\n### Fokus skrin\n\nKenal pasti jenis invois, pembayar, pelajar atau tenant, jumlah, bukti, permintaan VAT, status dan pelulus langkah seterusnya.\n\n### Aliran kerja\n\nBandingkan rekod sistem dengan bukti, tinggalkan nota audit dan ubah status hanya apabila mematuhi polisi. Jika perlu reception atau owner, handoff dengan kod invois.\n\n### Kesilapan yang dielakkan\n\nJangan campur invois yuran pembelajaran dengan invois subscription software."
          },
          "practicePath": "/admin/invoices?accountant=home",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar praktik",
            "ms": "Buka skrin latihan"
          },
          "durationSec": 330
        },
        {
          "slug": "tuition-invoice-source",
          "title": {
            "vi": "Invoice học phí sinh từ đâu",
            "en": "Where tuition invoices come from",
            "zh": "学费发票从哪里产生",
            "th": "invoice ค่าเรียนมาจากที่ใด",
            "id": "Dari mana invoice biaya belajar berasal",
            "ms": "Dari mana invois yuran berasal"
          },
          "content": {
            "vi": "## Invoice học phí sinh từ đâu\nInvoice học phí có thể sinh từ registration, lớp/gói học hoặc thao tác liên quan MoovPass. Kế toán cần biết nguồn để đối chiếu đúng: một invoice từ registration khác với top-up lượt học và khác với điều chỉnh thủ công.\n### Màn hình cần đọc\nTrong Hoá đơn, kiểm mã invoice, học viên, phụ huynh, nguồn phát sinh, số tiền và trạng thái thanh toán. Nếu có khu/chi nhánh, lọc đúng phạm vi trước khi kết luận.\n### Quy trình thao tác\nĐối chiếu chứng từ với số tiền và nội dung chuyển khoản. Nếu thiếu mã hoặc sai số tiền, ghi note và chuyển lại lễ tân/sales để làm rõ với phụ huynh.\n### Lỗi cần tránh\nĐừng gộp nhiều giao dịch khác nguồn vào một kết luận miệng. Mỗi invoice cần trace được về nguồn.",
            "en": "## Where tuition invoices come from\n\nThis lesson is for the accountant role. The menu is intentionally small: Invoices and Subscription. Do not use a blank Dashboard as a workaround; accounting work starts from documents, evidence, invoice status, and approval responsibility.\n\n### Screen focus\n\nUse the named screen to identify the invoice type, payer, student or tenant, amount, evidence, VAT request, status, and the person who can approve the next step.\n\n### Operating workflow\n\nCompare system records with submitted proof, leave a traceable note, and move the invoice only when the evidence matches the policy. When the issue belongs to reception or owner, hand off with the invoice code.\n\n### Mistake to avoid\n\nDo not mix tuition invoices with software subscription invoices. They answer different questions and involve different approvers.",
            "zh": "## 学费发票从哪里产生\n\n本课面向财务会计。菜单故意很小：Invoices 和 Subscription。不要使用空 Dashboard 作为替代；会计工作从单据、凭证、发票状态和审批责任开始。\n\n### 页面重点\n\n确认发票类型、付款方、学员或 tenant、金额、凭证、VAT 请求、状态和下一步审批人。\n\n### 操作流程\n\n用系统记录对照凭证，留下可追踪备注，只有证据符合政策时才推进状态。需要前台或负责人处理时，带上 invoice code 转交。\n\n### 避免的错误\n\n不要混淆学费发票和软件套餐发票。两者问题不同，审批人也不同。",
            "th": "## invoice ค่าเรียนมาจากที่ใด\n\nบทเรียนนี้สำหรับบัญชี เมนูมีเจตนาให้เล็ก: Invoices และ Subscription อย่าใช้ Dashboard ที่ว่างเป็นทางลัด งานบัญชีเริ่มจากเอกสาร หลักฐาน สถานะ invoice และผู้อนุมัติ\n\n### จุดอ่านหน้าจอ\n\nตรวจประเภท invoice ผู้จ่าย นักเรียนหรือ tenant ยอดเงิน หลักฐาน คำขอ VAT สถานะ และผู้อนุมัติขั้นต่อไป\n\n### ขั้นตอนทำงาน\n\nเทียบข้อมูลในระบบกับหลักฐาน เขียน note ที่ตรวจสอบย้อนหลังได้ และเปลี่ยนสถานะเมื่อหลักฐานครบ หากเป็นงาน reception หรือ owner ให้ส่งต่อพร้อม invoice code\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าสับสน invoice ค่าเรียนกับ invoice subscription software",
            "id": "## Dari mana invoice biaya belajar berasal\n\nPelajaran ini untuk akuntan. Menu sengaja kecil: Invoices dan Subscription. Jangan memakai Dashboard kosong sebagai jalan pintas; pekerjaan akuntansi dimulai dari dokumen, bukti, status invoice, dan penanggung jawab approval.\n\n### Fokus layar\n\nIdentifikasi jenis invoice, pembayar, siswa atau tenant, nominal, bukti, permintaan VAT, status, dan siapa yang menyetujui langkah berikutnya.\n\n### Alur kerja\n\nBandingkan record sistem dengan bukti, tinggalkan catatan audit, dan ubah status hanya saat sesuai kebijakan. Jika perlu reception atau owner, handoff dengan kode invoice.\n\n### Kesalahan yang dihindari\n\nJangan campur invoice biaya belajar dengan invoice subscription software.",
            "ms": "## Dari mana invois yuran berasal\n\nPelajaran ini untuk akauntan. Menu sengaja kecil: Invoices dan Subscription. Jangan gunakan Dashboard kosong sebagai jalan pintas; kerja akaun bermula daripada dokumen, bukti, status invois dan pemilik approval.\n\n### Fokus skrin\n\nKenal pasti jenis invois, pembayar, pelajar atau tenant, jumlah, bukti, permintaan VAT, status dan pelulus langkah seterusnya.\n\n### Aliran kerja\n\nBandingkan rekod sistem dengan bukti, tinggalkan nota audit dan ubah status hanya apabila mematuhi polisi. Jika perlu reception atau owner, handoff dengan kod invois.\n\n### Kesilapan yang dielakkan\n\nJangan campur invois yuran pembelajaran dengan invois subscription software."
          },
          "practicePath": "/admin/invoices?type=tuition",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar praktik",
            "ms": "Buka skrin latihan"
          },
          "durationSec": 330
        },
        {
          "slug": "moovpass-payment-proof",
          "title": {
            "vi": "Đối chiếu chứng từ MoovPass",
            "en": "Reconciling MoovPass proof",
            "zh": "核对 MoovPass 凭证",
            "th": "กระทบยอดหลักฐาน MoovPass",
            "id": "Mencocokkan bukti MoovPass",
            "ms": "Memadankan bukti MoovPass"
          },
          "content": {
            "vi": "## Đối chiếu chứng từ MoovPass\nVới lượt học, lỗi xác nhận thanh toán có thể ảnh hưởng cổng check-in. Kế toán cần xử lý nhanh nhưng không được bỏ qua bằng chứng. Một top-up chưa khớp tiền có thể khiến học viên được cấp lượt sai.\n### Màn hình cần đọc\nKiểm invoice MoovPass, key/pass liên quan, số lượt, số tiền, chứng từ và người đã upload. Nếu phụ huynh nói đã chuyển khoản nhưng chứng từ chưa rõ, để trạng thái chờ và yêu cầu bổ sung.\n### Quy trình thao tác\nSau khi xác nhận, kiểm trạng thái invoice và ghi note ngắn. Nếu có lỗi cổng sau khi đã xác nhận, chuyển gate/reception kèm mã invoice và mã MoovPass.\n### Lỗi cần tránh\nĐừng xác nhận chỉ vì phụ huynh đang đứng ở cổng. Áp lực vận hành không thay thế đối soát.",
            "en": "## Reconciling MoovPass proof\n\nThis lesson is for the accountant role. The menu is intentionally small: Invoices and Subscription. Do not use a blank Dashboard as a workaround; accounting work starts from documents, evidence, invoice status, and approval responsibility.\n\n### Screen focus\n\nUse the named screen to identify the invoice type, payer, student or tenant, amount, evidence, VAT request, status, and the person who can approve the next step.\n\n### Operating workflow\n\nCompare system records with submitted proof, leave a traceable note, and move the invoice only when the evidence matches the policy. When the issue belongs to reception or owner, hand off with the invoice code.\n\n### Mistake to avoid\n\nDo not mix tuition invoices with software subscription invoices. They answer different questions and involve different approvers.",
            "zh": "## 核对 MoovPass 凭证\n\n本课面向财务会计。菜单故意很小：Invoices 和 Subscription。不要使用空 Dashboard 作为替代；会计工作从单据、凭证、发票状态和审批责任开始。\n\n### 页面重点\n\n确认发票类型、付款方、学员或 tenant、金额、凭证、VAT 请求、状态和下一步审批人。\n\n### 操作流程\n\n用系统记录对照凭证，留下可追踪备注，只有证据符合政策时才推进状态。需要前台或负责人处理时，带上 invoice code 转交。\n\n### 避免的错误\n\n不要混淆学费发票和软件套餐发票。两者问题不同，审批人也不同。",
            "th": "## กระทบยอดหลักฐาน MoovPass\n\nบทเรียนนี้สำหรับบัญชี เมนูมีเจตนาให้เล็ก: Invoices และ Subscription อย่าใช้ Dashboard ที่ว่างเป็นทางลัด งานบัญชีเริ่มจากเอกสาร หลักฐาน สถานะ invoice และผู้อนุมัติ\n\n### จุดอ่านหน้าจอ\n\nตรวจประเภท invoice ผู้จ่าย นักเรียนหรือ tenant ยอดเงิน หลักฐาน คำขอ VAT สถานะ และผู้อนุมัติขั้นต่อไป\n\n### ขั้นตอนทำงาน\n\nเทียบข้อมูลในระบบกับหลักฐาน เขียน note ที่ตรวจสอบย้อนหลังได้ และเปลี่ยนสถานะเมื่อหลักฐานครบ หากเป็นงาน reception หรือ owner ให้ส่งต่อพร้อม invoice code\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าสับสน invoice ค่าเรียนกับ invoice subscription software",
            "id": "## Mencocokkan bukti MoovPass\n\nPelajaran ini untuk akuntan. Menu sengaja kecil: Invoices dan Subscription. Jangan memakai Dashboard kosong sebagai jalan pintas; pekerjaan akuntansi dimulai dari dokumen, bukti, status invoice, dan penanggung jawab approval.\n\n### Fokus layar\n\nIdentifikasi jenis invoice, pembayar, siswa atau tenant, nominal, bukti, permintaan VAT, status, dan siapa yang menyetujui langkah berikutnya.\n\n### Alur kerja\n\nBandingkan record sistem dengan bukti, tinggalkan catatan audit, dan ubah status hanya saat sesuai kebijakan. Jika perlu reception atau owner, handoff dengan kode invoice.\n\n### Kesalahan yang dihindari\n\nJangan campur invoice biaya belajar dengan invoice subscription software.",
            "ms": "## Memadankan bukti MoovPass\n\nPelajaran ini untuk akauntan. Menu sengaja kecil: Invoices dan Subscription. Jangan gunakan Dashboard kosong sebagai jalan pintas; kerja akaun bermula daripada dokumen, bukti, status invois dan pemilik approval.\n\n### Fokus skrin\n\nKenal pasti jenis invois, pembayar, pelajar atau tenant, jumlah, bukti, permintaan VAT, status dan pelulus langkah seterusnya.\n\n### Aliran kerja\n\nBandingkan rekod sistem dengan bukti, tinggalkan nota audit dan ubah status hanya apabila mematuhi polisi. Jika perlu reception atau owner, handoff dengan kod invois.\n\n### Kesilapan yang dielakkan\n\nJangan campur invois yuran pembelajaran dengan invois subscription software."
          },
          "practicePath": "/admin/invoices?type=moovpass",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar praktik",
            "ms": "Buka skrin latihan"
          },
          "durationSec": 330
        },
        {
          "slug": "zone-invoice-scope",
          "title": {
            "vi": "Phạm vi chi nhánh và khu",
            "en": "Branch and zone invoice scope",
            "zh": "分校与 zone 的发票范围",
            "th": "ขอบเขต invoice ตามสาขาและ zone",
            "id": "Scope invoice cabang dan zone",
            "ms": "Skop invois cawangan dan zone"
          },
          "content": {
            "vi": "## Phạm vi chi nhánh và khu\nVới chủ trung tâm/chủ tổ hợp, invoice có thể thuộc chi nhánh hoặc khu khác nhau. kế toán cần lọc đúng phạm vi để không nhầm tiền của cơ sở này sang cơ sở khác, nhất là khi bank kế thừa khi chưa cài riêng đưa tiền về chủ chuỗi.\n### Màn hình cần đọc\nTrên Hoá đơn, dùng bộ lọc đơn vị vận hành/chi nhánh/khu nếu có, kiểm tài khoản nhận tiền và người xử lý ban đầu. Một invoice gắn khu phải quay lại được khu đó trong báo cáo.\n### Quy trình thao tác\nKhi báo cáo cuối ngày, nhóm invoice theo trạng thái và khu. Invoice đang chờ chứng từ, đang chờ VAT hoặc disputed cần danh sách riêng để owner thấy điểm nghẽn.\n### Lỗi cần tránh\nĐừng xuất một bảng tổng không có nguồn. Tổng tiền đúng nhưng thiếu khu thì vận hành vẫn không đối soát được.",
            "en": "## Branch and zone invoice scope\n\nThis lesson is for the accountant role. The menu is intentionally small: Invoices and Subscription. Do not use a blank Dashboard as a workaround; accounting work starts from documents, evidence, invoice status, and approval responsibility.\n\n### Screen focus\n\nUse the named screen to identify the invoice type, payer, student or tenant, amount, evidence, VAT request, status, and the person who can approve the next step.\n\n### Operating workflow\n\nCompare system records with submitted proof, leave a traceable note, and move the invoice only when the evidence matches the policy. When the issue belongs to reception or owner, hand off with the invoice code.\n\n### Mistake to avoid\n\nDo not mix tuition invoices with software subscription invoices. They answer different questions and involve different approvers.",
            "zh": "## 分校与 zone 的发票范围\n\n本课面向财务会计。菜单故意很小：Invoices 和 Subscription。不要使用空 Dashboard 作为替代；会计工作从单据、凭证、发票状态和审批责任开始。\n\n### 页面重点\n\n确认发票类型、付款方、学员或 tenant、金额、凭证、VAT 请求、状态和下一步审批人。\n\n### 操作流程\n\n用系统记录对照凭证，留下可追踪备注，只有证据符合政策时才推进状态。需要前台或负责人处理时，带上 invoice code 转交。\n\n### 避免的错误\n\n不要混淆学费发票和软件套餐发票。两者问题不同，审批人也不同。",
            "th": "## ขอบเขต invoice ตามสาขาและ zone\n\nบทเรียนนี้สำหรับบัญชี เมนูมีเจตนาให้เล็ก: Invoices และ Subscription อย่าใช้ Dashboard ที่ว่างเป็นทางลัด งานบัญชีเริ่มจากเอกสาร หลักฐาน สถานะ invoice และผู้อนุมัติ\n\n### จุดอ่านหน้าจอ\n\nตรวจประเภท invoice ผู้จ่าย นักเรียนหรือ tenant ยอดเงิน หลักฐาน คำขอ VAT สถานะ และผู้อนุมัติขั้นต่อไป\n\n### ขั้นตอนทำงาน\n\nเทียบข้อมูลในระบบกับหลักฐาน เขียน note ที่ตรวจสอบย้อนหลังได้ และเปลี่ยนสถานะเมื่อหลักฐานครบ หากเป็นงาน reception หรือ owner ให้ส่งต่อพร้อม invoice code\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าสับสน invoice ค่าเรียนกับ invoice subscription software",
            "id": "## Scope invoice cabang dan zone\n\nPelajaran ini untuk akuntan. Menu sengaja kecil: Invoices dan Subscription. Jangan memakai Dashboard kosong sebagai jalan pintas; pekerjaan akuntansi dimulai dari dokumen, bukti, status invoice, dan penanggung jawab approval.\n\n### Fokus layar\n\nIdentifikasi jenis invoice, pembayar, siswa atau tenant, nominal, bukti, permintaan VAT, status, dan siapa yang menyetujui langkah berikutnya.\n\n### Alur kerja\n\nBandingkan record sistem dengan bukti, tinggalkan catatan audit, dan ubah status hanya saat sesuai kebijakan. Jika perlu reception atau owner, handoff dengan kode invoice.\n\n### Kesalahan yang dihindari\n\nJangan campur invoice biaya belajar dengan invoice subscription software.",
            "ms": "## Skop invois cawangan dan zone\n\nPelajaran ini untuk akauntan. Menu sengaja kecil: Invoices dan Subscription. Jangan gunakan Dashboard kosong sebagai jalan pintas; kerja akaun bermula daripada dokumen, bukti, status invois dan pemilik approval.\n\n### Fokus skrin\n\nKenal pasti jenis invois, pembayar, pelajar atau tenant, jumlah, bukti, permintaan VAT, status dan pelulus langkah seterusnya.\n\n### Aliran kerja\n\nBandingkan rekod sistem dengan bukti, tinggalkan nota audit dan ubah status hanya apabila mematuhi polisi. Jika perlu reception atau owner, handoff dengan kod invois.\n\n### Kesilapan yang dielakkan\n\nJangan campur invois yuran pembelajaran dengan invois subscription software."
          },
          "practicePath": "/admin/invoices?scope=branch",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar praktik",
            "ms": "Buka skrin latihan"
          },
          "durationSec": 330
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "ACCOUNTANT_MENU có Dashboard không?",
              "en": "ACCOUNTANT_MENU co Dashboard khong?",
              "zh": "会计课程：ACCOUNTANT_MENU co Dashboard khong?",
              "th": "บทเรียนบัญชี: ACCOUNTANT_MENU co Dashboard khong?",
              "id": "Materi akuntan: ACCOUNTANT_MENU co Dashboard khong?",
              "ms": "Bahan akauntan: ACCOUNTANT_MENU co Dashboard khong?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Có dashboard KPI đầy đủ",
                  "en": "Co dashboard KPI day du",
                  "zh": "会计课程：Co dashboard KPI day du",
                  "th": "บทเรียนบัญชี: Co dashboard KPI day du",
                  "id": "Materi akuntan: Co dashboard KPI day du",
                  "ms": "Bahan akauntan: Co dashboard KPI day du"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Không, cố ý chỉ có Invoices và Subscription",
                  "en": "Khong, co y chi co Invoices va Subscription",
                  "zh": "会计课程：Khong, co y chi co Invoices va Subscription",
                  "th": "บทเรียนบัญชี: Khong, co y chi co Invoices va Subscription",
                  "id": "Materi akuntan: Khong, co y chi co Invoices va Subscription",
                  "ms": "Bahan akauntan: Khong, co y chi co Invoices va Subscription"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Chỉ có Tenant Map",
                  "en": "Chi co Tenant Map",
                  "zh": "会计课程：Chi co Tenant Map",
                  "th": "บทเรียนบัญชี: Chi co Tenant Map",
                  "id": "Materi akuntan: Chi co Tenant Map",
                  "ms": "Bahan akauntan: Chi co Tenant Map"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Chỉ có Recruitment",
                  "en": "Chi co Recruitment",
                  "zh": "会计课程：Chi co Recruitment",
                  "th": "บทเรียนบัญชี: Chi co Recruitment",
                  "id": "Materi akuntan: Chi co Recruitment",
                  "ms": "Bahan akauntan: Chi co Recruitment"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Dashboard không phù hợp vì KPI admin không render cho kế toán.",
              "en": "Dashboard khong phu hop vi KPI admin khong render cho ke toan.",
              "zh": "会计课程：Dashboard khong phu hop vi KPI admin khong render cho ke toan.",
              "th": "บทเรียนบัญชี: Dashboard khong phu hop vi KPI admin khong render cho ke toan.",
              "id": "Materi akuntan: Dashboard khong phu hop vi KPI admin khong render cho ke toan.",
              "ms": "Bahan akauntan: Dashboard khong phu hop vi KPI admin khong render cho ke toan."
            }
          },
          {
            "question": {
              "vi": "Hóa đơn học phí thường gắn với gì?",
              "en": "Hoa don hoc phi thuong gan voi gi?",
              "zh": "会计课程：Hoa don hoc phi thuong gan voi gi?",
              "th": "บทเรียนบัญชี: Hoa don hoc phi thuong gan voi gi?",
              "id": "Materi akuntan: Hoa don hoc phi thuong gan voi gi?",
              "ms": "Bahan akauntan: Hoa don hoc phi thuong gan voi gi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Ứng viên tuyển dụng",
                  "en": "Ung vien tuyen dung",
                  "zh": "会计课程：Ung vien tuyen dung",
                  "th": "บทเรียนบัญชี: Ung vien tuyen dung",
                  "id": "Materi akuntan: Ung vien tuyen dung",
                  "ms": "Bahan akauntan: Ung vien tuyen dung"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Học viên, đăng ký, MoovPass hoặc lớp/gói học",
                  "en": "Hoc vien, dang ky, MoovPass hoac lop/goi hoc",
                  "zh": "会计课程：Hoc vien, dang ky, MoovPass hoac lop/goi hoc",
                  "th": "บทเรียนบัญชี: Hoc vien, dang ky, MoovPass hoac lop/goi hoc",
                  "id": "Materi akuntan: Hoc vien, dang ky, MoovPass hoac lop/goi hoc",
                  "ms": "Bahan akauntan: Hoc vien, dang ky, MoovPass hoac lop/goi hoc"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tenant Map marker",
                  "en": "Tenant Map marker item",
                  "zh": "会计课程：Tenant Map marker item",
                  "th": "บทเรียนบัญชี: Tenant Map marker item",
                  "id": "Materi akuntan: Tenant Map marker item",
                  "ms": "Bahan akauntan: Tenant Map marker item"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Lead Ads token",
                  "en": "Lead Ads token item",
                  "zh": "会计课程：Lead Ads token item",
                  "th": "บทเรียนบัญชี: Lead Ads token item",
                  "id": "Materi akuntan: Lead Ads token item",
                  "ms": "Bahan akauntan: Lead Ads token item"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Hóa đơn học phí xuất phát từ giao dịch học tập.",
              "en": "Hoa don hoc phi xuat phat tu giao dich hoc tap.",
              "zh": "会计课程：Hoa don hoc phi xuat phat tu giao dich hoc tap.",
              "th": "บทเรียนบัญชี: Hoa don hoc phi xuat phat tu giao dich hoc tap.",
              "id": "Materi akuntan: Hoa don hoc phi xuat phat tu giao dich hoc tap.",
              "ms": "Bahan akauntan: Hoa don hoc phi xuat phat tu giao dich hoc tap."
            }
          },
          {
            "question": {
              "vi": "Khi nhận chứng từ từ lễ tân, kế toán cần làm gì?",
              "en": "Khi nhan chung tu tu le tan, ke toan can lam gi?",
              "zh": "会计课程：Khi nhan chung tu tu le tan, ke toan can lam gi?",
              "th": "บทเรียนบัญชี: Khi nhan chung tu tu le tan, ke toan can lam gi?",
              "id": "Materi akuntan: Khi nhan chung tu tu le tan, ke toan can lam gi?",
              "ms": "Bahan akauntan: Khi nhan chung tu tu le tan, ke toan can lam gi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tin ngay mọi ảnh chat",
                  "en": "Tin ngay moi anh chat",
                  "zh": "会计课程：Tin ngay moi anh chat",
                  "th": "บทเรียนบัญชี: Tin ngay moi anh chat",
                  "id": "Materi akuntan: Tin ngay moi anh chat",
                  "ms": "Bahan akauntan: Tin ngay moi anh chat"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Đối chiếu invoice, số tiền, người trả và bằng chứng trước khi đổi trạng thái",
                  "en": "Doi chieu invoice, so tien, nguoi tra va bang chung truoc khi doi trang thai",
                  "zh": "会计课程：Doi chieu invoice, so tien, nguoi tra va bang chung truoc khi doi trang thai",
                  "th": "บทเรียนบัญชี: Doi chieu invoice, so tien, nguoi tra va bang chung truoc khi doi trang thai",
                  "id": "Materi akuntan: Doi chieu invoice, so tien, nguoi tra va bang chung truoc khi doi trang thai",
                  "ms": "Bahan akauntan: Doi chieu invoice, so tien, nguoi tra va bang chung truoc khi doi trang thai"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tạo lớp học",
                  "en": "Tạo lớp học",
                  "zh": "Tạo lớp học",
                  "th": "Tạo lớp học",
                  "id": "Tạo lớp học",
                  "ms": "Tạo lớp học"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Xóa đăng ký",
                  "en": "Xóa đăng ký",
                  "zh": "Xóa đăng ký",
                  "th": "Xóa đăng ký",
                  "id": "Xóa đăng ký",
                  "ms": "Xóa đăng ký"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Đối chiếu giúp tránh cấp quyền hoặc ghi nhận doanh thu sai.",
              "en": "Doi chieu giup tranh cap quyen hoac ghi nhan doanh thu sai.",
              "zh": "会计课程：Doi chieu giup tranh cap quyen hoac ghi nhan doanh thu sai.",
              "th": "บทเรียนบัญชี: Doi chieu giup tranh cap quyen hoac ghi nhan doanh thu sai.",
              "id": "Materi akuntan: Doi chieu giup tranh cap quyen hoac ghi nhan doanh thu sai.",
              "ms": "Bahan akauntan: Doi chieu giup tranh cap quyen hoac ghi nhan doanh thu sai."
            }
          },
          {
            "question": {
              "vi": "Invoice theo zone cần chú ý gì?",
              "en": "Invoice theo zone can chu y gi?",
              "zh": "会计课程：Invoice theo zone can chu y gi?",
              "th": "บทเรียนบัญชี: Invoice theo zone can chu y gi?",
              "id": "Materi akuntan: Invoice theo zone can chu y gi?",
              "ms": "Bahan akauntan: Invoice theo zone can chu y gi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Màu banner",
                  "en": "Màu banner",
                  "zh": "Màu banner",
                  "th": "Màu banner",
                  "id": "Màu banner",
                  "ms": "Màu banner"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Phạm vi chi nhánh/zone và tài khoản nhận tiền",
                  "en": "Pham vi chi nhanh/zone va tai khoan nhan tien",
                  "zh": "会计课程：Pham vi chi nhanh/zone va tai khoan nhan tien",
                  "th": "บทเรียนบัญชี: Pham vi chi nhanh/zone va tai khoan nhan tien",
                  "id": "Materi akuntan: Pham vi chi nhanh/zone va tai khoan nhan tien",
                  "ms": "Bahan akauntan: Pham vi chi nhanh/zone va tai khoan nhan tien"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tên bài blog",
                  "en": "Ten bai blog",
                  "zh": "会计课程：Ten bai blog",
                  "th": "บทเรียนบัญชี: Ten bai blog",
                  "id": "Materi akuntan: Ten bai blog",
                  "ms": "Bahan akauntan: Ten bai blog"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Số câu quiz",
                  "en": "Số câu quiz",
                  "zh": "Số câu quiz",
                  "th": "Số câu quiz",
                  "id": "Số câu quiz",
                  "ms": "Số câu quiz"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Zone ảnh hưởng đối soát dòng tiền.",
              "en": "Zone anh huong doi soat dong tien.",
              "zh": "会计课程：Zone anh huong doi soat dong tien.",
              "th": "บทเรียนบัญชี: Zone anh huong doi soat dong tien.",
              "id": "Materi akuntan: Zone anh huong doi soat dong tien.",
              "ms": "Bahan akauntan: Zone anh huong doi soat dong tien."
            }
          },
          {
            "question": {
              "vi": "Khi phụ huynh yêu cầu VAT invoice, cần lưu gì?",
              "en": "Khi phu huynh yeu cau VAT invoice, can luu gi?",
              "zh": "会计课程：Khi phu huynh yeu cau VAT invoice, can luu gi?",
              "th": "บทเรียนบัญชี: Khi phu huynh yeu cau VAT invoice, can luu gi?",
              "id": "Materi akuntan: Khi phu huynh yeu cau VAT invoice, can luu gi?",
              "ms": "Bahan akauntan: Khi phu huynh yeu cau VAT invoice, can luu gi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mật khẩu sales",
                  "en": "Mat khau sales",
                  "zh": "会计课程：Mat khau sales",
                  "th": "บทเรียนบัญชี: Mat khau sales",
                  "id": "Materi akuntan: Mat khau sales",
                  "ms": "Bahan akauntan: Mat khau sales"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Thông tin pháp nhân, mã số thuế, email nhận và invoice liên quan",
                  "en": "Thong tin phap nhan, ma so thue, email nhan va invoice lien quan",
                  "zh": "会计课程：Thong tin phap nhan, ma so thue, email nhan va invoice lien quan",
                  "th": "บทเรียนบัญชี: Thong tin phap nhan, ma so thue, email nhan va invoice lien quan",
                  "id": "Materi akuntan: Thong tin phap nhan, ma so thue, email nhan va invoice lien quan",
                  "ms": "Bahan akauntan: Thong tin phap nhan, ma so thue, email nhan va invoice lien quan"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ảnh Tenant Map",
                  "en": "Anh Tenant Map",
                  "zh": "会计课程：Anh Tenant Map",
                  "th": "บทเรียนบัญชี: Anh Tenant Map",
                  "id": "Materi akuntan: Anh Tenant Map",
                  "ms": "Bahan akauntan: Anh Tenant Map"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Stage lead",
                  "en": "Stage lead",
                  "zh": "Stage lead",
                  "th": "Stage lead",
                  "id": "Stage lead",
                  "ms": "Stage lead"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "VAT cần đủ thông tin chứng từ.",
              "en": "VAT can du thong tin chung tu.",
              "zh": "会计课程：VAT can du thong tin chung tu.",
              "th": "บทเรียนบัญชี: VAT can du thong tin chung tu.",
              "id": "Materi akuntan: VAT can du thong tin chung tu.",
              "ms": "Bahan akauntan: VAT can du thong tin chung tu."
            }
          },
          {
            "question": {
              "vi": "Kế toán không nên làm gì trên invoice học phí?",
              "en": "Ke toan khong nen lam gi tren invoice hoc phi?",
              "zh": "会计课程：Ke toan khong nen lam gi tren invoice hoc phi?",
              "th": "บทเรียนบัญชี: Ke toan khong nen lam gi tren invoice hoc phi?",
              "id": "Materi akuntan: Ke toan khong nen lam gi tren invoice hoc phi?",
              "ms": "Bahan akauntan: Ke toan khong nen lam gi tren invoice hoc phi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Kiểm số tiền",
                  "en": "Kiem so tien",
                  "zh": "会计课程：Kiem so tien",
                  "th": "บทเรียนบัญชี: Kiem so tien",
                  "id": "Materi akuntan: Kiem so tien",
                  "ms": "Bahan akauntan: Kiem so tien"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự hứa chính sách học thuật hoặc lịch lớp",
                  "en": "Tu hua chinh sach hoc thuat hoac lich lop",
                  "zh": "会计课程：Tu hua chinh sach hoc thuat hoac lich lop",
                  "th": "บทเรียนบัญชี: Tu hua chinh sach hoc thuat hoac lich lop",
                  "id": "Materi akuntan: Tu hua chinh sach hoc thuat hoac lich lop",
                  "ms": "Bahan akauntan: Tu hua chinh sach hoc thuat hoac lich lop"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Kiểm chứng từ",
                  "en": "Kiem chung tu",
                  "zh": "会计课程：Kiem chung tu",
                  "th": "บทเรียนบัญชี: Kiem chung tu",
                  "id": "Materi akuntan: Kiem chung tu",
                  "ms": "Bahan akauntan: Kiem chung tu"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ghi note",
                  "en": "Ghi note",
                  "zh": "Ghi note",
                  "th": "Ghi note",
                  "id": "Ghi note",
                  "ms": "Ghi note"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Học thuật không thuộc phạm vi kế toán.",
              "en": "Hoc thuat khong thuoc pham vi ke toan.",
              "zh": "会计课程：Hoc thuat khong thuoc pham vi ke toan.",
              "th": "บทเรียนบัญชี: Hoc thuat khong thuoc pham vi ke toan.",
              "id": "Materi akuntan: Hoc thuat khong thuoc pham vi ke toan.",
              "ms": "Bahan akauntan: Hoc thuat khong thuoc pham vi ke toan."
            }
          }
        ]
      }
    },
    {
      "slug": "subscription-vat",
      "title": {
        "vi": "Gói cước và hóa đơn VAT",
        "en": "Subscription and VAT invoices",
        "zh": "Subscription 与 VAT 发票",
        "th": "invoice subscription และ VAT",
        "id": "Invoice subscription dan VAT",
        "ms": "Invois subscription dan VAT"
      },
      "lessons": [
        {
          "slug": "subscription-history",
          "title": {
            "vi": "Lịch sử mua gói",
            "en": "Subscription purchase history",
            "zh": "Subscription 购买历史",
            "th": "ประวัติการซื้อ subscription",
            "id": "Riwayat pembelian subscription",
            "ms": "Sejarah pembelian subscription"
          },
          "content": {
            "vi": "## Lịch sử mua gói\nSubscription là bề mặt gói cước phần mềm, không phải học phí. Kế toán dùng màn này để đọc gói hiện tại, lịch sử mua, trạng thái thanh toán và chứng từ liên quan đến phần mềm MoovPark.\n### Màn hình cần đọc\nTrong Subscription, kiểm plan, kỳ hạn, số tiền, trạng thái invoice và người yêu cầu. Nếu đơn vị vận hành là chủ tổ hợp được cấp phát, đọc policy trước khi yêu cầu thanh toán như chủ trung tâm.\n### Quy trình thao tác\nKhi owner hỏi chi phí nền tảng, trả lời bằng dữ liệu subscription, không trộn với doanh thu học phí. Nếu có promo hoặc điều chỉnh, ghi rõ nguồn chính sách.\n### Lỗi cần tránh\nĐừng gửi phụ huynh vào màn Subscription. Đây là chứng từ giữa đơn vị vận hành và nền tảng.",
            "en": "## Subscription purchase history\n\nThis lesson is for the accountant role. The menu is intentionally small: Invoices and Subscription. Do not use a blank Dashboard as a workaround; accounting work starts from documents, evidence, invoice status, and approval responsibility.\n\n### Screen focus\n\nUse the named screen to identify the invoice type, payer, student or tenant, amount, evidence, VAT request, status, and the person who can approve the next step.\n\n### Operating workflow\n\nCompare system records with submitted proof, leave a traceable note, and move the invoice only when the evidence matches the policy. When the issue belongs to reception or owner, hand off with the invoice code.\n\n### Mistake to avoid\n\nDo not mix tuition invoices with software subscription invoices. They answer different questions and involve different approvers.",
            "zh": "## Subscription 购买历史\n\n本课面向财务会计。菜单故意很小：Invoices 和 Subscription。不要使用空 Dashboard 作为替代；会计工作从单据、凭证、发票状态和审批责任开始。\n\n### 页面重点\n\n确认发票类型、付款方、学员或 tenant、金额、凭证、VAT 请求、状态和下一步审批人。\n\n### 操作流程\n\n用系统记录对照凭证，留下可追踪备注，只有证据符合政策时才推进状态。需要前台或负责人处理时，带上 invoice code 转交。\n\n### 避免的错误\n\n不要混淆学费发票和软件套餐发票。两者问题不同，审批人也不同。",
            "th": "## ประวัติการซื้อ subscription\n\nบทเรียนนี้สำหรับบัญชี เมนูมีเจตนาให้เล็ก: Invoices และ Subscription อย่าใช้ Dashboard ที่ว่างเป็นทางลัด งานบัญชีเริ่มจากเอกสาร หลักฐาน สถานะ invoice และผู้อนุมัติ\n\n### จุดอ่านหน้าจอ\n\nตรวจประเภท invoice ผู้จ่าย นักเรียนหรือ tenant ยอดเงิน หลักฐาน คำขอ VAT สถานะ และผู้อนุมัติขั้นต่อไป\n\n### ขั้นตอนทำงาน\n\nเทียบข้อมูลในระบบกับหลักฐาน เขียน note ที่ตรวจสอบย้อนหลังได้ และเปลี่ยนสถานะเมื่อหลักฐานครบ หากเป็นงาน reception หรือ owner ให้ส่งต่อพร้อม invoice code\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าสับสน invoice ค่าเรียนกับ invoice subscription software",
            "id": "## Riwayat pembelian subscription\n\nPelajaran ini untuk akuntan. Menu sengaja kecil: Invoices dan Subscription. Jangan memakai Dashboard kosong sebagai jalan pintas; pekerjaan akuntansi dimulai dari dokumen, bukti, status invoice, dan penanggung jawab approval.\n\n### Fokus layar\n\nIdentifikasi jenis invoice, pembayar, siswa atau tenant, nominal, bukti, permintaan VAT, status, dan siapa yang menyetujui langkah berikutnya.\n\n### Alur kerja\n\nBandingkan record sistem dengan bukti, tinggalkan catatan audit, dan ubah status hanya saat sesuai kebijakan. Jika perlu reception atau owner, handoff dengan kode invoice.\n\n### Kesalahan yang dihindari\n\nJangan campur invoice biaya belajar dengan invoice subscription software.",
            "ms": "## Sejarah pembelian subscription\n\nPelajaran ini untuk akauntan. Menu sengaja kecil: Invoices dan Subscription. Jangan gunakan Dashboard kosong sebagai jalan pintas; kerja akaun bermula daripada dokumen, bukti, status invois dan pemilik approval.\n\n### Fokus skrin\n\nKenal pasti jenis invois, pembayar, pelajar atau tenant, jumlah, bukti, permintaan VAT, status dan pelulus langkah seterusnya.\n\n### Aliran kerja\n\nBandingkan rekod sistem dengan bukti, tinggalkan nota audit dan ubah status hanya apabila mematuhi polisi. Jika perlu reception atau owner, handoff dengan kod invois.\n\n### Kesilapan yang dielakkan\n\nJangan campur invois yuran pembelajaran dengan invois subscription software."
          },
          "practicePath": "/admin/subscription?tab=history",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar praktik",
            "ms": "Buka skrin latihan"
          },
          "durationSec": 330
        },
        {
          "slug": "vat-request-in-app",
          "title": {
            "vi": "Yêu cầu xuất VAT trong app",
            "en": "VAT request in app",
            "zh": "在 app 中申请 VAT",
            "th": "คำขอ VAT ใน app",
            "id": "Permintaan VAT di app",
            "ms": "Permintaan VAT dalam app"
          },
          "content": {
            "vi": "## Yêu cầu xuất VAT trong app\nYêu cầu VAT cần thông tin pháp nhân chính xác: tên công ty, mã số thuế, địa chỉ, email nhận và invoice liên quan. Thiếu một trường có thể làm chứng từ bị trả lại.\n### Màn hình cần đọc\nTrong tab VAT hoặc vùng invoice info, kiểm thông tin công ty và trạng thái yêu cầu. Nếu dữ liệu khác hồ sơ pháp nhân chính thức, yêu cầu owner cập nhật trước khi gửi.\n### Quy trình thao tác\nSau khi gửi yêu cầu, ghi note thời điểm, người gửi và invoice. Khi nhận phản hồi, cập nhật trạng thái để owner không hỏi lại nhiều kênh.\n### Lỗi cần tránh\nĐừng tự sửa mã số thuế theo trí nhớ hoặc ảnh mờ. VAT cần dữ liệu chính xác.",
            "en": "## VAT request in app\n\nThis lesson is for the accountant role. The menu is intentionally small: Invoices and Subscription. Do not use a blank Dashboard as a workaround; accounting work starts from documents, evidence, invoice status, and approval responsibility.\n\n### Screen focus\n\nUse the named screen to identify the invoice type, payer, student or tenant, amount, evidence, VAT request, status, and the person who can approve the next step.\n\n### Operating workflow\n\nCompare system records with submitted proof, leave a traceable note, and move the invoice only when the evidence matches the policy. When the issue belongs to reception or owner, hand off with the invoice code.\n\n### Mistake to avoid\n\nDo not mix tuition invoices with software subscription invoices. They answer different questions and involve different approvers.",
            "zh": "## 在 app 中申请 VAT\n\n本课面向财务会计。菜单故意很小：Invoices 和 Subscription。不要使用空 Dashboard 作为替代；会计工作从单据、凭证、发票状态和审批责任开始。\n\n### 页面重点\n\n确认发票类型、付款方、学员或 tenant、金额、凭证、VAT 请求、状态和下一步审批人。\n\n### 操作流程\n\n用系统记录对照凭证，留下可追踪备注，只有证据符合政策时才推进状态。需要前台或负责人处理时，带上 invoice code 转交。\n\n### 避免的错误\n\n不要混淆学费发票和软件套餐发票。两者问题不同，审批人也不同。",
            "th": "## คำขอ VAT ใน app\n\nบทเรียนนี้สำหรับบัญชี เมนูมีเจตนาให้เล็ก: Invoices และ Subscription อย่าใช้ Dashboard ที่ว่างเป็นทางลัด งานบัญชีเริ่มจากเอกสาร หลักฐาน สถานะ invoice และผู้อนุมัติ\n\n### จุดอ่านหน้าจอ\n\nตรวจประเภท invoice ผู้จ่าย นักเรียนหรือ tenant ยอดเงิน หลักฐาน คำขอ VAT สถานะ และผู้อนุมัติขั้นต่อไป\n\n### ขั้นตอนทำงาน\n\nเทียบข้อมูลในระบบกับหลักฐาน เขียน note ที่ตรวจสอบย้อนหลังได้ และเปลี่ยนสถานะเมื่อหลักฐานครบ หากเป็นงาน reception หรือ owner ให้ส่งต่อพร้อม invoice code\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าสับสน invoice ค่าเรียนกับ invoice subscription software",
            "id": "## Permintaan VAT di app\n\nPelajaran ini untuk akuntan. Menu sengaja kecil: Invoices dan Subscription. Jangan memakai Dashboard kosong sebagai jalan pintas; pekerjaan akuntansi dimulai dari dokumen, bukti, status invoice, dan penanggung jawab approval.\n\n### Fokus layar\n\nIdentifikasi jenis invoice, pembayar, siswa atau tenant, nominal, bukti, permintaan VAT, status, dan siapa yang menyetujui langkah berikutnya.\n\n### Alur kerja\n\nBandingkan record sistem dengan bukti, tinggalkan catatan audit, dan ubah status hanya saat sesuai kebijakan. Jika perlu reception atau owner, handoff dengan kode invoice.\n\n### Kesalahan yang dihindari\n\nJangan campur invoice biaya belajar dengan invoice subscription software.",
            "ms": "## Permintaan VAT dalam app\n\nPelajaran ini untuk akauntan. Menu sengaja kecil: Invoices dan Subscription. Jangan gunakan Dashboard kosong sebagai jalan pintas; kerja akaun bermula daripada dokumen, bukti, status invois dan pemilik approval.\n\n### Fokus skrin\n\nKenal pasti jenis invois, pembayar, pelajar atau tenant, jumlah, bukti, permintaan VAT, status dan pelulus langkah seterusnya.\n\n### Aliran kerja\n\nBandingkan rekod sistem dengan bukti, tinggalkan nota audit dan ubah status hanya apabila mematuhi polisi. Jika perlu reception atau owner, handoff dengan kod invois.\n\n### Kesilapan yang dielakkan\n\nJangan campur invois yuran pembelajaran dengan invois subscription software."
          },
          "practicePath": "/admin/subscription?tab=vat",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar praktik",
            "ms": "Buka skrin latihan"
          },
          "durationSec": 330
        },
        {
          "slug": "tuition-vs-subscription",
          "title": {
            "vi": "Không trộn học phí với subscription",
            "en": "Do not mix tuition and subscription",
            "zh": "不要混淆学费与 subscription",
            "th": "อย่าปนค่าเรียนกับ subscription",
            "id": "Jangan mencampur biaya belajar dan subscription",
            "ms": "Jangan campur yuran dan subscription"
          },
          "content": {
            "vi": "## Không trộn học phí với subscription\nHai loại invoice trả lời hai câu hỏi khác nhau. Học phí trả lời phụ huynh đã đóng tiền học chưa. Subscription trả lời đơn vị vận hành đã trả phí nền tảng hoặc yêu cầu VAT phần mềm chưa. Kế toán phải tách ngay từ đầu.\n### Màn hình cần đọc\nKhi nhận câu hỏi, hỏi lại đối tượng: phụ huynh/học viên hay owner/chủ chuỗi. Nếu là phụ huynh, quay về Hoá đơn học phí. Nếu là owner hỏi gói, mở Subscription.\n### Quy trình thao tác\nTrong báo cáo, đặt tiêu đề rõ: tuition invoice, MoovPass invoice, subscription invoice. Cùng chữ invoice nhưng quy trình, người duyệt và cách trả lời khác nhau.\n### Lỗi cần tránh\nĐừng copy mẫu email subscription để trả lời phụ huynh. Nó dùng sai ngôn ngữ và làm khách hoang mang.",
            "en": "## Do not mix tuition and subscription\n\nThis lesson is for the accountant role. The menu is intentionally small: Invoices and Subscription. Do not use a blank Dashboard as a workaround; accounting work starts from documents, evidence, invoice status, and approval responsibility.\n\n### Screen focus\n\nUse the named screen to identify the invoice type, payer, student or tenant, amount, evidence, VAT request, status, and the person who can approve the next step.\n\n### Operating workflow\n\nCompare system records with submitted proof, leave a traceable note, and move the invoice only when the evidence matches the policy. When the issue belongs to reception or owner, hand off with the invoice code.\n\n### Mistake to avoid\n\nDo not mix tuition invoices with software subscription invoices. They answer different questions and involve different approvers.",
            "zh": "## 不要混淆学费与 subscription\n\n本课面向财务会计。菜单故意很小：Invoices 和 Subscription。不要使用空 Dashboard 作为替代；会计工作从单据、凭证、发票状态和审批责任开始。\n\n### 页面重点\n\n确认发票类型、付款方、学员或 tenant、金额、凭证、VAT 请求、状态和下一步审批人。\n\n### 操作流程\n\n用系统记录对照凭证，留下可追踪备注，只有证据符合政策时才推进状态。需要前台或负责人处理时，带上 invoice code 转交。\n\n### 避免的错误\n\n不要混淆学费发票和软件套餐发票。两者问题不同，审批人也不同。",
            "th": "## อย่าปนค่าเรียนกับ subscription\n\nบทเรียนนี้สำหรับบัญชี เมนูมีเจตนาให้เล็ก: Invoices และ Subscription อย่าใช้ Dashboard ที่ว่างเป็นทางลัด งานบัญชีเริ่มจากเอกสาร หลักฐาน สถานะ invoice และผู้อนุมัติ\n\n### จุดอ่านหน้าจอ\n\nตรวจประเภท invoice ผู้จ่าย นักเรียนหรือ tenant ยอดเงิน หลักฐาน คำขอ VAT สถานะ และผู้อนุมัติขั้นต่อไป\n\n### ขั้นตอนทำงาน\n\nเทียบข้อมูลในระบบกับหลักฐาน เขียน note ที่ตรวจสอบย้อนหลังได้ และเปลี่ยนสถานะเมื่อหลักฐานครบ หากเป็นงาน reception หรือ owner ให้ส่งต่อพร้อม invoice code\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าสับสน invoice ค่าเรียนกับ invoice subscription software",
            "id": "## Jangan mencampur biaya belajar dan subscription\n\nPelajaran ini untuk akuntan. Menu sengaja kecil: Invoices dan Subscription. Jangan memakai Dashboard kosong sebagai jalan pintas; pekerjaan akuntansi dimulai dari dokumen, bukti, status invoice, dan penanggung jawab approval.\n\n### Fokus layar\n\nIdentifikasi jenis invoice, pembayar, siswa atau tenant, nominal, bukti, permintaan VAT, status, dan siapa yang menyetujui langkah berikutnya.\n\n### Alur kerja\n\nBandingkan record sistem dengan bukti, tinggalkan catatan audit, dan ubah status hanya saat sesuai kebijakan. Jika perlu reception atau owner, handoff dengan kode invoice.\n\n### Kesalahan yang dihindari\n\nJangan campur invoice biaya belajar dengan invoice subscription software.",
            "ms": "## Jangan campur yuran dan subscription\n\nPelajaran ini untuk akauntan. Menu sengaja kecil: Invoices dan Subscription. Jangan gunakan Dashboard kosong sebagai jalan pintas; kerja akaun bermula daripada dokumen, bukti, status invois dan pemilik approval.\n\n### Fokus skrin\n\nKenal pasti jenis invois, pembayar, pelajar atau tenant, jumlah, bukti, permintaan VAT, status dan pelulus langkah seterusnya.\n\n### Aliran kerja\n\nBandingkan rekod sistem dengan bukti, tinggalkan nota audit dan ubah status hanya apabila mematuhi polisi. Jika perlu reception atau owner, handoff dengan kod invois.\n\n### Kesilapan yang dielakkan\n\nJangan campur invois yuran pembelajaran dengan invois subscription software."
          },
          "practicePath": "/admin/subscription?compare=invoices",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar praktik",
            "ms": "Buka skrin latihan"
          },
          "durationSec": 330
        },
        {
          "slug": "subscription-approval-handoff",
          "title": {
            "vi": "Bàn giao quyết định gói cước",
            "en": "Subscription approval handoff",
            "zh": "Subscription 审批交接",
            "th": "การส่งต่ออนุมัติ subscription",
            "id": "Handoff persetujuan subscription",
            "ms": "Handoff kelulusan subscription"
          },
          "content": {
            "vi": "## Bàn giao quyết định gói cước\nKế toán kiểm chứng từ, VAT và lịch sử thanh toán, nhưng không phải lúc nào cũng là người quyết định mua, đổi hoặc dừng gói. Quyết định chính sách thường thuộc owner hoặc quản trị chủ chuỗi.\n### Màn hình cần đọc\nKhi có yêu cầu đổi gói, ghi rõ gói hiện tại, gói muốn đổi, lý do, chi phí, ngày hiệu lực và invoice liên quan. Sau đó chuyển owner duyệt trước khi thao tác tài chính.\n### Quy trình thao tác\nNếu yêu cầu hợp lệ, cập nhật trạng thái và lưu dấu vết. Nếu bị từ chối, ghi lý do để sales/admin không tiếp tục hứa tính năng chưa được mua.\n### Lỗi cần tránh\nĐừng duyệt thay owner chỉ vì thông tin đã đủ. Đủ chứng từ không đồng nghĩa đủ thẩm quyền.",
            "en": "## Subscription approval handoff\n\nThis lesson is for the accountant role. The menu is intentionally small: Invoices and Subscription. Do not use a blank Dashboard as a workaround; accounting work starts from documents, evidence, invoice status, and approval responsibility.\n\n### Screen focus\n\nUse the named screen to identify the invoice type, payer, student or tenant, amount, evidence, VAT request, status, and the person who can approve the next step.\n\n### Operating workflow\n\nCompare system records with submitted proof, leave a traceable note, and move the invoice only when the evidence matches the policy. When the issue belongs to reception or owner, hand off with the invoice code.\n\n### Mistake to avoid\n\nDo not mix tuition invoices with software subscription invoices. They answer different questions and involve different approvers.",
            "zh": "## Subscription 审批交接\n\n本课面向财务会计。菜单故意很小：Invoices 和 Subscription。不要使用空 Dashboard 作为替代；会计工作从单据、凭证、发票状态和审批责任开始。\n\n### 页面重点\n\n确认发票类型、付款方、学员或 tenant、金额、凭证、VAT 请求、状态和下一步审批人。\n\n### 操作流程\n\n用系统记录对照凭证，留下可追踪备注，只有证据符合政策时才推进状态。需要前台或负责人处理时，带上 invoice code 转交。\n\n### 避免的错误\n\n不要混淆学费发票和软件套餐发票。两者问题不同，审批人也不同。",
            "th": "## การส่งต่ออนุมัติ subscription\n\nบทเรียนนี้สำหรับบัญชี เมนูมีเจตนาให้เล็ก: Invoices และ Subscription อย่าใช้ Dashboard ที่ว่างเป็นทางลัด งานบัญชีเริ่มจากเอกสาร หลักฐาน สถานะ invoice และผู้อนุมัติ\n\n### จุดอ่านหน้าจอ\n\nตรวจประเภท invoice ผู้จ่าย นักเรียนหรือ tenant ยอดเงิน หลักฐาน คำขอ VAT สถานะ และผู้อนุมัติขั้นต่อไป\n\n### ขั้นตอนทำงาน\n\nเทียบข้อมูลในระบบกับหลักฐาน เขียน note ที่ตรวจสอบย้อนหลังได้ และเปลี่ยนสถานะเมื่อหลักฐานครบ หากเป็นงาน reception หรือ owner ให้ส่งต่อพร้อม invoice code\n\n### ข้อผิดพลาดที่ต้องเลี่ยง\n\nอย่าสับสน invoice ค่าเรียนกับ invoice subscription software",
            "id": "## Handoff persetujuan subscription\n\nPelajaran ini untuk akuntan. Menu sengaja kecil: Invoices dan Subscription. Jangan memakai Dashboard kosong sebagai jalan pintas; pekerjaan akuntansi dimulai dari dokumen, bukti, status invoice, dan penanggung jawab approval.\n\n### Fokus layar\n\nIdentifikasi jenis invoice, pembayar, siswa atau tenant, nominal, bukti, permintaan VAT, status, dan siapa yang menyetujui langkah berikutnya.\n\n### Alur kerja\n\nBandingkan record sistem dengan bukti, tinggalkan catatan audit, dan ubah status hanya saat sesuai kebijakan. Jika perlu reception atau owner, handoff dengan kode invoice.\n\n### Kesalahan yang dihindari\n\nJangan campur invoice biaya belajar dengan invoice subscription software.",
            "ms": "## Handoff kelulusan subscription\n\nPelajaran ini untuk akauntan. Menu sengaja kecil: Invoices dan Subscription. Jangan gunakan Dashboard kosong sebagai jalan pintas; kerja akaun bermula daripada dokumen, bukti, status invois dan pemilik approval.\n\n### Fokus skrin\n\nKenal pasti jenis invois, pembayar, pelajar atau tenant, jumlah, bukti, permintaan VAT, status dan pelulus langkah seterusnya.\n\n### Aliran kerja\n\nBandingkan rekod sistem dengan bukti, tinggalkan nota audit dan ubah status hanya apabila mematuhi polisi. Jika perlu reception atau owner, handoff dengan kod invois.\n\n### Kesilapan yang dielakkan\n\nJangan campur invois yuran pembelajaran dengan invois subscription software."
          },
          "practicePath": "/admin/subscription?tab=approval",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open practice screen",
            "zh": "打开练习页面",
            "th": "เปิดหน้าฝึกปฏิบัติ",
            "id": "Buka layar praktik",
            "ms": "Buka skrin latihan"
          },
          "durationSec": 330
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Subscription invoice khác học phí ở điểm nào?",
              "en": "Subscription invoice khac hoc phi o diem nao?",
              "zh": "会计课程：Subscription invoice khac hoc phi o diem nao?",
              "th": "บทเรียนบัญชี: Subscription invoice khac hoc phi o diem nao?",
              "id": "Materi akuntan: Subscription invoice khac hoc phi o diem nao?",
              "ms": "Bahan akauntan: Subscription invoice khac hoc phi o diem nao?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Nó gắn bài tập học viên",
                  "en": "No gan bai tap hoc vien",
                  "zh": "会计课程：No gan bai tap hoc vien",
                  "th": "บทเรียนบัญชี: No gan bai tap hoc vien",
                  "id": "Materi akuntan: No gan bai tap hoc vien",
                  "ms": "Bahan akauntan: No gan bai tap hoc vien"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Nó gắn với gói phần mềm của tenant/root",
                  "en": "No gan voi goi phan mem cua tenant/root",
                  "zh": "会计课程：No gan voi goi phan mem cua tenant/root",
                  "th": "บทเรียนบัญชี: No gan voi goi phan mem cua tenant/root",
                  "id": "Materi akuntan: No gan voi goi phan mem cua tenant/root",
                  "ms": "Bahan akauntan: No gan voi goi phan mem cua tenant/root"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Nó là lịch phỏng vấn",
                  "en": "No la lich phong van",
                  "zh": "会计课程：No la lich phong van",
                  "th": "บทเรียนบัญชี: No la lich phong van",
                  "id": "Materi akuntan: No la lich phong van",
                  "ms": "Bahan akauntan: No la lich phong van"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Nó là check-in cổng",
                  "en": "No la check-in cong",
                  "zh": "会计课程：No la check-in cong",
                  "th": "บทเรียนบัญชี: No la check-in cong",
                  "id": "Materi akuntan: No la check-in cong",
                  "ms": "Bahan akauntan: No la check-in cong"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Subscription là chi phí dùng nền tảng, không phải khoản học của học viên.",
              "en": "Subscription la chi phi dung nen tang, khong phai khoan hoc cua hoc vien.",
              "zh": "会计课程：Subscription la chi phi dung nen tang, khong phai khoan hoc cua hoc vien.",
              "th": "บทเรียนบัญชี: Subscription la chi phi dung nen tang, khong phai khoan hoc cua hoc vien.",
              "id": "Materi akuntan: Subscription la chi phi dung nen tang, khong phai khoan hoc cua hoc vien.",
              "ms": "Bahan akauntan: Subscription la chi phi dung nen tang, khong phai khoan hoc cua hoc vien."
            }
          },
          {
            "question": {
              "vi": "Màn Subscription dùng để xem gì?",
              "en": "Man Subscription dung de xem gi?",
              "zh": "会计课程：Man Subscription dung de xem gi?",
              "th": "บทเรียนบัญชี: Man Subscription dung de xem gi?",
              "id": "Materi akuntan: Man Subscription dung de xem gi?",
              "ms": "Bahan akauntan: Man Subscription dung de xem gi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Pipeline lead",
                  "en": "Pipeline lead item",
                  "zh": "会计课程：Pipeline lead item",
                  "th": "บทเรียนบัญชี: Pipeline lead item",
                  "id": "Materi akuntan: Pipeline lead item",
                  "ms": "Bahan akauntan: Pipeline lead item"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Gói hiện tại, lịch sử mua gói và yêu cầu xuất hóa đơn VAT",
                  "en": "Goi hien tai, lich su mua goi va yeu cau xuat hoa don VAT",
                  "zh": "会计课程：Goi hien tai, lich su mua goi va yeu cau xuat hoa don VAT",
                  "th": "บทเรียนบัญชี: Goi hien tai, lich su mua goi va yeu cau xuat hoa don VAT",
                  "id": "Materi akuntan: Goi hien tai, lich su mua goi va yeu cau xuat hoa don VAT",
                  "ms": "Bahan akauntan: Goi hien tai, lich su mua goi va yeu cau xuat hoa don VAT"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Danh sách lớp",
                  "en": "Danh sach lop",
                  "zh": "会计课程：Danh sach lop",
                  "th": "บทเรียนบัญชี: Danh sach lop",
                  "id": "Materi akuntan: Danh sach lop",
                  "ms": "Bahan akauntan: Danh sach lop"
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
              "vi": "Subscription là bề mặt gói cước.",
              "en": "Subscription la be mat goi cuoc.",
              "zh": "会计课程：Subscription la be mat goi cuoc.",
              "th": "บทเรียนบัญชี: Subscription la be mat goi cuoc.",
              "id": "Materi akuntan: Subscription la be mat goi cuoc.",
              "ms": "Bahan akauntan: Subscription la be mat goi cuoc."
            }
          },
          {
            "question": {
              "vi": "Ai thường duyệt quyết định mua/đổi gói?",
              "en": "Ai thuong duyet quyet dinh mua/doi goi?",
              "zh": "会计课程：Ai thuong duyet quyet dinh mua/doi goi?",
              "th": "บทเรียนบัญชี: Ai thuong duyet quyet dinh mua/doi goi?",
              "id": "Materi akuntan: Ai thuong duyet quyet dinh mua/doi goi?",
              "ms": "Bahan akauntan: Ai thuong duyet quyet dinh mua/doi goi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gate scanner",
                  "en": "Gate scanner item",
                  "zh": "会计课程：Gate scanner item",
                  "th": "บทเรียนบัญชี: Gate scanner item",
                  "id": "Materi akuntan: Gate scanner item",
                  "ms": "Bahan akauntan: Gate scanner item"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Owner/root có quyền tài chính, kế toán kiểm chứng từ và VAT",
                  "en": "Owner/root co quyen tai chinh, ke toan kiem chung tu va VAT",
                  "zh": "会计课程：Owner/root co quyen tai chinh, ke toan kiem chung tu va VAT",
                  "th": "บทเรียนบัญชี: Owner/root co quyen tai chinh, ke toan kiem chung tu va VAT",
                  "id": "Materi akuntan: Owner/root co quyen tai chinh, ke toan kiem chung tu va VAT",
                  "ms": "Bahan akauntan: Owner/root co quyen tai chinh, ke toan kiem chung tu va VAT"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Phụ huynh",
                  "en": "Phụ huynh",
                  "zh": "Phụ huynh",
                  "th": "Phụ huynh",
                  "id": "Phụ huynh",
                  "ms": "Phụ huynh"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ứng viên",
                  "en": "Ứng viên",
                  "zh": "Ứng viên",
                  "th": "Ứng viên",
                  "id": "Ứng viên",
                  "ms": "Ứng viên"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Kế toán xử lý chứng từ nhưng không tự quyết mọi chính sách mua gói.",
              "en": "Ke toan xu ly chung tu nhung khong tu quyet moi chinh sach mua goi.",
              "zh": "会计课程：Ke toan xu ly chung tu nhung khong tu quyet moi chinh sach mua goi.",
              "th": "บทเรียนบัญชี: Ke toan xu ly chung tu nhung khong tu quyet moi chinh sach mua goi.",
              "id": "Materi akuntan: Ke toan xu ly chung tu nhung khong tu quyet moi chinh sach mua goi.",
              "ms": "Bahan akauntan: Ke toan xu ly chung tu nhung khong tu quyet moi chinh sach mua goi."
            }
          },
          {
            "question": {
              "vi": "Khi invoice subscription pending VAT, nên làm gì?",
              "en": "Khi invoice subscription pending VAT, nen lam gi?",
              "zh": "会计课程：Khi invoice subscription pending VAT, nen lam gi?",
              "th": "บทเรียนบัญชี: Khi invoice subscription pending VAT, nen lam gi?",
              "id": "Materi akuntan: Khi invoice subscription pending VAT, nen lam gi?",
              "ms": "Bahan akauntan: Khi invoice subscription pending VAT, nen lam gi?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tạo lead mới",
                  "en": "Tao lead moi",
                  "zh": "会计课程：Tao lead moi",
                  "th": "บทเรียนบัญชี: Tao lead moi",
                  "id": "Materi akuntan: Tao lead moi",
                  "ms": "Bahan akauntan: Tao lead moi"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Kiểm thông tin công ty và trạng thái yêu cầu trong app",
                  "en": "Kiem thong tin cong ty va trang thai yeu cau trong app",
                  "zh": "会计课程：Kiem thong tin cong ty va trang thai yeu cau trong app",
                  "th": "บทเรียนบัญชี: Kiem thong tin cong ty va trang thai yeu cau trong app",
                  "id": "Materi akuntan: Kiem thong tin cong ty va trang thai yeu cau trong app",
                  "ms": "Bahan akauntan: Kiem thong tin cong ty va trang thai yeu cau trong app"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Đổi lịch học",
                  "en": "Doi lich hoc",
                  "zh": "会计课程：Doi lich hoc",
                  "th": "บทเรียนบัญชี: Doi lich hoc",
                  "id": "Materi akuntan: Doi lich hoc",
                  "ms": "Bahan akauntan: Doi lich hoc"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Gửi thông báo lớp",
                  "en": "Gui thong bao lop",
                  "zh": "会计课程：Gui thong bao lop",
                  "th": "บทเรียนบัญชี: Gui thong bao lop",
                  "id": "Materi akuntan: Gui thong bao lop",
                  "ms": "Bahan akauntan: Gui thong bao lop"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "VAT cần thông tin pháp nhân rõ.",
              "en": "VAT can thong tin phap nhan ro.",
              "zh": "会计课程：VAT can thong tin phap nhan ro.",
              "th": "บทเรียนบัญชี: VAT can thong tin phap nhan ro.",
              "id": "Materi akuntan: VAT can thong tin phap nhan ro.",
              "ms": "Bahan akauntan: VAT can thong tin phap nhan ro."
            }
          },
          {
            "question": {
              "vi": "Vì sao không dùng một mẫu trả lời cho cả hai loại invoice?",
              "en": "Vi sao khong dung mot mau tra loi cho ca hai loai invoice?",
              "zh": "会计课程：Vi sao khong dung mot mau tra loi cho ca hai loai invoice?",
              "th": "บทเรียนบัญชี: Vi sao khong dung mot mau tra loi cho ca hai loai invoice?",
              "id": "Materi akuntan: Vi sao khong dung mot mau tra loi cho ca hai loai invoice?",
              "ms": "Bahan akauntan: Vi sao khong dung mot mau tra loi cho ca hai loai invoice?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Vì hệ thống không có email",
                  "en": "Vi he thong khong co email",
                  "zh": "会计课程：Vi he thong khong co email",
                  "th": "บทเรียนบัญชี: Vi he thong khong co email",
                  "id": "Materi akuntan: Vi he thong khong co email",
                  "ms": "Bahan akauntan: Vi he thong khong co email"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Vì phụ huynh và owner hỏi hai vấn đề khác nhau",
                  "en": "Vi phu huynh va owner hoi hai van de khac nhau",
                  "zh": "会计课程：Vi phu huynh va owner hoi hai van de khac nhau",
                  "th": "บทเรียนบัญชี: Vi phu huynh va owner hoi hai van de khac nhau",
                  "id": "Materi akuntan: Vi phu huynh va owner hoi hai van de khac nhau",
                  "ms": "Bahan akauntan: Vi phu huynh va owner hoi hai van de khac nhau"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Vì invoice không có trạng thái",
                  "en": "Vi invoice khong co trang thai",
                  "zh": "会计课程：Vi invoice khong co trang thai",
                  "th": "บทเรียนบัญชี: Vi invoice khong co trang thai",
                  "id": "Materi akuntan: Vi invoice khong co trang thai",
                  "ms": "Bahan akauntan: Vi invoice khong co trang thai"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Vì kế toán không cần ghi note",
                  "en": "Vi ke toan khong can ghi note",
                  "zh": "会计课程：Vi ke toan khong can ghi note",
                  "th": "บทเรียนบัญชี: Vi ke toan khong can ghi note",
                  "id": "Materi akuntan: Vi ke toan khong can ghi note",
                  "ms": "Bahan akauntan: Vi ke toan khong can ghi note"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Ngôn ngữ học phí và subscription phải tách.",
              "en": "Ngon ngu hoc phi va subscription phai tach.",
              "zh": "会计课程：Ngon ngu hoc phi va subscription phai tach.",
              "th": "บทเรียนบัญชี: Ngon ngu hoc phi va subscription phai tach.",
              "id": "Materi akuntan: Ngon ngu hoc phi va subscription phai tach.",
              "ms": "Bahan akauntan: Ngon ngu hoc phi va subscription phai tach."
            }
          },
          {
            "question": {
              "vi": "Nếu cần escalade subscription policy, chuyển cho ai?",
              "en": "Neu can escalade subscription policy, chuyen cho ai?",
              "zh": "会计课程：Neu can escalade subscription policy, chuyen cho ai?",
              "th": "บทเรียนบัญชี: Neu can escalade subscription policy, chuyen cho ai?",
              "id": "Materi akuntan: Neu can escalade subscription policy, chuyen cho ai?",
              "ms": "Bahan akauntan: Neu can escalade subscription policy, chuyen cho ai?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Giáo viên lớp",
                  "en": "Giao vien lop",
                  "zh": "会计课程：Giao vien lop",
                  "th": "บทเรียนบัญชี: Giao vien lop",
                  "id": "Materi akuntan: Giao vien lop",
                  "ms": "Bahan akauntan: Giao vien lop"
                },
                "correct": false
              },
              {
                "key": "B",
                "text": {
                  "vi": "Owner hoặc người quản trị gói cước",
                  "en": "Owner hoac nguoi quan tri goi cuoc",
                  "zh": "会计课程：Owner hoac nguoi quan tri goi cuoc",
                  "th": "บทเรียนบัญชี: Owner hoac nguoi quan tri goi cuoc",
                  "id": "Materi akuntan: Owner hoac nguoi quan tri goi cuoc",
                  "ms": "Bahan akauntan: Owner hoac nguoi quan tri goi cuoc"
                },
                "correct": true
              },
              {
                "key": "C",
                "text": {
                  "vi": "Gate scanner",
                  "en": "Gate scanner item",
                  "zh": "会计课程：Gate scanner item",
                  "th": "บทเรียนบัญชี: Gate scanner item",
                  "id": "Materi akuntan: Gate scanner item",
                  "ms": "Bahan akauntan: Gate scanner item"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Ứng viên HR",
                  "en": "Ứng viên HR",
                  "zh": "Ứng viên HR",
                  "th": "Ứng viên HR",
                  "id": "Ứng viên HR",
                  "ms": "Ứng viên HR"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Chính sách gói thuộc owner/root.",
              "en": "Chinh sach goi thuoc owner/root.",
              "zh": "会计课程：Chinh sach goi thuoc owner/root.",
              "th": "บทเรียนบัญชี: Chinh sach goi thuoc owner/root.",
              "id": "Materi akuntan: Chinh sach goi thuoc owner/root.",
              "ms": "Bahan akauntan: Chinh sach goi thuoc owner/root."
            }
          }
        ]
      }
    }
  ]
};
