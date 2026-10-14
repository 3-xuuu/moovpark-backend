package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.RenewalPlanResponses.SurveySummary;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** B16: khi nào bảng theo dõi tái tục đánh dấu "cần gọi lại". */
class RenewalCallbackRuleTest {

    private static SurveySummary answered(String intent) {
        return new SurveySummary("ANSWERED", intent);
    }

    @Test
    void willingParentWithNothingDecidedNeedsACallback() {
        assertThat(RenewalPlanningService.needsCallback(answered("YES"), "NONE")).isTrue();
        assertThat(RenewalPlanningService.needsCallback(answered("MAYBE"), "NONE")).isTrue();
        assertThat(RenewalPlanningService.needsCallback(answered("MAYBE"), "CONSIDERING")).isTrue();
    }

    @Test
    void callbackClosesWhenStaffActedOrParentDecided() {
        assertThat(RenewalPlanningService.needsCallback(answered("YES"), "OFFERED")).isFalse();
        assertThat(RenewalPlanningService.needsCallback(answered("YES"), "CONTINUING")).isFalse();
        assertThat(RenewalPlanningService.needsCallback(answered("MAYBE"), "NOT_CONTINUING")).isFalse();
    }

    @Test
    void noAnswerOrNoMeansNoCallback() {
        assertThat(RenewalPlanningService.needsCallback(null, "NONE")).isFalse();
        assertThat(RenewalPlanningService.needsCallback(new SurveySummary("PENDING", null), "NONE")).isFalse();
        assertThat(RenewalPlanningService.needsCallback(new SurveySummary("EXPIRED", null), "NONE")).isFalse();
        assertThat(RenewalPlanningService.needsCallback(answered("NO"), "NONE")).isFalse();
    }
}
