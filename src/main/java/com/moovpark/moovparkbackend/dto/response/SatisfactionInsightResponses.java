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
}
