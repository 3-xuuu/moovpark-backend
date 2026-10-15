package com.moovpark.moovparkbackend.models.enums;

/** Vòng đời một cam kết đầu ra (V73). */
public enum GuaranteeStatus {
    /** Đã chốt hoàn thành khoá, đang chờ kết quả đầu ra. */
    TRACKING,
    /** Đạt đầu ra. */
    ACHIEVED,
    /** Chưa đạt đầu ra nhưng đủ điều kiện: có quyền học lại miễn phí còn hạn. */
    RETAKE_GRANTED,
    /** Chưa đạt đầu ra và thiếu điều kiện của cam kết: không có quyền học lại. */
    NOT_ELIGIBLE,
    /** Đã dùng quyền học lại (đã xếp lớp 0 đồng). */
    REDEEMED,
    /** Quá hạn nộp kết quả hoặc quá hạn dùng quyền học lại. */
    EXPIRED
}
