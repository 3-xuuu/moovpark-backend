package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.SkillSeries;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile.SkillInsight;

import java.time.LocalDateTime;
import java.util.List;

/** Parent-safe projection. Deliberately excludes raw evidence, model, tokens and staff IDs. */
public final class ParentGrowthProfileResponses {
    private ParentGrowthProfileResponses() {}

    public record ParentGrowthProfile(
            Integer id,
            Integer studentId,
            String studentName,
            String centerName,
            String lang,
            String overview,
            List<SkillInsight> skillInsights,
            List<String> learningStyle,
            List<ParentRoadmapStep> roadmap,
            List<String> parentTips,
            List<SkillSeries> skillSeries,
            LocalDateTime approvedAt,
            LocalDateTime createdAt
    ) {}

    public record ParentRoadmapStep(
            String horizon,
            String goal,
            List<String> inClass,
            List<String> atHome,
            SuggestedCourse suggestedCourse
    ) {}

    public record SuggestedCourse(
            Integer id,
            String title,
            String level,
            boolean consultationRequested
    ) {}

    public record ConsultationResult(
            Integer requestId,
            Integer courseId,
            boolean alreadyRequested,
            LocalDateTime requestedAt
    ) {}
}
