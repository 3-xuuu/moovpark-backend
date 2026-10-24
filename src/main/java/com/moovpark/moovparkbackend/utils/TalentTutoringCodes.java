package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.GradeLevel;
import com.moovpark.moovparkbackend.models.enums.TutorSubject;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Mã môn, khối, khung giờ của tin tuyển gia sư và hồ sơ gia sư.
 *
 * <p>Lưu trong DB dạng chuỗi mã ngăn cách bằng dấu phẩy (như {@code talent_profiles.skills}).
 * Lọc trong SQL bằng {@code ',' || cột || ',' LIKE '%,MÃ,%'}, nên mã không được chứa dấu phẩy.</p>
 *
 * <p>Khung giờ: {@code <THỨ>_<BUỔI>}, ví dụ {@code MON_MORNING}, {@code SAT_EVENING}.
 * 7 ngày × 3 buổi là đủ để so lịch rảnh với lịch lớp mà không cần giờ chính xác.</p>
 */
public final class TalentTutoringCodes {

    public static final List<String> DAY_PARTS = List.of("MORNING", "AFTERNOON", "EVENING");

    public static final Set<String> SCHEDULE_SLOTS = Arrays.stream(DayOfWeek.values())
            .flatMap(d -> DAY_PARTS.stream().map(p -> d.name().substring(0, 3) + "_" + p))
            .collect(Collectors.toCollection(LinkedHashSet::new));

    /** Toạ độ gia sư làm tròn 2 chữ số thập phân (~1 km) trước khi lưu: đủ cho lọc bán kính, không lộ nhà. */
    private static final double COORDINATE_PRECISION = 100.0;

    private static final double EARTH_RADIUS_KM = 6371.0;

    private TalentTutoringCodes() {}

    /**
     * Môn ngoài danh sách cố định ("Khác"): {@code OTHER:<chữ người dùng gõ>}, giữ nguyên hoa thường và dấu
     * để hiển thị. Không chứa dấu phẩy (dấu phân cách của cột) và không viết hoa như mã.
     */
    public static final String OTHER_SUBJECT_PREFIX = "OTHER:";
    static final int OTHER_SUBJECT_MAX_LENGTH = 40;
    static final int OTHER_SUBJECT_MAX_COUNT = 5;

    public static String subjects(List<String> codes) {
        if (codes == null) return null;
        Set<String> unique = new LinkedHashSet<>();
        Set<String> otherKeys = new LinkedHashSet<>();
        for (String raw : codes) {
            if (raw == null || raw.isBlank()) continue;
            String value = raw.trim();
            if (!value.regionMatches(true, 0, OTHER_SUBJECT_PREFIX, 0, OTHER_SUBJECT_PREFIX.length())) {
                String code = value.toUpperCase();
                try {
                    TutorSubject.valueOf(code);
                } catch (IllegalArgumentException e) {
                    throw new BusinessException("Unknown subject: " + raw);
                }
                unique.add(code);
                continue;
            }
            String text = value.substring(OTHER_SUBJECT_PREFIX.length()).replace(',', ' ').replaceAll("\\s+", " ").trim();
            if (text.isEmpty()) continue;
            if (text.length() > OTHER_SUBJECT_MAX_LENGTH) {
                throw new BusinessException("Other subject must be at most " + OTHER_SUBJECT_MAX_LENGTH + " characters: " + text);
            }
            // "Cờ vua" và "co vua" là một môn: giữ cách viết đầu tiên.
            if (otherKeys.add(matchKey(text))) unique.add(OTHER_SUBJECT_PREFIX + text);
        }
        if (otherKeys.size() > OTHER_SUBJECT_MAX_COUNT) {
            throw new BusinessException("Add at most " + OTHER_SUBJECT_MAX_COUNT + " other subjects.");
        }
        return unique.isEmpty() ? null : String.join(",", unique);
    }

    /** Khoá so khớp: bỏ dấu và hoa thường, để môn tự nhập của tin và của gia sư khớp nhau dù gõ khác kiểu. */
    public static String matchKey(String value) {
        String plain = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D');
        return plain.toLowerCase(java.util.Locale.ROOT);
    }

    public static String gradeLevels(List<String> codes) {
        return join(codes, code -> GradeLevel.valueOf(code), "grade level");
    }

    public static String scheduleSlots(List<String> codes) {
        return join(codes, code -> {
            if (!SCHEDULE_SLOTS.contains(code)) throw new IllegalArgumentException(code);
            return code;
        }, "schedule slot");
    }

    /** NULL hoặc rỗng → danh sách rỗng. */
    public static List<String> split(String stored) {
        if (stored == null || stored.isBlank()) return List.of();
        return List.of(stored.split(","));
    }

    public static Set<String> splitToSet(String stored) {
        return new LinkedHashSet<>(split(stored));
    }

    public static Double roundCoordinate(Double value) {
        return value == null ? null : Math.round(value * COORDINATE_PRECISION) / COORDINATE_PRECISION;
    }

    /** Khoảng cách đường chim bay (haversine), km. */
    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }

    /** Cột mã ngăn cách dấu phẩy có chứa đúng mã {@code code} (không khớp nhầm IELTS với "TS"). */
    public static jakarta.persistence.criteria.Predicate containsCode(jakarta.persistence.criteria.CriteriaBuilder cb,
                                                                      jakarta.persistence.criteria.Expression<String> column,
                                                                      String code) {
        return cb.like(cb.concat(cb.concat(",", column), ","), "%," + code + ",%");
    }

    /** Hai toạ độ phải cùng có hoặc cùng trống, và nằm trong phạm vi hợp lệ. */
    public static void assertCoordinates(Double latitude, Double longitude) {
        if (latitude == null && longitude == null) return;
        if (latitude == null || longitude == null
                || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            throw new BusinessException("Invalid map location.");
        }
    }

    /**
     * Danh sách rỗng → NULL (xoá giá trị). Mã lạ → 400 kèm tên mã, thay vì để
     * {@code valueOf} ném IllegalArgumentException thành 500.
     */
    private static String join(List<String> codes, java.util.function.Function<String, ?> validator, String label) {
        if (codes == null) return null;
        Set<String> unique = new LinkedHashSet<>();
        for (String raw : codes) {
            if (raw == null || raw.isBlank()) continue;
            String code = raw.trim().toUpperCase();
            try {
                validator.apply(code);
            } catch (IllegalArgumentException e) {
                throw new BusinessException("Unknown " + label + ": " + raw);
            }
            unique.add(code);
        }
        return unique.isEmpty() ? null : String.join(",", unique);
    }
}
