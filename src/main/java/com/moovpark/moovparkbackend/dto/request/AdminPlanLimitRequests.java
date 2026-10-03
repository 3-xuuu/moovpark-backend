package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Min;

/**
 * Request DTOs cho Admin Plan-Limit module (CRUD capability quota theo goi).
 *
 * WHY tach file rieng (khong gop vao AdminPricingRequests)?
 * -> Pricing = tien bac (gia, promo); plan-limits = nang luc (so HS/GV, feature
 *    toggle). 2 domain config khac nhau du cung SYSTEM_ADMIN. Tach giup dev doc
 *    biet ngay scope, va Swagger nhom endpoint dung cho.
 */
public class AdminPlanLimitRequests {

    /**
     * Cap nhat quota + feature toggle cua 1 goi.
     *
     * WHY tat ca field nullable (Integer/Boolean, khong phai int/boolean)?
     * -> PATCH semantics: chi update field client gui (null = giu nguyen). Tranh
     *    vo tinh reset cot admin khong dong toi khi UI chi sua 1 o.
     *
     * WHY @Min(-1) cho cac cot max?
     * -> Quy uoc mien: -1 = unlimited, 0 = chan, >0 = tran. Gia tri < -1 vo nghia
     *    → reject som tai bean validation, khong de lot xuong DB.
     */
    public record UpdatePlanLimitRequest(
            @Min(value = -2, message = "maxStudents must be >= -2 (-2 = based on number of centers, -1 = unlimited)")
            Integer maxStudents,

            @Min(value = -1, message = "maxTeachers must be >= -1 (-1 = unlimited)")
            Integer maxTeachers,

            @Min(value = -1, message = "maxStaff must be >= -1 (-1 = unlimited)")
            Integer maxStaff,

            @Min(value = -1, message = "maxClasses must be >= -1 (-1 = unlimited)")
            Integer maxClasses,

            @Min(value = -1, message = "maxPrograms must be >= -1 (-1 = unlimited)")
            Integer maxPrograms,

            @Min(value = -1, message = "maxBankAccounts must be >= -1 (-1 = unlimited)")
            Integer maxBankAccounts,

            @Min(value = -1, message = "maxJobPosts must be >= -1 (-1 = unlimited)")
            Integer maxJobPosts,

            @Min(value = -1, message = "maxUrgentJobPosts must be >= -1 (-1 = unlimited)")
            Integer maxUrgentJobPosts,

            @Min(value = -1, message = "maxStorageMb must be >= -1 (-1 = unlimited)")
            Integer maxStorageMb,

            @Min(value = -1, message = "attachmentRetentionDays must be >= -1 (-1 = keep forever)")
            Integer attachmentRetentionDays,

            Boolean allowMoovpass,
            Boolean allowEvents,
            Boolean allowRecruitment,
            Boolean allowBanners,
            Boolean allowNotifications,
            Boolean allowCertificates,
            Boolean allowTenantAcademy,
            Boolean allowAdvancedReports,
            Boolean allowLiveSessions,
            Boolean allowCustomDomain,
            Boolean allowAffiliate,
            Boolean allowPayroll,
            Boolean allowPoints
    ) {}
}
