package com.moovpark.moovparkbackend.utils;

import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog dich tap trung cho tinh nang Import hoc vien (template Excel + message ket qua).
 *
 * WHY tach class rieng (khong nhet vao StudentImportServiceImpl)?
 *   → Service lo NGHIEP VU (parse/validate/classify/ghi DB). Ban dich la DU LIEU thuan,
 *     thay doi tan suat khac han logic. Tach ra giup: (1) service khong phinh string,
 *     (2) them/sua 1 ngon ngu khong dung toi logic, (3) de grep toan bo text 1 cho.
 *
 * WHY tu cuon catalog thay vi Spring MessageSource?
 *   → Codebase KHONG dung MessageSource (khong co messages*.properties). i18n hien tai
 *     la translation-map tren entity + LocalizationHelper. Giu dong bo phong cach do:
 *     Java constant map, type-safe qua enum key, greppable, khong them ha tang/encoding.
 *
 * WHY MessageFormat ({0}) thay vi String.format (%s)?
 *   → Cho phep dao thu tu tham so theo tung ngon ngu khi can. CHU Y: chi cac template CO
 *     tham so moi di qua MessageFormat → cac template do PHAI tranh dau nhay don ('') vi
 *     MessageFormat coi '' la escape. Template khong tham so tra nguyen van → an toan.
 */
public final class StudentImportI18n {

    private StudentImportI18n() {}

    /**
     * Fallback khi lang khong co bang dich trong catalog nay.
     *
     * <p>WHY "en" chu khong phai "vi"? Catalog nay chi phu 6 ngon ngu dau. Mo them
     * ngon ngu giao dien (fr/es) ma chua kip soan bang dich thi user Phap/Tay Ban Nha
     * nhan tieng Viet — te hon nhieu so voi tieng Anh. Voi 6 ngon ngu cu khong doi gi
     * vi chung deu co bang rieng, khong bao gio roi vao fallback.</p>
     */
    private static final String FALLBACK = "en";

    /**
     * Key thong diep. Nhom 1: template (sheet/header/example/guide). Nhom 2: ket qua import + loi file.
     * HEADER_* phai giu DUNG thu tu cot voi {@code StudentImportServiceImpl.HEADER_KEYS}.
     */
    public enum Key {
        // ── Template: ten sheet ──
        SHEET_STUDENTS, SHEET_GUIDE,
        // ── Template: header cot (thu tu = thu tu cot file) ──
        H_STUDENT_NAME, H_DOB, H_GENDER, H_PARENT_NAME, H_PARENT_PHONE, H_PARENT_EMAIL, H_PARENT_ADDRESS,
        H_CLASS_NAME, H_EXTERNAL_CODE,
        // ── Template: dong vi du (chi cac o co tinh ngon ngu) — nam o sheet HUONG DAN, khong o sheet du lieu ──
        EX_STUDENT_NAME, EX_GENDER, EX_PARENT_NAME, EX_PARENT_ADDRESS, EX_CLASS_NAME, EX_TABLE_TITLE,
        // ── Template: sheet huong dan ──
        GUIDE_TITLE, GUIDE_1, GUIDE_2, GUIDE_2A, GUIDE_2B, GUIDE_3, GUIDE_4, GUIDE_5, GUIDE_6, GUIDE_7,
        GUIDE_8, GUIDE_9,
        TEMPLATE_BUILD_FAILED,
        // ── Import: loi tung dong ──
        ERR_MISSING_STUDENT_NAME, ERR_MISSING_PARENT_EMAIL, ERR_INVALID_EMAIL, ERR_INVALID_DOB,
        ERR_EMAIL_TAKEN, ERR_MISSING_PARENT_NAME, ERR_MISSING_PARENT_PHONE,
        ERR_MISSING_PARENT_CONTACT, ERR_INVALID_PHONE, ERR_PHONE_TAKEN, ERR_CLASS_NOT_FOUND,
        ERR_CLASS_AMBIGUOUS, ERR_SAMPLE_ROW,
        DUP_IN_FILE, DUP_IN_DB, ERR_QUOTA, MSG_CREATE, MSG_LINK, MSG_ENROLL_SUFFIX,
        // ── Import: loi cap file/dinh dang (nem qua BusinessException) ──
        ERR_FILE_REQUIRED, ERR_ONLY_XLSX, ERR_NO_HEADER, ERR_BAD_FORMAT, ERR_READ_FAIL, ERR_NO_DATA,
        ERR_FILE_TOO_LARGE, ERR_TOO_MANY_ROWS, ERR_STRICT_REJECTED, ERR_CLASS_COLUMN_NOT_ALLOWED,
        // ── File loi da danh dau ──
        ANNOT_RESULT, ANNOT_REASON
    }

    // 6 bang dich rieng — EnumMap nhanh + gon bo nho.
    private static final Map<Key, String> VI = new EnumMap<>(Key.class);
    private static final Map<Key, String> EN = new EnumMap<>(Key.class);
    private static final Map<Key, String> ZH = new EnumMap<>(Key.class);
    private static final Map<Key, String> TH = new EnumMap<>(Key.class);
    private static final Map<Key, String> ID = new EnumMap<>(Key.class);
    private static final Map<Key, String> MS = new EnumMap<>(Key.class);

