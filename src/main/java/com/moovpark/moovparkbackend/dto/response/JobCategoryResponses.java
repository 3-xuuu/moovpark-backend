package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.StaffRole;

import java.util.Map;

public class JobCategoryResponses {

    /**
     * Dung chung cho public listing (talent.moovpark.com, form Staff/Teacher)
     * lan admin CRUD. Khong co field nhay cam — an toan public.
     */
    public record JobCategoryView(
            Integer id,
            String groupCode,
            String code,
            String slug,
            /** Da resolve theo ?lang= (fallback vi → name goc) — xem JobCategory.resolveName. */
            String name,
            JobCategoryTrack track,
            /** Goi y StaffRole luc tao Staff/hire — NULL neu track=TEACHER hoac khong role nao khop. */
            StaffRole defaultStaffRole,
            boolean needsSystemAccount,
            Integer sortOrder,
            boolean isActive
    ) {}

    /** Admin edit form — mang nguyen name_i18n (khong resolve theo 1 lang) de sua tung ngon ngu. */
    public record JobCategoryAdminView(
            Integer id,
            String groupCode,
            String code,
            String slug,
            String name,
            Map<String, String> nameI18n,
            JobCategoryTrack track,
            StaffRole defaultStaffRole,
            boolean needsSystemAccount,
            Integer sortOrder,
            boolean isActive
    ) {}
}
