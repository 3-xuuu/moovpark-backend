package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobRoleKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTOs cho JobPost (center/complex đăng tin tuyển dụng).
 */
public class JobPostRequests {

    public record CreateJobPostRequest(
            @NotNull JobRoleKind roleKind,
            /** Bắt buộc khi roleKind = OTHER — tên nhóm vai trò tự do. */
            String roleOther,
            @NotBlank String title,
            @NotNull EmploymentType employmentType,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            @NotBlank String country,
            String province,
            String description,
            /** Mỗi phần tử = 1 dòng yêu cầu — service join bằng "\n" khi lưu. */
            java.util.List<String> requirements,
            java.util.List<String> benefits
    ) {}

    public record UpdateJobPostRequest(
            JobRoleKind roleKind,
            String roleOther,
            String title,
            EmploymentType employmentType,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            String description,
            java.util.List<String> requirements,
            java.util.List<String> benefits
    ) {}
}
