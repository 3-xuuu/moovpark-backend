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
    // PROFESSIONAL_PLUS deactivated — merged vào PROFESSIONAL (migration V20260620_01).
    // Giữ trong enum để: (1) fromDisplayName() backward compat với invoice cũ,
    // (2) PlanType.valueOf() không throw trên DB legacy data. Ordinal không thay đổi.
    PROFESSIONAL_PLUS("Professional Plus", 4_250_000, 16_900, 1_250_000, 5_000, 2),
    // WHY ENTERPRISE giữ lại (deprecated)?
    // -> Một số partners cũ có planName="Enterprise" trước migration V20260620_01.
    //    fromDisplayName("Enterprise") cần map về đây thay vì fallback TRIAL.
    //    Không bao giờ xuất hiện trong plan catalog nữa (DB code đã đổi sang HYPER_LICENSING).
    /** @deprecated Renamed to HYPER_LICENSING via migration V20260620_01. */
    @Deprecated
    ENTERPRISE("Enterprise", 0, 0, 0, 0, 1),
    // WHY HYPER_LICENSING không bán qua subscription?
    // -> Dành cho COMPLEX (hyper-licensing). Không thanh toán qua VNPay/Stripe,
    //    không có expiry, full access. Cấp tự động khi register type=COMPLEX.
    //    Price = 0 — validateUpgrade() chặn mọi attempt upgrade từ/đến plan này.
    HYPER_LICENSE("Hyper License", 0, 0, 0, 0, 1);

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

    /**
     * Ma gói trong DB (subscription_plans.code) — KHONG phai lúc nào cũng bằng
     * {@link #name()}.
     *
     * WHY method rieng thay vi dung name() nhu truoc?
     * -> Migration V20260620_01 doi ENTERPRISE thanh code 'HYPER_LICENSING' trong DB,
     *    nhung hang enum o day van la HYPER_LICENSE. Moi cho goi
     *    findByPlanCode(plan.name()) cho tenant Hyper deu tra ve "HYPER_LICENSE",
     *    khong khop row 'HYPER_LICENSING' -> KHONG tim thay plan_limits.
     *
     *    Loi nay bi CHE KHUAT tu truoc den nay: PlanQuotaValidator co chu truong
     *    FAIL-OPEN khi thieu row (cho phep + log warn), ma plan_limits cua Hyper lai
     *    toan -1/true (unlimited) — fail-open va row that tinh co trung ket qua, nen
     *    khong ai thay gi bat thuong.
     *
     *    No ngung vo hai ngay khi plan_limits co mot cot HUU HAN cho Hyper
     *    (ai_monthly_credits = 20000): tra null -> fail-open -> Hyper duoc credit
     *    VO HAN mot cach im lang. Do la lo hong doanh thu, nen phai sua truoc khi
     *    them cot do.
     *
     * Dung method nay o MOI cho tra cuu theo code DB. {@link #name()} chi con dung
     * cho semantic check trong Java (ordinal, so sanh enum).
     */
    public String code() {
        return this == HYPER_LICENSE ? "HYPER_LICENSING" : name();
    }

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

    /**
     * Resolve PlanType tu string — chap nhan CA enum name LAN displayName.
     *
     * WHY chap nhan ca 2?
     *   - FE gui enum name canonical: "PROFESSIONAL_PLUS" (contract clean).
     *   - Legacy code + Partner.planName trong DB luu displayName: "Professional Plus".
     *   - Migration giua 2 format khong the lam mot lan → support ca 2 cho an toan.
     *
     * Order:
     *   1. Match enum name (PlanType.valueOf): "PROFESSIONAL_PLUS" → PROFESSIONAL_PLUS
     *   2. Match displayName equalsIgnoreCase: "Professional Plus" → PROFESSIONAL_PLUS
     *   3. Fallback TRIAL — KHONG throw vi validateUpgrade() se throw message
     *      doc hieu hon ("Khong the upgrade sang goi Trial") cho user.
     *
     * BUG history:
     *   Truoc khi fix nay, "PROFESSIONAL_PLUS" rot xuong fallback TRIAL vi:
     *     - "PROFESSIONAL_PLUS" ≢ "Professional Plus" (underscore vs space)
     *     - "PROFESSIONAL"      ≡ "Professional" (case-insensitive) → ACCIDENT MATCH
     *   FE doi gui .name → Plus fail 400, Pro work do trung hop. Fix bang cach
     *   thu valueOf() truoc.
     */
    public static PlanType fromDisplayName(String name) {
        if (name == null || name.isBlank()) return TRIAL;
        String trimmed = name.trim();
        // 1. Thu match enum name truoc (canonical, case-sensitive theo Java spec)
        try {
            return PlanType.valueOf(trimmed.toUpperCase());
        } catch (IllegalArgumentException ignored) {
            // Fall through to displayName matching
        }
        // 2. Match displayName (backward compat voi Partner.planName trong DB)
        for (PlanType p : values()) {
            if (p.displayName.equalsIgnoreCase(trimmed)) return p;
        }
        // 2b. Legacy alias: displayName cu "Hyper Licensing" (truoc khi doi sang "Hyper License").
        //     Invoice/partner.plan_name cu co the con luu chuoi nay → van resolve dung.
        if ("HYPER_LICENSING".equalsIgnoreCase(trimmed)
                || "Hyper License".equalsIgnoreCase(trimmed)
                || "Hyper Licensing".equalsIgnoreCase(trimmed)) return HYPER_LICENSE;
        return TRIAL;
    }

    /** Plan không bán qua subscription page. */
    @SuppressWarnings("deprecation")
    public boolean isPurchasable() {
        return this != ENTERPRISE && this != HYPER_LICENSE;
    }
}
