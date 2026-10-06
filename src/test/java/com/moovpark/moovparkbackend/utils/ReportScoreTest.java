package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ReportScoreTest {

    private static ReportDetailInfo v(int criterionId, String value) {
        return new ReportDetailInfo(null, null, criterionId, null, null, value);
    }

    @Test
    void averagesRatedCriteria() {
        Map<Integer, String> types = Map.of(1, "STARS", 2, "SCALE_1_5", 3, "CHECK", 4, "TEXT");
        assertEquals(100, ReportScore.percent(types, List.of(v(1, "5"), v(2, "5"), v(3, "1"), v(4, "Tốt"))));
        // Ô CHECK không tick = 0: (0.8 + 0.8 + 0) / 3.
        assertEquals(53, ReportScore.percent(types, List.of(v(1, "4"), v(2, "4"))));
    }

    @Test
    void skipsUnratedStarsAndBadValues() {
        Map<Integer, String> types = Map.of(1, "STARS", 2, "STARS");
        assertEquals(60, ReportScore.percent(types, List.of(v(1, "3"))));
        assertEquals(60, ReportScore.percent(types, List.of(v(1, "3"), v(2, "abc"))));
    }

    @Test
    void nullWhenNothingToScore() {
        assertNull(ReportScore.percent(Map.of(), List.of()));
        assertNull(ReportScore.percent(Map.of(1, "TEXT"), List.of(v(1, "Tốt"))));
        assertNull(ReportScore.percent(Map.of(1, "STARS"), null));
    }
}
