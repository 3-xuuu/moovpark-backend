package com.moovpark.moovparkbackend.models.enums;

/**
 * Access policy for one Academy lesson.
 *
 * <p>The course-level {@code ROLE_LOCKED} rule answers who may enter a course.
 * This policy answers which track inside a shared course the learner may open.
 * Keeping the rule as a small enum makes authoring deterministic and prevents
 * frontend-only locks from leaking video/content URLs.</p>
 */
public enum AcademyLessonAccessPolicy {
    /** Legacy/default behaviour: course access is enough. */
    INHERIT_COURSE,
    /** Any CENTER account, regardless of plan. */
    CENTER_ROOT,
    /** CENTER that can buy/manage a normal subscription (not Hyper License). */
    CENTER_SELF_SERVICE,
    /** CENTER on Hyper License only. */
    CENTER_HYPER,
    /** COMPLEX root only. */
    COMPLEX_ROOT,
    /** COMPLEX root or CENTER Hyper License root. */
    HYPER_ROOT,
    /** PARTNER/branch owner. Optional delegated capabilities are checked separately. */
    PARTNER,
    /** PARTNER whose parent is COMPLEX or a CENTER on Hyper License. */
    PARTNER_HYPER_TREE
}
