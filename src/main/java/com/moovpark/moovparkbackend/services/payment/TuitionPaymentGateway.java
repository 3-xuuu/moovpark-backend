package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;

import java.math.BigDecimal;
import java.util.Map;

/**
 * TuitionPaymentGateway — Strategy interface cho cổng thu HỌC PHÍ mà 1 CENTER
 * tự kết nối tài khoản riêng (PayOS/VNPAY thu VND, Stripe cho center quốc tế).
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
 *    của PayOS khác hẳn secret-key/webhook-secret của Stripe). Caller
 *    (TuitionPaymentGatewayResolver) chỉ decrypt JSON rồi đưa nguyên map; từng
 *    implementation tự biết field nào cần đọc bằng key gì.
 */
public interface TuitionPaymentGateway {

    /**
     * {@code errorCode} của {@link BusinessException} khi không tạo được link thanh toán
     * online: chưa kết nối cổng, cổng tạm ngưng, hoặc vendor từ chối/không phản hồi.
     *
     * <p><b>WHY một mã chung thay vì chuyển tiếp lời vendor?</b> App phụ huynh dịch theo
     * mã này sang đủ 8 ngôn ngữ — với phụ huynh cả 3 ca đều là "chưa trả online được,
     * chuyển khoản hoặc liên hệ trung tâm". Message đi kèm chỉ là tiếng Anh cho staff/log
     * và KHÔNG chứa nguyên văn vendor: PayOS trả desc tiếng Việt, từng hiện thẳng lên app
     * phụ huynh ở mọi ngôn ngữ.</p>
     */
    String ERROR_GATEWAY_UNAVAILABLE = "PAYMENT_GATEWAY_UNAVAILABLE";

    TuitionPaymentProvider provider();

    /**
     * Vendor này thu được đồng tiền đó không?
     *
     * <p><b>WHY nằm ở gateway chứ không phải một hằng số dùng chung?</b> Trước khi
     * có Stripe, mọi vendor đều chỉ thu VND nên guard {@code !"VND".equals(...)}
     * bị viết cứng rải rác ở 3 service (charge/registration/guest-order). Thêm một
     * vendor đa tiền tệ mà giữ cách đó thì phải sửa đúng cả 3 chỗ và bất kỳ chỗ nào
     * quên là phụ huynh bấm nút rồi vỡ giữa chừng ở tầng vendor. Hỏi chính gateway
     * đang được resolve là cách duy nhất không thể quên.</p>
     *
     * <p>Mặc định = CHỈ VND (đúng cho PayOS và VNPAY). Vendor đa tiền tệ override.</p>
     */
    default boolean supportsCurrency(String currencyCode) {
        return "VND".equalsIgnoreCase(currencyCode);
    }

    /**
     * Quy đổi số tiền (đơn vị CHÍNH, như lưu trong DB) sang con số vendor thật sự
     * làm việc — và cũng là con số vendor sẽ báo ngược lại ở
     * {@link PaymentVerification#paidAmount()}.
     *
     * <p><b>WHY để gateway tự quy đổi thay vì caller nhân/chia sẵn?</b> Bảng
     * "currency nào không có phần lẻ" KHÔNG giống nhau giữa các vendor. Ví dụ
     * {@code CurrencyResolver.minorUnitsPerMajor} (bảng nội bộ, dùng cho lương/
     * hoa hồng) coi IDR là 0 chữ số thập phân, còn Stripe coi IDR là 2 chữ số.
     * Dùng chung một bảng cho cả hai mục đích là sai số tiền đúng 100 lần, không
     * lỗi, không log — chỉ thấy khi tiền đã chạy. Mỗi gateway giữ bảng của vendor
     * mình là ranh giới đúng.</p>
     *
     * <p>Mặc định = VND nguyên đồng (PayOS nhận thẳng; VNPAY nhân thêm 100 ở
     * tầng riêng của nó vì {@code vnp_Amount} = VND × 100).</p>
     *
     * @throws BusinessException khi số tiền có phần lẻ mà đồng tiền không cho phép
     */
    default long toVendorAmount(BigDecimal amount, String currencyCode) {
        if (amount == null) {
            throw new BusinessException("Payment amount is missing.");
        }
        try {
            // stripTrailingZeros trước: 500000.00 là VND hợp lệ, 500000.50 thì không.
            return amount.stripTrailingZeros().setScale(0).longValueExact();
        } catch (ArithmeticException ex) {
            throw new BusinessException("Amount " + amount.toPlainString() + " "
                    + currencyCode + " is invalid — this currency has no minor unit.");
        }
    }

