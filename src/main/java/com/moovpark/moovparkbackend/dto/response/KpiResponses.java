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

    /**
     * Bảng KPI của 1 staff trong 1 tháng.
     *
     * <p>Hai họ chỉ số sống cạnh nhau vì hai nhóm role được đánh giá bằng hai thước
     * đo khác nhau. SALES sở hữu lead → convert / doanh thu / response-time. Lễ tân
     * và học vụ không sở hữu lead nào → thước đo của họ nằm ở tin nhắn. Trả cả hai và
     * để client chọn cột hiển thị, thay vì đẻ ra hai endpoint gần giống nhau.</p>
     */
    @Builder
    public record KpiSummary(
            Integer staffId,
            String staffName,
            /** StaffRole; null với chủ trường (không có Staff row). */
            String role,
            String period,            // yyyy-MM
            int totalLeads,
            int wonCount,
            int lostCount,
            /** WON / tổng lead cohort, %. */
            int convertRate,
            // ── Phễu tuyển sinh (VONG_DOI_HOC_VIEN_PLAN L3): lead → kiểm tra đầu vào → học thử → nhập học ──
            /** Số lead cohort đã được đặt lịch kiểm tra đầu vào. */
            int placementCount,
            /** Số lead cohort đã đặt học thử. */
            int trialCount,
            /** Số lead cohort thật sự đã đến học thử. */
            int trialAttendedCount,
            /** Số lead cohort ĐÃ NHẬP HỌC (có ghi danh sau khi trả tiền — leads.enrolled_at), khác WON là lúc chốt. */
            int enrolledCount,
            /** Đã nhập học / tổng lead cohort, %. KPI chuyển đổi thật; convertRate vẫn tính theo lúc chốt. */
            int enrollRate,
            /** Doanh thu KỲ VỌNG = tổng expectedValue lead WON (số SALES tự khai, KHÔNG phải tiền). */
            BigDecimal revenue,
            /** Doanh thu THẬT đã thu = tổng invoice CONFIRMED của cohort. So với revenue để lộ thổi số. */
            BigDecimal confirmedRevenue,
            /** TB phút từ lúc lead vào đến lần chạm đầu tiên; null nếu chưa lead nào được liên hệ. */
            Integer avgResponseMinutes,
            /** Số lead bị liên hệ chậm hơn ngưỡng SLA của trường. */
            int leadSlaBreaches,
            /** Số việc chăm sóc đã ghi (gọi/Zalo/gặp/ghi chú) — đo công sức thật. */
            long activityCount,

            // ── Chỉ số hội thoại: thước đo của RECEPTION / ACADEMIC ──
            long messagesSent,
            /** TB phút phụ huynh phải chờ được trả lời; null nếu kỳ này không có lượt nào. */
            Integer avgReplyMinutes,
            /** Số lượt trả lời chậm hơn ngưỡng SLA. */
            int replySlaBreaches,
            /** Luồng phụ huynh nhắn xong mà chưa ai đáp — số phụ huynh đang bị bỏ rơi. */
            int awaitingReply,

            List<TargetVsActual> targets,

            /**
             * ISO 4217 của tiền trong response này ({@link #revenue},
             * {@link #confirmedRevenue}, và target/actual của metric REVENUE).
             *
             * <p><b>WHY phải trả kèm?</b> Trước đây client render doanh thu bằng số
             * trần, không ký hiệu. Khi nền tảng còn mỗi thị trường VN thì ngầm hiểu
             * là VND; giờ đã đa quốc gia, "50.000.000" không cho biết là đồng hay
             * đô, và một chỉ tiêu đặt sai đơn vị tiền thì không ai phát hiện.</p>
             *
             * <p>Lấy theo country của partner GỐC (rootId) — cùng nguồn với payroll,
             * royalty và revenue ledger, để một trung tâm không hiện hai loại tiền
             * ở hai màn khác nhau.</p>
             */
            String currencyCode
    ) {}

    /** Bảng xếp hạng phòng — nhiều staff cùng một role. */
    @Builder
    public record Leaderboard(
            String period,
            /** Role đang xếp hạng (SALES / RECEPTION / ACADEMIC / ACCOUNTANT). */
            String role,
            /** Ngưỡng SLA đang áp dụng, phút — client cần nó để giải thích cột vi phạm. */
            int slaMinutes,
            List<KpiSummary> rows
    ) {}

    /** Một dòng nhật ký của staff — chủ trường xem họ THỰC SỰ làm gì. */
    @Builder
    public record StaffActivityRow(
            Integer id,
            Integer leadId,
            String leadParentName,
            String type,
            String outcome,
            String content,
            Integer durationSeconds,
            String occurredAt
    ) {}

    /** Trang chi tiết một staff: KPI + lead đang phụ trách + việc gần đây. */
    @Builder
    public record StaffDetail(
            KpiSummary summary,
            int slaMinutes,
            List<LeadResponses.LeadResponse> leads,
            List<StaffActivityRow> recentActivities
    ) {}

    /** Một điểm trên biểu đồ. */
    @Builder
    public record KpiPoint(
            // Nhãn kỳ theo độ chia: yyyy-MM-dd (ngày/đầu tuần) · yyyy-MM (tháng) · yyyy-Qn (quý) · yyyy (năm)
            String period,
            BigDecimal revenue,
            int wonCount,
            int totalLeads,
            int convertRate
    ) {}

    /** Chuỗi KPI N tháng gần nhất — nguồn cho biểu đồ doanh thu. */
    @Builder
    public record KpiSeries(
            /** ISO 4217 của {@code KpiPoint.revenue} — xem KpiSummary.currencyCode. */
            String currencyCode,
            List<KpiPoint> points
    ) {}

    /** Ngưỡng SLA hiện tại của trường. {@code isDefault} = tenant chưa từng đặt. */
    @Builder
    public record SlaSetting(
            int minutes,
            boolean isDefault
    ) {}
}
