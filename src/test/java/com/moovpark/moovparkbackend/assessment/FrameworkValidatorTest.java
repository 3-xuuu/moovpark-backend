package com.moovpark.moovparkbackend.assessment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkValidator.Issue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Kiểm khung trước khi công bố (docs/HOC_BA_DIEN_TU_PLAN.md §4.2, §8). */
class FrameworkValidatorTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static List<Issue> validate(String json) {
        try {
            return FrameworkValidator.validate(JSON.readValue(json, Definition.class));
        } catch (Exception ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    private static List<String> codes(List<Issue> issues) {
        return issues.stream().map(Issue::code).toList();
    }

    private static final String SCALE = "{\"code\":\"s\",\"kind\":\"NUMERIC\",\"min\":0,\"max\":10}";

    private static String framework(String items) {
        return "{\"scales\":[" + SCALE + "],\"items\":[" + items + "]}";
    }

    @Test
    @DisplayName("Khung hợp lệ: cột điểm tổng 100%, tham chiếu đúng, xếp loại đúng → không lỗi")
    void aValidFrameworkHasNoIssues() {
        List<Issue> issues = validate("""
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":10},
                           {"code":"lv","kind":"ORDINAL","levels":[{"code":"A","points":4,"rangeMin":8,"rangeMax":10},{"code":"B","points":3,"rangeMin":0,"rangeMax":8}]}],
                 "mappings":[{"code":"m","fromScale":"s","toScale":"lv","rows":[{"fromMin":8,"fromMax":10,"toLevel":"A"}]}],
                 "items":[
                   {"code":"math","scale":"lv","tags":["core"],"components":[{"code":"a","weight":40},{"code":"b","weight":60}]},
                   {"code":"eng","scale":"s"},
                   {"code":"avg","type":"COMPUTED","scale":"s","expression":{"op":"avg","args":[{"tag":"core"},{"ref":"eng"}]}},
                   {"code":"g","type":"GROUP","aggregation":"AVERAGE","children":[{"code":"c1","scale":"s"}]}],
                 "classifications":[{"code":"c","rules":[{"level":"top","when":{"op":"gte","args":[{"ref":"avg"},8]}}]}]}""");

        assertThat(issues).isEmpty();
    }

    @Test
    @DisplayName("Mã trùng, mã sai ký tự, mục chấm thiếu thang, thang không tồn tại")
    void codesAndScales() {
        List<Issue> issues = validate(framework("""
                {"code":"a","scale":"s"},{"code":"a","scale":"s"},{"code":"bad code","scale":"s"},
                {"code":"noscale"},{"code":"ghost","scale":"nope"}"""));

        assertThat(codes(issues)).contains("DUPLICATE_ITEM", "BAD_CODE", "MISSING_SCALE", "UNKNOWN_SCALE");
    }

    @Test
    @DisplayName("Cột điểm: tổng trọng số khác 100, thiếu trọng số, mã cột trùng, minCount > maxCount")
    void componentWeights() {
        assertThat(codes(validate(framework(
                "{\"code\":\"x\",\"scale\":\"s\",\"components\":[{\"code\":\"a\",\"weight\":30},{\"code\":\"b\",\"weight\":50}]}"))))
                .contains("WEIGHT_TOTAL");
        assertThat(codes(validate(framework(
                "{\"code\":\"x\",\"scale\":\"s\",\"components\":[{\"code\":\"a\",\"weight\":50},{\"code\":\"b\"}]}"))))
                .contains("MISSING_WEIGHT");
        assertThat(codes(validate(framework(
                "{\"code\":\"x\",\"scale\":\"s\",\"components\":[{\"code\":\"a\",\"weight\":50},{\"code\":\"a\",\"weight\":50,\"minCount\":3,\"maxCount\":1}]}"))))
                .contains("DUPLICATE_COMPONENT", "BAD_COUNT");
        assertThat(validate(framework(
                "{\"code\":\"x\",\"scale\":\"s\",\"componentMode\":\"PER_ENTRY\",\"components\":[{\"code\":\"a\"},{\"code\":\"b\"}]}")))
                .as("PER_ENTRY không cần trọng số cột").isEmpty();
    }

    @Test
    @DisplayName("Thang mức: khoảng điểm chồng nhau, mức trùng, thiếu mức; thang số min ≥ max; mức nhập cho thang số")
    void scaleProblems() {
        List<Issue> overlap = validate("""
                {"scales":[{"code":"lv","kind":"ORDINAL","levels":[
                   {"code":"A","rangeMin":8,"rangeMax":10},{"code":"B","rangeMin":7,"rangeMax":9}]}],
                 "items":[{"code":"x","scale":"lv","inputMode":"LEVEL"}]}""");
        assertThat(codes(overlap)).contains("OVERLAPPING_RANGES");

        assertThat(codes(validate("""
                {"scales":[{"code":"lv","kind":"ORDINAL","levels":[{"code":"A"},{"code":"A"}]},
                           {"code":"e","kind":"ORDINAL"},{"code":"n","kind":"NUMERIC","min":5,"max":5}],
                 "items":[{"code":"x","scale":"n","inputMode":"LEVEL"}]}"""))).contains("DUPLICATE_LEVEL", "NO_LEVELS", "BAD_RANGE", "SCALE_KIND");

        assertThat(validate("""
                {"scales":[{"code":"lv","kind":"ORDINAL","levels":[
                   {"code":"A","rangeMin":8,"rangeMax":10},{"code":"B","rangeMin":0,"rangeMax":8}]}],
                 "items":[{"code":"x","scale":"lv"}]}""")).as("chung đúng một biên là hợp lệ").isEmpty();
    }

    @Test
    @DisplayName("Nhóm: không có con, trọng số / tín chỉ thiếu, WORST_LEVEL cần thang mức có points, MANUAL cần thang")
    void groups() {
        assertThat(codes(validate(framework("{\"code\":\"g\",\"type\":\"GROUP\"}")))).contains("NO_CHILDREN");
        assertThat(codes(validate(framework(
                "{\"code\":\"g\",\"type\":\"GROUP\",\"aggregation\":\"WEIGHTED\",\"children\":[{\"code\":\"a\",\"scale\":\"s\"}]}"))))
                .contains("MISSING_WEIGHT");
        assertThat(codes(validate(framework(
                "{\"code\":\"g\",\"type\":\"GROUP\",\"aggregation\":\"CREDIT_WEIGHTED\",\"children\":[{\"code\":\"a\",\"scale\":\"s\"}]}"))))
                .contains("MISSING_CREDITS");
        assertThat(codes(validate(framework(
                "{\"code\":\"g\",\"type\":\"GROUP\",\"aggregation\":\"WORST_LEVEL\",\"children\":[{\"code\":\"a\",\"scale\":\"s\"}]}"))))
                .contains("WORST_LEVEL_SCALE");
        assertThat(codes(validate(framework("{\"code\":\"g\",\"type\":\"GROUP\",\"aggregation\":\"MANUAL\"}")))).contains("MISSING_SCALE");
        assertThat(codes(validate(framework("{\"code\":\"a\",\"type\":\"AUTO\",\"children\":[{\"code\":\"b\",\"scale\":\"s\"}]}"))))
                .contains("UNEXPECTED_CHILDREN");
    }

    @Test
    @DisplayName("Cây quá 5 tầng bị chặn")
    void treeDepth() {
        String deep = "{\"code\":\"l1\",\"type\":\"GROUP\",\"children\":[{\"code\":\"l2\",\"type\":\"GROUP\",\"children\":["
                + "{\"code\":\"l3\",\"type\":\"GROUP\",\"children\":[{\"code\":\"l4\",\"type\":\"GROUP\",\"children\":["
                + "{\"code\":\"l5\",\"type\":\"GROUP\",\"children\":[{\"code\":\"l6\",\"scale\":\"s\"}]}]}]}]}]}";
        assertThat(codes(validate(framework(deep)))).contains("TOO_DEEP");
    }

    @Test
    @DisplayName("Biểu thức: tham chiếu mục / tag / bảng quy đổi / thang không tồn tại, toán tử lạ, sai số tham số")
    void expressionReferences() {
        String items = """
                {"code":"a","scale":"s"},
                {"code":"c1","type":"COMPUTED","scale":"s","expression":{"op":"add","args":[{"ref":"ghost"},1]}},
                {"code":"c2","type":"COMPUTED","scale":"s","expression":{"op":"avg","args":[{"tag":"nothing"}]}},
                {"code":"c3","type":"COMPUTED","scale":"s","expression":{"op":"convert","args":[{"ref":"a"}],"mapping":"nope"}},
                {"code":"c4","type":"COMPUTED","scale":"s","expression":{"op":"hack","args":[1]}},
                {"code":"c5","type":"COMPUTED","scale":"s","expression":{"op":"if","args":[true,1]}},
                {"code":"c6","type":"COMPUTED","scale":"s","expression":{"op":"level_at_least","args":[{"ref":"a","field":"level"}],"scale":"zz","level":"A"}},
                {"code":"c7","type":"COMPUTED","scale":"s","expression":{"ref":"a","field":"bogus"}},
                {"code":"c8","type":"COMPUTED","scale":"s","expression":{"op":"round","args":[{"ref":"a"}],"mode":"SIDEWAYS"}},
                {"code":"c9","type":"COMPUTED","scale":"s"}""";

        List<String> issueCodes = codes(validate(framework(items)));

        assertThat(issueCodes).contains("UNKNOWN_ITEM", "UNKNOWN_TAG", "UNKNOWN_MAPPING", "UNKNOWN_OPERATOR", "BAD_ARGS",
                "UNKNOWN_SCALE", "BAD_FIELD", "BAD_MODE", "MISSING_EXPRESSION");
    }

    @Test
    @DisplayName("Biểu thức quá sâu / quá nhiều nút bị chặn khi công bố")
    void expressionLimits() {
        StringBuilder deep = new StringBuilder();
        for (int i = 0; i < 25; i++) deep.append("{\"op\":\"not\",\"args\":[");
        deep.append("true");
        for (int i = 0; i < 25; i++) deep.append("]}");
        assertThat(codes(validate(framework("{\"code\":\"d\",\"type\":\"COMPUTED\",\"scale\":\"s\",\"expression\":" + deep + "}"))))
                .contains("EXPRESSION_TOO_DEEP");

        StringBuilder wide = new StringBuilder("{\"op\":\"add\",\"args\":[");
        for (int i = 0; i < 250; i++) wide.append(i == 0 ? "" : ",").append(i);
        wide.append("]}");
        assertThat(codes(validate(framework("{\"code\":\"w\",\"type\":\"COMPUTED\",\"scale\":\"s\",\"expression\":" + wide + "}"))))
                .contains("EXPRESSION_TOO_LARGE");
    }

    @Test
    @DisplayName("Vòng tham chiếu giữa các mục tính bị chặn; xếp loại thiếu điều kiện / mức bị chặn")
    void cyclesAndClassifications() {
        assertThat(codes(validate(framework("""
                {"code":"x","type":"COMPUTED","scale":"s","expression":{"op":"add","args":[{"ref":"y"},1]}},
                {"code":"y","type":"COMPUTED","scale":"s","expression":{"op":"add","args":[{"ref":"x"},1]}}"""))))
                .contains("CIRCULAR_REFERENCE");

        List<Issue> issues = validate("""
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":10}],"items":[{"code":"a","scale":"s"}],
                 "classifications":[{"code":"c","rules":[{"level":"","when":null},{"level":"ok","when":{"op":"gt","args":[{"ref":"nope"},1]}}]},
                                    {"code":"c","rules":[]}]}""");
        assertThat(codes(issues)).contains("MISSING_LEVEL", "MISSING_CONDITION", "UNKNOWN_ITEM", "DUPLICATE_CLASSIFICATION", "NO_RULES");
    }

    @Test
    @DisplayName("Bảng quy đổi: thang không tồn tại, mức không có trong thang đích, dòng rỗng")
    void mappingProblems() {
        List<Issue> issues = validate("""
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":10},{"code":"lv","kind":"ORDINAL","levels":[{"code":"A"}]}],
                 "mappings":[{"code":"m","fromScale":"zz","toScale":"lv","rows":[{"fromMin":0,"fromMax":5,"toLevel":"Z"},{"fromMin":5,"fromMax":10}]},
                             {"code":"e","fromScale":"s","toScale":"lv"}],
                 "items":[{"code":"a","scale":"s"}]}""");

        assertThat(codes(issues)).contains("UNKNOWN_SCALE", "UNKNOWN_LEVEL", "EMPTY_ROW", "NO_ROWS");
    }

    @Test
    @DisplayName("Mục AUTO cần nguồn hợp lệ")
    void autoItemsNeedAKnownSource() {
        assertThat(codes(validate(framework("{\"code\":\"a\",\"type\":\"AUTO\",\"scale\":\"s\"}")))).contains("UNKNOWN_SOURCE");
        assertThat(codes(validate(framework("{\"code\":\"a\",\"type\":\"AUTO\",\"scale\":\"s\",\"source\":\"weather.rain\"}"))))
                .contains("UNKNOWN_SOURCE");
        assertThat(validate(framework("{\"code\":\"a\",\"type\":\"AUTO\",\"scale\":\"s\",\"source\":\"attendance.present_pct\"}"))).isEmpty();
    }

    @Test
    @DisplayName("Khung rỗng và khung không có mục bị từ chối")
    void emptyFrameworks() {
        assertThat(codes(FrameworkValidator.validate(null))).containsExactly("EMPTY");
        assertThat(codes(validate("{}"))).contains("NO_ITEMS");
    }
}
