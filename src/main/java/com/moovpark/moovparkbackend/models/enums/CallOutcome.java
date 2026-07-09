package com.moovpark.moovparkbackend.models.enums;

/**
 * Kết quả một lần liên hệ. Chỉ có nghĩa với {@link LeadActivityType#CALL} và
 * {@link LeadActivityType#MEETING}; các loại khác để null.
 */
public enum CallOutcome {
    ANSWERED,       // Nghe máy, đã nói chuyện
    NO_ANSWER,      // Không bắt máy
    BUSY,           // Máy bận / đang bận, hẹn lại
    CALLBACK_LATER, // Phụ huynh hẹn gọi lại
    WRONG_NUMBER    // Sai số / không phải phụ huynh
}
