package com.moovpark.moovparkbackend.services.migration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mã kết quả của 1 dòng trong Migration Center. Mỗi dòng ghi {@code code} + {@code params} (không ghi câu chữ):
 * FE dịch ra 8 ngôn ngữ từ code, nên đổi câu chữ không phải đụng dữ liệu đã lưu.
 *
 * <p>WHY vẫn giữ bản tiếng Anh (và tiếng Việt) trong enum?
 * <ul>
 *   <li>{@code migration_rows.message} vẫn được điền bản tiếng Anh: API cũ, bản Excel "kèm lý do lỗi" và log đều
 *       đọc cột này, và nó là câu dự phòng khi FE gặp mã chưa có bản dịch.</li>
 *   <li>File Excel tải về do BE dựng, FE không chen vào được, nên cần câu tiếng Việt ở đây (lang=vi). Ngôn ngữ khác
 *       rơi về tiếng Anh. Mỗi mã phải có CẢ HAI bản — {@code MigrationMessageTest} khoá điều này.</li>
 * </ul>
 *
 * <p>Tham số đặt tên theo {@code {name}}, giống từ điển FE ({@code fmt}). Giá trị người dùng (tên, SĐT…) đi vào
 * params chứ không nối vào câu, để bản dịch đặt chúng ở đúng chỗ của ngôn ngữ đó.
 */
public enum MigrationMessage {

    // ── Giáo viên ──
    TEACHER_EMAIL_REQUIRED("Teacher email is required (teachers sign in by email).",
            "Thiếu email giáo viên (giáo viên đăng nhập bằng email)."),
    TEACHER_NAME_REQUIRED("Teacher name is required.", "Thiếu tên giáo viên."),
    TEACHER_REUSED("Teacher already exists — reused.", "Giáo viên đã có sẵn — dùng lại."),
    EMAIL_TAKEN("Email is already used by another account.", "Email này đã được tài khoản khác sử dụng."),
    TEACHER_NEW("New teacher (credentials emailed).", "Giáo viên mới (thông tin đăng nhập sẽ gửi qua email)."),

    // ── Lớp ──
    CLASS_NAME_REQUIRED("Class name is required.", "Thiếu tên lớp."),
    CLASS_MATCHED_BY_ID("Class matched by old ID.", "Lớp khớp theo mã cũ."),
    CLASS_REUSED("Class already exists — reused.", "Lớp đã có sẵn — dùng lại."),
    CLASS_AMBIGUOUS("Several classes share this name in different branches — choose a branch for the job.",
            "Nhiều lớp trùng tên ở các chi nhánh khác nhau — hãy chọn chi nhánh cho lần chuyển này."),
    CLASS_REPEATED("Class repeated in file.", "Lớp bị lặp trong file."),
    CLASS_TEACHER_NOT_FOUND("Teacher email not found: {email}", "Không tìm thấy giáo viên có email: {email}"),
    CLASS_NEW("New class.", "Lớp mới."),

    // ── Học viên / xếp lớp ──
    STUDENT_NAME_REQUIRED("Student name is required.", "Thiếu tên học viên."),
    STUDENT_DOB_UNREADABLE("Unreadable date of birth: {value}", "Không đọc được ngày sinh: {value}"),
    STUDENT_MATCHED_BY_ID("Student matched by old ID.", "Học viên khớp theo mã cũ."),
    STUDENT_DUPLICATE("Student already exists for this parent (same name + date of birth).",
            "Học viên đã có với phụ huynh này (cùng tên và ngày sinh)."),
    STUDENT_NEW("New student.", "Học viên mới."),
    STUDENT_QUOTA_EXCEEDED("Plan {plan} allows at most {limit} students. This row was skipped — upgrade your plan to import it.",
            "Gói {plan} chỉ cho tối đa {limit} học viên. Dòng này bị bỏ qua — hãy nâng gói để nhập."),
    ENROLLED("Enrolled in class.", "Đã xếp vào lớp."),
    ENROLL_PENDING("Will be enrolled in class.", "Sẽ được xếp vào lớp."),
    ENROLL_EXISTS("Already enrolled.", "Đã học lớp này."),

