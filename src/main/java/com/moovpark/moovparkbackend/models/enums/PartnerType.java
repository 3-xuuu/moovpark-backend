package com.moovpark.moovparkbackend.models.enums;

/**
 * Phân loại đối tác trong hệ thống MoovPark.
 */
public enum PartnerType {
    CENTER,     // Trung tâm điều hành — tương đương bảng Centers
    PARTNER,    // Đối tác/Chi nhánh trực thuộc — tương đương bảng Partners
    COMPLEX,    // Tổ hợp đa khu vực (Hyper Licensing) — edutainment, ticketing, zones
    MOOVPASS    // Đơn vị cung cấp MoovPass — tương đương bảng PartnerMoovPasses
}
