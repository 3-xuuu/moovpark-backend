package com.moovpark.moovparkbackend.models.enums;

/**
 * Các gói dịch vụ MoovPark + pricing.
 *
 * WHY có extraCenterPrice và minCenters?
 * -> PROFESSIONAL_PLUS hỗ trợ multi-center: base price tính cho minCenters (2),
 *    mỗi trung tâm tăng thêm cộng extraCenterPrice. PROFESSIONAL/TRIAL chỉ 1 center,
 *    extraCenterPrice = 0 (slider không hiển thị ở FE).
 */
public enum PlanType {

    TRIAL("Trial", 0, 0, 0, 0, 1),
    PROFESSIONAL("Professional", 3_000_000, 11_900, 0, 0, 1),
    PROFESSIONAL_PLUS("Professional Plus", 4_250_000, 16_900, 1_250_000, 5_000, 2),
    // WHY ENTERPRISE tách riêng, không bán qua subscription?
    // -> Dành cho COMPLEX (hyper-licensing). Không thanh toán qua VNPay/Stripe,
    //    không có expiry, full access. Cấp tự động khi register type=COMPLEX.
    //    Price = 0 vì không bao giờ được dùng để tính checkout — validateUpgrade()
    //    sẽ chặn mọi attempt upgrade từ/đến ENTERPRISE.
    ENTERPRISE("Enterprise", 0, 0, 0, 0, 1);

    private final String displayName;
    private final long priceVnd;             // Monthly VND
    private final long priceSgdCents;        // Monthly SGD cents
    private final long extraCenterPriceVnd;       // Phí cộng thêm/trung tâm vượt minCenters
    private final long extraCenterPriceSgdCents;
    private final int minCenters;            // Số trung tâm tối thiểu (đã bao gồm trong base price)

    PlanType(String displayName, long priceVnd, long priceSgdCents,
             long extraCenterPriceVnd, long extraCenterPriceSgdCents, int minCenters) {
        this.displayName = displayName;
        this.priceVnd = priceVnd;
        this.priceSgdCents = priceSgdCents;
        this.extraCenterPriceVnd = extraCenterPriceVnd;
        this.extraCenterPriceSgdCents = extraCenterPriceSgdCents;
        this.minCenters = minCenters;
    }

    public String getDisplayName() { return displayName; }

    // ────────────────────────────────────────────────────────────────────
    // Pricing getters — DEPRECATED, dùng plan_pricing table thay thế.
    //
    // WHY giữ lại enum constants nhưng deprecate getters?
    // -> PlanType vẫn dùng cho semantic check (ordinal cho upgrade path,
    //    isPurchasable, displayName, code). Pricing đã move sang DB
    //    (subscription_plans + plan_pricing) từ migration V20260519_01.
    //    Constants priceVnd/... giữ làm fallback nếu DB seed fail —
    //    nhưng KHÔNG bao giờ đọc qua getter trong production code.
    // ────────────────────────────────────────────────────────────────────
    /** @deprecated Use {@code PlanPricingRepository.findActiveByPlanId()} instead. */
    @Deprecated public long getPriceVnd() { return priceVnd; }
    /** @deprecated Use {@code PlanPricingRepository.findActiveByPlanId()} instead. */
    @Deprecated public long getPriceSgdCents() { return priceSgdCents; }
    /** @deprecated Use {@code PlanPricingRepository.findActiveByPlanId()} instead. */
    @Deprecated public long getExtraCenterPriceVnd() { return extraCenterPriceVnd; }
    /** @deprecated Use {@code PlanPricingRepository.findActiveByPlanId()} instead. */
    @Deprecated public long getExtraCenterPriceSgdCents() { return extraCenterPriceSgdCents; }
    /** @deprecated Use {@code SubscriptionPlan.getMinPartners()} instead. */
    @Deprecated public int getMinCenters() { return minCenters; }

    public static PlanType fromDisplayName(String name) {
        if (name == null || name.isBlank()) return TRIAL;
        for (PlanType p : values()) {
            if (p.displayName.equalsIgnoreCase(name.trim())) return p;
        }
        return TRIAL;
    }

    /** Plan không bán qua subscription page (currently: ENTERPRISE). */
    public boolean isPurchasable() {
        return this != ENTERPRISE;
    }
}
