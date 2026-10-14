package com.moovpark.moovparkbackend.services;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** L4: tiêu chí hoàn thành theo phiếu kỳ cuối và mức xếp loại. */
class ClassEndAssessmentRuleTest {

    private static ClassEndService.FinalReport report(String status, String... levels) {
        return new ClassEndService.FinalReport(status, List.of(levels));
    }

    @Test
    void nothingRequiredMeansAlwaysMet() {
        assertThat(ClassEndService.meetsAssessment(null, false, List.of())).isTrue();
        assertThat(ClassEndService.meetsAssessment(report("DRAFT"), false, List.of())).isTrue();
    }

    @Test
    void requiringAReportNeedsAnApprovedOne() {
        assertThat(ClassEndService.meetsAssessment(null, true, List.of())).isFalse();
        assertThat(ClassEndService.meetsAssessment(report("SUBMITTED"), true, List.of())).isFalse();
        assertThat(ClassEndService.meetsAssessment(report("RETURNED"), true, List.of())).isFalse();
        assertThat(ClassEndService.meetsAssessment(report("APPROVED"), true, List.of())).isTrue();
    }

    @Test
    void levelCodesImplyAReportAndMatchIgnoringCase() {
        assertThat(ClassEndService.meetsAssessment(null, false, List.of("good"))).isFalse();
        assertThat(ClassEndService.meetsAssessment(report("APPROVED", "ok"), false, List.of("good"))).isFalse();
        assertThat(ClassEndService.meetsAssessment(report("APPROVED", "ok", "Good"), false, List.of("GOOD", "excellent"))).isTrue();
        assertThat(ClassEndService.meetsAssessment(report("SUBMITTED", "good"), false, List.of("good"))).isFalse();
        assertThat(ClassEndService.meetsAssessment(report("APPROVED"), false, List.of("good"))).as("report without classifications").isFalse();
    }

    @Test
    void levelsAreReadFromTheFrameworkResultJson() {
        assertThat(ClassEndService.levelsOf("{\"items\":{},\"classifications\":{\"a\":{\"level\":\"good\"},\"b\":{\"level\":\"pass\"}}}"))
                .containsExactlyInAnyOrder("good", "pass");
        assertThat(ClassEndService.levelsOf(null)).isEmpty();
        assertThat(ClassEndService.levelsOf("")).isEmpty();
        assertThat(ClassEndService.levelsOf("{not json")).isEmpty();
        assertThat(ClassEndService.levelsOf("{\"items\":{}}")).isEmpty();
    }
}
