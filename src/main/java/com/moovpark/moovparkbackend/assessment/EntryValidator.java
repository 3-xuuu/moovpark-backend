package com.moovpark.moovparkbackend.assessment;

import com.moovpark.moovparkbackend.assessment.AssessmentEngine.Entry;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Aggregation;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Component;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.InputMode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Item;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ItemType;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Level;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Scale;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ScaleKind;
import com.moovpark.moovparkbackend.assessment.FrameworkValidator.Issue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Kiểm điểm giáo viên nhập so với khung (docs/HOC_BA_DIEN_TU_PLAN.md §3.5, luật 9): mục có chấm được không, cột có tồn tại,
 * điểm trong thang, mức có trong thang, số bài trong giới hạn. Engine tin dữ liệu đã qua đây.
 */
public final class EntryValidator {

    private EntryValidator() {}

    public static List<Issue> check(Definition definition, List<Entry> entries) {
        List<Issue> issues = new ArrayList<>();
        Map<String, Item> gradable = new HashMap<>();
        index(definition.items(), gradable);
        Set<String> seen = new HashSet<>();
        Map<String, Integer> perComponent = new HashMap<>();

        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            String path = "entries[" + i + "]";
            Item item = e.item() == null ? null : gradable.get(e.item());
            if (item == null) {
                issues.add(new Issue(path, "NOT_GRADABLE", "Item '" + e.item() + "' does not exist or cannot be graded by hand."));
                continue;
            }
            if (e.seq() < 1) issues.add(new Issue(path, "BAD_SEQ", "seq must be 1 or more."));
            if (e.weight() != null && e.weight().signum() < 0) issues.add(new Issue(path, "BAD_WEIGHT", "weight cannot be negative."));
            if (!seen.add(item.code() + "|" + e.component() + "|" + e.seq())) {
                issues.add(new Issue(path, "DUPLICATE_ENTRY", "More than one entry for '" + item.code() + "' / component '"
                        + e.component() + "' / #" + e.seq() + "."));
            }
            component(item, e, path, issues, perComponent);
            value(definition, item, e, path, issues);
        }
        return issues;
    }

    /** Các mục giáo viên phải nhập tay (GRADED, hoặc GROUP tổng hợp MANUAL), theo mã. */
    public static Map<String, Item> gradableItems(Definition definition) {
        Map<String, Item> out = new java.util.LinkedHashMap<>();
        index(definition.items(), out);
        return out;
    }

    /** Mục nhập tay: GRADED, hoặc GROUP tổng hợp MANUAL. */
    private static void index(List<Item> items, Map<String, Item> out) {
        for (Item item : items) {
            boolean manualGroup = item.type() == ItemType.GROUP && item.aggregation() == Aggregation.MANUAL;
            if (item.type() == null || item.type() == ItemType.GRADED || manualGroup) out.put(item.code(), item);
            index(item.children(), out);
        }
    }

    private static void component(Item item, Entry e, String path, List<Issue> issues, Map<String, Integer> perComponent) {
        if (item.components().isEmpty()) {
            if (e.component() != null) issues.add(new Issue(path, "NO_COMPONENTS", "Item '" + item.code() + "' has no score columns."));
            return;
        }
        Component component = item.components().stream()
                .filter(c -> c.code() != null && c.code().equals(e.component())).findFirst().orElse(null);
        if (component == null) {
            issues.add(new Issue(path, "UNKNOWN_COMPONENT", "Item '" + item.code() + "' has no column '" + e.component() + "'."));
            return;
        }
        int count = perComponent.merge(item.code() + "|" + component.code(), 1, Integer::sum);
        if (component.maxCount() != null && count > component.maxCount()) {
            issues.add(new Issue(path, "TOO_MANY_ENTRIES",
                    "Column '" + component.code() + "' of '" + item.code() + "' takes at most " + component.maxCount() + " entries."));
        }
    }

    private static void value(Definition definition, Item item, Entry e, String path, List<Issue> issues) {
        Scale scale = item.scale() == null ? null : definition.scale(item.scale()).orElse(null);
        if (scale == null) {
            issues.add(new Issue(path, "NO_SCALE", "Item '" + item.code() + "' has no scale."));
            return;
        }
        InputMode mode = item.inputMode() == null ? InputMode.SCORE : item.inputMode();
        boolean wantsScore = mode == InputMode.SCORE || mode == InputMode.SCORE_AND_LEVEL;
        boolean wantsLevel = mode == InputMode.LEVEL || mode == InputMode.CHECK;
        if (wantsScore && e.score() == null) issues.add(new Issue(path, "MISSING_SCORE", "Item '" + item.code() + "' needs a score."));
        if (wantsLevel && e.level() == null) issues.add(new Issue(path, "MISSING_LEVEL", "Item '" + item.code() + "' needs a level."));
        if (e.score() != null && wantsScore && !withinScale(scale, e.score())) {
            issues.add(new Issue(path, "SCORE_OUT_OF_RANGE", "Score " + e.score().stripTrailingZeros().toPlainString()
                    + " is outside scale '" + scale.code() + "'."));
        }
        if (e.level() != null) {
            if (scale.kind() != ScaleKind.ORDINAL || scale.level(e.level()).isEmpty()) {
                issues.add(new Issue(path, "UNKNOWN_LEVEL", "Level '" + e.level() + "' is not in scale '" + scale.code() + "'."));
            }
        }
    }

    /** Thang số: trong [min, max]. Thang mức có khoảng điểm: trong khoảng bao trọn mọi mức. */
    private static boolean withinScale(Scale scale, BigDecimal score) {
        BigDecimal min = scale.min();
        BigDecimal max = scale.max();
        if (scale.kind() == ScaleKind.ORDINAL) {
            for (Level level : scale.levels()) {
                if (level.rangeMin() != null && (min == null || level.rangeMin().compareTo(min) < 0)) min = level.rangeMin();
                if (level.rangeMax() != null && (max == null || level.rangeMax().compareTo(max) > 0)) max = level.rangeMax();
            }
        }
        return (min == null || score.compareTo(min) >= 0) && (max == null || score.compareTo(max) <= 0);
    }
}
