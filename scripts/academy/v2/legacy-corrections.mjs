import { L } from "./new-text.mjs";

/**
 * Sửa các claim cũ đã sai sau khi MoovPass tách khỏi Website add-on.
 *
 * Ba bài dưới đây được viết lại toàn bộ nội dung thay vì thay một câu: bản cũ
 * còn nhiều đoạn dịch máy dài, dễ giữ lại đúng câu sai ở ngôn ngữ khác.
 */
export const LEGACY_CORRECTIONS = {    "moovpass-and-gate-scans": {
        content: L(
            `## Lượt MoovPass đến từ đâu

### MoovPass là gì
MoovPass là thẻ hoặc số lượt sử dụng dịch vụ của học viên: lượt vào cổng, lượt buổi học hoặc gói dịch vụ mà trung tâm áp dụng. Lượt không nhập tay. Khi chi nhánh xác nhận một đăng ký, hệ thống lấy số buổi khai trong lớp để cấp lượt cho học viên.

### MoovPass mở theo gói nào
MoovPass là tính năng theo gói cước, không đi kèm Website add-on. Menu có thể hiện cho CENTER, CENTER Hyper và COMPLEX; nếu gói chưa bật MoovPass, trang hiện banner và backend chặn tạo mã. Website add-on chỉ mở website công khai, không mở MoovPass. Vé cổng hoặc vé ngày chỉ có ở cây COMPLEX.

### Quy trình thao tác
- Mở MoovPass và tìm theo mã, học viên hoặc phụ huynh.
- Kiểm loại lượt, trạng thái, tổng lượt và lượt còn lại.
- Nạp thêm lượt hoặc in lại QR cho đúng mã.
- Đối chiếu Lịch sử quét khi phụ huynh báo không vào được.

### Lỗi cần tránh
- Không cộng lượt bằng tay ngoài hệ thống.
- Không nói mua Website add-on là có MoovPass.
- Lượt còn lại phải khớp mã MoovPass và lịch sử quét.

### Ba sự cố quét cổng hay gặp
Lỗi quét thường thuộc ba nhóm: học viên chưa đủ điều kiện vào lớp, mã hết lượt hoặc hết hạn, hoặc đi sai lớp/sai thời điểm. Dùng Lịch sử quét để xác định nhóm lỗi rồi chuyển đúng bộ phận: lễ tân kiểm đăng ký, kế toán kiểm tiền, học vụ kiểm lớp/lịch.`,
            `## Where MoovPass credits come from

### What MoovPass is
MoovPass is the student's service card or credit count: gate entries, class sessions, or a service package used by the centre. Credits are not entered by hand. When a branch confirms a registration, the system takes the session count declared on the class and grants the matching credits.

### Which plan enables MoovPass
MoovPass is a plan feature, not part of the Website add-on. The menu can appear for CENTER, Hyper CENTER, and COMPLEX; if the plan does not enable MoovPass, the page shows a banner and the backend blocks new cards. The Website add-on only opens the public website, not MoovPass. Gate tickets or day passes exist only in the COMPLEX tree.

### Procedure
- Open MoovPass and search by code, student, or parent.
- Check credit type, status, total, and remaining credits.
- Top up credits or reprint the QR for the right card.
- Check Scan History when a parent says entry failed.

### Avoid
- Do not add credits by hand outside the system.
- Do not say buying the Website add-on enables MoovPass.
- Remaining credits must match the MoovPass card and scan history.

### Three common gate incidents
Scan failures usually fall into three groups: the student is not eligible for the class, the card has no credits or has expired, or the student is at the wrong class/time. Use Scan History to identify the group, then route it correctly: reception checks registration, accounting checks payment, academic checks class/schedule.`,
            `## MoovPass 次数从何而来

### 什么是 MoovPass
MoovPass 是学员的服务卡或可用次数：闸机入场、上课次数或中心采用的服务套餐。次数不能手工录入。分支机构确认报名时，系统按班级声明的课次数发放对应次数。

### MoovPass 由哪个套餐开通
MoovPass 是套餐功能，不随 Website 附加项赠送。CENTER、Hyper CENTER 和 COMPLEX 都可能看到菜单；如果套餐未开通 MoovPass，页面会显示提示，后端会阻止新建卡。Website 附加项只开通公开网站，不开通 MoovPass。闸机票或日票只属于 COMPLEX 树。

### 操作步骤
- 打开 MoovPass，按卡号、学员或家长搜索。
- 检查次数类型、状态、总数和剩余次数。
- 为正确的卡充值次数或重新打印二维码。
- 家长说无法入场时，核对扫码历史。

### 常见错误
- 不要在系统外手工加次数。
- 不要说购买 Website 附加项就有 MoovPass。
- 剩余次数必须与 MoovPass 卡和扫码历史一致。

### 三种常见闸机问题
扫码失败通常分三类：学员不符合进班条件、卡没有次数或已过期、走错班级或时间。用扫码历史判断类别，再转给正确部门：前台查报名，会计查付款，教务查班级/课表。`,
            `## โควตา MoovPass มาจากไหน

### MoovPass คืออะไร
MoovPass คือบัตรบริการหรือจำนวนครั้งที่ผู้เรียนใช้: เข้าประตู คาบเรียน หรือแพ็กเกจบริการที่ศูนย์ใช้ จำนวนครั้งไม่ได้กรอกด้วยมือ เมื่อสาขายืนยันการลงทะเบียน ระบบจะใช้จำนวนคาบที่ประกาศในคลาสเพื่อออกจำนวนครั้งให้ผู้เรียน

### MoovPass เปิดตามแพ็กเกจใด
MoovPass เป็นฟีเจอร์ของแพ็กเกจ ไม่ได้มาพร้อมส่วนเสริม Website เมนูอาจแสดงสำหรับ CENTER, Hyper CENTER และ COMPLEX หากแพ็กเกจยังไม่เปิด MoovPass หน้าจะแสดงแบนเนอร์และ backend จะบล็อกการสร้างบัตร ส่วนเสริม Website เปิดเฉพาะเว็บไซต์สาธารณะ ไม่ได้เปิด MoovPass ตั๋วประตูหรือตั๋วรายวันมีเฉพาะในโครงสร้าง COMPLEX

### ขั้นตอนการใช้งาน
- เปิด MoovPass แล้วค้นหาด้วยรหัส ผู้เรียน หรือผู้ปกครอง
- ตรวจประเภทจำนวนครั้ง สถานะ ยอดรวม และยอดคงเหลือ
- เติมจำนวนครั้งหรือพิมพ์ QR ใหม่ให้ถูกบัตร
- ตรวจประวัติการสแกนเมื่อผู้ปกครองแจ้งว่าเข้าไม่ได้

### ข้อผิดพลาดที่ควรหลีกเลี่ยง
- อย่าเพิ่มจำนวนครั้งด้วยมือภายนอกระบบ
- อย่าบอกว่าซื้อส่วนเสริม Website แล้วได้ MoovPass
- จำนวนคงเหลือต้องตรงกับบัตร MoovPass และประวัติการสแกน

### ปัญหาประตูที่พบบ่อยสามแบบ
การสแกนล้มเหลวมักมีสามกลุ่ม: ผู้เรียนไม่เข้าเงื่อนไขเข้าคลาส บัตรหมดจำนวนหรือหมดอายุ หรือเข้าผิดคลาส/เวลา ใช้ประวัติการสแกนแยกกลุ่มแล้วส่งต่อให้ถูกฝ่าย: เคาน์เตอร์ตรวจการลงทะเบียน บัญชีตรวจการชำระเงิน วิชาการตรวจคลาส/ตาราง`,
            `## Dari mana kredit MoovPass berasal

### Apa itu MoovPass
MoovPass adalah kartu layanan atau jumlah kredit siswa: masuk gerbang, sesi kelas, atau paket layanan yang dipakai pusat. Kredit tidak diisi manual. Saat cabang mengonfirmasi pendaftaran, sistem mengambil jumlah sesi pada kelas untuk memberi kredit yang sesuai.

### Paket mana yang membuka MoovPass
MoovPass adalah fitur paket, bukan bagian dari add-on Website. Menu dapat muncul untuk CENTER, Hyper CENTER, dan COMPLEX; jika paket belum mengaktifkan MoovPass, halaman menampilkan banner dan backend memblokir pembuatan kartu. Add-on Website hanya membuka website publik, bukan MoovPass. Tiket gerbang atau tiket harian hanya ada di pohon COMPLEX.

### Alur kerja
- Buka MoovPass dan cari berdasarkan kode, siswa, atau orang tua.
- Periksa jenis kredit, status, total, dan sisa kredit.
- Isi ulang kredit atau cetak ulang QR untuk kartu yang benar.
- Periksa Riwayat Pindai saat orang tua melaporkan gagal masuk.

### Kesalahan umum
- Jangan menambah kredit manual di luar sistem.
- Jangan bilang membeli add-on Website akan mendapatkan MoovPass.
- Sisa kredit harus cocok dengan kartu MoovPass dan riwayat pindai.

### Tiga masalah gerbang umum
Kegagalan pindai biasanya masuk tiga kelompok: siswa tidak memenuhi syarat kelas, kartu habis atau kedaluwarsa, atau salah kelas/waktu. Gunakan Riwayat Pindai untuk menentukan kelompok, lalu teruskan ke bagian tepat: resepsionis cek pendaftaran, akuntansi cek pembayaran, akademik cek kelas/jadwal.`,
            `## Dari mana kredit MoovPass datang

### Apa itu MoovPass
MoovPass ialah kad perkhidmatan atau bilangan kredit pelajar: masuk pintu, sesi kelas atau pakej perkhidmatan yang digunakan pusat. Kredit tidak dimasukkan secara manual. Apabila cawangan mengesahkan pendaftaran, sistem mengambil bilangan sesi pada kelas untuk memberi kredit yang sepadan.

### Pakej mana membuka MoovPass
MoovPass ialah ciri pakej, bukan sebahagian daripada add-on Website. Menu boleh muncul untuk CENTER, Hyper CENTER dan COMPLEX; jika pakej belum membuka MoovPass, halaman memaparkan sepanduk dan backend menyekat penciptaan kad. Add-on Website hanya membuka laman web awam, bukan MoovPass. Tiket pintu atau tiket harian hanya ada dalam pokok COMPLEX.

### Langkah kerja
- Buka MoovPass dan cari mengikut kod, pelajar atau ibu bapa.
- Semak jenis kredit, status, jumlah dan baki kredit.
- Tambah nilai atau cetak semula QR untuk kad yang betul.
- Semak Sejarah Imbasan apabila ibu bapa melaporkan gagal masuk.

### Kesilapan biasa
- Jangan tambah kredit secara manual di luar sistem.
- Jangan kata membeli add-on Website akan mendapat MoovPass.
- Baki kredit mesti sepadan dengan kad MoovPass dan sejarah imbasan.

### Tiga masalah pintu biasa
Kegagalan imbas biasanya tiga kumpulan: pelajar tidak layak masuk kelas, kad habis atau luput, atau salah kelas/masa. Gunakan Sejarah Imbasan untuk mengenal pasti kumpulan, kemudian salurkan kepada bahagian betul: kaunter semak pendaftaran, akauntan semak bayaran, akademik semak kelas/jadual.`,
            `## D’où viennent les crédits MoovPass

### Qu’est-ce que MoovPass
MoovPass est la carte de service ou le nombre de crédits de l’élève : entrées au portique, séances de classe ou forfait de service utilisé par le centre. Les crédits ne se saisissent pas à la main. Quand une unité confirme une inscription, le système reprend le nombre de séances déclaré sur la classe et accorde les crédits correspondants.

### Quel forfait ouvre MoovPass
MoovPass est une fonction du forfait, pas un avantage du module Website. Le menu peut apparaître pour CENTER, Hyper CENTER et COMPLEX ; si le forfait n’ouvre pas MoovPass, la page affiche un bandeau et le serveur bloque la création de cartes. Le module Website n’ouvre que le site public, pas MoovPass. Les billets de portique ou de journée n’existent que dans l’arbre COMPLEX.

### Procédure
- Ouvrez MoovPass et recherchez par code, élève ou parent.
- Vérifiez le type de crédit, le statut, le total et le solde.
- Rechargez ou réimprimez le QR de la bonne carte.
- Consultez l’historique des scans si un parent signale un refus d’entrée.

### Erreurs à éviter
- N’ajoutez pas de crédits à la main hors du système.
- Ne dites pas que le module Website donne MoovPass.
- Le solde doit correspondre à la carte MoovPass et à l’historique des scans.

### Trois incidents de portique fréquents
Les échecs de scan tombent souvent en trois groupes : élève non éligible à la classe, carte sans crédit ou expirée, ou mauvaise classe/horaire. Utilisez l’historique pour identifier le groupe, puis orientez : accueil pour l’inscription, comptabilité pour le paiement, académique pour la classe.`,
            `## De dónde vienen los créditos MoovPass

### Qué es MoovPass
MoovPass es la tarjeta de servicio o el número de créditos del alumno: entradas al acceso, sesiones de clase o un paquete de servicio del centro. Los créditos no se introducen a mano. Cuando una sucursal confirma una inscripción, el sistema toma las sesiones declaradas en la clase y concede los créditos correspondientes.

### Qué plan abre MoovPass
MoovPass es una función del plan, no parte del complemento Website. El menú puede aparecer para CENTER, Hyper CENTER y COMPLEX; si el plan no abre MoovPass, la página muestra un aviso y el backend bloquea la creación de tarjetas. El complemento Website solo abre la web pública, no MoovPass. Las entradas de acceso o pases diarios solo existen en el árbol COMPLEX.

### Procedimiento
- Abra MoovPass y busque por código, alumno o padre.
- Revise tipo de crédito, estado, total y saldo.
- Recargue créditos o reimprima el QR de la tarjeta correcta.
- Consulte el Historial de escaneos si el padre dice que no pudo entrar.

### Errores a evitar
- No añada créditos a mano fuera del sistema.
- No diga que comprar el complemento Website da MoovPass.
- El saldo debe coincidir con la tarjeta MoovPass y el historial de escaneos.

### Tres incidencias habituales de acceso
Los fallos de escaneo suelen ser tres: alumno no elegible para la clase, tarjeta sin créditos o caducada, o clase/horario equivocados. Use el historial para identificar el grupo y derive: recepción para inscripción, contabilidad para pago, académico para clase.`,
        ),
    },

    "payroll-and-plan": {
        content: L(
            `## Chi nhánh chuẩn bị dữ liệu lương, trung tâm duyệt và chi

### Bảng lương
Bảng lương quản lý lương cơ bản, kỳ lương tháng, khoản cộng/trừ, đề xuất từ chi nhánh, trạng thái duyệt/chi và phiếu lương PDF. Kỳ lương phải được tạo trước thì đề xuất chi nhánh mới duyệt được. Người duyệt và đánh dấu đã chi là chủ đơn vị gốc, không uỷ quyền xuống chi nhánh.

### Gói cước, hạn mức và add-on
Màn Gói cước cho biết gói hiện tại, hạn mức và tính năng đã mở. Hyper License do MoovPark cấp theo hợp đồng, không tự mua trong phần mềm. CENTER Professional có thể mua Website add-on để mở website công khai; Website add-on không mở MoovPass. MoovPass là tính năng riêng của gói, kiểm ở trang MoovPass hoặc PlanLimit. Moov AI có entitlement và credit riêng.

### Quy trình thao tác
- Mở Bảng lương, kiểm kỳ lương và trạng thái nháp/khoá/đã duyệt/đã chi.
- Kiểm lương cơ bản, phụ cấp, hoa hồng, thưởng, khoản trừ và thực nhận.
- Kiểm đề xuất chi nhánh trước khi duyệt; xuất PDF khi cần.
- Mở Gói cước để kiểm hạn mức; chạm trần học viên thì mua thêm khối 500.
- Cần Website thì mua Website add-on nếu tài khoản đủ điều kiện; MoovPass kiểm riêng theo gói.

### Lỗi cần tránh
- Không duyệt kỳ lương khi điểm danh, phụ cấp hoặc đề xuất còn nghi ngờ.
- Không nói Website add-on mở MoovPass.
- Không bảo khách tự tìm nút mua Hyper License trong phần mềm.`,
            `## Branch payroll preparation, root approval, and payout

### Payroll
Payroll manages base salary, monthly periods, additions/deductions, branch proposals, approval/payment status, and PDF payslips. A pay period must exist before a branch proposal can be approved. The root owner approves and marks payment; this is not delegated to the branch.

### Plans, limits, and add-ons
The Plan screen shows the current plan, limits, and enabled features. Hyper License is provisioned by MoovPark under contract and cannot be bought in the app. Standard CENTER can buy the Website add-on for the public website; the Website add-on does not enable MoovPass. MoovPass is a separate plan feature, checked on the MoovPass page or PlanLimit. Moov AI has its own entitlement and credits.

### Procedure
- Open Payroll and check the period and draft/locked/approved/paid status.
- Check base salary, allowances, commission, bonus, deductions, and net pay.
- Review branch proposals before approval; export PDF when needed.
- Open Plan to check limits; buy another 500-student block when capped.
- Buy the Website add-on only for the website; check MoovPass separately by plan.

### Avoid
- Do not approve payroll while attendance, allowances, or proposals are uncertain.
- Do not say the Website add-on enables MoovPass.
- Do not tell customers to find a Hyper License purchase button in the app.`,
            `## 分支机构准备工资、总部审批与支付

### 工资
工资管理基本工资、月度工资周期、加减项、分支机构提案、审批/支付状态和 PDF 工资单。必须先创建工资周期，才能审批分支机构提案。审批和标记已支付由根级业主完成，不授权给分支机构。

### 套餐、限额与附加项
套餐页面显示当前套餐、限额和已开通功能。Hyper License 由 MoovPark 按合同开通，不能在软件内购买。普通 CENTER 可购买 Website 附加项以开通公开网站；Website 附加项不会开通 MoovPass。MoovPass 是独立的套餐功能，在 MoovPass 页面或 PlanLimit 检查。Moov AI 有独立权益和额度。

### 操作步骤
- 打开工资，检查周期和草稿/锁定/已审批/已支付状态。
- 检查基本工资、津贴、佣金、奖金、扣款和实发。
- 审批前检查分支机构提案；需要时导出 PDF。
- 打开套餐检查限额；学员达到上限时购买 500 人区块。
- Website 附加项只用于网站；MoovPass 按套餐单独检查。

### 常见错误
- 考勤、津贴或提案未确认时不要审批工资。
- 不要说 Website 附加项会开通 MoovPass。
- 不要让客户在软件里自己找购买 Hyper License 的按钮。`,
            `## สาขาเตรียมเงินเดือน ส่วนกลางอนุมัติ และจ่าย

### เงินเดือน
เงินเดือนจัดการเงินเดือนพื้นฐาน รอบเดือน รายการบวก/หัก ข้อเสนอจากสาขา สถานะอนุมัติ/จ่าย และสลิป PDF ต้องสร้างรอบเงินเดือนก่อนจึงอนุมัติข้อเสนอสาขาได้ เจ้าของ root เป็นผู้อนุมัติและทำเครื่องหมายจ่าย ไม่มอบหมายให้สาขา

### แพ็กเกจ วงเงิน และส่วนเสริม
หน้าแพ็กเกจแสดงแพ็กเกจปัจจุบัน วงเงิน และฟีเจอร์ที่เปิด Hyper License ออกโดย MoovPark ตามสัญญา ไม่สามารถซื้อในแอปได้ CENTER ปกติซื้อส่วนเสริม Website เพื่อเปิดเว็บไซต์สาธารณะได้ ส่วนเสริม Website ไม่ได้เปิด MoovPass MoovPass เป็นฟีเจอร์แพ็กเกจแยก ตรวจที่หน้า MoovPass หรือ PlanLimit Moov AI มีสิทธิ์และเครดิตแยก

### ขั้นตอนการใช้งาน
- เปิดเงินเดือน ตรวจรอบและสถานะร่าง/ล็อก/อนุมัติ/จ่ายแล้ว
- ตรวจเงินเดือนพื้นฐาน เบี้ยเลี้ยง คอมมิชชัน โบนัส รายการหัก และยอดสุทธิ
- ตรวจข้อเสนอสาขาก่อนอนุมัติ ส่งออก PDF เมื่อจำเป็น
- เปิดแพ็กเกจเพื่อตรวจวงเงิน ซื้อบล็อก 500 คนเมื่อเต็ม
- ซื้อส่วนเสริม Website สำหรับเว็บไซต์เท่านั้น ตรวจ MoovPass แยกตามแพ็กเกจ

### ข้อผิดพลาดที่ควรหลีกเลี่ยง
- อย่าอนุมัติเงินเดือนเมื่อการเข้าเรียน เบี้ยเลี้ยง หรือข้อเสนอยังไม่ชัด
- อย่าบอกว่าส่วนเสริม Website เปิด MoovPass
- อย่าให้ลูกค้าหาปุ่มซื้อ Hyper License ในแอปเอง`,
            `## Cabang menyiapkan gaji, root menyetujui, dan membayar

### Gaji
Gaji mengelola gaji pokok, periode bulanan, tambahan/potongan, usulan cabang, status persetujuan/pembayaran, dan slip PDF. Periode gaji harus dibuat sebelum usulan cabang dapat disetujui. Pemilik root menyetujui dan menandai pembayaran; tidak didelegasikan ke cabang.

### Paket, batas, dan add-on
Layar Paket menampilkan paket, batas, dan fitur aktif. Hyper License disediakan MoovPark lewat kontrak dan tidak dapat dibeli di aplikasi. CENTER standar dapat membeli add-on Website untuk situs publik; add-on Website tidak mengaktifkan MoovPass. MoovPass adalah fitur paket terpisah, dicek di halaman MoovPass atau PlanLimit. Moov AI punya entitlement dan kredit sendiri.

### Alur kerja
- Buka Gaji dan periksa periode serta status draf/terkunci/disetujui/dibayar.
- Periksa gaji pokok, tunjangan, komisi, bonus, potongan, dan gaji bersih.
- Tinjau usulan cabang sebelum menyetujui; ekspor PDF bila perlu.
- Buka Paket untuk memeriksa batas; beli blok 500 siswa saat penuh.
- Beli add-on Website hanya untuk situs; cek MoovPass terpisah menurut paket.

### Kesalahan umum
- Jangan menyetujui gaji saat absensi, tunjangan, atau usulan masih ragu.
- Jangan bilang add-on Website mengaktifkan MoovPass.
- Jangan suruh pelanggan mencari tombol beli Hyper License di aplikasi.`,
            `## Cawangan sedia gaji, root lulus dan bayar

### Gaji
Gaji mengurus gaji asas, tempoh bulanan, tambahan/potongan, cadangan cawangan, status kelulusan/bayaran dan slip PDF. Tempoh gaji mesti diwujudkan sebelum cadangan cawangan boleh diluluskan. Pemilik root meluluskan dan menanda bayaran; tidak diwakilkan kepada cawangan.

### Pakej, had dan add-on
Skrin Pakej memaparkan pakej, had dan ciri aktif. Hyper License disediakan MoovPark melalui kontrak dan tidak boleh dibeli dalam aplikasi. CENTER biasa boleh membeli add-on Website untuk laman awam; add-on Website tidak membuka MoovPass. MoovPass ialah ciri pakej berasingan, disemak di halaman MoovPass atau PlanLimit. Moov AI mempunyai entitlement dan kredit sendiri.

### Langkah kerja
- Buka Gaji dan semak tempoh serta status draf/berkunci/diluluskan/dibayar.
- Semak gaji asas, elaun, komisen, bonus, potongan dan gaji bersih.
- Semak cadangan cawangan sebelum meluluskan; eksport PDF jika perlu.
- Buka Pakej untuk menyemak had; beli blok 500 pelajar apabila penuh.
- Beli add-on Website hanya untuk laman web; semak MoovPass berasingan mengikut pakej.

### Kesilapan biasa
- Jangan luluskan gaji semasa kehadiran, elaun atau cadangan masih ragu.
- Jangan kata add-on Website membuka MoovPass.
- Jangan suruh pelanggan mencari butang beli Hyper License dalam aplikasi.`,
            `## Préparation de la paie par l’unité, validation et paiement par la racine

### Paie
La paie gère le salaire de base, les périodes mensuelles, les ajouts/déductions, les propositions des unités, le statut de validation/paiement et les fiches PDF. La période doit exister avant de valider une proposition. Le propriétaire racine valide et marque le paiement ; ce n’est pas délégué à l’unité.

### Forfaits, limites et modules
L’écran Forfait affiche le forfait, les limites et les fonctions actives. Hyper License est fourni par MoovPark sous contrat et ne s’achète pas dans l’application. Un CENTER standard peut acheter le module Website pour le site public ; ce module n’ouvre pas MoovPass. MoovPass est une fonction de forfait distincte, à vérifier sur la page MoovPass ou PlanLimit. Moov AI a ses propres droits et crédits.

### Procédure
- Ouvrez la paie et vérifiez la période et le statut brouillon/verrouillé/validé/payé.
- Vérifiez salaire de base, indemnités, commission, bonus, retenues et net.
- Contrôlez les propositions des unités avant validation ; exportez le PDF si besoin.
- Ouvrez Forfait pour vérifier les limites ; achetez un bloc de 500 élèves au plafond.
- Le module Website ne sert qu’au site ; vérifiez MoovPass séparément selon le forfait.

### Erreurs à éviter
- Ne validez pas la paie si présence, indemnités ou propositions sont incertaines.
- Ne dites pas que le module Website ouvre MoovPass.
- Ne demandez pas au client de chercher un bouton Hyper License dans l’application.`,
            `## La sucursal prepara la nómina, la raíz aprueba y paga

### Nómina
La nómina gestiona salario base, periodos mensuales, sumas/deducciones, propuestas de sucursal, estado de aprobación/pago y nóminas PDF. El periodo debe existir antes de aprobar una propuesta. El propietario raíz aprueba y marca el pago; no se delega a la sucursal.

### Planes, límites y complementos
La pantalla Plan muestra el plan, límites y funciones activas. Hyper License lo aprovisiona MoovPark por contrato y no se compra en la app. Un CENTER estándar puede comprar el complemento Website para la web pública; ese complemento no abre MoovPass. MoovPass es una función de plan distinta, se comprueba en la página MoovPass o PlanLimit. Moov AI tiene su propio derecho y créditos.

### Procedimiento
- Abra Nómina y revise el periodo y estado borrador/bloqueado/aprobado/pagado.
- Revise salario base, complementos, comisión, bonus, deducciones y neto.
- Revise propuestas de sucursal antes de aprobar; exporte PDF si hace falta.
- Abra Plan para revisar límites; compre un bloque de 500 alumnos al llegar al tope.
- El complemento Website solo sirve para la web; compruebe MoovPass aparte según el plan.

### Errores a evitar
- No apruebe la nómina con asistencia, complementos o propuestas dudosas.
- No diga que el complemento Website abre MoovPass.
- No pida al cliente buscar un botón de Hyper License en la app.`,
        ),
    },

    "hyper-inbox-banner-and-ai": {
        content: L(
            `## Hộp tin nhắn: nơi mọi yêu cầu đổ về

### Hộp tin nhắn
Hộp tin nhắn gom yêu cầu khách gửi từ website hoặc trang giới thiệu: tư vấn, đặt dịch vụ, đăng ký sự kiện, hỏi thông tin lớp. Hộp tin nhắn mở cho CENTER và COMPLEX. Tab Tư vấn dùng được cho CENTER nói chung; tab Đơn khách và Đăng ký sự kiện chỉ xuất hiện khi tenant có website và nguồn dữ liệu tương ứng.

### Banner và Moov AI
Banner đi theo entitlement của gói. MoovPass là tính năng gói riêng, không đi kèm Website add-on. Màn quản trị Moov AI mở cho CENTER và COMPLEX để kiểm nội dung AI trả lời thay mặt trung tâm; quyền dùng và credit vẫn theo entitlement AI của tenant.

### Quy trình thao tác
- Mở Hộp tin nhắn, lọc theo nguồn hoặc trạng thái.
- Mở yêu cầu, xác định loại và giao đúng người phụ trách.
- Ghi chú kết quả và đổi trạng thái để ca sau theo dõi.
- Kiểm banner, câu hỏi gợi ý và lịch sử chat của Moov AI định kỳ.

### Lỗi cần tránh
- Không trả lời khách trong tin nhắn cá nhân rồi để hệ thống trống.
- Không hướng dẫn khách dùng form website khi trung tâm chưa có website.
- Không nói Website add-on mở MoovPass hoặc Moov AI.`,
            `## Inbox: where every request lands

### Inbox
Inbox collects guest requests from the website or landing page: consultation, service booking, event registration, and class information. Inbox is open to CENTER and COMPLEX. The Consultation tab works for CENTER generally; Guest Orders and Event Registrations appear only when the tenant has a website and the matching data source.

### Banners and Moov AI
Banners follow plan entitlement. MoovPass is a separate plan feature, not part of the Website add-on. The Moov AI admin screen is open to CENTER and COMPLEX so they can review what AI says on the centre's behalf; usage rights and credits still follow the tenant AI entitlement.

### Procedure
- Open Inbox and filter by source or status.
- Open a request, identify its type, and assign the right owner.
- Record the outcome and change status so the next shift can follow up.
- Periodically review banners, suggested questions, and Moov AI chat history.

### Avoid
- Do not reply in personal messages and leave the system empty.
- Do not tell guests to use a website form when the centre has no website.
- Do not say the Website add-on enables MoovPass or Moov AI.`,
            `## 消息箱：所有请求汇聚处

### 消息箱
消息箱收集来自网站或介绍页面的客户请求：咨询、服务预约、活动报名和课程信息。CENTER 和 COMPLEX 都可使用。咨询标签通常对 CENTER 开放；客户订单和活动报名只在租户有网站及对应数据源时出现。

### 横幅与 Moov AI
横幅按套餐权益显示。MoovPass 是独立的套餐功能，不随 Website 附加项赠送。Moov AI 管理页对 CENTER 和 COMPLEX 开放，用于检查 AI 代表中心回复的内容；使用权和额度仍按租户 AI 权益。

### 操作步骤
- 打开消息箱，按来源或状态筛选。
- 打开请求，判断类型并分配给正确负责人。
- 记录结果并更新状态，方便下一班跟进。
- 定期检查横幅、建议问题和 Moov AI 聊天历史。

### 常见错误
- 不要在私人消息回复后让系统空白。
- 中心没有网站时，不要让客户使用网站表单。
- 不要说 Website 附加项会开通 MoovPass 或 Moov AI。`,
            `## Inbox: ที่รวมทุกคำขอ

### Inbox
Inbox รวมคำขอจากเว็บไซต์หรือหน้าแนะนำ: ปรึกษา จองบริการ ลงทะเบียนกิจกรรม และข้อมูลคลาส เปิดสำหรับ CENTER และ COMPLEX แท็บ Consultations ใช้ได้กับ CENTER ทั่วไป ส่วน Guest Orders และ Event Registrations จะแสดงเมื่อ tenant มีเว็บไซต์และแหล่งข้อมูลที่ตรงกัน

### แบนเนอร์และ Moov AI
แบนเนอร์เป็นไปตามสิทธิ์ของแพ็กเกจ MoovPass เป็นฟีเจอร์แพ็กเกจแยก ไม่ได้มาพร้อมส่วนเสริม Website หน้าผู้ดูแล Moov AI เปิดสำหรับ CENTER และ COMPLEX เพื่อตรวจเนื้อหาที่ AI ตอบแทนศูนย์ สิทธิ์ใช้งานและเครดิตยังเป็นไปตาม entitlement AI ของ tenant

### ขั้นตอนการใช้งาน
- เปิด Inbox กรองตามแหล่งหรือสถานะ
- เปิดคำขอ ระบุประเภท และมอบหมายผู้รับผิดชอบ
- บันทึกผลและเปลี่ยนสถานะเพื่อให้กะถัดไปติดตาม
- ตรวจแบนเนอร์ คำถามแนะนำ และประวัติแชท Moov AI เป็นระยะ

### ข้อผิดพลาดที่ควรหลีกเลี่ยง
- อย่าตอบลูกค้าในข้อความส่วนตัวแล้วปล่อยระบบว่าง
- อย่าให้ลูกค้าใช้ฟอร์มเว็บไซต์เมื่อศูนย์ยังไม่มีเว็บไซต์
- อย่าบอกว่าส่วนเสริม Website เปิด MoovPass หรือ Moov AI`,
            `## Inbox: tempat semua permintaan masuk

### Inbox
Inbox mengumpulkan permintaan tamu dari website atau halaman pengantar: konsultasi, pemesanan layanan, pendaftaran acara, dan informasi kelas. Inbox terbuka untuk CENTER dan COMPLEX. Tab Konsultasi umumnya tersedia untuk CENTER; Guest Orders dan Event Registrations hanya muncul saat tenant memiliki website dan sumber data yang sesuai.

### Banner dan Moov AI
Banner mengikuti entitlement paket. MoovPass adalah fitur paket terpisah, bukan bagian dari add-on Website. Layar admin Moov AI terbuka untuk CENTER dan COMPLEX agar dapat meninjau jawaban AI atas nama pusat; hak pakai dan kredit tetap mengikuti entitlement AI tenant.

### Alur kerja
- Buka Inbox dan filter menurut sumber atau status.
- Buka permintaan, tentukan jenis, dan tugaskan penanggung jawab.
- Catat hasil dan ubah status agar shift berikutnya dapat menindaklanjuti.
- Tinjau banner, pertanyaan saran, dan riwayat chat Moov AI secara berkala.

### Kesalahan umum
- Jangan membalas di pesan pribadi lalu membiarkan sistem kosong.
- Jangan arahkan tamu memakai formulir website saat pusat belum punya website.
- Jangan bilang add-on Website mengaktifkan MoovPass atau Moov AI.`,
            `## Inbox: tempat semua permintaan masuk

### Inbox
Inbox mengumpul permintaan tetamu dari laman web atau halaman pengenalan: konsultasi, tempahan perkhidmatan, pendaftaran acara dan maklumat kelas. Inbox terbuka untuk CENTER dan COMPLEX. Tab Konsultasi biasanya tersedia untuk CENTER; Guest Orders dan Event Registrations hanya muncul apabila tenant mempunyai laman web dan sumber data yang sepadan.

### Sepanduk dan Moov AI
Sepanduk mengikut entitlement pakej. MoovPass ialah ciri pakej berasingan, bukan sebahagian daripada add-on Website. Skrin pentadbir Moov AI terbuka untuk CENTER dan COMPLEX supaya boleh menyemak jawapan AI bagi pihak pusat; hak penggunaan dan kredit masih mengikut entitlement AI tenant.

### Langkah kerja
- Buka Inbox dan tapis mengikut sumber atau status.
- Buka permintaan, tentukan jenis dan beri kepada pemilik tugas.
- Catat hasil dan ubah status supaya syif seterusnya boleh menyusul.
- Semak sepanduk, soalan cadangan dan sejarah chat Moov AI secara berkala.

### Kesilapan biasa
- Jangan balas dalam mesej peribadi kemudian biarkan sistem kosong.
- Jangan arahkan tetamu guna borang laman web apabila pusat belum ada laman web.
- Jangan kata add-on Website membuka MoovPass atau Moov AI.`,
            `## Boîte de réception : où arrivent toutes les demandes

### Boîte de réception
La boîte collecte les demandes envoyées depuis le site ou la page de présentation : consultation, réservation de service, inscription à un événement et informations de classe. Elle est ouverte à CENTER et COMPLEX. L’onglet Consultation sert généralement à CENTER ; Guest Orders et Event Registrations n’apparaissent que si le tenant a un site et la source de données correspondante.

### Bannières et Moov AI
Les bannières suivent les droits du forfait. MoovPass est une fonction de forfait distincte, pas un avantage du module Website. L’écran d’administration Moov AI est ouvert à CENTER et COMPLEX pour vérifier les réponses de l’IA au nom du centre ; les droits et crédits restent liés à l’entitlement IA du tenant.

### Procédure
- Ouvrez la boîte et filtrez par source ou statut.
- Ouvrez une demande, identifiez son type et affectez le bon responsable.
- Consignez le résultat et changez le statut pour le service suivant.
- Vérifiez régulièrement bannières, questions suggérées et historique Moov AI.

### Erreurs à éviter
- Ne répondez pas en message privé en laissant le système vide.
- Ne dirigez pas les clients vers un formulaire si le centre n’a pas de site.
- Ne dites pas que le module Website ouvre MoovPass ou Moov AI.`,
            `## Bandeja de entrada: donde llegan todas las solicitudes

### Bandeja de entrada
La bandeja recoge solicitudes del sitio web o la página de presentación: consultas, reservas de servicio, inscripción a eventos e información de clases. Está abierta a CENTER y COMPLEX. La pestaña Consultas sirve para CENTER en general; Guest Orders y Event Registrations solo aparecen si el tenant tiene web y la fuente de datos correspondiente.

### Banners y Moov AI
Los banners siguen el derecho del plan. MoovPass es una función de plan distinta, no parte del complemento Website. La pantalla de administración de Moov AI está abierta a CENTER y COMPLEX para revisar lo que la IA responde en nombre del centro; el uso y los créditos siguen el entitlement de IA del tenant.

### Procedimiento
- Abra la bandeja y filtre por origen o estado.
- Abra la solicitud, identifique el tipo y asigne al responsable.
- Registre el resultado y cambie el estado para el siguiente turno.
- Revise periódicamente banners, preguntas sugeridas e historial de Moov AI.

### Errores a evitar
- No responda por mensaje privado y deje el sistema vacío.
- No envíe al cliente a un formulario si el centro no tiene web.
- No diga que el complemento Website abre MoovPass o Moov AI.`,
        ),
    },
};

