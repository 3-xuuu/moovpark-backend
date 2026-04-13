package com.moovpark.moovparkbackend.models.enums;

/**
 * PlanType — Các gói dịch vụ MoovPark.
 *
 * WHY dùng enum thay vì String tự do?
 * -> Trước đây planName là String bất kỳ (tồn tại từ legacy .NET).
 *    Giờ chuẩn hóa thành enum để: validate chặt hơn, mapping pricing an toàn,
 *    và tránh lỗi typo ("Profesional" vs "Professional").
 *    Vẫn lưu DB dạng String (backward compatible).
 */
public enum PlanType {

    TRIAL("Trial", 0, 0),
    PROFESSIONAL("Professional", 500_000, 1999),         // 500K VND / $19.99
    PROFESSIONAL_PLUS("Professional Plus", 1_000_000, 3999), // 1M VND / $39.99
    ENTERPRISE("Enterprise", 2_500_000, 9999);            // 2.5M VND / $99.99

    private final String displayName;
    private final long priceVnd;       // Đơn vị: VND (không chia 100)
    private final long priceUsdCents;  // Đơn vị: USD cents (Stripe dùng cents)

    PlanType(String displayName, long priceVnd, long priceUsdCents) {
        this.displayName = displayName;
        this.priceVnd = priceVnd;
        this.priceUsdCents = priceUsdCents;
    }

    public String getDisplayName() { return displayName; }
    public long getPriceVnd() { return priceVnd; }
    public long getPriceUsdCents() { return priceUsdCents; }

    /**
     * WHY parse từ String?
     * -> Partner.planName lưu dạng String trong DB ("Professional Plus").
     *    Cần map ngược về enum để so sánh, validate upgrade path.
     */
    public static PlanType fromDisplayName(String name) {
        if (name == null || name.isBlank()) return TRIAL;
        for (PlanType p : values()) {
            if (p.displayName.equalsIgnoreCase(name.trim())) return p;
        }
        return TRIAL;
    }
}
