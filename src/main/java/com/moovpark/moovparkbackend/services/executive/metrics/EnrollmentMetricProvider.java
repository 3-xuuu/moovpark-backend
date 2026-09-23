package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Trục "Sĩ số ròng" (new − churn) của Branch Matrix — xem
 * docs/EXECUTIVE_DASHBOARD_PLAN.md §2 dòng 3.
 *
 * WHY 2 query tới 2 repository khác nhau thay vì 1 query gộp?
 * -> "New" (RegistrationRequest.CONFIRMED) và "churn"
 *    (RevenueLedger.REGISTRATION_REVERSAL) không chung khoá tự nhiên để JOIN —
 *    ghép bằng UNION/FULL OUTER JOIN sẽ giòn hơn và khó đọc hơn 2 query độc lập
 *    gộp ở tầng Java. Đây là ngoại lệ có chủ đích với nguyên tắc "1 round-trip/trục"
 *    ở §3.3 — đánh đổi 1 round-trip lấy sự rõ ràng vì 2 nguồn có ngữ nghĩa khác hẳn
 *    nhau (đơn đăng ký vs bút toán tài chính).
 */
@Component
@RequiredArgsConstructor
public class EnrollmentMetricProvider implements BranchMetricProvider {

    private final RegistrationRequestRepository registrationRequestRepository;
    private final RevenueLedgerRepository revenueLedgerRepository;

    @Override
    public MetricKey key() {
        return MetricKey.ENROLLMENT_NET;
    }

    @Override
    public MetricDirection direction() {
        return MetricDirection.HIGHER_IS_BETTER;
    }

    @Override
    public Map<Integer, MetricCell> compute(ExecutiveScope scope) {
        // index: 0=curNew, 1=prevNew, 2=curChurn, 3=prevChurn
        Map<Integer, long[]> counts = new HashMap<>();
        for (Integer branchId : scope.branchIds()) {
            counts.put(branchId, new long[4]);
        }

        for (RegistrationRequestRepository.BranchCountRow row : registrationRequestRepository.countNewConfirmedByBranch(
                scope.branchIds(), scope.prevFrom(), scope.from(), scope.to(), scope.prevTo())) {
            long[] c = counts.get(row.getBranchId());
            if (c == null) continue; // phòng thủ — query đã lọc branchIds nên không nên xảy ra
            c[0] = row.getCurValue();
            c[1] = row.getPrevValue();
        }

        for (RevenueLedgerRepository.BranchCountRow row : revenueLedgerRepository.aggregateReversalCountByBranch(
                scope.rootId(), scope.branchIds(), scope.prevFrom(), scope.from(), scope.to(), scope.prevTo())) {
            long[] c = counts.get(row.getBranchId());
            if (c == null) continue;
            c[2] = row.getCurValue();
            c[3] = row.getPrevValue();
        }

        Map<Integer, MetricCell> result = new HashMap<>();
        counts.forEach((branchId, c) -> {
            BigDecimal curNet = BigDecimal.valueOf(c[0] - c[2]);
            BigDecimal prevNet = BigDecimal.valueOf(c[1] - c[3]);
            result.put(branchId, MetricCell.of(curNet, prevNet));
        });
        return result;
    }
}
