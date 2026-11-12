package com.moovpark.moovparkbackend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;
import java.util.Map;

/**
 * Cấu hình nghiệp vụ của CRM ({@code app.crm.*}), không gồm khoá/địa chỉ của nhà cung cấp thư ({@code app.crm.mail.*},
 * đọc bằng {@code @Value} như trước).
 *
 * <p>WHY ngày giờ khai báo là {@code String}: ràng buộc kiểu {@code LocalDate}/{@code LocalTime} từ file cấu hình phụ
 * thuộc vào định dạng mặc định của bộ chuyển đổi, và một biến môi trường rỗng ({@code APP_CRM_CAMPAIGN_WARMUP_START=})
 * dễ biến thành lỗi khởi động khó hiểu. Chuỗi được phân tích đúng một lần trong {@code CrmBusinessCalendar} và
 * {@code CrmCampaignThrottle}, sai định dạng thì app dừng ngay lúc khởi động kèm tên khoá.</p>
 */
@ConfigurationProperties(prefix = "app.crm")
public record CrmProperties(
        /** Múi giờ nghiệp vụ: "hôm nay", giờ làm việc và mốc warm-up đều tính theo múi giờ này, không theo máy chủ. */
        @DefaultValue("Asia/Ho_Chi_Minh") String zone,
        @DefaultValue Workday workday,
        /** Ngày nghỉ (ISO yyyy-MM-dd), ví dụ các ngày Tết. Thứ 7 và Chủ nhật luôn là ngày nghỉ. */
        @DefaultValue List<String> holidays,
        @DefaultValue Campaign campaign,
        @DefaultValue Meta meta,
        @DefaultValue WhatsApp whatsapp,
        /** Nước mặc định cho khách không ghi nước, và nước dùng lịch/múi giờ gốc ở trên. ISO-2. */
        @DefaultValue("VN") String defaultCountry,
        /** Khu vực → danh sách nước (ISO-2), ví dụ APAC, EU, EMEA. Để giám đốc khu vực và lọc theo khu vực. */
        @DefaultValue Map<String, List<String>> regions,
        /**
         * Thị trường theo nước (khoá ISO-2). Nước không khai báo dùng lịch gốc ({@code zone}, {@code workday},
         * {@code holidays}). Nước {@link #defaultCountry} luôn có, lấy giá trị gốc nếu không khai báo.
         */
        @DefaultValue Map<String, Market> markets) {

    /** WhatsApp tắt, dùng trong test dựng trực tiếp. */
    public static WhatsApp whatsAppOff() {
        return new WhatsApp(false, "log", null, null, null, null, "https://graph.facebook.com/v21.0", 24);
    }

    /**
     * Một thị trường (một nước). Trường để trống thì dùng giá trị gốc của {@link CrmProperties} hoặc mặc định ghi ở từng trường.
     *
     * @param zone        múi giờ IANA; trống = {@link CrmProperties#zone()}
     * @param workday     giờ làm việc; trống = {@link CrmProperties#workday()}
     * @param holidays    ngày nghỉ của nước này (ISO yyyy-MM-dd); trống = không thêm ngày nghỉ riêng
     * @param senderName  tên người gửi thư của thị trường (dùng từ phase thư theo thị trường)
     * @param senderEmail địa chỉ người gửi thư 1-1 của thị trường
     * @param slaHours    số giờ làm việc để phản hồi (mặc định 6)
     * @param quoteEntity pháp nhân in trên báo giá và chân thư
     * @param locale      ngôn ngữ mặc định của thị trường, ví dụ vi, en
     * @param gdpr        true = nước áp dụng GDPR; null = theo danh sách EU/EEA + GB mặc định của CrmMarkets
     */
    public record Market(
            String zone,
            Workday workday,
            List<String> holidays,
            String senderName,
            String senderEmail,
            @DefaultValue("6") int slaHours,
            QuoteEntity quoteEntity,
            String locale,
            Boolean gdpr) {
    }

    /** Pháp nhân bán hàng của một thị trường: tên, địa chỉ, mã số thuế. */
    public record QuoteEntity(String name, String address, String taxId) {
    }

    /** Giờ làm việc dạng HH:mm trong múi giờ CRM. */
    public record Workday(@DefaultValue("08:00") String start, @DefaultValue("17:30") String end) {
    }

    /**
     * Danh mục dùng chung cho các màn hình, trả qua {@code GET /config} để web không phải tự chép.
     *
     * @param lostReasons  gợi ý lý do mất khách (văn bản tự do vẫn được; đây chỉ là lựa chọn nhanh)
     * @param callOutcomes mã kết quả cuộc gọi cho ghi nhanh (web dịch ra nhãn)
     * @param undoSeconds  số giây được hoàn tác sau khi bấm gửi thư 1-1
     */
    public record Meta(
            @DefaultValue({"Chọn đối thủ", "Giá cao", "Chưa có nhu cầu", "Không liên lạc được", "Tự làm nội bộ"}) List<String> lostReasons,
            @DefaultValue({"CONNECTED", "NO_ANSWER", "VOICEMAIL", "WRONG_NUMBER", "CALL_BACK_LATER"}) List<String> callOutcomes,
            @DefaultValue("10") int undoSeconds,
            /**
             * Phase E1: Lead Ads của page Moov đổ thẳng vào CRM. Tắt mặc định để deploy code trước khi cấu hình Page
             * không làm webhook CRM nhận nhầm. Bật cần đủ page-id + page-token và App Meta đã cấu hình.
             */
            @DefaultValue("false") boolean enabled,
            /** ID page Moov sở hữu (không phải page của trung tâm). Rỗng = chưa cấu hình. */
            String pageId,
            /** Page Access Token của page Moov, cấp quyền leads_retrieval. Bí mật: không trả ra API/log. */
            String pageToken) {
    }

    /**
     * Phase E: WhatsApp Cloud API (Meta) vào Hộp thư. {@code log} chỉ ghi log; {@code whatsapp} gọi Graph API.
     *
     * @param phoneNumberId id số gửi của doanh nghiệp (không phải số điện thoại), dùng trong URL gửi tin
     * @param accessToken   system-user token của Meta. Bí mật: không trả ra API/log.
     * @param verifyToken   chuỗi tự đặt, dùng cho bước Meta xác minh webhook (GET hub.verify_token)
     * @param appSecret     App Secret của app Meta, dùng kiểm chữ ký X-Hub-Signature-256
     * @param windowHours   cửa sổ trả lời tin tư vấn sau tin cuối của khách (Cloud API mặc định 24 giờ)
     */
    public record WhatsApp(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("log") String provider,
            String phoneNumberId,
            String accessToken,
            String verifyToken,
            String appSecret,
            @DefaultValue("https://graph.facebook.com/v21.0") String apiBaseUrl,
            @DefaultValue("24") int windowHours) {
    }

    /**
     * Tốc độ gửi thư chiến dịch.
     *
     * @param perMinute   trần số thư chiến dịch trong 60 giây gần nhất
     * @param warmupStart ngày bắt đầu làm nóng domain gửi (ISO, rỗng = chưa đặt)
     * @param dailyCaps   trần mỗi ngày theo số ngày kể từ {@code warmupStart}; qua hết danh sách thì giữ mức cuối
     */
    public record Campaign(
            @DefaultValue("40") int perMinute,
            String warmupStart,
            @DefaultValue({"150", "250", "400", "700", "1000", "1500", "2000"}) List<Integer> dailyCaps) {
    }
}
