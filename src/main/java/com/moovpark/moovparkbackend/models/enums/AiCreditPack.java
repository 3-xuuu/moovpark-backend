package com.moovpark.moovparkbackend.models.enums;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

/** Server-owned catalog for one-off Moov AI credit packs. */
public enum AiCreditPack {
    AI_PACK_1K(1_000, 390_000, 1_500),
    AI_PACK_5K(5_000, 1_690_000, 6_500),
    AI_PACK_20K(20_000, 5_590_000, 22_000),
    AI_PACK_50K(50_000, 12_490_000, 49_000);

    private final int credits;
    private final long priceVnd;
    private final long priceUsdCents;

    AiCreditPack(int credits, long priceVnd, long priceUsdCents) {
        this.credits = credits;
        this.priceVnd = priceVnd;
        this.priceUsdCents = priceUsdCents;
    }

    public int credits() { return credits; }
    public long priceVnd() { return priceVnd; }
    public long priceUsdCents() { return priceUsdCents; }

    public static AiCreditPack parse(String value) {
        if (value != null) {
            for (AiCreditPack pack : values()) {
                if (pack.name().equalsIgnoreCase(value.trim())) return pack;
            }
        }
        throw new BusinessException("Gói nạp Moov AI không hợp lệ.");
    }
}
