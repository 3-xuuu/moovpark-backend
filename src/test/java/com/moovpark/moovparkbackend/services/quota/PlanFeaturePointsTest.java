package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.models.PlanLimit;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Ví điểm tắt mặc định ở mọi gói — khác các cờ khác (V21 chỉ bật cho HYPER_LICENSING). */
class PlanFeaturePointsTest {

    @Test
    void pointsAreOffUnlessThePlanTurnsThemOn() {
        assertThat(PlanFeature.POINTS.allowedIn(PlanLimit.builder().build())).isFalse();
        assertThat(PlanFeature.POINTS.allowedIn(PlanLimit.builder().allowPoints(true).build())).isTrue();
    }
}
