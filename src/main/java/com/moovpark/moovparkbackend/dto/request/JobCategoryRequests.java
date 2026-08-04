package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public class JobCategoryRequests {

    public record CreateJobCategoryRequest(
            @NotBlank String groupCode,
            @NotBlank String code,
            @NotBlank String slug,
            @NotBlank String name,
            /** {"vi":"...","en":"...",...} — thieu key nao thi resolveName() fallback vi rồi name goc. */
            Map<String, String> nameI18n,
            @NotNull JobCategoryTrack track,
            StaffRole defaultStaffRole,
            Boolean needsSystemAccount,
            Integer sortOrder
    ) {}

    public record UpdateJobCategoryRequest(
            String groupCode,
            String name,
            Map<String, String> nameI18n,
            JobCategoryTrack track,
            StaffRole defaultStaffRole,
            Boolean needsSystemAccount,
            Integer sortOrder,
            Boolean isActive
            // code/slug KHONG doi duoc sau khi tao — la khoa on dinh cho URL facet SEO
            // (/viec-lam/nganh/{slug}) + JobPost/Staff/Teacher da tro toi qua id, doi
            // slug se vo link cu da index tren Google.
    ) {}
}
