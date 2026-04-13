package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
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

    private static final List<String> PROFESSIONAL_FEATURES = List.of(
            "1 Center Location",
            "Class & schedule management",
            "Teacher & student management (basic limits)",
            "Student progress tracking",
            "Basic reports",
            "Email support",
            "Custom-branded center dashboard"
    );

    private static final List<String> PROFESSIONAL_PLUS_FEATURES = List.of(
            "Up to 3 Locations",
            "Full class, teacher & student management",
            "Publish courses on the public website",
            "Accept student registrations from the website",
            "Teacher applications",
            "Invite teachers",
            "Advanced analytics & reports"
    );

    private static final List<String> ENTERPRISE_FEATURES = List.of(
            "Unlimited Locations (>3)",
            "Unlimited students & teachers",
            "Full Platform Access",
            "Course publishing & online registrations",
            "White-label branding options",
            "Custom reports & advanced analytics",
            "Custom integrations (CRM, ERP, Payment systems, etc.)",
            "Dedicated account manager"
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
                    .map(p -> new PlanInfo(
                            p.name(),
                            p.getDisplayName(),
                            p.getPriceVnd(),
                            p.getPriceUsdCents(),
                            getFeaturesForPlan(p),
                            p == inheritedPlan,
                            false // sub-partner không được upgrade độc lập
                    ))
                    .toList();

            return new SubscriptionOverview(
                    inheritedPlan.getDisplayName(),
                    Boolean.TRUE.equals(center.getIsTrial()),
                    center.getTrialEndDate(),
                    center.getSubscriptionExpiry(),
                    plans,
                    false,              // canPurchase
                    center.getId(),     // inheritedFromCenterId
                    center.getName()    // inheritedFromCenterName
            );
        }

        // Top-level: CENTER hoặc standalone PARTNER
        PlanType currentPlan = PlanType.fromDisplayName(partner.getPlanName());
        boolean canPurchase = partner.getType() == PartnerType.CENTER;

        List<PlanInfo> plans = Arrays.stream(PlanType.values())
                .map(p -> new PlanInfo(
                        p.name(),
                        p.getDisplayName(),
                        p.getPriceVnd(),
                        p.getPriceUsdCents(),
                        getFeaturesForPlan(p),
                        p == currentPlan,
                        // Chỉ CENTER mới có quyền upgrade; PARTNER standalone thấy được pricing
                        // nhưng không upgrade được (phải register as CENTER trước)
                        canPurchase && p.ordinal() > currentPlan.ordinal()
                ))
                .toList();

        return new SubscriptionOverview(
                currentPlan.getDisplayName(),
                Boolean.TRUE.equals(partner.getIsTrial()),
                partner.getTrialEndDate(),
                partner.getSubscriptionExpiry(),
                plans,
                canPurchase,
                null,
                null
        );
    }

    // ===================================================
    // VNPAY CHECKOUT
    // ===================================================

    @Override
    @Transactional
    public CheckoutResult createVnPayCheckout(String planName, Integer partnerId, HttpServletRequest httpRequest) {
        Partner partner = findPartner(partnerId);
        PlanType targetPlan = validateUpgrade(partner, planName);

        // Tạo orderId unique cho idempotency
        String orderId = "SUB-" + partnerId + "-" + System.currentTimeMillis();

        // Lưu invoice PENDING trước khi redirect sang VNPay
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(partnerId)
                .orderId(orderId)
                .email(partner.getUser() != null ? partner.getUser().getEmail() : "")
                .fullName(partner.getName())
                .totalAmount(BigDecimal.valueOf(targetPlan.getPriceVnd()))
                .currency("VND")
                .planName(targetPlan.getDisplayName())
                .paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .build();
        invoiceSubRepository.save(invoice);

        // Tạo VNPay URL (reuse VnPayService hiện tại)
        String paymentUrl = vnPayService.createPaymentUrl(httpRequest, orderId, targetPlan.getPriceVnd());

        log.info("VNPay checkout created: orderId={}, plan={}, amount={}", orderId, targetPlan, targetPlan.getPriceVnd());
        return new CheckoutResult(paymentUrl, orderId, "vnpay");
    }

    // ===================================================
    // STRIPE CHECKOUT
    // ===================================================

    @Override
    @Transactional
    public CheckoutResult createStripeCheckout(String planName, Integer partnerId) {
        Partner partner = findPartner(partnerId);
        PlanType targetPlan = validateUpgrade(partner, planName);

        String orderId = "SUB-" + partnerId + "-" + UUID.randomUUID().toString().substring(0, 8);

        // Lưu invoice PENDING
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(partnerId)
                .orderId(orderId)
                .email(partner.getUser() != null ? partner.getUser().getEmail() : "")
                .fullName(partner.getName())
                .totalAmount(BigDecimal.valueOf(targetPlan.getPriceUsdCents())) // cents
                .currency("USD")
                .planName(targetPlan.getDisplayName())
                .paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .build();
        invoiceSubRepository.save(invoice);

        try {
            // Stripe Checkout Session
            SessionCreateParams params = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl(stripeSuccessUrl + "&session_id={CHECKOUT_SESSION_ID}")
                    .setCancelUrl(stripeCancelUrl)
                    .setClientReferenceId(orderId)
                    .putMetadata("partnerId", partnerId.toString())
                    .putMetadata("planName", targetPlan.getDisplayName())
                    .putMetadata("orderId", orderId)
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setQuantity(1L)
                            .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                    .setCurrency("usd")
                                    .setUnitAmount(targetPlan.getPriceUsdCents())
                                    .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                            .setName("MoovPark " + targetPlan.getDisplayName())
                                            .setDescription("Monthly subscription — " + targetPlan.getDisplayName())
                                            .build())
                                    .build())
                            .build())
                    .build();

            Session session = Session.create(params);

            log.info("Stripe checkout created: orderId={}, sessionId={}, plan={}", orderId, session.getId(), targetPlan);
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
     * WHY tách handleSuccess thay vì gộp vào IPN controller?
     * -> Cho phép reuse logic upgrade plan cho cả VNPay lẫn Stripe.
     *    Controller chỉ validate signature rồi delegate xuống đây.
     */
    @Override
    @Transactional
    public void handleVnPaySuccess(String orderId) {
        upgradePartnerPlan(orderId);
    }

    @Override
    @Transactional
    public void handleStripeSuccess(String sessionId) {
        try {
            Session session = Session.retrieve(sessionId);
            String orderId = session.getClientReferenceId();
            if (orderId == null) orderId = session.getMetadata().get("orderId");

            if ("complete".equals(session.getStatus()) || "paid".equals(session.getPaymentStatus())) {
                upgradePartnerPlan(orderId);
            } else {
                log.warn("Stripe session not paid: sessionId={}, status={}", sessionId, session.getStatus());
            }
        } catch (Exception ex) {
            log.error("Stripe success handling failed: sessionId={}", sessionId, ex);
            throw new BusinessException("Failed to process Stripe payment: " + ex.getMessage());
        }
    }

    // ===================================================
    // PRIVATE HELPERS
    // ===================================================

    private void upgradePartnerPlan(String orderId) {
        InvoiceSubscription invoice = invoiceSubRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + orderId));

        if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            log.info("Invoice already processed (idempotent): orderId={}", orderId);
            return;
        }

        // Mark invoice as PAID
        invoice.setPaymentStatus("PAID");
        invoice.setPaymentDate(LocalDateTime.now());
        invoiceSubRepository.save(invoice);

        // Upgrade Partner plan
        if (invoice.getPartnerId() != null) {
            Partner partner = findPartner(invoice.getPartnerId());
            partner.setPlanName(invoice.getPlanName());
            partner.setIsTrial(false);
            partner.setSubscriptionExpiry(LocalDateTime.now().plusMonths(1));
            partnerRepository.save(partner);

            // WHY auto-provision slug ở đây?
            // -> User vừa trả tiền, expect subdomain hoạt động ngay. Idempotent
            //    nên an toàn gọi nhiều lần (callback retry, upgrade tiếp,...).
            try {
                tenantService.ensureSlug(partner.getId());
            } catch (Exception ex) {
                // Không fail flow thanh toán nếu slug gen lỗi — log để admin fix sau
                log.error("Failed to ensure slug for partnerId={}", partner.getId(), ex);
            }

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
        }
        log.info("Plan cascaded from centerId={} to {} sub-partners: plan={}",
                center.getId(), children.size(), center.getPlanName());
    }

    private List<String> getFeaturesForPlan(PlanType plan) {
        return switch (plan) {
            case TRIAL -> null;
            case PROFESSIONAL -> PROFESSIONAL_FEATURES;
            case PROFESSIONAL_PLUS -> PROFESSIONAL_PLUS_FEATURES;
            case ENTERPRISE -> ENTERPRISE_FEATURES;
        };
    }
}
