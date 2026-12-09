BEGIN;

CREATE TEMP TABLE _cashier_schema_guard (
    academy_tables_ready BOOLEAN NOT NULL,
    options_i18n_ready BOOLEAN NOT NULL,
    lesson_access_ready BOOLEAN NOT NULL,
    CONSTRAINT cashier_tables_must_exist CHECK (academy_tables_ready),
    CONSTRAINT cashier_options_i18n_must_exist CHECK (options_i18n_ready),
    CONSTRAINT cashier_lesson_access_must_exist CHECK (lesson_access_ready)
) ON COMMIT DROP;
INSERT INTO _cashier_schema_guard
SELECT to_regclass('academy_courses') IS NOT NULL
       AND to_regclass('academy_quiz_questions') IS NOT NULL,
       EXISTS (
           SELECT 1 FROM information_schema.columns
           WHERE table_schema = current_schema()
             AND table_name = 'academy_quiz_questions'
             AND column_name = 'options_i18n'
       ),
       (SELECT COUNT(*) = 2 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'academy_lessons'
          AND column_name IN ('access_policy', 'required_capabilities'));

CREATE TEMP TABLE _cashier_courses (
    slug TEXT PRIMARY KEY, level TEXT NOT NULL, sort_order INTEGER NOT NULL,
    estimated_min INTEGER NOT NULL, lesson_count INTEGER NOT NULL, publish BOOLEAN NOT NULL,
    title TEXT NOT NULL, title_i18n TEXT NOT NULL, summary TEXT, summary_i18n TEXT,
    description TEXT, description_i18n TEXT, cover_image_url TEXT
) ON COMMIT DROP;
INSERT INTO _cashier_courses (slug, level, sort_order, estimated_min, lesson_count, publish, title, title_i18n, summary, summary_i18n, description, description_i18n, cover_image_url) VALUES
    (E'moovpark-for-cashier', E'BEGINNER', 105, 10, 2, TRUE, E'Thu ngân quầy điểm', E'{"vi":"Thu ngân quầy điểm","en":"Points cashier","zh":"积分收银员","th":"แคชเชียร์แต้ม","id":"Kasir poin","ms":"Juruwang mata","fr":"Caissier de points","es":"Cajero de puntos"}'::jsonb::text, E'Nhận diện khách, trừ điểm, in biên lai và đóng ca đúng quy trình.', E'{"vi":"Nhận diện khách, trừ điểm, in biên lai và đóng ca đúng quy trình.","en":"Identify customers, redeem points, print receipts, and close shifts correctly.","zh":"识别客户、扣分、打印小票并正确交班。","th":"ระบุลูกค้า ใช้แต้ม พิมพ์ใบเสร็จ และปิดกะอย่างถูกต้อง","id":"Kenali pelanggan, potong poin, cetak struk, dan tutup shift dengan benar.","ms":"Kenal pelanggan, potong mata, cetak resit dan tutup syif dengan betul.","fr":"Identifier les clients, débiter les points, imprimer les reçus et clôturer les services.","es":"Identificar clientes, canjear puntos, imprimir recibos y cerrar turnos."}'::jsonb::text, E'Khoá dành riêng cho vai trò CASHIER: chỉ dùng quầy ví điểm, không nạp điểm, không sửa ví và không vào các màn quản trị khác.', E'{"vi":"Khoá dành riêng cho vai trò CASHIER: chỉ dùng quầy ví điểm, không nạp điểm, không sửa ví và không vào các màn quản trị khác.","en":"Course for the CASHIER role: use the points POS only; no top-up, no wallet edits, and no other admin screens.","zh":"专为 CASHIER 角色：仅使用积分收银台，不充值、不修改钱包，也不进入其他管理页面。","th":"คอร์สสำหรับบทบาท CASHIER: ใช้เฉพาะ POS แต้ม ไม่เติมแต้ม ไม่แก้กระเป๋า และไม่เข้าหน้าจัดการอื่น","id":"Kursus khusus peran CASHIER: hanya POS poin; tanpa isi ulang, tanpa edit dompet, dan tanpa layar admin lain.","ms":"Kursus khas peranan CASHIER: hanya POS mata; tiada tambah nilai, tiada sunting dompet dan tiada skrin admin lain.","fr":"Cours réservé au rôle CASHIER : caisse de points uniquement, sans recharge ni modification de portefeuille.","es":"Curso para el rol CASHIER: solo caja de puntos, sin recargas ni edición de carteras."}'::jsonb::text, E'https://storage.googleapis.com/moovpark-media/web/academy-banners/accounting-finance.webp');

INSERT INTO academy_courses AS existing (
    slug, title, title_i18n, summary, summary_i18n, description, description_i18n,
    cover_image_url, audience_roles, level, source_lang, partner_id, is_published, is_mandatory,
    estimated_min, lesson_count, sort_order, access_mode, created_at, updated_at
)
SELECT slug, title, title_i18n, summary, summary_i18n, description, description_i18n,
       cover_image_url, E'CASHIER', level, 'vi', NULL, publish, FALSE,
       estimated_min, lesson_count, sort_order, 'ROLE_LOCKED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM _cashier_courses
ON CONFLICT (slug) DO UPDATE SET
    title = EXCLUDED.title, title_i18n = EXCLUDED.title_i18n,
    summary = EXCLUDED.summary, summary_i18n = EXCLUDED.summary_i18n,
    description = EXCLUDED.description, description_i18n = EXCLUDED.description_i18n,
    cover_image_url = EXCLUDED.cover_image_url,
    audience_roles = E'CASHIER', level = EXCLUDED.level, source_lang = 'vi',
    partner_id = NULL, is_published = EXCLUDED.is_published, is_mandatory = FALSE,
    estimated_min = EXCLUDED.estimated_min, lesson_count = EXCLUDED.lesson_count,
    sort_order = EXCLUDED.sort_order, access_mode = 'ROLE_LOCKED', updated_at = CURRENT_TIMESTAMP;

