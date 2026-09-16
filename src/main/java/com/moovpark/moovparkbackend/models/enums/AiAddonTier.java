package com.moovpark.moovparkbackend.models.enums;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

/** Giá và hạn mức do server sở hữu; client chỉ gửi mã tier. */
public enum AiAddonTier {
    AI_STARTER(1_500, 490_000L, 1_900L),
    AI_GROWTH(5_000, 1_290_000L, 4_900L),
    AI_SCALE(20_000, 3_990_000L, 15_900L);

    private final int monthlyCredits;
    private final long priceVnd;
    private final long priceUsdCents;

    AiAddonTier(int monthlyCredits, long priceVnd, long priceUsdCents) {
        this.monthlyCredits = monthlyCredits;
        this.priceVnd = priceVnd;
        this.priceUsdCents = priceUsdCents;
    }

    public int monthlyCredits() { return monthlyCredits; }
    public long priceVnd() { return priceVnd; }
    public long priceUsdCents() { return priceUsdCents; }

    public static AiAddonTier parse(String value) {
        if (value != null) {
            for (AiAddonTier tier : values()) {
                if (tier.name().equalsIgnoreCase(value.trim())) return tier;
            }
        }
        throw new BusinessException("Gói Moov AI không hợp lệ.");
    }
}
