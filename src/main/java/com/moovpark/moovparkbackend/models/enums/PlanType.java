package com.moovpark.moovparkbackend.models.enums;

public enum PlanType {

    TRIAL("Trial", 0, 0),
    PROFESSIONAL("Professional", 500_000, 2499),           // 500K VND / S$24.99
    PROFESSIONAL_PLUS("Professional Plus", 1_000_000, 4999), // 1M VND / S$49.99
    ENTERPRISE("Enterprise", 2_500_000, 12999);             // 2.5M VND / S$129.99

    private final String displayName;
    private final long priceVnd;       // Đơn vị: VND (không chia 100)
    private final long priceSgdCents;  // Đơn vị: SGD cents (Stripe dùng cents)

    PlanType(String displayName, long priceVnd, long priceSgdCents) {
        this.displayName = displayName;
        this.priceVnd = priceVnd;
        this.priceSgdCents = priceSgdCents;
    }

    public String getDisplayName() { return displayName; }
    public long getPriceVnd() { return priceVnd; }
    public long getPriceSgdCents() { return priceSgdCents; }

    public static PlanType fromDisplayName(String name) {
        if (name == null || name.isBlank()) return TRIAL;
        for (PlanType p : values()) {
            if (p.displayName.equalsIgnoreCase(name.trim())) return p;
        }
        return TRIAL;
    }
}