/**
 * Bài cũ gộp ba chủ đề: vì sao root không thấy màn Lớp học, hồ sơ trung tâm,
 * và đọc Tổng quan chuỗi. Path `/admin` làm nó xuất hiện trên MỌI màn admin
 * trong tab Học nhanh, cạnh bài dashboard v2. Đưa về đúng màn Cài đặt — nơi có
 * phần hồ sơ/mật khẩu thực hành được — và đổi tiêu đề cho khớp nội dung.
 */
export const LEGACY_LESSON_META = {
    "center-root-overview": {
        practicePath: "/admin/settings",
        practiceLabel: L(
            "Mở cài đặt",
            "Open settings",
            "打开设置",
            "เปิดการตั้งค่า",
            "Buka pengaturan",
            "Buka tetapan",
            "Ouvrir les paramètres",
            "Abrir ajustes",
        ),
        title: L(
            "Tổng quan chuỗi, hồ sơ trung tâm và màn Lớp học",
            "Chain overview, centre profile, and the Classes menu",
            "连锁总览、中心资料与班级菜单",
            "ภาพรวมเครือข่าย โปรไฟล์ศูนย์ และเมนูคลาส",
            "Ringkasan rantai, profil pusat, dan menu Kelas",
            "Gambaran rantaian, profil pusat dan menu Kelas",
            "Vue d’ensemble, profil du centre et menu Classes",
            "Resumen de la cadena, perfil del centro y menú Clases",
        ),
    },
};
