package com.moovpark.moovparkbackend.utils;

import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog dich cho 2 luong import: CAY HOC THUAT (Chuong trinh/Khoa hoc/Bai hoc) va LOP HOC.
 *
 * WHY gop 2 luong vao 1 catalog?
 *   -> Chung phan lon message cap file (sai duoi, thieu header, khong doc duoc...) va chung
 *      phong cach guide. Tach 2 file se nhan doi ~15 key giong het nhau.
 *   -> Key duoc dat tien to theo luong (H_PROG_*, H_COURSE_*, H_LESSON_*, H_CLASS_*) nen
 *      van grep/soat duoc theo tung luong.
 *
 * WHY tu cuon catalog thay vi Spring MessageSource?
 *   -> Dong bo voi {@link StudentImportI18n}: codebase KHONG dung MessageSource. Giu 1 phong
 *      cach duy nhat: Java constant map, key type-safe qua enum, greppable, khong them ha tang.
 *
 * WHY MessageFormat ({0}) thay vi String.format (%s)?
 *   -> Cho phep dao thu tu tham so theo tung ngon ngu. CANH BAO: template CO tham so PHAI
 *      tranh dau nhay don ('') vi MessageFormat coi '' la ky tu escape — dung «» thay the.
 *
 * RANG BUOC: cac key H_* phai giu DUNG thu tu cot voi mang TEMPLATE_COLS trong service
 *   tuong ung, vi chung vua sinh header vua build reverse-lookup doc lai file.
 */
public final class AcademicImportI18n {

    private AcademicImportI18n() {}

    /**
     * Fallback khi lang khong co bang dich trong catalog nay.
     *
     * <p>WHY "en" chu khong phai "vi"? Catalog nay chi phu 6 ngon ngu dau. Mo them
     * ngon ngu giao dien (fr/es) ma chua kip soan bang dich thi user Phap/Tay Ban Nha
     * nhan tieng Viet — te hon nhieu so voi tieng Anh. Voi 6 ngon ngu cu khong doi gi
     * vi chung deu co bang rieng, khong bao gio roi vao fallback.</p>
     */
    private static final String FALLBACK = "en";

    public enum Key {
        // ── Ten sheet ──
        SHEET_PROGRAMS, SHEET_COURSES, SHEET_LESSONS, SHEET_CLASSES, SHEET_GUIDE,

        // ── Header: sheet Chuong trinh ──
        H_PROG_NAME, H_PROG_DESC,
        // ── Header: sheet Khoa hoc ──
        H_COURSE_PROGRAM, H_COURSE_TITLE, H_COURSE_LEVEL, H_COURSE_TOTAL_LESSONS,
        // ── Header: sheet Bai hoc (3 cot co dinh, cac cot sau la cot hoat dong tu do) ──
        H_LESSON_COURSE, H_LESSON_TITLE, H_LESSON_DESC,
        H_ACT_TIME, H_ACT_ACTIVITY, H_ACT_NOTE,
        // ── Header: sheet Lop hoc ──
        H_CLASS_NAME, H_CLASS_CAPACITY, H_CLASS_SESSIONS, H_CLASS_TEACHER_EMAIL, H_CLASS_NOTE,

        // ── Dong vi du ──
        EX_PROG_NAME, EX_PROG_DESC, EX_COURSE_TITLE, EX_COURSE_LEVEL,
        EX_LESSON_TITLE, EX_LESSON_DESC, EX_ACT_TIME, EX_ACT_ACTIVITY, EX_ACT_NOTE,
        EX_CLASS_NAME, EX_CLASS_NOTE,

        // ── Guide: cay hoc thuat ──
        GUIDE_ACADEMIC_TITLE, GUIDE_A1, GUIDE_A2, GUIDE_A3, GUIDE_A4, GUIDE_A5, GUIDE_A6, GUIDE_A7, GUIDE_A8,
        // ── Guide: lop hoc ──
        GUIDE_CLASS_TITLE, GUIDE_C1, GUIDE_C2, GUIDE_C3, GUIDE_C4, GUIDE_C5,

        // ── Message ket qua tung dong ──
        MSG_CREATE_PROGRAM, MSG_CREATE_COURSE, MSG_CREATE_LESSON, MSG_CREATE_CLASS,
        MSG_LINK_PROGRAM, MSG_LINK_COURSE,
        MSG_LESSON_ACTIVITIES,
        DUP_IN_FILE, DUP_PROGRAM, DUP_COURSE, DUP_LESSON, DUP_CLASS,

        // ── Loi tung dong ──
        ERR_MISSING_PROG_NAME, ERR_MISSING_COURSE_TITLE, ERR_MISSING_COURSE_PROGRAM,
        ERR_MISSING_LESSON_TITLE, ERR_MISSING_LESSON_COURSE, ERR_MISSING_CLASS_NAME,
        ERR_PROGRAM_NOT_FOUND, ERR_COURSE_NOT_FOUND, ERR_COURSE_AMBIGUOUS, ERR_TEACHER_NOT_FOUND,
        ERR_INVALID_NUMBER, ERR_INVALID_CAPACITY,
        ERR_QUOTA_PROGRAM, ERR_QUOTA_CLASS,

        // ── Loi cap file (nem qua BusinessException) ──
        TEMPLATE_BUILD_FAILED, ERR_FILE_REQUIRED, ERR_ONLY_XLSX, ERR_READ_FAIL, ERR_NOT_REAL_XLSX,
        ERR_NO_DATA, ERR_BAD_FORMAT_ACADEMIC, ERR_BAD_FORMAT_CLASS,
        ERR_FILE_TOO_LARGE, ERR_TOO_MANY_ROWS, ERR_STRICT_REJECTED,
        // ── Dot A: dong vi du / file loi danh dau / strict ──
        ERR_SAMPLE_ROW, EX_TABLE_TITLE, GUIDE_STRICT, ANNOT_RESULT, ANNOT_REASON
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

