package com.moovpark.moovparkbackend.assessment;

import com.moovpark.moovparkbackend.assessment.AssessmentEngine.ItemResult;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Output;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Status;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Item;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ItemType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Radar, trung bình lớp và xếp hạng của phiếu chấm theo khung (docs/HOC_BA_DIEN_TU_PLAN.md §3.3 luật 11, §3.6). Thuần Java, không
 * đụng DB: nhận khung + kết quả đã tính, trả số đã chuẩn hoá 0–1 (1 = tốt nhất, thang ngược đã đảo chiều) để mọi màn hình và PDF
 * vẽ cùng một con số.
 *
 * <p>Trục radar = các mục gốc có {@code showInRadar = true}; khung không đánh dấu mục nào thì lấy mọi mục gốc chấm được (có thang).
 * Điểm chung ({@link #overall}) = trung bình các trục, dùng cho xếp hạng và biểu đồ tiến bộ.</p>
 */
public final class FrameworkRadar {

    private FrameworkRadar() {}

    /** Một trục radar. {@code previous} / {@code classAverage} null khi chưa có hoặc bị ẩn theo quyền riêng tư. */
    public record Axis(String code, Map<String, String> label, Double value, Double previous, Double classAverage) {}

    /**
     * Số liệu cả lớp trong một kỳ: {@code rawAverage} trung bình điểm thô mọi mục (cột "trung bình lớp" của bảng điểm),
     * {@code normalizedAverage} trung bình 0–1 của các trục radar, {@code overalls} điểm chung từng học viên (đã sắp giảm dần).
     */
    public record Aggregate(int size, Map<String, BigDecimal> rawAverage, Map<String, Double> normalizedAverage, List<Double> overalls) {}

    /** Các mục gốc làm trục radar. */
    public static List<Item> axisItems(Definition definition) {
        List<Item> flagged = definition.items().stream().filter(i -> Boolean.TRUE.equals(i.showInRadar())).toList();
        if (!flagged.isEmpty()) return flagged;
        return definition.items().stream()
                .filter(i -> i.type() != ItemType.COMMENT && i.scale() != null && !i.scale().isBlank())
                .toList();
    }

    /** Giá trị 0–1 của một mục, hoặc null khi chưa chấm / không có thang / không tính trung bình. */
    public static Double value(Definition definition, Item item, Output output) {
        if (output == null) return null;
        ItemResult result = output.items().get(item.code());
        if (result == null || result.status() != Status.COMPLETE || !result.counts()) return null;
        return FrameworkSkillScores.normalized(definition, item, result);
    }

    /** Điểm chung 0–1 = trung bình các trục có giá trị; null khi chưa có trục nào. */
    public static Double overall(Definition definition, Output output) {
        double sum = 0;
        int n = 0;
        for (Item item : axisItems(definition)) {
            Double v = value(definition, item, output);
            if (v != null) {
                sum += v;
                n++;
            }
        }
        return n == 0 ? null : round(sum / n);
    }

    /** Các trục radar của {@code current} so với kỳ trước và trung bình lớp (cả hai tuỳ chọn). */
    public static List<Axis> axes(Definition definition, Output current, Output previous, Map<String, Double> classAverage) {
        List<Axis> out = new ArrayList<>();
        for (Item item : axisItems(definition)) {
            Double value = value(definition, item, current);
            if (value == null) continue;
            out.add(new Axis(item.code(), item.name() == null || item.name().isEmpty() ? Map.of("en", item.code()) : item.name(),
                    round(value), previous == null ? null : roundOrNull(value(definition, item, previous)),
                    classAverage == null ? null : classAverage.get(item.code())));
        }
        return out;
    }

    /** Gộp kết quả của nhiều học viên cùng lớp, cùng kỳ, cùng khung. */
    public static Aggregate aggregate(Definition definition, List<Output> outputs) {
        Map<String, List<BigDecimal>> raw = new LinkedHashMap<>();
        for (Output output : outputs) {
            collectRaw(definition.items(), output, raw);
        }
        Map<String, BigDecimal> rawAverage = new LinkedHashMap<>();
        raw.forEach((code, values) -> rawAverage.put(code, values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP)));

        Map<String, Double> normalizedAverage = new LinkedHashMap<>();
        for (Item item : axisItems(definition)) {
            double sum = 0;
            int n = 0;
            for (Output output : outputs) {
                Double v = value(definition, item, output);
                if (v != null) {
                    sum += v;
                    n++;
                }
            }
            if (n > 0) normalizedAverage.put(item.code(), round(sum / n));
        }
        List<Double> overalls = new ArrayList<>();
        for (Output output : outputs) {
            Double overall = overall(definition, output);
            if (overall != null) overalls.add(overall);
        }
        overalls.sort(java.util.Comparator.reverseOrder());
        return new Aggregate(outputs.size(), rawAverage, normalizedAverage, overalls);
    }

    /** Hạng 1-based: 1 + số học viên có điểm chung cao hơn hẳn; bằng điểm thì đồng hạng. Null khi học viên chưa có điểm chung. */
    public static Integer rank(Aggregate aggregate, Double studentOverall) {
        if (studentOverall == null) return null;
        int better = 0;
        for (Double other : aggregate.overalls()) {
            if (other > studentOverall + 1e-9) better++;
        }
        return better + 1;
    }

    private static void collectRaw(List<Item> items, Output output, Map<String, List<BigDecimal>> raw) {
        for (Item item : items) {
            ItemResult result = output.items().get(item.code());
            if (item.type() != ItemType.COMMENT && result != null && result.status() == Status.COMPLETE && result.counts()) {
                BigDecimal value = result.score() != null ? result.score() : result.points();
                if (value != null) raw.computeIfAbsent(item.code(), k -> new ArrayList<>()).add(value);
            }
            collectRaw(item.children(), output, raw);
        }
    }

    private static Double roundOrNull(Double value) {
        return value == null ? null : round(value);
    }

    private static double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
