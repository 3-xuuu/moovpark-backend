package com.moovpark.moovparkbackend.models.enums;

/**
 * TuitionPaymentProvider — vendor thu học phí PER-TENANT mà 1 center tự kết
 * nối (khác hẳn {@code services.payment.PaymentProvider} = VNPAY/Stripe,
 * merchant CỦA MoovPark cho subscription).
 *
 * WHY chỉ PAYOS có implementation, SEPAY/CASSO chỉ là tên dự phòng?
 * -> Chưa có tài khoản SePay/Casso thật để verify — thêm giá trị enum trước
 *    (để schema/UI sẵn chỗ chọn) nhưng {@link com.moovpark.moovparkbackend
 *    .services.payment.TuitionPaymentGatewayResolver} sẽ throw rõ ràng nếu
 *    center chọn 1 provider chưa có bean implementation, không âm thầm treo.
 */
public enum TuitionPaymentProvider {
    PAYOS,
    SEPAY,
    CASSO
}
