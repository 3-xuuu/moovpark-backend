package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.services.executive.BranchMatrixRow;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.math.BigDecimal;
import com.moovpark.moovparkbackend.services.executive.MetricCell;

/**
 * Response DTOs cho Executive Dashboard module — xem
 * docs/EXECUTIVE_DASHBOARD_PLAN.md §3.5.
 * <p>
 * WHY {@code rows}/{@code columns} tái dùng thẳng record của tầng service
 * ({@link BranchMatrixRow}, {@link MetricKey}, {@link MetricDirection}) thay vì
 * khai lại 1-1 sang record riêng ở đây (như StatisticsResponses thường làm với
 * entity)?
 * -> Các record đó vốn đã là DTO thuần (không phải JPA entity, không có quan hệ
 *    lazy-load nào có thể rò qua JSON) — khai lại giống hệt chỉ là boilerplate
 *    chép field, không có giá trị cách ly nào. Tách lớp chỉ khi có rủi ro thật
 *    (leak entity), không phải theo thói quen.
 */
public class ExecutiveDashboardResponses {

    /**
     * WHY {@code asOf}?
     * -> Đợt D sẽ thêm {@code @Cacheable} TTL 5 phút (xem plan §3.7) — FE PHẢI hiện
     *    "cập nhật lúc HH:mm" để CEO không tranh cãi số liệu với kế toán khi dữ liệu
     *    stale vài phút. Thêm field ngay từ Đợt A (dù chưa cache) để FE không phải
     *    đổi contract lần 2 khi cache thật sự bật.
     */
    public record BranchMatrixResponse(
            List<MetricColumn> columns,
            List<BranchMatrixRow> rows,
            String currencyCode,
            LocalDate from,
            LocalDate to,
            Instant asOf,
            /** Metrics whose currency evidence is unproven: column omitted, accounting must reconcile. */
            List<MetricKey> reviewRequired
    ) {
    }

    /** Metadata 1 cột — direction quyết định FE tô heatmap theo hướng nào (§4.4). */
    public record MetricColumn(
            MetricKey key,
            MetricDirection direction
    ) {
    }

    public record PulseMetric(MetricKey key, MetricDirection direction, MetricCell cell) {}

    public record Anomaly(
            Integer branchId,
            String branchName,
            MetricKey metric,
            String severity,
            BigDecimal value,
            BigDecimal threshold,
            String reason
    ) {}

    public record PulseResponse(
            List<PulseMetric> metrics,
            List<Anomaly> anomalies,
            String currencyCode,
            LocalDate from,
            LocalDate to,
            Instant asOf
    ) {}

    public record TrendPoint(LocalDate bucket, BigDecimal value) {}
    public record TrendSeries(Integer branchId, String branchName, List<TrendPoint> points) {}
    public record TrendResponse(MetricKey metric, String granularity, String currencyCode,
                                LocalDate from, LocalDate to, List<TrendSeries> series) {}
}
