package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CheckoutResult;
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

        // Step 1b: quy đổi giá NIÊM YẾT (USD) sang tiền THỰC THU của cổng (VND).
        // No-op với đơn VN. Phải chạy TRƯỚC khi save vì nó ghi đè total_amount/currency
        // trên chính invoice sắp được persist — xem SettlementConverter javadoc.
        // quotedFxRate = tỷ giá khách đã thấy; thiếu nó thì số tiền trừ có thể khác số
        // đã hiện khi cache tỷ giá hết hạn giữa lúc xem và lúc bấm trả.
        prep = settlementConverter.toSettlement(prep, quotedFxRate);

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
        prep = settlementConverter.toSettlement(prep, quotedFxRate);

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
        prep = settlementConverter.toSettlement(prep, quotedFxRate);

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
        prep = settlementConverter.toSettlement(prep, quotedFxRate);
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
        prep = settlementConverter.toSettlement(prep, quotedFxRate);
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
    public CheckoutResult initAiCreditPackCheckout(Integer partnerId, String packCode,
                                                   BigDecimal quotedFxRate, String clientIp) {
        Partner partner = loadPartner(partnerId);
        PaymentGateway gateway = gatewayResolver.resolveFor(partner);
        String orderId = generateOrderId("AIP", partnerId);
        CheckoutPreparation prep = subscriptionService.prepareAiCreditPackCheckout(partner, packCode, orderId);
        prep = settlementConverter.toSettlement(prep, quotedFxRate);
        invoiceRepository.save(prep.invoice());
        PaymentInitResult initResult = gateway.createCheckout(buildGatewayRequest(prep, clientIp, partner));
        persistProviderOrderRef(prep, initResult);
        auditLogger.logInit(gateway.provider().name(), orderId, clientIp, initResult.paymentUrl());
        log.info("AI credit pack checkout initialized: orderId={}, pack={}, provider={}, amount={} {}",
                orderId, packCode, gateway.provider(), prep.amount(), prep.currency());
        return new CheckoutResult(initResult.paymentUrl(), orderId, providerTag(gateway.provider()));
    }

    // ──────────────────────────────────────────────────────────────────────────
    // CALLBACK / IPN
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    @Transactional
    public CallbackResult handleCallback(PaymentProvider provider, Map<String, String> rawParams) {
        PaymentGateway gateway = gatewayResolver.resolve(provider);
        PaymentVerification v = gateway.verifyCallback(rawParams);
        return applyVerification(v);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // RECONCILE (querydr) — đối soát chủ động khi IPN miss
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    @Transactional
    public CallbackResult reconcileOrder(String orderId, String clientIp) {
        InvoiceSubscription invoice = invoiceRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + orderId));

        // Đã PAID thì khỏi đối soát lại (idempotent).
        if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            return CallbackResult.alreadyProcessed(orderId, invoice.getPlanName());
        }

        // Resolve gateway: ưu tiên theo partner; fallback VNPAY (querydr là VNPAY-only).
        PaymentGateway gateway = (invoice.getPartnerId() != null)
                ? gatewayResolver.resolveFor(loadPartner(invoice.getPartnerId()))
                : gatewayResolver.resolve(PaymentProvider.VNPAY);

        if (!(gateway instanceof TransactionQueryable queryable)) {
            return CallbackResult.invalid("Reconcile not supported for provider: " + gateway.provider());
        }

        PaymentVerification v = queryable.queryTransaction(
                orderId, invoice.getCreatedAt(), clientIp, invoice.getStripeSessionId());
        log.info("Reconcile orderId={}: outcome={}, msg={}", orderId, v.outcome(), v.message());
        return applyVerification(v);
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
     */
    private CallbackResult applyVerification(PaymentVerification v) {
        if (v.outcome() != PaymentVerification.Outcome.INVALID) {
            // Lần chạm DB ĐẦU TIÊN tới row này trong transaction — xem javadoc
            // findByOrderIdForUpdate để hiểu vì sao thứ tự này bắt buộc.
            invoiceRepository.findByOrderIdForUpdate(v.orderId());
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
     * Trả null nếu OK, trả CallbackResult.failed() nếu mismatch.
     */
    private CallbackResult verifyAmount(PaymentVerification v) {
        if (v.paidAmount() == null) return null; // gateway không cung cấp, skip check
        return invoiceRepository.findByOrderId(v.orderId()).map(invoice -> {
            long expected = invoice.getTotalAmount().longValue();
            if (v.paidAmount() != expected) {
                log.warn("Amount mismatch: orderId={}, expected={}, paid={}",
                        v.orderId(), expected, v.paidAmount());
                // Persist FAILED để có audit trail, NHƯNG trả status AMOUNT_INVALID
                // riêng — controller cần map sang RspCode 04 chuẩn VNPAY, không phải
                // 99. Nếu return thẳng kết quả markInvoiceTerminal (status FAILED) thì
                // controller map nhầm 99 → rớt kịch bản "sai số tiền" của SIT.
                subscriptionService.markInvoiceTerminal(
                        v.orderId(), "FAILED", v.transactionId(),
                        "Amount mismatch: expected=" + expected + ", paid=" + v.paidAmount());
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
     * WHY truyền Partner vào chỉ để lấy locale?
     * -> Từ khi mọi đơn (kể cả khách quốc tế) đi qua VNPAY, màn hình cổng thanh toán
     *    mặc định hiện TIẾNG VIỆT (VnPayGateway fallback {@code vnp_Locale = "vn"}).
     *    Khách ở Pháp/Mỹ nhìn màn hình tiếng Việt là bỏ giỏ ngay. Đặt "en" cho mọi
     *    partner ngoài VN.
     */
    private PaymentInitRequest buildGatewayRequest(CheckoutPreparation prep, String clientIp, Partner partner) {
        boolean isVn = partner != null && "VN".equalsIgnoreCase(partner.getCountry());
        return PaymentInitRequest.builder()
                .orderId(prep.invoice().getOrderId())
                .amount(prep.amount())
                .currency(prep.currency())
                .description(prep.description())
                .clientIp(clientIp)
                .locale(isVn ? "vn" : "en")
                .metadata(prep.metadata())
                .build();
    }

    /**
     * Snapshot providerOrderRef (Stripe sessionId) vào invoice NGAY sau khi gateway
     * tạo checkout thành công — cần cho reconcile sau này (StripeGateway không có
     * API tra cứu session theo orderId, chỉ theo sessionId đã lưu; xem
     * TransactionQueryable javadoc). No-op cho VNPAY (providerOrderRef luôn null).
     */
    private void persistProviderOrderRef(CheckoutPreparation prep, PaymentInitResult initResult) {
        if (initResult.providerOrderRef() == null) return;
        prep.invoice().setStripeSessionId(initResult.providerOrderRef());
        invoiceRepository.save(prep.invoice());
    }

    /** Map enum → string lowercase để giữ tương thích với FE/contract cũ ("vnpay"/"stripe"). */
    private String providerTag(PaymentProvider provider) {
        return provider.name().toLowerCase();
    }
}
