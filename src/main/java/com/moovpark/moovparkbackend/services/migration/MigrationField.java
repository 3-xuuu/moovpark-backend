package com.moovpark.moovparkbackend.services.migration;

import java.util.Arrays;
import java.util.List;

/**
 * Trường đích MoovOS mà 1 cột nguồn có thể map vào (docs/MIGRATION_SOURCE_FORMATS.md §2, §4).
 *
 * <p>Key dạng "entity.field" là hợp đồng với FE (dropdown map cột) và ai-service (JSON
 * trả về). Synonyms (không dấu, lowercase, khớp CHỨA) = tầng heuristic khi không có mapping
 * nhớ và AI không trả lời. Thứ tự khai báo = thứ tự ưu tiên khi nhiều trường cùng khớp
 * (cột "SĐT phụ huynh" phải ra parent.phone trước khi "phụ huynh" bắt vào parent.fullName).
 */
public enum MigrationField {

    // ── Học viên ──
    STUDENT_EXTERNAL_ID(MigrationEntity.STUDENT, "student.externalId", "Mã HS cũ", "Old student ID",
            "ma hv", "ma hoc vien", "ma hoc sinh", "student id", "student code", "child id", "ma hs"),
    STUDENT_DOB(MigrationEntity.STUDENT, "student.dob", "Ngày sinh HS", "Student date of birth",
            "ngay sinh", "birthday", "birth date", "date of birth", "dob", "nam sinh"),
    STUDENT_GENDER(MigrationEntity.STUDENT, "student.gender", "Giới tính", "Gender",
            "gioi tinh", "gender", "sex"),
    STUDENT_STATUS(MigrationEntity.STUDENT, "student.status", "Trạng thái HS", "Student status",
            "trang thai", "tinh trang", "member status", "status"),
    STUDENT_SCHOOL(MigrationEntity.STUDENT, "student.school", "Trường đang học", "School",
            "truong", "school", "child school"),
    STUDENT_NOTE(MigrationEntity.STUDENT, "student.note", "Ghi chú HS", "Student note",
            "di ung", "allergies", "ghi chu", "note", "notes", "private note"),
    STUDENT_FIRST_NAME(MigrationEntity.STUDENT, "student.firstName", "Tên HS (first name)", "Student first name",
            "first name", "given name"),
    STUDENT_LAST_NAME(MigrationEntity.STUDENT, "student.lastName", "Họ HS (last name)", "Student last name",
            "last name", "surname", "family name"),
    STUDENT_FULL_NAME(MigrationEntity.STUDENT, "student.fullName", "Họ tên học viên", "Student full name",
            "ten hoc vien", "hoc vien", "hoc sinh", "student name", "child name", "ho va ten", "ho ten", "student", "child"),

    // ── Phụ huynh ──
    PARENT_EXTERNAL_ID(MigrationEntity.PARENT, "parent.externalId", "Mã PH/KH cũ", "Old parent/family ID",
            "ma ph", "ma kh", "ma khach hang", "family id", "client id", "account id", "customer id"),
    PARENT_PHONE(MigrationEntity.PARENT, "parent.phone", "SĐT phụ huynh", "Parent phone",
            "sdt", "so dien thoai", "dien thoai", "phone", "mobile", "cell", "zalo", "parent phone", "client phone", "telefon", "telepon"),
    PARENT_EMAIL(MigrationEntity.PARENT, "parent.email", "Email phụ huynh", "Parent email",
            "email", "e-mail", "mail"),
    PARENT_ADDRESS(MigrationEntity.PARENT, "parent.address", "Địa chỉ", "Address",
            "dia chi", "address", "street", "alamat"),
    PARENT_SECONDARY(MigrationEntity.PARENT, "parent.secondaryContact", "Liên hệ phụ (bố/mẹ 2, người đón)", "Secondary contact",
            "secondary", "caregiver", "emergency", "nguoi don", "lien he khac", "sdt bo", "sdt me", "ten bo", "ten me"),
    PARENT_FULL_NAME(MigrationEntity.PARENT, "parent.fullName", "Họ tên phụ huynh", "Parent full name",
            "phu huynh", "parent name", "parent", "guardian", "client name", "contact name", "ten bo me", "ho ten ph", "nguoi giam ho"),

