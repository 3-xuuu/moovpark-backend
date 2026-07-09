package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời một lead phụ huynh (phễu tư vấn tuyển sinh).
 * NEW → CONTACTED → CONSULTED → TRIAL → WON, hoặc rẽ LOST bất kỳ lúc nào.
 */
public enum LeadStage {
    NEW,        // Vừa vào, chưa liên hệ
    CONTACTED,  // Đã gọi/nhắn lần đầu
    CONSULTED,  // Đã tư vấn gói/khoá
    TRIAL,      // Đang cho học thử
    WON,        // Chốt — đóng tiền, thành học viên
    LOST        // Mất — chọn nơi khác / không phản hồi
}
