package com.moovpark.moovparkbackend.models.enums;

/** PENDING → PAID (webhook verify khớp amount) | CANCELLED (huỷ tay/hết hạn). */
public enum TuitionPaymentIntentStatus {
    PENDING,
    PAID,
    CANCELLED
}
