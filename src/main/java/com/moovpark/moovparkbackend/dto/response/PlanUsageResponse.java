package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.QuotaSnapshot;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;

/**
 * Usage + limit hien tai cua goi — phuc vu FE mirror (disable nut "Them" + badge
 * "Da dat gioi han"). FE la lop UX, BE van la chan ly (validator chan that su).
 *
 * WHY flat fields thay vi List/Map?
 * -> FE type-safe 1:1, truy cap `usage.students.remaining` truc tiep, khong can
 *    lookup theo key. Them resource moi -> them 1 field (hiem khi xay ra).
 */
public record PlanUsageResponse(
        String planName,
        Quota students,
        Quota teachers,
        Quota staff,
        Quota classes,
        Quota programs,
        Quota bankAccounts,
        Quota jobPosts,
        Quota urgentJobPosts,
        Quota attachmentStorageMb,
        /** Chi nhánh con của root (CENTER mua gói bị giới hạn partnerQuota). */
        Quota branches,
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
        /** Ví điểm: cờ gói VÀ root là COMPLEX ({@code PointsAccessGuard.isAvailable}). */
        boolean allowPoints
) {
    /**
     * @param limit     tran cua goi (-1 = unlimited).
     * @param used       so luong dang dung.
     * @param remaining  slot con lai (Integer.MAX_VALUE neu unlimited — FE check unlimited truoc).
     * @param unlimited  true neu khong gioi han.
     */
    public record Quota(int limit, long used, int remaining, boolean unlimited) {
        static Quota from(ResolvedQuota q) {
            return new Quota(q.limit(), q.current(), q.remaining(), q.unlimited());
        }

        static Quota of(int limit, long used) {
            boolean unlimited = PlanLimit.isUnlimited(limit);
            int remaining = unlimited ? Integer.MAX_VALUE : (int) Math.max(0, limit - used);
            return new Quota(limit, used, remaining, unlimited);
        }
    }

    public static PlanUsageResponse from(QuotaSnapshot s) {
        return from(s, s.feature(PlanFeature.RECRUITMENT), s.feature(PlanFeature.CUSTOM_DOMAIN),
                s.feature(PlanFeature.POINTS));
    }

    /**
     * Feature flags for separately sold modules are resolved from live entitlements; the points
     * wallet also needs the tree type, so the caller resolves it.
     */
    public static PlanUsageResponse from(QuotaSnapshot s,
                                         boolean allowRecruitment,
                                         boolean allowCustomDomain,
                                         boolean allowPoints) {
        return new PlanUsageResponse(
                s.planDisplayName(),
                Quota.from(s.quota(QuotaResource.STUDENT)),
                Quota.from(s.quota(QuotaResource.TEACHER)),
                Quota.from(s.quota(QuotaResource.STAFF)),
                Quota.from(s.quota(QuotaResource.CLASS)),
                Quota.from(s.quota(QuotaResource.PROGRAM)),
                Quota.from(s.quota(QuotaResource.BANK_ACCOUNT)),
                Quota.from(s.quota(QuotaResource.JOB_POST)),
                Quota.from(s.quota(QuotaResource.JOB_POST_URGENT)),
                Quota.from(s.quota(QuotaResource.ATTACHMENT_STORAGE_MB)),
                Quota.of(s.branchLimit(), s.branchCount()),
                s.feature(PlanFeature.MOOVPASS),
                s.feature(PlanFeature.EVENTS),
                allowRecruitment,
                s.feature(PlanFeature.BANNERS),
                s.feature(PlanFeature.NOTIFICATIONS),
                s.feature(PlanFeature.CERTIFICATES),
                s.feature(PlanFeature.TENANT_ACADEMY),
                s.feature(PlanFeature.ADVANCED_REPORTS),
                s.feature(PlanFeature.LIVE_SESSIONS),
                allowCustomDomain,
                s.feature(PlanFeature.AFFILIATE),
                s.feature(PlanFeature.PAYROLL),
                allowPoints
        );
    }
}
