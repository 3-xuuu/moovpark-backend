package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlanPricing;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PlanPricingRepository;
import com.moovpark.moovparkbackend.repositories.SubscriptionPlanRepository;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.VnPayService;
import com.stripe.Stripe;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SubscriptionService — quản lý upgrade gói dịch vụ.
 *
 * WHY tách riêng thay vì gộp vào VnPayController?
 * -> VnPayController hiện tại xử lý flow "đăng ký partner mới + thanh toán".
 *    Subscription upgrade là flow riêng: partner đã tồn tại, chỉ cần đổi plan.
 *    Tách service giúp single responsibility và dễ test.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionServiceImpl implements SubscriptionService {

    private final PartnerRepository partnerRepository;
    private final InvoiceSubscriptionRepository invoiceSubRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PlanPricingRepository pricingRepository;
    private final VnPayService vnPayService;
    private final TenantService tenantService;

    @Value("${app.stripe.secret-key}")
    private String stripeSecretKey;

    @Value("${app.stripe.success-url}")
    private String stripeSuccessUrl;

    @Value("${app.stripe.cancel-url}")
    private String stripeCancelUrl;

    @PostConstruct
    void initStripe() {
        Stripe.apiKey = stripeSecretKey;
    }

    // ── Features per plan (hiển thị trên pricing page) ──

    // Features đồng bộ với try-platform pricing page (single source of truth cho marketing copy)
    private static final List<String> TRIAL_FEATURES = List.of(
            "1 unique operating center",
            "Manage up to 100 students",
            "Max 5 teachers & 4 staff",
            "App for Teachers & Students",
            "Basic curriculum management",
            "Smart Attendance & Scheduling",
            "Student progress tracking",
            "Basic reports",
            "Support via Email system"
    );

    private static final List<String> PROFESSIONAL_FEATURES = List.of(
            "All features from Trial plan",
            "Scale up to 500 students",
            "Expand up to 35 teachers & staff",
            "Custom subdomain",
            "Website information management",
            "Unlimited MoovPass & Membership",
            "Unlimited job recruitment",
            "Automatic App notifications",
            "Connected bank accounts",
            "Student certificates",
            "In-depth reports",
            "24/7 Chat Support"
    );

    private static final List<String> PROFESSIONAL_PLUS_FEATURES = List.of(
            "All features from Professional plan",
            "Multi-branch centralized management",
            "Consolidated chain reports",
            "Remote training"
    );

    // ===================================================
    // GET OVERVIEW
    // ===================================================

    /**
     * WHY phân 2 nhánh trong getOverview()?
     * -> Model hyper-licensing: chỉ CENTER được mua gói, các sub-partner (có parentId)
     *    kế thừa gói từ CENTER cha.
     *
     *    Nhánh 1 — CENTER hoặc standalone PARTNER (parentId=null):
     *      • Plan = gói của chính partner này
     *      • canPurchase = (type == CENTER)
     *      • canUpgrade cho từng plan dựa vào ordinal
     *
     *    Nhánh 2 — Sub-partner (parentId != null):
     *      • Plan = gói của CENTER cha (read-only)
     *      • canPurchase = false (không được mua, liên hệ Center)
     *      • Tất cả plan đều canUpgrade = false
     */
    @Override
    @Transactional(readOnly = true)
    public SubscriptionOverview getOverview(Integer partnerId) {
        Partner partner = findPartner(partnerId);

        // Sub-partner (có parentId) → kế thừa từ CENTER cha
        if (partner.getParentId() != null) {
            Partner center = partnerRepository.findById(partner.getParentId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Parent center not found for partner: " + partnerId));
            PlanType inheritedType = PlanType.fromDisplayName(center.getPlanName());
            List<PlanInfo> plans = buildPlanInfoList(inheritedType, false);

            return new SubscriptionOverview(
                    inheritedType.getDisplayName(),
                    Boolean.TRUE.equals(center.getIsTrial()),
                    center.getTrialEndDate(),
                    center.getSubscriptionExpiry(),
                    plans,
                    false,              // canPurchase
                    center.getId(),
                    center.getName(),
                    center.getCountry()
            );
        }

        // Top-level: CENTER hoặc COMPLEX (Enterprise) hoặc standalone PARTNER
        PlanType currentType = PlanType.fromDisplayName(partner.getPlanName());
        boolean canPurchase = partner.getType() == PartnerType.CENTER
                && currentType.isPurchasable();

        List<PlanInfo> plans = buildPlanInfoList(currentType, canPurchase);

        return new SubscriptionOverview(
                currentType.getDisplayName(),
                Boolean.TRUE.equals(partner.getIsTrial()),
                partner.getTrialEndDate(),
                partner.getSubscriptionExpiry(),
                plans,
                canPurchase,
                null,
                null,
                partner.getCountry()
        );
    }

    /**
     * Build danh sách plans từ DB catalog (chỉ active + purchasable).
     *
     * WHY duyệt qua plan_repository thay vì PlanType enum?
     * -> SYSTEM_ADMIN có thể deactivate 1 plan trong tương lai (e.g., dừng bán
     *    Pro). Nếu enum-driven → vẫn show. DB-driven → tự ẩn. Tách helper để
     *    cả 2 nhánh inherited + top-level dùng chung.
     *
     * WHY map plan.code → PlanType để check current/canUpgrade?
     * -> PlanType giữ tier ordering (ordinal). DB không có concept "tier",
     *    chỉ có sort_order (UI ordering). Mix cả 2: DB cho pricing, enum cho
     *    upgrade-path logic.
     */
    private List<PlanInfo> buildPlanInfoList(PlanType currentType, boolean canPurchase) {
        return planRepository.findAllActiveOrdered().stream()
                .filter(SubscriptionPlan::getIsPurchasable)
                .map(plan -> {
                    PlanType type = safeResolveType(plan.getCode());
                    PlanPricing pricing = pricingRepository.findActiveByPlanId(plan.getId())
                            .orElse(null);
                    if (pricing == null) {
                        // Pricing thiếu → skip plan này (sẽ bị filter bằng null check sau)
                        log.warn("No active pricing for plan {} — hiding from list", plan.getCode());
                        return null;
                    }
                    boolean isCurrent = type == currentType;
                    boolean canUpgrade = canPurchase && type.ordinal() > currentType.ordinal();
                    return buildPlanInfo(plan, pricing, isCurrent, canUpgrade);
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    /** PlanType.valueOf an toàn — code DB có thể không khớp enum nếu admin tạo plan mới. */
    private PlanType safeResolveType(String code) {
        try {
            return PlanType.valueOf(code);
        } catch (IllegalArgumentException ex) {
            return PlanType.TRIAL;
        }
    }

    // ===================================================
    // VNPAY CHECKOUT
    // ===================================================

    @Override
    @Transactional
    public CheckoutResult createVnPayCheckout(String planName, BillingPeriod billingPeriod,
                                               Integer centerCount, Integer partnerId, HttpServletRequest httpRequest) {
        Partner partner = findPartner(partnerId);
        PlanType targetType = validateUpgrade(partner, planName);
        ResolvedPlan resolved = resolveActivePlan(targetType);
        int effectivePartners = resolvePartnerQuota(resolved, centerCount);

        // Tính giá (đã áp discount) từ DB pricing, sau đó áp billing period
        long unitVnd = resolved.pricing().discountedBaseVnd();
        long extraVnd = resolved.pricing().discountedExtraPartnerVnd();
        long totalVnd = calculateTotal(unitVnd, extraVnd, effectivePartners,
                resolved.plan().getMinPartners(), billingPeriod,
                resolved.pricing().getYearlyDiscountPercent());

        String orderId = "SUB-" + partnerId + "-" + System.currentTimeMillis();

        InvoiceSubscription invoice = buildInvoiceSnapshot(
                partner, orderId, "VND", totalVnd, resolved, effectivePartners,
                billingPeriod, unitVnd, extraVnd, null, null);
        invoiceSubRepository.save(invoice);

        String paymentUrl = vnPayService.createPaymentUrl(httpRequest, orderId, totalVnd);

        log.info("VNPay checkout created: orderId={}, plan={}, period={}, partners={}, amount={}",
                orderId, targetType, billingPeriod, effectivePartners, totalVnd);
        return new CheckoutResult(paymentUrl, orderId, "vnpay");
    }

    // ===================================================
    // STRIPE CHECKOUT
    // ===================================================

    @Override
    @Transactional
    public CheckoutResult createStripeCheckout(String planName, BillingPeriod billingPeriod,
                                                Integer centerCount, Integer partnerId) {
        Partner partner = findPartner(partnerId);
        PlanType targetType = validateUpgrade(partner, planName);
        ResolvedPlan resolved = resolveActivePlan(targetType);
        int effectivePartners = resolvePartnerQuota(resolved, centerCount);

        long unitSgdCents = resolved.pricing().discountedBaseSgdCents();
        long extraSgdCents = resolved.pricing().discountedExtraPartnerSgdCents();
        long totalSgdCents = calculateTotal(unitSgdCents, extraSgdCents, effectivePartners,
                resolved.plan().getMinPartners(), billingPeriod,
                resolved.pricing().getYearlyDiscountPercent());

        String orderId = "SUB-" + partnerId + "-" + UUID.randomUUID().toString().substring(0, 8);

        InvoiceSubscription invoice = buildInvoiceSnapshot(
                partner, orderId, "SGD", totalSgdCents, resolved, effectivePartners,
                billingPeriod, null, null, unitSgdCents, extraSgdCents);
        invoiceSubRepository.save(invoice);

        String periodLabel = billingPeriod == BillingPeriod.YEARLY ? "Yearly" : "Monthly";

        try {
            SessionCreateParams params = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl(stripeSuccessUrl + "&session_id={CHECKOUT_SESSION_ID}")
                    .setCancelUrl(stripeCancelUrl)
                    .setClientReferenceId(orderId)
                    .putMetadata("partnerId", partnerId.toString())
                    .putMetadata("planName", resolved.plan().getDisplayName())
                    .putMetadata("billingPeriod", billingPeriod.name())
                    .putMetadata("orderId", orderId)
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setQuantity(1L)
                            .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                    .setCurrency("sgd")
                                    .setUnitAmount(totalSgdCents)
                                    .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                            .setName("MoovPark " + resolved.plan().getDisplayName())
                                            .setDescription(periodLabel + " subscription — " + resolved.plan().getDisplayName())
                                            .build())
                                    .build())
                            .build())
                    .build();

            Session session = Session.create(params);

            log.info("Stripe checkout created: orderId={}, sessionId={}, plan={}, period={}, partners={}",
                    orderId, session.getId(), targetType, billingPeriod, effectivePartners);
            return new CheckoutResult(session.getUrl(), orderId, "stripe");

        } catch (Exception ex) {
            log.error("Stripe checkout creation failed: partnerId={}, plan={}", partnerId, targetType, ex);
            throw new BusinessException("Khong the tao Stripe checkout session: " + ex.getMessage());
        }
    }

    // ===================================================
    // TOP-UP (mua thêm Partner slot, không đổi plan)
    // ===================================================

    /**
     * Tính proration + build context cho top-up checkout.
     *
     * WHY tách logic ra helper riêng?
     * -> Cả 3 methods (preview, checkoutVnPay, checkoutStripe) đều cần cùng
     *    1 phép tính. DRY + bảo đảm preview === checkout (cùng formula).
     *
     * Formula: prorate = extraPrice * additionalPartners * daysRemaining / totalDaysInPeriod
     * - daysRemaining = days between now và subscriptionExpiry
     * - totalDaysInPeriod = days của billing period gần nhất (30 hoặc 365)
     */
    private TopUpContext buildTopUpContext(int additionalPartners, Integer partnerId) {
        if (additionalPartners <= 0) {
            throw new BusinessException("Số Partner thêm phải > 0");
        }
        Partner partner = findPartner(partnerId);
        if (partner.getType() != PartnerType.CENTER) {
            throw new BusinessException("Chỉ Center mới được top-up Partner slot");
        }
        if (partner.getSubscriptionExpiry() == null || partner.getIsTrial() == Boolean.TRUE) {
            throw new BusinessException(
                    "Phải có gói trả phí active mới top-up được. Vui lòng nâng cấp lên Pro/Plus trước.");
        }

        PlanType currentType = PlanType.fromDisplayName(partner.getPlanName());
        ResolvedPlan resolved = resolveActivePlan(currentType);

        // WHY check pricing có support extra partner?
        // -> Trial/Pro có extra=0. Chỉ Plus mới có extra > 0. Nếu user trên
        //    Pro mà top-up → fail rõ ràng thay vì charge 0đ.
        long extraVnd = resolved.pricing().discountedExtraPartnerVnd();
        long extraSgdCents = resolved.pricing().discountedExtraPartnerSgdCents();
        if (extraVnd == 0 && extraSgdCents == 0) {
            throw new BusinessException(
                    "Gói " + currentType.getDisplayName() + " không hỗ trợ top-up Partner slot. "
                    + "Vui lòng nâng cấp lên Plus.");
        }

        // Proration calc
        LocalDateTime now = LocalDateTime.now();
        long daysRemaining = Math.max(1, java.time.Duration.between(now, partner.getSubscriptionExpiry()).toDays());

        // WHY infer billing period thay vì lưu Partner.billingPeriod?
        // -> Partner không lưu period — chỉ lưu expiry. Suy ngược: nếu remaining
        //    > 60 ngày → yearly cycle (365 days), ngược lại monthly (30 days).
        //    Edge case: user mới mua yearly, gần expiry → fallback monthly,
        //    giá rẻ cho user → acceptable.
        long totalDays = daysRemaining > 60 ? 365 : 30;

        // Prorate
        long proratedVnd = extraVnd * additionalPartners * daysRemaining / totalDays;
        long proratedSgdCents = extraSgdCents * additionalPartners * daysRemaining / totalDays;

        int currentQuota = partner.getPartnerQuota() != null
                ? partner.getPartnerQuota() : resolved.plan().getMinPartners();

        return new TopUpContext(partner, resolved, additionalPartners, currentQuota,
                currentQuota + additionalPartners, daysRemaining, totalDays,
                extraVnd, extraSgdCents, proratedVnd, proratedSgdCents);
    }

    @Override
    @Transactional(readOnly = true)
    public TopUpPreview previewTopUp(int additionalPartners, Integer partnerId) {
        TopUpContext ctx = buildTopUpContext(additionalPartners, partnerId);
        boolean isVn = "VN".equalsIgnoreCase(ctx.partner.getCountry());
        return new TopUpPreview(
                ctx.additionalPartners, ctx.currentQuota, ctx.newQuota,
                ctx.daysRemaining, ctx.totalDays,
                ctx.extraVnd, ctx.extraSgdCents,
                ctx.proratedVnd, ctx.proratedSgdCents,
                isVn ? "VND" : "SGD",
                isVn ? ctx.proratedVnd : ctx.proratedSgdCents,
                ctx.resolved.plan().getDisplayName()
        );
    }

    @Override
    @Transactional
    public CheckoutResult createTopUpVnPayCheckout(int additionalPartners, Integer partnerId,
                                                    HttpServletRequest httpRequest) {
        TopUpContext ctx = buildTopUpContext(additionalPartners, partnerId);
        String orderId = "TOP-" + partnerId + "-" + System.currentTimeMillis();

        InvoiceSubscription invoice = buildTopUpInvoice(ctx, orderId, "VND", ctx.proratedVnd);
        invoiceSubRepository.save(invoice);

        String paymentUrl = vnPayService.createPaymentUrl(httpRequest, orderId, ctx.proratedVnd);

        log.info("VNPay TOP-UP created: orderId={}, partnerId={}, additional={}, prorated={} VND",
                orderId, partnerId, additionalPartners, ctx.proratedVnd);
        return new CheckoutResult(paymentUrl, orderId, "vnpay");
    }

    @Override
    @Transactional
    public CheckoutResult createTopUpStripeCheckout(int additionalPartners, Integer partnerId) {
        TopUpContext ctx = buildTopUpContext(additionalPartners, partnerId);
        String orderId = "TOP-" + partnerId + "-" + UUID.randomUUID().toString().substring(0, 8);

        InvoiceSubscription invoice = buildTopUpInvoice(ctx, orderId, "SGD", ctx.proratedSgdCents);
        invoiceSubRepository.save(invoice);

        try {
            SessionCreateParams params = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl(stripeSuccessUrl + "&session_id={CHECKOUT_SESSION_ID}")
                    .setCancelUrl(stripeCancelUrl)
                    .setClientReferenceId(orderId)
                    .putMetadata("partnerId", partnerId.toString())
                    .putMetadata("orderId", orderId)
                    .putMetadata("purchaseType", "TOP_UP")
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setQuantity(1L)
                            .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                    .setCurrency("sgd")
                                    .setUnitAmount(ctx.proratedSgdCents)
                                    .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                            .setName("MoovPark — " + additionalPartners + " Partner slot")
                                            .setDescription("Prorated top-up — " + ctx.daysRemaining
                                                    + " days remaining of " + ctx.resolved.plan().getDisplayName())
                                            .build())
                                    .build())
                            .build())
                    .build();

            Session session = Session.create(params);
            log.info("Stripe TOP-UP created: orderId={}, additional={}, prorated={} cents",
                    orderId, additionalPartners, ctx.proratedSgdCents);
            return new CheckoutResult(session.getUrl(), orderId, "stripe");
        } catch (Exception ex) {
            log.error("Stripe top-up checkout failed: partnerId={}", partnerId, ex);
            throw new BusinessException("Khong the tao Stripe top-up session: " + ex.getMessage());
        }
    }

    private InvoiceSubscription buildTopUpInvoice(TopUpContext ctx, String orderId,
                                                   String currency, long totalAmount) {
        return InvoiceSubscription.builder()
                .partnerId(ctx.partner.getId())
                .orderId(orderId)
                .email(ctx.partner.getUser() != null ? ctx.partner.getUser().getEmail() : "")
                .fullName(ctx.partner.getName())
                .totalAmount(BigDecimal.valueOf(totalAmount))
                .currency(currency)
                // WHY giữ planName trong top-up invoice?
                // -> Phục vụ audit + UI hiển thị. Callback KHÔNG dùng để đổi plan
                //    vì purchaseType=TOP_UP → branch khác.
                .planName(ctx.resolved.plan().getDisplayName())
                // WHY KHÔNG set billingPeriod cho top-up?
                // -> Top-up không gắn với billing cycle riêng — nó "đính kèm" vào
                //    cycle hiện tại của partner. Set null để callback không nhầm
                //    extend expiry. (Field DB default MONTHLY, sẽ override = null
                //    nếu builder explicitly không set thì .Default kick in)
                .billingPeriod(BillingPeriod.MONTHLY) // value không matter, callback ignore
                .purchaseType("TOP_UP")
                .paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .pricingId(ctx.resolved.pricing().getId())
                .partnerQuota(ctx.newQuota)  // absolute new total — callback set partner.quota = này
                .extraPartnerPriceVnd("VND".equals(currency) ? ctx.extraVnd : null)
                .extraPartnerPriceSgdCents("SGD".equals(currency) ? ctx.extraSgdCents : null)
                .discountPercent(ctx.resolved.pricing().getDiscountPercent())
                .build();
    }

    /** Local context for top-up calc — tránh truyền 10 tham số. */
    private record TopUpContext(
            Partner partner, ResolvedPlan resolved,
            int additionalPartners, int currentQuota, int newQuota,
            long daysRemaining, long totalDays,
            long extraVnd, long extraSgdCents,
            long proratedVnd, long proratedSgdCents) {}

    // ===================================================
    // HANDLE SUCCESS CALLBACKS
    // ===================================================

    /**
     * VNPay callback — full validation pipeline.
     *
     * WHY tách thành nhiều step rõ ràng (early return pattern)?
     * -> Mỗi failure case trả về status code cụ thể → frontend/log debug dễ.
     *    Fail fast: signature sai → return ngay, không load invoice vô ích.
     */
    @Override
    @Transactional
    public CallbackResult handleVnPayCallback(Map<String, String> params) {
        // Step 1: Extract + check required params
        String orderId = params.get("vnp_TxnRef");
        String secureHash = params.get("vnp_SecureHash");
        String responseCode = params.get("vnp_ResponseCode");
        String transactionStatus = params.get("vnp_TransactionStatus");
        String transactionNo = params.get("vnp_TransactionNo");
        String amountStr = params.get("vnp_Amount");

        if (orderId == null || secureHash == null || responseCode == null) {
            log.warn("VNPay callback missing required params: {}", params.keySet());
            return CallbackResult.invalid("Missing required VNPay parameters");
        }

        // Step 2: Verify signature — CRITICAL cho security
        if (!vnPayService.validateSignature(params, secureHash)) {
            log.warn("VNPay callback INVALID SIGNATURE: orderId={}", orderId);
            return CallbackResult.invalid("Invalid VNPay signature");
        }

        // Step 3: Chỉ xử lý subscription orders (prefix SUB- upgrade hoặc TOP- top-up).
        // WHY chấp nhận cả 2 prefix?
        // -> Service này handle 2 flow: UPGRADE (đổi plan) và TOP_UP (mua thêm slot).
        //    Logic phân nhánh nằm ở upgradePartnerPlan() dựa vào purchaseType.
        if (!orderId.startsWith("SUB-") && !orderId.startsWith("TOP-")) {
            return CallbackResult.invalid("Not a subscription order: " + orderId);
        }

        // Step 4: Load invoice
        InvoiceSubscription invoice = invoiceSubRepository.findByOrderId(orderId).orElse(null);
        if (invoice == null) {
            log.warn("VNPay callback - Invoice not found: {}", orderId);
            return CallbackResult.invalid("Invoice not found: " + orderId);
        }

        // Step 5: Idempotency — đã processed trước đó?
        String currentStatus = invoice.getPaymentStatus();
        if ("PAID".equalsIgnoreCase(currentStatus)) {
            return CallbackResult.alreadyProcessed(orderId, invoice.getPlanName());
        }
        if ("CANCELLED".equalsIgnoreCase(currentStatus) || "FAILED".equalsIgnoreCase(currentStatus)) {
            // Đã terminal state — không cho re-process, tránh double-charge confusion
            return CallbackResult.failed(orderId, "Invoice already marked as " + currentStatus);
        }

        // Step 6: Validate amount khớp
        long expectedAmount = invoice.getTotalAmount().longValue();
        try {
            long vnpAmount = Long.parseLong(amountStr != null ? amountStr : "0") / 100;
            if (vnpAmount != expectedAmount) {
                log.warn("VNPay amount mismatch: orderId={}, expected={}, got={}",
                        orderId, expectedAmount, vnpAmount);
                invoice.setPaymentStatus("FAILED");
                invoice.setTransactionId(transactionNo);
                invoiceSubRepository.save(invoice);
                return CallbackResult.failed(orderId, "Amount mismatch");
            }
        } catch (NumberFormatException e) {
            return CallbackResult.invalid("Invalid amount format");
        }

        // Step 7: Branch theo response code
        if ("00".equals(responseCode) && "00".equals(transactionStatus)) {
            // SUCCESS — upgrade plan
            invoice.setTransactionId(transactionNo);
            upgradePartnerPlan(invoice);
            log.info("VNPay payment successful: orderId={}, tranId={}", orderId, transactionNo);
            return CallbackResult.upgraded(orderId, invoice.getPlanName());

        } else if ("24".equals(responseCode)) {
            // User cancelled
            invoice.setPaymentStatus("CANCELLED");
            invoice.setTransactionId(transactionNo);
            invoice.setPaymentDate(LocalDateTime.now());
            invoiceSubRepository.save(invoice);
            log.info("VNPay payment cancelled: orderId={}", orderId);
            return CallbackResult.cancelled(orderId);

        } else {
            // Other failures (card declined, timeout, etc.)
            invoice.setPaymentStatus("FAILED");
            invoice.setTransactionId(transactionNo);
            invoice.setPaymentDate(LocalDateTime.now());
            invoiceSubRepository.save(invoice);
            log.warn("VNPay payment failed: orderId={}, responseCode={}", orderId, responseCode);
            return CallbackResult.failed(orderId, "Payment failed with code: " + responseCode);
        }
    }

    /**
     * Stripe callback — verify session từ Stripe API rồi upgrade.
     *
     * WHY retrieve từ Stripe API thay vì tin URL params?
     * -> URL có thể bị user tamper. Stripe.retrieve() đảm bảo session thực sự
     *    tồn tại + trạng thái đúng trên Stripe server.
     */
    @Override
    @Transactional
    public CallbackResult handleStripeCallback(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return CallbackResult.invalid("Missing sessionId");
        }

        final Session session;
        try {
            session = Session.retrieve(sessionId);
        } catch (Exception ex) {
            log.error("Stripe session retrieval failed: sessionId={}", sessionId, ex);
            return CallbackResult.invalid("Failed to retrieve Stripe session: " + ex.getMessage());
        }

        // Extract orderId — ưu tiên clientReferenceId, fallback metadata
        String orderId = session.getClientReferenceId();
        if (orderId == null && session.getMetadata() != null) {
            orderId = session.getMetadata().get("orderId");
        }
        if (orderId == null) {
            return CallbackResult.invalid("No orderId in Stripe session");
        }

        InvoiceSubscription invoice = invoiceSubRepository.findByOrderId(orderId).orElse(null);
        if (invoice == null) {
            return CallbackResult.invalid("Invoice not found: " + orderId);
        }

        // Idempotency
        if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            return CallbackResult.alreadyProcessed(orderId, invoice.getPlanName());
        }

        // Verify Stripe session status
        boolean isComplete = "complete".equals(session.getStatus());
        boolean isPaid = "paid".equals(session.getPaymentStatus());

        if (isComplete && isPaid) {
            invoice.setTransactionId(session.getPaymentIntent());
            upgradePartnerPlan(invoice);
            log.info("Stripe payment successful: orderId={}, sessionId={}", orderId, sessionId);
            return CallbackResult.upgraded(orderId, invoice.getPlanName());
        }

        // Session exists nhưng chưa complete (user chưa pay xong, hoặc expired)
        if ("expired".equals(session.getStatus())) {
            invoice.setPaymentStatus("FAILED");
            invoice.setPaymentDate(LocalDateTime.now());
            invoiceSubRepository.save(invoice);
            return CallbackResult.failed(orderId, "Stripe session expired");
        }

        log.warn("Stripe session not paid yet: sessionId={}, status={}, paymentStatus={}",
                sessionId, session.getStatus(), session.getPaymentStatus());
        return CallbackResult.failed(orderId,
                "Payment not completed. Session status: " + session.getStatus());
    }

    // ===================================================
    // PRIVATE HELPERS
    // ===================================================

    /**
     * WHY nhận Invoice thay vì orderId?
     * -> Caller (handleVnPayCallback/handleStripeCallback) đã load invoice.
     *    Tránh re-query DB. Callers chịu trách nhiệm idempotency check trước khi gọi.
     */
    private void upgradePartnerPlan(InvoiceSubscription invoice) {
        // Mark invoice as PAID
        invoice.setPaymentStatus("PAID");
        invoice.setPaymentDate(LocalDateTime.now());
        invoiceSubRepository.save(invoice);

        if (invoice.getPartnerId() == null) return;
        Partner partner = findPartner(invoice.getPartnerId());

        // WHY 2 branch theo purchaseType?
        // -> UPGRADE: đổi plan, extend expiry, set quota, cascade. Hành vi cũ.
        //    TOP_UP: CHỈ tăng quota — giữ nguyên plan, expiry, isTrial. Đây là
        //    điểm khác biệt cốt lõi của top-up flow: user mua slot lẻ giữa cycle,
        //    không phải gia hạn / đổi gói.
        boolean isTopUp = "TOP_UP".equalsIgnoreCase(invoice.getPurchaseType());

        if (isTopUp) {
            // Top-up: chỉ tăng quota. Plan + expiry không đụng đến.
            // WHY dùng partnerQuota từ invoice (absolute new total) thay vì add delta?
            // -> Snapshot tại lúc mua đã tính newQuota = oldQuota + additional.
            //    Set absolute = idempotent (callback retry không double-add).
            if (invoice.getPartnerQuota() != null) {
                partner.setPartnerQuota(invoice.getPartnerQuota());
            }
            partnerRepository.save(partner);
            log.info("Partner quota topped up: partnerId={}, newQuota={}, orderId={}",
                    partner.getId(), invoice.getPartnerQuota(), invoice.getOrderId());
            return;
        }

        // UPGRADE flow
        partner.setPlanName(invoice.getPlanName());
        partner.setIsTrial(false);

        // WHY dùng billingPeriod từ invoice thay vì hardcode +1 tháng?
        // -> YEARLY trả 1 lần cho 12 tháng, cần set expiry tương ứng.
        //    Default MONTHLY cho invoice cũ chưa có field này.
        BillingPeriod period = invoice.getBillingPeriod() != null
                ? invoice.getBillingPeriod() : BillingPeriod.MONTHLY;
        partner.setSubscriptionExpiry(LocalDateTime.now().plusMonths(period.getMonths()));

        // Persist partnerQuota từ snapshot (đã có sẵn ở invoice từ checkout).
        if (invoice.getPartnerQuota() != null) {
            partner.setPartnerQuota(invoice.getPartnerQuota());
        }
        partnerRepository.save(partner);

        // Cascade plan xuống sub-partners (hyper-licensing).
        cascadePlanToChildren(partner);

        log.info("Partner plan upgraded: partnerId={}, newPlan={}, quota={}, expiry={}",
                partner.getId(), invoice.getPlanName(), partner.getPartnerQuota(),
                partner.getSubscriptionExpiry());
    }

    private Partner findPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
    }

    /**
     * WHY validate upgrade path?
     * -> Enforce 3 business rules:
     *    1. Chỉ CENTER mới được mua gói (hyper-licensing model)
     *    2. Sub-partner (có parentId) bị block hoàn toàn
     *    3. Không downgrade, không chọn gói hiện tại
     */
    private PlanType validateUpgrade(Partner partner, String targetPlanName) {
        // Rule 1 & 2: Chỉ CENTER được mua; sub-partner kế thừa
        if (partner.getParentId() != null) {
            throw new BusinessException(
                    "Sub-partner không thể tự mua gói. Gói được kế thừa từ Center cha. "
                    + "Vui lòng liên hệ Center admin để nâng cấp.");
        }
        if (partner.getType() != PartnerType.CENTER) {
            throw new BusinessException(
                    "Chỉ tài khoản Center mới được mua gói. "
                    + "Vui lòng liên hệ admin để nâng cấp tài khoản lên Center.");
        }

        PlanType currentPlan = PlanType.fromDisplayName(partner.getPlanName());
        PlanType targetPlan = PlanType.fromDisplayName(targetPlanName);

        // WHY chặn ENTERPRISE ở cả 2 đầu?
        // -> Currently ENTERPRISE: tài khoản đã ở mức cao nhất (Complex), không
        //    có gói nào "cao hơn" để upgrade. Target ENTERPRISE: gói này KHÔNG
        //    bán public, chỉ MoovPark cấp manual. Cả 2 case đều là tampering →
        //    fail fast để tránh tạo invoice rác trên VNPay/Stripe.
        if (currentPlan == PlanType.ENTERPRISE) {
            throw new BusinessException(
                    "Tài khoản Enterprise không thể upgrade qua subscription page. "
                    + "Vui lòng liên hệ MoovPark để điều chỉnh hợp đồng.");
        }
        if (targetPlan == PlanType.ENTERPRISE) {
            throw new BusinessException("Gói Enterprise không bán qua subscription page.");
        }
        if (targetPlan == PlanType.TRIAL) {
            throw new BusinessException("Khong the upgrade sang goi Trial.");
        }
        if (targetPlan.ordinal() <= currentPlan.ordinal()) {
            throw new BusinessException("Khong the downgrade hoac chon goi hien tai. Goi hien tai: " + currentPlan.getDisplayName());
        }

        return targetPlan;
    }

    /**
     * Cascade plan từ CENTER xuống tất cả sub-partners.
     *
     * WHY trong same transaction với upgrade?
     * -> Nếu cascade fail giữa chừng → rollback toàn bộ để tránh trạng thái
     *    không nhất quán (Center có gói mới nhưng sub-partner vẫn gói cũ).
     */
    private void cascadePlanToChildren(Partner center) {
        List<Partner> children = partnerRepository.findByParentId(center.getId());
        if (children.isEmpty()) return;

        for (Partner child : children) {
            child.setPlanName(center.getPlanName());
            child.setIsTrial(false);
            child.setSubscriptionExpiry(center.getSubscriptionExpiry());
            partnerRepository.save(child);

            // Removed auto-activation for children as per user request to let them manually activate.
            /*
            try {
                tenantService.ensureSlug(child.getId());
            } catch (Exception ex) {
                log.error("Failed to ensure slug for child partnerId={}", child.getId(), ex);
            }
            */
        }
        log.info("Plan cascaded from centerId={} to {} sub-partners: plan={}",
                center.getId(), children.size(), center.getPlanName());
    }

    /**
     * Build PlanInfo DTO từ DB pricing (đã áp discount sẵn).
     *
     * WHY tính yearly tại service layer thay vì trong PlanPricing entity?
     * -> Yearly multiplier (10/12) là business rule của subscription, không
     *    phải attribute của pricing row. Nếu sau này yearly discount khác
     *    monthly → đổi BillingPeriod.calculateTotal() là xong, không động
     *    schema. Trong khi promo discount % thuộc về row pricing (mỗi promo khác).
     */
    private PlanInfo buildPlanInfo(SubscriptionPlan plan, PlanPricing pricing,
                                    boolean isCurrent, boolean canUpgrade) {
        long monthlyVnd = pricing.discountedBaseVnd();
        long monthlySgdCents = pricing.discountedBaseSgdCents();
        // WHY yearly đọc từ pricing.discountedYearly thay vì BillingPeriod multiplier?
        // -> Admin có thể set yearly_discount_percent khác nhau cho mỗi pricing row
        //    (e.g., Pro save 17%, Plus save 25%, promo Black Friday yearly save 50%).
        //    BillingPeriod chỉ giữ logic "+months" cho expiry, không còn là source
        //    of truth cho yearly pricing.
        return new PlanInfo(
                plan.getCode(),
                plan.getDisplayName(),
                monthlyVnd,
                monthlySgdCents,
                pricing.discountedYearlyVnd(),
                pricing.discountedYearlySgdCents(),
                pricing.totalYearlySavingsPercent(),
                pricing.discountedExtraPartnerVnd(),
                pricing.discountedExtraPartnerSgdCents(),
                plan.getMinPartners(),
                getFeaturesForPlan(PlanType.fromDisplayName(plan.getDisplayName())),
                isCurrent,
                canUpgrade
        );
    }

    /**
     * Resolve pricing đang active cho 1 plan code.
     *
     * WHY throw BusinessException thay vì return empty pricing?
     * -> Plan tồn tại trong catalog mà không có pricing row active = data corruption
     *    (admin xóa nhầm hoặc forgot to set valid_from). Fail fast → SYSTEM_ADMIN
     *    fix, KHÔNG cho user mua với giá 0.
     */
    private ResolvedPlan resolveActivePlan(PlanType type) {
        SubscriptionPlan plan = planRepository.findByCode(type.name())
                .orElseThrow(() -> new BusinessException(
                        "Plan không tồn tại trong catalog: " + type.name()));
        PlanPricing pricing = pricingRepository.findActiveByPlanId(plan.getId())
                .orElseThrow(() -> new BusinessException(
                        "Không có pricing active cho gói " + plan.getDisplayName()
                        + ". Vui lòng liên hệ admin."));
        return new ResolvedPlan(plan, pricing);
    }

    /**
     * Resolve số Partner quota thực tế dùng để tính price.
     *
     * WHY check theo pricing.extra* thay vì plan.minPartners?
     * -> 1 plan có thể tăng/giảm "khả năng multi-tenant" qua pricing version mới
     *    (e.g., promo "Plus 1 center freemium" = extra=0). Nếu extra=0 → clamp
     *    về minPartners bất kể user gửi gì.
     */
    private int resolvePartnerQuota(ResolvedPlan resolved, Integer requested) {
        PlanPricing pricing = resolved.pricing();
        SubscriptionPlan plan = resolved.plan();
        if (pricing.getExtraPartnerPriceVnd() == 0 && pricing.getExtraPartnerPriceSgdCents() == 0) {
            return plan.getMinPartners();
        }
        int effective = requested != null ? requested : plan.getMinPartners();
        if (effective < plan.getMinPartners()) {
            throw new BusinessException(
                    "Số Partner tối thiểu cho gói " + plan.getDisplayName()
                    + " là " + plan.getMinPartners());
        }
        return effective;
    }

    /**
     * Build invoice với pricing snapshot. WHY method riêng?
     * -> 2 checkout (VNPay/Stripe) khác nhau ở currency + ID format nhưng giống
     *    nhau ở 90% các field. Tránh duplicate code, giữ snapshot logic 1 chỗ.
     */
    private InvoiceSubscription buildInvoiceSnapshot(
            Partner partner, String orderId, String currency, long totalAmount,
            ResolvedPlan resolved, int effectivePartners, BillingPeriod billingPeriod,
            Long unitVnd, Long extraVnd, Long unitSgdCents, Long extraSgdCents) {
        return InvoiceSubscription.builder()
                .partnerId(partner.getId())
                .orderId(orderId)
                .email(partner.getUser() != null ? partner.getUser().getEmail() : "")
                .fullName(partner.getName())
                .totalAmount(BigDecimal.valueOf(totalAmount))
                .currency(currency)
                .planName(resolved.plan().getDisplayName())
                .billingPeriod(billingPeriod)
                .paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                // Pricing snapshot
                .pricingId(resolved.pricing().getId())
                .unitPriceVnd(unitVnd)
                .unitPriceSgdCents(unitSgdCents)
                .extraPartnerPriceVnd(extraVnd)
                .extraPartnerPriceSgdCents(extraSgdCents)
                .partnerQuota(effectivePartners)
                .discountPercent(resolved.pricing().getDiscountPercent())
                .build();
    }

    /** Wrapper gom plan + active pricing — tránh truyền 2 tham số khắp nơi. */
    private record ResolvedPlan(SubscriptionPlan plan, PlanPricing pricing) {}

    /**
     * Tính tổng giá đã áp billing period + số partner.
     *
     * Formula:
     *   monthlyTotal = base + extra × max(0, partnerCount - minPartners)
     *   MONTHLY → monthlyTotal
     *   YEARLY  → monthlyTotal × 12 × (1 - yearlySavePct/100)
     *
     * WHY truyền yearlySavePct thay vì dùng BillingPeriod.YEARLY.calculateTotal()?
     * -> Yearly save % giờ đọc per-pricing (admin có thể set khác nhau). Hardcoded
     *    enum multiplier không còn phù hợp. BillingPeriod chỉ giữ logic +months
     *    cho subscriptionExpiry sau callback PAID.
     */
    private long calculateTotal(long basePrice, long extraPrice, int partnerCount,
                                 int minPartners, BillingPeriod period,
                                 java.math.BigDecimal yearlySavePct) {
        long monthlyTotal = basePrice + extraPrice * Math.max(0, partnerCount - minPartners);
        if (period == BillingPeriod.MONTHLY) return monthlyTotal;
        // YEARLY
        java.math.BigDecimal yearlyMul = java.math.BigDecimal.ONE
                .subtract(yearlySavePct.divide(java.math.BigDecimal.valueOf(100)));
        return java.math.BigDecimal.valueOf(monthlyTotal)
                .multiply(java.math.BigDecimal.valueOf(12))
                .multiply(yearlyMul)
                .longValue();
    }

    private List<String> getFeaturesForPlan(PlanType plan) {
        return switch (plan) {
            case TRIAL -> TRIAL_FEATURES;
            case PROFESSIONAL -> PROFESSIONAL_FEATURES;
            case PROFESSIONAL_PLUS -> PROFESSIONAL_PLUS_FEATURES;
            // ENTERPRISE bị filter ra khỏi pricing list nên branch này hiếm khi
            // hit. Trả về Plus features làm fallback an toàn.
            case ENTERPRISE -> PROFESSIONAL_PLUS_FEATURES;
        };
    }
}
