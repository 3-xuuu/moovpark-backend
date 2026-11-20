package com.moovpark.moovparkbackend.models.enums;

public enum TalentClassTakeStatus {
    PENDING,      // Chờ phụ huynh chọn
    CHOSEN,       // Phụ huynh chọn — được xem liên hệ
    DECLINED,     // Phụ huynh bấm "Không phù hợp"
    NOT_SELECTED  // Lớp đã chọn người khác, đã đóng hoặc hết hạn
}