CREATE TEMP TABLE _cashier_modules (
    module_order INTEGER PRIMARY KEY, title TEXT NOT NULL, title_i18n TEXT NOT NULL,
    identity_lesson_slug TEXT
) ON COMMIT DROP;
INSERT INTO _cashier_modules (module_order, title, title_i18n, identity_lesson_slug) VALUES
    (1, E'Quầy điểm: nhận diện, trừ điểm, biên lai', E'{"vi":"Quầy điểm: nhận diện, trừ điểm, biên lai","en":"Points POS: identify, redeem, receipt","zh":"积分收银：识别、扣分、小票","th":"POS แต้ม: ระบุ ใช้แต้ม ใบเสร็จ","id":"POS poin: kenali, potong poin, struk","ms":"POS mata: kenal, potong mata, resit","fr":"Caisse : identifier, débiter, reçu","es":"Caja: identificar, canjear, recibo"}'::jsonb::text, NULL),
    (2, E'Đóng ca, đối soát và bàn giao', E'{"vi":"Đóng ca, đối soát và bàn giao","en":"Shift close, reconciliation, and handover","zh":"交班、对账与交接","th":"ปิดกะ กระทบยอด และส่งมอบ","id":"Tutup shift, rekonsiliasi, dan serah terima","ms":"Tutup syif, rekonsiliasi dan serah tugas","fr":"Clôture, rapprochement et passation","es":"Cierre, conciliación y relevo"}'::jsonb::text, NULL);

-- Some courses intentionally reorder existing chapters. Because academy_modules
-- has no stable slug, use an opt-in lesson identity to move the existing module
-- before stale cleanup. This preserves lesson IDs, video URLs and user progress.
UPDATE academy_modules AS module SET
    sort_order = seed.module_order, updated_at = CURRENT_TIMESTAMP
FROM _cashier_modules seed
CROSS JOIN _cashier_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
WHERE seed.identity_lesson_slug IS NOT NULL
  AND module.course_id = course.id
  AND module.sort_order <> seed.module_order
  AND EXISTS (
      SELECT 1 FROM academy_lessons identity_lesson
      WHERE identity_lesson.module_id = module.id
        AND identity_lesson.slug = seed.identity_lesson_slug
  );

UPDATE academy_modules AS module SET
    title = seed.title, title_i18n = seed.title_i18n, updated_at = CURRENT_TIMESTAMP
FROM _cashier_modules seed
CROSS JOIN _cashier_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
WHERE module.id = (
    SELECT candidate.id FROM academy_modules candidate
    WHERE candidate.course_id = course.id AND candidate.sort_order = seed.module_order
    ORDER BY candidate.id LIMIT 1
);
INSERT INTO academy_modules (course_id, title, title_i18n, sort_order, created_at, updated_at)
SELECT course.id, seed.title, seed.title_i18n, seed.module_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM _cashier_modules seed
CROSS JOIN _cashier_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
WHERE NOT EXISTS (
    SELECT 1 FROM academy_modules module
    WHERE module.course_id = course.id AND module.sort_order = seed.module_order
);

