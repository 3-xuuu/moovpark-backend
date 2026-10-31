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
        @DefaultValue Campaign campaign) {

    /** Giờ làm việc dạng HH:mm trong múi giờ CRM. */
    public record Workday(@DefaultValue("08:00") String start, @DefaultValue("17:30") String end) {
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
