package com.moovpark.moovparkbackend.assessment;

import com.moovpark.moovparkbackend.assessment.AssessmentEngine.ItemResult;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Output;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Status;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Item;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Level;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Scale;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ScaleKind;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Điểm kỹ năng chuẩn hoá 0–1 từ kết quả của một phiếu chấm theo khung — nguồn cho hồ sơ phát triển (growth profile) và radar.
 * Mỗi mục có {@code skillKey} đóng góp một giá trị; nhiều mục cùng kỹ năng thì lấy trung bình.
 *
 * <p>Chuẩn hoá theo thang của mục: thang số → (điểm − min) / (max − min); thang mức → theo {@code points} của các mức. Thang
 * ngược ({@code LOWER_IS_BETTER}) đảo chiều để 1 luôn là tốt nhất. Mục chưa chấm, không tính trung bình hoặc không có thang
 * thì bỏ qua.</p>
 */
public final class FrameworkSkillScores {

    private FrameworkSkillScores() {}

    /** @return khoá kỹ năng (chữ thường) → điểm 0–1 làm tròn 2 chữ số */
    public static Map<String, Double> scoresBySkill(Definition definition, Output output) {
        Map<String, List<Double>> bySkill = new LinkedHashMap<>();
        collect(definition, definition.items(), output, bySkill);
        Map<String, Double> scores = new LinkedHashMap<>();
        bySkill.forEach((skill, values) -> scores.put(skill,
                BigDecimal.valueOf(values.stream().mapToDouble(Double::doubleValue).average().orElse(0))
                        .setScale(2, RoundingMode.HALF_UP).doubleValue()));
        return scores;
    }

    private static void collect(Definition definition, List<Item> items, Output output, Map<String, List<Double>> out) {
        for (Item item : items) {
            String skill = item.skillKey() == null || item.skillKey().isBlank() ? null : item.skillKey().strip().toLowerCase(Locale.ROOT);
            ItemResult result = output.items().get(item.code());
            if (skill != null && result != null && result.status() == Status.COMPLETE && result.counts()) {
                Double normalized = normalized(definition, item, result);
                if (normalized != null) out.computeIfAbsent(skill, k -> new ArrayList<>()).add(normalized);
            }
            collect(definition, item.children(), output, out);
        }
    }

    /** 0–1 (1 = tốt nhất) hoặc null nếu không chuẩn hoá được. */
    public static Double normalized(Definition definition, Item item, ItemResult result) {
        Scale scale = item.scale() == null ? null : definition.scale(item.scale()).orElse(null);
        if (scale == null) return null;
        BigDecimal min;
        BigDecimal max;
        BigDecimal value;
        if (scale.kind() == ScaleKind.ORDINAL) {
            List<BigDecimal> points = scale.levels().stream().filter(Level::counts).map(Level::points)
                    .filter(p -> p != null).toList();
            if (points.isEmpty()) return null;
            min = points.stream().min(BigDecimal::compareTo).orElseThrow();
            max = points.stream().max(BigDecimal::compareTo).orElseThrow();
            value = result.points() != null ? result.points() : result.score();
        } else {
            min = scale.min();
            max = scale.max();
            value = result.score();
        }
        if (value == null || min == null || max == null) return null;
        if (max.compareTo(min) == 0) return 1.0;
        double ratio = value.subtract(min).divide(max.subtract(min), 6, RoundingMode.HALF_UP).doubleValue();
        ratio = Math.max(0, Math.min(1, ratio));
        return scale.lowerIsBetter() ? 1 - ratio : ratio;
    }
}