    // ── Công nợ / buổi còn lại ──
    NEEDS_CLASS("Needs a class column to attach the balance/credits to.", "Cần có cột lớp để gắn công nợ / số buổi."),
    BALANCE_UNREADABLE("Unreadable amount due: {value}", "Không đọc được số tiền còn nợ: {value}"),
    CREDITS_UNREADABLE("Unreadable sessions remaining: {value}", "Không đọc được số buổi còn lại: {value}"),
    BALANCE_OPENING("Opening balance {amount} {currency}", "Số dư đầu kỳ {amount} {currency}"),
    BALANCE_NOTE_ONLY("Zero/negative balance — recorded as note only.", "Số dư bằng 0 hoặc âm — chỉ ghi chú, không tạo khoản nợ."),
    CREDITS_PLANNED("{n} sessions remaining", "Còn {n} buổi sẽ được cấp"),
    CREDITS_ISSUED("{n} sessions issued on MoovPass.", "Đã cấp {n} buổi trên MoovPass."),
    CREDITS_NONE("No sessions remaining — nothing to issue.", "Không còn buổi nào — không cần cấp."),
    CREDITS_NO_PASS("Plan does not include MoovPass — {n} sessions not issued.", "Gói học không có MoovPass — chưa cấp {n} buổi."),

    // ── Phụ huynh ──
    PARENT_PHONE_UNREADABLE("Unreadable parent phone: {value}", "Không đọc được SĐT phụ huynh: {value}"),
    PARENT_EMAIL_INVALID("Invalid parent email: {value}", "Email phụ huynh không hợp lệ: {value}"),
    PARENT_LINKED("Linked to existing parent {existing} (same {by}).", "Đã gắn vào phụ huynh có sẵn {existing} (cùng {by})."),
    PARENT_LINKED_NAME_DIFFERS("Linked to existing parent {existing} (same {by}) - name in file \"{fileName}\" was NOT applied.",
            "Đã gắn vào phụ huynh có sẵn {existing} (cùng {by}) - tên trong file \"{fileName}\" KHÔNG được áp dụng."),
    PARENT_SAME_AS_EARLIER("Same parent as an earlier row.", "Trùng phụ huynh với một dòng phía trên."),
    PARENT_CONTACT_REQUIRED("Parent phone or email is required.", "Thiếu SĐT hoặc email phụ huynh."),
    PARENT_NAME_REQUIRED("Parent name is required to create a new parent.", "Thiếu tên phụ huynh để tạo phụ huynh mới."),
    LOGIN_TAKEN("Login '{username}' is already used by another account in the system.",
            "Tên đăng nhập '{username}' đã được tài khoản khác trong hệ thống sử dụng."),
    PARENT_NEW_CODE("New parent — activation code to print.", "Phụ huynh mới — cần in mã kích hoạt."),
    PARENT_NEW_EMAIL("New parent — activation email sent.", "Phụ huynh mới — sẽ gửi email kích hoạt."),

    // ── Khách hàng tiềm năng ──
    LEAD_NAME_REQUIRED("Lead needs a parent name.", "Khách hàng tiềm năng cần có tên phụ huynh."),
    LEAD_CONTACT_REQUIRED("Lead needs a phone or email.", "Khách hàng tiềm năng cần có SĐT hoặc email."),
    LEAD_DUP_PARENT("Phone already belongs to an enrolled parent.", "SĐT này đã thuộc một phụ huynh đang học."),
    LEAD_DUP_LEAD("Lead with this phone already exists.", "Đã có khách hàng tiềm năng với SĐT này."),
    LEAD_NEW("New lead.", "Khách hàng tiềm năng mới."),

    // ── Chung ──
    UNSUPPORTED_ENTITY("Unsupported entity", "Loại dữ liệu chưa được hỗ trợ"),
    /** Lỗi ngoài dự kiến (ngoại lệ trong lúc ghi). {detail} là thông điệp gốc của hệ thống, giữ nguyên. */
    UNEXPECTED("{detail}", "Lỗi không xác định: {detail}");

    /** 1 kết quả cụ thể: mã + tham số. */
    public record Msg(MigrationMessage code, Map<String, String> params) {}

    private final String en;
    private final String vi;

    MigrationMessage(String en, String vi) {
        this.en = en;
        this.vi = vi;
    }

