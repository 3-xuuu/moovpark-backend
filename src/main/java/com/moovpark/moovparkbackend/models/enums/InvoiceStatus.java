package com.moovpark.moovparkbackend.models.enums;

public enum InvoiceStatus {
    PENDING,    // Chờ thanh toán
    UPLOADED,   // Đã upload biên lai
    CONFIRMED,  // Đã xác nhận thanh toán
    REJECTED,
    CANCELLED   // Huỷ trước khi thu tiền (TC-E-03)
}
