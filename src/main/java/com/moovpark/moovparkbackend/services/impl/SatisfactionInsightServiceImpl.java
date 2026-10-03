package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.BranchReadiness;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.Readiness;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.services.SatisfactionInsightService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SatisfactionInsightServiceImpl implements SatisfactionInsightService {

    static final int MINIMUM_COMMENTS = 10;
    static final int MAX_PERIOD_DAYS = 366;

    private final ReviewRepository reviewRepository;
    private final PartnerRepository partnerRepository;

    @Override
    @Transactional(readOnly = true)
    public Readiness readiness(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId,
                               LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to == null ? LocalDate.now() : to;
        LocalDate effectiveFrom = from == null ? effectiveTo.minusDays(29) : from;
        validatePeriod(effectiveFrom, effectiveTo);
        Integer branchId = effectiveBranch(rootTenantId, callerBranchId, requestedBranchId);

        var rows = reviewRepository.satisfactionReadiness(
                rootTenantId, branchId, effectiveFrom.atStartOfDay(), effectiveTo.plusDays(1).atStartOfDay());
        Map<Integer, String> branchNames = partnerRepository.findAllById(
                        rows.stream().map(ReviewRepository.SatisfactionReadinessRow::getBranchId).distinct().toList())
                .stream().collect(Collectors.toMap(Partner::getId, Partner::getName));

        List<BranchReadiness> branches = rows.stream()
                .map(row -> new BranchReadiness(
                        row.getBranchId(), branchNames.get(row.getBranchId()), value(row.getTotalRatings()),
                        value(row.getCommentCount()), value(row.getLowRatingCount()), round(row.getAverageRating()),
                        value(row.getCommentCount()) >= MINIMUM_COMMENTS))
                .toList();
        long totalRatings = branches.stream().mapToLong(BranchReadiness::totalRatings).sum();
        long commentCount = branches.stream().mapToLong(BranchReadiness::commentCount).sum();
        long lowRatingCount = branches.stream().mapToLong(BranchReadiness::lowRatingCount).sum();
        long ratingSum = rows.stream().mapToLong(row -> value(row.getRatingSum())).sum();
        Double averageRating = totalRatings == 0 ? null : round(ratingSum / (double) totalRatings);

        List<String> gaps = new ArrayList<>();
        if (totalRatings == 0) gaps.add("NO_RATINGS");
        if (commentCount < MINIMUM_COMMENTS) gaps.add("INSUFFICIENT_COMMENTS");
        return new Readiness(effectiveFrom, effectiveTo, MINIMUM_COMMENTS, totalRatings, commentCount,
                lowRatingCount, averageRating, gaps.isEmpty(), List.copyOf(gaps), branches);
    }

    private void validatePeriod(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw new BusinessException("Satisfaction period start must not be after end.");
        if (from.plusDays(MAX_PERIOD_DAYS - 1L).isBefore(to)) {
            throw new BusinessException("Satisfaction period cannot exceed 366 days.");
        }
    }

    private Integer effectiveBranch(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId) {
        if (callerBranchId != null && requestedBranchId != null && !callerBranchId.equals(requestedBranchId)) {
            throw new ForbiddenException("The requested branch is outside your scope.");
        }
        if (callerBranchId == null && requestedBranchId != null
                && !partnerRepository.existsByIdAndParentId(requestedBranchId, rootTenantId)) {
            throw new ForbiddenException("The requested branch is outside your scope.");
        }
        return callerBranchId == null ? requestedBranchId : callerBranchId;
    }

    private long value(Number value) {
        return value == null ? 0L : value.longValue();
    }

    private Double round(Double value) {
        return value == null ? null : Math.round(value * 10.0) / 10.0;
    }
}
