package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO cho luồng phụ huynh XIN nạp buổi + staff DUYỆT (docs/TUITION_PLAN.md Pha 3).
 */
public class MoovPassTopUpResponses {

    /**
     * Báo giá THAM KHẢO hiện cho phụ huynh trước khi bấm "Xin nạp buổi" — KHÔNG
     * phải giá đã chốt. Giá thật do staff snapshot lúc duyệt
     * ({@code MoovPassTopUpRequest.unitPrice}), có thể khác con số này nếu bảng
     * giá đổi giữa lúc xin và lúc duyệt.
     *
     * @param available       trung tâm có bán thêm buổi cho thẻ này không. False khi
     *                        thẻ không phải Session Pass, hoặc trung tâm chưa khai
     *                        {@code price_per_session} trong bảng giá MoovPass
     * @param reason          lý do không mua được, để app hiện đúng câu thay vì ẩn
     *                        nút một cách khó hiểu. Null khi available
     * @param pricePerSession đơn giá 1 buổi tại thời điểm hỏi — chỉ để hiển thị
     * @param currencyCode    đồng tiền của đơn giá
     * @param remainingSessions số buổi còn lại trên thẻ, để app hiện ngữ cảnh
     */
    public record TopUpQuote(
            boolean available,
            String reason,
            BigDecimal pricePerSession,
            String currencyCode,
            int remainingSessions
    ) {}

    /**
     * 1 dòng lịch sử/hàng chờ nạp buổi — dùng chung cho cả màn app phụ huynh
     * (lịch sử xin) và màn admin (hàng chờ duyệt).
     *
     * @param approvedSessions/unitPrice/baseAmount/totalAmount đều NULL khi
     *        status=PENDING — chưa có giá nào được chốt.
     * @param studentId học viên sở hữu thẻ (NULL nếu thẻ không gắn học viên); dùng để đọc số dư tín dụng học phí.
     */
    public record TopUpRequestSummary(
            Integer id,
            Integer moovPassKeyId,
            String keyCode,
            String studentName,
            Integer requestedSessions,
            Integer approvedSessions,
            BigDecimal unitPrice,
            String currencyCode,
            BigDecimal baseAmount,
            BigDecimal discountAmount,
            String discountReason,
            BigDecimal totalAmount,
            String status,
            String rejectReason,
            LocalDateTime requestedAt,
            LocalDateTime approvedAt,
            Integer studentId
    ) {}
}
