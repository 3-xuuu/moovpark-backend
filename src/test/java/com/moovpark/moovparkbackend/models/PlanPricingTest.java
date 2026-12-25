package com.moovpark.moovparkbackend.models;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Giá năm theo bảng giá 22/12/2026: gói và phần mua thêm đều đúng 10 tháng, không có số lẻ. */
class PlanPricingTest {

    private final PlanPricing pricing = PlanPricing.builder()
            .basePriceVnd(5_000_000L).basePriceSgdCents(19_800L)
            .yearlyPriceVnd(50_000_000L).yearlyPriceSgdCents(198_000L)
            .extraPartnerPriceVnd(2_500_000L).extraPartnerPriceSgdCents(9_800L)
            .studentBlockPriceVnd(2_500_000L).studentBlockPriceSgdCents(9_800L)
            .discountPercent(new BigDecimal("50.00")).yearlyDiscountPercent(new BigDecimal("16.67"))
            .build();

    @Test
    void publishedProfessionalPrices() {
        assertThat(pricing.discountedBaseVnd()).isEqualTo(2_500_000L);
        assertThat(pricing.discountedYearlyVnd()).isEqualTo(25_000_000L);
        assertThat(pricing.discountedYearlySgdCents()).isEqualTo(99_000L);
        assertThat(pricing.totalYearlySavingsPercent()).isEqualTo(17);
    }

    @Test
    void yearlyAddOnIsExactlyTenMonths() {
        assertThat(pricing.toYearly(pricing.discountedExtraPartnerVnd())).isEqualTo(12_500_000L);
        assertThat(pricing.toYearly(pricing.discountedStudentBlockSgdCents())).isEqualTo(49_000L);
    }

    @Test
    void otherYearlyDiscountsStillUseThePercentage() {
        pricing.setYearlyDiscountPercent(new BigDecimal("25.00"));
        assertThat(pricing.toYearly(1_000_000L)).isEqualTo(9_000_000L);
    }
}
