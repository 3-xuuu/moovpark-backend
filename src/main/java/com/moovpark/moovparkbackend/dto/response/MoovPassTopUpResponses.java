package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;

/**
 * Báo giá nạp thêm buổi cho thẻ Session Pass — phụ huynh xem trước khi bấm trả
 * (docs/TUITION_PLAN.md Pha 3).
 */
public class MoovPassTopUpResponses {

    /**
     * @param available       trung tâm có bán thêm buổi cho thẻ này không. False khi
     *                        thẻ không phải Session Pass, hoặc trung tâm chưa khai
     *                        {@code price_per_session} trong bảng giá MoovPass
     * @param reason          lý do không mua được, để app hiện đúng câu thay vì ẩn
     *                        nút một cách khó hiểu. Null khi available
     * @param pricePerSession đơn giá 1 buổi tại thời điểm hỏi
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
}
