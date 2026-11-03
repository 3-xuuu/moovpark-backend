package com.moovpark.moovparkbackend.services.executive;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

import java.util.List;

/** One currency-evidence rule for every executive metric (P3-9). */
public final class CurrencyEvidence {
    private CurrencyEvidence() {}

    public static void requireSingle(List<Object[]> currencies, String expected, String errorCode, String message) {
        if (currencies.size() > 1 || !currencies.isEmpty()
                && (currencies.get(0)[0] == null || !currencies.get(0)[0].equals(expected))) {
            throw new BusinessException(errorCode, message);
        }
    }
}
