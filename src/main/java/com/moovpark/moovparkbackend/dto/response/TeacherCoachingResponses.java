package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.util.List;

public final class TeacherCoachingResponses {

    private TeacherCoachingResponses() {}

    public record MissingDataSummary(
            Integer teacherId,
            LocalDate month,
            int totalMissingStudents,
            List<MissingDataClass> classes
    ) {}

    public record MissingDataClass(
            Integer classId,
            String className,
            long activeStudentCount,
            long missingNoteCount
    ) {}

    public record Readiness(
            Integer teacherId,
            LocalDate month,
            LocalDate from,
            LocalDate to,
            int minimumReviews,
            int minimumCompletedClasses,
            boolean ready,
            List<String> gaps,
            Metrics metrics,
            List<Evidence> evidence
    ) {}

    public record Snapshot(
            Integer id,
            Integer teacherId,
            LocalDate month,
            Metrics metrics,
            List<Evidence> evidence,
            List<CoachingItem> strengths,
            List<CoachingItem> improvements,
            String toneNote,
            String model
    ) {}

    public record CoachingItem(String title, List<String> evidenceIds, String note, String action) {}

    public record Metrics(
            long reviewCount,
            Double averageRating,
            long completedClassCount,
            long completedSessionCount,
            Ratio attendanceRecordedOnTime,
            Ratio sessionNoteCoverage,
            Double averageReportSubmissionDays,
            Double averageAiDraftEditRate,
            Ratio assignmentFeedbackCoverage,
            MetricStatus studentRetentionNextCourse
    ) {}

    public record Ratio(long numerator, long denominator, Double ratio) {}

    public record MetricStatus(String status, String reason) {}

    public record Evidence(String id, String metric, String label, String direction, String value) {}
}
