package com.moovpark.moovparkbackend.models.enums;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PlanType.code() — ma gói trong DB, khong phai lúc nào cũng bằng name().
 *
 * WHY test rieng cho mot method mot dong: day la cho duy nhat noi enum Java gap DB,
 * va no da tung lech im lang. Migration V20260620_01 doi code DB thanh
 * 'HYPER_LICENSING' trong khi hang enum van la HYPER_LICENSE; moi tra cuu
 * findByPlanCode(plan.name()) cho tenant Hyper deu truot. PlanQuotaValidator
 * fail-open khi thieu row nen khong ai thay — cho toi khi plan_limits co mot cot
 * huu han, luc do fail-open bien thanh "vo han mien phi".
 */
class PlanTypeCodeTest {

    @Test
    void hyperLicenseMapsToTheDbCodeNotTheEnumName() {
        // Chinh la ca da gay lech: name() != code DB.
        assertThat(PlanType.HYPER_LICENSE.name()).isEqualTo("HYPER_LICENSE");
        assertThat(PlanType.HYPER_LICENSE.code()).isEqualTo("HYPER_LICENSING");
    }

    @Test
    @SuppressWarnings("deprecation") // ENTERPRISE/PROFESSIONAL_PLUS giu lai cho data cu — van phai co code().
    void everyOtherPlanKeepsTheEnumNameAsItsCode() {
        assertThat(PlanType.TRIAL.code()).isEqualTo("TRIAL");
        assertThat(PlanType.PROFESSIONAL.code()).isEqualTo("PROFESSIONAL");
        assertThat(PlanType.PROFESSIONAL_PLUS.code()).isEqualTo("PROFESSIONAL_PLUS");
        assertThat(PlanType.ENTERPRISE.code()).isEqualTo("ENTERPRISE");
    }

    @Test
    void planNameStoredOnPartnerResolvesToACodeThatExistsInTheCatalog() {
        // Partner.planName luu displayName; day la duong di that tu DB -> tra cuu.
        // Cac code duoi day phai khop seed V20260718_01 (subscription_plans.code).
        assertThat(PlanType.fromDisplayName("Hyper License").code()).isEqualTo("HYPER_LICENSING");
        assertThat(PlanType.fromDisplayName("Professional").code()).isEqualTo("PROFESSIONAL");
        assertThat(PlanType.fromDisplayName("Trial").code()).isEqualTo("TRIAL");
    }

    @Test
    void databaseHyperCodeResolvesToTheHyperEnum() {
        assertThat(PlanType.fromDisplayName("HYPER_LICENSING"))
                .isEqualTo(PlanType.HYPER_LICENSE);
    }

    @Test
    void codeIsNeverBlankForAnyPlan() {
        for (PlanType t : PlanType.values()) {
            assertThat(t.code()).as("code() cua %s", t).isNotBlank();
        }
    }
}
