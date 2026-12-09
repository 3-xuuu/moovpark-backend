export default {
  "role": "CASHIER",
  "slug": "moovpark-for-cashier",
  "coverImageUrl": "https://storage.googleapis.com/moovpark-media/web/academy-banners/accounting-finance.webp",
  "accessMode": "ROLE_LOCKED",
  "level": "BEGINNER",
  "sortOrder": 105,
  "title": {
    "vi": "Thu ngân quầy điểm",
    "en": "Points cashier",
    "zh": "积分收银员",
    "th": "แคชเชียร์แต้ม",
    "id": "Kasir poin",
    "ms": "Juruwang mata",
    "fr": "Caissier de points",
    "es": "Cajero de puntos"
  },
  "summary": {
    "vi": "Nhận diện khách, trừ điểm, in biên lai và đóng ca đúng quy trình.",
    "en": "Identify customers, redeem points, print receipts, and close shifts correctly.",
    "zh": "识别客户、扣分、打印小票并正确交班。",
    "th": "ระบุลูกค้า ใช้แต้ม พิมพ์ใบเสร็จ และปิดกะอย่างถูกต้อง",
    "id": "Kenali pelanggan, potong poin, cetak struk, dan tutup shift dengan benar.",
    "ms": "Kenal pelanggan, potong mata, cetak resit dan tutup syif dengan betul.",
    "fr": "Identifier les clients, débiter les points, imprimer les reçus et clôturer les services.",
    "es": "Identificar clientes, canjear puntos, imprimir recibos y cerrar turnos."
  },
  "description": {
    "vi": "Khoá dành riêng cho vai trò CASHIER: chỉ dùng quầy ví điểm, không nạp điểm, không sửa ví và không vào các màn quản trị khác.",
    "en": "Course for the CASHIER role: use the points POS only; no top-up, no wallet edits, and no other admin screens.",
    "zh": "专为 CASHIER 角色：仅使用积分收银台，不充值、不修改钱包，也不进入其他管理页面。",
    "th": "คอร์สสำหรับบทบาท CASHIER: ใช้เฉพาะ POS แต้ม ไม่เติมแต้ม ไม่แก้กระเป๋า และไม่เข้าหน้าจัดการอื่น",
    "id": "Kursus khusus peran CASHIER: hanya POS poin; tanpa isi ulang, tanpa edit dompet, dan tanpa layar admin lain.",
    "ms": "Kursus khas peranan CASHIER: hanya POS mata; tiada tambah nilai, tiada sunting dompet dan tiada skrin admin lain.",
    "fr": "Cours réservé au rôle CASHIER : caisse de points uniquement, sans recharge ni modification de portefeuille.",
    "es": "Curso para el rol CASHIER: solo caja de puntos, sin recargas ni edición de carteras."
  },
  "chapters": [
    {
      "slug": "cashier-pos-daily-flow",
      "title": {
        "vi": "Quầy điểm: nhận diện, trừ điểm, biên lai",
        "en": "Points POS: identify, redeem, receipt",
        "zh": "积分收银：识别、扣分、小票",
        "th": "POS แต้ม: ระบุ ใช้แต้ม ใบเสร็จ",
        "id": "POS poin: kenali, potong poin, struk",
        "ms": "POS mata: kenal, potong mata, resit",
        "fr": "Caisse : identifier, débiter, reçu",
        "es": "Caja: identificar, canjear, recibo"
      },
      "accessPolicy": "INHERIT_COURSE",
      "lessons": [
        {
          "slug": "cashier-pos-daily-flow",
          "title": {
            "vi": "Một giao dịch chuẩn tại quầy điểm",
            "en": "A standard points POS transaction",
            "zh": "积分收银台的标准交易",
            "th": "ธุรกรรมมาตรฐานที่ POS แต้ม",
            "id": "Transaksi standar di POS poin",
            "ms": "Transaksi standard di POS mata",
            "fr": "Une transaction standard à la caisse",
            "es": "Una transacción estándar en caja"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Một giao dịch chuẩn tại quầy điểm\n\nThu ngân chỉ thao tác trên quầy ví điểm. Mỗi giao dịch gồm bốn bước: nhận diện khách, kiểm số dư, xác nhận món và in biên lai. Chỉ giao dịch do chính mình tạo trong ca mới được huỷ.\n\n### Quy trình thao tác\n- Quét thẻ hoặc nhập mã; đọc tên và số dư trước khi trừ.\n- Chọn món, kiểm tổng tiền và xác nhận; không tự sửa giá.\n- In hoặc gửi biên lai, rồi kiểm giao dịch xuất hiện trong lịch sử ca.\n\n### Lỗi cần tránh\n- Đừng nạp điểm, sửa số dư hoặc mở ví khách ở màn khác.\n- Đừng huỷ giao dịch của người khác hoặc ngoài ca của mình.",
            "en": "## A standard points POS transaction\n\nCashiers work only in the points POS. Every transaction has four steps: identify the customer, check the balance, confirm the items, and print the receipt. Only a transaction created by you during your shift can be cancelled.\n\n### Procedure\n- Scan the card or enter the code; read the name and balance before redeeming.\n- Select items, check the total, and confirm; never edit a price.\n- Print or send the receipt, then confirm the transaction appears in shift history.\n\n### Avoid\n- Do not top up points, edit balances, or open customer wallets elsewhere.\n- Do not cancel another person’s transaction or one outside your shift.",
            "zh": "## 积分收银台的标准交易\n\n收银员只在积分收银台操作。每笔交易四步：识别客户、核对余额、确认商品、打印小票。只能取消自己在本班次创建的交易。\n\n### 操作步骤\n- 扫描卡或输入代码，扣分前读姓名和余额。\n- 选择商品、核对总额并确认；不要自行改价。\n- 打印或发送小票，并确认交易出现在班次历史。\n\n### 常见错误\n- 不要充值、改余额或在其他页面打开客户钱包。\n- 不要取消他人或非本班次的交易。",
            "th": "## ธุรกรรมมาตรฐานที่ POS แต้ม\n\nแคชเชียร์ทำงานเฉพาะ POS แต้ม ทุกธุรกรรมมีสี่ขั้น: ระบุลูกค้า ตรวจยอด ยืนยันรายการ และพิมพ์ใบเสร็จ ยกเลิกได้เฉพาะธุรกรรมที่ตนสร้างในกะ\n\n### ขั้นตอนการใช้งาน\n- สแกนบัตรหรือกรอกรหัส อ่านชื่อและยอดก่อนใช้แต้ม\n- เลือกสินค้า ตรวจยอดรวม และยืนยัน ห้ามแก้ราคาเอง\n- พิมพ์หรือส่งใบเสร็จ แล้วตรวจว่าธุรกรรมปรากฏในประวัติกะ\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าเติมแต้ม แก้ยอด หรือเปิดกระเป๋าลูกค้าที่หน้าอื่น\n- อย่ายกเลิกธุรกรรมของผู้อื่นหรือนอกกะของตน",
            "id": "## Transaksi standar di POS poin\n\nKasir hanya bekerja di POS poin. Setiap transaksi punya empat langkah: kenali pelanggan, cek saldo, konfirmasi item, dan cetak struk. Hanya transaksi yang Anda buat dalam shift ini yang dapat dibatalkan.\n\n### Alur kerja\n- Pindai kartu atau masukkan kode; baca nama dan saldo sebelum memotong.\n- Pilih item, cek total, dan konfirmasi; jangan ubah harga.\n- Cetak atau kirim struk, lalu pastikan transaksi muncul di riwayat shift.\n\n### Kesalahan umum\n- Jangan isi poin, ubah saldo, atau membuka dompet pelanggan di layar lain.\n- Jangan batalkan transaksi orang lain atau di luar shift Anda.",
            "ms": "## Transaksi standard di POS mata\n\nJuruwang hanya bekerja di POS mata. Setiap transaksi ada empat langkah: kenal pelanggan, semak baki, sahkan item dan cetak resit. Hanya transaksi yang anda cipta dalam syif ini boleh dibatalkan.\n\n### Langkah kerja\n- Imbas kad atau masukkan kod; baca nama dan baki sebelum potong.\n- Pilih item, semak jumlah dan sahkan; jangan ubah harga.\n- Cetak atau hantar resit, kemudian pastikan transaksi muncul dalam sejarah syif.\n\n### Kesilapan biasa\n- Jangan tambah mata, ubah baki atau membuka dompet pelanggan di skrin lain.\n- Jangan batalkan transaksi orang lain atau luar syif anda.",
            "fr": "## Une transaction standard à la caisse\n\nLe caissier travaille uniquement à la caisse de points. Quatre étapes : identifier, vérifier le solde, confirmer les articles, imprimer le reçu. Seules vos transactions du service peuvent être annulées.\n\n### Procédure\n- Scannez la carte ou saisissez le code ; lisez nom et solde avant de débiter.\n- Sélectionnez les articles, vérifiez le total et confirmez ; ne modifiez pas les prix.\n- Imprimez ou envoyez le reçu, puis vérifiez la transaction dans l’historique.\n\n### Erreurs à éviter\n- N’ajoutez pas de points, ne modifiez pas les soldes et n’ouvrez pas d’autres portefeuilles.\n- N’annulez pas la transaction d’un autre ou hors de votre service.",
            "es": "## Una transacción estándar en caja\n\nEl cajero trabaja solo en la caja de puntos. Cuatro pasos: identificar, verificar saldo, confirmar artículos e imprimir recibo. Solo puede anular sus transacciones del turno.\n\n### Procedimiento\n- Escanee la tarjeta o introduzca el código; lea nombre y saldo antes de canjear.\n- Seleccione artículos, verifique el total y confirme; no edite precios.\n- Imprima o envíe el recibo y confirme la transacción en el historial.\n\n### Errores a evitar\n- No recargue puntos, edite saldos ni abra carteras en otras pantallas.\n- No anule transacciones ajenas o fuera de su turno."
          },
          "practicePath": "/admin/points/pos",
          "practiceLabel": {
            "vi": "Mở quầy điểm",
            "en": "Open points POS",
            "zh": "打开积分收银台",
            "th": "เปิด POS แต้ม",
            "id": "Buka POS poin",
            "ms": "Buka POS mata",
            "fr": "Ouvrir la caisse",
            "es": "Abrir caja"
          },
          "durationSec": 300,
          "accessPolicy": "INHERIT_COURSE"
        }
      ]
    },
    {
      "slug": "cashier-shift-and-security",
      "title": {
        "vi": "Đóng ca, đối soát và bàn giao",
        "en": "Shift close, reconciliation, and handover",
        "zh": "交班、对账与交接",
        "th": "ปิดกะ กระทบยอด และส่งมอบ",
        "id": "Tutup shift, rekonsiliasi, dan serah terima",
        "ms": "Tutup syif, rekonsiliasi dan serah tugas",
        "fr": "Clôture, rapprochement et passation",
        "es": "Cierre, conciliación y relevo"
      },
      "accessPolicy": "INHERIT_COURSE",
      "lessons": [
        {
          "slug": "cashier-shift-and-security",
          "title": {
            "vi": "Đối chiếu tiền mặt, biên lai và bảo mật quầy",
            "en": "Reconcile cash, receipts, and desk security",
            "zh": "核对现金、小票与柜台安全",
            "th": "กระทบยอดเงินสด ใบเสร็จ และความปลอดภัยเคาน์เตอร์",
            "id": "Rekonsiliasi kas, struk, dan keamanan meja",
            "ms": "Rekonsiliasi tunai, resit dan keselamatan kaunter",
            "fr": "Rapprocher caisse, reçus et sécurité",
            "es": "Conciliar efectivo, recibos y seguridad"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Đối chiếu tiền mặt, biên lai và bảo mật quầy\n\nCuối ca, thu ngân đối chiếu tổng thu, tiền mặt, biên lai và giao dịch huỷ. Mọi chênh lệch phải ghi chú và báo người phụ trách. Không mang dữ liệu khách ra ngoài hoặc dùng tài khoản của người khác.\n\n### Quy trình thao tác\n- Đếm tiền mặt, khớp với tổng ca và giữ biên lai huỷ riêng để giải trình.\n- Ghi chú giao dịch bất thường và bàn giao ca kế tiếp qua kênh chính thức.\n- Đăng xuất khỏi thiết bị quầy và không lưu mật khẩu trên máy dùng chung.\n\n### Lỗi cần tránh\n- Đừng tự bù tiền hoặc sửa giao dịch để cân ca; báo người phụ trách.\n- Đừng chụp hoặc chia sẻ màn hình có thông tin khách cho người ngoài.",
            "en": "## Reconcile cash, receipts, and desk security\n\nAt shift end, reconcile total sales, cash, receipts, and cancelled transactions. Record every difference and report it to the supervisor. Never take customer data outside or use another person’s account.\n\n### Procedure\n- Count cash, match the shift total, and keep cancelled receipts for explanation.\n- Note unusual transactions and hand over to the next shift through the official channel.\n- Sign out of the POS device and never save passwords on a shared machine.\n\n### Avoid\n- Do not add money or edit transactions to balance the shift; report it.\n- Do not photograph or share screens containing customer information.",
            "zh": "## 核对现金、小票与柜台安全\n\n班末核对总销售、现金、小票和取消交易。所有差异都要记录并报告主管。不要把客户数据带出，也不要使用他人账号。\n\n### 操作步骤\n- 清点现金、与班次总额核对，并保留取消小票备查。\n- 记录异常交易，并通过正式渠道交接下一班。\n- 退出收银设备，共用机器不要保存密码。\n\n### 常见错误\n- 不要自行补钱或改交易来平账，应上报负责人。\n- 不要拍照或把含客户信息的屏幕分享给外人。",
            "th": "## กระทบยอดเงินสด ใบเสร็จ และความปลอดภัยเคาน์เตอร์\n\nตอนสิ้นกะ กระทบยอดยอดขาย เงินสด ใบเสร็จ และธุรกรรมยกเลิก บันทึกทุกส่วนต่างและรายงานหัวหน้า ห้ามนำข้อมูลลูกค้าออกหรือใช้บัญชีผู้อื่น\n\n### ขั้นตอนการใช้งาน\n- นับเงินสด ให้ตรงยอดกะ และเก็บใบเสร็จยกเลิกเพื่อชี้แจง\n- บันทึกธุรกรรมผิดปกติและส่งมอบกะถัดไปผ่านช่องทางทางการ\n- ออกจากอุปกรณ์ POS และอย่าบันทึกรหัสบนเครื่องร่วม\n\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n- อย่าเติมเงินหรือแก้ธุรกรรมเพื่อให้ยอดลงตัว ให้รายงานหัวหน้า\n- อย่าถ่ายภาพหรือแชร์หน้าจอที่มีข้อมูลลูกค้าให้ผู้อื่น",
            "id": "## Rekonsiliasi kas, struk, dan keamanan meja\n\nDi akhir shift, rekonsiliasi total penjualan, kas, struk, dan transaksi batal. Catat setiap selisih dan laporkan ke atasan. Jangan membawa data pelanggan keluar atau memakai akun orang lain.\n\n### Alur kerja\n- Hitung kas, cocokkan total shift, dan simpan struk batal untuk penjelasan.\n- Catat transaksi tidak biasa dan serah terima ke shift berikut lewat saluran resmi.\n- Keluar dari perangkat POS dan jangan simpan kata sandi di mesin bersama.\n\n### Kesalahan umum\n- Jangan menambah uang atau mengedit transaksi untuk menyeimbangkan shift; laporkan.\n- Jangan memotret atau membagikan layar berisi data pelanggan.",
            "ms": "## Rekonsiliasi tunai, resit dan keselamatan kaunter\n\nPada akhir syif, rekonsiliasi jumlah jualan, tunai, resit dan transaksi batal. Catat setiap beza dan laporkan kepada penyelia. Jangan bawa data pelanggan keluar atau guna akaun orang lain.\n\n### Langkah kerja\n- Kira tunai, padankan jumlah syif dan simpan resit batal untuk penjelasan.\n- Catat transaksi luar biasa dan serah tugas kepada syif seterusnya melalui saluran rasmi.\n- Log keluar peranti POS dan jangan simpan kata laluan pada mesin kongsi.\n\n### Kesilapan biasa\n- Jangan tambah wang atau ubah transaksi untuk mengimbangi syif; laporkan.\n- Jangan mengambil gambar atau berkongsi skrin berisi data pelanggan.",
            "fr": "## Rapprocher caisse, reçus et sécurité\n\nEn fin de service, rapprochez ventes, caisse, reçus et annulations. Notez chaque écart et signalez-le. Ne sortez pas les données clients et n’utilisez pas un autre compte.\n\n### Procédure\n- Comptez la caisse, rapprochez le total et conservez les reçus annulés.\n- Notez les transactions inhabituelles et transmettez par le canal officiel.\n- Déconnectez-vous du terminal et n’enregistrez pas de mot de passe.\n\n### Erreurs à éviter\n- N’ajoutez pas d’argent et ne modifiez pas les transactions ; signalez l’écart.\n- Ne photographiez pas et ne partagez pas les écrans clients.",
            "es": "## Conciliar efectivo, recibos y seguridad\n\nAl cerrar, concilie ventas, efectivo, recibos y anulaciones. Registre diferencias y avise al supervisor. No saque datos de clientes ni use cuentas ajenas.\n\n### Procedimiento\n- Cuente efectivo, cuadre el total y guarde recibos anulados.\n- Anote transacciones inusuales y entregue por el canal oficial.\n- Cierre sesión en el POS y no guarde contraseñas.\n\n### Errores a evitar\n- No agregue dinero ni edite transacciones; informe la diferencia.\n- No fotografíe ni comparta pantallas con datos de clientes."
          },
          "practicePath": "/admin/transactions?tab=shift",
          "practiceLabel": {
            "vi": "Mở ca thu",
            "en": "Open shift",
            "zh": "打开班次",
            "th": "เปิดกะ",
            "id": "Buka shift",
            "ms": "Buka syif",
            "fr": "Ouvrir le service",
            "es": "Abrir turno"
          },
          "durationSec": 270,
          "accessPolicy": "INHERIT_COURSE"
        }
      ]
    }
  ]
};
