package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;

import java.time.LocalDateTime;
import java.util.List;

/** Báo cáo một chiến dịch: ai nhận, ai chưa nhận và vì sao. Xem {@code CrmCampaignReportService}. */
public final class CrmCampaignReportResponses {

    private CrmCampaignReportResponses() {}

    /**
     * @param matching số khách khớp bộ lọc lúc tạo; null ở chiến dịch tạo trước khi báo cáo này có (lúc đó chưa ghi)
     * @param excluded số khách khớp bộ lọc nhưng không được gửi; null như trên
     * @param total    số thư đã xếp hàng cho chiến dịch (= người nhận được chọn)
     * @param sent     thư đã rời hệ thống (SENT, DELIVERED, BOUNCED, COMPLAINED)
     * @param received máy chủ người nhận đã nhận thư. KHÔNG có nghĩa vào Hộp thư chính hay Spam: không ai đo được
     * @param delayed  thư đang bị trễ ở phía nhận (Resend còn thử lại)
     * @param opened   số thư có lượt mở. Chỉ là ước tính: Apple Mail và phần mềm quét thư tự mở
     */
    public record Counts(Long matching, Long excluded, long total, long queued, long sent, long received, long delayed,
                         long bounced, long complained, long failed, long opened, long clicked, long replied,
                         long unsubscribed) {}

    /**
     * Tỷ lệ 0..1, null khi mẫu số bằng 0. Mẫu số đúng với từng chỉ số: nhận và bounce chia cho số đã gửi; mở, click, trả
     * lời, báo spam, huỷ chia cho số đã nhận (thư không tới thì không thể mở).
     */
    public record Rates(Double received, Double bounced, Double opened, Double clicked, Double replied,
                        Double complained, Double unsubscribed) {}

    public record ReasonCount(String reason, long count) {}

    public record DomainStat(String domain, long total, long received, long bounced) {}

    public record HourPoint(LocalDateTime hour, long opened, long clicked) {}

    public record LinkStat(String url, long clicks, long uniqueClickers) {}

    public record CampaignReport(Integer campaignId, String name, CrmCampaignStatus status, Integer templateId,
                                 LocalDateTime queuedAt, LocalDateTime startedAt, LocalDateTime completedAt,
                                 Counts counts, Rates rates,
                                 /** Vì sao thư đã gửi mà không tới: bounce và lỗi, theo mã lý do. */
                                 List<ReasonCount> notReceivedReasons,
                                 /** Vì sao khách khớp bộ lọc nhưng không được gửi, theo mã lý do. */
                                 List<ReasonCount> excludedReasons,
                                 List<DomainStat> domains, List<HourPoint> hourly, List<LinkStat> links) {}

    /**
     * Một dòng danh sách người nhận. {@code status} là trạng thái thư (QUEUED, SENT, DELIVERED, BOUNCED, COMPLAINED,
     * FAILED) hoặc EXCLUDED cho khách khớp bộ lọc nhưng không được gửi. Thư không có {@code messageId} khi EXCLUDED.
     */
    public record RecipientRow(Integer contactId, Integer messageId, String centerName, String contactName,
                               String emailMasked, String status, String reasonCode, String detail, String domain,
                               LocalDateTime sentAt, LocalDateTime deliveredAt, LocalDateTime delayedAt,
                               LocalDateTime openedAt, LocalDateTime clickedAt, LocalDateTime repliedAt,
                               LocalDateTime unsubscribedAt) {}

    public record RecipientPage(List<RecipientRow> items, int page, int size, long total) {}
}
