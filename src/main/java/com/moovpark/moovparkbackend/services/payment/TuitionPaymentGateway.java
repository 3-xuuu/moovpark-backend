package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;

import java.util.Map;

/**
 * TuitionPaymentGateway — Strategy interface cho cổng thu HỌC PHÍ mà 1 CENTER
 * tự kết nối tài khoản riêng (PayOS trước, SePay/Casso sau).
 *
 * WHY KHÔNG dùng chung {@link PaymentGateway}?
 * -> PaymentGateway là merchant CỦA MOOVPARK cho subscription (VNPAY/Stripe,
 *    1 bộ credential toàn hệ thống qua @Value). Interface này là merchant CỦA
 *    TỪNG CENTER — credential khác nhau theo partnerId, KHÔNG inject tĩnh lúc
 *    Spring khởi động mà phải resolve lúc runtime (xem PayOsGateway, nhận
 *    credentials qua tham số thay vì field @Value). 2 dòng tiền hoàn toàn
 *    tách biệt, gộp chung sẽ vừa rối logic vừa rủi ro Spring tự động gom
 *    implementation này vào PaymentGatewayResolver (resolver đó dùng
 *    {@code List<PaymentGateway>} qua constructor injection — nếu class này
 *    cũng implements PaymentGateway, Spring sẽ silently thêm nó vào đó dù
 *    không liên quan gì tới subscription).
 *
 * WHY credentials là Map<String,String> thay vì type riêng từng provider?
 * -> Giữ interface KHÔNG biết gì về shape credential cụ thể (client_id/api_key
 *    của PayOS khác hẳn SePay). Caller (TuitionPaymentGatewayResolver) chỉ
 *    decrypt JSON rồi đưa nguyên map; từng implementation tự biết field nào
 *    cần đọc bằng key gì.
 */
public interface TuitionPaymentGateway {

    TuitionPaymentProvider provider();

    /** @throws com.moovpark.moovparkbackend.exceptions.BusinessException khi credential thiếu/sai hoặc vendor từ chối */
    TuitionCheckoutResult createCheckout(TuitionCheckoutRequest request, Map<String, String> credentials);

    /**
     * Verify webhook từ vendor → PaymentVerification chuẩn (tái dùng type đã
     * có, cross-gateway, xem PaymentVerification javadoc — không cần type
     * riêng cho tuition vì shape outcome giống hệt).
     *
     * @param rawPayload payload thô từ webhook (JSON string, hoặc đã parse
     *                    thành Map tuỳ implementation — PayOS SDK nhận Object).
     */
    PaymentVerification verifyWebhook(Object rawPayload, Map<String, String> credentials);

    /**
     * Đối soát chủ động theo orderCode — dùng khi webhook miss (mirror TransactionQueryable).
     *
     * @param createdAt thời điểm TẠO đơn gốc. PayOS không cần (tra cứu chỉ bằng
     *                  orderCode), nhưng VNPAY BẮT BUỘC có {@code vnp_TransactionDate}
     *                  để dựng chuỗi ký lệnh {@code querydr} — thiếu là VNPAY báo
     *                  "không tìm thấy giao dịch". Tham số nằm ở interface thay vì
     *                  để implementation tự đọc DB: gateway là adapter, không được
     *                  phụ thuộc ngược vào tầng persistence (cùng nguyên tắc đã ghi
     *                  ở {@link TransactionQueryable}).
     */
    PaymentVerification queryPaymentLink(String orderCode, java.time.LocalDateTime createdAt,
                                          Map<String, String> credentials);
}
