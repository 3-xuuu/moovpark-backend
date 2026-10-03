package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ChurnRiskSnapshotResponses {

    private ChurnRiskSnapshotResponses() {}

    public record SignalEvidence(
            String code,
            int points,
            double currentValue,
            Double baselineValue,
            long occurrences,
            LocalDate evidenceDate
    ) {}

    public record SnapshotDetail(
            Integer id,
            Integer studentId,
            String studentName,
            Integer branchId,
            String branchName,
            LocalDate assessmentWeek,
            LocalDate assessedAt,
            int score,
            String level,
            List<SignalEvidence> signals,
            String reason,
            List<String> evidenceCodes,
            List<String> approach,
            String messageDraft,
            String status,
            String handlingNote,
            Integer handledByUserId,
            LocalDateTime handledAt,
            LocalDateTime contactedAt,
            Boolean retainedAfter60Days,
            LocalDateTime outcomeEvaluatedAt,
            String model,
            Integer promptTokens,
            Integer completionTokens,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record BranchOption(Integer id, String name) {}

    public record OutcomeCohort(long evaluated, long retained, double retentionRatePercent) {}

    public record OutcomeSummary(
            OutcomeCohort contacted,
            OutcomeCohort notContacted,
            long pendingEvaluation
    ) {}

    public record DashboardSummary(
            long totalSnapshots,
            long openCount,
            long highOpenCount,
            long contactedCount,
            long resolvedCount,
            List<BranchOption> branches,
            OutcomeSummary outcome60Days
    ) {}

    public record BatchResult(
            int assessedStudents,
            int flaggedStudents,
            int createdSnapshots,
            int skippedDuplicates,
            int failedStudents
    ) {
        public BatchResult plus(BatchResult other) {
            return new BatchResult(
                    assessedStudents + other.assessedStudents,
                    flaggedStudents + other.flaggedStudents,
                    createdSnapshots + other.createdSnapshots,
                    skippedDuplicates + other.skippedDuplicates,
                    failedStudents + other.failedStudents);
        }
    }
}