    /** @param kv cặp tên, giá trị xen kẽ: {@code msg("value", x)}. Giá trị null → chuỗi rỗng. */
    public Msg msg(String... kv) {
        if (kv.length % 2 != 0) throw new IllegalArgumentException("params must be name/value pairs");
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) params.put(kv[i], kv[i + 1] == null ? "" : kv[i + 1]);
        return new Msg(this, params);
    }

    public String english(Map<String, String> params) { return render(en, params, false); }

    public String vietnamese(Map<String, String> params) { return render(vi, params, true); }

    /** Câu theo ngôn ngữ file tải về: "vi" → tiếng Việt, còn lại tiếng Anh. */
    public String text(String lang, Map<String, String> params) {
        return "vi".equalsIgnoreCase(lang) ? vietnamese(params) : english(params);
    }

    /**
     * Trường nhập liệu liên quan tới từng mã lỗi — form "sửa dòng" hiện các trường này trước, kể cả khi file không có cột
     * tương ứng (vd thiếu email nhưng file chỉ có cột SĐT). Mã không lỗi / không gắn với trường nào → rỗng.
     */
    private static final Map<MigrationMessage, java.util.List<String>> FIX_FIELDS = new java.util.EnumMap<>(MigrationMessage.class);

    static {
        FIX_FIELDS.put(TEACHER_EMAIL_REQUIRED, java.util.List.of("teacher.email"));
        FIX_FIELDS.put(TEACHER_NAME_REQUIRED, java.util.List.of("teacher.fullName"));
        FIX_FIELDS.put(EMAIL_TAKEN, java.util.List.of("teacher.email"));
        FIX_FIELDS.put(CLASS_NAME_REQUIRED, java.util.List.of("class.name"));
        FIX_FIELDS.put(CLASS_AMBIGUOUS, java.util.List.of("class.name"));
        FIX_FIELDS.put(CLASS_TEACHER_NOT_FOUND, java.util.List.of("class.teacherEmail"));
        FIX_FIELDS.put(STUDENT_NAME_REQUIRED, java.util.List.of("student.fullName"));
        FIX_FIELDS.put(STUDENT_DOB_UNREADABLE, java.util.List.of("student.dob"));
        FIX_FIELDS.put(BALANCE_UNREADABLE, java.util.List.of("balance.due"));
        FIX_FIELDS.put(CREDITS_UNREADABLE, java.util.List.of("credits.remaining"));
        FIX_FIELDS.put(PARENT_PHONE_UNREADABLE, java.util.List.of("parent.phone"));
        FIX_FIELDS.put(PARENT_EMAIL_INVALID, java.util.List.of("parent.email"));
        FIX_FIELDS.put(PARENT_CONTACT_REQUIRED, java.util.List.of("parent.phone", "parent.email"));
        FIX_FIELDS.put(PARENT_NAME_REQUIRED, java.util.List.of("parent.fullName"));
        FIX_FIELDS.put(LOGIN_TAKEN, java.util.List.of("parent.phone", "parent.email"));
        FIX_FIELDS.put(LEAD_NAME_REQUIRED, java.util.List.of("parent.fullName"));
        FIX_FIELDS.put(LEAD_CONTACT_REQUIRED, java.util.List.of("parent.phone", "parent.email"));
    }

    public java.util.List<String> fixFields() { return FIX_FIELDS.getOrDefault(this, java.util.List.of()); }

    /**
     * Kết quả mà lúc GHI THẬT sẽ làm hệ thống gửi email ngay cho người được tạo: phụ huynh mới có email (email kích hoạt, gửi sau
     * commit — ParentActivationEmailListener) và giáo viên mới (thông tin đăng nhập). FE báo trước số người này ở bước xem trước.
     */
    public static final java.util.Set<MigrationMessage> EMAILING = java.util.EnumSet.of(PARENT_NEW_EMAIL, TEACHER_NEW);

    public static java.util.List<String> emailingCodes() {
        return EMAILING.stream().map(Enum::name).toList();
    }

    /** Từ chỉ cách khớp phụ huynh ({by}) — BE ghi tiếng Anh; bản Việt đổi sang từ tương ứng. */
    private static final Map<String, String> BY_VI = Map.of("phone", "SĐT", "email", "email", "old ID", "mã cũ");

    private static String render(String template, Map<String, String> params, boolean vi) {
        String out = template;
        for (Map.Entry<String, String> e : params.entrySet()) {
            String value = e.getValue();
            if (vi && "by".equals(e.getKey())) value = BY_VI.getOrDefault(value, value);
            out = out.replace("{" + e.getKey() + "}", value);
        }
        // {existing} có thể rỗng (phụ huynh có sẵn không có tên) → dọn khoảng trắng đôi còn lại.
        return out.replaceAll(" {2,}", " ").trim();
    }

    /** Số tham số tên cần có trong template — dùng cho test khoá hợp đồng. */
    public static java.util.Set<String> placeholders(String template) {
        java.util.Set<String> out = new java.util.TreeSet<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{(\\w+)}").matcher(template);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    String englishTemplate() { return en; }

    String vietnameseTemplate() { return vi; }
}
