package com.moovpark.moovparkbackend.models.enums;

/**
 * Lý do một khách khớp bộ lọc nhưng không được đưa vào chiến dịch. Giá trị khớp CHECK constraint của
 * {@code crm_campaign_exclusions.reason_code} (V130).
 *
 * <p>{@link #CONSENT_UNDOCUMENTED} là mã cũ của báo cáo Q.3, giữ để đọc dữ liệu lịch sử. Chiến dịch v2 dùng
 * {@link #GDPR_NO_BASIS} để nói rõ hơn: khách ở nước GDPR đã GRANTED nhưng thiếu căn cứ/thời điểm đồng ý.</p>
 */
public enum CrmCampaignExclusionReason {
    COMPLAINED,
    UNSUBSCRIBED,
    HARD_BOUNCED,
    /** Mã lịch sử: GRANTED nhưng thiếu căn cứ (trước Phase 5). */
    CONSENT_UNDOCUMENTED,
    CONSENT_WITHDRAWN,
    NO_CONSENT,
    /** Khách không thuộc thị trường của chiến dịch. */
    OUT_OF_MARKET,
    /** Đã nhận một thư chiến dịch khác trong 7 ngày. */
    FREQUENCY_CAP,
    /** Mẫu còn biến mà khách không có dữ liệu và không có chữ dự phòng. */
    MISSING_VARIABLES,
    /** Ở nước GDPR, đã GRANTED nhưng thiếu căn cứ hoặc thời điểm đồng ý. */
    GDPR_NO_BASIS
}
