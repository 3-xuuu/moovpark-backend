package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.TuitionPlan;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

/**
 * Giá một buổi khi nạp thêm buổi vào thẻ (A3-02).
 *
 * <p>WHY: trước đây mọi lần nạp dùng một giá thẻ buổi học chung của cả trung tâm
 * ({@code CenterKeyConfig.pricePerSession}). Trung tâm có lớp 150.000đ/buổi và lớp 300.000đ/buổi chỉ đặt được
 * một giá, nên một trong hai bên bị thu sai. Giá đúng là giá/buổi của gói học phí gắn với lớp; giá chung chỉ là
 * phương án dự phòng khi lớp không có gói nào.</p>
 *
 * <p>Gói được chọn theo thứ tự: gói của phiếu học phí đã thanh toán gần nhất của học viên ở lớp đó (phụ huynh
 * đã mua theo gói nào thì nạp thêm theo gói ấy), rồi đến gói đang hiệu lực có mã nhỏ nhất của lớp (ổn định,
 * không đổi khi thứ tự truy vấn đổi).</p>
 */
@Component
@RequiredArgsConstructor
public class SessionPriceResolver {

    private final ClassTuitionPlanRepository classTuitionPlanRepository;
    private final TuitionChargeRepository tuitionChargeRepository;
    private final ClassRepository classRepository;

    /**
     * @param centerPrice giá thẻ buổi học chung của trung tâm (có thể null)
     * @return giá/buổi của gói học phí gắn với lớp của thẻ; {@code centerPrice} khi thẻ chưa gắn lớp hoặc lớp không
     *         có gói tính được giá/buổi
     */
    @Transactional(readOnly = true)
    public BigDecimal unitPriceFor(MoovPassKey key, BigDecimal centerPrice) {
        if (key == null || key.getClassId() == null) return centerPrice;

        List<ClassTuitionPlan> plans = classTuitionPlanRepository.findActiveByClassId(key.getClassId());
        if (plans.isEmpty()) return centerPrice;

        Integer boughtPlanId = key.getStudentId() == null ? null
                : tuitionChargeRepository
                        .findFirstByStudentIdAndClassIdAndStatusAndTuitionPlanIdIsNotNullOrderByPaidAtDesc(
                                key.getStudentId(), key.getClassId(), TuitionChargeStatus.PAID)
                        .map(c -> c.getTuitionPlanId())
                        .orElse(null);

        ClassTuitionPlan chosen = plans.stream()
                .filter(p -> boughtPlanId != null && p.getTuitionPlanId() == boughtPlanId)
                .findFirst()
                .orElseGet(() -> plans.stream()
                        .min(Comparator.comparingInt(ClassTuitionPlan::getTuitionPlanId)).orElseThrow());

        BigDecimal unit = unitPriceOf(chosen);
        return unit != null && unit.signum() > 0 ? unit : centerPrice;
    }

    private BigDecimal unitPriceOf(ClassTuitionPlan link) {
        TuitionPlan plan = link.getTuitionPlan();
        if (plan == null) return null;
        if (plan.getChargeType() == TuitionChargeType.PER_SESSION && link.getPriceOverride() == null) {
            return plan.getPricePerSession();
        }
        // Gói trọn gói hoặc giá ghi đè của lớp là giá cả gói → chia cho số buổi của gói.
        BigDecimal total = link.getPriceOverride() != null ? link.getPriceOverride() : plan.getPrice();
        Integer sessions = plan.getSessions() != null ? plan.getSessions()
                : classRepository.findById(link.getClassId()).map(c -> c.getNumberOfSessions()).orElse(null);
        if (total == null || sessions == null || sessions <= 0) return null;
        return total.divide(BigDecimal.valueOf(sessions), 2, RoundingMode.HALF_UP);
    }
}
