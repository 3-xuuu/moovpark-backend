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
            @Min(value = -2, message = "maxStudents phải >= -2 (-2 = tính theo số trung tâm, -1 = không giới hạn)")
            Integer maxStudents,

            @Min(value = -1, message = "maxTeachers phải >= -1 (-1 = không giới hạn)")
            Integer maxTeachers,

            @Min(value = -1, message = "maxStaff phải >= -1 (-1 = không giới hạn)")
            Integer maxStaff,

            @Min(value = -1, message = "maxClasses phải >= -1 (-1 = không giới hạn)")
            Integer maxClasses,

            @Min(value = -1, message = "maxPrograms phải >= -1 (-1 = không giới hạn)")
            Integer maxPrograms,

            @Min(value = -1, message = "maxBankAccounts phải >= -1 (-1 = không giới hạn)")
            Integer maxBankAccounts,

            @Min(value = -1, message = "maxJobPosts phải >= -1 (-1 = không giới hạn)")
            Integer maxJobPosts,

            @Min(value = -1, message = "maxUrgentJobPosts phải >= -1 (-1 = không giới hạn)")
            Integer maxUrgentJobPosts,

            @Min(value = -1, message = "maxStorageMb phải >= -1 (-1 = không giới hạn)")
            Integer maxStorageMb,

            @Min(value = -1, message = "attachmentRetentionDays phải >= -1 (-1 = lưu vĩnh viễn)")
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
            Boolean allowPayroll
    ) {}
}
