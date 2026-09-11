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
    MOOVPASS("MoovPass / Thẻ thành viên", PlanLimit::getAllowMoovpass),
    EVENTS("Sự kiện & Marketing", PlanLimit::getAllowEvents),
    RECRUITMENT("Tuyển dụng", PlanLimit::getAllowRecruitment),
    BANNERS("Banner quảng cáo", PlanLimit::getAllowBanners),
    NOTIFICATIONS("Thông báo tự động", PlanLimit::getAllowNotifications),
    CERTIFICATES("Chứng chỉ học viên", PlanLimit::getAllowCertificates),
    TENANT_ACADEMY("Tự soạn khoá đào tạo nội bộ (Academy)", PlanLimit::getAllowTenantAcademy),
    ADVANCED_REPORTS("Báo cáo nâng cao (mẫu báo cáo)", PlanLimit::getAllowAdvancedReports),
    LIVE_SESSIONS("Gọi video & phòng học trực tuyến", PlanLimit::getAllowLiveSessions),
    CUSTOM_DOMAIN("Website + tên miền riêng", PlanLimit::getAllowCustomDomain),
    /** Được KIẾM hoa hồng khi giới thiệu khách mua gói. KHÔNG chặn việc "được giới thiệu". */
    AFFILIATE("Chương trình đối tác giới thiệu (Affiliate)", PlanLimit::getAllowAffiliate),
    /** Bảng lương: gate thao tác ghi; đọc/xuất luôn mở. */
    PAYROLL("Bảng lương", PlanLimit::getAllowPayroll);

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
