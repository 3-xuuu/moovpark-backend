package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public final class FlexibleAddonResponses {
    private FlexibleAddonResponses() {}

    public record CatalogItem(
            String code,
            String displayName,
            long monthlyPriceVnd,
            long monthlyPriceUsdCents,
            long listPriceVnd,
            long listPriceUsdCents,
            int discountPercent,
            int trialMonths,
            String renewalMode,
            String termsVersion,
            List<String> features
    ) {}

    public record EntitlementView(
            String code,
            String displayName,
            boolean entitled,
            boolean includedByPlan,
            String status,
            String source,
            LocalDateTime startedAt,
            LocalDateTime trialEndsAt,
            LocalDateTime currentPeriodEnd,
            boolean cancelAtPeriodEnd,
            boolean renewalTermsAccepted,
            String termsVersion,
            long renewalPriceVnd,
            long renewalPriceUsdCents,
            String renewalMode
    ) {}
}
