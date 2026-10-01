package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.StudentGrowthProfile.RoadmapStep;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile.SkillInsight;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class StudentGrowthProfileResponses {
    private StudentGrowthProfileResponses() {}

    public record GrowthProfileDetail(
            Integer id,
            Integer studentId,
            Integer rootTenantId,
            Integer branchId,
            String status,
            String lang,
            String overview,
            List<SkillInsight> skillInsights,
            List<String> learningStyle,
            List<RoadmapStep> roadmap,
            List<String> parentTips,
            Map<String, Object> evidenceSnapshot,
            String model,
            Integer generatedByUserId,
            Integer approvedByUserId,
            LocalDateTime approvedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
