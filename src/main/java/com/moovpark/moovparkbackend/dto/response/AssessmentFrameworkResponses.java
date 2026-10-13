package com.moovpark.moovparkbackend.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.assessment.FrameworkValidator.Issue;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;

import java.time.LocalDateTime;
import java.util.List;

public final class AssessmentFrameworkResponses {

    private AssessmentFrameworkResponses() {}

    public record FrameworkSummary(Integer id, String lineageId, int version, FrameworkStatus status, String name,
                                   Integer courseId, String packKey, LocalDateTime publishedAt, LocalDateTime updatedAt) {}

    public record FrameworkDetail(Integer id, String lineageId, int version, FrameworkStatus status, String name,
                                  Integer courseId, String packKey, LocalDateTime publishedAt, LocalDateTime updatedAt,
                                  JsonNode definition) {}

    public record ValidationResult(boolean valid, List<Issue> issues) {}

    /** Bản xuất để chia sẻ / sao lưu; nhập lại bằng POST với cùng nội dung. */
    public record FrameworkExport(String name, int version, String packKey, JsonNode definition) {}
}
