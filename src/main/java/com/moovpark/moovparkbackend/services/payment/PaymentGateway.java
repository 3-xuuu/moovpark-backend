package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitRequest;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitResult;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;

import java.util.Map;

/**
 * PaymentGateway — Strategy interface cho mọi cổng thanh toán.
 *
 * WHY Strategy Pattern?
 * -> Tuân thủ Open/Closed Principle: thêm provider mới (Momo, DragonPay, Billplz)
 *    chỉ cần tạo class implements + đăng ký bean, KHÔNG sửa code business hay
 *    if/else trong SubscriptionService. Đây là điểm yếu lớn nhất của code cũ:
 *    SubscriptionService chứa cả VNPAY logic lẫn Stripe logic → vi phạm SRP.
 *
 * WHY method `provider()` trả enum?
 * -> Spring sẽ inject `List<PaymentGateway>` vào resolver. Resolver dùng
 *    provider() để build Map<PaymentProvider, PaymentGateway> tự động —
 *    KHÔNG cần @Qualifier hay constructor inject từng bean.
 *
 * Lifecycle 1 đơn hàng:
 *   1. business → gateway.createCheckout(req)   → trả URL cho FE redirect
 *   2. user thanh toán trên gateway
 *   3. gateway → BE callback/IPN
 *   4. controller → gateway.verifyCallback(params) → PaymentVerification chuẩn
 *   5. business switch trên Outcome enum → cập nhật DB
 */
public interface PaymentGateway {

    /** Định danh provider cụ thể của implementation này. */
    PaymentProvider provider();

    /**
     * Tạo checkout URL cho user redirect sang gateway.
     *
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException khi config thiếu hoặc gateway từ chối
     */
    PaymentInitResult createCheckout(PaymentInitRequest request);

    /**
     * Verify chữ ký + parse payload từ callback/IPN.
     *
     * WHY trả PaymentVerification thay vì throw exception khi invalid?
     * -> Controller IPN endpoint phải LUÔN trả 200 OK cho VNPAY (theo spec),
     *    kèm RspCode trong body. Throw exception → Spring trả 500 → VNPAY
     *    retry IPN vô tận. Return value pattern an toàn hơn.
     *
     * @param rawParams Toàn bộ params từ callback (không filter trước)
     */
    PaymentVerification verifyCallback(Map<String, String> rawParams);
}
