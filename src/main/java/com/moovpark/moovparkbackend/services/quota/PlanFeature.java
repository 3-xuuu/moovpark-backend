package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.models.PlanLimit;

import java.util.function.Function;

/**
 * Tinh nang bat/tat theo goi (boolean toggle trong plan_limits).
 *
 * Khac {@link QuotaResource} (gioi han SO LUONG) — day la gate NHI PHAN:
 * goi co duoc dung tinh nang hay khong. Trial = tat ca false.
 *
 * WHY enum + extractor (giong QuotaResource)?
 * -> Them feature moi = 1 enum constant + 1 cot boolean plan_limits, khong sua
 *    logic validator (Strategy Pattern qua method reference).
 */
public enum PlanFeature {
    MOOVPASS("MoovPass / Membership cards", PlanLimit::getAllowMoovpass),
    EVENTS("Events & Marketing", PlanLimit::getAllowEvents),
    RECRUITMENT("Recruitment", PlanLimit::getAllowRecruitment),
    BANNERS("Advertising banners", PlanLimit::getAllowBanners),
    NOTIFICATIONS("Automated notifications", PlanLimit::getAllowNotifications),
    CERTIFICATES("Student certificates", PlanLimit::getAllowCertificates),
    TENANT_ACADEMY("Internal training courses (Academy)", PlanLimit::getAllowTenantAcademy),
    ADVANCED_REPORTS("Advanced reports (report templates)", PlanLimit::getAllowAdvancedReports),
    LIVE_SESSIONS("Video calls & online classrooms", PlanLimit::getAllowLiveSessions),
    CUSTOM_DOMAIN("Website + custom domain", PlanLimit::getAllowCustomDomain),
    /** Được KIẾM hoa hồng khi giới thiệu khách mua gói. KHÔNG chặn việc "được giới thiệu". */
    AFFILIATE("Affiliate referral program", PlanLimit::getAllowAffiliate),
    /** Bảng lương: gate thao tác ghi; đọc/xuất luôn mở. */
    PAYROLL("Payroll", PlanLimit::getAllowPayroll),
    /**
     * Ví điểm. Một nửa điều kiện: root còn phải là COMPLEX (gói HYPER_LICENSING dùng chung với
     * CENTER Hyper) — luôn hỏi qua {@code PointsAccessGuard}, không hỏi thẳng cờ này.
     */
    POINTS("Points wallet", PlanLimit::getAllowPoints);

    private final String label;
    private final Function<PlanLimit, Boolean> extractor;

    PlanFeature(String label, Function<PlanLimit, Boolean> extractor) {
        this.label = label;
        this.extractor = extractor;
    }

    public String label() {
        return label;
    }

    /** true neu goi duoc dung feature; null -> true (defensive, coi nhu cho phep). */
    public boolean allowedIn(PlanLimit planLimit) {
        Boolean v = extractor.apply(planLimit);
        return v == null || v;
    }
}
