package com.moovpark.moovparkbackend.models.enums;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

/** Legacy fixed-pack catalog kept only to fulfill invoices created before quantity pricing. */
public enum AiCreditPack {
    AI_PACK_1K(1_000),
    AI_PACK_5K(5_000),
    AI_PACK_20K(20_000),
    AI_PACK_50K(50_000);

    private final int credits;

    AiCreditPack(int credits) {
        this.credits = credits;
    }

    public int credits() { return credits; }

    public static AiCreditPack parse(String value) {
        if (value != null) {
            for (AiCreditPack pack : values()) {
                if (pack.name().equalsIgnoreCase(value.trim())) return pack;
            }
        }
        throw new BusinessException("Gói nạp Moov AI không hợp lệ.");
    }
}