    // ── Lớp / xếp lớp ──
    CLASS_EXTERNAL_ID(MigrationEntity.CLASS, "class.externalId", "Mã lớp cũ", "Old class ID",
            "ma lop", "class id", "class code"),
    CLASS_TEACHER_EMAIL(MigrationEntity.CLASS, "class.teacherEmail", "Email GV chủ nhiệm", "Teacher email",
            "email gv", "email giao vien", "teacher email", "instructor email"),
    CLASS_LEVEL(MigrationEntity.CLASS, "class.level", "Cấp độ / chương trình", "Level / program",
            "cap do", "level", "trinh do", "khoa", "chuong trinh", "program", "course", "skill"),
    CLASS_SCHEDULE(MigrationEntity.CLASS, "class.schedule", "Lịch học (text)", "Schedule (text)",
            "lich hoc", "ca hoc", "schedule", "thu", "days", "time"),
    CLASS_CAPACITY(MigrationEntity.CLASS, "class.capacity", "Sĩ số tối đa", "Capacity",
            "si so", "capacity", "max students"),
    CLASS_SESSIONS(MigrationEntity.CLASS, "class.sessions", "Số buổi / khoá", "Sessions per course",
            "so buoi", "sessions", "number of sessions"),
    CLASS_NAME(MigrationEntity.CLASS, "class.name", "Tên lớp", "Class name",
            "ten lop", "lop hoc", "lop", "class name", "class", "activity", "kelas", "ห้องเรียน"),

    // ── Đăng ký / học phí / gói buổi ──
    ENROLLMENT_START(MigrationEntity.ENROLLMENT, "enrollment.startDate", "Ngày nhập học", "Enrollment start date",
            "ngay nhap hoc", "ngay dang ky", "ngay vao", "enroll date", "start date", "join date", "member state date", "registration date"),
    BALANCE_PAID(MigrationEntity.BALANCE, "balance.paid", "Đã đóng", "Amount paid",
            "da dong", "da thu", "paid", "amount paid", "da thanh toan"),
    BALANCE_DUE(MigrationEntity.BALANCE, "balance.due", "Còn nợ", "Amount due",
            "con lai", "con no", "cong no", "balance due", "outstanding", "amount due", "no", "balance", "hutang"),
    BALANCE_DUE_DATE(MigrationEntity.BALANCE, "balance.dueDate", "Hạn đóng", "Due date",
            "han dong", "due date", "next autopay", "han thanh toan"),
    CREDITS_REMAINING(MigrationEntity.CREDITS, "credits.remaining", "Số buổi còn lại", "Sessions remaining",
            "buoi con lai", "con buoi", "so buoi con", "visits remaining", "sessions remaining", "credits", "remaining"),
    CREDITS_EXPIRY(MigrationEntity.CREDITS, "credits.expiry", "Hạn thẻ / gói", "Credits expiry",
            "han the", "het han", "expiration", "expires", "expiry", "valid until"),

    // ── Giáo viên ──
    TEACHER_EMAIL(MigrationEntity.TEACHER, "teacher.email", "Email giáo viên", "Teacher email",
            "teacher email", "instructor email", "email giao vien"),
    TEACHER_PHONE(MigrationEntity.TEACHER, "teacher.phone", "SĐT giáo viên", "Teacher phone",
            "sdt gv", "sdt giao vien", "teacher phone", "instructor phone"),
    TEACHER_FULL_NAME(MigrationEntity.TEACHER, "teacher.fullName", "Họ tên giáo viên", "Teacher full name",
            "giao vien", "gv", "teacher", "instructor", "coach", "huan luyen vien", "guru"),

    // ── Lead ──
    LEAD_STAGE(MigrationEntity.LEAD, "lead.stage", "Giai đoạn lead", "Lead stage",
            "giai doan", "stage", "pipeline", "tinh trang tu van"),
    LEAD_SOURCE(MigrationEntity.LEAD, "lead.source", "Nguồn lead", "Lead source",
            "nguon", "source", "kenh", "channel"),
    LEAD_OWNER_EMAIL(MigrationEntity.LEAD, "lead.ownerEmail", "Email NV tư vấn", "Owner (staff) email",
            "nhan vien tu van", "sales", "assigned to", "owner", "nguoi phu trach"),
    LEAD_NOTE(MigrationEntity.LEAD, "lead.note", "Ghi chú lead", "Lead note",
            "lead note", "ghi chu tu van", "noi dung tu van"),

    // ── Cơ sở ──
    LOCATION(MigrationEntity.LOCATION, "location", "Cơ sở / chi nhánh", "Location / branch",
            "co so", "chi nhanh", "location", "location code", "idlocations", "branch", "campus", "cabang");

    public final MigrationEntity entity;
    public final String key;
    public final String labelVi;
    public final String labelEn;
    public final List<String> synonyms;

    MigrationField(MigrationEntity entity, String key, String labelVi, String labelEn, String... synonyms) {
        this.entity = entity;
        this.key = key;
        this.labelVi = labelVi;
        this.labelEn = labelEn;
        this.synonyms = Arrays.asList(synonyms);
    }

    public static MigrationField fromKey(String key) {
        if (key == null) return null;
        for (MigrationField f : values()) if (f.key.equals(key)) return f;
        return null;
    }
}
