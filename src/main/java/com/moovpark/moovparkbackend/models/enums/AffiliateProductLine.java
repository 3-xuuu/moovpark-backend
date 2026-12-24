package com.moovpark.moovparkbackend.models.enums;

/**
 * Dòng sản phẩm affiliate.
 *
 * SAAS_PROFESSIONAL — hoa hồng % trên hoá đơn gói Moov OS đầu tiên của khách mới, trả 1 lần.
 * MOOVOS_FRANCHISE, MOOVPARK_LICENSING — chia royalty hằng tháng, đã đóng 24/12/2026. Giữ giá trị enum
 * để đọc được tỷ lệ cũ trong DB; không tạo tỷ lệ mới.
 */
public enum AffiliateProductLine {
    SAAS_PROFESSIONAL,
    MOOVOS_FRANCHISE,
    MOOVPARK_LICENSING
}
