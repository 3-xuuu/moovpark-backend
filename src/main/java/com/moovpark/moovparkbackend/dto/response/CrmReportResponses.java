package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Báo cáo 3 tầng (Phase 6, slice 1): phễu deal, hoạt động đội, thời gian phản hồi. Mọi số liệu đi qua {@code CrmScope} nên
 * cùng một endpoint cho ba tầm nhìn: cá nhân (REP), nước (COUNTRIES), toàn cầu (GLOBAL).
 *
 * <p>Tiền LUÔN là mảng {@link MoneyTotal} tách VND/USD, không quy đổi và không cộng chéo. Tỷ lệ là 0..1; mẫu số 0 thì
 * {@code rate} null. {@code delta} so với kỳ trước cùng số ngày; phần trăm null khi kỳ trước bằng 0.</p>
 */
public final class CrmReportResponses {

    private CrmReportResponses() {
    }

    /** Tiền của MỘT loại tiền. Không bao giờ gộp VND với USD. */
    public record MoneyTotal(String currency, BigDecimal amount) {
    }

    /** Tỷ lệ kèm tử số/mẫu số để web hiện "3/10" bên cạnh phần trăm. */
    public record Rate(long part, long whole, Double rate) {
    }

    /** Chênh lệch so với kỳ trước: tuyệt đối và phần trăm (null khi kỳ trước bằng 0). */
    public record Delta(Long absolute, Double percent) {
    }

    /**
     * Kỳ báo cáo đã quy đổi theo múi giờ người xem. {@code from}/{@code to} là ngày ở múi giờ đó và {@code to} BAO GỒM
     * ngày cuối. Kỳ trước là khoảng cùng số ngày ngay trước {@code from}.
     */
    public record ReportPeriod(LocalDate from, LocalDate to, LocalDate previousFrom, LocalDate previousTo, String zone) {
    }

    /** Siêu dữ liệu chung. {@code scopeLevel} null khi service nhận phạm vi null (trả rỗng, không mặc định toàn cầu). */
    public record ReportMeta(ReportPeriod period, String scopeLevel) {
    }

    // ───────────────────────── pipeline ─────────────────────────

    /** Một giai đoạn của ảnh chụp phễu đang mở. */
    public record PipelineStage(String stage, long deals, List<MoneyTotal> value, List<MoneyTotal> weighted) {
    }

    /** Ảnh chụp HIỆN TẠI của các deal đang mở (không phụ thuộc kỳ). */
    public record PipelineOpen(long deals, List<MoneyTotal> value, List<MoneyTotal> weighted, List<PipelineStage> stages) {
    }

    /** Dòng chảy trong kỳ: deal tạo mới, WON, LOST, tỷ lệ chốt và vòng đời trung bình (ngày). */
    public record PipelineFlow(long created, long won, long lost, List<MoneyTotal> createdValue,
                               List<MoneyTotal> wonValue, List<MoneyTotal> lostValue, Rate winRate,
                               Double averageCycleDays) {
    }

    public record PipelineDeltas(Delta created, Delta won, Delta lost, Double winRateChange,
                                 Double averageCycleDaysChange) {
    }

    // ───────────────────────── pipeline: báo giá ─────────────────────────

    /** Ảnh chụp báo giá đang chờ duyệt; tiền chờ tách theo loại tiền. */
    public record QuotePending(long pendingL1, long pendingL2, List<MoneyTotal> value) {
    }

    /** Số báo giá tạo/gửi/khách chấp nhận trong kỳ. */
    public record QuoteFlow(long created, long sent, long accepted) {
    }

    /**
     * Thời gian duyệt (giờ) từ lúc gửi duyệt tới quyết định APPROVED cuối cùng của mỗi báo giá. Báo giá cũ/thiếu
     * {@code submitted_at} dùng {@code created_at} làm mốc. Mẫu 0 thì p50/p90 null.
     */
    public record QuoteApprovalTime(long sample, Double p50Hours, Double p90Hours) {
    }

    public record QuoteDeltas(Delta created, Delta sent, Delta accepted) {
    }

    /**
     * Khối báo giá trong pipeline. {@code pending} là ảnh chụp HIỆN TẠI; {@code flow}/{@code previous}/{@code deltas}
     * theo kỳ. Quyền theo đúng phạm vi deal, không theo người tạo báo giá.
     */
    public record PipelineQuotes(QuotePending pending, QuoteFlow flow, QuoteApprovalTime approvalTime,
                                 QuoteFlow previous, QuoteDeltas deltas) {
    }

