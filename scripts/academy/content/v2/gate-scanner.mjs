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
    "zh": "登机口扫描与签到处理",
    "th": "การสแกนและตรวจสอบประตูขึ้น",
    "id": "Pemindaian gerbang dan pemrosesan check-in",
    "ms": "Imbasan pintu gerbang dan pemprosesan daftar masuk",
    "fr": "Balayage des portes et traitement de l’enregistrement",
    "es": "Escaneo de puertas y procesamiento de facturación"
  },
  "summary": {
    "vi": "Dùng Dashboard, Scan và History để quét đúng, tránh consume trùng và bàn giao lỗi an toàn.",
    "en": "Use Dashboard, Scan, and History for correct scanning, duplicate prevention, and safe handoff.",
    "zh": "使用 Dashboard、扫描和历史记录来正确扫描，避免重复消费，并安全地交接错误。",
    "th": "ใช้ Dashboard, Scan และ History เพื่อสแกนอย่างถูกต้อง หลีกเลี่ยงการใช้ซ้ํา และส่งมอบข้อผิดพลาดอย่างปลอดภัย",
    "id": "Gunakan Dashboard, Pindai, dan Riwayat untuk memindai dengan benar, menghindari konsumsi duplikat, dan menyerahkan kesalahan dengan aman.",
    "ms": "Gunakan Dashboard, Imbasan dan Sejarah untuk mengimbas dengan betul, mengelakkan penggunaan berganda dan menyerahkan ralat dengan selamat.",
    "fr": "Utilisez Dashboard, Scan et Historique pour scanner correctement, éviter la consommation en double et transférer les erreurs en toute sécurité.",
    "es": "Utiliza Dashboard, Escaneo e Historial para escanear correctamente, evitar el consumo duplicado y entregar errores de forma segura."
  },
  "description": {
    "vi": "Khóa hiện hành cho GATE_SCANNER trên Staff Web/PWA: ba mode, result modal, History 7 ngày, lỗi mạng và ranh giới read-only.",
    "en": "Current GATE_SCANNER course for Staff Web/PWA: three modes, result modal, seven-day History, network recovery, and read-only boundaries.",
    "zh": "当前网页/PWAStaffGATE_SCANNER键：三种模式、结果模态、7天历史、网络错误和只读边界。",
    "th": "คีย์ปัจจุบันสําหรับ GATE_SCANNER บนเว็บ/PWAStaff: สามโหมด, โหมดผลลัพธ์, ประวัติ 7 วัน, ข้อผิดพลาดเครือข่าย และขอบเขตการอ่านอย่างเดียว",
    "id": "Kunci saat ini untuk GATE_SCANNER di Web/PWAStaff: tiga mode, modal hasil, riwayat 7 hari, kesalahan jaringan, dan batas hanya-baca.",
    "ms": "Kunci semasa untuk GATE_SCANNER di Web/PWAStaff: tiga mod, mod hasil, sejarah 7 hari, ralat rangkaian dan sempadan baca sahaja.",
    "fr": "Clés actuelles pour GATE_SCANNER sur Web/PWAStaff : trois modes, modal de résultat, historique sur 7 jours, erreur réseau et frontière en lecture seule.",
    "es": "Claves actuales para GATE_SCANNER en Web/PWAStaff: tres modos, modal de resultado, historial de 7 días, error de red y límite de solo lectura."
  },
  "chapters": [
    {
      "slug": "gate-scanner-correct-scan-flows",
      "title": {
        "vi": "Dashboard, ba chế độ và quét đúng",
        "en": "Dashboard, three modes, and correct scanning",
        "zh": "Dashboard，三种模式和正确的扫描方式",
        "th": "Dashboard, สามโหมด และการสแกนที่ถูกต้อง",
        "id": "Dashboard, tiga mode dan pemindaian yang benar",
        "ms": "Dashboard, tiga mod dan imbasan yang betul",
        "fr": "Dashboard, trois modes et le balayage correct",
        "es": "Dashboard, tres modos y escaneo correcto"
      },
      "lessons": [
        {
          "slug": "gate-scanner-correct-scan-flows",
          "title": {
            "vi": "Dashboard, ba chế độ và quét đúng",
            "en": "Dashboard, three modes, and correct scanning",
            "zh": "Dashboard，三种模式和正确的扫描方式",
            "th": "Dashboard, สามโหมด และการสแกนที่ถูกต้อง",
            "id": "Dashboard, tiga mode dan pemindaian yang benar",
            "ms": "Dashboard, tiga mod dan imbasan yang betul",
            "fr": "Dashboard, trois modes et le balayage correct",
            "es": "Dashboard, tres modos y escaneo correcto"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Dashboard, ba chế độ và quét đúng\n\n### Dashboard, ba chế độ và quét đúng\n\n#### Mục tiêu\n\nStaff Web dành cho GATE_SCANNER có Dashboard, nút Scan trung tâm và History. Lookup không còn là tab riêng mà là một mode trong Scan; cài đặt, ngôn ngữ và đăng xuất nằm trong Drawer trên header. Dashboard giúp chuẩn bị ca nhưng KPI tổng có thể gồm lượt của nhân viên khác trong cùng partner.\n\n#### Màn hình và dữ liệu\n\nScanner mặc định ở `checkin` và có ba mode: `checkin` consume lượt học, `lookup` chỉ đọc không consume, `event` check-in vé sự kiện/nhóm. Class selector trong check-in là tùy chọn, có thể để Tất cả lớp; khi biết lớp/ca thì nên chọn đúng lớp. Sau khi đọc QR, camera tạm dừng và result modal hiển thị kết quả.\n\n#### Quy trình thao tác\n\n- Đăng nhập đúng tài khoản ca trực và kiểm camera, mạng, pin.\n- Đọc số quét hôm nay và lượt gần đây trên Dashboard.\n- Bấm Scan, kiểm lại mode trước khi đưa QR vào camera.\n- Với check-in, chọn lớp khi biết chính xác rồi quét một lần.\n- Đọc học viên, trạng thái, thời gian và số lượt trước khi bấm Quét mã khác.\n- Dùng lookup khi chỉ cần xem; dùng event cho vé sự kiện và kiểm `checkedInNow` của vé nhóm.\n\n### Lỗi cần tránh\n\n- Không coi mọi KPI Dashboard là thành tích cá nhân.",
            "en": "## Dashboard, three modes, and correct scanning\n\n### Dashboard, three modes, and correct scanning\n\n#### Goal\n\nStaff Web provides Dashboard, a central Scan action, History, and a header Drawer. Lookup is a Scan mode, not a navigation tab. Dashboard is for shift awareness; partner aggregates may include other staff.\n\n#### Screen and data\n\nScanner defaults to checkin. Checkin consumes a learning pass, lookup is read-only, and event handles event/group tickets. Class selection is optional. QR decoding pauses the camera and opens a result modal.\n\n#### Operating workflow\n\n- Sign in with the shift account and check camera, network, and battery.\n- Read today's scans and recent activity.\n- Open Scan and verify mode.\n- Select the known Class and scan once.\n- Read identity, status, time, and credit before Scan another.\n- Use lookup for inspection and event for tickets, including checkedInNow.\n\n#### Mistakes to avoid\n\nDo not treat partner KPIs as personal, use checkin for inspection, claim Class is mandatory, guess QR type across modes, or continue before reading the result.",
            "zh": "## Dashboard，三种模式和正确扫描\n\n### Dashboard，三种模式和正确的扫描\n\n#### 目标\n\nStaff Web for GATE_SCANNER 有一个 Dashboard、一个中央扫描按钮和历史记录。查找不再是一个独立标签页，而是扫描中的一个模式;设置、语言和登出都位于标题的抽屉中。 Dashboard 有助于班次准备，但总计 KPI 还包括同一合作伙伴中其他员工的轮流。 \n\n#### 屏幕与数据\n\n扫描仪默认为 `checkin` ，并有三种模式： `checkin` 消耗课程， `lookup` 仅读取而不阅读， `event` 签到活动/组票。签到中的类别选择器是可选的，可以保留给所有类别;当已知类别/班次时，应选择正确的类别。读取 QR后，摄像机暂停，结果模态显示结果。 \n\n#### 操作流程\n\n- 登录正确的班次账户，检查摄像头、网络和电池。 \n- 阅读今天和最近的 Dashboard扫描件。 \n- 点击扫描，在放入相机前再次检查模式 QR 。 \n- 签到时，确定类别正确后选择并扫描一次。 \n- 在点击“扫描另一码”前，先阅读学生的状态、状态、时间和次数。 \n- 仅浏览时使用查询;使用活动票并检查组票 `checkedInNow` 。 \n\n### 要避免的错误\n\n- 不要把每个 KPI Dashboard 都当成个人成就。",
            "th": "## Dashboard, สามโหมดและการสแกนที่ถูกต้อง\n\n### Dashboard, สามโหมดและการสแกนที่ถูกต้อง\n\n#### วัตถุประสงค์\n\nStaff Web for GATE_SCANNER มี Dashboardปุ่มสแกนกลาง และประวัติการค้นหาไม่ใช่แท็บแยกต่างหากอีกต่อไป แต่เป็นโหมดใน Scan การตั้งค่า ภาษา และการออกจากระบบจะอยู่ในลิ้นชักบนส่วนหัว Dashboard ช่วยในการเตรียมกะ แต่ยอดรวม KPI รวมอาจรวมถึงการหมุนเวียนของพนักงานคนอื่นในพาร์ทเนอร์เดียวกัน \n\n#### หน้าจอและข้อมูล\n\nตัวสแกนจะตั้งค่าเริ่มต้นเป็น `checkin` และมีสามโหมด: `checkin` รับบทเรียน `lookup` อ่านอย่างเดียวและไม่รับ `event` บัตรกิจกรรม/กลุ่มเช็คอินตัวเลือกคลาสในเช็คอินเป็นตัวเลือกเสริม สามารถตั้งค่าไว้ที่ All Classes;เมื่อทราบคลาส/เลื่อน ควรเลือกคลาสที่ถูกต้องหลังจากอ่าน QRกล้องจะหยุดชั่วคราวและโหมดผลลัพธ์จะแสดงผลลัพธ์ \n\n#### กระบวนการปฏิบัติการ\n\n- เข้าสู่ระบบบัญชีกะที่ถูกต้องและตรวจสอบกล้อง เครือข่าย และแบตเตอรี่ \n- อ่านสแกนวันนี้และล่าสุดบน Dashboard\n- คลิก สแกน ตรวจสอบโหมดอีกครั้งก่อนใส่ QR เข้ากล้อง \n- สําหรับการเช็คอิน ให้เลือกคลาสเมื่อรู้ว่าถูกต้องและสแกนครั้งเดียว \n- อ่านสถานะ สถานะ เวลา และจํานวนครั้งของนักเรียนก่อนคลิก สแกนรหัสใหม่ \n- ใช้ lookup เมื่อดูเพียงครั้งเดียว;ใช้กิจกรรมสําหรับบัตรกิจกรรมและตรวจสอบ `checkedInNow` บัตรกลุ่ม \n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\n- อย่ามองทุก KPI Dashboard เป็นความสําเร็จส่วนตัว",
            "id": "## Dashboard, tiga mode dan pemindaian yang benar\n\n### Dashboard, tiga mode dan pemindaian yang benar\n\n#### Tujuan\n\nStaff Web for GATE_SCANNER memiliki Dashboard, tombol Pindai pusat, dan Riwayat. Pencarian tidak lagi menjadi tab terpisah melainkan mode di Pemindaian; pengaturan, bahasa, dan keluar berada di Laci pada header. Dashboard membantu persiapan shift, tetapi total KPI dapat mencakup giliran karyawan lain dalam mitra yang sama. \n\n#### Layar dan data\n\nPemindai secara default menggunakan `checkin` dan memiliki tiga mode: `checkin` mengonsumsi pelajaran, `lookup` hanya membaca dan tidak mengonsumsi, `event` tiket acara/grup check-in. Pemilih kelas saat check-in bersifat opsional, dapat diserahkan ke Semua Kelas; ketika kelas/shift diketahui, kelas yang benar harus dipilih. Setelah membaca QR, kamera berhenti sejenak dan modal hasil menampilkan hasilnya. \n\n#### Proses Operasi\n\n- Masuk ke akun shift yang benar dan periksa kamera, jaringan, serta baterai. \n- Baca hasil pemindaian hari ini dan terbaru di Dashboard. \n- Klik Pindai, periksa mode lagi sebelum memasukkan QR ke kamera. \n- Untuk check-in, pilih kelas saat Anda yakin sudah benar dan scan sekali. \n- Baca status, status, waktu, dan jumlah siswa sebelum mengklik Pindai kode lain. \n- Gunakan pencarian saat hanya melihat; gunakan event untuk tiket acara dan periksa `checkedInNow` tiket grup. \n\n### Kesalahan yang harus dihindari\n\n- Jangan anggap setiap KPI Dashboard sebagai pencapaian pribadi.",
            "ms": "## Dashboard, tiga mod dan imbasan yang betul\n\n### Dashboard, tiga mod dan imbasan yang betul\n\n#### Objektif\n\nStaff Web untuk GATE_SCANNER mempunyai Dashboard, butang Imbasan pusat, dan Sejarah. Carian bukan lagi tab berasingan tetapi mod dalam Imbasan; tetapan, bahasa, dan log keluar terletak dalam Laci pada pengepala. Dashboard membantu persiapan syif, tetapi jumlah KPI boleh termasuk giliran pekerja lain dalam rakan kongsi yang sama. \n\n#### Skrin dan data\n\nPengimbas secara lalai menggunakan `checkin` dan mempunyai tiga mod: `checkin` menggunakan pelajaran, `lookup` hanya membaca dan tidak menggunakannya, `event` tiket acara/kumpulan daftar masuk. Pemilih kelas semasa daftar masuk adalah pilihan, boleh diserahkan kepada Semua Kelas; apabila kelas/syif diketahui, kelas yang betul harus dipilih. Selepas membaca QR, kamera berhenti seketika dan modal hasil memaparkan hasil. \n\n#### Proses Operasi\n\n- Log masuk ke akaun shift yang betul dan periksa kamera, rangkaian, dan bateri. \n- Baca imbasan hari ini dan terkini di Dashboard. \n- Klik Imbas, periksa mod sekali lagi sebelum memasukkan QR ke dalam kamera. \n- Untuk daftar masuk, pilih kelas apabila anda tahu ia betul dan imbas sekali. \n- Baca status, status, masa, dan bilangan kali pelajar sebelum klik Imbas kod lain. \n- Gunakan carian semasa hanya melihat; gunakan acara untuk tiket acara dan semak `checkedInNow` tiket kumpulan. \n\n### Kesilapan yang perlu dielakkan\n\n- Jangan anggap setiap KPI Dashboard sebagai pencapaian peribadi.",
            "fr": "## Dashboard, trois modes et le scan correct\n\n### Dashboard, trois modes et balayage correct\n\n#### Objectifs\n\nStaff Web for GATE_SCANNER dispose d’un Dashboard, d’un bouton central de Scan, et d’un historique. La recherche n’est plus un onglet séparé mais un mode dans Scan ; les paramètres, la langue et la déconnexion se trouvent dans le tiroir de l’en-tête. Dashboard aide à la préparation des shifts, mais KPI total peut inclure les tours d’autres employés du même partenaire. \n\n#### Écrans et données\n\nLe scanner est par défaut sur `checkin` et dispose de trois modes : `checkin` consommer les leçons, `lookup` seulement lire et ne pas consommer, `event` les tickets d’événement/groupe d’enregistrement. Le sélecteur de classes lors de l’enregistrement est optionnel, peut être laissé à Toutes les classes ; lorsque la classe/le shift est connu, la classe correcte doit être sélectionnée. Après avoir lu le QR, la caméra fait une pause et le mode de résultat affiche le résultat. \n\n#### Processus d’opération\n\n- Connectez-vous au bon compte shift et vérifiez la caméra, le réseau et la batterie. \n- Lisez les scans d’aujourd’hui et récents sur Dashboard. \n- Cliquez sur Scan, vérifiez à nouveau le mode avant de QR insérer dans l’appareil. \n- Pour l’enregistrement, sélectionnez la classe quand vous savez qu’elle est correcte et scannez-la une fois. \n- Lire le statut, le statut, l’heure et le nombre de fois de l’élève avant de cliquer sur Scanner un autre code. \n- Utiliser la recherche lors de la simple consultation ; utiliser l’événement pour les billets d’événement et vérifier le `checkedInNow` des billets de groupe. \n\n### Erreurs à éviter\n\n- Ne considérez pas chaque KPI Dashboard comme une réussite personnelle.",
            "es": "## Dashboard, tres modos y escaneo correcto\n\n### Dashboard, tres modos y escaneo correcto\n\n#### Objetivos\n\nStaff Web for GATE_SCANNER tiene un Dashboard, un botón central de Escaneo e Historial. La búsqueda ya no es una pestaña separada sino un modo en Escanear; la configuración, el idioma y la cerrada de sesión se encuentran en el Cajón del encabezado. Dashboard ayuda con la preparación del turno, pero KPI total puede incluir los turnos de otros empleados en el mismo partner. \n\n#### Pantallas y datos\n\nEl escáner por defecto se configura en `checkin` y tiene tres modos: `checkin` consumir las lecciones, `lookup` solo leer y no consumir, `event` tickets de evento/grupo de check-in. El selector de clases en el check-in es opcional, puede dejarse a Todas las Clases; cuando se conoce la clase/desplazamiento, debe seleccionarse la clase correcta. Tras leer el QR, la cámara hace una pausa y el resultado en modal muestra el resultado. \n\n#### Proceso de Operación\n\n- Iniciar sesión en la cuenta de turno correcta y comprobar la cámara, la red y la batería. \n- Lee los escaneos de hoy y los recientes en Dashboard. \n- Haz clic en Scan, revisa el modo de nuevo antes de introducir QR en la cámara. \n- Para el check-in, selecciona la clase cuando sepas que es correcta y escanea una vez. \n- Lee el estado, estado, hora y número de veces del estudiante antes de hacer clic en Escanear otro código. \n- Usar la búsqueda cuando solo visualizas; usar eventos para entradas de evento y comprobar el `checkedInNow` de entradas de grupo. \n\n### Errores que evitar\n\n- No trates cada KPI Dashboard como un logro personal."
          },
          "practicePath": "https://staff.moovpark.com/",
          "practiceLabel": {
            "vi": "Mở Staff Web",
            "en": "Open Staff Web",
            "zh": "开放 Staff 网络",
            "th": "เปิดเว็บStaff",
            "id": "Buka Staff Web",
            "ms": "Buka Web Staff",
            "fr": "Ouvert Staff Web",
            "es": "Open Staff Web"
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
              "zh": "底部栏里有什么？",
              "th": "มีอะไรอยู่ในแถบล่าง?",
              "id": "Apa yang ada di bar bawah?",
              "ms": "Apa yang ada dalam bar bawah?",
              "fr": "Qu’y a-t-il dans la barre du bas ?",
              "es": "¿Qué hay en la barra inferior?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dashboard, Scan và History",
                  "en": "Dashboard, Scan, and History",
                  "zh": "Dashboard、扫描与历史",
                  "th": "Dashboard, สแกน และประวัติ",
                  "id": "Dashboard, Pindai, dan Sejarah",
                  "ms": "Dashboard, Imbasan, dan Sejarah",
                  "fr": "Dashboard, Scan et Histoire",
                  "es": "Dashboard, escaneo e historia"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1: Dashboard, Scan và History giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 1: Dashboard, Scan, and History prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景一： Dashboard、扫描和历史记录有助于避免滥用并保持痕迹。",
              "th": "สถานการณ์ที่ 1: Dashboard, สแกน และประวัติ ช่วยหลีกเลี่ยงการใช้งานผิดวัตถุประสงค์และเก็บร่องรอย",
              "id": "Skenario 1: Dashboard, Pemindaian, dan Riwayat membantu menghindari penyalahgunaan dan mempertahankan jejak.",
              "ms": "Senario 1: Dashboard, Imbasan dan Sejarah membantu mengelakkan penyalahgunaan dan mengekalkan jejak.",
              "fr": "Scénario 1 : Dashboard, Scan and History aide à éviter les abus et à garder des traces.",
              "es": "Escenario 1: Dashboard, Escaneo e Historia ayuda a evitar el mal uso y a mantener rastros."
            }
          },
          {
            "question": {
              "vi": "Lookup nằm ở đâu?",
              "en": "Where is Lookup now?",
              "zh": "Lookup位于哪里？",
              "th": "Lookup อยู่ที่ไหน?",
              "id": "Di mana lokasi Lookup?",
              "ms": "Di manakah lokasi Lookup?",
              "fr": "Où se trouve Lookup ?",
              "es": "¿Dónde está ubicado Lookup?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Một mode trong màn Scan",
                  "en": "A mode inside Scan",
                  "zh": "扫描界面中的一个模式",
                  "th": "โหมดในหน้าจอสแกน",
                  "id": "Mode di layar Pindai",
                  "ms": "Mod A dalam skrin Imbasan",
                  "fr": "Un mode dans l’écran de balayage",
                  "es": "Un modo en la pantalla de escaneo"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2: Một mode trong màn Scan giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 2: A mode inside Scan prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景二：扫描界面中的模式有助于避免误用并保持痕迹。",
              "th": "สถานการณ์ที่ 2: โหมดในหน้าจอสแกนช่วยป้องกันการใช้ผิดวัตถุประสงค์และเก็บร่องรอย",
              "id": "Skenario 2: Mode di layar Pindai membantu menghindari salah konsumsi dan menjaga jejak.",
              "ms": "Senario 2: Mod dalam skrin Imbas membantu mengelakkan salah guna dan mengekalkan jejak.",
              "fr": "Scénario 2 : Un mode dans l’écran de Scan aide à éviter la mauvaise consommation et à garder des traces.",
              "es": "Escenario 2: Un modo en la pantalla de escaneo ayuda a evitar el consumo indebido y a mantener rastros."
            }
          },
          {
            "question": {
              "vi": "Mode nào consume lượt?",
              "en": "Which mode consumes a pass?",
              "zh": "哪个模式需要回合？",
              "th": "โหมดไหนใช้เทิร์น?",
              "id": "Mode mana yang menghabiskan giliran?",
              "ms": "Mod mana yang menggunakan giliran?",
              "fr": "Quel mode consomme des tours ?",
              "es": "¿Qué modo consume turnos?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "checkin",
                  "en": "checkin",
                  "zh": "签到。",
                  "th": "เช็คอิน",
                  "id": "Check-in",
                  "ms": "Daftar masuk",
                  "fr": "Enregistrement",
                  "es": "Registro"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3: checkin giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 3: checkin prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景三：签到有助于避免错误消费并保持记录。",
              "th": "สถานการณ์ที่ 3: การเช็คอินช่วยหลีกเลี่ยงการใช้ผิดวัตถุประสงค์และเก็บร่องรอย",
              "id": "Skenario 3: check-in membantu menghindari konsumsi yang salah dan menjaga jejak.",
              "ms": "Senario 3: daftar masuk membantu mengelakkan pengambilan yang salah dan mengekalkan jejak.",
              "fr": "Scénario 3 : le check-in aide à éviter une mauvaise consommation et à garder des traces.",
              "es": "Escenario 3: el check-in ayuda a evitar el consumo incorrecto y a dejar rastros."
            }
          },
          {
            "question": {
              "vi": "Class selector có luôn bắt buộc không?",
              "en": "Is Class selection always required?",
              "zh": "职业选择器总是强制的吗？",
              "th": "ตัวเลือกคลาสเป็นข้อบังคับเสมอหรือเปล่า?",
              "id": "Apakah pemilih kelas selalu wajib?",
              "ms": "Adakah pemilih kelas sentiasa wajib?",
              "fr": "Le sélectionneur de classe est-il toujours obligatoire ?",
              "es": "¿El selector de clase es siempre obligatorio?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không, hiện là tùy chọn",
                  "en": "No, it is optional",
                  "zh": "不，目前是可选的",
                  "th": "ไม่ ตอนนี้เป็นทางเลือก",
                  "id": "Tidak, saat ini ini opsional",
                  "ms": "Tidak, sekarang ia adalah pilihan",
                  "fr": "Non, c’est actuellement optionnel",
                  "es": "No, actualmente es opcional"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4: Không, hiện là tùy chọn giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 4: No, it is optional prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景四：不，目前这是一个帮助避免误用和保持痕迹的选项。",
              "th": "สถานการณ์ที่ 4: ไม่ นี่เป็นทางเลือกในขณะนี้เพื่อช่วยป้องกันการบริโภคผิดวัตถุประสงค์และเก็บร่องรอย",
              "id": "Skenario 4: Tidak, saat ini ini adalah opsi untuk membantu menghindari konsumsi yang salah dan menjaga jejak.",
              "ms": "Senario 4: Tidak, ini adalah pilihan untuk membantu mengelakkan salah guna dan mengekalkan jejak.",
              "fr": "Scénario 4 : Non, c’est actuellement une option pour aider à éviter la mauvaise consommation et à garder des traces.",
              "es": "Escenario 4: No, actualmente es una opción para ayudar a evitar el mal consumo y dejar rastros."
            }
          },
          {
            "question": {
              "vi": "Sau khi camera đọc QR cần làm gì?",
              "en": "What follows QR decoding?",
              "zh": "摄像头读取 QR 后该怎么办？",
              "th": "ควรทําอย่างไรหลังจากกล้องอ่าน QR ?",
              "id": "Apa yang harus dilakukan setelah kamera membaca QR ?",
              "ms": "Apa yang perlu dilakukan selepas kamera membaca QR ?",
              "fr": "Que faire après que la caméra ait lu QR ?",
              "es": "¿Qué hacer después de que la cámara lea QR ?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đọc result modal trước khi quét tiếp",
                  "en": "Read the result modal before continuing",
                  "zh": "在下一次扫描前阅读结果模态",
                  "th": "อ่านผลลัพธ์ของโมดัลก่อนการสแกนครั้งถัดไป",
                  "id": "Baca modal hasil sebelum pemindaian berikutnya",
                  "ms": "Baca modal hasil sebelum imbasan seterusnya",
                  "fr": "Lisez le résultat modal avant le prochain scan",
                  "es": "Lee el modal de resultados antes del siguiente escaneo"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5: Đọc result modal trước khi quét tiếp giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 5: Read the result modal before continuing prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景五：在下一次扫描前阅读结果模态有助于避免误用并保持痕迹。",
              "th": "สถานการณ์ที่ 5: การอ่านโมดัลผลลัพธ์ก่อนสแกนครั้งถัดไปช่วยหลีกเลี่ยงการใช้งานผิดวิธีและรักษาร่องรอย",
              "id": "Skenario 5: Membaca modal hasil sebelum pemindaian berikutnya membantu menghindari penyalahgunaan dan menjaga jejak.",
              "ms": "Senario 5: Membaca modal hasil sebelum imbasan seterusnya membantu mengelakkan penyalahgunaan dan mengekalkan jejak.",
              "fr": "Scénario 5 : Lire le résultat modal avant le prochain scan aide à éviter les abus et à conserver les traces.",
              "es": "Escenario 5: Leer el modal de resultados antes del siguiente escaneo ayuda a evitar el mal uso y a mantener rastros."
            }
          },
          {
            "question": {
              "vi": "Vé nhóm cần kiểm gì?",
              "en": "What must be checked for a group ticket?",
              "zh": "团体票需要检查哪些内容？",
              "th": "บัตรกลุ่มต้องตรวจสอบอะไรบ้าง?",
              "id": "Apa saja yang perlu diperiksa tiket grup?",
              "ms": "Apa yang perlu diperiksa oleh tiket kumpulan?",
              "fr": "Que doivent vérifier les tickets de groupe ?",
              "es": "¿Qué necesitan comprobar las entradas de grupo?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Tên sự kiện và checkedInNow",
                  "en": "Event name and checkedInNow",
                  "zh": "事件名称和checkedInNow",
                  "th": "ชื่อเหตุการณ์และ checkedInNow",
                  "id": "Nama acara dan checkedInNow",
                  "ms": "Nama acara dan checkedInNow",
                  "fr": "Nom de l’événement et checkedInNow",
                  "es": "Nombre del evento y checkedInNow"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6: Tên sự kiện và checkedInNow giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 6: Event name and checkedInNow prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景六：事件名称和 checkedInNow 帮助避免误用并保持痕迹。",
              "th": "สถานการณ์ที่ 6: ชื่อเหตุการณ์และ checkedInNow ช่วยป้องกันการใช้ผิดและเก็บการติดตาม",
              "id": "Skenario 6: Nama peristiwa dan checkedInNow membantu menghindari salah konsumsi dan menjaga jejak.",
              "ms": "Senario 6: Nama acara dan checkedInNow membantu mengelakkan salah guna dan mengekalkan jejak.",
              "fr": "Scénario 6 : Les noms des événements et checkedInNow aident à éviter la mauvaise consommation et à garder des traces.",
              "es": "Escenario 6: Nombres de eventos y checkedInNow ayudan a evitar el consumo indebido y a mantener rastros."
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
        "zh": "历史、网络错误及端口切换",
        "th": "ประวัติ ข้อผิดพลาดเครือข่าย และการโอนย้ายที่พอร์ต",
        "id": "Riwayat, kesalahan jaringan, dan serah terima di port",
        "ms": "Sejarah, ralat rangkaian, dan penyerahan di port",
        "fr": "Historique, erreurs réseau et transfert au port",
        "es": "Historial, errores de red y traspaso en el puerto"
      },
      "lessons": [
        {
          "slug": "gate-scanner-failure-and-recovery",
          "title": {
            "vi": "History, lỗi mạng và bàn giao tại cổng",
            "en": "History, network errors, and gate handoff",
            "zh": "历史、网络错误及端口切换",
            "th": "ประวัติ ข้อผิดพลาดเครือข่าย และการโอนย้ายที่พอร์ต",
            "id": "Riwayat, kesalahan jaringan, dan serah terima di port",
            "ms": "Sejarah, ralat rangkaian, dan penyerahan di port",
            "fr": "Historique, erreurs réseau et transfert au port",
            "es": "Historial, errores de red y traspaso en el puerto"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## History, lỗi mạng và bàn giao tại cổng\n\n### History, lỗi mạng và bàn giao tại cổng\n\n#### Mục tiêu\n\nKhi quét không thành công, Gate Scanner đọc đúng thông báo, giữ hàng chờ trật tự và chuyển đúng người; không tự sửa lớp, số lượt hoặc thanh toán. History là lịch sử check-in theo `staffId` trong 7 ngày gần nhất, không phải audit MoovPass toàn tenant ở Admin Web.\n\n#### Màn hình và dữ liệu\n\nHistory lọc All, pass theo buổi, theo ngày hoặc theo lượt vào; nhóm bản ghi thành Hôm nay, Hôm qua và Trước đó. Mỗi dòng có mã, loại pass, lượt đã dùng/tổng lượt, partner và thời gian. Lookup trong Scan có thể cho biết học viên, lớp, loại pass, lượt còn lại, lần quét gần nhất và thông tin liên hệ cần bảo mật. Event scan không được mặc định là sẽ xuất hiện trong cùng History.\n\n#### Quy trình thao tác\n\n- Hết lượt: chuyển RECEPTION/ACCOUNTANT kiểm khoản và top-up; không tự cộng lượt.\n- Sai lớp/sai ca: dùng lookup rồi chuyển RECEPTION/ACADEMIC xác minh lịch.\n- Phụ huynh nói đã trả tiền: ghi mã, học viên, lớp, thời điểm và thông báo; không đối soát tại cổng.\n- Khi lỗi mạng, dừng quét, khôi phục kết nối rồi kiểm History/Dashboard recent scans trước khi thử lại.\n- Nếu trạng thái vẫn không rõ, ghi lại case và gọi người phụ trách ca.\n- Mở Drawer để đổi ngôn ngữ khi cần và đăng xuất cuối ca.\n\n### Lỗi cần tránh\n\n- Staff Web chưa có offline queue được xác nhận, nên không hứa tự đồng bộ.",
            "en": "## History, network errors, and gate handoff\n\n### History, network errors, and gate handoff\n\n#### Goal\n\nOn failure, Gate Scanner reads the server message, controls the queue, and hands off without editing classes, credits, or payments. History is staff-scoped for the latest seven days, not tenant-wide Admin audit.\n\n#### Screen and data\n\nHistory filters All, session, day, and entry passes and groups Today, Yesterday, and Earlier. Lookup may show learner, Class, pass balance, last scan, and protected contact data. Event scans are not assumed to share this history.\n\n#### Operating workflow\n\n- Send no-credit cases to Reception/Accounting.\n- Use lookup and hand wrong Class/session to Reception/Academic.\n- Record payment claims without reconciling at the gate.\n- On network failure, stop, restore connectivity, and check History/recent scans before retrying.\n- Escalate unclear status with precise details.\n- Use Drawer and sign out after the shift.\n\n#### Mistakes to avoid\n\nThere is no confirmed offline queue. Do not repeat a pending request, admit from QR recognition alone, share accounts/data, or bypass Staff Web permissions.",
            "zh": "## 历史、网络错误及港口切换\n\n### 历史、网络错误和港口切换\n\n#### 目标\n\n扫描失败时，门口扫描器读取正确消息，保持队列秩序并转接正确人员;不会单独纠正类别、轮数或付款。历史记录是根据`staffId`过去7天的签到记录，而非对Admin Web中所有租户MoovPass审计。 \n\n#### 屏幕与数据\n\n历史筛选所有、按会话、按日期或按条目通过;将记录分为今天、昨日和之前。每行包含代码、通行类型、使用/总营业额、合作伙伴和时间。扫描中的查询可以显示学生、班级、通行类型、剩余时间、最后一次扫描和联系信息。事件扫描不会默认出现在相同的历史记录中。 \n\n#### 操作流程\n\n- 轮流：转账RECEPTION/ACCOUNTANT审计和补充;不单独计算轮次数。 \n- 错误的班级/错误班次：使用查询后切换RECEPTION/ACADEMIC以验证日历。 \n- 家长表示已支付：编写代码、学生、班级、时间和通知;在门口不和账。 \n- 当网络故障时，停止扫描，恢复连接，然后检查历史记录/Dashboard近期扫描，再尝试。 \n- 如果状态仍不明，请记录案件并致电该班次负责人。 \n- 打开抽屉以根据需要更改语言，并在班次结束时登出。 \n\n### 要避免的错误\n\n- Staff Web 没有确认的离线队列，因此不保证自动同步。",
            "th": "## ประวัติ, ข้อผิดพลาดเครือข่าย และการโอนย้ายที่พอร์ต\n\n### ประวัติ, ข้อผิดพลาดเครือข่าย และการโอนย้ายที่พอร์ต\n\n#### วัตถุประสงค์\n\nเมื่อการสแกนล้มเหลว Gate Scanner จะอ่านข้อความที่ถูกต้อง รักษาลําดับคิว และโอนย้ายบุคคลที่ถูกต้อง;ไม่ได้แก้ไขคลาส จํานวนรอบ หรือการชําระเงินด้วยตัวเองประวัติคือประวัติการเช็คอินตาม `staffId` ใน 7 วันที่ผ่านมา ไม่ใช่การตรวจสอบ MoovPass ผู้เช่าทั้งหมดใน Admin Web\n\n#### หน้าจอและข้อมูล\n\nประวัติกรองทั้งหมด ผ่านตามเซสชัน ตามวัน หรือตามรายการ;จัดกลุ่มระเบียนเป็นวันนี้ เมื่อวาน และก่อนหน้าแต่ละบรรทัดมีรหัส ประเภทผ่าน อัตราการเปลี่ยนงานที่ใช้/รวม คู่หู และเวลาการค้นหาใน Scan สามารถระบุนักเรียน ชั้นเรียน ประเภทผ่าน การสแกนที่เหลือ สแกนล่าสุด และข้อมูลติดต่อที่ต้องการเก็บรักษาการสแกนเหตุการณ์จะไม่ถูกตั้งค่าให้แสดงในประวัติเดียวกัน \n\n#### กระบวนการปฏิบัติการ\n\n- ไม่ตามลําดับ: การโอนเงิน RECEPTION/ACCOUNTANT การตรวจสอบและเติมเงิน;อย่ารวมจํานวนรอบด้วยตัวเอง \n- คลาสผิด/กะผิด: ใช้ lookup แล้วสลับ RECEPTION/ACADEMIC เพื่อยืนยันปฏิทิน \n- ผู้ปกครองแจ้งว่าได้ชําระเงินแล้ว: เขียนรหัส นักเรียน ชั้นเรียน เวลา และแจ้ง;ไม่คืนดีที่ประตู \n- เมื่อเครือข่ายล้มเหลว ให้หยุดการสแกน กู้คืนการเชื่อมต่อ และตรวจสอบประวัติการสแกนล่าสุดDashboard ครั้งก่อนลองใหม่ \n- หากสถานะยังไม่ทราบ ให้บันทึกกรณีและโทรหาผู้รับผิดชอบกะ \n- เปิดลิ้นชักเพื่อเปลี่ยนภาษาตามต้องการและออกจากระบบเมื่อสิ้นสุดกะงาน \n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\n- Staff Web ไม่มีคิวออฟไลน์ที่ยืนยันแล้ว จึงไม่สัญญาว่าจะซิงค์ตัวเอง",
            "id": "## Riwayat, kesalahan jaringan, dan serah terima di port\n\n### Riwayat, kesalahan jaringan, dan serah terima di port\n\n#### Tujuan\n\nKetika pemindaian gagal, Pemindai Gerbang membaca pesan yang benar, menjaga antrean tetap tertib dan memindahkan orang yang tepat; tidak memperbaiki kelas, jumlah giliran, atau pembayaran secara otomatis. Riwayat adalah riwayat check-in menurut `staffId` dalam 7 hari terakhir, bukan audit MoovPass semua penyewa di Admin Web. \n\n#### Layar dan data\n\nFilter Riwayat Semua, lewat berdasarkan sesi, hari, atau entri; mengelompokkan catatan menjadi Hari Ini, Kemarin, dan Sebelumnya. Setiap baris memiliki kode, jenis operan, total pergantian yang digunakan/total, mitra, dan waktu. Pencarian di Pemindaian dapat menunjukkan siswa, kelas, jenis lulusan, sisa pemindaian terakhir, dan informasi kontak yang harus diamankan. Pemindaian acara tidak secara default muncul dalam Riwayat yang sama. \n\n#### Proses Operasi\n\n- Di luar giliran: transfer RECEPTION/ACCOUNTANT audit dan pengisian ulang; jangan menjumlahkan giliran sendirian. \n- Kelas salah/shift salah: gunakan pencarian lalu ganti RECEPTION/ACADEMIC untuk memverifikasi kalender. \n- Orang tua mengatakan mereka telah membayar: menulis kode, siswa, kelas, waktu, dan pemberitahuan; tidak berdamai di gerbang. \n- Ketika jaringan gagal, hentikan pemindaian, pulihkan koneksi, lalu periksa Riwayat/Dashboard pemindaian terbaru sebelum mencoba lagi. \n- Jika statusnya masih belum diketahui, catat kasus tersebut dan hubungi orang yang bertanggung jawab atas shift. \n- Buka Laci untuk mengubah bahasa sesuai kebutuhan dan keluar di akhir shift. \n\n### Kesalahan yang harus dihindari\n\n- Staff Web tidak memiliki antrean offline yang terkonfirmasi, sehingga tidak menjanjikan sinkronisasi dirinya sendiri.",
            "ms": "## Sejarah, ralat rangkaian, dan penyerahan di port\n\n### Sejarah, ralat rangkaian, dan penyerahan di port\n\n#### Objektif\n\nApabila imbasan gagal, Pengimbas Pintu membaca mesej yang betul, memastikan barisan teratur dan memindahkan orang yang betul; tidak membetulkan kelas, bilangan giliran atau pembayaran secara sendiri. Sejarah adalah sejarah daftar masuk mengikut `staffId` dalam 7 hari terakhir, bukan audit MoovPass semua penyewa dalam Admin Web. \n\n#### Skrin dan data\n\nSejarah menapis Semua, berlalu mengikut sesi, mengikut hari, atau mengikut entri; mengelompokkan rekod kepada Hari Ini, Semalam, dan Sebelumnya. Setiap baris mempunyai kod, jenis hantaran, jumlah perolehan yang digunakan/keseluruhan, rakan kongsi, dan masa. Carian dalam Imbasan boleh menunjukkan pelajar, kelas, jenis lulusan, baki, imbasan terakhir, dan maklumat hubungan yang perlu diamankan. Imbasan acara tidak secara lalai dipaparkan dalam Sejarah yang sama. \n\n#### Proses Operasi\n\n- Di luar giliran: pemindahan RECEPTION/ACCOUNTANT audit dan penambahan; jangan tambah giliran sendiri. \n- Kelas salah/syif salah: gunakan carian dan kemudian tukar RECEPTION/ACADEMIC untuk mengesahkan kalendar. \n- Ibu bapa mengatakan mereka telah membayar: menulis kod, pelajar, kelas, masa dan pemberitahuan; tidak berdamai di pintu masuk. \n- Apabila rangkaian gagal, hentikan imbasan, pulihkan sambungan, dan kemudian periksa Sejarah/ imbasanDashboard terkini sebelum mencuba lagi. \n- Jika status masih tidak diketahui, rakam kes dan hubungi orang yang bertanggungjawab ke atas syif. \n- Buka Laci untuk menukar bahasa mengikut keperluan dan log keluar pada akhir syif. \n\n### Kesilapan yang perlu dielakkan\n\n- Staff Web tidak mempunyai barisan luar talian yang disahkan, jadi ia tidak menjanjikan untuk menyelaraskan dirinya.",
            "fr": "## Historique, erreurs réseau et transfert au port\n\n### Historique, erreurs réseau et transfert au port\n\n#### Objectifs\n\nLorsque le scan échoue, le scanner de porte lit le message correct, maintient la file d’attente ordonnée et transfère la bonne personne ; ne corrige pas la classe, le nombre de tours ou le paiement en soi. L’historique est l’historique d’enregistrement selon le `staffId` des 7 derniers jours, pas un audit MoovPass tous les locataires du Admin Web. \n\n#### Écrans et données\n\nL’Historique filtre tout, les passages par session, par jour ou par entrée ; regroupe les enregistrements en Aujourd’hui, Hier et Précédent. Chaque ligne contient un code, un type de passe, un renouvellement utilisé/total, un partenaire et une heure. La recherche dans Scan peut indiquer l’étudiant, la classe, le type de réussite, le reste, le dernier scan, et les informations de contact à sécuriser. Les scans d’événements ne sont pas par défaut pour apparaître dans le même Historique. \n\n#### Processus d’opération\n\n- Hors de tour : transfert RECEPTION/ACCOUNTANT audit et recharge ; ne additionnez pas les tours seuls. \n- Mauvaise classe/mauvais shift : utilisez la recherche puis changez de RECEPTION/ACADEMIC pour vérifier le calendrier. \n- Les parents disent avoir payé : écrire le code, l’élève, la classe, l’heure et la notification ; ne pas se réconcilier à la porte. \n- Lorsque le réseau tombe en panne, arrêtez le scan, restaurez la connexion, puis vérifiez l’historique /Dashboard scans récents avant de réessayer. \n- Si le statut reste inconnu, enregistrer le dossier et appeler la personne responsable du service. \n- Ouvrir le Tiroir pour changer la langue si nécessaire et se déconnecter à la fin du service. \n\n### Erreurs à éviter\n\n- Staff Web n’a pas de file d’attente hors ligne confirmée, il ne promet donc pas de se synchroniser.",
            "es": "## Historial, errores de red y traspaso en el puerto\n\n### Historial, errores de red y transferencia en el puerto\n\n#### Objetivos\n\nCuando el escaneo falla, el Escáner de Puerta lee el mensaje correcto, mantiene la cola ordenada y transfiere a la persona correcta; no corrige la clase, el número de turnos ni el pago por sí solo. El historial es el historial de registro según el `staffId` de los últimos 7 días, no una auditoría MoovPass todos los inquilinos del Admin Web. \n\n#### Pantallas y datos\n\nHistorial filtra todo, pasa por sesión, por día o por entrada; agrupa los registros en Hoy, Ayer y Anterior. Cada línea tiene un código, tipo de aprobado, rotación usada/total, compañero y hora. La búsqueda en Escaneo puede indicar el estudiante, clase, tipo de aprobado, resto, último escaneo y información de contacto a asegurar. Los escaneos de eventos no aparecen por defecto en el mismo Historial. \n\n#### Proceso de Operación\n\n- Fuera de turno: transferir RECEPTION/ACCOUNTANT auditoría y recarga; no sumar turnos por sí solos. \n- Clase incorrecta/turno incorrecto: usa la búsqueda y luego cambia RECEPTION/ACADEMIC para verificar el calendario. \n- Los padres dicen que han pagado: escriben código, alumno, clase, hora y notificación; no se reconcilian en la puerta. \n- Cuando falla la red, detener el escaneo, restaurar la conexión y luego revisar el Historial/Dashboard escaneos recientes antes de intentarlo de nuevo. \n- Si el estado sigue desconocido, registrar el caso y llamar a la persona responsable del turno. \n- Abrir el Cajón para cambiar el idioma según sea necesario y cerrar sesión al final del turno. \n\n### Errores que evitar\n\n- Staff Web no tiene una cola confirmada fuera de línea, por lo que no promete sincronizarse solo."
          },
          "practicePath": "https://staff.moovpark.com/",
          "practiceLabel": {
            "vi": "Mở Staff Web",
            "en": "Open Staff Web",
            "zh": "开放 Staff 网络",
            "th": "เปิดเว็บStaff",
            "id": "Buka Staff Web",
            "ms": "Buka Web Staff",
            "fr": "Ouvert Staff Web",
            "es": "Open Staff Web"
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
              "zh": "历史课程默认有多长？",
              "th": "ประวัติศาสตร์โดยค่าเริ่มต้นมีความยาวเท่าไหร่?",
              "id": "Berapa panjang Sejarah secara default?",
              "ms": "Berapa lama Sejarah secara lalai?",
              "fr": "Quelle est la longueur de l’Histoire par défaut ?",
              "es": "¿Cuánto dura la Historia por defecto?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "7 ngày gần nhất",
                  "en": "The latest seven days",
                  "zh": "过去7天",
                  "th": "7 วันที่ผ่านมา",
                  "id": "7 hari terakhir",
                  "ms": "7 hari terakhir",
                  "fr": "Les 7 derniers jours",
                  "es": "Últimos 7 días"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 7: 7 ngày gần nhất giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 7: The latest seven days prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景7：过去7天有助于避免错误摄入并保持痕迹。",
              "th": "สถานการณ์ที่ 7: 7 วันที่ผ่านมาช่วยป้องกันการบริโภคผิดวิธีและเก็บร่องรอย",
              "id": "Skenario 7: 7 hari terakhir membantu menghindari konsumsi yang salah dan menjaga jejak.",
              "ms": "Senario 7: 7 hari terakhir membantu mengelakkan pengambilan yang salah dan mengekalkan kesan.",
              "fr": "Scénario 7 : Les 7 derniers jours aident à éviter une mauvaise consommation et à garder des traces.",
              "es": "Escenario 7: Los últimos 7 días ayudan a evitar un consumo incorrecto y a dejar rastros."
            }
          },
          {
            "question": {
              "vi": "History này thuộc phạm vi nào?",
              "en": "What is this History scoped to?",
              "zh": "这段历史的范围是什么？",
              "th": "ขอบเขตของประวัติศาสตร์นี้คืออะไร?",
              "id": "Apa cakupan Sejarah ini?",
              "ms": "Apakah skop Sejarah ini?",
              "fr": "Quelle est la portée de cette Histoire ?",
              "es": "¿Cuál es el alcance de esta Historia?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Nhân viên đang đăng nhập",
                  "en": "The signed-in staff member",
                  "zh": "员工正在签到。",
                  "th": "พนักงานกําลังลงชื่อเข้าใช้",
                  "id": "Karyawan sedang masuk",
                  "ms": "Pekerja sedang log masuk",
                  "fr": "Les employés s’inscrivent",
                  "es": "Los empleados están registrando"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 8: Nhân viên đang đăng nhập giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 8: The signed-in staff member prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景8：员工登录是为了避免误用并保持记录。",
              "th": "สถานการณ์ที่ 8: พนักงานเข้าสู่ระบบเพื่อหลีกเลี่ยงการบริโภคผิดวัตถุประสงค์และเก็บร่องรอย",
              "id": "Skenario 8: Karyawan masuk untuk membantu menghindari konsumsi yang salah dan menjaga jejak.",
              "ms": "Senario 8: Pekerja log masuk untuk membantu mengelakkan salah guna dan mengekalkan jejak.",
              "fr": "Scénario 8 : L’employé se connecte pour éviter la mauvaise consommation et garder des traces.",
              "es": "Escenario 8: El empleado inicia sesión para ayudar a evitar el consumo indebido y mantener rastros."
            }
          },
          {
            "question": {
              "vi": "Mất mạng sau khi quét nên làm gì?",
              "en": "What follows a network error after scanning?",
              "zh": "如果我在扫描后失去生命，我该怎么办？",
              "th": "ฉันควรทําอย่างไรหากฉันเสียชีวิตหลังจากการสแกน?",
              "id": "Apa yang harus saya lakukan jika saya kehilangan nyawa setelah pemindaian?",
              "ms": "Apa yang patut saya lakukan jika saya kehilangan nyawa selepas imbasan?",
              "fr": "Que dois-je faire si je perds la vie après un scanner ?",
              "es": "¿Qué debo hacer si pierdo la vida tras una ecografía?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Khôi phục mạng và kiểm History trước khi thử lại",
                  "en": "Restore connectivity and check History before retrying",
                  "zh": "恢复网络并查看历史记录后再尝试",
                  "th": "กู้คืนเครือข่ายและตรวจสอบประวัติก่อนลองใหม่อีกครั้ง",
                  "id": "Pulihkan jaringan dan periksa Riwayat sebelum mencoba lagi",
                  "ms": "Pulihkan rangkaian dan semak Sejarah sebelum mencuba lagi",
                  "fr": "Restaurez le réseau et vérifiez l’historique avant d’essayer à nouveau",
                  "es": "Restaura la red y revisa el Historial antes de intentarlo de nuevo"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 9: Khôi phục mạng và kiểm History trước khi thử lại giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 9: Restore connectivity and check History before retrying prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景9：恢复网络并在再次尝试前检查历史记录，有助于避免误用并保留痕迹。",
              "th": "สถานการณ์ที่ 9: การกู้คืนเครือข่ายและตรวจสอบประวัติก่อนลองใหม่ช่วยหลีกเลี่ยงการใช้ผิดและรักษาร่องรอย",
              "id": "Skenario 9: Memulihkan jaringan dan memeriksa Riwayat sebelum mencoba lagi membantu menghindari salah konsumsi dan menjaga jejak.",
              "ms": "Senario 9: Memulihkan rangkaian dan memeriksa Sejarah sebelum mencuba lagi membantu mengelakkan salah guna dan mengekalkan jejak.",
              "fr": "Scénario 9 : Restaurer le réseau et vérifier l’historique avant de réessayer aide à éviter la mauvaise consommation et à préserver les traces.",
              "es": "Escenario 9: Restaurar la red y comprobar el Historial antes de intentarlo de nuevo ayuda a evitar el consumo indebido y a preservar las huellas."
            }
          },
          {
            "question": {
              "vi": "Hết lượt chuyển ai?",
              "en": "Who handles no-credit cases?",
              "zh": "谁是转移的终点？",
              "th": "ใครคือจุดสิ้นสุดของการโอนย้าย?",
              "id": "Siapa yang akan menjadi akhir dari transfer?",
              "ms": "Siapakah penghujung pemindahan?",
              "fr": "Qui est la fin du transfert ?",
              "es": "¿Quién es el final de la transferencia?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "RECEPTION hoặc ACCOUNTANT",
                  "en": "RECEPTION or ACCOUNTANT",
                  "zh": "RECEPTION 或 ACCOUNTANT",
                  "th": "RECEPTION หรือ ACCOUNTANT",
                  "id": "RECEPTION atau ACCOUNTANT",
                  "ms": "RECEPTION atau ACCOUNTANT",
                  "fr": "RECEPTION ou ACCOUNTANT",
                  "es": "RECEPTION o ACCOUNTANT"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 10: RECEPTION hoặc ACCOUNTANT giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 10: RECEPTION or ACCOUNTANT prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景10： RECEPTION 或 ACCOUNTANT 有助于避免误用并保持痕迹。",
              "th": "สถานการณ์ที่ 10: RECEPTION หรือ ACCOUNTANT ช่วยป้องกันการบริโภคผิดวัตถุประสงค์และเก็บร่องรอย",
              "id": "Skenario 10: RECEPTION atau ACCOUNTANT membantu menghindari konsumsi yang salah dan menjaga jejak.",
              "ms": "Senario 10: RECEPTION atau ACCOUNTANT membantu mengelakkan salah guna dan mengekalkan jejak.",
              "fr": "Scénario 10 : RECEPTION ou ACCOUNTANT aide à éviter la mauvaise consommation et à garder des traces.",
              "es": "Escenario 10: RECEPTION o ACCOUNTANT ayuda a evitar el mal consumo y a dejar rastros."
            }
          },
          {
            "question": {
              "vi": "Sai lớp hoặc ca chuyển ai?",
              "en": "Who handles wrong Class/session?",
              "zh": "谁在错误的班级或班次里？",
              "th": "ใครอยู่ผิดคลาสหรือกะ?",
              "id": "Siapa yang salah kelas atau shift?",
              "ms": "Siapa yang berada dalam kelas atau syif yang salah?",
              "fr": "Qui est dans la mauvaise classe ou le mauvais quart ?",
              "es": "¿Quién está en la clase o turno equivocado?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "RECEPTION hoặc ACADEMIC",
                  "en": "RECEPTION or ACADEMIC",
                  "zh": "RECEPTION 或 ACADEMIC",
                  "th": "RECEPTION หรือ ACADEMIC",
                  "id": "RECEPTION atau ACADEMIC",
                  "ms": "RECEPTION atau ACADEMIC",
                  "fr": "RECEPTION ou ACADEMIC",
                  "es": "RECEPTION o ACADEMIC"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 11: RECEPTION hoặc ACADEMIC giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 11: RECEPTION or ACADEMIC prevents incorrect consumption and preserves an audit trail.",
              "zh": "情景11： RECEPTION 或 ACADEMIC 有助于避免误用并保持痕迹。",
              "th": "สถานการณ์ที่ 11: RECEPTION หรือ ACADEMIC ช่วยป้องกันการบริโภคผิดวิธีและเก็บร่องรอย",
              "id": "Skenario 11: RECEPTION atau ACADEMIC membantu menghindari konsumsi yang salah dan menjaga jejak.",
              "ms": "Senario 11: RECEPTION atau ACADEMIC membantu mengelakkan salah guna dan mengekalkan kesan.",
              "fr": "Scénario 11 : RECEPTION ou ACADEMIC aide à éviter la mauvaise consommation et à garder des traces.",
              "es": "Escenario 11: RECEPTION o ACADEMIC ayuda a evitar el mal consumo y a dejar rastros."
            }
          },
          {
            "question": {
              "vi": "GATE_SCANNER có quản trị key không?",
              "en": "Can GATE_SCANNER administer keys?",
              "zh": "GATE_SCANNER 有密钥管理吗？",
              "th": "GATE_SCANNER มีการจัดการกุญแจหรือไม่?",
              "id": "Apakah GATE_SCANNER memiliki administrasi kunci?",
              "ms": "Adakah GATE_SCANNER mempunyai pentadbiran utama?",
              "fr": "Est-ce GATE_SCANNER une administration clé ?",
              "es": "¿GATE_SCANNER tiene administración clave?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không, chỉ scan và lookup theo quyền",
                  "en": "No, only authorized scan and lookup",
                  "zh": "不，只有在获得许可后才能扫描和查找",
                  "th": "ไม่ สแกนและค้นหาได้เฉพาะเมื่อได้รับอนุญาตเท่านั้น",
                  "id": "Tidak, hanya memindai dan mencari dengan izin",
                  "ms": "Tidak, hanya imbas dan cari dengan kebenaran",
                  "fr": "Non, seulement scanner et rechercher avec permission",
                  "es": "No, solo escanea y busca con permiso"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Quét lại liên tục",
                  "en": "Scan repeatedly",
                  "zh": "连续重扫描",
                  "th": "การสแกนซ้ําอย่างต่อเนื่อง",
                  "id": "Pemindaian ulang secara terus-menerus",
                  "ms": "Pengimbasan semula berterusan",
                  "fr": "Re-balayage continu",
                  "es": "Reescaneo continuo"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Tự sửa dữ liệu hoặc số lượt",
                  "en": "Edit data or credits",
                  "zh": "自我更正数据或访问次数",
                  "th": "ข้อมูลแก้ไขตัวเองหรือจํานวนครั้งที่เข้าชม",
                  "id": "Data yang mengoreksi sendiri atau jumlah kunjungan",
                  "ms": "Data yang betul sendiri atau bilangan lawatan",
                  "fr": "Données ou nombre de visites auto-correctes",
                  "es": "Datos o número de visitas autocorrectos"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua kết quả trên màn hình",
                  "en": "Ignore the on-screen result",
                  "zh": "跳过屏幕上的结果",
                  "th": "ข้ามผลลัพธ์บนหน้าจอ",
                  "id": "Lewati hasil di layar",
                  "ms": "Langkau keputusan di skrin",
                  "fr": "Ignorez les résultats à l’écran",
                  "es": "Salta los resultados en pantalla"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 12: Không, chỉ scan và lookup theo quyền giúp tránh consume sai và giữ được dấu vết.",
              "en": "Scenario 12: No, only authorized scan and lookup prevents incorrect consumption and preserves an audit trail.",
              "zh": "场景12：不，只有按照权限扫描和查找有助于避免错误消费并保持痕迹。",
              "th": "สถานการณ์ที่ 12: ไม่ การสแกนและค้นหาตามสิทธิ์เท่านั้นที่ช่วยหลีกเลี่ยงการใช้งานผิดและเก็บการติดตาม",
              "id": "Skenario 12: Tidak, hanya pemindaian dan pencarian berdasarkan izin yang membantu menghindari konsumsi yang salah dan menjaga jejak.",
              "ms": "Senario 12: Tidak, hanya imbasan dan carian mengikut kebenaran yang membantu mengelakkan penggunaan yang salah dan mengekalkan jejak.",
              "fr": "Scénario 12 : Non, uniquement le scan et la recherche selon les permissions permettent d’éviter une mauvaise consommation et de garder des traces.",
              "es": "Escenario 12: No, solo escanear y consultar según los permisos ayuda a evitar un consumo incorrecto y a mantener rastros."
            }
          }
        ]
      }
    }
  ]
};
