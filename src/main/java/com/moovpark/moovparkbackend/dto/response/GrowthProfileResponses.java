package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.util.List;

public final class GrowthProfileResponses {

    private GrowthProfileResponses() {}

    public record GrowthProfileContext(
            Integer studentId,
            GrowthReadiness readiness,
            List<SkillSeries> skillSeries
    ) {}

    public record GrowthReadiness(
            boolean ready,
            boolean reportPathReady,
            boolean sessionNotePathReady,
            int approvedReportCount,
            int distinctReportDates,
            long sessionNoteCount,
            List<MissingEvidence> missingEvidence
    ) {}

    public record MissingEvidence(
            String code,
            long required,
            long actual
    ) {}

    public record SkillSeries(
            String skillKey,
            String skillName,
            String trend,
            List<SkillPoint> points
    ) {}

    public record SkillPoint(
            LocalDate date,
            double score,
            int reportCount
    ) {}
}
