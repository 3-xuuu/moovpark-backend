package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;

/**
 * Response DTOs cho Admin Plan-Limit module — khop 1:1 voi FE
 * admin-plan-limit.types.ts.
 */
public class AdminPlanLimitResponses {

    /**
     * 1 dong trong bang quan tri: metadata goi + toan bo quota/feature.
     *
     * WHY co flag {@code configured}?
     * -> Validator fail-OPEN: goi thieu row plan_limits van chay (coi nhu unlimited).
     *    Admin can THAY goi nao chua co row de chu dong tao — neu chi tra ve so 0/-1
     *    se khong phan biet duoc "da cau hinh unlimited" vs "chua cau hinh".
     *    configured=false → FE hien badge "Chua cau hinh", PUT dau tien se materialize row.
     *
     * WHY tra ve gia tri default (-1/true) khi chua configured thay vi null?
     * -> Giu DTO phang, type-safe (int/boolean), FE binding truc tiep vao input.
     *    Gia tri hien thi = gia tri validator se dung neu admin bam Save ngay
     *    (fail-open coi nhu unlimited) → WYSIWYG.
     */
    public record PlanLimitView(
            Integer planId,
            String planCode,
            String planDisplayName,
            Integer sortOrder,
            int maxStudents,
            int maxTeachers,
            int maxStaff,
            int maxClasses,
            int maxPrograms,
            int maxBankAccounts,
            int maxJobPosts,
            int maxUrgentJobPosts,
            int maxStorageMb,
            int attachmentRetentionDays,
            boolean allowMoovpass,
            boolean allowEvents,
            boolean allowRecruitment,
            boolean allowBanners,
            boolean allowNotifications,
            boolean allowCertificates,
            boolean allowTenantAcademy,
            boolean allowAdvancedReports,
            boolean allowLiveSessions,
            boolean allowCustomDomain,
            boolean allowAffiliate,
            boolean allowPayroll,
            boolean allowPoints,
            boolean configured
    ) {
        /** Goi DA co row plan_limits → map gia tri thuc. */
        public static PlanLimitView of(SubscriptionPlan plan, PlanLimit l) {
            return new PlanLimitView(
                    plan.getId(), plan.getCode(), plan.getDisplayName(), plan.getSortOrder(),
                    l.getMaxStudents(), l.getMaxTeachers(), l.getMaxStaff(),
                    l.getMaxClasses(), l.getMaxPrograms(), l.getMaxBankAccounts(), l.getMaxJobPosts(),
                    l.getMaxUrgentJobPosts(), l.getMaxStorageMb(),
                    l.getAttachmentRetentionDays() == null ? -1 : l.getAttachmentRetentionDays(),
                    Boolean.TRUE.equals(l.getAllowMoovpass()),
                    Boolean.TRUE.equals(l.getAllowEvents()),
                    Boolean.TRUE.equals(l.getAllowRecruitment()),
                    Boolean.TRUE.equals(l.getAllowBanners()),
                    Boolean.TRUE.equals(l.getAllowNotifications()),
                    Boolean.TRUE.equals(l.getAllowCertificates()),
                    Boolean.TRUE.equals(l.getAllowTenantAcademy()),
                    Boolean.TRUE.equals(l.getAllowAdvancedReports()),
                    Boolean.TRUE.equals(l.getAllowLiveSessions()),
                    Boolean.TRUE.equals(l.getAllowCustomDomain()),
                    Boolean.TRUE.equals(l.getAllowAffiliate()),
                    Boolean.TRUE.equals(l.getAllowPayroll()),
                    Boolean.TRUE.equals(l.getAllowPoints()),
                    true
            );
        }

        /** Goi CHUA co row → hien default unlimited (= behavior fail-open hien tai). */
        public static PlanLimitView unconfigured(SubscriptionPlan plan) {
            return new PlanLimitView(
                    plan.getId(), plan.getCode(), plan.getDisplayName(), plan.getSortOrder(),
                    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
                    true, true, true, true,
                    true, true, true, true, true, true, true, true, true,
                    false
            );
        }
    }
}
