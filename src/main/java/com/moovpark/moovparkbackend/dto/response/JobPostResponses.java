package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.JobRoleKind;

import java.time.LocalDateTime;
import java.util.List;

public class JobPostResponses {

    /** Admin listing (/api/partner/job-posts) — center xem tin của mình, mọi status. */
    public record JobPostSummary(
            Integer id,
            String title,
            String slug,
            JobRoleKind roleKind,
            String roleOther,
            EmploymentType employmentType,
            JobPostStatus status,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            long applicationCount,
            Integer viewCount,
            LocalDateTime publishedAt,
            LocalDateTime createdAt
    ) {}

    public record JobPostDetail(
            Integer id,
            JobRoleKind roleKind,
            String roleOther,
            String title,
            String slug,
            EmploymentType employmentType,
            JobPostStatus status,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            String description,
            List<String> requirements,
            List<String> benefits,
            long applicationCount,
            Integer viewCount,
            LocalDateTime publishedAt,
            LocalDateTime createdAt
    ) {}

    /** Public listing (talent.moovpark.com/jobs) — chỉ PUBLISHED, không lộ số liệu nội bộ. */
    public record PublicJobSummary(
            String slug,
            String title,
            String centerName,
            JobRoleKind roleKind,
            String roleOther,
            EmploymentType employmentType,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            LocalDateTime publishedAt
    ) {}

    public record PublicJobDetail(
            String slug,
            String title,
            String centerName,
            JobRoleKind roleKind,
            String roleOther,
            EmploymentType employmentType,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            String description,
            List<String> requirements,
            List<String> benefits,
            LocalDateTime publishedAt
    ) {}
}
