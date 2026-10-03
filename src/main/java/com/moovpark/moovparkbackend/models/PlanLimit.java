package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Capability quota cua 1 SubscriptionPlan — 1:1 voi subscription_plans.
 *
 * WHY tach khoi SubscriptionPlan.features (jsonb)?
 * -> features la chuoi marketing (doi theo i18n/admin edit). Limit PHAI la cot so
 *    type-safe de enforce — parse chuoi se vo khi doi label. Xem migration
 *    V20260530_01 + [[plan_pricing]] (cung triet ly tach config ra cot rieng).
 *
 * QUY UOC -1 = KHONG GIOI HAN (unlimited). 0 = chan hoan toan. >0 = tran cu the.
 * Plus/Enterprise = full access -> moi cot -1.
 *
 * WHY KHONG extend BaseEntity?
 * -> Mirror {@link PlanPricing}: bang config thuan, id rieng + created/updated
 *    fields tuong minh, khong can JPA auditing listener.
 */
@Entity
@Table(name = "plan_limits")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "plan_id", nullable = false, unique = true)
    private Integer planId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", insertable = false, updatable = false)
    private SubscriptionPlan plan;

    @Column(name = "max_students", nullable = false)
    @Builder.Default
    private Integer maxStudents = -1;

    @Column(name = "max_teachers", nullable = false)
    @Builder.Default
    private Integer maxTeachers = -1;

    @Column(name = "max_staff", nullable = false)
    @Builder.Default
    private Integer maxStaff = -1;

    @Column(name = "max_classes", nullable = false)
    @Builder.Default
    private Integer maxClasses = -1;

    @Column(name = "max_programs", nullable = false)
    @Builder.Default
    private Integer maxPrograms = -1;

    @Column(name = "max_bank_accounts", nullable = false)
    @Builder.Default
    private Integer maxBankAccounts = -1;

    @Column(name = "max_job_posts", nullable = false)
    @Builder.Default
    private Integer maxJobPosts = -1;

    /** Trần tin "gấp"/hot (JobPost.urgent=true) trong số PUBLISHED — subset của maxJobPosts. */
    @Column(name = "max_urgent_job_posts", nullable = false)
    @Builder.Default
    private Integer maxUrgentJobPosts = -1;

    @Column(name = "allow_moovpass", nullable = false)
    @Builder.Default
    private Boolean allowMoovpass = true;

    @Column(name = "allow_events", nullable = false)
    @Builder.Default
    private Boolean allowEvents = true;

    @Column(name = "allow_recruitment", nullable = false)
    @Builder.Default
    private Boolean allowRecruitment = true;

    @Column(name = "allow_banners", nullable = false)
    @Builder.Default
    private Boolean allowBanners = true;

    @Column(name = "allow_notifications", nullable = false)
    @Builder.Default
    private Boolean allowNotifications = true;

    @Column(name = "allow_certificates", nullable = false)
    @Builder.Default
    private Boolean allowCertificates = true;

    /** Academy Phase 7 — CENTER/COMPLEX tự soạn khoá nội bộ cho nhân sự của mình. */
    @Column(name = "allow_tenant_academy", nullable = false)
    @Builder.Default
    private Boolean allowTenantAcademy = true;

    @Column(name = "allow_advanced_reports", nullable = false)
    @Builder.Default
    private Boolean allowAdvancedReports = true;

    @Column(name = "allow_live_sessions", nullable = false)
    @Builder.Default
    private Boolean allowLiveSessions = true;

    @Column(name = "allow_custom_domain", nullable = false)
    @Builder.Default
    private Boolean allowCustomDomain = true;

    /** Bảng lương nhân sự/giáo viên (ghi). Đọc/xuất không gate. Xem PlanFeature.PAYROLL. */
    @Column(name = "allow_payroll", nullable = false)
    @Builder.Default
    private Boolean allowPayroll = true;

    /** Được KIẾM hoa hồng affiliate khi giới thiệu khách mới. Xem PlanFeature.AFFILIATE. */
    @Column(name = "allow_affiliate", nullable = false)
    @Builder.Default
    private Boolean allowAffiliate = true;

    /**
     * Ví điểm (V22, docs/WALLET_POINTS_PLAN.md). Mặc định false, khác các cờ khác: chỉ gói
     * HYPER_LICENSING bật. Cờ chỉ là một nửa điều kiện — xem {@code PointsAccessGuard}.
     */
    @Column(name = "allow_points", nullable = false)
    @Builder.Default
    private Boolean allowPoints = false;

    /** Trần dung lượng file chat + file bài học (MB). -1 = unlimited. */
    @Column(name = "max_storage_mb", nullable = false)
    @Builder.Default
    private Integer maxStorageMb = -1;

    /** Đính kèm chat cũ hơn N ngày bị xoá tự động (giữ text tin nhắn). NULL = giữ vĩnh viễn. */
    @Column(name = "attachment_retention_days")
    private Integer attachmentRetentionDays;

    /**
     * Credit Moov AI cấp cho ví ROOT mỗi tháng (AI_ADDON_PRICING_PLAN §4.1).
     *
     * QUY ƯỚC RIÊNG, KHÁC các cột khác của bảng này: 0 = TẮT AI (không phải "chặn
     * tạo mới"), -1 = không giới hạn. Mặc định 0 để một gói chưa ai cân nhắc thì
     * không tự nhiên được phát credit.
     *
     * Cấp PHẲNG theo root, KHÔNG nhân theo số chi nhánh: bỏ được cả lớp đồng bộ với
     * `centerCount` (nguồn lệch hoá đơn), và chuỗi lớn chạm trần sớm chính là tệp
     * nên mua add-on. Ghi đè theo từng root nằm ở `ai_addon_subscriptions`.
     */
    @Column(name = "ai_monthly_credits", nullable = false)
    @Builder.Default
    private Integer aiMonthlyCredits = 0;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // ──────────────── Domain helpers ────────────────

    /**
     * Sentinel cho max_students: trần HS tính ĐỘNG theo số partner đã mua
     * (partnerQuota×500 + extraStudentBlocks×500). Xem PlanQuotaValidator.
     * Tách khỏi -1 (unlimited) để Professional metered HS mà không bị coi vô hạn.
     */
    public static final int METERED_BY_PARTNER = -2;

    /** true neu cot limit = unlimited. CHỈ -1 (hoac null) — -2 là metered, KHÔNG vô hạn. */
    public static boolean isUnlimited(Integer limit) {
        return limit == null || limit == -1;
    }

    /** true neu max_students = metered (trần động theo partner + block HS mua thêm). */
    public static boolean isMeteredByPartner(Integer limit) {
        return limit != null && limit == METERED_BY_PARTNER;
    }
}
