package com.moovpark.moovparkbackend.services.talent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bộ lọc rủi ro cho tin tuyển Talent (docs/TALENT_PLAN.md "Duyệt tin lai" + "Quy tắc phí của trung tâm gia sư").
 *
 * <p>Hàm thuần, không chạm DB: nhận nội dung tin, trả danh sách cờ kèm lý do tiếng Việt cho người duyệt. Cờ
 * {@code DUPLICATE_CONTENT} cần tra DB nên do JobPostServiceImpl thêm, dựa trên {@link #contentHash}.</p>
 *
 * <p>Chạy trên văn bản đã bỏ dấu + chữ thường, nên "phí hồ sơ", "phi ho so", "PHÍ HỒ SƠ" khớp như nhau.</p>
 */
public final class JobPostRiskFilter {

    public static final String CONTACT_IN_TEXT = "CONTACT_IN_TEXT";
    public static final String UPFRONT_FEE = "UPFRONT_FEE";
    public static final String SALARY_OUTLIER = "SALARY_OUTLIER";
    public static final String DUPLICATE_CONTENT = "DUPLICATE_CONTENT";
    public static final String BANNED_WORDS = "BANNED_WORDS";

    /** Một cờ: mã máy đọc + lý do cho người duyệt. */
    public record RiskFlag(String code, String reason) {}

    /** Nội dung tin cần quét. Lương/đơn vị/tiền tệ có thể null. */
    public record Content(String title, String description, String requirements, String benefits,
                          Integer salaryMin, Integer salaryMax, SalaryUnit salaryUnit, String salaryCurrency) {}

    // ───────────── Ngưỡng lương bất thường (chọn rộng tay: chỉ bắt mức "quá hời để là thật") ─────────────
    // VND: buổi dạy kèm/gia sư cao cấp hiếm khi quá 1,5tr; giờ dạy IELTS/giáo viên nước ngoài ~500-800k;
    // lương tháng giáo viên/quản lý hiếm khi quá 60-80tr. Ngưỡng đặt trên các mức đó.
    static final long VND_MAX_PER_SESSION = 2_000_000L;
    static final long VND_MAX_PER_HOUR = 1_500_000L;
    static final long VND_MAX_PER_MONTH = 150_000_000L;
    // USD (tin quốc tế): giáo viên bản ngữ ~20-60 USD/giờ, lương tháng hiếm khi quá 8-10k.
    static final long USD_MAX_PER_SESSION = 200L;
    static final long USD_MAX_PER_HOUR = 150L;
    static final long USD_MAX_PER_MONTH = 20_000L;

    /** Mô tả ngắn hơn ngưỡng này (sau chuẩn hoá) không so trùng: "Dạy tiếng Anh" trùng nhau là bình thường. */
    static final int MIN_DUPLICATE_LENGTH = 40;

    // ───────────── Liên hệ trong nội dung ─────────────
    // SĐT VN: 0xxxxxxxxx / +84 / 84, cho phép cách bằng dấu cách, chấm, gạch giữa các số ("090 123 4567",
    // "0901.234.567"). Không đứng sau số/dấu chấm/phẩy để "1.000.000.000" (lương) không bị tưởng là SĐT.
    private static final Pattern PHONE = Pattern.compile(
            "(?<![\\d.,])(?:\\+\\s?84|84|0)[\\s.\\-]?[1-9](?:[\\s.\\-]?\\d){7,9}(?![\\d])");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+");
    private static final Pattern URL = Pattern.compile(
            "(?:https?://|www\\.)\\S+|\\b[a-z0-9-]+\\.(?:com|vn|net|org|info|io|me|ly|link|site|online|xyz)\\b(?:/\\S*)?");
    private static final Pattern SOCIAL = Pattern.compile(
            "\\b(?:zalo|zl|facebook|fb|messenger|telegram|tele|viber|whatsapp|skype|instagram|tiktok)\\b");

    // ───────────── Thu tiền trước khi có lớp ─────────────
    private static final Pattern UPFRONT_TERMS = Pattern.compile(
            "\\b(?:phi ho so|phi dao tao|phi tai lieu|phi dang ky|phi dang ki|phi giu cho|phi giu lop|phi dong phuc"
                    + "|tien coc|dat coc|coc truoc|tien the chan|dong truoc|nop truoc"
                    + "|chuyen khoan truoc|thanh toan truoc|dong phi truoc|nop phi truoc)\\b");
    private static final Pattern CLASS_FEE = Pattern.compile("\\bphi nhan lop\\b");
    private static final Pattern PERCENT = Pattern.compile("\\d+(?:[.,]\\d+)?\\s*(?:%|phan tram)");
    /** "Đóng trước"/cọc ngay trong câu nói về phí nhận lớp làm mất điều kiện "trả sau khi nhận lớp". */
    private static final Pattern UPFRONT_TIMING = Pattern.compile("\\b(?:dong truoc|nop truoc|coc|tra truoc|truoc khi nhan lop)\\b");

    // ───────────── Từ ngữ vi phạm (ngắn, mở rộng dần theo hàng duyệt) ─────────────
    private static final Pattern BANNED = Pattern.compile(
            "\\b(?:viec nhe luong cao|kiem tien online|kiem tien tai nha|kinh doanh da cap|ban hang da cap|mo hinh da cap|ca cuoc|ca do bong da"
                    + "|lo de|casino|sugar baby|dau tu sinh loi|lam giau nhanh|khong can lam van co luong)\\b|18\\+");

    private static final ObjectMapper JSON = new ObjectMapper();

    private JobPostRiskFilter() {}

    /** Quét nội dung; danh sách rỗng = sạch. Mỗi mã cờ xuất hiện tối đa một lần. */
    public static List<RiskFlag> scan(Content content) {
        List<RiskFlag> flags = new ArrayList<>();
        String raw = join(content.title(), content.description(), content.requirements(), content.benefits());
        String text = normalize(raw);

        String contact = firstContact(raw, text);
        if (contact != null) {
            flags.add(new RiskFlag(CONTACT_IN_TEXT,
                    "Tin có thông tin liên hệ ngoài hệ thống (" + contact + "). Ứng viên phải ứng tuyển qua Talent."));
        }
        String fee = upfrontFee(text);
        if (fee != null) {
            flags.add(new RiskFlag(UPFRONT_FEE, fee));
        }
        String salary = salaryOutlier(content);
        if (salary != null) {
            flags.add(new RiskFlag(SALARY_OUTLIER, salary));
        }
        Matcher banned = BANNED.matcher(text);
        if (banned.find()) {
            flags.add(new RiskFlag(BANNED_WORDS, "Tin chứa cụm từ bị cấm: \"" + banned.group() + "\"."));
        }
        return flags;
    }

    /** Cờ đăng lặp — JobPostServiceImpl gọi khi tìm thấy tin khác cùng {@link #contentHash}. */
    public static RiskFlag duplicateFlag() {
        return new RiskFlag(DUPLICATE_CONTENT,
                "Mô tả trùng với một tin khác đang chạy hoặc chờ duyệt trong 30 ngày qua.");
    }

    /**
     * Băm mô tả đã chuẩn hoá (bỏ dấu, chữ thường, chỉ giữ chữ và số). null khi mô tả quá ngắn để so trùng có nghĩa.
     */
    public static String contentHash(String description) {
        if (description == null) return null;
        String compact = normalize(description).replaceAll("[^a-z0-9]", "");
        if (compact.length() < MIN_DUPLICATE_LENGTH) return null;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(compact.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String toJson(List<RiskFlag> flags) {
        try {
            return JSON.writeValueAsString(flags);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static List<RiskFlag> fromJson(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return JSON.readValue(json, new TypeReference<List<RiskFlag>>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    /** Bỏ dấu tiếng Việt (gồm đ→d), chữ thường, gộp khoảng trắng — để so khớp có dấu và không dấu như nhau. */
    static String normalize(String s) {
        if (s == null) return "";
        String noMarks = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return noMarks.replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT).replaceAll("[ \\t]+", " ");
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p != null && !p.isBlank()) sb.append(p).append('\n');
        }
        return sb.toString();
    }

    /** Trả đoạn khớp đầu tiên (để người duyệt thấy ngay), null nếu không có. */
    private static String firstContact(String raw, String text) {
        Matcher m = EMAIL.matcher(raw);
        if (m.find()) return "email " + m.group();
        m = PHONE.matcher(raw);
        if (m.find()) return "số điện thoại " + m.group().trim();
        m = URL.matcher(text);
        if (m.find()) return "đường dẫn " + m.group();
        m = SOCIAL.matcher(text);
        if (m.find()) return "nhắc tới " + m.group();
        return null;
    }

    /**
     * Thu tiền ứng viên TRƯỚC khi có lớp thì gắn cờ. Ngoại lệ duy nhất: "phí nhận lớp" của trung tâm gia sư ghi rõ %
     * và không kèm đóng trước / cọc trong cùng câu (trả sau khi đã nhận lớp và dạy).
     */
    private static String upfrontFee(String text) {
        Matcher m = UPFRONT_TERMS.matcher(text);
        if (m.find()) {
            return "Tin yêu cầu ứng viên trả tiền trước khi có lớp (\"" + m.group() + "\").";
        }
        for (String sentence : text.split("\\n|(?<=[!?;])\\s+|\\.\\s+")) {
            if (!CLASS_FEE.matcher(sentence).find()) continue;
            if (!PERCENT.matcher(sentence).find()) {
                return "\"Phí nhận lớp\" không ghi rõ số % — chỉ cho phép phí theo % trả sau khi đã nhận lớp.";
            }
            if (UPFRONT_TIMING.matcher(sentence).find()) {
                return "\"Phí nhận lớp\" phải trả trước hoặc đặt cọc — chỉ cho phép trả sau khi đã nhận lớp.";
            }
        }
        return null;
    }

    private static String salaryOutlier(Content c) {
        Integer top = c.salaryMax() != null ? c.salaryMax() : c.salaryMin();
        if (top == null) return null;
        String currency = c.salaryCurrency() == null || c.salaryCurrency().isBlank()
                ? "VND" : c.salaryCurrency().trim().toUpperCase(Locale.ROOT);
        // Tin cũ không ghi đơn vị: coi là lương tháng (cách hiểu rộng nhất, ít báo nhầm nhất).
        SalaryUnit unit = c.salaryUnit() == null ? SalaryUnit.MONTH : c.salaryUnit();
        Long limit = switch (currency) {
            case "VND" -> switch (unit) {
                case SESSION -> VND_MAX_PER_SESSION;
                case HOUR -> VND_MAX_PER_HOUR;
                case MONTH -> VND_MAX_PER_MONTH;
            };
            case "USD" -> switch (unit) {
                case SESSION -> USD_MAX_PER_SESSION;
                case HOUR -> USD_MAX_PER_HOUR;
                case MONTH -> USD_MAX_PER_MONTH;
            };
            default -> null; // Tiền tệ khác chưa có ngưỡng: không đoán.
        };
        if (limit == null || top <= limit) return null;
        return "Mức lương " + top + " " + currency + "/" + unit + " cao bất thường (ngưỡng " + limit + ").";
    }
}
