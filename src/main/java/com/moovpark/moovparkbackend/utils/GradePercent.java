package com.moovpark.moovparkbackend.utils;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Quy điểm chấm bài (chuỗi tự do) về % — dùng cho luật thưởng theo điểm (W6, docs/WALLET_POINTS_PLAN.md §7.14).
 *
 * <p>Giáo viên nhập chữ theo chuẩn Singapore (A+ → D, chip nhanh của teacher-web) hoặc số: "85", "8.5" (thang 10 khi ≤ 10),
 * "9/10", "45/50", "85%". Chữ lấy MỨC DƯỚI của bậc (A = 93 → luật "từ 90%" nhận A, A+, A-; B+ = 87 thì không). Không đọc
 * được → {@code null}: không thưởng còn hơn thưởng nhầm.</p>
 */
public final class GradePercent {

    private static final Map<String, Integer> LETTERS = Map.ofEntries(
            Map.entry("A+", 97), Map.entry("A", 93), Map.entry("A-", 90),
            Map.entry("B+", 87), Map.entry("B", 83), Map.entry("B-", 80),
            Map.entry("C+", 77), Map.entry("C", 73), Map.entry("C-", 70),
            Map.entry("D+", 67), Map.entry("D", 63), Map.entry("D-", 60),
            Map.entry("E", 50), Map.entry("F", 0));

    private static final Pattern FRACTION = Pattern.compile("^(\\d+(?:[.,]\\d+)?)/(\\d+(?:[.,]\\d+)?)$");
    private static final Pattern PERCENT = Pattern.compile("^(\\d+(?:[.,]\\d+)?)%$");
    private static final Pattern NUMBER = Pattern.compile("^(\\d+(?:[.,]\\d+)?)$");

    private GradePercent() {}

    /** @return 0–100, hoặc {@code null} nếu không hiểu điểm này */
    public static Integer of(String grade) {
        if (grade == null) return null;
        String g = grade.trim().toUpperCase().replace(" ", "");
        if (g.isEmpty()) return null;
        Integer letter = LETTERS.get(g);
        if (letter != null) return letter;
        Matcher m = FRACTION.matcher(g);
        if (m.matches()) {
            double num = parse(m.group(1));
            double den = parse(m.group(2));
            return den <= 0 || num > den ? null : (int) Math.floor(num * 100 / den);
        }
        m = PERCENT.matcher(g);
        if (m.matches()) {
            double v = parse(m.group(1));
            return v > 100 ? null : (int) Math.floor(v);
        }
        m = NUMBER.matcher(g);
        if (m.matches()) {
            double v = parse(m.group(1));
            if (v <= 10) return (int) Math.floor(v * 10);   // thang 10 (VN)
            return v <= 100 ? (int) Math.floor(v) : null;   // thang 100
        }
        return null;
    }

    private static double parse(String s) {
        return Double.parseDouble(s.replace(',', '.'));
    }
}
