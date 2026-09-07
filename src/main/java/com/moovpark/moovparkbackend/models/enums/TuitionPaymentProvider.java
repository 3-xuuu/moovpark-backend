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
    /**
     * Tài khoản Stripe RIÊNG của center — thêm 2026-09-07 cho trung tâm ngoài Việt Nam.
     *
     * <p>Mở đúng chỗ nghẽn cũ: PayOS và VNPAY đều CHỈ thu VND, nên center SG/US/AU
     * trước đây không có đường thu online nào. Mô hình chọn là "direct API key"
     * (center tự dán Secret Key + Webhook Signing Secret), KHÔNG phải Stripe Connect —
     * MoovPark không đứng giữa dòng tiền và không thu application fee.
     * Implementation: {@code StripeTuitionGateway}.</p>
     *
     * <p>KHÔNG liên quan tới {@code services.payment.PaymentProvider.STRIPE}: cái đó là
     * merchant của MoovPark thu subscription (1 key toàn hệ thống, đặt vào field static
     * {@code Stripe.apiKey}). Trùng tên vendor, khác hoàn toàn dòng tiền — và khác cả
     * cách nạp credential, xem javadoc StripeTuitionGateway.</p>
     */
    STRIPE,
    SEPAY,
    CASSO
}
