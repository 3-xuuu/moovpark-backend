package com.moovpark.moovparkbackend.services.payment;

/**
 * PaymentProvider — định danh từng cổng thanh toán.
 *
 * WHY enum thay vì String?
 * -> Type-safe khi resolve gateway. Compiler bắt sai chính tả ngay,
 *    String thì runtime mới biết (vd "vnpay" vs "VNPay").
 */
public enum PaymentProvider {
    VNPAY,
    STRIPE,
    PAYPAL
}
