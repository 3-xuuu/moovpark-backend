package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.util.List;

/** Readiness and deterministic aggregates for satisfaction analysis. */
public final class SatisfactionInsightResponses {

    private SatisfactionInsightResponses() {}

    public record Readiness(
            LocalDate from,
            LocalDate to,
            int minimumComments,
            long totalRatings,
            long commentCount,
            long lowRatingCount,
            Double averageRating,
            boolean ready,
            List<String> gaps,
            List<BranchReadiness> branches
    ) {}

    public record BranchReadiness(
            Integer branchId,
            String branchName,
            long totalRatings,
            long commentCount,
            long lowRatingCount,
            Double averageRating,
            boolean ready
    ) {}

    public record Dashboard(LocalDate from, LocalDate to, long total, long positive, long neutral, long negative,
                            Double averageRating, List<TopicMetric> topics, List<BranchMetric> branches,
                            List<ClassMetric> classes, List<SourceMetric> sources, List<FeedbackExample> examples, MonthlySummary monthlySummary) {}
    public record TopicMetric(String topic, long count, long positive, long neutral, long negative) {}
    public record BranchMetric(Integer branchId, String branchName, long total, long negative, Double averageRating) {}
    public record ClassMetric(Integer classId, String className, long total, long negative, Double averageRating) {}
    public record SourceMetric(String source, long count) {}
    public record FeedbackExample(String id, Integer branchId, Integer rating, List<String> topics,
                                  String sentiment, String summary, LocalDate date) {}
    public record MonthlySummary(Integer id, LocalDate month, List<String> topPraises, List<String> recurringIssues,
                                 List<String> representativeSourceIds, String model) {}

    /**
     * Khảo sát cuối khóa trong kỳ (theo ngày gửi). responseRate = answered / sent, null khi chưa gửi.
     * Điểm trung bình chỉ tính trên khảo sát đã trả lời.
     */
    public record CourseSurveyStats(LocalDate from, LocalDate to, long sent, long answered, long pending, long expired,
                                    Double responseRate, Double averageOverall, Double averageTeacher,
                                    long continueYes, long continueMaybe, long continueNo) {}
}
