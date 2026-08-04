package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobRoleKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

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
            /** NULL = không công bố số lượng cần tuyển. */
            Integer headcount,
            /** NULL = làm việc tại địa chỉ trung tâm. */
            String workAddress,
            Integer minYearsExp,
            String workingHours,
            LocalDate startsOn,
            String contactName,
            String contactPhone,
            /** NULL = không đặt hạn, tin sống tới khi tự đóng. */
            LocalDate expiresOn,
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
            Integer headcount,
            String workAddress,
            Integer minYearsExp,
            String workingHours,
            LocalDate startsOn,
            String contactName,
            String contactPhone,
            LocalDate expiresOn,
            String description,
            java.util.List<String> requirements,
            java.util.List<String> benefits
    ) {}
}
