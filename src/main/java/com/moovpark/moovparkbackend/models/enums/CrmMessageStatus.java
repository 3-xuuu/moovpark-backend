package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời một thư trong CRM. Hàng QUEUED chính là outbox: {@code CrmOutboxJob} gửi qua Resend rồi
 * chuyển SENT; các trạng thái sau đó do webhook Resend cập nhật.
 */
public enum CrmMessageStatus {
    QUEUED,
    SENT,
    DELIVERED,
    BOUNCED,
    COMPLAINED,
    FAILED,     // Hết số lần thử lại
    CANCELLED,  // Người gửi huỷ trong lúc chờ (Hoàn tác 10 giây hoặc thư hẹn giờ)
    RECEIVED    // Thư khách gửi tới (direction = IN)
}
