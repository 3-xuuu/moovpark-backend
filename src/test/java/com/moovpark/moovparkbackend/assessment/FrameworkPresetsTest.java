package com.moovpark.moovparkbackend.assessment;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Entry;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Input;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Output;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Các khung mẫu của màn cấu hình web admin (src/test/resources/framework-presets, xuất từ framework-presets.ts): phải hợp lệ và
 * tính ra kết quả đúng — trung tâm bắt đầu từ chúng nên một mẫu sai là lỗi của sản phẩm.
 */
class FrameworkPresetsTest {

    private static final ObjectMapper JSON = new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    private final AssessmentEngine engine = new AssessmentEngine();

    private static Definition preset(String key) throws Exception {
        try (InputStream in = FrameworkPresetsTest.class.getResourceAsStream("/framework-presets/" + key + ".json")) {
            return JSON.readValue(in, Definition.class);
        }
    }

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    @Test
    @DisplayName("Mọi khung mẫu (trừ khung trống) qua kiểm khung không lỗi; khung trống bị báo thiếu mục")
    void presetsAreValid() throws Exception {
        for (String key : List.of("ten", "letters", "ielts")) {
            assertThat(FrameworkValidator.validate(preset(key))).as(key).isEmpty();
        }
        assertThat(FrameworkValidator.validate(preset("blank"))).extracting(FrameworkValidator.Issue::code).contains("NO_ITEMS");
    }

    @Test
    @DisplayName("Khung thang 10: điểm trung bình làm tròn 1 chữ số, xếp loại Giỏi / Đạt, thái độ là mức")
    void tenPreset() throws Exception {
        Definition def = preset("ten");
        Output out = engine.compute(def, Input.of(List.of(
                Entry.score("listening", n("8")), Entry.score("speaking", n("7.5")), Entry.score("reading", n("9")),
                Entry.score("writing", n("8.5")), Entry.level("attitude", "good"))));

        assertThat(out.items().get("overall").score()).isEqualByComparingTo("8.3");
        assertThat(out.classifications().get("standing").level()).isEqualTo("excellent");
        assertThat(out.items().get("attitude").level()).isEqualTo("good");

        Output weak = engine.compute(def, Input.of(List.of(
                Entry.score("listening", n("5")), Entry.score("speaking", n("5")), Entry.score("reading", n("5")), Entry.score("writing", n("5")))));
        assertThat(weak.classifications().get("standing").level()).isEqualTo("pass");
        assertThat(weak.classifications().get("standing").promote()).isTrue();
        assertThat(weak.items().get("attitude").status()).as("không bắt buộc").isEqualTo(AssessmentEngine.Status.NOT_APPLICABLE);
    }

    @Test
    @DisplayName("Khung điểm chữ: GPA theo tín chỉ, môn rút (W) không tính, danh hiệu theo GPA")
    void lettersPreset() throws Exception {
        Output out = engine.compute(preset("letters"), Input.of(List.of(
                Entry.level("english", "A"), Entry.level("math", "B"), Entry.level("science", "W"))));

        assertThat(out.items().get("gpa").score()).as("(4×3 + 3×3) / 6").isEqualByComparingTo("3.5");
        assertThat(out.classifications().get("honors").level()).isEqualTo("high");
    }

    @Test
    @DisplayName("Khung do form đơn giản của web admin sinh ra (nhiều môn): hợp lệ, điểm tổng và xếp loại đúng")
    void subjectsPresetFromTheSimpleForm() throws Exception {
        Definition def = preset("subjects");
        assertThat(FrameworkValidator.validate(def)).isEmpty();

        Output out = engine.compute(def, Input.of(List.of(
                Entry.score("math", n("8")), Entry.score("english", n("7")), Entry.score("art", n("9")))));
        assertThat(out.items().get("total").score()).isEqualByComparingTo("8");
        assertThat(out.classifications().get("standing").level()).isEqualTo("excellent");

        Output missing = engine.compute(def, Input.of(List.of(Entry.score("math", n("8")))));
        assertThat(missing.items().get("total").status()).as("thiếu môn bắt buộc thì chưa tính tổng")
                .isEqualTo(AssessmentEngine.Status.INCOMPLETE);
    }

    @Test
    @DisplayName("Khung form phức tạp: kỹ năng con, trọng số, môn chấm theo mức, xếp loại theo ngưỡng")
    void complexFormFramework() throws Exception {
        Definition def = preset("form-complex");
        assertThat(FrameworkValidator.validate(def)).isEmpty();

        Output out = engine.compute(def, Input.of(List.of(
                Entry.score("math", n("9")),
                Entry.score("english_listening", n("6")), Entry.score("english_speaking", n("8")),
                Entry.level("attitude", "good"))));
        // Toán 9 (trọng số 2) và Tiếng Anh trung bình 7 (trọng số 1): (9×2 + 7×1) / 3 = 8,33 → 8,3.
        assertThat(out.items().get("english").score()).isEqualByComparingTo("7");
        assertThat(out.items().get("total").score()).isEqualByComparingTo("8.3");
        assertThat(out.classifications().get("standing").level()).isEqualTo("excellent");
        assertThat(out.classifications().get("standing").promote()).isFalse();
        assertThat(out.items().get("attitude").level()).isEqualTo("good");

        Output weak = engine.compute(def, Input.of(List.of(
                Entry.score("math", n("5")), Entry.score("english_listening", n("5")), Entry.score("english_speaking", n("5")))));
        assertThat(weak.classifications().get("standing").level()).isEqualTo("pass");
        assertThat(weak.classifications().get("standing").promote()).isTrue();
        assertThat(weak.items().get("attitude").status()).as("không bắt buộc").isEqualTo(AssessmentEngine.Status.NOT_APPLICABLE);
    }

    @Test
    @DisplayName("Khung IELTS: điểm tổng làm tròn bước 0,5 (6,75 → 7,0)")
    void ieltsPreset() throws Exception {
        Output out = engine.compute(preset("ielts"), Input.of(List.of(
                Entry.score("listening", n("7")), Entry.score("speaking", n("6")), Entry.score("reading", n("7.5")), Entry.score("writing", n("6.5")))));

        assertThat(out.items().get("overall").score()).isEqualByComparingTo("7");
        assertThat(out.classifications().get("target").level()).isEqualTo("band7");
    }
}
