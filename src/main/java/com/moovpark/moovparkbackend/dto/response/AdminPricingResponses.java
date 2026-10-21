package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class AdminPricingResponses {

    /**
     * Plan summary cho admin list view — gồm metadata + active pricing snapshot.
     *
     * WHY embed activePricing thay vì gọi API riêng?
     * -> Admin list page hiện 4-5 plans + giá hiện tại 1 màn hình. N+1 fetch
     *    sẽ cần N round-trips. Embed inline → 1 query tổng.
     */
    public record PlanWithPricing(
            Integer id,
            String code,
            String displayName,
            Integer minPartners,
            Boolean isPurchasable,
            Boolean isActive,
            Integer sortOrder,
            /** Bullet point features hien thi tren pricing card — admin editable. */
            List<String> features,
            Map<String, List<String>> featuresI18n,
            // null nếu plan chưa từng có pricing row hoặc tất cả đã expired
            PricingDetail activePricing
    ) {}

    /**
     * Pricing row chi tiết — dùng cả ở list (activePricing) lẫn history view.
     */
    public record PricingDetail(
            Integer id,
            Integer planId,
            long basePriceVnd,
            long basePriceSgdCents,
            long extraPartnerPriceVnd,
            long extraPartnerPriceSgdCents,
            long studentBlockPriceVnd,
            long studentBlockPriceSgdCents,
            BigDecimal discountPercent,
            BigDecimal yearlyDiscountPercent,
            // Giá năm LIST explicit (trước promo). null = suy theo yearlyDiscountPercent.
            Long yearlyPriceVnd,
            Long yearlyPriceSgdCents,
            // Snapshot sau discount để admin verify "giá khách thấy bao nhiêu"
            long discountedBaseVnd,
            long discountedBaseSgdCents,
            // Yearly totals đã apply cả promo + yearly structural discount
            long discountedYearlyVnd,
            long discountedYearlySgdCents,
            LocalDateTime validFrom,
            LocalDateTime validTo,
            String note,
            Integer createdByUserId,
            LocalDateTime createdAt,
            // true nếu now nằm trong [validFrom, validTo)
            boolean isActive
    ) {}
}
