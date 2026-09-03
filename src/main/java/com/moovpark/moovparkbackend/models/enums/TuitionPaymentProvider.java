package com.moovpark.moovparkbackend.models.enums;

/**
 * TuitionPaymentProvider — vendor thu học phí PER-TENANT mà 1 center tự kết
 * nối (khác hẳn {@code services.payment.PaymentProvider} = VNPAY/Stripe,
 * merchant CỦA MoovPark cho subscription).
 *
 * WHY chỉ PAYOS + VNPAY có implementation, SEPAY/CASSO chỉ là tên dự phòng?
 * -> Chưa có tài khoản SePay/Casso thật để verify — thêm giá trị enum trước
 *    (để schema/UI sẵn chỗ chọn) nhưng {@link com.moovpark.moovparkbackend
 *    .services.payment.TuitionPaymentGatewayResolver} sẽ throw rõ ràng nếu
 *    center chọn 1 provider chưa có bean implementation, không âm thầm treo.
 */
public enum TuitionPaymentProvider {
    PAYOS,
    /**
     * Merchant VNPAY RIÊNG của từng center — thêm 2026-09-03.
     *
     * <p>KHÔNG liên quan tới {@code services.payment.PaymentProvider.VNPAY}: cái đó
     * là merchant của MoovPark thu tiền subscription, cái này là hợp đồng VNPAY của
     * chính trung tâm để thu học phí về tài khoản của họ. Trùng tên vendor, khác
     * hoàn toàn dòng tiền. Implementation: {@code VnPayTuitionGateway}.</p>
     */
    VNPAY,
    SEPAY,
    CASSO
}
