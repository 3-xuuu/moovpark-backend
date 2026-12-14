package com.moovpark.moovparkbackend.models.enums;

/**
 * Nhóm lương của bộ lọc (param {@code luong}). Số tiền tính bằng VND: nhóm tháng theo đồng/tháng, nhóm giờ theo đồng/giờ
 * (gồm cả tin ghi "theo buổi", xem quyết định 14/12). {@code max == null} là nhóm "trên X".
 */
public enum SalaryBucket {
    M_0_5("m-0-5", Unit.MONTH, 0L, 5_000_000L, "Dưới 5 triệu", "Under 5M"),
    M_5_10("m-5-10", Unit.MONTH, 5_000_000L, 10_000_000L, "5–10 triệu", "5–10M"),
    M_10_15("m-10-15", Unit.MONTH, 10_000_000L, 15_000_000L, "10–15 triệu", "10–15M"),
    M_15_20("m-15-20", Unit.MONTH, 15_000_000L, 20_000_000L, "15–20 triệu", "15–20M"),
    M_20_30("m-20-30", Unit.MONTH, 20_000_000L, 30_000_000L, "20–30 triệu", "20–30M"),
    M_30("m-30", Unit.MONTH, 30_000_000L, null, "Trên 30 triệu", "Over 30M"),
    H_0_100("h-0-100", Unit.HOUR, 0L, 100_000L, "Dưới 100k/giờ", "Under 100k/hour"),
    H_100_200("h-100-200", Unit.HOUR, 100_000L, 200_000L, "100–200k/giờ", "100–200k/hour"),
    H_200_300("h-200-300", Unit.HOUR, 200_000L, 300_000L, "200–300k/giờ", "200–300k/hour"),
    H_300("h-300", Unit.HOUR, 300_000L, null, "Trên 300k/giờ", "Over 300k/hour"),
    NEGOTIABLE("negotiable", Unit.NONE, null, null, "Thỏa thuận", "Negotiable");

    public enum Unit { MONTH, HOUR, NONE }

    private final String code;
    private final Unit unit;
    private final Long min;
    private final Long max;
    private final String vi;
    private final String en;

    SalaryBucket(String code, Unit unit, Long min, Long max, String vi, String en) {
        this.code = code;
        this.unit = unit;
        this.min = min;
        this.max = max;
        this.vi = vi;
        this.en = en;
    }

    /** Mã dùng trong URL và API (cũng là slug). */
    public String code() {
        return code;
    }

    public Unit unit() {
        return unit;
    }

    public Long min() {
        return min;
    }

    public Long max() {
        return max;
    }

    public String label(String lang) {
        return "vi".equalsIgnoreCase(lang) ? vi : en;
    }

    public static SalaryBucket fromCode(String code) {
        for (SalaryBucket b : values()) if (b.code.equals(code)) return b;
        return null;
    }

    /**
     * Điều kiện SQL (alias bảng {@code jp}) cho tin rơi vào nhóm. Hai khoảng giao nhau tính là khớp:
     * {@code max >= min nhóm AND min <= max nhóm}, nên tin 8–12 triệu hiện ở cả "5–10" và "10–15". Chỉ tin VND; tin không ghi
     * đơn vị coi là tháng. Các hằng số lấy từ enum này nên ghép chuỗi an toàn (không có đầu vào người dùng).
     */
    public String sql() {
        if (this == NEGOTIABLE) {
            return "(jp.salary_negotiable OR (jp.salary_min IS NULL AND jp.salary_max IS NULL))";
        }
        StringBuilder sb = new StringBuilder("(jp.salary_negotiable = FALSE AND COALESCE(jp.salary_currency, 'VND') = 'VND' AND ");
        sb.append(unit == Unit.MONTH
                ? "COALESCE(jp.salary_unit, 'MONTH') = 'MONTH'"
                : "jp.salary_unit IN ('HOUR', 'SESSION')");
        sb.append(" AND COALESCE(jp.salary_max, jp.salary_min) >= ").append(min);
        if (max != null) sb.append(" AND COALESCE(jp.salary_min, jp.salary_max) <= ").append(max);
        return sb.append(')').toString();
    }
}
