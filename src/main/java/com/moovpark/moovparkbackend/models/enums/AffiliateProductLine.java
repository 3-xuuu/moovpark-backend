package com.moovpark.moovparkbackend.models.enums;

/**
 * Dòng sản phẩm affiliate — mỗi dòng có công thức + nhịp trả hoa hồng khác nhau.
 *
 * SAAS_PROFESSIONAL  — hoa hồng % thẳng trên hoá đơn, trả 1 lần (khách mới).
 * MOOVOS_FRANCHISE   — CENTER gói Hyper License, hoa hồng % trên phần
 *                      revenue-share MoovPark thu từ royalty hàng tháng, trả
 *                      định kỳ.
 * MOOVPARK_LICENSING — COMPLEX (park vật lý nhiều khu), CÙNG cơ chế royalty
 *                      hàng tháng như trên nhưng giá trị hợp đồng khác hẳn
 *                      Franchise nên cần % + recurringMonths đàm phán riêng
 *                      (tách khỏi MOOVOS_FRANCHISE 2026-07-31, xem
 *                      AffiliateServiceImpl.accrueRoyalty — chọn rule theo
 *                      PartnerType.COMPLEX/CENTER của partner được referral).
 */
public enum AffiliateProductLine {
    SAAS_PROFESSIONAL,
    MOOVOS_FRANCHISE,
    MOOVPARK_LICENSING
}
