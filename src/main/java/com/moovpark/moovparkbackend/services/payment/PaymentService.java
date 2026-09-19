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

    /** Tạo checkout VNPAY cho pack Moov AI one-off. */
    CheckoutResult initAiCreditPackCheckout(Integer partnerId, String packCode,
                                            BigDecimal quotedFxRate, String clientIp);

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
}
