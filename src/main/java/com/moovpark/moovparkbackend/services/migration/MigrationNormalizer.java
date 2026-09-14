package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.models.enums.Gender;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chuẩn hoá giá trị ô từ file nguồn (docs/MIGRATION_SOURCE_FORMATS.md §5). Thuần hàm.
 *
 * <p>Ngày: KHÔNG suy theo country — PSE One (VN) dùng MM/DD/YYYY. Thứ tự do
 * {@link #detectDateOrder} dò trên CẢ cột (giá trị >12 ở vị trí 1 → DMY, ở vị trí 2 → MDY),
 * caller truyền vào {@link #parseDate}.
 */
public final class MigrationNormalizer {
    private MigrationNormalizer() {}

    public enum DateOrder { AUTO, DMY, MDY, YMD }

    /** Bỏ dấu + lowercase + gộp khoảng trắng. Dùng cho header, giới tính, trạng thái. */
    public static String norm(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.replace('đ', 'd').replaceAll("\\s+", " ");
    }

    public static String cleanName(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("\\s+", " ");
    }

    /** "Last, First" (Jackrabbit) → "First Last"; còn lại giữ nguyên. */
    public static String joinName(String first, String last, String full) {
        if (full != null && !full.isBlank()) {
            String f = cleanName(full);
            int comma = f.indexOf(',');
            if (comma > 0 && comma < f.length() - 1) {
                return cleanName(f.substring(comma + 1)) + " " + cleanName(f.substring(0, comma));
            }
            return f;
        }
        return cleanName(((last == null ? "" : last) + " " + (first == null ? "" : first)));
    }

    // ───────────────────────── Ngày ─────────────────────────

    private static final Pattern DMY_LIKE = Pattern.compile("^\\s*(\\d{1,4})[./\\-](\\d{1,2})[./\\-](\\d{1,4})\\s*$");
    private static final List<DateTimeFormatter> ISO = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd"), DateTimeFormatter.ofPattern("yyyy/MM/dd"));

    /**
     * Dò thứ tự ngày của 1 cột. Trả AUTO khi không có bằng chứng (mọi giá trị ≤12 cả 2 vị trí)
     * → caller dùng DMY (thị trường chính) và gắn cảnh báo.
     */
    public static DateOrder detectDateOrder(Iterable<String> values) {
        boolean firstOver12 = false, secondOver12 = false;
        for (String v : values) {
            if (v == null) continue;
            Matcher m = DMY_LIKE.matcher(v);
            if (!m.matches()) continue;
            if (m.group(1).length() == 4) return DateOrder.YMD;
            int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2));
            if (a > 12) firstOver12 = true;
            if (b > 12) secondOver12 = true;
        }
        if (firstOver12 && !secondOver12) return DateOrder.DMY;
        if (secondOver12 && !firstOver12) return DateOrder.MDY;
        return DateOrder.AUTO;
    }

    /** @return empty khi không parse được (caller báo lỗi dòng). Chuỗi rỗng → Optional.empty(), caller tự xử lý "trống". */
    public static Optional<LocalDate> parseDate(String raw, DateOrder order) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        String s = raw.trim();
        // Excel serial (đọc qua DataFormatter đôi khi vẫn ra số khi ô không format ngày).
        if (s.matches("^\\d{5}$")) {
            try {
                return Optional.of(LocalDate.of(1899, 12, 30).plusDays(Long.parseLong(s)));
            } catch (Exception ignored) { /* rơi xuống dưới */ }
        }
        for (DateTimeFormatter f : ISO) {
            try { return Optional.of(LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s, f)); }
            catch (Exception ignored) { /* thử tiếp */ }
        }
        Matcher m = DMY_LIKE.matcher(s);
        if (!m.matches()) return Optional.empty();
        try {
            int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2)), c = Integer.parseInt(m.group(3));
            if (m.group(1).length() == 4) return Optional.of(LocalDate.of(a, b, c));
            int year = c < 100 ? (c < 30 ? 2000 + c : 1900 + c) : c;
            DateOrder eff = order == null || order == DateOrder.AUTO ? DateOrder.DMY : order;
            if (eff == DateOrder.MDY) return Optional.of(LocalDate.of(year, a, b));
            return Optional.of(LocalDate.of(year, b, a));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    // ───────────────────────── Giới tính / trạng thái ─────────────────────────

    private static final Set<String> FEMALE = Set.of("nu", "female", "f", "gai", "girl", "perempuan", "wanita",
            "หญิง", "ญ", "女", "0", "fille", "femenino", "mujer");

    /** Mã số 0/1 theo PSE One (0 = nữ). Không nhận diện được → MALE (giống import cũ). */
    public static Gender parseGender(String raw) {
        return FEMALE.contains(norm(raw)) ? Gender.FEMALE : Gender.MALE;
    }

    /** đang học / nghỉ / bảo lưu + mã 0/1/2 (PSE One: 0 nghỉ, 1 học, 2 bảo lưu). */
    public static String parseStudentStatus(String raw) {
        String n = norm(raw);
        if (n.isEmpty() || n.equals("1")) return StudentStatus.CURRENTLY_STUDYING;
        // "tạm nghỉ"/"bảo lưu"/"tốt nghiệp" phải bắt TRƯỚC "nghỉ" (chuỗi con).
        if (n.equals("2") || n.contains("bao luu") || n.contains("on hold") || n.contains("pause")
                || n.contains("hold") || n.contains("tam")) return StudentStatus.TEMPORARILY_SUSPENDED;
        if (n.contains("tot nghiep") || n.contains("finish") || n.contains("graduat") || n.contains("hoan thanh")) return StudentStatus.FINISH;
        if (n.equals("0") || n.contains("nghi") || n.contains("inactive") || n.contains("withdraw")
                || n.contains("stop") || n.contains("dropped")) return StudentStatus.NO_LONGER_STUDYING;
        if (n.contains("dang hoc") || n.contains("active") || n.contains("studying") || n.contains("enrolled")
                || n.contains("current")) return StudentStatus.CURRENTLY_STUDYING;
        return StudentStatus.CURRENTLY_STUDYING;
    }

    public static LeadStage parseLeadStage(String raw) {
        String n = norm(raw);
        if (n.contains("won") || n.contains("chot") || n.contains("da dang ky") || n.contains("converted")) return LeadStage.WON;
        if (n.contains("lost") || n.contains("mat") || n.contains("tu choi") || n.contains("khong")) return LeadStage.LOST;
        if (n.contains("trial") || n.contains("hoc thu")) return LeadStage.TRIAL;
        if (n.contains("consult") || n.contains("tu van")) return LeadStage.CONSULTED;
        if (n.contains("contact") || n.contains("lien he") || n.contains("goi")) return LeadStage.CONTACTED;
        return LeadStage.NEW;
    }

    // ───────────────────────── Tiền / số ─────────────────────────

    /** "2.400.000", "2,400,000.50", "$120", "1.5tr" → số. Dấu . và , suy theo vị trí cuối. */
    public static Optional<BigDecimal> parseMoney(String raw) {
        if (raw == null) return Optional.empty();
        String s = raw.trim().toLowerCase();
        if (s.isEmpty()) return Optional.empty();
        boolean negative = s.startsWith("-") || s.startsWith("(");
        BigDecimal multiplier = BigDecimal.ONE;
        if (s.endsWith("tr") || s.endsWith("trieu") || s.endsWith("triệu") || s.endsWith("m")) multiplier = BigDecimal.valueOf(1_000_000);
        else if (s.endsWith("k") || s.endsWith("nghin") || s.endsWith("nghìn")) multiplier = BigDecimal.valueOf(1_000);
        String digits = s.replaceAll("[^0-9.,]", "");
        if (digits.isEmpty()) return Optional.empty();
        // Ký tự tách cuối cùng là thập phân nếu sau nó ≤2 chữ số và có cả 2 loại, hoặc chỉ có 1 dấu và sau nó ≤2 số.
        int lastDot = digits.lastIndexOf('.'), lastComma = digits.lastIndexOf(',');
        int last = Math.max(lastDot, lastComma);
        String normalized;
        if (last < 0) {
            normalized = digits;
        } else {
            int tail = digits.length() - last - 1;
            boolean decimal = tail > 0 && tail <= 2 && (lastDot >= 0 && lastComma >= 0 || digits.chars().filter(ch -> ch == '.' || ch == ',').count() == 1);
            if (decimal) {
                normalized = digits.substring(0, last).replaceAll("[.,]", "") + "." + digits.substring(last + 1);
            } else {
                normalized = digits.replaceAll("[.,]", "");
            }
        }
        try {
            BigDecimal v = new BigDecimal(normalized).multiply(multiplier);
            return Optional.of(negative ? v.negate() : v);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    public static Optional<Integer> parseInt(String raw) {
        if (raw == null) return Optional.empty();
        String d = raw.trim().replaceAll("[^0-9-]", "");
        if (d.isEmpty() || d.equals("-")) return Optional.empty();
        try { return Optional.of(Integer.parseInt(d)); } catch (NumberFormatException e) { return Optional.empty(); }
    }

    /** Tách "0901... / 0912..." → [first, rest...]. */
    public static List<String> splitPhones(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return java.util.Arrays.stream(raw.split("[/;,]|\\s{2,}|\\bor\\b|\\bhoặc\\b"))
                .map(String::trim).filter(p -> !p.isEmpty()).toList();
    }

    /** VN: 9 chữ số bắt đầu 3/5/7/8/9 (Excel ép số mất 0 đầu) → thêm 0. Các nước khác trả nguyên. */
    public static String restoreTrunkZero(String phone, String country) {
        if (phone == null) return null;
        String digits = phone.replaceAll("[^0-9+]", "");
        if ((country == null || country.isBlank() || country.equalsIgnoreCase("VN"))
                && digits.length() == 9 && "35789".indexOf(digits.charAt(0)) >= 0) {
            return "0" + digits;
        }
        return phone;
    }
}
