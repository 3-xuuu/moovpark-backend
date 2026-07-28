package com.moovpark.moovparkbackend.models.enums;

/**
 * Dòng sản phẩm affiliate — mỗi dòng có công thức + nhịp trả hoa hồng khác nhau.
 *
 * SAAS_PROFESSIONAL — hoa hồng % thẳng trên hoá đơn, trả 1 lần (khách mới).
 * MOOVOS_FRANCHISE  — hoa hồng % trên phần revenue-share MoovPark thu từ
 *                     royalty hàng tháng, trả định kỳ. Chưa wire ở P1 (royalty
 *                     module chưa tồn tại) — xem [[project_royalty_module]].
 */
public enum AffiliateProductLine {
    SAAS_PROFESSIONAL,
    MOOVOS_FRANCHISE
}
