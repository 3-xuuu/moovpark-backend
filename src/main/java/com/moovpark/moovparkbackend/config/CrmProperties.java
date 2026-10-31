package com.moovpark.moovparkbackend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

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
        @DefaultValue Meta meta) {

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
            @DefaultValue("10") int undoSeconds) {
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