    private static final Map<String, Map<Key, String>> BY_LANG = Map.of(
            "vi", VI, "en", EN, "zh", ZH, "th", TH, "id", ID, "ms", MS);

    /** Dang ky 1 key cho ca 6 ngon ngu tren cung 1 dong → bang dich doc nhu cot, de soat thieu/lech. */
    private static void reg(Key k, String vi, String en, String zh, String th, String id, String ms) {
        VI.put(k, vi); EN.put(k, en); ZH.put(k, zh); TH.put(k, th); ID.put(k, id); MS.put(k, ms);
    }

    static {
        // ══════════════ Template: sheet ══════════════
        reg(Key.SHEET_STUDENTS, "Học viên", "Students", "学生", "นักเรียน", "Siswa", "Pelajar");
        reg(Key.SHEET_GUIDE,    "Hướng dẫn", "Guide", "说明", "คำแนะนำ", "Panduan", "Panduan");

        // ══════════════ Template: header cot ══════════════
        reg(Key.H_STUDENT_NAME,
                "Họ và tên học viên *", "Student full name *", "学生姓名 *",
                "ชื่อ-นามสกุลนักเรียน *", "Nama lengkap siswa *", "Nama penuh pelajar *");
        reg(Key.H_DOB,
                "Ngày sinh (yyyy-MM-dd)", "Date of birth (yyyy-MM-dd)", "出生日期 (yyyy-MM-dd)",
                "วันเกิด (yyyy-MM-dd)", "Tanggal lahir (yyyy-MM-dd)", "Tarikh lahir (yyyy-MM-dd)");
        reg(Key.H_GENDER,
                "Giới tính (Nam/Nữ)", "Gender (Male/Female)", "性别 (男/女)",
                "เพศ (ชาย/หญิง)", "Jenis kelamin (Laki-laki/Perempuan)", "Jantina (Lelaki/Perempuan)");
        reg(Key.H_PARENT_NAME,
                "Họ và tên phụ huynh *", "Parent full name *", "家长姓名 *",
                "ชื่อ-นามสกุลผู้ปกครอง *", "Nama lengkap orang tua *", "Nama penuh ibu bapa *");
        reg(Key.H_PARENT_PHONE,
                "SĐT phụ huynh *", "Parent phone *", "家长电话 *",
                "เบอร์โทรผู้ปกครอง *", "Telepon orang tua *", "Telefon ibu bapa *");
        reg(Key.H_PARENT_EMAIL,
                "Email phụ huynh", "Parent email", "家长邮箱",
                "อีเมลผู้ปกครอง", "Email orang tua", "E-mel ibu bapa");
        reg(Key.H_PARENT_ADDRESS,
                "Địa chỉ phụ huynh", "Parent address", "家长地址",
                "ที่อยู่ผู้ปกครอง", "Alamat orang tua", "Alamat ibu bapa");
        reg(Key.H_CLASS_NAME,
                "Lớp (tuỳ chọn)", "Class (optional)", "班级（可选）",
                "ห้องเรียน (ไม่บังคับ)", "Kelas (opsional)", "Kelas (pilihan)");
        reg(Key.H_EXTERNAL_CODE,
                "Mã HS cũ (tuỳ chọn)", "Old student ID (optional)", "原学号（可选）",
                "รหัสนักเรียนเดิม (ไม่บังคับ)", "ID siswa lama (opsional)", "ID pelajar lama (pilihan)");

        // ══════════════ Template: dong vi du ══════════════
        reg(Key.EX_STUDENT_NAME,
                "Nguyễn Văn An", "John Smith", "张三", "สมชาย ใจดี", "Budi Santoso", "Ahmad bin Ali");
        reg(Key.EX_GENDER, "Nam", "Male", "男", "ชาย", "Laki-laki", "Lelaki");
        reg(Key.EX_PARENT_NAME,
                "Nguyễn Văn Bố", "David Smith", "张大伟", "สมศักดิ์ ใจดี", "Andi Santoso", "Ali bin Hassan");
        reg(Key.EX_PARENT_ADDRESS,
                "123 Đường ABC, Quận 1", "123 Main St, District 1", "ABC路123号",
                "123 ถนน ABC", "Jl. ABC No. 123", "123 Jalan ABC");
        reg(Key.EX_CLASS_NAME, "Ballet A", "Ballet A", "Ballet A", "Ballet A", "Ballet A", "Ballet A");
        reg(Key.EX_TABLE_TITLE,
                "VÍ DỤ (chỉ để tham khảo — KHÔNG chép sang sheet dữ liệu):",
                "EXAMPLE (reference only — do NOT copy into the data sheet):",
                "示例（仅供参考——请勿复制到数据表）：",
                "ตัวอย่าง (เพื่ออ้างอิงเท่านั้น — ห้ามคัดลอกลงชีตข้อมูล):",
                "CONTOH (hanya referensi — JANGAN salin ke sheet data):",
                "CONTOH (rujukan sahaja — JANGAN salin ke helaian data):");

        // ══════════════ Template: sheet huong dan ══════════════
        reg(Key.GUIDE_TITLE,
                "HƯỚNG DẪN IMPORT HỌC VIÊN", "STUDENT IMPORT GUIDE", "学生批量导入说明",
                "คำแนะนำการนำเข้านักเรียน", "PANDUAN IMPOR SISWA", "PANDUAN IMPORT PELAJAR");
        reg(Key.GUIDE_1,
                "1. Cột có dấu * là BẮT BUỘC: Họ tên học viên, Họ tên phụ huynh, và ÍT NHẤT MỘT trong SĐT hoặc Email phụ huynh.",
                "1. Columns marked * are REQUIRED: Student name, Parent name, and AT LEAST ONE of Parent phone or Parent email.",
                "1. 带 * 的列为必填：学生姓名、家长姓名，以及家长电话或家长邮箱至少填一项。",
                "1. คอลัมน์ที่มี * เป็นข้อมูลบังคับ: ชื่อนักเรียน, ชื่อผู้ปกครอง และอย่างน้อยหนึ่งใน เบอร์โทร หรือ อีเมลผู้ปกครอง",
                "1. Kolom bertanda * WAJIB diisi: Nama siswa, Nama orang tua, dan MINIMAL SATU dari Telepon atau Email orang tua.",
                "1. Lajur bertanda * adalah WAJIB: Nama pelajar, Nama ibu bapa, dan SEKURANG-KURANGNYA SATU daripada Telefon atau E-mel ibu bapa.");
        reg(Key.GUIDE_2,
                "2. SĐT phụ huynh (hoặc Email nếu không có SĐT) là KHÓA định danh phụ huynh:",
                "2. Parent phone (or Email when no phone) is the parent's UNIQUE identifier:",
                "2. 家长电话（无电话时用邮箱）是家长的唯一标识：",
                "2. เบอร์โทรผู้ปกครอง (หรืออีเมลหากไม่มีเบอร์) คือรหัสระบุตัวตนเฉพาะของผู้ปกครอง:",
                "2. Telepon orang tua (atau Email jika tidak ada telepon) adalah pengenal UNIK orang tua:",
                "2. Telefon ibu bapa (atau E-mel jika tiada telefon) ialah pengecam UNIK ibu bapa:");
        reg(Key.GUIDE_2A,
                "   - Nếu SĐT/Email đã tồn tại trong trung tâm → học viên được GẮN vào phụ huynh đó (1 phụ huynh nhiều con).",
                "   - If the phone/email already exists in this center → the student is LINKED to that parent (one parent, many children).",
                "   - 若电话/邮箱已存在于本中心 → 学生将被关联到该家长（一位家长多个孩子）。",
                "   - หากเบอร์/อีเมลมีอยู่แล้วในศูนย์ → นักเรียนจะถูกเชื่อมกับผู้ปกครองนั้น (ผู้ปกครอง 1 คนมีบุตรหลายคน)",
                "   - Jika telepon/email sudah ada di pusat ini → siswa DITAUTKAN ke orang tua tersebut (satu orang tua, banyak anak).",
                "   - Jika telefon/e-mel sudah wujud di pusat ini → pelajar DIPAUTKAN kepada ibu bapa tersebut (satu ibu bapa, ramai anak).");
        reg(Key.GUIDE_2B,
                "   - Nếu mới → hệ thống tạo tài khoản phụ huynh CHƯA KÍCH HOẠT. Có email: phụ huynh nhận link đặt mật khẩu. Không email: trung tâm in MÃ KÍCH HOẠT giao phụ huynh (menu Học viên → Chờ kích hoạt). Không có mật khẩu mặc định.",
                "   - If new → a parent account is created but NOT ACTIVATED. With email: the parent receives a set-password link. Without email: the center prints an ACTIVATION CODE for the parent (Students → Pending activation). There is no default password.",
                "   - 若为新家长 → 系统创建未激活的家长账户。有邮箱：家长收到设置密码链接。无邮箱：中心打印激活码交给家长（学生 → 待激活）。没有默认密码。",
                "   - หากเป็นรายใหม่ → ระบบสร้างบัญชีผู้ปกครองที่ยังไม่เปิดใช้งาน มีอีเมล: ผู้ปกครองได้รับลิงก์ตั้งรหัสผ่าน ไม่มีอีเมล: ศูนย์พิมพ์รหัสเปิดใช้งานให้ผู้ปกครอง (นักเรียน → รอเปิดใช้งาน) ไม่มีรหัสผ่านเริ่มต้น",
                "   - Jika baru → akun orang tua dibuat namun BELUM AKTIF. Ada email: orang tua menerima tautan atur kata sandi. Tanpa email: pusat mencetak KODE AKTIVASI untuk orang tua (Siswa → Menunggu aktivasi). Tidak ada kata sandi default.",
                "   - Jika baharu → akaun ibu bapa dicipta tetapi BELUM DIAKTIFKAN. Ada e-mel: ibu bapa menerima pautan tetapan kata laluan. Tiada e-mel: pusat mencetak KOD PENGAKTIFAN untuk ibu bapa (Pelajar → Menunggu pengaktifan). Tiada kata laluan lalai.");
        reg(Key.GUIDE_3,
                "3. TRÙNG TÊN học viên là bình thường, KHÔNG bị chặn. Hệ thống chỉ coi là trùng khi cùng Tên + Ngày sinh + Phụ huynh.",
                "3. DUPLICATE student names are fine and NOT blocked. A row is a duplicate only when Name + Date of birth + Parent all match.",
                "3. 学生重名是正常的，不会被拦截。仅当 姓名 + 出生日期 + 家长 全部相同时才视为重复。",
                "3. ชื่อนักเรียนซ้ำกันเป็นเรื่องปกติและไม่ถูกบล็อก จะถือว่าซ้ำเมื่อ ชื่อ + วันเกิด + ผู้ปกครอง ตรงกันทั้งหมด",
                "3. Nama siswa yang sama itu wajar dan TIDAK diblokir. Baris dianggap duplikat hanya jika Nama + Tanggal lahir + Orang tua sama semua.",
                "3. Nama pelajar yang sama adalah biasa dan TIDAK disekat. Baris hanya dianggap pendua jika Nama + Tarikh lahir + Ibu bapa semuanya sepadan.");
        reg(Key.GUIDE_4,
                "4. Ngày sinh định dạng yyyy-MM-dd (ví dụ 2015-09-01) hoặc dd/MM/yyyy.",
                "4. Date of birth format yyyy-MM-dd (e.g. 2015-09-01) or dd/MM/yyyy.",
                "4. 出生日期格式 yyyy-MM-dd（例如 2015-09-01）或 dd/MM/yyyy。",
                "4. รูปแบบวันเกิด yyyy-MM-dd (เช่น 2015-09-01) หรือ dd/MM/yyyy",
                "4. Format tanggal lahir yyyy-MM-dd (mis. 2015-09-01) atau dd/MM/yyyy.",
                "4. Format tarikh lahir yyyy-MM-dd (cth. 2015-09-01) atau dd/MM/yyyy.");
        reg(Key.GUIDE_5,
                "5. Giới tính: Nam hoặc Nữ.",
                "5. Gender: Male or Female.",
                "5. 性别：男 或 女。",
                "5. เพศ: ชาย หรือ หญิง",
                "5. Jenis kelamin: Laki-laki atau Perempuan.",
                "5. Jantina: Lelaki atau Perempuan.");
        reg(Key.GUIDE_6,
                "6. KHÔNG xóa / đổi tên dòng tiêu đề (dòng 1). Nhập dữ liệu từ dòng 2 trở đi.",
                "6. Do NOT delete/rename the header row (row 1). Enter data from row 2 onward.",
                "6. 请勿删除/修改标题行（第 1 行）。请从第 2 行开始填写数据。",
                "6. ห้ามลบ/แก้ไขแถวหัวตาราง (แถวที่ 1) กรอกข้อมูลตั้งแต่แถวที่ 2 เป็นต้นไป",
                "6. JANGAN hapus/ubah baris header (baris 1). Isi data mulai baris 2 ke bawah.",
                "6. JANGAN padam/ubah baris pengepala (baris 1). Masukkan data dari baris 2 ke bawah.");
        reg(Key.GUIDE_7,
                "7. Quy trình: tải file này → điền → upload → XEM TRƯỚC kết quả → bấm Xác nhận import.",
                "7. Flow: download this file → fill in → upload → PREVIEW the result → click Confirm import.",
                "7. 流程：下载此文件 → 填写 → 上传 → 预览结果 → 点击确认导入。",
                "7. ขั้นตอน: ดาวน์โหลดไฟล์นี้ → กรอก → อัปโหลด → ดูตัวอย่างผล → กดยืนยันการนำเข้า",
                "7. Alur: unduh file ini → isi → unggah → PRATINJAU hasil → klik Konfirmasi impor.",
                "7. Aliran: muat turun fail ini → isi → muat naik → PRATONTON hasil → klik Sahkan import.");
        reg(Key.TEMPLATE_BUILD_FAILED,
                "Không thể tạo file mẫu.", "Could not generate the template file.", "无法生成模板文件。",
                "ไม่สามารถสร้างไฟล์ต้นแบบได้", "Tidak dapat membuat file template.", "Tidak dapat menjana fail templat.");

        // ══════════════ Import: loi tung dong ══════════════
        reg(Key.ERR_MISSING_STUDENT_NAME,
                "Thiếu họ tên học viên.", "Missing student name.", "缺少学生姓名。",
                "ไม่มีชื่อนักเรียน", "Nama siswa kosong.", "Nama pelajar tiada.");
        reg(Key.ERR_MISSING_PARENT_EMAIL,
                "Thiếu email phụ huynh.", "Missing parent email.", "缺少家长邮箱。",
                "ไม่มีอีเมลผู้ปกครอง", "Email orang tua kosong.", "E-mel ibu bapa tiada.");
        reg(Key.ERR_INVALID_EMAIL,
                "Email phụ huynh không hợp lệ.", "Invalid parent email.", "家长邮箱无效。",
                "อีเมลผู้ปกครองไม่ถูกต้อง", "Email orang tua tidak valid.", "E-mel ibu bapa tidak sah.");
        reg(Key.ERR_INVALID_DOB,
                "Ngày sinh không hợp lệ (dùng yyyy-MM-dd).", "Invalid date of birth (use yyyy-MM-dd).",
                "出生日期无效（请使用 yyyy-MM-dd）。", "วันเกิดไม่ถูกต้อง (ใช้ yyyy-MM-dd)",
                "Tanggal lahir tidak valid (gunakan yyyy-MM-dd).", "Tarikh lahir tidak sah (guna yyyy-MM-dd).");
        reg(Key.ERR_EMAIL_TAKEN,
                "Email đã được dùng bởi tài khoản khác trong hệ thống.",
                "Email is already used by another account in the system.",
                "该邮箱已被系统中其他账户使用。",
                "อีเมลนี้ถูกใช้โดยบัญชีอื่นในระบบแล้ว",
                "Email sudah digunakan oleh akun lain di sistem.",
                "E-mel telah digunakan oleh akaun lain dalam sistem.");
        reg(Key.ERR_MISSING_PARENT_NAME,
                "Thiếu họ tên phụ huynh (cần để tạo tài khoản mới).",
                "Missing parent name (required to create a new account).",
                "缺少家长姓名（创建新账户时必填）。",
                "ไม่มีชื่อผู้ปกครอง (จำเป็นสำหรับการสร้างบัญชีใหม่)",
                "Nama orang tua kosong (diperlukan untuk membuat akun baru).",
                "Nama ibu bapa tiada (diperlukan untuk mencipta akaun baharu).");
        reg(Key.ERR_MISSING_PARENT_PHONE,
                "Thiếu SĐT phụ huynh (cần để tạo tài khoản mới).",
                "Missing parent phone (required to create a new account).",
                "缺少家长电话（创建新账户时必填）。",
                "ไม่มีเบอร์โทรผู้ปกครอง (จำเป็นสำหรับการสร้างบัญชีใหม่)",
                "Telepon orang tua kosong (diperlukan untuk membuat akun baru).",
                "Telefon ibu bapa tiada (diperlukan untuk mencipta akaun baharu).");
        reg(Key.DUP_IN_FILE,
                "Trùng học viên (lặp trong file).", "Duplicate student (repeated in file).",
                "学生重复（文件内重复）。", "นักเรียนซ้ำ (ซ้ำในไฟล์)",
                "Siswa duplikat (berulang dalam file).", "Pelajar pendua (berulang dalam fail).");
        reg(Key.DUP_IN_DB,
                "Học viên đã tồn tại với phụ huynh này.", "Student already exists for this parent.",
                "该家长下已存在此学生。", "นักเรียนมีอยู่แล้วกับผู้ปกครองรายนี้",
                "Siswa sudah ada untuk orang tua ini.", "Pelajar sudah wujud bagi ibu bapa ini.");
        // CO tham so {0}=ten goi, {1}=gioi han → KHONG duoc chua dau nhay don.
        reg(Key.ERR_QUOTA,
                "Vượt giới hạn học viên của gói {0} (tối đa {1}). Vui lòng nâng cấp gói.",
                "Exceeds the student limit of the {0} plan (max {1}). Please upgrade your plan.",
                "超出 {0} 套餐的学生上限（最多 {1}）。请升级套餐。",
                "เกินจำนวนนักเรียนสูงสุดของแพ็กเกจ {0} (สูงสุด {1}) กรุณาอัปเกรดแพ็กเกจ",
                "Melebihi batas siswa paket {0} (maks {1}). Silakan tingkatkan paket Anda.",
                "Melebihi had pelajar pakej {0} (maks {1}). Sila naik taraf pakej anda.");
        reg(Key.MSG_CREATE,
                "Tạo phụ huynh + học viên mới.", "Create new parent + student.", "创建新家长 + 学生。",
                "สร้างผู้ปกครอง + นักเรียนใหม่", "Buat orang tua + siswa baru.", "Cipta ibu bapa + pelajar baharu.");
        reg(Key.MSG_LINK,
                "Gắn vào phụ huynh đã có.", "Linked to existing parent.", "已关联现有家长。",
                "เชื่อมกับผู้ปกครองที่มีอยู่", "Ditautkan ke orang tua yang ada.", "Dipautkan kepada ibu bapa sedia ada.");

        // ══════════════ Import: loi cap file/dinh dang ══════════════
        reg(Key.ERR_FILE_REQUIRED,
                "Vui lòng chọn file Excel để import.", "Please choose an Excel file to import.",
                "请选择要导入的 Excel 文件。", "กรุณาเลือกไฟล์ Excel เพื่อนำเข้า",
                "Silakan pilih file Excel untuk diimpor.", "Sila pilih fail Excel untuk diimport.");
        reg(Key.ERR_ONLY_XLSX,
                "Chỉ chấp nhận file định dạng .xlsx.", "Only .xlsx files are accepted.",
                "仅接受 .xlsx 格式文件。", "รับเฉพาะไฟล์รูปแบบ .xlsx เท่านั้น",
                "Hanya file format .xlsx yang diterima.", "Hanya fail format .xlsx diterima.");
        reg(Key.ERR_NO_HEADER,
                "File thiếu dòng tiêu đề.", "File is missing the header row.", "文件缺少标题行。",
                "ไฟล์ไม่มีแถวหัวตาราง", "File tidak memiliki baris header.", "Fail tiada baris pengepala.");
        // CO tham so → tranh dau nhay don: dung «» thay cho '...'.
        reg(Key.ERR_BAD_FORMAT,
                "File sai định dạng: thiếu cột «Họ và tên học viên» hoặc cả «SĐT phụ huynh» lẫn «Email phụ huynh». Hãy dùng file mẫu.",
                "Invalid file format: missing «Student name» column, or both «Parent phone» and «Parent email» columns. Please use the template.",
                "文件格式错误：缺少「学生姓名」列，或同时缺少「家长电话」和「家长邮箱」列。请使用模板文件。",
                "รูปแบบไฟล์ไม่ถูกต้อง: ไม่มีคอลัมน์ «ชื่อนักเรียน» หรือไม่มีทั้ง «เบอร์โทรผู้ปกครอง» และ «อีเมลผู้ปกครอง» กรุณาใช้ไฟล์ต้นแบบ",
                "Format file tidak valid: kolom «Nama siswa» tidak ada, atau «Telepon orang tua» dan «Email orang tua» keduanya tidak ada. Gunakan template.",
                "Format fail tidak sah: lajur «Nama pelajar» tiada, atau kedua-dua «Telefon ibu bapa» dan «E-mel ibu bapa» tiada. Sila guna templat.");
        reg(Key.ERR_READ_FAIL,
                "Không đọc được file Excel. Đảm bảo đúng định dạng .xlsx.",
                "Could not read the Excel file. Ensure it is a valid .xlsx file.",
                "无法读取 Excel 文件。请确保为有效的 .xlsx 格式。",
                "ไม่สามารถอ่านไฟล์ Excel ได้ โปรดตรวจสอบว่าเป็นไฟล์ .xlsx ที่ถูกต้อง",
                "Tidak dapat membaca file Excel. Pastikan format .xlsx valid.",
                "Tidak dapat membaca fail Excel. Pastikan ia fail .xlsx yang sah.");
        reg(Key.ERR_NO_DATA,
                "File không có dữ liệu học viên nào (chỉ có tiêu đề).",
                "File has no student data (header only).",
                "文件没有学生数据（仅有标题行）。",
                "ไฟล์ไม่มีข้อมูลนักเรียน (มีเฉพาะหัวตาราง)",
                "File tidak memiliki data siswa (hanya header).",
                "Fail tiada data pelajar (pengepala sahaja).");
        reg(Key.GUIDE_8,
                "8. Cột «Lớp» (tuỳ chọn): điền ĐÚNG tên lớp đang có trong trung tâm → học viên được xếp vào lớp ngay (không tạo hoá đơn/MoovPass). Lớp không tồn tại → dòng báo lỗi.",
                "8. «Class» column (optional): enter the EXACT name of an existing class → the student is enrolled immediately (no invoice/MoovPass is created). Unknown class → the row is flagged as an error.",
                "8. «班级」列（可选）：填写中心已有班级的准确名称 → 学生将立即被分班（不会创建账单/MoovPass）。班级不存在 → 该行报错。",
                "8. คอลัมน์ «ห้องเรียน» (ไม่บังคับ): กรอกชื่อห้องเรียนที่มีอยู่ให้ตรงทุกตัวอักษร → นักเรียนถูกจัดเข้าห้องทันที (ไม่สร้างใบแจ้งหนี้/MoovPass) ไม่พบห้อง → แถวนั้นแจ้งข้อผิดพลาด",
                "8. Kolom «Kelas» (opsional): isi nama kelas yang sudah ada PERSIS → siswa langsung dimasukkan ke kelas (tanpa tagihan/MoovPass). Kelas tidak ada → baris ditandai error.",
                "8. Lajur «Kelas» (pilihan): isi nama kelas sedia ada dengan TEPAT → pelajar terus dimasukkan ke kelas (tiada invois/MoovPass). Kelas tidak wujud → baris ditanda ralat.");
        reg(Key.GUIDE_9,
                "9. Mặc định hệ thống CHỈ ghi khi 100% dòng hợp lệ (bỏ tick «Chỉ ghi khi 100% hợp lệ» để bỏ qua dòng lỗi). Tải «file lỗi đã đánh dấu» để sửa nhanh. Tối đa {0} dòng / 1 file.",
                "9. By default the system writes ONLY when 100% of rows are valid (untick «Only write when 100% valid» to skip error rows). Download the «annotated error file» to fix quickly. Max {0} rows per file.",
                "9. 默认仅在 100% 行有效时写入（取消勾选「仅在 100% 有效时写入」可跳过错误行）。下载「已标注错误文件」快速修正。每个文件最多 {0} 行。",
                "9. ค่าเริ่มต้นระบบจะบันทึกก็ต่อเมื่อทุกแถวถูกต้อง 100% (เอาเครื่องหมาย «บันทึกเมื่อถูกต้อง 100%» ออกเพื่อข้ามแถวที่ผิด) ดาวน์โหลด «ไฟล์ที่ทำเครื่องหมายข้อผิดพลาด» เพื่อแก้ไขได้เร็ว สูงสุด {0} แถวต่อไฟล์",
                "9. Secara default sistem HANYA menulis jika 100% baris valid (hapus centang «Hanya tulis jika 100% valid» untuk melewati baris error). Unduh «file error bertanda» untuk memperbaiki cepat. Maks {0} baris per file.",
                "9. Secara lalai sistem HANYA menulis apabila 100% baris sah (nyahtanda «Hanya tulis apabila 100% sah» untuk melangkau baris ralat). Muat turun «fail ralat bertanda» untuk membaiki dengan cepat. Maksimum {0} baris setiap fail.");
        reg(Key.ERR_MISSING_PARENT_CONTACT,
                "Thiếu SĐT hoặc Email phụ huynh (cần ít nhất một).",
                "Missing parent phone or email (at least one is required).",
                "缺少家长电话或邮箱（至少填一项）。",
                "ไม่มีเบอร์โทรหรืออีเมลผู้ปกครอง (ต้องมีอย่างน้อยหนึ่งอย่าง)",
                "Telepon atau email orang tua kosong (minimal satu diperlukan).",
                "Telefon atau e-mel ibu bapa tiada (sekurang-kurangnya satu diperlukan).");
        reg(Key.ERR_INVALID_PHONE,
                "SĐT phụ huynh không hợp lệ (cần 8-15 chữ số, ví dụ 0901234567).",
                "Invalid parent phone (8-15 digits expected, e.g. 0901234567).",
                "家长电话无效（需 8-15 位数字，例如 0901234567）。",
                "เบอร์โทรผู้ปกครองไม่ถูกต้อง (ต้องมี 8-15 หลัก เช่น 0901234567)",
                "Telepon orang tua tidak valid (8-15 digit, mis. 0901234567).",
                "Telefon ibu bapa tidak sah (8-15 digit, cth. 0901234567).");
        reg(Key.ERR_PHONE_TAKEN,
                "SĐT đã được dùng làm tài khoản ở trung tâm khác trong hệ thống. Hãy thêm email để phân biệt.",
                "This phone is already used as a login at another center in the system. Add an email to distinguish.",
                "该电话已在系统中其他中心用作登录账号。请添加邮箱以区分。",
                "เบอร์นี้ถูกใช้เป็นบัญชีที่ศูนย์อื่นในระบบแล้ว กรุณาเพิ่มอีเมลเพื่อแยกความแตกต่าง",
                "Telepon ini sudah dipakai sebagai akun di pusat lain dalam sistem. Tambahkan email untuk membedakan.",
                "Telefon ini telah digunakan sebagai akaun di pusat lain dalam sistem. Tambah e-mel untuk membezakan.");
        reg(Key.ERR_CLASS_NOT_FOUND,
                "Không tìm thấy lớp «{0}» trong trung tâm. Kiểm tra lại tên lớp hoặc để trống.",
                "Class «{0}» was not found in this center. Check the class name or leave it blank.",
                "本中心未找到班级「{0}」。请检查班级名称或留空。",
                "ไม่พบห้องเรียน «{0}» ในศูนย์นี้ ตรวจสอบชื่อห้องหรือเว้นว่าง",
                "Kelas «{0}» tidak ditemukan di pusat ini. Periksa nama kelas atau kosongkan.",
                "Kelas «{0}» tidak dijumpai di pusat ini. Semak nama kelas atau biarkan kosong.");
        reg(Key.ERR_CLASS_AMBIGUOUS,
                "Có nhiều lớp cùng tên «{0}» ở các chi nhánh khác nhau. Hãy chọn chi nhánh khi import.",
                "Several classes named «{0}» exist in different branches. Select a branch when importing.",
                "不同分校存在多个同名班级「{0}」。导入时请选择分校。",
                "มีหลายห้องชื่อ «{0}» ในสาขาต่างกัน กรุณาเลือกสาขาเมื่อนำเข้า",
                "Ada beberapa kelas bernama «{0}» di cabang berbeda. Pilih cabang saat impor.",
                "Terdapat beberapa kelas bernama «{0}» di cawangan berbeza. Pilih cawangan semasa import.");
        reg(Key.ERR_SAMPLE_ROW,
                "Đây là dòng VÍ DỤ trong file mẫu — hãy xoá hoặc thay bằng dữ liệu thật.",
                "This is the EXAMPLE row from the template — delete it or replace with real data.",
                "这是模板中的示例行——请删除或替换为真实数据。",
                "นี่คือแถวตัวอย่างจากไฟล์ต้นแบบ — กรุณาลบหรือแทนที่ด้วยข้อมูลจริง",
                "Ini baris CONTOH dari template — hapus atau ganti dengan data asli.",
                "Ini baris CONTOH daripada templat — padam atau gantikan dengan data sebenar.");
        reg(Key.MSG_ENROLL_SUFFIX,
                " + xếp vào lớp «{0}».", " + enrolled in «{0}».", " + 分入班级「{0}」。",
                " + จัดเข้าห้อง «{0}»", " + dimasukkan ke kelas «{0}».", " + dimasukkan ke kelas «{0}».");
        reg(Key.ERR_FILE_TOO_LARGE,
                "File quá lớn (tối đa {0} MB). Hãy tách nhỏ file.",
                "File is too large (max {0} MB). Please split the file.",
                "文件过大（最大 {0} MB）。请拆分文件。",
                "ไฟล์ใหญ่เกินไป (สูงสุด {0} MB) กรุณาแบ่งไฟล์",
                "File terlalu besar (maks {0} MB). Silakan pecah file.",
                "Fail terlalu besar (maks {0} MB). Sila pecahkan fail.");
        reg(Key.ERR_TOO_MANY_ROWS,
                "File có {0} dòng, vượt giới hạn {1} dòng / lần import. Hãy tách nhỏ file.",
                "File has {0} rows, exceeding the limit of {1} rows per import. Please split the file.",
                "文件有 {0} 行，超过每次导入 {1} 行的限制。请拆分文件。",
                "ไฟล์มี {0} แถว เกินขีดจำกัด {1} แถวต่อการนำเข้า กรุณาแบ่งไฟล์",
                "File memiliki {0} baris, melebihi batas {1} baris per impor. Silakan pecah file.",
                "Fail mempunyai {0} baris, melebihi had {1} baris setiap import. Sila pecahkan fail.");
        reg(Key.ERR_STRICT_REJECTED,
                "Chưa ghi gì: còn {0} dòng lỗi. Sửa file (tải «file lỗi đã đánh dấu») hoặc bỏ tick «Chỉ ghi khi 100% hợp lệ».",
                "Nothing was written: {0} rows still have errors. Fix the file (download the «annotated error file») or untick «Only write when 100% valid».",
                "未写入任何数据：仍有 {0} 行错误。请修正文件（下载「已标注错误文件」）或取消勾选「仅在 100% 有效时写入」。",
                "ยังไม่บันทึกอะไร: ยังมี {0} แถวผิดพลาด แก้ไขไฟล์ (ดาวน์โหลด «ไฟล์ที่ทำเครื่องหมายข้อผิดพลาด») หรือเอาเครื่องหมาย «บันทึกเมื่อถูกต้อง 100%» ออก",
                "Belum ada yang ditulis: masih ada {0} baris error. Perbaiki file (unduh «file error bertanda») atau hapus centang «Hanya tulis jika 100% valid».",
                "Tiada apa ditulis: masih ada {0} baris ralat. Baiki fail (muat turun «fail ralat bertanda») atau nyahtanda «Hanya tulis apabila 100% sah».");
        reg(Key.ERR_CLASS_COLUMN_NOT_ALLOWED,
                "Chỉ chủ trường hoặc học vụ được xếp lớp qua import. Hãy xếp lớp qua đơn đăng ký. ({0} dòng có điền lớp.)",
                "Only the center owner or academic staff can assign classes via import. Please assign classes through registration instead. ({0} rows have a class filled in.)",
                "只有校长或教务人员可以通过导入分班。请通过报名分班。（{0} 行填写了班级。）",
                "เฉพาะเจ้าของศูนย์หรือฝ่ายวิชาการเท่านั้นที่จัดชั้นเรียนผ่านการนำเข้าได้ กรุณาจัดชั้นเรียนผ่านใบสมัคร ({0} แถวมีการกรอกชั้นเรียน)",
                "Hanya pemilik pusat atau staf akademik yang dapat menetapkan kelas melalui impor. Silakan tetapkan kelas melalui pendaftaran. ({0} baris memiliki kelas terisi.)",
                "Hanya pemilik pusat atau kakitangan akademik boleh menetapkan kelas melalui import. Sila tetapkan kelas melalui pendaftaran. ({0} baris mempunyai kelas diisi.)");
        reg(Key.ANNOT_RESULT, "Kết quả", "Result", "结果", "ผลลัพธ์", "Hasil", "Keputusan");
        reg(Key.ANNOT_REASON, "Lý do", "Reason", "原因", "เหตุผล", "Alasan", "Sebab");
    }

    /**
     * Lay text dich theo lang. Fallback: bang(lang) → bang(FALLBACK).
     * @param args tham so dien vao template {0},{1}... (rong = tra nguyen van).
     */
    public static String t(String lang, Key key, Object... args) {
        Map<Key, String> table = BY_LANG.getOrDefault(normalize(lang), BY_LANG.get(FALLBACK));
        String tpl = table.get(key);
        if (tpl == null) tpl = BY_LANG.get(FALLBACK).get(key); // an toan neu 1 lang sot key
        return (args == null || args.length == 0) ? tpl : MessageFormat.format(tpl, args);
    }

    /** Chuan hoa lang code → lowercase + chi giu khi thuoc 6 lang ho tro, nguoc lai FALLBACK. */
    private static String normalize(String lang) {
        if (lang == null) return FALLBACK;
        String l = lang.trim().toLowerCase();
        return BY_LANG.containsKey(l) ? l : FALLBACK;
    }
}
