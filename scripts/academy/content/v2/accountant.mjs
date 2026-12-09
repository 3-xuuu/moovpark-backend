export default {
  "role": "ACCOUNTANT",
  "slug": "moovpark-for-accountant",
  "coverImageUrl": "https://storage.googleapis.com/moovpark-media/web/academy-banners/accounting-finance.webp",
  "accessMode": "ROLE_LOCKED",
  "level": "BEGINNER",
  "sortOrder": 70,
  "title": {
    "vi": "Kế toán vận hành thu tiền, hóa đơn và bảng lương",
    "en": "Collection, invoice, and payroll operations",
    "zh": "催收、发票和工资的会计",
    "th": "การบัญชีสําหรับการเก็บเงิน ใบแจ้งหนี้ และเงินเดือน",
    "id": "Akuntansi untuk penagihan, faktur, dan penggajian",
    "ms": "Perakaunan untuk kutipan, invois dan gaji",
    "fr": "Comptabilité des recouvrements, factures et paies",
    "es": "Contabilidad de cobros, facturas y nóminas"
  },
  "summary": {
    "vi": "Đối chiếu khoản phải thu, giao dịch, VAT và payroll đúng phạm vi.",
    "en": "Reconcile receivables, transactions, VAT, and payroll within permission.",
    "zh": "将应收账款、交易、 VAT 和工资对账到合适的区间。",
    "th": "กระทบยอดลูกหนี้ ธุรกรรม VAT และเงินเดือนให้อยู่ในช่วงที่เหมาะสม",
    "id": "Sesuaikan piutang, transaksi, VAT , dan penggajian ke kisaran yang tepat.",
    "ms": "Selaraskan hak terima, transaksi, VAT dan gaji kepada julat yang betul.",
    "fr": "Conciliez les créances, transactions, VAT et paies dans la bonne fourchette.",
    "es": "Concilia las cuentas por cobrar, transacciones, VAT y nóminas en el rango adecuado."
  },
  "description": {
    "vi": "Khóa ACCOUNTANT tenant về Hub Thu tiền, hóa đơn/VAT, subscription, payroll root/chi nhánh và phiếu lương cá nhân; không trộn với SYSTEM_ACCOUNTANT.",
    "en": "Tenant ACCOUNTANT training for collection, invoices/VAT, subscription, root/branch payroll, and personal payslips without mixing SYSTEM_ACCOUNTANT duties.",
    "zh": "租户 ACCOUNTANT Hub催收、发票/VAT、订阅、根支/分支工资单及个人工资单;不得与 SYSTEM_ACCOUNTANT混用。",
    "th": "ผู้เช่าACCOUNTANT Hub Collections, ใบแจ้งหนี้/VAT, การสมัครสมาชิก, เงินเดือนราก/สาขา และสลิปเงินเดือนส่วนตัว;ห้ามผสมกับSYSTEM_ACCOUNTANT",
    "id": "Tenant ACCOUNTANT pada Koleksi Hub, faktur/VAT, langganan, penggajian root/branch, dan slip gaji pribadi; jangan bercampur dengan SYSTEM_ACCOUNTANT.",
    "ms": "Penyewa ACCOUNTANT pada Koleksi Hub, invois/VAT, langganan, gaji root/branch dan slip gaji peribadi; jangan campur dengan SYSTEM_ACCOUNTANT.",
    "fr": "Locataire ACCOUNTANT sur les collections Hub, les factures/VAT, les abonnements, la paie de la branche et les fiches de paie personnelles ; ne pas mélanger avec SYSTEM_ACCOUNTANT.",
    "es": "Inquilinos ACCOUNTANT en Hub Collections, facturas/VAT, suscripciones, nóminas raíz/sucursal y nóminas personales; no mezclar con SYSTEM_ACCOUNTANT."
  },
  "chapters": [
    {
      "slug": "accountant-receivables",
      "title": {
        "vi": "Phạm vi kế toán và khoản phải thu",
        "en": "Accounting scope and receivables",
        "zh": "会计范围与应收账款",
        "th": "ขอบเขตของการบัญชีและลูกหนี้",
        "id": "Ruang lingkup akuntansi dan piutang",
        "ms": "Skop perakaunan dan akaun belum terima",
        "fr": "Champ d’application de la comptabilité et des créances",
        "es": "Ámbito de la contabilidad y los cobrables"
      },
      "lessons": [
        {
          "slug": "accountant-receivables",
          "title": {
            "vi": "Phạm vi kế toán và khoản phải thu",
            "en": "Accounting scope and receivables",
            "zh": "会计范围与应收账款",
            "th": "ขอบเขตของการบัญชีและลูกหนี้",
            "id": "Ruang lingkup akuntansi dan piutang",
            "ms": "Skop perakaunan dan akaun belum terima",
            "fr": "Champ d’application de la comptabilité et des créances",
            "es": "Ámbito de la contabilidad y los cobrables"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Phạm vi kế toán và khoản phải thu\n\n### Đọc khoản phải thu đúng trạng thái\n\n#### Mục tiêu\n\nACCOUNTANT tenant bắt đầu ở nhóm Tài chính, không có dashboard nghiệp vụ riêng. Khoản phải thu là nơi theo dõi tuition charge theo học viên, phụ huynh, lớp, gói, hạn thanh toán và chi nhánh. Màn này giúp biết số tiền cần thu và mức độ ưu tiên, không phải nơi tự sửa học phí hay xác nhận tiền.\n\n#### Màn hình và dữ liệu\n\nĐọc các trạng thái DRAFT, DUE, PAID và CANCELLED. OVERDUE là khoản DUE đã quá hạn, không phải một trạng thái thanh toán mới. Phần tổng hợp cho biết số lượng và tổng tiền đến hạn, quá hạn, đã trả. Dấu pendingProof và pendingIntent cho biết đang có bằng chứng chuyển khoản hoặc giao dịch online chờ xử lý.\n\n#### Quy trình thao tác\n\n- Chọn đúng chi nhánh nếu tài khoản root đang xem cả cây.\n- Lọc DUE và OVERDUE để ưu tiên đối chiếu.\n- Tìm theo học viên, phụ huynh hoặc thông tin khoản thu.\n- Kiểm tra pending proof/pending intent trước khi kết luận chưa trả.\n- Chuyển sang Giao dịch để xem lần thanh toán cụ thể.\n\n### Lỗi cần tránh\n\n- Không đổi một khoản thành PAID chỉ vì phụ huynh báo đã chuyển.",
            "en": "## Accounting scope and receivables\n\n### Read receivables by status\n\n#### Goal\n\nTenant ACCOUNTANT starts in Finance rather than a role dashboard. Receivables tracks tuition charges by learner, parent, class, plan, due date, and branch. It shows what should be collected but is not the place to edit tuition or confirm money.\n\n#### Screen and data\n\nRead DRAFT, DUE, PAID, and CANCELLED. OVERDUE means a DUE charge past its due date. Summary cards show due, overdue, and paid counts and totals. pendingProof and pendingIntent indicate manual evidence or an online attempt waiting for resolution.\n\n#### Operating workflow\n\n- Select the correct branch when root scope covers the tree.\n- Filter DUE and OVERDUE.\n- Search by learner, parent, or charge.\n- Check pending evidence before concluding unpaid.\n- Open Transactions for the payment attempt.\n\n#### Mistakes to avoid\n\nDo not mark a charge paid because a parent says money was sent. Do not treat an image as final proof or create a replacement charge before understanding the source record.",
            "zh": "## 会计与应收账款的范围\n\n### 正确状态读取应收账款\n\n#### 目标\n\n 租户ACCOUNTANT 从财务组开始，没有单独的业务仪表盘。应收账款是按学生、家长、班级、包裹、付款截止日期和分支机构跟踪学费收费的地方。此界面有助于了解应收取金额和优先级，不是自行确定学费或确认资金的地方。 \n\n#### 屏幕与数据\n\n请阅读 DRAFT、 DUE、 PAID 和 CANCELLED状态。 OVERDUE 是逾期 DUE ，不是新的付款状态。汇总显示应付金额及总金额、逾期和已支付金额。待处理的证明和待处理意图标志表示有待处理转账或在线交易的证据。 \n\n#### 操作流程\n\n- 如果根账户正在查看整个树，则选择正确的分支。 \n- 过滤 DUE 和 OVERDUE 以优先排序对账。 \n- 按学生、家长或收入信息搜索。 \n- 在得出未付款前，先检查待处理的证明/待处理意图。 \n- 切换到交易以查看特定付款。 \n\n### 要避免的错误\n\n- 不要因为父母报告了转账而将金额改为 PAID 。",
            "th": "## ขอบเขตของการบัญชีและลูกหนี้\n\n### อ่านลูกหนี้ในสถานะที่ถูกต้อง\n\n#### วัตถุประสงค์\n\nACCOUNTANTผู้เช่าเริ่มต้นในกลุ่มการเงิน โดยไม่มีแดชบอร์ดธุรกิจแยกต่างหากบัญชีลูกหนี้เป็นที่สําหรับติดตามค่าเล่าเรียนตามนักเรียน ผู้ปกครอง ชั้นเรียน แพ็กเกจ กําหนดเวลาชําระเงิน และสาขาหน้าจอนี้ช่วยให้ทราบจํานวนเงินที่ต้องเก็บและลําดับความสําคัญ ไม่ใช่ที่สําหรับกําหนดค่าเล่าเรียนหรือยืนยันเงินด้วยตัวเอง \n\n#### หน้าจอและข้อมูล\n\nอ่านสถานะ DRAFT, DUE, PAID และ CANCELLEDOVERDUEเป็นDUEค้างชําระ ไม่ใช่สถานะการชําระเงินใหม่การรวมข้อมูลจะแสดงจํานวนเงินและยอดรวมที่ค้างชําระ ค้างชําระ และที่ชําระเงินแล้วเครื่องหมาย <[> และ pending เจตนา แสดงว่ามีหลักฐานการโอนเงินหรือธุรกรรมออนไลน์ที่รอดําเนินการ \n\n#### กระบวนการปฏิบัติการ\n\n- เลือกสาขาที่ถูกต้องหากบัญชีรากกําลังดูต้นไม้ทั้งหมด \n- กรองDUEและOVERDUEเพื่อจัดลําดับความสําคัญของการกระทบยอด \n- ค้นหาข้อมูลนักเรียน ผู้ปกครอง หรือรายได้ \n- ตรวจสอบหลักฐานที่รอดําเนินการ/เจตนารอดําเนินการก่อนสรุปว่ายังไม่ได้ชําระเงิน \n- เปลี่ยนไปที่ ธุรกรรม เพื่อดูการชําระเงินเฉพาะ \n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\n- อย่าเปลี่ยนจํานวนเงินเป็นPAIDเพียงเพราะผู้ปกครองได้แจ้งการโอนแล้ว",
            "id": "## Ruang lingkup akuntansi dan piutang\n\n### Baca piutang dalam status yang benar\n\n#### Tujuan\n\nACCOUNTANT penyewa memulai di grup Keuangan, tanpa dasbor bisnis terpisah. Piutang adalah tempat untuk melacak biaya kuliah berdasarkan mahasiswa, orang tua, kelas, paket, batas waktu pembayaran, dan cabang. Layar ini membantu mengetahui jumlah yang harus dikumpulkan dan prioritasnya, bukan tempat untuk mengatur biaya kuliah atau mengonfirmasi uang sendiri. \n\n#### Layar dan data\n\nBaca status DRAFT, DUE, PAID , dan CANCELLED. OVERDUE adalah DUE yang tertunda, bukan status pembayaran baru. Agregasi menunjukkan jumlah dan total jumlah yang harus dibayar, terlambat, dan dibayarkan. Tanda pendingProof dan pendingIntent menunjukkan bahwa ada bukti transfer tertunda atau transaksi online. \n\n#### Proses Operasi\n\n- Pilih cabang yang benar jika akun akar melihat seluruh pohon. \n- Saring DUE dan OVERDUE untuk memprioritaskan rekonsiliasi. \n- Cari berdasarkan informasi siswa, orang tua, atau pendapatan. \n- Periksa bukti yang tertunda/niat yang tertunda sebelum menyimpulkan bahwa belum dibayar. \n- Beralih ke Transaksi untuk melihat pembayaran tertentu. \n\n### Kesalahan yang harus dihindari\n\n- Jangan mengubah jumlah ke PAID hanya karena orang tua telah melaporkan transfer.",
            "ms": "## Skop perakaunan dan penerimaan\n\n### Baca akaun belum terima dalam status yang betul\n\n#### Objektif\n\nACCOUNTANT penyewa bermula dalam kumpulan Kewangan, tanpa papan pemuka perniagaan yang berasingan. Akaun belum terima adalah tempat untuk menjejak caj yuran pengajian mengikut pelajar, ibu bapa, kelas, pakej, tarikh akhir pembayaran, dan cawangan. Skrin ini membantu mengetahui jumlah yang perlu dikutip dan keutamaan, bukan tempat untuk menetapkan yuran pengajian atau mengesahkan wang sendiri. \n\n#### Skrin dan data\n\nBaca status DRAFT, DUE, PAID , dan CANCELLED. OVERDUE adalah DUE tertunggak, bukan status pembayaran baru. Pengagregatan menunjukkan jumlah dan jumlah keseluruhan yang tertunggak, tertunggak, dan dibayar. Tanda pendingProof dan pendingIntent menunjukkan bahawa terdapat bukti pemindahan tertunda atau transaksi dalam talian. \n\n#### Proses Operasi\n\n- Pilih cabang yang betul jika akaun akar melihat keseluruhan pokok. \n- Tapis DUE dan OVERDUE untuk mengutamakan perdamaian. \n- Carian mengikut maklumat pelajar, ibu bapa, atau hasil. \n- Semak bukti tertunda/niat tertunda sebelum membuat kesimpulan bahawa ia belum dibayar. \n- Beralih ke Transaksi untuk melihat pembayaran tertentu. \n\n### Kesilapan yang perlu dielakkan\n\n- Jangan tukar jumlah ke dalam PAID hanya kerana ibu bapa telah melaporkan pemindahan tersebut.",
            "fr": "## Champ d’application de la comptabilité et des créances\n\n### Lire les créances dans le bon état\n\n#### Objectifs\n\nACCOUNTANT locataire commence dans le groupe Finance, sans tableau de bord professionnel distinct. Les comptes clients sont un espace pour suivre les frais de scolarité par étudiant, parent, classe, colis, date limite de paiement et agence. Cet écran permet de connaître le montant à collecter et la priorité, et non un endroit pour fixer les frais de scolarité ou vérifier l’argent vous-même. \n\n#### Écrans et données\n\nLisez les statuts DRAFT, DUE, PAID et CANCELLED. OVERDUE est un DUE en retard, pas un nouveau statut de paiement. L’agrégation indique le montant et le montant total dû, en retard et payé. Les signes PendentPreuve et Intention en attente indiquent qu’il existe une preuve d’un transfert en attente ou d’une transaction en ligne. \n\n#### Processus d’opération\n\n- Sélectionner la bonne branche si le compte racine voit l’ensemble de l’arbre. \n- Filtrer DUE et OVERDUE pour prioriser la réconciliation. \n- Recherche par étudiant, parent ou informations sur le revenu. \n- Vérifier la preuve en attente/l’intention avant de conclure qu’elle n’a pas été payée. \n- Passer à Transactions pour voir un paiement spécifique. \n\n### Erreurs à éviter\n\n- Ne pas changer un montant en PAID simplement parce que le parent a déclaré le transfert.",
            "es": "## Alcance de la contabilidad y los cobrables\n\n### Lee los cuentas por cobrar en el estado correcto\n\n#### Objetivos\n\nACCOUNTANT inquilino comienza en el grupo de Finanzas, sin un panel de control empresarial separado. Cuentas por cobrar es un lugar para registrar los cargos de matrícula por estudiante, padre, clase, paquete, fecha límite de pago y sucursal. Esta pantalla ayuda a saber la cantidad a cobrar y la prioridad, no es un lugar para fijar las tasas de matrícula o confirmar el dinero por tu cuenta. \n\n#### Pantallas y datos\n\nLee los estados de DRAFT, DUE, PAID y CANCELLED. OVERDUE es un DUE atrasado, no un nuevo estado de pago. La agregación indica la cantidad y el importe total adeudado, vencido y pagado. Los signos de Prueba pendiente e Intención Pendiente indican que hay prueba de una transferencia pendiente o transacción en línea. \n\n#### Proceso de Operación\n\n- Seleccionar la rama correcta si la cuenta raíz está viendo todo el árbol. \n- Filtrar DUE y OVERDUE para priorizar la conciliación. \n- Buscar por información de estudiante, padre o ingresos. \n- Comprobar la prueba pendiente/intención pendiente antes de concluir que no se ha pagado. \n- Cambiar a Transacciones para ver un pago específico. \n\n### Errores que evitar\n\n- No cambies una cantidad a PAID solo porque el padre haya reportado la transferencia."
          },
          "practicePath": "/admin/receivables",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "打开练习界面",
            "th": "เปิดหน้าจอฝึกซ้อม",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 240
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "OVERDUE nghĩa là gì?",
              "en": "What does OVERDUE mean?",
              "zh": "OVERDUE 是什么意思？",
              "th": "OVERDUE หมายความว่าอย่างไร?",
              "id": "Apa arti OVERDUE?",
              "ms": "Apa maksud OVERDUE?",
              "fr": "Que signifie OVERDUE ?",
              "es": "¿Qué significa OVERDUE?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Khoản DUE đã quá hạn",
                  "en": "A DUE charge past its due date",
                  "zh": "逾期的 DUE",
                  "th": "DUEล่าช้า",
                  "id": "Terlambat DUE",
                  "ms": "Tangguh DUE",
                  "fr": "En retard DUE",
                  "es": "Retrasado DUE"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1: Khoản DUE đã quá hạn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 1: A DUE charge past its due date is permission-safe and preserves an auditable record.",
              "zh": "情景一：逾期 DUE 是处理并保持比较痕迹的正确方式。",
              "th": "สถานการณ์ที่ 1: การ DUE ล่าช้าเป็นวิธีที่ถูกต้องในการจัดการในระดับที่เหมาะสมและรักษาร่องรอยของการเปรียบเทียบไว้",
              "id": "Skenario 1: DUE yang sudah lama tertunda adalah cara yang tepat untuk menanganinya dengan skala yang tepat dan mempertahankan jejak perbandingan.",
              "ms": "Senario 1: Lewat DUE adalah cara yang betul untuk mengendalikannya dengan betul dan mengekalkan kesan perbandingan.",
              "fr": "Scénario 1 : Un DUE en retard est la bonne façon de gérer cela dans la bonne mesure et de garder les traces de comparaison.",
              "es": "Escenario 1: Que DUE atrasada sea la forma correcta de manejarlo en la medida adecuada y mantener las pistas de comparación."
            }
          },
          {
            "question": {
              "vi": "pendingProof cho biết gì?",
              "en": "What does pendingProof indicate?",
              "zh": "pendingProof 说了什么？",
              "th": "pendingProof เขียนว่าอย่างไร?",
              "id": "Apa yang tertulis di pendingProof?",
              "ms": "Apa kata pendingProof?",
              "fr": "Que dit Pending Proof ?",
              "es": "¿Qué dice Pending Proof?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Có bằng chứng chuyển khoản đang chờ xử lý",
                  "en": "Manual payment evidence is waiting",
                  "zh": "有待处理转移的证明",
                  "th": "มีหลักฐานการโอนที่รอดําเนินการ",
                  "id": "Memiliki bukti transfer yang tertunda",
                  "ms": "Ada bukti pemindahan tertunda",
                  "fr": "Avoir une preuve de transfert en cours",
                  "es": "Tener prueba de transferencia pendiente"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2: Có bằng chứng chuyển khoản đang chờ xử lý là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 2: Manual payment evidence is waiting is permission-safe and preserves an auditable record.",
              "zh": "情景二：有待处理转账的证据是处理范围和保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 2: การมีหลักฐานการโอนที่รอดําเนินการเป็นวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 2: Memiliki bukti transfer yang tertunda adalah cara yang tepat untuk menangani cakupan dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 2: Mempunyai bukti pemindahan tertunda adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 2 : Avoir une preuve d’un transfert en attente est la bonne façon de gérer la portée et de conserver la trace de rapprochement.",
              "es": "Escenario 2: Tener prueba de una transferencia pendiente es la forma correcta de gestionar el alcance y mantener la traza de conciliación."
            }
          },
          {
            "question": {
              "vi": "Muốn xem lần thanh toán cụ thể nên đi đâu?",
              "en": "Where are payment attempts inspected?",
              "zh": "想看看具体付款地点在哪里？",
              "th": "อยากรู้ว่าควรไปที่ไหนสําหรับการชําระเงินเฉพาะ?",
              "id": "Ingin tahu ke mana harus membayar pembayaran tertentu?",
              "ms": "Ingin tahu ke mana hendak pergi untuk pembayaran tertentu?",
              "fr": "Vous voulez savoir où aller pour un paiement précis ?",
              "es": "¿Quieres saber dónde acudir para un pago específico?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Giao dịch",
                  "en": "Transactions",
                  "zh": "贸易",
                  "th": "การค้า",
                  "id": "Perdagangan",
                  "ms": "Perdagangan",
                  "fr": "Commerce",
                  "es": "Comercio"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3: Giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 3: Transactions is permission-safe and preserves an auditable record.",
              "zh": "情景三：交易是处理区间和保持调和轨迹的正确方式。",
              "th": "สถานการณ์ที่ 3: การเทรดเป็นวิธีที่ถูกต้องในการจัดการช่วงราคาและรักษาเส้นทางการกระทบยอด",
              "id": "Skenario 3: Trading adalah cara yang tepat untuk menangani rentang dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 3: Perdagangan adalah cara yang betul untuk mengendalikan julat dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 3 : Le trading est la bonne façon de gérer la fourchette tout en conservant la piste de réconciliation.",
              "es": "Escenario 3: El trading es la forma correcta de manejar el rango y mantener la rastro de conciliación."
            }
          },
          {
            "question": {
              "vi": "Receivables dùng để làm gì?",
              "en": "What is Receivables for?",
              "zh": "应收账款是用来做什么的？",
              "th": "ลูกหนี้ใช้ทําอะไร?",
              "id": "Untuk apa Piutang digunakan?",
              "ms": "Untuk apa Akaun Belum Terima?",
              "fr": "À quoi servent les créances ?",
              "es": "¿Para qué se utilizan los cobrables?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Theo dõi nghĩa vụ thu và trạng thái",
                  "en": "Track collection obligations and status",
                  "zh": "轨道收集义务与现状",
                  "th": "ข้อผูกพันและสถานะการติดตามการเก็บรวบรวม",
                  "id": "Lacak kewajiban dan status pengumpulan",
                  "ms": "Jejak obligasi dan status pengumpulan",
                  "fr": "Obligations de recouvrement des pistes et statut",
                  "es": "Obligaciones y estado de la recaudación de vías"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4: Theo dõi nghĩa vụ thu và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 4: Track collection obligations and status is permission-safe and preserves an auditable record.",
              "zh": "情景四：跟踪收款义务和状态是处理范围和保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 4: การติดตามภาระหน้าที่และสถานะการเก็บเงินเป็นวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 4: Melacak kewajiban dan status pengumpulan adalah cara yang tepat untuk menangani cakupan dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 4: Menjejak kewajipan dan status pengumpulan adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 4 : Suivre les obligations de recouvrement et le statut est la bonne façon de gérer la portée et de conserver la trace de rapprochement.",
              "es": "Escenario 4: Hacer seguimiento de las obligaciones y el estado de la recolección es la forma correcta de gestionar el alcance y mantener el rastro de conciliación."
            }
          },
          {
            "question": {
              "vi": "Tài khoản root cần kiểm gì trước khi đọc số liệu?",
              "en": "What should root scope check first?",
              "zh": "根账户在读取指标前需要检查哪些内容？",
              "th": "บัญชี root ต้องตรวจสอบอะไรบ้างก่อนอ่านเมตริก?",
              "id": "Apa yang perlu diperiksa akun root sebelum membaca metrik?",
              "ms": "Apa yang perlu diperiksa oleh akaun root sebelum membaca metrik?",
              "fr": "Que doivent vérifier les comptes racines avant de lire les métriques ?",
              "es": "¿Qué deben comprobar las cuentas raíz antes de leer métricas?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chi nhánh đang chọn",
                  "en": "The selected branch",
                  "zh": "精选附属电台",
                  "th": "พันธมิตรที่คัดสรร",
                  "id": "Afiliasi Terpilih",
                  "ms": "Afiliasi Terpilih",
                  "fr": "Affiliés sélectionnés",
                  "es": "Afiliados seleccionados"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5: Chi nhánh đang chọn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 5: The selected branch is permission-safe and preserves an auditable record.",
              "zh": "情景五：分支选择的正确方式来处理范围并保持对账追踪。",
              "th": "สถานการณ์ที่ 5: สาขาเลือกวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 5: Cabang yang memilih cara yang tepat untuk menangani lingkup dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 5: Cawangan memilih cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 5 : La branche choisit est la bonne façon de gérer le périmètre et de conserver la trace de rapprochement.",
              "es": "Escenario 5: La sucursal que elige es la forma correcta de manejar el alcance y mantener la traza de conciliación."
            }
          },
          {
            "question": {
              "vi": "Phụ huynh báo đã chuyển tiền thì làm gì?",
              "en": "What follows a parent's payment claim?",
              "zh": "如果家长报告自己转账了，应该怎么办？",
              "th": "ผู้ปกครองควรทําอย่างไรหากแจ้งว่าได้โอนเงิน?",
              "id": "Apa yang harus dilakukan orang tua jika mereka melaporkan bahwa mereka telah mentransfer uang?",
              "ms": "Apa yang patut ibu bapa lakukan jika mereka melaporkan bahawa mereka telah memindahkan wang?",
              "fr": "Que doivent faire les parents s’ils déclarent avoir transféré de l’argent ?",
              "es": "¿Qué deben hacer los padres si informan que han transferido dinero?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đối chiếu giao dịch và sao kê",
                  "en": "Reconcile the transaction and bank statement",
                  "zh": "交易和报表的对账",
                  "th": "การกระทบยอดธุรกรรมและรายงาน",
                  "id": "Rekonsiliasi transaksi dan pernyataan",
                  "ms": "Penyelarasan transaksi dan penyata",
                  "fr": "Conciliation des transactions et des relevés",
                  "es": "Conciliación de transacciones y extractos"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6: Đối chiếu giao dịch và sao kê là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 6: Reconcile the transaction and bank statement is permission-safe and preserves an auditable record.",
              "zh": "情景六：对账交易和账单是处理范围和保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 6: การกระทบยอดธุรกรรมและรายการแจ้งยอดเป็นวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 6: Rekonsiliasi transaksi dan pernyataan adalah cara yang tepat untuk menangani cakupan dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 6: Menyelaraskan transaksi dan penyata adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 6 : Le rapprochement des transactions et des relevés est la bonne façon de gérer la portée et de conserver la trace de rapprochement.",
              "es": "Escenario 6: Conciliar transacciones y extractos es la forma correcta de gestionar el alcance y mantener la traza de conciliación."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-transactions",
      "title": {
        "vi": "Đối chiếu giao dịch và chuyển khoản tay",
        "en": "Transactions and manual transfers",
        "zh": "交易和手转账的对账",
        "th": "การกระทบยอดธุรกรรมและการโอนมือ",
        "id": "Rekonsiliasi transaksi dan transfer manual",
        "ms": "Penyelarasan transaksi dan pemindahan tangan",
        "fr": "Conciliation des transactions et des transferts de mains",
        "es": "Conciliación de transacciones y transferencias manuales"
      },
      "lessons": [
        {
          "slug": "accountant-transactions",
          "title": {
            "vi": "Đối chiếu giao dịch và chuyển khoản tay",
            "en": "Transactions and manual transfers",
            "zh": "交易和手转账的对账",
            "th": "การกระทบยอดธุรกรรมและการโอนมือ",
            "id": "Rekonsiliasi transaksi dan transfer manual",
            "ms": "Penyelarasan transaksi dan pemindahan tangan",
            "fr": "Conciliation des transactions et des transferts de mains",
            "es": "Conciliación de transacciones y transferencias manuales"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Đối chiếu giao dịch và chuyển khoản tay\n\n### Đọc giao dịch online và manual\n\n#### Mục tiêu\n\nHub Giao dịch hợp nhất các lần thanh toán online và chuyển khoản tay. ACCOUNTANT đọc loại ONLINE hoặc MANUAL, nguồn phát sinh, người trả, số tiền, phương thức, tham chiếu, chi nhánh và thời điểm để dựng lại chính xác điều đã xảy ra.\n\n#### Màn hình và dữ liệu\n\nTab Tất cả có các trạng thái PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED và REJECTED. Tab Chuyển khoản tay là hàng chờ ảnh bằng chứng. Route /admin/manual-payments chỉ còn phục vụ deep-link; khi quay và đào tạo nên đi từ tab trong /admin/transactions.\n\n#### Quy trình thao tác\n\n- Lọc loại và trạng thái giao dịch.\n- Mở đúng khoản gốc và mã tham chiếu.\n- Với online, chỉ SUCCEEDED mới thể hiện thành công.\n- Với manual, mở ảnh và đối chiếu sao kê, số tiền, tài khoản nhận, người gửi.\n- Xác nhận hoặc từ chối theo quyền; từ chối phải ghi lý do.\n\n### Lỗi cần tránh\n\n- PENDING không phải đã thu tiền.",
            "en": "## Transactions and manual transfers\n\n### Read online and manual transactions\n\n#### Goal\n\nTransactions combines online attempts and manual transfers. ACCOUNTANT reads kind, source, payer, amount, method, reference, branch, and time to reconstruct the payment accurately.\n\n#### Screen and data\n\nAll includes PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED, and REJECTED. Manual Transfer is the evidence queue. The old manual-payments route remains only as a deep link; training should enter through Transactions.\n\n#### Operating workflow\n\n- Filter kind and status.\n- Open the source charge and reference.\n- Treat only online SUCCEEDED as success.\n- For manual evidence, reconcile image, statement, amount, receiving account, and sender.\n- Confirm or reject only within permission and provide a rejection reason.\n\n#### Mistakes to avoid\n\nPENDING is not paid. An image can be forged, mismatched, or duplicate an online success. Never confirm manual evidence when the source was already paid through another channel.",
            "zh": "## 交易和手转账的对账\n\n### 在线阅读和手动交易\n\n#### 目标\n\n交易中心整合了在线支付和人工转账。 ACCOUNTANT 阅读 ONLINE 或 MANUAL类型、费用来源、付款方、金额、方法、参考、分支以及何时重建具体发生了什么。 \n\n#### 屏幕与数据\n\n“全部”标签页包含 PENDING、 SUCCEEDED、 FAILED、 EXPIRED、 CANCELLED 和 REJECTED状态。手部转移标签页是证明照片队列。路线 /admin/manual-payments 只服务深度连杆;旋转和训练时应从 /admin/transactions.标签页中操作  \n\n#### 操作流程\n\n- 筛选交易类型和状态。 \n- 打开正确的主码和参考码。 \n- 在线时，只有 SUCCEEDED 能取得成功。 \n- 手动打开照片，比较账单、金额、收件人账户、发件人。 \n- 根据权利确认或拒绝;拒绝必须说明理由。 \n\n### 要避免的错误\n\n- PENDING 没有收钱。",
            "th": "## การกระทบยอดธุรกรรมและการโอนเงินด้วยมือ\n\n### อ่านธุรกรรมออนไลน์และธุรกรรมด้วยตนเอง\n\n#### วัตถุประสงค์\n\nศูนย์ธุรกรรมรวมการชําระเงินออนไลน์และการโอนด้วยมือเข้าด้วยกัน ACCOUNTANT อ่านประเภทของ ONLINE หรือ MANUALแหล่งที่มาของการเกิดเหตุ ผู้จ่ายเงิน จํานวนเงิน วิธีการ อ้างอิง สาขา และเวลาที่จะสร้างสิ่งที่เกิดขึ้นขึ้นมาใหม่ \n\n#### หน้าจอและข้อมูล\n\nแท็บ All มีสถานะ PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED และ REJECTEDแท็บ Hand Transfer คือคิวรูปภาพพิสูจน์เส้นทาง /admin/manual-payments ให้บริการเฉพาะลิงก์ลึกเท่านั้น;เมื่อการหมุนและการฝึกควรไปจากแท็บใน /admin/transactions. \n\n#### กระบวนการปฏิบัติการ\n\n- กรองประเภทและสถานะของธุรกรรม \n- เปิด principal และรหัสอ้างอิงที่ถูกต้อง \n- ด้วยออนไลน์ มีเพียง SUCCEEDED เท่านั้นที่จะแสดงความสําเร็จได้ \n- สามารถเปิดรูปภาพและเปรียบเทียบรายการเดินบัญชี, จํานวนเงิน, บัญชีผู้รับ, ผู้ส่งด้วยตนเอง \n- ยืนยันหรือปฏิเสธตามสิทธิ์;การปฏิเสธต้องระบุเหตุผล \n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\n- PENDING ไม่ได้เก็บเงิน",
            "id": "## Rekonsiliasi transaksi dan transfer manual\n\n### Baca transaksi online dan manual\n\n#### Tujuan\n\nTransaction Hub mengonsolidasikan pembayaran online dan transfer manual. ACCOUNTANT membaca jenis ONLINE atau MANUAL, sumber keluarnya, pembayar, jumlah, metode, referensi, cabang, dan kapan harus merekonstruksi secara tepat apa yang terjadi. \n\n#### Layar dan data\n\nTab All memiliki status PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED , dan REJECTED. Tab Transfer Tangan adalah antrian foto bukti. Route /admin/manual-payments hanya melayani deep-link; saat spinning dan pelatihan harus beralih dari tab ke /admin/transactions. \n\n#### Proses Operasi\n\n- Filter jenis dan status transaksi. \n- Buka kode prinsipal dan referensi yang benar. \n- Dengan online, hanya SUCCEEDED yang bisa menunjukkan keberhasilan. \n- Dengan foto manual, terbuka, dan perbandingan tagihan, jumlah, akun penerima, pengirim. \n- Konfirmasi atau tolak sesuai hak; penolakan harus menyatakan alasannya. \n\n### Kesalahan yang harus dihindari\n\n- PENDING tidak mengumpulkan uang.",
            "ms": "## Penyelarasan transaksi dan pemindahan tangan\n\n### Baca transaksi dalam talian dan manual\n\n#### Objektif\n\nTransaction Hub menggabungkan pembayaran dalam talian dan pemindahan manual. ACCOUNTANT membaca jenis ONLINE atau MANUAL, sumber perbelanjaan, pembayar, jumlah, kaedah, rujukan, cawangan, dan bila untuk membina semula dengan tepat apa yang berlaku. \n\n#### Skrin dan data\n\nTab All mempunyai status PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED , dan REJECTED. Tab Hand Transfer ialah barisan foto bukti. Route /admin/manual-payments hanya melayani pautan dalam; apabila spinning dan latihan sepatutnya bermula dari tab di /admin/transactions. \n\n#### Proses Operasi\n\n- Tapis jenis transaksi dan status. \n- Buka kod prinsipal dan rujukan yang betul. \n- Dengan dalam talian, hanya SUCCEEDED boleh menunjukkan kejayaan. \n- Dengan foto manual terbuka dan perbandingan penyata, jumlah, akaun penerima, penghantar. \n- Sahkan atau tolak mengikut hak; penolakan mesti menyatakan sebabnya. \n\n### Kesilapan yang perlu dielakkan\n\n- PENDING tak kutip duit.",
            "fr": "## Réconciliation des transactions et des transferts manuels\n\n### Lire en ligne et lire les transactions manuelles\n\n#### Objectifs\n\nLe Transaction Hub regroupe les paiements en ligne et les virements manuels. ACCOUNTANT lire le type de ONLINE ou de MANUAL, la source de l’incident, le payeur, le montant, la méthode, la référence, la succursale, et quand reconstituer exactement ce qui s’est passé. \n\n#### Écrans et données\n\nL’onglet Tous affiche les statuts PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED et REJECTED. L’onglet Transfert de main est la file d’attente pour les photos de preuve. La route /admin/manual-payments ne sert que les liens profonds ; lors du tournage et de l’entraînement doivent partir de l’onglet dans /admin/transactions. \n\n#### Processus d’opération\n\n- Filtrer les types et statuts des transactions. \n- Ouvrir le bon principal et le code de référence. \n- Avec le mode en ligne, seuls SUCCEEDED peuvent démontrer le succès. \n- Avec manuel, photos ouvertes et comparaison des relevés, montants, comptes destinataires, expéditeurs. \n- Confirmer ou refuser selon le droit ; le refus doit en indiquer la raison. \n\n### Erreurs à éviter\n\n- PENDING n’a pas touché d’argent.",
            "es": "## Reconciliación de transacciones y transferencias manuales\n\n### Lee transacciones en línea y manualmente\n\n#### Objetivos\n\nEl Centro de Transacciones consolida pagos online y transferencias manuales. ACCOUNTANT leer el tipo de ONLINE o MANUAL, la fuente de la incurrencia, el pagador, la importancia, el método, la referencia, la sucursal y cuándo reconstruir exactamente qué ocurrió. \n\n#### Pantallas y datos\n\nLa pestaña Todos tiene estados PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED y REJECTED. La pestaña de Transferencia de Manos es la cola de fotos de prueba. La ruta /admin/manual-payments solo sirve para enlaces profundos; al girar y entrenar debe pasar de la pestaña en /admin/transactions. \n\n#### Proceso de Operación\n\n- Filtrar tipos y estados de transacciones. \n- Abrir el principal y el código de referencia correctos. \n- Con online, solo SUCCEEDED pueden demostrar éxito. \n- Con manual, fotos abiertas y compara extractos, importes, cuentas de destinatarios, remitentes. \n- Confirmar o rechazar según el derecho; la negativa debe indicar la razón. \n\n### Errores que evitar\n\n- PENDING no cobró dinero."
          },
          "practicePath": "/admin/transactions",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "打开练习界面",
            "th": "เปิดหน้าจอฝึกซ้อม",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 300
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Trạng thái online nào thể hiện thành công?",
              "en": "Which online status means success?",
              "zh": "哪种在线状态代表成功？",
              "th": "สถานะออนไลน์แบบไหนที่สื่อถึงความสําเร็จ?",
              "id": "Status online mana yang mewakili kesuksesan?",
              "ms": "Status dalam talian mana yang mewakili kejayaan?",
              "fr": "Quel statut en ligne représente le succès ?",
              "es": "¿Qué estado online representa el éxito?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "SUCCEEDED",
                  "en": "SUCCEEDED",
                  "zh": "SUCCEEDED",
                  "th": "SUCCEEDED",
                  "id": "SUCCEEDED",
                  "ms": "SUCCEEDED",
                  "fr": "SUCCEEDED",
                  "es": "SUCCEEDED"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 7: SUCCEEDED là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 7: SUCCEEDED is permission-safe and preserves an auditable record.",
              "zh": "情景7：处理距离 SUCCEEDED 并保持比较追踪的正确方式。",
              "th": "สถานการณ์ที่ 7: SUCCEEDED คือวิธีที่เหมาะสมในการจัดการช่วงและรักษาการเปรียบเทียบ",
              "id": "Skenario 7: SUCCEEDED cara yang tepat untuk menangani jarak dan menjaga jejak perbandingan.",
              "ms": "Senario 7: SUCCEEDED adalah cara yang betul untuk mengendalikan julat dan mengekalkan jejak perbandingan.",
              "fr": "Scénario 7 : SUCCEEDED est la bonne façon de gérer la plage et de garder la trace de comparaison.",
              "es": "Escenario 7: SUCCEEDED es la forma correcta de manejar el rango y mantener la traza de comparación."
            }
          },
          {
            "question": {
              "vi": "PENDING có nghĩa đã nhận tiền chưa?",
              "en": "Does PENDING mean money was received?",
              "zh": "PENDING 意思是你收到钱了吗？",
              "th": "PENDING หมายความว่าคุณได้รับเงินหรือยัง?",
              "id": "PENDING artinya apakah kamu sudah menerima uangnya?",
              "ms": "PENDING maksudnya awak dah terima duit tu?",
              "fr": "PENDING voulez-vous dire avez-vous reçu l’argent ?",
              "es": "PENDING significa que has recibido el dinero?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chưa",
                  "en": "No",
                  "zh": "还没",
                  "th": "ยังไม่ใช่ตอนนี้",
                  "id": "Belum",
                  "ms": "Belum lagi",
                  "fr": "Pas encore",
                  "es": "Todavía no"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 8: Chưa là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 8: No is permission-safe and preserves an auditable record.",
              "zh": "情景8：还没有合适的方式来处理范围并保留比较轨迹。",
              "th": "สถานการณ์ที่ 8: ยังไม่ใช่วิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการเปรียบเทียบ",
              "id": "Skenario 8: Belum menjadi cara yang tepat untuk menangani cakupan dan mempertahankan jejak perbandingan.",
              "ms": "Senario 8: Belum lagi cara yang betul untuk mengendalikan skop dan mengekalkan jejak perbandingan.",
              "fr": "Scénario 8 : Ce n’est pas encore la bonne façon de gérer le scope et de conserver les traces de comparaison.",
              "es": "Escenario 8: Aún no es la forma correcta de manejar el alcance y mantener las trazas de comparación."
            }
          },
          {
            "question": {
              "vi": "Tab Chuyển khoản tay chứa gì?",
              "en": "What is in Manual Transfer?",
              "zh": "手牌转移标签页包含什么？",
              "th": "แท็บ Hand Transfer มีอะไรบ้าง?",
              "id": "Apa saja isi tab Transfer Tangan?",
              "ms": "Apa yang terkandung dalam tab Hand Transfer?",
              "fr": "Que contient l’onglet Transfert de main ?",
              "es": "¿Qué contiene la pestaña de Transferencia de Mano?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Hàng chờ bằng chứng chuyển khoản",
                  "en": "The manual evidence queue",
                  "zh": "传输队列证明",
                  "th": "การพิสูจน์คิวการโอนย้าย",
                  "id": "Bukti Antrean Transfer",
                  "ms": "Bukti Barisan Pemindahan",
                  "fr": "File de preuve de transfert",
                  "es": "Cola de prueba de transferencia"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 9: Hàng chờ bằng chứng chuyển khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 9: The manual evidence queue is permission-safe and preserves an auditable record.",
              "zh": "情景9：传输队列证明是处理范围并保持对账跟踪的正确方式。",
              "th": "สถานการณ์ที่ 9: คิวพิสูจน์การโอนเป็นวิธีที่เหมาะสมในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 9: Antrian bukti transfer adalah cara yang tepat untuk menangani lingkup dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 9: Barisan bukti pemindahan adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 9 : La file de preuve de transfert est la bonne façon de gérer l’étendue et de conserver la trace de rapprochement.",
              "es": "Escenario 9: La cola de prueba de transferencia es la forma correcta de gestionar el alcance y mantener la traza de conciliación."
            }
          },
          {
            "question": {
              "vi": "Trước khi xác nhận ảnh cần làm gì?",
              "en": "What precedes confirming an image?",
              "zh": "在确认照片之前该做些什么？",
              "th": "ควรทําอย่างไรก่อนยืนยันภาพถ่าย?",
              "id": "Apa yang harus dilakukan sebelum mengonfirmasi sebuah foto?",
              "ms": "Apa yang perlu dilakukan sebelum mengesahkan gambar?",
              "fr": "Que faire avant de confirmer une photo ?",
              "es": "¿Qué hacer antes de confirmar una foto?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Khớp sao kê, số tiền và tài khoản nhận",
                  "en": "Match statement, amount, and receiving account",
                  "zh": "匹配账单、金额和收款账户",
                  "th": "จับคู่ใบแจ้งยอด จํานวนเงิน และบัญชีรับเงิน",
                  "id": "Laporan pencocokan, jumlah, dan akun penerima",
                  "ms": "Penyata padan, jumlah, dan akaun penerima",
                  "fr": "Correspondance des relevés, montants et comptes de réception",
                  "es": "Iguala los extractos, importes y cuentas de recepción"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 10: Khớp sao kê, số tiền và tài khoản nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 10: Match statement, amount, and receiving account is permission-safe and preserves an auditable record.",
              "zh": "情景10：匹配账单、金额和收款账户是处理范围和保持对账轨迹的正确方式。",
              "th": "สถานการณ์ที่ 10: การจับคู่ใบแจ้งยอด จํานวนเงิน และบัญชีรับเงินเป็นวิธีที่เหมาะสมในการจัดการขอบเขตและเก็บเส้นทางการกระทบยอด",
              "id": "Skenario 10: Mencocokkan pernyataan, jumlah, dan akun penerima adalah cara yang tepat untuk menangani lingkup dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 10: Memadankan penyataan, jumlah, dan akaun penerimaan adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 10 : Faire correspondre les relevés, les montants et les comptes de réception est la bonne façon de gérer la portée et de conserver la piste de rapprochement.",
              "es": "Escenario 10: Igualar los extractos, importes y cuentas receptoras es la forma correcta de gestionar el alcance y mantener la pista de conciliación."
            }
          },
          {
            "question": {
              "vi": "Khi từ chối proof cần gì?",
              "en": "What is required to reject evidence?",
              "zh": "拒绝证据时你需要什么？",
              "th": "คุณต้องการอะไรเมื่อปฏิเสธหลักฐาน?",
              "id": "Apa yang Anda butuhkan saat menolak bukti?",
              "ms": "Apa yang anda perlukan apabila menolak bukti?",
              "fr": "De quoi avez-vous besoin pour rejeter une preuve ?",
              "es": "¿Qué necesitas al rechazar pruebas?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Lý do rõ ràng",
                  "en": "A clear reason",
                  "zh": "原因显而易见",
                  "th": "เหตุผลชัดเจน",
                  "id": "Alasannya jelas",
                  "ms": "Sebabnya jelas",
                  "fr": "La raison est évidente",
                  "es": "La razón es obvia"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 11: Lý do rõ ràng là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 11: A clear reason is permission-safe and preserves an auditable record.",
              "zh": "情景11：显而易见的原因是如何处理合适的范围并保持采集轨迹。",
              "th": "สถานการณ์ที่ 11: เหตุผลที่ชัดเจนคือวิธีจัดการช่วงที่เหมาะสมและรักษาการติดตามการเรียงลําดับ",
              "id": "Skenario 11: Alasan yang jelas adalah bagaimana menangani rentang yang tepat dan menjaga jejak kolasi.",
              "ms": "Senario 11: Sebab yang jelas ialah bagaimana mengendalikan julat yang betul dan mengekalkan jejak kolasi.",
              "fr": "Scénario 11 : La raison évidente est de gérer la bonne plage tout en conservant la trace de collation.",
              "es": "Escenario 11: La razón obvia es cómo manejar el rango correcto y mantener la traza de colación."
            }
          },
          {
            "question": {
              "vi": "Khoản đã trả online thì xử lý proof chờ thế nào?",
              "en": "What happens to pending evidence after online payment?",
              "zh": "如何处理在线支付金额的等待证明？",
              "th": "จะจัดการกับหลักฐานการรอรับเงินที่จ่ายออนไลน์อย่างไร?",
              "id": "Bagaimana cara menangani bukti menunggu jumlah yang dibayar secara online?",
              "ms": "Bagaimana cara mengendalikan bukti menunggu jumlah yang dibayar secara dalam talian?",
              "fr": "Comment gérer la preuve d’attente du montant payé en ligne ?",
              "es": "¿Cómo gestionar la prueba de espera para que se pague la cantidad pagada en línea?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không xác nhận trùng và từ chối phù hợp",
                  "en": "Avoid duplicate confirmation and reject appropriately",
                  "zh": "没有匹配确认和拒绝",
                  "th": "ไม่มีการยืนยันการจับคู่และการปฏิเสธการจับคู่",
                  "id": "Tidak ada konfirmasi kecocokan dan penolakan kecocokan",
                  "ms": "Tiada pengesahan padanan dan penolakan padanan",
                  "fr": "Aucune confirmation de correspondance ni rejet de correspondances",
                  "es": "No hay confirmación de coincidencias ni rechazo de coincidencias"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 12: Không xác nhận trùng và từ chối phù hợp là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 12: Avoid duplicate confirmation and reject appropriately is permission-safe and preserves an auditable record.",
              "zh": "情景12：未能确认匹配和拒绝是处理范围并保持整合轨迹的正确方式。",
              "th": "สถานการณ์ที่ 12: การไม่ยืนยันการจับคู่และการปฏิเสธเป็นวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการจัดเรียงข้อมูล",
              "id": "Skenario 12: Kegagalan mengonfirmasi kecocokan dan penolakan adalah cara yang benar untuk menangani scope dan mempertahankan jejak kolasi.",
              "ms": "Senario 12: Kegagalan mengesahkan padanan dan penolakan adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak pengumpulan.",
              "fr": "Scénario 12 : L’absence de confirmation des correspondances et des rejets sont la bonne façon de gérer le scope et de conserver la trace de collation.",
              "es": "Escenario 12: No confirmar coincidencias y rechazos son la forma correcta de manejar el alcance y mantener el rastro de la colación."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-invoices-vat",
      "title": {
        "vi": "Hóa đơn và yêu cầu VAT",
        "en": "Invoices and VAT requests",
        "zh": "发票和VAT请求",
        "th": "ใบแจ้งหนี้และคําขอ VAT",
        "id": "Permintaan faktur dan VAT",
        "ms": "Invois dan permintaan VAT",
        "fr": "Factures et demandes de VAT",
        "es": "Facturas y solicitudes de VAT"
      },
      "lessons": [
        {
          "slug": "accountant-invoices-and-vat",
          "title": {
            "vi": "Hóa đơn và yêu cầu VAT",
            "en": "Invoices and VAT requests",
            "zh": "发票和VAT请求",
            "th": "ใบแจ้งหนี้และคําขอ VAT",
            "id": "Permintaan faktur dan VAT",
            "ms": "Invois dan permintaan VAT",
            "fr": "Factures et demandes de VAT",
            "es": "Facturas y solicitudes de VAT"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Hóa đơn và yêu cầu VAT\n\n### Đối chiếu hóa đơn và đánh dấu VAT đã xuất\n\n#### Mục tiêu\n\nTrang Hóa đơn hiện là một hub gồm tab Invoices và VAT Requests. Invoices dùng để đọc hóa đơn học phí/MoovPass, nguồn, người trả, số tiền, trạng thái và bằng chứng. VAT Requests gom yêu cầu từ Guest Order và Event Registration để kế toán phát hành chứng từ ngoài hệ thống.\n\n#### Màn hình và dữ liệu\n\nỞ yêu cầu VAT, kiểm tên doanh nghiệp, mã số thuế, địa chỉ, email nhận hóa đơn, nguồn và tham chiếu. MoovPark chưa tự tạo hóa đơn điện tử hợp pháp có seri và chữ ký số; nút đánh dấu đã xuất chỉ ghi nhận kế toán đã hoàn tất trên phần mềm hóa đơn bên ngoài.\n\n#### Quy trình thao tác\n\n- Chọn tab và phạm vi chi nhánh đúng.\n- Đối chiếu hóa đơn với khoản thu/giao dịch liên quan.\n- Với VAT, kiểm đủ thông tin doanh nghiệp.\n- Phát hành hóa đơn thật ở hệ thống chuyên dụng.\n- Chỉ sau đó mới đánh dấu Issued trên MoovPark.\n\n### Lỗi cần tránh\n\n- ACCOUNTANT được xử lý VAT request nhưng không vì vậy có quyền vận hành Guest Order hoặc Event Registration.",
            "en": "## Invoices and VAT requests\n\n### Reconcile invoices and mark VAT issued\n\n#### Goal\n\nInvoices is now a hub with Invoices and VAT Requests. Invoices shows tuition/MoovPass documents, source, payer, amount, status, and evidence. VAT Requests collects requests originating from Guest Orders and Event Registrations for external issuance.\n\n#### Screen and data\n\nVerify company name, tax code, address, delivery email, source, and reference. MoovPark does not generate a legally signed e-invoice; marking issued records completion in an external invoicing product.\n\n#### Operating workflow\n\n- Select the correct tab and branch.\n- Reconcile the invoice with its charge and transaction.\n- Verify company details.\n- Issue the legal document externally.\n- Then mark Issued in MoovPark.\n\n#### Mistakes to avoid\n\nAccess to VAT requests does not grant operational access to Guest Orders or Event Registrations. Never mark Issued merely to clear the queue.",
            "zh": "## 发票和VAT请求  \n\n### 对账账单并标记出口VAT\n\n#### 目标\n\n发票页面现已成为Invoices和VAT请求标签的中心。Invoices用于阅读学费/MoovPass发票、来源、付款人、金额、状态和证据。VAT请求收集来自宾客订单和活动登记部门的请求，供会计师在系统外开立文件。 \n\n#### 屏幕与数据\n\n在VAT请求中，请检查企业名称、税码、地址、发票接收邮箱、来源和参考信。MoovPark没有创建带有序列号和数字签名的合法电子发票;导出标记按钮仅记录外部发票软件上的已完成会计。 \n\n#### 操作流程\n\n- 选择正确的标签和分支范围。 \n- 将发票与相关收入/交易进行对账。 \n- VAT，核对足够的商业信息。 \n- 在专用系统中开具真实发票。 \n- 只有那时你才能在MoovPark上标记“已发放”。 \n\n### 要避免的错误\n\n- ACCOUNTANTVAT请求处理，但无权运营嘉宾订单或活动注册。",
            "th": "## ใบแจ้งหนี้และคําขอ VAT \n\n### กระทบยอดใบแจ้งหนี้และทําเครื่องหมาย VAT ส่งออก\n\n#### วัตถุประสงค์\n\nหน้าใบแจ้งหนี้ปัจจุบันเป็นศูนย์กลางของแท็บ Invoices และ VAT Requests Invoices เคยอ่านใบแจ้งหนี้ค่าเล่าเรียน/MoovPassแหล่งที่มา ผู้ชําระเงิน จํานวนเงิน สถานะ และหลักฐาน VAT Requests รวบรวมคําขอจากฝ่ายสั่งซื้อแขกและการลงทะเบียนกิจกรรมสําหรับนักบัญชีในการออกเอกสารนอกระบบ \n\n#### หน้าจอและข้อมูล\n\nในคําขอ VATให้ตรวจสอบชื่อธุรกิจ รหัสภาษี ที่อยู่ อีเมลที่รับใบแจ้งหนี้ แหล่งที่มา และข้อมูลอ้างอิง MoovPark ยังไม่ได้สร้างใบแจ้งหนี้อิเล็กทรอนิกส์ทางกฎหมายที่มีลายเซ็นซีเรียลและดิจิทัล;ปุ่มเครื่องหมายที่ส่งออกจะบันทึกเฉพาะการบัญชีที่เสร็จสมบูรณ์บนซอฟต์แวร์ใบแจ้งหนี้ภายนอกเท่านั้น \n\n#### กระบวนการปฏิบัติการ\n\n- เลือกแท็บและขอบเขตการแตกแขนงที่ถูกต้อง \n- ตรวจสอบใบแจ้งหนี้กับรายได้/ธุรกรรมที่เกี่ยวข้อง \n- VATตรวจสอบข้อมูลธุรกิจให้เพียงพอ \n- ออกใบแจ้งหนี้จริงในระบบเฉพาะ \n- เฉพาะหลังจากนั้นเท่านั้นที่คุณจะทําเครื่องหมายว่าออกแล้วบน MoovPark\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\n- ACCOUNTANT ถูกดําเนินการ VAT คําขอแต่ไม่มีสิทธิ์ดําเนินการสั่งซื้อแขกหรือลงทะเบียนงาน",
            "id": "## Permintaan faktur dan VAT \n\n### Mendamaikan faktur dan menandai VAT yang diekspor\n\n#### Tujuan\n\nHalaman Faktur sekarang menjadi pusat tab Permintaan Invoices dan VAT . Invoices dulu untuk membaca fakturMoovPasskuliah, sumber, pembayar, jumlah, status, dan bukti. VAT Permintaan mengumpulkan permintaan dari Daftar Pesanan Tamu dan Acara agar akuntan dapat menerbitkan dokumen di luar sistem. \n\n#### Layar dan data\n\nDalam permintaan VAT, periksa nama bisnis, kode pajak, alamat, email penerima faktur, sumber, dan referensi. MoovPark belum membuat faktur elektronik legal dengan tanda tangan seri dan digital; tombol tanda ekspor hanya mencatat akuntansi yang telah selesai pada perangkat lunak faktur eksternal. \n\n#### Proses Operasi\n\n- Pilih tab dan cakupan cabang yang benar. \n- Mendamaikan faktur dengan pendapatan/transaksi terkait. \n- Dengan VAT, periksa cukup informasi bisnis. \n- Menerbitkan faktur nyata dalam sistem khusus. \n- Baru setelah itu Anda akan menandai Dikeluarkan pada MoovPark. \n\n### Kesalahan yang harus dihindari\n\n- ACCOUNTANT diproses VAT permintaan tetapi tidak memiliki hak untuk menjalankan Pesanan Tamu atau Pendaftaran Acara.",
            "ms": "## Invois dan permintaan VAT \n\n### Menyelaraskan invois dan menandakan VAT yang dieksport\n\n#### Objektif\n\nHalaman Invois kini menjadi pusat tab Permintaan Invoices dan VAT . Invoices digunakan untuk membaca invois yuran pengajian/MoovPass, sumber, pembayar, jumlah, status, dan bukti. VAT Permintaan mengumpul permintaan daripada Pendaftaran Pesanan Tetamu dan Acara untuk akauntan mengeluarkan dokumen di luar sistem. \n\n#### Skrin dan data\n\nDalam permintaan VAT, semak nama perniagaan, kod cukai, alamat, emel penerima invois, sumber dan rujukan. MoovPark belum mencipta e-invois sah dengan tandatangan bersiri dan digital; butang tanda eksport hanya merekodkan perakaunan yang lengkap pada perisian invois luaran. \n\n#### Proses Operasi\n\n- Pilih tab dan skop cabang yang betul. \n- Selaraskan invois dengan hasil/transaksi berkaitan. \n- Dengan VAT, semak maklumat perniagaan yang cukup. \n- Mengeluarkan invois sebenar dalam sistem khusus. \n- Hanya selepas itu anda akan tandakan Dikeluarkan pada MoovPark. \n\n### Kesilapan yang perlu dielakkan\n\n- ACCOUNTANT diproses VAT permintaan tetapi tidak mempunyai hak untuk mengendalikan Pesanan Tetamu atau Pendaftaran Acara.",
            "fr": "## Factures et demandes VAT \n\n### Concilier les factures et marquer VAT exportées\n\n#### Objectifs\n\nLa page Factures est désormais un centre des onglets Invoices et VAT Demandes. Invoices utilisée pour lire les factures de frais de scolarité/MoovPass, la source, le payeur, le montant, le statut et les preuves. VAT Requêtes collecte les demandes provenant de l’Enregistrement des Ordres et Événements d’Invité pour que les comptables puissent émettre des documents en dehors du système. \n\n#### Écrans et données\n\nDans la demande VAT, vérifiez le nom de l’entreprise, le code fiscal, l’adresse, l’email de réception de la facture, la source et la référence. MoovPark n’avez pas créé de facture électronique légale avec une signature de série et numérique ; le bouton de marque exportée n’enregistre que la comptabilité complète sur le logiciel de facturation externe. \n\n#### Processus d’opération\n\n- Sélectionner le bon onglet et la portée de branchement. \n- Concilier les factures avec les revenus/transactions associés. \n- Avec VAT, vérifie assez d’informations professionnelles. \n- Émettre de vraies factures dans un système dédié. \n- Ce n’est qu’alors que vous marquerez Émis au MoovPark. \n\n### Erreurs à éviter\n\n- ACCOUNTANT est traité VAT demande mais n’a pas le droit d’opérer une commande d’invité ou une inscription d’événement.",
            "es": "## Facturas y solicitudes de VAT \n\n### Conciliar facturas y marcar VAT exportado\n\n#### Objetivos\n\nLa página de Facturas es ahora un centro de Invoices y las pestañas de Solicitudes VAT . Invoices usan para leer facturas de matrícula/MoovPass, fuente, pagador, importe, estado y pruebas. VAT Solicitudes recoge solicitudes de Registro de Pedidos y Eventos de Invitado para que los contables emitan documentos fuera del sistema. \n\n#### Pantallas y datos\n\nEn la solicitud VAT, comprueba el nombre del negocio, código fiscal, dirección, correo electrónico de recepción de la factura, fuente y referencia. MoovPark no has creado una e-factura legal con una firma de serie y digital; el botón de marcar exportado solo registra la contabilidad completada en el software de facturación externo. \n\n#### Proceso de Operación\n\n- Seleccionar la pestaña y el alcance de rama correctos. \n- Conciliar facturas con ingresos/transacciones relacionados. \n- Con VAT, comprueba suficiente información empresarial. \n- Emitir facturas reales en un sistema dedicado. \n- Solo entonces marcarás Emitido en el MoovPark. \n\n### Errores que evitar\n\n- ACCOUNTANT se procesa VAT solicitud pero no tiene derecho a gestionar una Orden de Invitado o Registro de Eventos."
          },
          "practicePath": "/admin/invoices",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "打开练习界面",
            "th": "เปิดหน้าจอฝึกซ้อม",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 240
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Trang Invoices hiện có những tab nào?",
              "en": "Which tabs are in Invoices?",
              "zh": "Invoices页面目前有哪些标签页？",
              "th": "หน้า Invoices ตอนนี้มีแท็บอะไรบ้าง?",
              "id": "Tab apa saja yang saat ini ada di halaman Invoices ?",
              "ms": "Apakah tab yang Invoices ada sekarang?",
              "fr": "Quels onglets Invoices page a-t-elle actuellement ?",
              "es": "¿Qué pestañas tiene actualmente Invoices página?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Invoices và VAT Requests",
                  "en": "Invoices and VAT Requests",
                  "zh": "Invoices 和 VAT 请求",
                  "th": "คําขอInvoicesและVAT",
                  "id": "Permintaan Invoices dan VAT",
                  "ms": "Permintaan Invoices dan VAT",
                  "fr": "Invoices et VAT Demandes",
                  "es": "Invoices y VAT Solicitudes"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 13: Invoices và VAT Requests là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 13: Invoices and VAT Requests is permission-safe and preserves an auditable record.",
              "zh": "场景13： Invoices 请求和 VAT 请求是处理范围和保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 13: Invoices และ VAT Requests เป็นวิธีที่เหมาะสมในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 13: Permintaan Invoices dan VAT adalah cara yang tepat untuk menangani cakupan dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 13: Permintaan Invoices dan VAT adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 13 : Les requêtes Invoices et VAT sont la bonne façon de gérer le champ de vision et de conserver la trace de rapprochement.",
              "es": "Escenario 13: Las peticiones Invoices y VAT son la forma correcta de gestionar el alcance y mantener el trazo de conciliación."
            }
          },
          {
            "question": {
              "vi": "MoovPark có tự phát hành hóa đơn VAT hợp pháp không?",
              "en": "Does MoovPark issue the legal VAT invoice?",
              "zh": "MoovPark 发票 VAT 合法吗？",
              "th": "MoovPark ออกใบแจ้งหนี้ VAT ถูกกฎหมายหรือไม่?",
              "id": "Apakah MoovPark menerbitkan faktur VAT secara legal?",
              "ms": "Adakah MoovPark mengeluarkan invois VAT secara sah?",
              "fr": "Est-ce MoovPark délivrer des factures VAT légalement ?",
              "es": "¿MoovPark emiten facturas VAT legalmente?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không, hiện chỉ theo dõi trạng thái",
                  "en": "No, it currently tracks status",
                  "zh": "没有，目前只追踪状态",
                  "th": "ไม่ ตอนนี้มีแค่การติดตามสถานะเท่านั้น",
                  "id": "Tidak, saat ini hanya status pelacakan",
                  "ms": "Tidak, buat masa ini hanya status penjejakan",
                  "fr": "Non, je ne suis actuellement que le suivi du statut",
                  "es": "No, actualmente solo estoy siguiendo el estado"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 14: Không, hiện chỉ theo dõi trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 14: No, it currently tracks status is permission-safe and preserves an auditable record.",
              "zh": "情景14：不，目前只有状态监控才是处理范围和保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 14: ไม่ ปัจจุบันมีเพียงการตรวจสอบสถานะเท่านั้นที่เป็นวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 14: Tidak, saat ini hanya pemantauan status adalah cara yang benar untuk menangani cakupan dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 14: Tidak, buat masa ini hanya pemantauan keadaan adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 14 : Non, actuellement seule la surveillance de l’état est la bonne façon de gérer le scope et de conserver la trace de rapprochement.",
              "es": "Escenario 14: No, actualmente solo la monitorización de estados es la forma correcta de gestionar el alcance y mantener la traza de conciliación."
            }
          },
          {
            "question": {
              "vi": "Khi nào đánh dấu Issued?",
              "en": "When is Issued marked?",
              "zh": "什么时候标记已发放？",
              "th": "เมื่อไหร่ควรระบุว่าออกแล้ว?",
              "id": "Kapan menandai Terkeluar?",
              "ms": "Bila untuk menandakan Terkeluar?",
              "fr": "Quand faut-il marquer Délivré ?",
              "es": "¿Cuándo marcar como Emitido?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Sau khi hóa đơn thật đã phát hành",
                  "en": "After the legal invoice is issued",
                  "zh": "发票实际开具后",
                  "th": "หลังจากที่ใบแจ้งหนี้จริงถูกออกแล้ว",
                  "id": "Setelah faktur sebenarnya diterbitkan",
                  "ms": "Selepas invois sebenar dikeluarkan",
                  "fr": "Après l’émission de la facture elle-même",
                  "es": "Después de que se haya emitido la factura real"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 15: Sau khi hóa đơn thật đã phát hành là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 15: After the legal invoice is issued is permission-safe and preserves an auditable record.",
              "zh": "情景15：发票实际开具后，处理范围和保持对账追踪是正确的方式。",
              "th": "สถานการณ์ที่ 15: หลังจากที่ใบแจ้งหนี้จริงออกแล้ว นี่คือวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 15: Setelah faktur sebenarnya diterbitkan, cara yang tepat adalah menangani lingkup dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 15: Selepas invois sebenar dikeluarkan, ini adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 15 : Après l’émission de la facture elle-même, c’est la bonne façon de gérer l’ampleur et de conserver la trace de rapprochement.",
              "es": "Escenario 15: Después de que se haya emitido la factura real, es la forma correcta de gestionar el alcance y mantener el trazo de conciliación."
            }
          },
          {
            "question": {
              "vi": "VAT request cần kiểm thông tin nào?",
              "en": "What should a VAT request verify?",
              "zh": "需要核查哪些VAT请求的信息？",
              "th": "ข้อมูลใดที่ต้องตรวจสอบคําขอVAT?",
              "id": "Informasi apa saja yang perlu diperiksa permintaan VAT?",
              "ms": "Maklumat apa yang perlu diperiksa oleh permintaan VAT?",
              "fr": "Quelles informations VAT demandes doivent-elles être vérifiées ?",
              "es": "¿Qué información necesitan revisar VAT solicitudes?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Doanh nghiệp, mã số thuế, địa chỉ và email",
                  "en": "Company, tax code, address, and email",
                  "zh": "公司、税号、地址和邮箱",
                  "th": "ธุรกิจ รหัสประจําตัวผู้เสียภาษี ที่อยู่ และอีเมล",
                  "id": "Bisnis, ID pajak, alamat, dan email",
                  "ms": "Perniagaan, ID cukai, alamat, dan emel",
                  "fr": "Entreprise, identifiant fiscal, adresse et e-mail",
                  "es": "Empresa, número fiscal, dirección y correo electrónico"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 16: Doanh nghiệp, mã số thuế, địa chỉ và email là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 16: Company, tax code, address, and email is permission-safe and preserves an auditable record.",
              "zh": "情景16：你的企业、税号、地址和电子邮件地址是处理范围和保持对账痕迹的正确方式。",
              "th": "สถานการณ์ที่ 16: ธุรกิจ หมายเลขประจําตัวผู้เสียภาษี ที่อยู่ และอีเมลของคุณ เป็นวิธีที่เหมาะสมในการจัดการและเก็บรักษาการติดตามการกระทบยอด",
              "id": "Skenario 16: Bisnis Anda, ID pajak, alamat, dan alamat email adalah cara yang tepat untuk menangani cakupan dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 16: Perniagaan, ID cukai, alamat, dan alamat emel anda adalah cara yang betul untuk mengendalikannya secara skala dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 16 : Votre entreprise, votre identifiant fiscal, votre adresse et votre adresse e-mail sont la bonne façon de gérer cela dans le cadre et de garder une trace de rapprochement.",
              "es": "Escenario 16: Tu negocio, número de impuestos, dirección y correo electrónico son la forma correcta de gestionarlo dentro del alcance y mantener un rastro de conciliación."
            }
          },
          {
            "question": {
              "vi": "Kế toán có vận hành Guest Order không?",
              "en": "Does Accounting operate Guest Orders?",
              "zh": "会计师会处理客人订单吗？",
              "th": "นักบัญชีดําเนินการ Guest Orders หรือไม่?",
              "id": "Apakah akuntan mengoperasikan Pesanan Tamu?",
              "ms": "Adakah akauntan mengendalikan Pesanan Tetamu?",
              "fr": "Les comptables gèrent les commandes d’invités ?",
              "es": "¿Los contables gestionan los pedidos de invitados?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không, chỉ xử lý yêu cầu VAT phát sinh",
                  "en": "No, it only handles the resulting VAT request",
                  "zh": "不，只有流程请求 VAT 出现",
                  "th": "ไม่ เฉพาะประมวลผลคําขอ VAT เกิดขึ้นเท่านั้น",
                  "id": "Tidak, hanya permintaan proses yang VAT muncul",
                  "ms": "Tidak, hanya permintaan proses VAT timbul",
                  "fr": "Non, seules les demandes de traitement VAT survenir",
                  "es": "No, solo VAT surgir solicitudes de tramitación"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 17: Không, chỉ xử lý yêu cầu VAT phát sinh là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 17: No, it only handles the resulting VAT request is permission-safe and preserves an auditable record.",
              "zh": "情景17：不，只有处理 VAT 出现的请求才是处理范围和保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 17: ไม่ การจัดการเฉพาะ VAT คําขอที่เกิดขึ้นเท่านั้นจึงเป็นวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 17: Tidak, hanya menangani permintaan VAT muncul adalah cara yang benar untuk menangani lingkup dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 17: Tidak, hanya mengendalikan permintaan VAT timbul adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 17 : Non, ne traiter que VAT requête émergente est la bonne façon de gérer le périmètre et de conserver la trace de rapprochement.",
              "es": "Escenario 17: No, solo gestionar VAT solicitud emergente es la forma correcta de gestionar el alcance y mantener el trazo de conciliación."
            }
          },
          {
            "question": {
              "vi": "Route VAT riêng nên dùng thế nào khi quay?",
              "en": "How should the separate VAT route be treated in recording?",
              "zh": "我射击时应该如何使用自己的 VAT 路线？",
              "th": "ฉันควรใช้เส้นทาง VAT ของตัวเองอย่างไรเวลาถ่ายทํา?",
              "id": "Bagaimana sebaiknya saya menggunakan rute VAT sendiri saat memotret?",
              "ms": "Bagaimana saya harus menggunakan laluan VAT saya sendiri semasa mengambil gambar?",
              "fr": "Comment devrais-je utiliser ma propre route VAT lors du tir ?",
              "es": "¿Cómo debería usar mi propia ruta de VAT al disparar?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng tab VAT trong Invoices làm luồng chính",
                  "en": "Use the VAT tab in Invoices as the main flow",
                  "zh": "用Invoices里的VAT标签作为主流",
                  "th": "ใช้แท็บ VAT ใน Invoices เป็นสตรีมหลัก",
                  "id": "Gunakan tab VAT di Invoices sebagai aliran utama",
                  "ms": "Gunakan tab VAT dalam Invoices sebagai aliran utama",
                  "fr": "Utilisez l’onglet VAT dans le Invoices comme signal principal",
                  "es": "Usa la pestaña VAT en el Invoices como la corriente principal"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 18: Dùng tab VAT trong Invoices làm luồng chính là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 18: Use the VAT tab in Invoices as the main flow is permission-safe and preserves an auditable record.",
              "zh": "情景18：使用Invoices中的VAT标签页作为流程，是处理范围并保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 18: การใช้แท็บ VAT ใน Invoices เป็น flow เป็นวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 18: Menggunakan tab VAT di Invoices sebagai alur adalah cara yang benar untuk menangani lingkup dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 18: Menggunakan tab VAT dalam Invoices sebagai aliran adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 18 : Utiliser l’onglet VAT dans le Invoices comme un flux est la bonne façon de gérer le scope tout en conservant la trace de rapprochement.",
              "es": "Escenario 18: Usar la pestaña VAT en la Invoices como flujo es la forma correcta de manejar el alcance y mantener la traza de conciliación."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-revenue-settlements",
      "title": {
        "vi": "Doanh thu và đối soát nội bộ",
        "en": "Revenue and internal settlements",
        "zh": "营收与内部结算",
        "th": "รายได้และการกระทบยอดภายใน",
        "id": "Pendapatan dan penyelesaian internal",
        "ms": "Hasil dan penyelesaian dalaman",
        "fr": "Revenus et règlements internes",
        "es": "Ingresos y liquidaciones internas"
      },
      "accessPolicy": "INHERIT_COURSE",
      "lessons": [
        {
          "slug": "accountant-revenue-settlements",
          "title": {
            "vi": "Đọc doanh thu, tiền giữ hộ và công nợ nội bộ",
            "en": "Read revenue, held funds, and internal balances",
            "zh": "读取营收、代管资金与内部往来",
            "th": "อ่านรายได้ เงินที่ถือไว้ และยอดภายใน",
            "id": "Membaca pendapatan, dana ditahan, dan saldo internal",
            "ms": "Membaca hasil, dana dipegang dan baki dalaman",
            "fr": "Lire revenus, fonds détenus et soldes internes",
            "es": "Leer ingresos, fondos retenidos y saldos internos"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Đọc doanh thu, tiền giữ hộ và công nợ nội bộ\n\nDoanh thu và đối soát là hai góc nhìn của cùng dòng tiền. Doanh thu cho biết đã phát sinh bao nhiêu; đối soát cho biết tiền đang nằm ở đâu, ai giữ hộ và còn nợ nội bộ bao nhiêu. Kế toán gắn chi nhánh chỉ thấy phạm vi chi nhánh; gắn root thấy cả chuỗi hoặc tổ hợp.\n\n### Quy trình thao tác\n- Chọn đúng phạm vi và đúng loại tiền trước khi đối chiếu; không cộng nhiều loại tiền làm một.\n- Đối chiếu tiền giữ hộ, hoa hồng và số phải thu nội bộ theo từng kỳ rồi mới chốt.\n- Khi lệch, truy nguyên theo giao dịch gốc thay vì sửa số tổng.\n\n### Lỗi cần tránh\n- Đừng dùng royalty MoovPark để suy ra công nợ chi nhánh; hai quan hệ khác nhau.\n- Đừng chốt kỳ khi còn giao dịch chưa xác nhận hoặc chưa gắn chi nhánh.",
            "en": "## Read revenue, held funds, and internal balances\n\nRevenue and settlements are two views of the same cash. Revenue shows what was earned; settlements show where the money sits, who holds it, and how much internal balance remains. A branch accountant sees only that branch; a root accountant sees the whole chain or complex.\n\n### Procedure\n- Choose the right scope and currency before reconciling; never add different currencies together.\n- Reconcile held funds, commission, and internal receivables per period before closing.\n- When figures differ, trace the original transaction instead of editing the total.\n\n### Avoid\n- Do not use MoovPark royalty to infer branch balances; they are different relationships.\n- Do not close a period while transactions remain unconfirmed or unassigned.",
            "zh": "## 读取营收、代管资金与内部往来\n\n营收和结算是同一笔资金的两个视角。营收显示已经产生多少；结算显示钱在哪里、谁代管、内部还欠多少。分支会计只看分支，根级会计看整个连锁或综合体。\n\n### 操作步骤\n- 对账前选对范围和币种，绝不要混加不同币种。\n- 按周期核对代管资金、佣金和内部应收后再结账。\n- 数字不一致时追到原始交易，不要改总数。\n\n### 常见错误\n- 不要用 MoovPark 版税推断分支往来，两者关系不同。\n- 还有未确认或未归属分支的交易时不要结账。",
            "th": "## อ่านรายได้ เงินที่ถือไว้ และยอดภายใน\n\nรายได้และการกระทบยอดเป็นสองมุมของเงินเดียวกัน รายได้บอกว่าเกิดเท่าไร การกระทบยอดบอกว่าเงินอยู่ที่ใด ใครถือ และมียอดภายในค้างเท่าไร นักบัญชีสาขาเห็นเฉพาะสาขา นักบัญชี root เห็นทั้งเครือข่ายหรือคอมเพล็กซ์\n\n### ขั้นตอนการใช้งาน\n- เลือกขอบเขตและสกุลเงินให้ถูกก่อนกระทบยอด ห้ามรวมต่างสกุล\n- กระทบยอดเงินถือไว้ ค่าคอมมิชชัน และลูกหนี้ภายในรายงวดก่อนปิด\n- เมื่อตัวเลขต่าง ให้ตามธุรกรรมต้นทางแทนการแก้ยอดรวม\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าใช้ค่าลิขสิทธิ์ MoovPark อนุมานยอดสาขา คนละความสัมพันธ์\n- อย่าปิดงวดขณะยังมีธุรกรรมรอยืนยันหรือไม่ระบุสาขา",
            "id": "## Membaca pendapatan, dana ditahan, dan saldo internal\n\nPendapatan dan penyelesaian adalah dua sudut pandang arus kas yang sama. Pendapatan menunjukkan yang dihasilkan; penyelesaian menunjukkan lokasi dana, pihak yang menahan, dan sisa saldo internal. Akuntan cabang hanya melihat cabangnya; akuntan root melihat seluruh rantai atau kompleks.\n\n### Alur kerja\n- Pilih cakupan dan mata uang yang benar sebelum rekonsiliasi; jangan menjumlahkan mata uang berbeda.\n- Rekonsiliasi dana ditahan, komisi, dan piutang internal per periode sebelum menutup.\n- Saat selisih, lacak transaksi asal alih-alih mengubah total.\n\n### Kesalahan umum\n- Jangan pakai royalti MoovPark untuk menyimpulkan saldo cabang; hubungannya berbeda.\n- Jangan tutup periode saat transaksi belum dikonfirmasi atau belum ditetapkan cabang.",
            "ms": "## Membaca hasil, dana dipegang dan baki dalaman\n\nHasil dan penyelesaian ialah dua sudut pandang aliran tunai yang sama. Hasil menunjukkan yang dijana; penyelesaian menunjukkan lokasi dana, pihak yang memegang dan baki dalaman. Akauntan cawangan hanya melihat cawangannya; akauntan root melihat seluruh rantaian atau kompleks.\n\n### Langkah kerja\n- Pilih skop dan mata wang betul sebelum rekonsiliasi; jangan jumlah mata wang berbeza.\n- Rekonsiliasi dana dipegang, komisen dan belum terima dalaman setiap tempoh sebelum tutup.\n- Apabila beza, jejak transaksi asal daripada mengubah jumlah.\n\n### Kesilapan biasa\n- Jangan guna royalti MoovPark untuk menyimpulkan baki cawangan; hubungan berbeza.\n- Jangan tutup tempoh semasa transaksi belum disahkan atau belum ditetapkan cawangan.",
            "fr": "## Lire revenus, fonds détenus et soldes internes\n\nRevenus et règlements sont deux vues du même flux. Les revenus montrent ce qui est gagné ; les règlements montrent où se trouve l’argent, qui le détient et le solde interne. Un comptable d’unité voit son unité ; un comptable racine voit tout.\n\n### Procédure\n- Choisissez le périmètre et la devise avant le rapprochement ; n’additionnez pas les devises.\n- Rapprochez fonds détenus, commissions et créances internes par période avant clôture.\n- En cas d’écart, remontez à la transaction d’origine au lieu de corriger le total.\n\n### Erreurs à éviter\n- N’utilisez pas la redevance MoovPark pour déduire les soldes d’une unité.\n- Ne clôturez pas une période avec des transactions non validées ou non affectées.",
            "es": "## Leer ingresos, fondos retenidos y saldos internos\n\nIngresos y liquidaciones son dos vistas del mismo flujo. Ingresos muestra lo generado; liquidaciones muestra dónde está el dinero, quién lo retiene y el saldo interno. Un contador de sucursal ve su sucursal; uno raíz ve todo.\n\n### Procedimiento\n- Elija ámbito y moneda antes de conciliar; no sume monedas distintas.\n- Concilie fondos, comisiones y cuentas internas por periodo antes de cerrar.\n- Si hay diferencias, rastree la transacción original en vez de editar el total.\n\n### Errores a evitar\n- No use regalías para inferir saldos de sucursal; son relaciones distintas.\n- No cierre un periodo con transacciones sin confirmar o sin asignar."
          },
          "practicePath": "/admin/revenue",
          "practiceLabel": {
            "vi": "Mở doanh thu",
            "en": "Open revenue",
            "zh": "打开营收",
            "th": "เปิดรายได้",
            "id": "Buka pendapatan",
            "ms": "Buka hasil",
            "fr": "Ouvrir les revenus",
            "es": "Abrir ingresos"
          },
          "durationSec": 330,
          "accessPolicy": "INHERIT_COURSE"
        }
      ]
    },
    {
      "slug": "accountant-subscription",
      "title": {
        "vi": "Subscription và VAT của gói nền tảng",
        "en": "Subscription and platform-plan VAT",
        "zh": "平台包的 Subscription 和 VAT",
        "th": "Subscription และ VAT ของแพ็กเกจแพลตฟอร์ม",
        "id": "Subscription dan VAT paket platform",
        "ms": "Subscription dan VAT pakej platform",
        "fr": "Subscription et VAT du package de la plateforme",
        "es": "Subscription y VAT del paquete de plataforma"
      },
      "lessons": [
        {
          "slug": "accountant-subscription",
          "title": {
            "vi": "Subscription và VAT của gói nền tảng",
            "en": "Subscription and platform-plan VAT",
            "zh": "平台包的 Subscription 和 VAT",
            "th": "Subscription และ VAT ของแพ็กเกจแพลตฟอร์ม",
            "id": "Subscription dan VAT paket platform",
            "ms": "Subscription dan VAT pakej platform",
            "fr": "Subscription et VAT du package de la plateforme",
            "es": "Subscription y VAT del paquete de plataforma"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Subscription và VAT của gói nền tảng\n\n### Đối chiếu lịch sử mua gói\n\n#### Mục tiêu\n\nSubscription là chi phí tenant mua gói sử dụng MoovPark, khác hoàn toàn khoản phải thu học phí/MoovPass của phụ huynh. ACCOUNTANT tenant dùng màn này để đọc gói, kỳ hạn, số tiền, trạng thái mua và lịch sử chứng từ/VAT của chính tenant.\n\n#### Màn hình và dữ liệu\n\nĐọc Purchase History theo thời điểm, gói, số tiền và trạng thái. Khi có yêu cầu VAT, kiểm thông tin doanh nghiệp của tenant và trạng thái xử lý. Đây không phải màn hóa đơn subscription toàn nền tảng của SYSTEM_ACCOUNTANT.\n\n#### Quy trình thao tác\n\n- Mở lịch sử mua đúng giao dịch.\n- Khớp gói, kỳ hạn, số tiền và trạng thái.\n- Kiểm thông tin VAT tenant đã cung cấp.\n- Ghi nhận hoặc bàn giao sai lệch với mã giao dịch.\n- Không dùng lịch sử subscription để kết luận học phí đã trả.\n\n### Lỗi cần tránh\n\n- Không trộn chi phí phần mềm với khoản thu của học viên.",
            "en": "## Subscription and platform-plan VAT\n\n### Reconcile subscription purchases\n\n#### Goal\n\nSubscription is the tenant's MoovPark plan cost, separate from family tuition and MoovPass receivables. Tenant ACCOUNTANT uses it to read plan, term, amount, purchase status, and the tenant's VAT history.\n\n#### Screen and data\n\nRead Purchase History by time, plan, amount, and status. Verify tenant company details and VAT processing. This is not the platform-wide subscription invoice screen owned by SYSTEM_ACCOUNTANT.\n\n#### Operating workflow\n\n- Open the correct purchase.\n- Match plan, term, amount, and status.\n- Verify tenant VAT data.\n- Report a mismatch with its reference.\n- Never infer tuition payment from subscription history.\n\n#### Mistakes to avoid\n\nDo not mix software expense with student collections or train tenant ACCOUNTANT to access platform revenue, SYSTEM_ACCOUNTANT tools, or another tenant's invoice.",
            "zh": "## 平台套餐的 Subscription 和 VAT \n\n### 比较套餐购买历史\n\n#### 目标\n\nSubscription 是租户购买 MoovPark套餐的成本，这与家长的学费/MoovPass 应收账款完全不同。 ACCOUNTANT 租户使用这个界面来阅读套餐、期限、金额、购买状态以及租户的VAT 记录。 \n\n#### 屏幕与数据\n\n请按时间、套餐、金额和状态阅读购买历史。当 VAT请求时，请查看租户的业务信息和处理状态。这不是 SYSTEM_ACCOUNTANT平台范围的订阅计费。 \n\n#### 操作流程\n\n- 打开正确交易的购买历史。 \n- 包裹匹配、期限、数量和状态。 \n- 核对租户提供的信息 VAT \n- 记录或交出带有交易代码的偏差。 \n- 不要利用订阅历史来结算已缴纳的学费。 \n\n### 要避免的错误\n\n- 不要将软件成本与学生收入混淆。",
            "th": "## Subscription และ VAT ของแพ็กเกจแพลตฟอร์ม\n\n### เปรียบเทียบประวัติการซื้อแพ็กเกจ\n\n#### วัตถุประสงค์\n\nSubscription คือค่าใช้จ่ายของผู้เช่าที่ซื้อแพ็กเกจ MoovParkซึ่งแตกต่างจากค่าเล่าเรียน/ลูกหนี้MoovPass ของผู้ปกครองโดยสิ้นเชิงผู้เช่า ACCOUNTANT ใช้หน้าจอนี้เพื่ออ่านแพ็กเกจ ระยะเวลา จํานวนเงิน สถานะการซื้อ และประวัติเอกสาร/VAT ผู้เช่า \n\n#### หน้าจอและข้อมูล\n\nอ่านประวัติการซื้อตามเวลา แผน จํานวนเงิน และสถานะเมื่อมีการร้องขอ VATให้ตรวจสอบข้อมูลธุรกิจและสถานะการประมวลผลของผู้เช่านี่ไม่ใช่การเรียกเก็บเงินการสมัครสมาชิกทั่วทั้งแพลตฟอร์มของ SYSTEM_ACCOUNTANT\n\n#### กระบวนการปฏิบัติการ\n\n- เปิดประวัติการซื้อของรายการที่ถูกต้อง \n- การจับคู่พัสดุ ระยะเวลา จํานวนเงิน และสถานะ \n- ตรวจสอบข้อมูล VAT ผู้เช่าได้ให้ไว้ \n- การบันทึกหรือส่งมอบความเบี่ยงเบนด้วยรหัสธุรกรรม \n- อย่าใช้ประวัติการสมัครสมาชิกเพื่อชําระค่าธรรมเนียมการศึกษาที่ชําระแล้ว \n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\n- อย่าผสมต้นทุนซอฟต์แวร์กับรายได้ของนักศึกษา",
            "id": "## Subscription dan VAT paket platform\n\n### Bandingkan riwayat pembelian paket\n\n#### Tujuan\n\nSubscription adalah biaya penyewa yang membeli paket MoovPark, yang sangat berbeda dari biaya kuliah/piutangMoovPass orang tua. ACCOUNTANT penyewa menggunakan layar ini untuk membaca paket, jangka waktu, jumlah, status pembelian, dan riwayat dokumen/VAT penyewa. \n\n#### Layar dan data\n\nBaca Riwayat Pembelian berdasarkan waktu, rencana, jumlah, dan status. Saat VATdiminta, periksa informasi bisnis dan status pemrosesan penyewa. Ini bukan penagihan langganan platform SYSTEM_ACCOUNTANT. \n\n#### Proses Operasi\n\n- Buka riwayat pembelian transaksi yang benar. \n- Kecocokan paket, jangka waktu, jumlah, dan status. \n- Periksa informasi yang VAT diberikan penyewa. \n- Mencatat atau menyerahkan deviasi dengan kode transaksi. \n- Jangan gunakan riwayat langganan untuk menyelesaikan pembayaran biaya kuliah. \n\n### Kesalahan yang harus dihindari\n\n- Jangan mencampur biaya perangkat lunak dengan pendapatan mahasiswa.",
            "ms": "## Subscription dan VAT pakej platform\n\n### Bandingkan sejarah pembelian pakej\n\n#### Objektif\n\nSubscription ialah kos penyewa membeli pakej MoovPark, yang sangat berbeza daripada yuran pengajian/MoovPass penerimaan ibu bapa. ACCOUNTANT penyewa menggunakan skrin ini untuk membaca pakej, tempoh, jumlah, status pembelian, dan dokumen/sejarahVAT penyewa. \n\n#### Skrin dan data\n\nBaca Sejarah Pembelian mengikut masa, pelan, jumlah, dan status. Apabila VATdiminta, semak maklumat perniagaan penyewa dan status pemprosesan. Ini bukan pengebilan langganan seluruh platform SYSTEM_ACCOUNTANT. \n\n#### Proses Operasi\n\n- Buka sejarah pembelian transaksi yang betul. \n- Padanan pakej, tempoh, jumlah, dan status. \n- Semak maklumat yang VAT diberikan oleh penyewa. \n- Merekod atau menyerahkan penyimpangan dengan kod transaksi. \n- Jangan gunakan sejarah langganan untuk menyelesaikan bayaran yuran pengajian. \n\n### Kesilapan yang perlu dielakkan\n\n- Jangan campurkan kos perisian dengan hasil pelajar.",
            "fr": "## Subscription et VAT du paquet de la plateforme\n\n### Comparer l’historique d’achat de forfaits\n\n#### Objectifs\n\nSubscription est le coût du locataire qui achète le forfait MoovPark, qui est complètement différent des frais de scolarité/MoovPass des créances des parents. ACCOUNTANT locataire utilise cet écran pour lire le paquet, la durée, le montant, le statut d’achat et documenter/VAT l’historique du locataire. \n\n#### Écrans et données\n\nLisez l’historique d’achat par heure, forfait, montant et statut. Lorsque VATest demandé, vérifiez les informations commerciales et le statut de traitement du locataire. Ce n’est pas la facturation par abonnement à l’échelle de la plateforme de SYSTEM_ACCOUNTANT. \n\n#### Processus d’opération\n\n- Ouvrir l’historique d’achat de la transaction correcte. \n- Correspondance du colis, terme, montant et statut. \n- Vérifiez les informations fournies VAT le locataire. \n- Enregistrer ou remettre les écarts avec des codes de transaction. \n- Ne pas utiliser l’historique des abonnements pour conclure les frais de scolarité payés. \n\n### Erreurs à éviter\n\n- Ne mélangez pas les coûts des logiciels avec les revenus des étudiants.",
            "es": "## Subscription y VAT del paquete de andén\n\n### Comparar historial de compras de paquetes\n\n#### Objetivos\n\nSubscription es el coste de que el inquilino contrate el paquete de MoovPark, que es completamente diferente de la matrícula oMoovPass cuentas a cobrar de los padres. ACCOUNTANT inquilino utiliza esta pantalla para leer el paquete, el plazo, el importe, el estado de la compra y documentar/VAT historial del inquilino. \n\n#### Pantallas y datos\n\nLee el Historial de Compras por hora, plan, importe y estado. Cuando se solicite VAT, consulta la información empresarial y el estado de procesamiento del inquilino. Esto no es la facturación por suscripción a nivel de plataforma de SYSTEM_ACCOUNTANT. \n\n#### Proceso de Operación\n\n- Abrir el historial de compra de la transacción correcta. \n- Coincidencia de paquetes, plazo, cantidad y estado. \n- Revisa la información VAT ha proporcionado el inquilino. \n- Registrar o entregar desviaciones con códigos de transacción. \n- No utilice el historial de suscripciones para concluir la matrícula pagada. \n\n### Errores que evitar\n\n- No mezclar los costes del software con los ingresos de los estudiantes."
          },
          "practicePath": "/admin/subscription",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "打开练习界面",
            "th": "เปิดหน้าจอฝึกซ้อม",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 240
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Subscription trong khóa này là gì?",
              "en": "What is Subscription in this course?",
              "zh": "这门课有什么Subscription？",
              "th": "วิชานี้มีSubscriptionอะไรบ้าง?",
              "id": "Apa yang Subscription dalam kursus ini?",
              "ms": "Apakah Subscription dalam kursus ini?",
              "fr": "Qu’est-ce que Subscription dans ce cours ?",
              "es": "¿Qué Subscription en este curso?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gói phần mềm của tenant",
                  "en": "The tenant's software plan",
                  "zh": "租户软件包",
                  "th": "แพ็กเกจซอฟต์แวร์ของผู้เช่า",
                  "id": "Paket Perangkat Lunak Penyewa",
                  "ms": "Pakej Perisian Penyewa",
                  "fr": "Paquet logiciel du locataire",
                  "es": "Paquete de software del inquilino"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 19: Gói phần mềm của tenant là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 19: The tenant's software plan is permission-safe and preserves an auditable record.",
              "zh": "情景19：租户的软件包是处理范围和保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 19: ซอฟต์แวร์ของผู้เช่าเป็นวิธีที่เหมาะสมในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 19: Paket perangkat lunak penyewa adalah cara yang tepat untuk menangani cakupan dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 19: Pakej perisian penyewa adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 19 : Le logiciel du locataire est la bonne façon de gérer la portée et de conserver la trace de rapprochement.",
              "es": "Escenario 19: El paquete de software del inquilino es la forma correcta de gestionar el alcance y mantener la traza de conciliación."
            }
          },
          {
            "question": {
              "vi": "Subscription có phải học phí không?",
              "en": "Is Subscription tuition?",
              "zh": "Subscription 学费吗？",
              "th": "Subscription เป็นค่าเล่าเรียนหรือเปล่า?",
              "id": "Apakah Subscription biaya kuliah?",
              "ms": "Adakah Subscription yuran pengajian?",
              "fr": "Est-ce Subscription des frais de scolarité ?",
              "es": "¿Subscription es una matrícula?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "没有",
                  "th": "ไม่มี",
                  "id": "Tidak ada",
                  "ms": "Tiada",
                  "fr": "Aucun",
                  "es": "Ninguno"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 20: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 20: No is permission-safe and preserves an auditable record.",
              "zh": "情景20：处理示波器和保持整合跟踪的方式不对。",
              "th": "สถานการณ์ที่ 20: ไม่ใช่วิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการรวบรวมข้อมูล",
              "id": "Skenario 20: Bukan cara yang tepat untuk menangani scope dan mempertahankan jejak kolasi.",
              "ms": "Senario 20: Bukan cara yang betul untuk mengendalikan skop dan mengekalkan jejak pengumpulan.",
              "fr": "Scénario 20 : Ce n’est pas la bonne façon de gérer le scope et de garder la trace de collation.",
              "es": "Escenario 20: No es la forma correcta de manejar el alcance y mantener la traza de la colación."
            }
          },
          {
            "question": {
              "vi": "Purchase History cần đối chiếu gì?",
              "en": "What is reconciled in Purchase History?",
              "zh": "购买历史需要对什么？",
              "th": "ประวัติการซื้อต้องถูกกระทบยอดอะไรบ้าง?",
              "id": "Apa saja yang perlu direkonsiliasi Riwayat Pembelian?",
              "ms": "Apakah yang perlu diselaraskan dengan Sejarah Pembelian?",
              "fr": "Que doit être concilié l’historique des achats ?",
              "es": "¿Qué necesita conciliar el Historial de Compras?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gói, kỳ hạn, số tiền và trạng thái",
                  "en": "Plan, term, amount, and status",
                  "zh": "计划、期限、金额及状态",
                  "th": "แผน ระยะเวลา จํานวนเงิน และสถานะ",
                  "id": "Rencana, jangka waktu, jumlah, dan status",
                  "ms": "Pelan, tempoh, jumlah, dan status",
                  "fr": "Régime, terme, montant et statut",
                  "es": "Plan, plazo, importe y estado"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 21: Gói, kỳ hạn, số tiền và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 21: Plan, term, amount, and status is permission-safe and preserves an auditable record.",
              "zh": "情景21：包裹、期限、金额和状态是处理范围和保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 21: แพ็กเกจ ระยะเวลา จํานวนเงิน และสถานะ เป็นวิธีที่เหมาะสมในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 21: Paket, jangka waktu, jumlah, dan status adalah cara yang tepat untuk menangani lingkup dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 21: Pakej, tempoh, jumlah, dan status adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 21 : Le paquet, la durée, le montant et le statut sont la bonne façon de gérer la portée et de conserver la trace de rapprochement.",
              "es": "Escenario 21: Paquete, plazo, importe y estado son la forma correcta de gestionar el alcance y mantener el rastro de conciliación."
            }
          },
          {
            "question": {
              "vi": "Khóa này có dạy SYSTEM_ACCOUNTANT không?",
              "en": "Does this course train SYSTEM_ACCOUNTANT?",
              "zh": "这门课教 SYSTEM_ACCOUNTANT 吗？",
              "th": "คอร์สนี้สอน SYSTEM_ACCOUNTANT ไหม?",
              "id": "Apakah kursus ini mengajarkan SYSTEM_ACCOUNTANT ?",
              "ms": "Adakah kursus ini mengajar SYSTEM_ACCOUNTANT ?",
              "fr": "Ce cours enseigne-t-il SYSTEM_ACCOUNTANT ?",
              "es": "¿Este curso enseña SYSTEM_ACCOUNTANT ?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "没有",
                  "th": "ไม่มี",
                  "id": "Tidak ada",
                  "ms": "Tiada",
                  "fr": "Aucun",
                  "es": "Ninguno"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 22: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 22: No is permission-safe and preserves an auditable record.",
              "zh": "情景22：处理范围和保持收集轨迹的方法不对。",
              "th": "สถานการณ์ที่ 22: ไม่ใช่วิธีที่ถูกต้องในการจัดการช่วงและรักษาการติดตามการเรียงลําดับ",
              "id": "Skenario 22: Bukan cara yang tepat untuk menangani jarak dan mempertahankan jejak kolasi.",
              "ms": "Senario 22: Bukan cara yang betul untuk mengendalikan julat dan mengekalkan jejak pengumpulan.",
              "fr": "Scénario 22 : Ce n’est pas la bonne façon de gérer la plage et de garder la trace de collation.",
              "es": "Escenario 22: No es la forma correcta de manejar el rango y mantener la traza de colación."
            }
          },
          {
            "question": {
              "vi": "Sai lệch purchase nên báo kèm gì?",
              "en": "What identifies a purchase discrepancy?",
              "zh": "购买偏差应该报告哪些情况？",
              "th": "ควรรายงานอะไรเกี่ยวกับความเบี่ยงเบนของการซื้อ?",
              "id": "Apa yang harus dilaporkan untuk penyimpangan pembelian?",
              "ms": "Apa yang perlu dilaporkan untuk penyimpangan pembelian?",
              "fr": "Que faut-il signaler pour une déviation d’achat ?",
              "es": "¿Qué debe reportarse por desviación de compra?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mã giao dịch",
                  "en": "The transaction reference",
                  "zh": "象征",
                  "th": "สัญลักษณ์",
                  "id": "Simbol",
                  "ms": "Simbol",
                  "fr": "Symbole",
                  "es": "Símbolo"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 23: Mã giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 23: The transaction reference is permission-safe and preserves an auditable record.",
              "zh": "情景23：交易符号是处理区间并保持对账轨迹的正确方式。",
              "th": "สถานการณ์ที่ 23: สัญลักษณ์ธุรกรรมเป็นวิธีที่ถูกต้องในการจัดการช่วงราคาและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 23: Simbol transaksi adalah cara yang benar untuk menangani rentang dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 23: Simbol transaksi adalah cara yang betul untuk mengendalikan julat dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 23 : Le symbole de transaction est la bonne façon de gérer la plage et de conserver la trace de rapprochement.",
              "es": "Escenario 23: El símbolo de transacción es la forma correcta de gestionar el rango y mantener la traza de conciliación."
            }
          },
          {
            "question": {
              "vi": "Có dùng subscription để kết luận học phí đã trả không?",
              "en": "Can subscription history prove tuition payment?",
              "zh": "订阅是否可以用来支付已支付的学费？",
              "th": "การสมัครสมาชิกสามารถใช้ชําระค่าธรรมเนียมการศึกษาที่ชําระไปได้หรือไม่?",
              "id": "Apakah langganan digunakan untuk menyelesaikan biaya kuliah yang dibayar?",
              "ms": "Adakah langganan digunakan untuk menyelesaikan yuran pengajian yang telah dibayar?",
              "fr": "Les abonnements sont-ils utilisés pour finaliser les frais de scolarité payés ?",
              "es": "¿Se utilizan las suscripciones para concluir la matrícula pagada?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "没有",
                  "th": "ไม่มี",
                  "id": "Tidak ada",
                  "ms": "Tiada",
                  "fr": "Aucun",
                  "es": "Ninguno"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 24: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 24: No is permission-safe and preserves an auditable record.",
              "zh": "情景24：处理范围和保持对账追踪的方式不合适。",
              "th": "สถานการณ์ที่ 24: ไม่ใช่วิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 24: Bukan cara yang tepat untuk menangani cakupan dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 24: Bukan cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 24 : Ce n’est pas la bonne façon de gérer le périmètre et de garder la trace de rapprochement.",
              "es": "Escenario 24: No es la forma correcta de manejar el alcance y mantener el rastreo de conciliación."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-points-and-permissions",
      "title": {
        "vi": "Ví điểm và kiểm soát quyền xác nhận tiền",
        "en": "Points wallet and payment-confirmation control",
        "zh": "积分钱包与收款确认权限管控",
        "th": "กระเป๋าแต้มและการควบคุมสิทธิ์ยืนยันเงิน",
        "id": "Dompet poin dan kontrol konfirmasi pembayaran",
        "ms": "Dompet mata dan kawalan pengesahan bayaran",
        "fr": "Portefeuille de points et contrôle des validations",
        "es": "Cartera de puntos y control de validaciones"
      },
      "accessPolicy": "HYPER_ROOT",
      "lessons": [
        {
          "slug": "accountant-points-and-permissions",
          "title": {
            "vi": "Đối soát ví điểm và kiểm soát người xác nhận tiền",
            "en": "Reconcile the points wallet and review payment confirmers",
            "zh": "核对积分钱包并检查收款确认人",
            "th": "กระทบยอดกระเป๋าแต้มและตรวจผู้ยืนยันเงิน",
            "id": "Rekonsiliasi dompet poin dan tinjau konfirmasi pembayaran",
            "ms": "Rekonsiliasi dompet mata dan semak pengesah bayaran",
            "fr": "Rapprocher le portefeuille et contrôler les validateurs",
            "es": "Conciliar la cartera y revisar validadores"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Đối soát ví điểm và kiểm soát người xác nhận tiền\n\nKế toán đối soát ví điểm theo bảng kê và chứng từ, không sửa số dư trực tiếp. Quyền xác nhận chuyển khoản do chủ đơn vị cấu hình tại /admin/payment-permissions; kế toán kiểm danh sách người có quyền và tách nhiệm vụ, không tự mở quyền nếu không được giao. Ví điểm chỉ mở với COMPLEX và CENTER Hyper License.\n\n### Quy trình thao tác\n- Đối chiếu tổng phát hành, tổng sử dụng và tổng điều chỉnh theo kỳ.\n- Kiểm danh sách người xác nhận với chủ đơn vị; gỡ quyền ngay khi họ đổi vai trò.\n- Khi có chênh lệch, lập chứng từ điều chỉnh có lý do thay vì sửa tay.\n\n### Lỗi cần tránh\n- Đừng dùng ví điểm để trả lương hoặc cấn trừ học phí.\n- Đừng tự cấp quyền xác nhận tiền hoặc để một người vừa tạo vừa xác nhận cùng giao dịch.",
            "en": "## Reconcile the points wallet and review payment confirmers\n\nAccounting reconciles the points wallet from statements and evidence, never by editing balances directly. The owner configures bank-transfer confirmation at /admin/payment-permissions; accounting reviews who holds the right and checks separation of duties, without granting rights it does not own. The points wallet is available to COMPLEX and Hyper CENTER only.\n\n### Procedure\n- Reconcile total issued, total redeemed, and total adjustments per period.\n- Review the confirmer list with the owner; revoke access immediately when a role changes.\n- For any discrepancy, create a documented adjustment instead of editing manually.\n\n### Avoid\n- Do not use the points wallet for payroll or tuition offset.\n- Do not grant payment-confirmation rights yourself or let one person create and confirm the same transaction.",
            "zh": "## 核对积分钱包并检查收款确认人\n\n会计按报表和凭证核对积分钱包，不直接改余额。转账确认权限由业主在 /admin/payment-permissions 配置；会计检查持有人和职责分离，无授权不自行开通。积分钱包仅面向 COMPLEX 和 Hyper CENTER。\n\n### 操作步骤\n- 按周期核对发行总量、使用总量和调整总量。\n- 与业主核对确认人名单；角色变更时立即撤销权限。\n- 出现差异时创建有理由的调整凭证，不要手工改。\n\n### 常见错误\n- 不要用积分钱包发工资或抵扣学费。\n- 不要自行授予收款确认权限，也不要让同一人创建并确认同一交易。",
            "th": "## กระทบยอดกระเป๋าแต้มและตรวจผู้ยืนยันเงิน\n\nบัญชีกระทบยอดกระเป๋าแต้มจากรายงานและเอกสาร ไม่แก้ยอดโดยตรง เจ้าของตั้งค่าสิทธิ์ยืนยันการโอนที่ /admin/payment-permissions บัญชีตรวจผู้ถือสิทธิ์และการแยกหน้าที่ ไม่เปิดสิทธิ์เองหากไม่ได้รับมอบหมาย กระเป๋าแต้มเปิดเฉพาะ COMPLEX และ Hyper CENTER\n\n### ขั้นตอนการใช้งาน\n- กระทบยอดยอดออกทั้งหมด ยอดใช้ และการปรับปรุงรายงวด\n- ตรวจรายชื่อผู้ยืนยันกับเจ้าของ และถอดสิทธิ์ทันทีเมื่อเปลี่ยนบทบาท\n- เมื่อมียอดต่าง ให้สร้างเอกสารปรับปรุงพร้อมเหตุผลแทนการแก้มือ\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าใช้กระเป๋าแต้มจ่ายเงินเดือนหรือหักค่าเรียน\n- อย่ามอบสิทธิ์ยืนยันเงินเองหรือให้คนเดียวสร้างและยืนยันธุรกรรมเดียวกัน",
            "id": "## Rekonsiliasi dompet poin dan tinjau konfirmasi pembayaran\n\nAkuntansi merekonsiliasi dompet poin dari laporan dan bukti, bukan mengubah saldo langsung. Pemilik mengatur konfirmasi transfer di /admin/payment-permissions; akuntansi meninjau siapa yang memegang hak dan pemisahan tugas, tanpa memberikan hak yang bukan wewenangnya. Dompet poin hanya untuk COMPLEX dan Hyper CENTER.\n\n### Alur kerja\n- Rekonsiliasi total terbit, total terpakai, dan total penyesuaian per periode.\n- Tinjau daftar konfirmasi bersama pemilik; cabut akses segera saat peran berubah.\n- Saat ada selisih, buat penyesuaian berdokumen alih-alih mengedit manual.\n\n### Kesalahan umum\n- Jangan pakai dompet poin untuk gaji atau potong biaya.\n- Jangan memberikan hak konfirmasi sendiri atau membiarkan satu orang membuat dan mengonfirmasi transaksi yang sama.",
            "ms": "## Rekonsiliasi dompet mata dan semak pengesah bayaran\n\nAkauntan merekonsiliasi dompet mata daripada penyata dan bukti, bukan mengubah baki terus. Pemilik menetapkan pengesahan pindahan di /admin/payment-permissions; akauntan menyemak pemegang hak dan pemisahan tugas, tanpa memberi hak yang bukan bidangnya. Dompet mata hanya untuk COMPLEX dan Hyper CENTER.\n\n### Langkah kerja\n- Rekonsiliasi jumlah dikeluarkan, digunakan dan pelarasan setiap tempoh.\n- Semak senarai pengesah bersama pemilik; tarik akses segera apabila peranan berubah.\n- Apabila ada beza, cipta pelarasan berdokumen daripada mengedit manual.\n\n### Kesilapan biasa\n- Jangan guna dompet mata untuk gaji atau potongan yuran.\n- Jangan beri hak pengesahan sendiri atau biarkan satu orang mencipta dan mengesahkan transaksi sama.",
            "fr": "## Rapprocher le portefeuille et contrôler les validateurs\n\nLa comptabilité rapproche le portefeuille à partir des relevés, sans modifier les soldes. Le propriétaire configure la validation des virements sur /admin/payment-permissions ; la comptabilité contrôle les détenteurs et la séparation des tâches, sans accorder de droits hors de son périmètre. Le portefeuille est réservé à COMPLEX et Hyper CENTER.\n\n### Procédure\n- Rapprochez les points émis, utilisés et ajustés par période.\n- Revoyez la liste des validateurs avec le propriétaire ; retirez l’accès dès un changement de rôle.\n- En cas d’écart, créez un ajustement documenté au lieu de corriger à la main.\n\n### Erreurs à éviter\n- N’utilisez pas le portefeuille pour la paie ou les frais.\n- N’accordez pas vous-même les droits de validation et ne laissez pas une personne créer et valider la même transaction.",
            "es": "## Conciliar la cartera y revisar validadores\n\nContabilidad concilia la cartera con extractos y justificantes, sin editar saldos. El propietario configura la validación de transferencias en /admin/payment-permissions; contabilidad revisa quién tiene el permiso y la separación de funciones, sin conceder permisos que no le corresponden. La cartera es solo para COMPLEX y Hyper CENTER.\n\n### Procedimiento\n- Concilie puntos emitidos, canjeados y ajustados por periodo.\n- Revise la lista de validadores con el propietario; retire el acceso al cambiar el rol.\n- Si hay diferencias, cree un ajuste documentado en vez de editar a mano.\n\n### Errores a evitar\n- No use la cartera para nómina o matrícula.\n- No conceda permisos de validación ni deje que una persona cree y valide la misma transacción."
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
      "slug": "accountant-payroll-scope",
      "title": {
        "vi": "Payroll root và đề xuất chi nhánh",
        "en": "Root payroll and branch proposals",
        "zh": "Payroll 根和联盟推荐",
        "th": "Payroll คําแนะนํารากฐานและพันธมิตร",
        "id": "Payroll rekomendasi root dan afiliasi",
        "ms": "Payroll cadangan root dan affiliate",
        "fr": "Payroll recommandations de racines et d’affiliation",
        "es": "Payroll recomendaciones de raíces y afiliados"
      },
      "lessons": [
        {
          "slug": "accountant-payroll-root-and-branch",
          "title": {
            "vi": "Payroll root và đề xuất chi nhánh",
            "en": "Root payroll and branch proposals",
            "zh": "Payroll 根和联盟推荐",
            "th": "Payroll คําแนะนํารากฐานและพันธมิตร",
            "id": "Payroll rekomendasi root dan afiliasi",
            "ms": "Payroll cadangan root dan affiliate",
            "fr": "Payroll recommandations de racines et d’affiliation",
            "es": "Payroll recomendaciones de raíces y afiliados"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Payroll root và đề xuất chi nhánh\n\n### Quản lý bảng lương tại root\n\n#### Mục tiêu\n\nACCOUNTANT gắn tại root dùng Payroll để quản hợp đồng lương, kỳ lương, khoản cộng/trừ, đề xuất chi nhánh và phiếu lương trong phạm vi tenant. Các thao tác ghi yêu cầu gói có feature PAYROLL; nếu gói không có feature, dữ liệu cũ có thể đọc nhưng không tạo hoặc sửa mới.\n\n#### Màn hình và dữ liệu\n\nChuỗi kỳ lương là DRAFT, LOCKED, APPROVED rồi PAID. Root ACCOUNTANT được quản lý, duyệt LOCKED thành APPROVED và đánh dấu APPROVED thành PAID. PAID chỉ dùng sau khi tiền đã chuyển thật. Khoản cộng/trừ phải có nhãn và lý do kiểm lại được.\n\n#### Quy trình thao tác\n\n- Kiểm hợp đồng lương và đề xuất chi nhánh.\n- Tạo đúng kỳ và rà người nhận.\n- Hoàn thiện khoản cộng/trừ khi còn DRAFT.\n- Khóa kỳ sau khi số liệu ổn.\n- Duyệt rồi đánh dấu PAID theo chứng từ chuyển tiền.\n\n### Gửi đề xuất lương từ chi nhánh\n\n#### Mục tiêu\n\nACCOUNTANT tại chi nhánh không quản kỳ lương tổng. Khi root cấp capability PREPARE_BRANCH_PAYROLL, tài khoản dùng Payroll Preparation để gửi khoản đề xuất cho nhân sự thuộc chi nhánh và theo dõi kết quả duyệt.\n\n#### Màn hình và dữ liệu\n\nMỗi đề xuất có nhân sự, kỳ, loại khoản, số tiền, nhãn, ghi chú và trạng thái PENDING, APPROVED hoặc REJECTED. Đề xuất không tự trở thành tiền lương đã duyệt; root ACCOUNTANT hoặc chủ trung tâm xem xét trước khi đưa vào kỳ tổng.\n\n#### Quy trình thao tác\n\n- Chọn đúng nhân sự và kỳ.\n- Chọn loại khoản và nhập số tiền hợp lệ.\n- Ghi nhãn cùng lý do đủ đối chiếu.\n- Gửi một lần rồi theo dõi trạng thái.\n- Sửa nghiệp vụ theo phản hồi thay vì gửi bản trùng.\n\n### Lỗi cần tránh\n\n- Không sửa dòng sau khi kỳ đã khóa bằng đường vòng, không duyệt để đóng việc và không đánh dấu PAID trước khi chuyển tiền.\n- Không nói kế toán chi nhánh được khóa, duyệt hoặc chi kỳ lương.",
            "en": "## Root payroll and branch proposals\n\n### Manage payroll at root\n\n#### Goal\n\nA root ACCOUNTANT manages compensation, periods, additions, deductions, branch proposals, and payslips within the tenant. Writes require the PAYROLL plan feature; without it, existing data may remain readable while new writes are blocked.\n\n#### Screen and data\n\nThe period sequence is DRAFT, LOCKED, APPROVED, then PAID. Root ACCOUNTANT can manage, approve LOCKED, and mark APPROVED as PAID only after actual transfer. Every adjustment needs a reviewable label and reason.\n\n#### Operating workflow\n\n- Verify compensation and branch proposals.\n- Generate the correct period and payees.\n- Complete DRAFT adjustments.\n- Lock after reconciliation.\n- Approve and mark paid against transfer evidence.\n\n#### Mistakes to avoid\n\nDo not bypass a lock, approve merely to close work, or mark paid before transfer. Sensitive changes need a clear source and actor.\n\n### Submit payroll proposals from a branch\n\n#### Goal\n\nA branch ACCOUNTANT does not manage the master payroll period. With PREPARE_BRANCH_PAYROLL delegated by root, Payroll Preparation submits proposed items for branch staff and tracks review.\n\n#### Screen and data\n\nA proposal includes staff, period, item type, amount, label, note, and PENDING, APPROVED, or REJECTED status. It is not an approved payroll item until root review.\n\n#### Operating workflow\n\n- Select the right staff and period.\n- Choose item type and valid amount.\n- Add a reviewable label and reason.\n- Submit once and track status.\n- Respond to review rather than duplicate the proposal.\n\n#### Mistakes to avoid\n\nDo not claim branch Accounting can lock, approve, or pay the master period. A missing capability is correct authorization behavior.",
            "zh": "## Payroll 根和联盟推荐\n\n### 工资管理根源\n\n#### 目标\n\n 根挂载ACCOUNTANT 利用 Payroll 管理租户内的工资合同、工资周期、正负值、分支提案和工资单。编写需要带有功能 PAYROLL的包的操作;如果包没有功能，旧数据可以读取但不能创建或修改。 \n\n#### 屏幕与数据\n\n工资顺序依次 DRAFT、 LOCKED、 APPROVED ，然后 PAID。根 ACCOUNTANT 被管理、批准 LOCKED 成 APPROVED ，并标记 APPROVED 为 PAID。 PAID 仅在资金转账后使用。加减值必须有标签和可测试理由。 \n\n#### 操作流程\n\n- 核查薪资合同和分支提案。 \n- 按时创建并检查收件人。 \n- 在有 DRAFT时完成正负项。 \n- 锁定数据正常后的时间段。 \n- 根据汇款文件批准并标记 PAID 。 \n\n### 向分行提交一份薪资提案\n\n#### 目标\n\n 分行的ACCOUNTANT 不管理总薪资期。在确定能力级别 PREPARE_BRANCH_PAYROLL时，账户使用 Payroll 准备向分行人员发送提案并跟踪审批结果。 \n\n#### 屏幕与数据\n\n每个提案都有人员、期限、项目类型、数量、标签、注释以及 PENDING、 APPROVED 或 REJECTED状态。提案本身不会成为批准工资;在纳入总期限前，会经过根基 ACCOUNTANT 或中心业主审核。 \n\n#### 操作流程\n\n- 选择合适的人员和时间。 \n- 选择账户类型并输入有效金额。 \n- 标注时有足够的比较理由。 \n- 提交一次后跟踪状态。 \n- 根据反馈进行编辑操作，而不是发送重复副本。 \n\n### 要避免的错误\n\n- 在通过绕行锁定时间后不要纠正该线，不要批准关闭该工作，也不要在转账前标记 PAID 。 \n- 不要说分行会计被锁定、批准或支付工资。",
            "th": "## Payroll คําแนะนํารากฐานและพันธมิตร\n\n### การจัดการเงินเดือนที่รากฐาน\n\n#### วัตถุประสงค์\n\nACCOUNTANTที่เมานต์แบบ root จะใช้Payrollในการจัดการสัญญาเงินเดือน ช่วงเวลาเงินเดือน บวก/ลบ ข้อเสนอสาขา และสลิปเงินเดือนภายในผู้เช่าการเขียนคําสั่งที่ต้องใช้แพ็กเกจที่มีฟีเจอร์PAYROLL;ถ้าแพ็กเกจไม่มีฟีเจอร์ ข้อมูลเก่าสามารถอ่านได้แต่ไม่สามารถสร้างหรือแก้ไขได้ \n\n#### หน้าจอและข้อมูล\n\nลําดับเงินเดือนคือ DRAFT, LOCKED, APPROVED และ PAIDACCOUNTANT root จะถูกจัดการ อนุมัติLOCKEDAPPROVED และทําเครื่องหมายAPPROVEDเป็น PAIDPAIDจะใช้หลังจากโอนเงินแล้วบวก/ลบต้องมีป้ายกํากับและเหตุผลในการตรวจสอบ \n\n#### กระบวนการปฏิบัติการ\n\n- ตรวจสอบสัญญาเงินเดือนและข้อเสนอสาขา \n- สร้างงานตรงเวลาและตรวจสอบผู้รับ \n- เติมบวก/ลบเมื่อมีDRAFT\n- ล็อกช่วงเวลาหลังจากข้อมูลถูกต้อง \n- อนุมัติและทําเครื่องหมายPAIDตามเอกสารการโอนเงิน \n\n### ส่งข้อเสนอเงินเดือนจากสาขา\n\n#### วัตถุประสงค์\n\nACCOUNTANTที่สาขาจะไม่จัดการช่วงเวลาเงินเดือนรวมเมื่อรูทระดับความสามารถPREPARE_BRANCH_PAYROLLบัญชีจะใช้ Payroll Preparation เพื่อส่งข้อเสนอไปยังเจ้าหน้าที่สาขาและติดตามผลการอนุมัติ \n\n#### หน้าจอและข้อมูล\n\nแต่ละข้อเสนอมีบุคลากร ระยะเวลา ประเภทรายการ จํานวนเงิน ฉลาก โน้ต และสถานะPENDINGAPPROVED หรือREJECTEDข้อเสนอจะไม่กลายเป็นค่าจ้างที่ได้รับการอนุมัติเอง;จะได้รับการตรวจสอบโดยเจ้าของACCOUNTANTรากหรือศูนย์ก่อนที่จะรวมอยู่ในระยะเวลารวม \n\n#### กระบวนการปฏิบัติการ\n\n- เลือกบุคลากรและช่วงเวลาที่เหมาะสม \n- เลือกประเภทบัญชีและกรอกจํานวนเงินที่ถูกต้อง \n- การติดฉลากพร้อมเหตุผลที่เพียงพอสําหรับการเปรียบเทียบ \n- ส่งข้อมูลครั้งเดียวแล้วติดตามสถานะ \n- แก้ไขการดําเนินการตามข้อเสนอแนะ แทนที่จะส่งสําเนาซ้ํา \n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\n- อย่าแก้ไขบรรทัดหลังจากที่งวดถูกล็อกด้วยทางอ้อม ไม่อนุมัติให้ปิดงาน และอย่าทําเครื่องหมายPAIDก่อนโอนเงิน \n- อย่าบอกว่านักบัญชีสาขาถูกล็อก อนุมัติ หรือได้รับเงินเดือนแล้ว",
            "id": "## Payroll rekomendasi root dan afiliasi\n\n### Manajemen penggajian pada akar\n\n#### Tujuan\n\nACCOUNTANT root-mounted menggunakan Payroll untuk mengelola kontrak penggajian, periode penggajian, plus/minus, proposal cabang, dan slip gaji dalam tenant. Tulis operasi yang memerlukan paket dengan fitur PAYROLL; jika paket tidak memiliki fitur, data lama dapat dibaca tetapi tidak dibuat atau dimodifikasi. \n\n#### Layar dan data\n\nUrutan penggajian adalah DRAFT, LOCKED, APPROVED lalu PAID. Root ACCOUNTANT dikelola, disetujui LOCKED menjadi APPROVED , dan ditandai APPROVED sebagai PAID. PAID hanya digunakan setelah uang ditransfer. Plus/minus harus memiliki label dan alasan untuk pengujian. \n\n#### Proses Operasi\n\n- Periksa kontrak gaji dan proposal cabang. \n- Buat tepat waktu dan periksa penerima. \n- Selesaikan nilai plus/minus jika ada DRAFT. \n- Kunci periode setelah data disetujui. \n- Setujui dan tandai PAID sesuai dengan dokumen remitansi. \n\n### Kirimkan proposal gaji dari cabang\n\n#### Tujuan\n\nACCOUNTANT di cabang tidak mengelola total periode gaji. Saat melakukan rooting pada tingkat kapabilitas PREPARE_BRANCH_PAYROLL, akun menggunakan Payroll Preparation untuk mengirimkan proposal kepada personel cabang dan melacak hasil persetujuan. \n\n#### Layar dan data\n\nSetiap proposal memiliki status personel, periode, jenis barang, jumlah, label, catatan, dan status PENDING, APPROVED , atau REJECTED. Proposal sendiri tidak menjadi upah yang disetujui; tinjauan ACCOUNTANT akar atau pemilik pusat sebelum dimasukkan dalam total periode. \n\n#### Proses Operasi\n\n- Pilih personel dan periode yang tepat. \n- Pilih jenis rekening dan masukkan jumlah yang valid. \n- Pelabelan dengan alasan yang cukup untuk perbandingan. \n- Kirim sekali lalu lacak statusnya. \n- Operasi edit sesuai umpan balik, bukan mengirim salinan duplikat. \n\n### Kesalahan yang harus dihindari\n\n- Jangan koreksi baris setelah periode dikunci dengan jalur memutar, jangan menyetujui penutupan pekerjaan, dan jangan tandai PAID sebelum mentransfer uang. \n- Jangan katakan bahwa akuntan cabang dikunci, disetujui, atau dibayar untuk penggajian.",
            "ms": "## Payroll cadangan root dan affiliate\n\n### Pengurusan gaji di akar umbi\n\n#### Objektif\n\nACCOUNTANT root-mounted menggunakan Payroll untuk mengurus kontrak gaji, tempoh gaji, plus/minus, cadangan cabang, dan slip gaji dalam tenant. Tulis operasi yang memerlukan pakej dengan ciri PAYROLL; jika pakej tidak mempunyai ciri, data lama boleh dibaca tetapi tidak boleh dicipta atau diubah. \n\n#### Skrin dan data\n\nUrutan gaji adalah DRAFT, LOCKED, APPROVED dan kemudian PAID. Root ACCOUNTANT diuruskan, diluluskan LOCKED ke dalam APPROVED , dan ditandakan APPROVED sebagai PAID. PAID hanya digunakan selepas wang dipindahkan. Tambah/tolak mesti mempunyai label dan sebab untuk pengujian. \n\n#### Proses Operasi\n\n- Semak kontrak gaji dan cadangan cawangan. \n- Cipta tepat pada masanya dan semak penerima. \n- Lengkapkan nilai plus/minus apabila terdapat DRAFT. \n- Kunci tempoh selepas data dibenarkan. \n- Kelulusan dan tandakan PAID mengikut dokumen penghantaran. \n\n### Hantar cadangan gaji dari cawangan\n\n#### Objektif\n\nACCOUNTANT di cawangan tidak menguruskan jumlah tempoh gaji. Apabila menumpukan PREPARE_BRANCH_PAYROLLtahap keupayaan, akaun menggunakan Payroll Preparation untuk menghantar cadangan kepada kakitangan cawangan dan menjejak hasil kelulusan. \n\n#### Skrin dan data\n\nSetiap cadangan mempunyai status kakitangan, tempoh, jenis item, jumlah, label, nota, dan status PENDING, APPROVED , atau REJECTED. Cadangan itu sendiri tidak menjadi gaji yang diluluskan; semakan ACCOUNTANT akar atau pemilik pusat sebelum dimasukkan dalam tempoh keseluruhan. \n\n#### Proses Operasi\n\n- Pilih kakitangan dan tempoh yang tepat. \n- Pilih jenis akaun dan masukkan jumlah yang sah. \n- Pelabelan dengan alasan yang mencukupi untuk perbandingan. \n- Hantar sekali dan kemudian jejak status. \n- Edit operasi mengikut maklum balas dan bukannya menghantar salinan berganda. \n\n### Kesilapan yang perlu dielakkan\n\n- Jangan betulkan barisan selepas tempoh dikunci dengan lentaran, jangan luluskan penutupan kerja, dan jangan tandakan PAID sebelum memindahkan wang. \n- Jangan katakan bahawa akauntan cawangan dikunci, diluluskan, atau dibayar untuk gaji.",
            "fr": "## Payroll Recommandations de racines et d’affiliation\n\n### Gestion de la paie à la racine\n\n#### Objectifs\n\n LeACCOUNTANT monté sur la racine utilise le Payroll pour gérer les contrats de paie, les périodes de paie, les plus/moins, les propositions d’agences et les fiches de paie au sein du locataire. Écrivez des opérations nécessitant un package avec une fonctionnalité PAYROLL; si le package ne possède pas de fonctionnalité, les anciennes données peuvent être lues mais pas créées ou modifiées. \n\n#### Écrans et données\n\nLa séquence de paie est DRAFT, LOCKED, APPROVED puis PAID. La ACCOUNTANT racine est gérée, approuvée LOCKED dans APPROVED , et marquée APPROVED comme PAID. PAID n’est utilisée qu’après le transfert de l’argent. Le plus/moins doit avoir une étiquette et une raison de la testabilité. \n\n#### Processus d’opération\n\n- Vérifier les contrats salariaux et les propositions de succursale. \n- Créer à temps et vérifier les destinataires. \n- Compléter le plus/moins lorsqu’il y a DRAFT. \n- Verrouillez la période après que les données soient acceptables. \n- Approuver et noter PAID selon le document de transfert. \n\n### Soumettre une proposition de salaire de la succursale\n\n#### Objectifs\n\nACCOUNTANT à la succursale ne gère pas la période totale de salaire. Lors de l’enracinement du niveau de capacité PREPARE_BRANCH_PAYROLL, le compte utilise Payroll Préparation pour envoyer des propositions au personnel de la succursale et suivre les résultats d’approbation. \n\n#### Écrans et données\n\nChaque proposition comporte le personnel, la période, le type d’article, le montant, l’étiquette, la note, ainsi que le statut de PENDING, APPROVED ou REJECTED. Les propositions ne deviennent pas elles-mêmes des salaires approuvés ; la ACCOUNTANT de racine ou le propriétaire du centre examinent avant d’être incluses dans la période totale. \n\n#### Processus d’opération\n\n- Choisir le bon personnel et la bonne période. \n- Sélectionner le type de compte et entrer le montant valide. \n- Étiquetage avec des raisons suffisantes de comparaison. \n- Soumettre une fois puis suivre le statut. \n- Modifier les opérations selon les retours au lieu d’envoyer des copies en double. \n\n### Erreurs à éviter\n\n- Ne pas corriger la ligne après que la période a été verrouillée par un détour, ne pas approuver la fermeture du chantier, et ne pas marquer PAID avant de transférer de l’argent. \n- Ne dites pas que les comptables d’agence sont verrouillés, approuvés ou payés pour la paie.",
            "es": "## Payroll Recomendaciones de raíces y afiliados\n\n### La gestión de nóminas en la raíz\n\n#### Objetivos\n\n ElACCOUNTANT montado en la raíz utiliza el Payroll para gestionar contratos de nómina, periodos de nómina, plus/minus, propuestas de sucursales y nóminas dentro del tenant. Escribe operaciones que requieran un paquete con una característica PAYROLL; si el paquete no tiene una funcionalidad, los datos antiguos pueden leerse pero no crearse ni modificarse. \n\n#### Pantallas y datos\n\nLa secuencia de nóminas es DRAFT, LOCKED, APPROVED y luego PAID. La ACCOUNTANT raíz se gestiona, se aprueba LOCKED en APPROVED y se marca APPROVED como PAID. PAID solo se usa después de que el dinero ha sido transferido. El plus/minus debe tener una etiqueta y una razón para la teabilidad. \n\n#### Proceso de Operación\n\n- Revisa los contratos salariales y las propuestas de sucursal. \n- Crear a tiempo y comprobar los destinatarios. \n- Completar el plus/minus cuando haya DRAFT. \n- Bloquea el periodo después de que los datos estén bien. \n- Aprobar y marcar PAID según el documento de remesa. \n\n### Presenta una propuesta salarial de la sucursal\n\n#### Objetivos\n\nACCOUNTANT en la sucursal no gestiona el periodo salarial total. Al rootear el nivel de capacidad PREPARE_BRANCH_PAYROLL, la cuenta utiliza Payroll Preparación para enviar propuestas al personal de la sucursal y hacer seguimiento de los resultados de aprobación. \n\n#### Pantallas y datos\n\nCada propuesta tiene personal, periodo, tipo de artículo, cantidad, etiqueta, nota y estatus de PENDING, APPROVED o REJECTED. Las propuestas no se convierten en salarios aprobados; la revisión raíz ACCOUNTANT o el propietario del centro antes de su inclusión en el periodo total. \n\n#### Proceso de Operación\n\n- Elegir al personal y periodo adecuados. \n- Seleccionar el tipo de cuenta e introducir la cantidad válida. \n- Etiquetado con razones suficientes para comparar. \n- Envía una vez y luego sigue el estado. \n- Editar las operaciones según la retroalimentación en lugar de enviar copias duplicadas. \n\n### Errores que evitar\n\n- No corregir la línea después de que el periodo haya sido bloqueado con un desvío, no aprobar el cierre del trabajo y no marcar PAID antes de transferir dinero. \n- No digas que los contables de sucursal están bloqueados, aprobados o pagados por nóminas."
          },
          "practicePath": "/admin/payroll",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "打开练习界面",
            "th": "เปิดหน้าจอฝึกซ้อม",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 600
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Ai dùng bảng lương tổng tại root?",
              "en": "Who uses master payroll at root?",
              "zh": "谁在根源使用总工资？",
              "th": "ใครใช้เงินเดือนขั้นต้นที่ root?",
              "id": "Siapa yang menggunakan penggajian kotor di akar?",
              "ms": "Siapa yang menggunakan gaji kasar di akar umbi?",
              "fr": "Qui utilise la masse salariale brute à la racine ?",
              "es": "¿Quién utiliza la nómina bruta en la raíz?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chủ trung tâm hoặc ACCOUNTANT root",
                  "en": "The center owner or root ACCOUNTANT",
                  "zh": "中心 ACCOUNTANT 或根",
                  "th": "ACCOUNTANTศูนย์กลางหรือราก",
                  "id": "Sentral atau akar ACCOUNTANT",
                  "ms": "Pusat atau akar ACCOUNTANT",
                  "fr": "Centrale ou racine ACCOUNTANT",
                  "es": "Centrales o ACCOUNTANT raíz"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 25: Chủ trung tâm hoặc ACCOUNTANT root là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 25: The center owner or root ACCOUNTANT is permission-safe and preserves an auditable record.",
              "zh": "场景25：中央主 ACCOUNTANT 或根是处理范围并保持整合轨迹的正确方式。",
              "th": "สถานการณ์ที่ 25: ACCOUNTANT master หรือ root กลางเป็นวิธีที่ถูกต้องในการจัดการช่วงและรักษา collation trace",
              "id": "Skenario 25: Master pusat atau root ACCOUNTANT adalah cara yang benar untuk menangani rentang dan menjaga jejak kolasi.",
              "ms": "Senario 25: Master pusat atau ACCOUNTANT akar adalah cara yang betul untuk mengendalikan julat dan mengekalkan jejak kolasi.",
              "fr": "Scénario 25 : Le maître central ou ACCOUNTANT racine est la bonne façon de gérer la plage et de conserver la trace de collation.",
              "es": "Escenario 25: El maestro central o ACCOUNTANT raíz es la forma correcta de manejar el rango y mantener la traza de colación."
            }
          },
          {
            "question": {
              "vi": "Chuỗi trạng thái kỳ lương đúng là gì?",
              "en": "What is the payroll status sequence?",
              "zh": "正确的工资周期状态顺序是什么？",
              "th": "ลําดับสถานะของช่วงเวลาเงินเดือนที่ถูกต้องคืออะไร?",
              "id": "Apa urutan status periode gaji yang benar?",
              "ms": "Apakah urutan status tempoh gaji yang betul?",
              "fr": "Quelle est la séquence correcte de statut de période de salaire ?",
              "es": "¿Cuál es la secuencia correcta de estado del periodo salarial?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "DRAFT → LOCKED → APPROVED → PAID",
                  "en": "DRAFT to LOCKED to APPROVED to PAID",
                  "zh": "DRAFT → LOCKED → APPROVED → PAID",
                  "th": "DRAFT → LOCKED → APPROVED → PAID",
                  "id": "DRAFT → LOCKED → APPROVED → PAID",
                  "ms": "DRAFT → LOCKED → APPROVED → PAID",
                  "fr": "DRAFT → LOCKED → APPROVED → PAID",
                  "es": "DRAFT → LOCKED → APPROVED → PAID"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 26: DRAFT → LOCKED → APPROVED → PAID là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 26: DRAFT to LOCKED to APPROVED to PAID is permission-safe and preserves an auditable record.",
              "zh": "情景26： DRAFT → LOCKED → APPROVED → PAID 是处理示波器和保持整合跟踪的正确方式。",
              "th": "สถานการณ์ที่ 26: DRAFT → LOCKED → APPROVED → PAID คือวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการรวบรวมข้อมูล",
              "id": "Skenario 26: DRAFT → LOCKED → APPROVED → PAID cara yang tepat untuk menangani scope dan menjaga jejak kolasi.",
              "ms": "Senario 26: DRAFT → LOCKED → APPROVED → PAID cara yang betul untuk mengendalikan skop dan mengekalkan jejak pengumpulan.",
              "fr": "Scénario 26 : DRAFT → LOCKED → APPROVED → PAID est la bonne façon de gérer le scope tout en conservant la trace de collation.",
              "es": "Escenario 26: DRAFT → LOCKED → APPROVED → PAID es la forma correcta de manejar el alcance y mantener la traza de la colación."
            }
          },
          {
            "question": {
              "vi": "Khi nào đánh dấu PAID?",
              "en": "When is PAID marked?",
              "zh": "什么时候标记 PAID？",
              "th": "ควรทําเครื่องหมายเมื่อไหร่ PAID?",
              "id": "Kapan harus menandai PAID?",
              "ms": "Bila untuk menandakan PAID?",
              "fr": "Quand PAIDmarquer ?",
              "es": "¿Cuándo marcar PAID?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Sau khi tiền đã chuyển thật",
                  "en": "After money was actually transferred",
                  "zh": "资金转账后",
                  "th": "หลังจากโอนเงินแล้ว",
                  "id": "Setelah uang ditransfer",
                  "ms": "Selepas wang dipindahkan",
                  "fr": "Après le transfert de l’argent",
                  "es": "Después de que el dinero haya sido transferido"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 27: Sau khi tiền đã chuyển thật là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 27: After money was actually transferred is permission-safe and preserves an auditable record.",
              "zh": "情景27：资金转账后，处理方式是正确的，并保持和解痕迹。",
              "th": "สถานการณ์ที่ 27: หลังจากโอนเงินแล้ว นี่คือวิธีที่ถูกต้องในการจัดการอย่างเหมาะสมและรักษาร่องรอยของการกระทบยอด",
              "id": "Skenario 27: Setelah uang ditransfer, cara yang tepat adalah untuk mengatasinya dengan tingkat yang tepat dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 27: Selepas wang dipindahkan, ia adalah cara yang betul untuk mengendalikannya pada tahap yang betul dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 27 : Après le transfert de l’argent, c’est la bonne façon de le gérer dans la bonne mesure et de conserver les traces de la réconciliation.",
              "es": "Escenario 27: Después de que el dinero ha sido transferido, es la forma correcta de gestionarlo en la medida adecuada y mantener las huellas de la reconciliación."
            }
          },
          {
            "question": {
              "vi": "ACCOUNTANT chi nhánh cần gì để chuẩn bị payroll?",
              "en": "What enables branch payroll preparation?",
              "zh": "ACCOUNTANT 联盟需要为工资发放做哪些准备？",
              "th": "พันธมิตรACCOUNTANTต้องเตรียมตัวอะไรบ้างสําหรับการชําระเงินเดือน?",
              "id": "Apa yang perlu dipersiapkan oleh afiliasi ACCOUNTANT untuk penggajian?",
              "ms": "Apa yang ACCOUNTANT afiliasi perlukan untuk bersedia menghadapi penggajian?",
              "fr": "De quoi ACCOUNTANT affiliés ont-ils besoin pour préparer une paie ?",
              "es": "¿Qué necesitan ACCOUNTANT afiliados para prepararse para una nómina?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "PREPARE_BRANCH_PAYROLL",
                  "en": "The PREPARE_BRANCH_PAYROLL capability",
                  "zh": "PREPARE_BRANCH_PAYROLL",
                  "th": "PREPARE_BRANCH_PAYROLL",
                  "id": "PREPARE_BRANCH_PAYROLL",
                  "ms": "PREPARE_BRANCH_PAYROLL",
                  "fr": "PREPARE_BRANCH_PAYROLL",
                  "es": "PREPARE_BRANCH_PAYROLL"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 28: PREPARE_BRANCH_PAYROLL là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 28: The PREPARE_BRANCH_PAYROLL capability is permission-safe and preserves an auditable record.",
              "zh": "情景28： PREPARE_BRANCH_PAYROLL 是处理范围和保持比较追踪的正确方式。",
              "th": "สถานการณ์ที่ 28: PREPARE_BRANCH_PAYROLL คือวิธีที่เหมาะสมในการจัดการกับขอบเขตและรักษาการติดตามการเปรียบเทียบ",
              "id": "Skenario 28: PREPARE_BRANCH_PAYROLL cara yang tepat untuk menangani scope dan menjaga jejak perbandingan.",
              "ms": "Senario 28: PREPARE_BRANCH_PAYROLL cara yang betul untuk mengendalikan skop dan mengekalkan jejak perbandingan.",
              "fr": "Scénario 28 : PREPARE_BRANCH_PAYROLL est la bonne façon de gérer la portée et de garder la trace de comparaison.",
              "es": "Escenario 28: PREPARE_BRANCH_PAYROLL es la forma correcta de manejar el alcance y mantener la traza de comparación."
            }
          },
          {
            "question": {
              "vi": "Đề xuất PENDING có phải kỳ đã duyệt không?",
              "en": "Is a PENDING proposal approved payroll?",
              "zh": "PENDING提案是批准期吗？",
              "th": "ข้อเสนอ PENDING เป็นช่วงเวลาที่ได้รับการอนุมัติหรือไม่?",
              "id": "Apakah proposal PENDING merupakan periode yang disetujui?",
              "ms": "Adakah cadangan PENDING tempoh yang diluluskan?",
              "fr": "La proposition est-elle PENDING période approuvée ?",
              "es": "¿Es PENDING propuesta un periodo aprobado?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "没有",
                  "th": "ไม่มี",
                  "id": "Tidak ada",
                  "ms": "Tiada",
                  "fr": "Aucun",
                  "es": "Ninguno"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 29: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 29: No is permission-safe and preserves an auditable record.",
              "zh": "情景29：处理范围和保持整合轨迹的方式不对。",
              "th": "สถานการณ์ที่ 29: ไม่ใช่วิธีที่ถูกต้องในการจัดการช่วงและรักษาการติดตามการเรียงลําดับ",
              "id": "Skenario 29: Bukan cara yang tepat untuk menangani jarak dan mempertahankan jejak kolasi.",
              "ms": "Senario 29: Bukan cara yang betul untuk mengendalikan julat dan mengekalkan jejak kolasi.",
              "fr": "Scénario 29 : Ce n’est pas la bonne façon de gérer la plage et de garder la trace de collation.",
              "es": "Escenario 29: No es la forma correcta de manejar el rango y mantener la traza de colación."
            }
          },
          {
            "question": {
              "vi": "Thao tác ghi payroll phụ thuộc gì?",
              "en": "What gates payroll writes?",
              "zh": "工资记录依赖什么？",
              "th": "การบันทึกเงินเดือนขึ้นอยู่กับอะไร?",
              "id": "Pencatatan penggajian bergantung pada apa?",
              "ms": "Apa yang menjadi asas pencatatan gaji?",
              "fr": "De quoi dépend l’enregistrement de la paie ?",
              "es": "¿De qué depende la grabación de nóminas?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Feature PAYROLL của gói",
                  "en": "The plan's PAYROLL feature",
                  "zh": "该套餐的功能 PAYROLL",
                  "th": "คุณสมบัติ PAYROLL ของแพ็กเกจ",
                  "id": "Fitur PAYROLL paket",
                  "ms": "Ciri PAYROLL pakej",
                  "fr": "PAYROLL caractéristiques du package",
                  "es": "PAYROLL característica del paquete"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 30: Feature PAYROLL của gói là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 30: The plan's PAYROLL feature is permission-safe and preserves an auditable record.",
              "zh": "情景30：包的功能 PAYROLL 是正确处理范围并保持对账跟踪。",
              "th": "สถานการณ์ที่ 30: คุณสมบัติ PAYROLL ของแพ็กเกจคือการจัดการช่วงข้อมูลอย่างถูกต้องและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 30: Fitur PAYROLL paket adalah penanganan rentang yang benar dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 30: Ciri PAYROLL pakej ialah pengendalian julat yang betul dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 30 : La PAYROLL de fonctionnalité du package est la gestion correcte de la plage et le maintien de la trace de rapprochement.",
              "es": "Escenario 30: La PAYROLL característica del paquete es el manejo correcto del rango y mantener la traza de conciliación."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-my-payslip",
      "title": {
        "vi": "Phiếu lương cá nhân và bảo mật",
        "en": "Personal payslip and privacy",
        "zh": "个人及保密工资单",
        "th": "สลิปเงินเดือนส่วนตัวและเก็บเป็นความลับ",
        "id": "Slip gaji pribadi dan rahasia",
        "ms": "Slip gaji peribadi dan sulit",
        "fr": "Fiches de paie personnelles et confidentielles",
        "es": "Recibos de nómina personales y confidenciales"
      },
      "lessons": [
        {
          "slug": "accountant-my-payslip",
          "title": {
            "vi": "Phiếu lương cá nhân và bảo mật",
            "en": "Personal payslip and privacy",
            "zh": "个人及保密工资单",
            "th": "สลิปเงินเดือนส่วนตัวและเก็บเป็นความลับ",
            "id": "Slip gaji pribadi dan rahasia",
            "ms": "Slip gaji peribadi dan sulit",
            "fr": "Fiches de paie personnelles et confidentielles",
            "es": "Recibos de nómina personales y confidenciales"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Phiếu lương cá nhân và bảo mật\n\n### Xem và tải phiếu lương của mình\n\n#### Mục tiêu\n\nACCOUNTANT cũng là nhân viên nên có màn My Payslip riêng. Đây là nơi xem thu nhập của chính mình, tách khỏi Payroll dùng để quản lý lương của tenant. Danh sách chỉ công bố các kỳ phù hợp; dữ liệu người khác không được mở từ màn tự phục vụ.\n\n#### Màn hình và dữ liệu\n\nMở đúng tháng và đối chiếu lương cơ bản, phụ cấp, hoa hồng, thưởng, điều chỉnh, khấu trừ, tổng thu nhập và thực nhận. APPROVED nghĩa số liệu đã duyệt nhưng chưa khẳng định tiền đã chuyển; PAID mới ghi nhận đã trả.\n\n#### Quy trình thao tác\n\n- Mở My Payslip thay vì Payroll tổng.\n- Chọn đúng kỳ và đọc trạng thái.\n- Đối chiếu từng dòng với tổng gross/net.\n- Tải PDF khi thật sự cần.\n- Báo sai lệch bằng kỳ lương và tên khoản cụ thể.\n\n### Lỗi cần tránh\n\n- Phiếu lương là dữ liệu riêng tư.",
            "en": "## Personal payslip and privacy\n\n### View and download my payslip\n\n#### Goal\n\nACCOUNTANT is also an employee and has a separate My Payslip screen. It shows the signed-in user's income and is distinct from tenant payroll management. Self-service does not expose another person's payslip.\n\n#### Screen and data\n\nOpen the correct month and reconcile base pay, allowance, commission, bonus, adjustment, deduction, gross, and net. APPROVED means figures were approved; PAID records payment.\n\n#### Operating workflow\n\n- Use My Payslip rather than master Payroll.\n- Select the period and read status.\n- Reconcile each item and gross/net.\n- Download PDF only when needed.\n- Report the period and item for a discrepancy.\n\n#### Mistakes to avoid\n\nPayslips are private. Do not share them, access another person's record, or leave a file on a shared device. Delete it and sign out after public-device use.",
            "zh": "## 个人和机密工资单\n\n### 查看并下载您的工资单\n\n#### 目标\n\nACCOUNTANT 也是员工，所以他们有自己的 My Payslip 。他们在这里查看自己的收入，而不是用来管理租户工资的 Payroll 。名单只公布相关期间;其他人的数据不会从自助界面打开。 \n\n#### 屏幕与数据\n\n准时开门，比较基本工资、津贴、佣金、奖金、调整、扣除、总收入和实际收入。 APPROVED 表示批准的数据尚未确认，但资金已转账; PAID 记录为已支付。 \n\n#### 操作流程\n\n- 开启 My Payslip 而不是 Payroll 总。 \n- 选择正确的时间段并阅读状态。 \n- 将每条线与总总和对比。 \n- 需要时下载 PDF 。 \n- 报告与薪资期间及具体项目名称的差异。 \n\n### 要避免的错误\n\n- 工资单是私人数据。",
            "th": "## สลิปเงินเดือนส่วนตัวและเป็นความลับ\n\n### ดูและดาวน์โหลดสลิปเงินเดือนของคุณ\n\n#### วัตถุประสงค์\n\nACCOUNTANT ยังเป็นพนักงาน ดังนั้นพวกเขาจึงมี My Payslip ของตัวเองนี่คือที่ที่พวกเขาดูรายได้ของตนเอง แยกจาก Payroll ที่ใช้จัดการเงินเดือนของผู้เช่ารายการจะเผยแพร่เฉพาะช่วงเวลาที่เกี่ยวข้องเท่านั้น;ข้อมูลของผู้อื่นจะไม่ถูกเปิดจากหน้าจอบริการตนเอง \n\n#### หน้าจอและข้อมูล\n\nเปิดให้ตรงเวลาและเปรียบเทียบเงินเดือนพื้นฐาน เบี้ยเลี้ยง ค่าคอมมิชชั่น โบนัส การปรับเปลี่ยน หักลดหย่อน รายได้รวม และรายรับจริง APPROVED หมายความว่าข้อมูลที่ได้รับการอนุมัติยังไม่ได้รับการยืนยัน แต่เงินได้ถูกโอนแล้ว PAID บันทึกว่าได้จ่ายแล้ว \n\n#### กระบวนการปฏิบัติการ\n\n- เปิด My Payslip แทนที่จะเป็น Payroll รวม \n- เลือกช่วงเวลาที่ถูกต้องและอ่านสถานะ \n- เปรียบเทียบแต่ละบรรทัดกับยอดรวม/สุทธิ \n- ดาวน์โหลด PDF เมื่อคุณต้องการจริง ๆ \n- รายงานความไม่สอดคล้องกันระหว่างระยะเวลาเงินเดือนและชื่อของรายการเฉพาะ \n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\n- สลิปเงินเดือนเป็นข้อมูลส่วนตัว",
            "id": "## Slip gaji pribadi dan rahasia\n\n### Lihat dan unduh slip gaji Anda\n\n#### Tujuan\n\nACCOUNTANT juga merupakan karyawan, jadi mereka memiliki My Payslip sendiri. Di sinilah mereka melihat pendapatan mereka sendiri, terpisah dari Payroll yang digunakan untuk mengelola gaji penyewa. Daftar hanya mempublikasikan periode yang relevan; data orang lain tidak dibuka dari layar swalayan. \n\n#### Layar dan data\n\nBuka tepat waktu dan bandingkan gaji pokok, tunjangan, komisi, bonus, penyesuaian, pengurangan, total pendapatan, dan penerimaan aktual. APPROVED berarti data yang disetujui belum dikonfirmasi tetapi uang telah ditransfer; PAID tercatat bahwa uang telah dibayarkan. \n\n#### Proses Operasi\n\n- Buka My Payslip bukan Payroll total. \n- Pilih periode yang benar dan baca statusnya. \n- Bandingkan setiap baris dengan total kotor/bersih. \n- Unduh PDF saat Anda benar-benar membutuhkannya. \n- Melaporkan perbedaan dengan periode gaji dan nama item spesifik. \n\n### Kesalahan yang harus dihindari\n\n- Slip gaji adalah data pribadi.",
            "ms": "## Slip gaji peribadi dan sulit\n\n### Lihat dan muat turun slip gaji anda\n\n#### Objektif\n\nACCOUNTANT juga seorang pekerja, jadi mereka mempunyai My Payslip sendiri. Di sinilah mereka melihat pendapatan mereka sendiri, berasingan daripada Payroll yang digunakan untuk menguruskan gaji penyewa. Senarai hanya menerbitkan tempoh yang berkaitan; data orang lain tidak dibuka dari skrin layan diri. \n\n#### Skrin dan data\n\nBuka tepat pada masanya dan bandingkan gaji asas, elaun, komisen, bonus, pelarasan, potongan, jumlah pendapatan dan hasil sebenar. APPROVED bermaksud data yang diluluskan belum disahkan tetapi wang telah dipindahkan; PAID direkodkan bahawa ia telah dibayar. \n\n#### Proses Operasi\n\n- Buka My Payslip dan bukannya Payroll keseluruhan. \n- Pilih tempoh yang betul dan baca status. \n- Bandingkan setiap baris dengan jumlah kasar/bersih. \n- Muat turun PDF apabila anda benar-benar memerlukannya. \n- Melaporkan perbezaan dengan tempoh gaji dan nama item tertentu. \n\n### Kesilapan yang perlu dielakkan\n\n- Slip gaji adalah data peribadi.",
            "fr": "## Fiches de paie personnelles et confidentielles\n\n### Consultez et téléchargez votre fichaire de paie\n\n#### Objectifs\n\nACCOUNTANT est aussi un salarié, donc il a son propre My Payslip . C’est là qu’il consulte ses propres revenus, séparés de Payroll ceux utilisés pour gérer le salaire du locataire. La liste ne publie que les périodes concernées ; les données des autres personnes ne sont pas ouvertes depuis l’écran libre-service. \n\n#### Écrans et données\n\nOuvert à temps et comparez le salaire de base, les allocations, les commissions, les primes, les ajustements, les déductions, le revenu total et les recettes réelles. APPROVED signifie que les données approuvées n’ont pas été confirmées mais que l’argent a été transféré ; PAID il est enregistré qu’il a été payé. \n\n#### Processus d’opération\n\n- Ouvrez My Payslip au lieu de Payroll total. \n- Sélectionner la bonne période et lire le statut. \n- Comparer chaque ligne avec le total brut/net. \n- Téléchargez- PDF quand vous en aurez vraiment besoin. \n- Signaler les écarts concernant la période de salaire et le nom de l’élément spécifique. \n\n### Erreurs à éviter\n\n- Les fiches de paie sont des données privées.",
            "es": "## Recibos de nómina personales y confidenciales\n\n### Consulta y descarga tu nómina\n\n#### Objetivos\n\nACCOUNTANT también es empleado, por lo que tiene su propio My Payslip . Aquí es donde ve sus propios ingresos, separados de los Payroll usados para gestionar el salario del inquilino. La lista solo publica los periodos relevantes; los datos de otras personas no se abren desde la pantalla de autoservicio. \n\n#### Pantallas y datos\n\nAbierto a tiempo y compara salarios básicos, asignaciones, comisiones, bonificaciones, ajustes, deducciones, ingresos totales y ingresos reales. APPROVED significa que los datos aprobados no han sido confirmados pero el dinero ha sido transferido; PAID se registra que se ha pagado. \n\n#### Proceso de Operación\n\n- Abrir My Payslip en vez de Payroll total. \n- Seleccionar el periodo correcto y leer el estado. \n- Contrastar cada línea con el total bruto/neto. \n- Descárgate PDF cuando realmente lo necesites. \n- Informar de discrepancias con el periodo salarial y el nombre del elemento específico. \n\n### Errores que evitar\n\n- Las nóminas son datos privados."
          },
          "practicePath": "/admin/my-payslip",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "打开练习界面",
            "th": "เปิดหน้าจอฝึกซ้อม",
            "id": "Buka layar latihan",
            "ms": "Buka skrin latihan",
            "fr": "Ouvre l’écran d’entraînement",
            "es": "Abre la pantalla de práctica"
          },
          "durationSec": 240
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "ACCOUNTANT xem phiếu lương cá nhân ở đâu?",
              "en": "Where does ACCOUNTANT view a personal payslip?",
              "zh": "ACCOUNTANT 哪里可以查看个人工资单？",
              "th": "ACCOUNTANT จะดูสลิปเงินเดือนส่วนตัวได้ที่ไหนบ้าง?",
              "id": "ACCOUNTANT di mana melihat slip gaji pribadi?",
              "ms": "ACCOUNTANT di mana untuk melihat slip gaji peribadi?",
              "fr": "ACCOUNTANT où voir les fiches de paie personnelles ?",
              "es": "ACCOUNTANT dónde ver nóminas personales?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "/admin/my-payslip",
                  "en": "Admin Web at /admin/my-payslip",
                  "zh": "/admin/my-payslip",
                  "th": "/admin/my-payslip",
                  "id": "/admin/my-payslip",
                  "ms": "/admin/my-payslip",
                  "fr": "/admin/my-payslip",
                  "es": "/admin/my-payslip"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 31: /admin/my-payslip là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 31: Admin Web at /admin/my-payslip is permission-safe and preserves an auditable record.",
              "zh": "情景31： /admin/my-payslip 正确处理距离并保持比较轨迹。",
              "th": "สถานการณ์ที่ 31: /admin/my-payslip คือการจัดการช่วงที่ถูกต้องและการรักษาการเปรียบเทียบ",
              "id": "Skenario 31: /admin/my-payslip adalah penanganan jarak yang benar dan menjaga jejak perbandingan.",
              "ms": "Senario 31: /admin/my-payslip adalah pengendalian julat yang betul dan mengekalkan jejak perbandingan.",
              "fr": "Scénario 31 : /admin/my-payslip est la bonne gestion de la plage et la conservation de la trace de comparaison.",
              "es": "Escenario 31: /admin/my-payslip es el manejo correcto del rango y mantener la traza de comparación."
            }
          },
          {
            "question": {
              "vi": "APPROVED có nghĩa đã trả chưa?",
              "en": "Does APPROVED mean paid?",
              "zh": "APPROVED 是指有偿吗？",
              "th": "APPROVED หมายถึงได้รับค่าตอบแทนหรือเปล่า?",
              "id": "Apakah APPROVED berarti dibayar?",
              "ms": "Adakah APPROVED bermaksud berbayar?",
              "fr": "Est-ce APPROVED dire payé ?",
              "es": "¿APPROVED significa pagado?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chưa, PAID mới xác nhận",
                  "en": "No, PAID confirms payment",
                  "zh": "还没有， PAID 确认",
                  "th": "ยังไม่ PAID ยืนยัน",
                  "id": "Belum, PAID dikonfirmasi",
                  "ms": "Belum lagi, PAID disahkan",
                  "fr": "Pas encore, PAID confirmé",
                  "es": "Todavía no, PAID confirmado"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 32: Chưa, PAID mới xác nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 32: No, PAID confirms payment is permission-safe and preserves an auditable record.",
              "zh": "情景32：不， PAID 确认这是处理示波器和保持比较追踪的正确方式。",
              "th": "สถานการณ์ที่ 32: ไม่ PAID ยืนยันว่านี่เป็นวิธีที่ถูกต้องในการจัดการกับกล้องและรักษาการติดตามการเปรียบเทียบ",
              "id": "Skenario 32: Tidak, PAID mengonfirmasi bahwa itu adalah cara yang benar untuk menangani scope dan menjaga jejak perbandingan.",
              "ms": "Senario 32: Tidak, PAID mengesahkan bahawa itu adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak perbandingan.",
              "fr": "Scénario 32 : Non, PAID confirmé que c’était la bonne façon de gérer le scope et de garder la trace de comparaison.",
              "es": "Escenario 32: No, PAID confirmado que era la forma correcta de manejar el alcance y mantener la traza de comparación."
            }
          },
          {
            "question": {
              "vi": "My Payslip có xem phiếu người khác không?",
              "en": "Can My Payslip show another person's record?",
              "zh": "My Payslip 会看别人的票吗？",
              "th": "My Payslip ดูตั๋วของคนอื่นไหม?",
              "id": "Apakah My Payslip mengawasi tiket orang lain?",
              "ms": "Adakah My Payslip memantau tiket orang lain?",
              "fr": "Est-ce My Payslip regarde les billets des autres ?",
              "es": "¿My Payslip ves las entradas de otras personas?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "没有",
                  "th": "ไม่มี",
                  "id": "Tidak ada",
                  "ms": "Tiada",
                  "fr": "Aucun",
                  "es": "Ninguno"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 33: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 33: No is permission-safe and preserves an auditable record.",
              "zh": "情景33：处理距离和保持对账追踪的做法不对。",
              "th": "สถานการณ์ที่ 33: ไม่ใช่วิธีที่ถูกต้องในการจัดการช่วงและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 33: Bukan cara yang tepat untuk menangani rentang dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 33: Bukan cara yang betul untuk mengendalikan julat dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 33 : Ce n’est pas la bonne façon de gérer la plage et de garder la trace de rapprochement.",
              "es": "Escenario 33: No es la forma correcta de manejar el rango y mantener la traza de conciliación."
            }
          },
          {
            "question": {
              "vi": "Khi thấy sai lệch cần báo gì?",
              "en": "What identifies a payslip discrepancy?",
              "zh": "当我发现差异时，应该报告什么？",
              "th": "ควรรายงานอะไรบ้างเมื่อเห็นความคลาดเคลื่อน?",
              "id": "Apa yang harus saya laporkan ketika melihat ketidaksesuaian?",
              "ms": "Apa yang patut saya laporkan apabila saya nampak percanggahan?",
              "fr": "Que dois-je signaler lorsque je constate une divergence ?",
              "es": "¿Qué debería informar cuando vea una discrepancia?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Kỳ lương và tên khoản",
                  "en": "The payroll period and item",
                  "zh": "薪资期及账户名称",
                  "th": "ระยะเวลาเงินเดือนและชื่อบัญชี",
                  "id": "Periode gaji dan nama akun",
                  "ms": "Tempoh gaji dan nama akaun",
                  "fr": "Période de salaire et nom du compte",
                  "es": "Periodo salarial y nombre de la cuenta"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 34: Kỳ lương và tên khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 34: The payroll period and item is permission-safe and preserves an auditable record.",
              "zh": "情景34：薪资期和项目名称是处理范围并保持比较痕迹的正确方式。",
              "th": "สถานการณ์ที่ 34: ระยะเวลาเงินเดือนและชื่อของรายการเป็นวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาร่องรอยของการเปรียบเทียบ",
              "id": "Skenario 34: Periode gaji dan nama item adalah cara yang benar untuk menangani cakupan dan mempertahankan jejak perbandingan.",
              "ms": "Senario 34: Tempoh gaji dan nama item adalah cara yang betul untuk mengendalikan skop dan mengekalkan kesan perbandingan.",
              "fr": "Scénario 34 : La période de salaire et le nom de l’élément sont la bonne façon de gérer la portée et de garder les traces de comparaison.",
              "es": "Escenario 34: El periodo salarial y el nombre del artículo son la forma correcta de manejar el alcance y mantener las pistas de comparación."
            }
          },
          {
            "question": {
              "vi": "PDF phiếu lương là dữ liệu gì?",
              "en": "What kind of data is a payslip PDF?",
              "zh": "工资单PDF哪些数据？",
              "th": "สลิปเงินเดือนPDFข้อมูลอะไรบ้าง?",
              "id": "Data apa yang PDF slip gaji?",
              "ms": "Apakah data PDF slip gaji?",
              "fr": "Quelles données sont PDF fiches de paie ?",
              "es": "¿Qué datos son PDF nóminas?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dữ liệu riêng tư",
                  "en": "Private data",
                  "zh": "隐私数据",
                  "th": "ข้อมูลความเป็นส่วนตัว",
                  "id": "Data Privasi",
                  "ms": "Data Privasi",
                  "fr": "Données de confidentialité",
                  "es": "Datos de privacidad"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 35: Dữ liệu riêng tư là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 35: Private data is permission-safe and preserves an auditable record.",
              "zh": "情景35：私有数据是处理范围和保持对账轨迹的正确方式。",
              "th": "สถานการณ์ที่ 35: ข้อมูลส่วนตัวเป็นวิธีที่เหมาะสมในการจัดการขอบเขตและรักษาเส้นทางการกระทบยอด",
              "id": "Skenario 35: Data pribadi adalah cara yang tepat untuk menangani cakupan dan menjaga jejak rekonsiliasi.",
              "ms": "Senario 35: Data peribadi adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 35 : Les données privées sont la bonne façon de gérer l’étendue et de maintenir la trace de rapprochement.",
              "es": "Escenario 35: Los datos privados son la forma correcta de gestionar el alcance y mantener la pista de conciliación."
            }
          },
          {
            "question": {
              "vi": "Dùng máy chung sau khi tải PDF cần làm gì?",
              "en": "What follows a shared-device download?",
              "zh": "加载 PDF 后，我该怎么处理共享机器？",
              "th": "ฉันควรทําอย่างไรกับเครื่องที่ใช้ร่วมกันหลังจากโหลด PDF ?",
              "id": "Apa yang harus saya lakukan dengan mesin bersama setelah memuat PDF ?",
              "ms": "Apa yang patut saya lakukan dengan mesin kongsi selepas memuatkan PDF ?",
              "fr": "Que dois-je faire avec une machine partagée après avoir chargé PDF ?",
              "es": "¿Qué debería hacer con una máquina compartida después de cargar PDF ?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Xóa file và đăng xuất",
                  "en": "Delete the file and sign out",
                  "zh": "删除文件并登出",
                  "th": "ลบไฟล์และออกจากระบบ",
                  "id": "Hapus file dan keluar",
                  "ms": "Padam fail dan log keluar",
                  "fr": "Supprimer les fichiers et se déconnecter",
                  "es": "Elimina archivos y cierra sesión"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "自纠正源数据",
                  "th": "ข้อมูลต้นทางที่แก้ไขตัวเองได้",
                  "id": "Data sumber yang mengoreksi sendiri",
                  "ms": "Data sumber yang betul sendiri",
                  "fr": "Données sources auto-correctes",
                  "es": "Datos fuente autorcorrectos"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "系统外的独立录制",
                  "th": "การบันทึกแยกนอกระบบ",
                  "id": "Perekaman terpisah di luar sistem",
                  "ms": "Rakaman Berasingan Di Luar Sistem",
                  "fr": "Enregistrement séparé en dehors du système",
                  "es": "Grabación separada fuera del sistema"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "忽略状态",
                  "th": "ละเว้นสถานะ",
                  "id": "Abaikan status",
                  "ms": "Abaikan status",
                  "fr": "Ignorer le statut",
                  "es": "Ignorar estado"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 36: Xóa file và đăng xuất là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 36: Delete the file and sign out is permission-safe and preserves an auditable record.",
              "zh": "情景36：删除文件并登出是处理范围和保持对账追踪的正确方式。",
              "th": "สถานการณ์ที่ 36: การลบไฟล์และออกจากระบบเป็นวิธีที่ถูกต้องในการจัดการขอบเขตและรักษาการติดตามการกระทบยอด",
              "id": "Skenario 36: Menghapus file dan keluar adalah cara yang benar untuk menangani lingkup dan mempertahankan jejak rekonsiliasi.",
              "ms": "Senario 36: Memadam fail dan log keluar adalah cara yang betul untuk mengendalikan skop dan mengekalkan jejak penyelarasan.",
              "fr": "Scénario 36 : Supprimer des fichiers et se déconnecter est la bonne façon de gérer le scope et de conserver la trace de conciliation.",
              "es": "Escenario 36: Eliminar archivos y cerrar sesión es la forma correcta de gestionar el alcance y mantener la traza de conciliación."
            }
          }
        ]
      }
    }
  ]
};
