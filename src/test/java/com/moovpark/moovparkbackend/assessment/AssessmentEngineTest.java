package com.moovpark.moovparkbackend.assessment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Entry;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Input;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.ItemResult;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Output;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Status;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.RoundMode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Engine tính điểm (docs/HOC_BA_DIEN_TU_PLAN.md H2, §4.6): cột điểm, làm tròn, thang ngược, GPA, biểu thức, xếp loại. Thuần
 * Java — không Spring, không DB.
 */
class AssessmentEngineTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final AssessmentEngine engine = new AssessmentEngine();

    private static Definition definition(String json) {
        try {
            return JSON.readValue(json, Definition.class);
        } catch (Exception ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    private static BigDecimal n(String value) {
        return new BigDecimal(value);
    }

    private static Entry in(String item, String component, int seq, String score) {
        return Entry.component(item, component, seq, n(score));
    }

    private Output run(Definition def, Entry... entries) {
        return engine.compute(def, Input.of(List.of(entries)));
    }

    private static final String TEN = """
            {"code":"ten","kind":"NUMERIC","direction":"HIGHER_IS_BETTER","min":0,"max":10,"step":0.5,"decimals":1,"passMark":5}""";

    // ═════════════════════════ cột điểm ═════════════════════════

    private static final String WEIGHTED_COMPONENTS = """
            {"scales":[%s],
             "items":[{"code":"math","type":"GRADED","scale":"ten","componentMode":"COMPONENT_PERCENT",
               "components":[
                 {"code":"hw","weight":20,"dropLowestN":1},
                 {"code":"mid","weight":30,"required":true},
                 {"code":"fin","weight":50,"required":true}]}]}""".formatted(TEN);

    @Test
    @DisplayName("COMPONENT_PERCENT: trung bình từng cột (bỏ bài thấp nhất) rồi nhân tỉ lệ %")
    void componentPercentWithDropLowest() {
        Definition def = definition(WEIGHTED_COMPONENTS);

        Output out = run(def,
                in("math", "hw", 1, "4"), in("math", "hw", 2, "8"), in("math", "hw", 3, "10"),
                in("math", "mid", 1, "6"),
                in("math", "fin", 1, "8"));

        // hw: bỏ 4 → (8+10)/2 = 9. 9×0,2 + 6×0,3 + 8×0,5 = 1,8 + 1,8 + 4 = 7,6
        assertThat(out.items().get("math").score()).isEqualByComparingTo("7.6");
        assertThat(out.items().get("math").status()).isEqualTo(Status.COMPLETE);
    }

    @Test
    @DisplayName("Thiếu cột bắt buộc → chưa tính; thiếu cột không bắt buộc → chia lại trọng số")
    void missingRequiredComponentMakesItemIncomplete() {
        Definition def = definition(WEIGHTED_COMPONENTS);

        Output noFinal = run(def, in("math", "hw", 1, "10"), in("math", "mid", 1, "6"));
        assertThat(noFinal.items().get("math").status()).isEqualTo(Status.INCOMPLETE);
        assertThat(noFinal.items().get("math").score()).isNull();

        Output noHomework = run(def, in("math", "mid", 1, "6"), in("math", "fin", 1, "8"));
        // (6×30 + 8×50) / 80 = 7,25
        assertThat(noHomework.items().get("math").score()).isEqualByComparingTo("7.25");
    }

    @Test
    @DisplayName("bestN giữ N bài cao nhất; latestOnly chỉ lấy bài mới nhất; minCount chưa đủ bài thì cột chưa tính")
    void bestNLatestOnlyAndMinCount() {
        Definition def = definition("""
                {"scales":[%s],"items":[
                  {"code":"best","scale":"ten","components":[{"code":"q","weight":100,"bestN":2}]},
                  {"code":"last","scale":"ten","components":[{"code":"q","weight":100,"latestOnly":true}]},
                  {"code":"min","scale":"ten","components":[{"code":"q","weight":100,"minCount":3,"required":true}]}]}"""
                .formatted(TEN));

        Output out = run(def,
                in("best", "q", 1, "2"), in("best", "q", 2, "9"), in("best", "q", 3, "7"),
                in("last", "q", 1, "9"), in("last", "q", 2, "5"),
                in("min", "q", 1, "9"), in("min", "q", 2, "9"));

        assertThat(out.items().get("best").score()).as("(9+7)/2").isEqualByComparingTo("8");
        assertThat(out.items().get("last").score()).isEqualByComparingTo("5");
        assertThat(out.items().get("min").status()).as("mới 2/3 bài").isEqualTo(Status.INCOMPLETE);
    }

    @Test
    @DisplayName("PER_ENTRY: mỗi bài một hệ số, cộng thẳng qua mọi cột")
    void perEntryUsesTheEntryWeights() {
        Definition def = definition("""
                {"scales":[%s],"items":[{"code":"p","scale":"ten","componentMode":"PER_ENTRY",
                  "components":[{"code":"a"},{"code":"b"}]}]}""".formatted(TEN));

        Output out = run(def,
                new Entry("p", "a", 1, n("10"), null, n("1")),
                new Entry("p", "a", 2, n("4"), null, n("3")),
                new Entry("p", "b", 1, n("6"), null, n("2")));

        // (10×1 + 4×3 + 6×2) / 6 = 34 / 6
        assertThat(out.items().get("p").score()).isEqualByComparingTo("5.6666666667");
    }

    // ═════════════════════════ làm tròn ═════════════════════════

    private static String ielts(String rounding) {
        return """
                {"scales":[{"code":"band","kind":"NUMERIC","min":0,"max":9,"step":0.5}],
                 "rounding":%s,
                 "items":[{"code":"overall","type":"GROUP","scale":"band","aggregation":"AVERAGE","children":[
                   {"code":"listening","scale":"band"},{"code":"reading","scale":"band"},
                   {"code":"writing","scale":"band"},{"code":"speaking","scale":"band"}]}]}""".formatted(rounding);
    }

    private Output ieltsScores(Definition def, String l, String r, String w, String s) {
        return run(def, Entry.score("listening", n(l)), Entry.score("reading", n(r)),
                Entry.score("writing", n(w)), Entry.score("speaking", n(s)));
    }

    @Test
    @DisplayName("Làm tròn bước 0,5 (IELTS): 6,25 → 6,5 và 6,75 → 7,0")
    void ieltsRoundsToHalfBands() {
        Definition def = definition(ielts("{\"mode\":\"HALF_UP\",\"step\":0.5,\"stage\":\"FINAL_ONLY\"}"));

        assertThat(ieltsScores(def, "6", "6", "6.5", "6.5").items().get("overall").score()).isEqualByComparingTo("6.5");
        assertThat(ieltsScores(def, "7", "6", "6.5", "6.5").items().get("overall").score()).isEqualByComparingTo("6.5");
        assertThat(ieltsScores(def, "7", "7", "7", "6").items().get("overall").score()).as("6,75").isEqualByComparingTo("7");
    }

    @Test
    @DisplayName("HALF_EVEN làm tròn 6,25 về bước chẵn 6,0 (khác HALF_UP); UP và DOWN theo hướng")
    void roundingModes() {
        BigDecimal half = n("0.5");
        assertThat(AssessmentEngine.round(n("6.25"), half, null, RoundMode.HALF_UP)).isEqualByComparingTo("6.5");
        assertThat(AssessmentEngine.round(n("6.25"), half, null, RoundMode.HALF_EVEN)).isEqualByComparingTo("6.0");
        assertThat(AssessmentEngine.round(n("6.1"), half, null, RoundMode.UP)).isEqualByComparingTo("6.5");
        assertThat(AssessmentEngine.round(n("6.4"), half, null, RoundMode.DOWN)).isEqualByComparingTo("6.0");
        assertThat(AssessmentEngine.round(n("7.45"), null, 1, RoundMode.HALF_UP)).isEqualByComparingTo("7.5");
    }

    @Test
    @DisplayName("stage FINAL_ONLY chỉ làm tròn mục gốc; PER_ITEM làm tròn cả mục con")
    void roundingStage() {
        String children = """
                {"code":"g","type":"GROUP","scale":"band","aggregation":"SUM","children":[
                  {"code":"a","scale":"band"},{"code":"b","scale":"band"}]}""";
        String base = """
                {"scales":[{"code":"band","kind":"NUMERIC","min":0,"max":20}],"rounding":{"decimals":0,"stage":"%s"},"items":[%s]}""";

        Output finalOnly = run(definition(base.formatted("FINAL_ONLY", children)), Entry.score("a", n("2.4")), Entry.score("b", n("2.4")));
        Output perItem = run(definition(base.formatted("PER_ITEM", children)), Entry.score("a", n("2.4")), Entry.score("b", n("2.4")));

        assertThat(finalOnly.items().get("a").score()).as("không làm tròn mục con").isEqualByComparingTo("2.4");
        assertThat(finalOnly.items().get("g").score()).isEqualByComparingTo("5");
        assertThat(perItem.items().get("a").score()).isEqualByComparingTo("2");
        assertThat(perItem.items().get("g").score()).as("2 + 2 = 4, rồi làm tròn").isEqualByComparingTo("4");
    }

    // ═════════════════════════ thang chữ, GPA, thang ngược ═════════════════════════

    private static final String LETTERS = """
            {"code":"letter","kind":"ORDINAL","direction":"HIGHER_IS_BETTER","levels":[
              {"code":"A","points":4,"rangeMin":90,"rangeMax":100},
              {"code":"B","points":3,"rangeMin":80,"rangeMax":90},
              {"code":"C","points":2,"rangeMin":70,"rangeMax":80},
              {"code":"F","points":0,"rangeMin":0,"rangeMax":70,"passing":false},
              {"code":"W","countsInAverage":false}]}""";

    @Test
    @DisplayName("GPA: mức chữ → points, CREDIT_WEIGHTED theo tín chỉ; mức 'rút' (countsInAverage=false) không vào trung bình")
    void gpaByCreditsIgnoresNonCountingLevels() {
        Definition def = definition("""
                {"scales":[%s],"items":[{"code":"gpa","type":"GROUP","aggregation":"CREDIT_WEIGHTED","children":[
                  {"code":"eng","scale":"letter","inputMode":"LEVEL","credits":4},
                  {"code":"mat","scale":"letter","inputMode":"LEVEL","credits":2},
                  {"code":"art","scale":"letter","inputMode":"LEVEL","credits":3}]}]}""".formatted(LETTERS));

        Output out = run(def, Entry.level("eng", "A"), Entry.level("mat", "C"), Entry.level("art", "W"));

        // (4×4 + 2×2) / 6 — art rút nên bị bỏ
        assertThat(out.items().get("gpa").score()).isEqualByComparingTo("3.3333333333");
        assertThat(out.items().get("art").counts()).isFalse();
    }

    @Test
    @DisplayName("Điểm số → mức chữ theo khoảng điểm; hai mức chung biên thì mức rangeMin cao hơn thắng")
    void scoreMapsToLevelByRange() {
        Definition def = definition("""
                {"scales":[%s],"items":[{"code":"exam","scale":"letter"}]}""".formatted(LETTERS));

        assertThat(run(def, Entry.score("exam", n("90"))).items().get("exam").level()).isEqualTo("A");
        assertThat(run(def, Entry.score("exam", n("89.9"))).items().get("exam").level()).isEqualTo("B");
        assertThat(run(def, Entry.score("exam", n("70"))).items().get("exam").level()).isEqualTo("C");
        assertThat(run(def, Entry.score("exam", n("12"))).items().get("exam").points()).isEqualByComparingTo("0");
    }

    private static final String GERMAN = """
            {"code":"de","kind":"ORDINAL","direction":"LOWER_IS_BETTER","levels":[
              {"code":"1","points":1,"passing":true},{"code":"2","points":2},{"code":"3","points":3},
              {"code":"4","points":4},{"code":"5","points":5,"passing":false},{"code":"6","points":6,"passing":false}]}""";

    @Test
    @DisplayName("Thang ngược (Đức 1–6): WORST_LEVEL lấy mức kém nhất, level_at_least hiểu 1 là giỏi nhất")
    void reverseScale() {
        Definition def = definition("""
                {"scales":[%s],"items":[
                  {"code":"worst","type":"GROUP","aggregation":"WORST_LEVEL","children":[
                    {"code":"m","scale":"de","inputMode":"LEVEL"},{"code":"e","scale":"de","inputMode":"LEVEL"}]}],
                 "classifications":[{"code":"promotion","rules":[
                   {"level":"promoted","promote":true,"when":{"op":"level_at_least","args":[{"ref":"worst","field":"level"}],"scale":"de","level":"4"}},
                   {"level":"repeat","when":true}]}]}""".formatted(GERMAN));

        Output good = run(def, Entry.level("m", "1"), Entry.level("e", "3"));
        Output bad = run(def, Entry.level("m", "2"), Entry.level("e", "5"));

        assertThat(good.items().get("worst").level()).isEqualTo("3");
        assertThat(good.classifications().get("promotion").level()).as("3 tốt hơn 4").isEqualTo("promoted");
        assertThat(good.classifications().get("promotion").promote()).isTrue();
        assertThat(bad.items().get("worst").level()).isEqualTo("5");
        assertThat(bad.classifications().get("promotion").level()).as("5 kém hơn 4").isEqualTo("repeat");
    }

    // ═════════════════════════ biểu thức ═════════════════════════

    @Test
    @DisplayName("COMPUTED: biểu thức đọc mục khác, thứ tự khai báo không quan trọng; convert đổi % sang mức theo bảng")
    void computedItemsAndMappings() {
        Definition def = definition("""
                {"scales":[%s,{"code":"pct","kind":"NUMERIC","min":0,"max":100}],
                 "mappings":[{"code":"toLetter","fromScale":"pct","toScale":"letter","rows":[
                    {"fromMin":90,"fromMax":100,"toLevel":"A"},{"fromMin":80,"fromMax":90,"toLevel":"B"},{"fromMin":0,"fromMax":80,"toLevel":"C"}]}],
                 "items":[
                   {"code":"total","type":"COMPUTED","scale":"pct","expression":
                     {"op":"add","args":[{"op":"mul","args":[{"ref":"quiz"},0.4]},{"op":"mul","args":[{"ref":"exam"},0.6]}]}},
                   {"code":"quiz","scale":"pct"},{"code":"exam","scale":"pct"},
                   {"code":"grade","type":"COMPUTED","scale":"letter","expression":{"op":"convert","args":[{"ref":"total"}],"mapping":"toLetter"}}]}"""
                .formatted(LETTERS));

        Output out = run(def, Entry.score("quiz", n("80")), Entry.score("exam", n("95")));

        assertThat(out.items().get("total").score()).as("0,4×80 + 0,6×95").isEqualByComparingTo("89");
        assertThat(out.items().get("grade").level()).as("89 nằm trong [80, 90]").isEqualTo("B");
        assertThat(out.items().get("grade").points()).isEqualByComparingTo("3");
    }

    @Test
    @DisplayName("Biểu thức: avg trên children/tag/items, if, and/or/not, so sánh, coalesce, null lan truyền")
    void expressionOperators() {
        Definition def = definition("""
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":10}],"items":[
                  {"code":"a","scale":"s","tags":["skill"]},{"code":"b","scale":"s","tags":["skill"]},{"code":"c","scale":"s"},
                  {"code":"mean","type":"COMPUTED","scale":"s","expression":{"op":"avg","args":[{"tag":"skill"}]}},
                  {"code":"mx","type":"COMPUTED","scale":"s","expression":{"op":"max","args":[{"items":["a","b","c"]}]}},
                  {"code":"cnt","type":"COMPUTED","scale":"s","expression":{"op":"count","args":[{"items":["a","b","c"]}]}},
                  {"code":"cond","type":"COMPUTED","scale":"s","expression":
                    {"op":"if","args":[{"op":"and","args":[{"op":"gte","args":[{"ref":"a"},5]},{"op":"not","args":[{"op":"lt","args":[{"ref":"b"},5]}]}]},10,0]}},
                  {"code":"fallback","type":"COMPUTED","scale":"s","expression":{"op":"coalesce","args":[{"ref":"missing"},{"ref":"a"}]}},
                  {"code":"missing","scale":"s","required":false},
                  {"code":"nul","type":"COMPUTED","required":false,"scale":"s","expression":{"op":"add","args":[{"ref":"a"},{"ref":"missing"}]}}]}""");

        Output out = run(def, Entry.score("a", n("6")), Entry.score("b", n("8")), Entry.score("c", n("1")));

        assertThat(out.items().get("mean").score()).isEqualByComparingTo("7");
        assertThat(out.items().get("mx").score()).isEqualByComparingTo("8");
        assertThat(out.items().get("cnt").score()).isEqualByComparingTo("3");
        assertThat(out.items().get("cond").score()).isEqualByComparingTo("10");
        assertThat(out.items().get("fallback").score()).isEqualByComparingTo("6");
        assertThat(out.items().get("nul").status()).as("a + null = null").isEqualTo(Status.NOT_APPLICABLE);
    }

    @Test
    @DisplayName("Biểu thức đọc giá trị kỳ khác (period): Cả năm = (HK1×1 + HK2×2) / 3")
    void yearlyAverageFromOtherPeriods() {
        Definition def = definition("""
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":10}],"items":[
                  {"code":"math","scale":"s"},
                  {"code":"year","type":"COMPUTED","scale":"s","expression":{"op":"div","args":[
                    {"op":"add","args":[{"period":"HK1","ref":"math"},{"op":"mul","args":[{"ref":"math"},2]}]},3]}}]}""");
        AssessmentEngine.PeriodValues periods = (period, item) ->
                period.equals("HK1") ? new ItemResult(item, n("6"), null, null, Status.COMPLETE, true) : null;

        Output out = engine.compute(def, new Input(List.of(Entry.score("math", n("9"))), Map.of(), periods));

        assertThat(out.items().get("year").score()).as("(6 + 9×2) / 3").isEqualByComparingTo("8");
    }

    @Test
    @DisplayName("Mục AUTO lấy giá trị hệ thống; mục chưa có dữ liệu: bắt buộc → INCOMPLETE, không bắt buộc → NOT_APPLICABLE; cha thiếu con bắt buộc → INCOMPLETE")
    void autoItemsAndMissingData() {
        Definition def = definition("""
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":100}],"items":[
                  {"code":"attendance","type":"AUTO","scale":"s"},
                  {"code":"g","type":"GROUP","aggregation":"AVERAGE","children":[{"code":"x","scale":"s"},{"code":"y","scale":"s","required":false}]}]}""");

        Output out = engine.compute(def, new Input(List.of(Entry.score("x", n("50"))), Map.of("attendance", n("92")), null));
        Output none = engine.compute(def, Input.of(List.of()));

        assertThat(out.items().get("attendance").score()).isEqualByComparingTo("92");
        assertThat(out.items().get("g").score()).as("y không bắt buộc nên bị bỏ qua").isEqualByComparingTo("50");
        assertThat(out.items().get("y").status()).isEqualTo(Status.NOT_APPLICABLE);
        assertThat(none.items().get("attendance").status()).isEqualTo(Status.INCOMPLETE);
        assertThat(none.items().get("g").status()).isEqualTo(Status.INCOMPLETE);
    }

    @Test
    @DisplayName("Xếp loại: mức đầu tiên có điều kiện đúng thì lấy; không mức nào đúng thì không có kết quả; điều kiện đọc cả xếp hạng")
    void classificationTakesTheFirstMatchingRule() {
        Definition def = definition("""
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":10}],"items":[
                  {"code":"avg","type":"GROUP","scale":"s","aggregation":"AVERAGE","children":[{"code":"a","scale":"s"},{"code":"b","scale":"s"}]}],
                 "classifications":[
                  {"code":"standing","rules":[
                    {"level":"excellent","when":{"op":"gte","args":[{"ref":"avg"},8]}},
                    {"level":"good","when":{"op":"gte","args":[{"ref":"avg"},6.5]}},
                    {"level":"pass","promote":true,"when":{"op":"gte","args":[{"ref":"avg"},5]}}]},
                  {"code":"nothing","rules":[{"level":"never","when":false}]}]}""");

        assertThat(run(def, Entry.score("a", n("9")), Entry.score("b", n("8"))).classifications().get("standing").level()).isEqualTo("excellent");
        assertThat(run(def, Entry.score("a", n("7")), Entry.score("b", n("7"))).classifications().get("standing").level()).isEqualTo("good");
        Output weak = run(def, Entry.score("a", n("5")), Entry.score("b", n("5")));
        assertThat(weak.classifications().get("standing").promote()).isTrue();
        assertThat(run(def, Entry.score("a", n("2")), Entry.score("b", n("3"))).classifications()).doesNotContainKey("standing");
        assertThat(weak.classifications()).doesNotContainKey("nothing");
    }

    @Test
    @DisplayName("Điểm trung bình WEIGHTED theo trọng số mục con; MIN / MAX / MEDIAN / SUM")
    void groupAggregations() {
        String tpl = """
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":10}],"items":[
                  {"code":"g","type":"GROUP","aggregation":"%s","children":[
                    {"code":"a","scale":"s","weight":1},{"code":"b","scale":"s","weight":3},{"code":"c","scale":"s","weight":1}]}]}""";
        Entry[] scores = {Entry.score("a", n("4")), Entry.score("b", n("8")), Entry.score("c", n("6"))};

        assertThat(run(definition(tpl.formatted("WEIGHTED")), scores).items().get("g").score()).as("(4+24+6)/5").isEqualByComparingTo("6.8");
        assertThat(run(definition(tpl.formatted("MIN")), scores).items().get("g").score()).isEqualByComparingTo("4");
        assertThat(run(definition(tpl.formatted("MAX")), scores).items().get("g").score()).isEqualByComparingTo("8");
        assertThat(run(definition(tpl.formatted("MEDIAN")), scores).items().get("g").score()).isEqualByComparingTo("6");
        assertThat(run(definition(tpl.formatted("SUM")), scores).items().get("g").score()).isEqualByComparingTo("18");
    }

    @Test
    @DisplayName("Cùng khung + cùng dữ liệu luôn ra cùng kết quả (xác định)")
    void deterministic() {
        Definition def = definition(WEIGHTED_COMPONENTS);
        Entry[] entries = {in("math", "hw", 1, "7"), in("math", "mid", 1, "6.5"), in("math", "fin", 1, "8.25")};

        assertThat(run(def, entries).items().get("math")).isEqualTo(run(def, entries).items().get("math"));
    }

    @Test
    @DisplayName("Vòng tham chiếu giữa các mục tính là lỗi; biểu thức vượt giới hạn nút bị từ chối")
    void cyclesAndLimits() {
        Definition cyc = definition("""
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":10}],"items":[
                  {"code":"x","type":"COMPUTED","scale":"s","expression":{"op":"add","args":[{"ref":"y"},1]}},
                  {"code":"y","type":"COMPUTED","scale":"s","expression":{"op":"add","args":[{"ref":"x"},1]}}]}""");
        assertThatThrownBy(() -> run(cyc)).isInstanceOf(IllegalStateException.class).hasMessageContaining("Circular");

        StringBuilder big = new StringBuilder("{\"op\":\"add\",\"args\":[");
        for (int i = 0; i < 250; i++) big.append(i == 0 ? "" : ",").append(i);
        big.append("]}");
        Definition tooBig = definition("{\"scales\":[{\"code\":\"s\",\"kind\":\"NUMERIC\",\"min\":0,\"max\":10}],\"items\":[{\"code\":\"x\",\"type\":\"COMPUTED\",\"scale\":\"s\",\"expression\":"
                + big + "}]}");
        assertThatThrownBy(() -> run(tooBig)).isInstanceOf(ExpressionEvaluator.ExpressionException.class).hasMessageContaining("nodes");
    }
}
