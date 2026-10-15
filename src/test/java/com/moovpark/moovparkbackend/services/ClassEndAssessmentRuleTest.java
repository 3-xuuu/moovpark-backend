package com.moovpark.moovparkbackend.services;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** L4: tiêu chí hoàn thành theo phiếu kỳ cuối và mức xếp loại. */
class ClassEndAssessmentRuleTest {

    private static ClassEndService.FinalReport report(String status, String... levels) {
        return new ClassEndService.FinalReport(status, List.of(levels), null);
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

    private static final String DEFINITION_WITH_PROMOTE = "{\"classifications\":[{\"code\":\"overall\",\"rules\":["
            + "{\"level\":\"excellent\",\"promote\":true},{\"level\":\"good\",\"promote\":true},{\"level\":\"weak\"}]}]}";
    private static final String DEFINITION_WITHOUT_PROMOTE = "{\"classifications\":[{\"code\":\"overall\",\"rules\":["
            + "{\"level\":\"good\"},{\"level\":\"weak\"}]}]}";

    @Test
    void promotionFollowsThePromoteFlagOfTheMatchedLevel() {
        String promoted = "{\"classifications\":{\"overall\":{\"level\":\"good\",\"promote\":true}}}";
        String notPromoted = "{\"classifications\":{\"overall\":{\"level\":\"weak\",\"promote\":false}}}";

        assertThat(ClassEndService.promoteOf(promoted, DEFINITION_WITH_PROMOTE)).isTrue();
        assertThat(ClassEndService.promoteOf(notPromoted, DEFINITION_WITH_PROMOTE)).isFalse();
    }

    @Test
    void aFrameworkThatNeverSetsPromoteGivesNoProposal() {
        String result = "{\"classifications\":{\"overall\":{\"level\":\"good\",\"promote\":false}}}";

        assertThat(ClassEndService.promoteOf(result, DEFINITION_WITHOUT_PROMOTE)).isNull();
    }

    @Test
    void missingOrBrokenInputGivesNoProposal() {
        assertThat(ClassEndService.promoteOf(null, DEFINITION_WITH_PROMOTE)).isNull();
        assertThat(ClassEndService.promoteOf("{\"classifications\":{}}", null)).isNull();
        assertThat(ClassEndService.promoteOf("{not json", DEFINITION_WITH_PROMOTE)).isNull();
        assertThat(ClassEndService.promoteOf("{\"classifications\":{}}", "{not json")).isNull();
    }

    @Test
    void aFrameworkResultWithNoClassificationAtAllIsNotPromotedWhenThePolicyUsesTheFlag() {
        assertThat(ClassEndService.promoteOf("{\"classifications\":{}}", DEFINITION_WITH_PROMOTE)).isFalse();
    }
}
