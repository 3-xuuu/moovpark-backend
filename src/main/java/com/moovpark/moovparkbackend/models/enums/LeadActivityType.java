package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại việc SALES đã làm với một lead — nhật ký chăm sóc.
 *
 * <p>Khác {@link LeadStage}: stage là TRẠNG THÁI hiện tại của lead, activity là
 * HÀNH ĐỘNG đã thực hiện. Một lead ở stage CONSULTED có thể đã trải qua 5 cuộc
 * gọi và 2 lần nhắn Zalo — stage không kể được câu chuyện đó, activity thì có.</p>
 */
public enum LeadActivityType {
    CALL,       // Gọi điện
    ZALO,       // Nhắn Zalo / tin nhắn
    EMAIL,      // Gửi email
    MEETING,    // Gặp trực tiếp / tư vấn tại trường
    NOTE;       // Ghi chú nội bộ — KHÔNG phải chạm tới phụ huynh

    /**
     * Có phải hành động thực sự CHẠM tới phụ huynh không.
     *
     * <p>WHY: response-time KPI đo "bao lâu sau khi lead vào thì có người liên hệ".
     * Một ghi chú nội bộ ("lead này có vẻ tiềm năng") không phải liên hệ — tính nó
     * vào sẽ khiến mọi SALES chỉ cần gõ ghi chú là đạt chỉ tiêu phản hồi.</p>
     */
    public boolean isContact() {
        return this != NOTE;
    }
}
