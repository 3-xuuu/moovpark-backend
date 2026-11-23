package com.moovpark.moovparkbackend.services.executive;

import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.BranchMatrixResponse;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.PulseResponse;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.TrendResponse;
import com.moovpark.moovparkbackend.models.User;

import java.time.LocalDate;
import java.util.List;

/**
 * Branch Matrix cho CEO (Center/Complex) — xem docs/EXECUTIVE_DASHBOARD_PLAN.md.
 *
 * WHY chỉ 1 method ở Đợt A (không {@code getOverview}/{@code getTrend} như §3.5
 * của plan liệt kê)?
 * -> YAGNI: khai method chưa có implementation là bề mặt API chết, dễ đánh lừa
 *    người đọc tưởng "đã có". Đợt B thêm {@code getOverview} (pulse-strip) khi
 *    5 provider còn lại (ATTENDANCE/CAPACITY/PIPELINE/PAYROLL_COST/SATISFACTION)
 *    sẵn sàng.
 */
public interface ExecutiveDashboardService {

    /**
     * @param sortKey     cột để sắp xếp rows; null/không hợp lệ → mặc định REVENUE.
     * @param descending  true = giá trị cao nhất lên đầu (mặc định cho mọi metric
     *                    hiện có — kể cả LOWER_IS_BETTER như công nợ, vì "sắp xếp"
     *                    và "tốt/xấu" là 2 trục độc lập: CEO có thể muốn xem chi
     *                    nhánh nợ NHIỀU NHẤT lên đầu để xử lý trước).
     */
    BranchMatrixResponse getBranchMatrix(User caller, Integer rootId, LocalDate from, LocalDate to,
                                          MetricKey sortKey, boolean descending, String currency);

    PulseResponse getOverview(User caller, Integer rootId, LocalDate from, LocalDate to, String currency);
    TrendResponse getTrend(User caller, Integer rootId, LocalDate from, LocalDate to, MetricKey metric,
                           String granularity, List<Integer> branchIds, String currency);
    BranchMatrixRow getBranchSnapshot(User caller, Integer rootId, Integer branchId, LocalDate from, LocalDate to,
                                      String currency);

    /*
     * TC-E-18: {@code currency} is the optional {@code ?currency=} filter (ISO code, case-insensitive; invalid -> 400).
     * null/blank = the unchanged default view. A filter shows ONE currency with NO FX conversion; previous-period
     * values and deltas are read in that same currency.
     */
    default BranchMatrixResponse getBranchMatrix(User caller, Integer rootId, LocalDate from, LocalDate to,
                                                 MetricKey sortKey, boolean descending) {
        return getBranchMatrix(caller, rootId, from, to, sortKey, descending, null);
    }

    default PulseResponse getOverview(User caller, Integer rootId, LocalDate from, LocalDate to) {
        return getOverview(caller, rootId, from, to, null);
    }

    default TrendResponse getTrend(User caller, Integer rootId, LocalDate from, LocalDate to, MetricKey metric,
                                   String granularity, List<Integer> branchIds) {
        return getTrend(caller, rootId, from, to, metric, granularity, branchIds, null);
    }

    default BranchMatrixRow getBranchSnapshot(User caller, Integer rootId, Integer branchId, LocalDate from, LocalDate to) {
        return getBranchSnapshot(caller, rootId, branchId, from, to, null);
    }

    /**
     * TC-E-18: {@code rootId} chọn tenant gốc. SYSTEM_ADMIN BẮT BUỘC truyền (không có tenant
     * riêng); vai trò tenant bỏ qua được, và nếu truyền thì phải đúng tenant của mình.
     */
    default BranchMatrixResponse getBranchMatrix(User caller, LocalDate from, LocalDate to,
                                                 MetricKey sortKey, boolean descending) {
        return getBranchMatrix(caller, null, from, to, sortKey, descending);
    }

    default PulseResponse getOverview(User caller, LocalDate from, LocalDate to) {
        return getOverview(caller, null, from, to);
    }

    default TrendResponse getTrend(User caller, LocalDate from, LocalDate to, MetricKey metric,
                                   String granularity, List<Integer> branchIds) {
        return getTrend(caller, null, from, to, metric, granularity, branchIds);
    }

    default BranchMatrixRow getBranchSnapshot(User caller, Integer branchId, LocalDate from, LocalDate to) {
        return getBranchSnapshot(caller, null, branchId, from, to);
    }
}
