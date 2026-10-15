package com.moovpark.moovparkbackend.assessment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Entry;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Input;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Output;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Radar, trung bình lớp và xếp hạng chuẩn hoá 0–1 (HOC_BA luật 11). */
class FrameworkRadarTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final AssessmentEngine engine = new AssessmentEngine();

    private static final String FRAMEWORK = """
            {"scales":[
               {"code":"ten","kind":"NUMERIC","direction":"HIGHER_IS_BETTER","min":0,"max":10},
               {"code":"de","kind":"NUMERIC","direction":"LOWER_IS_BETTER","min":1,"max":6}],
             "items":[
               {"code":"speaking","name":{"en":"Speaking"},"type":"GRADED","scale":"ten","showInRadar":true},
               {"code":"writing","name":{"en":"Writing"},"type":"GRADED","scale":"ten","showInRadar":true},
               {"code":"note","name":{"en":"Note"},"type":"COMMENT"},
               {"code":"german","name":{"en":"German grade"},"type":"GRADED","scale":"de"}]}""";

    private static Definition definition(String json) {
        try {
            return JSON.readValue(json, Definition.class);
        } catch (Exception ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    private Output scores(Definition def, String speaking, String writing) {
        return engine.compute(def, Input.of(List.of(
                Entry.score("speaking", new BigDecimal(speaking)), Entry.score("writing", new BigDecimal(writing)))));
    }

    @Test
    @DisplayName("Trục radar là các mục gốc đánh dấu showInRadar; không đánh dấu mục nào thì lấy mọi mục gốc có thang")
    void axisItemsFollowTheRadarFlag() {
        Definition flagged = definition(FRAMEWORK);
        assertThat(FrameworkRadar.axisItems(flagged)).extracting(FrameworkDefinition.Item::code)
                .containsExactly("speaking", "writing");

        Definition unflagged = definition(FRAMEWORK.replace(",\"showInRadar\":true", ""));
        assertThat(FrameworkRadar.axisItems(unflagged)).extracting(FrameworkDefinition.Item::code)
                .containsExactly("speaking", "writing", "german");
    }

    @Test
    @DisplayName("Điểm 0–1 theo thang; thang ngược đảo chiều để 1 luôn là tốt nhất")
    void valuesAreNormalizedAndReversedForLowerIsBetter() {
        Definition def = definition(FRAMEWORK.replace(",\"showInRadar\":true", ""));
        Output out = engine.compute(def, Input.of(List.of(
                Entry.score("speaking", new BigDecimal("8")), Entry.score("writing", new BigDecimal("5")),
                Entry.score("german", new BigDecimal("1")))));

        var axes = FrameworkRadar.axes(def, out, null, null);

        assertThat(axes).extracting(FrameworkRadar.Axis::code).containsExactly("speaking", "writing", "german");
        assertThat(axes.get(0).value()).isEqualTo(0.8);
        assertThat(axes.get(1).value()).isEqualTo(0.5);
        assertThat(axes.get(2).value()).as("1 is the best German grade").isEqualTo(1.0);
        assertThat(FrameworkRadar.overall(def, out)).isEqualTo(0.77);
    }

    @Test
    @DisplayName("Radar mang theo kỳ trước và trung bình lớp; trục chưa chấm bị bỏ")
    void axesCarryPreviousAndClassAverage() {
        Definition def = definition(FRAMEWORK);
        Output current = scores(def, "9", "6");
        Output previous = scores(def, "7", "6");

        var axes = FrameworkRadar.axes(def, current, previous, Map.of("speaking", 0.75));

        assertThat(axes).hasSize(2);
        assertThat(axes.get(0).value()).isEqualTo(0.9);
        assertThat(axes.get(0).previous()).isEqualTo(0.7);
        assertThat(axes.get(0).classAverage()).isEqualTo(0.75);
        assertThat(axes.get(1).classAverage()).isNull();

        Output onlySpeaking = engine.compute(def, Input.of(List.of(Entry.score("speaking", new BigDecimal("4")))));
        assertThat(FrameworkRadar.axes(def, onlySpeaking, null, null)).extracting(FrameworkRadar.Axis::code).containsExactly("speaking");
    }

    @Test
    @DisplayName("Trung bình lớp: điểm thô mỗi mục và 0–1 mỗi trục; hạng đồng điểm là đồng hạng")
    void aggregateAndRank() {
        Definition def = definition(FRAMEWORK);
        Output a = scores(def, "10", "8");   // overall 0,9
        Output b = scores(def, "6", "6");    // overall 0,6
        Output c = scores(def, "6", "6");    // overall 0,6

        var aggregate = FrameworkRadar.aggregate(def, List.of(a, b, c));

        assertThat(aggregate.size()).isEqualTo(3);
        assertThat(aggregate.rawAverage().get("speaking")).isEqualByComparingTo("7.33");
        assertThat(aggregate.normalizedAverage().get("writing")).isEqualTo(0.67);
        assertThat(aggregate.overalls()).containsExactly(0.9, 0.6, 0.6);
        assertThat(FrameworkRadar.rank(aggregate, 0.9)).isEqualTo(1);
        assertThat(FrameworkRadar.rank(aggregate, 0.6)).as("tie shares the rank").isEqualTo(2);
        assertThat(FrameworkRadar.rank(aggregate, null)).isNull();
    }
}