CREATE TEMP TABLE _cashier_lessons (
    module_order INTEGER NOT NULL, sort_order INTEGER NOT NULL,
    slug TEXT NOT NULL, title TEXT NOT NULL, title_i18n TEXT NOT NULL, lesson_type TEXT NOT NULL,
    content_html TEXT, content_html_i18n TEXT,
    practice_path TEXT, practice_label TEXT, practice_label_i18n TEXT, duration_sec INTEGER NOT NULL,
    access_policy TEXT NOT NULL, required_capabilities TEXT
) ON COMMIT DROP;
INSERT INTO _cashier_lessons (module_order, sort_order, slug, title, title_i18n, lesson_type, content_html, content_html_i18n, practice_path, practice_label, practice_label_i18n, duration_sec, access_policy, required_capabilities) VALUES
    (1, 1, E'cashier-pos-daily-flow', E'Một giao dịch chuẩn tại quầy điểm', E'{"vi":"Một giao dịch chuẩn tại quầy điểm","en":"A standard points POS transaction","zh":"积分收银台的标准交易","th":"ธุรกรรมมาตรฐานที่ POS แต้ม","id":"Transaksi standar di POS poin","ms":"Transaksi standard di POS mata","fr":"Une transaction standard à la caisse","es":"Una transacción estándar en caja"}'::jsonb::text, E'VIDEO', E'## Một giao dịch chuẩn tại quầy điểm\n\nThu ngân chỉ thao tác trên quầy ví điểm. Mỗi giao dịch gồm bốn bước: nhận diện khách, kiểm số dư, xác nhận món và in biên lai. Chỉ giao dịch do chính mình tạo trong ca mới được huỷ.\n\n### Quy trình thao tác\n- Quét thẻ hoặc nhập mã; đọc tên và số dư trước khi trừ.\n- Chọn món, kiểm tổng tiền và xác nhận; không tự sửa giá.\n- In hoặc gửi biên lai, rồi kiểm giao dịch xuất hiện trong lịch sử ca.\n\n### Lỗi cần tránh\n- Đừng nạp điểm, sửa số dư hoặc mở ví khách ở màn khác.\n- Đừng huỷ giao dịch của người khác hoặc ngoài ca của mình.', E'{"vi":"## Một giao dịch chuẩn tại quầy điểm\\n\\nThu ngân chỉ thao tác trên quầy ví điểm. Mỗi giao dịch gồm bốn bước: nhận diện khách, kiểm số dư, xác nhận món và in biên lai. Chỉ giao dịch do chính mình tạo trong ca mới được huỷ.\\n\\n### Quy trình thao tác\\n- Quét thẻ hoặc nhập mã; đọc tên và số dư trước khi trừ.\\n- Chọn món, kiểm tổng tiền và xác nhận; không tự sửa giá.\\n- In hoặc gửi biên lai, rồi kiểm giao dịch xuất hiện trong lịch sử ca.\\n\\n### Lỗi cần tránh\\n- Đừng nạp điểm, sửa số dư hoặc mở ví khách ở màn khác.\\n- Đừng huỷ giao dịch của người khác hoặc ngoài ca của mình.","en":"## A standard points POS transaction\\n\\nCashiers work only in the points POS. Every transaction has four steps: identify the customer, check the balance, confirm the items, and print the receipt. Only a transaction created by you during your shift can be cancelled.\\n\\n### Procedure\\n- Scan the card or enter the code; read the name and balance before redeeming.\\n- Select items, check the total, and confirm; never edit a price.\\n- Print or send the receipt, then confirm the transaction appears in shift history.\\n\\n### Avoid\\n- Do not top up points, edit balances, or open customer wallets elsewhere.\\n- Do not cancel another person’s transaction or one outside your shift.","zh":"## 积分收银台的标准交易\\n\\n收银员只在积分收银台操作。每笔交易四步：识别客户、核对余额、确认商品、打印小票。只能取消自己在本班次创建的交易。\\n\\n### 操作步骤\\n- 扫描卡或输入代码，扣分前读姓名和余额。\\n- 选择商品、核对总额并确认；不要自行改价。\\n- 打印或发送小票，并确认交易出现在班次历史。\\n\\n### 常见错误\\n- 不要充值、改余额或在其他页面打开客户钱包。\\n- 不要取消他人或非本班次的交易。","th":"## ธุรกรรมมาตรฐานที่ POS แต้ม\\n\\nแคชเชียร์ทำงานเฉพาะ POS แต้ม ทุกธุรกรรมมีสี่ขั้น: ระบุลูกค้า ตรวจยอด ยืนยันรายการ และพิมพ์ใบเสร็จ ยกเลิกได้เฉพาะธุรกรรมที่ตนสร้างในกะ\\n\\n### ขั้นตอนการใช้งาน\\n- สแกนบัตรหรือกรอกรหัส อ่านชื่อและยอดก่อนใช้แต้ม\\n- เลือกสินค้า ตรวจยอดรวม และยืนยัน ห้ามแก้ราคาเอง\\n- พิมพ์หรือส่งใบเสร็จ แล้วตรวจว่าธุรกรรมปรากฏในประวัติกะ\\n\\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\\n- อย่าเติมแต้ม แก้ยอด หรือเปิดกระเป๋าลูกค้าที่หน้าอื่น\\n- อย่ายกเลิกธุรกรรมของผู้อื่นหรือนอกกะของตน","id":"## Transaksi standar di POS poin\\n\\nKasir hanya bekerja di POS poin. Setiap transaksi punya empat langkah: kenali pelanggan, cek saldo, konfirmasi item, dan cetak struk. Hanya transaksi yang Anda buat dalam shift ini yang dapat dibatalkan.\\n\\n### Alur kerja\\n- Pindai kartu atau masukkan kode; baca nama dan saldo sebelum memotong.\\n- Pilih item, cek total, dan konfirmasi; jangan ubah harga.\\n- Cetak atau kirim struk, lalu pastikan transaksi muncul di riwayat shift.\\n\\n### Kesalahan umum\\n- Jangan isi poin, ubah saldo, atau membuka dompet pelanggan di layar lain.\\n- Jangan batalkan transaksi orang lain atau di luar shift Anda.","ms":"## Transaksi standard di POS mata\\n\\nJuruwang hanya bekerja di POS mata. Setiap transaksi ada empat langkah: kenal pelanggan, semak baki, sahkan item dan cetak resit. Hanya transaksi yang anda cipta dalam syif ini boleh dibatalkan.\\n\\n### Langkah kerja\\n- Imbas kad atau masukkan kod; baca nama dan baki sebelum potong.\\n- Pilih item, semak jumlah dan sahkan; jangan ubah harga.\\n- Cetak atau hantar resit, kemudian pastikan transaksi muncul dalam sejarah syif.\\n\\n### Kesilapan biasa\\n- Jangan tambah mata, ubah baki atau membuka dompet pelanggan di skrin lain.\\n- Jangan batalkan transaksi orang lain atau luar syif anda.","fr":"## Une transaction standard à la caisse\\n\\nLe caissier travaille uniquement à la caisse de points. Quatre étapes : identifier, vérifier le solde, confirmer les articles, imprimer le reçu. Seules vos transactions du service peuvent être annulées.\\n\\n### Procédure\\n- Scannez la carte ou saisissez le code ; lisez nom et solde avant de débiter.\\n- Sélectionnez les articles, vérifiez le total et confirmez ; ne modifiez pas les prix.\\n- Imprimez ou envoyez le reçu, puis vérifiez la transaction dans l’historique.\\n\\n### Erreurs à éviter\\n- N’ajoutez pas de points, ne modifiez pas les soldes et n’ouvrez pas d’autres portefeuilles.\\n- N’annulez pas la transaction d’un autre ou hors de votre service.","es":"## Una transacción estándar en caja\\n\\nEl cajero trabaja solo en la caja de puntos. Cuatro pasos: identificar, verificar saldo, confirmar artículos e imprimir recibo. Solo puede anular sus transacciones del turno.\\n\\n### Procedimiento\\n- Escanee la tarjeta o introduzca el código; lea nombre y saldo antes de canjear.\\n- Seleccione artículos, verifique el total y confirme; no edite precios.\\n- Imprima o envíe el recibo y confirme la transacción en el historial.\\n\\n### Errores a evitar\\n- No recargue puntos, edite saldos ni abra carteras en otras pantallas.\\n- No anule transacciones ajenas o fuera de su turno."}'::jsonb::text, E'/admin/points/pos', E'Mở quầy điểm', E'{"vi":"Mở quầy điểm","en":"Open points POS","zh":"打开积分收银台","th":"เปิด POS แต้ม","id":"Buka POS poin","ms":"Buka POS mata","fr":"Ouvrir la caisse","es":"Abrir caja"}'::jsonb::text, 300, E'INHERIT_COURSE', NULL),
    (2, 1, E'cashier-shift-and-security', E'Đối chiếu tiền mặt, biên lai và bảo mật quầy', E'{"vi":"Đối chiếu tiền mặt, biên lai và bảo mật quầy","en":"Reconcile cash, receipts, and desk security","zh":"核对现金、小票与柜台安全","th":"กระทบยอดเงินสด ใบเสร็จ และความปลอดภัยเคาน์เตอร์","id":"Rekonsiliasi kas, struk, dan keamanan meja","ms":"Rekonsiliasi tunai, resit dan keselamatan kaunter","fr":"Rapprocher caisse, reçus et sécurité","es":"Conciliar efectivo, recibos y seguridad"}'::jsonb::text, E'VIDEO', E'## Đối chiếu tiền mặt, biên lai và bảo mật quầy\n\nCuối ca, thu ngân đối chiếu tổng thu, tiền mặt, biên lai và giao dịch huỷ. Mọi chênh lệch phải ghi chú và báo người phụ trách. Không mang dữ liệu khách ra ngoài hoặc dùng tài khoản của người khác.\n\n### Quy trình thao tác\n- Đếm tiền mặt, khớp với tổng ca và giữ biên lai huỷ riêng để giải trình.\n- Ghi chú giao dịch bất thường và bàn giao ca kế tiếp qua kênh chính thức.\n- Đăng xuất khỏi thiết bị quầy và không lưu mật khẩu trên máy dùng chung.\n\n### Lỗi cần tránh\n- Đừng tự bù tiền hoặc sửa giao dịch để cân ca; báo người phụ trách.\n- Đừng chụp hoặc chia sẻ màn hình có thông tin khách cho người ngoài.', E'{"vi":"## Đối chiếu tiền mặt, biên lai và bảo mật quầy\\n\\nCuối ca, thu ngân đối chiếu tổng thu, tiền mặt, biên lai và giao dịch huỷ. Mọi chênh lệch phải ghi chú và báo người phụ trách. Không mang dữ liệu khách ra ngoài hoặc dùng tài khoản của người khác.\\n\\n### Quy trình thao tác\\n- Đếm tiền mặt, khớp với tổng ca và giữ biên lai huỷ riêng để giải trình.\\n- Ghi chú giao dịch bất thường và bàn giao ca kế tiếp qua kênh chính thức.\\n- Đăng xuất khỏi thiết bị quầy và không lưu mật khẩu trên máy dùng chung.\\n\\n### Lỗi cần tránh\\n- Đừng tự bù tiền hoặc sửa giao dịch để cân ca; báo người phụ trách.\\n- Đừng chụp hoặc chia sẻ màn hình có thông tin khách cho người ngoài.","en":"## Reconcile cash, receipts, and desk security\\n\\nAt shift end, reconcile total sales, cash, receipts, and cancelled transactions. Record every difference and report it to the supervisor. Never take customer data outside or use another person’s account.\\n\\n### Procedure\\n- Count cash, match the shift total, and keep cancelled receipts for explanation.\\n- Note unusual transactions and hand over to the next shift through the official channel.\\n- Sign out of the POS device and never save passwords on a shared machine.\\n\\n### Avoid\\n- Do not add money or edit transactions to balance the shift; report it.\\n- Do not photograph or share screens containing customer information.","zh":"## 核对现金、小票与柜台安全\\n\\n班末核对总销售、现金、小票和取消交易。所有差异都要记录并报告主管。不要把客户数据带出，也不要使用他人账号。\\n\\n### 操作步骤\\n- 清点现金、与班次总额核对，并保留取消小票备查。\\n- 记录异常交易，并通过正式渠道交接下一班。\\n- 退出收银设备，共用机器不要保存密码。\\n\\n### 常见错误\\n- 不要自行补钱或改交易来平账，应上报负责人。\\n- 不要拍照或把含客户信息的屏幕分享给外人。","th":"## กระทบยอดเงินสด ใบเสร็จ และความปลอดภัยเคาน์เตอร์\\n\\nตอนสิ้นกะ กระทบยอดยอดขาย เงินสด ใบเสร็จ และธุรกรรมยกเลิก บันทึกทุกส่วนต่างและรายงานหัวหน้า ห้ามนำข้อมูลลูกค้าออกหรือใช้บัญชีผู้อื่น\\n\\n### ขั้นตอนการใช้งาน\\n- นับเงินสด ให้ตรงยอดกะ และเก็บใบเสร็จยกเลิกเพื่อชี้แจง\\n- บันทึกธุรกรรมผิดปกติและส่งมอบกะถัดไปผ่านช่องทางทางการ\\n- ออกจากอุปกรณ์ POS และอย่าบันทึกรหัสบนเครื่องร่วม\\n\\n### ข้อผิดพลาดที่ควรหลีกเลี่ยง\\n- อย่าเติมเงินหรือแก้ธุรกรรมเพื่อให้ยอดลงตัว ให้รายงานหัวหน้า\\n- อย่าถ่ายภาพหรือแชร์หน้าจอที่มีข้อมูลลูกค้าให้ผู้อื่น","id":"## Rekonsiliasi kas, struk, dan keamanan meja\\n\\nDi akhir shift, rekonsiliasi total penjualan, kas, struk, dan transaksi batal. Catat setiap selisih dan laporkan ke atasan. Jangan membawa data pelanggan keluar atau memakai akun orang lain.\\n\\n### Alur kerja\\n- Hitung kas, cocokkan total shift, dan simpan struk batal untuk penjelasan.\\n- Catat transaksi tidak biasa dan serah terima ke shift berikut lewat saluran resmi.\\n- Keluar dari perangkat POS dan jangan simpan kata sandi di mesin bersama.\\n\\n### Kesalahan umum\\n- Jangan menambah uang atau mengedit transaksi untuk menyeimbangkan shift; laporkan.\\n- Jangan memotret atau membagikan layar berisi data pelanggan.","ms":"## Rekonsiliasi tunai, resit dan keselamatan kaunter\\n\\nPada akhir syif, rekonsiliasi jumlah jualan, tunai, resit dan transaksi batal. Catat setiap beza dan laporkan kepada penyelia. Jangan bawa data pelanggan keluar atau guna akaun orang lain.\\n\\n### Langkah kerja\\n- Kira tunai, padankan jumlah syif dan simpan resit batal untuk penjelasan.\\n- Catat transaksi luar biasa dan serah tugas kepada syif seterusnya melalui saluran rasmi.\\n- Log keluar peranti POS dan jangan simpan kata laluan pada mesin kongsi.\\n\\n### Kesilapan biasa\\n- Jangan tambah wang atau ubah transaksi untuk mengimbangi syif; laporkan.\\n- Jangan mengambil gambar atau berkongsi skrin berisi data pelanggan.","fr":"## Rapprocher caisse, reçus et sécurité\\n\\nEn fin de service, rapprochez ventes, caisse, reçus et annulations. Notez chaque écart et signalez-le. Ne sortez pas les données clients et n’utilisez pas un autre compte.\\n\\n### Procédure\\n- Comptez la caisse, rapprochez le total et conservez les reçus annulés.\\n- Notez les transactions inhabituelles et transmettez par le canal officiel.\\n- Déconnectez-vous du terminal et n’enregistrez pas de mot de passe.\\n\\n### Erreurs à éviter\\n- N’ajoutez pas d’argent et ne modifiez pas les transactions ; signalez l’écart.\\n- Ne photographiez pas et ne partagez pas les écrans clients.","es":"## Conciliar efectivo, recibos y seguridad\\n\\nAl cerrar, concilie ventas, efectivo, recibos y anulaciones. Registre diferencias y avise al supervisor. No saque datos de clientes ni use cuentas ajenas.\\n\\n### Procedimiento\\n- Cuente efectivo, cuadre el total y guarde recibos anulados.\\n- Anote transacciones inusuales y entregue por el canal oficial.\\n- Cierre sesión en el POS y no guarde contraseñas.\\n\\n### Errores a evitar\\n- No agregue dinero ni edite transacciones; informe la diferencia.\\n- No fotografíe ni comparta pantallas con datos de clientes."}'::jsonb::text, E'/admin/transactions?tab=shift', E'Mở ca thu', E'{"vi":"Mở ca thu","en":"Open shift","zh":"打开班次","th":"เปิดกะ","id":"Buka shift","ms":"Buka syif","fr":"Ouvrir le service","es":"Abrir turno"}'::jsonb::text, 270, E'INHERIT_COURSE', NULL);

