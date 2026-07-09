package com.moovpark.moovparkbackend.models.enums;

/** Chỉ số KPI đặt chỉ tiêu được. */
public enum KpiMetric {
    WON_COUNT,     // Số lead chốt trong tháng
    REVENUE,       // Doanh thu quy đổi (Σ expected_value khi WON)
    CONVERT_RATE   // Tỷ lệ chốt (%) — WON / tổng lead cohort
}
