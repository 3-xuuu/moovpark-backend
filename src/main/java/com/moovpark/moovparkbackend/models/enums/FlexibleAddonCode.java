package com.moovpark.moovparkbackend.models.enums;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

/**
 * Add-ons that can be attached to a Professional subscription without changing
 * the tenant's core plan.
 */
public enum FlexibleAddonCode {
    WEBSITE_CUSTOM_DOMAIN(
            "Website + Custom Domain", 700_000L, 2_900L,
            1_400_000L, 5_800L, 50, 0),
    TALENT_NETWORK(
            "MoovPark Talent", 700_000L, 2_900L,
            1_400_000L, 5_800L, 50, 12);

    private final String displayName;
    private final long monthlyPriceVnd;
    private final long monthlyPriceUsdCents;
    private final long listPriceVnd;
    private final long listPriceUsdCents;
    private final int discountPercent;
    private final int trialMonths;

    FlexibleAddonCode(String displayName,
                      long monthlyPriceVnd,
                      long monthlyPriceUsdCents,
                      long listPriceVnd,
                      long listPriceUsdCents,
                      int discountPercent,
                      int trialMonths) {
        this.displayName = displayName;
        this.monthlyPriceVnd = monthlyPriceVnd;
        this.monthlyPriceUsdCents = monthlyPriceUsdCents;
        this.listPriceVnd = listPriceVnd;
        this.listPriceUsdCents = listPriceUsdCents;
        this.discountPercent = discountPercent;
        this.trialMonths = trialMonths;
    }

    public String displayName() { return displayName; }
    public long monthlyPriceVnd() { return monthlyPriceVnd; }
    public long monthlyPriceUsdCents() { return monthlyPriceUsdCents; }
    public long listPriceVnd() { return listPriceVnd; }
    public long listPriceUsdCents() { return listPriceUsdCents; }
    public int discountPercent() { return discountPercent; }
    public int trialMonths() { return trialMonths; }

    public static FlexibleAddonCode parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("Addon code is required.");
        }
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Unsupported addon: " + raw);
        }
    }
}