CREATE TEMP TABLE _cashier_stale_lessons AS
SELECT lesson.id AS lesson_id
FROM academy_lessons lesson
JOIN academy_modules module ON module.id = lesson.module_id
CROSS JOIN _cashier_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug AND course.id = module.course_id
WHERE NOT EXISTS (
    SELECT 1 FROM _cashier_lessons seed
    WHERE seed.slug = lesson.slug
      AND seed.module_order = module.sort_order
);

DELETE FROM academy_lessons lesson
USING _cashier_stale_lessons stale
WHERE lesson.id = stale.lesson_id;

-- A compacted course can have fewer chapters than an earlier seed. Remove only
-- modules that no longer have a matching seeded order for this exact course;
-- their stale lessons were removed above, including dependent progress/quizzes.
DELETE FROM academy_modules module
USING academy_courses course, _cashier_courses course_seed
WHERE course.slug = course_seed.slug
  AND module.course_id = course.id
  AND NOT EXISTS (
      SELECT 1 FROM _cashier_modules seed
      WHERE seed.module_order = module.sort_order
  );

INSERT INTO academy_lessons AS existing (
    module_id, slug, title, title_i18n, lesson_type, content_html, content_html_i18n,
    video_url, attachment_id, practice_path, practice_label, practice_label_i18n,
    duration_sec, is_free_preview, sort_order, access_policy, required_capabilities, created_at, updated_at
)
SELECT module.id, seed.slug, seed.title, seed.title_i18n,
       seed.lesson_type, seed.content_html, seed.content_html_i18n,
       NULL, NULL, seed.practice_path, seed.practice_label, seed.practice_label_i18n,
       seed.duration_sec, FALSE, seed.sort_order, seed.access_policy, seed.required_capabilities,
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM _cashier_lessons seed
CROSS JOIN _cashier_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
JOIN academy_modules module ON module.id = (
    SELECT candidate.id FROM academy_modules candidate
    WHERE candidate.course_id = course.id AND candidate.sort_order = seed.module_order
    ORDER BY candidate.id LIMIT 1
)
ON CONFLICT (module_id, slug) DO UPDATE SET
    title = EXCLUDED.title, title_i18n = EXCLUDED.title_i18n,
    lesson_type = EXCLUDED.lesson_type, content_html = EXCLUDED.content_html,
    content_html_i18n = EXCLUDED.content_html_i18n,
    practice_path = EXCLUDED.practice_path, practice_label = EXCLUDED.practice_label,
    practice_label_i18n = EXCLUDED.practice_label_i18n,
    duration_sec = EXCLUDED.duration_sec, sort_order = EXCLUDED.sort_order,
    access_policy = EXCLUDED.access_policy, required_capabilities = EXCLUDED.required_capabilities,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO academy_quizzes AS existing (lesson_id, course_id, pass_score, max_attempts, created_at, updated_at)
