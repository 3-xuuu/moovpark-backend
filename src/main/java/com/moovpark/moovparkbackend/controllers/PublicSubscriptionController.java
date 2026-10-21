package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.PlanPricing;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import com.moovpark.moovparkbackend.repositories.PlanPricingRepository;
import com.moovpark.moovparkbackend.repositories.SubscriptionPlanRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.dto.response.FlexibleAddonResponses.CatalogItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Public pricing endpoint — phục vụ landing page (/try-platform).
 *
 * WHY tách khỏi SubscriptionController?
 * -> SubscriptionController yêu cầu JWT (lấy partner từ User authenticated).
 *    Landing page là PUBLIC — visitor chưa login. Tách controller riêng để:
 *    1. Whitelist gọn (1 path prefix /api/public/subscription/**)
 *    2. Tránh accidentally leak admin-only field nếu admin endpoint thêm field mới
 *    3. Read-only, cache-friendly (có thể CDN cache layer sau này)
 *
 * WHY return 3 currency thay vì để FE convert?
 * -> Currency được lưu trữ trong DB (basePriceVnd/SgdCents). Convert
 *    runtime cần exchange rate API → biến động, không deterministic. FE đơn
 *    giản pick currency theo COUNTRY (không phải locale ngôn ngữ) qua
 *    resolveSubscriptionCurrency: VN → VND, mọi quốc gia còn lại → USD.
 */
@RestController
@RequestMapping("/api/public/subscription")
@RequiredArgsConstructor
@Tag(name = "Public · Subscription Pricing", description = "Public pricing for landing pages")
public class PublicSubscriptionController {

    private final SubscriptionPlanRepository planRepository;
    private final PlanPricingRepository pricingRepository;
    private final FlexibleAddonService flexibleAddonService;

    @Operation(summary = "List Professional flexible add-ons and their public prices")
    @GetMapping("/addons")
    public ResponseEntity<List<CatalogItem>> getPublicAddons() {
        return ResponseEntity.ok(flexibleAddonService.getCatalog());
    }

    /**
     * Pricing public — chỉ trả về plans active + purchasable (ẩn Enterprise & inactive).
     *
     * WHY filter isPurchasable thay vì để FE filter?
     * -> Defense in depth: ENTERPRISE không bán public, không nên leak ra response
     *    (dù FE filter, vẫn hiển thị nếu dev quên check). Filter ở BE = single source.
     */
    @Operation(summary = "List purchasable plans with active pricing (no auth)")
    @GetMapping("/pricing")
    @Transactional(readOnly = true)
    public ResponseEntity<List<PublicPlanInfo>> getPublicPricing() {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionPlan> plans = planRepository.findAllActiveOrdered().stream()
                // TRIAL + HYPER_LICENSING không purchasable nhưng vẫn show (so sánh / liên hệ).
                .filter(plan -> plan.getIsPurchasable()
                        || "TRIAL".equals(plan.getCode())
                        || "HYPER_LICENSING".equals(plan.getCode()))
                .toList();
        // Giá active của mọi gói: 1 câu (trước: 1 câu mỗi gói).
        Map<Integer, PlanPricing> pricingByPlan = pricingRepository.findActiveByPlanIds(
                plans.stream().map(SubscriptionPlan::getId).toList(), now);
        List<PublicPlanInfo> result = plans.stream()
                .map(plan -> {
                    PlanPricing pricing = pricingByPlan.get(plan.getId());
                    // Gói BÁN (isPurchasable) BẮT BUỘC có pricing active — thiếu giá = không
                    // bán được → ẩn. TRIAL (miễn phí) + HYPER_LICENSING (liên hệ) hiển thị
                    // KHÔNG cần pricing row: FE chỉ đọc features/displayName, không show giá.
                    if (pricing == null && plan.getIsPurchasable()) return null;
                    return toPublic(plan, pricing);
                })
                .filter(java.util.Objects::nonNull)
                .toList();
        return ResponseEntity.ok(result);
    }

    private PublicPlanInfo toPublic(SubscriptionPlan plan, PlanPricing pricing) {
        List<String> features = plan.getFeatures() != null ? plan.getFeatures() : List.of();
        Map<String, List<String>> featuresI18n =
                plan.getFeaturesI18n() != null ? plan.getFeaturesI18n() : Map.of();

        // TRIAL / HYPER_LICENSING không có pricing row → trả giá 0 (FE không show giá,
        // chỉ dùng features + displayName). Gói bán luôn có pricing (đã guard ở caller).
        if (pricing == null) {
            return new PublicPlanInfo(
                    plan.getCode(), plan.getDisplayName(), plan.getMinPartners(),
                    // monthly vnd/usd, yearly vnd/usd, yearlySavings%, extra vnd/usd, block vnd/usd
                    0L, 0L, 0L, 0L, 0, 0L, 0L, 0L, 0L,
                    PlanPricing.STUDENTS_PER_BLOCK, BigDecimal.ZERO,
                    features, featuresI18n
            );
        }

        return new PublicPlanInfo(
                plan.getCode(),
                plan.getDisplayName(),
                plan.getMinPartners(),
                pricing.discountedBaseVnd(),
                pricing.discountedBaseSgdCents(),
                pricing.discountedYearlyVnd(),
                pricing.discountedYearlySgdCents(),
                pricing.totalYearlySavingsPercent(),
                pricing.discountedExtraPartnerVnd(),
                pricing.discountedExtraPartnerSgdCents(),
                pricing.discountedStudentBlockVnd(),
                pricing.discountedStudentBlockSgdCents(),
                PlanPricing.STUDENTS_PER_BLOCK,
                pricing.getDiscountPercent(),
                features,
                featuresI18n
        );
    }

    /**
     * Public DTO — flatten + áp discount sẵn, FE chỉ display.
     *
     * WHY KHÔNG include validFrom/validTo/createdBy?
     * -> Public visitor không cần biết pricing internal lifecycle. Giảm response
     *    size + bớt info leak. Admin-only DTO (PricingDetail) khác hẳn.
     */
    public record PublicPlanInfo(
            String code,              // "TRIAL" | "PROFESSIONAL" | "PROFESSIONAL_PLUS"
            String displayName,
            int minPartners,
            long monthlyPriceVnd,     // Đã áp promo discount
            long monthlyPriceSgdCents,
            long yearlyPriceVnd,      // Đã áp cả promo + yearly structural discount
            long yearlyPriceSgdCents,
            int yearlySavingsPercent,
            long extraPartnerPriceVnd,
            long extraPartnerPriceSgdCents,
            /** Giá 1 block học viên (đã áp promo). 0 = gói không bán block HS. */
            long studentBlockPriceVnd,
            long studentBlockPriceSgdCents,
            /** Số HS mỗi block + mỗi partner gồm sẵn (=500). */
            int studentsPerBlock,
            BigDecimal promoDiscountPercent,
            java.util.List<String> features,
            java.util.Map<String, java.util.List<String>> featuresI18n
    ) {}
}
