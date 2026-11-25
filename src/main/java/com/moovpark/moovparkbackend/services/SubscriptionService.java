package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo;
import com.moovpark.moovparkbackend.dto.request.PromoRequests.ValidatePromoRequest;
import com.moovpark.moovparkbackend.dto.response.PromoResponses.PromoValidation;
import com.moovpark.moovparkbackend.dto.response.PublicInvoiceResponses.InvoiceRequestView;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.services.payment.dto.CheckoutPreparation;

import java.util.List;

/**
 * SubscriptionService — business logic về plan, pricing, quota.
 *
 * KHÔNG chứa logic gọi payment gateway (đã move sang PaymentService).
 * Chỉ expose 2 nhóm method:
 *   • Public reads (overview, preview)
 *   • Internal API cho PaymentService orchestrator (prepare + apply)
 */
public interface SubscriptionService {

    /** Overview: gói hiện tại + danh sách tất cả gói với pricing. */
    SubscriptionOverview getOverview(Integer partnerId);

    /**
     * Preview giá top-up trước khi user confirm — read-only.
     *
     * WHY endpoint preview tách riêng?
     * -> FE cần show "+3 partner = X đồng/ngày × Y ngày = Z" realtime mỗi khi
     *    slider đổi. Nếu chỉ có endpoint checkout, phải tạo invoice thật → bad UX.
     */
    TopUpPreview previewTopUp(int additionalPartners, Integer partnerId);

    /** Preview top-up block HS (mỗi block 500 HS) — prorate theo ngày còn lại. */
    StudentTopUpPreview previewStudentTopUp(int additionalBlocks, Integer partnerId);

    // ──────────────────── INTERNAL API cho PaymentService ────────────────────

    /**
     * Build invoice + pricing snapshot cho UPGRADE flow — KHÔNG save, KHÔNG gọi gateway.
     *
     * WHY tách "prepare" khỏi "execute checkout"?
     * -> SubscriptionService chỉ lo business (validate, tính giá). PaymentService
     *    quyết định save invoice + gọi gateway nào. Tách giúp đổi gateway không
     *    đụng business + dễ unit test (mock gateway).
     */
    CheckoutPreparation prepareUpgradeCheckout(Partner partner, String planName,
                                                BillingPeriod billingPeriod,
                                                Integer centerCount,
                                                InvoiceInfo invoiceInfo,
                                                String promoCode,
                                                String aiAddonTier,
                                                List<String> flexibleAddonCodes,
                                                boolean talentRenewalTermsAccepted,
                                                String talentTermsVersion,
                                                String orderId);

    /** Build invoice + prorated calc cho TOP-UP flow — không save, không gọi gateway. */
    CheckoutPreparation prepareTopUpCheckout(Partner partner, int additionalPartners,
                                             String promoCode, String orderId);

    /** Build invoice + prorated calc cho TOP-UP block HS — không save, không gọi gateway. */
    CheckoutPreparation prepareStudentTopUpCheckout(Partner partner, int additionalBlocks,
                                                    String promoCode, String orderId);

    /** Build invoice tháng cho một tier Moov AI; entitlement chỉ bật sau callback PAID. */
    CheckoutPreparation prepareAiAddonCheckout(Partner partner, String tier, String orderId);

    /** Build a one-month checkout for a paid flexible add-on renewal. */
    CheckoutPreparation prepareFlexibleAddonCheckout(Partner partner, String addonCode, String orderId);

    /** Build invoice cho credit one-off theo số lượng; grant 12 tháng chỉ tạo sau callback PAID. */
    CheckoutPreparation prepareAiCreditCheckout(Partner partner, int credits, String orderId);

    /** Build invoice nạp ví phí Talent; số dư chỉ cộng sau callback PAID. */
    CheckoutPreparation prepareTalentWalletCheckout(Partner partner, long amount, String orderId,
                                                    com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo invoiceInfo);

    /**
     * Validate + preview mức giảm của 1 mã cho đơn của partner — read-only.
     *
     * WHY ở SubscriptionService thay vì PromoService?
     * -> Cần tính lại base total (logic plan/top-up nằm ở đây) RỒI mới áp promo →
     *    preview === checkout. PromoService chỉ nhận baseAmount đã tính.
     */
    PromoValidation previewPromo(Integer partnerId, ValidatePromoRequest request);

    /**
     * Mark invoice = PAID + thực thi business (upgrade plan hoặc top-up quota).
     * Idempotent: invoice đã PAID → trả ALREADY_PROCESSED.
     */
    CallbackResult applyPaidInvoice(String orderId, String transactionId);

    /** Mark invoice = CANCELLED/FAILED (user huỷ ở gateway hoặc payment fail). */
    CallbackResult markInvoiceTerminal(String orderId, String terminalStatus,
                                        String transactionId, String reason);

    /**
     * Cổng báo invoice ĐÃ PAID bị hoàn tiền TOÀN BỘ (refund/chargeback): đánh dấu
     * REFUNDED (doanh thu chỉ đếm PAID nên tự loại ra) + huỷ/thu hồi hoa hồng affiliate.
     * KHÔNG tự hạ gói — xem javadoc impl. Idempotent.
     *
     * @return {@code true} nếu lần gọi này thật sự chuyển invoice sang REFUNDED
     */
    boolean applyRefund(String orderId, String reason);

    // ──────────────────── CENTER tự xem/quản lý hóa đơn subscription ────────────────────

    /** Lịch sử mua gói (subscription invoices) của chính partner/center đang đăng nhập. */
    List<InvoiceRequestView> getMySubscriptionInvoices(Integer partnerId);

    /**
     * Center tự yêu cầu xuất hóa đơn ngay trong dashboard (không cần link email).
     * Guard ownership: đơn phải thuộc partnerId này. Cùng guard PAID/ISSUED như đường token.
     */
    InvoiceRequestView submitInvoiceRequestAsPartner(Integer partnerId, String orderId, InvoiceInfo info);

    /**
     * Schedule a downgrade for the end of the current period (never immediate).
     * Blocked when current usage exceeds the target plan limits.
     */
    DowngradeScheduled scheduleDowngrade(Integer partnerId, String targetPlanName);

    /** PDF receipt of one of the partner's own subscription invoices (ownership enforced). */
    byte[] renderMyInvoicePdf(Integer partnerId, String orderId);
}
