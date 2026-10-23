package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.JobApplicationSummary;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;

import java.util.List;
import java.util.Map;

public class ApplicantSearchResponses {

    public record ApplicantRow(Integer jobPostId, String jobTitle, JobApplicationSummary application) {}

    public record ApplicantSearchResult(
            List<ApplicantRow> content,
            long totalElements,
            int totalPages,
            int page,
            int size,
            /** Số hồ sơ theo trạng thái, cùng bộ lọc nhưng bỏ qua lọc trạng thái — cho các tab đếm. */
            Map<ApplicationStage, Long> stageCounts,
            /** true = vượt trần quét, chỉ xét các hồ sơ mới nhất; nên thu hẹp bộ lọc. */
            boolean truncated
    ) {}
}
