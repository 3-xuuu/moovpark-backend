package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.models.AiAddonSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.AiAddonSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PlanLimitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Resolve hạn mức credit Moov AI của 1 root — nguồn sự thật cho `/profile` mà
 * ai-service đọc mỗi lượt chat.
 *
 * <p>Thay cho hardcode {@code aiEnabled=true, aiMonthlyTurns=-1} tồn tại từ Phase 1
 * (AI_SERVICE_PLAN §14 câu 6), thứ đang khiến MỌI tenant dùng Moov AI không giới hạn
 * và không tính tiền.</p>
 *
 * <h3>Chỉ nói ĐƯỢC CẤP, không nói ĐÃ TIÊU</h3>
 * Số đã tiêu nằm ở {@code ai_credit_events} trong DB của ai-service. Cố ý tách: reserve
 * /commit nằm trên đường nóng mỗi lượt chat, để cùng DB với ai-service thì atomic trong
 * 1 transaction, thay vì 2 round-trip mạng và một giao dịch phân tán có thể treo giữa
 * chừng. Xem migration V20260916_01 phần "PHÂN CÔNG DỮ LIỆU".
 *
 * <h3>FAIL-CLOSED — ngược với {@link PlanQuotaValidator} ngay bên cạnh</h3>
 * {@code PlanQuotaValidator} fail-OPEN khi thiếu row {@code plan_limits}: thiếu config
 * không được làm tê liệt luồng tạo mới. Ở đây thì ngược lại, và đó là chủ ý — chính
 * class đó đã ghi rõ ngoại lệ "khác payment: fail-closed". Credit là chi phí biến đổi
 * theo từng lượt: thiếu config mà fail-open nghĩa là phát AI miễn phí vô hạn, im lặng,
 * và không ai phát hiện cho tới lúc đối soát doanh thu. Mất tính năng thì khách kêu
 * ngay; mất tiền thì không ai kêu cả.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AiCreditEntitlementResolver {

    /** Quy ước cột {@code plan_limits.ai_monthly_credits}: -1 = không giới hạn. */
    public static final int UNLIMITED = -1;

    private final PlanLimitRepository planLimitRepository;
    private final AiAddonSubscriptionRepository addonRepository;

    /**
     * Hạn mức credit/tháng của ví root.
     *
     * @param root tenant gốc (CENTER/COMPLEX) — caller phải resolve lên root trước.
     * @return {@link #UNLIMITED} hoặc số credit >= 0. 0 = AI tắt với tenant này.
     */
    public int monthlyCreditsFor(Partner root) {
        return monthlyCreditsFor(root, LocalDate.now());
    }

    /** Bản nhận {@code today} tường minh — để test hạn add-on không phụ thuộc đồng hồ máy. */
    public int monthlyCreditsFor(Partner root, LocalDate today) {
        int bundled = bundledCreditsFor(root);
        if (bundled == UNLIMITED) return UNLIMITED;

        int addon = addonRepository.findByRootPartnerId(root.getId())
                .filter(a -> a.isActiveOn(today))
                .map(AiAddonSubscription::getMonthlyCredits)
                .orElse(0);

        // CỘNG THÊM, không thay thế: khách mua add-on vẫn giữ phần gồm sẵn trong gói.
        // Thay thế sẽ khiến người mua bậc rẻ nhất bị TỤT hạn mức so với lúc chưa mua.
        return bundled + addon;
    }

    /**
     * Mốc bắt đầu kỳ credit hiện tại. Trial là bucket một lần nên đếm từ ngày bắt đầu
     * trial; các gói trả phí và add-on vẫn reset vào đầu tháng.
     */
    public LocalDate creditPeriodStartFor(Partner root, LocalDate today) {
        PlanType plan = PlanType.fromDisplayName(root.getPlanName());
        if (plan == PlanType.TRIAL) {
            LocalDateTime started = root.getTrialStartDate();
            // Dữ liệu legacy có thể thiếu trial_start_date. Fail-safe: dùng ngày tạo nếu có,
            // cuối cùng mới dùng today; tuyệt đối không quay về đầu tháng và cấp lại định kỳ.
            if (started != null) return started.toLocalDate();
            if (root.getCreatedAt() != null) return root.getCreatedAt().toLocalDate();
            return today;
        }
        return today.withDayOfMonth(1);
    }

    /** Có được dùng Moov AI không — suy ra từ hạn mức, không phải cờ riêng. */
    public boolean aiEnabledFor(Partner root) {
        int credits = monthlyCreditsFor(root);
        return credits == UNLIMITED || credits > 0;
    }

    /**
     * Phần gồm sẵn theo gói. FAIL-CLOSED khi thiếu config (xem javadoc class).
     *
     * <p>Tra cứu bằng {@link PlanType#code()} chứ KHÔNG phải {@code name()}: code trong
     * DB của gói Hyper là {@code HYPER_LICENSING} trong khi hằng enum là
     * {@code HYPER_LICENSE}. Dùng {@code name()} ở đây sẽ luôn trượt row và rơi thẳng
     * vào nhánh fail-closed dưới đây — tức Hyper mất sạch credit.</p>
     */
    private int bundledCreditsFor(Partner root) {
        PlanType plan = PlanType.fromDisplayName(root.getPlanName());
        PlanLimit limit = planLimitRepository.findByPlanCode(plan.code()).orElse(null);
        if (limit == null) {
            log.warn("plan_limits thiếu row cho gói {} (root {}) — cấp 0 credit AI (fail-closed)",
                    plan.code(), root.getId());
            return 0;
        }
        Integer credits = limit.getAiMonthlyCredits();
        return credits == null ? 0 : credits;
    }
}
