package com.moovpark.moovparkbackend.models.enums;

/** Cách tính BASE của hợp đồng lương. PER_SESSION chỉ dành cho giáo viên (có lịch dạy). */
public enum PayrollPayType {
    /** base_amount = lương tháng cố định. */
    MONTHLY,
    /** base_amount = đơn giá/buổi; BASE kỳ = số buổi dạy trong tháng × đơn giá. */
    PER_SESSION
}
