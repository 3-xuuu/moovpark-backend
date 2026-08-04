package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Request DTOs cho JobPost (center/complex đăng tin tuyển dụng).
 */
public class JobPostRequests {

    public record CreateJobPostRequest(
            /** job_categories.id — taxonomy 5 khối, xem V20260804_01. */
            @NotNull Integer jobCategoryId,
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
            java.util.List<String> benefits,
            /** "Hot / Việc làm gấp" — null ở Update = KHÔNG đổi (PATCH semantics). */
            Boolean urgent
    ) {}

    public record UpdateJobPostRequest(
            Integer jobCategoryId,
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
            java.util.List<String> benefits,
            /** "Hot / Việc làm gấp" — null = KHÔNG đổi (PATCH semantics). */
            Boolean urgent
    ) {}
}
