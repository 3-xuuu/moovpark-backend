package com.moovpark.moovparkbackend.models.enums;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

/** Server-owned linear pricing for one-off Moov AI credits. */
public final class AiCreditPurchase {
    public static final int CREDIT_STEP = 1_000;
    public static final int MIN_CREDITS = CREDIT_STEP;
    public static final int MAX_CREDITS = 100_000;
    public static final long PRICE_PER_STEP_VND = 375_000L;
    public static final long PRICE_PER_STEP_USD_CENTS = 1_500L;
    private static final String CODE_PREFIX = "AI_CREDITS_";

    private AiCreditPurchase() {}

    public static Quote quote(int credits) {
        validateCredits(credits);
        long units = credits / CREDIT_STEP;
        return new Quote(
                credits,
                Math.multiplyExact(units, PRICE_PER_STEP_VND),
                Math.multiplyExact(units, PRICE_PER_STEP_USD_CENTS),
                CODE_PREFIX + credits);
    }

    /** Resolve both new quantity-based invoices and legacy fixed-pack invoices. */
    public static int creditsFromPurchaseCode(String code) {
        if (code != null && code.startsWith(CODE_PREFIX)) {
            try {
                int credits = Integer.parseInt(code.substring(CODE_PREFIX.length()));
                validateCredits(credits);
                return credits;
            } catch (NumberFormatException ex) {
                throw new BusinessException("Invalid Moov AI credit amount.");
            }
        }
        return AiCreditPack.parse(code).credits();
    }

    private static void validateCredits(int credits) {
        if (credits < MIN_CREDITS || credits > MAX_CREDITS || credits % CREDIT_STEP != 0) {
            throw new BusinessException(
                    "Moov AI credits must be between 1,000 and 100,000 and a multiple of 1,000.");
        }
    }

    public record Quote(int credits, long priceVnd, long priceUsdCents, String purchaseCode) {}
}
