package com.moovpark.moovparkbackend.services.subscription;

import com.moovpark.moovparkbackend.models.enums.PlanType;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PlanChangePolicyTest {

    @Test
    void day0_fullPeriodUnused_creditsWholeAmountPaid() {
        assertThat(PlanChangePolicy.upgradeCredit(3_000_000, 30, 30, 9_000_000)).isEqualTo(3_000_000);
    }

    @Test
    void lastDay_nothingUnused_noCredit() {
        assertThat(PlanChangePolicy.upgradeCredit(3_000_000, 0, 30, 9_000_000)).isZero();
    }

    @Test
    void midPeriod_isProportional() {
        assertThat(PlanChangePolicy.upgradeCredit(3_000_000, 10, 30, 9_000_000)).isEqualTo(1_000_000);
    }

    @Test
    void creditAboveNewPrice_isCappedAtNewPrice() {
        assertThat(PlanChangePolicy.upgradeCredit(36_000_000, 360, 365, 3_000_000)).isEqualTo(3_000_000);
    }

    @Test
    void unusedDaysAreClampedToPeriod() {
        assertThat(PlanChangePolicy.upgradeCredit(3_000_000, 99, 30, 9_000_000)).isEqualTo(3_000_000);
        assertThat(PlanChangePolicy.upgradeCredit(3_000_000, -5, 30, 9_000_000)).isZero();
    }

    @Test
    void degenerateInputsGiveNoCredit() {
        assertThat(PlanChangePolicy.upgradeCredit(0, 10, 30, 100)).isZero();
        assertThat(PlanChangePolicy.upgradeCredit(100, 10, 0, 100)).isZero();
        assertThat(PlanChangePolicy.upgradeCredit(100, 10, 30, 0)).isZero();
    }

    @Test
    void wholeDays_neverNegative() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        assertThat(PlanChangePolicy.wholeDays(t, t.plusDays(10).plusHours(5))).isEqualTo(10);
        assertThat(PlanChangePolicy.wholeDays(t, t.minusDays(3))).isZero();
        assertThat(PlanChangePolicy.wholeDays(null, t)).isZero();
    }

    @Test
    void downgradeDetection() {
        assertThat(PlanChangePolicy.isDowngrade(PlanType.PROFESSIONAL, PlanType.TRIAL)).isTrue();
        assertThat(PlanChangePolicy.isDowngrade(PlanType.PROFESSIONAL, PlanType.PROFESSIONAL)).isFalse();
        assertThat(PlanChangePolicy.isDowngrade(PlanType.TRIAL, PlanType.PROFESSIONAL)).isFalse();
    }

    @Test
    void downgradeBlockedWhenUsageExceedsTargetLimit() {
        var blockers = PlanChangePolicy.downgradeBlockers(
                Map.of("students", 300L, "teachers", 5L),
                Map.of("students", 200, "teachers", 10));
        assertThat(blockers).containsExactly("students (300/200)");
    }

    @Test
    void downgradeAllowedAtExactLimitOrUnlimited() {
        assertThat(PlanChangePolicy.downgradeBlockers(
                Map.of("students", 200L, "staff", 9999L),
                Map.of("students", 200, "staff", -1))).isEmpty();
    }

    @Test
    void parseTargetPlan_unknownOrBlankIsRejected_notFallbackToTrial() {
        assertThat(PlanChangePolicy.parseTargetPlan("Nope")).isEmpty();
        assertThat(PlanChangePolicy.parseTargetPlan("")).isEmpty();
        assertThat(PlanChangePolicy.parseTargetPlan(null)).isEmpty();
        assertThat(PlanChangePolicy.parseTargetPlan("Trial")).contains(PlanType.TRIAL);
        assertThat(PlanChangePolicy.parseTargetPlan(" professional ")).contains(PlanType.PROFESSIONAL);
    }
}
