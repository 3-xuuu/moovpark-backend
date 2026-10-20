package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.ClassMode;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Học phí theo buổi còn lại cho học viên vào giữa khoá COHORT (A2-02/Q3).
 *
 * <p>WHY: trước đây vào giữa khoá vẫn thu đủ giá và phát đủ số buổi; khoá kết thúc trước khi dùng hết thẻ, số buổi dư
 * rơi vào luật buổi dư. Muốn thu đúng, nhân viên phải tự gõ số buổi và tự giảm giá, mà giảm vượt trần thì phải chủ trung
 * tâm. Nay: giá/buổi = giá gói ÷ số buổi của gói; thu {@code giá/buổi × buổi còn lại}, thẻ phát đúng số buổi còn lại.</p>
 *
 * <p>Chỉ áp cho lớp COHORT đã có lịch, khi số buổi chưa diễn ra (từ hôm nay theo giờ trung tâm, trừ buổi huỷ) ít hơn số buổi
 * của gói; lớp chưa khai giảng hoặc chưa có lịch giữ nguyên giá đủ. Tắt bằng chính sách {@code tuition.prorateCohort=false}.
 * Làm tròn tới 1.000đ với VND, tới đơn vị nhỏ nhất của tiền tệ khác.</p>
 */
@Component
@RequiredArgsConstructor
public class CohortProration {

    private static final BigDecimal VND_STEP = BigDecimal.valueOf(1000);

    private final ClassScheduleRepository scheduleRepository;
    private final AcademicPolicyService academicPolicies;
    private final PartnerRepository partnerRepository;
    private final TenantClock clock;

    /** @param baseAmount giá đủ khoá (đã tính giá ghi đè của lớp); @param sessions số buổi của gói */
    public record Result(BigDecimal baseAmount, int sessions, int packageSessions) {}

    /** @return kết quả đã tính theo buổi còn lại, hoặc null khi không áp dụng */
    @Transactional(readOnly = true)
    public Result prorate(ClassEntity clazz, Integer partnerId, BigDecimal baseAmount, Integer sessions, String currencyCode) {
        if (clazz == null || baseAmount == null || sessions == null || sessions <= 0
                || clazz.getClassMode() != ClassMode.COHORT) {
            return null;
        }
        Integer rootId = partnerRepository.findById(partnerId).map(Partner::resolveTenantRootId).orElse(null);
        Integer branchId = rootId == null || rootId.equals(partnerId) ? null : partnerId;
        if (!academicPolicies.boolValue(rootId, branchId, clazz.getCourseId(), "tuition", "prorateCohort", true)) {
            return null;
        }
        long upcoming = scheduleRepository.countUpcoming(clazz.getId(), clock.today(partnerId));
        if (upcoming <= 0 || upcoming >= sessions) return null;

        BigDecimal prorated = baseAmount.multiply(BigDecimal.valueOf(upcoming))
                .divide(BigDecimal.valueOf(sessions), 6, RoundingMode.HALF_UP);
        prorated = "VND".equalsIgnoreCase(currencyCode)
                ? prorated.divide(VND_STEP, 0, RoundingMode.HALF_UP).multiply(VND_STEP)
                : prorated.setScale(CurrencyResolver.minorUnitsPerMajor(currencyCode) == 1 ? 0 : 2, RoundingMode.HALF_UP);
        return new Result(prorated, (int) upcoming, sessions);
    }
}
