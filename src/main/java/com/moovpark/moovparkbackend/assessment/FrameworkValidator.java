package com.moovpark.moovparkbackend.assessment;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Aggregation;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ClassRule;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Classification;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Component;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ComponentMode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.InputMode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Item;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ItemType;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Level;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Mapping;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.RoundMode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Scale;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ScaleKind;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Kiểm khung đánh giá trước khi công bố (docs/HOC_BA_DIEN_TU_PLAN.md §4.2, §8): kiểu, tham chiếu, vòng tham chiếu, tổng trọng số,
 * khoảng điểm chồng nhau, mục chấm thiếu thang. Trả MỌI lỗi một lần để admin sửa hết trong một lượt; rỗng = công bố được.
 */
public final class FrameworkValidator {

    /** Số tầng tối đa của cây mục (Môn / Mảng / Tiêu chí…). */
    public static final int MAX_TIERS = 5;
    public static final int MAX_ITEMS = 500;
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_.\\-]{1,64}");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal EPSILON = new BigDecimal("0.0001");

    public record Issue(String path, String code, String message) {}

    private static final Set<String> KNOWN_OPS = Set.of(
            "add", "sub", "mul", "div", "avg", "sum", "min", "max", "median", "count", "round", "convert",
            "and", "or", "not", "if", "coalesce", "gt", "gte", "lt", "lte", "eq", "neq", "level_at_least");

    private final List<Issue> issues = new ArrayList<>();
    private final Definition def;
    private final Map<String, Item> items = new LinkedHashMap<>();
    private boolean expressionLimitReported;

    private FrameworkValidator(Definition def) {
        this.def = def;
    }

    public static List<Issue> validate(Definition definition) {
        if (definition == null) return List.of(new Issue("", "EMPTY", "The framework is empty."));
        FrameworkValidator v = new FrameworkValidator(definition);
        v.run();
        return v.issues;
    }

    private void issue(String path, String code, String message) {
        issues.add(new Issue(path, code, message));
    }

    private void run() {
        scales();
        mappings();
        for (int i = 0; i < def.items().size(); i++) collect(def.items().get(i), "items[" + i + "]", 1);
        if (items.size() > MAX_ITEMS) issue("items", "TOO_MANY_ITEMS", "A framework can have at most " + MAX_ITEMS + " items.");
        if (def.items().isEmpty()) issue("items", "NO_ITEMS", "A framework needs at least one item.");
        for (Map.Entry<String, Item> e : items.entrySet()) item(e.getValue(), pathOf(e.getKey()));
        classifications();
        cycles();
    }

    private final Map<String, String> paths = new LinkedHashMap<>();

    private String pathOf(String code) {
        return paths.getOrDefault(code, "items." + code);
    }

    // ───────────────────────── thang & bảng quy đổi ─────────────────────────

    private void scales() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < def.scales().size(); i++) {
            Scale s = def.scales().get(i);
            String path = "scales[" + i + "]";
            if (!validCode(s.code())) {
                issue(path, "BAD_CODE", "Scale code must be 1-64 letters, digits, '_', '.' or '-'.");
            } else if (!seen.add(s.code())) {
                issue(path, "DUPLICATE_SCALE", "Duplicate scale code '" + s.code() + "'.");
            }
            if (s.kind() == null) {
                issue(path, "MISSING_KIND", "Scale '" + s.code() + "' needs a kind (NUMERIC or ORDINAL).");
                continue;
            }
            if (s.kind() == ScaleKind.NUMERIC) {
                if (s.min() == null || s.max() == null || s.min().compareTo(s.max()) >= 0) {
                    issue(path, "BAD_RANGE", "Numeric scale '" + s.code() + "' needs min < max.");
                }
                if (s.step() != null && s.step().signum() <= 0) issue(path, "BAD_STEP", "Scale step must be positive.");
            } else {
                levels(s, path);
            }
        }
    }

    private void levels(Scale s, String path) {
        if (s.levels().isEmpty()) {
            issue(path, "NO_LEVELS", "Ordinal scale '" + s.code() + "' needs at least one level.");
            return;
        }
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < s.levels().size(); i++) {
            Level l = s.levels().get(i);
            String lp = path + ".levels[" + i + "]";
            if (!validCode(l.code())) issue(lp, "BAD_CODE", "Level code must be 1-64 letters, digits, '_', '.' or '-'.");
            else if (!codes.add(l.code())) issue(lp, "DUPLICATE_LEVEL", "Duplicate level '" + l.code() + "' in scale '" + s.code() + "'.");
            if (l.rangeMin() != null && l.rangeMax() != null && l.rangeMin().compareTo(l.rangeMax()) > 0) {
                issue(lp, "BAD_RANGE", "Level '" + l.code() + "' has rangeMin greater than rangeMax.");
            }
        }
        // Hai khoảng chung đúng một biên là hợp lệ (mức có rangeMin cao hơn thắng); chồng lấn thật sự thì không.
        for (int i = 0; i < s.levels().size(); i++) {
            for (int j = i + 1; j < s.levels().size(); j++) {
                Level a = s.levels().get(i);
                Level b = s.levels().get(j);
                if (a.rangeMin() == null || a.rangeMax() == null || b.rangeMin() == null || b.rangeMax() == null) continue;
                boolean overlap = a.rangeMin().compareTo(b.rangeMax()) < 0 && b.rangeMin().compareTo(a.rangeMax()) < 0;
                if (overlap) {
                    issue(path + ".levels", "OVERLAPPING_RANGES",
                            "Levels '" + a.code() + "' and '" + b.code() + "' have overlapping score ranges.");
                }
            }
        }
    }

    private void mappings() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < def.mappings().size(); i++) {
            Mapping m = def.mappings().get(i);
            String path = "mappings[" + i + "]";
            if (!validCode(m.code())) issue(path, "BAD_CODE", "Mapping code must be 1-64 letters, digits, '_', '.' or '-'.");
            else if (!seen.add(m.code())) issue(path, "DUPLICATE_MAPPING", "Duplicate mapping code '" + m.code() + "'.");
            if (m.fromScale() != null && def.scale(m.fromScale()).isEmpty()) {
                issue(path, "UNKNOWN_SCALE", "Mapping '" + m.code() + "' reads unknown scale '" + m.fromScale() + "'.");
            }
            Scale target = m.toScale() == null ? null : def.scale(m.toScale()).orElse(null);
            if (m.toScale() != null && target == null) {
                issue(path, "UNKNOWN_SCALE", "Mapping '" + m.code() + "' writes unknown scale '" + m.toScale() + "'.");
            }
            if (m.rows().isEmpty()) issue(path, "NO_ROWS", "Mapping '" + m.code() + "' has no rows.");
            for (int r = 0; r < m.rows().size(); r++) {
                var row = m.rows().get(r);
                if (row.toValue() == null && row.toLevel() == null) {
                    issue(path + ".rows[" + r + "]", "EMPTY_ROW", "A mapping row needs toValue or toLevel.");
                }
                if (row.toLevel() != null && target != null && target.level(row.toLevel()).isEmpty()) {
                    issue(path + ".rows[" + r + "]", "UNKNOWN_LEVEL",
                            "Level '" + row.toLevel() + "' is not in scale '" + target.code() + "'.");
                }
            }
        }
    }

    // ───────────────────────── cây mục ─────────────────────────

    private void collect(Item item, String path, int tier) {
        if (!validCode(item.code())) {
            issue(path, "BAD_CODE", "Item code must be 1-64 letters, digits, '_', '.' or '-'.");
        } else if (items.putIfAbsent(item.code(), item) != null) {
            issue(path, "DUPLICATE_ITEM", "Duplicate item code '" + item.code() + "'.");
        } else {
            paths.put(item.code(), path);
        }
        if (tier > MAX_TIERS) {
            issue(path, "TOO_DEEP", "The item tree can have at most " + MAX_TIERS + " tiers.");
            return;
        }
        for (int i = 0; i < item.children().size(); i++) collect(item.children().get(i), path + ".children[" + i + "]", tier + 1);
    }

    private void item(Item item, String path) {
        ItemType type = item.type() == null ? ItemType.GRADED : item.type();
        Scale scale = null;
        if (item.scale() != null) {
            scale = def.scale(item.scale()).orElse(null);
            if (scale == null) issue(path, "UNKNOWN_SCALE", "Item '" + item.code() + "' uses unknown scale '" + item.scale() + "'.");
        }
        if (type != ItemType.GROUP && !item.children().isEmpty()) {
            issue(path, "UNEXPECTED_CHILDREN", "Only GROUP items can have children (item '" + item.code() + "').");
        }
        if (item.weight() != null && item.weight().signum() < 0) issue(path, "BAD_WEIGHT", "Weight cannot be negative.");
        if (item.credits() != null && item.credits().signum() < 0) issue(path, "BAD_CREDITS", "Credits cannot be negative.");
        if (item.rounding() != null && item.rounding().step() != null && item.rounding().step().signum() <= 0) {
            issue(path, "BAD_STEP", "Rounding step must be positive.");
        }

        switch (type) {
            case GRADED -> graded(item, path, scale);
            case COMPUTED -> {
                if (absent(item.expression())) issue(path, "MISSING_EXPRESSION", "Computed item '" + item.code() + "' needs an expression.");
                else expression(item.expression(), path + ".expression");
            }
            case GROUP -> group(item, path, scale);
            case AUTO -> {
                if (item.source() == null || !AutoSources.ALL.contains(item.source())) {
                    issue(path, "UNKNOWN_SOURCE", "Auto item '" + item.code() + "' needs a source, one of: "
                            + String.join(", ", new java.util.TreeSet<>(AutoSources.ALL)) + ".");
                }
            }
            case COMMENT -> { /* không ràng buộc thêm */ }
        }
    }

    private void graded(Item item, String path, Scale scale) {
        if (item.scale() == null) {
            issue(path, "MISSING_SCALE", "Graded item '" + item.code() + "' needs a scale.");
            return;
        }
        if (scale == null) return;
        InputMode mode = item.inputMode() == null ? InputMode.SCORE : item.inputMode();
        boolean needsLevels = mode == InputMode.LEVEL || mode == InputMode.CHECK || mode == InputMode.SCORE_AND_LEVEL;
        if (needsLevels && scale.kind() != ScaleKind.ORDINAL) {
            issue(path, "SCALE_KIND", "Item '" + item.code() + "' takes levels, so scale '" + scale.code() + "' must be ORDINAL.");
        }
        if (mode == InputMode.SCORE && scale.kind() == ScaleKind.ORDINAL && scale.levels().stream().allMatch(l -> l.rangeMin() == null && l.rangeMax() == null)) {
            // Chấm điểm số trên thang mức không có khoảng điểm thì không suy ra được mức — vẫn hợp lệ nhưng cảnh báo qua mã riêng.
            issue(path, "NO_SCORE_RANGES", "Item '" + item.code() + "' is scored but scale '" + scale.code() + "' has no score ranges.");
        }
        components(item, path);
    }

    private void components(Item item, String path) {
        if (item.components().isEmpty()) return;
        ComponentMode mode = item.componentMode() == null ? ComponentMode.COMPONENT_PERCENT : item.componentMode();
        Set<String> codes = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < item.components().size(); i++) {
            Component c = item.components().get(i);
            String cp = path + ".components[" + i + "]";
            if (!validCode(c.code())) issue(cp, "BAD_CODE", "Component code must be 1-64 letters, digits, '_', '.' or '-'.");
            else if (!codes.add(c.code())) issue(cp, "DUPLICATE_COMPONENT", "Duplicate component '" + c.code() + "'.");
            if (c.weight() != null) {
                if (c.weight().signum() <= 0) issue(cp, "BAD_WEIGHT", "Component weight must be positive.");
                total = total.add(c.weight());
            }
            if (c.minCount() != null && c.maxCount() != null && c.minCount() > c.maxCount()) {
                issue(cp, "BAD_COUNT", "minCount is greater than maxCount.");
            }
            if ((c.dropLowestN() != null && c.dropLowestN() < 0) || (c.bestN() != null && c.bestN() < 0)) {
                issue(cp, "BAD_COUNT", "dropLowestN and bestN cannot be negative.");
            }
        }
        if (mode == ComponentMode.COMPONENT_PERCENT) {
            boolean everyWeight = item.components().stream().allMatch(c -> c.weight() != null);
            if (!everyWeight) issue(path, "MISSING_WEIGHT", "Every component of '" + item.code() + "' needs a weight.");
            else if (total.subtract(HUNDRED).abs().compareTo(EPSILON) > 0) {
                issue(path, "WEIGHT_TOTAL", "Component weights of '" + item.code() + "' add up to " + total.stripTrailingZeros().toPlainString() + ", expected 100.");
            }
        }
    }

    private void group(Item item, String path, Scale scale) {
        Aggregation agg = item.aggregation() == null ? Aggregation.AVERAGE : item.aggregation();
        switch (agg) {
            case EXPRESSION -> {
                if (absent(item.expression())) issue(path, "MISSING_EXPRESSION", "Group '" + item.code() + "' aggregates by expression but has none.");
                else expression(item.expression(), path + ".expression");
            }
            case MANUAL -> {
                if (item.scale() == null) issue(path, "MISSING_SCALE", "Group '" + item.code() + "' is entered manually, so it needs a scale.");
            }
            default -> {
                if (item.children().isEmpty()) issue(path, "NO_CHILDREN", "Group '" + item.code() + "' has no children to aggregate.");
                if (agg == Aggregation.WORST_LEVEL) {
                    for (Item child : item.children()) {
                        Scale cs = child.scale() == null ? null : def.scale(child.scale()).orElse(null);
                        if (cs == null || cs.kind() != ScaleKind.ORDINAL || cs.levels().stream().anyMatch(l -> l.points() == null && l.counts())) {
                            issue(path, "WORST_LEVEL_SCALE", "WORST_LEVEL needs children on ordinal scales whose levels all have points ('" + child.code() + "').");
                        }
                    }
                }
                if (agg == Aggregation.WEIGHTED && item.children().stream().anyMatch(c -> c.weight() == null)) {
                    issue(path, "MISSING_WEIGHT", "Group '" + item.code() + "' is weighted, so every child needs a weight.");
                }
                if (agg == Aggregation.CREDIT_WEIGHTED && item.children().stream().anyMatch(c -> c.credits() == null)) {
                    issue(path, "MISSING_CREDITS", "Group '" + item.code() + "' is credit-weighted, so every child needs credits.");
                }
            }
        }
    }

    // ───────────────────────── xếp loại ─────────────────────────

    private void classifications() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < def.classifications().size(); i++) {
            Classification set = def.classifications().get(i);
            String path = "classifications[" + i + "]";
            if (!validCode(set.code())) issue(path, "BAD_CODE", "Classification code must be 1-64 letters, digits, '_', '.' or '-'.");
            else if (!seen.add(set.code())) issue(path, "DUPLICATE_CLASSIFICATION", "Duplicate classification '" + set.code() + "'.");
            if (set.rules().isEmpty()) issue(path, "NO_RULES", "Classification '" + set.code() + "' has no rules.");
            for (int r = 0; r < set.rules().size(); r++) {
                ClassRule rule = set.rules().get(r);
                String rp = path + ".rules[" + r + "]";
                if (rule.level() == null || rule.level().isBlank()) issue(rp, "MISSING_LEVEL", "A rule needs a level code.");
                if (absent(rule.when())) issue(rp, "MISSING_CONDITION", "A rule needs a 'when' expression.");
                else expression(rule.when(), rp + ".when");
            }
        }
    }

    // ───────────────────────── biểu thức ─────────────────────────

    private void expression(JsonNode root, String path) {
        expressionLimitReported = false;
        int[] nodes = {0};
        expr(root, path, 1, nodes);
    }

    private void expr(JsonNode node, String path, int depth, int[] nodes) {
        if (expressionLimitReported) return;
        if (++nodes[0] > ExpressionEvaluator.MAX_NODES) {
            expressionLimitReported = true;
            issue(path, "EXPRESSION_TOO_LARGE", "The expression has more than " + ExpressionEvaluator.MAX_NODES + " nodes.");
            return;
        }
        if (depth > ExpressionEvaluator.MAX_DEPTH) {
            expressionLimitReported = true;
            issue(path, "EXPRESSION_TOO_DEEP", "The expression is nested deeper than " + ExpressionEvaluator.MAX_DEPTH + " levels.");
            return;
        }
        if (node == null || node.isNull() || node.isNumber() || node.isBoolean() || node.isTextual()) return;
        if (!node.isObject()) {
            issue(path, "BAD_EXPRESSION", "Unsupported expression node.");
            return;
        }
        if (node.has("const")) {
            expr(node.get("const"), path + ".const", depth + 1, nodes);
        } else if (node.has("ref")) {
            String ref = node.get("ref").asText();
            if (!items.containsKey(ref)) issue(path, "UNKNOWN_ITEM", "The expression reads unknown item '" + ref + "'.");
            if (node.has("field") && !Set.of("score", "level", "points").contains(node.get("field").asText())) {
                issue(path, "BAD_FIELD", "Unknown field '" + node.get("field").asText() + "' (use score, level or points).");
            }
        } else if (node.has("children") || node.has("tag") || node.has("items")) {
            if (node.has("children")) {
                Item group = items.get(node.get("children").asText());
                if (group == null) issue(path, "UNKNOWN_ITEM", "The expression reads the children of unknown item '" + node.get("children").asText() + "'.");
                else if (group.children().isEmpty()) issue(path, "NO_CHILDREN", "Item '" + group.code() + "' has no children.");
            }
            if (node.has("tag") && items.values().stream().noneMatch(i -> i.tags().contains(node.get("tag").asText()))) {
                issue(path, "UNKNOWN_TAG", "No item carries the tag '" + node.get("tag").asText() + "'.");
            }
            if (node.has("items")) {
                node.get("items").forEach(c -> {
                    if (!items.containsKey(c.asText())) issue(path, "UNKNOWN_ITEM", "The expression reads unknown item '" + c.asText() + "'.");
                });
            }
        } else if (node.has("op")) {
            operation(node, path, depth, nodes);
        } else {
            issue(path, "BAD_EXPRESSION", "An expression object needs one of: const, ref, children, tag, items, op.");
        }
    }

    private void operation(JsonNode node, String path, int depth, int[] nodes) {
        String op = node.get("op").asText();
        if (!KNOWN_OPS.contains(op)) {
            issue(path, "UNKNOWN_OPERATOR", "Unknown operator '" + op + "'.");
            return;
        }
        JsonNode args = node.get("args");
        int count = args == null || !args.isArray() ? -1 : args.size();
        if (count < 0 && !op.equals("and") && !op.equals("or")) {
            issue(path, "BAD_ARGS", "'" + op + "' needs an 'args' array.");
            return;
        }
        switch (op) {
            case "add", "sub", "mul", "div" -> arity(path, op, count >= 2, "at least 2 arguments");
            case "not", "round", "convert", "level_at_least" -> arity(path, op, count == 1, "exactly 1 argument");
            case "if" -> arity(path, op, count == 3, "exactly 3 arguments");
            case "gt", "gte", "lt", "lte", "eq", "neq" -> arity(path, op, count == 2, "exactly 2 arguments");
            default -> { /* gộp / and / or / coalesce: số tham số tuỳ ý */ }
        }
        if (op.equals("round") && node.has("mode")) {
            try {
                RoundMode.valueOf(node.get("mode").asText());
            } catch (IllegalArgumentException ex) {
                issue(path, "BAD_MODE", "Unknown rounding mode '" + node.get("mode").asText() + "'.");
            }
        }
        if (op.equals("convert") && (!node.has("mapping") || def.mapping(node.get("mapping").asText()).isEmpty())) {
            issue(path, "UNKNOWN_MAPPING", "'convert' needs an existing mapping.");
        }
        if (op.equals("level_at_least")) {
            Scale scale = node.has("scale") ? def.scale(node.get("scale").asText()).orElse(null) : null;
            if (scale == null) issue(path, "UNKNOWN_SCALE", "'level_at_least' needs an existing scale.");
            else if (!node.has("level") || scale.level(node.get("level").asText()).isEmpty()) {
                issue(path, "UNKNOWN_LEVEL", "'level_at_least' needs a level that exists in scale '" + scale.code() + "'.");
            }
        }
        if (args != null && args.isArray()) {
            for (int i = 0; i < args.size(); i++) expr(args.get(i), path + ".args[" + i + "]", depth + 1, nodes);
        }
    }

    private void arity(String path, String op, boolean ok, String expected) {
        if (!ok) issue(path, "BAD_ARGS", "'" + op + "' takes " + expected + ".");
    }

    // ───────────────────────── vòng tham chiếu ─────────────────────────

    /** Chạy engine trên dữ liệu rỗng: engine tự phát hiện vòng khi sắp thứ tự tính. */
    private void cycles() {
        try {
            new AssessmentEngine().compute(def, AssessmentEngine.Input.of(List.of()));
        } catch (IllegalStateException ex) {
            if (ex.getMessage() != null && ex.getMessage().startsWith("Circular")) {
                issue("items", "CIRCULAR_REFERENCE", ex.getMessage());
            }
        } catch (RuntimeException ignored) {
            // Lỗi cấu trúc khác (biểu thức sai, mã trùng, thiếu trường) đã được báo ở trên; ở đây chỉ tìm vòng tham chiếu.
        }
    }

    /** JSON null được Jackson đọc thành NullNode chứ không phải null. */
    private static boolean absent(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode();
    }

    private static boolean validCode(String code) {
        return code != null && CODE.matcher(code).matches();
    }
}