SELECT lesson.id, NULL, 70, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM academy_lessons lesson
JOIN _cashier_lessons seed ON seed.slug = lesson.slug AND seed.lesson_type = 'QUIZ'
JOIN academy_modules module ON module.id = lesson.module_id AND module.sort_order = seed.module_order
CROSS JOIN _cashier_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug AND course.id = module.course_id
ON CONFLICT (lesson_id) DO UPDATE SET
    course_id = NULL, pass_score = 70, max_attempts = 0, updated_at = CURRENT_TIMESTAMP;

CREATE TEMP TABLE _cashier_questions (
    module_order INTEGER NOT NULL, sort_order INTEGER NOT NULL,
    question TEXT NOT NULL, question_i18n TEXT NOT NULL,
    options_json TEXT NOT NULL, options_i18n TEXT NOT NULL,
    explanation TEXT, explanation_i18n TEXT NOT NULL
) ON COMMIT DROP;
-- Course has no chapter quiz; keep the temp table empty for the verification query.

CREATE TEMP TABLE _cashier_target_quizzes AS
SELECT quiz.id AS quiz_id, module.sort_order AS module_order
FROM academy_quizzes quiz
JOIN academy_lessons lesson ON lesson.id = quiz.lesson_id AND lesson.lesson_type = 'QUIZ'
JOIN academy_modules module ON module.id = lesson.module_id
CROSS JOIN _cashier_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug AND course.id = module.course_id;

