package com.moovpark.moovparkbackend.assessment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Khung đánh giá tuỳ biến (docs/HOC_BA_DIEN_TU_PLAN.md H2, §3.5): thang, bảng quy đổi, cây mục, cột điểm, làm tròn, xếp loại,
 * toàn bộ là DỮ LIỆU — code chỉ chạy khung ({@link AssessmentEngine}).
 *
 * <p>Cả khung là một tài liệu JSON bất biến theo phiên bản (cột {@code assessment_frameworks.definition}) thay vì chia thành chín
 * bảng như phác thảo §4.2: khung luôn được nạp nguyên cây, phiên bản đã dùng không bao giờ sửa, xuất / nhập / gói quốc gia
 * đều là JSON — chia bảng chỉ thêm ánh xạ mà không thêm khả năng truy vấn nào cần tới.</p>
 *
 * <p>Mọi nhãn là {@code Map<ngôn ngữ, chữ>}; fallback ngôn ngữ do tầng hiển thị làm. Mọi trường tuỳ chọn có thể null.</p>
 */
public final class FrameworkDefinition {

    private FrameworkDefinition() {}

    public enum ScaleKind { NUMERIC, ORDINAL }

    /** HIGHER_IS_BETTER: số / điểm lớn là tốt. LOWER_IS_BETTER: số nhỏ là tốt (Đức: 1 là giỏi nhất). */
    public enum Direction { HIGHER_IS_BETTER, LOWER_IS_BETTER }

    public enum ItemType {
        /** Giáo viên nhập. */
        GRADED,
        /** Tính bằng biểu thức. */
        COMPUTED,
        /** Gom các mục con theo {@code aggregation}. */
        GROUP,
        /** Nhận xét chữ — không tính. */
        COMMENT,
        /** Lấy từ dữ liệu hệ thống (điểm danh, bài tập…). */
        AUTO
    }

    public enum InputMode { SCORE, LEVEL, SCORE_AND_LEVEL, CHECK }

    public enum Aggregation {
        AVERAGE, WEIGHTED, CREDIT_WEIGHTED, SUM, MIN, MAX, MEDIAN, WORST_LEVEL,
        /** Giáo viên nhập thẳng giá trị tổng hợp (có ghi đè). */
        MANUAL,
        EXPRESSION
    }

    /** Cách cộng các cột điểm của một mục. */
    public enum ComponentMode {
        /** Trung bình từng cột rồi nhân tỉ lệ %. */
        COMPONENT_PERCENT,
        /** Mỗi bài một hệ số, cộng thẳng. */
        PER_ENTRY
    }

    public enum RoundMode { HALF_UP, HALF_EVEN, UP, DOWN }

    /** Làm tròn ở đâu: từng cột, từng mục, hay chỉ kết quả cuối (mục gốc). */
    public enum RoundStage { PER_COMPONENT, PER_ITEM, FINAL_ONLY }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Definition(
            Map<String, String> tierLabels,
            Rounding rounding,
            List<Scale> scales,
            List<Mapping> mappings,
            List<Item> items,
            List<Classification> classifications) {

        public Definition {
            tierLabels = tierLabels == null ? Map.of() : tierLabels;
            scales = scales == null ? List.of() : scales;
            mappings = mappings == null ? List.of() : mappings;
            items = items == null ? List.of() : items;
            classifications = classifications == null ? List.of() : classifications;
        }

        public Optional<Scale> scale(String code) {
            return scales.stream().filter(s -> s.code() != null && s.code().equals(code)).findFirst();
        }

        public Optional<Mapping> mapping(String code) {
            return mappings.stream().filter(m -> m.code() != null && m.code().equals(code)).findFirst();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Scale(
            String code,
            Map<String, String> name,
            ScaleKind kind,
            Direction direction,
            BigDecimal min,
            BigDecimal max,
            BigDecimal step,
            Integer decimals,
            BigDecimal passMark,
            String displayFormat,
            List<Level> levels) {

        public Scale {
            levels = levels == null ? List.of() : levels;
        }

        public boolean lowerIsBetter() {
            return direction == Direction.LOWER_IS_BETTER;
        }

        public Optional<Level> level(String levelCode) {
            return levels.stream().filter(l -> l.code() != null && l.code().equals(levelCode)).findFirst();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Level(
            String code,
            Map<String, String> label,
            Map<String, String> shortLabel,
            String color,
            String icon,
            /** Giá trị số để tính trung bình / GPA, ví dụ A− = 3,7. */
            BigDecimal points,
            /** Khoảng điểm tương ứng (gồm cả hai đầu); khi hai mức chung biên thì mức có rangeMin cao hơn thắng. */
            BigDecimal rangeMin,
            BigDecimal rangeMax,
            Boolean passing,
            /** false cho mức "chưa đánh giá", "vắng": không vào trung bình. Mặc định true. */
            Boolean countsInAverage) {

        public boolean counts() {
            return countsInAverage == null || countsInAverage;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Mapping(String code, String fromScale, String toScale, List<MappingRow> rows) {
        public Mapping {
            rows = rows == null ? List.of() : rows;
        }
    }

    /** Dòng quy đổi: giá trị nguồn trong [fromMin, fromMax] → số {@code toValue} hoặc mức {@code toLevel}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MappingRow(BigDecimal fromMin, BigDecimal fromMax, BigDecimal toValue, String toLevel) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Rounding(RoundMode mode, Integer decimals, BigDecimal step, RoundStage stage) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Component(
            String code,
            Map<String, String> label,
            BigDecimal weight,
            Integer minCount,
            Integer maxCount,
            Boolean required,
            Integer dropLowestN,
            Integer bestN,
            Boolean latestOnly) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(
            String code,
            Map<String, String> name,
            ItemType type,
            /** Khoá kỹ năng cho growth profile (thay cho report_template_skill_suggestions). */
            String skillKey,
            InputMode inputMode,
            String scale,
            Aggregation aggregation,
            JsonNode expression,
            BigDecimal weight,
            BigDecimal credits,
            List<String> tags,
            Boolean showInRadar,
            List<String> periodTypeCodes,
            /** Giáo viên chính / giáo viên môn chấm mục này (Q9); chuỗi tự do do trung tâm quy ước. */
            String grader,
            /**
             * Nguồn dữ liệu của mục AUTO, ví dụ {@code attendance.present_pct}. Danh sách nguồn: {@link AutoSources#ALL}.
             */
            String source,
            /** Mục bắt buộc phải có dữ liệu thì mục cha mới tính được. Mặc định true. */
            Boolean required,
            Rounding rounding,
            ComponentMode componentMode,
            List<Component> components,
            List<Item> children) {

        public Item {
            tags = tags == null ? List.of() : tags;
            components = components == null ? List.of() : components;
            children = children == null ? List.of() : children;
        }

        public boolean isRequired() {
            return required == null || required;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Classification(String code, Map<String, String> label, List<ClassRule> rules) {
        public Classification {
            rules = rules == null ? List.of() : rules;
        }
    }

    /** Mức xếp loại: mức đầu tiên có {@code when} đúng thì được lấy. {@code promote}: đủ điều kiện lên level (H5). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ClassRule(String level, Map<String, String> label, JsonNode when, Boolean promote) {
        public boolean promotes() {
            return promote != null && promote;
        }
    }
}
