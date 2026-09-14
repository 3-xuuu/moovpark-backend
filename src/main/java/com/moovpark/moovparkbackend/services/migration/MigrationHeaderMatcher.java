package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.services.migration.MigrationModels.Mapping;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetMapping;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetProfile;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tầng heuristic map header → {@link MigrationField} bằng từ điển đồng nghĩa
 * (SOURCE_FORMATS §4). Chạy khi không có mapping nhớ; AI (nếu bật) đè lên kết quả này.
 *
 * <p>Quy tắc ưu tiên: duyệt enum theo thứ tự khai báo, header CHỨA synonym → khớp.
 * Synonym dài khớp trước synonym ngắn trong cùng field không cần vì thứ tự field đã xếp
 * cột-phụ-huynh trước cột-chung (giống {@code StudentImportServiceImpl.matchColumn}).
 * Mỗi field chỉ nhận 1 cột / sheet (cột đầu tiên khớp thắng), trừ PARENT_SECONDARY.
 */
public final class MigrationHeaderMatcher {
    private MigrationHeaderMatcher() {}

    /** Header chứa từ khoá của GV/PH đi kèm SĐT/email → quyết định owner. */
    public static MigrationField match(String header) {
        String h = MigrationNormalizer.norm(header);
        if (h.isEmpty()) return null;
        boolean teacherCtx = h.contains("giao vien") || h.contains("teacher") || h.contains("instructor") || h.contains(" gv");
        boolean parentCtx = h.contains("phu huynh") || h.contains("parent") || h.contains("guardian")
                || h.contains("client") || h.contains("khach") || h.contains("customer") || h.contains("family")
                || word(h, "bo") || word(h, "me") || word(h, "ph") || word(h, "cha");
        boolean studentCtx = h.contains("hoc vien") || h.contains("hoc sinh") || h.contains("student") || h.contains("child")
                || word(h, "be") || word(h, "con");
        boolean secondaryCtx = h.contains("secondary") || h.contains("caregiver") || h.contains("emergency")
                || h.contains("nguoi don") || h.contains(" 2") || (word(h, "bo") && word(h, "me"));

        // Các cặp nhập nhằng theo ngữ cảnh — xử lý trước từ điển chung.
        if (h.contains("email") || h.contains("e-mail") || h.contains("mail")) {
            if (teacherCtx) return MigrationField.TEACHER_EMAIL;
            if (h.contains("tu van") || h.contains("sales") || h.contains("owner")) return MigrationField.LEAD_OWNER_EMAIL;
            return MigrationField.PARENT_EMAIL;
        }
        if (h.contains("sdt") || h.contains("dien thoai") || h.contains("phone") || h.contains("mobile") || h.contains("telefon")
                || h.contains("telepon") || h.contains("zalo") || h.contains("cell")) {
            if (teacherCtx) return MigrationField.TEACHER_PHONE;
            if (secondaryCtx) return MigrationField.PARENT_SECONDARY;
            return MigrationField.PARENT_PHONE;
        }
        // "Số buổi CÒN" (credits) phải thắng "Số buổi" (class.sessions) — chuỗi con.
        if ((h.contains("buoi") || h.contains("session") || h.contains("visit") || h.contains("credit"))
                && (h.contains("con") || h.contains("remain") || h.contains("left"))) {
            return MigrationField.CREDITS_REMAINING;
        }
        if (h.contains("ngay sinh") || h.contains("birth") || h.equals("dob") || h.contains("nam sinh")) {
            return MigrationField.STUDENT_DOB;
        }
        if ((h.contains("ho ten") || h.contains("ho va ten") || h.contains("ten") || h.contains("name"))
                && !h.contains("lop") && !h.contains("class") && !h.contains("truong") && !h.contains("school")) {
            if (teacherCtx) return MigrationField.TEACHER_FULL_NAME;
            if (h.contains("first") || h.contains("given")) return MigrationField.STUDENT_FIRST_NAME;
            if (h.contains("last") || h.contains("surname") || h.contains("family")) return MigrationField.STUDENT_LAST_NAME;
            if (parentCtx && secondaryCtx) return MigrationField.PARENT_SECONDARY;
            if (parentCtx) return MigrationField.PARENT_FULL_NAME;
            if (studentCtx || h.equals("ho ten") || h.equals("ho va ten") || h.equals("name") || h.contains("full name")
                    || h.contains("fullname") || h.equals("ten")) {
                return MigrationField.STUDENT_FULL_NAME;
            }
        }
        if ((h.contains("ma") || h.contains(" id") || h.startsWith("id") || h.contains("code"))
                && !h.contains("email") && !h.contains("mail")) {
            if (h.contains("lop") || h.contains("class")) return MigrationField.CLASS_EXTERNAL_ID;
            if (parentCtx || h.contains("kh") || h.contains("family") || h.contains("client") || h.contains("account")
                    || h.contains("customer")) return MigrationField.PARENT_EXTERNAL_ID;
            if (studentCtx || h.contains("hv") || h.contains("hs")) return MigrationField.STUDENT_EXTERNAL_ID;
        }

        for (MigrationField f : MigrationField.values()) {
            for (String syn : f.synonyms) {
                if (h.equals(syn) || h.contains(syn)) return f;
            }
        }
        return null;
    }

    private static boolean word(String h, String w) {
        return (" " + h + " ").contains(" " + w + " ");
    }

    /** Heuristic cho toàn bộ file. Mỗi field 1 cột / sheet (trừ liên hệ phụ). */
    public static Mapping heuristic(List<SheetProfile> profiles) {
        Mapping mapping = new Mapping();
        mapping.origin = "HEURISTIC";
        for (SheetProfile p : profiles) {
            SheetMapping sm = new SheetMapping();
            Set<MigrationField> used = new HashSet<>();
            for (int i = 0; i < p.headers().size(); i++) {
                MigrationField f = match(p.headers().get(i));
                if (f == null) continue;
                if (f != MigrationField.PARENT_SECONDARY && !used.add(f)) continue;
                sm.columns.put(String.valueOf(i), f.key);
                sm.confidence.put(String.valueOf(i), 0.6);
            }
            sm.entity = guessEntity(sm);
            mapping.sheets.put(p.name(), sm);
        }
        return mapping;
    }

    /** Thực thể chính của sheet theo cột đã map. */
    public static String guessEntity(SheetMapping sm) {
        Set<String> keys = new HashSet<>(sm.columns.values());
        keys.addAll(sm.constants.keySet());
        boolean student = keys.contains(MigrationField.STUDENT_FULL_NAME.key)
                || keys.contains(MigrationField.STUDENT_FIRST_NAME.key) || keys.contains(MigrationField.STUDENT_LAST_NAME.key);
        if (student) return MigrationEntity.STUDENT.name();
        if (keys.contains(MigrationField.LEAD_STAGE.key) || keys.contains(MigrationField.LEAD_SOURCE.key)
                || keys.contains(MigrationField.LEAD_NOTE.key)) return MigrationEntity.LEAD.name();
        if (keys.contains(MigrationField.TEACHER_EMAIL.key) || keys.contains(MigrationField.TEACHER_FULL_NAME.key)) {
            return MigrationEntity.TEACHER.name();
        }
        if (keys.contains(MigrationField.CLASS_NAME.key)) return MigrationEntity.CLASS.name();
        if (keys.contains(MigrationField.PARENT_FULL_NAME.key) || keys.contains(MigrationField.PARENT_PHONE.key)) {
            // Chỉ có PH (không HS) → coi là lead/khách hàng (kiểu POS).
            return MigrationEntity.LEAD.name();
        }
        return "AUTO";
    }
}
