package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonAccessPolicy;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/** Single server-side source of truth for lesson-level Academy entitlements. */
@Component
public class AcademyLessonAccessResolver {

    public record AccessDecision(boolean allowed, String reason) {
        public static AccessDecision allow() { return new AccessDecision(true, null); }
        public static AccessDecision deny(String reason) { return new AccessDecision(false, reason); }
    }

    public AccessDecision decide(AcademyLesson lesson, AcademyAudienceResolver.LearnerAudience audience) {
        if (audience.systemAdmin()) return AccessDecision.allow();

        AcademyLessonAccessPolicy policy = lesson.getAccessPolicy() == null
                ? AcademyLessonAccessPolicy.INHERIT_COURSE : lesson.getAccessPolicy();
        boolean center = hasRole(audience, "CENTER");
        boolean complex = hasRole(audience, "COMPLEX");
        boolean partner = hasRole(audience, "PARTNER");
        boolean hyper = audience.planType() == PlanType.HYPER_LICENSE
                || audience.planType() == PlanType.ENTERPRISE;

        boolean policyAllowed = switch (policy) {
            case INHERIT_COURSE -> true;
            case CENTER_ROOT -> center;
            case CENTER_SELF_SERVICE -> center && !hyper;
            case CENTER_HYPER -> center && hyper;
            case COMPLEX_ROOT -> complex;
            case HYPER_ROOT -> complex || (center && hyper);
            case PARTNER -> partner;
            case PARTNER_HYPER_TREE -> partner
                    && (audience.rootType() == PartnerType.COMPLEX || hyper);
        };
        if (!policyAllowed) {
            return AccessDecision.deny(switch (policy) {
                case CENTER_SELF_SERVICE, CENTER_HYPER, HYPER_ROOT -> "PLAN";
                case PARTNER_HYPER_TREE -> "ROOT_TYPE";
                default -> "ROLE";
            });
        }

        Set<DelegatedCapability> required = parseCapabilities(lesson.getRequiredCapabilities());
        if (!audience.delegatedCapabilities().containsAll(required)) {
            return AccessDecision.deny("CAPABILITY");
        }
        return AccessDecision.allow();
    }

    public boolean canAccess(AcademyLesson lesson, AcademyAudienceResolver.LearnerAudience audience) {
        return decide(lesson, audience).allowed();
    }

    private boolean hasRole(AcademyAudienceResolver.LearnerAudience audience, String role) {
        return audience.roles().stream().anyMatch(role::equalsIgnoreCase);
    }

    private Set<DelegatedCapability> parseCapabilities(String csv) {
        if (csv == null || csv.isBlank()) return Set.of();
        Set<DelegatedCapability> out = new LinkedHashSet<>();
        Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(DelegatedCapability::valueOf)
                .forEach(out::add);
        return out;
    }
}
