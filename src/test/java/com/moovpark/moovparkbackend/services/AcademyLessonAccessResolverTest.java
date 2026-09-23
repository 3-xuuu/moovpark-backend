package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonAccessPolicy;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.services.AcademyAudienceResolver.LearnerAudience;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AcademyLessonAccessResolverTest {

    private final AcademyLessonAccessResolver resolver = new AcademyLessonAccessResolver();

    @Test
    void legacyHyperLicensingPlanNameResolvesToHyperLicense() {
        assertThat(PlanType.fromDisplayName("Hyper Licensing")).isEqualTo(PlanType.HYPER_LICENSE);
    }

    private AcademyLesson lesson(AcademyLessonAccessPolicy policy, String capabilities) {
        AcademyLesson lesson = new AcademyLesson();
        lesson.setAccessPolicy(policy);
        lesson.setRequiredCapabilities(capabilities);
        return lesson;
    }

    private LearnerAudience audience(String role, PartnerType rootType, PlanType plan,
                                     Set<DelegatedCapability> capabilities) {
        return audience(role, rootType, plan, capabilities, Set.of());
    }

    private LearnerAudience audience(String role, PartnerType rootType, PlanType plan,
                                     Set<DelegatedCapability> capabilities,
                                     Set<FlexibleAddonCode> flexibleAddons) {
        return new LearnerAudience(Set.of(role), 1, rootType, plan, capabilities,
                flexibleAddons, true, false);
    }

    @Test
    void centerHyperLessonIsLockedForProAndOpenForHyper() {
        AcademyLesson lesson = lesson(AcademyLessonAccessPolicy.CENTER_HYPER, null);

        assertThat(resolver.decide(lesson,
                audience("CENTER", PartnerType.CENTER, PlanType.PROFESSIONAL, Set.of())).reason())
                .isEqualTo("PLAN");
        assertThat(resolver.canAccess(lesson,
                audience("CENTER", PartnerType.CENTER, PlanType.HYPER_LICENSE, Set.of())))
                .isTrue();
    }

    @Test
    void rootCommonLessonIsOpenForCenterOnAnyPlanAndComplex() {
        AcademyLesson lesson = lesson(AcademyLessonAccessPolicy.ROOT_COMMON, null);

        assertThat(resolver.canAccess(lesson,
                audience("CENTER", PartnerType.CENTER, PlanType.PROFESSIONAL, Set.of())))
                .isTrue();
        assertThat(resolver.canAccess(lesson,
                audience("COMPLEX", PartnerType.COMPLEX, PlanType.HYPER_LICENSE, Set.of())))
                .isTrue();
        assertThat(resolver.canAccess(lesson,
                audience("PARTNER", PartnerType.CENTER, PlanType.PROFESSIONAL, Set.of())))
                .isFalse();
    }

    @Test
    void hyperRootLessonIsSharedByComplexAndHyperCenterOnly() {
        AcademyLesson lesson = lesson(AcademyLessonAccessPolicy.HYPER_ROOT, null);

        assertThat(resolver.canAccess(lesson,
                audience("COMPLEX", PartnerType.COMPLEX, PlanType.HYPER_LICENSE, Set.of())))
                .isTrue();
        assertThat(resolver.canAccess(lesson,
                audience("CENTER", PartnerType.CENTER, PlanType.PROFESSIONAL, Set.of())))
                .isFalse();
    }

    @Test
    void websiteRootLessonIncludesCenterWithWebsiteAddon() {
        AcademyLesson lesson = lesson(AcademyLessonAccessPolicy.WEBSITE_ROOT, null);

        assertThat(resolver.canAccess(lesson,
                audience("CENTER", PartnerType.CENTER, PlanType.PROFESSIONAL, Set.of())))
                .isFalse();
        assertThat(resolver.canAccess(lesson,
                audience("CENTER", PartnerType.CENTER, PlanType.PROFESSIONAL, Set.of(),
                        Set.of(FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN))))
                .isTrue();
        assertThat(resolver.canAccess(lesson,
                audience("CENTER", PartnerType.CENTER, PlanType.HYPER_LICENSE, Set.of())))
                .isTrue();
        assertThat(resolver.canAccess(lesson,
                audience("COMPLEX", PartnerType.COMPLEX, PlanType.PROFESSIONAL, Set.of())))
                .isTrue();
    }

}
