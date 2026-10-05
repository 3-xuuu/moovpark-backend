package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.SatisfactionFeedbackClassificationRepository;
import com.moovpark.moovparkbackend.repositories.SatisfactionMonthlySummaryRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SatisfactionInsightServiceImplTest {

    @Mock ReviewRepository reviewRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock ClassRepository classRepository;
    @Mock SatisfactionFeedbackClassificationRepository classificationRepository;
    @Mock SatisfactionMonthlySummaryRepository monthlySummaryRepository;
    @Mock AiServiceClient aiServiceClient;
    SatisfactionInsightServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SatisfactionInsightServiceImpl(reviewRepository, partnerRepository, classRepository,
                classificationRepository, monthlySummaryRepository, aiServiceClient);
    }

    @Test
    void aggregatesBranchEvidenceAndUsesWeightedAverage() {
        LocalDate from = LocalDate.of(2026, 9, 1);
        LocalDate to = LocalDate.of(2026, 9, 30);
        var first = row(11, 10, 8, 2, 50, 5.0);
        var second = row(12, 2, 2, 1, 2, 1.0);
        when(reviewRepository.satisfactionReadiness(eq(1), eq(null),
                eq(from.atStartOfDay()), eq(to.plusDays(1).atStartOfDay())))
                .thenReturn(List.of(first, second));
        when(partnerRepository.findAllById(List.of(11, 12))).thenReturn(List.of(
                Partner.builder().id(11).name("North").build(),
                Partner.builder().id(12).name("South").build()));

        var result = service.readiness(1, null, null, from, to);

        assertThat(result.totalRatings()).isEqualTo(12);
        assertThat(result.commentCount()).isEqualTo(10);
        assertThat(result.lowRatingCount()).isEqualTo(3);
        assertThat(result.averageRating()).isEqualTo(4.3);
        assertThat(result.ready()).isTrue();
        assertThat(result.branches()).extracting("branchName").containsExactly("North", "South");
        assertThat(result.branches()).extracting("ready").containsExactly(false, false);
    }

    @Test
    void reportsExplicitGapsWhenNoUsableEvidenceExists() {
        LocalDate day = LocalDate.of(2026, 10, 3);
        when(reviewRepository.satisfactionReadiness(1, null, day.atStartOfDay(), day.plusDays(1).atStartOfDay()))
                .thenReturn(List.of());
        when(partnerRepository.findAllById(List.of())).thenReturn(List.of());

        var result = service.readiness(1, null, null, day, day);

        assertThat(result.ready()).isFalse();
        assertThat(result.averageRating()).isNull();
        assertThat(result.gaps()).containsExactly("NO_RATINGS", "INSUFFICIENT_COMMENTS");
    }

    @Test
    void rejectsForeignBranchAndInvalidPeriods() {
        when(partnerRepository.existsByIdAndParentId(99, 1)).thenReturn(false);

        assertThatThrownBy(() -> service.readiness(1, null, 99,
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.readiness(1, 11, 12,
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.readiness(1, null, null,
                LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 1)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.readiness(1, null, null,
                LocalDate.of(2025, 1, 1), LocalDate.of(2026, 1, 2)))
                .isInstanceOf(BusinessException.class);
    }

    private ReviewRepository.SatisfactionReadinessRow row(int branchId, long total, long comments,
                                                            long low, long sum, double average) {
        return new ReviewRepository.SatisfactionReadinessRow() {
            public Integer getBranchId() { return branchId; }
            public Long getTotalRatings() { return total; }
            public Long getCommentCount() { return comments; }
            public Long getLowRatingCount() { return low; }
            public Long getRatingSum() { return sum; }
            public Double getAverageRating() { return average; }
        };
    }
}
