package com.moovpark.moovparkbackend.assessment;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Level;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Mapping;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.MappingRow;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.RoundMode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Scale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Ngôn ngữ biểu thức của khung đánh giá (docs/HOC_BA_DIEN_TU_PLAN.md §3.5f): một cây JSON, không phải code. Bộ đánh giá tự viết,
 * danh sách toán tử trắng, không script engine, không I/O, không vòng lặp, kết quả xác định (BigDecimal).
 *
 * <pre>
 *   giá trị   : 8 | true | "A" | null | {"const": v}
 *   tham chiếu: {"ref":"reading","field":"score|level|points"} · {"period":"HK1","ref":"math","field":"score"}
 *   tập mục   : {"children":"group"} · {"tag":"skill"} · {"items":["a","b"]}   (chỉ trong avg/sum/min/max/median/count)
 *   toán tử   : {"op":"add|sub|mul|div","args":[..]} · {"op":"round","args":[x],"step":0.5,"decimals":1,"mode":"HALF_UP"}
 *               {"op":"convert","args":[x],"mapping":"code"} · avg/sum/min/max/median/count · coalesce
 *               gt/gte/lt/lte/eq/neq · and/or/not · {"op":"if","args":[cond,a,b]}
 *               {"op":"level_at_least","args":[level],"scale":"s","level":"B"}
 * </pre>
 *
 * <p>Thiếu dữ liệu (mục chưa chấm) cho giá trị {@code null}: phép tính với null ra null, so sánh với null ra false, hàm gộp bỏ
 * qua null. Giới hạn: độ sâu {@value #MAX_DEPTH}, {@value #MAX_NODES} nút.</p>
 */
final class ExpressionEvaluator {

    static final int MAX_DEPTH = 20;
    static final int MAX_NODES = 200;
    private static final int DIV_SCALE = 10;

    /** Lỗi cấu trúc biểu thức (toán tử lạ, sai số tham số, vượt giới hạn). Khác với dữ liệu thiếu. */
    static final class ExpressionException extends RuntimeException {
        ExpressionException(String message) {
            super(message);
        }
    }

    /** Nguồn giá trị mục cho biểu thức. */
    interface Context {
        AssessmentEngine.ItemResult result(String itemCode);

        List<String> children(String itemCode);

        List<String> withTag(String tag);

        AssessmentEngine.ItemResult period(String periodCode, String itemCode);
    }

    private static final Set<String> BINARY_ARITHMETIC = Set.of("add", "sub", "mul", "div");
    private static final Set<String> AGGREGATES = Set.of("avg", "sum", "min", "max", "median", "count");
    private static final Set<String> COMPARISONS = Set.of("gt", "gte", "lt", "lte", "eq", "neq");

    private final Definition definition;
    private final Context context;
    private int nodes;

    ExpressionEvaluator(Definition definition, Context context) {
        this.definition = definition;
        this.context = context;
    }

    Object evaluate(JsonNode node) {
        nodes = 0;
        return eval(node, 1);
    }

    /** Kết quả phải là true; null / không phải boolean tính là false. */
    boolean evaluateCondition(JsonNode node) {
        return Boolean.TRUE.equals(evaluate(node));
    }

    /** Kết quả số (BigDecimal) hoặc null. */
    BigDecimal evaluateNumber(JsonNode node) {
        Object value = evaluate(node);
        if (value == null) return null;
        if (value instanceof BigDecimal number) return number;
        throw new ExpressionException("The expression must produce a number.");
    }

    private Object eval(JsonNode node, int depth) {
        if (++nodes > MAX_NODES) throw new ExpressionException("The expression has more than " + MAX_NODES + " nodes.");
        if (depth > MAX_DEPTH) throw new ExpressionException("The expression is nested deeper than " + MAX_DEPTH + " levels.");
        if (node == null || node.isNull() || node.isMissingNode()) return null;
        if (node.isNumber()) return new BigDecimal(node.asText());
        if (node.isBoolean()) return node.booleanValue();
        if (node.isTextual()) return node.textValue();
        if (!node.isObject()) throw new ExpressionException("Unsupported expression node: " + node.getNodeType());

        if (node.has("const")) return eval(node.get("const"), depth + 1);
        if (node.has("ref")) return reference(node);
        if (node.has("children") || node.has("tag") || node.has("items")) return itemSet(node);
        if (node.has("op")) return operation(node, depth);
        throw new ExpressionException("An expression object needs one of: const, ref, children, tag, items, op.");
    }

    // ───────────────────────── tham chiếu & tập mục ─────────────────────────

    private Object reference(JsonNode node) {
        String code = node.get("ref").asText();
        String field = node.has("field") ? node.get("field").asText() : "score";
        AssessmentEngine.ItemResult result = node.has("period")
                ? context.period(node.get("period").asText(), code)
                : context.result(code);
        if (result == null) return null;
        return switch (field) {
            case "score" -> result.score();
            case "level" -> result.level();
            case "points" -> result.points();
            default -> throw new ExpressionException("Unknown field '" + field + "' (use score, level or points).");
        };
    }

    /** Tập giá trị số của các mục (điểm, hoặc điểm quy đổi của mức), bỏ mục chưa có giá trị và mức không tính trung bình. */
    private List<BigDecimal> itemSet(JsonNode node) {
        List<String> codes = new ArrayList<>();
        if (node.has("children")) codes.addAll(context.children(node.get("children").asText()));
        if (node.has("tag")) codes.addAll(context.withTag(node.get("tag").asText()));
        if (node.has("items")) node.get("items").forEach(c -> codes.add(c.asText()));
        List<BigDecimal> values = new ArrayList<>();
        for (String code : codes) {
            AssessmentEngine.ItemResult result = context.result(code);
            if (result == null || !result.counts()) continue;
            BigDecimal value = result.score() != null ? result.score() : result.points();
            if (value != null) values.add(value);
        }
        return values;
    }

    // ───────────────────────── toán tử ─────────────────────────

    private Object operation(JsonNode node, int depth) {
        String op = node.get("op").asText();
        JsonNode argsNode = node.get("args");
        List<Object> args = new ArrayList<>();
        if (argsNode != null) {
            if (!argsNode.isArray()) throw new ExpressionException("'args' of '" + op + "' must be an array.");
            for (JsonNode arg : argsNode) args.add(eval(arg, depth + 1));
        }

        if (BINARY_ARITHMETIC.contains(op)) return arithmetic(op, args);
        if (AGGREGATES.contains(op)) return aggregate(op, args);
        if (COMPARISONS.contains(op)) return compare(op, args);
        return switch (op) {
            case "round" -> round(node, args);
            case "convert" -> convert(node, args);
            case "and" -> args.stream().allMatch(a -> Boolean.TRUE.equals(a));
            case "or" -> args.stream().anyMatch(a -> Boolean.TRUE.equals(a));
            case "not" -> {
                expectCount(op, args, 1);
                yield !Boolean.TRUE.equals(args.get(0));
            }
            case "if" -> {
                expectCount(op, args, 3);
                yield Boolean.TRUE.equals(args.get(0)) ? args.get(1) : args.get(2);
            }
            case "coalesce" -> args.stream().filter(a -> a != null).findFirst().orElse(null);
            case "level_at_least" -> levelAtLeast(node, args);
            default -> throw new ExpressionException("Unknown operator '" + op + "'.");
        };
    }

    private BigDecimal arithmetic(String op, List<Object> args) {
        if (args.size() < 2) throw new ExpressionException("'" + op + "' needs at least 2 arguments.");
        BigDecimal result = null;
        for (int i = 0; i < args.size(); i++) {
            BigDecimal value = number(op, args.get(i));
            if (value == null) return null;
            if (i == 0) {
                result = value;
                continue;
            }
            switch (op) {
                case "add" -> result = result.add(value);
                case "sub" -> result = result.subtract(value);
                case "mul" -> result = result.multiply(value);
                default -> {
                    if (value.signum() == 0) return null;
                    result = result.divide(value, DIV_SCALE, RoundingMode.HALF_UP);
                }
            }
        }
        return result;
    }

    private Object aggregate(String op, List<Object> args) {
        List<BigDecimal> values = new ArrayList<>();
        for (Object arg : args) {
            if (arg == null) continue;
            if (arg instanceof BigDecimal number) {
                values.add(number);
            } else if (arg instanceof List<?> list) {
                for (Object element : list) if (element instanceof BigDecimal number) values.add(number);
            } else {
                throw new ExpressionException("'" + op + "' only takes numbers or item sets.");
            }
        }
        if (op.equals("count")) return BigDecimal.valueOf(values.size());
        if (values.isEmpty()) return null;
        return switch (op) {
            case "sum" -> values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            case "avg" -> values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(values.size()), DIV_SCALE, RoundingMode.HALF_UP);
            case "min" -> values.stream().min(BigDecimal::compareTo).orElseThrow();
            case "max" -> values.stream().max(BigDecimal::compareTo).orElseThrow();
            default -> median(values);
        };
    }

    static BigDecimal median(List<BigDecimal> values) {
        List<BigDecimal> sorted = values.stream().sorted().toList();
        int n = sorted.size();
        if (n % 2 == 1) return sorted.get(n / 2);
        return sorted.get(n / 2 - 1).add(sorted.get(n / 2)).divide(BigDecimal.valueOf(2), DIV_SCALE, RoundingMode.HALF_UP);
    }

    private Boolean compare(String op, List<Object> args) {
        expectCount(op, args, 2);
        Object left = args.get(0);
        Object right = args.get(1);
        if (left == null || right == null) return false;
        if (left instanceof BigDecimal a && right instanceof BigDecimal b) {
            int c = a.compareTo(b);
            return switch (op) {
                case "gt" -> c > 0;
                case "gte" -> c >= 0;
                case "lt" -> c < 0;
                case "lte" -> c <= 0;
                case "eq" -> c == 0;
                default -> c != 0;
            };
        }
        if (op.equals("eq")) return left.equals(right);
        if (op.equals("neq")) return !left.equals(right);
        throw new ExpressionException("'" + op + "' compares numbers only.");
    }

    private Object round(JsonNode node, List<Object> args) {
        expectCount("round", args, 1);
        BigDecimal value = number("round", args.get(0));
        if (value == null) return null;
        BigDecimal step = node.has("step") ? new BigDecimal(node.get("step").asText()) : null;
        Integer decimals = node.has("decimals") ? node.get("decimals").asInt() : null;
        RoundMode mode = RoundMode.HALF_UP;
        if (node.has("mode")) {
            try {
                mode = RoundMode.valueOf(node.get("mode").asText());
            } catch (IllegalArgumentException ex) {
                throw new ExpressionException("Unknown rounding mode '" + node.get("mode").asText() + "'.");
            }
        }
        return AssessmentEngine.round(value, step, decimals, mode);
    }

    /** Quy đổi theo bảng: dòng có fromMin cao nhất mà giá trị còn nằm trong [fromMin, fromMax] thắng. */
    private Object convert(JsonNode node, List<Object> args) {
        expectCount("convert", args, 1);
        BigDecimal value = number("convert", args.get(0));
        if (value == null) return null;
        if (!node.has("mapping")) throw new ExpressionException("'convert' needs a 'mapping'.");
        Mapping mapping = definition.mapping(node.get("mapping").asText())
                .orElseThrow(() -> new ExpressionException("Unknown mapping '" + node.get("mapping").asText() + "'."));
        MappingRow best = null;
        for (MappingRow row : mapping.rows()) {
            boolean above = row.fromMin() == null || value.compareTo(row.fromMin()) >= 0;
            boolean below = row.fromMax() == null || value.compareTo(row.fromMax()) <= 0;
            if (!above || !below) continue;
            if (best == null || (row.fromMin() != null && (best.fromMin() == null || row.fromMin().compareTo(best.fromMin()) > 0))) {
                best = row;
            }
        }
        if (best == null) return null;
        return best.toLevel() != null ? best.toLevel() : best.toValue();
    }

    private Object levelAtLeast(JsonNode node, List<Object> args) {
        expectCount("level_at_least", args, 1);
        if (!node.has("scale") || !node.has("level")) {
            throw new ExpressionException("'level_at_least' needs 'scale' and 'level'.");
        }
        Object actual = args.get(0);
        if (actual == null) return false;
        if (!(actual instanceof String code)) throw new ExpressionException("'level_at_least' takes a level code.");
        Scale scale = definition.scale(node.get("scale").asText())
                .orElseThrow(() -> new ExpressionException("Unknown scale '" + node.get("scale").asText() + "'."));
        Level have = scale.level(code).orElse(null);
        Level need = scale.level(node.get("level").asText())
                .orElseThrow(() -> new ExpressionException("Unknown level '" + node.get("level").asText() + "'."));
        if (have == null || have.points() == null || need.points() == null) return false;
        int c = have.points().compareTo(need.points());
        return scale.lowerIsBetter() ? c <= 0 : c >= 0;
    }

    // ───────────────────────── helpers ─────────────────────────

    private static BigDecimal number(String op, Object value) {
        if (value == null) return null;
        if (value instanceof BigDecimal number) return number;
        throw new ExpressionException("'" + op + "' takes numbers.");
    }

    private static void expectCount(String op, List<Object> args, int expected) {
        if (args.size() != expected) throw new ExpressionException("'" + op + "' takes exactly " + expected + " argument(s).");
    }

    /** Những gì một biểu thức đọc: mục tham chiếu trực tiếp, nhóm có con được gộp, nhãn (tag) được gộp. */
    record Refs(Set<String> items, Set<String> childGroups, Set<String> tags) {
        Refs() {
            this(new java.util.LinkedHashSet<>(), new java.util.LinkedHashSet<>(), new java.util.LinkedHashSet<>());
        }
    }

    /** Dùng để sắp thứ tự tính và phát hiện vòng tham chiếu. Tham chiếu sang kỳ khác không tạo phụ thuộc. */
    static Refs references(JsonNode node) {
        Refs refs = new Refs();
        collect(node, refs);
        return refs;
    }

    private static void collect(JsonNode node, Refs refs) {
        if (node == null || !node.isObject()) return;
        if (node.has("const")) collect(node.get("const"), refs);
        if (node.has("ref") && !node.has("period")) refs.items().add(node.get("ref").asText());
        if (node.has("children")) refs.childGroups().add(node.get("children").asText());
        if (node.has("tag")) refs.tags().add(node.get("tag").asText());
        if (node.has("items")) node.get("items").forEach(c -> refs.items().add(c.asText()));
        JsonNode args = node.get("args");
        if (args != null && args.isArray()) {
            Iterator<JsonNode> it = args.elements();
            while (it.hasNext()) collect(it.next(), refs);
        }
    }
}