    public record PipelineReport(ReportMeta meta, PipelineOpen open, PipelineFlow flow, PipelineFlow previous,
                                 PipelineDeltas deltas, PipelineQuotes quotes) {
    }

    // ───────────────────────── funnel ─────────────────────────

    /**
     * Số deal của cohort đã CHẠM ÍT NHẤT giai đoạn này (giai đoạn cao nhất đã từng tới). Cộng dồn nên luôn không
     * giảm: NEW ≥ CONTACTED ≥ DEMO ≥ PROPOSAL ≥ WON, nhờ vậy conversion không thể vượt 1 dù deal nhảy giai đoạn.
     */
    public record StageTouch(String stage, long deals) {
    }

    public record FunnelConversion(String from, String to, Rate rate) {
    }

    /**
     * Cohort deal tạo trong kỳ. {@code stages} là số chạm cộng dồn (đã từng tới giai đoạn đó). {@code winRate} và
     * {@code wonValue} chỉ tính deal ĐANG ở WON (không tính deal đã từng WON rồi mở lại), để hai con số cùng định nghĩa.
     */
    public record FunnelCohort(long deals, List<StageTouch> stages, List<FunnelConversion> conversions,
                               List<MoneyTotal> wonValue, List<MoneyTotal> lostValue, Rate winRate) {
    }

    /** Ảnh chụp vòng đời người liên hệ hiện tại (LEAD/MQL/SQL/CUSTOMER/DISQUALIFIED). */
    public record LifecycleCount(String lifecycle, long contacts) {
    }

    public record FunnelDeltas(Delta deals, Delta contacted, Delta demo, Delta proposal, Delta won) {
    }

    public record FunnelReport(ReportMeta meta, FunnelCohort cohort, List<LifecycleCount> lifecycle,
                               FunnelCohort previous, FunnelDeltas deltas) {
    }

    // ───────────────────────── activity ─────────────────────────

    /**
     * @param leadsAssigned lần giao có hạn nhận; KHÔNG gồm {@code CLAIM} (sales tự nhận từ kho, không có hạn nhận)
     * @param leadsAccepted / leadsDeclined / leadsExpired cũng loại CLAIM để cùng mẫu số với {@code leadsAssigned}
     * @param replies số thư đến; {@link ActivityRates#reply()} tính trên KHÁCH vừa có thư đến vừa có thư đi / KHÁCH có thư đi
     */
    public record ActivityCounts(long contactsNew, long leadsAssigned, long leadsAccepted, long leadsDeclined,
                                 long leadsExpired, long oneToOne, long campaign, long replies, long notes, long calls,
                                 long tasksDone, long dealsCreated, long dealsWon) {
    }

    /**
     * @param reply KHÁCH vừa có thư đến vừa có thư đi / KHÁCH có thư đi trong kỳ. Tử là tập con của mẫu nên ≤ 1
     */
    public record ActivityRates(Rate leadAcceptance, Rate leadDecline, Rate leadExpiry, Rate reply) {
    }

    /** Ảnh chụp hiện tại: chờ nhận, chờ nhận đã quá hạn, lead đã nhận nhưng ngâm quá {@code stale-days}. */
    public record ActivitySnapshot(long pending, long overdue, long stale) {
    }

    public record ActivityOwner(Integer userId, String name, ActivityCounts counts) {
    }

    public record ActivityPoint(LocalDate bucket, ActivityCounts counts) {
    }

    public record ActivityDeltas(Delta contactsNew, Delta leadsAssigned, Delta leadsAccepted, Delta leadsDeclined,
                                 Delta leadsExpired, Delta oneToOne, Delta campaign, Delta replies, Delta notes,
                                 Delta calls, Delta tasksDone, Delta dealsCreated, Delta dealsWon) {
    }

    /**
     * @param granularity DAY | WEEK | MONTH; bucket là ngày đầu của nhóm theo múi giờ người xem
     */
    public record ActivityReport(ReportMeta meta, ActivityCounts totals, ActivityRates rates, ActivitySnapshot snapshot,
                                 List<ActivityOwner> byOwner, List<ActivityPoint> series, String granularity,
                                 ActivityCounts previous, ActivityDeltas deltas) {
    }

    // ───────────────────────── response time ─────────────────────────

