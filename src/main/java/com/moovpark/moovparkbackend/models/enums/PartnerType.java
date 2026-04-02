package com.moovpark.moovparkbackend.models.enums;

/**
 * Phân loại đối tác trong hệ thống MoovPark.
 * WHY: Gộp 3 bảng .NET (Center, Partner, PartnerMoovPass) thành 1 entity 
 * dùng discriminator, giảm ~60% code lặp.
 */
public enum PartnerType {
    CENTER,     // Trung tâm điều hành — tương đương bảng Centers
    PARTNER,    // Đối tác/Chi nhánh trực thuộc — tương đương bảng Partners
    MOOVPASS    // Đơn vị cung cấp MoovPass — tương đương bảng PartnerMoovPasses
}
