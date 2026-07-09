package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

public class KpiResponses {

    /** Chỉ tiêu vs thực đạt cho 1 metric. */
    @Builder
    public record TargetVsActual(
            String metric,
            BigDecimal target,
            BigDecimal actual,
            /** actual/target * 100, làm tròn; null nếu chưa đặt target. */
            Integer attainmentPct
    ) {}

    /** Bảng KPI của 1 SALES trong 1 tháng. */
    @Builder
    public record KpiSummary(
            Integer staffId,
            String staffName,
            String period,            // yyyy-MM
            int totalLeads,
            int wonCount,
            int lostCount,
            /** WON / tổng lead cohort, %. */
            int convertRate,
            BigDecimal revenue,
            /** TB thời gian NEW→CONTACTED, phút; null nếu chưa có lead nào được liên hệ. */
            Integer avgResponseMinutes,
            /** Số hành động chuyển stage (đo effort). */
            long activityCount,
            List<TargetVsActual> targets
    ) {}

    /** Bảng xếp hạng phòng — nhiều SALES. */
    @Builder
    public record Leaderboard(
            String period,
            List<KpiSummary> rows
    ) {}

    /** Một điểm trên biểu đồ theo tháng. */
    @Builder
    public record KpiPoint(
            String period,        // yyyy-MM
            BigDecimal revenue,
            int wonCount,
            int totalLeads,
            int convertRate
    ) {}

    /** Chuỗi KPI N tháng gần nhất — nguồn cho biểu đồ doanh thu. */
    @Builder
    public record KpiSeries(
            List<KpiPoint> points
    ) {}
}