    /**
     * @param sample  số lần đo đã kết thúc trong kỳ (MET + BREACHED)
     * @param p50Minutes trung vị số phút từ lúc bắt đầu đo tới phản hồi đầu tiên; null khi chưa có phản hồi nào
     */
    public record SlaTotals(long sample, long met, long breached, Rate passRate, Double p50Minutes, Double p90Minutes,
                            long running, long overdue) {
    }

    /** Một nhóm theo sales/nước. {@code key} là id người dùng hoặc mã nước, {@code label} là tên hiển thị. */
    public record SlaBreakdown(String key, String label, long sample, long met, long breached, Rate passRate,
                               Double p50Minutes, Double p90Minutes) {
    }

    /** Thời gian từ lúc gửi thư chiến dịch tới lúc khách trả lời (phút). */
    public record CampaignReplySla(long sample, Double p50Minutes, Double p90Minutes) {
    }

    public record SlaDeltas(Delta sample, Delta met, Delta breached, Double passRateChange, Double p50Change,
                            Double p90Change) {
    }

    public record ResponseTimeReport(ReportMeta meta, SlaTotals totals, List<SlaBreakdown> byOwner,
                                     List<SlaBreakdown> byCountry, CampaignReplySla campaignReplies,
                                     SlaTotals previous, SlaDeltas deltas) {
    }

    // ───────────────────────── campaign ─────────────────────────

    /**
     * Số liệu thư chiến dịch trong kỳ. {@code sent}/{@code delivered} dùng đúng định nghĩa Q.3
     * ({@code COND_SENT}/{@code COND_RECEIVED}), nên báo cáo 3 tầng và báo cáo một chiến dịch không lệch nhau.
     */
    public record CampaignCounts(long campaigns, long sent, long delivered, long opened, long clicked, long replied,
                                 long bounced, long complained, long unsubscribed) {
    }

    /** Tỷ lệ campaign; mẫu số 0 thì {@code rate} null (web hiện "—"). */
    public record CampaignRates(Rate delivery, Rate open, Rate click, Rate reply, Rate bounce, Rate complaint,
                                Rate unsubscribe) {
    }

    /** Một dòng theo nước của chiến dịch; chiến dịch cũ country NULL gom vào {@code UNKNOWN} (chỉ GLOBAL thấy). */
    public record CampaignCountry(String country, CampaignCounts counts, CampaignRates rates) {
    }

    /** Một chiến dịch trong top N, xếp theo {@code sent} giảm dần. */
    public record CampaignTop(Integer campaignId, String name, String status, String country,
                              CampaignCounts counts, CampaignRates rates) {
    }

    /** Một điểm của chuỗi thời gian; {@code bucket} là ngày đầu nhóm theo múi giờ người xem. */
    public record CampaignPoint(LocalDate bucket, CampaignCounts counts, CampaignRates rates) {
    }

    public record CampaignDeltas(Delta campaigns, Delta sent, Delta delivered, Delta opened, Delta clicked,
                                 Delta replied, Delta bounced, Delta complained, Delta unsubscribed) {
    }

    public record CampaignReport(ReportMeta meta, CampaignCounts totals, CampaignRates rates,
                                 List<CampaignCountry> byCountry, List<CampaignTop> top,
                                 List<CampaignPoint> series, String granularity, CampaignCounts previous,
                                 CampaignDeltas deltas) {
    }

    // ───────────────────────── lý do mất deal ─────────────────────────

    /** Tổng deal LOST trong kỳ; tiền tách theo loại tiền, ngày mở trung bình null khi không có deal. */
    public record LostTotals(long deals, List<MoneyTotal> value, Double averageDays) {
    }

    /**
     * Một lý do mất. {@code reasonCode} lấy từ sự kiện LOST gần nhất, fallback {@code crm_deals.lost_reason_code}, cả
     * hai null thì {@code UNKNOWN}. {@code share} = số deal lý do này / tổng deal LOST trong kỳ.
     */
    public record LostReason(String reasonCode, long deals, Double share, List<MoneyTotal> value,
                             Double averageDays) {
    }

    /** Gom theo nước hoặc người phụ trách; {@code key} là mã nước/id người, {@code label} để hiện. */
    public record LostBreakdown(String key, String label, long deals, List<MoneyTotal> value, Double averageDays) {
    }

    public record LostDeltas(Delta deals, Double averageDaysChange) {
    }

    public record LostReasonsReport(ReportMeta meta, LostTotals totals, List<LostReason> reasons,
                                    List<LostBreakdown> byCountry, List<LostBreakdown> byOwner,
                                    LostTotals previous, LostDeltas deltas) {
    }
}