DELETE FROM academy_quiz_questions question
USING _cashier_target_quizzes target
WHERE question.quiz_id = target.quiz_id
  AND (
      question.question_i18n IS NULL OR question.question_i18n IS NOT JSON OBJECT
      OR question.explanation_i18n IS NULL OR question.explanation_i18n IS NOT JSON OBJECT
      OR question.options_json IS NULL OR question.options_json IS NOT JSON ARRAY
      OR question.options_i18n IS NULL OR question.options_i18n IS NOT JSON OBJECT
  );

DELETE FROM academy_quiz_questions question
USING _cashier_target_quizzes target
WHERE question.quiz_id = target.quiz_id
  AND NOT EXISTS (
      SELECT 1 FROM _cashier_questions seed
      WHERE seed.module_order = target.module_order
        AND seed.sort_order = question.sort_order
  );

DELETE FROM academy_quiz_questions duplicate
USING _cashier_target_quizzes target
WHERE duplicate.quiz_id = target.quiz_id
  AND EXISTS (
      SELECT 1
      FROM academy_quiz_questions keeper
      WHERE keeper.quiz_id = duplicate.quiz_id
        AND keeper.sort_order = duplicate.sort_order
        AND keeper.id < duplicate.id
  );

UPDATE academy_quiz_questions AS question SET
    question = seed.question, question_i18n = seed.question_i18n,
    options_json = seed.options_json, options_i18n = seed.options_i18n,
    explanation = seed.explanation, explanation_i18n = seed.explanation_i18n,
    updated_at = CURRENT_TIMESTAMP
FROM _cashier_questions seed
CROSS JOIN _cashier_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
JOIN academy_modules module ON module.course_id = course.id AND module.sort_order = seed.module_order
JOIN academy_lessons lesson ON lesson.module_id = module.id AND lesson.lesson_type = 'QUIZ'
JOIN academy_quizzes quiz ON quiz.lesson_id = lesson.id
WHERE question.id = (
    SELECT candidate.id FROM academy_quiz_questions candidate
    WHERE candidate.quiz_id = quiz.id AND candidate.sort_order = seed.sort_order
    ORDER BY candidate.id LIMIT 1
);
INSERT INTO academy_quiz_questions (
    quiz_id, question, question_i18n, options_json, options_i18n,
    explanation, explanation_i18n, sort_order, created_at, updated_at
)
SELECT quiz.id, seed.question, seed.question_i18n, seed.options_json, seed.options_i18n,
       seed.explanation, seed.explanation_i18n, seed.sort_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM _cashier_questions seed
