package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonAccessPolicy;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.services.AcademyAudienceResolver.LearnerAudience;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AcademyLessonAccessResolverTest {

    private final AcademyLessonAccessResolver resolver = new AcademyLessonAccessResolver();

    private AcademyLesson lesson(AcademyLessonAccessPolicy policy, String capabilities) {
        AcademyLesson lesson = new AcademyLesson();
        lesson.setAccessPolicy(policy);
        lesson.setRequiredCapabilities(capabilities);
        return lesson;
    }

    private LearnerAudience audience(String role, PartnerType rootType, PlanType plan,
                                     Set<DelegatedCapability> capabilities) {
        return new LearnerAudience(Set.of(role), 1, rootType, plan, capabilities, true, false);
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
    void partnerMustHaveEveryRequiredCapability() {
        AcademyLesson lesson = lesson(AcademyLessonAccessPolicy.PARTNER,
                "MANAGE_REPORTS,MANAGE_CERTIFICATES");

        assertThat(resolver.decide(lesson, audience("PARTNER", PartnerType.CENTER,
                PlanType.PROFESSIONAL, Set.of(DelegatedCapability.MANAGE_REPORTS))).reason())
                .isEqualTo("CAPABILITY");
        assertThat(resolver.canAccess(lesson, audience("PARTNER", PartnerType.CENTER,
                PlanType.PROFESSIONAL, Set.of(
                        DelegatedCapability.MANAGE_REPORTS,
                        DelegatedCapability.MANAGE_CERTIFICATES))))
                .isTrue();
    }

    @Test
    void partnerHyperTreeAcceptsComplexTreeOrHyperCenterTree() {
        AcademyLesson lesson = lesson(AcademyLessonAccessPolicy.PARTNER_HYPER_TREE, null);

        assertThat(resolver.canAccess(lesson,
                audience("PARTNER", PartnerType.COMPLEX, PlanType.HYPER_LICENSE, Set.of())))
                .isTrue();
        assertThat(resolver.canAccess(lesson,
                audience("PARTNER", PartnerType.CENTER, PlanType.HYPER_LICENSE, Set.of())))
                .isTrue();
        assertThat(resolver.canAccess(lesson,
                audience("PARTNER", PartnerType.CENTER, PlanType.PROFESSIONAL, Set.of())))
                .isFalse();
    }
}
