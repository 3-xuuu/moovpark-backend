package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại giảm giá của 1 promo code.
 *
 * PERCENT — giảm theo phần trăm (vd -20%), có thể kèm trần giảm tối đa.
 * FIXED   — giảm số tiền cố định theo currency (vd -500.000đ / -S$5).
 */
public enum PromoDiscountType {
    PERCENT,
    FIXED
}
