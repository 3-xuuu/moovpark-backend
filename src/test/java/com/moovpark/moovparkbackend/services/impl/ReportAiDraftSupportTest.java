package com.moovpark.moovparkbackend.services.impl;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReportAiDraftSupportTest {

    @Test
    void sectionScores_countsUncheckedCheckboxesAsZero() {
        var rows = List.of(
                new ReportAiDraftSupport.CriterionRow("Tennis", "Grip", "CHECK", "1", 1),
                new ReportAiDraftSupport.CriterionRow("Tennis", "Control", "CHECK", null, 1),
                new ReportAiDraftSupport.CriterionRow("Tennis", "Volley", "CHECK", null, 1),
                new ReportAiDraftSupport.CriterionRow("Tennis", "Balance", "CHECK", null, 1)
        );

        assertThat(ReportAiDraftSupport.sectionScores(rows))
                .containsExactly(new ReportAiDraftSupport.SectionScore("Tennis", 0.25));
    }

    @Test
    void sectionScores_stillIgnoresUnratedScales() {
        var rows = List.of(
                new ReportAiDraftSupport.CriterionRow("Communication", "Speaking", "SCALE_1_5", "4", 5),
                new ReportAiDraftSupport.CriterionRow("Communication", "Listening", "SCALE_1_5", null, 5)
        );

        assertThat(ReportAiDraftSupport.sectionScores(rows))
                .containsExactly(new ReportAiDraftSupport.SectionScore("Communication", 0.8));
    }
}
