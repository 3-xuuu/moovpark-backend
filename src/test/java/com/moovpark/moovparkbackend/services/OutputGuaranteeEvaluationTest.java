package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.dto.response.ClassEndResponses.StudentEndRow;
import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** L4: điều kiện của cam kết đầu ra đo từ chuyên cần, bài tập đã nộp và mức xếp loại phiếu kỳ cuối. */
class OutputGuaranteeEvaluationTest {

    private static StudentEndRow row(Double attendancePct, String reportStatus, String level) {
        return new StudentEndRow(1, "Student", 8, 0, 10, attendancePct, true, CompletionResult.COMPLETED,
                CompletionResult.COMPLETED, null, false, reportStatus, level, true, null, 80, false, List.of());
    }

    private static OutputGuaranteeService.Terms terms(int attendance, int homework, List<String> codes) {
        return new OutputGuaranteeService.Terms(true, attendance, homework, codes, 3, 180);
    }

    private static List<String> failed(JsonNode conditions) {
        List<String> out = new java.util.ArrayList<>();
        conditions.path("failed").forEach(n -> out.add(n.asText()));
        return out;
    }

    @Test
    void attendanceBelowTheThresholdIsTheOnlyFailureWhenNothingElseIsRequired() {
        JsonNode conditions = OutputGuaranteeService.evaluate(terms(85, 0, List.of()), row(80.0, null, null), null);

        assertThat(failed(conditions)).containsExactly("ATTENDANCE");
        assertThat(conditions.path("attendancePct").asDouble()).isEqualTo(80.0);
        assertThat(conditions.path("minAttendancePct").asInt()).isEqualTo(85);
        assertThat(conditions.has("minHomeworkPct")).isFalse();
    }

    @Test
    void everyConditionMetMeansNoFailure() {
        JsonNode conditions = OutputGuaranteeService.evaluate(terms(85, 80, List.of("GOOD")), row(90.0, "APPROVED", "good"), 85.0);

        assertThat(failed(conditions)).isEmpty();
        assertThat(conditions.path("homeworkPct").asDouble()).isEqualTo(85.0);
        assertThat(conditions.path("classificationLevel").asText()).isEqualTo("good");
        assertThat(conditions.path("retakeValidDays").asInt()).isEqualTo(180);
    }

    @Test
    void homeworkBelowTheThresholdFails_butUnmeasurableHomeworkDoesNot() {
        assertThat(failed(OutputGuaranteeService.evaluate(terms(0, 80, List.of()), row(100.0, null, null), 60.0)))
                .containsExactly("HOMEWORK");
        assertThat(failed(OutputGuaranteeService.evaluate(terms(0, 80, List.of()), row(100.0, null, null), null))).isEmpty();
    }

    @Test
    void aRequiredClassificationNeedsAnApprovedReportWithAMatchingLevel() {
        var t = terms(0, 0, List.of("pass"));

        assertThat(failed(OutputGuaranteeService.evaluate(t, row(100.0, "APPROVED", "PASS"), null))).isEmpty();
        assertThat(failed(OutputGuaranteeService.evaluate(t, row(100.0, "SUBMITTED", "pass"), null))).containsExactly("CLASSIFICATION");
        assertThat(failed(OutputGuaranteeService.evaluate(t, row(100.0, "APPROVED", "fail"), null))).containsExactly("CLASSIFICATION");
        assertThat(failed(OutputGuaranteeService.evaluate(t, row(100.0, null, null), null))).containsExactly("CLASSIFICATION");
    }

    @Test
    void severalFailuresAreAllListed() {
        JsonNode conditions = OutputGuaranteeService.evaluate(terms(85, 80, List.of("pass")), row(70.0, "APPROVED", "fail"), 10.0);

        assertThat(failed(conditions)).containsExactly("ATTENDANCE", "HOMEWORK", "CLASSIFICATION");
    }

    @Test
    void aClassWithNoSessionsHeldCannotFailAttendance() {
        assertThat(failed(OutputGuaranteeService.evaluate(terms(85, 0, List.of()), row(null, null, null), null))).isEmpty();
    }
}
