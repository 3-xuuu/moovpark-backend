package com.moovpark.moovparkbackend.services.executive;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Phạm vi 1 lần tính Branch Matrix — gốc truy vấn của MỌI provider.
 *
 * WHY {@code branchIds} luôn từ {@code CallerContext.visiblePartnerIds()}, KHÔNG
 * BAO GIỜ từ query param client?
 * -> Đây là điểm tựa bảo mật duy nhất của cả module (xem
 *    docs/EXECUTIVE_DASHBOARD_PLAN.md §3.6). ROOT_OWNER → [rootId, ...zone con].
 *    BRANCH_OWNER → [chính node của họ] (1 phần tử) → matrix tự nhiên chỉ còn 1
 *    dòng, KHÔNG cần if/else theo persona ở tầng provider/assembler.
 *
 * WHY {@code rootId} tách riêng khỏi {@code branchIds}?
 * -> Nhiều query (RevenueLedger) lọc theo {@code complex_id = :rootId} (khoá của
 *    CẢ CÂY) rồi mới GROUP BY zone — branchIds chỉ dùng để giới hạn ROW nào được
 *    trả về, không dùng làm điều kiện lọc gốc.
 */
public record ExecutiveScope(
        Integer rootId,
        List<Integer> branchIds,
        LocalDateTime from,
        LocalDateTime to,
        LocalDateTime prevFrom,
        LocalDateTime prevTo,
        String currencyCode,
        boolean currencyFiltered
) {

    public ExecutiveScope {
        branchIds = List.copyOf(branchIds);
    }

    /** Default (unfiltered) scope: {@code currencyCode} is the tenant currency and mixed evidence is refused. */
    public ExecutiveScope(Integer rootId, List<Integer> branchIds, LocalDateTime from, LocalDateTime to,
                          LocalDateTime prevFrom, LocalDateTime prevTo, String currencyCode) {
        this(rootId, branchIds, from, to, prevFrom, prevTo, currencyCode, false);
    }

    /**
     * TC-E-18: the caller asked for one currency with {@code ?currency=}. WHY a flag instead of just reusing
     * {@code currencyCode}: the default scope REFUSES a period that mixes currencies (REVENUE_CURRENCY_REVIEW_REQUIRED),
     * whereas a filtered scope reads that one currency and ignores the rest (no FX conversion, per-currency view).
     */
    public ExecutiveScope inCurrency(String currency) {
        return new ExecutiveScope(rootId, branchIds, from, to, prevFrom, prevTo, currency, true);
    }

    /**
     * WHY kỳ trước = cùng ĐỘ DÀI, liền kề ngay trước {@code from}?
     * -> So sánh "30 ngày gần nhất" với "30 ngày trước đó" thay vì lệch tháng
     *    dương lịch — công bằng cho branch mới mở giữa tháng, và khớp cách
     *    StatisticsController đang mặc định range 30 ngày (xem controller cũ).
     */
    public static ExecutiveScope of(Integer rootId, List<Integer> branchIds,
                                     LocalDate from, LocalDate to, String currencyCode) {
        long rangeDays = ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate prevTo = from.minusDays(1);
        LocalDate prevFrom = prevTo.minusDays(rangeDays - 1);

        return new ExecutiveScope(
                rootId,
                branchIds,
                from.atStartOfDay(),
                to.atTime(23, 59, 59),
                prevFrom.atStartOfDay(),
                prevTo.atTime(23, 59, 59),
                currencyCode,
                false
        );
    }
}
