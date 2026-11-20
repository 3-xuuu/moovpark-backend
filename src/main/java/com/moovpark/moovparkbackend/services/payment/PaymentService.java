package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CheckoutResult;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;

import java.util.Map;
import java.util.List;
import java.math.BigDecimal;

/**
 * PaymentService — orchestrator THỐNG NHẤT cho mọi flow thanh toán.
 *
 * WHY service riêng thay vì SubscriptionService tự gọi gateway?
 * -> Single Responsibility:
 *      • SubscriptionService = business (validate, pricing, plan logic)
 *      • PaymentService     = infrastructure (chọn gateway, save invoice, dispatch callback)
 *      • PaymentGateway     = adapter (build URL, verify signature)
 *    Tách giúp mỗi layer test riêng + đổi 1 lớp không ảnh hưởng các lớp khác.
 *
 * Flow checkout:
 *   1. SubscriptionService.prepareXxxCheckout()  → CheckoutPreparation (invoice draft)
 *   2. PaymentService save invoice
 *   3. PaymentService.resolveGateway(partner)    → VnPayGateway hoặc StripeGateway
 *   4. PaymentService gọi gateway.createCheckout() → URL trả về client
 *
 * Flow callback:
 *   1. Controller route theo provider → PaymentService.handleCallback(provider, params)
 *   2. PaymentService gọi gateway.verifyCallback() → PaymentVerification chuẩn
 *   3. Switch trên Outcome → SubscriptionService.applyPaidInvoice / markInvoiceTerminal
 */
public interface PaymentService {

    /**
     * Tạo checkout cho UPGRADE plan. Gateway tự chọn theo partner.country.
     *
     * @param clientIp     IP của user (cho VNPAY; Stripe ignore) — controller trích từ HttpServletRequest
     * @param quotedFxRate tỷ giá FE đã hiển thị cho khách ở màn xác nhận. Bắt buộc phải
     *                     chuyển tiếp xuống {@code SettlementConverter.toSettlement} để
     *                     khách trả ĐÚNG số tiền đã thấy — xem javadoc hàm đó. Null =
     *                     client cũ, rơi về tỷ giá hiện tại.
     */
    CheckoutResult initSubscriptionCheckout(Integer partnerId, String planName,
                                             BillingPeriod billingPeriod,
                                             Integer centerCount,
                                             InvoiceInfo invoiceInfo,
                                             String promoCode,
                                             String aiAddonTier,
                                             List<String> flexibleAddonCodes,
                                             boolean talentRenewalTermsAccepted,
                                             String talentTermsVersion,
                                             BigDecimal quotedFxRate,
                                             String clientIp);

    /** Tạo checkout TOP-UP Partner slot (proration). Gateway theo country. */
    CheckoutResult initTopUpCheckout(Integer partnerId, int additionalPartners,
                                     String promoCode, BigDecimal quotedFxRate, String clientIp);

    /** Tạo checkout TOP-UP block học viên (mỗi block 500 HS, proration). */
    CheckoutResult initStudentTopUpCheckout(Integer partnerId, int additionalBlocks,
                                            String promoCode, BigDecimal quotedFxRate,
                                            String clientIp);

    /** Tạo checkout add-on Moov AI theo tier server-side. */
    CheckoutResult initAiAddonCheckout(Integer partnerId, String tier,
                                       BigDecimal quotedFxRate, String clientIp);

    /** One-month checkout for Website/Talent after any free period. */
    CheckoutResult initFlexibleAddonCheckout(Integer partnerId, String addonCode,
                                              BigDecimal quotedFxRate, String clientIp);

    /** Tạo checkout cho credit Moov AI one-off theo số lượng. */
    CheckoutResult initAiCreditCheckout(Integer partnerId, int credits,
                                        BigDecimal quotedFxRate, String clientIp);

    /**
     * Tạo checkout nạp ví phí Talent. {@code amount} tính theo đơn vị nhỏ nhất của loại tiền ví (VND đồng / USD cent).
     * Tiền chỉ cộng vào ví sau callback PAID; không có đường hoàn / rút.
     */
    CheckoutResult initTalentWalletCheckout(Integer partnerId, long amount,
                                            com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo invoiceInfo,
                                            BigDecimal quotedFxRate, String clientIp);

    /** Như trên nhưng quay về {@code returnTarget} thay vì URL MoovOS đã cấu hình (null = như cũ). */
    CheckoutResult initTalentWalletCheckout(Integer partnerId, long amount,
                                            com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo invoiceInfo,
                                            BigDecimal quotedFxRate, String clientIp,
                                            com.moovpark.moovparkbackend.services.payment.dto.CheckoutReturnTarget returnTarget);

    /**
     * Xử lý callback/IPN từ gateway.
     *
     * Controller chịu trách nhiệm pick endpoint riêng cho từng provider
     * (vì format params khác nhau), gọi vào đây với rawParams + provider tag.
     */
    CallbackResult handleCallback(PaymentProvider provider, Map<String, String> rawParams);

    /**
     * Đối soát chủ động 1 đơn qua querydr — fallback khi IPN miss.
     *
     * Resolve gateway theo partner của invoice; nếu gateway hỗ trợ
     * {@link TransactionQueryable} thì hỏi cổng kết cục thật rồi áp dụng
     * (mark PAID / FAILED / CANCELLED) dùng CHUNG logic với handleCallback.
     *
     * @param clientIp IP server gọi (null cho job nền → gateway fallback loopback)
     */
    CallbackResult reconcileOrder(String orderId, String clientIp);

    /**
     * Chặn checkout khi cổng thật sự sẽ dùng KHÁC cổng FE đã hiển thị (vd màn xác nhận
     * nói "PayPal, $99" nhưng PayPal vừa bị tắt → sẽ rơi về VNPAY và trừ VND).
     *
     * @param expectedProvider "vnpay" | "paypal" mà FE đã hiện; null = client cũ, bỏ qua
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException khi lệch
     */
    void ensureProviderUnchanged(Integer partnerId, String expectedProvider);

    /**
     * Đối soát lần cuối 1 invoice PENDING cũ; nếu cổng xác nhận khách CHƯA TỪNG đồng ý trả
     * thì đóng EXPIRED. Có kết cục (PAID/FAILED) thì áp kết cục đó. Lỗi mạng / tiền đang
     * chờ duyệt → giữ nguyên, lần chạy sau thử lại.
     *
     * @return true nếu lần gọi này đã chuyển invoice sang EXPIRED
     */
    boolean expireIfAbandoned(String orderId, String reason);

    /** Kết quả xử lý 1 sự kiện hoàn tiền từ cổng. */
    enum RefundOutcome {
        /** Hoàn toàn bộ, invoice vừa chuyển REFUNDED — cần báo admin. */
        REFUNDED,
        /** Hoàn một phần — invoice giữ PAID, chỉ báo admin. */
        PARTIAL,
        /** Đã REFUNDED từ trước (event lặp) — không làm gì. */
        ALREADY_REFUNDED,
        /** Không phải đơn PAID của cổng này — bỏ qua. */
        IGNORED
    }

    record RefundResult(RefundOutcome outcome, String orderId, Integer partnerId, String planName) {}

    /**
     * Áp 1 sự kiện hoàn tiền đã được XÁC MINH với cổng (trạng thái capture đọc từ API cổng,
     * không lấy từ payload webhook).
     *
     * @param fullyRefunded true khi tiền đã quay về khách toàn bộ (REFUNDED/REVERSED)
     */
    RefundResult applyRefund(PaymentProvider provider, String orderId, boolean fullyRefunded, String reason);
}
