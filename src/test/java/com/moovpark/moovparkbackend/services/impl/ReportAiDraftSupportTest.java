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

    @Test
    void nameMasker_replacesChildAndClassmateNamesBeforeLlm() {
        var m = ReportAiDraftSupport.NameMasker.of("Nguyễn Ngọc Mai", List.of("Trần Gia Bin", "Lê Minh"));

        assertThat(m.apply("Ngọc Mai hôm nay giúp bạn Bin xếp đồ, Mai rất vui"))
                .isEqualTo("{{child}} hôm nay giúp bạn [classmate] xếp đồ, {{child}} rất vui");
        // Comment kỳ trước là bản đã điền họ tên đầy đủ (không phân biệt hoa thường với tên nhiều từ).
        assertThat(m.apply("NGUYỄN NGỌC MAI đã tiến bộ rõ.")).isEqualTo("{{child}} đã tiến bộ rõ.");
        assertThat(m.apply("Gia  Bin và Minh")).isEqualTo("[classmate] và [classmate]");
        // Tên 1 từ phân biệt hoa thường: từ thông dụng không bị che.
        assertThat(m.apply("minh bạch, mai sau, an toàn")).isEqualTo("minh bạch, mai sau, an toàn");
        // Không che giữa từ.
        assertThat(m.apply("Maison Binh")).isEqualTo("Maison Binh");
        assertThat(m.apply((String) null)).isNull();
    }

    @Test
    void nameMasker_childWinsWhenClassmateSharesGivenName() {
        var m = ReportAiDraftSupport.NameMasker.of("Lê An", List.of("Phạm An", "John Smith"));

        assertThat(m.apply("An làm tốt, Phạm An cũng vậy; John và Smith")).isEqualTo("{{child}} làm tốt, [classmate] cũng vậy; [classmate] và [classmate]");
        assertThat(ReportAiDraftSupport.NameMasker.of(null, null).apply("Không có tên")).isEqualTo("Không có tên");
    }
}
