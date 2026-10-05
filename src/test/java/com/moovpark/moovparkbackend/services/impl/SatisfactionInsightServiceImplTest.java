package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.SatisfactionFeedbackClassification;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSentiment;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSourceType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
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
    @Mock ClassScheduleRepository classScheduleRepository;
    @Mock SatisfactionFeedbackClassificationRepository classificationRepository;
    @Mock SatisfactionMonthlySummaryRepository monthlySummaryRepository;
    @Mock AiServiceClient aiServiceClient;
    SatisfactionInsightServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SatisfactionInsightServiceImpl(reviewRepository, partnerRepository, classRepository,
                classScheduleRepository, classificationRepository, monthlySummaryRepository, aiServiceClient);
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

    @Test
    void mapsSessionFeedbackIntoItsClassMetric() {
        LocalDate from = LocalDate.of(2026, 9, 1);
        LocalDate to = LocalDate.of(2026, 10, 1);
        var direct = classified("1", "CLASS", 7, 5, SatisfactionSentiment.POSITIVE);
        var session = classified("2", "SESSION", 70, 1, SatisfactionSentiment.NEGATIVE);
        when(classificationRepository
                .findByRootTenantIdAndStatusAndFeedbackAtGreaterThanEqualAndFeedbackAtLessThanOrderByFeedbackAtAsc(
                        1, "CLASSIFIED", from.atStartOfDay(), to.plusDays(1).atStartOfDay()))
                .thenReturn(List.of(direct, session));
        when(partnerRepository.findAllById(List.of(11)))
                .thenReturn(List.of(Partner.builder().id(11).name("North").build()));
        when(classScheduleRepository.findAllById(List.of(70)))
                .thenReturn(List.of(ClassSchedule.builder().id(70).classId(7).build()));
        when(classRepository.findAllById(java.util.Set.of(7)))
                .thenReturn(List.of(ClassEntity.builder().id(7).className("Robotics").build()));

        var result = service.dashboard(1, null, null, from, to);

        assertThat(result.classes()).hasSize(1);
        assertThat(result.classes().get(0).classId()).isEqualTo(7);
        assertThat(result.classes().get(0).className()).isEqualTo("Robotics");
        assertThat(result.classes().get(0).total()).isEqualTo(2);
        assertThat(result.classes().get(0).negative()).isEqualTo(1);
        assertThat(result.classes().get(0).averageRating()).isEqualTo(3.0);
    }

    private SatisfactionFeedbackClassification classified(String sourceId, String targetType, int targetId,
                                                            int rating, SatisfactionSentiment sentiment) {
        return SatisfactionFeedbackClassification.builder()
                .rootTenantId(1).branchId(11).sourceType(SatisfactionSourceType.REVIEW).sourceId(sourceId)
                .rating(rating).targetType(targetType).targetId(targetId)
                .feedbackAt(LocalDateTime.of(2026, 9, 15, 8, 0))
                .topics(List.of("TEACHER")).sentiment(sentiment).summary("Summary")
                .status("CLASSIFIED").build();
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
