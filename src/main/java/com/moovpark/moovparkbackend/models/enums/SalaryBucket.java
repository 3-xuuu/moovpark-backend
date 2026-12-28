package com.moovpark.moovparkbackend.models.enums;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Nhóm lương của bộ lọc (param {@code salary}), mỗi nước một bộ mốc bằng tiền của nước đó, không quy đổi. Mốc nằm trong
 * {@code resources/talent/salary-bands.json}: thêm nước chỉ cần thêm một dòng ở đó, web đọc theo catalog.
 * Nhóm giờ gồm cả tin ghi "theo buổi" (quyết định 14/12). {@code max == null} là nhóm "trên X".
 * Mã nhóm Việt Nam giữ nguyên như cũ ({@code m-5-10}, {@code h-100-200}) để link đã chia sẻ không vỡ; nước khác có tiền tố
 * mã nước ({@code sg-m-3000-4000}) nên hai nước dùng chung loại tiền không trùng mã.
 */
public record SalaryBucket(String code, Unit unit, String country, String currency, Long min, Long max) {

    public enum Unit { MONTH, HOUR, NONE }

    public static final SalaryBucket NEGOTIABLE = new SalaryBucket("negotiable", Unit.NONE, null, null, null, null);

    private record Market(String country, String currency, List<Long> month, List<Long> hour) {}

    private record Config(List<Market> markets) {}

    private static final List<SalaryBucket> ALL = load();

    public static List<SalaryBucket> all() {
        return ALL;
    }

    public static SalaryBucket fromCode(String code) {
        for (SalaryBucket b : ALL) if (b.code.equals(code)) return b;
        return null;
    }

    private static List<SalaryBucket> load() {
        try (InputStream in = SalaryBucket.class.getResourceAsStream("/talent/salary-bands.json")) {
            Config config = new ObjectMapper().readValue(in, Config.class);
            List<SalaryBucket> out = new ArrayList<>();
            for (Market m : config.markets()) {
                // Hai giá trị này được ghép thẳng vào SQL nên phải đúng định dạng.
                if (!m.country().matches("[A-Z]{2}") || !m.currency().matches("[A-Z]{3}")) {
                    throw new IllegalStateException("Invalid salary market: " + m.country() + "/" + m.currency());
                }
                add(out, m, Unit.MONTH, m.month());
                add(out, m, Unit.HOUR, m.hour());
            }
            out.add(NEGOTIABLE);
            return List.copyOf(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void add(List<SalaryBucket> out, Market m, Unit unit, List<Long> limits) {
        boolean vnd = "VND".equals(m.currency());
        String prefix = ("VN".equals(m.country()) ? "" : m.country().toLowerCase(Locale.ROOT) + "-") + (unit == Unit.MONTH ? "m-" : "h-");
        long scale = !vnd ? 1 : unit == Unit.MONTH ? 1_000_000 : 1_000;
        long low = 0;
        for (Long high : limits) {
            out.add(new SalaryBucket(prefix + low / scale + "-" + high / scale, unit, m.country(), m.currency(), low, high));
            low = high;
        }
        out.add(new SalaryBucket(prefix + low / scale, unit, m.country(), m.currency(), low, null));
    }

    /** Nhãn luôn ghi đơn vị tiền: người xem từ nước khác không phải đoán. */
    public String label(String lang) {
        boolean vi = "vi".equalsIgnoreCase(lang);
        if (this.unit == Unit.NONE) return vi ? "Thỏa thuận" : "Negotiable";
        boolean vnd = "VND".equals(currency);
        long scale = !vnd ? 1 : unit == Unit.MONTH ? 1_000_000 : 1_000;
        String suffix = !vnd ? "" : unit == Unit.MONTH ? (vi ? " triệu" : "M") : "k";
        NumberFormat number = NumberFormat.getIntegerInstance(vi ? Locale.forLanguageTag("vi") : Locale.ENGLISH);
        String range = max == null ? (vi ? "Trên " : "Over ") + number.format(min / scale)
                : min == 0 ? (vi ? "Dưới " : "Under ") + number.format(max / scale)
                : number.format(min / scale) + "–" + number.format(max / scale);
        String per = unit == Unit.HOUR ? (vi ? "/giờ" : "/hour") : "";
        return range + suffix + " " + currency + per;
    }

    /**
     * Điều kiện SQL (alias bảng {@code jp}) cho tin rơi vào nhóm. Xếp theo mức CAO NHẤT của tin (không ghi thì lấy mức thấp
     * nhất): {@code min nhóm < mức <= max nhóm}. Nhờ vậy lọc "5–10" không ra tin trả trên 10 triệu, và mỗi tin thuộc đúng một
     * nhóm: 8–12 triệu nằm ở "10–15". (Trước đây khoảng giao nhau là khớp, người lọc thấy tin 10–20 triệu trong "5–10".) Chỉ tin
     * không ghi tiền coi là VND, không ghi đơn vị coi là tháng. Giá trị lấy từ file cấu hình đã kiểm định dạng nên ghép chuỗi
     * an toàn (không có đầu vào người dùng). Nhóm thấp nhất nhận cả mức 0.
     */
    public String sql() {
        if (unit == Unit.NONE) {
            return "(jp.salary_negotiable OR (jp.salary_min IS NULL AND jp.salary_max IS NULL))";
        }
        StringBuilder sb = new StringBuilder("(jp.salary_negotiable = FALSE AND COALESCE(NULLIF(UPPER(TRIM(jp.salary_currency)), ''), 'VND') = '")
                .append(currency).append("' AND ");
        sb.append(unit == Unit.MONTH
                ? "COALESCE(jp.salary_unit, 'MONTH') = 'MONTH'"
                : "jp.salary_unit IN ('HOUR', 'SESSION')");
        sb.append(" AND COALESCE(jp.salary_max, jp.salary_min) ").append(min == 0 ? ">= " : "> ").append(min);
        if (max != null) sb.append(" AND COALESCE(jp.salary_max, jp.salary_min) <= ").append(max);
        return sb.append(')').toString();
    }
}
