package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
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
import java.util.Arrays;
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
            "On-site operational training",
            "Extra centers: +S$50/month each"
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
            PlanType inheritedPlan = PlanType.fromDisplayName(center.getPlanName());

            List<PlanInfo> plans = Arrays.stream(PlanType.values())
                    .map(p -> buildPlanInfo(p, p == inheritedPlan, false))
                    .toList();

            return new SubscriptionOverview(
                    inheritedPlan.getDisplayName(),
                    Boolean.TRUE.equals(center.getIsTrial()),
                    center.getTrialEndDate(),
                    center.getSubscriptionExpiry(),
                    plans,
                    false,              // canPurchase
                    center.getId(),     // inheritedFromCenterId
                    center.getName(),   // inheritedFromCenterName
                    center.getCountry() // country from center
            );
        }

        // Top-level: CENTER hoặc standalone PARTNER
        PlanType currentPlan = PlanType.fromDisplayName(partner.getPlanName());
        boolean canPurchase = partner.getType() == PartnerType.CENTER;

        List<PlanInfo> plans = Arrays.stream(PlanType.values())
                .map(p -> buildPlanInfo(p, p == currentPlan,
                        canPurchase && p.ordinal() > currentPlan.ordinal()))
                .toList();

        return new SubscriptionOverview(
                currentPlan.getDisplayName(),
                Boolean.TRUE.equals(partner.getIsTrial()),
                partner.getTrialEndDate(),
                partner.getSubscriptionExpiry(),
                plans,
                canPurchase,
                null,
                null,
                partner.getCountry() // country from partner
        );
    }

    // ===================================================
    // VNPAY CHECKOUT
    // ===================================================

    @Override
    @Transactional
    public CheckoutResult createVnPayCheckout(String planName, BillingPeriod billingPeriod,
                                               Integer centerCount, Integer partnerId, HttpServletRequest httpRequest) {
        Partner partner = findPartner(partnerId);
        PlanType targetPlan = validateUpgrade(partner, planName);
        int effectiveCenters = resolveCenterCount(targetPlan, centerCount);

        // Tính giá: base + extra centers, sau đó áp billing period (YEARLY = trả 10/12 tháng)
        long totalVnd = calculateTotal(targetPlan.getPriceVnd(), targetPlan.getExtraCenterPriceVnd(),
                effectiveCenters, targetPlan.getMinCenters(), billingPeriod);

        // Tạo orderId unique cho idempotency
        String orderId = "SUB-" + partnerId + "-" + System.currentTimeMillis();

        // Lưu invoice PENDING trước khi redirect sang VNPay
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(partnerId)
                .orderId(orderId)
                .email(partner.getUser() != null ? partner.getUser().getEmail() : "")
                .fullName(partner.getName())
                .totalAmount(BigDecimal.valueOf(totalVnd))
                .currency("VND")
                .planName(targetPlan.getDisplayName())
                .billingPeriod(billingPeriod)
                .paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .build();
        invoiceSubRepository.save(invoice);

        // Tạo VNPay URL (reuse VnPayService hiện tại)
        String paymentUrl = vnPayService.createPaymentUrl(httpRequest, orderId, totalVnd);

        log.info("VNPay checkout created: orderId={}, plan={}, period={}, centers={}, amount={}",
                orderId, targetPlan, billingPeriod, effectiveCenters, totalVnd);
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
        PlanType targetPlan = validateUpgrade(partner, planName);
        int effectiveCenters = resolveCenterCount(targetPlan, centerCount);

        // Tính giá: base + extra centers, sau đó áp billing period (đơn vị cents)
        long totalSgdCents = calculateTotal(targetPlan.getPriceSgdCents(), targetPlan.getExtraCenterPriceSgdCents(),
                effectiveCenters, targetPlan.getMinCenters(), billingPeriod);

        String orderId = "SUB-" + partnerId + "-" + UUID.randomUUID().toString().substring(0, 8);

        // Lưu invoice PENDING
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(partnerId)
                .orderId(orderId)
                .email(partner.getUser() != null ? partner.getUser().getEmail() : "")
                .fullName(partner.getName())
                .totalAmount(BigDecimal.valueOf(totalSgdCents)) // cents
                .currency("SGD")
                .planName(targetPlan.getDisplayName())
                .billingPeriod(billingPeriod)
                .paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .build();
        invoiceSubRepository.save(invoice);

        String periodLabel = billingPeriod == BillingPeriod.YEARLY ? "Yearly" : "Monthly";

        try {
            // Stripe Checkout Session
            SessionCreateParams params = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl(stripeSuccessUrl + "&session_id={CHECKOUT_SESSION_ID}")
                    .setCancelUrl(stripeCancelUrl)
                    .setClientReferenceId(orderId)
                    .putMetadata("partnerId", partnerId.toString())
                    .putMetadata("planName", targetPlan.getDisplayName())
                    .putMetadata("billingPeriod", billingPeriod.name())
                    .putMetadata("orderId", orderId)
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setQuantity(1L)
                            .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                    .setCurrency("sgd")
                                    .setUnitAmount(totalSgdCents)
                                    .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                            .setName("MoovPark " + targetPlan.getDisplayName())
                                            .setDescription(periodLabel + " subscription — " + targetPlan.getDisplayName())
                                            .build())
                                    .build())
                            .build())
                    .build();

            Session session = Session.create(params);

            log.info("Stripe checkout created: orderId={}, sessionId={}, plan={}, period={}, centers={}",
                    orderId, session.getId(), targetPlan, billingPeriod, effectiveCenters);
            return new CheckoutResult(session.getUrl(), orderId, "stripe");

        } catch (Exception ex) {
            log.error("Stripe checkout creation failed: partnerId={}, plan={}", partnerId, targetPlan, ex);
            throw new BusinessException("Khong the tao Stripe checkout session: " + ex.getMessage());
        }
    }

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

        // Step 3: Chỉ xử lý subscription orders (prefix SUB-)
        if (!orderId.startsWith("SUB-")) {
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

        // Upgrade Partner plan
        if (invoice.getPartnerId() != null) {
            Partner partner = findPartner(invoice.getPartnerId());
            partner.setPlanName(invoice.getPlanName());
            partner.setIsTrial(false);

            // WHY dùng billingPeriod từ invoice thay vì hardcode +1 tháng?
            // -> YEARLY trả 1 lần cho 12 tháng, cần set expiry tương ứng.
            //    Default MONTHLY cho invoice cũ chưa có field này.
            BillingPeriod period = invoice.getBillingPeriod() != null
                    ? invoice.getBillingPeriod() : BillingPeriod.MONTHLY;
            partner.setSubscriptionExpiry(LocalDateTime.now().plusMonths(period.getMonths()));
            partnerRepository.save(partner);

            // WHY KHONG auto-provision slug nua?
            // -> User-pick subdomain flow: sau khi paid, user phai chu dong vao
            //    admin chon slug rieng (modal "Choose subdomain"). Slug khoa
            //    vinh vien sau assign -> khong duoc auto-gen (trung voi tenten/khac).
            // -> Subscription chi mo khoa quyen access feature; activation +
            //    chon slug la step rieng o admin/tenant-page.

            // Cascade plan xuống sub-partners (hyper-licensing).
            // WHY gọi cho mọi Partner (không chỉ CENTER)?
            // -> findByParentId() trả empty list nếu partner không có children → no-op,
            //    an toàn. Đơn giản hơn check type == CENTER rồi mới cascade.
            cascadePlanToChildren(partner);

            log.info("Partner plan upgraded: partnerId={}, newPlan={}, expiry={}",
                    partner.getId(), invoice.getPlanName(), partner.getSubscriptionExpiry());
        }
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
     * Build PlanInfo DTO với cả monthly + yearly pricing.
     *
     * WHY tính yearly ở đây thay vì trong PlanType?
     * -> PlanType chỉ chứa base monthly price. Yearly logic (discount %, tổng giá)
     *    thuộc về business rule nên nằm ở Service layer, dễ thay đổi discount
     *    mà không sửa enum.
     */
    private PlanInfo buildPlanInfo(PlanType p, boolean isCurrent, boolean canUpgrade) {
        return new PlanInfo(
                p.name(),
                p.getDisplayName(),
                p.getPriceVnd(),
                p.getPriceSgdCents(),
                BillingPeriod.YEARLY.calculateTotal(p.getPriceVnd()),
                BillingPeriod.YEARLY.calculateTotal(p.getPriceSgdCents()),
                BillingPeriod.YEARLY.getSavingsPercent(),
                p.getExtraCenterPriceVnd(),
                p.getExtraCenterPriceSgdCents(),
                p.getMinCenters(),
                getFeaturesForPlan(p),
                isCurrent,
                canUpgrade
        );
    }

    /**
     * Resolve centerCount thực tế dùng để tính price.
     *
     * WHY tách hàm riêng?
     * -> Logic dùng chung cho cả VNPay + Stripe checkout. Validation tập trung,
     *    enforce business rule "centerCount >= minCenters" và clamp về minCenters
     *    cho các plan không multi-center.
     */
    private int resolveCenterCount(PlanType plan, Integer requested) {
        // Plan không có extra center pricing → luôn dùng minCenters (1)
        if (plan.getExtraCenterPriceVnd() == 0 && plan.getExtraCenterPriceSgdCents() == 0) {
            return plan.getMinCenters();
        }
        int effective = requested != null ? requested : plan.getMinCenters();
        if (effective < plan.getMinCenters()) {
            throw new BusinessException(
                    "Số trung tâm tối thiểu cho gói " + plan.getDisplayName()
                    + " là " + plan.getMinCenters());
        }
        return effective;
    }

    /**
     * Tính tổng giá đã áp billing period + số center.
     * Formula: (basePrice + extraCenterPrice * (centerCount - minCenters)) * periodMultiplier * months
     */
    private long calculateTotal(long basePrice, long extraPrice, int centerCount,
                                 int minCenters, BillingPeriod period) {
        long monthlyTotal = basePrice + extraPrice * Math.max(0, centerCount - minCenters);
        return period.calculateTotal(monthlyTotal);
    }

    private List<String> getFeaturesForPlan(PlanType plan) {
        return switch (plan) {
            case TRIAL -> TRIAL_FEATURES;
            case PROFESSIONAL -> PROFESSIONAL_FEATURES;
            case PROFESSIONAL_PLUS -> PROFESSIONAL_PLUS_FEATURES;
        };
    }
}
