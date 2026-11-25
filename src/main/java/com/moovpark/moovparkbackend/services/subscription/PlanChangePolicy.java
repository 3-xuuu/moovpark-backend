package com.moovpark.moovparkbackend.services.subscription;

import com.moovpark.moovparkbackend.models.enums.AiAddonTier;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PlanType;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure rules for mid-period plan changes (TC-F-02). No Spring, no DB: unit-testable.
 *
 * <ul>
 *   <li>Upgrade credit = unusedDays / periodDays x amountPaid, capped at the new plan price.</li>
 *   <li>Downgrade takes effect at the end of the current period and is blocked while
 *       current usage exceeds the target plan limits.</li>
 * </ul>
 */
public final class PlanChangePolicy {

    private PlanChangePolicy() {}

    /** Whole days between two instants, never negative. */
    public static long wholeDays(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) return 0;
        return Math.max(0, Duration.between(from, to).toDays());
    }

    /**
     * Credit for the unused part of the current paid period.
     *
     * @param amountPaid   what the partner paid for the current period (smallest currency unit)
     * @param unusedDays   whole days left until expiry (clamped to [0, periodDays])
     * @param periodDays   total days of the paid period
     * @param newPlanPrice price of the new plan; credit never exceeds it
     */
    public static long upgradeCredit(long amountPaid, long unusedDays, long periodDays, long newPlanPrice) {
        if (amountPaid <= 0 || periodDays <= 0 || newPlanPrice <= 0) return 0;
        long unused = Math.min(Math.max(unusedDays, 0), periodDays);
        long credit = Math.multiplyExact(amountPaid, unused) / periodDays;
        return Math.min(credit, newPlanPrice);
    }

    /**
     * What a previous order paid for bundled add-ons (Moov AI tier and flexible add-ons, both billed once per month of the period),
     * so the upgrade credit can be based on the PLAN part only. The order total includes those add-ons: crediting it all let a
     * tenant who bundled an expensive add-on discount the new plan by more than the unused plan time is worth (code review 25/11).
     * Talent Network is free in its first 12 months and is never part of the total, so it is skipped like in checkout.
     * Unknown or blank values count as 0 rather than failing the checkout.
     */
    public static long bundledAddonsTotal(String aiAddonTier, String flexibleAddonCodes, int months, boolean vnd) {
        long perMonth = 0;
        if (aiAddonTier != null && !aiAddonTier.isBlank()) {
            try {
                AiAddonTier tier = AiAddonTier.parse(aiAddonTier);
                perMonth += vnd ? tier.priceVnd() : tier.priceUsdCents();
            } catch (RuntimeException ignored) {
                // legacy/invalid tier text: no add-on amount can be derived
            }
        }
        if (flexibleAddonCodes != null && !flexibleAddonCodes.isBlank()) {
            for (String raw : flexibleAddonCodes.split(",")) {
                for (FlexibleAddonCode code : FlexibleAddonCode.values()) {
                    if (code != FlexibleAddonCode.TALENT_NETWORK && code.name().equalsIgnoreCase(raw.trim())) {
                        perMonth += vnd ? code.monthlyPriceVnd() : code.monthlyPriceUsdCents();
                    }
                }
            }
        }
        return Math.multiplyExact(perMonth, (long) Math.max(months, 1));
    }

    /**
     * Strict plan lookup for user-supplied target names. {@link PlanType#fromDisplayName} falls back
     * to TRIAL for unknown input, which would silently schedule a downgrade to Trial.
     */
    public static Optional<PlanType> parseTargetPlan(String name) {
        if (name == null || name.isBlank()) return Optional.empty();
        String t = name.trim();
        PlanType p = PlanType.fromDisplayName(t);
        boolean exact = p.name().equalsIgnoreCase(t) || p.getDisplayName().equalsIgnoreCase(t);
        return exact ? Optional.of(p) : Optional.empty();
    }

    public static boolean isDowngrade(PlanType current, PlanType target) {
        return target.ordinal() < current.ordinal();
    }

    /**
     * Resources whose current usage is above the target plan limit.
     *
     * @param usage  current usage per resource label
     * @param limits target plan limit per resource label; -1 (or missing) = unlimited
     * @return labels of blocking resources, empty if downgrade is allowed
     */
    public static List<String> downgradeBlockers(Map<String, Long> usage, Map<String, Integer> limits) {
        List<String> blockers = new ArrayList<>();
        usage.forEach((label, current) -> {
            Integer limit = limits.get(label);
            if (limit != null && limit >= 0 && current > limit) {
                blockers.add(label + " (" + current + "/" + limit + ")");
            }
        });
        return blockers;
    }
}
