package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.RiskFlag;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bộ lọc rủi ro cho lớp phụ huynh đăng công khai (docs/TALENT_PLAN.md Phase 2c). Dùng lại {@link JobPostRiskFilter} cho phần
 * chữ (liên hệ trong ghi chú / tên, từ cấm, thu tiền trước) và cùng cách chuẩn hoá; phần học phí có ngưỡng riêng vì đây là học
 * phí phụ huynh trả, không phải lương: quá cao hay quá thấp đều bất thường.
 *
 * <p>Hàm thuần, không chạm DB. Cờ {@code DUPLICATE_CONTENT} cần tra DB nên do {@code TalentClassService} thêm.</p>
 */
public final class TalentClassRiskFilter {

    /** Học phí cao hoặc thấp bất thường (khác cờ SALARY_OUTLIER của tin tuyển). */
    public static final String ABSURD_FEE = "ABSURD_FEE";

    /** Dưới các mức này không ai dạy thật: nhiều khả năng gõ nhầm hoặc đăng để phá. */
    static final long VND_MIN_PER_SESSION = 20_000L;
    static final long VND_MIN_PER_HOUR = 20_000L;
    static final long VND_MIN_PER_MONTH = 100_000L;
    static final long USD_MIN_PER_SESSION = 1L;
    static final long USD_MIN_PER_HOUR = 1L;
    static final long USD_MIN_PER_MONTH = 5L;

    private TalentClassRiskFilter() {}

    public record Content(String parentName, String note, int feeAmount, SalaryUnit feeUnit, String feeCurrency) {}

    /** Danh sách rỗng = sạch. Mỗi mã cờ xuất hiện tối đa một lần. */
    public static List<RiskFlag> scan(Content c) {
        List<RiskFlag> flags = new ArrayList<>();
        // Tên cũng quét: "Chị 0901234567" là cách quen thuộc để nhét SĐT qua ô tên.
        for (RiskFlag f : JobPostRiskFilter.scan(new JobPostRiskFilter.Content(
                c.parentName(), c.note(), null, null, null, null, null, null))) {
            flags.add(f);
        }
        String fee = absurdFee(c);
        if (fee != null) flags.add(new RiskFlag(ABSURD_FEE, fee));
        return flags;
    }

    private static String absurdFee(Content c) {
        String currency = c.feeCurrency() == null ? "VND" : c.feeCurrency().trim().toUpperCase(Locale.ROOT);
        // Trần: dùng đúng ngưỡng "quá hời" của tin tuyển (cùng đơn vị buổi / giờ / tháng).
        var high = JobPostRiskFilter.scan(new JobPostRiskFilter.Content(null, null, null, null,
                null, c.feeAmount(), c.feeUnit(), currency));
        if (!high.isEmpty()) {
            return "Học phí mong muốn " + c.feeAmount() + " " + currency + "/" + c.feeUnit() + " cao bất thường.";
        }
        Long min = switch (currency) {
            case "VND" -> switch (c.feeUnit()) {
                case SESSION -> VND_MIN_PER_SESSION;
                case HOUR -> VND_MIN_PER_HOUR;
                case MONTH -> VND_MIN_PER_MONTH;
            };
            case "USD" -> switch (c.feeUnit()) {
                case SESSION -> USD_MIN_PER_SESSION;
                case HOUR -> USD_MIN_PER_HOUR;
                case MONTH -> USD_MIN_PER_MONTH;
            };
            default -> null;
        };
        if (min != null && c.feeAmount() < min) {
            return "Học phí mong muốn " + c.feeAmount() + " " + currency + "/" + c.feeUnit() + " thấp bất thường (ngưỡng " + min + ").";
        }
        return null;
    }
}
