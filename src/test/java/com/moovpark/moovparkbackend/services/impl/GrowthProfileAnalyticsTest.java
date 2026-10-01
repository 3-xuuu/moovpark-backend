package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateCriterion;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GrowthProfileAnalyticsTest {

    @Test
    void scoreBySkill_reusesSectionScoringAndAveragesSectionsWithSameSkill() {
        ReportTemplate template = ReportTemplate.builder()
                .sections(List.of(
                        section(11, "Logic A", "logic", criterion(101, "STARS")),
                        section(12, "Logic B", "logic", criterion(102, "CHECK"), criterion(103, "CHECK")),
                        section(13, "Free text", "communication", criterion(104, "TEXT")),
                        section(14, "Not mapped", null, criterion(105, "STARS"))))
                .build();

        var scores = GrowthProfileAnalytics.scoreBySkill(template, List.of(
                result(101, "4"),
                result(102, "1"),
                result(104, "Good explanation"),
                result(105, "5")));

        assertThat(scores).containsOnlyKeys("logic");
        assertThat(scores.get("logic")).isEqualTo(0.65);
    }

    @Test
    void trend_usesTenPointThresholdForTwoPointsAndRegressionForLongerSeries() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        assertThat(GrowthProfileAnalytics.trend(List.of(
                point(start, 0.50), point(start.plusMonths(1), 0.60))))
                .isEqualTo("UP");
        assertThat(GrowthProfileAnalytics.trend(List.of(
                point(start, 0.80), point(start.plusMonths(1), 0.69))))
                .isEqualTo("DOWN");
        assertThat(GrowthProfileAnalytics.trend(List.of(
                point(start, 0.50), point(start.plusMonths(1), 0.59))))
                .isEqualTo("STEADY");
        assertThat(GrowthProfileAnalytics.trend(List.of(
                point(start, 0.30), point(start.plusMonths(1), 0.80), point(start.plusMonths(2), 0.60))))
                .isEqualTo("UP");
    }

    private static ReportTemplateSection section(
            int id,
            String heading,
            String skillKey,
            ReportTemplateCriterion... criteria
    ) {
        return ReportTemplateSection.builder()
                .id(id)
                .heading(heading)
                .skillKey(skillKey)
                .criteria(List.of(criteria))
                .build();
    }

    private static ReportTemplateCriterion criterion(int id, String ratingType) {
        return ReportTemplateCriterion.builder()
                .id(id)
                .label("Criterion " + id)
                .ratingType(ratingType)
                .build();
    }

    private static ReportDetailInfo result(int criterionId, String value) {
        return new ReportDetailInfo(null, null, criterionId, null, "Criterion", value);
    }

    private static GrowthProfileAnalytics.Point point(LocalDate date, double score) {
        return new GrowthProfileAnalytics.Point(date, score, 1);
    }
}