    /** @throws BusinessException khi credential thiếu/sai hoặc vendor từ chối */
    TuitionCheckoutResult createCheckout(TuitionCheckoutRequest request, Map<String, String> credentials);

    /**
     * Huỷ link thanh toán phía vendor để phụ huynh không trả được nữa (docs/VONG_DOI_HOC_VIEN_PLAN.md B3). Best-effort: caller
     * gọi SAU khi transaction nghiệp vụ đã commit và nuốt mọi lỗi, vì link phía ta đã CANCELLED — tiền vẫn trả vào link vendor chưa
     * huỷ được rơi vào "tiền chưa áp được" chứ không biến mất. Mặc định không làm gì: VNPAY không có API huỷ, link tự hết hạn.
     */
    default void cancelCheckout(String orderCode, String paymentLinkId, Map<String, String> credentials) {
    }

    /**
     * Verify webhook từ vendor → PaymentVerification chuẩn (tái dùng type đã
     * có, cross-gateway, xem PaymentVerification javadoc — không cần type
     * riêng cho tuition vì shape outcome giống hệt).
     *
     * @param rawPayload payload thô từ webhook. Shape tuỳ vendor và do CONTROLLER
     *                   quyết định — PayOS nhận JSON đã parse (SDK tự làm việc với
     *                   {@code Object}), VNPAY nhận {@code Map} query param, Stripe
     *                   BẮT BUỘC nhận {@link com.moovpark.moovparkbackend.services
     *                   .payment.dto.StripeWebhookPayload} vì chữ ký của Stripe ký
     *                   trên CHUỖI BYTE GỐC — parse rồi serialize lại là hỏng chữ ký.
     */
    PaymentVerification verifyWebhook(Object rawPayload, Map<String, String> credentials);

    /**
     * Đối soát chủ động — dùng khi webhook miss (mirror TransactionQueryable).
     *
     * @param orderCode     mã đơn PHÍA TA ({@code TuitionPaymentIntent.id} dạng chuỗi).
     *                      PayOS/VNPAY tra cứu bằng chính mã này.
     * @param paymentLinkId định danh đơn PHÍA VENDOR ({@code TuitionPaymentIntent
     *                      .paymentLinkId}, lưu lúc tạo checkout). BẮT BUỘC cho Stripe:
     *                      Checkout Session KHÔNG tra cứu được theo
     *                      {@code client_reference_id} (Stripe không hỗ trợ filter/search
     *                      trên trường đó) nên chỉ còn đường {@code Session.retrieve(id)}.
     *                      PayOS/VNPAY bỏ qua tham số này.
     * @param createdAt     thời điểm TẠO đơn gốc. PayOS/Stripe không cần, nhưng VNPAY
     *                      BẮT BUỘC có {@code vnp_TransactionDate} để dựng chuỗi ký lệnh
     *                      {@code querydr} — thiếu là VNPAY báo "không tìm thấy giao dịch".
     *
     * <p>Cả hai tham số định danh nằm ở interface thay vì để implementation tự đọc DB:
     * gateway là adapter, không được phụ thuộc ngược vào tầng persistence (cùng nguyên
     * tắc đã ghi ở {@link TransactionQueryable}).</p>
     */
    PaymentVerification queryPaymentLink(String orderCode, String paymentLinkId,
                                          java.time.LocalDateTime createdAt,
                                          Map<String, String> credentials);
}
