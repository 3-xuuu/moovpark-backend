package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Trục "Công nợ quá hạn" của Branch Matrix — xem
 * docs/EXECUTIVE_DASHBOARD_PLAN.md §2 dòng 2.
 *
 * WHY {@code MetricCell.of} KHÔNG được dùng ở đây (chỉ {@code snapshot})?
 * -> Xem WHY-comment tại {@link TuitionChargeRepository#aggregateOverdueSnapshotByBranch}:
 *    "quá hạn" chỉ đọc được theo status HIỆN TẠI, không có lịch sử trạng thái —
 *    một delta tính từ đó sẽ LUÔN thiên về "cải thiện" (charge đã trả xong không
 *    còn tính vào mốc kỳ trước nữa) một cách giả tạo, không phản ánh nỗ lực thu hồi
 *    thật. Trả số liệu sai còn tệ hơn không có số — nên value có, previousValue để
 *    null, FE render "—" thay vì 1 con số đẹp nhưng đánh lừa CEO.
 */
@Component
@RequiredArgsConstructor
public class ReceivableMetricProvider implements BranchMetricProvider {

    private final TuitionChargeRepository tuitionChargeRepository;

    @Override
    public MetricKey key() {
        return MetricKey.RECEIVABLE_OVERDUE;
    }

    @Override
    public MetricDirection direction() {
        return MetricDirection.LOWER_IS_BETTER;
    }

    @Override
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
    public Map<Integer, MetricCell> compute(ExecutiveScope scope) {
        var currencies = tuitionChargeRepository.currencyGroupsForOverdueSnapshot(
                scope.branchIds(), scope.to().toLocalDate());
        if (scope.currencyFiltered()) {
            com.moovpark.moovparkbackend.services.executive.CurrencyEvidence.requireNoUnknown(currencies,
                    "EXECUTIVE_RECEIVABLE_CURRENCY_REVIEW_REQUIRED",
                    "Overdue receivables contain rows with unknown currency. Reconcile currency evidence before viewing this report.");
        } else {
            com.moovpark.moovparkbackend.services.executive.CurrencyEvidence.requireSingle(currencies,
                    scope.currencyCode(), "EXECUTIVE_RECEIVABLE_CURRENCY_REVIEW_REQUIRED",
                    "Overdue receivables contain mixed, unknown, or differently labeled currencies. Reconcile currency evidence before viewing this report.");
        }
        // Query trả row cho mọi branch có tuition charge, kể cả khi overdue = 0.
        // Branch hoàn toàn chưa có charge không được seed giả thành 0: FE phải hiện
        // "—" và không đưa nó vào percentile (A.1, docs §2.6).
        Map<Integer, MetricCell> result = new HashMap<>();

        var rows = scope.currencyFiltered()
                ? tuitionChargeRepository.aggregateOverdueSnapshotByBranch(scope.branchIds(),
                        scope.from().toLocalDate(), scope.to().toLocalDate(), scope.currencyCode())
                : tuitionChargeRepository.aggregateOverdueSnapshotByBranch(scope.branchIds(),
                        scope.from().toLocalDate(), scope.to().toLocalDate());
        for (TuitionChargeRepository.BranchAmountRow row : rows) {
            result.put(row.getBranchId(), MetricCell.snapshot(row.getCurValue()));
        }
        return result;
    }
}
