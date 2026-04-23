package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * DTOs cho Key Config module — System Admin.
 *
 * WHY tách file riêng thay vì nhét vào PartnerResponses:
 * → KeyConfig là aggregate riêng (có lifecycle, versioning, repository riêng).
 * → Tránh bloat file PartnerResponses (đã > 150 lines).
 */
public class KeyConfigResponses {

    public record KeyConfigSummary(
            Integer id,
            Integer centerId,
            String centerName,
            int passType,
            String passTypeName,
            BigDecimal price,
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
            String effectiveFrom,
            String effectiveTo,
            boolean active,
            String marketingFeatures,
            String marketingName
    ) {}

    public record KeyConfigHistory(
            Integer id,
            int passType,
            BigDecimal price,
            String currencyCode,
            String effectiveFrom,
            String effectiveTo,
            boolean active,
            Integer defaultUsageCount,
            BigDecimal pricePerEntry,
            Integer durationDays,
            Integer defaultSessions,
            BigDecimal pricePerSession,
            String marketingFeatures,
            String marketingName
    ) {}

    /** WHY: KPI cards trên Key Config page. */
    public record KeyConfigOverview(
            long totalConfigs,
            long activeConfigs,
            long entryPassConfigs,
            long dayPassConfigs,
            long sessionPassConfigs
    ) {}
}