    /** Dang ky 1 key cho ca 6 ngon ngu tren cung 1 dong -> bang dich doc nhu cot, de soat lech. */
    private static void reg(Key k, String vi, String en, String zh, String th, String id, String ms) {
        VI.put(k, vi); EN.put(k, en); ZH.put(k, zh); TH.put(k, th); ID.put(k, id); MS.put(k, ms);
    }

    static {
        // ══════════════════ Ten sheet ══════════════════
        reg(Key.SHEET_PROGRAMS, "Chương trình", "Programs", "课程体系", "หลักสูตร", "Program", "Program");
        reg(Key.SHEET_COURSES,  "Khóa học", "Courses", "课程", "คอร์ส", "Kursus", "Kursus");
        reg(Key.SHEET_LESSONS,  "Bài học", "Lessons", "课节", "บทเรียน", "Pelajaran", "Pelajaran");
        reg(Key.SHEET_CLASSES,  "Lớp học", "Classes", "班级", "ชั้นเรียน", "Kelas", "Kelas");
        reg(Key.SHEET_GUIDE,    "Hướng dẫn", "Guide", "说明", "คำแนะนำ", "Panduan", "Panduan");

        // ══════════════════ Header: Chuong trinh ══════════════════
        reg(Key.H_PROG_NAME,
                "Tên chương trình *", "Program name *", "课程体系名称 *",
                "ชื่อหลักสูตร *", "Nama program *", "Nama program *");
        reg(Key.H_PROG_DESC,
                "Mô tả chương trình", "Program description", "课程体系描述",
                "คำอธิบายหลักสูตร", "Deskripsi program", "Penerangan program");

        // ══════════════════ Header: Khoa hoc ══════════════════
        reg(Key.H_COURSE_PROGRAM,
                "Tên chương trình *", "Program name *", "所属课程体系 *",
                "ชื่อหลักสูตร *", "Nama program *", "Nama program *");
        reg(Key.H_COURSE_TITLE,
                "Tên khóa học *", "Course title *", "课程名称 *",
                "ชื่อคอร์ส *", "Judul kursus *", "Tajuk kursus *");
        reg(Key.H_COURSE_LEVEL,
                "Cấp độ", "Level", "级别", "ระดับ", "Tingkat", "Tahap");
        reg(Key.H_COURSE_TOTAL_LESSONS,
                "Tổng số bài", "Total lessons", "总课节数",
                "จำนวนบทเรียนทั้งหมด", "Total pelajaran", "Jumlah pelajaran");

        // ══════════════════ Header: Bai hoc ══════════════════
        reg(Key.H_LESSON_COURSE,
                "Tên khóa học *", "Course title *", "所属课程 *",
                "ชื่อคอร์ส *", "Judul kursus *", "Tajuk kursus *");
        reg(Key.H_LESSON_TITLE,
                "Tên bài học *", "Lesson title *", "课节名称 *",
                "ชื่อบทเรียน *", "Judul pelajaran *", "Tajuk pelajaran *");
        reg(Key.H_LESSON_DESC,
                "Mô tả bài học", "Lesson description", "课节描述",
                "คำอธิบายบทเรียน", "Deskripsi pelajaran", "Penerangan pelajaran");
        // 3 cot hoat dong mac dinh — user duoc phep doi ten / them cot tuy y.
        reg(Key.H_ACT_TIME,     "Thời lượng", "Time", "时间", "เวลา", "Waktu", "Masa");
        reg(Key.H_ACT_ACTIVITY, "Hoạt động", "Activity", "活动", "กิจกรรม", "Aktivitas", "Aktiviti");
        reg(Key.H_ACT_NOTE,     "Ghi chú", "Note", "备注", "หมายเหตุ", "Catatan", "Nota");

        // ══════════════════ Header: Lop hoc ══════════════════
        reg(Key.H_CLASS_NAME,
                "Tên lớp *", "Class name *", "班级名称 *",
                "ชื่อชั้นเรียน *", "Nama kelas *", "Nama kelas *");
        reg(Key.H_CLASS_CAPACITY,
                "Sĩ số tối đa", "Capacity", "最大人数", "จำนวนสูงสุด", "Kapasitas", "Kapasiti");
        reg(Key.H_CLASS_SESSIONS,
                "Số buổi học", "Number of sessions", "课时数",
                "จำนวนคาบเรียน", "Jumlah sesi", "Bilangan sesi");
        reg(Key.H_CLASS_TEACHER_EMAIL,
                "Email giáo viên chủ nhiệm", "Homeroom teacher email", "班主任邮箱",
                "อีเมลครูประจำชั้น", "Email wali kelas", "E-mel guru kelas");
        reg(Key.H_CLASS_NOTE,
                "Ghi chú", "Note", "备注", "หมายเหตุ", "Catatan", "Nota");

        // ══════════════════ Dong vi du ══════════════════
        reg(Key.EX_PROG_NAME,
                "Tiếng Anh Mầm non", "Preschool English", "幼儿英语",
                "ภาษาอังกฤษอนุบาล", "Bahasa Inggris PAUD", "Bahasa Inggeris Prasekolah");
        reg(Key.EX_PROG_DESC,
                "Chương trình tiếng Anh cho trẻ 3–6 tuổi",
                "English program for children aged 3–6",
                "面向 3–6 岁儿童的英语课程体系",
                "หลักสูตรภาษาอังกฤษสำหรับเด็กอายุ 3–6 ปี",
                "Program bahasa Inggris untuk anak usia 3–6 tahun",
                "Program bahasa Inggeris untuk kanak-kanak 3–6 tahun");
        reg(Key.EX_COURSE_TITLE,
                "Starters 1", "Starters 1", "启蒙一级", "Starters 1", "Starters 1", "Starters 1");
        reg(Key.EX_COURSE_LEVEL,
                "Cơ bản", "Basic", "基础", "พื้นฐาน", "Dasar", "Asas");
        reg(Key.EX_LESSON_TITLE,
                "Bài 1: Chào hỏi", "Lesson 1: Greetings", "第 1 课：问候",
                "บทที่ 1: การทักทาย", "Pelajaran 1: Salam", "Pelajaran 1: Ucapan");
        reg(Key.EX_LESSON_DESC,
                "Làm quen và giới thiệu bản thân", "Getting to know each other", "认识与自我介绍",
                "ทำความรู้จักและแนะนำตัว", "Perkenalan diri", "Perkenalan diri");
        reg(Key.EX_ACT_TIME,     "10 phút", "10 min", "10 分钟", "10 นาที", "10 menit", "10 minit");
        reg(Key.EX_ACT_ACTIVITY,
                "Hát bài chào hỏi", "Sing the greeting song", "唱问候歌",
                "ร้องเพลงทักทาย", "Menyanyikan lagu salam", "Menyanyi lagu ucapan");
        reg(Key.EX_ACT_NOTE,
                "Dùng thẻ hình", "Use flashcards", "使用卡片",
                "ใช้บัตรคำ", "Gunakan kartu gambar", "Guna kad imbas");
        reg(Key.EX_CLASS_NAME,
                "Lớp Mầm A1", "Preschool A1", "幼儿 A1 班",
                "ชั้นอนุบาล A1", "Kelas PAUD A1", "Kelas Prasekolah A1");
        reg(Key.EX_CLASS_NOTE,
                "Học thứ 2 và thứ 4", "Studies on Mon and Wed", "每周一、周三上课",
                "เรียนวันจันทร์และวันพุธ", "Belajar Senin dan Rabu", "Belajar Isnin dan Rabu");

        // ══════════════════ Guide: cay hoc thuat ══════════════════
        reg(Key.GUIDE_ACADEMIC_TITLE,
                "HƯỚNG DẪN IMPORT CHƯƠNG TRÌNH – KHÓA HỌC – BÀI HỌC",
                "PROGRAM – COURSE – LESSON IMPORT GUIDE",
                "课程体系 – 课程 – 课节 批量导入说明",
                "คำแนะนำการนำเข้า หลักสูตร – คอร์ส – บทเรียน",
                "PANDUAN IMPOR PROGRAM – KURSUS – PELAJARAN",
                "PANDUAN IMPORT PROGRAM – KURSUS – PELAJARAN");
        reg(Key.GUIDE_A1,
                "1. File có 3 sheet, hệ thống xử lý theo thứ tự: Chương trình → Khóa học → Bài học.",
                "1. The file has 3 sheets, processed in order: Programs → Courses → Lessons.",
                "1. 文件含 3 个工作表，按顺序处理：课程体系 → 课程 → 课节。",
                "1. ไฟล์มี 3 ชีต ประมวลผลตามลำดับ: หลักสูตร → คอร์ส → บทเรียน",
                "1. File memiliki 3 sheet, diproses berurutan: Program → Kursus → Pelajaran.",
                "1. Fail mempunyai 3 helaian, diproses mengikut urutan: Program → Kursus → Pelajaran.");
        reg(Key.GUIDE_A2,
                "2. Các sheet nối nhau bằng TÊN, không dùng mã số. Sheet Khóa học điền «Tên chương trình»; sheet Bài học điền «Tên khóa học».",
                "2. Sheets are linked by NAME, not by id. On the Courses sheet fill in «Program name»; on the Lessons sheet fill in «Course title».",
                "2. 各表之间通过「名称」关联，不使用编号。课程表填写「所属课程体系」；课节表填写「所属课程」。",
                "2. ชีตเชื่อมกันด้วย «ชื่อ» ไม่ใช่รหัส ในชีตคอร์สให้กรอก «ชื่อหลักสูตร» ในชีตบทเรียนให้กรอก «ชื่อคอร์ส»",
                "2. Antar-sheet dihubungkan lewat NAMA, bukan id. Di sheet Kursus isi «Nama program»; di sheet Pelajaran isi «Judul kursus».",
                "2. Helaian dihubungkan melalui NAMA, bukan id. Pada helaian Kursus isi «Nama program»; pada helaian Pelajaran isi «Tajuk kursus».");
        reg(Key.GUIDE_A3,
                "3. Tên đã tồn tại trong trung tâm sẽ được DÙNG LẠI, không tạo trùng và không ghi đè dữ liệu cũ.",
                "3. A name that already exists in your center is REUSED — nothing is duplicated and existing data is never overwritten.",
                "3. 中心内已存在的名称将被「复用」，不会重复创建，也不会覆盖原有数据。",
                "3. ชื่อที่มีอยู่แล้วในศูนย์จะถูกนำมาใช้ซ้ำ ไม่สร้างซ้ำและไม่เขียนทับข้อมูลเดิม",
                "3. Nama yang sudah ada di pusat akan DIPAKAI ULANG — tidak dibuat ganda dan data lama tidak ditimpa.",
                "3. Nama yang sudah wujud di pusat akan DIGUNA SEMULA — tiada pendua dan data lama tidak ditulis ganti.");
        reg(Key.GUIDE_A4,
                "4. Sheet Bài học: NHIỀU DÒNG cùng «Tên bài học» sẽ gộp thành MỘT bài; mỗi dòng là một hoạt động trong bài.",
                "4. Lessons sheet: MULTIPLE ROWS sharing the same «Lesson title» are merged into ONE lesson; each row becomes one activity inside it.",
                "4. 课节表：多行使用相同「课节名称」会合并为同一课节；每行代表课节内的一个活动。",
                "4. ชีตบทเรียน: หลายแถวที่มี «ชื่อบทเรียน» เดียวกันจะรวมเป็นบทเรียนเดียว แต่ละแถวคือหนึ่งกิจกรรมในบทนั้น",
                "4. Sheet Pelajaran: BEBERAPA BARIS dengan «Judul pelajaran» sama digabung menjadi SATU pelajaran; tiap baris menjadi satu aktivitas.",
                "4. Helaian Pelajaran: BEBERAPA BARIS dengan «Tajuk pelajaran» sama digabung menjadi SATU pelajaran; setiap baris menjadi satu aktiviti.");
        reg(Key.GUIDE_A5,
                "5. Từ cột thứ tư của sheet Bài học trở đi là các cột HOẠT ĐỘNG. Bạn được phép đổi tên hoặc thêm cột — tên cột sẽ thành tiêu đề bảng hoạt động.",
                "5. From the fourth column of the Lessons sheet onward are ACTIVITY columns. You may rename or add columns — the column name becomes the activity table header.",
                "5. 课节表第四列起为「活动」列。您可以重命名或新增列——列名将成为活动表的表头。",
                "5. ตั้งแต่คอลัมน์ที่สี่ของชีตบทเรียนเป็นต้นไปคือคอลัมน์ «กิจกรรม» คุณเปลี่ยนชื่อหรือเพิ่มคอลัมน์ได้ ชื่อคอลัมน์จะกลายเป็นหัวตารางกิจกรรม",
                "5. Mulai kolom keempat sheet Pelajaran adalah kolom AKTIVITAS. Anda boleh mengganti nama atau menambah kolom — nama kolom menjadi header tabel aktivitas.",
                "5. Bermula lajur keempat helaian Pelajaran ialah lajur AKTIVITI. Anda boleh menamakan semula atau menambah lajur — nama lajur menjadi pengepala jadual aktiviti.");
        reg(Key.GUIDE_A6,
                "6. Số lượng chương trình bị giới hạn theo gói dịch vụ. Dòng vượt hạn mức sẽ báo lỗi và bị bỏ qua, các dòng còn lại vẫn import bình thường.",
                "6. The number of programs is capped by your subscription plan. Rows beyond the cap are reported as errors and skipped; the remaining rows still import.",
                "6. 课程体系数量受套餐限制。超出上限的行将报错并跳过，其余行仍正常导入。",
                "6. จำนวนหลักสูตรถูกจำกัดตามแพ็กเกจ แถวที่เกินจะแจ้งข้อผิดพลาดและถูกข้าม ส่วนแถวที่เหลือยังนำเข้าได้ตามปกติ",
                "6. Jumlah program dibatasi paket langganan Anda. Baris yang melebihi batas dilaporkan error dan dilewati; baris lainnya tetap diimpor.",
                "6. Bilangan program dihadkan oleh pakej langganan anda. Baris yang melebihi had dilaporkan ralat dan dilangkau; baris lain tetap diimport.");
        reg(Key.GUIDE_A7,
                "7. KHÔNG xóa hoặc đổi tên dòng tiêu đề (dòng 1) của bất kỳ sheet nào. Nhập dữ liệu từ dòng 2 trở đi.",
                "7. Do NOT delete or rename the header row (row 1) of any sheet. Enter data from row 2 onward.",
                "7. 请勿删除或修改任何工作表的标题行（第 1 行）。请从第 2 行开始填写数据。",
                "7. ห้ามลบหรือแก้ไขแถวหัวตาราง (แถวที่ 1) ของชีตใด ๆ กรอกข้อมูลตั้งแต่แถวที่ 2 เป็นต้นไป",
                "7. JANGAN hapus atau ubah baris header (baris 1) pada sheet mana pun. Isi data mulai baris 2.",
                "7. JANGAN padam atau ubah baris pengepala (baris 1) pada mana-mana helaian. Masukkan data dari baris 2.");
        reg(Key.GUIDE_A8,
                "8. Quy trình: tải file này → điền → upload → XEM TRƯỚC kết quả → bấm Xác nhận import.",
                "8. Flow: download this file → fill in → upload → PREVIEW the result → click Confirm import.",
                "8. 流程：下载此文件 → 填写 → 上传 → 预览结果 → 点击确认导入。",
                "8. ขั้นตอน: ดาวน์โหลดไฟล์นี้ → กรอก → อัปโหลด → ดูตัวอย่างผล → กดยืนยันการนำเข้า",
                "8. Alur: unduh file ini → isi → unggah → PRATINJAU hasil → klik Konfirmasi impor.",
                "8. Aliran: muat turun fail ini → isi → muat naik → PRATONTON hasil → klik Sahkan import.");

        // ══════════════════ Guide: lop hoc ══════════════════
        reg(Key.GUIDE_CLASS_TITLE,
                "HƯỚNG DẪN IMPORT LỚP HỌC", "CLASS IMPORT GUIDE", "班级批量导入说明",
                "คำแนะนำการนำเข้าชั้นเรียน", "PANDUAN IMPOR KELAS", "PANDUAN IMPORT KELAS");
        reg(Key.GUIDE_C1,
                "1. Cột có dấu * là BẮT BUỘC: Tên lớp.",
                "1. Columns marked * are REQUIRED: Class name.",
                "1. 带 * 的列为必填：班级名称。",
                "1. คอลัมน์ที่มี * เป็นข้อมูลบังคับ: ชื่อชั้นเรียน",
                "1. Kolom bertanda * WAJIB diisi: Nama kelas.",
                "1. Lajur bertanda * adalah WAJIB: Nama kelas.");
        reg(Key.GUIDE_C2,
                "2. Giáo viên chủ nhiệm nhận diện theo EMAIL (không theo tên, vì tên rất dễ trùng). Giáo viên phải đã có trong trung tâm.",
                "2. The homeroom teacher is matched by EMAIL (not by name — names collide easily). The teacher must already exist in your center.",
                "2. 班主任按「邮箱」匹配（不按姓名，姓名极易重复）。该教师须已存在于本中心。",
                "2. ครูประจำชั้นจะจับคู่ด้วย «อีเมล» (ไม่ใช่ชื่อ เพราะชื่อซ้ำกันได้ง่าย) ครูต้องมีอยู่ในศูนย์แล้ว",
                "2. Wali kelas dicocokkan lewat EMAIL (bukan nama — nama mudah sama). Guru harus sudah ada di pusat Anda.",
                "2. Guru kelas dipadankan melalui E-MEL (bukan nama — nama mudah bertindih). Guru mesti sudah wujud di pusat anda.");
        reg(Key.GUIDE_C3,
                "3. Bỏ trống email giáo viên nếu chưa phân công — lớp vẫn được tạo, phân công sau trong màn hình Lớp học.",
                "3. Leave the teacher email blank if not assigned yet — the class is still created and can be assigned later on the Classes screen.",
                "3. 若尚未安排班主任，可留空邮箱——班级仍会创建，之后可在「班级」页面安排。",
                "3. หากยังไม่ได้กำหนดครู ให้เว้นอีเมลว่างไว้ — ชั้นเรียนยังถูกสร้างและกำหนดครูภายหลังได้ในหน้าชั้นเรียน",
                "3. Kosongkan email guru jika belum ditugaskan — kelas tetap dibuat dan dapat ditugaskan nanti di layar Kelas.",
                "3. Biarkan e-mel guru kosong jika belum ditugaskan — kelas tetap dicipta dan boleh ditugaskan kemudian di skrin Kelas.");
        reg(Key.GUIDE_C4,
                "4. «Số buổi học» là nguồn cấp MoovPass khi xác nhận đăng ký — nên điền đúng số buổi của khoá.",
                "4. «Number of sessions» drives the MoovPass issued when a registration is confirmed — enter the real session count of the course.",
                "4. 「课时数」决定确认报名时发放的 MoovPass 次数——请填写课程的真实课时数。",
                "4. «จำนวนคาบเรียน» ใช้กำหนด MoovPass เมื่อยืนยันการลงทะเบียน — กรุณากรอกจำนวนคาบจริงของคอร์ส",
                "4. «Jumlah sesi» menentukan MoovPass yang diberikan saat pendaftaran dikonfirmasi — isi jumlah sesi sebenarnya.",
                "4. «Bilangan sesi» menentukan MoovPass yang diberikan apabila pendaftaran disahkan — isi bilangan sesi sebenar.");
        reg(Key.GUIDE_C5,
                "5. Trùng tên lớp trong cùng trung tâm sẽ bị bỏ qua để tránh tạo lớp trùng.",
                "5. A class name that already exists in the same center is skipped, to avoid creating a duplicate class.",
                "5. 同一中心内重名的班级将被跳过，以避免重复创建。",
                "5. ชื่อชั้นเรียนที่ซ้ำภายในศูนย์เดียวกันจะถูกข้าม เพื่อไม่ให้สร้างชั้นเรียนซ้ำ",
                "5. Nama kelas yang sudah ada di pusat yang sama akan dilewati agar tidak membuat kelas ganda.",
                "5. Nama kelas yang sudah wujud di pusat yang sama akan dilangkau bagi mengelak kelas pendua.");

        // ══════════════════ Message ket qua tung dong ══════════════════
        reg(Key.MSG_CREATE_PROGRAM,
                "Tạo chương trình mới.", "Create new program.", "创建新课程体系。",
                "สร้างหลักสูตรใหม่", "Buat program baru.", "Cipta program baharu.");
        reg(Key.MSG_CREATE_COURSE,
                "Tạo khóa học mới.", "Create new course.", "创建新课程。",
                "สร้างคอร์สใหม่", "Buat kursus baru.", "Cipta kursus baharu.");
        // CO tham so {0} = so hoat dong -> khong duoc chua dau nhay don.
        reg(Key.MSG_CREATE_LESSON,
                "Tạo bài học mới ({0} hoạt động).", "Create new lesson ({0} activities).",
                "创建新课节（{0} 个活动）。", "สร้างบทเรียนใหม่ ({0} กิจกรรม)",
                "Buat pelajaran baru ({0} aktivitas).", "Cipta pelajaran baharu ({0} aktiviti).");
        reg(Key.MSG_CREATE_CLASS,
                "Tạo lớp mới.", "Create new class.", "创建新班级。",
                "สร้างชั้นเรียนใหม่", "Buat kelas baru.", "Cipta kelas baharu.");
        reg(Key.MSG_LINK_PROGRAM,
                "Chương trình đã có — dùng lại, không tạo trùng.",
                "Program already exists — reused, not duplicated.",
                "课程体系已存在——复用，不重复创建。",
                "มีหลักสูตรนี้อยู่แล้ว — ใช้ซ้ำ ไม่สร้างซ้ำ",
                "Program sudah ada — dipakai ulang, tidak diduplikasi.",
                "Program sudah wujud — diguna semula, tiada pendua.");
        reg(Key.MSG_LINK_COURSE,
                "Khóa học đã có — dùng lại, không tạo trùng.",
                "Course already exists — reused, not duplicated.",
                "课程已存在——复用，不重复创建。",
                "มีคอร์สนี้อยู่แล้ว — ใช้ซ้ำ ไม่สร้างซ้ำ",
                "Kursus sudah ada — dipakai ulang, tidak diduplikasi.",
                "Kursus sudah wujud — diguna semula, tiada pendua.");
        reg(Key.MSG_LESSON_ACTIVITIES,
                "gộp từ {0} dòng", "merged from {0} rows", "由 {0} 行合并",
                "รวมจาก {0} แถว", "digabung dari {0} baris", "digabung daripada {0} baris");

        reg(Key.DUP_IN_FILE,
                "Trùng — lặp lại trong file.", "Duplicate — repeated in file.",
                "重复——文件内重复。", "ซ้ำ — ซ้ำในไฟล์",
                "Duplikat — berulang dalam file.", "Pendua — berulang dalam fail.");
        reg(Key.DUP_PROGRAM,
                "Trùng tên chương trình trong file.", "Duplicate program name in file.",
                "文件内课程体系名称重复。", "ชื่อหลักสูตรซ้ำในไฟล์",
                "Nama program duplikat dalam file.", "Nama program pendua dalam fail.");
        reg(Key.DUP_COURSE,
                "Trùng tên khóa học trong cùng chương trình.", "Duplicate course title within the same program.",
                "同一课程体系内课程名称重复。", "ชื่อคอร์สซ้ำภายในหลักสูตรเดียวกัน",
                "Judul kursus duplikat dalam program yang sama.", "Tajuk kursus pendua dalam program yang sama.");
        reg(Key.DUP_LESSON,
                "Bài học đã tồn tại trong khóa học này.", "Lesson already exists in this course.",
                "该课程下已存在此课节。", "มีบทเรียนนี้อยู่แล้วในคอร์สนี้",
                "Pelajaran sudah ada di kursus ini.", "Pelajaran sudah wujud dalam kursus ini.");
        reg(Key.DUP_CLASS,
                "Lớp đã tồn tại trong trung tâm.", "Class already exists in this center.",
                "本中心已存在该班级。", "มีชั้นเรียนนี้อยู่แล้วในศูนย์",
                "Kelas sudah ada di pusat ini.", "Kelas sudah wujud di pusat ini.");

        // ══════════════════ Loi tung dong ══════════════════
        reg(Key.ERR_MISSING_PROG_NAME,
                "Thiếu tên chương trình.", "Missing program name.", "缺少课程体系名称。",
                "ไม่มีชื่อหลักสูตร", "Nama program kosong.", "Nama program tiada.");
        reg(Key.ERR_MISSING_COURSE_TITLE,
                "Thiếu tên khóa học.", "Missing course title.", "缺少课程名称。",
                "ไม่มีชื่อคอร์ส", "Judul kursus kosong.", "Tajuk kursus tiada.");
        reg(Key.ERR_MISSING_COURSE_PROGRAM,
                "Thiếu tên chương trình của khóa học.", "Missing the course's program name.",
                "缺少课程所属的课程体系名称。", "ไม่มีชื่อหลักสูตรของคอร์ส",
                "Nama program untuk kursus ini kosong.", "Nama program bagi kursus ini tiada.");
        reg(Key.ERR_MISSING_LESSON_TITLE,
                "Thiếu tên bài học.", "Missing lesson title.", "缺少课节名称。",
                "ไม่มีชื่อบทเรียน", "Judul pelajaran kosong.", "Tajuk pelajaran tiada.");
        reg(Key.ERR_MISSING_LESSON_COURSE,
                "Thiếu tên khóa học của bài học.", "Missing the lesson's course title.",
                "缺少课节所属的课程名称。", "ไม่มีชื่อคอร์สของบทเรียน",
                "Judul kursus untuk pelajaran ini kosong.", "Tajuk kursus bagi pelajaran ini tiada.");
        reg(Key.ERR_MISSING_CLASS_NAME,
                "Thiếu tên lớp.", "Missing class name.", "缺少班级名称。",
                "ไม่มีชื่อชั้นเรียน", "Nama kelas kosong.", "Nama kelas tiada.");
        // CO tham so {0} = ten tham chieu -> tranh dau nhay don, dung «».
        reg(Key.ERR_PROGRAM_NOT_FOUND,
                "Không tìm thấy chương trình «{0}». Hãy thêm nó vào sheet Chương trình hoặc kiểm tra lại chính tả.",
                "Program «{0}» not found. Add it to the Programs sheet or check the spelling.",
                "未找到课程体系「{0}」。请在课程体系表中添加，或检查拼写。",
                "ไม่พบหลักสูตร «{0}» กรุณาเพิ่มในชีตหลักสูตร หรือตรวจสอบการสะกด",
                "Program «{0}» tidak ditemukan. Tambahkan di sheet Program atau periksa ejaannya.",
                "Program «{0}» tidak dijumpai. Tambah pada helaian Program atau semak ejaan.");
        reg(Key.ERR_COURSE_NOT_FOUND,
                "Không tìm thấy khóa học «{0}». Hãy thêm nó vào sheet Khóa học hoặc kiểm tra lại chính tả.",
                "Course «{0}» not found. Add it to the Courses sheet or check the spelling.",
                "未找到课程「{0}」。请在课程表中添加，或检查拼写。",
                "ไม่พบคอร์ส «{0}» กรุณาเพิ่มในชีตคอร์ส หรือตรวจสอบการสะกด",
                "Kursus «{0}» tidak ditemukan. Tambahkan di sheet Kursus atau periksa ejaannya.",
                "Kursus «{0}» tidak dijumpai. Tambah pada helaian Kursus atau semak ejaan.");
        reg(Key.ERR_COURSE_AMBIGUOUS,
                "Có nhiều khóa học cùng tên «{0}» ở các chương trình khác nhau — không xác định được bài học thuộc khóa nào. Hãy đổi tên cho phân biệt.",
                "Several courses share the title «{0}» across different programs — cannot tell which one this lesson belongs to. Please rename them to be distinct.",
                "多个课程体系下存在同名课程「{0}」——无法判断该课节属于哪一个。请重命名以作区分。",
                "มีคอร์สชื่อ «{0}» ซ้ำกันในหลายหลักสูตร — ไม่สามารถระบุได้ว่าบทเรียนนี้อยู่ในคอร์สใด กรุณาเปลี่ยนชื่อให้แตกต่างกัน",
                "Beberapa kursus memakai judul «{0}» di program berbeda — tidak dapat menentukan pelajaran ini milik yang mana. Ganti namanya agar berbeda.",
                "Beberapa kursus berkongsi tajuk «{0}» dalam program berbeza — tidak dapat menentukan pelajaran ini milik yang mana. Sila namakan semula supaya berbeza.");
        reg(Key.ERR_TEACHER_NOT_FOUND,
                "Không tìm thấy giáo viên có email «{0}» trong trung tâm.",
                "No teacher with email «{0}» in this center.",
                "本中心没有邮箱为「{0}」的教师。",
                "ไม่พบครูที่ใช้อีเมล «{0}» ในศูนย์นี้",
                "Tidak ada guru dengan email «{0}» di pusat ini.",
                "Tiada guru dengan e-mel «{0}» di pusat ini.");
        reg(Key.ERR_INVALID_NUMBER,
                "Giá trị số không hợp lệ (phải là số nguyên dương).",
                "Invalid number (must be a positive whole number).",
                "数值无效（必须为正整数）。",
                "ค่าตัวเลขไม่ถูกต้อง (ต้องเป็นจำนวนเต็มบวก)",
                "Angka tidak valid (harus bilangan bulat positif).",
                "Nombor tidak sah (mesti integer positif).");
        reg(Key.ERR_INVALID_CAPACITY,
                "Sĩ số không hợp lệ (số nguyên dương, tối đa 100).",
                "Invalid capacity (positive whole number, max 100).",
                "最大人数无效（正整数，最多 100）。",
                "จำนวนสูงสุดไม่ถูกต้อง (จำนวนเต็มบวก ไม่เกิน 100)",
                "Kapasitas tidak valid (bilangan bulat positif, maks 100).",
                "Kapasiti tidak sah (integer positif, maks 100).");
        // CO tham so {0}=ten goi, {1}=gioi han -> KHONG duoc chua dau nhay don.
        reg(Key.ERR_QUOTA_PROGRAM,
                "Vượt giới hạn chương trình của gói {0} (tối đa {1}). Vui lòng nâng cấp gói.",
                "Exceeds the program limit of the {0} plan (max {1}). Please upgrade your plan.",
                "超出 {0} 套餐的课程体系上限（最多 {1}）。请升级套餐。",
                "เกินจำนวนหลักสูตรสูงสุดของแพ็กเกจ {0} (สูงสุด {1}) กรุณาอัปเกรดแพ็กเกจ",
                "Melebihi batas program paket {0} (maks {1}). Silakan tingkatkan paket Anda.",
                "Melebihi had program pakej {0} (maks {1}). Sila naik taraf pakej anda.");
        reg(Key.ERR_QUOTA_CLASS,
                "Vượt giới hạn lớp học của gói {0} (tối đa {1}). Vui lòng nâng cấp gói.",
                "Exceeds the class limit of the {0} plan (max {1}). Please upgrade your plan.",
                "超出 {0} 套餐的班级上限（最多 {1}）。请升级套餐。",
                "เกินจำนวนชั้นเรียนสูงสุดของแพ็กเกจ {0} (สูงสุด {1}) กรุณาอัปเกรดแพ็กเกจ",
                "Melebihi batas kelas paket {0} (maks {1}). Silakan tingkatkan paket Anda.",
                "Melebihi had kelas pakej {0} (maks {1}). Sila naik taraf pakej anda.");

        // ══════════════════ Loi cap file ══════════════════
        reg(Key.TEMPLATE_BUILD_FAILED,
                "Không thể tạo file mẫu.", "Could not generate the template file.", "无法生成模板文件。",
                "ไม่สามารถสร้างไฟล์ต้นแบบได้", "Tidak dapat membuat file template.", "Tidak dapat menjana fail templat.");
        reg(Key.ERR_FILE_REQUIRED,
                "Vui lòng chọn file Excel để import.", "Please choose an Excel file to import.",
                "请选择要导入的 Excel 文件。", "กรุณาเลือกไฟล์ Excel เพื่อนำเข้า",
                "Silakan pilih file Excel untuk diimpor.", "Sila pilih fail Excel untuk diimport.");
        reg(Key.ERR_ONLY_XLSX,
                "Chỉ chấp nhận file định dạng .xlsx.", "Only .xlsx files are accepted.",
                "仅接受 .xlsx 格式文件。", "รับเฉพาะไฟล์รูปแบบ .xlsx เท่านั้น",
                "Hanya file format .xlsx yang diterima.", "Hanya fail format .xlsx diterima.");
        reg(Key.ERR_READ_FAIL,
                "Không đọc được file Excel. Đảm bảo đúng định dạng .xlsx.",
                "Could not read the Excel file. Ensure it is a valid .xlsx file.",
                "无法读取 Excel 文件。请确保为有效的 .xlsx 格式。",
                "ไม่สามารถอ่านไฟล์ Excel ได้ โปรดตรวจสอบว่าเป็นไฟล์ .xlsx ที่ถูกต้อง",
                "Tidak dapat membaca file Excel. Pastikan format .xlsx valid.",
                "Tidak dapat membaca fail Excel. Pastikan ia fail .xlsx yang sah.");
        // Duoi file la .xlsx nhung RUOT thi khong phai — thuong do doi ten .xls/.csv, hoac
        // export tu cong cu khac. Message phai chi RO cach sua, khong chi bao "loi doc file".
        reg(Key.ERR_NOT_REAL_XLSX,
                "File này không phải Excel .xlsx thật (có thể là .xls hoặc CSV được đổi tên). Hãy mở bằng Excel rồi chọn «Lưu dưới dạng» → «Excel Workbook (.xlsx)», sau đó tải lên lại.",
                "This file is not a real .xlsx workbook (it may be an .xls or CSV that was renamed). Open it in Excel, choose «Save As» → «Excel Workbook (.xlsx)», then upload it again.",
                "此文件不是真正的 .xlsx 工作簿（可能是被重命名的 .xls 或 CSV）。请用 Excel 打开，选择「另存为」→「Excel 工作簿 (.xlsx)」，然后重新上传。",
                "ไฟล์นี้ไม่ใช่ไฟล์ .xlsx จริง (อาจเป็น .xls หรือ CSV ที่ถูกเปลี่ยนชื่อ) กรุณาเปิดด้วย Excel แล้วเลือก «บันทึกเป็น» → «Excel Workbook (.xlsx)» จากนั้นอัปโหลดใหม่",
                "File ini bukan workbook .xlsx asli (mungkin .xls atau CSV yang diganti nama). Buka di Excel, pilih «Save As» → «Excel Workbook (.xlsx)», lalu unggah kembali.",
                "Fail ini bukan buku kerja .xlsx sebenar (mungkin .xls atau CSV yang dinamakan semula). Buka dalam Excel, pilih «Save As» → «Excel Workbook (.xlsx)», kemudian muat naik semula.");
        reg(Key.ERR_NO_DATA,
                "File không có dữ liệu nào (chỉ có tiêu đề).", "File has no data (header only).",
                "文件没有数据（仅有标题行）。", "ไฟล์ไม่มีข้อมูล (มีเฉพาะหัวตาราง)",
                "File tidak memiliki data (hanya header).", "Fail tiada data (pengepala sahaja).");
        reg(Key.ERR_BAD_FORMAT_ACADEMIC,
                "File sai định dạng: không nhận ra sheet Chương trình / Khóa học / Bài học. Hãy dùng file mẫu.",
                "Invalid file format: could not recognize the Programs / Courses / Lessons sheets. Please use the template.",
                "文件格式错误：无法识别「课程体系 / 课程 / 课节」工作表。请使用模板文件。",
                "รูปแบบไฟล์ไม่ถูกต้อง: ไม่พบชีตหลักสูตร / คอร์ส / บทเรียน กรุณาใช้ไฟล์ต้นแบบ",
                "Format file tidak valid: sheet Program / Kursus / Pelajaran tidak dikenali. Gunakan template.",
                "Format fail tidak sah: helaian Program / Kursus / Pelajaran tidak dikenali. Sila guna templat.");
        reg(Key.ERR_BAD_FORMAT_CLASS,
                "File sai định dạng: thiếu cột «Tên lớp». Hãy dùng file mẫu.",
                "Invalid file format: missing the «Class name» column. Please use the template.",
                "文件格式错误：缺少「班级名称」列。请使用模板文件。",
                "รูปแบบไฟล์ไม่ถูกต้อง: ไม่มีคอลัมน์ «ชื่อชั้นเรียน» กรุณาใช้ไฟล์ต้นแบบ",
                "Format file tidak valid: kolom «Nama kelas» tidak ada. Gunakan template.",
                "Format fail tidak sah: lajur «Nama kelas» tiada. Sila guna templat.");
        // ══════════════ Dot A (MIGRATION_CENTER_PLAN): strict / vi du / file loi ══════════════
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
        reg(Key.ERR_SAMPLE_ROW,
                "Đây là dòng VÍ DỤ trong file mẫu — hãy xoá hoặc thay bằng dữ liệu thật.",
                "This is the EXAMPLE row from the template — delete it or replace with real data.",
                "这是模板中的示例行——请删除或替换为真实数据。",
                "นี่คือแถวตัวอย่างจากไฟล์ต้นแบบ — กรุณาลบหรือแทนที่ด้วยข้อมูลจริง",
                "Ini baris CONTOH dari template — hapus atau ganti dengan data asli.",
                "Ini baris CONTOH daripada templat — padam atau gantikan dengan data sebenar.");
        reg(Key.EX_TABLE_TITLE,
                "VÍ DỤ (chỉ để tham khảo — KHÔNG chép sang sheet dữ liệu):",
                "EXAMPLE (reference only — do NOT copy into the data sheets):",
                "示例（仅供参考——请勿复制到数据表）：",
                "ตัวอย่าง (เพื่ออ้างอิงเท่านั้น — ห้ามคัดลอกลงชีตข้อมูล):",
                "CONTOH (hanya referensi — JANGAN salin ke sheet data):",
                "CONTOH (rujukan sahaja — JANGAN salin ke helaian data):");
        reg(Key.GUIDE_STRICT,
                "Mặc định hệ thống CHỈ ghi khi 100% dòng hợp lệ (bỏ tick «Chỉ ghi khi 100% hợp lệ» để bỏ qua dòng lỗi). Tải «file lỗi đã đánh dấu» để sửa nhanh. Tối đa {0} dòng / 1 file.",
                "By default the system writes ONLY when 100% of rows are valid (untick «Only write when 100% valid» to skip error rows). Download the «annotated error file» to fix quickly. Max {0} rows per file.",
                "默认仅在 100% 行有效时写入（取消勾选「仅在 100% 有效时写入」可跳过错误行）。下载「已标注错误文件」快速修正。每个文件最多 {0} 行。",
                "ค่าเริ่มต้นระบบจะบันทึกก็ต่อเมื่อทุกแถวถูกต้อง 100% (เอาเครื่องหมาย «บันทึกเมื่อถูกต้อง 100%» ออกเพื่อข้ามแถวที่ผิด) ดาวน์โหลด «ไฟล์ที่ทำเครื่องหมายข้อผิดพลาด» เพื่อแก้ไขได้เร็ว สูงสุด {0} แถวต่อไฟล์",
                "Secara default sistem HANYA menulis jika 100% baris valid (hapus centang «Hanya tulis jika 100% valid» untuk melewati baris error). Unduh «file error bertanda» untuk memperbaiki cepat. Maks {0} baris per file.",
                "Secara lalai sistem HANYA menulis apabila 100% baris sah (nyahtanda «Hanya tulis apabila 100% sah» untuk melangkau baris ralat). Muat turun «fail ralat bertanda» untuk membaiki dengan cepat. Maksimum {0} baris setiap fail.");
        reg(Key.ANNOT_RESULT, "Kết quả", "Result", "结果", "ผลลัพธ์", "Hasil", "Keputusan");
        reg(Key.ANNOT_REASON, "Lý do", "Reason", "原因", "เหตุผล", "Alasan", "Sebab");
    }

    /**
     * Lay text dich theo lang. Fallback: bang(lang) -> bang(FALLBACK).
     *
     * @param args tham so dien vao template {0},{1}... (rong = tra nguyen van).
     */
    public static String t(String lang, Key key, Object... args) {
        Map<Key, String> table = BY_LANG.getOrDefault(normalizeLang(lang), BY_LANG.get(FALLBACK));
        String tpl = table.get(key);
        if (tpl == null) tpl = BY_LANG.get(FALLBACK).get(key); // an toan neu 1 lang sot key
        return (args == null || args.length == 0) ? tpl : MessageFormat.format(tpl, args);
    }

    /** Chuan hoa lang code -> lowercase + chi giu khi thuoc 6 lang ho tro, nguoc lai FALLBACK. */
    private static String normalizeLang(String lang) {
        if (lang == null) return FALLBACK;
        String l = lang.trim().toLowerCase();
        return BY_LANG.containsKey(l) ? l : FALLBACK;
    }
}
