package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo;
import com.moovpark.moovparkbackend.dto.request.PromoRequests.ValidatePromoRequest;
import com.moovpark.moovparkbackend.dto.response.PromoResponses.PromoValidation;
import com.moovpark.moovparkbackend.dto.response.PublicInvoiceResponses.InvoiceRequestView;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.AiAddonSubscription;
import com.moovpark.moovparkbackend.models.AiCreditTopUpGrant;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlanPricing;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import com.moovpark.moovparkbackend.models.enums.AffiliateAttributionSource;
import com.moovpark.moovparkbackend.models.enums.AiAddonTier;
import com.moovpark.moovparkbackend.models.enums.AiCreditPurchase;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.services.subscription.PlanChangePolicy;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.AiAddonSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.AiCreditTopUpGrantRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PlanPricingRepository;
import com.moovpark.moovparkbackend.repositories.SubscriptionPlanRepository;
import com.moovpark.moovparkbackend.services.SubscriptionPaidEvent;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.payment.dto.CheckoutPreparation;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.PaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.SettlementConverter;
import com.moovpark.moovparkbackend.services.promo.PromoService;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * SubscriptionService — business logic về plan, pricing, quota.
 *
 * WHY KHÔNG có gateway dependency?
 * -> Mọi tương tác với VNPAY/Stripe nằm ở PaymentService + PaymentGateway.
 *    Service này chỉ build "prep" (invoice draft + metadata) cho PaymentService.
 *    Ngoại lệ: {@code getOverview} hỏi PaymentGatewayResolver xem partner sẽ trả qua
 *    cổng nào (VNPAY/PayPal) để FE hiện đúng cổng + tiền tệ — chỉ đọc, không gọi cổng.
 *    Tương tự {@link SettlementConverter}: nó KHÔNG gọi cổng nào cả,
 *    chỉ giữ tỷ giá quy đổi để {@code getOverview} nói cho FE biết khách quốc tế
 *    sẽ bị trừ bao nhiêu VND. Đọc tỷ giá qua nó thay vì tự khai @Value lần nữa —
 *    hai nơi giữ hai giá trị tỷ giá là kiểu bug im lặng tệ nhất trong thanh toán.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionServiceImpl implements SubscriptionService {

    private final PartnerRepository partnerRepository;
    private final InvoiceSubscriptionRepository invoiceSubRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PlanPricingRepository pricingRepository;
    private final TenantService tenantService;
    private final ApplicationEventPublisher eventPublisher;
    private final SettlementConverter settlementConverter;
    private final PromoService promoService;
    private final AffiliateService affiliateService;
    private final AiAddonSubscriptionRepository aiAddonSubscriptionRepository;
    private final AiCreditTopUpGrantRepository aiCreditTopUpGrantRepository;
    private final FlexibleAddonService flexibleAddonService;
    private final PaymentGatewayResolver gatewayResolver;
    private final TalentWalletPolicy talentWalletPolicy;
    private final TalentWalletService talentWalletService;
    private final com.moovpark.moovparkbackend.services.talent.TalentPosterAccess talentPosterAccess;
    private final com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator planQuotaValidator;
    private final com.moovpark.moovparkbackend.services.subscription.SubscriptionInvoicePdfService invoicePdfService;

    /** Trần số trung tâm (partner) gói Professional — top-up/upgrade không vượt. */
    private static final int MAX_PARTNERS = 10;
    // Trần tuyệt đối số học viên 1 Center — top-up block không được vượt (10 chi nhánh × 500 × 2).
    private static final int MAX_STUDENT_LIMIT = 10000;

    // Features da move sang DB (subscription_plans.features jsonb) tu migration
    // V20260525_02 — admin edit qua /admin/system/pricing. buildPlanInfo() doc tu
    // SubscriptionPlan.features.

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
            SettlementQuote quote = settlementQuoteFor(center.getCountry());

            return new SubscriptionOverview(
                    inheritedType.getDisplayName(),
                    Boolean.TRUE.equals(center.getIsTrial()),
                    center.getTrialEndDate(),
                    center.getSubscriptionExpiry(),
                    Boolean.TRUE.equals(center.getTrialLocked()),
                    plans,
                    false,              // canPurchase
                    center.getId(),
                    center.getName(),
                    center.getCountry(),
                    quote.currency(),
                    quote.rate(),
                    quote.provider()
            );
        }

        // Top-level: CENTER hoặc COMPLEX (Enterprise) hoặc standalone PARTNER
        PlanType currentType = PlanType.fromDisplayName(partner.getPlanName());
        boolean canPurchase = partner.getType() == PartnerType.CENTER
                && currentType.isPurchasable();

        List<PlanInfo> plans = buildPlanInfoList(currentType, canPurchase);
        SettlementQuote quote = settlementQuoteFor(partner.getCountry());

        return new SubscriptionOverview(
                currentType.getDisplayName(),
                Boolean.TRUE.equals(partner.getIsTrial()),
                partner.getTrialEndDate(),
                partner.getSubscriptionExpiry(),
                Boolean.TRUE.equals(partner.getTrialLocked()),
                plans,
                canPurchase,
                null,
                null,
                partner.getCountry(),
                quote.currency(),
                quote.rate(),
                quote.provider()
        );
    }

    /** Cổng sẽ thu tiền + tiền tệ thực thu + tỷ giá (null khi không quy đổi). */
    private record SettlementQuote(String provider, String currency, BigDecimal rate) {}

    /**
     * FE cần biết khách sẽ trả qua cổng nào, bằng tiền gì, để hiện đúng màn xác nhận.
     *
     * <p>Chọn cổng bằng CHÍNH resolver mà checkout dùng, nên màn xác nhận không thể nói
     * một đằng còn checkout làm một nẻo:</p>
     * <ul>
     *   <li>VN → VNPAY, VND, rate null.</li>
     *   <li>Quốc tế → PayPal, USD, rate null — trả đúng giá niêm yết, không có dòng
     *       "≈ ₫X" nào nữa.</li>
     *   <li>Quốc tế khi PayPal tắt → VNPAY, VND, rate = tỷ giá đang áp dụng; FE hiện
     *       "Bạn sẽ được tính phí ₫X" và gửi lại rate này làm quotedFxRate.</li>
     * </ul>
     */
    private SettlementQuote settlementQuoteFor(String country) {
        PaymentGateway gateway = gatewayResolver.resolveForCountry(country);
        String provider = gateway.provider().name().toLowerCase();
        String listed = CurrencyResolver.resolveSubscriptionCurrency(country);
        if (gateway.acceptsCurrency(listed)) {
            return new SettlementQuote(provider, listed, null);
        }
        return new SettlementQuote(provider, SettlementConverter.SETTLEMENT_CURRENCY,
                settlementConverter.currentRate(listed));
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
        List<SubscriptionPlan> activePlans = planRepository.findAllActiveOrdered();
        // Giá active của mọi gói: 1 câu (trước: 1 câu mỗi gói).
        Map<Integer, PlanPricing> pricingByPlan = pricingRepository.findActiveByPlanIds(
                activePlans.stream().map(SubscriptionPlan::getId).toList(), LocalDateTime.now());
        return activePlans.stream()
                // WHY filter ENTERPRISE + PROFESSIONAL_PLUS (KHÔNG còn ẩn HYPER_LICENSING)?
                // -> Trial: isPurchasable=false nhưng vẫn show (user thấy "current"/so sánh).
                //    ENTERPRISE (deprecated) + PROFESSIONAL_PLUS (merged vào Pro): ẩn.
                //    HYPER_LICENSING: GIỜ HIỂN THỊ (gói thứ 3) nhưng canUpgrade=false →
                //    FE render nút "Liên hệ" thay vì mua. Đặc điểm đọc từ DB features_i18n.
                .filter(p -> !"ENTERPRISE".equals(p.getCode())
                          && !"PROFESSIONAL_PLUS".equals(p.getCode()))
                .map(plan -> {
                    PlanType type = safeResolveType(plan.getCode());
                    PlanPricing pricing = pricingByPlan.get(plan.getId());
                    if (pricing == null) {
                        // Pricing thiếu → skip plan này (sẽ bị filter bằng null check sau)
                        log.warn("No active pricing for plan {} — hiding from list", plan.getCode());
                        return null;
                    }
                    boolean isCurrent = type == currentType;
                    // canUpgrade=true CHI khi tier cao hon current → Trial luon false
                    // (khong downgrade ve Trial duoc). isPurchasable cua plan KHONG
                    // anh huong canUpgrade vi BE da filter ENTERPRISE roi; Trial co
                    // isPurchasable=false nhung ordinal=0 → canUpgrade tu nhien false.
                    // HYPER_LICENSING không bán qua page → luôn canUpgrade=false (FE → "Liên hệ").
                    boolean canUpgrade = canPurchase
                            && !"HYPER_LICENSING".equals(plan.getCode())
                            && type.ordinal() > currentType.ordinal();
                    return buildPlanInfo(plan, pricing, isCurrent, canUpgrade);
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    /** PlanType.valueOf an toàn — code DB có thể không khớp enum nếu admin tạo plan mới. */
    private PlanType safeResolveType(String code) {
        // DB code differs intentionally from the enum constant. Falling through
        // to TRIAL marks both Trial and SCALE-UP as current for Trial accounts.
        if ("HYPER_LICENSING".equalsIgnoreCase(code)) {
            return PlanType.HYPER_LICENSE;
        }
        try {
            return PlanType.valueOf(code);
        } catch (IllegalArgumentException ex) {
            return PlanType.TRIAL;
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
            throw new BusinessException("Number of additional Partners must be > 0");
        }
        Partner partner = findPartner(partnerId);
        if (partner.getType() != PartnerType.CENTER) {
            throw new BusinessException("Only Centers can top up Partner slots");
        }
        if (partner.getSubscriptionExpiry() == null || partner.getIsTrial() == Boolean.TRUE) {
            throw new BusinessException(
                    "An active paid plan is required to top up. Please upgrade to Pro/Plus first.");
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
                    "Plan " + currentType.getDisplayName() + " does not support Partner slot top-ups. "
                    + "Please upgrade to Plus.");
        }

        // Proration calc
        LocalDateTime now = LocalDateTime.now();
        long daysRemaining = Math.max(1, java.time.Duration.between(now, partner.getSubscriptionExpiry()).toDays());

        // WHY infer billing period thay vì lưu Partner.billingPeriod?
        // -> Partner không lưu period — chỉ lưu expiry. Suy ngược: nếu remaining
        //    > 60 ngày → yearly cycle (365 days), ngược lại monthly (30 days).
        //    Edge case: user mới mua yearly, gần expiry → fallback monthly,
        //    giá rẻ cho user → acceptable.
        boolean yearly = daysRemaining > 60;
        long totalDays = yearly ? 365 : 30;

        // WHY quy extra về giá THEO CHU KỲ trước khi prorate?
        // -> extraVnd/extraSgdCents là đơn giá THÁNG (đã trừ promo). Nếu prorate
        //    thẳng theo daysRemaining/365 thì thừa số chu kỳ bị TRIỆT TIÊU: slot
        //    top-up trên gói NĂM chỉ thu bằng ~1 tháng cho cả năm — rẻ hơn ~12 lần
        //    so với mua kèm gói (calculateTotal nhân extra ×12 + yearly discount).
        //    Dùng chung PlanPricing.toYearly() để đồng bộ đúng công thức upgrade.
        long cycleExtraVnd = yearly ? resolved.pricing().toYearly(extraVnd) : extraVnd;
        long cycleExtraSgdCents = yearly ? resolved.pricing().toYearly(extraSgdCents) : extraSgdCents;

        // Prorate theo phần thời gian còn lại của chu kỳ hiện tại.
        long proratedVnd = cycleExtraVnd * additionalPartners * daysRemaining / totalDays;
        long proratedSgdCents = cycleExtraSgdCents * additionalPartners * daysRemaining / totalDays;

        int currentQuota = partner.getPartnerQuota() != null
                ? partner.getPartnerQuota() : resolved.plan().getMinPartners();

        // Cap: Professional tối đa MAX_PARTNERS trung tâm. Đang 5 + top-up 10 → chặn,
        // chỉ cho thêm tối đa (MAX - current). Vượt → fail rõ số còn cho phép.
        int allowedMore = MAX_PARTNERS - currentQuota;
        if (allowedMore <= 0) {
            throw new BusinessException(
                    "Reached the maximum of " + MAX_PARTNERS + " centers — cannot top up further.");
        }
        if (additionalPartners > allowedMore) {
            throw new BusinessException(
                    "Plan " + currentType.getDisplayName() + " allows at most " + MAX_PARTNERS
                    + " centers. Currently " + currentQuota + ", you can add at most "
                    + allowedMore + " (you selected " + additionalPartners + ").");
        }

        return new TopUpContext(partner, resolved, additionalPartners, currentQuota,
                currentQuota + additionalPartners, daysRemaining, totalDays,
                extraVnd, extraSgdCents, proratedVnd, proratedSgdCents);
    }

    @Override
    @Transactional(readOnly = true)
    public TopUpPreview previewTopUp(int additionalPartners, Integer partnerId) {
        TopUpContext ctx = buildTopUpContext(additionalPartners, partnerId);
        String currency = CurrencyResolver.resolveSubscriptionCurrency(ctx.partner.getCountry());
        return new TopUpPreview(
                ctx.additionalPartners, ctx.currentQuota, ctx.newQuota,
                ctx.daysRemaining, ctx.totalDays,
                ctx.extraVnd, ctx.extraSgdCents,
                ctx.proratedVnd, ctx.proratedSgdCents,
                currency,
                amountFor(currency, ctx.proratedVnd, ctx.proratedSgdCents),
                ctx.resolved.plan().getDisplayName()
        );
    }

    /**
     * Chọn số tiền đúng theo currency đã resolve.
     *
     * <p>Về lại 2 nhánh sau khi bỏ tầng giá EUR (2026-09-07): VND cho khách Việt
     * Nam, giá quốc tế cho mọi nước còn lại. Tham số vẫn tên {@code sgd} vì cột DB
     * giữ tên legacy {@code *_sgd_cents} dù nội dung là USD — xem CurrencyResolver
     * .INTERNATIONAL_CURRENCY.</p>
     */
    private static long amountFor(String currency, long vnd, long sgd) {
        return "VND".equals(currency) ? vnd : sgd;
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
                // WHY phủ định "VND" thay vì so bằng "USD"? Cột này giữ giá QUỐC TẾ bất
                // kể nhãn tiền tệ đời nào (legacy "SGD", hiện tại "USD"). Hardcode tên
                // đồng tiền ở đây từng làm cột im lặng ghi null ngay lần đổi SGD→USD,
                // mất trắng snapshot giá.
                .extraPartnerPriceSgdCents(!"VND".equals(currency) ? ctx.extraSgdCents : null)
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
    // TOP-UP BLOCK HỌC VIÊN (mirror partner-slot top-up)
    // ===================================================

    @Override
    @Transactional(readOnly = true)
    public StudentTopUpPreview previewStudentTopUp(int additionalBlocks, Integer partnerId) {
        StudentTopUpContext ctx = buildStudentTopUpContext(additionalBlocks, partnerId);
        String currency = CurrencyResolver.resolveSubscriptionCurrency(ctx.partner.getCountry());
        return new StudentTopUpPreview(
                ctx.additionalBlocks, PlanPricing.STUDENTS_PER_BLOCK,
                ctx.currentBlocks, ctx.newBlocks,
                ctx.currentLimit, ctx.newLimit,
                ctx.daysRemaining, ctx.totalDays,
                ctx.blockVnd, ctx.blockSgdCents,
                ctx.proratedVnd, ctx.proratedSgdCents,
                currency,
                amountFor(currency, ctx.proratedVnd, ctx.proratedSgdCents),
                ctx.resolved.plan().getDisplayName()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutPreparation prepareStudentTopUpCheckout(Partner partner, int additionalBlocks,
                                                           String promoCode, String orderId) {
        StudentTopUpContext ctx = buildStudentTopUpContext(additionalBlocks, partner.getId());
        String currency = CurrencyResolver.resolveSubscriptionCurrency(partner.getCountry());
        boolean isVn = "VND".equals(currency);
        long baseTotal = amountFor(currency, ctx.proratedVnd, ctx.proratedSgdCents);

        DiscountOutcome discount = applyDiscountIfPresent(
                promoCode, baseTotal, isVn, null, null, true, partner.getId());
        long total = discount != null ? discount.finalAmount() : baseTotal;

        InvoiceSubscription invoice = buildStudentTopUpInvoice(ctx, orderId, currency, total);
        stampDiscount(invoice, discount);

        String description = "MoovPark - " + additionalBlocks + " student block(s) ("
                + (ctx.additionalBlocks * PlanPricing.STUDENTS_PER_BLOCK) + " students, "
                + ctx.daysRemaining + " days prorated)";

        Map<String, String> metadata = Map.of(
                "partnerId", partner.getId().toString(),
                "purchaseType", "TOP_UP_STUDENT",
                "additionalStudentBlocks", String.valueOf(additionalBlocks),
                "orderId", orderId
        );

        return new CheckoutPreparation(invoice, total, currency, description, metadata);
    }

    /**
     * Prorate block HS y hệt partner-slot: quy giá block về chu kỳ rồi nhân
     * (daysRemaining/totalDays). Dùng chung toYearly() để không lệch giá yearly.
     */
    private StudentTopUpContext buildStudentTopUpContext(int additionalBlocks, Integer partnerId) {
        if (additionalBlocks <= 0) {
            throw new BusinessException("Number of additional student blocks must be > 0");
        }
        Partner partner = findPartner(partnerId);
        if (partner.getType() != PartnerType.CENTER) {
            throw new BusinessException("Only Centers can top up student blocks");
        }
        if (partner.getSubscriptionExpiry() == null || partner.getIsTrial() == Boolean.TRUE) {
            throw new BusinessException(
                    "An active paid plan is required to top up. Please upgrade your plan first.");
        }

        PlanType currentType = PlanType.fromDisplayName(partner.getPlanName());
        ResolvedPlan resolved = resolveActivePlan(currentType);

        long blockVnd = resolved.pricing().discountedStudentBlockVnd();
        long blockSgdCents = resolved.pricing().discountedStudentBlockSgdCents();
        if (blockVnd == 0 && blockSgdCents == 0) {
            throw new BusinessException(
                    "Plan " + currentType.getDisplayName() + " does not support buying additional student blocks.");
        }

        LocalDateTime now = LocalDateTime.now();
        long daysRemaining = Math.max(1, java.time.Duration.between(now, partner.getSubscriptionExpiry()).toDays());
        boolean yearly = daysRemaining > 60;
        long totalDays = yearly ? 365 : 30;

        long cycleBlockVnd = yearly ? resolved.pricing().toYearly(blockVnd) : blockVnd;
        long cycleBlockSgdCents = yearly ? resolved.pricing().toYearly(blockSgdCents) : blockSgdCents;

        long proratedVnd = cycleBlockVnd * additionalBlocks * daysRemaining / totalDays;
        long proratedSgdCents = cycleBlockSgdCents * additionalBlocks * daysRemaining / totalDays;

        int currentBlocks = partner.getExtraStudentBlocks() != null ? partner.getExtraStudentBlocks() : 0;
        int newBlocks = currentBlocks + additionalBlocks;
        int partners = partner.getPartnerQuota() != null
                ? partner.getPartnerQuota() : resolved.plan().getMinPartners();
        int currentLimit = (partners + currentBlocks) * PlanPricing.STUDENTS_PER_BLOCK;
        int newLimit = (partners + newBlocks) * PlanPricing.STUDENTS_PER_BLOCK;

        // Trần tuyệt đối 10.000 HS — không cho mua vượt (chặn cả khi FE bị bypass).
        if (newLimit > MAX_STUDENT_LIMIT) {
            int remainingBlocks = Math.max(0, (MAX_STUDENT_LIMIT - currentLimit) / PlanPricing.STUDENTS_PER_BLOCK);
            throw new BusinessException("Exceeds the cap of " + MAX_STUDENT_LIMIT + " students. You can buy at most "
                    + remainingBlocks + " block.");
        }

        return new StudentTopUpContext(partner, resolved, additionalBlocks, currentBlocks, newBlocks,
                currentLimit, newLimit, daysRemaining, totalDays, blockVnd, blockSgdCents,
                proratedVnd, proratedSgdCents);
    }

    private InvoiceSubscription buildStudentTopUpInvoice(StudentTopUpContext ctx, String orderId,
                                                         String currency, long totalAmount) {
        return InvoiceSubscription.builder()
                .partnerId(ctx.partner.getId())
                .orderId(orderId)
                .email(ctx.partner.getUser() != null ? ctx.partner.getUser().getEmail() : "")
                .fullName(ctx.partner.getName())
                .totalAmount(BigDecimal.valueOf(totalAmount))
                .currency(currency)
                .planName(ctx.resolved.plan().getDisplayName())
                .billingPeriod(BillingPeriod.MONTHLY) // value không matter, callback ignore
                .purchaseType("TOP_UP_STUDENT")
                .paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .pricingId(ctx.resolved.pricing().getId())
                .studentBlocks(ctx.newBlocks)  // absolute new total — callback set partner.extraStudentBlocks = này
                // Snapshot đơn giá block vào cột extra_partner_price_* (tái dụng, không thêm cột invoice).
                .extraPartnerPriceVnd("VND".equals(currency) ? ctx.blockVnd : null)
                .extraPartnerPriceSgdCents(!"VND".equals(currency) ? ctx.blockSgdCents : null)
                .discountPercent(ctx.resolved.pricing().getDiscountPercent())
                .build();
    }

    private record StudentTopUpContext(
            Partner partner, ResolvedPlan resolved,
            int additionalBlocks, int currentBlocks, int newBlocks,
            int currentLimit, int newLimit,
            long daysRemaining, long totalDays,
            long blockVnd, long blockSgdCents,
            long proratedVnd, long proratedSgdCents) {}


    // ===================================================
    // INTERNAL API cho PaymentService orchestrator
    // ===================================================

    /**
     * Build CheckoutPreparation cho UPGRADE — KHÔNG save invoice, KHÔNG gọi gateway.
     *
     * WHY duplicate logic của createVnPayCheckout/createStripeCheckout?
     * -> Hai method cũ TRỘN tất cả: validate + tính giá + build invoice + save +
     *    gọi gateway. Method này tách riêng phần "prepare", trả invoice chưa save
     *    để PaymentService chủ động kiểm soát transaction. Sau khi FE migrate
     *    xong, 2 method cũ sẽ bị xóa.
     */
    // noRollbackFor: this method only reads. When the dunning job calls it inside its own transaction and swallows the
    // failure of ONE tenant, the default rollback rule marked that outer transaction rollback-only, so the whole daily run
    // (reminder stages, demotions) was rolled back with UnexpectedRollbackException (code review 25/11, reproduced in
    // SubscriptionDunningIT). Callers still receive the exception.
    @Override
    @Transactional(readOnly = true, noRollbackFor = RuntimeException.class)
    public CheckoutPreparation prepareUpgradeCheckout(Partner partner, String planName,
                                                       BillingPeriod billingPeriod,
                                                       Integer centerCount,
                                                       InvoiceInfo invoiceInfo,
                                                       String promoCode,
                                                       String aiAddonTierCode,
                                                       List<String> flexibleAddonCodes,
                                                       boolean talentRenewalTermsAccepted,
                                                       String talentTermsVersion,
                                                       String orderId) {
        PlanType targetType = validateUpgrade(partner, planName);
        ResolvedPlan resolved = resolveActivePlan(targetType);
        int effectivePartners = resolvePartnerQuota(resolved, centerCount);

        String currency = CurrencyResolver.resolveSubscriptionCurrency(partner.getCountry());
        boolean isVn = "VND".equals(currency);

        long unitVnd = resolved.pricing().discountedBaseVnd();
        long extraVnd = resolved.pricing().discountedExtraPartnerVnd();
        long unitSgdCents = resolved.pricing().discountedBaseSgdCents();
        long extraSgdCents = resolved.pricing().discountedExtraPartnerSgdCents();

        long totalVnd = calculateTotal(unitVnd, extraVnd, effectivePartners,
                resolved.plan().getMinPartners(), billingPeriod,
                resolved.pricing().getYearlyDiscountPercent());
        long totalSgdCents = calculateTotal(unitSgdCents, extraSgdCents, effectivePartners,
                resolved.plan().getMinPartners(), billingPeriod,
                resolved.pricing().getYearlyDiscountPercent());
        long baseTotal = amountFor(currency, totalVnd, totalSgdCents);

        // Áp mã giảm giá (nếu user nhập) — server RE-VALIDATE + RE-TÍNH, không tin FE.
        // Mã áp lên giá CUỐI (sau promo gói + yearly) → giảm chồng multiplicative.
        // Thử affiliate TRƯỚC promo — xem applyDiscountIfPresent.
        DiscountOutcome discount = applyDiscountIfPresent(
                promoCode, baseTotal, isVn, targetType.name(), billingPeriod.name(), false, partner.getId());
        long subscriptionTotal = discount != null ? discount.finalAmount() : baseTotal;
        AiAddonTier bundledAiTier = aiAddonTierCode == null || aiAddonTierCode.isBlank()
                ? null : AiAddonTier.parse(aiAddonTierCode);
        long aiTotal = bundledAiTier == null ? 0L
                : (isVn ? bundledAiTier.priceVnd() : bundledAiTier.priceUsdCents())
                  * billingPeriod.getMonths();
        Set<FlexibleAddonCode> bundledFlexibleAddons = parseFlexibleAddonCodes(flexibleAddonCodes);
        if (bundledFlexibleAddons.contains(FlexibleAddonCode.TALENT_NETWORK)) {
            flexibleAddonService.assertTalentTermsAccepted(
                    talentRenewalTermsAccepted, talentTermsVersion);
        }
        // Talent is free for its first 12 months. Website is charged for the same
        // number of months as the core plan and is already at its net -50% price.
        long flexibleAddonTotal = bundledFlexibleAddons.stream()
                .filter(code -> code != FlexibleAddonCode.TALENT_NETWORK)
                .mapToLong(code -> (isVn ? code.monthlyPriceVnd() : code.monthlyPriceUsdCents())
                        * billingPeriod.getMonths())
                .sum();
        // TC-F-02: credit the unused time of the current paid period (capped at the new plan price).
        long credit = computeUpgradeCredit(partner, currency, subscriptionTotal);
        long total = Math.addExact(Math.addExact(subscriptionTotal - credit, aiTotal), flexibleAddonTotal);

        // Snapshot giá theo đúng cột của currency đang thu; cột còn lại để null.
        InvoiceSubscription invoice = buildInvoiceSnapshot(
                partner, orderId, currency, total, resolved, effectivePartners,
                billingPeriod,
                isVn ? unitVnd : null,
                isVn ? extraVnd : null,
                isVn ? null : unitSgdCents,
                isVn ? null : extraSgdCents);

        // Snapshot mã giảm giá vào invoice (mã + số tiền giảm) cho audit/hoá đơn.
        stampDiscount(invoice, discount);
        invoice.setProrationCredit(credit > 0 ? -credit : null);
        // TC-F-04: a renewal of the current paid plan becomes overdue when the paid period ends.
        // The renewal of a SCHEDULED downgrade (lower plan, billed once the paid period has ended) is overdue from the same date,
        // otherwise dunning would not remind about it and the job would create a new one on every run.
        boolean renewsScheduledDowngrade = partner.getScheduledPlanName() != null && partner.getSubscriptionExpiry() != null
                && !partner.getSubscriptionExpiry().isAfter(LocalDateTime.now())
                && resolved.plan().getDisplayName().equalsIgnoreCase(partner.getScheduledPlanName());
        if (partner.getSubscriptionExpiry() != null && !partner.isTrialPlan()
                && (resolved.plan().getDisplayName().equalsIgnoreCase(partner.getPlanName()) || renewsScheduledDowngrade)) {
            invoice.setDueDate(partner.getSubscriptionExpiry());
        }
        invoice.setAiAddonTier(bundledAiTier != null ? bundledAiTier.name() : null);
        invoice.setFlexibleAddonCodes(bundledFlexibleAddons.isEmpty() ? null
                : String.join(",", bundledFlexibleAddons.stream().map(Enum::name).toList()));
        invoice.setTalentRenewalTermsAccepted(talentRenewalTermsAccepted);
        invoice.setTalentTermsVersion(talentTermsVersion);

        // Stamp corporate invoice info NEU user yeu cau.
        // WHY o day thay vi tham so cua buildInvoiceSnapshot()?
        //   buildInvoiceSnapshot dung chung cho UPGRADE va se reuse cho cac flow
        //   khac. Invoice info la concern rieng cua UPGRADE flow (MVP top-up
        //   chua expose), giu helper thuan tuy ve pricing snapshot. Stamp ngoai
        //   = explicit hon, khong them noise vao signature 11 tham so cua helper.
        applyInvoiceInfo(invoice, invoiceInfo);

        // WHY tranh em-dash "—" va ky tu non-ASCII?
        // -> VNPAY OrderInfo phai khop chinh xac giua ben gui va ben verify hash.
        //    Em-dash U+2014 dac biet de bug encoding: jvm va VNPAY xu ly khac nhau
        //    → "Sai chu ky" tu cong thanh toan. Dung "-" don gian.
        String description = "MoovPark " + resolved.plan().getDisplayName()
                + (bundledAiTier != null ? " + Moov AI " + bundledAiTier.name().substring(3) : "")
                + " - " + (billingPeriod == BillingPeriod.YEARLY ? "Yearly" : "Monthly");

        Map<String, String> metadata = Map.of(
                "partnerId", partner.getId().toString(),
                "planName", resolved.plan().getDisplayName(),
                "billingPeriod", billingPeriod.name(),
                "purchaseType", "UPGRADE",
                "orderId", orderId
        );

        return new CheckoutPreparation(invoice, total, currency, description, metadata);
    }

    /**
     * Credit = unusedDays / periodDays x amount paid for the current period, capped at the new
     * plan price. Zero for trial / no paid history / currency mismatch / expired period.
     * Note: amount paid is the whole previous invoice total (add-ons included); the cap bounds it.
     */
    private long computeUpgradeCredit(Partner partner, String currency, long newPlanPrice) {
        LocalDateTime expiry = partner.getSubscriptionExpiry();
        if (expiry == null || Boolean.TRUE.equals(partner.getIsTrial())) return 0;
        LocalDateTime now = LocalDateTime.now();
        if (!expiry.isAfter(now)) return 0;
        return invoiceSubRepository
                .findFirstByPartnerIdAndPaymentStatusAndPurchaseTypeOrderByPaymentDateDesc(
                        partner.getId(), "PAID", "UPGRADE")
                .filter(prev -> currency.equalsIgnoreCase(prev.getCurrency()) && prev.getTotalAmount() != null)
                .map(prev -> {
                    int months = prev.getBillingPeriod() != null ? prev.getBillingPeriod().getMonths() : 1;
                    long periodDays = PlanChangePolicy.wholeDays(expiry.minusMonths(months), expiry);
                    long unusedDays = PlanChangePolicy.wholeDays(now, expiry);
                    // Credit the PLAN part of what was paid, not bundled add-ons (those are not refundable as plan time).
                    long addons = PlanChangePolicy.bundledAddonsTotal(prev.getAiAddonTier(), prev.getFlexibleAddonCodes(),
                            months, "VND".equalsIgnoreCase(prev.getCurrency()));
                    long planPaid = Math.max(0, prev.getTotalAmount().longValueExact() - addons);
                    return PlanChangePolicy.upgradeCredit(planPaid, unusedDays, periodDays, newPlanPrice);
                })
                .orElse(0L);
    }

    @Override
    @Transactional
    public DowngradeScheduled scheduleDowngrade(Integer partnerId, String targetPlanName) {
        Partner partner = findPartner(partnerId);
        if (partner.getParentId() != null || partner.getType() != PartnerType.CENTER) {
            throw new BusinessException("Only Center accounts can change plans.");
        }
        PlanType current = PlanType.fromDisplayName(partner.getPlanName());
        PlanType target = PlanChangePolicy.parseTargetPlan(targetPlanName)
                .orElseThrow(() -> new BusinessException("Unknown plan: " + targetPlanName));
        if (current == PlanType.ENTERPRISE || current == PlanType.HYPER_LICENSE
                || target == PlanType.ENTERPRISE || target == PlanType.HYPER_LICENSE) {
            throw new BusinessException("Hyper Licensing plans cannot be changed via the subscription page.");
        }
        if (!PlanChangePolicy.isDowngrade(current, target)) {
            throw new BusinessException("The target plan is not a downgrade. Current plan: " + current.getDisplayName());
        }
        if (partner.getSubscriptionExpiry() == null || !partner.getSubscriptionExpiry().isAfter(LocalDateTime.now())) {
            throw new BusinessException("There is no active paid period to downgrade from.");
        }
        List<String> blockers = planQuotaValidator.downgradeBlockers(partnerId, target);
        if (!blockers.isEmpty()) {
            throw new BusinessException("Cannot downgrade to " + target.getDisplayName()
                    + ": current usage exceeds the plan limits: " + String.join(", ", blockers)
                    + ". Reduce usage first.");
        }
        partner.setScheduledPlanName(target.getDisplayName());
        partnerRepository.save(partner);
        String warning = "Your plan stays " + current.getDisplayName() + " until the current period ends; then it switches to "
                + target.getDisplayName() + " and features beyond its limits become unavailable. No refund is issued.";
        return new DowngradeScheduled(target.getDisplayName(),
                toInstantUtc(partner.getSubscriptionExpiry()), warning);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] renderMyInvoicePdf(Integer partnerId, String orderId) {
        InvoiceSubscription invoice = invoiceSubRepository.findByOrderId(orderId)
                .filter(inv -> partnerId.equals(inv.getPartnerId()))
                // 404 (not 403) for other tenants' orders so order ids cannot be probed.
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + orderId));
        if (!"PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            throw new BusinessException("The order has not been paid, so no invoice PDF is available.");
        }
        return invoicePdfService.render(invoice, findPartner(partnerId).getName());
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutPreparation prepareFlexibleAddonCheckout(Partner partner,
                                                             String addonCode,
                                                             String orderId) {
        FlexibleAddonCode code = FlexibleAddonCode.parse(addonCode);
        flexibleAddonService.assertPaidCheckoutAllowed(partner, code);
        String currency = CurrencyResolver.resolveSubscriptionCurrency(partner.getCountry());
        boolean isVnd = "VND".equals(currency);
        long total = isVnd ? code.monthlyPriceVnd() : code.monthlyPriceUsdCents();

        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(partner.getId())
                .orderId(orderId)
                .email(partner.getUser() != null ? partner.getUser().getEmail() : "")
                .fullName(partner.getName())
                .totalAmount(BigDecimal.valueOf(total))
                .currency(currency)
                .planName(code.displayName())
                .billingPeriod(BillingPeriod.MONTHLY)
                .purchaseType("FLEX_ADDON")
                .addonCode(code.name())
                .paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .unitPriceVnd(isVnd ? code.monthlyPriceVnd() : null)
                .unitPriceSgdCents(isVnd ? null : code.monthlyPriceUsdCents())
                .discountPercent(BigDecimal.valueOf(code.discountPercent()))
                .build();

        Map<String, String> metadata = Map.of(
                "partnerId", partner.getId().toString(),
                "purchaseType", "FLEX_ADDON",
                "addonCode", code.name(),
                "orderId", orderId);
        return new CheckoutPreparation(invoice, total, currency,
                "MoovPark " + code.displayName() + " - Monthly", metadata);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutPreparation prepareTopUpCheckout(Partner partner, int additionalPartners,
                                                     String promoCode, String orderId) {
        TopUpContext ctx = buildTopUpContext(additionalPartners, partner.getId());
        String currency = CurrencyResolver.resolveSubscriptionCurrency(partner.getCountry());
        boolean isVn = "VND".equals(currency);
        long baseTotal = amountFor(currency, ctx.proratedVnd, ctx.proratedSgdCents);

        // Mã giảm giá cho top-up: planCode/period không liên quan (isTopup=true).
        DiscountOutcome discount = applyDiscountIfPresent(
                promoCode, baseTotal, isVn, null, null, true, partner.getId());
        long total = discount != null ? discount.finalAmount() : baseTotal;

        InvoiceSubscription invoice = buildTopUpInvoice(ctx, orderId, currency, total);
        stampDiscount(invoice, discount);

        String description = "MoovPark - " + additionalPartners + " Partner slot ("
                + ctx.daysRemaining + " days prorated)";

        Map<String, String> metadata = Map.of(
                "partnerId", partner.getId().toString(),
                "purchaseType", "TOP_UP",
                "additionalPartners", String.valueOf(additionalPartners),
                "orderId", orderId
        );

        return new CheckoutPreparation(invoice, total, currency, description, metadata);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutPreparation prepareAiAddonCheckout(Partner partner, String tierCode, String orderId) {
        if (partner.getParentId() != null || partner.getType() != PartnerType.CENTER) {
            throw new BusinessException("Only root Centers can buy the Moov AI add-on.");
        }
        if (Boolean.TRUE.equals(partner.getIsTrial())) {
            throw new BusinessException("Please upgrade to Professional before buying the Moov AI add-on.");
        }

        AiAddonTier tier = AiAddonTier.parse(tierCode);
        String currency = CurrencyResolver.resolveSubscriptionCurrency(partner.getCountry());
        boolean isVnd = "VND".equals(currency);
        long total = isVnd ? tier.priceVnd() : tier.priceUsdCents();

        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(partner.getId())
                .orderId(orderId)
                .email(partner.getUser() != null ? partner.getUser().getEmail() : "")
                .fullName(partner.getName())
                .totalAmount(BigDecimal.valueOf(total))
                .currency(currency)
                .planName(tier.name())
                .billingPeriod(BillingPeriod.MONTHLY)
                .purchaseType("AI_ADDON")
                .paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .unitPriceVnd(isVnd ? tier.priceVnd() : null)
                .unitPriceSgdCents(isVnd ? null : tier.priceUsdCents())
                .build();

        Map<String, String> metadata = Map.of(
                "partnerId", partner.getId().toString(),
                "purchaseType", "AI_ADDON",
                "tier", tier.name(),
                "credits", String.valueOf(tier.monthlyCredits()),
                "orderId", orderId);
        return new CheckoutPreparation(invoice, total, currency,
                "Moov AI " + tier.name().substring(3) + " - Monthly", metadata);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutPreparation prepareAiCreditCheckout(Partner partner, int credits, String orderId) {
        if (partner.getParentId() != null || partner.getType() != PartnerType.CENTER) {
            throw new BusinessException("Only root Centers can top up Moov AI credits.");
        }
        if (Boolean.TRUE.equals(partner.getIsTrial())) {
            throw new BusinessException("Please upgrade to Professional before topping up Moov AI credits.");
        }

        AiCreditPurchase.Quote quote = AiCreditPurchase.quote(credits);
        String currency = CurrencyResolver.resolveSubscriptionCurrency(partner.getCountry());
        boolean isVnd = "VND".equals(currency);
        long total = isVnd ? quote.priceVnd() : quote.priceUsdCents();
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(partner.getId()).orderId(orderId)
                .email(partner.getUser() != null ? partner.getUser().getEmail() : "")
                .fullName(partner.getName()).totalAmount(BigDecimal.valueOf(total))
                .currency(currency).planName(quote.purchaseCode()).billingPeriod(BillingPeriod.MONTHLY)
                .purchaseType("AI_CREDIT_PACK").paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .unitPriceVnd(isVnd ? quote.priceVnd() : null)
                .unitPriceSgdCents(isVnd ? null : quote.priceUsdCents()).build();
        Map<String, String> metadata = Map.of(
                "partnerId", partner.getId().toString(), "purchaseType", "AI_CREDIT_PACK",
                "purchaseCode", quote.purchaseCode(), "credits", String.valueOf(quote.credits()), "orderId", orderId);
        return new CheckoutPreparation(invoice, total, currency,
                "Moov AI " + quote.credits() + " credits", metadata);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutPreparation prepareTalentWalletCheckout(Partner partner, long amount, String orderId,
                                                           InvoiceInfo invoiceInfo) {
        // Cầu chì pháp lý trước mọi việc khác: chưa có ý kiến luật sư thì không nhận tiền nạp (xem TalentWalletPolicy).
        talentWalletPolicy.assertTopUpAllowed();
        // Ví thuộc trung tâm gốc (Partner.resolveTenantRootId: CENTER hoặc COMPLEX), Hire trừ phí đúng ví đó. Chặn COMPLEX ở đây
        // nghĩa là Complex không bao giờ nạp được mà Hire gia sư của Complex vẫn đòi số dư (TALENT_PLAN B5). Chi nhánh vẫn bị chặn:
        // chi nhánh không có ví riêng. Cùng quy tắc với mua add-on (FlexibleAddonServiceImpl.assertPaidCheckoutAllowed).
        if (partner.getParentId() != null
                || (partner.getType() != PartnerType.CENTER && partner.getType() != PartnerType.COMPLEX)) {
            throw new BusinessException("Only the root Center or Complex can top up the Center Credit Wallet.");
        }
        // Talent Lite không có add-on TALENT_NETWORK (không dùng MoovOS) nhưng vẫn nạp Credits để trả phí theo hành động.
        // Tổ chức đã nâng cấp lên MoovOS mà chưa có add-on cũng vậy (còn áp luật Lite), cho tới khi mua add-on.
        if (!talentPosterAccess.usesLiteRules(partner)) {
            flexibleAddonService.assertEntitled(partner.getId(), FlexibleAddonCode.TALENT_NETWORK);
        }

        // Loại tiền của ví chốt từ lúc tạo ví; đơn nạp luôn cùng loại để không phải quy đổi trong ví.
        String currency = talentWalletService.currencyOf(partner.getId());
        long min = talentWalletPolicy.minTopUp(currency);
        long max = talentWalletPolicy.maxTopUp(currency);
        if (amount < min || amount > max) {
            throw new BusinessException("TALENT_WALLET_AMOUNT_OUT_OF_RANGE",
                    "Top-up amount must be between " + min + " and " + max + " (" + currency + ").");
        }
        boolean isVnd = "VND".equals(currency);
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(partner.getId()).orderId(orderId)
                .email(partner.getUser() != null ? partner.getUser().getEmail() : "")
                .fullName(partner.getName()).totalAmount(BigDecimal.valueOf(amount))
                .currency(currency).planName("TALENT_WALLET_" + amount).billingPeriod(BillingPeriod.MONTHLY)
                .purchaseType("TALENT_WALLET").paymentStatus("PENDING")
                .createdAt(LocalDateTime.now())
                .unitPriceVnd(isVnd ? amount : null)
                .unitPriceSgdCents(isVnd ? null : amount)
                // Ảnh chụp điều khoản không hoàn tiền đã hiển thị lúc nạp (cột dùng chung với điều khoản Talent).
                .talentRenewalTermsAccepted(true)
                .talentTermsVersion(talentWalletPolicy.currentTermsVersion()).build();
        // Hoá đơn VAT xuất LÚC NHẬN TIỀN (quyết định kế toán): trung tâm cần hoá đơn thì khai thông tin ngay lúc nạp, đơn vào hàng
        // chờ xuất (einvoiceStatus = PENDING) ngay khi thanh toán xong, không phải quay lại yêu cầu sau.
        applyInvoiceInfo(invoice, invoiceInfo);
        Map<String, String> metadata = Map.of(
                "partnerId", partner.getId().toString(), "purchaseType", "TALENT_WALLET",
                "amount", String.valueOf(amount), "orderId", orderId);
        return new CheckoutPreparation(invoice, amount, currency, "MoovPark Center Credit Wallet top-up", metadata);
    }

    // ===================================================
    // PROMO CODE
    // ===================================================

    /**
     * Preview mức giảm của 1 mã cho đơn cụ thể — tính lại base total y hệt checkout
     * rồi áp promo. valid=false + message khi mã không hợp lệ (KHÔNG throw để FE
     * hiển thị lỗi inline thay vì toast 4xx).
     */
    @Override
    @Transactional(readOnly = true)
    public PromoValidation previewPromo(Integer partnerId, ValidatePromoRequest request) {
        Partner partner = findPartner(partnerId);
        String currency = CurrencyResolver.resolveSubscriptionCurrency(partner.getCountry());
        boolean isVn = "VND".equals(currency);
        boolean isTopup = "TOP_UP".equalsIgnoreCase(request.effectivePurchaseType());

        try {
            long baseAmount;
            String planCode = null;
            String period = null;

            if (isTopup) {
                int add = request.additionalPartners() != null ? request.additionalPartners() : 1;
                TopUpContext ctx = buildTopUpContext(add, partnerId);
                baseAmount = amountFor(currency, ctx.proratedVnd, ctx.proratedSgdCents);
            } else {
                PlanType targetType = validateUpgrade(partner, request.planName());
                ResolvedPlan resolved = resolveActivePlan(targetType);
                int effectivePartners = resolvePartnerQuota(resolved, request.centerCount());
                BillingPeriod bp = request.effectiveBillingPeriod();
                long unit = resolved.pricing().discountedBase(currency);
                long extra = resolved.pricing().discountedExtraPartner(currency);
                baseAmount = calculateTotal(unit, extra, effectivePartners,
                        resolved.plan().getMinPartners(), bp,
                        resolved.pricing().getYearlyDiscountPercent());
                planCode = targetType.name();
                period = bp.name();
            }

            // Thử affiliate TRƯỚC — 1 ô "mã giảm giá" duy nhất phục vụ cả 2 hệ thống
            // (xem applyDiscountIfPresent). FE không cần biết đây là mã nào.
            var affiliateDiscount = affiliateService.resolveCheckoutDiscount(request.code(), baseAmount, isVn);
            if (affiliateDiscount.isPresent()) {
                var d = affiliateDiscount.get();
                String message = d.discountAmount() > 0
                        ? "Referral code applied successfully"
                        : "Valid referral code (no discount included)";
                return new PromoValidation(true, d.affiliate().getCode(), "AFFILIATE",
                        d.discountAmount(), d.baseAmount(), d.finalAmount(), currency, message);
            }

            PromoService.PromoApplication app = promoService.validateForCheckout(
                    request.code(), baseAmount, isVn, planCode, period, isTopup, partnerId);
            return new PromoValidation(true, app.promo().getCode(),
                    app.promo().getDiscountType().name(), app.discountAmount(),
                    app.baseAmount(), app.finalAmount(), currency,
                    "Code applied successfully");
        } catch (BusinessException ex) {
            return PromoValidation.invalid(request.code(), ex.getMessage());
        }
    }

    /**
     * Kết quả áp mã giảm giá ở checkout — HOẶC affiliate discount HOẶC promo
     * code, KHÔNG BAO GIỜ cả 2 (1 ô nhập, thử affiliate trước — xem
     * applyDiscountIfPresent). finalAmount() cho caller 1 điểm đọc chung.
     */
    private record DiscountOutcome(
            AffiliateService.AffiliateCheckoutDiscount affiliateDiscount,
            PromoService.PromoApplication promoApplication) {
        long finalAmount() {
            return affiliateDiscount != null ? affiliateDiscount.finalAmount() : promoApplication.finalAmount();
        }
    }

    /**
     * Áp mã giảm giá nếu code có giá trị; null → bỏ qua (giá gốc). Thử làm mã
     * AFFILIATE trước — nếu code khớp 1 affiliate account đang ACTIVE, dùng
     * NGAY (kể cả discountAmount=0, vì mã vẫn cần snapshot để applyPaidInvoice
     * gắn referral — xem AffiliateService.resolveCheckoutDiscount). Chỉ khi
     * KHÔNG khớp affiliate nào mới thử như promo code thường (throw nếu invalid,
     * giữ nguyên hành vi cũ).
     *
     * <p>{@code partnerId} là khách đang mua — promo cần để áp trần lượt/khách
     * ({@code maxRedemptionsPerPartner}). Truyền thiếu = trần đó bị bỏ qua âm
     * thầm, nên MỌI call site phải đưa vào.</p>
     */
    private DiscountOutcome applyDiscountIfPresent(String code, long baseAmount,
            boolean isVnd, String planCode, String period, boolean isTopup, Integer partnerId) {
        if (code == null || code.isBlank()) return null;

        var affiliateDiscount = affiliateService.resolveCheckoutDiscount(code, baseAmount, isVnd);
        if (affiliateDiscount.isPresent()) {
            return new DiscountOutcome(affiliateDiscount.get(), null);
        }
        PromoService.PromoApplication promo =
                promoService.validateForCheckout(code, baseAmount, isVnd, planCode, period, isTopup, partnerId);
        return new DiscountOutcome(null, promo);
    }

    /**
     * Snapshot mã giảm giá vào invoice — đúng NHÁNH tương ứng (affiliate hoặc
     * promo), KHÔNG BAO GIỜ cả 2 cột cùng lúc. No-op nếu không có mã nào.
     */
    private void stampDiscount(InvoiceSubscription invoice, DiscountOutcome outcome) {
        if (outcome == null) return;
        if (outcome.affiliateDiscount() != null) {
            invoice.setAffiliateDiscountCode(outcome.affiliateDiscount().affiliate().getCode());
            invoice.setAffiliateDiscountAmount(outcome.affiliateDiscount().discountAmount());
            return;
        }
        PromoService.PromoApplication promo = outcome.promoApplication();
        invoice.setPromoCodeId(promo.promo().getId());
        invoice.setPromoCode(promo.promo().getCode());
        invoice.setPromoDiscountAmount(promo.discountAmount());
    }

    /**
     * Apply payment success: idempotent set PAID + execute business action.
     *
     * WHY chấp nhận case "invoice not found" trả INVALID thay vì throw?
     * -> Caller (PaymentService) đã verify signature ở gateway. Đến đây mà invoice
     *    null = orderId không phải subscription order (vd order hợp lệ nhưng của
     *    flow khác như registration). Trả INVALID nhẹ nhàng, controller sẽ log.
     */
    @Override
    @Transactional
    public CallbackResult applyPaidInvoice(String orderId, String transactionId) {
        InvoiceSubscription invoice = invoiceSubRepository.findByOrderId(orderId).orElse(null);
        if (invoice == null) {
            log.warn("applyPaidInvoice: invoice not found orderId={}", orderId);
            return CallbackResult.notFound(orderId);
        }

        // Idempotency check — webhook + return URL có thể fire cùng lúc
        String status = invoice.getPaymentStatus();
        if ("PAID".equalsIgnoreCase(status)) {
            return CallbackResult.alreadyProcessed(orderId, invoice.getPlanName());
        }
        if ("CANCELLED".equalsIgnoreCase(status) || "FAILED".equalsIgnoreCase(status)
                || "REFUNDED".equalsIgnoreCase(status)) {
            return CallbackResult.failed(orderId, "Invoice already in terminal state: " + status);
        }
        // EXPIRED (PayPalPendingExpiryJob) KHÔNG chặn: job chỉ đóng đơn khi cổng chưa thu
        // tiền, và PaymentServiceImpl không capture đơn EXPIRED nữa. Nếu tiền vẫn về (capture
        // đã chạy ngay trước lúc job đóng đơn) thì phải giao gói — tiền đã trừ của khách.
        if ("EXPIRED".equalsIgnoreCase(status)) {
            log.warn("applyPaidInvoice: payment arrived for EXPIRED invoice orderId={} — reviving", orderId);
        }

        invoice.setTransactionId(transactionId);
        upgradePartnerPlan(invoice); // mark PAID + upgrade/topup + cascade

        // Promo: chốt lượt dùng KHI đã PAID (atomic). Idempotency đảm bảo bởi check
        // PAID ở trên → mỗi đơn chỉ tăng counter đúng 1 lần.
        if (invoice.getPromoCodeId() != null) {
            promoService.confirmRedemption(invoice.getPromoCodeId());
        }

        // A1: khách CŨ (chưa từng gắn referral lúc đăng ký) gõ mã affiliate ở ô
        // "mã giảm giá" lúc checkout → gắn NGAY BÂY GIỜ, trước khi tính hoa hồng.
        // attribute() tự no-op nếu partner NÀY đã gắn từ trước (vd lúc đăng ký) —
        // hoa hồng khi đó VẪN VỀ affiliate gốc, mã ở đây chỉ còn tác dụng giảm giá
        // (đã áp rồi, ở bước checkout) — xem AffiliateService.resolveCheckoutDiscount.
        if (invoice.getAffiliateDiscountCode() != null) {
            affiliateService.attribute(AffiliateReferredType.PARTNER, invoice.getPartnerId(),
                    invoice.getAffiliateDiscountCode(), AffiliateAttributionSource.MANUAL,
                    invoice.getEmail(), invoice.getPhoneNumber(), null, null);
        }

        // Affiliate Luồng 1 (SaaS): ghi hoa hồng nếu partner này được referral +
        // đủ điều kiện (khách mới, plan Professional, rule hiệu lực). No-op an
        // toàn nếu không có referral — CÙNG transaction, không AFTER_COMMIT (khác
        // email: ghi thiếu 1 dòng tiền không tự sửa được).
        affiliateService.accrueSaas(invoice);

        // Publish event -> SubscriptionPaidEmailListener gui email xac nhan.
        // WHY publish o day (sau khi PAID xac dinh) thay vi trong upgradePartnerPlan?
        //   applyPaidInvoice la diem hoi tu DUY NHAT cua "PAID thanh cong" (ca callback
        //   lan reconcile deu vao day). Idempotency check o tren da chan PAID lap →
        //   event chi fire 1 lan/don. Listener AFTER_COMMIT nen chi gui khi tx commit that su.
        eventPublisher.publishEvent(new SubscriptionPaidEvent(orderId));
        return CallbackResult.upgraded(orderId, invoice.getPlanName());
    }

    @Override
    @Transactional
    public CallbackResult markInvoiceTerminal(String orderId, String terminalStatus,
                                               String transactionId, String reason) {
        InvoiceSubscription invoice = invoiceSubRepository.findByOrderId(orderId).orElse(null);
        if (invoice == null) {
            return CallbackResult.notFound(orderId);
        }
        if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            // WHY không cho mark CANCELLED 1 invoice đã PAID?
            // -> Race condition: webhook báo PAID xong, sau đó FE return URL báo
            //    CANCELLED do user reload. Tin source-of-truth là webhook → giữ PAID.
            return CallbackResult.alreadyProcessed(orderId, invoice.getPlanName());
        }
        invoice.setPaymentStatus(terminalStatus);
        invoice.setTransactionId(transactionId);
        invoice.setPaymentDate(LocalDateTime.now());
        invoiceSubRepository.save(invoice);

        if ("CANCELLED".equalsIgnoreCase(terminalStatus)) {
            return CallbackResult.cancelled(orderId);
        }
        return CallbackResult.failed(orderId, reason != null ? reason : "Payment failed");
    }

    /**
     * WHY KHÔNG tự hạ gói / trừ hạn?
     * -> upgradePartnerPlan đã ghi đè plan, hạn, slot, add-on — không snapshot trạng thái
     *    trước đó nên không đảo ngược chính xác được (vd khách gia hạn 2 lần, hoàn 1 lần;
     *    hay top-up slot đã cấp cho chi nhánh đang dùng). Đảo sai = cắt dịch vụ oan. Admin
     *    nhận mail cảnh báo (PaymentAdminAlertService.notifyRefund) và chỉnh tay.
     */
    @Override
    @Transactional
    public boolean applyRefund(String orderId, String reason) {
        InvoiceSubscription invoice = invoiceSubRepository.findByOrderId(orderId).orElse(null);
        if (invoice == null || !"PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            return false;
        }
        invoice.setPaymentStatus("REFUNDED");
        invoiceSubRepository.save(invoice);
        affiliateService.reverseSaas(invoice, reason);
        log.warn("Invoice refunded: orderId={} partnerId={} reason={}", orderId, invoice.getPartnerId(), reason);
        return true;
    }

    // ──────────────────── CENTER tự xem/quản lý hóa đơn subscription ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceRequestView> getMySubscriptionInvoices(Integer partnerId) {
        return invoiceSubRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId)
                .stream().map(this::toView).toList();
    }

    @Override
    @Transactional
    public InvoiceRequestView submitInvoiceRequestAsPartner(Integer partnerId, String orderId, InvoiceInfo info) {
        InvoiceSubscription invoice = invoiceSubRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + orderId));

        // Guard ownership: Center chỉ thao tác đơn của CHÍNH MÌNH. Thiếu check này thì
        // Center A đoán orderId của Center B là sửa được hóa đơn người khác (IDOR).
        if (invoice.getPartnerId() == null || !invoice.getPartnerId().equals(partnerId)) {
            throw new BusinessException("The order does not belong to your account.");
        }
        return doSubmitInvoiceRequest(invoice, info, "in-app partner=" + partnerId);
    }

    /**
     * Core logic ghi nhận yêu cầu xuất hóa đơn — DÙNG CHUNG cho cả 2 đường vào
     * (public token + in-app partner). Guard nghiệp vụ ở 1 chỗ duy nhất.
     *
     * WHY tách core? Nếu copy guard sang 2 method, sửa rule (vd cho phép sửa khi
     * FAILED) dễ quên 1 đường → lệch hành vi = lỗ hổng. Một nguồn sự thật.
     */
    private InvoiceRequestView doSubmitInvoiceRequest(InvoiceSubscription invoice, InvoiceInfo info, String source) {
        // Guard 1: chỉ đơn ĐÃ thanh toán mới xuất hóa đơn (tránh hóa đơn "khống").
        if (!"PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            throw new BusinessException(
                    "The order has not been paid, so an invoice cannot be requested.");
        }
        // Guard 2: đã ISSUED thì KHÓA — hóa đơn VAT là chứng từ pháp lý.
        if ("ISSUED".equalsIgnoreCase(invoice.getEinvoiceStatus())) {
            throw new BusinessException(
                    "The invoice for this order has already been issued; the details cannot be changed. "
                  + "Please contact MoovPark if an adjustment is needed.");
        }

        // Re-dùng applyInvoiceInfo: chung logic với lúc checkout.
        applyInvoiceInfo(invoice, info);
        invoiceSubRepository.save(invoice);

        log.info("Invoice request submitted ({}): orderId={}, taxCode={}",
                source, invoice.getOrderId(), info.taxCode());
        return toView(invoice);
    }

    /** Map entity → view DTO cho trang public. editable = PAID && chưa ISSUED. */
    private InvoiceRequestView toView(InvoiceSubscription inv) {
        boolean paid = "PAID".equalsIgnoreCase(inv.getPaymentStatus());
        boolean issued = "ISSUED".equalsIgnoreCase(inv.getEinvoiceStatus());
        return new InvoiceRequestView(
                inv.getOrderId(),
                inv.getPlanName(),
                inv.getPurchaseType(),
                inv.getBillingPeriod() != null ? inv.getBillingPeriod().name() : null,
                inv.getTotalAmount(),
                inv.getCurrency(),
                inv.getPaymentStatus(),
                toInstantUtc(inv.getPaymentDate()),
                Boolean.TRUE.equals(inv.getInvoiceRequested()),
                inv.getEinvoiceStatus(),
                paid && !issued,
                inv.getCompanyName(),
                inv.getTaxCode(),
                inv.getBillingAddress(),
                inv.getInvoiceEmail());
    }

    // ===================================================
    // PRIVATE HELPERS
    // ===================================================

    /**
     * WHY nhận Invoice thay vì orderId?
     * -> Caller (applyPaidInvoice) đã load invoice.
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

        // Top-up block HS: chỉ set extraStudentBlocks (absolute). Plan/expiry/quota giữ nguyên.
        if ("TOP_UP_STUDENT".equalsIgnoreCase(invoice.getPurchaseType())) {
            if (invoice.getStudentBlocks() != null) {
                partner.setExtraStudentBlocks(invoice.getStudentBlocks());
            }
            partnerRepository.save(partner);
            log.info("Student blocks topped up: partnerId={}, newBlocks={}, orderId={}",
                    partner.getId(), invoice.getStudentBlocks(), invoice.getOrderId());
            return;
        }

        if ("AI_ADDON".equalsIgnoreCase(invoice.getPurchaseType())) {
            AiAddonTier tier = AiAddonTier.parse(invoice.getPlanName());
            AiAddonSubscription addon = aiAddonSubscriptionRepository
                    .findByRootPartnerId(partner.getId())
                    .orElseGet(() -> AiAddonSubscription.builder().rootPartnerId(partner.getId()).build());
            addon.setSource(AiAddonSubscription.Source.ADDON_TIER);
            addon.setTier(tier.name());
            addon.setMonthlyCredits(tier.monthlyCredits());
            addon.setStatus(AiAddonSubscription.Status.ACTIVE);
            addon.setCurrentPeriodEnd(java.time.LocalDate.now().plusMonths(1));
            addon.setUpdatedAt(LocalDateTime.now());
            aiAddonSubscriptionRepository.save(addon);
            log.info("AI add-on activated: partnerId={}, tier={}, orderId={}",
                    partner.getId(), tier.name(), invoice.getOrderId());
            return;
        }

        if ("AI_CREDIT_PACK".equalsIgnoreCase(invoice.getPurchaseType())) {
            int purchasedCredits = AiCreditPurchase.creditsFromPurchaseCode(invoice.getPlanName());
            if (!aiCreditTopUpGrantRepository.existsByInvoiceId(invoice.getId())) {
                aiCreditTopUpGrantRepository.save(AiCreditTopUpGrant.builder()
                        .rootPartnerId(partner.getId()).invoiceId(invoice.getId())
                        .packCode(invoice.getPlanName()).grantedCredits(purchasedCredits)
                        .remainingCredits(purchasedCredits).expiresAt(LocalDateTime.now().plusMonths(12))
                        .build());
            }
            log.info("AI credits granted: partnerId={}, credits={}, orderId={}",
                    partner.getId(), purchasedCredits, invoice.getOrderId());
            return;
        }

        if ("TALENT_WALLET".equalsIgnoreCase(invoice.getPurchaseType())) {
            // Idempotent: đơn đã bị khoá hàng + bỏ qua nếu PAID, và sổ ví có UNIQUE theo invoice_id.
            talentWalletService.creditTopUp(invoice);
            return;
        }

        if ("FLEX_ADDON".equalsIgnoreCase(invoice.getPurchaseType())) {
            flexibleAddonService.fulfillPaidAddon(invoice);
            log.info("Flexible add-on activated: partnerId={}, addon={}, orderId={}",
                    partner.getId(), invoice.getAddonCode(), invoice.getOrderId());
            return;
        }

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
        invoiceSubRepository.closeOpenDunning(partner.getId(), LocalDateTime.now()); // TC-F-04: paying (again) ends dunning
        partner.setPlanName(invoice.getPlanName());
        partner.setScheduledPlanName(null); // a new purchase supersedes any scheduled downgrade
        partner.setIsTrial(false);
        // WHY: gỡ khoá read-only của Trial hết hạn (nếu có) — mua gói xong phải
        // ghi được ngay, không đợi vòng SubscriptionExpiryJob tiếp theo.
        partner.setTrialLocked(false);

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

        if (invoice.getAiAddonTier() != null && !invoice.getAiAddonTier().isBlank()) {
            AiAddonTier tier = AiAddonTier.parse(invoice.getAiAddonTier());
            AiAddonSubscription addon = aiAddonSubscriptionRepository
                    .findByRootPartnerId(partner.getId())
                    .orElseGet(() -> AiAddonSubscription.builder().rootPartnerId(partner.getId()).build());
            addon.setSource(AiAddonSubscription.Source.ADDON_TIER);
            addon.setTier(tier.name());
            addon.setMonthlyCredits(tier.monthlyCredits());
            addon.setStatus(AiAddonSubscription.Status.ACTIVE);
            addon.setCurrentPeriodEnd(java.time.LocalDate.now().plusMonths(period.getMonths()));
            addon.setUpdatedAt(LocalDateTime.now());
            aiAddonSubscriptionRepository.save(addon);
        }

        Set<FlexibleAddonCode> bundledFlexibleAddons = parseFlexibleAddonCodes(
                invoice.getFlexibleAddonCodes() == null
                        ? List.of()
                        : List.of(invoice.getFlexibleAddonCodes().split(",")));
        flexibleAddonService.fulfillBundledAddons(
                partner.getId(), bundledFlexibleAddons, period.getMonths(),
                Boolean.TRUE.equals(invoice.getTalentRenewalTermsAccepted()),
                invoice.getTalentTermsVersion());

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

    private Set<FlexibleAddonCode> parseFlexibleAddonCodes(List<String> rawCodes) {
        if (rawCodes == null || rawCodes.isEmpty()) return Set.of();
        if (rawCodes.size() > FlexibleAddonCode.values().length) {
            throw new BusinessException("Too many flexible add-ons selected.");
        }
        Set<FlexibleAddonCode> result = new LinkedHashSet<>();
        rawCodes.forEach(raw -> result.add(FlexibleAddonCode.parse(raw)));
        return result;
    }

    /**
     * WHY validate upgrade path?
     * -> Enforce 3 business rules:
     *    1. Chỉ CENTER mới được mua gói (hyper-licensing model)
     *    2. Sub-partner (có parentId) bị block hoàn toàn
     *    3. Không downgrade, không chọn gói hiện tại
     */
    @SuppressWarnings("deprecation")
    private PlanType validateUpgrade(Partner partner, String targetPlanName) {
        // Rule 1 & 2: Chỉ CENTER được mua; sub-partner kế thừa
        if (partner.getParentId() != null) {
            throw new BusinessException(
                    "Sub-partners cannot buy plans themselves. The plan is inherited from the parent Center. "
                    + "Please contact the Center admin to upgrade.");
        }
        if (partner.getType() != PartnerType.CENTER) {
            throw new BusinessException(
                    "Only Center accounts can buy plans. "
                    + "Please contact an admin to upgrade the account to Center.");
        }

        PlanType currentPlan = PlanType.fromDisplayName(partner.getPlanName());
        PlanType targetPlan = PlanType.fromDisplayName(targetPlanName);

        // WHY chặn ENTERPRISE + HYPER_LICENSING ở cả 2 đầu?
        // -> Currently ENTERPRISE/HYPER_LICENSING: tài khoản Complex, hợp đồng riêng.
        //    Target ENTERPRISE/HYPER_LICENSING: gói không bán public — tampering →
        //    fail fast tránh tạo invoice rác.
        if (currentPlan == PlanType.ENTERPRISE || currentPlan == PlanType.HYPER_LICENSE) {
            throw new BusinessException(
                    "Hyper Licensing accounts cannot upgrade via the subscription page. "
                    + "Please contact MoovPark to adjust the contract.");
        }
        if (targetPlan == PlanType.ENTERPRISE || targetPlan == PlanType.HYPER_LICENSE) {
            throw new BusinessException("The Hyper Licensing plan is not sold via the subscription page.");
        }
        if (targetPlan == PlanType.TRIAL) {
            throw new BusinessException("Khong the upgrade sang goi Trial.");
        }
        // TC-F-04: renewing the CURRENT plan is allowed once its paid period has ended (dunning grace window);
        // before that the plan is still running, so "buy the same plan again" stays rejected.
        boolean periodEnded = partner.getSubscriptionExpiry() != null
                && !partner.getSubscriptionExpiry().isAfter(LocalDateTime.now());
        boolean renewalOfExpiredPlan = targetPlan == currentPlan && periodEnded;
        // A scheduled downgrade is applied by paying the renewal of the LOWER plan once the paid period has ended; before that
        // the lower plan is still rejected here (use POST /api/subscription/downgrade to schedule it).
        boolean scheduledDowngradeRenewal = periodEnded && partner.getScheduledPlanName() != null
                && PlanChangePolicy.parseTargetPlan(partner.getScheduledPlanName()).filter(p -> p == targetPlan).isPresent();
        if (targetPlan.ordinal() <= currentPlan.ordinal() && !renewalOfExpiredPlan && !scheduledDowngradeRenewal) {
            throw new BusinessException("Khong the downgrade hoac chon goi hien tai (downgrade: POST /api/subscription/downgrade, hieu luc cuoi ky). Goi hien tai: " + currentPlan.getDisplayName());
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
            child.setTrialLocked(false);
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
                pricing.discountedStudentBlockVnd(),
                pricing.discountedStudentBlockSgdCents(),
                PlanPricing.STUDENTS_PER_BLOCK,
                plan.getMinPartners(),
                // WHY plan.getFeatures() thay vi hardcode?
                // -> Features moved sang DB (migration V20260525_02). Admin co the
                //    edit qua /admin/system/pricing. Defensive null check phong khi
                //    Hibernate ddl-auto chua add column o moi truong cu.
                plan.getFeatures() != null ? plan.getFeatures() : List.of(),
                plan.getFeaturesI18n() != null ? plan.getFeaturesI18n() : java.util.Map.of(),
                isCurrent,
                canUpgrade,
                pricing.getDiscountPercent()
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
        SubscriptionPlan plan = planRepository.findByCode(type.code())
                .orElseThrow(() -> new BusinessException(
                        "Plan does not exist in the catalog: " + type.code()));
        PlanPricing pricing = pricingRepository.findActiveByPlanId(plan.getId())
                .orElseThrow(() -> new BusinessException(
                        "No active pricing for plan " + plan.getDisplayName()
                        + ". Please contact an admin."));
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
        // DIAGNOSTIC: log đầu vào để soi case "partner_quota chỉ ra minPartners" trên prod.
        // 2 nhánh trả minPartners: (1) pricing extra=0 (gói không bán thêm center),
        // (2) requested=null (FE không gửi centerCount vì slider ẩn).
        if (pricing.getExtraPartnerPriceVnd() == 0 && pricing.getExtraPartnerPriceSgdCents() == 0) {
            log.warn("resolvePartnerQuota CLAMP→minPartners: plan={} requested={} nhưng pricing extra=0 "
                    + "(extraVnd={}, extraSgdCents={}, pricingId={}) → gói KHÔNG cấu hình bán thêm center. "
                    + "Set giá extra ở /admin/system/pricing để bật multi-center.",
                    plan.getCode(), requested, pricing.getExtraPartnerPriceVnd(),
                    pricing.getExtraPartnerPriceSgdCents(), pricing.getId());
            return plan.getMinPartners();
        }
        int effective = requested != null ? requested : plan.getMinPartners();
        if (effective < plan.getMinPartners()) {
            throw new BusinessException(
                    "The minimum number of Partners for plan " + plan.getDisplayName()
                    + " is " + plan.getMinPartners());
        }
        if (effective > MAX_PARTNERS) {
            throw new BusinessException(
                    "Plan " + plan.getDisplayName() + " allows at most " + MAX_PARTNERS + " centers.");
        }
        if (requested == null) {
            log.warn("resolvePartnerQuota: plan={} requested=null (FE không gửi centerCount) "
                    + "→ dùng minPartners={}.", plan.getCode(), plan.getMinPartners());
        } else {
            log.info("resolvePartnerQuota: plan={} requested={} → effectivePartners={}.",
                    plan.getCode(), requested, effective);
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
            Long unitVnd, Long extraVnd,
            Long unitSgdCents, Long extraSgdCents) {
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
     * Stamp thong tin "yeu cau xuat hoa don cong ty" vao invoice.
     *
     * WHY chay sau buildInvoiceSnapshot (mutation thay vi truyen vao builder)?
     *   Invoice info nullable, chi co o flow UPGRADE qua FE. Mutation rieng giu
     *   buildInvoiceSnapshot pure (chi snapshot gia tien). Khi nao tich hop API
     *   HDDT → tu day publish event "InvoiceRequestedEvent" → @TransactionalEventListener
     *   xu ly bat dong bo, KHONG dung block payment flow.
     *
     * WHY set einvoiceStatus = PENDING ngay khi UPGRADE chua PAID?
     *   Workflow: user yeu cau xuat HDDT → BE chot la "se xuat". Khi callback
     *   PAID → trigger admin notification. Neu de NONE → callback phai sua status,
     *   them 1 noi side-effect → de bug. PENDING ngay tu dau = single source of
     *   truth ve "user yeu cau".
     */
    private void applyInvoiceInfo(InvoiceSubscription invoice, InvoiceInfo info) {
        if (info == null) return;
        invoice.setInvoiceRequested(true);
        invoice.setCompanyName(info.companyName());
        invoice.setTaxCode(info.taxCode());
        invoice.setInvoiceEmail(info.email());
        // Tan dung billingAddress co san — UI nhan address cua cong ty,
        // dung tat luon cho hoa don VAT.
        if (info.address() != null && !info.address().isBlank()) {
            invoice.setBillingAddress(info.address());
        }
        invoice.setEinvoiceStatus("PENDING");
    }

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

    /** Server chạy UTC → LocalDateTime không có tz info được interpret là UTC. */
    private static Instant toInstantUtc(LocalDateTime ldt) {
        return ldt != null ? ldt.toInstant(ZoneOffset.UTC) : null;
    }

}
