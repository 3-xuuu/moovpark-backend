package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CheckoutResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.payment.PaymentAuditLogger;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.TransactionQueryable;
import com.moovpark.moovparkbackend.services.payment.PaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.PaymentService;
import com.moovpark.moovparkbackend.services.payment.SettlementConverter;
import com.moovpark.moovparkbackend.services.payment.dto.CheckoutPreparation;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitRequest;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitResult;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.math.BigDecimal;
import java.util.List;

/**
 * Orchestrator: SubscriptionService (business) × PaymentGateway (adapter).
 *
 * WHY giữ PaymentService riêng SubscriptionService?
 * -> SubscriptionService có thể tồn tại độc lập trong unit test không cần gateway
 *    (mock CheckoutPreparation). PaymentService có thể đổi thuật toán chọn gateway
 *    (vd theo amount, theo region) không đụng business.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    /** Cổng đang dùng không thu được loại tiền của ví Talent (xem initTalentWalletCheckout). */
    public static final String TALENT_WALLET_GATEWAY_UNAVAILABLE = "TALENT_WALLET_GATEWAY_UNAVAILABLE";

    private final SubscriptionService subscriptionService;
    private final PaymentGatewayResolver gatewayResolver;
    private final InvoiceSubscriptionRepository invoiceRepository;
    private final PartnerRepository partnerRepository;
    private final PaymentAuditLogger auditLogger;
    private final SettlementConverter settlementConverter;

    // ──────────────────────────────────────────────────────────────────────────
    // CHECKOUT — UPGRADE
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    @Transactional
    public CheckoutResult initSubscriptionCheckout(Integer partnerId, String planName,
                                                    BillingPeriod billingPeriod,
                                                    Integer centerCount,
                                                    InvoiceInfo invoiceInfo,
                                                    String promoCode,
                                                    String aiAddonTier,
                                                    List<String> flexibleAddonCodes,
                                                    boolean talentRenewalTermsAccepted,
                                                    String talentTermsVersion,
                                                    BigDecimal quotedFxRate,
                                                    String clientIp) {
        Partner partner = loadPartner(partnerId);
        PaymentGateway gateway = gatewayResolver.resolveFor(partner);
        String orderId = generateOrderId("SUB", partnerId);

        // Step 1: build invoice + pricing snapshot (business layer)
        CheckoutPreparation prep = subscriptionService.prepareUpgradeCheckout(
                partner, planName, billingPeriod, centerCount, invoiceInfo, promoCode, aiAddonTier,
                flexibleAddonCodes, talentRenewalTermsAccepted, talentTermsVersion, orderId);

        // Step 1b: chỉ quy đổi khi cổng KHÔNG thu được currency niêm yết (đơn USD mà
        // PayPal chưa cấu hình nên rơi về VNPAY). Phải chạy TRƯỚC khi save vì nó ghi đè
        // total_amount/currency trên chính invoice sắp được persist — xem prepareForGateway.
        prep = prepareForGateway(gateway, prep, quotedFxRate);

        // Step 2: persist invoice TRƯỚC khi gọi gateway
        // WHY save trước gateway call?
        // -> Nếu gateway throw, invoice ở PENDING → admin có record để debug + user
        //    không bị charge tiền mà DB không có. Ngược lại gateway thành công mà
        //    save fail → user thanh toán xong DB không biết → tệ hơn.
        invoiceRepository.save(prep.invoice());

        // Step 3: gọi gateway
        PaymentInitResult initResult = gateway.createCheckout(buildGatewayRequest(prep, clientIp, partner));
        persistProviderOrderRef(prep, initResult);

        // Audit chiều khởi tạo (BE→gateway) — yêu cầu go-live VNPAY.
        auditLogger.logInit(gateway.provider().name(), orderId, clientIp, initResult.paymentUrl());

        log.info("Subscription checkout initialized: orderId={}, provider={}, amount={} {}",
                orderId, gateway.provider(), prep.amount(), prep.currency());
        return new CheckoutResult(initResult.paymentUrl(), orderId, providerTag(gateway.provider()));
    }

    // ──────────────────────────────────────────────────────────────────────────
    // CHECKOUT — TOP-UP
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    @Transactional
    public CheckoutResult initTopUpCheckout(Integer partnerId, int additionalPartners,
                                            String promoCode, BigDecimal quotedFxRate,
                                            String clientIp) {
        Partner partner = loadPartner(partnerId);
        PaymentGateway gateway = gatewayResolver.resolveFor(partner);
        String orderId = generateOrderId("TOP", partnerId);

        CheckoutPreparation prep = subscriptionService.prepareTopUpCheckout(
                partner, additionalPartners, promoCode, orderId);
        prep = prepareForGateway(gateway, prep, quotedFxRate);

        invoiceRepository.save(prep.invoice());

        PaymentInitResult initResult = gateway.createCheckout(buildGatewayRequest(prep, clientIp, partner));
        persistProviderOrderRef(prep, initResult);

        // Audit chiều khởi tạo (BE→gateway) — yêu cầu go-live VNPAY.
        auditLogger.logInit(gateway.provider().name(), orderId, clientIp, initResult.paymentUrl());

        log.info("Top-up checkout initialized: orderId={}, provider={}, additional={}, amount={} {}",
                orderId, gateway.provider(), additionalPartners, prep.amount(), prep.currency());
        return new CheckoutResult(initResult.paymentUrl(), orderId, providerTag(gateway.provider()));
    }

    @Override
    @Transactional
    public CheckoutResult initStudentTopUpCheckout(Integer partnerId, int additionalBlocks,
                                                   String promoCode, BigDecimal quotedFxRate,
                                                   String clientIp) {
        Partner partner = loadPartner(partnerId);
        PaymentGateway gateway = gatewayResolver.resolveFor(partner);
        String orderId = generateOrderId("STU", partnerId);

        CheckoutPreparation prep = subscriptionService.prepareStudentTopUpCheckout(
                partner, additionalBlocks, promoCode, orderId);
        prep = prepareForGateway(gateway, prep, quotedFxRate);

        invoiceRepository.save(prep.invoice());

        PaymentInitResult initResult = gateway.createCheckout(buildGatewayRequest(prep, clientIp, partner));
        persistProviderOrderRef(prep, initResult);

        auditLogger.logInit(gateway.provider().name(), orderId, clientIp, initResult.paymentUrl());

        log.info("Student-block top-up checkout initialized: orderId={}, provider={}, blocks={}, amount={} {}",
                orderId, gateway.provider(), additionalBlocks, prep.amount(), prep.currency());
        return new CheckoutResult(initResult.paymentUrl(), orderId, providerTag(gateway.provider()));
    }

    @Override
    @Transactional
    public CheckoutResult initAiAddonCheckout(Integer partnerId, String tier,
                                               BigDecimal quotedFxRate, String clientIp) {
        Partner partner = loadPartner(partnerId);
        PaymentGateway gateway = gatewayResolver.resolveFor(partner);
        String orderId = generateOrderId("AIA", partnerId);

        CheckoutPreparation prep = subscriptionService.prepareAiAddonCheckout(partner, tier, orderId);
        prep = prepareForGateway(gateway, prep, quotedFxRate);
        invoiceRepository.save(prep.invoice());

        PaymentInitResult initResult = gateway.createCheckout(buildGatewayRequest(prep, clientIp, partner));
        persistProviderOrderRef(prep, initResult);
        auditLogger.logInit(gateway.provider().name(), orderId, clientIp, initResult.paymentUrl());

        log.info("AI add-on checkout initialized: orderId={}, tier={}, provider={}, amount={} {}",
                orderId, tier, gateway.provider(), prep.amount(), prep.currency());
        return new CheckoutResult(initResult.paymentUrl(), orderId, providerTag(gateway.provider()));
    }

    @Override
    @Transactional
    public CheckoutResult initFlexibleAddonCheckout(Integer partnerId, String addonCode,
                                                     BigDecimal quotedFxRate, String clientIp) {
        Partner partner = loadPartner(partnerId);
        PaymentGateway gateway = gatewayResolver.resolveFor(partner);
        String orderId = generateOrderId("ADD", partnerId);

        CheckoutPreparation prep = subscriptionService.prepareFlexibleAddonCheckout(
                partner, addonCode, orderId);
        prep = prepareForGateway(gateway, prep, quotedFxRate);
        invoiceRepository.save(prep.invoice());

        PaymentInitResult initResult = gateway.createCheckout(buildGatewayRequest(prep, clientIp, partner));
        persistProviderOrderRef(prep, initResult);
        auditLogger.logInit(gateway.provider().name(), orderId, clientIp, initResult.paymentUrl());
        log.info("Flexible add-on checkout initialized: orderId={}, addon={}, provider={}, amount={} {}",
                orderId, addonCode, gateway.provider(), prep.amount(), prep.currency());
        return new CheckoutResult(initResult.paymentUrl(), orderId, providerTag(gateway.provider()));
    }

    @Override
    @Transactional
    public CheckoutResult initAiCreditCheckout(Integer partnerId, int credits,
                                               BigDecimal quotedFxRate, String clientIp) {
        Partner partner = loadPartner(partnerId);
        PaymentGateway gateway = gatewayResolver.resolveFor(partner);
        String orderId = generateOrderId("AIP", partnerId);
        CheckoutPreparation prep = subscriptionService.prepareAiCreditCheckout(partner, credits, orderId);
        prep = prepareForGateway(gateway, prep, quotedFxRate);
        invoiceRepository.save(prep.invoice());
        PaymentInitResult initResult = gateway.createCheckout(buildGatewayRequest(prep, clientIp, partner));
        persistProviderOrderRef(prep, initResult);
        auditLogger.logInit(gateway.provider().name(), orderId, clientIp, initResult.paymentUrl());
        log.info("AI credit checkout initialized: orderId={}, credits={}, provider={}, amount={} {}",
                orderId, credits, gateway.provider(), prep.amount(), prep.currency());
        return new CheckoutResult(initResult.paymentUrl(), orderId, providerTag(gateway.provider()));
    }

    @Override
    @Transactional
    public CheckoutResult initTalentWalletCheckout(Integer partnerId, long amount,
                                                   com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo invoiceInfo,
                                                   BigDecimal quotedFxRate, String clientIp) {
        return initTalentWalletCheckout(partnerId, amount, invoiceInfo, quotedFxRate, clientIp, null);
    }

    @Override
    @Transactional
    public CheckoutResult initTalentWalletCheckout(Integer partnerId, long amount,
                                                   com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo invoiceInfo,
                                                   BigDecimal quotedFxRate, String clientIp,
                                                   com.moovpark.moovparkbackend.services.payment.dto.CheckoutReturnTarget returnTarget) {
        Partner partner = loadPartner(partnerId);
        PaymentGateway gateway = gatewayResolver.resolveFor(partner);
        String orderId = generateOrderId("TWL", partnerId);
        CheckoutPreparation prep = subscriptionService.prepareTalentWalletCheckout(partner, amount, orderId, invoiceInfo);
        // Ví chốt một loại tiền và ghi có đúng loại đó (TalentWalletService.creditTopUp). Cổng không thu được loại tiền của ví
        // (PayPal tắt, ví USD rơi về VNPAY quy đổi VND) thì từ chối NGAY, trước khi tạo đơn: để tới lúc ghi có mới lỗi là khách đã
        // trả tiền mà ví không lên (TALENT_PLAN B3).
        if (!gateway.acceptsCurrency(prep.currency())) {
            log.warn("Talent wallet checkout blocked: gateway {} does not settle wallet currency {}, partnerId={}",
                    gateway.provider(), prep.currency(), partnerId);
            throw new BusinessException(TALENT_WALLET_GATEWAY_UNAVAILABLE,
                    "Topping up the Center Credit Wallet in " + prep.currency()
                            + " is temporarily unavailable. Please try again later or contact MoovPark support.");
        }
        prep = prepareForGateway(gateway, prep, quotedFxRate);
        invoiceRepository.save(prep.invoice());
        PaymentInitResult initResult = gateway.createCheckout(buildGatewayRequest(prep, clientIp, partner, returnTarget));
        persistProviderOrderRef(prep, initResult);
        auditLogger.logInit(gateway.provider().name(), orderId, clientIp, initResult.paymentUrl());
        log.info("Talent wallet checkout initialized: orderId={}, provider={}, amount={} {}",
                orderId, gateway.provider(), prep.amount(), prep.currency());
        return new CheckoutResult(initResult.paymentUrl(), orderId, providerTag(gateway.provider()));
    }

    // ──────────────────────────────────────────────────────────────────────────
    // CALLBACK / IPN
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    @Transactional
    public CallbackResult handleCallback(PaymentProvider provider, Map<String, String> rawParams) {
        if (provider == PaymentProvider.PAYPAL) {
            CallbackResult early = payPalPrecheck(rawParams == null ? null : rawParams.get(PayPalGateway.KEY_TOKEN));
            if (early != null) return early;
        }
        PaymentGateway gateway = gatewayResolver.resolve(provider);
        PaymentVerification v = gateway.verifyCallback(rawParams);
        return applyVerification(v, provider);
    }

    /**
     * Đọc invoice theo PayPal order id TRƯỚC khi gọi PayPal.
     *
     * <ul>
     *   <li>Token không có trong DB → NOT_FOUND, không tốn request PayPal nào (chặn spam
     *       token rác đốt quota API của ta).</li>
     *   <li>Đã PAID → ALREADY_PROCESSED, không gọi PayPal (F5 trang, webhook lặp).</li>
     *   <li>Đã đóng (EXPIRED/FAILED/CANCELLED/REFUNDED) → KHÔNG capture. Quan trọng nhất
     *       với EXPIRED: khách approve link cũ sau khi job đã đóng đơn thì tiền không bị
     *       trừ, thay vì trừ tiền rồi không giao gói.</li>
     * </ul>
     *
     * @return null = đơn còn PENDING, đi tiếp vào gateway
     */
    private CallbackResult payPalPrecheck(String token) {
        if (token == null || token.isBlank()) return null; // gateway tự trả INVALID
        InvoiceSubscription invoice = invoiceRepository.findFirstByStripeSessionId(token).orElse(null);
        if (invoice == null) {
            log.warn("PayPal callback for unknown order token={}", token);
            return CallbackResult.notFound(token);
        }
        if (providerOf(invoice) != PaymentProvider.PAYPAL) {
            return CallbackResult.invalid("Payment provider mismatch for order " + invoice.getOrderId());
        }
        String status = invoice.getPaymentStatus();
        if ("PAID".equalsIgnoreCase(status)) {
            return CallbackResult.alreadyProcessed(invoice.getOrderId(), invoice.getPlanName());
        }
        if (!"PENDING".equalsIgnoreCase(status)) {
            return CallbackResult.failed(invoice.getOrderId(), "Order is closed: " + status);
        }
        return null;
    }

    @Override
    public void ensureProviderUnchanged(Integer partnerId, String expectedProvider) {
        if (expectedProvider == null || expectedProvider.isBlank()) return;
        PaymentProvider actual = gatewayResolver.resolveFor(loadPartner(partnerId)).provider();
        if (!actual.name().equalsIgnoreCase(expectedProvider.trim())) {
            log.warn("Checkout blocked: provider changed partnerId={} expected={} actual={}",
                    partnerId, expectedProvider, actual);
            throw new BusinessException("The payment method has changed to " + displayName(actual)
                    + ". Please review the new amount and try again.");
        }
    }

    private static String displayName(PaymentProvider provider) {
        return switch (provider) {
            case VNPAY -> "VNPay";
            case PAYPAL -> "PayPal";
            case STRIPE -> "Stripe";
        };
    }

    /**
     * Trạng thái order PayPal nghĩa là khách CHƯA đồng ý trả → đóng được an toàn.
     *
     * <p>WHY KHÔNG có APPROVED? Khách đã đồng ý; capture lỗi (vd INSTRUMENT_DECLINED) vẫn
     * có thể thành công ở lần thử sau. WHY KHÔNG đóng khi capture PENDING? Tiền đã bị giữ,
     * PayPal sẽ báo COMPLETED sau — đóng lúc này là hiện "Hết hạn" sai.</p>
     */
    private static final java.util.Set<String> NEVER_APPROVED_STATES =
            java.util.Set.of("CREATED", "SAVED", "PAYER_ACTION_REQUIRED");

    @Override
    @Transactional
    public boolean expireIfAbandoned(String orderId, String reason) {
        InvoiceSubscription invoice = invoiceRepository.findByOrderId(orderId).orElse(null);
        if (invoice == null || !"PENDING".equalsIgnoreCase(invoice.getPaymentStatus())) {
            return false;
        }
        PaymentProvider provider = providerOf(invoice);
        PaymentGateway gateway = gatewayResolver.resolve(provider);
        if (!(gateway instanceof TransactionQueryable queryable)) {
            return false;
        }
        String providerState;
        if (provider == PaymentProvider.PAYPAL && invoice.getStripeSessionId() == null) {
            // Tạo order PayPal thất bại → khách chưa từng nhận link thanh toán, không có gì
            // để trả. Đóng luôn, khỏi hỏi PayPal.
            providerState = "NO_PROVIDER_ORDER";
        } else {
            // Network I/O TRƯỚC khi khoá row — cùng nguyên tắc với reconcileOrder.
            PaymentVerification v = queryable.queryTransaction(
                    orderId, invoice.getCreatedAt(), null, invoice.getStripeSessionId());
            if (v.outcome() != PaymentVerification.Outcome.INVALID) {
                applyVerification(v, provider); // khách đã trả / cổng báo fail → áp kết cục thật
                return false;
            }
            if (v.rawCode() == null || !NEVER_APPROVED_STATES.contains(v.rawCode())) {
                return false; // lỗi mạng, capture đang chờ, trạng thái lạ → để lần sau
            }
            providerState = v.rawCode();
        }
        InvoiceSubscription locked = invoiceRepository.findByOrderIdForUpdate(orderId).orElse(null);
        if (locked == null || !"PENDING".equalsIgnoreCase(locked.getPaymentStatus())) {
            return false;
        }
        subscriptionService.markInvoiceTerminal(orderId, "EXPIRED", null, reason);
        log.info("Invoice expired: orderId={} providerState={} reason={}", orderId, providerState, reason);
        return true;
    }

    @Override
    @Transactional
    public RefundResult applyRefund(PaymentProvider provider, String orderId, boolean fullyRefunded, String reason) {
        InvoiceSubscription invoice = invoiceRepository.findByOrderIdForUpdate(orderId).orElse(null);
        if (invoice == null || providerOf(invoice) != provider) {
            log.warn("Refund ignored: orderId={} provider={} (invoice missing or other provider)", orderId, provider);
            return new RefundResult(RefundOutcome.IGNORED, orderId, null, null);
        }
        String status = invoice.getPaymentStatus();
        RefundOutcome outcome;
        if ("REFUNDED".equalsIgnoreCase(status)) {
            outcome = RefundOutcome.ALREADY_REFUNDED;
        } else if (!"PAID".equalsIgnoreCase(status)) {
            outcome = RefundOutcome.IGNORED;
        } else if (!fullyRefunded) {
            outcome = RefundOutcome.PARTIAL;
        } else {
            outcome = subscriptionService.applyRefund(orderId, reason)
                    ? RefundOutcome.REFUNDED : RefundOutcome.IGNORED;
        }
        return new RefundResult(outcome, orderId, invoice.getPartnerId(), invoice.getPlanName());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // RECONCILE (querydr) — đối soát chủ động khi IPN miss
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * KHÔNG @Transactional: gọi querydr sang cổng (timeout tới 20s) mà giữ transaction thì
     * giữ luôn 1 connection Hikari suốt thời gian đó -> vài request reconcile song song là
     * cạn pool. Đọc invoice (repo tự mở tx ngắn) -> gọi cổng NGOÀI tx -> tx ngắn để áp kết
     * cục (applyVerification khoá row + applyPaidInvoice idempotent nên vẫn an toàn nếu
     * IPN/job khác đã áp trước).
     */
    @Override
    public CallbackResult reconcileOrder(String orderId, String clientIp) {
        // Đọc bằng EntityManager RIÊNG, đóng ngay: spring.jpa.open-in-view=true + Spring đặt
        // connection handling DELAYED_ACQUISITION_AND_HOLD nên EntityManager của request GIỮ connection
        // tới hết request sau lần chạm DB đầu tiên (kể cả REQUIRES_NEW cũng dùng lại EM đó). Đọc bằng
        // EM của request thì vẫn giữ 1 connection Hikari suốt cú gọi querydr (timeout 20s).
        InvoiceSubscription invoice = readInvoiceDetached(orderId);
        if (invoice == null) {
            throw new ResourceNotFoundException("Invoice not found: " + orderId);
        }

        // Đã PAID thì khỏi đối soát lại (idempotent).
        if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            return CallbackResult.alreadyProcessed(orderId, invoice.getPlanName());
        }

        // Đối soát bằng ĐÚNG cổng đã tạo đơn, không chọn lại theo partner: đơn VNPAY của
        // khách quốc tế tạo trước khi bật PayPal vẫn phải hỏi VNPAY querydr.
        PaymentProvider provider = providerOf(invoice);
        PaymentGateway gateway = gatewayResolver.resolve(provider);

        if (!(gateway instanceof TransactionQueryable queryable)) {
            return CallbackResult.invalid("Reconcile not supported for provider: " + gateway.provider());
        }

        PaymentVerification v = queryable.queryTransaction(
                orderId, invoice.getCreatedAt(), clientIp, invoice.getStripeSessionId());
        log.info("Reconcile orderId={}: outcome={}, msg={}", orderId, v.outcome(), v.message());
        return inShortTransaction(() -> applyVerification(v, provider));
    }

    // Field injection (không vào constructor) để các unit test dựng service thủ công vẫn chạy:
    // null -> chạy thẳng không transaction.
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.transaction.PlatformTransactionManager transactionManager;

    private <T> T inShortTransaction(java.util.function.Supplier<T> work) {
        if (transactionManager == null) {
            return work.get();
        }
        return new org.springframework.transaction.support.TransactionTemplate(transactionManager)
                .execute(status -> work.get());
    }

    @org.springframework.beans.factory.annotation.Autowired
    private jakarta.persistence.EntityManagerFactory entityManagerFactory;

    private InvoiceSubscription readInvoiceDetached(String orderId) {
        if (entityManagerFactory == null) {
            return invoiceRepository.findByOrderId(orderId).orElse(null);
        }
        jakarta.persistence.EntityManager em = entityManagerFactory.createEntityManager();
        try {
            return em.createQuery("select i from InvoiceSubscription i where i.orderId = :o",
                            InvoiceSubscription.class)
                    .setParameter("o", orderId)
                    .getResultStream().findFirst().orElse(null);
        } finally {
            em.close();
        }
    }

    /**
     * Áp dụng 1 PaymentVerification (từ callback/IPN HOẶC querydr) vào invoice.
     *
     * WHY tách riêng? -> handleCallback và reconcileOrder PHẢI dùng chung đúng 1
     * logic xử lý outcome. Nếu copy 2 bản, sửa 1 chỗ quên chỗ kia → lệch hành vi
     * (vd amount-check chỉ chạy ở callback mà không chạy ở reconcile = lỗ hổng).
     *
     * WHY lock row ở ĐÂY (đầu method), KHÔNG phải riêng ở đầu handleCallback/
     * reconcileOrder?
     * -> Đây là điểm hội tụ DUY NHẤT của cả 2 caller, và quan trọng hơn: cả 2
     *    caller đều đã xong MỌI network I/O (gateway.verifyCallback/queryTransaction)
     *    TRƯỚC khi gọi vào đây. Lock ở đây vừa bảo vệ đúng race (IPN × FE callback,
     *    IPN × reconcile job) vừa KHÔNG bao giờ giữ row lock qua 1 lệnh gọi mạng
     *    (Stripe API / VNPAY querydr) — giữ lock qua network call là treo connection
     *    pool nếu gateway chậm/timeout.
     * -> orderId null khi outcome=INVALID (xem PaymentVerification.invalid()) nên
     *    bỏ qua lock cho case này — INVALID vốn không mutate gì.
     *
     * WHY so provider của kết quả với provider của invoice?
     * -> verifyAmount chỉ so CON SỐ, không so tiền tệ: 9.900 ₫ báo về từ VNPAY trùng
     *    số với $99.00 (9900 cents) của một đơn PayPal. Một kết quả chỉ được áp vào
     *    invoice do CHÍNH cổng đó tạo ra.
     */
    private CallbackResult applyVerification(PaymentVerification v, PaymentProvider provider) {
        if (v.outcome() != PaymentVerification.Outcome.INVALID) {
            // Lần chạm DB ĐẦU TIÊN tới row này trong transaction — xem javadoc
            // findByOrderIdForUpdate để hiểu vì sao thứ tự này bắt buộc.
            Optional<InvoiceSubscription> locked = invoiceRepository.findByOrderIdForUpdate(v.orderId());
            if (locked.isPresent() && providerOf(locked.get()) != provider) {
                log.warn("Provider mismatch: orderId={}, invoiceProvider={}, callbackProvider={}",
                        v.orderId(), providerOf(locked.get()), provider);
                return CallbackResult.invalid("Payment provider mismatch for order " + v.orderId());
            }
        }
        return switch (v.outcome()) {
            case SUCCESS -> {
                // Verify amount khớp invoice — defence in depth, gateway đã verify hash
                // nhưng amount tampering là class attack riêng (signature đúng nhưng
                // amount param không có trong hash list).
                CallbackResult amountCheck = verifyAmount(v);
                if (amountCheck != null) yield amountCheck;
                yield subscriptionService.applyPaidInvoice(v.orderId(), v.transactionId());
            }
            case CANCELLED -> subscriptionService.markInvoiceTerminal(
                    v.orderId(), "CANCELLED", v.transactionId(), v.message());
            case FAILED -> subscriptionService.markInvoiceTerminal(
                    v.orderId(), "FAILED", v.transactionId(), v.message());
            case INVALID -> {
                // INVALID = không xác định / chữ ký sai → GIỮ NGUYÊN invoice.
                log.warn("Verification inconclusive/invalid: msg={}", v.message());
                yield CallbackResult.invalid(v.message());
            }
        };
    }

    /**
     * Cross-check amount gateway báo vs amount trong invoice.
     * Trả null nếu OK, trả CallbackResult.amountInvalid() (invoice giữ nguyên PENDING) nếu mismatch.
     */
    private CallbackResult verifyAmount(PaymentVerification v) {
        if (v.paidAmount() == null) return null; // gateway không cung cấp, skip check
        return invoiceRepository.findByOrderId(v.orderId()).map(invoice -> {
            long expected = invoice.getTotalAmount().longValue();
            if (v.paidAmount() != expected) {
                log.warn("Amount mismatch: orderId={}, expected={}, paid={}",
                        v.orderId(), expected, v.paidAmount());
                // KHÔNG khoá FAILED: chữ ký hợp lệ nhưng sai số tiền (vd thanh toán thiếu/dư,
                // hoặc callback replay của link cũ) không được làm hỏng vĩnh viễn invoice —
                // invoice giữ PENDING (tiền vào đúng số sau vẫn áp dụng được, hoặc hết hạn
                // qua job expiry). Chỉ log WARN (đã có ở trên) + audit IPN ở controller với
                // status AMOUNT_INVALID để controller map RspCode 04.
                return CallbackResult.amountInvalid(v.orderId(), expected, v.paidAmount());
            }
            return (CallbackResult) null;
        }).orElse(null);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ──────────────────────────────────────────────────────────────────────────
    private Partner loadPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
    }

    /** partnerId pad tối thiểu 6 chữ số để tạo ranh giới vị trí cố định mà không cần ký tự nối. */
    private static final String PARTNER_ID_PAD = "%06d";

    /**
     * Sinh orderId thống nhất — cũng chính là giá trị vnp_TxnRef gửi sang VNPAY.
     *
     * Format (KHÔNG ký tự nối): {prefix}{partnerIdPad6}{rand8}
     *   prefix       : SUB (upgrade) | TOP (top-up) — 3 ký tự cố định
     *   partnerIdPad6: partnerId pad 0 về tối thiểu 6 chữ số (vd 24 -> "000024")
     *   rand8        : 8 hex đầu của UUID
     *   => vd: "SUB0000240c88e546" (17 ký tự, thuần [A-Za-z0-9])
     *
     * WHY bỏ hẳn delimiter thay vì dùng "_" hay "-"?
     * -> Spec VNPAY quy định vnp_TxnRef là Alphanumeric THUẦN (chỉ chữ + số). Cả "-"
     *    lẫn "_" đều nằm ngoài tập hợp này → loại bỏ mọi ký tự nối là cách duy nhất
     *    đảm bảo tuyệt đối hợp lệ, tránh gateway từ chối hoặc đối soát lệch.
     *
     * WHY pad partnerId cố định 6 chữ số?
     * -> Khi không còn delimiter, ranh giới giữa partnerId và phần random phải suy ra
     *    bằng VỊ TRÍ. Pad cố định giữ độ dài ổn định để (nếu sau này cần) vẫn tách
     *    được. %06d chỉ pad THÊM số 0, không cắt bớt nên partnerId > 6 chữ số vẫn an toàn.
     *
     * WHY UUID 8 ký tự thay vì timestamp millis?
     * -> Tránh collision khi 2 request về cùng millisecond (load test, user double-click).
     *    UUID random 8 char = ~10^12 không gian, đủ an toàn cho scope 1 partner.
     *    substring(0,8) lấy 8 hex đầu của UUID (dấu "-" đầu tiên ở vị trí thứ 9) → sạch.
     */
    private String generateOrderId(String prefix, Integer partnerId) {
        // Provider hiện không nhúng vào orderId vì callback đã biết provider qua endpoint route.
        return prefix + String.format(PARTNER_ID_PAD, partnerId)
                + UUID.randomUUID().toString().substring(0, 8);
    }

    /**
     * Chuẩn bị invoice cho cổng đã chọn: ghi lại provider và chỉ quy đổi sang VND khi
     * cổng không thu được currency niêm yết.
     *
     * <p>Đơn VN (VND → VNPAY) và đơn quốc tế (USD → PayPal) đi thẳng, số tiền thu đúng
     * bằng giá niêm yết. Chỉ khi PayPal tắt và đơn USD rơi về VNPAY mới cần
     * {@link SettlementConverter}. {@code quotedFxRate} = tỷ giá khách đã thấy; thiếu nó
     * thì số tiền trừ có thể khác số đã hiện khi cache tỷ giá hết hạn giữa lúc xem và
     * lúc bấm trả.</p>
     */
    private CheckoutPreparation prepareForGateway(PaymentGateway gateway, CheckoutPreparation prep,
                                                  BigDecimal quotedFxRate) {
        prep.invoice().setPaymentProvider(gateway.provider().name());
        if (gateway.acceptsCurrency(prep.currency())) {
            return prep;
        }
        return settlementConverter.toSettlement(prep, quotedFxRate);
    }

    /**
     * Cổng đã tạo invoice. Invoice cũ (trước cột payment_provider, hoặc instance cũ
     * còn chạy lúc deploy) suy ra theo dấu vết: có Stripe session → STRIPE, còn lại VNPAY.
     */
    private PaymentProvider providerOf(InvoiceSubscription invoice) {
        if (invoice.getPaymentProvider() != null && !invoice.getPaymentProvider().isBlank()) {
            return PaymentProvider.valueOf(invoice.getPaymentProvider().trim().toUpperCase());
        }
        return invoice.getStripeSessionId() != null ? PaymentProvider.STRIPE : PaymentProvider.VNPAY;
    }

    /**
     * WHY truyền Partner vào chỉ để lấy locale?
     * -> Từ khi mọi đơn (kể cả khách quốc tế) đi qua VNPAY, màn hình cổng thanh toán
     *    mặc định hiện TIẾNG VIỆT (VnPayGateway fallback {@code vnp_Locale = "vn"}).
     *    Khách ở Pháp/Mỹ nhìn màn hình tiếng Việt là bỏ giỏ ngay. Đặt "en" cho mọi
     *    partner ngoài VN.
     */
    private PaymentInitRequest buildGatewayRequest(CheckoutPreparation prep, String clientIp, Partner partner) {
        return buildGatewayRequest(prep, clientIp, partner, null);
    }

    private PaymentInitRequest buildGatewayRequest(CheckoutPreparation prep, String clientIp, Partner partner,
                                                   com.moovpark.moovparkbackend.services.payment.dto.CheckoutReturnTarget returnTarget) {
        boolean isVn = partner != null && "VN".equalsIgnoreCase(partner.getCountry());
        return PaymentInitRequest.builder()
                .orderId(prep.invoice().getOrderId())
                .amount(prep.amount())
                .currency(prep.currency())
                .description(prep.description())
                .clientIp(clientIp)
                .locale(isVn ? "vn" : "en")
                .metadata(prep.metadata())
                .returnUrl(returnTarget == null ? null : returnTarget.returnUrl())
                .cancelUrl(returnTarget == null ? null : returnTarget.cancelUrl())
                .build();
    }

    /**
     * Snapshot providerOrderRef (Stripe sessionId / PayPal order id) vào invoice NGAY
     * sau khi gateway tạo checkout thành công — cần cho reconcile sau này (cả Stripe
     * lẫn PayPal chỉ tra lại được theo ID phía họ, không theo orderId nội bộ; xem
     * TransactionQueryable javadoc). No-op cho VNPAY (providerOrderRef luôn null).
     */
    private void persistProviderOrderRef(CheckoutPreparation prep, PaymentInitResult initResult) {
        if (initResult.providerOrderRef() == null) return;
        prep.invoice().setStripeSessionId(initResult.providerOrderRef());
        invoiceRepository.save(prep.invoice());
    }

    /** Map enum → string lowercase để giữ tương thích với FE/contract cũ ("vnpay"/"stripe"/"paypal"). */
    private String providerTag(PaymentProvider provider) {
        return provider.name().toLowerCase();
    }
}
