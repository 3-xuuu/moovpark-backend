package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.enums.GradeLevel;
import com.moovpark.moovparkbackend.models.enums.TutorSubject;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Tên tiếng Việt của môn / khối cho slug, tin nháp và email (web tự dịch theo mã). */
final class TalentClassLabels {

    private static final Map<TutorSubject, String> SUBJECTS = Map.ofEntries(
            Map.entry(TutorSubject.MATH, "Toán"), Map.entry(TutorSubject.LITERATURE, "Ngữ văn"),
            Map.entry(TutorSubject.ENGLISH, "Tiếng Anh"), Map.entry(TutorSubject.IELTS, "IELTS"),
            Map.entry(TutorSubject.TOEIC, "TOEIC"), Map.entry(TutorSubject.SAT, "SAT"),
            Map.entry(TutorSubject.PHYSICS, "Vật lý"), Map.entry(TutorSubject.CHEMISTRY, "Hóa học"),
            Map.entry(TutorSubject.BIOLOGY, "Sinh học"), Map.entry(TutorSubject.HISTORY, "Lịch sử"),
            Map.entry(TutorSubject.GEOGRAPHY, "Địa lý"), Map.entry(TutorSubject.INFORMATICS, "Tin học"),
            Map.entry(TutorSubject.CODING, "Lập trình"), Map.entry(TutorSubject.CHINESE, "Tiếng Trung"),
            Map.entry(TutorSubject.JAPANESE, "Tiếng Nhật"), Map.entry(TutorSubject.KOREAN, "Tiếng Hàn"),
            Map.entry(TutorSubject.FRENCH, "Tiếng Pháp"), Map.entry(TutorSubject.MUSIC, "Âm nhạc"),
            Map.entry(TutorSubject.ART, "Mỹ thuật"), Map.entry(TutorSubject.SOFT_SKILLS, "Kỹ năng mềm"));

    private static final Map<GradeLevel, String> GRADES = Map.of(
            GradeLevel.PRESCHOOL, "Mầm non", GradeLevel.PRIMARY, "Tiểu học",
            GradeLevel.LOWER_SECONDARY, "THCS", GradeLevel.UPPER_SECONDARY, "THPT",
            GradeLevel.UNIVERSITY, "Đại học", GradeLevel.ADULT, "Người lớn");

    private TalentClassLabels() {}

    static String subject(String code) {
        if (code == null) return "";
        if (code.startsWith(TalentTutoringCodes.OTHER_SUBJECT_PREFIX)) return code.substring(TalentTutoringCodes.OTHER_SUBJECT_PREFIX.length());
        try {
            return SUBJECTS.getOrDefault(TutorSubject.valueOf(code), code);
        } catch (IllegalArgumentException e) {
            return code;
        }
    }

    static String grades(String stored) {
        return TalentTutoringCodes.split(stored).stream().map(c -> {
            try {
                return GRADES.getOrDefault(GradeLevel.valueOf(c), c);
            } catch (IllegalArgumentException e) {
                return c;
            }
        }).collect(Collectors.joining(", "));
    }

    /** "Quận 1, Hồ Chí Minh" hoặc "Online". Chỉ tới cấp quận, không bao giờ có địa chỉ chính xác. */
    static String area(TalentClass c) {
        List<String> parts = new java.util.ArrayList<>();
        if (c.getDistrict() != null && !c.getDistrict().isBlank()) parts.add(c.getDistrict());
        if (c.getProvince() != null && !c.getProvince().isBlank()) parts.add(c.getProvince());
        String place = String.join(", ", parts);
        if (c.isOnline()) return place.isEmpty() ? "Online" : place + " / Online";
        return place;
    }
}
