package com.moovpark.moovparkbackend.dto.request;

import java.math.BigDecimal;

/**
 * DTOs cho Key Config requests — System Admin.
 */
public class KeyConfigRequests {

    /**
     * WHY: Single request DTO cho cả Create và Update.
     * Backend phân biệt bằng id: null = create, có giá trị = update (close old + create new).
     */
    public record SaveKeyConfigRequest(
            Integer id,
            Integer centerId,
            Integer partnerId,
            int passType,
            String currencyCode,
            // Entry Pass
            Integer defaultUsageCount,
            BigDecimal pricePerEntry,
            // Day Pass
            Integer durationDays,
            BigDecimal pricePerDay,
            // Session Pass
            Integer defaultSessions,
            BigDecimal pricePerSession,
            String marketingFeatures,
            String marketingName
    ) {}
}
