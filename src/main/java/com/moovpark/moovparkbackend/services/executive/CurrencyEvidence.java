package com.moovpark.moovparkbackend.services.executive;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

import java.util.List;

/** One currency-evidence rule for every executive metric (P3-9). */
public final class CurrencyEvidence {
    private CurrencyEvidence() {}

    /**
     * TC-E-18: normalise a {@code ?currency=} query value, same rule as the revenue summary (TC-E-13): blank means "no
     * filter", otherwise a case-insensitive ISO 4217 code; anything else is a 400, not silently ignored.
     */
    public static String normalizeFilter(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String code = raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (!code.matches("[A-Z]{3}")) {
            throw new BusinessException("REVENUE_CURRENCY_INVALID", "Use an ISO 4217 currency code such as VND.");
        }
        return code;
    }

    /** Filtered view: only rows with no currency label stop it, other currencies are simply not part of this view. */
    public static void requireNoUnknown(List<Object[]> currencies, String errorCode, String message) {
        if (currencies.stream().anyMatch(g -> g[0] == null)) {
            throw new BusinessException(errorCode, message);
        }
    }

    public static void requireSingle(List<Object[]> currencies, String expected, String errorCode, String message) {
        if (currencies.size() > 1 || !currencies.isEmpty()
                && (currencies.get(0)[0] == null || !currencies.get(0)[0].equals(expected))) {
            throw new BusinessException(errorCode, message);
        }
    }
}