CROSS JOIN _cashier_courses course_seed
JOIN academy_courses course ON course.slug = course_seed.slug
JOIN academy_modules module ON module.course_id = course.id AND module.sort_order = seed.module_order
JOIN academy_lessons lesson ON lesson.module_id = module.id AND lesson.lesson_type = 'QUIZ'
JOIN academy_quizzes quiz ON quiz.lesson_id = lesson.id
WHERE NOT EXISTS (
    SELECT 1 FROM academy_quiz_questions question
    WHERE question.quiz_id = quiz.id AND question.sort_order = seed.sort_order
);

CREATE TEMP TABLE _cashier_verify (
    courses INT CHECK(courses=1),
    modules INT CHECK(modules=2),
    lessons INT CHECK(lessons=2),
    quizzes INT CHECK(quizzes=0),
    questions INT CHECK(questions=0),
    invalid_json INT CHECK(invalid_json=0),
    invalid_i18n INT CHECK(invalid_i18n=0),
    invalid_option_keys INT CHECK(invalid_option_keys=0),
    invalid_access INT CHECK(invalid_access=0)
) ON COMMIT DROP;
INSERT INTO _cashier_verify
SELECT
    (SELECT COUNT(*) FROM academy_courses c JOIN _cashier_courses s ON s.slug=c.slug),
    (SELECT COUNT(*) FROM academy_modules m JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug),
    (SELECT COUNT(*) FROM academy_lessons l JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug),
    (SELECT COUNT(*) FROM academy_quizzes q JOIN academy_lessons l ON l.id=q.lesson_id JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug WHERE q.course_id IS NULL),
    (SELECT COUNT(*) FROM academy_quiz_questions x JOIN academy_quizzes q ON q.id=x.quiz_id JOIN academy_lessons l ON l.id=q.lesson_id JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug),
    (SELECT COUNT(*) FROM (
        SELECT 'c'||c.id ref FROM academy_courses c JOIN _cashier_courses s ON s.slug=c.slug
        WHERE c.title_i18n IS NULL OR c.title_i18n IS NOT JSON OBJECT
           OR c.summary_i18n IS NULL OR c.summary_i18n IS NOT JSON OBJECT
           OR c.description_i18n IS NULL OR c.description_i18n IS NOT JSON OBJECT
        UNION ALL
        SELECT 'm'||m.id FROM academy_modules m JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug
        WHERE m.title_i18n IS NULL OR m.title_i18n IS NOT JSON OBJECT
        UNION ALL
        SELECT 'l'||l.id FROM academy_lessons l JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug
        WHERE l.title_i18n IS NULL OR l.title_i18n IS NOT JSON OBJECT
           OR (l.lesson_type <> 'QUIZ' AND (l.content_html_i18n IS NULL OR l.content_html_i18n IS NOT JSON OBJECT))
           OR (l.practice_label IS NOT NULL AND (l.practice_label_i18n IS NULL OR l.practice_label_i18n IS NOT JSON OBJECT))
        UNION ALL
        SELECT 'q'||q.id FROM academy_quiz_questions q JOIN academy_quizzes z ON z.id=q.quiz_id JOIN academy_lessons l ON l.id=z.lesson_id JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug
        WHERE q.question_i18n IS NULL OR q.question_i18n IS NOT JSON OBJECT
           OR q.explanation_i18n IS NULL OR q.explanation_i18n IS NOT JSON OBJECT
           OR q.options_json IS NULL OR q.options_json IS NOT JSON ARRAY
           OR q.options_i18n IS NULL OR q.options_i18n IS NOT JSON OBJECT
    ) invalid_json),
    (SELECT COUNT(*) FROM (
        SELECT 'c'||c.id ref FROM academy_courses c JOIN _cashier_courses s ON s.slug=c.slug
        WHERE NOT(c.title_i18n LIKE '%"vi"%' AND c.title_i18n LIKE '%"en"%' AND c.title_i18n LIKE '%"zh"%' AND c.title_i18n LIKE '%"th"%' AND c.title_i18n LIKE '%"id"%' AND c.title_i18n LIKE '%"ms"%' AND c.title_i18n LIKE '%"fr"%' AND c.title_i18n LIKE '%"es"%')
           OR NOT(c.summary_i18n LIKE '%"vi"%' AND c.summary_i18n LIKE '%"en"%' AND c.summary_i18n LIKE '%"zh"%' AND c.summary_i18n LIKE '%"th"%' AND c.summary_i18n LIKE '%"id"%' AND c.summary_i18n LIKE '%"ms"%' AND c.summary_i18n LIKE '%"fr"%' AND c.summary_i18n LIKE '%"es"%')
           OR NOT(c.description_i18n LIKE '%"vi"%' AND c.description_i18n LIKE '%"en"%' AND c.description_i18n LIKE '%"zh"%' AND c.description_i18n LIKE '%"th"%' AND c.description_i18n LIKE '%"id"%' AND c.description_i18n LIKE '%"ms"%' AND c.description_i18n LIKE '%"fr"%' AND c.description_i18n LIKE '%"es"%')
        UNION ALL
        SELECT 'm'||m.id FROM academy_modules m JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug
        WHERE NOT(m.title_i18n LIKE '%"vi"%' AND m.title_i18n LIKE '%"en"%' AND m.title_i18n LIKE '%"zh"%' AND m.title_i18n LIKE '%"th"%' AND m.title_i18n LIKE '%"id"%' AND m.title_i18n LIKE '%"ms"%' AND m.title_i18n LIKE '%"fr"%' AND m.title_i18n LIKE '%"es"%')
        UNION ALL
        SELECT 'l'||l.id FROM academy_lessons l JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug
        WHERE NOT(l.title_i18n LIKE '%"vi"%' AND l.title_i18n LIKE '%"en"%' AND l.title_i18n LIKE '%"zh"%' AND l.title_i18n LIKE '%"th"%' AND l.title_i18n LIKE '%"id"%' AND l.title_i18n LIKE '%"ms"%' AND l.title_i18n LIKE '%"fr"%' AND l.title_i18n LIKE '%"es"%')
           OR (l.lesson_type <> 'QUIZ' AND NOT(l.content_html_i18n LIKE '%"vi"%' AND l.content_html_i18n LIKE '%"en"%' AND l.content_html_i18n LIKE '%"zh"%' AND l.content_html_i18n LIKE '%"th"%' AND l.content_html_i18n LIKE '%"id"%' AND l.content_html_i18n LIKE '%"ms"%' AND l.content_html_i18n LIKE '%"fr"%' AND l.content_html_i18n LIKE '%"es"%'))
           OR (l.practice_label IS NOT NULL AND NOT(l.practice_label_i18n LIKE '%"vi"%' AND l.practice_label_i18n LIKE '%"en"%' AND l.practice_label_i18n LIKE '%"zh"%' AND l.practice_label_i18n LIKE '%"th"%' AND l.practice_label_i18n LIKE '%"id"%' AND l.practice_label_i18n LIKE '%"ms"%' AND l.practice_label_i18n LIKE '%"fr"%' AND l.practice_label_i18n LIKE '%"es"%'))
        UNION ALL
        SELECT 'q'||q.id FROM academy_quiz_questions q JOIN academy_quizzes z ON z.id=q.quiz_id JOIN academy_lessons l ON l.id=z.lesson_id JOIN academy_modules m ON m.id=l.module_id JOIN academy_courses c ON c.id=m.course_id JOIN _cashier_courses s ON s.slug=c.slug
        WHERE NOT(q.question_i18n LIKE '%"vi"%' AND q.question_i18n LIKE '%"en"%' AND q.question_i18n LIKE '%"zh"%' AND q.question_i18n LIKE '%"th"%' AND q.question_i18n LIKE '%"id"%' AND q.question_i18n LIKE '%"ms"%' AND q.question_i18n LIKE '%"fr"%' AND q.question_i18n LIKE '%"es"%')
           OR NOT(q.explanation_i18n LIKE '%"vi"%' AND q.explanation_i18n LIKE '%"en"%' AND q.explanation_i18n LIKE '%"zh"%' AND q.explanation_i18n LIKE '%"th"%' AND q.explanation_i18n LIKE '%"id"%' AND q.explanation_i18n LIKE '%"ms"%' AND q.explanation_i18n LIKE '%"fr"%' AND q.explanation_i18n LIKE '%"es"%')
           OR NOT(q.options_i18n LIKE '%"vi"%' AND q.options_i18n LIKE '%"en"%' AND q.options_i18n LIKE '%"zh"%' AND q.options_i18n LIKE '%"th"%' AND q.options_i18n LIKE '%"id"%' AND q.options_i18n LIKE '%"ms"%' AND q.options_i18n LIKE '%"fr"%' AND q.options_i18n LIKE '%"es"%')
    ) invalid),
    (SELECT COUNT(*) FROM academy_quiz_questions q
        JOIN academy_quizzes z ON z.id=q.quiz_id
        JOIN academy_lessons l ON l.id=z.lesson_id
        JOIN academy_modules m ON m.id=l.module_id
        JOIN academy_courses c ON c.id=m.course_id
        JOIN _cashier_courses s ON s.slug=c.slug
        WHERE q.options_json IS NOT JSON ARRAY
           OR q.options_i18n IS NOT JSON OBJECT
           OR EXISTS (
                SELECT 1
                FROM jsonb_array_elements(
                    CASE WHEN q.options_json IS JSON ARRAY THEN q.options_json::jsonb ELSE '[]'::jsonb END
                ) opt
                WHERE POSITION(('"option.' || (opt->>'key') || '"') IN q.options_i18n) = 0
            )
    ),
    (SELECT COUNT(*) FROM academy_lessons l
        JOIN academy_modules m ON m.id=l.module_id
        JOIN academy_courses c ON c.id=m.course_id
        JOIN _cashier_courses s ON s.slug=c.slug
        WHERE l.access_policy NOT IN (
            'INHERIT_COURSE', 'ROOT_COMMON', 'CENTER_ROOT', 'CENTER_SELF_SERVICE', 'CENTER_HYPER',
            'COMPLEX_ROOT', 'HYPER_ROOT', 'WEBSITE_ROOT'
        ) OR EXISTS (
            SELECT 1 FROM unnest(string_to_array(COALESCE(l.required_capabilities, ''), ',')) capability
            WHERE trim(capability) <> '' AND trim(capability) NOT IN (
                'MANAGE_STUDENTS', 'MANAGE_STAFF', 'MANAGE_RECRUITMENT', 'MANAGE_BANK_ACCOUNTS',
                'PREPARE_BRANCH_PAYROLL', 'MANAGE_NOTIFICATIONS', 'MANAGE_REPORTS',
                'MANAGE_CERTIFICATES', 'MANAGE_MOOVPASS'
            )
        )
    );
SELECT 'Academy CASHIER seed OK' AS status, courses, modules, lessons, quizzes, questions,
       invalid_json, invalid_i18n, invalid_option_keys, invalid_access
FROM _cashier_verify;

COMMIT;
