package com.moovpark.moovparkbackend.models.enums;

/** PENDING → PAID (webhook verify khớp amount) | CANCELLED (huỷ tay/hết hạn) | FAILED (cổng báo giao dịch lỗi, TC-C-09). */
public enum TuitionPaymentIntentStatus {
    PENDING,
    PAID,
    CANCELLED,
    FAILED
}
